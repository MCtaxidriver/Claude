package ch.blockcity.story;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.entity.Character;
import ch.blockcity.missions.Mission;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;

/** Die Geschichte: Missionen in Kapiteln, Gespräche, Entscheidungen und Zwischenstände. Gestartet wird in der App STORY. */
public final class StorySystem implements GameSystem {
    public static final String PREFS = "blockcity-story";
    public static final String[] KAPITEL = {"Ankommen", "Das Museum", "Luca", "Die Bank", "Verrat"};

    static final class Satz { Person wer; String text; float dauer; }

    public final GameWorld welt;
    public final Array<StoryMission> missionen = new Array<>();
    /** Der Fall Nullkommasieben als Baum, siehe {@link Agentenfall}. */
    public final Array<StoryMission> agenten = new Array<>();
    /** Einsätze auf Schiene, Wasser und in der Luft, siehe {@link Einsaetze}. */
    public final Array<StoryMission> einsaetze = new Array<>();
    /** Die ersten zwei Minuten einer neuen Welt, siehe {@link Einstieg}. Zählt nicht zu den Kapiteln. */
    public final StoryMission einstieg = Einstieg.mission();
    public boolean imBaum(StoryMission m) { return agenten.contains(m, true) || einsaetze.contains(m, true); }
    final Array<Satz> saetze = new Array<>();
    float satzZeit;
    /** Laufendes Knackspiel oder null. */
    Knacken knacken;
    /** Blitz nach einem Foto, 1..0. */
    float blitz;
    private Orte orte;
    private StoryMission lief, verloren;
    private float frageIn = -1, hinweis = 25;
    private int fertigVorher = -1;

    public static StorySystem get(GameWorld w) { return w.system(StorySystem.class); }

    public StorySystem(GameWorld w) {
        welt = w;
        Kapitel.alle(missionen);
        Agentenfall.alle(agenten); Einsaetze.alle(einsaetze); Tyrannen.alle(einsaetze); Coup.alle(einsaetze);
        for (StoryMission m : missionen) m.sys = this; einstieg.sys = this;
        for (StoryMission m : agenten) m.sys = this; for (StoryMission m : einsaetze) m.sys = this;
    }

    Orte orte() { if (orte == null) orte = new Orte(welt); return orte; }

    // ---------- Fortschritt ----------
    public boolean fertig(StoryMission m) { return ms().isCompleted(m.id); }
    public int anzahlFertig() { int n = 0; for (StoryMission m : missionen) if (fertig(m)) n++; return n; }
    /** Nächste offene Mission oder null, wenn die Geschichte zu Ende ist. */
    public StoryMission naechste() { for (StoryMission m : missionen) if (!fertig(m)) return m; return null; }
    public StoryMission agent(String id) { for (StoryMission m : agenten) if (m.id.equals(id)) return m; for (StoryMission m : einsaetze) if (m.id.equals(id)) return m; return null; }
    public boolean agentFertig(String id) { return ms().isCompleted(id); }
    public boolean agentOffen(StoryMission m) { for (String v : m.vor) if (!agentFertig(v)) return false; return true; }
    public boolean offen(StoryMission m) { return fertig(m) || m == naechste(); }
    public StoryMission laeuft() { return ms().active instanceof StoryMission m ? m : null; }
    private MissionSystem ms() { return MissionSystem.get(welt); }

    private static Preferences prefs() {
        try { return Gdx.app == null ? null : Gdx.app.getPreferences(Worlds.prefs(PREFS)); } catch (RuntimeException e) { return null; }
    }
    /** Entscheidung aus einer früheren Mission. */
    public String wahl(String was) { Preferences p = prefs(); return p == null ? "" : p.getString("wahl-" + was, ""); }
    void wahl(String was, String wert) { Preferences p = prefs(); if (p != null) { p.putString("wahl-" + was, wert); p.flush(); } }

    /** Zwischenstand dieser Mission, 0 heisst von vorne. */
    public int stand(StoryMission m) { Preferences p = prefs(); return p != null && m.id.equals(p.getString("mission", "")) ? p.getInteger("schritt", 0) : 0; }

