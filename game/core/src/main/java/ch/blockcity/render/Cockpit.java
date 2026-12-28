package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.aircraft.Aircraft;
import ch.blockcity.aircraft.Airplane;
import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.boats.Boat;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.entity.Wunderwagen;
import ch.blockcity.ui.PixelFont;
import ch.blockcity.vehicles.VehicleType;
import ch.blockcity.weather.WeatherSystem;
import ch.blockcity.weltraum.Bau;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * Was ich aus den eigenen Augen von mir und meinem Fahrzeug sehe: Lenkrad, Hände, Anzeigen, Spiegel, Scheibenwischer. Alles liegt im
 * Raum des Fahrzeugs, x zeigt nach links, y nach oben, z nach vorn. Ich zeichne es ganz am Schluss mit eigener Tiefe, darum steckt nie
 * eine Wand im Armaturenbrett.
 */
public final class Cockpit {
    static final int KEINS = 0, AUTO = 1, LASTER = 2, TOEFF = 3, BOOT = 4, JETSKI = 5, FLUGZEUG = 6, KAMPFJET = 7, HELI = 8, PANZER = 9, SCHLITTEN = 10, BRUECKE = 11;
    /** Sitzplatz: Augen, halbe Innenbreite, Fensterkante, Dach, Fuss und Kopf der Frontscheibe vor den Augen, Neigung und Grösse des Lenkrads. */
    public static final class Sitz { int art; public float x, y, z; float b, gurt, dach, fuss, kopf, tief, neig = 24, rad = .18f; int stoff = 0x4a4d55, holz = 0x6a6f78, zier = 0xc8cdd4, lack = 0xc0c0c0, sitz = 0x34363c; float[] haube; int streif = -1; boolean renn; Mesh netz; int ecken; }
    private static final ObjectMap<String, Sitz> SITZE = new ObjectMap<>();
    private static final int HAUT = 0xeec29a;

    // ---------------------------------------------------------------- Wo sitze ich?
    private static Vehicle zuletzt; private static Sitz zuletztS;
    /** Sitzplatz in diesem Fahrzeug, oder null, wenn es keinen eigenen Innenraum hat. */
    public static Sitz sitz(Vehicle v) {
        if (v == null || v.exploded) return null; if (v == zuletzt) return zuletztS; zuletzt = v; String k = key(v); if (k == null) return zuletztS = null;
        Sitz s = SITZE.get(k); if (s == null) SITZE.put(k, s = neu(v)); return zuletztS = s;
    }
    private static String key(Vehicle v) { return v instanceof Car c && c.type != null ? c.type.id + (c.lack() == null ? 0 : Color.rgb888(c.lack())) : v instanceof Boat b ? "boot" + b.kind : v instanceof Airplane a ? "flug" + a.length : v instanceof Helicopter h ? "heli" + h.big : null; }
    private static Sitz neu(Vehicle v) {
        Sitz s = new Sitz();
        if (v instanceof Car c) {
            VehicleType t = c.type; float L = t.length, W = t.width, top = t.wheelR + t.bodyH; if (c.lack() != null) s.lack = Color.rgb888(c.lack());
            s.b = W / 2 - .09f; s.x = W * .21f; s.fuss = 1.0f; s.kopf = .46f; s.tief = 1.6f;
            if (t.price >= 120000 && t.style == VehicleType.STYLE_CAR) { s.stoff = 0x3a3b42; s.holz = 0x50535c; s.sitz = 0x8a2a24; s.zier = 0xc8a050; } else if (t.id.equals("luxury")) { s.stoff = 0x5a4434; s.holz = 0x6a4326; s.sitz = 0xc8a880; s.zier = 0xd8c090; } else if (t.price < 5000) { s.stoff = 0x666a72; s.holz = 0x7a7e86; s.sitz = 0x4a5a78; } else if (t.police) { s.stoff = 0x3c4048; s.sitz = 0x2a3040; }
            switch (t.style) {
                case VehicleType.STYLE_BIKE -> { s.art = t.id.equals("schlitten") ? SCHLITTEN : TOEFF; s.x = 0; s.y = c.riderY + (s.art == SCHLITTEN ? 1.42f : 1.62f); s.z = c.riderZ + .22f; s.b = t.id.equals("scooter") ? .3f : .34f; if (t.id.equals("sportbike")) { s.y -= .16f; s.z += .12f; } }
                case VehicleType.STYLE_PANZER -> { s.art = PANZER; s.x = 0; s.y = 2.45f; s.z = .6f; }
                case VehicleType.STYLE_TRUCK, VehicleType.STYLE_BUS, VehicleType.STYLE_VAN -> { boolean bus = t.style == VehicleType.STYLE_BUS, van = t.style == VehicleType.STYLE_VAN; s.art = LASTER; s.x = W * .24f; s.y = bus ? 2.05f : van ? top + t.cabinH * .52f : top + t.cabinH * .62f; s.z = L / 2 - (bus ? 1.15f : van ? L * .13f + .95f : 1.15f); s.fuss = van ? .95f : .8f; s.kopf = van ? .72f : .66f; s.neig = van ? 38 : 52; s.rad = van ? .2f : .25f; s.tief = bus ? 7 : .55f; }
                case VehicleType.STYLE_PICKUP -> { s.art = AUTO; s.y = top + t.cabinH * .5f; s.z = L * .34f - 1.02f; s.tief = .7f; }
                default -> { s.art = AUTO; s.y = top + Math.max(.34f, t.cabinH * .55f); s.z = L * (t.cabinShift + t.cabinLen * .5f) - .98f; if (t.id.equals("traktor")) { s.art = LASTER; s.x = 0; s.y = 2.15f; s.z = -.35f; s.neig = 45; s.rad = .22f; s.tief = .5f; } }
            }
            boolean hoch = s.art == LASTER; s.gurt = s.y - (hoch ? .36f : .25f); s.dach = s.y + (hoch ? .48f : .265f); haube(s, t);
        } else if (v instanceof Boat b) {
            s.x = b.kind == Boat.FISH ? .3f : 0; s.lack = 0xf0f0ec; s.stoff = 0x3a4a5a; s.holz = 0x9a6a3c;
            if (b.kind == Boat.JET) { s.art = JETSKI; s.y = b.riderY + 1.55f; s.z = b.riderZ + .3f; s.b = .34f; s.lack = 0x20a0c0; } else if (b.kind == Boat.SPEED) { s.art = BOOT; s.y = b.riderY + 1.62f; s.z = b.riderZ + .1f; s.b = .85f; s.gurt = s.y - .42f; s.dach = s.y - .06f; s.fuss = 1; s.kopf = .8f; s.neig = 35; }
            else { s.art = BRUECKE; boolean y = b.kind == Boat.YACHT; s.y = y ? 5.3f : 3.6f; s.z = y ? 1.8f : b.length * .1f; s.b = 1.25f; s.gurt = s.y - .42f; s.dach = s.y + .5f; s.fuss = 1.15f; s.kopf = 1.05f; s.neig = 20; s.rad = .3f; s.tief = 1.2f; }
        } else if (v instanceof Helicopter h) { s.art = HELI; s.x = h.big ? .5f : .38f; s.y = h.big ? .75f : .62f; s.z = h.big ? 2.5f : .75f; s.b = h.big ? 1.05f : .88f; s.gurt = s.y - .5f; s.dach = s.y + .34f; s.fuss = 1.15f; s.kopf = .55f; s.tief = 1; s.lack = 0x3a4048; }
        else if (v instanceof Airplane a) { boolean f = a.spec == Airplane.F35; s.art = f ? KAMPFJET : FLUGZEUG; boolean st = a.spec == Airplane.STUNT, pr = a.spec == Airplane.PROP; s.x = f || st ? 0 : pr ? .24f : .5f; s.y = f ? 1.32f : st ? 1.0f : pr ? 1.08f : a.duese() && a.length > 25 ? 1.4f : .82f; s.z = f ? 3.2f : st ? -.6f : pr ? .45f : a.length * .5f - 2.1f; s.b = f || st ? .42f : pr ? .56f : 1.05f; s.gurt = s.y - .3f; s.dach = s.y + .3f; s.fuss = .95f; s.kopf = f || st ? .5f : .42f; s.tief = .9f; s.lack = f ? 0x5a6068 : 0xe8e8e8; }
        else return null;
        return s;
    }

