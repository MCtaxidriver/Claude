package ch.blockcity.firma;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.minigames.Sites;
import ch.blockcity.npc.Sprechblasen;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import java.util.Random;

/** Firmengelände in der Welt. Jeder Ausbau in der App wächst hier wirklich: Hallen, Labor, Kraftwerk und ein Turm mit Namen. Auch die Firmen der Mitspieler stehen da. */
public final class Campus implements GameSystem {
    private static final int B = 7;
    private static final class Platz {
        String name; final Vector3 ort = new Vector3(); float[] fest = {}; String stand = "-"; ModelInstance haus, bild; final Array<ModelInstance> autos = new Array<>(); final Array<ModelInstance> lichter = new Array<>(); final Array<Statist> leute = new Array<>();
        String firma = ""; int farbe, sektor; final int[] bau = new int[Firma.BAUTEN]; boolean mein, belegt; int imBau = -1; float bauT;
    }
    /** Mitte und Grundfläche je Bau: Büro, Werk, Labor, Lager, Kantine, Kraftwerk, Hauptsitz. */
    private static final float[][] LAGE = {{-17, -15, 14, 11}, {9.5f, 7, 27, 17}, {-18, 1, 13, 13}, {-14, 19.5f, 20, 9.5f}, {18.5f, -17, 11, 8}, {21, 21.5f, 9, 9}, {2.5f, -14, 11, 11}};
    private final GameWorld w; private final Array<Platz> plaetze = new Array<>(); private float uhr, ruhe; private static ModelInstance rauch, gerippe;
    private final Vector3 v = new Vector3();

