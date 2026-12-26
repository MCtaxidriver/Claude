package ch.blockcity.verkehr;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.activities.PhoneHud;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.input.TouchControls;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Was nach Fahrplan im Kreis fährt und mich mitnimmt: Bahn und Fähre. Fahrplan, Billett, Mitfahren, Kamera und Anzeige. */
public abstract class Linie implements GameSystem, Hud.Overlay {
    protected static final Color GOLD = new Color(1, .85f, .3f, 1), ROT = new Color(1, .5f, .4f, 1), BLAU = new Color(.5f, .85f, 1, 1), DUNKEL = new Color(.06f, .1f, .2f, 1);
    public static final class Halt { public String name; float s, an, ab; /** Wo ich warte und aussteige. */ public final Vector3 platz = new Vector3(), tief = new Vector3(); float yaw; boolean hoch; }
    protected final GameWorld w; protected Strecke st; public final Array<Halt> halte = new Array<>(); protected float runde, uhr, tempo, schub, steht; protected int anzahl = 1;
    /** Mitfahrt: Fahrzeug, Ziel (-1 ohne Billett), Sicht. */
    protected int faehrt = -1, ziel = -1, wartet = -1, sicht; private float dunkel, kontrolle, sprung; protected String hinweis; private boolean schwarz; private TouchControls.TouchButton bAnkommen, bSicht;
    protected final Vector3 v = new Vector3(), v2 = new Vector3();
    protected Linie(GameWorld w) { this.w = w; }
    protected abstract String was(); protected abstract String nummer(); protected abstract void sitz(int fz, Vector3 aus); protected abstract void blick(int fz, float dt); protected abstract float preisFaktor(); protected abstract String spruch(int i); protected abstract String ton();

