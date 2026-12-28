package ch.blockcity.entity;

import ch.blockcity.GameWorld;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Menschliche Figur (Spieler, Fussgänger, Polizist). Kümmert sich um Laufen, Schwerkraft, Kollision, Animation. */
public class Character extends Actor {
    public float walkPhase;
    public boolean onGround = true;
    /** Liegt am Boden (umgefahren/tot). */
    public float knockdownTimer;
    /** Vereinfachtes Fern-Modell (3 statt 7 Teile), wird vom WorldRenderer lazy erzeugt. */
    public ModelInstance lod, lod2;
    public Vehicle vehicle; // in welchem Fahrzeug die Figur sitzt (null = zu Fuss)
    // --- Animation (von Systemen gesetzt) ---
    /** Läuft ab (s), solange der Schlag-Arm vorschnellt. */
    public float punchTimer;
    /** Nahkampf beim Zielen: 1 = Fäuste, 2 = Schlagwaffe. */
    public int nahkampf;
    /** Was die rechte Hand trägt, solange ich nicht ziele: 0 nichts, 1 kurze Waffe, 2 Langwaffe quer vor dem Bauch, 3 Schlagwaffe über der Schulter. */
    public int traegt;
    /** Gewicht der Figur: Vorlage beim Anlaufen und Bremsen, Lage in der Kurve, Einfedern nach einem Sprung. */
    private float spAlt, yawAlt, lehne, kurve, landeT, landeK, vyAlt, ruhigT;
    /** Laufender Schlag, null = einfacher Schlag mit rechts (Würfe und Ähnliches). */
    private Schlag schlag;
    /** Läuft ab, solange ein Treffer den Körper zurückwirft. */
    private float zuckZeit, zuckSeite;

    /** Startet einen Schlag oder Tritt. Den Schaden verrechnet, wer zuschlägt. */
    public void schlagen(Schlag s) { schlag = s; punchTimer = s.dauer; }
    public Schlag schlag() { return punchTimer > 0 ? schlag : null; }

    @Override public void damage(float menge, Actor quelle) {
        super.damage(menge, quelle);
        if (menge >= 2f && zuckZeit <= 0.1f) { zuckZeit = 0.3f; zuckSeite = MathUtils.randomSign(); }
    }
    /** Läuft ab (s), Rückstoss des Zielarms nach einem Schuss. */
    public float recoilTimer;
    /** Langwaffe: beide Hände. */
    public boolean twoHanded;
    /** Schwimmpose (Kraulen). */
    public boolean swimPose;
    /** Sitzt (Bank): Körper tiefer, Beine nach vorn. */
    public boolean sitPose;
    protected float animT;
    /** Laufende Geste und wie lange noch, siehe {@link ch.blockcity.tier.Gesten}. */
    public int geste; public float gesteT;
    private float fallT, airT;
    /** Neues Aussehen aus einem Guss, null = altes Baukastenmodell (Spieler). */
    public ch.blockcity.npc.Aussehen look;
    public float groesse = 1f;
    /** Kinder sind nie ein Ziel: keine Waffe, keine Explosion und kein Auto trifft sie. */
    public boolean kind;
    private final Vector3 tmp = new Vector3();

    public Character() { radius = 0.35f; }

    public void initModel(GameWorld world, Color shirt, Color pants, Color skin) {
        instance = new ModelInstance(world.models.get("human"));
        setColors(shirt, pants, skin);
    }

    public void setColors(Color shirt, Color pants, Color skin) {
        if (instance == null || look != null) return;
        lod = null; lod2 = null;
        if (shirt != null) instance.getMaterial("shirt").set(ColorAttribute.createDiffuse(shirt));
        if (pants != null) instance.getMaterial("pants").set(ColorAttribute.createDiffuse(pants));
        if (skin != null) instance.getMaterial("skin").set(ColorAttribute.createDiffuse(skin));
    }

