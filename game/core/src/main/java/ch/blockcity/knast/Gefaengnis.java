package ch.blockcity.knast;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.boats.Boat;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.input.TouchControls;
import ch.blockcity.missions.Achievements;
import ch.blockcity.missions.Places;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Die Gefängnisinsel STURMFELS. Wer verhaftet wird, sitzt hier: absitzen, graben, im Wäschewagen verschwinden, bestechen oder von Freunden geholt werden. */
public final class Gefaengnis implements GameSystem, Hud.Overlay {
    public static final float X = 3048, Z = 1488, Y = 3, HX = 54, HZ = 44; private static final Color GOLD = new Color(1, .85f, .3f, 1), ROT = new Color(1, .5f, .4f, 1), BLAU = new Color(.6f, .85f, 1, 1), GRUEN = new Color(.5f, 1, .6f, 1);
    /** Zellen: sechs in einer Reihe, Gitter gegen Süden. Meine ist die dritte. */
    private static final float ZX = -36, ZZ = -28, ZB = 5.6f, ZT = 6; private static final int MEIN = 2; private static final float EIN = 40, HOF = 50;
    private final GameWorld w; public boolean drin, besuch; private float rest, phase, tunnel, tuer, tausch, ruhe, befreit, dunkel; private boolean overall, gewarnt; private int gefunden; private String tipp = "";
    private ModelInstance bau, glas, gitter, tor, wagen, loch, kegel; private Array<ModelInstance> licht; private final Array<Waerter> wache = new Array<>(); private final Array<Statist> leute = new Array<>(); private Boat boot;
    /** Wer von den Mitspielern sitzt, mit Restzeit. */
    public final java.util.HashMap<Integer, Float> sitzt = new java.util.HashMap<>();
    private final Vector3 v = new Vector3(), v2 = new Vector3();

    /** Läuft seine Runde und schaut nach vorn. */
    private static final class Waerter extends Statist {
        final float[] weg; int i; float halt;
        Waerter(GameWorld w, int nr, float... weg) { super(w, "waerter" + nr, 0x24406a, 0x1c2230, nr % 2 == 0 ? 0xf0c8a0 : 0x8a5a3c, 0x2a1c14, HumanLook.CAP, nr == 1, nr == 2, nr == 3, X + weg[0], Y, Z + weg[1], 0, STEHT); this.weg = weg; for (int k = 0; k < weg.length; k += 2) { weg[k] += X; weg[k + 1] += Z; } }
        @Override public void lauf(GameWorld w, float dt) {
            super.lauf(w, dt); if ((halt -= dt) > 0) return; float dx = weg[i * 2] - pos.x, dz = weg[i * 2 + 1] - pos.z, d = (float) Math.sqrt(dx * dx + dz * dz); if (d < .4f) { i = (i + 1) % (weg.length / 2); halt = MathUtils.random(.6f, 2.4f); art = STEHT; return; }
            art = SITZT + 7; ruhe = MathUtils.atan2(dx, dz); yaw = lerpAngle(yaw, ruhe, Math.min(1, 7 * dt)); vel.set(dx / d * 1.9f, 0, dz / d * 1.9f); pos.x += vel.x * dt; pos.z += vel.z * dt;
        }
        boolean sieht(Vector3 p, float weit) { float dx = p.x - pos.x, dz = p.z - pos.z, d = (float) Math.sqrt(dx * dx + dz * dz); return d < weit && Math.abs(p.y - pos.y) < 3 && (d < 1.6f || (dx * MathUtils.sin(yaw) + dz * MathUtils.cos(yaw)) / d > .55f); }
    }

