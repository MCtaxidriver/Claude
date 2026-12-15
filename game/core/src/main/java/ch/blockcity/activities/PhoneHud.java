package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.GameScreen;
import ch.blockcity.aircraft.Helicopter;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Player;
import ch.blockcity.input.TouchControls;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Handy-Overlay: Knopf "HANDY", Tastatur mit Cheat-Codes, Notizen, Statistik. Zeichnet auch Ereignis-Anzeigen. */
public class PhoneHud implements Hud.Overlay {
    private static final int HOME = 0, KEYPAD = 1, NOTES = 2, STATS = 3;
    private static final int B_CLEAR = 10, B_CALL = 11, B_BACK = 12, B_CLOSE = 13, B_KEYPAD = 20, B_NOTES = 21, B_STATS = 22;
    private static final String[] NOTES_TXT = {
            "1337  GELD +10'000 CHF",
            "4711  ALLE WAFFEN + MUNITION",
            "0800  FAHNDUNG LÖSCHEN",
            "8888  SUPERCAR",
            "7007  HELIKOPTER",
            "5150  WESTE + VOLLE GESUNDHEIT",
            "1969  MONDGRAVITATION AN/AUS",
            "2400  UHRZEIT +6 STUNDEN",
    };
    private static final Color WHITE = new Color(1, 1, 1, 1), GREEN = new Color(0.4f, 1f, 0.5f, 1),
            GOLD = new Color(1f, 0.85f, 0.25f, 1), GRAY = new Color(0.75f, 0.78f, 0.85f, 1),
            RED = new Color(1f, 0.45f, 0.4f, 1);

    private final TouchControls touch;
    private final Activities act;
    private boolean open, wasHeld;
    private int screen = HOME;
    private final StringBuilder input = new StringBuilder(8);
    private String msg = "";
    private float msgTime;
    private final StringBuilder sb = new StringBuilder(48);
    private final float[] bx = new float[24], by = new float[24], bw = new float[24], bh = new float[24];
    private final int[] bid = new int[24];
    private int nb;
    private float px, py, pw, ph;
    private GameWorld world;
    private final TouchControls.MenuTouchHandler handler = this::onTouch;

    private PhoneHud(TouchControls t, Activities a) { touch = t; act = a; }

    public static void install(GameScreen s) {
        Activities a = Activities.get(s.world);
        if (a == null) return;
        a.hud = s.hud;
        TouchControls.TouchButton b = s.touch.addButton("phone", "HANDY", -0.46f, 0.93f, 0.055f, TouchControls.ALWAYS);
        PhoneHud h = new PhoneHud(s.touch, a);
        h.world = s.world;
        s.hud.overlays.add(h);
        last = h;
        String dbg = System.getenv("BLOCKCITY_PHONE"); // nur Desktop-Debug: Handy-Seite oeffnen (0-3)
        if (dbg != null) { try { h.setOpen(true); h.screen = Integer.parseInt(dbg); } catch (RuntimeException ignored) { } }
    }

    static PhoneHud last;
    /** Debug: Code eintippen und anrufen. */
    public static void debugCode(String code) {
        if (last == null) return;
        last.input.setLength(0); last.input.append(code); last.call();
    }

    private void setOpen(boolean o) {
        open = o;
        world.paused = o;
        if (o) { screen = HOME; input.setLength(0); msg = ""; touch.menuHandler = handler; }
        else if (touch.menuHandler == handler) touch.menuHandler = null;
    }

    private void add(float x, float y, float w, float h, int id) {
        if (nb >= bx.length) return;
        bx[nb] = x; by[nb] = y; bw[nb] = w; bh[nb] = h; bid[nb] = id; nb++;
    }

    private boolean onTouch(float x, float y) {
        if (!open) return false;
        for (int i = 0; i < nb; i++) {
            if (x >= bx[i] && x <= bx[i] + bw[i] && y >= by[i] && y <= by[i] + bh[i]) { press(bid[i]); return true; }
        }
        if (x < px || x > px + pw || y < py || y > py + ph) setOpen(false);
        return true;
    }

    private void press(int id) {
        if (id <= 9) { if (input.length() < 8) input.append((char) ('0' + id)); return; }
        switch (id) {
            case B_CLEAR: if (input.length() > 0) input.setLength(input.length() - 1); break;
            case B_CALL: call(); break;
            case B_BACK: screen = HOME; break;
            case B_CLOSE: setOpen(false); break;
            case B_KEYPAD: screen = KEYPAD; break;
            case B_NOTES: screen = NOTES; break;
            case B_STATS: screen = STATS; break;
            default: break;
        }
    }

    private void say(String s, float t) { msg = s; msgTime = t; }

