package ch.blockcity.world;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Plaetze;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.Achievements;
import ch.blockcity.render.Glanz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.weather.WeatherSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Sechs Geheimnisse. Auf der Karte stehen sie erst, wenn der Flüsterer ein echtes Gerücht verkauft hat. Sonst gibt es nur eine Zeile bei den Erfolgen und Dinge,
 * die nicht ganz dorthin passen, wo sie stehen: eine Uhr, ein Brunnen, ein Gartenzwerg, ein Käselaib, eine Kachel und ein Kreis im Feld.
 */
public final class Geheim implements GameSystem, Hud.Overlay {
    public static final int GLEIS = 0, BRUNNEN = 1, ZWERG = 2, KAESE = 3, RAUM = 4, KREIS = 5, N = 6;
    public static final String[] NAME = {"Gleis 0", "Wunschbrunnen", "Zwergenwerk", "Königreich Emmen", "Raum 404", "Kornkreis"};
    private static final String[] ERFOLG = {"Gleis null", "Steter Tropfen", "Am Bart gezupft", "Königlich gelöchert", "Nicht gefunden", "Sie waren hier"};
    /** Was die Leute sich erzählen. */
    public static final String[] GERUECHT = {"In der Stadt steht eine Bahnhofsuhr, wo kein Bahnhof ist. Und sie geht falsch.", "Am Wald gibt es einen Brunnen. Beim dritten Franken wird er gesprächig.", "Ein Gartenzwerg in den Einfamilienhäusern ist kitzlig. Am Bart.", "In den Bergen liegt ein Käselaib. Wer hineinbeisst, ist drin.", "Eine Kachel in der Stadt flackert. Ich würde sie nicht anfassen.", "Im Kornfeld ist ein Kreis. Nachts, so um Mitternacht, sollte man dort nicht stehen. Oder doch."};
    private static final Color GOLD = new Color(1, .85f, .3f, 1), BLAU = new Color(.6f, .85f, 1, 1), ROT = new Color(1, .5f, .4f, 1), GRUEN = new Color(.45f, 1, .6f, 1);
    private static final float KY = -16;
    private final GameWorld w; private final Vector3[] tuer = new Vector3[N]; private final float[] dreh = new float[N]; private int gefunden, gehoert, drin = -1; private final Preferences p; private float dunkel, uhr, strahl; private Runnable danach; private boolean gewechselt; private int muenzen, zupfer; private long truhe, laib;
    private final Array<Statist> leute = new Array<>(); private final Vector3 v = new Vector3();
    /** Kleine Bewohner: Modell, Ort, Blick, Takt, Art der Bewegung (0 wippt, 1 läuft im Kreis, 2 hämmert). */
    private static final class Wicht { ModelInstance m; float x, y, z, yaw, takt, r; int art; }
    private final Array<Wicht> wichte = new Array<>(); private ModelInstance raum; private Array<ModelInstance> raumL; private int gebaut = -1;

