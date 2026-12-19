package ch.blockcity.combat;

/**
 * Sortiment der Waffenläden: jeder Laden führt nur einige Waffen. Im Laden gibt es 20 % Rabatt
 * gegenüber der Handy-App WAFFEN, die alles zum vollen Preis liefert.
 */
public final class WeaponShops {
    private WeaponShops() {}

    public static final float DISCOUNT = 0.8f;
    public static final String[] SHOPS = {"Waffen Bruno", "Ammo Express", "Kaliber Kurt", "Jäger Waffen", "Dune Munition", "Strand Arsenal"};
    private static final int[][] STOCK = {
            {Weapon.BAT, Weapon.PISTOL, Weapon.REVOLVER, Weapon.SHOTGUN},
            {Weapon.PISTOL, Weapon.SMG, Weapon.GRENADE, Weapon.BAT},
            {Weapon.RIFLE, Weapon.SNIPER, Weapon.REVOLVER, Weapon.SMG},
            {Weapon.SNIPER, Weapon.SHOTGUN, Weapon.KATANA, Weapon.BAT},
            {Weapon.ROCKET_LAUNCHER, Weapon.GRENADE, Weapon.RIFLE, Weapon.SHOTGUN},
            {Weapon.MINIGUN, Weapon.KATANA, Weapon.SMG, Weapon.PISTOL},
    };
    private static final String[] WHERE = new String[Weapon.ALL.length];
    static {
        for (int id = 0; id < WHERE.length; id++) {
            StringBuilder sb = new StringBuilder();
            for (int s = 0; s < SHOPS.length; s++)
                for (int x : STOCK[s]) if (x == id) { if (sb.length() > 0) sb.append(", "); sb.append(SHOPS[s]); }
            WHERE[id] = sb.toString();
        }
    }

    /** Waffen-IDs, die dieser Laden führt (unbekannter Name: fester Ersatz nach Name). */
    public static int[] stock(String shopName) {
        for (int s = 0; s < SHOPS.length; s++) if (SHOPS[s].equals(shopName)) return STOCK[s];
        return STOCK[Math.abs(shopName == null ? 0 : shopName.hashCode()) % STOCK.length];
    }

    /** Läden mit dieser Waffe, z.B. "Waffen Bruno, Kaliber Kurt". */
    public static String where(int id) { return WHERE[id]; }

    /** Ladenpreis (20 % günstiger, auf 10 gerundet). */
    public static int shopPrice(int appPrice) { return Math.max(10, Math.round(appPrice * DISCOUNT / 10f) * 10); }
}
