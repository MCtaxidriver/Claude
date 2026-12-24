package ch.blockcity.innen;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.city.CityMap;
import ch.blockcity.combat.Weapon;
import ch.blockcity.combat.WeaponShops;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.economy.EconomySystem;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.economy.ServicePoints;
import ch.blockcity.entity.Player;
import ch.blockcity.innen.Ding.Art;
import ch.blockcity.innen.Insasse.Zustand;
import ch.blockcity.police.WantedSystem;
import ch.blockcity.render.RenderContext;
import ch.blockcity.vehicles.VehicleType;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

/**
 * Bedienung im Haus: einkaufen, benutzen und ausrauben.
 * Überfall: Waffe ziehen, das Personal ins Visier nehmen oder an der Kasse AUSRAUBEN tippen. Danach räume ich
 * Kasse, Tresor und Ware von Hand aus, während draussen die Polizei anrückt.
 */
public final class Ueberfall {
    static final float SPERRE = 600f, SPERRE_GROSS = 1200f;
    private static final Color ROT = new Color(1f, 0.35f, 0.3f, 1), GOLD = new Color(1f, 0.85f, 0.3f, 1);

    private final GameWorld world;
    private final InnenSystem haus;
    public boolean laeuft;
    private boolean bewaffnet;
    /** Balken im HUD: 0..1, sonst kleiner 0. */
    public float balken = -1;
    private float fortschritt, drohen, seit, dankTimer;
    private Ding dran;
    private int beute, ausbezahlt, klau;
    private Insasse haeftling;
    private int haeftlingLohn;
    private float trainiert;

    Ueberfall(GameWorld w, InnenSystem h) { world = w; haus = h; }

    void neu() { laeuft = false; balken = -1; fortschritt = 0; drohen = 0; dran = null; klau = 0; }

    void haeftlingWeg() { haeftling = null; }

    private Vorlage vorlage() { return haus.raum.t.vorlage; }
    private CityMap.PointOfInterest ort() { return haus.raum.t.ort; }
    private boolean gross() { return vorlage() == Vorlage.BANK || vorlage() == Vorlage.POLIZEI; }
    private boolean bereit() { return world.time - haus.stand.raub >= (gross() ? SPERRE_GROSS : SPERRE); }
    boolean meins() { EconomySystem es = EconomySystem.get(world); return es != null && eigen(es); }
    private boolean eigen(EconomySystem es) { return ort() != null && es.gehoertMir(ort()); }

