package ch.blockcity.home;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.economy.SaveSystem;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Places;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.vehicles.VehicleFactory;
import ch.blockcity.vehicles.VehicleType;
import ch.blockcity.weather.WeatherSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Safehouses (POI "home") mit Garage: Speichern, Schlafen, Garderobe, Autos parken (max. 4 pro Garage).
 * Daten in Preferences "blockcity-save" (Schlüssel home_*).
 */
public class HomeSystem implements GameSystem {
    static final float ZONE = 4.5f, GARAGE_R = 5f, STORE_R = 8f;
    /** Maximale Garagenplätze eines Hauses (Arraygrösse). Jedes Haus hat eigene Plätze (cap). */
    public static final int MAXCAP = 24, WARD = 10;

    public static final class Home {
        public final String id, name, desc; public final int price, cap; final float fx, fz; final int side;
        /** Zelle auf den äusseren Inseln, 0 = Anteil der Hauptinsel (fx, fz). */
        int cx, cz;
        public boolean owned;
        public CityMap.PointOfInterest poi;
        public final Vector3 garage = new Vector3();
        float garageYaw;
        // Autos dieses Hauses: in der Garage (gLive == null) oder unterwegs (gLive = Auto in der Welt)
        public final String[] gType = new String[MAXCAP];
        public final int[] gPaint = new int[MAXCAP];
        public final float[] gHp = new float[MAXCAP];
        final String[] gTune = new String[MAXCAP];
        /** Gestohlen: gehört mir, bringt beim Verkauf aber nichts. */
        public final boolean[] gHeiss = new boolean[MAXCAP];
        public final Car[] gLive = new Car[MAXCAP];
        /** Autos, die gerade sichtbar auf ihrem Platz stehen (Hof oder Tiefgarage). */
        final Car[] steht = new Car[MAXCAP];
        public boolean tief() { return spec != null && spec.tief(); }
        public int count;
        // Gebäude (null = kein Platz gefunden, dann nur Eingang am Strassenrand)
        HouseBuilder.Spec spec;
        float ox, oy, oz;
        com.badlogic.gdx.graphics.g3d.Model model;
        com.badlogic.gdx.graphics.g3d.ModelInstance inst, roofInst;
        final Vector3 center = new Vector3();
        /** Gewählter Einrichtungsstil und das Modell dazu, das ich erst in der Nähe baue. */
        int stil;
        com.badlogic.gdx.graphics.g3d.Model moebel;
        com.badlogic.gdx.graphics.g3d.ModelInstance moebelInst;
        Home(String id, String name, String desc, int price, int cap, float fx, float fz, int side) {
            this.id = id; this.name = name; this.desc = desc; this.price = price; this.cap = cap; this.fx = fx; this.fz = fz; this.side = side;
        }
        Home(String id, String name, String desc, int price, int cap, int cx, int cz) { this(id, name, desc, price, cap, 0, 0, 0); this.cx = cx; this.cz = cz; }
    }

    public final Home[] homes = {
            new Home("start", "Startwohnung", "Kleine Einzimmerwohnung, dein erstes Zuhause.", 0, 3, 0, 0, 0),
            new Home("beach", "Strandhaus", "Holzhaus am Sand. Das Meeresrauschen ist inklusive.", 45000, 2, 0.5f, 0.88f, Places.N),
            new Home("penthouse", "Stadthaus Zentrum", "Modernes Haus mit zwei Etagen mitten in der Stadt.", 160000, 3, 0.40f, 0.44f, Places.E),
            new Home("villa", "Villa Sonnenhügel", "Grosser Garten, grosse Garage, grosse Rechnung.", 90000, 4, 0.85f, 0.22f, Places.S),
            new Home("estate", "Anwesen am See", "Das grösste Haus der Stadt mit Garage für sechs Autos.", 320000, 6, 0.18f, 0.62f, Places.W),
            // Neue Häuser nur hinten anhängen, die Garagen speichere ich nach Nummer
            new Home("seeburg", "Kapitänshaus Seeburg", "Kalkwände, blaue Läden und das Meer vor der Nase.", 75000, 2, 640, 200),
            new Home("tannfels", "Chalet Tannfels", "Viel Holz, viel Ruhe, gleich unter dem Tannhorn.", 65000, 2, 590, 440),
            new Home("eisenau", "Backsteinhaus Eisenau", "Günstig, solide und mit Platz für drei Autos.", 38000, 3, 470, 630),
            new Home("kornried", "Bauernhaus Kornried", "Die alte Scheune fasst fünf Autos.", 82000, 5, 660, 660),
            new Home("westfeld", "Fliegerhaus Westfeld", "Fünf Minuten zu Fuss bis zur Startbahn.", 56000, 2, 160, 690),
            new Home("hochwil", "Stadtvilla Hochwil", "Zwei Etagen zwischen den Hochhäusern.", 240000, 4, 830, 215),
            new Home("schneehorn", "Berghaus Schneehorn", "Morgens Schnee vor dem Fenster, abends Fondue.", 110000, 3, 812, 470),
            new Home("kurvental", "Rennfahrervilla Kurvental", "Direkt an der Strecke, mit Pool und sechs Garagenplätzen.", 380000, 6, 640, 806),
            new Home("palmenhain", "Ferienhaus Palmenhain", "Pool, Palmen und sonst nichts zu tun.", 130000, 3, 400, 415),
            // Ab hier Version 3.3. Diese Häuser baue ich erst nach allen anderen Orten (neueHaeuser), damit nichts verrutscht
            new Home("nord", "Ferienhüsli Waldinsel", "Klein, rot und ganz oben auf der Karte.", 28000, 1, 96, 118),
            new Home("hafen", "Loft Kornried", "Früher eine Werkstatt, heute zwei Parkplätze vor der Tür.", 52000, 2, 680, 640),
            new Home("rebhaus", "Rebhaus Seeburg", "Eigene Reben, eigener Wein, eigene Tiefgarage für fünf Autos.", 290000, 5, 650, 150),
            new Home("seeblick", "Villa Seeblick", "Das Obergeschoss schwebt über dem Pool. Tiefgarage für sieben Autos.", 650000, 7, 575, 245),
            new Home("residenz", "Residenz Sonnenhof", "Zwei Flügel, ein Hof mit Brunnen und zehn Garagenplätze.", 1200000, 10, 700, 700),
            new Home("turm", "Turmvilla Tannhorn", "Ein runder Turm mit Blick auf die Berge. Acht Autos passen darunter.", 1900000, 8, 640, 420),
            new Home("terrassen", "Terrassenhaus Hochwil", "Drei Etagen mit Dachgärten und Pool ganz oben. Zwölf Autos.", 2900000, 12, 830, 240),
            new Home("rund", "Rundbau Palmenhain", "Kein einziges Eck von aussen. Zwölf Autos in der Tiefgarage.", 4200000, 12, 430, 640),
            new Home("schloss", "Schlössli Falkenberg", "Vier Türme, ein Tor mit Zinnen und Platz für sechzehn Autos.", 6500000, 16, 240, 560),
            new Home("klippe", "Falkenhorst", "Die teuerste Villa der Karte, auf dem Felsen über dem Meer. Zwanzig Garagenplätze, Landeplatz und ein Geheimnis im Keller.", 12000000, 20, 0, 0),
    };

    private final GameWorld world;
    private final Vector3 tmp = new Vector3();
    private final Color tint = new Color();
    private Vehicle prev;
    private final int[] shirts = new int[WARD], pants = new int[WARD];
    private int nShirts, nPants;
    /** Hinweis für das HUD (null = keiner). */
    public String hint;

    /** Anzahl gekaufter Safehouses (ohne Startwohnung). */
    public int boughtCount() { int n = 0; for (int i = 1; i < homes.length; i++) if (homes[i].owned) n++; return n; }

    /** Bin ich gerade in einem meiner Häuser? */
    public static boolean daheim(GameWorld w) {
        HomeSystem s = get(w);
        if (s != null) for (Home h : s.homes) if (h.roofInst != null && s.inside(h, w.player.pos)) return true;
        return false;
    }
    public static HomeSystem get(GameWorld w) { return w.system(HomeSystem.class); }

    public HomeSystem(GameWorld w) {
        this.world = w;
        CityMap city = w.city;

        for (int i = 0; i < ALT; i++) bauen(homes[i]);
        homes[0].owned = true;
        try { load(); } catch (Throwable t) { /* kaputte Daten ignorieren */ }
        for (Home h : homes) refreshPoi(h);
        Home sh = lastHome >= 0 && lastHome < ALT && homes[lastHome].owned ? homes[lastHome] : homes[0];
        spawnAt(sh);
    }

    /** So viele Häuser gab es bis Version 3.2. */
    private static final int ALT = 14;

    /** Die Häuser aus Version 3.3, sobald alle anderen Orte stehen. */
    public void neueHaeuser() {
        if (System.getenv("OHNE33") != null) return;
        for (int i = ALT; i < homes.length; i++) { bauen(homes[i]); refreshPoi(homes[i]); }
        if (lastHome >= ALT && lastHome < homes.length && homes[lastHome].owned) spawnAt(homes[lastHome]);
    }

    private void bauen(Home h) {
        CityMap city = world.city;
        float[] o = new float[2];
        if (h.id.equals("start")) Places.nearestWalkable(city, city.playerSpawn.x - 14f, city.playerSpawn.z, tmp);
        else if (h.cx > 0) Places.nearestWalkable(city, CityMap.cellCenter(h.cx), CityMap.cellCenter(h.cz), tmp);
        else if (h.fx > 0) Places.blockSide(city, h.fx, h.fz, h.side, tmp);
        HouseBuilder.Spec sp = HouseBuilder.spec(h.id);
        sp.plaetze = h.cap;
        boolean klippe = h.id.equals("klippe"), da = klippe;
        if (klippe) { o[0] = (ch.blockcity.city.Klippe.LX + sp.cells * .5f) * CityMap.CELL; o[1] = (ch.blockcity.city.Klippe.LZ + sp.cells * .5f) * CityMap.CELL; }
        else if (ch.blockcity.minigames.Sites.find(city, tmp.x, tmp.z, sp.cells, sp.cells, 1, 140, -1, o)) { ch.blockcity.minigames.Sites.belegen(city, o, sp.cells, sp.cells, false); da = true; }
        if (da) {
            h.spec = sp; h.ox = o[0]; h.oz = o[1];
            h.oy = klippe ? ch.blockcity.city.Klippe.H : ch.blockcity.minigames.Sites.ground(world, h.ox, h.oz);
            h.model = HouseBuilder.build(sp);
            h.inst = ch.blockcity.render.Glanz.stadtscheiben(new com.badlogic.gdx.graphics.g3d.ModelInstance(h.model));
            h.inst.transform.setToTranslation(h.ox, h.oy, h.oz);
            h.roofInst = ch.blockcity.render.Glanz.stadtscheiben(new com.badlogic.gdx.graphics.g3d.ModelInstance(HouseBuilder.buildRoof(sp)));
            h.roofInst.transform.setToTranslation(h.ox, h.oy, h.oz);
            HouseBuilder.colliders(city, sp, h.ox, h.oy, h.oz);
            h.center.set(h.ox, h.oy, h.oz);
            if (ch.blockcity.debug.TestScenario.env() != null) System.out.println("[HOME] " + h.id + " cell " + CityMap.cellOf(h.ox) + "," + CityMap.cellOf(h.oz)); // [DEBUG]
            tmp.set(h.ox + sp.doorX(), h.oy, h.oz + sp.zf() - 1.4f);
            h.garage.set(h.ox + (sp.tief() ? sp.garX() : (sp.platzX(0) + sp.platzX(Math.min(1, sp.plaetze - 1))) / 2), h.oy, h.oz + sp.zf() - 3.4f);
            h.garageYaw = MathUtils.PI; // die Einfahrt zeigt nach -Z
        } else if (ch.blockcity.debug.TestScenario.env() != null) System.out.println("[HOME] " + h.id + " KEIN PLATZ"); // [DEBUG]
        h.poi = new CityMap.PointOfInterest("home", h.name, tmp.x, tmp.z);
        city.pois.add(h.poi);
        if (h.spec == null) {
            Places.nearestRoad(city, tmp.x, tmp.z, h.garage);
            h.garageYaw = Places.roadYaw(city, h.garage.x, h.garage.z);
        }
    }

