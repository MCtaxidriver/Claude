package ch.blockcity.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Der letzte Schliff über dem fertigen Bild, wie bei einer Kamera: glatte Kanten, ein Schein um alles Helle,
 * Sonnenstrahlen zwischen den Häusern, etwas Kontrast und dunklere Ecken. Anzeigen und Knöpfe kommen erst danach und bleiben scharf.
 */
final class Nachbild {
    private static final String KOPF = "#ifdef GL_ES\nprecision mediump float;\n#define HOCH highp\n#else\n#define HOCH\n#endif\nvarying HOCH vec2 v_uv;\nuniform sampler2D u_bild;\n";
    private static final String VERT = "attribute vec4 a_position;\nvarying vec2 v_uv;\nvoid main(){ v_uv=a_position.xy*0.5+0.5; gl_Position=vec4(a_position.xy,0.0,1.0); }";
    /** Das Helle herausnehmen. */
    private static final String HELL = KOPF + "uniform HOCH vec2 u_pixel; uniform vec2 u_grenze;\nvoid main(){ vec3 c=(texture2D(u_bild,v_uv+u_pixel).rgb+texture2D(u_bild,v_uv-u_pixel).rgb+texture2D(u_bild,v_uv+vec2(u_pixel.x,-u_pixel.y)).rgb+texture2D(u_bild,v_uv+vec2(-u_pixel.x,u_pixel.y)).rgb)*0.25; float l=dot(c,vec3(0.35,0.5,0.15)); gl_FragColor=vec4(c*smoothstep(u_grenze.x,u_grenze.y,l),1.0); }";
    private static final String WEICH = KOPF + "uniform HOCH vec2 u_pixel;\nvoid main(){ vec3 c=texture2D(u_bild,v_uv).rgb*0.227; c+=(texture2D(u_bild,v_uv+u_pixel*1.385).rgb+texture2D(u_bild,v_uv-u_pixel*1.385).rgb)*0.316; c+=(texture2D(u_bild,v_uv+u_pixel*3.231).rgb+texture2D(u_bild,v_uv-u_pixel*3.231).rgb)*0.0703; gl_FragColor=vec4(c,1.0); }";
    /** Strahlen: vom Bildpunkt zur Sonne wandern und den hellen Himmel aufsammeln. Häuser davor lassen dunkle Streifen. */
    private static final String STRAHL = KOPF + "uniform HOCH vec2 u_sonne; uniform float u_seite;\nvoid main(){ HOCH vec2 s=(u_sonne-v_uv)/14.0; HOCH vec2 p=v_uv; vec3 c=vec3(0.0); float k=1.0; for(int i=0;i<14;i++){ p+=s; vec3 t=texture2D(u_bild,p).rgb; vec2 d=(p-u_sonne)*vec2(u_seite,1.0); c+=t*smoothstep(0.62,0.95,dot(t,vec3(0.4,0.4,0.2)))*max(1.0-dot(d,d)*5.0,0.0)*k; k*=0.94; } gl_FragColor=vec4(c/9.0,1.0); }";
    private static final String FERTIG = KOPF + "uniform sampler2D u_schein; uniform sampler2D u_weit; uniform float u_nacht; uniform sampler2D u_strahlen; uniform HOCH vec2 u_pixel; uniform vec4 u_mass; uniform vec3 u_sonnenfarbe;\n"
            + "void main(){\n vec3 w=vec3(0.3,0.59,0.11); vec3 m=texture2D(u_bild,v_uv).rgb;\n float a=dot(texture2D(u_bild,v_uv+vec2(-u_pixel.x,-u_pixel.y)).rgb,w),b=dot(texture2D(u_bild,v_uv+vec2(u_pixel.x,-u_pixel.y)).rgb,w),c=dot(texture2D(u_bild,v_uv+vec2(-u_pixel.x,u_pixel.y)).rgb,w),d=dot(texture2D(u_bild,v_uv+u_pixel).rgb,w),e=dot(m,w);\n"
            + " float lo=min(e,min(min(a,b),min(c,d))),hi=max(e,max(max(a,b),max(c,d)));\n"
            + " if(hi-lo>0.06){ HOCH vec2 r=vec2(-((a+b)-(c+d)),(a+c)-(b+d)); float klein=1.0/(min(abs(r.x),abs(r.y))+max((a+b+c+d)*0.03125,0.0078)); r=clamp(r*klein,-6.0,6.0)*u_pixel;\n"
            + "  vec3 x=0.5*(texture2D(u_bild,v_uv-r*0.1667).rgb+texture2D(u_bild,v_uv+r*0.1667).rgb); vec3 y=x*0.5+0.25*(texture2D(u_bild,v_uv-r*0.5).rgb+texture2D(u_bild,v_uv+r*0.5).rgb); float l=dot(y,w); m=l<lo||l>hi?x:y; }\n"
            + " m+=texture2D(u_schein,v_uv).rgb*u_mass.x+texture2D(u_weit,v_uv).rgb*u_mass.x*0.7+texture2D(u_strahlen,v_uv).rgb*u_sonnenfarbe*u_mass.y;\n"
            // Kontrast als S-Kurve, etwas mehr Farbe, Lichter warm und Schatten kühl
            + " m=min(m*1.06,vec3(1.35)); m=m/(1.0+max(m-0.9,0.0)*0.6); m=mix(m,m*m*(3.0-2.0*m),u_mass.z); float g=dot(m,w); m=mix(vec3(g),m,1.03); m+=(g-0.45)*vec3(0.035,0.008,-0.035); m+=u_nacht*(vec3(-0.006,0.004,0.028)*(1.0-smoothstep(0.0,0.35,g))+vec3(0.05,0.018,-0.03)*smoothstep(0.35,0.9,g));\n"
            + " vec2 q=v_uv-0.5; m*=1.0-u_mass.w*dot(q,q)*1.3;\n gl_FragColor=vec4(m,1.0); }";

