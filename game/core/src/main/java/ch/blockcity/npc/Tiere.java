package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import ch.blockcity.netz.Netz;
import com.badlogic.gdx.utils.Array;
import java.util.Random;

/** Kühe und Schafe auf den Wiesen, Steinböcke oben am Berg. Sie grasen, wandern ein paar Schritte und laufen vor Autos und Schüssen weg. */
public final class Tiere implements GameSystem {
    public static final int KUH = 0, SCHAF = 1, STEINBOCK = 2;
    private static final float WEIT = 125, WEG = 160;

    public static final class Tier {
        public int art; public float x, z, yaw, zielX, zielZ, warten, tempo, schritt, kopf, flucht;
        ModelInstance bild; Node kopfNode; final Node[] beine = new Node[2];
    }
    public static final class Herde { public int art; public float x, z; public Array<Tier> tiere; int anzahl; /** So lange führt sie noch das Gerät eines Mitspielers. */ float fremd; float sendeT; }
    public final Array<Herde> herden = new Array<>();
    private final Model[] modelle = new Model[4];
    private float suche;
    private final Random zufall = new Random(7);
    private final Vector3 v = new Vector3();

    public static Tiere get(GameWorld w) { return w.system(Tiere.class); }

    /** Nach dem Gelände aufrufen. */
    public void aufstellen(CityMap m) {
        Random r = new Random(m.seed * 13 + 3);
        for (int k = 0; k < 90000 && herden.size < 90; k++) {
            int x = 12 + r.nextInt(CityMap.SIZE - 24), z = 12 + r.nextInt(CityMap.SIZE - 24);
            float h = m.gelaende.mitte(x, z);
            if (h < 1.5f || !wiese(m, x, z) || m.gelaende.steil(x, z) > .55f) continue;
            byte d = m.district[CityMap.idx(x, z)];
            if (d == CityMap.D_DESERT || d == CityMap.D_RESORT || d == CityMap.D_BEACH) continue;
            int frei = 0;
            for (int j = -2; j <= 2; j++) for (int i = -2; i <= 2; i++) if (wiese(m, x + i, z + j)) frei++;
            if (frei < 18) continue;
            boolean nah = false;
            for (Herde o : herden) if (Math.abs(o.x - x * 8) < 130 && Math.abs(o.z - z * 8) < 130) { nah = true; break; }
            if (nah) continue;
            Herde o = new Herde();
            o.art = d == CityMap.D_FOREST && h > 45 ? STEINBOCK : r.nextInt(3) == 0 ? SCHAF : KUH;
            o.x = CityMap.cellCenter(x); o.z = CityMap.cellCenter(z);
            o.anzahl = (o.art == SCHAF ? 4 : 3) + r.nextInt(3);
            herden.add(o);
        }
    }

    /** Eine zufällige Kuh in der Nähe, für Glocken und Muhen. */
    public Tier naechsteKuh(Vector3 p, float weit) {
        for (Herde h : herden) if (h.tiere != null && h.art == KUH) {
            Tier t = h.tiere.random();
            if ((t.x - p.x) * (t.x - p.x) + (t.z - p.z) * (t.z - p.z) < weit * weit) return t;
        }
        return null;
    }

    private static boolean wiese(CityMap m, int x, int z) { return m.tile(x, z) == CityMap.GRASS; }

    @Override public void update(GameWorld w, float dt) {
        if (dt <= 0) return;
        Player p = w.player;
        if ((suche -= dt) <= 0) {
            suche = .7f;
            for (Herde h : herden) {
                float dx = h.x - p.pos.x, dz = h.z - p.pos.z, d = dx * dx + dz * dz;
                if (h.tiere == null && d < WEIT * WEIT) fuellen(h);
                else if (h.tiere != null && d > WEG * WEG) h.tiere = null;
            }
        }
        for (int i = 0; i < herden.size; i++) {
            Herde h = herden.get(i);
            if (h.tiere == null) continue;
            h.fremd -= dt;
            for (Tier t : h.tiere) bewegen(w, h, t, dt);
            if (h.fremd > 0 || (h.sendeT -= dt) > 0 || !Netz.zusammen() || !Netz.inst.chefBei(h.x, h.z, WEIT - 5)) continue;
            h.sendeT = .7f;
            StringBuilder b = new StringBuilder("HT|").append(i).append('|');
            for (Tier t : h.tiere) b.append(Math.round(t.x * 10)).append(',').append(Math.round(t.z * 10)).append(',').append(Math.round(t.zielX * 10)).append(',').append(Math.round(t.zielZ * 10)).append(',').append(t.flucht > 0 ? 1 : 0).append(';');
            Netz.inst.sende(b.toString());
        }
    }

