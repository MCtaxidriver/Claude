package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.activities.PhoneApp;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Player;
import ch.blockcity.minigames.Sites;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.Glanz;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Der Schweizer Dorfplatz: Miniatur Schweiz mit fahrendem Zug, Schwingen im Sägemehl, Apfelschuss, Steinstossen, Alphorn mit Kühen,
 * Fondue und ein paar Dinge, die man nur hier versteht. Am Abend gibt es ein Feuerwerk wie am ersten August.
 */
public final class Heimat implements GameSystem, Hud.Overlay {
    public static final String PREFS = "blockcity-heimat";
    private static final int SCHWINGEN = 1, APFEL = 2, STEIN = 3;
    private static final Color GOLD = new Color(1, .85f, .3f, 1), GRUEN = new Color(.5f, 1, .5f, 1), ROT = new Color(1, .6f, .4f, 1);
    /** Dinge zum Anschauen: Platz, Name und Text. */
    private static final float[][] PLATZ = {{0, 5.6f}, {-5.2f, -23}, {-7.5f, -3.2f}, {23.5f, -14}, {6.2f, -23}, {-9.5f, 2.6f}, {4.4f, 3.6f}, {-4.4f, 3}};
    private static final String[] DING = {"MINIATUR", "BRIEFKASTEN", "WASCHPLAN", "SAMMELSTELLE", "SACKMESSER", "SCHOGGI", "WEGWEISER", "UHR"};
    private static final String[] TEXT = {
            "Die ganze Schweiz auf 22 Metern. In der echten ist auch nicht viel mehr Platz.",
            "Zwei Schlitze: A-Post und B-Post. B-Post kommt auch an, einfach mit mehr Demut.",
            "Waschküchenplan: Du bist am Donnerstag dran. In drei Wochen. Flusensieb reinigen!",
            "Offen am Dienstag von 14:00 bis 14:07. Weissglas, Grünglas und Braunglas bitte trennen. Wir sehen dich.",
            "Klinge, Säge, Zapfenzieher, Zahnstocher. Und ein Haken, von dem niemand weiss, wofür er ist.",
            "Milchschokolade, 1,2 Tonnen. Bitte nicht ablecken. Das Schild steht nicht ohne Grund hier.",
            "Gipfel: 3 Std. 40 Min. Für Einheimische. Für alle anderen: Beizli, 5 Min.",
            "Der Zug fährt um 14:02. Um 14:03 schaut man sich vorwurfsvoll an."};
    private static final String[] GEGNER = {"Werni vom Dorf", "Köbi Chnebelbart", "Hänsu Heugabel", "Res der Fels", "Der Böse Fritz"}, ZUG = {"KURZ", "BRIENZER", "HÜFTER", "ÜBERSPRUNG", "GAMMEN"};
    private static final int[] PREIS = {200, 400, 800, 1500, 5000};
    private static final float RX = -15, RZ = -13, AX = 15, AZ = -21.5f, PX = 15, PZ = -7, SX = -21, SZ = 2.5f, HX = 15.5f, HZ = 3.4f, FX = 9, FZ = -2.6f;

    private final GameWorld w;
    private final Vector3 ort = new Vector3(), v = new Vector3();
    private boolean da;
    private int gesehen, rang; private float weit;
    // laufendes Spiel
    private int spiel, runde, gut, schlecht, zug; private float uhr, takt, ziel, breite, tempo, pause, ersterWert, wurf, faellt; private boolean gewonnen, warten;
    private String meldung = "";
    // Bilder
    private ModelInstance platz, licht, wagen, lok, gondel, stein, bolzen, apfel, kuh, kopf, gegner, puppe;
    private final ModelInstance[] funken = new ModelInstance[5];
    private final float[][] rakete = new float[8][6]; private float naechste;
    private final float[][] kuehe = {{16, 14, 0, 16, 14}, {21, 18, 2, 21, 18}, {23, 11, 4, 23, 11}}; private float lockt, ruhe;

    public static Heimat get(GameWorld w) { return w.system(Heimat.class); }
    public Vector3 ort() { return da ? ort : null; }

