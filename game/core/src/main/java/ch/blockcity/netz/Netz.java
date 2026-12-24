package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.weather.WeatherSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Mit Freunden in derselben Stadt. Jedes Gerät rechnet seine eigene Stadt mit eigenem Verkehr und eigenen Passanten,
 * über das Netz gehen nur die Spieler: wo sie sind, was sie fahren, worauf sie schiessen und was sie sagen.
 */
public final class Netz {
    /** Vom Startprogramm gesetzt, null heisst kein Multiplayer auf diesem Gerät. */
    public static Leitung leitung;
    public static Netz inst;
    public static final String[] SPRUECHE = {"HALLO!", "KOMM ZU MIR!", "STEIG EIN!", "WARTE!", "HAHA!", "HILFE!"};
    private static final float TAKT = 1 / 15f, FANG_ZEIT = 180;

    final GameWorld welt;
    public final Array<Mitspieler> leute = new Array<>();
    /** Meine Nummer, 0 solange ich allein bin. */
    public int ich;
    private static int nummer;
    public String name;
    private float takt, gruss, uhr, meinSpruch;
    private int alteLage;
    private final StringBuilder b = new StringBuilder(256);
    private final Vector3 v = new Vector3();
    private final Quaternion q = new Quaternion();
    private final float[] schaden = new float[32];
    private float schadenTakt;

    // Fangis: Nummer des Fängers, 0 = kein Spiel
    public int faenger;
    public float fangZeit;
    private float schon;
    // Wettrennen
    public boolean rennen;
    public float rennStart, rennX, rennZ;
    public String rennZiel = "";

    public Netz(GameWorld w) {
        welt = w; inst = this;
        name = saeubern(prefs() == null ? "" : prefs().getString("name", ""));
        // Nach dem Wechsel in eine andere Welt steht die Leitung noch, dann behalte ich meine Nummer
        if (leitung != null && leitung.lage() == Leitung.OFFEN) ich = nummer;
    }

    private static com.badlogic.gdx.Preferences prefs() { return Gdx.app == null ? null : Gdx.app.getPreferences("blockcity-netz"); }

    public static String saeubern(String s) {
        StringBuilder o = new StringBuilder();
        for (char c : (s == null ? "" : s).toUpperCase(java.util.Locale.ROOT).toCharArray()) if (o.length() < 12 && (c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || "ÄÖÜ -".indexOf(c) >= 0)) o.append(c);
        return o.toString().trim();
    }
    public void nenne(String s) {
        name = saeubern(s);
        var p = prefs();
        if (p != null) { p.putString("name", name); p.flush(); }
        gruss = 0;
    }
    public String meinName() { return name.isEmpty() ? "SPIELER " + Math.max(1, ich) : name; }
    public boolean dabei() { return ich > 0 && leitung != null && leitung.lage() == Leitung.OFFEN; }
    public Mitspieler finde(int nr) { for (Mitspieler m : leute) if (m.nr == nr) return m; return null; }
    private String nameVon(int nr) { if (nr == ich) return meinName(); Mitspieler m = finde(nr); return m == null ? "SPIELER " + nr : m.name; }

    // ---------------------------------------------------------------- jedes Bild

    /** Läuft auch, wenn ich ein Menü offen habe, sonst stünde ich bei den anderen still. */
    public void update(float dt) {
        if (leitung == null) return;
        dt = Math.min(dt, .1f);
        int lage = leitung.lage();
        for (String z; (z = leitung.holen()) != null; ) try { lies(z); } catch (RuntimeException e) { if (System.getenv("BLOCKCITY_NETZ") != null) e.printStackTrace(System.out); }
        if (lage != alteLage) { if (alteLage == Leitung.OFFEN) { alleWeg(); welt.toast("Du spielst wieder allein", 3); } alteLage = lage; }
        if (!dabei()) return;
        String hier = wo();
        for (int i = leute.size - 1; i >= 0; i--) {
            Mitspieler m = leute.get(i);
            m.schritt(welt, dt, m.welt.equals(hier) && m.seit < 6);
            if (m.seit > 25) weg(m);
        }
        mitfahren();
        spiele(dt);
        seitVorher += dt; meinSpruch -= dt; uhr -= dt; gruss -= dt; takt -= dt; schadenTakt -= dt;
        if (gruss <= 0) { gruss = 3; vorstellen(); }
        if (takt <= 0) { takt = TAKT; ichBin(hier); }
        if (schadenTakt <= 0) {
            schadenTakt = .1f;
            for (int i = 0; i < schaden.length; i++) if (schaden[i] > 0) { sende("D|" + i + "|" + Math.round(schaden[i] * 10) / 10f); schaden[i] = 0; }
        }
        if (uhr <= 0 && leitung.gastgeber()) { uhr = 4; sende("T|" + Math.round(welt.dayTime * 1000) / 1000f); }
    }