    Halt halt(String name) { for (Halt h : halte) if (h.name.equals(name)) return h; return null; }
    // ---------------------------------------------------------------- Fahrplan
    protected void fahrplan() {
        halte.sort((a, b) -> Float.compare(a.s, b.s)); float t = 0; for (int i = 0; i < halte.size; i++) { Halt h = halte.get(i), n = halte.get((i + 1) % halte.size); h.an = t; h.ab = t + steht; t = h.ab + zeit(strecke(h, n)); } runde = t; uhr = (System.currentTimeMillis() / 1000.0 % runde) < 0 ? 0 : (float) (System.currentTimeMillis() / 1000.0 % runde);
    }
    /** Zusammen gilt die Uhr der Welt. Dann springt der Fahrplan nie, sonst sähe jeder die Züge woanders. */
    private static boolean alle() { return ch.blockcity.netz.Netz.zusammen(); }
    private float echt() { return (float) (System.currentTimeMillis() / 1000.0 % runde); }
    private float strecke(Halt a, Halt b) { float d = b.s - a.s; return d <= 0 ? d + st.laenge : d; }
    private float zeit(float d) { float r = tempo * tempo / schub; return d > r ? d / tempo + tempo / schub : 2 * (float) Math.sqrt(d / schub); }
    private float weg(float d, float t) { float r = tempo * tempo / schub, g = zeit(d), ta = d > r ? tempo / schub : g / 2; if (t < ta) return .5f * schub * t * t; if (t > g - ta) { float q = g - t; return d - .5f * schub * q * q; } return .5f * schub * ta * ta + tempo * (t - ta); }
    /** Zusammen läuft die Uhr für alle gleich. Kürze ich ab, ist nur mein Fahrzeug weiter vorn. */
    private float versatz, dabei; protected float zeitVon(int fz) { float t = (uhr + (fz == faehrt ? versatz : 0) + fz * runde / anzahl) % runde; return t < 0 ? t + runde : t; }
    /** Wo Fahrzeug fz auf der Strecke ist. */
    protected float ort(int fz) { float t = zeitVon(fz); for (int i = 0; i < halte.size; i++) { Halt h = halte.get(i), n = halte.get((i + 1) % halte.size); float e = i + 1 < halte.size ? n.an : runde; if (t < h.ab) return h.s; if (t < e) return h.s + weg(strecke(h, n), t - h.ab); } return halte.first().s; }
    protected int stehtBei(int fz) { float t = zeitVon(fz); for (int i = 0; i < halte.size; i++) if (t >= halte.get(i).an && t < halte.get(i).ab) return i; return -1; }
    protected int naechster(int fz) { float t = zeitVon(fz); for (int i = 0; i < halte.size; i++) if (t < halte.get(i).an) return i; return 0; }
    protected float bis(int fz, int h) { float d = halte.get(h).an - zeitVon(fz); return d < -steht + 1 ? d + runde : Math.max(0, d); }
    protected float schnell(int fz) { return Math.abs(ort2(fz, .1f) - ort2(fz, 0)) * 10; }
    private float ort2(int fz, float d) { uhr += d; float o = ort(fz); uhr -= d; return o; }
    public int preis(int a, int b) { return Math.max(2, Math.round(halte.get(a).platz.dst(halte.get(b).platz) / 100 * PhoneHud.TAXI_PER_100M * preisFaktor())); }
    public boolean unterwegs() { return faehrt >= 0; }
    /** Ich habe gelöst und stehe am Halt. */
    public boolean wartend() { return wartet >= 0; }
    /** Sekunden bis zur nächsten Abfahrt, 0 wenn es gerade hier steht. */
    public float naechste(int h) { int f = naechstes(h); return stehtBei(f) == h ? 0 : bis(f, h); }
    /** Wie nahe ich am Halt sein muss. Haltestellen am Strassenrand sind klein, Perrons gross. */
    protected float reichweite() { return 30; }
    /** Zeigt am Halt keinen eigenen Hinweis. */
    protected boolean still() { return false; }
    boolean zeigt() { return faehrt >= 0 || dunkel > 0 || war; }
    void knoepfeVon(Linie l) { bAnkommen = l.bAnkommen; bSicht = l.bSicht; }
    /** Teil einer geplanten Reise: Billett ist bezahlt, am Ziel geht es von selbst weiter. */
    private boolean gefuehrt; void fahre(int von, int nach) { kaufen(von, nach, false); gefuehrt = true; }
    /** Setzt mich kurz vor dem Halt ins Fahrzeug, damit ich die Ankunft erlebe. */
    void ankunft(int nach) { int f = naechstes(nach); float d = (stehtBei(f) == nach ? 0 : bis(f, nach)) - 6.5f; if (alle()) versatz = d; else uhr = (uhr + d + runde) % runde; faehrt = f; wartet = -1; ziel = nach; gefuehrt = true; schwarz = false; kontrolle = -1; sicht = 0; dunkel = 1; dabei = 99; }
    /** Die Punkte von einem Halt zum anderen, auf Wunsch ab dem Fahrzeug, in dem ich sitze. */
    float[] stueck(int von, int nach, boolean jetzt) { float a = jetzt && faehrt >= 0 ? ort(faehrt) : halte.get(von).s, b = halte.get(nach).s; int i = (int) (a / Strecke.SCHRITT), n = Math.max(1, Math.floorMod((int) (b / Strecke.SCHRITT) - i, st.n)); float[] o = new float[n * 2 + 2]; for (int k = 0; k <= n; k++) { int q = Math.floorMod(i + k, st.n); o[k * 2] = st.x[q]; o[k * 2 + 1] = st.z[q]; } return o; }
    /** Nächster Halt und Tempo als kurze Zeile. */
    String anzeige() { int na = stehtBei(faehrt); return na >= 0 ? "HALT " + halte.get(na).name : "NÄCHSTER HALT " + halte.get(naechster(faehrt)).name + "     " + Math.round(schnell(faehrt) * 3.6f) + " KM/H"; }
    /** Bricht die Mitfahrt ab, ohne mich irgendwo abzusetzen. */
    void abbruch(int ziel) { versatz = 0; faehrt = this.ziel = wartet = -1; gefuehrt = false; w.camera.override = false; dunkel = 1; if (ziel >= 0) angekommen(ziel); }
    /** Steigt am nächsten Halt aus. */
    void raus() { if (faehrt >= 0) { gefuehrt = false; ende(naechster(faehrt)); } wartet = -1; }