    private void call() {
        GameWorld w = world;
        Player p = w.player;
        String code = input.toString();
        input.setLength(0);
        WeaponSystem ws = WeaponSystem.get(w);
        switch (code) {
            case "1337": w.addMoney(10000, "Cheat"); say("10'000 CHF überwiesen", 2.5f); break;
            case "4711":
                if (ws != null) for (int i = Weapon.BAT; i < WeaponSystem.N; i++) ws.giveWeapon(i, 150);
                say("Alle Waffen geliefert", 2.5f); break;
            case "0800": WantedSystem.clear(w); say("Fahndung gelöscht", 2.5f); break;
            case "8888": spawnCar(w, "supercar"); say("Supercar bestellt", 2.5f); break;
            case "7007": spawnHeli(w); say("Helikopter bestellt", 2.5f); break;
            case "5150": p.armor = 100f; p.health = p.maxHealth; say("Weste + volle Gesundheit", 2.5f); break;
            case "1969": act.moon = !act.moon; say(act.moon ? "Mondgravitation AN" : "Mondgravitation AUS", 2.5f); break;
            case "2400": w.dayTime = (w.dayTime + 6f) % 24f; say("Uhrzeit +6 Stunden", 2.5f); break;
            default: say("Kein Anschluss unter dieser Nummer", 2.5f); return;
        }
        setOpen(false);
        w.toast("Handy: " + msg, 3f, GREEN);
    }

    private void spawnCar(GameWorld w, String id) {
        Player p = w.player;
        float ang = p.yaw + MathUtils.HALF_PI * (p.vehicle != null ? 1f : 0f);
        float x = p.pos.x + MathUtils.sin(ang) * 7f, z = p.pos.z + MathUtils.cos(ang) * 7f;
        VehicleFactory.create(w, id, x, z, p.yaw);
    }

    private void spawnHeli(GameWorld w) {
        Player p = w.player;
        float ang = p.yaw + MathUtils.HALF_PI;
        float x = p.pos.x + MathUtils.sin(ang) * 10f, z = p.pos.z + MathUtils.cos(ang) * 10f;
        Helicopter.create(w, false, x, w.groundHeight(x, z, p.pos.y + 1f), z, p.yaw);
    }

    @Override
    public void draw(GameWorld w, Hud hud) {
        world = w;
        TouchControls.TouchButton b = touch.get("phone");
        boolean held = b != null && b.held;
        boolean toggle = held && !wasHeld;
        wasHeld = held;
        if (Gdx.input != null && Gdx.input.isKeyJustPressed(Input.Keys.K)) toggle = true;
        if (toggle && !w.player.dead && (open || !w.paused)) setOpen(!open);
        if (b != null) b.visible = !open && !hud.hideHud;
        if (!open) {
            act.events.drawHud(w, hud);
            return;
        }
        if (w.controls.menuPressed) setOpen(false);
        handleKeys();
        drawPhone(hud);
    }

