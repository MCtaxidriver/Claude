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
 * Mit Freunden in derselben Stadt: Spieler, Sprüche, Schüsse, Uhrzeit und Wetter. Passanten, Verkehr und Polizei teilt
 * {@link Umfeld}, gemeinsame Aufträge, Spiele und Routen {@link Truppe}. Cheats sind in dieser Zeit gesperrt.
 */
public final class Netz {
    /** Vom Startprogramm gesetzt, null heisst kein Multiplayer auf diesem Gerät. */
    public static Leitung leitung;
    public static Netz inst;
    /** Antwort für die Serverliste, der Zeichenfaden schreibt sie, der Netzfaden liest sie. */
    private static volatile String info = "";
    static String info() { return info.isEmpty() ? "Block City|STADT|" + GameWorld.VERSION + "|1|8|" : info; }
    private void infoSchreiben() {
        String was = rennen ? "WETTRENNEN" : faenger != 0 ? "FANGIS" : truppe.angebote.size > 0 ? truppe.angebote.first().name : "FREIE FAHRT";
        info = "Block City|" + meinName() + "|" + GameWorld.VERSION + "|" + (leute.size + 1) + "|8|" + Truppe.rein(was).toUpperCase(java.util.Locale.ROOT);
    }
    public static final String[] SPRUECHE = {"HALLO!", "KOMM ZU MIR!", "STEIG EIN!", "WARTE!", "HAHA!", "HILFE!"};
    private static final float TAKT = 1 / 15f, FANG_ZEIT = 180;