    // ---------------------------------------------------------------- Ablauf
    @Override public void update(GameWorld world, float dt) {
        if (st == null) return; uhr = (uhr + Math.min(dt, .1f)) % runde; if (alle()) { float e = echt(), d = Math.abs(e - uhr); if (d > .4f && d < runde - .4f) uhr = e; } if (dunkel > 0) dunkel -= dt * 1.3f; hinweis = null; tick(dt); var p = w.player; if (w.city.fremd != null || gesperrt()) return;
        if (faehrt >= 0) { mitfahren(dt); return; }
        if (wartet >= 0) { Halt h = halte.get(wartet); if (p.dead || p.vehicle != null || p.pos.dst2(h.platz) > 40 * 40) { wartet = -1; if (ziel >= 0) w.toast("Billett verfallen. " + was() + " nicht erwischt", 3, ROT); ziel = -1; } else { for (int i = 0; i < anzahl; i++) if (stehtBei(i) == wartet) { einsteigen(i); return; } int f = naechstes(wartet); hinweis = was().toUpperCase(java.util.Locale.ROOT) + " NACH " + (ziel < 0 ? "?" : halte.get(ziel).name) + " IN " + MathUtils.ceil(bis(f, wartet)) + " S"; } }
        if (p.dead || MenuUi.isOpen()) return;
        for (int i = 0; i < halte.size; i++) {
            Halt h = halte.get(i); boolean oben = Math.abs(p.pos.y - h.platz.y) < 3 && nah(h.platz, reichweite()), unten = h.hoch && Math.abs(p.pos.y - h.tief.y) < 4 && nah(h.tief, 26); if (!oben && !unten) { if (!still() && w.player.vehicle != null && Math.abs(w.player.vehicle.speed) < 3 && nah(h.tief, 40)) hinweis = was().toUpperCase(java.util.Locale.ROOT) + " " + h.name + ": STEIG AUS"; continue; }
            if (Netzplan.get(w).bei >= 0) return; int f = naechstes(i); boolean da = stehtBei(f) == i; if (wartet < 0 && !still()) hinweis = was().toUpperCase(java.util.Locale.ROOT) + " " + h.name + (da ? ": STEHT BEREIT" : ": KOMMT IN " + MathUtils.ceil(bis(f, i)) + " S"); if (p.vehicle != null) { if (!still() && Math.abs(p.vehicle.speed) < 3) hinweis = "STEIG AUS UND NIMM: " + was().toUpperCase(java.util.Locale.ROOT); continue; }
            if (wartet >= 0) continue; if (nah(oben ? h.platz : h.tief, oben ? reichweite() : 4.5f)) { p.claimAction("WOHIN?"); if (w.controls.actionPressed) { w.controls.actionPressed = false; if (ch.blockcity.missions.MissionSystem.get(w).active != null && !still()) schalter(i); else ch.blockcity.nav.MapScreen.oev(w); } return; }
        }
    }
    private boolean nah(Vector3 q, float r) { float dx = q.x - w.player.pos.x, dz = q.z - w.player.pos.z; return dx * dx + dz * dz < r * r; }
    protected int naechstes(int h) { int b = 0; float bd = 1e9f; for (int i = 0; i < anzahl; i++) { float d = stehtBei(i) == h ? 0 : bis(i, h); if (d < bd) { bd = d; b = i; } } return b; }
    public void schalter(int h) {
        MenuPanel m = new MenuPanel(was() + ": " + schoen(halte.get(h).name)); if (w.wantedLevel > 1) { m.text = "Die Bahnpolizei steht am Perron. Häng zuerst die Sterne ab."; m.add("Weggehen", null, q -> MenuUi.close()); MenuUi.open(m); return; }
        m.text = "Wohin? Nach dem Kauf fährt es sofort. Unterwegs siehst du hinaus, und der Knopf ANKOMMEN überspringt den Rest.";
        for (int k = 1; k < halte.size; k++) { int z = (h + k) % halte.size, p = preis(h, z); MenuPanel.Item i = m.add(schoen(halte.get(z).name), MenuUi.chf(p), q -> { if (!w.spendMoney(p, was() + " nach " + schoen(halte.get(z).name))) return; MenuUi.close(); kaufen(h, z, false); }); i.sub = "Fahrzeit " + MathUtils.ceil((((halte.get(z).an - halte.get(h).ab) % runde) + runde) % runde / 10) * 10 + " Sekunden"; MenuUi.priceTag(i, w.money, p); }
        m.add("Ohne Billett einsteigen", "GRATIS", q -> { MenuUi.close(); kaufen(h, -1, true); }).sub = "Rundfahrt. Vielleicht kommt eine Kontrolle"; m.add("Hier bleiben", null, q -> MenuUi.close()); MenuUi.open(m);
    }
    /** Ich warte nicht lange: Die Uhr springt vor, bis das nächste Fahrzeug gleich da ist. */
    public void kaufen(int h, int z, boolean ohne) { gefuehrt = false; ziel = z; schwarz = ohne; wartet = h; dunkel = 1; Halt a = halte.get(h); w.player.pos.set(a.platz); w.player.vel.setZero(); w.camera.yaw = a.yaw; w.camera.snapTo(w); int f = naechstes(h); float d = bis(f, h); if (alle()) { if (stehtBei(f) != h && d > 12) { w.toast("Zusammen läuft der Fahrplan für alle gleich. Du steigst unterwegs zu.", 4, BLAU); einsteigen(f); return; } } else if (stehtBei(f) != h && d > 3.5f) uhr = (uhr + d - 3.5f) % runde; AudioSystem.play(w, "cash", .7f); }
    private void einsteigen(int f) { versatz = dabei = 0; faehrt = f; wartet = -1; int hier = stehtBei(f); float weg = zeitVon(f), ab = hier < 0 ? 0 : halte.get(hier).ab; if (!alle() && ab - weg > 2.5f) uhr = (uhr + ab - weg - 2.5f) % runde; sicht = 0; kontrolle = schwarz ? 14 : -1; dunkel = .9f; AudioSystem.play(w, ton(), .7f); w.player.vel.setZero(); }
    private void mitfahren(float dt) {
        var p = w.player; dabei += dt; if (p.dead) { ende(-1); return; } sitz(faehrt, p.pos); p.vel.setZero(); p.onGround = true; var c = w.controls; c.moveX = c.moveY = 0; c.jump = c.fire = false; blick(faehrt, dt);
        if (bSicht != null && bSicht.getippt || c.camPressed) sicht = (sicht + 1) % 3; int da = stehtBei(faehrt);
        if (kontrolle > 0 && da < 0 && (kontrolle -= dt) <= 0) { if (MathUtils.random() < .55f) { int b = 90; w.toast("Billettkontrolle! Keines dabei? Das macht " + MenuUi.chf(Math.min(b, Math.max(0, (int) w.money))) + ".", 5, ROT); if (w.money >= b) w.spendMoney(b, "Schwarzfahren"); else w.reportCrime("theft", p.pos, 1); } else w.toast("Der Kontrolleur schläft in Wagen drei. Glück gehabt.", 4, GOLD); }
        if (ziel >= 0 && da == ziel && dunkel <= 0) { ende(da); return; }
        if (ziel < 0 && da >= 0) { p.claimAction("AUSSTEIGEN"); if (c.actionPressed) { c.actionPressed = false; ende(da); return; } }
        if (bAnkommen != null && bAnkommen.getippt && gefuehrt) { Netzplan.get(w).ueberspringen(); return; } if (bAnkommen != null && bAnkommen.getippt) { int z = ziel >= 0 ? ziel : naechster(faehrt); float d = bis(faehrt, z); if (alle()) { ende(z); return; } if (d > 1) { uhr = (uhr + d + .2f) % runde; dunkel = 1; if (ziel < 0) ziel = z; } }
    }
    public void debugSicht() { sicht = (sicht + 1) % 3; }
    public void debugAnkommen() { if (faehrt >= 0) { int z = ziel >= 0 ? ziel : naechster(faehrt); if (alle()) { ende(z); return; } uhr = (uhr + bis(faehrt, z) + .2f) % runde; ziel = z; } }
    private void ende(int h) {
        versatz = 0; faehrt = -1; ziel = -1; w.camera.override = false; dunkel = 1; if (h < 0) return; Halt a = halte.get(h); w.player.pos.set(gefuehrt ? a.tief : a.platz); w.player.vel.setZero(); w.player.yaw = w.camera.yaw = a.yaw + (still() ? MathUtils.HALF_PI : 0); w.camera.snapTo(w); if (gefuehrt || still()) { gefuehrt = false; angekommen(h); return; } w.toast(schoen(a.name) + (a.hoch ? ". Der Lift am Ende vom Perron bringt dich hinunter." : ". Bitte alle Ausstiegswilligen aussteigen."), 5, GOLD); angekommen(h);
    }
    /** Für Aufträge: an welchem Halt ich zuletzt ausgestiegen bin. */
    public int zuletzt = -1; private void angekommen(int h) { zuletzt = h; }
    protected void tick(float dt) { }
    /** Wenn ich selber am Steuer bin, gibt es keine Mitfahrt. */
    protected boolean gesperrt() { return false; }
    public static String schoen(String s) { return ch.blockcity.politik.Politik.klein(s); }

