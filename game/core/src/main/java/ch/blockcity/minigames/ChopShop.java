package ch.blockcity.minigames;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleType;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.math.Vector3;

/** Autoverwertung: Auto in die Zone fahren, kurz stehen bleiben, Geld erhalten. Wunschliste mit Bonus. */
final class ChopShop {
    static final float R = 7f, DWELL = 1.6f, REFRESH = 300f;
    final Minigames mg;
    final GameWorld w;
    boolean ok;
    float x, z, dwell, nextRefresh;
    final String[] wish = new String[3];
    private ModelInstance inst;
    private final Color ringCol = new Color(1f, 0.55f, 0.1f, 1f), ringGo = new Color(0.3f, 1f, 0.4f, 1f);
    private final Vector3 tmp = new Vector3();
    private float[] mark = new float[5];
    private String lastInfo = "";

    ChopShop(Minigames mg) {
        this.mg = mg; this.w = mg.w;
        CityMap city = w.city;
        float[] o = new float[2];
        Vector3 anchor = new Vector3(city.playerSpawn);
        CityMap.PointOfInterest sp = city.nearestPoi("spawn", anchor);
        if (sp != null) anchor.set(sp.pos);
        // zuerst Industriegebiet, sonst irgendwo nahe Start (grosse Flaeche, damit Autos hineinpassen)
        if (Sites.find(city, anchor.x, anchor.z, 3, 3, 8, 230, CityMap.D_INDUSTRIAL, o) || Sites.find(city, anchor.x, anchor.z, 3, 3, 8, 230, -1, o)) {
            ok = true; x = o[0]; z = o[1];
            city.pois.add(new CityMap.PointOfInterest("chop_shop", "Autoverwertung", x, z));
            inst = new ModelInstance(Sites.chop);
            inst.transform.setToTranslation(x, Sites.ground(w, x, z), z);
        }
        refresh();
    }

    void refresh() {
        nextRefresh = w.time + REFRESH;
        VehicleType[] pool = new VehicleType[VehicleType.all().size];
        int n = 0;
        for (VehicleType t : VehicleType.all()) {
            if (t.police || t.style == VehicleType.STYLE_BIKE && false || t.id.equals("ambulance") || t.id.equals("firetruck") || t.id.equals("bus") || t.id.equals("truck")) continue;
            pool[n++] = t;
        }
        for (int i = 0; i < wish.length; i++) {
            for (int tries = 0; tries < 20; tries++) {
                String id = pool[w.rnd.nextInt(Math.max(1, n))].id;
                boolean dup = false;
                for (int j = 0; j < i; j++) if (id.equals(wish[j])) dup = true;
                if (!dup) { wish[i] = id; break; }
            }
        }
    }

    boolean wished(Car c) {
        if (c.type == null) return false;
        for (String s : wish) if (c.type.id.equals(s)) return true;
        return false;
    }

    int value(Car c) {
        float hf = Math.max(0.1f, Math.min(1f, c.health / Math.max(1f, c.maxHealth)));
        float v = c.type.price * (0.12f + 0.18f * hf);
        if (c.type.police) v = Math.max(v, 3000f) * 1.4f;
        if (wished(c)) v *= 1.5f;
        return Math.max(50, Math.round(v / 10f) * 10);
    }

    String menuText() {
        StringBuilder sb = new StringBuilder("Klaue Autos und fahre sie in die Autoverwertung (Industriegebiet, GPS im Menü). Kurz stehen bleiben, dann wird das Auto abgekauft: Preis nach Modell und Zustand, Polizeiautos mehr (aber Fahndung).\nWUNSCHLISTE (+50 %):");
        for (String id : wish) {
            VehicleType t = VehicleType.get(id);
            sb.append("\n- ").append(t != null ? t.displayName : id);
        }
        int left = Math.max(0, (int) (nextRefresh - w.time));
        sb.append("\nNeue Liste in ").append(left / 60).append(":").append(left % 60 < 10 ? "0" : "").append(left % 60);
        sb.append("\nVerkaufte Autos: ").append(Minigames.carsSold);
        return sb.toString();
    }

    void update(float dt) {
        if (w.time >= nextRefresh) { refresh(); w.toast("Autoverwertung: neue Wunschliste", 3f, ringCol); }
        if (!ok) return;
        Player p = w.player;
        Vehicle v = p.vehicle;
        if (v == null || !(v instanceof Car) || ((Car) v).type == null || p.dead || Minigames.zombieActive) { dwell = 0; return; }
        float dx = v.pos.x - x, dz = v.pos.z - z;
        if (dx * dx + dz * dz > R * R) { dwell = 0; return; }
        if (Math.abs(v.speed) > 4f) { dwell = 0; return; }
        dwell += dt;
        if (dwell >= DWELL) sell((Car) v);
    }

    private void sell(Car c) {
        dwell = 0;
        int val = value(c);
        boolean wishCar = wished(c), police = c.type.police;
        String name = c.displayName;
        Player p = w.player;
        p.exitVehicle(w);
        c.removed = true;
        c.driver = null;
        w.addMoney(val, "Auto verkauft: " + name + (wishCar ? " (Wunschliste!)" : ""));
        Minigames.carsSold++;
        if (wishCar) { // Wunsch erfuellt: neues Modell an dessen Stelle
            for (int i = 0; i < wish.length; i++) if (c.type.id.equals(wish[i])) { wish[i] = null; }
            refresh();
        }
        if (police) { if (w.wantedLevel < 2) w.wantedLevel = 2; w.reportCrime("police_car", p.pos, 3); }
        mg.save();
    }

    void render3d(RenderContext ctx, Hud hud) {
        if (!ok) return;
        tmp.set(x, 0, z);
        ctx.draw(inst, tmp, 16f);
        MarkerRenderer mr = MarkerRenderer.get();
        float gy = Sites.ground(w, x, z);
        mr.groundRing(ctx, x, gy + 0.1f, z, R, dwell > 0 ? ringGo : ringCol);
        if (hud != null) { mark[0] = x; mark[1] = z; mark[2] = 1f; mark[3] = 0.55f; mark[4] = 0.1f; hud.markers.add(mark); }
    }

    void drawHud(Hud hud) {
        if (dwell <= 0f) return;
        float W = hud.W(), H = hud.H();
        Car c = w.player.vehicle instanceof Car ? (Car) w.player.vehicle : null;
        hud.drawText("VERKAUFE... " + (c != null ? value(c) + " CHF" : ""), W / 2, H * 0.62f, 1.2f, Ui.GOLD, 1);
        hud.box(W * 0.4f, H * 0.52f, W * 0.2f, H * 0.03f, 0, 0, 0, 0.6f);
        hud.box(W * 0.4f, H * 0.52f, W * 0.2f * Math.min(1f, dwell / DWELL), H * 0.03f, 0.3f, 0.9f, 0.4f, 0.95f);
    }
}
