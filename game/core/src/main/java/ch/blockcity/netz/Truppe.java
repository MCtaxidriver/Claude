package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.entity.Player;
import ch.blockcity.minigames.Minigames;
import ch.blockcity.missions.MarkerRenderer;
import ch.blockcity.missions.Mission;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.missions.TeamMission;
import ch.blockcity.nav.Navigator;
import ch.blockcity.render.RenderContext;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/**
 * Alles, was man zusammen macht. Startet jemand einen Auftrag, einen Beruf oder ein Spiel, bekommen die anderen ein Angebot
 * und steigen mit einem Tipp ein. Dazu gehören auch gemeinsame Routen und Markierungen auf der Karte.
 */
public final class Truppe implements GameSystem {
    /** Was ein Mitspieler gerade macht und wo ich einsteigen kann. art: M Auftrag, Z Zombies, R Rennen, D Spiel um Punkte, P Partie zu zweit. */
    public static final class Angebot { public int wer; public String art = "", kennung = "", name = "", mehr = ""; public float x, z, alter, zeigt; boolean abgelehnt; }
    public static final class Zeichen { public Mitspieler wer; public float x, z, zeit; }

    private final GameWorld w;
    private final Netz n;
    public final Array<Angebot> angebote = new Array<>();
    public final Array<Zeichen> zeichen = new Array<>();
    /** Bei wem ich mithelfe, 0 = bei niemandem. */
    public int chef;
    private String gesendet = "";
    private float angebotT, standT, routeT, duellT;

    Truppe(GameWorld w, Netz n) {
        this.w = w; this.n = n;
        w.systems.add(this);
        var p = ch.blockcity.netz.Netz.prefs();
        teilen = p != null && p.getBoolean("route", false);
    }

    private Minigames mg() { return Minigames.get(w); }
    private MissionSystem ms() { return MissionSystem.get(w); }

    // ---------------------------------------------------------------- Wer gehört dazu?

    /** Machen wir gerade beim Gleichen mit? */
    public boolean beiMir(Mitspieler m) { return m.chef == n.ich || chef != 0 && (m.nr == chef || m.chef == chef); }
    public int helfer() { int k = 0; for (Mitspieler m : n.leute) if (m.chef == n.ich) k++; return k; }
    public static int helferZahl() { return Netz.zusammen() ? Netz.inst.truppe.helfer() : 0; }

    /** Abstand des nächsten Helfers zu einem Punkt. Bei Sammelaufträgen und Berufen zählt, wer zuerst dort ist. */
    public static float helferDistanz(GameWorld w, float x, float z, float hoechstesTempo) {
        if (!Netz.zusammen()) return Float.MAX_VALUE;
        float bd = Float.MAX_VALUE;
        for (Mitspieler m : Netz.inst.leute) {
            if (m.chef != Netz.inst.ich || m.dead || !m.hier(w) || m.tempo() > hoechstesTempo) continue;
            bd = Math.min(bd, (float) Math.hypot(m.pos.x - x, m.pos.z - z));
        }
        return bd;
    }

    // ---------------------------------------------------------------- Angebote

    public Angebot von(int nr) { for (Angebot a : angebote) if (a.wer == nr) return a; return null; }
    /** Neustes Angebot, das ich noch nicht beantwortet habe. */
    public Angebot offen() {
        if (beschaeftigt()) return null;
        for (int i = angebote.size - 1; i >= 0; i--) { Angebot a = angebote.get(i); if (!a.abgelehnt && a.zeigt > 0) return a; }
        return null;
    }
    private boolean beschaeftigt() {
        MissionSystem m = ms(); Minigames g = mg();
        return w.player.dead || w.player.verreist || w.city.fremd != null || chef != 0 || m != null && m.active != null || g != null && g.isBusy() || partie != null;
    }
    public void ablehnen(Angebot a) { a.abgelehnt = true; }

