package ch.blockcity.npc;

import java.util.Random;

/** Was die Leute sagen. Kurz, trocken und so, dass es auf dem Handy in zwei bis drei Zeilen passt. */
public final class Sprueche {
    private Sprueche() {}

    public enum Anlass { GRUSS, GRUSS_MORGEN, GRUSS_ABEND, REGEN, ANGEREMPELT, UMGERANNT, GAFFEN, POLIZEI, HAENDE, MUTIG, KAMPF, FLUCHT, KIND, KIND_WEG, PLAUDERN, BLECH, FAHRER_WEG, BEKLAUT, HUPE,
        BAU, POST, KOCH, PFLEGE, BUERO, JUGEND, SENIOR, TOURIST, JOGGER, GAERTNER, BAUER, WANDERER, STRAND, HUND, STAND, FERTIG, KEIN_GELD, TSCHUESS,
        DAHEIM_WER, DAHEIM_RAUS, DAHEIM_LETZT, DAHEIM_EGAL, LADEN, BEIZ, ARZT, AMT, BANK, ARBEIT, SPORT, WAFFENLADEN, AUTOLADEN, GAST }

    private static final String[][] TEXTE = new String[Anlass.values().length][];
    private static final int[] zuletzt = new int[TEXTE.length];
    private static void t(Anlass a, String... s) { TEXTE[a.ordinal()] = s; }

