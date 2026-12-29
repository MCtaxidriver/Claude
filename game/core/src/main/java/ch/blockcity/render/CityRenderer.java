package ch.blockcity.render;

import ch.blockcity.city.CityMap;
import ch.blockcity.city.Mobiliar;
import ch.blockcity.city.RoadNetwork;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.Disposable;

import static ch.blockcity.city.CityMap.*;

/**
 * Zeichnet die Stadt in Chunks (CHUNK x CHUNK Zellen). Pro Chunk zwei Modelle:
 * "base" (Boden, Gebaeude-Koerper, Baeume) fuer alle Distanzen und "detail" (Strassenmobiliar, Fenster, Lampen,
 * Dachdetails) nur in der Naehe (LOD). Fenster und Lampen nutzen je EIN gemeinsames Material (Tag/Nacht).
 */
public class CityRenderer implements Disposable, ch.blockcity.city.Stift {
    public static final int CHUNK = 16;
    public static final int CHUNKS = SIZE / CHUNK;
    private static final int BL = 9, BO = 6; // wie CityGenerator.BLOCK / BORDER

    private final CityMap city;
    private final Model[] models = new Model[CHUNKS * CHUNKS];
    private final Model[] detailModels = new Model[CHUNKS * CHUNKS];
    private final ModelInstance[] instances = new ModelInstance[CHUNKS * CHUNKS];
    private final ModelInstance[] details = new ModelInstance[CHUNKS * CHUNKS];
    private final BoundingBox[] bounds = new BoundingBox[CHUNKS * CHUNKS];
    /** Entfernte Baeume: sehr einfache Boxen, statt der vollen Baeume des Detail-Modells. */
    private final Model[] farModels = new Model[CHUNKS * CHUNKS];
    private final ModelInstance[] fars = new ModelInstance[CHUNKS * CHUNKS];
    private final int[] baseVerts = new int[CHUNKS * CHUNKS], detailVerts = new int[CHUNKS * CHUNKS];
    @SuppressWarnings("unchecked")
    private final java.util.ArrayList<CityMap.Building>[] chunkBd = new java.util.ArrayList[CHUNKS * CHUNKS];
    private int evictCursor;
    /** Profiler-Statistik: aktuell gebaute Chunks, Vertices, laengste Build-Zeit (ms). */
    public static int statLive, statVerts;
    public static float statMaxBuildMs;
    private final ModelBuilder mb = new ModelBuilder();
    private final Color c = new Color();
    private final Vector3 center = new Vector3();
    private final Material material = new Material("base", ColorAttribute.createDiffuse(Color.WHITE));
    private final Material wasserMat = Glanz.auf(new Material("wasser", ColorAttribute.createDiffuse(Color.WHITE)), Glanz.WASSER);
    /** Scheiben von Räumen, in denen nachts kein Licht brennt. */
    public final Material glasMat = Glanz.auf(new Material("glas", ColorAttribute.createDiffuse(Color.WHITE)), Glanz.SCHEIBE);
    private final Material propMat = new Material("props", ColorAttribute.createDiffuse(Color.WHITE)), zierMat = new Material("zier", ColorAttribute.createDiffuse(Color.WHITE));
    /** Gemeinsame Materialien: Farben werden zur Laufzeit gesetzt (siehe setNight). */
    public final Material windowMat = new Material("win", ColorAttribute.createDiffuse(0.2f, 0.26f, 0.4f, 1f),
            ColorAttribute.createEmissive(0, 0, 0, 1));
    public final Material lampMat = new Material("lamp", ColorAttribute.createDiffuse(0.4f, 0.4f, 0.4f, 1f),
            ColorAttribute.createEmissive(0, 0, 0, 1));
    /** Lichtkreis am Boden unter jeder Laterne. Er wird nachts einfach zum Bild addiert und kostet darum keine echte Lampe. */
    private final Material scheinMat = new Material("schein", ColorAttribute.createDiffuse(Color.WHITE), ColorAttribute.createEmissive(1f, .74f, .38f, 1),
            new com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute(true, GL20.GL_SRC_ALPHA, GL20.GL_ONE, 1f),
            new com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute(GL20.GL_LEQUAL, false));
    /** Weicher Schatten, wo Hauswand und Boden zusammenkommen. Ohne ihn schweben Klötze. */
    private final Material kontaktMat = new Material("kontakt", ColorAttribute.createDiffuse(Color.WHITE),
            new com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute(true, GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, 1f), new com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute(GL20.GL_LEQUAL, false));
    private boolean scheint; private float altX, altZ, vorX, vorZ; private int schub; // nach einem Sprung an einen anderen Ort baue ich kurz mit voller Kraft
    private final Color dayWin = new Color(0.27f, 0.37f, 0.54f, 1), nightWin = new Color(1f, 0.83f, 0.52f, 1);
    public float lodDistance = 190f;
    public long lastBuildNanos, maxBuildNanos;
    MeshPartBuilder p;
    private final ch.blockcity.city.InselBauten inseln = new ch.blockcity.city.InselBauten(this);
    private final ch.blockcity.city.Bauplan plan = new ch.blockcity.city.Bauplan(this);
    private final ch.blockcity.city.Strassenbild strasse;
    private final int[] segBuf = new int[2048];
    private Model seaModel;
    private ModelInstance seaInst;

    /** Nur für Tests. */
    public static CityRenderer letzter;
    /** Diese Stadt wird gerade ersetzt, eine neue Welt entsteht. */
    boolean alt; public static void neueWelt() { if (letzter != null) letzter.alt = true; }
    /** Häuser ausserhalb des Stadtplans, zum Beispiel Firmen. Sie werfen denselben Schatten wie alle anderen. */
    private final com.badlogic.gdx.utils.Array<ModelInstance> zusatz = new com.badlogic.gdx.utils.Array<>(); private int zusatzStand;
    private static final com.badlogic.gdx.utils.Array<ModelInstance> spaeter = new com.badlogic.gdx.utils.Array<>();
    /** Ein Haus kommt dazu oder wird ersetzt. Beide dürfen null sein. */
    public static void steht(ModelInstance alt, ModelInstance neu) { CityRenderer c = letzter; if (c == null || c.alt) { if (neu != null) spaeter.add(neu); return; } if (alt != null) c.zusatz.removeValue(alt, true); if (neu != null) c.zusatz.add(neu); c.zusatzStand++; }
    /** Hier dreht sich in der Nacht ein Leuchtfeuer. Mehrmals melden schadet nicht. */
    public static void leuchtturm(float x, float y, float z) { Niederschlag.turm(x, y, z); }
    /** Laterne ausserhalb des Strassenplans: ihr Licht fällt auf Boden und Wände wie bei allen anderen. */
    public static void laterne(float x, float y, float z) { Licht.extra(x, y, z); }
    public CityRenderer(CityMap city) {
        letzter = this; Licht.leer(); zusatz.clear(); zusatz.addAll(spaeter); spaeter.clear(); Glanz.stadtDa();
        this.city = city;
        strasse = new ch.blockcity.city.Strassenbild(city, this);
        float pad = 34f;
        for (int cz = 0; cz < CHUNKS; cz++)
            for (int cx = 0; cx < CHUNKS; cx++) {
                float maxH = 1;
                for (int z = cz * CHUNK; z < (cz + 1) * CHUNK; z++)
                    for (int x = cx * CHUNK; x < (cx + 1) * CHUNK; x++) maxH = Math.max(maxH, Math.max(city.heightAt(x, z), city.gelaende == null ? 0 : city.gelaende.ecke(x, z)));
                bounds[cz * CHUNKS + cx] = new BoundingBox(
                        new Vector3(cx * CHUNK * CELL - pad, -1, cz * CHUNK * CELL - pad),
                        new Vector3((cx + 1) * CHUNK * CELL + pad, maxH + 14, (cz + 1) * CHUNK * CELL + pad));
            }
        for (CityMap.Building bd : city.buildings) {
            if (bd.weg) continue;
            int ci = (bd.z0 / CHUNK) * CHUNKS + bd.x0 / CHUNK;
            if (chunkBd[ci] == null) chunkBd[ci] = new java.util.ArrayList<>();
            chunkBd[ci].add(bd);
        }
        for (CityMap.Building bd : city.buildings)
            if ("Fernsehturm".equals(bd.name)) bounds[(bd.z0 / CHUNK) * CHUNKS + bd.x0 / CHUNK].max.y = 165;
        for (CityMap.Building bd : city.buildings)
            if (bd.height + 14 > bounds[(bd.z0 / CHUNK) * CHUNKS + bd.x0 / CHUNK].max.y)
                bounds[(bd.z0 / CHUNK) * CHUNKS + bd.x0 / CHUNK].max.y = bd.height + 14;
        // grosse Meeresflaeche bis zum Horizont
        mb.begin();
        MeshPartBuilder sp = mb.part("sea", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, wasserMat);
        sp.setColor(0.15f, 0.42f, 0.72f, 1);
        // Der Nebel wird pro Ecke gerechnet. Darum reise ich mit einer Scheibe aus Ringen um die Kamera statt mit einer einzigen Riesenfläche.
        float[] ringe = {0, .05f, .11f, .18f, .26f, .35f, .45f, .56f, .68f, .84f, 1};
        for (int j = 0; j + 1 < ringe.length; j++) for (int i = 0; i < 48; i++) {
            float a = i * MathUtils.PI2 / 48, b = (i + 1) * MathUtils.PI2 / 48, r = ringe[j], q = ringe[j + 1];
            sp.rect(MathUtils.cos(a) * r, 0, MathUtils.sin(a) * r, MathUtils.cos(b) * r, 0, MathUtils.sin(b) * r, MathUtils.cos(b) * q, 0, MathUtils.sin(b) * q, MathUtils.cos(a) * q, 0, MathUtils.sin(a) * q, 0, 1, 0);
        }
        seaModel = mb.end();
        seaInst = new ModelInstance(seaModel);
        teilen(seaInst);
        Glanz.auf(windowMat, Glanz.SCHEIBE);
        Glanz.draussen(material);
        Glanz.draussen(propMat); Glanz.draussen(zierMat);
    }

    /** Alle Stücke sollen dasselbe Material benutzen, damit ich Uhrzeit und Wellen nur an einer Stelle setze. */
    private void teilen(ModelInstance inst) {
        for (Node n : inst.nodes) for (NodePart np : n.parts) {
            if ("win".equals(np.material.id)) np.material = windowMat;
            else if ("base".equals(np.material.id)) np.material = material;
            else if ("props".equals(np.material.id)) np.material = propMat;
            else if ("zier".equals(np.material.id)) np.material = zierMat;
            else if ("lamp".equals(np.material.id)) np.material = lampMat;
            else if ("schein".equals(np.material.id)) { np.material = scheinMat; np.enabled = scheint; }
            else if ("kontakt".equals(np.material.id)) { np.material = kontaktMat; np.enabled = ch.blockcity.ui.Settings.effekte() > 0; }
            else if ("wasser".equals(np.material.id)) np.material = wasserMat;
            else if ("glas".equals(np.material.id)) np.material = glasMat;
        }
    }

    /** nightFactor 0 = Tag, 1 = Nacht: Fenster- und Lampenfarben. */
    public void setNight(float n) {
        ColorAttribute d = (ColorAttribute) windowMat.get(ColorAttribute.Diffuse);
        ColorAttribute e = (ColorAttribute) windowMat.get(ColorAttribute.Emissive);
        d.color.set(dayWin).lerp(nightWin, n);
        Glanz.licht(windowMat, n);
        ((com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute) scheinMat.get(com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute.Type)).opacity = n;
        boolean an = n > .03f && ch.blockcity.ui.Settings.quality > 0;
        if (an != scheint) {
            scheint = an;
            for (ModelInstance m : details) if (m != null) teilen(m);
        }
        e.color.set(nightWin.r * 0.8f * n, nightWin.g * 0.75f * n, nightWin.b * 0.6f * n, 1);
        ColorAttribute ld = (ColorAttribute) lampMat.get(ColorAttribute.Diffuse);
        ColorAttribute le = (ColorAttribute) lampMat.get(ColorAttribute.Emissive);
        float g = 0.35f + 0.65f * n;
        ld.color.set(g, g, g, 1);
        le.color.set(1f * n, 0.9f * n, 0.6f * n, 1);
    }

    /** Baut alle Chunks im Voraus (Ladebildschirm). */
    public void buildAll() {
        for (int i = 0; i < models.length; i++) if (models[i] == null) build(i % CHUNKS, i / CHUNKS);
    }

    private int frameNo;
    private final int[] candKey = new int[4];
    private final float[] candD = new float[4];
    private int candN;

    private void cand(int key, float d) {
        int k;
        if (candN < candKey.length) k = candN++;
        else { if (candD[candKey.length - 1] <= d) return; k = candKey.length - 1; }
        // sortiert einfuegen (kleinste Distanz zuerst)
        while (k > 0 && candD[k - 1] > d) { candD[k] = candD[k - 1]; candKey[k] = candKey[k - 1]; k--; }
        candD[k] = d; candKey[k] = key;
    }

    /** Zählt die fertigen Stücke in der Nähe, damit der Schatten nachzieht, sobald ein neues Stück gebaut ist. */
    int bauStand(float mx, float mz, float r) {
        int s = 0, b = CHUNK * (int) CELL;
        for (int z = Math.max(0, (int) ((mz - r) / b)); z <= Math.min(CHUNKS - 1, (int) ((mz + r) / b)); z++) for (int x = Math.max(0, (int) ((mx - r) / b)); x <= Math.min(CHUNKS - 1, (int) ((mx + r) / b)); x++) { int i = z * CHUNKS + x; s = s * 3 + (instances[i] != null ? 1 : 0) + (details[i] != null ? 1 : 0); }
        return s * 31 + zusatzStand;
    }
    /** Blumenkisten und Rahmen zeichne ich nur in der Nähe und nie im Schattenbild, sonst ruckeln dichte Städte. */
    private void schmuck(ModelInstance m, boolean an) { for (Node n : m.nodes) for (NodePart np : n.parts) if (np.material == zierMat) np.enabled = an; }
    /** Alles, was in der Nähe Schatten wirft. */
    void schatten(com.badlogic.gdx.graphics.g3d.ModelBatch batch, float mx, float mz, float r) {
        for (ModelInstance i : zusatz) { float dx = i.transform.val[12] - mx, dz = i.transform.val[14] - mz; if (dx * dx + dz * dz < (r + 45) * (r + 45)) batch.render(i); }
        float b = CHUNK * CELL;
        for (int z = Math.max(0, (int) ((mz - r) / b)); z <= Math.min(CHUNKS - 1, (int) ((mz + r) / b)); z++) for (int x = Math.max(0, (int) ((mx - r) / b)); x <= Math.min(CHUNKS - 1, (int) ((mx + r) / b)); x++) {
            int i = z * CHUNKS + x;
            if (instances[i] != null) batch.render(instances[i]);
            if (details[i] != null) { schmuck(details[i], false); batch.render(details[i]); } else if (fars[i] != null) batch.render(fars[i]);
        }
    }

    /** Das Spiegelbild der Stadt: gleiche Stücke, aber weniger weit und nur in der Nähe mit Kleinteilen. Hier baue ich nichts neu. */
    void spiegelbild(com.badlogic.gdx.graphics.g3d.ModelBatch batch, com.badlogic.gdx.graphics.g3d.Environment env, com.badlogic.gdx.graphics.PerspectiveCamera c, float weit, float nah) {
        float b = CHUNK * CELL, mx = c.position.x, mz = c.position.z, h = b * .5f;
        for (int z = Math.max(0, (int) ((mz - weit) / b)); z <= Math.min(CHUNKS - 1, (int) ((mz + weit) / b)); z++) for (int x = Math.max(0, (int) ((mx - weit) / b)); x <= Math.min(CHUNKS - 1, (int) ((mx + weit) / b)); x++) {
            int i = z * CHUNKS + x; if (instances[i] == null || !c.frustum.boundsInFrustum(bounds[i])) continue; batch.render(instances[i], env);
            float dx = Math.max(0, Math.abs((x + .5f) * b - mx) - h), dz = Math.max(0, Math.abs((z + .5f) * b - mz) - h); boolean fein = dx * dx + dz * dz < nah * nah && details[i] != null;
            if (fein) { schmuck(details[i], false); batch.render(details[i], env); } else if (fars[i] != null) batch.render(fars[i], env);
        }
    }