    /**
     * Bewegt die Figur mit Wunschgeschwindigkeit (wx, wz) in m/s, inkl. Schwerkraft und Gebäudekollision.
     */
    public void moveWithVelocity(GameWorld world, float wx, float wz, float dt) {
        // Nach einem langen Bild gehe ich in kleinen Schritten, sonst springe ich in Treppen und Mauern hinein
        float weit = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z) * dt;
        if (dt > .03f && weit > .4f) { int n = Math.min(8, MathUtils.ceil(weit / .35f)); for (int i = 0; i < n; i++) schritt(world, wx, wz, dt / n); } else schritt(world, wx, wz, dt);
    }
    private void schritt(GameWorld world, float wx, float wz, float dt) {
        float accel = onGround ? 12f : 3f;
        vel.x = MathUtils.lerp(vel.x, wx, Math.min(1f, accel * dt));
        vel.z = MathUtils.lerp(vel.z, wz, Math.min(1f, accel * dt));
        float g = world.city.fremd == null ? 25f : world.city.fremd.schwerkraft();
        vel.y -= g * dt;
        float vorY = pos.y;
        pos.mulAdd(vel, dt);
        if (vel.y > 0) { // Mit dem Kopf an der Decke geht es nicht weiter hoch
            float decke = world.city.decke(pos.x, pos.z, vorY + 1.7f, pos.y + 1.7f, radius);
            if (decke < Float.MAX_VALUE) { pos.y = Math.min(pos.y, decke - 1.71f); vel.y = 0; }
        }
        // Im schnellen Fall suche ich den Boden ab der alten Höhe, sonst falle ich in einem Schritt durch ein Dach
        float ground = world.groundHeight(pos.x, pos.z, vel.y < -6f ? Math.max(pos.y, vorY) : pos.y);
        // Treppab bleibe ich auf den Stufen, statt von Kante zu Kante zu fallen
        if (vel.y <= 0 && pos.y < ground + 0.35f && onGround && world.city.innen != null && world.city.innen.aufTreppe(pos)) pos.y = ground;
        // Bergab gehe ich dem Hang nach
        if (vel.y <= 0 && onGround && pos.y > ground && pos.y < ground + 0.6f && world.city.boden(pos.x, pos.z) == ground && ground > 0) pos.y = ground;
        float wucht = -vel.y;
        if (pos.y <= ground) { pos.y = ground; vel.y = 0; onGround = true; if (wucht > 15f) aufprall(world, wucht * wucht / 50f); } else onGround = pos.y - ground < 0.05f;
        world.city.resolveCircle(pos, radius, null);
        if (this != world.player) world.city.resolveNpcZones(pos, radius); // NPCs bleiben aus den Wohnhäusern
        float sp = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        if (sp > 0.3f) {
            float targetYaw = MathUtils.atan2(vel.x, vel.z);
            yaw = lerpAngle(yaw, targetYaw, Math.min(1f, 12f * dt));
            // Schrittlänge passt zum Beinausschlag, sonst rutschen die Füsse
            walkPhase += sp * dt * MathUtils.lerp(3.6f, 1.75f, MathUtils.clamp((sp - 2.5f) / 3.5f, 0f, 1f)) / groesse;
        } else {
            walkPhase = MathUtils.lerp(walkPhase, MathUtils.round(walkPhase / MathUtils.PI) * MathUtils.PI, Math.min(1, 10 * dt));
        }
    }

    /** Bis hier tut ein Sturz nicht weh, und ab hier ist er tödlich (Meter). */
    public static final float STURZ_FREI = 4.5f, STURZ_TOD = 20f;
    /** Anteil der vollen Gesundheit, den ein Sturz aus dieser Höhe kostet. */
    public static float sturzSchaden(float hoehe) {
        float k = MathUtils.clamp((hoehe - STURZ_FREI) / (STURZ_TOD - STURZ_FREI), 0f, 1f);
        return hoehe <= STURZ_FREI ? 0f : 0.08f + 0.92f * k * (0.5f + 0.5f * k);
    }

    /** Landung nach einem freien Fall. Wasser fängt mich auf. */
    protected void aufprall(GameWorld world, float hoehe) {
        if (hoehe <= STURZ_FREI || dead || world.city.tileAt(pos.x, pos.z) == ch.blockcity.city.CityMap.WATER && pos.y < 0.5f) return;
        faelltVor = true;
        if (hoehe > 7f) knockdownTimer = Math.max(knockdownTimer, 0.7f + 0.05f * hoehe);
        damage(sturzSchaden(hoehe) * maxHealth, null);
    }

    public static float lerpAngle(float a, float b, float t) {
        float d = b - a;
        while (d > MathUtils.PI) d -= MathUtils.PI2;
        while (d < -MathUtils.PI) d += MathUtils.PI2;
        return a + d * t;
    }

    // ---------------------------------------------------------------- Haltung

    /** Winkel in Grad. Beine, Arme: negativ = nach vorn. Knie positiv und Ellbogen negativ beugen. SEIT spreizt den Arm vom Körper ab, HOCH hebt den Körper in Metern. */
    protected static final int BEIN_L = 0, BEIN_R = 1, KNIE_L = 2, KNIE_R = 3, ARM_L = 4, ARM_R = 5, SEIT_L = 6, SEIT_R = 7, ELL_L = 8, ELL_R = 9, BEUGE = 10, DREH = 11, NICK = 12, BLICK = 13, HOCH = 14, KIPP = 15, GANZ = 16, FUSS_L = 17, FUSS_R = 18, NEIGE = 19, WERTE = 20;
    private static final int STEHT = 0, ZIELT = 1, SITZT = 2, SCHWIMMT = 3, LUFT = 4;
    /** Ab hier zählen die Haltungen der Unterklassen. */
    protected static final int EIGENE = 10;
    protected final float[] pose = new float[WERTE];
    private float[] vorher;
    private int haltungAlt = -1;
    private float blende = 1f, blickIst, nickIst;
    /** Wohin der Kopf schaut, Grad gegenüber dem Körper. Ich drehe ihn weich dorthin. */
    public float blickZiel, nickZiel;
    /** Persönlicher Gang, 0 bis 1: Armschwung, Tempo der Gesten und Phase. */
    protected final float eigenart = MathUtils.random();
    /** Läuft ab, solange jemand stolpert. */
    public float stolperTimer;
    /** Fällt nach vorn statt auf den Rücken. */
    public boolean faelltVor;
    /** Fernmodell zeichnen (vom WorldRenderer gesetzt). */
    private boolean istFern;

    /** Zieht der Figur ein fertiges Aussehen an, siehe {@link ch.blockcity.npc.Aussehen}. */
    public void anziehen(ch.blockcity.npc.Aussehen a) {
        look = a; groesse = a.groesse; lod = lod2 = null; istFern = false;
        ch.blockcity.npc.Leib l = new ch.blockcity.npc.Leib(a.modell);
        instance = l; koerper = l.teil;
    }

    /** Nah das volle Netz, fern nur der Umriss. Beide hängen an denselben Knochen. */
    public void fernmodell(boolean fern) {
        if (look == null || fern == istFern) return;
        istFern = fern;
        koerper.meshPart.set(fern ? look.fern : look.nah);
    }

    /** Nummer der aktuellen Haltung. Wechselt sie, blende ich weich über. */
    protected int haltung() {
        if (swimPose) return SCHWIMMT;
        if (aimingPose()) return ZIELT;
        if (sitPose) return SITZT;
        return !onGround && vehicle == null && airT > 0.35f ? LUFT : STEHT;
    }
    /** Für Unterklassen: Winkel in {@link #pose} nachstellen, t ist die eigene Uhr der Figur. */
    protected void stellen(float t, float tempo) {}
    /** Für den Mehrspieler: Hält er gerade eine Waffe im Anschlag? */
    public final boolean netzZielt() { return aimingPose(); }

    @Override
    public void syncInstance() {
        if (instance == null) return;
        float dt = Math.min(0.05f, com.badlogic.gdx.Gdx.graphics.getDeltaTime());
        animT += dt;
        boolean down = dead || knockdownTimer > 0;
        // Hinfallen dauert rund 0.35 s, aufstehen knapp eine Sekunde
        if (down) fallT = Math.min(1f, fallT + dt / (dead ? 0.5f : 0.32f)); else fallT = Math.max(0f, fallT - dt / 0.9f);
        if (punchTimer > 0) punchTimer -= dt;
        if (recoilTimer > 0) recoilTimer -= dt;
        if (stolperTimer > 0) stolperTimer -= dt;
        float sp = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        boolean air = !onGround && vehicle == null && !swimPose;
        gewicht(sp, dt);
        airT = air ? Math.min(1f, airT + dt * 8f) : Math.max(0f, airT - dt * 8f);
        float run = MathUtils.clamp((sp - 2.5f) / 3.5f, 0f, 1f); // 0 = gehen, 1 = rennen
        int h = haltung();
        if (h != haltungAlt) {
            if (vorher == null) vorher = new float[WERTE];
            if (haltungAlt >= 0) { System.arraycopy(pose, 0, vorher, 0, WERTE); blende = 0f; }
            haltungAlt = h;
        }
        grundhaltung(h, sp, run);
        stellen(animT + eigenart * 40f, sp);
        if (gesteT > 0) { gesteT -= dt; if (sp > .8f && geste != 5 || vehicle != null || dead || swimPose) gesteT = 0; else ch.blockcity.tier.Gesten.stellen(geste, gesteT, animT, pose, BEIN_L, BEIN_R, KNIE_L, KNIE_R, ARM_L, ARM_R, SEIT_L, SEIT_R, ELL_L, ELL_R, BEUGE, DREH, GANZ, HOCH, KIPP); }
        if (stolperTimer > 0f) {
            float k = MathUtils.sin(MathUtils.PI * Math.min(1f, stolperTimer / 0.7f)), z = MathUtils.sin(animT * 22f) * 25f;
            pose[BEUGE] += 28f * k; pose[ARM_L] += (-95f + z - pose[ARM_L]) * k; pose[ARM_R] += (-95f - z - pose[ARM_R]) * k;
            pose[SEIT_L] += 35f * k; pose[SEIT_R] += 35f * k; pose[KNIE_L] += 25f * k; pose[KNIE_R] += 25f * k; pose[HOCH] -= 0.08f * k;
        }
        if (blende < 1f) {
            blende = Math.min(1f, blende + dt / (h == ZIELT || haltungAlt == ZIELT ? 0.12f : 0.26f));
            float b = blende * blende * (3f - 2f * blende);
            for (int i = 0; i < WERTE; i++) pose[i] = vorher[i] + (pose[i] - vorher[i]) * b;
        }
        if (punchTimer > 0f) { // Schlag: Oberkörper dreht mit
            if (schlag != null) schlag.stellen(pose, MathUtils.clamp(1f - punchTimer / schlag.dauer, 0f, 1f));
            else {
            float k = MathUtils.sin(MathUtils.PI * (1f - Math.min(1f, punchTimer / 0.28f)));
            pose[ARM_R] = -20f - 70f * k; pose[ELL_R] = -70f * (1f - k); pose[DREH] = 22f * k;
            }
        } else schlag = null;
        if (zuckZeit > 0f) {
            zuckZeit -= dt;
            if (!down && !sitPose && vehicle == null && punchTimer <= 0f) { // Treffer: Kopf und Oberkörper geben nach
                float k = MathUtils.sin(MathUtils.PI * MathUtils.clamp(zuckZeit / 0.3f, 0f, 1f));
                pose[KIPP] -= 13f * k; pose[GANZ] += 16f * k * zuckSeite; pose[NICK] -= 16f * k; pose[KNIE_L] += 16f * k; pose[SEIT_L] += 14f * k; pose[SEIT_R] += 14f * k;
            }
        }
        blickIst += (blickZiel - blickIst) * Math.min(1f, 7f * dt); nickIst += (nickZiel - nickIst) * Math.min(1f, 7f * dt);
        float ease = fallT * fallT * (3f - 2f * fallT);
        if (ease > 0f) { // Am Boden: Arme rudern kurz, dann liegen sie neben dem Körper. Beim Aufstehen ziehe ich die Knie an
            float fl = (1f - ease) * 60f, knie = down ? 12f : 12f + 70f * MathUtils.sin(MathUtils.PI * ease);
            misch(ARM_L, -20f + fl, ease); misch(ARM_R, dead ? 150f : 20f - fl, ease); misch(SEIT_L, 38f, ease); misch(SEIT_R, 24f, ease);
            misch(BEIN_L, down ? 8f : -knie * 0.8f, ease); misch(BEIN_R, down ? -10f : -knie * 0.6f, ease); misch(KNIE_L, knie, ease); misch(KNIE_R, knie * 0.7f, ease);
            misch(ELL_L, -25f, ease); misch(ELL_R, -15f, ease); misch(BEUGE, 0f, ease); misch(HOCH, 0f, ease); misch(DREH, 0f, ease);
        }

        instance.transform.setToTranslation(pos).rotate(Vector3.Y, yaw * MathUtils.radiansToDegrees);
        if (pose[GANZ] != 0f && ease == 0f) instance.transform.rotate(Vector3.Y, pose[GANZ]);
        if (pose[HOCH] != 0f) instance.transform.translate(0, pose[HOCH] * groesse, 0);
        if (ease > 0f) {
            // kippt um die Fussachse, der Körper sinkt dabei auf den Boden
            instance.transform.translate(0, 0.17f * ease, 0).rotate(Vector3.X, (faelltVor ? 90f : -90f) * ease);
            if (dead) instance.transform.rotate(Vector3.Z, 12f * ease);
        } else {
            float kipp = pose[KIPP] + lehne;
            if (Math.abs(kurve) > .1f) instance.transform.rotate(Vector3.Z, kurve);
            if (Math.abs(kipp) > .05f) { float m = 0.9f * groesse * (1f - Math.min(1f, Math.abs(lehne) / 6f) * .6f); instance.transform.translate(0, m, 0).rotate(Vector3.X, kipp).translate(0, -m, 0); }
        }
        if (groesse != 1f) instance.transform.scale(groesse, groesse, groesse);
        setzen();
    }

    /** Schwung: Wer losrennt, legt sich nach vorn, wer bremst, nach hinten. In der Kurve neigt er sich, nach einem Sprung federt er in den Knien. */
    private void gewicht(float sp, float dt) {
        if (dt <= 0) return;
        float k = Math.min(1f, 7f * dt), dreh = yaw - yawAlt;
        while (dreh > MathUtils.PI) dreh -= MathUtils.PI2; while (dreh < -MathUtils.PI) dreh += MathUtils.PI2;
        boolean frei = vehicle == null && !dead && !swimPose && !sitPose && knockdownTimer <= 0;
        lehne += ((frei ? MathUtils.clamp((sp - spAlt) / dt * .7f, -11f, 10f) : 0) - lehne) * k;
        kurve += ((frei && sp > 1.5f ? MathUtils.clamp(-dreh / dt * sp * .75f, -11f, 11f) : 0) - kurve) * k;
        if (airT > .3f && onGround && frei) { landeT = .32f; landeK = MathUtils.clamp(-vyAlt / 9f, .35f, 1.2f); }
        if (!onGround) vyAlt = vel.y;
        if (landeT > 0) landeT -= dt;
        ruhigT = sp < .3f && frei && !aimingPose() ? ruhigT + dt : 0;
        spAlt = sp; yawAlt = yaw;
    }

    private void misch(int i, float ziel, float k) { pose[i] += (ziel - pose[i]) * k; }

    private void grundhaltung(int h, float sp, float run) {
        java.util.Arrays.fill(pose, 0f);
        float idle = 1f - MathUtils.clamp(sp * 1.5f, 0f, 1f), geh = 1f - idle;
        float s = MathUtils.sin(walkPhase), c = MathUtils.cos(walkPhase), eigen = look == null ? 0.5f : eigenart;
        // Bein: Schwung aus der Hüfte, das Knie beugt nur, solange der Fuss nach vorn geht
        float leg = 25f + 24f * run, arm = (15f + 14f * eigen) * (1f - run) + 42f * run, knie = 42f + 48f * run;
        pose[BEIN_L] = s * leg - 6f * run; pose[BEIN_R] = -s * leg - 6f * run;
        pose[KNIE_L] = (4f + 10f * run) * geh + Math.max(0f, -c) * knie * geh; pose[KNIE_R] = (4f + 10f * run) * geh + Math.max(0f, c) * knie * geh;
        pose[ARM_L] = -s * arm; pose[ARM_R] = s * arm;
        pose[ELL_L] = -8f - 10f * geh - 62f * run; pose[ELL_R] = pose[ELL_L];
        pose[SEIT_L] = pose[SEIT_R] = 3f + 3f * eigen + 5f * run;
        pose[DREH] = s * (3f + 7f * run) * geh;
        pose[KIPP] = 11f * run;
        pose[NEIGE] = c * (2.6f + 1.2f * run) * geh + MathUtils.sin(animT * .6f + eigen * 9f) * 1.5f * idle; // das Gewicht geht von Bein zu Bein
        // Der Körper sinkt, wenn die Beine gespreizt sind, und federt beim Rennen
        pose[HOCH] = 0.9f * (MathUtils.cosDeg(s * leg) - 1f) * (1f - 0.5f * run) + 0.07f * run * Math.abs(c) * geh;
        float atem = MathUtils.sin(animT * 1.9f + eigen * 6f);
        pose[ARM_L] += 2.5f * atem * idle; pose[ARM_R] += 2.5f * atem * idle; pose[BEUGE] += 0.8f * atem * idle;
        if (look == null && idle > .9f && ruhigT > 4f) langweile(ruhigT - 4f);
        if (landeT > 0f && h == STEHT) { float k = MathUtils.sin(MathUtils.PI * MathUtils.clamp(landeT / .32f, 0f, 1f)) * landeK; pose[KNIE_L] += 46f * k; pose[KNIE_R] += 46f * k; pose[BEIN_L] -= 25f * k; pose[BEIN_R] -= 25f * k; pose[BEUGE] += 13f * k; pose[HOCH] -= .1f * k; pose[SEIT_L] += 18f * k; pose[SEIT_R] += 18f * k; }
        if (h == STEHT && traegt >= 2) tragen(s, geh, run);
        switch (h) {
            case SITZT -> { sitzen(); pose[BEUGE] = 1f + atem; }
            case SCHWIMMT -> { // Kraulen
                float ph = animT * 5f;
                pose[ARM_L] = (ph * MathUtils.radiansToDegrees) % 360f - 270f; pose[ARM_R] = ((ph + MathUtils.PI) * MathUtils.radiansToDegrees) % 360f - 270f;
                pose[BEIN_L] = 16f * MathUtils.sin(animT * 12f); pose[BEIN_R] = -pose[BEIN_L]; pose[KNIE_L] = pose[KNIE_R] = 12f; pose[KIPP] = 78f; pose[HOCH] = 0f; pose[ELL_L] = pose[ELL_R] = -10f;
            }
            case LUFT -> {
                float hoch = vel.y > 0 ? -150f : -105f;
                if (sp > 2.5f) { // Sprung aus dem Lauf: grosser Schritt statt beide Arme hoch
                    pose[ARM_L] = -75f; pose[ARM_R] = 40f; pose[ELL_L] = -60f; pose[ELL_R] = -50f; pose[SEIT_L] = pose[SEIT_R] = 10f;
                    pose[BEIN_L] = 38f; pose[BEIN_R] = -68f; pose[KNIE_L] = 55f; pose[KNIE_R] = 48f; pose[HOCH] = 0f; pose[KIPP] = 8f; pose[DREH] = 0f;
                    return;
                }
                pose[ARM_L] = hoch; pose[ARM_R] = hoch; pose[SEIT_L] = pose[SEIT_R] = 18f; pose[BEIN_L] = 14f; pose[BEIN_R] = -34f; pose[KNIE_L] = 30f; pose[KNIE_R] = 40f; pose[HOCH] = 0f; pose[KIPP] = 0f;
            }
            case ZIELT -> {
                if (nahkampf == 1) { // Deckung: Fäuste vor dem Kinn, leicht federnd
                    float f = MathUtils.sin(animT * 7f) * 3f;
                    pose[ARM_L] = -62f + f; pose[ELL_L] = -82f; pose[SEIT_L] = -8f; pose[ARM_R] = -48f - f; pose[ELL_R] = -98f; pose[SEIT_R] = -8f;
                    pose[DREH] = 14f; pose[BEUGE] += 6f; pose[KNIE_L] += 12f * idle; pose[KNIE_R] += 12f * idle; pose[BEIN_L] -= 14f * idle; pose[BEIN_R] += 4f * idle;
                    pose[HOCH] += 0.02f * Math.abs(MathUtils.sin(animT * 3.5f)) - 0.03f;
                    return;
                }
                if (nahkampf == 2) { // Schlagwaffe über der Schulter
                    pose[ARM_R] = -120f; pose[ELL_R] = -60f; pose[SEIT_R] = 6f; pose[ARM_L] = -45f; pose[ELL_L] = -60f; pose[SEIT_L] = -14f; pose[DREH] = 18f; pose[BEUGE] += 5f;
                    return;
                }
                pose[ARM_R] = -85f + (recoilTimer > 0 ? 14f * (recoilTimer / 0.14f) : 0f); pose[ELL_R] = 0f; pose[SEIT_R] = 0f; pose[DREH] = 0f;
                if (twoHanded) { pose[ARM_L] = -64f + (recoilTimer > 0 ? 10f * (recoilTimer / 0.14f) : 0f); pose[ELL_L] = -26f; pose[SEIT_L] = -31f; }
                if (recoilTimer > 0) pose[KIPP] -= 3.5f * Math.min(1f, recoilTimer / 0.14f);
            }
            default -> { }
        }
    }

    /** Wer lange steht, schaut sich um, streckt sich oder tippt mit dem Fuss. */
    private void langweile(float t) {
        float takt = t % 15f; int was = (int) (t / 15f) % 3;
        if (takt < 4f) { float k = MathUtils.sin(MathUtils.PI2 * takt / 4f); pose[BLICK] += 34f * k; pose[DREH] += 7f * k; }
        else if (takt > 6.5f && takt < 9.5f) {
            float k = MathUtils.sin(MathUtils.PI * (takt - 6.5f) / 3f); k = k * k * (3f - 2f * k);
            if (was == 0) { misch(ARM_L, -168f, k); misch(ARM_R, -168f, k); misch(ELL_L, -24f, k); misch(ELL_R, -24f, k); misch(SEIT_L, 12f, k); misch(SEIT_R, 12f, k); pose[BEUGE] -= 9f * k; pose[NICK] -= 14f * k; } // strecken
            else if (was == 1) { misch(ARM_R, -128f, k); misch(ELL_R, -118f + 9f * MathUtils.sin(takt * 16f), k); misch(SEIT_R, 24f, k); pose[NICK] += 8f * k; } // am Kopf kratzen
            else { misch(ARM_L, -34f, k); misch(ELL_L, -96f, k); misch(SEIT_L, -10f, k); pose[NICK] += 26f * k; pose[BLICK] -= 14f * k; } // auf die Uhr schauen
        } else if (takt > 11f && takt < 13.5f) { float k = Math.max(0, MathUtils.sin((takt - 11f) * 10f)); pose[FUSS_R] -= 20f * k; pose[KNIE_R] += 3f * k; }
    }
    /** Lange Waffen halte ich quer vor dem Bauch, Schlagwaffen liegen auf der Schulter. */
    private void tragen(float s, float geh, float run) {
        float w = s * 4f * geh;
        if (traegt == 2) { pose[ARM_R] = -22f + w - 8f * run; pose[ELL_R] = -72f; pose[SEIT_R] = 5f; pose[ARM_L] = -46f + w; pose[ELL_L] = -52f; pose[SEIT_L] = -26f; pose[DREH] *= .5f; }
        else { pose[ARM_R] = -18f + w * 2f; pose[ELL_R] = -122f; pose[SEIT_R] = 9f; }
    }

    /** Sitzhaltung: Oberschenkel waagrecht, Unterschenkel hängen hinunter, Hände auf den Knien. */
    protected final void sitzen() {
        pose[BEIN_L] = pose[BEIN_R] = -88f; pose[KNIE_L] = 84f; pose[KNIE_R] = 78f; pose[ARM_L] = pose[ARM_R] = -28f; pose[ELL_L] = pose[ELL_R] = -30f;
        pose[HOCH] = -0.42f; pose[KIPP] = 0f; pose[NEIGE] = 0f; pose[DREH] = 0f; pose[SEIT_L] = pose[SEIT_R] = 3f;
    }

    private static final String[] NAMEN = {"legL", "legR", "kneeL", "kneeR", "armL", "armR", "ellL", "ellR", "torso", "head", "footL", "footR"};
    private Node[] knoten;
    private ModelInstance knotenVon;
    private com.badlogic.gdx.graphics.g3d.model.NodePart koerper;

    private void setzen() {
        if (knotenVon != instance) { knotenVon = instance; knoten = new Node[NAMEN.length]; for (int i = 0; i < NAMEN.length; i++) knoten[i] = instance.getNode(NAMEN[i]); }
        rot(knoten[0], pose[BEIN_L]); rot(knoten[1], pose[BEIN_R]); rot(knoten[2], pose[KNIE_L]); rot(knoten[3], pose[KNIE_R]);
        arm(knoten[4], pose[ARM_L], -pose[SEIT_L]); arm(knoten[5], pose[ARM_R], pose[SEIT_R]);
        rot(knoten[6], pose[ELL_L]); rot(knoten[7], pose[ELL_R]);
        if (knoten[8] != null) knoten[8].rotation.setEulerAngles(pose[DREH], pose[BEUGE], pose[NEIGE]);
        if (knoten[9] != null) knoten[9].rotation.setEulerAngles(pose[BLICK] + blickIst - pose[DREH], pose[NICK] + nickIst - pose[BEUGE] * 0.6f, -pose[NEIGE]);
        // Der Fuss bleibt flach, solange das Bein schwingt. Im Wasser und in der Luft hängt er
        float flach = haltungAlt == SCHWIMMT ? -1f : haltungAlt == LUFT ? .15f : .72f;
        rot(knoten[10], pose[FUSS_L] + (flach < 0 ? 55f : MathUtils.clamp(-(pose[BEIN_L] + pose[KNIE_L]) * flach, -42f, 34f))); rot(knoten[11], pose[FUSS_R] + (flach < 0 ? 55f : MathUtils.clamp(-(pose[BEIN_R] + pose[KNIE_R]) * flach, -42f, 34f)));
        if (look != null) instance.calculateTransforms(); else ch.blockcity.npc.Leib.rechne(instance);
    }

    private static void arm(Node n, float vor, float seit) { if (n != null) n.rotation.setEulerAngles(0f, vor, seit); }

    /** Überschreiben, damit der rechte Arm beim Zielen nach vorne zeigt. */
    protected boolean aimingPose() { return false; }

    private static void rot(Node n, float deg) {
        if (n != null) n.rotation.set(Vector3.X, deg);
    }
}
