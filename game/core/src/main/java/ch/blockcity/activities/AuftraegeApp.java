package ch.blockcity.activities;

import ch.blockcity.city.CityMap;
import ch.blockcity.innen.InnenSystem;
import ch.blockcity.innen.Tuer;
import ch.blockcity.innen.Vorlage;
import ch.blockcity.minigames.Minigames;
import ch.blockcity.missions.Jobs;
import ch.blockcity.missions.Mission;
import ch.blockcity.missions.MissionGen;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.missions.VehicleSpawner;
import ch.blockcity.nav.Navigator;
import ch.blockcity.ui.Hud;
import ch.blockcity.ui.Icons;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.utils.Array;

/**
 * Handy-App AUFTRÄGE: Alles, was ich in der Stadt tun kann, in einer Liste. Jobs, Aktivitäten, Tagesziele, Überfälle und
 * Verstecke mit Entfernung, Lohn, Rekord, GPS und Startknopf. Die Texte baue ich beim Öffnen, beim Zeichnen entsteht nichts Neues.
 */
public class AuftraegeApp extends PhoneApp {
    static final int ALLES = 0, JOBS = 1, AKTIV = 2, ZIELE = 3, COUPS = 4;
    private static final String[] REITER = {"ALLES", "JOBS", "AKTIVITÄTEN", "TAGESZIELE", "ÜBERFÄLLE"};
    private static final int B_REITER = 10, B_ABBRUCH = 20, B_NEUE = 21, B_GPS = 100, B_START = 200;

    /** Was der Startknopf tut. */
    private static final int S_JOB = 1, S_MINI = 2, S_SCHICHT = 3;

    private static final class Eintrag {
        int art, icon, farbe, start, nr, sterne;
        String titel = "", info = "", meta = "", lohn = "", startText;
        String[] zeilen;
        boolean ort;
        float x, z, dist = -1, fortschritt = -1;
    }

    public final MissionenApp boerse = new MissionenApp();
    private final Array<Eintrag> alle = new Array<>(), liste = new Array<>();
    private int reiter;
    private String zaehler = "", wartet = "";
    private int brichZeilen;
    private boolean laeuft;
    private String laufTitel = "", laufZiel = "", laufLohn = "", laufZeit;

    @Override public String title() { return "AUFTRÄGE"; }

    @Override public void onOpen() { super.onOpen(); baue(); }

    // ---------- Liste aufbauen ----------
    private void baue() {
        alle.clear();
        boerse.bereit(world);
        MissionSystem ms = MissionSystem.get(world);
        Mission a = ms == null ? null : ms.active;
        laeuft = a != null;
        if (laeuft) {
            laufTitel = "LÄUFT: " + gross(a.title);
            laufZiel = a.objective == null ? "" : gross(a.objective);
            laufLohn = a.reward > 0 ? "CHF " + a.reward : "";
            laufZeit = a.timer >= 0 ? "ZEIT " + Mission.fmtTime(a.timer) : null;
        }
        for (int i = 0; i < 3; i++) if (boerse.offer(i) != null) alle.add(job(boerse.offer(i), i));
        aktivitaeten();
        tagesziele();
        coups();
        zaehler = "ERLEDIGT: " + MissionenApp.done;
        int s = boerse.warten(world);
        wartet = s > 0 ? "NEUE JOBS IN " + s + " S SPIELZEIT" : "NEUE JOBS HOLEN";
        filtern();
    }

    private static String gross(String s) { return s.toUpperCase(java.util.Locale.ROOT); }

    private Eintrag neu(int art, int icon, int farbe, String titel, String info, String lohn) {
        Eintrag e = new Eintrag();
        e.art = art; e.icon = icon; e.farbe = farbe; e.titel = gross(titel); e.info = gross(info); e.lohn = lohn;
        alle.add(e);
        return e;
    }

    private void ort(Eintrag e, float x, float z) {
        e.ort = true; e.x = x; e.z = z;
        e.dist = (float) Math.hypot(x - world.player.pos.x, z - world.player.pos.z);
        Navigator.fmtDist(sb, e.dist);
        e.meta = e.meta.isEmpty() ? sb.toString() : sb + "   " + e.meta;
    }