    private String meinAngebot() {
        MissionSystem m = ms(); Minigames g = mg();
        if (m != null && m.active != null && !(m.active instanceof TeamMission)) return "M|" + m.active.id + "|" + rein(m.active.title);
        if (g != null && g.zombiesLaufen()) return "Z|zombies|Zombies";
        if (g != null && g.rennenWartet()) return "R|rennen|" + (g.inselrunde() ? "Grosse Inselrunde" : "Rennen") + "|" + g.rennenDaten();
        if (einladung != null) return "P|" + einladung + "|" + Minigames.spielName(einladung);
        if (duell == n.ich && g != null && g.spiel() != null) return "D|" + g.spiel() + "|" + Minigames.spielName(g.spiel());
        return "-";
    }
    static String rein(String s) { return s == null ? "" : s.replace('|', ' ').replace('\n', ' '); }

    public boolean mitmachen(Angebot a) {
        Mitspieler m = n.finde(a.wer);
        Minigames g = mg();
        a.zeigt = 0;
        if (m == null || g == null) return false;
        if (beschaeftigt()) { w.toast("Beende zuerst, was du gerade machst", 2.5f); return false; }
        switch (a.art) {
            case "M" -> { chef = a.wer; n.sende("MM|" + chef); ms().begin(new TeamMission(a.wer, m.name, a.name)); hinfahren(m); }
            case "Z" -> { chef = a.wer; n.sende("MM|" + chef); naheHin(m, 60); g.zombiesHelfen(a.wer); }
            case "R" -> { if (!g.rennenMit(a.mehr, m.pos.x, m.pos.z, n.ich)) return false; chef = a.wer; n.sende("MM|" + chef); }
            case "P" -> { n.sende("PJ|" + a.wer + "|" + a.kennung); partie(a.kennung, a.wer, false); }
            case "D" -> { duell = a.wer; duellNeu(); if (!g.mitspielen(a.kennung, a.x, a.z)) { duell = 0; w.toast("Das geht hier nicht", 2.5f); return false; } }
            default -> { return false; }
        }
        n.sende("OK|" + a.wer + "|" + rein(a.name));
        return true;
    }
    private void hinfahren(Mitspieler m) { if (m.hier(w) && m.pos.dst(w.player.pos) > 150 && w.player.vehicle == null) w.toast("Handy, FREUNDE, HIN bringt dich zu " + m.name, 5); }
    private void naheHin(Mitspieler m, float weit) { if (m.hier(w) && m.pos.dst(w.player.pos) > weit) { if (w.player.vehicle != null) w.player.exitVehicle(w); n.neben(m); } }

    /** Ich höre auf mitzuhelfen. */
    public void verlassen() { if (chef == 0) return; chef = 0; n.sende("MM|0"); }
    public void auftragWeg() { if (chef != 0) { chef = 0; n.sende("MM|0"); } }

    // ---------------------------------------------------------------- Aufträge

    /** Mein Auftrag ist fertig. Alle Helfer bekommen den gleichen Lohn wie ich. */
    public static void auftragFertig(Mission m, boolean gut) {
        if (m instanceof TeamMission || !Netz.zusammen() || Netz.inst.truppe.helfer() == 0) return;
        Netz.inst.sende("ME|" + (gut ? 1 : 0) + "|" + m.payout + "|" + rein(gut ? m.successText : m.failReason) + "|" + (m.isJob ? "" : m.id));
    }
    /** Nachricht eines laufenden Spiels an alle. */
    public void melde(String s) { n.sende(s); }
    /** Lohn zwischendurch, zum Beispiel pro Haltestelle. */
    public static void lohn(int betrag, String grund) { if (Netz.zusammen() && Netz.inst.truppe.helfer() > 0) Netz.inst.sende("MG|" + betrag + "|" + rein(grund)); }

    private void auftragMelden() {
        MissionSystem s = ms();
        Mission m = s == null ? null : s.active;
        if (m == null || m instanceof TeamMission || helfer() == 0) return;
        StringBuilder b = new StringBuilder("M|").append(m.id).append('|').append(rein(m.title)).append('|').append(rein(m.objective)).append('|').append(m.info == null ? "" : rein(m.info)).append('|')
                .append(Math.round(m.timer * 10) / 10f).append('|').append(Math.round(m.progress * 100) / 100f).append('|').append(m.hasTarget ? 1 : 0).append('|').append(Math.round(m.target.x * 10) / 10f).append('|').append(Math.round(m.target.z * 10) / 10f).append('|').append(Math.round(m.targetRadius * 10) / 10f).append('|');
        for (int i = 0; i < Math.min(12, m.extra.size); i++) b.append(i > 0 ? ";" : "").append(Math.round(m.extra.get(i).x)).append(',').append(Math.round(m.extra.get(i).z));
        n.sende(b.toString());
    }

