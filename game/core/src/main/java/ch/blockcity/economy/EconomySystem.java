package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Car;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Places;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.vehicles.VehicleFactory;
import ch.blockcity.vehicles.VehicleType;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

import java.util.HashSet;

/**
 * Autohaus (car_shop), Kleiderladen (clothes_shop), Bank (bank) und kaufbare Immobilien mit passivem Einkommen.
 * Eingekauft wird drinnen: InnenSystem ruft die passende Aktion für die angeschaute Ware auf.
 */
public class EconomySystem implements GameSystem {
    static final class Prop {
        final String id, name, desc; final int price, income; final float fx, fz; final int side;
        int cx, cz; // Zelle auf den äusseren Inseln, 0 = Anteil der Hauptinsel
        CityMap.PointOfInterest poi;
        Prop(String id, String name, String desc, int price, int income, int cx, int cz) { this(id, name, desc, price, income, 0, 0, 0); this.cx = cx; this.cz = cz; }
        Prop(String id, String name, String desc, int price, int income, float fx, float fz, int side) {
            this.id = id; this.name = name; this.desc = desc; this.price = price; this.income = Math.round(income * 1.6f); this.fx = fx; this.fz = fz; this.side = side;
        }
    }

    final Prop[] props = {
            new Prop("kiosk", "Kiosk Znüni", "Kleiner Kiosk: Gipfeli, Lottoscheine, schlechte Laune.", 15000, 30, 0.38f, 0.42f, Places.S),
            new Prop("carwash", "Waschstrasse Blitzblank", "Autos rein, Seifenschaum raus.", 40000, 85, 0.62f, 0.55f, Places.W),
            new Prop("club", "Nachtclub Zebra", "Laute Musik, teure Getränke, treue Gäste.", 110000, 230, 0.52f, 0.62f, Places.E),
            new Prop("hotel", "Hotel Edelweiss", "Fünf Sterne, drei Kakerlaken, null Beschwerden.", 280000, 580, 0.35f, 0.68f, Places.N),
            new Prop("kiosk_see", "Kiosk Seeburg", "Glace, Sonnencreme und die Zeitung von gestern.", 18000, 38, 628, 180),
            new Prop("weingut", "Weingut Seeburg", "Der Rebberg liegt gleich hinter dem Haus.", 95000, 200, 652, 160),
            new Prop("spa", "Wellness Tannfels", "Heisses Wasser, kalte Luft, müde Wanderer.", 130000, 270, 604, 424),
            new Prop("schreinerei", "Schreinerei Tannfels", "Aus Tannen werden Tische.", 48000, 100, 580, 448),
            new Prop("brauerei", "Brauerei Eisenau", "Das Bier fliesst schneller als der Verkehr.", 150000, 312, 440, 600),
            new Prop("boxen", "Boxclub Eisenau", "Hier trainiert, wer in der Fabrik nicht müde wird.", 70000, 146, 480, 610),
            new Prop("spielsalon", "Spielsalon Kornried", "Die einzige Unterhaltung zwischen zwei Ernten.", 58000, 120, 650, 640),
            new Prop("hotel_west", "Hotel Westfeld", "Schallschutzfenster sind im Preis inbegriffen.", 175000, 365, 168, 670),
            new Prop("kino", "Kino Hochwil", "Vier Säle, eine Popcornmaschine.", 210000, 437, 820, 190),
            new Prop("club_hoch", "Nachtclub Hochwil", "Offen, bis die Sonne aufgeht.", 260000, 541, 838, 150),
            new Prop("galerie", "Galerie Hochwil", "Niemand versteht die Bilder, alle kaufen sie.", 120000, 250, 846, 212),
            new Prop("hotel_schnee", "Hotel Schneehorn", "Jedes Zimmer mit Bergblick, auch die Besenkammer.", 230000, 479, 822, 448),
    };

    public int propCount() { return props.length; }
    public String propName(int i) { return props[i].name; }
    public int propPrice(int i) { return props[i].price; }
    public int propIncome(int i) { return props[i].income; }
    public boolean propOwned(int i) { return owned.contains(props[i].id); }
    void setProp(int i, boolean ja) { if (ja) owned.add(props[i].id); else owned.remove(props[i].id); }
    public CityMap.PointOfInterest propPoi(int i) { return props[i].poi; }

    private final GameWorld world;
    private final HashSet<String> owned = new HashSet<>();
    public int shirt, pants;
    /** Accessoires: Bitmasken gekaufter Hüte/Brillen (Bit i = Index in HumanLook.HATS/GLASSES), ausgerüsteter Index (0 = ohne). */
    public int hatsOwned, glassesOwned, hat, glasses;
    public int bank;
    private float incomeTimer;
    /** Hinweistext für das HUD (null = nichts in der Nähe). */
    public String hint;
    private final Array<CityMap.PointOfInterest> shops = new Array<>();
    private final Vector3 tmp = new Vector3();
    private final Color tint = new Color();

    private static final Color PAL_SHIRT[] = {
            new Color(0.9f, 0.9f, 0.95f, 1), new Color(0.85f, 0.15f, 0.15f, 1), new Color(0.15f, 0.4f, 0.85f, 1),
            new Color(0.2f, 0.7f, 0.3f, 1), new Color(0.95f, 0.8f, 0.1f, 1), new Color(0.1f, 0.1f, 0.12f, 1),
            new Color(0.95f, 0.45f, 0.7f, 1), new Color(0.95f, 0.5f, 0.1f, 1), new Color(0.5f, 0.2f, 0.7f, 1), new Color(0.1f, 0.7f, 0.75f, 1)
    };
    private static final String[] PAL_NAMES = {"Weiss", "Rot", "Blau", "Grün", "Gelb", "Schwarz", "Pink", "Orange", "Violett", "Türkis"};
    private static final Color[] CAR_COLORS = PAL_SHIRT;

    public static EconomySystem get(GameWorld w) { return w.system(EconomySystem.class); }

    public EconomySystem(GameWorld w) {
        this.world = w;
        for (Prop p : props) {
            Vector3 v = p.cx > 0 ? Places.nearestWalkable(w.city, CityMap.cellCenter(p.cx), CityMap.cellCenter(p.cz), new Vector3()) : Places.blockSide(w.city, p.fx, p.fz, p.side, new Vector3());
            p.poi = new CityMap.PointOfInterest("property", p.name, v.x, v.z);
            w.city.pois.add(p.poi);
        }
        for (CityMap.PointOfInterest p : w.city.pois) {
            if (isDealer(p.type) || p.type.equals("clothes_shop") || p.type.equals("gas_station") || p.type.equals("property") || p.type.equals("bank")) shops.add(p);
        }
    }

    // ---------- Gekaufte Autos (bleiben gespeichert) ----------
    private final Array<Car> myCars = new Array<>();
    private final Array<Integer> myPaint = new Array<>();
    private String pendingCars = "";

