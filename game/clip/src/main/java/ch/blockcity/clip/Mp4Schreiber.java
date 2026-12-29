package ch.blockcity.clip;

import ch.blockcity.spass.Clip;
import java.io.File;
import org.jcodec.api.SequenceEncoder;
import org.jcodec.common.Codec;
import org.jcodec.common.Format;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Picture;
import org.jcodec.common.model.Rational;

/** Schreibt die Bilder einer Wiederholung als MP4 (H.264). Liegt nicht im Kern, weil die Browser-Version das nicht kann. */
public final class Mp4Schreiber implements Clip.Schreiber {
    private final SeekableByteChannel kanal;
    private final SequenceEncoder enc;
    public Mp4Schreiber(File ziel, int bilderProSekunde) throws java.io.IOException {
        kanal = NIOUtils.writableChannel(ziel);
        enc = new SequenceEncoder(kanal, Rational.R(bilderProSekunde, 1), Format.MOV, Codec.H264, null);
    }
    @Override public void bild(byte[] rgb, int breite, int hoehe) throws java.io.IOException { enc.encodeNativeFrame(Picture.createPicture(breite, hoehe, new byte[][]{rgb}, ColorSpace.RGB)); }
    @Override public void fertig() throws java.io.IOException { try { enc.finish(); } finally { NIOUtils.closeQuietly(kanal); } }
}
