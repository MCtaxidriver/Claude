package ch.blockcity.politik;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.economy.Markt;
import ch.blockcity.firma.Firma;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** Politik in Block City: Abstimmungen, Spenden, Wahlen und Ämter. Alles, was hier durchkommt, bewegt den Markt und damit auch die Firmen. Parteien gibt es keine, nur Meinungen. */
public final class Politik implements GameSystem {
    public static final String PREFS = "blockcity-politik";
    private static final Color GOLD = new Color(1f, .85f, .25f, 1), ROT = new Color(1f, .5f, .4f, 1), BLAU = new Color(.5f, .8f, 1f, 1), GRUEN = new Color(.5f, 1, .6f, 1);
    public interface Wirkung { void tu(GameWorld w, Markt m); }
    public static final class Vorlage {
        public final String titel, text, folge; final float chance; final Wirkung ja, nein;
        Vorlage(String titel, String text, String folge, float chance, Wirkung ja, Wirkung nein) { this.titel = titel; this.text = text; this.folge = folge; this.chance = chance; this.ja = ja; this.nein = nein; }
    }
    private static void foerdern(Markt m, int s, float um) { m.foerderung[s] = MathUtils.clamp(m.foerderung[s] + um, 0, .3f); }
    private static void steuer(Markt m, float um) { m.steuer = MathUtils.clamp(m.steuer + um, .05f, .4f); }
    public static final Vorlage[] VORLAGEN = {
            new Vorlage("GRATIS FONDUE AM FREITAG", "Der Staat bezahlt jeden Freitag das Caquelon. Brot bringt man selber mit.", "Käse +, Steuern leicht +", .55f, (w, m) -> { m.ereignis("JA ZU GRATIS FONDUE", Markt.ESSEN, .7f); steuer(m, .005f); }, (w, m) -> m.ereignis("NEIN ZU GRATIS FONDUE", Markt.ESSEN, -.2f)),
            new Vorlage("FIRMENSTEUER RUNTER", "Firmen sollen weniger abliefern. Die einen sagen: endlich. Die anderen sagen: schon wieder.", "Gewinnsteuer -3 Punkte, Teuerung +", .45f, (w, m) -> { steuer(m, -.03f); m.teuerung += .4f; m.melden("FIRMENSTEUER SINKT"); }, (w, m) -> m.melden("FIRMENSTEUER BLEIBT")),
            new Vorlage("FIRMENSTEUER RAUF", "Mehr Geld für Schulen und Spitäler. Die einen sagen: endlich. Die anderen sagen: schon wieder.", "Gewinnsteuer +3 Punkte, Bau +", .45f, (w, m) -> { steuer(m, .03f); m.ereignis("FIRMENSTEUER STEIGT, SCHULEN WERDEN GEBAUT", Markt.BAU, .5f); }, (w, m) -> m.melden("FIRMENSTEUER BLEIBT")),
            new Vorlage("SONNENDACH FÜR ALLE", "Auf jedes Dach kommen Solarzellen, auch auf Hundehütten.", "Förderung Energie +12 %", .52f, (w, m) -> { foerdern(m, Markt.ENERGIE, .12f); m.ereignis("JA ZUM SONNENDACH", Markt.ENERGIE, .4f); }, (w, m) -> m.ereignis("NEIN ZUM SONNENDACH", Markt.ENERGIE, -.2f)),
            new Vorlage("NEUE FLIEGER FÜR DIE ARMEE", "Die alten sind so alt, dass sie im Museum parkieren. Leider sind die neuen etwas teurer.", "Rüstung ++, Steuern +", .5f, (w, m) -> { foerdern(m, Markt.RUESTUNG, .1f); m.ereignis("JA ZU NEUEN FLIEGERN", Markt.RUESTUNG, .8f); steuer(m, .01f); }, (w, m) -> m.ereignis("NEIN ZU NEUEN FLIEGERN", Markt.RUESTUNG, -.4f)),
            new Vorlage("PANZER ZU PFLUGSCHAREN", "Die Armee gibt die Hälfte ihrer Panzer an die Bauern ab. Mit Anleitung.", "Rüstung --, Käse +", .4f, (w, m) -> { m.ereignis("PANZER WERDEN ZU PFLÜGEN", Markt.RUESTUNG, -.6f); m.ereignis("BAUERN HABEN NEUE PFLÜGE", Markt.ESSEN, .3f); }, (w, m) -> m.melden("PANZER BLEIBEN PANZER")),
            new Vorlage("TUNNEL FÜR ALLES", "Wo ein Berg ist, soll ein Tunnel hin. Wo keiner ist, auch.", "Bau ++, Steuern +", .5f, (w, m) -> { foerdern(m, Markt.BAU, .08f); m.ereignis("JA ZUM TUNNEL FÜR ALLES", Markt.BAU, .8f); steuer(m, .01f); }, (w, m) -> m.ereignis("NEIN ZUM TUNNEL", Markt.BAU, -.3f)),
            new Vorlage("AUTOFREIER SONNTAG", "Am Sonntag gehört die Strasse den Rollschuhen.", "Autos -, Energie -, alle etwas gesünder", .48f, (w, m) -> { m.ereignis("JA ZUM AUTOFREIEN SONNTAG", Markt.AUTOS, -.4f); m.rohstoff *= .94f; }, (w, m) -> m.ereignis("SONNTAG BLEIBT LAUT", Markt.AUTOS, .2f)),
            new Vorlage("CHIPFABRIK AM SEE", "Eine Fabrik mit Seesicht. Die Chips sind nicht zum Essen, das wurde mehrmals gefragt.", "Förderung Halbleiter +12 %", .5f, (w, m) -> { foerdern(m, Markt.CHIPS, .12f); m.ereignis("JA ZUR CHIPFABRIK", Markt.CHIPS, .5f); }, (w, m) -> m.ereignis("NEIN ZUR CHIPFABRIK", Markt.CHIPS, -.25f)),
            new Vorlage("BILLIGERE HUSTENTABLETTEN", "Der Preis für Medikamente wird halbiert. Der Geschmack bleibt leider.", "Pharma --, Teuerung -", .55f, (w, m) -> { m.ereignis("HUSTENTABLETTEN WERDEN BILLIGER", Markt.PHARMA, -.6f); m.teuerung -= .5f; }, (w, m) -> m.ereignis("HUSTEN BLEIBT TEUER", Markt.PHARMA, .3f)),
            new Vorlage("SCHULREISE AUF DEN MOND", "Jede Klasse fliegt einmal hinauf. Lunchpaket nicht vergessen.", "Förderung Raumfahrt +10 %", .42f, (w, m) -> { foerdern(m, Markt.RAUMFAHRT, .1f); m.ereignis("SCHULREISE GEHT ZUM MOND", Markt.RAUMFAHRT, .7f); }, (w, m) -> m.ereignis("SCHULREISE GEHT INS TECHNIKMUSEUM", Markt.RAUMFAHRT, -.2f)),
            new Vorlage("UHREN MÜSSEN TICKEN", "Uhren ohne Ticken gelten künftig als Armband.", "Uhren ++, Software -", .5f, (w, m) -> { m.ereignis("UHREN MÜSSEN TICKEN", Markt.UHREN, .6f); m.ereignis("SMARTE UHREN VERBOTEN", Markt.SOFTWARE, -.2f); }, (w, m) -> m.melden("UHREN DÜRFEN SCHWEIGEN")),
            new Vorlage("VIERTAGEWOCHE", "Drei Tage Wochenende. Die Firmen rechnen noch.", "Stimmung in der Firma ++, Konjunktur -", .5f, (w, m) -> { Firma f = Firma.get(w); if (f.da && f.gastgeber == 0) f.moral = Math.min(100, f.moral + 20); m.konjunktur = Math.max(.6f, m.konjunktur - .05f); m.melden("JA ZUR VIERTAGEWOCHE"); }, (w, m) -> m.melden("NEIN ZUR VIERTAGEWOCHE")),
            new Vorlage("FORMULAR FÜR FORMULARE", "Wer ein Formular braucht, soll dafür ein Formular ausfüllen.", "Software ++, Konjunktur -", .35f, (w, m) -> { m.ereignis("FORMULAR FÜR FORMULARE KOMMT", Markt.SOFTWARE, .6f); m.konjunktur = Math.max(.6f, m.konjunktur - .03f); }, (w, m) -> m.melden("KEIN FORMULAR FÜR FORMULARE")),
            new Vorlage("KUHGLOCKEN NUR AM TAG", "Die Kühe schlafen mit Glocke. Die Nachbarn nicht.", "Käse -, Häuser werden gebaut", .5f, (w, m) -> { m.ereignis("KUHGLOCKEN NUR NOCH AM TAG", Markt.ESSEN, -.3f); m.ereignis("RUHIGE LAGE, ES WIRD GEBAUT", Markt.BAU, .3f); }, (w, m) -> m.ereignis("GLOCKEN LÄUTEN WEITER", Markt.ESSEN, .2f))};

