package ch.blockcity.spass;

import ch.blockcity.systems.GameSystem;
import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.ObjectFloatMap;

/**
 * Schwung: Wer knapp vorbeifährt, driftet oder fliegt, baut eine Serie auf. Bleibt es ein paar Sekunden ruhig, gibt es dafür ein kleines Taschengeld.
 * Ein Unfall löscht die Serie. Pro Minute gibt es höchstens {@value #DECKEL} Franken, reich wird damit niemand.
 */
public final class Schwung implements GameSystem, Hud.Overlay {
    static final int DECKEL = 300; private static final float RUHE = 5.5f;
    private static final Color[] FARBE = {new Color(.55f, .9f, 1, 1), new Color(.5f, 1, .6f, 1), new Color(1, .85f, .3f, 1), new Color(1, .55f, .2f, 1), new Color(1, .35f, .6f, 1)};
    private static final boolean DEBUG = System.getenv("BLOCKCITY_SCENARIO") != null;
    private final GameWorld w; private final ObjectFloatMap<Vehicle> gesehen = new ObjectFloatMap<>(); private float zeit, rest, punkte, plopp, luft, leben = 1, topf = DECKEL; private int serie; private String text = ""; public int rekord; private float ende; private String schluss = "";

    public Schwung(GameWorld w) { this.w = w; }
    public static Schwung get(GameWorld w) { return w.system(Schwung.class); }
    public int serie() { return serie; }

    /** Etwas ist gelungen. */
    public static void plus(GameWorld w, String was, float wert) { Schwung s = w.system(Schwung.class); if (s != null) s.dazu(was, wert); }
    private void dazu(String was, float wert) { serie++; punkte += wert; if (DEBUG) System.out.println("[SCHWUNG] x" + serie + " " + was); rest = RUHE; plopp = 1; text = was; ende = 0; AudioSystem.play("pickup", .35f, Math.min(1.9f, .9f + serie * .09f)); }
    private void aus(boolean unfall) {
        if (serie == 0) return; if (DEBUG) System.out.println("[SCHWUNG] Ende " + serie + (unfall ? " Unfall" : "") + " Punkte " + punkte + " Topf " + topf); int geld = unfall || serie < 2 ? 0 : Math.round(Math.min(Math.min(250, topf), punkte * Math.min(serie, 6))); rekord = Math.max(rekord, serie); schluss = unfall ? "SERIE WEG" : geld > 0 ? "SERIE " + serie + "  +CHF " + geld : ""; ende = schluss.isEmpty() ? 0 : 1.8f; if (geld > 0) { topf -= geld; w.addMoney(geld, null); AudioSystem.play(w, "cash", .5f); } serie = 0; punkte = 0;
    }

    @Override public void update(GameWorld welt, float dt) {
        zeit += dt; topf = Math.min(DECKEL, topf + dt * DECKEL / 60f); plopp = Math.max(0, plopp - dt * 4); ende = Math.max(0, ende - dt);
        if (!(w.player.vehicle instanceof Car c) || w.player.dead || c.exploded || w.city.fremd != null || c.isAircraft()) { luft = 0; leben = 1; aus(w.player.dead); return; }
        float l = c.health / Math.max(1, c.maxHealth); if (leben - l > .035f && leben <= 1.01f) aus(true); leben = l;
        if (c.stAir) luft += dt; else { if (luft > .8f) dazu("LUFT", luft * 14); luft = 0; }
        float v = Math.abs(c.speed); if (v > 14 && !c.stAir) knapp(c);
        if (serie > 0 && (rest -= dt) <= 0) aus(false);
    }
    private void knapp(Car c) {
        float fx = c.forwardX(), fz = c.forwardZ();
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle o = w.vehicles.get(i); if (o == c || o.removed || o.dead || o.display || !(o instanceof Car a)) continue; float dx = o.pos.x - c.pos.x, dz = o.pos.z - c.pos.z; if (dx * dx + dz * dz > 64 || Math.abs(o.pos.y - c.pos.y) > 2) continue;
            float vor = dx * fx + dz * fz, quer = Math.abs(dx * fz - dz * fx), gleich = a.forwardX() * fx + a.forwardZ() * fz; if (Math.abs(gleich) < .7f) continue; float spalt = quer - (c.width + a.width) / 2, rel = c.speed - a.speed * gleich;
            if (Math.abs(vor) > 1.6f || spalt < 0 || spalt > 1.25f || rel < 11 || Math.abs(a.speed) < 1.5f || zeit - gesehen.get(o, -99) < 6) continue;
            gesehen.put(o, zeit); if (gesehen.size > 60) { gesehen.clear(); gesehen.put(o, zeit); } boolean entgegen = gleich < 0; dazu(entgegen ? "GEGENVERKEHR" : "KNAPP", entgegen ? 13 : 9);
        }
    }

    @Override public void draw(GameWorld welt, Hud hud) {
        if (hud.hideHud || w.paused || hud.showBigMap || ch.blockcity.economy.MenuUi.isOpen()) return; float W = hud.W(), H = hud.H(), s = hud.scale, x = W * .27f; // links vom Auto, da steht sonst nichts
        if (serie > 0) {
            Color f = FARBE[Math.min(FARBE.length - 1, (serie - 1) / 2)]; float g = 1.7f + plopp * .7f, y = H * .62f; hud.batch.begin(); if (serie > 1) hud.drawText("x" + serie, x, y + plopp * 8 * s, g, f, 1); hud.drawText(text, x, y - hud.textHeight(1.7f) * 1.5f, .85f, Color.WHITE, 1); hud.batch.end();
            float b = 90 * s; ch.blockcity.activities.PhoneApp.box(hud, x - b / 2, y - hud.textHeight(1.7f) * 2.35f, b * MathUtils.clamp(rest / RUHE, 0, 1), 3 * s, f.r, f.g, f.b, .9f);
        } else if (ende > 0) hud.drawText(schluss, x, H * .6f + (1.8f - ende) * 14 * s, 1.1f, schluss.startsWith("SERIE W") ? new Color(1, .45f, .4f, Math.min(1, ende)) : new Color(.5f, 1, .6f, Math.min(1, ende)), 1);
    }
}
