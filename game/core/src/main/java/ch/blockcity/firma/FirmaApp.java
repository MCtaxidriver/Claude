package ch.blockcity.firma;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.economy.Boerse;
import ch.blockcity.economy.Grundbuch;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.home.HomeSystem;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;

/** Handy-App FIRMA: gründen, wachsen oder kassieren, Geld hinein und heraus. Alles andere steckt hinter PROFI. */
public final class FirmaApp extends PhoneApp {
    private static final String[] TAB = {"ÜBERSICHT", "PRODUKTE", "LEUTE", "FORSCHUNG", "BAUTEN", "FINANZEN", "KONZERN", "BESITZ", "TEAM"};
    private static final int T0 = 0, NEU = 20, A = 100, SELBST = 800, E = 810;
    private int tab, seite, sektor, farbe, v = 1, h, platz, kapital = 1, teil = 10; private boolean sicher, profi; private int betrag = 2;
    private static final int[] KAPITAL = {100000, 250000, 500000, 1000000, 5000000, 25000000};
    private static final Color BLAU = new Color(.55f, .8f, 1, 1);
    private float x, y, w, hh, m; private Hud hud; private Firma f;

    @Override public String title() { return "FIRMA"; }
    @Override public boolean gross() { return true; }
    @Override public boolean back() { if (!profi) return false; profi = false; return true; }
    private static final int[] BETRAG = {1000, 10000, 100000, 1000000, 10000000, 100000000};
    @Override public void onOpen() { super.onOpen(); sicher = profi = false; f = Firma.get(world); if (f != null) freierPlatz(); }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        this.hud = hud; f = Firma.get(world); this.x = x + m; this.y = y + m * .8f; this.w = w - 2 * m; hh = h - m * 1.4f; this.m = m = Math.max(m, hud.textHeight(.7f) * 1.12f);
        // Oben die Reiter für bis zu vier Firmen
        Firma e = Firma.erste(world); int n = 0, frei = -1; boolean reif = false; for (int i = 0; i < Firma.PLAETZE; i++) { Firma q = e.konzern[i]; if (q.da) { n++; reif |= q.monat >= 12; } else if (frei < 0) frei = i; } if (!reif && f.da) frei = -1; int zeigen = n + (frei >= 0 ? 1 : 0);
        if (zeigen > 1) { float rh = m * 2, rw = this.w / zeigen; int k = 0; for (int i = 0; i < Firma.PLAETZE; i++) { Firma q = e.konzern[i]; if (!q.da && i != frei) continue; boolean an = i == e.gewaehlt; int c0 = q.da ? Firma.FARBEN[q.farbe % 8] : 0x303848; float k0 = an ? 300f : 620f; btn(hud, this.x + k++ * rw, this.y + hh - rh, rw - m * .3f, rh, q.da ? q.name + "  " + Firma.chf(q.wert()) : "+ NEUE FIRMA", .72f, (c0 >> 16 & 255) / k0, (c0 >> 8 & 255) / k0, (c0 & 255) / k0, 900 + i); } hh -= rh + m * .5f; }
        if (!f.da) { gruendung(); return; } if (!profi) { einfach(); return; }
        float lw = this.w * .17f, th = hh / TAB.length;
        for (int i = 0; i < TAB.length; i++) { boolean an = i == tab, ruf = i == 1 && f.angebot != null; btn(hud, this.x, this.y + hh - (i + 1) * th + th * .06f, lw, th * .88f, TAB[i], .75f, an ? .75f : ruf ? .2f : .16f, an ? .5f : ruf ? .55f : .2f, an ? .12f : ruf ? .45f : .28f, T0 + i); }
        this.x += lw + m * .6f; this.w -= lw + m * .6f;
        float kopf = m * 2.1f; int c = Firma.FARBEN[f.farbe % 8]; box(hud, this.x, this.y + hh - kopf * .86f, m * .5f, kopf * .72f, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
        fit(hud, f.name, this.x + m, this.y + hh - m * .25f, this.w * .42f, 1, GOLD, 0); fit(hud, "KASSE " + Firma.chf(f.kasse), this.x + this.w, this.y + hh - m * .25f, this.w * .3f, 1, f.kasse < 0 ? RED : GREEN, 2);
        btn(hud, this.x + this.w * .44f, this.y + hh - kopf * .86f, this.w * .25f, kopf * .8f, f.modus == Firma.SELBER ? "DU FÜHRST SELBER" : "FÜHRT SICH SELBST", .7f, f.modus == Firma.SELBER ? .55f : .16f, .4f, f.modus == Firma.SELBER ? .12f : .3f, SELBST);
        hh -= kopf;
        if (f.meldungT > 0 && !f.meldung.isEmpty()) { msg = f.meldung; msgTime = Math.max(msgTime, .1f); f.meldungT -= com.badlogic.gdx.Gdx.graphics.getDeltaTime(); }
        switch (tab) { case 0 -> uebersicht(); case 1 -> produkte(); case 2 -> leute(); case 3 -> forschung(); case 4 -> bauten(); case 5 -> finanzen(); case 6 -> konzern(); case 7 -> besitz(); default -> team(); }
    }

    // ---------------------------------------------------------------- Bausteine
    private float o() { return y + hh; }
    private void kasten(float a, float b, float c, float d) { box(hud, a, b, c, d, .16f, .21f, .29f, 1); }
    private void wert(float a, float b, float c, float d, String was, String zahl, Color f) { kasten(a, b, c, d); fit(hud, was, a + m * .4f, b + d - m * .25f, c - m * .8f, .6f, GRAY, 0); fit(hud, zahl, a + c - m * .4f, b + d * .5f, c - m * .8f, 1, f, 2); }
    private void balken(float a, float b, float c, float d, float t, float r, float g, float bl) { box(hud, a, b, c, d, .06f, .08f, .1f, 1); if (t > .01f) box(hud, a, b, c * Math.min(1, t), d, r, g, bl, 1); }
    private void k(float a, float b, float c, float d, String t, boolean an, int id) { btn(hud, a, b, c, d, t, .75f, an ? .18f : .2f, an ? .46f : .22f, an ? .38f : .26f, id); }
    private void rot(float a, float b, float c, float d, String t, boolean an, int id) { btn(hud, a, b, c, d, t, .75f, an ? .5f : .22f, an ? .24f : .22f, an ? .22f : .26f, id); }
    private void saeulen(float a, float b, float c, float d, double[] v) {
        kasten(a, b, c, d); double max = 1, min = 0; for (double q : v) { max = Math.max(max, q); min = Math.min(min, q); }
        float null0 = b + d * .08f + (float) (-min / (max - min)) * d * .8f, bw = (c - m * .6f) / v.length;
        for (int i = 0; i < v.length; i++) { float hoch = (float) (v[i] / (max - min)) * d * .8f; if (Math.abs(hoch) < 1) continue; box(hud, a + m * .3f + i * bw, Math.min(null0, null0 + hoch), bw * .8f, Math.abs(hoch), v[i] > 0 ? .25f : .75f, v[i] > 0 ? .65f : .28f, v[i] > 0 ? .4f : .24f, 1); }
    }

