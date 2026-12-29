package ch.blockcity.render;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Vehicle;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;

/** Zeichnet die 3D-Welt: Stadt, Fahrzeuge, Figuren, dann die render3d-Teile der Systeme. */
public class WorldRenderer implements Disposable {
    /** Debug (BLOCKCITY_HOHL=1), siehe NetzScenario "hohl". */
    public static final boolean HOHL = System.getenv("BLOCKCITY_HOHL") != null;
    private final Licht licht = new Licht();
    private final Spiegel spiegel = new Spiegel();
    private final Spiegel.Zeichner stadtBatch = new Spiegel.Zeichner(new StadtShader.Quelle(lowLightConfig(), licht, spiegel));
    public final ModelBatch batch = stadtBatch;
    private Cockpit cockpit; private Nachbild nachbild; private Niederschlag niederschlag;
    /** Auf langsamen Geräten lasse ich die Spiegelbilder weg, danach auch den letzten Schliff. */
    static boolean sparen, schlicht;
    /** Nur 1 Richtungslicht, keine Punkt-/Spotlichter/Bones: schlankerer Shader. */
    private static com.badlogic.gdx.graphics.g3d.shaders.DefaultShader.Config lowLightConfig() {
        com.badlogic.gdx.graphics.g3d.shaders.DefaultShader.Config c = new com.badlogic.gdx.graphics.g3d.shaders.DefaultShader.Config();
        c.numDirectionalLights = 1; c.numPointLights = 0; c.numSpotLights = 0; c.numBones = 12; c.numBoneWeights = 1; // zwölf Knochen für die Leute
        // Statt einer Nebelwand an der Sichtgrenze verblasst alles nach derselben Formel wie die Fernsicht dahinter
        c.vertexShader = com.badlogic.gdx.graphics.g3d.shaders.DefaultShader.getDefaultVertexShader()
                .replace("varying float v_fog;", "varying float v_fog;\nuniform float u_dunst;")
                // Umgebungslicht: von oben heller als von der Seite und von unten, sonst verschwimmen Kanten im Schatten
                .replace("vec3 ambientLight = u_ambientLight;", "vec3 ambientLight = u_ambientLight * (0.93 + 0.15 * normal.y + 0.06 * normal.x);\n#if defined(fogFlag) && !defined(specularFlag)\n\tambientLight += lampenlicht(pos.xyz - u_cameraPosition.xyz, normal);\n#endif")
                .replace("void main() {", "#if defined(fogFlag) && defined(lightingFlag) && !defined(specularFlag)\n" + Licht.funktion("") + "#endif\nvoid main() {")
                // Weit weg vom Kartenursprung ist die gemeinsame Matrix zu ungenau, dann flackern Scheiben vor der Wand. Darum zuerst die Kamera abziehen
                .replace("uniform mat4 u_projViewTrans;", "uniform mat4 u_projViewTrans;\nuniform mat4 u_projTrans;\nuniform mat4 u_viewTrans;")
                .replace("gl_Position = u_projViewTrans * pos;", "#ifdef cameraPositionFlag\n\tgl_Position = u_projTrans * vec4((u_viewTrans * vec4(pos.xyz - u_cameraPosition.xyz, 0.0)).xyz, 1.0);\n#else\n\tgl_Position = u_projViewTrans * pos;\n#endif")
                .replace("u_shadowMapProjViewTrans * pos;", "u_shadowMapProjViewTrans * (pos + vec4(normalize(u_normalMatrix * a_normal) * 0.14, 0.0));")
                .replace("v_fog = min(fog, 1.0);", "v_fog = u_dunst > 0.0 ? 1.0 - exp(-length(flen) * u_dunst) : min(fog, 1.0);");
        c.vertexShader = Glanz.ecken(c.vertexShader);
        c.fragmentShader = com.badlogic.gdx.graphics.g3d.shaders.DefaultShader.getDefaultFragmentShader()
                .replace("varying vec3 v_shadowMapUv;", "varying HIGH vec3 v_shadowMapUv;")
                .replace("const vec4 bitShifts", "const HIGH vec4 bitShifts")
                .replace("step(v_shadowMapUv.z,", "step(v_shadowMapUv.z - 0.0006,")
                .replace("float getShadow()", "float schatten()")
                .replace("#endif //shadowMapFlag\n\n#if defined(ambientFlag) && defined(separateAmbientFlag)", "float getShadow() { vec2 r = abs(v_shadowMapUv.xy - 0.5); return mix(schatten(), 1.0, smoothstep(0.4, 0.49, max(r.x, r.y))); }\n#endif //shadowMapFlag\n\n#if defined(ambientFlag) && defined(separateAmbientFlag)");
        c.fragmentShader = Glanz.punkte(c.fragmentShader);
        if (HOHL) { // Prüfansicht: Was ich von hinten sehe, wird pink. So finde ich Löcher in Wänden und Dächern
            c.defaultCullFace = 0;
            int e = c.fragmentShader.lastIndexOf('}');
            c.fragmentShader = c.fragmentShader.substring(0, e) + "if (!gl_FrontFacing) gl_FragColor = vec4(1.0, 0.0, 1.0, 1.0);\n}\n";
        }
        return c;
    }
    private Fernsicht fern;
    private Himmel himmel;
    private Schatten schatten;
    public void schattenNeu() { if (schatten != null) schatten.neu(); spiegel.neu(); if (nachbild != null) nachbild.neu(); if (niederschlag != null) niederschlag.neu(); }
    private final Vector3 gestirn = new Vector3();
    private float nacht;
    public final Environment env = new Environment();
    private ch.blockcity.innen.Schilder schilder;
    public final CityRenderer city;
    public final RenderContext ctx = new RenderContext();
    public final Color sky = new Color(0.55f, 0.75f, 0.95f, 1);
    public final DirectionalLight sun = new DirectionalLight();
    private final ColorAttribute ambient = new ColorAttribute(ColorAttribute.AmbientLight, 0.42f, 0.42f, 0.47f, 1f);
    private final ColorAttribute fog = new ColorAttribute(ColorAttribute.Fog, sky);

