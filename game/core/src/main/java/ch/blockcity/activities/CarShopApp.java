package ch.blockcity.activities;

import ch.blockcity.economy.EconomySystem;
import ch.blockcity.city.CityMap.PointOfInterest;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.ui.Hud;
import ch.blockcity.vehicles.VehicleType;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Ich zeige den Ladenpreis und navigiere zum passenden Händler. */
public class CarShopApp extends PhoneApp {
    /** Bringen kostet 200 und dazu etwas vom Wert, ein Superauto fährt niemand gratis durch die Stadt. */
    public static final int DELIVERY = 200;
    public static int bringen(VehicleType t) { return DELIVERY + (t == null ? 0 : t.price / 5000 * 10); }
    private static final int PREV = 1, NEXT = 2, TYPE0 = 100, ROWS = 4;
    private static final float TOP_KMH = 60f; // m/s fuer volle Anzeige
    private final VehicleType[] list = new VehicleType[48];
    private int count, page;
    private final PointOfInterest[] ziel = new PointOfInterest[list.length];
    private final String[] preis = new String[list.length], name = new String[list.length];
    @Override public String title() { return "HÄNDLER"; }

    @Override
    public void onOpen() {
        super.onOpen();
        count = 0; page = 0;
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
        for (int i = 0; i < count; i++) {
            VehicleType typ = list[i];
            String art = EconomySystem.sells("bike_shop", typ) ? "bike_shop"
                    : EconomySystem.sells("luxury_shop", typ) ? "luxury_shop" : "car_shop";
            ziel[i] = world.city.nearestPoi(art, world.player.pos);
            preis[i] = MenuUi.chf(EconomySystem.shopPrice(typ.price));
            name[i] = typ.displayName.toUpperCase(java.util.Locale.ROOT);
        }
    }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        hud.drawText("HÄNDLER", x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        fit(hud, "TIPPE AUF EIN MODELL FÜR DIE ROUTE ZUM LADEN", x + m,
                y + h - m * 0.5f - hud.textHeight(0.9f) * 1.6f, w * .74f, 0.75f, GRAY, 0);
        float pagerH = hud.textHeight(1f) * 2.2f;
        float listTop = y + h - m * 0.5f - hud.textHeight(0.9f) * 3.1f;
        float rowH = (listTop - y - pagerH - m * 2.5f) / ROWS - m * 0.4f;
        int pages = Math.max(1, (count + ROWS - 1) / ROWS);
        page = MathUtils.clamp(page, 0, pages - 1);
        for (int r = 0; r < ROWS; r++) {
            int i = page * ROWS + r;
            if (i >= count) break;
            VehicleType t = list[i];
            boolean ok = world.money >= EconomySystem.shopPrice(t.price);
            float ry = listTop - (r + 1) * (rowH + m * 0.4f) + m * 0.4f;
            box(hud, x + m, ry, w - 2 * m, rowH, ok ? 0.2f : 0.15f, ok ? 0.38f : 0.17f, ok ? 0.3f : 0.2f, 1f);
            Color sw = swatch(t);
            box(hud, x + m * 1.4f, ry + m * 0.5f, rowH * 0.3f, rowH - m, sw.r, sw.g, sw.b, ok ? 1f : 0.5f);
            float tx = x + m * 1.4f + rowH * 0.3f + m * 0.8f;
            fit(hud, name[i], tx, ry + rowH - m * 0.5f, w - 2 * m - (tx - x) - m * 8f, 0.85f, ok ? WHITE : GRAY, 0);
            hud.drawText(preis[i], x + w - m * 1.6f, ry + rowH - m * 0.5f, 0.8f, ok ? GOLD : RED, 2);
            sb.setLength(0); sb.append("GPS  ").append(ziel[i] == null ? "Kein Standort" : ziel[i].name);
            fit(hud, sb.toString(), tx, ry + rowH * 0.55f, w - 2 * m - (tx - x) - m, 0.75f, GRAY, 0);
            float bw0 = w - 2 * m - (tx - x) - m * 9f, bh0 = rowH * 0.14f, by0 = ry + m * 0.5f;
            box(hud, tx, by0, bw0, bh0, 0.05f, 0.06f, 0.08f, 1f);
            float f = Math.min(1f, t.maxSpeed / TOP_KMH);
            box(hud, tx, by0, bw0 * f, bh0, ok ? 0.3f : 0.4f, ok ? 0.8f : 0.4f, ok ? 0.4f : 0.4f, 1f);
            sb.setLength(0); sb.append((int) (t.maxSpeed * 3.6f)).append(" KM/H");
            hud.drawText(sb.toString(), x + w - m * 1.6f, by0 + bh0 / 2 + hud.textHeight(0.75f) / 2, 0.75f, GRAY, 2);
            if (ziel[i] != null) region(x + m, ry, w - 2 * m, rowH, TYPE0 + i);
        }
        float pw0 = (w - 4 * m) / 4f, py0 = y + m * 0.3f;
        if (pages > 1) {
            btn(hud, x + m, py0, pw0, pagerH, "<", 1f, 0.25f, 0.3f, 0.4f, PREV);
            btn(hud, x + w - m - pw0, py0, pw0, pagerH, ">", 1f, 0.25f, 0.3f, 0.4f, NEXT);
            sb.setLength(0); sb.append(page + 1).append(" / ").append(pages);
            hud.drawText(sb.toString(), x + w / 2, py0 + pagerH / 2 + hud.textHeight(0.8f) / 2, 0.8f, WHITE, 1);
        }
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
        else if (id >= TYPE0 && id - TYPE0 < count) routeZumLaden(ziel[id - TYPE0]);
    }

    void ersteRoute() { press(TYPE0); }
}