    public void schneeball(Vector3 o, Vector3 r) { if (dabei()) sende("W|" + zahl(o.x) + "|" + zahl(o.y) + "|" + zahl(o.z) + "|" + zahl(r.x) + "|" + zahl(r.y) + "|" + zahl(r.z)); }
    private static float zahl(float a) { return Math.round(a * 100) / 100f; }
    private void sende(String s) { leitung.senden(s); }
    private String wo() { return welt.city.fremd == null ? "" : welt.city.fremd.getClass().getSimpleName(); }

    private void vorstellen() {
        Player p = welt.player;
        sende("L|" + meinName() + "|" + farbe(p.instance, "shirt") + "," + farbe(p.instance, "pants") + "," + farbe(p.instance, "hair") + "," + p.frisur + "," + p.bart + "," + p.hut + "," + p.brille);
    }
    private static int farbe(ModelInstance m, String teil) {
        var t = m == null ? null : m.getMaterial(teil);
        ColorAttribute a = t == null ? null : (ColorAttribute) t.get(ColorAttribute.Diffuse);
        return a == null ? 0x808080ff : Color.rgba8888(a.color);
    }

    private void z(float f) { b.append('|').append(Math.round(f * 100) / 100f); }
    private void fein(float f) { b.append('|').append(Math.round(f * 10000) / 10000f); }

    private final Vector3 vorher = new Vector3();
    private float seitVorher;

    private void ichBin(String hier) {
        Player p = welt.player;
        Vehicle f = p.vehicle;
        WeaponSystem ws = WeaponSystem.get(welt);
        int waffe = ws == null ? 0 : ws.current;
        int m = (p.aiming ? 1 : 0) | (p.swimPose ? 2 : 0) | (p.onGround ? 0 : 4) | (p.dead ? 8 : 0) | (p.twoHanded ? 16 : 0) | (p.nahkampf & 3) << 5 | (p.knockdownTimer > 0 ? 128 : 0);
        b.setLength(0);
        b.append('S'); z(p.pos.x); z(p.pos.y); z(p.pos.z);
        boolean gast = f instanceof Geist, still = welt.paused;
        if (f != null && !gast) {
            // Flugzeuge, Autos und Boote merken sich ihr Tempo verschieden, der zurückgelegte Weg stimmt immer
            v.set(f.pos).sub(vorher).scl(1 / Math.max(.03f, seitVorher));
            if (still || v.len2() > 150 * 150) v.setZero();
            z(v.x); z(v.y); z(v.z);
        } else { z(still ? 0 : p.vel.x); z(still || p.onGround ? 0 : p.vel.y); z(still ? 0 : p.vel.z); }
        if (f != null) vorher.set(f.pos); else vorher.set(p.pos);
        seitVorher = 0;
        fein(p.yaw);
        b.append('|').append(m).append('|').append(waffe).append('|').append(Math.round(p.health)).append('|').append(p.verreist && hier.isEmpty() ? "weg" : hier);
        b.append('|').append(gast ? ((Geist) f).wer.nr : 0);
        if (f != null && !gast && f.instance != null) {
            String art = f instanceof ch.blockcity.weltraum.Ufo ? "x:ufo" : f instanceof ch.blockcity.weltraum.Rover ? "x:rover" : f instanceof Car c && c.type != null ? "t:" + c.type.id : "m:" + welt.models.nameVon(f.instance.model);
            f.instance.transform.getRotation(q, true);
            b.append('|').append(art).append('|').append(farbe(f.instance, "paint"));
            z(f.length); z(f.width); fein(q.x); fein(q.y); fein(q.z); fein(q.w);
            if (f.showsRider()) { z(f.riderY); z(f.riderZ); z(f.riderLegDeg); z(f.riderArmDeg); }
        }
        sende(b.toString());
    }

