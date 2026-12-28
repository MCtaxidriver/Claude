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
    /** Setzt bei einer Villa die Scheiben der Stadt ein, mit Spiegelung am Tag und Zimmern in der Nacht. */
    public static com.badlogic.gdx.graphics.g3d.ModelInstance stadtscheiben(com.badlogic.gdx.graphics.g3d.ModelInstance i) { CityRenderer c = CityRenderer.letzter; if (c != null) for (var n : i.nodes) for (var p : n.parts) if ("villenglas".equals(p.material.id)) p.material = c.windowMat; return i; }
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
        return s.replace("void main() {", "#ifdef specularFlag\nvarying vec3 v_lokal;\nvarying vec3 v_lokalN;\nvarying vec3 v_sonne;\n#endif\nvoid main() {").replace("v_lightSpecular = vec3(0.0);", "v_lightSpecular = u_cameraPosition.xyz - pos.xyz; v_sonne = vec3(0.0, 1.0, 0.0); v_lokal = a_position; v_lokalN = a_normal;")
                .replace("v_lightSpecular += value * pow(halfDotView, u_shininess);", "v_sonne = lightDir;");
    }

    static String punkte(String s) {
        return s.replace("varying vec3 v_lightSpecular;", "varying HIGH vec3 v_lightSpecular;\nvarying HIGH vec3 v_lokal;\nvarying vec3 v_lokalN;\nvarying vec3 v_sonne;\nuniform HIGH vec4 u_cameraPosition;")
                .replace("uniform vec4 u_specularColor;", "uniform HIGH vec4 u_specularColor;")
                .replace("vec3 specular = u_specularColor.rgb * v_lightSpecular;", "#if defined(fogFlag)\n\t\t\tvec3 specular = diffuse.rgb * lampenlicht(-v_lightSpecular, normal);\n\t\t#else\n\t\t\tvec3 specular = vec3(0.0);\n\t\t#endif")
                // Schatten liegen auf dem Wasser nur schwach
                .replace("(getShadow() * v_lightDiffuse + v_ambientLight)", "(mix(getShadow(), 1.0, clamp(u_specularColor.g, 0.0, 1.0) * 0.65) * v_lightDiffuse + v_ambientLight)")
                .replace("void main() {", "#if defined(specularColorFlag) && defined(fogFlag) && defined(lightingFlag)\n" + Licht.funktion("HIGH") + "#endif\n" + HILFE + "void main() {")
                .replace("\t#ifdef fogFlag\n\t\tgl_FragColor.rgb = mix(", "\t#if defined(specularColorFlag) && defined(fogFlag) && defined(lightingFlag)\n\t\tgl_FragColor.rgb = glanz(gl_FragColor.rgb, normal);\n\t#endif\n\t#ifdef fogFlag\n\t\tgl_FragColor.rgb = mix(");
    }

    private static final String HILFE = """
            #if defined(specularColorFlag) && defined(fogFlag) && defined(lightingFlag)
            uniform float u_fein;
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
                    if (nahe <= 0.0) return farbe;
                    HIGH vec3 k = floor((v_lokal - v_lokalN * 0.03) * 2.0);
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
                    return mix(farbe * (0.92 + kamm * 2.0) + kamm * 0.12 * sonne, spiegelbild(himmel(abs(r.y)), -v_lightSpecular.y, -n.xz * vec2(0.22, 0.45) * nah), f) + vec3(1.0, 0.9, 0.68) * pow(max(dot(r, v_sonne), 0.0), 90.0) * sonne * 0.9;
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