    /** "typ:farbe:x:z:yaw;..." der noch existierenden gekauften Autos (aktuelle Position). */
    public String carsCsv() {
        if (true) return ""; // gekaufte Autos gehören jetzt zu den Garagen der Häuser (HomeSystem), nicht mehr frei auf der Strasse

        StringBuilder sb = new StringBuilder();
        for (int i = myCars.size - 1; i >= 0; i--) {
            Car c = myCars.get(i);
            if (c.removed || c.dead || c.type == null) { myCars.removeIndex(i); myPaint.removeIndex(i); }
        }
        for (int i = 0; i < myCars.size; i++) {
            Car c = myCars.get(i);
            if (sb.length() > 0) sb.append(';');
            sb.append(c.type.id).append(':').append(myPaint.get(i)).append(':').append((int) c.pos.x).append(':').append((int) c.pos.z).append(':').append((int) (c.yaw * 100f));
            TuningShop ts = TuningShop.get(world);
            String tc = ts == null ? null : ts.csv(c);
            if (tc != null) sb.append(':').append(tc);
        }
        return sb.toString();
    }

    /** Handy: Anzahl noch existierender gekaufter Autos (bereinigt tote Eintraege). */
    public int myCarCount() {
        for (int i = myCars.size - 1; i >= 0; i--) {
            Car c = myCars.get(i);
            if (c.removed || c.dead || c.type == null) { myCars.removeIndex(i); myPaint.removeIndex(i); }
        }
        return myCars.size;
    }
    public Car myCar(int i) { return myCars.get(i); }

    /** Gehoert das Auto dem Spieler (im Autohaus gekauft)? */
    public boolean isMine(ch.blockcity.entity.Vehicle v) { return myCars.contains((Car) (v instanceof Car ? v : null), true); }

    /** Spritzwerk: Auto neu lackiert (Farbe fürs Speichern merken). */
    public void repainted(Car car, int rgba) {
        int i = myCars.indexOf(car, true);
        if (i >= 0) myPaint.set(i, rgba);
    }

    public void loadCars(String csv) { pendingCars = csv == null ? "" : csv; }

    /** Alte Spielstände: frei parkierte gekaufte Autos in die Garagen übernehmen (volle Garage: halber Preis zurück). */
    private void spawnSavedCars() {
        String csv = pendingCars;
        pendingCars = "";
        if (csv.isEmpty()) return;
        ch.blockcity.home.HomeSystem hs = ch.blockcity.home.HomeSystem.get(world);
        for (String e : csv.split(";")) {
            String[] kv = e.split(":");
            if ((kv.length != 5 && kv.length != 6) || VehicleType.get(kv[0]) == null) continue;
            try {
                int rgba = Integer.parseInt(kv[1]);
                if (hs == null || !hs.addCar(kv[0], rgba, null)) {
                    VehicleType t = VehicleType.get(kv[0]);
                    world.addMoney(t.price / 2, t.displayName + ": kein Garagenplatz, halber Preis zurück");
                }
            } catch (RuntimeException ex) { /* kaputter Eintrag */ }
        }
    }

    // ---------- Speicher ----------
    public String ownedCsv() {
        StringBuilder sb = new StringBuilder();
        for (String s : owned) { if (sb.length() > 0) sb.append(','); sb.append(s); }
        return sb.toString();
    }

    public void load(String csv, int shirtC, int pantsC, int bankV) {
        owned.clear();
        if (csv != null && !csv.isEmpty()) for (String s : csv.split(",")) if (!s.isEmpty()) owned.add(s);
        shirt = shirtC; pants = pantsC; bank = bankV;
        applyColors();
    }

    public void loadAcc(int ho, int go, int h, int g) {
        hatsOwned = ho; glassesOwned = go; hat = h; glasses = g;
        applyAcc();
    }

    private void applyAcc() { world.player.aufsetzen(hat, glasses); }

    private static final String[] HAT_NAMES = {"Ohne", "Cap", "Cowboyhut", "Zylinder", "Helm", "Krone"};
    private static final int[] HAT_PRICE = {0, 150, 400, 900, 600, 25000};
    private static final String[] GL_NAMES = {"Ohne", "Sonnenbrille", "Skibrille", "Lesebrille", "Pilotenbrille", "Discobrille", "Partybrille"};
    private static final int[] GL_PRICE = {0, 120, 300, 90, 450, 250, 180};

    /** Hüte oder Brillen, die mir schon gehören, daheim im Schrank wechseln. */
    public void schrank(boolean isHat, Runnable zurueck) {
        MenuPanel m = new MenuPanel(isHat ? "Hüte" : "Brillen");
        String[] names = isHat ? HAT_NAMES : GL_NAMES;
        int da = 0;
        for (int i = 0; i < names.length; i++) {
            if (i > 0 && !(isHat ? hatHut(i) : hatBrille(i))) continue;
            final int idx = i;
            da++;
            MenuPanel.Item it = m.add(names[i], (isHat ? hat : glasses) == i ? "TRÄGST DU" : null, pp -> { if (isHat) hat = idx; else glasses = idx; applyAcc(); schrank(isHat, zurueck); });
            it.highlight = (isHat ? hat : glasses) == i;
        }
        m.text = da > 1 ? "Alles hier gehört dir schon." : "Noch leer. Im Kleiderladen gibt es " + (isHat ? "Hüte." : "Brillen.");
        m.add("Zurück", null, pp -> zurueck.run());
        MenuUi.open(m);
    }

