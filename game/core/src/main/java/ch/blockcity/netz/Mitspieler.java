package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.HumanLook;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Ein anderer Spieler in meiner Stadt. Seine Schritte kommen über das Netz, Schaden schicke ich ihm zurück. */
public final class Mitspieler extends Character {
    private static final Color[] FARBEN = {new Color(1, .8f, .2f, 1), new Color(.35f, .75f, 1, 1), new Color(.45f, 1, .5f, 1), new Color(1, .5f, .85f, 1),
            new Color(1, .55f, .25f, 1), new Color(.75f, .6f, 1, 1), new Color(.5f, 1, .95f, 1), new Color(1, .4f, .4f, 1)};
    public final int nr;
    public final Color farbe;
    public String name;
    /** Letzter Spruch und wie lange er noch über dem Kopf steht. */
    public String spruch = "";
    public float spruchZeit;
    /** Waffe in der Hand, Nummer wie im WeaponSystem. */
    public int waffe;
    public Geist geist;
    /** Bei wem fährt er mit? 0 = bei niemandem. */
    int beifahrerVon, radio = -1; float radioPos = -1;
    /** Welche Welt: leer für die Stadt, sonst Mond, Raumstation und so weiter. */
    String welt = "";
    float seit;
    private final Vector3 ziel = new Vector3(), zielVel = new Vector3();
    private float zielYaw;
    boolean begruesst;
    /** Fahndungssterne, dazu der Stand vom letzten Bild. */
    public int sterne; int sterneVorher;
    /** Haus, das er gerade geladen hat. */
    int raum;
    public int raum() { return raum; }
    /** Seine Läden, sein Vermögen, seine Immobilien und die Summe seiner Fähigkeiten. */
    public final java.util.HashSet<String> besitz = new java.util.HashSet<>();
    public long vermoegen; public int immobilien, level;
    /** Bei wessen Auftrag er mithilft, und sein Stand im Spiel um Punkte. */
    public int chef, duell, duellWert;
    public String duellText = "";
    public boolean duellFertig;
    /** Rennen: nächster Checkpoint und wie weit er dorthin noch hat. */
    public int rennPunkt; public float rennWeg, rennAlter;
    /** Seine Route auf der Karte. */
    public boolean hatZiel, teilt;
    public float zielX, zielZ;
    public String zielName = "";
    /** Zustand seines Autos: Leben 0 bis 1, Merker 1 Wrack, 2 Sirene, 4 Hupe, 8 bremst. Antwortzeit in ms, -1 unbekannt. */
    public float autoLeben = 1; public int autoMerker, ping = -1;
    /** Beim Versteckis: 0 ist ein Mensch, sonst ein Möbel. */
    public int moebel;
    /** Hat ein Menü offen. */
    public boolean pausiert;
    private boolean zielt, neu = true;
    private String aussehen = "";
    private final Netz netz;

    Mitspieler(GameWorld w, Netz netz, int nr) {
        this.netz = netz; this.nr = nr; name = "SPIELER " + nr; farbe = FARBEN[(nr - 1 & 7)];
        initModel(w, farbe, new Color(.2f, .25f, .4f, 1), null);
        maxHealth = health = 200;
    }

    /** Hemd, Hose, Haarfarbe, Frisur, Bart, Hut, Brille. */
    void anziehen(String s) {
        if (s.equals(aussehen)) return;
        String[] p = s.split(",");
        if (p.length < 7) return;
        aussehen = s;
        int[] z = new int[7];
        for (int i = 0; i < 7; i++) z[i] = Integer.parseInt(p[i]);
        setColors(new Color(z[0]), new Color(z[1]), null);
        instance.getMaterial("hair").set(ColorAttribute.createDiffuse(new Color(z[2])));
        HumanLook.kopf(instance, z[3], z[4], z[5], z[6]);
        ch.blockcity.world.Falke.kleiden(instance, p.length > 7 && p[7].equals("1"));
    }