    static {
        t(Anlass.GRUSS, "Grüezi.", "Hoi zäme.", "Salü.", "Grüessech.", "Tag.", "Schöner Tag, oder?", "Geht's gut?", "Hoi. Kennen wir uns?", "Sali. Schönes Hemd.", "Ah, du wieder.", "Man grüsst noch. Sehr gut.");
        t(Anlass.GRUSS_MORGEN, "Guten Morgen.", "Morgen. Zu früh für mich.", "Morge. Erst Kaffee, dann reden.", "Guete Morge zäme.", "Der Zug war pünktlich. Verdächtig.");
        t(Anlass.GRUSS_ABEND, "Guten Abend.", "Feierabend. Endlich.", "Schönen Abend noch.", "Abig. Kommst du auch auf ein Bier?", "Noch wach?");
        t(Anlass.REGEN, "Sauwetter.", "Ich habe den Schirm für die Frisur.", "Gestern war es noch schön.", "Regen ist gut für den Garten.", "Meine Schuhe quietschen.", "Laut App scheint die Sonne.");
        t(Anlass.ANGEREMPELT, "Hoppla.", "Obacht.", "Das Trottoir ist breit genug.", "He, ich stehe hier.", "Schon gut. Nichts passiert.", "Rechts überholen gilt nicht.", "Exgüsi auch.", "Augen auf, Füsse runter.", "Ich war zuerst da.");
        t(Anlass.UMGERANNT, "Spinnst du?", "Mein Knie.", "Geht's noch?", "Das gibt einen blauen Fleck.", "Du rennst, ich liege. Toll.", "Meine Hose war neu.", "Hast du den Bus verpasst?");
        t(Anlass.GAFFEN, "Was ist denn hier los?", "Ich will nur kurz schauen.", "Das kommt sicher in der Zeitung.", "Hast du das gesehen?", "Und ich gehe extra früh aus dem Haus.", "Weitergehen. Also ihr, nicht ich.", "Das poste ich.", "Früher gab es das nicht.");
        t(Anlass.POLIZEI, "Hallo, Polizei?", "Ja, ich warte in der Leitung.", "Kommen Sie schnell. Oder normal.", "Ich möchte etwas melden.", "Nein, nicht die Pizza. Die Polizei.", "Er steht noch da. Ja, genau der.");
        t(Anlass.HAENDE, "Nicht schiessen.", "Ich habe nur Bonuspunkte dabei.", "Hände sind oben. Zufrieden?", "Ganz ruhig.", "Ich habe nichts gesehen. Gar nichts.", "Nimm das Velo, nimm alles.", "Ich wollte sowieso gerade gehen.");
        t(Anlass.MUTIG, "Nimm das Ding runter.", "Bei mir nicht.", "Ich war im Turnverein.", "Jetzt reicht es.", "Ich mache Schwingen, Kollege.");
        t(Anlass.KAMPF, "Komm nur.", "Das hast du davon.", "Dir zeige ich es.", "Falsche Person erwischt.");
        t(Anlass.FLUCHT, "Weg hier.", "Hilfe.", "Ich habe Kinder. Und ein Abo.", "Nichts wie weg.", "Ich war nie hier.", "Ich bin nicht versichert.");
        t(Anlass.KIND, "Hoi.", "Ich habe heute frei. Glaub ich.", "Wir spielen Fangis.", "Schau, ein Vogel.", "Ich kann schon bis hundert zählen.", "Hast du ein Glace?", "Wann sind wir da?", "Mein Rucksack ist schwerer als ich.");
        t(Anlass.KIND_WEG, "Mama.", "Schnell nach Hause.", "Ich gehe heim.", "Wer ist zuerst daheim?");
        t(Anlass.PLAUDERN, "Und dann sagt sie: selber.", "Der Lift ist schon wieder defekt.", "Vier Franken für ein Gipfeli.", "Die Miete steigt schon wieder.", "Er kocht. Sie isst auswärts.", "Montag ist auch nur ein Tag.", "Mein Nachbar mäht am Sonntag.", "Das Tram kam zwei Minuten zu früh.",
                "Ich sage nichts. Aber.", "Ferien? Balkon.", "Nein, das war der andere Peter.", "Und das Beste: gratis.", "Im Prinzip hast du recht.", "Zwei Kilo. In einer Woche.", "Sie hat jetzt ein Lastenvelo.", "Ich recycle sogar den Deckel.");
        t(Anlass.BLECH, "Mein Auto. Mein schönes Auto.", "Das war frisch poliert.", "Haben Sie einen Ausweis?", "Wer zahlt das jetzt?", "Rechtsvortritt. Schon gehört?", "Das wird teuer.", "Ich habe alles auf der Dashcam.", "Fünf Jahre unfallfrei. Bis jetzt.", "Schauen Sie sich die Delle an.");
        t(Anlass.FAHRER_WEG, "Nichts wie weg.", "Das war ich nicht.", "Ich bin gar nicht da.", "Keine Zeit für Papierkram.");
        t(Anlass.BEKLAUT, "Mein Auto.", "He, da ist mein Znüni drin.", "Das ist geleast.", "Bringen Sie es vollgetankt zurück.", "Der Kindersitz ist noch drin.", "Halt, Dieb.");
        t(Anlass.HUPE, "Ja ja, ich gehe ja.", "Hupen kann jeder.", "Ich höre Sie. Alle hören Sie.");
        t(Anlass.BAU, "Zuerst Znüni.", "Bis Freitag ist das fertig. Welcher, sage ich nicht.", "Helmpflicht, Kollege.", "Das ist kein Loch, das ist ein Projekt.", "Wir warten auf den Kran.", "Vorsicht, frisch betoniert.");
        t(Anlass.POST, "Kein Päckli für dich.", "Rechnungen habe ich genug. Willst du eine?", "Der Hund in Nummer sieben mag mich nicht.", "Abholen am Schalter. Ab übermorgen.");
        t(Anlass.KOCH, "Die Rösti brennt an.", "Tagesmenü: Reste. Schön angerichtet.", "Kurz Luft holen. Zwölf Bons offen.", "Salz ist auch ein Gewürz.");
        t(Anlass.PFLEGE, "Zwölf Stunden Schicht. Mir geht's gut.", "Trinken Sie genug?", "Nächster bitte. Ach nein, Pause.", "Bleib gesund. Wir sind voll.");
        t(Anlass.BUERO, "Das hätte ein Mail sein können.", "Ich bin im Call.", "Nächste Woche habe ich Kapazität.", "Sitzung über die Sitzung.", "Ich melde mich. Vielleicht.", "Der Drucker hat gewonnen.");
        t(Anlass.JUGEND, "Bro, was?", "Hast du ein Ladekabel?", "Ich bin nicht spät. Der Tag ist früh.", "Prüfung? Welche Prüfung?", "Vier Prozent Akku. Ein Albtraum.", "Läuft bei dir.");
        t(Anlass.SENIOR, "Früher war hier eine Wiese.", "Ich habe Zeit. Du auch?", "Nicht so schnell, junger Mensch.", "Meine Hüfte sagt: morgen Regen.", "Ich gehe jeden Tag. Hält jung.", "Die Bank da gehört mir. Fast.");
        t(Anlass.TOURIST, "Entschuldigung, wo ist der Käse?", "So viele Klötze. Wunderschön.", "Ein Kaffee, sieben Franken. Foto davon.", "Ist das der berühmte Berg?", "Wir haben das Hotel verloren.", "Bitte lächeln.");
        t(Anlass.JOGGER, "Keine Zeit. Puls.", "Noch zwei Kilometer. Oder drei.", "Nicht anhalten.", "Ich hasse es. Jeden Tag.");
        t(Anlass.GAERTNER, "Nicht auf den Rasen, danke.", "Die Schnecken sind schneller als ich.", "Rosen brauchen Ruhe.", "Das ist kein Unkraut. Doch, ist es.");
        t(Anlass.BAUER, "Die Kuh heisst Flöckli.", "Der Mais steht gut.", "Bei uns fängt der Tag um vier an.", "Stadtschuhe, hm?", "Das Heu muss rein, bevor es kommt.", "Der Traktor hat Vortritt. Immer.");
        t(Anlass.WANDERER, "Grüezi. Noch zwei Stunden bis oben.", "Im Wald duzt man sich.", "Hast du ein Pflaster?", "Der gelbe Wegweiser lügt.", "Ab hier nur noch bergauf.", "Zuerst der Cervelat, dann der Gipfel.");
        t(Anlass.STRAND, "Das Wasser ist frisch. Sehr frisch.", "Sonnencreme nicht vergessen.", "Du stehst in meiner Sonne.", "Ich bewege mich heute nicht mehr.", "Sand. Überall Sand.");
        t(Anlass.HUND, "Er tut nichts.", "Bello, komm. Bello. Bitte.", "Er will nur schnuppern.", "Nein, der ist nicht dick. Das ist Fell.");
        t(Anlass.STAND, "Einmal mit Senf.", "Ist das die Schlange?", "Das riecht gut.", "Mit scharf, bitte.", "Mittag ist mir heilig.");
        t(Anlass.FERTIG, "Gern geschehen.", "Viel Glück.", "Man hilft, wo man kann.", "Und immer schön grüssen.");
        t(Anlass.KEIN_GELD, "Ohne Geld kein Handel.", "Anschreiben lasse ich nicht.", "Komm wieder, wenn du Geld hast.");
        t(Anlass.DAHEIM_WER, "Äh, hallo? Wer bist du?", "Bist du der Sanitär?", "Falsche Tür, glaub ich.", "Habe ich dich eingeladen?", "Schuhe ausziehen. Moment, wer bist du?", "Die Klingel ist übrigens neu.");
        t(Anlass.DAHEIM_RAUS, "Das ist meine Wohnung. Raus bitte.", "Dort ist die Tür. Du kennst sie schon.", "Könntest du bitte gehen?", "Ich zähle bis drei. Langsam.", "Das ist kein Museum.", "Finger weg vom Kühlschrank.");
        t(Anlass.DAHEIM_LETZT, "Jetzt aber hopp, hinaus.", "Ich sage es der Verwaltung.", "Meine Mutter kommt gleich. Willst du nicht.", "Ich wollte duschen. Allein.");
        t(Anlass.DAHEIM_EGAL, "Gut, dann bleib halt. Kaffee?", "Wenn du schon da bist: Abwaschen wäre dran.", "Du zahlst aber Miete.", "Setz dich. Oder eben nicht.");
        t(Anlass.LADEN, "Grüezi. Schau dich ruhig um.", "Kann ich helfen?", "Heute ist alles frisch. Fast alles.", "Bar oder Karte?", "Das Sonderangebot war gestern.", "Säckli kostet zehn Rappen.");
        t(Anlass.BEIZ, "Hast du reserviert?", "Das Tagesmenü ist Rösti. Immer.", "Die Küche ist noch offen.", "Setz dich, wo es Platz hat.", "Der Kaffee kommt gleich.");
        t(Anlass.ARZT, "Bitte Platz nehmen.", "Haben Sie einen Termin?", "Es tut fast nicht weh.", "Der Doktor kommt gleich. Seit neun Uhr.");
        t(Anlass.AMT, "Bitte eine Nummer ziehen.", "Dafür brauchst du Formular B.", "Guten Tag. Alles in Ordnung?", "Der Drucker macht gerade Pause.");
        t(Anlass.BANK, "Willkommen. Bitte diskret.", "Ihr Geld ist bei uns sicher. Meistens.", "Der Tresor? Der ist hinten. Vergiss es.", "Gebühren sind auch eine Art Zins.");
        t(Anlass.ARBEIT, "Zutritt nur für Personal.", "Hast du einen Besucherausweis?", "Bist du der Neue?", "Achtung, frisch gewischt.", "Wenn der Chef fragt: Ich war hier.");
        t(Anlass.SPORT, "Noch eine Runde.", "Das Tüchli nicht vergessen.", "Gewichte bitte zurücklegen.", "Montag fange ich richtig an.");
        t(Anlass.WAFFENLADEN, "Nur anschauen, nicht zielen.", "Gutes Stück. Für die Sammlung, gell?", "Fallschirme sind neu. Kein Umtausch.", "Die Kasse ist übrigens videoüberwacht.");
        t(Anlass.AUTOLADEN, "Probefahrt nur mit Helm.", "Der hat praktisch keine Kilometer.", "Leasing? Können wir alles.", "Bitte nicht auf den Lack fassen.");
        t(Anlass.GAST, "Ich schaue nur.", "Stehst du auch an?", "Hier ist es wenigstens warm.", "Den Lift nehme ich immer. Prinzip.", "Schön hier, oder?");
        t(Anlass.TSCHUESS, "Dann halt nicht.", "Ich muss weiter.", "Adieu.", "Tschüss zäme.");
    }