    private Home falkenhorst() { return homes[homes.length - 1]; }
    public boolean hatFalkenhorst() { return falkenhorst().owned; }
    /** Platz des Fluganzugs in der Halle. */
    public boolean anzugplatz(Vector3 o) {
        Home h = falkenhorst();
        if (h.spec == null || etage == null || etage.art != Etagen.LABOR) return false;
        float[] a = Etagen.anzug(etage);
        o.set(h.ox + a[0], h.oy + etage.y + .14f, h.oz + a[1]);
        return true;
    }

    // ---------- Etagen ----------
    /** Haus und Etage, in der ich gerade bin, sonst null. */
    private Home haus;
    private Etagen.Etage etage;
    private com.badlogic.gdx.graphics.g3d.Model raumModell;
    private com.badlogic.gdx.graphics.g3d.ModelInstance raumBild;
    public boolean aufEtage() { return etage != null; }

    private void etageVerlassen() {
        etage = null; haus = null; raumBild = null; world.city.etage = null;
        if (unten == null) world.city.keller = null;
        if (raumModell != null) { raumModell.dispose(); raumModell = null; }
    }
    /** Mit dem Lift auf eine Etage, null = Erdgeschoss. */
    private void fahren(Home h, Etagen.Etage e) {
        if (world.player.vehicle != null) return;
        if (unten != null) hinauf(world, false);
        etageVerlassen();
        com.badlogic.gdx.math.Vector3 p = world.player.pos;
        float yaw = 0;
        if (e == null) p.set(h.ox + Etagen.liftX(h.spec), h.oy + .1f, h.oz + Etagen.liftZ(h.spec) + .5f);
        else if (e.art == Etagen.OFFEN) { boolean turm = h.spec.form == 3 || h.spec.form == 6; p.set(h.ox + e.lx, h.oy + e.y + .1f, h.oz + e.lz - (turm ? 0 : .8f)); yaw = MathUtils.PI; }
        else {
            com.badlogic.gdx.utils.FloatArray fest = new com.badlogic.gdx.utils.FloatArray();
            raumModell = Etagen.bauen(h.spec, e, h.stil, fest);
            raumBild = new com.badlogic.gdx.graphics.g3d.ModelInstance(raumModell);
            raumBild.transform.setToTranslation(h.ox + e.x, h.oy + e.y, h.oz + e.z);
            CityMap.Keller r = Etagen.raum(e, h.ox, h.oy, h.oz, fest);
            if (e.art == Etagen.LABOR) world.city.keller = r; else world.city.etage = r;
            haus = h; etage = e;
            p.set(h.ox + e.lx + 1.15f, h.oy + e.y + .02f, h.oz + e.lz); yaw = MathUtils.HALF_PI;
        }
        world.player.vel.setZero(); world.player.yaw = world.camera.yaw = yaw;
        world.camera.snapTo(world);
        AudioSystem.play(world, "tuer_auf", 1);
        MenuUi.close();
    }
    /** Wohin mit dem Lift? jetzt = wo ich gerade stehe. */
    private void openLift(Home h, Object jetzt) {
        Etagen.Etage[] l = Etagen.liste(h.spec);
        if (l.length == 1 && !h.tief()) { fahren(h, jetzt == l[0] ? null : l[0]); return; } // nur zwei Halte, da frage ich nicht
        MenuPanel m = new MenuPanel("Lift " + h.name);
        m.text = "Wohin?";
        for (int i = l.length - 1; i >= 0; i--) { Etagen.Etage e = l[i]; if (e.art != Etagen.LABOR) lifthalt(m, e.name, jetzt == e, () -> fahren(h, e)); }
        lifthalt(m, "Erdgeschoss", jetzt == null, () -> fahren(h, null));
        if (h.tief()) lifthalt(m, "Tiefgarage", jetzt == h, () -> { etageVerlassen(); hinunter(h); });
        for (Etagen.Etage e : l) if (e.art == Etagen.LABOR) lifthalt(m, e.name, jetzt == e, () -> fahren(h, e));
        m.add("Bleiben", null, pp -> MenuUi.close());
        MenuUi.open(m);
    }
    private static void lifthalt(MenuPanel m, String name, boolean hier, Runnable r) { MenuPanel.Item it = m.add(name, hier ? "hier" : null, pp -> r.run()); it.enabled = !hier; }
    private boolean tippe(GameWorld w, String knopf, String text) {
        w.player.claimAction(knopf); hint = text;
        if (!w.controls.actionPressed) return false;
        w.controls.actionPressed = false;
        return true;
    }
    /** Solange ich in einem Zimmer oben oder im Labor bin. */
    private boolean etagenlauf(GameWorld w) {
        if (etage == null) return false;
        Vector3 p = w.player.pos; Home h = haus; Etagen.Etage e = etage;
        CityMap.Keller k = e.art == Etagen.LABOR ? w.city.keller : w.city.etage;
        if (w.player.dead || w.player.vehicle != null || k == null || !k.drin(p) || p.y < k.y - .7f) { etageVerlassen(); return false; }
        if (MenuUi.isOpen()) return true;
        float x = p.x - h.ox, z = p.z - h.oz;
        if (nahe(x, z, e.lx, e.lz, 1.5f)) { if (tippe(w, "LIFT", "Tippe: Lift")) openLift(h, e); }
        else if (!Float.isNaN(e.bx) && nahe(x, z, e.bx, e.bz, 2)) { if (tippe(w, "SCHLAFEN", "Tippe: Schlafen (6 Stunden)")) sleep(); }
        else if (e.art == Etagen.LABOR && nahe(x, z, Etagen.schacht(e)[0], Etagen.schacht(e)[1], 1.8f)) {
            if (!ch.blockcity.world.Falke.an) hint = "Startschacht: nur mit dem Fluganzug";
            else if (tippe(w, "START", "Tippe: Start aus dem Berg")) { float hl = h.spec.lot() / 2; etageVerlassen(); ch.blockcity.world.Falke.starten(w, h.ox - hl + 9, h.oy, h.oz - hl + 10); }
        } else if (e.art == Etagen.LABOR) hint = "Labor im Felsen";
        return true;
    }
    private static boolean nahe(float x, float z, float a, float b, float r) { return (x - a) * (x - a) + (z - b) * (z - b) < r * r; }
    /** Lift im Erdgeschoss und auf Dächern und Türmen. */
    private boolean lifte(GameWorld w) {
        Vector3 p = w.player.pos;
        for (Home h : homes) {
            if (h.spec == null || h.center.dst2(p) > 60 * 60) continue;
            Etagen.Etage[] l = Etagen.liste(h.spec);
            if (l.length == 0) continue;
            float x = p.x - h.ox, z = p.z - h.oz, y = p.y - h.oy;
            if (Math.abs(y) < 1 && nahe(x, z, Etagen.liftX(h.spec), Etagen.liftZ(h.spec), 1.15f)) { if (tippe(w, "LIFT", h.owned ? "Tippe: Lift nach oben" : "Das Haus gehört dir noch nicht")) { if (h.owned) openLift(h, null); else openHome(h); } return true; }
            for (Etagen.Etage e : l) if (e.art == Etagen.OFFEN && Math.abs(y - e.y) < 1.2f && nahe(x, z, e.lx, e.lz, 1.6f)) { if (tippe(w, "LIFT", h.owned ? "Tippe: Lift" : "Privat")) if (h.owned) openLift(h, e); return true; }
        }
        return false;
    }

    // ---------- Tor am Falkenhorst ----------
    private float tor;
    private com.badlogic.gdx.graphics.g3d.ModelInstance fluegel;
    private void torBewegen(GameWorld w, float dt) {
        Home h = falkenhorst();
        if (h.spec == null) return;
        float dx = w.player.pos.x - h.ox - h.spec.garX(), dz = w.player.pos.z - h.oz + h.spec.lot() / 2 - Villen.TOR_Z, d = dx * dx + dz * dz;
        boolean auf = unten != h && d < 30 * 30;
        if (auf && tor == 0) AudioSystem.playAt("tuer_auf", tmp.set(h.ox + h.spec.garX(), h.oy + 1, h.oz - h.spec.lot() / 2), .8f);
        tor = MathUtils.clamp(tor + (auf ? dt * 1.3f : -dt * .8f), 0, 1);
    }
    private void torZeichnen(RenderContext ctx, Home h) {
        if (h != falkenhorst() || h.center.dst2(ctx.cam.position) > 220 * 220) return;
        if (fluegel == null) fluegel = new com.badlogic.gdx.graphics.g3d.ModelInstance(Villen.torfluegel());
        float x = h.ox + h.spec.garX(), z = h.oz - h.spec.lot() / 2 + Villen.TOR_Z + .42f, weg = tor * tor * (3 - 2 * tor) * (Villen.TOR_B - .3f);
        fluegel.transform.setToTranslation(x + weg, h.oy, z); ctx.batch.render(fluegel, ctx.env);
        fluegel.transform.setToTranslation(x - weg, h.oy, z).rotate(Vector3.Y, 180); ctx.batch.render(fluegel, ctx.env);
    }

    // ---------- Kaufen und Verkaufen (Haustür und Handy) ----------
    /** Kauft das Haus, egal wo ich gerade bin. */
    public boolean kaufen(Home h) {
        if (h.owned || !world.spendMoney(h.price, h.name + " gekauft")) return false;
        h.owned = true;
        persist();
        SaveSystem s = SaveSystem.get(world);
        if (s != null) s.save();
        ch.blockcity.economy.Grundbuch.get(world).gekauft(h.name, h.price);
        return true;
    }
    /** Verkauft ein Haus zu 70 Prozent. Die Autos ziehen in andere Garagen um, sonst geht es nicht. */
    public boolean verkaufen(Home h) {
        if (!h.owned || h.price == 0) return false;
        if (freeSlots() - (h.cap - h.count) < h.count) { world.toast("Zuerst Platz schaffen: Deine Autos haben sonst keine Garage.", 3.5f, new Color(1f, 0.6f, 0.4f, 1)); return false; }
        raeumen(h);
        for (Home z : homes) while (z != h && z.owned && z.count < z.cap && h.count > 0) move(h, h.count - 1, z);
        h.owned = false;
        if (lastHome >= 0 && homes[lastHome] == h) lastHome = 0;
        world.addMoney(h.price / 10 * 7, h.name + " verkauft");
        persist();
        SaveSystem s = SaveSystem.get(world);
        if (s != null) s.save();
        return true;
    }

