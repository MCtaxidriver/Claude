package ch.blockcity.audio;

import ch.blockcity.GameWorld;
import ch.blockcity.aircraft.Aircraft;
import ch.blockcity.aircraft.Airplane;
import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.audio.Klaenge.Klang;
import ch.blockcity.boats.Boat;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.police.PoliceSystem;
import ch.blockcity.vehicles.VehicleType;
import ch.blockcity.weather.WeatherSystem;
import com.badlogic.gdx.math.MathUtils;

/** Alles, was von Fahrzeugen kommt. Ich beobachte nur Tempo und Richtung, darum braucht die Fahrlogik keine Aufrufe. */
final class Fahrton {
    private static final int KLEIN = 0, LIMO = 1, SPORT = 2, LASTER = 3, TOEFF = 4, ROLLER = 5, BOOT = 6, JETSKI = 7;
    /** Leerlauf, Höchstdrehzahl, Drehzahl der Aufnahmen (leer und gefahren), Gänge, Trägheit pro Sekunde. */
    private static final float[][] WERTE = {{900, 6000, 900, 3000, 5, 7}, {800, 5600, 800, 3000, 5, 6}, {850, 7600, 850, 3900, 6, 9}, {600, 2350, 600, 1250, 6, 3.5f},
            {1300, 10800, 1300, 5600, 6, 11}, {1700, 8200, 1700, 4500, 1, 6}, {750, 4800, 750, 2600, 1, 3.5f}, {1200, 8200, 1200, 4700, 1, 6}};

    /** Was ich mir pro Fahrzeug merke. */
    static final class Merk { int klasse; float stimme = 1, vx, vz, u, last, schalt, ruhe, anlauf; int gang; boolean kaputt, neu = true, fuhr; }

    private final AudioSystem a;
    private final Klang[][] motor = new Klang[Klaenge.MOTOR.length][3];
    private final Klang asphalt, natur, nass, wasser, quietschen, scharren, rotor, propeller, duese, sirene;
    private final Klang[] aufprall = new Klang[3];
    Vehicle geklaut;
    private Vehicle vorher;
    private final Actor[] nah = new Actor[2];
    private Car blaulicht;
    private float suche;

    Fahrton(AudioSystem a) {
        this.a = a;
        for (int i = 0; i < motor.length; i++) for (int k = 0; k < 3; k++) motor[i][k] = a.klang("motor_" + Klaenge.MOTOR[i] + "_" + Klaenge.ZUSTAND[k]);
        asphalt = a.klang("rollen_asphalt"); natur = a.klang("rollen_natur"); nass = a.klang("rollen_nass"); wasser = a.klang("rollen_wasser");
        quietschen = a.klang("quietschen"); scharren = a.klang("scharren"); rotor = a.klang("rotor"); propeller = a.klang("propeller"); duese = a.klang("duese"); sirene = a.klang("sirene");
        for (int i = 0; i < 3; i++) aufprall[i] = a.klang("aufprall" + i);
    }

    private static Merk merk(Vehicle v) {
        if (v.ton instanceof Merk) return (Merk) v.ton;
        Merk m = new Merk();
        v.ton = m;
        if (v instanceof Boat b) { m.klasse = b.kind == Boat.JET ? JETSKI : BOOT; m.stimme = b.kind == Boat.FISH ? 0.82f : b.kind == Boat.YACHT ? 0.72f : 1.05f; }
        else if (v instanceof Car c && c.type != null) {
            VehicleType t = c.type;
            m.klasse = LIMO;
            if (t.style == VehicleType.STYLE_BIKE) { m.klasse = t.id.equals("scooter") ? ROLLER : TOEFF; m.stimme = t.id.equals("sportbike") ? 1.1f : 0.92f; }
            else if (t.style == VehicleType.STYLE_TRUCK || t.style == VehicleType.STYLE_BUS) { m.klasse = LASTER; m.stimme = t.style == VehicleType.STYLE_BUS ? 0.9f : 1; }
            else switch (t.id) {
                case "compact", "flink" -> { m.klasse = KLEIN; m.stimme = t.id.equals("flink") ? 1.1f : 1; }
                case "supercar", "sports", "brise", "keil", "tornado" -> { m.klasse = SPORT; m.stimme = t.id.equals("tornado") ? 1.2f : t.id.equals("supercar") ? 1.12f : t.id.equals("keil") ? 1.06f : t.id.equals("brise") ? 0.93f : 1; }
                case "suv", "van", "pickup", "ambulance", "ferien", "grat", "kurier" -> m.stimme = 0.84f;
                case "luxury" -> m.stimme = 0.9f;
                case "police" -> m.stimme = 1.06f;
                default -> { }
            }
        }
        return m;
    }

