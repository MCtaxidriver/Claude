package ch.blockcity.activities;

import ch.blockcity.city.CityMap;
import ch.blockcity.economy.Grundbuch;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.home.HomeSystem;
import ch.blockcity.nav.Navigator;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;

/**
 * Handy-App IMMOBILIEN. Alles lässt sich hier kaufen: Häuser zum Wohnen, Geschäfte und Mietobjekte.
 * Reiter: KAUFEN (alle Geschäfte), WOHNEN (Häuser), MEINE (Ausbau, Verkauf, Angebote), STRASSEN (Monopole), SPIELER (Rangliste, Geschenke).
 */
public class ImmobilienApp extends PhoneApp {
    @Override public String title() { return "IMMOBILIEN"; }

    /** Debug: Starttab. */
    public static int startTab;
    private static final int PRO = 5, KAUFEN = 0, WOHNEN = 1, MEINE = 2, STRASSEN = 3, SPIELER = 4;
    private static final int T0 = 100, VOR = 110, ZURUECK = 111, ORDNUNG = 112, FILTER = 113, A = 200, B = 300, C = 400, D0 = 500, G0 = 600;
    private static final String[] REITER = {"GESCHÄFTE", "WOHNEN", "MEINE", "STRASSEN", "SPIELER"}, SORT = {"NAH", "GÜNSTIG", "TEUER", "ERTRAG"};
    private int tab, seite, sort, filter;
    /** Offenes Objekt oder Haus mit allen Knöpfen, null = Liste. */
    private Grundbuch.Objekt offen; private HomeSystem.Home haus;
    private boolean freunde;
    private final Array<Grundbuch.Objekt> liste = new Array<>();
    private final Color farbe = new Color();

    @Override public void onOpen() { super.onOpen(); tab = startTab; startTab = 0; seite = 0; offen = null; haus = null; freunde = false;
        String s = System.getenv("BLOCKCITY_IMMO"); // nur zum Testen am PC: Reiter und Seite, etwa 21
        if (s != null) { tab = s.charAt(0) - '0'; seite = s.charAt(1) - '0'; }
        fuellen();
    }
    @Override public boolean back() { if (freunde) { freunde = false; return true; } if (offen != null || haus != null) { offen = null; haus = null; return true; } return false; }

