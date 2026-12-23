package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.Places;
import ch.blockcity.nav.Navigator;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Kleine Gespräche auf der Strasse. Wer etwas zu sagen hat, trägt eine kleine Sprechblase über dem Kopf. Es passiert nur etwas, wenn ich den Knopf drücke:
 * nach dem Weg fragen, einen Tipp für einen Geldkoffer bekommen oder etwas Kleines kaufen.
 */
public final class Begegnung {
    static final int WEG = 1, TIPP = 2, HANDEL = 3;
    private static final String[] ORTE = {"hospital", "weapon_shop", "clothes_shop", "car_shop", "garage", "casino", "basketball", "bowling"};
    private static final String[] WARE = {"Gipfeli", "Schoggi", "Rivella", "Schutzweste"};
    private static final int[] PREIS = {6, 9, 7, 180};

    /** Mit wem ich gerade rede. */
    public Pedestrian wer;
    private Pedestrian nah;
    private int ware;
    private CityMap.PointOfInterest ort;
    private float suche, pause;
    private String knopf = "REDEN";
    private final Vector3 v = new Vector3();
    private ModelInstance zeichen;

    void update(GameWorld w, PedestrianSystem ps, float dt) {
        Player p = w.player;
        if (pause > 0) pause -= dt;
        if (wer != null && (wer.state != Pedestrian.State.REDEN || wer.dead || wer.removed)) wer = null;
        if (p.vehicle != null || p.dead || p.aiming || w.wantedLevel > 0 || MenuUi.isOpen()) { nah = null; return; }
        if ((suche -= dt) <= 0) { suche = 0.2f; nah = suchen(p, ps); }
        Pedestrian q = wer != null ? wer : nah;
        if (q == null || pause > 0 || p.reachVehicle != null || q.pos.dst2(p.pos) > 3f * 3f) return;
        // Beansprucht gerade jemand anders den Knopf, halte ich mich zurück
        if (p.actionContext && p.actionContextLabel != null && !p.actionContextLabel.equals(knopf)) return;
        if (wer == null) knopf = "REDEN";
        p.claimAction(knopf);
        if (!w.controls.actionPressed) return;
        w.controls.actionPressed = false;
        pause = 0.5f;
        if (wer == null) beginnen(w, q); else abschliessen(w);
    }

    private Pedestrian suchen(Player p, PedestrianSystem ps) {
        Pedestrian best = null; float bd = 2.6f * 2.6f;
        for (int i = 0; i < ps.peds.size; i++) {
            Pedestrian q = ps.peds.get(i);
            if (!offen(q)) continue;
            float d = q.pos.dst2(p.pos);
            if (d < bd) { bd = d; best = q; }
        }
        return best;
    }

    private static boolean offen(Pedestrian q) { return q.anliegen > 0 && !q.kind && !q.persistent && q.isCalm() && q.state != Pedestrian.State.LIEGEN && q.state != Pedestrian.State.FOLGE; }

    private void beginnen(GameWorld w, Pedestrian q) {
        wer = q; q.reden(11f);
        String text;
        switch (q.anliegen) {
            case WEG -> {
                ort = null;
                int s = w.rnd.nextInt(ORTE.length);
                for (int i = 0; i < ORTE.length && ort == null; i++) ort = w.city.nearestPoi(ORTE[(s + i) % ORTE.length], q.pos);
                if (ort == null) { q.anliegen = 0; q.sag(Sprueche.Anlass.TSCHUESS, true); return; }
                float dx = ort.pos.x - q.pos.x, dz = ort.pos.z - q.pos.z;
                int m = Math.max(50, Math.round((float) Math.sqrt(dx * dx + dz * dz) / 50f) * 50);
                text = ort.name + "? " + (m < 1000 ? m + " Meter" : m / 1000 + "." + m % 1000 / 100 + " km") + " nach " + himmel(dx, dz) + ".";
                knopf = "GPS";
            }
            case TIPP -> { text = "Psst. Da hat jemand einen Koffer voll Geld vergessen."; knopf = "WO?"; }
            default -> { ware = w.rnd.nextInt(5) == 0 ? 3 : w.rnd.nextInt(3); text = WARE[ware] + " gefällig? " + PREIS[ware] + " Franken."; knopf = "KAUFEN"; }
        }
        Sprechblasen.sag(w, q, text, true);
    }