    /** Stand einer Herde vom Gerät, das sie führt. */
    public void vonNetz(String[] p) {
        int i = Integer.parseInt(p[2]);
        if (i < 0 || i >= herden.size) return;
        Herde h = herden.get(i);
        if (h.tiere == null) return;
        String[] s = p[3].split(";");
        h.fremd = 2.5f;
        for (int k = 0; k < Math.min(s.length, h.tiere.size); k++) {
            String[] q = s[k].split(","); Tier t = h.tiere.get(k);
            float x = Integer.parseInt(q[0]) / 10f, z = Integer.parseInt(q[1]) / 10f, d = (float) Math.hypot(x - t.x, z - t.z), g = d > 6 ? 1 : .35f;
            t.x += (x - t.x) * g; t.z += (z - t.z) * g; t.zielX = Integer.parseInt(q[2]) / 10f; t.zielZ = Integer.parseInt(q[3]) / 10f;
            if (q[4].equals("1") && t.flucht <= 0) t.flucht = 1;
        }
    }
    /** Ein Mitspieler hat ein Tier erschreckt, das ich führe. */
    public void schreck(String[] p) {
        int i = Integer.parseInt(p[2]), k = Integer.parseInt(p[3]);
        if (i < 0 || i >= herden.size || herden.get(i).fremd > 0 || herden.get(i).tiere == null || k < 0 || k >= herden.get(i).tiere.size) return;
        Tier t = herden.get(i).tiere.get(k);
        t.zielX = Integer.parseInt(p[4]) / 10f; t.zielZ = Integer.parseInt(p[5]) / 10f; t.flucht = 3; herden.get(i).sendeT = 0;
    }

    private void fuellen(Herde h) {
        h.tiere = new Array<>();
        for (int i = 0; i < h.anzahl; i++) {
            Tier t = new Tier();
            t.art = h.art;
            float a = i * 2.4f + zufall.nextFloat(), r = 3 + i * 1.7f;
            t.x = t.zielX = h.x + MathUtils.cos(a) * r; t.z = t.zielZ = h.z + MathUtils.sin(a) * r;
            t.yaw = zufall.nextFloat() * MathUtils.PI2;
            t.warten = zufall.nextFloat() * 9;
            h.tiere.add(t);
        }
    }

