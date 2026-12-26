package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import java.util.HashMap;
import java.util.HashSet;

/**
 * Das Grundbuch: fast jeder Laden der Karte lässt sich kaufen, ausbauen und wieder verkaufen, am Ort oder am Handy.
 * Je drei Nachbarn bilden eine Strasse. Wem die ganze Strasse gehört, der verdient dort doppelt.
 * Zu mehreren wird daraus Monopoly: Kauft ein Mitspieler in meinem Laden ein oder spielt er in meinem Casino, bekomme ich einen Anteil.
 */
public final class Grundbuch implements GameSystem {
    public static final int MAX_STUFE = 10;
    /** Anteil am Umsatz, den der Besitzer bekommt, und Rabatt im eigenen Laden, in Prozent. */
    private static final int ANTEIL = 30, RABATT = 20;
    private static final Color GOLD = new Color(1f, .85f, .25f, 1), GRUEN = new Color(.4f, 1f, .5f, 1);

    public static final class Objekt {
        public String id, name; public int art, preis, ertrag, strasse, stufe; public CityMap.PointOfInterest ort;
        /** Nummer in den älteren Listen (Geschäfte, Mietobjekte) oder -1. */
        int prop = -1, miete = -1; boolean mein;
        /** Gehört meiner Firma, der Ertrag geht in die Firmenkasse. */
        public boolean firma;
    }
    /** Branchen für den Filter in der App. */
    public static final String[] ART = {"ALLE", "ESSEN", "LÄDEN", "AUTOS", "FREIZEIT", "GROSSE GESCHÄFTE", "MIETE"};
    private static final Object[][] TYP = { // Typ, Branche, Preis
            {"food", 1, 24000}, {"coiffeur", 2, 19000}, {"clothes_shop", 2, 46000}, {"weapon_shop", 2, 85000}, {"gas_station", 3, 62000}, {"bike_shop", 3, 74000}, {"car_shop", 3, 165000}, {"tuning_shop", 3, 115000},
            {"luxury_shop", 3, 430000}, {"boat_shop", 3, 190000}, {"plane_shop", 3, 380000}, {"bowling", 4, 88000}, {"minigolf", 4, 42000}, {"tauchen", 4, 36000}, {"range", 4, 64000}, {"ski", 4, 78000}, {"casino", 5, 950000}, {"bank", 5, 680000}, {"museum", 5, 320000}};
    private static final String[] NAMEN = {"Bahnhofstrasse", "Seegasse", "Marktgasse", "Lindenweg", "Rosengasse", "Hafenstrasse", "Mühlegasse", "Kirchweg", "Sonnenrain", "Bärengasse", "Ahornweg", "Schulstrasse", "Postgasse", "Brunnenweg", "Felsenstrasse",
            "Dorfstrasse", "Neugasse", "Zeughausgasse", "Kornweg", "Fabrikstrasse", "Uferweg", "Bergstrasse", "Turmgasse", "Weinbergweg", "Gerberngasse", "Kastanienallee", "Färbergasse", "Schmiedweg", "Dammstrasse", "Poststrasse", "Birkenweg", "Hirschengraben",
            "Obstgasse", "Tellstrasse", "Wiesenweg", "Spitalgasse", "Kanalstrasse", "Eschenweg", "Laubengasse", "Zollstrasse", "Gartenweg", "Metzgergasse", "Pappelallee", "Steinweg", "Helvetiaplatz", "Fliederweg", "Schanzenstrasse", "Rebgasse", "Quellenweg", "Güterstrasse",
            "Falkenweg", "Kreuzgasse", "Mattenweg", "Schlossgasse", "Industriestrasse", "Buchenweg", "Fischergasse", "Panoramaweg", "Aarstrasse", "Tannenweg", "Molkereigasse", "Kasernenstrasse", "Palmenweg", "Startbahnweg", "Eisgasse", "Kreiselplatz", "Leuchtturmweg", "Torgasse", "Hochweg", "Nordring", "Westring", "Südring", "Ostring", "Klippenweg", "Paradeplatz", "Münzgasse"};
    public static final int[] FARBE = {0x8a5230, 0x7ab8e0, 0xd050a0, 0xe08828, 0xd03030, 0xe8d030, 0x30a050, 0x3050c0};

