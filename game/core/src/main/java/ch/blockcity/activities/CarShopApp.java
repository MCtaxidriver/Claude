package ch.blockcity.activities;

import ch.blockcity.economy.EconomySystem;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Player;
import ch.blockcity.missions.Places;
import ch.blockcity.economy.SaveSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleFactory;
import ch.blockcity.vehicles.VehicleType;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/** Handy-App AUTO KAUFEN: Fahrzeugliste mit Preis und Tempo, dann Farbwahl. Lieferung auf die naechste Strasse. */
public class CarShopApp extends PhoneApp {
    public static final int DELIVERY = 200;
    private static final int PREV = 1, NEXT = 2, BACK = 3, TYPE0 = 100, COL0 = 200, ROWS = 5;
    private static final float TOP_KMH = 60f; // m/s fuer volle Anzeige
    private final VehicleType[] list = new VehicleType[48];
    private int count, page;
    private VehicleType chosen;
    private final Vector3 tmp = new Vector3();
    /** Debug: letzte gekaufte Position. */
    public final Vector3 lastSpawn = new Vector3();

    @Override public String title() { return "AUTO KAUFEN"; }

    @Override
    public void onOpen() {
        super.onOpen();
        count = 0; page = 0; chosen = null;
        for (int i = 0; i < VehicleType.all().size && count < list.length; i++) {
            VehicleType t = VehicleType.all().get(i);
            if (t.buyable && t.price > 0) list[count++] = t;
        }
        // nach Preis sortieren (einfaches Einfuegen, nur beim Oeffnen)
        for (int i = 1; i < count; i++) {
            VehicleType v = list[i]; int j = i - 1;
            while (j >= 0 && list[j].price > v.price) { list[j + 1] = list[j]; j--; }
            list[j + 1] = v;
        }
    }

    public void debugChoose(int i) { if (i >= 0 && i < count) chosen = list[i]; }

