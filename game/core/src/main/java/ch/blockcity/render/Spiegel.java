package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.RenderableProvider;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.FrameBufferCubemap;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/**
 * Echte Spiegelbilder. Für Wasser und nasse Strassen zeichne ich die Stadt klein und von unten gesehen noch einmal,
 * für den Lack der Autos eine Seite eines Würfels rund um die Kamera pro Bild. Beides nur, wenn man es auch sieht.
 */
final class Spiegel {
    /** Der Zeichner merkt sich, was ausser der Stadt im Bild war. Im Spiegelbild kommen dieselben Autos, Leute und Schiffe noch einmal. */
    static final class Zeichner extends ModelBatch {
        final Array<ModelInstance> gemerkt = new Array<>(false, 256); final Array<Environment> licht = new Array<>(false, 256); final Array<Matrix4> lage = new Array<>(false, 256); boolean merken;
        /** Dasselbe Modell kann mehrmals an verschiedenen Orten stehen, darum merke ich mir den Ort dazu. */
        void leer() { gemerkt.clear(); licht.clear(); merken = false; }
        Zeichner(com.badlogic.gdx.graphics.g3d.utils.ShaderProvider p) { super(p, new ShaderSorter()); }
        @Override public void render(RenderableProvider r, Environment e) { if (merken && r instanceof ModelInstance m) { int i = gemerkt.size; if (lage.size <= i) lage.add(new Matrix4()); lage.get(i).set(m.transform); gemerkt.add(m); licht.add(e); ch.blockcity.spass.Wiederholung.merke(m); } super.render(r, e); }
    }
    interface Szene { void himmel(PerspectiveCamera c); void stadt(PerspectiveCamera c, float weit, float nah); }

    private FrameBuffer bild; private FrameBufferCubemap wuerfel;
    private final PerspectiveCamera unten = new PerspectiveCamera(), rund = new PerspectiveCamera(90, 1, 1);
    private int zuletztU, zuletztW; private final Vector3 altOrt = new Vector3(), altBlick = new Vector3();
    /** Im kleinen Würfel sieht man die Fernsicht nicht, dort lasse ich sie weg. */
    boolean ohneFern;
    private final Matrix4 alt = new Matrix4(), sicht = new Matrix4(), hilf = new Matrix4(); private final Vector3 v = new Vector3(), v2 = new Vector3();
    private FrameBuffer rueckB; private boolean rueckDa; private final PerspectiveCamera rund2 = new PerspectiveCamera();
    /** Der Blick nach hinten für die Rückspiegel, oder null. */
    Texture hinten() { return rueckDa && rueckB != null ? rueckB.getColorBufferTexture() : null; }
    private Texture leer; private Cubemap leerW;
    private boolean zeichnet; private float an, ebene, warte, anW; private boolean wasser; private int takt, seite, seiten;

    /** Nach dem Zurückkehren in die App sind die Bilder verloren. */
    void neu() { if (rueckB != null) rueckB.dispose(); rueckB = null; rueckDa = false; if (bild != null) bild.dispose(); if (wuerfel != null) wuerfel.dispose(); bild = null; wuerfel = null; seiten = 0; an = anW = 0; }

    void setzen(ShaderProgram s, com.badlogic.gdx.graphics.g3d.utils.RenderContext k, Camera c) {
        if (leer == null) { Pixmap p = new Pixmap(1, 1, Pixmap.Format.RGB888); leer = new Texture(p); leerW = new Cubemap(p, p, p, p, p, p); p.dispose(); }
        boolean da = !zeichnet && an > .01f && bild != null, w = !zeichnet && anW > .01f && wuerfel != null;
        s.setUniformf("u_spiegelAn", da ? an : 0, ebene - c.position.y, w ? anW : 0);
        if (s.hasUniform("u_spiegel")) s.setUniformi("u_spiegel", k.textureBinder.bind(da ? bild.getColorBufferTexture() : leer));
        if (s.hasUniform("u_wuerfel")) s.setUniformi("u_wuerfel", k.textureBinder.bind(w ? wuerfel.getColorBufferTexture() : leerW));
        if (da) s.setUniformMatrix("u_spiegelMat", hilf.set(sicht).translate(c.position));
    }