    private final GameWorld w;
    private final Array<Objekt> alle = new Array<>();
    private final HashMap<CityMap.PointOfInterest, Objekt> nachOrt = new HashMap<>();
    private int strassen;
    private boolean gebaut;
    /** Höchster Meilenstein, den ich schon gefeiert habe. */
    private int gefeiert;
    private final Array<String[]> fenster = new Array<>();
    private float sendeT, pause;
    /** Was mir Mitspieler heute gebracht haben. */
    public int anteile;

    public static Grundbuch get(GameWorld w) { return w.system(Grundbuch.class); }
    public Grundbuch(GameWorld w) { this.w = w; }

    // ---------- Aufbau ----------
    /** Erst bauen, wenn alle Orte ihre Türen haben. Reihenfolge und Nummern sind auf jedem Gerät gleich. */
    private void bauen() {
        if (gebaut) return;
        gebaut = true;
        EconomySystem es = EconomySystem.get(w);
        for (CityMap.PointOfInterest p : w.city.pois) {
            for (Object[] t : TYP) if (t[0].equals(p.type)) {
                Objekt o = new Objekt();
                o.ort = p; o.name = p.name; o.art = (Integer) t[1];
                int cx = CityMap.cellOf(p.pos.x), cz = CityMap.cellOf(p.pos.z), h = (cx * 7919 ^ cz * 104729) & 1023;
                o.id = p.type + "@" + cx + "." + cz;
                o.preis = Math.round((Integer) t[2] * (.8f + h / 1023f * .5f) / 500) * 500;
                o.ertrag = Math.max(1, Math.round(o.preis * .0021f));
                dazu(o);
            }
        }
        for (int i = 0; i < es.propCount(); i++) { Objekt o = new Objekt(); o.prop = i; o.ort = es.propPoi(i); o.name = es.propName(i); o.id = "p" + i; o.art = 5; o.preis = es.propPrice(i); o.ertrag = es.propIncome(i); dazu(o); }
        ch.blockcity.world.Orte orte = ch.blockcity.world.Orte.get(w);
        for (int i = 0; i < Immobilien.N; i++) { Objekt o = new Objekt(); o.miete = i; o.ort = orte == null ? null : orte.miet[i]; o.name = Immobilien.schoen(i); o.id = "m" + i; o.art = 6; o.preis = Immobilien.PRICE[i]; o.ertrag = Immobilien.INCOME[i] / 20; dazu(o); }
        // Je drei Nachbarn werden zu einer Strasse
        boolean[] weg = new boolean[alle.size];
        for (int i = 0; i < alle.size; i++) {
            if (weg[i]) continue;
            int s = strassen++; weg[i] = true; alle.get(i).strasse = s;
            for (int k = 0; k < 2; k++) {
                int b = -1; float bd = 1300 * 1300;
                for (int j = 0; j < alle.size; j++) if (!weg[j] && alle.get(i).ort != null && alle.get(j).ort != null) { float d = alle.get(i).ort.pos.dst2(alle.get(j).ort.pos); if (d < bd) { bd = d; b = j; } }
                if (b >= 0) { weg[b] = true; alle.get(b).strasse = s; }
            }
        }
        String roh = SaveSystem.get(w) == null ? "" : SaveSystem.get(w).grund;
        if (!roh.isEmpty()) for (String t : roh.split(";")) {
            String[] q = t.split(":");
            if (q[0].equals("#")) { gefeiert = Integer.parseInt(q[1]); continue; }
            Objekt o = finde(q[0]);
            if (o != null) { o.mein = true; o.stufe = Integer.parseInt(q[1]); }
        }
    }
    private void dazu(Objekt o) { o.stufe = 1; alle.add(o); if (o.ort != null) nachOrt.put(o.ort, o); }
    public String speichern() {
        if (!gebaut) return SaveSystem.get(w).grund;
        StringBuilder b = new StringBuilder("#:").append(gefeiert);
        for (Objekt o : alle) if (mein(o) && (o.prop < 0 && o.miete < 0 || o.stufe > 1)) b.append(';').append(o.id).append(':').append(o.stufe);
        return b.toString();
    }

