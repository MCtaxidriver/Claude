package ch.blockcity.netz;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.util.ArrayList;
import java.util.List;

/**
 * MEHRSPIELER: Liste aller Städte, die gerade offen sind, mit Name, Leuten, Ping und was dort läuft. Gemerkte Server bleiben
 * in der Liste, auch wenn sie gerade zu sind. Zweiter Reiter: was die Leute in meiner Stadt gerade spielen, zum Mitmachen.
 * Die App läuft im Handy und direkt im Hauptmenü.
 */
public final class ServerApp extends PhoneApp {
    private static final int T0 = 1, SUCHEN = 5, DAZU = 6, OEFFNEN = 7, VERLASSEN = 8, NAME = 9, FREUNDE = 10, VOR = 11, WECHSELN = 12, REIN = 100, WEG = 200, MIT = 300, SPIEL = 400;
    private static final int PRO = 5;
    /** Vom Hauptmenü gesetzt: vor dem Beitreten zuerst eine Welt starten. */
    public interface Start { void los(String ziel); }
    public Start start;
    /** Ziel, das die eigene Stadt öffnet statt einer fremden beizutreten. */
    public static final String AUF = "*";
    /** Merkt sich das Ziel über das Laden einer Welt hinweg. Im Browser lädt dabei die ganze Seite neu, darum steht es im Speicher. */
    public static void merkeZiel(String z) { var p = Netz.prefs(); if (p != null) { p.putString("ziel", z); p.flush(); } }
    public static void zumZiel() {
        var p = Netz.prefs(); String z = p == null ? "" : p.getString("ziel", "");
        if (z.isEmpty()) return;
        p.remove("ziel"); p.flush(); los(z);
    }
    public static void los(String z) { if (Netz.leitung == null) return; if (z.equals(AUF)) Netz.leitung.oeffnen(); else Netz.leitung.beitreten(z); }
    private final List<Leitung.Stadt> liste = new ArrayList<>();
    private int tab, seite;
    private float neu;

    @Override public String title() { return "MEHRSPIELER"; }
    @Override public boolean gross() { return true; }
    @Override public void onOpen() { super.onOpen(); tab = Netz.zusammen() ? 1 : 0; seite = 0; laden(); suchen(); }

    /** Aus dem Hauptmenü öffnen. */
    public void oeffnen(ch.blockcity.GameWorld w) { world = w; onOpen(); }
    private void laden() {
        synchronized (liste) {
            liste.clear();
            var p = Netz.prefs();
            if (p == null) return;
            String alt = p.getString("server", ""), alle = p.getString("serverliste", "");
            if (!alt.isEmpty() && !(";" + alle + ";").contains(";" + alt + ";")) alle = alle.isEmpty() ? alt : alle + ";" + alt;
            for (String a : alle.split(";")) if (!a.isEmpty()) { Leitung.Stadt s = new Leitung.Stadt(a); s.gemerkt = true; liste.add(s); }
        }
    }
    private void merken() {
        var p = Netz.prefs();
        if (p == null) return;
        StringBuilder b = new StringBuilder();
        synchronized (liste) { for (Leitung.Stadt s : liste) if (s.gemerkt) { if (b.length() > 0) b.append(';'); b.append(s.adresse); } }
        p.putString("serverliste", b.toString()); p.remove("server"); p.flush();
    }
    private void suchen() {
        if (Netz.leitung == null) return;
        synchronized (liste) { for (int i = liste.size() - 1; i >= 0; i--) { if (!liste.get(i).gemerkt) liste.remove(i); else liste.get(i).ping = -1; } }
        Netz.leitung.durchsuchen(liste); neu = 12;
    }