    private void bewegen(GameWorld w, Herde h, Tier t, float dt) {
        CityMap m = w.city;
        Player p = w.player;
        // Schreck: schnelles Auto, rennender Mensch oder ein Schuss in der Nähe
        float px = t.x - p.pos.x, pz = t.z - p.pos.z, d2 = px * px + pz * pz;
        float tempo = p.vehicle != null ? Math.abs(p.vehicle.speed) : (float) Math.hypot(p.vel.x, p.vel.z);
        float scheu = p.vehicle != null ? (tempo > 4 ? 16 : 5) : tempo > 5 ? (t.art == STEINBOCK ? 11 : 5) : t.art == STEINBOCK ? 4 : 1.6f;
        if (w.controls.fire && p.vehicle == null) scheu = Math.max(scheu, 22);
        if (d2 < scheu * scheu && t.flucht < 1.5f) {
            float l = (float) Math.sqrt(d2) + .01f, a = MathUtils.atan2(px / l, pz / l) + (zufall.nextFloat() - .5f) * .9f;
            t.zielX = t.x + MathUtils.sin(a) * 18; t.zielZ = t.z + MathUtils.cos(a) * 18;
            t.flucht = 3;
            if (h.fremd > 0) Netz.inst.sende("HS|" + herden.indexOf(h, true) + "|" + h.tiere.indexOf(t, true) + "|" + Math.round(t.zielX * 10) + "|" + Math.round(t.zielZ * 10));
        }
        t.flucht -= dt;
        float dx = t.zielX - t.x, dz = t.zielZ - t.z, d = (float) Math.sqrt(dx * dx + dz * dz);
        boolean geht = d > .5f;
        float soll = geht ? t.flucht > 0 ? (t.art == STEINBOCK ? 7.5f : 5) : .8f : 0;
        t.tempo += (soll - t.tempo) * Math.min(1, 4 * dt);
        if (geht) {
            t.yaw = ch.blockcity.entity.Character.lerpAngle(t.yaw, MathUtils.atan2(dx, dz), Math.min(1, (t.flucht > 0 ? 7 : 2) * dt));
            float nx = t.x + MathUtils.sin(t.yaw) * t.tempo * dt, nz = t.z + MathUtils.cos(t.yaw) * t.tempo * dt;
            byte b = m.tileAt(nx, nz);
            if (b == CityMap.WATER || b == CityMap.BUILDING || b == CityMap.HECKE || b == CityMap.ROAD && t.flucht <= 0) { t.zielX = t.x; t.zielZ = t.z; t.tempo = 0; }
            else {
                v.set(nx, m.boden(nx, nz), nz);
                m.resolveCircle(v, .7f, null);
                t.x = v.x; t.z = v.z;
            }
        } else if ((t.warten -= dt) <= 0 && h.fremd <= 0) {
            t.warten = 5 + zufall.nextFloat() * 12;
            float a = zufall.nextFloat() * MathUtils.PI2, r = zufall.nextFloat() * 14;
            t.zielX = h.x + MathUtils.cos(a) * r; t.zielZ = h.z + MathUtils.sin(a) * r;
        }
        // Tiere stehen einander und mir nicht im Bauch
        for (Tier o : h.tiere) if (o != t) {
            float ax = t.x - o.x, az = t.z - o.z, q = ax * ax + az * az;
            if (q < 2.6f && q > 1e-4f) { float l = (float) Math.sqrt(q), s = (1.61f - l) * .5f * Math.min(1, 6 * dt); t.x += ax / l * s; t.z += az / l * s; }
        }
        if (p.vehicle == null && !p.dead && d2 < 1.1f && d2 > 1e-4f && Math.abs(p.pos.y - m.boden(t.x, t.z)) < 1.6f) {
            float l = (float) Math.sqrt(d2); p.pos.x -= px / l * (1.05f - l); p.pos.z -= pz / l * (1.05f - l);
        }
        for (int i = 0; i < w.vehicles.size; i++) { // ein Auto schiebt das Tier zur Seite, ihm passiert nichts
            Vehicle a = w.vehicles.get(i);
            float ax = t.x - a.pos.x, az = t.z - a.pos.z, q = ax * ax + az * az, r = a.length * .5f + .8f;
            if (q > r * r || q < 1e-4f || Math.abs(a.pos.y - m.boden(t.x, t.z)) > 3) continue;
            float l = (float) Math.sqrt(q);
            t.x += ax / l * (r - l); t.z += az / l * (r - l);
            if (Math.abs(a.speed) > 5) a.speed *= Math.max(0, 1 - 4 * dt);
            t.flucht = 3; t.zielX = t.x + ax / l * 14; t.zielZ = t.z + az / l * 14;
        }
        t.schritt += t.tempo * dt * (t.art == SCHAF ? 4.4f : 3);
        float kopf = geht || d2 < 49 ? 0 : MathUtils.sin(t.schritt + t.warten * 2) * .08f + .95f;
        t.kopf += (kopf - t.kopf) * Math.min(1, 2 * dt);
    }