    public void render(RenderContext ctx) {
        frameNo++;
        Glanz.takt(wasserMat, windowMat, glasMat);
        candN = 0;
        // Wo die Fernsicht beginnt, hört diese Fläche auf. Sonst übermalt sie das Land, das nur noch dort steht
        float hoch = ctx.cam.position.y + 1.1f, rand = Fernsicht.rand <= 0 ? ctx.cam.far * 2 : (float) Math.sqrt(Math.max(1, Fernsicht.rand * Fernsicht.rand - hoch * hoch)) + 1;
        seaInst.transform.setToTranslation(ctx.cam.position.x, -1.1f, ctx.cam.position.z).scale(rand, 1, rand);
        ctx.batch.render(seaInst, ctx.env);
        float vd = ctx.viewDistance + CHUNK * CELL;
        float far = ctx.viewDistance + 40f, far2 = far * far, half = CHUNK * CELL * 0.5f;
        float lod = Math.min(lodDistance, ctx.viewDistance * 0.75f);
        float l = lod + CHUNK * CELL * 0.5f, l2 = l * l, vd2 = vd * vd;
        float camX = ctx.cam.position.x, camZ = ctx.cam.position.z;
        if (Math.abs(camX - altX) + Math.abs(camZ - altZ) > 60) schub = 25; else if (schub > 0) schub--; float dtV = Math.max(.001f, Gdx.graphics.getDeltaTime()), gx = (camX - altX) / dtV, gz = (camZ - altZ) / dtV; altX = camX; altZ = camZ; if (gx * gx + gz * gz > 300 * 300) gx = gz = 0; vorX += (gx - vorX) * Math.min(1, dtV * 4); vorZ += (gz - vorZ) * Math.min(1, dtV * 4);
        float zielX = camX + vorX * 1.4f, zielZ = camZ + vorZ * 1.4f, tempo = (float) Math.sqrt(vorX * vorX + vorZ * vorZ); if (tempo > 45) { l = Math.max(150, lod - (tempo - 45) * 1.2f) + half; l2 = l * l; }
        float breite = CHUNK * CELL;
        int links = Math.max(0, (int)((camX-vd)/breite)), rechts = Math.min(CHUNKS-1,(int)((camX+vd)/breite));
        int oben = Math.max(0, (int)((camZ-vd)/breite)), unten = Math.min(CHUNKS-1,(int)((camZ+vd)/breite));
        for (int z = oben; z <= unten; z++) for (int x = links; x <= rechts; x++) {
            int i = z*CHUNKS+x;
            BoundingBox b = bounds[i];
            b.getCenter(center);
            float dx = center.x - camX, dz = center.z - camZ;
            float d2 = dx * dx + dz * dz;
            if (d2 > vd2) continue;
            float ex = Math.max(0f, Math.abs(dx) - half), ez = Math.max(0f, Math.abs(dz) - half);
            if (ex * ex + ez * ez > far2) continue; // jenseits des Nebelendes
            float vx = center.x - zielX, vz = center.z - zielZ, v2 = Math.min(d2, vx * vx + vz * vz); // nah bei mir oder nah bei dem Ort, wo ich gleich bin
            if (!ctx.cam.frustum.boundsInFrustum(b)) { if (instances[i] == null) cand(i * 2, v2 + 60000f); else if (details[i] == null && v2 < l2) cand(i * 2 + 1, v2 + 130000f); continue; } // hinter mir baue ich nur, wenn sonst nichts zu tun ist
            if (instances[i] == null) { // fehlt noch: naechste zuerst bauen
                cand(i * 2, v2);
                continue;
            }
            ctx.batch.render(instances[i], ctx.env);
            if (details[i] == null && d2 >= l2 && v2 < l2) cand(i * 2 + 1, v2 + 60000f);
            if (d2 < l2) {
                if (details[i] == null) {
                    cand(i * 2 + 1, v2 + 40000f);
                    if (fars[i] != null) ctx.batch.render(fars[i], ctx.env); // bis das Detail da ist
                } else { schmuck(details[i], ex * ex + ez * ez < (ch.blockcity.ui.Settings.quality > 1 ? 80 * 80 : 40 * 40)); ctx.batch.render(details[i], ctx.env); }
            } else if (fars[i] != null) ctx.batch.render(fars[i], ctx.env);
        }
        // Nach dem Start mehr, danach wenig pro Bild. Fehlt der Boden in der Nähe, darf es etwas länger gehen
        long t0 = System.nanoTime(); boolean loch = candN > 0 && (candKey[0] & 1) == 0 && candD[0] < 230 * 230; long bis = t0 + (frameNo < 120 || schub > 0 ? 40_000_000L : loch ? 7_000_000L : 3_500_000L);
        if (loch && baut >= 0 && bauArt == 1 && phase < 3 && candD[0] < 150 * 150) beenden();
        int k = 0; while (true) {
            if (baut >= 0) { if (!weiter(bis)) break; }
            else { while (k < candN && ((candKey[k] & 1) == 0 ? instances[candKey[k] >> 1] : details[candKey[k] >> 1]) != null) k++; if (k >= candN) break; anfangen(candKey[k] >> 1, candKey[k] & 1); k++; }
            if (System.nanoTime() >= bis) break;
        }
        messen(System.nanoTime() - t0, camX, camZ, far2);
        evict(camX, camZ, vd);
    }
    /** Nur für Tests: wie lange Bilder auf den Stadtbau warten und wie viele Stücke dabei noch fehlen. */
    public static boolean messung; private final java.util.ArrayList<Float> mess = new java.util.ArrayList<>(); private long loch, ohne, bilder;
    private void messen(long ns, float cx, float cz, float far2) {
        if (!messung) return; mess.add(ns / 1e6f); bilder++; float breite = CHUNK * CELL; for (int z = (int) ((cz - 260) / breite); z <= (cz + 260) / breite; z++) for (int x = (int) ((cx - 260) / breite); x <= (cx + 260) / breite; x++) { if (x < 0 || z < 0 || x >= CHUNKS || z >= CHUNKS) continue; float ex = Math.max(0, Math.abs((x + .5f) * breite - cx) - breite / 2), ez = Math.max(0, Math.abs((z + .5f) * breite - cz) - breite / 2); float d = ex * ex + ez * ez; if (d < 200 * 200 && instances[z * CHUNKS + x] == null) loch++; if (d < 60 * 60 && details[z * CHUNKS + x] == null) ohne++; }
    }
    public String messwerte() { java.util.Collections.sort(mess); int n = mess.size(); if (n == 0) return "[BAU] nichts"; int ueber = 0; float s = 0; for (float f : mess) { if (f > 10) ueber++; s += f; } String t = String.format("[BAU] %d Bilder, Mitte %.1f ms, 95%% %.1f, 99%% %.1f, längstes %.1f, über 10 ms %d, Summe %.0f ms, fehlende Böden pro Bild %.2f, fehlende Kleinteile nah %.2f", n, mess.get(n / 2), mess.get(n * 95 / 100), mess.get(n * 99 / 100), mess.get(n - 1), ueber, s, loch / (float) bilder, ohne / (float) bilder); mess.clear(); loch = ohne = bilder = 0; return t; }

    /** Gibt weit entfernte Chunk-Modelle frei (Speicher), 48 Chunks pro Frame geprueft. */
    private void evict(float camX, float camZ, float vd) {
        float lim = vd + CHUNK * CELL * 2f;
        lim *= lim;
        for (int n = 0; n < 48; n++) {
            int i = evictCursor;
            evictCursor = (evictCursor + 1) % models.length;
            if (models[i] == null || i == baut) continue;
            bounds[i].getCenter(center);
            float dx = center.x - camX, dz = center.z - camZ;
            if (dx * dx + dz * dz < lim) continue;
            statLive--; statVerts -= baseVerts[i] + detailVerts[i];
            ch.blockcity.spass.Wiederholung.vergiss(models[i]); models[i].dispose(); models[i] = null; instances[i] = null;
            if (detailModels[i] != null) { ch.blockcity.spass.Wiederholung.vergiss(detailModels[i]); detailModels[i].dispose(); detailModels[i] = null; details[i] = null; }
            if (farModels[i] != null) { ch.blockcity.spass.Wiederholung.vergiss(farModels[i]); farModels[i].dispose(); farModels[i] = null; fars[i] = null; }
            baseVerts[i] = detailVerts[i] = 0;
        }
    }

    private static int vertsOf(Model m) {
        int n = 0;
        for (int k = 0; k < m.meshes.size; k++) n += m.meshes.get(k).getNumVertices();
        return n;
    }

    // ------------------------------------------------------------------ build

    /** Baustelle: Ein Kartenstück entsteht in vielen kleinen Schritten über mehrere Bilder verteilt, sonst ruckelt es beim schnellen Fahren. art 0 ist der Boden mit den Häusern, art 1 sind die Kleinteile. */
    private int baut = -1, bauArt, phase, zeile; private long bauZeit;
    private void anfangen(int i, int art) { baut = i; bauArt = art; phase = zeile = 0; bauZeit = 0; }
    /** Baut weiter, bis die Zeit um ist. Wahr heisst: fertig. */
    private boolean weiter(long bis) {
        long t = System.nanoTime(); boolean fertig; do fertig = bauArt == 0 ? bodenSchritt() : teilSchritt(); while (!fertig && System.nanoTime() < bis); bauZeit += System.nanoTime() - t; if (!fertig) return false;
        baut = -1; lastBuildNanos = bauZeit; maxBuildNanos = Math.max(maxBuildNanos, bauZeit); statMaxBuildMs = Math.max(statMaxBuildMs, bauZeit / 1e6f); return true;
    }
    private void beenden() { if (baut >= 0) weiter(Long.MAX_VALUE); }
    private void build(int chX, int chZ) { beenden(); anfangen(chZ * CHUNKS + chX, 0); beenden(); }
    private void buildDetail(int chX, int chZ) { beenden(); anfangen(chZ * CHUNKS + chX, 1); beenden(); }
    private void naechste() { phase++; zeile = 0; }

    private boolean bodenSchritt() {
        int i = baut, x0 = i % CHUNKS * CHUNK, z0 = i / CHUNKS * CHUNK; java.util.ArrayList<CityMap.Building> bl = chunkBd[i];
        switch (phase) {
            case 0 -> { mb.begin(); p = mb.part("c", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, material); naechste(); }
            case 1 -> { int z = z0 + zeile; for (int x = x0; x < x0 + CHUNK; x++) { ground(x, z); if (x >= 512 || z >= 512) { hang(x, z); strasse.fern(x, z); gerade(); } } if (++zeile == CHUNK) naechste(); }
            case 2 -> { if (city.roads != null) roadRibbons(x0, z0); naechste(); }
            case 3 -> { if (city.gelaende != null) gipfelwege(x0 * CELL, z0 * CELL, (x0 + CHUNK) * CELL, (z0 + CHUNK) * CELL); naechste(); }
            case 4 -> { if (bl != null && zeile < bl.size()) { if (p.lastIndex() > 32800) p = mb.part("c", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, material); haus(bl.get(zeile)); plan.koerper(bl.get(zeile)); tuer = null; zeile++; } else naechste(); }
            case 5 -> {
                boolean anyWater = false; for (int z = z0; z < z0 + CHUNK && !anyWater; z++) for (int x = x0; x < x0 + CHUNK; x++) { byte t = city.tiles[idx(x, z)]; if (t == WATER || t == BRIDGE) { anyWater = true; break; } }
                // Ein neues Stück schliesst das vorherige ab, darum kommt das Wasser zuletzt
                if (anyWater) { p = mb.part("wasser", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, wasserMat); p.setColor(0.15f, 0.42f, 0.72f, 1); p.rect(x0 * CELL, -0.6f, (z0 + CHUNK) * CELL, (x0 + CHUNK) * CELL, -0.6f, (z0 + CHUNK) * CELL, (x0 + CHUNK) * CELL, -0.6f, z0 * CELL, x0 * CELL, -0.6f, z0 * CELL, 0, 1, 0); }
                models[i] = mb.end(); instances[i] = new ModelInstance(models[i]); teilen(instances[i]); baseVerts[i] = vertsOf(models[i]); statLive++; statVerts += baseVerts[i]; naechste();
            }
            default -> { buildFar(i % CHUNKS, i / CHUNKS); return true; }
        }
        return false;
    }

    private boolean teilSchritt() {
        int i = baut, x0 = i % CHUNKS * CHUNK, z0 = i / CHUNKS * CHUNK, attr = Usage.Position | Usage.Normal | Usage.ColorPacked, z = z0 + zeile; java.util.ArrayList<CityMap.Building> bl = chunkBd[i]; CityMap.Building b = bl != null && zeile < bl.size() ? bl.get(zeile) : null;
        switch (phase) {
            case 0 -> { mb.begin(); p = mb.part("props", GL20.GL_TRIANGLES, attr, propMat); naechste(); }
            case 1 -> { for (int x = x0; x < x0 + CHUNK; x++) { hang(x, z); strasse.zelle(x, z); gerade(); } if (++zeile == CHUNK) naechste(); }
            case 2 -> { if (city.roads != null) roadProps(x0, z0); masten(x0, z0, (mx, mz) -> ch.blockcity.city.Moebel.baue((q, bx, by, bz, bw, bh, bd) -> box(mx + bx, by, mz + bz, bw, bh, bd, (q >> 16 & 255) / 255f, (q >> 8 & 255) / 255f, (q & 255) / 255f), Mobiliar.LATERNE, 0)); naechste(); }
            case 3 -> { for (int x = x0; x < x0 + CHUNK; x++) { hang(x, z); strasse.extra(x, z); gerade(); } if (++zeile == CHUNK) naechste(); }
            case 4 -> { if (b == null) { naechste(); break; } platz(attr); haus(b); buildingProps(b); plan.dach(b); if (ch.blockcity.ui.Settings.quality > 0) plan.tafel(b); haustuer(b); zeile++; }
            case 5 -> { if (b == null || ch.blockcity.ui.Settings.quality <= 0) { naechste(); break; } if (zeile == 0 || p.lastIndex() > 32800) p = mb.part("zier", GL20.GL_TRIANGLES, attr, zierMat); zierde(b); zeile++; }
            case 6 -> { p = mb.part("glas", GL20.GL_TRIANGLES, attr, glasMat); naechste(); }
            case 7 -> { if (b == null) { p = mb.part("win", GL20.GL_TRIANGLES, attr, windowMat); naechste(); break; } haus(b); dunkel = true; windows(b); inselfenster(b); dunkel = false; zeile++; } // Räume ohne Licht gehören zu den Kleinteilen, damit sie nachts nicht mitleuchten
            case 8 -> { if (b == null) { p = mb.part("lamp", GL20.GL_TRIANGLES, attr, lampMat); naechste(); break; } haus(b); windows(b); inselfenster(b); zeile++; }
            case 9 -> { for (int x = x0; x < x0 + CHUNK; x++) { hang(x, z); lamps(x, z); gerade(); } if (++zeile == CHUNK) naechste(); }
            case 10 -> { if (city.roads != null) roadLamps(x0, z0); p.setColor(1f, .95f, .75f, 1); masten(x0, z0, (mx, mz) -> box(mx, 6.33f, mz, .7f, .26f, .7f)); if (bl != null) { p = mb.part("kontakt", GL20.GL_TRIANGLES, attr, kontaktMat); for (CityMap.Building k : bl) kontakt(k); } naechste(); }
            case 11 -> { if (b == null) { p = mb.part("schein", GL20.GL_TRIANGLES, attr, scheinMat); naechste(); break; } glow(b); zeile++; }
            case 12 -> {
                masten(x0, z0, (mx, mz) -> schein(mx, mz, .18f));
                for (int q = z0; q < z0 + CHUNK; q++) for (int x = x0; x < x0 + CHUNK; x++) if (city.tiles[idx(x, q)] == SIDEWALK && Mobiliar.art(city, x, q, mob) == Mobiliar.LATERNE) { hang(x, q); schein(mob[0] + mob[2] * .5f, mob[1] + mob[3] * .5f, .16f); gerade(); }
                if (city.roads != null) { int cnt = city.roads.segmentsInCells(x0, z0, x0 + CHUNK, z0 + CHUNK, segBuf); for (int k = 0; k < cnt; k++) if (ch.blockcity.city.Strassenbild.laterne(city, segBuf[k], tang)) { hebe(tang[0], tang[1]); schein(tang[0], tang[1], .18f); gerade(); } } naechste();
            }
            default -> { detailModels[i] = mb.end(); detailVerts[i] = vertsOf(detailModels[i]); statVerts += detailVerts[i]; ModelInstance inst = new ModelInstance(detailModels[i]); teilen(inst); details[i] = inst; return true; }
        }
        return false;
    }

