package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Character;
import ch.blockcity.ui.Hud;
import ch.blockcity.ui.PixelFont;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector3;

/** Kurze Sprechblasen über den Köpfen. Höchstens drei gleichzeitig, und zwischen zwei belanglosen Sprüchen ist lange Ruhe. */
public final class Sprechblasen implements Hud.Overlay {
    private static final int PLAETZE = 3, BREIT = 20;
    private static final class Blase { Character wer; final String[] zeile = new String[4]; int zeilen; float zeit, dauer; boolean wichtig; }
    private static final Blase[] blasen = new Blase[PLAETZE];
    static { for (int i = 0; i < PLAETZE; i++) blasen[i] = new Blase(); }
    private static float ruhe;
    private static GameWorld welt;
    /** Zuletzt Gesagtes, für die Prüfläufe. */
    public static String letzter = "";

    private final Vector3 v = new Vector3();
    private final Color c = new Color();

    /** Lässt jemanden etwas sagen. Belangloses entfällt, wenn gerade erst jemand geredet hat. Gibt true zurück, wenn die Blase erscheint. */
    public static boolean sag(GameWorld w, Character wer, String text, boolean wichtig) {
        if (welt != w) { welt = w; ruhe = 0; for (Blase b : blasen) b.wer = null; }
        if (wichtig) ch.blockcity.netz.Netz.gesagt(wer, text);
        if (!wichtig && ruhe > 0 || wer.dead || w.player.dead) return false;
        float weit = wichtig ? 30f : 13f;
        if (wer.pos.dst2(w.player.pos) > weit * weit) return false;
        Blase frei = null;
        for (Blase b : blasen) if (b.wer == wer) { if (b.wichtig && !wichtig) return false; frei = b; break; }
        if (frei == null) for (Blase b : blasen) if (b.wer == null) { frei = b; break; }
        if (frei == null) { if (!wichtig) return false; for (Blase b : blasen) if (frei == null || !b.wichtig && frei.wichtig || b.wichtig == frei.wichtig && b.zeit > frei.zeit) frei = b; }
        if (!wichtig && !NpcNav.canSee(w.city, w.camera.cam.position.x, w.camera.cam.position.y, w.camera.cam.position.z, wer.pos.x, wer.pos.y + 1.6f, wer.pos.z)) return false;
        frei.wer = wer; frei.wichtig = wichtig; frei.zeit = 0; frei.zeilen = umbruch(text, frei.zeile);
        frei.dauer = 1.7f + text.length() * 0.055f;
        ruhe = Math.max(ruhe, wichtig ? 3f : 10f);
        letzter = text;
        return true;
    }

    public static boolean redet(Character wer) { for (Blase b : blasen) if (b.wer == wer) return true; return false; }

    /** Teilt den Text in Zeilen von höchstens {@value #BREIT} Zeichen und gibt ihre Zahl zurück. */
    static int umbruch(String text, String[] aus) {
        text = ch.blockcity.ui.Sprache.t(text);
        int n = 0, start = 0;
        while (start < text.length() && n < aus.length) {
            int ende = Math.min(text.length(), start + BREIT);
            if (ende < text.length()) { int leer = text.lastIndexOf(' ', ende); if (leer > start) ende = leer; }
            if (n == aus.length - 1) ende = text.length();
            aus[n++] = text.substring(start, ende);
            start = ende;
            while (start < text.length() && text.charAt(start) == ' ') start++;
        }
        return n;
    }

    @Override
    public void draw(GameWorld w, Hud hud) {
        if (welt != w || w.paused) return;
        float dt = Math.min(0.05f, com.badlogic.gdx.Gdx.graphics.getDeltaTime());
        ruhe -= dt;
        boolean zeigen = !hud.hideHud && !MenuUi.isOpen() && !hud.showBigMap && !w.player.dead, offen = false;
        for (Blase b : blasen) {
            if (b.wer == null) continue;
            b.zeit += dt;
            if (b.zeit > b.dauer || b.wer.dead || b.wer.removed || b.wer.vehicle != null) { b.wer = null; continue; }
            if (!zeigen) continue;
            Vector3 cam = w.camera.cam.position, blick = w.camera.cam.direction;
            v.set(b.wer.pos).add(0, 2.22f * b.wer.groesse + (b.wer.sitPose ? -0.35f : 0f), 0);
            if ((v.x - cam.x) * blick.x + (v.y - cam.y) * blick.y + (v.z - cam.z) * blick.z < 0.6f) continue;
            w.camera.cam.project(v, 0, 0, hud.W(), hud.H());
            if (v.x < 0 || v.x > hud.W() || v.y < 0 || v.y > hud.H() * 1.1f) continue;
            if (!offen) { offen = true; hud.begin(); hud.batch.begin(); }
            zeichnen(hud, b);
        }
        if (offen) { hud.batch.setColor(1, 1, 1, 1); hud.batch.end(); }
    }

    private void zeichnen(Hud hud, Blase b) {
        int px = PixelFont.px(hud.scale, 0.95f);
        float pad = 5 * px, zh = 10 * px, breit = 0;
        for (int i = 0; i < b.zeilen; i++) breit = Math.max(breit, hud.pf.width(b.zeile[i], px));
        float auf = Math.min(1f, b.zeit * 7f), weg = Math.min(1f, (b.dauer - b.zeit) * 5f), a = Math.min(auf, weg);
        float bw = breit + 2 * pad, bh = b.zeilen * zh - 3 * px + 2 * pad;
        float x = Math.round(Math.max(4 * px, Math.min(hud.W() - bw - 4 * px, v.x - bw / 2))), y = Math.round(Math.min(hud.H() - bh - 4 * px, v.y + 6 * px + (1f - auf) * -6 * px));
        TextureRegion r = hud.pf.weiss();
        // Dunkler Rand, helle Fläche, Ecken ausgespart und ein Zipfel zum Kopf
        hud.batch.setColor(0.08f, 0.09f, 0.12f, 0.85f * a);
        hud.batch.draw(r, x - px, y, bw + 2 * px, bh); hud.batch.draw(r, x, y - px, bw, bh + 2 * px);
        float zx = Math.max(x + 3 * px, Math.min(x + bw - 8 * px, v.x - 2 * px));
        hud.batch.draw(r, zx - px, y - 4 * px, 6 * px, 3 * px); hud.batch.draw(r, zx, y - 6 * px, 4 * px, 2 * px);
        if (b.wichtig) hud.batch.setColor(1f, 0.95f, 0.78f, a); else hud.batch.setColor(0.98f, 0.98f, 0.96f, a);
        hud.batch.draw(r, x, y, bw, bh); hud.batch.draw(r, zx, y - 3 * px, 4 * px, 3 * px); hud.batch.draw(r, zx + px, y - 5 * px, 2 * px, 2 * px);
        c.set(0.1f, 0.11f, 0.15f, 1f);
        for (int i = 0; i < b.zeilen; i++) hud.pf.draw(hud.batch, b.zeile[i], x + pad, y + bh - pad - i * zh, px, c, a);
    }
}
