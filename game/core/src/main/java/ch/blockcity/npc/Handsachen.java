package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.render.RenderContext;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

/** Dinge, die jemand in der Hand hält oder neben sich liegen hat. Jedes Ding ist ein Netz und ein Zeichenaufruf, alle Leute teilen sich dieselben Vorlagen. */
final class Handsachen {
    static final int NICHTS = 0, HANDY = 1, HUT = 5, BECHER = 6, WURST = 7, KARTE = 8, BRIEF = 9, HACKE = 10, GLACE = 11;
    private static final int TUCH = 12, SCHIRM = 15, LEINE = 20, ZAHL = 21;
    private static final int[] SCHIRME = {0xc03030, 0x2858a8, 0x202228, 0xe0b830, 0x3a8a50}, TUECHER = {0xe05050, 0x40a0d8, 0xf0c040};

    private final ModelInstance[] ding = new ModelInstance[ZAHL];
    private ModelInstance[] hunde;
    private final Vector3 v = new Vector3(), a = new Vector3(), b = new Vector3();
    private final Matrix4 m = new Matrix4();
    private MeshPartBuilder bau;

    private void q(int c, float x, float y, float z, float sx, float sy, float sz) {
        bau.setColor((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
        BoxShapeBuilder.build(bau, x, y, z, sx, sy, sz);
    }

    /** Nullpunkt ist die Faust, y zeigt entlang des Unterarms nach oben und z nach vorn. */
    private ModelInstance ding(GameWorld w, int art) {
        if (ding[art] != null) return ding[art];
        ModelBuilder mb = w.models.builder();
        mb.begin();
        bau = mb.part("ding", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal | Usage.ColorPacked, new Material(ColorAttribute.createDiffuse(Color.WHITE)));
        if (art >= SCHIRM && art < SCHIRM + SCHIRME.length) {
            int f = SCHIRME[art - SCHIRM];
            q(0x4c4c52, 0, 0.42f, 0, 0.035f, 1.0f, 0.035f); q(0x5a3a22, 0, -0.1f, 0, 0.05f, 0.14f, 0.05f);
            for (int k = 0; k < 3; k++) q(k == 0 ? Aussehen.dunkler(f, 0.85f) : f, 0, 0.9f + k * 0.075f, 0, 1.2f - k * 0.36f, 0.075f, 1.2f - k * 0.36f);
        } else if (art >= TUCH && art < TUCH + TUECHER.length) {
            int f = TUECHER[art - TUCH];
            for (int i = 0; i < 5; i++) q(i % 2 == 0 ? f : 0xf6f2e6, 0, 0.02f, -0.92f + i * 0.46f, 0.95f, 0.03f, 0.46f);
            q(0xf6f2e6, 0, 0.07f, 0.98f, 0.6f, 0.1f, 0.26f);
        } else switch (art) {
            case HANDY -> { q(0x14141a, 0, 0, 0, 0.085f, 0.17f, 0.022f); q(0x8ac8f0, 0, 0.005f, 0.012f, 0.072f, 0.14f, 0.004f); q(0x30303a, 0.02f, 0.06f, -0.013f, 0.03f, 0.03f, 0.006f); }
            case HUT -> { q(0x3a3a44, 0, 0, 0, 0.62f, 0.035f, 0.62f); q(0x3a3a44, 0, 0.09f, 0, 0.38f, 0.16f, 0.38f); q(0x8a2a2a, 0, 0.035f, 0, 0.39f, 0.04f, 0.39f); }
            case BECHER -> { q(0xf4f0e4, 0, 0, 0, 0.09f, 0.13f, 0.09f); q(0x6a4024, 0, 0, 0, 0.095f, 0.05f, 0.095f); q(0x2a2a2e, 0, 0.075f, 0, 0.1f, 0.025f, 0.1f); }
            case WURST -> { q(0xe0b060, 0, 0, 0.03f, 0.08f, 0.08f, 0.22f); q(0xa04420, 0, 0.045f, 0.03f, 0.05f, 0.05f, 0.27f); q(0xf0c828, 0, 0.075f, 0.03f, 0.02f, 0.015f, 0.2f); }
            case KARTE -> { q(0xf2ecd8, 0, 0, 0, 0.46f, 0.3f, 0.012f); q(0x70b060, -0.1f, 0.03f, 0.008f, 0.14f, 0.12f, 0.004f); q(0x60a0d8, 0.1f, -0.04f, 0.008f, 0.16f, 0.1f, 0.004f); q(0xd04040, 0.02f, 0.06f, 0.008f, 0.3f, 0.015f, 0.005f); }
            case BRIEF -> { q(0xf8f6ee, 0, 0, 0, 0.2f, 0.14f, 0.03f); q(0xd03030, 0.07f, 0.04f, 0.017f, 0.04f, 0.04f, 0.004f); }
            case HACKE -> { q(0x8a6034, 0, -0.1f, 0, 0.04f, 1.5f, 0.04f); q(0x70747c, 0, -0.84f, 0.09f, 0.2f, 0.04f, 0.22f); }
            case GLACE -> { q(0xd8a050, 0, 0, 0, 0.06f, 0.13f, 0.06f); q(0xf4b0c0, 0, 0.1f, 0, 0.1f, 0.09f, 0.1f); q(0x7a4a30, 0, 0.17f, 0, 0.08f, 0.06f, 0.08f); }
            case LEINE -> q(0x9a2828, 0, 0, 0.5f, 0.02f, 0.02f, 1f);
            default -> { q(0xffffff, 0, 0, 0, 0.1f, 0.1f, 0.1f); }
        }
        com.badlogic.gdx.graphics.g3d.Model modell = mb.end();
        w.models.register("handding" + art, modell);
        return ding[art] = new ModelInstance(modell);
    }

    void zeichnen(GameWorld w, RenderContext ctx, com.badlogic.gdx.utils.Array<Pedestrian> leute, boolean regen) {
        float cx = ctx.cam.position.x, cz = ctx.cam.position.z, dt = Math.min(0.05f, com.badlogic.gdx.Gdx.graphics.getDeltaTime());
        boolean hundeAn = ch.blockcity.ui.Settings.quality > 0;
        for (int i = 0; i < leute.size; i++) {
            Pedestrian p = leute.get(i);
            float dx = p.pos.x - cx, dz = p.pos.z - cz, d2 = dx * dx + dz * dz;
            if (d2 > 60f * 60f || p.instance == null || p.removed) continue;
            if (p.dogType >= 0) { if (p.dead) p.dogType = -1; else if (hundeAn) hund(w, ctx, p, dt, d2); }
            if (p.dead || p.knockdownTimer > 0 || !ctx.cam.frustum.sphereInFrustum(p.pos.x, p.pos.y + 1f, p.pos.z, 2f)) continue;
            if (p.state == Pedestrian.State.LIEGEN) { ModelInstance t = ding(w, TUCH + (p.nummer & 0xff) % TUECHER.length); t.transform.setToTranslation(p.pos).rotate(Vector3.Y, p.yaw * MathUtils.radiansToDegrees + 180f); ctx.batch.render(t, ctx.env); continue; }
            if (p.schirm) { halten(w, ctx, p, "ellL", SCHIRM + (p.nummer & 0xff) % SCHIRME.length, 0f, true); if (p.schirm && p.inDerHand() == NICHTS) continue; }
            int k = p.inDerHand();
            if (k == NICHTS || d2 > 40f * 40f) continue;
            if (k == HUT) {
                Node kopf = p.instance.getNode("head");
                ModelInstance h = ding(w, HUT);
                h.transform.set(p.instance.transform).mul(kopf.globalTransform).translate(0, 0.4f, 0);
                ctx.batch.render(h, ctx.env);
            } else halten(w, ctx, p, "ellR", k, k == HANDY || k == KARTE ? 1f : 0f, k != HACKE);
        }
    }

    /** Hängt ein Ding an die Faust. Aufrecht heisst: es bleibt senkrecht, egal wie der Unterarm steht. */
    private void halten(GameWorld w, RenderContext ctx, Pedestrian p, String knochen, int art, float zumGesicht, boolean aufrecht) {
        Node n = p.instance.getNode(knochen);
        ModelInstance d = ding(w, art);
        m.set(p.instance.transform).mul(n.globalTransform);
        if (aufrecht) {
            v.set(0, -0.3f, 0.02f).mul(m);
            d.transform.setToTranslation(v).rotate(Vector3.Y, p.yaw * MathUtils.radiansToDegrees + (zumGesicht > 0 ? 180f : 0f));
            if (zumGesicht > 0) d.transform.rotate(Vector3.X, -p.handyNeigung());
            if (p.groesse != 1f) d.transform.scale(p.groesse, p.groesse, p.groesse);
        } else d.transform.set(m).translate(0, -0.3f, 0.02f).rotate(Vector3.X, 62f);
        ctx.batch.render(d, ctx.env);
    }

    private static final String[] BEINE = {"b0", "b1", "b2", "b3"};

    private void hund(GameWorld w, RenderContext ctx, Pedestrian p, float dt, float d2) {
        float fx = MathUtils.sin(p.yaw), fz = MathUtils.cos(p.yaw);
        // Der Hund trabt schräg vor seinem Menschen, im Stehen schnuppert er daneben
        float vor = p.state == Pedestrian.State.WALK ? 0.9f : 0.5f, tx = p.pos.x + fx * vor - fz * 0.75f, tz = p.pos.z + fz * vor + fx * 0.75f;
        if (!p.dogInit) { p.dogInit = true; p.dogX = tx; p.dogZ = tz; p.dogYaw = p.yaw; }
        float dx = tx - p.dogX, dz = tz - p.dogZ, d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d > 7f) { p.dogX = tx; p.dogZ = tz; d = 0; dx = dz = 0; }
        float step = d > 0.15f ? Math.min(d - 0.1f, (p.state == Pedestrian.State.FLEE ? 6.5f : 1f + d * 2.2f) * dt) : 0f;
        if (step > 0f) {
            p.dogX += dx / d * step; p.dogZ += dz / d * step;
            p.dogYaw = ch.blockcity.entity.Character.lerpAngle(p.dogYaw, MathUtils.atan2(dx, dz), Math.min(1f, 8f * dt));
        }
        p.dogPhase += step * 9f + dt * 0.7f;
        if (p.dogInst == null) {
            if (hunde == null) hunde = new ModelInstance[Aussehen.HUNDE];
            if (hunde[p.dogType] == null) hunde[p.dogType] = new ModelInstance(Aussehen.hund(w, p.dogType));
            p.dogInst = hunde[p.dogType].copy();
        }
        ModelInstance mi = p.dogInst;
        float y = w.groundHeight(p.dogX, p.dogZ, p.pos.y + 0.6f);
        v.set(p.dogX, y + 0.3f, p.dogZ);
        if (!ctx.cam.frustum.sphereInFrustum(v, 0.9f)) return;
        mi.transform.setToTranslation(p.dogX, y, p.dogZ).rotate(Vector3.Y, p.dogYaw * MathUtils.radiansToDegrees);
        float sw = step > 0f ? MathUtils.sin(p.dogPhase) * 36f : 0f, ruhig = step > 0f ? 0f : 1f;
        for (int i = 0; i < 4; i++) mi.getNode(BEINE[i]).rotation.set(Vector3.X, i == 0 || i == 3 ? sw : -sw);
        mi.getNode("schwanz").rotation.set(Vector3.Z, MathUtils.sin(p.dogPhase * (step > 0f ? 1.2f : 9f)) * 28f);
        mi.getNode("kopf").rotation.setEulerAngles(MathUtils.sin(p.dogPhase * 1.1f) * 22f * ruhig, ruhig * (18f + 22f * MathUtils.sin(p.dogPhase * 0.6f)), 0);
        mi.calculateTransforms();
        ctx.batch.render(mi, ctx.env);
        if (d2 > 26f * 26f || p.knockdownTimer > 0) return;
        // Leine von der Hand zum Halsband
        Node hand = p.instance.getNode("ellL");
        m.set(p.instance.transform).mul(hand.globalTransform);
        a.set(0, -0.3f, 0).mul(m);
        b.set(p.dogX + MathUtils.sin(p.dogYaw) * 0.25f, y + 0.4f, p.dogZ + MathUtils.cos(p.dogYaw) * 0.25f).sub(a);
        float l = b.len();
        if (l > 3.5f || l < 0.05f) return;
        ModelInstance s = ding(w, LEINE);
        s.transform.setToTranslation(a).rotate(Vector3.Y, MathUtils.atan2(b.x, b.z) * MathUtils.radiansToDegrees).rotate(Vector3.X, -MathUtils.asin(b.y / l) * MathUtils.radiansToDegrees).scale(1, 1, l);
        ctx.batch.render(s, ctx.env);
    }
}