    /** Nur für Tests: baut jedes Stück der Karte einmal und meldet das grösste. Ein Netz darf höchstens 65535 Ecken haben. */
    public String alleBauen() {
        int groesstes = 0, wo = 0, netz = 0; long summe = 0, t = System.nanoTime(); int n = 0;
        for (int i = 0; i < CHUNKS * CHUNKS; i++) { if (details[i] != null) continue; try { buildDetail(i % CHUNKS, i / CHUNKS); } catch (RuntimeException e) { return "[STUECKE] FEHLER bei " + i % CHUNKS + "," + i / CHUNKS + " " + e; } n++; summe += detailVerts[i]; if (detailVerts[i] > groesstes) { groesstes = detailVerts[i]; wo = i; } for (var m : detailModels[i].meshes) netz = Math.max(netz, m.getNumVertices()); statVerts -= detailVerts[i]; detailVerts[i] = 0; ch.blockcity.spass.Wiederholung.vergiss(detailModels[i]); detailModels[i].dispose(); detailModels[i] = null; details[i] = null; }
        return "[STUECKE] " + n + " gebaut, Schnitt " + summe / n + ", grösstes " + groesstes + " bei " + wo % CHUNKS + "," + wo / CHUNKS + ", grösstes Netz " + netz + ", " + (System.nanoTime() - t) / 1000000f / n + " ms pro Stück";
    }
    /** Nur für Tests: sucht senkrechte Flächen verschiedener Farbe, die in derselben Ebene liegen und darum flackern. */
    public String ebenen(float nahe) {
        java.util.TreeMap<String, int[]> zahl = new java.util.TreeMap<>(); java.util.HashMap<String, String> wo = new java.util.HashMap<>(); int summe = 0;
        for (int i = 0; i < CHUNKS * CHUNKS; i++) {
            if (chunkBd[i] == null) continue; boolean b0 = models[i] == null, d0 = details[i] == null; if (b0) build(i % CHUNKS, i / CHUNKS); if (d0) buildDetail(i % CHUNKS, i / CHUNKS);
            java.util.HashMap<Long, java.util.ArrayList<float[]>> fach = new java.util.HashMap<>();
            for (int q = 0; q < 2; q++) for (Node n : (q == 0 ? instances[i] : details[i]).nodes) for (NodePart np : n.parts) {
                String mat = np.material.id; if (mat.equals("schein") || np.meshPart.size == 0) continue; var me = np.meshPart.mesh; int vs = me.getVertexSize() / 4, sz = np.meshPart.size; short[] ix = new short[sz]; me.getIndices(np.meshPart.offset, sz, ix, 0); float[] v = new float[me.getNumVertices() * vs]; me.getVertices(v); int no = me.getVertexAttribute(Usage.Normal).offset / 4, co = me.getVertexAttribute(Usage.ColorPacked).offset / 4;
                for (int k = 0; k + 5 < sz; k += 6) {
                    int o = (ix[k] & 0xffff) * vs; float nx = v[o + no], nz = v[o + no + 2]; int dir = nz > .99f ? 0 : nz < -.99f ? 1 : nx > .99f ? 2 : nx < -.99f ? 3 : -1; if (dir < 0) continue; float a0 = 1e9f, a1 = -1e9f, y0 = 1e9f, y1 = -1e9f, f = dir < 2 ? v[o + 2] : v[o]; for (int e = 0; e < 6; e++) { int u = (ix[k + e] & 0xffff) * vs; float a = dir < 2 ? v[u] : v[u + 2]; a0 = Math.min(a0, a); a1 = Math.max(a1, a); y0 = Math.min(y0, v[u + 1]); y1 = Math.max(y1, v[u + 1]); }
                    float[] neu = {f, a0, a1, y0, y1, v[o + co], mat.hashCode()}; long z = Math.round(f / .1f); for (long g = z - 1; g <= z + 1; g++) { var l = fach.get(g * 4 + dir); if (l == null) continue; for (float[] w : l) { if (Math.abs(w[0] - f) > nahe || w[5] == neu[5] && w[6] == neu[6]) continue; float ba = Math.min(a1, w[2]) - Math.max(a0, w[1]), bh = Math.min(y1, w[4]) - Math.max(y0, w[3]); if (ba < .08f || bh < .08f || ba * bh < .1f) continue; summe++; String key = mat(w[6]) + "/" + mat + String.format(" %.3f %06x %06x", Math.abs(w[0] - f), Float.floatToRawIntBits(w[5]) & 0xffffff, Float.floatToRawIntBits(neu[5]) & 0xffffff); zahl.computeIfAbsent(mat(w[6]) + "/" + mat, t -> new int[1])[0]++; int nr = city.buildingId[idx(cellOf(dir < 2 ? (a0 + a1) / 2 : f - (dir == 2 ? .3f : -.3f)), cellOf(dir < 2 ? f - (dir == 0 ? .3f : -.3f) : (a0 + a1) / 2))]; String hn = nr < 0 ? "-" : String.valueOf(city.buildings.get(nr).name) + "/" + city.buildings.get(nr).kind; key += " " + hn; wo.merge(key, "x:" + Math.round(dir < 2 ? (a0 + a1) / 2 : f) + "," + Math.round(dir < 2 ? f : (a0 + a1) / 2) + " y" + Math.round(Math.max(y0, w[3]) * 10) / 10f + " " + Math.round(ba * 10) / 10f + "x" + Math.round(bh * 10) / 10f, (p1, p2) -> p1); zahl.computeIfAbsent("~" + key, t -> new int[1])[0]++; } } fach.computeIfAbsent(z * 4 + dir, t -> new java.util.ArrayList<>()).add(neu);
                }
            }
            if (d0) { statVerts -= detailVerts[i]; detailVerts[i] = 0; ch.blockcity.spass.Wiederholung.vergiss(detailModels[i]); detailModels[i].dispose(); detailModels[i] = null; details[i] = null; } if (b0) { statLive--; statVerts -= baseVerts[i]; baseVerts[i] = 0; ch.blockcity.spass.Wiederholung.vergiss(models[i]); models[i].dispose(); models[i] = null; instances[i] = null; if (farModels[i] != null) { ch.blockcity.spass.Wiederholung.vergiss(farModels[i]); farModels[i].dispose(); farModels[i] = null; fars[i] = null; } }
        }
        StringBuilder s = new StringBuilder("[EBENEN] " + summe + "\n"); zahl.entrySet().stream().sorted((x, y) -> y.getValue()[0] - x.getValue()[0]).limit(70).forEach(e -> s.append("[EBENEN] ").append(e.getValue()[0]).append(" ").append(e.getKey()).append(" ").append(e.getKey().startsWith("~") ? wo.get(e.getKey().substring(1)) : "").append("\n")); return s.toString();
    }
    private static String mat(float h) { for (String m : new String[]{"c", "base", "props", "zier", "glas", "win", "lamp", "wasser", "sea"}) if ((float) m.hashCode() == h) return m; return "?"; }
    /** In dieser Zelle hat sich etwas geändert: Das Stück mit den Kleinteilen baue ich sofort neu. */
    /** Masten gehören manchmal zum Kartenstück nebenan, darum baue ich an einem Rand beide neu. */
    public void neuBauenUm(int x, int z) { neuBauen(x, z); int c = z / CHUNK * CHUNKS + x / CHUNK; for (int k = 0; k < 8; k++) { int a = Math.max(0, Math.min(SIZE - 1, x + (k < 3 ? -2 : k < 5 ? 0 : 2))), b = Math.max(0, Math.min(SIZE - 1, z + (k == 0 || k == 3 || k == 5 ? -2 : k == 1 || k == 6 ? 0 : 2))), d = b / CHUNK * CHUNKS + a / CHUNK; if (d == c) continue; boolean schon = false; for (int j = 0; j < k; j++) schon |= um[j] == d; um[k] = d; if (!schon) neuBauen(a, b); } java.util.Arrays.fill(um, -1); }
    private final int[] um = new int[8];
    /** Laterne auf einem Hof oder Platz, gleich gebaut wie an der Strasse. */
    private interface Mast { void hier(float x, float z); }
    private void masten(int x0, int z0, Mast m) { for (float[] q : city.masten) { int x = cellOf(q[0]), z = cellOf(q[1]); if (x < x0 || z < z0 || x >= x0 + CHUNK || z >= z0 + CHUNK || city.umgefahren(x, z)) continue; hebe(q[0], q[1]); m.hier(q[0], q[1]); gerade(); } }
    public void neuBauen(int x, int z) { int i = z / CHUNK * CHUNKS + x / CHUNK; beenden(); if (details[i] == null) return; statVerts -= detailVerts[i]; ch.blockcity.spass.Wiederholung.vergiss(detailModels[i]); detailModels[i].dispose(); detailModels[i] = null; details[i] = null; buildDetail(x / CHUNK, z / CHUNK); }
    /** Ein Netz fasst höchstens 65535 Ecken. Wird es eng, beginne ich ein neues. */
    private void platz(int attr) { if (p.lastIndex() > 32800) p = mb.part("props", GL20.GL_TRIANGLES, attr, propMat); }
    // ------------------------------------------------------------------ helpers

    private final com.badlogic.gdx.math.Matrix4 schraeg = new com.badlogic.gdx.math.Matrix4();
    /** Alles in dieser Zelle kippe ich mit dem Hang, damit Hecken und Wege aufliegen. */
    private void hang(int x, int z) {
        ch.blockcity.city.Gelaende g = city.gelaende;
        if (g == null || g.flach(x, z)) return;
        float a = g.gx(x, z), b = g.gz(x, z);
        schraeg.idt();
        schraeg.val[com.badlogic.gdx.math.Matrix4.M10] = a;
        schraeg.val[com.badlogic.gdx.math.Matrix4.M12] = b;
        schraeg.val[com.badlogic.gdx.math.Matrix4.M13] = g.mitte(x, z) - a * cellCenter(x) - b * cellCenter(z);
        p.setVertexTransform(schraeg);
    }
    /** Bäume und Masten stehen senkrecht auf ihrer Stelle. */
    private void hebe(float x, float z) {
        float y = city.boden(x, z);
        if (y != 0) p.setVertexTransform(schraeg.setToTranslation(0, y, 0)); else gerade();
    }
    private void gerade() { p.setVertexTransform(null); }

    private final MeshPartBuilder.VertexInfo[] eck = {new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo()};
    private MeshPartBuilder.VertexInfo eck(int k, int i, int j, float y) {
        ch.blockcity.city.Gelaende g = city.gelaende;
        float nx = (g.ecke(i - 1, j) - g.ecke(i + 1, j)) / (2 * CELL), nz = (g.ecke(i, j - 1) - g.ecke(i, j + 1)) / (2 * CELL);
        float l = (float) Math.sqrt(nx * nx + nz * nz + 1);
        return eck[k].setPos(i * CELL, g.ecke(i, j) + y, j * CELL).setNor(nx / l, 1 / l, nz / l).setCol(null).setUV(null);
    }
    /** Je höher und steiler, desto mehr Fels, oben liegt Schnee. */
    private void bergfarbe(int x, int z, float n) {
        ch.blockcity.city.Gelaende g = city.gelaende;
        float h = g.mitte(x, z), st = g.steil(x, z), w = hash(x, z, 91);
        boolean wald = city.district[idx(x, z)] == D_FOREST;
        if (!wald) { if (st > .5f) c.lerp(.5f, .47f, .4f, 1, .5f); return; }
        float fels = Math.min(1, Math.max(0, (st - .5f) * 3.4f) + Math.max(0, (h - 58) / 40f) * (.4f + w * .6f));
        float grau = .43f + (w - .5f) * .1f;
        c.lerp(grau, grau * .98f, grau * .97f, 1, fels);
        // Grosse weiche Flecken statt Zelle für Zelle, sonst sieht die Schneegrenze wie ein Schachbrett aus
        float grenze = 86 + (bodenton(x + 40, z + 40) - .1f) * 90 + (st > .75f ? 12 : 0), schnee = Math.min(1, Math.max(0, (h - grenze) / 16 + .5f));
        if (schnee > 0) { float w2 = .93f + (w - .5f) * .03f - Math.min(.2f, st * .16f); c.lerp(w2, w2 + .03f, w2 + .08f, 1, schnee); }
    }

    static float hash(int a, int b, int s) {
        int h = a * 374761393 + b * 668265263 + s * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535f;
    }

    private float noise(int x, int z) { return hash(x, z, 1) * 0.04f * 6.38f; }

    /** Ruhiger Boden: wenig Unterschied von Zelle zu Zelle, dafür grosse weiche Flecken. */
    private float bodenton(int x, int z) {
        int gx = Math.floorDiv(x, 7), gz = Math.floorDiv(z, 7);
        float u = (x - gx * 7) / 7f, v = (z - gz * 7) / 7f;
        u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
        float weich = (hash(gx, gz, 9) * (1 - u) + hash(gx + 1, gz, 9) * u) * (1 - v) + (hash(gx, gz + 1, 9) * (1 - u) + hash(gx + 1, gz + 1, 9) * u) * v;
        return (x > 520 || z > 510 ? .047f : .127f) + (hash(x, z, 1) - .5f) * .05f + (weich - .5f) * .15f;
    }

    /** Unter Bäumen, Felsen und Zelten malt der Boden der Umgebung weiter. */
    private byte umgebung(int x, int z) {
        byte t = city.tile(x, z);
        for (int w = 1; w <= 5; w++) for (int k = 0; k < 4; k++) {
            byte q = city.tile(x + (k == 0 ? w : k == 1 ? -w : 0), z + (k == 2 ? w : k == 3 ? -w : 0));
            if (q == GRASS || q == PARK || q == BEACH) return q;
        }
        return t == BUILDING ? GRASS : t;
    }

    /** Naturbauten ohne Sockelplatte. */
    private boolean aufWiese(CityMap.Building b) {
        return b.name != null && (b.name.equals("Rock") || b.name.equals("Camping") || b.name.equals("Rebberg") || b.name.equals("Windrad"));
    }

    private boolean ort(int x, int z) { return city.fusswege != null && city.fusswege.dichte(x, z) > 0; }

    void col(float r, float g, float b) { p.setColor(r, g, b, 1); }
    @Override public void hauswand(float r, float g, float b) { p.setColor(r, g, b, .9f); }
    @Override public void farbe(float r, float g, float b) { p.setColor(r, g, b, 1); }
    @Override public void roh(float cx, float cy, float cz, float w, float h, float d) { BoxShapeBuilder.build(p, cx, cy, cz, w, h, d); }
    @Override public void huelle(float cx, float cy, float cz, float w, float h, float d) { boxNB(cx, cy, cz, w, h, d); }
    @Override public void stumpf(float u, float v, float a, float b, float y, float nx, float nz, float na, float nb, float ny) {
        p.rect(u-a,y,v+b,u+a,y,v+b,nx+na,ny,nz+nb,nx-na,ny,nz+nb,0,.4f,.92f);
        p.rect(u+a,y,v-b,u-a,y,v-b,nx-na,ny,nz-nb,nx+na,ny,nz-nb,0,.4f,-.92f);
        p.rect(u+a,y,v+b,u+a,y,v-b,nx+na,ny,nz-nb,nx+na,ny,nz+nb,.92f,.4f,0);
        p.rect(u-a,y,v-b,u-a,y,v+b,nx-na,ny,nz+nb,nx-na,ny,nz-nb,-.92f,.4f,0);
    }

    @Override public void rotor(float x,float y,float z,float dx,float dy) {
        for (int i=0;i<2;i++) {
            float a=i==0?0:12,b=i==0?12:14;
            col(1,i==0?.97f:.24f,i==0?.89f:.12f);
            for (int s=-1;s<=1;s+=2)
                p.rect(x+a*dx-s*dy,y+a*dy+s*dx,z,x+a*dx+s*dy,y+a*dy-s*dx,z,
                        x+b*dx+s*dy*.55f,y+b*dy-s*dx*.55f,z,x+b*dx-s*dy*.55f,y+b*dy+s*dx*.55f,z,0,0,s);
        }
    }

    /** Eingang des Hauses, das ich gerade baue. */
    private ch.blockcity.innen.Tuer tuer;
    private void haus(CityMap.Building b) {
        tuer = null;
        if (b == null || city.tueren == null) return;
        int nr = city.buildingId[idx(b.x0, b.z0)];
        if (nr >= 0) tuer = city.tueren.nachHaus[nr];
    }

