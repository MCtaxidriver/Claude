package ch.blockcity.ui;

import ch.blockcity.GameScreen;
import ch.blockcity.GameWorld;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.input.TouchControls;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;

/**
 * Einmaliges Einsteiger-Tutorial (Overlay) mit Pfeilen auf die echten Touch-Knöpfe, plus einmalige Hinweise (Laden, Fahndung, Flugzeug).
 * Zustand in Preferences "blockcity-settings" (tutDone, hintShop, hintWanted, hintPlane). Keine Allokation pro Frame.
 */
public class Tutorial implements Hud.Overlay {
    private static final String[] TEXT = {"LINKS ZIEHEN: LAUFEN", "RECHTS WISCHEN: UMSCHAUEN", "GEH ZUM WAGEN UND TIPPE DIE TÜR AN", "RECHTS GAS, LINKS LENKEN"};
    private static final int N = TEXT.length;

    private final GameScreen gs;
    private final Preferences prefs;
    private boolean active;
    /** Steht gerade eine Erklärung in der Mitte vom Bild? Dann warten Einladungen von Mitspielern. */
    public static boolean sichtbar;
    private int step;
    private float stepTime, acc;
    private boolean hintShop, hintWanted, hintPlane, hintWaffe;
    private final Color gold = new Color(1f, 0.85f, 0.1f, 1);
    private final Color white = new Color(1, 1, 1, 1);
    private final Color grey = new Color(0.85f, 0.85f, 0.85f, 1);

    public static void install(GameScreen s) {
        if (System.getenv("BLOCKCITY_SCENARIO") != null || System.getenv("BLOCKCITY_AUTOPILOT") != null) {
            if (System.getenv("BLOCKCITY_TUTORIAL") == null) return;
        }
        s.hud.overlays.add(new Tutorial(s));
    }

    private Tutorial(GameScreen s) {
        gs = s;
        prefs = Gdx.app.getPreferences("blockcity-settings");
        active = !prefs.getBoolean("tutDone", false) || System.getenv("BLOCKCITY_TUTORIAL") != null;
        try { step = Math.max(0, Math.min(N - 1, Integer.parseInt(System.getenv("BLOCKCITY_TUTSTEP")))); } catch (RuntimeException ignored) { } // Debug
        hintShop = prefs.getBoolean("hintShop", false);
        hintWanted = prefs.getBoolean("hintWanted", false);
        hintPlane = prefs.getBoolean("hintPlane", false); hintWaffe = prefs.getBoolean("hintWaffe", false);
    }

    private void finish() {
        active = false;
        prefs.putBoolean("tutDone", true);
        prefs.flush();
    }

    private void next() {
        step++;
        stepTime = 0; acc = 0;
        if (step >= N) finish();
    }

    private void flag(String k) { prefs.putBoolean(k, true); prefs.flush(); }

    @Override
    public void draw(GameWorld w, Hud hud) {
        sichtbar = false;
        if (gs.menu.isOpen() || hud.hideHud || w.player.dead || w.paused || gs.wer.offen()) return;
        sichtbar = active;
        float dt = Math.min(0.05f, Gdx.graphics.getDeltaTime());
        if (!active) { hints(w); return; }
        stepTime += dt;
        var c = w.controls;
        // Schrittfortschritt. Wer schon im Auto sitzt, braucht keine Laufhilfe mehr
        if (w.player.vehicle != null && step < 3) { step = 3; stepTime = 0; acc = 0; }
        boolean done = false;
        switch (step) {
            case 0: if (c.moveX * c.moveX + c.moveY * c.moveY > 0.09f) acc += dt; done = acc > 1.2f; break;
            case 1: acc += Math.abs(c.lookDX) + Math.abs(c.lookDY); done = acc > 260f || stepTime > 9; break;
            case 2: { Vehicle v = w.nearestVehicle(w.player.pos, 6); if (v == null) return; break; } // erst neben einem Auto
            default: { Vehicle v = w.player.vehicle; if (v == null) return; if (Math.abs(v.speed) > 7f) acc += dt; done = acc > 1.5f; }
        }
        float W = hud.W(), H = hud.H(), s = hud.scale, g = 1f, tw = hud.textWidth(TEXT[step], g), th = hud.textHeight(g), pw = tw + 56 * s, ph = th * 2.3f, px = (W - pw) / 2, py = H * (ch.blockcity.story.StorySystem.get(w).redet() ? .235f : .07f);
        hud.begin();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        hud.shapes.begin(ShapeRenderer.ShapeType.Filled);
        hud.shapes.setColor(0, 0, 0, 0.62f); hud.shapes.rect(px, py, pw, ph);
        hud.shapes.setColor(gold); hud.shapes.rect(px, py, pw, 3 * s);
        hud.shapes.end();
        hud.drawText(TEXT[step], px + 14 * s + tw / 2, py + ph / 2 + th / 2 + s, g, white, 1);
        hud.drawText("X", px + pw - 18 * s, py + ph / 2 + th / 2 + s, g, grey, 1);
        drawTarget(w, hud, step, s, W, H);
        if (Gdx.input.justTouched()) for (int i = 0; i < 4; i++) {
            if (!Gdx.input.isTouched(i)) continue; float tx = Gdx.input.getX(i), ty = H - Gdx.input.getY(i);
            if (tx >= px + pw - 40 * s && tx <= px + pw + 10 * s && ty >= py && ty <= py + ph + 10 * s) { finish(); return; }
        }
        if (done && stepTime > 0.4f) next();
    }