    // ---------------------------------------------------------------- Gründen
    private void gruendung() {
        fit(hud, "FIRMA GRÜNDEN: WAS SOLL SIE HERSTELLEN?", x, o(), w * .66f, 1.05f, GOLD, 0); fit(hud, "DU HAST " + MenuUi.chf(world.money), x + w, o(), w * .3f, .8f, GREEN, 2);
        float unten = y + m * 7.4f, oben = o() - m * 2.2f, g = m * .4f, bw = (w - 4 * g) / 5, bh = (oben - unten - g) / 2; for (int i = 0; i < Markt.N; i++) { float bx = x + i % 5 * (bw + g), by = oben - (i / 5 + 1) * bh - i / 5 * g; boolean an = i == sektor; box(hud, bx, by, bw, bh, an ? .75f : .16f, an ? .5f : .21f, an ? .12f : .29f, 1); fit(hud, Markt.BRANCHE[i], bx + bw / 2, by + bh * .72f, bw * .92f, 1, WHITE, 1); fit(hud, Firma.PRODUKT[i][0], bx + bw / 2, by + bh * .4f, bw * .92f, .7f, an ? WHITE : GRAY, 1); region(bx, by, bw, bh, NEU + i); }
        float zy = y + m * 4.2f, zh = m * 2.7f; int c = Firma.FARBEN[farbe]; fit(hud, "NAME", x, zy + zh * .5f + hud.textHeight(.75f) / 2, w * .07f, .75f, GRAY, 0); box(hud, x + w * .08f, zy, w * .27f, zh, (c >> 16 & 255) / 400f, (c >> 8 & 255) / 400f, (c & 255) / 400f, 1); fit(hud, Firma.stil(v, h), x + w * .215f, zy + zh * .5f + hud.textHeight(1) / 2, w * .25f, 1, WHITE, 1); k(x + w * .36f, zy, w * .14f, zh, "ANDERER", true, NEU + 11);
        fit(hud, "STARTGELD", x + w * .54f, zy + zh * .5f + hud.textHeight(.75f) / 2, w * .11f, .75f, GRAY, 0); k(x + w * .66f, zy, w * .07f, zh, "-", kapital > 0, NEU + 12); fit(hud, MenuUi.chf(KAPITAL[kapital]), x + w * .83f, zy + zh * .5f + hud.textHeight(1) / 2, w * .18f, 1, KAPITAL[kapital] <= world.money ? WHITE : RED, 1); k(x + w * .93f, zy, w * .07f, zh, "+", kapital < KAPITAL.length - 1, NEU + 14);
        boolean geht = KAPITAL[kapital] <= world.money; btn(hud, x, y, w, m * 3.4f, geht ? "GRÜNDEN" : "DU BRAUCHST " + MenuUi.chf(KAPITAL[kapital]), 1.15f, geht ? .2f : .3f, geht ? .6f : .24f, geht ? .35f : .24f, NEU + 15);
    }

    // ---------------------------------------------------------------- Die einfache Seite
    private void einfach() {
        float y = this.y + m * .9f, g = m * .55f, o = o(), kw = (w - 2 * g) / 3, kh = hh * .2f; int c = Firma.FARBEN[f.farbe % 8]; box(hud, x, o - m * 1.9f, m * .6f, m * 1.7f, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1); fit(hud, f.name, x + m * 1.1f, o - m * .2f, w * .3f, 1.15f, GOLD, 0);
        fit(hud, f.modus == Firma.SELBER ? "DU FÜHRST SIE SELBER, UNTER PROFI" : f.lage(), x + w, o - m * .35f, w * .62f, .8f, f.kasse < 0 ? RED : WHITE, 2); o -= m * 2.5f; double gw = f.gewinn[23];
        wert(x, o - kh, kw, kh, "FIRMENWERT", Firma.chf(f.wert()), GOLD); wert(x + kw + g, o - kh, kw, kh, "GEWINN IM MONAT", Firma.chf(gw), gw >= 0 ? GREEN : RED); wert(x + 2 * (kw + g), o - kh, kw, kh, "IN DER KASSE", Firma.chf(f.kasse), f.kasse >= 0 ? GREEN : RED); o -= kh + g;
        float zh = m * 2.5f, bh = m * 2.9f, rest = o - y - zh - 2 * bh - 3 * g; if (rest > m * 3) { saeulen(x, o - rest, w, rest, f.gewinn); fit(hud, "GEWINN, 24 MONATE", x + m * .5f, o - m * .2f, w * .4f, .55f, GRAY, 0); o -= rest + g; }
        boolean wa = f.modus == Firma.WACHSEN, ka = f.modus == Firma.KASSIEREN; btn(hud, x, o - bh, (w - g) / 2, bh, wa ? "WÄCHST UND BAUT AUS" : "WACHSEN", 1, wa ? .2f : .16f, wa ? .55f : .21f, wa ? .3f : .3f, E); btn(hud, x + (w + g) / 2, o - bh, (w - g) / 2, bh, ka ? "ZAHLT DIR DEN GEWINN AUS" : "KASSIEREN", 1, ka ? .75f : .16f, ka ? .5f : .21f, ka ? .12f : .3f, E + 1); o -= bh + g;
        double max = Math.max(0, f.kasse) * f.meinAnteil(); int b = BETRAG[betrag]; k(x, o - bh, w * .29f, bh, "EINZAHLEN", world.money >= b, E + 2); k(x + w * .31f, o - bh, w * .07f, bh, "-", betrag > 0, E + 3); fit(hud, MenuUi.chf(b), x + w * .5f, o - bh * .5f + hud.textHeight(1) / 2, w * .22f, 1, WHITE, 1); k(x + w * .62f, o - bh, w * .07f, bh, "+", betrag < BETRAG.length - 1, E + 4); k(x + w * .71f, o - bh, w * .29f, bh, "ABHEBEN", max >= b, E + 5); o -= bh + g;
        float q = (w - 2 * g) / 3; btn(hud, x, y, q, zh, sicher ? "WIRKLICH? NOCHMALS TIPPEN" : "FIRMA VERKAUFEN", .75f, sicher ? .7f : .3f, .18f, .18f, E + 6); btn(hud, x + q + g, y, q, zh, f.teilhaber.size > 1 ? "TEILHABER: " + f.teilhaber.size : "MIT FREUNDEN TEILEN", .75f, .16f, .24f, .36f, E + 7); btn(hud, x + 2 * (q + g), y, q, zh, "PROFI", .75f, .16f, .24f, .36f, E + 8);
        if (f.meldungT > 0 && !f.meldung.isEmpty()) { msg = f.meldung; msgTime = Math.max(msgTime, .1f); f.meldungT -= com.badlogic.gdx.Gdx.graphics.getDeltaTime(); }
    }
    private void einfachTippen(int a) {
        int b = BETRAG[betrag]; if (a != 6) sicher = false; switch (a) { case 0, 1 -> f.tu("MODUS", a, 0); case 2 -> { if (world.spendMoney(b, "Einlage in " + f.name)) f.tu("EINLAGE", 0, b); else say("SO VIEL HAST DU NICHT", 2); } case 3 -> betrag = Math.max(0, betrag - 1); case 4 -> betrag = Math.min(BETRAG.length - 1, betrag + 1); case 5 -> f.tu("ENTNAHME", 0, b); case 6 -> { if (f.gastgeber != 0) say("DAS KANN NUR, WER SIE GEGRÜNDET HAT", 2.5f); else if (sicher) { f.aufloesen(); sicher = false; } else sicher = true; } case 7 -> { profi = true; tab = 8; } default -> { profi = true; tab = 0; } }
    }