    /** Stand vom anderen Gerät: x y z vx vy vz yaw merker waffe gesundheit welt mitfahrtBei, danach das Fahrzeug. */
    void stand(GameWorld w, String[] p) {
        seit = 0;
        ziel.set(zahl(p[2]), zahl(p[3]), zahl(p[4]));
        zielVel.set(zahl(p[5]), zahl(p[6]), zahl(p[7])).limit(150);
        zielYaw = zahl(p[8]);
        int m = Integer.parseInt(p[9]);
        zielt = (m & 1) != 0; swimPose = (m & 2) != 0; onGround = (m & 4) == 0; dead = (m & 8) != 0;
        twoHanded = (m & 16) != 0; nahkampf = m >> 5 & 3;
        if ((m & 128) != 0) knockdownTimer = .25f;
        sterne = m >> 8 & 7; pausiert = (m & 2048) != 0;
        waffe = MathUtils.clamp(Integer.parseInt(p[10]), 0, 63);
        health = zahl(p[11]);
        welt = p[12]; beifahrerVon = Integer.parseInt(p[13]);
        if (p.length >= 22) {
            if (geist == null || !geist.art.equals(p[14])) { geistWeg(w); autoLeben = 1; autoMerker = 0; geist = new Geist(w, this, p[14], Integer.parseInt(p[15]), zahl(p[16]), zahl(p[17])); }
            geist.ziel.set(ziel); geist.zielVel.set(zielVel);
            geist.lage.set(zahl(p[18]), zahl(p[19]), zahl(p[20]), zahl(p[21])).nor();
            geist.sitz = p.length >= 26;
            if (geist.sitz) { geist.riderY = zahl(p[22]); geist.riderZ = zahl(p[23]); geist.riderLegDeg = zahl(p[24]); geist.riderArmDeg = zahl(p[25]); }
        } else geistWeg(w);
    }
    private static float zahl(String s) { float f = Float.parseFloat(s); if (!(Math.abs(f) < 100000)) throw new NumberFormatException(s); return f; }

    public float tempo() { return (float) Math.sqrt(zielVel.x * zielVel.x + zielVel.z * zielVel.z); }
    /** Ist er im gleichen Gebiet wie ich, also nicht zum Beispiel auf dem Mond? */
    public boolean hier(GameWorld w) { return w.npcs.contains(this, true); }

    void geistWeg(GameWorld w) {
        if (geist == null) return;
        if (w.player.vehicle == geist) w.player.exitVehicle(w);
        w.vehicles.removeValue(geist, true);
        geist = null;
    }

    void schritt(GameWorld w, float dt, boolean sichtbar) {
        seit += dt; spruchZeit -= dt; removed = false;
        boolean imAuto = geist != null || beifahrerVon != 0;
        // Fliegt er zum Mond oder reisst die Verbindung ab, steige ich aus, bevor ich mitgerissen werde
        if (!sichtbar && geist != null && w.player.vehicle == geist) w.player.exitVehicle(w);
        if (geist != null) {
            geist.removed = false;
            if (sichtbar) geist.schritt(dt, seit);
            if (sichtbar) { if (!w.vehicles.contains(geist, true)) w.vehicles.add(geist); } else w.vehicles.removeValue(geist, true);
            pos.set(geist.pos);
        } else {
            float vor = Math.min(.3f, seit);
            punkt.set(ziel).mulAdd(zielVel, vor);
            if (neu || pos.dst2(punkt) > 400) { pos.set(punkt); neu = false; }
            pos.lerp(punkt, 1 - (float) Math.exp(-12 * dt));
        }
        yaw = lerpAngle(yaw, zielYaw, 1 - (float) Math.exp(-14 * dt));
        vel.set(zielVel);
        float sp = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        if (sp > .3f) walkPhase += sp * dt * MathUtils.lerp(3.6f, 1.75f, MathUtils.clamp((sp - 2.5f) / 3.5f, 0, 1));
        if (knockdownTimer > 0) knockdownTimer -= dt;
        // vehicle sagt dem Rest des Spiels, dass die Figur nicht auf der Strasse steht
        vehicle = imAuto ? geist != null ? geist : SITZT : null;
        boolean drin = w.npcs.contains(this, true);
        if (sichtbar && !drin) w.npcs.add(this);
        if (!sichtbar && drin) w.npcs.removeValue(this, true);
    }
    private final Vector3 punkt = new Vector3();
    private static final Vehicle SITZT = new Vehicle() { @Override public void updateDriven(GameWorld w, ch.blockcity.input.Controls c, float dt) { } };

    @Override protected boolean aimingPose() { return zielt; }

    /** Verletzen können ihn ich und alle Leute, die mein Gerät rechnet. Fahrende Autos rechnet jeder selber. */
    @Override public void damage(float menge, Actor quelle) {
        if (dead || menge <= 0 || quelle == null || quelle instanceof Fremd || quelle instanceof Mitspieler) return;
        if (quelle == netz.welt.player || quelle instanceof Vehicle v && v.driver == netz.welt.player) netz.treffer(this, menge);
        else if (!(quelle instanceof Vehicle)) netz.treffer(this, menge, quelle);
    }
}