    private Eintrag job(MissionGen.Offer o, int i) {
        Eintrag e = new Eintrag();
        e.art = JOBS; e.nr = i; e.start = S_JOB; e.startText = "ANNEHMEN"; e.sterne = o.stars;
        e.icon = switch (o.template) { case MissionGen.FAHRGAST -> Icons.TAXI; case MissionGen.AUTO -> Icons.AUTO; case MissionGen.SCHULDNER -> Icons.BANK; case MissionGen.FOTO -> Icons.KAMERA; case MissionGen.SAMMELN -> Icons.SCHATZ; default -> Icons.MISSION; };
        e.farbe = 0x99661f;
        e.titel = gross(o.title); e.info = gross(o.desc); e.lohn = "CHF " + o.reward;
        StringBuilder b = new StringBuilder(MissionGen.KIND[o.template]).append("   ").append(gross(MissionGen.fmtDist(o.dist)));
        if (o.limit > 0) b.append("   ZEIT ").append(Mission.fmtTime(o.limit));
        if (o.meta != null) b.append("   ").append(gross(o.meta));
        e.meta = b.toString(); e.dist = o.dist;
        return e;
    }

    private void aktivitaeten() {
        Minigames mg = Minigames.get(world);
        if (mg == null) return;
        mini(mg, Minigames.A_TAXI, Icons.TAXI, 0xc9a51c, "Taxi fahren", "Fahrgäste abholen und zum Ziel bringen. Je schneller, desto mehr Trinkgeld.", "CHF 100 BIS 400", "PRO FAHRT");
        mini(mg, Minigames.A_RENNEN, Icons.MAP + 23, 0x333a47, "Strassenrennen", "Sieben Checkpoints gegen die Uhr, mit deinem Auto.", "GOLD CHF 400", Minigames.bestRaceMs > 0 ? "BESTZEIT " + Minigames.raceTime() : "NOCH KEINE ZEIT");
        mini(mg, Minigames.A_PIZZA, Icons.PIZZA, 0xb8472a, "Pizza-Kurier", "Fünf Pizzen mit Zeitlimit ausliefern. Den Roller bekommst du dazu.", "BIS CHF 500", "REKORD CHF " + Minigames.bestPizza);
        mini(mg, Minigames.A_STAND, Icons.MAP + 13, 0x7a2424, "Schiessstand", "60 Sekunden auf Scheiben schiessen. Pistole und Munition sind gratis.", "CHF 8 PRO PUNKT", "REKORD " + Minigames.bestRange);
        mini(mg, Minigames.A_BASKET, Icons.MAP + 10, 0xc4681c, "Basketball", "60 Sekunden Körbe werfen. Von weit weg gibt es drei Punkte.", "BIS CHF 300", "REKORD " + Minigames.bestBasket);
        mini(mg, Minigames.A_BOWL, Icons.MAP + 11, 0x9c3f63, "Bowling", "Fünf Runden, Strike und Spare geben Bonus.", "BIS CHF 300", "REKORD " + Minigames.bestBowl);
        mini(mg, Minigames.A_ZOMBIE, Icons.MAP + 25, 0x3f7a33, "Zombies", "Im Labor den roten Knopf drücken und die Wellen überleben.", "GELD PRO WELLE", "REKORD WELLE " + Minigames.bestWave);
        mini(mg, Minigames.A_CHOP, Icons.MAP + 9, 0x59606b, "Autoverwertung", "Geklaute Autos verkaufen. Wunschliste mit 50 % mehr: " + mg.wunschliste(), "BIS CHF 500", "VERKAUFT " + Minigames.carsSold);
        mini(mg, Minigames.A_GOLF, Icons.MAP + 29, 0x2f8a4c, "Minigolf", "Sechs Bahnen mit Windmühle und Hügel. Mit höchstens 12 Schlägen gibt es am meisten.", "BIS CHF 500", ch.blockcity.minigames.Freizeit.golfRekord > 0 ? "REKORD " + ch.blockcity.minigames.Freizeit.golfRekord : "NEU");
        mini(mg, Minigames.A_ANGELN, Icons.MAP + 30, 0x2a68a8, "Angeln", "Auswerfen, auf den Biss warten und den Fisch einholen. Acht Arten leben im Wasser.", "NACH GEWICHT", "ARTEN " + Integer.bitCount(ch.blockcity.minigames.Freizeit.arten) + "/8");
        mini(mg, Minigames.A_RUMMEL, Icons.MAP + 35, 0xb83a68, "Vergnügungspark", "Achterbahn mit Looping, Freifallturm und Karussell. Jede Fahrt kostet CHF 10.", "SPASS", "");
        { CityMap.PointOfInterest pk = nahPark(); if (pk != null) ort(neu(AKTIV, Icons.MAP + 35, 0x2f8a4c, "Stadtpark", "Trampoline, Brunnen und ein Teich mit Enten zum Füttern.", "GRATIS"), pk.pos.x, pk.pos.z); }
        lokal(Vorlage.MUSEUM, Icons.MAP + 34, 0x6a4a38, "Museum", "In der Vitrine landet, was du auf dem Mond, im Meer und in der Stadt gefunden hast.", "CHF 500 PRO FUND");
        lokal(Vorlage.COIFFEUR, Icons.MAP + 33, 0xb04a70, "Coiffeur", "Neun Schnitte, Bart und Haarfarbe. Setz dich auf einen Frisierstuhl.", "PREIS CHF 45");
        lokal(Vorlage.BAR, Icons.AIM, 0x1f6b3a, "Billard und Darts", "In jeder Bar gegen einen Gast. Geh an den Tisch oder an die Scheibe.", "CHF 120 BIS 150");
        lokal(Vorlage.BOXCLUB, Icons.MISSION, 0xa82828, "Boxkampf", "Vier Gegner im Ring des Boxclubs. Weich aus und schlag zurück.", "BIS CHF 1200");
        CityMap.PointOfInterest tp = world.city.nearestPoi("tauchen", world.player.pos);
        if (tp != null) ort(neu(AKTIV, Icons.MAP + 31, 0x1a5a78, "Tauchgang", "Mit dem gelben U-Boot auf den Meeresgrund. Dort liegen Perlen und Truhen, und im Graben schläft ein Kraken.", "ABENTEUER"), tp.pos.x, tp.pos.z);
        CityMap.PointOfInterest sp = world.city.nearestPoi("ski", world.player.pos);
        if (sp != null) { Eintrag e = neu(AKTIV, Icons.MAP + 32, 0x3a78b0, "Skirennen", "Abfahrt am Schneehorn durch 24 Tore und über drei Schanzen.", "BIS CHF 800"); e.meta = ch.blockcity.minigames.Freizeit.skiMs > 0 ? String.format(java.util.Locale.ROOT, "BESTZEIT %.2f S", ch.blockcity.minigames.Freizeit.skiMs / 1000f) : "NEU"; ort(e, sp.pos.x, sp.pos.z); }
        CityMap.PointOfInterest rp = world.city.nearestPoi("rocket", world.player.pos);
        if (rp != null) ort(neu(AKTIV, Icons.MAP + 28, 0x30345a, "Flug zum Mond", "Am Raketenplatz Kap ganz im Südosten einsteigen. Oben warten Rover, Kristalle und eine Raumstation.", "ABENTEUER"), rp.pos.x, rp.pos.z);
        var v = world.player.vehicle;
        dienst("Feuerwehr", "Vier Brände löschen. Nah ans Feuer fahren und stehen bleiben, der Wagen spritzt von selbst.", Icons.MISSION, 0xc02a1c, 3, "BIS CHF 1020");
        dienst("Buslinie", "Sieben Haltestellen anfahren und warten, bis alle eingestiegen sind.", Icons.TAXI, 0x2a5ab0, 4, "BIS CHF 1000");
        dienst("Müllabfuhr", "Acht Haufen Abfallsäcke in der Nähe einsammeln.", Icons.SCHATZ, 0xc4681c, 5, "CHF 640");
        schicht("Ambulanz-Dienst", "Patienten ins Spital bringen. Dafür brauchst du eine Ambulanz.", Icons.MAP + 2, 0xb8362f, 1, VehicleSpawner.isAmbulance(v), "AMBULANZ NÖTIG");
        schicht("Paketdienst", "Pakete ausliefern. Dafür brauchst du einen Lieferwagen oder Pickup.", Icons.SCHATZ, 0x7a5a34, 2, VehicleSpawner.isVan(v), "LIEFERWAGEN NÖTIG");
        CityMap.PointOfInterest c = world.city.nearestPoi("casino", world.player.pos);
        if (c != null) ort(neu(AKTIV, Icons.CASINO, 0x1f6b3a, "Casino Goldklee", "Blackjack, Roulette, Spielautomat und Münzwurf ohne Gebühr.", "GLÜCKSSACHE"), c.pos.x, c.pos.z);
        Activities act = Activities.get(world);
        if (act != null && act.stunts.count > 0) {
            int n = rampe(act);
            Eintrag e = neu(AKTIV, Icons.MAP + 26, 0xb5651f, "Stuntsprung", "Mit Tempo über die Rampe. Je weiter du fliegst, desto mehr gibt es.", "GELD UND RESPEKT");
            e.meta = "GESCHAFFT " + act.stunts.stuntsDone;
            ort(e, act.stunts.rx[n], act.stunts.rz[n]);
        }
    }