    public static Campus get(GameWorld w) { return w.system(Campus.class); }
    public Campus(GameWorld w) {
        this.w = w; CityMap m = w.city; float[] o = new float[2]; int px = CityMap.cellOf(m.playerSpawn.x), pz = CityMap.cellOf(m.playerSpawn.z);
        Object[][] wunsch = {{"INDUSTRIEPARK STADT", px + 40, pz + 40}, {"GEWERBEGEBIET WESTFELD", 240, 640}, {"TECHNOPARK HOCHWIL", 812, 140}, {"HAFENZONE SÜD", 430, 640}, {"GELÄNDE WEHRAU", 440, 780}};
        for (Object[] g : wunsch) {
            if (!Sites.find(m, CityMap.cellCenter((Integer) g[1]), CityMap.cellCenter((Integer) g[2]), B, B, 1, 130, -1, o)) continue;
            float tief = 1e9f, hoch = -1e9f; for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) { float h = w.groundHeight(o[0] + i * 9, o[1] + j * 9, 0); tief = Math.min(tief, h); hoch = Math.max(hoch, h); }
            if (hoch - tief > .5f) continue; boolean nah = false; for (Platz q : plaetze) if (q.ort.dst2(o[0], q.ort.y, o[1]) < 200 * 200) nah = true; if (nah) continue;
            Sites.belegen(m, o, B, B, false); Platz p = new Platz(); p.name = (String) g[0]; p.ort.set(o[0], 0, o[1]); p.ort.y = Sites.ground(w, o[0], o[1]) - .06f; plaetze.add(p);
            m.pois.add(new CityMap.PointOfInterest("landmark", schoen(p.name), p.ort.x, p.ort.z - B * CityMap.CELL / 2 + 1.5f));
        }
        if (System.getenv("BLOCKCITY_SCENARIO") != null) for (Platz p : plaetze) System.out.println("[CAMPUS] " + p.name + " " + Math.round(p.ort.x) + "," + Math.round(p.ort.z));
    }
    private static String schoen(String s) { StringBuilder b = new StringBuilder(); for (String t : s.split(" ")) b.append(b.length() > 0 ? " " : "").append(t.charAt(0)).append(t.substring(1).toLowerCase(java.util.Locale.ROOT)); return b.toString(); }
    public String name(int i) { return plaetze.size == 0 ? "KEIN PLATZ" : plaetze.get(Math.floorMod(i, plaetze.size)).name; }
    public int anzahl() { return plaetze.size; }
    public Vector3 ort(int i) { return plaetze.get(Math.floorMod(i, plaetze.size)).ort; }

    @Override public void update(GameWorld world, float dt) {
        uhr += dt; if (ruhe > 0) ruhe -= dt; Firma erste = Firma.erste(w);
        for (int i = 0; i < plaetze.size; i++) {
            Platz p = plaetze.get(i); Firma f = erste; for (Firma k : erste.konzern) if (k.da && Math.floorMod(k.platz, plaetze.size) == i) f = k; p.mein = f.da && Math.floorMod(f.platz, plaetze.size) == i; Firma.Fremd g = null; if (!p.mein) for (Firma.Fremd q : erste.fremde) if (Math.floorMod(q.platz, plaetze.size) == i) g = q;
            p.belegt = p.mein || g != null; p.imBau = -1;
            if (p.mein) { p.firma = f.name; p.farbe = Firma.FARBEN[f.farbe % 8]; p.sektor = f.sektor; System.arraycopy(Firma.gelaende(f.stufe), 0, p.bau, 0, p.bau.length); if (f.baut > 0) { p.imBau = f.bauGebaeude(); p.bauT = f.bauFortschritt(); } }
            else if (g != null) { p.firma = g.name; p.farbe = Firma.FARBEN[g.farbe % 8]; p.sektor = g.sektor; System.arraycopy(Firma.gelaende(g.stufe), 0, p.bau, 0, p.bau.length); }
            else { p.firma = ""; java.util.Arrays.fill(p.bau, 0); }
            StringBuilder s = new StringBuilder(p.firma).append(p.farbe).append(p.sektor); for (int b : p.bau) s.append(b); if (!s.toString().equals(p.stand)) { p.stand = s.toString(); boxen(p); p.haus = null; }
            float dx = w.player.pos.x - p.ort.x, dz = w.player.pos.z - p.ort.z, d2 = dx * dx + dz * dz; leute(p, d2 < 90 * 90 && p.belegt, dt, f);
            if (d2 > 40 * 40 || w.player.vehicle != null || w.player.dead || MenuUi.isOpen()) continue;
            if (Math.abs(dx) < 4 && dz < -22 && dz > -31) {
                w.player.claimAction(p.mein ? "FIRMA" : p.belegt ? "EMPFANG" : "BAULAND"); if (!w.controls.actionPressed) continue; w.controls.actionPressed = false;
                if (p.belegt && !p.mein) w.toast(p.firma + ": Bitte einen Besucherausweis tragen. Kaffee gibt es links.", 4); else if (p.mein) { f.waehle(f.nummer); ch.blockcity.activities.PhoneHud.debugOeffne("FIRMA"); } else { for (Firma k : erste.konzern) if (!k.da) { k.waehle(k.nummer); ch.blockcity.activities.PhoneHud.debugOeffne("FIRMA"); break; } }
            } else if (p.mein && ruhe <= 0) for (Statist l : p.leute) if (l.pos.dst2(w.player.pos) < 3.2f) { w.player.claimAction("LOBEN"); if (w.controls.actionPressed) { w.controls.actionPressed = false; ruhe = 20; Sprechblasen.sag(w, l, new String[]{"Merci, Chef!", "Das hört man selten.", "Gibt es dafür auch Geld?", "Ich mache nur meinen Job. Aber gut."}[MathUtils.random(3)], true); AudioSystem.play(w, "tippen", .6f); } break; }
        }
    }
    // ---------------------------------------------------------------- Feste Körper
    private static float hoehe(int b, int s) { return s == 0 ? 0 : switch (b) { case Firma.BUERO -> 2.4f + s * 3.2f; case Firma.WERK -> 6.5f + s * .6f; case Firma.LABOR -> 4 + s * 1.6f; case Firma.LAGER -> 5 + s * .5f; case Firma.KANTINE -> 3.6f + s * .5f; case Firma.KRAFTWERK -> 5 + s * 1.8f; default -> 10 + s * 11; }; }
    private static void f(com.badlogic.gdx.utils.FloatArray n, Platz p, float cx, float cz, float br, float ti, float y0, float y1) { n.addAll(p.ort.x + cx - br / 2, p.ort.y + y0, p.ort.z + cz - ti / 2, p.ort.x + cx + br / 2, p.ort.y + y1, p.ort.z + cz + ti / 2); }
    /** Fest ist genau das, was man sieht, auch die Krone vom Turm, das Sägedach und die Kamine. */
    private void boxen(Platz p) {
        var a = w.city.festeTeile(); if (p.fest.length > 0) for (int i = 0; i + 5 < a.size; i += 6) if (a.get(i) == p.fest[0] && a.get(i + 1) == p.fest[1] && a.get(i + 2) == p.fest[2] && a.get(i + 4) == p.fest[4]) { a.removeRange(i, i + p.fest.length - 1); break; }
        com.badlogic.gdx.utils.FloatArray n = new com.badlogic.gdx.utils.FloatArray(); float x = p.ort.x, y = p.ort.y, z = p.ort.z;
        for (int b = 0; b < Firma.BAUTEN; b++) { int s = p.bau[b]; if (s <= 0) continue; float[] l = LAGE[b]; float cx = l[0], cz = l[1], br = l[2], ti = l[3], h = hoehe(b, s); switch (b) {
            case Firma.WERK -> { f(n, p, cx, cz, br, ti, 0, h); int t = 3 + s / 2 + 1; float bw = br / t; for (int i = 0; i < t; i++) for (int k = 0; k < 4; k++) f(n, p, cx - br / 2 + (i + (k + .5f) / 4) * bw, cz, bw / 4, ti, h - .1f, h + 2.4f * (1 - k / 4f)); for (int i = 0; i < Math.min(4, 1 + s / 2); i++) f(n, p, cx + br / 2 - 3 - i * 3.4f, cz + ti / 2 - 2.4f, 1.7f, 1.7f, h, h + 9 + s); }
            case Firma.LABOR -> { f(n, p, cx, cz, br, ti, 0, h - 1.2f); f(n, p, cx, cz, br * .56f, br * .56f, h - 1.3f, h + .9f); f(n, p, cx, cz, br * .34f, br * .34f, h - 1.3f, h + 2.1f); }
            case Firma.KRAFTWERK -> { f(n, p, cx, cz, 8, 5.4f, 0, h * .6f); f(n, p, cx, cz, 5.4f, 8, 0, h * .6f); f(n, p, cx, cz, 6, 4.2f, h * .3f, h); f(n, p, cx, cz, 4.2f, 6, h * .3f, h); }
            case Firma.HAUPTSITZ -> { float g = stufe(h); f(n, p, cx, cz, br + 1.2f, ti + 1.2f, 0, 4.2f); f(n, p, cx, cz, br + .2f, ti + .2f, 4, g + .1f); f(n, p, cx, cz, br * .8f + .2f, ti * .8f + .2f, g, h); f(n, p, cx, cz, br * .8f + .5f, ti * .8f + .5f, h - .1f, h + 2.4f); f(n, p, cx, cz, .3f, .3f, h + 2, h + 8); }
            default -> f(n, p, cx, cz, br + (b == Firma.KANTINE ? .8f : .2f), ti + (b == Firma.KANTINE ? .8f : .2f), 0, h + .3f);
        } }
        for (int i = 0; i < Math.min(3, (p.bau[Firma.LAGER] + 1) / 2); i++) n.addAll(x - 21.2f + i * 4.8f - 1.05f, y, z + 8.9f, x - 21.2f + i * 4.8f + 1.05f, y + 2.4f, z + 14.1f);
        for (int s = -1; s <= 1; s += 2) n.addAll(x + s * 4.4f - .4f, y, z - 26.4f, x + s * 4.4f + .4f, y + 5, z - 25.6f);
        for (int s = -1; s <= 1; s += 2) { n.addAll(x + (s < 0 ? -26.4f : 4.8f), y, z - 26.1f, x + (s < 0 ? -4.8f : 26.4f), y + 1.6f, z - 25.9f); n.addAll(x + s * 26.3f - .1f, y, z - 26, x + s * 26.3f + .1f, y + 1.6f, z + 26.3f); } n.addAll(x - 26.4f, y, z + 26.2f, x + 26.4f, y + 1.6f, z + 26.4f);
        // Die Laternen gehören der Stadt, darum fallen sie genauso um wie an der Strasse
        ch.blockcity.city.Masten.weg(w.city, x - 28, z - 28, x + 28, z + 28); if (p.belegt) for (float[] q : LATERNEN) ch.blockcity.city.Masten.stelle(w.city, x + q[0], z + q[1]);
        if (ch.blockcity.render.CityRenderer.letzter != null) for (int i = 0; i < 4; i++) ch.blockcity.render.CityRenderer.letzter.neuBauenUm(CityMap.cellOf(x + (i % 2 == 0 ? -24 : 24)), CityMap.cellOf(z + (i < 2 ? -24 : 24)));
        p.fest = p.belegt ? n.toArray() : new float[0]; a.addAll(p.fest); w.city.koerperNeu();
        heraus(p, w.player.pos, .5f); for (var q : w.vehicles) heraus(p, q.pos, q.radius);
    }
    /** Wächst ein Haus dort, wo ich oder ein Auto steht, geht es hinauf aufs Dach statt in die Mauer. */
    private void heraus(Platz p, Vector3 o, float r) { if (Math.abs(o.x - p.ort.x) > 32 || Math.abs(o.z - p.ort.z) > 32) return; float[] a = p.fest; for (int i = 0; i + 5 < a.length; i += 6) if (o.x > a[i] - r * .4f && o.x < a[i + 3] + r * .4f && o.z > a[i + 2] - r * .4f && o.z < a[i + 5] + r * .4f && o.y > a[i + 1] - .5f && o.y < a[i + 4] - .3f) { o.y = a[i + 4] + .05f; i = -6; } }
    /** Ab hier ist der Turm schmaler. */
    private static float stufe(float h) { float y = 4; while (y <= h * .7f) y += 3.2f; return Math.min(y, h); }
    private static final float[][] LATERNEN = {{-5.2f, -20.5f}, {5.2f, -6.6f}, {-9.6f, .8f}, {24.6f, -3.2f}, {-3.6f, 13}, {24.2f, 16.4f}};
    // ---------------------------------------------------------------- Leute
    private void leute(Platz p, boolean ja, float dt, Firma f) {
        if (!ja) { if (p.leute.size > 0) { for (Statist s : p.leute) s.removed = true; p.leute.clear(); } return; }
        if (p.leute.size == 0) {
            float[][] o = {{-3, -19}, {3.6f, -5}, {-7, 10}, {-9, -8}, {12, -10}, {23, -10}}; String[] n = {"Heidi", "Mirko", "Fatime", "Köbi", "Ana", "Joel"}; int[] ha = {0xf0c8a0, 0xd8a078, 0xc89068, 0xf0c8a0, 0x8a5a3c, 0xe8b890};
            for (int i = 0; i < Math.min(6, 2 + p.bau[1] + p.bau[0]); i++) { Statist s = new Statist(w, "arb" + n[i], i % 2 == 0 ? p.farbe : 0xe8a020, 0x34404e, ha[i], i % 2 == 0 ? 0x3a2418 : 0x181414, i % 3 == 0 ? HumanLook.PONY : HumanLook.CAP, i == 3, i == 1, i % 3 == 0, p.ort.x + o[i][0], p.ort.y + .1f, p.ort.z + o[i][1], i * 1.7f, i % 3 == 1 ? Statist.REDET : i % 3 == 2 ? Statist.BEDIENT : Statist.STEHT); s.sagt("Die Maschine zwei quietscht wieder.", "Znüni ist heilig.", "Haben Sie den Helm vergessen?", "Unser " + Firma.PRODUKT[p.sektor][0] + " war damals auch ein Hit.", "Früher war alles aus Holz.", "Feierabend ist, wenn die Sirene geht."); w.npcs.add(s); p.leute.add(s); }
        }
        for (Statist s : p.leute) s.lauf(w, dt);
    }

    // ---------------------------------------------------------------- Bild
    private void bauen(Platz p) {
        Bau b = new Bau().scheiben(GLAS); Lichter l = new Lichter(); Random r = new Random(p.sektor * 31 + 7); int c = p.farbe, dun = Bau.heller(c, .6f), stahl = STAHL;
        if (!p.belegt) { // Bauland mit Tafel
            b.q(0xb8a070, 0, .035f, 0, 54, .05f, 54); for (int i = 0; i < 60; i++) b.brocken(i % 2 == 0 ? 0x8a7a58 : 0xa08c60, r.nextFloat() * 50 - 25, .05f, r.nextFloat() * 46 - 21, .2f + r.nextFloat() * .5f, r);
            for (int s = -1; s <= 1; s += 2) b.q(0x6a4a2c, s * 3, 1.6f, -24, .3f, 3.2f, .3f); b.q(0xf4f0e0, 0, 3.4f, -24, 8.4f, 2.6f, .2f).q(0x2f7a4a, 0, 4.4f, -24.02f, 8.4f, .6f, .2f); ch.blockcity.world.Lichter t = new Lichter(); t.tafel("BAULAND", 0, 2.9f, -24.12f, .24f, 0x204030); ersetze(p, b.haus()); p.lichter.clear(); p.lichter.addAll(t.fertig()); setze(p); return;
        }
        // Platz, Strasse, Parkfelder, Zaun und Tor
        b.q(0x9e9b95, 0, .035f, 0, 54, .05f, 54).q(0x3b3b40, 0, .065f, -13, 7, .03f, 27).q(0x3b3b40, 0, .066f, -2.6f, 50, .03f, 6).q(0x5a9a44, -9, .07f, -7, 5, .05f, 3).q(0x5a9a44, 23, .07f, -8, 5, .05f, 8);
        for (int i = 0; i < 9; i++) b.q(0xf0f0f0, -24 + i * 2.6f, .09f, -23, .12f, .02f, 4.4f); for (int i = 0; i < 6; i++) b.q(0xf4f4f4, 0, .09f, -25 + i * 4, .2f, .02f, 1.8f);
        for (int s = -1; s <= 1; s += 2) { b.q(dun, s * 4.4f, 2.5f, -26, .8f, 5, .8f); for (int i = 0; i < 11; i++) b.q(stahl, s * (5.8f + i * 2), .8f, -26, .12f, 1.6f, .12f); b.q(stahl, s * 15.5f, 1.5f, -26, 21, .08f, .08f).q(stahl, s * 15.5f, .8f, -26, 21, .08f, .08f).q(stahl, s * 26.3f, 1.5f, 0, .08f, .08f, 52).q(stahl, s * 26.3f, .8f, 0, .08f, .08f, 52); for (int i = 0; i < 14; i++) b.q(stahl, s * 26.3f, .8f, -26 + i * 4, .12f, 1.6f, .12f); }
        b.q(stahl, 0, 1.5f, 26.3f, 52, .08f, .08f).q(stahl, 0, .8f, 26.3f, 52, .08f, .08f).q(c, 0, 5.4f, -26, 10.6f, 1.9f, .7f); l.tafel(kurz(p.firma, 12), 0, 4.9f, -26.4f, Math.min(.22f, 9.6f / (kurz(p.firma, 12).length() * 4)), 0xffffff);
        b.q(0xc8c4b8, 5.9f, 1.2f, -22.5f, 2, 2.4f, 2.4f).q(GLAS, 4.88f, 1.6f, -22.5f, .06f, .9f, 1.6f).q(dun, 5.9f, 2.5f, -22.5f, 2.4f, .2f, 2.8f);
        for (int k = 0; k < Firma.BAUTEN; k++) if (p.bau[k] > 0) haus(b, l, p, k, p.bau[k], r);
        zeichen(b, l, p.sektor, c);
        ersetze(p, b.haus()); p.lichter.clear(); p.lichter.addAll(l.fertig()); setze(p); wagen(p);
    }
    private static String kurz(String s, int n) { return s.length() <= n ? s : s.substring(0, Math.max(1, s.indexOf(' ') > 0 ? Math.min(n, s.indexOf(' ')) : n)); }
    private static void ersetze(Platz p, ModelInstance neu) { ch.blockcity.render.CityRenderer.steht(p.bild, neu); p.haus = p.bild = neu; }
    /** Lieferwagen rückwärts an der Rampe: dasselbe Modell wie auf der Strasse, in der Farbe der Firma. */
    private void wagen(Platz p) {
        p.autos.clear(); com.badlogic.gdx.graphics.Color f = new com.badlogic.gdx.graphics.Color((p.farbe << 8) | 255); for (int i = 0; i < Math.min(3, (p.bau[Firma.LAGER] + 1) / 2); i++) { var c = new ch.blockcity.entity.Car(); ch.blockcity.vehicles.VehicleFactory.fuellen(c, w, ch.blockcity.vehicles.VehicleType.get("van"), f); c.pos.set(p.ort.x - 21.2f + i * 4.8f, p.ort.y + .05f, p.ort.z + 11.5f); c.yaw = MathUtils.PI; c.syncInstance(); p.autos.add(c.instance); }
    }
    private void setze(Platz p) { p.haus.transform.setToTranslation(p.ort); for (ModelInstance m : p.lichter) m.transform.setToTranslation(p.ort); }
    private static final int GLAS = 0x3a6a88, SIMS = 0xe9e2d2, SOCKEL = 0x8d877c, STAHL = 0x6a737c, RAHMEN = 0xf0ebdf;
    /** Mauer wie in der Stadt: Wand, Sockel und ein Gesims rundum. */
    private static void mauer(Bau b, int f, float x, float z, float br, float ti, float h) { b.q(f, x, h / 2, z, br, h, ti).q(SOCKEL, x, .28f, z, br + .08f, .56f, ti + .08f).q(SIMS, x, h - .1f, z, br + .5f, .4f, ti + .5f); }
    /** Ein flaches Teil an der Wand. dir: 0 Süden (+z), 1 Norden, 2 Osten (+x), 3 Westen. a läuft der Wand entlang, vor steht es aus der Wand. */
    private static void an(Bau b, int f, int dir, float x, float z, float br, float ti, float a, float y, float breit, float hoch, float vor) { float v = dir % 2 == 0 ? 1 : -1; if (dir < 2) b.q(f, x + a, y, z + v * (ti / 2 + vor / 2 - .02f), breit, hoch, vor + .04f); else b.q(f, x + v * (br / 2 + vor / 2 - .02f), y, z + a, vor + .04f, hoch, breit); }
    /** Eine Reihe Fenster mit Rahmen, Kreuz und Sims, genau wie an den Häusern der Stadt. */
    private static void fenster(Bau b, int dir, float x, float z, float br, float ti, float y, float hoch, int n, float breit) {
        float w = dir < 2 ? br : ti; for (int i = 0; i < n; i++) { float a = -w / 2 + w * (i + .5f) / n; an(b, RAHMEN, dir, x, z, br, ti, a, y, breit + .32f, hoch + .3f, .05f); an(b, GLAS, dir, x, z, br, ti, a, y, breit, hoch, .08f); int k = Math.max(2, Math.round(breit / 1.2f)); for (int q = 1; q < k; q++) an(b, RAHMEN, dir, x, z, br, ti, a - breit / 2 + breit * q / k, y, .07f, hoch, .11f); an(b, SIMS, dir, x, z, br, ti, a, y - hoch / 2 - .12f, breit + .4f, .12f, .22f); }
    }
    /** Rolltor wie an den Hallen im Industriegebiet, mit Lampe darüber. */
    private static void tor(Bau b, int dir, float x, float z, float br, float ti, float a, float breit, float hoch) { an(b, 0x8f979c, dir, x, z, br, ti, a, hoch / 2, breit, hoch, .06f); for (float y = .5f; y < hoch - .2f; y += .55f) an(b, 0x7d858b, dir, x, z, br, ti, a, y, breit - .1f, .08f, .09f); an(b, 0xf0c020, dir, x, z, br, ti, a, hoch + .12f, breit + .3f, .24f, .12f); float v = dir % 2 == 0 ? 1 : -1; if (dir < 2) b.lampe(x + a, hoch + .5f, z + v * (ti / 2 + .2f), 1.6f, .16f, .3f); else b.lampe(x + v * (br / 2 + .2f), hoch + .5f, z + a, .3f, .16f, 1.6f); }
    private void haus(Bau b, Lichter l, Platz p, int k, int s, Random r) {
        float[] g = LAGE[k]; float x = g[0], z = g[1], br = g[2], ti = g[3], h = hoehe(k, s); int c = p.farbe, dun = Bau.heller(c, .6f);
        switch (k) {
            case Firma.BUERO -> {
                mauer(b, 0xd9c8a8, x, z, br, ti, h);
                for (int e = 0; 2.2f + e * 3.2f < h - .7f; e++) for (int d = 0; d < 4; d++) if (e > 0 || d != 1) fenster(b, d, x, z, br, ti, 2 + e * 3.2f, 1.6f, d < 2 ? 4 : 3, 1.9f);
                for (int q = -1; q <= 1; q += 2) { an(b, RAHMEN, 1, x, z, br, ti, q * 4.4f, 1.65f, 4.4f, 2.4f, .05f); an(b, GLAS, 1, x, z, br, ti, q * 4.4f, 1.65f, 4.1f, 2.1f, .08f); for (int i = -1; i <= 1; i++) an(b, RAHMEN, 1, x, z, br, ti, q * 4.4f + i * 1.02f, 1.65f, .08f, 2.1f, .11f); }
                an(b, RAHMEN, 1, x, z, br, ti, 0, 1.3f, 2.6f, 2.6f, .06f); an(b, GLAS, 1, x, z, br, ti, 0, 1.25f, 2.3f, 2.4f, .1f); an(b, RAHMEN, 1, x, z, br, ti, 0, 1.25f, .08f, 2.4f, .13f); b.q(c, x, 2.95f, z - ti / 2 - .85f, br - .6f, .2f, 1.7f).q(Bau.heller(c, .8f), x, 2.8f, z - ti / 2 - 1.66f, br - .6f, .3f, .1f); for (int i = -2; i <= 2; i++) b.lampe(x + i * 2.6f, 2.82f, z - ti / 2 - .8f, .5f, .08f, .5f);
                b.q(0xb3b8bd, x - 3, h + .7f, z, 2.4f, 1.4f, 2.4f).q(0xb3b8bd, x + 3, h + .5f, z + 2, 2.4f, 1, 2.4f);
            }
            case Firma.WERK -> {
                mauer(b, 0xb0a89c, x, z, br, ti, h); b.q(c, x, h - .75f, z, br + .1f, .5f, ti + .1f); int n = 3 + s / 2 + 1; float bw = br / n;
                for (int i = 0; i < n; i++) { float q = x - br / 2 + i * bw; b.farbe(0x8a9298).viereck(q + bw, h, z + ti / 2, q + bw, h, z - ti / 2, q, h + 2.4f, z - ti / 2, q, h + 2.4f, z + ti / 2); b.farbe(0xb0a89c).dreieck(q, h, z - ti / 2, q, h + 2.4f, z - ti / 2, q + bw, h, z - ti / 2).dreieck(q + bw, h, z + ti / 2, q, h + 2.4f, z + ti / 2, q, h, z + ti / 2).q(0xb0a89c, q, h + 1.2f, z, .12f, 2.4f, ti); for (int e = 0; e < 5; e++) b.q(GLAS, q - .06f, h + 1.25f, z - ti / 2 + ti * (e + .5f) / 5, .08f, 1.6f, ti / 5 - .3f); }
                for (int i = 0; i < 3; i++) tor(b, 1, x, z, br, ti, -br / 2 + 5 + i * 8.4f, 4.6f, 4.2f); for (int d = 0; d < 4; d++) if (d != 1) fenster(b, d, x, z, br, ti, h - 2.3f, 1.4f, d < 2 ? 5 : 3, 3.2f);
                for (int i = 0; i < Math.min(4, 1 + s / 2); i++) { float q = x + br / 2 - 3 - i * 3.4f; b.rohr(0x9e4d40, q, h, z + ti / 2 - 2.4f, .9f, h + 9 + s, .65f, 12).rohr(0xe6e6e6, q, h + 7 + s, z + ti / 2 - 2.4f, .74f, h + 8 + s, .72f, 12); }
            }
            case Firma.LABOR -> {
                float o = h - 1.2f; mauer(b, 0xe8ecee, x, z, br, ti, o); for (float y = 1.9f; y + .9f < o; y += 3.2f) for (int d = 0; d < 4; d++) { if (d == 1 && y < 2) for (int q = -1; q <= 1; q += 2) { an(b, RAHMEN, 1, x, z, br, ti, q * 4, y, 4.2f, 1.9f, .05f); an(b, GLAS, 1, x, z, br, ti, q * 4, y, 3.9f, 1.6f, .08f); for (int i = -1; i <= 1; i++) an(b, RAHMEN, 1, x, z, br, ti, q * 4 + i, y, .07f, 1.6f, .11f); } else fenster(b, d, x, z, br, ti, y, 1.6f, 3, 3.7f); }
                b.kugel((a, q, d) -> (int) (Math.atan2(a, d) * 4 + 20) % 2 == 0 ? 0xb8d4dc : 0x8cb8c8, x, h - 1.3f, z, br * .36f, .8f, 14, 8, 0); an(b, RAHMEN, 1, x, z, br, ti, 0, 1.3f, 2.6f, 2.6f, .06f); an(b, GLAS, 1, x, z, br, ti, 0, 1.25f, 2.3f, 2.4f, .1f); an(b, RAHMEN, 1, x, z, br, ti, 0, 1.25f, .08f, 2.4f, .13f); l.q(0x40c8ff, x, 2.78f, z - ti / 2 - .12f, 2.6f, .14f, .1f); for (int i = 0; i < s; i++) b.rohr(0xb3b8bd, x - br / 2 + 1 + i * 1.5f, h - 1.2f, z + ti / 2 - 1, .3f, h + 1.4f, .3f, 8);
            }
            case Firma.LAGER -> {
                mauer(b, 0xa8a49c, x, z, br, ti, h); b.q(c, x, h - .75f, z, br + .1f, .5f, ti + .1f); for (int d = 0; d < 4; d++) if (d != 1) fenster(b, d, x, z, br, ti, h - 2.2f, 1.2f, d < 2 ? 4 : 2, 2.8f);
                float v0 = z - ti / 2; for (int i = 0; i < 4; i++) { tor(b, 1, x, z, br, ti, -7.2f + i * 4.8f, 3.2f, 3.2f); b.q(0x20242a, x - 7.2f + i * 4.8f, .4f, v0 - .25f, 3.4f, .7f, .5f).q(0xf4f4f4, x - 8.95f + i * 4.8f, .08f, v0 - 3.4f, .14f, .02f, 6).q(0xf4f4f4, x - 5.45f + i * 4.8f, .08f, v0 - 3.4f, .14f, .02f, 6); }
                for (int i = 0; i < 5 + s * 2; i++) b.q(i % 3 == 0 ? 0xb08850 : i % 3 == 1 ? 0x9a7440 : 0x4a80a8, x + br / 2 + 1.4f + i % 3 * 1.3f, .6f + i / 6 * 1.1f, z - 3 + i / 3 % 3 * 1.6f, 1.1f, 1.05f, 1.1f);
            }
            case Firma.KANTINE -> {
                mauer(b, 0xd8b890, x, z, br, ti, h); b.q(0xb84a30, x, h + .2f, z, br + .8f, .4f, ti + .8f); for (int d = 0; d < 4; d++) fenster(b, d, x, z, br, ti, 1.8f, 1.7f, d < 2 ? 3 : 2, 2.6f); for (int i = -2; i <= 2; i++) b.lampe(x + i * 2.2f, h - .55f, z + ti / 2 + .3f, .3f, .3f, .3f);
                for (int i = 0; i < 2 + s / 2; i++) { float q = x - 3.6f + i * 3.4f, d = z + ti / 2 + 2.3f; b.rohr(0xd8dce0, q, .06f, d, .6f, .8f, .6f, 8); ch.blockcity.city.Moebel.baue(b, ch.blockcity.city.Mobiliar.SCHIRM, i, q, 0, d, 0); }
            }
            case Firma.KRAFTWERK -> {
                b.rohr(0xc8c4bc, x, 0, z, 4.2f, h * .6f, 2.9f, 18).rohr(0xd4d0c8, x, h * .6f, z, 2.9f, h, 3.4f, 18).rohr(0xc03028, x, h * .84f, z, 3.2f, h * .92f, 3.33f, 18); l.q(0x60ff90, x, 1.6f, z - 4.3f, 1.4f, .3f, .1f);
                for (int i = 0; i < s; i++) { b.farbe(0x24406a).viereck(-4.2f + i * 4.5f, .5f, 17.2f, -.5f + i * 4.5f, .5f, 17.2f, -.5f + i * 4.5f, 2.1f, 19.6f, -4.2f + i * 4.5f, 2.1f, 19.6f); b.farbe(0x505860).viereck(-.5f + i * 4.5f, .5f, 17.22f, -4.2f + i * 4.5f, .5f, 17.22f, -4.2f + i * 4.5f, 2.1f, 19.62f, -.5f + i * 4.5f, 2.1f, 19.62f); }
            }
            default -> { // Turm mit Namen, gebaut wie die Hochhäuser der Innenstadt
                int stein = 0x7d8794; float bb = br + 1.2f, bt = ti + 1.2f; mauer(b, 0x5c6066, x, z, bb, bt, 4.2f); for (int d = 0; d < 4; d++) for (int i = 0; i < 4; i++) { float wb = (d < 2 ? bb : bt) / 4, a = (i - 1.5f) * wb; an(b, GLAS, d, x, z, bb, bt, a, 1.95f, wb - .5f, 2.8f, .08f); an(b, 0x3a4048, d, x, z, bb, bt, a, 1.95f, .08f, 2.8f, .12f); }
                float st = stufe(h); for (float y = 4.2f; y < h - .1f; ) { boolean oben = y >= st - .3f; float q = oben ? .8f : 1, e = Math.min(3.2f, (oben ? h : st) - y); if (e < .5f) { b.q(stein, x, y + e / 2, z, br * q, e, ti * q); y += e; continue; } b.q(stein, x, y + e / 2, z, br * q, e, ti * q).q(0xb8bcc2, x, y + .16f, z, br * q + .2f, .32f, ti * q + .2f); if (e > 2) for (int d = 0; d < 4; d++) { float bw = (d < 2 ? br : ti) * q; for (int i = 0; i < 3; i++) an(b, GLAS, d, x, z, br * q, ti * q, (i - 1) * bw / 3.2f, y + 1.55f, bw / 3.2f - .16f, 1.7f, .07f); } y += e; }
                b.q(0xb8bcc2, x, st, z, br + .4f, .4f, ti + .4f).q(c, x, h + 1.2f, z, br * .8f + .4f, 2.4f, ti * .8f + .4f).q(SIMS, x, h + 2.42f, z, br * .8f + .7f, .24f, ti * .8f + .7f).q(STAHL, x, h + 5, z, .2f, 6, .2f); String n = kurz(p.firma, 9); float gr = Math.min(.36f, 8.6f / (n.length() * 4)); l.tafel(n, x, h + .3f, z - ti * .4f - .3f, gr, 0xffffff); l.q(0xff3030, x, h + 8, z, .4f, .4f, .4f);
                b.q(c, x, 3.3f, z - bt / 2 - .9f, 5, .22f, 1.8f); b.lampe(x - 1.4f, 3.16f, z - bt / 2 - .9f, .6f, .08f, .6f).lampe(x + 1.4f, 3.16f, z - bt / 2 - .9f, .6f, .08f, .6f);
            }
        }
    }
    /** Ein Wahrzeichen pro Branche neben der Strasse. */
    private static void zeichen(Bau b, Lichter l, int s, int c) {
        float x = 12, z = -9; b.rohr(0xb8bcc2, x, .05f, z, 2.6f, .5f, 2.4f, 20);
        switch (s) {
            case Markt.CHIPS -> { b.q(0x1c2a24, x, 2.6f, z, 3.4f, 3.4f, .4f).q(0x30363c, x, 2.6f, z - .1f, 1.8f, 1.8f, .4f); for (int i = 0; i < 6; i++) for (int q = -1; q <= 1; q += 2) b.q(0xd8b040, x - 1.4f + i * .56f, 2.6f + q * 1.85f, z, .22f, .4f, .16f).q(0xd8b040, x + q * 1.85f, 1.2f + i * .56f, z, .4f, .22f, .16f); l.q(0x40ff90, x, 2.6f, z - .33f, .8f, .8f, .06f); }
            case Markt.RUESTUNG -> { b.q(0x5a6a44, x, 1.4f, z, 2.4f, .8f, 4).q(0x4a5a38, x, 2.2f, z + .2f, 1.7f, .8f, 2).q(0x3a4830, x, 2.3f, z - 2, .28f, .28f, 3); for (int q = -1; q <= 1; q += 2) b.q(0x2a2e26, x + q * 1.3f, 1, z, .6f, .8f, 4.4f); }
            case Markt.AUTOS -> { b.q(c, x, 1.4f, z, 1.9f, .6f, 4.2f).q(c, x, 1.95f, z + .3f, 1.6f, .6f, 2).q(0x24384a, x, 1.98f, z + .3f, 1.64f, .4f, 1.7f); for (int q = 0; q < 4; q++) b.q(0x181a1c, x + (q % 2 * 2 - 1) * .95f, 1, z + (q / 2 * 2 - 1) * 1.3f, .3f, .75f, .75f); l.q(0xfff0c0, x - .6f, 1.4f, z - 2.12f, .4f, .2f, .06f).q(0xfff0c0, x + .6f, 1.4f, z - 2.12f, .4f, .2f, .06f); }
            case Markt.UHREN -> { b.q(0x50585f, x, 1.6f, z, .5f, 2.6f, .5f); for (int i = 0; i < 24; i++) { float a = i * MathUtils.PI2 / 24; b.q(0xd8b040, x + MathUtils.sin(a) * 1.9f, 4.4f + MathUtils.cos(a) * 1.9f, z, .55f, .55f, .5f); if (i % 2 == 0) b.q(0x20242a, x + MathUtils.sin(a) * 1.4f, 4.4f + MathUtils.cos(a) * 1.4f, z - .22f, .14f, .14f, .05f); } b.rohr(0xf4f2ea, x, 4.4f, z, .01f, 4.41f, .01f, 6).q(0xf4f2ea, x, 4.4f, z, 2.6f, 2.6f, .3f).q(0x20242a, x, 4.9f, z - .2f, .14f, 1.1f, .06f).q(0x20242a, x + .35f, 4.4f, z - .2f, .8f, .14f, .06f); }
            case Markt.PHARMA -> { b.rohr(0xf4f4f0, x, .9f, z, .9f, 2.6f, .9f, 16).rohr(c, x, 2.6f, z, .9f, 4.4f, .9f, 16).kugel((a, q, d) -> 0xf4f4f0, x, .9f, z, .9f, .9f, 14, 8, -2).kugel((a, q, d) -> c, x, 4.4f, z, .9f, .9f, 14, 8, -2); }
            case Markt.ESSEN -> { b.rohr(0xf0c040, x, .5f, z, 2, 2.1f, 2, 24).rohr(0xe0a828, x, 2.1f, z, 2, 2.2f, 1.9f, 24).q(0x5a3a18, x + .9f, 1.3f, z - 1.75f, .5f, .5f, .3f).q(0x5a3a18, x - .4f, 1.6f, z - 1.95f, .4f, .4f, .2f).q(0x4a2814, x, 3, z, 2.2f, 1.4f, .5f); for (int i = 0; i < 6; i++) b.q(0x6e4024, x - .7f + i % 3 * .7f, 2.7f + i / 3 * .6f, z - .3f, .56f, .48f, .1f); }
            case Markt.SOFTWARE -> { b.q(0x20262e, x, 2.6f, z, 4.2f, 2.8f, .3f).q(0x50585f, x, 1, z, .5f, .8f, .5f); for (int i = 0; i < 7; i++) l.q(new int[]{0x40ff90, 0x40c0ff, 0xffb040}[i % 3], x - 1.4f + (i * 3 % 5) * .1f, 3.6f - i * .32f, z - .18f, 1 + (i * 7 % 4) * .4f, .14f, .05f); }
            case Markt.ENERGIE -> { b.farbe(0xf4c020); for (int i = 0; i < 5; i++) b.q(0xf4c020, x + new float[]{.5f, .1f, -.3f, .3f, -.1f}[i], 5 - i * .85f, z, i == 2 ? 1.7f : .8f, .9f, .5f); l.q(0xfff0a0, x, 3.3f, z - .3f, .5f, 3.2f, .06f); }
            case Markt.RAUMFAHRT -> { b.rohr(0xf4f4f0, x, 1, z, .9f, 6.4f, .9f, 14).rohr(c, x, 6.4f, z, .9f, 8.6f, 0, 14).rohr(0x30363e, x, .5f, z, .8f, 1, .5f, 12).q(0x24384a, x, 5.3f, z - .88f, .5f, .5f, .1f); for (int i = 0; i < 4; i++) { float a = i * MathUtils.HALF_PI + .78f; b.q(c, x + MathUtils.sin(a) * 1.2f, 1.5f, z + MathUtils.cos(a) * 1.2f, .7f, 1.7f, .7f); } }
            default -> { b.q(0xf0b020, x, 4, z, .5f, 7.4f, .5f).q(0xf0b020, x + 1.6f, 7.8f, z, 6.4f, .4f, .4f).q(0x50585f, x - 1.4f, 7.3f, z, .9f, .9f, .9f).q(0x30363c, x + 3.8f, 6, z, .06f, 3.4f, .06f).q(0xb87058, x + 3.8f, 4, z, 1.2f, .8f, .8f); }
        }
    }

    @Override public void render3d(GameWorld world, RenderContext ctx) {
        for (Platz p : plaetze) {
            float d2 = ctx.cam.position.dst2(p.ort.x, ctx.cam.position.y, p.ort.z), weit = ctx.viewDistance + 40; if (d2 > weit * weit) continue;
            v.set(p.ort.x, p.ort.y + 12, p.ort.z); if (!ctx.cam.frustum.sphereInFrustum(v, 62)) continue;
            if (p.haus == null) bauen(p); ctx.batch.render(p.haus, ctx.env); if (d2 < 260 * 260) for (ModelInstance m : p.lichter) ctx.batch.render(m, ctx.env); if (d2 < 160 * 160) for (ModelInstance m : p.autos) ctx.batch.render(m, ctx.env);
            if (!p.belegt) continue;
            if (rauch == null) { Bau b = new Bau(); rauch = new ModelInstance(b.q(0xe4e6e8, 0, 0, 0, 1, 1, 1).modell(Bau.matt())); b.q(0xf0b020, 0, .5f, 0, .16f, 1, .16f); gerippe = new ModelInstance(b.modell(Bau.matt())); }
            if (p.bau[1] > 0 && d2 < 200 * 200) { float[] g = LAGE[1]; float h = hoehe(1, p.bau[1]) + 9 + p.bau[1]; for (int q = 0; q < Math.min(4, 1 + p.bau[1] / 2); q++) for (int i = 0; i < 4; i++) { float t = (uhr * .16f + i / 4f + q * .13f) % 1, s = .8f + t * 2.2f; rauch.transform.setToTranslation(p.ort.x + g[0] + g[2] / 2 - 3 - q * 3.4f + t * 5, p.ort.y + h + t * 7, p.ort.z + g[1] + g[3] / 2 - 2.4f + MathUtils.sin(t * 5 + i) * .8f).rotate(Vector3.Y, t * 90 + i * 40).scale(s * (1 - t * .3f), s, s * (1 - t * .3f)); ctx.batch.render(rauch, ctx.env); } }
            if (p.imBau >= 0) baustelle(p, ctx);
        }
    }
    /** Gerüst und Kran, die mit dem Baufortschritt wachsen. */
    private void baustelle(Platz p, RenderContext ctx) {
        float[] g = LAGE[p.imBau]; float h = Math.max(4, hoehe(p.imBau, p.bau[p.imBau] + 1)), jetzt = h * (.15f + .85f * p.bauT), x = p.ort.x + g[0], z = p.ort.z + g[1], y = p.ort.y;
        for (int i = 0; i <= 5; i++) for (int s = -1; s <= 1; s += 2) { gerippe.transform.setToTranslation(x - g[2] / 2 - .6f + i * (g[2] + 1.2f) / 5, y, z + s * (g[3] / 2 + .6f)).scale(1, jetzt, 1); ctx.batch.render(gerippe, ctx.env); }
        for (float e = 1.8f; e < jetzt; e += 2.2f) for (int s = -1; s <= 1; s += 2) { gerippe.transform.setToTranslation(x - g[2] / 2 - .6f, y + e, z + s * (g[3] / 2 + .6f)).rotate(Vector3.Z, -90).scale(1, g[2] + 1.2f, 1); ctx.batch.render(gerippe, ctx.env); }
        float kx = x + g[2] / 2 + 2, kh = h + 9, a = uhr * 14 % 360; gerippe.transform.setToTranslation(kx, y, z).scale(4, kh, 4); ctx.batch.render(gerippe, ctx.env); gerippe.transform.setToTranslation(kx, y + kh, z).rotate(Vector3.Y, a).translate(5, 0, 0).rotate(Vector3.Z, 90).scale(3, 19, 3); ctx.batch.render(gerippe, ctx.env);
        gerippe.transform.setToTranslation(kx, y + kh, z).rotate(Vector3.Y, a).translate(-11, -5 - 2 * MathUtils.sin(uhr), 0).scale(.4f, 5 + 2 * MathUtils.sin(uhr), .4f); ctx.batch.render(gerippe, ctx.env); rauch.transform.setToTranslation(kx, y + kh, z).rotate(Vector3.Y, a).translate(-11, -5.4f - 2 * MathUtils.sin(uhr), 0).scale(1.4f, .7f, 1.4f); ctx.batch.render(rauch, ctx.env);
        if (MathUtils.random() < .02f) AudioSystem.playAt("treffer_blech", v.set(x, y + 2, z), .35f, .8f);
    }
}
