package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.weather.WeatherSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Regen und Schnee, die wirklich in der Welt fallen. Die Tropfen stehen in einem Kasten um die Kamera, der sich endlos wiederholt, darum bleibt jeder
 * an seinem Ort, wenn ich mich drehe oder fahre. Eine kleine Höhenkarte sagt, wo Dächer sind: Darunter bleibt es trocken. Laternen und
 * Scheinwerfer beleuchten jeden Tropfen. Am Boden spritzt es, und um jede Lampe steht ein Lichtkegel.
 */
final class Niederschlag {
    private static final int TROPFEN = 5200, KARTE = 64, SPRITZER = 220, KEGEL = 26;
    private static final String KOPF = "#ifdef GL_ES\n#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n#endif\n";
    /** a_platz: Zufallsort im Kasten, a_ecke: Ecke und zwei Zufallszahlen. Alles relativ zur Kamera. */
    private static final String VERT = "attribute vec3 a_platz;\nattribute vec4 a_ecke;\nuniform mat4 u_pv; uniform vec3 u_kasten; uniform vec3 u_versatz; uniform vec3 u_tempo; uniform vec4 u_art; uniform vec3 u_rechts; uniform vec3 u_oben; uniform vec3 u_grund; uniform float u_zeit; uniform vec3 u_kamera;\n"
            + "varying vec2 v_uv; varying vec4 v_farbe; varying vec3 v_ort; varying float v_form;\n" + Licht.funktion("")
            + "void main(){\n vec3 p=mod(a_platz*u_kasten+u_versatz*(1.0+(a_ecke.z-0.5)*u_art.w),u_kasten)-u_kasten*0.5;\n float d=length(p); float weit=length(p/(u_kasten*0.5)); float da=(1.0-smoothstep(0.72,1.0,weit))*smoothstep(0.5,1.6,d);\n vec3 q; v_form=a_ecke.w;\n"
            // Regen: ein Strich in Flugrichtung, so lang wie der Tropfen in einem Augenblick fliegt. Schnee: ein kleines Quadrat, das taumelt
            + " if(u_art.x<0.5){ vec3 r=normalize(u_tempo); vec3 s=cross(r,p/max(d,0.01)); s/=max(length(s),0.001); float breit=(0.007+0.0016*d)*(0.7+0.6*a_ecke.w); q=p+s*a_ecke.x*breit+u_tempo*(a_ecke.y*0.5+0.5)*u_art.y*(0.7+0.6*a_ecke.z); }\n"
            + " else { float t=u_zeit*(0.6+a_ecke.w)+a_ecke.z*40.0; p+=vec3(sin(t),0.35*sin(t*1.7),cos(t*0.8+1.0))*0.38; float g=(0.032+0.04*a_ecke.w*a_ecke.w)*(1.0+0.02*d); float w=t*0.7; vec2 e=vec2(a_ecke.x*cos(w)-a_ecke.y*sin(w),a_ecke.x*sin(w)+a_ecke.y*cos(w)); q=p+(u_rechts*e.x+u_oben*e.y)*g; }\n"
            + " v_ort=p+u_kamera; v_uv=a_ecke.xy*0.5+0.5; vec3 l=u_grund+lampenlicht(p,vec3(0.0,1.0,0.0))*u_art.z;\n v_farbe=vec4(l,da); gl_Position=u_pv*vec4(q,1.0); }";
    private static final String FRAG = KOPF + "varying vec2 v_uv; varying vec4 v_farbe; varying vec3 v_ort; varying float v_form;\nuniform sampler2D u_karte; uniform vec4 u_art; uniform float u_deck;\n"
            + "void main(){ vec4 h=texture2D(u_karte,v_ort.xz/64.0); float dach=(h.r*255.0*256.0+h.g*255.0)/64.0-64.0; if(v_ort.y<dach) discard;\n float a;\n"
            + " if(u_art.x<0.5){ float m=1.0-abs(v_uv.x*2.0-1.0); a=m*smoothstep(0.0,0.7,v_uv.y)*(1.0-smoothstep(0.9,1.0,v_uv.y)); }\n"
            // Flocke auf einem Raster von sieben mal sieben Klötzchen, drei Formen
            + " else { vec2 z=abs(floor(v_uv*7.0)-3.0); float x=max(z.x,z.y),y=min(z.x,z.y); float f=v_form<0.4?step(x+y,2.5):v_form<0.75?max(step(y,0.5),step(abs(z.x-z.y),0.5)*step(x,2.5)):max(step(y,0.5)*step(x,3.5),step(x,1.5)); a=f*0.95; }\n"
            + " a*=v_farbe.a*u_deck; if(a<0.01) discard; gl_FragColor=vec4(v_farbe.rgb,a); }";
    private static final String VERT2 = "attribute vec3 a_position;\nattribute vec4 a_wert;\nattribute vec3 a_farbe;\nuniform mat4 u_pv; varying vec4 v_wert; varying vec3 v_farbe;\nvoid main(){ v_wert=a_wert; v_farbe=a_farbe; gl_Position=u_pv*vec4(a_position,1.0); }";
    /** a_wert: Ort in der Fläche, Kraft, Art. 0 Schein um die Lampe, 1 Lichtkegel, 2 Spritzer, 3 Ring auf dem Boden */
    private static final String FRAG2 = KOPF + "varying vec4 v_wert; varying vec3 v_farbe;\nvoid main(){ float a; vec2 p=v_wert.xy; if(v_wert.w<0.5){ float d=max(1.0-length(p),0.0); a=d*d*d; } else if(v_wert.w<1.5){ float b=max(1.0-abs(p.x)/max(mix(1.0,0.12,p.y),0.01),0.0); a=b*b*(3.0-2.0*b)*p.y*p.y*(1.0-smoothstep(0.93,1.0,p.y)*0.5); } else if(v_wert.w<2.5) a=(1.0-smoothstep(0.55,1.0,max(abs(p.x),abs(p.y)))); else { float l=length(p); a=max(1.0-abs(l-0.8)*6.0,0.0); } gl_FragColor=vec4(v_farbe,a*v_wert.z); }";