    private float weit(CityMap.PointOfInterest p) { return p == null ? 1e9f : (float) Math.hypot(p.pos.x - world.player.pos.x, p.pos.z - world.player.pos.z); }
    private void fuellen() {
        Grundbuch g = Grundbuch.get(world);
        liste.clear();
        for (Grundbuch.Objekt o : g.alle()) if (tab == MEINE ? g.mein(o) : !g.mein(o) && (filter == 0 || o.art == filter)) liste.add(o);
        if (tab == MEINE || sort == 3) liste.sort((a, b) -> g.ertrag(b) - g.ertrag(a));
        else if (sort == 1) liste.sort((a, b) -> a.preis - b.preis);
        else if (sort == 2) liste.sort((a, b) -> b.preis - a.preis);
        else liste.sort((a, b) -> Float.compare(weit(a.ort), weit(b.ort)));
    }
    private int zahl() { return tab == WOHNEN ? HomeSystem.get(world).homes.length : tab == STRASSEN ? Grundbuch.get(world).strassen() : tab == SPIELER ? Netz.zusammen() ? Netz.inst.leute.size : 0 : liste.size; }
    private int seiten() { return Math.max(1, (zahl() + PRO - 1) / PRO); }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Grundbuch g = Grundbuch.get(world);
        if (g == null) return;
        hud.drawText("IMMOBILIEN", x + m, y + h - m * .5f, .9f, GOLD, 0);
        fit(hud, "EINNAHMEN " + MenuUi.chf(Math.round(g.proMinute() * Faehigkeiten.vermieter())) + " PRO MINUTE", x + w - m, y + h - m * .5f, w * .6f, .75f, GREEN, 2);
        float th = hud.textHeight(.9f), tabH = th * 2.3f, tabW = (w - 2 * m - m * .8f) / 5, tabY = y + h - m * .5f - th - m * .4f - tabH;
        for (int t = 0; t < 5; t++) { boolean on = tab == t; btn(hud, x + m + t * (tabW + m * .2f), tabY, tabW, tabH, REITER[t], .8f, on ? .25f : .15f, on ? .5f : .2f, on ? .4f : .25f, T0 + t); }
        float top = tabY - m * .4f, bottom = y + m * 3.2f, gap = m * .3f, rh = Math.min((top - bottom - gap * (PRO - 1)) / PRO, m * 6.5f), bw = w * .19f;
        if (offen != null || haus != null) { einzeln(hud, g, x + m, y + m * .4f, w - 2 * m, top - y - m * .4f, m); return; }
        seite = Math.min(seite, seiten() - 1);
        if (tab == KAUFEN) { btn(hud, x + m, y + m * .3f, w * .24f, m * 2.6f, "ZUERST: " + SORT[sort], .75f, .25f, .3f, .45f, ORDNUNG); btn(hud, x + m * 1.3f + w * .24f, y + m * .3f, w * .3f, m * 2.6f, Grundbuch.ART[filter], .75f, .25f, .3f, .45f, FILTER); }
        if (seiten() > 1) { btn(hud, x + w - m - w * .12f, y + m * .3f, w * .12f, m * 2.6f, ">", 1, .25f, .3f, .45f, VOR); btn(hud, x + w - m - w * .36f, y + m * .3f, w * .12f, m * 2.6f, "<", 1, .25f, .3f, .45f, ZURUECK); hud.drawText((seite + 1) + "/" + seiten(), x + w - m - w * .18f, y + m * .3f + m * 1.3f + hud.textHeight(.75f) / 2, .75f, WHITE, 1); }
        if (zahl() == 0) fit(hud, tab == SPIELER ? "KEINE MITSPIELER. IM MEHRSPIELER SIEHST DU HIER, WEM WAS GEHÖRT." : tab == MEINE ? "NOCH KEIN GESCHÄFT. KAUF EINES UNTER GESCHÄFTE." : "NICHTS GEFUNDEN", x + w / 2, (top + bottom) / 2, w * .9f, .85f, GRAY, 1);
        for (int k = 0; k < PRO; k++) {
            int i = seite * PRO + k;
            if (i >= zahl()) break;
            float ry = top - (k + 1) * rh - k * gap, tx = x + m * 2, mw = w - 2 * m - 2 * bw - m * 3.2f, bx = x + w - m * 1.5f - bw, bh = rh * .7f, by = ry + (rh - bh) / 2, z1 = ry + rh * .86f, z2 = ry + rh * .48f;
            if (tab == WOHNEN) {
                HomeSystem.Home t = HomeSystem.get(world).homes[i];
                box(hud, x + m, ry, w - 2 * m, rh, t.owned ? .15f : .18f, t.owned ? .32f : .22f, t.owned ? .4f : .3f, 1);
                fit(hud, t.name.toUpperCase(java.util.Locale.ROOT), tx, z1, mw, .8f, WHITE, 0);
                fit(hud, (t.owned ? "GEHÖRT DIR, " + t.count + "/" : MenuUi.chf(t.price) + ", ") + t.cap + (t.cap == 1 ? " AUTO" : " AUTOS") + (t.tief() ? " IN DER TIEFGARAGE" : " AUF DEM HOF"), tx, z2, mw, .7f, t.owned ? GREEN : GRAY, 0);
                knopf(hud, bx, by, bw, bh, t.owned, t.price, A + k);
                btn(hud, bx - bw - m * .4f, by, bw, bh, "MEHR", .8f, .3f, .35f, .5f, B + k);
            } else if (tab == STRASSEN) {
                int n = g.inStrasse(i), da = g.meineInStrasse(i);
                box(hud, x + m, ry, w - 2 * m, rh, da == n ? .15f : .18f, da == n ? .35f : .22f, da == n ? .25f : .3f, 1);
                strich(hud, g, i, x + m, ry, m, rh);
                fit(hud, g.strasse(i).toUpperCase(java.util.Locale.ROOT) + "  " + da + "/" + n, tx, z1, mw, .8f, da == n && n > 1 ? GOLD : WHITE, 0);
                sb.setLength(0); for (Grundbuch.Objekt o : g.alle()) if (o.strasse == i) { if (sb.length() > 0) sb.append(", "); sb.append(o.name); }
                fit(hud, da == n && n > 1 ? "MONOPOL, DOPPELTE EINNAHMEN" : sb.toString(), tx, z2, w - 2 * m - bw - m * 3, .65f, da == n && n > 1 ? GREEN : GRAY, 0);
                int rest = 0; for (Grundbuch.Objekt o : g.alle()) if (o.strasse == i && !g.mein(o) && g.besitzer(o) == null) rest += o.preis;
                if (rest > 0) knopf(hud, bx, by, bw, bh, false, rest, C + k);
            } else if (tab == SPIELER) {
                Mitspieler t = Netz.inst.leute.get(i);
                box(hud, x + m, ry, w - 2 * m, rh, .18f, .22f, .3f, 1);
                fit(hud, t.name, tx, z1, mw, .8f, t.farbe, 0);
                fit(hud, "VERMÖGEN " + gross(t.vermoegen) + ", " + t.immobilien + " IMMOBILIEN, STUFEN " + t.level, tx, z2, mw, .7f, GRAY, 0);
                btn(hud, bx - bw - m * .4f, by, bw, bh, "1000 GEBEN", .75f, .2f, .45f, .35f, G0 + k);
                btn(hud, bx, by, bw, bh, "10'000 GEBEN", .75f, .2f, .5f, .3f, G0 + 10 + k);
            } else {
                Grundbuch.Objekt o = liste.get(i);
                boolean mein = g.mein(o); Mitspieler fremd = mein ? null : g.besitzer(o);
                box(hud, x + m, ry, w - 2 * m, rh, mein ? .15f : .18f, mein ? .35f : .22f, mein ? .25f : .3f, 1);
                strich(hud, g, o.strasse, x + m, ry, m, rh);
                fit(hud, o.name.toUpperCase(java.util.Locale.ROOT) + (o.stufe > 1 ? "  STUFE " + o.stufe : ""), tx, z1, mw, .8f, WHITE, 0);
                fit(hud, g.strasse(o.strasse) + ", " + (mein ? "" : MenuUi.chf(o.preis) + ", ") + "+" + g.ertrag(o) + " pro Minute", tx, z2, mw, .7f, mein ? GREEN : GRAY, 0);
                if (fremd != null) { box(hud, bx, by, bw, bh, .1f, .12f, .16f, 1); fit(hud, fremd.name, bx + bw / 2, by + bh / 2 + hud.textHeight(.75f) / 2, bw - 8, .75f, fremd.farbe, 1); }
                else if (mein) btn(hud, bx, by, bw, bh, o.stufe >= Grundbuch.MAX_STUFE ? "VOLL" : "AUSBAUEN", .8f, world.money >= g.ausbauPreis(o) ? .5f : .35f, world.money >= g.ausbauPreis(o) ? .4f : .3f, .15f, A + k);
                else knopf(hud, bx, by, bw, bh, false, o.preis, A + k);
                btn(hud, bx - bw - m * .4f, by, bw, bh, "MEHR", .8f, .3f, .35f, .5f, B + k);
            }
        }
    }
    private static String gross(long v) { return v >= 1000000000L ? Math.round(v / 1e8) / 10. + " MRD" : v >= 1000000 ? Math.round(v / 1e5) / 10. + " MIO" : "CHF " + v; }
    private void strich(Hud hud, Grundbuch g, int s, float x, float y, float m, float rh) { Color.rgb888ToColor(farbe, g.farbe(s)); box(hud, x, y, m * .6f, rh, farbe.r, farbe.g, farbe.b, 1); }
    private void knopf(Hud hud, float bx, float by, float bw, float bh, boolean mein, int preis, int id) {
        if (mein) { box(hud, bx, by, bw, bh, .1f, .2f, .15f, 1); fit(hud, "BESITZT", bx + bw / 2, by + bh / 2 + hud.textHeight(.8f) / 2, bw - 8, .8f, GREEN, 1); return; }
        boolean geht = world.money >= preis;
        btn(hud, bx, by, bw, bh, id >= C ? MenuUi.chf(preis) : "KAUFEN", .8f, geht ? .2f : .35f, geht ? .55f : .3f, .3f, id);
    }

    /** Einzelansicht mit allen Möglichkeiten. */
    private void einzeln(Hud hud, Grundbuch g, float x, float y, float w, float h, float m) {
        box(hud, x, y, w, h, .14f, .18f, .25f, 1);
        float ty = y + h - m * .7f, lh = hud.textHeight(.8f) * 1.7f, bh = Math.min(h * .2f, m * 5), bw = (w - m * 2.5f) / 4;
        if (haus != null) {
            fit(hud, haus.name.toUpperCase(java.util.Locale.ROOT), x + m, ty, w - 2 * m, 1.1f, GOLD, 0);
            fit(hud, haus.desc, x + m, ty - lh * 1.6f, w - 2 * m, .8f, WHITE, 0);
            fit(hud, haus.owned ? "GEHÖRT DIR. GARAGE " + haus.count + "/" + haus.cap : "PREIS " + MenuUi.chf(haus.price) + ". GARAGE FÜR " + haus.cap, x + m, ty - lh * 2.7f, w - 2 * m, .8f, GREEN, 0);
            if (!haus.owned) btn(hud, x + m, y + m, bw, bh, "KAUFEN", .85f, world.money >= haus.price ? .2f : .35f, world.money >= haus.price ? .55f : .3f, .3f, D0);
            else if (haus.price > 0) btn(hud, x + m, y + m, bw, bh, "VERKAUFEN " + MenuUi.chf(haus.price / 10 * 7), .7f, .55f, .3f, .2f, D0 + 1);
            btn(hud, x + m + (bw + m * .15f), y + m, bw, bh, "ROUTE", .85f, .2f, .4f, .65f, D0 + 2); btn(hud, x + m + 2 * (bw + m * .15f), y + m, bw, bh, "KARTE", .85f, .45f, .35f, .15f, D0 + 3);
            return;
        }
        Grundbuch.Objekt o = offen;
        boolean mein = g.mein(o);
        fit(hud, o.name.toUpperCase(java.util.Locale.ROOT), x + m, ty, w - 2 * m, 1.1f, GOLD, 0);
        if (freunde) {
            fit(hud, "WEM UND FÜR WIE VIEL ANBIETEN?", x + m, ty - lh * 1.6f, w - 2 * m, .8f, WHITE, 0);
            if (Netz.zusammen()) for (int i = 0; i < Math.min(4, Netz.inst.leute.size); i++) {
                Mitspieler f = Netz.inst.leute.get(i); float by = ty - lh * 2.6f - (i + 1) * (bh * .72f);
                fit(hud, f.name, x + m, by + bh * .45f, bw - m, .8f, f.farbe, 0);
                for (int k = 0; k < 3; k++) btn(hud, x + m + (k + 1) * (bw + m * .15f), by, bw, bh * .62f, MenuUi.chf(o.preis * (k + 1) / 2), .75f, .2f, .5f, .35f, D0 + 20 + i * 3 + k);
            }
            return;
        }
        fit(hud, g.strasse(o.strasse) + ", " + g.meineInStrasse(o.strasse) + " von " + g.inStrasse(o.strasse) + " gehören dir" + (g.monopol(o.strasse) ? ". MONOPOL!" : ""), x + m, ty - lh * 1.6f, w - 2 * m, .8f, WHITE, 0);
        fit(hud, "Stufe " + o.stufe + "/" + Grundbuch.MAX_STUFE + ", bringt " + MenuUi.chf(g.ertrag(o)) + " pro Minute. Mitspieler zahlen dir 30 % ihres Einkaufs.", x + m, ty - lh * 2.7f, w - 2 * m, .8f, GREEN, 0);
        if (!mein) btn(hud, x + m, y + m, bw, bh, "KAUFEN " + MenuUi.chf(o.preis), .7f, world.money >= o.preis ? .2f : .35f, world.money >= o.preis ? .55f : .3f, .3f, D0 + 4);
        else {
            btn(hud, x + m, y + m, bw, bh, o.stufe >= Grundbuch.MAX_STUFE ? "VOLL AUSGEBAUT" : "AUSBAUEN " + MenuUi.chf(g.ausbauPreis(o)), .7f, .5f, .4f, .15f, D0 + 5);
            btn(hud, x + m, y + m * 1.3f + bh, bw, bh, "VERKAUFEN " + MenuUi.chf(g.verkaufspreis(o)), .7f, .55f, .3f, .2f, D0 + 6);
            if (Netz.zusammen()) btn(hud, x + m + (bw + m * .15f), y + m * 1.3f + bh, bw * 2 + m * .15f, bh, "EINEM MITSPIELER ANBIETEN", .75f, .3f, .3f, .6f, D0 + 7);
        }
        if (o.ort != null) { btn(hud, x + m + (bw + m * .15f), y + m, bw, bh, "ROUTE", .85f, .2f, .4f, .65f, D0 + 8); btn(hud, x + m + 2 * (bw + m * .15f), y + m, bw, bh, "KARTE", .85f, .45f, .35f, .15f, D0 + 9); }
    }

    private void route(CityMap.PointOfInterest p) { Navigator nav = Navigator.get(world); if (p == null || nav == null) return; nav.setWaypoint(p.pos.x, p.pos.z, p.name); nav.refresh(world); if (closePhone != null) closePhone.run(); }
    private void karte(CityMap.PointOfInterest p) { if (closePhone != null) closePhone.run(); if (p != null && ch.blockcity.nav.MapScreen.instance != null) ch.blockcity.nav.MapScreen.instance.zeige(p); }

    @Override protected void press(int id) {
        Grundbuch g = Grundbuch.get(world);
        HomeSystem hs = HomeSystem.get(world);
        if (id >= T0 && id < T0 + 5) { tab = id - T0; seite = 0; offen = null; haus = null; freunde = false; fuellen(); return; }
        switch (id) {
            case VOR -> { seite = (seite + 1) % seiten(); return; }
            case ZURUECK -> { seite = (seite + seiten() - 1) % seiten(); return; }
            case ORDNUNG -> { sort = (sort + 1) % SORT.length; seite = 0; fuellen(); return; }
            case FILTER -> { filter = (filter + 1) % Grundbuch.ART.length; seite = 0; fuellen(); return; }
            default -> { }
        }
        if (id >= G0) { Mitspieler f = Netz.inst.leute.get(seite * PRO + id % 10); say(g.schenken(f, id >= G0 + 10 ? 10000 : 1000) ? "Überwiesen an " + f.name : "Zu wenig Geld", 2); return; }
        if (id >= D0 + 20) { int k = id - D0 - 20; g.anbieten(Netz.inst.leute.get(k / 3), offen, offen.preis * (k % 3 + 1) / 2); freunde = false; say("Angebot verschickt", 2); return; }
        switch (id - D0) {
            case 0 -> { say(hs.kaufen(haus) ? "Gekauft! Viel Spass im neuen Haus" : "Zu wenig Geld", 2.5f); return; }
            case 1 -> { if (hs.verkaufen(haus)) say("Verkauft", 2); else say("Geht nicht, die Autos brauchen Platz", 2.5f); return; }
            case 2 -> { route(haus.poi); return; }
            case 3 -> { karte(haus.poi); return; }
            case 4 -> { say(g.kaufen(offen) ? "Gekauft!" : "Zu wenig Geld", 2); fuellen(); return; }
            case 5 -> { say(g.ausbauen(offen) ? "Ausgebaut auf Stufe " + offen.stufe : "Zu wenig Geld", 2); return; }
            case 6 -> { if (g.verkaufen(offen)) { say("Verkauft", 2); offen = null; fuellen(); } return; }
            case 7 -> { freunde = true; return; }
            case 8 -> { route(offen.ort); return; }
            case 9 -> { karte(offen.ort); return; }
            default -> { }
        }
        int i = seite * PRO + id % 100;
        if (id >= C && id < C + PRO) { // die ganze Strasse auf einmal
            int n = 0; for (Grundbuch.Objekt o : g.alle()) if (o.strasse == i && !g.mein(o) && g.besitzer(o) == null && g.kaufen(o)) n++;
            say(n == 0 ? "Zu wenig Geld" : n + " gekauft", 2.5f);
        } else if (id >= B && id < B + PRO) { if (tab == WOHNEN) haus = hs.homes[i]; else offen = liste.get(i); }
        else if (id >= A && id < A + PRO) {
            if (tab == WOHNEN) say(hs.kaufen(hs.homes[i]) ? "Gekauft! Viel Spass im neuen Haus" : "Zu wenig Geld", 2.5f);
            else if (tab == MEINE) say(g.ausbauen(liste.get(i)) ? "Ausgebaut auf Stufe " + liste.get(i).stufe : liste.get(i).stufe >= Grundbuch.MAX_STUFE ? "Schon voll ausgebaut" : "Kostet " + MenuUi.chf(g.ausbauPreis(liste.get(i))), 2);
            else { say(g.kaufen(liste.get(i)) ? "Gekauft!" : "Zu wenig Geld", 2); fuellen(); }
        }
    }
}
