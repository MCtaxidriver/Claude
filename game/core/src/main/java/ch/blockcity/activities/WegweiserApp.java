package ch.blockcity.activities;

import ch.blockcity.city.CityMap;
import ch.blockcity.firma.Firma;
import ch.blockcity.missions.Achievements;
import ch.blockcity.politik.Politik;
import ch.blockcity.story.StoryMission;
import ch.blockcity.story.StorySystem;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Handy-App WEGWEISER: Alles, was man in Block City machen kann, als Baum. Links die Äste mit Fortschritt, rechts die Blätter mit Route oder App. */
public final class WegweiserApp extends PhoneApp {
    private static final class Blatt { String was, wie, app; boolean da; Vector3 ort; }
    private static final String[] AST = {"GESCHICHTEN", "GELD UND FIRMA", "POLITIK", "BESITZ", "ORTE", "FAHREN UND FLIEGEN", "SPIELE UND SPORT", "ZUSAMMEN"};
    @SuppressWarnings("unchecked") private final Array<Blatt>[] baum = new Array[AST.length]; private int ast;
    @Override public String title() { return "WEGWEISER"; }
    @Override public boolean gross() { return true; }
    @Override public void onOpen() { super.onOpen(); baue(); }
    private void b(int a, String was, String wie, String app, Vector3 ort, boolean da) { Blatt x = new Blatt(); x.was = was; x.wie = wie; x.app = app; x.ort = ort; x.da = da; baum[a].add(x); }
    private boolean hat(String erfolg) { Achievements a = Achievements.get(world); for (int i = 0; i < Achievements.N; i++) if (a.name(i).equals(erfolg)) return a.unlocked(i); return false; }
    private Vector3 poi(String teil) { float bd = 1e18f; Vector3 v = null; for (CityMap.PointOfInterest p : world.city.pois) if (p.name != null && p.name.contains(teil) || p.type.equals(teil)) { float d = p.pos.dst2(world.player.pos); if (d < bd) { bd = d; v = p.pos; } } return v; }
    private void baue() {
        for (int i = 0; i < baum.length; i++) baum[i] = new Array<>(); StorySystem s = StorySystem.get(world); int f = 0; for (StoryMission m : s.agenten) if (s.fertig(m)) f++; Firma fi = Firma.get(world); Politik po = Politik.get(world); var g = ch.blockcity.economy.Grundbuch.get(world); var h = ch.blockcity.home.HomeSystem.get(world);
        b(0, "NADIAS GESCHICHTE", s.anzahlFertig() + " VON " + s.missionen.size + " MISSIONEN", "STORY", null, s.naechste() == null); b(0, "FALL NULLKOMMASIEBEN", f + " VON " + s.agenten.size + " AKTEN", "AGENT", null, f == s.agenten.size); b(0, "AUFTRÄGE UND COUPS", "JOBS, TAGESZIELE, ÜBERFÄLLE", "AUFTRÄGE", null, false); b(0, "BERUFE", "LOKFÜHRER, FEUERWEHR, FLUGTAXI UND 12 MEHR", "BERUFE", null, false);
        b(1, "FIRMA GRÜNDEN", fi.da ? fi.name : "AB CHF 100'000 STARTKAPITAL", "FIRMA", null, fi.da || hat("Gründer")); b(1, "AN DIE BÖRSE GEHEN", "AB 3 MIO FIRMENWERT", "FIRMA", null, hat("Börsengang")); b(1, "WELTNEUHEIT", "PRODUKT DER STUFE 6 ERFINDEN", "FIRMA", null, hat("Weltneuheit")); b(1, "AKTIEN HANDELN", "50'000 GEWINN MIT EINEM VERKAUF", "BÖRSE", null, hat("Börsenfuchs")); b(1, "FINANZTYP INTERVIEWEN", "VOR DER BANK", null, ch.blockcity.npc.Finanztyp.get(world).ort(), hat("Multiple Hundert")); b(1, "MILLIARDÄR WERDEN", "EINE MILLIARDE AUF DEM KONTO", "BANK", null, hat("Milliardär"));
        b(2, "GIPFELTREFFEN BESUCHEN", "BERGBAHN IM SÜDWESTEN", null, ch.blockcity.politik.Weltapero.get(world).poi() == null ? null : ch.blockcity.politik.Weltapero.get(world).poi().pos, hat("Weltgewandt")); b(2, "ABSTIMMUNG BEEINFLUSSEN", "IN " + po.in + " MONATEN AN DER URNE", "POLITIK", null, false); b(2, "EIN AMT GEWINNEN", Politik.AMT[po.amt], "POLITIK", null, hat("Gewählt")); b(2, "BUNDESRAT WERDEN", "AB 78 BELIEBTHEIT", "POLITIK", null, hat("Bundesrat"));
        b(3, "IMMOBILIEN KAUFEN", g.anzahl() + " GEHÖREN DIR", "IMMOBILIEN", null, g.anzahl() >= 50); b(3, "GANZE STRASSE BESITZEN", "DANN ZAHLEN ALLE MIETE", "IMMOBILIEN", null, hat("Monopolist")); b(3, "FALKENHORST KAUFEN", "VILLA MIT FLUGANZUG IM KELLER", "IMMOBILIEN", null, h.hatFalkenhorst()); b(3, "SUPERAUTO TORNADO X", "TIEFGARAGE DER VILLEN, MIT AUTOPILOT", "AUTOS", null, h.habe(ch.blockcity.vehicles.VehicleType.get(ch.blockcity.vehicles.VehicleType.SUPER))); b(3, "GARAGE FÜLLEN", "KAUFEN ODER KLAUEN UND UMLACKIEREN", "AUTOS", null, false);
        b(4, "SKYBAR WOLKE 171", "LIFT AM HOCHWIL TOWER", null, poi("Skybar"), hat("Über den Wolken")); b(4, "TANNHORN", "SEILBAHN AB TANNFELS", null, poi("Tannhorn"), false); b(4, "SCHNEEHORN", "GIPFELKREUZ UND SCHLITTEN", null, poi("Schneehorn"), false); b(4, "MUSEUM", "AUSSTELLUNG UND GARTEN", null, poi("Museum"), false); b(4, "CASINO", "ROULETTE UND AUTOMATEN", "CASINO", null, false); b(4, "SCHATZSUCHE", "GELDKOFFER IN DER GANZEN STADT", "SCHATZSUCHE", null, hat("Schatzkönig"));
        int ef = 0; for (StoryMission m : s.einsaetze) if (s.fertig(m)) ef++; b(0, "SCHIENE, WASSER, LUFT", ef + " VON " + s.einsaetze.size + " EINSÄTZEN", "EINSÄTZE", null, ef == s.einsaetze.size); b(5, "ZUG FAHREN", "ACHT BAHNHÖFE, RUND UM DIE KARTE", null, poi("Bahnhof"), hat("Alles fährt")); b(5, "FÄHRE", "SEEBURG, TANNFELS, EISENAU, TRÄGER", null, poi("Fähre"), false); b(5, "FLUGZEUGTRÄGER", "LANDEN UND MIT DEM KATAPULT STARTEN", null, poi("Flugzeugträger"), hat("Trägerlandung"));
        b(5, "LINIENFLUG", "BLOCK CITY NACH WESTFELD UND ZURÜCK", "FLUG", null, false); b(5, "F-35 KAUFEN", "HÄNDLER NEBEN DEM FLUGHAFEN, AB 7.3 MIO", null, poi("plane_shop"), ch.blockcity.economy.EconomySystem.get(world).hatFlugzeug(5)); b(5, "RINGSTRASSE UM DIE KARTE", "INSELRUNDE", "AUFTRÄGE", null, hat("Inselrunde")); b(5, "FLIEGEN, SCHWIMMEN, FAHREN", "GLETSCHER GT VOM AMT", "AGENT", null, s.agentFertig("a_luft")); b(5, "RADARKASTEN MIT 250", "AM RING", null, null, hat("Geblitzt")); b(5, "FLUGANZUG ÜBER 600 KM/H", "NITRO HALTEN", null, null, hat("Höhenflug"));
        b(6, "HANDYSPIELE", "GRÜEZI LAUF UND ELF WEITERE", "SPIELE", null, false); b(6, "BASKETBALL UND BOWLING", "KORB UND STRIKE", "AUFTRÄGE", null, hat("Strike!")); b(6, "FÄHIGKEITEN", Faehigkeiten.gesamt() + " STUFEN", "FÄHIGKEITEN", null, hat("Übermensch")); int e = Achievements.get(world).unlockedCount(); b(6, "ERFOLGE", e + " VON " + Achievements.N, null, null, e == Achievements.N);
        b(7, "ZUSAMMEN SPIELEN", "SERVERLISTE UND EINLADUNG", "MEHRSPIELER", null, false); b(7, "GEMEINSAME FIRMA", "TEILHABER EINLADEN, HÄUSER TEILEN", "FIRMA", null, fi.teilhaber.size > 1); b(7, "GELD SENDEN", "APP BATZEN", "BATZEN", null, false); b(7, "FREUNDE FINDEN", "ORTEN UND MITFAHREN", "FREUNDE", null, false);
    }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        if (baum[0] == null) baue(); m = Math.max(m, hud.textHeight(.7f) * 1.12f); x += m; w -= 2 * m; y += m * 1.4f; h -= m * 2.2f; float zh = h / AST.length, lb = w * .36f, sx = x + lb + m * 1.4f, rx = x + lb + m * 2.8f, rb = x + w - rx; Array<Blatt> l = baum[ast]; float bh = Math.min(h / Math.max(6, l.size), m * 6);
        for (int i = 0; i < AST.length; i++) { int da = 0; for (Blatt b : baum[i]) if (b.da) da++; float zy = y + h - (i + 1) * zh; boolean an = i == ast; box(hud, x, zy + zh * .06f, lb, zh * .88f, an ? .5f : .16f, an ? .34f : .21f, an ? .1f : .29f, 1); fit(hud, AST[i], x + m * .6f, zy + zh * .5f + hud.textHeight(.8f) / 2, lb - m * 4.4f, .8f, WHITE, 0); hud.drawText(da + "/" + baum[i].size, x + lb - m * .5f, zy + zh * .5f + hud.textHeight(.75f) / 2, .75f, da == baum[i].size ? GREEN : GRAY, 2); region(x, zy, lb, zh, i); }
        float d = m * .22f, ay = y + h - (ast + .5f) * zh, o = y + h - bh / 2, u = y + h - (l.size - .5f) * bh; box(hud, x + lb, ay - d / 2, sx - x - lb, d, 1, .75f, .25f, 1); box(hud, sx - d / 2, Math.min(ay, u), d, Math.max(ay, o) - Math.min(ay, u), 1, .75f, .25f, 1); // Stamm
        for (int i = 0; i < l.size; i++) { Blatt b = l.get(i); float zy = y + h - (i + 1) * bh, my = zy + bh / 2; box(hud, sx, my - d / 2, rx - sx, d, 1, .75f, .25f, 1); box(hud, rx, zy + bh * .07f, rb, bh * .86f, b.da ? .13f : .16f, b.da ? .38f : .21f, b.da ? .25f : .29f, 1); fit(hud, b.was, rx + m * .7f, zy + bh * .8f, rb * .68f, .85f, WHITE, 0); fit(hud, b.wie, rx + m * .7f, zy + bh * .4f, rb * .68f, .65f, GRAY, 0); if (b.ort != null || b.app != null) btn(hud, rx + rb * .74f, zy + bh * .2f, rb * .24f, bh * .6f, b.ort != null ? "ROUTE" : "ÖFFNEN", .75f, .18f, .46f, .38f, 100 + i); }
    }
    @Override protected void press(int id) {
        if (id < 100) { ast = id; return; } Blatt b = baum[ast].get(id - 100); if (b.ort == null) { PhoneHud.debugOeffne(b.app); return; } var g = ch.blockcity.nav.Navigator.get(world); g.setWaypoint(b.ort.x, b.ort.z, b.was); g.refresh(world); closePhone.run(); world.toast("Ziel " + b.was, 2);
    }
}