    private int rampe(Activities a) {
        int n = 0; float bd = Float.MAX_VALUE;
        for (int i = 0; i < a.stunts.count; i++) {
            float d = (float) Math.hypot(a.stunts.rx[i] - world.player.pos.x, a.stunts.rz[i] - world.player.pos.z);
            if (d < bd) { bd = d; n = i; }
        }
        return n;
    }

    private final float[] xz = new float[2];
    private void mini(Minigames mg, int typ, int icon, int farbe, String titel, String info, String lohn, String meta) {
        Eintrag e = neu(AKTIV, icon, farbe, titel, info, lohn);
        e.meta = meta;
        if (mg.ort(typ, xz)) ort(e, xz[0], xz[1]);
        miniStart(mg, e, typ);
    }
    private void miniStart(Minigames mg, Eintrag e, int typ) {
        String t = mg.startText(typ);
        if (t == null && typ == Minigames.A_RENNEN) e.meta = "AUTO NÖTIG   " + e.meta;
        if (t != null) { e.start = S_MINI; e.nr = typ; e.startText = t; }
    }

    private CityMap.PointOfInterest nahPark() {
        CityMap.PointOfInterest best = null; float bd = Float.MAX_VALUE;
        for (CityMap.PointOfInterest p : world.city.pois) if (p.name.equals("Stadtpark")) { float d = p.pos.dst2(world.player.pos); if (d < bd) { bd = d; best = p; } }
        return best;
    }
    /** Beruf mit gestelltem Wagen, geht überall los. */
    private void dienst(String titel, String info, int icon, int farbe, int nr, String lohn) {
        Eintrag e = neu(AKTIV, icon, farbe, titel, info, lohn);
        e.start = S_SCHICHT; e.nr = nr; e.startText = "STARTEN"; e.meta = "WAGEN STEHT BEREIT";
    }