    // ---------- Fragen ----------
    public Array<Objekt> alle() { bauen(); return alle; }
    public Objekt finde(String id) { for (Objekt o : alle()) if (o.id.equals(id)) return o; return null; }
    public boolean mein(Objekt o) { return o.prop >= 0 ? EconomySystem.get(w).propOwned(o.prop) : o.miete >= 0 ? Immobilien.get(w).owns(o.miete) : o.mein; }
    public Objekt am(CityMap.PointOfInterest p) { bauen(); return p == null ? null : nachOrt.get(p); }
    public int strassen() { bauen(); return strassen; }
    public String strasse(int s) { return s < NAMEN.length ? NAMEN[s] : NAMEN[s % NAMEN.length] + " " + (s / NAMEN.length + 1); }
    public int farbe(int s) { return FARBE[s % FARBE.length]; }
    public int inStrasse(int s) { int n = 0; for (Objekt o : alle()) if (o.strasse == s) n++; return n; }
    public int meineInStrasse(int s) { int n = 0; for (Objekt o : alle()) if (o.strasse == s && mein(o)) n++; return n; }
    public boolean monopol(int s) { int n = inStrasse(s); return n > 1 && meineInStrasse(s) == n; }
    /** Ertrag pro Minute mit Ausbau und Strassenbonus. */
    public int ertrag(Objekt o) { return Math.round(o.ertrag * faktor(o)); }
    private float faktor(Objekt o) { return (1 + .6f * (o.stufe - 1)) * (mein(o) && monopol(o.strasse) ? 2 : 1); }
    public int ausbauPreis(Objekt o) { return Math.round(o.preis * (.45f + .25f * o.stufe) / 500) * 500; }
    public int verkaufspreis(Objekt o) { float a = 0; for (int s = 1; s < o.stufe; s++) a += .45f + .25f * s; return Math.round(o.preis * (.7f + .5f * a) / 10) * 10; }
    public int anzahl() { int n = 0; for (Objekt o : alle()) if (mein(o)) n++; return n; }
    /** Was zu den alten Einnahmen dazukommt: neue Läden ganz, bei den älteren nur Ausbau und Bonus. */
    public int zusatzErtrag() { int s = 0; for (Objekt o : alle()) if (mein(o)) s += ertrag(o) - (o.prop >= 0 || o.miete >= 0 ? o.ertrag : 0); return s; }
    public int proMinute() { int s = 0; for (Objekt o : alle()) if (mein(o)) s += ertrag(o); return s; }
    /** Mitspieler, dem dieses Objekt gehört, oder null. */
    public Mitspieler besitzer(Objekt o) { if (Netz.zusammen()) for (Mitspieler m : Netz.inst.leute) if (m.besitz.contains(o.id)) return m; return null; }
    /** Alles zusammen: Geld, Konto, Läden und Häuser. */
    public long vermoegen() {
        EconomySystem es = EconomySystem.get(w);
        long v = (long) w.money + es.bank;
        for (Objekt o : alle()) if (mein(o)) v += verkaufspreis(o);
        for (ch.blockcity.home.HomeSystem.Home h : ch.blockcity.home.HomeSystem.get(w).homes) if (h.owned) v += h.price / 10 * 7;
        return v;
    }

    // ---------- Handeln ----------
    public boolean kaufen(Objekt o) {
        if (mein(o)) return false;
        if (o.firma) { w.toast("Das gehört schon deiner Firma", 3, GOLD); return false; }
        Mitspieler m = besitzer(o);
        if (m != null) { w.toast(o.name + " gehört " + m.name + ". Frag nach einem Angebot.", 3, m.farbe); return false; }
        if (!w.spendMoney(o.preis, o.name + " gekauft")) return false;
        setzen(o, true);
        gekauft(o.name, o.preis);
        return true;
    }
    private void setzen(Objekt o, boolean ja) {
        if (o.prop >= 0) EconomySystem.get(w).setProp(o.prop, ja);
        else if (o.miete >= 0) { Immobilien im = Immobilien.get(w); im.setMask(ja ? im.mask() | 1 << o.miete : im.mask() & ~(1 << o.miete)); }
        else o.mein = ja;
        if (!ja) o.stufe = 1;
        sendeT = 0;
        if (ja && monopol(o.strasse)) if (fenster.size > 1) w.toast(strasse(o.strasse) + " gehört dir, doppelte Einnahmen!", 3, GOLD); else fenster.add(new String[]{strasse(o.strasse) + " gehört dir!", "Alle Geschäfte der Strasse sind in deiner Hand. Ab jetzt bringt hier jedes das Doppelte."});
        SaveSystem s = SaveSystem.get(w);
        if (s != null) s.save();
    }
    public boolean ausbauen(Objekt o) {
        if (!mein(o) || o.stufe >= MAX_STUFE || !w.spendMoney(ausbauPreis(o), o.name + " ausgebaut")) return false;
        o.stufe++;
        SaveSystem s = SaveSystem.get(w);
        if (s != null) s.save();
        return true;
    }
    public boolean verkaufen(Objekt o) {
        if (!mein(o)) return false;
        w.addMoney(verkaufspreis(o), o.name + " verkauft");
        setzen(o, false);
        return true;
    }

