package ch.blockcity.world;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.activities.PhoneHud;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Plaetze;
import ch.blockcity.economy.Boerse;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.missions.Achievements;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Drei exklusive Adressen neben der Skybar. SEERÖSLI ist eine Jacht vor dem Villenhügel, TIEFBLAU ein Restaurant unter dem Meer, NUMMER 13 ein Klub hinter einer Telefonkabine.
 * Zu allen gehört etwas, das es nur dort gibt: Feuerwerk und Jetski, Perlen und ein Wal, der Flüsterer und der Weg zum Schwarzmarkt.
 */
public final class Adressen implements GameSystem, Hud.Overlay {
    public static final int JACHT = 0, TIEFBLAU = 1, KLUB = 2; public static final String[] NAME = {"Jacht Seerösli", "Tiefblau", "Klub Nummer 13"};
    private static final Color GOLD = new Color(1, .85f, .3f, 1), BLAU = new Color(.6f, .85f, 1, 1), ROT = new Color(1, .5f, .4f, 1), GRUEN = new Color(.45f, 1, .6f, 1);
    private static final float DECK = 1.9f, OBEN = 4.9f, KY = -16;
    private final GameWorld w; private final Vector3[] tuer = {new Vector3(), new Vector3(), new Vector3()}; private final float[] dreh = new float[3]; private final float jx = 4920, jz = 876; private int drin = -1; private float dunkel, uhr; private Runnable danach; private boolean gewechselt; private final Array<Statist> leute = new Array<>(); private int belebt = -1;
    private final Vector3 v = new Vector3(); private boolean passwort;

