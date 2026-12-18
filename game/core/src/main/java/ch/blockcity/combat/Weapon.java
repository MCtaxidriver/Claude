package ch.blockcity.combat;

/**
 * Waffendefinitionen (statische Tabelle). Index in ALL = Waffen-ID.
 * Namen sind erfunden. Alle Werte in Metern, Sekunden, CHF.
 */
public final class Weapon {
    public static final int MELEE = 0, HITSCAN = 1, ROCKET = 2, THROWN = 3;

    // IDs (Index in ALL)
    public static final int FISTS = 0, BAT = 1, PISTOL = 2, SMG = 3, SHOTGUN = 4, RIFLE = 5, SNIPER = 6, ROCKET_LAUNCHER = 7, GRENADE = 8,
            KATANA = 9, MINIGUN = 10, REVOLVER = 11;

    public final int id;
    public final String key;
    public final String name;
    /** Kurzname für Touch-Knopf. */
    public final String shortName;
    public final int kind;
    /** Schaden pro Treffer (bei Schrot pro Kugel, bei Explosion im Zentrum). */
    public final float damage;
    /** Sekunden zwischen zwei Schüssen. */
    public final float interval;
    public final float range;
    /** Streuung in Radiant. */
    public final float spread;
    public final int pellets;
    /** Magazingrösse (0 = unendlich, Nahkampf). */
    public final int clip;
    public final float reload;
    /** Kaufpreis in CHF (0 = nicht käuflich). */
    public final int price;
    /** Munitionspaket: Preis und Anzahl Schuss. */
    public final int ammoPrice, ammoPack;
    /** Explosionsradius (Raketen, Granaten). */
    public final float blastRadius;
    /** Mindest-Fahndung, die ein Schuss auslöst (Schwere der Tat). */
    public final int crimeSeverity;
    /** Farbe für Modell/HUD. */
    public final float r, g, b;
    /** Modell: Länge des Laufs. */
    public final float length;

    private Weapon(int id, String key, String name, String shortName, int kind, float damage, float interval, float range,
                   float spread, int pellets, int clip, float reload, int price, int ammoPrice, int ammoPack,
                   float blastRadius, int crimeSeverity, float r, float g, float b, float length) {
        this.id = id; this.key = key; this.name = name; this.shortName = shortName; this.kind = kind;
        this.damage = damage; this.interval = interval; this.range = range; this.spread = spread; this.pellets = pellets;
        this.clip = clip; this.reload = reload; this.price = price; this.ammoPrice = ammoPrice; this.ammoPack = ammoPack;
        this.blastRadius = blastRadius; this.crimeSeverity = crimeSeverity;
        this.r = r; this.g = g; this.b = b; this.length = length;
    }

    public static final Weapon[] ALL = {
            new Weapon(FISTS, "fists", "Fäuste", "FAUST", MELEE, 12, 0.45f, 1.7f, 0, 1, 0, 0, 0, 0, 0, 0, 1, 0.93f, 0.76f, 0.6f, 0),
            new Weapon(BAT, "bat", "Schläger Knüppel", "KNÜPPEL", MELEE, 34, 0.6f, 2.3f, 0, 1, 0, 0, 100, 0, 0, 0, 1, 0.6f, 0.42f, 0.22f, 0.85f),
            new Weapon(PISTOL, "pistol", "Pistole Falke P9", "FALKE", HITSCAN, 24, 0.3f, 60, 0.025f, 1, 12, 1.2f, 500, 60, 36, 0, 2, 0.25f, 0.25f, 0.28f, 0.22f),
            new Weapon(SMG, "smg", "MP Wespe", "WESPE", HITSCAN, 14, 0.085f, 45, 0.07f, 1, 30, 1.6f, 2500, 120, 90, 0, 2, 0.2f, 0.2f, 0.22f, 0.36f),
            new Weapon(SHOTGUN, "shotgun", "Schrotflinte Bär", "BÄR", HITSCAN, 13, 0.9f, 26, 0.13f, 8, 6, 2.2f, 3500, 100, 18, 0, 2, 0.45f, 0.3f, 0.18f, 0.7f),
            new Weapon(RIFLE, "rifle", "Sturmgewehr Föhn", "FÖHN", HITSCAN, 26, 0.11f, 90, 0.03f, 1, 30, 1.9f, 7000, 200, 90, 0, 3, 0.3f, 0.34f, 0.22f, 0.8f),
            new Weapon(SNIPER, "sniper", "Präzisionsgewehr Adler", "ADLER", HITSCAN, 130, 1.3f, 260, 0.0f, 1, 5, 2.5f, 9000, 250, 15, 0, 3, 0.18f, 0.22f, 0.3f, 1.05f),
            new Weapon(ROCKET_LAUNCHER, "rocket", "Raketenwerfer Donner", "DONNER", ROCKET, 220, 1.4f, 220, 0.01f, 1, 1, 2.2f, 25000, 600, 4, 6.5f, 4, 0.3f, 0.4f, 0.25f, 1.1f),
            new Weapon(GRENADE, "grenade", "Granaten Knall", "GRANATE", THROWN, 180, 0.9f, 30, 0, 1, 1, 0.45f, 1500, 300, 3, 5.5f, 4, 0.25f, 0.35f, 0.2f, 0.12f),
            new Weapon(KATANA, "katana", "Katana Klinge", "KLINGE", MELEE, 62, 0.5f, 3.0f, 0, 1, 0, 0, 1200, 0, 0, 0, 1, 0.75f, 0.78f, 0.82f, 1.0f),
            new Weapon(MINIGUN, "minigun", "Minigun Hagel", "HAGEL", HITSCAN, 9, 0.04f, 70, 0.09f, 1, 200, 4.5f, 50000, 900, 200, 0, 3, 0.35f, 0.36f, 0.4f, 0.8f),
            new Weapon(REVOLVER, "revolver", "Revolver Kobold", "KOBOLD", HITSCAN, 70, 0.55f, 70, 0.012f, 1, 6, 2.0f, 3000, 90, 24, 0, 2, 0.55f, 0.55f, 0.6f, 0.3f),
    };

    public boolean isMelee() { return kind == MELEE; }
    public boolean usesAmmo() { return kind != MELEE; }

    public static Weapon byKey(String key) {
        for (Weapon w : ALL) if (w.key.equals(key)) return w;
        return null;
    }

    public static Weapon get(int id) { return id >= 0 && id < ALL.length ? ALL[id] : ALL[FISTS]; }
}
