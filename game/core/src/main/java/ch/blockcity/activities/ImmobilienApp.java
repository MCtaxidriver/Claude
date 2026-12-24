package ch.blockcity.activities;

import ch.blockcity.economy.EconomySystem;
import ch.blockcity.economy.Immobilien;
import ch.blockcity.nav.Navigator;
import ch.blockcity.city.CityMap;
import ch.blockcity.ui.Hud;

/** Handy-App IMMOBILIEN: Objekte kaufen, Mieteinnahmen einmal pro Spieltag. */
public class ImmobilienApp extends PhoneApp {
    @Override public String title() { return "IMMOBILIEN"; }

    /** Debug: Starttab (1 = Häuser in der Stadt). */
    public static int startTab;
    private int tab, seite;
    private static final int PRO_SEITE = 5;
    private int seiten(int n) { return (n + PRO_SEITE - 1) / PRO_SEITE; }
    /** Blättern unten rechts, nur wenn es mehr als eine Seite gibt. */
    private void blaettern(Hud hud, float x, float y, float w, float m, int n) {
        if (seiten(n) < 2) return;
        btn(hud, x + w - m - w * 0.3f, y + m * 0.3f, w * 0.3f, m * 2.6f, "SEITE " + (seite + 1) + "/" + seiten(n) + "  >", 0.8f, 0.25f, 0.3f, 0.45f, 110);
    }
    private String[] pRow;

    @Override public void onOpen() { super.onOpen(); tab = startTab; startTab = 0; seite = 0;
        String s = System.getenv("BLOCKCITY_IMMO"); // nur zum Testen am PC: Reiter und Seite, etwa 21
        if (s != null) { tab = s.charAt(0) - '0'; seite = s.charAt(1) - '0'; }
    }

    private void drawCity(Hud hud, float x, float y, float w, float h, float m, float top, float bottom) {
        EconomySystem es = EconomySystem.get(world);
        if (es == null) return;
        int n = es.propCount();
        if (pRow == null || pRow.length != n) {
            pRow = new String[n];
            for (int i = 0; i < n; i++)
                pRow[i] = "CHF " + es.propPrice(i) + "  ->  CHF " + es.propIncome(i) * 20 + " PRO TAG";
        }
        float gap = m * 0.3f, rh = Math.min((top - bottom - gap * (PRO_SEITE - 1)) / PRO_SEITE, m * 6.5f);
        blaettern(hud, x, y, w, m, n);
        float bw = w * 0.2f;
        for (int i = seite * PRO_SEITE; i < Math.min(n, (seite + 1) * PRO_SEITE); i++) {
            float ry = top - (i % PRO_SEITE + 1) * rh - i % PRO_SEITE * gap;
            boolean own = es.propOwned(i);
            box(hud, x + m, ry, w - 2 * m, rh, own ? 0.15f : 0.18f, own ? 0.35f : 0.22f, own ? 0.25f : 0.3f, 1f);
            float tx = x + m * 1.5f, mw = w - 2 * m - 2 * bw - m * 3f;
            fit(hud, es.propName(i), tx, ry + rh - rh * 0.14f, mw, 0.8f, WHITE, 0);
            fit(hud, pRow[i], tx, ry + rh * 0.5f, mw, 0.75f, own ? GREEN : GRAY, 0);
            float bx = x + w - m * 1.5f - bw, bh = rh * 0.7f, by = ry + (rh - bh) / 2;
            btn(hud, bx, by, bw, bh, "ROUTE", 0.8f, 0.2f, 0.4f, 0.65f, 200 + i);
            btn(hud, bx - bw - m * 0.4f, by, bw, bh, "KARTE", 0.8f, 0.45f, 0.35f, 0.15f, 500 + i);
            if (own) fit(hud, "GEKAUFT", x + w - m * 2.4f - 2 * bw, ry + rh - rh * 0.14f, bw, 0.75f, GREEN, 2);
        }
    }

