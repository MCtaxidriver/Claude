package ch.blockcity.innen;

import ch.blockcity.GameWorld;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.PixelFont;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import java.util.Locale;
import java.util.Random;

/** Beschriftete Ladenschilder über den Türen. Jeder Betrieb trägt einen eigenen Namen. */
public final class Schilder implements Disposable {
    private static final float SICHT = 75f;
    private static final String[] LEUTE = {"Frei", "Meier", "Keller", "Huber", "Moser", "Gerber", "Baumann", "Zbinden", "Wyss", "Brunner", "Lüthi", "Rossi", "Bianchi", "Suter", "Kunz", "Marti", "Steiner", "Aebi", "Roth", "Graf"};
    private static final String[] ORTE = {"Sonne", "Krone", "Linde", "Bären", "Adler", "Rössli", "Anker", "Hirschen", "Mond", "Stern", "Löwen", "Post"};

    private final PixelFont schrift = new PixelFont();
    private static final int MAX = 8000;
    private final float[] ecken = new float[MAX * 6];
    private final Mesh mesh = new Mesh(false, MAX, MAX / 4 * 6, VertexAttribute.Position(), VertexAttribute.ColorPacked(), VertexAttribute.TexCoords(0));
    private final ShaderProgram shader = new ShaderProgram(
            "attribute vec3 a_position; attribute vec4 a_color; attribute vec2 a_texCoord0; uniform mat4 u_m; varying vec4 v_c; varying vec2 v_t;"
            + " void main(){ v_c = a_color; v_c.a *= 255.0/254.0; v_t = a_texCoord0; gl_Position = u_m * vec4(a_position,1.0); }",
            "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec4 v_c; varying vec2 v_t; uniform sampler2D u_t; uniform float u_licht;"
            + " void main(){ float a = texture2D(u_t, v_t).a * v_c.a; if (a < 0.02) discard; gl_FragColor = vec4(v_c.rgb * u_licht, a); }");
    private int n, k;
    private Tuer tuer;
    private float mass;
    private float timer;

    public Schilder() {
        short[] idx = new short[MAX / 4 * 6];
        for (int i = 0, e = 0; i < idx.length; e += 4) { idx[i++] = (short) e; idx[i++] = (short) (e + 1); idx[i++] = (short) (e + 2); idx[i++] = (short) (e + 2); idx[i++] = (short) (e + 3); idx[i++] = (short) e; }
        mesh.setIndices(idx);
        if (!shader.isCompiled()) Gdx.app.error("Schilder", shader.getLog());
    }

    /** Name des Betriebs oder null, wenn an der Tür keiner steht. */
    public static String name(Tuer t) {
        if (t.stock > 0 || t.haus.name != null && t.ort == null) return null;
        if (t.ort != null) return t.ort.name;
        Random z = new Random(t.nr * 7919L + 5);
        z.nextInt();
        String wer = LEUTE[z.nextInt(LEUTE.length)], ort = ORTE[z.nextInt(ORTE.length)];
        int k = z.nextInt(3);
        return switch (t.vorlage) {
            case CAFE -> k == 0 ? "Cafe " + wer : k == 1 ? "Kaffeebar " + ort : "Bohne & Co";
            case RESTAURANT -> "Restaurant " + ort;
            case BAR -> k == 0 ? ort + " Bar" : k == 1 ? "Pub " + wer : "Bar 1" + z.nextInt(10);
            case SUPERMARKT -> k == 0 ? "Quartierladen" : k == 1 ? "Markt " + wer : "Frischmarkt";
            case FITNESS -> k == 0 ? "Fit " + wer : "Muskelwerk";
            case PRAXIS -> "Praxis Dr. " + wer;
            case BUERO -> k == 0 ? wer + " AG" : k == 1 ? wer + " Treuhand" : wer + " & Partner";
            case WASCHKUECHE -> k == 0 ? "Waschsalon" : "Waschsalon " + wer;
            case SPIELSALON -> k == 0 ? "Pixelhalle" : k == 1 ? "Level 9" : "Spielsalon " + ort;
            case SCHULZIMMER -> k == 0 ? "Musikschule" : k == 1 ? "Sprachschule" : "Schule " + ort;
            case LAGER -> wer + " Logistik";
            case WERKSTATT -> "Garage " + wer;
            case WEINKELLER -> "Weingut " + wer;
            case BAECKEREI -> "Bäckerei " + wer;
            case COIFFEUR -> k == 0 ? "Coiffeur " + wer : k == 1 ? "Haarscharf" : "Salon " + wer;
            case BLUMEN -> k == 0 ? "Blumen " + wer : "Blütenreich";
            case BUCHLADEN -> k == 0 ? "Leseratte" : "Bücher " + wer;
            case ELEKTRONIK -> k == 0 ? "Volt" : wer + " Elektronik";
            case POST -> "Post";
            case MUSEUM -> k == 0 ? "Naturmuseum" : "Stadtmuseum";
            case KINO -> "Kino " + ort;
            case PIZZERIA -> k == 0 ? "Da " + wer : "Pizzeria " + (k == 1 ? "Roma" : "Napoli");
            case APOTHEKE -> ort + " Apotheke";
            case MUSIKLADEN -> k == 0 ? "Musik " + wer : "Saitenklang";
            case GALERIE -> "Galerie " + wer;
            case BOXCLUB -> "Boxclub " + ort;
            case ZOOLADEN -> k == 0 ? "Pfote & Flosse" : "Zoo " + wer;
            case EINSTELLHALLE -> "Parkhaus";
            case SPIELZEUG -> k == 0 ? "Teddyland" : "Spielwaren " + wer;
            case SCHREINEREI -> "Schreinerei " + wer;
            case BRAUEREI -> "Brauerei " + ort;
            case KITA -> k == 0 ? "Kita Käfer" : k == 1 ? "Kita Zwergli" : "Kita " + ort;
            case BROCKENHAUS -> "Brocki " + wer;
            case VEREIN -> k == 0 ? "Jassclub" : "Verein " + ort;
            case WELLNESS -> "Wellness " + ort;
            case BIBLIOTHEK -> "Bibliothek";
            default -> null;
        };
    }

