package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;

/** Basis fuer kleine Handy-Apps: eigene Schaltflaechen, Zeichnen im Handy-Bildschirm. Keine Allokation pro Frame. */
public abstract class PhoneApp {
    protected static final Color WHITE = new Color(1, 1, 1, 1), GREEN = new Color(0.4f, 1f, 0.5f, 1),
            GOLD = new Color(1f, 0.85f, 0.25f, 1), GRAY = new Color(0.75f, 0.78f, 0.85f, 1), RED = new Color(1f, 0.45f, 0.4f, 1);

    protected GameWorld world;
    /** Schliesst das ganze Handy. */
    protected Runnable closePhone;
    private final float[] bx = new float[24], by = new float[24], bw = new float[24], bh = new float[24];
    private final int[] bid = new int[24];
    private int nb;
    protected String msg = "";
    protected float msgTime;
    protected final StringBuilder sb = new StringBuilder(64);

    public abstract String title();
    protected abstract void draw(Hud hud, float x, float y, float w, float h, float m);
    protected abstract void press(int id);
    /** Beim Oeffnen der App. */
    public void onOpen() { msgTime = 0; }

    public final void render(GameWorld w, Hud hud, float x, float y, float wd, float h, float m) {
        world = w; nb = 0;
        draw(hud, x, y, wd, h, m);
        if (msgTime > 0) {
            msgTime -= Gdx.graphics.getDeltaTime();
            hud.drawText(msg, x + wd / 2, y + m * 0.2f + hud.textHeight(0.7f), 0.7f, GREEN, 1);
        }
    }

    /** Eingebettete App (z.B. Katalog in der App AUTOS): bekommt Taps zuerst. */
    protected PhoneApp child;

    public final boolean tap(float x, float y) {
        for (int i = 0; i < nb; i++)
            if (x >= bx[i] && x <= bx[i] + bw[i] && y >= by[i] && y <= by[i] + bh[i]) { press(bid[i]); return true; }
        if (child != null && child.tap(x, y)) return true;
        return false;
    }

    protected final void routeZumLaden(ch.blockcity.city.CityMap.PointOfInterest ziel) {
        if (ziel == null) { say("Kein Laden auf dieser Inselkarte.", 2f); return; }
        var gps = ch.blockcity.nav.Navigator.get(world);
        gps.setWaypoint(ziel.pos.x, ziel.pos.z, ziel.name);
        gps.refresh(world);
        closePhone.run();
        world.toast("Ziel " + ziel.name, 2f);
    }

    protected final void say(String s, float t) { msg = s; msgTime = t; }

    /** Zeichnet Text und verkleinert ihn, bis er in maxW passt. */
    protected static void fit(Hud hud, String s, float x, float topY, float maxW, float size, Color c, int align) {
        float sz = size;
        while (sz > 0.35f && hud.textWidth(s, sz) > maxW) sz -= 0.05f;
        hud.drawText(s, x, topY, sz, c, align);
    }

    /** Schaltflaeche mit zentriertem Text. */
    protected final void btn(Hud hud, float x, float y, float w, float h, String label, float size, float r, float g, float b, int id) {
        hud.box(x, y, w, h, r, g, b, 1f);
        fit(hud, label, x + w / 2, y + h / 2 + hud.textHeight(size) / 2, w - 8f, size, WHITE, 1);
        region(x, y, w, h, id);
    }

    /** Nur Tippflaeche (ohne Zeichnen). */
    protected final void region(float x, float y, float w, float h, int id) {
        if (nb >= bx.length) return;
        bx[nb] = x; by[nb] = y; bw[nb] = w; bh[nb] = h; bid[nb] = id; nb++;
    }
}