    // ---------- Autos sichtbar auf ihren Plätzen ----------
    /** Tiefgarage, in der ich gerade stehe, sonst null. */
    private Home unten;
    private com.badlogic.gdx.graphics.g3d.Model halle;
    private com.badlogic.gdx.graphics.g3d.ModelInstance hallenBild;
    public boolean inTiefgarage() { return unten != null; }

    private void raeumen(Home h) { for (int k = 0; k < MAXCAP; k++) { if (h.steht[k] != null) { stand(h, k); h.steht[k].removed = true; h.steht[k] = null; } } }
    private void stand(Home h, int k) { Car c = h.steht[k]; if (c != null && k < h.count) h.gHp[k] = c.dead || c.exploded ? Math.max(1, maxHp(h, k) * .3f) : Math.max(1, c.health); }

    /** Bus, Feuerwehr und Lastwagen sind länger als ein Platz. Sie stehen draussen und kommen auf Wunsch vor das Tor. */
    private static boolean zuLang(String typ) { VehicleType t = VehicleType.get(typ); return t != null && t.length > 7; }
    private static boolean langeDa(Home h) { for (int k = 0; k < h.count; k++) if (h.gLive[k] == null && zuLang(h.gType[k])) return true; return false; }
    private void openTief(Home h) {
        if (!langeDa(h)) { hinunter(h); return; }
        MenuPanel m = new MenuPanel("Garage " + h.name);
        m.text = "Lange Fahrzeuge stehen draussen und kommen vor das Tor.";
        m.add("In die Tiefgarage", "Lift", pp -> { MenuUi.close(); hinunter(h); });
        for (int i = 0; i < h.count; i++) {
            if (h.gLive[i] != null || !zuLang(h.gType[i])) continue;
            final int k = i; Color c = new Color(); Color.rgba8888ToColor(c, h.gPaint[i]);
            m.add(VehicleType.get(h.gType[i]).displayName, "RAUSHOLEN", pp -> retrieve(h, k)).swatch = c;
        }
        m.add("Schliessen", null, pp -> MenuUi.close());
        MenuUi.open(m);
    }

    private void parken(GameWorld w) {
        Vehicle ich = w.player.vehicle;
        for (Home h : homes) {
            if (h.spec == null || !h.owned) { raeumen(h); continue; }
            boolean zeigen = h.tief() ? unten == h : h.center.dst2(w.player.pos) < 130 * 130 && unten == null;
            if (!zeigen) { for (int k = 0; k < h.count; k++) if (h.steht[k] != null) { raeumen(h); break; } continue; }
            for (int k = 0; k < h.count; k++) {
                Car c = h.steht[k];
                if (c != null && c == ich) { losfahren(w, h, k); return; }
                if (c != null && (c.removed || c.dead || c.exploded)) { stand(h, k); h.steht[k] = null; continue; }
                if (c != null && !h.tief() && c.pos.dst2(h.center) > 40 * 40) { h.gLive[k] = c; h.steht[k] = null; continue; } // jemand hat es weggefahren
                if (c != null || h.gLive[k] != null || zuLang(h.gType[k])) continue;
                float x, z, yaw = MathUtils.PI, y = h.oy;
                if (h.tief()) { float[] p = Villen.hallenplatz(h.spec, k); x = p[0]; z = p[1]; yaw = p[2]; y = h.oy - Villen.TIEFE; }
                else { x = h.spec.platzX(k); z = h.spec.platzZ(k); }
                Color col = new Color(); Color.rgba8888ToColor(col, h.gPaint[k]);
                c = VehicleFactory.create(w, h.gType[k], h.ox + x, h.oz + z, yaw, col); c.police = false;
                c.pos.set(h.ox + x, y, h.oz + z);
                c.trafficOwned = false; c.health = Math.min(c.maxHealth, h.gHp[k]);
                ch.blockcity.economy.TuningShop ts = ch.blockcity.economy.TuningShop.get(w);
                if (ts != null && h.gTune[k] != null) ts.applyCsv(c, h.gTune[k]);
                h.steht[k] = c;
            }
        }
    }

    /** Ich bin in ein parkiertes Auto gestiegen: ab jetzt ist es unterwegs. Aus der Tiefgarage geht es direkt vor die Rampe. */
    private void losfahren(GameWorld w, Home h, int k) {
        Car c = h.steht[k];
        h.steht[k] = null; h.gLive[k] = c;
        EconomySystem es = EconomySystem.get(w);
        Color col = new Color(); Color.rgba8888ToColor(col, h.gPaint[k]);
        if (es != null && !es.isMine(c)) es.registerCar(c, col);
        if (unten == h) {
            hinauf(w, false);
            c.pos.set(h.garage.x, h.oy + .1f, h.garage.z - 1); c.yaw = h.garageYaw; c.speed = 0;
            w.player.pos.set(c.pos); w.camera.snapTo(w);
            AudioSystem.play(w, "tuer_auf", .9f);
        }
        persist();
    }

    /** Mit dem Lift in die Tiefgarage. */
    public void hinunter(Home h) {
        if (!h.tief() || world.player.vehicle != null) return;
        if (unten != null) hinauf(world, false);
        etageVerlassen();
        float[] a = Villen.halle(h.spec), l = Villen.lift(h.spec);
        unten = h;
        world.city.keller = new CityMap.Keller(h.ox + a[0], h.oz + a[1], h.ox + a[2], h.oz + a[3], h.oy - Villen.TIEFE, Villen.HOCH);
        halle = Villen.hallenmodell(h.spec);
        hallenBild = new com.badlogic.gdx.graphics.g3d.ModelInstance(halle);
        hallenBild.transform.setToTranslation(h.ox, h.oy - Villen.TIEFE, h.oz);
        world.player.pos.set(h.ox + l[0] + .9f, h.oy - Villen.TIEFE + .02f, h.oz + l[1]); world.player.vel.setZero();
        world.player.yaw = MathUtils.HALF_PI;
        world.camera.snapTo(world);
        AudioSystem.play(world, "tuer_auf", 1);
        MenuUi.close();
    }
    private void hinauf(GameWorld w, boolean ichAuch) {
        Home h = unten;
        if (h == null) return;
        raeumen(h);
        if (schauwagen != null) { schauwagen.removed = true; schauwagen = null; }
        unten = null; w.city.keller = null; hallenBild = null;
        if (halle != null) { ch.blockcity.spass.Wiederholung.leeren(); halle.dispose(); halle = null; }
        if (ichAuch) { w.player.pos.set(h.garage.x, h.oy + .05f, h.garage.z); w.player.vel.setZero(); w.player.yaw = MathUtils.PI; w.camera.snapTo(w); }
    }
    private Car schauwagen;
    /** Das Superauto kaufen, die Farbe wähle ich gleich mit. Es steht danach auf einem Platz in dieser Garage. */
    private void openSuper(Home h) {
        VehicleType t = VehicleType.get(VehicleType.SUPER);
        MenuPanel m = new MenuPanel(t.displayName);
        m.text = "420 km/h, mit Nitro über 550. Klebt auf der Strasse, auch bei Regen. Die Panzerung hält 95 % ab und flickt sich beim Fahren selber. Nur in den Garagen der grossen Villen.";
        String[] n = {"Schwarz", "Weiss", "Rot", "Petrol", "Orange"};
        for (int i = 0; i < n.length; i++) {
            final Color c = t.paints[i];
            MenuPanel.Item it = m.add(n[i], MenuUi.chf(t.price), pp -> {
                if (h.count >= h.cap) { world.toast("In dieser Garage ist kein Platz frei.", 3f, new Color(1f, 0.6f, 0.4f, 1)); return; }
                if (!world.spendMoney(t.price, t.displayName + " gekauft")) return;
                int k = h.count++;
                h.gType[k] = t.id; h.gPaint[k] = Color.rgba8888(c); h.gHp[k] = t.health * VehicleFactory.HP_MULT; h.gTune[k] = null; h.gLive[k] = null; h.gHeiss[k] = false;
                MenuUi.close(); AudioSystem.play(world, "gong", 1);
                world.toast("Er steht auf Platz " + (k + 1) + ". Einsteigen und los!", 5f, new Color(0.5f, 1f, 0.6f, 1));
                SaveSystem s = SaveSystem.get(world); if (s != null) s.save();
            });
            it.swatch = c; MenuUi.priceTag(it, world.money, t.price);
        }
        m.add("Nicht jetzt", null, pp -> MenuUi.close());
        MenuUi.open(m);
    }
    private void openGaragenlift(Home h) {
        openLift(h, h);
        MenuPanel m = MenuUi.current();
        if (m == null) return;
        MenuPanel.Item it = m.add("Vor das Haus", null, pp -> { MenuUi.close(); hinauf(world, true); AudioSystem.play(world, "tuer_zu", 1); });
        m.items.removeValue(it, true); m.items.insert(0, it);
    }
    /** Solange ich unten bin: Säulen, Lift und Ausstieg. */
    private boolean kellerlauf(GameWorld w) {
        Home h = unten;
        if (h == null) return false;
        Vector3 p = w.player.pos;
        if (w.player.dead || w.player.vehicle == null && !w.city.keller.drin(p)) { hinauf(w, false); return false; }
        if (w.player.vehicle != null) return true;
        float[] a = Villen.halle(h.spec), l = Villen.lift(h.spec);
        int n = (h.spec.plaetze + 1) / 2; float br = Villen.platzbreite(h.spec);
        for (int i = 0; i <= n; i += 3) for (int k = -1; k <= 1; k += 2) hinaus(w, new float[]{h.ox + a[0] + 3.8f + i * br, h.oz + l[1] + k * 3.4f, .26f, .26f}, p.x, p.z);
        if (h.spec.form > 0) { // Superauto auf der Drehscheibe
            float[] d = Villen.drehscheibe(h.spec); boolean da = !habe(VehicleType.get(VehicleType.SUPER));
            if (da && schauwagen == null) { schauwagen = VehicleFactory.create(w, VehicleType.SUPER, h.ox + d[0], h.oz + d[1], 0, VehicleType.get(VehicleType.SUPER).paints[3]); schauwagen.display = true; schauwagen.trafficOwned = false; }
            if (!da && schauwagen != null) { schauwagen.removed = true; schauwagen = null; }
            if (schauwagen != null) {
                schauwagen.pos.set(h.ox + d[0], h.oy - Villen.TIEFE + .15f, h.oz + d[1]); schauwagen.yaw += Gdx.graphics.getDeltaTime() * .35f; schauwagen.speed = 0;
                hinaus(w, new float[]{h.ox + d[0], h.oz + d[1], 1.7f, 1.7f}, p.x, p.z);
                if (nahe(p.x - h.ox, p.z - h.oz, d[0], d[1], 4.2f)) { if (tippe(w, "KAUFEN", "Tippe: Föhn Tornado X")) openSuper(h); return true; }
            }
        }
        float dx = p.x - h.ox - l[0], dz = p.z - h.oz - l[1];
        if (dx * dx + dz * dz < 2.2f * 2.2f) {
            w.player.claimAction("HINAUF");
            hint = "Tippe: Mit dem Lift hinauf";
            if (w.controls.actionPressed) { w.controls.actionPressed = false; if (Etagen.liste(h.spec).length > 0) openGaragenlift(h); else { hinauf(w, true); AudioSystem.play(w, "tuer_zu", 1); } }
        } else hint = h.count == 0 ? "Tiefgarage: noch leer" : "Steig in eines deiner Autos ein, es fährt direkt hinaus";
        return true;
    }

