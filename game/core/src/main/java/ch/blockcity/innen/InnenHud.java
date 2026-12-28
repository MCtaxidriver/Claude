package ch.blockcity.innen;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;

/** Rahmen um den angeschauten Gegenstand mit Name und Preis, dazu der Balken beim Halten. */
public final class InnenHud implements Hud.Overlay {
    private final Vector3 v = new Vector3();
    private final Color c = new Color();

    public static void install(GameScreen s) { s.hud.overlays.add(new InnenHud()); }

    @Override
    public void draw(GameWorld w, Hud hud) {
        InnenSystem in = InnenSystem.get(w);
        if (in != null && in.blende > 0.01f) { hud.begin(); hud.box(0, 0, hud.W(), hud.H(), 0, 0, 0, in.blende); }
        if (in == null || in.titel == null || MenuUi.isOpen() || hud.hideHud || w.player.dead) return;
        hud.begin();
        float s = hud.scale, W = hud.W(), H = hud.H();
        Ding d = in.ziel;
        if (d != null) {
            float x0 = 1e9f, x1 = -1e9f, y0 = 1e9f, y1 = -1e9f; boolean vorn = true;
            for (int i = 0; i < 8; i++) {
                v.set(d.x + ((i & 1) == 0 ? -d.hx : d.hx), d.y + ((i & 2) == 0 ? -d.hy : d.hy), d.z + ((i & 4) == 0 ? -d.hz : d.hz));
                float px = v.x - w.camera.cam.position.x, py = v.y - w.camera.cam.position.y, pz = v.z - w.camera.cam.position.z;
                if (px * w.camera.cam.direction.x + py * w.camera.cam.direction.y + pz * w.camera.cam.direction.z < 0.15f) { vorn = false; break; }
                w.camera.cam.project(v, 0, 0, W, H);
                x0 = Math.min(x0, v.x); x1 = Math.max(x1, v.x); y0 = Math.min(y0, v.y); y1 = Math.max(y1, v.y);
            }
            if (vorn && x1 > 0 && x0 < W && y1 > 0 && y0 < H) {
                x0 = Math.max(x0, 4); y0 = Math.max(y0, 4); x1 = Math.min(x1, W - 4); y1 = Math.min(y1, H - 4);
                float l = Math.min(22 * s, Math.min(x1 - x0, y1 - y0) * 0.35f), t = Math.max(2, 2.5f * s);
                for (int k = 0; k < 4; k++) {
                    float ex = (k & 1) == 0 ? x0 : x1, ey = (k & 2) == 0 ? y0 : y1;
                    hud.box((k & 1) == 0 ? ex : ex - l, (k & 2) == 0 ? ey : ey - t, l, t, 1f, 0.92f, 0.4f, 0.95f);
                    hud.box((k & 1) == 0 ? ex : ex - t, (k & 2) == 0 ? ey : ey - l, t, l, 1f, 0.92f, 0.4f, 0.95f);
                }
            }
        }
        // Text immer an derselben Stelle, damit er nie unter einem Knopf liegt
        float th = hud.textHeight(1f), td = hud.textHeight(0.75f), y = H * 0.24f, pad = 7 * s;
        float b = Math.max(hud.textWidth(in.titel, 1f), in.detail == null ? 0 : hud.textWidth(in.detail, 0.75f)) + 2 * pad;
        float hoch = th + (in.detail == null ? 0 : td + 5 * s) + 2 * pad;
        hud.box((W - b) / 2, y - hoch, b, hoch, .05f, .07f, .1f, .8f);
        hud.drawText(in.titel, W / 2, y - pad, 1f, c.set(1f, 0.95f, 0.75f, 1f), 1);
        if (in.detail != null) hud.drawText(in.detail, W / 2, y - pad - th - 5 * s, 0.75f, c.set(0.55f, 1f, 0.6f, 1f), 1);
        float f = in.ueberfall.balken;
        if (f >= 0) {
            float bw = W * 0.26f, bh = H * 0.024f, x = (W - bw) / 2, yb = y + 8 * s;
            hud.box(x - 3, yb - 3, bw + 6, bh + 6, .05f, .07f, .1f, .8f);
            hud.box(x, yb, Math.max(2, bw * Math.min(1, f)), bh, 1f, 0.75f, 0.25f, 1f);
        }
    }
}
