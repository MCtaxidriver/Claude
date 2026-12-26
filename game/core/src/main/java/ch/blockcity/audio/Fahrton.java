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
    /** Bauarten in der Reihenfolge von {@link Klaenge#MOTOR}. */
    private static final int DREI = 0, VIER = 1, DIESEL = 2, SECHS = 3, BOXER = 4, V8 = 5, RENN = 6, V10 = 7, ZWOELF = 8, ELEKTRO = 9, LASTER = 10, ZWEI = 11, TOEFF = 12, ROLLER = 13, BOOT = 14, JETSKI = 15;
    /** Leerlauf, Höchstdrehzahl, Gänge, Trägheit pro Sekunde, Lautstärke. */
    private static final float[][] WERTE = {{880, 6100, 5, 7, .95f}, {780, 5700, 5, 6.5f, .85f}, {800, 4100, 5, 5, .95f}, {720, 6700, 6, 8, 1}, {820, 7800, 6, 9.5f, 1.05f}, {640, 5400, 5, 6, 1.1f}, {900, 8700, 7, 11, 1.1f}, {980, 9400, 7, 12, 1.15f},
            {620, 5800, 7, 5.5f, .7f}, {300, 9000, 1, 9, .9f}, {560, 2250, 6, 3.5f, 1.05f}, {950, 6400, 5, 9, 1.1f}, {1300, 11800, 6, 12, 1.05f}, {1700, 7800, 1, 6, .9f}, {680, 4600, 1, 3.5f, 1}, {1200, 7900, 1, 6, 1}};
    /** Drehzahlen der Aufnahmen: leer, mittel, hoch. */
    private static final float[][] AUFNAHME = new float[Klaenge.MOTOR.length][];
    static { for (int i = 0; i < AUFNAHME.length; i++) AUFNAHME[i] = Klaenge.MOTOR[i].equals("elektro") ? new float[]{300, 3600, 6250} : Motoren.drehzahlen(Klaenge.MOTOR[i]); }
    private static boolean flott(int k) { return k == BOXER || k == RENN || k == V10 || k == TOEFF; }
    private static boolean rad(int k) { return k == ZWEI || k == TOEFF || k == ROLLER; }

    /** Was ich mir pro Fahrzeug merke. */
    static final class Merk { int klasse; float stimme = 1, vx, vz, u, last, schalt, ruhe, anlauf, weg, loch = 3, stein = 2, reise, uhr; int gang; boolean kaputt, neu = true, fuhr, turbo; }

    private final AudioSystem a;
    private final Klang[][] motor = new Klang[Klaenge.MOTOR.length][4];
    private final Klang asphalt, kies, gras, sand, nass, wasser, wind, quietschen, scharren, rotor, propeller, duese, sirene;
    private final Klang[] aufprall = new Klang[3];
    Vehicle geklaut;
    private Vehicle vorher;
    private final Actor[] nah = new Actor[2];
    private Car blaulicht;
    private float suche;

    Fahrton(AudioSystem a) {
        this.a = a;
        for (int i = 0; i < motor.length; i++) for (int k = 0; k < 4; k++) motor[i][k] = a.klang("motor_" + Klaenge.MOTOR[i] + "_" + Klaenge.ZUSTAND[k]);
        asphalt = a.klang("rollen_asphalt"); kies = a.klang("rollen_kies"); gras = a.klang("rollen_gras"); sand = a.klang("rollen_sand"); wind = a.klang("rollen_wind"); nass = a.klang("rollen_nass"); wasser = a.klang("rollen_wasser");
        quietschen = a.klang("quietschen"); scharren = a.klang("scharren"); rotor = a.klang("rotor"); propeller = a.klang("propeller"); duese = a.klang("duese"); sirene = a.klang("sirene");
        for (int i = 0; i < 3; i++) aufprall[i] = a.klang("aufprall" + i);
    }

    private static Merk merk(Vehicle v) {
        if (v.ton instanceof Merk) return (Merk) v.ton;
        Merk m = new Merk();
        v.ton = m;
        if (v instanceof Boat b) { m.klasse = b.kind == Boat.JET ? JETSKI : BOOT; m.stimme = b.kind == Boat.FISH ? 0.82f : b.kind == Boat.YACHT ? 0.72f : 1.05f; }
        else if (v instanceof Car c && c.type != null) {
            motorwahl(m, c.type);
        }
        return m;
    }

    /** Jedes Modell bekommt seinen eigenen Motor, gleiche Bauarten unterscheiden sich in der Stimmlage. */
    private static void motorwahl(Merk m, VehicleType t) {
        m.klasse = VIER;
        switch (t.id) {
            case "compact" -> m.klasse = DREI;
            case "flink" -> m.klasse = ELEKTRO;
            case "wagon" -> m.stimme = 0.92f;
            case "taxi" -> { m.klasse = DIESEL; m.stimme = 1.08f; }
            case "kurier" -> { m.klasse = DIESEL; m.stimme = 1.16f; m.turbo = true; }
            case "van" -> { m.klasse = DIESEL; m.stimme = 0.96f; }
            case "ambulance" -> { m.klasse = DIESEL; m.stimme = 0.9f; m.turbo = true; }
            case "ferien" -> { m.klasse = DIESEL; m.stimme = 0.82f; }
            case "police" -> { m.klasse = SECHS; m.stimme = 1.08f; m.turbo = true; }
            case "grat" -> { m.klasse = SECHS; m.stimme = 0.88f; }
            case "brise" -> m.klasse = SECHS;
            case "sports" -> m.klasse = BOXER;
            case "keil" -> { m.klasse = BOXER; m.stimme = 1.12f; m.turbo = true; }
            case "suv" -> { m.klasse = V8; m.stimme = 1.04f; }
            case "pickup" -> { m.klasse = V8; m.stimme = 0.9f; }
            case "armee" -> { m.klasse = LASTER; m.stimme = 1.22f; }
            case "luxury" -> m.klasse = ZWOELF;
            case "supercar" -> m.klasse = RENN;
            case VehicleType.SUPER -> m.klasse = V10;
            case ch.blockcity.entity.Wunderwagen.TYP -> { m.klasse = SECHS; m.stimme = 1.1f; m.turbo = true; }
            case "bus" -> { m.klasse = LASTER; m.stimme = 0.9f; }
            case "firetruck" -> { m.klasse = LASTER; m.stimme = 1.07f; }
            case "panzer" -> { m.klasse = LASTER; m.stimme = 0.74f; }
            case "scooter" -> m.klasse = ROLLER;
            case "sportbike" -> m.klasse = TOEFF;
            case "motorbike" -> m.klasse = ZWEI;
            default -> { if (t.style == VehicleType.STYLE_BIKE) m.klasse = TOEFF; else if (t.style == VehicleType.STYLE_TRUCK || t.style == VehicleType.STYLE_BUS) m.klasse = LASTER; }
        }
    }

    // ---------- Getriebe ----------
    private static float oben(int gang, int gaenge) { return gaenge == 1 ? 1 : (float) Math.pow((gang + 1) / (float) gaenge, 1.25) * 1.04f; }

    /** Führt Gang und Drehzahl nach. gas 0..1, s ist der Anteil an der Höchstgeschwindigkeit. */
    private static void getriebe(Merk m, float s, float gas, boolean durchdrehen, float dt) {
        int g = (int) WERTE[m.klasse][2];
        float u = s / oben(m.gang, g);
        if (m.schalt > 0) m.schalt -= dt;
        else if (m.gang < g - 1 && u > (gas > 0.3f ? 0.94f : 0.62f)) { m.gang++; m.schalt = flott(m.klasse) ? 0.1f : m.klasse == LASTER ? 0.38f : 0.2f; }
        else if (m.gang > 0 && s < oben(m.gang - 1, g) * (gas > 0.3f ? 0.74f : 0.5f)) { m.gang--; m.schalt = 0.12f; }
        u = MathUtils.clamp(s / oben(m.gang, g), 0, 1.06f);
        if (m.klasse == ELEKTRO) u = Math.min(1, s); // ein Gang, die Drehzahl folgt dem Tempo
        else if (g == 1) u = s < 0.02f ? gas * 0.25f : 0.3f + 0.7f * u * (0.55f + 0.45f * gas); // Fliehkraftkupplung, Schraube
        else if (m.gang == 0) u = Math.max(u, gas * 0.26f);
        if (durchdrehen) u = Math.max(u, 0.8f);
        m.u += (u - m.u) * Math.min(1, WERTE[m.klasse][3] * dt);
        m.last += ((m.schalt > 0 ? 0 : gas) - m.last) * Math.min(1, 9 * dt);
    }
    private static float drehzahl(Merk m) { float[] w = WERTE[m.klasse]; return w[0] + MathUtils.clamp(m.u, 0, 1.06f) * (w[1] - w[0]); }

    /** Mischt die drei Aufnahmen nach Drehzahl. So muss keine weit verstimmt werden und der Motor klingt oben anders als unten. */
    private void klinge(Merk m, float n, float laut) {
        float[] w = WERTE[m.klasse], r = AUFNAHME[m.klasse];
        Klang[] k = motor[m.klasse];
        float leer = 1 - MathUtils.clamp((n / w[0] - 1.15f) / 0.6f, 0, 1), hoch = MathUtils.clamp((n - r[1] * 1.12f) / (r[2] * 0.95f - r[1] * 1.12f), 0, 1);
        laut *= w[4];
        if (m.klasse == ELEKTRO) leer = 1 - MathUtils.clamp(m.u / 0.06f, 0, 1);
        a.schleife(AudioSystem.LEER, k[0], 0.36f * wurzel(leer) * laut, n / r[0] * m.stimme, 0);
        float fahrt = wurzel(1 - leer), gas = wurzel(m.last);
        a.schleife(AudioSystem.LAST, k[1], 0.5f * fahrt * gas * wurzel(1 - hoch) * laut, n / r[1] * m.stimme, 0);
        a.schleife(AudioSystem.HOCH, k[2], 0.5f * fahrt * gas * wurzel(hoch) * laut, n / r[2] * m.stimme, 0);
        a.schleife(AudioSystem.SCHUB, k[3], 0.4f * fahrt * wurzel(1 - m.last) * laut, n / r[1] * m.stimme, 0);
    }
    private static float wurzel(float x) { return x <= 0 ? 0 : (float) Math.sqrt(x); }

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
                else if (v == ich && m.klasse < LASTER && MathUtils.randomBoolean(0.35f)) a.an(a.klang("bremsen"), v.pos, 0.9f, 1, 0);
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
            a.schleife(AudioSystem.ROLLEN, sand, Math.min(.5f, s / 34), 1.1f + s / 90, 0);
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
        if (m.gang != gang && WERTE[m.klasse][2] > 1) {
            if (m.klasse == LASTER || flott(m.klasse)) a.spiele(a.klang("schalten"), 0.4f, 0, m.klasse == LASTER ? 0.75f : 1.15f, 0);
            if (m.gang > gang && m.turbo && gas > 0.5f) a.spiele(a.klang("turbo"), 0.55f, 0, m.stimme, 0);
            if (m.gang > gang && m.klasse == LASTER) a.spiele(a.klang("turbo"), 0.4f, 0, 0.7f, 0);
        }
        // Bei gleichmässiger Fahrt tritt der Motor zurück, sonst dröhnt er auf langen Strecken
        m.uhr += dt;
        boolean ruhig = m.gang == (int) WERTE[m.klasse][2] - 1 && gas > 0.5f && Math.abs(sp - m.reise) < 3;
        if (ruhig) m.anlauf = Math.max(-4, m.anlauf - dt); else m.anlauf = Math.min(0, m.anlauf + dt * 3);
        m.reise += (sp - m.reise) * Math.min(1, dt);
        float n = drehzahl(m) * (1 + 0.005f * MathUtils.sin(m.uhr * 5.1f) + 0.004f * MathUtils.sin(m.uhr * 8.7f)), laut = (0.66f + 0.34f * m.u) * (1 + 0.07f * m.anlauf);
        klinge(m, n, laut);
        if (sp > 16) a.schleife(AudioSystem.WIND, wind, Math.min(rad(m.klasse) ? 0.55f : 0.34f, (sp - 16) / 110), 0.8f + sp / 160, 0);
        if (b != null) { a.schleife(AudioSystem.ROLLEN, wasser, 0.05f + 0.5f * Math.min(1, sp / 22), 0.85f + sp / 90, 0); return; }
        if (c == null || luft) return;
        int bd = a.boden(v.pos);
        boolean lose = bd == 1 || bd == 2 || bd == 3;
        boolean feucht = !lose && WeatherSystem.rain > 0.25f && !ch.blockcity.world.Winter.an();
        if (lose) {
            boolean weich = bd == 2 || bd == 1 && ch.blockcity.world.Winter.an();
            a.schleife(AudioSystem.ROLLEN, weich ? sand : bd == 1 ? gras : kies, Math.min(0.46f, 0.1f + sp / 50) * Math.min(1, sp / 2), 0.86f + Math.min(0.3f, sp / 110), 0);
            // Löcher und Steine kommen nach Weg und nicht nach Zeit, darum passt es zu jedem Tempo
            m.weg += sp * dt;
            float schwer = m.klasse == LASTER ? 0.76f : rad(m.klasse) ? 1.25f : 1;
            if (m.weg > m.loch && sp > 2.5f) { m.loch = m.weg + MathUtils.random(weich ? 5f : 2.4f, 9f) * (0.6f + sp / 30); a.spiele(a.klang("holper"), Math.min(1, 0.25f + sp / 26) * MathUtils.random(0.45f, 1f), MathUtils.random(-0.4f, 0.4f), schwer, 1); }
            if (bd == 3 && m.weg > m.stein && sp > 5) { m.stein = m.weg + MathUtils.random(1.5f, 8f) * (0.6f + sp / 30); a.spiele(a.klang("stein"), MathUtils.random(0.2f, 0.7f), MathUtils.random(-0.6f, 0.6f), 1, 0); }
        } else a.schleife(AudioSystem.ROLLEN, feucht ? nass : asphalt, Math.min(feucht ? 0.4f : 0.3f, sp / 100), 0.85f + Math.min(0.3f, sp / 130), 0);
        // Quietschen: quer rutschen, Handbremse, Vollbremsung oder durchdrehende Räder
        float rutsch = MathUtils.clamp((Math.abs(c.slip) - 1.6f) / 6, 0, 1);
        if (hand && sp > 4) rutsch = Math.max(rutsch, 0.55f);
        if (hand && gas > 0.5f && sp < 9) rutsch = Math.max(rutsch, 0.6f);
        if (w.controls.moveY < -0.7f && v.speed > 9) rutsch = Math.max(rutsch, 0.4f);
        if (gas > 0.9f && m.gang == 0 && sp < 6 && sp > 0.6f && (flott(m.klasse) || m.klasse == V8)) rutsch = Math.max(rutsch, 0.35f);
        if (rutsch > 0.02f) a.schleife(AudioSystem.RUTSCHEN, lose ? scharren : quietschen, rutsch * (feucht ? 0.3f : 0.62f), (m.klasse == LASTER ? 0.72f : rad(m.klasse) ? 1.2f : 1) * (0.86f + 0.2f * Math.min(1, sp / 25)), 0);
    }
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
            float n = drehzahl(m); float[] r = AUFNAHME[m.klasse];
            int z = leer ? 0 : n > (r[1] + r[2]) * 0.5f ? 2 : 1;
            a.schleife(rolle, motor[m.klasse][z], (leer ? 0.2f : 0.3f) * WERTE[m.klasse][4] * a.ortLaut, n / r[z] * m.stimme * doppler(w, v), a.ortPan);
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
    private static String tuer(Merk m) { return m.klasse == LASTER ? "autotuer_laster" : rad(m.klasse) ? "autotuer_toeff" : "autotuer_pkw"; }
    private static String anlasser(Merk m) { return m.klasse == LASTER ? "anlassen_laster" : rad(m.klasse) || m.klasse == JETSKI ? "anlassen_toeff" : "anlassen_pkw"; }

    void eingestiegen(Vehicle v) {
        if (schlitten(v)) return;
        Merk m = merk(v);
        m.gang = 0; m.u = 0; m.last = 0;
        if (m.klasse < BOOT) a.spiele(a.klang(tuer(m)), 1, 0, 1, 2);
        boolean lief = geklaut == v || v.isAircraft() || Math.abs(v.speed) > 1;
        geklaut = null;
        if (lief || v.exploded || m.klasse == ELEKTRO) return;
        a.spaeter(anlasser(m), m.klasse < BOOT ? 0.32f : 0.05f, 1, 0, 1);
        m.anlauf = (m.klasse < BOOT ? 0.32f : 0.05f) + (m.klasse == LASTER ? 0.9f : 0.6f);
    }

    private static final String[] HUPE = {"hupe_klein", "hupe_limo", "hupe_limo", "hupe_limo", "hupe_sport", "hupe_limo", "hupe_sport", "hupe_sport", "hupe_limo", "hupe_klein", "hupe_laster", "hupe_toeff", "hupe_toeff", "hupe_roller", "hupe_boot", "hupe_boot"};
    void hupe(Vehicle v) { a.an(a.klang(HUPE[merk(v).klasse]), v.pos, v.driver == a.world.player ? 1.1f : 0.8f, 1, 2); }
}
