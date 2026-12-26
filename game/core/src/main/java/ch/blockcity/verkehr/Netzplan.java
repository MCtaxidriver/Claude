package ch.blockcity.verkehr;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.aircraft.Linienflug;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Player;
import ch.blockcity.nav.Navigator;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Alle öffentlichen Verkehrsmittel in einem Netz: sucht die beste Verbindung und führt mich Schritt für Schritt hin. */
public final class Netzplan implements GameSystem, Hud.Overlay {
    public static final int FUSS = 0, ZUG = 1, METRO = 2, FAEHRE = 3, FLUG = 4, TAXI = 5; public static final String[] KURZ = {"FUSS", "S1", "M1", "F3", "FLUG", "TAXI"}, LANG = {"ZU FUSS", "ZUG S1", "METRO M1", "FÄHRE F3", "LINIENFLUG", "TAXI"}; public static final int[] FARBE = {0x8a94a0, 0xd83038, 0x8a48c8, 0x2f80d0, 0xe08a28, 0xd8b020};
    public static final class Ort { public int art, nr; public String name; public final Vector3 pos = new Vector3(); }
    /** Ein Schritt der Reise. */
    public static final class Schritt { public int art, von, nach, halte, preis; public float zeit; public final Vector3 start = new Vector3(), ziel = new Vector3(); public String name; }
    private static final float SCHRITT = 6.2f; private static final Color GOLD = new Color(1, .85f, .3f, 1), BLAU = new Color(.6f, .9f, 1, 1), GRUEN = new Color(.45f, 1, .6f, 1);
    private final GameWorld w; public final Array<Ort> orte = new Array<>(); private final Vector3 v = new Vector3();
    /** Laufende Führung. */
    public final Array<Schritt> reise = new Array<>(); public int bei = -1; private boolean unterwegs; public String zielName = ""; private float takt;

    public static Netzplan get(GameWorld w) { return w.system(Netzplan.class); }
    public Netzplan(GameWorld w) { this.w = w; }
    private void ort(int art, int nr, String name, Vector3 p) { Ort o = new Ort(); o.art = art; o.nr = nr; o.name = name; o.pos.set(p); orte.add(o); }
    private void sammeln() {
        if (orte.size > 0) return; Bahn b = Bahn.get(w); for (int i = 0; i < b.halte.size; i++) ort(ZUG, i, b.halte.get(i).name, b.halte.get(i).tief); for (int i = 0; i < Metro.NAME.length; i++) ort(METRO, i, Metro.NAME[i], v.set(Metro.EIN[i][0], 0, Metro.EIN[i][1] + 4)); Schiffe s = Schiffe.get(w); for (int i = 0; i < s.halte.size; i++) ort(FAEHRE, i, s.halte.get(i).name, s.halte.get(i).platz); Linienflug f = Linienflug.get(w); if (f.naechster() >= 0) for (int i = 0; i < 2; i++) ort(FLUG, i, "FLUGHAFEN " + f.stadt(i).toUpperCase(java.util.Locale.ROOT), f.schalter(i));
    }
    /** Punkte einer Linie zum Zeichnen: x, z, x, z. */
    public float[] linie(int art) {
        sammeln(); if (art == ZUG || art == FAEHRE) { Strecke s = (art == ZUG ? Bahn.get(w) : Schiffe.get(w)).st; float[] o = new float[s.n * 2 + 2]; for (int i = 0; i <= s.n; i++) { o[2 * i] = s.x[i % s.n]; o[2 * i + 1] = s.z[i % s.n]; } return o; }
        if (art == METRO) { float[] o = new float[18]; for (int i = 0; i <= 8; i++) { o[2 * i] = Metro.EIN[i % 8][0]; o[2 * i + 1] = Metro.EIN[i % 8][1]; } return o; } float[] o = new float[4]; int k = 0; for (Ort q : orte) if (q.art == FLUG) { o[k++] = q.pos.x; o[k++] = q.pos.z; } return o;
    }
    public Array<Ort> orte() { sammeln(); return orte; }

