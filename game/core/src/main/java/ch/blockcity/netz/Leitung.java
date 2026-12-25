package ch.blockcity.netz;

/** Verbindung zu den anderen Spielern. Handy und PC bringen eine mit Server mit, der Browser eine mit WebSocket. */
public interface Leitung {
    int ZU = 0, SUCHT = 1, OFFEN = 2;

    /** Kann dieses Gerät eine Stadt für andere öffnen? */
    boolean kannOeffnen();
    /** Öffnet die Stadt für andere im gleichen WLAN. */
    void oeffnen();
    /** Verbindet sich, ohne Adresse suche ich im WLAN. */
    void beitreten(String adresse);
    void schliessen();
    void senden(String zeile);
    /** Nächste Nachricht "absender|text" oder null. Absender 0 ist die Leitung selber. */
    String holen();
    int lage();
    boolean gastgeber();
    /** Adresse für den Browser der Freunde, null solange ich keine habe. */
    String adresse();
    /** Eine Stadt in der Serverliste. */
    final class Stadt {
        public final String adresse; public String name = "", version = "", laeuft = ""; public int leute, plaetze = 8;
        /** Antwortzeit in Millisekunden, -1 = noch keine Antwort, -2 = nicht erreichbar. */
        public volatile int ping = -1;
        public boolean gemerkt, imWlan;
        public Stadt(String adresse) { this.adresse = adresse; }
        /** Antwort auf /info: Block City|Name|Version|Leute|Plätze|was gerade läuft. */
        public boolean lies(String t) {
            String[] q = t.trim().split("\\|");
            if (q.length < 5 || !q[0].equals("Block City")) return false;
            name = q[1]; version = q[2]; leute = Integer.parseInt(q[3].trim()); plaetze = Integer.parseInt(q[4].trim()); laeuft = q.length > 5 ? q[5] : "";
            return true;
        }
    }
    /** Fragt alle gemerkten Adressen ab und klopft das WLAN nach offenen Städten ab. Neue kommen von selber in die Liste. */
    default void durchsuchen(java.util.List<Stadt> liste) { }
    /** Läuft die Suche noch? */
    default boolean sucheLaeuft() { return false; }
    /** Kurzer Satz, wenn etwas nicht klappt. */
    String fehler();
}