    private static final int[] MEILEN = {1, 3, 5, 10, 20, 35, 50, 75, 100, 150}, PRAEMIE = {1000, 5000, 12000, 40000, 120000, 300000, 700000, 1500000, 3000000, 10000000};
    private static final String[] TITEL = {"Dein erstes Eigentum!", "Kleiner Vermieter", "Quartierkönig", "Immobilienhai", "Stadtbaron", "Grossgrundbesitzer", "Halb Block City gehört dir", "Immobilienlegende", "Der Präsident grüsst dich", "Dir gehört einfach alles"};
    /** Nach jedem Kauf, auch bei Häusern: ab bestimmten Zahlen geht ein Fenster mit Prämie auf. */
    public void gekauft(String name, int preis) {
        int n = anzahl() + ch.blockcity.home.HomeSystem.get(w).boughtCount();
        w.toast(name + " gehört jetzt dir!", 3, GOLD);
        for (int i = gefeiert; i < MEILEN.length && n >= MEILEN[i]; i++) {
            gefeiert = i + 1;
            fenster.add(new String[]{TITEL[i], "Du besitzt " + n + (n == 1 ? " Immobilie" : " Immobilien") + ". Einnahmen aus Geschäften: " + MenuUi.chf(proMinute()) + " pro Minute.\nPrämie der Stadt: " + MenuUi.chf(PRAEMIE[i]) + ".", String.valueOf(PRAEMIE[i])});
        }
    }

    // ---------- Kundschaft ----------
    /** Der Laden, in dem ich gerade stehe, sonst null. */
    public Objekt hier() {
        bauen();
        ch.blockcity.innen.Raum r = w.city.innen;
        if (r != null && r.drin(w.player.pos)) return am(r.t.ort);
        Objekt b = null; float bd = 18 * 18;
        for (Objekt o : alle) if (o.ort != null) { float d = o.ort.pos.dst2(w.player.pos.x, o.ort.pos.y, w.player.pos.z); if (d < bd) { bd = d; b = o; } }
        return b;
    }
    /** Ich habe irgendwo etwas bezahlt. Steht der Laden im Grundbuch, bekommt sein Besitzer den Anteil. */
    public static void bezahlt(GameWorld w, int betrag, String grund) {
        if (betrag < 4 || grund != null && (grund.endsWith(" gekauft") && !grund.contains("Auto") || grund.endsWith("ausgebaut") || grund.startsWith("Taxi") || grund.startsWith("Anwalt"))) return;
        Grundbuch g = get(w);
        if (g == null || !g.gebaut) return;
        Objekt o = g.hier();
        int nach = Math.round(betrag * ch.blockcity.activities.Faehigkeiten.rabatt());
        if (o == null || !g.mein(o)) { if (nach > 0) w.addMoney(nach, "Rabatt für gute Händler"); }
        if (o == null) return;
        if (g.mein(o)) { int r = betrag * RABATT / 100; if (r > 0) w.addMoney(r, "Rabatt im eigenen Laden"); return; }
        Mitspieler m = g.besitzer(o);
        if (m == null) return;
        Netz.inst.sende("$Z|" + m.nr + "|" + o.id + "|" + (int) Math.min(5000000L, (long) betrag * ANTEIL / 100));
        w.toast(m.name + " gehört dieser Laden und verdient mit", 2, m.farbe);
    }