    /** Debug: ersten leistbaren Typ in Weiss kaufen. */
    public boolean debugBuy() {
        for (int i = 0; i < count; i++) if (world.money >= list[i].price) { chosen = list[i]; return buy(0); }
        return false;
    }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        if (chosen == null) drawList(hud, x, y, w, h, m); else drawColors(hud, x, y, w, h, m);
    }

    private void drawList(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText("AUTO KAUFEN", x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        sb.setLength(0); sb.append("CHF ").append(world.money).append("  LIEFERUNG GRATIS, IM LADEN 20% GÜNSTIGER");
        hud.drawText(sb.toString(), x + m, y + h - m * 0.5f - hud.textHeight(0.9f) * 1.5f, 0.55f, GRAY, 0);
        float pagerH = hud.textHeight(1f) * 2.2f;
        float listTop = y + h - m * 0.5f - hud.textHeight(0.9f) * 2.6f;
        float rowH = (listTop - y - pagerH - m * 2.5f) / ROWS - m * 0.4f;
        int pages = Math.max(1, (count + ROWS - 1) / ROWS);
        page = MathUtils.clamp(page, 0, pages - 1);
        for (int r = 0; r < ROWS; r++) {
            int i = page * ROWS + r;
            if (i >= count) break;
            VehicleType t = list[i];
            boolean ok = world.money >= t.price;
            float ry = listTop - (r + 1) * (rowH + m * 0.4f) + m * 0.4f;
            hud.box(x + m, ry, w - 2 * m, rowH, ok ? 0.2f : 0.15f, ok ? 0.38f : 0.17f, ok ? 0.3f : 0.2f, 1f);
            Color sw = swatch(t);
            hud.box(x + m * 1.4f, ry + m * 0.5f, rowH * 0.3f, rowH - m, sw.r, sw.g, sw.b, ok ? 1f : 0.5f);
            float tx = x + m * 1.4f + rowH * 0.3f + m * 0.8f;
            fit(hud, t.displayName.toUpperCase(), tx, ry + rowH - m * 0.5f, w - 2 * m - (tx - x) - m * 8f, 0.72f, ok ? WHITE : GRAY, 0);
            sb.setLength(0); sb.append(price(t.price));
            hud.drawText(sb.toString(), x + w - m * 1.6f, ry + rowH - m * 0.5f, 0.6f, ok ? GOLD : RED, 2);
            sb.setLength(0); sb.append(EconomySystem.shopLabel(t)).append(": ").append(price(EconomySystem.shopPrice(t.price)));
            fit(hud, sb.toString(), tx, ry + rowH * 0.55f, w - 2 * m - (tx - x) - m, 0.5f, GRAY, 0);
            float bw0 = w - 2 * m - (tx - x) - m * 9f, bh0 = rowH * 0.14f, by0 = ry + m * 0.5f;
            hud.box(tx, by0, bw0, bh0, 0.05f, 0.06f, 0.08f, 1f);
            float f = Math.min(1f, t.maxSpeed / TOP_KMH);
            hud.box(tx, by0, bw0 * f, bh0, ok ? 0.3f : 0.4f, ok ? 0.8f : 0.4f, ok ? 0.4f : 0.4f, 1f);
            sb.setLength(0); sb.append((int) (t.maxSpeed * 3.6f)).append(" KM/H");
            hud.drawText(sb.toString(), x + w - m * 1.6f, by0 + bh0 / 2 + hud.textHeight(0.5f) / 2, 0.5f, GRAY, 2);
            if (ok) region(x + m, ry, w - 2 * m, rowH, TYPE0 + i);
        }
        float pw0 = (w - 4 * m) / 4f, py0 = y + m * 0.3f;
        if (pages > 1) {
            btn(hud, x + m, py0, pw0, pagerH, "<", 1f, 0.25f, 0.3f, 0.4f, PREV);
            btn(hud, x + w - m - pw0, py0, pw0, pagerH, ">", 1f, 0.25f, 0.3f, 0.4f, NEXT);
            sb.setLength(0); sb.append(page + 1).append(" / ").append(pages);
            hud.drawText(sb.toString(), x + w / 2, py0 + pagerH / 2 + hud.textHeight(0.8f) / 2, 0.8f, WHITE, 1);
        }
    }

    private void drawColors(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText(chosen.displayName.toUpperCase(), x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        sb.setLength(0); sb.append("FARBE WÄHLEN: ").append(price(chosen.price)).append(" INKL. LIEFERUNG");
        fit(hud, sb.toString(), x + m, y + h - m * 0.5f - hud.textHeight(0.9f) * 1.5f, w - 2 * m, 0.6f, GRAY, 0);
        float top = y + h - m * 0.5f - hud.textHeight(0.9f) * 2.6f;
        int n = EconomySystem.colorCount();
        float cw = (w - 3 * m) / 2f, rows = (n + 1) / 2;
        float bh = Math.min(hud.textHeight(1f) * 2.4f, (top - y - m * 1.5f - hud.textHeight(1f) * 2.4f) / rows - m * 0.4f);
        for (int i = 0; i < n; i++) {
            float cx = x + m + (i % 2) * (cw + m), cy = top - (i / 2 + 1) * (bh + m * 0.4f);
            hud.box(cx, cy, cw, bh, 0.2f, 0.24f, 0.3f, 1f);
            Color c = EconomySystem.carColor(i);
            hud.box(cx + m * 0.5f, cy + m * 0.5f, bh - m, bh - m, c.r, c.g, c.b, 1f);
            fit(hud, EconomySystem.colorName(i).toUpperCase(), cx + bh + m * 0.2f, cy + bh / 2 + hud.textHeight(0.7f) / 2, cw - bh - m, 0.7f, WHITE, 0);
            region(cx, cy, cw, bh, COL0 + i);
        }
        float bb = hud.textHeight(1f) * 2.2f;
        btn(hud, x + m, y + m * 0.3f, w - 2 * m, bb, "ZURÜCK ZUR LISTE", 0.8f, 0.4f, 0.25f, 0.25f, BACK);
    }

    private static String price(int p) {
        // "CHF 12'000"
        return "CHF " + (p >= 1000 ? (p / 1000) + "'" + String.format("%03d", p % 1000) : String.valueOf(p));
    }

    private static Color swatch(VehicleType t) {
        Color best = null; float bs = -1f;
        if (t.paints != null) for (int i = 0; i < t.paints.length; i++) {
            Color c = t.paints[i];
            if (c == null) continue;
            float sat = Math.max(c.r, Math.max(c.g, c.b)) - Math.min(c.r, Math.min(c.g, c.b));
            if (sat > bs) { bs = sat; best = c; }
        }
        return best != null && bs > 0.12f ? best : Color.GRAY;
    }

    @Override
    protected void press(int id) {
        if (id == PREV) page = Math.max(0, page - 1);
        else if (id == NEXT) page++;
        else if (id == BACK) chosen = null;
        else if (id >= COL0) buy(id - COL0);
        else if (id >= TYPE0) { int i = id - TYPE0; if (i < count) chosen = list[i]; }
    }

    private boolean buy(int colorIdx) {
        VehicleType t = chosen;
        EconomySystem eco = EconomySystem.get(world);
        if (t == null || eco == null) return false;
        ch.blockcity.home.HomeSystem hs = ch.blockcity.home.HomeSystem.get(world);
        if (hs != null && hs.freeSlots() <= 0) { say("Kein Garagenplatz frei", 2.5f); return false; }
        if (!world.spendMoney(t.price, t.displayName + " gekauft")) { say("Zu wenig Geld", 2f); return false; }
        Player p = world.player;
        Places.nearestRoad(world.city, p.pos.x, p.pos.z, tmp);
        float yaw = Places.roadYaw(world.city, tmp.x, tmp.z);
        float dx = tmp.x - p.pos.x, dz = tmp.z - p.pos.z;
        if (dx * dx + dz * dz < 36f) { tmp.x += MathUtils.sin(yaw) * 9f; tmp.z += MathUtils.cos(yaw) * 9f; }
        Color c = EconomySystem.carColor(colorIdx);
        Car car = VehicleFactory.create(world, t.id, tmp.x, tmp.z, yaw, c);
        eco.registerCar(car, c);
        if (hs != null) hs.addCar(t.id, Color.rgba8888(c), car);
        lastSpawn.set(car.pos);
        chosen = null;
        world.toast("Dein neuer " + t.displayName + " steht auf der Strasse. Er gehört jetzt zu deiner Garage.", 4f, GREEN);
        SaveSystem s = SaveSystem.get(world);
        if (s != null) s.save();
        if (closePhone != null) closePhone.run();
        return true;
    }
}