    /** Alle sichtbaren Schilder liegen in einem Mesh, das ist auf dem Handy ein einziger Zeichenaufruf. */
    public void zeichnen(GameWorld w, RenderContext ctx, float dt, float licht) {
        if (w.city.tueren == null || InnenSystem.kameraDrin || ctx.cam.position.y > 60) return;
        float px = ctx.cam.position.x, pz = ctx.cam.position.z;
        if ((timer -= dt) <= 0) { timer = 0.4f; bauen(w, px, pz); }
        if (n == 0) return;
        GL20 gl = Gdx.gl;
        gl.glEnable(GL20.GL_DEPTH_TEST); gl.glDepthFunc(GL20.GL_LEQUAL); gl.glDepthMask(false);
        gl.glDisable(GL20.GL_CULL_FACE);
        gl.glEnable(GL20.GL_BLEND); gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        gl.glActiveTexture(GL20.GL_TEXTURE0);
        schrift.textur().bind();
        shader.bind();
        shader.setUniformMatrix("u_m", ctx.cam.combined);
        shader.setUniformi("u_t", 0);
        shader.setUniformf("u_licht", licht);
        mesh.render(shader, GL20.GL_TRIANGLES, 0, n / 4 * 6);
        gl.glDepthMask(true);
        gl.glDisable(GL20.GL_BLEND); gl.glDisable(GL20.GL_DEPTH_TEST);
    }

    private void bauen(GameWorld w, float px, float pz) {
        n = 0; k = 0;
        for (Tuer t : w.city.tueren.alle) {
            float dx = t.x - px, dz = t.z - pz, d2 = dx * dx + dz * dz;
            if (d2 >= SICHT * SICHT || t.v(px, pz) > -0.3f) continue; // zu weit weg oder von hinten
            if (t.schild == null) { String s = name(t); t.schild = s == null ? "" : s.toUpperCase(Locale.ROOT); t.markise = ch.blockcity.render.CityRenderer.markise(w.city, t); }
            if (t.schild.isEmpty()) continue;
            String s = ch.blockcity.ui.Sprache.schild(t.schild);
            float alpha = Math.min(1, (SICHT - (float) Math.sqrt(d2)) / 15f), b = schrift.width(s, 1);
            tuer = t; mass = Math.min(0.075f, 6.4f / b);
            quad(schrift.weiss(), -b / 2 - 5, -5, b + 10, 18, 0, farbe(t.rahmen, 0.45f, alpha));
            quad(schrift.weiss(), -b / 2 - 4, -4, b + 8, 16, 0.03f, farbe(t.rahmen, 1, alpha));
            boolean hell = (t.rahmen >> 16 & 255) * 0.3f + (t.rahmen >> 8 & 255) * 0.6f + (t.rahmen & 255) * 0.1f > 150;
            float f = farbe(hell ? 0x1a1a1f : 0xfffff0, 1, alpha), x = -b / 2;
            for (int i = 0; i < s.length(); i++, x += PixelFont.ADV) {
                TextureRegion g = schrift.zeichen(s.charAt(i));
                if (g != null) quad(g, x, 0, PixelFont.GW, PixelFont.GH + PixelFont.ACC, 0.06f, f);
            }
        }
        if (n > 0) mesh.setVertices(ecken, 0, k);
    }

    private void quad(TextureRegion g, float x, float y, float w, float h, float vor, float f) {
        if (n + 4 > MAX) return;
        ecke(x, y, vor, f, g.getU(), g.getV2()); ecke(x + w, y, vor, f, g.getU2(), g.getV2()); ecke(x + w, y + h, vor, f, g.getU2(), g.getV()); ecke(x, y + h, vor, f, g.getU(), g.getV());
        n += 4;
    }
    /** x läuft für jemanden vor dem Haus von links nach rechts. */
    private void ecke(float x, float y, float vor, float f, float u, float v) {
        Tuer t = tuer;
        if (t.markise) { vor += 1.6f; y += 7; }
        ecken[k++] = t.x - t.nx * (0.42f + vor) - t.nz * x * mass; ecken[k++] = t.hoehe + 0.95f + y * mass; ecken[k++] = t.z - t.nz * (0.42f + vor) + t.nx * x * mass;
        ecken[k++] = f; ecken[k++] = u; ecken[k++] = v;
    }
    private static float farbe(int f, float l, float a) { return Color.toFloatBits((f >> 16 & 255) / 255f * l, (f >> 8 & 255) / 255f * l, (f & 255) / 255f * l, a); }

    @Override public void dispose() { mesh.dispose(); shader.dispose(); schrift.dispose(); }
}
