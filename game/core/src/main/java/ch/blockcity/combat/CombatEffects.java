package ch.blockcity.combat;

import ch.blockcity.GameWorld;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

import java.util.Random;

/**
 * Vorallokierte Effekte: Partikel-Würfel (Funken, Blut, Staub, Feuer, Rauch) und Leuchtspuren.
 * Keine Allokation pro Frame. Verblassen = Schrumpfen (kein Alpha nötig).
 */
final class CombatEffects {
    static final int MAX_PARTICLES = 150;
    static final int MAX_TRACERS = 24;

    private static final class Particle {
        boolean active;
        float x, y, z, vx, vy, vz;
        float life, maxLife, size0, size1, grav, drag, spin, spinSpeed, ax, az;
        float r, g, b;
        boolean glow, ground;
        ModelInstance inst;
        ColorAttribute diffuse, emissive;
    }

    private static final class Tracer {
        boolean active;
        float x0, y0, z0, x1, y1, z1, life, maxLife, width;
        float r, g, b;
        ModelInstance inst;
        ColorAttribute diffuse, emissive;
    }

    private final Particle[] particles = new Particle[MAX_PARTICLES];
    private final Tracer[] tracers = new Tracer[MAX_TRACERS];
    private int nextParticle, nextTracer;
    private final Random rnd = new Random(7);
    private final Vector3 tmp = new Vector3();

    CombatEffects(GameWorld world) {
        for (int i = 0; i < MAX_PARTICLES; i++) {
            Particle p = new Particle();
            p.inst = new ModelInstance(world.models.get(WeaponModels.FX));
            p.diffuse = (ColorAttribute) p.inst.materials.get(0).get(ColorAttribute.Diffuse);
            p.emissive = (ColorAttribute) p.inst.materials.get(0).get(ColorAttribute.Emissive);
            particles[i] = p;
        }
        for (int i = 0; i < MAX_TRACERS; i++) {
            Tracer t = new Tracer();
            t.inst = new ModelInstance(world.models.get(WeaponModels.FX));
            t.diffuse = (ColorAttribute) t.inst.materials.get(0).get(ColorAttribute.Diffuse);
            t.emissive = (ColorAttribute) t.inst.materials.get(0).get(ColorAttribute.Emissive);
            tracers[i] = t;
        }
    }

    private float rf(float a, float b) { return a + rnd.nextFloat() * (b - a); }

    /** Holt einen freien Partikel (oder überschreibt den ältesten im Ring). */
    private Particle obtain() {
        for (int k = 0; k < MAX_PARTICLES; k++) {
            int i = (nextParticle + k) % MAX_PARTICLES;
            if (!particles[i].active) { nextParticle = (i + 1) % MAX_PARTICLES; return particles[i]; }
        }
        Particle p = particles[nextParticle];
        nextParticle = (nextParticle + 1) % MAX_PARTICLES;
        return p;
    }

    void spawn(float x, float y, float z, float vx, float vy, float vz, float life, float size0, float size1,
               float grav, float drag, float r, float g, float b, boolean glow) {
        Particle p = obtain();
        p.active = true;
        p.x = x; p.y = y; p.z = z; p.vx = vx; p.vy = vy; p.vz = vz;
        p.life = p.maxLife = life; p.size0 = size0; p.size1 = size1; p.grav = grav; p.drag = drag;
        p.r = r; p.g = g; p.b = b; p.glow = glow;
        p.spin = rf(0, 360); p.spinSpeed = rf(-400, 400);
        p.ax = rf(-1, 1); p.az = rf(-1, 1);
        p.ground = false;
    }

    /** Leuchtspur von a nach b. */
    void tracer(Vector3 a, Vector3 b, float r, float g, float bl, float width, float life) {
        Tracer t = tracers[nextTracer];
        nextTracer = (nextTracer + 1) % MAX_TRACERS;
        t.active = true;
        t.x0 = a.x; t.y0 = a.y; t.z0 = a.z; t.x1 = b.x; t.y1 = b.y; t.z1 = b.z;
        t.life = t.maxLife = life; t.width = width;
        t.r = r; t.g = g; t.b = bl;
    }