    // ---------------------------------------------------------------- Spiele um Punkte

    /** Leiter des laufenden Vergleichs, 0 = ich spiele für mich. */
    public int duell;
    private boolean gemeldet, ausgewertet;
    private int meinWert; private String meinText = "";
    private float seitFertig;
    private void duellNeu() { gemeldet = ausgewertet = false; meinWert = 0; meinText = ""; seitFertig = 0; }
    /** Ein Spiel mit Punkten beginnt. Sind andere da, können sie mitmachen und wir vergleichen am Schluss. */
    public static void spielBeginnt() {
        if (!Netz.zusammen()) return;
        Truppe t = Netz.inst.truppe;
        if (t.duell == 0 || t.ausgewertet) { if (t.duell == 0) t.duell = Netz.inst.ich; t.duellNeu(); }
    }
    public String duellText() { return meinText; }
    public int duellWert() { return meinWert; }
    public boolean duellFertig() { return gemeldet; }

    private void duellUpdate(float dt) {
        Minigames g = mg();
        String s = g == null ? null : g.spiel();
        if (duell == 0) return;
        if (s == null && !gemeldet) { duell = 0; n.sende("DS|0||0||0"); return; } // abgebrochen
        if (!gemeldet) { meinWert = g.spielWert(); meinText = g.spielText(); if (g.spielEnde()) gemeldet = true; }
        duellT -= dt;
        if (duellT <= 0) { duellT = .6f; n.sende("DS|" + duell + "|" + (s == null ? "" : s) + "|" + meinWert + "|" + rein(meinText) + "|" + (gemeldet ? 1 : 0)); }
        if (!gemeldet || ausgewertet) { if (ausgewertet && s == null) { duell = 0; n.sende("DS|0||0||0"); } return; }
        seitFertig += dt;
        int zahl = 1, platz = 1; boolean alle = true;
        Mitspieler erster = null;
        for (Mitspieler m : n.leute) {
            if (m.duell != duell) continue;
            zahl++; alle &= m.duellFertig;
            if (m.duellWert > meinWert) platz++;
            if (erster == null || m.duellWert > erster.duellWert) erster = m;
        }
        if (zahl == 1) { if (s == null) { duell = 0; n.sende("DS|0||0||0"); } return; }
        if (!alle && seitFertig < 90) return;
        ausgewertet = true;
        if (platz == 1) { w.addMoney(300, null); w.toast("Du gewinnst mit " + meinText + "! +300 CHF", 5, Netz.GRUEN); ch.blockcity.audio.AudioSystem.play("mission", .8f, 1); }
        else if (erster != null) w.toast(erster.name + " gewinnt mit " + erster.duellText + ". Du bist " + platz + ".", 5, erster.farbe);
    }

    // ---------------------------------------------------------------- Partie zu zweit

    /** Laufende Partie gegen einen Mitspieler: billard, darts oder vierer. */
    public String partie;
    public int gegner;
    public boolean ichBeginne;
    private String einladung; private float einladungT;
    private final Array<String[]> zuege = new Array<>();
    public void einladen(String kennung) { if (beschaeftigt()) { w.toast("Beende zuerst, was du gerade machst", 2.5f); return; } einladung = kennung; einladungT = 40; angebotT = 0; w.toast("Einladung verschickt: " + Minigames.spielName(kennung), 3); }
    private void partie(String kennung, int wer, boolean beginne) {
        einladung = null; zuege.clear(); partie = kennung; gegner = wer; ichBeginne = beginne;
        w.toast(Minigames.spielName(kennung) + " gegen " + gegnerName(), 3);
        if (kennung.equals("vierer")) ch.blockcity.activities.PhoneHud.spieleVierer(); else if (!mg().partieStarten(kennung)) partieEnde(true);
    }
    public String gegnerName() { Mitspieler m = n.finde(gegner); return m == null ? "GEGNER" : m.name; }
    public static boolean gegen(String kennung) { return Netz.inst != null && kennung.equals(Netz.inst.truppe.partie); }
    public void zug(String text) { if (partie != null) n.sende("PZ|" + gegner + "|" + text); }
    /** Nächster Zug des Gegners oder null. */
    public String[] zug() { return zuege.size == 0 ? null : zuege.removeIndex(0); }
    public void partieEnde(boolean melden) { if (partie == null) return; if (melden) n.sende("PZ|" + gegner + "|X"); partie = null; zuege.clear(); }