    public Heimat(GameWorld w) {
        this.w = w; CityMap m = w.city; float[] o = new float[2];
        int px = CityMap.cellOf(m.playerSpawn.x), pz = CityMap.cellOf(m.playerSpawn.z);
        for (int[] g : new int[][]{{px - 20, pz + 40}, {px + 50, pz - 20}, {640, 420}, {600, 400}, {420, 520}, {540, 460}, {645, 610}, {820, 230}, {240, 600}}) {
            if (!Sites.find(m, CityMap.cellCenter(g[0]), CityMap.cellCenter(g[1]), 7, 7, 1, 150, -1, o)) continue;
            float tief = 1e9f, hoch = -1e9f;
            for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) { float h = w.groundHeight(o[0] + i * 9, o[1] + j * 9, 0); tief = Math.min(tief, h); hoch = Math.max(hoch, h); }
            if (hoch - tief > .5f) continue;
            da = true; break;
        }
        if (System.getenv("BLOCKCITY_SCENARIO") != null) System.out.println("[HEIMAT] " + da + " " + CityMap.cellOf(o[0]) + "," + CityMap.cellOf(o[1]));
        if (!da) return;
        Sites.belegen(m, o, 7, 7, false);
        ort.set(o[0], 0, o[1]); ort.y = Sites.ground(w, ort.x, ort.z) - .06f;
        m.pois.add(new CityMap.PointOfInterest("museum", "Schweizer Dorfplatz", ort.x, ort.z - 26.5f));
        fest(-13.3f, 7, 9.3f, 24.3f, .9f); fest(-6, 11, 2.5f, 20, 7); fest(FX - 2.6f, -1.6f, FX + 2.6f, 2.6f, 3); // Miniatur mit Berg, Fonduehütte
        fest(12.6f, 5.6f, 26.4f, 5.8f, 1.2f); fest(12.6f, 24.4f, 26.4f, 24.6f, 1.2f); fest(12.6f, 5.6f, 12.8f, 24.6f, 1.2f); fest(26.2f, 5.6f, 26.4f, 24.6f, 1.2f); // Weide
        fest(PX - .5f, PZ - .4f, PX + .5f, PZ + .4f, 2); fest(PX - 3, PZ + 1.6f, PX + 3, PZ + 2, 3);
        fest(23, -13, 26.5f, -7, 2); fest(-6, -23.9f, -4.4f, -23.4f, 1.6f); fest(5.4f, -25, 8.4f, -24, 5); fest(-11.5f, 3.4f, -7.5f, 4.4f, 2.4f); fest(3.2f, -10.4f, 3.6f, -10, 9);
        for (int s = -1; s <= 1; s += 2) fest(s * 3.4f - .3f, -26.8f, s * 3.4f + .3f, -26.2f, 4);
        Preferences p = prefs();
        if (p != null) { gesehen = p.getInteger("gesehen", 0); rang = p.getInteger("rang", 0); weit = p.getFloat("weit", 0); }
    }
    private void fest(float x0, float z0, float x1, float z1, float h) { w.city.fest(ort.x + x0, ort.y, ort.z + z0, ort.x + x1, ort.y + h, ort.z + z1); }
    private static Preferences prefs() { try { return Gdx.app != null ? Gdx.app.getPreferences(Worlds.prefs(PREFS)) : null; } catch (Throwable t) { return null; } }
    private void merken() { Preferences p = prefs(); if (p == null) return; p.putInteger("gesehen", gesehen); p.putInteger("rang", rang); p.putFloat("weit", weit); p.flush(); }

    // ---------------------------------------------------------------- Ablauf
    @Override public void update(GameWorld world, float dt) {
        if (!da) return;
        uhr += dt; if (ruhe > 0) ruhe -= dt; if (lockt > 0) lockt -= dt;
        Player p = w.player;
        float weg = Vector3.dst2(p.pos.x, 0, p.pos.z, ort.x, 0, ort.z);
        if (weg < 260 * 260) { feuerwerk(dt); weide(dt, p.pos.x - ort.x, p.pos.z - ort.z); }
        if (spiel != 0) { if (p.dead || p.vehicle != null || w.wantedLevel > 0) schluss(); else spielen(p, dt); return; }
        if (weg > 40 * 40 || p.dead || p.vehicle != null || w.wantedLevel > 0 || Math.abs(p.pos.y - ort.y) > 2 || MenuUi.isOpen()) return;
        float x = p.pos.x - ort.x, z = p.pos.z - ort.z;
        if (nah(x, z, RX, RZ, 4.5f)) { if (tippe("SCHWINGEN")) starten(SCHWINGEN); return; }
        if (nah(x, z, AX, AZ, 2.6f)) { if (tippe("ARMBRUST")) starten(APFEL); return; }
        if (nah(x, z, SX, SZ, 2.4f)) { if (tippe("STEINSTOSSEN")) starten(STEIN); return; }
        if (nah(x, z, HX, HZ, 2)) { if (ruhe <= 0 && tippe("ALPHORN")) { ruhe = 8; lockt = 14; AudioSystem.play(w, "alphorn", 1); w.toast("Das Echo kommt zurück. Die Kühe auch.", 4, GOLD); bonus(1 << 20, 200); } return; }
        if (nah(x, z, FX, FZ, 2)) { if (tippe("FONDUE")) fondue(); return; }
        if (ruhe > 0) return;
        for (int i = 0; i < PLATZ.length; i++) if (nah(x, z, PLATZ[i][0], PLATZ[i][1], 1.9f)) { if (tippe(DING[i])) { ruhe = 1; w.toast(TEXT[i], 6); AudioSystem.play(w, "click", .8f); bonus(1 << i, 150); } return; }
    }
    private static boolean nah(float x, float z, float a, float b, float r) { return (x - a) * (x - a) + (z - b) * (z - b) < r * r; }
    private boolean tippe(String knopf) { w.player.claimAction(knopf); if (!w.controls.actionPressed) return false; w.controls.actionPressed = false; return true; }
    private void bonus(int bit, int geld) {
        if ((gesehen & bit) != 0) return;
        gesehen |= bit; w.addMoney(geld, null);
        if ((gesehen & 255) == 255 && (gesehen & 1 << 21) == 0) { gesehen |= 1 << 21; w.addMoney(4000, null); w.toast("Alles gesehen! Du bist jetzt ehrenhalber eingebürgert. CHF 4000", 6, GRUEN); }
        merken();
    }
    private void fondue() {
        if (!w.spendMoney(24, "Fondue")) { w.toast("Ein Fondue kostet CHF 24. Leitungswasser auch.", 3, ROT); return; }
        w.player.health = w.player.maxHealth;
        AudioSystem.play(w, "pickup", 1);
        int g = MathUtils.random(5);
        if (g == 0) { w.toast("Brot im Caquelon verloren! Du zahlst eine Runde: CHF 40", 4, ROT); w.addMoney(-Math.min(40, Math.max(0, w.money)), "Runde Kirsch"); }
        else w.toast(new String[]{"", "Moitié-moitié. Gesundheit wieder voll.", "Immer schön in Achterform rühren. Gesundheit voll.", "Dazu Weisswein oder Tee. Nie Wasser! Gesundheit voll.", "Die Kruste am Boden ist das Beste. Gesundheit voll.", "Der Pullover riecht jetzt drei Wochen danach. Gesundheit voll."}[g], 4, GRUEN);
        bonus(1 << 22, 100);
    }

    // ---------------------------------------------------------------- Spiele: Der Zeiger läuft hin und her, ich tippe im richtigen Moment
    private void starten(int s) {
        spiel = s; runde = gut = schlecht = 0; meldung = ""; pause = .8f; wurf = -1; faellt = 0; gewonnen = false; warten = false;
        neuerZeiger();
        AudioSystem.play(w, "gong", .8f);
        if (s == SCHWINGEN) w.toast(GEGNER[Math.min(rang, 4)] + " gibt dir die Hand. Drei Züge gewinnen!", 3.5f, GOLD);
        else if (s == APFEL) w.toast("Fünf Schüsse auf den Apfel. Die Puppe ist aus Stroh, zum Glück.", 3.5f, GOLD);
        else w.toast("83,5 Kilo. Zuerst der Anlauf, dann der Stoss.", 3.5f, GOLD);
    }
    private void neuerZeiger() {
        takt = MathUtils.random(6f); ziel = MathUtils.random(.22f, .78f); zug = MathUtils.random(ZUG.length - 1);
        int r = Math.min(rang, 4);
        breite = spiel == SCHWINGEN ? .13f - r * .017f : spiel == APFEL ? .085f - runde * .004f : .5f;
        tempo = spiel == SCHWINGEN ? 2.5f + r * .55f + gut * .3f : spiel == APFEL ? 2.4f + runde * .15f : 3.1f;
        if (spiel == STEIN) ziel = .5f;
    }
    private float zeiger() { return .5f + .5f * MathUtils.sin(takt * tempo); }

    private void spielen(Player p, float dt) {
        var c = w.controls; c.moveX = c.moveY = 0; c.jump = c.fire = false; // beide Hände sind beschäftigt
        kamera(p);
        if (wurf >= 0 && (wurf += dt * (spiel == STEIN ? .8f : 2.6f)) > 1) wurf = 1;
        if (faellt > 0) faellt = Math.max(0, faellt - dt);
        if (pause > 0) { p.claimAction("..."); c.actionPressed = false; if ((pause -= dt) <= 0) { if (warten) { schluss(); return; } wurf = -1; meldung = ""; } return; }
        takt += dt;
        p.claimAction("JETZT");
        if (!c.actionPressed && takt < 14) return;
        boolean zuSpaet = !c.actionPressed; c.actionPressed = false;
        float ab = zuSpaet ? 1 : Math.abs(zeiger() - ziel);
        switch (spiel) {
            case SCHWINGEN -> {
                boolean ja = ab < breite;
                if (ja) { gut++; faellt = 1.6f; meldung = ZUG[zug] + "! " + (ab < breite * .4f ? "PLATTWURF" : "GEWONNEN"); } else { schlecht++; p.knockdownTimer = 1.4f; meldung = "DU LIEGST IM SÄGEMEHL"; }
                AudioSystem.play(w, ja ? "schwung_schwer" : "landen", 1);
                pause = 1.9f;
                if (gut >= 3 || schlecht >= 3) {
                    warten = true; gewonnen = gut >= 3; int r = Math.min(rang, 4);
                    if (gewonnen) {
                        boolean neu = rang < 5; w.addMoney(neu ? PREIS[r] : 300, null); AudioSystem.play("mission", .8f, 1);
                        if (neu) rang++;
                        w.toast(!neu ? "Titel verteidigt, CHF 300" : rang == 5 ? "SCHWINGERKÖNIG! Der Muni steht vor deiner Tür, dazu CHF 5000" : "Gewonnen! Du wischst " + GEGNER[r].split(" ")[0] + " das Sägemehl vom Rücken. CHF " + PREIS[r], 6, GRUEN);
                        merken();
                    } else w.toast(GEGNER[r] + " wischt dir das Sägemehl vom Rücken. So will es der Brauch.", 5, ROT);
                } else neuerZeiger();
            }
            case APFEL -> {
                runde++; boolean ja = ab < breite; wurf = 0;
                if (ja) { gut++; meldung = "APFEL GETROFFEN"; } else meldung = ab < breite * 2.2f ? "DAS WAR DAS OHR. TUT STROH WEH?" : zuSpaet ? "EINGESCHLAFEN?" : "DANEBEN. DER VOGT LACHT.";
                AudioSystem.play(w, "dart", 1); pause = 1.7f;
                if (runde >= 5) { warten = true; int geld = gut * 80 + (gut == 5 ? 600 : 0); if (geld > 0) w.addMoney(geld, null); w.toast(gut == 5 ? "Fünf Äpfel! Der Vogt reist freiwillig ab. CHF " + geld : gut + " von 5 Äpfeln, CHF " + geld, 5, gut > 2 ? GRUEN : GOLD); } else neuerZeiger();
            }
            default -> {
                float q = 1 - Math.min(1, ab * 2);
                if (runde == 0) { runde = 1; ersterWert = q; meldung = q > .85f ? "PERFEKTER ANLAUF" : q > .5f ? "GUTER ANLAUF" : "GESTOLPERT"; neuerZeiger(); tempo = 4.2f; pause = .5f; }
                else {
                    float d = Math.round((1.2f + 3 * ersterWert * (.35f + .65f * q)) * 100) / 100f; ziel = d; wurf = 0; pause = 2.8f; warten = true;
                    boolean neu = d > weit; if (neu) { weit = d; merken(); }
                    meldung = String.valueOf(d).replace('.', ',') + " METER"; int geld = Math.round(d * 60) + (neu ? 150 : 0); w.addMoney(geld, null);
                    w.toast((d > 4 ? "Weltklasse! " : d > 3 ? "Stark! " : "Der Rücken meldet sich. ") + (neu ? "Neuer Rekord. " : "") + "CHF " + geld, 5, neu ? GRUEN : GOLD);
                    AudioSystem.play(w, "schwung_schwer", 1);
                }
            }
        }
    }
    /** Test: Zeiger genau aufs Ziel. */
    public void debugTreffen() { takt = (float) Math.asin(MathUtils.clamp((ziel - .5f) * 2, -1, 1)) / tempo; if (takt < 0) takt += MathUtils.PI2 / tempo; System.out.println("[HEIMAT] spiel=" + spiel + " runde=" + runde + " " + gut + ":" + schlecht + " rang=" + rang + " weit=" + weit + " geld=" + w.money); w.controls.actionPressed = spiel != 0 && pause <= 0; }
    private void schluss() { spiel = 0; warten = false; ruhe = 1; w.camera.override = false; w.camera.snapTo(w); }
    private void kamera(Player p) {
        var k = w.camera; k.override = true; k.overrideFov = 58; p.vel.setZero();
        if (spiel == SCHWINGEN) { p.pos.set(ort.x + RX - .75f, p.pos.y, ort.z + RZ); p.yaw = MathUtils.HALF_PI; k.overridePos.set(ort.x + RX + 1, ort.y + 2.4f, ort.z + RZ - 6.4f); k.overrideLook.set(ort.x + RX, ort.y + .9f, ort.z + RZ); }
        else if (spiel == APFEL) { p.pos.set(ort.x + AX, p.pos.y, ort.z + AZ); p.yaw = 0; k.overridePos.set(ort.x + AX + 1.7f, ort.y + 2.2f, ort.z + AZ - 1.5f); k.overrideLook.set(ort.x + PX, ort.y + 1.5f, ort.z + PZ); k.overrideFov = 34; }
        else { p.pos.set(ort.x + SX, p.pos.y, ort.z + SZ); p.yaw = 0; k.overridePos.set(ort.x + SX + 6.2f, ort.y + 2.6f, ort.z + SZ - 1.5f); k.overrideLook.set(ort.x + SX, ort.y + 1, ort.z + SZ + 2.4f); }
    }
    @Override public void draw(GameWorld world, Hud hud) {
        if (spiel == 0 || w.paused) return;
        float W = hud.W(), H = hud.H(), b = W * .46f, x = (W - b) / 2, y = H * .2f, h = H * .045f;
        String t = spiel == SCHWINGEN ? GEGNER[Math.min(rang, 4)].toUpperCase(java.util.Locale.ROOT) + "   DU " + gut + " : " + schlecht : spiel == APFEL ? "SCHUSS " + Math.min(5, runde + (pause > 0 && wurf >= 0 ? 0 : 1)) + " VON 5   TREFFER " + gut : (runde == 0 ? "ANLAUF" : "STOSS") + "   REKORD " + String.valueOf(weit).replace('.', ',') + " M";
        PhoneApp.box(hud, x - H * .01f, y - H * .01f, b + H * .02f, h * 3.2f, .05f, .07f, .1f, .8f);
        hud.drawText(t, W / 2, y + h * 2.7f, .8f, Color.WHITE, 1);
        if (!meldung.isEmpty()) hud.drawText(meldung, W / 2, H * .72f, 1.4f, GOLD, 1);
        if (pause > 0) return;
        PhoneApp.box(hud, x, y, b, h, .2f, .22f, .26f, 1);
        if (spiel == STEIN) for (int i = 0; i < 20; i++) { float q = 1 - Math.abs((i + .5f) / 20 - .5f) * 2; PhoneApp.box(hud, x + i * b / 20, y, b / 20 + 1, h, .8f - .6f * q, .2f + .55f * q, .2f, 1); }
        else { PhoneApp.box(hud, x + (ziel - breite) * b, y, breite * 2 * b, h, .2f, .65f, .3f, 1); PhoneApp.box(hud, x + (ziel - breite * .35f) * b, y, breite * .7f * b, h, .5f, .95f, .4f, 1); }
        PhoneApp.box(hud, x + zeiger() * b - H * .006f, y - h * .3f, H * .012f, h * 1.6f, 1, 1, 1, 1);
        if (spiel == SCHWINGEN) hud.drawText(ZUG[zug], W / 2, y + h * 1.75f, .7f, GOLD, 1);
    }

    // ---------------------------------------------------------------- Kühe und Feuerwerk
    private void weide(float dt, float px, float pz) {
        for (int i = 0; i < kuehe.length; i++) {
            float[] k = kuehe[i];
            if (lockt > 0) { k[3] = 14.5f + i * 2.6f; k[4] = 7.6f; } else if (MathUtils.random() < dt * .08f) { k[3] = MathUtils.random(15f, 24); k[4] = MathUtils.random(9f, 22); }
            float dx = k[3] - k[0], dz = k[4] - k[1], d = (float) Math.sqrt(dx * dx + dz * dz);
            if (d > .3f) { float s = Math.min(d, (lockt > 0 ? 1.9f : .6f) * dt); k[0] += dx / d * s; k[1] += dz / d * s; k[2] = ch.blockcity.entity.Character.lerpAngle(k[2], MathUtils.atan2(dx, dz), Math.min(1, 3 * dt)); }
            else if (lockt > 0) k[2] = ch.blockcity.entity.Character.lerpAngle(k[2], MathUtils.PI, Math.min(1, 3 * dt));
        }
        if (MathUtils.random() < dt * .12f && px * px + pz * pz < 60 * 60) AudioSystem.playAt(MathUtils.randomBoolean(.25f) ? "muh" : "kuhglocke", v.set(ort.x + kuehe[0][0], ort.y + 1, ort.z + kuehe[0][1]), .7f);
    }
    /** Von halb zehn bis halb elf, jeden Abend. Der erste August ist hier immer. */
    private void feuerwerk(float dt) {
        boolean zeit = w.dayTime > 21.5f && w.dayTime < 22.5f;
        if (zeit && (naechste -= dt) < 0) {
            naechste = MathUtils.random(.35f, 1.3f);
            for (float[] r : rakete) if (r[3] <= 0) { r[0] = MathUtils.random(-22f, 22); r[1] = MathUtils.random(26f, 46); r[2] = MathUtils.random(-6f, 24); r[3] = 1; r[4] = MathUtils.random(4); r[5] = MathUtils.random(9f, 15); break; }
        }
        for (float[] r : rakete) if (r[3] > 0) {
            boolean vor = r[3] > .62f; r[3] -= dt * .42f;
            if (vor && r[3] <= .62f) AudioSystem.playAt("explosion_fern", v.set(ort.x + r[0], ort.y + r[1], ort.z + r[2]), .8f);
        }
    }

    // ---------------------------------------------------------------- Bilder
    private void bauen() {
        Bau b = new Bau(), l = new Bau(); int holz = 0x8a5a34, rot = 0xd0201c, weiss = 0xf6f6f2;
        b.q(0x7fae5e, 0, .03f, 0, 55, .06f, 55).q(0xcfc4a8, 0, .07f, -10.5f, 5, .04f, 32).q(0xcfc4a8, 0, .065f, -4, 46, .04f, 4).q(0xcfc4a8, 1, .065f, 5, 50, .04f, 3);
        // Tor aus Holz mit geschnitztem Balken und Geranien
        for (int s = -1; s <= 1; s += 2) { b.q(holz, s * 3.4f, 2, -26.5f, .55f, 4, .55f); for (int i = 0; i < 4; i++) b.q(i % 2 == 0 ? 0xe02838 : 0xe85868, s * 3.4f - .3f + i * .2f, 1.75f, -26.95f, .22f, .22f, .22f); b.q(0x3f8a3c, s * 3.4f, 1.5f, -26.95f, .9f, .3f, .3f); b.q(0x6a4a2c, s * 15.5f, .5f, -26.8f, 23, .14f, .14f).q(0x6a4a2c, s * 15.5f, .95f, -26.8f, 23, .14f, .14f); for (int i = 0; i < 9; i++) b.q(0x6a4a2c, s * (4.8f + i * 2.7f), .55f, -26.8f, .16f, 1.1f, .16f); }
        b.q(holz, 0, 4.1f, -26.5f, 8.4f, .7f, .5f); vierDach(b, 0, 4.45f, -26.5f, 9.4f, 1.3f, 1.8f, 0x6a3a28);
        kreuz(b, 0, 4.1f, -26.78f, .5f);
        // Fahne
        b.rohr(0xd8dce0, 3.4f, 0, -10.2f, .11f, 10.4f, .07f, 8); b.q(rot, 1.7f, 8.9f, -10.2f, 3.2f, 3.2f, .06f).q(weiss, 1.7f, 8.9f, -10.2f, 2, .62f, .09f).q(weiss, 1.7f, 8.9f, -10.2f, .62f, 2, .09f);
        // Schwingplatz: Sägemehl, Bänke, Brunnen
        b.rohr(0x7a5a38, RX, .05f, RZ, 6.1f, .3f, 6, 28).rohr(0xe0bc80, RX, .06f, RZ, 5.6f, .32f, 5.6f, 28); java.util.Random r = new java.util.Random(3);
        for (int i = 0; i < 70; i++) { float a = r.nextFloat() * 6.28f, d = (float) Math.sqrt(r.nextFloat()) * 5.3f; b.q(i % 2 == 0 ? 0xd0a868 : 0xecd098, RX + MathUtils.sin(a) * d, .33f, RZ + MathUtils.cos(a) * d, .3f, .04f, .2f); }
        for (int i = 0; i < 3; i++) for (int k = 0; k < 2; k++) b.q(holz, RX - 4 + i * 4, .35f + k * .45f, RZ + 7.4f + k * .9f, 3.4f, .12f, .6f).q(0x5a3a22, RX - 4 + i * 4, .15f + k * .22f, RZ + 7.4f + k * .9f, 3, .3f + k * .4f, .2f);
        b.q(0x9a9488, RX + 7.5f, .5f, RZ - 3, 1.4f, 1, 2.6f).q(0x4ab0e0, RX + 7.5f, .92f, RZ - 3, 1.1f, .1f, 2.3f).q(0x9a9488, RX + 7.5f, 1.2f, RZ - 4.1f, .4f, 2.2f, .4f).q(0xb8bcc2, RX + 7.5f, 1.6f, RZ - 3.6f, .1f, .1f, .8f);
        // Armbruststand
        b.q(0xb8a888, AX, .08f, -14, 6.4f, .05f, 17).q(holz, AX, .9f, AZ + 1.1f, 3.4f, .14f, .6f).q(holz, AX - 1.5f, .45f, AZ + 1.1f, .2f, .9f, .4f).q(holz, AX + 1.5f, .45f, AZ + 1.1f, .2f, .9f, .4f).q(0x6a4a2c, PX, 1.5f, PZ + 1.8f, 6, 3, .3f);
        for (int i = 0; i < 6; i++) b.q(0xd8b860, PX - 2.5f + i, .5f + (i % 2) * .25f, PZ + 1.3f, .95f, .9f, .6f);
        b.q(holz, AX, 1.25f, AZ + 1.1f, .14f, .12f, 1.1f).q(0x3a3e44, AX, 1.3f, AZ + 1.5f, 1.3f, .06f, .1f);
        // Steinstossen: Sandbahn mit Metermarken
        b.q(holz, SX, .2f, SZ + .9f, 2.6f, .25f, .25f).q(0xe2cf9c, SX, .08f, SZ + 5, 4, .08f, 8); for (int i = 1; i <= 5; i++) { b.q(weiss, SX, .13f, SZ + 1 + i, 4, .03f, .08f); for (int k = 0; k < i; k++) b.q(rot, SX + 2.3f + k * .22f, .3f, SZ + 1 + i, .12f, .5f, .12f); }
        b.q(0x8a8880, SX - 2.6f, .35f, SZ, .8f, .7f, .7f).q(0x9a988e, SX - 2.5f, .3f, SZ + 1.3f, .7f, .6f, .6f);
        // Alphornplatz und Weide
        b.rohr(0xb8b0a0, HX, .06f, HZ - .3f, 1.7f, .16f, 1.7f, 18); for (int i = 0; i < 9; i++) b.rohr(i < 7 ? 0xc89858 : 0xb88040, HX + .6f, 1.45f - i * .15f, HZ + .2f + i * .36f, .05f + i * .012f, 1.5f - i * .15f + .12f, .05f + i * .012f, 7); for (int i = 0; i < 9; i++) b.q(0xc89858, HX + .6f, 1.4f - i * .15f, HZ + .2f + i * .36f, .12f + i * .02f, .12f + i * .02f, .42f); b.q(0xd8a868, HX + .6f, .3f, HZ + 3.5f, .5f, .5f, .3f).q(0x4a2c18, HX + .6f, .3f, HZ + 3.68f, .36f, .36f, .06f);
        b.q(0x5f9a44, 19.5f, .075f, 15, 13.6f, .05f, 19); for (int i = 0; i < 40; i++) b.q(new int[]{0xf0e040, 0xffffff, 0xb060d0, 0x4c8a34}[i % 4], 13.4f + r.nextFloat() * 12.4f, .16f, 6.4f + r.nextFloat() * 17.4f, .12f, .16f, .12f);
        for (int s = 0; s < 2; s++) { for (int k = 0; k < 2; k++) { b.q(0x7a5a38, 19.5f, .5f + k * .45f, 5.7f + s * 18.8f, 13.7f, .1f, .08f); b.q(0x7a5a38, 12.7f + s * 13.6f, .5f + k * .45f, 15.1f, .08f, .1f, 18.9f); } for (int i = 0; i < 6; i++) { b.q(0x7a5a38, 12.7f + i * 2.72f, .6f, 5.7f + s * 18.8f, .14f, 1.2f, .14f); b.q(0x7a5a38, 12.7f + s * 13.6f, .6f, 5.7f + i * 3.76f, .14f, 1.2f, .14f); } }
        b.q(0x9a9488, 24.8f, .3f, 22.6f, 1.8f, .6f, .9f).q(0x4ab0e0, 24.8f, .56f, 22.6f, 1.5f, .08f, .65f);
        // Fonduehütte
        b.q(0x9a6236, FX, 1.4f, .5f, 5, 2.8f, 4).q(0x7a4a28, FX, 1.05f, -1.75f, 3.6f, .14f, .7f).q(0x2a1c12, FX, 1.75f, -1.52f, 3.2f, 1.2f, .06f); vierDach(b, FX, 2.8f, .4f, 6.2f, 1.9f, 5.6f, 0x8a3a2a);
        for (int i = 0; i < 3; i++) { b.q(0x3f8a3c, FX - 1.6f + i * 1.6f, 1.08f, -2.12f, .9f, .24f, .24f); for (int k = 0; k < 3; k++) b.q(0xe02838, FX - 1.9f + i * 1.6f + k * .3f, 1.26f, -2.14f, .2f, .18f, .2f); }
        b.rohr(0xc83028, FX, 1.12f, -1.75f, .26f, 1.4f, .34f, 12).rohr(0xf6d870, FX, 1.36f, -1.75f, .29f, 1.41f, .29f, 12).q(weiss, FX, 2.5f, -1.56f, 2.6f, .5f, .08f).q(0xe8b820, FX - .8f, 2.5f, -1.62f, .5f, .3f, .05f).q(0xe8b820, FX + .8f, 2.5f, -1.62f, .5f, .3f, .05f); kreuz(b, FX, 2.5f, -1.63f, .2f);
        for (int s = -1; s <= 1; s += 2) { b.q(holz, FX + s * 1.4f, .75f, -5.4f, 1.6f, .1f, .8f).q(0x5a3a22, FX + s * 1.4f, .37f, -5.4f, .2f, .74f, .5f); for (int k = -1; k <= 1; k += 2) b.q(holz, FX + s * 1.4f, .42f, -5.4f + k * .75f, 1.6f, .08f, .32f); }
        // Dinge zum Anschauen
        b.q(0xf6c818, -5.2f, 1, -23.65f, 1.2f, 1.1f, .45f).q(0xf6c818, -5.2f, .25f, -23.65f, .2f, .5f, .2f).q(0x20242a, -5.45f, 1.3f, -23.41f, .4f, .07f, .03f).q(0x20242a, -4.95f, 1.3f, -23.41f, .4f, .07f, .03f).q(weiss, -5.45f, 1.05f, -23.41f, .34f, .2f, .03f).q(weiss, -4.95f, 1.05f, -23.41f, .34f, .2f, .03f);
        b.q(0x6a7078, -7.5f, .8f, -2.6f, .1f, 1.6f, .1f).q(weiss, -7.5f, 1.6f, -2.65f, 1.5f, 1.1f, .06f); for (int i = 0; i < 7; i++) for (int k = 0; k < 5; k++) b.q((i * 3 + k * 5) % 4 == 0 ? rot : 0xc8d0d8, -8.1f + i * .2f, 1.95f - k * .17f, -2.7f, .15f, .12f, .03f);
        int[] glas = {0xe8f0f0, 0x3a8a4a, 0x8a5a2a}; for (int i = 0; i < 3; i++) { b.q(0x48525c, 24.8f, .9f, -12 + i * 1.8f, 1.8f, 1.8f, 1.5f).q(glas[i], 23.86f, 1.2f, -12 + i * 1.8f, .06f, .7f, .9f); b.rohr(0x14181c, 23.88f, 1.5f, -12 + i * 1.8f, .01f, 1.51f, .01f, 6); } b.q(weiss, 24.8f, 2.4f, -10.2f, .1f, .7f, 3);
        b.ort(6.9f, 2.6f, -24.5f, 0); b.q(rot, 0, 0, 0, .7f, 3.6f, .5f).q(0xe84038, 0, 0, -.27f, .6f, 3.4f, .05f); kreuz(b, 0, .9f, -.32f, .22f); b.q(0xd8dce2, .75f, 2, 0, .9f, .24f, .08f).q(0xd8dce2, 1.3f, 2.3f, 0, .24f, .7f, .08f).q(0xd8dce2, -.7f, .6f, 0, .8f, .2f, .08f).q(0xd8dce2, -1.2f, .3f, 0, .2f, .8f, .08f).q(0xc8ccd2, 0, 2.4f, .1f, .34f, 1.5f, .08f).q(0xc8ccd2, .5f, -1.2f, 0, .5f, .16f, .1f); b.ort();
        b.ort(-9.5f, 0, 3.9f, 0); b.q(0x9a988e, 0, .3f, 0, 4.2f, .6f, 1.1f); for (int i = 0; i < 6; i++) for (int k = 0; k < 3; k++) { b.q(0x5a2e18, -1.6f + i * .64f, .85f + k * .55f, 0, .6f, .5f, .35f); b.q(0x6e3a20, -1.6f + i * .64f, .85f + k * .55f, -.2f, .44f, .36f, .06f); } b.q(0xb02838, 1.35f, 1.4f, 0, 1.15f, 1.75f, .42f).q(0xe8c860, 1.35f, 1.4f, -.22f, .8f, .3f, .03f).q(0xe4e8ec, .7f, 1.4f, 0, .16f, 1.7f, .4f); b.ort();
        b.q(0x7a7e84, 4.4f, 1.6f, 4.4f, .12f, 3.2f, .12f); for (int i = 0; i < 4; i++) { int s = i % 2 == 0 ? 1 : -1; b.q(0xf6d020, 4.4f + s * .75f, 2.9f - i * .34f, 4.4f, 1.4f, .26f, .06f).q(i == 1 ? weiss : 0x20242a, 4.4f + s * .7f, 2.9f - i * .34f, 4.35f, .9f, .06f, .03f); if (i == 1) b.q(rot, 4.4f + s * 1.35f, 2.9f - i * .34f, 4.35f, .16f, .26f, .04f); }
        b.q(0x3a3e44, -4.4f, 1.5f, 3.9f, .14f, 3, .14f); b.ort(-4.4f, 3.3f, 3.9f, 0); for (int i = 0; i < 16; i++) { float a = i * MathUtils.PI2 / 16; b.q(0x3a3e44, MathUtils.sin(a) * .62f, MathUtils.cos(a) * .62f, 0, .26f, .26f, .24f); if (i % 4 == 0) b.q(0x20242a, MathUtils.sin(a) * .42f, MathUtils.cos(a) * .42f, -.14f, .08f, .08f, .03f); } b.q(weiss, 0, 0, 0, 1.1f, 1.1f, .2f).q(0x20242a, 0, .2f, -.13f, .06f, .42f, .03f).q(0x20242a, .13f, 0, -.13f, .3f, .06f, .03f); b.ort();
        miniatur(b, l, r);
        platz = Glanz.draussen(new ModelInstance(b.modell(Bau.matt()))); licht = new ModelInstance(l.modell(Bau.leuchten(.4f, .34f, .16f)));
        // Bewegliches
        b.q(rot, 0, .3f, 0, .42f, .42f, 1.25f).q(weiss, 0, .36f, 0, .44f, .1f, 1.2f).q(0x2a3038, 0, .4f, 0, .45f, .13f, .9f).q(0x8a8e94, 0, .54f, 0, .36f, .06f, 1.1f); wagen = new ModelInstance(b.modell(Bau.matt()));
        b.q(rot, 0, .32f, 0, .44f, .46f, 1.1f).q(0xffe8a0, 0, .26f, .57f, .28f, .09f, .04f).q(0x2a3038, 0, .44f, .5f, .4f, .14f, .14f).q(weiss, 0, .3f, 0, .46f, .07f, 1); lok = new ModelInstance(b.modell(Bau.matt()));
        b.q(0xe8b820, 0, -.22f, 0, .32f, .3f, .32f).q(0x2a3038, 0, -.18f, 0, .34f, .12f, .34f).q(0x50545a, 0, .02f, 0, .04f, .3f, .04f); gondel = new ModelInstance(b.modell(Bau.matt()));
        b.brocken(0x8a8880, 0, 0, 0, .3f, new java.util.Random(5)); stein = new ModelInstance(b.modell(Bau.matt()));
        b.q(holz, 0, 0, 0, .04f, .04f, .55f).q(0xd8dce0, 0, 0, .3f, .05f, .05f, .08f).q(rot, 0, 0, -.24f, .14f, .02f, .12f); bolzen = new ModelInstance(b.modell(Bau.matt()));
        b.kugel((x, y, z) -> x > .3f ? 0xe84838 : 0xc82820, 0, 0, 0, .14f, .95f, 10, 7, -2).q(0x5a3a22, 0, .16f, 0, .03f, .1f, .03f).q(0x4c9a40, .05f, .18f, 0, .1f, .03f, .06f); apfel = new ModelInstance(b.modell(Bau.matt()));
        b.q(0xe0c070, 0, .95f, 0, .46f, .7f, .28f).q(0x2f6a9a, 0, .92f, 0, .49f, .5f, .31f).q(0xe0c070, 0, 1.5f, 0, .32f, .34f, .3f).q(0x20242a, -.07f, 1.54f, -.16f, .04f, .04f, .02f).q(0x20242a, .07f, 1.54f, -.16f, .04f, .04f, .02f).q(0x8a3a2a, 0, 1.42f, -.16f, .12f, .03f, .02f); for (int s = -1; s <= 1; s += 2) b.q(0xe0c070, s * .34f, 1, 0, .16f, .66f, .18f).q(0x8a6a3a, s * .12f, .3f, 0, .18f, .62f, .2f); puppe = new ModelInstance(b.modell(Bau.matt()));
        int br = 0x9a6a42; b.q(br, 0, 1.05f, 0, .75f, .75f, 1.6f).q(weiss, .1f, 1.15f, .2f, .6f, .6f, .5f).q(br, 0, 1.25f, .75f, .5f, .5f, .3f).q(0xf0b0a0, 0, .66f, -.45f, .34f, .16f, .34f).q(br, 0, 1.1f, -.85f, .08f, .7f, .08f).q(0x5a3a22, 0, .75f, -.87f, .14f, .16f, .12f); for (int s = -1; s <= 1; s += 2) for (int k = -1; k <= 1; k += 2) b.q(k > 0 ? weiss : br, s * .25f, .35f, k * .6f, .18f, .7f, .18f); kuh = new ModelInstance(b.modell(Bau.matt()));
        b.q(br, 0, 0, .22f, .36f, .4f, .5f).q(weiss, 0, -.02f, .4f, .18f, .36f, .2f).q(0xe8b8a8, 0, -.1f, .5f, .32f, .2f, .12f).q(0x20242a, -.17f, .08f, .32f, .04f, .07f, .07f).q(0x20242a, .17f, .08f, .32f, .04f, .07f, .07f).q(0xe8e0c8, -.2f, .28f, .1f, .07f, .2f, .07f).q(0xe8e0c8, .2f, .28f, .1f, .07f, .2f, .07f).q(0xa82820, 0, -.26f, .02f, .42f, .08f, .3f).q(0xd8b040, 0, -.42f, .1f, .22f, .26f, .18f); kopf = new ModelInstance(b.modell(Bau.matt()));
        int[] f = {0xff4040, 0xffffff, 0xffd040, 0x50b0ff, 0x60ff80};
        for (int k = 0; k < 5; k++) { for (int i = 0; i < 90; i++) { float y = 1 - 2 * (i + .5f) / 90, q = (float) Math.sqrt(1 - y * y), a = i * 2.39996f, d = i % 3 == 0 ? .62f : 1; b.q(i % 4 == 0 ? 0xffffff : f[k], MathUtils.sin(a) * q * d, y * d, MathUtils.cos(a) * q * d, .045f, .045f, .045f); } int c = f[k]; funken[k] = new ModelInstance(b.modell(Bau.leuchten((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f))); }
        gegner = new ModelInstance(w.models.get("human")); farbe(gegner, "shirt", 0x6a9ac8); farbe(gegner, "pants", 0xc8a868); farbe(gegner, "skin", 0xe8b890); farbe(gegner, "hair", 0x5a3a20);
    }
    private static void farbe(ModelInstance i, String m, int f) { var a = i.getMaterial(m); if (a != null) a.set(ColorAttribute.createDiffuse((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1)); }
    private static void kreuz(Bau b, float x, float y, float z, float g) { b.q(0xd0201c, x, y, z, g * 1.3f, g * 1.3f, .04f).q(0xf6f6f2, x, y, z - .03f, g * .84f, g * .26f, .03f).q(0xf6f6f2, x, y, z - .03f, g * .26f, g * .84f, .03f); }
    /** Satteldach, First längs X. */
    private static void vierDach(Bau b, float x, float y, float z, float br, float h, float d, int f) { float a = br / 2, c = d / 2; b.farbe(f); b.viereck(x + a, y, z - c, x - a, y, z - c, x - a, y + h, z, x + a, y + h, z); b.viereck(x - a, y, z + c, x + a, y, z + c, x + a, y + h, z, x - a, y + h, z); b.farbe(Bau.heller(f, 1.3f)); b.dreieck(x - a, y, z - c, x - a, y, z + c, x - a, y + h, z); b.dreieck(x + a, y, z + c, x + a, y, z - c, x + a, y + h, z); b.viereck(x - a, y, z - c, x + a, y, z - c, x + a, y, z + c, x - a, y, z + c); }

    // Miniatur: Mitte bei (-2, 15.6), 22 x 17 Meter
    private static final float MX = -2, MZ = 15.6f;
    /** Gleis: ein Oval mit Ausbuchtung um Berg und See. */
    private void gleis(float t, Vector3 aus) { float a = t * MathUtils.PI2; aus.set(MX + MathUtils.sin(a) * 9.3f, .98f + .5f * Math.max(0, MathUtils.sin(a * 1 + 2.4f)), MZ + MathUtils.cos(a) * (6.7f + .5f * MathUtils.sin(a * 2))); }
    private void miniatur(Bau b, Bau l, java.util.Random r) {
        b.q(0x9a9488, MX, .4f, MZ, 22.6f, .8f, 17.3f).q(0x6aa04c, MX, .82f, MZ, 22, .1f, 16.7f);
        // Hügel, Berge und der schiefe Gipfel, den jeder kennt
        berg(b, MX - .5f, MZ + 1.5f, 3.9f, 3.4f, 0x7a8088, .8f); berg(b, MX + 3.4f, MZ + 2.6f, 2.6f, 2.5f, 0x868c94, .7f); berg(b, MX - 4, MZ + 2.8f, 2.7f, 2.2f, 0x808890, .7f); berg(b, MX + 1.4f, MZ - .8f, 1.9f, 1.4f, 0x6a8a58, 9);
        spitze(b, MX - .7f, .86f, MZ + .6f);
        // See mit Schiff und Fontäne
        b.rohr(0xd8cda8, MX - 6.4f, .86f, MZ - 2.6f, 2.8f, .9f, 2.7f, 20).rohr(0x3a98d0, MX - 6.4f, .87f, MZ - 2.6f, 2.5f, .93f, 2.5f, 20).q(0xffffff, MX - 6, 1.02f, MZ - 2.2f, .3f, .14f, .8f).q(0xd0201c, MX - 6, 1.16f, MZ - 2.3f, .16f, .16f, .16f); for (int i = 0; i < 6; i++) b.q(0xe8f8ff, MX - 7.4f + i * .02f, 1 + i * .26f, MZ - 3.6f, .16f - i * .015f, .26f, .16f - i * .015f);
        // Schloss am See
        b.ort(MX - 9.2f, .87f, MZ - 3.2f, 20); b.q(0xb8b0a0, 0, .35f, 0, .9f, .7f, .7f); for (int s = -1; s <= 1; s += 2) b.rohr(0xb8b0a0, s * .5f, 0, .3f, .2f, 1, .2f, 8).rohr(0x8a3a2a, s * .5f, 1, .3f, .28f, 1.45f, 0, 8); b.ort();
        // Dörfer mit Kirche, nachts brennt Licht
        float[][] dorf = {{6.6f, -4.2f}, {-2.4f, -5}, {7.6f, 4.4f}, {-8, 4.6f}};
        for (float[] d : dorf) { for (int i = 0; i < 9; i++) { float x = MX + d[0] + (i % 3 - 1) * .95f + r.nextFloat() * .2f, z = MZ + d[1] + (i / 3 - 1) * .8f + r.nextFloat() * .2f; if (i == 4) { b.q(0xf4f0e4, x, 1.1f, z, .34f, .5f, .6f).q(0xf4f0e4, x, 1.4f, z - .3f, .26f, 1.1f, .26f).rohr(0x7a3a2a, x, 1.95f, z - .3f, .22f, 2.6f, 0, 4); continue; } b.q(new int[]{0xf0e8d4, 0xb07a48, 0xe0d0b0, 0x9a6236}[r.nextInt(4)], x, 1.03f, z, .5f, .34f, .42f); vierDach(b, x, 1.2f, z, .62f, .28f, .56f, 0x8a4030); l.q(0xffe09a, x + .12f, 1.05f, z - .215f, .1f, .1f, .02f); l.q(0xffe09a, x - .12f, 1.05f, z - .215f, .1f, .1f, .02f); } }
        // Viadukt vorne, Gleis rundum
        for (int i = 0; i < 90; i++) { float t = i / 90f; gleis(t, v); float x = v.x, y = v.y, z = v.z; gleis(t + .011f, v); float g = MathUtils.atan2(v.x - x, v.z - z) * MathUtils.radiansToDegrees; b.ort(x, 0, z, g); b.q(0x8a8478, 0, y - .06f, 0, .62f, .08f, .75f).q(0x5a5e64, -.15f, y, 0, .05f, .05f, .75f).q(0x5a5e64, .15f, y, 0, .05f, .05f, .75f); if (y > 1.12f && i % 2 == 0) b.q(0xa89c88, 0, (y + .8f) / 2, 0, .42f, y - .85f, .26f); }
        b.ort();
        // Staumauer, Windrad, Kühe und Tannen
        b.ort(MX + 5.2f, .86f, MZ + 5.8f, -30); for (int i = -3; i <= 3; i++) b.q(0xd0ccc0, i * .4f, .5f, i * i * .05f, .42f, 1, .2f); b.q(0x3a98d0, 0, .4f, 1, 2.6f, .7f, 1.3f); b.ort();
        for (int i = 0; i < 60; i++) { float x = MX - 10 + r.nextFloat() * 20, z = MZ - 7.6f + r.nextFloat() * 15.2f; if (Math.abs(x - MX) < 5.6f && z > MZ - 2.6f && z < MZ + 5 || Vector3.dst2(x, 0, z, MX - 6.4f, 0, MZ - 2.6f) < 9.6f) continue; if (i % 5 == 0) b.q(i % 2 == 0 ? 0x8a5a34 : 0xf4f0e4, x, .97f, z, .12f, .14f, .26f); else b.rohr(0x2f6a34, x, .86f, z, .2f, 1.4f + r.nextFloat() * .25f, 0, 6); }
        b.q(0xc8ccd0, MX + 8.8f, 1.7f, MZ - 6.6f, .08f, 1.7f, .08f); for (int i = 0; i < 3; i++) { float a = i * 2.094f; b.q(0xf4f4f4, MX + 8.8f + MathUtils.sin(a) * .35f, 2.55f + MathUtils.cos(a) * .35f, MZ - 6.7f, .1f + Math.abs(MathUtils.sin(a)) * .5f, .1f + Math.abs(MathUtils.cos(a)) * .5f, .03f); }
        b.q(0x50545a, MX - 7.6f, 1.2f, MZ + 6, .3f, .7f, .3f).q(0x50545a, MX - 4.1f, 3.15f, MZ + 2.8f, .3f, .3f, .3f); for (int i = 0; i < 14; i++) { float t = i / 14f; b.q(0x30343a, MathUtils.lerp(MX - 7.6f, MX - 4.1f, t), MathUtils.lerp(1.55f, 3.35f, t), MathUtils.lerp(MZ + 6, MZ + 2.8f, t), .3f, .03f, .3f); }
    }
    /** Kegel aus Schichten mit Schneekappe ab dem Anteil schnee. */
    private static void berg(Bau b, float x, float z, float rad, float h, int f, float schnee) { int n = 6; for (int i = 0; i < n; i++) { float a = i / (float) n, c = (i + 1) / (float) n; b.rohr(a >= schnee - .17f ? 0xf4f8fc : Bau.heller(f, .9f + i * .04f), x, .86f + h * a, z, rad * (1 - a), .86f + h * c, rad * (1 - c) + .001f, 7 + i % 2); } }
    /** Vierkantiger, leicht gekrümmter Gipfel. */
    private static void spitze(Bau b, float x, float y, float z) {
        float[][] s = {{0, 2.6f, 0}, {2.2f, 1.5f, .05f}, {3.8f, .75f, .18f}, {4.9f, .36f, .42f}, {5.6f, .02f, .8f}};
        for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) { float a = k * MathUtils.HALF_PI + .5f, c = a + MathUtils.HALF_PI; float[] p = s[i], q = s[i + 1]; b.farbe(i > 1 || i == 1 && k % 2 == 0 ? k % 2 == 0 ? 0xf4f8fc : 0xd8e4ee : k % 2 == 0 ? 0x8a9098 : 0x6a7078); b.viereck(x + p[2] + MathUtils.sin(a) * p[1], y + p[0], z + MathUtils.cos(a) * p[1], x + p[2] + MathUtils.sin(c) * p[1], y + p[0], z + MathUtils.cos(c) * p[1], x + q[2] + MathUtils.sin(c) * q[1], y + q[0], z + MathUtils.cos(c) * q[1], x + q[2] + MathUtils.sin(a) * q[1], y + q[0], z + MathUtils.cos(a) * q[1]); }
    }

    public void schatten(ModelBatch batch, Vector3 m, float r) { if (da && platz != null && Vector3.dst2(m.x, 0, m.z, ort.x, 0, ort.z) < (r + 30) * (r + 30)) { platz.transform.setToTranslation(ort); batch.render(platz); } }
    private void setze(ModelInstance i, float x, float y, float z) { i.transform.setToTranslation(ort.x + x, ort.y + y, ort.z + z); }
    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (!da || w.city.fremd != null) return;
        float k = Vector3.dst2(ort.x, 0, ort.z, ctx.cam.position.x, 0, ctx.cam.position.z);
        if (k > 360 * 360) return;
        if (platz == null) bauen();
        platz.transform.setToTranslation(ort); ctx.draw(platz, ort, 42); licht.transform.setToTranslation(ort); if (k < 120 * 120) ctx.draw(licht, ort, 42);
        for (float[] r : rakete) if (r[3] > 0) {
            float t = 1 - r[3];
            if (t < .38f) { setze(bolzen, r[0], r[1] * t / .38f, r[2]); bolzen.transform.rotate(Vector3.X, -90).scl(2.5f); ctx.batch.render(bolzen, ctx.env); }
            else { float q = (t - .38f) / .62f, g = r[5] * (1 - (1 - q) * (1 - q)); ModelInstance f = funken[(int) r[4]]; setze(f, r[0], r[1] - q * q * 5, r[2]); f.transform.scl(g, g, g).rotate(Vector3.Y, r[0] * 20); if (q < .93f) ctx.batch.render(f, ctx.env); }
        }
        if (k > 90 * 90) return;
        for (int i = 0; i < 5; i++) { float t = uhr * .018f - i * .0245f; gleis(t, v); float x = v.x, y = v.y, z = v.z; gleis(t + .008f, v); ModelInstance m = i == 0 ? lok : wagen; setze(m, x, y, z); m.transform.rotate(Vector3.Y, MathUtils.atan2(v.x - x, v.z - z) * MathUtils.radiansToDegrees); ctx.batch.render(m, ctx.env); }
        for (int i = 0; i < 2; i++) { float t = .5f + .46f * MathUtils.sin(uhr * .25f + i * MathUtils.PI); setze(gondel, MathUtils.lerp(MX - 7.6f, MX - 4.1f, t) + i * .2f, MathUtils.lerp(1.5f, 3.3f, t), MathUtils.lerp(MZ + 6, MZ + 2.8f, t)); ctx.batch.render(gondel, ctx.env); }
        for (int i = 0; i < 3; i++) { float[] q = kuehe[i]; float g = q[2] * MathUtils.radiansToDegrees, nick = lockt > 0 ? 8 : 38 + 14 * MathUtils.sin(uhr * .7f + i * 2); setze(kuh, q[0], .08f, q[1]); kuh.transform.rotate(Vector3.Y, g); ctx.batch.render(kuh, ctx.env); setze(kopf, q[0], .08f, q[1]); kopf.transform.rotate(Vector3.Y, g).translate(0, 1.38f, .85f).rotate(Vector3.X, nick); ctx.batch.render(kopf, ctx.env); }
        setze(puppe, PX, 0, PZ); ctx.batch.render(puppe, ctx.env);
        boolean ab = spiel == APFEL && wurf >= .9f && meldung.startsWith("APFEL"); if (!ab) { setze(apfel, PX, 1.81f, PZ); ctx.batch.render(apfel, ctx.env); } else { float q = 1.7f - pause; setze(apfel, PX + q * .8f, 1.81f + q * 1.2f - q * q * 3, PZ + q * 1.5f); ctx.batch.render(apfel, ctx.env); }
        if (spiel == APFEL && wurf >= 0 && wurf < 1) { setze(bolzen, MathUtils.lerp(AX, PX, wurf), MathUtils.lerp(1.4f, 1.8f, wurf) + .15f * MathUtils.sin(wurf * MathUtils.PI), MathUtils.lerp(AZ + 1.4f, PZ, wurf)); ctx.batch.render(bolzen, ctx.env); }
        if (spiel == STEIN) { if (wurf < 0) setze(stein, SX + .12f, 1.95f, SZ + .1f); else { float q = Math.min(1, wurf * 1.5f); setze(stein, SX, 2 * (1 - q) + 2.2f * q * (1 - q) + .28f, SZ + .4f + q * (ziel + .6f)); } ctx.batch.render(stein, ctx.env); }
        // Gegner im Ring: steht da, beugt sich im Kampf vor, liegt nach einem guten Zug auf dem Rücken
        float lieg = faellt > 0 ? Math.min(1, (1.6f - faellt) * 4) : 0; setze(gegner, spiel == SCHWINGEN ? RX + .75f + lieg * .7f : RX + 2.6f, .34f + lieg * .15f, spiel == SCHWINGEN ? RZ : RZ + 2);
        for (String n : new String[]{"armL", "armR"}) { var arm = gegner.getNode(n); if (arm != null) arm.rotation.set(Vector3.X, spiel == SCHWINGEN && lieg == 0 ? -72 : lieg > 0 ? -150 : 0); }
        gegner.calculateTransforms();
        gegner.transform.rotate(Vector3.Y, spiel == SCHWINGEN ? -90 : 200).rotate(Vector3.X, spiel == SCHWINGEN ? lieg > 0 ? -86 * lieg : 14 + 4 * MathUtils.sin(uhr * 5) : 0).scl(1.08f); ctx.batch.render(gegner, ctx.env);
        if (spiel == 0) { MarkerRenderer mr = MarkerRenderer.get(); for (float[] q : new float[][]{{AX, AZ}, {SX, SZ}, {HX, HZ}, {FX, FZ}}) mr.groundRing(ctx, ort.x + q[0], ort.y + .14f, ort.z + q[1], .9f, GRUEN); for (int i = 0; i < PLATZ.length; i++) if ((gesehen & 1 << i) == 0) mr.groundRing(ctx, ort.x + PLATZ[i][0], ort.y + .14f, ort.z + PLATZ[i][1], .7f, GOLD); }
    }
}