    private void schicht(String titel, String info, int icon, int farbe, int nr, boolean da, String fehlt) {
        Eintrag e = neu(AKTIV, icon, farbe, titel, info, "LOHN PRO FAHRT");
        if (da) { e.start = S_SCHICHT; e.nr = nr; e.startText = "STARTEN"; e.meta = "DU SITZT IM RICHTIGEN WAGEN"; } else e.meta = fehlt;
    }

    /** Zu welchem Minispiel ein Tagesziel gehört, sonst -1. Reihenfolge wie die Ziele in {@link Challenges}. */
    private static final int[] ZIEL_SPIEL = {Minigames.A_PIZZA, Minigames.A_RENNEN, Minigames.A_BASKET, Minigames.A_BOWL, Minigames.A_ZOMBIE, Minigames.A_CHOP, Minigames.A_TAXI, Minigames.A_STAND, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1};

    private void tagesziele() {
        Challenges c = Challenges.get(world);
        Minigames mg = Minigames.get(world);
        if (c == null) return;
        for (int i = 0; i < Challenges.SLOTS; i++) {
            int g = c.goalOf(i);
            Eintrag e = neu(ZIELE, Icons.AUFGABEN, 0x2f8a52, g < 0 ? "Neues Ziel" : c.text(i), g < 0 ? "Kommt in ein paar Sekunden Spielzeit." : "", g < 0 ? "" : "CHF " + c.reward(i));
            if (g < 0) continue;
            e.fortschritt = c.progress(i);
            e.meta = Math.round(e.fortschritt * 100) + " %";
            int typ = g < ZIEL_SPIEL.length ? ZIEL_SPIEL[g] : -1;
            if (typ >= 0 && mg != null) { if (mg.ort(typ, xz)) ort(e, xz[0], xz[1]); miniStart(mg, e, typ); }
            else if (g == 9) poi(e, "tuning_shop");
            else if (g == 11) { Activities a = Activities.get(world); if (a != null && a.stunts.count > 0) { int n = rampe(a); ort(e, a.stunts.rx[n], a.stunts.rz[n]); } }
            else if (g == 18) { Tuer t = versteck(null); if (t != null) ort(e, vor(t, true), vor(t, false)); }
            else if (g == 19) poi(e, "police");
        }
    }