    /** Motorhaube: Anfang, Ende, halbe Breite, Höhe hinten und vorn. */
    private static void haube(Sitz s, VehicleType t) {
        float L = t.length, top = t.wheelR + t.bodyH; boolean trak = t.id.equals("traktor"); if (s.art == AUTO) s.haube = new float[]{s.z + s.fuss + .06f, L / 2 - .02f, t.width * .47f, Math.min(top, s.gurt - .03f), Math.min(top, s.gurt - .03f) - (t.style == VehicleType.STYLE_PICKUP || t.id.equals("suv") ? .05f : .13f)}; else if (trak) s.haube = new float[]{s.z + .9f, L / 2 + .1f, .42f, 1.62f, 1.55f}; else if (t.style == VehicleType.STYLE_VAN) s.haube = new float[]{s.z + s.fuss + .06f, L / 2, t.width * .46f, s.gurt - .12f, s.gurt - .3f};
        s.streif = t.stripe && !t.siren && t.accent != null ? Color.rgb888(t.accent) : -1; s.renn = t.price >= 40000 && t.style == VehicleType.STYLE_CAR && !t.siren;
    }
    /** Von diesen Fahrzeugen zeichne ich in der Ego-Sicht nur, was hier steht. Von innen sähe man sonst die Unterseite des Dachs. */
    static boolean ersetzt(GameWorld w, Vehicle v) { if (v == null || v != w.player.vehicle || !w.camera.firstPerson(w)) return false; Sitz s = sitz(v); return s != null && (s.art == AUTO || s.art == LASTER || s.art == PANZER || s.art == BRUECKE || s.art == HELI || s.art == FLUGZEUG || s.art == KAMPFJET); }