    // ---------------------------------------------------------------- Übersicht
    private void uebersicht() {
        float g = m * .4f, kw = (w - 2 * g) / 3, kh = hh * .2f, oy = o();
        double gw = f.gewinn[23]; wert(x, oy - kh, kw, kh, "GEWINN LETZTER MONAT", Firma.chf(gw), gw >= 0 ? GREEN : RED); wert(x + kw + g, oy - kh, kw, kh, "FIRMENWERT", Firma.chf(f.wert()), GOLD); wert(x + 2 * (kw + g), oy - kh, kw, kh, "DEIN ANTEIL", Math.round(f.meinAnteil() * 100 * (1 - f.frei)) + " %", WHITE);
        oy -= kh + g; saeulen(x, oy - hh * .26f, w * .6f, hh * .26f, f.gewinn); fit(hud, "GEWINN, 24 MONATE", x + m * .5f, oy - m * .2f, w * .4f, .55f, GRAY, 0);
        float rx = x + w * .6f + g, rw = w * .4f - g; kasten(rx, oy - hh * .26f, rw, hh * .26f); String[] t = {"STIMMUNG", "RUF", "ARBEITSTEMPO"}; float[] q = {f.moral / 100, f.ruf / 100, f.eifer() / 1.2f};
        for (int i = 0; i < 3; i++) { float yy = oy - hh * .26f + (2 - i) * hh * .083f + m * .4f; fit(hud, t[i], rx + m * .4f, yy + m * .9f, rw * .4f, .6f, GRAY, 0); balken(rx + rw * .46f, yy + m * .1f, rw * .5f, m * .8f, q[i], q[i] > .55f ? .25f : .8f, q[i] > .55f ? .65f : .4f, .3f); }
        oy -= hh * .26f + g; float uh = oy - y - m * 1.2f, zh = uh / 5; String[] was = new String[5]; Color[] fa = new Color[5]; int n = 0;
        if (f.angebot != null) { was[n] = "ANFRAGE VON " + f.angebot.kunde + ", SIEHE PRODUKTE"; fa[n++] = GOLD; }
        if (f.leute[0] < f.maxLeute(0)) { was[n] = (f.maxLeute(0) - f.leute[0]) + " PLÄTZE AN DEN LINIEN SIND LEER"; fa[n++] = RED; }
        double wa = 0; for (Firma.Sparte s : f.sparten) wa += s.lager * Firma.stueckpreis(s); if (wa > f.lagerPlatz() * .7 && n < 5) { was[n] = "DAS LAGER IST VOLL: MEHR VERKAUF, WERBUNG ODER TIEFERER PREIS"; fa[n++] = RED; }
        if (f.leute[3] * 14 < f.alle() && n < 5) { was[n] = "ZU WENIG VERWALTUNG, ES HERRSCHT CHAOS"; fa[n++] = RED; }
        if (f.leute[1] == 0 && n < 5) { was[n] = f.bau[Firma.LABOR] == 0 ? "KEIN LABOR: OHNE FORSCHUNG VERALTET DEIN PRODUKT" : "NIEMAND FORSCHT"; fa[n++] = GOLD; }
        for (int i = 0; i < Firma.BAUTEN && n < 5; i++) if (f.baut[i] > 0) { was[n] = Firma.BAU[i] + " WIRD GEBAUT, NOCH " + Math.round(f.baut[i]) + " SEKUNDEN"; fa[n++] = BLAU; }
        if (n < 5) { was[n] = "MARKT: " + Markt.get(world).ticker.first(); fa[n++] = GRAY; } if (n < 5) { was[n] = "NACHFRAGE " + Markt.BRANCHE[f.sparten.first().sektor] + ": " + Math.round(Markt.get(world).nachfrage[f.sparten.first().sektor] * 100) + " %"; fa[n++] = WHITE; }
        for (int i = 0; i < n; i++) { kasten(x, oy - (i + 1) * zh + g * .4f, w, zh - g * .4f); fit(hud, was[i], x + m * .5f, oy - i * zh - zh * .24f, w - m, .75f, fa[i], 0); }
    }