    // ---------- Getriebe ----------
    private static float oben(int gang, int gaenge) { return gaenge == 1 ? 1 : (float) Math.pow((gang + 1) / (float) gaenge, 1.25) * 1.04f; }

    /** Führt Gang und Drehzahl nach. gas 0..1, s ist der Anteil an der Höchstgeschwindigkeit. */
    private static void getriebe(Merk m, float s, float gas, boolean durchdrehen, float dt) {
        int g = (int) WERTE[m.klasse][4];
        float u = s / oben(m.gang, g);
        if (m.schalt > 0) m.schalt -= dt;
        else if (m.gang < g - 1 && u > (gas > 0.3f ? 0.94f : 0.62f)) { m.gang++; m.schalt = 0.2f; }
        else if (m.gang > 0 && s < oben(m.gang - 1, g) * (gas > 0.3f ? 0.74f : 0.5f)) { m.gang--; m.schalt = 0.12f; }
        u = MathUtils.clamp(s / oben(m.gang, g), 0, 1.06f);
        if (g == 1) u = s < 0.02f ? gas * 0.25f : 0.3f + 0.7f * u * (0.55f + 0.45f * gas); // Fliehkraftkupplung, Schraube
        else if (m.gang == 0) u = Math.max(u, gas * 0.26f);
        if (durchdrehen) u = Math.max(u, 0.8f);
        m.u += (u - m.u) * Math.min(1, WERTE[m.klasse][5] * dt);
        m.last += ((m.schalt > 0 ? 0 : gas) - m.last) * Math.min(1, 9 * dt);
    }
    private static float drehzahl(Merk m) { float[] w = WERTE[m.klasse]; return w[0] + MathUtils.clamp(m.u, 0, 1.06f) * (w[1] - w[0]); }

    // ---------- Takt ----------
    void takt(GameWorld w, float dt) {
        Player p = w.player;
        Vehicle ich = p.vehicle;
        if (vorher != null && ich == null && !p.dead) { // ausgestiegen
            Merk m = merk(vorher);
            if (!vorher.exploded && m.klasse < BOOT && !vorher.isAircraft() && !schlitten(vorher)) a.an(a.klang(tuer(m)), vorher.pos, 1.2f, 1, 2);
        }
        vorher = ich;
        beobachten(w, ich, dt);
        if (ich instanceof Aircraft f) flug(w, f);
        else if (ich != null) fahren(w, ich, dt);
        verkehr(w, ich, dt);
    }