    private void drawTarget(GameWorld w, Hud hud, int st, float s, float W, float H) {
        float tx, ty, r;
        TouchControls tc = gs.touch;
        TouchControls.TouchButton b = null;
        switch (st) {
            case 0: tx = 0.2f * H; ty = 0.3f * H; r = tc.joyRadius > 0 ? tc.joyRadius : 0.14f * H; break;
            case 3: b = tc.get(tc.driveMode ? "gas" : "action"); tx = 0; ty = 0; r = 0; break;
            case 1: tx = W * 0.68f; ty = H * 0.4f; r = 0.12f * H; break;
            case 2: b = tc.get("action"); tx = 0; ty = 0; r = 0; break;
            default: return;
        }
        if (b != null) { tx = b.x; ty = b.y; r = b.radius * 1.15f; }
        float pulse = 0.5f + 0.5f * MathUtils.sin(stepTime * 6f);
        hud.shapes.begin(ShapeRenderer.ShapeType.Line);
        hud.shapes.setColor(1f, 0.85f, 0.1f, 0.5f + 0.5f * pulse);
        hud.shapes.circle(tx, ty, r + 3 * s * pulse, 32);
        hud.shapes.circle(tx, ty, r + 6 * s * pulse, 32);
        hud.shapes.end();
        // Pfeil von der Bildschirmmitte aus auf das Ziel
        float dx = W / 2 - tx, dy = H / 2 - ty;
        float dl = (float) Math.sqrt(dx * dx + dy * dy);
        if (dl < 1f) return;
        dx /= dl; dy /= dl;
        if (b != null && ty > H * 0.7f) { dx = 0f; dy = -1f; } // obere Knopfreihe: Pfeil von unten, nie ueber Nachbarknoepfe
        float tip = r + 8 * s + 8 * s * pulse, len = 46 * s, wd = 18 * s;
        float ax = tx + dx * tip, ay = ty + dy * tip;
        float bx = ax + dx * len, by = ay + dy * len;
        hud.shapes.begin(ShapeRenderer.ShapeType.Filled);
        hud.shapes.setColor(1f, 0.85f, 0.1f, 0.95f);
        hud.shapes.triangle(ax, ay, ax + dx * len * 0.55f - dy * wd, ay + dy * len * 0.55f + dx * wd,
                ax + dx * len * 0.55f + dy * wd, ay + dy * len * 0.55f - dx * wd);
        hud.shapes.rectLine(ax + dx * len * 0.5f, ay + dy * len * 0.5f, bx, by, 8 * s);
        hud.shapes.end();
    }

    private void hints(GameWorld w) {
        if (!hintShop) {
            EconomySystem e = EconomySystem.get(w);
            if (e != null && e.hint != null && w.player.vehicle == null) {
                hintShop = true; flag("hintShop");
                w.toast("Tipp: Jedes Haus hat eine Tür. Geh hin und tippe ÖFFNEN.", 4.5f);
            }
        }
        if (!hintWanted && w.wantedLevel > 0 && !ch.blockcity.story.Einstieg.laeuft(w)) {
            hintWanted = true; flag("hintWanted");
            w.toast("Lass dich nicht erwischen! Versteck dich oder fahr in ein Spritzwerk.", 5f, new Color(1f, 0.6f, 0.5f, 1));
        }
        if (!hintWaffe && w.player.vehicle == null) { var ws = ch.blockcity.combat.WeaponSystem.get(w); if (ws != null && ws.weapon().kind != ch.blockcity.combat.Weapon.MELEE) { hintWaffe = true; flag("hintWaffe"); w.toast("Fadenkreuz zielt, roter Knopf schiesst. Pfeile oben wechseln die Waffe.", 5f); } }
        if (!hintPlane && w.player.vehicle instanceof ch.blockcity.aircraft.Airplane) {
            hintPlane = true; flag("hintPlane");
            w.toast("GAS+ halten, dann Joystick nach unten ziehen zum Abheben.", 5f);
        }
    }
}