    /** Quader. Bretter, Tore und Schaufenster vor der Haustür schneide ich auf, damit sie den Eingang nicht verdecken. */
    @Override public void box(float cx, float cy, float cz, float w, float h, float d) {
        ch.blockcity.innen.Tuer t = tuer;
        if (t != null) {
            // Sockel und Zwischenböden, die im Raum enden, spare ich dort aus
            float y1i = cy + h / 2, y0i = cy - h / 2;
            if (y1i > 0.04f && y0i < 3.4f && (y1i < 4.6f || y0i > 0.3f)) {
                float ax = Math.max(cx - w / 2, t.x0 + 0.12f), bx = Math.min(cx + w / 2, t.x1 - 0.12f), az = Math.max(cz - d / 2, t.z0 + 0.12f), bz = Math.min(cz + d / 2, t.z1 - 0.12f);
                if (bx - ax > 0.05f && bz - az > 0.05f) {
                    tuer = null;
                    float x0 = cx - w / 2, x1 = cx + w / 2, z0 = cz - d / 2, z1 = cz + d / 2;
                    if (y1i > 4.6f) teil(x0, x1, 4.6f, y1i, z0, z1);
                    float oben = Math.min(y1i, 4.6f);
                    tuer = t;
                    teil(x0, ax, y0i, oben, z0, z1); teil(bx, x1, y0i, oben, z0, z1);
                    teil(ax, bx, y0i, oben, z0, az); teil(ax, bx, y0i, oben, bz, z1);
                    return;
                }
            }
            if (ch.blockcity.city.Bauplan.vorDerTuer(t, this, cx, cy, cz, w, h, d)) return;
        }
        BoxShapeBuilder.build(p, cx, cy, cz, w, h, d);
    }
    private void teil(float x0, float x1, float y0, float y1, float z0, float z1) {
        if (x1 - x0 > 0.02f && y1 - y0 > 0.005f && z1 - z0 > 0.02f) box((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, x1 - x0, y1 - y0, z1 - z0);
    }

    /** Rahmen und geschlossenes Türblatt. Das Blatt ist nur von aussen sichtbar, innen steht der bewegliche Flügel. */
    private void haustuer(CityMap.Building b) {
        haus(b);
        ch.blockcity.innen.Tuer t = tuer;
        tuer = null;
        if (t == null) return;
        boolean x = t.tx != 0;
        float a = t.breite / 2, h = t.hoehe, vor = t.vor;
        float mx = t.x - t.nx * (vor / 2 - .01f), mz = t.z - t.nz * (vor / 2 - .01f);
        rgb(t.rahmen, 1);
        for (int s = -1; s <= 1; s += 2) box(mx + s * (a + .09f) * t.tx, h / 2 + .08f, mz + s * (a + .09f) * t.tz, x ? .18f : vor + .02f, h + .16f, x ? vor + .02f : .18f);
        box(mx, h + .09f, mz, x ? 2 * a : vor + .02f, .18f, x ? vor + .02f : 2 * a);
        if (t.ort != null) { // Leuchtstreifen über Ladentüren
            box(t.x - t.nx * (vor + .25f), h + .3f, t.z - t.nz * (vor + .25f), x ? 2 * a + .9f : .7f, .14f, x ? .7f : 2 * a + .9f);
        }
        blatt(t, -a, a, .02f, h, .1f, t.blatt, 1);
        if (t.breite > 1.7f) {
            blatt(t, -.05f, .05f, .02f, h, .11f, t.rahmen, .8f);
            for (int s = -1; s <= 1; s += 2) { blatt(t, s * (a - .05f) - .05f, s * (a - .05f) + .05f, .02f, h, .11f, t.rahmen, .8f); blatt(t, s * .16f - .03f, s * .16f + .03f, .95f, 1.3f, .13f, 0xe0c060, 1); }
            blatt(t, -a, a, .02f, .24f, .11f, t.rahmen, .8f); blatt(t, -a, a, h - .12f, h, .11f, t.rahmen, .8f);
        } else {
            blatt(t, -a * .7f, a * .7f, .25f, 1.05f, .11f, t.blatt, .8f); blatt(t, -a * .7f, a * .7f, 1.25f, 2.05f, .11f, t.blatt, .8f);
            blatt(t, a - .22f, a - .14f, .95f, 1.15f, .13f, 0xe0c060, 1);
        }
        float s0 = t.x - t.nx * .75f, s1 = t.z - t.nz * .75f;
        col(.55f, .55f, .57f); box(s0, .1f, s1, x ? 2 * a + .6f : 1.4f, .1f, x ? 1.4f : 2 * a + .6f); // Schwelle
    }
    private void rgb(int f, float k) { col((f >> 16 & 255) / 255f * k, (f >> 8 & 255) / 255f * k, (f & 255) / 255f * k); }
    private void blatt(ch.blockcity.innen.Tuer t, float u0, float u1, float y0, float y1, float vor, int f, float k) {
        rgb(f, k);
        int dir = t.nz > 0 ? 1 : t.nz < 0 ? 0 : t.nx > 0 ? 3 : 2;
        float fest = t.tx != 0 ? t.z - t.nz * vor : t.x - t.nx * vor;
        float p0 = t.tx != 0 ? t.x + u0 * t.tx : t.z + u0 * t.tz, p1 = t.tx != 0 ? t.x + u1 * t.tx : t.z + u1 * t.tz;
        vface(dir, fest, Math.min(p0, p1), Math.max(p0, p1), y0, y1);
    }

    void box(float cx, float cy, float cz, float w, float h, float d, float r, float g, float b) {
        p.setColor(r, g, b, 1);
        box(cx, cy, cz, w, h, d);
    }

    /** Senkrechte Flaeche. dir: 0=+z, 1=-z, 2=+x, 3=-x; fixed = Koordinate der Achse, a0..a1 entlang der anderen. */
    void vface(int dir, float fixed, float a0, float a1, float y0, float y1) {
        switch (dir) {
            case 0: p.rect(a0, y0, fixed, a1, y0, fixed, a1, y1, fixed, a0, y1, fixed, 0, 0, 1); break;
            case 1: p.rect(a1, y0, fixed, a0, y0, fixed, a0, y1, fixed, a1, y1, fixed, 0, 0, -1); break;
            case 2: p.rect(fixed, y0, a1, fixed, y0, a0, fixed, y1, a0, fixed, y1, a1, 1, 0, 0); break;
            default: p.rect(fixed, y0, a0, fixed, y0, a1, fixed, y1, a1, fixed, y1, a0, -1, 0, 0); break;
        }
    }

    @Override public void flat(float x0, float z0, float x1, float z1, float y) {
        p.rect(x0, y, z1, x1, y, z1, x1, y, z0, x0, y, z0, 0, 1, 0);
    }

    // ------------------------------------------------------------------ base: Boden

    private float tileY(byte t) {
        switch (t) {
            case SIDEWALK: return 0.12f;
            case HOF: case EINFAHRT: case PLAZA: return 0.05f;
            case WATER: return -0.6f;
            case BEACH: return 0.02f;
            case LOT: return 0.08f;
            case BUILDING: return 0.05f;
            default: return 0f;
        }
    }

    private void grassColor(int x, int z, float n) {
        switch (city.district[idx(x, z)]) {
            case D_ACKER: case D_RAPS: case D_MAIS: case D_KLEE: case D_BRACHE: c.set(ackerfarbe(city.district[idx(x,z)])); c.mul(1f-(x%2)*0.08f,1f-(x%2)*0.08f,1f,1f); break;
            case D_DESERT: c.set(0.84f + n, 0.7f + n, 0.46f, 1); break;
            case D_FOREST: c.set(0.19f + n, 0.4f + n * 1.5f, 0.2f, 1); break;
            case D_RESORT: c.set(0.38f + n, 0.7f + n, 0.3f, 1); break;
            default: c.set(0.35f + n, 0.58f + n, 0.3f, 1);
        }
    }

    /** Farbe einer Zelle für das Bild der Fernsicht. Alpha: 0 Wasser, 128 Land, 255 Strasse und Trottoir, dort leuchten nachts die Laternen. */
    int fernfarbe(int x, int z) {
        byte t = city.tiles[idx(x, z)]; if (t == WATER) return 0x266bb800; if (t == BRIDGE) return 0x4a4c52ff;
        if (t == TREE) { boolean w = city.district[idx(x, z)] == D_DESERT; if (w) c.set(.84f, .7f, .46f, 1); else c.set(.17f, .38f + noise(x, z) * .4f, .16f, 1); }
        else if (t == ROAD && (city.roads == null || x < 512 && z < 512 || !city.roads.schraegeNaehe(x, z, 0))) c.set(.27f, .28f, .31f, 1); else bodenfarbe(x, z);
        boolean hell = t == ROAD || t == SIDEWALK && x < 512 && z < 512 || t == PARKPLATZ || t == PLAZA; return (Color.rgba8888(c) & 0xffffff00) | (hell ? 255 : 128);
    }
    private float bodenY;
    private void ground(int x, int z) {
        byte t = city.tiles[idx(x, z)];
        if (t == WATER || t == BRIDGE) return; // Wasserflaeche je Chunk, Bruecke aus Band-Mesh
        float n = bodenton(x, z); t = bodenfarbe(x, z); float y = bodenY;
        boden(x, z, t, y, n);
    }
    /** Setzt c auf die Bodenfarbe und bodenY auf die Höhe der Zelle, zurück kommt die Art, wie ich sie zeichne. */
    private byte bodenfarbe(int x, int z) {
        byte t = city.tiles[idx(x, z)];
        float n = bodenton(x, z);
        int bau = t == BUILDING ? city.buildingId[idx(x, z)] : -1;
        if (t == TREE || bau >= 0 && aufWiese(city.buildings.get(bau))) t = umgebung(x, z);
        boolean flach = t == SIDEWALK && city.roads != null && city.roads.schraegeNaehe(x, z, 2.1f);
        float y = flach ? 0 : tileY(t);
        if (t == SIDEWALK && !ort(x, z) && (flach || x >= 512 || z >= 512)) { t = city.district[idx(x, z)] == D_FOREST || city.district[idx(x, z)] == D_DESERT ? GRASS : PARK; y = 0; }
        else if (t == ROAD && (x >= 512 || z >= 512) && ort(x, z)) t = SIDEWALK; // Trottoir reicht bis an die schmale Fahrbahn
        switch (t) {
            case SIDEWALK: c.set(0.62f + n, 0.62f + n, 0.6f + n, 1); break;
            case EINFAHRT: c.set(.42f,.42f,.43f,1); break;
            case HOF: { float q = (x + z & 1) == 0 ? .02f : -.02f; c.set(.56f + n + q, .53f + n + q, .48f + n + q, 1); break; } // Pflaster statt dunkler Asphalt
            case PLAZA: { float q = ort(x, z) ? ((x + z & 1) == 0 ? .025f : -.025f) : 0; c.set(0.66f + n + q, 0.6f + n + q, 0.5f + n + q, 1); break; }
            case PARK: c.set(0.3f + n, 0.6f + n, 0.25f, 1); if (city.district[idx(x, z)] == D_FOREST) c.set(0.28f + n, 0.52f + n, 0.2f, 1); break;
            case BADESTRAND: case BEACH: c.set(0.93f + n, 0.85f + n, 0.6f, 1); break;
            case FELDWEG: case SCHLEPPER: c.set(0xc9ac7cff); break;
            case HECKE: c.set(0x607e35ff); break;
            case AUSSICHT: c.set(0xb8946bff); break;
            case WERKHOF: case GLEIS: c.set(.47f+n,.45f+n,.43f+n,1); break;
            case VORFELD: c.set(.38f+n,.41f+n,.45f+n,1); break;
            case PARKPLATZ: case ROLLWEG: c.set(.29f+n,.31f+n,.35f+n,1); break;
            case RUNWAY: c.set(0.14f + n * .7f, 0.15f + n * .7f, 0.17f + n * .7f, 1); break;
            case LOT: c.set(0.45f + n, 0.55f + n, 0.38f, 1); break;
            case BUILDING: c.set(0.4f, 0.4f, 0.4f, 1); break;
            default: grassColor(x, z, n); // GRASS und ROAD (Asphalt kommt aus den Band-Meshes)
        }
        bodenY = y; if (city.gelaende != null && !city.gelaende.flach(x, z) && t != ROAD && t != FELDWEG) bergfarbe(x, z, n); return t;
    }
    private void boden(int x, int z, byte t, float y, float n) {
        float wx = x * CELL, wz = z * CELL;
        if (city.gelaende != null && !city.gelaende.flach(x, z)) {
            p.setColor(c);
            p.rect(eck(0, x, z + 1, y), eck(1, x + 1, z + 1, y), eck(2, x + 1, z, y), eck(3, x, z, y));
            return;
        }
        p.setColor(c);
        p.rect(wx, y, wz + CELL, wx + CELL, y, wz + CELL, wx + CELL, y, wz, wx, y, wz, 0, 1, 0);
        if (y>0) {
            if (t==SIDEWALK) p.setColor(.8f,.8f,.78f,1); else p.setColor(c.r*.94f,c.g*.94f,c.b*.94f,1); // eine dunkle Kante würde in der Ferne flimmern
            for (int seite=0;seite<4;seite++) {
                int dx=seite<2?0:seite==2?1:-1, dz=seite>=2?0:seite==0?1:-1;
                byte neben=city.tile(x+dx,z+dz);
                float tief=neben==SIDEWALK && city.roads!=null && ((x+dx>=512 || z+dz>=512) && !ort(x+dx,z+dz) || city.roads.schraegeNaehe(x+dx,z+dz,2.1f)) ? 0 : tileY(neben);
                if (neben==WATER || tief>=y) continue;
                float a=seite<2?wx:wz;
                vface(seite,(seite<2?wz:wx)+((seite&1)==0?CELL:0),a,a+CELL,tief,y);
            }
        }
        p.setColor(0.42f, 0.4f, 0.38f, 1); // Uferkante
        if (city.tile(x, z + 1) == WATER) vface(0, wz + CELL, wx, wx + CELL, -0.6f, y);
        if (city.tile(x, z - 1) == WATER) vface(1, wz, wx, wx + CELL, -0.6f, y);
        if (city.tile(x + 1, z) == WATER) vface(2, wx + CELL, wz, wz + CELL, -0.6f, y);
        if (city.tile(x - 1, z) == WATER) vface(3, wx, wz, wz + CELL, -0.6f, y);
    }

    /** Voller Baum (Detail-Modell, nur in der Naehe). */
    @Override public void baum(int x, int z) {
        float wx = x * CELL, wz = z * CELL, n = noise(x, z);
        float cx = wx + CELL / 2 + Mobiliar.baumX(city, x, z), cz = wz + CELL / 2 + Mobiliar.baumZ(city, x, z);
        hebe(cx, cz);
        float v = hash(x, z, 5);
        byte d = city.district[idx(x, z)];
        if (d == D_DESERT) { cactus(cx, cz, v); return; }
        if (d == D_RESORT || d == D_BEACH) { strasse.palm(cx, cz, v); return; }
        p.setColor(0.4f, 0.27f, 0.15f, 1);
        boxNB(cx, 1.5f, cz, 0.6f, 3f, 0.6f);
        if (d == D_FOREST) { // Tanne aus Stufen
            p.setColor(0.1f + n, 0.33f + n * 2, 0.15f, 1);
            BoxShapeBuilder.build(p, cx, 3.0f, cz, 3.6f + v, 1.6f, 3.6f + v);
            BoxShapeBuilder.build(p, cx, 4.6f, cz, 2.6f, 1.6f, 2.6f);
            BoxShapeBuilder.build(p, cx, 6.2f, cz, 1.5f, 1.6f, 1.5f);
            BoxShapeBuilder.build(p, cx, 7.5f, cz, 0.7f, 1.2f, 0.7f);
            return;
        }
        boolean blust = v > .84f, gold = v < .1f; // jeder sechste Baum blüht, ein paar sind golden
        if (blust) p.setColor(.93f, .62f + n, .74f, 1); else if (gold) p.setColor(.86f, .62f + n, .2f, 1); else p.setColor(0.18f + n, 0.45f + n * 2, 0.15f, 1);
        BoxShapeBuilder.build(p, cx, 4.2f, cz, 3.2f + v, 2.8f, 3.2f + v);
        if (blust) p.setColor(.98f, .76f + n, .84f, 1); else if (gold) p.setColor(.93f, .72f + n, .28f, 1); else p.setColor(0.22f + n, 0.52f + n * 2, 0.17f, 1);
        BoxShapeBuilder.build(p, cx, 6.0f, cz, 2.0f, 1.6f, 2.0f);
    }

    /** Einfacher Fern-Baum: 1-2 Boxen ohne Unterseite (wenige Vertices fuer dichte Waelder). */
    private void treeFar(int x, int z) {
        float wx = x * CELL, wz = z * CELL, n = noise(x, z);
        float cx = wx + CELL / 2 + Mobiliar.baumX(city, x, z), cz = wz + CELL / 2 + Mobiliar.baumZ(city, x, z);
        hebe(cx, cz);
        float v = hash(x, z, 5);
        byte d = city.district[idx(x, z)];
        if (d == D_DESERT) { p.setColor(0.25f, 0.55f + v * 0.1f, 0.25f, 1); boxNB(cx, 1.8f, cz, 0.9f, 3.6f, 0.9f); return; }
        if (d == D_RESORT || d == D_BEACH) {
            float px = cx, pz = cz;
            p.setColor(0.5f, 0.38f, 0.22f, 1); boxNB(px, 3.4f, pz, 0.55f, 6.8f, 0.55f);
            p.setColor(0.2f, 0.55f, 0.2f, 1); boxNB(px, 7.2f, pz, 5.2f, 0.4f, 5.2f);
            return;
        }
        if (d == D_FOREST) {
            p.setColor(0.1f + n, 0.33f + n * 2, 0.15f, 1);
            boxNB(cx, 3.0f, cz, 3.6f + v, 1.6f, 3.6f + v);
            boxNB(cx, 5.9f, cz, 2.0f, 4.2f, 2.0f);
            return;
        }
        p.setColor(0.4f, 0.27f, 0.15f, 1);
        boxNB(cx, 1.5f, cz, 0.6f, 3f, 0.6f);
        p.setColor(0.2f + n, 0.48f + n * 2, 0.16f, 1);
        boxNB(cx, 4.4f, cz, 3.0f + v, 3.2f, 3.0f + v);
    }

    /** Baut das Fern-Baum-Modell eines Chunks (nur wenn er Baumzellen hat). */
    private void buildFar(int chX, int chZ) {
        int i = chZ * CHUNKS + chX;
        int x0 = chX * CHUNK, z0 = chZ * CHUNK;
        boolean any = false;
        for (int z = z0; z < z0 + CHUNK && !any; z++)
            for (int x = x0; x < x0 + CHUNK; x++) if (city.tiles[idx(x, z)] == TREE) { any = true; break; }
        if (!any) return;
        mb.begin();
        p = mb.part("far", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, propMat);
        for (int z = z0; z < z0 + CHUNK; z++)
            for (int x = x0; x < x0 + CHUNK; x++) if (city.tiles[idx(x, z)] == TREE) { treeFar(x, z); gerade(); }
        farModels[i] = mb.end();
        fars[i] = new ModelInstance(farModels[i]);
        teilen(fars[i]);
        int vv = vertsOf(farModels[i]);
        baseVerts[i] += vv; statVerts += vv;
    }

    /** Box ohne Unterseite (4 Seiten + Deckel = 20 statt 24 Vertices). */
    private void boxNB(float cx, float cy, float cz, float w, float h, float d) {
        float x0 = cx - w / 2, x1 = cx + w / 2, y0 = cy - h / 2, y1 = cy + h / 2, z0 = cz - d / 2, z1 = cz + d / 2;
        p.rect(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0);
        p.rect(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1);
        p.rect(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1);
        p.rect(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0);
        p.rect(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0);
    }

    private void cactus(float cx, float cz, float v) {
        p.setColor(0.25f, 0.55f + v * 0.1f, 0.25f, 1);
        BoxShapeBuilder.build(p, cx, 1.8f, cz, 0.9f, 3.6f, 0.9f);
        BoxShapeBuilder.build(p, cx + 0.8f, 2.4f, cz, 0.7f, 0.5f, 0.5f);
        BoxShapeBuilder.build(p, cx + 1.05f, 3.0f, cz, 0.45f, 1.5f, 0.45f);
        if (v > 0.4f) {
            BoxShapeBuilder.build(p, cx - 0.8f, 1.9f, cz, 0.7f, 0.5f, 0.5f);
            BoxShapeBuilder.build(p, cx - 1.05f, 2.5f, cz, 0.45f, 1.2f, 0.45f);
        }
    }

    // ------------------------------------------------------------------ Strassenbaender (Graph)

    private static final float RY = 0.06f;
    private float rtx, rtz;
    private final float[] tang = new float[2];

    /** Tangente am Punkt j der Kante e (gemittelt). */
    private void ptTangent(RoadNetwork n, int e, int j) {
        ch.blockcity.city.Gelaender.tangente(n, e, j, tang);
        rtx = tang[0]; rtz = tang[1];
    }

    private void quadXZ(float ax, float az, float bx, float bz, float cx, float cz, float dx, float dz, float y) {
        float cr = (bx - ax) * (cz - az) - (bz - az) * (cx - ax);
        float a = y + city.boden(ax, az), b = y + city.boden(bx, bz), c = y + city.boden(cx, cz), d = y + city.boden(dx, dz);
        if (cr > 0) p.rect(ax, a, az, dx, d, dz, cx, c, cz, bx, b, bz, 0, 1, 0);
        else p.rect(ax, a, az, bx, b, bz, cx, c, cz, dx, d, dz, 0, 1, 0);
    }

    /** Senkrechte Flaeche von A nach B, beidseitig sichtbar. */
    private void vquad(float ax, float az, float bx, float bz, float y0, float y1) {
        float rx = bx - ax, rz = bz - az, l = (float) Math.sqrt(rx * rx + rz * rz);
        if (l < 1e-5f) return;
        float nx = -rz / l, nz = rx / l;
        float a = city.boden(ax, az), b = city.boden(bx, bz);
        p.rect(ax, y0 + a, az, bx, y0 + b, bz, bx, y1 + b, bz, ax, y1 + a, az, nx, 0, nz);
        p.rect(bx, y0 + b, bz, ax, y0 + a, az, ax, y1 + a, az, bx, y1 + b, bz, -nx, 0, -nz);
    }

    /** Wanderwege auf die Berge, in schmalen Stücken, damit sie auf dem Hang aufliegen. */
    private void gipfelwege(float x0, float z0, float x1, float z1) {
        for (float[] l : city.gelaende.linien) for (int i = 2; i + 5 < l.length; i += 2) {
            float ax = l[i], az = l[i + 1], bx = l[i + 2], bz = l[i + 3];
            if (ax < x0 || az < z0 || ax >= x1 || az >= z1) continue;
            float ux = bx - l[i - 2], uz = bz - l[i - 1], vx = l[i + 4] - ax, vz = l[i + 5] - az;
            float lu = (float) Math.hypot(ux, uz) + 1e-4f, lv = (float) Math.hypot(vx, vz) + 1e-4f;
            for (int k = -2; k < 2; k++) {
                float a = k * 1.05f, b = a + 1.05f, f = (k == -2 || k == 1 ? .86f : 1) * (.96f + hash(i, k, 3) * .08f);
                p.setColor(.72f * f, .6f * f, .43f * f, 1);
                quadXZ(ax - uz / lu * a, az + ux / lu * a, bx - vz / lv * a, bz + vx / lv * a, bx - vz / lv * b, bz + vx / lv * b, ax - uz / lu * b, az + ux / lu * b, .07f);
            }
        }
    }

    private void roadRibbons(int x0, int z0) {
        RoadNetwork n = city.roads;
        int cnt = n.segmentsInCells(x0, z0, x0 + CHUNK, z0 + CHUNK, segBuf);
        for (int k = 0; k < cnt; k++) {
            int i = segBuf[k];
            int e = n.edgeOfSegment(i);
            int p0 = n.ePt0[e];
            float hw = n.eWidth[e] * 0.5f;
            boolean bridge = ch.blockcity.city.Gelaender.bruecke(city, e, i);
            boolean grid = n.eGrid[e];
            ptTangent(n, e, i);
            float t0x = rtx, t0z = rtz;
            ptTangent(n, e, i + 1);
            float t1x = rtx, t1z = rtz;
            float ax = n.ptX[i], az = n.ptZ[i], bx = n.ptX[i + 1], bz = n.ptZ[i + 1];
            // links = (-tz, tx)
            float l0x = ax - t0z * hw, l0z = az + t0x * hw, r0x = ax + t0z * hw, r0z = az - t0x * hw;
            float l1x = bx - t1z * hw, l1z = bz + t1x * hw, r1x = bx + t1z * hw, r1z = bz - t1x * hw;
            float g = 0.23f; // ein Ton, damit sich kreuzende Bänder nicht flimmern
            if (bridge) g = 0.3f;
            p.setColor(g, g, g + 0.02f, 1);
            if (!bridge && !grid) {
                rand(n, e, i, hw, 1, ax, az, t0x, t0z, bx, bz, t1x, t1z);
                rand(n, e, i, hw, -1, ax, az, t0x, t0z, bx, bz, t1x, t1z);
                p.setColor(g,g,g+.02f,1);
            }
            boolean holz=bridge && ax>675*CELL && ax<728*CELL && az>319*CELL && az<363*CELL;
            if (holz) p.setColor(.52f,.32f,.17f,1);
            quadXZ(l0x, l0z, l1x, l1z, r1x, r1z, r0x, r0z, RY);
            if (bridge) {
                p.setColor(0.58f, 0.58f, 0.6f, 1);
                if (holz) p.setColor(.45f,.25f,.12f,1);
                vquad(l0x, l0z, l1x, l1z, -0.55f, RY);
                vquad(r1x, r1z, r0x, r0z, -0.55f, RY);
                p.setColor(0.78f, 0.78f, 0.8f, 1);
                if (holz) p.setColor(.45f,.25f,.12f,1);
                boolean links = city.gelaender().da(i, 1), rechts = city.gelaender().da(i, -1);
                if (links) vquad(l0x, l0z, l1x, l1z, RY, 1.0f); // Geländer genau auf der Kante, sonst blitzt Wasser durch
                if (rechts) vquad(r1x, r1z, r0x, r0z, RY, 1.0f);
                p.setColor(0.4f, 0.4f, 0.42f, 1);
                if (holz) p.setColor(.45f,.25f,.12f,1);
                float ox = -t0z * 0.1f, oz = t0x * 0.1f;
                if (links) quadXZ(l0x + ox, l0z + oz, l1x + ox, l1z + oz, l1x - ox, l1z - oz, l0x - ox, l0z - oz, 1.0f);
                if (rechts) quadXZ(r0x + ox, r0z + oz, r1x + ox, r1z + oz, r1x - ox, r1z - oz, r0x - ox, r0z - oz, 1.0f);
                if (((i - p0) & 7) == 0) { // Stuetze
                    p.setColor(0.55f, 0.55f, 0.57f, 1);
                    BoxShapeBuilder.build(p, ax, -0.3f, az, hw * 2f - 1.5f, 0.5f, 1.6f);
                }
            }
            float s0 = n.ptS[i] - n.ptS[p0], s1 = n.ptS[i + 1] - n.ptS[p0], len = n.eLen[e];
            boolean nearA = s0 < 6f && n.degree(n.eFrom[e]) >= 3, nearB = s1 > len - 6f && n.degree(n.eTo[e]) >= 3;
            if (!grid || bridge) {
                if (!nearA && !nearB) {
                    p.setColor(0.92f, 0.92f, 0.9f, 1);
                    float e0 = hw - 0.55f, w = 0.09f;
                    for (int sd = -1; sd <= 1; sd += 2) {
                        float o1 = (e0 - w) * sd, o2 = (e0 + w) * sd;
                        if (n.andereFahrbahn(e, ax - t0z * o1, az + t0x * o1, .2f) || n.andereFahrbahn(e, bx - t1z * o1, bz + t1x * o1, .2f)) continue;
                        quadXZ(ax - t0z * o1, az + t0x * o1, bx - t1z * o1, bz + t1x * o1, bx - t1z * o2, bz + t1x * o2, ax - t0z * o2, az + t0x * o2, RY + 0.012f);
                    }
                }
            }
            if (((i - p0) & 3) < 2 && s0 > 6f && s1 < len - 6f && !n.andereFahrbahn(e, (ax + bx) / 2, (az + bz) / 2, 1.2f)) {
                p.setColor(0.95f, 0.95f, 0.9f, 1); // Mittellinien sind überall weiss, in der Stadt und auf dem Land
                float w = 0.11f;
                quadXZ(ax - t0z * w, az + t0x * w, bx - t1z * w, bz + t1x * w, bx + t1z * w, bz - t1x * w, ax + t0z * w, az - t0x * w, RY + 0.02f);
            }
        }
        // Knotenflecken an Kurven-Kreuzungen
        for (int nd = 0; nd < n.nodeCount; nd++) {
            float x = n.nx[nd], z = n.nz[nd];
            if (x < x0 * CELL || x >= (x0 + CHUNK) * CELL || z < z0 * CELL || z >= (z0 + CHUNK) * CELL) continue;
            if (n.scharf(nd)) { ecke(n, nd); continue; }
            if (n.degree(nd) == 1) { if (city.tileAt(x, z + 12) != PARKPLATZ) achteck(x, z, 7.5f); continue; } // Wendeplatte
            if (n.degree(nd) < 3) continue;
            boolean allGrid = true; float hw = 4f;
            for (int q = 0; q < n.degree(nd); q++) { int e = n.edgeAt(nd, q); if (!n.eGrid[e]) allGrid = false; hw = Math.max(hw, n.eWidth[e] * 0.5f); }
            if (allGrid) continue;
            achteck(x, z, hw);
        }
    }

    /** Strassenrand neben einem schrägen Band: im Ort ein Trottoir mit Randstein, auf dem Land ein Kiesstreifen. */
    private void rand(RoadNetwork n, int e, int i, float hw, int sd, float ax, float az, float t0x, float t0z, float bx, float bz, float t1x, float t1z) {
        boolean ort = (ax >= 512 * CELL || az >= 512 * CELL) && ort(cellOf(ax), cellOf(az));
        if (ort && n.achsig(i)) return;
        float in = hw * sd, aus = (hw + (ort ? 2.1f : .9f)) * sd, y = ort ? .12f : .024f;
        float ix = ax - t0z * in, iz = az + t0x * in, jx = bx - t1z * in, jz = bz + t1x * in;
        float ox = ax - t0z * aus, oz = az + t0x * aus, qx = bx - t1z * aus, qz = bz + t1x * aus;
        byte neben = city.tileAt((ox + qx) / 2, (oz + qz) / 2);
        if (!ort && (neben == PARKPLATZ || neben == VORFELD || neben == WERKHOF || neben == PLAZA || neben == ROLLWEG || neben == HOF || neben == EINFAHRT || neben == BUILDING)) return;
        if (n.andereFahrbahn(e, ox, oz, .1f) || n.andereFahrbahn(e, qx, qz, .1f) || n.andereFahrbahn(e, ix, iz, .1f) || n.andereFahrbahn(e, jx, jz, .1f)) return;
        if (ort) { float f = .7f + ((i & 1) == 0 ? .02f : -.02f); p.setColor(f, f, f - .02f, 1); } else p.setColor(.45f, .42f, .34f, 1);
        if (n.strecke(e) && e < n.streckeBis - 1) { y = .07f; if (i % 2 == 0) p.setColor(.86f, .16f, .12f, 1); else p.setColor(.95f, .95f, .93f, 1); } // Randsteine der Rennstrecke
        quadXZ(ix, iz, jx, jz, qx, qz, ox, oz, y);
        if (!ort) return;
        p.setColor(.8f, .8f, .78f, 1);
        vquad(ix, iz, jx, jz, 0, y);
        vquad(ox, oz, qx, qz, 0, y);
    }

    /** Asphalt in der Ecke, wo zwei Strassen ohne Bogen aufeinandertreffen. */
    private void ecke(RoadNetwork n, int nd) {
        int e = n.edgeAt(nd, 0), f = n.edgeAt(nd, 1);
        float hw = Math.min(n.eWidth[e], n.eWidth[f]) * .5f, x = n.nx[nd], z = n.nz[nd];
        int pe = n.eFrom[e] == nd ? n.ePt0[e] : n.ePt0[e] + n.ePtN[e] - 2;
        p.setColor(.23f, .23f, .25f, 1);
        if (n.achsig(pe)) { flat(x - hw, z - hw, x + hw, z + hw, RY); return; }
        achteck(x, z, hw);
    }

    private void achteck(float x, float z, float r) {
        p.setColor(.23f, .23f, .25f, 1);
        float d = r * .383f, g = r * .924f;
        quadXZ(x - d, z - g, x + d, z - g, x + g, z - d, x - g, z - d, RY);
        quadXZ(x - g, z - d, x + g, z - d, x + g, z + d, x - g, z + d, RY);
        quadXZ(x - g, z + d, x + g, z + d, x + d, z + g, x - d, z + g, RY);
    }

    private final float[] mob = new float[4];

    /** Zebrastreifen an Rasterkreuzungen und Lampenmasten an Kurvenstrassen (Detail-Pass, Props-Material). */
    private void roadProps(int x0, int z0) {
        RoadNetwork n = city.roads;
        int cnt = n.segmentsInCells(x0, z0, x0 + CHUNK, z0 + CHUNK, segBuf);
        for (int k = 0; k < cnt; k++) {
            int i = segBuf[k];
            if (n.ptX[i]>663*CELL && n.ptX[i]<682*CELL && Math.abs(n.ptZ[i]-cellCenter(325))<6) continue;
            int e = n.edgeOfSegment(i);
            int p0 = n.ePt0[e];
            float len = n.eLen[e];
            float s0 = n.ptS[i] - n.ptS[p0], s1 = n.ptS[i + 1] - n.ptS[p0];
            float hw = n.eWidth[e] * 0.5f;
            if (n.eGrid[e]) {
                for (int end = 0; end < 2; end++) {
                    float sc = end == 0 ? ch.blockcity.city.Fusswege.ABSTAND : len - ch.blockcity.city.Fusswege.ABSTAND;
                    if (sc < s0 || sc >= s1) continue;
                    int node = end == 0 ? n.eFrom[e] : n.eTo[e];
                    if (n.degree(node) < 3) continue;
                    ptTangent(n, e, i);
                    float f = (sc - s0) / Math.max(1e-3f, s1 - s0);
                    float cx = n.ptX[i] + (n.ptX[i + 1] - n.ptX[i]) * f, cz = n.ptZ[i] + (n.ptZ[i + 1] - n.ptZ[i]) * f;
                    p.setColor(0.9f, 0.9f, 0.9f, 1);
                    if (n.andereFahrbahn(e, cx, cz, 0)) continue;
                    for (int q = 0; q < 7; q++) {
                        float o = -3.3f + q * 1.1f;
                        float px = cx - rtz * o, pz = cz + rtx * o;
                        float ux = rtx * 1.3f, uz = rtz * 1.3f, vx = -rtz * 0.27f, vz = rtx * 0.27f;
                        quadXZ(px - ux - vx, pz - uz - vz, px + ux - vx, pz + uz - vz, px + ux + vx, pz + uz + vz, px - ux + vx, pz - uz + vz, 0.075f);
                    }
                }
            } else if (ch.blockcity.city.Strassenbild.laterne(city, i, tang)) {
                float px = tang[0], pz = tang[1];
                hebe(px, pz);
                ch.blockcity.city.Moebel.baue((q, bx, by, bz, bw, bh, bd) -> box(px + bx, by, pz + bz, bw, bh, bd, (q >> 16 & 255) / 255f, (q >> 8 & 255) / 255f, (q & 255) / 255f), Mobiliar.LATERNE, 0);
                gerade();
            }
        }
    }

    private void roadLamps(int x0, int z0) {
        RoadNetwork n = city.roads;
        int cnt = n.segmentsInCells(x0, z0, x0 + CHUNK, z0 + CHUNK, segBuf);
        for (int k = 0; k < cnt; k++) {
            int i = segBuf[k];
            if (!ch.blockcity.city.Strassenbild.laterne(city, i, tang)) continue;
            float px = tang[0], pz = tang[1];
            p.setColor(1f, 0.95f, 0.75f, 1);
            hebe(px, pz);
            box(px, 6.33f, pz, 0.7f, 0.26f, 0.7f);
            gerade();
        }
    }

    // ------------------------------------------------------------------ base: Gebaeude-Koerper

    private static final int SIGN_NONE = 0;


    /** Satteldach mit schrägen Flächen. laengs: Der First läuft in X-Richtung. */
    @Override public void giebel(float cx, float y, float cz, float w, float h, float d, boolean laengs) {
        float x0 = cx - w / 2, x1 = cx + w / 2, z0 = cz - d / 2, z1 = cz + d / 2, o = y + h;
        float l = (float) Math.sqrt(h * h + (laengs ? d * d : w * w) / 4), ny = (laengs ? d : w) / 2 / l, nh = h / l;
        if (laengs) {
            p.rect(x0, y, z1, x1, y, z1, x1, o, cz, x0, o, cz, 0, ny, nh);
            p.rect(x1, y, z0, x0, y, z0, x0, o, cz, x1, o, cz, 0, ny, -nh);
            p.rect(x1, y, z1, x1, y, z0, x1, o, cz, x1, o, cz, 1, 0, 0);
            p.rect(x0, y, z0, x0, y, z1, x0, o, cz, x0, o, cz, -1, 0, 0);
        } else {
            p.rect(x1, y, z1, x1, y, z0, cx, o, z0, cx, o, z1, nh, ny, 0);
            p.rect(x0, y, z0, x0, y, z1, cx, o, z1, cx, o, z0, -nh, ny, 0);
            p.rect(x0, y, z1, x1, y, z1, cx, o, z1, cx, o, z1, 0, 0, 1);
            p.rect(x1, y, z0, x0, y, z0, cx, o, z0, cx, o, z0, 0, 0, -1);
        }
        p.rect(x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, 0, -1, 0);
    }

    /** Stufenplan: {inset, y0, y1}. Wolkenkratzer bekommen Rücksprünge; Obergeschoss bleibt gross genug fuer Heli-Pads. */
    private float[][] tiers(CityMap.Building bd, float w, float d) {
        return ch.blockcity.innen.Stockwerke.stufen(bd);
    }


    // ------------------------------------------------------------------ detail: Boden-Props


    // ------------------------------------------------------------------ Belebung: Brunnen, Bushaltestellen, Kioske, Werbetafeln

    private static final float[] out4 = new float[4];

    /** Sitzbank auf dem Trottoir in Zelle (x,z)? out = {sitzX, sitzZ, blickYaw}. Gleiche Regeln wie beim Zeichnen. */
    public static boolean sidewalkBenchSeat(CityMap city, int x, int z, float[] out) {
        if (Mobiliar.art(city, x, z, out4) != Mobiliar.BANK) return false;
        out[0] = out4[0]; out[1] = out4[1]; out[2] = (float) Math.atan2(out4[2], out4[3]);
        return true;
    }

    /** Bushaltestelle in Zelle (x,z)? out = {stehX, stehZ, blickYaw zur Strasse}. Gleiche Regeln wie Strassenbild.extra(). */
    public static boolean busStopSpot(CityMap city, int x, int z, float[] out) {
        if (Mobiliar.art(city, x, z, out4) != Mobiliar.HALTESTELLE) return false;
        float zc = out4[1];
        out[0] = x * CELL + 3.2f + hash(x, z, 74) * 1.6f; out[1] = zc + out4[3] * .8f; out[2] = out4[3] < 0 ? (float) Math.PI : 0f;
        return true;
    }

    // ------------------------------------------------------------------ detail: Gebaeude-Props

    private void buildingProps(CityMap.Building bd) {
        if (inseln.eigen(bd)) { return; }
        String nm = bd.name;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        if (nm != null && (nm.equals("Stadion") || nm.equals("Fernsehturm") || nm.equals("Crane") || nm.equals("Ship") || nm.equals("Container") || nm.equals("Rock"))) {
            if (nm.equals("Stadion")) for (int dir = 0; dir < 4; dir++) { // Eingänge, Fensterreihe und Vereinsfarbe an der Aussenwand
                float f = dir == 0 ? cz + d / 2 + .06f : dir == 1 ? cz - d / 2 - .06f : dir == 2 ? cx + w / 2 + .06f : cx - w / 2 - .06f;
                float a = dir < 2 ? cx : cz, b = (dir < 2 ? w : d) / 2;
                rgb(0xb8323a, 1); vface(dir, f, a - b, a + b, 12.4f, 14.2f);
                for (int k = -2; k <= 2; k++) {
                    float m = a + k * b * .38f;
                    rgb(0x27323f, 1); vface(dir, f, m - 1.9f, m + 1.9f, .05f, 4.4f);
                    rgb(0x3a5270, 1); vface(dir, f, m - 2.3f, m + 2.3f, 6.4f, 10.6f);
                }
            }
            return;
        }
        float h = bd.height;
        float[][] tiers = tiers(bd, w, d);
        float[] top = tiers[tiers.length - 1];
        float tw = w - 2 * top[0], td = d - 2 * top[0];
        if ("Silo".equals(nm)) return;
        if (ch.blockcity.city.Bauplan.altstadt(bd) || bd.kind==D_FOREST && bd.x0>520) {
            float v=bd.z0*CELL;
            box(cx,1.45f,v-.13f,2.6f,2.9f,.26f,.29f,.18f,.13f);
            for (int seite=-1;seite<=1;seite+=2) {
                float x=cx+seite*w*.27f;
                box(x,1.65f,v-.11f,w*.29f,2.45f,.22f,.12f,.33f,.43f);
                box(x,1.65f,v-.25f,.16f,2.45f,.18f,.94f,.84f,.64f);
                for (int k=-1;k<=1;k+=2) box(x+k*w*.145f,1.65f,v-.22f,.16f,2.6f,.3f,.94f,.84f,.64f);
                box(x,.4f,v-.28f,w*.3f,.2f,.5f,.94f,.84f,.64f); box(x,2.92f,v-.22f,w*.3f,.14f,.3f,.94f,.84f,.64f);
                box(x,3.3f,v-.94f,w*.32f,.34f,1.9f,.14f,.42f,.42f);
                for (float y=6.15f;y<h-2;y+=6) {
                    box(x,y,v-.84f,5.6f,.28f,1.7f,.9f,.82f,.7f);
                    box(x,y+.66f,v-1.62f,5.6f,1,.18f,.32f,.22f,.18f);
                    box(x,y+1.2f,v-1.63f,4,.26f,.35f,.29f,.51f,.2f);
                }
            }
            if (bd.sign!=0) {
                Color.rgba8888ToColor(c,bd.sign);
                box(cx,4,v-.2f,3.8f,1.3f,.4f,c.r,c.g,c.b);
            }
            return;
        }
        if (bd.z0>510 && w>=48 && (bd.kind==D_INDUSTRIAL || bd.kind==D_AIRPORT)) {
            for (int i=-1;i<=1;i++) {
                float tx=cx+i*w*.26f;
                box(tx,3.4f,bd.z1*CELL+.15f,10,6.8f,.3f,.29f,.39f,.48f);
                box(tx,7.1f,bd.z1*CELL+1.4f,11,.44f,3,.9f,.51f,.12f);
                box(tx,4.3f,bd.z1*CELL+.32f,9,.88f,.08f,.58f,.8f,.82f);
            }
        }
        if (bd.kind==D_INDUSTRIAL && bd.sign!=0 && w==24 && d==16) {
            for (int i=-1; i<=1; i++) {
                box(cx+7*i,2.2f,bd.z0*CELL-.12f,5.8f,4.4f,.24f,.18f,.24f,.3f);
                box(cx+7*i,3.1f,bd.z0*CELL-.27f,5.2f,.8f,.08f,.4f,.65f,.76f);
            }
            box(cx,4.6f,bd.z0*CELL-1.4f,23,.28f,3,.96f,.47f,.09f);
        }
        laeden(bd);
        balkone(bd, tuer);
        if (bd.kind == D_INDUSTRIAL && nm == null && bd.sign == 0) halle(bd, cx, cz, w, d);
        if (bd.kind == D_SUBURB) {
            if (tuer == null) box(cx, 1.2f, bd.z0 * CELL - 0.06f, 1.4f, 2.4f, 0.12f, 0.4f, 0.25f, 0.15f); // Haustuer
            strasse.zaun(bd, tuer);
        }
        // Schild
        if (bd.sign != SIGN_NONE) {
            Color.rgba8888ToColor(c, bd.sign);
            float sz = bd.z0 * CELL - 0.3f;
            box(cx, 5.3f, sz, 7f, 1.6f, 0.5f, c.r, c.g, c.b);
            box(cx, 5.3f, sz - 0.1f, 6.2f, 0.5f, 0.35f, 1f, 1f, 1f);
            if (bd.sign == 0xffffffff) {
                box(cx, 5.3f, sz - 0.2f, 1.2f, 1.2f, 0.3f, 0.85f, 0.1f, 0.1f);
                box(cx, 5.3f, sz - 0.25f, 0.4f, 1.0f, 0.3f, 1f, 1f, 1f);
            }
        }
        // Markisen
        if (bd.kind == D_DOWNTOWN || bd.kind == D_RESIDENTIAL || bd.kind == D_BEACH)
            for (int dir = 0; dir < 4; dir++) {
                int n = faceCells(bd, dir);
                for (int s = 0; s < n; s += 2) {
                    if (!shopAt(bd, dir, s)) continue;
                    int len = Math.min(2, n - s);
                    float[] seg = segCenter(bd, dir, s, len);
                    float aw = len * CELL - 1.4f;
                    float hs = hash(bd.x0 + s, bd.z0 + dir, 60);
                    float[][] pal = {{0.85f, 0.2f, 0.2f}, {0.2f, 0.45f, 0.8f}, {0.2f, 0.65f, 0.35f}, {0.95f, 0.7f, 0.15f}, {0.8f, 0.3f, 0.65f}};
                    float[] q = pal[(int) (hs * pal.length) % pal.length];
                    float ox = dir == 2 ? 0.9f : dir == 3 ? -0.9f : 0, oz = dir == 0 ? 0.9f : dir == 1 ? -0.9f : 0;
                    boolean alongX = dir < 2;
                    box(seg[0] + ox, 3.1f, seg[1] + oz, alongX ? aw : 1.8f, 0.3f, alongX ? 1.8f : aw, q[0], q[1], q[2]);
                    box(seg[0] + ox * 1.9f, 2.85f, seg[1] + oz * 1.9f, alongX ? aw : 0.12f, 0.6f, alongX ? 0.12f : aw, q[0] * 0.8f, q[1] * 0.8f, q[2] * 0.8f);
                }
            }
    }

    private int faceCells(CityMap.Building bd, int dir) { return dir < 2 ? bd.x1 - bd.x0 : bd.z1 - bd.z0; }

    /** Mitte eines Fassadenabschnitts (ab Zelle s, len Zellen) knapp an der Wand. */
    private float[] segCenter(CityMap.Building bd, int dir, int s, int len) {
        float[] r = new float[2];
        if (dir < 2) {
            r[0] = (bd.x0 + s + len / 2f) * CELL;
            r[1] = dir == 0 ? bd.z1 * CELL : bd.z0 * CELL;
        } else {
            r[1] = (bd.z0 + s + len / 2f) * CELL;
            r[0] = dir == 2 ? bd.x1 * CELL : bd.x0 * CELL;
        }
        return r;
    }

    /** Hängt über dieser Haustür eine Markise? Dann gehört das Ladenschild davor statt dahinter. */
    public static boolean markise(CityMap city, ch.blockcity.innen.Tuer t) {
        CityMap.Building bd = t.haus;
        if (bd != null && bd.kind == D_RESIDENTIAL && bd.x0 > 520 && bd.z0 < 260 || bd != null && bd.kind == D_FOREST && bd.x0 > 520) return t.nz > 0;
        if (bd == null || bd.height < 6 || bd.kind != D_DOWNTOWN && bd.kind != D_RESIDENTIAL && bd.kind != D_BEACH) return false;
        int dir = t.nz < 0 ? 0 : t.nz > 0 ? 1 : t.nx < 0 ? 2 : 3;
        int s = (dir < 2 ? (int) Math.floor(t.x / CELL) - bd.x0 : (int) Math.floor(t.z / CELL) - bd.z0) & ~1;
        int nx = dir == 2 ? bd.x1 : dir == 3 ? bd.x0 - 1 : bd.x0 + s, nz = dir == 0 ? bd.z1 : dir == 1 ? bd.z0 - 1 : bd.z0 + s;
        return city.tile(nx, nz) == SIDEWALK && hash(nx, nz, 70 + dir) < 0.6f;
    }

    private boolean shopAt(CityMap.Building bd, int dir, int s) {
        if (bd.height < 6) return false;
        int nx, nz;
        switch (dir) {
            case 0: nx = bd.x0 + s; nz = bd.z1; break;
            case 1: nx = bd.x0 + s; nz = bd.z0 - 1; break;
            case 2: nx = bd.x1; nz = bd.z0 + s; break;
            default: nx = bd.x0 - 1; nz = bd.z0 + s; break;
        }
        return city.tile(nx, nz) == SIDEWALK && hash(nx, nz, 70 + dir) < 0.6f;
    }

    // ------------------------------------------------------------------ detail: Fenster (gemeinsames Material)

    private static final int BAND = 0, STREIFEN = 1, EINZEL = 2, VERSETZT = 3, GLASFRONT = 4;

    /** Jedes Haus bekommt eine von fünf Fassaden. */
    private int stil(CityMap.Building b) {
        float h = hash(b.x0, b.z0, 91);
        if (b.kind == D_DOWNTOWN) return b.height >= 27 ? h < .3f ? BAND : h < .65f ? STREIFEN : GLASFRONT : h < .25f ? BAND : h < .5f ? VERSETZT : h < .75f ? GLASFRONT : EINZEL;
        if (b.kind == D_RESIDENTIAL) return h < .2f ? BAND : h < .6f ? EINZEL : h < .8f ? VERSETZT : STREIFEN;
        if (b.kind == D_SUBURB) return b.height < 10 || h < .6f ? EINZEL : h < .8f ? BAND : VERSETZT;
        return h < .4f ? BAND : h < .7f ? VERSETZT : EINZEL;
    }

    /** Ferienhäuser, Hütten und Hallen der Inseln baue ich ein zweites Mal und behalte nur das Glas. So bekommen auch sie Spiegelung und Licht wie die Stadt. */
    private final ch.blockcity.city.InselBauten nurGlas = new ch.blockcity.city.InselBauten(new ch.blockcity.city.Stift() {
        private boolean glas; private int nr;
        @Override public void farbe(float r, float g, float b) { glas = Math.abs(r - 0x19 / 255f) < .01f && Math.abs(g - 0x55 / 255f) < .01f && Math.abs(b - 0x79 / 255f) < .01f; }
        @Override public void box(float cx, float cy, float cz, float w, float h, float d) { if (!glas || h < 1 || Math.max(w, d) < 1.4f || Math.min(w, d) > 1.4f && h < 1.6f) return; float z = hash((int) (cx * 3), (int) (cz * 3) + (int) (cy * 5), 90); boolean aus = z > .6f; if (aus != dunkel) return; if (aus) p.setColor(.11f, .15f, .22f, 1); else p.setColor(1, 1, 1, 1); CityRenderer.this.box(cx, cy, cz, w + .05f, h + .02f, d + .05f); }
        @Override public void roh(float cx, float cy, float cz, float w, float h, float d) { box(cx, cy, cz, w, h, d); }
        @Override public void huelle(float cx, float cy, float cz, float w, float h, float d) { }
        @Override public void giebel(float cx, float y, float cz, float w, float h, float d, boolean laengs) { }
        @Override public void stumpf(float x, float z, float a, float b, float y, float nx, float nz, float na, float nb, float ny) { }
        @Override public void flat(float x0, float z0, float x1, float z1, float y) { }
        @Override public void rotor(float x, float y, float z, float dx, float dy) { }
    });
    private void inselfenster(CityMap.Building b) { if (nurGlas.eigen(b)) nurGlas.bau(b); }
    private boolean dunkel, scheibeDunkel;
    /** Läuft gerade der Durchgang für Rahmen und Blumen? Dann ist hier das Haus gesetzt, und windows() meldet jede Scheibe an die Fassade. */
    private CityMap.Building zier; private int zierStil; private boolean zierLaeden; private Fassade fassade;
    private void zierde(CityMap.Building b) {
        if (ch.blockcity.ui.Settings.quality <= 0 || inseln.eigen(b) || b.kind == D_INDUSTRIAL) return;
        if (b.name != null && (b.name.equals("Stadion") || b.name.equals("Fernsehturm") || b.name.equals("Crane") || b.name.equals("Ship") || b.name.equals("Container") || b.name.equals("Rock") || b.name.equals("Silo"))) return;
        if (fassade == null) fassade = new Fassade(this, city); boolean alt = ch.blockcity.city.Bauplan.altstadt(b) || b.kind == D_FOREST && b.x0 > 520; haus(b); ch.blockcity.innen.Tuer t = tuer; tuer = null; zierStil = alt ? VERSETZT : stil(b); zierLaeden = !alt && zierStil == EINZEL && b.height <= 14;
        fassade.haus(b, t, tiers(b, (b.x1 - b.x0) * CELL, (b.z1 - b.z0) * CELL), zierStil); haus(b); zier = b; windows(b); zier = null;
    }

    private void licht(CityMap.Building bd, int s, int dir, float y) {
        float hv = hash(bd.x0 * 7 + s + dir * 3, (int) (y * 0.33f) + bd.z0 * 5, 90);
        scheibeDunkel = hv > .68f;
        if (scheibeDunkel) p.setColor(.11f, .15f, .22f, 1);
        else { float lit = hv < .45f ? 1f : .7f; p.setColor(lit, lit, lit, 1); }
    }

    private final MeshPartBuilder.VertexInfo[] vi = {new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo(), new MeshPartBuilder.VertexInfo()};
    /** Was im Fenster liegt, passt zum Laden hinter der Haustür. Hat das Haus keinen, entscheidet der Zufall. Bit 0 bis 4 sagen was, 5 und 6 welche Anordnung, 7 ob das Licht aus ist. */
    private int ware(CityMap.Building b, int dir, int s) {
        ch.blockcity.innen.Tuer t = tuer; int typ = -1;
        if (t != null && t.stock == 0 && t.vorlage != null) typ = laden(t.vorlage);
        if (typ < 0) typ = ZUFALL[(int) (hash(b.x0 * 3 + s / 2, b.z0 * 5 + dir, 81) * (ZUFALL.length - .01f))]; // zwei Fenster nebeneinander gehören zum gleichen Laden
        return typ + (hash(b.x0 + s, b.z0 + dir, 80) < .85f ? 0 : 128) + 32 * (int) (hash(b.x0 + s, b.z0 - dir, 82) * 3.99f);
    }
    /** Welche Auslage gehört zu diesem Raum? -1 heisst: gar keine. */
    private static int laden(ch.blockcity.innen.Vorlage v) {
        return switch (v) {
            case KLEIDER -> 0; case BUCHLADEN, BIBLIOTHEK, POST, SCHULZIMMER, ARCHIV -> 1; case BAECKEREI, CAFE -> 2; case ELEKTRONIK, SPIELSALON, KINO, SERVER -> 3;
            case SPIELZEUG, BROCKENHAUS, KITA -> 5; case BLUMEN -> 6; case SUPERMARKT, KIOSK, WEINKELLER -> 7; case WAFFEN -> 8; case AUTOS, TUNING, WERKSTATT, TANKSTELLE, WASCHSTRASSE, BOOTE, FLUGZEUGE, EINSTELLHALLE -> 9;
            case BANK -> 10; case APOTHEKE, PRAXIS, SPITAL -> 11; case RESTAURANT, PIZZERIA, HOTEL, KANTINE -> 12; case BAR, BRAUEREI, CLUB -> 13; case ZOOLADEN -> 14; case GALERIE, MUSEUM, ATELIER -> 15;
            case COIFFEUR -> 16; case MUSIKLADEN, STUDIO -> 17; case FITNESS, BOXCLUB -> 18; case BUERO, GROSSRAUM, SITZUNG, CHEFBUERO, POLIZEI, LOBBY, VEREIN -> 19; default -> -1; };
    }
    private static final int[] ZUFALL = {0, 1, 2, 3, 4, 5, 6, 7, 4, 15, 16, 17, 18};
    /** Eine Scheibe mit Auslage dahinter. Breite, Ort und Ware stecken in der Farbe, das Bild rechnet der Shader, siehe {@link Glanz}. */
    void schaufenster(int dir, float f, float a0, float a1, float y0, float y1, int was) {
        if (zier != null || dunkel) return; p.setColor(1, 1, 1, 1); float b = (was + .5f) / 255, a = Math.min(.5f, (a1 - a0) / 64); boolean x = dir < 2, rum = dir == 1 || dir == 2; float n = dir == 0 || dir == 2 ? 1 : -1;
        for (int k = 0; k < 4; k++) { boolean u = (k == 1 || k == 2) != rum, o = k > 1; float l = u ? a1 : a0; vi[k].setPos(x ? l : f, o ? y1 : y0, x ? f : l).setNor(x ? 0 : n, 0, x ? n : 0).setCol(u ? 1 : 0, o ? 1 : 0, b, a); vi[k].setUV(null); }
        p.rect(vi[0], vi[1], vi[2], vi[3]);
    }

    private void scheibe(int dir, float fixed, float a0, float a1, float y0, float y1) {
        if (zier != null) { fassade.fenster(zier, dir, fixed, a0, a1, y0, y1, zierLaeden, zierStil == GLASFRONT || zierStil == STREIFEN); return; }
        if (scheibeDunkel == dunkel) vface(dir, fixed, a0, a1, y0, y1);
    }

    /** Liegt dieses Stück Wand im Erdgeschoss hinter der Haustür? */
    private boolean anTuer(int dir, float a0, float a1, float y) {
        ch.blockcity.innen.Tuer t = tuer;
        if (t == null || y > 2.7f || dir != (t.nz < 0 ? 0 : t.nz > 0 ? 1 : t.nx < 0 ? 2 : 3)) return false;
        float m = dir < 2 ? t.x : t.z, r = t.breite / 2 + .25f; if (eigenesFenster(t, dir)) r += LADEN + .5f;
        return a1 > m - r && a0 < m + r;
    }

    private void fenster(CityMap.Building bd, int stil, int dir, int s, int len, float a0, float a1, float fixed, float fy, float y1) {
        float m = (a0 + a1) / 2;
        if (stil == STREIFEN) { // Hohe Fensterstreifen, die über mehrere Stockwerke laufen
            for (float y = fy; y + 1.6f < y1 - .4f; ) {
                int st = 1;
                float t = hash(bd.x0 + s, (int) y + dir, 92);
                while (st < 2 + (int) (t * 3) && y + st * 3 + 1.6f < y1 - .4f) st++;
                float o = y + st * 3 - 1.3f;
                for (int q = 0; q < len; q++) {
                    float b = m + (q - (len - 1) / 2f) * Math.min(4.2f, (a1 - a0) * .55f);
                    if (anTuer(dir, b - .9f, b + .9f, y)) continue;
                    licht(bd, s + q * 5, dir, y);
                    scheibe(dir, fixed, b - .9f, b + .9f, y, o);
                }
                y += st * 3;
            }
            return;
        }
        for (float y = fy; y + 1.6f < y1 - 0.4f; y += 3f) {
            licht(bd, s, dir, y);
            if (stil == BAND) scheibe(dir, fixed, a0, a1, y, y + 1.4f);
            else if (stil == GLASFRONT) scheibe(dir, fixed, a0 - 1.1f, a1 + 1.1f, y - .3f, Math.min(y + 2.1f, y1 - .4f));
            else if (stil == VERSETZT) {
                int st = (int) (y * .34f);
                boolean links = ((st + s / 2) & 1) == 0;
                float br = (a1 - a0) * .58f, v0 = links ? a0 : a1 - br;
                if (anTuer(dir, v0, v0 + br, y)) v0 = links ? a1 - br : a0;
                if (!anTuer(dir, v0, v0 + br, y)) scheibe(dir, fixed, v0, v0 + br, y - .1f, y + 1.6f);
            } else for (int q = 0; q < len; q++) {
                float b = m + (q - (len - 1) / 2f) * Math.min(4.6f, (a1 - a0) * .6f);
                if (!anTuer(dir, b - 1.1f, b + 1.1f, y)) scheibe(dir, fixed, b - .85f, b + .85f, y, y + 1.5f);
            }
        }
    }

    /** Fensterläden und Rahmen: eine breitere Fläche hinter jedem Einzelfenster. */
    private void laeden(CityMap.Building bd) {
        if (bd.kind == D_INDUSTRIAL || stil(bd) != EINZEL || bd.height > 14 || ch.blockcity.ui.Settings.quality <= 0) return;
        int[] f = {0x3f6b4a, 0x7c3b32, 0x3d5877, 0xeee9dc, 0xeee9dc, 0x6a5138};
        int farbe = f[(int) (hash(bd.x0, bd.z0, 93) * f.length) % f.length];
        float br = farbe == 0xeee9dc ? 1.05f : 1.45f, r = farbe == 0xeee9dc ? .2f : 0;
        rgb(farbe, 1);
        for (int dir = 0; dir < 4; dir++) {
            float fixed = dir == 0 ? bd.z1 * CELL + .04f : dir == 1 ? bd.z0 * CELL - .04f : dir == 2 ? bd.x1 * CELL + .04f : bd.x0 * CELL - .04f;
            int n = faceCells(bd, dir);
            for (int s = 0; s < n; s += 2) {
                int len = Math.min(2, n - s);
                float[] seg = segCenter(bd, dir, s, len);
                float m = dir < 2 ? seg[0] : seg[1], weit = len * CELL - 2.6f;
                for (float y = shopAt(bd, dir, s) ? 3.6f : 1f; y + 1.6f < bd.height - .4f; y += 3)
                    for (int q = 0; q < len; q++) {
                        float b = m + (q - (len - 1) / 2f) * Math.min(4.6f, weit * .6f);
                        if (!anTuer(dir, b - 1.1f, b + 1.1f, y)) vface(dir, fixed, b - br, b + br, y - r, y + 1.5f + r);
                    }
            }
        }
    }

    /** Balkone an Wohnhäusern, immer auf der Seite der Haustür. */
    private void balkone(CityMap.Building bd, ch.blockcity.innen.Tuer t) {
        if (t == null || bd.kind != D_RESIDENTIAL || bd.height < 9 || bd.height > 26 || hash(bd.x0, bd.z0, 94) > .55f || ch.blockcity.ui.Settings.quality <= 0) return;
        int dir = t.nz < 0 ? 0 : t.nz > 0 ? 1 : t.nx < 0 ? 2 : 3;
        float a = hash(bd.x0, bd.z0, 95);
        for (int s = 0; s + 1 < faceCells(bd, dir); s += 2) {
            float[] seg = segCenter(bd, dir, s, 2);
            float ox = dir == 2 ? .8f : dir == 3 ? -.8f : 0, oz = dir == 0 ? .8f : dir == 1 ? -.8f : 0;
            for (float y = 6.6f; y + 2.6f < bd.height; y += 3) {
                if (a < .5f) col(.86f, .85f, .81f); else col(.4f, .43f, .47f);
                balkon(seg[0] + ox, y, seg[1] + oz, dir < 2 ? 5f : 1.6f, .95f, dir < 2 ? 1.6f : 5f);
            }
        }
    }

    /** Geschlossene Brüstung, von unten sichtbar. */
    private void balkon(float cx, float y, float cz, float w, float h, float d) {
        boxNB(cx, y + h / 2, cz, w, h, d);
        p.rect(cx - w / 2, y, cz - d / 2, cx + w / 2, y, cz - d / 2, cx + w / 2, y, cz + d / 2, cx - w / 2, y, cz + d / 2, 0, -1, 0);
    }

    /** Hallen: Farbstreifen rundum und Rolltore, dazu Oberlichter in windows(). */
    private void halle(CityMap.Building bd, float cx, float cz, float w, float d) {
        int[] f = {0xd9822b, 0x2f6f9f, 0xb8413a, 0x4c8a5b, 0xd8c04a};
        rgb(f[(int) (hash(bd.x0, bd.z0, 96) * f.length) % f.length], .95f);
        float h = bd.height, x0 = bd.x0 * CELL, x1 = bd.x1 * CELL, z0 = bd.z0 * CELL, z1 = bd.z1 * CELL, y = h - .9f;
        vface(0, z1 + .05f, x0, x1, y, y + .5f); vface(1, z0 - .05f, x0, x1, y, y + .5f);
        vface(2, x1 + .05f, z0, z1, y, y + .5f); vface(3, x0 - .05f, z0, z1, y, y + .5f);
        if (h < 6) return;
        for (int dir = 0; dir < 4; dir++) {
            int n = faceCells(bd, dir);
            for (int s = 1; s < n; s += 3) {
                float[] seg = segCenter(bd, dir, s, 1);
                float a = dir < 2 ? seg[0] : seg[1], fest = (dir < 2 ? seg[1] : seg[0]) + ((dir & 1) == 0 ? .06f : -.06f);
                if (anTuer(dir, a - 3.2f, a + 3.2f, 0)) continue;
                rgb(0x8f979c, .9f); vface(dir, fest, a - 2.6f, a + 2.6f, .05f, 4.2f);
                rgb(0x6d757b, .9f); vface(dir, fest + ((dir & 1) == 0 ? .03f : -.03f), a - 2.4f, a + 2.4f, 1.6f, 1.9f);
            }
        }
    }

    /** So breit ist das Schaufenster links und rechts der Ladentür. */
    private static final float LADEN = 3.3f;
    /** Steckt hinter dieser Haustür ein Laden, dessen Fassade noch kein Schaufenster hat? */
    private boolean eigenesFenster(ch.blockcity.innen.Tuer t, int dir) {
        CityMap.Building b = t.haus; if (b == null || t.stock != 0 || t.vorlage == null || b.height < 4 || inseln.eigen(b) || ch.blockcity.city.Bauplan.altstadt(b) || b.kind == D_FOREST && b.x0 > 520) return false;
        int typ = laden(t.vorlage); if (typ < 0 || typ == 19) return false; int s = (dir < 2 ? (int) Math.floor(t.x / CELL) - b.x0 : (int) Math.floor(t.z / CELL) - b.z0) & ~1; return b.kind == D_INDUSTRIAL || !shopAt(b, dir, s);
    }
    private void ladenfenster(CityMap.Building bd) {
        haus(bd); ch.blockcity.innen.Tuer t = tuer; if (t == null) return; int dir = t.nz < 0 ? 0 : t.nz > 0 ? 1 : t.nx < 0 ? 2 : 3; if (!eigenesFenster(t, dir)) return;
        float f = dir == 0 ? t.z1 + .09f : dir == 1 ? t.z0 - .09f : dir == 2 ? t.x1 + .09f : t.x0 - .09f, m = dir < 2 ? t.x : t.z, u = (dir < 2 ? t.x0 : t.z0) + .7f, o = (dir < 2 ? t.x1 : t.z1) - .7f, r = t.breite / 2 + .45f; int was = ware(bd, dir, 0) & 31;
        for (int k = -1; k <= 1; k += 2) { float a = Math.max(u, k < 0 ? m - r - LADEN : m + r), b = Math.min(o, k < 0 ? m - r : m + r + LADEN); if (b - a < 1.2f) continue; if (Glanz.fein()) schaufenster(dir, f, a, b, .45f, 2.6f, was + (k > 0 ? 32 : 64)); else { scheibeDunkel = false; p.setColor(.8f, .85f, .9f, 1); scheibe(dir, f, a, b, .45f, 2.6f); } }
    }
    private void windows(CityMap.Building bd) {
        if (inseln.eigen(bd)) { return; }
        if (zier == null) ladenfenster(bd);
        String nm = bd.name;
        scheibeDunkel = false;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        if (nm != null) {
            if (nm.equals("Fernsehturm")) {
                p.setColor(1, 1, 1, 1);
                for (int dir = 0; dir < 4; dir++) for (int k = -2; k <= 2; k++) { float f = dir == 0 ? cz + 8.06f : dir == 1 ? cz - 8.06f : dir == 2 ? cx + 8.06f : cx - 8.06f, a = (dir < 2 ? cx : cz) + k * 3.05f; if (dir != 1 || k != 0) scheibe(dir, f, a - 1.35f, a + 1.35f, .6f, 3.6f); scheibe(dir, f, a - 1.35f, a + 1.35f, 5.2f, 8.6f); }
                for (int dir = 0; dir < 4; dir++) {
                    float f = dir == 0 ? cz + 6.55f : dir == 1 ? cz - 6.55f : dir == 2 ? cx + 6.55f : cx - 6.55f;
                    float a = dir < 2 ? cx : cz;
                    scheibe(dir, f, a - 5.5f, a + 5.5f, 100.6f, 103.4f);
                }
                return;
            }
            if (nm.equals("Stadion") || nm.equals("Crane") || nm.equals("Ship") || nm.equals("Container") || nm.equals("Rock")) return;
        }
        if (bd.kind == D_INDUSTRIAL) { // Oberlichter
            if (bd.height < 5 || "Silo".equals(nm)) return;
            for (int dir = 0; dir < 4; dir++) {
                float f = dir == 0 ? cz + d / 2 + .06f : dir == 1 ? cz - d / 2 - .06f : dir == 2 ? cx + w / 2 + .06f : cx - w / 2 - .06f;
                float a = dir < 2 ? cx : cz, b = (dir < 2 ? w : d) / 2 - 1.5f;
                for (int k = -1; k <= 1; k++) { licht(bd, k + 1, dir, 1); scheibe(dir, f, a + k * b * .68f - b * .3f, a + k * b * .68f + b * .3f, bd.height - 2.9f, bd.height - 1.4f); }
            }
            return;
        }
        if (ch.blockcity.city.Bauplan.altstadt(bd) || bd.kind==D_FOREST && bd.x0>520 && !"Rock".equals(nm)) {
            if (Glanz.fein() && zier == null && bd.height > 4) { haus(bd); int was = ware(bd, 1, 0); for (int k = -1; k <= 1; k += 2) { float m = cx + k * w * .27f, r = w * .145f - .06f; schaufenster(1, bd.z0 * CELL - .235f, m - r, m + r, .5f, 2.86f, (was & 159) + (k > 0 ? 32 : 0)); } }
            p.setColor(.85f,.9f,1,1);
            for (int dir=0;dir<4;dir++) {
                float f=dir==0 ? cz+d/2+.06f : dir==1 ? cz-d/2-.06f : dir==2 ? cx+w/2+.06f : cx-w/2-.06f;
                float a=dir<2?cx:cz, breite=dir<2?w:d;
                for (float x=a-breite/2+2.5f;x<a+breite/2-1;x+=4)
                    for(float y=dir==1?4:1;y<bd.height-1.5f;y+=3) { licht(bd,(int)x,dir,y); scheibe(dir,f,x-1,x+1,y,y+1.6f); }
            }
            return;
        }
        float[][] tiers = tiers(bd, w, d);
        int stil = stil(bd);
        haus(bd);
        for (int k = 0; k < tiers.length; k++) {
            float inset = tiers[k][0], y0 = tiers[k][1], y1 = tiers[k][2];
            for (int dir = 0; dir < 4; dir++) {
                int n = faceCells(bd, dir);
                float off = 0.07f;
                for (int s = 0; s < n; s += 2) {
                    int len = Math.min(2, n - s);
                    float[] seg = segCenter(bd, dir, s, len);
                    float a0, a1, fixed;
                    float half = len * CELL / 2f;
                    if (dir < 2) { a0 = seg[0] - half + 1.3f; a1 = seg[0] + half - 1.3f; fixed = (dir == 0 ? bd.z1 * CELL - inset + off : bd.z0 * CELL + inset - off); }
                    else { a0 = seg[1] - half + 1.3f; a1 = seg[1] + half - 1.3f; fixed = (dir == 2 ? bd.x1 * CELL - inset + off : bd.x0 * CELL + inset - off); }
                    if (inset > 0) { // schmaler bei Ruecksprung
                        if (dir < 2) { a0 = Math.max(a0, bd.x0 * CELL + inset + 1); a1 = Math.min(a1, bd.x1 * CELL - inset - 1); }
                        else { a0 = Math.max(a0, bd.z0 * CELL + inset + 1); a1 = Math.min(a1, bd.z1 * CELL - inset - 1); }
                        if (a1 - a0 < 1.5f) continue;
                    }
                    boolean shop = k == 0 && shopAt(bd, dir, s);
                    if (shop) {
                        if (zier == null && Glanz.fein()) { schaufenster(dir, fixed, a0 + .3f, a1 - .3f, .5f, 2.6f, ware(bd, dir, s)); fenster(bd, stil, dir, s, len, a0, a1, fixed, 3.6f, y1); continue; }
                        scheibeDunkel = false;
                        float lit = hash(bd.x0 + s, bd.z0 + dir, 80) < 0.7f ? 1f : 0.5f;
                        p.setColor(0.55f * lit + 0.3f, 0.7f * lit + 0.2f, 0.85f, 1);
                        scheibe(dir, fixed, a0 + 0.3f, a1 - 0.3f, 0.5f, 2.6f);
                    }
                    fenster(bd, stil, dir, s, len, a0, a1, fixed, (k == 0) ? (shop ? 3.6f : 1.0f) : y0 + 1f, y1);
                }
            }
        }
    }

    // ------------------------------------------------------------------ detail: leuchtende Teile (Lampen)

    private void kontakt(CityMap.Building b) {
        if (b.weg || inseln.eigen(b) || b.height < 4 || b.name != null && b.sign == 0) return;
        float x0 = b.x0 * CELL, x1 = b.x1 * CELL, z0 = b.z0 * CELL, z1 = b.z1 * CELL, h = city.boden(x0 - 1, z0 - 1); if (Math.abs(city.boden(x1 + 1, z1 + 1) - h) > .02f || Math.abs(city.boden(x0 - 1, z1 + 1) - h) > .02f || Math.abs(city.boden(x1 + 1, z0 - 1) - h) > .02f || Math.abs(city.boden((x0 + x1) / 2, (z0 + z1) / 2) - h) > .02f) return;
        float[] x = {x0, x1, x1, x0}, z = {z0, z0, z1, z1}; float r = 1.5f, y = h + .165f, o = .035f;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4; float nx = i == 1 ? 1 : i == 3 ? -1 : 0, nz = i == 0 ? -1 : i == 2 ? 1 : 0, ex = (x[i] < (x0 + x1) / 2 ? -1 : 1) * r, ez = (z[i] < (z0 + z1) / 2 ? -1 : 1) * r, fx = (x[j] < (x0 + x1) / 2 ? -1 : 1) * r, fz = (z[j] < (z0 + z1) / 2 ? -1 : 1) * r;
            vier(x[i], y, z[i], .42f, x[j], y, z[j], .42f, x[j] + fx, y, z[j] + fz, 0, x[i] + ex, y, z[i] + ez, 0, 0, 1, 0);
            float ax = x[i] + nx * o, az = z[i] + nz * o, bx = x[j] + nx * o, bz = z[j] + nz * o; vier(bx, h, bz, .4f, ax, h, az, .4f, ax, h + 2.4f, az, 0, bx, h + 2.4f, bz, 0, nx, 0, nz);
        }
    }
    private void vier(float ax, float ay, float az, float a, float bx, float by, float bz, float b, float cx, float cy, float cz, float c, float dx, float dy, float dz, float d, float nx, float ny, float nz) {
        // Beide Dreiecke in der Reihenfolge, in der die Vorderseite zur Normale zeigt
        float ux = bx - ax, uy = by - ay, uz = bz - az, vx = cx - ax, vy = cy - ay, vz = cz - az; boolean gut = (uy * vz - uz * vy) * nx + (uz * vx - ux * vz) * ny + (ux * vy - uy * vx) * nz > 0;
        eck[0].setPos(ax, ay, az).setNor(nx, ny, nz).setCol(0, 0, .02f, a).setUV(null); eck[1].setPos(bx, by, bz).setNor(nx, ny, nz).setCol(0, 0, .02f, b).setUV(null); eck[2].setPos(cx, cy, cz).setNor(nx, ny, nz).setCol(0, 0, .02f, c).setUV(null); if (gut) p.triangle(eck[0], eck[1], eck[2]); else p.triangle(eck[0], eck[2], eck[1]);
        eck[1].setPos(dx, dy, dz).setCol(0, 0, .02f, d); if (gut) p.triangle(eck[0], eck[2], eck[1]); else p.triangle(eck[0], eck[1], eck[2]);
    }