    /** Zuletzt bewohntes Haus (Spawn beim Laden). */
    int lastHome;

    /** Alle Kartensymbole neu, wenn die Firma ein Haus kauft oder verkauft. */
    public void schilder() { for (Home h : homes) refreshPoi(h); }
    /** Kartensymbol: eigenes Haus (grün, mit Garagenplätzen) oder Haus zu kaufen. */
    void refreshPoi(Home h) {
        if (h.poi == null) return;
        h.poi.type = h.owned ? "home" : "home_sale";
        h.poi.name = h.owned ? h.name + " (Garage " + h.count + "/" + h.cap + ")" : h.name + " zu kaufen (" + h.cap + (h.cap == 1 ? " Auto)" : " Autos)");
    }

    public int ownedCount() { int n = 0; for (Home h : homes) if (h.owned) n++; return n; }

    /** Ich starte auf der freien Einfahrt mit Blick zur Strasse. */
    public void spawnAt(Home h) {
        Vector3 p = world.player.pos;
        if (h.spec != null) p.set(h.ox + h.spec.doorX(), h.oy, h.oz + h.spec.zf() - 8.5f);
        else p.set(h.poi.pos.x, 0, h.poi.pos.z);
        p.y = world.groundHeight(p.x, p.z, p.y + 1f);
        world.player.yaw = MathUtils.PI;
        world.camera.snapTo(world);
    }

    /** Hauswahl beim Spielstart (nur wenn mehr als ein Haus). */
    public void openSpawnChooser() {
        if (ownedCount() <= 1) return;
        MenuPanel m = new MenuPanel("Wo willst du starten?");
        m.text = "Wähle eines deiner Häuser.";
        for (Home h : homes) if (h.owned) m.add(h.name, "Garage " + h.count + "/" + h.cap, pp -> { spawnAt(h); MenuUi.close(); });
        MenuUi.open(m);
    }

