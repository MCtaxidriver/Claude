package ch.blockcity.politik;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.Markt;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.firma.Firma;
import ch.blockcity.npc.Sprechblasen;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.weltraum.Bau;
import ch.blockcity.world.Lichter;
import ch.blockcity.world.Skybar;
import ch.blockcity.world.Statist;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Der WELTAPERO, das Gipfeltreffen auf dem Bürgliberg im Südwesten: Kongresssaal, Grandhotel, Terrasse, Helipad, Standseilbahn und eine Fahrstrasse. */
public final class Weltapero implements GameSystem {
    /** Mitte des Plateaus in Zellen und Höhe. {@link ch.blockcity.city.Gelaende} schneidet es in den Hügel. */
    public static final int CX = 91, CZ = 648, HX = 9, HZ = 8; public static final float HOCH = 38;
    /** Fahrstrasse vom Tal in Zellen, x und z abwechselnd. */
    public static final float[] WEG = {65, 665.5f, 72, 661, 78, 655.5f, 83.5f, 649.5f};
    private static final float BX = 74.5f * 8, BZ = 676.5f * 8, FAHRT = 24, NX = -5, NZ = 8;
    private static final Color GOLD = new Color(1, .85f, .3f, 1), ROT = new Color(1, .5f, .4f, 1), BLAU = new Color(.6f, .85f, 1, 1);
    private final GameWorld w; public final float x = CX * 8, z = CZ * 8; private float y, by; private boolean da;
    private final Array<ModelInstance> bild = new Array<>(), licht = new Array<>(); private ModelInstance glas, wagen, schiene, kugel;
    private final Array<Statist> leute = new Array<>(); private Statist wache, kellnerin; private CityMap.PointOfInterest poi;
    /** Ausweis bis zu diesem Monat, Hausverbot in Sekunden, Blitz nach einem Foto. */
    public int ausweis = -1; private float verbot, uhr, fahrt = -1, lage, ruhe, redeT = 6; float blitz; private boolean hinauf; private int rede;
    private final Vector3 v = new Vector3();

    public static Weltapero get(GameWorld w) { return w.system(Weltapero.class); }
    public Weltapero(GameWorld w) { this.w = w; }
    public CityMap.PointOfInterest poi() { return poi; }
    public boolean faehrt() { return fahrt >= 0; }
    /** Plätze für Aufträge: 0 Talstation, 1 vor dem Saal, 2 Bühne, 3 Terrasse, 4 Helipad, 5 Hotel, 6 Technikraum hinter der Bühne, 7 Parkplatz. */
    public Vector3 platz(int i) { float[][] o = {{0, 0}, {0, 12}, {4, 39}, {44, -18}, {0, -46}, {50, 9}, {16, 40}, {-48, -8}}; return i == 0 ? new Vector3(BX + 3, by, BZ) : new Vector3(x + o[i][0], y + (i == 2 ? 1 : 0), z + o[i][1]); }
    public boolean oben(Vector3 p) { return da && Math.abs(p.x - x) < 76 && Math.abs(p.z - z) < 70 && p.y > y - 6; }