    // ---------- Angeschauter Gegenstand ----------
    void bedienen(GameWorld w, Ding d, float dt) {
        EconomySystem es = EconomySystem.get(w);
        WeaponSystem ws = WeaponSystem.get(w);
        Player p = w.player;
        boolean raub = laeuft;
        String knopf, titel, detail = null;
        int preis = -1;
        float halten = 0;
        switch (d.art) {
            case WAFFE -> {
                Weapon x = Weapon.get(d.wert);
                boolean habe = ws.hasWeapon(d.wert);
                titel = x.name;
                preis = WeaponShops.shopPrice(habe ? x.ammoPrice : x.price);
                if (habe && !x.usesAmmo()) { knopf = "GEKAUFT"; preis = -1; detail = "Gehört dir schon"; }
                else { knopf = habe ? "MUNITION" : "KAUFEN"; if (habe) detail = "+" + x.ammoPack + " Schuss"; }
            }
            case VERBAND -> { titel = "Erste Hilfe"; detail = "Volle Gesundheit"; preis = WeaponSystem.MEDKIT_PRICE; knopf = "KAUFEN"; }
            case FALLSCHIRM -> { titel = "Fallschirm"; detail = p.fallschirme > 0 ? "Du hast " + p.fallschirme : "Reicht für einen Sprung"; preis = SCHIRM_PREIS; knopf = "KAUFEN"; }
            case ESSEN -> { titel = EconomySystem.essenName(d.wert); preis = EconomySystem.essenPreis(d.wert); knopf = "KAUFEN"; }
            case AUTO -> { VehicleType t = VehicleType.get(d.typ); titel = t.displayName; preis = EconomySystem.shopPrice(t.price); detail = (int) (t.maxSpeed * 3.6f) + " km/h"; knopf = "KAUFEN"; raub = false; }
            case KATALOG -> { titel = "Bestellterminal"; detail = "Alle Modelle und Farben"; knopf = "ANSEHEN"; raub = false; }
            case BOOT -> { titel = EconomySystem.bootName(d.wert); boolean h = es.hatBoot(d.wert); if (!h) preis = EconomySystem.bootPreis(d.wert); else detail = "Gehört dir"; knopf = h ? "HERHOLEN" : "KAUFEN"; raub = false; }
            case FLUGZEUG -> { titel = EconomySystem.flugzeugName(d.wert); boolean h = es.hatFlugzeug(d.wert); if (!h) preis = EconomySystem.flugzeugPreis(d.wert); else detail = "Gehört dir"; knopf = h ? "HERHOLEN" : "KAUFEN"; raub = false; }
            case OBERTEIL, HOSE -> { titel = (d.art == Art.HOSE ? "Hose " : "Oberteil ") + EconomySystem.farbName(d.wert); if (es.traegt(d.art == Art.OBERTEIL, d.wert)) { detail = "Trägst du gerade"; knopf = "ANGEZOGEN"; } else { preis = EconomySystem.KLEID; knopf = "KAUFEN"; } }
            case HUT, BRILLE -> {
                boolean hut = d.art == Art.HUT, habe = hut ? es.hatHut(d.wert) : es.hatBrille(d.wert), auf = (hut ? es.hat : es.glasses) == d.wert;
                titel = hut ? EconomySystem.hutName(d.wert) : EconomySystem.brillenName(d.wert);
                if (habe) { knopf = auf ? "ABLEGEN" : "AUFSETZEN"; detail = "Gehört dir"; } else { preis = hut ? EconomySystem.hutPreis(d.wert) : EconomySystem.brillenPreis(d.wert); knopf = "KAUFEN"; }
            }
            case STANDARD -> { titel = "Spiegel"; detail = "Zurück zum Standard-Outfit, gratis"; knopf = "UMZIEHEN"; raub = false; }
            case SCHALTER -> { titel = "Bankschalter"; detail = "Konto: " + MenuUi.chf(es.bank); knopf = "KONTO"; raub = false; if (laeuft) return; }
            case HEILEN -> {
                titel = "Behandlung"; raub = false;
                if (p.health >= p.maxHealth - 0.5f) { detail = "Du bist gesund"; knopf = "GESUND"; }
                else if (w.wantedLevel > 0) { detail = "Mit Fahndung behandelt dich hier niemand"; knopf = "GESPERRT"; }
                else { preis = ServicePoints.HEAL_PRICE; knopf = "HEILEN"; }
            }
            case VERTRAG -> { titel = ort() == null ? "Vertrag" : ort().name; raub = false; if (eigen(es)) detail = "Gehört dir"; else preis = es.liegenschaftPreis(ort()); knopf = "VERTRAG"; }
            case ZIMMER -> { titel = "Hotelzimmer"; detail = "Ausschlafen: volle Gesundheit, 8 Stunden später"; preis = 120; knopf = "SCHLAFEN"; raub = false; if (laeuft) return; }
            case TUNING -> { titel = "Tuning"; detail = "Fahr mit dem Auto vor die Werkstatt, zur orangen Säule"; knopf = "INFO"; raub = false; }
            case SPIELEN -> { titel = "Spielautomat"; preis = 10; knopf = "SPIELEN"; raub = false; }
            case SPIELTISCH -> { titel = d.wert == 0 ? "Billardtisch" : d.wert == 1 ? "Dartscheibe" : "Boxring"; detail = d.wert == 2 ? "Kampf gegen den nächsten Gegner" : "Gratis gegen einen Gast"; knopf = d.wert == 2 ? "BOXEN" : "SPIELEN"; raub = false; if (laeuft) return; }
            case TRAINIEREN -> { titel = d.wert == 0 ? "Laufband" : d.wert == 1 ? "Hantelbank" : d.wert == 2 ? "Bett" : "Sandsack"; boolean bett = d.wert == 2; detail = bett ? "Halten zum Ausruhen" : "Halten zum Trainieren"; knopf = bett ? "AUSRUHEN" : "TRAINIEREN"; halten = 4; raub = false; }
            case DURCHSUCHEN -> { titel = new String[]{"Schrank", "Kommode", "Kühlschrank", "Kiste", "Werkzeugschublade", "Medikamentenschrank", "Wandtresor", "Badezimmerschrank", "Aktenschrank", "Paketregal"}[d.wert]; knopf = d.wert == 6 ? "KNACKEN" : "DURCHSUCHEN"; halten = d.wert == 6 ? 5 : 1.2f; raub = false; }
            case KASSE -> {
                titel = "Kasse";
                if (laeuft) { if (haus.stand.kasse == 0) { detail = "Leer"; knopf = "LEER"; } else { knopf = "GELD NEHMEN"; halten = 3.5f; } }
                else if (eigen(es)) { knopf = "GRÜEZI"; detail = "Dein eigener Laden"; }
                else if (!bereit()) { knopf = "LEER"; detail = "Nach dem letzten Überfall ist noch nichts drin"; }
                else if (bewaffnet) { knopf = "AUSRAUBEN"; }
                else { knopf = "GRÜEZI"; detail = vorlage() == Vorlage.BANK ? "Konto am Schalter nebenan" : "Schau die Ware an und tippe KAUFEN"; }
            }
            case TRESOR -> {
                titel = "Tresor";
                if (haus.stand.offen) return;
                if (!bereit() && !laeuft) { detail = "Zeitschloss, noch gesperrt"; knopf = "ZU"; }
                else if (!bewaffnet && !laeuft) { detail = "Verschlossen"; knopf = "ZU"; }
                else { knopf = "AUFBRECHEN"; halten = 9; }
            }
            case BUENDEL -> { titel = "Geldbündel"; knopf = "EINSACKEN"; }
            case ZELLE -> {
                titel = "Zelle";
                if (haus.stand.offen) { detail = "Leer"; knopf = "LEER"; }
                else if (!bereit() && !laeuft) { detail = "Schwer bewacht"; knopf = "ZU"; }
                else if (!bewaffnet && !laeuft) { detail = "Ohne Waffe kommst du nicht weit"; knopf = "ZU"; }
                else { knopf = "BEFREIEN"; halten = 6; }
            }
            case LIFT -> { titel = d.wert == 0 ? "Lift" : "Treppe"; int n = Stockwerke.anzahl(haus.raum.t); detail = n == 1 ? "1 Obergeschoss" : n + " Obergeschosse"; knopf = d.wert == 0 ? "LIFT" : n == 1 ? "HINAUF" : "TREPPE"; raub = false; }
            case ANGEBOT -> { titel = ANGEBOT[d.wert][0]; detail = ANGEBOT[d.wert][1]; knopf = ANGEBOT[d.wert][2]; preis = ANGEBOTSPREIS[d.wert]; raub = false; if (laeuft) return; }
            default -> { return; }
        }
        boolean ware = raub && (d.art == Art.WAFFE || d.art == Art.VERBAND || d.art == Art.FALLSCHIRM || d.art == Art.ESSEN || d.art == Art.OBERTEIL || d.art == Art.HOSE || d.art == Art.HUT || d.art == Art.BRILLE);
        if (ware && preis >= 0) { knopf = "KLAUEN"; preis = -1; detail = klau >= 4 ? "Mehr kannst du nicht tragen" : null; }
        p.claimAction(knopf);
        haus.titel = titel;
        haus.detail = preis >= 0 ? MenuUi.chf(preis) + (detail == null ? "" : ", " + detail) : detail;
        if (d != dran) { dran = d; fortschritt = 0; }
        if (halten > 0) {
            boolean drueckt = w.controls.actionHeld || w.controls.actionPressed;
            if (w.controls.actionPressed && fortschritt == 0) beginn(w, d);
            w.controls.actionPressed = false;
            if (drueckt || seit < 0.25f) {
                if (drueckt) seit = 0;
                fortschritt += dt / halten;
                if (d.art == Art.KASSE) kasse(w);
                else if (d.art == Art.TRESOR || d.art == Art.ZELLE) { if ((bohrt -= dt) <= 0) { bohrt = 0.7f; AudioSystem.play("bohren", 0.8f, 0.85f + 0.35f * fortschritt); } }
                else if (d.art == Art.DURCHSUCHEN && (bohrt -= dt) <= 0) { bohrt = 0.55f; AudioSystem.play(w, "rascheln", 0.7f); }
                if (fortschritt >= 1) { fortschritt = 0; seit = 1; fertig(w, d); }
            } else fortschritt = d.art == Art.KASSE ? fortschritt : Math.max(0, fortschritt - dt * 1.5f);
            seit += dt;
            balken = fortschritt > 0 ? fortschritt : -1;
            return;
        }
        if (!w.controls.actionPressed) return;
        w.controls.actionPressed = false;
        tippen(w, d, es, ws, ware);
    }