    void muzzleFlash(Vector3 at, Vector3 dir) {
        ch.blockcity.audio.AudioSystem.playAt("shot", at, 0.9f);
        spawn(at.x, at.y, at.z, dir.x * 2, dir.y * 2, dir.z * 2, 0.06f, 0.22f, 0.1f, 0, 0, 1f, 0.9f, 0.4f, true);
        spawn(at.x + dir.x * 0.15f, at.y + dir.y * 0.15f, at.z + dir.z * 0.15f, dir.x * 4, dir.y * 4, dir.z * 4,
                0.05f, 0.14f, 0.05f, 0, 0, 1f, 0.6f, 0.15f, true);
    }

    /** Einschlag in Wand/Boden: Staub + Funken. */
    void impact(Vector3 at, Vector3 dir) {
        for (int i = 0; i < 4; i++) {
            spawn(at.x, at.y, at.z, -dir.x * rf(1, 3) + rf(-1.5f, 1.5f), rf(0.5f, 2.5f), -dir.z * rf(1, 3) + rf(-1.5f, 1.5f),
                    rf(0.25f, 0.5f), rf(0.1f, 0.18f), 0.02f, 6f, 1.5f, 0.7f, 0.68f, 0.62f, false);
        }
        spawn(at.x, at.y, at.z, 0, 0, 0, 0.06f, 0.16f, 0.05f, 0, 0, 1f, 0.85f, 0.4f, true);
    }

    /** Treffer an Fahrzeug: Funken. */
    void sparks(Vector3 at, Vector3 dir) {
        for (int i = 0; i < 5; i++) {
            spawn(at.x, at.y, at.z, -dir.x * rf(2, 5) + rf(-2, 2), rf(1, 4), -dir.z * rf(2, 5) + rf(-2, 2),
                    rf(0.15f, 0.35f), 0.07f, 0.02f, 12f, 0.5f, 1f, rf(0.6f, 0.9f), 0.2f, true);
        }
    }

    /** Treffer an Figur: rote Würfel in Schussrichtung. */
    void blood(Vector3 at, Vector3 dir, int count) {
        for (int i = 0; i < count; i++) {
            spawn(at.x, at.y, at.z, dir.x * rf(1, 4) + rf(-1.2f, 1.2f), rf(0.5f, 3f), dir.z * rf(1, 4) + rf(-1.2f, 1.2f),
                    rf(0.4f, 0.8f), rf(0.08f, 0.16f), 0.03f, 14f, 0.8f, rf(0.55f, 0.8f), 0.02f, 0.03f, false);
        }
    }

    /** Feuerball + Rauch + Trümmer. */
    void explosion(Vector3 at, float radius) {
        ch.blockcity.audio.AudioSystem.playAt("explosion", at, 1f);
        int n = MathUtils.clamp((int) (radius * 3f), 10, 22);
        for (int i = 0; i < n; i++) {
            float a = rf(0, MathUtils.PI2), up = rf(0.2f, 1f);
            float sp = rf(radius * 0.6f, radius * 1.6f);
            float c = rf(0, 1);
            spawn(at.x + rf(-0.5f, 0.5f), at.y + rf(0.2f, 1f), at.z + rf(-0.5f, 0.5f),
                    MathUtils.cos(a) * sp * (1 - up * 0.5f), up * sp * 0.8f, MathUtils.sin(a) * sp * (1 - up * 0.5f),
                    rf(0.45f, 0.8f), rf(0.6f, 1.2f), rf(1.6f, 2.6f) * radius / 5f, -1.5f, 3.5f,
                    1f, 0.35f + c * 0.5f, 0.05f + c * 0.15f, true);
        }
        for (int i = 0; i < 7; i++) {
            float a = rf(0, MathUtils.PI2), sp = rf(0.5f, 2.5f);
            float gr = rf(0.12f, 0.28f);
            spawn(at.x + rf(-1, 1), at.y + rf(0.5f, 1.5f), at.z + rf(-1, 1), MathUtils.cos(a) * sp, rf(2f, 4f), MathUtils.sin(a) * sp,
                    rf(1.4f, 2.4f), rf(0.8f, 1.2f), rf(2f, 3.2f), -0.6f, 0.8f, gr, gr, gr * 1.05f, false);
        }
        for (int i = 0; i < 8; i++) {
            float a = rf(0, MathUtils.PI2), sp = rf(5f, 12f);
            spawn(at.x, at.y + 0.5f, at.z, MathUtils.cos(a) * sp, rf(4f, 10f), MathUtils.sin(a) * sp,
                    rf(0.8f, 1.6f), rf(0.15f, 0.3f), 0.1f, 20f, 0.2f, 0.15f, 0.13f, 0.12f, false);
        }
    }