    /** Debug (BLOCKCITY_HIDE=city,veh,npc,sys): Teile ausblenden, um Draw-Calls zuzuordnen. */
    private static final String HIDE = System.getenv("BLOCKCITY_HIDE") == null ? "" : System.getenv("BLOCKCITY_HIDE");
    private static final boolean H_CITY = HIDE.contains("city"), H_VEH = HIDE.contains("veh"), H_NPC = HIDE.contains("npc"), H_SYS = HIDE.contains("sys");

    public WorldRenderer(GameWorld world) {
        city = new CityRenderer(world.city);
        if (world.dayTime == 12f) world.dayTime = 10f; // Spielstart ca. 10:00
        String hr = System.getenv("BLOCKCITY_HOUR"); // Debug/Screenshots
        if (hr != null) try { world.dayTime = Float.parseFloat(hr); } catch (NumberFormatException ignored) { }
        applyDayNight(world.dayTime);
        env.set(ambient);
        env.set(fog);
        sun.set(0.7f, 0.68f, 0.62f, -0.45f, -1f, -0.3f);
        env.add(sun);
        ctx.batch = batch;
        ctx.env = env;
    }

    /** Für ein Tag/Nacht-System: Licht- und Himmelfarben setzen. */
    public void setLighting(Color skyColor, float ambientLevel, Color sunColor) {
        sky.set(skyColor);
        fog.color.set(skyColor);
        ambient.color.set(ambientLevel, ambientLevel * 1.02f, ambientLevel * 1.12f, 1);
        sun.color.set(sunColor);
    }