    private void handleKeys() {
        if (Gdx.input == null) return;
        for (int i = 0; i < 10; i++) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_0 + i) && screen == KEYPAD && input.length() < 8) input.append((char) ('0' + i));
        }
        if (screen == KEYPAD && Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) call();
        if (screen == KEYPAD && Gdx.input.isKeyJustPressed(Input.Keys.BACKSPACE) && input.length() > 0) input.setLength(input.length() - 1);
    }

    private void drawPhone(Hud hud) {
        float W = hud.W(), H = hud.H(), s = hud.scale;
        ph = H * 0.94f; pw = Math.min(W * 0.9f, ph * 0.62f);
        px = (W - pw) / 2; py = (H - ph) / 2;
        nb = 0;
        hud.box(0, 0, W, H, 0f, 0f, 0f, 0.6f);
        hud.box(px, py, pw, ph, 0.05f, 0.06f, 0.08f, 0.98f);
        float m = 10f * s;
        float sx = px + m, sy = py + m * 2.2f, sw = pw - 2 * m, sh = ph - m * 4.2f;
        hud.box(sx, sy, sw, sh, 0.12f, 0.15f, 0.2f, 1f);
        // Kopfzeile
        float top = sy + sh;
        hud.drawText("HANDY", sx + m, top - m * 0.8f, 1f, GRAY, 0);
        float cr = 22f * s;
        hud.box(sx + sw - cr * 2 - m * 0.5f, top - cr * 2 - m * 0.4f, cr * 2, cr * 2, 0.7f, 0.2f, 0.2f, 1f);
        hud.drawText("X", sx + sw - cr - m * 0.5f, top - cr + hud.textHeight(1.3f) * 0.5f - m * 0.4f, 1.3f, WHITE, 1);
        add(sx + sw - cr * 2 - m * 0.5f, top - cr * 2 - m * 0.4f, cr * 2, cr * 2, B_CLOSE);
        float contentTop = top - cr * 2 - m * 1.2f;
        if (screen == HOME) drawHome(hud, sx, sy, sw, contentTop - sy, m);
        else {
            // Zurück
            float bk = 34f * s;
            hud.box(sx + m, sy + m * 0.5f, bk * 2.4f, bk, 0.25f, 0.3f, 0.4f, 1f);
            hud.drawText("ZURÜCK", sx + m + bk * 1.2f, sy + m * 0.5f + bk * 0.5f + hud.textHeight(0.9f) * 0.5f, 0.9f, WHITE, 1);
            add(sx + m, sy + m * 0.5f, bk * 2.4f, bk, B_BACK);
            float cy = sy + bk + m * 1.5f;
            if (screen == KEYPAD) drawKeypad(hud, sx, cy, sw, contentTop - cy, m);
            else if (screen == NOTES) drawNotes(hud, sx, cy, sw, contentTop - cy, m);
            else drawStats(hud, sx, cy, sw, contentTop - cy, m);
        }
        if (msgTime > 0 && screen == KEYPAD) { msgTime -= Gdx.graphics.getDeltaTime(); }
    }

    private void drawHome(Hud hud, float x, float y, float w, float h, float m) {
        String[] names = {"TASTATUR", "NOTIZEN", "STATISTIK"};
        int[] ids = {B_KEYPAD, B_NOTES, B_STATS};
        float cw = (w - m * 4) / 3f, ch = cw * 1.1f;
        for (int i = 0; i < 3; i++) {
            float cx = x + m + i * (cw + m), cy = y + h - ch - m;
            hud.box(cx, cy, cw, ch, 0.2f + i * 0.08f, 0.35f, 0.55f - i * 0.1f, 1f);
            hud.drawText(names[i], cx + cw / 2, cy + ch / 2 + hud.textHeight(0.7f) / 2, 0.7f, WHITE, 1);
            add(cx, cy, cw, ch, ids[i]);
        }
        hud.drawText("TIPP: NOTIZEN ANSEHEN", x + w / 2, y + h - ch - m * 3, 0.8f, GRAY, 1);
    }

    private void drawKeypad(Hud hud, float x, float y, float w, float h, float m) {
        float dispH = h * 0.12f;
        hud.box(x + m, y + h - dispH - m * 0.3f, w - 2 * m, dispH, 0.02f, 0.03f, 0.05f, 1f);
        String shown = input.length() == 0 ? "NUMMER EINGEBEN" : input.toString();
        hud.drawText(shown, x + w / 2, y + h - dispH * 0.5f - m * 0.3f + hud.textHeight(1.4f) * 0.5f, input.length() == 0 ? 0.8f : 1.4f,
                input.length() == 0 ? GRAY : GREEN, 1);
        if (msgTime > 0) hud.drawText(msg, x + w / 2, y + h - dispH - m * 1.0f, 0.75f, RED, 1);
        float gridTop = y + h - dispH - m * 2.2f;
        float gh = gridTop - y;
        float kw = (w - m * 4) / 3f, kh = (gh - m * 4) / 4f;
        int[][] layout = {{1, 2, 3}, {4, 5, 6}, {7, 8, 9}, {B_CLEAR, 0, B_CALL}};
        for (int r = 0; r < 4; r++) for (int c = 0; c < 3; c++) {
            int id = layout[r][c];
            float kx = x + m + c * (kw + m), ky = gridTop - (r + 1) * kh - r * m;
            if (id == B_CALL) hud.box(kx, ky, kw, kh, 0.15f, 0.6f, 0.25f, 1f);
            else if (id == B_CLEAR) hud.box(kx, ky, kw, kh, 0.6f, 0.2f, 0.2f, 1f);
            else hud.box(kx, ky, kw, kh, 0.25f, 0.3f, 0.4f, 1f);
            String t = id == B_CALL ? "RUFEN" : id == B_CLEAR ? "<" : String.valueOf(id);
            float sz = id >= 10 ? 0.9f : 1.6f;
            hud.drawText(t, kx + kw / 2, ky + kh / 2 + hud.textHeight(sz) / 2, sz, WHITE, 1);
            add(kx, ky, kw, kh, id);
        }
    }

    private void drawNotes(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText("NOTIZEN: KURZWAHL", x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        hud.drawText("NUMMER AUF DEM TASTATUR WÄHLEN", x + m, y + h - m * 0.5f - hud.textHeight(0.9f) * 1.4f, 0.6f, GRAY, 0);
        float ly = y + h - m * 0.5f - hud.textHeight(0.9f) * 3.4f;
        float step = hud.textHeight(0.8f) * 1.9f;
        for (int i = 0; i < NOTES_TXT.length; i++) {
            hud.drawText(NOTES_TXT[i], x + m, ly - i * step, 0.8f, WHITE, 0);
        }
    }

    private void drawStats(Hud hud, float x, float y, float w, float h, float m) {
        float ly = y + h - m * 0.5f, step = hud.textHeight(0.9f) * 2f;
        line(hud, x + m, ly, "GARTENZWERGE", act.collectibles.collected, Collectibles.COUNT);
        line(hud, x + m, ly - step, "STUNTSPRÜNGE", act.stunts.stuntsDone, -1);
        line(hud, x + m, ly - step * 2, "RESPEKT", act.respect, -1);
        line(hud, x + m, ly - step * 3, "RAMPEN AUF DER KARTE", act.stunts.count, -1);
    }

    private void line(Hud hud, float x, float y, String label, int v, int of) {
        sb.setLength(0);
        sb.append(label).append(": ").append(v);
        if (of > 0) sb.append(" / ").append(of);
        hud.drawText(sb.toString(), x, y, 0.9f, WHITE, 0);
    }
}