    static final int SCHIRM_PREIS = 250;
    /** Einmal tippen: kaufen, klauen, benutzen. */
    void tippen(GameWorld w, Ding d, EconomySystem es, WeaponSystem ws, boolean gratis) {
        if (gratis) {
            if (klau >= 4) return;
            boolean ok = switch (d.art) {
                case WAFFE -> { ws.giveWeapon(d.wert, Weapon.get(d.wert).ammoPack); yield true; }
                case VERBAND -> { boolean n = w.player.health < w.player.maxHealth - 0.5f; w.player.health = w.player.maxHealth; yield n; }
                case FALLSCHIRM -> { w.player.fallschirme++; yield true; }
                case ESSEN -> es.essen(d.wert, true);
                case OBERTEIL, HOSE -> es.anziehen(d.art == Art.OBERTEIL, d.wert, true);
                case HUT, BRILLE -> es.aufsetzen(d.art == Art.HUT, d.wert, true);
                default -> false;
            };
            if (ok) { klau++; weg(d); AudioSystem.play(w, "rascheln", 0.9f); w.toast("Geklaut: " + haus.titel, 2f, GOLD); }
            return;
        }
        switch (d.art) {
            case WAFFE -> { if (ws.buy(d.wert, true)) kasseTon(w); }
            case VERBAND -> { if (ws.buyMedkit()) kasseTon(w); }
            case FALLSCHIRM -> { if (w.player.fallschirme >= 5) w.toast("Mehr als fünf kannst du nicht tragen", 2f); else if (w.spendMoney(SCHIRM_PREIS, "Fallschirm")) { w.player.fallschirme++; kasseTon(w); w.toast("Im Fall den Knopf FALLSCHIRM drücken", 3f); } }
            case ESSEN -> { if (es.essen(d.wert, false)) kasseTon(w); }
            case AUTO -> es.autoAussuchen(ort(), d.typ);
            case KATALOG -> es.katalog(ort());
            case BOOT -> es.grossesStueck(ort(), true, d.wert);
            case FLUGZEUG -> es.grossesStueck(ort(), false, d.wert);
            case OBERTEIL, HOSE -> { if (es.anziehen(d.art == Art.OBERTEIL, d.wert, false)) kasseTon(w); }
            case HUT, BRILLE -> { if (es.aufsetzen(d.art == Art.HUT, d.wert, false)) kasseTon(w); }
            case STANDARD -> es.standardKleider();
            case SCHALTER, VERTRAG -> es.katalog(ort());
            case HEILEN -> {
                if (w.wantedLevel > 0 || w.player.health >= w.player.maxHealth - 0.5f) return;
                if (w.spendMoney(ServicePoints.HEAL_PRICE, "Spital")) { w.player.health = w.player.maxHealth; w.toast("Du bist wieder gesund.", 2f, new Color(0.5f, 1f, 0.6f, 1)); }
            }
            case ZIMMER -> {
                if (w.wantedLevel > 0) { w.toast("Mit der Polizei im Nacken schläfst du nicht ein.", 2.5f, ROT); return; }
                if (w.spendMoney(120, "Hotelzimmer")) { w.dayTime = (w.dayTime + 8) % 24; w.player.health = w.player.maxHealth; w.toast("Gut geschlafen.", 2f); }
            }
            case LIFT -> { if (Stockwerke.anzahl(haus.raum.t) == 1) haus.fahre(haus.raum.t, 1); else haus.liftMenu(haus.raum.t, 0); }
            case ANGEBOT -> angebot(w, d.wert);
            case TUNING -> w.toast("Fahr mit deinem Auto zur orangen Säule vor der Werkstatt und tippe dann TUNING.", 4f, new Color(1f, 0.75f, 0.3f, 1));
            case SPIELTISCH -> { ch.blockcity.minigames.Minigames m = ch.blockcity.minigames.Minigames.get(w); if (w.wantedLevel > 0) w.toast("Nicht mit der Polizei im Nacken.", 2f, ROT); else if (m != null) m.freizeit.starte(d.wert); }
            case SPIELEN -> {
                if (!w.spendMoney(10, null)) return;
                float x = MathUtils.random();
                if (x < 0.66f) w.toast("Verloren. Noch eine Runde?", 1.5f); else w.addMoney(x < 0.95f ? 20 : 60, "Gewonnen");
            }
            case KASSE -> { if (!laeuft && bewaffnet && bereit() && !eigen(es)) starten(w); else if (!laeuft) w.toast("Grüezi!", 1.5f); }
            case BUENDEL -> { weg(d); int g = MathUtils.random(10, 30) * 10; w.addMoney(g, "Geldbündel"); AudioSystem.play(w, "rascheln", 0.8f); }
            default -> { }
        }
    }
    private static final String[][] ANGEBOT = {{"Frisierstuhl", "Schnitt, Bart und Farbe", "FRISUR"}, {"Kinokasse", "Ein Film dauert 2 Stunden und tut gut", "TICKET"}, {"Whirlpool", "Volle Gesundheit, 1 Stunde später", "BADEN"},
            {"Altar", "Kerze anzünden", "ANZÜNDEN"}, {"Bar", "Hausgetränk, +15 % Gesundheit", "BESTELLEN"}, {"Sammlung", "Deine Fundstücke aus aller Welt", "ANSCHAUEN"}};
    private static final int[] ANGEBOTSPREIS = {45, 18, 60, 2, 14, 0};
    private static final int[] HAARE = {0x1a120c, 0x5a3a1c, 0xd8b060, 0xb84a20, 0x9a9a9a, 0x3a78d8, 0xd84a9a, 0x48b058};

