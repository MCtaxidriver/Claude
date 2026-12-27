package ch.blockcity.firma;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.nav.Navigator;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.ui.Hud;

/** Handy-App FIRMA: eine Seite. Oben steht, was sie bringt, darunter zwei grosse Knöpfe: AUSBAUEN und WARE AUSLIEFERN. */
public final class FirmaApp extends PhoneApp {
    private static final int NEU = 20, NAME = 31, LOS = 35, AUSBAU = 100, LIEFERN = 101, FREUNDE = 102, WEG = 103, VERKAUF = 104, LADEN = 120, TILGEN = 105, RAUS = 140, REITER = 900;
    private int sektor, farbe, v = 1, h, platz; private boolean sicher, freunde;
    private float x, y, w, hh, m; private Hud hud; private Firma f;

    @Override public String title() { return "FIRMA"; }
    @Override public boolean gross() { return true; }
    @Override public boolean back() { if (!freunde) return false; freunde = false; return true; }
    @Override public void onOpen() { super.onOpen(); sicher = freunde = false; f = Firma.get(world); if (f != null) freierPlatz(); }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        this.hud = hud; Firma.erste(world).zuschauen(); f = Firma.get(world); this.x = x + m; this.y = y + m * 1.5f; this.w = w - 2 * m; hh = h - m * 2.1f; this.m = Math.max(m, hud.textHeight(.7f) * 1.12f);
        // Oben ein Reiter pro Firma, dazu einer für die nächste
        Firma e = Firma.erste(world); int n = 0, frei = -1; for (int i = 0; i < Firma.PLAETZE; i++) if (e.konzern[i].da) n++; else if (frei < 0) frei = i; int zeigen = n + (frei >= 0 ? 1 : 0);
        if (n > 0 && zeigen > 1) { float rh = this.m * 2, rw = this.w / zeigen; int k = 0; for (int i = 0; i < Firma.PLAETZE; i++) { Firma q = e.konzern[i]; if (!q.da && i != frei) continue; boolean an = i == e.gewaehlt; int c = q.da ? Firma.FARBEN[q.farbe % 8] : 0x303848; float t = an ? 300f : 620f; btn(hud, this.x + k++ * rw, this.y + hh - rh, rw - this.m * .3f, rh, q.da ? q.name : "+ NEUE FIRMA", .75f, (c >> 16 & 255) / t, (c >> 8 & 255) / t, (c & 255) / t, REITER + i); } hh -= rh + this.m * .5f; }
        if (!f.da) gruendung(); else if (freunde) freunde(); else seite();
    }

    // ---------------------------------------------------------------- Bausteine
    private float o() { return y + hh; }
    /** Grosser Knopf mit einer Zeile, was er tut, und einer, was dabei herauskommt. */
    private void knopf(float a, float b, float c, float d, String oben, String unten, float r, float g, float bl, int id) {
        box(hud, a, b, c, d, r, g, bl, 1); region(a, b, c, d, id); float t1 = hud.textHeight(1.2f), t2 = hud.textHeight(.8f), l = (d - t1 - t2) / 3; fit(hud, oben, a + c / 2, b + d - l, c * .94f, 1.2f, WHITE, 1); fit(hud, unten, a + c / 2, b + l + t2, c * .94f, .8f, WHITE, 1);
    }
    private void klein(float a, float b, float c, float d, String t, int id) { btn(hud, a, b, c, d, t, .75f, .16f, .24f, .36f, id); }

    // ---------------------------------------------------------------- Gründen
    private void gruendung() {
        fit(hud, "NEUE FIRMA: WAS SOLL SIE HERSTELLEN?", x, o(), w * .66f, 1.05f, GOLD, 0); fit(hud, "DU HAST " + MenuUi.chf(world.money), x + w, o(), w * .3f, .8f, GREEN, 2);
        float unten = y + m * 7.4f, oben = o() - m * 2.2f, g = m * .4f, bw = (w - 4 * g) / 5, bh = (oben - unten - g) / 2; for (int i = 0; i < Markt.N; i++) { float bx = x + i % 5 * (bw + g), by = oben - (i / 5 + 1) * bh - i / 5 * g; boolean an = i == sektor; box(hud, bx, by, bw, bh, an ? .75f : .16f, an ? .5f : .21f, an ? .12f : .29f, 1); fit(hud, Markt.BRANCHE[i], bx + bw / 2, by + bh * .72f, bw * .92f, 1, WHITE, 1); fit(hud, Firma.PRODUKT[i][0], bx + bw / 2, by + bh * .4f, bw * .92f, .7f, an ? WHITE : GRAY, 1); region(bx, by, bw, bh, NEU + i); }
        float zy = y + m * 4.2f, zh = m * 2.7f; int c = Firma.FARBEN[farbe]; box(hud, x, zy, w * .3f, zh, (c >> 16 & 255) / 400f, (c >> 8 & 255) / 400f, (c & 255) / 400f, 1); fit(hud, Firma.stil(v, h), x + w * .15f, zy + zh * .5f + hud.textHeight(1) / 2, w * .28f, 1, WHITE, 1); btn(hud, x + w * .31f, zy, w * .2f, zh, "ANDERER NAME", .75f, .18f, .46f, .38f, NAME);
        int fehlt = f.fehlt(); boolean geht = f.bezahlbar(), kredit = geht && fehlt > 0; fit(hud, kredit ? "GEWINN 300, ZINS " + Firma.chf(Markt.get(world).zinsProMinute(Markt.get(world).kredit + fehlt)) + " PRO MINUTE" : "GEWINN CHF 300 PRO MINUTE", x + w, zy + zh * .5f + hud.textHeight(.8f) / 2, w * .46f, .8f, GREEN, 2);
        int preis = Firma.GRUENDUNG; btn(hud, x, y, w, m * 3.4f, kredit ? "GRÜNDEN FÜR " + MenuUi.chf(preis) + ", DAVON " + MenuUi.chf(fehlt) + " AUF KREDIT" : geht ? "GRÜNDEN FÜR " + MenuUi.chf(preis) : "ZU VIEL SCHULDEN. DU BRAUCHST NOCH " + MenuUi.chf((int) ((long) Markt.get(world).kredit + fehlt - preis)), 1.15f, geht ? .2f : .3f, geht ? .6f : .24f, geht ? .35f : .24f, LOS);
    }

    // ---------------------------------------------------------------- Die eine Seite
    private void seite() {
        float g = m * .6f, o = o(), kh = m * 2.6f; int c = Firma.FARBEN[f.farbe % 8]; float cr = (c >> 16 & 255) / 255f, cg = (c >> 8 & 255) / 255f, cb = (c & 255) / 255f;
        // Stufe als zehn Klötze
        fit(hud, "STUFE " + f.stufe + " VON " + Firma.STUFEN, x, o - m * .3f, w * .3f, 1, WHITE, 0); float sx = x + w * .3f, sw = w * .7f / Firma.STUFEN; for (int i = 0; i < Firma.STUFEN; i++) { boolean an = i < f.stufe; box(hud, sx + i * sw + 2, o - m * 1.6f, sw - 4, m * 1.4f, an ? cr : .1f, an ? cg : .12f, an ? cb : .16f, 1); if (i == f.stufe && f.baut > 0) box(hud, sx + i * sw + 2, o - m * 1.6f, (sw - 4) * f.bauFortschritt(), m * 1.4f, cr * .7f, cg * .7f, cb * .7f, 1); } o -= kh - m * .4f;
        float rest = o - y - g, eh = rest * .28f, bh = rest * .265f, zh = rest - eh - 2 * bh - 2.6f * g;
        // Was ich bekomme
        float anteil = f.meinAnteil(); box(hud, x, o - eh, w, eh, .1f, .2f, .16f, 1); fit(hud, "CHF " + Firma.chf(Math.round(f.gewinn() * anteil)) + " PRO MINUTE FÜR DICH", x + m, o - eh * .2f, w * .6f, 1.5f, GREEN, 0);
        fit(hud, "STELLT HER: " + f.produkt(), x + w - m, o - eh * (Markt.get(world).kredit > 0 ? .12f : .22f), w * .34f, .8f, WHITE, 2); int schuld = Markt.get(world).kredit; if (schuld > 0) fit(hud, "ZINS: CHF " + Firma.chf(Markt.get(world).zinsProMinute(schuld)) + " PRO MINUTE", x + w - m, o - eh * .4f, w * .34f, .8f, RED, 2); float t = 1 - f.bisAuszahlung() / 60; box(hud, x + m, o - eh * .82f, w - 2 * m, eh * .2f, .05f, .09f, .08f, 1); box(hud, x + m, o - eh * .82f, (w - 2 * m) * t, eh * .2f, .3f, .75f, .45f, 1); if (f.gastgeber == 0) fit(hud, "NÄCHSTE AUSZAHLUNG IN " + (int) Math.ceil(f.bisAuszahlung()) + " S", x + w / 2, o - eh * .82f + eh * .1f + hud.textHeight(.6f) / 2, w * .6f, .6f, WHITE, 1); o -= eh + g;
        // Ausbauen
        int k = f.ausbauPreis(); boolean voll = f.stufe >= Firma.STUFEN, geht = !voll && f.baut <= 0 && world.money >= k;
        knopf(x, o - bh, w, bh, voll ? "ALLES AUSGEBAUT" : f.baut > 0 ? "WIRD GEBAUT, NOCH " + (int) Math.ceil(f.baut) + " S" : "AUSBAUEN FÜR CHF " + Firma.chf(k),
                voll ? "MEHR GEHT NICHT. DU BIST GANZ OBEN." : f.baut <= 0 && !geht ? "DIR FEHLEN CHF " + Firma.chf(k - (double) world.money) + ". DANN: CHF " + Firma.chf(f.gewinnNachher()) + " PRO MINUTE" : "DANN CHF " + Firma.chf(f.gewinnNachher()) + " PRO MINUTE. NEU: " + f.neuNachher(), geht ? .16f : .2f, geht ? .55f : .26f, geht ? .3f : .3f, AUSBAU); o -= bh + g;
        // Ausliefern
        boolean unterwegs = MissionSystem.get(world).active instanceof Lieferung, frei = Lieferung.hindernis(world) == null;
        knopf(x, o - bh, w, bh, unterwegs ? "DU BIST GERADE UNTERWEGS" : f.grosskunde > 1 ? "GROSSKUNDE BELIEFERN" : "WARE AUSLIEFERN", unterwegs ? "FOLGE DEM ZIEL AUF DER KARTE" : "3 KUNDEN, JEDER ZAHLT DIR CHF " + Firma.chf(f.proKunde()) + ". LASTWAGEN STEHT BEREIT", frei ? .8f : .26f, frei ? .46f : .24f, frei ? .12f : .22f, LIEFERN);
        // Kleine Knöpfe
        zh = Math.min(zh, m * 3); int n = (f.nummer == 0 ? 3 : 2) + (schuld > 0 ? 1 : 0); float q = (w - (n - 1) * g) / n, a = x; if (schuld > 0) { klein(a, y, q, zh, "SCHULD ZAHLEN: CHF " + Firma.chf(schuld), TILGEN); a += q + g; } if (f.nummer == 0) { klein(a, y, q, zh, f.teilhaber.size > 1 ? "FREUNDE DABEI: " + (f.teilhaber.size - 1) : "MIT FREUNDEN TEILEN", FREUNDE); a += q + g; }
        klein(a, y, q, zh, "WEG ZUR FIRMA", WEG); a += q + g; if (f.gastgeber == 0) btn(hud, a, y, q, zh, sicher ? "WIRKLICH? NOCHMALS TIPPEN" : "VERKAUFEN: CHF " + Firma.chf(f.wert()), .75f, sicher ? .7f : .3f, .18f, .18f, VERKAUF); else klein(a, y, q, zh, sicher ? "WIRKLICH? NOCHMALS TIPPEN" : "AUSSTEIGEN", VERKAUF);
    }

    // ---------------------------------------------------------------- Mit Freunden teilen
    private void freunde() {
        float o = o(), zh = m * 3, g = m * .5f; fit(hud, "ALLE BEKOMMEN GLEICH VIEL, ALLE KÖNNEN AUSBAUEN UND AUSLIEFERN", x, o, w, .85f, GOLD, 0); o -= m * 2;
        for (int i = 0; i < Math.min(5, f.teilhaber.size); i++) { Firma.Teilhaber t = f.teilhaber.get(i); box(hud, x, o - zh, w, zh, .16f, .21f, .29f, 1); float ty = o - zh / 2 + hud.textHeight(.9f) / 2; fit(hud, t.name + (i == 0 ? ", GEGRÜNDET" : ""), x + m * .6f, ty, w * .4f, .9f, f.anwesend(t) ? WHITE : GRAY, 0); fit(hud, "CHF " + Firma.chf(Math.round(f.gewinn() * t.anteil)) + " PRO MINUTE", x + w * .56f, ty, w * .26f, .8f, GREEN, 1); if (i > 0 && f.gastgeber == 0) btn(hud, x + w * .72f, o - zh + g * .5f, w * .27f, zh - g, "RAUS, ABFINDUNG " + Firma.chf(f.abfindung(t)), .7f, .4f, .2f, .2f, RAUS + i); o -= zh + g; }
        if (f.gastgeber != 0) return; o -= g; if (!Netz.zusammen()) { fit(hud, "EINLADEN KANNST DU, SOBALD IHR ZUSAMMEN SPIELT: HANDY, FREUNDE", x, o, w, .8f, GRAY, 0); return; }
        int k = 0; for (int i = 0; i < Netz.inst.leute.size && k < 6; i++) { Mitspieler p = Netz.inst.leute.get(i); boolean drin = false; for (Firma.Teilhaber t : f.teilhaber) drin |= t.name.equals(p.name); if (drin) continue; btn(hud, x + k % 3 * w / 3, o - (k / 3 + 1) * (zh + g), w / 3 - g, zh, p.name + " EINLADEN", .8f, .18f, .46f, .38f, LADEN + i); k++; }
    }

    // ---------------------------------------------------------------- Knöpfe
    @Override protected void press(int id) {
        f = Firma.get(world); ch.blockcity.audio.AudioSystem.play(world, "tippen", .5f); if (id != VERKAUF) sicher = false;
        if (id >= REITER) { f.waehle(id - REITER); f = Firma.get(world); freunde = false; freierPlatz(); return; }
        if (!f.da) { if (id == NAME) { v++; h += 3; farbe = (farbe + 1) % 8; } else if (id == LOS) { if (!f.gruenden(v, h, farbe, sektor, platz)) say("Zahl zuerst alte Schulden zurück", 3); } else if (id >= NEU && id < NEU + Markt.N) sektor = id - NEU; return; }
        if (id >= RAUS && id < RAUS + 20) { String s = f.heraus(id - RAUS); if (s != null) say(s, 2.5f); return; }
        if (id >= LADEN && id < LADEN + 20) { if (Netz.zusammen() && id - LADEN < Netz.inst.leute.size) { Mitspieler p = Netz.inst.leute.get(id - LADEN); f.einladen(p); say("Einladung an " + p.name + " verschickt", 2.5f); } return; }
        switch (id) {
            case AUSBAU -> { String s = f.ausbauen(); if (s != null) say(s, 2.5f); }
            case LIEFERN -> { String s = Lieferung.hindernis(world); if (s != null) { say(s, 2.5f); return; } closePhone.run(); MissionSystem.get(world).begin(new Lieferung(f)); }
            case TILGEN -> { Markt k = Markt.get(world); int n = k.tilgen(k.kredit); say(n <= 0 ? "Dafür fehlt dir Bargeld" : k.kredit == 0 ? "Schuldenfrei! Jetzt gehört alles dir" : "CHF " + Firma.chf(n) + " zurückbezahlt, es bleiben CHF " + Firma.chf(k.kredit), 3); if (n > 0) f.sichern(); }
            case FREUNDE -> freunde = true;
            case WEG -> { var o = Campus.get(world); if (o.anzahl() == 0) return; var p = o.ort(f.platz); Navigator n = Navigator.get(world); n.setWaypoint(p.x, p.z - 30, f.name); n.refresh(world); closePhone.run(); world.toast("Der Weg zu " + f.name + " ist auf der Karte.", 3); }
            case VERKAUF -> { if (!sicher) { sicher = true; return; } sicher = false; if (f.gastgeber != 0) f.heraus(0); else f.verkaufen(); freierPlatz(); }
            default -> { }
        }
    }
    /** Vorschlag für die nächste Firma: anderer Name, andere Farbe, freier Standort. */
    private void freierPlatz() { if (!f.da) { v = f.nummer * 3 + 1; h = f.nummer; farbe = f.nummer * 2; sektor = f.nummer * 3; } int n = Math.max(1, Campus.get(world).anzahl()); for (int i = 0; i < n && !f.platzFrei(platz, n); i++) platz = (platz + 1) % n; }
}
