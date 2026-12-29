package ch.blockcity.weltraum;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Alles rund ums All: Start am Raketenplatz, Flug, Mond, Raumstation, UFO und der Weg zurück. */
public final class Weltraum implements GameSystem, Hud.Overlay {
    /** Startplatz auf der Insel Kap in Metern. */
    public static final float KAP_X = CityMap.cellCenter(800), KAP_Z = CityMap.cellCenter(812), UFO_X = KAP_X + 52, UFO_Z = KAP_Z - 6;
    private static final int RUHE = 0, START = 1, FLUG = 2, LANDUNG = 3;
    private static final float START_ZEIT = 9, LANDE_ZEIT = 5.5f;
    private static final Color GRUEN = new Color(.3f, 1, .6f, 1), GELB = new Color(1, .8f, .2f, 1), BLAU = new Color(.45f, .85f, 1, 1), ORANGE = new Color(1, .55f, .15f, 1);

    private final GameWorld w;
    private Mond mond;
    private Station station;
    private Flug flug;
    private Tiefsee meer;
    /** Tauchgang: 1 hinunter, 2 hinauf. Der Platz merkt sich, wo ich eingestiegen bin. */
    private int tauchReise, tauchPlatz;
    /** Truhen, Kraken und Lecks füllen sich erst nach zehn Minuten wieder auf. */
    private static final float PAUSE = 600;
    private float uhr = PAUSE, meerSeit = 0, stationSeit = 0;
    private void ankunftMeer() { boolean neu = uhr - meerSeit >= PAUSE; if (neu) meerSeit = uhr; meer.ankunft(neu); }
    private void ankunftStation() { boolean neu = uhr - stationSeit >= PAUSE; if (neu) stationSeit = uhr; station.ankunft(neu); }
    private ModelInstance steg;
    public int perlen;
    public boolean krakenBesiegt;
    private boolean erklaertMeer;
    private Himmel himmel;
    private final Anzug anzug = new Anzug();
    private final Jetpack jetpack = new Jetpack();
    private int phase;
    private float t, schwarz, blende;
    private boolean zumMond, heim;
    /** Fahrt mit dem UFO: 1 zum Mond, 2 zur Erde. */
    private int ufoReise;
    private Ufo ufo;
    private float kapPause;
    private ModelInstance rakete, flamme, rauch, platz;
    private final float[][] wolken = new float[36][5];
    private final Array<Alien> aliens = new Array<>();
    private final float[][] plasma = new float[24][7];
    private ModelInstance kugel;
    private boolean erklaertMond, erklaertStation;

    // Fortschritt, SaveSystem schreibt ihn mit dem Spielstand
    public int kristalle, stationRekord, kraterMs, golfRekord;
    public boolean ufoMein;
    private static Weltraum jetzt;
    /** War ich schon einmal im All unterwegs und habe etwas mitgebracht? */
    public static boolean warOben() { Weltraum a = jetzt; return a != null && (a.kristalle != 0 || a.kraterMs > 0 || a.golfRekord > 0 || a.stationRekord > 0 || a.ufoMein); }

    public Weltraum(GameWorld w) {
        this.w = w;
        ch.blockcity.economy.SaveSystem s = ch.blockcity.economy.SaveSystem.get(w);
        jetzt = this;
        Ufo.leeren();
        if (s != null) s.ladeWeltraum(this);
        float y = w.city.boden(KAP_X, KAP_Z);
        w.city.fest(KAP_X - 1.7f, y, KAP_Z - 1.7f, KAP_X + 1.7f, y + 18, KAP_Z + 1.7f);
        w.city.fest(KAP_X - 9.5f, y, KAP_Z - 2, KAP_X - 5.5f, y + 21, KAP_Z + 2);
        for (int i = 0; i < 2; i++) w.city.fest(KAP_X + 11.4f + i * 7, y, KAP_Z - 18.6f, KAP_X + 16.6f + i * 7, y + 7, KAP_Z - 13.4f);
    }
    public static Weltraum get(GameWorld w) { return w.system(Weltraum.class); }

    @Override public boolean auchImAll() { return true; }
    @Override public boolean zeigtImAll() { return true; }
    /** Kinoszene ohne Anzeigen. */
    public boolean kino() { return phase == START || phase == LANDUNG; }
    public boolean imFlug() { return phase == FLUG; }
    public boolean schwebt() { return amStation() || imMeer(); }
    public boolean imMeer() { return meer != null && w.city.fremd == meer; }
    private Tiefsee meer() { if (meer == null) { meer = new Tiefsee(CityMap.WORLD_SIZE + 1500, 9500); meer.gefunden = perlen; meer.krakenBesiegt = krakenBesiegt; } return meer; }
    private ch.blockcity.minigames.Freizeit freizeit() { ch.blockcity.minigames.Minigames m = ch.blockcity.minigames.Minigames.get(w); return m == null ? null : m.freizeit; }
    private boolean amMond() { return mond != null && w.city.fremd == mond; }
    private boolean amStation() { return station != null && w.city.fremd == station; }

    private Mond mond() { if (mond == null) { mond = new Mond(CityMap.WORLD_SIZE + 1500, 3000); mond.gefunden = kristalle; } return mond; }
    private Station station() { if (station == null) { station = new Station(CityMap.WORLD_SIZE + 1500, 5000); station.rekord = stationRekord; } return station; }
    private Flug flug() { if (flug == null) flug = new Flug(CityMap.WORLD_SIZE + 1500, 6500); return flug; }

    // ------------------------------------------------------------------ Ablauf

    @Override public void update(GameWorld w, float dt) {
        t += dt;
        schwarz = MathUtils.clamp(schwarz + (blende - schwarz > 0 ? 1 : -1) * dt * 1.8f, Math.min(schwarz, blende), Math.max(schwarz, blende));
        uhr += dt;
        Ufo.fallen(w, dt);
        if (w.city.fremd != null) ch.blockcity.weather.WeatherSystem.gripFactor = 1; // auf dem Mond regnet es nicht
        jetpack.update(w);
        switch (phase) {
            case START -> start(dt);
            case FLUG -> flug(dt);
            case LANDUNG -> landung(dt);
            default -> frei(dt);
        }
        if (mond != null) kristalle = mond.gefunden;
        if (station != null) stationRekord = station.rekord;
        if (meer != null) { perlen = meer.gefunden; krakenBesiegt = meer.krakenBesiegt; }
    }

    private void frei(float dt) {
        Player p = w.player;
        if (ufoReise != 0) { ufoSprung(); return; }
        if (tauchReise != 0) { p.claimAction(tauchReise == 1 ? "TAUCHEN" : "AUFTAUCHEN"); w.controls.actionPressed = false; tauchSprung(); return; }
        if (w.city.fremd == null) { kap(dt); steg(); return; }
        if (w.city.fremd.eigen()) { AudioSystem.raumklang(.45f); return; }
        AudioSystem.raumklang(imMeer() || amStation() && station.drinnen(p.pos) ? .5f : .12f);
        w.city.fremd.update(w, dt);
        if (amMond()) aufMond(dt); else if (imMeer()) imMeerFrei(); else inStation();
    }

