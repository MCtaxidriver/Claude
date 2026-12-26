package ch.blockcity.verkehr;

import ch.blockcity.GameWorld;
import ch.blockcity.aircraft.Airplane;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Der Flugzeugträger HELVETIA im Binnensee: Ein Land ohne Meer braucht so etwas. Landen, mit dem Katapult starten, Jet leihen. */
public final class Traeger implements GameSystem {
    public static final float X = 3800, Z = 2360, DECK = 12.4f, HL = 104, HB = 22; private static final Color GOLD = new Color(1, .85f, .3f, 1), BLAU = new Color(.6f, .85f, 1, 1), ROT = new Color(1, .5f, .4f, 1);
    private final GameWorld w; private ModelInstance bau, wasser; private Array<ModelInstance> licht; private final ModelInstance[] deko = new ModelInstance[3]; private final Array<Statist> leute = new Array<>(); private float schuss = -1, still; private boolean flog; private Airplane letzter; private float steigen; private Airplane leih; public int landungen;
    public static Traeger get(GameWorld w) { return w.system(Traeger.class); }
    public Traeger(GameWorld w) { this.w = w; }
    public Vector3 landeplatz() { return new Vector3(X - HL + 24, DECK, Z + 15); }
    /** Startplatz am Katapult und Mitte vom Deck. */
    public Vector3 start() { return new Vector3(X - 22, DECK, Z - 5); }
    public boolean anDeck(Vector3 p) { return Math.abs(p.x - X) < HL && Math.abs(p.z - Z) < HB && p.y > DECK - 2 && p.y < DECK + 30; }
    public void aufstellen() {
        CityMap m = w.city; m.fest(X - HL, 0, Z - HB, X + HL, DECK, Z + HB); m.fest(X - 12, DECK, Z + 12, X + 16, DECK + 16, Z + 21); m.fest(X - 6, DECK + 16, Z + 13, X + 8, DECK + 21, Z + 20); float[][] d = {{46, 14.5f}, {62, 14.5f}, {-44, 15}}; for (float[] q : d) m.fest(X + q[0] - 5, DECK, Z + q[1] - 5, X + q[0] + 5, DECK + 2.6f, Z + q[1] + 5); m.koerperNeu(); CityMap.PointOfInterest p = new CityMap.PointOfInterest("landmark", "Flugzeugträger Helvetia", X, Z); p.pos.y = DECK; m.pois.add(p);
    }
    public Airplane jetStellen() { Airplane a = Airplane.create(w, Airplane.F35, X - 22, Z - 5, MathUtils.HALF_PI); a.pos.y = DECK + a.gearH; return a; }