    private final ShaderProgram fall = p(VERT, FRAG), schein = p(VERT2, FRAG2);
    private final Mesh tropfen = new Mesh(true, TROPFEN * 6, 0, new VertexAttribute(1, 3, "a_platz"), new VertexAttribute(32, 4, "a_ecke"));
    private final Mesh flaechen = new Mesh(false, (SPRITZER * 2 + KEGEL * 2 + 12) * 6, 0, new VertexAttribute(1, 3, "a_position"), new VertexAttribute(32, 4, "a_wert"), new VertexAttribute(32, 3, "a_farbe", 1));
    private final float[] ecken = new float[(SPRITZER * 2 + KEGEL * 2 + 12) * 6 * 10]; private int n;
    private final float[] hoehe = new float[KARTE * KARTE]; private final int[] zelle = new int[KARTE * KARTE]; private Pixmap bild; private Texture karte; private int lauf;
    private final float[] sx = new float[SPRITZER], sy = new float[SPRITZER], sz = new float[SPRITZER], st = new float[SPRITZER];
    private final Vector3 wind = new Vector3(), versatz = new Vector3(), tempo = new Vector3(), letzte = new Vector3(), kamTempo = new Vector3(), rechts = new Vector3(), oben = new Vector3(); private final com.badlogic.gdx.math.Matrix4 pv = new com.badlogic.gdx.math.Matrix4();
    private static final com.badlogic.gdx.utils.Array<float[]> TUERME = new com.badlogic.gdx.utils.Array<>(); private static com.badlogic.gdx.utils.Array<CityMap.Building> stadt;
    static void turm(float x, float y, float z) { for (float[] t : TUERME) if (Math.abs(t[0] - x) < 2 && Math.abs(t[2] - z) < 2) return; TUERME.add(new float[]{x, y, z}); }
    private float zeit, stark, anteil; private final Color licht = new Color();