    final GameWorld welt;
    public final Umfeld umfeld;
    public final Truppe truppe;
    public final Gemeinsam mehr;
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
        umfeld = new Umfeld(w, this); truppe = new Truppe(w, this);
        mehr = new Gemeinsam(w, this);
        name = saeubern(prefs() == null ? "" : prefs().getString("name", ""));
        // Nach dem Wechsel in eine andere Welt steht die Leitung noch, dann behalte ich meine Nummer
        if (leitung != null && leitung.lage() == Leitung.OFFEN) ich = nummer;
    }

    static com.badlogic.gdx.Preferences prefs() { return Gdx.app == null ? null : Gdx.app.getPreferences("blockcity-netz"); }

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
    String nameVon(int nr) { if (nr == ich) return meinName(); Mitspieler m = finde(nr); return m == null ? "SPIELER " + nr : m.name; }

    // ---------------------------------------------------------------- jedes Bild

    /** Läuft auch, wenn ich ein Menü offen habe, sonst stünde ich bei den anderen still. */
    public void update(float dt) {
        if (leitung == null) return;
        dt = Math.min(dt, .1f);
        int lage = leitung.lage();
        for (String z; (z = leitung.holen()) != null; ) try { lies(z); } catch (RuntimeException e) { if (System.getenv("BLOCKCITY_NETZ") != null) e.printStackTrace(System.out); }
        if (lage != alteLage) { if (alteLage == Leitung.OFFEN) { alleWeg(); welt.toast("Du spielst wieder allein", 3); } alteLage = lage; }
        mehr.leitung(dt);
        // Zwei am genau gleichen Ort, zum Beispiel beim ersten Start: Wir rücken auseinander
        var ich0 = welt.player; if (ich0.vehicle == null && !ich0.dead && ich0.onGround) for (Mitspieler m : leute) { if (m.vehicle != null || m.geist != null) continue; float dx = ich0.pos.x - m.pos.x, dz = ich0.pos.z - m.pos.z, d = dx * dx + dz * dz; if (d > .8f * .8f || Math.abs(ich0.pos.y - m.pos.y) > 1) continue; if (d < .0004f) { float g = (ich < m.nr ? 0 : 3.14159f); dx = (float) Math.cos(g); dz = (float) Math.sin(g); d = 1; } float k = dt * 1.6f / (float) Math.sqrt(d); ich0.pos.x += dx * k; ich0.pos.z += dz * k; }
        ch.blockcity.activities.Cheats.sperren(dabei(), welt);
        if (!dabei()) { gast(false); return; }
        String hier = wo();
        gast(!fuehre() && hier.isEmpty());
        for (int i = leute.size - 1; i >= 0; i--) {
            Mitspieler m = leute.get(i);
            m.schritt(welt, dt, m.welt.equals(hier) && m.seit < 6);
            if (m.seit > 25) weg(m);
        }
        mitfahren(); radio(dt);
        gemeinsamGesucht();
        umfeld.update(dt);
        truppe.update(dt);
        spiele(dt); mehr.schritt(dt);
        seitVorher += dt; meinSpruch -= dt; uhr -= dt; gruss -= dt; takt -= dt; schadenTakt -= dt;
        schreck -= dt; drohTakt -= dt; raumTakt -= dt;
        if (raumTakt <= 0) { raumTakt = 2; sende("RA|" + meinRaum); }
        if (gruss <= 0) { gruss = 3; vorstellen(); infoSchreiben(); }
        if (takt <= 0) { float nah = 1e9f; for (Mitspieler m : leute) nah = Math.min(nah, m.pos.dst2(welt.player.pos)); takt = nah < 90 * 90 ? 1 / 22f : nah < 300 * 300 ? TAKT : 1 / 9f; ichBin(hier); }
        if (schadenTakt <= 0) {
            schadenTakt = .1f;
            for (int i = 0; i < schaden.length; i++) {
                if (schaden[i] > 0) { sende("D|" + i + "|" + Math.round(schaden[i] * 10) / 10f + "|-1"); schaden[i] = 0; }
                if (npcSchaden[i] > 0) { sende("D|" + i + "|" + Math.round(npcSchaden[i] * 10) / 10f + "|" + npcNr[i]); npcSchaden[i] = 0; }
            }
        }
        if (uhr <= 0 && fuehre() && hier.isEmpty()) {
            uhr = 2;
            WeatherSystem ws = WeatherSystem.get(welt);
            sende("T|" + Math.round(welt.dayTime * 1000) / 1000f + "|" + (ws == null ? 0 : ws.state()) + "|" + zahl(WeatherSystem.naesse) + "|" + (ch.blockcity.world.Winter.an() ? 1 : 0));
        }
    }

    public void schneeball(Vector3 o, Vector3 r) { if (dabei()) sende("W|" + zahl(o.x) + "|" + zahl(o.y) + "|" + zahl(o.z) + "|" + zahl(r.x) + "|" + zahl(r.y) + "|" + zahl(r.z)); }
    private static float zahl(float a) { return Math.round(a * 100) / 100f; }
    public void sende(String s) { leitung.senden(s); }
    String wo() { return welt.city.fremd == null ? "" : welt.city.fremd.getClass().getSimpleName(); }

    private void vorstellen() {
        Player p = welt.player;
        sende("L|" + meinName() + "|" + farbe(p.instance, "shirt") + "," + farbe(p.instance, "pants") + "," + farbe(p.instance, "hair") + "," + p.frisur + "," + p.bart + "," + p.hut + "," + p.brille + "," + (ch.blockcity.world.Falke.an ? 1 : 0) + "|" + GameWorld.VERSION);
    }
    private static int farbe(ModelInstance m, String teil) {
        var t = m == null ? null : m.getMaterial(teil);
        ColorAttribute a = t == null ? null : (ColorAttribute) t.get(ColorAttribute.Diffuse);
        return a == null ? 0x808080ff : Color.rgba8888(a.color);
    }

    private void z(float f) { b.append('|').append(Math.round(f * 100) / 100f); }
    private void fein(float f) { b.append('|').append(Math.round(f * 10000) / 10000f); }

    private static boolean still(GameWorld w) { return w.paused; }
    private final Vector3 vorher = new Vector3();
    private float seitVorher;

    private void ichBin(String hier) {
        Player p = welt.player;
        Vehicle f = p.vehicle;
        WeaponSystem ws = WeaponSystem.get(welt);
        int waffe = ws == null ? 0 : ws.current;
        int m = (p.aiming ? 1 : 0) | (p.swimPose ? 2 : 0) | (p.onGround ? 0 : 4) | (p.dead ? 8 : 0) | (p.twoHanded ? 16 : 0) | (p.nahkampf & 3) << 5 | (p.knockdownTimer > 0 ? 128 : 0) | (welt.wantedLevel & 7) << 8 | (still(welt) ? 2048 : 0);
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
                case "I" -> { ich = nummer = Integer.parseInt(p[2]); gruss = 0; umfeld.allein(); welt.toast(leitung.gastgeber() ? "Deine Stadt ist offen. Cheats sind jetzt aus" : "Du bist in der Stadt deiner Freunde. Cheats sind aus", 4, GRUEN); }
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
                if (!m.begruesst) { m.begruesst = true; welt.toast(m.name + " ist da!", 4, m.farbe); if (p.length < 5 || !p[4].equals(GameWorld.VERSION)) welt.toast(m.name + " hat eine andere Version vom Spiel. Holt euch beide die neuste, sonst passt nicht alles zusammen", 8); ch.blockcity.audio.AudioSystem.play("pickup", .7f, 1); }
                else if (!alt.equals(m.name)) welt.toast(alt + " heisst jetzt " + m.name, 3);
            }
            case "E" -> { int i = Integer.parseInt(p[2]); if (i >= 0 && i < SPRUECHE.length) { m.spruch = SPRUECHE[i]; m.spruchZeit = 5; if (m.pos.dst2(welt.player.pos) > 40 * 40 || m.geist != null) welt.toast(m.name + ": " + m.spruch, 4, m.farbe); ch.blockcity.audio.AudioSystem.play("click", .8f, 1.3f); } }
            case "B" -> { if (!m.welt.equals(wo())) return; WeaponSystem ws = WeaponSystem.get(welt); if (ws != null) { m.recoilTimer = .14f; erschrecken(f(p[2]), f(p[4]), 55, 3); ws.fremderSchuss(v.set(f(p[2]), f(p[3]), f(p[4])), new Vector3(f(p[5]), f(p[6]), f(p[7])), Integer.parseInt(p[8])); } }
            case "b" -> { if (!m.welt.equals(wo())) return; WeaponSystem ws = WeaponSystem.get(welt); if (ws != null) ws.fremderSchuss(v.set(f(p[2]), f(p[3]), f(p[4])), new Vector3(f(p[5]), f(p[6]), f(p[7])), Integer.parseInt(p[8])); }
            case "R" -> { WeaponSystem ws = WeaponSystem.get(welt); if (ws != null && m.welt.equals(wo())) erschrecken(f(p[2]), f(p[4]), 80, 5); if (ws != null && m.welt.equals(wo())) ws.fremdeExplosion(v.set(f(p[2]), f(p[3]), f(p[4])), MathUtils.clamp(f(p[5]), 1, 15)); }
            case "W" -> { ch.blockcity.world.Winter wi = welt.system(ch.blockcity.world.Winter.class); if (wi != null && m.welt.equals(wo())) { m.punchTimer = .28f; wi.fremderBall(m, m.name, f(p[2]), f(p[3]), f(p[4]), f(p[5]), f(p[6]), f(p[7])); } }
            case "H" -> m.punchTimer = .28f;
            case "D" -> {
                if (Integer.parseInt(p[2]) != ich || welt.player.dead || !m.welt.equals(wo())) return;
                int leute = p.length > 4 ? Integer.parseInt(p[4]) : -1;
                if (leute < 0 && (truppe.beiMir(m) || Gemeinsam.frieden())) return; // wer beim gleichen Auftrag mitmacht, verletzt mich nicht
                ch.blockcity.entity.Actor wer = leute < 0 ? m : umfeld.figur(von, leute);
                welt.player.damage(MathUtils.clamp(f(p[3]), 0, 250), wer);
                WeaponSystem ws = WeaponSystem.get(welt);
                if (ws != null) ws.onPlayerShot();
                if (welt.player.dead && leute < 0) { sende("K|" + von); welt.toast(m.name + " hat dich erwischt", 4, m.farbe); }
            }
            case "HT" -> { if (m.welt.equals(wo())) ch.blockcity.npc.Tiere.get(welt).vonNetz(p); }
            case "HS" -> ch.blockcity.npc.Tiere.get(welt).schreck(p);
            case "TP" -> welt.system(ch.blockcity.world.Tierpark.class).vonNetz(p);
            case "TF" -> welt.system(ch.blockcity.world.Tierpark.class).gefuettertVon(p);
            case "K" -> { int w = Integer.parseInt(p[2]); welt.toast((w == ich ? "Du hast " : nameVon(w) + " hat ") + m.name + " erwischt", 4, w == ich ? GRUEN : m.farbe); }
            case "T" -> {
                if (fuehre() || von != fuehrer() || !wo().isEmpty()) return;
                float t = MathUtils.clamp(f(p[2]), 0, 24), d = Math.abs(t - welt.dayTime);
                if (d > .03f && d < 23.97f) welt.dayTime = d < .3f ? welt.dayTime + (t - welt.dayTime) * .5f : t;
                WeatherSystem ws = WeatherSystem.get(welt);
                if (ws != null && p.length > 5) { ws.vorgabe(Integer.parseInt(p[3]), MathUtils.clamp(f(p[4]), 0, 1)); ch.blockcity.world.Winter.vorgabe = Integer.parseInt(p[5]); }
            }
            case "TB" -> { WeatherSystem ws = WeatherSystem.get(welt); if (von == fuehrer() && ws != null) ws.blitz(f(p[2]), f(p[3])); }
            case "TA" -> { // jemand hat ein Verbrechen begangen, das nur mein Gerät gesehen hat
                if (Integer.parseInt(p[2]) == ich) welt.reportCrime(p[3], v.set(f(p[4]), 0, f(p[5])), MathUtils.clamp(Integer.parseInt(p[6]), 0, 5));
            }
            case "VH" -> { if (Integer.parseInt(p[2]) == ich && welt.wantedLevel > 0) { ch.blockcity.police.PoliceSystem ps = welt.system(ch.blockcity.police.PoliceSystem.class); if (ps != null) ps.verhaften(welt); } }
            case "KN", "KF" -> ch.blockcity.knast.Gefaengnis.get(welt).vonNetz(m, p);
            case "VS", "VD", "AH", "C", "PI", "PO" -> mehr.lies(m, p);
            case "RS", "RB", "RF", "RN", "RX" -> Raeuber.get(welt).lies(m, p);
            case "FS", "FM" -> ch.blockcity.anlass.Fasnacht.get(welt).vonNetz(m, p);
            case "KS", "KR" -> ch.blockcity.anlass.Katastrophe.get(welt).vonNetz(m, p);
            case "BA", "BJ", "BP", "BZ", "BK", "BT", "BE" -> ch.blockcity.fussball.Stadion.get(welt).vonNetz(m, p);
            case "HA", "HR" -> ch.blockcity.tier.Haustier.get(welt).vonNetz(m, p);
            case "VK" -> ch.blockcity.spass.Versteckis.get(welt).lies(m, p);
            case "XA", "XB" -> ch.blockcity.spass.Abriss.get(welt).vonNetz(p);
            case "XK", "XS", "XD" -> ch.blockcity.verkehr.Hafenkran.get(welt).vonNetz(p);
            case "LO" -> ch.blockcity.world.LoseSachen.get(welt).vonNetz(p);
            case "GE" -> ch.blockcity.tier.Gesten.los(m, Integer.parseInt(p[2]));
            case "RD" -> { m.radio = Integer.parseInt(p[2]); m.radioPos = f(p[3]); if (welt.player.vehicle instanceof Geist g && g.wer == m) ch.blockcity.audio.AudioSystem.radioVonNetz(m.radio, m.radioPos); }
            case "RW" -> { if (Integer.parseInt(p[2]) == ich && m.beifahrerVon == ich) { ch.blockcity.audio.AudioSystem.radioVonNetz(Integer.parseInt(p[3]), -1); radioTakt = .15f; } }
            case "RA" -> m.raum = Integer.parseInt(p[2]);
            case "N", "A", "U", "Q", "Y", "J", "UE", "UN", "GI", "IM", "BD", "SP" -> umfeld.lies(m, p);
            case "$B", "$V", "$Z", "$G", "$A", "$N", "$K" -> ch.blockcity.economy.Grundbuch.get(welt).lies(m, p);
            case "$X", "$Q", "$F", "$W" -> ch.blockcity.economy.Batzen.get(welt).lies(m, p);
            case "$M" -> ch.blockcity.economy.Markt.get(welt).lies(m, p);
            case "$C" -> ch.blockcity.firma.Firma.erste(welt).lies(m, p);
            case "$R" -> ch.blockcity.world.Blitzer.vonNetz(welt, m, p);
            case "F" -> fangenSetzen(Integer.parseInt(p[2]), MathUtils.clamp(f(p[3]), 0, FANG_ZEIT));
            case "G" -> rennenSetzen(f(p[2]), f(p[3]), p[4], 5, m.name);
            case "Z" -> { if (rennen) { rennen = false; welt.toast(m.name + " gewinnt das Rennen!", 5, m.farbe); ch.blockcity.audio.AudioSystem.play("gescheitert", .7f, 1); } }
            default -> truppe.lies(m, p);
        }
    }
    static float f(String s) { float f = Float.parseFloat(s); if (!(Math.abs(f) < 100000)) throw new NumberFormatException(s); return f; }
    static final Color GRUEN = new Color(.4f, 1, .5f, 1);

    private void weg(Mitspieler m) { umfeld.erben(m.nr); truppe.weg(m); m.geistWeg(welt); welt.npcs.removeValue(m, true); leute.removeValue(m, true); if (faenger == m.nr) faenger = 0; }
    private void alleWeg() { while (leute.size > 0) weg(leute.first()); umfeld.allein(); truppe.allein(); ich = nummer = 0; faenger = 0; rennen = false; }

    // ---------------------------------------------------------------- Kampf

    void treffer(Mitspieler m, float menge) { schaden[m.nr & 31] += menge; }
    private final float[] npcSchaden = new float[32];
    private final int[] npcNr = new int[32];
    /** Jemand aus meiner Stadt hat einen Mitspieler erwischt: Polizist, Bande oder ein wütender Passant. */
    void treffer(Mitspieler m, float menge, ch.blockcity.entity.Actor wer) { npcSchaden[m.nr & 31] += menge; npcNr[m.nr & 31] = wer.netzNr; }

    // ---------------------------------------------------------------- eine Stadt für alle

    /** Kleinste Nummer in der Gruppe. Dieses Gerät gibt Uhr und Wetter vor. */
    public int fuehrer() { int n = ich; for (Mitspieler m : leute) if (m.nr < n && m.welt.isEmpty() && m.seit < 6) n = m.nr; return n; }
    public boolean fuehre() { return fuehrer() == ich; }
    /** Bin ich gerade mit mindestens einem anderen in einer Stadt? */
    public static boolean zusammen() { return inst != null && inst.leute.size > 0 && inst.dabei(); }
    private boolean gast;
    private void gast(boolean ja) {
        if (gast == ja) return;
        gast = ja;
        if (ja) return;
        ch.blockcity.world.Winter.vorgabe = -1;
        WeatherSystem ws = WeatherSystem.get(welt);
        if (ws != null) ws.frei();
    }
    /** Wer nicht vorgibt, kann weder die Uhr stellen noch das Wetter wählen. Sonst steht hier der Name, der es darf. */
    public static String wetterChef() { return zusammen() && !inst.fuehre() ? inst.nameVon(inst.fuehrer()) : null; }

    /** Stehen Mitspieler bei mir, teilen wir uns Passanten, Verkehr und Polizei auf. Allein ist es 1. */
    public static float anteil(float r) {
        if (!zusammen()) return 1;
        float n = 1;
        for (Mitspieler m : inst.leute) if (m.welt.isEmpty() && m.seit < 6) n += MathUtils.clamp(1.25f - m.pos.dst(inst.welt.player.pos) / r, 0, 1);
        return 1 / n;
    }
    /** Würde ein Mitspieler sehen, wie hier jemand aus dem Nichts auftaucht? */
    public static boolean freundSieht(float x, float z, float nah, float weit) {
        if (!zusammen()) return false;
        for (Mitspieler m : inst.leute) {
            if (!m.welt.isEmpty()) continue;
            float dx = x - m.pos.x, dz = z - m.pos.z, d2 = dx * dx + dz * dz;
            if (d2 < nah * nah) return true;
            if (d2 < weit * weit && dx * m.forwardX() + dz * m.forwardZ() > .55f * Math.sqrt(d2)) return true;
        }
        return false;
    }
    public static void abgeben(ch.blockcity.entity.Actor a, float weit) { if (zusammen()) inst.umfeld.abgeben(a, weit); }
    static void bedrohe(Spur s) { if (zusammen() && inst.drohTakt <= 0) { inst.drohTakt = .6f; inst.sende("BD|" + s.wer + "|" + s.nr); } }
    private float drohTakt;
    /** Ein Mitspieler hat etwas angestellt, das nur ich bemerke. Er bekommt dafür die Sterne. */
    public static void tat(Mitspieler m, String was, Vector3 wo, int schwere) { if (zusammen()) inst.sende("TA|" + m.nr + "|" + was + "|" + Math.round(wo.x) + "|" + Math.round(wo.z) + "|" + schwere); }
    public static void gesagt(ch.blockcity.entity.Character c, String text) { if (c.netzNr != 0 && zusammen() && !(c instanceof Fremd)) inst.sende("SP|" + c.netzNr + "|" + text.replace('|', ' ')); }
    public static void blitz(float hell, float donner) { if (zusammen() && inst.fuehre()) inst.sende("TB|" + zahl(hell) + "|" + zahl(donner)); }

    /** Den nächsten Gesuchten verfolgen, egal ob das ich bin oder ein Mitspieler. */
    public static ch.blockcity.entity.Character gejagt(GameWorld w, ch.blockcity.entity.Character von, ch.blockcity.entity.Character bisher) {
        if (!zusammen()) return w.player;
        ch.blockcity.entity.Character best = w.player;
        float bd = w.wantedLevel > 0 && !w.player.dead ? w.player.pos.dst2(von.pos) * (bisher == w.player ? .6f : 1) : Float.MAX_VALUE;
        for (Mitspieler m : inst.leute) {
            if (m.sterne == 0 || m.dead || !m.hier(w)) continue;
            float d = m.pos.dst2(von.pos) * (bisher == m ? .6f : 1);
            if (d < bd && d < 120 * 120) { bd = d; best = m; }
        }
        return best;
    }
    /** Der Nächste von mir und denen, die mitmachen. Für Zombies und Banden. */
    public static ch.blockcity.entity.Character naechster(GameWorld w, Vector3 von, boolean nurTruppe) {
        if (!zusammen()) return w.player;
        ch.blockcity.entity.Character best = w.player;
        float bd = w.player.dead ? Float.MAX_VALUE : w.player.pos.dst2(von);
        for (Mitspieler m : inst.leute) {
            if (m.dead || !m.hier(w) || nurTruppe && !inst.truppe.beiMir(m)) continue;
            float d = m.pos.dst2(von);
            if (d < bd) { bd = d; best = m; }
        }
        return best;
    }
    /** Wird hier in der Nähe ein Mitspieler gesucht? Dann bleibt die Polizei da, auch wenn ich nichts angestellt habe. */
    public static boolean gesuchtNah(float x, float z, float r) {
        if (!zusammen()) return false;
        for (Mitspieler m : inst.leute) if (m.sterne > 0 && !m.dead && m.welt.isEmpty() && (m.pos.x - x) * (m.pos.x - x) + (m.pos.z - z) * (m.pos.z - z) < r * r) return true;
        return false;
    }
    public static int sterneVon(GameWorld w, ch.blockcity.entity.Character c) { return c instanceof Mitspieler m ? m.sterne : w.wantedLevel; }
    public static void verhaften(ch.blockcity.entity.Character c) { if (c instanceof Mitspieler m && zusammen()) { inst.sende("VH|" + m.nr); m.sterne = 0; } }

    private float schreck;
    private void erschrecken(float x, float z, float weit, int stufe) {
        if (schreck > 0) return;
        schreck = .4f;
        ch.blockcity.npc.PedestrianSystem ps = welt.system(ch.blockcity.npc.PedestrianSystem.class);
        if (ps != null) { ps.alarm(welt, x, z, weit, stufe, null); ps.vorfall(x, z); }
    }

    /** Wer im gleichen Auto sitzt, wird zusammen gesucht und zusammen vergessen. */
    private void gemeinsamGesucht() {
        Player p = welt.player;
        Mitspieler fahrer = p.vehicle instanceof Geist g ? g.wer : null;
        for (Mitspieler m : leute) {
            boolean zusammen = m == fahrer || m.beifahrerVon == ich && p.vehicle != null;
            if (zusammen && m.sterne > m.sterneVorher && m.sterne > welt.wantedLevel && !p.dead) { welt.wantedLevel = m.sterne; welt.toast("Ihr werdet zusammen gesucht", 3, ROT); }
            if (m == fahrer && m.sterne == 0 && m.sterneVorher > 0 && welt.wantedLevel > 0) ch.blockcity.police.WantedSystem.clear(welt);
            m.sterneVorher = m.sterne;
        }
    }

    /** Raum, den ich gerade geladen habe, damit nicht zwei Geräte die gleichen Leute hineinstellen. */
    private int meinRaum; private float raumTakt;
    public static void raum(int schluessel) { if (inst != null) { inst.meinRaum = schluessel; inst.raumTakt = 0; } }
    public static boolean raumBelegt(int schluessel) {
        if (!zusammen()) return false;
        for (Mitspieler m : inst.leute) if (m.raum == schluessel && m.welt.isEmpty()) return true;
        return false;
    }

    /** Meine Kugel, damit die anderen sie sehen und hören. */
    public static void schuss(Vector3 von, Vector3 bis) {
        Netz n = inst;
        if (n == null || !n.dabei() || n.leute.size == 0) return;
        WeaponSystem ws = WeaponSystem.get(n.welt);
        n.b.setLength(0); n.b.append('B');
        n.z(von.x); n.z(von.y); n.z(von.z); n.z(bis.x); n.z(bis.y); n.z(bis.z);
        n.sende(n.b.append('|').append(ws == null ? 0 : ws.current).toString());
    }
    /** Kugel aus der Waffe von jemandem, den ich rechne. */
    public static void npcSchuss(ch.blockcity.entity.Actor wer, Vector3 von, Vector3 bis) {
        if (!zusammen() || wer == null || wer.netzNr == 0 || wer instanceof Fremd) return;
        Netz n = inst;
        n.b.setLength(0); n.b.append('b');
        n.z(von.x); n.z(von.y); n.z(von.z); n.z(bis.x); n.z(bis.y); n.z(bis.z);
        n.sende(n.b.append('|').append(wer instanceof ch.blockcity.entity.Character c ? Math.max(1, WeaponSystem.waffeVon(c)) : 1).toString());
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
        return neben(m);
    }
    /** Stellt mich an einen freien Platz neben jemanden. */
    boolean neben(Mitspieler m) {
        Player p = welt.player;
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

    /** Wer im gleichen Auto sitzt, hört dasselbe. Der Fahrer gibt Sender und Stelle an, umschalten darf jeder. */
    private float radioTakt; private int mitMir;
    public static void radioGestellt(int sender) { Netz n = inst; if (n == null || !n.dabei()) return; if (n.welt.player.vehicle instanceof Geist g) n.sende("RW|" + g.wer.nr + "|" + sender); else n.radioTakt = 0; }
    private void radio(float dt) {
        if (welt.player.vehicle == null || welt.player.vehicle instanceof Geist) { mitMir = 0; return; } int k = 0; for (Mitspieler m : leute) if (m.beifahrerVon == ich) k++; if (k > mitMir) radioTakt = Math.min(radioTakt, .3f); mitMir = k; if (k == 0) return;
        if ((radioTakt -= dt) <= 0) { radioTakt = 4; sende("RD|" + ch.blockcity.audio.AudioSystem.radioSender() + "|" + Math.round(ch.blockcity.audio.AudioSystem.radioStelle() * 100) / 100f); }
    }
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
                p.vehicle = g; g.driver = p; ch.blockcity.audio.AudioSystem.radioVonNetz(Math.max(0, m.radio), -1);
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

    /** Führe ich, was sich hier frei bewegt? Das tut, wer von denen in der Nähe die kleinste Nummer hat. */
    public boolean chefBei(float x, float z, float weit) {
        if (!wo().isEmpty()) return false;
        for (Mitspieler m : leute) if (m.nr < ich && m.welt.isEmpty() && Math.hypot(m.pos.x - x, m.pos.z - z) < weit) return false;
        return true;
    }
}