    void neueMission(StoryMission m) { schreibe(m, 0); }
    void zwischenstand(StoryMission m, int schritt) {
        if (schritt == stand(m)) return;
        schreibe(m, schritt);
        welt.toast("Zwischenstand gespeichert", 1.8f, new Color(0.6f, 0.9f, 1f, 1));
    }
    private void schreibe(StoryMission m, int schritt) {
        Preferences p = prefs();
        if (p == null) return;
        StringBuilder sb = new StringBuilder();
        for (Figur f : m.figuren) if (f.folgt) sb.append(sb.length() > 0 ? "," : "").append(f.wer.name());
        p.putString("mission", m.id); p.putInteger("schritt", schritt); p.putString("truppe", sb.toString());
        p.flush();
    }
    void ladeTruppe(StoryMission m) {
        Preferences p = prefs();
        if (p == null) return;
        for (String s : p.getString("truppe", "").split(",")) if (!s.isEmpty()) m.mit(Person.valueOf(s));
    }

    // ---------- Starten ----------
    public void starte(StoryMission m, boolean vonVorne) {
        m.ab = vonVorne ? 0 : stand(m);
        frageIn = -1;
        boolean nochmal = fertig(m);
        ms().begin(m);
        if (nochmal) m.payout = m.reward / 4; // beim Wiederholen gibt es nur noch ein Trinkgeld
        lief = m;
    }

    private float probeLog, ende;
    private static final int AB = zahl("BLOCKCITY_AB"), HALT = zahl("BLOCKCITY_HALT"), TOD = zahl("BLOCKCITY_TOD");
    private boolean gestorben;
    private static int zahl(String s) { String e = System.getenv(s); return e == null ? 0 : Integer.parseInt(e); }
    /** Nur für Tests: spielt die laufende Mission über die echten Bedingungen durch. */
    public void probe(ch.blockcity.input.Controls c, float dt, String id) {
        if (laeuft() == null && lief == null && probeLog == 0) for (StoryMission m : id.equals(Einstieg.ID) ? Array.with(einstieg) : id.startsWith("a_") ? agenten : id.startsWith("e_") ? einsaetze : missionen) if (m.id.equals(id)) {
            System.out.println("[STORY] Start " + id); starte(m, true); if (AB > 0) m.springe(AB); probeLog = welt.time + 0.01f; return;
        }
        StoryMission m = laeuft();
        // Test für Misserfolg: beim Schritt BLOCKCITY_TOD sterben und danach den Zwischenstand wählen
        if (TOD > 0 && !gestorben && m != null && m.schrittNr() == TOD) { gestorben = true; welt.player.damage(99999, null); System.out.println("[STORY] gestorben bei " + TOD + ", Zwischenstand " + stand(m)); }
        if (m == null && gestorben && !ms().isCompleted(id)) {
            if (MenuUi.isOpen() && welt.player.health > 0) { System.out.println("[STORY] Menü: " + MenuUi.current().text + " / " + MenuUi.current().items.first().label); MenuUi.current().select(0); if (laeuft() != null) System.out.println("[STORY] weiter bei " + laeuft().schrittNr() + " mit " + laeuft().figuren.size + " Leuten"); }
            return;
        }
        if (m == null) { if (probeLog > 0) { System.out.println("[STORY] Ende " + id + " fertig=" + ms().isCompleted(id) + " Geld=" + welt.money + " Grund=" + ms().bannerText); probeLog = -1; ende = welt.time; } if (probeLog < 0 && welt.time > ende + 12 && System.getenv("BLOCKCITY_ENDE") != null) Gdx.app.exit(); return; }
        Schritt x = m.schritt();
        if (x.t == 0 || welt.time > probeLog + 5) { probeLog = welt.time; System.out.println("[STORY] " + id + " " + m.schrittNr() + "/" + m.anzahl() + " " + x.getClass().getSimpleName() + " t=" + (int) x.t + " '" + m.objective + "' Sterne=" + welt.wantedLevel + " Truppe=" + m.figuren.size); }
        if (HALT > 0 && (m.schrittNr() > HALT || m.schrittNr() == HALT && x.t > 2.2f)) return; // Standbild: ab hier läuft nichts mehr von selbst
        x.probe(c, dt);
    }