    /** Ein Platz in der Rakete. Das UFO startet erst mit genug Kristallen im Tank. */
    private static final int FLUGPREIS = 2500, UFO_TANK = 10;
    private void billett(boolean mond) { MenuUi.close(); if (!w.spendMoney(FLUGPREIS, "Raketenflug")) w.toast("Zu wenig Geld", 2); else los(mond, false); }
    /** Auf der Erde: Rakete und UFO am Kap. */
    private void kap(float dt) {
        Player p = w.player;
        float d = Vector3.dst(p.pos.x, 0, p.pos.z, KAP_X, 0, KAP_Z);
        if (p.vehicle == null && !p.dead && p.onGround && d < 7) {
            if (w.wantedLevel > 0 || beschaeftigt()) { if (w.controls.actionPressed) w.toast(w.wantedLevel > 0 ? "Mit Fahndung startet die Rakete nicht." : "Erst den laufenden Auftrag beenden.", 2.5f); }
            p.claimAction("RAKETE");
            if (w.controls.actionPressed && w.wantedLevel == 0 && !beschaeftigt()) {
                w.controls.actionPressed = false;
                MenuPanel m = new MenuPanel("Rakete Heidi 3");
                m.text = "Wohin soll es gehen? Ein Flug kostet " + MenuUi.chf(FLUGPREIS) + ", heim kommst du jederzeit gratis.";
                m.add("Zum Mond", "Rover, Kristalle, UFO", q -> billett(true));
                m.add("Zur Raumstation", "Schwerelos", q -> billett(false));
                if (!p.jetpack) m.add("Jetpack kaufen", MenuUi.chf(Jetpack.PREIS), q -> {
                    MenuUi.close();
                    if (!w.spendMoney(Jetpack.PREIS, "Jetpack")) { w.toast("Zu wenig Geld", 2); return; }
                    p.jetpack = p.jetpackAn = true;
                    AudioSystem.play(w, "erfolg", .8f);
                    w.toast("SPRUNG halten, und du fliegst.", 5, GRUEN);
                });
                else m.add(p.jetpackAn ? "Jetpack ablegen" : "Jetpack umschnallen", null, q -> { MenuUi.close(); p.jetpackAn = !p.jetpackAn; });
                MenuUi.open(m);
            }
        }
        // Mein UFO wartet am Kap, bis ich es hole
        if (ufoMein && (kapPause -= dt) <= 0) {
            kapPause = 1;
            if (ufo != null && (ufo.removed || ufo.dead)) { if (p.vehicle != ufo) ufo = null; kapPause = 30; }
            else if (ufo != null && ufo != p.vehicle && ufo.pos.dst2(p.pos) > 700 * 700) { ufo.removed = true; ufo = null; }
            else if (ufo == null && d < 450) ufo = new Ufo(w, UFO_X, UFO_Z, MathUtils.PI);
        }
        if (p.vehicle instanceof Ufo u) {
            ufo = u;
            u.ziehen = w.controls.fire;
            if (u.obenZeit > 1.2f && w.wantedLevel == 0 && !beschaeftigt()) { ufoReise = 1; blende = 1; t = 0; }
            else if (u.obenZeit > 1.2f) { u.obenZeit = 0; w.toast(w.wantedLevel > 0 ? "Mit Fahndung kein Flug ins All." : "Erst den laufenden Auftrag beenden.", 2); }
        }
    }

    private boolean beschaeftigt() { MissionSystem ms = MissionSystem.get(w); ch.blockcity.minigames.Minigames mg = ch.blockcity.minigames.Minigames.get(w); return ms != null && ms.active != null || mg != null && mg.isBusy() || w.city.innen != null && w.city.innen.drin(w.player.pos); }

    /** Rakete starten. heim: zurück zur Erde. */
    void los(boolean mondziel, boolean heim) {
        zumMond = mondziel; this.heim = heim;
        phase = START; t = 0; blende = 0;
        Player p = w.player;
        p.verreist = true; p.aiming = false; p.vel.setZero();
        WeaponSystem ws = WeaponSystem.get(w);
        if (ws != null) ws.aimMode = false;
        for (float[] c : wolken) c[4] = 0;
        w.toasts.clear();
    }

    /** Fuss der Rakete am jetzigen Ort. */
    private final Vector3 fuss = new Vector3();
    private Vector3 fuss() {
        if (w.city.fremd == null) return fuss.set(KAP_X, w.city.boden(KAP_X, KAP_Z) + .5f, KAP_Z);
        if (amMond()) return fuss.set(mond.mx, 7, mond.mz);
        return fuss.set(station.mx, -22.1f, station.mz);
    }

    private float hoehe;
    private void start(float dt) {
        Vector3 f = fuss();
        boolean weltall = amStation();
        float ab = weltall ? 1 : 3.4f, k = Math.max(0, t - ab), richtung = weltall ? -1 : 1;
        hoehe = richtung * (weltall ? 2.6f : 4.2f) * k * k;
        if (!weltall && t > ab - 1.6f) {
            AudioSystem.triebwerk(Math.min(1, (t - ab + 1.6f) * .7f));
            w.camera.shake(Math.max(0, .5f - hoehe * .004f) * dt * 2.4f);
            rauchen(f, dt);
        } else if (weltall) AudioSystem.triebwerk(.4f);
        w.camera.override = true;
        w.camera.overrideFov = 58;
        if (weltall) { w.camera.overridePos.set(f.x + 30, f.y + 8, f.z + 34); w.camera.overrideLook.set(f.x, f.y + 12 + hoehe * .7f, f.z); }
        else {
            float weg = 26 + 10 * MathUtils.clamp(t / 4, 0, 1);
            w.camera.overridePos.set(f.x + weg * .75f, f.y + 3.2f, f.z + weg);
            w.camera.overridePos.y = Math.max(w.camera.overridePos.y, w.city.boden(w.camera.overridePos.x, w.camera.overridePos.z) + 1.6f);
            w.camera.overrideLook.set(f.x, f.y + 9 + hoehe, f.z);
        }
        if (t > START_ZEIT - .8f) blende = 1;
        if (t < START_ZEIT) return;
        // Umsteigen in den Flug
        raeumen();
        hoehe = 0;
        Flug fl = flug();
        fl.los(zumMond, heim);
        w.city.fremd = fl;
        w.player.pos.set(fl.mx, 0, fl.mz);
        anzug.anziehen(w.player);
        phase = FLUG; t = 0; blende = 0;
    }