    // ---------------------------------------------------------------- Karte zu zweit

    /** Meine Route gilt für alle, die ebenfalls teilen. Im gleichen Auto teilen wir immer. */
    public boolean teilen;
    public void teilen(boolean ja) { teilen = ja; routeT = 0; alteRoute = ""; var p = Netz.prefs(); if (p != null) { p.putBoolean("route", ja); p.flush(); } }
    private String alteRoute = "";
    private float alterAb;
    /** Wem ich nachfahre, 0 = niemandem. */
    private int verfolgt; private float folgeT;
    public void folgen(Mitspieler m) { verfolgt = m.nr; folgeT = 0; }

    private boolean gleichesAuto(Mitspieler m) { return m.beifahrerVon == n.ich && w.player.vehicle != null || w.player.vehicle instanceof Geist g && (g.wer == m || m.beifahrerVon == g.wer.nr); }

    private void route(float dt) {
        Navigator g = Navigator.get(w);
        if (g == null) return;
        if (verfolgt != 0 && (folgeT -= dt) <= 0) {
            folgeT = 1;
            Mitspieler m = n.finde(verfolgt);
            String name = m == null ? "" : "Zu " + m.name;
            if (m == null || !m.hier(w) || folgtSchon && !(g.hasWp && g.wpName.equals(name))) { verfolgt = 0; folgtSchon = false; }
            else if (m.pos.dst(w.player.pos) > Navigator.ARRIVE + 2) { if (!folgtSchon || Math.hypot(g.wpX - m.pos.x, g.wpZ - m.pos.z) > 12) g.setWaypoint(m.pos.x, m.pos.z, name); folgtSchon = true; }
            else { g.clearWaypoint(); verfolgt = 0; folgtSchon = false; w.toast("Du bist bei " + m.name, 2.5f, m.farbe); }
        }
        routeT -= dt;
        if (routeT > 0) return;
        routeT = .3f; alterAb += .3f;
        boolean meins = g.hasWp && !g.wpName.startsWith("Checkpoint") && !g.wpName.startsWith("Pizza");
        String s = (meins ? "1|" + Math.round(g.wpX) + "|" + Math.round(g.wpZ) + "|" + rein(g.wpName) : g.vonHand ? "2|0|0|" : "0|0|0|") + "|" + (teilen ? 1 : 0);
        if (s.equals(alteRoute) && alterAb < 4) return;
        alteRoute = s; alterAb = 0;
        n.sende("WP|" + s);
    }
    private boolean folgtSchon;

    private void routeVon(Mitspieler m, String[] p) {
        boolean hat = p[2].equals("1");
        float x = Netz.f(p[3]), z = Netz.f(p[4]);
        boolean neu = hat && (!m.hatZiel || Math.abs(m.zielX - x) > 1 || Math.abs(m.zielZ - z) > 1);
        float altX = m.zielX, altZ = m.zielZ; boolean hatte = m.hatZiel;
        m.hatZiel = hat; m.zielX = x; m.zielZ = z; m.zielName = p[5]; m.teilt = p[6].equals("1");
        Navigator g = Navigator.get(w);
        if (g == null || !(gleichesAuto(m) || teilen && m.teilt) || mg() != null && mg().isBusy()) return;
        if (neu && !(g.hasWp && Math.abs(g.wpX - x) < 2 && Math.abs(g.wpZ - z) < 2)) { g.setWaypoint(x, z, m.zielName); g.refresh(w); w.toast(m.name + " führt euch zu: " + m.zielName, 3, m.farbe); alteRoute = ""; }
        else if (p[2].equals("2") && hatte && g.hasWp && Math.abs(g.wpX - altX) < 2 && Math.abs(g.wpZ - altZ) < 2) { g.clearWaypoint(); g.refresh(w); }
    }

