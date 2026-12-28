package ch.blockcity.innen;

/**
 * Einrichtungen mit Anschrift und Grösse. Die ersten Gruppen verteile ich nach Quartier, danach kommen feste Orte
 * und am Schluss die Räume in den oberen Stockwerken.
 */
public enum Vorlage {
    WOHNUNG("Wohnung", 12, 10), LOFT("Loft", 12, 11), BUERO("Büro", 13, 11), CAFE("Kaffeebar", 11, 9), RESTAURANT("Restaurant", 13, 11), SUPERMARKT("Quartierladen", 14, 12),
    BIBLIOTHEK("Bibliothek", 12, 11), FITNESS("Fitnessraum", 13, 10), LOBBY("Empfang", 13, 10), SCHULZIMMER("Kurslokal", 11, 10), WASCHKUECHE("Waschsalon", 8, 7), BAR("Bar", 12, 9),
    SPIELSALON("Spielsalon", 11, 9), PRAXIS("Arztpraxis", 11, 10), LAGER("Lagerhalle", 18, 14), WERKSTATT("Werkstatt", 15, 11), STALL("Stall", 18, 14), HANGAR("Hangar", 22, 16),
    WARTEHALLE("Wartehalle", 20, 13), KONTROLLRAUM("Kontrollraum", 9, 9), WEINKELLER("Weinkeller", 12, 10),
    BAECKEREI("Bäckerei", 11, 9), COIFFEUR("Coiffeur", 10, 9), BLUMEN("Blumenladen", 10, 8), BUCHLADEN("Buchhandlung", 12, 10), ELEKTRONIK("Elektronikmarkt", 14, 11),
    POST("Poststelle", 13, 10), MUSEUM("Museum", 18, 14), KINO("Kino", 15, 14), PIZZERIA("Pizzeria", 13, 10), APOTHEKE("Apotheke", 10, 8), MUSIKLADEN("Musikladen", 12, 10),
    GALERIE("Kunstgalerie", 15, 11), BOXCLUB("Boxclub", 15, 12), KAPELLE("Kapelle", 11, 15), ZOOLADEN("Zoohandlung", 12, 10), EINSTELLHALLE("Einstellhalle", 19, 14),
    SPIELZEUG("Spielwarenladen", 12, 10), SCHREINEREI("Schreinerei", 15, 11), BRAUEREI("Brauerei", 15, 12), KITA("Kinderkrippe", 12, 10), BROCKENHAUS("Brockenhaus", 15, 12), VEREIN("Vereinslokal", 13, 10),
    VERSTECK("Bandenversteck", 15, 12),
    WAFFEN("Waffenladen", 12, 10), AUTOS("Verkaufsraum", 22, 16), BOOTE("Bootshandel", 14, 12), FLUGZEUGE("Flugzeughandel", 16, 13), KLEIDER("Kleiderladen", 13, 11),
    TANKSTELLE("Tankstellenshop", 13, 10), BANK("Schalterhalle", 14, 13), SPITAL("Notaufnahme", 15, 12), POLIZEI("Polizeiposten", 14, 13), TUNING("Tuning-Werkstatt", 15, 11), KIOSK("Kiosk", 10, 8),
    WASCHSTRASSE("Waschstrasse", 13, 10), CLUB("Nachtclub", 15, 13), HOTEL("Hotel", 14, 12),
    GROSSRAUM("Grossraumbüro", 20, 14), SITZUNG("Sitzungszimmer", 12, 9), SERVER("Serverraum", 11, 9), KANTINE("Kantine", 17, 12), ARCHIV("Archiv", 12, 10), CHEFBUERO("Chefbüro", 14, 10),
    STUDIO("Tonstudio", 12, 9), WG("WG-Wohnung", 14, 11), FAMILIE("Familienwohnung", 15, 11), ATELIER("Atelier", 13, 11), HOTELZIMMER("Hotelzimmer", 9, 8), SUITE("Suite", 15, 11),
    WELLNESS("Wellness", 14, 11), STATION("Bettenstation", 16, 12), OP("Operationssaal", 11, 10), LABOR("Labor", 13, 10), PENTHOUSE("Penthouse", 20, 13), SKYBAR("Skybar", 18, 13), SCHLAFZIMMER("Obergeschoss", 11, 9), VILLA("Ferienvilla", 20, 13);

    public final String titel;
    public final float breite, tiefe;
    Vorlage(String titel, float breite, float tiefe) { this.titel = titel; this.breite = breite; this.tiefe = tiefe; }

    /** Private Räume haben eine Holztür und kein Ladenschild. */
    public boolean privat() {
        return switch (this) { case WOHNUNG, LOFT, WEINKELLER, KONTROLLRAUM, WG, FAMILIE, ATELIER, SCHLAFZIMMER, PENTHOUSE, HOTELZIMMER, SUITE, VILLA -> true; default -> false; };
    }
    /** Hallen mit nacktem Boden und Tor. */
    public boolean halle() {
        return switch (this) { case LAGER, WERKSTATT, STALL, HANGAR, TUNING, WASCHSTRASSE, EINSTELLHALLE, SCHREINEREI, BRAUEREI, VERSTECK -> true; default -> false; };
    }
    boolean dunkel() {
        return switch (this) { case BAR, CLUB, SPIELSALON, WEINKELLER, KINO, VERSTECK, STUDIO, SKYBAR -> true; default -> false; };
    }
}
