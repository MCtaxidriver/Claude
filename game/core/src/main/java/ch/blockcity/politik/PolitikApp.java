package ch.blockcity.politik;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;

/** Handy-App POLITIK: Abstimmung mit Spenden, Ämter mit Gesetzen und die Lage in der Welt. */
public final class PolitikApp extends PhoneApp {
    private static final String[] TAB = {"ABSTIMMUNG", "AMT", "GESETZE", "WELT"}; private static final int[] BETRAG = {1000, 10000, 100000, 1000000};
    private static final Color BLAU = new Color(.55f, .8f, 1, 1);
    private int tab, betrag = 1, sektor, wahl = -1; private float x, y, w, h, m; private Hud hud; private Politik q;
    @Override public String title() { return "POLITIK"; }
    @Override public boolean gross() { return true; }
    private void kasten(float a, float b, float c, float d) { box(hud, a, b, c, d, .16f, .21f, .29f, 1); }
    private void k(float a, float b, float c, float d, String t, boolean an, int id) { btn(hud, a, b, c, d, t, .8f, an ? .18f : .2f, an ? .46f : .22f, an ? .38f : .26f, id); }
    private void balken(float a, float b, float c, float d, float t, float r, float g, float bl) { box(hud, a, b, c, d, .7f, .25f, .22f, 1); if (t > .01f) box(hud, a, b, c * Math.min(1, t), d, r, g, bl, 1); }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        this.hud = hud; q = Politik.get(world); m = Math.max(m, hud.textHeight(.7f) * 1.12f); this.m = m; this.x = x + m; this.w = w - 2 * m; this.y = y + m * 1.6f; this.h = h - m * 2.4f;
        float th = m * 3; for (int i = 0; i < TAB.length; i++) btn(hud, this.x + i * this.w / 4, this.y + this.h - th, this.w / 4 - m * .3f, th, TAB[i], .85f, i == tab ? .75f : .16f, i == tab ? .5f : .2f, i == tab ? .12f : .28f, i); this.h -= th + m * .6f;
        switch (tab) { case 0 -> abstimmung(); case 1 -> amt(); case 2 -> gesetze(); default -> welt(); }
    }
    private void abstimmung() {
        Politik.Vorlage v = q.aktuell(); float o = y + h; kasten(x, o - m * 9, w, m * 9); fit(hud, v.titel, x + m, o - m * .7f, w * .7f, 1.4f, GOLD, 0); fit(hud, "IN " + q.in + (q.in == 1 ? " MONAT" : " MONATEN"), x + w - m, o - m * .9f, w * .25f, .9f, BLAU, 2);
        absatz(v.text, x + m, o - m * 3.6f, w - 2 * m, .75f, WHITE); fit(hud, "BEI JA: " + v.folge.toUpperCase(java.util.Locale.ROOT), x + m, o - m * 7.1f, w - 2 * m, .75f, GRAY, 0);
        float u = q.umfrage(), by = o - m * 13; fit(hud, "UMFRAGE", x, o - m * 9.7f, w * .3f, .7f, GRAY, 0); balken(x, by, w, m * 1.9f, u, .25f, .62f, .35f); fit(hud, "JA " + Math.round(u * 100) + " %", x + m * .5f, by + m * 1.5f, w * .3f, .9f, WHITE, 0); fit(hud, "NEIN " + Math.round(100 - u * 100) + " %", x + w - m * .5f, by + m * 1.5f, w * .3f, .9f, WHITE, 2);
        fit(hud, "DEINE SPENDEN: JA " + MenuUi.chf((int) q.jaGeld) + ", NEIN " + MenuUi.chf((int) q.neinGeld), x, by - m * .7f, w, .75f, GRAY, 0);
        float ky = by - m * 5.6f, bh = m * 3.4f; for (int i = 0; i < 4; i++) btn(hud, x + i * w / 4, ky, w / 4 - m * .3f, bh * .8f, MenuUi.chf(BETRAG[i]), .8f, i == betrag ? .5f : .16f, i == betrag ? .34f : .2f, i == betrag ? .1f : .28f, 10 + i);
        boolean geld = world.money >= BETRAG[betrag]; k(x, ky - bh * 1.15f, w * .495f, bh, "FÜR JA SPENDEN", geld, 20); btn(hud, x + w * .505f, ky - bh * 1.15f, w * .495f, bh, "FÜR NEIN SPENDEN", .8f, geld ? .5f : .22f, geld ? .24f : .22f, geld ? .22f : .26f, 21);
        if (!q.letzte.isEmpty()) fit(hud, "ZULETZT: " + q.letzte, x, ky - bh * 1.15f - m * .7f, w, .7f, GRAY, 0);
    }
    private void absatz(String t, float a, float b, float c, float gr, Color f) { String z = ""; for (String s : t.toUpperCase(java.util.Locale.ROOT).split(" ")) { String n = z.isEmpty() ? s : z + " " + s; if (hud.textWidth(n, gr) > c) { hud.drawText(z, a, b, gr, f, 0); b -= hud.textHeight(gr) * 1.5f; z = s; } else z = n; } hud.drawText(z, a, b, gr, f, 0); }
    private void amt() {
        float o = y + h; kasten(x, o - m * 8, w, m * 8); fit(hud, "DEIN AMT", x + m, o - m * .7f, w * .4f, .7f, GRAY, 0); fit(hud, Politik.AMT[q.amt], x + m, o - m * 2.2f, w * .6f, 1.3f, GOLD, 0); if (q.amt > 0) fit(hud, "NEUWAHL IN " + q.amtBis + " MONATEN, LOHN " + MenuUi.chf(Politik.LOHN[q.amt]), x + w - m, o - m * 2.3f, w * .4f, .75f, BLAU, 2);
        fit(hud, "BELIEBTHEIT " + Math.round(q.beliebt) + " VON 100", x + m, o - m * 4.6f, w * .5f, .75f, WHITE, 0); box(hud, x + m, o - m * 7.3f, w - 2 * m, m * 1.2f, .06f, .08f, .1f, 1); box(hud, x + m, o - m * 7.3f, (w - 2 * m) * q.beliebt / 100, m * 1.2f, .3f, .7f, .4f, 1);
        for (int i = 1; i < 4; i++) box(hud, x + m + (w - 2 * m) * Politik.BRAUCHT[i] / 100, o - m * 7.5f, m * .25f, m * 1.6f, 1, .85f, .25f, 1);
        float zh = m * 3.4f, z = o - m * 8.8f; for (int i = 1; i < 4; i++) { z -= zh; boolean da = q.amt >= i; box(hud, x, z + m * .25f, w, zh - m * .25f, da ? .14f : .16f, da ? .36f : .21f, da ? .26f : .29f, 1); fit(hud, Politik.AMT[i], x + m, z + zh * .68f, w * .4f, .9f, WHITE, 0); fit(hud, da ? "ERREICHT" : "AB " + Politik.BRAUCHT[i] + " BELIEBTHEIT, WAHLKAMPF " + MenuUi.chf(Politik.KOSTET[i]), x + w - m, z + zh * .65f, w * .55f, .75f, da ? GREEN : GRAY, 2); }
        float bh = m * 3.6f; k(x, z - bh - m * .6f, w * .495f, bh, q.amt >= 3 ? "GANZ OBEN" : q.kandidiert ? "WAHL IN " + q.in + " MONATEN" : "KANDIDIEREN", q.darfKandidieren(), 30); k(x + w * .505f, z - bh - m * .6f, w * .495f, bh, "QUARTIERFEST " + MenuUi.chf(q.festPreis()), world.money >= q.festPreis(), 31);
        fit(hud, "BELIEBT WIRST DU MIT FESTEN, GEWONNENEN ABSTIMMUNGEN UND FOTOS AM GIPFELTREFFEN. STERNE UND BUSSEN SCHADEN.", x, z - bh - m * 1.3f, w, .65f, GRAY, 0);
    }
    private void gesetze() {
        float o = y + h; fit(hud, "MACHTPUNKTE " + q.macht + " VON " + (q.amt == 0 ? 0 : 6 + q.amt * 2) + ", JEDEN MONAT +" + q.amt, x, o - m * .3f, w * .6f, .85f, GOLD, 0);
        if (wahl >= 0) { fit(hud, (String) Politik.GESETZ[wahl][0] + ": WELCHE BRANCHE?", x, o - m * 2.2f, w, 1, WHITE, 0); float zh = (h - m * 8) / 5; for (int i = 0; i < Markt.N; i++) k(x + i % 2 * w * .505f, o - m * 4 - (i / 2 + 1) * zh, w * .495f, zh * .88f, Markt.BRANCHE[i], true, 60 + i); k(x, y, w, m * 3, "ZURÜCK", true, 59); return; }
        float zh = (h - m * 2) / Politik.GESETZ.length; for (int i = 0; i < Politik.GESETZ.length; i++) { Object[] g = Politik.GESETZ[i]; float z = o - m * 1.8f - (i + 1) * zh; boolean an = q.amt >= (Integer) g[3] && q.macht >= (Integer) g[2]; kasten(x, z + zh * .06f, w, zh * .88f); fit(hud, (String) g[0], x + m, z + zh * .82f, w * .5f, .9f, an ? WHITE : GRAY, 0); fit(hud, (String) g[1] + (q.amt < (Integer) g[3] ? ", AB " + Politik.AMT[(Integer) g[3]] : ""), x + m, z + zh * .38f, w * .6f, .65f, GRAY, 0); k(x + w * .76f, z + zh * .14f, w * .23f, zh * .72f, g[2] + " MACHT", an, 40 + i); }
    }
    private void welt() {
        Markt k = Markt.get(world); float o = y + h, zh = (h - m * 6.4f) / (Markt.N + 1); fit(hud, "LEITZINS " + Markt.prozent(k.leitzins) + "   TEUERUNG " + Markt.prozent(k.teuerung) + "   STEUER " + Math.round(k.steuer * 100) + " %   KONJUNKTUR " + Math.round(k.konjunktur * 100) + " %", x, o - m * .3f, w, .8f, GOLD, 0);
        o -= m * 2; String[] kopf = {"BRANCHE", "NACHFRAGE", "FÖRDERUNG", "EXPORT"}; float[] sp = {0, .52f, .74f, 1}; for (int i = 0; i < 4; i++) fit(hud, kopf[i], x + (i == 0 ? m : 0) + (w - m) * sp[i], o - zh * .2f, w * .3f, .65f, GRAY, i == 0 ? 0 : 2);
        for (int i = 0; i < Markt.N; i++) { float z = o - (i + 2) * zh; if (i % 2 == 0) kasten(x, z, w, zh); float t = z + zh * .5f + hud.textHeight(.8f) / 2; fit(hud, Markt.BRANCHE[i], x + m, t, w * .4f, .8f, WHITE, 0); fit(hud, Math.round(k.nachfrage[i] * 100) + " %", x + (w - m) * sp[1], t, w * .2f, .8f, k.nachfrage[i] >= 1 ? GREEN : RED, 2); fit(hud, k.foerderung[i] > 0 ? "+" + Math.round(k.foerderung[i] * 100) + " %" : "-", x + (w - m) * sp[2], t, w * .2f, .8f, k.foerderung[i] > 0 ? GREEN : GRAY, 2); fit(hud, k.sperre[i] > 0 ? "GESPERRT, " + k.sperre[i] + " MT" : "FREI", x + (w - m) * sp[3], t, w * .24f, .8f, k.sperre[i] > 0 ? RED : GRAY, 2); }
        k(x, y, w, m * 3.4f, "ROUTE ZUM GIPFELTREFFEN WELTAPERO", true, 50);
    }
    @Override protected void press(int id) {
        if (id < 4) { tab = id; wahl = -1; } else if (id < 14) betrag = id - 10; else if (id == 20 || id == 21) { if (world.money < BETRAG[betrag]) say("ZU WENIG GELD", 2); else { q.spende(id == 20, BETRAG[betrag]); say("DANKE FÜR DIE SPENDE", 2); } }
        else if (id == 30) say(q.kandidieren(), 3); else if (id == 31) say(q.fest(), 3); else if (id == 50) routeZumLaden(Weltapero.get(world).poi()); else if (id == 59) wahl = -1;
        else if (id >= 60) { say(q.gesetz(wahl, id - 60), 3); wahl = -1; } else if (id >= 40) { int g = id - 40; if ((Integer) Politik.GESETZ[g][4] == 1 && q.amt >= (Integer) Politik.GESETZ[g][3] && q.macht >= (Integer) Politik.GESETZ[g][2]) wahl = g; else say(q.gesetz(g, 0), 3); }
    }
}
