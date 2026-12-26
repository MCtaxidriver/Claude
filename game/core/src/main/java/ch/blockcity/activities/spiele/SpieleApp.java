package ch.blockcity.activities.spiele;

import ch.blockcity.activities.Activities;
import ch.blockcity.activities.PhoneApp;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.ui.Hud;
import ch.blockcity.ui.Icons;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/**
 * Handy-App SPIELE: Liste aller Handyspiele und der gemeinsame Rahmen mit Startbild, Pause, Ende, Rekord und Tönen.
 * Die Rekorde stehen in Preferences "blockcity-spiele", jede Welt hat eigene.
 */
public final class SpieleApp extends PhoneApp {
    public static final String PREFS = "blockcity-spiele";
    /** So viel gibt es für den ersten neuen Rekord am Spieltag. */
    public static final int LOHN = 40;
    private static final int PAUSE = 1, WEITER = 2, NEU = 3, LISTE = 4, CASINO = 5, SPIEL0 = 100;
    /** Breite der Seitenleiste in Feldeinheiten. */
    private static final float LEISTE = 34;

    private final Spiel[] spiele = {new Tram(), new Lagerhaus(), new Abriss(), new Geldstapel(), new Blindgaenger(), new Stadttaube(), new Hochhaus(), new Viererreihe(), new EggRace(), new GrueziLauf()};
    private final Bild<?>[] bilder = new Bild<?>[spiele.length];
    private final Stift stift = new Stift();
    private int aktiv = -1, lohnTag = -1;
    private Preferences prefs;
    private boolean geladen;
    /** Zeit seit dem Ende, damit ein hastiger Tipp nicht gleich neu startet. */
    private float seitEnde;
    private boolean neuerRekord, belohnt;
    private String lohnText = "";
    // Lage des Spielfelds in Pixeln
    private float fx, fy, fk;
    private String[] umbruch;
    private float umbruchB;
    private int umbruchFuer = -1;
    private final String[] rekordText = new String[spiele.length];
    private String punkteText = "0", hoechstText = "0", stufeText = "1";
    private int punkteAlt = -1, hoechstAlt = -1, stufeAlt = -1;

    public SpieleApp() { for (int i = 0; i < spiele.length; i++) bilder[i] = Bilder.zu(spiele[i]); }

    @Override public String title() { return "SPIELE"; }
    @Override public boolean gross() { return aktiv >= 0; }

