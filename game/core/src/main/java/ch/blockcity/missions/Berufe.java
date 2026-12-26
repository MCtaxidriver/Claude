package ch.blockcity.missions;

import ch.blockcity.GameWorld;
import ch.blockcity.Worlds;
import ch.blockcity.minigames.Minigames;
import ch.blockcity.ui.Icons;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.graphics.Color;

/** Alle ehrlichen Berufe mit Laufbahn. Jeder Einsatz gibt einen Punkt, mit jeder Stufe steigt der Lohn um zehn Prozent. */
public final class Berufe {
    private Berufe() { }
    public static final String PREFS = "blockcity-berufe";
    public static final int FEUER = 0, BUS = 1, MUELL = 2, STREIFE = 3, AMBULANZ = 4, ABSCHLEPP = 5, STRASSE = 6, STADTRUNDFAHRT = 7, GAERTNER = 8, PAKET = 9, TAXI = 10, PIZZA = 11, LOK = 12, HELI = 13, SEE = 14, N = 15;
    public static final String[] ID = {"j_feuerwehr", "j_bus", "j_muell", "j_streife", "j_ambulanz", "j_abschlepp", "j_strasse", "j_rundfahrt", "j_gaertner", "j_paket", "j_taxi", "pizza", "j_lok", "j_heli", "j_see"};
    public static final String[] NAME = {"Feuerwehr", "Buslinie", "Müllabfuhr", "Polizeistreife", "Ambulanz", "Abschleppdienst", "Strassendienst", "Stadtrundfahrt", "Stadtgärtnerei", "Paketdienst", "Taxi", "Pizza-Kurier", "Lokführer", "Flugtaxi", "Seerettung"};
    public static final String[] TEXT = {
            "Vier Brände löschen. Nah ans Feuer fahren und stehen bleiben, der Wagen spritzt von selbst.",
            "Sieben Haltestellen anfahren und warten, bis alle eingestiegen sind.",
            "Acht Haufen Abfallsäcke in der Nähe einsammeln.",
            "Fünf Einsätze mit Blaulicht: Raser stoppen, Falschparker büssen und Streit schlichten.",
            "Patienten abholen und ins Spital bringen. Je schneller, desto mehr gibt es.",
            "Vier Pannenautos an den Haken nehmen und in die Werkstatt ziehen.",
            "Drei Strassen räumen, im Winter Schnee und sonst Laub.",
            "Mit Touristen im Bus zu fünf Sehenswürdigkeiten fahren.",
            "Zehn Beete im Stadtpark giessen. Das geht zu Fuss.",
            "Fünf Pakete mit dem Lieferwagen ausliefern.",
            "Fahrgäste abholen und zum Ziel bringen. Je schneller, desto mehr Trinkgeld.",
            "Fünf Pizzen mit Zeitlimit ausliefern. Den Roller bekommst du dazu.",
            "Den IC 7 selber fahren: GAS halten, rechtzeitig BREMSE, genau am Perron stehen bleiben. Drei Bahnhöfe.",
            "Mit dem Heli drei Fahrgäste abholen und absetzen. Sanft landen gibt Trinkgeld.",
            "Fünf Leute mit dem Boot aus dem Wasser holen, bevor ihnen kalt wird."};
    public static final String[] LOHN = {"CHF 1020", "CHF 1000", "CHF 640", "CHF 1200", "CHF 150 PRO FAHRT", "CHF 1100", "CHF 900", "CHF 950", "CHF 450", "CHF 1000", "CHF 100 BIS 400", "BIS CHF 500", "BIS CHF 1800", "BIS CHF 2100", "CHF 1500"};
    public static final int[] ICON = {Icons.MISSION, Icons.TAXI, Icons.SCHATZ, Icons.MAP + 3, Icons.MAP + 2, Icons.AUTO, Icons.WETTER, Icons.KAMERA, Icons.MAP + 35, Icons.AUFTRAG, Icons.TAXI, Icons.PIZZA, Icons.EINSATZ, Icons.FLUG, Icons.MAP + 2};
    public static final int[] FARBE = {0xc02a1c, 0x2a5ab0, 0xc4681c, 0x2a3f9c, 0xb8362f, 0xb5651f, 0x4a7a9a, 0x7a3a8a, 0x2f8a4c, 0x7a5a34, 0xc9a51c, 0xb8472a, 0xa81c26, 0x3a78b0, 0x1c6a8a};

