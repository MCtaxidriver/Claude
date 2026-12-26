package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.Boerse;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Die Skybar WOLKE 171 auf dem Hochwil Tower: gläserner Lift an der Fassade, Bar, Tanzfläche, Becken, Fernrohr und ein Sprungbrett ins Nichts. */
public final class Skybar implements GameSystem {
    private static final Color GOLD = new Color(1, .85f, .3f, 1), BLAU = new Color(.6f, .85f, 1, 1), ROT = new Color(1, .5f, .4f, 1);
    /** Radius der Plattform und Ort des Lifts. Die ganze Bar steht um 180 Grad gedreht: Vorne wohnt der Coiffeur, darum fährt der Lift an der Südwand. */
    private static final float R = 17, LZ = -17.6f, FAHRT = 8;
    private final GameWorld w;
    private float x, z, unten, oben; private boolean da;
    private float fahrt = -1, uhr; private boolean hinauf, fern; private float ruhe;
    private ModelInstance platte, glas, kabine, wasser; private final Array<ModelInstance> lichter = new Array<>();
    private final ModelInstance[] boden = new ModelInstance[2];
    private final Array<Statist> leute = new Array<>();
    private final Vector3 v = new Vector3();

    public static Skybar get(GameWorld w) { return w.system(Skybar.class); }
    public Skybar(GameWorld w) {
        this.w = w; CityMap m = w.city;
        for (CityMap.Building b : m.buildings) if ("Hochwil Tower".equals(b.name)) {
            da = true; x = (b.x0 + b.x1) * CityMap.CELL / 2; z = (b.z0 + b.z1) * CityMap.CELL / 2; unten = m.boden(x, z - LZ); oben = unten + b.height + 3;
        }
        if (!da) return;
        // Boden aus Streifen, dazu Kern, Theke, Brüstung und Möbel
        for (int i = -8; i < 8; i++) { float a = i * R / 8, q = a + R / 8, h = (float) Math.sqrt(R * R - Math.min(a * a, q * q)); m.fest(x + a, oben - .6f, z - h, x + q, oben, z + h); }
        for (int i = 0; i < 44; i++) { float a = i * MathUtils.PI2 / 44, s = MathUtils.sin(a), c = MathUtils.cos(a); if (Math.abs(s) < .13f && c > 0 || Math.abs(s) < .13f && c < 0) continue; f(s * (R - .3f) - .85f, c * (R - .3f) - .85f, s * (R - .3f) + .85f, c * (R - .3f) + .85f, 1.05f, .3f); }
        f(-3.4f, -2.4f, 3.4f, -1.6f, 1.1f, 0); f(-3.4f, 1.6f, 3.4f, 2.4f, 1.1f, 0); f(-3.4f, -1.6f, -2.6f, 1.6f, 1.1f, 0); f(2.6f, -1.6f, 3.4f, 1.6f, 1.1f, 0); f(-.7f, -.7f, .7f, .7f, 3.4f, 0);
        f(7.5f, -5.5f, 13.5f, 5.5f, .45f, 0); f(-3, -13.4f, 3, -13, 3, 0); f(-13.6f, -1.6f, -12.6f, 1.6f, 1.1f, 0);
        m.fest(x - .7f, oben - .3f, z - R - 4.6f, x + .7f, oben, z - R + .4f); // Sprungbrett
        m.pois.add(new CityMap.PointOfInterest("landmark", "Skybar Wolke 171", x, z - LZ + 1.5f));
    }
    private void f(float x0, float z0, float x1, float z1, float h, float ab) { w.city.fest(x - x1, oben, z - z1, x - x0, oben + h, z - z0); }

    public boolean oben() { return da && w.player.pos.y > oben - 2 && Vector3.dst2(w.player.pos.x, 0, w.player.pos.z, x, 0, z) < 24 * 24; }
    public boolean faehrt() { return fahrt >= 0; }
    /** Platz auf der Bar für Aufträge: 0 Lounge, 1 Theke, 2 Brett, 3 Lift unten. */
    public Vector3 platz(int i) { return i == 0 ? new Vector3(x + 7.5f, oben, z - 6.4f) : i == 1 ? new Vector3(x, oben, z - 3.6f) : i == 2 ? new Vector3(x, oben, z - R - 1.2f) : new Vector3(x, unten, z - LZ + 1.5f); }
    public float hoehe() { return oben; }