    private static ShaderProgram p(String v, String f) { ShaderProgram s = new ShaderProgram(v, f); if (!s.isCompiled()) Gdx.app.error("Niederschlag", s.getLog()); return Nass.ablegen(s); }
    Niederschlag() {
        java.util.Random r = new java.util.Random(5); float[] e = new float[TROPFEN * 6 * 7]; int k = 0; int[] ex = {-1, 1, 1, -1, 1, -1}, ey = {-1, -1, 1, -1, 1, 1};
        for (int i = 0; i < TROPFEN; i++) { float x = r.nextFloat(), y = r.nextFloat(), z = r.nextFloat(), a = r.nextFloat(), b = r.nextFloat(); for (int j = 0; j < 6; j++) { e[k++] = x; e[k++] = y; e[k++] = z; e[k++] = ex[j]; e[k++] = ey[j]; e[k++] = a; e[k++] = b; } }
        tropfen.setVertices(e); java.util.Arrays.fill(zelle, Integer.MIN_VALUE); java.util.Arrays.fill(st, 9);
    }
    void neu() { if (karte != null) karte.dispose(); karte = null; }

    /** Oberkante von Boden oder Dach in jeder Zelle von einem Meter. Die Karte wiederholt sich alle 64 Meter, ich frische pro Bild einen Teil auf. */
    private void karteFuellen(GameWorld w, Vector3 c) {
        if (bild == null) { bild = new Pixmap(KARTE, KARTE, Pixmap.Format.RGB888); bild.setBlending(Pixmap.Blending.None); } boolean neu = karte == null;
        if (neu) { karte = new Texture(bild); karte.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest); karte.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat); }
        int bx = MathUtils.floor(c.x) - KARTE / 2, bz = MathUtils.floor(c.z) - KARTE / 2, frei = 260; boolean was = neu;
        for (int i = 0; i < KARTE * KARTE && frei > 0; i++) {
            int k = lauf = (lauf + 1657) % (KARTE * KARTE), x = bx + k % KARTE, z = bz + k / KARTE, o = (z & KARTE - 1) * KARTE + (x & KARTE - 1), id = x * 8192 + z; if (zelle[o] == id && i > 40) continue; frei--;
            float px = x + .5f, pz = z + .5f, h; if (w.city.wasser(px, pz)) h = -.55f; else h = w.city.boden(px, pz); float d = w.city.oben(px, pz, 1e6f); if (d > h) h = d; zelle[o] = id; hoehe[o] = h; int v = MathUtils.clamp((int) ((h + 64) * 64), 0, 65535); bild.drawPixel(x & KARTE - 1, z & KARTE - 1, (v >> 8) << 24 | (v & 255) << 16 | 255); was = true;
        }
        if (was) karte.draw(bild, 0, 0);
    }
    private float grund(float x, float z) { int cx = MathUtils.floor(x), cz = MathUtils.floor(z), o = (cz & KARTE - 1) * KARTE + (cx & KARTE - 1); return zelle[o] == cx * 8192 + cz ? hoehe[o] : -999; }

    void zeichnen(GameWorld w, PerspectiveCamera cam, Licht lampen, Color umgebung, Color sonne, float nacht, boolean drin, float dt) {
        if (!fall.isCompiled() || !schein.isCompiled()) return; dt = w.paused ? 0 : Math.min(dt, .05f); zeit = (zeit + dt) % 900; Vector3 c = cam.position; int stufe = ch.blockcity.ui.Settings.effekte();
        boolean schnee = ch.blockcity.world.Winter.an(); float r = WeatherSystem.rain; if (schnee) r = Math.max(r, Math.max(Math.min(1, WeatherSystem.dark * 2) * .35f, MathUtils.clamp((75 - w.time) / 20, 0, 1) * .4f));
        anteil += MathUtils.clamp(r - anteil, -dt * .4f, dt * .4f); stark = c.y > 240 || c.y < -2 ? 0 : anteil; rechts.set(cam.direction).crs(cam.up).nor(); oben.set(rechts).crs(cam.direction).nor(); pv.set(cam.combined).translate(c); n = 0;
        if (dt > 0) { kamTempo.lerp(tempo.set(c).sub(letzte).scl(1 / dt).limit(60), Math.min(1, dt * 8)); if (letzte.dst2(c) > 400) kamTempo.setZero(); letzte.set(c); }
        // Der Wind dreht langsam und kommt in Böen
        float bo = .5f + .3f * MathUtils.sin(zeit * .43f) + .2f * MathUtils.sin(zeit * 1.31f), wr = zeit * .011f + 1; float ws = (schnee ? .9f : 1.4f) + (schnee ? 2.4f : 4.6f) * bo * stark; wind.set(MathUtils.cos(wr) * ws, schnee ? -1.5f - stark : -13.5f, MathUtils.sin(wr) * ws);
        licht.set(umgebung.r + sonne.r * .45f, umgebung.g + sonne.g * .45f, umgebung.b + sonne.b * .45f, 1);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST); Gdx.gl.glDepthMask(false); Gdx.gl.glDisable(GL20.GL_CULL_FACE); Gdx.gl.glEnable(GL20.GL_BLEND);
        if (!drin && nacht > .05f && stufe > 0 && c.y < 120) scheine(w, c, lampen, nacht, WeatherSystem.fogMul);
        float feuer = Math.max(nacht, MathUtils.clamp(WeatherSystem.dark * 1.4f - .3f, 0, 1)); if (!drin && feuer > .05f) leuchtfeuer(w, cam, feuer);
        if (stark > .02f) {
            karteFuellen(w, c); versatz.mulAdd(wind, dt); int menge = (int) (TROPFEN * (WorldRenderer.schlicht ? .4f : stufe > 1 ? 1 : stufe > 0 ? .7f : .4f) * Math.min(1, schnee ? (float) Math.sqrt(stark) * 1.1f : stark * 1.05f)); if (!schnee) spritzer(w, c, menge, dt, stufe);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); fall.bind(); karte.bind(0); fall.setUniformi("u_karte", 0); fall.setUniformMatrix("u_pv", pv); fall.setUniformf("u_rechts", rechts); fall.setUniformf("u_oben", oben); fall.setUniformf("u_zeit", zeit); fall.setUniformf("u_kamera", c); lampen.setzen(fall);
            float hell = schnee ? 1.15f : .95f; fall.setUniformf("u_grund", licht.r * hell + .05f, licht.g * hell + .06f, licht.b * hell + .09f); fall.setUniformf("u_art", schnee ? 1 : 0, .034f, schnee ? 1.6f : 2.2f, 0); fall.setUniformf("u_deck", schnee ? .95f : .4f);
            tempo.set(wind); if (!schnee) tempo.sub(kamTempo.x * .85f, kamTempo.y * .5f, kamTempo.z * .85f); fall.setUniformf("u_tempo", tempo);
            // Zwei Kästen: nah und dicht, weit und dünn
            kasten(c, schnee ? 11 : 17, schnee ? 8 : 13); tropfen.render(fall, GL20.GL_TRIANGLES, 0, menge / 2 * 6); kasten(c, schnee ? 32 : 52, schnee ? 20 : 30); if (!schnee) fall.setUniformf("u_deck", .3f); tropfen.render(fall, GL20.GL_TRIANGLES, TROPFEN / 2 * 6, menge / 2 * 6);
        }
        if (n > 0) { flaechen.setVertices(ecken, 0, n); Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE); schein.bind(); schein.setUniformMatrix("u_pv", pv); flaechen.render(schein, GL20.GL_TRIANGLES, 0, n / 10); }
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); Gdx.gl.glDisable(GL20.GL_BLEND); Gdx.gl.glDepthMask(true); Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
    }
    /** Der Kasten hängt an der Kamera, der Inhalt an der Welt: Darum ziehe ich den Ort der Kamera ab, modulo Kastengrösse. */
    private void kasten(Vector3 c, float b, float h) { fall.setUniformf("u_kasten", b * 2, h * 2, b * 2); fall.setUniformf("u_versatz", rest(versatz.x - c.x, b * 2), rest(versatz.y - c.y, h * 2), rest(versatz.z - c.z, b * 2)); }
    private static float rest(float a, float m) { float q = a % m; return q < 0 ? q + m : q; }

    private void punkt(float x, float y, float z, float u, float v, float kraft, float art, float r, float g, float b) { ecken[n++] = x; ecken[n++] = y; ecken[n++] = z; ecken[n++] = u; ecken[n++] = v; ecken[n++] = kraft; ecken[n++] = art; ecken[n++] = r; ecken[n++] = g; ecken[n++] = b; }
    /** Fläche aus Mitte und zwei halben Seiten, relativ zur Kamera. */
    private void flaeche(float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz, float kraft, float art, float r, float g, float b) {
        if (n + 60 > ecken.length) return; for (int i = 0; i < 6; i++) { float u = i == 0 || i == 3 || i == 5 ? -1 : 1, v = i == 0 || i == 1 || i == 3 ? -1 : 1; punkt(x + ax * u + bx * v, y + ay * u + by * v, z + az * u + bz * v, u, art == 1 ? v * .5f + .5f : v, kraft, art, r, g, b); }
    }
    /** Warmer Schein um jede Laterne und ein Kegel bis zum Boden. Im Regen, Schnee und Nebel sieht man ihn stärker. */
    private void scheine(GameWorld w, Vector3 c, Licht l, float nacht, float klar) {
        float dunst = MathUtils.clamp((1 - klar) * 1.3f + stark * .4f, 0, 1); int k = 0; for (int i = 0; i < l.n && k < KEGEL; i++) {
            float x = l.ort[i * 3] - c.x, y = l.ort[i * 3 + 1] - c.y, z = l.ort[i * 3 + 2] - c.z, d = (float) Math.sqrt(x * x + z * z); if (d > 62) continue; k++; float a = nacht * MathUtils.clamp((62 - d) / 14, 0, 1) * MathUtils.clamp((d - 1.2f) / 3, 0, 1), r = l.ton[i * 3], g = l.ton[i * 3 + 1], b = l.ton[i * 3 + 2]; boolean laterne = r == 1 && g == .74f;
            float gr = (laterne ? 1.5f : 2.4f) + dunst * 1.4f; flaeche(x, y + (laterne ? .35f : .7f), z, rechts.x * gr, rechts.y * gr, rechts.z * gr, oben.x * gr, oben.y * gr, oben.z * gr, a * (laterne ? .42f + dunst * .3f : .13f + dunst * .15f), 0, r, g, b);
            if (!laterne || d < .5f) continue; float sx = -z / d, sz = x / d, hoch = 3.1f; flaeche(x, y + .3f - hoch, z, sx * 3.1f, 0, sz * 3.1f, 0, hoch, 0, a * (.07f + dunst * .16f), 1, r, g, b);
        }
    }
    /** Leuchttürme: zwei weiche Lichtbahnen, die übers Wasser streichen und nach aussen verblassen. Zeigt eine auf mich, blendet es kurz. */
    private void leuchtfeuer(GameWorld w, PerspectiveCamera cam, float kraft) {
        if (stadt != w.city.buildings) { stadt = w.city.buildings; TUERME.clear(); for (CityMap.Building b : stadt) if (!b.weg && "Leuchtturm".equals(b.name)) { float x = (b.x0 + b.x1) * CityMap.CELL / 2f, z = (b.z0 + b.z1) * CityMap.CELL / 2f; turm(x, w.city.boden(x, z) + ch.blockcity.city.Moebel.FEUER, z); } }
        Vector3 c = cam.position; float dunst = MathUtils.clamp((1 - WeatherSystem.fogMul) * 1.2f, 0, 1); for (float[] t : TUERME) {
            float x = t[0] - c.x, y = t[1] - c.y, z = t[2] - c.z, d = (float) Math.sqrt(x * x + y * y + z * z), da = kraft * MathUtils.clamp((cam.far * .95f - d) / 120, 0, 1); if (da <= 0) continue; float blend = 0;
            for (int s = 0; s < 2; s++) { float a = zeit * .7f + s * MathUtils.PI, dx = MathUtils.sin(a), dz = MathUtils.cos(a), l = 75, mx = x + dx * l, my = y - 3, mz = z + dz * l; // Bahn 150 Meter lang, leicht nach unten
                h1.set(dx, -.04f, dz).crs(mx, my, mz).nor(); flaeche(mx, my, mz, h1.x * 11, h1.y * 11, h1.z * 11, -dx * l, 3, -dz * l, da * (.3f + .3f * dunst), 1, 1, .95f, .8f); float zu = Math.max(0, -(x * dx + z * dz) / Math.max(1, (float) Math.sqrt(x * x + z * z))); blend = Math.max(blend, (float) Math.pow(zu, 60)); }
            float g = 3.5f + 7 * blend; flaeche(x, y, z, rechts.x * g, rechts.y * g, rechts.z * g, oben.x * g, oben.y * g, oben.z * g, da * (.6f + .4f * blend), 0, 1, .95f, .8f);
        }
    }
    private final Vector3 h1 = new Vector3();
    /** Wo ein Tropfen aufschlägt, springt kurz ein Kranz hoch, auf Wasser und Asphalt bleibt ein Ring. */
    private void spritzer(GameWorld w, Vector3 c, int menge, float dt, int stufe) {
        int soll = (int) (SPRITZER * stark * (stufe > 0 ? 1 : .4f)); float r = licht.r * .75f + .05f, g = licht.g * .75f + .06f, b = licht.b * .8f + .08f;
        for (int i = 0; i < soll; i++) {
            if ((st[i] += dt) > .34f) { float a = MathUtils.random(MathUtils.PI2), e = 1.5f + 19 * MathUtils.random() * MathUtils.random(.4f, 1); sx[i] = c.x + MathUtils.cos(a) * e; sz[i] = c.z + MathUtils.sin(a) * e; sy[i] = grund(sx[i], sz[i]); st[i] = MathUtils.random(-.12f, .05f); if (sy[i] > c.y + 1) sy[i] = -999; }
            if (st[i] < 0 || sy[i] < -90) continue; float t = st[i] / .34f, x = sx[i] - c.x, y = sy[i] - c.y + .03f, z = sz[i] - c.z, k = (1 - t) * .55f; if (x * x + z * z < 1) continue;
            if (i % 3 == 0) { float gr = .04f + t * .2f; flaeche(x, y + .02f, z, gr, 0, 0, 0, 0, gr, k * .45f, 3, r, g, b); continue; } if (n + 240 > ecken.length) return;
            float auf = .11f * MathUtils.sin(t * MathUtils.PI), q = .016f; int zahl = 1 + i % 4; for (int s = 0; s < zahl; s++) { float wi = i * 2.4f + s * (4.1f + i % 5 * .3f), weit = (.02f + t * .12f) * (.5f + (i * 7 + s * 13) % 10 * .09f), hoch = auf * (.45f + (i * 5 + s * 7) % 11 * .09f); q = .008f + (i + s * 3) % 4 * .003f; flaeche(x + MathUtils.sin(wi) * weit, y + hoch, z + MathUtils.cos(wi) * weit, rechts.x * q, 0, rechts.z * q, 0, q * (1.2f + (1 - t) * 1.6f), 0, k, 2, r, g, b); }
        }
    }
    void dispose() { neu(); if (bild != null) bild.dispose(); tropfen.dispose(); flaechen.dispose(); fall.dispose(); schein.dispose(); }
}