    // ---------- Speicher ----------
    private Preferences prefs() { return Gdx.app != null ? Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(SaveSystem.PREFS)) : null; }

    /** Nach Änderungen: nur Kartensymbole auffrischen. Geschrieben wird erst beim Speichern (App SPEICHERN). */
    private void persist() {
        for (Home h : homes) refreshPoi(h);
    }

    /** Häuser, Garagen und Kleider in die Preferences schreiben (von SaveSystem.saveNow). */
    public void writePrefs() {
        Preferences p = prefs();
        if (p == null) return;
        StringBuilder sb = new StringBuilder();
        for (Home h : homes) if (h.owned) { if (sb.length() > 0) sb.append(','); sb.append(h.id); }
        p.putString("home_owned", sb.toString());
        p.putInteger("home_last", lastHome);
        StringBuilder st = new StringBuilder();
        for (Home h : homes) st.append(h.stil).append(',');
        p.putString("home_stil", st.toString());
        for (int i = 0; i < homes.length; i++) {
            Home h = homes[i];
            sb.setLength(0);
            for (int k = 0; k < h.count; k++) {
                if (k > 0) sb.append(';');
                syncLive(h, k);
                sb.append(h.gType[k]).append(':').append(h.gPaint[k]).append(':').append((int) h.gHp[k]);
                if (h.gTune[k] != null) sb.append(':').append(h.gTune[k]);
            }
            p.putString("home_garage" + i, sb.toString());
            sb.setLength(0);
            for (int k = 0; k < h.count; k++) sb.append(h.gHeiss[k] ? '1' : '0');
            p.putString("home_heiss" + i, sb.toString());
        }
        sb.setLength(0);
        for (int i = 0; i < nShirts; i++) { if (i > 0) sb.append(','); sb.append(shirts[i]); }
        p.putString("home_shirts", sb.toString());
        sb.setLength(0);
        for (int i = 0; i < nPants; i++) { if (i > 0) sb.append(','); sb.append(pants[i]); }
        p.putString("home_pants", sb.toString());
        p.flush();
    }

    private void load() {
        Preferences p = prefs();
        if (p == null) return;
        lastHome = p.getInteger("home_last", 0);
        int[] st = new int[homes.length];
        String gewaehlt = p.getString("home_stil", "");
        if (!gewaehlt.isEmpty()) { parseInts(gewaehlt, st); for (int i = 0; i < homes.length; i++) homes[i].stil = MathUtils.clamp(st[i], 0, Einrichtung.NAMEN.length - 1); }
        String own = p.getString("home_owned", "");
        if (!own.isEmpty()) for (String s : own.split(",")) for (Home h : homes) if (h.id.equals(s)) h.owned = true;
        for (int i = 0; i < homes.length; i++) {
            Home h = homes[i];
            String g = p.getString("home_garage" + i, ""), heiss = p.getString("home_heiss" + i, "");
            h.count = 0;
            java.util.Arrays.fill(h.gHeiss, false);
            int nr = -1;
            if (g.isEmpty()) continue;
            for (String e : g.split(";")) {
                String[] kv = e.split(":");
                nr++;
                if ((kv.length != 3 && kv.length != 4) || h.count >= MAXCAP || VehicleType.get(kv[0]) == null) continue;
                h.gType[h.count] = kv[0];
                h.gPaint[h.count] = Integer.parseInt(kv[1]);
                h.gHp[h.count] = Integer.parseInt(kv[2]);
                h.gTune[h.count] = kv.length == 4 ? kv[3] : null;
                h.gLive[h.count] = null; h.gHeiss[h.count] = nr < heiss.length() && heiss.charAt(nr) == '1';
                h.count++;
            }
        }
        nShirts = parseInts(p.getString("home_shirts", ""), shirts);
        nPants = parseInts(p.getString("home_pants", ""), pants);
    }

    private static int parseInts(String s, int[] out) {
        int n = 0;
        if (s.isEmpty()) return 0;
        for (String x : s.split(",")) if (n < out.length && !x.isEmpty()) out[n++] = Integer.parseInt(x);
        return n;
    }

    // ---------- Update ----------
    @Override
    public void update(GameWorld w, float dt) {
        EconomySystem es = EconomySystem.get(w);
        if (es != null) {
            boolean ch = false;
            if (es.shirt != 0 && !has(shirts, nShirts, es.shirt) && nShirts < WARD) { shirts[nShirts++] = es.shirt; ch = true; }
            if (es.pants != 0 && !has(pants, nPants, es.pants) && nPants < WARD) { pants[nPants++] = es.pants; ch = true; }
            if (ch) persist();
        }
        checkLive();
        parken(w);
        Vehicle cur = w.player.vehicle;
        if (cur != null) zuletzt = cur;
        if (prev != null && cur == null && !w.player.dead) tryStore(prev);
        prev = cur;
        hint = null;
        torBewegen(w, dt);
        if (kellerlauf(w) || etagenlauf(w)) return;
        tuerBewegen(w, dt);
        if (w.player.dead || cur != null || MenuUi.isOpen()) return;
        Vector3 pp = w.player.pos;
        if (haustuer(w) || lifte(w)) return;
        for (int i = 0; i < homes.length; i++) { // im Haus: zuletzt bewohntes Haus merken, Bett und Schrank
            Home h = homes[i];
            if (h.spec == null) continue;
            float lx = pp.x - h.ox, lz = pp.z - h.oz;
            HouseBuilder.Spec sp = h.spec;
            if (lx < sp.x0() || lx > sp.x0() + sp.w || lz < sp.zf() || lz > sp.zf() + sp.d || Math.abs(pp.y - h.oy) > 2.5f) continue;
            if (h.owned && lastHome != i) { lastHome = i; persist(); }
            float bdx = lx - (sp.bedX() + 0.6f), bdz = lz - sp.bedZ(), wdx = lx - sp.wardX(), wdz = lz - (sp.wardZ() - 0.9f);
            if (bdx * bdx + bdz * bdz < 1.95f * 1.95f) {
                w.player.claimAction("SCHLAFEN");
                hint = h.owned ? "Tippe: Schlafen (6 Stunden)" : "Das Haus gehört dir noch nicht";
                if (w.controls.actionPressed) { w.controls.actionPressed = false; if (h.owned) sleep(); else openHome(h); }
                return;
            }
            if (wdx * wdx + wdz * wdz < 1.6f * 1.6f) {
                w.player.claimAction("GARDEROBE");
                hint = "Tippe: Garderobe";
                if (w.controls.actionPressed) { w.controls.actionPressed = false; if (h.owned) openWardrobe(h); else openHome(h); }
                return;
            }
            float[] st = h.owned ? Einrichtung.stueck(sp, h.stil) : null;
            if (st != null) hinaus(w, st, lx, lz);
            if (spieltisch(w, h, lx, lz)) return;
            float tdx = lx - sp.doorX(), tdz = lz - (sp.zf() + INNEN_Z);
            if (tdx * tdx + tdz * tdz < 2.2f * 2.2f) { // Kaufen und Verwalten geht im Eingang, nicht mehr vor dem Haus
                w.player.claimAction("HAUS");
                hint = "Tippe: " + h.name;
                if (w.controls.actionPressed) { w.controls.actionPressed = false; openHome(h); }
                return;
            }
        }
        Home best = null; boolean garage = false;
        float bd = Float.MAX_VALUE;
        for (Home h : homes) {
            float dx = h.poi.pos.x - pp.x, dz = h.poi.pos.z - pp.z, d = dx * dx + dz * dz;
            if (h.spec == null && d < ZONE * ZONE && d < bd) { bd = d; best = h; garage = false; }
            if (h.owned) {
                dx = h.garage.x - pp.x; dz = h.garage.z - pp.z; d = dx * dx + dz * dz;
                if (d < (h.tief() ? GARAGE_R * GARAGE_R : 9) && d < bd) { bd = d; best = h; garage = true; }
            }
        }
        if (best == null) return;
        w.player.claimAction(garage ? best.tief() ? "HINUNTER" : "GARAGE" : "HAUS");
        hint = garage ? (best.tief() ? "Tippe: Tiefgarage (" : "Tippe: Garage (") + best.count + "/" + best.cap + ")" : "Tippe: " + best.name;
        if (w.controls.actionPressed) {
            w.controls.actionPressed = false;
            if (garage && best.tief()) openTief(best); else if (garage) openGarage(best); else openHome(best);
        }
    }

    private static void hinaus(GameWorld w, float[] k, float x, float z) {
        float r = 0.35f, dx = x - k[0], dz = z - k[1], tx = k[2] + r - Math.abs(dx), tz = k[3] + r - Math.abs(dz);
        if (tx <= 0 || tz <= 0) return;
        if (tx < tz) w.player.pos.x += dx < 0 ? -tx : tx; else w.player.pos.z += dz < 0 ? -tz : tz;
    }
    /** Dartscheibe in jedem Haus, Billardtisch in den grossen. */
    private boolean spieltisch(GameWorld w, Home h, float x, float z) {
        if (w.wantedLevel > 0) return false;
        HouseBuilder.Spec s = h.spec;
        float dx = x - Einrichtung.dartX(s), dz = Einrichtung.dartZ(s) - z;
        int was = Math.abs(dx) < 0.7f && dz < 2.6f ? 1 : -1;
        if (Einrichtung.gross(s) && Math.abs(x - Einrichtung.tischX(s)) < 1.7f && Math.abs(z - Einrichtung.tischZ(s)) < 2.3f) was = 0;
        if (was < 0) return false;
        w.player.claimAction(was == 0 ? "BILLARD" : "DARTS");
        hint = was == 0 ? "Tippe: Billard" : "Tippe: Darts";
        if (w.controls.actionPressed) { w.controls.actionPressed = false; if (h.owned) ch.blockcity.minigames.Minigames.get(w).freizeit.starte(was); else openHome(h); }
        return true;
    }

    private static boolean has(int[] a, int n, int v) {
        for (int i = 0; i < n; i++) if (a[i] == v) return true;
        return false;
    }

    private static final Color ROT = new Color(1f, 0.6f, 0.4f, 1), BLAU = new Color(0.6f, 0.9f, 1f, 1), GRUEN = new Color(0.5f, 1f, 0.6f, 1);
    /** Beim Aussteigen auf dem Garagenplatz: Das Fahrzeug kommt in diese Garage. Boote und Flugzeuge gehören nicht hierher. */
    private void tryStore(Vehicle v) {
        if (!(v instanceof Car) || v.dead || v.exploded || v.removed) return;
        for (Home h : homes) {
            if (!h.owned) continue;
            float dx = h.garage.x - v.pos.x, dz = h.garage.z - v.pos.z;
            if (dx * dx + dz * dz > STORE_R * STORE_R) continue;
            String nein = einstellen(v, h);
            if (nein != null) world.toast(nein, 4f, ROT);
            return;
        }
    }
    /** Fahrzeug, das ich gerade fahre oder das neben mir steht und zuletzt meines war. Für den Knopf im Handy. */
    public Vehicle einstellbar() {
        Vehicle v = world.player.vehicle != null ? world.player.vehicle : zuletzt;
        return !(v instanceof Car) || v.removed || v.dead || v.exploded || v.display || world.city.fremd != null || unten != null || v != world.player.vehicle && (v.driver != null || v.pos.dst2(world.player.pos) > 15 * 15) ? null : v;
    }
    private Vehicle zuletzt;
    /** Bringt ein Fahrzeug in die nächste Garage mit Platz, von überall. null = hat geklappt, sonst der Grund. */
    public String einstellen(Vehicle v) {
        if (v.isAircraftAirborne()) return "Zuerst landen.";
        if (Math.abs(v.speed) > 4) return "Zuerst anhalten.";
        Home best = null; float bd = Float.MAX_VALUE;
        for (Home h : homes) {
            if (!h.owned) continue;
            boolean seines = false; for (int k = 0; k < h.count; k++) if (h.gLive[k] == v) seines = true;
            if (seines) { best = h; break; }
            float d = h.garage.dst2(v.pos);
            if (h.count < h.cap && d < bd) { bd = d; best = h; }
        }
        if (best == null) return "Alle Garagen sind voll. Mehr Plätze gibt es mit einem grösseren Haus.";
        return einstellen(v, best);
    }
    private String einstellen(Vehicle v, Home h) {
        if (v instanceof ch.blockcity.netz.Fremd) return "Das gehört einem Mitspieler.";
        Home oh = null; int ok = -1;
        for (Home h2 : homes) for (int k = 0; k < h2.count; k++) if (h2.gLive[k] == v) { oh = h2; ok = k; }
        boolean meins = oh != null;
        if (!meins) {
            String nein = nehmbar(v);
            if (nein != null) return nein;
        }
        if (!(v instanceof Car c) || c.type == null || VehicleType.get(c.type.id) == null) return "Dafür gibt es keine Garage.";
        if (oh != h && h.count >= h.cap) return "Garage voll (" + h.count + "/" + h.cap + ")";
        if (oh == null) {
            int papiere = papiere(c); // gestohlen ist gratis, behalten nicht
            if (!world.spendMoney(papiere, "Neue Papiere")) return "Neue Papiere für dieses Fahrzeug kosten " + MenuUi.chf(papiere) + ". So viel hast du nicht.";
            behalten(h, c); oh = h; ok = h.count - 1;
        }
        if (oh != h) {
            int k = h.count++;
            copySlot(oh, ok, h, k);
            removeSlot(oh, ok);
            ok = k;
        }
        syncLive(h, ok);
        h.gLive[ok] = null;
        raus(c);
        world.toast((meins ? "" : "Gehört jetzt dir: ") + c.displayName + " in der Garage " + h.name + " (" + h.count + "/" + h.cap + ")", 4f, meins ? BLAU : GRUEN);
        SaveSystem s = SaveSystem.get(world); if (s != null) s.save(); else persist();
        return null;
    }
    private void raus(Vehicle v) {
        if (world.player.vehicle == v) { world.player.exitVehicle(world); prev = null; }
        v.removed = true; if (zuletzt == v) zuletzt = null;
    }

    /** Steht dieses Modell schon in einer meiner Garagen? */
    public boolean habe(VehicleType t) { for (Home h : homes) if (h.owned) for (int k = 0; k < h.count; k++) if (t.id.equals(h.gType[k])) return true; return false; }
    /** Darf ich dieses Auto nach dem Umlackieren behalten? Dienstwagen, Polizei und Armee nicht. */
    public static boolean klaubar(Car c) {
        return c.type != null && !c.police && !c.type.police && !c.dienst && !c.display && !c.panzer() && !c.isAircraft() && !c.type.id.equals("ambulance") && !c.type.id.equals("firetruck") && !c.type.id.equals("bus") && !(c instanceof ch.blockcity.netz.Fremd);
    }
    /** Was es kostet, ein gestohlenes Fahrzeug zu behalten: ein Zehntel vom Neupreis. */
    public static int papiere(Car c) { return Math.max(200, c.type.price / 100 * 10); }
    /** Gehört mir dieses Fahrzeug noch nicht? Dann kostet das Einstellen etwas. */
    public int einstellPreis(Vehicle v) { for (Home h : homes) for (int k = 0; k < h.count; k++) if (h.gLive[k] == v) return 0; return v instanceof Car c && c.type != null ? papiere(c) : 0; }
    /** Darf ich ein fremdes Fahrzeug behalten? null = ja, sonst der Grund. */
    private String nehmbar(Vehicle v) {
        if (world.wantedLevel > 0) return "Zuerst die Verfolger abschütteln, dann nimmt die Garage auch gestohlene Fahrzeuge.";
        ch.blockcity.missions.MissionSystem ms = ch.blockcity.missions.MissionSystem.get(world);
        if (ms != null && ms.active != null) return "Das geht erst, wenn der Auftrag fertig ist.";
        if (v.display || v.dienst && !(v instanceof Car c && c.type != null && c.type.id.equals("traktor"))) return "Das ist ein Dienstwagen, der bleibt beim Betrieb.";
        return null;
    }
    /** Ein fremdes Auto bekommt einen Platz. Es gilt als gestohlen und bringt beim Verkauf nichts. */
    private void behalten(Home h, Car c) {
        int k = h.count++;
        h.gType[k] = c.type.id; h.gPaint[k] = Color.rgba8888(c.lack()); h.gHp[k] = Math.max(1, c.health); h.gTune[k] = null; h.gLive[k] = c; h.gHeiss[k] = true;
        EconomySystem es = EconomySystem.get(world);
        if (es != null && !es.isMine(c)) es.registerCar(c, c.lack());
        c.police = false; c.umlackiert = true;
        if (c.panzer()) ch.blockcity.missions.Achievements.gib(world, "Hausarmee");
    }

    /** Zustand eines Autos, das gerade unterwegs ist, in den Platz übernehmen. */
    private void syncLive(Home h, int k) {
        Car c = h.gLive[k];
        if (c == null || c.removed) return;
        h.gHp[k] = Math.max(1f, c.health);
        try { h.gPaint[k] = Color.rgba8888(((ColorAttribute) c.instance.getMaterial("paint").get(ColorAttribute.Diffuse)).color); } catch (Throwable ignored) { }
        ch.blockcity.economy.TuningShop ts = ch.blockcity.economy.TuningShop.get(world);
        if (ts != null) h.gTune[k] = ts.csv(c);
    }

    private static void copySlot(Home a, int i, Home b, int k) {
        b.gType[k] = a.gType[i]; b.gPaint[k] = a.gPaint[i]; b.gHp[k] = a.gHp[i]; b.gTune[k] = a.gTune[i]; b.gLive[k] = a.gLive[i]; b.gHeiss[k] = a.gHeiss[i];
    }

    private void removeSlot(Home h, int k) {
        raeumen(h);
        for (int i = k; i < h.count - 1; i++) copySlot(h, i + 1, h, i);
        h.count--;
        h.gLive[h.count] = null; h.gType[h.count] = null; h.gTune[h.count] = null; h.gHeiss[h.count] = false;
    }

    /** Zerstörte eigene Autos kommen beschädigt in die Garage zurück (abgeschleppt). */
    private void checkLive() {
        for (Home h : homes) for (int k = 0; k < h.count; k++) {
            Car c = h.gLive[k];
            if (c == null) continue;
            if (c.dead || c.exploded || c.removed) {
                h.gLive[k] = null;
                VehicleType t = VehicleType.get(h.gType[k]);
                h.gHp[k] = Math.max(1f, (t != null ? t.health * VehicleFactory.HP_MULT : 100f) * 0.3f);
                if (c.dead || c.exploded) world.toast("Dein " + (t != null ? t.displayName : "Auto") + " wurde abgeschleppt und steht beschädigt in der Garage.", 4f, new Color(1f, 0.7f, 0.4f, 1));
                persist();
            } else syncHp(h, k);
        }
    }
    private void syncHp(Home h, int k) { Car c = h.gLive[k]; if (c != null) h.gHp[k] = Math.max(1f, c.health); }

    // ---------- Fuhrpark-API (Autohaus, Handy, AUTOS) ----------
    /** Freie Garagenplätze in allen eigenen Häusern. */
    public int freeSlots() { int n = 0; for (Home h : homes) if (h.owned) n += h.cap - h.count; return n; }
    public int usedSlots() { int n = 0; for (Home h : homes) if (h.owned) n += h.count; return n; }
    public int totalSlots() { int n = 0; for (Home h : homes) if (h.owned) n += h.cap; return n; }

    /** Neu gekauftes Auto einem Haus mit freiem Platz zuordnen (das nächste zum Spieler). live = Auto in der Welt oder null (dann in der Garage). */
    public boolean addCar(String type, int paint, Car live) {
        Home best = null; float bd = Float.MAX_VALUE;
        for (Home h : homes) {
            if (!h.owned || h.count >= h.cap) continue;
            float dx = h.garage.x - world.player.pos.x, dz = h.garage.z - world.player.pos.z, d = dx * dx + dz * dz;
            if (d < bd) { bd = d; best = h; }
        }
        if (best == null) return false;
        int k = best.count++;
        best.gType[k] = type; best.gPaint[k] = paint; best.gTune[k] = null; best.gLive[k] = live; best.gHeiss[k] = false;
        VehicleType t = VehicleType.get(type);
        best.gHp[k] = live != null ? live.health : (t != null ? t.health * VehicleFactory.HP_MULT : 100f);
        persist();
        return true;
    }

    /** Verkaufswert: 50 % vom Neupreis, je nach Zustand weniger. */
    public int sellValue(Home h, int k) {
        VehicleType t = VehicleType.get(h.gType[k]);
        if (t == null) return 0;
        syncHp(h, k); stand(h, k);
        float mx = t.health * VehicleFactory.HP_MULT;
        float f = mx > 0 ? Math.max(0.4f, Math.min(1f, h.gHp[k] / mx)) : 1f;
        return h.gHeiss[k] ? 0 : Math.round(t.price * 0.5f * f / 10f) * 10;
    }

    public void sell(Home h, int k) {
        if (k >= h.count) return;
        int v = sellValue(h, k);
        VehicleType t = VehicleType.get(h.gType[k]);
        Car c = h.gLive[k];
        if (c != null && !c.removed) {
            if (world.player.vehicle == c) world.player.exitVehicle(world);
            c.removed = true;
        }
        removeSlot(h, k);
        if (v > 0) world.addMoney(v, (t != null ? t.displayName : "Auto") + " verkauft");
        persist();
        SaveSystem s = SaveSystem.get(world);
        if (s != null) s.save();
    }

    /** Auto in ein anderes eigenes Haus verschieben (Platz wechselt sofort, ein Auto in der Garage steht danach dort). */
    public boolean move(Home from, int k, Home to) {
        raeumen(from); raeumen(to);
        if (from == to || !to.owned || to.count >= to.cap || k >= from.count) return false;
        int n = to.count++;
        copySlot(from, k, to, n);
        removeSlot(from, k);
        persist();
        return true;
    }

    /** Auto aus der Garage oder von irgendwo an die nächste Strasse beim Spieler bringen. */
    public Car deliver(Home h, int k) {
        if (k >= h.count) return null;
        Car c = h.gLive[k];
        Vector3 pp = world.player.pos;
        Places.nearestRoad(world.city, pp.x, pp.z, tmp);
        float yaw = Places.roadYaw(world.city, tmp.x, tmp.z);
        if (c != null && !c.removed) {
            if (world.player.vehicle == c) return c;
            c.pos.set(tmp.x, world.groundHeight(tmp.x, tmp.z, pp.y + 2f) + 0.5f, tmp.z);
            c.yaw = yaw; c.speed = 0f;
            return c;
        }
        return spawn(h, k, tmp.x, tmp.z, yaw);
    }

    /** Auto, das unterwegs ist, zurück in seine Garage holen. */
    public void returnToGarage(Home h, int k) {
        Car c = h.gLive[k];
        if (c == null) return;
        if (world.player.vehicle == c) world.player.exitVehicle(world);
        syncLive(h, k);
        c.removed = true;
        h.gLive[k] = null;
        persist();
    }

    private Car spawn(Home h, int k, float x, float z, float yaw) {
        raeumen(h);
        Color col = new Color(); Color.rgba8888ToColor(col, h.gPaint[k]);
        Car car = VehicleFactory.create(world, h.gType[k], x, z, yaw, col);
        car.trafficOwned = false; car.police = false;
        car.health = Math.min(car.maxHealth, h.gHp[k]);
        h.gLive[k] = car;
        EconomySystem es = EconomySystem.get(world);
        if (es != null) es.registerCar(car, col);
        ch.blockcity.economy.TuningShop ts = ch.blockcity.economy.TuningShop.get(world);
        if (ts != null && h.gTune[k] != null) ts.applyCsv(car, h.gTune[k]);
        return car;
    }

    /** Test: Kommt ein Auto von jedem Platz auf die nächste Strasse? Ich flute das Gelände in halben Metern mit einem Kreis so breit wie ein Auto. */
    public int debugAusfahrt(GameWorld w, float r) {
        int schlecht = 0;
        for (Home h : homes) {
            if (h.spec == null) { System.out.println("[AUSFAHRT] " + h.id + " kein Grundstück"); continue; }
            for (int k = 0; k < (h.tief() ? 1 : h.cap); k++) {
                float sx = h.tief() ? h.garage.x : h.ox + h.spec.platzX(k), sz = h.tief() ? h.garage.z - 1 : h.oz + h.spec.platzZ(k);
                final int N = 400; final float G = .5f; float[] hoch = new float[N * N]; java.util.Arrays.fill(hoch, -999);
                com.badlogic.gdx.utils.IntArray q = new com.badlogic.gdx.utils.IntArray(); int[] von = new int[N * N];
                int s0 = N / 2 * N + N / 2; q.add(s0); hoch[s0] = h.oy; von[s0] = -1; int ziel = -1; float weit = 0;
                Vector3 p = new Vector3();
                for (int i = 0; i < q.size && ziel < 0; i++) {
                    int c = q.get(i), cx = c % N, cz = c / N;
                    for (int d = 0; d < 4; d++) {
                        int nx = cx + (d == 0 ? 1 : d == 1 ? -1 : 0), nz = cz + (d == 2 ? 1 : d == 3 ? -1 : 0), n = nz * N + nx;
                        if (nx < 1 || nz < 1 || nx > N - 2 || nz > N - 2 || hoch[n] > -900) continue;
                        float x = sx + (nx - N / 2) * G, z = sz + (nz - N / 2) * G, y = w.groundHeight(x, z, hoch[c] + .3f);
                        if (y < 0 || Math.abs(y - hoch[c]) > .45f) continue;
                        p.set(x, y, z);
                        if (w.city.resolveCircle(p, r, null)) continue;
                        hoch[n] = y; von[n] = c; q.add(n);
                        weit = Math.max(weit, Math.max(Math.abs(nx - N / 2), Math.abs(nz - N / 2)) * G);
                        if (w.city.isRoad(CityMap.cellOf(x), CityMap.cellOf(z))) { ziel = n; break; }
                    }
                }
                int lang = 0, ecken = 0, alt = 0; for (int c = ziel; c >= 0; c = von[c]) { lang++; if (von[c] >= 0) { int d = c - von[c]; if (alt != 0 && d != alt) ecken++; alt = d; } }
                if (ziel < 0) schlecht++;
                System.out.printf("[AUSFAHRT] %-10s Platz %d r=%.2f %s weg=%.0f m weit=%.0f m felder=%d%n", h.id, k + 1, r, ziel < 0 ? "ZU" : "frei", lang * G, weit, q.size);
            }
        }
        return schlecht;
    }
    /** Test: Ich stelle mein Auto auf den Garagenplatz und steige aus. */
    public void debugParken(Home h) { Vehicle v = world.player.vehicle; if (v == null) return; v.pos.set(h.garage.x, h.oy, h.garage.z - 2); v.speed = 0; world.player.pos.set(v.pos); world.player.exitVehicle(world); }
    /** Test: Haus zeigen. art: aussen, hinten, drin, oben, keller, frei. */
    public void debugHaus(GameWorld w, String id, String art, int autos) {
        w.camera.override = false;
        for (Home h : homes) if (h.id.equals(id)) {
            if (h.spec == null) { System.out.println("[HOME] kein Platz für " + id); return; }
            float L = h.spec.lot();
            String[] t = {"sports", "suv", "supercar", "sedan", "van", "bike"};
            if (art.equals("etage")) { h.owned = true; Etagen.Etage[] l = Etagen.liste(h.spec); if (l.length == 0) System.out.println("[HOME] keine Etagen"); else { fahren(h, l[Math.min(autos, l.length - 1)]); System.out.println("[ETAGE] " + id + " " + l[Math.min(autos, l.length - 1)].name + " y=" + (w.player.pos.y - h.oy)); } return; }
            for (int k = h.count; k < Math.min(autos, h.cap); k++) { h.owned = true; h.count = k + 1; h.gType[k] = VehicleType.get(t[k % t.length]) == null ? "sports" : t[k % t.length]; h.gPaint[k] = Color.rgba8888(new Color().fromHsv(k * 47, .8f, .9f)) | 255; h.gHp[k] = 200; h.gTune[k] = null; }
            w.player.pos.set(h.ox + h.spec.doorX(), h.oy + .1f, h.oz + h.spec.zf() - 3); w.player.yaw = 0; w.camera.yaw = 0;
            switch (art) {
                case "aussen", "hinten" -> { float s = art.equals("aussen") ? -1 : 1; w.camera.override = true; w.camera.overridePos.set(h.ox + s * L * .55f, h.oy + L * .42f, h.oz + s * L * 1.02f); w.camera.overrideLook.set(h.ox, h.oy + 3, h.oz); w.camera.overrideFov = 60; }
                case "drin" -> { h.owned = true; w.player.pos.z = h.oz + h.spec.zf() + 2; w.camera.snapTo(w); }
                case "oben" -> { h.owned = true; w.player.pos.z = h.oz + h.spec.zf() + 2; w.camera.override = true; w.camera.overridePos.set(h.ox + h.spec.x0() + h.spec.w / 2, h.oy + h.spec.w * .85f, h.oz + h.spec.zf() - 2); w.camera.overrideLook.set(h.ox + h.spec.x0() + h.spec.w / 2, h.oy, h.oz + h.spec.zf() + h.spec.d / 2); w.camera.overrideFov = 70; }
                case "keller" -> { h.owned = true; hinunter(h); }
                case "lift" -> { h.owned = true; w.player.pos.set(h.ox + Etagen.liftX(h.spec), h.oy + .1f, h.oz + Etagen.liftZ(h.spec) + .3f); w.camera.snapTo(w); }
                default -> w.camera.snapTo(w);
            }
        }
    }

    // ---------- Debug (Testszenario "home") ----------
    private int dbgStep; private float dbgT;
    /** BLOCKCITY_SCENARIO=heim BLOCKCITY_HEIM=haus,stil,blick (0 Stube, 1 Schlafen, 2 Übersicht, sonst Figur an der Tür). */
    public void debugHeim(GameWorld w) {
        String[] a = System.getenv("BLOCKCITY_HEIM").split(",");
        int haus = Integer.parseInt(a[0]), stil = Integer.parseInt(a[1]), blick = Integer.parseInt(a[2]);
        Home h = homes[haus]; HouseBuilder.Spec s = h.spec;
        if (!h.owned || h.stil != stil) {
            debugStil(haus, stil);
            regalFuellen(); w.player.pos.set(h.ox + s.doorX(), h.oy + 0.1f, h.oz + s.zf() + 1.6f); w.player.yaw = 0; w.camera.yaw = 0; w.camera.snapTo(w);
        }
        if (blick == 4) { // Jetpack unter der Decke
            w.player.jetpack = w.controls.jump = true;
            System.out.printf("[HEIM] %.2f %.2f %.2f boden=%.2f%n", w.player.pos.x - h.ox - s.doorX(), w.player.pos.y - h.oy, w.player.pos.z - h.oz - s.zf(), w.player.vel.y);
        }
        if (blick > 2) return;
        w.camera.override = true;
        float l = s.x0() + 0.7f, r = s.x0() + s.w - 0.7f, v = s.zf() + 0.7f, k = s.zf() + s.d - 0.7f;
        if (blick == 0) { w.camera.overridePos.set(l, 2.6f, k); w.camera.overrideLook.set(r - 1.5f, 0.6f, v + 1); }
        else if (blick == 1) { w.camera.overridePos.set(r, 2.6f, v); w.camera.overrideLook.set(l + 1.5f, 0.6f, k - 1); }
        else { w.camera.overridePos.set((l + r) / 2, s.d * 1.15f, s.zf() - s.d * 0.12f); w.camera.overrideLook.set((l + r) / 2, 0, s.zf() + s.d * 0.5f); }
        w.camera.overridePos.add(h.ox, h.oy, h.oz); w.camera.overrideLook.add(h.ox, h.oy, h.oz); w.camera.overrideFov = 68;
    }
    private static void regalFuellen() {
        ch.blockcity.minigames.Freizeit.golfRekord = 15; ch.blockcity.minigames.Freizeit.billardSiege = ch.blockcity.minigames.Freizeit.dartSiege = ch.blockcity.minigames.Freizeit.fische = 1; ch.blockcity.minigames.Freizeit.boxStufe = 2;
        ch.blockcity.minigames.Minigames.bestRaceMs = 60000;
    }

    public void debugRun(GameWorld w, float dt) {
        dbgT += dt;
        Home h = homes[1];
        switch (dbgStep) {
            case 0: // Strandhaus anschauen (nicht gekauft)
                w.money = 100000;
                w.player.pos.set(h.poi.pos.x, w.groundHeight(h.poi.pos.x, h.poi.pos.z, 0), h.spec == null ? h.poi.pos.z : h.oz + h.spec.zf() + INNEN_Z);
                w.camera.snapTo(w); dbgStep = 1; dbgT = 0; break;
            case 1: if (dbgT > 0.5f) { w.controls.actionPressed = true; dbgStep = 2; dbgT = 0; } break;
            case 2: if (dbgT > 2.5f) { System.out.println("[SCN2] home menu open=" + MenuUi.isOpen() + " hint=" + hint); MenuUi.close(); openHomeDbg(h); dbgStep = 3; dbgT = 0; } break;
            case 3: if (dbgT > 2.5f) { MenuUi.close(); world.money = 100000; if (world.spendMoney(h.price, "x")) { h.owned = true; persist(); }
                Car c = VehicleFactory.create(w, "sports", h.garage.x + 2f, h.garage.z, 0f);
                c.health = c.maxHealth * 0.4f; addCar("sports", Color.rgba8888(Color.RED), c);
                w.player.pos.set(c.pos.x, 0, c.pos.z + 3f); w.player.enterVehicle(w, c); dbgStep = 4; dbgT = 0; } break;
            case 4: if (dbgT > 1.5f) { w.controls.actionPressed = true; dbgStep = 5; dbgT = 0; } break;
            case 5: if (dbgT > 1.5f) { System.out.println("[SCN2] garage count=" + h.count + " owned=" + h.owned);
                w.player.pos.set(h.garage.x, w.groundHeight(h.garage.x, h.garage.z, 0), h.garage.z + 1f); openGarage(h); dbgStep = 6; dbgT = 0; } break;
            case 6: if (dbgT > 2.5f) { System.out.println("[SCN2] garage hp=" + condition(h, 0) + "% repair=" + garageRepairPrice(h, 0)); retrieve(h, 0); System.out.println("[SCN2] after retrieve count=" + h.count + " liveHp=" + (h.gLive[0] != null ? (int) (100 * h.gLive[0].health / h.gLive[0].maxHealth) : -1) + "%"); dbgStep = 7; dbgT = 0; } break;
            case 7: if (dbgT > 1f) { openHome(h); dbgStep = 8; dbgT = 0; } break;
            case 8: if (dbgT > 2.5f) { w.wantedLevel = 0; float d0 = w.dayTime; sleep(); System.out.println("[SCN2] slept dayTime " + d0 + " -> " + w.dayTime + " weather=" + WeatherSystem.get(w).name()); dbgStep = 9; } break;
            default: break;
        }
    }
    private void openHomeDbg(Home h) { openHome(h); }

    // ---------- Menüs ----------
    private void openHome(Home h) {
        MenuPanel m = new MenuPanel(h.name);
        if (!h.owned) {
            m.text = h.desc + "\nPreis: " + MenuUi.chf(h.price) + ". Mit Bett, Garderobe und " + (h.tief() ? "Tiefgarage" : "Garage") + " für " + h.cap + (h.cap == 1 ? " Auto." : " Autos.");
            MenuPanel.Item it = m.add("Kaufen", MenuUi.chf(h.price), pp -> {
                if (!kaufen(h)) return;
                openHome(h);
            });
            it.enabled = world.money >= h.price;
            MenuUi.open(m);
            return;
        }
        m.text = h.desc + "\nDein Zuhause. Garage: " + h.count + "/" + h.cap + " Autos. Speichern: Handy, SPEICHERN.";
        m.add("Schlafen", "6 Stunden", pp -> sleep());
        m.add("Einrichtung", Einrichtung.NAMEN[h.stil], pp -> openStil(h));
        m.add("Garderobe", null, pp -> openWardrobe(h));
        if (world.player.jetpack) m.add(world.player.jetpackAn ? "Jetpack ablegen" : "Jetpack umschnallen", null, pp -> { world.player.jetpackAn = !world.player.jetpackAn; openHome(h); });
        if (Etagen.liste(h.spec).length > 0) m.add("Lift", "alle Etagen", pp -> openLift(h, null));
        else if (h.tief()) m.add("In die Tiefgarage", "Lift", pp -> hinunter(h));
        m.add("Garage", h.count + "/" + h.cap, pp -> openGarage(h));
        MenuUi.open(m);
    }

    /** Einrichtungsstil wählen. Das Haus wechselt sofort, kostenlos und so oft ich will. */
    private void openStil(Home h) {
        MenuPanel m = new MenuPanel("Einrichtung");
        m.text = "Tippe einen Stil an, das Haus wird sofort umgebaut. Gratis.\n" + Einrichtung.NAMEN[h.stil] + ": " + Einrichtung.INFO[h.stil];
        for (int i = 0; i < Einrichtung.NAMEN.length; i++) {
            final int nr = i;
            m.add(Einrichtung.NAMEN[i], i == h.stil ? "gewählt" : null, pp -> { h.stil = nr; umbauen(h); AudioSystem.play(world, "pickup", 0.8f); persist(); openStil(h); });
        }
        m.add("Zurück", null, pp -> openHome(h));
        MenuUi.open(m);
    }
    private static void umbauen(Home h) { if (h.moebel != null) { ch.blockcity.spass.Wiederholung.vergiss(h.moebel); h.moebel.dispose(); } h.moebel = null; h.moebelInst = null; }
    /** Nur für Screenshots und Tests. */
    public void debugStil(int haus, int stil) { homes[haus].owned = true; homes[haus].stil = stil; umbauen(homes[haus]); }

    private void sleep() {
        if (world.wantedLevel > 0) {
            world.toast("Mit der Polizei vor der Tür kannst du nicht schlafen!", 3f, new Color(1f, 0.6f, 0.5f, 1));
            return;
        }
        world.zeitVor(6);
        world.player.health = world.player.maxHealth;
        WeatherSystem ws = WeatherSystem.get(world);
        if (ws != null) ws.reroll();
        if (!ch.blockcity.netz.Netz.zusammen()) world.toast("Du hast 6 Stunden geschlafen und fühlst dich topfit.", 3.5f, new Color(0.7f, 0.85f, 1f, 1));
        MenuUi.close();
    }

    private void openWardrobe(Home h) {
        EconomySystem es = EconomySystem.get(world);
        MenuPanel m = new MenuPanel("Garderobe");
        m.text = "Wechsle gratis zwischen Kleidern, die du schon gekauft hast.";
        m.add("Standard-Outfit", "gratis", pp -> {
            if (es != null) { es.shirt = 0; es.pants = 0; }
            world.player.setColors(new Color(0.9f, 0.9f, 0.95f, 1), new Color(0.15f, 0.25f, 0.55f, 1), null);
        });
        if (es != null) {
            m.add("Hüte", es.hat > 0 ? EconomySystem.hutName(es.hat) : null, pp -> es.schrank(true, () -> openWardrobe(h)));
            m.add("Brillen", es.glasses > 0 ? EconomySystem.brillenName(es.glasses) : null, pp -> es.schrank(false, () -> openWardrobe(h)));
        }
        for (int i = 0; i < nShirts; i++) {
            final Color c = new Color(); Color.rgba8888ToColor(c, shirts[i]);
            final int v = shirts[i];
            m.add("Oberteil " + (i + 1), null, pp -> { if (es != null) es.shirt = v; world.player.setColors(c, null, null); }).swatch = c;
        }
        for (int i = 0; i < nPants; i++) {
            final Color c = new Color(); Color.rgba8888ToColor(c, pants[i]);
            final int v = pants[i];
            m.add("Hose " + (i + 1), null, pp -> { if (es != null) es.pants = v; world.player.setColors(null, c, null); }).swatch = c;
        }
        m.add("Zurück", null, pp -> openHome(h));
        MenuUi.open(m);
    }

    private void openGarage(Home h) {
        MenuPanel m = new MenuPanel("Garage " + h.name);
        m.text = h.count == 0 ? "Die Garage ist leer. Kauf ein Auto (Autohaus oder Handy, KAUFEN) oder fahr irgendein Fahrzeug auf den blauen Garagenplatz und steig aus."
                : "Wähle ein Auto: rausholen oder reparieren lassen. Plätze: " + h.count + "/" + h.cap;
        for (int i = 0; i < h.count; i++) {
            final int k = i;
            VehicleType t = VehicleType.get(h.gType[i]);
            String name = t != null ? t.displayName : h.gType[i];
            syncHp(h, i);
            MenuPanel.Item it = m.add(name, h.gLive[i] != null ? "unterwegs" : "Zustand " + condition(h, i) + " %", pp -> openSlot(h, k));
            Color c = new Color(); Color.rgba8888ToColor(c, h.gPaint[i]);
            it.swatch = c;
        }
        m.add("Schliessen", null, pp -> MenuUi.close());
        MenuUi.open(m);
    }

    /** Volle Lebensenergie eines Garagenplatzes (mit Panzerung aus dem Tuning). */
    private float maxHp(Home h, int k) {
        VehicleType t = VehicleType.get(h.gType[k]);
        float mx = t != null ? t.health * VehicleFactory.HP_MULT : 100f;
        return mx * ch.blockcity.economy.TuningShop.armorMult(h.gTune[k]);
    }

    /** Zustand in Prozent (0..100). */
    public int condition(Home h, int k) {
        syncHp(h, k);
        return Math.max(0, Math.min(100, Math.round(100f * h.gHp[k] / maxHp(h, k))));
    }

    /** Reparatur in der Garage: 25 % teurer als in der Tuning-Werkstatt (dafür ohne Fahrt). */
    public int garageRepairPrice(Home h, int k) {
        VehicleType t = VehicleType.get(h.gType[k]);
        float dmg = 1f - condition(h, k) / 100f;
        int base = ch.blockcity.economy.TuningShop.repairPrice(t != null ? t.price : 10000, dmg);
        return base == 0 ? 0 : Math.round(base * 1.25f / 10f) * 10;
    }

    /** Macht das Auto ganz, ohne etwas zu verrechnen. */
    public void heilen(Home h, int k) { h.gHp[k] = maxHp(h, k); Car c = h.gLive[k]; if (c != null && !c.removed) c.health = c.maxHealth; }
    public boolean repairInGarage(Home h, int k) {
        int pr = garageRepairPrice(h, k);
        if (pr <= 0 || !world.spendMoney(pr, "Reparatur Garage")) return false;
        h.gHp[k] = maxHp(h, k);
        Car c = h.gLive[k];
        if (c != null && !c.removed) c.health = c.maxHealth;
        world.toast("Auto repariert!", 2.5f, new Color(0.5f, 1f, 0.6f, 1));
        return true;
    }

    private void openSlot(Home h, int k) {
        if (k >= h.count) return;
        VehicleType t = VehicleType.get(h.gType[k]);
        MenuPanel m = new MenuPanel(t != null ? t.displayName : h.gType[k]);
        int cond = condition(h, k), pr = garageRepairPrice(h, k);
        m.text = "Zustand " + cond + " %. In der Tuning-Werkstatt ist die Reparatur 20 % günstiger.";
        MenuPanel.Item it = m.add("Rausholen", h.gLive[k] != null ? "unterwegs" : null, pp -> retrieve(h, k));
        if (h.gLive[k] != null) it.sub = "Holen geht über das Handy, KAUFEN";
        it = m.add("Reparieren lassen", pr == 0 ? "OK" : MenuUi.chf(pr), pp -> { if (repairInGarage(h, k)) openSlot(h, k); });
        if (pr == 0) { it.enabled = false; it.sub = "Das Auto ist heil."; } else MenuUi.priceTag(it, world.money, pr);
        m.add("Zurück", null, pp -> openGarage(h));
        MenuUi.open(m);
    }

    private void retrieve(Home h, int k) {
        if (k >= h.count) return;
        if (h.gLive[k] != null) { world.toast("Dieses Auto ist schon unterwegs. Im Handy unter KAUFEN kannst du es holen.", 3f); return; }
        float yaw = h.garageYaw;
        float x = h.garage.x + MathUtils.sin(yaw) * 5f, z = h.garage.z + MathUtils.cos(yaw) * 5f;
        Car car = spawn(h, k, x, z, yaw);
        persist();
        MenuUi.close();
        world.toast(car.displayName + " steht vor der Garage.", 3f, new Color(0.6f, 0.9f, 1f, 1));
    }

    /** Steht der Spieler im Haus? (Dach dann ausblenden, damit die Kamera hineinsieht) */
    private static boolean inside(Home h, Vector3 p) {
        HouseBuilder.Spec sp = h.spec;
        float lx = p.x - h.ox, lz = p.z - h.oz;
        return p.y > h.oy - 1 && lx > sp.x0() - 0.5f && lx < sp.x0() + sp.w + 0.5f && lz > sp.zf() - 0.3f && lz < sp.zf() + sp.d + 0.5f && p.y < h.oy + 3f;
    }

    // ---------- Haustür ----------
    /** Abstand des Kreises im Eingang von der Vorderwand. */
    private static final float INNEN_Z = 2.4f;
    private Home nah;
    private float offen, zu;
    private boolean auf;
    private final float[] sperre = new float[6];
    private final com.badlogic.gdx.graphics.g3d.ModelInstance blatt = new com.badlogic.gdx.graphics.g3d.ModelInstance(HouseBuilder.tuerblatt());

    private void tuerBewegen(GameWorld w, float dt) {
        Vector3 p = w.player.pos;
        Home best = null; float bd = 20f * 20f;
        for (Home h : homes) {
            if (h.spec == null) continue;
            float dx = h.ox + h.spec.doorX() - p.x, dz = h.oz + h.spec.zf() - p.z, d = dx * dx + dz * dz;
            if (d < bd) { bd = d; best = h; }
        }
        if (best != nah) { nah = best; offen = 0; auf = false; }
        if (nah == null) { w.city.haustuer = null; return; }
        float x = nah.ox + nah.spec.doorX(), z = nah.oz + nah.spec.zf() + 0.15f;
        if (auf && Math.abs(p.x - x) < 2.4f && Math.abs(p.z - z) < 2.8f && w.player.vehicle == null) zu = 0.8f;
        if (auf && (zu -= dt) <= 0) { auf = false; AudioSystem.playAt("tuer_zu", tmp.set(x, 1, z), 0.9f); }
        offen = MathUtils.clamp(offen + (auf ? dt / 0.45f : -dt / 0.5f), 0, 1);
        sperre[0] = x - 0.95f; sperre[1] = nah.oy - 1; sperre[2] = z - 0.1f; sperre[3] = x + 0.95f; sperre[4] = nah.oy + 2.4f; sperre[5] = z + 0.1f;
        w.city.haustuer = offen < 0.55f ? sperre : null;
    }

    /** Knopf an der geschlossenen Haustür. */
    private boolean haustuer(GameWorld w) {
        if (nah == null || auf) return false;
        Vector3 p = w.player.pos;
        float dx = p.x - nah.ox - nah.spec.doorX(), dz = p.z - nah.oz - nah.spec.zf() - 0.15f;
        if (Math.abs(dx) > 1.9f || dz < -2.7f || dz > 1.4f || Math.abs(p.y - nah.oy) > 1.5f) return false;
        w.player.claimAction("ÖFFNEN");
        hint = dz > 0 ? "Hinaus" : nah.name;
        if (w.controls.actionPressed) { w.controls.actionPressed = false; auf = true; zu = 3f; AudioSystem.play(w, "tuer_auf", 0.9f); }
        return true;
    }

    // ---------- 3D ----------
    /** Drinnen brennt immer Licht, auch nachts. */
    private final com.badlogic.gdx.graphics.g3d.environment.DirectionalLight stubenSonne = new com.badlogic.gdx.graphics.g3d.environment.DirectionalLight().set(0.36f, 0.35f, 0.33f, -0.35f, -0.85f, 0.4f);
    private final com.badlogic.gdx.graphics.g3d.Environment stubenlicht = new com.badlogic.gdx.graphics.g3d.Environment();
    {
        stubenlicht.set(new com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.AmbientLight, 0.74f, 0.72f, 0.68f, 1));
        stubenlicht.add(stubenSonne);
    }
    /** Möbel baue ich in der Nähe und räume sie weit weg wieder ab. So stimmt auch das Regal mit den Andenken. */
    private void moebel(RenderContext ctx, Home h) {
        float d = h.center.dst2(ctx.cam.position);
        if (d > 80 * 80) { if (h.moebel != null) umbauen(h); return; }
        if (d > 45 * 45) return;
        if (h.moebel == null) {
            h.moebel = Einrichtung.bauen(h.spec, h.stil);
            h.moebelInst = new com.badlogic.gdx.graphics.g3d.ModelInstance(h.moebel);
            h.moebelInst.transform.setToTranslation(h.ox, h.oy, h.oz);
        }
        ctx.batch.render(h.moebelInst, stubenlicht);
        // Aus den eigenen Augen gesehen braucht die Stube eine Decke. Von oben schaue ich weiterhin ins offene Haus
        if (ch.blockcity.ui.Settings.firstPerson && inside(h, ctx.cam.position)) {
            if (decke == null) { ch.blockcity.weltraum.Bau b = new ch.blockcity.weltraum.Bau(); b.q(0xe4ddd0, 0, .06f, 0, 1, .12f, 1); decke = new com.badlogic.gdx.graphics.g3d.ModelInstance(b.modell(ch.blockcity.weltraum.Bau.glatt())); balken = new com.badlogic.gdx.graphics.g3d.ModelInstance(b.leeren().q(0xb8a68c, 0, 0, 0, 1, 1, 1).modell(ch.blockcity.weltraum.Bau.glatt())); }
            HouseBuilder.Spec s = h.spec; float mx = h.ox + s.x0() + s.w / 2, mz = h.oz + s.zf() + s.d / 2; decke.transform.setToTranslation(mx, h.oy + HouseBuilder.H + .1f, mz).scale(s.w, 1, s.d); ctx.batch.render(decke, stubenlicht); ctx.batch.flush();
            for (int i = 1; i * 3.4f < s.w - 1; i++) { balken.transform.setToTranslation(mx - s.w / 2 + i * 3.4f, h.oy + HouseBuilder.H + .02f, mz).scale(.2f, .18f, s.d); ctx.batch.render(balken, stubenlicht); ctx.batch.flush(); }
        }
    }

    /** Steht die Kamera in einem meiner Häuser? Dann gilt die Belichtung für Räume. */
    public boolean kameraDrin(Vector3 c) { if (unten != null || etage != null) return true; for (Home h : homes) if (h.spec != null && h.center.dst2(c) < 60 * 60 && c.y < h.oy + 9 && inside(h, c)) return true; return false; }
    /** Abends brennen nur die Lampen: etwas dunkler und wärmer. */
    private void stubenlicht(float nacht) {
        ((com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute) stubenlicht.get(com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute.AmbientLight)).color.set(MathUtils.lerp(.64f, .56f, nacht), MathUtils.lerp(.63f, .51f, nacht), MathUtils.lerp(.61f, .43f, nacht), 1);
        stubenSonne.color.set(MathUtils.lerp(.36f, .3f, nacht), MathUtils.lerp(.35f, .27f, nacht), MathUtils.lerp(.33f, .22f, nacht), 1);
    }
    private com.badlogic.gdx.graphics.g3d.ModelInstance decke, balken;
    /** Villen für die Fernsicht. */
    public void fern(java.util.function.Consumer<com.badlogic.gdx.graphics.g3d.ModelInstance> c) { for (Home h : homes) if (h.spec != null) { if (h.inst != null) c.accept(h.inst); if (h.roofInst != null) c.accept(h.roofInst); } }
    @Override
    public void render3d(GameWorld w, RenderContext ctx) {
        MarkerRenderer mr = MarkerRenderer.get();
        Vector3 pp = w.player.pos; stubenlicht(MathUtils.clamp(Math.abs(w.dayTime - 13) - 6, 0, 1));
        if (unten != null) { if (hallenBild != null) ctx.batch.render(hallenBild, stubenlicht); return; }
        if (raumBild != null) ctx.batch.render(raumBild, stubenlicht);
        if (etage != null && etage.art == Etagen.LABOR) return;
        for (Home h : homes) {
            float gr = h.spec == null ? 16 : h.spec.lot() * .75f;
            if (h.inst != null) ctx.draw(h.inst, h.center, gr);
            if (h.inst != null) moebel(ctx, h);
            if (h.spec != null) torZeichnen(ctx, h);
            if (h.roofInst != null && !inside(h, pp) && !(h == haus && !etage.turm)) ctx.draw(h.roofInst, h.center, gr + 6);
            float dx = h.poi.pos.x - pp.x, dz = h.poi.pos.z - pp.z;
            if (dx * dx + dz * dz > 220f * 220f) continue;
            if (h.owned) tint.set(0.3f, 0.8f, 1f, 1); else tint.set(1f, 0.9f, 0.3f, 1);
            if (h.spec == null) mr.pillar(ctx, h.poi.pos.x, 0f, h.poi.pos.z, 0.8f, 20f, tint);
            else {
                if (!inside(h, pp) && dx * dx + dz * dz > 100f) mr.pillar(ctx, h.poi.pos.x, h.oy, h.poi.pos.z, 0.5f, 20f, tint);
                else mr.groundRing(ctx, h.ox + h.spec.doorX(), h.oy + 0.12f, h.oz + h.spec.zf() + INNEN_Z, 1f, tint);
                if (h == nah || dx * dx + dz * dz < 80f * 80f) {
                    float g = h == nah ? offen * offen * (3 - 2 * offen) * -95f : 0;
                    blatt.transform.setToTranslation(h.ox + h.spec.doorX() - 0.88f, h.oy, h.oz + h.spec.zf() + 0.15f).rotate(Vector3.Y, g);
                    ctx.batch.render(blatt, ctx.env);
                }
            }
            if (h.owned) {
                tint.set(0.55f, 0.6f, 1f, 1);
                if (h.tief()) mr.groundRing(ctx, h.garage.x, h.oy, h.garage.z, 3.4f, tint);
            }
        }
    }
}