    /** Rauchspur einer Rakete. */
    void smokePuff(Vector3 at) {
        float gr = rf(0.55f, 0.75f);
        spawn(at.x, at.y, at.z, rf(-0.3f, 0.3f), rf(0.3f, 0.8f), rf(-0.3f, 0.3f), rf(0.5f, 0.9f), 0.25f, 0.7f, -0.5f, 1f, gr, gr, gr, false);
    }

    void update(GameWorld world, float dt) {
        for (int i = 0; i < MAX_PARTICLES; i++) {
            Particle p = particles[i];
            if (!p.active) continue;
            p.life -= dt;
            if (p.life <= 0) { p.active = false; continue; }
            p.vy -= p.grav * dt;
            float k = Math.max(0, 1 - p.drag * dt);
            p.vx *= k; p.vy *= k; p.vz *= k;
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt;
            float unten = p.grav > 0 ? world.city.boden(p.x, p.z) + 0.05f : 0;
            if (p.grav > 0 && p.y < unten) { p.y = unten; p.vy = 0; p.vx *= 0.5f; p.vz *= 0.5f; p.spinSpeed = 0; }
            p.spin += p.spinSpeed * dt;
        }
        for (int i = 0; i < MAX_TRACERS; i++) {
            Tracer t = tracers[i];
            if (!t.active) continue;
            t.life -= dt;
            if (t.life <= 0) t.active = false;
        }
    }

    void render(RenderContext ctx) {
        float vd2 = 150f * 150f;
        Vector3 cp = ctx.cam.position;
        for (int i = 0; i < MAX_PARTICLES; i++) {
            Particle p = particles[i];
            if (!p.active) continue;
            float dx = p.x - cp.x, dy = p.y - cp.y, dz = p.z - cp.z;
            if (dx * dx + dy * dy + dz * dz > vd2) continue;
            float t = 1f - p.life / p.maxLife;
            float s = p.size0 + (p.size1 - p.size0) * t;
            if (s <= 0.005f) continue;
            tmp.set(p.x, p.y, p.z);
            if (!ctx.cam.frustum.sphereInFrustum(tmp, s)) continue;
            p.inst.transform.setToTranslation(p.x, p.y, p.z);
            tmp.set(p.ax, 1, p.az).nor();
            p.inst.transform.rotate(tmp, p.spin).scale(s, s, s);
            if (p.glow) {
                // Feuer: von gelb/orange zu dunkelrot
                float f = 1f - t * 0.7f;
                p.diffuse.color.set(p.r * f, p.g * f * f, p.b * f, 1);
                p.emissive.color.set(p.r * f * 0.9f, p.g * f * f * 0.8f, p.b * f * 0.5f, 1);
            } else {
                p.diffuse.color.set(p.r, p.g, p.b, 1);
                p.emissive.color.set(0, 0, 0, 1);
            }
            ctx.batch.render(p.inst, ctx.env);
        }
        for (int i = 0; i < MAX_TRACERS; i++) {
            Tracer t = tracers[i];
            if (!t.active) continue;
            float dx = t.x1 - t.x0, dy = t.y1 - t.y0, dz = t.z1 - t.z0;
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 0.05f) continue;
            float mx = (t.x0 + t.x1) * 0.5f, my = (t.y0 + t.y1) * 0.5f, mz = (t.z0 + t.z1) * 0.5f;
            tmp.set(mx, my, mz);
            if (!ctx.cam.frustum.sphereInFrustum(tmp, len * 0.5f)) continue;
            float yawDeg = MathUtils.atan2(dx, dz) * MathUtils.radiansToDegrees;
            float pitchDeg = MathUtils.atan2(dy, (float) Math.sqrt(dx * dx + dz * dz)) * MathUtils.radiansToDegrees;
            float f = t.life / t.maxLife;
            float w = t.width * (0.4f + 0.6f * f);
            t.inst.transform.setToTranslation(mx, my, mz).rotate(Vector3.Y, yawDeg).rotate(Vector3.X, -pitchDeg).scale(w, w, len);
            t.diffuse.color.set(t.r, t.g, t.b, 1);
            t.emissive.color.set(t.r * f, t.g * f, t.b * f, 1);
            ctx.batch.render(t.inst, ctx.env);
        }
    }

    void clear() {
        for (Particle p : particles) p.active = false;
        for (Tracer t : tracers) t.active = false;
    }
}