    // ---------------------------------------------------------------- Zeichnen
    private final ShaderProgram licht = new ShaderProgram(
            "attribute vec3 a_position; attribute vec3 a_normal; attribute vec4 a_color; uniform mat4 u_pv; uniform vec3 u_ambient; uniform vec3 u_sonne; uniform vec3 u_strahl; uniform vec3 u_lampe; varying vec4 v_c;\n"
            + "void main() { float s = max(-dot(a_normal, u_strahl), 0.0); vec3 l = u_ambient * (0.8 + 0.2 * a_normal.y) + u_sonne * s + u_lampe * (0.6 + 0.4 * a_normal.y); float g = step(a_color.a, 0.6); v_c = vec4(a_color.rgb * mix(l, vec3(1.0), g), a_color.a); gl_Position = u_pv * vec4(a_position, 1.0); }",
            "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec4 v_c; uniform float u_glas; void main() { gl_FragColor = vec4(v_c.rgb, mix(1.0, v_c.a, u_glas)); }");
    private final ShaderProgram bild = new ShaderProgram("attribute vec3 a_position; attribute vec2 a_texCoord0; uniform mat4 u_pv; varying vec2 v_t; void main() { v_t = a_texCoord0; gl_Position = u_pv * vec4(a_position, 1.0); }",
            "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec2 v_t; uniform sampler2D u_t; uniform vec3 u_ton; void main() { gl_FragColor = vec4(texture2D(u_t, v_t).rgb * u_ton, 1.0); }");
    private static final int MAX = 24000;
    private final Mesh lebt = new Mesh(false, MAX, 0, VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.ColorPacked());
    private final Mesh tafel = new Mesh(false, 24, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0));
    private final PerspectiveCamera cam = new PerspectiveCamera(); private final Bau b = new Bau(), g = new Bau();
    private final Quaternion q = new Quaternion(); private final Matrix4 m = new Matrix4(), rad = new Matrix4(); private final Vector3 v1 = new Vector3(), v2 = new Vector3(), sonne = new Vector3(), a = new Vector3(), e = new Vector3(); private final Color am = new Color(), so = new Color(), la = new Color();
    private float zeit, lenk, gas, blink, regenT, uhr; private final float[] ecke = new float[20];
    Cockpit() { Nass.ablegen(licht); Nass.ablegen(bild); if (!licht.isCompiled()) Gdx.app.error("Cockpit", licht.getLog()); if (!bild.isCompiled()) Gdx.app.error("Cockpit", bild.getLog()); }

    /** Lampen, an denen ich vorbeifahre, streifen durch den Innenraum. */
    private void streiflicht(Licht l, Vector3 p) { la.set(0, 0, 0, 1); if (l.nacht <= 0) return; for (int i = 0; i < l.n; i++) { float d = Vector3.dst(l.ort[i * 3], l.ort[i * 3 + 1], l.ort[i * 3 + 2], p.x, p.y, p.z), k = Math.max(0, 1 - d / 17); k *= k * l.nacht * .7f; la.r += l.ton[i * 3] * k; la.g += l.ton[i * 3 + 1] * k; la.b += l.ton[i * 3 + 2] * k; } la.clamp(); }

    void zeichnen(GameWorld w, PerspectiveCamera c, ModelBatch batch, com.badlogic.gdx.graphics.g3d.Environment env, com.badlogic.gdx.graphics.g3d.environment.DirectionalLight sun, Color ambient, Licht l, Texture hinten, boolean drinnen, float dt) {
        if (!w.camera.firstPerson(w) || w.player.dead || w.player.verreist || !licht.isCompiled()) return; dt = Math.min(dt, .1f); zeit = (zeit + dt) % 3600;
        Player p = w.player; Vehicle v = p.vehicle; Sitz s = sitz(v); if (v != null && s == null) return;
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT); cam.fieldOfView = c.fieldOfView; cam.viewportWidth = c.viewportWidth; cam.viewportHeight = c.viewportHeight; cam.near = .025f; cam.far = 30; b.leeren(); g.leeren(); streiflicht(l, c.position);
        am.set(ambient).mul(v == null ? 1.08f : offen(s) ? 1.08f : 1.12f); so.set(sun.color).mul(v == null ? 1 : offen(s) ? 1 : .75f); if (drinnen) { am.add(.25f, .23f, .2f, 0); so.set(0, 0, 0, 1); }
        if (v == null) { zuFuss(w, c, batch, env, sun, dt); return; }
        (v instanceof Car car ? car.karosserie(m) : m.set(v.instance.transform)).getRotation(q, true); q.conjugate(); // Welt nach Fahrzeug
        sonne.set(sun.direction).mul(q); cam.position.set(s.x, s.y, s.z).add(w.camera.kopf); cam.direction.set(c.direction).mul(q); cam.up.set(c.up).mul(q); cam.update();
        float soll = v instanceof Car x ? x.steerVis * 2 : -steuer(w); lenk += (soll - lenk) * Math.min(1, dt * 14); gas = Math.min(1, gas + (Math.abs(v.speed) > 1 ? 1 : 0) * dt);
        if (s.netz == null) statisch(s, v); lebendig(w, v, s, dt);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST); Gdx.gl.glDepthFunc(GL20.GL_LEQUAL); Gdx.gl.glDepthMask(true); Gdx.gl.glDisable(GL20.GL_CULL_FACE); Gdx.gl.glDisable(GL20.GL_BLEND);
        setzen(0); s.netz.render(licht, GL20.GL_TRIANGLES, 0, s.ecken); schicken(b);
        tafeln(w, v, s, hinten);
        if (!g.leer()) { Gdx.gl.glEnable(GL20.GL_BLEND); Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); Gdx.gl.glDepthMask(false); setzen(1); schicken(g); Gdx.gl.glDepthMask(true); Gdx.gl.glDisable(GL20.GL_BLEND); }
    }
    private static boolean offen(Sitz s) { return s.art == TOEFF || s.art == JETSKI || s.art == BOOT || s.art == SCHLITTEN; }
    private static float steuer(GameWorld w) { return MathUtils.clamp(w.controls.moveX, -1, 1); }
    private void setzen(float glas) { licht.bind(); licht.setUniformMatrix("u_pv", cam.combined); licht.setUniformf("u_ambient", am.r, am.g, am.b); licht.setUniformf("u_sonne", so.r, so.g, so.b); licht.setUniformf("u_strahl", sonne); licht.setUniformf("u_lampe", la.r, la.g, la.b); licht.setUniformf("u_glas", glas); }
    private void schicken(Bau d) { int n = Math.min(MAX, d.ecken()); if (n == 0) return; n -= n % 3; lebt.setVertices(d.werte(), 0, n * 7); lebt.render(licht, GL20.GL_TRIANGLES, 0, n); }

    // ---------------------------------------------------------------- Fester Innenraum
    private void statisch(Sitz s, Vehicle v) {
        Bau d = new Bau(); float x = s.x, y = s.y, z = s.z, br = s.b, gu = s.gurt, da = s.dach, zf = z + s.fuss, zk = z + s.kopf, zh = z - s.tief; int st = s.stoff, h2 = Bau.heller(st, 1.35f), dk = Bau.heller(st, .65f), him = 0xb4b0a6;
        switch (s.art) {
            case AUTO, LASTER, BRUECKE -> {
                boolean gross = s.art == LASTER, br2 = s.art == BRUECKE; float dz = z + (gross ? .56f : .64f); int hell = br2 ? 0xe8e4d8 : h2;
                // Brett: Oberseite, Kante zum Fahrer, Kniebrett, Handschuhfach, Lüftung
                d.q(st, 0, gu - .05f, (dz + zf + .12f) / 2, br * 2 + .06f, .1f, zf + .12f - dz).q(dk, 0, gu - .27f, dz + .12f, br * 2, .36f, .2f).q(s.holz, 0, gu - .085f, dz - .006f, br * 2, .05f, .03f).q(s.zier, 0, gu - .115f, dz - .012f, br * 2, .008f, .02f);
                d.q(dk, 0, gu + .001f, zf - .02f, br * 1.7f, .012f, .05f); if (!br2) d.q(h2, -x, gu - .22f, dz + .012f, .4f, .15f, .02f).q(s.zier, -x, gu - .165f, dz - .002f, .07f, .014f, .012f);
                for (int k = 0; k < 4; k++) { float vx = k == 0 ? br - .08f : k == 1 ? .1f : k == 2 ? -.1f : -br + .08f; if (gross) vx *= 1.05f; d.q(0x101114, vx, gu - .055f, dz - .012f, .11f, .06f, .02f); for (int i = 0; i < 3; i++) d.q(h2, vx, gu - .072f + i * .018f, dz - .022f, .1f, .006f, .012f); }
                if (s.haube != null) { float[] q = s.haube; int n = 6; float l = (q[1] - q[0]) / n; for (int i = 0; i < n; i++) { float t = (i + .5f) / n, hy = q[3] + (q[4] - q[3]) * t * t, bb = q[2] * (1 - .07f * t * t); d.q(s.lack, 0, hy - .2f, q[0] + (i + .5f) * l, bb * 2, .4f, l + .004f).q(Bau.heller(s.lack, 1.06f), 0, hy + .012f, q[0] + (i + .5f) * l, bb * 1.1f, .024f, l + .004f); for (int k = -1; k <= 1; k += 2) d.q(Bau.heller(s.lack, 1.12f), k * bb * .88f, hy + .008f, q[0] + (i + .5f) * l, bb * .16f, .03f, l + .004f); if (s.streif >= 0) for (int k = -1; k <= 1; k += 2) d.q(s.streif, k * .13f, hy + .026f, q[0] + (i + .5f) * l, .16f, .006f, l + .004f); }
                    if (s.renn) for (int k = -1; k <= 1; k += 2) d.q(0x16171a, k * q[2] * .5f, q[3] + .02f, q[0] + (q[1] - q[0]) * .35f, .2f, .03f, .26f); d.q(0x16171a, 0, q[3] - .02f, q[0] - .03f, q[2] * 1.9f, .03f, .1f); }
                // Haube über den Instrumenten
                d.lage(m.setToTranslation(x, gu + .06f, dz + .05f)).q(st, 0, .058f, .01f, .4f, .016f, .1f).q(st, .2f, 0, 0, .016f, .13f, .1f).q(st, -.2f, 0, 0, .016f, .13f, .1f).lage(null).q(0x0c0d10, x, gu + .05f, dz + .06f, .4f, .12f, .02f);
                d.balken(dk, x, gu - .12f, dz + .04f, x, y - (gross ? .4f : .345f), z + (gross ? .45f : .48f), .07f, .07f); // Lenksäule
                // Mittelkonsole mit Bildschirm, Wählhebel und Handbremse
                float mx = gross ? x - .5f : 0; d.q(dk, mx, gu - .4f, z + .3f, .22f, .3f, .7f).q(s.holz, mx, gu - .245f, z + .28f, .2f, .012f, .6f).q(0x08090b, mx, gu - .01f, dz - .02f, .27f, .17f, .02f).q(s.zier, mx, gu - .01f, dz - .012f, .285f, .185f, .012f);
                for (int i = 0; i < 5; i++) d.q(h2, mx - .09f + i * .045f, gu - .135f, dz - .014f, .034f, .022f, .02f); if (!br2) { d.q(0x14151a, mx, gu - .19f, z + .33f, .03f, .11f, .03f).q(s.zier, mx, gu - .12f, z + .33f, .05f, .05f, .06f).q(0x14151a, mx - .07f, gu - .2f, z + .1f, .03f, .04f, .22f); }
                // Türen: Polster, Armlehne, Griff, Fensterheber, Kante unter dem Fenster
                for (int k = -1; k <= 1; k += 2) { float w = k * (br + .02f), lz = zf - zh, mz = (zf + zh) / 2; d.q(st, w, gu - .36f, mz, .05f, .7f, lz).q(h2, k * (br - .012f), gu - .2f, z + .15f, .03f, .16f, .9f).q(st, k * (br - .04f), gu - .27f, z + .1f, .1f, .05f, .5f).q(s.zier, k * (br - .03f), gu - .14f, z + .34f, .02f, .02f, .12f).q(s.holz, k * (br + .004f), gu - .012f, mz, .07f, .025f, lz); for (int i = 0; i < 2; i++) d.q(0x101114, k * (br - .05f), gu - .24f, z + .2f + i * .06f, .03f, .012f, .035f); }
                // Säulen, Dachrahmen, Himmel, Sonnenblenden
                float bo = br - (gross ? .02f : .09f); for (int k = -1; k <= 1; k += 2) { d.balken(him, k * (br + .02f), gu - .02f, zf + .02f, k * bo, da + .02f, zk, .05f, gross ? .08f : .06f); d.balken(him, k * bo, da, zk, k * bo, da, zh, .05f, .05f); float zb = z - (gross ? .3f : .22f); if (s.tief > .8f) d.balken(him, k * (br + .01f), gu, zb, k * bo, da, zb - .04f, .05f, .12f); d.balken(him, k * (br + .01f), gu, zh + .08f, k * bo, da, zh + .2f, .06f, .2f); d.q(Bau.heller(him, 1.1f), k * br * .48f, da - .012f, zk - .085f, br * .72f, .016f, .15f); }
                d.q(him, 0, da + .012f, zk, br * 2 - .04f, .05f, .07f).q(Bau.heller(him, .92f), 0, da + .03f, (zk + zh) / 2, br * 2, .02f, zk - zh).q(0xf4f0e0, 0, da + .012f, z - .1f, .16f, .02f, .1f);
                // Rücken und Sitze
                d.q(st, 0, gu - .3f, zh, br * 2, .62f, .06f); if (gross && s.tief < 1) d.q(him, 0, (gu + da) / 2, zh - .02f, br * 2, da - gu + .1f, .04f); else d.q(st, 0, gu - .01f, zh + .12f, br * 2, .03f, .3f);
                sessel(d, s.sitz, -x, gu, z - .14f); if (gross && s.tief > 2) for (int i = 0; i < 5; i++) for (int k = -1; k <= 1; k += 2) { sessel(d, 0x3a5a9a, k * .85f, gu - .1f, z - 1.7f - i * .95f); sessel(d, 0x3a5a9a, k * .4f, gu - .1f, z - 1.7f - i * .95f); d.q(0xf0c030, k * .28f, gu + .1f, z - 1.5f - i * 1.9f, .03f, 1.5f, .03f); } else if (s.tief > 1.3f) for (int k = -1; k <= 1; k++) sessel(d, s.sitz, k * br * .6f, gu, zh + .3f);
                // Innenspiegel und Aussenspiegel
                if (!gross && !br2) d.q(0x14151a, 0, da - .075f, zk + .055f, .25f, .075f, .02f).q(0x14151a, 0, da - .03f, zk + .05f, .02f, .05f, .02f);
                if (!br2) for (int k = -1; k <= 1; k += 2) { float[] a = aussen(s, k); d.q(s.lack, a[0], a[1], a[2] + .05f, a[3] + .04f, a[4] + .04f, .08f).q(0x14151a, a[0], a[1], a[2] + .012f, a[3] + .025f, a[4] + .025f, .02f); d.balken(0x14151a, k * (br + .05f), gu + .02f, a[2] + .06f, a[0], a[1] - a[4] * .4f, a[2] + .06f, .05f, .03f); }
                if (v instanceof Car c && c.type.taxiSign) d.q(0x101114, .3f, gu + .03f, dz + .1f, .16f, .06f, .1f); if (v instanceof Wunderwagen) for (int i = 0; i < 4; i++) d.q(new int[]{0xe03020, 0x3080e0, 0xf0c020, 0x40c060}[i], mx - .075f + i * .05f, gu - .232f, z + .5f, .032f, .02f, .032f);
                if (br2) { d.q(s.holz, -.55f, gu + .06f, dz + .14f, .24f, .12f, .16f); for (int i = 0; i < 3; i++) d.q(new int[]{0xd04030, 0xd8a840, 0x30363e}[i], -.62f + i * .07f, gu + .19f, dz + .12f, .03f, .16f, .03f); }
            }
            case TOEFF, JETSKI -> { d.q(s.lack, 0, y - .74f, z + .32f, .3f, .18f, .5f).q(Bau.heller(s.lack, 1.15f), 0, y - .64f, z + .34f, .2f, .03f, .42f).q(0x18191c, 0, y - .62f, z + .2f, .09f, .03f, .09f); if (s.art == JETSKI) d.q(s.lack, 0, y - .62f, z + .86f, .46f, .2f, .5f).q(0xf0f0ee, 0, y - .5f, z + .84f, .3f, .04f, .4f); }
            case BOOT -> {
                float dz = z + .62f; d.q(0xf2f0ea, 0, gu - .16f, dz + .3f, br * 2, .3f, .62f).q(s.stoff, 0, gu - .004f, dz + .24f, br * 1.9f, .02f, .46f).q(s.holz, 0, gu - .1f, dz - .012f, br * 2, .16f, .03f); d.balken(0x2a2c31, 0, gu - .1f, dz, 0, y - .5f, z + .5f, .06f, .06f);
                for (int k = -1; k <= 1; k += 2) { d.balken(0xc8ccd2, k * br, gu, z + s.fuss + .1f, k * br * .82f, s.dach, z + s.kopf + .08f, .03f, .04f); d.q(0xf2f0ea, k * (br + .06f), gu - .3f, z - .2f, .12f, .4f, 2.2f); } d.q(0xc8ccd2, 0, s.dach, z + s.kopf + .08f, br * 1.66f, .025f, .035f);
            }
            case FLUGZEUG, KAMPFJET, HELI -> {
                boolean jet = s.art == KAMPFJET, heli = s.art == HELI; float dz = z + .66f; int pa = jet ? 0x23262b : 0x30343a;
                if (!jet) d.q(0x0b0d10, heli ? 0 : x, gu + .066f, dz - .012f, .44f, .04f, .02f); d.q(pa, 0, gu - .1f, dz + .1f, heli ? br * 1.1f : br * 2, .3f, .2f).q(0x15171a, 0, gu + .06f, dz + .14f, heli ? br * 1.16f : br * 2 + .02f, .03f, .32f).q(pa, 0, gu - .5f, dz + .05f, heli ? .3f : br * 1.2f, .6f, .2f);
                for (int k = -1; k <= 1; k += 2) { if (!heli) d.q(pa, k * (br + .02f), gu - .3f, z, .06f, .6f, 1.8f).q(Bau.heller(pa, 1.3f), k * (br - .06f), gu - .24f, z + .1f, .14f, .06f, 1.1f); else d.q(pa, k * (br + .02f), gu - .52f, z - .2f, .05f, .3f, 1.5f); for (int i = 0; i < 8; i++) d.q(i % 3 == 0 ? 0xd0a030 : i % 3 == 1 ? 0x606870 : 0xb03a30, k * (br - .06f), gu - .2f, z - .1f + i * .08f, .03f, .02f, .03f); }
                if (jet) { // Haube aus einem Stück mit einem einzigen Bogen
                    for (int i = 0; i < 10; i++) { float a0 = MathUtils.PI * i / 10, a1 = MathUtils.PI * (i + 1) / 10; d.balken(0x3a3f46, MathUtils.cos(a0) * br, gu + MathUtils.sin(a0) * .56f, z + .42f, MathUtils.cos(a1) * br, gu + MathUtils.sin(a1) * .56f, z + .42f, .035f, .05f); } d.q(0x15171a, 0, gu + .1f, dz + .1f, .3f, .06f, .2f);
                } else {
                    for (int k = -1; k <= 1; k += 2) { d.balken(s.lack, k * br, gu - (heli ? .3f : 0), z + s.fuss, k * br * .86f, s.dach, z + s.kopf, .045f, .05f); d.balken(s.lack, k * br * .86f, s.dach, z + s.kopf, k * br * .86f, s.dach, z - s.tief, .045f, .045f); d.balken(s.lack, k * br, gu - .2f, z - .15f, k * br * .86f, s.dach, z - .2f, .045f, .07f); } d.q(s.lack, 0, s.dach, z + s.kopf, br * 1.76f, .05f, .06f); d.balken(s.lack, 0, gu, z + s.fuss + .02f, 0, s.dach, z + s.kopf + .02f, .03f, .03f);
                    d.q(Bau.heller(s.lack, .7f), 0, s.dach + .02f, z - s.tief / 2, br * 1.7f, .03f, s.tief + s.kopf - .5f).q(0x24272c, 0, s.dach - .02f, z + .1f, .34f, .05f, .34f); for (int i = 0; i < 12; i++) d.q(i % 5 == 0 ? 0xd04030 : 0xc8ccd0, -.12f + i % 4 * .08f, s.dach - .05f, z + .02f + i / 4 * .09f, .016f, .03f, .016f);
                }
                d.q(0x34363c, 0, gu - .3f, z - .7f, br * 2, 1, .06f); if (s.x > 0) sessel(d, 0x3a3e46, -s.x, gu - .06f, z - .2f);
            }
            case PANZER -> { // Blick durch den Winkelspiegel
                int f = 0x4a5232, d2 = 0x2c3120; float dz = z + .34f; d.q(f, 0, y + .26f, dz, 2.4f, .3f, .1f).q(f, 0, y - .3f, dz, 2.4f, .36f, .1f).q(d2, 0, y + .115f, dz - .04f, 1, .03f, .12f).q(d2, 0, y - .125f, dz - .04f, 1, .03f, .12f); for (int k = -1; k <= 1; k += 2) { d.q(f, k * .85f, y, dz, .72f, .4f, .1f).q(d2, k * .5f, y, dz - .04f, .03f, .26f, .12f).q(0x20241a, k * .165f, y, dz, .03f, .24f, .06f); for (int i = 0; i < 3; i++) d.rohr(0x6a7250, k * (.62f + i * .09f), y + .16f, dz - .06f, .012f, y + .18f, .012f, 8); d.q(0xd0a030, k * .66f, y - .2f, dz - .06f, .14f, .05f, .02f).q(0x30352a, k * .32f, y - .22f, dz - .1f, .05f, .12f, .05f); } d.q(f, 0, y + .5f, z - .2f, 2.4f, .1f, 1.2f);
            }
            default -> d.q(0x8a5a30, 0, y - 1.1f, z + .7f, .5f, .04f, .5f);
        }
        s.ecken = d.ecken(); s.netz = new Mesh(true, s.ecken, 0, VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.ColorPacked()); s.netz.setVertices(d.werte(), 0, s.ecken * 7);
    }
    private static void sessel(Bau d, int f, float x, float gu, float z) { d.q(f, x, gu - .2f, z, .44f, .62f, .13f).q(Bau.heller(f, 1.15f), x, gu - .16f, z + .07f, .26f, .5f, .03f).q(f, x, gu + .17f, z - .02f, .24f, .15f, .09f).q(0x9aa0a8, x - .06f, gu + .1f, z - .02f, .015f, .08f, .015f).q(0x9aa0a8, x + .06f, gu + .1f, z - .02f, .015f, .08f, .015f).q(f, x, gu - .5f, z + .26f, .46f, .13f, .5f); }
    /** Aussenspiegel auf dieser Seite: Mitte, Breite, Höhe. */
    private static float[] aussen(Sitz s, int k) { return s.art == LASTER ? new float[]{k * (s.b + .27f), s.gurt + .2f, s.z + .72f, .2f, .36f} : new float[]{k * (s.b + .21f), s.gurt + .075f, s.z + .7f, .2f, .12f}; }

    // ---------------------------------------------------------------- Alles, was sich bewegt
    private void lebendig(GameWorld w, Vehicle v, Sitz s, float dt) {
        float x = s.x, y = s.y, z = s.z, kmh = Math.abs(v.speed) * 3.6f, voll = v instanceof Car c && c.type != null ? c.type.maxSpeed * 3.6f * 1.08f : 120, nacht = Fernsicht.nacht; boolean fahrer = !(v instanceof ch.blockcity.netz.Geist); int hemd = farbe(w, "shirt", 0xe6e6f2);
        switch (s.art) {
            case AUTO, LASTER, BRUECKE -> {
                boolean gross = s.art == LASTER, br = s.art == BRUECKE; float dz = z + (gross ? .56f : .64f), cy = y - (gross ? .4f : .345f), cz = z + (gross ? .45f : .48f), grad = -lenk * (gross ? 160 : 128);
                if (v instanceof Boat) grad = -lenk * 150;
                rad.setToTranslation(x, cy, cz).rotate(Vector3.X, s.neig); m.set(rad).rotate(Vector3.Z, grad); steuerrad(s, br); haende(s, hemd, grad, x);
                anzeigen(x, s.gurt + .055f, dz + .044f, kmh, voll, drehzahl(v, dt), v, nacht);
                // Scheibenwischer und Tropfen
                float regen = ch.blockcity.world.Winter.an() ? WeatherSystem.rain * .5f : WeatherSystem.rain; if (!br) wischer(s, regen, dt); else if (regen > .05f) wischer(s, regen, dt);
                // Blinker, Kontrolllampen
                blink = (blink + dt) % .8f; boolean an = blink < .4f && Math.abs(lenk) > .55f && Math.abs(v.speed) < 14 && Math.abs(v.speed) > .5f; b.alpha(.5f); if (an) b.q(0x40ff60, x + Math.signum(lenk) * .035f, s.gurt + .09f, dz + .042f, .016f, .012f, .004f);
                if (v.maxHealth > 0 && v.health < v.maxHealth * .4f) b.q(0xff5030, x - .06f, s.gurt + .018f, dz + .042f, .018f, .012f, .004f); if (nacht > .3f) b.q(0x50a0ff, x + .06f, s.gurt + .018f, dz + .042f, .014f, .01f, .004f);
                if (v instanceof Car c && c.type.taxiSign) text("FREI", .3f, s.gurt + .02f, dz + .045f, .0042f, 0x60ff80); b.alpha(1);
            }
            case BOOT -> { rad.setToTranslation(x, y - .5f, z + .5f).rotate(Vector3.X, s.neig); float grad = -lenk * 140; m.set(rad).rotate(Vector3.Z, grad); steuerrad(s, false); haende(s, hemd, grad, x); uhren(x, s.gurt - .1f, z + .6f, kmh / 110, .3f + kmh / 160, nacht); wischer(s, 0, dt); }
            case TOEFF, JETSKI -> {
                float hy = y - .36f, hz = z + .56f; rad.setToTranslation(0, hy, hz).rotate(Vector3.X, 24).rotate(Vector3.Y, lenk * 26); m.set(rad); b.lage(m); float hb = s.b; boolean jet = s.art == JETSKI;
                b.q(0x24262b, 0, 0, 0, hb * 2 - .16f, .032f, .032f).q(0x8a9098, 0, -.02f, .02f, .16f, .05f, .08f).q(s.lack, 0, .02f, .1f, .24f, .06f, .12f); for (int k = -1; k <= 1; k += 2) { b.q(0x111215, k * hb, 0, -.02f, .15f, .042f, .042f).q(0x9aa0a8, k * (hb - .02f), .0f, .045f, .15f, .014f, .016f).q(0x111215, k * (hb - .1f), .012f, .01f, .04f, .05f, .05f); if (!jet) { b.balken(0x24262b, k * (hb - .1f), .02f, .02f, k * (hb + .02f), .19f, .05f, .014f, .014f); b.q(0x111215, k * (hb + .04f), .21f, .06f, .15f, .085f, .03f); } }
                b.q(0x0c0d10, 0, .085f, .1f, .2f, .1f, .03f).lage(null); if (!jet) { g.alpha(.2f).lage(m).viereck(.15f, .06f, .2f, -.15f, .06f, .2f, -.11f, .26f, .1f, .11f, .26f, .1f).lage(null); }
                b.lage(m); uhrenLokal(0, .085f, .083f, kmh, voll, drehzahl(v, dt), nacht); b.lage(null); for (int k = -1; k <= 1; k += 2) { e.set(k * hb, 0, -.02f).mul(rad); arm(k, x, hemd, e, k * 8, false); } if (s.art == TOEFF) wischer(s, 0, dt);
            }
            case FLUGZEUG, HELI, KAMPFJET -> flieger(w, (Aircraft) v, s, hemd, kmh, nacht);
            case SCHLITTEN -> { for (int k = -1; k <= 1; k += 2) { e.set(k * .22f, y - .62f, z + .5f); arm(k, 0, hemd, e, 0, false); b.balken(0xc8a060, k * .22f, y - .6f, z + .5f, k * .2f, y - 1.05f, z + .95f, .012f, .012f); } }
            default -> { }
        }
    }
    private static int farbe(GameWorld w, String id, int sonst) { var q = w.player.instance == null ? null : w.player.instance.getMaterial(id); ColorAttribute c = q == null ? null : (ColorAttribute) q.get(ColorAttribute.Diffuse); return c == null ? sonst : Color.rgb888(c.color); }
    /** Motordrehzahl 0 bis 1 aus Tempo und sechs Gängen. */
    private float dreh; private float drehzahl(Vehicle v, float dt) { float s = v instanceof Car c && c.type != null ? Math.abs(v.speed) / c.type.maxSpeed : Math.abs(v.speed) / 35; int g = 0; while (g < 5 && s > (float) Math.pow((g + 1) / 6f, 1.25f) * .97f) g++; gang = v.speed < -.3f ? -1 : g + 1; float o = (float) Math.pow((g + 1) / 6f, 1.25f), u = g == 0 ? 0 : (float) Math.pow(g / 6f, 1.25f) * .7f, soll = .16f + .76f * MathUtils.clamp((s - u) / (o - u), 0, 1) * (s < .01f ? 0 : 1); dreh += (soll - dreh) * Math.min(1, dt * 9); return dreh; }
    private int gang;

    private void steuerrad(Sitz s, boolean schiff) {
        float r = s.rad; b.lage(m); int n = schiff ? 16 : 20; for (int i = 0; i < n; i++) { float a = MathUtils.PI2 * i / n, c = MathUtils.PI2 * (i + 1) / n; boolean leder = !schiff && (i % 5 != 2); b.balken(schiff ? 0x8a5a30 : leder ? 0x16171a : Bau.heller(s.stoff, 1.4f), MathUtils.cos(a) * r, MathUtils.sin(a) * r, 0, MathUtils.cos(c) * r, MathUtils.sin(c) * r, 0, .026f, .026f); }
        if (schiff) for (int i = 0; i < 8; i++) { float a = MathUtils.PI2 * i / 8; b.balken(0x9a6a3c, 0, 0, 0, MathUtils.cos(a) * r * 1.22f, MathUtils.sin(a) * r * 1.22f, 0, .022f, .022f); } else { b.q(0x2a2c33, 0, -.012f, .012f, r * .62f, r * .5f, .03f).q(0x1a1b1f, r * .62f, 0, .008f, r * .75f, .032f, .016f).q(0x1a1b1f, -r * .62f, 0, .008f, r * .75f, .032f, .016f).q(0x1a1b1f, 0, -r * .6f, .008f, .034f, r * .75f, .016f).q(s.zier, 0, .0f, -.006f, .04f, .04f, .006f).q(s.lack, 0, 0, -.01f, .022f, .022f, .006f); for (int k = -1; k <= 1; k += 2) for (int i = 0; i < 2; i++) b.q(0x5a5e66, k * r * .56f, .006f - i * .012f, -.002f, .02f, .008f, .006f); }
        b.lage(null);
    }
    /** Hände am Lenkrad. Sie gehen bis zu einer Vierteldrehung mit und greifen dann nach. */
    private void haende(Sitz s, int hemd, float grad, float x) {
        float h = MathUtils.clamp(grad * .7f, -46, 46); for (int k = -1; k <= 1; k += 2) { float a = (k > 0 ? 12 : 168) + h; e.set(MathUtils.cosDeg(a) * s.rad, MathUtils.sinDeg(a) * s.rad, -.012f).mul(rad); arm(k, x, hemd, e, h, true); }
    }
    /** Arm von der Schulter bis zur Hand bei ziel. */
    private void arm(int k, float x, int hemd, Vector3 z, float dreh, boolean rund) {
        Sitz s = zuletztS; float sx = x + k * .24f, sy = s.y - .34f, sz = s.z - .06f; a.set((sx + z.x) / 2 + k * .1f, (sy + z.y) / 2 - .15f, (sz + z.z) / 2 - .03f); float zx = z.x, zy = z.y - .025f, zz = z.z - .055f;
        b.balken(hemd, sx, sy, sz, a.x, a.y, a.z, .11f, .11f); v1.set(zx, zy, zz).sub(a).nor(); b.balken(hemd, a.x, a.y, a.z, zx - v1.x * .06f, zy - v1.y * .06f, zz - v1.z * .06f, .095f, .09f).balken(Bau.heller(hemd, .85f), zx - v1.x * .075f, zy - v1.y * .075f, zz - v1.z * .075f, zx - v1.x * .05f, zy - v1.y * .05f, zz - v1.z * .05f, .1f, .095f);
        b.balken(HAUT, zx - v1.x * .05f, zy - v1.y * .05f, zz - v1.z * .05f, z.x, z.y, z.z - .01f, .066f, .06f); b.lage(m.setToTranslation(z).rotate(Vector3.X, rund ? s.neig : 12).rotate(Vector3.Z, dreh)).q(HAUT, 0, 0, 0, .075f, .085f, .06f).q(Bau.heller(HAUT, .92f), 0, .012f, .03f, .07f, .06f, .02f).q(HAUT, -k * .035f, .045f, -.01f, .024f, .05f, .026f).lage(null);
    }

    // ---------------------------------------------------------------- Anzeigen
    private void anzeigen(float x, float y, float z, float kmh, float voll, float touren, Vehicle v, float nacht) {
        b.alpha(.5f); rund(x + .125f, y, z, .044f, touren, 0xff5038, nacht, .8f); rund(x - .125f, y, z, .044f, kmh / voll, 0xff9030, nacht, 2); String s = Integer.toString(Math.round(kmh)); text(s, x, y - .006f, z - .002f, .0062f, 0xf4f8ff); text("KM/H", x, y - .026f, z - .002f, .0021f, 0x90a4b8); text(gang < 0 ? "R" : Math.abs(v.speed) < .3f ? "P" : "D" + gang, x, y - .053f, z - .002f, .003f, 0x70d0ff); b.alpha(1);
    }
    private void uhrenLokal(float x, float y, float z, float kmh, float voll, float touren, float nacht) { b.alpha(.5f); rund(x, y + .004f, z, .044f, touren, 0xff5038, nacht, .8f); text(Integer.toString(Math.round(kmh)), x, y - .012f, z - .003f, .0052f, 0xf4f8ff); b.alpha(1); }
    private void uhren(float x, float y, float z, float w1, float w2, float nacht) { b.alpha(.5f); rund(x + .3f, y, z - .03f, .05f, w1, 0xff5038, nacht, 2); rund(x - .3f, y, z - .03f, .05f, w2, 0xff5038, nacht, 2); b.alpha(1); }
    /** Rundes Instrument mit Strichen und Zeiger. Ab rot ist der Rand rot. */
    private void rund(float x, float y, float z, float r, float wert, int nadel, float nacht, float rot) {
        b.farbe(0x15181d); int n = 14; for (int i = 0; i < n; i++) { float a0 = MathUtils.PI2 * i / n, a1 = MathUtils.PI2 * (i + 1) / n; b.dreieck(x, y, z, x + MathUtils.cos(a1) * r, y + MathUtils.sin(a1) * r, z, x + MathUtils.cos(a0) * r, y + MathUtils.sin(a0) * r, z); }
        for (int i = 0; i <= 10; i++) { float w = i / 10f, a = 225 - 270 * w, c = -MathUtils.cosDeg(a), d = MathUtils.sinDeg(a), h = i % 5 == 0 ? .26f : .16f; strich(w >= rot ? 0xff4030 : 0xd8e4f0, x + c * r * .94f, y + d * r * .94f, x + c * r * (.94f - h), y + d * r * (.94f - h), z - .001f, r * .05f); }
        float a = 225 - 270 * MathUtils.clamp(wert, 0, 1.04f), c = -MathUtils.cosDeg(a), d = MathUtils.sinDeg(a); strich(nadel, x - c * r * .15f, y - d * r * .15f, x + c * r * .8f, y + d * r * .8f, z - .0025f, r * .075f);
    }
    private void strich(int f, float ax, float ay, float bx, float by, float z, float d) { float dx = bx - ax, dy = by - ay, l = (float) Math.sqrt(dx * dx + dy * dy); if (l < 1e-6f) return; float nx = -dy / l * d / 2, ny = dx / l * d / 2; b.farbe(f).viereck(ax + nx, ay + ny, z, bx + nx, by + ny, z, bx - nx, by - ny, z, ax - nx, ay - ny, z); }
    /** Schrift zum Fahrer hin, um x zentriert, Unterkante y. */
    private void text(String s, float x, float y, float z, float p, int f) { text(b, s, x, y, z, p, f); }
    private void text(Bau b, String s, float x, float y, float z, float p, int f) { b.farbe(f); float q = x + (s.length() * 6 - 1) * p / 2; for (int k = 0; k < s.length(); k++, q -= 6 * p) { String[] r = PixelFont.muster(s.charAt(k)); if (r == null) continue; for (int j = 0; j < 7; j++) for (int i = 0; i < 5; i++) { if (r[j].charAt(i) != '#') continue; int e = i; while (e < 5 && r[j].charAt(e) == '#') e++; float x0 = q - i * p, x1 = q - e * p, y0 = y + (6 - j) * p; b.viereck(x0, y0, z, x1, y0, z, x1, y0 + p, z, x0, y0 + p, z); i = e; } } }

    // ---------------------------------------------------------------- Regen auf der Scheibe
    private static float zufall(int i, int k) { return MathUtils.sin(i * 12.9898f + k * 78.233f) * 43758.547f % 1 * .5f + .5f; }
    private void wischer(Sitz s, float regen, float dt) {
        boolean helm = s.art == TOEFF; if (s.art == BOOT || helm) { if (!helm || regen < .02f && WeatherSystem.rain < .05f) return; regen = WeatherSystem.rain; }
        boolean an = regen > .06f; float takt = 2.3f + regen * 3.2f; if (an || uhr % MathUtils.PI2 > .1f) uhr += dt * takt; else uhr = 0; if (uhr > MathUtils.PI2 * 64) uhr -= MathUtils.PI2 * 64; float wo = MathUtils.cos(uhr), zf = s.z + s.fuss - .04f, zk = s.z + s.kopf + .02f, yf = s.gurt + .015f, yk = s.dach - .01f, hoch = (float) Math.sqrt((yk - yf) * (yk - yf) + (zk - zf) * (zk - zf)), uy = (yk - yf) / hoch, uz = (zk - zf) / hoch, arm = Math.min(hoch * .92f, .62f), weg = 78 * wo;
        if (helm) { zf = zk = s.z + .22f; yf = s.y - .12f; hoch = .3f; uy = 1; uz = 0; }
        float p1 = s.b * .52f, p2 = -s.b * .44f; if (!helm) for (int k = 0; k < 2; k++) { float px = k == 0 ? p1 : p2, dx = MathUtils.sinDeg(weg) * -arm, du = MathUtils.cosDeg(weg) * arm; b.balken(0x15161a, px, yf, zf, px + dx * .55f, yf + uy * du * .55f, zf + uz * du * .55f, .012f, .012f).balken(0x0c0d10, px + dx * .3f, yf + uy * du * .3f, zf + uz * du * .3f, px + dx, yf + uy * du, zf + uz * du, .014f, .02f); }
        if (WeatherSystem.rain < .04f || ch.blockcity.world.Winter.an() && regen <= 0) return; float dichte = Math.min(1, WeatherSystem.rain * 1.2f); int runde = (int) (uhr / MathUtils.PI);
        for (int i = 0; i < 190 * dichte; i++) {
            float ux = (zufall(i, 1) * 2 - 1) * (helm ? .3f : s.b * .97f), uh = zufall(i, 2) * hoch * .98f, seit = 9; for (int k = 0; k < 2 && !helm; k++) { float ax = ux - (k == 0 ? p1 : p2), l = (float) Math.sqrt(ax * ax + uh * uh); if (l > arm) continue; float w = MathUtils.clamp(-MathUtils.atan2(ax, uh) * MathUtils.radDeg / 78, -1, 1), ph = (float) Math.acos(w), t = uhr % MathUtils.PI2; seit = Math.min(seit, Math.min((t - ph + MathUtils.PI2) % MathUtils.PI2, (t + ph) % MathUtils.PI2) / takt); }
            if (seit < 9 && zufall(i, 3 + runde % 7) * .9f / dichte > seit) continue; float gr = .0035f + zufall(i, 4) * .0065f, lauf = seit >= 9 ? (zeit * (.02f + .05f * zufall(i, 5)) + zufall(i, 6)) % 1 : 0; if (seit >= 9) uh = (uh - lauf * hoch + hoch) % hoch; if (helm) gr *= .55f;
            float qy = yf + uy * uh, qz = zf + uz * uh - .012f; g.alpha(.34f).farbe(0xdfe9f2).viereck(ux + gr, qy - uy * gr, qz - uz * gr, ux - gr, qy - uy * gr, qz - uz * gr, ux - gr, qy + uy * gr, qz + uz * gr, ux + gr, qy + uy * gr, qz + uz * gr); g.alpha(.3f).farbe(0x24303c).viereck(ux + gr * .8f, qy - uy * gr * 1.3f, qz - uz * gr - .001f, ux - gr * .8f, qy - uy * gr * 1.3f, qz - uz * gr - .001f, ux - gr * .8f, qy - uy * gr * .5f, qz - .001f, ux + gr * .8f, qy - uy * gr * .5f, qz - .001f);
        }
        g.alpha(1);
    }

    // ---------------------------------------------------------------- Flugzeug und Helikopter
    private void flieger(GameWorld w, Aircraft v, Sitz s, int hemd, float kmh, float nacht) {
        float x = s.x, y = s.y, z = s.z, gu = s.gurt, dz = z + .655f, my = MathUtils.clamp(w.controls.moveY, -1, 1), mx = steuer(w); boolean jet = s.art == KAMPFJET, heli = s.art == HELI; float hoehe = v.altAgl, sx = heli ? 0 : x;
        b.alpha(.5f);
        if (jet) { b.q(0x0b0f14, 0, gu - .08f, dz - .006f, .66f, .2f, .01f); horizont(.16f, gu - .08f, dz - .013f, .085f, v.pitch, v.roll); text(Integer.toString(Math.round(kmh)), -.06f, gu - .05f, dz - .013f, .005f, 0x70ff90); text("KM/H", -.06f, gu - .067f, dz - .013f, .0024f, 0x50b068); text(Math.round(hoehe) + "M", -.06f, gu - .115f, dz - .013f, .005f, 0x70d0ff); b.q(0x203040, -.22f, gu - .08f, dz - .012f, .1f, .15f, .004f).q(v instanceof Airplane a && a.brenner ? 0xff8030 : 0x40e070, -.22f, gu - .155f + .075f * v.throttle, dz - .015f, .08f, .15f * v.throttle, .004f); }
        else { float ab = heli ? .115f : .125f, r = .05f; for (int i = 0; i < 6; i++) { float ux = sx + (1 - i % 3) * ab, uy = gu - .02f - i / 3 * .115f; if (i == 1) { horizont(ux, uy, dz - .012f, r, v.pitch, v.roll); continue; } rund(ux, uy, dz - .012f, r, i == 0 ? kmh / 400 : i == 2 ? hoehe % 100 / 100 : i == 3 ? .5f + v.roll * .4f : i == 4 ? ((-v.yaw / MathUtils.PI2) % 1 + 1) % 1 : v.throttle, i == 4 ? 0xffe060 : 0xf4f4f4, nacht, 2); } text(Math.round(kmh) + " KM/H", sx + .11f, gu + .055f, dz - .024f, .0034f, 0x80ff90); text(Math.round(hoehe) + " M", sx - .11f, gu + .055f, dz - .024f, .0034f, 0x80d0ff); }
        b.alpha(1);
        // Blickfeldanzeige der F-35 und Zielmarke
        if (jet) { g.alpha(.75f); int gr = 0x60ff80; float hz = z + 1.4f, k = 1.4f; for (int i = -4; i <= 4; i++) { float wi = i * 10 * MathUtils.degRad + v.pitch * 1; if (Math.abs(wi) > .28f) continue; float yy = -wi * k, br = i == 0 ? .28f : .12f; for (int e = -1; e <= 1; e += 2) { float x0 = e * .06f, x1 = e * (.06f + br), c = MathUtils.cos(v.roll), si = MathUtils.sin(v.roll); hud(gr, x0 * c - yy * si, x0 * si + yy * c, x1 * c - yy * si, x1 * si + yy * c, y, hz, .004f); } } hud(gr, -.03f, 0, -.012f, 0, y, hz, .005f); hud(gr, .012f, 0, .03f, 0, y, hz, .005f); hud(gr, 0, .012f, 0, .03f, y, hz, .005f); text(g, Integer.toString(Math.round(kmh)), .34f, y + .02f, hz, .007f, gr); text(g, Integer.toString(Math.round(hoehe)), -.34f, y + .02f, hz, .007f, gr); g.alpha(1); }
        // Steuerhorn, Knüppel, Hände, Pedale
        float hx = x + (heli || jet ? -mx * .04f : 0), hy = y - .42f, hz = z + .42f + my * .05f;
        if (!heli && !jet && s.b > .5f) { rad.setToTranslation(x, y - .47f, z + .44f + my * .06f).rotate(Vector3.X, 10); m.set(rad).rotate(Vector3.Z, mx * 55); b.lage(m).q(0x1a1c20, 0, 0, 0, .22f, .04f, .03f).q(0x1a1c20, .12f, .05f, 0, .035f, .14f, .035f).q(0x1a1c20, -.12f, .05f, 0, .035f, .14f, .035f).q(0x2a2d33, 0, 0, .12f, .04f, .04f, .24f).lage(null); for (int k = -1; k <= 1; k += 2) { e.set(k * .12f, .05f, -.01f).mul(m); arm(k, x, hemd, e, mx * 40, false); } }
        else { float kx = jet ? -s.b + .1f : x; if (jet) { hx = kx - mx * .03f; hy = y - .36f; hz = z + .3f + my * .03f; } b.balken(0x1a1c20, kx, y - .75f, z + .4f, hx, hy, hz, .03f, .03f).balken(0x111215, hx, hy - .02f, hz, hx, hy + .08f, hz - .01f, .045f, .05f).q(0xd03028, hx, hy + .09f, hz - .015f, .018f, .018f, .018f); e.set(hx, hy + .03f, hz - .01f); arm(-1, x, hemd, e, 0, false);
            float gx = jet ? s.b - .1f : x + .26f, gy = y - .44f + (heli ? (v.throttle - .5f) * .12f : 0), gz = z + .2f + (jet ? v.throttle * .16f : 0); b.balken(0x1a1c20, gx, y - .62f, gz - .2f, gx, gy, gz, .035f, .035f).q(0x2a2d33, gx, gy + .01f, gz, .06f, .05f, .07f); e.set(gx, gy + .04f, gz); arm(1, x, hemd, e, 0, false); }
        if (WeatherSystem.rain > .05f && !ch.blockcity.world.Winter.an()) { float t = s.b; for (int i = 0; i < 110 * WeatherSystem.rain; i++) { float l = (zeit * (.6f + zufall(i, 5)) + zufall(i, 6)) % 1, ux = (zufall(i, 1) * 2 - 1) * t * .9f, uh = l * (s.dach - gu), qz = z + s.fuss + (s.kopf - s.fuss) * l - .02f; g.alpha(.3f).farbe(0xdfe9f2).viereck(ux + .002f, gu + uh, qz, ux - .002f, gu + uh, qz, ux - .002f, gu + uh + .018f, qz - .02f, ux + .002f, gu + uh + .018f, qz - .02f); } g.alpha(1); }
    }
    private void hud(int f, float ax, float ay, float bx, float by, float y, float z, float d) { float dx = bx - ax, dy = by - ay, l = (float) Math.sqrt(dx * dx + dy * dy), nx = -dy / l * d / 2, ny = dx / l * d / 2; g.farbe(f).viereck(ax + nx, y + ay + ny, z, bx + nx, y + by + ny, z, bx - nx, y + by - ny, z, ax - nx, y + ay - ny, z); }
    private final float[] viel = new float[24];
    /** Künstlicher Horizont: Himmel und Erde an der gekippten Linie getrennt. */
    private void horizont(float x, float y, float z, float r, float pitch, float roll) {
        float nx = MathUtils.sin(roll), ny = MathUtils.cos(roll), d = -MathUtils.clamp(pitch * 1.1f, -.8f, .8f) * r; int n = 16;
        for (int seite = 0; seite < 2; seite++) { b.farbe(seite == 0 ? 0x3a86d8 : 0x8a5a2c); float vor = seite == 0 ? 1 : -1; int k = 0; float px = 0, py = 0; boolean pi = false; float[] o = viel; float fx = 0, fy = 0; int anz = 0; for (int i = 0; i <= n; i++) { float a = MathUtils.PI2 * (i % n) / n, qx = MathUtils.cos(a) * r, qy = MathUtils.sin(a) * r, e = (qx * nx + qy * ny - d) * vor; boolean in = e >= 0; if (i > 0 && in != pi) { float e0 = (px * nx + py * ny - d) * vor, t = e0 / (e0 - e), cx = px + (qx - px) * t, cy = py + (qy - py) * t; if (anz == 0) { fx = cx; fy = cy; } else b.dreieck(x + fx, y + fy, z, x + cx, y + cy, z, x + vx, y + vy, z); vx = cx; vy = cy; anz++; } if (in) { if (anz == 0) { fx = qx; fy = qy; } else b.dreieck(x + fx, y + fy, z, x + qx, y + qy, z, x + vx, y + vy, z); vx = qx; vy = qy; anz++; } px = qx; py = qy; pi = in; } }
        strich(0xf4f4f4, x - ny * r + nx * d, y + nx * r + ny * d, x + ny * r + nx * d, y - nx * r + ny * d, z - .001f, r * .05f); strich(0xffd040, x + r * .6f, y, x + r * .2f, y, z - .002f, r * .09f); strich(0xffd040, x - r * .2f, y, x - r * .6f, y, z - .002f, r * .09f); strich(0xffd040, x - r * .05f, y, x + r * .05f, y, z - .002f, r * .09f);
    }
    private float vx, vy;

    // ---------------------------------------------------------------- Spiegel und Karte
    private void tafeln(GameWorld w, Vehicle v, Sitz s, Texture hinten) {
        boolean auto = s.art == AUTO || s.art == LASTER, zwei = s.art == TOEFF; if (!auto && !zwei && s.art != BRUECKE || !bild.isCompiled()) return;
        bild.bind(); bild.setUniformMatrix("u_pv", cam.combined); bild.setUniformi("u_t", 0);
        if (hinten != null) { hinten.bind(0); bild.setUniformf("u_ton", .92f, .95f, .97f);
            if (s.art == AUTO) tafel(0, s.dach - .075f, s.z + s.kopf + .043f, .23f, .058f, 1, 0, .02f, .98f, -s.x * .1f);
            if (auto) for (int k = -1; k <= 1; k += 2) { float[] a = aussen(s, k); boolean l = s.art == LASTER; tafel(a[0], a[1], a[2], a[3], a[4], k > 0 ? 1 : .34f, k > 0 ? .66f : 0, l ? 0 : .1f, 1, 0); }
            else if (zwei) for (int k = -1; k <= 1; k += 2) { m.set(rad); v1.set(k * (s.b + .04f), .21f, .043f).mul(m); tafel(v1.x, v1.y, v1.z, .13f, .068f, k > 0 ? 1 : .4f, k > 0 ? .6f : 0, .1f, 1, 0); } }
        Texture karte = Fernsicht.bild; if (karte == null || zwei) return; float dz = s.z + (s.art == LASTER ? .56f : .64f), mx = s.art == LASTER ? s.x - .5f : 0, W = ch.blockcity.city.CityMap.WORLD_SIZE, R = 170 + Math.min(260, Math.abs(v.speed) * 5), si = MathUtils.sin(v.yaw), co = MathUtils.cos(v.yaw), hb = .125f, hh = .075f; int n = 0;
        for (int i = 0; i < 6; i++) { int e = i < 3 ? i : i == 3 ? 2 : i == 4 ? 3 : 0; float r = e == 1 || e == 2 ? 1 : -1, o = e > 1 ? 1 : -1, wx = v.pos.x - co * r * R + si * o * R * .6f, wz = v.pos.z + si * r * R + co * o * R * .6f; tafelE(n++, mx - r * hb, s.gurt - .01f + o * hh, dz - .031f, wx / W, wz / W); }
        karte.bind(0); float h = .55f + .45f * (1 - Fernsicht.nacht); bild.setUniformf("u_ton", h * 1.05f, h * 1.05f, h * 1.1f); tafel.setVertices(punkte, 0, 30); tafel.render(bild, GL20.GL_TRIANGLES, 0, 6);
        b.leeren(); b.alpha(.5f).farbe(0xffffff).dreieck(mx, s.gurt + .012f, dz - .033f, mx - .011f, s.gurt - .022f, dz - .033f, mx + .011f, s.gurt - .022f, dz - .033f).farbe(0x2a80ff).dreieck(mx, s.gurt + .006f, dz - .034f, mx - .0075f, s.gurt - .018f, dz - .034f, mx + .0075f, s.gurt - .018f, dz - .034f); int st = (int) w.dayTime, mi = (int) ((w.dayTime - st) * 60); text((st < 10 ? "0" : "") + st + ":" + (mi < 10 ? "0" : "") + mi, mx, s.gurt + .044f, dz - .033f, .0026f, 0xffffff); b.alpha(1); setzen(0); schicken(b);
    }
    private final float[] punkte = new float[30];
    private void tafelE(int i, float x, float y, float z, float u, float v) { int o = i * 5; punkte[o] = x; punkte[o + 1] = y; punkte[o + 2] = z; punkte[o + 3] = u; punkte[o + 4] = v; }
    /** Rechteck zum Fahrer hin. u0 gilt links, u1 rechts. */
    private void tafel(float x, float y, float z, float w, float h, float u0, float u1, float v0, float v1, float schraeg) { for (int i = 0; i < 6; i++) { int e = i < 3 ? i : i == 3 ? 2 : i == 4 ? 3 : 0; boolean r = e == 1 || e == 2, o = e > 1; tafelE(i, x + (r ? -w : w) / 2, y + (o ? h : -h) / 2, z + (r ? -schraeg : schraeg) * .5f, r ? u1 : u0, o ? v1 : v0); } tafel.setVertices(punkte, 0, 30); tafel.render(bild, GL20.GL_TRIANGLES, 0, 6); }

    // ---------------------------------------------------------------- Zu Fuss
    private float schwung, ziel, laufT, ruck, rein; private int letzte = -1;
    private void zuFuss(GameWorld w, PerspectiveCamera c, ModelBatch batch, com.badlogic.gdx.graphics.g3d.Environment env, com.badlogic.gdx.graphics.g3d.environment.DirectionalLight sun, float dt) {
        Player p = w.player; WeaponSystem ws = WeaponSystem.get(w); if (ws == null || ws.fernrohr() || p.knockdownTimer > 0 || p.swimPose || p.sitPose || ch.blockcity.world.Falke.fliegt()) return;
        cam.position.setZero(); cam.direction.set(0, 0, 1); cam.up.set(0, 1, 0); cam.update(); zuletztS = FUSS; zuletzt = null; float yaw = w.camera.yaw, pit = w.camera.pitch;
        q.setEulerAnglesRad(yaw, pit, 0).conjugate(); sonne.set(sun.direction).mul(q);
        float v = (float) Math.sqrt(p.vel.x * p.vel.x + p.vel.z * p.vel.z), renn = MathUtils.clamp((v - 4.5f) / 3, 0, 1); laufT += (Math.min(1, v / 2) - laufT) * Math.min(1, dt * 8); ziel += ((p.aiming ? 1 : 0) - ziel) * Math.min(1, dt * 12); if (letzte != ws.current) { letzte = ws.current; rein = 1; } rein = Math.max(0, rein - dt * 3.4f); ruck = Math.max(ruck - dt * 9, ws.firing && ws.cooldown > 0 ? 1 : 0); if (!ws.firing) ruck = Math.max(0, ruck);
        float still = 1 - ziel * .85f, bx = MathUtils.sin(p.walkPhase) * .016f * laufT * still, by = -Math.abs(MathUtils.cos(p.walkPhase)) * .016f * laufT * still + MathUtils.sin(zeit * 1.7f) * .0025f * still, lad = ws.reloading ? MathUtils.sin(MathUtils.PI * MathUtils.clamp(1 - ws.reloadTimer / Math.max(.4f, ws.weapon().reload), 0, 1)) : 0; int hemd = farbe(w, "shirt", 0xe6e6f2);
        boolean faust = ws.current == Weapon.FISTS; ModelInstance wi = faust ? null : ws.bild(ws.current); boolean lang = wi != null && (ws.current >= Weapon.SHOTGUN && ws.current <= Weapon.ROCKET_LAUNCHER || ws.current == Weapon.MINIGUN || ws.current == Weapon.SMG);
        if (faust) {
            boolean deckung = p.aiming; float k = p.punchTimer > 0 ? MathUtils.sin(MathUtils.PI * MathUtils.clamp(1 - p.punchTimer / Math.max(.2f, p.schlag() == null ? .28f : p.schlag().dauer), 0, 1)) : 0; if (p.punchTimer <= 0) schwung = -1; else if (schwung < 0) { schwung = 1; seite = -seite; }
            if (!deckung && k <= 0 && laufT < .05f && renn <= 0) return; for (int s = -1; s <= 1; s += 2) { float l = s == seite ? k : 0, ph = MathUtils.sin(p.walkPhase) * s, hx = s * (deckung ? .13f : .24f) * (1 - l * .75f), hy = (deckung ? -.17f : -.44f + ph * .1f * laufT + renn * .1f) + l * (deckung ? .12f : .38f) + by, hz = (deckung ? .34f : .36f + ph * .1f * laufT) + l * .34f; e.set(hx + bx, hy, hz); arm(s, 0, hemd, e, s * 14, false); }
        } else if (wi != null) {
            float gx = -MathUtils.lerp(.17f, .0f, lang ? ziel : ziel * .92f) + bx, gy = MathUtils.lerp(-.2f, lang ? -.135f : -.145f, ziel) + by - rein * .3f - lad * .1f - renn * .05f, gz = .42f - ruck * .05f + ziel * .04f, nick = -ruck * 3.5f + rein * 40 + lad * 24 + renn * (lang ? 16 : 6), dreh = renn * (lang ? 30 : 0) * (1 - ziel); float gr = WeaponSystem.GUN_SCALE * .45f;
            if (wurf(ws)) nick += (p.punchTimer > 0 ? -MathUtils.sin(MathUtils.PI * MathUtils.clamp(p.punchTimer / .35f, 0, 1)) * 85 : 0); Vector3 alt = v2.set(sun.direction); sun.direction.set(sonne); batch.begin(cam); wi.transform.setToTranslation(gx, gy, gz).rotate(Vector3.Y, dreh).rotate(Vector3.X, nick).rotate(Vector3.Y, 180).rotate(Vector3.Z, lad * 25).scale(gr, gr, gr); batch.render(wi, env); batch.end(); sun.direction.set(alt); boolean wurf = wurf(ws);
            e.set(gx, gy - .055f, gz - .1f); arm(-1, 0, hemd, e, 0, false); if (!wurf) { if (lang) e.set(gx + .02f, gy - .035f - lad * .12f, gz + .13f - lad * .1f); else e.set(gx + .035f, gy - .07f - lad * .15f, gz - .085f); if (lang || ziel > .3f || lad > 0) arm(1, 0, hemd, e, 10, false); }
        }
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST); Gdx.gl.glDepthFunc(GL20.GL_LEQUAL); Gdx.gl.glDepthMask(true); Gdx.gl.glDisable(GL20.GL_CULL_FACE); Gdx.gl.glDisable(GL20.GL_BLEND); setzen(0); schicken(b);
    }
    private static boolean wurf(WeaponSystem ws) { return ws.weapon().kind == Weapon.MELEE || ws.weapon().kind == Weapon.THROWN; }
    private int seite = 1; private static final Sitz FUSS = new Sitz();

    void dispose() { licht.dispose(); bild.dispose(); lebt.dispose(); tafel.dispose(); for (Sitz s : SITZE.values()) if (s.netz != null) { s.netz.dispose(); s.netz = null; } SITZE.clear(); zuletzt = null; zuletztS = null; }
}
