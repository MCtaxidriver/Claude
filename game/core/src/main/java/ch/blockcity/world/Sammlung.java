package ch.blockcity.world;

import ch.blockcity.GameWorld;
import ch.blockcity.economy.MenuPanel;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.economy.SaveSystem;
import ch.blockcity.minigames.Freizeit;
import ch.blockcity.weltraum.Weltraum;

/** Die Vitrine im Museum: Für jedes Fundstück gibt es einmal Geld. */
public final class Sammlung {
    private Sammlung() {}
    private static final int LOHN = 500;
    /** Bitmaske der ausgestellten Stücke, liegt im Spielstand. */
    public static int gezeigt;
    private static final String[][] STUECK = {
            {"Mondkristall", "Liegt auf dem Mond, der Rover hilft beim Suchen"}, {"Schweizer Schoggi aus dem All", "Schwebt in der Raumstation"}, {"Goldener Mondgolfball", "Mondgolf spielen"},
            {"UFO-Antenne", "Das UFO auf dem Mond holen"}, {"Tiefseeperle", "Mit dem U-Boot tauchen"}, {"Zahn des Kraken", "Den Kraken im Graben besiegen"},
            {"Ausgestopfter Fisch", "Am Angelplatz einen Fisch fangen"}, {"Tafel der acht Fischarten", "Alle acht Fischarten fangen"}, {"Startnummer vom Schneehorn", "Das Skirennen fahren"},
            {"Minigolfschläger", "Eine Runde Minigolf spielen"}, {"Boxhandschuhe", "Den ersten Boxkampf gewinnen"}, {"Alter Geldkoffer", "Einen versteckten Geldkoffer finden"}};

    private static boolean habe(GameWorld w, int i) {
        Weltraum a = Weltraum.get(w); Landmarks l = Landmarks.get(w);
        return switch (i) {
            case 0 -> a != null && a.kristalle != 0; case 1 -> a != null && a.stationRekord > 0; case 2 -> a != null && a.golfRekord > 0; case 3 -> a != null && a.ufoMein;
            case 4 -> a != null && a.perlen != 0; case 5 -> a != null && a.krakenBesiegt; case 6 -> Freizeit.fische > 0; case 7 -> Integer.bitCount(Freizeit.arten) >= 8;
            case 8 -> Freizeit.skiMs > 0; case 9 -> Freizeit.golfRekord > 0; case 10 -> Freizeit.boxStufe > 0; default -> l != null && l.kfound > 0;
        };
    }

    public static void oeffnen(GameWorld w) {
        int neu = 0, da = 0;
        for (int i = 0; i < STUECK.length; i++) if (habe(w, i)) { da++; if ((gezeigt & 1 << i) == 0) { gezeigt |= 1 << i; neu++; } }
        if (neu > 0) { w.addMoney(neu * LOHN, "Museum"); SaveSystem s = SaveSystem.get(w); if (s != null) s.save(); }
        MenuPanel m = new MenuPanel("Deine Sammlung  " + da + "/" + STUECK.length);
        m.text = neu > 0 ? "Das Museum dankt für " + (neu == 1 ? "ein neues Stück" : neu + " neue Stücke") + " und zahlt " + MenuUi.chf(neu * LOHN) + "." : "Jedes neue Stück bringt " + MenuUi.chf(LOHN) + ".";
        for (int i = 0; i < STUECK.length; i++) {
            boolean h = habe(w, i);
            MenuPanel.Item it = m.add(h ? STUECK[i][0] : "???", h ? "AUSGESTELLT" : null, null);
            it.sub = h ? null : STUECK[i][1]; it.highlight = h;
        }
        MenuUi.open(m);
    }
}