    public static Gefaengnis get(GameWorld w) { return w.system(Gefaengnis.class); }
    public Gefaengnis(GameWorld w) { this.w = w; }
    public void aufstellen() {
        CityMap m = w.city; m.fest(X - HX, -2, Z - HZ, X + HX, Y, Z + HZ); m.fest(X - 3, -2, Z + HZ, X + 3, 1.2f, Z + HZ + 26); for (int i = 0; i < 4; i++) m.fest(X - 3, 1.2f, Z + HZ, X + 3, 1.2f + (i + 1) * .45f, Z + HZ + 3.2f - i * .8f);
        mauer(m, -46, -36, 46, -36); mauer(m, -46, -36, -46, 36); mauer(m, 46, -36, 46, 36); mauer(m, -46, 36, -4, 36); mauer(m, 4, 36, 46, 36); m.fest(X - 4, Y, Z + 35.5f, X + 4, Y + 5, Z + 36.5f);
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) m.fest(X + s * 46 - 2.4f, Y, Z + t * 36 - 2.4f, X + s * 46 + 2.4f, Y + 11, Z + t * 36 + 2.4f);
        float x0 = X + ZX, z0 = Z + ZZ; m.fest(x0, Y, z0 - .5f, x0 + 6 * ZB, Y + 4.4f, z0); for (int i = 0; i <= 6; i++) m.fest(x0 + i * ZB - .2f, Y, z0, x0 + i * ZB + .2f, Y + 4.4f, z0 + ZT); for (int i = 0; i < 6; i++) { m.fest(x0 + i * ZB + .5f, Y, z0 + .3f, x0 + i * ZB + 1.7f, Y + .7f, z0 + 2.6f); if (i != MEIN) m.fest(x0 + i * ZB, Y, z0 + ZT - .1f, x0 + (i + 1) * ZB, Y + 4, z0 + ZT + .1f); }
        m.fest(X + 14, Y, Z - 34, X + 40, Y + 6, Z - 20); m.fest(X + 20, Y, Z + 14, X + 40, Y + 5, Z + 30); m.koerperNeu(); CityMap.PointOfInterest p = new CityMap.PointOfInterest("landmark", "Gefängnisinsel Sturmfels", X, Z + HZ + 20); p.pos.y = 1.2f; m.pois.add(p);
    }
    private void mauer(CityMap m, float a, float b, float c, float d) { m.fest(X + Math.min(a, c) - .6f, Y, Z + Math.min(b, d) - .6f, X + Math.max(a, c) + .6f, Y + 7, Z + Math.max(b, d) + .6f); }
    private Vector3 bett(Vector3 o) { return o.set(X + ZX + MEIN * ZB + 3.4f, Y, Z + ZZ + 3); }

    // ---------------------------------------------------------------- Hinein und hinaus
    /** Verhaftet. Wer wenig angestellt hat, darf wählen. */
    public void verhaftet(int sterne) {
        if (sterne > 1 || Netz.zusammen()) { einsperren(sterne); return; }
        MenuPanel m = new MenuPanel("Verhaftet"); int b = Math.min(5000, Math.max(50, Math.round(w.money * .15f))); m.text = "Der Polizist zückt den Block. Busse oder Sturmfels?"; m.add("Busse zahlen", MenuUi.chf(b), q -> { MenuUi.close(); if (w.money > 0) w.spendMoney(Math.min(b, w.money), "Busse"); w.toast("Weiterfahren, bitte.", 3, BLAU); }).sub = "Dann ist die Sache erledigt"; m.add("Ins Gefängnis", "GRATIS", q -> { MenuUi.close(); einsperren(1); }).sub = "Eine Insel, fünf Wege hinaus"; MenuUi.open(m);
    }
    public void einsperren(int sterne) {
        var p = w.player; if (p.vehicle != null) p.exitVehicle(w); ch.blockcity.police.WantedSystem.clear(w); drin = true; besuch = overall = gewarnt = false; rest = 45 + 25 * MathUtils.clamp(sterne, 1, 5); phase = 0; tunnel = 0; tuer = 0; ruhe = 0; dunkel = 1.6f; bett(p.pos); p.vel.setZero(); p.yaw = w.camera.yaw = 0; p.health = p.maxHealth; w.camera.snapTo(w); if (boot != null) boot.removed = true; boot = Boat.create(w, Boat.FISH, X - 20, Z - HZ - 7, MathUtils.PI);
        AudioSystem.play(w, "autotuer_laster", 1); w.toast("Sturmfels, Zelle drei. Du hast " + Math.round(rest) + " Sekunden. Oder einen Plan.", 6, GOLD); if (Netz.zusammen()) Netz.inst.sende("KN|" + Math.round(rest));
    }
    private void frei(String wie, int sterne, Vector3 wohin) {
        boolean war = drin; drin = besuch = overall = false; if (wohin != null) { w.player.pos.set(wohin); w.player.vel.setZero(); w.camera.snapTo(w); dunkel = 1.4f; } if (!war) return; if (Netz.zusammen()) Netz.inst.sende("KN|0"); w.toast(wie, 6, sterne > 0 ? GOLD : BLAU);
        if (sterne > 0) { gefunden++; Achievements.gib(w, "Ausbrecher"); AudioSystem.play(w, "erfolg", .8f); if (w.wantedLevel < sterne) w.reportCrime("escape", w.player.pos, 3); }
    }
    private Vector3 ufer() { return Places.nearestRoad(w.city, X - 180, Z + 60, new Vector3()); }
    private void erwischt(String wer) { if (ruhe > 0) return; ruhe = 3; overall = false; tunnel = Math.max(0, tunnel - .35f); rest += 15; bett(w.player.pos); w.player.vel.setZero(); w.camera.snapTo(w); dunkel = 1.2f; phase = 0; tuer = 0; AudioSystem.play(w, "pfeife", .8f); w.toast(wer + " Zurück in die Zelle, plus 15 Sekunden.", 4, ROT); }

    @Override public void update(GameWorld world, float dt) {
        if (dunkel > 0) dunkel -= dt * 1.2f; var p = w.player; if (w.city.fremd != null) return; for (var e : sitzt.entrySet()) e.setValue(Math.max(0, e.getValue() - dt)); float dx = p.pos.x - X, dz = p.pos.z - Z; boolean nah = dx * dx + dz * dz < 150 * 150; belebe(nah, dt); tipp = ""; if (!nah) { if (drin) frei("Weg bist du. Sturmfels hat eine Zelle frei und du zwei Sterne.", 2, null); besuch = false; return; }
        phase = (phase + dt) % (EIN + HOF); boolean hof = phase > EIN; tuer = MathUtils.clamp(tuer + (hof || !drin ? 1.4f : -1.4f) * dt, 0, 1); if (ruhe > 0) ruhe -= dt; if (p.dead) { if (drin) drin = false; return; }
        boolean innen = Math.abs(dx) < 45.4f && Math.abs(dz) < 35.4f && p.pos.y > Y - .5f && p.pos.y < Y + 6;
        if (!drin) { aussen(dx, dz, innen); return; }
        if (MenuUi.isOpen()) return; rest -= dt; float zx = X + ZX + MEIN * ZB, zz = Z + ZZ; boolean zelle = p.pos.x > zx && p.pos.x < zx + ZB && p.pos.z > zz && p.pos.z < zz + ZT;
        if (rest <= 0) { frei("Strafe abgesessen. Das Boot bringt dich ans Ufer. Bis zum nächsten Mal.", 0, ufer()); return; }
        if (zelle && tuer < .5f) { p.pos.x = MathUtils.clamp(p.pos.x, zx + .6f, zx + ZB - .6f); p.pos.z = MathUtils.clamp(p.pos.z, zz + .5f, zz + ZT - .6f); }
        if (!hof && !zelle && innen) { if (!gewarnt) { gewarnt = true; ruhe = Math.max(ruhe, 6); w.toast("Einschluss! In sechs Sekunden bist du in der Zelle, oder gut versteckt.", 4, ROT); } } else gewarnt = false;
        // Wege hinaus
        if (zelle && p.pos.z < zz + 2.8f && p.pos.x > zx + 2.6f) {
            boolean voll = tunnel >= 1; p.claimAction(voll ? "KRIECHEN" : "GRABEN"); tipp = voll ? "DER TUNNEL IST FERTIG" : "WENN DIE WACHE WEG IST: GRABEN TIPPEN"; if (w.controls.actionPressed) { w.controls.actionPressed = false; if (voll) { frei("Frische Luft! Das Fischerboot liegt vor dir. Nimm es.", 2, v.set(X - 20, Y, Z - HZ + 1.6f)); return; } p.punchTimer = .28f; AudioSystem.play(w, "stein", 1); tunnel = Math.min(1, tunnel + .045f); for (Waerter q : wache) if (q.pos.dst2(p.pos) < 9 * 9) { erwischt("Was klopft da?"); return; } }
        } else if (Math.abs(dx - 30) < 9 && dz > 9.5f && dz < 14) {
            if (!overall) { p.claimAction("OVERALL"); tipp = "WÄSCHEREI: NIMM EINEN OVERALL"; if (w.controls.actionPressed) { w.controls.actionPressed = false; overall = true; AudioSystem.play(w, "pickup", .8f); w.toast("Sitzt wie angegossen. Jetzt in den Wäschewagen beim Tor, wenn keiner schaut.", 5, GOLD); } }
        } else if (Math.abs(dx - 12) < 4.6f && Math.abs(dz - 28) < 5.5f) {
            p.claimAction("VERSTECKEN"); tipp = overall ? "WÄSCHEWAGEN: NUR WENN KEINER SCHAUT" : "OHNE OVERALL FÄLLST DU HIER AUF"; if (w.controls.actionPressed) { w.controls.actionPressed = false; for (Waerter q : wache) if (q.sieht(p.pos, overall ? 13 : 24)) { erwischt("Schmutzwäsche hat keine Beine!"); return; } if (!overall) w.toast("Der Fahrer schaut dich an. So nicht. Hol zuerst einen Overall.", 4, ROT); else { frei("Du liegst zwischen 200 Kilo Socken und rollst in die Freiheit.", 2, ufer()); return; } }
        } else for (Statist s : leute) if (s.name.equals("hug") && s.pos.dst2(p.pos) < 3.2f * 3.2f) { p.claimAction("REDEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; hug(); } }
        // Auf dem Hof verboten: Tor, Mauer, Dächer
        if (ruhe <= 0 && (innen && !zelle && !hof || p.pos.y > Y + 3 && innen)) for (Waerter q : wache) if (q.sieht(p.pos, overall ? 6 : 15)) { erwischt("Hiergeblieben!"); return; }
    }
    private void aussen(float dx, float dz, boolean innen) {
        var p = w.player; if (p.vehicle != null || MenuUi.isOpen()) return; if (p.pos.y < .6f && Math.abs(dx) < HX + 5 && dz > -HZ - 5 && dz < HZ + 30) { p.claimAction("HOCHKLETTERN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; p.pos.set(X, 1.2f, Z + HZ + 14); p.vel.setZero(); w.camera.snapTo(w); } return; }
        // Freunde befreien
        if (innen && Netz.zusammen()) { float zx = X + ZX + MEIN * ZB + ZB / 2; if (p.pos.dst2(zx, Y, Z + ZZ + ZT + 1.4f) < 3 * 3) for (var e : sitzt.entrySet()) if (e.getValue() > 0) { Mitspieler k = Netz.inst.finde(e.getKey()); if (k == null) continue; p.claimAction("BEFREIEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; if ((befreit += .25f) >= 1) { befreit = 0; e.setValue(0f); Netz.inst.sende("KF|" + e.getKey()); w.toast(k.name + " ist frei. Lauft!", 4, GOLD); w.reportCrime("escape", p.pos, 3); Achievements.gib(w, "Fluchthelfer"); } else { AudioSystem.play(w, "treffer_blech1", .8f); w.toast("Das Schloss gibt nach: " + Math.round(befreit * 100) + " %", 1.2f, GOLD); } } return; } }
        if (Math.abs(dx) < 4 && Math.abs(dz - 36) < 4.5f) { p.claimAction(innen ? "HINAUS" : "BESUCHEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; besuch = !innen; p.pos.set(X, Y, Z + (innen ? 39 : 32.5f)); p.vel.setZero(); p.yaw = w.camera.yaw = innen ? 0 : MathUtils.PI; w.camera.snapTo(w); dunkel = 1; if (!innen) w.toast("Besuchszeit. Bitte keine Feilen in den Kuchen backen.", 4, BLAU); } }
    }
    private void hug() {
        int b = Math.max(2000, Math.min(60000, w.money / 12)); MenuPanel m = new MenuPanel("Wachtmeister Hug"); m.text = "Hug schaut nach links, nach rechts und dann auf deine Hosentasche."; m.add("Ein kleines Geschenk", MenuUi.chf(b), q -> { if (!w.spendMoney(b, "Kaffeekasse")) return; MenuUi.close(); frei("Hug hat plötzlich etwas im Auge. In beiden. Das Tor war offen.", 1, ufer()); }).sub = "Er macht kurz beide Augen zu";
        m.add("Geschirr waschen", "30 S WENIGER", q -> { MenuUi.close(); rest = Math.max(4, rest - 30); dunkel = 1.5f; w.toast("Hundertvierzig Teller später. Deine Hände sind sehr sauber.", 4, BLAU); phase = EIN + 5; }).sub = "Ehrliche Arbeit"; m.add("Gibt es hier Tipps?", null, q -> { MenuUi.close(); w.toast("Hug: Ich habe nichts gesagt, aber hinter deinem Bett klingt der Boden hohl. Und die Wäsche geht nie durch die Kontrolle.", 8, GOLD); }); m.add("Nichts", null, q -> MenuUi.close()); MenuUi.open(m);
    }
    /** Nachricht vom Netz: KN Restzeit, KF Nummer. */
    public void vonNetz(Mitspieler m, String[] p) {
        if (p[0].equals("KN")) { float t = Float.parseFloat(p[2]); sitzt.put(m.nr, t); if (t > 0) w.toast(m.name + " sitzt auf Sturmfels. Mit Boot oder Heli kannst du ihn befreien.", 6, m.farbe); }
        else if (Integer.parseInt(p[2]) == Netz.inst.ich && drin) frei(m.name + " hat dich befreit. Lauf zum Steg!", 2, v.set(X, 1.2f, Z + HZ + 14));
    }
    /** Grund, warum gerade kein Taxi kommt. */
    public static String sperre(GameWorld w) { Gefaengnis g = get(w); return g != null && g.drin ? "Aus dem Gefängnis fährt kein Taxi." : null; }

    private void belebe(boolean ja, float dt) {
        if (!ja) { if (wache.size > 0) { for (Statist s : wache) s.removed = true; for (Statist s : leute) s.removed = true; wache.clear(); leute.clear(); } return; }
        if (wache.size == 0) {
            wache.add(new Waerter(w, 0, -34, -18, 4, -18)); wache.add(new Waerter(w, 1, 8, 20, 8, -16, -10, 6)); wache.add(new Waerter(w, 2, 42, 8, 16, 8, 16, 33, 4, 33)); wache.add(new Waerter(w, 3, -40, 30, -40, -10, -14, 28)); for (Waerter q : wache) { q.sagt("Weitergehen.", "Ich sehe alles. Fast alles.", "Bei uns ist noch keiner entkommen. Ausser gestern."); w.npcs.add(q); }
            Object[][] o = {{"hug", -6f, 10f, 0x24406a, Statist.STEHT, "Hug mein Name. Ich nehme auch Schokolade."}, {"tresor", -20f, 6f, 0xe07a20, Statist.REDET, "Ich habe einen Tresor geknackt. Darin war ein zweiter Tresor."}, {"velo", -24f, 9f, 0xe07a20, Statist.STEHT, "Velo ohne Licht. Acht Monate."}, {"hantel", -28f, 18f, 0xe07a20, Statist.TANZT, "Das ist kein Tanz, das ist Training!"}, {"karte", -14f, 20f, 0xe07a20, Statist.REDET, "Im Osten ist das Loch am tiefsten. Ich meine, das Wetter."}, {"chef", 27f, 11.6f, 0xe8e8e0, Statist.BEDIENT, "Wäsche bei dreissig Grad. Overalls hängen am Haken."}};
            int i = 0; for (Object[] q : o) { Statist s = new Statist(w, (String) q[0], (Integer) q[3], q[0].equals("hug") ? 0x1c2230 : (Integer) q[3], i % 3 == 1 ? 0x8a5a3c : 0xf0c8a0, new int[]{0x6a6a68, 0x2a1c14, 0x9a6a3a}[i % 3], i == 0 ? HumanLook.CAP : i == 2 ? HumanLook.BALD : HumanLook.BUZZ, i % 2 == 0, i == 4, i == 5, X + (Float) q[1], Y, Z + (Float) q[2], i * 1.3f, (Integer) q[4]); s.sagt((String) q[5]); w.npcs.add(s); leute.add(s); i++; }
        }
        for (Statist s : wache) s.lauf(w, dt); for (Statist s : leute) s.lauf(w, dt);
    }

    // ---------------------------------------------------------------- Bild
    private void bauen() {
        Bau b = new Bau(), g = new Bau(); Lichter l = new Lichter(); int fels = 0x6a6660, beton = 0xa8a49a, dunkel = 0x55524c, hof = 0x8a867c, stahl = 0x5a6068, blau = 0x2a4a72; java.util.Random z = new java.util.Random(5); b.q(fels, 0, .4f, 0, HX * 2, 4.9f, HZ * 2).q(hof, 0, Y - .04f, 0, HX * 2 - 1, .12f, HZ * 2 - 1); for (int i = 0; i < 90; i++) { float a = i / 90f * 4, x = a < 1 ? -HX + a * 2 * HX : a < 2 ? HX : a < 3 ? HX - (a - 2) * 2 * HX : -HX, q = a < 1 ? -HZ : a < 2 ? -HZ + (a - 1) * 2 * HZ : a < 3 ? HZ : HZ - (a - 3) * 2 * HZ; if (Math.abs(x) < 6 && q > 0) continue; b.brocken(Bau.heller(fels, .85f + z.nextFloat() * .35f), x, z.nextFloat() * 1.6f - .6f, q, 2.2f + z.nextFloat() * 2, z); }
        float[][] m = {{0, -36, 92, 1.2f}, {-46, 0, 1.2f, 72}, {46, 0, 1.2f, 72}, {-25, 36, 42, 1.2f}, {25, 36, 42, 1.2f}}; for (float[] q : m) { b.q(beton, q[0], Y + 3.5f, q[1], q[2], 7, q[3]).q(dunkel, q[0], Y + 7.1f, q[1], q[2] + .4f, .3f, q[3] + .4f).q(dunkel, q[0], Y + .3f, q[1], q[2] + .2f, .6f, q[3] + .2f); boolean lang = q[2] > q[3]; float n = Math.max(q[2], q[3]); for (float t = -n / 2 + 1; t < n / 2; t += 1.6f) b.ort(q[0] + (lang ? t : 0), Y + 7.7f, q[1] + (lang ? 0 : t), 0).q(stahl, 0, 0, 0, lang ? .1f : .9f, .9f, lang ? .9f : .1f).ort(); }
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) { float x = s * 46, q = t * 36; b.q(beton, x, Y + 4.5f, q, 4.4f, 9, 4.4f).q(dunkel, x, Y + 9.3f, q, 5.6f, .5f, 5.6f).q(blau, x, Y + 12.4f, q, 6, .5f, 6).q(stahl, x - 2.3f, Y + 10.8f, q - 2.3f, .25f, 3, .25f).q(stahl, x + 2.3f, Y + 10.8f, q - 2.3f, .25f, 3, .25f).q(stahl, x - 2.3f, Y + 10.8f, q + 2.3f, .25f, 3, .25f).q(stahl, x + 2.3f, Y + 10.8f, q + 2.3f, .25f, 3, .25f); g.q(0x9ad0f0, x, Y + 10.8f, q, 4.4f, 2, 4.4f); l.q(0xfff0b0, x, Y + 11.6f, q, .8f, .5f, .8f); }
        // Zellen: Rückwand, Trennwände, Bett, WC, Gitter
        for (int i = 0; i <= 6; i++) b.q(beton, ZX + i * ZB, Y + 2.2f, ZZ + ZT / 2, .4f, 4.4f, ZT); b.q(beton, ZX + 3 * ZB, Y + 2.2f, ZZ - .25f, 6 * ZB + .4f, 4.4f, .5f).q(dunkel, ZX + 3 * ZB, Y + 4.5f, ZZ + 1, 6 * ZB + 1, .25f, 2.6f); for (int i = 0; i < 6; i++) { float x = ZX + i * ZB; b.q(stahl, x + 1.1f, Y + .35f, ZZ + 1.45f, 1.2f, .16f, 2.3f).q(0xc8ccd0, x + 1.1f, Y + .55f, ZZ + 1.45f, 1.1f, .24f, 2.2f).q(0x7a8a9a, x + 1.1f, Y + .7f, ZZ + 1.9f, 1.12f, .1f, 1.3f).q(0xf0f0f0, x + 4.7f, Y + .35f, ZZ + .7f, .5f, .7f, .7f); if (i != MEIN) for (int k = 0; k < 13; k++) b.q(stahl, x + .4f + k * .4f, Y + 2, ZZ + ZT, .08f, 4, .08f); b.q(stahl, x + ZB / 2, Y + 4.05f, ZZ + ZT, ZB, .2f, .16f); l.tafel("" + (i + 1), 0, 0, 0, .01f, 0xffffff); } b.q(dunkel, ZX + MEIN * ZB + 3.9f, Y + .05f, ZZ + 1.3f, 1.6f, .06f, 1.6f);
        // Verwaltung, Wäscherei, Hof
        b.q(0xc4bca8, 27, Y + 3, -27, 26, 6, 14).q(blau, 27, Y + 6.2f, -27, 27, .5f, 15).q(0xc4bca8, 30, Y + 2.5f, 22, 20, 5, 16).q(blau, 30, Y + 5.2f, 22, 21, .5f, 17).q(0x2a2f38, 30, Y + 1.7f, 13.9f, 5, 3.2f, .2f); for (int i = 0; i < 6; i++) g.q(0x203040, 17 + i * 4, Y + 3.4f, -19.9f, 2, 1.6f, .12f); for (int i = 0; i < 3; i++) b.q(0xe07a20, 26.5f + i * .6f, Y + 1.7f, 13.6f, .45f, 1.3f, .12f); l.tafel("WÄSCHEREI".replace("Ä", "AE"), 30, Y + 4, 13.8f, .18f, 0xffffff); l.schrift("STURMFELS", 0, Y + 7.6f, 36, .42f, 0xffe0a0); b.q(dunkel, 0, Y + 7, 36, 16, .7f, 1.4f);
        b.q(0x3a6a4a, -22, Y + .04f, 14, 26, .06f, 20).q(0xf0f0f0, -22, Y + .08f, 14, 25, .04f, .2f); for (int s = -1; s <= 1; s += 2) b.q(stahl, -22 + s * 12, Y + 1.8f, 14, .2f, 3.6f, .2f).q(0xf0f0f0, -22 + s * 11.6f, Y + 3.6f, 14, .12f, 1.2f, 1.8f).q(0xf06020, -22 + s * 11.1f, Y + 3.2f, 14, .8f, .06f, .8f); for (int i = 0; i < 3; i++) b.q(0x8a6440, -36, Y + .5f, 8 + i * 6, 1, .14f, 3.4f).q(stahl, -36, Y + .25f, 8 + i * 6, .5f, .5f, .3f); b.q(stahl, -30, Y + .5f, 22, 2.4f, .14f, .14f).q(0x20242a, -31, Y + .5f, 22, .2f, .9f, .9f).q(0x20242a, -29, Y + .5f, 22, .2f, .9f, .9f);
        for (int i = 0; i < 13; i++) b.q(i % 2 == 0 ? 0x8a6440 : 0x9a7048, 0, 1.1f, HZ + 1 + i * 2, 6, .24f, 1.9f); for (int i = 0; i < 4; i++) b.q(beton, 0, 1.2f + i * .45f, HZ + 2.6f - i * .8f, 6, .5f, .9f); for (int i = 0; i < 4; i++) for (int s = -1; s <= 1; s += 2) b.q(0x5a4028, s * 2.8f, 0, HZ + 4 + i * 7, .4f, 5, .4f); l.schrift("HAFEN", 0, 4.4f, HZ + 26, .2f, 0xffffff); b.q(stahl, -2.8f, 3, HZ + 26, .2f, 4, .2f).q(stahl, 2.8f, 3, HZ + 26, .2f, 4, .2f);
        bau = stell(b.modell(Bau.matt())); glas = stell(g.modell(Bau.glas(.45f))); licht = l.fertig(); for (ModelInstance i : licht) i.transform.setToTranslation(X, 0, Z);
        for (int k = 0; k < 14; k++) b.q(stahl, .2f + k * .4f, 2, 0, .09f, 4, .09f); b.q(stahl, ZB / 2, 1.2f, 0, ZB, .16f, .14f).q(stahl, ZB / 2, 3, 0, ZB, .16f, .14f); gitter = new ModelInstance(b.modell(Bau.matt())); for (int s = -1; s <= 1; s += 2) { b.q(0x3a4a5a, s * 2, 2.5f, 0, 3.9f, 5, .4f); for (int k = 0; k < 4; k++) b.q(0xf0c020, s * (.6f + k * .95f), 2.5f, .24f, .3f, 4.6f, .06f); } tor = new ModelInstance(b.modell(Bau.matt()));
        b.q(0xf0f0ea, 0, 1.9f, -1, 2.6f, 2.8f, 5).q(0x4a8ac0, 0, 1.5f, -1, 2.66f, .5f, 5.02f).q(0xf0f0ea, 0, 1.4f, 2.6f, 2.5f, 1.8f, 2.2f).q(0x203040, 0, 1.9f, 3.3f, 2.3f, .8f, .9f); for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) b.q(0x181818, s * 1.2f, .5f, t * 2.2f + .4f, .4f, 1, 1); for (int i = 0; i < 5; i++) b.q(new int[]{0xf0f0f0, 0xe07a20, 0xc8d8e8}[i % 3], -.8f + i * .4f, 1.1f + i % 2 * .5f, -3.7f, .6f, .5f, .5f); wagen = new ModelInstance(b.modell(Bau.matt())); wagen.transform.setToTranslation(X + 12, Y, Z + 28).rotate(Vector3.Y, 0);
        b.rohr(0x1a1410, 0, .02f, 0, .75f, .1f, .8f, 12); for (int i = 0; i < 7; i++) b.brocken(0x6a5a48, MathUtils.sin(i) * 1, .1f, MathUtils.cos(i) * 1, .28f, z); loch = new ModelInstance(b.modell(Bau.matt())); b.rohr(0xfff4c0, 0, -44, 0, 6, 0, .3f, 14); kegel = new ModelInstance(b.modell(Bau.glas(.1f)));
    }
    private ModelInstance stell(com.badlogic.gdx.graphics.g3d.Model m) { ModelInstance i = new ModelInstance(m); i.transform.setToTranslation(X, 0, Z); return i; }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null || w.city.keller != null) return; float dx = ctx.cam.position.x - X, dz = ctx.cam.position.z - Z, weit = Math.max(ctx.viewDistance + 120, 420); if (dx * dx + dz * dz > weit * weit) return; if (bau == null) bauen(); ctx.batch.render(bau, ctx.env); ctx.batch.render(glas, ctx.env); for (ModelInstance m : licht) ctx.batch.render(m, ctx.env); if (dx * dx + dz * dz > 200 * 200) return;
        gitter.transform.setToTranslation(X + ZX + MEIN * ZB + tuer * (ZB - .5f), Y, Z + ZZ + ZT + (tuer > 0 ? .2f : 0)); ctx.batch.render(gitter, ctx.env); tor.transform.setToTranslation(X, Y, Z + 36); ctx.batch.render(tor, ctx.env); ctx.batch.render(wagen, ctx.env);
        if (drin && tunnel > 0) { loch.transform.setToTranslation(X + ZX + MEIN * ZB + 3.9f, Y, Z + ZZ + 1.3f).scale(.4f + tunnel * .7f, 1, .4f + tunnel * .7f); ctx.batch.render(loch, ctx.env); }
        boolean nacht = w.dayTime < 6.5f || w.dayTime > 19; if (nacht) for (int i = 0; i < 4; i++) { float s = i % 2 == 0 ? -1 : 1, t = i < 2 ? -1 : 1, a = w.time * .35f + i * 1.7f; kegel.transform.setToTranslation(X + s * 46, Y + 11.5f, Z + t * 36).rotateRad(Vector3.Y, a).rotate(Vector3.X, 62); ctx.batch.render(kegel, ctx.env); }
    }
    public static void install(GameScreen s) { s.hud.overlays.add(get(s.world)); }
    @Override public void draw(GameWorld world, Hud hud) {
        float W = hud.W(), H = hud.H(), s = hud.scale; if (drin && !w.paused && !hud.hideHud) {
            boolean hof = phase > EIN; float bw = 330 * s, bx = W / 2 - bw / 2, by = H * .05f; hud.box(bx, by, bw, 40 * s, .06f, .08f, .12f, .85f); hud.drawText("STRAFE NOCH " + MathUtils.ceil(rest) + " S", bx + 10 * s, by + 31 * s, .9f, GOLD, 0); hud.drawText(hof ? "HOFGANG " + MathUtils.ceil(EIN + HOF - phase) + " S" : "EINSCHLUSS " + MathUtils.ceil(EIN - phase) + " S", bx + bw - 10 * s, by + 31 * s, .9f, hof ? GRUEN : ROT, 2);
            hud.box(bx + 10 * s, by + 7 * s, bw - 20 * s, 6 * s, .25f, .28f, .34f, 1); hud.box(bx + 10 * s, by + 7 * s, (bw - 20 * s) * tunnel, 6 * s, .7f, .5f, .3f, 1); String t = !tipp.isEmpty() ? tipp : hof ? "HOF: HUG BESTECHEN, OVERALL HOLEN, WÄSCHEWAGEN BEIM TOR" : "HINTEN IN DER ZELLE KLINGT DER BODEN HOHL"; hud.drawText(t, W / 2, by + 54 * s, .72f, Color.WHITE, 1);
        }
        if (dunkel > 0) hud.box(0, 0, W, H, 0, 0, 0, Math.min(1, dunkel));
    }
    /** Nur für Tests. */
    public String debug(String was) { switch (was) { case "ein" -> einsperren(3); case "hof" -> phase = EIN + 2; case "grab" -> tunnel = 1; case "wagen" -> { overall = true; w.player.pos.set(X + 9, Y, Z + 26); } case "tor" -> w.player.pos.set(X, Y, Z + 40); case "bett" -> w.player.pos.set(X + ZX + MEIN * ZB + 4, Y, Z + ZZ + 1.6f); case "akt" -> w.controls.actionPressed = true; default -> { } } return String.format("[KNAST] %s drin=%b rest=%.0f phase=%.0f tunnel=%.2f pos %.0f,%.1f,%.0f sterne %d", was, drin, rest, phase, tunnel, w.player.pos.x - X, w.player.pos.y, w.player.pos.z - Z, w.wantedLevel); }
}