    private void drawHomes(Hud hud, float x, float y, float w, float h, float m, float top, float bottom) {
        ch.blockcity.home.HomeSystem hs = ch.blockcity.home.HomeSystem.get(world);
        if (hs == null) return;
        int n = hs.homes.length;
        float gap = m * 0.3f, rh = Math.min((top - bottom - gap * (PRO_SEITE - 1)) / PRO_SEITE, m * 6.5f);
        blaettern(hud, x, y, w, m, n);
        float bw = w * 0.2f;
        for (int i = seite * PRO_SEITE; i < Math.min(n, (seite + 1) * PRO_SEITE); i++) {
            ch.blockcity.home.HomeSystem.Home hm = hs.homes[i];
            float ry = top - (i % PRO_SEITE + 1) * rh - i % PRO_SEITE * gap;
            box(hud, x + m, ry, w - 2 * m, rh, hm.owned ? 0.15f : 0.18f, hm.owned ? 0.28f : 0.22f, hm.owned ? 0.42f : 0.3f, 1f);
            float tx = x + m * 1.5f, mw = w - 2 * m - 2 * bw - m * 3f;
            fit(hud, hm.name.toUpperCase(java.util.Locale.ROOT), tx, ry + rh - rh * 0.14f, mw, 0.8f, WHITE, 0);
            sb.setLength(0);
            if (hm.owned) sb.append("GEHÖRT DIR  GARAGE ").append(hm.count).append("/").append(hm.cap);
            else sb.append(hm.price == 0 ? "GRATIS" : "CHF " + hm.price).append("  GARAGE FÜR ").append(hm.cap).append(hm.cap == 1 ? " AUTO" : " AUTOS");
            fit(hud, sb.toString(), tx, ry + rh * 0.5f, mw, 0.75f, hm.owned ? GREEN : GRAY, 0);
            float bx = x + w - m * 1.5f - bw, bh = rh * 0.7f, by = ry + (rh - bh) / 2;
            btn(hud, bx, by, bw, bh, hm.owned ? "ROUTE" : "ANSCHAUEN", 0.8f, 0.2f, 0.4f, 0.65f, 300 + i);
            btn(hud, bx - bw - m * 0.4f, by, bw, bh, "KARTE", 0.8f, 0.45f, 0.35f, 0.15f, 600 + i);
        }
    }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Immobilien im = Immobilien.get(world);
        if (im == null) return;
        hud.drawText("IMMOBILIEN", x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        sb.setLength(0);
        if (tab == 2) sb.append("BETT, GARAGE UND STARTORT");
        else { EconomySystem es0 = EconomySystem.get(world); sb.append("EINNAHMEN: CHF ").append(im.dailyIncome() + (es0 != null ? es0.incomePerMinute() * 20 : 0)).append(" PRO SPIELTAG"); }
        fit(hud, sb.toString(), x + w - m, y + h - m * 0.5f, w * 0.68f, 0.75f, tab == 2 ? GRAY : GREEN, 2);
        float th = hud.textHeight(0.9f), tabH = th * 2.4f, tabW = (w - 2 * m - m * 0.4f) / 3f;
        float tabY = y + h - m * 0.5f - th - m * 0.4f - tabH;
        String[] tl = {"GELD: MIETOBJEKTE", "GELD: GESCHÄFTE", "WOHNEN: HÄUSER"};
        for (int t = 0; t < 3; t++) {
            boolean on = tab == t, home = t == 2;
            btn(hud, x + m + t * (tabW + m * 0.2f), tabY, tabW, tabH, tl[t], 0.8f, on ? (home ? 0.25f : 0.25f) : 0.15f, on ? (home ? 0.4f : 0.5f) : 0.2f, on ? (home ? 0.65f : 0.35f) : 0.25f, 100 + t);
        }
        if (tab == 1) { drawCity(hud, x, y, w, h, m, tabY - m * 0.4f, y + m * 3.2f); return; }
        if (tab == 2) { drawHomes(hud, x, y, w, h, m, tabY - m * 0.4f, y + m * 3.2f); return; }
        float top = tabY - m * 0.4f, bottom = y + m * 3.2f;
        float gap = m * 0.3f, rh = (top - bottom - gap * (PRO_SEITE - 1)) / PRO_SEITE;
        blaettern(hud, x, y, w, m, Immobilien.N);
        float bw = w * 0.2f;
        ch.blockcity.world.Orte orte = ch.blockcity.world.Orte.get(world);
        for (int i = seite * PRO_SEITE; i < Math.min(Immobilien.N, (seite + 1) * PRO_SEITE); i++) {
            float ry = top - (i % PRO_SEITE + 1) * rh - i % PRO_SEITE * gap;
            boolean own = im.owns(i);
            box(hud, x + m, ry, w - 2 * m, rh, own ? 0.15f : 0.18f, own ? 0.35f : 0.22f, own ? 0.25f : 0.3f, 1f);
            float tx = x + m * 1.5f, mw = w - 2 * m - 2 * bw - m * 3f;
            fit(hud, Immobilien.NAMES[i], tx, ry + rh - rh * 0.14f, mw, 0.8f, WHITE, 0);
            sb.setLength(0); sb.append("CHF ").append(Immobilien.PRICE[i]).append("  ->  CHF ").append(Immobilien.INCOME[i]).append(" PRO TAG");
            fit(hud, sb.toString(), tx, ry + rh * 0.5f, mw, 0.75f, own ? GREEN : GRAY, 0);
            float bx = x + w - m * 1.5f - bw, bh = rh * 0.7f, by = ry + (rh - bh) / 2;
            if (orte != null && orte.miet[i] != null) btn(hud, bx - bw - m * 0.4f, by, bw, bh, "KARTE", 0.8f, 0.45f, 0.35f, 0.15f, 400 + i);
            if (own) box(hud, bx, by, bw, bh, 0.1f, 0.2f, 0.15f, 1f);
            else btn(hud, bx, by, bw, bh, "KAUFEN", 0.8f, world.money >= Immobilien.PRICE[i] ? 0.2f : 0.35f, world.money >= Immobilien.PRICE[i] ? 0.55f : 0.3f, world.money >= Immobilien.PRICE[i] ? 0.3f : 0.3f, i);
            if (own) fit(hud, "BESITZT", bx + bw / 2, by + bh / 2 + hud.textHeight(0.8f) / 2, bw - 8f, 0.8f, GREEN, 1);
        }
    }