    private boolean poi(Eintrag e, String typ) {
        CityMap.PointOfInterest p = world.city.nearestPoi(typ, world.player.pos);
        if (p != null) ort(e, p.pos.x, p.pos.z);
        return p != null;
    }

    private static float vor(Tuer t, boolean x) { return x ? t.x - t.nx * 1.5f : t.z - t.nz * 1.5f; }
    private final Array<Tuer> gezeigt = new Array<>();
    /** Nächstes Versteck, das noch nicht in der Liste steht. */
    /** Eintrag mit dem nächsten Lokal dieser Sorte. */
    private void lokal(Vorlage art, int icon, int farbe, String titel, String info, String lohn) {
        if (world.city.tueren == null) return;
        Tuer best = null; float bd = Float.MAX_VALUE;
        for (Tuer t : world.city.tueren.alle) {
            if (t.vorlage != art) continue;
            float d = (float) Math.hypot(t.x - world.player.pos.x, t.z - world.player.pos.z);
            if (d < bd) { bd = d; best = t; }
        }
        if (best != null) ort(neu(AKTIV, icon, farbe, titel, info, lohn), vor(best, true), vor(best, false));
    }

    private Tuer versteck(Array<Tuer> ohne) {
        if (world.city.tueren == null) return null;
        Tuer best = null; float bd = Float.MAX_VALUE;
        for (Tuer t : world.city.tueren.alle) {
            if (t.vorlage != Vorlage.VERSTECK || ohne != null && ohne.contains(t, true)) continue;
            float d = (float) Math.hypot(t.x - world.player.pos.x, t.z - world.player.pos.z);
            if (d < bd) { bd = d; best = t; }
        }
        return best;
    }

    private void coups() {
        raub("bank", Icons.MAP + 5, 0x9c7a1a, "Bank ausrauben", "Waffe ziehen, Tresor aufbrechen und die Bündel einsacken.", "KASSE UND TRESOR", 5);
        raub("police", Icons.MAP + 3, 0x2a3f9c, "Häftling befreien", "Im Polizeiposten die Zelle aufbrechen und den Häftling hinausbringen.", "CHF 500 BIS 1000", 4);
        raub("weapon_shop", Icons.MAP, 0x7a2424, "Waffenladen überfallen", "Auf das Personal zielen und die Kasse leeren. Der Chef schiesst zurück.", "CHF 100 BIS 500", 3);
        raub("gas_station", Icons.MAP + 6, 0x3a6f8a, "Tankstelle überfallen", "Auf das Personal zielen und die Kasse leeren.", "CHF 100 BIS 500", 3);
        raub("clothes_shop", Icons.MAP + 4, 0x9c3f7a, "Kleiderladen überfallen", "Auf das Personal zielen und die Kasse leeren.", "CHF 100 BIS 500", 3);
        gezeigt.clear();
        InnenSystem in = InnenSystem.get(world);
        for (int i = 0; i < 4; i++) {
            Tuer t = versteck(gezeigt);
            if (t == null) return;
            gezeigt.add(t);
            Eintrag e = neu(COUPS, Icons.CHEATS, 0x5a2a7a, "Bandenversteck", "Fünf Bewaffnete ausschalten. In den Tresoren liegt noch mehr Geld.", "CHF 800");
            e.meta = in != null && in.versteckLeer(t) ? "SCHON GERÄUMT" : "20 RESPEKT";
            ort(e, vor(t, true), vor(t, false));
        }
    }
    private void raub(String typ, int icon, int farbe, String titel, String info, String lohn, int sterne) {
        CityMap.PointOfInterest p = world.city.nearestPoi(typ, world.player.pos);
        if (p == null) return;
        Eintrag e = neu(COUPS, icon, farbe, titel, info, lohn);
        e.meta = sterne + " STERNE";
        ort(e, p.pos.x, p.pos.z);
    }

