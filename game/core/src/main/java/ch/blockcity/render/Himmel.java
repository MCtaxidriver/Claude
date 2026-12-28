package ch.blockcity.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;

/** Himmel mit Farbverlauf, eckiger Sonne, Klötzchenwolken und Sternen. Am Horizont bleibt die Nebelfarbe, damit ferne Häuser sauber verschwinden. */
final class Himmel {
    private static final String KOPF = "#ifdef GL_ES\n#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n#endif\n";
    private static final String VERT = "attribute vec4 a_position;\nuniform mat4 u_inv;\nvarying vec3 v_dir;\nvoid main(){ vec4 a=u_inv*vec4(a_position.xy,1.0,1.0); vec4 b=u_inv*vec4(a_position.xy,-1.0,1.0); v_dir=a.xyz/a.w-b.xyz/b.w; gl_Position=vec4(a_position.xy,0.0,1.0); }";
    private static final String FRAG = KOPF + "varying vec3 v_dir;\nuniform vec3 u_rand; uniform vec3 u_sonne; uniform vec3 u_sonnenfarbe; uniform vec4 u_werte; uniform vec2 u_wind;\n"
            + "float h(vec2 p){ vec3 q=fract(vec3(p.xyx)*0.1031); q+=dot(q,q.yzx+33.33); return fract((q.x+q.y)*q.z); }\n"
            + "float n(vec2 p){ vec2 i=floor(p); vec2 f=fract(p); f=f*f*(3.0-2.0*f); return mix(mix(h(i),h(i+vec2(1.0,0.0)),f.x),mix(h(i+vec2(0.0,1.0)),h(i+vec2(1.0,1.0)),f.x),f.y); }\n"
            + "float wolke(vec2 z){ return n(z*0.13)*0.62+n(z*0.31+7.0)*0.38; }\n"
            + "void main(){\n vec3 d=normalize(v_dir); float y=max(d.y,0.0);\n float nacht=u_werte.x, grau=u_werte.y, sicht=u_werte.z;\n"
            + " vec3 oben=u_rand*mix(vec3(0.42,0.66,0.93),vec3(0.45,0.5,0.7),nacht); oben=mix(oben,u_rand*0.8,grau);\n vec3 c=mix(u_rand,oben,smoothstep(0.03,0.62,y));\n"
            // Schein um die Sonne und die Sonne selber als Quadrat
            + " float s=dot(d,u_sonne); c+=u_sonnenfarbe*(pow(max(s,0.0),7.0)*0.18+pow(max(s,0.0),90.0)*0.35)*(1.0-grau)*sicht;\n"
            + " vec3 r=normalize(cross(vec3(0.0,1.0,0.0),u_sonne)); vec3 o=cross(u_sonne,r); vec2 q=abs(vec2(dot(d,r),dot(d,o)))/max(s,0.001);\n float scheibe=s>0.0?1.0-smoothstep(0.052,0.055,max(q.x,q.y)):0.0; c=mix(c,mix(vec3(1.0,0.97,0.82),vec3(0.86,0.9,1.0),nacht),scheibe*(1.0-grau)*sicht*smoothstep(-0.02,0.03,d.y));\n"
            // Sterne
            + " if(nacht>0.02&&y>0.02){ vec2 g=d.xz/(1.0+d.y)*95.0; vec2 z=floor(g); float st=step(0.986,h(z+3.0)); vec2 f=abs(fract(g)-0.5); st*=1.0-step(0.16+0.1*h(z),max(f.x,f.y)); c+=vec3(0.85,0.9,1.0)*st*nacht*(1.0-grau)*sicht*smoothstep(0.02,0.25,y)*(0.4+0.6*h(z+9.0)); }\n"
            // Wolken in Zellen, unten etwas dunkler als an der Sonnenseite
            + " if(d.y>0.035){ vec2 p=d.xz/d.y*15.0+u_wind; vec2 z=floor(p); float w=wolke(z); float schwelle=u_werte.w; float a=smoothstep(schwelle,schwelle+0.02,w); float licht=wolke(z+normalize(u_sonne.xz+vec2(0.001))*2.0);\n"
            + "  vec3 hell=mix(mix(vec3(1.0),u_rand,0.18),vec3(0.13,0.15,0.24),nacht); hell=mix(hell,u_rand*0.88,grau); hell*=1.0-0.16*smoothstep(schwelle,schwelle+0.12,licht);\n  c=mix(c,hell,a*0.85*smoothstep(0.035,0.2,d.y)*sicht); }\n"
            + " gl_FragColor=vec4(c,1.0); }";
    private final Mesh netz = new Mesh(true, 3, 0, new VertexAttribute(1, 2, "a_position"));
    private final ShaderProgram shader = new ShaderProgram(VERT, FRAG);
    private float wind; boolean nochmal;

    Himmel() {
        netz.setVertices(new float[]{-1, -1, 3, -1, -1, 3});
        if (!shader.isCompiled()) Gdx.app.error("Himmel", shader.getLog());
    }

    /** @param sicht 1 im Freien bei klarem Wetter, gegen 0 im Nebel */
    void zeichnen(PerspectiveCamera c, Color rand, Vector3 sonne, Color farbe, float nacht, float grau, float sicht) {
        if (!shader.isCompiled()) return;
        if (!nochmal) wind += Gdx.graphics.getDeltaTime() * .12f;
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST); Gdx.gl.glDepthMask(false); Gdx.gl.glDisable(GL20.GL_CULL_FACE); Gdx.gl.glDisable(GL20.GL_BLEND);
        shader.bind();
        shader.setUniformMatrix("u_inv", c.invProjectionView);
        shader.setUniformf("u_rand", rand.r, rand.g, rand.b);
        shader.setUniformf("u_sonne", sonne);
        shader.setUniformf("u_sonnenfarbe", farbe.r, farbe.g, farbe.b);
        shader.setUniformf("u_werte", nacht, grau, sicht, .6f - .28f * grau);
        shader.setUniformf("u_wind", wind + c.position.x * .004f, c.position.z * .004f);
        netz.render(shader, GL20.GL_TRIANGLES);
        Gdx.gl.glDepthMask(true); Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
    }
    void dispose() { netz.dispose(); shader.dispose(); }
}
