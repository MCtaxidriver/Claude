package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Neuland;
import ch.blockcity.entity.Car;
import ch.blockcity.npc.Pedestrian;
import ch.blockcity.npc.PedestrianSystem;
import ch.blockcity.npc.Rolle;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Was auf dem neuen Land lebt: Fuhrpark und Soldaten der Kaserne Wehrau, Zielbogen der Rennstrecke. */
public final class Aussenposten implements GameSystem {
    private static final float CELL = CityMap.CELL;
    private final Car[] panzer = new Car[Neuland.PANZER.length], jeeps = new Car[Neuland.JEEPS.length];
    private final float[] leer = new float[panzer.length + jeeps.length];
    private final Pedestrian[] soldaten = new Pedestrian[9];
    private float takt;
    private Car gemeldet;

    public Aussenposten(GameWorld w) {
        // Pfosten und Querbalken des Zielbogens sind fest
        float x = zielX(), z = zielZ();
        for (int s = -1; s <= 1; s += 2) w.city.fest(x - .4f, 0, z + s * 8.6f - .4f, x + .4f, 7.2f, z + s * 8.6f + .4f);
        w.city.fest(x - .5f, 6.5f, z - 9, x + .5f, 8.3f, z + 9);
    }

    @Override public void update(GameWorld w, float dt) {
        if (w.player.vehicle instanceof Car c && c != gemeldet && Neuland.in(Neuland.KASERNE, c.pos.x, c.pos.z) && (enthaelt(panzer, c) || enthaelt(jeeps, c))) {
            gemeldet = c;
            WantedSystem.addHeat(w, c.panzer() ? 4 : 3, c.panzer() ? 4 : 3);
            w.toast(c.panzer() ? "Du hast einen Panzer geklaut!" : "Alarm in der Kaserne!", 3, new Color(1f, .45f, .35f, 1));
        }
        if ((takt -= dt) > 0) return;
        takt = .5f;
        float mx = (Neuland.KASERNE[0] + Neuland.KASERNE[2]) * CELL / 2, mz = 822 * CELL;
        float d = Vector3.dst(w.player.pos.x, 0, w.player.pos.z, mx, 0, mz);
        for (int i = 0; i < leer.length; i++) if (leer[i] > 0) leer[i] -= .5f;
        if (d < 620) { fuhrpark(w, panzer, Neuland.PANZER, "panzer", 0); fuhrpark(w, jeeps, Neuland.JEEPS, "armee", panzer.length); }
        else if (d > 760) { abraeumen(panzer, w); abraeumen(jeeps, w); }
        wache(w, d);
    }

    private static boolean enthaelt(Car[] a, Car c) { for (Car x : a) if (x == c) return true; return false; }

    /** Leere Plätze fülle ich erst nach zwei Minuten und nur, wenn ich nicht daneben stehe. */
    private void fuhrpark(GameWorld w, Car[] c, int[][] platz, String art, int ab) {
        for (int i = 0; i < c.length; i++) {
            float x = CityMap.cellCenter(platz[i][0]), z = CityMap.cellCenter(platz[i][1]);
            if (c[i] != null) {
                if (!c[i].removed && !c[i].dead && Vector3.dst(c[i].pos.x, 0, c[i].pos.z, x, 0, z) < 12) continue;
                c[i] = null; leer[ab + i] = 120;
            }
            if (leer[ab + i] > 0) continue;
            c[i] = VehicleFactory.create(w, art, x, z, 0);
        }
    }

    private void abraeumen(Car[] c, GameWorld w) {
        for (int i = 0; i < c.length; i++) if (c[i] != null) {
            if (c[i] != w.player.vehicle && Neuland.in(Neuland.KASERNE, c[i].pos.x, c[i].pos.z)) c[i].removed = true;
            c[i] = null;
        }
    }

    private void wache(GameWorld w, float d) {
        PedestrianSystem ps = w.system(PedestrianSystem.class);
        for (int i = 0; i < soldaten.length; i++) {
            Pedestrian s = soldaten[i];
            if (s != null && (s.removed || s.dead)) { if (d > 350) soldaten[i] = null; continue; }
            if (s == null && d < 330 && ps != null) {
                // Drei Reihen beim Antreten vor den Unterkünften, zwei Posten am Tor
                float x = i < 7 ? 3420 + i * 2.4f : i == 7 ? 465 * CELL : 475 * CELL, z = i < 7 ? 836 * CELL : 804 * CELL;
                s = soldaten[i] = ps.spawnAt(w, x, z, Rolle.SOLDAT);
                s.setScripted(true); s.accessory = 0; s.dogType = -1; s.yaw = i < 7 ? 0 : MathUtils.PI;
            } else if (s != null && d > 420) { s.removed = true; soldaten[i] = null; }
        }
    }

    // ------------------------------------------------------------------ Bild

    private ModelInstance bogen;
    private final Vector3 ziel = new Vector3(zielX(), 4, zielZ());

    private static void q(MeshPartBuilder b, int c, float x, float y, float z, float sx, float sy, float sz) {
        b.setColor((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
        BoxShapeBuilder.build(b, x, y, z, sx, sy, sz);
    }

    private void bauen(GameWorld w) {
        var mb = w.models.builder();
        mb.begin();
        Material farbe = new Material(ColorAttribute.createDiffuse(Color.WHITE));
        // Zielbogen und Schachbrett
        float zx = zielX(), zz = zielZ();
        MeshPartBuilder b = mb.part("ziel", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, farbe);
        for (int s = -1; s <= 1; s += 2) q(b, 0x30343c, zx, 3.6f, zz + s * 8.6f, .8f, 7.2f, .8f);
        q(b, 0xd22a22, zx, 7.4f, zz, 1, 1.8f, 18);
        for (int i = -7; i <= 7; i++) for (int j = 0; j < 2; j++) q(b, (i + j) % 2 == 0 ? 0xf4f4f0 : 0x16181c, zx, 7f + j * .8f, zz + i * 1.1f, 1.08f, .8f, 1.1f);
        for (int i = -5; i <= 5; i++) for (int j = 0; j < 2; j++) q(b, (i + j) % 2 == 0 ? 0xf4f4f0 : 0x16181c, zx + j * 1.1f - .55f, .07f, zz + i * 1.1f, 1.1f, .06f, 1.1f);
        bogen = new ModelInstance(mb.end());
    }

    /** Ziellinie auf der Geraden. */
    public static float zielX() { return CityMap.cellCenter(647); }
    public static float zielZ() { return CityMap.cellCenter(861); }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        if (ziel.dst2(ctx.cam.position) > ctx.viewDistance * ctx.viewDistance) return;
        if (bogen == null) bauen(w);
        ctx.draw(bogen, ziel, 20);
    }
}