    @Override public void update(GameWorld world, float dt) {
        if (!da) return;
        uhr += dt; if (ruhe > 0) ruhe -= dt;
        var p = w.player; float dx = x - p.pos.x, dz = z - p.pos.z; boolean nah = dx * dx + dz * dz < 60 * 60 && p.pos.y > oben - 40;
        belebe(nah);
        if (nah) { for (Statist s : leute) s.lauf(w, dt); if (oben()) AudioSystem.ortsmusik(wunsch >= 0 ? wunsch + 1 : w.dayTime > 19 || w.dayTime < 5 ? 5 : 4); }
        if (fahrt >= 0) { lift(dt); return; }
        if (fern) { fernrohr(); return; }
        if (p.dead || p.vehicle != null || MenuUi.isOpen()) return;
        if (Math.abs(dx) < 2.2f && Math.abs(dz - LZ) < 2.6f && Math.abs(p.pos.y - unten) < 3) {
            if (tippe("SKYBAR")) { if (w.wantedLevel > 1) w.toast("Türsteher: Mit Sternen kommst du hier nicht hinauf.", 3, ROT); else losfahren(true); }
            return;
        }
        if (!oben()) return;
        if (Math.abs(dx) < 2.4f && dz < -11.2f) { if (tippe("LIFT")) losfahren(false); return; }
        if (Math.abs(dx) < 4.6f && Math.abs(dz) < 3.7f) { if (tippe("BESTELLEN")) bar(); return; }
        if (nah(dx, dz, 9.5f, 11, 2)) { if (tippe("FERNROHR")) { fern = true; blickYaw = w.camera.yaw; } return; }
        if (nah(dx, dz, -11.8f, 0, 1.9f)) { if (ruhe <= 0 && tippe("PLATTENWUNSCH")) { ruhe = 3; wunsch = (wunsch + 1) % 6; w.toast("DJ Znüni: " + new String[]{"Ländler? Mutig.", "Das geht immer.", "Jetzt wird es laut.", "Etwas Ruhiges für die Aussicht.", "Alle auf die Tanzfläche!", "Neonlicht für die Ohren."}[wunsch], 3, BLAU); } return; }
        if (Math.abs(dx) < 1.6f && dz > R - 2.2f && p.fallschirme == 0) { if (tippe("SCHIRM NEHMEN")) { p.fallschirme = 1; w.toast("Bitte erst unten wieder zusammenfalten. Springen, dann FALLSCHIRM tippen.", 5, GOLD); AudioSystem.play(w, "pickup", 1); } }
    }
    private int wunsch = -1; private float blickYaw;
    private static boolean nah(float x, float z, float a, float b, float r) { return (x - a) * (x - a) + (z - b) * (z - b) < r * r; }
    private boolean tippe(String k) { w.player.claimAction(k); if (!w.controls.actionPressed) return false; w.controls.actionPressed = false; return true; }

    // ---------------------------------------------------------------- Lift an der Fassade
    public void losfahren(boolean rauf) { hinauf = rauf; fahrt = 0; AudioSystem.play(w, "gong", .8f); }
    private void lift(float dt) {
        fahrt += dt / FAHRT; var p = w.player; float k = MathUtils.clamp(fahrt, 0, 1), s = k * k * (3 - 2 * k), y = MathUtils.lerp(unten, oben, hinauf ? s : 1 - s);
        p.vel.setZero(); w.controls.moveX = w.controls.moveY = 0; w.controls.jump = false; w.controls.actionPressed = false;
        kabineY = y;
        if (fahrt < 1) {
            p.pos.set(x + .75f, y + .15f, z - LZ + .3f); p.yaw = .5f; p.onGround = true;
            var c = w.camera; c.override = true; c.overrideFov = 66;
            if (k < .42f) { float a = k * 3.4f; c.overridePos.set(x + MathUtils.sin(a) * 9 - 4, y + 2.6f - k * 5, z - LZ + 8.5f); c.overrideLook.set(x, y + 1.4f, z - LZ); }
            else { c.overrideFov = 74; float a = (k - .42f) * 1.6f - .5f; c.overridePos.set(x - .75f, y + 2.05f, z - LZ - .9f); c.overrideLook.set(x + 6 + MathUtils.sin(a) * 20, y - 6, z - LZ + MathUtils.cos(a) * 20); }
            return;
        }
        fahrt = -1; kabineY = hinauf ? oben : unten; w.camera.override = false;
        p.pos.set(x, hinauf ? oben : unten, z + (hinauf ? 11.9f : -LZ + 1.6f)); p.yaw = w.camera.yaw = hinauf ? MathUtils.PI : 0; w.camera.snapTo(w);
        if (hinauf) { w.toast("Wolke 171. Die Luft ist dünn, die Preise sind es nicht.", 4, GOLD); ch.blockcity.missions.Achievements.gib(w, "Über den Wolken"); }
    }
    private float kabineY = Float.NaN;