    public static final String[] AMT = {"BÜRGERIN ODER BÜRGER", "GEMEINDERAT", "STADTPRÄSIDIUM", "BUNDESRAT"};
    public static final int[] BRAUCHT = {0, 25, 50, 78}, KOSTET = {0, 20000, 200000, 2500000}, LOHN = {0, 3000, 12000, 50000};
    public static final int TAKT = 6, AMTSZEIT = 24;

    /** Beliebtheit 0 bis 100, Machtpunkte für Gesetze, Amt und Monate bis zur Neuwahl. */
    public float beliebt = 10; public int macht, amt, amtBis, vorlage, in = TAKT; public long jaGeld, neinGeld; public boolean kandidiert;
    public String letzte = ""; public final int[] fotos = new int[12];
    private int monat = -1, bussen = -1; private final GameWorld w; private final Preferences p;
    /** Ab 4.3 gibt es keine Abstimmungen und Ämter mehr. Das Gipfeltreffen und die Gäste bleiben. */
    private static final boolean RUHT = true;
    public static Politik get(GameWorld w) { return w.system(Politik.class); }
    public Politik(GameWorld w) {
        this.w = w; p = Gdx.app == null ? null : Gdx.app.getPreferences(ch.blockcity.Worlds.prefs(PREFS)); vorlage = MathUtils.random(VORLAGEN.length - 1);
        if (p != null) { beliebt = p.getFloat("beliebt", beliebt); macht = p.getInteger("macht", 0); amt = MathUtils.clamp(p.getInteger("amt", 0), 0, 3); amtBis = p.getInteger("bis", 0); vorlage = Math.floorMod(p.getInteger("vorlage", vorlage), VORLAGEN.length); in = p.getInteger("in", TAKT); jaGeld = p.getLong("ja", 0); neinGeld = p.getLong("nein", 0); kandidiert = p.getBoolean("kandidiert", false); letzte = p.getString("letzte", ""); }
    }
    public void sichern() {
        if (p == null || ch.blockcity.debug.TestScenario.env() != null) return;
        p.putFloat("beliebt", beliebt); p.putInteger("macht", macht); p.putInteger("amt", amt); p.putInteger("bis", amtBis); p.putInteger("vorlage", vorlage); p.putInteger("in", in); p.putLong("ja", jaGeld); p.putLong("nein", neinGeld); p.putBoolean("kandidiert", kandidiert); p.putString("letzte", letzte); p.flush();
    }
    /** Wie ernst mich die Mächtigen nehmen, 0 bis 1. */
    public float einfluss() { Firma f = Firma.get(w); return MathUtils.clamp(beliebt / 220 + amt * .13f + (f.da ? (float) Math.min(.3, Math.log10(1 + f.wert() / 200000) * .1) : 0), 0, .95f); }
    public void beliebter(float um) { beliebt = MathUtils.clamp(beliebt + um, 0, 100); }
    public Vorlage aktuell() { return VORLAGEN[vorlage]; }
    /** Geschätzter Anteil Ja. Geld überzeugt, aber jeder Franken etwas weniger. */
    public float umfrage() { return MathUtils.clamp(aktuell().chance + .28f * (sog(jaGeld) - sog(neinGeld)), .05f, .95f); }
    private static float sog(long geld) { return 1 - (float) Math.exp(-geld / 260000.0); }
    public void spende(boolean ja, int geld) { if (!w.spendMoney(geld, "Abstimmungskampf")) return; if (ja) jaGeld += geld; else neinGeld += geld; AudioSystem.play(w, "cash", .7f); sichern(); }

