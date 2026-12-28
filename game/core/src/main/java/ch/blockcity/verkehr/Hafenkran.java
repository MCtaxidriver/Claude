package ch.blockcity.verkehr;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Plaetze;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.netz.Netz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Die Hafenkräne lassen sich fahren. Joystick dreht und schiebt die Laufkatze, ein Knopf greift und setzt ab. Container kann ich überall stapeln,
 * am Schiff oder am Lastzug gibt es Geld dafür. Auch parkierte Autos hängen am Haken.
 */
public final class Hafenkran implements GameSystem, Hud.Overlay {
    public static final float L = 12.2f, B = 2.9f, H = 2.8f; private static final int LOHN = 180, BONUS = 900; private static final float OBEN = 21, NAH = 7, WEIT = 36;
    private static final int[] FARBEN = {0xc03a2c, 0x2a5ab0, 0x3a8c4e, 0xe08a1c, 0xd8d6cc, 0xe0c233, 0x7a4c34}; private static final Color GOLD = new Color(1, .85f, .3f, 1), GRUEN = new Color(.45f, 1, .6f, 1), ROT = new Color(1, .5f, .4f, 1);
    /** Ein Container. y ist die Unterkante, laengs heisst: lang in X-Richtung. */
    static final class Kiste { float x, y, z; boolean laengs, offen; int farbe, nr; float[] fest; Ziel auf; boolean haengt; float dreh; ModelInstance bild; }
    /** Schiff oder Lastzug mit vier Plätzen. */
    static final class Ziel { float x, z, deck, weg, wegZiel, dx, dz, weit, rest; boolean laengs, bahn, laden; final Array<float[]> plaetze = new Array<>(); float[] boden; ModelInstance bild; int runde; String name; }
    static final class Kran { int nr; float x, z, y, a, r = 18, h = OBEN - 3, v; int schritt; Ziel ziel; Kiste last; Vehicle wagen; float hebtBis, fremdT; boolean portal; float naechste; }
    private final GameWorld w; private final Array<Kran> kraene = new Array<>(); private final Array<Kiste> kisten = new Array<>(); private Kran ich; private boolean druck; private float netzT, warnT; private final Vector3 v = new Vector3();
    private ModelInstance turm, katze, seil, haken, rahmen, rahmenGut, portal; private ModelInstance[] kistenBild;

    public static Hafenkran get(GameWorld w) { return w.system(Hafenkran.class); }
    public Hafenkran(GameWorld w) { this.w = w; }
    public static void install(ch.blockcity.GameScreen s) { s.hud.overlays.add(get(s.world)); }
    private ch.blockcity.input.TouchControls.TouchButton bGreif;
    private void knopf(boolean an) { ch.blockcity.GameScreen g = ch.blockcity.GameScreen.current; if (g == null) return; if (bGreif == null || g.touch.get("kranAn") != bGreif) bGreif = g.touch.addButton("kranAn", "GREIFEN", -.2f, .3f, .11f, ch.blockcity.input.TouchControls.FOOT); bGreif.visible = an; bGreif.label = ich != null && (ich.last != null || ich.wagen != null) ? "ABSETZEN" : "GREIFEN"; g.touch.fahrt = an; if (an && bGreif.getippt) druck = true; duellKnopf(an); }
    // ---------------------------------------------------------------- Duell
    /** Kran gegen Kran: Beide Schiffe sind leer, vier Container stehen auf dem Platz. Wer zuerst voll beladen hat, gewinnt. Allein fährt der Computer den anderen Kran. */
    private Kran gegner; private boolean bot; private float duellT, duellStart; private static float botTempo = 1; private int botS; private Kiste botK; private float bx, bz, by, botWarte; private boolean tippDuell; private ch.blockcity.input.TouchControls.TouchButton bDuell; private static final int SIEG = 1500;
    public boolean duell() { return gegner != null; }
    private void duellKnopf(boolean an) { ch.blockcity.GameScreen g = ch.blockcity.GameScreen.current; if (g == null) return; if (bDuell == null || g.touch.get("duellAn") != bDuell) bDuell = g.touch.addButton("duellAn", "DUELL", -.43f, .27f, .075f, ch.blockcity.input.TouchControls.FOOT); bDuell.visible = an && ich != null && ich.ziel != null; bDuell.label = gegner == null ? "DUELL" : "AUFGEBEN"; if (an && bDuell.getippt) tippDuell = true; }
    public void herausfordern() {
        if (ich == null || ich.ziel == null) return; if (ich.last != null || ich.wagen != null) { warnen("Zuerst absetzen."); return; } Kran g = null; float bd = 1e18f; for (Kran k : kraene) { if (k == ich || k.ziel == null) continue; float d = Vector3.dst2(k.x, 0, k.z, ich.x, 0, ich.z) - (k.fremdT > 0 ? 1e12f : 0); if (d < bd) { bd = d; g = k; } } if (g == null) return;
        boolean mensch = g.fremdT > 0; if (mensch) Netz.inst.sende("XD|" + ich.nr + "|" + g.nr); los(g, !mensch);
    }
    private void los(Kran g, boolean computer) { gegner = g; bot = computer; duellT = 0; duellStart = 3.5f; botS = 0; botK = null; botWarte = 1.5f; ruesten(ich); ruesten(g); AudioSystem.play(w, "horn", .8f); w.toast(computer ? "Der andere Kran nimmt an. Vier Container aufs Schiff, wer ist schneller?" : "Kranduell! Vier Container aufs Schiff, wer ist schneller?", 5, GOLD); }
    /** Schiff an den Platz, Deck leer, seine Container auf den Boden daneben. */
    private void ruesten(Kran k) {
        Ziel t = k.ziel; t.weg = t.wegZiel = t.rest = 0; t.laden = true; if (t.boden == null) boden(t, true); int frei = 0; for (Kiste c : kisten) if (!c.haengt && c.auf == null && erreichbar(k, c.x, c.z)) frei++;
        for (Kiste c : kisten) { if (c.auf != t || c.haengt) continue; fest(c, false); c.auf = null; float[] q = stellplatz(k); if (q == null) { c.auf = t; c.x = t.x; c.z = t.z; c.y = -40; c.auf = null; continue; } setzen(c, q[0], q[1], q[2], q[3] > 0, null); }
    }
    private boolean erreichbar(Kran k, float x, float z) { float d = Vector3.dst(x, 0, z, k.x, 0, k.z); return d > NAH && d < WEIT; }
    private float[] stellplatz(Kran k) {
        for (float r = 13; r < WEIT - 3; r += 3.2f) for (int i = 0; i < 24; i++) for (int l = 0; l < 2; l++) { float g = i * MathUtils.PI2 / 24, x = k.x + MathUtils.sin(g) * r, z = k.z + MathUtils.cos(g) * r, ax = (l == 1 ? L : B) / 2 + .4f, az = (l == 1 ? B : L) / 2 + .4f, lo = 1e9f, hi = -1e9f; boolean gut = true; if (Math.abs(x - k.x) < ax + 5 && Math.abs(z - k.z) < az + 5) continue; for (float a = -1; a <= 1.01f && gut; a += .25f) for (float b = -1; b <= 1.01f; b += .25f) { float px = x + a * ax, pz = z + b * az; if (w.city.wasser(px, pz) || w.city.oben(px, pz, 1e6f) > -500) { gut = false; break; } float h = w.city.boden(px, pz); lo = Math.min(lo, h); hi = Math.max(hi, h); } if (gut && hi - lo < .4f) return new float[]{x, hi, z, l}; }
        return null;
    }
    private void duell(float dt) {
        if (gegner == null) return; if (ich == null || ich.ziel == null) { ende(false, "Du bist ausgestiegen. Das Duell geht an den anderen Kran."); return; } if (duellStart > 0) { float v0 = duellStart; duellStart -= dt; if (MathUtils.ceil(v0) != MathUtils.ceil(duellStart)) AudioSystem.play(w, "klack", 1); return; } duellT += dt;
        if (bot) computer(gegner, dt * botTempo); if (belegt(ich.ziel) >= ich.ziel.plaetze.size) { ende(true, "Gewonnen in " + Math.round(duellT) + " Sekunden!"); return; } if (belegt(gegner.ziel) >= gegner.ziel.plaetze.size) ende(false, "Der andere Kran war schneller.");
    }
    private void ende(boolean sieg, String text) { if (bot) { botTempo = MathUtils.clamp(botTempo + (sieg ? .15f : -.1f), .7f, 2); if (gegner.last != null) { Kiste c = gegner.last; gegner.last = null; float[] q = stellplatz(gegner); if (q != null) setzen(c, q[0], q[1], q[2], q[3] > 0, null); else c.haengt = false; } } gegner = null; w.toast(text, 5, sieg ? GRUEN : ROT); if (sieg) { w.addMoney(SIEG, "Kranduell gewonnen"); ch.blockcity.missions.Achievements.gib(w, "Hafenmeisterin"); } AudioSystem.play(sieg ? "erfolg" : "gescheitert", .8f, 1); }
    /** Der Computer macht dieselben Bewegungen wie ich: hinfahren, senken, packen, heben, zum Schiff, absetzen. */
    private void computer(Kran k, float dt) {
        if ((botWarte -= dt) > 0) return; switch (botS) {
            case 0 -> { botK = null; float bd = 1e9f; for (Kiste c : kisten) { if (c.haengt || c.auf != null || c.fest == null || !erreichbar(k, c.x, c.z) || oben(c)) continue; float d = Vector3.dst2(c.x, 0, c.z, k.ziel.x, 0, k.ziel.z); if (d < bd) { bd = d; botK = c; } } if (botK == null) { botWarte = 2; return; } bx = botK.x; bz = botK.z; by = botK.y - k.y + H; botS = 1; }
            case 1, 4 -> { if (hin(k, dt)) { botS++; botWarte = .5f; } }
            case 2 -> { k.h -= 12 * dt; if (k.h <= by) { k.h = by; if (botK.haengt || botK.auf != null) { botS = 6; return; } k.last = botK; botK.haengt = true; fest(botK, false); AudioSystem.playAt("klack", v.set(botK.x, botK.y, botK.z), .6f); botS = 3; botWarte = .4f; } }
            case 3 -> { k.h += 12 * dt; if (k.h >= OBEN - 2) { float[] s = platz(k.ziel, k.ziel.x, k.ziel.z, 1000); if (s == null) { botS = 6; return; } bx = k.ziel.x + s[0]; bz = k.ziel.z + s[2]; by = k.ziel.deck + s[1] - k.y + H; botS = 4; } }
            case 5 -> { k.h -= 12 * dt; if (k.h <= by) { k.h = by; Kiste c = k.last; k.last = null; if (c != null) { setzen(c, bx, by + k.y - H, bz, k.ziel.laengs, k.ziel); AudioSystem.playAt("crash", v.set(c.x, c.y, c.z), .6f); } botS = 6; botWarte = .4f; } }
            default -> { k.h += 12 * dt; if (k.h >= OBEN - 2) botS = 0; }
        } mittragen(k, dt);
    }
    private boolean hin(Kran k, float dt) { float dx = bx - k.x, dz = bz - k.z, r = (float) Math.sqrt(dx * dx + dz * dz), a = MathUtils.atan2(dx, dz) - k.a; while (a > MathUtils.PI) a -= MathUtils.PI2; while (a < -MathUtils.PI) a += MathUtils.PI2; k.a += MathUtils.clamp(a, -.36f * dt, .36f * dt); k.r += MathUtils.clamp(r - k.r, -6 * dt, 6 * dt); return Math.abs(a) < .003f && Math.abs(r - k.r) < .03f; }