    private static final float HOURS_PER_SECOND = 24f / (20f * 60f);
    private final Color tmpSky = new Color(), tmpSun = new Color();
    private static final Color SKY_DAY = new Color(0.55f, 0.75f, 0.95f, 1), SKY_NIGHT = new Color(0.03f, 0.05f, 0.12f, 1),
            SKY_DUSK = new Color(0.95f, 0.6f, 0.4f, 1), SKY_TWI = new Color(0.2f, 0.24f, 0.45f, 1);
    private static final Color SUN_DAY = new Color(0.62f, 0.6f, 0.54f, 1), SUN_DUSK = new Color(0.9f, 0.5f, 0.3f, 1),
            SUN_NIGHT = new Color(0.08f, 0.1f, 0.2f, 1);

    /** Tag/Nacht: Himmel, Nebel, Sonne, Umgebungslicht und Fenster-/Lampenmaterial aus der Uhrzeit (0..24 h). */
    public void applyDayNight(float hour) {
        float ang = (hour - 6f) / 12f * MathUtils.PI;       // 6 h Aufgang, 12 h Mittag, 18 h Untergang
        float e = MathUtils.sin(ang);                        // Sonnenhoehe -1..1
        float day = smooth(-0.05f, 0.35f, e);                // 0 Nacht .. 1 Tag
        float dusk = 1f - Math.abs(MathUtils.clamp(e * 4f, -1f, 1f)); // 1 am Horizont
        dusk *= smooth(-0.35f, -0.02f, e) * 0.9f + 0.1f * day;
        // Himmel nach Sonnenhoehe: Tag -> orange Abenddaemmerung -> blaue Daemmerung -> Nacht (nie dunkelrot)
        if (e >= 0.35f) tmpSky.set(SKY_DAY);
        else if (e >= 0.04f) tmpSky.set(SKY_DUSK).lerp(SKY_DAY, smooth(0.04f, 0.35f, e));
        else if (e >= -0.12f) tmpSky.set(SKY_TWI).lerp(SKY_DUSK, smooth(-0.12f, 0.04f, e));
        else tmpSky.set(SKY_NIGHT).lerp(SKY_TWI, smooth(-0.32f, -0.12f, e));
        tmpSun.set(SUN_NIGHT).lerp(SUN_DAY, day).lerp(SUN_DUSK, MathUtils.clamp(dusk * 0.6f, 0, 0.6f) * day);
        float amb = 0.32f + 0.13f * day;
        setLighting(tmpSky, amb, tmpSun);
        float side = MathUtils.cos(ang);                     // Ost->West
        float el = Math.max(0.25f, e);                       // nachts schwaches Mondlicht von oben
        sun.direction.set(-side * 0.9f, -el * 1.1f - 0.1f, -0.35f).nor();
        nacht = 1f - smooth(-0.12f, 0.12f, e);
        // Nachts steht der Mond am Himmel, wo am Tag die Sonne war
        if (e > -0.12f) gestirn.set(side * 0.9f, e * 1.1f + 0.05f, 0.35f).nor(); else gestirn.set(-side * 0.9f, -e * 1.1f, 0.35f).nor();
        city.setNight(1f - smooth(0.0f, 0.4f, e));
    }

    /** Wetter: Himmel/Licht abdunkeln und entsättigen (dark 0..1), Blitz-Aufheller (flash 0..1). Nach applyDayNight aufrufen. */
    public void applyWeather(float dark, float flash) {
        if (dark <= 0.001f && flash <= 0.001f) return;
        float lum = sky.r * 0.3f + sky.g * 0.59f + sky.b * 0.11f;
        float k = 1f - 0.5f * dark, g = 0.6f * dark;
        sky.set(MathUtils.clamp((sky.r + (lum - sky.r) * g) * k + flash * 0.55f, 0, 1),
                MathUtils.clamp((sky.g + (lum - sky.g) * g) * k + flash * 0.55f, 0, 1),
                MathUtils.clamp((sky.b + (lum - sky.b) * g) * k + flash * 0.6f, 0, 1), 1f);
        fog.color.set(sky);
        float ak = 1f - 0.3f * dark;
        ambient.color.set(MathUtils.clamp(ambient.color.r * ak + flash * 0.6f, 0, 1), MathUtils.clamp(ambient.color.g * ak + flash * 0.6f, 0, 1),
                MathUtils.clamp(ambient.color.b * ak + flash * 0.65f, 0, 1), 1f);
        float sk = 1f - 0.75f * dark;
        sun.color.set(sun.color.r * sk, sun.color.g * sk, sun.color.b * sk, 1f);
    }

