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
    private static final String[][] TEXT = {
            {"LAUFEN", "ZIEHE MIT DEM LINKEN DAUMEN AUF DER LINKEN", "BILDSCHIRMSEITE: DER JOYSTICK BEWEGT DEINE FIGUR."},
            {"UMSCHAUEN", "ZIEHE MIT DEM RECHTEN DAUMEN ÜBER DEN FREIEN", "BILDSCHIRM, UM DIE KAMERA ZU DREHEN."},
            {"EINSTEIGEN", "GEHE ZU EINEM AUTO (AUCH FAHRENDEN) UND TIPPE", "DEN TÜR-KNOPF. NOCHMAL TIPPEN = AUSSTEIGEN."},
            {"FAHREN", "PFEILE LINKS LENKEN. RECHTS: GAS UND BREMSE,", "DIE SCHEIBE IST DIE HANDBREMSE. FAHR LOS!"},
            {"SCHIESSEN", "ZU FUSS: FEUER SCHIESST. AIM ZOOMT UND ZIELT GENAU,", "DIE PFEILE OBEN WECHSELN DIE WAFFE, TIPPEN LÄDT NEU."},
            {"KARTE", "TIPPE AUF DIE MINIKARTE. FILTER SHOPS, SYMBOL TIPPEN,", "DANN ROUTE: DER PFEIL ZEIGT DIR DEN WEG."},
            {"HANDY", "TIPPE AUF DAS HANDY LINKS. AUFTRÄGE: JOBS, TAXI, RENNEN,", "PIZZA-KURIER UND ÜBERFÄLLE MIT GPS. SPIELE: NEUN HANDYSPIELE. AUTO KAUFEN, CASINO."},
            {"GELD AUSGEBEN", "MIT GLÜCK FINDEST DU EINEN GELDKOFFER. KAUFE", "AUTOS, WAFFEN, TUNING. POLIZEI? VERSTECKEN!"}};
    private static final String[] COUNT = {"SCHRITT 1/8", "SCHRITT 2/8", "SCHRITT 3/8", "SCHRITT 4/8", "SCHRITT 5/8", "SCHRITT 6/8", "SCHRITT 7/8", "SCHRITT 8/8"};
    private static final int N = 8;

    private final GameScreen gs;
    private final Preferences prefs;
    private boolean active;
    /** Steht gerade eine Erklärung in der Mitte vom Bild? Dann warten Einladungen von Mitspielern. */
    public static boolean sichtbar;
    private int step;
    private float stepTime, acc;
    private boolean hintShop, hintWanted, hintPlane;
    private final Color gold = new Color(1f, 0.85f, 0.1f, 1);
    private final Color white = new Color(1, 1, 1, 1);
    private final Color grey = new Color(0.85f, 0.85f, 0.85f, 1);
    // Knöpfe des Panels (y-oben-Koordinaten wie HUD, berechnet pro Frame)
    private float nbx, nby, nbw, nbh, sbx, sby, sbw, sbh;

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
        hintPlane = prefs.getBoolean("hintPlane", false);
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
        if (gs.menu.isOpen() || hud.hideHud || w.player.dead) return;
        sichtbar = active;
        float dt = Math.min(0.05f, Gdx.graphics.getDeltaTime());
        if (!active) { hints(w); return; }
        stepTime += dt;
        var c = w.controls;
        // Schrittfortschritt
        boolean done = false;
        switch (step) {
            case 0: if (c.moveX * c.moveX + c.moveY * c.moveY > 0.09f) acc += dt; done = acc > 1.5f; break;
            case 1: acc += Math.abs(c.lookDX) + Math.abs(c.lookDY); done = acc > 500f; break;
            case 2: done = w.player.vehicle != null; break;
            case 3: { Vehicle v = w.player.vehicle; if (v != null && Math.abs(v.speed) > 6f) acc += dt; done = acc > 1.2f; break; }
            case 4: if (c.fire || c.aimPressed) acc += dt; done = acc > 0.4f; break;
            case 5: done = c.mapPressed && stepTime > 0.3f; break;
            case 6: done = w.paused && stepTime > 0.3f; break;
            default: break;
        }
        float W = hud.W(), H = hud.H(), s = hud.scale;
        // Panel
        String[] t = TEXT[Math.min(step, N - 1)];
        float lh = hud.textHeight(0.8f) * 1.6f;
        float pw = 0;
        for (int i = 0; i < t.length; i++) pw = Math.max(pw, hud.textWidth(t[i], i == 0 ? 1.1f : 0.8f));
        pw = Math.min(W * 0.96f, pw + 40 * s);
        float ph = lh * 5.2f + 52 * s;
        float px = (W - pw) / 2f, py = H * 0.40f; // unter den Meldungen (H*0.78)
        hud.begin();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        hud.shapes.begin(ShapeRenderer.ShapeType.Filled);
        hud.shapes.setColor(0, 0, 0, 0.72f); hud.shapes.rect(px, py, pw, ph);
        hud.shapes.setColor(gold); hud.shapes.rect(px, py + ph - 4 * s, pw, 4 * s);
        // Knöpfe
        sbw = Math.min(pw * 0.45f, 260 * s); sbh = 34 * s; sbx = px + 10 * s; sby = py + 8 * s;
        nbw = Math.min(pw * 0.40f, 190 * s); nbh = sbh; nbx = px + pw - nbw - 10 * s; nby = sby;
        hud.shapes.setColor(0.35f, 0.35f, 0.38f, 0.9f); hud.shapes.rect(sbx, sby, sbw, sbh);
        hud.shapes.setColor(0.2f, 0.6f, 0.25f, 0.95f); hud.shapes.rect(nbx, nby, nbw, nbh);
        hud.shapes.end();
        float y = py + ph - 10 * s;
        hud.drawText(COUNT[step], px + 10 * s, y, 0.6f, grey, 0);
        y -= lh * 0.9f;
        hud.drawText(t[0], W / 2, y, 1.1f, gold, 1);
        y -= lh * 1.45f;
        for (int i = 1; i < t.length; i++) { hud.drawText(t[i], W / 2, y, 0.8f, white, 1); y -= lh; }
        float tyb = sby + sbh / 2 + hud.textHeight(0.7f) / 2;
        hud.drawText("ÜBERSPRINGEN", sbx + sbw / 2, tyb, 0.7f, white, 1);
        hud.drawText(step == N - 1 ? "FERTIG" : "WEITER", nbx + nbw / 2, tyb, 0.7f, white, 1);
        drawTarget(w, hud, step, s, W, H);
        // Antippen (Weiter / Überspringen)
        if (Gdx.input.justTouched()) {
            for (int i = 0; i < 4; i++) {
                if (!Gdx.input.isTouched(i)) continue;
                float tx = Gdx.input.getX(i), ty = H - Gdx.input.getY(i);
                if (tx >= nbx && tx <= nbx + nbw && ty >= nby && ty <= nby + nbh) { done = true; break; }
                if (tx >= sbx && tx <= sbx + sbw && ty >= sby && ty <= sby + sbh) { finish(); return; }
            }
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
            case 4: b = tc.get("fire"); tx = 0; ty = 0; r = 0; break;
            case 5: tx = tc.mapHitX + tc.mapHitS / 2; ty = tc.mapHitY + tc.mapHitS / 2; r = tc.mapHitS * 0.6f; break;
            case 6: b = tc.get("phone"); tx = 0; ty = 0; r = 0; break;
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
        if (!hintWanted && w.wantedLevel > 0) {
            hintWanted = true; flag("hintWanted");
            w.toast("Lass dich nicht erwischen! Versteck dich oder fahr in ein Spritzwerk.", 5f, new Color(1f, 0.6f, 0.5f, 1));
        }
        if (!hintPlane && w.player.vehicle instanceof ch.blockcity.aircraft.Airplane) {
            hintPlane = true; flag("hintPlane");
            w.toast("GAS+ halten, dann Joystick nach unten ziehen zum Abheben.", 5f);
        }
    }
}