    // ---------------------------------------------------------------- Produkte
    private void produkte() {
        int n = f.sparten.size; float oy = o(), auf = m * 5.6f, zh = Math.min(hh * .3f, (hh - auf - m) / Math.max(n < 4 ? n + 1 : n, 2)); Markt k = Markt.get(world);
        for (int i = 0; i < n; i++) {
            Firma.Sparte s = f.sparten.get(i); float by = oy - (i + 1) * zh, h0 = zh - m * .3f; kasten(x, by + m * .3f, w, h0); float t = by + m * .3f + h0;
            fit(hud, Firma.PRODUKT[s.sektor][s.stufe - 1], x + m * .4f, t - m * .3f, w * .28f, .9f, WHITE, 0); fit(hud, Markt.BRANCHE[s.sektor] + ", STUFE " + s.stufe, x + m * .4f, t - m * 1.6f, w * .28f, .58f, GRAY, 0); fit(hud, "UMSATZ " + Firma.chf(s.umsatzAlt), x + m * .4f, t - m * 2.6f, w * .28f, .6f, GREEN, 0);
            fit(hud, "ANTEIL " + Math.round(s.anteil * 1000) / 10f + " %   NACHFRAGE " + Math.round(k.nachfrage[s.sektor] * 100) + " %" + (k.sperre[s.sektor] > 0 ? "  SPERRE" : k.foerderung[s.sektor] > .01f ? "  +" + Math.round(k.foerderung[s.sektor] * 100) + " % VOM BUND" : ""), x + w * .3f, t - m * .4f, w * .42f, .6f, k.sperre[s.sektor] > 0 ? RED : WHITE, 0);
            fit(hud, "QUALITÄT", x + w * .3f, t - m * 1.55f, w * .1f, .55f, GRAY, 0); balken(x + w * .4f, t - m * 2.2f, w * .16f, m * .6f, s.qualitaet / 100, .3f, .6f, .85f); float voll = (float) (s.lager * Firma.stueckpreis(s) / Math.max(1, f.lagerPlatz() / n)); fit(hud, "LAGER", x + w * .58f, t - m * 1.55f, w * .07f, .55f, GRAY, 0); balken(x + w * .65f, t - m * 2.2f, w * .1f, m * .6f, voll, voll > .8f ? .85f : .6f, voll > .8f ? .35f : .5f, .25f);
            float bh = Math.min(m * 2.3f, h0 * .44f), yy = by + m * .5f; k(x + w * .3f, yy, w * .07f, bh, "-", true, A + i * 10); fit(hud, "PREIS " + Math.round(s.preis * 100) + " %", x + w * .435f, yy + bh / 2 + hud.textHeight(.7f) / 2, w * .12f, .7f, WHITE, 1); k(x + w * .5f, yy, w * .07f, bh, "+", true, A + i * 10 + 1);
            fit(hud, "LINIEN " + s.linien, x + w * .64f, yy + bh / 2 + hud.textHeight(.7f) / 2, w * .1f, .7f, WHITE, 1); rot(x + w * .7f, yy, w * .06f, bh, "-", f.linien() > 1, A + i * 10 + 2); k(x + w * .77f, yy, w * .22f, bh, "+ LINIE " + Firma.chf(f.linienPreis(s.sektor)), f.linien() < f.platzWerk() && f.kasse >= f.linienPreis(s.sektor), A + i * 10 + 3);
        }
        if (n < 4) { float by = oy - (n + 1) * zh; k(x, by + m * .3f, w * .1f, Math.min(zh, m * 3) - m * .3f, "<", true, A + 90); k(x + w * .11f, by + m * .3f, w * .1f, Math.min(zh, m * 3) - m * .3f, ">", true, A + 91); k(x + w * .22f, by + m * .3f, w * .78f, Math.min(zh, m * 3) - m * .3f, "NEUE BRANCHE: " + Markt.BRANCHE[sektor] + ", " + Firma.chf(f.neueSparte()), f.sparteVon(sektor) == null && f.kasse >= f.neueSparte(), A + 92); }
        // Aufträge
        float ay = y + m * 1.1f, ah = auf - m * 1.1f; kasten(x, ay, w, ah);
        if (f.angebot != null) { Firma.Auftrag a = f.angebot; Firma.Sparte s = f.sparten.get(Math.min(a.sparte, n - 1)); fit(hud, "ANFRAGE: " + a.kunde, x + m * .5f, ay + ah - m * .3f, w * .55f, .8f, GOLD, 0); fit(hud, Math.round(a.menge) + " MAL " + Firma.PRODUKT[s.sektor][s.stufe - 1] + " IN " + a.monate + " MONATEN, ZUSAMMEN " + Firma.chf(a.menge * Firma.stueckpreis(s) * a.mal) + " (" + Math.round(a.mal * 100) + " %)", x + m * .5f, ay + ah * .5f, w * .58f, .65f, WHITE, 0); k(x + w * .61f, ay + m * .4f, w * .18f, ah - m * .8f, "ANNEHMEN", true, A + 95); rot(x + w * .8f, ay + m * .4f, w * .18f, ah - m * .8f, "ABLEHNEN", true, A + 96); }
        else if (f.auftraege.size > 0) for (int i = 0; i < Math.min(3, f.auftraege.size); i++) { Firma.Auftrag a = f.auftraege.get(i); float yy = ay + ah - m * .3f - i * ah / 3; fit(hud, a.kunde + ", NOCH " + a.monate + " MONATE", x + m * .5f, yy, w * .45f, .65f, WHITE, 0); balken(x + w * .5f, yy - m * .8f, w * .46f, m * .7f, a.geliefert / a.menge, .3f, .65f, .4f); }
        else fit(hud, "GERADE KEINE ANFRAGE. GUTER RUF UND KONTAKTE AM GIPFELTREFFEN HELFEN.", x + w / 2, ay + ah * .62f, w - m, .65f, GRAY, 1);
    }

