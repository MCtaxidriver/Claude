package ch.blockcity.netz;

import com.badlogic.gdx.utils.Base64Coder;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Ein WebSocket über eine offene Leitung, gerade so viel davon, wie das Spiel braucht. */
final class Draht {
    static final int MAX = 4000;
    private final DataInputStream in;
    private final OutputStream out;
    private final boolean ichFrage;
    private final java.util.Random zufall = new java.util.Random();

    /** ichFrage: Wer die Verbindung aufbaut, muss seine Nachrichten maskieren. */
    Draht(DataInputStream in, OutputStream out, boolean ichFrage) { this.in = in; this.out = out; this.ichFrage = ichFrage; }

    static String antwort(String schluessel) throws IOException {
        try {
            byte[] h = MessageDigest.getInstance("SHA-1").digest((schluessel + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII));
            return new String(Base64Coder.encode(h));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }

    void senden(String text) throws IOException { rahmen(1, text.getBytes(StandardCharsets.UTF_8)); }

    private synchronized void rahmen(int art, byte[] d) throws IOException {
        if (d.length > MAX) return;
        byte[] b = new byte[d.length + 8];
        int n = 0, maske = ichFrage ? 128 : 0;
        b[n++] = (byte) (128 | art);
        if (d.length < 126) b[n++] = (byte) (maske | d.length);
        else { b[n++] = (byte) (maske | 126); b[n++] = (byte) (d.length >> 8); b[n++] = (byte) d.length; }
        if (ichFrage) {
            int m = zufall.nextInt(), von = n;
            for (int i = 0; i < 4; i++) b[n++] = (byte) (m >> 8 * i);
            for (int i = 0; i < d.length; i++) b[n++] = (byte) (d[i] ^ b[von + (i & 3)]);
        } else { System.arraycopy(d, 0, b, n, d.length); n += d.length; }
        out.write(b, 0, n);
        out.flush();
    }

    /** Wartet auf die nächste Textnachricht, null wenn die andere Seite auflegt. */
    String lesen() throws IOException {
        while (true) {
            int a, l;
            try { a = in.readUnsignedByte(); l = in.readUnsignedByte(); } catch (EOFException e) { return null; }
            boolean maske = (l & 128) != 0;
            l &= 127;
            if (l == 126) l = in.readUnsignedShort();
            if (l > MAX || (a & 128) == 0) throw new IOException("Nachricht zu lang");
            byte[] m = new byte[4], d = new byte[l];
            if (maske) in.readFully(m);
            in.readFully(d);
            if (maske) for (int i = 0; i < l; i++) d[i] ^= m[i & 3];
            switch (a & 15) {
                case 1: return new String(d, StandardCharsets.UTF_8);
                case 8: return null;
                case 9: rahmen(10, d); break;
                default: break;
            }
        }
    }
}