    private void schein(float x, float z, float y) {
        final int n = 10;
        eck[0].setPos(x, y, z).setNor(0, 1, 0).setCol(0, 0, 0, .42f).setUV(null);
        for (int k = 0; k < n; k++) {
            for (int e = 1; e <= 2; e++) {
                float w = (k + e - 1) * com.badlogic.gdx.math.MathUtils.PI2 / n;
                eck[e].setPos(x + (float) Math.sin(w) * 7.5f, y, z + (float) Math.cos(w) * 7.5f).setNor(0, 1, 0).setCol(0, 0, 0, 0).setUV(null);
            }
            p.triangle(eck[0], eck[1], eck[2]);
        }
    }

    private void lamps(int x, int z) {
        byte t = city.tiles[idx(x, z)];
        float wx = x * CELL, wz = z * CELL;
        if (t == SIDEWALK) {
            if (Mobiliar.art(city, x, z, mob) != Mobiliar.LATERNE) return;
            p.setColor(1f, 0.95f, 0.75f, 1);
            box(mob[0], 6.33f, mob[1], 0.7f, 0.26f, 0.7f);
        } else if (t == ROAD && strasse.isIntersection(x, z)) {
            for (int dx = -1; dx <= 1; dx += 2)
                for (int dz = -1; dz <= 1; dz += 2) {
                    if (!strasse.ampel(x, z, dx, dz)) continue;
                    float px = dx > 0 ? wx + CELL + 0.6f : wx - 0.6f, pz = dz > 0 ? wz + CELL + 0.6f : wz - 0.6f;
                    if (dx * dz > 0) p.setColor(1f, 0.15f, 0.1f, 1); else p.setColor(0.2f, 1f, 0.3f, 1);
                    box(px - dx * 0.35f, 5.2f, pz - dz * 0.35f, 0.3f, 0.3f, 0.3f);
                }
        }
    }