    private void flug(float dt) {
        Flug f = flug;
        f.update(w, dt);
        AudioSystem.triebwerk(.35f);
        if (f.t > 4 && f.t < f.dauer - 2) {
            w.player.claimAction("WEITER");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; f.t = f.dauer - 1; }
        }
        if (f.t > f.dauer - .7f) blende = 1;
        if (!f.fertig()) return;
        int lohn = Math.round(f.sterne * Flug.LOHN + f.abschuss * 10);
        if (lohn > 0) w.addMoney(lohn, f.sterne + " Sterne, " + f.abschuss + " Asteroiden");
        if (heim) w.city.fremd = null;
        else if (zumMond) { w.city.fremd = mond(); mondBesetzen(); }
        else { w.city.fremd = station(); ankunftStation(); }
        phase = LANDUNG; t = 0; blende = 0;
        w.player.pos.set(fuss()).add(3.5f, 0, 3.5f);
        for (float[] c : wolken) c[4] = 0;
    }

    private void landung(float dt) {
        Vector3 f = fuss();
        boolean weltall = amStation();
        float r = Math.max(0, 1 - t / (LANDE_ZEIT - 1.2f));
        hoehe = weltall ? -26 * r * r : 85 * r * r;
        if (!weltall && r > 0) { AudioSystem.triebwerk(.9f); if (hoehe < 25) { rauchen(f, dt); w.camera.shake(.6f * dt); } }
        w.camera.override = true; w.camera.overrideFov = 58;
        if (weltall) { w.camera.overridePos.set(f.x + 34, f.y + 34, f.z + 38); w.camera.overrideLook.set(f.x, f.y + 20, f.z); }
        else {
            w.camera.overridePos.set(f.x + 24, f.y + 5, f.z + 26);
            w.camera.overridePos.y = Math.max(w.camera.overridePos.y, w.city.boden(w.camera.overridePos.x, w.camera.overridePos.z) + 1.6f);
            w.camera.overrideLook.set(f.x, f.y + 8 + hoehe * .9f, f.z);
        }
        if (t < LANDE_ZEIT) return;
        phase = RUHE; hoehe = 0;
        w.camera.override = false;
        Player p = w.player;
        p.verreist = false;
        p.vel.setZero(); p.onGround = true; p.knockdownTimer = 0;
        if (weltall) { w.city.fremd.aufwachen(p.pos); p.yaw = 0; }
        else { p.pos.set(f.x + 6.5f, 0, f.z + 9.5f); p.pos.y = w.groundHeight(p.pos.x, p.pos.z, f.y + 2); p.yaw = .7f; }
        if (w.city.fremd == null) { anzug.ausziehen(); w.toast("Zurück auf der Erde", 2.5f); }
        else { WeaponSystem ws = WeaponSystem.get(w); if (weltall && ws != null) ws.select(Weapon.FISTS); begruessen(); }
        w.camera.pitch = .3f;
        w.camera.snapTo(w);
    }

    private void begruessen() {
        if (amMond() && !erklaertMond) { erklaertMond = true; w.toast("Willkommen auf dem Mond! Rover stehen bei der Basis.", 5, BLAU); w.toast("Such die blauen Kristalle. Im grossen Krater leuchtet etwas.", 7, GRUEN); }
        else if (amStation() && !erklaertStation) { erklaertStation = true; w.toast("Du schwebst dahin, wohin du schaust.", 6, BLAU); w.toast("Rote Lecks sind draussen. Der Ausgang ist die blaue Schleuse.", 7, GRUEN); }
    }

    /** Alles, was nur im All existiert, verschwindet. */
    private void raeumen() {
        for (Vehicle v : w.vehicles) if (v.pos.x > CityMap.WORLD_SIZE && v != w.player.vehicle) { v.removed = true; if (v == ufo) ufo = null; }
        for (Character c : w.npcs) if (c.pos.x > CityMap.WORLD_SIZE) c.removed = true;
        aliens.clear();
        for (float[] q : plasma) q[6] = 0;
        rennen = golf = 0;
    }

    /** Am Ufer: Knopf für das U-Boot. */
    private void steg() {
        Player p = w.player;
        ch.blockcity.minigames.Freizeit f = freizeit();
        if (f == null || p.dead || !p.onGround || p.vehicle != null) return;
        for (int i = 0; i < f.nTauch; i++) {
            if (Vector3.dst2(p.pos.x, 0, p.pos.z, f.tauch[i][0], 0, f.tauch[i][1]) > 3.2f * 3.2f) continue;
            p.claimAction("TAUCHEN");
            if (!w.controls.actionPressed) return;
            w.controls.actionPressed = false;
            if (w.wantedLevel > 0 || beschaeftigt()) w.toast(w.wantedLevel > 0 ? "Mit Fahndung kein Tauchgang." : "Erst den laufenden Auftrag beenden.", 2.5f);
            else { tauchPlatz = i; tauchReise = 1; blende = 1; p.aiming = false; WeaponSystem ws = WeaponSystem.get(w); if (ws != null) ws.aimMode = false; }
            return;
        }
    }
    private void tauchSprung() {
        if (schwarz < .99f) return;
        Player p = w.player;
        if (tauchReise == 1 && (p.vehicle != null || p.dead)) { tauchReise = 0; blende = 0; return; }
        p.vel.setZero(); p.knockdownTimer = 0;
        if (tauchReise == 1) {
            w.city.fremd = meer(); ankunftMeer(); meer.aufwachen(p.pos);
            anzug.anziehen(p, true);
            WeaponSystem ws = WeaponSystem.get(w); if (ws != null) ws.select(Weapon.FISTS);
            p.yaw = w.camera.yaw = .8f; w.camera.pitch = .2f;
            AudioSystem.play(w, "splash", 1);
            if (!erklaertMeer) { erklaertMeer = true; w.toast("Du schwimmst dahin, wohin du schaust.", 5, BLAU); w.toast("Such Perlen in offenen Muscheln. Im dunklen Graben wohnt etwas Grosses.", 7, GRUEN); }
        } else {
            float[] q = freizeit().tauch[tauchPlatz];
            w.city.fremd = null; anzug.ausziehen(); p.swimPose = false;
            p.pos.set(q[0] - q[2] * 1.5f, 0, q[1] - q[3] * 1.5f); p.pos.y = w.groundHeight(p.pos.x, p.pos.z, 1); p.onGround = true;
            p.yaw = w.camera.yaw = MathUtils.atan2(-q[2], -q[3]);
            w.toast("Wieder an Land", 2);
        }
        w.camera.snapTo(w);
        tauchReise = 0; blende = 0;
    }
    private void imMeerFrei() {
        Player p = w.player;
        if (p.dead || meer.reitet || meer.haiNah) return;
        float dx = p.pos.x - meer.mx, dz = p.pos.z - meer.mz;
        if (dx * dx + dz * dz < 81 && p.pos.y < 24 || p.pos.y > Tiefsee.OBEN - 3) {
            p.claimAction("AUFTAUCHEN");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; tauchReise = 2; blende = 1; }
        }
    }

    /** Sprung zwischen Erde und Mond mit dem UFO. */
    private void ufoSprung() {
        if (schwarz < .99f) return;
        Vehicle u = w.player.vehicle;
        if (u instanceof Ufo x) {
            x.loslassen(); Ufo.absetzen(w); x.obenZeit = 0; x.vel.setZero(); x.speed = 0;
            if (ufoReise == 1) {
                w.city.fremd = mond(); mondBesetzen(); anzug.anziehen(w.player);
                x.pos.set(mond.mx - 30, 70, mond.mz + 60); x.yaw = MathUtils.PI;
                begruessen();
            } else {
                raeumen(); w.city.fremd = null; anzug.ausziehen(); ufoMein = true;
                x.pos.set(KAP_X + 20, 150, KAP_Z - 60); x.yaw = MathUtils.PI;
                w.toast("Zurück auf der Erde. Das UFO gehört jetzt dir.", 4, GRUEN);
            }
            w.player.pos.set(x.pos);
            w.camera.snapTo(w);
        }
        ufoReise = 0; blende = 0;
    }

    // ------------------------------------------------------------------ Mond

    private void mondBesetzen() {
        for (int i = 0; i < 2; i++) new Rover(w, mond.mx + Mond.BASIS[0] + 14 + i * 5.5f, mond.mz + Mond.BASIS[1] + 13, 0);
        new Rover(w, mond.mx + 14, mond.mz + 13, 0);
        float kx = mond.mx + Mond.KRATER[0], kz = mond.mz + Mond.KRATER[1];
        if (!ufoMein && !(w.player.vehicle instanceof Ufo)) ufo = new Ufo(w, kx, kz, 0);
        aliens.clear();
        for (int i = 0; i < 6; i++) aliens.add(new Alien(w, kx + MathUtils.sin(i * 1.047f) * 14, kz + MathUtils.cos(i * 1.047f) * 14, ufoMein));
    }

    private void aufMond(float dt) {
        Player p = w.player;
        for (int i = aliens.size - 1; i >= 0; i--) { Alien a = aliens.get(i); a.tick(w, this, dt); if (a.removed) aliens.removeIndex(i); }
        plasmaFliegt(dt);
        if (p.vehicle instanceof Ufo u) {
            ufo = u;
            u.ziehen = w.controls.fire;
            if (!ufoMein && Integer.bitCount(kristalle) < UFO_TANK) { w.toast("Der Tank ist leer. Das UFO braucht " + UFO_TANK + " Mondkristalle, du hast " + Integer.bitCount(kristalle) + ".", 5, ORANGE); w.player.exitVehicle(w); }
            else if (!ufoMein && !u.grounded()) { ufoMein = true; w.addMoney(5000, "UFO erobert!"); w.toast("Flieg ganz nach oben, dann geht es zur Erde.", 6, GRUEN); for (Alien a : aliens) a.friedlich = true; }
            if (u.obenZeit > 1.2f) { ufoReise = 2; blende = 1; t = 0; }
        }
        float bx = p.pos.x - mond.mx - Mond.BASIS[0], bz = p.pos.z - mond.mz - Mond.BASIS[1];
        if (Math.abs(bx) < 8 && Math.abs(bz) < 4.5f && !p.dead) p.health = Math.min(p.maxHealth, p.health + 14 * dt); // in der Basis erhole ich mich
        if (rennen > 0) { rennen(dt); return; }
        if (golf > 0) { golf(dt); return; }
        if (p.dead) return;
        if (p.vehicle == null && Vector3.dst(p.pos.x, 0, p.pos.z, mond.mx, 0, mond.mz) < 7) { heimAngebot(); return; }
        if (nahe(Mond.START, 5) && (p.vehicle == null || p.vehicle instanceof Rover)) {
            p.claimAction("KRATER-RENNEN");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; rennenStart(); }
        } else if (p.vehicle == null && nahe(Mond.GOLF, 3.4f)) {
            p.claimAction("MONDGOLF");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; golf = 1; schlag = 0; golfGeld = 0; zielX = 0; bestSchlag = 0; }
        }
    }

    private boolean nahe(float[] ort, float r) { return Vector3.dst(w.player.pos.x, 0, w.player.pos.z, mond.mx + ort[0], 0, mond.mz + ort[1]) < r; }

    private void heimAngebot() {
        Player p = w.player;
        p.claimAction("RAKETE");
        if (!w.controls.actionPressed) return;
        w.controls.actionPressed = false;
        MenuPanel m = new MenuPanel("Rakete Heidi 3");
        boolean amMond = amMond();
        m.add("Heim zur Erde", "", q -> { MenuUi.close(); los(false, true); });
        m.add(amMond ? "Weiter zur Raumstation" : "Weiter zum Mond", "", q -> { MenuUi.close(); los(!amMond, false); });
        MenuUi.open(m);
    }

    void plasma(float x, float y, float z, float vx, float vy, float vz) {
        for (float[] q : plasma) if (q[6] <= 0) {
            q[0] = x; q[1] = y; q[2] = z; q[3] = vx; q[4] = vy; q[5] = vz; q[6] = 4;
            AudioSystem.playAt("laser", w.player.pos, .4f);
            return;
        }
    }
    private void plasmaFliegt(float dt) {
        Player p = w.player;
        for (float[] q : plasma) {
            if (q[6] <= 0) continue;
            q[6] -= dt; q[0] += q[3] * dt; q[1] += q[4] * dt; q[2] += q[5] * dt;
            if (q[1] < mond.boden(q[0], q[2])) { q[6] = 0; continue; }
            float r = p.vehicle != null ? 2 : .75f;
            if (Vector3.dst2(q[0], q[1], q[2], p.pos.x, p.pos.y + 1, p.pos.z) < r * r) {
                q[6] = 0;
                if (p.vehicle != null) p.vehicle.damage(25, null); else p.damage(14, null);
                w.camera.shake(.2f);
            }
        }
    }

    // --- Rennen durch die Krater

    private static final int TORE = 11;
    private int rennen, tor;
    private float rennZeit;
    private final Vector3 torPos = new Vector3();
    private Vector3 tor(int i) {
        if (i >= TORE - 1) torPos.set(mond.mx + Mond.START[0], 0, mond.mz + Mond.START[1]);
        else { float a = (i + 1) / (float) TORE * MathUtils.PI2, r = 150 + 45 * MathUtils.sin(i * 2.3f); torPos.set(mond.mx + Mond.START[0] * .4f + MathUtils.sin(a + .7f) * r, 0, mond.mz + Mond.START[1] * .4f + MathUtils.cos(a + .7f) * r); }
        torPos.y = mond.boden(torPos.x, torPos.z);
        return torPos;
    }
    private void rennenStart() {
        Player p = w.player;
        if (!(p.vehicle instanceof Rover)) {
            Rover r = null;
            for (Vehicle v : w.vehicles) if (v instanceof Rover x && !x.dead && x.driver == null) { r = x; break; }
            if (r == null) r = new Rover(w, 0, 0, 0);
            p.vehicle = r; r.driver = p;
        }
        Vehicle v = p.vehicle;
        v.pos.set(mond.mx + Mond.START[0], 0, mond.mz + Mond.START[1]); v.pos.y = mond.boden(v.pos.x, v.pos.z);
        v.speed = 0; v.vel.setZero();
        Vector3 z = tor(0);
        v.yaw = MathUtils.atan2(z.x - v.pos.x, z.z - v.pos.z);
        rennen = 1; tor = 0; rennZeit = -3;
        w.camera.yaw = v.yaw;
    }
    private void rennen(float dt) {
        Player p = w.player;
        if (!(p.vehicle instanceof Rover) || p.dead) { rennen = 0; w.toast("Rennen abgebrochen", 2); return; }
        float vorher = rennZeit;
        rennZeit += dt;
        if (rennZeit < 0) { p.vehicle.speed = 0; if ((int) vorher != (int) rennZeit || vorher == -3) AudioSystem.play(w, "tippen", 1); return; }
        if (vorher < 0) { w.toast("LOS!", 1, GRUEN); AudioSystem.play(w, "auftrag", 1); }
        Vector3 z = tor(tor);
        if (Vector3.dst(p.pos.x, 0, p.pos.z, z.x, 0, z.z) > 9) return;
        AudioSystem.play(w, "pickup", 1);
        if (++tor < TORE) return;
        rennen = 0;
        int geld = rennZeit < 62 ? 2000 : rennZeit < 76 ? 1200 : rennZeit < 98 ? 600 : 200, ms = Math.round(rennZeit * 1000);
        boolean neu = kraterMs == 0 || ms < kraterMs;
        if (neu) kraterMs = ms;
        w.addMoney(geld, (rennZeit < 62 ? "Gold" : rennZeit < 76 ? "Silber" : rennZeit < 98 ? "Bronze" : "Im Ziel") + " in " + String.format(java.util.Locale.ROOT, "%.1f", rennZeit) + " s" + (neu ? ", Bestzeit!" : ""));
        AudioSystem.play(w, "erfolg", 1);
    }

    // --- Mondgolf: drei Schläge auf drei Fahnen

    private static final float[][] FAHNEN = {{-110, 130}, {-30, 158}, {-135, 60}};
    private int golf, schlag, golfGeld;
    private float zielX, kraft, golfT, bestSchlag;
    private final Vector3 ball = new Vector3(), ballV = new Vector3(), abschlag = new Vector3();
    private void golf(float dt) {
        Player p = w.player;
        abschlag.set(mond.mx + Mond.GOLF[0], mond.boden(mond.mx + Mond.GOLF[0], mond.mz + Mond.GOLF[1]) + .2f, mond.mz + Mond.GOLF[1]);
        float a = -.55f + zielX, s = MathUtils.sin(a), c = MathUtils.cos(a);
        if (golf < 3) { p.verreist = true; p.pos.set(abschlag.x - c * .8f, abschlag.y, abschlag.z + s * .8f); p.yaw = a + 1.2f; }
        golfT += dt;
        w.camera.override = true; w.camera.overrideFov = 55;
        if (golf == 1) { // zielen
            ball.set(abschlag);
            zielX -= p.steuerX * .8f * dt;
            zielX = MathUtils.clamp(zielX, -1.6f, 1.4f);
            kraft = .5f - .5f * MathUtils.cos(golfT * 2.6f);
            p.claimAction("SCHLAG");
            if (w.controls.actionPressed || p.steuerFeuer) {
                w.controls.actionPressed = false;
                float v = 8 + 24 * kraft;
                ballV.set(s * v * .78f, v * .62f, c * v * .78f);
                golf = 2; golfT = 0;
                AudioSystem.play(w, "knueppel", 1);
            }
            w.camera.overridePos.set(abschlag.x - s * 6, abschlag.y + 2.6f, abschlag.z - c * 6);
            w.camera.overrideLook.set(abschlag.x + s * 30, abschlag.y + 3, abschlag.z + c * 30);
            return;
        }
        // Der Ball fliegt, springt und rollt aus
        if (golfT < 14 && ballV.len2() > .3f) {
            ballV.y -= mond.schwerkraft() * dt;
            ball.mulAdd(ballV, dt);
            float g = mond.boden(ball.x, ball.z) + .2f;
            if (ball.y < g) { ball.y = g; ballV.y = ballV.y < -1.5f ? -ballV.y * .42f : 0; ballV.x *= .72f; ballV.z *= .72f; if (Math.abs(ballV.y) < .5f) ballV.scl(1 - Math.min(1, 3 * dt)); }
            float l = Math.max(1, (float) Math.hypot(ball.x - abschlag.x, ball.z - abschlag.z)), dx = (ball.x - abschlag.x) / l, dz = (ball.z - abschlag.z) / l;
            w.camera.overridePos.set(ball.x - dx * 9, Math.max(ball.y + 3, mond.boden(ball.x - dx * 9, ball.z - dz * 9) + 2), ball.z - dz * 9);
            w.camera.overrideLook.set(ball.x + dx * 6, ball.y, ball.z + dz * 6);
            golf = 2;
            return;
        }
        if (golf == 2) {
            golf = 3; golfT = 20;
            float weit = (float) Math.hypot(ball.x - abschlag.x, ball.z - abschlag.z), nah = 1e9f;
            for (float[] f : FAHNEN) nah = Math.min(nah, (float) Math.hypot(ball.x - mond.mx - f[0], ball.z - mond.mz - f[1]));
            bestSchlag = Math.max(bestSchlag, weit);
            int geld = nah < 3 ? 400 : nah < 8 ? 150 : nah < 16 ? 50 : 0;
            golfGeld += geld;
            w.toast(Math.round(weit) + " m weit, " + Math.round(nah) + " m neben der Fahne" + (geld > 0 ? ": CHF " + geld : ""), 3, geld > 0 ? GRUEN : Color.WHITE);
            AudioSystem.play(w, geld > 0 ? "erfolg" : "tippen", 1);
        }
        if (golfT < 22) return;
        if (++schlag < 3) { golf = 1; golfT = 0; return; }
        golf = 0; p.verreist = false; w.camera.override = false; w.camera.snapTo(w);
        golfRekord = Math.max(golfRekord, Math.round(bestSchlag));
        if (golfGeld > 0) w.addMoney(golfGeld, "Mondgolf, Rekord " + golfRekord + " m"); else w.toast("Knapp daneben. Rekord " + golfRekord + " m", 3);
    }

    // ------------------------------------------------------------------ Station

    private void inStation() {
        Player p = w.player;
        if (p.dead) return;
        float x = p.pos.x - station.mx, y = p.pos.y + .9f, z = p.pos.z - station.mz;
        if (station.drinnen(p.pos)) p.health = Math.min(p.maxHealth, p.health + 14 * Gdx.graphics.getDeltaTime());
        if (!station.jagd && Station.PULT.dst2(x, y, z) < 5.5f) {
            p.claimAction("SCHOGGIJAGD");
            if (w.controls.actionPressed) { w.controls.actionPressed = false; station.jagdStarten(w); }
        } else if (x * x + z * z < 5 && y < -.4f && y > -3) heimAngebot();
    }

    // ------------------------------------------------------------------ Bild

    private void rauchen(Vector3 f, float dt) {
        if (hoehe > 60) return;
        for (int n = 0; n < 2; n++) for (float[] c : wolken) if (c[4] <= 0 && MathUtils.randomBoolean(Math.min(1, dt * 40))) {
            float a = MathUtils.random(MathUtils.PI2);
            c[0] = f.x + MathUtils.sin(a) * 1.5f; c[1] = f.y + .4f; c[2] = f.z + MathUtils.cos(a) * 1.5f; c[3] = a; c[4] = 2.2f;
            break;
        }
        for (float[] c : wolken) if (c[4] > 0) { c[4] -= dt; float v = 3 + 6 * Math.max(0, c[4] - 1); c[0] += MathUtils.sin(c[3]) * v * dt; c[2] += MathUtils.cos(c[3]) * v * dt; c[1] += .9f * dt; }
    }

    /** Startturm, Markierungen und Scheinwerfer. */
    private void platzBauen() {
        Bau b = new Bau();
        int rot = 0xc8372c, grau = 0x8a929a, gelb = 0xe8b020;
        b.rohr(0x5a6068, 0, .02f, 0, 7.4f, .35f, 6.8f, 24).rohr(0x30353c, 0, .35f, 0, 3, .42f, 3, 16);
        for (int i = 0; i < 24; i++) { float a = i * 15; b.ort(MathUtils.sinDeg(a) * 10.5f, 0, MathUtils.cosDeg(a) * 10.5f, a).q(i % 2 == 0 ? gelb : 0x24282e, 0, .05f, 0, 2.7f, .06f, .8f); }
        b.ort();
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) b.q(rot, -7.5f + s * 1.8f, 10.5f, t * 1.8f, .35f, 21, .35f);
        for (int i = 0; i < 7; i++) {
            float y = 3 + i * 3;
            b.q(i % 2 == 0 ? 0xf0f0ee : rot, -7.5f, y, 1.8f, 3.6f, .25f, .25f).q(i % 2 == 0 ? 0xf0f0ee : rot, -7.5f, y, -1.8f, 3.6f, .25f, .25f).q(rot, -9.3f, y, 0, .25f, .25f, 3.6f).q(rot, -5.7f, y, 0, .25f, .25f, 3.6f).q(grau, -7.5f, y - .1f, 0, 3.4f, .12f, 3.4f);
        }
        // Zwei Arme zur Rakete, oben ein Kran mit Blinklicht
        b.q(grau, -3.8f, 12, 0, 3.4f, .3f, 1).q(grau, -3.8f, 12.9f, .5f, 3.4f, .08f, .08f).q(grau, -3.8f, 12.9f, -.5f, 3.4f, .08f, .08f).q(grau, -3.7f, 6, 0, 3.4f, .3f, 1);
        b.q(gelb, -5.5f, 21.4f, 0, 9, .5f, .6f).q(0xff3020, -7.5f, 22.3f, 0, .5f, 1, .5f);
        for (int i = 0; i < 4; i++) { // Scheinwerfer an den Ecken
            float x = (i % 2 == 0 ? -1 : 1) * 25, z = (i < 2 ? -1 : 1) * 25;
            b.q(grau, x, 4.5f, z, .35f, 9, .35f).q(0x30353c, x, 9.2f, z, 2.4f, .9f, .6f).q(0xfff8d8, x, 9.2f, z - Math.signum(z) * .34f, 2.1f, .7f, .06f);
        }
        b.rohr(0xf0f2f4, 14, 0, -16, 3, 5.5f, 3, 14).kugel((x, y, z) -> 0xf0f2f4, 14, 5.5f, -16, 3, .6f, 14, 6, 0).q(0x2a6fb8, 14, 3, -12.95f, 2.4f, 1, .12f);
        b.rohr(0xf0f2f4, 21, 0, -16, 3, 5.5f, 3, 14).kugel((x, y, z) -> 0xf0f2f4, 21, 5.5f, -16, 3, .6f, 14, 6, 0).q(rot, 21, 3, -12.95f, 2.4f, 1, .12f);
        platz = new ModelInstance(b.modell(Bau.glatt()));
    }

    private void raketeBauen() {
        platzBauen();
        rakete = new ModelInstance(Rakete.modell());
        flamme = Rakete.flamme();
        rauch = new ModelInstance(new Bau().kugel((x, y, z) -> y > 0 ? 0xf0f0f0 : 0xb8b8bc, 0, 0, 0, 1, .8f, 8, 6, -1).modell(Bau.glatt()));
        kugel = new ModelInstance(new Bau().kugel((x, y, z) -> 0x90ff80, 0, 0, 0, .28f, 1, 8, 6, -1).modell(Bau.leuchten(.3f, .8f, .3f)));
    }

    /** Das gelbe U-Boot am Ufer mit einem kurzen Steg. */
    private void stegZeichnen(RenderContext ctx) {
        ch.blockcity.minigames.Freizeit f = freizeit();
        if (f == null) return;
        for (int i = 0; i < f.nTauch; i++) {
            float[] q = f.tauch[i];
            float d = Vector3.dst2(ctx.cam.position.x, 0, ctx.cam.position.z, q[0], 0, q[1]);
            if (d > 300 * 300) continue;
            if (steg == null) {
                Bau b = new Bau(), l = new Bau();
                Tiefsee.bootForm(b, l, 0, 0, 0);
                com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb = new com.badlogic.gdx.graphics.g3d.utils.ModelBuilder();
                mb.begin(); b.teil(mb, "boot", Bau.glatt()); l.teil(mb, "licht", Bau.leuchten(.3f, .35f, .35f));
                steg = new ModelInstance(mb.end());
            }
            float x = q[0] + q[2] * 11, z = q[1] + q[3] * 11;
            steg.transform.setToTranslation(x, -1.1f + .12f * MathUtils.sin(w.time * 1.1f), z).rotate(0, 1, 0, q[2] != 0 ? 0 : 90).rotate(0, 0, 1, 1.5f * MathUtils.sin(w.time * .8f));
            ctx.draw(steg, new Vector3(x, 0, z), 8);
            float y = w.groundHeight(q[0], q[1], 1);
            if (d < 90 * 90) MarkerRenderer.get().groundRing(ctx, q[0], y + .05f, q[1], 2.2f, BLAU);
        }
    }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        if (imMeer() || w.city.fremd != null && w.city.fremd.eigen()) return;
        if (w.city.fremd == null) { stegZeichnen(ctx); jetpack.render(w, ctx); }
        if (w.city.fremd == null && Vector3.dst2(ctx.cam.position.x, 0, ctx.cam.position.z, KAP_X, 0, KAP_Z) > 900 * 900 && ufo == null) return;
        if (rakete == null) raketeBauen();
        if (w.city.fremd != flug || flug == null) {
            Vector3 f = fuss();
            boolean fliegt = kino() && (phase == LANDUNG ? t < LANDE_ZEIT - 1.2f : t > (amStation() ? .6f : 3.2f));
            if (w.city.fremd == null) { platz.transform.setToTranslation(KAP_X, w.city.boden(KAP_X, KAP_Z), KAP_Z); ctx.batch.render(platz, ctx.env); }
            rakete.transform.setToTranslation(f.x, f.y + hoehe, f.z);
            ctx.batch.render(rakete, ctx.env);
            if (fliegt) { flamme.transform.setToTranslation(f.x, f.y + hoehe + 1.6f, f.z); Rakete.flackern(flamme, amStation() ? .5f : 1.5f); ctx.batch.render(flamme, ctx.env); }
            if (kino()) for (float[] c : wolken) if (c[4] > 0) { float g = 1.1f + (2.2f - c[4]) * 1.5f; rauch.transform.setToTranslation(c[0], c[1], c[2]).scale(g, g, g); ctx.batch.render(rauch, ctx.env); }
        }
        if (ufo != null && !ufo.removed) ufo.strahlZeichnen(w, ctx);
        MarkerRenderer mr = MarkerRenderer.get();
        if (w.city.fremd == null) { if (!kino() && w.player.vehicle == null) mr.groundRing(ctx, KAP_X, fuss().y + .05f, KAP_Z, 6.5f, BLAU); return; }
        if (amMond() && phase == RUHE) {
            for (float[] q : plasma) if (q[6] > 0) { kugel.transform.setToTranslation(q[0], q[1], q[2]); ctx.batch.render(kugel, ctx.env); }
            mr.groundRing(ctx, mond.mx, 7.1f, mond.mz, 6.5f, BLAU);
            if (rennen == 0) mr.pillar(ctx, mond.mx + Mond.START[0], 7, mond.mz + Mond.START[1], 3, 7, ORANGE);
            else {
                Vector3 z = tor(tor);
                float yaw = MathUtils.atan2(z.x - w.player.pos.x, z.z - w.player.pos.z);
                mr.ring(ctx, z.x, z.y + 3.5f, z.z, yaw, 6.5f, ORANGE);
                mr.pillar(ctx, z.x, z.y, z.z, .6f, 40, ORANGE);
                if (tor + 1 < TORE) { z = tor(tor + 1); mr.pillar(ctx, z.x, z.y, z.z, .4f, 25, GELB); }
            }
            for (float[] q : FAHNEN) {
                float x = mond.mx + q[0], z = mond.mz + q[1], y = mond.boden(x, z);
                mr.box(ctx, x, y + 2.5f, z, 0, .12f, 5, .12f, Color.WHITE); mr.box(ctx, x + .8f, y + 4.4f, z, 0, 1.5f, 1, .08f, Color.RED);
                if (golf > 0) mr.pillar(ctx, x, y, z, 3, 16, GRUEN);
            }
            if (golf > 0) {
                mr.box(ctx, ball.x, ball.y, ball.z, 0, .3f, .3f, .3f, Color.WHITE);
                if (golf == 1) { float a = -.55f + zielX; for (int i = 1; i < 7; i++) mr.box(ctx, ball.x + MathUtils.sin(a) * i * 1.6f, ball.y + .05f, ball.z + MathUtils.cos(a) * i * 1.6f, a, .12f, .06f, .8f, GELB); }
            } else mr.groundRing(ctx, mond.mx + Mond.GOLF[0], 7.15f, mond.mz + Mond.GOLF[1], 2.4f, GRUEN);
        }
    }

    private final Color himmelsfarbe = new Color();
    private void unterWasser(ModelBatch batch, RenderContext ctx) {
        Color c = Tiefsee.WASSER;
        Gdx.gl.glClearColor(c.r, c.g, c.b, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT | GL20.GL_STENCIL_BUFFER_BIT);
        ctx.cam = w.camera.cam; ctx.env = meer.licht; ctx.viewDistance = Tiefsee.SICHT;
        ctx.cam.near = .2f; ctx.cam.far = Tiefsee.SICHT; ctx.cam.update();
        batch.begin(ctx.cam);
        meer.render(w, ctx);
    }
    /** Zeichnet Sterne, Erde und den Ort. Der WorldRenderer ruft das statt der Stadt auf. */
    public void szene(ModelBatch batch, RenderContext ctx) {
        if (w.city.fremd.eigen()) { w.city.fremd.szene(w, batch, ctx); return; }
        if (himmel == null) himmel = new Himmel();
        if (imMeer()) { unterWasser(batch, ctx); return; }
        Fremdwelt f = w.city.fremd;
        Gdx.gl.glClearColor(.004f, .005f, .015f, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT | GL20.GL_STENCIL_BUFFER_BIT);
        ctx.cam = w.camera.cam;
        ctx.env = himmel.licht;
        float nah = ctx.cam.near;
        // Zuerst der Himmel mit eigener Tiefe, danach der Ort selbst
        ctx.cam.near = 20; ctx.cam.far = 1500; ctx.cam.update();
        batch.begin(ctx.cam);
        Vector3 c = ctx.cam.position;
        himmel.zeichnen(batch, c);
        if (f == mond) himmel.erde(batch, c, 330, 330, -620, 74, w.time * .8f);
        else if (f == station) { himmel.erde(batch, c, 90, -700, 330, 560, 30 + w.time * .5f); himmel.mond(batch, c, -560, 260, -480, 26); }
        else flug.ziel(himmel, ctx);
        batch.end();
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
        ctx.viewDistance = 700;
        ctx.cam.near = f == flug ? 1 : nah; ctx.cam.far = 740; ctx.cam.update();
        batch.begin(ctx.cam);
        f.render(w, ctx);
    }
    public void szeneFertig(ModelBatch batch, RenderContext ctx) { batch.end(); ctx.cam.near = .3f; }

    // ------------------------------------------------------------------ Anzeigen

    @Override public void draw(GameWorld w, Hud hud) {
        float W = hud.W(), H = hud.H();
        if (kino()) {
            hud.box(0, 0, W, H * .09f, 0, 0, 0, 1); hud.box(0, H * .91f, W, H * .09f, 0, 0, 0, 1);
            if (phase == START && !amStation() && t < 3.4f) hud.drawText(t < .4f ? "" : t > 3 ? "ZÜNDUNG" : Integer.toString(3 - (int) ((t - .4f) / .9f)), W / 2, H * .8f, 3.4f, Color.WHITE, 1);
        } else if (phase == FLUG) flug.hud(hud);
        else if (amMond()) {
            if (rennen > 0) {
                String s = rennZeit < 0 ? Integer.toString((int) Math.ceil(-rennZeit)) : String.format(java.util.Locale.ROOT, "%.1f S     TOR %d/%d", rennZeit, tor + 1, TORE);
                hud.drawText(s, W / 2, H * .87f, rennZeit < 0 ? 3 : 1.2f, ORANGE, 1);
            } else if (golf > 0) {
                hud.drawText("MONDGOLF   SCHLAG " + Math.min(3, schlag + 1) + "/3", W / 2, H * .87f, 1.1f, GRUEN, 1);
                if (golf == 1) {
                    float bw = H * .6f;
                    hud.box(W / 2 - bw / 2, H * .1f, bw, H * .045f, .05f, .07f, .1f, .8f);
                    hud.box(W / 2 - bw / 2, H * .105f, bw * kraft, H * .035f, .3f + .7f * kraft, 1 - .6f * kraft, .2f, 1);
                    hud.drawText("JOYSTICK: ZIELEN", W / 2, H * .2f, .7f, Color.WHITE, 1);
                }
            } else hud.drawText("KRISTALLE " + Integer.bitCount(kristalle) + "/" + Mond.KRISTALLE, W / 2, H * .87f, .8f, BLAU, 1);
        } else if (amStation()) {
            if (station.jagd) hud.drawText("SCHOGGI " + station.gefangen + "/" + Station.TAFELN + "     " + (int) Math.ceil(station.rest) + " S", W / 2, H * .87f, 1.2f, GELB, 1);
            else hud.drawText(station.offen() == 0 ? "ALLE LECKS DICHT" : "LECKS " + (Station.LECKS - station.offen()) + "/" + Station.LECKS, W / 2, H * .87f, .8f, BLAU, 1);
            if (station.amLeck >= 0) {
                hud.drawText("FLICKEN", W / 2, H * .66f, 1, Color.WHITE, 1);
                hud.box(W / 2 - H * .15f, H * .58f, H * .3f, H * .03f, .05f, .07f, .1f, .8f); hud.box(W / 2 - H * .15f, H * .58f, H * .3f * station.flicken, H * .03f, .3f, 1, .5f, 1);
            }
        }
        else if (imMeer()) {
            int n = 0; for (boolean b : meer.siegelAn) if (b) n++;
            hud.drawText(meer.kraken == 1 ? "LEUCHTSTEINE " + n + "/" + Tiefsee.SIEGEL : "PERLEN " + Integer.bitCount(perlen) + "/" + Tiefsee.PERLEN, W / 2, H * .87f, meer.kraken == 1 ? 1.2f : .8f, meer.kraken == 1 ? ORANGE : BLAU, 1);
        }
        if (w.player.vehicle instanceof Ufo && phase == RUHE) hud.drawText("GANZ HOCH FLIEGEN: " + (w.city.fremd == null ? "ZUM MOND" : "ZUR ERDE"), W / 2, H * .82f, .6f, GRUEN, 1);
        if (schwarz > .01f) hud.box(0, 0, W, H, 0, 0, 0, schwarz);
    }

    /** Radar statt Minikarte. */
    public void radar(Hud hud, float x, float y, float g) {
        if (w.city.fremd != null && w.city.fremd.eigen()) return;
        ShapeRenderer s = hud.shapes;
        float cx = x + g / 2, cy = y + g / 2, r = g / 2;
        Gdx.gl.glEnable(GL20.GL_BLEND);
        s.begin(ShapeRenderer.ShapeType.Filled);
        s.setColor(0, .05f, .08f, .75f); s.circle(cx, cy, r, 40);
        s.setColor(.2f, .8f, .9f, .16f); s.circle(cx, cy, r * .66f, 32); s.circle(cx, cy, r * .33f, 24);
        Fremdwelt f = w.city.fremd;
        if (f == mond) {
            for (int i = 0; i < Mond.KRISTALLE; i++) if ((mond.gefunden >> i & 1) == 0) punkt(s, cx, cy, r, mond.kristall[i].x, mond.kristall[i].z, 170, false, BLAU, .03f);
            punkt(s, cx, cy, r, mond.mx, mond.mz, 170, true, Color.WHITE, .06f);
            punkt(s, cx, cy, r, mond.mx + Mond.BASIS[0], mond.mz + Mond.BASIS[1], 170, true, GELB, .06f);
            for (Alien a : aliens) if (!a.dead) punkt(s, cx, cy, r, a.pos.x, a.pos.z, 170, false, a.friedlich ? GRUEN : Color.RED, .035f);
            if (ufo != null && ufo != w.player.vehicle) punkt(s, cx, cy, r, ufo.pos.x, ufo.pos.z, 170, true, GRUEN, .06f);
            if (rennen > 0) { Vector3 z = tor(tor); punkt(s, cx, cy, r, z.x, z.z, 170, true, ORANGE, .08f); }
        } else if (f == meer) {
            for (int i = 0; i < Tiefsee.PERLEN; i++) if ((meer.gefunden >> i & 1) == 0) punkt(s, cx, cy, r, meer.muschel[i].x, meer.muschel[i].z, 90, false, BLAU, .035f);
            for (int i = 0; i < 3; i++) if (!meer.truheOffen[i]) punkt(s, cx, cy, r, meer.truhe[i].x, meer.truhe[i].z, 90, true, i == 2 ? ORANGE : GELB, .055f);
            for (Tiefsee.Hai h : meer.haie) punkt(s, cx, cy, r, h.pos.x, h.pos.z, 90, false, h.jagt ? Color.RED : Color.GRAY, .045f);
            punkt(s, cx, cy, r, meer.wal.x, meer.wal.z, 90, true, GRUEN, .06f);
            punkt(s, cx, cy, r, meer.mx, meer.mz, 90, true, Color.WHITE, .06f);
        } else if (f == station) {
            for (int i = 0; i < Station.LECKS; i++) if (!station.dicht[i]) punkt(s, cx, cy, r, station.mx + Station.LECK[i].x, station.mz + Station.LECK[i].z, 60, true, Color.RED, .05f);
            punkt(s, cx, cy, r, station.mx, station.mz, 60, true, Color.WHITE, .06f);
        }
        s.setColor(1, 1, 1, 1);
        s.triangle(cx, cy + r * .12f, cx - r * .08f, cy - r * .08f, cx + r * .08f, cy - r * .08f);
        s.end();
    }
    private void punkt(ShapeRenderer s, float cx, float cy, float r, float wx, float wz, float weit, boolean rand, Color c, float g) {
        float dx = wx - w.player.pos.x, dz = wz - w.player.pos.z, a = w.camera.yaw;
        float vor = dx * MathUtils.sin(a) + dz * MathUtils.cos(a), rechts = -dx * MathUtils.cos(a) + dz * MathUtils.sin(a), l = (float) Math.sqrt(dx * dx + dz * dz) / weit;
        if (l > .92f) { if (!rand) return; vor *= .92f / l; rechts *= .92f / l; }
        s.setColor(c); s.circle(cx + rechts / weit * r, cy + vor / weit * r, Math.max(2, g * r * 2), 10);
    }

    // ------------------------------------------------------------------ Für Tests

    String stand() { return "phase=" + phase + " tor=" + tor + " zeit=" + rennZeit + " golf=" + golf + "/" + schlag + " kristalle=" + Integer.bitCount(kristalle) + (meer == null ? "" : " perlen=" + Integer.bitCount(perlen) + " kraken=" + meer.kraken + " reitet=" + meer.reitet) + (station == null ? "" : " tafeln=" + station.gefangen + " lecks=" + station.offen()) + " ufo=" + ufoMein; }
    /** Einfacher Autopilot durch die Tore und ein Schlag alle paar Sekunden. */
    void testLenken(ch.blockcity.input.Controls c, float seit) {
        if (rennen > 0 && rennZeit > 0 && w.player.vehicle != null) {
            Vector3 z = tor(tor);
            float a = MathUtils.atan2(z.x - w.player.pos.x, z.z - w.player.pos.z) - w.player.vehicle.yaw;
            while (a > MathUtils.PI) a -= MathUtils.PI2;
            while (a < -MathUtils.PI) a += MathUtils.PI2;
            c.moveX = MathUtils.clamp(-a * 2, -1, 1); c.moveY = Math.abs(a) > 1 && w.player.vehicle.speed > 8 ? 0 : 1;
        } else if (golf == 1 && golfT > 1 && kraft > .52f) c.fire = true;
    }

    /** Unter Wasser der Reihe nach Perle, Truhe, Kraken und Wal ansteuern. */
    void testTauchen(ch.blockcity.input.Controls c, float seit) {
        if (!imMeer()) return;
        Vector3 z = null; float b = Float.MAX_VALUE;
        boolean graben = System.getenv("BLOCKCITY_ZIEL") != null;
        if (graben) { for (int i = 0; i < Tiefsee.SIEGEL && meer.kraken != 2; i++) if (!meer.siegelAn[i]) { float d = meer.siegel[i].dst2(w.player.pos); if (d < b) { b = d; z = meer.siegel[i]; } } if (meer.kraken == 2) z = meer.truheOffen[2] ? meer.wal : meer.truhe[2]; }
        else for (int i = 0; i < Tiefsee.PERLEN; i++) if ((meer.gefunden >> i & 1) == 0) { float d = meer.muschel[i].dst2(w.player.pos); if (d < b) { b = d; z = meer.muschel[i]; } }
        if (z == null) return;
        float dx = z.x - w.player.pos.x, dy = z.y - w.player.pos.y - .5f, dz = z.z - w.player.pos.z;
        w.camera.yaw = MathUtils.atan2(dx, dz); w.camera.pitch = .3f - MathUtils.atan2(dy, (float) Math.hypot(dx, dz)); c.moveY = 1;
        c.actionPressed = seit > 3 && !meer.reitet && (int) (seit * 60) % 20 == 0;
    }

    /** Springt ohne Flug direkt an einen Ort: mond, station, flug, start. */
    public void test(String wohin) {
        if (wohin.equals("jet")) { w.player.jetpack = true; return; }
        if (wohin.equals("ufo")) { // auf der Erde im UFO über der Stadt
            ufoMein = true;
            float x = w.city.playerSpawn.x, z = w.city.playerSpawn.z - 6;
            ufo = new Ufo(w, x, z, 0); ufo.pos.y += 9;
            w.player.enterVehicle(w, ufo); w.player.pos.set(ufo.pos); w.camera.snapTo(w);
            return;
        }
        phase = RUHE; hoehe = 0; blende = schwarz = 0;
        switch (wohin) {
            case "start" -> { w.player.pos.set(KAP_X + 4, 0, KAP_Z + 5); los(true, false); return; }
            case "flug" -> { los(true, false); t = START_ZEIT; return; }
            case "meer" -> { w.city.fremd = meer(); ankunftMeer(); anzug.anziehen(w.player, true); }
            case "station" -> { w.city.fremd = station(); ankunftStation(); }
            default -> { w.city.fremd = mond(); mondBesetzen(); }
        }
        anzug.anziehen(w.player);
        w.city.fremd.aufwachen(w.player.pos);
        w.camera.snapTo(w);
    }
}