    // ---------------------------------------------------------------- Leute
    private void leute() {
        float oy = o(), zh = hh * .125f, g = m * .3f;
        for (int i = 0; i < 4; i++) {
            float by = oy - (i + 1) * zh; kasten(x, by + g, w, zh - g); int max = f.maxLeute(i); fit(hud, Firma.BERUF[i], x + m * .5f, by + zh * .72f, w * .2f, .85f, WHITE, 0); fit(hud, f.leute[i] + " VON " + max, x + w * .34f, by + zh * .72f, w * .17f, .85f, f.leute[i] < max && i == 0 ? RED : GREEN, 1);
            float bw = w * .125f; rot(x + w * .45f, by + g * 1.5f, bw, zh - 2 * g, "- 10", f.leute[i] > 0, A + i * 10); rot(x + w * .585f, by + g * 1.5f, bw, zh - 2 * g, "- 1", f.leute[i] > 0, A + i * 10 + 1); k(x + w * .72f, by + g * 1.5f, bw, zh - 2 * g, "+ 1", f.leute[i] < max, A + i * 10 + 2); k(x + w * .855f, by + g * 1.5f, bw, zh - 2 * g, "+ 10", f.leute[i] < max, A + i * 10 + 3);
        }
        oy -= 4 * zh; float bh = hh * .1f; kasten(x, oy - bh, w, bh - g); fit(hud, "LOHN " + Math.round(f.lohn * 100) + " %", x + m * .5f, oy - bh * .3f, w * .17f, .8f, WHITE, 0); k(x + w * .2f, oy - bh + g * .6f, w * .07f, bh - g * 2, "-", true, A + 40); k(x + w * .28f, oy - bh + g * .6f, w * .07f, bh - g * 2, "+", true, A + 41);
        fit(hud, "STIMMUNG " + Math.round(f.moral) + " %", x + w * .47f, oy - bh * .3f, w * .2f, .8f, f.moral > 50 ? GREEN : RED, 1); k(x + w * .6f, oy - bh + g * .6f, w * .19f, bh - g * 2, "FEST " + Firma.chf(60.0 * f.alle() + 1000), true, A + 42); k(x + w * .8f, oy - bh + g * .6f, w * .195f, bh - g * 2, "LINIEN FÜLLEN", f.leute[0] < f.maxLeute(0), A + 43);
        oy -= bh + g; fit(hud, "FÜHRUNG", x, oy, w * .3f, .65f, GRAY, 0); oy -= m * 1.1f; float ch = (oy - y - m) / 3;
        for (int i = 0; i < 6; i++) { float bx = x + i % 2 * (w * .505f), by = oy - (i / 2 + 1) * ch; boolean an = f.chef[i]; box(hud, bx, by + g, w * .495f, ch - g, an ? .16f : .16f, an ? .42f : .21f, an ? .3f : .29f, 1); fit(hud, Firma.CHEF[i] + (an ? "  IM TEAM" : ""), bx + m * .4f, by + ch * .86f, w * .46f, .75f, an ? GREEN : WHITE, 0); fit(hud, Firma.CHEF_TEXT[i], bx + m * .4f, by + ch * .46f, w * .46f, .55f, GRAY, 0); region(bx, by, w * .495f, ch, A + 50 + i); }
    }

    // ---------------------------------------------------------------- Forschung
    private void forschung() {
        float oy = o(), kh = hh * .2f, g = m * .3f; kasten(x, oy - kh, w, kh); float ist = f.ziel >= 100 ? f.ziel - 100 < f.sparten.size ? f.sparten.get(f.ziel - 100).forschung : 0 : f.punkte, soll = f.zielKosten(), pro = f.forschungProMonat();
        fit(hud, "ZIEL: " + f.zielName(), x + m * .5f, oy - m * .3f, w * .5f, 1, GOLD, 0); fit(hud, pro < .01f ? "NIEMAND FORSCHT. LABOR BAUEN UND LEUTE EINSTELLEN" : soll > 1e8f ? "FERTIG, WÄHLE EIN NEUES ZIEL" : "NOCH ETWA " + Math.max(1, Math.round((soll - ist) / pro)) + " MONATE", x + w - m * .5f, oy - m * .4f, w * .42f, .7f, WHITE, 2); balken(x + m * .5f, oy - kh + m * .5f, w - m, m, soll > 1e8f ? 1 : ist / soll, .35f, .6f, .9f);
        oy -= kh + g; int n = f.sparten.size; float sh = hh * .13f; for (int i = 0; i < n; i++) { Firma.Sparte s = f.sparten.get(i); float bw = (w - (n - 1) * g) / n, bx = x + i * (bw + g); boolean an = f.ziel == 100 + i; box(hud, bx, oy - sh, bw, sh, an ? .5f : .16f, an ? .34f : .2f, an ? .1f : .28f, 1); fit(hud, s.stufe >= 6 ? "AM ZIEL" : "NÄCHSTES PRODUKT", bx + bw / 2, oy - m * .2f, bw * .9f, .55f, GRAY, 1); fit(hud, s.stufe >= 6 ? Firma.PRODUKT[s.sektor][5] : Firma.PRODUKT[s.sektor][s.stufe], bx + bw / 2, oy - sh * .42f, bw * .92f, .85f, WHITE, 1); region(bx, oy - sh, bw, sh, A + 100 + i); }
        oy -= sh + g; float zh = (oy - y - m) / 5;
        for (int i = 0; i < 10; i++) { float bx = x + i % 2 * (w * .505f), by = oy - (i / 2 + 1) * zh; boolean an = f.ziel == i; box(hud, bx, by + g, w * .495f, zh - g, an ? .5f : .16f, an ? .34f : .21f, an ? .1f : .29f, 1); fit(hud, Firma.TECHNIK[i], bx + m * .4f, by + zh * .84f, w * .3f, .75f, WHITE, 0); fit(hud, Firma.TECHNIK_TEXT[i], bx + m * .4f, by + zh * .44f, w * .46f, .52f, GRAY, 0); for (int q = 0; q < 3; q++) box(hud, bx + w * .4f + q * m * 1.05f, by + zh * .58f, m * .8f, m * .7f, q < f.technik[i] ? .3f : .08f, q < f.technik[i] ? .75f : .1f, q < f.technik[i] ? .45f : .13f, 1); region(bx, by, w * .495f, zh, A + i); }
    }

    // ---------------------------------------------------------------- Bauten
    private void bauten() {
        float oy = o(), zh = (hh - m * 1.2f) / 7, g = m * .3f;
        for (int i = 0; i < 7; i++) {
            float by = oy - (i + 1) * zh; kasten(x, by + g, w, zh - g); fit(hud, Firma.BAU[i], x + m * .5f, by + zh * .78f, w * .2f, .85f, f.bau[i] > 0 ? WHITE : GRAY, 0); fit(hud, Firma.BAU_TEXT[i], x + m * .5f, by + zh * .4f, w * .44f, .55f, GRAY, 0);
            for (int q = 0; q < 6; q++) box(hud, x + w * .47f + q * m * 1.1f, by + zh * .4f, m * .85f, m * .85f, q < f.bau[i] ? .95f : .08f, q < f.bau[i] ? .7f : .1f, q < f.bau[i] ? .2f : .13f, 1);
            if (f.baut[i] > 0) { balken(x + w * .69f, by + zh * .34f, w * .29f, zh * .34f, 1 - f.baut[i] / f.bauzeit(i), .4f, .65f, .9f); fit(hud, "NOCH " + Math.round(f.baut[i]) + " S", x + w * .835f, by + zh * .66f, w * .2f, .65f, WHITE, 1); }
            else k(x + w * .69f, by + g * 1.6f, w * .3f, zh - g * 2.2f, f.bau[i] >= 6 ? "VOLL AUSGEBAUT" : (f.bau[i] == 0 ? "BAUEN " : "AUSBAUEN ") + Firma.chf(f.bauPreis(i)), f.bau[i] < 6 && f.kasse >= f.bauPreis(i), A + i);
        }
    }