    @Override
    protected void press(int id) {
        if (id >= 100 && id <= 102) { tab = id - 100; seite = 0; return; }
        if (id == 110) {
            int n = tab == 1 ? EconomySystem.get(world).propCount() : tab == 2 ? ch.blockcity.home.HomeSystem.get(world).homes.length : Immobilien.N;
            seite = (seite + 1) % seiten(n);
            return;
        }
        if (id >= 400) { // Auf der grossen Karte zeigen
            CityMap.PointOfInterest p = id >= 600 ? ch.blockcity.home.HomeSystem.get(world).homes[id - 600].poi : id >= 500 ? EconomySystem.get(world).propPoi(id - 500) : ch.blockcity.world.Orte.get(world).miet[id - 400];
            if (closePhone != null) closePhone.run();
            if (p != null && ch.blockcity.nav.MapScreen.instance != null) ch.blockcity.nav.MapScreen.instance.zeige(p);
            return;
        }
        if (id >= 300) { // Wohnhaus: Route (kaufen vor Ort an der Haustür)
            ch.blockcity.home.HomeSystem hs = ch.blockcity.home.HomeSystem.get(world);
            Navigator nav = Navigator.get(world);
            int i = id - 300;
            if (hs == null || nav == null || i >= hs.homes.length) return;
            CityMap.PointOfInterest poi = hs.homes[i].poi;
            nav.setWaypoint(poi.pos.x, poi.pos.z, poi.name);
            nav.refresh(world);
            if (closePhone != null) closePhone.run();
            return;
        }
        if (id >= 200) {
            EconomySystem es = EconomySystem.get(world);
            Navigator nav = Navigator.get(world);
            int i = id - 200;
            if (es == null || nav == null || i >= es.propCount()) return;
            CityMap.PointOfInterest poi = es.propPoi(i);
            nav.setWaypoint(poi.pos.x, poi.pos.z, poi.name);
            nav.refresh(world);
            if (closePhone != null) closePhone.run();
            return;
        }
        Immobilien im = Immobilien.get(world);
        if (im == null || id < 0 || id >= Immobilien.N) return;
        if (im.owns(id)) say("Gehört dir schon", 2f);
        else if (im.buy(id)) say("Gekauft! Miete jeden Tag", 2.5f);
        else say("Zu wenig Geld", 2f);
    }
}