    private void openAcc(CityMap.PointOfInterest shop, boolean isHat) {
        MenuPanel m = new MenuPanel(isHat ? "Hüte" : "Brillen");
        String[] names = isHat ? HAT_NAMES : GL_NAMES;
        int[] price = isHat ? HAT_PRICE : GL_PRICE;
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            boolean has = i == 0 || ((isHat ? hatsOwned : glassesOwned) & (1 << i)) != 0;
            MenuPanel.Item it = m.add(names[i], i == 0 ? null : has ? "GEKAUFT" : MenuUi.chf(price[i]), pp -> {
                if (idx > 0 && ((isHat ? hatsOwned : glassesOwned) & (1 << idx)) == 0) {
                    if (!world.spendMoney(price[idx], "Kleider")) return;
                    if (isHat) hatsOwned |= 1 << idx; else glassesOwned |= 1 << idx;
                }
                if (isHat) hat = idx; else glasses = idx;
                applyAcc();
                openAcc(shop, isHat);
            });
            it.owned = (isHat ? hat : glasses) == i; it.highlight = it.owned;
            if (!has) MenuUi.priceTag(it, world.money, price[i]);
        }
        m.add("Zurück", null, pp -> openClothes(shop));
        MenuUi.open(m);
    }

    /** Debug: Hut + Brille ausrüsten. */
    public void debugEquip(int h, int g) { hat = h; glasses = g; applyAcc(); }

    /** Eigene Kleider wieder anziehen, nachdem ich etwas anderes trug. */
    public void kleiderNeu() { world.player.setColors(new Color(0.9f, 0.9f, 0.95f, 1), new Color(0.15f, 0.25f, 0.55f, 1), null); applyColors(); }
    private void applyColors() {
        Color s = null, p = null;
        if (shirt != 0) { s = new Color(); Color.rgba8888ToColor(s, shirt); }
        if (pants != 0) { p = new Color(); Color.rgba8888ToColor(p, pants); }
        world.player.setColors(s, p, null);
    }

    private int income() {
        int n = 0;
        for (Prop p : props) if (owned.contains(p.id)) n += p.income;
        Grundbuch g = Grundbuch.get(world);
        return Math.round(g == null ? n : n + g.zusatzErtrag());
    }

    private boolean showroomDone;

    /** Parkt 3-4 Ausstellungsautos auf freien Flaechen (Hof/Gras/Park/Platz) neben jedem Autohaus. */
    private void buildShowrooms(GameWorld w) {
        Array<VehicleType> types = new Array<>();
        for (VehicleType t : VehicleType.all()) if (t.buyable && !t.police && t.style != VehicleType.STYLE_BIKE && t.style != VehicleType.STYLE_BUS && t.style != VehicleType.STYLE_VAN && t.style != VehicleType.STYLE_TRUCK) types.add(t);
        if (types.size == 0) return;
        types.sort((a, b) -> a.price - b.price);
        Vector3 spot = new Vector3();
        int ti = 0;
        for (CityMap.PointOfInterest p : w.city.pois) {
            if (!p.type.equals("car_shop")) continue;
            float[] px = new float[4], pz = new float[4]; int n = 0;
            for (float r = 6.5f; r <= 22f && n < 4; r += 2.5f) {
                for (int k = 0; k < 12 && n < 4; k++) {
                    float a = k * 0.5236f + r * 0.3f;
                    float x = p.pos.x + (float) Math.cos(a) * r, z = p.pos.z + (float) Math.sin(a) * r;
                    if (!openTile(w, x, z)) continue;
                    boolean far = true;
                    for (int j = 0; j < n; j++) { float dx = px[j] - x, dz = pz[j] - z; if (dx * dx + dz * dz < 20f) far = false; }
                    if (!far) continue;
                    if (!ch.blockcity.vehicles.VehicleFactory.findSafeSpot(w, x, z, 1.2f, spot) || Math.abs(spot.x - x) > 0.3f || Math.abs(spot.z - z) > 0.3f) continue;
                    px[n] = x; pz[n] = z; n++;
                }
            }
            for (int j = 0; j < n; j++) {
                VehicleType t = types.get(Math.min(types.size - 1, (int) ((ti++ * 0.37f % 1f) * types.size)));
                float yaw = (float) Math.atan2(p.pos.x - px[j], p.pos.z - pz[j]);
                Car c = VehicleFactory.create(w, t.id, px[j], pz[j], yaw);
                c.trafficOwned = false; c.display = true;
            }
        }
    }

    private boolean openTile(GameWorld w, float x, float z) {
        for (int dx = -2; dx <= 2; dx += 2) for (int dz = -1; dz <= 1; dz += 1) {
            byte t = w.city.tileAt(x + dx, z + dz);
            if (t != CityMap.LOT && t != CityMap.GRASS && t != CityMap.PARK && t != CityMap.PLAZA && t != CityMap.SIDEWALK) return false;
        }
        return true;
    }

    // ---------- Update ----------
    @Override
    public void update(GameWorld w, float dt) {
        if (!pendingCars.isEmpty()) spawnSavedCars();
        if (!showroomDone) { showroomDone = true; buildShowrooms(w); }
        incomeTimer += dt;
        if (incomeTimer >= 60f) {
            incomeTimer = 0;
            int inc = income();
            if (inc > 0) { w.addMoney(inc, "Einnahmen deiner Immobilien"); }
            if (bank > 0) {
                int zins = (int) Math.min(25000, bank * Markt.get(w).sparzins() / 1200); // ein Monat, höchstens CHF 25000
                bank = (int) Math.min(GameWorld.MAX_GELD, (long) bank + zins);
                if (zins > 0) w.toast("Bankzins: +" + zins + " CHF auf dem Konto", 2.5f, new Color(0.5f, 0.8f, 1f, 1));
            }
        }
        hint = null;
        if (w.player.dead || w.player.vehicle != null || MenuUi.isOpen()) return;
        if (w.city.innen != null && w.city.innen.drin(w.player.pos)) return; // drinnen zeigt InnenSystem, was ich anschaue
        for (int i = 0; i < w.vehicles.size; i++) {
            ch.blockcity.entity.Vehicle v = w.vehicles.get(i);
            if (!v.display || v.dienst || v.removed) continue;
            float dx = v.pos.x - w.player.pos.x, dz = v.pos.z - w.player.pos.z;
            if (v instanceof ch.blockcity.netz.Fremd || v instanceof ch.blockcity.netz.Geist) continue; // das gehört jemandem
            if (dx * dx + dz * dz < 25f) { hint = v.displayName + ", CHF " + v.price + ", kaufen drinnen im Autohaus"; break; }
        }
    }

    // ---------- Einkaufen im Laden: InnenSystem ruft das für die angeschaute Ware auf ----------
    public static final int KLEID = 80;
    public static int essenPreis(int i) { return SNACK_PRICE[i]; }
    public static String essenName(int i) { return SNACKS[i] + " +" + SNACK_PCT[i] + " %"; }
    public static String farbName(int i) { return PAL_NAMES[i]; }
    public static String hutName(int i) { return HAT_NAMES[i]; }
    public static int hutPreis(int i) { return HAT_PRICE[i]; }
    public static String brillenName(int i) { return GL_NAMES[i]; }
    public static int brillenPreis(int i) { return GL_PRICE[i]; }
    public static String bootName(int i) { return BOAT_NAMES[i]; }
    public static int bootPreis(int i) { return BOAT_PRICE[i]; }
    public static String flugzeugName(int i) { return AC_NAMES[i]; }
    public static int flugzeugPreis(int i) { return AC_PRICE[i]; }
    public boolean hatBoot(int i) { return (boatMask & 1 << i) != 0; }
    public boolean hatFlugzeug(int i) { return (acMask & 1 << i) != 0; }
    public boolean hatHut(int i) { return (hatsOwned & 1 << i) != 0; }
    public boolean hatBrille(int i) { return (glassesOwned & 1 << i) != 0; }
    public boolean traegt(boolean oben, int i) { return (oben ? shirt : pants) == Color.rgba8888(PAL_SHIRT[i]); }
    public Prop liegenschaft(CityMap.PointOfInterest p) { for (Prop q : props) if (q.poi == p) return q; return null; }
    public boolean gehoertMir(CityMap.PointOfInterest p) { Prop q = liegenschaft(p); return q != null && owned.contains(q.id); }
    public int liegenschaftPreis(CityMap.PointOfInterest p) { Prop q = liegenschaft(p); return q == null ? 0 : q.price; }

    /** Isst eine Portion. gratis = geklaut. */
    public boolean essen(int i, boolean gratis) {
        ch.blockcity.entity.Player pl = world.player;
        if (pl.health >= pl.maxHealth - 0.5f) { world.toast("Du bist satt und gesund", 2f); return false; }
        if (!gratis && !world.spendMoney(SNACK_PRICE[i], SNACKS[i])) return false;
        pl.health = Math.min(pl.maxHealth, pl.health + pl.maxHealth * SNACK_PCT[i] / 100f);
        return true;
    }

    public boolean anziehen(boolean oben, int i, boolean gratis) {
        if (traegt(oben, i)) { world.toast("Das trägst du schon.", 2f); return false; }
        if (!gratis && !world.spendMoney(CLOTHES_PRICE, "Kleider")) return false;
        Color c = PAL_SHIRT[i];
        if (oben) { shirt = Color.rgba8888(c); world.player.setColors(c, null, null); }
        else { pants = Color.rgba8888(c); world.player.setColors(null, c, null); }
        return true;
    }

    /** Kauft den Hut oder die Brille und setzt sie auf. Trage ich das Stück schon, lege ich es ab. */
    public boolean aufsetzen(boolean istHut, int i, boolean gratis) {
        boolean habe = istHut ? hatHut(i) : hatBrille(i);
        if (!habe && !gratis && !world.spendMoney(istHut ? HAT_PRICE[i] : GL_PRICE[i], istHut ? HAT_NAMES[i] : GL_NAMES[i])) return false;
        if (istHut) { hatsOwned |= 1 << i; hat = hat == i ? 0 : i; } else { glassesOwned |= 1 << i; glasses = glasses == i ? 0 : i; }
        applyAcc();
        return !habe;
    }

    /** Haarfarben für den Anfang: von schwarz bis gebleicht. */
    public static final int[] HAAR = {0x1c1614, 0x4a2c1a, 0x8a5a2c, 0xd8b060, 0xa03a20};
    public static final int FARBEN = PAL_SHIRT.length;
    /** Das erste Outfit ist gratis und ohne Meldung. */
    public void startLook(int oben, int unten, int kopf) { shirt = Color.rgba8888(PAL_SHIRT[oben]); pants = Color.rgba8888(PAL_SHIRT[unten]); world.player.setColors(PAL_SHIRT[oben], PAL_SHIRT[unten], null); if (kopf > 0) hatsOwned |= 1 << kopf; hat = kopf; applyAcc(); }

    public void standardKleider() {
        shirt = 0; pants = 0; hat = 0; glasses = 0;
        world.player.setColors(new Color(0.9f, 0.9f, 0.95f, 1), new Color(0.15f, 0.25f, 0.55f, 1), null);
        applyAcc();
        world.toast("Wieder im Standard-Outfit.", 2f);
    }

    public void autoAussuchen(CityMap.PointOfInterest shop, String typ) { openColorMenu(shop, VehicleType.get(typ)); }
    public void katalog(CityMap.PointOfInterest shop) { open(shop); }
    /** Boot oder Flugzeug: eigenes hole ich ab, ein neues kaufe ich nach Rückfrage. */
    public void grossesStueck(CityMap.PointOfInterest shop, boolean boot, int i) {
        if (boot ? hatBoot(i) : hatFlugzeug(i)) { if (boot) fetchBoat(shop, i); else buyAircraft(shop, i); return; }
        if (!boot && i == 5) { festpreis(shop, 0); return; }
        int preis = boot ? BOAT_PRICE[i] : AC_PRICE[i];
        MenuPanel m = new MenuPanel(boot ? BOAT_NAMES[i] : AC_NAMES[i]);
        m.text = boot ? BOAT_SIZE[i] + " lang, " + (int) BOAT_KMH[i] + " km/h. Nach dem Kauf liegt das Boot beim Händler im Wasser."
                : (i >= 3 ? "Startet senkrecht." : "Braucht eine Piste.") + " Nach dem Kauf steht die Maschine auf dem Vorfeld.";
        MenuUi.priceTag(m.add("Kaufen", MenuUi.chf(preis), pp -> { if (boot) buyBoat(shop, i); else buyAircraft(shop, i); }), world.money, preis);
        m.add("Doch nicht", null, pp -> MenuUi.close());
        MenuUi.open(m);
    }

    private void open(CityMap.PointOfInterest p) {
        switch (p.type) {
            case "car_shop": case "luxury_shop": case "bike_shop": openCarShop(p); break;
            case "boat_shop": openBoatShop(p); break;
            case "plane_shop": openPlaneShop(p); break;
            case "clothes_shop": openClothes(p); break;
            case "gas_station": openGasStation(p); break;
            case "bank": openBank(p); break;
            default:
                for (Prop pr : props) if (pr.poi == p) { openProperty(pr); break; }
        }
    }

    // ---------- Autohaus ----------
    static boolean isDealer(String type) {
        return type.equals("car_shop") || type.equals("luxury_shop") || type.equals("bike_shop") || type.equals("boat_shop") || type.equals("plane_shop");
    }

    /** Gehört der Typ in diesen Händler? Autohaus: normale Autos, Luxus: teure Autos, Töff-Laden: Zweiräder. */
    /** Preis im Autohaus: 80 % des Grundpreises (auf 10 gerundet). */
    public static int shopPrice(int appPrice) { return ch.blockcity.combat.WeaponShops.shopPrice(appPrice); }

    /** Welcher Händlertyp führt dieses Fahrzeug (für die App). */
    public static String shopLabel(VehicleType t) {
        if (sells("bike_shop", t)) return "TÖFF-LADEN";
        if (sells("luxury_shop", t)) return "LUXUS-AUTOHAUS";
        return "AUTOHAUS";
    }

    public static boolean sells(String shopType, VehicleType t) {
        if (!t.buyable || t.police) return false;
        boolean bike = t.style == VehicleType.STYLE_BIKE;
        switch (shopType) {
            case "bike_shop": return bike;
            case "luxury_shop": return !bike && t.style == VehicleType.STYLE_CAR && t.price >= 50000;
            default: return !bike && !(t.style == VehicleType.STYLE_CAR && t.price >= 50000);
        }
    }

    private void openCarShop(CityMap.PointOfInterest shop) {
        MenuPanel m = new MenuPanel(shop.name);
        m.text = shop.type.equals("bike_shop") ? "Roller und Töffs. Nach dem Kauf steht dein Töff draussen auf der Strasse."
                : shop.type.equals("luxury_shop") ? "Nur das Beste vom Besten. Nach dem Kauf steht dein Wagen draussen auf der Strasse."
                : "Wähle dein Traumauto. Nach dem Kauf steht es draussen auf der Strasse.";
        for (VehicleType t : VehicleType.all()) {
            if (!sells(shop.type, t)) continue;
            int sp = shopPrice(t.price);
            MenuPanel.Item it = m.add(t.displayName, MenuUi.chf(sp), pp -> openColorMenu(shop, t));
            MenuUi.priceTag(it, world.money, sp);
            it.sub = it.enabled ? "Tempo " + (int) (t.maxSpeed * 3.6f) + " km/h" : "Tempo " + (int) (t.maxSpeed * 3.6f) + " km/h, es fehlen " + MenuUi.chf(sp - world.money);
            it.bar = Math.min(1f, t.maxSpeed / 60f);
            it.swatch = swatchOf(t);
        }
        MenuUi.open(m);
    }

    // ---------- Bootshändler / Flugzeughändler (nicht gespeichert) ----------
    // Index = Boat.kind. Reihenfolge im Laden nach Preis: je teurer, desto grösser und schneller.
    private static final String[] BOAT_NAMES = {"Föhn Wellenreiter", "Aare Jetski", "Fischerboot Möwe", "Yacht Seestern"};
    private static final int[] BOAT_PRICE = {38000, 9000, 16000, 150000};
    private static final float[] BOAT_KMH = {108f, 68f, 75f, 119f};
    private static final String[] BOAT_SIZE = {"6 m", "2.5 m", "5 m", "10 m"};
    private static final int[] BOAT_ORDER = {1, 2, 0, 3};
    /** Gekaufte Boote (Bit = Boat.kind), gespeichert. */
    public int boatMask;
    private final ch.blockcity.boats.Boat[] myBoats = new ch.blockcity.boats.Boat[4];

    private void openBoatShop(CityMap.PointOfInterest shop) {
        MenuPanel m = new MenuPanel(shop.name);
        m.text = "Jedes Boot gibt es einmal. Gekaufte Boote holst du hier kostenlos ins Wasser beim Laden.";
        for (int kind : BOAT_ORDER) {
            final int k = kind;
            boolean own = (boatMask & (1 << kind)) != 0;
            MenuPanel.Item it = m.add(BOAT_NAMES[kind], own ? "HERHOLEN" : MenuUi.chf(BOAT_PRICE[kind]), pp -> { if ((boatMask & (1 << k)) != 0) fetchBoat(shop, k); else buyBoat(shop, k); });
            if (!own) MenuUi.priceTag(it, world.money, BOAT_PRICE[kind]);
            it.sub = (own ? "Gehört dir. " : "") + BOAT_SIZE[kind] + ", " + (int) BOAT_KMH[kind] + " km/h";
            it.bar = Math.min(1f, BOAT_KMH[kind] / 120f);
        }
        MenuUi.open(m);
    }

    /** Eigenes Boot zum Händler holen (vorhandenes wird versetzt, sonst neu erzeugt). */
    private void fetchBoat(CityMap.PointOfInterest shop, int kind) {
        ch.blockcity.boats.Boat b = myBoats[kind];
        if (b != null && b.driver == world.player) { world.toast("Du sitzt schon in diesem Boot.", 3f, new Color(1f, 0.6f, 0.4f, 1)); return; }
        if (b != null) { b.removed = true; myBoats[kind] = null; }
        if (!findFreeSpot(shop.pos.x, shop.pos.z, true, kind == 3 ? 20f : 14f, spot)) { world.toast("Kein freier Platz im Wasser", 3f, new Color(1f, 0.5f, 0.4f, 1)); return; }
        myBoats[kind] = ch.blockcity.boats.Boat.create(world, kind, spot.x, spot.z, (float) Math.atan2(shop.pos.x - spot.x, shop.pos.z - spot.z));
        MenuUi.close();
        world.toast("Dein " + BOAT_NAMES[kind] + " liegt beim Händler im Wasser.", 4f, new Color(0.5f, 1f, 0.6f, 1));
    }

    private static final String[] AC_NAMES = {"Propellerflugzeug", "Kunstflugzeug", "Frachtjet", "Helikopter", "Transporthelikopter", "F-35 zum Festpreis*"};
    /** Der Festpreis der F-35. Er gilt genau so lange, bis jemand zahlen will. */
    private static final int FESTPREIS = 6000000;
    private static final int[] AC_PRICE = {120000, 180000, 600000, 400000, 650000, FESTPREIS};

    private void openPlaneShop(CityMap.PointOfInterest shop) {
        MenuPanel m = new MenuPanel(shop.name);
        m.text = "Jedes Flugzeug gibt es einmal. Gekaufte holst du hier kostenlos aufs Vorfeld.";
        for (int i = 0; i < AC_NAMES.length; i++) {
            final int kind = i;
            boolean own = (acMask & (1 << i)) != 0;
            MenuPanel.Item it = m.add(AC_NAMES[i], own ? "HERHOLEN" : MenuUi.chf(AC_PRICE[i]), pp -> { if (kind == 5 && !hatFlugzeug(5)) festpreis(shop, 0); else buyAircraft(shop, kind); });
            if (!own) MenuUi.priceTag(it, world.money, AC_PRICE[i]);
            it.sub = (own ? "Gehört dir. " : "") + (i == 5 ? "Nachbrenner, Kanone, Suchraketen. *Preis fix. Ehrenwort." : i >= 3 ? "Senkrechtstarter" : "Braucht eine Piste");
            it.bar = Math.min(1f, AC_PRICE[i] / 650000f);
        }
        MenuUi.open(m);
    }

    private final Vector3 spot = new Vector3();

    /** Freier Platz in der Nähe: Wasser (water=true) oder offene Fläche, ohne anderes Fahrzeug im Radius clear. */
    private boolean findFreeSpot(float x, float z, boolean water, float clear, Vector3 out) {
        for (float r = 8f; r <= (water ? 150f : 90f); r += 4f) {
            for (int k = 0; k < 16; k++) {
                float a = k * 0.3927f + r * 0.11f;
                float px = x + (float) Math.cos(a) * r, pz = z + (float) Math.sin(a) * r;
                boolean ok = true;
                for (int dx = -1; dx <= 1 && ok; dx++) for (int dz = -1; dz <= 1 && ok; dz++) {
                    byte t = world.city.tileAt(px + dx * clear * 0.5f, pz + dz * clear * 0.5f);
                    if (water ? t != CityMap.WATER : (t != CityMap.PLAZA && t != CityMap.VORFELD && t != CityMap.RUNWAY && t != CityMap.GRASS && t != CityMap.LOT)) ok = false;
                }
                if (!ok) continue;
                for (int i = 0; i < world.vehicles.size && ok; i++) {
                    ch.blockcity.entity.Vehicle v = world.vehicles.get(i);
                    float ddx = v.pos.x - px, ddz = v.pos.z - pz;
                    if (ddx * ddx + ddz * ddz < clear * clear) ok = false;
                }
                if (ok) { out.set(px, 0, pz); return true; }
            }
        }
        return false;
    }

    private void buyBoat(CityMap.PointOfInterest shop, int kind) {
        int price = BOAT_PRICE[kind];
        if (world.money < price) return;
        if ((boatMask & (1 << kind)) != 0) return;
        if (!findFreeSpot(shop.pos.x, shop.pos.z, true, kind == 3 ? 20f : 14f, spot)) { world.toast("Kein freier Platz im Wasser", 3f, new Color(1f, 0.5f, 0.4f, 1)); return; }
        if (!world.spendMoney(price, BOAT_NAMES[kind] + " gekauft")) return;
        boatMask |= 1 << kind;
        myBoats[kind] = ch.blockcity.boats.Boat.create(world, kind, spot.x, spot.z, (float) Math.atan2(shop.pos.x - spot.x, shop.pos.z - spot.z));
        MenuUi.close();
        world.toast("Dein " + BOAT_NAMES[kind] + " liegt im Wasser beim Händler!", 4f, new Color(0.5f, 1f, 0.6f, 1));
        ch.blockcity.economy.SaveSystem ss = ch.blockcity.economy.SaveSystem.get(world);
        if (ss != null) ss.save();
    }

    /** Gekaufte Flugzeuge/Helis (Bit = Index in AC_NAMES), gespeichert. */
    public int acMask;
    private final ch.blockcity.entity.Vehicle[] myAc = new ch.blockcity.entity.Vehicle[6];

    /** Kaufen oder (wenn schon gekauft) kostenlos aufs Vorfeld holen. */
    /** F-35 kaufen. Runde 0 ist der Festpreis, danach wird es jedes Mal teurer. */
    private void festpreis(CityMap.PointOfInterest shop, int runde) {
        MenuPanel m = new MenuPanel(runde == 0 ? "F-35 zum Festpreis" : runde == 1 ? "Ein kleines Missverständnis" : "Nachverhandlung Nummer " + (runde - 1));
        int preis = runde == 0 ? FESTPREIS : FESTPREIS + 1300000 + (runde - 1) * 100000;
        String[] t = {"Tarnkappenjet mit Nachbrenner, Kanone und Suchraketen. " + MenuUi.chf(FESTPREIS) + ", und das ist ein Festpreis. Fix. In Stein gemeisselt.",
                "Der Festpreis war leider ein Missverständnis. Teuerung, Rohstoffe, und der Stein war nur Sandstein. Neu sind es " + MenuUi.chf(preis) + ".",
                "Wir haben hart verhandelt. Die Sitzung mit Gipfeli hat " + MenuUi.chf(100000) + " gekostet, die sind jetzt auch drin.",
                "Gute Nachricht: Wir haben ein Gutachten zum Festpreis. Schlechte Nachricht: Das Gutachten hatte auch einen Festpreis.",
                "Sie könnten auch einfach drei Viertel eines Jets nehmen. Fliegen tut der halt nicht so gut.", "Bitte hören Sie auf zu verhandeln. Es wird nur schlimmer."};
        m.text = t[Math.min(runde, t.length - 1)];
        MenuPanel.Item it = m.add(runde == 0 ? "Zum Festpreis kaufen" : "Zähneknirschend zahlen", MenuUi.chf(preis), pp -> { if (runde == 0) festpreis(shop, 1); else { jetPreis = preis; buyAircraft(shop, 5); } });
        MenuUi.priceTag(it, world.money, preis);
        if (runde > 0 && runde < t.length - 1) m.add("Nachverhandeln", null, pp -> festpreis(shop, runde + 1));
        m.add("Doch lieber ein Töffli", null, pp -> MenuUi.close());
        MenuUi.open(m);
    }
    private int jetPreis = FESTPREIS + 1300000;
    /** Test: durch alle Runden kaufen. */
    public void jetKaufen(CityMap.PointOfInterest shop) { festpreis(shop, 0); }
    public static final int FLUGZEUGE = 6;
    public ch.blockcity.entity.Vehicle flugzeug(int i) { ch.blockcity.entity.Vehicle v = myAc[i]; return v == null || v.removed || v.exploded ? null : v; }
    /** Bringt ein gekauftes Flugzeug auf die nächste freie Fläche bei mir. */
    /** Herbringen kostet ein halbes Prozent vom Preis, beim Händler steht es gratis. */
    public static int flugzeugBringen(int kind) { return Math.max(500, Math.min(20000, AC_PRICE[kind] / 200)); }
    public String flugzeugHolen(int kind) {
        if (!hatFlugzeug(kind)) return "GEHÖRT DIR NOCH NICHT"; if (world.player.vehicle != null) return "STEIG ZUERST AUS"; if (world.city.fremd != null || world.city.innen != null && world.city.innen.drin(world.player.pos)) return "GEH ZUERST HINAUS"; if (world.player.pos.y > 6) return "HIER OBEN IST KEIN PLATZ";
        if (!findFreeSpot(world.player.pos.x, world.player.pos.z, false, kind == 2 ? 26 : 18, spot)) return "KEIN PLATZ HIER. GEH ZU EINER WIESE ODER ZUM FLUGHAFEN"; if (!world.spendMoney(flugzeugBringen(kind), "Flugzeug gebracht")) return "ZU WENIG GELD"; if (myAc[kind] != null) myAc[kind].removed = true; hinstellen(kind); return ch.blockcity.politik.Politik.klein(flugzeugName(kind)).toUpperCase(java.util.Locale.ROOT) + " STEHT " + Math.round(spot.dst(world.player.pos)) + " M NEBEN DIR";
    }
    /** Stellt meine F-35 an einen festen Ort, zum Beispiel aufs Trägerdeck. */
    public void jetHier(float x, float y, float z) { if (myAc[5] != null) myAc[5].removed = true; var a = ch.blockcity.aircraft.Airplane.create(world, ch.blockcity.aircraft.Airplane.F35, x, z, (float) Math.PI / 2); a.pos.y = y + a.gearH; myAc[5] = a; }
    public void debugJet() { festpreis(world.city.nearestPoi("plane_shop", world.player.pos), 0); }

    private void hinstellen(int kind) {
        float yaw = (float) Math.PI / 2f;
        ch.blockcity.entity.Vehicle v;
        switch (kind) {
            case 0: v = ch.blockcity.aircraft.Airplane.create(world, ch.blockcity.aircraft.Airplane.PROP, spot.x, spot.z, yaw); break;
            case 1: v = ch.blockcity.aircraft.Airplane.create(world, ch.blockcity.aircraft.Airplane.STUNT, spot.x, spot.z, yaw); break;
            case 2: v = ch.blockcity.aircraft.Airplane.create(world, ch.blockcity.aircraft.Airplane.JET, spot.x, spot.z, yaw); break;
            case 5: v = ch.blockcity.aircraft.Airplane.create(world, ch.blockcity.aircraft.Airplane.F35, spot.x, spot.z, yaw); break;
            default: v = ch.blockcity.aircraft.Helicopter.create(world, kind == 4, spot.x, 0f, spot.z, yaw); break;
        }
        myAc[kind] = v; var g = ch.blockcity.nav.Navigator.get(world); if (g != null && spot.dst2(world.player.pos) > 100) g.setWaypoint(spot.x, spot.z, flugzeugName(kind)); // so finde ich es sofort
    }
    private void buyAircraft(CityMap.PointOfInterest shop, int kind) {
        int price = kind == 5 ? jetPreis : AC_PRICE[kind];
        boolean own = (acMask & (1 << kind)) != 0;
        if (!own && world.money < price) return;
        ch.blockcity.entity.Vehicle old = myAc[kind];
        if (own && old != null && old.driver == world.player) { world.toast("Du sitzt schon drin.", 3f, new Color(1f, 0.6f, 0.4f, 1)); return; }
        if (old != null) { old.removed = true; myAc[kind] = null; }
        float clear = kind == 2 ? 26f : 18f;
        if (!findFreeSpot(shop.pos.x, shop.pos.z, false, clear, spot)) { world.toast("Kein freier Platz auf dem Vorfeld", 3f, new Color(1f, 0.5f, 0.4f, 1)); return; }
        if (!own) {
            if (!world.spendMoney(price, AC_NAMES[kind] + " gekauft")) return;
            acMask |= 1 << kind;
            ch.blockcity.economy.SaveSystem ss = ch.blockcity.economy.SaveSystem.get(world);
            if (ss != null) ss.save();
        }
        hinstellen(kind);
        MenuUi.close();
        if (kind == 5) world.toast(own ? "Deine F-35 steht bereit. Das Software Update folgt später." : "Deine F-35 steht auf dem Vorfeld! Lärmschutz, Hangar und Software werden separat verrechnet.", 6f, new Color(0.5f, 1f, 0.6f, 1));
        else world.toast("Dein " + AC_NAMES[kind] + " steht auf dem Vorfeld!", 4f, new Color(0.5f, 1f, 0.6f, 1));
    }

    /** Kräftigste (gesättigtste) Lackfarbe des Typs, sonst Grau. */
    private static Color swatchOf(VehicleType t) {
        Color best = null; float bs = -1f;
        if (t.paints != null) for (Color c : t.paints) {
            if (c == null) continue;
            float sat = Math.max(c.r, Math.max(c.g, c.b)) - Math.min(c.r, Math.min(c.g, c.b));
            if (sat > bs) { bs = sat; best = c; }
        }
        return best != null && bs > 0.12f ? best : Color.GRAY;
    }

    private void openColorMenu(CityMap.PointOfInterest shop, VehicleType t) {
        MenuPanel m = new MenuPanel(t.displayName);
        int sp = shopPrice(t.price);
        m.text = "Welche Farbe? Preis: " + MenuUi.chf(sp);
        for (int i = 0; i < CAR_COLORS.length; i++) {
            Color c = CAR_COLORS[i];
            MenuPanel.Item it = m.add(PAL_NAMES[i], MenuUi.chf(sp), pp -> buyCar(shop, t, c));
            it.swatch = c;
            MenuUi.priceTag(it, world.money, sp);
        }
        m.add("Zurück", null, pp -> openCarShop(shop));
        MenuUi.open(m);
    }

    /** Fuer Handy-App: Farbpalette der Autos. */
    public static int colorCount() { return CAR_COLORS.length; }
    public static Color carColor(int i) { return CAR_COLORS[i]; }
    public static String colorName(int i) { return PAL_NAMES[i]; }
    /** Fuer Handy-App: gekauftes Auto in den Besitz aufnehmen. */
    public void registerCar(Car car, Color c) {
        car.trafficOwned = false;
        myCars.add(car); myPaint.add(Color.rgba8888(c));
    }
    /** Jaehrliche Einnahmen pro Minute aus Immobilien. */
    public int incomePerMinute() { return income(); }

    /** Debug: Besitzauto weit weg parken. */
    public void debugOwnCar(String id, float x, float z) {
        Car car = VehicleFactory.create(world, id, x, z, 0f, Color.RED);
        car.trafficOwned = false;
        myCars.add(car); myPaint.add(Color.rgba8888(Color.RED));
    }

    private void buyCar(CityMap.PointOfInterest shop, VehicleType t, Color c) {
        if (buyVehicle(t, c, shop.pos.x, shop.pos.z, shopPrice(t.price)) != null)
            world.toast("Dein neuer " + t.displayName + " steht neben dem Händler. Er gehört zu deiner Garage.", 4f, new Color(0.5f, 1f, 0.6f, 1));
    }

    /** Kauft ein Auto/Töff (ohne Shop-POI nutzbar): bezahlt, spawnt es an der nächsten Strasse zu (x,z), speichert. Null wenn zu wenig Geld. */
    public Car buyVehicle(VehicleType t, Color c, float x, float z) { return buyVehicle(t, c, x, z, t.price); }

    public Car buyVehicle(VehicleType t, Color c, float x, float z, int price) {
        ch.blockcity.home.HomeSystem hs = ch.blockcity.home.HomeSystem.get(world);
        boolean garaged = hs != null;
        if (garaged && hs.freeSlots() <= 0) {
            world.toast("Kein Garagenplatz frei. Verkauf ein Auto (Handy, KAUFEN) oder kauf ein grösseres Haus.", 4f, new Color(1f, 0.6f, 0.4f, 1));
            return null;
        }
        if (!world.spendMoney(price, t.displayName + " gekauft")) return null;
        Places.nearestRoad(world.city, x, z, tmp);
        Car car = VehicleFactory.create(world, t.id, tmp.x, tmp.z, Places.roadYaw(world.city, tmp.x, tmp.z), c);
        car.trafficOwned = false;
        myCars.add(car); myPaint.add(Color.rgba8888(c));
        if (garaged) hs.addCar(t.id, Color.rgba8888(c), car);
        MenuUi.close();
        SaveSystem s = SaveSystem.get(world);
        if (s != null) s.save();
        return car;
    }

    // ---------- Kleider ----------
    private static final int CLOTHES_PRICE = 80;

    /** Tankstellen-Shop: Essen gibt Gesundheit (teurer als im Spital, dafür auch während einer Fahndung). */
    private static final String[] SNACKS = {"Sandwich", "Kebab-Menü", "Energydrink und Riegel"};
    private static final int[] SNACK_PCT = {25, 60, 100}, SNACK_PRICE = {40, 100, 150};

    private void openGasStation(CityMap.PointOfInterest shop) {
        MenuPanel m = new MenuPanel(shop.name);
        int hp = Math.round(world.player.health * 100f / Math.max(1f, world.player.maxHealth));
        m.text = "Kein Benzin nötig, aber Hunger? Essen gibt Gesundheit. Du hast " + hp + " %. Im Spital ist Heilen günstiger, aber nur ohne Fahndung.";
        for (int i = 0; i < SNACKS.length; i++) {
            final int k = i;
            m.add(SNACKS[i] + "  +" + SNACK_PCT[i] + " %", MenuUi.chf(SNACK_PRICE[i]), pp -> {
                ch.blockcity.entity.Player pl = world.player;
                if (pl.health >= pl.maxHealth - 0.5f) { world.toast("Du bist schon gesund", 2f); return; }
                if (!world.spendMoney(SNACK_PRICE[k], SNACKS[k])) return;
                pl.health = Math.min(pl.maxHealth, pl.health + pl.maxHealth * SNACK_PCT[k] / 100f);
                openGasStation(shop);
            });
        }
        MenuUi.open(m);
    }

    private void openClothes(CityMap.PointOfInterest shop) {
        MenuPanel m = new MenuPanel(shop.name);
        m.text = "Neue Kleider, neues Leben. Jedes Teil kostet " + MenuUi.chf(CLOTHES_PRICE) + ".";
        m.add("Oberteil wählen", null, pp -> openPalette(shop, true));
        m.add("Hose wählen", null, pp -> openPalette(shop, false));
        m.add("Hut wählen", null, pp -> openAcc(shop, true));
        m.add("Brille wählen", null, pp -> openAcc(shop, false));
        m.add("Zurück zum Standard", "gratis", pp -> {
            shirt = 0; pants = 0;
            world.player.setColors(new Color(0.9f, 0.9f, 0.95f, 1), new Color(0.15f, 0.25f, 0.55f, 1), null);
            world.toast("Wieder im Standard-Outfit.", 2f);
        });
        MenuUi.open(m);
    }

    private void openPalette(CityMap.PointOfInterest shop, boolean top) {
        MenuPanel m = new MenuPanel(top ? "Oberteile" : "Hosen");
        for (int i = 0; i < PAL_SHIRT.length; i++) {
            Color c = PAL_SHIRT[i];
            MenuPanel.Item it = m.add(PAL_NAMES[i], MenuUi.chf(CLOTHES_PRICE), pp -> {
                if ((top ? shirt : pants) == Color.rgba8888(c)) return;
                if (!world.spendMoney(CLOTHES_PRICE, "Kleider")) return;
                if (top) { shirt = Color.rgba8888(c); world.player.setColors(c, null, null); }
                else { pants = Color.rgba8888(c); world.player.setColors(null, c, null); }
                openPalette(shop, top);
            });
            it.swatch = c;
            it.owned = (top ? shirt : pants) == Color.rgba8888(c); it.highlight = it.owned;
            if (!it.owned) MenuUi.priceTag(it, world.money, CLOTHES_PRICE);
        }
        m.add("Zurück", null, pp -> openClothes(shop));
        MenuUi.open(m);
    }

    // ---------- Bank ----------
    private void openBank(CityMap.PointOfInterest shop) {
        MenuPanel m = new MenuPanel(shop.name);
        m.text = "Guthaben auf dem Konto: " + MenuUi.chf(bank) + ". Zins: " + Markt.prozent(Markt.get(world).sparzins()) + " im Jahr, eine Minute ist ein Monat. Eigene Beträge und Kredite: Handy, BANK.";
        MenuUi.priceTag(m.add("1'000 CHF einzahlen", null, pp -> { if (world.money >= 1000) { world.money -= 1000; bank += 1000; openBank(shop); } }), world.money, 1000);
        MenuUi.priceTag(m.add("10'000 CHF einzahlen", null, pp -> { if (world.money >= 10000) { world.money -= 10000; bank += 10000; openBank(shop); } }), world.money, 10000);
        m.add("Alles einzahlen", null, pp -> { int g = (int) Math.min(world.money, (long) GameWorld.MAX_GELD - bank); bank += g; world.money -= g; openBank(shop); });
        m.add("Alles abheben", MenuUi.chf(bank), pp -> { int g = (int) Math.min(bank, (long) GameWorld.MAX_GELD - world.money); world.money += g; bank -= g; openBank(shop); });
        MenuUi.open(m);
    }

    // ---------- Immobilien ----------
    private void openProperty(Prop p) {
        boolean has = owned.contains(p.id);
        MenuPanel m = new MenuPanel(p.name);
        m.text = p.desc + "\nEinnahmen: " + MenuUi.chf(p.income) + " pro Minute, automatisch.";
        if (!has) {
            MenuPanel.Item it = m.add("Kaufen", MenuUi.chf(p.price), pp -> {
                Grundbuch g = Grundbuch.get(world);
                if (!g.kaufen(g.am(p.poi))) return;
                SaveSystem s = SaveSystem.get(world);
                if (s != null) s.save();
                MenuUi.close();
            });
            MenuUi.priceTag(it, world.money, p.price);
        } else {
            m.add("Verkaufen (70%)", MenuUi.chf(p.price * 7 / 10), pp -> {
                owned.remove(p.id);
                world.addMoney(p.price * 7 / 10, p.name + " verkauft");
                MenuUi.close();
            });
            MenuPanel.Item ow = m.add("Dir gehört dieser Laden", null, null); ow.highlight = true; ow.owned = true;
        }
        MenuUi.open(m);
    }

    // ---------- 3D ----------
    /** Nur eigene und käufliche Liegenschaften behalten ihre Säule über der Haustür, damit ich sie von weitem finde. */
    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        if (w.city.innen != null && w.city.innen.drin(w.player.pos)) return;
        for (Prop pr : props) {
            float dx = pr.poi.pos.x - w.player.pos.x, dz = pr.poi.pos.z - w.player.pos.z, d = dx * dx + dz * dz;
            if (d > 220f * 220f || d < 100f) continue;
            if (owned.contains(pr.id)) tint.set(0.3f, 1f, 0.5f, 1); else tint.set(1f, 0.6f, 0.2f, 1);
            MarkerRenderer.get().pillar(ctx, pr.poi.pos.x, 0f, pr.poi.pos.z, 0.5f, 24f, tint);
        }
    }
}
