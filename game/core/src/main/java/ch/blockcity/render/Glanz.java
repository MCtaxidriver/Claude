package ch.blockcity.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute;

/**
 * Spiegelung für Wasser und Glas, ganz ohne zweites Bild: Der Shader rechnet aus Blickwinkel, Himmelsfarbe und Sonnenstand,
 * was man in der Fläche sähe. Nur Material mit einer Glanzfarbe bekommt den teureren Shader, alles andere bleibt wie vorher.
 * In der Glanzfarbe stehen keine Farben, sondern Werte: r = Zeit der Wellen, -1 bei Autoscheiben oder -2 bei Lack,
 * g = 1 bei Wasser oder -1 bei Körnung, b = Licht im Zimmer oder Nässe am Boden.
 * Bei Körnung heisst r = 1, dass Schnee liegt.
 */
public final class Glanz {
    /** Nur die Körnung, ohne Nässe und Schnee: für alles Gebaute, auch drinnen und auf Rädern. */
    public static Material koernig(Material m) { return ch.blockcity.ui.Settings.quality > 0 && !aus && com.badlogic.gdx.Gdx.gl != null ? auf(m, KORN) : m; }
    private static final com.badlogic.gdx.utils.Array<com.badlogic.gdx.graphics.g3d.ModelInstance> warten = new com.badlogic.gdx.utils.Array<>();
    /** Setzt die Scheiben und Lampen der Stadt ein, mit Spiegelung am Tag und Zimmern in der Nacht. Gibt es die Stadt noch nicht, holt sie es beim Entstehen nach. */
    public static com.badlogic.gdx.graphics.g3d.ModelInstance stadtscheiben(com.badlogic.gdx.graphics.g3d.ModelInstance i) {
        CityRenderer c = CityRenderer.letzter; if (c == null || c.alt) { warten.add(i); return i; }
        for (var n : i.nodes) for (var p : n.parts) switch (p.material.id == null ? "" : p.material.id) { case "villenglas", "stadtfenster" -> p.material = c.windowMat; case "stadtglas" -> p.material = c.glasMat; case "stadtlampe" -> p.material = c.lampMat; default -> { } } return i;
    }
    static void stadtDa() { var a = new com.badlogic.gdx.utils.Array<>(warten); warten.clear(); for (var i : a) stadtscheiben(i); }
    static final int WASSER = 0, SCHEIBE = 1, AUTO = 2, LACK = 3, KORN = 4;
    private Glanz() { }
    private static final long START = System.nanoTime();

    private static int genau = -1;
    /** Sehr alte Grafikchips rechnen pro Bildpunkt zu ungenau für Wellen und Schnee. Dort bleibt alles beim einfachen Shader. */
    private static boolean kann() {
        if (genau < 0) {
            genau = 1;
            if (Gdx.app != null && Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Android) {
                java.nio.IntBuffer weite = com.badlogic.gdx.utils.BufferUtils.newIntBuffer(16), stellen = com.badlogic.gdx.utils.BufferUtils.newIntBuffer(16);
                Gdx.gl.glGetShaderPrecisionFormat(GL20.GL_FRAGMENT_SHADER, GL20.GL_HIGH_FLOAT, weite, stellen);
                if (stellen.get(0) == 0) genau = 0;
            }
        }
        return genau == 1;
    }

    /** Rechnet die Karte die feinen Bilder in den Fenstern? */
    static boolean fein() { return kann() && ch.blockcity.ui.Settings.quality > 0 && !aus; }
    static Material auf(Material m, int art) {
        if (!kann()) return m;
        ColorAttribute c = ColorAttribute.createSpecular(0, art == WASSER ? 1 : 0, 0, 1);
        if (art == AUTO) c.color.r = -1; // Color.set würde auf 0 bis 1 kürzen
        if (art == LACK) c.color.r = -2;
        if (art == KORN) c.color.g = -1;
        m.set(c, FloatAttribute.createShininess(20));
        return m;
    }
    private static final com.badlogic.gdx.utils.Array<Material> aussen = new com.badlogic.gdx.utils.Array<>();
    /** Für alles, was unter freiem Himmel fest dasteht: Körnung, Nässe und Schnee. */
    public static Material draussen(Material m) { aussen.add(m); return auf(m, KORN); }
    /** Eine Instanz kopiert ihr Material, darum melde ich hier die Kopien an. */
    public static com.badlogic.gdx.graphics.g3d.ModelInstance draussen(com.badlogic.gdx.graphics.g3d.ModelInstance i) { for (Material m : i.materials) draussen(m); return i; }
    static void licht(Material m, float n) { ColorAttribute c = (ColorAttribute) m.get(ColorAttribute.Specular); if (c != null) c.color.b = n; licht = n; }
    private static float licht;
    /** Auf langsamen Geräten schalte ich den Glanz für diese Sitzung ab. */
    static boolean aus = "aus".equals(System.getenv("BLOCKCITY_GLANZ"));

    /** Wellen weiterbewegen. In der tiefsten Grafikstufe fällt der Glanz weg. */
    static void takt(Material wasser, Material fenster, Material glas) {
        boolean an = kann() && ch.blockcity.ui.Settings.quality > 0 && !aus;
        if (an != wasser.has(ColorAttribute.Specular)) {
            if (an) { auf(wasser, WASSER); auf(fenster, SCHEIBE); auf(glas, SCHEIBE); licht(fenster, licht); }
            else for (Material m : new Material[]{wasser, fenster, glas}) m.remove(ColorAttribute.Specular | FloatAttribute.Shininess);
        }
        boolean schnee = kann() && ch.blockcity.world.Winter.an(), boden = an || schnee; // Schnee bleibt auch auf langsamen Geräten liegen
        for (Material m : aussen) {
            if (boden != m.has(ColorAttribute.Specular)) { if (boden) auf(m, KORN); else m.remove(ColorAttribute.Specular | FloatAttribute.Shininess); }
            if (boden) { Color c = ((ColorAttribute) m.get(ColorAttribute.Specular)).color; c.b = ch.blockcity.weather.WeatherSystem.naesse; c.r = schnee ? 1 : 0; }
        }
        if (an) ((ColorAttribute) wasser.get(ColorAttribute.Specular)).color.r = (System.nanoTime() - START) / 1000000 % 3600000 / 1000f;
    }

    /** v_lightSpecular trägt bei mir den Weg vom Punkt zur Kamera. */
    static String ecken(String s) {
        return s.replace("void main() {", "#ifdef specularFlag\nvarying vec3 v_lokal;\nvarying vec3 v_sonne;\n#endif\nvoid main() {").replace("v_lightSpecular = vec3(0.0);", "v_lightSpecular = u_cameraPosition.xyz - pos.xyz; v_sonne = vec3(0.0, 1.0, 0.0); v_lokal = a_position - a_normal * 0.03;")
                .replace("v_lightSpecular += value * pow(halfDotView, u_shininess);", "v_sonne = lightDir;");
    }

    static String punkte(String s) {
        return s.replace("varying vec3 v_lightSpecular;", "varying HIGH vec3 v_lightSpecular;\nvarying HIGH vec3 v_lokal;\nvarying vec3 v_sonne;\nuniform HIGH vec4 u_cameraPosition;")
                .replace("uniform vec4 u_specularColor;", "uniform HIGH vec4 u_specularColor;")
                .replace("vec3 specular = u_specularColor.rgb * v_lightSpecular;", "#if defined(fogFlag)\n\t\t\tvec3 specular = diffuse.rgb * lampenlicht(-v_lightSpecular, normal);\n\t\t#else\n\t\t\tvec3 specular = vec3(0.0);\n\t\t#endif")
                // Schatten liegen auf dem Wasser nur schwach
                .replace("(getShadow() * v_lightDiffuse + v_ambientLight)", "(mix(getShadow(), 1.0, clamp(u_specularColor.g, 0.0, 1.0) * 0.65) * v_lightDiffuse + v_ambientLight)")
                .replace("void main() {", "#if defined(specularColorFlag) && defined(fogFlag) && defined(lightingFlag)\n" + Licht.funktion("HIGH") + "#endif\n" + HILFE.replace("//FENSTER//", Fernsicht.FENSTER) + "void main() {")
                .replace("\t#ifdef fogFlag\n\t\tgl_FragColor.rgb = mix(", "\t#if defined(specularColorFlag) && defined(fogFlag) && defined(lightingFlag)\n\t\tgl_FragColor.rgb = glanz(gl_FragColor.rgb, normal);\n\t#endif\n\t#ifdef fogFlag\n\t\tgl_FragColor.rgb = mix(");
    }

