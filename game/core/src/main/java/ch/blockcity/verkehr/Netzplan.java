package ch.blockcity.verkehr;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.aircraft.Linienflug;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.entity.Player;
import ch.blockcity.nav.Navigator;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Alle öffentlichen Verkehrsmittel in einem Netz. Ich gehe zum ersten Halt, von da an läuft die Reise von selbst: einsteigen, umsteigen, aussteigen.
 * Ein Billett gilt für alles.
 */
public final class Netzplan implements GameSystem, Hud.Overlay {
    public static final int FUSS = 0, ZUG = 1, METRO = 2, FAEHRE = 3, FLUG = 4, TAXI = 5, BUS = 6; public static final String[] KURZ = {"FUSS", "ZUG", "METRO", "FÄHRE", "FLUG", "TAXI", "BUS"}, LANG = {"ZU FUSS", "ZUG", "METRO", "FÄHRE", "LINIENFLUG", "TAXI", "BUS"}; public static final int[] FARBE = {0x66707c, 0xd83038, 0x8a48c8, 0x2f80d0, 0xe08a28, 0xd8b020, Bus.FARBE};
    /** Ein Halt. linie zählt nur beim Bus. */
    public static final class Ort { public int art, linie, nr; public String name; public final Vector3 pos = new Vector3(); private int insel; private boolean deck; }
    /** Ein Schritt der Reise. */
    public static final class Schritt { public int art, linie, von, nach; public float zeit, weit; public final Vector3 start = new Vector3(), ziel = new Vector3(); public String name; public String kurz() { return art == BUS ? "BUS " + (linie + 1) : art == FUSS ? Math.max(10, Math.round(weit / 10) * 10) + " M" : KURZ[art]; } }
    private static final float TEMPO = 6.2f; private static final Color GOLD = new Color(1, .85f, .3f, 1), ROT = new Color(1, .5f, .4f, 1), GRUEN = new Color(.45f, 1, .6f, 1);
    private final GameWorld w; public final Array<Ort> orte = new Array<>(); private final Vector3 v = new Vector3();
    /** Laufende Reise. */
    public final Array<Schritt> reise = new Array<>(); public int bei = -1; public String zielName = ""; private final Vector3 ziel = new Vector3(); private boolean begonnen, lief, bezahlt; private float dunkel, warnung, umsteigen = -1; private int versuche;

    /** Zeigt den Rest der Reise als Weg über die Karte. */
    public final Reisekarte karte = new Reisekarte(); private String umText = "";

    public static Netzplan get(GameWorld w) { return w.system(Netzplan.class); }
    public Netzplan(GameWorld w) { this.w = w; }
    private void ort(int art, int linie, int nr, String name, Vector3 p) { Ort o = new Ort(); o.art = art; o.linie = linie; o.nr = nr; o.name = name; o.pos.set(p); o.deck = Traeger.get(w).anDeck(p); o.insel = Taxi.get(w).land(p.x, p.z); orte.add(o); }
    private void sammeln() {
        if (orte.size > 0) return; for (Bus.BusLinie l : Bus.get(w).linien) for (int i = 0; i < l.halte.size; i++) ort(BUS, l.nr, i, l.halte.get(i).name, l.halte.get(i).platz); Bahn b = Bahn.get(w); for (int i = 0; i < b.halte.size; i++) ort(ZUG, 0, i, b.halte.get(i).name, b.halte.get(i).tief); for (int i = 0; i < Metro.NAME.length; i++) ort(METRO, 0, i, Metro.NAME[i], v.set(Metro.EIN[i][0], w.city.boden(Metro.EIN[i][0], Metro.EIN[i][1] + 4), Metro.EIN[i][1] + 4));
        Schiffe s = Schiffe.get(w); for (int i = 0; i < s.halte.size; i++) ort(FAEHRE, 0, i, s.halte.get(i).name, s.halte.get(i).platz); Linienflug f = Linienflug.get(w); if (f.naechster() >= 0) for (int i = 0; i < 2; i++) ort(FLUG, 0, i, "FLUGHAFEN " + f.stadt(i).toUpperCase(java.util.Locale.ROOT), f.schalter(i));
    }
    /** Punkte einer Linie zum Zeichnen: x, z, x, z. */
    public float[] linie(int art) { return linie(art, 0); }
    public float[] linie(int art, int nr) {
        sammeln(); if (art == ZUG || art == FAEHRE || art == BUS) { Strecke s = linieVon(art, nr).st; float[] o = new float[s.n * 2 + 2]; for (int i = 0; i <= s.n; i++) { o[2 * i] = s.x[i % s.n]; o[2 * i + 1] = s.z[i % s.n]; } return o; }
        if (art == METRO) { float[] o = new float[18]; for (int i = 0; i <= 8; i++) { o[2 * i] = Metro.EIN[i % 8][0]; o[2 * i + 1] = Metro.EIN[i % 8][1]; } return o; } float[] o = new float[4]; int k = 0; for (Ort q : orte) if (q.art == FLUG) { o[k++] = q.pos.x; o[k++] = q.pos.z; } return o;
    }
    public Array<Ort> orte() { sammeln(); return orte; }