    private void fernrohr() {
        var c = w.camera; w.player.vel.setZero(); w.controls.moveX = w.controls.moveY = 0; w.controls.jump = false;
        c.override = true; c.overrideFov = 13;
        float s = MathUtils.sin(c.yaw), q = MathUtils.cos(c.yaw), n = MathUtils.clamp(c.pitch, -.3f, .9f);
        c.overridePos.set(x - 9.5f + s * 5, oben + 1.7f, z - 11 + q * 5); c.overrideLook.set(c.overridePos).add(s * 50, -MathUtils.sin(n) * 50, q * 50);
        w.player.claimAction("ABSETZEN");
        if (w.controls.actionPressed || w.player.dead) { w.controls.actionPressed = false; fern = false; c.override = false; c.snapTo(w); }
    }

    // ---------------------------------------------------------------- Theke
    private void bar() {
        MenuPanel m = new MenuPanel("Wolke 171");
        m.text = "Barkeeperin Fränzi: Was darf es sein? Trinkgeld ist hier oben keine Pflicht, aber ich merke mir Gesichter.";
        ware(m, "Kräuterlimo mit Eis", 18, "Halbe Gesundheit", () -> { w.player.health = Math.min(w.player.maxHealth, w.player.health + w.player.maxHealth / 2); w.toast("Prost! Schmeckt nach Ferien.", 3, BLAU); });
        ware(m, "Alkoholfreier Martini, gerührt", 45, "Volle Gesundheit und Stil", () -> { w.player.health = w.player.maxHealth; w.toast("Gerührt, nicht geschüttelt. Heute ist alles umgekehrt.", 4, BLAU); });
        ware(m, "Wolkenteller mit 14 Sorten Käse", 120, "Volle Gesundheit und Weste", () -> { w.player.health = w.player.maxHealth; w.player.armor = 100; w.toast("Der Greyerzer hat mehr Höhenmeter als du.", 4, BLAU); });
        int g = Math.max(2500, (int) Math.min(60000, ch.blockcity.economy.Grundbuch.get(w).vermoegen() / 400));
        ware(m, "Ein Gerücht vom Nebentisch", g, "Börsentipp, streng geheim", () -> { Markt.Meldung q = Markt.get(w).tipp(); w.toast("Aufgeschnappt: " + Boerse.FIRMA[q.firma] + " wird bald " + (q.staerke > 0 ? "steigen" : "fallen") + ", in etwa " + Math.max(1, Math.round(q.in / 60)) + " Min. Die Aufsicht liest mit!", 9, GOLD); });
        ware(m, "Fallschirm, frisch gebügelt", 900, "Zum Springen vom Brett", () -> w.player.fallschirme++);
        ware(m, "Lokalrunde für alle", 2000, "Macht beliebt", () -> { for (Statist s : leute) ch.blockcity.npc.Sprechblasen.sag(w, s, new String[]{"Zum Wohl!", "Santé!", "Viva!", "Salute!", "Was für ein Mensch!"}[MathUtils.random(4)], true); w.toast("Die ganze Bar kennt jetzt deinen Namen. Bis morgen.", 4, GOLD); });
        MenuUi.open(m);
    }
    private void ware(MenuPanel m, String was, int preis, String sub, Runnable tu) {
        MenuPanel.Item i = m.add(was, MenuUi.chf(preis), pp -> { if (!w.spendMoney(preis, "Skybar")) return; MenuUi.close(); AudioSystem.play(w, "pickup", 1); tu.run(); });
        i.sub = sub; MenuUi.priceTag(i, w.money, preis);
    }