    public static Adressen get(GameWorld w) { return w.system(Adressen.class); }
    public Adressen(GameWorld w) { this.w = w; }
    /** Nach dem Gelände und vor den Haltestellen. */
    public void aufstellen() {
        CityMap m = w.city; suche(m, 4796, 792, true, 0); suche(m, 3050, 2360, true, 1); suche(m, 2110, 2250, false, 2);
        for (int i = 0; i < 3; i++) m.pois.add(new CityMap.PointOfInterest("landmark", NAME[i], tuer[i].x, tuer[i].z));
        // Jacht: Rumpf, Hauptdeck, Kabine, Sonnendeck, Badeplattform, Treppe. Vorne ist +x
        fest(-21, -1, -4.6f, 15, DECK, 4.6f); fest(15, -1, -3, 20, DECK, 3); fest(-24.5f, -1, -3.6f, -21, .35f, 3.6f); for (int i = 0; i < 5; i++) fest(-21 - .5f * (5 - i) + .02f, -1, 2.2f, -21 - .5f * (4 - i), .35f + i * .31f, 3.6f); // Stufen vom Wasser
        fest(-6, DECK, -3.4f, 9, OBEN, 3.4f); for (int i = 0; i < 10; i++) fest(-11 + i * .5f, DECK, -3.4f, -10.5f + i * .5f, DECK + (i + 1) * .3f, -1.9f); fest(-6.6f, OBEN - .3f, -4.2f, 9.6f, OBEN, 4.2f);
        for (int s = -1; s <= 1; s += 2) { fest(-20.8f, DECK, s * 4.5f - .08f, 15, DECK + 1, s * 4.5f + .08f); fest(-5, OBEN, s * 4.1f - .08f, 9.6f, OBEN + 1, s * 4.1f + .08f); } fest(9.5f, OBEN, -4.2f, 9.7f, OBEN + 1, 4.2f); fest(-21, DECK, -4.5f, -20.8f, DECK + 1, 1.9f); fest(19.8f, DECK, -3, 20, DECK + 1, 3); fest(-18.5f, DECK, -3, -13.5f, DECK + .5f, 1); fest(4, OBEN, -2.6f, 6.2f, OBEN + 1.1f, 2.6f);
        // Pavillon und Telefonkabine sind fest
        kasten(1, -2.6f, -2.2f, 2.6f, 1.6f, 3.6f); kasten(2, -.75f, -1.5f, .75f, 0, 2.7f);
    }
    private void fest(float x0, float y0, float z0, float x1, float y1, float z1) { w.city.fest(jx + x0, y0, jz + z0, jx + x1, y1, jz + z1); }
    private void kasten(int i, float x0, float z0, float x1, float z1, float h) { // Tür zeigt nach +z der gedrehten Hütte
        float s = MathUtils.sin(dreh[i]), c = MathUtils.cos(dreh[i]), y = w.city.boden(tuer[i].x, tuer[i].z), ax = 1e9f, az = 1e9f, bx = -1e9f, bz = -1e9f; for (int k = 0; k < 4; k++) { float x = k % 2 == 0 ? x0 : x1, z = (k < 2 ? z0 : z1) - 2.8f, wx = tuer[i].x + x * c + z * s, wz = tuer[i].z - x * s + z * c; ax = Math.min(ax, wx); bx = Math.max(bx, wx); az = Math.min(az, wz); bz = Math.max(bz, wz); } w.city.fest(ax, y, az, bx, y + h, bz);
    }
    /** Freier Platz in der Nähe, am Wasser oder in der Stadt. Die Tür zeigt zur offenen Seite. */
    private void suche(CityMap m, float x, float z, boolean ufer, int nr) {
        int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z), bi = 0, bj = 0; float bd = 1e9f; for (int i = -30; i <= 30; i++) for (int j = -30; j <= 30; j++) {
            float d = i * i + j * j; if (d >= bd) continue; boolean gut = true; int nass = 0; for (int a = -1; a <= 1 && gut; a++) for (int b = -1; b <= 1; b++) { byte t = m.tile(cx + i + a, cz + j + b); gut &= t == CityMap.GRASS || t == CityMap.BEACH || t == CityMap.PLAZA || t == CityMap.SIDEWALK || !ufer && (a != 0 || b != 0); } if (!gut) continue;
            byte t0 = m.tile(cx + i, cz + j); if (!ufer && t0 != CityMap.SIDEWALK && t0 != CityMap.PLAZA) continue; if (ufer) { for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) if (m.tile(cx + i + a, cz + j + b) == CityMap.WATER) nass++; if (nass < 6) continue; }
            float px = CityMap.cellCenter(cx + i), pz = CityMap.cellCenter(cz + j); if (Math.abs(m.boden(px, pz) - m.boden(px + 4, pz + 4)) > .3f || m.oben(px, pz, 40) > -500 || m.plaetze.stoert(Plaetze.platz("", px, pz, 0, 0, 0, ufer ? 4 : 1.6f, ufer ? 4 : 2.4f), null) != null) continue; bd = d; bi = i; bj = j;
        }
        float px = CityMap.cellCenter(cx + bi), pz = CityMap.cellCenter(cz + bj), yaw = 0; int best = -99; for (int k = 0; k < 4; k++) { int a = k == 1 ? 1 : k == 3 ? -1 : 0, b = k == 0 ? 1 : k == 2 ? -1 : 0, n = 0; for (int e = 1; e <= 3; e++) { byte t = m.tile(cx + bi + a * e, cz + bj + b * e); n += t == CityMap.BUILDING || t == CityMap.WATER ? -4 : 1; } if (n > best) { best = n; yaw = k * MathUtils.HALF_PI; } }
        dreh[nr] = yaw; tuer[nr].set(px + MathUtils.sin(yaw) * 1.4f, 0, pz + MathUtils.cos(yaw) * 1.4f); tuer[nr].y = m.boden(tuer[nr].x, tuer[nr].z); m.plaetze.reserviere(Plaetze.platz(NAME[nr], px, pz, yaw, 0, 0, ufer ? 4 : 1.6f, ufer ? 4 : 2.4f)); if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[ADRESSE] " + NAME[nr] + " " + tuer[nr] + " gier " + yaw);
    }
    /** Eingang für Karte und Handy. */
    public Vector3 ort(int i) { return tuer[i]; }
    public boolean drin() { return drin >= 0; }

    // ---------------------------------------------------------------- Ablauf
    private void wechsel(Runnable r) { if (dunkel > 0) return; dunkel = 1; danach = r; gewechselt = false; }
    private boolean tippe(String k) { w.player.claimAction(k); if (!w.controls.actionPressed) return false; w.controls.actionPressed = false; return true; }
    private static boolean nah(float x, float z, float a, float b, float r) { return (x - a) * (x - a) + (z - b) * (z - b) < r * r; }
    /** Bin ich gerade an Bord? */
    private boolean anBord() { Vector3 p = w.player.pos; return p.y > .2f && Math.abs(p.x - jx) < 26 && Math.abs(p.z - jz) < 6; }

    @Override public void update(GameWorld world, float dt) {
        uhr += dt; if (dunkel > 0) { dunkel -= dt * 1.6f; w.player.vel.setZero(); w.controls.moveX = w.controls.moveY = 0; if (!gewechselt && dunkel < .5f) { gewechselt = true; danach.run(); } if (dunkel < 0) dunkel = 0; }
        var p = w.player; if (drin >= 0 && (p.dead || w.city.keller == null)) { drin = -1; w.city.keller = null; }
        raketen(dt); int wer = drin >= 0 ? drin : w.city.fremd == null && Math.abs(p.pos.x - jx) < 95 && Math.abs(p.pos.z - jz) < 95 ? JACHT : -1; if (wer != belebt) beleben(wer); for (Statist s : leute) s.lauf(w, dt);
        if (drin == KLUB) AudioSystem.ortsmusik(4); else if (drin == TIEFBLAU) AudioSystem.ortsmusik(4); else if (anBord() && p.vehicle == null) AudioSystem.ortsmusik(w.dayTime > 19 || w.dayTime < 5 ? 5 : 3);
        if (walT >= 0 && (walT += dt) > 15) walT = -1; if (perleT > 0) perleT -= dt; if (sprudelt()) p.health = Math.min(p.maxHealth, p.health + p.maxHealth * .12f * dt);
        if (p.dead || p.vehicle != null || dunkel > 0 || MenuUi.isOpen() || w.city.fremd != null) return;
        if (drin == KLUB) { klub(); return; } if (drin == TIEFBLAU) { tiefblau(); return; } if (w.city.keller != null) return;
        for (int i = 0; i < 3; i++) if (tuer[i].dst2(p.pos) < 2.6f * 2.6f) { if (tippe(i == JACHT ? "TENDER" : i == TIEFBLAU ? "TIEFBLAU" : "ANRUFEN")) hinein(i); return; }
        jacht();
    }
    private void hinein(int i) {
        if (w.wantedLevel > 1) { w.toast(i == KLUB ? "Eine Stimme sagt: Nicht mit der halben Polizei im Schlepptau." : "Mit Sternen kommst du hier nicht hinein.", 4, ROT); return; }
        if (i == JACHT) { AudioSystem.play(w, "platsch", .8f); wechsel(() -> { w.player.pos.set(jx - 19, DECK, jz + 2.6f); ankunft(MathUtils.HALF_PI, "Schuhe bitte abstreifen, Sorgen auch."); Achievements.gib(w, "Landratte ahoi"); }); }
        else if (i == TIEFBLAU) { AudioSystem.play(w, "gong", .8f); wechsel(() -> { runter(TIEFBLAU); w.player.pos.set(tuer[1].x, KY, tuer[1].z + 5.4f); ankunft(MathUtils.PI, "Zwanzig Meter unter dem Meer"); Achievements.gib(w, "Untertauchen mit Stil"); }); }
        else if (passwort) klubTuer(); else {
            MenuPanel m = new MenuPanel("Nummer 13"); m.text = "Es klingelt lange. Eine Stimme flüstert: Was trinkt man hier um Mitternacht?"; String[] a = {"Kamillentee", "Einen Espresso", "Was gibt es denn?"}; for (int k = 0; k < 3; k++) { int n = k; m.add(a[k], null, q -> { MenuUi.close(); if (n == 0) { passwort = true; klubTuer(); } else w.toast(n == 1 ? "So spät? Falsch verbunden. Etwas Beruhigendes!" : "Falsch verbunden. Kleiner Tipp: Es hilft gegen Bauchweh.", 5, ROT); }); } MenuUi.open(m);
        }
    }
    private void klubTuer() { AudioSystem.play(w, "tuer_auf", 1); wechsel(() -> { runter(KLUB); w.player.pos.set(tuer[2].x, KY, tuer[2].z + 3.6f); ankunft(MathUtils.PI, "Was hier geflüstert wird, bleibt hier"); Achievements.gib(w, "Falsch verbunden"); }); }
    private void ankunft(float yaw, String t) { w.player.vel.setZero(); w.player.yaw = w.camera.yaw = yaw; w.camera.pitch = .15f; w.camera.snapTo(w); w.toast(t, 5, GOLD); }
    private void runter(int i) {
        drin = i; float x = tuer[i].x, z = tuer[i].z; CityMap.Keller k = i == TIEFBLAU ? new CityMap.Keller(x - 11, z - 11, x + 11, z + 11, KY, 7) : new CityMap.Keller(x - 11, z - 8, x + 11, z + 8, KY, 4.4f);
        if (i == TIEFBLAU) { k.rx = x; k.rz = z; k.r = 10.6f; k.fest = kisten(x, z, -2.6f, -1, 2.6f, 1, -7.4f, -3.4f, -5.4f, -1.4f, 5.4f, -3.4f, 7.4f, -1.4f, -7.4f, 2.4f, -5.4f, 4.4f, 5.4f, 2.4f, 7.4f, 4.4f); }
        else k.fest = kisten(x, z, -10.4f, -4.6f, -7.4f, 1.4f, -1.4f, -7.4f, 1.6f, -5.2f, 4.2f, -2, 7.4f, 1.2f, -4.8f, 3.6f, -2.8f, 5.4f, 7.6f, -7.6f, 10.6f, -4.2f); w.city.keller = k;
    }
    private static float[] kisten(float x, float z, float... a) { float[] o = a.clone(); for (int i = 0; i < o.length; i += 2) { o[i] += x; o[i + 1] += z; } return o; }
    private void hinauf() { int i = drin; AudioSystem.play(w, "tuer_auf", .9f); wechsel(() -> { drin = -1; w.city.keller = null; w.player.pos.set(tuer[i]); w.player.vel.setZero(); w.player.yaw = w.camera.yaw = dreh[i]; w.camera.snapTo(w); }); }

    // ---------------------------------------------------------------- Klub Nummer 13
    private void klub() {
        float x = w.player.pos.x - tuer[2].x, z = w.player.pos.z - tuer[2].z;
        if (z > 5.4f && Math.abs(x) < 2.2f) { if (tippe("HINAUF")) hinauf(); return; } if (nah(x, z, -6.4f, -1.6f, 2.6f)) { if (tippe("BESTELLEN")) theke("Nummer 13", "Barmann Oskar: Kamillentee? Oder etwas, das so aussieht wie Kamillentee?", "Klub", new Object[][]{{"Kamillentee, doppelt", 15, "Halbe Gesundheit", 0}, {"Mitternachtssirup", 60, "Volle Gesundheit und Weste", 1}}); return; }
        if (nah(x, z, 5.8f, -.4f, 3)) { if (tippe("SPIELTISCH")) PhoneHud.openCasino(); return; } if (nah(x, z, 9, -3.4f, 2.2f)) { if (tippe("SCHWARZMARKT")) PhoneHud.openApp("SCHWARZMARKT"); return; }
        if (nah(x, z, -3.8f, 2.8f, 2.2f)) { if (tippe("FLÜSTERER")) fluesterer(); return; } if (nah(x, z, .1f, -4.4f, 2)) { if (tippe("KLAVIERWUNSCH")) { wunsch = (wunsch + 1) % 4; w.toast("Pianistin Lou: " + new String[]{"Etwas Trauriges. Es heisst Montag.", "Etwas Schnelles. Es heisst Steuererklärung.", "Etwas Altes. Der Komponist lebt noch, sagt aber nichts.", "Das Lied kenne ich nicht. Ich spiele es trotzdem."}[wunsch], 4, BLAU); AudioSystem.play(w, "gong", .5f); } }
    }
    private int wunsch = -1;
    private void fluesterer() {
        MenuPanel m = new MenuPanel("Der Flüsterer"); m.text = "Er spricht so leise, dass sogar der Kamillentee zuhört."; int st = w.wantedLevel, g = Math.max(1500, (int) Math.min(40000, ch.blockcity.economy.Grundbuch.get(w).vermoegen() / 600));
        ware(m, "Sterne vergessen", Math.max(1, st) * Math.max(1, st) * 600, st == 0 ? "Dich sucht gerade niemand" : "Die Polizei verliert deine Akte", () -> { ch.blockcity.police.WantedSystem.clear(w); w.toast("Welche Akte?", 3, GRUEN); });
        ware(m, "Ein Tipp für die Börse", g, "Geheim und leider auch verboten", () -> { Markt.Meldung q = Markt.get(w).tipp(); w.toast(Boerse.FIRMA[q.firma] + " wird bald " + (q.staerke > 0 ? "steigen" : "fallen") + ", in etwa " + Math.max(1, Math.round(q.in / 60)) + " Minuten.", 9, GOLD); });
        ware(m, "Ein Gerücht", 100, "Echte kommen auf die Karte", () -> Geheim.get(w).geruecht()); MenuUi.open(m);
    }
    private void ware(MenuPanel m, String was, int preis, String sub, Runnable tu) { MenuPanel.Item i = m.add(was, MenuUi.chf(preis), pp -> { if (!w.spendMoney(preis, was)) return; MenuUi.close(); AudioSystem.play(w, "pickup", 1); tu.run(); }); i.sub = sub; MenuUi.priceTag(i, w.money, preis); }
    private void theke(String titel, String text, String wo, Object[][] a) { MenuPanel m = new MenuPanel(titel); m.text = text; for (Object[] q : a) { int art = (Integer) q[3]; ware(m, (String) q[0], (Integer) q[1], (String) q[2], () -> { var p = w.player; p.health = art == 0 ? Math.min(p.maxHealth, p.health + p.maxHealth / 2) : p.maxHealth; if (art == 1) p.armor = 100; w.toast(art == 0 ? "Prost." : "Das wirkt sofort.", 3, BLAU); }); } MenuUi.open(m); }

    // ---------------------------------------------------------------- Tiefblau
    private float walT = -1, perleT;
    private void tiefblau() {
        float x = w.player.pos.x - tuer[1].x, z = w.player.pos.z - tuer[1].z;
        if (z > 7.4f && Math.abs(x) < 2.4f) { if (tippe("HINAUF")) hinauf(); return; } if (Math.abs(x) < 4 && Math.abs(z) < 2.6f) { if (tippe("BESTELLEN")) theke("Tiefblau", "Küchenchefin Perla: Bei uns ist alles frisch. Auch die Rechnung.", "Tiefblau", new Object[][]{{"Algensuppe mit Aussicht", 40, "Halbe Gesundheit", 0}, {"Sieben Gänge, acht Gabeln", 280, "Volle Gesundheit und Weste", 1}}); return; }
        if (z < -7) { if (walT < 0 && tippe("KLOPFEN")) { walT = 0; AudioSystem.play(w, "gong", .7f); w.toast("Das war Herr Hugentobler. Er kommt gern, wenn man höflich klopft.", 6, BLAU); Achievements.gib(w, "Walbekanntschaft"); } return; }
        if (x > 7.4f && Math.abs(z) < 3 && perleT <= 0 && tippe("PERLE 300.-")) { if (!w.spendMoney(300, "Muschel")) return; perleT = 2; int r = MathUtils.random(99), g = r < 56 ? 0 : r < 86 ? 350 : r < 98 ? 900 : 4000; if (g > 0) w.addMoney(g, "Perle"); AudioSystem.play(w, g > 300 ? "erfolg" : "klack", .8f); w.toast(g == 0 ? "Leer. Die Muschel schaut dich vorwurfsvoll an." : g == 350 ? "Eine kleine Perle. Immerhin rund." : g == 900 ? "Eine schöne Perle!" : "Eine schwarze Perle! Das ganze Restaurant schaut.", 4, g > 300 ? GOLD : BLAU); }
    }

    // ---------------------------------------------------------------- Jacht
    private boolean sprudelt() { Vector3 p = w.player.pos; return drin < 0 && w.player.vehicle == null && p.y > DECK && p.y < DECK + 1 && p.x > jx - 18.5f && p.x < jx - 13.5f && p.z > jz - 3 && p.z < jz + 1; }
    private void jacht() {
        Vector3 p = w.player.pos; float x = p.x - jx, z = p.z - jz; if (Math.abs(x) > 28 || Math.abs(z) > 9) return;
        if (p.y < .3f && x < -19) { if (tippe("AN BORD")) { p.set(jx - 22.8f, .36f, jz); w.player.vel.setZero(); } return; } if (!anBord()) return;
        if (p.y > OBEN - .3f) { if (nah(x, z, 5.1f, 0, 3.6f)) { if (tippe("BESTELLEN")) theke("Seerösli", "Barkeeper Nino: Auf dem Wasser zählt jede Limo doppelt.", "Jacht", new Object[][]{{"Zitronenlimo mit Schirmli", 25, "Halbe Gesundheit", 0}, {"Kapitänsplatte", 190, "Volle Gesundheit und Weste", 1}}); } return; }
        if (x > 15) { if (tippe("FEUERWERK")) { if (feuerT > 0) w.toast("Der Kapitän sucht noch die Streichhölzer.", 2, BLAU); else if (w.spendMoney(800, "Feuerwerk")) { feuerT = 16; w.toast("Der Kapitän freut sich mehr als du.", 4, GOLD); } } return; }
        if (x < -20.5f && p.y < 1.6f) { if (tippe("JETSKI")) { var b = ch.blockcity.boats.Boat.create(w, 1, jx - 28.5f, jz + 1, -MathUtils.HALF_PI); w.player.enterVehicle(w, b); w.toast("Bring ihn wieder zurück. Oder auch nicht.", 3, BLAU); } return; }
        if (x < -16 && z > 1.6f) { if (tippe("AN LAND")) wechsel(() -> { w.player.pos.set(tuer[0]); w.player.vel.setZero(); w.player.yaw = w.camera.yaw = dreh[0]; w.camera.snapTo(w); }); }
    }
    private float feuerT, naechste; private final Array<float[]> funken = new Array<>(); private static final int[] BUNT = {0xff4060, 0xffd040, 0x50b0ff, 0x60ff90, 0xd070ff, 0xffffff};
    private void raketen(float dt) {
        if (feuerT > 0) { feuerT -= dt; if ((naechste -= dt) <= 0 && feuerT > 2) { naechste = MathUtils.random(.5f, 1.1f); float a = MathUtils.random(MathUtils.PI2), x = jx + MathUtils.sin(a) * 26, z = jz + MathUtils.cos(a) * 26, y = MathUtils.random(26f, 44f); int f = MathUtils.random(5); for (int i = 0; i < 34 && funken.size < 200; i++) { float b = MathUtils.random(MathUtils.PI2), c = MathUtils.random(-1f, 1f), s = MathUtils.random(8f, 12f), q = (float) Math.sqrt(1 - c * c); funken.add(new float[]{x, y, z, MathUtils.sin(b) * q * s, c * s, MathUtils.cos(b) * q * s, 1.6f, BUNT[i % 5 == 0 ? 5 : f]}); } AudioSystem.playAt("explosion", v.set(x, y, z), .5f); } }
        for (int i = funken.size - 1; i >= 0; i--) { float[] f = funken.get(i); f[6] -= dt; f[4] -= 5 * dt; float k = Math.max(0, 1 - 1.2f * dt); f[3] *= k; f[4] *= k; f[5] *= k; f[0] += f[3] * dt; f[1] += f[4] * dt; f[2] += f[5] * dt; if (f[6] <= 0) funken.removeIndex(i); }
    }

    // ---------------------------------------------------------------- Gäste
    private void beleben(int wer) {
        belebt = wer; for (Statist s : leute) s.removed = true; leute.clear(); if (wer < 0) return; int ha = 0xf0c8a0, d = 0x8a5a3c; float P = MathUtils.PI, H = MathUtils.HALF_PI;
        if (wer == JACHT) { float x = jx, z = jz; gast("Nino", 0xf4f4f0, 0x2a4a7a, d, 0x181214, HumanLook.SHORT, false, false, false, x + 7, OBEN, z, -H, Statist.BEDIENT, "Limo oder Limo?"); gast("Kapitän Bucher", 0xf4f4f0, 0x1c2430, ha, 0xd8d8d8, HumanLook.SHORT, true, false, false, x + 13, DECK, z + 1.6f, H, Statist.STEHT, "Wir fahren nirgends hin. Das aber mit Stil.", "Feuerwerk? Endlich fragt jemand!");
            String[] n = {"Flurina", "Pius", "Zoe", "Beat"}; int[] f = {0xff7090, 0x50c0e0, 0xf0d040, 0xa060e0}; for (int i = 0; i < 4; i++) gast(n[i], f[i], i % 2 == 0 ? 0xf0f0f0 : 0x3a6aa0, i % 2 == 0 ? ha : d, new int[]{0xd8b060, 0x2a1c14, 0x7a3a1c, 0x181214}[i], i % 2 == 0 ? HumanLook.LONG : HumanLook.SHORT, false, i > 1, i % 2 == 0, x - 3.4f + i % 2 * 2.4f, OBEN, z - 1.6f + i / 2 * 3, i * 1.7f, Statist.TANZT, "Das Schiff schaukelt im Takt!", "Ist das deine Jacht? Schade."); gast("Tante Heidi", 0xe8a0c0, 0xf4f4f0, ha, 0xe8e8ec, HumanLook.DUTT, false, true, true, x - 12.6f, DECK, z + 1.8f, -H, Statist.REDET, "Ich bin seit Juni an Bord. Niemand hat es gemerkt."); }
        else if (wer == TIEFBLAU) { float x = tuer[1].x, z = tuer[1].z; gast("Perla", 0xf4f4f0, 0x20242c, ha, 0x7a3a1c, HumanLook.DUTT, false, false, true, x, KY, z, 0, Statist.BEDIENT, "Der Lachs ist aus Marzipan. Wir essen keine Gäste.");
            for (int i = 0; i < 4; i++) for (int k = -1; k <= 1; k += 2) { if (i == 2 && k > 0) continue; float tx = i % 2 == 0 ? -6.4f : 6.4f, tz = i < 2 ? -2.4f : 3.4f; gast("Gast " + i + k, new int[]{0x2a3a5a, 0x7a2a3a, 0x3a5a4a, 0xe8e0d0}[i], 0x20222a, i % 2 == 0 ? ha : d, new int[]{0x2a1c14, 0xc8c8c8, 0xb04a28, 0x181214}[(i + k + 4) % 4], k > 0 ? HumanLook.LONG : HumanLook.SHORT, k < 0 && i == 1, i == 3, k > 0, x + tx, KY + .05f, z + tz + k * 1.65f, k > 0 ? P : 0, Statist.SITZT, "Hat der Fisch mich eben angeschaut?", "Welche Gabel ist fürs Dessert?", "Der Druck hier unten. Wie im Büro."); } gast("Sommelier Yves", 0x20242c, 0x181a20, ha, 0x20202a, HumanLook.SHORT, true, false, false, x + 3.4f, KY, z - 5.4f, .4f, Statist.STEHT, "Ein Wasser vom Jahrgang 2071? Ausgezeichnet.", "Klopfen Sie ruhig ans Glas. Er mag das."); }
        else { float x = tuer[2].x, z = tuer[2].z; gast("Oskar", 0x6a1c2a, 0x181a20, ha, 0x3a2a20, HumanLook.SHORT, true, false, false, x - 9.6f, KY, z - 1.6f, H, Statist.BEDIENT, "Kamillentee?", "Ich habe nichts gehört. Was haben Sie gesagt?"); gast("Lou", 0x1c2a4a, 0x1c2a4a, d, 0x14100e, HumanLook.LONG, false, false, true, x + .1f, KY + .05f, z - 4.9f, P, Statist.SITZT, "Dieses Stück heisst: Bitte nicht klatschen."); gast("Der Flüsterer", 0x3a3428, 0x20222a, ha, 0x8a8a88, HumanLook.BALD, true, true, false, x - 3.8f, KY + .05f, z + 5.9f, P, Statist.SITZT, "Psst.", "Nicht so laut denken.");
            for (int i = 0; i < 3; i++) gast(new String[]{"Vera", "Doktor Klemm", "Jeannot"}[i], new int[]{0x8a2a5a, 0x2a4a3a, 0x3a3a5a}[i], 0x181a20, i == 1 ? d : ha, new int[]{0xb04a28, 0xc8c8c8, 0x181214}[i], i == 0 ? HumanLook.LONG : HumanLook.SHORT, i == 1, i == 1, i == 0, x + (i == 0 ? 5.8f : i == 1 ? 8.2f : 3.4f), KY + .05f, z + (i == 0 ? -2.8f : -.4f), i == 0 ? 0 : i == 1 ? -H : H, Statist.SITZT, "Ich gehe mit. Womit, weiss ich noch nicht.", "Diese Karten sind verdächtig rund."); gast("Mirko", 0x202428, 0x202428, d, 0x100c0a, HumanLook.BUZZ, true, true, false, x + 2.7f, KY, z + 6.6f, P, Statist.STEHT, "Kein Handy am Tisch. Ausser es ist wichtig.", "Der Hinterausgang ist auch nur ein Eingang.");
            for (int i = 0; i < 2; i++) gast("Uhrmacher " + (i + 1), 0xe8e4d8, 0x4a4a52, ha, i == 0 ? 0xc8c8c8 : 0x4a2a1a, HumanLook.SHORT, i == 0, true, false, x + 8.4f + i * 1.5f, KY, z - 3.4f, P, Statist.BEDIENT, "Schweizer Qualität. Fast.", "Das Ticken ist aufgemalt."); }
    }
    private void gast(String n, int hemd, int hose, int haut, int haar, int art, boolean bart, boolean brille, boolean frau, float x, float y, float z, float yaw, int was, String... s) { Statist q = new Statist(w, "adr_" + n, hemd, hose, haut, haar, art, bart, brille, frau, x, y, z, yaw, was); q.sagt(s); w.npcs.add(q); leute.add(q); }

    // ---------------------------------------------------------------- Bild
    private ModelInstance jachtB, jachtG, pavillon, kabine, kuppel, kuppelG, klubB, steg, wal, wasser, funke; private final ModelInstance[] fisch = new ModelInstance[4], funkeF = new ModelInstance[6]; private Array<ModelInstance> jachtL, pavL, kabL, kupL, klubL; private final Array<float[]> schwarm = new Array<>();
    private static ModelInstance m(Bau b) { return ch.blockcity.render.Glanz.draussen(new ModelInstance(b.modell(Bau.matt()))); }
    /** Innenräume leuchten selber, dort scheint keine Sonne. */
    private static ModelInstance hell(Bau b, float r, float g, float bl) { ModelInstance m = m(b); for (var q : m.materials) q.set(ColorAttribute.createEmissive(r, g, bl, 1)); return m; }
    private void bauen() {
        Bau b = new Bau(), g = new Bau(); Lichter l = new Lichter(); int we = 0xf6f4ee, gr = 0xd4d8dc, dk = 0x1e2a3a, holz = 0xb07a48, gold = 0xd8a840; java.util.Random z = new java.util.Random(5);
        // Jacht: Rumpf aus Schichten, spitzer Bug
        for (int i = 0; i < 5; i++) { float y = -.9f + i * .56f, q = 3.9f + i * .16f, v = 14.6f + i * .5f; b.farbe(i == 2 ? dk : we); b.q(i == 2 ? dk : we, (-21 + v) / 2, y + .28f, 0, 21 + v, .57f, 2 * q); for (int s = -1; s <= 1; s += 2) { float n = 20 + i * .7f; if (s > 0) b.viereck(v, y, q, n, y, 0, n + .35f, y + .56f, 0, v + .2f, y + .56f, q + .1f); else b.viereck(n, y, 0, v, y, -q, v + .2f, y + .56f, -q - .1f, n + .35f, y + .56f, 0); } }
        b.farbe(holz).viereck(15, DECK, 4.6f, 22.6f, DECK, 0, 22.6f, DECK, 0, 15, DECK, -4.6f); for (int i = 0; i < 36; i++) b.q(Bau.heller(holz, .88f + z.nextFloat() * .24f), -20.5f + i, DECK - .02f, 0, .94f, .06f, 9);
        b.q(we, -22.7f, .1f, 0, 3.6f, .5f, 7.2f); for (int i = 0; i < 7; i++) b.q(Bau.heller(holz, .9f + i % 2 * .16f), -24.2f + i * .5f, .35f, 0, .46f, .04f, 7); for (int i = 0; i < 5; i++) b.q(we, -23.25f + i * .5f + .02f, (.35f + i * .31f) / 2, 2.9f, .5f, .35f + i * .31f, 1.4f);
        for (int s = -1; s <= 1; s += 2) { for (int i = 0; i < 9; i++) b.q(gr, -20.6f + i * 4.4f, DECK + .5f, s * 4.5f, .07f, 1, .07f); b.q(holz, -2.9f, DECK + 1.02f, s * 4.5f, 35.8f, .07f, .14f); g.q(0x9ad8f4, -2.9f, DECK + .5f, s * 4.5f, 35.6f, .84f, .04f); for (int i = 0; i < 8; i++) l.q(0xffe0a0, -18 + i * 4.4f, -.1f + .7f, s * 4.52f, .5f, .22f, .1f); l.q(0x40c8ff, -3, -.55f, s * 4.2f, 34, .08f, .1f); }
        // Kabine mit Fensterband, Sonnendeck, Theke, Schirmdach, Mast
        b.q(we, 1.5f, DECK + 1.35f, 0, 15, 2.7f, 6.8f).q(dk, 1.5f, DECK + 1.6f, 0, 15.06f, 1.2f, 6.86f); for (int i = 0; i < 7; i++) b.q(we, -5 + i * 2.2f, DECK + 1.6f, 0, .2f, 1.2f, 6.9f); b.q(we, 1.5f, OBEN - .15f, 0, 16.2f, .3f, 8.4f); for (int i = 0; i < 16; i++) b.q(Bau.heller(holz, .88f + z.nextFloat() * .24f), -6.1f + i, OBEN + .005f, 0, .94f, .03f, 8.2f); for (int i = 0; i < 10; i++) b.q(we, -10.75f + i * .5f, DECK + (i + 1) * .15f, -2.65f, .5f, (i + 1) * .3f, 1.5f);
        for (int s = -1; s <= 1; s += 2) { b.q(holz, 2.3f, OBEN + 1.02f, s * 4.1f, 14.6f, .07f, .12f); g.q(0x9ad8f4, 2.3f, OBEN + .5f, s * 4.1f, 14.5f, .86f, .04f); for (int i = 0; i < 4; i++) b.q(gr, 2.6f + i % 2 * 5.6f, OBEN + 1.6f, s * 3.2f, .12f, 3.2f, .12f); } g.q(0x9ad8f4, 9.6f, OBEN + .5f, 0, .04f, .86f, 8.2f); b.q(we, 5.4f, OBEN + 3.25f, 0, 7.6f, .2f, 7.4f).q(dk, 5.4f, OBEN + 3.4f, 0, 6.4f, .1f, 6.2f); b.q(dk, 5.1f, OBEN + .52f, 0, 1.8f, 1.04f, 5).q(gr, 5.1f, OBEN + 1.08f, 0, 2.1f, .08f, 5.3f); l.q(0xff70c0, 4.17f, OBEN + .3f, 0, .04f, .1f, 4.8f); for (int i = 0; i < 9; i++) b.q(new int[]{0x3aa060, 0xd05030, 0xe8c040, 0x5080d0}[i % 4], 5.7f, OBEN + 1.3f, -2 + i * .5f, .12f, .36f, .12f); for (int i = 0; i < 12; i++) l.q(new int[]{0xffe0a0, 0xffb060, 0xff80a0}[i % 3], 1.7f, OBEN + 3.1f, -3.3f + i * .6f, .14f, .16f, .14f);
        b.q(gr, 8, OBEN + 4.8f, 0, .2f, 2.8f, .2f).q(we, 8, OBEN + 5.4f, 0, .3f, .16f, 3).q(dk, 8, OBEN + 6.2f, 0, .5f, .3f, .5f); l.q(0xff4040, 8, OBEN + 6.45f, 0, .16f, .16f, .16f); l.schrift("SEERÖSLI", 2, DECK + .18f, 3.5f, .16f, 0x1c3c70);
        // Whirlpool, Liegen, Kissen auf dem Bug, Rettungsringe
        b.q(we, -16, DECK + .25f, -1, 5, .5f, 4).q(0x2a9ac0, -16, DECK + .3f, -1, 4.4f, .44f, 3.4f); l.q(0x60e0ff, -16, DECK + .5f, -2.72f, 4, .06f, .06f); for (int i = 0; i < 3; i++) { b.q(we, -9 + i * 1.6f, DECK + .3f, 2.9f, 1, .14f, 2.1f).q(new int[]{0xff7090, 0x50c0e0, 0xf0d040}[i], -9 + i * 1.6f, DECK + .4f, 3, .9f, .08f, 1.7f); } b.q(we, 12, DECK + .3f, -1.5f, 3.4f, .5f, 3).q(0x2f6a90, 12, DECK + .6f, -1.5f, 3.2f, .14f, 2.8f); for (int i = 0; i < 4; i++) b.q(i % 2 == 0 ? 0xf0d040 : 0xff7090, 13.3f, DECK + .85f, -2.6f + i * .72f, .3f, .5f, .6f); for (int s = -1; s <= 1; s += 2) b.rohr(0xe04030, -20.6f, DECK + .55f, s * 3.6f, .3f, DECK + .7f, .3f, 12); b.q(0x20242a, 17.6f, DECK + .3f, 0, 1.2f, .6f, 1.2f); for (int i = 0; i < 4; i++) b.rohr(BUNT[i], 17.3f + i % 2 * .6f, DECK + .6f, -.3f + i / 2 * .6f, .14f, DECK + 1.3f, .14f, 8);
        jachtB = m(b); jachtG = new ModelInstance(g.modell(Bau.glas(.28f))); jachtL = l.fertig(); for (ModelInstance q : jachtL) q.transform.setToTranslation(jx, 0, jz); jachtB.transform.setToTranslation(jx, 0, jz); jachtG.transform.setToTranslation(jx, 0, jz);
        // Steg mit Tender bei den Villen
        for (int i = 0; i < 9; i++) b.q(Bau.heller(holz, .9f + i % 2 * .16f), 0, .1f, -4 - i * .6f, 2.4f, .1f, .56f); for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 4; i++) b.rohr(0x6a4a30, s * 1.3f, -1, -4 - i * 1.7f, .12f, 1, .12f, 6); b.q(0xf4f0e4, -2.4f, 1.6f, -1.8f, .14f, 3.2f, .14f).q(dk, -1.6f, 2.7f, -1.8f, 3, .9f, .12f); l = new Lichter(); l.schrift("TENDER", -1.6f, 2.45f, -1.72f, .11f, 0xffd060); steg = m(b); stegL = l.fertig();
        // Pavillon Tiefblau: runder Glasbau mit Muschel
        b.rohr(0xe8e4d8, 0, 0, -2.8f, 3, .3f, 2.9f, 24).rohr(0x2a6a8a, 0, 3.2f, -2.8f, 2.8f, 3.5f, 2.9f, 24).rohr(0x3a90b0, 0, 3.5f, -2.8f, 2.6f, 4.6f, .4f, 24).rohr(0xc8d0d8, 0, .3f, -2.8f, 1.1f, 3.2f, 1.1f, 16); for (int i = 0; i < 12; i++) { float a = i * MathUtils.PI2 / 12; b.q(0xe8e4d8, MathUtils.sin(a) * 2.6f, 1.75f, -2.8f + MathUtils.cos(a) * 2.6f, .14f, 2.9f, .14f); } b.q(0x1a4a64, 0, 1.4f, -1.64f, 1.5f, 2.2f, .1f); l = new Lichter(); l.schild(b, "TIEFBLAU", 0, 3.75f, .2f, .15f, 0x60e0ff); l.rohr(0x60e0ff, 0, 3.12f, -2.8f, 2.7f, 3.2f, 2.7f, 24); pavillon = m(b); pavL = l.fertig();
        // Telefonkabine
        b.q(0xa81c28, 0, .1f, -3.55f, 1.5f, .2f, 1.4f).q(0xa81c28, 0, 2.55f, -3.55f, 1.5f, .4f, 1.4f).q(0x8a1420, 0, 2.8f, -3.55f, 1.2f, .16f, 1.1f); for (int s = -1; s <= 1; s += 2) for (int k = -1; k <= 1; k += 2) b.q(0xa81c28, s * .68f, 1.3f, -3.55f + k * .63f, .14f, 2.4f, .14f); for (int i = 0; i < 4; i++) b.q(0xa81c28, 0, .75f + i * .45f, -2.94f, 1.3f, .05f, .06f).q(0xa81c28, -.7f, .75f + i * .45f, -3.55f, .06f, .05f, 1.2f).q(0xa81c28, .7f, .75f + i * .45f, -3.55f, .06f, .05f, 1.2f); // Rückwand, daran der Apparat mit Hörer, Schnur, Tasten und Ablage. Aussen hängt ein Plakat mit einer Tasse Tee
        b.q(0xa81c28, 0, 1.3f, -4.21f, 1.24f, 2.3f, .07f).q(0x8a1420, 0, .55f, -4.165f, 1.1f, .7f, .03f).q(0x59616a, 0, 1.45f, -4.16f, .84f, 1.05f, .04f).q(0x20242a, 0, 1.5f, -4.06f, .5f, .7f, .18f).q(0x343a43, 0, 1.79f, -3.96f, .44f, .06f, .03f).q(0x101216, .16f, 1.52f, -3.93f, .07f, .44f, .07f).q(0x101216, .16f, 1.72f, -3.92f, .1f, .1f, .1f).q(0x101216, .16f, 1.32f, -3.92f, .1f, .1f, .1f).q(0xd8a840, -.08f, 1.68f, -3.965f, .2f, .09f, .02f).q(0xc8ccd2, -.08f, 1.24f, -3.965f, .16f, .06f, .02f);
        for (int i = 0; i < 12; i++) b.q(0xd8dce2, -.15f + i % 3 * .07f, 1.55f - i / 3 * .07f, -3.962f, .05f, .05f, .02f); for (int i = 0; i < 6; i++) b.q(0x101216, .16f + .05f * MathUtils.sin(i * 1.1f), 1.24f - i * .05f, -3.94f, .025f, .06f, .025f); b.q(0x7a828c, 0, .98f, -4f, .96f, .04f, .36f).q(0xe8c040, -.28f, 1.03f, -4f, .24f, .06f, .28f).q(0xf4f0e6, .24f, 1.005f, -3.98f, .16f, .01f, .2f);
        b.q(0x20242a, 0, 1.42f, -4.255f, .94f, 1.34f, .03f).q(0xf2e6c4, 0, 1.42f, -4.275f, .86f, 1.26f, .02f).q(0xd8902c, 0, 1.3f, -4.29f, .34f, .24f, .02f).q(0xd8902c, -.22f, 1.31f, -4.29f, .1f, .14f, .02f).q(0xf2e6c4, -.215f, 1.31f, -4.296f, .05f, .08f, .02f).q(0xb87420, 0, 1.15f, -4.29f, .48f, .04f, .02f); for (int i = -1; i <= 1; i++) b.q(0xc8b890, i * .1f + .015f, 1.54f, -4.29f, .025f, .1f, .02f).q(0xc8b890, i * .1f - .015f, 1.64f, -4.29f, .025f, .1f, .02f); b.q(0xa81c28, 0, .93f, -4.29f, .6f, .07f, .02f); l = new Lichter(); b.q(0x14181e, 0, 2.55f, -2.83f, 1.3f, .27f, .06f); l.schrift("TELEFON", 0, 2.465f, -2.9f, .042f, 0xffe8b0); l.q(0xffe8b0, 0, 2.3f, -3.55f, .5f, .06f, .5f); kabine = m(b); kabL = l.fertig();
    }
    private Array<ModelInstance> stegL;
    private void bauenTief() {
        Bau b = new Bau(), g = new Bau(); Lichter l = new Lichter(); java.util.Random z = new java.util.Random(9); int st = 0x24506a, gold = 0xd8a840;
        b.rohr(0x1c3a50, 0, -.4f, 0, 10.9f, 0, 10.9f, 40); for (int i = 0; i < 5; i++) b.rohr(i % 2 == 0 ? 0x2a5a78 : 0x234c66, 0, .001f + i * .004f, 0, 10.6f - i * 2, .004f + i * .004f, 10.6f - i * 2, 40); for (int i = 0; i < 14; i++) { float a = i * MathUtils.PI2 / 14; for (int k = 0; k < 10; k++) { float t0 = k / 10f * MathUtils.HALF_PI, t1 = (k + 1) / 10f * MathUtils.HALF_PI, r0 = MathUtils.cos(t0) * 10.8f, r1 = MathUtils.cos(t1) * 10.8f, y0 = MathUtils.sin(t0) * 7, y1 = MathUtils.sin(t1) * 7, sa = MathUtils.sin(a), ca = MathUtils.cos(a), q = .13f; b.farbe(k % 2 == 0 ? st : 0x2c5c78); b.viereck(sa * r0 - ca * q, y0, ca * r0 + sa * q, sa * r0 + ca * q, y0, ca * r0 - sa * q, sa * r1 + ca * q, y1, ca * r1 - sa * q, sa * r1 - ca * q, y1, ca * r1 + sa * q).viereck(sa * r1 - ca * q, y1, ca * r1 + sa * q, sa * r1 + ca * q, y1, ca * r1 - sa * q, sa * r0 + ca * q, y0, ca * r0 - sa * q, sa * r0 - ca * q, y0, ca * r0 + sa * q); } } b.rohr(st, 0, 0, 0, 10.85f, .5f, 10.85f, 40).rohr(st, 0, 6.6f, 0, 2.2f, 7, 1.4f, 20);
        b.q(0x16303f, 0, .52f, 0, 5.2f, 1.04f, 2).q(gold, 0, 1.08f, 0, 5.5f, .08f, 2.3f); l.q(0x40d0ff, 0, .25f, 1.02f, 5, .1f, .04f).q(0x40d0ff, 0, .25f, -1.02f, 5, .1f, .04f); for (int i = 0; i < 8; i++) b.q(new int[]{0x3aa0c0, 0xd8e8f0, 0x60d0b0}[i % 3], -2 + i * .56f, 1.32f, -.4f, .13f, .4f, .13f);
        for (int i = 0; i < 4; i++) { float x = i % 2 == 0 ? -6.4f : 6.4f, q = i < 2 ? -2.4f : 3.4f; b.rohr(0xf4f0e8, x, .72f, q, 1.05f, .8f, 1.05f, 18).rohr(gold, x, 0, q, .5f, .06f, .5f, 12).rohr(gold, x, 0, q, .08f, .74f, .08f, 8).rohr(0xf4f4f4, x, .8f, q - .55f, .28f, .83f, .3f, 12).rohr(0xf4f4f4, x, .8f, q + .55f, .28f, .83f, .3f, 12); l.q(0xffd890, x, .98f, q, .1f, .3f, .1f); for (int k = -1; k <= 1; k += 2) b.q(0x2f7a94, x, .28f, q + k * 1.7f, .8f, .5f, .7f).q(0x2f7a94, x, .85f, q + k * 2, .8f, .8f, .14f); }
        b.q(0xb8a888, 9, .4f, 0, 1.3f, .8f, 2.6f); for (int i = 0; i < 5; i++) b.rohr(0xe8c8d0, 8.9f, .8f, -1 + i * .5f, .22f, .92f, .12f, 8); b.q(st, 0, 1.6f, 10.9f, 3.2f, 3.2f, .3f).q(0xc8d0d8, -.72f, 1.25f, 10.72f, 1.36f, 2.4f, .06f).q(0xc8d0d8, .72f, 1.25f, 10.72f, 1.36f, 2.4f, .06f); l.q(0x50ff90, 0, 2.75f, 10.7f, .5f, .16f, .05f);
        kuppel = hell(b, .16f, .2f, .26f); kupL = l.fertig();
        // Meer rundherum: Zylinder in Blautönen, Korallen, Felsen, Lichtstrahlen
        for (int i = 0; i < 28; i++) { float a = i * MathUtils.PI2 / 28, c = (i + 1) * MathUtils.PI2 / 28; int[] f = {0x06202e, 0x0a3448, 0x0e4a64, 0x146486, 0x1c80a4}; for (int k = 0; k < 5; k++) { float y0 = -2 + k * 7, y1 = y0 + 7, r = 46; b.farbe(f[k]); b.viereck(MathUtils.sin(c) * r, y0, MathUtils.cos(c) * r, MathUtils.sin(a) * r, y0, MathUtils.cos(a) * r, MathUtils.sin(a) * r, y1, MathUtils.cos(a) * r, MathUtils.sin(c) * r, y1, MathUtils.cos(c) * r); } b.farbe(0x1c80a4).dreieck(0, 33, 0, MathUtils.sin(c) * 46, 33, MathUtils.cos(c) * 46, MathUtils.sin(a) * 46, 33, MathUtils.cos(a) * 46); }
        b.rohr(0x3a5a58, 0, -1.2f, 0, 46, -.6f, 46, 28); for (int i = 0; i < 70; i++) { float a = z.nextFloat() * MathUtils.PI2, r = 13 + z.nextFloat() * 26, x = MathUtils.sin(a) * r, q = MathUtils.cos(a) * r, s = .5f + z.nextFloat(); int k = i % 5; if (k == 0) b.brocken(0x3a4a50, x, 0, q, s * 1.5f, z); else if (k == 1) for (int e = 0; e < 5; e++) b.q(e % 2 == 0 ? 0xf06a80 : 0xd84a68, x + (z.nextFloat() - .5f) * s, .3f + e * .35f * s, q + (z.nextFloat() - .5f) * s, .24f * s, .9f * s, .24f * s); else if (k == 2) b.rohr(0xe8a040, x, -.6f, q, .2f, .7f * s, .9f * s, 7); else for (int e = 0; e < 6; e++) b.q(e % 2 == 0 ? 0x2f9a5a : 0x3ab46a, x + .1f * MathUtils.sin(e * 1.3f), -.3f + e * .5f * s, q, .16f, .52f * s, .3f); }
        meer = hell(b, .2f, .24f, .28f); for (int i = 0; i < 6; i++) { float a = i * 1.05f; g.ort(MathUtils.sin(a) * 18, 14, MathUtils.cos(a) * 18, i * 40); g.q(0xa0e8ff, 0, 0, 0, 2.6f, 36, .3f); g.ort(); } strahl = new ModelInstance(g.modell(Bau.glas(.07f))); g.kugel((x, y, q) -> 0x80d8f8, 0, 0, 0, 1, 1, 24, 12, 0); glas = new ModelInstance(g.modell(Bau.glas(.1f)));
        int[][] f = {{0xffa030, 0xffffff}, {0x40a0ff, 0xf0e040}, {0xe04a80, 0xffd0e0}, {0x60e0b0, 0x208a70}}; for (int i = 0; i < 4; i++) { b.q(f[i][0], 0, 0, 0, .14f, .34f, .62f).q(f[i][1], 0, 0, .1f, .15f, .36f, .12f).q(f[i][0], 0, 0, .38f, .1f, .22f, .18f).q(f[i][1], 0, 0, -.42f, .06f, .4f, .26f).q(0x101418, .08f, .06f, .3f, .02f, .06f, .06f).q(0x101418, -.08f, .06f, .3f, .02f, .06f, .06f); fisch[i] = hell(b, .25f, .25f, .25f); }
        for (int i = 0; i < 46; i++) schwarm.add(new float[]{13 + z.nextFloat() * 14, .8f + z.nextFloat() * 8, z.nextFloat() * MathUtils.PI2, (.05f + z.nextFloat() * .09f) * (i % 3 == 0 ? -1 : 1), i % 4, .7f + z.nextFloat() * 1.1f});
        // Herr Hugentobler
        int wo = 0x2a4a6a, wu = 0xc8d4dc; b.q(wo, 0, .6f, 1, 4.2f, 2.4f, 8).q(wu, 0, -.7f, 1.2f, 3.9f, 1, 7.6f).q(wo, 0, .4f, 5.6f, 3.6f, 1.9f, 2).q(wu, 0, -.7f, 5.4f, 3.3f, .8f, 1.8f).q(wo, 0, .5f, -4.4f, 2.6f, 1.6f, 3.4f).q(wo, 0, .6f, -7, 1.4f, 1, 2.4f).q(wo, 0, .7f, -8.8f, 5.4f, .3f, 1.6f).q(wo, 2.8f, -.4f, 2.4f, 2.4f, .3f, 1.4f).q(wo, -2.8f, -.4f, 2.4f, 2.4f, .3f, 1.4f); for (int s = -1; s <= 1; s += 2) b.q(0xf4f4f4, s * 1.82f, .3f, 5.4f, .1f, .5f, .5f).q(0x101418, s * 1.88f, .3f, 5.5f, .1f, .28f, .28f); b.q(0x101418, 0, -.25f, 6.62f, 2.8f, .1f, .04f); wal = hell(b, .22f, .24f, .26f);
    }
    private ModelInstance meer, strahl, glas;
    private void bauenKlub() {
        Bau b = new Bau(); Lichter l = new Lichter(); java.util.Random z = new java.util.Random(3); int rot = 0x5a1420, holz = 0x4a2a1a, gold = 0xc89838, gr = 0x1c2a24;
        for (int i = 0; i < 22; i++) for (int k = 0; k < 16; k++) b.q((i + k) % 2 == 0 ? 0x2a1c18 : 0x3a2820, -10.5f + i, -.05f, -7.5f + k, 1, .1f, 1); b.q(0x141012, 0, 4.45f, 0, 22, .1f, 16);
        for (int s = -1; s <= 1; s += 2) { b.q(rot, 0, 2.2f, s * 8.05f, 22, 4.4f, .1f).q(rot, s * 11.05f, 2.2f, 0, .1f, 4.4f, 16).q(holz, 0, .6f, s * 7.97f, 22, 1.2f, .06f).q(holz, s * 10.97f, .6f, 0, .06f, 1.2f, 16).q(gold, 0, 1.23f, s * 7.95f, 22, .06f, .08f).q(gold, s * 10.95f, 1.23f, 0, .08f, .06f, 16); for (int i = 0; i < 7; i++) { b.q(gold, -9 + i * 3, 2.7f, s * 7.93f, .1f, .5f, .14f); l.q(0xffc070, -9 + i * 3, 3.05f, s * 7.86f, .26f, .3f, .22f); } for (int i = 0; i < 5; i++) b.q(0x6a1826, 0, 2.8f, s * 7.98f, 0, 0, 0); }
        // Theke links mit Flaschenwand, Klavier hinten, Spieltisch rechts, Werkstatt hinter Glas, Nische
        b.q(holz, -7.8f, .55f, -1.6f, .8f, 1.1f, 6).q(gold, -7.8f, 1.13f, -1.6f, 1, .07f, 6.2f).q(0x2a1812, -10.7f, 1.8f, -1.6f, .4f, 3.2f, 6); for (int e = 0; e < 4; e++) { b.q(gold, -10.4f, .9f + e * .7f, -1.6f, .3f, .05f, 5.8f); for (int i = 0; i < 17; i++) b.q(new int[]{0x3aa060, 0xd05030, 0xe8c040, 0x5080d0, 0xb060c0, 0xe8f0f0}[z.nextInt(6)], -10.4f, 1.12f + e * .7f, -4.2f + i * .33f, .13f, .34f + z.nextFloat() * .12f, .13f); } l.q(0xff9040, -10.48f, 3.35f, -1.6f, .06f, .06f, 5.6f).q(0xff9040, -7.38f, .25f, -1.6f, .04f, .08f, 5.8f); for (int i = 0; i < 4; i++) b.rohr(gold, -6.6f, 0, -3.8f + i * 1.5f, .24f, .05f, .24f, 8).q(gold, -6.6f, .36f, -3.8f + i * 1.5f, .07f, .66f, .07f).rohr(0x8a1c2c, -6.6f, .68f, -3.8f + i * 1.5f, .25f, .8f, .25f, 10);
        b.q(0x14141a, .1f, .75f, -6.4f, 2.8f, .5f, 1.8f).q(0x14141a, .1f, 1.7f, -7.1f, 2.8f, 1.5f, .08f).q(0xf4f4f0, .1f, .92f, -5.4f, 2.4f, .06f, .4f); for (int i = 0; i < 12; i++) b.q(0x14141a, -.95f + i * .19f, .97f, -5.48f, .07f, .05f, .24f); for (int s = -1; s <= 1; s += 2) b.q(0x14141a, .1f + s * 1.25f, .25f, -5.7f, .14f, .5f, .14f); b.q(0x14141a, .1f, .25f, -4.9f, 1, .5f, .5f); b.q(0x2a1812, .1f, .03f, -6, 5, .1f, 3.6f);
        b.rohr(holz, 5.8f, 0, -.4f, .5f, .7f, .3f, 12).rohr(holz, 5.8f, .7f, -.4f, 1.6f, .8f, 1.6f, 24).rohr(0x1c6a40, 5.8f, .8f, -.4f, 1.4f, .82f, 1.4f, 24); for (int i = 0; i < 9; i++) b.q(i % 2 == 0 ? 0xf4f4f0 : 0xe0b030, 5 + i % 3 * .7f, .85f, -1 + i / 3 * .5f, .16f, .05f, .22f); b.q(gold, 5.8f, 3.4f, -.4f, .05f, 1.9f, .05f).rohr(0x1c6a40, 5.8f, 2.3f, -.4f, .9f, 2.7f, .2f, 16); l.rohr(0xffe0a0, 5.8f, 2.26f, -.4f, .8f, 2.3f, .8f, 16); for (int i = 0; i < 3; i++) b.q(rot, i == 0 ? 5.8f : i == 1 ? 8.2f : 3.4f, .28f, i == 0 ? -2.8f : -.4f, .8f, .5f, .8f);
        b.q(0x3a4048, 9.1f, .45f, -5.9f, 3, .9f, 3).q(0x6a7078, 9.1f, .93f, -5.9f, 3.1f, .07f, 3.1f); for (int i = 0; i < 14; i++) b.rohr(i % 3 == 0 ? 0xe0b030 : 0xc8d0d8, 7.9f + i % 5 * .6f, .97f, -7 + i / 5 * .8f, .16f, 1.02f, .16f, 10); l.q(0xc0f0ff, 9.1f, 3.2f, -5.9f, 2, .08f, .2f); b.q(gold, 9.1f, 3.8f, -5.9f, .04f, 1.2f, .04f); for (int i = 0; i < 3; i++) b.q(0xa8824c, 10.2f, .4f + i * .62f, -7.3f + i * .1f, 1, .6f, .8f); l.schrift("HINTERZIMMER", 8.9f, 3.55f, -7.9f, .1f, 0xff50a0);
        b.rohr(holz, -3.8f, .66f, 4.5f, .9f, .74f, .9f, 16).rohr(holz, -3.8f, 0, 4.5f, .12f, .7f, .12f, 8).q(rot, -3.8f, .3f, 6.2f, 3, .6f, 1).q(rot, -3.8f, .95f, 6.75f, 3, .9f, .2f); l.q(0xffa050, -3.8f, .86f, 4.5f, .12f, .22f, .12f); b.q(0x20242a, 0, 1.4f, 7.9f, 2.2f, 2.8f, .2f).q(0x8a1420, 0, 1.25f, 7.77f, 1.6f, 2.5f, .08f); l.q(0x50ff90, 0, 2.95f, 7.8f, .5f, .16f, .05f); l.schrift("NUMMER 13", 0, 3.4f, -7.9f, .2f, 0xffb040); for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 6; i++) b.q(i % 2 == 0 ? 0x7a1c2c : 0x5a1420, s * 3.2f + (i - 2.5f) * .26f, 2.2f, -7.9f, .26f, 4.3f, .16f); b.q(0x3a5a48, -9.6f, .3f, 6.4f, .7f, .6f, .7f); for (int i = 0; i < 6; i++) b.q(i % 2 == 0 ? 0x2f7a3a : 0x3a9048, -9.6f + MathUtils.sin(i * 1.05f) * .3f, 1.1f + i * .12f, 6.4f + MathUtils.cos(i * 1.05f) * .3f, .24f, .9f, .24f);
        klubB = hell(b, .15f, .11f, .08f); klubL = l.fertig();
    }

    private void teil(RenderContext ctx, ModelInstance q, float x, float y, float z, float grad) { q.transform.setToTranslation(x, y, z).rotate(Vector3.Y, grad); ctx.batch.render(q, ctx.env); }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null) return; var t = ctx.batch;
        if (drin == TIEFBLAU) {
            if (kuppel == null) bauenTief(); float x = tuer[1].x, z = tuer[1].z; teil(ctx, meer, x, KY, z, 0); t.flush(); for (float[] f : schwarm) { float a = f[2] + uhr * f[3], r = f[0] + MathUtils.sin(uhr * .5f + f[2]) * 1.4f; ModelInstance q = fisch[(int) f[4]]; q.transform.setToTranslation(x + MathUtils.sin(a) * r, KY + f[1] + .4f * MathUtils.sin(uhr + f[2] * 3), z + MathUtils.cos(a) * r).rotateRad(Vector3.Y, a + (f[3] > 0 ? MathUtils.HALF_PI : -MathUtils.HALF_PI) + .2f * MathUtils.sin(uhr * 7 + f[2])).scale(f[5], f[5], f[5]); t.render(q, ctx.env); t.flush(); }
            if (walT >= 0) { float k = walT / 15, a = MathUtils.PI + (k - .5f) * 2.6f; wal.transform.setToTranslation(x + MathUtils.sin(a) * 19, KY + 4.4f + MathUtils.sin(walT) * .5f, z + MathUtils.cos(a) * 19).rotateRad(Vector3.Y, a + MathUtils.HALF_PI).rotate(Vector3.X, 5 * MathUtils.sin(walT * 1.3f)); t.render(wal, ctx.env); t.flush(); }
            teil(ctx, kuppel, x, KY, z, 0); for (ModelInstance q : kupL) teil(ctx, q, x, KY, z, 0); t.flush(); teil(ctx, strahl, x, KY, z, uhr * 1.5f); t.flush(); glas.transform.setToTranslation(x, KY, z).scale(10.7f, 7, 10.7f); t.render(glas, ctx.env); t.flush(); return;
        }
        if (drin == KLUB) { if (klubB == null) bauenKlub(); teil(ctx, klubB, tuer[2].x, KY, tuer[2].z, 0); for (ModelInstance q : klubL) teil(ctx, q, tuer[2].x, KY, tuer[2].z, 0); t.flush(); return; }
        if (w.city.keller != null) return; Vector3 c = ctx.cam.position; float weit = ctx.viewDistance + 40; if (jachtB == null) bauen();
        if (Vector3.dst2(c.x, 0, c.z, jx, 0, jz) < weit * weit) { Skybar.nachtlicht(jachtB, w.dayTime, 1); t.render(jachtB, ctx.env); for (ModelInstance q : jachtL) t.render(q, ctx.env); t.render(jachtG, ctx.env); t.flush(); }
        for (int i = 0; i < 3; i++) if (tuer[i].dst2(c) < (i == KLUB ? 120 * 120 : weit * weit)) { float g = dreh[i] * MathUtils.radiansToDegrees; ModelInstance q = i == JACHT ? steg : i == TIEFBLAU ? pavillon : kabine; teil(ctx, q, tuer[i].x, tuer[i].y, tuer[i].z, g); for (ModelInstance s : i == JACHT ? stegL : i == TIEFBLAU ? pavL : kabL) teil(ctx, s, tuer[i].x, tuer[i].y, tuer[i].z, g); t.flush(); if (tuer[i].dst2(c) < 60 * 60) ch.blockcity.missions.MarkerRenderer.get().groundRing(ctx, tuer[i].x, tuer[i].y + .08f, tuer[i].z, 1.5f, GOLD); }
        if (funken.size > 0) { if (funkeF[0] == null) for (int i = 0; i < 6; i++) { Bau b = new Bau(); int f = BUNT[i]; b.q(f, 0, 0, 0, 1, 1, 1); funkeF[i] = new ModelInstance(b.modell(Bau.leuchten((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f))); } for (float[] f : funken) { int n = 0; while (BUNT[n] != (int) f[7]) n++; float s = .6f * Math.min(1, f[6]); funkeF[n].transform.setToTranslation(f[0], f[1], f[2]).scale(s, s, s); t.render(funkeF[n], ctx.env); t.flush(); } }
    }
    public static void install(GameScreen s) { s.hud.overlays.add(get(s.world)); }
    @Override public void draw(GameWorld world, Hud hud) { if (dunkel > 0) hud.box(0, 0, hud.W(), hud.H(), 0, 0, 0, dunkel > .5f ? (1 - dunkel) * 2 : dunkel * 2); }
    /** Nur für Tests. */
    public String debug(String a) { switch (a) { case "jacht" -> hinein(0); case "tief" -> hinein(1); case "klub" -> { passwort = true; hinein(2); } case "wal" -> walT = 0; case "feuer" -> feuerT = 16; case "raus" -> hinauf(); default -> { int i = Integer.parseInt(a); w.player.pos.set(tuer[i].x + MathUtils.sin(dreh[i]) * 4, w.city.boden(tuer[i].x, tuer[i].z) + .1f, tuer[i].z + MathUtils.cos(dreh[i]) * 4); w.player.yaw = w.camera.yaw = dreh[i] + MathUtils.PI; w.camera.snapTo(w); } } return "[ADRESSE] " + a + " drin " + drin + " " + w.player.pos; }
}