    private void laden() {
        geladen = true;
        try { prefs = Gdx.app != null ? Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS)) : null; } catch (RuntimeException e) { prefs = null; }
        if (prefs == null) return;
        for (Spiel s : spiele) s.rekord = prefs.getInteger(s.id(), 0);
        lohnTag = prefs.getInteger("lohnTag", -1);
    }

    @Override public void onOpen() {
        super.onOpen();
        if (!geladen) laden();
        aktiv = -1; rekordTexte();
    }
    private void rekordTexte() { for (int i = 0; i < spiele.length; i++) rekordText[i] = spiele[i].rekord > 0 ? spiele[i].rekord < 10000 ? "REKORD " + spiele[i].rekord : "REK. " + spiele[i].rekord : "NEU"; }

    /** Zurück im Spiel führt zur Liste. Die Runde bleibt stehen, bis ich sie wieder öffne. */
    @Override public boolean back() {
        if (aktiv < 0) return false;
        onClose(); aktiv = -1; rekordTexte();
        return true;
    }
    /** Viererreihe gegen einen Mitspieler, der gerade zugesagt hat. */
    public void vierer() {
        for (int i = 0; i < spiele.length; i++) if (spiele[i] instanceof Viererreihe) { spiele[i].zustand = Spiel.START; oeffne(i); spiele[i].zustand = Spiel.LAUF; }
    }
    @Override public void onClose() {
        if (aktiv >= 0 && spiele[aktiv] instanceof Viererreihe && ch.blockcity.netz.Truppe.gegen("vierer")) ch.blockcity.netz.Netz.inst.truppe.partieEnde(true);
        if (aktiv >= 0 && spiele[aktiv].zustand == Spiel.LAUF) spiele[aktiv].zustand = Spiel.PAUSE;
    }

    private void oeffne(int i) {
        aktiv = i;
        Spiel s = spiele[i];
        punkteAlt = hoechstAlt = stufeAlt = -1;
        if (s.zustand == Spiel.ENDE) s.zustand = Spiel.START;
        if (s.zustand == Spiel.START) s.neu();
    }

    @Override protected void press(int id) {
        if (id >= SPIEL0 && id < SPIEL0 + spiele.length) { AudioSystem.play(world, "click", 0.5f); oeffne(id - SPIEL0); return; }
        if (aktiv < 0) { if (id == CASINO) { AudioSystem.play(world, "click", 0.5f); ch.blockcity.activities.PhoneHud.oeffneAus("CASINO", "SPIELE"); } return; }
        Spiel s = spiele[aktiv];
        AudioSystem.play(world, "click", 0.5f);
        switch (id) {
            case PAUSE -> { if (s.zustand == Spiel.LAUF) s.zustand = Spiel.PAUSE; }
            case WEITER -> s.zustand = Spiel.LAUF;
            case NEU -> { s.neu(); s.zustand = Spiel.LAUF; }
            case LISTE -> back();
            default -> { }
        }
    }

    // ---------- Eingabe ----------
    private Spiel laufend() { return aktiv >= 0 && spiele[aktiv].zustand == Spiel.LAUF && !spiele[aktiv].aus ? spiele[aktiv] : null; }
    @Override protected void runter(float x, float y, int f) { Spiel s = laufend(); if (s != null) s.runter((x - fx) / fk, (y - fy) / fk, f); }
    @Override protected void gezogen(float x, float y, int f) { Spiel s = laufend(); if (s != null) s.gezogen((x - fx) / fk, (y - fy) / fk, f); }
    @Override protected void los(float x, float y, int f) { Spiel s = laufend(); if (s != null) s.los((x - fx) / fk, (y - fy) / fk, f); }

    // ---------- Ablauf ----------
    private void laufe(Spiel s, float dt) {
        for (; dt > 0 && !s.aus; dt -= 1 / 120f) s.schritt(Math.min(dt, 1 / 120f));
        toene(s);
        if (!s.aus) return;
        s.zustand = Spiel.ENDE; seitEnde = 0;
        neuerRekord = s.punkte > s.rekord; belohnt = false;
        if (!neuerRekord) return;
        s.rekord = s.punkte;
        Activities a = Activities.get(world);
        int tag = a == null ? 0 : a.spieltag;
        if (tag != lohnTag) {
            lohnTag = tag; belohnt = true; lohnText = "+ CHF " + LOHN + " FÜR DEN ERSTEN REKORD HEUTE";
            world.addMoney(LOHN, null);
        }
        if (prefs != null) { prefs.putInteger(s.id(), s.rekord); prefs.putInteger("lohnTag", lohnTag); prefs.flush(); }
    }
    private static void toene(Spiel s) {
        if (s.ton == null) return;
        AudioSystem.play(s.ton, s.tonLaut, s.tonHoehe);
        s.ton = null;
    }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        if (aktiv < 0) { liste(hud, x, y, w, h, m); return; }
        Spiel s = spiele[aktiv];
        Bild<?> b = bilder[aktiv];
        float dt = Math.min(0.05f, Gdx.graphics.getDeltaTime());
        float k = h / 100, l = s.breit() ? 0 : LEISTE, breite = w / k - l;
        if (breite != s.breite) s.masse(breite);
        fx = x + l * k; fy = y; fk = k;
        if (s.zustand == Spiel.LAUF) laufe(s, dt);
        if (s.zustand != Spiel.PAUSE) b.uhr += dt;
        if (s.zustand == Spiel.ENDE) seitEnde += dt;
        Stift p = stift;
        p.setze(hud, fx, fy, k, breite);
        p.r(0, 0, breite, 100, b.grund());
        b.male(p);
        p.deck = 1; p.rand(0, 0, breite, 100);
        if (s.zustand != Spiel.LAUF) tafel(p, s);
        texte(s);
        if (s.breit()) {
            p.kiste(2, 86, 34, 12, 1.2f, 0x18202c);
            p.text(punkteText, 5, 96, 7, 28, 0xffe27a, 0);
            p.text("REKORD", breite / 2, 98, 3.4f, 40, 0xffffff, 1); p.text(hoechstText, breite / 2, 93, 4, 40, 0xffffff, 1);
            if (s.zustand == Spiel.LAUF) knopf(p, breite - 28, 86, 26, 12, "PAUSE", 4, 0x35507a, PAUSE);
        } else {
            p.setze(hud, x, y, k, LEISTE);
            p.r(0, 0, LEISTE, 100, 0x18202c); p.r(LEISTE - 0.6f, 0, 0.6f, 100, 0x0c1017);
            p.text(s.titel(), LEISTE / 2, 97, 4.4f, LEISTE - 4, 0xffe27a, 1);
            wert(p, "PUNKTE", punkteText, 86, 7); wert(p, "REKORD", hoechstText, 66, 5); wert(p, "STUFE", stufeText, 48, 5);
            if (s.zustand == Spiel.LAUF) knopf(p, 2, 2, LEISTE - 4.6f, 18, "PAUSE", 4.4f, 0x35507a, PAUSE);
        }
    }

    private static void wert(Stift p, String was, String zahl, float y, float gross) {
        p.kiste(2, y - 16, LEISTE - 4.6f, 16, 1, 0x232e3e);
        p.text(was, 4, y - 1.6f, 3.4f, LEISTE - 8, 0xa9b6c8, 0);
        p.text(zahl, LEISTE - 4.6f, y - 7.6f, gross, LEISTE - 8, 0xffffff, 2);
    }

    private void texte(Spiel s) {
        if (s.punkte != punkteAlt) { punkteAlt = s.punkte; punkteText = String.valueOf(s.punkte); }
        int r = Math.max(s.rekord, s.punkte);
        if (r != hoechstAlt) { hoechstAlt = r; hoechstText = String.valueOf(r); }
        if (s.stufe() != stufeAlt) { stufeAlt = s.stufe(); stufeText = String.valueOf(stufeAlt); }
    }

    private void knopf(Stift p, float x, float y, float w, float h, String t, float gross, int f, int id) {
        p.taste(x, y, w, h, f, false);
        p.text(t, x + w / 2, y + h / 2 + gross / 2 + 0.4f, gross, w - 3, 0xffffff, 1);
        region(p.ox + x * p.k, p.oy + y * p.k, w * p.k, h * p.k, id);
    }

    /** Startbild, Pause und Ende. */
    private void tafel(Stift p, Spiel s) {
        boolean ende = s.zustand == Spiel.ENDE, start = s.zustand == Spiel.START;
        if (ende && seitEnde < 0.9f) return; // kurz sehen, was passiert ist
        float b = s.breite, w = Math.min(b - 6, 132), x = (b - w) / 2, m = b / 2;
        p.deck = 0.45f; p.r(0, 0, b, 100, 0x05070b); p.deck = 0.95f;
        float o = s.breit() ? 84 : 94, u = 6;
        p.kiste(x, u, w, o - u, 2, 0x172030); p.deck = 1;
        p.r(x + 2, o - 1.4f, w - 4, 1.4f, 0xffc34b);
        p.text(ende ? s.grund : start ? s.titel() : "PAUSE", m, o - 5, start ? 9 : 7, w - 8, 0xffe27a, 1);
        if (start) {
            if (umbruchB != w || umbruchFuer != aktiv) { umbruchB = w; umbruchFuer = aktiv; umbruch = p.umbrechen(s.anleitung(), 3.6f, w - 8); }
            float hoehe = Math.min(8, (o - 21 - u - 30) / umbruch.length);
            for (int i = 0; i < umbruch.length; i++) p.text(umbruch[i], m, o - 20 - i * hoehe, 3.6f, w - 6, 0xffffff, 1);
            if (s.rekord > 0) p.text(rekordText[aktiv], m, u + 28, 4.2f, w - 8, 0x9fe8a8, 1);
        } else {
            p.text(punkteText, m, o - 17, 13, w - 8, 0xffffff, 1);
            p.text(ende && neuerRekord ? "NEUER REKORD" : "PUNKTE", m, o - 33, 5, w - 8, ende && neuerRekord ? 0x7dff9a : 0xa9b6c8, 1);
            if (ende && belohnt) p.text(lohnText, m, o - 42, 4.2f, w - 8, 0x7dff9a, 1);
            else if (!ende || !neuerRekord) { p.text("REKORD", m - 2, o - 42, 4.2f, w / 2, 0xa9b6c8, 2); p.text(hoechstText, m + 2, o - 42, 4.2f, w / 2, 0xffffff, 0); }
        }
        float kw = (w - 9) / 2;
        if (start) knopf(p, m - w * 0.3f, u + 3, w * 0.6f, 18, "START", 7, 0x2f9a50, NEU);
        else {
            if (!ende) knopf(p, x + 3, u + 21, w - 6, 14, "WEITER", 5.4f, 0x2f9a50, WEITER);
            knopf(p, x + 3, u + 3, kw, 16, ende ? "NOCHMAL" : "NEU STARTEN", 4.6f, ende ? 0x2f9a50 : 0x8a6a22, NEU);
            knopf(p, x + 6 + kw, u + 3, kw, 16, "ALLE SPIELE", 4.6f, 0x35507a, LISTE);
        }
    }

    // ---------- Liste ----------
    private void liste(Hud hud, float x, float y, float w, float h, float m) {
        Stift p = stift;
        float k = h / 100, b = w / k;
        p.setze(hud, x, y, k, b);
        p.text("SPIELE", 3, 97, 6, 60, 0xffe27a, 0);
        p.text(lohnFrei() ? "ERSTER REKORD HEUTE: CHF 40" : "BELOHNUNG HEUTE SCHON GEHOLT", b - 3, 96.4f, 4, b - 45, lohnFrei() ? 0x9fe8a8 : 0xa9b6c8, 2);
        int sp = 4, ze = 3;
        float g = 2.5f, kw = (b - 2 * 3 - (sp - 1) * g) / sp, kh = (87 - (ze - 1) * g) / ze;
        // Schmale Kacheln (4:3) zeigen den Namen unter dem Bild, breite daneben
        boolean schmal = kw < 52;
        float s = schmal ? kh - 12.5f : Math.min(kh - 5, kw - 39), bildB = schmal ? kw : s + 5;
        for (int i = 0; i < spiele.length; i++) {
            float kx = 3 + i % sp * (kw + g), ky = 89 - (i / sp + 1) * kh - i / sp * g;
            p.kiste(kx, ky, kw, kh, 1.4f, 0x232e3e); p.kiste(kx, schmal ? ky + 11 : ky, bildB, schmal ? kh - 11 : kh, 1.4f, bilder[i].grund());
            float tx = schmal ? kx + kw / 2 : kx + bildB + 2, tb = schmal ? kw - 2 : kw - bildB - 3;
            int al = schmal ? 1 : 0;
            boolean pause = spiele[i].zustand == Spiel.PAUSE;
            p.text(spiele[i].titel(), tx, schmal ? ky + 10 : ky + kh - 5, 3.4f, tb, 0xffffff, al);
            p.text(pause ? "PAUSIERT" : rekordText[i], tx, schmal ? ky + 5 : ky + kh - 13.5f, 3.2f, tb, pause ? 0x7dff9a : spiele[i].rekord > 0 ? 0xffe27a : 0xa9b6c8, al);
            region(x + kx * k, y + ky * k, kw * k, kh * k, SPIEL0 + i);
        }
        // Die zwei letzten Felder gehören dem Online Casino
        float cx = 3 + 2 * (kw + g), cy = 89 - 3 * kh - 2 * g, cb = 2 * kw + g, ck = Math.min(kh, cb * .4f);
        p.kiste(cx, cy, cb, kh, 1.4f, 0x14502c); p.r(cx + 1.4f, cy + kh - 1.2f, cb - 2.8f, 1.2f, 0xffc34b);
        p.text("ONLINE CASINO", cx + ck + 2, cy + kh - 4.5f, 5.4f, cb - ck - 4, 0xffe27a, 0); p.text("BLACKJACK, ROULETTE", cx + ck + 2, cy + kh - 13, 3.4f, cb - ck - 4, 0xffffff, 0); p.text("AUTOMAT, MÜNZWURF", cx + ck + 2, cy + kh - 19, 3.4f, cb - ck - 4, 0xffffff, 0);
        region(x + cx * k, y + cy * k, cb * k, kh * k, CASINO);
        Icons.start(hud);
        Icons.draw(hud.shapes, Icons.CASINO, x + (cx + ck / 2 + 1) * k, y + (cy + kh / 2) * k, ck * .8f * k);
        for (int i = 0; i < spiele.length; i++) {
            float kx = 3 + i % sp * (kw + g), ky = 89 - (i / sp + 1) * kh - i / sp * g;
            Icons.draw(hud.shapes, Icons.SPIEL + i, x + (kx + bildB / 2) * k, y + (schmal ? ky + 11 + (kh - 11) / 2 : ky + kh / 2) * k, s * k);
        }
        Icons.ende(hud);
    }
    private boolean lohnFrei() { Activities a = Activities.get(world); return a == null || a.spieltag != lohnTag; }

    // ---------- Debug ----------
    public int debugAnzahl() { return spiele.length; }
    public Spiel debugSpiel(int i) { return spiele[i]; }
    public int debugAktiv() { return aktiv; }
    /** Feldeinheiten in Bildschirmpunkte (y nach oben). */
    public void debugPunkt(float x, float y, float[] xy) { xy[0] = fx + x * fk; xy[1] = fy + y * fk; }
    public static int debugId(int spiel) { return SPIEL0 + spiel; }
    public static final int D_PAUSE = PAUSE, D_WEITER = WEITER, D_NEU = NEU, D_LISTE = LISTE, D_CASINO = CASINO;
}