    // ---------------------------------------------------------------- Finanzen
    private void finanzen() {
        float oy = o(), g = m * .3f, lw = w * .45f, zh = (hh - m * 1.2f) / 11.5f; Markt k = Markt.get(world); double s = 0;
        for (int i = 0; i < 10; i++) { double v = f.posten[i]; if (i != 8) s += v; fit(hud, Firma.POSTEN[i], x + m * .3f, oy - i * zh - zh * .2f, lw * .55f, .68f, GRAY, 0); fit(hud, Firma.chf(v), x + lw - m * .3f, oy - i * zh - zh * .2f, lw * .4f, .75f, v > 0 ? GREEN : v < 0 ? RED : GRAY, 2); }
        box(hud, x, oy - 10.05f * zh, lw, 2, .5f, .5f, .55f, 1); fit(hud, "GEWINN", x + m * .3f, oy - 10.3f * zh, lw * .5f, .9f, WHITE, 0); fit(hud, Firma.chf(s), x + lw - m * .3f, oy - 10.3f * zh, lw * .45f, .95f, s >= 0 ? GREEN : RED, 2);
        float rx = x + lw + m * .6f, rw = w - lw - m * .6f, bh = hh * .1f; oy = o(); String[] q = {"SCHULDEN " + Firma.chf(f.schuld) + ", " + Markt.prozent(f.kreditzins()), "LEITZINS " + Markt.prozent(k.leitzins) + ", GEWINNSTEUER " + Math.round(k.steuer * 100) + " %"}; for (int i = 0; i < 2; i++) fit(hud, q[i], rx, oy - i * m * 1.2f, rw, .68f, i == 0 && f.schuld > 0 ? RED : WHITE, 0);
        oy -= m * 2.7f; double kl = stufe(f.kreditLimite() - f.schuld); k(rx, oy - bh, rw * .49f, bh, "KREDIT " + Firma.chf(kl), kl >= 1000, A); k(rx + rw * .51f, oy - bh, rw * .49f, bh, "TILGEN " + Firma.chf(Math.min(f.schuld, Math.max(0, f.kasse))), f.schuld > 0 && f.kasse > 0, A + 1);
        oy -= bh + g; double ein = stufe(Math.max(0, world.money) * .5), aus = stufe(Math.max(0, f.kasse) * f.meinAnteil() * .5); k(rx, oy - bh, rw * .49f, bh, "EINLAGE " + Firma.chf(ein), ein >= 1000, A + 2); k(rx + rw * .51f, oy - bh, rw * .49f, bh, "ENTNAHME " + Firma.chf(aus), aus >= 1000, A + 3);
        oy -= bh + m * .7f; regler(rx, oy, rw, "WERBUNG IM MONAT", Firma.chf(f.werbung), A + 4); oy -= m * 3.3f; regler(rx, oy, rw, "GEWINN AUSSCHÜTTEN", Math.round(f.ausschuettung * 100) + " %", A + 6); oy -= m * 3.3f;
        kasten(rx, oy - bh * 2.3f, rw, bh * 2.3f); if (!f.boerse) { fit(hud, "BÖRSENGANG AB 12 MONATEN UND 3 MIO WERT", rx + rw / 2, oy - m * .3f, rw * .94f, .62f, GRAY, 1); k(rx + m * .3f, oy - bh * 2.1f, rw - m * .6f, bh * 1.15f, "AN DIE BÖRSE GEHEN", f.monat >= 12 && f.wert() >= 3e6, A + 8); }
        else { fit(hud, "KURS " + Math.round(f.kurs * 100) / 100.0 + "   VERKAUFT " + Math.round(f.frei * 100) + " %", rx + rw / 2, oy - m * .3f, rw * .94f, .7f, GOLD, 1); k(rx + m * .3f, oy - bh * 2.1f, rw * .47f, bh * 1.15f, "7 % VERKAUFEN", f.frei < .42f, A + 9); k(rx + rw * .51f, oy - bh * 2.1f, rw * .47f, bh * 1.15f, "7 % ZURÜCK", f.frei > .01f, A + 10); }
        oy -= bh * 2.3f + g; if (f.schwarzgeld > 0) rot(rx, oy - bh, rw, bh, "BANANENINSELN: " + Firma.chf(f.schwarzgeld) + " ZURÜCKHOLEN", true, A + 11);
        if (f.gastgeber == 0) rot(rx, y + m * 1.1f, rw, bh * .9f, sicher ? "WIRKLICH ALLES VERKAUFEN? NOCHMALS TIPPEN" : "FIRMA AUFLÖSEN", true, A + 12);
    }
    private void regler(float a, float b, float c, String was, String v, int id) { kasten(a, b - m * 2.9f, c, m * 2.9f); fit(hud, was, a + m * .4f, b - m * .4f, c * .5f, .62f, GRAY, 0); fit(hud, v, a + m * .4f, b - m * 1.4f, c * .5f, .9f, WHITE, 0); k(a + c * .56f, b - m * 2.6f, c * .2f, m * 2.3f, "-", true, id); k(a + c * .78f, b - m * 2.6f, c * .2f, m * 2.3f, "+", true, id + 1); }
    /** Runder Betrag knapp darunter. */
    private static double stufe(double x) { if (x < 1000) return 0; double e = Math.pow(10, Math.floor(Math.log10(x))); return Math.floor(x / e * 2) / 2 * e; }

    // ---------------------------------------------------------------- Konzern: andere Firmen kaufen
    private void konzern() {
        float oy = o(), zh = (hh - m * 1.2f) / Boerse.N, g = m * .25f; Boerse b = Boerse.get(world);
        for (int i = 0; i < Boerse.N; i++) {
            float by = oy - (i + 1) * zh; boolean mein = f.beteiligung[i] >= .5f; box(hud, x, by + g, w, zh - g, mein ? .14f : .16f, mein ? .34f : .21f, mein ? .26f : .29f, 1); float ty = by + g + (zh - g) / 2 + hud.textHeight(.75f) / 2;
            fit(hud, Boerse.FIRMA[i], x + m * .5f, ty, w * .24f, .75f, mein ? GREEN : WHITE, 0); fit(hud, "WERT " + Firma.chf(b.wert(i)), x + w * .27f, ty, w * .18f, .65f, GRAY, 0); balken(x + w * .46f, by + zh * .34f, w * .14f, zh * .36f, f.beteiligung[i], mein ? .3f : .5f, mein ? .75f : .5f, mein ? .45f : .3f); fit(hud, Math.round(f.beteiligung[i] * 100) + " %", x + w * .64f, ty, w * .07f, .7f, WHITE, 1);
            double pr = .25 * b.wert(i) * (f.beteiligung[i] < .5f && f.beteiligung[i] >= .249f ? 1.25 : 1.05); k(x + w * .69f, by + g * 1.4f, w * .2f, zh - g * 1.8f, f.beteiligung[i] > .99f ? "GANZ DEIN" : "+ 25 %, " + Firma.chf(pr), f.kasse >= pr && f.beteiligung[i] < .99f, A + i); rot(x + w * .9f, by + g * 1.4f, w * .095f, zh - g * 1.8f, "WEG", f.beteiligung[i] > 0, A + 20 + i);
        }
    }