    private void glow(CityMap.Building bd) {
        if (inseln.eigen(bd)) { return; }
        String nm = bd.name;
        float w = (bd.x1 - bd.x0) * CELL, d = (bd.z1 - bd.z0) * CELL;
        float cx = bd.x0 * CELL + w / 2, cz = bd.z0 * CELL + d / 2;
        if (fassade != null && ch.blockcity.ui.Settings.quality > 0) { haus(bd); ch.blockcity.innen.Tuer t = tuer; tuer = null; fassade.licht(bd, t); if (bd.kind == D_DOWNTOWN || bd.kind == D_RESIDENTIAL || bd.kind == D_BEACH) for (int dir = 0; dir < 4; dir++) for (int s = 0, n = faceCells(bd, dir); s < n; s += 2) { if (!shopAt(bd, dir, s)) continue; int len = Math.min(2, n - s); float[] seg = segCenter(bd, dir, s, len); float m = dir < 2 ? seg[0] : seg[1], h = (len * CELL - 1.4f) / 2; fassade.kette(dir, dir < 2 ? seg[1] : seg[0], m - h, m + h); } haus(bd); }
        p.setColor(1f, 0.95f, 0.8f, 1);
        if ("Stadion".equals(nm)) {
            for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2)
                box(cx + a * (w / 2 + 1.2f), 22.5f, cz + b * (d / 2 + 1.2f), 3.2f, 1.6f, 3.2f);
        } else if ("Fernsehturm".equals(nm)) {
            p.setColor(1f, 0.1f, 0.1f, 1);
            box(cx, 150.8f, cz, 1.1f, 1.6f, 1.1f);
        } else if ("Crane".equals(nm)) { // das Licht sitzt an der Spitze des Auslegers, siehe Hafenkran
        } else if (nm == null || !(nm.equals("Ship") || nm.equals("Container") || nm.equals("Rock"))) {
            if (bd.kind == D_DOWNTOWN && bd.height >= 33) {
                p.setColor(1f, 0.15f, 0.1f, 1);
                float[][] tiers = tiers(bd, w, d);
                float tw = w - 2 * tiers[tiers.length - 1][0];
                box(cx + tw * 0.38f, bd.height + 7.8f, cz - (d - 2 * tiers[tiers.length - 1][0]) * 0.38f, 0.6f, 0.6f, 0.6f);
            }
            if (bd.sign != SIGN_NONE) { // Leuchtleiste unter dem Schild
                p.setColor(1f, 0.95f, 0.85f, 1);
                box(cx, 4.35f, bd.z0 * CELL - 0.3f, 6.44f, 0.12f, 0.24f);
            }
        }
    }

    @Override
    public void dispose() {
        for (Model m : models) if (m != null) m.dispose();
        for (Model m : detailModels) if (m != null) m.dispose();
        for (Model m : farModels) if (m != null) m.dispose();
        if (seaModel != null) seaModel.dispose();
    }
}