    // ---------------------------------------------------------------- Post

    private void lies(String zeile) {
        String[] p = zeile.split("\\|", -1);
        int von = Integer.parseInt(p[0]);
        if (von == 0) {
            switch (p[1]) {
                case "I" -> { ich = nummer = Integer.parseInt(p[2]); gruss = 0; welt.toast(leitung.gastgeber() ? "Deine Stadt ist offen" : "Du bist in der Stadt deiner Freunde", 4, GRUEN); }
                case "X" -> { Mitspieler m = finde(Integer.parseInt(p[2])); if (m != null) { welt.toast(m.name + " ist gegangen", 3); weg(m); } }
                case "V" -> welt.toast("Die Stadt ist voll", 4);
                default -> { }
            }
            return;
        }
        if (von == ich || von < 0 || von > 16) return;
        Mitspieler m = finde(von);
        boolean neu = m == null;
        if (neu) { m = new Mitspieler(welt, this, von); leute.add(m); gruss = 0; }
        switch (p[1]) {
            case "S" -> m.stand(welt, p);
            case "L" -> {
                String alt = m.name, n = saeubern(p[2]);
                if (!n.isEmpty()) m.name = n;
                m.anziehen(p[3]);
                if (!m.begruesst) { m.begruesst = true; welt.toast(m.name + " ist da!", 4, m.farbe); ch.blockcity.audio.AudioSystem.play("pickup", .7f, 1); }
                else if (!alt.equals(m.name)) welt.toast(alt + " heisst jetzt " + m.name, 3);
            }
            case "E" -> { int i = Integer.parseInt(p[2]); if (i >= 0 && i < SPRUECHE.length) { m.spruch = SPRUECHE[i]; m.spruchZeit = 5; if (m.pos.dst2(welt.player.pos) > 40 * 40 || m.geist != null) welt.toast(m.name + ": " + m.spruch, 4, m.farbe); ch.blockcity.audio.AudioSystem.play("click", .8f, 1.3f); } }
            case "B" -> { if (!m.welt.equals(wo())) return; WeaponSystem ws = WeaponSystem.get(welt); if (ws != null) { m.recoilTimer = .14f; ws.fremderSchuss(v.set(f(p[2]), f(p[3]), f(p[4])), new Vector3(f(p[5]), f(p[6]), f(p[7])), Integer.parseInt(p[8])); } }
            case "R" -> { WeaponSystem ws = WeaponSystem.get(welt); if (ws != null && m.welt.equals(wo())) ws.fremdeExplosion(v.set(f(p[2]), f(p[3]), f(p[4])), MathUtils.clamp(f(p[5]), 1, 15)); }
            case "W" -> { ch.blockcity.world.Winter wi = welt.system(ch.blockcity.world.Winter.class); if (wi != null && m.welt.equals(wo())) { m.punchTimer = .28f; wi.fremderBall(m, m.name, f(p[2]), f(p[3]), f(p[4]), f(p[5]), f(p[6]), f(p[7])); } }
            case "H" -> m.punchTimer = .28f;
            case "D" -> {
                if (Integer.parseInt(p[2]) != ich || welt.player.dead || !m.welt.equals(wo())) return;
                welt.player.damage(MathUtils.clamp(f(p[3]), 0, 250), m);
                if (welt.player.dead) { sende("K|" + von); welt.toast(m.name + " hat dich erwischt", 4, m.farbe); }
            }
            case "K" -> { int w = Integer.parseInt(p[2]); welt.toast((w == ich ? "Du hast " : nameVon(w) + " hat ") + m.name + " erwischt", 4, w == ich ? GRUEN : m.farbe); }
            case "T" -> { if (von == 1) { float t = MathUtils.clamp(f(p[2]), 0, 24), d = Math.abs(t - welt.dayTime); if (d > .05f && d < 23.95f) welt.dayTime = t; } }
            case "F" -> fangenSetzen(Integer.parseInt(p[2]), MathUtils.clamp(f(p[3]), 0, FANG_ZEIT));
            case "G" -> rennenSetzen(f(p[2]), f(p[3]), p[4], 5, m.name);
            case "Z" -> { if (rennen) { rennen = false; welt.toast(m.name + " gewinnt das Rennen!", 5, m.farbe); ch.blockcity.audio.AudioSystem.play("gescheitert", .7f, 1); } }
            default -> { }
        }
    }
    private static float f(String s) { float f = Float.parseFloat(s); if (!(Math.abs(f) < 100000)) throw new NumberFormatException(s); return f; }
    private static final Color GRUEN = new Color(.4f, 1, .5f, 1);

