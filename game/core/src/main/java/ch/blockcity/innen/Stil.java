package ch.blockcity.innen;

/**
 * Einrichtungsstil einer Wohnung. Er bestimmt Wände, Boden, Decke, Lampen, Licht und die Farben aller Möbel gemeinsam,
 * damit ich beim Eintreten sofort sehe, dass hier jemand anders wohnt.
 */
enum Stil {
    MODERN("modern", 0xf4f4f0, 0x5a6a6c, Kleid.GLATT, 0xf0f0ec, Belag.DIELEN, 0xd8c09a, 0xf8f8f6, Lampe.SPOTS, 0xd8b88a, 0x2c2e34, new int[]{0x8a9098, 0x30343a, 0xc8c4bc, 0x5a7a78}, new int[]{0x2c2e34, 0xe0b040, 0x5a7a78, 0xe8e4dc}, .64f, .64f, .64f),
    ALTBAU("Altbau", 0xece4cc, 0x7a8a68, Kleid.TAEFER, 0xf0ece0, Belag.PARKETT, 0x9a6434, 0xf8f4ea, Lampe.LEUCHTER, 0x6a4028, 0x4a2c1c, new int[]{0x8a2f38, 0x4a5a3a, 0x3a4a68, 0xa88850}, new int[]{0xc8a040, 0x8a2f38, 0x3a4a68, 0xe8dcc0}, .62f, .58f, .52f),
    SIEBZIGER("Siebziger", 0xe8b060, 0xc85a20, Kleid.KREISE, 0x7a4420, Belag.TEPPICH, 0xa06030, 0xf0dcb0, Lampe.KUGEL, 0x7a4420, 0x4a2814, new int[]{0xd06a20, 0x7a8030, 0x8a4a20, 0xd8a830}, new int[]{0xe07828, 0x7a8030, 0xf0c040, 0xf4e8d0}, .64f, .55f, .44f),
    INDUSTRIE("Industrie", 0xa45844, 0x8a4434, Kleid.BACKSTEIN, 0x3a3c40, Belag.BETON, 0x8c8e90, 0x54585c, Lampe.ROEHREN, 0x8a5c34, 0x1e2022, new int[]{0x7a4a2c, 0x34383e, 0x5a5c60, 0x9a6a3a}, new int[]{0xe08a28, 0x34383e, 0xc8ccd0, 0xa83828}, .56f, .53f, .49f),
    CHALET("Chalet", 0xc08c54, 0xa87444, Kleid.BALKEN, 0x8a5a30, Belag.DIELEN, 0xa87040, 0xb88450, Lampe.LATERNE, 0x8a5a30, 0x5a3820, new int[]{0xb02828, 0x3a5a38, 0xe8dcc4, 0x7a4a30}, new int[]{0xb02828, 0xf0e8d8, 0x3a5a38, 0xc8a060}, .62f, .55f, .45f),
    STUDENT("Studentenbude", 0xe4e4dc, 0x58a0b8, Kleid.STREIFEN, 0xc8c8c0, Belag.LAMINAT, 0xc8a878, 0xecece8, Lampe.PAPIER, 0xd8b078, 0x3a3a40, new int[]{0x3a78c8, 0xd84a3a, 0x58a058, 0x7a5a98}, new int[]{0xe8a838, 0xd84a3a, 0x3a9a58, 0x58c0c8}, .60f, .59f, .58f),
    OMA("Grosis Stube", 0xe0b8b0, 0xa06a68, Kleid.BLUEMCHEN, 0x5a3420, Belag.ORIENT, 0x8a3a34, 0xf0e4d4, Lampe.SCHIRM, 0x5a3420, 0x3c2214, new int[]{0x7a5a48, 0x8a6a78, 0x5a6a48, 0xa87a58}, new int[]{0xf0e4d0, 0xb85a68, 0xc8a040, 0x7a9a70}, .60f, .54f, .47f),
    LUXUS("Luxus", 0x24464a, 0xc8a24a, Kleid.KASSETTEN, 0xc8a24a, Belag.MARMOR, 0xe8e6e0, 0xf4f0e6, Lampe.GOLD, 0x3a2620, 0xc8a24a, new int[]{0x1f5a50, 0x6a2440, 0xe8e0d0, 0x24304a}, new int[]{0xd8b050, 0xf4f0e8, 0x6a2440, 0x1f5a50}, .64f, .61f, .55f),
    UMZUG("Umzug", 0xe8e4d4, 0x88a8b0, Kleid.FLECKEN, 0xd0ccc0, Belag.DIELEN, 0xb89868, 0xf0eee8, Lampe.BIRNE, 0xc8a070, 0x6a6a6a, new int[]{0x8a8a88, 0xa8a49a, 0x6a7a88, 0xb8a888}, new int[]{0xc09058, 0xe8e4d8, 0x3a78c8, 0xd84a3a}, .57f, .56f, .53f),
    DSCHUNGEL("Pflanzenwohnung", 0xb8ccac, 0x3a6a48, Kleid.ZWEIFARBIG, 0xe8e0cc, Belag.KORK, 0xc89a64, 0xf4f0e4, Lampe.KORB, 0xc09058, 0x6a4a2c, new int[]{0xe0d4b8, 0x5a8a5a, 0xc8a070, 0x8a9a78}, new int[]{0xc87848, 0xf0e8d8, 0x3f8a48, 0xe0b868}, .60f, .62f, .54f),
    SUEDEN("Süden", 0xf4ece0, 0x2f7aa0, Kleid.PUTZ, 0x2f7aa0, Belag.TERRAKOTTA, 0xb8603c, 0xf8f4ec, Lampe.LATERNE, 0x9a6a3c, 0x2a4a68, new int[]{0x2f7aa0, 0xf0ece0, 0xe0a030, 0x4a9a98}, new int[]{0x2f7aa0, 0xe8b030, 0xf4f0e4, 0xc85030}, .66f, .62f, .55f),
    GAMER("Neonhöhle", 0x34304c, 0x5a2a78, Kleid.LEUCHTBAND, 0x18181e, Belag.TEPPICH, 0x2c2c38, 0x22222c, Lampe.LEDBAND, 0x24242c, 0x101014, new int[]{0x2a2a34, 0x4a2a78, 0x1f4a6a, 0x3a3a46}, new int[]{0xe040c0, 0x30c8e8, 0x60e080, 0x8a50e0}, .50f, .49f, .62f),
    POP("bunt gemischt", 0xf4c8d0, 0x38b0b0, Kleid.FARBBLOCK, 0xf8f8f4, Belag.SCHACHBRETT, 0xf0ece4, 0xfcf8f0, Lampe.KUGEL, 0xe8d0a8, 0xe85a78, new int[]{0xf0c030, 0xe85a78, 0x38b0b0, 0x6a58c0}, new int[]{0xf0c030, 0xe85a78, 0x38b0b0, 0xffffff}, .65f, .62f, .60f),
    /** Hotelflur und Hotelzimmer: überall gleich, dafür ordentlich. */
    HOTEL("Hotel", 0xd8c8b0, 0x5a2430, Kleid.TAEFER, 0x5a3420, Belag.TEPPICH, 0x6a2c38, 0xf4eee2, Lampe.SCHIRM, 0x5a3420, 0x3a2416, new int[]{0x6a2c38, 0x3a4a5a, 0xc8b898}, new int[]{0xc8a24a, 0x6a2c38, 0xf0e8d8}, .62f, .58f, .52f);