    /** Markierung auf der Karte, die alle sehen. */
    public void zeigen(float x, float z) {
        n.sende("PI|" + Math.round(x) + "|" + Math.round(z));
        neuesZeichen(null, x, z);
    }
    private void neuesZeichen(Mitspieler m, float x, float z) {
        for (int i = zeichen.size - 1; i >= 0; i--) if (zeichen.get(i).wer == m) zeichen.removeIndex(i);
        Zeichen q = new Zeichen(); q.wer = m; q.x = x; q.z = z; q.zeit = 20; zeichen.add(q);
        ch.blockcity.audio.AudioSystem.play("ding", .7f, 1.4f);
    }

    // ---------------------------------------------------------------- Ablauf

    void update(float dt) {
        for (int i = angebote.size - 1; i >= 0; i--) { Angebot a = angebote.get(i); a.alter += dt; if (!w.paused && !ch.blockcity.ui.Tutorial.sichtbar) a.zeigt -= dt; if (a.alter > 7) angebote.removeIndex(i); }
        for (int i = zeichen.size - 1; i >= 0; i--) if ((zeichen.get(i).zeit -= dt) <= 0) zeichen.removeIndex(i);
        if (einladung != null && (einladungT -= dt) <= 0) einladung = null;
        if (n.leute.size == 0) { duell = 0; return; }
        angebotT -= dt;
        if (angebotT <= 0) {
            angebotT = .5f; alterAngebot += .5f;
            String s = meinAngebot();
            if (!s.equals(gesendet) || !s.equals("-") && alterAngebot >= 2) { gesendet = s; alterAngebot = 0; n.sende("AN|" + Math.round(w.player.pos.x) + "|" + Math.round(w.player.pos.z) + "|" + s); }
        }
        standT -= dt;
        if (standT <= 0) { standT = .4f; auftragMelden(); }
        route(dt);
        duellUpdate(dt);
        // Wer beim Chef im Auto sitzt, ist ohne Nachfrage dabei
        if (w.player.vehicle instanceof Geist g && chef == 0) { Angebot a = von(g.wer.nr); if (a != null && a.art.equals("M") && !a.abgelehnt && !beschaeftigt()) mitmachen(a); }
        if (chef != 0 && n.finde(chef) == null) chef = 0;
    }
    private float alterAngebot;