    // ---------------------------------------------------------------- Gäste
    private void belebe(boolean ja) {
        if (!ja) { if (leute.size > 0) { for (Statist s : leute) s.removed = true; leute.clear(); } return; }
        if (leute.size > 0) return;
        int ha = 0xf0c8a0, d = 0x8a5a3c;
        gast("Fränzi", 0x20242c, 0x181a20, ha, 0xb04a28, HumanLook.DUTT, false, false, true, 0, 1.15f, 0, Statist.BEDIENT).sagt("Ich mixe, du zahlst.", "Der Himmel ist heute inbegriffen.");
        gast("Reto", 0x20242c, 0x181a20, d, 0x14100e, HumanLook.BUZZ, true, false, false, 0, -1.15f, MathUtils.PI, Statist.BEDIENT).sagt("Eiswürfel kommen vom Jungfraujoch.", "Noch einen Sirup?");
        gast("DJ Znüni", 0xe8e030, 0x202830, ha, 0x30a0e0, HumanLook.IRO, false, true, false, -14.1f, 0, MathUtils.HALF_PI, Statist.TANZT).sagt("Hände hoch!", "Der Drop kommt nach dem Znüni.");
        String[] n = {"Mia", "Jonny", "Selin", "Urs", "Leonie"}; int[] h = {0xe04878, 0xf4f4f0, 0x5028a0, 0x2a7a9a, 0xe8a020};
        for (int i = 0; i < 5; i++) gast(n[i], h[i], i % 2 == 0 ? 0x20222a : 0x3a4a6a, i % 3 == 1 ? d : ha, new int[]{0x2a1c14, 0xd8b060, 0x181214, 0x8a8a88, 0x7a3a1c}[i], i % 2 == 0 ? HumanLook.LONG : HumanLook.SHORT, i == 3, i == 1, i % 2 == 0, -8.6f + (i % 3) * 1.9f - (i / 3) * .7f, -1.2f + (i / 3) * 2.2f, i * 1.3f, Statist.TANZT).sagt("Das ist mein Lied!", "Schau nicht runter.", "Tanzen auf 171 Metern!");
        gast("Frau Ammann", 0xf4e8d0, 0x5a4a3a, ha, 0xe0e0e4, HumanLook.PONY, false, true, true, 4.3f, 9.6f, MathUtils.PI * .6f, Statist.REDET).sagt("Von hier sehe ich mein Haus. Leider auch meinen Mann.", "Früher war hier alles Wiese.");
        gast("Herr Ammann", 0x3a5a8a, 0x3a3a40, ha, 0xc8c8c8, HumanLook.BALD, true, false, false, 6, 10.3f, -MathUtils.PI * .4f, Statist.REDET).sagt("Zwölf Franken für ein Mineral.", "Ist das Glas entspiegelt?");
        gast("Dario", 0x101418, 0x101418, d, 0x100c0a, HumanLook.SHORT, false, true, false, 1.9f, -12.2f, 0, Statist.STEHT).sagt("Kein Selfie im Lift.", "Schöne Schuhe. Durchgewinkt.");
    }
    private Statist gast(String n, int hemd, int hose, int haut, int haar, int art, boolean bart, boolean brille, boolean frau, float gx, float gz, float yaw, int was) {
        Statist s = new Statist(w, n, hemd, hose, haut, haar, art, bart, brille, frau, x - gx, oben, z - gz, yaw + MathUtils.PI, was); w.npcs.add(s); leute.add(s); return s;
    }