    private boolean wasserImBild(GameWorld w, PerspectiveCamera c) {
        int cx = CityMap.cellOf(c.position.x), cz = CityMap.cellOf(c.position.z);
        for (int r = 0; r <= 24; r += r < 6 ? 1 : 3) for (int i = -r; i <= r; i += r < 6 ? 1 : 3) for (int k = 0; k < 4; k++) {
            int x = cx + (k == 0 ? i : k == 1 ? i : k == 2 ? -r : r), z = cz + (k == 0 ? -r : k == 1 ? r : i); if (w.city.tile(x, z) != CityMap.WATER) continue;
            if (c.frustum.sphereInFrustum(CityMap.cellCenter(x), -.6f, CityMap.cellCenter(z), 6)) return true;
        }
        return false;
    }

    void zeichnen(GameWorld w, Zeichner b, Environment env, PerspectiveCamera c, Szene s, float dt, float naesse) {
        int stufe = ch.blockcity.ui.Settings.effekte(); takt++;
        boolean geht = stufe > 0 && !WorldRenderer.sparen && c.position.y < 140 && c.position.y > -.3f;
        if (!geht) { rueckDa = false; an = Math.max(0, an - dt * 3); anW = Math.max(0, anW - dt * 3); return; }
        if ((warte -= dt) <= 0) { warte = .4f; wasser = wasserImBild(w, c); }
        naesse = Math.max(naesse, Nass.tau); boolean nass = naesse > .15f; float boden = w.city.boden(w.player.pos.x, w.player.pos.z);
        boolean soll = wasser || nass && Math.abs(boden - w.player.pos.y) < 3 && c.position.y - boden < 40;
        // Bei Regen spiegelt die Strasse, sonst das Wasser. Ein Bild hat nur eine Ebene
        float ziel = nass && boden > -.3f && w.city.tileAt(w.player.pos.x, w.player.pos.z) != CityMap.WATER ? boden + .02f : -.6f;
        if (Math.abs(ziel - ebene) > .4f) an = 0; if (soll) ebene = ziel;
        an = soll ? Math.min(1, an + dt * 2.5f) : Math.max(0, an - dt * 2.5f);
        com.badlogic.gdx.graphics.g3d.environment.ShadowMap schatten = env.shadowMap; env.shadowMap = null; zeichnet = true;
        // Stehe ich still, ändert sich im Spiegelbild fast nichts. Dann zeichne ich es seltener und spare damit am meisten Zeit
        float ruhig = c.position.dst2(altOrt) + 40 * c.direction.dst2(altBlick); boolean still = ruhig < .0004f; int alleN = (stufe > 1 ? 2 : 3) * (still ? 3 : 1); altOrt.set(c.position); altBlick.set(c.direction);
        boolean dran = soll && takt - zuletztU >= alleN;
        if (dran && c.position.y > ebene + .2f) {
            int bw = Math.max(64, Gdx.graphics.getBackBufferWidth() / (stufe > 1 ? 3 : 4)), bh = Math.max(64, Gdx.graphics.getBackBufferHeight() / (stufe > 1 ? 3 : 4));
            if (bild == null || bild.getWidth() != bw || bild.getHeight() != bh) { if (bild != null) bild.dispose(); bild = new FrameBuffer(Pixmap.Format.RGB888, bw, bh, true); bild.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear); bild.getColorBufferTexture().setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge); }
            unten.fieldOfView = c.fieldOfView; unten.viewportWidth = c.viewportWidth; unten.viewportHeight = c.viewportHeight; unten.near = Math.max(.3f, c.near); unten.far = c.far;
            unten.position.set(c.position.x, 2 * ebene - c.position.y, c.position.z); unten.direction.set(c.direction.x, -c.direction.y, c.direction.z); unten.up.set(-c.up.x, c.up.y, -c.up.z); unten.update();
            zuletztU = takt; bild.begin(); Gdx.gl.glClearColor(.5f, .6f, .7f, 1); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT); s.himmel(unten);
            b.merken = false; b.begin(unten); s.stadt(unten, stufe > 1 ? 330 : 220, stufe > 1 ? 130 : 70);
            for (int i = 0; i < b.gemerkt.size; i++) { ModelInstance m = b.gemerkt.get(i); Matrix4 l = b.lage.get(i); l.getTranslation(v); if (v.len2() > 1 && v.dst2(c.position) > 130 * 130) continue; alt.set(m.transform); m.transform.set(l); b.render(m, b.licht.get(i)); m.transform.set(alt); }
            b.end(); bild.end(); sicht.set(unten.combined);
        }
        // In der Ego-Sicht sehe ich den eigenen Lack kaum, dafür den Rückspiegel
        Cockpit.Sitz sitz = w.camera.firstPerson(w) ? Cockpit.sitz(w.player.vehicle) : null; boolean rueck = sitz != null && (sitz.art == Cockpit.AUTO || sitz.art == Cockpit.LASTER || sitz.art == Cockpit.TOEFF || sitz.art == Cockpit.PANZER);
        if (!rueck) rueckDa = false; else if (takt % (stufe > 1 ? 2 : 3) == 1) {
            if (rueckB == null) { rueckB = new FrameBuffer(Pixmap.Format.RGB888, stufe > 1 ? 384 : 256, stufe > 1 ? 112 : 80, true); rueckB.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear); }
            ch.blockcity.entity.Vehicle ich = w.player.vehicle; v.set(ich.forwardX(), 0, ich.forwardZ()); rund2.viewportWidth = rueckB.getWidth(); rund2.viewportHeight = rueckB.getHeight(); rund2.fieldOfView = 27; rund2.near = .4f; rund2.far = 260;
            rund2.position.set(ich.pos).mulAdd(v, -ich.length * .5f + .1f).add(0, sitz.y + .1f, 0); rund2.direction.set(-v.x, -.075f, -v.z).nor(); rund2.up.set(0, 1, 0); rund2.update();
            rueckB.begin(); Gdx.gl.glClearColor(.4f, .5f, .6f, 1); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT); s.himmel(rund2); b.merken = false; b.begin(rund2); s.stadt(rund2, stufe > 1 ? 260 : 180, stufe > 1 ? 110 : 60);
            for (ch.blockcity.entity.Vehicle f : w.vehicles) if (f != ich && f.instance != null && f.pos.dst2(rund2.position) < 95 * 95 && rund2.frustum.sphereInFrustum(f.pos, Math.max(4, f.length))) { f.syncInstance(); b.render(f.instance, env); }
            b.end(); rueckB.end(); rueckDa = true;
        }
        // Eine Seite des Würfels für die Autos
        // Der Würfel für den Lack darf nachhinken: je schneller ich fahre, desto öfter kommt eine neue Seite. Nie im selben Bild wie das Spiegelbild
        float weg = w.player.vehicle == null ? w.player.vel.len() : Math.abs(w.player.vehicle.speed); int alleW = seiten < 6 ? 1 : (stufe > 1 ? 3 : 6) + (weg < 1 ? 9 : weg < 12 ? 3 : 0);
        if (!rueck && !dran && takt - zuletztW >= alleW) { zuletztW = takt; ohneFern = true;
            if (wuerfel == null) { wuerfel = new FrameBufferCubemap(Pixmap.Format.RGB888, stufe > 1 ? 128 : 64, stufe > 1 ? 128 : 64, true); wuerfel.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear); }
            v.set(w.player.pos).add(0, 1.6f, 0); Cubemap.CubemapSide q = Cubemap.CubemapSide.values()[seite];
            rund.viewportWidth = rund.viewportHeight = wuerfel.getWidth(); rund.near = 2.6f; rund.far = c.far; rund.position.set(v); rund.direction.set(q.getDirection(v2)); rund.up.set(q.getUp(v2)); rund.update();
            wuerfel.begin(); Gdx.gl.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, q.glEnum, wuerfel.getColorBufferTexture().getTextureObjectHandle(), 0);
            Gdx.gl.glClearColor(.3f, .3f, .3f, 1); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT); s.himmel(rund);
            b.merken = false; b.begin(rund); s.stadt(rund, 200, 45); b.end(); wuerfel.end();
            ohneFern = false; seite = (seite + 1) % 6; if (seiten < 6) seiten++;
        }
        anW = seiten >= 6 ? Math.min(1, anW + dt * 2) : 0;
        zeichnet = false; env.shadowMap = schatten;
    }
    void dispose() { neu(); if (leer != null) { leer.dispose(); leerW.dispose(); } }
}