    /** Erst wenn das Gelände steht. */
    public void aufstellen() {
        CityMap m = w.city; y = m.boden(x, z) + .02f; by = m.boden(BX, BZ); da = y > HOCH - 2; if (!da) return;
        for (int j = CZ - HZ; j < CZ + HZ; j++) for (int i = CX - HX; i < CX + HX; i++) if (m.tile(i, j) == CityMap.TREE) m.tiles[CityMap.idx(i, j)] = CityMap.GRASS;
        for (float t = 0; t <= 1.001f; t += .01f) { weg(t, v); for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) { int k = CityMap.idx(CityMap.cellOf(v.x) + i, CityMap.cellOf(v.z) + j); if (m.tiles[k] == CityMap.TREE) m.tiles[k] = CityMap.GRASS; } spur(t, v); for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) { int k = CityMap.idx(CityMap.cellOf(v.x) + i, CityMap.cellOf(v.z) + j); if (m.tiles[k] == CityMap.TREE) m.tiles[k] = CityMap.GRASS; } }
        // Saal: Wände, Dach, Bühne, Stühle
        f(-24, 16, -23.4f, 44, 0, 9); f(23.4f, 16, 24, 44, 0, 9); f(-24, 43.4f, 24, 44, 0, 9); f(-24, 16, -4, 16.5f, 0, 9); f(4, 16, 24, 16.5f, 0, 9); f(-4, 16, 4, 16.5f, 4.6f, 9); f(-24.6f, 15, 24.6f, 44.6f, 9, 9.6f);
        f(-12, 36, 12, 43.4f, 0, 1); for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++) f(s * 13.2f - .9f, 38 + i * .7f, s * 13.2f + .9f, 41, i * .33f, (i + 1) * .33f); f(-.7f, 36.8f, .7f, 37.4f, 1, 2.1f);
        f(-22, 21, -20, 34, 0, 1);
        // Hotel, Helipadhaus, Bergstation, Ausweispult, Bar
        f(39, 14, 66, 46, 0, 21); f(-68, 45, -56, 47, 0, 4); f(-68, 45, -67, 57, 0, 4); f(-69, 44, -55, 58, 4, 4.4f); f(-9.5f, 9, -6.5f, 10, 0, 1.1f); f(44, -30, 54, -28.8f, 0, 1.1f);
        for (int i = 0; i < 4; i++) f(34.4f + i * 5.2f, -10.4f + i % 2 * 5, 36 + i * 5.2f, -8.8f + i % 2 * 5, 0, .8f); m.koerperNeu();
        poi = new CityMap.PointOfInterest("landmark", "Gipfeltreffen Weltapero", BX + 3, BZ + 1); poi.pos.y = by; m.pois.add(poi);
        if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[APERO] " + Math.round(x) + "," + Math.round(z) + " y=" + y + " Tal " + by);
    }
    private void f(float x0, float z0, float x1, float z1, float u, float o) { w.city.fest(x + x0, y + u, z + z0, x + x1, y + o, z + z1); }
    private Vector3 spur(float t, Vector3 o) { float ex = x - 61, ez = z + 58; o.set(BX + (ex - BX) * t, 0, BZ + (ez - BZ) * t); o.y = Math.max(w.city.boden(o.x, o.z), by + (y - by) * t * .2f) + .35f; return o; }
    private Vector3 weg(float t, Vector3 o) { float q = t * (WEG.length / 2 - 1); int i = Math.min(WEG.length / 2 - 2, (int) q); q -= i; o.set((WEG[i * 2] + (WEG[i * 2 + 2] - WEG[i * 2]) * q) * 8, 0, (WEG[i * 2 + 1] + (WEG[i * 2 + 3] - WEG[i * 2 + 1]) * q) * 8); o.y = w.city.boden(o.x, o.z); return o; }

    public boolean ausweis() { return ausweis >= Markt.get(w).monat || Politik.get(w).amt >= 2; }
    private boolean tippe(String k) { w.player.claimAction(k); if (!w.controls.actionPressed) return false; w.controls.actionPressed = false; return true; }

    @Override public void update(GameWorld world, float dt) {
        if (!da) return; uhr += dt; if (ruhe > 0) ruhe -= dt; if (verbot > 0) verbot -= dt; if (blitz > 0) blitz -= dt * 2;
        var p = w.player; float dx = p.pos.x - x, dz = p.pos.z - z; boolean nah = dx * dx + dz * dz < 125 * 125 && p.pos.y > y - 25; belebe(nah); if (nah) { for (Statist s : leute) s.lauf(w, dt); reden(dt); if (dx > 26 && dz < 0 && oben(p.pos)) AudioSystem.ortsmusik(4); }
        if (fahrt >= 0) { bahn(dt); return; }
        if (p.dead || p.vehicle != null || MenuUi.isOpen()) return;
        if (Math.abs(p.pos.x - BX - 3) < 4.5f && Math.abs(p.pos.z - BZ) < 5 && Math.abs(p.pos.y - by) < 4) { if (tippe("BERGBAHN CHF 8")) { if (verbot > 0) w.toast("Hausverbot. Noch " + Math.round(verbot) + " Sekunden schmollen, dann geht es wieder.", 4, ROT); else if (w.spendMoney(8, "Bergbahn")) losfahren(true); } return; }
        if (!oben(p.pos)) return;
        if (Math.abs(dx + 61) < 5 && dz > 47.5f && dz < 57.5f) { if (tippe("TALFAHRT")) losfahren(false); return; }
        if (Math.abs(dx + 8) < 3.4f && dz > 6 && dz < 10.4f) { if (tippe("AUSWEIS")) empfang(); return; }
        boolean drin = Math.abs(dx) < 23.6f && dz > 16.6f && dz < 43.6f && p.pos.y < y + 8;
        if (drin && !ausweis() && ch.blockcity.missions.MissionSystem.get(w).active == null) { p.pos.set(x, y, z + 11); p.vel.setZero(); w.toast("Wachchef Ruedi: Ohne Ausweis kein Saal. Der Schalter ist gleich hier links.", 4, ROT); AudioSystem.play(w, "klack", .8f); return; }
        if (drin && Math.abs(dx) < 2.4f && dz > 37.4f && dz < 40 && p.pos.y > y + .8f) { if (tippe("REDE HALTEN")) rednerpult(); return; }
        if (Math.abs(dx - 49) < 6 && dz > -28.8f && dz < -25.6f) { if (tippe("BUFFET")) buffet(); return; }
        for (Gaeste.Gast g : Gaeste.ALLE) if (g.figur != null && g.figur.pos.dst2(p.pos) < 6.6f) { if (tippe("REDEN")) Gaeste.fenster(w, g); return; }
    }

    // ---------------------------------------------------------------- Empfang, Buffet, Rede
    private void empfang() {
        MenuPanel m = new MenuPanel("Empfang Weltapero"); Markt k = Markt.get(w); Firma f = Firma.get(w);
        m.text = ausweis() ? "Dein Ausweis hängt schief, aber er gilt." : "Fräulein Badge: Ohne Ausweis kommen Sie nur bis zu den Brötchen. Welche Sorte Mensch sind Sie?";
        if (!ausweis()) {
            MenuPanel.Item i = m.add("Teilnehmer", MenuUi.chf(5000), q -> { if (w.spendMoney(5000, "Ausweis")) gib(12, "Teilnehmer"); MenuUi.close(); }); i.sub = "12 Monate, mit Mäppchen und Kugelschreiber"; MenuUi.priceTag(i, w.money, 5000);
            if (f.da && f.wert() > 2000000) m.add("Wirtschaftskapitän", "GRATIS", q -> { gib(24, f.name); MenuUi.close(); }).sub = "Für Firmen ab 2 Millionen Wert";
            m.add("Aushilfe im Service", "GRATIS", q -> { MenuUi.close(); if (MathUtils.random() < .7f) gib(1, "Service"); else { w.toast("Fräulein Badge: Mit diesen Schuhen? Nein. Versuchen Sie es gleich nochmals.", 4, ROT); } }).sub = "1 Monat. Klappt meistens";
        }
        m.add("Wer ist alles da?", null, q -> { MenuUi.close(); StringBuilder b = new StringBuilder(); for (Gaeste.Gast g : Gaeste.ALLE) if (!g.gekannt) b.append(b.length() > 0 ? ", " : "").append(g.name); w.toast(b.length() == 0 ? "Du kennst schon alle." : "Noch nicht begrüsst: " + b, 7, BLAU); }); m.add("Gehen", null, q -> MenuUi.close()); MenuUi.open(m);
    }
    public void gib(int monate, String als) { ausweis = Markt.get(w).monat + monate; w.toast("Ausweis bekommen: " + Politik.klein(als) + ". Gilt " + monate + (monate == 1 ? " Monat" : " Monate"), 4, GOLD); AudioSystem.play(w, "pickup", 1); }
    private void buffet() {
        MenuPanel m = new MenuPanel("Buffet der Welt"); m.text = "Kellner Beat: Alles gratis, das zahlen die Steuern. Nehmen Sie ruhig, es wird sonst nur besprochen.";
        m.add("Schinkengipfeli", "GRATIS", q -> { MenuUi.close(); w.player.health = Math.min(w.player.maxHealth, w.player.health + w.player.maxHealth / 3); AudioSystem.play(w, "essen", 1); w.toast("Ein Gipfeli am Gipfel. Der Witz ist im Preis inbegriffen.", 4, GOLD); });
        m.add("Neutrales Mineral", "GRATIS", q -> { MenuUi.close(); w.player.health = w.player.maxHealth; w.toast("Weder still noch laut.", 3, GOLD); });
        m.add("Lauschen", null, q -> { MenuUi.close(); if (MathUtils.random() < .5f) { Markt.Meldung t = Markt.get(w).tipp(); w.toast("Aufgeschnappt: " + ch.blockcity.economy.Boerse.FIRMA[t.firma] + " wird bald " + (t.staerke > 0 ? "steigen" : "fallen") + ". Handeln damit wäre verboten.", 6, GOLD); } else w.toast(new String[]{"Aufgeschnappt: Der Fahrer will früher heim.", "Aufgeschnappt: Es gibt noch Lachs.", "Aufgeschnappt: Niemand weiss, wer zahlt."}[MathUtils.random(2)], 4, BLAU); }).sub = "Manchmal fällt ein Börsentipp"; MenuUi.open(m);
    }
    private void rednerpult() {
        if (ruhe > 0) { w.toast("Der Saal braucht eine Pause von dir.", 3, ROT); return; } MenuPanel m = new MenuPanel("Rednerpult"); m.text = "Vierhundert Kameras. Ein Glas Wasser. Alle schauen auf ihr Handy. Worüber sprichst du?";
        String[][] t = {{"Mehr Käse für die Welt", "5"}, {"Raketen für alle", "8"}, {"Schluss mit Apps", "-6"}, {"Bauen, bauen, bauen", "9"}, {"Uhren sind Kunst", "3"}, {"Weniger Autos", "-2"}};
        for (String[] s : t) { int k = Math.abs(Integer.parseInt(s[1])); boolean gut = s[1].charAt(0) != '-'; m.add(s[0], null, q -> { MenuUi.close(); ruhe = 120; boolean an = MathUtils.random() < .5f + Politik.get(w).einfluss() * .5f; if (an) { Markt.get(w).ereignis("REDE AM GIPFEL: " + s[0].toUpperCase(java.util.Locale.ROOT), k, gut ? .8f : -.7f); Politik.get(w).beliebter(5); Firma.get(w).ruf = Math.min(100, Firma.get(w).ruf + 4); w.toast("Applaus! Sogar die Dolmetscher weinen.", 5, GOLD); } else { Politik.get(w).beliebter(-2); w.toast("Höfliches Husten. Das Mikrofon war aus.", 5, ROT); } for (Statist l : leute) if (MathUtils.random() < .3f) Sprechblasen.sag(w, l, an ? "Bravo!" : "Äh, bitte?", true); }).sub = "Bewegt: " + Politik.klein(Markt.BRANCHE[k]); }
        MenuUi.open(m);
    }
    /** Nach einem Streich: Manchmal hat es die Wache gesehen. */
    void streich(Gaeste.Gast g) {
        if (MathUtils.random() > .35f) { w.toast("Niemand hat etwas gesehen.", 3, GOLD); return; }
        ausweis = -1; verbot = 90; ch.blockcity.police.WantedSystem.addHeat(w, 1, 1); w.toast("Wachchef Ruedi hat es gesehen! Ausweis weg, Hausverbot, und die Polizei kommt.", 5, ROT); if (wache != null) Sprechblasen.sag(w, wache, "Halt! Hiergeblieben! Oder nein, raus!", true);
        w.player.pos.set(x - 48, y, z - 8); w.player.vel.setZero(); w.camera.snapTo(w);
    }
    private static final String[][] REDEN = {{"Meine Damen und Herren, ich fasse mich kurz.", "Punkt eins von zwölf.", "Es ist fünf vor zwölf. Beim Buffet."}, {"Wir müssen reden. Und zwar noch lange.", "Das Papier ist fertig, nur der Text fehlt.", "Ich danke den Dolmetschern für ihren Mut."}, {"Wir sind uns einig, dass wir uneinig sind.", "Das nenne ich einen Durchbruch.", "Pause!"}};
    private void reden(float dt) { if ((redeT -= dt) > 0 || leute.size == 0) return; redeT = 7; Statist s = Gaeste.ALLE[2].figur; if (s != null && Math.abs(w.player.pos.x - x) < 24 && w.player.pos.z > z + 14) Sprechblasen.sag(w, s, REDEN[rede / 3 % 3][rede++ % 3], true); }

    // ---------------------------------------------------------------- Standseilbahn
    public void losfahren(boolean rauf) { hinauf = rauf; fahrt = 0; AudioSystem.play(w, "gong", .8f); }
    private void bahn(float dt) {
        fahrt += dt / FAHRT; var p = w.player; float k = MathUtils.clamp(fahrt, 0, 1), s = k * k * (3 - 2 * k); lage = hinauf ? s : 1 - s; p.vel.setZero(); w.controls.moveX = w.controls.moveY = 0; p.claimAction("ANS ZIEL"); if (w.controls.actionPressed && fahrt > .03f) fahrt = 1; w.controls.jump = w.controls.actionPressed = false; var c = w.camera;
        if (fahrt < 1) {
            spur(lage, v); p.pos.set(v.x, v.y + .75f, v.z); p.onGround = true; float r = MathUtils.atan2(x - 61 - BX, z + 58 - BZ); p.yaw = r; c.override = true; c.overrideFov = 68; float hx = v.x, hy = v.y, hz = v.z;
            if (k < .5f) { float a = r + 2.2f + k * 2; c.overridePos.set(hx + MathUtils.sin(a) * 13, hy + 5.5f, hz + MathUtils.cos(a) * 13); c.overrideLook.set(hx, hy + 1.8f, hz); } else { float a = r + MathUtils.PI + (k - .5f) * 1.6f; c.overridePos.set(hx - MathUtils.sin(a) * 6, hy + 5.6f, hz - MathUtils.cos(a) * 6); c.overrideLook.set(hx + MathUtils.sin(a) * 30, hy - 7, hz + MathUtils.cos(a) * 30); }
            c.overridePos.y = Math.max(c.overridePos.y, w.city.boden(c.overridePos.x, c.overridePos.z) + 1.5f); return;
        }
        fahrt = -1; c.override = false; if (hinauf) p.pos.set(x - 56.5f, y, z + 51.5f); else p.pos.set(BX + 5, w.city.boden(BX + 5, BZ - 3), BZ - 3); p.yaw = c.yaw = hinauf ? MathUtils.HALF_PI : MathUtils.PI; c.snapTo(w); if (hinauf) w.toast("Bürgliberg, Weltapero. Bitte lächeln, es wird gefilmt.", 4, GOLD);
    }

    public void debugGast(int i) { Gaeste.Gast g = Gaeste.ALLE[i]; w.player.pos.set(x + g.x + 1.2f, y + (i == 2 ? 1 : 0), z + g.z + (i == 2 ? 1.6f : -1.6f)); w.player.vel.setZero(); Gaeste.fenster(w, g); }
    public void debugTat(int i, int k) { MenuUi.close(); Gaeste.Gast g = Gaeste.ALLE[i]; g.wieder = 0; Gaeste.tu(w, g, g.taten[k]); System.out.println("[APERO] " + g.name + ": " + g.taten[k].was + " zins=" + Markt.get(w).leitzins + " strom=" + Markt.get(w).strom); }
    // ---------------------------------------------------------------- Leute
    private void belebe(boolean ja) {
        if (!ja) { if (leute.size > 0) { for (Statist s : leute) s.removed = true; leute.clear(); for (Gaeste.Gast g : Gaeste.ALLE) g.figur = null; wache = null; } return; }
        if (leute.size > 0) return; int ha = 0xf0c8a0, d = 0x8a5a3c;
        for (Gaeste.Gast g : Gaeste.ALLE) { g.figur = neu(g.name, g.look[0], g.look[1], g.look[2], g.look[3], g.look[4], g.bart, g.brille, g.frau, g.x, g.z == 35.5f ? 38.4f : g.z, g.yaw, g.art, g.z == 35.5f ? 1 : g.art == Statist.SITZT ? .02f : 0); g.figur.sagt(g.sagt); }
        wache = neu("Ruedi", 0x181c22, 0x181c22, ha, 0x6a6a68, HumanLook.BUZZ, false, true, false, 5.6f, 14.6f, MathUtils.PI, Statist.STEHT, 0).sagt("Bitte nicht rennen, das macht die Drohnen nervös.", "Ich habe heute schon einen Kellner verhaftet.");
        neu("Köbi", 0x181c22, 0x181c22, d, 0x141210, HumanLook.BUZZ, true, true, false, -5.6f, 14.6f, MathUtils.PI, Statist.STEHT, 0).sagt("Zentrale, alles ruhig. Der Kaffee ist leer.");
        neu("Fräulein Badge", 0x2a5a9a, 0x20242c, ha, 0xb04a28, HumanLook.DUTT, false, true, true, -8, 11, MathUtils.PI, Statist.BEDIENT, 0).sagt("Name, Vorname, Weltanschauung?");
        neu("Beat", 0xf4f4f0, 0x181a20, ha, 0x2a1c14, HumanLook.SHORT, false, false, false, 49, -31, 0, Statist.BEDIENT, 0).sagt("Das Gipfeli ist das Einzige hier mit Rückgrat.");
        String[] rep = {"Reporterin Lea", "Reporter Finn", "Kameramann Tobi"}; for (int i = 0; i < 3; i++) neu(rep[i], new int[]{0xc04a60, 0x4a7a9a, 0x50584a}[i], 0x2a2e36, i == 1 ? d : ha, 0x2a1c14, i == 0 ? HumanLook.LONG : HumanLook.CAP, i == 2, i == 1, i == 0, i % 2 == 0 ? -4.6f : 4.6f, -10 - i * 6, i % 2 == 0 ? MathUtils.HALF_PI : -MathUtils.HALF_PI, i == 2 ? Statist.STEHT : Statist.REDET, 0).sagt("Eine Frage noch! Nur eine! Und noch eine!", "Wir sind live. Seit gestern.");
        String[] pro = {"Aktivistin Nora", "Rentner Hans", "Student Luan", "Bäuerin Rosmarie"}; for (int i = 0; i < 4; i++) neu(pro[i], new int[]{0x60a050, 0xb06a3a, 0x7a50b0, 0xd09040}[i], 0x3a4456, i == 2 ? d : ha, new int[]{0xd05080, 0xe0e0e0, 0x181414, 0x9a6a3a}[i], i == 1 ? HumanLook.CAP : i == 2 ? HumanLook.IRO : HumanLook.LONG, i == 1, i == 2, i % 3 == 0, -38 + i * 2.2f, -16, MathUtils.HALF_PI, Statist.TANZT, 0).sagt(new String[]{"Weniger Powerpoint!", "Ich war 1971 schon dagegen!", "Mehr Znüni, weniger Zölle!", "Und wer melkt heute Abend?"}[i]);
        for (int i = 0; i < 6; i++) neu("Delegierte" + i, new int[]{0x2a3448, 0x5a3040, 0x3a4a3a, 0x48484e, 0x6a5a3a, 0x30506a}[i], 0x20242c, i % 2 == 0 ? ha : d, 0x2a1c14 + i * 0x101010, i % 2 == 0 ? HumanLook.SHORT : HumanLook.LONG, i % 3 == 1, i % 2 == 0, i % 2 == 1, (i % 2 == 0 ? -1 : 1) * (4.2f + i * 1.6f), i < 3 ? 31.3f : 20.6f, MathUtils.PI, Statist.SITZT, .02f).sagt("Ist das der Kanal mit der Übersetzung?", "Ich nicke immer. Das wirkt.");
    }
    private Statist neu(String n, int hemd, int hose, int haut, int haar, int art, boolean bart, boolean brille, boolean frau, float px, float pz, float yaw, int was, float hoch) { Statist s = new Statist(w, "wa_" + n, hemd, hose, haut, haar, art, bart, brille, frau, x + px, y + hoch, z + pz, yaw + (was == Statist.SITZT && pz > 16 ? MathUtils.PI : 0), was); w.npcs.add(s); leute.add(s); return s; }

    // ---------------------------------------------------------------- Bild
    private void bauen() {
        Bau b = new Bau(), g = new Bau(); Lichter l = new Lichter(); int stein = 0xb8b4aa, holz = 0x9a6a42, dunkel = 0x2a3038, stahl = 0x9aa2aa, weiss = 0xf2f0ea, rot = 0xb82830, fenster = 0x3a6a88;
        // Platz, Teppich, Helipad, Parkplatz
        b.q(stein, 0, .03f, 2, 30, .04f, 30).q(0xa8a498, 0, .03f, -28, 14, .04f, 30).q(rot, 0, .07f, -13, 4, .04f, 58).q(0x585d63, -54, .03f, -8, 34, .04f, 40).q(stein, -40, .03f, 30, 34, .04f, 10).q(stein, -61, .03f, 50, 14, .04f, 14).q(stein, 30, .03f, 5, 34, .04f, 12);
        for (int i = 0; i < 9; i++) b.q(0xf0f0f0, -69 + i * 3.7f, .06f, -20, .12f, .02f, 6).q(0xf0f0f0, -69 + i * 3.7f, .06f, 5, .12f, .02f, 6);
        b.rohr(0x4a5058, 0, .02f, -48, 10, .09f, 10, 32).rohr(0xf4f4f0, 0, .09f, -48, 8.6f, .11f, 8.6f, 32).rohr(0x4a5058, 0, .11f, -48, 8.1f, .13f, 8.1f, 32).q(0xf4f4f0, -2, .14f, -48, 1, .02f, 6).q(0xf4f4f0, 2, .14f, -48, 1, .02f, 6).q(0xf4f4f0, 0, .14f, -48, 4, .02f, 1); for (int i = 0; i < 12; i++) { float a = i * MathUtils.PI2 / 12; l.q(0x40ff70, MathUtils.sin(a) * 9.4f, .16f, -48 + MathUtils.cos(a) * 9.4f, .3f, .14f, .3f); }
        // Fahnen der erfundenen Länder
        int[][] fa = {{0xd8b030, 0x2040a0, 0xd8b030}, {0x202020, 0x308050, 0xe0c040}, {0x3050c0, 0xf4f4f0, 0xe07020}, {0x104060, 0xf4f4f0, 0x104060}, {0xc02020, 0xe8c030, 0xc02020}, {0x80c0e0, 0xf4f4f0, 0x5060a0}, {0x107040, 0xf4f4f0, 0x181818}, {0xd02020, 0xf4f4f0, 0xd02020}, {0x7030a0, 0xf4f4f0, 0x30c0c0}, {0x3050b0, 0xf0d040, 0x3050b0}, {0x50a050, 0x70c0f0, 0x50a050}, {0xe07030, 0x203050, 0xe07030}};
        for (int i = 0; i < 12; i++) { float fx = i % 2 == 0 ? -8.4f : 8.4f, fz = -36 + i / 2 * 6.4f; b.rohr(0xe4e6e8, fx, 0, fz, .09f, 8, .06f, 6).rohr(0xd8b030, fx, 8, fz, .14f, 8.25f, .05f, 6); for (int k = 0; k < 3; k++) b.q(fa[i][k], fx + (i % 2 == 0 ? -1.35f : 1.35f), 7.5f - k * .52f, fz + MathUtils.sin(k * .8f + i) * .04f, 2.5f, .52f, .06f); }
        // Kongresssaal
        b.q(0xd8d2c4, -23.7f, 4.5f, 30, .6f, 9, 28).q(0xd8d2c4, 23.7f, 4.5f, 30, .6f, 9, 28).q(0xd8d2c4, 0, 4.5f, 43.7f, 48, 9, .6f).q(0x6a5a48, 0, .06f, 30, 47, .06f, 27.4f).q(rot, 0, .1f, 26, 3, .04f, 19.4f).q(holz, 0, 9.3f, 29.8f, 50, .6f, 30).q(dunkel, 0, 9.75f, 29.8f, 50.4f, .3f, 30.4f);
        for (int i = 0; i < 9; i++) b.q(holz, -22 + i * 5.5f, 4.5f, 15.6f, .5f, 9, .7f); for (int s = -1; s <= 1; s += 2) { g.q(0x9ad0e8, s * 14, 4.5f, 16.25f, 20, 9, .12f); b.q(holz, s * 14, .2f, 16.25f, 20, .4f, .5f).q(holz, s * 14, 4.6f, 16.25f, 20, .2f, .3f); } g.q(0x9ad0e8, 0, 6.8f, 16.25f, 8, 4.4f, .12f); b.q(holz, 0, 4.65f, 16.25f, 8, .3f, .6f);
        b.q(dunkel, 0, 10.9f, 15.4f, 30, 2.2f, .5f); l.tafel("WELTAPERO", 0, 10.1f, 15.1f, .32f, 0xffd060);
        for (int i = 0; i < 5; i++) for (int k = 0; k < 2; k++) { b.q(holz, -18 + i * 9, 8.75f, 23 + k * 11, .5f, .5f, 14); l.q(0xffe8c0, -18 + i * 9, 8.45f, 23 + k * 11, 3, .12f, 3); }
        b.q(0x7a4a2c, 0, .5f, 39.7f, 24, 1, 7.4f).q(holz, 0, 1.02f, 39.7f, 24, .05f, 7.4f).q(0x20304a, 0, 5, 43.2f, 26, 7, .3f); for (int s = -1; s <= 1; s += 2) { for (int i = 0; i < 3; i++) b.q(holz, s * 13.2f, .165f + i * .33f, 39.5f + i * .35f, 1.8f, .33f, 3 - i * .7f); b.q(rot, s * 12.6f, 4.8f, 42.9f, 1.6f, 7.6f, .4f); }
        b.q(dunkel, 0, 5.6f, 42.95f, 15, 4.6f, .2f); l.q(0x2050a0, 0, 5.6f, 42.8f, 14.4f, 4.1f, .06f).q(0x60a0e0, -3.6f, 5, 42.7f, 4.6f, 2, .06f).q(0x70c070, -3.6f, 5.3f, 42.64f, 2.4f, 1, .06f); l.tafel("GIPFEL", 3.2f, 5.6f, 42.75f, .2f, 0xffffff); l.tafel("DER GIPFELI", 0, 3.95f, 42.75f, .13f, 0xffd060);
        b.q(0x5a3a24, 0, 1.55f, 37.1f, 1.4f, 1.1f, .6f).q(0x5a3a24, 0, 2.14f, 37.1f, 1.7f, .08f, .8f).q(0xf0f0f0, 0, 1.6f, 36.78f, .8f, .5f, .04f).q(0x181a1e, .3f, 2.35f, 37, .04f, .4f, .04f);
        for (int r = 0; r < 5; r++) for (int i = 0; i < 8; i++) for (int s = -1; s <= 1; s += 2) { float sx = s * (3 + i * 1.55f), sz = 20.6f + r * 2.7f; if (s < 0 && i > 10) continue; b.q(0x34508a, sx, .5f, sz, .62f, .1f, .6f).q(0x34508a, sx, .9f, sz - .3f, .62f, .75f, .08f).q(stahl, sx, .25f, sz, .08f, .45f, .5f); }
        b.q(weiss, -21, .5f, 27.5f, 2, 1, 13); for (int i = 0; i < 12; i++) b.q(new int[]{0xe8b050, 0xc84030, 0x70a040}[i % 3], -21, 1.08f, 21.6f + i * 1.05f, 1.2f, .12f, .7f);
        // Grandhotel
        b.q(0xf0e4c8, 52.5f, 10, 30, 27, 20, 32).q(0xd8ccb0, 52.5f, 3.6f, 30, 27.4f, .4f, 32.4f).q(0xd8ccb0, 52.5f, 19.8f, 30, 28, .6f, 33); b.farbe(0x4a5a68).viereck(38.6f, 20, 46.6f, 38.6f, 20, 13.4f, 43, 25.5f, 18, 43, 25.5f, 42).viereck(66.4f, 20, 13.4f, 66.4f, 20, 46.6f, 62, 25.5f, 42, 62, 25.5f, 18).viereck(38.6f, 20, 13.4f, 66.4f, 20, 13.4f, 62, 25.5f, 18, 43, 25.5f, 18).viereck(66.4f, 20, 46.6f, 38.6f, 20, 46.6f, 43, 25.5f, 42, 62, 25.5f, 42).viereck(43, 25.5f, 18, 62, 25.5f, 18, 62, 25.5f, 42, 43, 25.5f, 42);
        java.util.Random r = new java.util.Random(3); for (int e = 0; e < 5; e++) for (int i = 0; i < 9; i++) { boolean an = r.nextInt(3) == 0; float wz = 16.4f + i * 3.4f, wy = 2 + e * 3.7f; if (an) l.q(0xffe0a0, 38.96f, wy, wz, .1f, 1.9f, 1.3f); else b.q(fenster, 38.96f, wy, wz, .1f, 1.9f, 1.3f); if (e > 0) b.q(weiss, 38.6f, wy - 1.1f, wz, .8f, .12f, 1.9f).q(weiss, 38.25f, wy - .7f, wz, .06f, .7f, 1.9f); if (i < 7) { float wx = 42.4f + i * 3.4f; if (e == 0 && i == 3) continue; if (r.nextInt(3) == 0) l.q(0xffe0a0, wx, wy, 13.96f, 1.3f, 1.9f, .1f); else b.q(fenster, wx, wy, 13.96f, 1.3f, 1.9f, .1f); b.q(rot, wx, wy + 1.15f, 13.6f, 1.6f, .12f, .8f); } }
        b.q(0x5a3a24, 52.5f, 1.7f, 13.9f, 2.6f, 3.4f, .2f).q(rot, 52.5f, 3.8f, 12.6f, 6, .25f, 3); for (int s = -1; s <= 1; s += 2) b.rohr(0xd8b030, 52.5f + s * 2.7f, 0, 11.4f, .12f, 3.7f, .12f, 8); b.q(dunkel, 52.5f, 21.4f, 13.6f, 20, 2.4f, .3f); l.tafel("GRAND HOTEL", 52.5f, 20.5f, 13.4f, .34f, 0xffd890);
        // Terrasse mit Holzboden, Tischen, Schirmen, Feuerschale und Eisbar
        for (int i = 0; i < 15; i++) b.q(Bau.heller(holz, .85f + i % 3 * .12f), 45, .05f, -32 + i * 2, 30, .06f, 1.94f); for (int i = 0; i < 16; i++) b.q(stahl, 60, .55f, -33 + i * 2, .08f, 1.1f, .08f); b.q(stahl, 60, 1.1f, -18, .1f, .08f, 31).q(stahl, 45, 1.1f, -33, 30, .08f, .1f); for (int i = 0; i < 15; i++) b.q(stahl, 31 + i * 2, .55f, -33, .08f, 1.1f, .08f);
        for (int i = 0; i < 4; i++) { float tx = 35.2f + i * 5.2f, tz = -9.6f + i % 2 * 5; b.rohr(holz, tx, .7f, tz, .9f, .8f, .9f, 12).q(0x6a4a30, tx, .35f, tz, .14f, .7f, .14f).q(stahl, tx, 1.7f, tz, .06f, 2, .06f).rohr(i % 2 == 0 ? rot : weiss, tx, 2.7f, tz, 2, 3.3f, .06f, 8).rohr(0xc84028, tx + .2f, .8f, tz, .18f, 1.02f, .24f, 8); for (int k = 0; k < 4; k++) { float a = k * MathUtils.HALF_PI + .4f; b.q(0xc8a070, tx + MathUtils.sin(a) * 1.5f, .45f, tz + MathUtils.cos(a) * 1.5f, .5f, .08f, .5f).q(0xc8a070, tx + MathUtils.sin(a) * 1.5f, .22f, tz + MathUtils.cos(a) * 1.5f, .08f, .44f, .08f); } }
        b.rohr(dunkel, 38, .1f, -26, .6f, .7f, 1.1f, 10); l.rohr(0xff8030, 38, .7f, -26, .8f, 1.5f, .05f, 7).rohr(0xffd040, 38, .7f, -26, .45f, 1.2f, .03f, 6); b.q(0xa8d8f0, 49, .55f, -29.4f, 10, 1.1f, 1.2f).q(0xd8f0fc, 49, 1.12f, -29.4f, 10.3f, .08f, 1.5f); for (int i = 0; i < 9; i++) b.rohr(new int[]{0x3aa060, 0xe8c040, 0xd05030}[i % 3], 45 + i, 1.16f, -29.6f, .1f, 1.5f, .05f, 6);
        // Golfloch, Raketenmodell, Protestschilder, Schranke, Pult
        b.rohr(0x58b048, 29, .03f, -46, 5, .06f, 5, 20).rohr(0x101010, 27, .06f, -47.5f, .16f, .075f, .16f, 8).q(0xe0e0e0, 27, 1.2f, -47.5f, .04f, 2.4f, .04f).q(rot, 27.4f, 2.2f, -47.5f, .8f, .45f, .03f).q(0xf8d860, 30.4f, .16f, -44.6f, .2f, .16f, .2f);
        b.rohr(stein, -36, .02f, -43, 2.4f, .5f, 2.2f, 16).rohr(weiss, -36, 1, -43, .8f, 6, .8f, 12).rohr(0x202830, -36, 6, -43, .8f, 8, 0, 12); for (int i = 0; i < 4; i++) { float a = i * MathUtils.HALF_PI + .78f; b.q(0x202830, -36 + MathUtils.sin(a), 1.3f, -43 + MathUtils.cos(a), .6f, 1.6f, .6f); }
        String[] sch = {"MEHR KÄSE", "WIR AUCH", "ZNÜNI JETZT", "NEIN"}; for (int i = 0; i < 4; i++) { float px = -39 + i * 2.8f; b.q(holz, px, 1.3f, -18, .08f, 2.6f, .08f).q(weiss, px, 2.8f, -18, 2.3f, .9f, .08f); Bau t = b; Lichter q = l; q.tafel(sch[i], px, 2.62f, -18.06f, Math.min(.09f, 2.1f / (sch[i].length() * 4)), 0x302020); }
        for (int i = 0; i < 10; i++) b.q(i % 2 == 0 ? rot : weiss, -36 + i, .95f, -13.6f, 1, .14f, .1f); b.q(stahl, -36, .5f, -13.6f, .1f, 1, .1f).q(stahl, -26.5f, .5f, -13.6f, .1f, 1, .1f);
        b.q(0x24508a, -8, .55f, 9.5f, 3, 1.1f, 1).q(weiss, -8, 1.12f, 9.5f, 3.2f, .06f, 1.2f).q(0x24508a, -8, 3.2f, 11.8f, 3.4f, .9f, .12f).q(stahl, -9.5f, 1.6f, 11.8f, .1f, 3.2f, .1f).q(stahl, -6.5f, 1.6f, 11.8f, .1f, 3.2f, .1f); l.tafel("AUSWEIS", -8, 2.95f, 11.7f, .1f, 0xffffff);
        // Bergstation
        b.q(0x8a5a38, -62, 2, 46, 12, 4, 2).q(0x8a5a38, -67.5f, 2, 51, 1, 4, 12).q(dunkel, -62, 4.2f, 51, 14, .4f, 14).q(0x8a5a38, -55.6f, 2, 57, .5f, 4, .5f); l.tafel("BERGBAHN", -61, 3, 44.9f, .16f, 0xffffff);
        for (int i = 0; i < 10; i++) { float a = i * .7f, q = 62 + i % 3 * 3; float bx = MathUtils.sin(a + 2) * q, bz = -54 + i % 4 * 2.4f; if (Math.abs(bx) < 14) continue; b.rohr(0x5a3a24, bx, 0, bz, .25f, 1.2f, .2f, 6).rohr(0x2a5a38, bx, 1, bz, 1.7f, 4.6f, .1f, 7).rohr(0x32683f, bx, 3, bz, 1.2f, 6.2f, 0, 7); }
        ModelInstance m0 = new ModelInstance(b.modell(Bau.matt())); glas = new ModelInstance(g.modell(Bau.glas(.35f))); bild.add(m0); for (ModelInstance m : l.fertig()) licht.add(m); m0.transform.setToTranslation(x, y, z); glas.transform.set(m0.transform); for (ModelInstance m : licht) m.transform.set(m0.transform);
        // Schiene und Strasse liegen auf dem Gelände
        Bau s = new Bau(); float gr = MathUtils.atan2(x - 61 - BX, z + 58 - BZ), qx = MathUtils.cos(gr), qz = -MathUtils.sin(gr); Vector3 a = new Vector3(), c = new Vector3(); int n = 60;
        for (int i = 0; i < n; i++) { spur(i / (float) n, a); spur((i + 1) / (float) n, c); for (int k = -1; k <= 1; k += 2) band(s, 0x7a8088, a, c, qx, qz, k * .8f - .08f, k * .8f + .08f, .06f); band(s, 0x5a5048, a, c, qx, qz, -1.3f, 1.3f, 0); if (i % 5 == 0) s.q(0x9a948a, a.x, a.y - 2, a.z, 2.2f, 3.9f, 1.2f); }
        n = 70; for (int i = 0; i < n; i++) { weg(i / (float) n, a); weg((i + 1) / (float) n, c); float dx = c.x - a.x, dz = c.z - a.z, q = (float) Math.sqrt(dx * dx + dz * dz); if (q < .01f) continue; for (int k = -2; k < 2; k++) { float u = k * 1.8f, o = u + 1.8f; punkt(s, i % 2 == 0 ? 0x8a8478 : 0x8e887c, a, c, dz / q, -dx / q, u, o); } if (i % 6 == 0) for (int k = -1; k <= 1; k += 2) { float hx = a.x + dz / q * 4 * k, hz = a.z - dx / q * 4 * k; s.q(0xf0f0f0, hx, w.city.boden(hx, hz) + .5f, hz, .14f, 1, .14f).q(rot, hx, w.city.boden(hx, hz) + .85f, hz, .16f, .16f, .16f); } }
        s.q(0x8a5a38, BX - 3.5f, by + 2, BZ + 1, 1, 4, 9).q(0x2a3038, BX + .5f, by + 4.2f, BZ + 1, 10, .4f, 10).q(0x8a5a38, BX + 5, by + 2, BZ + 5.5f, .4f, 4, .4f).q(0xc8c4b8, BX + 1, by + .06f, BZ + 1, 10, .1f, 10); schiene = new ModelInstance(s.modell(Bau.matt())); Lichter t = new Lichter(); t.tafel("WELTAPERO", BX + .5f, by + 4.6f, BZ - 4.1f, .2f, 0xffd060); licht.addAll(t.fertig());
        // Wagen in Treppenform
        Bau h = new Bau(); for (int i = 0; i < 3; i++) { float o = .55f + i * .5f, wz = -2.2f + i * 2.2f; h.q(rot, 0, o + .45f, wz, 2.5f, .9f, 2.2f).q(weiss, 0, o + 2.35f, wz, 2.6f, .2f, 2.3f).q(0xf0f0ea, 0, o + .95f, wz, 2.52f, .1f, 2.2f); for (int k = -1; k <= 1; k += 2) h.q(weiss, k * 1.2f, o + 1.6f, wz - 1, .1f, 1.4f, .1f).q(weiss, k * 1.2f, o + 1.6f, wz + 1, .1f, 1.4f, .1f); } h.q(0x30363c, 0, .4f, 0, 2, .3f, 6); wagen = new ModelInstance(h.modell(Bau.matt()));
    }
    private void band(Bau s, int f, Vector3 a, Vector3 c, float qx, float qz, float u, float o, float h) { s.farbe(f).viereck(a.x + qx * u, a.y + h, a.z + qz * u, c.x + qx * u, c.y + h, c.z + qz * u, c.x + qx * o, c.y + h, c.z + qz * o, a.x + qx * o, a.y + h, a.z + qz * o).viereck(a.x + qx * o, a.y + h, a.z + qz * o, c.x + qx * o, c.y + h, c.z + qz * o, c.x + qx * u, c.y + h, c.z + qz * u, a.x + qx * u, a.y + h, a.z + qz * u); }
    private void punkt(Bau s, int f, Vector3 a, Vector3 c, float qx, float qz, float u, float o) { float[] q = {a.x + qx * u, a.z + qz * u, c.x + qx * u, c.z + qz * u, c.x + qx * o, c.z + qz * o, a.x + qx * o, a.z + qz * o}; float[] h = new float[4]; for (int i = 0; i < 4; i++) h[i] = w.city.boden(q[i * 2], q[i * 2 + 1]) + .12f; s.farbe(f).viereck(q[0], h[0], q[1], q[2], h[1], q[3], q[4], h[2], q[5], q[6], h[3], q[7]).viereck(q[6], h[3], q[7], q[4], h[2], q[5], q[2], h[1], q[3], q[0], h[0], q[1]); }

    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (!da) return; float dx = ctx.cam.position.x - x, dz = ctx.cam.position.z - z, weit = ctx.viewDistance + 200; if (dx * dx + dz * dz > weit * weit) return;
        if (glas == null) bauen(); ctx.batch.render(schiene, ctx.env); v.set(x, y + 6, z); boolean da = ctx.cam.frustum.sphereInFrustum(v, 100); if (da) for (ModelInstance m : bild) ctx.batch.render(m, ctx.env); for (ModelInstance m : licht) ctx.batch.render(m, ctx.env); if (da) ctx.batch.render(glas, ctx.env);
        spur(lage, v); float vx = v.x, vy = v.y, vz = v.z; wagen.transform.setToTranslation(vx, vy, vz).rotate(Vector3.Y, MathUtils.atan2(x - 61 - BX, z + 58 - BZ) * MathUtils.radiansToDegrees); ctx.batch.render(wagen, ctx.env);
    }
}