    // ---------------------------------------------------------------- Bild
    private void bauen() {
        Bau b = new Bau(), g = new Bau(), k = new Bau(); Lichter l = new Lichter(); int dunkel = 0x23282f, stahl = 0x9aa2aa, holz = 0x9a6a42, weiss = 0xf2f2ee;
        // Plattform mit Holzdeck, Unterseite und Tragrippen
        b.rohr(dunkel, 0, -1.3f, 0, 10, -.06f, R, 44).rohr(stahl, 0, -.06f, 0, R, 0, R, 44); java.util.Random r = new java.util.Random(4);
        for (int i = -16; i < 16; i++) { float a = i + .5f, h = (float) Math.sqrt(Math.max(0, (R - .4f) * (R - .4f) - a * a)); b.q(Bau.heller(holz, .85f + r.nextFloat() * .3f), a, .012f, 0, .94f, .02f, 2 * h); }
        b.rohr(0x3a4450, 0, -3.2f, 0, 7.4f, -1.2f, 9.6f, 24); for (int i = 0; i < 12; i++) { float a = i * MathUtils.PI2 / 12; b.q(stahl, MathUtils.sin(a) * 11.5f, -.9f, MathUtils.cos(a) * 11.5f, .3f, .5f, .3f); }
        for (int i = 0; i < 44; i++) { // Brüstung, offen beim Lift und beim Brett
            float a = i * MathUtils.PI2 / 44, s = MathUtils.sin(a), c = MathUtils.cos(a); if (Math.abs(s) < .13f) continue;
            g.ort(s * (R - .3f), 0, c * (R - .3f), a * MathUtils.radiansToDegrees); g.q(0x9ad8f4, 0, .5f, 0, 2.3f, .96f, .05f); g.ort(); b.ort(s * (R - .3f), 0, c * (R - .3f), a * MathUtils.radiansToDegrees); b.q(stahl, 0, 1.02f, 0, 2.44f, .07f, .12f).q(stahl, 1.17f, .5f, 0, .07f, 1, .07f); b.ort();
            Bau n = l.von(0x40c8ff); n.ort(s * (R + .02f), 0, c * (R + .02f), a * MathUtils.radiansToDegrees); n.q(0x40c8ff, 0, -.12f, 0, 2.44f, .08f, .06f); n.ort();
        }
        // Theke mit Flaschenturm und Schirmdach
        for (int s = -1; s <= 1; s += 2) { b.q(0x2c343e, 0, .52f, s * 2, 6.8f, 1.04f, .8f).q(0xd8dce0, 0, 1.08f, s * 2, 7, .08f, .95f).q(0x2c343e, s * 3, .52f, 0, .8f, 1.04f, 4.8f).q(0xd8dce0, s * 3, 1.08f, 0, .95f, .08f, 4.9f); l.q(0xffb040, 0, .3f, s * 2.42f, 6.6f, .1f, .04f).q(0xffb040, s * 3.42f, .3f, 0, .04f, .1f, 4.6f); }
        b.q(0x343c46, 0, 1.7f, 0, 1.2f, 3.4f, 1.2f); int[] fl = {0x3aa060, 0xd05030, 0xe8c040, 0x5080d0, 0xb060c0, 0xe8f0f0};
        for (int e = 0; e < 4; e++) { b.q(0xd8dce0, 0, 1.05f + e * .6f, 0, 1.7f, .05f, 1.7f); for (int i = 0; i < 20; i++) { int sd = i / 5; float t = -.6f + i % 5 * .3f; float fx = sd == 0 ? t : sd == 1 ? -t : sd == 2 ? .75f : -.75f, fz = sd == 0 ? .75f : sd == 1 ? -.75f : t; b.q(fl[r.nextInt(6)], fx, 1.27f + e * .6f, fz, .12f, .32f + r.nextFloat() * .1f, .12f); } }
        b.rohr(0x30363e, 0, 3.4f, 0, .7f, 3.75f, 5.6f, 20).rohr(0xe8e4dc, 0, 3.75f, 0, 5.6f, 3.95f, 5.6f, 20).rohr(0x30363e, 0, 3.95f, 0, 5.6f, 4.3f, 0, 20); l.rohr(0x40c8ff, 0, 3.78f, 0, 5.66f, 3.88f, 5.66f, 20);
        for (int i = 0; i < 12; i++) { float a = i * MathUtils.PI2 / 12, q = i % 3 == 0 ? 4.6f : 4.3f, hx = MathUtils.sin(a) * q, hz = MathUtils.cos(a) * (q - .9f); b.rohr(stahl, hx, 0, hz, .24f, .05f, .24f, 8).q(stahl, hx, .38f, hz, .07f, .7f, .07f).rohr(0xb83a30, hx, .72f, hz, .22f, .8f, .22f, 10); l.q(0xfff0c0, MathUtils.sin(a) * 3.2f, 3.35f, MathUtils.cos(a) * 3.2f, .16f, .2f, .16f); }
        // Becken im Osten
        b.q(weiss, 10.5f, .22f, -5.3f, 6, .44f, .4f).q(weiss, 10.5f, .22f, 5.3f, 6, .44f, .4f).q(weiss, 7.7f, .22f, 0, .4f, .44f, 11).q(weiss, 13.3f, .22f, 0, .4f, .44f, 11).q(0x2a88b8, 10.5f, .05f, 0, 5.4f, .08f, 10.4f);
        for (int i = 0; i < 3; i++) { b.q(0xf0c030, 9 + i * 1.5f, .4f, -2.5f + i * 2.2f, 1.1f, .16f, 1.1f); b.q(0xf4f4f0, 6.4f, .28f, -4 + i * 4, .8f, .14f, 2).q(0x3a88c0, 6.4f, .5f, -3.3f + i * 4, .8f, .5f, .14f); }
        // Lounge im Westen und Süden
        for (int i = 0; i < 2; i++) { float lx = -8.5f + i * 1f, lz = 8.6f - i * 17.2f; b.q(0x4a5562, lx, .25f, lz + (i == 0 ? 1.3f : -1.3f), 4.4f, .5f, 1).q(0x566270, lx, .75f, lz + (i == 0 ? 1.75f : -1.75f), 4.4f, .6f, .3f).q(0x4a5562, lx - 2.1f, .25f, lz, 1, .5f, 2.2f).q(0xe8c890, lx + .4f, .3f, lz - (i == 0 ? .3f : -.3f), 1.4f, .08f, 1.4f).q(stahl, lx + .4f, .15f, lz - (i == 0 ? .3f : -.3f), .14f, .3f, .14f); l.q(0xffa040, lx + .4f, .45f, lz - (i == 0 ? .3f : -.3f), .22f, .22f, .22f); for (int q = 0; q < 3; q++) b.q(new int[]{0xe05a40, 0xe8c040, 0x40a0b0}[q], lx - 1.2f + q * 1.2f, .66f, lz + (i == 0 ? 1.35f : -1.35f), .5f, .4f, .2f); }
        // Palmen und Girlanden
        for (int i = 0; i < 6; i++) { float a = .55f + i * MathUtils.PI2 / 6, px = MathUtils.sin(a) * 14.6f, pz = MathUtils.cos(a) * 14.6f; b.rohr(0xc86a40, px, 0, pz, .45f, .7f, .55f, 10).rohr(0x8a6a48, px, .6f, pz, .12f, 2.6f, .09f, 6); for (int q = 0; q < 7; q++) { float c = q * MathUtils.PI2 / 7; b.ort(px, 0, pz, c * MathUtils.radiansToDegrees); b.q(q % 2 == 0 ? 0x3a9048 : 0x4aa858, 0, 2.72f, .5f, .22f, .06f, .9f).q(0x3a9048, 0, 2.55f, 1.1f, .18f, .06f, .5f); b.ort(); } }
        for (int i = 0; i < 6; i++) { float a = .55f + i * MathUtils.PI2 / 6, c = a + MathUtils.PI2 / 6; b.q(stahl, MathUtils.sin(a) * 15.7f, 1.9f, MathUtils.cos(a) * 15.7f, .1f, 3.8f, .1f); for (int q = 1; q < 14; q++) { float t = q / 14f, h = 3.7f - MathUtils.sin(t * MathUtils.PI) * .8f; l.q(new int[]{0xffe0a0, 0xffb060, 0xff8060}[q % 3], MathUtils.lerp(MathUtils.sin(a), MathUtils.sin(c), t) * 15.7f, h, MathUtils.lerp(MathUtils.cos(a), MathUtils.cos(c), t) * 15.7f, .14f, .16f, .14f); } }
        // Pult, Boxen, Fernrohr, Lifttür, Schild, Brett
        b.q(0x1c2026, -13.1f, .55f, 0, 1, 1.1f, 3.2f).q(0x30363e, -13.1f, 1.13f, 0, .9f, .06f, 3); for (int s = -1; s <= 1; s += 2) { b.rohr(0x14161a, -13.1f, 1.16f, s * .8f, .38f, 1.2f, .38f, 14).rohr(0xd03a30, -13.1f, 1.2f, s * .8f, .12f, 1.21f, .12f, 8).q(0x1c2026, -13.4f, 1.1f, s * 3, .9f, 2.2f, .9f).q(0x3a424c, -12.93f, .7f, s * 3, .05f, .6f, .6f).q(0x3a424c, -12.93f, 1.6f, s * 3, .05f, .4f, .4f); } l.q(0xff40a0, -12.58f, .55f, 0, .04f, .3f, 2.8f);
        b.q(stahl, 9.5f, .6f, 11, .14f, 1.2f, .14f); b.ort(9.5f, 1.35f, 11, 40); b.q(0x2a6a8a, 0, 0, .1f, .26f, .26f, .8f).q(0x14181c, 0, 0, .52f, .3f, .3f, .1f); b.ort();
        b.q(0x343c46, 0, 1.5f, -13.2f, 6, 3, .4f).q(0x343c46, 0, 3.2f, -13.6f, 6, .4f, 1.4f).q(0xc8d0d8, -.72f, 1.2f, -12.98f, 1.36f, 2.3f, .06f).q(0xc8d0d8, .72f, 1.2f, -12.98f, 1.36f, 2.3f, .06f); l.q(0x50ff90, 0, 2.6f, -12.96f, .5f, .18f, .05f);
        b.q(0xe8b820, 0, -.14f, R + 2.1f, 1.4f, .26f, 5).q(dunkel, 0, -.4f, R + .6f, .8f, .4f, 1.6f); for (int i = 0; i < 4; i++) b.q(0x20242a, 0, .002f, R + 1 + i * 1.1f, 1.4f, .02f, .3f);
        schrift(l, "WOLKE 171", 0, 5.4f, 0, .34f, 0xff50a8); b.q(0x14181e, 0, 6.08f, 0, 13, 2.2f, .12f).q(stahl, -3, 4.8f, 0, .1f, 1.6f, .1f).q(stahl, 3, 4.8f, 0, .1f, 1.6f, .1f);
        // Liftschacht: zwei Schienen an der Nordwand
        float h = oben - unten; for (int s = -1; s <= 1; s += 2) b.q(0x7a848e, s * 1.35f, -h / 2 - .3f, LZ + 1.5f, .18f, h, .25f); for (int i = 0; i < 28; i++) b.q(0x5a646e, 0, -h + i * h / 28, LZ + 1.55f, 2.7f, .14f, .14f);
        for (int i = 0; i < 14; i++) l.q(i % 2 == 0 ? 0x40c8ff : 0xff50a8, 1.55f, -h + i * h / 14 + 2, LZ + 1.4f, .08f, h / 20, .1f);
        b.q(0x343c46, 0, -h + 3.4f, LZ - .2f, 4.4f, .3f, 3.4f).q(0xb83a30, 0, -h + .02f, LZ - 2.4f, 2, .04f, 3.4f); for (int s = -1; s <= 1; s += 2) b.q(0xc8a040, s * 1.2f, -h + .5f, LZ - 3.6f, .1f, 1, .1f).q(0xc8a040, s * 1.2f, -h + .5f, LZ - 1.6f, .1f, 1, .1f);
        schrift(l, "SKYBAR", 0, -h + 4, LZ - 1.7f, .3f, 0x40e0ff); b.q(0x14181e, 0, -h + 4.6f, LZ - 1.7f, 7.6f, 1.9f, .12f);
        k.q(0x2c343e, 0, .06f, 0, 2.4f, .16f, 2.4f).q(0x2c343e, 0, 2.7f, 0, 2.4f, .16f, 2.4f); for (int s = -1; s <= 1; s += 2) for (int q = -1; q <= 1; q += 2) k.q(0xd8dce0, s * 1.15f, 1.4f, q * 1.15f, .08f, 2.6f, .08f); k.q(0xffe8b0, 0, 2.6f, 0, 1.2f, .04f, 1.2f);
        platte = new ModelInstance(b.modell(Bau.matt())); glas = new ModelInstance(g.modell(Bau.glas(.28f))); lichter.addAll(l.fertig()); kabine = new ModelInstance(k.modell(Bau.matt()));
        b.q(0x48b8e8, 0, 0, 0, 5.3f, .04f, 10.3f); wasser = new ModelInstance(b.modell(Bau.glas(.7f)));
        int[][] f = {{0xff4090, 0x40a0ff, 0xf0e040}, {0x40e090, 0xa050ff, 0xff8030}};
        for (int s = 0; s < 2; s++) { for (int i = 0; i < 5; i++) for (int j = 0; j < 5; j++) if ((i + j & 1) == s) b.q(f[s][(i * 2 + j) % 3], (i - 2) * 1.2f, .03f, (j - 2) * 1.2f, 1.14f, .05f, 1.14f); boden[s] = new ModelInstance(b.modell(Bau.leuchten(.3f, .3f, .3f))); }
        for (ModelInstance q : new ModelInstance[]{platte, glas}) q.transform.setToTranslation(x, oben, z).rotate(Vector3.Y, 180);
        for (ModelInstance q : lichter) q.transform.setToTranslation(x, oben, z).rotate(Vector3.Y, 180);
        wasser.transform.setToTranslation(x - 10.5f, oben + .36f, z);
        for (ModelInstance q : boden) q.transform.setToTranslation(x + 7, oben, z);
    }
    /** Leuchtschrift aus Punkten in der Spielschrift, von beiden Seiten lesbar. */
    static void schrift(Lichter l, String s, float x, float y, float z, float g, int farbe) {
        Bau b = l.von(farbe);
        String[] ab = {"A010101111101101", "B110101110101110", "C011100100100011", "E111100110100111", "F111100110100100", "G011100101101011", "I111010010010111", "K101101110101101", "L100100100100111", "M101111111101101", "N110101101101101", "O010101101101010", "R110101110101101", "S011100010001110", "T111010010010010", "U101101101101111", "W101101111111101", "Y101101010010010", "1010110010010111", "7111001010010010", "D110101101101110", "H101101111101101", "P110101110100100", "V101101101101010", "Z111001010100111", "0111101101101111"};
        for (int seite = 0; seite < 2; seite++) {
            float q = x - s.length() * 2f * g * (seite == 0 ? -1 : 1);
            for (char c : s.toCharArray()) { for (String a : ab) if (a.charAt(0) == c) for (int i = 0; i < 15; i++) if (a.charAt(i + 1) == '1') b.q(farbe, q + (seite == 0 ? -1 : 1) * (i % 3) * g, y + (4 - i / 3) * g, z + (seite == 0 ? -.08f : .08f), g * .92f, g * .92f, .08f); q += (seite == 0 ? -1 : 1) * 4 * g; }
        }
    }

