package ch.blockcity.spass;

import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import java.nio.ByteBuffer;
import java.util.concurrent.ArrayBlockingQueue;

/** Macht aus einer Wiederholung ein kurzes Video im Hochformat, passend fürs Handy. Das Packen läuft nebenher, das Spiel wartet nur, wenn die Schlange voll ist. */
public final class Clip {
    public interface Schreiber { void bild(byte[] rgb, int breite, int hoehe) throws java.io.IOException; void fertig() throws java.io.IOException; }
    /** Vom Gerät gesetzt: öffnet eine Datei und legt sie am Schluss in die Galerie. teilen fragt, in welcher App das letzte Video landen soll. */
    public interface Geraet { Schreiber oeffnen(String name, int bilderProSekunde) throws java.io.IOException; boolean ablegen(String name) throws java.io.IOException; void teilen(); }
    public static Geraet geraet;
    /** Höchstens so gross, beide Seiten durch 16 teilbar. */
    static final int BREITE = 368, HOEHE = 640, BPS = 15;

    private final ArrayBlockingQueue<byte[]> schlange = new ArrayBlockingQueue<>(6); private final ArrayBlockingQueue<byte[]> leer = new ArrayBlockingQueue<>(8); private static final byte[] ENDE = new byte[0];
    private ByteBuffer puffer; private volatile String meldung; private volatile boolean kaputt; volatile boolean galerie; final String name;

    Clip(String name) throws java.io.IOException {
        this.name = name; Schreiber s = geraet.oeffnen(name, BPS);
        Thread t = new Thread(() -> {
            try { byte[] b; while ((b = schlange.take()) != ENDE) { s.bild(b, BREITE, HOEHE); leer.offer(b); } s.fertig(); meldung = (galerie = geraet.ablegen(name)) ? "CLIP IST IN DER GALERIE" : "CLIP GESPEICHERT"; }
            catch (Throwable e) { kaputt = true; meldung = "CLIP NICHT GESPEICHERT"; if (Gdx.app != null) Gdx.app.error("Clip", "nicht gespeichert", e); schlange.clear(); }
        }, "clip"); t.setDaemon(true); t.start();
    }
    /** Fertig oder misslungen: was ich melden soll, sonst null. */
    String meldung() { return meldung; }

    /** Nach dem Zeichnen der Welt: den mittleren Streifen im Hochformat holen, verkleinern und anstellen. */
    void aufnehmen(Hud hud) {
        if (kaputt) return; int W = Gdx.graphics.getBackBufferWidth(), H = Gdx.graphics.getBackBufferHeight(), b = Math.min(W, H * BREITE / HOEHE), x0 = (W - b) / 2;
        hud.begin(); Gdx.gl.glEnable(GL20.GL_BLEND); hud.drawText("BLOCK CITY", hud.W() / 2, hud.H() * .97f, 1.1f, GOLD, 1); hud.batch.flush();
        if (puffer == null || puffer.capacity() < b * H * 4) puffer = com.badlogic.gdx.utils.BufferUtils.newByteBuffer(b * H * 4); puffer.clear(); Gdx.gl.glPixelStorei(GL20.GL_PACK_ALIGNMENT, 1); Gdx.gl.glReadPixels(x0, 0, b, H, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, puffer);
        byte[] z = leer.poll(); if (z == null) z = new byte[BREITE * HOEHE * 3]; int o = 0; boolean halb = b >= BREITE * 2;
        for (int y = 0; y < HOEHE; y++) { int zeile = (int) ((HOEHE - 1 - y + .5f) * H / HOEHE) * b * 4; for (int x = 0; x < BREITE; x++) { int p = zeile + (int) ((x + .5f) * b / BREITE) * 4; for (int k = 0; k < 3; k++) { int v = puffer.get(p + k) & 255; if (halb) v = (v + (puffer.get(p + k + 4 < zeile + b * 4 ? p + k + 4 : p + k) & 255)) / 2; z[o++] = (byte) (v - 128); } } }
        try { schlange.put(z); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
    private static final Color GOLD = new Color(1, .85f, .3f, 1);
    void schluss() { try { if (!kaputt) schlange.put(ENDE); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
}