    @Override public void update(GameWorld world, float dt) {
        var p = w.player; if (w.city.fremd != null) return; float dx = p.pos.x - X, dz = p.pos.z - Z; if (steigen > 0 && p.vehicle instanceof Airplane a) { steigen -= dt; a.pitch = Math.max(a.pitch, .2f); } else steigen = 0; boolean nah = dx * dx + dz * dz < 190 * 190; belebe(nah, dt); if (!nah) { if (p.vehicle instanceof Airplane a) { letzter = a; flog = true; } return; }
        if (p.vehicle instanceof Airplane a) {
            if (a != letzter) { letzter = a; flog = false; schuss = -1; }
            if (schuss >= 0) { p.claimAction("HALT DICH FEST"); w.controls.actionPressed = false; schuss += dt; a.throttle = 1; a.speed = Math.max(a.speed, Math.min(82, schuss * 62)); a.pitch = .02f; a.roll = 0; a.yaw = MathUtils.HALF_PI; a.pos.y = DECK + a.gearH; a.pos.z = Z - 5; w.camera.shake(.08f); if (a.pos.x > X + HL - 8 || schuss > 1.6f) { schuss = -1; steigen = 1.8f; } flog = true; return; }
            if (flog && anDeck(a.pos) && a.pos.y - a.gearH < DECK + 6 && a.throttle < .6f) { a.pos.y = Math.max(DECK + a.gearH, a.pos.y - 14 * dt); a.pitch *= 1 - Math.min(1, 4 * dt); a.roll *= 1 - Math.min(1, 4 * dt); } boolean deck = anDeck(a.pos) && a.pos.y - a.gearH < DECK + .3f; if (!deck) { flog |= a.pos.y > DECK + 8; still = 0; return; }
            if (flog && a.throttle < .6f) { a.speed = Math.max(0, a.speed - 62 * dt); a.throttle = 0; still += dt; if (still < .3f) w.camera.shake(.2f); if (a.speed < 5) { flog = false; landungen++; AudioSystem.play(w, "erfolg", .8f); w.toast("Fangseil gehalten! Trägerlandung Nummer " + landungen + ". Zum Starten KATAPULT tippen.", 5, GOLD); if (landungen == 1) ch.blockcity.missions.Achievements.gib(w, "Trägerlandung"); } return; }
            if (a.speed < 6) { p.claimAction("KATAPULT"); if (w.controls.actionPressed) { w.controls.actionPressed = false; a.pos.set(X - 22, DECK + a.gearH, Z - 5); a.yaw = MathUtils.HALF_PI; a.pitch = a.roll = 0; schuss = 0; AudioSystem.play(w, "nitro", 1); } } return;
        }
        schuss = -1; if (p.vehicle != null || p.dead || MenuUi.isOpen()) return;
        // Vom Wasser aus hinauf, vom Deck wieder hinunter
        if (p.pos.y < 3 && Math.abs(dx) < HL + 7 && Math.abs(dz) < HB + 7) { p.claimAction("AUFZUG"); if (w.controls.actionPressed) { w.controls.actionPressed = false; p.pos.set(landeplatz()); w.camera.snapTo(w); w.toast("Willkommen an Bord der Helvetia. Bitte Schuhe abputzen.", 4, BLAU); } return; }
        if (!anDeck(p.pos)) return; if (Math.abs(dx + HL - 24) < 5 && Math.abs(dz - 17) < 6) { p.claimAction("OFFIZIER"); if (w.controls.actionPressed) { w.controls.actionPressed = false; offizier(); } }
    }
    private void offizier() {
        MenuPanel m = new MenuPanel("Flugoffizierin Brun"); m.text = "Willkommen auf dem einzigen Flugzeugträger ohne Meerzugang. Was brauchen Sie?"; EconomySystem e = EconomySystem.get(w);
        m.add("F-35 ausleihen", MenuUi.chf(5000), q -> { if (!w.spendMoney(5000, "Jet geliehen")) return; MenuUi.close(); if (leih != null) leih.removed = true; leih = jetStellen(); w.toast("Der Jet steht am Katapult. Einsteigen, KATAPULT tippen, halten Sie sich fest.", 5, GOLD); }).sub = "Für alle, die keine 7 Millionen dabei haben"; if (e.hatFlugzeug(5)) m.add("Meine F-35 hierher", "GRATIS", q -> { MenuUi.close(); e.jetHier(X - 22, DECK, Z - 5); }).sub = "Steht sofort am Katapult";
        m.add("Wie lande ich hier?", null, q -> { MenuUi.close(); w.toast("Von Westen anfliegen, knapp über dem Deck, und das Gas ganz weg. Dann packt das Fangseil von selbst zu. Mit Gas startest du einfach durch.", 8, BLAU); }); m.add("Mit der Fähre an Land", null, q -> { MenuUi.close(); for (int i = 0; i < Schiffe.get(w).halte.size; i++) if (Schiffe.get(w).halte.get(i).name.startsWith("FLUG")) Schiffe.get(w).schalter(i); }); m.add("Wegtreten", null, q -> MenuUi.close()); MenuUi.open(m);
    }
    private void belebe(boolean ja, float dt) {
        if (!ja) { if (leute.size > 0) { for (Statist s : leute) s.removed = true; leute.clear(); } return; } if (leute.size == 0) { int[] f = {0xe0c020, 0x3a9a4a, 0xc83a2c, 0x3a6ac0, 0xe0c020}; float[][] o = {{-HL + 24, 18.4f, MathUtils.PI}, {-34, -14, 1.2f}, {-30, 6, 1.6f}, {40, 8, -1}, {4, -16, 0}}; for (int i = 0; i < 5; i++) { Statist s = new Statist(w, "traeger" + i, f[i], 0x2a3038, i % 2 == 0 ? 0xf0c8a0 : 0x8a5a3c, 0x2a1c14, i == 0 ? HumanLook.DUTT : HumanLook.CAP, i == 3, i == 1, i == 0, X + o[i][0], DECK, Z + o[i][1], o[i][2], i == 1 ? Statist.TANZT : i == 3 ? Statist.REDET : Statist.STEHT); s.sagt(new String[]{"Tickets, Jets, Fragen? Bei mir.", "Ich winke Flugzeuge ein. Meistens kommt keines.", "Nicht hinter das Triebwerk stehen!", "Wir sind seetauglich. Der See ist einfach klein.", "Letzte Woche ist einer mit dem Töffli gestartet."}[i]); w.npcs.add(s); leute.add(s); } } for (Statist s : leute) s.lauf(w, dt);
    }
    private void bauen() {
        Bau b = new Bau(); Lichter l = new Lichter(); int grau = 0x767e86, dunkel = 0x3a4046, hell = 0x98a0a8; Schiffe.rumpf(b, grau, 0x5a2a28, HL * 2 - 6, 40, DECK - 1.2f); b.q(dunkel, 0, DECK - .7f, 0, HB * 2, 1.4f, HL * 2); // Deck, längs ist z
        for (int i = 0; i < 25; i++) b.q(0xf0f0f0, 5, DECK + .02f, -HL + 6 + i * 8.2f, .4f, .03f, 4.5f); for (int s = -1; s <= 1; s += 2) b.q(0xf0f0f0, 5 + s * 10, DECK + .02f, -20, .35f, .03f, HL * 1.55f); b.q(0xf0c020, 5, DECK + .02f, 20, 1.2f, .03f, 84).q(hell, 5, DECK + .04f, 20, .35f, .04f, 84); for (int i = 0; i < 4; i++) b.q(0xd8d8d0, 5, DECK + .1f, -70 + i * 9, 24, .1f, .18f); l.q(0xff4030, -5, DECK + .1f, -HL + 1, .6f, .3f, .6f).q(0xff4030, 15, DECK + .1f, -HL + 1, .6f, .3f, .6f); for (int i = 0; i < 12; i++) for (int s = -1; s <= 1; s += 2) l.q(0x40ff80, s * (HB - .4f), DECK + .12f, -HL + 10 + i * 17, .3f, .24f, .3f);
        b.q(0xd02428, 5, DECK + .03f, 84, 10, .03f, 10).q(0xf4f4f4, 5, DECK + .05f, 84, 6.4f, .03f, 2).q(0xf4f4f4, 5, DECK + .05f, 84, 2, .03f, 6.4f); // Insel: x ist hier -z der Welt
        b.q(hell, -16.5f, DECK + 5, 2, 9, 10, 28).q(grau, -16.5f, DECK + 13, 2, 8, 6, 22).q(0x1a2838, -16.5f, DECK + 13.6f, 2, 8.2f, 1.6f, 22.2f).q(hell, -16.5f, DECK + 18.5f, 1, 6, 5, 13).q(0x1a2838, -16.5f, DECK + 19.4f, 1, 6.2f, 1.4f, 13.2f).q(dunkel, -16.5f, DECK + 25, 1, .6f, 9, .6f).q(hell, -16.5f, DECK + 27, 1, .4f, .4f, 7).q(hell, -16.5f, DECK + 24.6f, 1, .3f, 2.2f, 5); l.q(0xff3030, -16.5f, DECK + 29.8f, 1, .5f, .5f, .5f); for (int i = 0; i < 6; i++) b.q(0x1a2838, -11.95f, DECK + 3.6f, -8 + i * 4, .1f, 1.2f, 1.8f).q(0x1a2838, -11.95f, DECK + 7.2f, -8 + i * 4, .1f, 1.2f, 1.8f);
        bau = new ModelInstance(b.modell(Bau.matt())); bau.transform.setToTranslation(X, 0, Z).rotate(Vector3.Y, 90); Lichter t = new Lichter(); t.tafel("HELVETIA", 0, 6.4f, Z - Z - 17.6f, .75f, 0xf4f4f4); t.tafel("07", 2, DECK + 8.6f, 11.8f, .8f, 0xf4f4f4); licht = l.fertig(); for (ModelInstance m : licht) m.transform.set(bau.transform); for (ModelInstance m : t.fertig()) { m.transform.setToTranslation(X, 0, Z); licht.add(m); }
        float[][] d = {{46, 14.5f, 2.6f}, {62, 14.5f, 2.6f}, {-44, 15, .4f}}; for (int i = 0; i < 3; i++) { deko[i] = new ModelInstance(w.models.get(i == 2 ? "ac_heli_big" : "ac_f35")); deko[i].transform.setToTranslation(X + d[i][0], DECK + (i == 2 ? 1.6f : 1.75f), Z + d[i][1]).rotateRad(Vector3.Y, d[i][2]); }
    }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null) return; float dx = ctx.cam.position.x - X, dz = ctx.cam.position.z - Z, weit = Math.max(ctx.viewDistance + 260, 560); if (dx * dx + dz * dz > weit * weit) return; if (bau == null) { ch.blockcity.aircraft.AircraftModels.registerAll(w.models); bauen(); } ctx.batch.render(bau, ctx.env); for (ModelInstance m : licht) ctx.batch.render(m, ctx.env); if (dx * dx + dz * dz < 330 * 330) for (ModelInstance m : deko) ctx.batch.render(m, ctx.env);
    }
}
