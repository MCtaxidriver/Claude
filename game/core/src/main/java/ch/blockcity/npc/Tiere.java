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
        ModelInstance bild; Node kopfNode, schwanz; final Node[] beine = new Node[4], knie = new Node[4], ohr = new Node[2]; float eigen = MathUtils.random(9f);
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

    private Node teil(com.badlogic.gdx.graphics.g3d.utils.ModelBuilder mb, String id, float x, float y, float z, Material mat) { Node n = mb.node(); n.id = id; n.translation.set(x, y, z); teil = mb.part(id, GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, mat); return n; }
    private MeshPartBuilder teil;
    /** Für die Modellschau. */
    public Model modell(GameWorld w, int art) { if (modelle[art] == null) modelle[art] = bauen(w, art); return modelle[art]; }
    /** art 3 ist die gefleckte Kuh. Vier Beine mit Knie, Kopf mit Hals, Ohren und Schwanz bewegen sich einzeln. */
    private Model bauen(GameWorld w, int art) {
        var mb = w.models.builder();
        Material mat = new Material(ColorAttribute.createDiffuse(Color.WHITE));
        boolean kuh = art == KUH || art == 3, bock = art == STEINBOCK;
        int fell = art == KUH ? 0x8a5a34 : art == 3 ? 0xf0ece2 : bock ? 0x7d6a55 : 0xeae4d4, dkl = art == KUH ? 0x6e4526 : art == 3 ? 0x2c2622 : bock ? 0x5a4a3a : 0xd8d0bc, bein = art == 3 ? 0xe4dfd2 : kuh ? 0x74492a : bock ? 0x4a3c30 : 0x2e2a28, huf = 0x231d18;
        float hoch = kuh ? .95f : bock ? .75f : .5f, lang = kuh ? 2 : bock ? 1.35f : 1.1f, dick = kuh ? .85f : bock ? .5f : .68f, ym = hoch + dick * .45f;
        mb.begin();
        teil(mb, "rumpf", 0, 0, 0, mat); MeshPartBuilder b = teil;
        if (art == SCHAF) { // Wolle aus Büscheln
            q(b, fell, 0, ym, 0, dick * .92f, dick * .92f, lang); Random r = new Random(4);
            for (int k = 0; k < 26; k++) { float a = r.nextFloat() * MathUtils.PI2, z = (r.nextFloat() - .5f) * lang * .92f, g = .2f + r.nextFloat() * .1f; q(b, k % 3 == 0 ? 0xf8f4ea : k % 3 == 1 ? fell : dkl, MathUtils.cos(a) * dick * .42f, ym + MathUtils.sin(a) * dick * .4f, z, g, g, g); }
        } else {
            q(b, fell, 0, ym, 0, dick * .86f, dick * .94f, lang * .92f); q(b, fell, 0, ym - .02f, 0, dick * .98f, dick * .7f, lang * .78f); q(b, fell, 0, ym + dick * .12f, lang * .36f, dick * .9f, dick * .94f, lang * .26f); q(b, fell, 0, ym + dick * .06f, -lang * .38f, dick * .9f, dick * .86f, lang * .26f); q(b, dkl, 0, ym + dick * .56f, 0, dick * .3f, .05f, lang * .8f);
            if (art == 3) { q(b, dkl, .03f, ym + .05f, .35f, dick * 1.0f, dick * .62f, .5f); q(b, dkl, -.04f, ym + .16f, .18f, dick * .99f, dick * .4f, .3f); q(b, dkl, -.02f, ym + .2f, -.55f, dick * 1.0f, dick * .5f, .4f); q(b, dkl, .1f, ym - .1f, -.35f, dick * .85f, dick * .5f, .3f); }
            if (kuh) { q(b, 0xe8b8a8, 0, hoch - .08f, -.45f, .42f, .24f, .42f); for (int e = -1; e <= 1; e += 2) for (int g = -1; g <= 1; g += 2) q(b, 0xd89c8c, e * .1f, hoch - .23f, -.45f + g * .1f, .06f, .09f, .06f); }
            if (bock) { q(b, 0xb8a890, 0, hoch + .03f, 0, dick * .5f, .06f, lang * .7f); q(b, dkl, 0, ym + .1f, lang * .5f, dick * .5f, .34f, .08f); }
        }
        // Kopf mit Hals am Drehpunkt vor der Brust
        float g = kuh ? 1 : bock ? .72f : .66f, ky = hoch + dick * .8f, kz = lang / 2 - .05f;
        teil(mb, "kopf", 0, ky, kz, mat); b = teil; int kf = art == SCHAF ? 0x2e2a28 : fell;
        q(b, art == SCHAF ? fell : fell, 0, -.06f * g, .02f, .38f * g, .5f * g, .42f * g); q(b, kf, 0, .1f * g, .26f * g, .34f * g, .38f * g, .42f * g); q(b, kf, 0, .02f, .46f * g, .28f * g, .28f * g, .24f * g);
        q(b, kuh ? 0xe0b8a0 : bock ? 0x5a4a3a : 0x3a3532, 0, -.05f, .6f * g, .3f * g, .22f * g, .16f * g); q(b, kuh ? 0xc89484 : 0x201a17, 0, -.13f * g, .58f * g, .24f * g, .07f * g, .16f * g);
        if (kuh) q(b, art == 3 ? 0x2c2622 : 0xe8d8c0, 0, .16f, .476f, .12f, .3f, .012f); if (art == SCHAF) { q(b, fell, 0, .3f * g, .12f * g, .4f * g, .16f * g, .3f * g); q(b, 0xf8f4ea, .05f, .38f * g, .18f * g, .22f * g, .1f * g, .2f * g); }
        for (int s = -1; s <= 1; s += 2) {
            q(b, 0x16120f, s * .175f * g, .15f * g, .36f * g, .02f, .08f, .08f); q(b, 0xf4f0ea, s * .18f * g, .165f * g, .375f * g, .02f, .025f, .025f); q(b, 0x18110e, s * .08f * g, -.03f, .685f * g, .045f * g, .05f * g, .01f);
            if (kuh) { q(b, 0xe8dcc0, s * .19f, .32f, .14f, .1f, .08f, .08f); q(b, 0xe8dcc0, s * .27f, .4f, .16f, .07f, .16f, .07f); q(b, 0x4a4038, s * .27f, .5f, .18f, .055f, .07f, .055f); }
            if (bock) { q(b, 0x4a4038, s * .1f, .36f, .1f, .1f, .26f, .13f); q(b, 0x4a4038, s * .13f, .56f, .0f, .09f, .2f, .16f); q(b, 0x4a4038, s * .16f, .68f, -.16f, .085f, .14f, .24f); q(b, 0x4a4038, s * .19f, .64f, -.36f, .075f, .13f, .2f); q(b, 0x4a4038, s * .21f, .5f, -.48f, .065f, .18f, .1f); for (int k = 0; k < 4; k++) q(b, 0x6a5e50, s * (.11f + k * .015f), .42f + k * .08f, .15f - k * .07f, .11f, .025f, .06f); }
        }
        if (bock) q(b, 0x4a3c30, 0, -.2f, .5f * g, .1f, .16f, .08f);
        if (kuh) { q(b, 0x7a2a20, 0, -.24f, .02f, .44f, .1f, .44f); q(b, 0xf0e8d0, 0, -.24f, .245f, .2f, .05f, .01f); q(b, 0xd8b040, 0, -.38f, .16f, .2f, .2f, .18f); q(b, 0xb08820, 0, -.49f, .16f, .24f, .05f, .22f); q(b, 0x3a3020, 0, -.53f, .16f, .05f, .05f, .05f); }
        for (int s = 0; s < 2; s++) { float e = s == 0 ? -1 : 1; teil(mb, "ohr" + s, e * .17f * g, ky + .2f * g, kz + .14f * g, mat); q(teil, kf, e * .1f * g, 0, 0, .22f * g, .1f * g, .08f * g); q(teil, kuh ? 0xe0b0a0 : 0x6a5a50, e * .11f * g, -.005f, .042f * g, .15f * g, .055f * g, .01f); }
        teil(mb, "schwanz", 0, hoch + dick * .8f, -lang / 2 + .02f, mat); if (kuh) { q(teil, dkl, 0, -.3f, -.03f, .07f, .62f, .07f); q(teil, art == 3 ? 0xf0ece2 : 0x3a2618, 0, -.68f, -.03f, .13f, .2f, .11f); } else q(teil, fell, 0, -.08f, -.04f, .13f, .24f, .1f);
        for (int k = 0; k < 4; k++) { // vorn links, vorn rechts, hinten links, hinten rechts
            float x = (k % 2 == 0 ? -1 : 1) * dick * .3f, z = k < 2 ? lang * .36f : -lang * .38f, d = kuh ? .2f : .13f, h = hoch + .06f;
            teil(mb, "bein" + k, x, h, z, mat); q(teil, art == SCHAF ? fell : fell, 0, -.02f, 0, d * 1.5f, hoch * .42f, d * (k < 2 ? 1.5f : 2f)); q(teil, bein, 0, -h * .32f, 0, d, h * .4f, d * 1.1f);
            teil(mb, "knie" + k, x, h * .5f, z, mat); q(teil, bein, 0, 0, 0, d * 1.02f, d * .8f, d * 1.05f); q(teil, bein, 0, -h * .23f, 0, d * .78f, h * .44f, d * .82f); q(teil, huf, 0, -h * .5f + .05f, .015f, d * 1.02f, .1f, d * 1.12f);
        }
        Model m = mb.end();
        for (int k = 0; k < 4; k++) haengen(m, "bein" + k, "knie" + k); for (int k = 0; k < 2; k++) haengen(m, "kopf", "ohr" + k);
        m.calculateTransforms();
        return m;
    }
    /** Hängt einen Knoten an einen anderen, ohne dass er seinen Ort verändert. */
    private static void haengen(Model m, String oben, String unten) { Node a = m.getNode(oben), b = m.getNode(unten); m.nodes.removeValue(b, true); a.addChild(b); b.translation.sub(a.translation); }

    @Override public void render3d(GameWorld w, RenderContext ctx) {
        for (Herde h : herden) if (h.tiere != null) for (int i = 0; i < h.tiere.size; i++) {
            zeichne(w, ctx, h.tiere.get(i), i % 2 == 1);
        }
    }
    /** Ein einzelnes Tier, auch für die Kühe auf den Bauernhöfen. */
    public void zeichne(GameWorld w, RenderContext ctx, Tier t, boolean gefleckt) {
            CityMap m = w.city;
            v.set(t.x, m.boden(t.x, t.z), t.z);
            if (v.dst2(ctx.cam.position) > 110 * 110) return;
            if (t.bild == null) {
                int a = t.art == KUH && gefleckt ? 3 : t.art;
                if (modelle[a] == null) modelle[a] = bauen(w, a);
                t.bild = new ModelInstance(modelle[a]);
                t.kopfNode = t.bild.getNode("kopf"); t.schwanz = t.bild.getNode("schwanz"); for (int k = 0; k < 4; k++) { t.beine[k] = t.bild.getNode("bein" + k); t.knie[k] = t.bild.getNode("knie" + k); if (k < 2) t.ohr[k] = t.bild.getNode("ohr" + k); }
            }
            float s = MathUtils.sin(t.yaw), c = MathUtils.cos(t.yaw), nick = MathUtils.atan2(m.boden(t.x + s * .7f, t.z + c * .7f) - m.boden(t.x - s * .7f, t.z - c * .7f), 1.4f);
            float zeit = w.time + t.eigen, lauf = MathUtils.clamp((t.tempo - 2) / 2.5f, 0, 1), geh = Math.min(1, t.tempo * 1.6f), ph = t.schritt * 2;
            // Im Schritt setzen die Beine nacheinander auf, im Galopp vorn und hinten zusammen
            for (int k = 0; k < 4; k++) {
                float a = ph + (k == 0 ? 0 : k == 3 ? .5f : k == 1 ? 3.14f : 3.64f) * (1 - lauf) + (k < 2 ? 0 : 2.6f) * lauf + (k % 2) * .5f * lauf, weit = (.42f + .26f * lauf) * geh, hebt = Math.max(0, MathUtils.cos(a)) * (.7f + .5f * lauf) * geh;
                t.beine[k].rotation.setFromAxisRad(Vector3.X, MathUtils.sin(a) * -weit - (k < 2 ? hebt * .3f : 0)); t.knie[k].rotation.setFromAxisRad(Vector3.X, k < 2 ? hebt : hebt * .7f);
            }
            float kauen = t.kopf > .6f ? .05f * MathUtils.sin(zeit * 7) : 0, nicken = .07f * MathUtils.sin(ph * 2) * geh, schau = t.kopf < .3f && geh < .2f ? .45f * MathUtils.sin(zeit * .5f) * Math.max(0, MathUtils.sin(zeit * .23f)) : 0;
            t.kopfNode.rotation.setEulerAnglesRad(schau, t.kopf + nicken + kauen - lauf * .15f, 0);
            t.schwanz.rotation.setEulerAnglesRad(0, .12f + lauf * .9f, (.12f + .4f * Math.max(0, MathUtils.sin(zeit * .7f))) * MathUtils.sin(zeit * (3 + lauf * 5)));
            for (int k = 0; k < 2; k++) { float zuck = Math.max(0, MathUtils.sin(zeit * 1.3f + k * 2.1f) - .82f) * 4; t.ohr[k].rotation.setFromAxisRad(Vector3.Z, (k == 0 ? -1 : 1) * (zuck * MathUtils.sin(zeit * 30) * .4f - .12f)); }
            v.y += Math.abs(MathUtils.sin(ph)) * (.02f * geh + .13f * lauf); nick += lauf * .09f * MathUtils.sin(ph + .6f);
            t.bild.calculateTransforms();
            t.bild.transform.setToTranslation(v).rotateRad(Vector3.Y, t.yaw).rotateRad(Vector3.X, -nick);
            v.y += .8f;
            ctx.draw(t.bild, v, 2);
    }
}