    enum Kleid { GLATT, TAEFER, KREISE, BACKSTEIN, BALKEN, STREIFEN, BLUEMCHEN, KASSETTEN, FLECKEN, ZWEIFARBIG, PUTZ, LEUCHTBAND, FARBBLOCK, PLAETTLI }
    enum Belag { DIELEN, PARKETT, TEPPICH, BETON, LAMINAT, ORIENT, MARMOR, KORK, TERRAKOTTA, SCHACHBRETT, PLAETTLI }
    enum Lampe { SPOTS, LEUCHTER, KUGEL, ROEHREN, LATERNE, PAPIER, SCHIRM, GOLD, BIRNE, KORB, LEDBAND }

    final String titel;
    final int wand, zweit, sockel, boden, decke, holz, dunkel;
    final Kleid kleid; final Belag belag; final Lampe lampe;
    /** Polster und Decken, danach Kissen und Kleinkram. */
    final int[] stoff, deko;
    final float rot, gruen, blau;

    Stil(String titel, int wand, int zweit, Kleid kleid, int sockel, Belag belag, int boden, int decke, Lampe lampe, int holz, int dunkel, int[] stoff, int[] deko, float rot, float gruen, float blau) {
        this.titel = titel; this.wand = wand; this.zweit = zweit; this.kleid = kleid; this.sockel = sockel; this.belag = belag; this.boden = boden; this.decke = decke;
        this.lampe = lampe; this.holz = holz; this.dunkel = dunkel; this.stoff = stoff; this.deko = deko; this.rot = rot; this.gruen = gruen; this.blau = blau;
    }

    /** Alle Stile ausser dem Hotel, für die Verteilung auf die Häuser. */
    static final int ANZAHL = 13;
}