    // ---------------------------------------------------------------- Ämter
    public boolean darfKandidieren() { return !kandidiert && amt < 3 && beliebt >= BRAUCHT[amt + 1]; }
    public String kandidieren() {
        if (amt >= 3) return "HÖHER GEHT ES NICHT"; if (kandidiert) return "DU KANDIDIERST SCHON"; if (beliebt < BRAUCHT[amt + 1]) return "DAFÜR BIST DU NOCH ZU UNBEKANNT";
        if (!w.spendMoney(KOSTET[amt + 1], "Wahlkampf")) return "ZU WENIG GELD FÜR DEN WAHLKAMPF"; kandidiert = true; sichern(); return "PLAKATE HÄNGEN. WAHL IN " + in + " MONATEN";
    }
    public String fest() { int preis = 15000 * (1 + amt * 3); if (!w.spendMoney(preis, "Quartierfest")) return "ZU WENIG GELD FÜR EIN FEST"; beliebter(6 - beliebt / 25); Markt.get(w).ereignis("GROSSES QUARTIERFEST", Markt.ESSEN, .1f); sichern(); return "DIE WURST WAR GUT. ALLE KENNEN DICH JETZT"; }
    public int festPreis() { return 15000 * (1 + amt * 3); }

    /** Gesetze: Name, Wirkung, Macht, nötiges Amt, 1 = Branche wählen. */
    public static final Object[][] GESETZ = {{"BRANCHE FÖRDERN", "ZUSCHUSS +8 % VOM UMSATZ", 3, 1, 1}, {"EIN AUGE ZUDRÜCKEN", "FAHNDUNG WEG, BELIEBTHEIT -8", 2, 1, 0}, {"SPERRE AUFHEBEN", "EXPORT WIEDER ERLAUBT", 3, 2, 1}, {"FIRMENSTEUER -2 PUNKTE", "BELIEBTHEIT -5", 4, 2, 0}, {"FIRMENSTEUER +2 PUNKTE", "BELIEBTHEIT +6", 4, 2, 0}, {"NATIONALBANK ANRUFEN", "LEITZINS -0.25", 3, 3, 0}, {"EXPORT SPERREN", "BRANCHE BRICHT EIN", 4, 3, 1}, {"KONJUNKTURPAKET", "ALLES LÄUFT BESSER, TEUERUNG +", 5, 3, 0}};
    public String gesetz(int i, int sektor) {
        Object[] g = GESETZ[i]; if (amt < (Integer) g[3]) return "DAFÜR BRAUCHST DU: " + AMT[(Integer) g[3]]; if (macht < (Integer) g[2]) return "ZU WENIG MACHTPUNKTE"; Markt m = Markt.get(w);
        if (i == 1 && w.wantedLevel == 0) return "NIEMAND SUCHT DICH"; if (i == 2 && m.sperre[sektor] == 0) return "HIER GIBT ES KEINE SPERRE";
        macht -= (Integer) g[2];
        switch (i) {
            case 0 -> { foerdern(m, sektor, .08f); m.ereignis("STAAT FÖRDERT " + Markt.BRANCHE[sektor], sektor, .3f); }
            case 1 -> { ch.blockcity.police.WantedSystem.clear(w); beliebter(-8); m.melden("POLIZEI VERLIERT AKTE"); }
            case 2 -> { m.sperre[sektor] = 0; m.ereignis("SPERRE AUFGEHOBEN: " + Markt.BRANCHE[sektor], sektor, .4f); }
            case 3 -> { steuer(m, -.02f); beliebter(-5); m.melden("FIRMENSTEUER SINKT"); }
            case 4 -> { steuer(m, .02f); beliebter(6); m.melden("FIRMENSTEUER STEIGT"); }
            case 5 -> m.zinsentscheid(-.25f);
            case 6 -> { m.sperre[sektor] = 6; m.ereignis("EXPORTSPERRE FÜR " + Markt.BRANCHE[sektor], sektor, -.7f); }
            default -> { m.konjunktur = Math.min(1.5f, m.konjunktur + .12f); m.teuerung += 1.1f; m.melden("KONJUNKTURPAKET BESCHLOSSEN"); beliebter(4); }
        }
        AudioSystem.play(w, "gong", .8f); sichern(); return "BESCHLOSSEN: " + g[0];
    }