    // ---------------------------------------------------------------- Suche
    private Linie linieVon(int art, int nr) { return art == BUS ? Bus.get(w).linien.get(nr) : art == ZUG ? Bahn.get(w) : Schiffe.get(w); }
    private float fahrzeit(Ort a, Ort b) { if (a.art == METRO) { int d = Math.floorMod(b.nr - a.nr, 8); return Math.min(d, 8 - d) * 24 + 4; } if (a.art == FLUG) return 60; Linie l = linieVon(a.art, a.linie); float t = l.halte.get(b.nr).an - l.halte.get(a.nr).ab; return (t < 0 ? t + l.runde : t) + 5; }
    /** Ein Billett für die ganze Reise: nach Distanz, höchstens 40 Franken, der Flug kommt dazu. */
    public int preis(Array<Schritt> l) { float d = 0; int f = 0; boolean faehrt = false; for (Schritt s : l) { if (s.art == FUSS) continue; faehrt = true; if (s.art == FLUG) f += Linienflug.get(w).preis(); else d += s.weit; } return !faehrt ? 0 : f + (d == 0 ? 0 : Math.min(40, 4 + Math.round(d / 1000 * 3))); }
    public static float dauer(Array<Schritt> l) { float t = 0; for (Schritt s : l) t += s.zeit; return t; }
    private static float weit(Vector3 a, Vector3 b) { return Vector3.dst(a.x, 0, a.z, b.x, 0, b.z); }
    /** Schnellste Verbindung. Laufen zählt fast doppelt, jedes Umsteigen kostet etwas. Leer, wenn keine hinführt. */
    public Array<Schritt> suche(Vector3 von, Vector3 nach, String name) {
        sammeln(); int n = orte.size, S = n, Z = n + 1; float[] k = new float[n + 2]; int[] vor = new int[n + 2]; boolean[] gefahren = new boolean[n + 2], fertig = new boolean[n + 2]; java.util.Arrays.fill(k, 1e9f); k[S] = 0; Taxi t = Taxi.get(w); Traeger tr = Traeger.get(w); int is = t.land(von.x, von.z), iz = t.land(nach.x, nach.z); boolean ds = tr.anDeck(von), dz = tr.anDeck(nach);
        while (true) {
            int i = -1; for (int j = 0; j < n + 2; j++) if (!fertig[j] && k[j] < 1e8f && (i < 0 || k[j] < k[i])) i = j; if (i < 0 || i == Z) break; fertig[i] = true; Ort a = i == S ? null : orte.get(i); Vector3 pa = a == null ? von : a.pos; int ia = a == null ? is : a.insel; boolean da = a == null ? ds : a.deck;
            for (int j = 0; j < n + 2; j++) {
                if (j == S || fertig[j]) continue; Ort b = j == Z ? null : orte.get(j); if (a != null && b != null && a.art == b.art && a.linie == b.linie && !gefahren[i]) { float c = k[i] + fahrzeit(a, b) + 14; if (c < k[j]) { k[j] = c; vor[j] = i; gefahren[j] = true; } }
                Vector3 pb = b == null ? nach : b.pos; float d = weit(pa, pb); if (i != S && j != Z && d > 380) continue; boolean db = b == null ? dz : b.deck; if (da != db || !da && (ia < 0 || ia != (b == null ? iz : b.insel)) && d > 60) continue; float c = k[i] + d * 1.25f / TEMPO * 1.8f; if (c < k[j]) { k[j] = c; vor[j] = i; gefahren[j] = false; }
            }
        }
        Array<Schritt> l = new Array<>(); if (k[Z] > 1e8f) return l; for (int j = Z; j != S; j = vor[j]) {
            int i = vor[j]; Ort a = i == S ? null : orte.get(i), b = j == Z ? null : orte.get(j); Schritt s = new Schritt(); s.start.set(a == null ? von : a.pos); s.ziel.set(b == null ? nach : b.pos); s.weit = weit(s.start, s.ziel); s.name = b == null ? name : b.name;
            if (gefahren[j]) { s.art = b.art; s.linie = b.linie; s.von = a.nr; s.nach = b.nr; s.zeit = fahrzeit(a, b); } else { s.weit *= 1.25f; s.zeit = s.weit / TEMPO; if (l.size > 0 && l.first().art == FUSS) { l.first().start.set(s.start); l.first().weit += s.weit; l.first().zeit += s.zeit; continue; } } l.insert(0, s);
        }
        for (int i = l.size - 3; i > 0; i--) { Schritt a = l.get(i), b = l.get(i + 2 < l.size ? i + 2 : i); int weg = l.get(i + 1).art == FUSS ? 2 : 1; b = l.get(i + weg); if (a.art == FUSS || b.art != a.art || b.linie != a.linie) continue; float direkt = zeit(a.art, a.linie, a.von, b.nach); if (direkt > a.zeit + b.zeit + 100) continue; a.nach = b.nach; a.name = b.name; a.ziel.set(b.ziel); a.zeit = direkt; a.weit = weit(a.start, a.ziel); for (int k2 = 0; k2 < weg; k2++) l.removeIndex(i + 1); } // sitzen bleiben ist einfacher als die Strassenseite wechseln
        for (int i = l.size - 2; i > 0; i--) if (l.get(i).art == FUSS) l.get(i).zeit = 2; return l; // umsteigen geht von selbst
    }