    private final Mesh netz = new Mesh(true, 3, 0, new VertexAttribute(1, 2, "a_position"));
    private final ShaderProgram hell = p(HELL), weich = p(WEICH), strahl = p(STRAHL), fertig = p(FERTIG);
    private Texture kopie; private FrameBuffer a, b, s, wa, wb; private final Vector3 v = new Vector3(); private float strahlen;
    private static ShaderProgram p(String f) { ShaderProgram x = new ShaderProgram(VERT, f); if (!x.isCompiled()) Gdx.app.error("Nachbild", x.getLog()); return Nass.ablegen(x); }
    Nachbild() { netz.setVertices(new float[]{-1, -1, 3, -1, -1, 3}); }
    void neu() { if (kopie != null) kopie.dispose(); if (a != null) { a.dispose(); b.dispose(); s.dispose(); wa.dispose(); wb.dispose(); } kopie = null; a = b = s = wa = wb = null; }

    private static FrameBuffer flaeche(int w, int h) { FrameBuffer f = new FrameBuffer(Pixmap.Format.RGB888, Math.max(8, w), Math.max(8, h), false); f.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear); f.getColorBufferTexture().setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge); return f; }

    /** @param sonne Richtung zur Sonne, @param kraft wie stark sie scheint, 0 bei Wolken und in Räumen, @param nacht 0 bis 1 */
    void zeichnen(PerspectiveCamera cam, Vector3 sonne, Color farbe, float kraft, float nacht) {
        if (!fertig.isCompiled() || !hell.isCompiled() || !weich.isCompiled() || !strahl.isCompiled()) return;
        int w = Gdx.graphics.getBackBufferWidth(), h = Gdx.graphics.getBackBufferHeight(); if (w < 16 || h < 16) return;
        if (kopie == null || kopie.getWidth() != w || kopie.getHeight() != h) {
            neu(); Pixmap p = new Pixmap(w, h, Pixmap.Format.RGBA8888); kopie = new Texture(p); p.dispose(); kopie.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear); kopie.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
            a = flaeche(w / 6, h / 6); b = flaeche(w / 6, h / 6); s = flaeche(w / 6, h / 6); wa = flaeche(w / 20, h / 20); wb = flaeche(w / 20, h / 20);
        }
        kopie.bind(0); Gdx.gl.glCopyTexSubImage2D(GL20.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST); Gdx.gl.glDepthMask(false); Gdx.gl.glDisable(GL20.GL_CULL_FACE); Gdx.gl.glDisable(GL20.GL_BLEND);
        float px = 1f / a.getWidth(), py = 1f / a.getHeight();
        a.begin(); hell.bind(); hell.setUniformi("u_bild", 0); hell.setUniformf("u_pixel", px * .3f, py * .3f); hell.setUniformf("u_grenze", MathUtils.lerp(.8f, .42f, nacht), MathUtils.lerp(1.05f, .85f, nacht)); netz.render(hell, GL20.GL_TRIANGLES); a.end();
        for (int i = 1; i <= 2; i++) {
            b.begin(); weich.bind(); a.getColorBufferTexture().bind(0); weich.setUniformi("u_bild", 0); weich.setUniformf("u_pixel", px * i, 0f); netz.render(weich, GL20.GL_TRIANGLES); b.end();
            a.begin(); weich.bind(); b.getColorBufferTexture().bind(0); weich.setUniformi("u_bild", 0); weich.setUniformf("u_pixel", 0f, py * i); netz.render(weich, GL20.GL_TRIANGLES); a.end();
        }
        // Dasselbe noch einmal viel kleiner: ein weiter, weicher Schein um den engen herum
        float qx = 1f / wa.getWidth(), qy = 1f / wa.getHeight(); wa.begin(); weich.bind(); a.getColorBufferTexture().bind(0); weich.setUniformi("u_bild", 0); weich.setUniformf("u_pixel", px * 1.2f, py * 1.2f); netz.render(weich, GL20.GL_TRIANGLES); wa.end();
        for (int i = 1; i <= 2; i++) {
            wb.begin(); weich.bind(); wa.getColorBufferTexture().bind(0); weich.setUniformi("u_bild", 0); weich.setUniformf("u_pixel", qx * i, 0f); netz.render(weich, GL20.GL_TRIANGLES); wb.end();
            wa.begin(); weich.bind(); wb.getColorBufferTexture().bind(0); weich.setUniformi("u_bild", 0); weich.setUniformf("u_pixel", 0f, qy * i); netz.render(weich, GL20.GL_TRIANGLES); wa.end();
        }
        // Nur wenn die Sonne vor der Kamera steht
        float vorn = sonne.dot(cam.direction); v.set(cam.position).mulAdd(sonne, 100).prj(cam.combined); float sx = v.x * .5f + .5f, sy = v.y * .5f + .5f, rand = vorn <= .1f ? 0 : MathUtils.clamp(1.5f - Math.max(Math.abs(v.x), Math.abs(v.y)), 0, 1);
        strahlen += (kraft * rand - strahlen) * Math.min(1, Gdx.graphics.getDeltaTime() * 6); boolean st = strahlen > .02f && vorn > .1f;
        if (st) { s.begin(); strahl.bind(); kopie.bind(0); strahl.setUniformi("u_bild", 0); strahl.setUniformf("u_sonne", sx, sy); strahl.setUniformf("u_seite", w / (float) h); netz.render(strahl, GL20.GL_TRIANGLES); s.end(); }
        com.badlogic.gdx.graphics.glutils.HdpiUtils.glViewport(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        fertig.bind(); wa.getColorBufferTexture().bind(3); s.getColorBufferTexture().bind(2); a.getColorBufferTexture().bind(1); kopie.bind(0);
        fertig.setUniformi("u_bild", 0); fertig.setUniformi("u_schein", 1); fertig.setUniformi("u_strahlen", 2); fertig.setUniformi("u_weit", 3); fertig.setUniformf("u_nacht", nacht); fertig.setUniformf("u_pixel", 1f / w, 1f / h); fertig.setUniformf("u_mass", MathUtils.lerp(.22f, .5f, nacht), st ? strahlen * .5f : 0, MathUtils.lerp(.14f, .08f, nacht), .18f); fertig.setUniformf("u_sonnenfarbe", farbe.r + .25f, farbe.g + .2f, farbe.b + .15f);
        netz.render(fertig, GL20.GL_TRIANGLES);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0); Gdx.gl.glDepthMask(true); Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
    }
    void dispose() { neu(); netz.dispose(); hell.dispose(); weich.dispose(); strahl.dispose(); fertig.dispose(); }
}