    private float sonnenkraft() { return sun.color.r * .5f + sun.color.g * .5f; }

    private static float smooth(float a, float b, float v) {
        float t = MathUtils.clamp((v - a) / (b - a), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    
    /** Mond, Raumstation und Flug: schwarzer Himmel, keine Stadt, kein Wetter. */
    private void imAll(GameWorld w, ch.blockcity.weltraum.Weltraum all) {
        all.szene(batch, ctx);
        for (Vehicle v : w.vehicles) {
            if (v.instance == null || v.pos.x < ch.blockcity.city.CityMap.WORLD_SIZE) continue;
            v.syncInstance();
            ctx.draw(v.instance, v.pos, Math.max(v.length, 4f));
        }
        for (Character c : w.npcs) {
            if (c.instance == null || c.pos.x < ch.blockcity.city.CityMap.WORLD_SIZE || vorDerLinse(w, c, ctx.cam.position)) continue;
            c.syncInstance();
            ctx.draw(c.instance, c.pos, 2f);
        }
        ch.blockcity.entity.Player p = w.player;
        if (!all.kino() && !all.imFlug()) {
            if (p.vehicle == null && p.verreist) { } else if (p.vehicle == null) { p.syncInstance(); if (!w.camera.firstPerson(w)) batch.render(p.instance, ctx.env); }
            else if (p.vehicle.showsRider() && p.vehicle.instance != null && !p.dead) renderRider(p, p.vehicle, 0);
        }
        for (int i = 0; i < w.systems.size; i++) {
            ch.blockcity.systems.GameSystem s = w.systems.get(i);
            if (s.auchImAll() && (!(s instanceof ch.blockcity.combat.WeaponSystem) || !p.verreist && !all.schwebt())) s.render3d(w, ctx);
        }
        all.szeneFertig(batch, ctx);
        ctx.env = env;
    }

    private float messZeit; private int messBilder;
    /** Läuft es nicht flüssig, lasse ich zuerst Spiegelbilder (unter 42) und Bildeffekte (unter 36) weg, unter 26 dann den Glanz und danach den Schatten. Den Schatten kann man in den Einstellungen wieder anschalten. */
    private void tempoPruefen(GameWorld w) {
        if (w.time < 20 || Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Desktop || Glanz.aus && sparen && schlicht && env.shadowMap == null) return;
        float dt = Gdx.graphics.getDeltaTime();
        if (dt > .5f) return; // Tab war weg oder das Handy gesperrt
        messZeit += dt; messBilder++;
        if (messZeit < 8) return;
        float fps = messBilder / messZeit; // die neuen Effekte gehen früher weg, Glanz und Schatten erst wenn es ruckelt
        if (fps < 26 || fps < 42 && !sparen && ch.blockcity.ui.Settings.effekte() > 0 || fps < 36 && !schlicht && ch.blockcity.ui.Settings.effekte() > 0) {
            if (!sparen && ch.blockcity.ui.Settings.effekte() > 0) { sparen = true; w.toast("Spiegelbilder aus, damit es flüssig läuft", 3f); }
            else if (!schlicht && ch.blockcity.ui.Settings.effekte() > 0) { schlicht = true; w.toast("Einfacheres Bild, damit es flüssig läuft", 3f); }
            else if (!Glanz.aus) { Glanz.aus = true; w.toast("Einfachere Oberflächen, damit es flüssig läuft", 3f); }
            else { ch.blockcity.ui.Settings.schatten = false; ch.blockcity.ui.Settings.save(); w.toast("Schatten ausgeschaltet, damit es flüssig läuft", 3f); }
        }
        messZeit = 0; messBilder = 0;
    }

    public void render(GameWorld w) {
        if (w.city.fremd != null) { Fernsicht.dunst = 0; imAll(w, ch.blockcity.weltraum.Weltraum.get(w)); return; }
        w.dayTime = (w.dayTime + Gdx.graphics.getDeltaTime() * HOURS_PER_SECOND) % 24f;
        applyDayNight(w.dayTime);
        applyWeather(ch.blockcity.weather.WeatherSystem.dark, ch.blockcity.weather.WeatherSystem.flash);
        ctx.viewDistance = ch.blockcity.ui.Settings.viewDistance() * ch.blockcity.weather.WeatherSystem.fogMul;
        if (w.city.keller != null) Gdx.gl.glClearColor(.05f, .055f, .065f, 1); else Gdx.gl.glClearColor(sky.r, sky.g, sky.b, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT | GL20.GL_STENCIL_BUFFER_BIT);
        ctx.cam = w.camera.cam;
        boolean luftbild=w.camera.override && ctx.cam.position.y>500;
        if (luftbild) {
            ctx.viewDistance=ctx.cam.position.y*1.8f;
            env.remove(ColorAttribute.Fog);
        }
        ctx.cam.far = ctx.viewDistance + 40f;
        float vorher=ctx.cam.near;
        // Ich erhöhe im Flug die Tiefengenauigkeit für Wasser und Pistenmarkierungen.
        ctx.cam.near=ch.blockcity.innen.InnenSystem.kameraDrin || w.city.keller != null || w.city.etage != null || w.camera.schnitt ? vorher : luftbild ? ctx.cam.position.y*.62f : !w.camera.freiFlug(w) ? vorher : Math.max(vorher, Math.min(4f, (ctx.cam.position.y-45f)*.025f));
        ctx.cam.update();
        ch.blockcity.innen.InnenSystem innen = ch.blockcity.innen.InnenSystem.get(w);
        innen.kamera(ctx);
        Fernsicht.nacht = MathUtils.clamp(nacht, 0, 1); Fernsicht.dunst = luftbild ? 0 : Fernsicht.dunst(ch.blockcity.weather.WeatherSystem.fogMul);
        if (himmel == null) himmel = new Himmel();
        float wetter = ch.blockcity.weather.WeatherSystem.dark;
        if (!luftbild && w.city.keller == null) himmel.zeichnen(ctx.cam, sky, gestirn, sun.color, nacht, Math.min(1, wetter * 1.3f), smooth(.3f, .9f, ch.blockcity.weather.WeatherSystem.fogMul));
        Fernsicht.rand = 0;
        if (!ch.blockcity.innen.InnenSystem.kameraDrin && w.city.keller == null) {
            if (fern == null) fern = new Fernsicht(w.city, city, w);
            fern.zeichnen(ctx.cam, sky, ambient.color, sun.color, sun.direction, ctx.cam.far);
        }
        boolean schatt = !luftbild && w.city.keller == null && !ch.blockcity.innen.InnenSystem.kameraDrin && ctx.cam.position.y < 160 && sonnenkraft() > .06f;
        if (schatten == null) schatten = new Schatten();
        env.shadowMap = schatt && schatten.vorbereiten(w, city, ctx.cam.position, ctx.cam.direction, sun.direction, ch.blockcity.ui.Settings.schatten ? ch.blockcity.ui.Settings.quality : 0) ? schatten : null;
        licht.sammeln(w, ctx.cam, Gdx.graphics.getDeltaTime()); Nass.takt(w, Gdx.graphics.getDeltaTime(), licht.nacht);
        stadtBatch.leer(); ch.blockcity.spass.Wiederholung film = ch.blockcity.spass.Wiederholung.get(); boolean kino = ch.blockcity.spass.Wiederholung.spielt(); if (film != null) film.beginn(Gdx.graphics.getDeltaTime());
        batch.begin(ctx.cam);
        long tc = ch.blockcity.debug.Profiler.t();
        boolean keller = w.city.keller != null; // unten in der Tiefgarage ist von der Stadt nichts zu sehen
        if (!H_CITY && !keller) city.render(ctx);
        ch.blockcity.debug.Profiler.addSystem(city, tc);
        stadtBatch.merken = !keller && !ch.blockcity.innen.InnenSystem.kameraDrin;
        float vehMax = Math.min(ctx.viewDistance, ch.blockcity.ui.Settings.vehicleDistance());
        city.lodDistance = ch.blockcity.ui.Settings.detailDistance();
        for (Vehicle v : w.vehicles) {
            if (v.instance == null || H_VEH || kino || Cockpit.ersetzt(w, v)) continue;
            float vm = v.length > 9f || v instanceof ch.blockcity.aircraft.Airplane ? ctx.viewDistance : vehMax;
            if (v.pos.dst2(ctx.cam.position) > vm * vm) continue;
            v.syncInstance();
            ctx.draw(v.instance, v.pos, Math.max(v.length, 4f));
            if (v instanceof ch.blockcity.netz.Geist g && g.showsRider() && !g.wer.dead) renderRider(g.wer, v, 0);
        }
        float npcMax = Math.min(ctx.viewDistance, ch.blockcity.ui.Settings.npcDistance());
        Vector3 cp = ctx.cam.position;
        for (int i = 0; i < w.npcs.size; i++) {
            Character c = w.npcs.get(i);
            if (kino || c.instance == null || c.vehicle != null || H_NPC || c instanceof ch.blockcity.netz.Mitspieler m && m.moebel > 0 || innen.nurDurchTuer(c) || vorDerLinse(w, c, cp)) continue;
            float d2 = c.pos.dst2(cp);
            if (d2 > npcMax * npcMax) continue;
            if (c.look != null) { // Aus einem Guss: ein Zeichenaufruf, fern nur der grobe Umriss
                if (!ctx.cam.frustum.sphereInFrustum(c.pos, 2.2f)) continue;
                c.fernmodell(d2 > 30f * 30f);
                c.syncInstance();
                batch.render(c.instance, innen.lichtFuer(c, env));
                continue;
            }
            if (d2 > 18f * 18f && c.instance.model == w.models.get("human")) { // Fern-LOD: 4 bzw. 2 statt ~12 Draw Calls
                boolean far = d2 > 50f * 50f;
                if (far ? c.lod2 == null : c.lod == null) makeLod(c, w, far);
                if (!ctx.cam.frustum.sphereInFrustum(c.pos, 2f)) continue;
                ModelInstance li = far ? c.lod2 : c.lod;
                li.transform.setToTranslation(c.pos).rotate(Vector3.Y, c.yaw * MathUtils.radiansToDegrees);
                if (c.dead || c.knockdownTimer > 0) li.transform.translate(0, 0.2f, 0).rotate(Vector3.X, -90f);
                batch.render(li, env);
                continue;
            }
            c.syncInstance();
            ctx.env = innen.lichtFuer(c, env);
            ctx.draw(c.instance, c.pos, 2f);
            ctx.env = env;
        }
        if (kino) film.zeichnen(batch, env);
        else if (w.player.verreist) { /* sitzt in der Rakete */ }
        else if (w.player.vehicle == null) {
            w.player.syncInstance(); // auch in der Ego-Perspektive: Waffenmodul braucht die Armstellung
            if (!w.camera.firstPerson(w) && !ch.blockcity.spass.Versteckis.unsichtbar(w, w.player)) batch.render(w.player.instance, innen.lichtFuer(w.player, env));
        } else if (w.player.vehicle.showsRider() && !(w.camera.firstPerson(w) && Cockpit.sitz(w.player.vehicle) != null) && w.player.vehicle.instance != null && !w.player.dead) {
            renderRider(w.player, w.player.vehicle, w.player.vehicle instanceof ch.blockcity.netz.Geist ? -.65f : 0);
        }
        if (!H_SYS && !kino) for (int i = 0; i < w.systems.size; i++) {
            boolean hand = w.systems.get(i) instanceof ch.blockcity.combat.WeaponSystem;
            if (hand) ctx.env = innen.lichtFuer(w.player, env); // Waffe in der Hand im selben Licht wie die Figur
            w.systems.get(i).render3d(w, ctx);
            ctx.env = env;
        }
        batch.end();
        stadtBatch.merken = false; if (film != null) film.ende();
        tempoPruefen(w);
        env.shadowMap = null;
        if (schatt && !kino) schatten.flache(w, ctx.cam, sun.direction, Math.min(.34f, sonnenkraft() * .55f));
        innen.tuerblick(w, ctx);
        if (schilder == null) schilder = new ch.blockcity.innen.Schilder();
        schilder.zeichnen(w, ctx, com.badlogic.gdx.Gdx.graphics.getDeltaTime(), 0.55f + 0.45f * MathUtils.clamp(MathUtils.sin((w.dayTime - 6f) / 12f * MathUtils.PI) * 2.5f, 0f, 1f));
        boolean draussen = !keller && !ch.blockcity.innen.InnenSystem.kameraDrin && !luftbild, stube = !luftbild && (ch.blockcity.innen.InnenSystem.kameraDrin || ch.blockcity.home.HomeSystem.get(w).kameraDrin(ctx.cam.position)); // in Stuben und Läden kein Nachtschein, sonst glühen weisse Wände
        if (!luftbild && !keller && w.city.etage == null && !ch.blockcity.home.HomeSystem.daheim(w)) { if (niederschlag == null) niederschlag = new Niederschlag(); niederschlag.zeichnen(w, ctx.cam, licht, ambient.color, sun.color, nacht, ch.blockcity.innen.InnenSystem.kameraDrin, Gdx.graphics.getDeltaTime()); }
        if (!luftbild && w.camera.firstPerson(w)) { if (cockpit == null) cockpit = new Cockpit(); env.remove(ColorAttribute.Fog); cockpit.zeichnen(w, ctx.cam, batch, env, sun, ambient.color, licht, spiegel.hinten(), !draussen, Gdx.graphics.getDeltaTime()); env.set(fog); }
        if (!schlicht && !luftbild && ch.blockcity.ui.Settings.effekte() > 0) {
            if (nachbild == null) nachbild = new Nachbild();
            nachbild.zeichnen(ctx.cam, gestirn, sun.color, draussen ? MathUtils.clamp(1.25f - wetter * 2.5f, 0, 1) * smooth(.05f, .5f, sonnenkraft()) * (1 - nacht) : 0, stube ? .1f : draussen ? nacht : .35f);
        }
        if (draussen) spiegel.zeichnen(w, stadtBatch, env, ctx.cam, szene, Gdx.graphics.getDeltaTime(), ch.blockcity.weather.WeatherSystem.naesse);
        ctx.cam.near=vorher;
        if (luftbild) env.set(fog);
    }

    /** Himmel und Stadt noch einmal für die Spiegelbilder, mit weniger Einzelheiten. */
    private final Spiegel.Szene szene = new Spiegel.Szene() {
        @Override public void himmel(com.badlogic.gdx.graphics.PerspectiveCamera c) { himmel.nochmal = true; himmel.zeichnen(c, sky, gestirn, sun.color, nacht, Math.min(1, ch.blockcity.weather.WeatherSystem.dark * 1.3f), smooth(.3f, .9f, ch.blockcity.weather.WeatherSystem.fogMul)); himmel.nochmal = false; if (!spiegel.ohneFern) fern.zeichnen(c, sky, ambient.color, sun.color, sun.direction, c.far); }
        @Override public void stadt(com.badlogic.gdx.graphics.PerspectiveCamera c, float weit, float nah) { city.spiegelbild(batch, env, c, Math.min(weit, ctx.viewDistance), nah); }
    };

    /** Fahrer sitzt sichtbar auf Motorrad/Boot: Figur an der Sitzposition, Beine/Arme nach vorn. */
    /** Steht jemand direkt vor der Kamera, sähe ich nur noch einen Hinterkopf. Dann zeichne ich ihn für den Moment nicht. */
    public static boolean vorDerLinse(GameWorld w, Character c, Vector3 kamera) {
        if (c.dead || c.vehicle != null || w.player.vehicle != null || w.camera.firstPerson(w)) return false;
        float dx = c.pos.x - kamera.x, dz = c.pos.z - kamera.z, dy = kamera.y - c.pos.y;
        return dx * dx + dz * dz < 0.95f * 0.95f && dy > -0.2f && dy < 2.5f;
    }

    private void renderRider(Character p, Vehicle v, float hinten) {
        p.walkPhase = 0f;
        p.syncInstance();
        ModelInstance mi = p.instance;
        mi.transform.set(v.instance.transform).translate(0, v.riderY, v.riderZ + hinten);
        com.badlogic.gdx.graphics.g3d.model.Node n;
        for (String k : new String[]{"kneeL", "kneeR"}) if ((n = mi.getNode(k)) != null) n.rotation.set(Vector3.X, v.riderKnieDeg);
        for (String k : new String[]{"ellL", "ellR"}) if ((n = mi.getNode(k)) != null) n.rotation.set(Vector3.X, v.riderEllDeg);
        for (String k : new String[]{"footL", "footR"}) if ((n = mi.getNode(k)) != null) n.rotation.idt();
        if ((n = mi.getNode("torso")) != null) n.rotation.set(Vector3.X, v.riderBeuge);
        if ((n = mi.getNode("head")) != null) n.rotation.set(Vector3.X, -v.riderBeuge * .8f);
        if ((n = mi.getNode("legL")) != null) n.rotation.set(Vector3.X, v.riderLegDeg);
        if ((n = mi.getNode("legR")) != null) n.rotation.set(Vector3.X, v.riderLegDeg);
        if ((n = mi.getNode("armL")) != null) n.rotation.set(Vector3.X, v.riderArmDeg);
        if ((n = mi.getNode("armR")) != null) n.rotation.set(Vector3.X, v.riderArmDeg);
        mi.calculateTransforms();
        batch.render(mi, ctx.env);
    }

    private void makeLod(Character c, GameWorld w, boolean far) {
        ModelInstance li = new ModelInstance(w.models.get(far ? "human_lod2" : "human_lod"));
        if (far) c.lod2 = li; else c.lod = li;
        String[] ids = {"shirt", "pants", "skin", "hair"};
        for (String id : ids) {
            com.badlogic.gdx.graphics.g3d.Material src = c.instance.getMaterial(id), dst = li.getMaterial(id);
            if (src != null && dst != null) dst.set(src.get(ColorAttribute.Diffuse));
        }
    }

    @Override
    public void dispose() {
        if (schilder != null) schilder.dispose();
        if (fern != null) fern.dispose();
        if (himmel != null) himmel.dispose(); if (cockpit != null) cockpit.dispose();
        if (schatten != null) schatten.dispose();
        spiegel.dispose(); if (nachbild != null) nachbild.dispose(); if (niederschlag != null) niederschlag.dispose();
        batch.dispose();
        city.dispose();
    }
}