    /** In einer Einzelspieler Welt gibt es kein Netz, nur den Weg hinüber. */
    static boolean allein() { return !ch.blockcity.Worlds.netzErlaubt(); }
    static final String[] ALLEIN = {"DAS IST EINE EINZELSPIELER WELT.", "HIER KOMMT NIEMAND HINEIN UND NICHTS DARAUS GEHT INS NETZ.", "IM MEHRSPIELER HAST DU EINEN EIGENEN SPIELSTAND."};
    static void hinueber() { var g = ch.blockcity.GameScreen.current; if (g != null) g.menu.zumMehrspieler(); }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Netz n = Netz.inst; Leitung l = Netz.leitung;
        float th = hud.textHeight(1);
        if (l == null || n == null) { fit(hud, "AUF DIESEM GERÄT GIBT ES KEINEN MULTIPLAYER", x + w / 2, y + h / 2, w - 2 * m, 1, WHITE, 1); return; }
        float top = y + h - m * .5f, bh = th * 2.3f;
        if (start == null && allein()) { for (int i = 0; i < 3; i++) fit(hud, ALLEIN[i], x + w / 2, y + h * .72f - i * th * 2.2f, w - 3 * m, i == 0 ? 1.1f : .85f, i == 0 ? GOLD : WHITE, 1); btn(hud, x + w * .22f, y + h * .16f, w * .56f, th * 3.4f, "ZUM MEHRSPIELER WECHSELN", 1, .15f, .42f, .65f, WECHSELN); return; }
        btn(hud, x + m, top - bh, w * .15f, bh, "SERVER", .9f, tab == 0 ? .25f : .15f, tab == 0 ? .5f : .2f, tab == 0 ? .4f : .25f, T0);
        btn(hud, x + m * 1.3f + w * .15f, top - bh, w * .17f, bh, "SPIELE", .9f, tab == 1 ? .25f : .15f, tab == 1 ? .5f : .2f, tab == 1 ? .4f : .25f, T0 + 1);
        btn(hud, x + m * 1.6f + w * .32f, top - bh, w * .2f, bh, "RANGLISTE", .9f, tab == 2 ? .25f : .15f, tab == 2 ? .5f : .2f, tab == 2 ? .4f : .25f, T0 + 2);
        fit(hud, "DU BIST " + n.meinName(), x + m * 2 + w * .52f, top - bh / 2 + hud.textHeight(.85f) / 2, w * .2f, .85f, GOLD, 0);
        btn(hud, x + w - m - w * .22f, top - bh, w * .22f, bh, "NAME ÄNDERN", .8f, .25f, .3f, .4f, NAME);
        top -= bh + m * .5f;
        if (tab == 0) server(hud, n, l, x, y, w, top - y, m, th, bh); else if (tab == 2) rang(hud, x, y, w, top - y, m, th); else spiele(hud, n, x, y, w, top - y, m, th, bh);
    }

    private void server(Hud hud, Netz n, Leitung l, float x, float y, float w, float h, float m, float th, float bh) {
        boolean drin = l.lage() == Leitung.OFFEN;
        if (l.lage() == Leitung.SUCHT) fit(hud, l.gastgeber() ? "ICH ÖFFNE DEINE STADT ..." : "ICH VERBINDE ...", x + w / 2, y + h * .55f, w, 1.1f, WHITE, 1);
        float bw = (w - 2 * m - m * .9f) / 4, unten = y + m * .4f;
        btn(hud, x + m, unten, bw, bh, l.sucheLaeuft() ? "SUCHE LÄUFT ..." : "NEU SUCHEN", .8f, .2f, .4f, .65f, SUCHEN);
        btn(hud, x + m + (bw + m * .3f), unten, bw, bh, "HINZUFÜGEN", .8f, .25f, .3f, .45f, DAZU);
        if (drin) btn(hud, x + m + 2 * (bw + m * .3f), unten, bw, bh, l.gastgeber() ? "STADT SCHLIESSEN" : "VERLASSEN", .8f, .55f, .22f, .22f, VERLASSEN);
        else if (l.kannOeffnen()) btn(hud, x + m + 2 * (bw + m * .3f), unten, bw, bh, "EIGENE ÖFFNEN", .8f, .2f, .55f, .3f, OEFFNEN);
        int zahl; synchronized (liste) { zahl = liste.size(); }
        int seiten = Math.max(1, (zahl + PRO - 1) / PRO); seite = Math.min(seite, seiten - 1);
        if (seiten > 1) btn(hud, x + m + 3 * (bw + m * .3f), unten, bw, bh, "SEITE " + (seite + 1) + "/" + seiten + " >", .8f, .25f, .3f, .45f, VOR);
        else if (drin) btn(hud, x + m + 3 * (bw + m * .3f), unten, bw, bh, "FREUNDE", .8f, .3f, .3f, .6f, FREUNDE);
        if (l.fehler() != null) fit(hud, l.fehler(), x + w / 2, unten + bh + th * 1.3f, w - 2 * m, .8f, RED, 1);
        if (l.lage() == Leitung.SUCHT) return;
        float oben = y + h, platz = oben - unten - bh - th * 1.7f, gap = m * .3f, rh = Math.min((platz - gap * (PRO - 1)) / PRO, th * 4.4f);
        if (zahl == 0) {
            String[] t = l.sucheLaeuft() ? new String[]{"ICH SUCHE OFFENE STÄDTE IM WLAN ..."} : l.kannOeffnen() ? new String[]{"KEINE OFFENE STADT GEFUNDEN.", "ALLE IM GLEICHEN WLAN: EINER TIPPT AUF EIGENE ÖFFNEN, DANN ERSCHEINT SEINE STADT HIER.", "EIGENEN SERVER ODER FREUND IM INTERNET: HINZUFÜGEN UND ADRESSE EINTIPPEN."}
                    : new String[]{"DER BROWSER DARF DAS WLAN NICHT ABSUCHEN.", "TIPPE AUF HINZUFÜGEN UND GIB DIE ADRESSE DEINES FREUNDES EIN."};
            for (int i = 0; i < t.length; i++) fit(hud, t[i], x + w / 2, oben - th * (2.5f + i * 2), w - 3 * m, .85f, i == 0 ? WHITE : GRAY, 1);
            return;
        }
        for (int k = 0; k < PRO; k++) {
            int i = seite * PRO + k; Leitung.Stadt s;
            synchronized (liste) { if (i >= liste.size()) break; s = liste.get(i); }
            float ry = oben - (k + 1) * rh - k * gap, tx = x + m * 2.2f, kw = w * .17f, z1 = ry + rh * .84f, z2 = ry + rh * .44f;
            boolean da = s.ping >= 0, meine = drin && l.adresse() != null && l.adresse().endsWith("//" + s.adresse);
            box(hud, x + m, ry, w - 2 * m, rh, meine ? .14f : .17f, meine ? .32f : .21f, meine ? .24f : .29f, 1);
            // Balken wie beim Empfang: grün schnell, gelb mittel, rot zu
            for (int b = 0; b < 4; b++) { boolean voll = da && (s.ping < 40 ? 4 : s.ping < 100 ? 3 : s.ping < 220 ? 2 : 1) > b; box(hud, x + m * 1.25f + b * m * .22f, ry + rh * .3f, m * .16f, rh * (.12f + b * .09f), voll ? .3f : .3f, voll ? .85f : .32f, voll ? .4f : .36f, 1); }
            tx += m * .3f;
            fit(hud, (s.name.isEmpty() ? s.adresse : s.laeuft.equals("SERVER") ? s.name : "STADT VON " + s.name) + (meine ? "  (HIER BIST DU)" : ""), tx, z1, w * .48f, .9f, WHITE, 0);
            fit(hud, s.ping == -1 ? "FRAGE NACH ..." : s.ping == -2 ? "NICHT ERREICHBAR, " + s.adresse : s.leute < 0 ? "ÄLTERE VERSION, " + s.adresse : s.laeuft + ", VERSION " + (s.version.isEmpty() ? "?" : s.version) + ", " + s.ping + " MS", tx, z2, w * .48f, .7f, s.ping == -2 ? RED : GRAY, 0);
            if (da && s.leute >= 0) fit(hud, s.leute + "/" + s.plaetze, x + w - m * 1.6f - 2 * kw, ry + rh / 2 + th * .5f, w * .1f, 1, s.leute >= s.plaetze ? RED : GREEN, 2);
            if (da && !meine) btn(hud, x + w - m * 1.3f - kw, ry + rh * .14f, kw, rh * .72f, "BEITRETEN", .85f, .2f, .55f, .3f, REIN + i);
            if (s.gemerkt) btn(hud, x + w - m * 1.6f - kw * 1.7f, ry + rh * .14f, kw * .62f, rh * .72f, "WEG", .7f, .4f, .25f, .25f, WEG + i);
            else if (da) btn(hud, x + w - m * 1.6f - kw * 1.7f, ry + rh * .14f, kw * .62f, rh * .72f, "MERKEN", .7f, .3f, .33f, .45f, WEG + i);
        }
        neu -= Gdx.graphics.getDeltaTime();
        if (neu <= 0 && !l.sucheLaeuft()) { neu = 12; List<Leitung.Stadt> k; synchronized (liste) { k = new ArrayList<>(liste); } if (!k.isEmpty()) l.durchsuchen(liste); }
    }

    private void rang(Hud hud, float x, float y, float w, float h, float m, float th) {
        var l = Raeuber.rangliste(); float o = y + h, zh = Math.min(th * 2.5f, (h - th * 2) / 9); fit(hud, l.size == 0 ? "NOCH KEIN SPIEL. STARTE RÄUBER UND POLIZEI UNTER SPIELE." : "RÄUBER UND POLIZEI: SIEGE UND SPIELE", x + m, o, w - 2 * m, .85f, GOLD, 0);
        for (int i = 0; i < Math.min(8, l.size); i++) { String[] z = l.get(i); float zy = o - th * 1.7f - (i + 1) * zh; box(hud, x + m, zy + zh * .06f, w - 2 * m, zh * .88f, i == 0 ? .34f : .16f, i == 0 ? .27f : .21f, i == 0 ? .1f : .29f, 1); float ty = zy + zh / 2 + th * .45f; fit(hud, (i + 1) + ".", x + m * 1.6f, ty, w * .1f, .95f, WHITE, 0); fit(hud, z[0], x + m * 1.6f + w * .07f, ty, w * .4f, .95f, WHITE, 0); fit(hud, z[1] + " SIEGE", x + w * .74f, ty, w * .2f, .95f, GREEN, 2); fit(hud, z[2] + " SPIELE", x + w - m * 1.6f, ty, w * .2f, .8f, GRAY, 2); }
    }
    private static final String[][] SPIELE = {{"FANGIS", "Einer fängt, drei Minuten"}, {"WETTRENNEN", "Quer durch die Stadt zum Ziel"}, {"INSELRUNDE", "22 km um die ganze Karte, zum Start fahren"}, {"BILLARD", "Zu zweit am Tisch"}, {"DARTS", "Zu zweit, 301 abwärts"}, {"VIERERREIHE", "Zu zweit am Handy"}, {"MONOPOLY", "Läden kaufen, Freunde zahlen: Handy, KAUFEN"}, {"RÄUBER UND POLIZEI", "Zwei Teams, zwei Runden, mit Rangliste"}, {"AUFTRÄGE UND BERUFE", "Einfach starten, die anderen sehen MITMACHEN"}};
    private void spiele(Hud hud, Netz n, float x, float y, float w, float h, float m, float th, float bh) {
        float oben = y + h, lw = w * .52f - m * 1.5f, rh = th * 3.3f, gap = m * .3f;
        fit(hud, Netz.zusammen() ? "GERADE OFFEN BEI DEINEN FREUNDEN" : "DU BIST ALLEIN. TRITT ZUERST EINER STADT BEI.", x + m, oben - th * .2f, lw, .8f, GOLD, 0);
        float ty = oben - th * 1.7f; int k = 0;
        if (Netz.zusammen()) for (Truppe.Angebot a : n.truppe.angebote) {
            Mitspieler p = n.finde(a.wer);
            if (p == null || k > 4) continue;
            float ry = ty - (k + 1) * rh - k * gap;
            box(hud, x + m, ry, lw, rh, .17f, .21f, .29f, 1);
            fit(hud, a.name.toUpperCase(java.util.Locale.ROOT), x + m * 1.5f, ry + rh * .84f, lw * .62f, .85f, WHITE, 0); fit(hud, "VON " + p.name, x + m * 1.5f, ry + rh * .42f, lw * .6f, .7f, p.farbe, 0);
            btn(hud, x + m + lw * .68f, ry + rh * .15f, lw * .3f, rh * .7f, "MITMACHEN", .8f, .75f, .5f, .1f, MIT + a.wer); k++;
        }
        if (Netz.zusammen() && k == 0) fit(hud, "GERADE NICHTS. STARTE RECHTS SELBER ETWAS.", x + m, ty - th, lw, .75f, GRAY, 0);
        float rx = x + w * .52f + m * .5f, rw = w * .48f - m * 1.5f, r2 = Math.min(rh, (h - th * 2) / SPIELE.length - gap);
        fit(hud, "DAS KÖNNT IHR ZUSAMMEN SPIELEN", rx, oben - th * .2f, rw, .8f, GOLD, 0);
        for (int i = 0; i < SPIELE.length; i++) {
            float ry = oben - th * 1.7f - (i + 1) * r2 - i * gap;
            box(hud, rx, ry, rw, r2, .15f, .19f, .26f, 1);
            fit(hud, SPIELE[i][0], rx + m * .5f, ry + r2 * .88f, rw * .66f, .8f, WHITE, 0); fit(hud, SPIELE[i][1], rx + m * .5f, ry + r2 * .42f, rw * .66f, .62f, GRAY, 0);
            boolean geht = Netz.zusammen() || i == 2 || i == 6 || i == 8;
            btn(hud, rx + rw * .72f, ry + r2 * .12f, rw * .26f, r2 * .76f, i == 2 ? "ROUTE" : i == 6 || i == 8 ? "ÖFFNEN" : "STARTEN", .75f, geht ? .2f : .28f, geht ? .5f : .3f, geht ? .32f : .33f, SPIEL + i);
        }
    }

    /** Test: tritt der Stadt bei, deren Name den Text enthält. */
    public void debugRein(String text) { synchronized (liste) { for (Leitung.Stadt s : liste) { System.out.println("[SERVER] " + s.adresse + " " + s.name + " " + s.leute + "/" + s.plaetze + " " + s.version + " " + s.ping + " ms"); if (s.name.contains(text)) { rein(s.adresse); return; } } } }
    private void rein(String adresse) { Leitung l = Netz.leitung; if (start != null) start.los(adresse); else l.beitreten(adresse); }

    @Override protected void press(int id) {
        Netz n = Netz.inst; Leitung l = Netz.leitung;
        if (n == null || l == null) return;
        switch (id) {
            case WECHSELN -> { closePhone.run(); hinueber(); return; }
            case T0, T0 + 1, T0 + 2 -> { tab = id - T0; return; }
            case SUCHEN -> { if (!l.sucheLaeuft()) suchen(); return; }
            case VOR -> { seite++; if (seite * PRO >= liste.size()) seite = 0; return; }
            case OEFFNEN -> { if (start != null) start.los(AUF); else l.oeffnen(); return; }
            case VERLASSEN -> { var ss = ch.blockcity.economy.SaveSystem.get(world); if (ss != null) ss.saveNow(); n.mehr.trennen(); return; }
            case FREUNDE -> { if (start == null) ch.blockcity.activities.PhoneHud.openApp("FREUNDE"); return; }
            case NAME -> { Gdx.input.getTextInput(new Input.TextInputListener() {
                @Override public void input(String text) { Gdx.app.postRunnable(() -> n.nenne(text)); }
                @Override public void canceled() { }
            }, ch.blockcity.ui.Sprache.t("Wie heisst du?"), n.name, ch.blockcity.ui.Sprache.t("Höchstens 12 Zeichen")); return; }
            case DAZU -> { Gdx.input.getTextInput(new Input.TextInputListener() {
                @Override public void input(String text) {
                    String a = text.trim().replaceFirst("^[a-z]+://", "").replaceFirst("/.*$", "").replaceAll("[^A-Za-z0-9.:-]", "");
                    if (a.isEmpty()) return;
                    Gdx.app.postRunnable(() -> {
                        synchronized (liste) { boolean da = false; for (Leitung.Stadt s : liste) if (s.adresse.equals(a)) { s.gemerkt = true; da = true; } if (!da) { Leitung.Stadt s = new Leitung.Stadt(a); s.gemerkt = true; liste.add(0, s); } }
                        merken(); suchen();
                    });
                }
                @Override public void canceled() { }
            }, ch.blockcity.ui.Sprache.t("Adresse des Servers"), "", ch.blockcity.ui.Sprache.t("zum Beispiel 192.168.1.20:8080")); return; }
            default -> { }
        }
        if (id >= SPIEL) {
            int i = id - SPIEL;
            if (start != null) { say("STARTE ZUERST EINE WELT ODER TRITT EINER STADT BEI", 2.5f); return; }
            if (i == 6) { ch.blockcity.activities.PhoneHud.openApp("IMMOBILIEN"); return; }
            if (i == 8) { ch.blockcity.activities.PhoneHud.openApp("AUFTRÄGE"); return; }
            if (i == 2) { var o = new com.badlogic.gdx.math.Vector3(); ch.blockcity.minigames.Minigames.get(world).inselStart(o); var nv = ch.blockcity.nav.Navigator.get(world); nv.setWaypoint(o.x, o.z, "Grosse Inselrunde"); nv.refresh(world); closePhone.run(); return; }
            if (!Netz.zusammen()) { say("DAFÜR MUSS NOCH JEMAND DA SEIN", 2.5f); return; }
            closePhone.run();
            switch (i) { case 0 -> { if (n.faenger != 0) n.fangenStoppen(); else n.fangenStarten(); } case 1 -> n.rennenStarten(); case 7 -> { Raeuber r = Raeuber.get(world); if (r.laeuft) r.stoppen(); else r.starten(); } case 3 -> n.truppe.einladen("billard"); case 4 -> n.truppe.einladen("darts"); default -> n.truppe.einladen("vierer"); }
            return;
        }
        if (id >= MIT) { Truppe.Angebot a = n.truppe.von(id - MIT); if (closePhone != null) closePhone.run(); if (a != null) n.truppe.mitmachen(a); return; }
        Leitung.Stadt s; int i = id % 100;
        synchronized (liste) { if (i >= liste.size()) return; s = liste.get(i); }
        if (id >= WEG) { s.gemerkt = !s.gemerkt; if (!s.gemerkt && s.ping < 0) synchronized (liste) { liste.remove(s); } merken(); }
        else if (id >= REIN) rein(s.adresse);
    }
}