    /** Ein Spruch zum Anlass, nie zweimal hintereinander derselbe. */
    public static String fuer(Anlass a, Random r) {
        String[] s = TEXTE[a.ordinal()];
        int i = r.nextInt(s.length);
        if (i == zuletzt[a.ordinal()] && s.length > 1) i = (i + 1) % s.length;
        zuletzt[a.ordinal()] = i;
        return s[i];
    }
    /** Für die Tests. */
    public static String[] alle(Anlass a) { return TEXTE[a.ordinal()]; }

    /** Was jemand in dieser Rolle von sich gibt, wenn nichts Besonderes los ist. */
    static Anlass alltag(Rolle r, float h, boolean regen, Random z) {
        if (r == Rolle.KIND) return Anlass.KIND;
        if (regen && z.nextFloat() < 0.4f) return Anlass.REGEN;
        if (z.nextFloat() < 0.55f) switch (r) {
            case BAU: return Anlass.BAU;
            case POST: return Anlass.POST;
            case KOCH: return Anlass.KOCH;
            case PFLEGE: return Anlass.PFLEGE;
            case BUERO: return Anlass.BUERO;
            case JUGEND: return Anlass.JUGEND;
            case SENIOR: return Anlass.SENIOR;
            case TOURIST: return Anlass.TOURIST;
            case JOGGER: return Anlass.JOGGER;
            case GAERTNER: return Anlass.GAERTNER;
            case BAUER: return Anlass.BAUER;
            case WANDERER: return Anlass.WANDERER;
            case STRAND: return Anlass.STRAND;
            default: break;
        }
        return h < 9.5f && h > 5 ? Anlass.GRUSS_MORGEN : h > 17.5f || h < 5 ? Anlass.GRUSS_ABEND : Anlass.GRUSS;
    }
}