    // ---------- Bild ----------
    private static void q(MeshPartBuilder b, int c, float x, float y, float z, float sx, float sy, float sz) {
        b.setColor((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
        BoxShapeBuilder.build(b, x, y, z, sx, sy, sz);
    }

    /** art 3 ist die gefleckte Kuh. */
    private Model bauen(GameWorld w, int art) {
        var mb = w.models.builder();
        Material mat = new Material(ColorAttribute.createDiffuse(Color.WHITE));
        long attr = Usage.Position | Usage.Normal | Usage.ColorPacked;
        boolean kuh = art == KUH || art == 3, bock = art == STEINBOCK;
        int fell = art == KUH ? 0x8a5a34 : art == 3 ? 0xf0ece2 : bock ? 0x7d6a55 : 0xeae4d4, bein = kuh ? 0x6a4428 : bock ? 0x4a3c30 : 0x2e2a28;
        float hoch = kuh ? .95f : bock ? .75f : .5f, lang = kuh ? 2 : bock ? 1.35f : 1.1f, dick = kuh ? .85f : bock ? .5f : .68f;
        mb.begin();
        mb.node().id = "rumpf";
        MeshPartBuilder b = mb.part("rumpf", GL20.GL_TRIANGLES, attr, mat);
        q(b, fell, 0, hoch + dick * .45f, 0, dick * .9f, dick, lang);
        if (art == 3) { q(b, 0x2c2622, .02f, hoch + dick * .55f, .35f, dick * .93f, dick * .7f, .6f); q(b, 0x2c2622, -.02f, hoch + dick * .7f, -.55f, dick * .94f, dick * .52f, .45f); }
        if (kuh) { q(b, 0xe8b8a8, 0, hoch - .06f, -.45f, .4f, .2f, .4f); q(b, bein, 0, hoch + .35f, -lang / 2 - .05f, .08f, .8f, .08f); }
        else if (!bock) q(b, 0xf6f2e6, 0, hoch + dick * .95f, -.05f, dick * .7f, .14f, lang * .85f);
        else q(b, 0x5a4a3a, 0, hoch + dick, 0, .12f, .06f, lang);
        var kn = mb.node(); kn.id = "kopf"; kn.translation.set(0, hoch + dick * .8f, lang / 2 - .05f);
        b = mb.part("kopf", GL20.GL_TRIANGLES, attr, mat);
        float g = kuh ? 1 : bock ? .72f : .66f;
        q(b, art == SCHAF ? 0x2e2a28 : fell, 0, .08f * g, .22f * g, .36f * g, .42f * g, .5f * g);
        q(b, kuh ? 0xe0b8a0 : bock ? 0x5a4a3a : 0x3a3532, 0, -.02f, .55f * g, .3f * g, .28f * g, .3f * g);
        for (int s = -1; s <= 1; s += 2) {
            q(b, 0x16120f, s * .19f * g, .14f * g, .36f * g, .02f, .07f, .07f);
            q(b, bein, s * .28f * g, .16f * g, .08f, .2f * g, .09f, .07f);
            if (kuh) q(b, 0xe8dcc0, s * .2f, .38f, .1f, .07f, .24f, .07f);
            if (bock) { q(b, 0x4a4038, s * .12f, .4f, .08f, .09f, .4f, .12f); q(b, 0x4a4038, s * .15f, .62f, -.1f, .08f, .13f, .38f); q(b, 0x4a4038, s * .17f, .54f, -.34f, .07f, .24f, .1f); }
        }
        if (kuh) { q(b, 0x7a2a20, 0, -.16f, .02f, .5f, .1f, .36f); q(b, 0xd8b040, 0, -.32f, .14f, .2f, .22f, .18f); }
        for (int k = 0; k < 2; k++) { // je zwei Beine über Kreuz bewegen sich zusammen
            var n = mb.node(); n.id = "bein" + k; n.translation.set(0, hoch + .05f, 0);
            b = mb.part("bein" + k, GL20.GL_TRIANGLES, attr, mat);
            for (int e = -1; e <= 1; e += 2) q(b, bein, e * (k == 0 ? 1 : -1) * dick * .32f, -hoch / 2, e * lang * .38f, kuh ? .19f : .12f, hoch + .1f, kuh ? .19f : .12f);
        }
        return mb.end();
    }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        for (Herde h : herden) if (h.tiere != null) for (int i = 0; i < h.tiere.size; i++) {
            Tier t = h.tiere.get(i);
            CityMap m = w.city;
            v.set(t.x, m.boden(t.x, t.z), t.z);
            if (v.dst2(ctx.cam.position) > 110 * 110) continue;
            if (t.bild == null) {
                int a = t.art == KUH && i % 2 == 1 ? 3 : t.art;
                if (modelle[a] == null) modelle[a] = bauen(w, a);
                t.bild = new ModelInstance(modelle[a]);
                t.kopfNode = t.bild.getNode("kopf"); t.beine[0] = t.bild.getNode("bein0"); t.beine[1] = t.bild.getNode("bein1");
            }
            float s = MathUtils.sin(t.yaw), c = MathUtils.cos(t.yaw), nick = MathUtils.atan2(m.boden(t.x + s * .7f, t.z + c * .7f) - m.boden(t.x - s * .7f, t.z - c * .7f), 1.4f);
            t.kopfNode.rotation.setFromAxisRad(Vector3.X, t.kopf);
            float schwung = MathUtils.sin(t.schritt * 2) * Math.min(.55f, t.tempo * .3f);
            t.beine[0].rotation.setFromAxisRad(Vector3.X, schwung); t.beine[1].rotation.setFromAxisRad(Vector3.X, -schwung);
            t.bild.calculateTransforms();
            t.bild.transform.setToTranslation(v).rotateRad(Vector3.Y, t.yaw).rotateRad(Vector3.X, -nick);
            v.y += .8f;
            ctx.draw(t.bild, v, 2);
        }
    }
}
