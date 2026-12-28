package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.environment.ShadowMap;
import com.badlogic.gdx.graphics.g3d.shaders.DepthShader;
import com.badlogic.gdx.graphics.g3d.utils.DepthShaderProvider;
import com.badlogic.gdx.graphics.g3d.utils.TextureDescriptor;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

/**
 * Schatten der Stadt aus einer Tiefenkarte. Häuser und Bäume stehen still, darum zeichne ich die Karte nur neu,
 * wenn ich ein Stück weiter bin oder die Sonne gewandert ist. Autos und Leute werfen einen flachen Schatten auf den Boden.
 */
final class Schatten implements ShadowMap {
    private static final float TIEFE = 420;
    private final ModelBatch batch;
    private final OrthographicCamera cam = new OrthographicCamera();
    private final TextureDescriptor<Texture> karte = new TextureDescriptor<>();
    private FrameBuffer bild;
    private int gross;
    private float weit;
    private final Vector3 mitte = new Vector3(1e9f, 0, 0), sonne = new Vector3(), kartenSonne = new Vector3(), rechts = new Vector3(), hoch = new Vector3(), v = new Vector3();
    private int stand = -1;

    // Flache Schatten
    private static final int ECKEN = 6000;
    private final float[] ecken = new float[ECKEN * 4];
    private int n;
    private final Mesh netz = new Mesh(false, ECKEN, 0, new VertexAttribute(1, 3, "a_position"), new VertexAttribute(32, 1, "a_kraft"));
    private final ShaderProgram flach = new ShaderProgram("attribute vec4 a_position;\nattribute float a_kraft;\nuniform mat4 u_pv;\nvarying float v_k;\nvoid main(){ v_k=a_kraft; gl_Position=u_pv*vec4(a_position.xyz,1.0); }",
            "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying float v_k;\nvoid main(){ gl_FragColor=vec4(0.02,0.03,0.08,v_k); }");
    private final float[] px = new float[8], pz = new float[8], hx = new float[17], hz = new float[17];
    private final Integer[] folge = new Integer[8];

    Schatten() {
        DepthShader.Config c = new DepthShader.Config();
        c.numBones = 0; c.numDirectionalLights = 0; c.numPointLights = 0; c.numSpotLights = 0;
        batch = new ModelBatch(new DepthShaderProvider(c));
    }

    /** Nach dem Zurückkehren in die App kann der Inhalt der Karte verloren sein. */
    void neu() { if (bild != null) bild.dispose(); bild = null; }