    // ---------------------------------------------------------------- Anzeige
    protected void anmelden(GameScreen s, String id) { bAnkommen = s.touch.addButton(id + "An", "ANKOMMEN", -.2f, .3f, .1f, TouchControls.FOOT); bSicht = s.touch.addButton(id + "Sicht", "SICHT", -.44f, .3f, .08f, TouchControls.FOOT); bAnkommen.visible = bSicht.visible = false; s.hud.overlays.add(this); }
    @Override public void draw(GameWorld world, Hud hud) {
        if (st == null) return; boolean f = faehrt >= 0; if (gesperrt()) { if (dunkel > 0) dunkel = 0; return; } bSicht.visible = f; bAnkommen.visible = f && (!gefuehrt || dabei > 6 && dabei < 90 && (ziel < 0 || bis(faehrt, ziel) > 9 || !Netzplan.get(w).letzte())); bAnkommen.label = gefuehrt ? "SCHNELLER" : "ANKOMMEN"; if (f || war) GameScreen.current.touch.fahrt = f; war = f; float W = hud.W(), H = hud.H(), s = hud.scale; boolean frei = !w.paused && !hud.hideHud && !PhoneHud.istOffen();
        if (hinweis != null && frei && !f && Netzplan.get(w).bei < 0) { float tw = hud.textWidth(hinweis, .85f) + 16 * s, ty = H * .69f; hud.box(W / 2 - tw / 2, ty - 13 * s, tw, 18 * s, .1f, .3f, .55f, .92f); hud.drawText(hinweis, W / 2, ty, .85f, Color.WHITE, 1); }
        if (f && frei && !gefuehrt) {
            int na = stehtBei(faehrt), k = na >= 0 ? na : naechster(faehrt); float bw = W * .5f, bx = W * .5f - bw / 2, by = H * .15f, d = 3 * s, t = zeitVon(faehrt) / runde; hud.box(bx - 14 * s, by - 22 * s, bw + 28 * s, 40 * s, .05f, .08f, .13f, .85f); hud.box(bx, by - d / 2, bw, d, .4f, .46f, .55f, 1);
            for (int i = 0; i < halte.size; i++) { float hx = bx + bw * halte.get(i).an / runde, g = (i == ziel ? 9 : 6) * s; hud.box(hx - g / 2, by - g / 2, g, g, i == ziel ? 1 : .9f, i == ziel ? .8f : .92f, i == ziel ? .2f : .95f, 1); } hud.box(bx + bw * t - 5 * s, by - 5 * s, 10 * s, 10 * s, .9f, .2f, .18f, 1);
            hud.drawText(na >= 0 ? halte.get(na).name : "NÄCHSTER HALT " + halte.get(k).name, W / 2, by + 16 * s, .85f, GOLD, 1); hud.drawText(Math.round(schnell(faehrt) * 3.6f) + " KM/H" + (ziel >= 0 ? "   NOCH " + MathUtils.ceil(bis(faehrt, ziel)) + " S BIS " + halte.get(ziel).name : "   OHNE BILLETT"), W / 2, by - 9 * s, .75f, Color.WHITE, 1); hud.drawText(spruch((int) (w.time / 9)), W / 2, H * .05f, .75f, Color.LIGHT_GRAY, 1);
        }
        if (dunkel > 0) hud.box(0, 0, W, H, 0, 0, 0, Math.min(1, dunkel));
    }
    private boolean war;
}