    public static Geheim get(GameWorld w) { return w.system(Geheim.class); }
    public Geheim(GameWorld w) { this.w = w; Preferences q = null; try { q = Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs("blockcity_geheim")); } catch (RuntimeException ignored) { } p = q; if (p != null) { gefunden = p.getInteger("gefunden", 0); gehoert = p.getInteger("gehoert", 0); truhe = p.getLong("truhe", 0); laib = p.getLong("laib", 0); } for (int i = 0; i < N; i++) tuer[i] = new Vector3(); }
    private void merke() { if (p == null) return; p.putInteger("gefunden", gefunden); p.putInteger("gehoert", gehoert); p.putLong("truhe", truhe); p.putLong("laib", laib); p.flush(); }
    public boolean kennt(int i) { return (gefunden >> i & 1) == 1; }
    /** Auf der Karte steht, was ich gefunden oder als echtes Gerücht gekauft habe. */
    public boolean aufKarte(int i) { return kennt(i) || (gehoert >> i & 1) == 1; }
    public Vector3 ort(int i) { return tuer[i]; }
    /** Ein Gerücht vom Flüsterer. Stimmt es, kommt der Ort auf die Karte und das GPS führt hin. Zuerst verrät er, was ich noch nicht weiss. */
    public void geruecht() {
        int n = 0, i = -1; for (int k = 0; k < N; k++) if (!aufKarte(k) && MathUtils.random(n++) == 0) i = k;
        if (i < 0) { w.toast("Der Flüsterer zuckt mit den Schultern. Mehr weiss er nicht. " + KLATSCH[MathUtils.random(KLATSCH.length - 1)], 7, BLAU); return; }
        if (!geklatscht && MathUtils.randomBoolean(.3f)) { geklatscht = true; w.toast("Nur Klatsch: " + KLATSCH[MathUtils.random(KLATSCH.length - 1)], 7, BLAU); return; }
        geklatscht = false; gehoert |= 1 << i; merke(); var nav = ch.blockcity.nav.Navigator.get(w); if (nav != null) { nav.setWaypoint(tuer[i].x, tuer[i].z, "Gerücht"); nav.refresh(w); } w.toast(GERUECHT[i], 9, GOLD); w.toast("Das Gerücht ist echt: Fragezeichen auf der Karte", 9, GRUEN);
    }
    /** Zweimal hintereinander verkauft er mir keinen Klatsch. */
    private boolean geklatscht;
    private static final String[] KLATSCH = {"Oberst Zack hat einen runden Teppich. Im Keller.", "Der Wal bei Tiefblau heisst Herr Hugentobler.", "Auf der Seerösli kann man Feuerwerk bestellen. Der Kapitän freut sich mehr als die Gäste.", "Die Skybar hat ein Sprungbrett. Niemand weiss, warum.", "Madame Zirkon kauft nur Glas. Sie weiss es."};
    /** Das Fragezeichen für grosse und kleine Karte, gefundene Orte sind grün. */
    public void zeichen(com.badlogic.gdx.graphics.glutils.ShapeRenderer sh, int i, float x, float y, float r) {
        sh.setColor(.08f, .07f, .1f, 1); sh.circle(x, y, r * 1.22f, 20); if (kennt(i)) sh.setColor(.35f, .85f, .5f, 1); else sh.setColor(1, .8f, .2f, 1); sh.circle(x, y, r, 20); sh.setColor(.08f, .07f, .1f, 1); String[] z = ch.blockcity.ui.PixelFont.muster('?'); float p = r * .19f; if (z != null) for (int j = 0; j < 7; j++) for (int k = 0; k < 5; k++) if (z[j].charAt(k) == '#') sh.rect(x + (k - 2.5f) * p, y + (2.5f - j) * p, p, p);
    }
    public int anzahl() { return Integer.bitCount(gefunden); }
    public boolean drin() { return drin >= 0; }

    // ---------------------------------------------------------------- Plätze
    /** Ganz am Schluss, damit alle anderen ihren Platz schon haben. */
    public void aufstellen() {
        suche(GLEIS, 2480, 1840, 1, (t, x, z) -> (t == CityMap.SIDEWALK || t == CityMap.PLAZA) && x < 512 && z < 512);
        suche(BRUNNEN, 1500, 3500, 2, (t, x, z) -> (t == CityMap.GRASS || t == CityMap.PARK) && baeume(x, z) > 16);
        suche(ZWERG, 1100, 1500, 1, (t, x, z) -> (t == CityMap.GRASS || t == CityMap.LOT) && w.city.districtAt(CityMap.cellCenter(x), CityMap.cellCenter(z)) == CityMap.D_SUBURB && nahe(x, z, CityMap.BUILDING) && nahe(x, z, CityMap.ROAD));
        suche(KAESE, 4900, 2500, 2, (t, x, z) -> t == CityMap.GRASS && w.city.boden(CityMap.cellCenter(x), CityMap.cellCenter(z)) > 9);
        suche(RAUM, 2900, 2700, 1, (t, x, z) -> (t == CityMap.SIDEWALK || t == CityMap.PLAZA) && x < 512 && z < 512);
        suche(KREIS, 5000, 3000, 3, (t, x, z) -> { byte d = w.city.districtAt(CityMap.cellCenter(x), CityMap.cellCenter(z)); return t != CityMap.ROAD && t != CityMap.BUILDING && t != CityMap.WATER && t != CityMap.TREE && (d == CityMap.D_RAPS || d == CityMap.D_MAIS || d == CityMap.D_ACKER || d == CityMap.D_KLEE); });
        kasten(GLEIS, .5f, 3.6f); kasten(BRUNNEN, 1.25f, 1); kasten(KAESE, 1.5f, 2.6f);
    }
    private boolean nahe(int x, int z, byte t) { for (int j = -4; j <= 4; j++) for (int i = -4; i <= 4; i++) if (w.city.tile(x + i, z + j) == t) return true; return false; }
    private int baeume(int x, int z) { int n = 0; for (int j = -5; j <= 5; j++) for (int i = -5; i <= 5; i++) if (w.city.tile(x + i, z + j) == CityMap.TREE) n++; return n; }
    private void kasten(int i, float r, float h) { Vector3 o = tuer[i]; w.city.fest(o.x - r, o.y, o.z - r, o.x + r, o.y + h, o.z + r); }
    private interface Passt { boolean hier(byte t, int x, int z); }
    private void suche(int nr, float x, float z, int r, Passt p) {
        CityMap m = w.city; int cx = CityMap.cellOf(x), cz = CityMap.cellOf(z), bi = 0, bj = 0; float bd = 1e9f; float eben = nr == KAESE ? 1.4f : .35f;
        for (int j = -230; j <= 230; j++) for (int i = -230; i <= 230; i++) {
            float d = i * i + j * j; if (d >= bd || !CityMap.inside(cx + i - 4, cz + j - 4) || !CityMap.inside(cx + i + 4, cz + j + 4) || !p.hier(m.tile(cx + i, cz + j), cx + i, cz + j)) continue; float px = CityMap.cellCenter(cx + i), pz = CityMap.cellCenter(cz + j), h = m.boden(px, pz); boolean gut = true;
            for (int b = -r; b <= r && gut; b++) for (int a = -r; a <= r; a++) { byte t = m.tile(cx + i + a, cz + j + b); if (t == CityMap.BUILDING || t == CityMap.WATER || t == CityMap.TREE || r > 1 && t == CityMap.ROAD || Math.abs(m.boden(px + a * 6, pz + b * 6) - h) > eben) { gut = false; break; } }
            if (!gut || m.oben(px, pz, 200) > h + .4f || !ch.blockcity.city.Mobiliar.frei(m, px, pz, 1.8f) || m.plaetze.stoert(Plaetze.platz("", px, pz, 0, 0, 0, r * 2.2f, r * 2.2f), null) != null) continue; boolean nah = false; for (int k = 0; k < nr; k++) nah |= tuer[k].dst2(px, tuer[k].y, pz) < 60 * 60; if (nah) continue; bd = d; bi = i; bj = j;
        }
        float px = CityMap.cellCenter(cx + bi), pz = CityMap.cellCenter(cz + bj); tuer[nr].set(px, m.boden(px, pz), pz); int best = -99; for (int k = 0; k < 4; k++) { int a = k == 1 ? 1 : k == 3 ? -1 : 0, b = k == 0 ? 1 : k == 2 ? -1 : 0, n = 0; for (int e = 1; e <= 3; e++) n += m.tile(cx + bi + a * e, cz + bj + b * e) == CityMap.BUILDING ? -4 : 1; if (n > best) { best = n; dreh[nr] = k * MathUtils.HALF_PI; } }
        m.plaetze.reserviere(Plaetze.platz("Geheimnis " + (nr + 1), px, pz, 0, 0, 0, r * 2, r * 2)); if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[GEHEIM] " + NAME[nr] + " " + tuer[nr] + (bd > 1e8f ? " KEIN PLATZ" : ""));
    }

    // ---------------------------------------------------------------- Ablauf
    private void wechsel(Runnable r) { if (dunkel > 0) return; dunkel = 1; danach = r; gewechselt = false; }
    private boolean tippe(String k) { w.player.claimAction(k); if (!w.controls.actionPressed) return false; w.controls.actionPressed = false; return true; }
    private static boolean nah(float x, float z, float a, float b, float r) { return (x - a) * (x - a) + (z - b) * (z - b) < r * r; }

    @Override public void update(GameWorld world, float dt) {
        uhr += dt; if (dunkel > 0) { dunkel -= dt * 1.4f; w.player.vel.setZero(); w.controls.moveX = w.controls.moveY = 0; if (!gewechselt && dunkel < .5f) { gewechselt = true; danach.run(); } if (dunkel < 0) dunkel = 0; }
        var pl = w.player; if (drin >= 0 && (pl.dead || w.city.keller == null)) { drin = -1; w.city.keller = null; leeren(); }
        for (Statist s : leute) s.lauf(w, dt); if (drin == GLEIS || drin == RAUM) AudioSystem.ortsmusik(4); else if (drin == KREIS) AudioSystem.ortsmusik(5);
        if (strahl > 0) { strahl -= dt; if (strahl <= 0) hinein(KREIS); return; }
        if (pl.dead || pl.vehicle != null || dunkel > 0 || MenuUi.isOpen() || w.city.fremd != null) return; if (drin >= 0) { innen(); return; } if (w.city.keller != null) return;
        for (int i = 0; i < N; i++) if (Math.abs(tuer[i].x - pl.pos.x) < 6 && Math.abs(pl.pos.y - tuer[i].y) < 3 && Vector3.dst2(tuer[i].x, 0, tuer[i].z, pl.pos.x, 0, pl.pos.z) < (i == KREIS ? 3 * 3 : i == GLEIS || i == RAUM || i == ZWERG ? 2.1f * 2.1f : 3 * 3)) { draussen(i); return; }
    }
    private void draussen(int i) {
        boolean kennt = kennt(i); switch (i) {
            case GLEIS -> { if (tippe(kennt ? "GLEIS 0" : "UHR STELLEN")) { AudioSystem.play(w, "gong", 1); hinein(i); } }
            case BRUNNEN -> { if (kennt && tippe("HINAB")) hinein(i); else if (!kennt && tippe("MÜNZE 1.-")) { if (!w.spendMoney(1, "Wunschbrunnen")) return; AudioSystem.play(w, "platsch", .7f); if (++muenzen < 3) w.toast(muenzen == 1 ? "Plumps. Von unten ruft jemand: Danke!" : "Plumps. Von unten: Noch einer, dann lasse ich das Seil hinunter.", 4, BLAU); else hinein(i); } }
            case ZWERG -> { if (kennt && tippe("ZWERGENWERK")) hinein(i); else if (!kennt && tippe("AM BART ZUPFEN")) { AudioSystem.play(w, "klack", .8f); if (++zupfer < 3) w.toast(zupfer == 1 ? "Der Zwerg kichert. Zwerge kichern nicht." : "Hihi! Aufhören! Oder noch einmal.", 3, GOLD); else hinein(i); } }
            case KAESE -> { if (tippe(kennt ? "INS KÖNIGREICH" : "ANBEISSEN")) { AudioSystem.play(w, "pickup", .8f); hinein(i); } }
            case RAUM -> { if (tippe(kennt ? "RAUM 404" : "BERÜHREN")) { AudioSystem.play(w, "gong", .6f); hinein(i); } }
            case KREIS -> { boolean nacht = w.dayTime >= 22 || w.dayTime < 4; if (!nacht) { if (tippe("WARTEN")) w.toast("Am Tag ist hier nur platter Weizen. Um Mitternacht vielleicht.", 4, BLAU); } else if (tippe("WARTEN")) { strahl = 3.2f; w.player.vel.setZero(); AudioSystem.ufoStrahl(); w.toast("Oben geht ein Licht an.", 3, GRUEN); } }
        }
    }
    private void hinein(int i) {
        if (w.wantedLevel > 0) { w.toast("Nicht jetzt. Die Polizei schaut zu.", 3, ROT); return; }
        wechsel(() -> { runter(i); w.player.vel.setZero(); w.player.yaw = w.camera.yaw = MathUtils.PI; w.camera.pitch = .15f; w.camera.snapTo(w); boolean neu = !kennt(i); if (neu) { gefunden |= 1 << i; merke(); AudioSystem.play(w, "erfolg", 1); Achievements.gib(w, ERFOLG[i]); }
            w.toast((neu ? "Geheimnis " + anzahl() + " von " + N + ": " : "") + NAME[i], 5, GOLD); if (neu && anzahl() == N) { w.addMoney(50000, "Alle Geheimnisse"); Achievements.gib(w, "Nichts bleibt verborgen"); } });
    }
    private void runter(int i) {
        drin = i; float x = tuer[i].x, z = tuer[i].z; CityMap.Keller k = switch (i) { case GLEIS -> new CityMap.Keller(x - 16, z - 6, x + 16, z + 6, KY, 6); case BRUNNEN -> new CityMap.Keller(x - 9, z - 9, x + 9, z + 9, KY, 6); case KREIS -> new CityMap.Keller(x - 9, z - 9, x + 9, z + 9, KY, 5); default -> new CityMap.Keller(x - 9, z - 7, x + 9, z + 7, KY, 4.4f); };
        if (i == BRUNNEN || i == KREIS) { k.rx = x; k.rz = z; k.r = 8.6f; }
        float[] f = switch (i) { case GLEIS -> new float[]{-16, -6, 16, -1.2f}; case BRUNNEN -> new float[]{-6.4f, -3.2f, -2.6f, 1.6f, 2.2f, -6.6f, 4.2f, -5}; case ZWERG -> new float[]{-7, -4.2f, 6, -2.4f, -9, 1, -7, 4}; case KAESE -> new float[]{-1.6f, -6.6f, 1.6f, -4.4f, 5, -3, 8, 0, -8, -2, -5.4f, .8f}; case RAUM -> new float[]{-3, -6.4f, 3, -4.6f, -8.6f, -1.4f, -7, 2.4f}; default -> new float[]{-1.2f, -1.2f, 1.2f, 1.2f}; }; for (int e = 0; e < f.length; e += 2) { f[e] += x; f[e + 1] += z; } k.fest = f; w.city.keller = k;
        w.player.pos.set(x, KY, z + (i == GLEIS ? 4 : i == BRUNNEN || i == KREIS ? 6 : 5)); bevoelkern(i);
    }
    private void hinauf(int i) { AudioSystem.play(w, "tuer_auf", .9f); wechsel(() -> { drin = -1; w.city.keller = null; leeren(); Vector3 o = tuer[i]; float s = i == KREIS || i == RAUM ? 0 : i == GLEIS ? 1.6f : 2.4f; w.player.pos.set(o.x + MathUtils.sin(dreh[i]) * s, o.y, o.z + MathUtils.cos(dreh[i]) * s); w.player.pos.y = w.groundHeight(w.player.pos.x, w.player.pos.z, o.y + 1); w.player.vel.setZero(); w.player.yaw = w.camera.yaw = dreh[i]; w.camera.snapTo(w); }); }

    // ---------------------------------------------------------------- Drinnen
    private float pling;
    private void innen() {
        float x = w.player.pos.x - tuer[drin].x, z = w.player.pos.z - tuer[drin].z; int i = drin;
        if (z > (i == GLEIS ? 4.4f : i == BRUNNEN || i == KREIS ? 5.4f : 5.2f) && Math.abs(x) < 2) { if (tippe("HINAUF")) hinauf(i); return; }
        switch (i) {
            case GLEIS -> { if (z < .6f && Math.abs(x) < 12 && tippe("EINSTEIGEN")) geisterzug(); }
            case BRUNNEN -> { if (nah(x, z, 3.2f, -5.8f, 2.6f)) { long rest = truhe + 20 * 60000 - System.currentTimeMillis(); if (tippe("TRUHE")) { if (rest > 0) w.toast("Leer. Der Brunnen sammelt wieder Münzen, noch " + (rest / 60000 + 1) + " Minuten.", 4, BLAU); else { truhe = System.currentTimeMillis(); merke(); w.addMoney(2000 + 500 * MathUtils.random(12), "Wunschbrunnen"); AudioSystem.play(w, "erfolg", 1); w.toast("Alle Wünsche, die nie abgeholt wurden.", 4, GOLD); } } }
                else if (nah(x, z, -4.5f, -.8f, 3.4f) && tippe("WÜNSCHEN")) { w.player.health = w.player.maxHealth; w.toast(new String[]{"Du wünschst dir Glück. Es ist kalt und nass, aber es hilft.", "Der Teich blubbert zustimmend.", "Einer der Fische nickt. Ziemlich sicher."}[MathUtils.random(2)], 4, BLAU); AudioSystem.play(w, "platsch", .5f); } }
            case ZWERG -> { if (nah(x, z, 4.6f, 1.4f, 2.4f)) { if (tippe("MEISTER FILZ")) lack(); } else if (z < -.6f && tippe("MITHELFEN") && w.time > pling) { pling = w.time + 1.2f; AudioSystem.play(w, "klack", 1); if (MathUtils.random(3) == 0) { w.addMoney(50, "Zwergenlohn"); w.toast("Ein ganzer Zahnkranz! Meister Filz drückt dir 50 Franken in die Hand.", 3, GOLD); } else w.toast(new String[]{"Pling. Daneben, aber mit Gefühl.", "Pling. Der Zwerg neben dir klopft im Takt mit.", "Pling. Das war ein Finger. Zum Glück nicht deiner."}[MathUtils.random(2)], 2, BLAU); } }
            case KAESE -> { if (nah(x, z, 0, -5, 3.6f)) { if (tippe("AUDIENZ")) koenig(); } else if (nah(x, z, 6.5f, -1.5f, 3.2f) && tippe("PROBIEREN")) { w.player.health = w.player.maxHealth; w.player.armor = 100; w.toast("Drei Jahre gereift, eine Sekunde gelebt. Du fühlst dich königlich.", 4, GOLD); AudioSystem.play(w, "pickup", 1); } }
            case RAUM -> { if (nah(x, z, 0, -5.4f, 3.4f)) { if (tippe("REGLER")) regler(); } else if (x < -5.6f && Math.abs(z) < 3 && tippe("TAFEL")) { Achievements a = Achievements.get(w); w.toast("ERFOLGE " + (a == null ? 0 : a.unlockedCount()) + " VON " + Achievements.N + ", GEHEIMNISSE " + anzahl() + " VON " + N + ". Der Rest ist noch nicht gebaut oder gut versteckt.", 7, GRUEN); } }
            case KREIS -> { if (nah(x, z, 0, 0, 3.6f) && tippe("MITSPIELEN")) jass(); }
        }
    }
    /** Der Zug hält nur an Orten, die ich schon entdeckt habe. */
    private void geisterzug() {
        MenuPanel m = new MenuPanel("Geisterzug"); m.text = "Zugführer Nebel: Wir halten nur an Orten, die es nicht gibt. Einfach, dreizehn Franken."; for (int i = 0; i < N; i++) { int k = i; if (k == GLEIS || !kennt(k)) continue; m.add(NAME[k], MenuUi.chf(13), q -> fahrt(tuer[k], dreh[k], NAME[k])); }
        for (int i = 0; i < 3; i++) { Vector3 o = Adressen.get(w).ort(i); m.add(Adressen.NAME[i], MenuUi.chf(13), q -> fahrt(o, 0, "der falschen Tür")); } MenuUi.open(m);
    }
    private void fahrt(Vector3 o, float d, String n) { MenuUi.close(); if (!w.spendMoney(13, "Geisterzug")) return; AudioSystem.play(w, "gong", 1); wechsel(() -> { drin = -1; w.city.keller = null; leeren(); w.player.pos.set(o.x + MathUtils.sin(d) * 3, 0, o.z + MathUtils.cos(d) * 3); w.player.pos.y = w.groundHeight(w.player.pos.x, w.player.pos.z, o.y + 2); w.player.vel.setZero(); w.player.yaw = w.camera.yaw = d + MathUtils.PI; w.camera.snapTo(w); w.toast("Endstation: " + n + ". Die Lok ist schon wieder weg.", 4, BLAU); }); }
    private void lack() {
        Car c = null; float bd = 70 * 70; for (Vehicle f : w.vehicles) if (f instanceof Car a && !a.exploded && !a.display && !a.trafficOwned && a.benutzt) { float d = Vector3.dst2(a.pos.x, 0, a.pos.z, tuer[ZWERG].x, 0, tuer[ZWERG].z); if (d < bd) { bd = d; c = a; } } Car auto = c;
        MenuPanel m = new MenuPanel("Meister Filz"); if (auto == null) { m.text = "Wir lackieren alles, was Räder hat. Stell dein Auto oben in die Nähe, dann sehen wir weiter."; MenuUi.open(m); return; } m.text = "Dein " + auto.displayName + " steht oben. Unsere Farben gibt es in keinem Geschäft."; Object[][] f = {{"Zwergengold", 0xf0b820}, {"Kupferkessel", 0xc86a34}, {"Mondsilber", 0xd4e0f0}, {"Giftpilz", 0xff2a78}, {"Moosgeist", 0x3cffa0}};
        for (Object[] q : f) { int rgb = (Integer) q[1]; m.add((String) q[0], MenuUi.chf(2500), z -> { MenuUi.close(); if (!w.spendMoney(2500, "Zwergenlack")) return; auto.repaint(new Color((rgb << 8) | 255)); auto.umlackiert = true; AudioSystem.play(w, "erfolg", 1); w.toast("Dreissig kleine Pinsel, eine Minute. Fertig!", 4, GOLD); }); } MenuUi.open(m);
    }
    private void koenig() {
        long rest = laib + 20 * 60000 - System.currentTimeMillis(); if (rest > 0) { w.toast("König Emmen: Komm in " + (rest / 60000 + 1) + " Minuten wieder. Regieren macht hungrig.", 4, GOLD); return; }
        String[][] f = {{"Wovon wird ein Käse mit Loch grösser?", "Vom Loch", "Vom Käse", "Von der Steuer"}, {"Wer hat im Fondue das Brot verloren?", "Wer singen muss", "Wer zuletzt isst", "Der Kirsch"}, {"Was hört eine Maus am liebsten?", "Klassik mit viel Dur und Reife", "Das Klappern einer Dose", "Nichts, vor allem keine Katze"}}; int[] gut = {1, 0, 2}; int n = MathUtils.random(2);
        MenuPanel m = new MenuPanel("König Emmen der Erste"); m.text = "Beantworte eine Frage und der Laib gehört dir. " + f[n][0]; for (int i = 1; i < 4; i++) { boolean ja = i - 1 == gut[n]; m.add(f[n][i], null, q -> { MenuUi.close(); laib = System.currentTimeMillis(); merke(); if (ja) { w.addMoney(4000, "Königlicher Laib"); AudioSystem.play(w, "erfolg", 1); w.toast("Der ganze Hof quiekt! Der Laib bringt oben 4000 Franken.", 5, GOLD); } else w.toast("Der Hof schweigt. Eine Maus hustet verlegen.", 4, ROT); }); } MenuUi.open(m);
    }
    private void regler() {
        MenuPanel m = new MenuPanel("Regler der Welt"); if (ch.blockcity.netz.Netz.zusammen()) { m.text = "In einer gemeinsamen Welt klemmen die Regler. Ist vermutlich besser so."; MenuUi.open(m); return; } m.text = "Hier hat jemand die Abdeckung vergessen.";
        m.add("Mitternacht", null, q -> { w.dayTime = 0; klick("Es wird dunkel."); }); m.add("Goldene Stunde", null, q -> { w.dayTime = 17.6f; klick("Schönes Licht."); }); m.add("Mittag", null, q -> { w.dayTime = 12; klick("Hell."); }); m.add("Blauer Himmel", null, q -> { WeatherSystem.get(w).force(WeatherSystem.SUNNY); klick("Keine Wolke bestellt."); }); m.add("Gewitter", null, q -> { WeatherSystem.get(w).force(WeatherSystem.STORM); klick("Oh."); }); m.add("Nebel", null, q -> { WeatherSystem.get(w).force(WeatherSystem.FOG); klick("Wo war die Tür?"); }); MenuUi.open(m);
    }
    private void klick(String t) { MenuUi.close(); AudioSystem.play(w, "klack", 1); w.toast(t, 3, GRUEN); }
    private void jass() {
        MenuPanel m = new MenuPanel("Jass mit Ausserirdischen"); m.text = "Sie sind sieben Lichtjahre geflogen, weil ihnen ein Vierter fehlt. Einsatz?"; for (int e : new int[]{100, 1000, 10000}) m.add("Um " + MenuUi.chf(e), null, q -> { MenuUi.close(); if (!w.spendMoney(e, "Jass")) return; int r = MathUtils.random(99); if (r < 44) { w.addMoney(e * 2, "Stöck, Wys, Stich"); AudioSystem.play(w, "erfolg", 1); w.toast("Matsch! Sie schauen auf ihre Karten. Mit allen fünf Augen.", 4, GOLD); } else if (r < 46) { w.addMoney(e * 5, "Trumpf aus dem All"); AudioSystem.play(w, "erfolg", 1); w.toast("Ein Trumpf, den es auf der Erde nicht gibt. Fünffach!", 5, GOLD); } else w.toast("Verloren. Sie zählen in Primzahlen.", 3, ROT); }); MenuUi.open(m);
    }

    // ---------------------------------------------------------------- Bewohner
    private void leeren() { for (Statist s : leute) s.removed = true; leute.clear(); wichte.clear(); }
    private void gast(String n, int hemd, int hose, int haut, int haar, int art, boolean bart, float x, float z, float yaw, int was, String... s) { Statist q = new Statist(w, "geh_" + n, hemd, hose, haut, haar, art, bart, false, false, tuer[drin].x + x, KY, tuer[drin].z + z, yaw, was); q.sagt(s); w.npcs.add(q); leute.add(q); }
    private void wicht(ModelInstance m, float x, float y, float z, float yaw, int art, float r) { Wicht q = new Wicht(); q.m = m; q.x = x; q.y = y; q.z = z; q.yaw = yaw; q.art = art; q.r = r; q.takt = wichte.size * 1.37f; wichte.add(q); }
    private void bevoelkern(int i) {
        leeren(); switch (i) {
            case GLEIS -> gast("Zugführer Nebel", 0x24304a, 0x1a1c24, 0xd8dce0, 0xc8ccd0, HumanLook.CAP, true, 5, 1.6f, MathUtils.PI, Statist.STEHT, "Wir haben Verspätung. Seit 1923.", "Der Speisewagen ist offen. Fragen Sie nicht, was es gibt.", "Bitte nicht auf das Gleis treten. Es ist sehr alt und beleidigt.");
            case ZWERG -> { for (int k = 0; k < 5; k++) wicht(zwerg(new int[]{0xd03a30, 0x3a7ad0, 0x40a050, 0xe0a020, 0x9a50c0}[k]), -6 + k * 2.9f, 0, -1.7f, 180, 2, 0); wicht(zwerg(0x2a2a34), 4.6f, 0, 1.4f, 200, 0, 0); }
            case KAESE -> { wicht(maus(0xf0ece4, true), 0, .75f, -5.3f, 0, 0, 0); for (int k = 0; k < 7; k++) wicht(maus(k % 2 == 0 ? 0x8a8078 : 0xa89a8c, false), 0, 0, 0, 0, 1, 2 + k * .62f); }
            case KREIS -> { for (int k = 0; k < 3; k++) { float a = k * 1.57f + 1.57f; wicht(alien(new int[]{0x60d070, 0x50c0c0, 0xb080e0}[k]), MathUtils.sin(a) * 2.1f, 0, MathUtils.cos(a) * 2.1f, a * MathUtils.radDeg + 180, 0, 0); } }
            default -> { }
        }
    }
    private static ModelInstance figur(Bau b) { ModelInstance m = new ModelInstance(b.modell(Bau.glatt())); for (var q : m.materials) q.set(ColorAttribute.createEmissive(.24f, .22f, .2f, 1)); return m; }
    private static Bau zwergBau(int muetze) { Bau b = new Bau(); b.q(0x4a3424, -.1f, .06f, .03f, .15f, .12f, .24f).q(0x4a3424, .1f, .06f, .03f, .15f, .12f, .24f).q(0x3a4a8a, 0, .27f, 0, .36f, .32f, .26f).q(0x2a1c14, 0, .3f, .005f, .38f, .06f, .28f).q(0xe0b030, 0, .3f, .145f, .08f, .07f, .02f).q(Bau.heller(muetze, .85f), -.23f, .33f, .04f, .1f, .26f, .12f).q(Bau.heller(muetze, .85f), .23f, .33f, .04f, .1f, .26f, .12f).q(0xf0c8a0, 0, .56f, 0, .28f, .24f, .24f).q(0xf4f4f0, 0, .45f, .1f, .3f, .26f, .1f).q(0xf4f4f0, 0, .3f, .13f, .2f, .16f, .06f).q(0xe89a80, 0, .56f, .14f, .08f, .08f, .08f).q(0x1a1c20, -.07f, .61f, .125f, .04f, .04f, .02f).q(0x1a1c20, .07f, .61f, .125f, .04f, .04f, .02f).q(muetze, 0, .72f, 0, .32f, .1f, .28f).q(muetze, 0, .83f, -.02f, .24f, .14f, .2f).q(muetze, 0, .95f, -.05f, .15f, .13f, .13f).q(muetze, 0, 1.05f, -.1f, .08f, .1f, .08f); return b; }
    private static ModelInstance zwerg(int muetze) { return figur(zwergBau(muetze)); }
    private static ModelInstance maus(int f, boolean koenig) { Bau b = new Bau(); float g = koenig ? 2.4f : 1; b.q(f, 0, .12f * g, 0, .16f * g, .16f * g, .28f * g).q(f, 0, .2f * g, .17f * g, .13f * g, .13f * g, .14f * g).q(0xe8a0a0, 0, .18f * g, .25f * g, .03f * g, .03f * g, .03f * g).q(0x101214, -.035f * g, .23f * g, .235f * g, .02f * g, .02f * g, .02f * g).q(0x101214, .035f * g, .23f * g, .235f * g, .02f * g, .02f * g, .02f * g).q(0xe8a0a0, -.07f * g, .28f * g, .15f * g, .08f * g, .08f * g, .02f * g).q(0xe8a0a0, .07f * g, .28f * g, .15f * g, .08f * g, .08f * g, .02f * g).q(0xe8a0a0, 0, .1f * g, -.24f * g, .02f * g, .02f * g, .22f * g); if (koenig) { b.q(0xf0c030, 0, .68f, .4f, .3f, .08f, .3f); for (int i = 0; i < 4; i++) b.q(i % 2 == 0 ? 0xf0c030 : 0xe04050, i < 2 ? (i * 2 - 1) * .12f : 0, .76f, .4f + (i < 2 ? 0 : (i * 2 - 5) * .12f), .07f, .1f, .07f); b.q(0xb02040, 0, .3f, -.12f, .46f, .42f, .4f); } return figur(b); }
    private static ModelInstance alien(int f) { Bau b = new Bau(); int d = Bau.heller(f, .75f); b.q(0x5a4a8a, 0, .25f, 0, .5f, .5f, .5f).q(d, 0, .8f, 0, .42f, .6f, .3f).q(d, -.27f, .85f, .16f, .1f, .1f, .4f).q(d, .27f, .85f, .16f, .1f, .1f, .4f).q(f, 0, 1.4f, 0, .62f, .52f, .5f).q(f, 0, 1.7f, 0, .44f, .12f, .36f); for (int i = 0; i < 5; i++) b.q(0xf4f4f4, -.2f + i * .1f, 1.42f + (i % 2) * .12f, .25f, .085f, .1f, .03f).q(0x101418, -.2f + i * .1f, 1.42f + (i % 2) * .12f, .268f, .04f, .05f, .02f); b.q(0xf4f0e4, -.1f, 1.02f, .38f, .14f, .2f, .02f).q(0xf4f0e4, .06f, 1.02f, .4f, .14f, .2f, .02f).q(f, -.12f, 1.86f, 0, .04f, .24f, .04f).q(f, .12f, 1.86f, 0, .04f, .24f, .04f).q(0xffe060, -.12f, 2, 0, .1f, .1f, .1f).q(0xffe060, .12f, 2, 0, .1f, .1f, .1f); return figur(b); }

    // ---------------------------------------------------------------- Räume
    private void bauen(int i) {
        Bau b = new Bau(); Lichter l = new Lichter(); java.util.Random z = new java.util.Random(i * 7 + 3); float r = .16f, g = .16f, bl = .16f;
        switch (i) {
            case GLEIS -> { r = .1f; g = .12f; bl = .15f; // Gewölbe mit Kacheln, Dampflok und ein Wagen
                for (int k = 0; k < 32; k++) for (int e = 0; e < 7; e++) b.q((k + e) % 2 == 0 ? 0x6a6460 : 0x5c5652, -15.5f + k, -.05f, -.7f + e, .98f, .1f, .98f); b.q(0xe8c040, 0, .01f, -1, 32, .03f, .2f).q(0x2c2a28, 0, -.9f, -3.7f, 32, .1f, 5); for (int k = 0; k < 26; k++) b.q(0x4a3626, -15.4f + k * 1.25f, -.78f, -3.6f, .4f, .14f, 3); for (int s = -1; s <= 1; s += 2) b.q(0x8a8078, 0, -.66f, -3.6f + s * .9f, 32, .14f, .12f);
                for (int k = 0; k < 32; k++) for (int e = 0; e < 10; e++) { int f = e == 3 ? 0x2a5a4a : (k + e) % 9 == 0 ? 0xc8c4b4 : 0xdcd8c8; b.q(f, -15.5f + k, .3f + e * .6f, 6.05f, .97f, .57f, .1f).q(f, -15.5f + k, -.3f + e * .6f, -6.1f, .97f, .57f, .1f); } b.q(0x3a3a40, 0, 6.05f, 0, 32, .1f, 12.4f); for (int s = -1; s <= 1; s += 2) b.q(0x4a4844, s * 16.05f, 3, 0, .1f, 6.2f, 12.2f).q(0x0a0a0e, s * 15.98f, 1.4f, -3.6f, .1f, 4.4f, 4); for (int k = 0; k < 4; k++) { b.q(0x2a5a4a, -11 + k * 7.4f, 3, -.2f, .35f, 6, .35f).q(0x2a5a4a, -11 + k * 7.4f, 5.7f, -.2f, 2.4f, .2f, .3f); l.q(0xffd890, -7.4f + k * 7.4f, 5.2f, 2, .4f, .3f, .4f); b.q(0x2a2a30, -7.4f + k * 7.4f, 5.65f, 2, .05f, .7f, .05f); }
                int lok = 0x1c2a24, rot = 0xa83028; b.q(rot, -8, .1f, -3.6f, 7.6f, .3f, 2.3f).q(lok, -10.4f, 1.9f, -3.6f, 1.2f, 1.6f, 1.6f); for (int k = 0; k < 10; k++) b.q(k % 3 == 0 ? 0xc8a050 : lok, -11.3f + k * .5f, 1.35f, -3.6f, .5f, 1.7f - (k % 3 == 0 ? -.06f : 0), 1.75f); b.q(lok, -11.2f, 2.7f, -3.6f, .5f, 1.1f, .5f).q(0xc8a050, -11.2f, 3.3f, -3.6f, .66f, .16f, .66f).q(0xc8a050, -9.2f, 2.45f, -3.6f, .5f, .5f, .5f).q(lok, -5.4f, 1.9f, -3.6f, 1.9f, 2.8f, 2.3f).q(0x2c2c30, -5.4f, 3.4f, -3.6f, 2.3f, .16f, 2.7f); for (int k = 0; k < 4; k++) b.q(0x16181c, -11 + k * 1.5f, -.1f, -2.42f, 1.1f, 1.1f, .12f).q(rot, -11 + k * 1.5f, -.1f, -2.34f, .8f, .16f, .06f).q(rot, -11 + k * 1.5f, -.1f, -2.34f, .16f, .8f, .06f); b.q(0xc8c8cc, -8.8f, -.1f, -2.28f, 5, .1f, .05f); l.q(0xfff0c0, -11.95f, 1.6f, -3.6f, .06f, .5f, .5f).q(0xff9040, -5.4f, 2.2f, -2.42f, .9f, .7f, .04f);
                int wa = 0x6a2430; b.q(0x26262c, 4, 0, -3.6f, 15, .3f, 2.4f).q(wa, 4, 1.4f, -3.6f, 15, 2.6f, 2.5f).q(0xd8c090, 4, 1.05f, -2.33f, 15, .08f, .05f).q(0x3a3a40, 4, 2.85f, -3.6f, 15.4f, .3f, 2.8f); for (int k = 0; k < 8; k++) l.q(0xffc870, -2.2f + k * 1.75f, 1.75f, -2.33f, 1, .8f, .05f); b.q(0x4a1820, 11, 1.2f, -2.3f, 1, 2.2f, .08f); l.schrift("GLEIS 0", 0, 4.2f, 5.9f, .16f, 0xf4f4f0); l.tafel("GEISTERZUG", 4, 2.32f, -2.2f, .06f, 0xffe090); b.q(0x20242a, 0, 1.3f, 5.95f, 2, 2.6f, .16f); l.q(0x50ff90, 0, 2.8f, 5.85f, .5f, .16f, .05f); for (int s = -1; s <= 1; s += 2) b.q(0x6a4a2c, s * 5, .45f, 5, 2.4f, .1f, .6f).q(0x2a2a30, s * 5 - 1, .2f, 5, .1f, .4f, .5f).q(0x2a2a30, s * 5 + 1, .2f, 5, .1f, .4f, .5f); }
            case BRUNNEN -> { r = .08f; g = .13f; bl = .17f; // Höhle mit Kristallen und Teich
                b.rohr(0x4a4640, 0, -.4f, 0, 9.2f, 0, 9.2f, 28); for (int k = 0; k < 26; k++) { float a = k * MathUtils.PI2 / 26; for (int e = 0; e < 6; e++) b.brocken(z.nextInt(3) == 0 ? 0x5a564e : 0x4a4842, MathUtils.sin(a) * (9.6f - e * e * .22f), .4f + e * 1.05f, MathUtils.cos(a) * (9.6f - e * e * .22f), 1.3f, z); } for (int k = 0; k < 50; k++) { float a = z.nextFloat() * 6.28f, q = (float) Math.sqrt(z.nextFloat()) * 8; b.brocken(0x3c3a36, MathUtils.sin(a) * q, 6.4f + z.nextFloat() * .4f, MathUtils.cos(a) * q, 1.4f, z); }
                int[] kr = {0x50e0ff, 0xb070ff, 0x60ffb0}; for (int k = 0; k < 26; k++) { float a = z.nextFloat() * 6.28f, q = 7 + z.nextFloat() * 1.3f, h = .4f + z.nextFloat() * 1.4f, x = MathUtils.sin(a) * q, y = MathUtils.cos(a) * q; if (y > 5) continue; l.rohr(kr[k % 3], x, 0, y, .2f, h, .02f, 5); l.rohr(kr[k % 3], x + .25f, 0, y + .1f, .12f, h * .6f, .01f, 5); } b.q(0x2a5a78, -4.5f, .02f, -.8f, 3.6f, .06f, 4.6f); for (int k = 0; k < 16; k++) { float a = k * .3927f; b.brocken(0x6a665c, -4.5f + MathUtils.sin(a) * 2.1f, .1f, -.8f + MathUtils.cos(a) * 2.6f, .32f, z); } for (int k = 0; k < 5; k++) l.q(0x80f0ff, -5.4f + k * .45f, .07f, -1.6f + (k * 7 % 5) * .4f, .3f, .02f, .06f);
                b.q(0x6a4424, 3.2f, .35f, -5.8f, 1.5f, .7f, .9f).q(0x7a5430, 3.2f, .85f, -6.05f, 1.5f, .3f, .5f).q(0xd8a840, 3.2f, .5f, -5.33f, .2f, .3f, .05f).q(0xd8a840, 2.6f, .4f, -5.8f, .1f, .82f, .95f).q(0xd8a840, 3.8f, .4f, -5.8f, .1f, .82f, .95f); for (int k = 0; k < 20; k++) b.q(k % 3 == 0 ? 0xf0d060 : 0xe0b030, 2.6f + z.nextFloat() * 1.2f, .74f + z.nextFloat() * .1f, -5.7f + z.nextFloat() * .4f, .1f, .04f, .1f); b.q(0xb89a60, 1.4f, 3.4f, 7.2f, .09f, 6.8f, .09f); l.q(0xe8f4ff, 0, 6.3f, 6.6f, 1.6f, .06f, 1.6f); }
            case ZWERG -> { r = .2f; g = .15f; bl = .1f; // Werkstatt mit Förderband, Zahnrädern und Esse
                for (int k = 0; k < 18; k++) for (int e = 0; e < 14; e++) b.q((k * 3 + e) % 4 == 0 ? 0x7a5a3a : 0x6a4c30, -8.5f + k, -.05f, -6.5f + e, .97f, .1f, .97f); for (int s = -1; s <= 1; s += 2) { b.q(0x7a5236, 0, 2.2f, s * 7.05f, 18, 4.5f, .1f).q(0x7a5236, s * 9.05f, 2.2f, 0, .1f, 4.5f, 14); for (int k = 0; k < 7; k++) b.q(0x4a3020, -8.7f + k * 2.9f, 2.2f, s * 6.95f, .3f, 4.4f, .2f); } b.q(0x5a3c28, 0, 4.45f, 0, 18, .1f, 14); for (int k = 0; k < 5; k++) b.q(0x4a3020, -7 + k * 3.5f, 4.25f, 0, .3f, .3f, 14);
                b.q(0x3a3c42, -.5f, .5f, -3.3f, 13, .16f, 1.3f).q(0x8a5a34, -.5f, .3f, -3.3f, 12.6f, .5f, 1); for (int k = 0; k < 9; k++) b.q(new int[]{0xd0a030, 0xb0b8c0, 0xc86a34}[k % 3], -6 + k * 1.4f, .72f, -3.3f, .4f, .26f, .4f); for (int k = 0; k < 6; k++) { float x = -6.6f + k * 2.6f, y = 2.4f + k % 2 * .9f, q = .7f + k % 3 * .22f; int f = k % 2 == 0 ? 0xc89838 : 0x9a7040; for (int e = 0; e < 12; e++) { float a = e * .5236f; b.q(f, x + MathUtils.sin(a) * q, y + MathUtils.cos(a) * q, -6.8f, .24f, .24f, .16f); } b.q(f, x, y, -6.82f, q * 1.7f, .2f, .12f).q(f, x, y, -6.82f, .2f, q * 1.7f, .12f); }
                b.q(0x5a5652, -8, 1.1f, 2.5f, 2, 2.2f, 3).q(0x4a4642, -8.2f, 3.3f, 2.5f, 1.2f, 2.2f, 1.6f); l.q(0xff7a20, -6.98f, .9f, 2.5f, .06f, .9f, 1.6f).q(0xffd040, -6.95f, .7f, 2.5f, .06f, .4f, 1); for (int k = 0; k < 3; k++) { l.q(0xffd890, -5 + k * 5, 3.5f, 0, .3f, .4f, .3f); b.q(0x2a2420, -5 + k * 5, 3.95f, 0, .05f, .6f, .05f); } b.q(0x6a4424, 6.6f, .5f, 1.4f, 1.6f, 1, 2.4f); for (int k = 0; k < 5; k++) b.rohr(new int[]{0xf0b820, 0xc86a34, 0xd4e0f0, 0xff2a78, 0x3cffa0}[k], 6.6f, 1, .5f + k * .45f, .18f, 1.4f, .18f, 10); l.schrift("ZWERGENWERK", 0, 3.5f, 6.9f, .1f, 0xffd060); b.q(0x20242a, 0, .9f, 6.95f, 1.6f, 1.8f, .16f); }
            case KAESE -> { r = .26f; g = .2f; bl = .08f; int k1 = 0xf0c048, k2 = 0xe4b03c, d = 0xc48a28; // alles aus Käse
                b.q(k2, 0, -.05f, 0, 18, .1f, 14).q(k2, 0, 4.45f, 0, 18, .1f, 14); for (int s = -1; s <= 1; s += 2) b.q(k1, 0, 2.2f, s * 7.05f, 18, 4.5f, .1f).q(k1, s * 9.05f, 2.2f, 0, .1f, 4.5f, 14); for (int k = 0; k < 60; k++) { float q = .25f + z.nextFloat() * .7f, y = .5f + z.nextFloat() * 3.4f; int s = k % 2 * 2 - 1; if (k % 4 < 2) b.rohrX(d, -8 + z.nextFloat() * 16, y, s * 6.98f, q, .05f, false); else b.rohrX(d, s * 8.98f, y, -6 + z.nextFloat() * 12, q, .05f, true); } for (int k = 0; k < 26; k++) { float q = .3f + z.nextFloat() * .5f; b.rohr(d, -8 + z.nextFloat() * 16, .001f, -6 + z.nextFloat() * 12, q, .012f, q, 14); }
                b.q(0xb02a40, 0, .02f, .6f, 2, .04f, 9).q(k1, 0, .35f, -5.4f, 3, .7f, 2).q(0xb02a40, 0, .72f, -5.4f, 1.6f, .06f, 1.4f).q(k2, 0, 1.7f, -6.3f, 1.8f, 2.6f, .4f).q(0xf0d060, 0, 3.1f, -6.3f, .5f, .3f, .3f); for (int s = -1; s <= 1; s += 2) { b.rohr(0xf4e8c0, s * 3, 0, -5, .3f, 3.4f, .3f, 12); l.q(0xffe0a0, s * 3, 3.6f, -5, .3f, .3f, .3f); } b.rohr(0xe8a838, 6.5f, 0, -1.5f, 1.3f, .8f, 1.3f, 24).rohr(0xf6d878, 6.5f, .8f, -1.5f, 1.2f, .82f, 1.2f, 24).rohr(0xd89028, 6.5f, .82f, -1.5f, .9f, 1.5f, .9f, 20); for (int k = 0; k < 4; k++) b.rohr(k % 2 == 0 ? 0xe8b040 : 0xd89a30, -6.7f, k * .5f, -.6f, 1.1f, k * .5f + .48f, 1.1f, 20); l.schrift("KÖNIGREICH EMMEN", 0, 3.4f, 6.9f, .09f, 0xa02838); b.q(0x7a5020, 0, 1, 6.95f, 1.8f, 2, .16f); l.q(0xfff0c0, 0, 4.3f, 1, 2, .06f, 2); }
            case RAUM -> { r = .1f; g = .1f; bl = .12f; // Rohbau der Welt: Schachbrett, Drahtgitter, halbfertige Dinge
                for (int k = 0; k < 18; k++) for (int e = 0; e < 14; e++) b.q((k + e) % 2 == 0 ? 0xe020c0 : 0x101014, -8.5f + k, -.05f, -6.5f + e, 1, .1f, 1); for (int s = -1; s <= 1; s += 2) { b.q(0x0c0c12, 0, 2.2f, s * 7.05f, 18, 4.5f, .1f).q(0x0c0c12, s * 9.05f, 2.2f, 0, .1f, 4.5f, 14); for (int k = 0; k < 19; k++) l.q(0x208a60, -9 + k, 2.2f, s * 6.98f, .02f, 4.4f, .02f); for (int e = 0; e < 5; e++) l.q(0x208a60, 0, .2f + e, s * 6.98f, 18, .02f, .02f).q(0x208a60, s * 8.98f, .2f + e, 0, .02f, .02f, 14); for (int k = 0; k < 15; k++) l.q(0x208a60, s * 8.98f, 2.2f, -7 + k, .02f, 4.4f, .02f); } b.q(0x0c0c12, 0, 4.45f, 0, 18, .1f, 14);
                b.q(0x2a2c34, 0, .55f, -5.5f, 6, 1.1f, 1.8f).q(0x3a3e48, 0, 1.12f, -5.5f, 6.1f, .06f, 1.9f); for (int k = 0; k < 8; k++) { b.q(0x101114, -2.6f + k * .74f, 1.17f, -5.4f, .1f, .04f, 1.1f).q(0xd8dce0, -2.6f + k * .74f, 1.24f, -5.7f + (k * 5 % 7) * .12f, .3f, .1f, .14f); l.q(k % 2 == 0 ? 0x40ff90 : 0xff50a0, -2.6f + k * .74f, 1.18f, -4.75f, .1f, .04f, .06f); } l.schrift("404", 0, 2.4f, -6.9f, .3f, 0xff40c0); l.schrift("NICHTS GEFUNDEN", 0, 1.7f, -6.9f, .07f, 0x40ff90);
                b.q(0xf4f4f0, -8.7f, 1.8f, .5f, .1f, 2, 3.4f).q(0x2a2c30, -8.75f, 1.8f, .5f, .1f, 2.2f, 3.6f).q(0x4a4e58, -7.8f, .4f, .5f, 1, .8f, 3.6f); for (int k = 0; k < 5; k++) b.q(new int[]{0x30363e, 0xc04030, 0x3070c0}[k % 3], -8.62f, 2.5f - k * .3f, .3f + (k % 2) * .2f, .03f, .1f, 2.2f - k * .3f); b.q(0xb0b4bc, 6, .7f, -1, 1.6f, .5f, 3.4f).q(0xb0b4bc, 6, 1.15f, -1.2f, 1.3f, .4f, 1.6f); for (int k = 0; k < 4; k++) l.q(0xffffff, 6 + (k % 2 * 2 - 1) * .75f, .35f, -1 + (k / 2 * 2 - 1) * 1.1f, .04f, .6f, .6f); l.schrift("AUTO V0", 6, 2, -1, .06f, 0xffffff); b.q(0x9a9aa0, 5.6f, .5f, 3.6f, .5f, 1, .3f).q(0xffffff, 5.6f, 1.25f, 3.6f, .4f, .4f, .4f).q(0x9a9aa0, 7, .5f, 3.6f, .5f, 1, .3f).q(0xffffff, 7, 1.25f, 3.6f, .4f, .4f, .4f); b.q(0x20242a, 0, 1.2f, 6.95f, 1.8f, 2.4f, .16f); l.q(0x50ff90, 0, 2.6f, 6.85f, .5f, .16f, .05f); }
            default -> { r = .12f; g = .17f; bl = .19f; // Raumschiff mit Jasstisch
                b.rohr(0x3a4450, 0, -.3f, 0, 9, 0, 9, 36); for (int k = 0; k < 3; k++) l.rohr(0x30e0c0, 0, .005f + k * .001f, 0, 8.4f - k * 2.6f, .012f, 8.4f - k * 2.6f, 36).rohr(0x3a4450, 0, .008f + k * .002f, 0, 8.25f - k * 2.6f, .016f, 8.25f - k * 2.6f, 36); for (int k = 0; k < 36; k++) { float a = k * MathUtils.PI2 / 36, c = (k + 1) * MathUtils.PI2 / 36; for (int e = 0; e < 6; e++) { float t0 = e / 6f * 1.45f, t1 = (e + 1) / 6f * 1.45f, r0 = MathUtils.cos(t0) * 9, r1 = MathUtils.cos(t1) * 9, y0 = MathUtils.sin(t0) * 5, y1 = MathUtils.sin(t1) * 5; b.farbe((k + e) % 2 == 0 ? 0x5a6878 : 0x4e5c6c).viereck(MathUtils.sin(c) * r0, y0, MathUtils.cos(c) * r0, MathUtils.sin(a) * r0, y0, MathUtils.cos(a) * r0, MathUtils.sin(a) * r1, y1, MathUtils.cos(a) * r1, MathUtils.sin(c) * r1, y1, MathUtils.cos(c) * r1); } if (k % 3 == 0) l.q(k % 2 == 0 ? 0x80ffe0 : 0xffb0ff, MathUtils.sin(a) * 8.5f, 1.8f, MathUtils.cos(a) * 8.5f, .3f, .3f, .3f); } l.rohr(0xc0fff0, 0, 4.7f, 0, 1.6f, 4.8f, 1.6f, 20);
                b.rohr(0x8a94a0, 0, 0, 0, .4f, .7f, .25f, 14).rohr(0x1c6a40, 0, .7f, 0, 1.2f, .8f, 1.2f, 24); for (int k = 0; k < 9; k++) b.q(k % 2 == 0 ? 0xf4f0e4 : 0xe0b030, -.5f + k % 3 * .4f, .82f, -.4f + k / 3 * .4f, .16f, .02f, .24f); b.q(0x5a4a8a, 0, .25f, 2.1f, .5f, .5f, .5f); for (int s = -1; s <= 1; s += 2) { b.q(0x2a3440, s * 5.4f, .6f, -4.6f, 2.4f, 1.2f, 1); l.q(0x60ffd0, s * 5.4f, 1.24f, -4.6f, 2, .06f, .6f); } l.schrift("STÖCK WYS STICH", 0, 3.2f, -6.6f, .1f, 0x80ffe0); l.rohr(0x80fff0, 0, .02f, 6.4f, 1.1f, .04f, 1.1f, 20); }
        }
        raum = new ModelInstance(b.modell(Bau.matt())); Glanz.draussen(raum); for (var q : raum.materials) q.set(ColorAttribute.createEmissive(r, g, bl, 1)); raumL = l.fertig(); gebaut = i;
    }

    // ---------------------------------------------------------------- Bild
    private final ModelInstance[] ding = new ModelInstance[N]; @SuppressWarnings("unchecked") private final Array<ModelInstance>[] dingL = new Array[N]; private ModelInstance kegel, schiff;
    private void aussen() {
        java.util.Random z = new java.util.Random(4);
        for (int i = 0; i < N; i++) { Bau b = new Bau(); Lichter l = new Lichter(); switch (i) {
            case GLEIS -> { b.q(0x2e3238, 0, .15f, 0, .6f, .3f, .6f).q(0x2e3238, 0, 1.5f, 0, .16f, 2.7f, .16f).q(0x2e3238, 0, 3.1f, 0, 1.1f, 1.1f, .3f); for (int s = -1; s <= 1; s += 2) { b.q(0xf4f2ea, 0, 3.1f, s * .155f, .94f, .94f, .02f); for (int k = 0; k < 12; k++) { float a = k * MathUtils.PI / 6; b.q(0x16181c, MathUtils.sin(a) * .39f, 3.1f + MathUtils.cos(a) * .39f, s * .17f, .05f, .09f, .02f); } b.q(0x16181c, 0, 3.24f, s * .175f, .05f, .3f, .02f).q(0x16181c, s * .12f, 3.1f, s * .175f, .26f, .05f, .02f).q(0xd03028, 0, 3.02f, s * .18f, .03f, .34f, .02f).q(0xd03028, 0, 2.86f, s * .18f, .1f, .1f, .02f); } }
            case BRUNNEN -> { for (int k = 0; k < 14; k++) { float a = k * MathUtils.PI2 / 14; for (int e = 0; e < 3; e++) b.brocken((k + e) % 3 == 0 ? 0x8a847a : 0x9c958a, MathUtils.sin(a) * 1.05f, .16f + e * .3f, MathUtils.cos(a) * 1.05f, .27f, z); } b.rohr(0x10181e, 0, .2f, 0, .9f, .5f, .9f, 14); for (int s = -1; s <= 1; s += 2) b.q(0x6a4424, s * 1.05f, 1.4f, 0, .16f, 2, .16f); b.q(0x7a5230, 0, 2, 0, 2.3f, .14f, .14f).q(0xb89a60, 0, 1.6f, 0, .05f, .8f, .05f).q(0x8a5a34, 0, 1.1f, 0, .34f, .34f, .34f); for (int s = -1; s <= 1; s += 2) b.farbe(0x8a3a2a).viereck(-1.4f, 2.3f, s * 1.1f, 1.4f, 2.3f, s * 1.1f, 1.4f, 3.1f, 0, -1.4f, 3.1f, 0).viereck(1.4f, 2.3f, s * 1.1f, -1.4f, 2.3f, s * 1.1f, -1.4f, 3.1f, 0, 1.4f, 3.1f, 0); }
            case ZWERG -> { b = zwergBau(0xd03a30); b.q(0x8a5a34, .3f, .45f, .1f, .05f, .9f, .05f).q(0x9aa0a8, .3f, .9f, .1f, .3f, .08f, .06f); }
            case KAESE -> { b.rohr(0xe8a838, 0, 0, 0, 1.6f, 2.4f, 1.6f, 26).rohr(0xf6d878, 0, 2.4f, 0, 1.5f, 2.43f, 1.5f, 26); for (int k = 0; k < 20; k++) { float a = z.nextFloat() * 6.28f, h = .3f + z.nextFloat() * 1.8f, q = .1f + z.nextFloat() * .16f; b.q(0xb87a20, MathUtils.sin(a) * 1.57f, h, MathUtils.cos(a) * 1.57f, q * 2, q * 2, q * 2); } b.q(0xb87a20, 0, .5f, 1.5f, .6f, 1, .2f); }
            case RAUM -> { for (int k = 0; k < 4; k++) for (int e = 0; e < 4; e++) l.q((k + e) % 2 == 0 ? 0xff20d0 : 0x101014, -.45f + k * .3f, .03f, -.45f + e * .3f, .3f, .03f, .3f); }
            default -> { for (int k = 0; k < 40; k++) { float a = k * MathUtils.PI2 / 40, c = (k + 1) * MathUtils.PI2 / 40; for (float[] q : new float[][]{{10.5f, 12}, {5.6f, 7}, {0, 2.6f}}) b.farbe(0xf4dc90).viereck(MathUtils.sin(a) * q[1], .17f, MathUtils.cos(a) * q[1], MathUtils.sin(c) * q[1], .17f, MathUtils.cos(c) * q[1], MathUtils.sin(c) * q[0], .17f, MathUtils.cos(c) * q[0], MathUtils.sin(a) * q[0], .17f, MathUtils.cos(a) * q[0]); } for (int k = 0; k < 6; k++) { float a = k * MathUtils.PI2 / 6; b.rohr(0xf4dc90, MathUtils.sin(a) * 9, .07f, MathUtils.cos(a) * 9, 1.1f, .18f, 1.1f, 18); } for (int k = 0; k < 3; k++) { b.ort(0, 0, 0, k * 60); b.q(0xf4dc90, 0, .14f, 0, .8f, .04f, 21); } b.ort(); }
        } ding[i] = Glanz.draussen(new ModelInstance(b.leer() ? new Bau().q(0x101014, 0, -.2f, 0, .1f, .1f, .1f).modell(Bau.matt()) : b.modell(Bau.matt()))); dingL[i] = l.fertig(); }
        Bau b = new Bau(); b.rohr(0x90ffe0, 0, 0, 0, 3, 40, .8f, 20); kegel = new ModelInstance(b.modell(Bau.glas(.22f))); for (var q : kegel.materials) q.set(ColorAttribute.createEmissive(.4f, .9f, .8f, 1)); Bau s = new Bau(); s.rohr(0x8a98a8, 0, 0, 0, 2, 1.2f, 7, 28).rohr(0xa8b4c0, 0, 1.2f, 0, 7, 2.2f, 3, 28).rohr(0x60d0c0, 0, 2.2f, 0, 2.6f, 3.6f, 1, 18); schiff = new ModelInstance(s.modell(Bau.matt())); for (var q : schiff.materials) q.set(ColorAttribute.createEmissive(.15f, .3f, .3f, 1));
    }
    private void teil(RenderContext ctx, ModelInstance q, float x, float y, float z, float grad) { q.transform.setToTranslation(x, y, z).rotate(Vector3.Y, grad); ctx.batch.render(q, ctx.env); }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (w.city.fremd != null) return; var t = ctx.batch;
        if (drin >= 0) { if (gebaut != drin) bauen(drin); float x = tuer[drin].x, z = tuer[drin].z; teil(ctx, raum, x, KY, z, 0); for (ModelInstance q : raumL) teil(ctx, q, x, KY, z, 0); t.flush();
            for (Wicht i : wichte) { float a = uhr * 2.4f + i.takt; switch (i.art) { case 1 -> { float s = i.takt * 1.7f + uhr * (.5f + i.takt % 1 * .3f) * (i.takt % 2 > 1 ? 1 : -1), dir = i.takt % 2 > 1 ? 1 : -1; i.m.transform.setToTranslation(x + MathUtils.sin(s) * i.r * 1.15f, KY + Math.abs(MathUtils.sin(uhr * 9 + i.takt)) * .05f, z + .6f + MathUtils.cos(s) * i.r * .75f).rotateRad(Vector3.Y, s + dir * MathUtils.HALF_PI); } case 2 -> i.m.transform.setToTranslation(x + i.x, KY + i.y, z + i.z).rotate(Vector3.Y, i.yaw).rotate(Vector3.X, Math.max(0, MathUtils.sin(a * 2.6f)) * 16); default -> i.m.transform.setToTranslation(x + i.x, KY + i.y + MathUtils.sin(a) * .02f, z + i.z).rotate(Vector3.Y, i.yaw + MathUtils.sin(a * .4f) * 9); } t.render(i.m, ctx.env); t.flush(); } return; }
        if (w.city.keller != null) return; if (ding[0] == null) aussen(); Vector3 c = ctx.cam.position;
        for (int i = 0; i < N; i++) { float d = Vector3.dst2(tuer[i].x, 0, tuer[i].z, c.x, 0, c.z); if (d > (i == KREIS ? 380 * 380 : 150 * 150)) continue; Vector3 o = tuer[i]; float y = o.y + (i == RAUM ? w.groundHeight(o.x, o.z, o.y + 1) - o.y : 0); teil(ctx, ding[i], o.x, y, o.z, dreh[i] * MathUtils.radiansToDegrees); if (i != RAUM || uhr % 1.9f < 1.5f || MathUtils.sin(uhr * 40) > 0) for (ModelInstance q : dingL[i]) teil(ctx, q, o.x + (i == RAUM && uhr % 3.1f < .15f ? .2f : 0), y, o.z, dreh[i] * MathUtils.radiansToDegrees); t.flush(); if (kennt(i) && d < 40 * 40) { ch.blockcity.missions.MarkerRenderer.get().groundRing(ctx, o.x, y + .1f, o.z, i == KAESE ? 2.4f : 1.7f, GOLD); } }
        if (strahl > 0) { Vector3 o = tuer[KREIS]; float k = Math.min(1, (3.2f - strahl) * .9f); teil(ctx, schiff, o.x, o.y + 40 + (1 - k) * 60, o.z, uhr * 50); t.flush(); if (k >= 1) { teil(ctx, kegel, o.x, o.y, o.z, uhr * 20); t.flush(); } }
    }
    public static void install(GameScreen s) { s.hud.overlays.add(get(s.world)); }
    @Override public void draw(GameWorld world, Hud hud) { if (dunkel > 0) hud.box(0, 0, hud.W(), hud.H(), drin == KREIS || strahl > 0 ? .7f : 0, drin == KREIS || strahl > 0 ? 1 : 0, drin == KREIS || strahl > 0 ? .9f : 0, dunkel > .5f ? (1 - dunkel) * 2 : dunkel * 2); }
    /** Nur für Tests: Nummer stellt mich davor, rein geht hinein, raus wieder hinaus. */
    public String debug(String a, int i) { switch (a) { case "rein" -> { w.wantedLevel = 0; hinein(i); } case "raus" -> hinauf(drin); default -> { Vector3 o = tuer[i]; float s = i == KREIS ? 16 : 4.5f; w.player.pos.set(o.x + MathUtils.sin(dreh[i]) * s, 0, o.z + MathUtils.cos(dreh[i]) * s); w.player.pos.y = w.groundHeight(w.player.pos.x, w.player.pos.z, o.y + 3); w.player.yaw = w.camera.yaw = dreh[i] + MathUtils.PI; w.camera.snapTo(w); } } return "[GEHEIM] " + a + " " + i + " drin " + drin + " " + w.player.pos + " gefunden " + anzahl(); }
}