    // ---------------------------------------------------------------- Besitz
    private void besitz() {
        float oy = o(), bh = hh * .1f, g = m * .3f; String[] t = {"BESITZ DER FIRMA", "VILLEN KAUFEN", "LÄDEN KAUFEN"}; for (int i = 0; i < 3; i++) btn(hud, x + i * w / 3, oy - bh, w / 3 - g, bh, t[i], .75f, teil2 == i ? .5f : .16f, teil2 == i ? .34f : .2f, teil2 == i ? .1f : .28f, A + i);
        oy -= bh + g; int pro = 7; float zh = (oy - y - m * 1.1f - bh) / pro; liste.clear(); if (teil2 == 0) liste.addAll(f.besitz); else if (teil2 == 1) { for (HomeSystem.Home q : HomeSystem.get(world).homes) if (!q.owned && q.price > 0) liste.add("h:" + q.id); } else for (Grundbuch.Objekt o : Grundbuch.get(world).alle()) if (!o.firma && !Grundbuch.get(world).mein(o) && Grundbuch.get(world).besitzer(o) == null) liste.add("g:" + o.id);
        int seiten = Math.max(1, (liste.size + pro - 1) / pro); seite = Math.min(seite, seiten - 1);
        if (liste.size == 0) fit(hud, teil2 == 0 ? "NOCH NICHTS. HÄUSER DER FIRMA DÜRFEN ALLE TEILHABER BENUTZEN." : "NICHTS ZU KAUFEN", x + w / 2, oy - zh, w - m, .75f, GRAY, 1);
        for (int i = 0; i < pro && seite * pro + i < liste.size; i++) { String id = liste.get(seite * pro + i); float by = oy - (i + 1) * zh; kasten(x, by + g, w, zh - g); float ty = by + g + (zh - g) / 2 + hud.textHeight(.8f) / 2; double pr = f.preisVon(id); fit(hud, f.nameVon(id), x + m * .5f, ty, w * .42f, .8f, WHITE, 0); fit(hud, id.startsWith("g:") ? "ERTRAG " + Firma.chf(Grundbuch.get(world).ertrag(Grundbuch.get(world).finde(id.substring(2)))) + " / MONAT" : "HAUS MIT GARAGE", x + w * .57f, ty, w * .22f, .62f, GRAY, 1); if (teil2 == 0) rot(x + w * .72f, by + g * 1.5f, w * .27f, zh - g * 2, "VERKAUFEN " + Firma.chf(pr * .7), true, A + 10 + seite * pro + i); else k(x + w * .72f, by + g * 1.5f, w * .27f, zh - g * 2, "KAUFEN " + Firma.chf(pr), f.kasse >= pr, A + 10 + seite * pro + i); }
        k(x, y + m, w * .3f, bh * .9f, "ZURÜCK", seite > 0, A + 3); fit(hud, "SEITE " + (seite + 1) + " VON " + seiten, x + w / 2, y + m + bh * .6f, w * .3f, .7f, GRAY, 1); k(x + w * .7f, y + m, w * .3f, bh * .9f, "WEITER", seite < seiten - 1, A + 4);
    }
    private int teil2; private final com.badlogic.gdx.utils.Array<String> liste = new com.badlogic.gdx.utils.Array<>();

    // ---------------------------------------------------------------- Team
    private void team() {
        float oy = o(), zh = hh * .11f, g = m * .3f; fit(hud, "TEILHABER", x, oy, w * .5f, .7f, GRAY, 0); oy -= m * 1.2f;
        for (int i = 0; i < Math.min(5, f.teilhaber.size); i++) { Firma.Teilhaber t = f.teilhaber.get(i); float by = oy - (i + 1) * zh; kasten(x, by + g, w, zh - g); float ty = by + g + (zh - g) / 2 + hud.textHeight(.8f) / 2; fit(hud, t.name + (i == 0 ? ", GRÜNDUNG" : ""), x + m * .5f, ty, w * .35f, .8f, f.anwesend(t) ? WHITE : GRAY, 0); balken(x + w * .4f, by + zh * .38f, w * .24f, zh * .36f, t.anteil, .85f, .65f, .2f); fit(hud, Math.round(t.anteil * 1000) / 10f + " %", x + w * .7f, ty, w * .1f, .8f, GOLD, 1); if (t.guthaben >= 1) fit(hud, "GUTHABEN " + Firma.chf(t.guthaben), x + w * .78f, ty, w * .16f, .6f, GRAY, 1); if (i > 0 && (f.gastgeber == 0 || t == f.ich())) rot(x + w * .86f, by + g * 1.5f, w * .13f, zh - g * 2, "RAUS", true, A + 40 + i); }
        oy -= Math.min(5, f.teilhaber.size) * zh + m * .5f;
        if (f.gastgeber != 0) { fit(hud, "DU ENTSCHEIDEST MIT. GERECHNET WIRD BEI " + f.teilhaber.first().name + ".", x, oy, w, .7f, WHITE, 0); return; }
        Netz n = Netz.inst; boolean zus = Netz.zusammen(); fit(hud, zus ? "MITSPIELER EINLADEN" : "MITSPIELER KANNST DU EINLADEN, SOBALD IHR ZUSAMMEN SPIELT (HANDY, FREUNDE)", x, oy, w, .7f, GRAY, 0); oy -= m * 1.3f; if (!zus) return;
        double preis = f.wert() * teil / 100; float bh = hh * .11f; k(x, oy - bh, w * .1f, bh, "-", teil > 5, A + 1); fit(hud, "ANTEIL " + teil + " %", x + w * .2f, oy - bh * .3f, w * .17f, .85f, WHITE, 1); k(x + w * .3f, oy - bh, w * .1f, bh, "+", teil < 50, A + 2); btn(hud, x + w * .43f, oy - bh, w * .57f, bh, gratis ? "PREIS: GESCHENKT" : "PREIS: " + Firma.chf(preis), .8f, .28f, .26f, .45f, A + 3); oy -= bh + g;
        for (int i = 0; i < Math.min(6, n.leute.size); i++) { Mitspieler p = n.leute.get(i); boolean drin = false; for (Firma.Teilhaber t : f.teilhaber) if (t.name.equals(p.name)) drin = true; k(x + i % 3 * w / 3, oy - (i / 3 + 1) * (bh + g), w / 3 - g, bh, drin ? p.name + " IST DABEI" : p.name + " EINLADEN", !drin, A + 20 + i); }
    }
    private boolean gratis;

