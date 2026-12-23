package ch.blockcity.innen;

/** Einrichtungen. Ich verteile die ersten Gruppen nach Quartier, die letzten gehören zu festen Orten. */
public enum Vorlage {
    WOHNUNG(12, 10), LOFT(12, 11), BUERO(13, 11), CAFE(11, 9), RESTAURANT(13, 11), SUPERMARKT(14, 12), BIBLIOTHEK(12, 11),
    FITNESS(13, 10), LOBBY(13, 10), SCHULZIMMER(11, 10), WASCHKUECHE(8, 7), BAR(12, 9), SPIELSALON(11, 9), PRAXIS(11, 10),
    LAGER(18, 14), WERKSTATT(15, 11), STALL(18, 14), HANGAR(22, 16), WARTEHALLE(20, 13), KONTROLLRAUM(9, 9), WEINKELLER(12, 10),
    WAFFEN(12, 10), AUTOS(22, 16), BOOTE(14, 12), FLUGZEUGE(16, 13), KLEIDER(13, 11), TANKSTELLE(13, 10), BANK(14, 13),
    SPITAL(15, 12), POLIZEI(14, 13), TUNING(15, 11), KIOSK(10, 8), WASCHSTRASSE(13, 10), CLUB(15, 13), HOTEL(14, 12);

    public final float breite, tiefe;
    Vorlage(float breite, float tiefe) { this.breite = breite; this.tiefe = tiefe; }
}