    static String himmel(float dx, float dz) { return Math.abs(dx) > Math.abs(dz) ? dx > 0 ? "Osten" : "Westen" : dz > 0 ? "Süden" : "Norden"; }

    private void abschliessen(GameWorld w) {
        Pedestrian q = wer;
        Sprueche.Anlass antwort = Sprueche.Anlass.FERTIG;
        switch (q.anliegen) {
            case WEG -> { if (ort != null) { Navigator.get(w).setWaypoint(ort.pos.x, ort.pos.z, ort.name); w.toast("Wegpunkt: " + ort.name, 2f); } }
            case TIPP -> {
                PickupSystem.Pickup k = Places.randomCurbAround(w.city, w.rnd, q.pos.x, q.pos.z, 70, 180, v) ? PickupSystem.spawn(w, "cash", v.x, v.z, 80 + w.rnd.nextInt(15) * 10) : null;
                if (k != null) {
                    k.life = 420f;
                    Navigator.get(w).setWaypoint(v.x, v.z, "Geldkoffer");
                    w.toast("Der Koffer ist auf der Karte markiert", 2.5f);
                } else antwort = Sprueche.Anlass.TSCHUESS;
            }
            default -> {
                if (w.money < PREIS[ware]) antwort = Sprueche.Anlass.KEIN_GELD;
                else if (w.spendMoney(PREIS[ware], WARE[ware])) {
                    Player p = w.player;
                    if (ware == 3) p.armor = Math.max(p.armor, 50f); else p.health = Math.min(p.maxHealth, p.health + p.maxHealth * 0.15f);
                    AudioSystem.play(w, "cash", 0.6f);
                }
            }
        }
        q.anliegen = 0; q.sag(antwort, true); q.stateTimer = 2f; pause = 2.2f; wer = null; nah = null;
    }

    void zeichnen(GameWorld w, RenderContext ctx) {
        if (w.player.vehicle != null || w.wantedLevel > 0) return;
        PedestrianSystem ps = w.system(PedestrianSystem.class);
        for (int i = 0; i < ps.peds.size; i++) {
            Pedestrian q = ps.peds.get(i);
            if (!offen(q) || Sprechblasen.redet(q)) continue;
            if (q.pos.dst2(w.player.pos) > 15f * 15f) continue;
            if (zeichen == null) bauen(w);
            v.set(q.pos).add(0, 2.2f * q.groesse + (q.sitPose ? -0.4f : 0f) + (q.schirm ? 0.45f : 0f) + 0.04f * MathUtils.sin(w.time * 3f), 0);
            zeichen.transform.setToTranslation(v).rotate(Vector3.Y, MathUtils.atan2(ctx.cam.position.x - v.x, ctx.cam.position.z - v.z) * MathUtils.radiansToDegrees);
            ctx.draw(zeichen, v, 0.4f);
        }
    }

    private void bauen(GameWorld w) {
        ModelBuilder mb = w.models.builder();
        mb.begin();
        MeshPartBuilder b = mb.part("zeichen", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, new Material(ColorAttribute.createDiffuse(Color.WHITE), ColorAttribute.createEmissive(0.25f, 0.25f, 0.25f, 1)));
        b.setColor(1f, 0.92f, 0.6f, 1); BoxShapeBuilder.build(b, 0, 0.12f, 0, 0.36f, 0.22f, 0.05f); BoxShapeBuilder.build(b, -0.07f, -0.02f, 0, 0.07f, 0.08f, 0.05f);
        b.setColor(0.2f, 0.2f, 0.25f, 1);
        for (int i = -1; i <= 1; i++) BoxShapeBuilder.build(b, i * 0.1f, 0.12f, 0.03f, 0.055f, 0.055f, 0.02f);
        Model m = mb.end();
        w.models.register("begegnung", m);
        zeichen = new ModelInstance(m);
    }
}