    /** Sechs Jobs statt fünfzehn. Ähnliche Berufe teilen sich eine Laufbahn, beim Start kommt jedes Mal ein anderer dran. */
    public static final String[] GRUPPE = {"LIEFERN", "LEUTE FAHREN", "RETTUNG", "POLIZEI", "STADTDIENST", "LOK UND HELI"}; public static final int[][] MITGLIED = {{PAKET, PIZZA}, {TAXI, BUS, STADTRUNDFAHRT}, {FEUER, AMBULANZ, SEE}, {STREIFE}, {MUELL, STRASSE, ABSCHLEPP, GAERTNER}, {LOK, HELI}}; public static final int[] GRUPPE_FARBE = {0x7a5a34, 0xc9a51c, 0xc02a1c, 0x2a3f9c, 0xb5651f, 0x3a78b0};
    public static final String[] GRUPPE_TEXT = {"PAKETE UND PIZZA", "TAXI, BUS, STADTRUNDFAHRT", "BRÄNDE, SANITÄT, SEENOT", "RASER UND STREIT", "MÜLL, SCHNEE, PANNEN, BEETE", "ZUG ODER FLUGTAXI"};
    private static final int[] zuletzt = {-1, -1, -1, -1, -1, -1};
    public static int gruppe(int b) { for (int i = 0; i < MITGLIED.length; i++) for (int k : MITGLIED[i]) if (k == b) return i; return 0; }
    public static void starteGruppe(GameWorld w, int g) { int[] m = MITGLIED[g]; int k = com.badlogic.gdx.math.MathUtils.random(m.length - 1); if (m.length > 1 && m[k] == zuletzt[g]) k = (k + 1) % m.length; zuletzt[g] = m[k]; starte(w, m[k]); }
    public static final String[] STUFE = {"LEHRLING", "ANGESTELLT", "FACHKRAFT", "MEISTER", "CHEF", "LEGENDE"};
    private static final int[] AB = {0, 8, 25, 60, 120, 250};
    private static final int[] punkte = new int[N];
    private static int geladen = -1;

    private static Preferences prefs() { try { return Gdx.app != null ? Gdx.app.getPreferences(Worlds.prefs(PREFS)) : null; } catch (Throwable t) { return null; } }
    private static void lade() {
        if (geladen == Worlds.current) return;
        geladen = Worlds.current;
        Preferences p = prefs();
        for (int i = 0; i < N; i++) punkte[i] = p == null ? 0 : p.getInteger(ID[i], 0);
    }
    public static void neuLaden() { geladen = -1; }
    /** Punkte der ganzen Laufbahn. */
    public static int punkte(int b) { lade(); int s = 0; for (int k : MITGLIED[gruppe(b)]) s += punkte[k]; return s; }
    static int stufeBei(int p) { int s = 0; while (s + 1 < AB.length && p >= AB[s + 1]) s++; return s; }
    public static int stufe(int b) { return stufeBei(punkte(b)); }
    /** Punkte bis zur nächsten Stufe, 0 = es gibt keine mehr. */
    public static int fehlt(int b) { int s = stufe(b); return s + 1 < AB.length ? AB[s + 1] - punkte(b) : 0; }
    public static float fortschritt(int b) { int s = stufe(b); return s + 1 < AB.length ? (punkte(b) - AB[s]) / (float) (AB[s + 1] - AB[s]) : 1; }
    public static float faktor(int b) { return 1 + .1f * stufe(b); }
    /** Lohn nach meiner Stufe. */
    public static int lohn(int b, int grund) { return Math.round(grund * faktor(b)); }
    public static int von(String id) { for (int i = 0; i < N; i++) if (ID[i].equals(id)) return i; return -1; }

    /** Ein Einsatz ist geschafft. */
    public static void punkt(GameWorld w, int b) {
        if (b < 0) return;
        lade();
        int vorher = stufe(b);
        punkte[b]++;
        Preferences p = prefs();
        if (p != null) { p.putInteger(ID[b], punkte[b]); p.flush(); }
        int neu = stufe(b); boolean alle = true; for (int[] g : MITGLIED) alle &= punkte(g[0]) > 0; if (alle) Achievements.gib(w, "Alleskönner");
        if (neu > vorher) {
            w.addMoney(500 * neu, null);
            w.toast("Befördert! " + GRUPPE[gruppe(b)] + ": " + STUFE[neu] + ". +CHF " + 500 * neu + " und mehr Lohn", 5, new Color(1, .85f, .3f, 1));
            ch.blockcity.audio.AudioSystem.play("mission", .8f, 1);
        }
    }

    /** Beginnt die Schicht. Der Wagen steht bereit. */
    public static void starte(GameWorld w, int b) {
        MissionSystem ms = MissionSystem.get(w);
        if (b == PIZZA) { Minigames.get(w).starte(Minigames.A_PIZZA); return; }
        if (ms == null) return;
        ms.begin(switch (b) {
            case FEUER, BUS, MUELL -> new Dienst(b);
            case AMBULANZ -> Jobs.ambulance();
            case PAKET -> Jobs.parcel();
            case TAXI -> Jobs.taxi();
            case LOK, HELI, SEE -> new ch.blockcity.verkehr.Weitdienst(b);
            default -> new Einsatz(b);
        });
    }
}