    void lies(Mitspieler m, String[] p) {
        switch (p[1]) {
            case "AN" -> {
                Angebot a = von(m.nr);
                if (p[4].equals("-")) { if (a != null) angebote.removeValue(a, true); return; }
                boolean neu = a == null || !a.art.equals(p[4]) || !a.kennung.equals(p[5]);
                if (neu) { if (a != null) angebote.removeValue(a, true); a = new Angebot(); a.wer = m.nr; angebote.add(a); }
                a.x = Netz.f(p[2]); a.z = Netz.f(p[3]); a.art = p[4]; a.kennung = p[5]; a.name = p[6]; a.mehr = p.length > 7 ? p[7] : ""; a.alter = 0;
                if (neu && !beschaeftigt()) { a.zeigt = a.art.equals("R") ? 14 : 22; ch.blockcity.audio.AudioSystem.play("nachricht", .8f, 1); }
            }
            case "OK" -> { if (Umfeld.zahl(p, 2) == n.ich) w.toast(m.name + " macht mit: " + p[3], 3.5f, m.farbe); }
            case "MM" -> { int alt = m.chef; m.chef = Umfeld.zahl(p, 2); if (alt == n.ich && m.chef == 0) w.toast(m.name + " ist ausgestiegen", 2.5f, m.farbe); standT = 0; }
            case "M" -> { if (chef == m.nr && ms().active instanceof TeamMission t && t.chef == m.nr) t.stand(p); }
            case "ME" -> {
                if (chef != m.nr || !(ms().active instanceof TeamMission t) || t.chef != m.nr) return;
                chef = 0; n.sende("MM|0");
                boolean gut = p[2].equals("1");
                t.ende(gut, MathUtils.clamp(Umfeld.zahl(p, 3), 0, 500000), p[4]);
                // Steht dieselbe Mission bei mir als Nächste an, zählt sie auch für meine Geschichte
                ch.blockcity.story.StorySystem s = ch.blockcity.story.StorySystem.get(w);
                if (gut && !p[5].isEmpty() && s != null && s.naechste() != null && s.naechste().id.equals(p[5])) { ms().completed.add(p[5]); w.toast("Diese Mission zählt auch für deine Geschichte", 4, Netz.GRUEN); }
            }
            case "MG" -> { if (chef == m.nr) w.addMoney(MathUtils.clamp(Umfeld.zahl(p, 2), 0, 20000), p[3]); }
            case "DS" -> {
                m.duell = Umfeld.zahl(p, 2);
                if (m.duell != 0) { m.duellWert = Umfeld.zahl(p, 4); m.duellText = p[5]; m.duellFertig = p[6].equals("1"); } else m.duellFertig = false;
            }
            case "PJ" -> { if (Umfeld.zahl(p, 2) == n.ich) { if (p[3].equals(einladung)) partie(p[3], m.nr, true); else n.sende("PZ|" + m.nr + "|X"); } }
            case "PZ" -> {
                if (Umfeld.zahl(p, 2) != n.ich || partie == null || gegner != m.nr) return;
                if (p[3].equals("X")) { w.toast(m.name + " hat aufgehört", 3, m.farbe); partieEnde(false); return; }
                String[] z = new String[p.length - 3]; System.arraycopy(p, 3, z, 0, z.length); zuege.add(z);
            }
            case "WP" -> routeVon(m, p);
            case "PI" -> { neuesZeichen(m, Netz.f(p[2]), Netz.f(p[3])); w.toast(m.name + " zeigt dir etwas auf der Karte", 3, m.farbe); }
            case "ZW", "ZP", "ZE", "RF", "RE" -> { Minigames g = mg(); if (g != null) g.post(m, p); }
            default -> { }
        }
    }

    void weg(Mitspieler m) {
        for (int i = angebote.size - 1; i >= 0; i--) if (angebote.get(i).wer == m.nr) angebote.removeIndex(i);
        for (int i = zeichen.size - 1; i >= 0; i--) if (zeichen.get(i).wer == m) zeichen.removeIndex(i);
        if (chef == m.nr) { chef = 0; Minigames g = mg(); if (g != null) g.chefWeg(); if (ms() != null && ms().active instanceof TeamMission t) t.ende(false, 0, m.name + " ist gegangen."); }
        if (partie != null && gegner == m.nr) partieEnde(false);
    }
    void allein() {
        while (n.leute.size == 0 && angebote.size > 0) angebote.pop();
        zeichen.clear(); chef = duell = 0; einladung = null; partieEnde(false);
        if (ms() != null && ms().active instanceof TeamMission t) t.ende(false, 0, "Du spielst wieder allein.");
    }

    // ---------------------------------------------------------------- Bild

    @Override public void update(GameWorld world, float dt) { }
    private static final Color ICH = new Color(1, 1, 1, .8f), c = new Color();

    @Override public void render3d(GameWorld world, RenderContext ctx) {
        if (!n.dabei()) return;
        MarkerRenderer mr = MarkerRenderer.get();
        for (Zeichen q : zeichen) {
            Color f = q.wer == null ? ICH : q.wer.farbe;
            float y = w.groundHeight(q.x, q.z, 0), k = .5f + .5f * MathUtils.sin(w.time * 5);
            mr.pillar(ctx, q.x, y, q.z, 1.5f + k * .5f, 110, c.set(f.r, f.g, f.b, .8f));
            mr.groundRing(ctx, q.x, y + .1f, q.z, 3 + 3 * k, c);
        }
        for (Mitspieler m : n.leute) {
            if (!m.hatZiel || !m.welt.isEmpty()) continue;
            float dx = m.zielX - w.player.pos.x, dz = m.zielZ - w.player.pos.z;
            if (dx * dx + dz * dz < 400 * 400) mr.pillar(ctx, m.zielX, w.groundHeight(m.zielX, m.zielZ, 0), m.zielZ, .7f, 60, c.set(m.farbe.r, m.farbe.g, m.farbe.b, .6f));
        }
    }
}
