package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;

/** Basis für kleine Handy-Apps: eigene Schaltflächen, Ziehen und Wischen, Zeichnen im Handy-Bildschirm. Keine Allokation pro Frame. */
public abstract class PhoneApp {
    protected static final Color WHITE = new Color(1, 1, 1, 1), GREEN = new Color(0.4f, 1f, 0.5f, 1),
            GOLD = new Color(1f, 0.85f, 0.25f, 1), GRAY = new Color(0.75f, 0.78f, 0.85f, 1), RED = new Color(1f, 0.45f, 0.4f, 1);

    protected GameWorld world;
    /** Schliesst das ganze Handy. */
    protected Runnable closePhone;
    private static final int MAX = 72;
    private final float[] bx = new float[MAX], by = new float[MAX], bw = new float[MAX], bh = new float[MAX];
    private final int[] bid = new int[MAX];
    /** Fläche in einer Liste: Sie löst erst beim Loslassen aus, damit ich die Liste ziehen kann. */
    private final boolean[] spaet = new boolean[MAX];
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

    /** Zurück-Knopf: true heisst, die App ging selber eine Seite zurück und bleibt offen. */
    public boolean back() { return false; }
    /** Das Handy geht zu oder ich wechsle die App. Laufendes anhalten. */
    public void onClose() { }
    /** Will die App fast den ganzen Bildschirm? */
    public boolean gross() { return false; }

    /** Zeichnet die App selber mit dem ShapeRenderer? Dann läuft beim Zeichnen kein Batch. */
    public boolean eigeneFormen() { return false; }

    // ---------- Drücken, Ziehen, Loslassen ----------
    private int ziehFinger = -1, wartet = -1;
    private float startY, letztY;
    private boolean zieht;
    /** Wie weit die Liste gerollt ist und wie weit sie darf, in Pixeln. */
    protected float rolle, rolleMax;

    /** Finger drückt. Schaltflächen bekommen ihn zuerst, alles andere geht an {@link #runter}. */
    public final void down(float x, float y, int finger) {
        for (int i = 0; i < nb; i++) {
            if (!(x >= bx[i] && x <= bx[i] + bw[i] && y >= by[i] && y <= by[i] + bh[i])) continue;
            if (!spaet[i]) { press(bid[i]); return; }
            wartet = bid[i]; ziehFinger = finger; startY = letztY = y; zieht = false;
            return;
        }
        if (child != null && child.tap(x, y)) return;
        ziehFinger = finger; startY = letztY = y; zieht = false; wartet = -1;
        runter(x, y, finger);
    }
    public final void drag(float x, float y, int finger) {
        gezogen(x, y, finger);
        if (finger != ziehFinger || rolleMax <= 0) return;
        if (!zieht && Math.abs(y - startY) > Gdx.graphics.getHeight() * 0.025f) { zieht = true; wartet = -1; letztY = y; }
        if (zieht) { rolle = Math.max(0, Math.min(rolleMax, rolle + y - letztY)); letztY = y; }
    }
    public final void up(float x, float y, int finger) {
        los(x, y, finger);
        if (finger != ziehFinger) return;
        ziehFinger = -1;
        int id = wartet; wartet = -1;
        if (id >= 0) press(id);
    }
    /** Rohe Berührungen neben den Schaltflächen, zum Beispiel für Wischgesten in den Spielen. */
    protected void runter(float x, float y, int finger) { }
    protected void gezogen(float x, float y, int finger) { }
    protected void los(float x, float y, int finger) { }

    /** Debug: Mitte der Schaltfläche id, damit Tests wirklich darauf tippen. */
    public final boolean debugOrt(int id, float[] xy) {
        for (int i = 0; i < nb; i++) if (bid[i] == id) { xy[0] = bx[i] + bw[i] / 2; xy[1] = by[i] + bh[i] / 2; return true; }
        return false;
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

    /** Kasten mit gebrochenen Ecken wie {@link Hud#box}, aber im laufenden Batch. So braucht eine Handyseite nur wenige Zeichenaufrufe. */
    public static void box(Hud hud, float x, float y, float w, float h, float r, float g, float b, float a) {
        if (w <= 0 || h <= 0) return;
        var batch = hud.batch;
        boolean war = batch.isDrawing();
        if (!war) batch.begin();
        var weiss = hud.pf.weiss();
        float c = Math.min(3 * hud.scale, Math.min(w, h) / 4);
        batch.setColor(r, g, b, a);
        batch.draw(weiss, x + c, y, w - 2 * c, h);
        batch.draw(weiss, x, y + c, c, h - 2 * c);
        batch.draw(weiss, x + w - c, y + c, c, h - 2 * c);
        batch.setColor(1, 1, 1, 1);
        if (!war) batch.end();
    }

    /** Zeichnet Text und verkleinert ihn, bis er in maxW passt. */
    protected static void fit(Hud hud, String s, float x, float topY, float maxW, float size, Color c, int align) {
        float sz = size;
        while (sz > 0.35f && hud.textWidth(s, sz) > maxW) sz -= 0.05f;
        hud.drawText(s, x, topY, sz, c, align);
    }

    /** Schaltflaeche mit zentriertem Text. */
    protected final void btn(Hud hud, float x, float y, float w, float h, String label, float size, float r, float g, float b, int id) {
        box(hud, x, y, w, h, r, g, b, 1f);
        fit(hud, label, x + w / 2, y + h / 2 + hud.textHeight(size) / 2, w - 8f, size, WHITE, 1);
        region(x, y, w, h, id);
    }

    /** Nur Tippflaeche (ohne Zeichnen). */
    protected final void region(float x, float y, float w, float h, int id) { flaeche(x, y, w, h, id, false); }
    /** Tippfläche in einer Liste, die ich auch ziehen kann. */
    protected final void listRegion(float x, float y, float w, float h, int id) { flaeche(x, y, w, h, id, true); }
    private void flaeche(float x, float y, float w, float h, int id, boolean spaeter) {
        if (nb >= bx.length || w <= 0 || h <= 0) return;
        spaet[nb] = spaeter;
        bx[nb] = x; by[nb] = y; bw[nb] = w; bh[nb] = h; bid[nb] = id; nb++;
    }
}
