package ch.blockcity.activities;

import ch.blockcity.minigames.Minigames;
import ch.blockcity.missions.Berufe;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.ui.Icons;

/** Handy-App BERUFE: alle ehrlichen Berufe mit Stufe, Fortschritt und Lohn. Eine Schicht beginnt mit einem Tipp. */
public final class BerufeApp extends PhoneApp {
    private static final int START = 10, FEIERABEND = 1;

    @Override public String title() { return "BERUFE"; }
    @Override public boolean gross() { return true; }
    @Override public void onOpen() { super.onOpen(); Berufe.neuLaden(); }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        float th = hud.textHeight(1);
        MissionSystem ms = MissionSystem.get(world);
        boolean laeuft = ms != null && ms.active != null;
        fit(hud, laeuft ? "LÄUFT: " + ms.active.title.toUpperCase(java.util.Locale.ROOT) : "MIT JEDER STUFE 10 % MEHR LOHN", x + m, y + h - m * .8f, w * .66f, .95f, GOLD, 0);
        if (laeuft) btn(hud, x + w - m - w * .28f, y + h - m * .6f - th * 2, w * .28f, th * 2.1f, "BEENDEN", .85f, .55f, .22f, .22f, FEIERABEND);
        float oben = y + h - m - th * 2.4f, g = m * .5f;
        int spalten = 3, zeilen = (Berufe.N + spalten - 1) / spalten;
        float kw = (w - 2 * m - (spalten - 1) * g) / spalten, kh = (oben - y - m - (zeilen - 1) * g) / zeilen, ic = Math.min(kh * .62f, kw * .22f);
        for (int i = 0; i < Berufe.N; i++) {
            float kx = x + m + (i % spalten) * (kw + g), ky = oben - (i / spalten + 1) * kh - (i / spalten) * g;
            int f = Berufe.FARBE[i];
            float r = (f >> 16 & 255) / 255f, gr = (f >> 8 & 255) / 255f, b = (f & 255) / 255f;
            box(hud, kx, ky, kw, kh, .15f, .19f, .27f, 1);
            box(hud, kx + g, ky + kh - g - ic, ic, ic, r, gr, b, 1);
            float tx = kx + ic + g * 2, tb = kw - ic - g * 3;
            fit(hud, Berufe.NAME[i].toUpperCase(java.util.Locale.ROOT), tx, ky + kh - g, tb, .85f, WHITE, 0);
            fit(hud, Berufe.STUFE[Berufe.stufe(i)], tx, ky + kh - g - th * 1.35f, tb, .7f, GOLD, 0);
            // Fortschritt zur nächsten Stufe
            float by = ky + g * .7f, bh = Math.max(3, kh * .07f), knopf = kw * .4f;
            box(hud, kx + g, by, kw - knopf - g * 3, bh, .06f, .08f, .11f, 1);
            box(hud, kx + g, by, (kw - knopf - g * 3) * Berufe.fortschritt(i), bh, .3f, .8f, .4f, 1);
            int fehlt = Berufe.fehlt(i);
            fit(hud, fehlt > 0 ? "NOCH " + fehlt : "HÖCHSTE STUFE", kx + g, by + bh + th * .95f, kw - knopf - g * 3, .6f, GRAY, 0);
            btn(hud, kx + kw - knopf - g, ky + g * .7f, knopf, Math.min(kh * .42f, th * 2), "STARTEN", .7f, laeuft ? .27f : .16f, laeuft ? .3f : .55f, laeuft ? .34f : .3f, START + i);
        }
        hud.batch.flush();
        Icons.start(hud);
        for (int i = 0; i < Berufe.N; i++) {
            float kx = x + m + (i % spalten) * (kw + g), ky = oben - (i / spalten + 1) * kh - (i / spalten) * g;
            Icons.draw(hud.shapes, Berufe.ICON[i], kx + g + ic / 2, ky + kh - g - ic / 2, ic * .85f);
        }
        Icons.ende(hud);
    }

    @Override protected void press(int id) {
        MissionSystem ms = MissionSystem.get(world);
        if (ms == null || world.player.dead) return;
        if (id == FEIERABEND) { ms.cancelActive(); return; }
        if (id < START || id >= START + Berufe.N) return;
        if (ms.active != null) { say("Beende zuerst, was gerade läuft", 2.5f); return; }
        if (Minigames.get(world).isBusy()) { say("Es läuft schon eine Aktivität", 2.5f); return; }
        if (world.city.fremd != null) { say("Hier oben gibt es keine Arbeit", 2.5f); return; }
        closePhone.run();
        Berufe.starte(world, id - START);
    }
}
