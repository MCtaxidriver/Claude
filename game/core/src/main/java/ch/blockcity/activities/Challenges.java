package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.minigames.Minigames;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Tagesaufgaben: 3 kleine Ziele gleichzeitig, Geldbelohnung, danach nach 10 s ein neues Ziel. Gespeichert in Preferences "blockcity-tasks". */
public class Challenges implements GameSystem, GameListener, Hud.Overlay {
    public static final String PREFS = "blockcity-tasks";
    public static final int SLOTS = 3;
    // Zähler per Hook (Challenges.bump)
    public static final int PIZZA = 0, RACEWIN = 1, WAVE = 2, TAXI = 3, RANGEHIT = 4, TUNING = 5, SHAKE = 6, KM = 7, KILLS = 8, EARN = 9, FOOT = 10,
            DACH = 11, TRESOR = 12, VERSTECK = 13, BEFREIT = 14, NB = 15;
    // Zähler direkt aus anderen Systemen (nicht gespeichert)
    private static final int V_BASKET = 20, V_STRIKE = 21, V_SOLD = 22, V_STUNT = 23, V_GNOME = 24;

    private static final String[] TXT = {
            "Liefere 3 Pizzas", "Hol Gold im Strassenrennen", "Wirf 8 Körbe beim Basketball", "Wirf einen Strike",
            "Überlebe 3 Zombie-Wellen", "Verkaufe ein Auto in der Autoverwertung", "Fahre 2 Taxi-Kunden", "Triff 15 Scheiben im Schiessstand",
            "Schüttle die Polizei ab (2 Sterne)", "Kaufe etwas im Tuning", "Fahre 5 km", "Mach einen Stunt-Sprung",
            "Schalte 5 Gangster aus", "Verdiene CHF 1500", "Laufe 1 km zu Fuss", "Finde einen Geldkoffer",
            "Fahre mit dem Lift aufs Dach", "Knacke einen Wandtresor", "Räume ein Bandenversteck", "Befreie einen Häftling aus dem Polizeiposten"};
    private static final int[] METRIC = {PIZZA, RACEWIN, V_BASKET, V_STRIKE, WAVE, V_SOLD, TAXI, RANGEHIT, SHAKE, TUNING, KM, V_STUNT, KILLS, EARN, FOOT, V_GNOME, DACH, TRESOR, VERSTECK, BEFREIT};
    private static final int[] TARGET = {3, 1, 8, 1, 3, 1, 2, 15, 1, 1, 5000, 1, 5, 1500, 1000, 1, 1, 1, 1, 1};
    private static final int[] REWARD = {400, 400, 350, 350, 600, 350, 300, 450, 500, 300, 400, 200, 450, 300, 300, 350, 200, 450, 700, 700};
    public static final int N = TXT.length;

    private static Challenges inst;
    private final GameWorld world;
    private final float[] cnt = new float[NB];
    private final int[] goal = new int[SLOTS];
    private final float[] base = new float[SLOTS];
    private final float[] wait = new float[SLOTS]; // > 0: Ersatz-Aufgabe kommt in x s
    private final boolean[] doneFlag = new boolean[SLOTS];
    private float hintT, saveT, lastX, lastZ, shakeT;
    private boolean init, dirty, wasWanted2;
    private Preferences prefs;
    private final StringBuilder sb = new StringBuilder(64);
    private static final Color GOLD = new Color(1f, 0.85f, 0.25f, 1), WHITE = new Color(1, 1, 1, 1);