    private static final String HILFE = """
            #if defined(specularColorFlag) && defined(fogFlag) && defined(lightingFlag)
            uniform float u_fein;
            uniform float u_nachts;
            uniform HIGH float u_rand;
            //FENSTER//
            HIGH float zufall(HIGH vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 4375.85); }
            vec3 himmel(float hoch) { return mix(u_fogColor.rgb, u_fogColor.rgb * vec3(0.46, 0.7, 0.98), clamp(hoch * 1.7, 0.0, 1.0)); }
            uniform sampler2D u_spiegel;
            uniform HIGH vec3 u_wetter; // Zeit, Regen, feuchte Nacht
            uniform samplerCube u_wuerfel;
            uniform HIGH mat4 u_spiegelMat;
            uniform HIGH vec3 u_spiegelAn;
            // Das kleine Spiegelbild, wo es zu dieser Höhe passt, sonst die gerechnete Himmelsfarbe
            vec3 spiegelbild(vec3 sonst, HIGH float hoehe, vec2 welle) {
                float da = u_spiegelAn.x * (1.0 - smoothstep(0.55, 1.1, abs(hoehe - u_spiegelAn.y)));
                if (da <= 0.0) return sonst;
                HIGH vec4 p = u_spiegelMat * vec4(-v_lightSpecular, 1.0);
                HIGH vec2 u = p.xy / p.w * 0.5 + 0.5 + welle;
                vec2 r = abs(u - 0.5);
                return mix(sonst, texture2D(u_spiegel, u).rgb, da * (1.0 - smoothstep(0.46, 0.5, max(r.x, r.y))));
            }
            #ifdef colorFlag
            // Auslage: was an der Stelle p (Meter vom linken unteren Rand) in dieser Tiefe steht. a = 0 heisst Luft
            // Ist p im Rechteck um c mit halber Grösse h?
            float kl(vec2 p, vec2 c, vec2 h) { vec2 d = abs(p - c); return step(d.x, h.x) * step(d.y, h.y); }
            vec4 ware2(HIGH vec2 p, float tiefe, float typ, float nr) {
                vec4 leer = vec4(0.0);
                if (typ < 8.5) { // Waffen: Gewehre an der Wand, Pistolen, Munition und Helme davor
                    if (tiefe > 0.5) { float e = floor((p.y - 0.8) / 0.42); if (e < 0.0 || e > 2.5) return leer; vec2 q = vec2((fract(p.x / 1.35 + e * 0.37 + nr * 0.21) - 0.5) * 1.35, (fract((p.y - 0.8) / 0.42) - 0.45) * 0.42); float a = abs(q.y);
                        if (abs(q.x - 0.02) < 0.11 && abs(q.y - 0.078) < 0.022 && e < 1.5) return vec4(0.05, 0.06, 0.08, 1.0); if (q.x < -0.18 && q.x > -0.58 && a < 0.015) return vec4(0.3, 0.32, 0.36, 1.0); if (q.x > -0.2 && q.x < 0.2 && a < 0.042) return vec4(0.12, 0.13, 0.15, 1.0); if (q.x >= 0.18 && q.x < 0.56 && abs(q.y + 0.01 + (q.x - 0.18) * 0.14) < 0.03 + (q.x - 0.18) * 0.09 || q.x > -0.4 && q.x < -0.18 && q.y < 0.0 && q.y > -0.045) return vec4(0.5, 0.3, 0.15, 1.0);
                        return abs(q.x - 0.0 - q.y * 0.3) < 0.035 && q.y < 0.0 && q.y > -0.15 ? vec4(0.1, 0.1, 0.12, 1.0) : leer; }
                    if (p.y < 0.36) return vec4(p.y > 0.31 ? vec3(0.45, 0.34, 0.2) : vec3(0.17, 0.21, 0.14), 1.0); float c = floor(p.x / 0.62), r = zufall(vec2(c, nr)); vec2 q = vec2(p.x - (c + 0.5) * 0.62, p.y - 0.36);
                    if (r < 0.42) return kl(q, vec2(-0.02, 0.25), vec2(0.17, 0.034)) > 0.5 ? vec4(0.4, 0.43, 0.48, 1.0) : kl(vec2(q.x - (q.y - 0.14) * 0.25, q.y), vec2(0.09, 0.14), vec2(0.04, 0.08)) > 0.5 ? vec4(0.13, 0.12, 0.12, 1.0) : kl(q, vec2(0.0, 0.04), vec2(0.1, 0.04)) > 0.5 ? vec4(0.62, 0.6, 0.55, 1.0) : leer;
                    if (r < 0.72) return kl(q, vec2(0.0, 0.14), vec2(0.21, 0.14)) > 0.5 ? vec4(abs(q.y - 0.12) < 0.025 ? vec3(0.95, 0.78, 0.2) : abs(q.y - 0.23) < 0.008 ? vec3(0.12, 0.14, 0.08) : vec3(0.3, 0.36, 0.19), 1.0) : kl(q, vec2(0.0, 0.3), vec2(0.06, 0.018)) > 0.5 ? vec4(0.2, 0.2, 0.2, 1.0) : leer;
                    return q.y > 0.05 && length((q - vec2(0.0, 0.08)) * vec2(1.0, 1.05)) < 0.21 ? vec4(vec3(0.33, 0.38, 0.2) * (0.8 + 0.3 * zufall(floor(q * 18.0))), 1.0) : kl(q, vec2(0.0, 0.05), vec2(0.23, 0.018)) > 0.5 ? vec4(0.22, 0.26, 0.14, 1.0) : leer;
                }
                if (typ < 9.5) { // Auto: Felgen, Kanister
                    vec2 q = tiefe > 0.5 ? vec2((fract(p.x / 0.84) - 0.5) * 0.84, (fract((p.y - 0.3) / 0.86) - 0.5) * 0.86) : vec2(0.0); float c = floor(p.x / 0.56), r = zufall(vec2(c, nr)), gr = 0.36; if (tiefe > 0.5) { if (p.y < 0.3) return leer; }
                    else { if (p.y < 0.16) return vec4(mod(floor((p.x + p.y) * 7.0), 2.0) < 0.5 ? vec3(0.95, 0.78, 0.15) : vec3(0.1), 1.0); q = vec2(p.x - (c + 0.5) * 0.56, p.y - 0.42); gr = 0.25; if (r < 0.55) { q.y += 0.26; return kl(q, vec2(0.0, 0.2), vec2(0.15, 0.2)) > 0.5 ? vec4(kl(q, vec2(0.0, 0.18), vec2(0.1, 0.09)) > 0.5 ? vec3(0.96) - vec3(0.0, 0.7, 0.75) * step(abs(q.y - 0.18), 0.025) : r < 0.2 ? vec3(0.85, 0.18, 0.12) : r < 0.38 ? vec3(0.15, 0.35, 0.75) : vec3(0.12, 0.13, 0.15), 1.0) : kl(q, vec2(-0.08, 0.44), vec2(0.04, 0.04)) > 0.5 ? vec4(0.9, 0.85, 0.2, 1.0) : leer; } }
                    float l = length(q) / gr; if (l > 1.0) return leer; if (l > 0.66) return vec4(0.07, 0.07, 0.08, 1.0); if (l > 0.58 || l < 0.14) return vec4(0.85, 0.87, 0.9, 1.0); float a = atan(q.y, q.x) / 6.2832 * 5.0 + floor(p.x) * 0.3; return vec4(abs(fract(a) - 0.5) < 0.17 / (l + 0.25) ? vec3(0.78, 0.8, 0.84) : vec3(0.13, 0.14, 0.16), 1.0);
                }
                if (typ < 10.5) { // Bank: Kurse und Goldbarren
                    if (tiefe > 0.5) { vec2 q = vec2(fract(p.x / 1.3) * 1.3 - 0.65, p.y - 1.25); if (max(abs(q.x) - 0.5, abs(q.y) - 0.62) > 0.0) return leer; if (max(abs(q.x) - 0.46, abs(q.y) - 0.58) > 0.0) return vec4(0.8, 0.65, 0.3, 1.0); float i = floor((q.x + 0.46) / 0.115), h = -0.4 + i * 0.085 + 0.14 * zufall(vec2(i, nr)); return vec4(q.y > 0.4 ? vec3(0.1, 0.25, 0.5) : fract((q.x + 0.46) / 0.115) > 0.25 && q.y < h && q.y > -0.5 ? vec3(0.2, 0.65, 0.4) : vec3(0.93, 0.95, 0.97), 1.0); }
                    if (p.y < 0.5) return vec4(p.y > 0.45 ? vec3(0.96, 0.95, 0.92) : vec3(0.16, 0.22, 0.36), 1.0); vec2 q = vec2(fract(p.x / 1.05) * 1.05 - 0.525, p.y - 0.5); float e = floor(q.y / 0.095), n = 4.0 - e; if (e > 3.5) return leer; float x = q.x / 0.2 + n * 0.5, f = fract(x) - 0.5, y = fract(q.y / 0.095); if (x < 0.0 || x > n || abs(f) > 0.47 - 0.12 * y) return leer; return vec4(vec3(1.0, 0.78, 0.26) * (y > 0.82 ? 1.25 : 0.8 + 0.25 * step(0.0, f)), 1.0);
                }
                if (typ < 11.5) { // Apotheke
                    vec2 k = abs(vec2(fract(p.x / 1.5 + 0.25) * 1.5 - 0.75, p.y - 1.58)); if (tiefe > 0.5 && min(k.x, k.y) < 0.085 && max(k.x, k.y) < 0.27) return vec4(vec3(0.15, 0.95, 0.4) * (1.0 + 0.25 * sin(u_wetter.x * 2.0)), 1.0);
                    if (tiefe > 0.5) { float f = fract(p.y / 0.36), e = floor(p.y / 0.36), c = floor(p.x / 0.2), x = fract(p.x / 0.2), r = zufall(vec2(c, e + nr)); if (f < 0.07) return vec4(0.82, 0.88, 0.9, 1.0); return e < 3.5 && x > 0.08 && f < 0.42 + 0.4 * r ? vec4(abs(f - 0.3) < 0.07 ? vec3(0.2 + 0.7 * step(0.5, r), 0.55, 0.9 - 0.6 * step(0.5, r)) : vec3(0.97), 1.0) : leer; }
                    if (p.y < 0.5) return vec4(p.y > 0.46 ? vec3(0.6, 0.85, 0.72) : vec3(0.95, 0.97, 0.96), 1.0); float c = floor(p.x / 0.27), r = zufall(vec2(c, nr)), m = abs(fract(p.x / 0.27) - 0.5) * 0.27, y = p.y - 0.5, h = 0.2 + 0.14 * r; if (r < 0.2) return leer; return y < h && m < 0.075 ? vec4(abs(y - h * 0.45) < 0.05 ? vec3(0.98) : r < 0.6 ? vec3(0.62, 0.34, 0.12) : vec3(0.35, 0.7, 0.62), 1.0) : y < h + 0.07 && m < 0.04 ? vec4(0.95, 0.95, 0.93, 1.0) : leer;
                }
                if (typ < 12.5) { // Restaurant: Tafel, gedeckte Tische
                    if (tiefe > 0.5) { vec2 q = vec2(fract(p.x / 1.55 + 0.1) * 1.55 - 0.775, p.y - 1.4); if (max(abs(q.x) - 0.5, abs(q.y) - 0.5) > 0.0) return length(vec2(fract(p.x / 0.3) * 0.3 - 0.15, p.y - 2.04 + 0.04 * sin(p.x * 4.0))) < 0.03 ? vec4(1.5, 1.2, 0.7, 1.0) : leer; if (max(abs(q.x) - 0.45, abs(q.y) - 0.45) > 0.0) return vec4(0.5, 0.32, 0.18, 1.0); float e = floor(q.y / 0.115), f = fract(q.y / 0.115), z = zufall(vec2(e, nr)); return vec4(f > 0.35 && f < 0.6 && e < 3.0 && abs(q.x) < 0.38 && (q.x < 0.1 * z + 0.05 || q.x > 0.26) && zufall(floor(vec2(q.x * 34.0, e))) > 0.25 ? vec3(0.92, 0.9, 0.82) : e > 2.5 && f > 0.1 && abs(q.x) < 0.2 ? vec3(0.95, 0.7, 0.3) : vec3(0.1, 0.13, 0.12), 1.0); }
                    float c = floor(p.x / 1.35); vec2 q = vec2(p.x - (c + 0.5) * 1.35, p.y - 0.74); float ax = abs(q.x); if (q.y < 0.0) return ax < 0.5 - 0.06 * step(q.y, -0.25) ? (q.y > -0.25 ? vec4(mod(floor(q.x / 0.09) + floor(q.y / 0.09), 2.0) < 0.5 ? vec3(0.85, 0.16, 0.16) : vec3(0.97, 0.95, 0.9), 1.0) : ax < 0.05 ? vec4(0.3, 0.2, 0.13, 1.0) : leer) : leer;
                    if (length((vec2(ax, q.y) - vec2(0.27, 0.02)) * vec2(1.0, 4.5)) < 0.14) return vec4(0.98, 0.97, 0.94, 1.0); if (ax < 0.022 && q.y < 0.2) return vec4(0.96, 0.92, 0.8, 1.0); if (length((q - vec2(0.0, 0.245)) * vec2(1.7, 1.0)) < 0.036 + 0.004 * sin(u_wetter.x * 9.0 + c)) return vec4(1.7, 1.1, 0.4, 1.0); float gx = abs(ax - 0.43); return gx < 0.045 && q.y > 0.12 && q.y < 0.24 ? vec4(q.y < 0.19 ? vec3(0.6, 0.08, 0.16) : vec3(0.85, 0.9, 0.92), 1.0) : gx < 0.008 && q.y < 0.13 || gx < 0.035 && q.y < 0.014 ? vec4(0.85, 0.9, 0.92, 1.0) : leer;
                }
                if (typ < 13.5) { // Bar: beleuchtete Flaschen, Bier auf der Theke
                    if (tiefe > 0.5) { if (p.y < 0.75 || p.y > 2.0) return leer; float f = fract((p.y - 0.75) / 0.42) * 0.42, e = floor((p.y - 0.75) / 0.42), c = floor(p.x / 0.13), m = abs(fract(p.x / 0.13) - 0.5) * 0.13, r = zufall(vec2(c, e + nr)); if (f < 0.03) return vec4(1.3, 0.85, 0.4, 1.0); return r > 0.12 && f < 0.22 + 0.13 * r && m < (f > 0.2 ? 0.014 : 0.044) ? vec4(f > 0.08 && f < 0.14 ? vec3(0.95, 0.9, 0.75) : r < 0.35 ? vec3(0.1, 0.4, 0.2) : r < 0.6 ? vec3(0.75, 0.35, 0.08) : r < 0.8 ? vec3(0.2, 0.45, 0.85) : vec3(0.8, 0.85, 0.88), 1.0) : vec4(vec3(0.85, 0.5, 0.22) * (1.0 - f * 1.5), 1.0); }
                    if (p.y < 0.72) return vec4(p.y > 0.66 ? vec3(0.62, 0.4, 0.22) : vec3(0.26, 0.15, 0.09) * (0.8 + 0.4 * step(0.08, fract(p.x / 0.3))), 1.0); float c = floor(p.x / 0.36), r = zufall(vec2(c, nr)); vec2 q = vec2(p.x - (c + 0.5) * 0.36, p.y - 0.72); if (r < 0.3) return leer; return abs(q.x) < 0.07 && q.y < 0.25 ? vec4(q.y > 0.19 ? vec3(0.98, 0.96, 0.9) : vec3(0.98, 0.66, 0.16) * (0.85 + 0.3 * step(0.02, q.x)), 1.0) : abs(length((q - vec2(0.085, 0.12)) * vec2(1.4, 1.0)) - 0.06) < 0.013 ? vec4(0.8, 0.85, 0.88, 1.0) : leer;
                }
                if (typ < 14.5) { // Zoohandlung: Aquarien mit Fischen, Katzen im Korb
                    if (tiefe > 0.5) { vec2 q = vec2(fract(p.x / 1.4) * 1.4 - 0.7, p.y - 1.35), d = abs(q); if (d.x > 0.62 || d.y > 0.42) return leer; if (d.x > 0.59 || d.y > 0.38) return vec4(0.12, 0.14, 0.17, 1.0); for (int i = 0; i < 3; i++) { float k = float(i), t = u_wetter.x * (0.12 + 0.05 * k) + k * 0.37 + nr * 0.13, s = fract(t) * 2.0 - 1.0, v = s < 0.0 ? 1.0 : -1.0; vec2 o = q - vec2((1.0 - abs(s) * 2.0) * 0.48, -0.2 + k * 0.2 + 0.03 * sin(t * 20.0)); o.x *= -v; if (length(o * vec2(1.0, 1.9)) < 0.065 || o.x > 0.04 && o.x < 0.11 && abs(o.y) < (o.x - 0.03) * 0.6) return vec4(k < 0.5 ? vec3(1.0, 0.5, 0.12) : k < 1.5 ? vec3(1.0, 0.88, 0.25) : vec3(0.95, 0.4, 0.6), 1.0); }
                        if (q.y < -0.32) return vec4(0.85, 0.75, 0.5, 1.0); float g = floor(q.x / 0.05), z = zufall(vec2(g, nr)); return vec4(z > 0.72 && q.y < -0.3 + 0.45 * fract(z * 9.0) && abs(fract(q.x / 0.05 + 0.12 * sin(q.y * 18.0 + u_wetter.x)) - 0.5) < 0.3 ? vec3(0.2, 0.62, 0.3) : vec3(0.16, 0.5, 0.8) + 0.22 * q.y, 1.0); }
                    if (p.y < 0.16) return vec4(0.4, 0.62, 0.35, 1.0); float c = floor(p.x / 0.95), r = zufall(vec2(c, nr)); vec2 q = vec2(p.x - (c + 0.5) * 0.95, p.y - 0.16); if (q.y < 0.17 && abs(q.x) < 0.33 - 0.1 * (0.17 - q.y)) return vec4(vec3(0.62, 0.42, 0.24) * (0.8 + 0.35 * mod(floor(q.x / 0.05) + floor(q.y / 0.05), 2.0)), 1.0); vec3 fell = r < 0.35 ? vec3(0.16, 0.15, 0.17) : r < 0.7 ? vec3(0.9, 0.56, 0.24) : vec3(0.92, 0.9, 0.86); vec2 k = q - vec2(-0.1, 0.36); float kx = abs(k.x);
                    if (length(vec2(kx - 0.045, k.y - 0.015)) < 0.016) return vec4(0.5, 0.95, 0.4, 1.0); if (length(vec2(kx, k.y + 0.025)) < 0.014) return vec4(0.9, 0.5, 0.5, 1.0); return length(k) < 0.115 || k.y > 0.06 && k.y < 0.17 && abs(kx - 0.07) < (0.17 - k.y) * 0.45 || q.y > 0.1 && length((q - vec2(0.08, 0.17)) * vec2(0.75, 1.3)) < 0.18 ? vec4(fell, 1.0) : leer;
                }
                if (typ < 15.5) { // Kunst
                    float c = floor(p.x / 1.1), r = zufall(vec2(c, nr)); vec2 q = vec2(p.x - (c + 0.5) * 1.1, p.y - 1.35); if (tiefe > 0.5) { float hx = 0.3 + 0.14 * r, hy = 0.5 - 0.14 * r; vec2 d = abs(q); if (d.x > hx + 0.05 || d.y > hy + 0.05) return leer; if (d.x > hx || d.y > hy) return vec4(0.78, 0.6, 0.28, 1.0); if (length(q - vec2(0.1 - 0.2 * r, 0.12)) < 0.13) return vec4(0.97, 0.75, 0.25, 1.0); float w = q.y + 0.1 * sin(q.x * 9.0 + r * 9.0); return vec4(w < -0.12 ? vec3(0.13, 0.25, 0.42) : w < 0.04 ? vec3(0.8, 0.3, 0.25) : mix(vec3(0.6, 0.78, 0.85), vec3(0.9, 0.86, 0.75), step(0.5, r)), 1.0); }
                    q.y = p.y - 0.62; if (r < 0.45) return leer; if (q.y < 0.0) return abs(q.x) < 0.19 ? vec4(0.95, 0.95, 0.93, 1.0) : leer; float a = 0.075 + 0.05 * sin(q.y * 11.0 + r * 9.0); return q.y < 0.55 && abs(q.x - 0.05 * sin(q.y * 8.0)) < a * step(abs(length(q - vec2(0.0, 0.33)) - 0.02), 2.0) && length(q - vec2(0.02, 0.36)) > 0.045 ? vec4(vec3(0.72, 0.5, 0.26) * (0.75 + 0.5 * step(0.0, q.x)), 1.0) : leer;
                }
                if (typ < 16.5) { // Coiffeur
                    if (tiefe > 0.5) { vec2 q = vec2(fract(p.x / 1.0) - 0.5, p.y - 1.4); float l = length(q), a = atan(q.y, q.x) * 2.5465; return l < 0.31 ? vec4(vec3(0.7, 0.8, 0.86) + 0.18 * step(0.06, fract((q.x + q.y) * 1.6)), 1.0) : l < 0.37 ? vec4(0.85, 0.7, 0.4, 1.0) : l < 0.45 && l > 0.39 && abs(fract(a) - 0.5) < 0.2 ? vec4(1.6, 1.4, 1.0, 1.0) : leer; }
                    if (p.x < 0.3 && p.x > 0.14 && p.y > 0.7 && p.y < 1.7) return vec4(p.y < 0.76 || p.y > 1.64 ? vec3(0.85, 0.87, 0.9) : fract((p.y + p.x) * 3.2 - u_wetter.x * 0.4) < 0.33 ? vec3(0.88, 0.14, 0.16) : fract((p.y + p.x) * 3.2 - u_wetter.x * 0.4) < 0.66 ? vec3(0.98) : vec3(0.15, 0.3, 0.75), 1.0);
                    if (p.y < 0.42) return vec4(0.93, 0.9, 0.88, 1.0); float c = floor(p.x / 0.6), r = zufall(vec2(c, nr)); vec2 q = vec2(p.x - (c + 0.5) * 0.6, p.y - 0.42); if (c < 0.5) return leer; vec3 haar = r < 0.25 ? vec3(0.95, 0.35, 0.6) : r < 0.5 ? vec3(0.35, 0.2, 0.12) : r < 0.75 ? vec3(0.95, 0.8, 0.4) : vec3(0.25, 0.6, 0.85); if (length((q - vec2(0.0, 0.47)) * vec2(1.0, 0.9)) < 0.155 && (q.y > 0.49 || abs(q.x) > 0.095) || abs(abs(q.x) - 0.125) < 0.035 && q.y > 0.47 - 0.3 * r && q.y < 0.5) return vec4(haar, 1.0); return length((q - vec2(0.0, 0.43)) * vec2(1.2, 0.9)) < 0.13 || abs(q.x) < 0.05 && q.y < 0.35 && q.y > 0.12 ? vec4(0.95, 0.8, 0.68, 1.0) : abs(q.x) < 0.2 - q.y * 0.9 ? vec4(0.2, 0.2, 0.23, 1.0) : leer;
                }
                if (typ < 17.5) { // Musik: Gitarren, Trommel, Tasten
                    if (tiefe > 0.5) { float c = floor(p.x / 0.62), r = zufall(vec2(c, nr)); vec2 q = vec2(p.x - (c + 0.5) * 0.62, p.y - 0.95); if (abs(q.x) < 0.006 && q.y > -0.1 && q.y < 0.85) return vec4(0.9, 0.9, 0.85, 1.0); if (length(q - vec2(0.0, 0.1)) < 0.055 || kl(q, vec2(0.0, -0.1), vec2(0.07, 0.014)) > 0.5) return vec4(0.12, 0.08, 0.06, 1.0); if (length((q + vec2(0.0, 0.08)) * vec2(1.0, 1.12)) < 0.215 || length(q - vec2(0.0, 0.17)) < 0.155) return vec4(r < 0.3 ? vec3(0.82, 0.18, 0.15) : r < 0.65 ? vec3(0.85, 0.55, 0.24) : vec3(0.15, 0.3, 0.55), 1.0); return kl(q, vec2(0.0, 0.58), vec2(0.028, 0.28)) > 0.5 ? vec4(0.28, 0.17, 0.1, 1.0) : kl(q, vec2(0.0, 0.9), vec2(0.05, 0.075)) > 0.5 ? vec4(0.5, 0.32, 0.18, 1.0) : leer; }
                    float c = floor(p.x / 1.2), r = zufall(vec2(c, nr)); vec2 q = vec2(p.x - (c + 0.5) * 1.2, p.y); if (r < 0.5) { q.y -= 0.42; float l = length(q); return l < 0.27 ? vec4(0.95, 0.93, 0.88, 1.0) : l < 0.32 ? vec4(fract(atan(q.y, q.x) * 1.273) < 0.2 ? vec3(0.9) : vec3(0.75, 0.12, 0.15), 1.0) : kl(vec2(abs(q.x), q.y), vec2(0.25, -0.33), vec2(0.02, 0.1)) > 0.5 ? vec4(0.7, 0.72, 0.75, 1.0) : leer; }
                    q.y -= 0.62; if (abs(q.x) > 0.48) return leer; if (q.y > 0.0 && q.y < 0.16) { float k = q.x / 0.069, i = mod(floor(k + 0.5), 7.0); return vec4(q.y > 0.13 ? vec3(0.12) : q.y > 0.05 && abs(fract(k + 0.5) - 0.5) < 0.28 && i != 0.0 && i != 3.0 ? vec3(0.06) : abs(fract(k) - 0.5) > 0.46 ? vec3(0.4) : vec3(0.98), 1.0); } return q.y <= 0.0 && q.y > -0.06 ? vec4(0.12, 0.12, 0.14, 1.0) : q.y <= -0.06 && abs(abs(q.x) - 0.36 - q.y * 0.3) < 0.02 ? vec4(0.5, 0.52, 0.56, 1.0) : leer;
                }
                if (typ < 18.5) { // Sport: Bälle und Hanteln
                    if (tiefe > 0.5) { float e = floor(p.y / 0.52), c = floor(p.x / 0.44), r = zufall(vec2(c, e + nr)); vec2 q = vec2(p.x - (c + 0.5) * 0.44, p.y - e * 0.52); if (q.y < 0.04) return vec4(0.7, 0.73, 0.78, 1.0); q.y -= 0.21; float l = length(q); if (r < 0.15 || l > 0.17) return leer; return vec4(r < 0.45 ? (abs(q.x) < 0.01 || abs(q.y) < 0.01 || abs(abs(q.x) - 0.1 - q.y * q.y * 3.0) < 0.01 ? vec3(0.1) : vec3(0.92, 0.48, 0.15)) : r < 0.75 ? (zufall(floor(q * 14.0) + r) > 0.7 ? vec3(0.1) : vec3(0.97)) : (abs(q.x + q.y * 0.6) < 0.02 ? vec3(0.95) : vec3(0.75, 0.9, 0.2)), 1.0); }
                    if (p.y < 0.2) return vec4(0.15, 0.16, 0.18, 1.0); float c = floor(p.x / 0.7), r = zufall(vec2(c, nr)); vec2 q = vec2(p.x - (c + 0.5) * 0.7, p.y - 0.36); float ax = abs(q.x), g = 0.09 + 0.06 * r; return ax > 0.15 && ax < 0.24 && abs(q.y) < g ? vec4(r < 0.5 ? vec3(0.8, 0.2, 0.18) : vec3(0.2, 0.22, 0.26), 1.0) : ax < 0.27 && abs(q.y) < 0.022 ? vec4(0.8, 0.82, 0.86, 1.0) : leer;
                }
                // Büro: Lamellen und Zimmerpflanzen
                if (tiefe > 0.5) return vec4(vec3(0.85, 0.87, 0.88) * (0.72 + 0.4 * fract(p.x / 0.16)), 1.0); float c = floor(p.x / 1.1), r = zufall(vec2(c, nr)); vec2 q = vec2(p.x - (c + 0.5) * 1.1, p.y); if (q.y < 0.3) return abs(q.x) < 0.13 + q.y * 0.15 ? vec4(0.92, 0.9, 0.86, 1.0) : leer; q.y -= 0.3; float a = atan(q.x, q.y), l = length(q); return l < 0.85 * (0.55 + 0.45 * r) && abs(fract(a * 2.4 + r) - 0.5) < 0.34 - 0.3 * l && abs(a) < 1.35 ? vec4(vec3(0.2, 0.5, 0.26) * (0.7 + 0.6 * step(0.5, fract(a * 1.2 + r))), 1.0) : leer;
            }
            vec4 ware(HIGH vec2 p, float tiefe, float typ, float nr) {
                HIGH vec2 g = floor(p * 14.0); vec4 leer = vec4(0.0);
                if (typ < 0.5) { // Mode: Puppen, dahinter Kleider an der Stange
                    if (tiefe > 0.5) { if (abs(p.y - 1.72) < 0.025) return vec4(0.75, 0.75, 0.78, 1.0); float c = floor(p.x * 5.5), l = 0.55 + 0.35 * zufall(vec2(c, nr)); return p.y < 1.7 && p.y > 1.7 - l && fract(p.x * 5.5) > 0.14 ? vec4(0.35 + 0.6 * zufall(vec2(c, nr + 1.0)), 0.3 + 0.6 * zufall(vec2(c, nr + 2.0)), 0.35 + 0.6 * zufall(vec2(c, nr + 3.0)), 1.0) : leer; }
                    float c = floor(p.x), m = abs(p.x - c - 0.5), z = zufall(vec2(c + nr, 4.0)), k = zufall(vec2(c + nr, 9.0)); if (z < 0.22) return leer;
                    vec3 a = vec3(0.3 + 0.7 * k, 0.25 + 0.6 * zufall(vec2(c, nr + 5.0)), 0.3 + 0.65 * z), b = a.brg * 0.75;
                    if (p.y > 1.52 && p.y < 1.76 && m < 0.1) return vec4(0.93, 0.86, 0.78, 1.0);
                    if (p.y > 0.95 && p.y <= 1.47 && m < 0.18) return vec4(a, 1.0);
                    if (p.y > 0.98 && p.y < 1.44 && m < 0.27) return vec4(a * 0.8, 1.0);
                    if (p.y > 0.22 && p.y <= 0.95) { if (z > 0.6 ? p.y > 0.48 && m < 0.16 + (0.95 - p.y) * 0.32 : m > 0.03 && m < 0.16) return vec4(b, 1.0); if (m < 0.03) return vec4(0.6, 0.6, 0.62, 1.0); }
                    return p.y < 0.24 && m < 0.36 ? vec4(0.9, 0.88, 0.84, 1.0) : leer;
                }
                if (typ < 1.5) { // Bücher: Stapel, dahinter Regale
                    if (tiefe > 0.5) { float f = fract(p.y / 0.42), e = floor(p.y / 0.42), c = floor(p.x * 13.0), r = zufall(vec2(c, e + nr)); if (f < 0.1) return vec4(0.5, 0.34, 0.2, 1.0); return f < 0.55 + 0.35 * r && r > 0.08 ? vec4(0.3 + 0.6 * r, 0.25 + 0.5 * zufall(vec2(c, e + nr + 3.0)), 0.25 + 0.5 * zufall(vec2(c + 4.0, e + nr)), 1.0) : leer; }
                    float c = floor(p.x / 0.42), m = abs(fract(p.x / 0.42) - 0.5), r = zufall(vec2(c, nr)), l = floor(p.y * 16.0); if (p.y < 0.3) return vec4(0.42, 0.28, 0.17, 1.0);
                    if (p.y < 0.36 + 0.4 * r && m < 0.36 + 0.08 * zufall(vec2(l, c))) return vec4(0.35 + 0.6 * zufall(vec2(l, c + nr)), 0.3 + 0.55 * zufall(vec2(l + 2.0, c + nr)), 0.3 + 0.5 * zufall(vec2(l + 5.0, c)), 1.0);
                    return r > 0.55 && p.y < 0.7 + 0.4 * r && m < 0.26 ? vec4(mix(vec3(0.95, 0.9, 0.8), vec3(0.8, 0.25, 0.2), step(m, 0.16) * step(0.8, p.y)), 1.0) : leer;
                }
                if (typ < 2.5) { // Bäckerei: Brote, Gipfeli und Torten auf Brettern
                    float h = tiefe > 0.5 ? 0.62 : 0.52, e = floor(p.y / h), f = fract(p.y / h) * h, w = 0.34 + 0.1 * zufall(vec2(e, nr)), c = floor(p.x / w), r = zufall(vec2(c, e + nr + tiefe)); if (tiefe < 0.5 && e > 1.5) return leer; if (f < 0.05) return vec4(0.62, 0.42, 0.24, 1.0);
                    vec2 q = vec2((fract(p.x / w) - 0.5) * w / 0.15, (f - 0.05) / (0.12 + 0.1 * r)); if (r < 0.12 || dot(q, q) > 1.0) return leer; if (r > 0.86) return vec4(mix(vec3(0.98, 0.93, 0.88), vec3(0.85, 0.2, 0.3), step(0.62, q.y)), 1.0);
                    return vec4(vec3(0.86, 0.56, 0.26) * (0.68 + 0.4 * r + 0.18 * step(0.5, fract(q.x * 1.7 + 0.2))), 1.0);
                }
                if (typ < 3.5) { // Elektronik: laufende Bildschirme
                    HIGH vec2 q = tiefe > 0.5 ? vec2(p.x / 1.05 + 0.4, (p.y - 1.12) / 0.72) : vec2(p.x / 0.8, (p.y - 0.34) / 0.56), i = floor(q); vec2 f = abs(q - i - 0.5); if (tiefe < 0.5 && p.y < 0.32) return vec4(0.2, 0.22, 0.26, 1.0); if (i.y != 0.0 || max(f.x, f.y) > 0.46) return leer; if (max(f.x, f.y) > 0.41) return vec4(0.05, 0.05, 0.07, 1.0);
                    float t = floor(u_wetter.x * 0.6 + i.x * 1.7), y = fract(q.y), k = zufall(vec2(t, i.x + nr)); vec3 a = vec3(0.2 + 0.8 * k, 0.4 + 0.6 * zufall(vec2(t + 3.0, i.x)), 0.5 + 0.5 * zufall(vec2(t, i.x + 7.0))); float b = step(y, 0.3 + 0.25 * zufall(vec2(floor(q.x * 7.0), t))); return vec4(mix(a * 1.25, a.gbr * 0.55, b) + 0.15 * step(length((q - i - vec2(0.65, 0.68)) * vec2(1.3, 1.0)), 0.13), 1.0);
                }
                if (typ < 4.5) { // Schmuck und Uhren
                    if (tiefe > 0.5) { vec2 c = vec2(fract(p.x / 0.62) - 0.5, (p.y - 1.45) / 0.62); float r = length(c), a = u_wetter.x * 0.1 + floor(p.x / 0.62) * 1.9; if (r > 0.36) return leer; if (r > 0.3) return vec4(0.85, 0.66, 0.28, 1.0); vec2 d = vec2(sin(a), cos(a)); float l = dot(c, d); return vec4(vec3(0.97, 0.95, 0.9) * (1.0 - 0.8 * step(abs(dot(c, vec2(d.y, -d.x))), 0.028) * step(0.0, l) * step(l, 0.24)), 1.0); }
                    float c = floor(p.x / 0.4), r = zufall(vec2(c, nr)), h = 0.45 + 0.42 * r, m = abs(fract(p.x / 0.4) - 0.5) * 0.4; if (p.y < h) return m < 0.16 ? vec4(p.y > h - 0.07 ? vec3(0.42, 0.1, 0.2) : vec3(0.93, 0.91, 0.87), 1.0) : p.y < 0.3 ? vec4(0.2, 0.09, 0.14, 1.0) : leer;
                    vec2 q = vec2(m, p.y - h - 0.09); float l = length(q); return l < 0.085 && l > 0.045 ? vec4(vec3(1.0, 0.82, 0.38) * (0.85 + 0.5 * step(0.9, sin(u_wetter.x * 2.0 + c * 2.4))), 1.0) : l < 0.03 && r > 0.5 ? vec4(0.6, 0.95, 1.2, 1.0) : leer;
                }
                if (typ < 5.5) { // Spielwaren: hinten Schachteln, vorn Bär, Roboter, Rakete, Klötze und Ball
                    if (tiefe > 0.5) { HIGH vec2 q = p / vec2(0.44, 0.56), i = floor(q); vec2 f = q - i; float r = zufall(i + nr); return f.y < 0.08 ? vec4(0.95, 0.95, 0.92, 1.0) : r > 0.12 && f.x > 0.07 && f.y < 0.6 + 0.3 * r ? vec4(kl(f, vec2(0.53, 0.42), vec2(0.27, 0.17)) > 0.5 ? mix(vec3(0.98, 0.96, 0.9), vec3(0.3 + 0.7 * r, 0.5, 1.0 - 0.6 * r), step(length((f - vec2(0.53, 0.42)) * vec2(1.0, 1.3)), 0.12)) : vec3(0.25 + 0.7 * step(0.45, r), 0.3 + 0.45 * step(r, 0.7), 0.3 + 0.5 * step(0.7, r)), 1.0) : leer; }
                    float c = floor(p.x / 0.75), r = zufall(vec2(c, nr)); vec2 q = vec2(p.x - (c + 0.5) * 0.75, p.y - 0.24); float ax = abs(q.x); if (q.y < 0.0) return vec4(mix(vec3(0.32, 0.6, 0.82), vec3(0.98, 0.95, 0.85), step(-0.05, q.y)), 1.0);
                    if (r < 0.34) { // Teddy
                        if (length(vec2(ax - 0.045, q.y - 0.62)) < 0.017 || length((q - vec2(0.0, 0.575)) * vec2(1.0, 1.4)) < 0.024) return vec4(0.1, 0.07, 0.06, 1.0); if (length((q - vec2(0.0, 0.56)) * vec2(1.0, 1.25)) < 0.065 || length((q - vec2(0.0, 0.24)) * vec2(1.15, 1.0)) < 0.12 || length(vec2(ax - 0.15, q.y - 0.07)) < 0.045 || length(vec2(ax - 0.125, q.y - 0.74)) < 0.03) return vec4(0.95, 0.83, 0.64, 1.0);
                        if (abs(q.y - 0.43) < 0.022 && ax < 0.1) return vec4(0.85, 0.16, 0.2, 1.0); return length(q - vec2(0.0, 0.6)) < 0.165 || length(vec2(ax - 0.125, q.y - 0.74)) < 0.06 || length((q - vec2(0.0, 0.24)) * vec2(1.05, 0.95)) < 0.2 || length(vec2(ax - 0.15, q.y - 0.07)) < 0.08 || length((vec2(ax, q.y) - vec2(0.21, 0.32)) * vec2(1.5, 0.8)) < 0.085 ? vec4(0.62, 0.38, 0.19, 1.0) : leer; }
                    if (r < 0.56) { // Roboter
                        if (kl(vec2(ax, q.y), vec2(0.06, 0.65), vec2(0.03, 0.025)) > 0.5 || kl(q, vec2(0.0, 0.36), vec2(0.08, 0.05)) > 0.5) return vec4(mix(vec3(1.0, 0.85, 0.2), vec3(0.3, 1.0, 0.8), step(0.5, fract(u_wetter.x * 0.8 + c * 0.3))) * 1.2, 1.0); if (kl(q, vec2(0.0, 0.8), vec2(0.012, 0.05)) + kl(q, vec2(0.0, 0.86), vec2(0.028)) > 0.5) return vec4(0.9, 0.2, 0.2, 1.0);
                        return kl(q, vec2(0.0, 0.64), vec2(0.13, 0.11)) + kl(q, vec2(0.0, 0.34), vec2(0.17, 0.17)) > 0.5 ? vec4(0.72, 0.76, 0.82, 1.0) : kl(vec2(ax, q.y), vec2(0.22, 0.36), vec2(0.035, 0.14)) + kl(vec2(ax, q.y), vec2(0.08, 0.085), vec2(0.05, 0.085)) > 0.5 ? vec4(0.42, 0.47, 0.56, 1.0) : leer; }
                    if (r < 0.74) { float b = 0.105 * sqrt(clamp((0.86 - q.y) / 0.4, 0.0, 1.0)); if (q.y > 0.1 && ax < b) return vec4(length(q - vec2(0.0, 0.55)) < 0.05 ? vec3(0.4, 0.8, 1.0) : q.y > 0.7 || q.y < 0.18 ? vec3(0.88, 0.18, 0.18) : vec3(0.97), 1.0); return q.y < 0.3 && ax < 0.21 - q.y * 0.35 && ax > 0.08 ? vec4(0.88, 0.18, 0.18, 1.0) : leer; } // Rakete
                    if (r < 0.89) { vec2 i = floor(q / 0.16 + vec2(2.0, 0.0)), f = fract(q / 0.16); float t = mod(i.x + i.y * 2.0 + c, 4.0); return i.x >= 0.0 && i.x < 4.0 && i.y < 4.0 - abs(i.x - 1.5) * 1.4 + 0.3 ? vec4((t < 0.5 ? vec3(0.95, 0.75, 0.2) : t < 1.5 ? vec3(0.25, 0.65, 0.95) : t < 2.5 ? vec3(0.9, 0.3, 0.35) : vec3(0.35, 0.78, 0.4)) * (min(f.x, f.y) < 0.08 ? 0.7 : 1.0), 1.0) : leer; }
                    float l = length(q - vec2(0.0, 0.21)); return l < 0.21 ? vec4(mod(floor(atan(q.y - 0.21, q.x) * 1.0), 2.0) < 0.5 ? vec3(0.95, 0.25, 0.2) : vec3(0.98, 0.95, 0.9), 1.0) : leer;
                }
                if (typ < 6.5) { // Blumen
                    float w = tiefe > 0.5 ? 0.5 : 0.36, h = tiefe > 0.5 ? 0.75 : 0.0, c = floor(p.x / w), r = zufall(vec2(c, nr + tiefe)), m = abs(fract(p.x / w) - 0.5) * w, y = p.y - h; if (tiefe > 0.5 && y < 0.0) return y > -0.07 ? vec4(0.45, 0.3, 0.18, 1.0) : leer;
                    if (y < 0.26) return m < 0.1 + y * 0.18 ? vec4(mix(vec3(0.72, 0.4, 0.24), vec3(0.92, 0.9, 0.86), step(0.5, r)), 1.0) : leer; float t = y - 0.26, l = 0.35 + 0.35 * r; if (t > l || m > 0.17 - 0.05 * step(l - 0.1, t)) return leer;
                    float z = zufall(g + nr); return t > l * 0.4 && z > 0.5 ? vec4(r < 0.33 ? vec3(0.98, 0.35, 0.45) : r < 0.66 ? vec3(1.0, 0.82, 0.25) : vec3(0.78, 0.5, 0.95), 1.0) : vec4(vec3(0.22, 0.52, 0.24) * (0.75 + 0.5 * z), 1.0);
                }
                if (typ > 7.5) return ware2(p, tiefe, typ, nr);
                // Feinkost: Käse, Flaschen, Gläser
                if (tiefe > 0.5) { float f = fract(p.y / 0.55) * 0.55, e = floor(p.y / 0.55), c = floor(p.x / 0.15), m = abs(fract(p.x / 0.15) - 0.5) * 0.15, r = zufall(vec2(c, e + nr)); if (f < 0.05) return vec4(0.48, 0.32, 0.2, 1.0); if (r < 0.1 || f > 0.43) return leer; vec3 a = r < 0.45 ? vec3(0.16, 0.38, 0.2) : r < 0.75 ? vec3(0.42, 0.1, 0.16) : vec3(0.85, 0.72, 0.35); return m < (f > 0.3 ? 0.018 : 0.05) ? vec4(f > 0.12 && f < 0.22 ? vec3(0.95, 0.93, 0.85) : a, 1.0) : leer; }
                float c = floor(p.x / 0.55), r = zufall(vec2(c, nr)), m = abs(fract(p.x / 0.55) - 0.5) * 0.55, l = floor((p.y - 0.3) / 0.16); if (p.y < 0.3) return vec4(0.9, 0.88, 0.82, 1.0); if (l > 0.5 + 3.0 * r || m > 0.24 - 0.03 * l) return leer; float k = fract((p.y - 0.3) / 0.16); return vec4(mix(vec3(0.98, 0.8, 0.34), vec3(0.82, 0.52, 0.2), step(0.8, k) + step(k, 0.12)) * (r > 0.8 ? vec3(0.95, 0.4, 0.35) : vec3(1.0)), 1.0);
            }
            // Schaufenster: zwei Reihen Ware vor der Rückwand, so tief wie ein echtes Fenster. In v_color stehen Lage, Ware und Breite
            vec3 auslage(vec3 e, vec3 normal, HIGH float weit) {
                float nacht = u_specularColor.b, was = floor(v_color.b * 255.0 + 0.5), zu = step(127.5, was), start = floor(mod(was, 128.0) / 32.0), typ = mod(was, 32.0);
                HIGH float w = v_color.a * 64.0, x = v_color.r * w, y = v_color.g * 2.2; float n = max(floor(w / 3.0 + 0.5), 1.0), bw = w / n, nr = min(floor(x / bw), n - 1.0), u = x - nr * bw;
                float hell = mix(mix(0.74, 1.12, nacht), mix(0.5, 0.17, nacht), zu); vec3 ton = mix(vec3(1.0, 0.9, 0.74), vec3(0.92, 0.97, 1.06), max(step(2.5, typ) * step(typ, 4.5), max(step(7.5, typ) * step(typ, 11.5), step(18.5, typ)))); nr += start * 5.0;
                if (min(min(u, bw - u), min(y, 2.2 - y)) < 0.055) return vec3(0.2, 0.2, 0.22) * mix(1.0, 0.35, nacht);
                vec3 wand = typ < 0.5 ? vec3(0.86, 0.8, 0.78) : typ < 1.5 ? vec3(0.62, 0.46, 0.32) : typ < 2.5 ? vec3(0.95, 0.84, 0.66) : typ < 3.5 ? vec3(0.24, 0.29, 0.4) : typ < 4.5 ? vec3(0.32, 0.16, 0.24) : typ < 5.5 ? vec3(0.98, 0.86, 0.5) : typ < 6.5 ? vec3(0.76, 0.88, 0.74) : typ < 7.5 ? vec3(0.7, 0.36, 0.28) : typ < 8.5 ? vec3(0.64, 0.56, 0.44) : typ < 9.5 ? vec3(0.5, 0.54, 0.6) : typ < 10.5 ? vec3(0.62, 0.7, 0.8) : typ < 11.5 ? vec3(0.86, 0.94, 0.9) : typ < 12.5 ? vec3(0.72, 0.52, 0.36) : typ < 13.5 ? vec3(0.3, 0.17, 0.12) : typ < 14.5 ? vec3(0.62, 0.82, 0.72) : typ < 15.5 ? vec3(0.93, 0.92, 0.9) : typ < 16.5 ? vec3(0.78, 0.62, 0.68) : typ < 17.5 ? vec3(0.7, 0.6, 0.46) : typ < 18.5 ? vec3(0.4, 0.52, 0.66) : vec3(0.8, 0.82, 0.84);
                if (weit > 55.0) return wand * ton * hell * 0.8;
                HIGH vec2 st = vec2(e.x * abs(normal.z) + e.z * abs(normal.x), e.y) / max(-dot(e, normal), 0.06), p = vec2(u, y) + st * 0.28;
                for (int i = 0; i < 2; i++) { float t2 = float(i); p = vec2(u, y) + st * (0.28 + 0.52 * t2); if (p.x > 0.0 && p.x < bw && p.y > 0.0 && p.y < 2.2) { vec4 c = ware(p, t2, typ, nr); if (c.a > 0.5) return c.rgb * ton * hell * (0.72 - 0.14 * t2 + 0.16 * p.y); } }
                float tx = (st.x > 0.0 ? bw - u : u) / max(abs(st.x), 0.001), ty = (st.y > 0.0 ? 2.2 - y : y) / max(abs(st.y), 0.001), t = min(1.15, min(tx, ty)); p = vec2(u, y) + st * t;
                if (t == ty) return (st.y > 0.0 ? vec3(0.95) + step(abs(fract(p.x / bw * 3.0) - 0.5), 0.12) * step(abs(t - 0.6), 0.2) * vec3(1.6, 1.4, 1.0) : vec3(0.52, 0.38, 0.26)) * ton * hell * 0.7;
                return wand * ton * hell * (t == tx ? 0.62 : 0.5 + 0.22 * p.y);
            }
            #endif
            vec3 glanz(vec3 farbe, vec3 normal) {
                HIGH float weit = length(v_lightSpecular);
                vec3 blick = v_lightSpecular / weit;
                HIGH vec3 ort = u_cameraPosition.xyz - v_lightSpecular;
                if (u_specularColor.g < -0.5) {
                    // Jedes Klötzchen von einem halben Meter ist ein wenig heller oder dunkler. Weit weg blende ich das aus, sonst flimmert es
                    if (u_fein < 0.5 && u_specularColor.r < 0.5) return farbe;
                    float nahe = max(1.0 - weit * 0.014, 0.0);
                    #ifdef colorFlag
                    if (u_specularColor.r > 0.5 && normal.y > 0.55) {
                        // Schnee bleibt überall liegen, ausser auf Asphalt und Sand. Am Rand entscheidet jedes Klötzchen für sich
                        vec3 grund = max(v_color.rgb, vec3(0.05));
                        float hell = dot(grund, vec3(0.333));
                        float bunt = 1.0 - min(grund.r, min(grund.g, grund.b)) / max(grund.r, max(grund.g, grund.b));
                        float bleibt = max(smoothstep(0.27, 0.42, hell), step(0.25, bunt)) * (1.0 - step(1.28, grund.r / grund.b) * step(grund.r / grund.b, 2.0) * step(grund.g, grund.r) * step(0.55, hell));
                        if (bleibt + (zufall(floor(ort.xz * 2.0)) - 0.5) * 0.7 > 0.33) farbe = min(farbe / grund, vec3(1.15)) * vec3(0.84, 0.88, 0.95);
                    }
                    #endif
                    #ifdef colorFlag
                    // Wo die echten Fenster zu weit weg wären, male ich sie auf die Wand. In der Farbe der Hauswände steht dafür ein kleineres Alpha
                    if (v_color.a < 0.97 && weit > 190.0 && abs(normal.y) < 0.3) return fernfenster(farbe, ort, normal, weit, u_nachts, u_fogColor.rgb, smoothstep(190.0, 250.0, weit));
                    #endif
                    if (nahe <= 0.0) return farbe;
                    HIGH vec3 k = floor(v_lokal * 2.0);
                    HIGH vec3 m = floor(k * 0.25);
                    float z = zufall(k.xz + k.y * 7.31) - 0.5 + (zufall(m.zx + m.y * 3.17) - 0.5) * 0.6;
                    farbe *= 1.0 + z * 0.13 * nahe;
                    float nass = u_specularColor.b, matt = 1.0;
                    #ifdef colorFlag
                    // In der Nacht ist der Asphalt feucht und glänzt, auch wenn es nicht regnet
                    // Wiese, Erde und Sand saugen das Wasser auf, nur Stein und Asphalt spiegeln richtig
                    { float gx = max(v_color.r, max(v_color.g, v_color.b)), gn = min(v_color.r, min(v_color.g, v_color.b)); matt = 1.0 - 0.82 * smoothstep(0.18, 0.4, 1.0 - gn / max(gx, 0.01)); }
                    if (u_wetter.z > 0.0 && normal.y > 0.8 && u_specularColor.r < 0.5) { float gr = max(v_color.r, max(v_color.g, v_color.b)); nass = max(nass, u_wetter.z * (1.0 - smoothstep(0.34, 0.62, gr)) * step(gr - min(v_color.r, min(v_color.g, v_color.b)), 0.1)); }
                    #endif
                    if (nass > 0.01 && normal.y > 0.8) { // Regen: Der Boden wird dunkler und spiegelt, in Pfützen am stärksten
                        HIGH vec2 q = ort.xz * 0.45;
                        float tief = smoothstep(0.35, 0.75, 0.5 + 0.25 * sin(q.x + 1.7 * sin(q.y * 0.6)) + 0.25 * sin(q.y * 1.3 + 1.3 * sin(q.x * 0.7)));
                        float s = (0.1 + 0.3 * tief + 0.45 * pow(1.0 - max(blick.y, 0.0), 3.0)) * nass * nahe;
                        vec2 welle = vec2(zufall(k.xz) - 0.5, zufall(k.zx) - 0.5) * 0.012 * (1.0 - tief);
                        if (u_wetter.y > 0.05 && weit < 22.0) { // Jeder Tropfen zieht einen Ring
                            for (int i = 0; i < 2; i++) { HIGH vec2 w = ort.xz * (i == 0 ? 1.7 : 2.6) + float(i) * 3.7; HIGH vec2 z = floor(w); float t = u_wetter.x * (0.9 + 0.5 * zufall(z)) + zufall(z.yx + 3.0) * 7.0; HIGH vec2 m2 = z + floor(t); vec2 d = fract(w) - 0.3 - 0.4 * vec2(zufall(m2), zufall(m2.yx + 1.0)); float a = fract(t), l = length(d) + 0.001; float ring = max(1.0 - abs(l - a * 0.42) * 16.0, 0.0) * (1.0 - a) * step(zufall(m2 + 9.0), u_wetter.y); welle += d / l * ring * 0.03; s += ring * 0.12 * nass; }
                        }
                        HIGH float eb = -v_lightSpecular.y; vec3 him = himmel(abs(blick.y)) * 0.9;
                        // Rauer Asphalt zieht Lichter in die Länge, nur Pfützen spiegeln scharf
                        vec3 bild = spiegelbild(him, eb, welle); float lang = 0.035 * (1.0 - tief * 0.85);
                        if (weit < 48.0 && u_spiegelAn.x > 0.0) bild = bild * 0.4 + spiegelbild(him, eb, welle + vec2(0.002, lang)) * 0.25 + spiegelbild(him, eb, welle - vec2(0.002, lang)) * 0.2 + spiegelbild(him, eb, welle + vec2(-0.001, lang * 2.4)) * 0.15;
                        farbe = mix(farbe * (1.0 - 0.3 * nass * nahe), bild, min(s * 1.35, 0.85) * matt) + max(bild - 0.45, 0.0) * nass * nahe * 0.35 * matt;
                    }
                    return farbe;
                }
                float sonne = dot(v_lightDiffuse, vec3(0.33));
                if (u_specularColor.g > 0.5) {
                    // Wellen in Klötzchen, damit sie zum Rest der Stadt passen. In der Ferne werden sie flach, sonst flimmern sie
                    HIGH vec2 o = floor(ort.xz * 2.0) * 0.5;
                    HIGH float t = u_specularColor.r;
                    vec2 a = vec2(0.8, 0.6), b = vec2(-0.5, 0.866), c = vec2(0.97, -0.26);
                    float w1 = cos(dot(o, a) * 0.9 + t * 1.3), w2 = cos(dot(o, b) * 1.7 + t * 1.9), w3 = cos(dot(o, c) * 0.31 - t * 0.7);
                    float nah = 1.0 / (1.0 + weit * 0.02);
                    vec2 g = (a * w1 + b * w2 * 0.7 + c * w3) * (0.075 * nah + 0.012);
                    vec3 n = normalize(vec3(-g.x, 1.0, -g.y));
                    float f = 0.07 + 0.78 * pow(1.0 - max(dot(n, blick), 0.0), 3.4);
                    vec3 r = reflect(-blick, n);
                    float kamm = (w1 + w2 * 0.7 + w3) * 0.05 * nah;
                    vec3 meer = mix(farbe * (0.92 + kamm * 2.0) + kamm * 0.12 * sonne, spiegelbild(himmel(abs(r.y)), -v_lightSpecular.y, -n.xz * vec2(0.22, 0.45) * nah), f) + vec3(1.0, 0.9, 0.68) * pow(max(dot(r, v_sonne), 0.0), 90.0) * sonne * 0.9;
                    // Gegen den Rand wird es das Meer der Fernsicht, sonst sieht man dort eine Kante
                    if (u_rand > 0.0) { float h = max(blick.y, 0.0); meer = mix(meer, mix(farbe, himmel(h), 0.07 + 0.78 * pow(1.0 - h, 3.4)), smoothstep(0.5, 0.97, weit / u_rand)); }
                    return meer;
                }
                if (u_specularColor.r < -1.5) { // Lack: nur der Himmel und ein Lichtpunkt der Sonne
                    vec3 l = reflect(-blick, normal);
                    float s = 0.1 + 0.55 * pow(1.0 - max(dot(normal, blick), 0.0), 3.0);
                    float w = u_spiegelAn.z;
                    vec3 b = himmel(max(l.y, 0.0));
                    if (w > 0.0) b = mix(b, textureCube(u_wuerfel, l).rgb, w);
                    return mix(farbe, b, s * max(step(-0.05, l.y), w)) + vec3(1.0, 0.95, 0.85) * pow(max(dot(l, v_sonne), 0.0), 40.0) * sonne * 0.5;
                }
                float auto_ = step(u_specularColor.r, -0.5);
                float h = mix(zufall(vec2(floor((ort.x + ort.z) * 0.34), floor(ort.y * 0.333))), 0.5, auto_);
                #ifdef colorFlag
                if (auto_ < 0.5 && v_color.a < 0.75) { // Schaufenster
                    vec3 innen = auslage(-blick, normal, weit), l = reflect(-blick, normal), g = himmel(max(l.y, 0.0)); if (u_spiegelAn.z > 0.0) g = mix(g, textureCube(u_wuerfel, l).rgb, u_spiegelAn.z * 0.7);
                    return mix(innen, g, (0.1 + 0.5 * pow(1.0 - max(dot(normal, blick), 0.0), 3.0)) * (1.0 - 0.6 * u_specularColor.b)) + vec3(1.0, 0.92, 0.75) * pow(max(dot(l, v_sonne), 0.0), 120.0) * sonne;
                }
                #endif
                if (u_specularColor.b > 0.02 && auto_ < 0.5) { // Nachts ist jedes Zimmer anders hell, warm oder kühl, und das Licht kommt von der Decke
                    HIGH vec2 z = vec2(floor((ort.x + ort.z) * 0.34), floor(ort.y * 0.333));
                    float z1 = zufall(z + 5.0), z2 = zufall(z.yx + 11.0), hoehe = fract(ort.y * 0.333);
                    vec3 raum = mix(vec3(1.0, 0.93, 0.8), vec3(0.85, 0.96, 1.15), step(0.8, z2)) * (0.3 + 0.6 * z1) * (0.55 + 0.65 * hoehe);
                    vec3 weitweg = farbe * raum;
                    float nah = (1.0 - smoothstep(28.0, 46.0, weit)) * step(abs(normal.y), 0.3) * u_fein;
                    if (nah > 0.0 && dot(farbe, vec3(0.33)) > 0.25) { // Hinter der Scheibe steht ein Zimmer: Ich verfolge den Blick bis zur Rückwand, zur Seite, zum Boden oder zur Decke
                        vec3 e = -blick; HIGH float u = fract((ort.x + ort.z) * 0.34) * 2.94, y = fract(ort.y * 0.333) * 3.0; float du = e.x * abs(normal.z) + e.z * abs(normal.x), dz = max(-dot(e, normal), 0.04), tief = 2.4 + 1.6 * z1;
                        float tb = tief / dz, ts = (du > 0.0 ? 2.94 - u : u) / max(abs(du), 0.001), tv = (e.y > 0.0 ? 3.0 - y : y) / max(abs(e.y), 0.001), t = min(tb, min(ts, tv));
                        HIGH vec2 q = vec2(u + du * t, y + e.y * t); float hinten = dz * t / tief; vec3 w = z2 > 0.66 ? vec3(1.0, 0.86, 0.7) : z2 > 0.33 ? vec3(0.86, 0.95, 0.9) : vec3(1.0, 0.95, 0.86);
                        if (t == tb) { HIGH vec2 b = floor(q * 2.5); float m = zufall(b + z * 3.1); w *= 0.62; // Rückwand mit Regal, Schrank und Bildern
                            if (q.y < 1.9 && zufall(vec2(floor(q.x * 0.9), z.x + z.y)) > 0.35) w = mix(vec3(0.42, 0.26, 0.15), vec3(0.5 + 0.5 * m, 0.4 + 0.4 * zufall(b.yx), 0.35), step(0.16, fract(q.y * 2.5)) * step(0.35, m)); }
                        else if (t == ts) w *= 0.78 - 0.2 * hinten; else if (e.y < 0.0) w = vec3(0.5, 0.34, 0.22) * (1.0 - 0.3 * hinten); else w = vec3(1.0) * (1.05 - 0.25 * hinten) + step(abs(q.x - 1.47), 0.5) * step(abs(hinten - 0.5), 0.2) * 0.9;
                        weitweg = mix(weitweg, farbe * w * (0.5 + 0.55 * z1) * (0.75 + 0.35 * q.y * 0.333) * 1.15, nah);
                    }
                    farbe = mix(farbe, weitweg, u_specularColor.b * max(1.0 - weit * 0.004, 0.35));
                }
                vec3 n = normalize(normal + (h - 0.5) * vec3(0.05, 0.07, 0.05));
                vec3 r = reflect(-blick, n);
                // Gegenüber stehen Häuser: Unten spiegelt sich eine Silhouette, darüber der Himmel
                float haus = step(r.y, 0.05 + 0.24 * zufall(vec2(floor(atan(r.x, r.z) * 6.0), 3.0)));
                vec3 bild = mix(himmel(r.y), u_fogColor.rgb * vec3(0.32, 0.36, 0.43), haus);
                if (auto_ > 0.5 && u_spiegelAn.z > 0.0) bild = mix(bild, textureCube(u_wuerfel, r).rgb, u_spiegelAn.z);
                if (auto_ < 0.5 && u_spiegelAn.z > 0.0) bild = mix(bild, textureCube(u_wuerfel, r).rgb, u_spiegelAn.z * 0.6 * max(1.0 - weit * 0.014, 0.0)); // Schaufenster und Scheiben zeigen die Strasse
                float f = (0.2 + 0.1 * h + 0.55 * pow(1.0 - max(dot(n, blick), 0.0), 3.0)) * (1.0 - 0.9 * u_specularColor.b);
                return mix(farbe, bild, f) + vec3(1.0, 0.92, 0.75) * pow(max(dot(r, v_sonne), 0.0), 120.0) * sonne * 1.2;
            }
            #endif
            """;
}