    private void filtern() {
        liste.clear();
        for (Eintrag e : alle) if (reiter == ALLES || e.art == reiter) liste.add(e);
        // Unter ALLES und bei den Überfällen steht das Nächste zuoberst, was ich überall starten kann ganz am Anfang
        if (reiter == ALLES || reiter == COUPS) liste.sort((a, b) -> Float.compare(rang(a), rang(b)));
        rolle = 0; brichZeilen = 0;
    }
    private static float rang(Eintrag e) { return e.art == ZIELE ? -1 : e.dist < 0 ? e.start != 0 ? 0 : 1e8f : e.dist; }

    // ---------- Zeichnen ----------
    private final Color farbe = new Color();
    private final StringBuilder bau = new StringBuilder();
    private String[] umbruch(Hud hud, String s, float size, float maxB) {
        if (hud.textWidth(s, size) <= maxB) return new String[]{s};
        String a = ""; int k = 0;
        String[] w = s.split(" ");
        bau.setLength(0);
        for (; k < w.length; k++) { int l = bau.length(); if (l > 0) bau.append(' '); bau.append(w[k]); if (hud.textWidth(bau.toString(), size) > maxB) { bau.setLength(l); break; } }
        a = bau.toString();
        bau.setLength(0);
        for (; k < w.length; k++) { if (bau.length() > 0) bau.append(' '); bau.append(w[k]); }
        return new String[]{a, bau.toString()};
    }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        float rh = h * 0.115f, g = m * 0.4f, tw = (w - 2 * m - 4 * g) / 5;
        float oben = y + h - m * 0.6f;
        for (int i = 0; i < 5; i++) {
            boolean an = reiter == i;
            btn(hud, x + m + i * (tw + g), oben - rh, tw, rh, REITER[i], 0.8f, an ? 0.75f : 0.2f, an ? 0.5f : 0.25f, an ? 0.1f : 0.33f, B_REITER + i);
        }
        oben -= rh + g * 1.5f;
        if (laeuft) {
            float bh = h * 0.2f, by = oben - bh, bw = w * 0.22f;
            box(hud, x + m, by, w - 2 * m, bh, 0.16f, 0.32f, 0.24f, 1f);
            float tb = w - 2 * m - bw - m * 2.5f, th = hud.textHeight(0.8f);
            fit(hud, laufTitel, x + m * 1.8f, by + bh - m * 0.7f, tb, 0.9f, GOLD, 0);
            fit(hud, laufZiel, x + m * 1.8f, by + bh - m * 1.2f - th * 1.3f, tb, 0.75f, WHITE, 0);
            hud.drawText(laufLohn, x + m * 1.8f, by + m * 0.5f + th, 0.75f, GREEN, 0);
            if (laufZeit != null) hud.drawText(laufZeit, x + w * 0.35f, by + m * 0.5f + th, 0.75f, GRAY, 0);
            btn(hud, x + w - m * 1.6f - bw, by + bh * 0.18f, bw, bh * 0.64f, "ABBRECHEN", 0.75f, 0.6f, 0.2f, 0.2f, B_ABBRUCH);
            oben = by - g * 1.5f;
        }
        float unten = y + m * 0.5f;
        if (reiter == JOBS) {
            float bh = h * 0.12f, bw = w * 0.56f;
            boolean jetzt = boerse.warten(world) == 0;
            btn(hud, x + m, unten, bw, bh, wartet, 0.75f, jetzt ? 0.2f : 0.24f, jetzt ? 0.4f : 0.27f, jetzt ? 0.65f : 0.33f, B_NEUE);
            hud.drawText(zaehler, x + w - m * 1.5f, unten + bh / 2 + hud.textHeight(0.8f) / 2, 0.8f, GREEN, 2);
            unten += bh + g * 1.5f;
        }
        liste(hud, x, unten, w, oben - unten, m, h);
    }

    private void liste(Hud hud, float x, float y, float w, float h, float m, float ganz) {
        float g = m * 0.5f, zh = Math.min(ganz * 0.265f, h), rand = m * 1.2f;
        rolleMax = Math.max(0, liste.size * (zh + g) - g - h);
        rolle = Math.min(rolle, rolleMax);
        // Der Batch bleibt an, ich schneide nur die Zeilen am Rand ab
        hud.batch.flush();
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        com.badlogic.gdx.graphics.glutils.HdpiUtils.glScissor(Math.round(x), Math.round(y), Math.round(w), Math.round(h));
        float ic = zh * 0.6f, bw = w * 0.19f, tx = x + m + ic + m * 1.4f, rechts = x + w - m - rand;
        float tb = rechts - bw - m * 1.2f - tx;
        if (brichZeilen != Math.round(tb)) { brichZeilen = Math.round(tb); for (Eintrag e : liste) e.zeilen = umbruch(hud, e.info, 0.75f, tb); }
        int erst = Math.max(0, (int) (rolle / (zh + g))), letzt = Math.min(liste.size - 1, (int) ((rolle + h) / (zh + g)));
        for (int i = erst; i <= letzt; i++) {
            Eintrag e = liste.get(i);
            float zy = y + h + rolle - i * (zh + g) - zh, r = (e.farbe >> 16 & 255) / 255f, gr = (e.farbe >> 8 & 255) / 255f, b = (e.farbe & 255) / 255f;
            box(hud, x + m, zy, w - m - rand, zh, 0.17f, 0.21f, 0.29f, 1f);
            box(hud, x + m * 1.5f, zy + (zh - ic) / 2, ic, ic, r, gr, b, 1f);
            float t65 = hud.textHeight(0.75f);
            fit(hud, e.titel, tx, zy + zh - zh * 0.09f, e.sterne > 0 ? tb * 0.72f : tb, 0.85f, GOLD, 0);
            if (e.sterne > 0) { float q = hud.textHeight(0.7f); for (int k = 0; k < 5; k++) box(hud, tx + tb - (5 - k) * (q + 3), zy + zh - zh * 0.09f - q, q, q, k < e.sterne ? 1f : 0.3f, k < e.sterne ? 0.8f : 0.33f, k < e.sterne ? 0.2f : 0.4f, 1f); }
            if (e.fortschritt >= 0) {
                box(hud, tx, zy + zh * 0.4f, tb, zh * 0.16f, 0.06f, 0.08f, 0.11f, 1f);
                box(hud, tx, zy + zh * 0.4f, tb * e.fortschritt, zh * 0.16f, 0.3f, 0.8f, 0.4f, 1f);
            } else for (int k = 0; k < e.zeilen.length; k++) fit(hud, e.zeilen[k], tx, zy + zh * 0.7f - k * t65 * 1.4f, tb, 0.75f, WHITE, 0);
            float my = zy + zh * 0.08f + t65;
            float lb = hud.textWidth(e.lohn, 0.75f);
            hud.drawText(e.lohn, tx, my, 0.75f, GREEN, 0);
            fit(hud, e.meta, tx + lb + (lb > 0 ? m * 1.4f : 0), my, tb - lb - m * 1.4f, 0.75f, GRAY, 0);
            // Knöpfe rechts: Start gross, GPS darunter oder allein
            float bx = rechts - bw - m * 0.5f, hoch = zh * 0.42f;
            boolean start = e.start != 0, gps = e.ort;
            if (start) knopf(hud, bx, zy + (gps ? zh * 0.52f : zh * 0.24f), bw, gps ? hoch : zh * 0.52f, e.startText, laeuft ? 0.27f : 0.16f, laeuft ? 0.3f : 0.55f, laeuft ? 0.34f : 0.3f, B_START + i, y, h);
            if (gps) knopf(hud, bx, zy + (start ? zh * 0.06f : zh * 0.24f), bw, start ? hoch : zh * 0.52f, "GPS", 0.2f, 0.4f, 0.65f, B_GPS + i, y, h);
        }
        hud.batch.flush();
        Icons.start(hud);
        for (int i = erst; i <= letzt; i++) {
            float zy = y + h + rolle - i * (zh + g) - zh;
            Icons.draw(hud.shapes, liste.get(i).icon, x + m * 1.5f + ic / 2, zy + zh / 2, ic * 0.9f);
        }
        Icons.ende(hud);
        hud.batch.flush();
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        // Zieh-Balken und Fläche zum Ziehen zwischen den Knöpfen
        if (rolleMax > 0) {
            float bh = h * h / (h + rolleMax), by = y + (h - bh) * (1 - rolle / rolleMax);
            box(hud, x + w - m * 0.9f, y, m * 0.5f, h, 0.08f, 0.1f, 0.14f, 1f);
            box(hud, x + w - m * 0.9f, by, m * 0.5f, bh, 0.45f, 0.52f, 0.62f, 1f);
        }
    }

    private void knopf(Hud hud, float x, float y, float w, float h, String t, float r, float g, float b, int id, float ab, float hoehe) {
        box(hud, x, y, w, h, r, g, b, 1f);
        fit(hud, t, x + w / 2, y + h / 2 + hud.textHeight(0.75f) / 2, w - 8f, 0.75f, WHITE, 1);
        // Was unter den Rand gerollt ist, darf ich nicht treffen
        float u = Math.max(y, ab), o = Math.min(y + h, ab + hoehe);
        if (o - u > h * 0.3f) listRegion(x, u, w, o - u, id);
    }

    // ---------- Tippen ----------
    @Override
    protected void press(int id) {
        MissionSystem ms = MissionSystem.get(world);
        if (id >= B_REITER && id < B_REITER + 5) { reiter = id - B_REITER; baue(); return; }
        if (id == B_ABBRUCH) { if (ms != null) ms.cancelActive(); MissionenApp.dirty = true; baue(); return; }
        if (id == B_NEUE) { if (boerse.warten(world) > 0) say("Die Zeit läuft nur bei geschlossenem Handy", 2.5f); else { boerse.neue(world); baue(); } return; }
        if (id >= B_GPS && id < B_GPS + liste.size) {
            Eintrag e = liste.get(id - B_GPS);
            Navigator nav = Navigator.get(world);
            if (nav == null || !e.ort) return;
            nav.setWaypoint(e.x, e.z, e.titel); nav.refresh(world);
            closePhone.run();
            if (nav.hasWp) world.toast("GPS: " + e.titel, 2.5f);
            return;
        }
        if (id < B_START || id >= B_START + liste.size) return;
        Eintrag e = liste.get(id - B_START);
        if (e.start == 0 || world.player.dead || ms == null) return;
        if (laeuft) { say("Beende zuerst den laufenden Auftrag", 2.5f); return; }
        Minigames mg = Minigames.get(world);
        if (mg != null && mg.isBusy()) { say("Es läuft schon eine Aktivität. Das X beendet sie", 2.5f); return; }
        closePhone.run();
        switch (e.start) {
            case S_JOB -> boerse.accept(ms, boerse.offer(e.nr));
            case S_SCHICHT -> ms.begin(e.nr > 2 ? new ch.blockcity.missions.Dienst(e.nr - 3) : e.nr == 1 ? Jobs.ambulance() : Jobs.parcel());
            default -> mg.starte(e.nr);
        }
    }

    /** Debug: gewählter Reiter. */
    public void debugReiter(int i) { reiter = i; baue(); }
    public int debugZeilen() { return liste.size; }
    /** Debug: Eintrag i lässt sich hier starten. */
    public boolean debugStartbar(int i) { return liste.get(i).start != 0; }
    public void debugStart(int i) { press(B_START + i); }
    public String debugTitel(int i) { return liste.get(i).titel; }
    public static final int D_GPS = B_GPS, D_START = B_START, D_REITER = B_REITER, D_ABBRUCH = B_ABBRUCH, D_AKTIV = AKTIV;
    public float debugRolle() { return rolle; }
}
