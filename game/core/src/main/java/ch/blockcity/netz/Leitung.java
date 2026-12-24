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
    /** Kurzer Satz, wenn etwas nicht klappt. */
    String fehler();
}