    /** Aufprall und Explosion aus Geschwindigkeitssprüngen erkennen. */
    private void beobachten(GameWorld w, Vehicle ich, float dt) {
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            float d2 = v.pos.dst2(p(w));
            if (d2 > 150 * 150 && v.ton == null) continue;
            Merk m = merk(v);
            float vx = v.forwardX() * v.speed, vz = v.forwardZ() * v.speed;
            if (v instanceof Car c) { vx = c.worldVx(); vz = c.worldVz(); }
            float dv = (float) Math.sqrt((vx - m.vx) * (vx - m.vx) + (vz - m.vz) * (vz - m.vz)) - 40 * dt;
            m.vx = vx; m.vz = vz;
            if (m.ruhe > 0) m.ruhe -= dt;
            if (v.exploded && !m.kaputt && !m.neu) AudioSystem.explosion(v.pos);
            else if (!m.neu && !v.isAircraft() && dv > 2.2f && m.ruhe <= 0 && d2 < 95 * 95) {
                int st = dv < 5.5f ? 0 : dv < 12 ? 1 : 2;
                a.an(aufprall[st], v.pos, v == ich ? 1.5f : 0.9f, v instanceof Car c && c.mass > 5000 ? 0.8f : 1, v == ich ? 3 : aufprall[st].rang);
                m.ruhe = 0.28f;
            }
            m.kaputt = v.exploded; m.neu = false;
            // Lastwagen und Busse zischen beim Anhalten
            float sp = Math.abs(v.speed);
            if (sp > 4) m.fuhr = true;
            else if (sp < 0.5f && m.fuhr) {
                m.fuhr = false;
                if (m.klasse == LASTER && v instanceof Car && d2 < 45 * 45 && !v.exploded) a.an(a.klang("druckluft"), v.pos, 1, 1, 1);
                else if (v == ich && m.klasse <= LIMO && MathUtils.randomBoolean(0.35f)) a.an(a.klang("bremsen"), v.pos, 0.9f, 1, 0);
            }
        }
    }
    private static com.badlogic.gdx.math.Vector3 p(GameWorld w) { return w.player.pos; }

    /** Der Schlitten hat keinen Motor, da höre ich nur Kufen und Fahrtwind. */
    private static boolean schlitten(Vehicle v) { return v instanceof Car c && c.type != null && c.type.id.equals("schlitten"); }

    private void fahren(GameWorld w, Vehicle v, float dt) {
        Merk m = merk(v);
        if (v.exploded || v.dead) return;
        if (schlitten(v)) {
            float s = Math.abs(v.speed);
            if (((Car) v).stAir) s *= .3f;
            a.schleife(AudioSystem.ROLLEN, natur, Math.min(.5f, s / 34), 1.15f + s / 60, 0);
            a.schleife(AudioSystem.LAST, a.klang("gegend_wind"), Math.min(.6f, s / 45), 1 + s / 70, 0);
            return;
        }
        if (m.anlauf > 0 && (m.anlauf -= dt) > 0) return; // der Anlasser dreht noch
        Car c = v instanceof Car ? (Car) v : null;
        Boat b = v instanceof Boat ? (Boat) v : null;
        float gas = Math.max(0, w.controls.moveY), sp = Math.abs(v.speed), max = c != null ? c.maxSpeed : b != null ? b.maxSpeed : 35;
        if (v.speed < -0.3f) gas = Math.max(0, -w.controls.moveY);
        boolean hand = w.controls.brake, luft = c != null && c.stAir;
        int gang = m.gang;
        getriebe(m, sp / max, gas, luft && gas > 0.1f || hand && gas > 0.5f && sp < 9 && c != null, dt);
        if (m.gang != gang && (m.klasse == LASTER || m.klasse == SPORT)) a.spiele(a.klang("schalten"), 0.5f, 0, m.klasse == LASTER ? 0.75f : 1.1f, 0);
        float n = drehzahl(m), leer = 1 - MathUtils.clamp((n / WERTE[m.klasse][0] - 1.12f) / 0.55f, 0, 1), laut = 0.62f + 0.38f * m.u;
        a.schleife(AudioSystem.LEER, motor[m.klasse][0], 0.34f * leer, n / WERTE[m.klasse][2] * m.stimme, 0);
        float h = n / WERTE[m.klasse][3] * m.stimme;
        a.schleife(AudioSystem.LAST, motor[m.klasse][1], 0.46f * (1 - leer) * m.last * laut, h, 0);
        a.schleife(AudioSystem.SCHUB, motor[m.klasse][2], 0.36f * (1 - leer) * (1 - m.last) * laut, h, 0);
        if (b != null) { a.schleife(AudioSystem.ROLLEN, wasser, 0.05f + 0.55f * Math.min(1, sp / 22), 0.75f + sp / 50, 0); return; }
        if (c == null || luft) return;
        boolean lose = !fest(w, v);
        boolean feucht = !lose && WeatherSystem.rain > 0.25f && !ch.blockcity.world.Winter.an();
        a.schleife(AudioSystem.ROLLEN, lose ? natur : feucht ? nass : asphalt, Math.min(0.8f, sp / (lose ? 26 : 42)), 0.7f + sp / 55, 0);
        // Quietschen: quer rutschen, Handbremse, Vollbremsung oder durchdrehende Räder
        float rutsch = MathUtils.clamp((Math.abs(c.slip) - 1.6f) / 6, 0, 1);
        if (hand && sp > 4) rutsch = Math.max(rutsch, 0.55f);
        if (hand && gas > 0.5f && sp < 9) rutsch = Math.max(rutsch, 0.6f);
        if (w.controls.moveY < -0.7f && v.speed > 9) rutsch = Math.max(rutsch, 0.4f);
        if (gas > 0.9f && m.gang == 0 && sp < 6 && sp > 0.6f && m.klasse == SPORT) rutsch = Math.max(rutsch, 0.35f);
        if (rutsch > 0.02f) a.schleife(AudioSystem.RUTSCHEN, lose ? scharren : quietschen, rutsch * (feucht ? 0.3f : 0.62f), (m.klasse == LASTER ? 0.72f : m.klasse >= TOEFF ? 1.2f : 1) * (0.86f + 0.2f * Math.min(1, sp / 25)), 0);
    }
    private boolean fest(GameWorld w, Vehicle v) { int b = a.boden(v.pos); return b != 1 && b != 2 && b != 3; }

    private void flug(GameWorld w, Aircraft f) {
        if (f.exploded) return;
        float s = Math.abs(f.speed);
        if (f instanceof Helicopter) { float n = f.throttle; a.schleife(AudioSystem.LAST, rotor, 0.15f + 0.45f * n, 0.5f + 0.5f * n + s / 300 + MathUtils.clamp(f.vel.y, -6, 6) * 0.008f, 0); }
        else if (((Airplane) f).duese()) a.schleife(AudioSystem.LAST, duese, 0.2f + 0.45f * f.throttle, 0.6f + 0.55f * f.throttle + s / 900, 0);
        else a.schleife(AudioSystem.LAST, propeller, 0.28f + 0.32f * f.throttle, 0.55f + 0.5f * f.throttle + s / 420, 0);
        if (!f.grounded) a.schleife(AudioSystem.ROLLEN, a.klang("gegend_wind"), Math.min(0.55f, s / 130), 1 + s / 160, 0);
        else if (s > 2) a.schleife(AudioSystem.ROLLEN, asphalt, Math.min(0.5f, s / 60), 0.7f + s / 60, 0);
    }

    /** Die zwei nächsten fahrenden Fahrzeuge und das nächste Blaulicht. */
    private void verkehr(GameWorld w, Vehicle ich, float dt) {
        suche -= dt;
        if (suche <= 0) {
            suche = 0.3f;
            Actor a0 = null, a1 = null; float d0 = 1e9f, d1 = 1e9f, ds = 95 * 95;
            blaulicht = null;
            for (int i = 0; i < w.vehicles.size; i++) {
                Vehicle v = w.vehicles.get(i);
                if (v == ich || v.exploded || v.removed || schlitten(v)) continue;
                float d = v.pos.dst2(w.player.pos);
                if (v instanceof Car c && sirene(w, c) && d < ds) { ds = d; blaulicht = c; }
                boolean flug = v instanceof Aircraft f && f.engineOn;
                if (v.driver == null && !flug || !flug && Math.abs(v.speed) < 0.4f && d > 144) continue;
                if (flug) d *= 0.12f;
                if (v == nah[0] || v == nah[1]) d *= 0.7f; // nicht ständig hin und her wechseln
                if (d > 50 * 50) continue;
                if (d < d0) { a1 = a0; d1 = d0; a0 = v; d0 = d; } else if (d < d1) { a1 = v; d1 = d; }
            }
            PoliceSystem ps = w.system(PoliceSystem.class);
            if (ps != null && ps.heli != null) { a1 = a0; a0 = ps.heli; }
            // Wer schon eine Rolle hat, behält sie
            if (a0 == nah[1] || a1 == nah[0]) { Actor t = a0; a0 = a1; a1 = t; }
            nah[0] = a0; nah[1] = a1;
        }
        for (int i = 0; i < 2; i++) {
            Actor q = nah[i];
            if (q == null || q.removed || q == ich) continue;
            int rolle = i == 0 ? AudioSystem.VERKEHR : AudioSystem.VERKEHR2;
            if (!(q instanceof Vehicle v)) { if (a.ort(q.pos, 170)) a.schleife(rolle, rotor, 0.55f * a.ortLaut, 1, a.ortPan); continue; }
            Merk m = merk(v);
            if (v instanceof Aircraft f) { if (a.ort(v.pos, 190)) a.schleife(rolle, f instanceof Helicopter ? rotor : ((Airplane) f).duese() ? duese : propeller, 0.55f * a.ortLaut, (0.6f + 0.4f * f.throttle) * doppler(w, v), a.ortPan); continue; }
            float sp = Math.abs(v.speed), max = v instanceof Car c ? c.maxSpeed : 25;
            getriebe(m, sp / max, sp > 1 ? 0.6f : 0, false, dt);
            if (!a.ort(v.pos, 58)) continue;
            boolean leer = m.u < 0.07f;
            float n = drehzahl(m);
            a.schleife(rolle, motor[m.klasse][leer ? 0 : 1], (leer ? 0.2f : 0.3f) * a.ortLaut, n / WERTE[m.klasse][leer ? 2 : 3] * m.stimme * doppler(w, v), a.ortPan);
        }
        if (blaulicht != null && sirene(w, blaulicht) && !blaulicht.exploded) {
            if (blaulicht == ich) a.schleife(AudioSystem.SIRENE, sirene, 0.3f, 1, 0);
            else if (a.ort(blaulicht.pos, 120)) a.schleife(AudioSystem.SIRENE, sirene, 0.5f * a.ortLaut + 0.015f, doppler(w, blaulicht), a.ortPan);
        } else if (ich instanceof Car c && c.sirenOn) a.schleife(AudioSystem.SIRENE, sirene, 0.3f, 1, 0);
    }

    /** Blaulicht an, oder eine Streife ist hinter mir her. */
    private static boolean sirene(GameWorld w, Car c) { return c.sirenOn || c.police && w.wantedLevel > 0 && c.driver instanceof ch.blockcity.police.Officer; }

    /** Kommt etwas auf mich zu, klingt es höher, danach tiefer. */
    private static float doppler(GameWorld w, Vehicle v) {
        float dx = w.player.pos.x - v.pos.x, dz = w.player.pos.z - v.pos.z, d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d < 2) return 1;
        float mx = w.player.vel.x, mz = w.player.vel.z;
        if (w.player.vehicle != null) { mx = w.player.vehicle.forwardX() * w.player.vehicle.speed; mz = w.player.vehicle.forwardZ() * w.player.vehicle.speed; }
        float r = ((v.forwardX() * v.speed - mx) * dx + (v.forwardZ() * v.speed - mz) * dz) / d;
        return MathUtils.clamp(1 / (1 - r / 343), 0.8f, 1.25f);
    }

    // ---------- Ereignisse ----------
    private static String tuer(Merk m) { return m.klasse == LASTER ? "autotuer_laster" : m.klasse == TOEFF || m.klasse == ROLLER ? "autotuer_toeff" : "autotuer_pkw"; }
    private static String anlasser(Merk m) { return m.klasse == LASTER ? "anlassen_laster" : m.klasse == TOEFF || m.klasse == ROLLER || m.klasse == JETSKI ? "anlassen_toeff" : "anlassen_pkw"; }

    void eingestiegen(Vehicle v) {
        if (schlitten(v)) return;
        Merk m = merk(v);
        m.gang = 0; m.u = 0; m.last = 0;
        if (m.klasse < BOOT) a.spiele(a.klang(tuer(m)), 1, 0, 1, 2);
        boolean lief = geklaut == v || v.isAircraft() || Math.abs(v.speed) > 1;
        geklaut = null;
        if (lief || v.exploded) return;
        a.spaeter(anlasser(m), m.klasse < BOOT ? 0.32f : 0.05f, 1, 0, 1);
        m.anlauf = (m.klasse < BOOT ? 0.32f : 0.05f) + (m.klasse == LASTER ? 0.9f : 0.6f);
    }

    private static final String[] HUPE = {"hupe_klein", "hupe_limo", "hupe_sport", "hupe_laster", "hupe_toeff", "hupe_roller", "hupe_boot", "hupe_boot"};
    void hupe(Vehicle v) { a.an(a.klang(HUPE[merk(v).klasse]), v.pos, v.driver == a.world.player ? 1.1f : 0.8f, 1, 2); }
}