    private void weg(Mitspieler m) { m.geistWeg(welt); welt.npcs.removeValue(m, true); leute.removeValue(m, true); if (faenger == m.nr) faenger = 0; }
    private void alleWeg() { while (leute.size > 0) weg(leute.first()); ich = nummer = 0; faenger = 0; rennen = false; }

    // ---------------------------------------------------------------- Kampf

    void treffer(Mitspieler m, float menge) { schaden[m.nr & 31] += menge; }

    /** Meine Kugel, damit die anderen sie sehen und hören. */
    public static void schuss(Vector3 von, Vector3 bis) {
        Netz n = inst;
        if (n == null || !n.dabei() || n.leute.size == 0) return;
        WeaponSystem ws = WeaponSystem.get(n.welt);
        n.b.setLength(0); n.b.append('B');
        n.z(von.x); n.z(von.y); n.z(von.z); n.z(bis.x); n.z(bis.y); n.z(bis.z);
        n.sende(n.b.append('|').append(ws == null ? 0 : ws.current).toString());
    }
    public static void explosion(Vector3 wo, float radius) {
        Netz n = inst;
        if (n == null || !n.dabei() || n.leute.size == 0) return;
        n.b.setLength(0); n.b.append('R'); n.z(wo.x); n.z(wo.y); n.z(wo.z); n.z(radius);
        n.sende(n.b.toString());
    }
    private boolean schlug;