    // ---------------------------------------------------------------- Suche
    private Linie linieVon(int art) { return art == ZUG ? Bahn.get(w) : Schiffe.get(w); }
    /** Sekunden bis zur nächsten Abfahrt am Halt. */
    public float abfahrt(Ort o) { switch (o.art) { case ZUG, FAEHRE -> { Linie l = linieVon(o.art); float b = 1e9f; for (int i = 0; i < l.anzahl; i++) b = Math.min(b, l.bis(i, o.nr)); return b; } case METRO -> { return Metro.get(w).bald(o.nr); } default -> { return 0; } } }
    private float fahrzeit(Ort a, Ort b) { if (a.art == METRO) { int d = Math.floorMod(b.nr - a.nr, 8); return Math.min(d, 8 - d) * 24 + 24; } if (a.art == FLUG) return 55; Linie l = linieVon(a.art); float t = l.halte.get(b.nr).an - l.halte.get(a.nr).ab; return (t < 0 ? t + l.runde : t) + l.runde / l.anzahl * .5f; }
    private int preis(Ort a, Ort b) { return a.art == METRO ? Metro.get(w).billett() : a.art == FLUG ? Linienflug.get(w).preis() : linieVon(a.art).preis(a.nr, b.nr); }
    private int halte(Ort a, Ort b) { if (a.art == METRO) { int d = Math.floorMod(b.nr - a.nr, 8); return Math.min(d, 8 - d); } if (a.art == FLUG) return 1; return Math.floorMod(b.nr - a.nr, linieVon(a.art).halte.size); }
    /** Von a nach b ohne Schiene: zu Fuss, wenn es auf derselben Insel nahe ist, sonst mit dem Taxi der Insel. null, wenn dazwischen Wasser liegt. */
    private Schritt land(Vector3 a, Vector3 b, String name, boolean billig, boolean zuFuss) {
        Taxi t = Taxi.get(w); float d = Vector3.dst(a.x, 0, a.z, b.x, 0, b.z); boolean deck = a.y > 8 && b.y > 8 && d < 220; Taxi.Firma f = t.hier(a.x, a.z), g = t.hier(b.x, b.z); if (!deck && (f == null || f != g || Traeger.get(w).anDeck(a) || Traeger.get(w).anDeck(b))) return null; Schritt s = new Schritt(); s.von = s.nach = -1; s.start.set(a); s.ziel.set(b); s.name = name; boolean gehen = deck || zuFuss || d < (billig ? 1400 : 420); s.art = gehen ? FUSS : TAXI; s.zeit = gehen ? d * 1.25f / SCHRITT : 22 + d / 90; s.preis = gehen ? 0 : t.preis(f, d); return s;
    }
    /** Beste Verbindung. billig: Geld zählt mehr als Zeit. Leer, wenn es keine gibt. */
    public Array<Schritt> suche(Vector3 von, Vector3 nach, String name, boolean billig) {
        sammeln(); int n = orte.size, S = n, Z = n + 1; float[] kosten = new float[n + 2]; Schritt[] kam = new Schritt[n + 2]; int[] vor = new int[n + 2]; boolean[] fertig = new boolean[n + 2]; java.util.Arrays.fill(kosten, 1e18f); java.util.Arrays.fill(vor, -1); kosten[S] = 0; float gz = billig ? .12f : 1, gp = 1;
        while (true) {
            int i = -1; for (int k = 0; k < n + 2; k++) if (!fertig[k] && kosten[k] < 1e17f && (i < 0 || kosten[k] < kosten[i])) i = k; if (i < 0 || i == Z) break; fertig[i] = true; Vector3 a = i == S ? von : orte.get(i).pos;
            for (int k = 0; k < n + 2; k++) { if (k == S || k == i || fertig[k]) continue; Schritt s; if (i < n && k < n && orte.get(i).art == orte.get(k).art) { Ort p = orte.get(i), q = orte.get(k); s = new Schritt(); s.art = p.art; s.von = p.nr; s.nach = q.nr; s.start.set(p.pos); s.ziel.set(q.pos); s.name = q.name; s.zeit = fahrzeit(p, q); s.preis = preis(p, q); s.halte = halte(p, q); } else s = land(a, k == Z ? nach : orte.get(k).pos, k == Z ? name : LANG[orte.get(k).art] + " " + orte.get(k).name, billig, false); if (s == null) continue; float c = kosten[i] + s.zeit * gz + s.preis * gp + (s.art == FUSS ? 0 : 12 * gz); if (c < kosten[k]) { kosten[k] = c; kam[k] = s; vor[k] = i; } }
        }
        Array<Schritt> l = new Array<>(); if (kosten[Z] > 1e17f) return l; for (int k = Z; k != S; k = vor[k]) l.insert(0, kam[k]); for (int i = l.size - 1; i > 0; i--) if (l.get(i).art == FUSS && l.get(i).start.dst2(l.get(i).ziel) < 1) l.removeIndex(i); return l;
    }