    /** Leuchtendes nach Farbe sortiert, jede Farbe strahlt auch in der Nacht als sie selbst. */
    static final class Lichter {
        private final java.util.LinkedHashMap<Integer, Bau> nach = new java.util.LinkedHashMap<>();
        Bau von(int farbe) { return nach.computeIfAbsent(farbe, f -> new Bau()); }
        Lichter q(int f, float x, float y, float z, float a, float b, float c) { von(f).q(f, x, y, z, a, b, c); return this; }
        Lichter rohr(int f, float x, float y0, float z, float r0, float y1, float r1, int n) { von(f).rohr(f, x, y0, z, r0, y1, r1, n); return this; }
        Array<ModelInstance> fertig() { Array<ModelInstance> a = new Array<>(); for (var e : nach.entrySet()) { int f = e.getKey(); a.add(new ModelInstance(e.getValue().modell(Bau.leuchten((f >> 16 & 255) / 330f, (f >> 8 & 255) / 330f, (f & 255) / 330f)))); } return a; }
    }
    /** In der Nacht leuchtet die Umgebung selber ein wenig, sonst stehen alle im Dunkeln. */
    static void nachtlicht(ModelInstance m, float stunde, float k) {
        float n = stunde > 20.5f || stunde < 5 ? 1 : stunde > 18.5f ? (stunde - 18.5f) / 2 : stunde < 7 ? (7 - stunde) / 2 : 0;
        for (var q : m.materials) q.set(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.createEmissive(.17f * n * k, .13f * n * k, .09f * n * k, 1));
    }

    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (!da) return;
        v.set(x, oben, z);
        float d2 = ctx.cam.position.dst2(x, ctx.cam.position.y, z);
        if (d2 > (ctx.viewDistance + 40) * (ctx.viewDistance + 40)) return;
        if (platte == null) bauen();
        nachtlicht(platte, w.dayTime, 1);
        ctx.batch.render(platte, ctx.env); for (ModelInstance q : lichter) ctx.batch.render(q, ctx.env);
        kabine.transform.setToTranslation(x, Float.isNaN(kabineY) ? unten : kabineY, z - LZ); ctx.batch.render(kabine, ctx.env);
        if (ctx.cam.position.y > oben - 60 && d2 < 160 * 160) { int s = (int) (uhr * 2.1f) & 1; for (int i = 0; i < 2; i++) { boden[i].transform.setTranslation(x + 7, oben + (i == s ? .012f : -.03f), z); ctx.batch.render(boden[i], ctx.env); } }
        ctx.batch.render(wasser, ctx.env); ctx.batch.render(glas, ctx.env);
    }
}