    public Challenges(GameWorld w) {
        world = w; inst = this;
        boolean loaded = false;
        try {
            prefs = Gdx.app != null ? Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS)) : null;
            if (prefs != null && prefs.contains("g0")) {
                for (int i = 0; i < NB; i++) cnt[i] = prefs.getFloat("c" + i, 0f);
                for (int i = 0; i < SLOTS; i++) { goal[i] = prefs.getInteger("g" + i, -1); base[i] = prefs.getFloat("b" + i, 0f); }
                loaded = true;
            }
        } catch (Throwable ignored) { }
        if (!loaded) for (int i = 0; i < SLOTS; i++) goal[i] = -1;
        for (int i = 0; i < SLOTS; i++) if (goal[i] < 0 || goal[i] >= N) { goal[i] = -1; wait[i] = loaded ? 1f : 0.1f; }
    }

    public static Challenges get(GameWorld w) { return w.system(Challenges.class); }

    /** Hook für andere Systeme: Zähler um 1 erhöhen. */
    public static void bump(int metric) { if (inst != null && metric >= 0 && metric < NB) { inst.cnt[metric]++; inst.dirty = true; } }

    public int goalOf(int slot) { return goal[slot]; }
    public String text(int slot) { return goal[slot] < 0 ? "Neue Aufgabe kommt ..." : TXT[goal[slot]]; }
    public int reward(int slot) { return goal[slot] < 0 ? 0 : REWARD[goal[slot]]; }
    public float progress(int slot) {
        int g = goal[slot];
        if (g < 0) return 0f;
        return MathUtils.clamp((value(METRIC[g]) - base[slot]) / TARGET[g], 0f, 1f);
    }
    public boolean shownDone(int slot) { return doneFlag[slot]; }

    private float value(int m) {
        if (m < NB) return cnt[m];
        switch (m) {
            case V_BASKET: return Minigames.basketsTotal;
            case V_STRIKE: return Minigames.strikesTotal;
            case V_SOLD: return Minigames.carsSold;
            case V_STUNT: { Activities a = Activities.get(world); return a == null ? 0 : a.stunts.stuntsDone; }
            case V_GNOME: { ch.blockcity.world.Landmarks lm = ch.blockcity.world.Landmarks.get(world); return lm == null ? 0 : lm.kfound; } // Geldkoffer (früher Zwerge)
            default: return 0;
        }
    }

    private void assign(int s) {
        int g = -1;
        for (int tries = 0; tries < 20; tries++) {
            g = MathUtils.random(N - 1);
            boolean dup = false;
            for (int k = 0; k < SLOTS; k++) if (k != s && goal[k] == g) dup = true;
            if (!dup) break;
        }
        goal[s] = g; base[s] = value(METRIC[g]); doneFlag[s] = false; hintT = 5f; dirty = true;
    }

    /** Debug: erste Aufgabe sofort erledigen. */
    public void debugComplete(int s) { if (goal[s] >= 0) { base[s] = value(METRIC[goal[s]]) - TARGET[goal[s]]; } }

    @Override public void onActorKilled(GameWorld w, Actor victim, Actor killer) {
        if (killer == w.player && victim instanceof Gangster) bump(KILLS);
    }
    @Override public void onMoneyChanged(GameWorld w, int delta) { if (delta > 0) cnt[EARN] += delta; }

    @Override public void update(GameWorld w, float dt) {
        if (dt <= 0) return;
        float px = w.player.pos.x, pz = w.player.pos.z;
        if (!init) { init = true; lastX = px; lastZ = pz; }
        float dx = px - lastX, dz = pz - lastZ;
        lastX = px; lastZ = pz;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d < 60f && !w.player.dead) {
            Vehicle v = w.player.vehicle;
            if (v == null) cnt[FOOT] += d; else if (!(v instanceof ch.blockcity.aircraft.Aircraft)) cnt[KM] += d;
        }
        // Polizei abgeschüttelt: von >= 2 Sternen auf 0
        if (w.wantedLevel >= 2) wasWanted2 = true;
        else if (w.wantedLevel == 0 && wasWanted2) { wasWanted2 = false; bump(SHAKE); }
        if (hintT > 0) hintT -= dt;
        for (int s = 0; s < SLOTS; s++) {
            if (goal[s] < 0) {
                wait[s] -= dt;
                if (wait[s] <= 0f) assign(s);
                continue;
            }
            int g = goal[s];
            if (value(METRIC[g]) - base[s] >= TARGET[g]) {
                w.addMoney(REWARD[g], null);
                w.toast("Aufgabe erledigt: " + TXT[g] + "  +CHF " + REWARD[g], 4f, GOLD);
                goal[s] = -1; wait[s] = 10f; dirty = true;
            }
        }
        saveT += dt;
        if (dirty && saveT > 5f) save();
    }

    private void save() {
        dirty = false; saveT = 0f;
        if (prefs == null) return;
        for (int i = 0; i < NB; i++) prefs.putFloat("c" + i, cnt[i]);
        for (int i = 0; i < SLOTS; i++) { prefs.putInteger("g" + i, goal[i]); prefs.putFloat("b" + i, base[i]); }
        prefs.flush();
    }

    /** Kurzer Hinweis unter der Minimap, nur kurz nach einer neuen Aufgabe. */
    @Override public void draw(GameWorld w, Hud hud) {
        if (hintT <= 0f || hud.hideHud || w.paused || ch.blockcity.missions.MissionSystem.get(w).active != null) return;
        int s = -1;
        for (int i = 0; i < SLOTS; i++) if (goal[i] >= 0) s = i;
        if (s < 0) return;
        sb.setLength(0);
        sb.append("AUFGABE: ").append(TXT[goal[s]].toUpperCase()).append("  CHF ").append(REWARD[goal[s]]);
        hud.drawText(sb.toString(), hud.miniX, hud.miniY - 6f * hud.scale, 0.55f, WHITE, 0);
    }
}