    // ---------- Netz ----------
    public void lies(Mitspieler m, String[] p) {
        int ich = Netz.inst.ich;
        switch (p[1]) {
            case "$B" -> { m.besitz.clear(); if (p.length > 2) for (String s : p[2].split(",")) if (!s.isEmpty()) m.besitz.add(s); }
            case "$V" -> { m.vermoegen = Long.parseLong(p[2]); m.immobilien = Integer.parseInt(p[3]); m.level = Integer.parseInt(p[4]); }
            case "$Z" -> {
                if (Integer.parseInt(p[2]) != ich) return;
                Objekt o = finde(p[3]);
                if (o == null || !mein(o)) return;
                int b = Math.max(0, Math.min(5000000, Integer.parseInt(p[4])));
                anteile = (int) Math.min(GameWorld.MAX_GELD, (long) anteile + b);
                w.addMoney(b, m.name + " war Kunde: " + o.name);
            }
            case "$G" -> { if (Integer.parseInt(p[2]) == ich) { int b = Math.max(0, Integer.parseInt(p[3])); w.addMoney(b, "Geschenk von " + m.name); } }
            case "$A" -> { // Angebot: ein Freund will mir einen Laden verkaufen
                if (Integer.parseInt(p[2]) != ich) return;
                Objekt o = finde(p[3]);
                int preis = Integer.parseInt(p[4]), stufe = Math.max(1, Math.min(MAX_STUFE, Integer.parseInt(p[5])));
                if (o == null || mein(o)) return;
                MenuPanel k = new MenuPanel("Angebot von " + m.name);
                k.text = o.name + ", " + strasse(o.strasse) + ", Stufe " + stufe + "\nNormaler Preis: " + MenuUi.chf(o.preis);
                MenuUi.priceTag(k.add("Kaufen", MenuUi.chf(preis), pp -> {
                    MenuUi.close();
                    if (!m.besitz.contains(o.id)) { w.toast("Das Angebot gilt nicht mehr", 2.5f); return; }
                    if (!w.spendMoney(preis, o.name + " gekauft")) return;
                    Netz.inst.sende("$K|" + m.nr + "|" + o.id + "|" + preis);
                    m.besitz.remove(o.id); o.stufe = stufe; setzen(o, true); gekauft(o.name, preis);
                }), w.money, preis);
                k.add("Nein danke", null, pp -> { MenuUi.close(); Netz.inst.sende("$N|" + m.nr); });
                angebot = k;
                w.toast(m.name + " bietet dir " + o.name + " an", 4, m.farbe);
            }
            case "$N" -> { if (Integer.parseInt(p[2]) == ich) w.toast(m.name + " will den Laden nicht", 3, m.farbe); }
            case "$K" -> {
                if (Integer.parseInt(p[2]) != ich) return;
                Objekt o = finde(p[3]);
                if (o == null || !mein(o)) return;
                setzen(o, false);
                w.addMoney(Integer.parseInt(p[4]), o.name + " an " + m.name + " verkauft");
            }
            default -> { }
        }
    }
    private MenuPanel angebot;
    public void anbieten(Mitspieler m, Objekt o, int preis) { if (mein(o) && Netz.zusammen()) { sendeBesitz(); Netz.inst.sende("$A|" + m.nr + "|" + o.id + "|" + preis + "|" + o.stufe); w.toast(o.name + " für " + MenuUi.chf(preis) + " angeboten", 3); } }
    public boolean schenken(Mitspieler m, int betrag) { if (betrag <= 0 || !Netz.zusammen() || !w.spendMoney(betrag, "Geschenk für " + m.name)) return false; Netz.inst.sende("$G|" + m.nr + "|" + betrag); return true; }
    private void sendeBesitz() {
        StringBuilder b = new StringBuilder("$B|");
        boolean erst = true;
        for (Objekt o : alle()) if (mein(o)) { if (!erst) b.append(','); erst = false; b.append(o.id); }
        Netz.inst.sende(b.toString());
        Netz.inst.sende("$V|" + vermoegen() + "|" + (anzahl() + ch.blockcity.home.HomeSystem.get(w).boughtCount()) + "|" + ch.blockcity.activities.Faehigkeiten.gesamt());
    }

    @Override public void update(GameWorld world, float dt) {
        bauen();
        if (Netz.zusammen() && (sendeT -= dt) <= 0) { sendeT = 12; sendeBesitz(); }
        if ((pause -= dt) > 0 || MenuUi.isOpen() || w.player.dead || ch.blockcity.minigames.Minigames.get(w).isBusy()) return;
        if (angebot != null) { MenuPanel k = angebot; angebot = null; MenuUi.open(k); return; }
        if (fenster.size == 0) return;
        String[] f = fenster.removeIndex(0);
        MenuPanel m = new MenuPanel(f[0]);
        m.text = f[1];
        m.add(f.length > 2 ? "Prämie abholen" : "Weiter", f.length > 2 ? MenuUi.chf(Integer.parseInt(f[2])) : null, pp -> MenuUi.close());
        if (f.length > 2) w.addMoney(Integer.parseInt(f[2]), "Prämie der Stadt");
        ch.blockcity.audio.AudioSystem.play(w, "erfolg", 1);
        MenuUi.open(m); pause = .5f;
    }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