    /** Bringt mich direkt neben einen Freund, sonst sucht man sich auf der grossen Karte ewig. Während Fangis und Rennen gilt das nicht. */
    public boolean hin(int nr) {
        Mitspieler m = finde(nr);
        Player p = welt.player;
        var ms = ch.blockcity.missions.MissionSystem.get(welt);
        if (m == null || !m.hier(welt) || m.dead || p.dead || p.vehicle != null || p.verreist || welt.city.fremd != null || faenger != 0 || rennen || ms != null && ms.active != null) return false;
        for (int i = 0; i < 24; i++) {
            float w = i * 2.4f, r = 2.5f + i * .5f, x = m.pos.x + MathUtils.sin(w) * r, z = m.pos.z + MathUtils.cos(w) * r, y = welt.groundHeight(x, z, m.pos.y + 1);
            if (Math.abs(y - m.pos.y) > 3 && m.geist == null || welt.city.isSolid(ch.blockcity.city.CityMap.cellOf(x), ch.blockcity.city.CityMap.cellOf(z), y + 1)) continue;
            p.pos.set(x, y, z); p.vel.setZero();
            p.yaw = welt.camera.yaw = MathUtils.atan2(m.pos.x - x, m.pos.z - z);
            welt.camera.snapTo(welt);
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- Mitfahren

    private void mitfahren() {
        Player p = welt.player;
        boolean schlaegt = p.punchTimer > 0;
        if (schlaegt && !schlug) sende("H");
        schlug = schlaegt;
        if (p.vehicle != null || p.dead || p.verreist || welt.paused || p.reachVehicle != null) return;
        for (Mitspieler m : leute) {
            Geist g = m.geist;
            if (g == null || !welt.vehicles.contains(g, true) || Math.abs(g.speed) > 9) continue;
            float r = Math.max(g.length, g.width) * .5f + 2;
            if (g.pos.dst2(p.pos) > r * r) continue;
            if (p.actionContext && !"MITFAHREN".equals(p.actionContextLabel)) return;
            p.claimAction("MITFAHREN");
            if (welt.controls.actionPressed) {
                welt.controls.actionPressed = false;
                p.vehicle = g; g.driver = p;
                welt.toast("Du fährst bei " + m.name + " mit", 3, m.farbe);
            }
            return;
        }
    }

    // ---------------------------------------------------------------- Sprüche und Spiele

    public void sage(int i) { sende("E|" + i); meinSpruch = 5; welt.toast("Du: " + SPRUECHE[i], 3); }

    /** Wer am Schluss Fänger ist, verliert. Weitergeben geht zu Fuss und im Auto. */
    public void fangenStarten() {
        if (leute.size == 0) return;
        int k = MathUtils.random(leute.size);
        int wer = k == leute.size ? ich : leute.get(k).nr;
        fangenSetzen(wer, FANG_ZEIT);
        sende("F|" + wer + "|" + FANG_ZEIT);
    }
    public void fangenStoppen() { fangenSetzen(0, 0); sende("F|0|0"); }

    private void fangenSetzen(int wer, float zeit) {
        boolean start = faenger == 0 && wer != 0;
        if (wer == 0 && faenger != 0) welt.toast("Fangis ist fertig", 3);
        if (wer != faenger && wer != 0) {
            if (start) welt.toast("FANGIS! 3 Minuten", 3, GRUEN);
            welt.toast(wer == ich ? "Du bist der Fänger!" : nameVon(wer) + " ist der Fänger", 4, wer == ich ? ROT : Color.WHITE);
            ch.blockcity.audio.AudioSystem.play("gong", .8f, 1.2f);
            schon = 3;
        }
        faenger = wer; fangZeit = zeit;
    }
    private static final Color ROT = new Color(1, .4f, .35f, 1);

    public void rennenStarten() {
        if (leute.size == 0) return;
        Player p = welt.player;
        Array<ch.blockcity.city.CityMap.PointOfInterest> gut = new Array<>();
        for (var o : welt.city.pois) { float d = o.pos.dst(p.pos); if (d > 500 && d < 1100 && o.name != null) gut.add(o); }
        if (gut.size == 0) return;
        var o = gut.random();
        String n = o.name.replace('|', ' ');
        sende("G|" + Math.round(o.pos.x) + "|" + Math.round(o.pos.z) + "|" + n);
        rennenSetzen(Math.round(o.pos.x), Math.round(o.pos.z), n, 5, "Du");
    }
    private void rennenSetzen(float x, float z, String ziel, float start, String wer) {
        rennen = true; rennX = x; rennZ = z; rennZiel = ziel.length() > 30 ? ziel.substring(0, 30) : ziel; rennStart = start;
        welt.toast("Wettrennen zu: " + rennZiel, 5, GRUEN);
        var gps = ch.blockcity.nav.Navigator.get(welt);
        if (gps != null) { gps.setWaypoint(x, z, rennZiel); gps.refresh(welt); }
    }

    private void spiele(float dt) {
        Player p = welt.player;
        if (faenger != 0) {
            fangZeit -= dt; schon -= dt;
            if (fangZeit <= 0) {
                welt.toast(faenger == ich ? "Zeit um, du hast verloren!" : "Zeit um, " + nameVon(faenger) + " hat verloren!", 5, faenger == ich ? ROT : GRUEN);
                if (faenger != ich) welt.addMoney(300, "Fangis gewonnen");
                faenger = 0;
            } else if (faenger == ich && schon <= 0 && !p.dead) for (Mitspieler m : leute) {
                if (m.dead || !m.welt.equals(wo()) || m.seit > 2) continue;
                float r = (p.vehicle != null ? p.vehicle.length * .5f : .5f) + (m.geist != null ? m.geist.length * .5f : .5f) + 1.1f;
                if (m.pos.dst2(p.pos) < r * r) { float rest = fangZeit; fangenSetzen(m.nr, rest); sende("F|" + m.nr + "|" + Math.round(rest)); break; }
            }
        }
        if (rennen) {
            float vorher = rennStart;
            rennStart -= dt;
            if (rennStart > -1 && MathUtils.ceil(vorher) != MathUtils.ceil(rennStart)) ch.blockcity.audio.AudioSystem.play("click", 1, rennStart <= 0 ? 1.6f : 1);
            float dx = p.pos.x - rennX, dz = p.pos.z - rennZ;
            if (rennStart < 0 && !(p.vehicle instanceof Geist) && dx * dx + dz * dz < 22 * 22 && !p.dead) {
                rennen = false; sende("Z");
                welt.toast("Du gewinnst das Rennen!", 5, GRUEN);
                welt.addMoney(500, "Wettrennen gewonnen");
                ch.blockcity.audio.AudioSystem.play("kasse", 1, 1);
            }
            if (rennStart < -600) rennen = false;
        }
    }
}