    private void angebot(GameWorld w, int was) {
        if ((was == 1 || was == 2) && w.wantedLevel > 0) { w.toast("Nicht mit der Polizei im Nacken.", 2f, ROT); return; }
        if (was == 0) { coiffeur(w); return; }
        if (was == 5) { ch.blockcity.world.Sammlung.oeffnen(w); return; }
        if (!w.spendMoney(ANGEBOTSPREIS[was], ANGEBOT[was][0])) return;
        kasseTon(w);
        Player p = w.player;
        float plus = was == 2 ? 1f : was == 1 ? 0.3f : was == 4 ? 0.15f : was == 3 ? 0.05f : 0;
        p.health = Math.min(p.maxHealth, p.health + plus * p.maxHealth);
        switch (was) {
            case 1 -> { w.dayTime = (w.dayTime + 2) % 24; w.toast("Guter Film. Zwei Stunden später.", 3f); }
            case 2 -> { w.dayTime = (w.dayTime + 1) % 24; w.toast("Herrlich entspannt.", 2.5f); }
            case 3 -> w.toast("Es wird ganz ruhig.", 2.5f, GOLD);
            default -> w.toast("Zum Wohl!", 2f, GOLD);
        }
    }
    private static final String[] HAARNAME = {"Schwarz", "Braun", "Blond", "Rot", "Grau", "Blau", "Pink", "Grün"};
    /** Schnitt, Bart und Farbe aussuchen. Jede Änderung kostet CHF 45. */
    private void coiffeur(GameWorld w) {
        ch.blockcity.economy.MenuPanel m = new ch.blockcity.economy.MenuPanel("Coiffeur");
        m.text = "Was darf es sein? Jede Änderung kostet " + MenuUi.chf(ANGEBOTSPREIS[0]) + ".";
        String[] s = ch.blockcity.entity.HumanLook.SCHNITT_NAME, b = ch.blockcity.entity.HumanLook.BART_NAME;
        for (int i = 0; i < s.length; i++) { int schnitt = ch.blockcity.entity.HumanLook.SCHNITT[i]; frisurWahl(w, m, "Schnitt: " + s[i], w.player.frisur == schnitt, () -> w.player.frisieren(schnitt, w.player.bart)); }
        for (int i = 0; i < b.length; i++) { int bart = i; frisurWahl(w, m, "Bart: " + b[i], w.player.bart == i, () -> w.player.frisieren(w.player.frisur, bart)); }
        for (int i = 0; i < HAARE.length; i++) { int f = HAARE[i]; frisurWahl(w, m, "Farbe: " + HAARNAME[i], w.player.haarfarbe == f, () -> w.player.haare(f)).swatch = new com.badlogic.gdx.graphics.Color((f << 8) | 255); }
        m.add("Fertig", null, pp -> MenuUi.close());
        MenuUi.open(m);
    }
    private ch.blockcity.economy.MenuPanel.Item frisurWahl(GameWorld w, ch.blockcity.economy.MenuPanel m, String name, boolean habe, Runnable tun) {
        ch.blockcity.economy.MenuPanel.Item it = m.add(name, habe ? "AKTUELL" : MenuUi.chf(ANGEBOTSPREIS[0]), pp -> {
            if (habe || !w.spendMoney(ANGEBOTSPREIS[0], "Coiffeur")) return;
            tun.run(); AudioSystem.play(w, "schere", 0.8f);
            int rolle = pp.scroll; coiffeur(w); MenuUi.rolle(rolle);
        });
        it.highlight = habe;
        return it;
    }
    private float bohrt;
    private final com.badlogic.gdx.math.Vector3 alarmOrt = new com.badlogic.gdx.math.Vector3();
    private void kasseTon(GameWorld w) { AudioSystem.play(w, "cash", 0.6f); }