    /** Der nächste Kran, für die Karte und das Handy. */
    public Vector3 ort(int i) { Kran k = kraene.get(i); return new Vector3(k.x + 4, k.y, k.z + 4); }

    /** Kräne der Karte übernehmen, einen am Güterbahnhof dazustellen und die Container in Reichweite beweglich machen. */
    public void aufstellen() {
        CityMap m = w.city; for (int i = 0; i < m.buildings.size; i++) { var b = m.buildings.get(i); if (!b.weg && "Crane".equals(b.name)) kran((b.x0 + b.x1) * CityMap.CELL / 2, (b.z0 + b.z1) * CityMap.CELL / 2, false); }
        gleiskran(); for (int i = 0; i < m.buildings.size; i++) { var b = m.buildings.get(i); if (b.weg || !"Container".equals(b.name)) continue; float cx = (b.x0 + b.x1) * CityMap.CELL / 2, cz = (b.z0 + b.z1) * CityMap.CELL / 2; for (Kran k : kraene) { float d = Vector3.dst(cx, 0, cz, k.x, 0, k.z); if (d > WEIT + 1 || d < NAH + 3) continue; frei(i, b); int quer = b.z1 - b.z0 > 1 ? 4 : 2, hoch = Math.min(2, Math.max(1, Math.round(b.height / 3))); for (int q = 0; q < quer; q++) for (int h = 0; h < hoch; h++) neu(cx, m.boden(cx, cz) + h * H, cz + (q - (quer - 1) / 2f) * 3.5f, true, null); break; } }
        for (Kran k : kraene) { m.pois.add(new CityMap.PointOfInterest("landmark", k.portal ? "Güterkran Eisenau" : "Hafenkran", k.x, k.z)); k.ziel = ziel(k); if (k.ziel != null) { beladen(k.ziel); boden(k.ziel, true); } }
    }
    private Kran kran(float x, float z, boolean portal) { Kran k = new Kran(); k.nr = kraene.size; k.x = x; k.z = z; k.y = w.city.boden(x, z); k.portal = portal; kraene.add(k); return k; }
    private void frei(int nr, CityMap.Building b) { b.weg = true; for (int z = b.z0; z < b.z1; z++) for (int x = b.x0; x < b.x1; x++) { int i = CityMap.idx(x, z); if (w.city.buildingId[i] == nr) w.city.buildingId[i] = -1; w.city.tiles[i] = b.x0 > 400 ? CityMap.WERKHOF : CityMap.PLAZA; } }
    /** Am Güterbahnhof Eisenau stehen die meisten Container, dort fehlte ein Kran. */
    private void gleiskran() {
        CityMap m = w.city; for (int s = 0; s < 20; s++) { int cx = 440 + (s % 2 == 0 ? s / 2 : -s / 2 - 1), cz = 561; if (m.tile(cx, cz) != CityMap.WERKHOF || m.tile(cx + 1, cz) != CityMap.WERKHOF) continue; float x = cx * CityMap.CELL + 4, z = cz * CityMap.CELL + 5; if (m.plaetze.belegt(x, z, 5)) continue;
            m.plaetze.reserviere(Plaetze.platz("Kran", x, z, 0, 0, 0, 4.4f, 4.4f)); float y = m.boden(x, z); for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) m.fest(x + a * 3.2f - .5f, y, z + b * 3.2f - .5f, x + a * 3.2f + .5f, y + 22, z + b * 3.2f + .5f); m.fest(x - 4.2f, y + 21.7f, z - 4.2f, x + 4.2f, y + 23.3f, z + 4.2f); kran(x, z, true); return; }
    }
    private boolean wasser(float x, float z, float hx, float hz) { for (float i = -1; i <= 1; i += .25f) for (float j = -1; j <= 1; j += .5f) if (!w.city.wasser(x + i * hx, z + j * hz)) return false; return true; }
    /** Der nächste Liegeplatz im Wasser, sonst das Gleis. */
    private Ziel ziel(Kran k) {
        Ziel t = new Ziel(); float best = 1e9f; for (int lang = 0; lang < 2; lang++) for (float dx = -36; dx <= 36; dx += 1.5f) for (float dz = -36; dz <= 36; dz += 1.5f) { float d = (float) Math.sqrt(dx * dx + dz * dz); if (d < 14 || d > WEIT - 1.5f || d >= best) continue; if (!wasser(k.x + dx, k.z + dz, lang == 1 ? 11 : 4.8f, lang == 1 ? 4.8f : 11)) continue; best = d; t.x = k.x + dx; t.z = k.z + dz; t.laengs = lang == 1; }
        if (best < 1e8f) { // Schiff: zwei nebeneinander, zwei übereinander, und eine freie Ausfahrt
            t.deck = 1.1f; t.name = "SCHIFF"; for (int h = 0; h < 2; h++) for (int s = -1; s <= 1; s += 2) t.plaetze.add(new float[]{t.laengs ? 0 : s * 1.6f, h * H, t.laengs ? s * 1.6f : 0}); float weit = 0; for (int s = 0; s < 4; s++) { float ux = s < 2 ? 0 : s == 2 ? 1 : -1, uz = s == 0 ? 1 : s == 1 ? -1 : 0, l = 0; while (l < 170 && wasser(t.x + ux * l, t.z + uz * l, 5, 5)) l += 6; if ((ux != 0) == t.laengs) l *= 1.5f; if (l > weit) { weit = l; t.dx = ux; t.dz = uz; } } t.weit = Math.min(170, weit); return t;
        }
        if (!k.portal) return null; t.bahn = true; t.name = "LASTZUG"; t.laengs = true; t.x = k.x; t.z = 563 * CityMap.CELL + 4; t.deck = w.city.boden(t.x, t.z) + 1.25f; t.dx = 1; t.weit = 150; for (int h = 0; h < 2; h++) for (int s = -1; s <= 1; s += 2) t.plaetze.add(new float[]{s * 6.8f, h * H, 0}); return t;
    }
    private void beladen(Ziel t) { for (float[] p : t.plaetze) neu(t.x + p[0], t.deck + p[1], t.z + p[2], t.laengs, t); t.laden = false; t.rest = t.plaetze.size; }
    private void boden(Ziel t, boolean da) { if (t.boden != null) { w.city.nimm(t.boden); t.boden = null; } if (!da) return; float hx = t.bahn ? 13.4f : t.laengs ? 9.5f : 4.2f, hz = t.bahn ? 1.6f : t.laengs ? 4.2f : 9.5f; t.boden = new float[]{t.x - hx, t.deck - (t.bahn ? 1.2f : 2), t.z - hz, t.x + hx, t.deck, t.z + hz}; w.city.stelle(t.boden); }
    private Kiste neu(float x, float y, float z, boolean laengs, Ziel auf) { Kiste c = new Kiste(); c.nr = kisten.size; c.x = x; c.y = y; c.z = z; c.laengs = laengs; c.auf = auf; c.farbe = (c.nr * 5 + (int) x) % FARBEN.length; kisten.add(c); fest(c, true); return c; }
    private void fest(Kiste c, boolean ja) { if (c.fest != null) { w.city.nimm(c.fest); c.fest = null; } if (!ja) return; float hx = (c.laengs ? L : B) / 2, hz = (c.laengs ? B : L) / 2; w.city.stelle(c.fest = new float[]{c.x - hx, c.y, c.z - hz, c.x + hx, c.y + H, c.z + hz}); }

    // ---------------------------------------------------------------- Ablauf
    private int belegt(Ziel t) { int n = 0; for (Kiste c : kisten) if (c.auf == t && !c.haengt) n++; return n; }
    private float hx(Kran k) { return k.x + MathUtils.sin(k.a) * k.r; } private float hz(Kran k) { return k.z + MathUtils.cos(k.a) * k.r; }
    @Override public void update(GameWorld world, float dt) {
        if (warnT > 0) warnT -= dt; duell(dt); for (Kran k : kraene) { if (k.ziel != null) fahrplan(k.ziel, dt); if (k.fremdT > 0) k.fremdT -= dt; }
        Player p = w.player; if (ich == null) { if (p.dead || p.vehicle != null || w.city.fremd != null || w.city.keller != null || p.swimming || ch.blockcity.economy.MenuUi.isOpen()) return;
            for (Kran k : kraene) { float dx = p.pos.x - k.x, dz = p.pos.z - k.z; if (dx * dx + dz * dz > 6.4f * 6.4f || p.pos.y > k.y + 3) continue; p.claimAction(k.fremdT > 0 ? "BESETZT" : "KRAN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; if (k.fremdT <= 0) einsteigen(k); } return; }
            for (Kiste c : kisten) { if (c.haengt || c.offen || c.fest == null || Math.abs(p.pos.y - c.y) > 1) continue; float ex = Math.abs(p.pos.x - c.x) - (c.laengs ? L : B) / 2, ez = Math.abs(p.pos.z - c.z) - (c.laengs ? B : L) / 2; if ((c.laengs ? ex : ez) > 0 && (c.laengs ? ex : ez) < 1.2f && (c.laengs ? ez : ex) < 0) { p.claimAction("ÖFFNEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; oeffnen(c); } return; } } return; }
        if (p.dead || p.vehicle != null) { aussteigen(false); return; } fahren(ich, dt);
    }
    private void oeffnen(Kiste c) { c.offen = true; AudioSystem.playAt("door", w.player.pos, 1); float q = MathUtils.random(); if (q < .3f) { int g = 50 * MathUtils.random(1, 8); w.addMoney(g, "Im Container vergessen"); } else w.toast(new String[]{"Leer. Aber es riecht nach Bananen.", "Zwölftausend Gartenzwerge. Alle schauen dich an.", "Ein zweiter, kleinerer Container.", "Nur ein Zettel: Bitte wieder schliessen.", "Skischuhe. Alle links.", "Jemand hat hier drin ein Velo parkiert. Rechnung liegt bei."}[MathUtils.random(5)], 4); }
    private void einsteigen(Kran k) { ich = k; druck = false; w.player.vel.setZero(); AudioSystem.play(w, "door", 1); w.toast("Joystick dreht und schiebt den Haken. Der Knopf greift und setzt ab.", 6, GOLD); }
    public void aussteigen(boolean stehen) { Kran k = ich; ich = null; w.camera.override = false; knopf(false); if (stehen) { w.player.pos.set(k.x + 5, k.y + .05f, k.z + 5); w.player.vel.setZero(); w.player.gesteT = 0; } w.camera.snapTo(w); }

    private void fahren(Kran k, float dt) {
        Player p = w.player; var c = w.controls; knopf(true); if (tippDuell) { tippDuell = false; if (gegner == null) herausfordern(); else ende(false, "Aufgegeben."); } if (duellStart > 0 && gegner != null) { c.moveX = c.moveY = 0; druck = false; } p.claimAction("AUSSTEIGEN"); if (c.actionPressed) { c.actionPressed = false; if (k.schritt == 0) { aussteigen(true); return; } } boolean greif = druck || c.jump && k.schritt == 0; druck = false; float mx = c.moveX, my = c.moveY; c.moveX = c.moveY = 0; c.jump = c.fire = false;
        boolean voll = k.last != null || k.wagen != null; float ziel = 0;
        if (k.schritt == 0) { k.v += (-mx * .62f - k.v) * Math.min(1, dt * 3); k.a += k.v * dt; k.r = MathUtils.clamp(k.r + my * 11 * dt, NAH, WEIT); if (Math.abs(mx) + Math.abs(my) < .1f) helfen(k, dt); float o = OBEN - 1; k.h += MathUtils.clamp(o - (voll ? 0 : 1) - k.h, -9 * dt, 9 * dt); if (greif) start(k); }
        else if (k.schritt == 1) { k.v = 0; k.h -= 13 * dt; if (k.h <= k.hebtBis) { k.h = k.hebtBis; unten(k); k.schritt = 2; } } else { k.h += 13 * dt; if (k.h >= OBEN - 2) k.schritt = 0; }
        mittragen(k, dt); v.set(MathUtils.sin(k.a), 0, MathUtils.cos(k.a)); p.pos.set(k.x + v.x * 3.4f, k.y + 20.4f, k.z + v.z * 3.4f); p.vel.setZero(); p.onGround = true; p.yaw = k.a; p.geste = 8; p.gesteT = .3f;
        var cam = w.camera; cam.override = true; float t = Math.min(1, dt * 5), e = 12; e = k.r - 21; v.set(k.x + v.x * e + v.z * 17, k.y + 29, k.z + v.z * e - v.x * 17); if (cam.overridePos.dst2(v) > 90 * 90) cam.overridePos.set(v); else cam.overridePos.lerp(v, t); v.set(hx(k), k.y + Math.max(1, k.h * .3f), hz(k)); if (cam.overrideLook.dst2(v) > 90 * 90) cam.overrideLook.set(v); else cam.overrideLook.lerp(v, t); cam.overrideFov = 58; cam.overrideUp.set(0, 1, 0);
        if ((netzT -= dt) <= 0 && Netz.zusammen()) { netzT = .2f; Netz.inst.sende("XK|" + k.nr + "|" + z(k.a) + "|" + z(k.r) + "|" + z(k.h) + "|" + (k.last == null ? -1 : k.last.nr)); }
    }
    private static String z(float f) { return String.valueOf(Math.round(f * 100) / 100f); }
    /** Lässt man los, rutscht der Haken das letzte Stück von selbst über den nächsten Container oder den freien Platz. */
    private void helfen(Kran k, float dt) {
        float x = hx(k), z = hz(k), bx = 0, bz = 0, best = 3.2f * 3.2f; if (k.last == null && k.wagen == null) { for (Kiste c : kisten) { if (c.haengt || c.fest == null || oben(c)) continue; float d = Vector3.dst2(c.x, 0, c.z, x, 0, z); if (d < best) { best = d; bx = c.x; bz = c.z; } } } else if (k.last != null && k.ziel != null && k.ziel.laden && k.ziel.weg == 0) { float[] s = platz(k.ziel, x, z, 3.2f); if (s != null) { best = 0; bx = k.ziel.x + s[0]; bz = k.ziel.z + s[2]; } } if (best >= 3.2f * 3.2f) return;
        float dx = bx - k.x, dz = bz - k.z, r = (float) Math.sqrt(dx * dx + dz * dz), a = MathUtils.atan2(dx, dz) - k.a; while (a > MathUtils.PI) a -= MathUtils.PI2; while (a < -MathUtils.PI) a += MathUtils.PI2; k.a += MathUtils.clamp(a, -.12f * dt, .12f * dt); k.r += MathUtils.clamp(r - k.r, -2 * dt, 2 * dt);
    }
    /** Steht auf diesem Container noch einer? */
    private boolean oben(Kiste c) { for (Kiste q : kisten) if (q != c && !q.haengt && Math.abs(q.y - c.y - H) < .3f && Math.abs(q.x - c.x) < (c.laengs ? L * .8f : B * .8f) && Math.abs(q.z - c.z) < (c.laengs ? B * .8f : L * .8f)) return true; return false; }
    /** Der tiefste freie Platz auf dem Schiff in der Nähe, oder null. */
    private float[] platz(Ziel t, float x, float z, float weit) { float[] best = null; float bd = 1e9f; for (float[] s : t.plaetze) { boolean voll = false, unter = s[1] == 0; for (Kiste c : kisten) { if (c.haengt || c.auf != t) continue; float ex = Math.abs(c.x - t.x - s[0]) + Math.abs(c.z - t.z - s[2]), ey = c.y - t.deck - s[1]; if (ex < .5f && Math.abs(ey) < .3f) voll = true; if (ex < .5f && Math.abs(ey + H) < .3f) unter = true; } if (voll || !unter) continue; float d = Vector3.dst2(t.x + s[0], 0, t.z + s[2], x, 0, z) + s[1] * .1f; if (d < bd) { bd = d; best = s; } } return best != null && Vector3.dst2(t.x + best[0], 0, t.z + best[2], x, 0, z) < weit * weit ? best : null; }

    private void warnen(String s) { if (warnT > 0) return; warnT = 2; w.toast(s, 2.5f, ROT); AudioSystem.play(w, "klack", 1); }
    private Kiste griff; private Vehicle griffWagen; private float zx, zy, zz; private boolean zl; private Ziel zt;
    private void start(Kran k) {
        float x = hx(k), z = hz(k);
        if (k.last == null && k.wagen == null) { // greifen
            griff = null; griffWagen = null; float hoch = -99; for (Kiste c : kisten) { if (c.haengt || c.fest == null) continue; if (Math.abs(c.x - x) < (c.laengs ? L / 2 : B / 2 + .8f) && Math.abs(c.z - z) < (c.laengs ? B / 2 + .8f : L / 2) && c.y > hoch) { hoch = c.y; griff = c; } }
            if (griff != null && griff.auf != null && griff.auf.laden) { warnen("Dieser Container ist schon verladen."); return; } if (griff == null) for (int i = 0; i < w.vehicles.size; i++) { Vehicle q = w.vehicles.get(i); if (q instanceof Car && q.driver == null && !q.removed && !q.display && Vector3.dst2(q.pos.x, 0, q.pos.z, x, 0, z) < 3.4f * 3.4f) griffWagen = q; }
            if (griff != null) k.hebtBis = griff.y - k.y + H; else if (griffWagen != null) k.hebtBis = griffWagen.pos.y - k.y + griffWagen.dachHoehe(); else { warnen("Unter dem Haken ist nichts."); return; } k.schritt = 1; AudioSystem.play(w, "klack", 1); return;
        }
        if (k.wagen != null) { k.hebtBis = w.groundHeight(x, z, k.y + 18) - k.y + k.wagen.dachHoehe() + .1f; if (w.city.wasser(x, z)) k.hebtBis = 4; k.schritt = 1; return; }
        zl = k.last.laengs; zx = x; zz = z; zt = null; Ziel t = k.ziel; float[] s = t == null || t.weg != 0 ? null : platz(t, x, z, 4.5f);
        if (s != null || t != null && t.weg == 0 && Math.abs(x - t.x) < (t.laengs ? 13 : 5) && Math.abs(z - t.z) < (t.laengs ? 5 : 13)) { if (!t.laden) { warnen("Zuerst alles ausladen."); return; } if (s == null) { warnen("Hier ist kein Platz frei."); return; } zx = t.x + s[0]; zz = t.z + s[2]; zy = t.deck + s[1]; zl = t.laengs; zt = t; }
        else { for (Kiste c : kisten) if (!c.haengt && c.fest != null && Math.abs(c.x - x) < (c.laengs ? 4 : 1.7f) && Math.abs(c.z - z) < (c.laengs ? 1.7f : 4)) { zx = c.x; zz = c.z; zl = c.laengs; } // auf einem Stapel einrasten
            float lo = 1e9f, hi = -1e9f, ax = (zl ? L : B) / 2 - .15f, az = (zl ? B : L) / 2 - .15f; for (float i = -1; i <= 1.01f; i += .25f) for (float j = -1; j <= 1.01f; j += .5f) { float px = zx + (zl ? i : j) * ax, pz = zz + (zl ? j : i) * az, g = w.city.wasser(px, pz) && w.groundHeight(px, pz, k.y + 18) < .3f ? -50 : w.groundHeight(px, pz, k.y + 18); lo = Math.min(lo, g); hi = Math.max(hi, g); } if (lo < -5) { warnen("Container schwimmen nicht lange."); return; } if (hi - lo > .5f) { warnen("Hier steht er schief. Such einen flachen Platz."); return; } if (hi - k.y > OBEN - 2 * H - 1) { warnen("Höher geht es nicht."); return; } zy = hi; }
        k.hebtBis = zy - k.y + H; k.schritt = 1; AudioSystem.play(w, "klack", 1);
    }
    /** Der Haken ist unten: packen oder loslassen. */
    private void unten(Kran k) {
        if (k.last == null && k.wagen == null) { if (griff != null && !griff.haengt) { k.last = griff; vonSchiff = griff.auf; griff.haengt = true; griff.auf = null; fest(griff, false); } else if (griffWagen != null && !griffWagen.removed) { k.wagen = griffWagen; k.wagen.amHaken = true; } AudioSystem.play(w, "crash", .5f); return; }
        if (k.wagen != null) { k.wagen.amHaken = false; k.wagen.speed = 0; k.wagen = null; AudioSystem.play(w, "klack", 1); return; }
        Kiste c = k.last; k.last = null; setzen(c, zx, zy, zz, zl, zt); w.camera.shake(.18f); AudioSystem.play(w, "crash", .8f); quetschen(c); if (Netz.zusammen()) Netz.inst.sende("XS|" + k.nr + "|" + c.nr + "|" + z(zx) + "|" + z(zy) + "|" + z(zz) + "|" + (zl ? 1 : 0) + "|" + (zt == null ? 0 : 1));
        Ziel t = k.ziel; if (t == null) return; if (vonSchiff == t && zt == null) { w.addMoney(LOHN, "Container entladen"); if (belegt(t) == 0) w.toast(t.name.charAt(0) + t.name.substring(1).toLowerCase(java.util.Locale.ROOT) + " leer. Jetzt vier Container aufladen.", 5, GOLD); } else if (zt == t) { w.addMoney(LOHN, "Container verladen"); if (belegt(t) == t.plaetze.size) { w.addMoney(BONUS, "Alles verladen"); ch.blockcity.missions.Achievements.gib(w, "Kranführerin"); AudioSystem.playAt("horn", v.set(t.x, 2, t.z), 1); } } vonSchiff = null;
    }
    private Ziel vonSchiff;
    private void setzen(Kiste c, float x, float y, float z, boolean l, Ziel t) { c.x = x; c.y = y; c.z = z; c.laengs = l; c.auf = t; c.haengt = false; c.offen = false; fest(c, true); }
    /** Was unter dem Container steht, hat Pech. */
    private void quetschen(Kiste c) { float ax = (c.laengs ? L : B) / 2 + .6f, az = (c.laengs ? B : L) / 2 + .6f; for (int i = 0; i < w.vehicles.size; i++) { Vehicle q = w.vehicles.get(i); if (!q.removed && Math.abs(q.pos.x - c.x) < ax && Math.abs(q.pos.z - c.z) < az && Math.abs(q.pos.y - c.y) < 2) q.damage(9999, null); } for (int i = 0; i < w.npcs.size; i++) { var q = w.npcs.get(i); if (Math.abs(q.pos.x - c.x) < ax && Math.abs(q.pos.z - c.z) < az && Math.abs(q.pos.y - c.y) < 2) { q.damage(400, w.player); w.reportCrime("Container abgestellt", q.pos, 2); } } }
    private void mittragen(Kran k, float dt) {
        float x = hx(k), z = hz(k); if (k.last != null) { Kiste c = k.last; float n = k.schritt == 1 && ich == k ? Math.min(1, dt * 6) : 1; c.x = k.schritt == 1 && ich == k ? c.x + (zx - c.x) * n : x; c.z = k.schritt == 1 && ich == k ? c.z + (zz - c.z) * n : z; c.y = k.y + k.h - H; if (k.schritt == 1 && ich == k) c.laengs = zl; else if (k.ziel != null && Vector3.dst2(x, 0, z, k.ziel.x, 0, k.ziel.z) < 13 * 13) c.laengs = k.ziel.laengs; c.dreh += ((c.laengs ? 0 : 90) - c.dreh) * Math.min(1, dt * 4); }
        if (k.wagen != null) { if (k.wagen.removed || k.wagen.exploded) { k.wagen.amHaken = false; k.wagen = null; } else { k.wagen.pos.set(x, k.y + k.h - k.wagen.dachHoehe() - .1f, z); k.wagen.speed = 0; } }
    }
    /** Voll beladen fährt es ab und kommt mit neuer Ware zurück. */
    private void fahrplan(Ziel t, float dt) {
        if (t.weg == 0 && t.wegZiel == 0) { int n = belegt(t); if (!t.laden && n == 0) { t.laden = true; } else if (t.laden && n == t.plaetze.size) { t.rest -= dt; if (t.rest < -1.6f) { boden(t, false); for (Kiste c : kisten) if (c.auf == t) fest(c, false); t.wegZiel = 1; t.rest = 0; } } else t.rest = 0; return; }
        float alt = weg(t); if (t.wegZiel == 1) { t.weg = Math.min(1, t.weg + dt / 9); if (t.weg >= 1) { t.wegZiel = 0; t.runde++; for (Kiste c : kisten) if (c.auf == t) { c.farbe = (c.farbe + 2 + c.nr % 3) % FARBEN.length; c.bild = null; c.offen = false; } } } else { t.weg = Math.max(0, t.weg - dt / 9); }
        float d = weg(t) - alt; for (Kiste c : kisten) if (c.auf == t && !c.haengt) { c.x += t.dx * d; c.z += t.dz * d; } if (t.weg == 0) { t.laden = false; int i = 0; for (Kiste c : kisten) if (c.auf == t && !c.haengt && i < t.plaetze.size) { float[] s = t.plaetze.get(i++); c.x = t.x + s[0]; c.y = t.deck + s[1]; c.z = t.z + s[2]; c.laengs = t.laengs; fest(c, true); } boden(t, true); t.rest = 0; if (ich != null && ich.ziel == t) w.toast("Neue Ware ist da. Zuerst ausladen.", 4, GOLD); }
    }
    private static float weg(Ziel t) { return t.weg * t.weg * t.weit; }

    public void vonNetz(String[] p) {
        if (p[1].equals("XD")) { int m = Integer.parseInt(p[3]); if (ich != null && ich.nr == m && gegner == null && ich.last == null && ich.ziel != null) { int q = Integer.parseInt(p[2]); if (q >= 0 && q < kraene.size && kraene.get(q).ziel != null) los(kraene.get(q), false); } return; }
        int n = Integer.parseInt(p[2]); if (n < 0 || n >= kraene.size) return; Kran k = kraene.get(n); if (k == ich) return;
        if (p[1].equals("XK")) { k.fremdT = 1.5f; k.a = Float.parseFloat(p[3]); k.r = Float.parseFloat(p[4]); k.h = Float.parseFloat(p[5]); int i = Integer.parseInt(p[6]); if (i >= 0 && i < kisten.size && k.last != kisten.get(i)) { k.last = kisten.get(i); k.last.haengt = true; k.last.auf = null; fest(k.last, false); } if (i < 0) k.last = null; mittragen(k, .2f); return; }
        int i = Integer.parseInt(p[3]); if (i < 0 || i >= kisten.size) return; if (k.last == kisten.get(i)) k.last = null; setzen(kisten.get(i), Float.parseFloat(p[4]), Float.parseFloat(p[5]), Float.parseFloat(p[6]), p[7].equals("1"), p[8].equals("1") ? k.ziel : null);
    }

    // ---------------------------------------------------------------- Bild
    @Override public void draw(GameWorld world, Hud hud) {
        if (ich == null || w.paused || hud.hideHud) return; float s = hud.scale, W = hud.W(), H2 = hud.H(); Ziel t = ich.ziel; String a = t == null ? "FREIER KRAN" : t.weg > 0 || t.wegZiel > 0 ? t.name + (t.wegZiel > 0 ? " FÄHRT AB" : " KOMMT ZURÜCK") : t.laden ? t.name + " BELADEN  " + belegt(t) + " VON " + t.plaetze.size : t.name + " AUSLADEN, NOCH " + belegt(t), b = t == null ? "STAPLE, WAS DU WILLST" : t.weg > 0 || t.wegZiel > 0 ? "STAPLE SOLANGE, WAS DU WILLST" : t.laden ? "VOM PLATZ AUFS DECK, " + LOHN + " CHF PRO STÜCK, VOLL " + BONUS : "VOM DECK AUF DEN PLATZ, " + LOHN + " CHF PRO STÜCK";
        if (gegner != null) { a = duellStart > 0 ? "START IN " + MathUtils.ceil(duellStart) : "DU " + belegt(ich.ziel) + "   GEGNER " + belegt(gegner.ziel) + "   VON 4"; b = duellStart > 0 ? "KRAN GEGEN KRAN, WER HAT ZUERST VIER AUF DEM DECK?" : Math.round(duellT) + " SEKUNDEN, DER SIEGER BEKOMMT " + SIEG + " CHF"; }
        ch.blockcity.spass.Spass.tafel(hud, a, b, GOLD);
    }
    private static Bau kiste(int f) {
        Bau b = new Bau(); int d = dunkel(f, .8f), h = dunkel(f, 1.12f); b.q(f, 0, H / 2, 0, L - .1f, H - .1f, B - .1f); for (int s = -1; s <= 1; s += 2) { for (float x = -L / 2 + .7f; x < L / 2 - .5f; x += .8f) b.q(d, x, H / 2, s * (B / 2 - .02f), .34f, H - .5f, .06f); for (int e = -1; e <= 1; e += 2) { b.q(h, s * (L / 2 - .1f), H / 2, e * (B / 2 - .1f), .22f, H, .22f); b.q(h, 0, H / 2 + e * (H / 2 - .1f), s * (B / 2 - .08f), L, .2f, .18f); b.q(h, s * (L / 2 - .08f), H / 2 + e * (H / 2 - .1f), 0, .18f, .2f, B); } }
        for (int e = -1; e <= 1; e += 2) { b.q(d, L / 2, H / 2, e * .68f, .06f, H - .5f, 1.2f); for (int g = 0; g < 2; g++) b.q(0xd8dade, L / 2 + .05f, H / 2, e * (.4f + g * .6f), .06f, H - .5f, .07f); } b.q(0xf0f0ea, -1.5f, H * .62f, B / 2 + .02f, 3.4f, .7f, .05f).q(0xf0f0ea, 1.5f, H * .62f, -B / 2 - .02f, 3.4f, .7f, .05f); return b;
    }
    private static int dunkel(int f, float k) { return Math.min(255, (int) ((f >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((f >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((f & 255) * k)); }
    private void modelle() {
        int o = 0xe88c1c, g = 0x5a6068; Bau b = new Bau(); b.q(g, 0, 23.9f, 0, 4.6f, 1.2f, 4.6f).q(o, 0, 25.6f, -3.4f, 4, 2.4f, 6).q(0x3a3f46, 0, 25.6f, -7.2f, 4.4f, 3, 2.2f).q(o, 0, 28.6f, -.6f, 1.2f, 5.6f, 1.2f); // Drehkranz, Maschinenhaus, Gegengewicht, Mast
        for (int s = -1; s <= 1; s += 2) { b.q(o, s * 1.25f, 24.9f, 19.5f, .35f, .5f, 39); b.q(o, s * 1.25f, 26.7f, 19.5f, .25f, .3f, 39); for (float z = 1; z < 38; z += 3) { b.q(o, s * 1.25f, 25.8f, z, .2f, 1.8f, .2f); b.viereck(s * 1.25f, 25.1f, z + .1f, s * 1.25f, 25.35f, z + .1f, s * 1.25f, 26.7f, z + 3, s * 1.25f, 26.45f, z + 3); b.viereck(s * 1.25f, 26.45f, z + 3, s * 1.25f, 26.7f, z + 3, s * 1.25f, 25.35f, z + .1f, s * 1.25f, 25.1f, z + .1f); } } for (float z = 1; z < 39; z += 3) b.q(o, 0, 26.7f, z, 2.5f, .2f, .2f);
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 12; i++) b.q(0x30343a, s * .5f, 31.2f - i * .37f, i * 2.4f, .1f, .12f, 2.5f); // Abspannung
        b.q(0xe8ecee, 0, 20.2f, 3.4f, 2.6f, .2f, 2.6f).q(0xe8ecee, 0, 23.1f, 3.4f, 2.6f, .3f, 2.6f).q(o, 0, 21.7f, 2.15f, 2.6f, 2.8f, .12f); for (int s = -1; s <= 1; s += 2) b.q(0xe8ecee, s * 1.22f, 21.7f, 4.6f, .14f, 2.8f, .14f).q(o, s * 1.25f, 20.8f, 3.4f, .1f, 1, 2.5f); b.q(o, 0, 20.7f, 4.65f, 2.5f, .8f, .1f).q(0xff5040, 0, 27.2f, 38.8f, .7f, .7f, .7f); turm = new ModelInstance(b.modell(Bau.matt()));
        katze = new ModelInstance(new Bau().q(0x3a3f46, 0, 24.5f, 0, 3, .5f, 2.2f).q(g, 0, 24.1f, 0, 1.4f, .5f, 1.4f).modell(Bau.matt())); seil = new ModelInstance(new Bau().q(0x24282c, 0, .5f, 0, .09f, 1, .09f).modell(Bau.matt()));
        b = new Bau(); b.q(0xe0c233, 0, .25f, 0, L * .94f, .24f, .4f).q(0x3a3f46, 0, .5f, 0, 2.4f, .4f, 1.4f); for (int s = -1; s <= 1; s += 2) { b.q(0xe0c233, s * L * .46f, .22f, 0, .3f, .26f, B - .1f); for (int e = -1; e <= 1; e += 2) b.q(0x3a3f46, s * L * .46f, .02f, e * (B / 2 - .12f), .26f, .3f, .2f); } haken = new ModelInstance(b.modell(Bau.matt())); rahmen = rahmen(0xffd040); rahmenGut = rahmen(0x50ff80);
        kistenBild = new ModelInstance[FARBEN.length * 2]; b = new Bau(); for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) b.q(o, i * 3.2f, 11, j * 3.2f, 1, 22, 1); b.q(o, 0, 22.5f, 0, 8.4f, 1.6f, 8.4f); portal = new ModelInstance(b.modell(Bau.matt()));
    }
    private static ModelInstance rahmen(int f) { Bau b = new Bau(); for (int s = -1; s <= 1; s += 2) b.q(f, 0, .06f, s * B / 2, L, .08f, .2f).q(f, s * L / 2, .06f, 0, .2f, .08f, B); return new ModelInstance(b.modell(Bau.leuchten(.5f, .45f, .2f))); }
    private static ModelInstance kahn(Ziel t) {
        Bau b = new Bau(); if (t.bahn) { for (int s = -1; s <= 1; s += 2) { b.q(0x4a5058, s * 6.8f, -.25f, 0, 12.8f, .5f, 2.6f).q(0x8a3a2c, s * 6.8f, -.05f, 0, 13, .14f, 2.9f); for (int e = -1; e <= 1; e += 2) b.q(0x1c1e22, s * 6.8f + e * 4 - .6f, -.75f, 0, .95f, .95f, 2.7f).q(0x1c1e22, s * 6.8f + e * 4 + .6f, -.75f, 0, .95f, .95f, 2.7f); } b.q(0xd8482e, 15.3f, .95f, 0, 2.2f, 2.9f, 2.7f).q(0x26384c, 16.42f, 1.55f, 0, .08f, 1, 2.3f).q(0x26384c, 15.6f, 1.55f, 0, 1.1f, .8f, 2.74f).q(0x1c1e22, 15.5f, -.75f, 0, .95f, .95f, 2.7f).q(0x3a3f46, 13.9f, -.35f, 0, 1.6f, .4f, 1.4f).q(0xfff0b0, 16.42f, .1f, .9f, .1f, .3f, .4f).q(0xfff0b0, 16.42f, .1f, -.9f, .1f, .3f, .4f); return new ModelInstance(b.modell(Bau.matt())); }
        b.q(0x23405e, 0, -1.1f, 0, 21, 1.9f, 8.6f).q(0xc8402e, 0, -1.95f, 0, 21.04f, .5f, 8.64f).q(0x6a7078, 0, -.05f, 0, 20.4f, .12f, 8).q(0x23405e, 11, -.9f, 0, 1.6f, 1.6f, 6.4f).q(0x23405e, 12, -.8f, 0, 1, 1.3f, 3.8f); for (int s = -1; s <= 1; s += 2) b.q(0xe8ecee, 0, .35f, s * 4.2f, 20.6f, .7f, .16f); b.q(0xf0f0ea, -8.7f, 1.7f, 0, 2.6f, 3.4f, 5).q(0x26384c, -7.36f, 2.4f, 0, .1f, 1, 4.4f).q(0xc8402e, -8.7f, 3.55f, 0, 3, .3f, 5.4f).q(0x3a3f46, -9.3f, 4.4f, 1.2f, .5f, 1.6f, .5f); return new ModelInstance(b.modell(Bau.matt()));
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null || w.city.keller != null) return; Vector3 c = ctx.cam.position; boolean was = false; for (Kran k : kraene) {
            float d = Vector3.dst2(k.x, 0, k.z, c.x, 0, c.z); if (d > 420 * 420) continue; if (turm == null) modelle(); was = true; float grad = k.a * MathUtils.radiansToDegrees, x = hx(k), z = hz(k); if (k.portal) { portal.transform.setToTranslation(k.x, k.y, k.z); ctx.batch.render(portal, ctx.env); } turm.transform.setToTranslation(k.x, k.y, k.z).rotate(Vector3.Y, grad); ctx.batch.render(turm, ctx.env); ctx.batch.flush(); katze.transform.setToTranslation(x, k.y, z).rotate(Vector3.Y, grad); ctx.batch.render(katze, ctx.env); float l = 24 - k.h - .5f; for (int s = -1; s <= 1; s += 2) { seil.transform.setToTranslation(x + s * .5f * MathUtils.cos(k.a), k.y + k.h + .5f, z - s * .5f * MathUtils.sin(k.a)).scale(1, l, 1); ctx.batch.render(seil, ctx.env); ctx.batch.flush(); }
            float hd = k.last != null ? k.last.dreh : naechsteDrehung(k, x, z); k.naechste += (hd - k.naechste) * .12f; haken.transform.setToTranslation(k.last != null ? k.last.x : x, k.y + k.h, k.last != null ? k.last.z : z).rotate(Vector3.Y, k.naechste); ctx.batch.render(haken, ctx.env); ctx.batch.flush();
            if (k == ich && k.schritt == 0) { boolean gut = k.last == null && k.wagen == null ? unterHaken(x, z) : k.last != null && k.ziel != null && k.ziel.laden && k.ziel.weg == 0 && platz(k.ziel, x, z, 4.5f) != null; ModelInstance r = gut ? rahmenGut : rahmen; r.transform.setToTranslation(x, w.groundHeight(x, z, k.y + 18) + .1f, z).rotate(Vector3.Y, k.naechste); ctx.batch.render(r, ctx.env); }
            if (k.ziel != null) { Ziel t = k.ziel; if (t.bild == null) t.bild = kahn(t); float g = weg(t); t.bild.transform.setToTranslation(t.x + t.dx * g, t.deck + (t.bahn ? 0 : .06f * MathUtils.sin(w.time * .9f) * Math.min(1, t.weg * 9)), t.z + t.dz * g).rotate(Vector3.Y, t.laengs ? 0 : 90); ctx.batch.render(t.bild, ctx.env); }
        }
        for (Kiste q : kisten) { float d = Vector3.dst2(q.x, q.y, q.z, c.x, c.y, c.z); if (d > 300 * 300 || !ctx.cam.frustum.sphereInFrustum(q.x, q.y + H / 2, q.z, 6.5f)) continue; if (turm == null) modelle(); was = true; if (!q.haengt) q.dreh = q.laengs ? 0 : 90; ModelInstance i = kistenBild[q.farbe]; if (i == null) i = kistenBild[q.farbe] = new ModelInstance(kiste(FARBEN[q.farbe]).modell(Bau.matt())); if (q.bild == null) q.bild = new ModelInstance(i.model); q.bild.transform.setToTranslation(q.x, q.y, q.z).rotate(Vector3.Y, q.dreh); ctx.batch.render(q.bild, ctx.env); }
        if (was) ctx.batch.flush();
    }
    private boolean unterHaken(float x, float z) { for (Kiste c : kisten) if (!c.haengt && c.fest != null && Math.abs(c.x - x) < (c.laengs ? L / 2 : B / 2 + .8f) && Math.abs(c.z - z) < (c.laengs ? B / 2 + .8f : L / 2) && (c.auf == null || !c.auf.laden)) return true; return false; }
    private float naechsteDrehung(Kran k, float x, float z) { float best = 7 * 7, a = k.naechste; for (Kiste c : kisten) { if (c.haengt) continue; float d = Vector3.dst2(c.x, 0, c.z, x, 0, z); if (d < best) { best = d; a = c.laengs ? 0 : 90; } } return a; }
    /** Nur für Tests. selbst: verlädt den nächsten sinnvollen Container ohne Hände. */
    public String debug(String a) {
        if (a.startsWith("hin")) { Kran k = kraene.get(a.length() > 3 ? a.charAt(3) - '0' : 0); w.player.pos.set(k.x + 5, k.y, k.z + 5); w.camera.yaw = w.player.yaw = 3.9f; w.camera.snapTo(w); } else if (a.equals("rein")) { for (Kran k : kraene) if (Vector3.dst2(k.x, 0, k.z, w.player.pos.x, 0, w.player.pos.z) < 100) einsteigen(k); } else if (a.equals("raus")) aussteigen(true); else if (a.equals("knopf")) druck = true; else if (a.equals("duell")) herausfordern();
        else if (a.equals("auto") && ich != null) { for (Vehicle q : w.vehicles) if (q instanceof Car && q.driver == null) { float r = Vector3.dst(q.pos.x, 0, q.pos.z, ich.x, 0, ich.z); if (r > NAH && r < WEIT) { ich.r = r; ich.a = MathUtils.atan2(q.pos.x - ich.x, q.pos.z - ich.z); } } } else if (a.equals("ziel") && ich != null && ich.ziel != null) { Kran k = ich; float x = 0, z = 0; if (k.last == null) { float best = 1e9f; for (Kiste c : kisten) { if (c.haengt || oben(c) || (k.ziel.laden ? c.auf != null : c.auf != k.ziel)) continue; float r = Vector3.dst(c.x, 0, c.z, k.x, 0, k.z); if (r < best && r > NAH && r < WEIT) { best = r; x = c.x; z = c.z; } } } else if (k.ziel.laden) { float[] s = platz(k.ziel, k.ziel.x, k.ziel.z, 20); x = k.ziel.x + s[0]; z = k.ziel.z + s[2]; } else { suche: for (float r = 12; r < WEIT; r += 3) for (float g = 0; g < 6.28f; g += .2f) { x = k.x + MathUtils.sin(g) * r; z = k.z + MathUtils.cos(g) * r; k.a = g; k.r = r; warnT = 9; int alt = k.schritt; start(k); if (k.schritt == 1 && zt == null) { k.schritt = alt; break suche; } k.schritt = alt; } } k.a = MathUtils.atan2(x - k.x, z - k.z); k.r = Vector3.dst(x, 0, z, k.x, 0, k.z); }
        StringBuilder s = new StringBuilder("[KRAN] " + a + " kisten " + kisten.size + " geld " + w.money); for (Kran k : kraene) s.append(" | ").append(k.nr).append(" ").append(Math.round(k.x)).append(",").append(Math.round(k.z)).append(k.ziel == null ? " ohne Ziel" : " " + k.ziel.name + " " + Math.round(k.ziel.x) + "," + Math.round(k.ziel.z) + " laden " + k.ziel.laden + " drauf " + belegt(k.ziel) + " weg " + Math.round(k.ziel.weg * 100) + " weit " + Math.round(k.ziel.weit)); return s + (ich == null ? "" : " schritt " + ich.schritt + " last " + (ich.last == null ? "-" : ich.last.nr) + " wagen " + (ich.wagen == null ? "-" : ich.wagen.pos) + " winkel " + ich.a + " r " + ich.r);
    }
}
