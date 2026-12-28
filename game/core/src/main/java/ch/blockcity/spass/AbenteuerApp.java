package ch.blockcity.spass;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.nav.Navigator;
import ch.blockcity.story.Coup;
import ch.blockcity.story.StoryHud;
import ch.blockcity.story.StoryMission;
import ch.blockcity.story.StorySystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.ui.Icons;
import com.badlogic.gdx.math.Vector3;

/** App ABENTEUER: acht Sachen zum Losziehen auf einer Seite. Jede Kachel sagt in einem Satz, was passiert, und hat genau einen Knopf. */
public final class AbenteuerApp extends PhoneApp {
    private static final int TIPP = 40, ZURUECK = 41;
    private static final String[] NAME = {"VERSTECKIS", "GROSSER COUP", "KRANDUELL", "ABRISSBIRNE", "WINGSUIT", "HEISSLUFTBALLON", "SCHATZKARTE", "FOTOJAGD"};
    private static final String[] TEXT = {"WERDE ZUR BANK, ZUM KÜBEL ODER ZUM HYDRANTEN. ALLEIN ODER MIT FREUNDEN.", null, "WER HAT ZUERST VIER CONTAINER AUF DEM SCHIFF? 1500 CHF FÜR DEN SIEGER.", "DREI ALTE HÄUSER, EINE SCHWERE KUGEL. ALLES ERLAUBT.", "VOM GIPFEL ODER VOM FERNSEHTURM, DURCH ZEHN RINGE.", "FEUER MACHT HOCH, DER WIND MACHT DEN REST. TRIFF DIE KREUZE.", null, null};
    private static final int[] FARBE = {0x3a7a78, 0x7a1c2c, 0x2f62a8, 0x9a5a1c, 0xb8481c, 0x8a3a8c, 0x7a5a2c, 0x4a4a8a};
    private boolean karte;
    @Override public String title() { return "ABENTEUER"; }
    @Override public boolean gross() { return true; }
    @Override public void onOpen() { super.onOpen(); karte = false; }
    @Override public boolean back() { if (!karte) return false; karte = false; return true; }
    private StoryMission coup() { StorySystem s = StorySystem.get(world); for (StoryMission m : s.einsaetze) if (Coup.IDS.contains(m.id) && !s.fertig(m)) return m; return null; }
    private String text(int i) { if (TEXT[i] != null) return TEXT[i]; if (i == 1) { StoryMission m = coup(); return m == null ? "ERLEDIGT. DAS CAQUELON IST AUS GOLD, DAS FONDUE WAR ES AUCH." : "TEIL " + (Coup.IDS.indexOf(m.id) + 1) + " VON 3: " + new String[]{"AUSSPIONIEREN", "FLUCHTAUTO PARKIEREN", "REIN UND RAUS"}[Coup.IDS.indexOf(m.id)] + ". ZU ZWEIT GEHT ES LEICHTER."; } if (i == 6) return "EINE ZEICHNUNG, EIN ROTES KREUZ, KEIN NAME. DIESER SCHATZ IST " + Schatzkarten.get(world).lohn() + " CHF WERT."; return "HEUTE " + Fotojagd.get(world).anzahl() + " VON 3 MOTIVEN GEFUNDEN. JEDES BRINGT " + Fotojagd.LOHN + " CHF."; }
    private String knopf(int i) { return switch (i) { case 0 -> Versteckis.get(world).laeuft() ? "BEENDEN" : "STARTEN"; case 1 -> coup() == null ? "NOCHMAL" : "STARTEN"; case 6 -> "KARTE ANSCHAUEN"; case 7 -> "MOTIVE ANSCHAUEN"; default -> "ROUTE ZEIGEN"; }; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        m = Math.max(m, hud.textHeight(.8f)); x += m * .7f; w -= m * 1.4f; y += m * .6f; h -= m * 1.2f; if (karte) { karte(hud, x, y, w, h, m); return; }
        float g = m * .6f, kw = (w - 3 * g) / 4, kh = (h - g) / 2, kopf = kh * .36f; for (int i = 0; i < 8; i++) { float kx = x + i % 4 * (kw + g), ky = y + h - (i / 4 + 1) * kh - i / 4 * g; int f = FARBE[i]; box(hud, kx, ky, kw, kh, .13f, .16f, .24f, 1); box(hud, kx, ky + kh - kopf, kw, kopf, (f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); fit(hud, NAME[i], kx + kw / 2, ky + kh - kopf - g * .35f, kw - g, .95f, GOLD, 1); float ty = ky + kh - kopf - g * .35f - hud.textHeight(.95f) * 1.55f, th = hud.textHeight(.72f); String[] z = StoryHud.umbruch(hud, text(i), kw - g, .72f); for (int k = 0; k < z.length && k < 4; k++) hud.drawText(z[k], kx + g / 2, ty - k * th * 1.36f, .72f, WHITE, 0); btn(hud, kx + g / 2, ky + g / 2, kw - g, kh * .19f, knopf(i), .78f, .18f, .42f, .58f, i); }
        hud.batch.flush(); Icons.start(hud); for (int i = 0; i < 8; i++) Icons.draw(hud.shapes, Icons.ABENTEUER + i, x + i % 4 * (kw + g) + kw / 2, y + h - i / 4 * (kh + g) - kopf / 2, kopf * .86f); Icons.ende(hud);
    }
    private void karte(Hud hud, float x, float y, float w, float h, float m) {
        Schatzkarten s = Schatzkarten.get(world); float a = h; box(hud, x, y, a, a, .2f, .15f, .1f, 1); boolean lief = hud.batch.isDrawing(); if (!lief) hud.batch.begin(); hud.batch.setColor(1, 1, 1, 1); hud.batch.draw(s.karte(), x + a * .03f, y + a * .03f, a * .94f, a * .94f); if (!lief) hud.batch.end();
        float tx = x + a + m, tb = w - a - m, ty = y + h - m * .2f, th = hud.textHeight(.8f); fit(hud, "SCHATZ NUMMER " + (s.nr + 1), tx, ty, tb, 1.2f, GOLD, 0); ty -= hud.textHeight(1.2f) * 1.8f; for (String t : StoryHud.umbruch(hud, "DUNKLE FLECKEN SIND HÄUSER, HELLE BÄNDER STRASSEN, WELLEN SIND WASSER, DREIECKE SIND WALD. NORDEN IST OBEN. VERGLEICH DIE ZEICHNUNG MIT DER GROSSEN KARTE, GEH HIN UND GRAB BEIM KREUZ.", tb, .75f)) { hud.drawText(t, tx, ty, .75f, WHITE, 0); ty -= th * 1.5f; }
        ty -= th * .5f; String g = s.gegend(); if (g != null) fit(hud, g, tx, ty, tb, .95f, GREEN, 0); float bh = h * .15f; if (s.tipps < 2) btn(hud, tx, y + bh + m * .6f, tb, bh, "TIPP KAUFEN, " + Schatzkarten.tippPreis() + " CHF", .95f, .5f, .36f, .12f, TIPP); btn(hud, tx, y, tb, bh, "ZURÜCK", .95f, .25f, .3f, .4f, ZURUECK);
    }
    private void route(Vector3 z, String n) { Navigator g = Navigator.get(world); g.setWaypoint(z.x, z.z, n); g.refresh(world); closePhone.run(); }
    private Vector3 naechster(int n, java.util.function.IntFunction<Vector3> f) { Vector3 b = null; for (int i = 0; i < n; i++) { Vector3 q = f.apply(i); if (b == null || q.dst2(world.player.pos) < b.dst2(world.player.pos)) b = q; } return b; }
    @Override protected void press(int id) {
        switch (id) {
            case 0 -> { closePhone.run(); Versteckis.get(world).starten(); }
            case 1 -> { StorySystem s = StorySystem.get(world); StoryMission m = coup(); if (m == null) m = s.agent(Coup.IDS.get(2)); if (world.wantedLevel > 0) { say("HÄNG ZUERST DIE POLIZEI AB", 2.5f); return; } if (ch.blockcity.missions.MissionSystem.get(world).active != null) { say("ES LÄUFT SCHON EIN AUFTRAG", 2.5f); return; } closePhone.run(); s.starte(m, false); }
            case 2 -> { var k = ch.blockcity.verkehr.Hafenkran.get(world); route(naechster(3, k::ort), "Hafenkran"); world.toast("Steig auf den Kran und tippe auf DUELL", 5); }
            case 3 -> route(Abriss.get(world).ort(), "Abbruchplatz");
            case 4 -> { Luft l = Luft.get(world); route(naechster(l.starts.size, l::start), "Wingsuit"); world.toast("Auf die Gipfel fährt die Seilbahn, im Fernsehturm der Lift", 5); }
            case 5 -> { Luft l = Luft.get(world); route(naechster(l.ballone.size, l::ballon), "Ballonwiese"); }
            case 6 -> karte = true;
            case 7 -> ch.blockcity.activities.PhoneHud.openApp("KAMERA");
            case TIPP -> say(Schatzkarten.get(world).tippen() ? "TIPP GEKAUFT" : "ZU WENIG GELD", 2);
            case ZURUECK -> karte = false;
            default -> { }
        }
    }
}
