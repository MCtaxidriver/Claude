package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;

/** Handy-Immobilien: kaufbare Objekte mit Tageseinkommen (einmal pro Spieltag, Tageswechsel = dayTime laeuft ueber 24 h). */
public class Immobilien implements GameSystem {
    public static final String[] NAMES = {"MIETWOHNUNG ALTSTADT", "MIET-LOFT BAHNHOF", "FERIENVILLA SEE", "MIET-PENTHOUSE", "EINKAUFSZENTRUM", "HOTEL AM STRAND",
            "ALTBAU SEEBURG", "LAGERHALLE EISENAU", "FERIENHOF KORNRIED", "CHALETS SCHNEEHORN", "BÜROTURM HOCHWIL", "RENNSTRECKE KURVENTAL"};
    public static final int[] PRICE = {25000, 60000, 120000, 200000, 300000, 400000, 45000, 90000, 150000, 250000, 600000, 900000};
    public static final int[] INCOME = {1700, 4000, 8000, 13300, 20000, 26700, 3000, 6000, 10000, 16700, 40000, 60000}; // pro Spieltag (20 min), amortisiert in ca. 5 h wie die Geschäfte
    public static final int N = NAMES.length;

    private final GameWorld world;
    private int owned; // Bitmaske
    private float lastDay = -1f;
    /** Spielzeit seit der letzten Miete. Schlafen dreht nur die Uhr vor, Miete gibt es für wirklich gespielte Zeit. */
    private float gespielt;
    private static final float TAG = 20 * 60;

    public static Immobilien get(GameWorld w) { return w.system(Immobilien.class); }

    public Immobilien(GameWorld w) { world = w; }

    /** Name in normaler Schreibweise, für Karte und Kaufmenü. */
    public static String schoen(int i) {
        StringBuilder b = new StringBuilder(NAMES[i].toLowerCase(java.util.Locale.ROOT));
        for (int k = 0; k < b.length(); k++) if (k == 0 || b.charAt(k - 1) == ' ' || b.charAt(k - 1) == '-') b.setCharAt(k, java.lang.Character.toUpperCase(b.charAt(k)));
        return b.toString().replace(" Am ", " am ");
    }

    public boolean owns(int i) { return (owned & (1 << i)) != 0; }

    public int dailyIncome() {
        int s = 0;
        for (int i = 0; i < N; i++) if (owns(i)) s += INCOME[i];
        return s;
    }

    /** Kauft Objekt i; false wenn schon besessen oder zu wenig Geld. */
    public boolean buy(int i) {
        if (i < 0 || i >= N || owns(i) || world.money < PRICE[i]) return false;
        world.money -= PRICE[i];
        owned |= 1 << i;
        world.toast("Gekauft: " + NAMES[i], 2.5f, new Color(1f, 0.85f, 0.25f, 1));
        return true;
    }

    public int mask() { return owned; }
    public void setMask(int m) { owned = m; }

    /** Debug: Tageswechsel ausloesen. */
    public void debugPayDay() { gespielt = TAG; payDay(); }

    private void payDay() {
        int inc = Math.round(dailyIncome() * Math.min(1, gespielt / TAG));
        gespielt = 0;
        if (inc > 0) world.addMoney(inc, "Mieteinnahmen");
    }

    @Override
    public void update(GameWorld w, float dt) {
        float d = w.dayTime;
        gespielt += dt;
        if (lastDay >= 0f && d < lastDay - 12f) payDay(); // Mitternacht ueberschritten
        lastDay = d;
    }
}