    // ---------------------------------------------------------------- Knöpfe
    @Override protected void press(int id) {
        f = Firma.get(world); ch.blockcity.audio.AudioSystem.play(world, "tippen", .5f);
        if (id >= E && id < 900) { einfachTippen(id - E); return; } if (id == SELBST) { f.tu("MODUS", f.modus == Firma.SELBER ? Firma.WACHSEN : Firma.SELBER, 0); return; }
        if (id >= 900) { f.waehle(id - 900); f = Firma.get(world); tab = seite = 0; sicher = false; freierPlatz(); return; }
        if (!f.da) { gruende(id - NEU); return; }
        if (id < NEU) { tab = id; seite = 0; sicher = false; return; }
        int a = id - A;
        switch (tab) {
            case 1 -> { if (a == 90 || a == 91) { sektor = Math.floorMod(sektor + (a == 90 ? -1 : 1), Markt.N); return; } if (a == 92) { f.tu("SPARTE", sektor, 0); return; } if (a == 95) { f.tu("ANNEHMEN", 0, 0); return; } if (a == 96) { f.tu("ABLEHNEN", 0, 0); return; } int s = a / 10; switch (a % 10) { case 0 -> f.tu("PREIS", s, -.05); case 1 -> f.tu("PREIS", s, .05); case 2 -> f.tu("LINIEWEG", s, 0); case 3 -> f.tu("LINIE", s, 0); default -> { } } }
            case 2 -> { if (a >= 50) { f.tu("CHEF", a - 50, 0); return; } if (a >= 40) { switch (a) { case 40 -> f.tu("LOHN", 0, -.05); case 41 -> f.tu("LOHN", 0, .05); case 42 -> f.tu("FEST", 0, 0); default -> f.tu("FUELLEN", 0, 0); } return; } f.tu("LEUTE", a / 10, new int[]{-10, -1, 1, 10}[a % 10]); }
            case 3 -> f.tu("ZIEL", a, 0);
            case 4 -> f.tu("BAU", a, 0);
            case 5 -> {
                double kl = stufe(f.kreditLimite() - f.schuld), ein = stufe(Math.max(0, world.money) * .5), aus = stufe(Math.max(0, f.kasse) * f.meinAnteil() * .5);
                switch (a) {
                    case 0 -> f.tu("KREDIT", 0, kl); case 1 -> f.tu("KREDIT", 0, -Math.min(f.schuld, Math.max(0, f.kasse))); case 2 -> { if (ein >= 1000 && world.spendMoney((int) ein, "Einlage in " + f.name)) f.tu("EINLAGE", 0, ein); } case 3 -> f.tu("ENTNAHME", 0, aus);
                    case 4 -> f.tu("WERBUNG", 0, f.werbung <= 500 ? 0 : f.werbung / 2.0); case 5 -> f.tu("WERBUNG", 0, f.werbung < 500 ? 500 : f.werbung * 2.0); case 6 -> f.tu("DIVIDENDE", 0, -.05); case 7 -> f.tu("DIVIDENDE", 0, .05); case 8 -> f.tu("BOERSE", 0, 0); case 9 -> f.tu("BOERSE", 0, .07); case 10 -> f.tu("BOERSE", 0, -.07); case 11 -> f.tu("SCHWARZ", 0, -1);
                    case 12 -> { if (sicher) { f.aufloesen(); sicher = false; } else sicher = true; } default -> { }
                }
            }
            case 6 -> { if (a >= 20) f.tu("ANTEIL", a - 20, -1); else f.tu("ANTEIL", a, .25); }
            case 7 -> { if (a < 3) { teil2 = a; seite = 0; } else if (a == 3) seite = Math.max(0, seite - 1); else if (a == 4) seite++; else if (a - 10 < liste.size) { if (teil2 == 0) f.tu("VERKAUFEN", a - 10, 0); else f.kaufe(liste.get(a - 10)); } }
            case 8 -> { if (a == 1) teil = Math.max(5, teil - 5); else if (a == 2) teil = Math.min(50, teil + 5); else if (a == 3) gratis = !gratis; else if (a >= 40) f.tu("RAUS", a - 40, 0); else if (a >= 20 && Netz.zusammen() && a - 20 < Netz.inst.leute.size) { f.einladen(Netz.inst.leute.get(a - 20), teil, gratis ? 0 : f.wert() * teil / 100); say("Einladung verschickt", 2); } }
            default -> { }
        }
    }
    /** Springt zum nächsten Standort, auf dem noch keine meiner Firmen steht. */
    private void freierPlatz() { if (!f.da) { v = f.nummer * 3 + 1; h = f.nummer; farbe = f.nummer * 2; sektor = f.nummer * 3; } int n = Math.max(1, Campus.get(world).anzahl()); for (int i = 0; i < n && !f.platzFrei(platz, n); i++) platz = (platz + 1) % n; }
    private void gruende(int a) {
        if (a >= 0 && a < Markt.N) sektor = a; else if (a >= 30) farbe = a - 30; else switch (a) { case 11 -> { v++; h += 3; farbe = (farbe + 1) % 8; } case 12 -> kapital = Math.max(0, kapital - 1); case 13 -> { int n = Math.max(1, Campus.get(world).anzahl()); platz = (platz + 1) % n; for (int i = 0; i < n && !f.platzFrei(platz, n); i++) platz = (platz + 1) % n; } case 14 -> kapital = Math.min(KAPITAL.length - 1, kapital + 1); case 15 -> { if (f.gruenden(v, h, farbe, sektor, platz, KAPITAL[kapital])) tab = 0; else say("Dafür fehlt dir Bargeld. Kredit gibt es im Handy unter BANK", 3); } default -> { } }
    }
}
