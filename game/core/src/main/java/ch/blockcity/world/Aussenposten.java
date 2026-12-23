package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.city.Neuland;
import ch.blockcity.city.RoadNetwork;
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

/** Was auf dem neuen Land lebt: Fuhrpark und Soldaten der Kaserne Wehrau, Randsteine und Zielbogen der Rennstrecke. */
public final class Aussenposten implements GameSystem {
    private static final float CELL = CityMap.CELL;
    private final Car[] panzer = new Car[Neuland.PANZER.length], jeeps = new Car[Neuland.JEEPS.length];
    private final float[] leer = new float[panzer.length + jeeps.length];
    private final Pedestrian[] soldaten = new Pedestrian[9];
    private float takt;
    private Car gemeldet;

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

    private ModelInstance kurs;
    private final Vector3 mitte = new Vector3((Neuland.STRECKE[0] + Neuland.STRECKE[2]) * CELL / 2, 0, (Neuland.STRECKE[1] + Neuland.STRECKE[3]) * CELL / 2);

    private static void q(MeshPartBuilder b, int c, float x, float y, float z, float sx, float sy, float sz) {
        b.setColor((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
        BoxShapeBuilder.build(b, x, y, z, sx, sy, sz);
    }

    private void bauen(GameWorld w) {
        RoadNetwork n = w.city.roads;
        var mb = w.models.builder();
        mb.begin();
        Material farbe = new Material(ColorAttribute.createDiffuse(Color.WHITE));
        MeshPartBuilder b = mb.part("rand", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, farbe);
        int k = 0;
        for (int e = n.streckeVon; e < n.streckeBis - 1; e++) for (int i = n.ePt0[e]; i < n.ePt0[e] + n.ePtN[e] - 1; i++, k++) {
            float dx = n.ptX[i + 1] - n.ptX[i], dz = n.ptZ[i + 1] - n.ptZ[i], l = (float) Math.sqrt(dx * dx + dz * dz);
            if (l < .01f) continue;
            float nx = dz / l, nz = -dx / l;
            if (k % 2 == 0) b.setColor(.86f, .16f, .12f, 1); else b.setColor(.95f, .95f, .93f, 1);
            for (int s = -1; s <= 1; s += 2) {
                float a = s * 6.1f, c = s * 7.1f, ax = n.ptX[i], az = n.ptZ[i], bx = n.ptX[i + 1], bz = n.ptZ[i + 1];
                float x1 = ax + nx * Math.min(a, c), z1 = az + nz * Math.min(a, c), x2 = ax + nx * Math.max(a, c), z2 = az + nz * Math.max(a, c);
                float x3 = bx + nx * Math.max(a, c), z3 = bz + nz * Math.max(a, c), x4 = bx + nx * Math.min(a, c), z4 = bz + nz * Math.min(a, c);
                float y1 = w.city.boden(ax, az) + .13f, y2 = w.city.boden(bx, bz) + .13f;
                b.rect(x1, y1, z1, x4, y2, z4, x3, y2, z3, x2, y1, z2, 0, 1, 0);
            }
        }
        // Zielbogen und Schachbrett
        float zx = zielX(), zz = zielZ();
        b = mb.part("ziel", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, farbe);
        for (int s = -1; s <= 1; s += 2) q(b, 0x30343c, zx, 3.6f, zz + s * 8.6f, .8f, 7.2f, .8f);
        q(b, 0xd22a22, zx, 7.4f, zz, 1, 1.8f, 18);
        for (int i = -7; i <= 7; i++) for (int j = 0; j < 2; j++) q(b, (i + j) % 2 == 0 ? 0xf4f4f0 : 0x16181c, zx, 7f + j * .8f, zz + i * 1.1f, 1.08f, .8f, 1.1f);
        for (int i = -5; i <= 5; i++) for (int j = 0; j < 2; j++) q(b, (i + j) % 2 == 0 ? 0xf4f4f0 : 0x16181c, zx + j * 1.1f - .55f, .07f, zz + i * 1.1f, 1.1f, .06f, 1.1f);
        // Reifenstapel aussen an den Kurven
        for (int e = n.streckeVon; e < n.streckeBis - 1; e++) for (int i = n.ePt0[e] + 4; i < n.ePt0[e] + n.ePtN[e] - 5; i += 3) {
            float ax = n.ptX[i] - n.ptX[i - 4], az = n.ptZ[i] - n.ptZ[i - 4], bx = n.ptX[i + 4] - n.ptX[i], bz = n.ptZ[i + 4] - n.ptZ[i];
            float dreh = ax * bz - az * bx, l = (float) Math.sqrt(ax * ax + az * az);
            if (Math.abs(dreh) < 14 || l < 1) continue;
            float s = Math.signum(dreh) * 12, x = n.ptX[i] + az / l * s, z = n.ptZ[i] - ax / l * s;
            if (w.city.roads.andereFahrbahn(-1, x, z, 1.5f)) continue;
            float y = w.city.boden(x, z);
            q(b, i % 2 == 0 ? 0x1c1c20 : 0xe8e8e4, x, y + .5f, z, 1.6f, 1, 1.6f);
        }
        kurs = new ModelInstance(mb.end());
    }

    /** Ziellinie auf der Geraden. */
    public static float zielX() { return CityMap.cellCenter(647); }
    public static float zielZ() { return CityMap.cellCenter(861); }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        if (mitte.dst(ctx.cam.position) > ctx.viewDistance + 700) return;
        if (kurs == null) bauen(w);
        ctx.draw(kurs, mitte, 760);
    }
}