    // ---------------------------------------------------------------- Führung
    public void los(Array<Schritt> s, String name) { reise.clear(); reise.addAll(s); zielName = name; bei = -1; weiter(); }
    public void halt() { bei = -1; reise.clear(); }
    private void weiter() {
        bei++; unterwegs = false; if (bei >= reise.size) { halt(); AudioSystem.play(w, "erfolg", .7f); w.toast("Angekommen: " + Linie.schoen(zielName), 4, GRUEN); return; } Schritt s = reise.get(bei); Vector3 q = s.art == FUSS ? s.ziel : s.art == TAXI ? s.ziel : s.start; Navigator n = Navigator.get(w); if (n != null && (s.art == FUSS || s.art == TAXI || w.player.pos.dst2(q) > 20 * 20)) n.setWaypoint(q.x, q.z, s.art == FUSS || s.art == TAXI ? s.name : LANG[s.art]);
    }
    private boolean faehrt(int art) { return switch (art) { case ZUG -> Bahn.get(w).unterwegs(); case FAEHRE -> Schiffe.get(w).unterwegs(); case METRO -> Metro.get(w).unten(); case FLUG -> Linienflug.get(w).unterwegs(); default -> false; }; }
    @Override public boolean auchImAll() { return true; }
    @Override public void update(GameWorld world, float dt) {
        if (bei < 0 || (takt -= dt) > 0) return; takt = .25f; Player p = w.player; if (p.dead) { halt(); return; } Schritt s = reise.get(bei); if (s.art == FUSS || s.art == TAXI) { if (w.city.fremd == null && Vector3.dst2(p.pos.x, 0, p.pos.z, s.ziel.x, 0, s.ziel.z) < (s.art == TAXI ? 45 * 45 : 11 * 11) || bei + 1 < reise.size && faehrt(reise.get(bei + 1).art)) weiter(); return; }
        if (faehrt(s.art)) { unterwegs = true; return; } if (w.city.fremd != null || p.verreist) return; float d = Vector3.dst(p.pos.x, 0, p.pos.z, s.ziel.x, 0, s.ziel.z); if (d < 75) weiter(); else if (unterwegs) { unterwegs = false; Array<Schritt> neu = suche(p.pos, reise.peek().ziel, zielName, false); if (neu.size == 0) { halt(); return; } w.toast("Anderswo ausgestiegen. Neue Verbindung.", 3, GOLD); los(neu, zielName); }
    }
    /** Was ich jetzt tun soll. */
    public String jetzt() {
        if (bei < 0) return ""; Schritt s = reise.get(bei); switch (s.art) { case FUSS -> { return "GEH ZU " + s.name + ", " + Math.round(w.player.pos.dst(s.ziel)) + " M"; } case TAXI -> { return "KARTE, TAXI: BIS " + s.name; }
            case METRO -> { int r = Math.floorMod(s.nach - s.von, 8); return Metro.get(w).faehrt() ? "STEIG AUS BEI " + s.name : Metro.get(w).unten() ? "NIMM DEN ZUG " + (r <= 4 ? "RECHTS HERUM" : "LINKS HERUM") + " BIS " + s.name : "METRO TIPPEN, DANN BIS " + s.name; } default -> { if (faehrt(s.art)) return "BIS " + s.name; float d = w.player.pos.dst(s.start); return d > 40 ? "GEH ZU " + LANG[s.art] + ", " + Math.round(d) + " M" : LANG[s.art] + ": BILLETT NACH " + s.name + " LÖSEN"; } }
    }
    @Override public boolean zeigtImAll() { return true; }
    public static void install(GameScreen s) { s.hud.overlays.add(get(s.world)); }
    @Override public void draw(GameWorld world, Hud hud) {
        if (bei < 0 || w.paused || hud.hideHud || ch.blockcity.activities.PhoneHud.istOffen()) return; Schritt s = reise.get(bei); if (faehrt(s.art) && s.art != METRO) return; float W = hud.W(), H = hud.H(), q = hud.scale; String t = (bei + 1) + "/" + reise.size + "  " + jetzt(); float b = hud.textWidth(t, .68f) + 58 * q, x = W / 2 - b / 2, y = H * .035f; hud.box(x, y, b, 24 * q, .04f, .06f, .1f, .86f); int f = FARBE[s.art]; hud.box(x + 4 * q, y + 4 * q, 40 * q, 16 * q, (f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); hud.drawText(KURZ[s.art], x + 24 * q, y + 12 * q + hud.textHeight(.62f) / 2, .62f, Color.WHITE, 1); hud.drawText(t, x + 50 * q, y + 12 * q + hud.textHeight(.68f) / 2, .68f, GOLD, 0);
    }
}