    // ---------- Gespräche ----------
    void sage(Object... a) {
        for (int i = 0; i + 1 < a.length; i += 2) {
            Satz s = new Satz();
            s.wer = (Person) a[i]; s.text = (String) a[i + 1]; s.dauer = 1.5f + s.text.length() / 17f;
            saetze.add(s);
        }
    }
    /** Steht unten gerade eine Sprechblase? */
    public boolean redet() { return saetze.size > 0; }
    void weiter() { if (saetze.size > 0) { saetze.removeIndex(0); satzZeit = 0; } }
    void stoppe() { saetze.clear(); satzZeit = 0; knacken = null; }

    // ---------- Ablauf ----------
    @Override public void update(GameWorld w, float dt) {
        blitz = Math.max(0, blitz - dt * 2.2f);
        for (int i = 0; i < w.npcs.size; i++) { Character c = w.npcs.get(i); if (c instanceof Figur f) f.update(w, dt); }
        if (saetze.size > 0 && (satzZeit += dt) > saetze.first().dauer) weiter();
        if (knacken != null) knacken.update(w, dt);

        Mission a = ms().active;
        if (lief != null && a != lief) {
            if (lief.state == Mission.State.FAILED && a == null) { verloren = lief; frageIn = 2.5f; }
            else if (lief.state == Mission.State.SUCCESS) erledigt(lief);
            lief = null;
        }
        if (a != null) frageIn = -1; // schon etwas Neues angefangen
        if (frageIn > 0) { if (w.player.dead) frageIn = 2.5f; else if ((frageIn -= dt) <= 0) nochmal(); }

        int n = fertigVorher < 0 ? fertigVorher = anzahlFertig() : fertigVorher;
        if (n == 0 && a == null && hinweis > 0 && (hinweis -= dt) <= 0) { ch.blockcity.audio.AudioSystem.play(w, "nachricht", 0.8f); w.toast("Nadia hat dir geschrieben. Handy, MISSIONEN", 5f, Person.NADIA.farbe); }
    }

    private void erledigt(StoryMission m) {
        fertigVorher = anzahlFertig();
        neueMission(m); if (m == einstieg) { hinweis = 6; return; }
        if (einsaetze.contains(m, true)) { ch.blockcity.audio.AudioSystem.play(welt, "nachricht", .6f); for (StoryMission q : einsaetze) if (!fertig(q) && agentOffen(q)) { welt.toast("Neuer Einsatz im Handy unter MISSIONEN: " + q.title, 5f, q.von.farbe); return; } welt.toast("Alle Einsätze geschafft. Alles fährt, schwimmt und fliegt.", 6f, new Color(1f, .85f, .2f, 1)); return; }
        if (agenten.contains(m, true)) { ch.blockcity.audio.AudioSystem.play(welt, "nachricht", .6f); for (StoryMission q : agenten) if (!fertig(q) && agentOffen(q)) { welt.toast("Neue Akte im Handy unter MISSIONEN: " + q.title, 5f, q.von.farbe); return; } welt.toast("Alle Akten geschlossen. Das Amt bestellt dir einen Kuchen.", 6f, new Color(1f, .85f, .2f, 1)); return; }
        StoryMission n = naechste();
        if (n == null) welt.toast("Du hast die Geschichte durchgespielt!", 6f, new Color(1f, 0.85f, 0.2f, 1));
        else ch.blockcity.audio.AudioSystem.play(welt, "nachricht", 0.6f);
        if (n != null) welt.toast("Weiter geht es im Handy unter MISSIONEN: " + n.title, 5f, n.von.farbe);
    }

    private void nochmal() {
        frageIn = -1;
        StoryMission m = verloren;
        verloren = null;
        if (m == null || MenuUi.isOpen() || ms().active != null) return;
        int s = stand(m);
        MenuPanel p = new MenuPanel(m.title);
        p.text = "Gescheitert: " + m.failReason;
        if (s > 0) p.add("Weiter ab Zwischenstand", null, q -> { MenuUi.close(); starte(m, false); }).highlight = true;
        p.add("Von vorne", null, q -> { MenuUi.close(); starte(m, true); });
        p.add("Später", "Handy, MISSIONEN", q -> MenuUi.close());
        MenuUi.open(p);
    }
}