    /** Karte bei Bedarf neu zeichnen. Gibt false zurück, wenn keine Schatten fallen sollen. */
    boolean vorbereiten(GameWorld w, CityRenderer stadt, Vector3 auge, Vector3 blick, Vector3 richtung, int stufe) {
        if (stufe <= 0) return false;
        int g = stufe > 1 ? 2048 : 1024; float r = stufe > 1 ? 100 : 70;
        if (bild == null || gross != g) {
            if (bild != null) bild.dispose();
            gross = g; weit = r; mitte.x = 1e9f;
            bild = new FrameBuffer(Pixmap.Format.RGBA8888, g, g, true);
            karte.set(bild.getColorBufferTexture(), Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest, Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
        }
        // Die Mitte liegt etwas vor der Kamera, hinter mir brauche ich weniger
        v.set(auge.x + blick.x * r * .55f, 0, auge.z + blick.z * r * .55f); v.y = w.city.boden(v.x, v.z);
        int neu = stadt.bauStand(v.x, v.z, r);
        if (Vector3.dst2(v.x, 0, v.z, mitte.x, 0, mitte.z) < r * r * .03f && kartenSonne.dot(richtung) > .99985f && neu == stand) return true;
        stand = neu; mitte.set(v); sonne.set(richtung).nor(); kartenSonne.set(sonne);
        rechts.set(sonne).crs(0, 0, 1).nor(); hoch.set(rechts).crs(sonne).nor();
        // Auf ganze Bildpunkte einrasten, sonst flimmern die Kanten beim Laufen
        float schritt = 2 * r / g, a = Math.round(v.dot(rechts) / schritt) * schritt - v.dot(rechts), b = Math.round(v.dot(hoch) / schritt) * schritt - v.dot(hoch);
        cam.viewportWidth = cam.viewportHeight = 2 * r; cam.near = 1; cam.far = TIEFE;
        cam.position.set(v).mulAdd(rechts, a).mulAdd(hoch, b).mulAdd(sonne, -TIEFE * .6f);
        cam.direction.set(sonne); cam.up.set(hoch); cam.update();
        bild.begin();
        Gdx.gl.glClearColor(1, 1, 1, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        batch.begin(cam);
        stadt.schatten(batch, v.x, v.z, r + 60);
        ch.blockcity.world.Orte o = ch.blockcity.world.Orte.get(w);
        if (o != null) o.schatten(batch, v, r + 60);
        ch.blockcity.world.Winter wi = w.system(ch.blockcity.world.Winter.class);
        if (wi != null) wi.schatten(batch, v, r + 60);
        ch.blockcity.world.Tierpark tp = w.system(ch.blockcity.world.Tierpark.class);
        if (tp != null) tp.schatten(batch, v, r + 60);
        ch.blockcity.world.Ausstellung au = ch.blockcity.world.Ausstellung.get(w);
        if (au != null) au.schatten(batch, v, r + 60);
        ch.blockcity.world.Heimat he = ch.blockcity.world.Heimat.get(w);
        if (he != null) he.schatten(batch, v, r + 60);
        ch.blockcity.minigames.Minigames m = ch.blockcity.minigames.Minigames.get(w);
        if (m != null) m.freizeit.rummel.schatten(batch, v, r + 60);
        batch.end();
        bild.end();
        return true;
    }
    @Override public Matrix4 getProjViewTrans() { return cam.combined; }
    @Override public TextureDescriptor getDepthMap() { return karte; }

    /** Umriss eines Quaders samt seinem Schattenwurf auf den Boden. */
    private void quader(GameWorld w, float x, float y, float z, float yaw, float b, float l, float h, float kraft) {
        if (n + 24 > ECKEN) return;
        float s = MathUtils.sin(yaw), c = MathUtils.cos(yaw), k = Math.min(1.9f, 1 / Math.max(.2f, -sonne.y)), ox = sonne.x * k * h, oz = sonne.z * k * h;
        for (int i = 0; i < 4; i++) {
            float u = (i == 0 || i == 3 ? -b : b) / 2, q = (i < 2 ? -l : l) / 2;
            px[i] = x + u * c + q * s; pz[i] = z - u * s + q * c; px[i + 4] = px[i] + ox; pz[i + 4] = pz[i] + oz;
        }
        // Konvexe Hülle der acht Punkte
        for (int i = 0; i < 8; i++) { int j = i; Integer f = i; while (j > 0 && (px[folge[j - 1]] > px[f] || px[folge[j - 1]] == px[f] && pz[folge[j - 1]] > pz[f])) { folge[j] = folge[j - 1]; j--; } folge[j] = f; }
        int m = 0;
        for (int lauf = 0; lauf < 2; lauf++) {
            int unten = m;
            for (int i = 0; i < 8; i++) {
                int f = folge[lauf == 0 ? i : 7 - i];
                while (m >= unten + 2 && (hx[m - 1] - hx[m - 2]) * (pz[f] - hz[m - 2]) - (hz[m - 1] - hz[m - 2]) * (px[f] - hx[m - 2]) <= 0) m--;
                hx[m] = px[f]; hz[m++] = pz[f];
            }
            m--;
        }
        float mh = w.groundHeight(x, z, y + .5f);
        if (y - mh > 6) return;
        for (int i = 1; i + 1 < m; i++) { ecke(w, hx[0], hz[0], y, mh, kraft); ecke(w, hx[i], hz[i], y, mh, kraft); ecke(w, hx[i + 1], hz[i + 1], y, mh, kraft); }
    }
    private void ecke(GameWorld w, float x, float z, float y, float mh, float kraft) {
        float h = w.city.boden(x, z);
        if (Math.abs(h - mh) > 1.2f) h = mh; // auf Dächern und Brücken bleibe ich auf der Höhe der Figur
        int i = n++ * 4;
        ecken[i] = x; ecken[i + 1] = h + .075f; ecken[i + 2] = z; ecken[i + 3] = kraft;
    }

    void flache(GameWorld w, com.badlogic.gdx.graphics.PerspectiveCamera c, Vector3 richtung, float kraft) {
        if (kraft < .03f || !flach.isCompiled()) return;
        n = 0; sonne.set(richtung);
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle f = w.vehicles.get(i);
            if (f.instance == null || f.pos.dst2(c.position) > 90 * 90 || !c.frustum.sphereInFrustum(f.pos, 7)) continue;
            byte t = w.city.tileAt(f.pos.x, f.pos.z);
            if (t == ch.blockcity.city.CityMap.WATER) continue;
            boolean rad = f.width < 1.2f;
            quader(w, f.pos.x, f.pos.y, f.pos.z, f.yaw, f.width * (rad ? .5f : .96f), f.length * .96f, rad ? .9f : Math.min(2.6f, f.width * .7f), kraft);
        }
        for (int i = 0; i < w.npcs.size; i++) { Character p = w.npcs.get(i); if (p.vehicle == null && p.instance != null && !(p instanceof ch.blockcity.netz.Mitspieler m && m.moebel > 0) && p.pos.dst2(c.position) < 45 * 45 && c.frustum.sphereInFrustum(p.pos, 3)) figur(w, p, kraft); }
        if (w.player.vehicle == null && !w.player.verreist && !w.player.swimming && !w.camera.firstPerson(w) && !ch.blockcity.spass.Versteckis.unsichtbar(w, w.player)) figur(w, w.player, kraft);
        if (n == 0) return;
        netz.setVertices(ecken, 0, n * 4);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST); Gdx.gl.glDepthFunc(GL20.GL_LEQUAL); Gdx.gl.glDepthMask(false); Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        Gdx.gl.glEnable(GL20.GL_BLEND); Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        flach.bind(); flach.setUniformMatrix("u_pv", c.combined);
        netz.render(flach, GL20.GL_TRIANGLES, 0, n);
        Gdx.gl.glDepthMask(true); Gdx.gl.glDisable(GL20.GL_BLEND);
    }
    private void figur(GameWorld w, Character p, float kraft) {
        if (p.dead) quader(w, p.pos.x, p.pos.y, p.pos.z, p.yaw, .6f, 1.7f, .3f, kraft); else quader(w, p.pos.x, p.pos.y, p.pos.z, p.yaw, .55f, .32f, 1.75f, kraft);
    }

    void dispose() { batch.dispose(); netz.dispose(); flach.dispose(); if (bild != null) bild.dispose(); }
}