    // ---------------------------------------------------------------- Monate
    @Override public void update(GameWorld world, float dt) {
        if (RUHT) return; Markt m = Markt.get(w); if (bussen < 0) bussen = m.bussen; if (m.bussen > bussen) { bussen = m.bussen; beliebter(-25); if (amt > 0) { w.toast("Skandal! Du trittst als " + schoen(AMT[amt]) + " zurück", 6, ROT); amt = 0; macht = 0; } sichern(); }
        if (monat < 0) monat = m.monat; if (m.monat == monat) return; monat = m.monat; monat(m);
    }
    private static String schoen(String s) { return s.charAt(0) + s.substring(1).toLowerCase(java.util.Locale.ROOT); }
    public static String klein(String s) { StringBuilder b = new StringBuilder(); for (String t : s.split(" ")) b.append(b.length() > 0 ? " " : "").append(schoen(t)); return b.toString(); }
    private void monat(Markt m) {
        if (w.wantedLevel >= 3) beliebter(-3); if (beliebt > 40) beliebter(-.4f);
        if (amt > 0) { macht = Math.min(6 + amt * 2, macht + amt); w.addMoney(LOHN[amt], "Lohn " + klein(AMT[amt])); if (--amtBis <= 0) { if (MathUtils.random() < .25f + beliebt / 100) { amtBis = AMTSZEIT; w.toast("Wiedergewählt als " + klein(AMT[amt]), 5, GRUEN); } else { w.toast("Abgewählt. Die Blumen darfst du behalten", 6, ROT); amt--; amtBis = AMTSZEIT; macht = Math.min(macht, 2); } } }
        if (--in <= 0) urne(m); else if (in == 1 && jaGeld + neinGeld > 0) w.toast("Nächsten Monat: Abstimmung " + klein(aktuell().titel), 4, BLAU);
        sichern();
    }
    /** Der Abstimmungssonntag, samt Wahl. */
    private void urne(Markt m) {
        Vorlage v = aktuell(); float ja = MathUtils.clamp(umfrage() * 100 + (MathUtils.random() - .5f) * 14, 12, 91); boolean an = ja > 50; String zahl = Math.round(ja * 10) / 10 + "." + Math.round(ja * 10) % 10 + " %";
        (an ? v.ja : v.nein).tu(w, m); letzte = v.titel + ": " + (an ? "JA" : "NEIN") + ", " + zahl; AudioSystem.play(w, "gong", .7f); w.toast("Abstimmung: " + klein(v.titel) + (an ? " angenommen, " : " abgelehnt, ") + zahl + " Ja", 6, an ? GRUEN : ROT);
        if (jaGeld > neinGeld && an || neinGeld > jaGeld && !an) beliebter(3);
        if (kandidiert) { kandidiert = false; if (MathUtils.random() < .45f + (beliebt - BRAUCHT[amt + 1]) / 60) { amt++; amtBis = AMTSZEIT; macht += 2; w.toast("Gewählt! Neues Amt: " + klein(AMT[amt]), 8, GOLD); ch.blockcity.missions.Achievements.gib(w, amt == 3 ? "Bundesrat" : "Gewählt"); AudioSystem.play(w, "erfolg", .9f); } else { beliebter(2); w.toast("Nicht gewählt. Knapp war es trotzdem, sagt deine Mutter", 6, ROT); } }
        jaGeld = neinGeld = 0; int alt = vorlage; while (vorlage == alt) vorlage = MathUtils.random(VORLAGEN.length - 1); in = TAKT;
    }
    public void debugUrne() { in = 1; monat(Markt.get(w)); }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