    private float zeit(int art, int linie, int von, int nach) { if (art == METRO || art == FLUG) return 1e6f; Linie l = linieVon(art, linie); float t = l.halte.get(nach).an - l.halte.get(von).ab; return (t < 0 ? t + l.runde : t) + 5; }
    // ---------------------------------------------------------------- Reise
    public void los(Array<Schritt> s, String name) {
        if (faehrt()) aussteigen(); reise.clear(); reise.addAll(s); zielName = name; ziel.set(s.peek().ziel); bei = -1; bezahlt = false; versuche = 0; warnung = 0; umsteigen = -1; weiter();
    }
    /** Bin ich in einem Verkehrsmittel, am Einsteigen oder am Umsteigen? Dann läuft die Welt auch bei offenem Handy weiter. */
    public boolean unterwegs() { return karte.laeuft() || Taxi.get(w).faehrt() || faehrt() || bei >= 0 && (umsteigen > 0 || begonnen); }
    /** Steigt aus, bevor etwas anderes beginnt. */
    public static void frei(GameWorld w) { Netzplan n = get(w); if (n != null && n.unterwegs()) n.beenden(); Metro m = Metro.get(w); if (m.unten()) { int i = m.station(); m.abbruch(); n.stelle(new Vector3(Metro.EIN[i][0], 0, Metro.EIN[i][1] + 6.4f)); } }
    public void halt() { bei = -1; reise.clear(); umsteigen = -1; }
    /** Beendet die Reise. Wer gerade fährt, steigt am nächsten Halt aus. */
    public void beenden() { Taxi.get(w).raus(); ruhe(); if (faehrt()) aussteigen(); halt(); }
    private void aussteigen() { Schritt s = bei >= 0 ? reise.get(bei) : null; if (Metro.get(w).faehrt()) { int i = s == null ? 0 : s.nach; Metro.get(w).abbruch(); stelle(v.set(Metro.EIN[i][0], 0, Metro.EIN[i][1] + 6.4f)); } Bahn.get(w).raus(); Schiffe.get(w).raus(); for (Bus.BusLinie l : Bus.get(w).linien) l.raus(); }
    private void ruhe() { if (!karte.laeuft()) return; karte.abbruch(); sichtbar(true); }
    private void sichtbar(boolean ja) { w.player.verreist = !ja; if (GameScreen.current != null) GameScreen.current.hud.hideHud = !ja; }
    private boolean faehrt() { if (Bahn.get(w).unterwegs() || Schiffe.get(w).unterwegs() || Metro.get(w).faehrt()) return true; for (Bus.BusLinie l : Bus.get(w).linien) if (l.unterwegs()) return true; return false; }
    private boolean faehrt(Schritt s) { return switch (s.art) { case METRO -> Metro.get(w).unten() || Metro.get(w).wechselt(); case FLUG -> Linienflug.get(w).unterwegs(); case FUSS, TAXI -> false; default -> linieVon(s.art, s.linie).unterwegs(); }; }
    private boolean wartet(Schritt s) { return (s.art == BUS || s.art == ZUG || s.art == FAEHRE) && linieVon(s.art, s.linie).wartend(); }
    private void stelle(Vector3 q) { Player p = w.player; p.pos.set(q.x, w.groundHeight(q.x, q.z, q.y > 4 ? q.y + 1 : w.city.boden(q.x, q.z) + 1), q.z); p.vel.setZero(); p.onGround = true; w.camera.override = false; w.camera.snapTo(w); }
    private void weiter() {
        bei++; begonnen = lief = false; umsteigen = -1; if (bei >= reise.size) { angekommen(); return; } Schritt s = reise.get(bei); Navigator n = Navigator.get(w); if (n == null || s.art != FUSS) return; boolean letzte = bei == reise.size - 1; if (!letzte && (bei > 0 || w.player.vehicle == null && w.city.fremd == null && w.city.keller == null && w.city.etage == null && weit(w.player.pos, s.ziel) < 45 && Math.abs(w.player.pos.y - s.ziel.y) < 4)) { umsteigen = bei > 0 ? 2.4f : .9f; umText = reise.get(bei + 1).kurz() + " NACH " + reise.get(bei + 1).name; return; } // zwischen zwei Fahrten läuft niemand
        n.setWaypoint(s.ziel.x, s.ziel.z, letzte ? zielName : LANG[reise.get(bei + 1).art] + " " + s.name); n.refresh(w);
    }
    private void angekommen() { String z = zielName; halt(); AudioSystem.play(w, "erfolg", .7f); Navigator n = Navigator.get(w); if (n != null) { n.clearWaypoint(); n.refresh(w); } w.toast("Angekommen: " + Linie.schoen(z), 3, GRUEN); }
    /** Den Rest der Reise zeigt die Karte. Die letzten Sekunden vor dem Ziel sitze ich wieder im Fahrzeug und komme an. */
    public void ueberspringen() {
        if (bei < 0 || karte.laeuft()) return; int k = -1; for (int i = bei; i < reise.size; i++) if (reise.get(i).art != FUSS) k = i; if (k < 0) return; Schritt l = reise.get(k), s = reise.get(bei); karte.neu(); for (int i = bei; i <= k; i++) { Schritt q = reise.get(i); if (q.art != FUSS) karte.stueck(q.art, FARBE[q.art], q.kurz(), weg(q, i == bei)); }
        if (Metro.get(w).unten()) Metro.get(w).abbruch(); if (fahrplan(s)) linieVon(s.art, s.linie).abbruch(-1); stelle(l.ziel); sichtbar(false); AudioSystem.play(w, "lift_gong", .6f); bei = k; begonnen = lief = true; umsteigen = -1; dunkel = 0;
        karte.los(zielName, () -> { sichtbar(true); dunkel = 1; begonnen = true; lief = false; switch (l.art) { case METRO -> { if (!Metro.get(w).ankunft(l.nach)) { stelle(l.ziel); weiter(); } } case FLUG -> Linienflug.get(w).ankunft(l.von); default -> linieVon(l.art, l.linie).ankunft(l.nach); } });
    }
    /** Fährt nach diesem Schritt nichts mehr? */
    boolean letzte() { for (int i = bei + 1; i < reise.size; i++) if (reise.get(i).art != FUSS) return false; return true; }
    private static boolean fahrplan(Schritt s) { return s.art == BUS || s.art == ZUG || s.art == FAEHRE; }
    /** Der Weg eines Schritts auf der Karte, beim laufenden ab dem Ort, wo ich gerade bin. */
    private float[] weg(Schritt q, boolean jetzt) {
        if (fahrplan(q)) return linieVon(q.art, q.linie).stueck(q.von, q.nach, jetzt); if (q.art == METRO) { int d = Math.floorMod(q.nach - q.von, 8), r = d <= 4 ? 1 : -1, n = Math.min(d, 8 - d); float[] o = new float[n * 2 + 2]; for (int i = 0; i <= n; i++) { int m = Math.floorMod(q.von + i * r, 8); o[i * 2] = Metro.EIN[m][0]; o[i * 2 + 1] = Metro.EIN[m][1]; } return o; } return new float[]{q.start.x, q.start.z, q.ziel.x, q.ziel.z};
    }
    @Override public boolean auchImAll() { return true; }
    @Override public void update(GameWorld world, float dt) {
        if (dunkel > 0) dunkel -= dt * 1.6f; if (warnung > 0) warnung -= dt; if (probe >= 0) proben(dt); if (karte.laeuft()) { if (w.player.dead) { ruhe(); halt(); return; } karte.update(w, dt); return; } if (bei < 0) return; Player p = w.player; if (p.dead) { halt(); return; } Schritt s = reise.get(bei);
        if (umsteigen > 0) { float vor = umsteigen; umsteigen -= dt; if (vor > .45f && umsteigen <= .45f) stelle(s.ziel); dunkel = MathUtils.clamp(umsteigen > .45f ? ((bei > 0 ? 2.4f : .9f) - umsteigen) / .3f : 1, 0, 1); if (umsteigen <= 0) weiter(); return; }
        if (s.art == FUSS) {
            if (w.city.fremd != null || w.city.keller != null) return; boolean letzte = bei == reise.size - 1; float d = weit(p.pos, s.ziel); Navigator n = Navigator.get(w); if (n != null && !n.hasWp && d > 45) { halt(); w.toast("Reise beendet", 2); return; }
            if (d > (letzte ? 14 : reise.get(bei + 1).art == FLUG ? 16 : 9)) return; if (p.vehicle != null) { if (letzte) weiter(); else if (Math.abs(p.vehicle.speed) < 3) p.exitVehicle(w); return; } weiter(); return;
        }
        if (!begonnen) { if (starten(s)) { begonnen = true; Navigator n = Navigator.get(w); if (n != null) { n.setWaypoint(ziel.x, ziel.z, zielName); n.refresh(w); } } return; } if (faehrt(s)) { lief = true; return; } if (wartet(s)) return;
        if (lief) { weiter(); return; } if (++versuche > 2) { halt(); return; } neu(); // weggelaufen, bevor er kam
    }
    private boolean starten(Schritt s) {
        if (w.wantedLevel > 1) { if (warnung <= 0) { warnung = 5; w.toast("Mit Sternen nimmt dich niemand mit. Häng zuerst die Polizei ab.", 4, ROT); } return false; } if (ch.blockcity.minigames.Minigames.get(w).isBusy()) return false;
        if (!bezahlt) { int b = preis(reise); if (b > 0 && !w.spendMoney(b, "Billett nach " + Linie.schoen(zielName))) { w.toast("Zu wenig Geld für das Billett", 3, ROT); halt(); return false; } bezahlt = true; }
        switch (s.art) { case METRO -> Metro.get(w).reise(s.von, s.nach); case FLUG -> Linienflug.get(w).fliege(s.von); default -> linieVon(s.art, s.linie).fahre(s.von, s.nach); } return true;
    }
    private void neu() { boolean b = bezahlt; int v0 = versuche; String z = zielName; Array<Schritt> l = suche(w.player.pos, new Vector3(ziel), z); if (l.size == 0) { halt(); return; } los(l, z); bezahlt = b; versuche = v0; }
    /** Nur für Tests: reist von Ort zu Ort, springt zu Fuss und kürzt Fahrten auf ein paar Sekunden. */
    private int probe = -1, probeAlt = -2; private float probeT, probeZeit; private final java.util.Random zufall = new java.util.Random(9); private String probeWohin = ""; private static final float[][] FEST = {{3306, 518}, {1206, 4900}, {3720, 2375}, {4468, 2988}, {1360, 1990}, {182, 2777}, {6420, 6640}, {5510, 440}, {6620, 1330}, {4604, 6340}, {2404, 2780}, {1960, 1940}};
    private void proben(float dt) {
        probeT += dt; probeZeit += dt; if (bei < 0) { if (probe > 0) System.out.println("[TOUR] " + probe + " " + probeWohin + " angekommen, " + Math.round(weit(w.player.pos, ziel)) + " m daneben, y " + Math.round(w.player.pos.y) + ", " + Math.round(probeZeit) + " s, fahrzeug " + (w.player.vehicle != null) + " fremd " + (w.city.fremd != null) + " kamera " + w.camera.override); if (probe >= 26) { probe = -1; System.out.println("[TOUR] fertig"); return; } w.money = 90000; w.wantedLevel = 0; float x, z; if (probe < FEST.length) { x = FEST[probe][0]; z = FEST[probe][1]; } else { var q = w.city.pois.get(zufall.nextInt(w.city.pois.size)).pos; x = q.x; z = q.z; } probe++; v.set(x, w.city.boden(x, z), z); if (Traeger.get(w).anDeck(new Vector3(x, 20, z))) v.y = 20; Array<Schritt> l = suche(w.player.pos, v.cpy(), "TOUR"); probeWohin = Math.round(x) + "," + Math.round(z); for (Schritt s : l) probeWohin += " > " + s.kurz() + " " + s.name; probeT = probeZeit = 0; probeAlt = -2; if (l.size == 0) { System.out.println("[TOUR] kein Weg nach " + probeWohin); return; } los(l, "TOUR"); return; }
        if (bei != probeAlt) { probeAlt = bei; probeT = 0; } if (probeT > 75) { System.out.println("[TOUR] HÄNGT bei " + bei + " " + jetzt() + " | " + probeWohin); halt(); probeAlt = -2; return; } Schritt s = reise.get(bei); if (s.art == FUSS && umsteigen <= 0 && probeT > .5f) stelle(s.ziel); if (probe % 2 == 0 && probeT > 7 && probeT < 20 && s.art != FLUG && !karte.laeuft() && faehrt(s) && lief) { ueberspringen(); probeT = 20; return; } if ((s.art == BUS || s.art == ZUG || s.art == FAEHRE) && probeT > 6 && probe % 2 == 1 && linieVon(s.art, s.linie).unterwegs()) linieVon(s.art, s.linie).debugAnkommen(); if (s.art == METRO && probeT > 70) ueberspringen();
    }
    /** Nur für Tests: wie weit es an jedem Bahnhof, Steg und Metroeingang bis zum nächsten anderen Verkehrsmittel ist. */
    public void debugUmsteigen() { sammeln(); for (Ort a : orte) { if (a.art == BUS) continue; StringBuilder s = new StringBuilder("[UM] " + KURZ[a.art] + " " + a.name + " " + Math.round(a.pos.x) + "," + Math.round(a.pos.z) + ":"); for (int k = 1; k <= BUS; k++) { if (k == a.art) continue; Ort b = null; for (Ort o : orte) if (o.art == k && (b == null || weit(o.pos, a.pos) < weit(b.pos, a.pos))) b = o; if (b != null && weit(a.pos, b.pos) < 900) s.append(" ").append(KURZ[k]).append(" ").append(b.name).append(" ").append(Math.round(weit(a.pos, b.pos))).append("m"); } System.out.println(s); } }
    /** Nur für Tests: los,x,z sucht und startet. hin stellt mich an den nächsten Halt. */
    public String debug(String a, float x, float z) { switch (a) { case "tour" -> probe = (int) x; case "los" -> { Array<Schritt> l = suche(w.player.pos, v.set(x, w.city.boden(x, z), z).cpy(), "TEST"); if (l.size > 0) los(l, "TEST"); } case "hin" -> { if (bei >= 0 && reise.get(bei).art == FUSS) stelle(reise.get(bei).ziel); } case "ans" -> ueberspringen(); default -> { } } StringBuilder t = new StringBuilder("[REISE] " + a + " bei " + bei + " von " + reise.size + " geld " + w.money + " | " + jetzt() + " |"); for (Schritt s : reise) t.append(" ").append(s.kurz()).append(" ").append(s.name).append(" ").append(Math.round(s.zeit)).append("s ;"); return t.toString(); }
    /** Was ich jetzt tun soll. */
    public String jetzt() {
        if (Taxi.get(w).faehrt()) return Taxi.get(w).jetzt(); if (bei < 0) return ""; Schritt s = reise.get(bei); boolean letzte = bei == reise.size - 1; if (umsteigen > 0) return bei == 0 ? "ZUM HALT " + s.name : "UMSTEIGEN"; if (s.art == FUSS) { float d = weit(w.player.pos, s.ziel); return (letzte ? "GEH ZUM ZIEL: " + zielName : "GEH ZUM HALT " + s.name) + ", " + Math.round(d) + " M"; }
        if (!begonnen) return w.wantedLevel > 1 ? "HÄNG ZUERST DIE POLIZEI AB" : "GLEICH GEHT ES LOS"; if (wartet(s)) { Linie l = linieVon(s.art, s.linie); return s.kurz() + " KOMMT IN " + MathUtils.ceil(l.naechste(s.von)) + " S"; } if (s.art == BUS || s.art == ZUG || s.art == FAEHRE) { Linie l = linieVon(s.art, s.linie); return "BIS " + s.name + (l.unterwegs() ? ", NOCH " + MathUtils.ceil(l.bis(l.faehrt, s.nach)) + " S" : ""); } return "BIS " + s.name;
    }
    @Override public boolean zeigtImAll() { return true; }
    public static void install(GameScreen s) { s.hud.overlays.add(get(s.world)); }
    /** Die ganze Reise als Kette farbiger Kästchen, der laufende Schritt ist umrandet. Gibt die Breite zurück. */
    public static float kette(Hud hud, Array<Schritt> l, int bei, float x, float y, float h, float breit) {
        float q = hud.scale, g = .62f, summe = breite(hud, l, g); while (summe > breit && g > .36f) { g -= .04f; summe = breite(hud, l, g); } x -= summe / 2;
        for (int i = 0; i < l.size; i++) { Schritt s = l.get(i); if (s.art == FUSS && i > 0 && i < l.size - 1) continue; String t = s.kurz(); float b = hud.textWidth(t, g) + 10 * q; int f = FARBE[s.art]; float a = i < bei ? .35f : 1; if (i == bei) hud.box(x - 2 * q, y - 2 * q, b + 4 * q, h + 4 * q, 1, 1, 1, 1); hud.box(x, y, b, h, (f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, a); hud.drawText(t, x + b / 2, y + h / 2 + hud.textHeight(g) / 2, g, Color.WHITE, 1); x += b; hud.box(x + 2 * q, y + h / 2 - q, 6 * q, 2 * q, .8f, .84f, .9f, 1); x += 10 * q; }
        String z = "ZIEL"; float b = hud.textWidth(z, g) + 10 * q; hud.box(x, y, b, h, .85f, .2f, .2f, 1); hud.drawText(z, x + b / 2, y + h / 2 + hud.textHeight(g) / 2, g, Color.WHITE, 1); return summe;
    }
    private static float breite(Hud hud, Array<Schritt> l, float g) { float q = hud.scale, s = hud.textWidth("ZIEL", g) + 10 * q; for (int i = 0; i < l.size; i++) { if (l.get(i).art == FUSS && i > 0 && i < l.size - 1) continue; s += hud.textWidth(l.get(i).kurz(), g) + 20 * q; } return s; }
    private float fahrzeit; private int gong = -1;
    private boolean letzteSekunden(Schritt s) { if (!fahrplan(s) || !letzte()) return false; Linie l = linieVon(s.art, s.linie); return l.unterwegs() && l.bis(l.faehrt, s.nach) < 9; }
    @Override public void draw(GameWorld world, Hud hud) {
        boolean u = unterwegs(); if (GameScreen.current != null) GameScreen.current.touch.handy = u || Metro.get(w).unten(); fahrzeit = u ? fahrzeit + com.badlogic.gdx.Gdx.graphics.getDeltaTime() : 0;
        float W = hud.W(), H = hud.H(), q = hud.scale; if (karte.laeuft()) { karte.draw(w, hud); return; } if (dunkel > 0) hud.box(0, 0, W, H, 0, 0, 0, Math.min(1, dunkel)); if (bei > 0 && umsteigen > 0 && dunkel >= 1) { hud.drawText("UMSTEIGEN", W / 2, H * .62f, 1.7f, GOLD, 1); hud.drawText(umText, W / 2, H * .5f, 1, Color.WHITE, 1); } if (bei < 0 || w.paused || hud.hideHud || ch.blockcity.activities.PhoneHud.istOffen()) return; Schritt s = reise.get(bei); if (s.art == FLUG && faehrt(s)) return;
        String t = jetzt(); float g = .95f, max = W * .44f; while (g > .55f && hud.textWidth(t, g) > max) g -= .05f; float b = Math.max(hud.textWidth(t, g), Math.min(max, breite(hud, reise, .62f))) + 18 * q, y = H * .025f; hud.box(W / 2 - b / 2, y, b, 44 * q, .04f, .06f, .1f, .88f); hud.drawText(t, W / 2, y + 38 * q, g, GOLD, 1); kette(hud, reise, bei, W / 2, y + 5 * q, 15 * q, b - 14 * q);
        if (fahrzeit > 1.5f && faehrt(s)) { String tip = null; if (fahrplan(s)) { Linie l = linieVon(s.art, s.linie); if (l.unterwegs()) { int na = l.naechster(l.faehrt); if (na != gong) { if (fahrzeit > 3) AudioSystem.play(w, "lift_gong", .45f); gong = na; } tip = fahrzeit < 5 ? "GRÜEZI IM " + (s.art == BUS ? "BUS " + (s.linie + 1) : s.art == ZUG ? "IC 7" : "SCHIFF SEEPERLE") + ". SCHÖN, SIND SIE DA" : (int) (fahrzeit / 6) % 3 == 1 ? l.spruch((int) (fahrzeit / 18) + reise.size + s.nach) : l.anzeige(); } } if (tip == null || fahrzeit > 9 && fahrzeit < 14 && !letzteSekunden(s)) tip = "SCHNELLER ZEIGT DEN REST AUF DER KARTE. DAS HANDY GEHT AUCH UNTERWEGS"; float tb = hud.textWidth(tip, .6f) + 12 * q; hud.box(W / 2 - tb / 2, y + 47 * q, tb, 14 * q, .04f, .06f, .1f, .7f); hud.drawText(tip, W / 2, y + 54 * q + hud.textHeight(.6f) / 2, .6f, Color.WHITE, 1); }
    }
}
