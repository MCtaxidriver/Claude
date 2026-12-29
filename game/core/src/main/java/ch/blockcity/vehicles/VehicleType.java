package ch.blockcity.vehicles;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * Beschreibung eines Fahrzeugtyps (Masse, Fahrwerte, Preis, Modellmasse, Farben).
 * Alle Typen sind statisch hier definiert; Zugriff über {@link #get(String)} oder {@link #all()}.
 *
 * IDs: compact, sedan, wagon, sports, supercar, luxury, suv, pickup, van, truck, bus,
 *      taxi, police, ambulance, firetruck, motorbike
 */
public final class VehicleType {
    // Modell-Stile
    public static final int STYLE_CAR = 0, STYLE_PICKUP = 1, STYLE_VAN = 2, STYLE_TRUCK = 3, STYLE_BUS = 4, STYLE_BIKE = 5, STYLE_PANZER = 6;

    public final String id;
    /** Anzeigename im Spiel (erfundene Marken). */
    public final String displayName;
    /** Kaufpreis in CHF. */
    public final int price;
    public float maxSpeed;      // m/s
    public float accel;         // m/s^2
    public float brake = 32f;   // m/s^2
    public float grip = 24f;    // max. Querbeschleunigung m/s^2 (Haftung)
    public float turnRate = 2.1f;
    public float mass = 1300f;  // kg (für Stösse)
    public float health = 100f;
    /** Anteil vom Schaden, der durchkommt. 1 = normales Blech. */
    public float schutz = 1f;
    /** Superauto aus den Villengaragen. */
    public static final String SUPER = "tornado";
    /** Der Dienstwagen, siehe Wunderwagen. */
    public static final String AGENT = "gletscher";
    // Modell
    public float length, width, bodyH, cabinH, wheelR = 0.34f;
    public int style = STYLE_CAR;
    /** Kabinenlänge relativ zur Länge und Verschiebung der Kabine (relativ, + = nach vorne). */
    public float cabinLen = 0.5f, cabinShift = -0.06f;
    public boolean police, siren, taxiSign, spoiler, stripe;
    /** Lackfarben für Zufallsauswahl. */
    public Color[] paints;
    /** Zweitfarbe (z.B. Streifen, Dach), optional. */
    public Color accent;
    /** Kommt im normalen Verkehr vor (Gewicht für Zufallsauswahl, 0 = nie). */
    public float trafficWeight;
    /** Kann im Autohaus gekauft werden. */
    public boolean buyable = true;

    private VehicleType(String id, String name, int price, float maxKmh, float accel,
                        float length, float width, float bodyH, float cabinH) {
        this.id = id; this.displayName = name; this.price = price;
        this.maxSpeed = maxKmh / 3.6f; this.accel = accel;
        this.length = length; this.width = width; this.bodyH = bodyH; this.cabinH = cabinH;
    }

    /** Modellname in world.models. */
    public String modelName() { return "veh_" + id; }

    public Color randomPaint(java.util.Random rnd) {
        return paints[rnd.nextInt(paints.length)];
    }

    // ---------------- Register ----------------

    private static final ObjectMap<String, VehicleType> TYPES = new ObjectMap<>();
    private static final Array<VehicleType> LIST = new Array<>();

    /** Typ nach ID (null, wenn unbekannt). */
    public static VehicleType get(String id) { return TYPES.get(id); }

    /** Alle Typen (nicht verändern). */
    public static Array<VehicleType> all() { return LIST; }

    private static VehicleType add(VehicleType t) { TYPES.put(t.id, t); LIST.add(t); return t; }

    private static Color c(float r, float g, float b) { return new Color(r, g, b, 1); }

    /** Typische Alltags-Lackfarben. */
    static final Color[] CIVIL = {
            c(0.92f, 0.92f, 0.92f), c(0.1f, 0.1f, 0.12f), c(0.62f, 0.64f, 0.67f), c(0.35f, 0.37f, 0.4f),
            c(0.12f, 0.2f, 0.45f), c(0.65f, 0.08f, 0.08f), c(0.13f, 0.3f, 0.18f), c(0.75f, 0.68f, 0.55f),
            c(0.3f, 0.45f, 0.7f), c(0.45f, 0.12f, 0.15f), c(0.85f, 0.85f, 0.8f), c(0.5f, 0.35f, 0.2f)
    };
    static final Color[] BRIGHT = {
            c(0.9f, 0.1f, 0.08f), c(0.95f, 0.75f, 0.05f), c(0.1f, 0.55f, 0.95f), c(0.95f, 0.45f, 0.05f),
            c(0.2f, 0.75f, 0.25f), c(0.08f, 0.08f, 0.1f), c(0.95f, 0.95f, 0.95f), c(0.6f, 0.1f, 0.7f)
    };
    /** Lacke für Zweiräder. Schwarz fehlt hier, sonst sieht man neben Rädern und Sitz gar keine Farbe mehr. */
    static final Color[] TOEFF = {
            c(0.9f, 0.1f, 0.08f), c(0.97f, 0.78f, 0.05f), c(0.1f, 0.5f, 0.95f), c(0.97f, 0.45f, 0.05f),
            c(0.2f, 0.75f, 0.25f), c(0.1f, 0.72f, 0.72f), c(0.95f, 0.95f, 0.95f), c(0.6f, 0.15f, 0.75f)
    };
    static final Color[] WORK = {
            c(0.92f, 0.92f, 0.92f), c(0.85f, 0.8f, 0.2f), c(0.3f, 0.4f, 0.55f), c(0.55f, 0.15f, 0.1f),
            c(0.25f, 0.4f, 0.25f), c(0.6f, 0.62f, 0.64f)
    };

    static {
        VehicleType t;
        t = add(new VehicleType("compact", "Brünig Pico", 2500, 140, 3.9f, 3.6f, 1.7f, 0.72f, 0.68f));
        t.wheelR = 0.3f; t.cabinLen = 0.56f; t.cabinShift = -0.04f; t.mass = 950; t.health = 85; t.grip = 23;
        t.turnRate = 2.4f; t.paints = CIVIL; t.trafficWeight = 3;

        t = add(new VehicleType("sedan", "Kessler K4 Limousine", 8000, 150, 4.3f, 4.4f, 1.8f, 0.68f, 0.62f));
        t.mass = 1350; t.paints = CIVIL; t.trafficWeight = 4;

        t = add(new VehicleType("wagon", "Kessler K4 Kombi", 9000, 150, 4.0f, 4.6f, 1.82f, 0.7f, 0.64f));
        t.cabinLen = 0.62f; t.cabinShift = -0.12f; t.mass = 1450; t.paints = CIVIL; t.trafficWeight = 2;

        t = add(new VehicleType("sports", "Föhn Blitz GT", 45000, 200, 6.5f, 4.3f, 1.92f, 0.52f, 0.48f));
        t.wheelR = 0.33f; t.cabinLen = 0.42f; t.cabinShift = -0.1f; t.mass = 1250; t.grip = 30; t.turnRate = 2.3f;
        t.health = 90; t.paints = BRIGHT; t.trafficWeight = 0.5f; t.stripe = true; t.accent = c(0.95f, 0.95f, 0.95f);

        t = add(new VehicleType("supercar", "Föhn Orkan R", 220000, 250, 8.3f, 4.5f, 2.02f, 0.48f, 0.42f));
        t.wheelR = 0.34f; t.cabinLen = 0.38f; t.cabinShift = -0.04f; t.mass = 1300; t.grip = 33; t.turnRate = 2.4f;
        t.health = 90; t.paints = BRIGHT; t.trafficWeight = 0.15f; t.spoiler = true;

        t = add(new VehicleType("luxury", "Kessler Präsident", 85000, 190, 4.7f, 5.1f, 1.96f, 0.74f, 0.62f));
        t.wheelR = 0.36f; t.cabinLen = 0.5f; t.mass = 1900; t.health = 120;
        t.paints = new Color[]{c(0.05f, 0.05f, 0.07f), c(0.85f, 0.85f, 0.86f), c(0.18f, 0.2f, 0.28f), c(0.35f, 0.08f, 0.1f)};
        t.trafficWeight = 0.6f;

        t = add(new VehicleType("suv", "Säntis Gämse 4x4", 28000, 160, 3.6f, 4.7f, 2.0f, 0.9f, 0.72f));
        t.wheelR = 0.43f; t.cabinLen = 0.62f; t.cabinShift = -0.1f; t.mass = 2100; t.health = 130; t.grip = 21;
        t.turnRate = 1.9f; t.paints = CIVIL; t.trafficWeight = 2;

        t = add(new VehicleType("pickup", "Säntis Bauer Pickup", 16000, 150, 3.4f, 5.2f, 2.0f, 0.88f, 0.72f));
        t.style = STYLE_PICKUP; t.wheelR = 0.44f; t.cabinLen = 0.3f; t.cabinShift = 0.12f; t.mass = 2200; t.health = 130;
        t.grip = 20; t.turnRate = 1.8f; t.paints = WORK; t.trafficWeight = 1.2f;

        t = add(new VehicleType("van", "Aarberg Kastenwagen", 14000, 130, 3.0f, 5.0f, 2.0f, 1.0f, 1.25f));
        t.style = STYLE_VAN; t.wheelR = 0.38f; t.mass = 2400; t.health = 140; t.grip = 18; t.turnRate = 1.75f;
        t.paints = WORK; t.trafficWeight = 1.5f;

        t = add(new VehicleType("truck", "Gotthard Lastwagen", 55000, 100, 1.8f, 8.2f, 2.45f, 1.1f, 1.3f));
        t.style = STYLE_TRUCK; t.wheelR = 0.52f; t.mass = 9000; t.health = 220; t.grip = 15; t.turnRate = 1.3f;
        t.paints = WORK; t.accent = c(0.85f, 0.85f, 0.85f); t.trafficWeight = 0.6f;

        t = add(new VehicleType("bus", "Gotthard Stadtbus", 120000, 85, 1.5f, 11.0f, 2.55f, 2.3f, 0f));
        t.style = STYLE_BUS; t.wheelR = 0.5f; t.mass = 12000; t.health = 260; t.grip = 14; t.turnRate = 1.15f;
        t.paints = new Color[]{c(0.1f, 0.35f, 0.75f), c(0.85f, 0.15f, 0.15f)}; t.accent = c(0.95f, 0.95f, 0.95f);
        t.trafficWeight = 0.5f; t.buyable = false;

        t = add(new VehicleType("taxi", "Kessler K4 Taxi", 8000, 150, 4.3f, 4.4f, 1.8f, 0.68f, 0.62f));
        t.mass = 1350; t.taxiSign = true; t.paints = new Color[]{c(0.98f, 0.8f, 0.08f)}; t.trafficWeight = 1.2f;
        t.buyable = false;

        t = add(new VehicleType("police", "Streifenwagen", 30000, 170, 5.2f, 4.6f, 1.86f, 0.7f, 0.62f));
        t.police = true; t.siren = true; t.mass = 1600; t.health = 150; t.grip = 27; t.turnRate = 2.2f;
        t.paints = new Color[]{c(0.95f, 0.95f, 0.97f)}; t.accent = c(0.1f, 0.25f, 0.75f); t.stripe = true;
        t.trafficWeight = 0; t.buyable = false;

        t = add(new VehicleType("ambulance", "Ambulanz", 45000, 140, 3.4f, 5.4f, 2.1f, 1.05f, 1.35f));
        t.style = STYLE_VAN; t.siren = true; t.wheelR = 0.4f; t.mass = 2800; t.health = 150; t.grip = 19; t.turnRate = 1.7f;
        t.paints = new Color[]{c(0.97f, 0.97f, 0.95f)}; t.accent = c(0.9f, 0.1f, 0.1f); t.stripe = true;
        t.trafficWeight = 0.2f; t.buyable = false;

        t = add(new VehicleType("firetruck", "Feuerwehr", 120000, 105, 1.9f, 8.0f, 2.45f, 1.25f, 1.2f));
        t.style = STYLE_TRUCK; t.siren = true; t.wheelR = 0.52f; t.mass = 10000; t.health = 250; t.grip = 15; t.turnRate = 1.3f;
        t.paints = new Color[]{c(0.85f, 0.08f, 0.06f)}; t.accent = c(0.9f, 0.9f, 0.9f);
        t.trafficWeight = 0; t.buyable = false;

        t = add(new VehicleType("motorbike", "Föhn Töff 600", 14000, 170, 6.1f, 2.1f, 0.7f, 0.55f, 0f));
        t.style = STYLE_BIKE; t.wheelR = 0.34f; t.mass = 220; t.health = 60; t.grip = 26; t.turnRate = 2.6f;
        t.paints = TOEFF; t.trafficWeight = 0.6f;

        t = add(new VehicleType("scooter", "Vespina", 1200, 70, 3.0f, 1.8f, 0.6f, 0.5f, 0f));
        t.style = STYLE_BIKE; t.wheelR = 0.26f; t.mass = 120; t.health = 45; t.grip = 20; t.turnRate = 2.7f;
        t.paints = TOEFF; t.trafficWeight = 0.5f;

        t = add(new VehicleType("sportbike", "Blitzrad", 42000, 230, 8.4f, 2.1f, 0.7f, 0.55f, 0f));
        t.style = STYLE_BIKE; t.wheelR = 0.34f; t.mass = 200; t.health = 55; t.grip = 30; t.turnRate = 2.7f;
        t.paints = TOEFF; t.trafficWeight = 0.3f;

        // Das Superauto gibt es nur in den Garagen der grossen Villen: kaum kaputt zu kriegen und klebt auf der Strasse
        t = new VehicleType(SUPER, "Föhn Tornado X", 3000000, 420, 19f, 4.75f, 2.12f, 0.46f, 0.4f);
        t.wheelR = 0.37f; t.cabinLen = 0.44f; t.cabinShift = 0f; t.mass = 4200; t.grip = 68; t.turnRate = 2.7f; t.brake = 70; t.health = 300; t.schutz = .05f; t.spoiler = true;
        t.paints = new Color[]{c(0.06f, 0.07f, 0.09f), c(0.93f, 0.94f, 0.95f), c(0.75f, 0.06f, 0.08f), c(0.05f, 0.42f, 0.5f), c(0.95f, 0.62f, 0.05f)}; t.trafficWeight = 0; t.buyable = false;
        TYPES.put(t.id, t);

        // Dienstwagen vom Amt, gibt es nur als Belohnung im Fall Nullkommasieben
        t = new VehicleType(ch.blockcity.entity.Wunderwagen.TYP, "Edelweiss Gletscher GT", 3500000, 330, 15f, 4.6f, 1.88f, 0.5f, 0.46f);
        t.wheelR = 0.35f; t.cabinLen = 0.46f; t.cabinShift = -0.1f; t.mass = 2400; t.grip = 46; t.turnRate = 2.5f; t.brake = 50; t.health = 320; t.schutz = .3f;
        t.paints = new Color[]{c(0.74f, 0.78f, 0.82f)}; t.trafficWeight = 0; t.buyable = false;
        TYPES.put(t.id, t);

        // Fahrzeuge der Armee stehen nur im Register. Kaufen kann ich sie nicht, stehlen schon
        t = new VehicleType("armee", "Armee-Geländewagen", 60000, 165, 5.2f, 4.7f, 2.05f, 0.92f, 0.72f);
        t.police = true; t.wheelR = 0.46f; t.cabinLen = 0.6f; t.cabinShift = -0.1f; t.mass = 2600; t.health = 190; t.grip = 25; t.turnRate = 2f;
        t.paints = new Color[]{c(0.33f, 0.37f, 0.2f)}; t.trafficWeight = 0; t.buyable = false;
        TYPES.put(t.id, t);
        t = new VehicleType("panzer", "Kampfpanzer", 900000, 62, 3.2f, 6.6f, 3.2f, 1.15f, 0.8f);
        t.style = STYLE_PANZER; t.police = true; t.wheelR = 0.5f; t.mass = 30000; t.health = 240; t.grip = 26; t.turnRate = 1.5f;
        t.paints = new Color[]{c(0.33f, 0.37f, 0.2f)}; t.trafficWeight = 0; t.buyable = false;
        TYPES.put(t.id, t);

        // Der Traktor vom Bauernhof bekommt sein Bild dort
        t = new VehicleType("traktor", "Ährenbach T6", 48000, 48, 3.4f, 4.1f, 2.1f, 1.0f, .8f);
        t.wheelR = 0.6f; t.mass = 4200; t.health = 320; t.grip = 24; t.turnRate = 2.2f; t.paints = new Color[]{c(0.18f, 0.54f, 0.24f)}; t.trafficWeight = 0; t.buyable = false;
        TYPES.put(t.id, t);

        // Der Schlitten steht nur im Register, nicht in der Liste der kaufbaren Fahrzeuge
        t = new VehicleType("schlitten", "Davoser Schlitten", 120, 105, 1.6f, 1.5f, 0.6f, 0.3f, 0f);
        t.style = STYLE_BIKE; t.wheelR = 0.05f; t.mass = 60; t.health = 60; t.grip = 17; t.turnRate = 2.4f; t.brake = 9;
        t.paints = new Color[]{c(0.72f, 0.5f, 0.28f)}; t.trafficWeight = 0; t.buyable = false;
        TYPES.put(t.id, t);

        t = add(new VehicleType("flink", "Limmat Flink", 4200, 124, 4.7f, 3.15f, 1.62f, .61f, .8f));
        t.wheelR=.28f; t.cabinLen=.65f; t.mass=820; t.health=77; t.grip=21; t.turnRate=2.58f;
        t.paints=BRIGHT; t.trafficWeight=1.1f;

        t = add(new VehicleType("kurier", "Reuss Kurier", 13500, 128, 3.4f, 4.35f, 1.82f, .78f, .72f));
        t.style=STYLE_PICKUP; t.mass=1570; t.health=115; t.grip=21; t.turnRate=1.95f;
        t.paints=WORK; t.trafficWeight=.75f;

        t = add(new VehicleType("brise", "Seeburg Brise", 32000, 184, 5.8f, 4.05f, 1.83f, .54f, .54f));
        t.cabinLen=.39f; t.cabinShift=-.08f; t.mass=1050; t.grip=27; t.turnRate=2.32f;
        t.paints=BRIGHT; t.trafficWeight=.35f;

        t = add(new VehicleType("grat", "Tannfels Grat", 39500, 146, 4.1f, 4.32f, 2.05f, .86f, .88f));
        t.cabinLen=.59f; t.wheelR=.46f; t.mass=2250; t.health=145; t.grip=22; t.turnRate=1.82f;
        t.paints=WORK; t.trafficWeight=.6f;

        t = add(new VehicleType("ferien", "Gleiter Fernweh", 46500, 119, 2.7f, 5.66f, 2.11f, .92f, 1.24f));
        t.style=STYLE_VAN; t.wheelR=.39f; t.mass=2680; t.health=155; t.grip=19; t.turnRate=1.57f;
        t.stripe=true; t.accent=c(.15f,.62f,.59f); t.paints=CIVIL; t.trafficWeight=.34f;

        t = add(new VehicleType("keil", "Föhn Keil S", 116000, 226, 7.3f, 4.63f, 2.04f, .46f, .43f));
        t.cabinLen=.46f; t.cabinShift=.02f; t.spoiler=true; t.mass=1200; t.grip=31; t.turnRate=2.25f;
        t.paints=BRIGHT; t.trafficWeight=.19f;
    }

    /** Zufälliger Verkehrstyp, gewichtet nach trafficWeight; district (CityMap.D_*) verschiebt die Mischung. */
    public static VehicleType randomTraffic(java.util.Random rnd, byte district) {
        float total = 0;
        for (int i = 0; i < LIST.size; i++) total += weight(LIST.get(i), district);
        float r = rnd.nextFloat() * total;
        for (int i = 0; i < LIST.size; i++) {
            r -= weight(LIST.get(i), district);
            if (r <= 0) return LIST.get(i);
        }
        return TYPES.get("sedan");
    }

    private static float weight(VehicleType t, byte district) {
        float w = t.trafficWeight;
        if (district==ch.blockcity.city.CityMap.D_FOREST && t.id.equals("grat")) w*=4;
        if (district==ch.blockcity.city.CityMap.D_INDUSTRIAL && t.id.equals("kurier")) w*=4;
        if (w <= 0) return 0;
        // Strassenverkehr: meist schwache Autos, gute nur ab und zu
        if (t.price >= 60000 && !t.id.equals("truck") && !t.id.equals("bus")) w *= 0.12f;
        else if (t.price >= 25000 && !t.police) w *= 0.3f;
        else if (t.price <= 9000) w *= 1.6f;
        switch (district) {
            case ch.blockcity.city.CityMap.D_INDUSTRIAL:
                if (t.style == STYLE_TRUCK || t.style == STYLE_VAN || t.style == STYLE_PICKUP) w *= 3f;
                break;
            case ch.blockcity.city.CityMap.D_DOWNTOWN:
                if (t.id.equals("taxi") || t.id.equals("bus")) w *= 2.5f;
                if (t.id.equals("luxury") || t.id.equals("sports")) w *= 2f;
                break;
            case ch.blockcity.city.CityMap.D_SUBURB:
                if (t.id.equals("suv") || t.id.equals("wagon") || t.id.equals("pickup")) w *= 2f;
                break;
            case ch.blockcity.city.CityMap.D_BEACH:
                if (t.id.equals("sports") || t.id.equals("supercar") || t.style == STYLE_BIKE) w *= 3f;
                break;
            default:
        }
        return w;
    }
}