    private void weg(Ding d) { d.weg = true; haus.stand.weg[haus.raum.dinge.indexOf(d, true)] = true; haus.stand.geraeumt = world.time; }

    private void beginn(GameWorld w, Ding d) {
        if ((d.art == Art.TRESOR || d.art == Art.ZELLE) && !laeuft) starten(w);
    }

    private void fertig(GameWorld w, Ding d) {
        switch (d.art) {
            case KASSE -> { haus.stand.kasse = 0; w.toast("Kasse leer: " + MenuUi.chf(beute), 2.5f, GOLD); }
            case TRESOR -> {
                haus.stand.offen = true;
                for (Ding q : haus.raum.dinge) if (q.art == Art.BUENDEL) q.weg = false;
                AudioSystem.play(w, "tresor", 0.9f);
                w.toast("Tresor offen! Sack die Bündel ein.", 3f, GOLD);
            }
            case ZELLE -> {
                haus.stand.offen = true;
                AudioSystem.play(w, "gitter", 0.9f);
                for (Insasse q : haus.leute) if (q.platz.haeftling && !q.dead) {
                    q.pos.set(haus.raum.t.weltX(d.vorU, d.vorV), haus.raum.t.basis, haus.raum.t.weltZ(d.vorU, d.vorV));
                    q.wechsle(Zustand.FOLGT); haeftling = q; haeftlingLohn = MathUtils.random(50, 100) * 10; dankTimer = 0;
                }
                ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.BEFREIT);
                w.toast("Der Häftling ist frei. Bring ihn hier raus!", 3.5f, GOLD);
            }
            case TRAINIEREN -> {
                if (w.time - trainiert < 60 && trainiert > 0) { w.toast(d.wert == 2 ? "Du bist hellwach." : "Gönn dir eine Pause.", 2f); return; }
                trainiert = w.time;
                w.player.health = Math.min(w.player.maxHealth, w.player.health + w.player.maxHealth * (d.wert == 2 ? 0.25f : 0.1f));
                w.toast(d.wert == 2 ? "Ausgeruht. +25 % Gesundheit" : "Gutes Training! +10 % Gesundheit", 2.5f, new Color(0.5f, 1f, 0.6f, 1));
            }
            case DURCHSUCHEN -> {
                weg(d);
                if (d.wert == 6) ch.blockcity.activities.Challenges.bump(ch.blockcity.activities.Challenges.TRESOR);
                if (d.wert == 6 && vorlage() == Vorlage.VERSTECK) { w.addMoney(MathUtils.random(50, 120) * 10, "Bandenkasse"); haus.panik(null); return; }
                if (d.wert == 6) { w.addMoney(MathUtils.random(10, 45) * 10, "Wandtresor"); WantedSystem.addHeat(w, 2f, 2f); w.toast("Stiller Alarm!", 2.5f, ROT); return; }
                if (MathUtils.random() < 0.25f) w.toast("Nichts Brauchbares.", 1.8f);
                else w.addMoney(MathUtils.random(1, 12) * 5, "Gefunden");
                boolean zeuge = false;
                for (Insasse q : haus.leute) if (!q.dead && q.zustand == Zustand.RUHT && q.pos.dst2(w.player.pos) < 60) zeuge = true;
                if (zeuge) { WantedSystem.addHeat(w, 1f, 1f); w.toast("Jemand hat dich beim Klauen gesehen!", 2.5f, ROT); }
            }
            default -> { }
        }
    }

    // ---------- Überfall ----------
    void starten(GameWorld w) {
        if (laeuft || haus.raum == null) return;
        laeuft = true; klau = 0; ausbezahlt = 0;
        haus.stand.raub = w.time; haus.stand.weg = new boolean[haus.raum.dinge.size]; haus.stand.offen = false; haus.stand.kasse = -1;
        Vorlage v = vorlage();
        boolean laden = ort() != null;
        beute = v == Vorlage.BANK ? MathUtils.random(10, 30) * 10 : laden ? MathUtils.random(10, 50) * 10 : MathUtils.random(5, 25) * 10;
        if (v == Vorlage.POLIZEI) { WantedSystem.addHeat(w, 4f, 4f); w.toast("GEFANGENENBEFREIUNG! 4 Sterne", 3f, ROT); }
        else if (gross()) { WantedSystem.addHeat(w, 5f); w.toast("BANKÜBERFALL! 5 Sterne", 3f, ROT); }
        else if (laden) { WantedSystem.addHeat(w, 3f, 3f); w.toast("Überfall: " + haus.name(), 2.5f, ROT); }
        else { WantedSystem.addHeat(w, 2f, 2f); w.toast("Überfall: " + haus.name(), 2.5f, ROT); }
        AudioSystem.play(w, "wanted", 0.6f);
        for (Insasse q : haus.leute) {
            if (q.dead || q.platz.haeftling || q.zustand != Zustand.RUHT) continue;
            if (q.platz.wache) q.wechsle(Zustand.KAEMPFT);
            else q.wechsle(q.platz.personal ? Zustand.HAENDE_HOCH : Zustand.FLIEHT);
        }
        System.out.println("[RAUB] " + haus.name() + " beute=" + beute + " wanted=" + w.wantedLevel);
    }

    /** Während ich zugreife, wandert das Geld in Schüben aus der Kasse. */
    private void kasse(GameWorld w) {
        int soll = Math.round(beute * Math.min(1, fortschritt) / 10f) * 10;
        if (fortschritt >= 1) soll = beute;
        if (soll - ausbezahlt < Math.min(beute - ausbezahlt, 30) || soll == ausbezahlt) return;
        w.addMoney(soll - ausbezahlt, null);
        ausbezahlt = soll;
        AudioSystem.play(w, "cash", 0.4f);
    }

    void update(GameWorld w, float dt) {
        WeaponSystem ws = WeaponSystem.get(w);
        Player p = w.player;
        bewaffnet = ws != null && ws.current != Weapon.FISTS && !p.dead && p.vehicle == null;
        if (haus.ziel == null || haus.ziel != dran) { balken = -1; if (haus.ziel == null) { if (dran != null && dran.art != Art.KASSE) fortschritt = 0; } }
        if (haeftling != null) begleiten(w, dt);
        if (haus.raum == null) return;
        if (gross() && w.time - haus.stand.raub < 45) AudioSystem.alarm(alarmOrt.set(haus.raum.t.x, haus.raum.t.basis + 2.5f, haus.raum.t.z));
        if (!haus.spielerDrin()) {
            drohen = 0;
            float d = (float) Math.hypot(haus.raum.t.x - p.pos.x, haus.raum.t.z - p.pos.z);
            if (laeuft && d > 20) laeuft = false;
            return;
        }
        // Mit gezogener Waffe auf das Personal zielen löst den Überfall aus
        Insasse opfer = null;
        if (bewaffnet && !laeuft && bereit() && raubbar() && (p.aiming || ws.aimMode)) opfer = imVisier(w);
        drohen = opfer != null ? drohen + dt : 0;
        if (drohen > 0.7f) starten(w);
        if (laeuft && vorlage() == Vorlage.WAFFEN) // Im Waffenladen greift der Chef selber zur Pistole, sobald ich mich abwende
            for (Insasse q : haus.leute) if (q.platz.personal && q.zustand == Zustand.HAENDE_HOCH) {
                float dx = q.pos.x - p.pos.x, dz = q.pos.z - p.pos.z, l = (float) Math.sqrt(dx * dx + dz * dz);
                float vorn = (dx * MathUtils.sin(w.camera.yaw) + dz * MathUtils.cos(w.camera.yaw)) / Math.max(0.1f, l);
                if (vorn < 0.3f && w.time - haus.stand.raub > 4f) q.wechsle(Zustand.KAEMPFT);
            }
        if (vorlage() == Vorlage.POLIZEI && w.wantedLevel >= 2) // Im Posten werde ich mit Fahndung sofort erkannt
            for (Insasse q : haus.leute) if (q.platz.wache && q.zustand == Zustand.RUHT) q.wechsle(Zustand.KAEMPFT);
    }

    private boolean raubbar() {
        EconomySystem es = EconomySystem.get(world);
        if (eigen(es)) return false;
        for (Ding d : haus.raum.dinge) if (d.art == Art.KASSE || d.art == Art.ZELLE) return true;
        return false;
    }

    private Insasse imVisier(GameWorld w) {
        float sx = MathUtils.sin(w.camera.yaw), sz = MathUtils.cos(w.camera.yaw);
        for (Insasse q : haus.leute) {
            if (!q.platz.personal || q.dead) continue;
            float dx = q.pos.x - w.player.pos.x, dz = q.pos.z - w.player.pos.z, l = (float) Math.sqrt(dx * dx + dz * dz);
            if (l < 9 && (dx * sx + dz * sz) / Math.max(0.1f, l) > 0.965f) return q;
        }
        return null;
    }

    private void begleiten(GameWorld w, float dt) {
        if (haeftling.dead || haeftling.removed || w.player.dead) { w.toast("Der Häftling hat es nicht geschafft.", 3f, ROT); haeftling = null; return; }
        if (haus.raum != null && (haus.raum.drin(haeftling.pos) || haus.raum.drin(w.player.pos))) return;
        dankTimer += dt;
        if (dankTimer < 2.5f) return;
        w.addMoney(haeftlingLohn, "Der befreite Häftling bedankt sich");
        haeftling.wechsle(Zustand.FLIEHT);
        haeftling = null;
    }

    // ---------- Geldbündel ----------
    private Model buendel;
    private ModelInstance bi;
    void render(RenderContext ctx, Environment licht) {
        if (!haus.stand.offen || vorlage() != Vorlage.BANK) return;
        if (bi == null) {
            buendel = new ModelBuilder().createBox(0.42f, 0.2f, 0.28f, new Material(ColorAttribute.createDiffuse(0.35f, 0.72f, 0.4f, 1)), Usage.Position | Usage.Normal);
            bi = new ModelInstance(buendel);
        }
        for (Ding d : haus.raum.dinge) if (d.art == Art.BUENDEL && !d.weg) { bi.transform.setToRotationRad(Vector3.Y, d.yaw).setTranslation(d.x, d.y + 0.04f, d.z); ctx.batch.render(bi, licht); }
    }
}
