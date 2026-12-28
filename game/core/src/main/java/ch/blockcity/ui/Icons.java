package ch.blockcity.ui;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/** Gemeinsame Piktogramme (Handy-Apps, Karte, Minimap). ShapeRenderer muss im Filled-Modus laufen. */
public final class Icons {
    private Icons() {}

    public static final int AUFGABEN = 0, AUTO = 1, SCHATZ = 2, CASINO = 3, BANK = 4, WETTER = 5, KAMERA = 6, TAXI = 7, ANWALT = 8,
            AKT = 9, CHEATS = 10, TASTATUR = 11, NOTIZEN = 12, STATISTIK = 13, IMMO = 14,
            PHONE = 15, BULLET = 16, AIM = 17, JUMP = 18, CARDOOR = 19, BRAKEDISC = 20, MISSION = 21, EGG = 22, PIZZA = 23, STORY = 24, SPIELE = 25, AUFTRAG = 26, DISKETTE = 27;
    /** Kartentyp t (MapScreen-Index) -> Icon-Id MAP + t */
    public static final int MAP = 32;
    public static final int FREUNDE = 200, BERUFE = 201, SERVER = 202, KOENNEN = 203, BOERSE = 204, BATZEN = 205, FIRMA = 206, POLITIK = 207, AGENT = 208, WEGWEISER = 209, FLUG = 210, EINSATZ = 211, OEV = 212, ANLASS = 213, FUSSBALL = 214, RESTAURANT = 215, HAUSTIER = 216, GESTEN = 217;

    /** Acht Symbole in der Reihenfolge der App ABENTEUER. */
    public static final int ABENTEUER = 220;
    /** Handyspiele in der Reihenfolge der App SPIELE. */
    public static final int SPIEL = 80;

    /** Startet einen Durchgang für mehrere Symbole. Ein laufender Batch wird unterbrochen und in {@link #ende} fortgesetzt. */
    public static void start(Hud hud) {
        batchLief = hud.batch.isDrawing();
        if (batchLief) hud.batch.end();
        com.badlogic.gdx.Gdx.gl.glEnable(com.badlogic.gdx.graphics.GL20.GL_BLEND);
        hud.shapes.begin(ShapeRenderer.ShapeType.Filled);
    }
    public static void ende(Hud hud) { hud.shapes.end(); if (batchLief) hud.batch.begin(); }
    private static boolean batchLief;

    private static final float[] STAR = new float[20];
    static {
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + i * Math.PI / 5;
            float r = (i & 1) == 0 ? 0.42f : 0.18f;
            STAR[i * 2] = 0.5f + (float) Math.cos(a) * r;
            STAR[i * 2 + 1] = 0.5f + (float) Math.sin(a) * r;
        }
    }

    public static int phoneId(String nm) {
        switch (nm) {
            case "AUTO KAUFEN": case "MEIN AUTO": case "AUTOS": return AUTO;
            case "ERFOLGE": return AKT;
            case "WAFFEN": return MAP;
            case "SPEICHERN": return DISKETTE;
            case "SCHATZSUCHE": return SCHATZ;
            case "SPIELE": return SPIELE;
            case "FREUNDE": return FREUNDE;
            case "BERUFE": return BERUFE;
            case "MEHRSPIELER": return SERVER;
            case "BÖRSE": return BOERSE;
            case "FIRMA": return FIRMA;
            case "POLITIK": return POLITIK;
            case "AGENT": return AGENT;
            case "EINSÄTZE": return EINSATZ;
            case "FLUG": return FLUG;
            case "WEGWEISER": return WEGWEISER;
            case "BATZEN": return BATZEN;
            case "STORY": return STORY;
            case "CASINO": return CASINO;
            case "BANK": return BANK;
            case "WETTER": return WETTER;
            case "KAMERA": return KAMERA;
            case "ÖV": return OEV;
            case "ANLÄSSE": return ANLASS;
            case "FUSSBALL": return FUSSBALL;
            case "RESTAURANT": return RESTAURANT;
            case "HAUSTIER": return HAUSTIER;
            case "GESTEN": return GESTEN;
            case "TAXI": return TAXI;
            case "ANWALT": return ANWALT;
            case "CHEATS": return CHEATS;
            case "TASTATUR": return TASTATUR;
            case "STATISTIK": return STATISTIK;
            case "IMMOBILIEN": case "MIETOBJEKTE": return IMMO;
            case "AUFTRÄGE": return AUFTRAG;
            default: return -1;
        }
    }

    private static ShapeRenderer sr;
    private static float ox, oy, sz;

    private static void r(float fx, float fy, float fw, float fh, float cr, float cg, float cb) {
        sr.setColor(cr, cg, cb, 1f);
        sr.rect(ox + fx * sz, oy + fy * sz, fw * sz, fh * sz);
    }
    private static void tri(float x1, float y1, float x2, float y2, float x3, float y3, float cr, float cg, float cb) {
        sr.setColor(cr, cg, cb, 1f);
        sr.triangle(ox + x1 * sz, oy + y1 * sz, ox + x2 * sz, oy + y2 * sz, ox + x3 * sz, oy + y3 * sz);
    }
    private static void circ(float fx, float fy, float fr, float cr, float cg, float cb) {
        sr.setColor(cr, cg, cb, 1f);
        sr.circle(ox + fx * sz, oy + fy * sz, fr * sz, sz < 14f ? 8 : 16);
    }
    private static void star(float cr, float cg, float cb) {
        sr.setColor(cr, cg, cb, 1f);
        for (int i = 0; i < 10; i++) {
            int j = (i + 1) % 10;
            sr.triangle(ox + 0.5f * sz, oy + 0.5f * sz, ox + STAR[i * 2] * sz, oy + STAR[i * 2 + 1] * sz, ox + STAR[j * 2] * sz, oy + STAR[j * 2 + 1] * sz);
        }
    }

    /** Zeichnet das Piktogramm id zentriert bei (cx,cy), size = Seitenlaenge des Symbolfelds. */
    public static void draw(ShapeRenderer shapes, int id, float cx, float cy, float size) {
        sr = shapes; sz = size; ox = cx - size / 2; oy = cy - size / 2;
        boolean sm = size < 14f;
        switch (id) {
            case AUTO:
                r(0.2f, 0.32f, 0.6f, 0.22f, 1f, 1f, 1f);
                r(0.32f, 0.5f, 0.36f, 0.16f, 0.9f, 0.95f, 1f);
                r(0.26f, 0.24f, 0.14f, 0.14f, 0.1f, 0.1f, 0.1f);
                r(0.6f, 0.24f, 0.14f, 0.14f, 0.1f, 0.1f, 0.1f);
                break;
            case BULLET: // Patrone schraeg
                sr.setColor(1f, 1f, 1f, 1f);
                sr.rectLine(ox + 0.3f * sz, oy + 0.28f * sz, ox + 0.56f * sz, oy + 0.54f * sz, 0.24f * sz);
                tri(0.46f, 0.62f, 0.7f, 0.52f, 0.8f, 0.8f, 1f, 0.55f, 0.3f);
                sr.setColor(1f, 0.85f, 0.4f, 1f);
                sr.rectLine(ox + 0.24f * sz, oy + 0.22f * sz, ox + 0.34f * sz, oy + 0.32f * sz, 0.26f * sz);
                break;
            case AIM: // Fadenkreuz
                sr.setColor(1f, 1f, 1f, 1f);
                sr.circle(ox + 0.5f * sz, oy + 0.5f * sz, 0.32f * sz, 20);
                sr.setColor(0.1f, 0.12f, 0.16f, 1f);
                sr.circle(ox + 0.5f * sz, oy + 0.5f * sz, 0.25f * sz, 20);
                r(0.46f, 0.08f, 0.08f, 0.84f, 1f, 1f, 1f);
                r(0.08f, 0.46f, 0.84f, 0.08f, 1f, 1f, 1f);
                break;
            case JUMP: // springende Figur
                circ(0.5f, 0.82f, 0.11f, 1f, 1f, 1f);
                sr.setColor(1f, 1f, 1f, 1f);
                sr.rectLine(ox + 0.5f * sz, oy + 0.7f * sz, ox + 0.5f * sz, oy + 0.4f * sz, 0.11f * sz);
                sr.rectLine(ox + 0.5f * sz, oy + 0.64f * sz, ox + 0.18f * sz, oy + 0.84f * sz, 0.09f * sz);
                sr.rectLine(ox + 0.5f * sz, oy + 0.64f * sz, ox + 0.82f * sz, oy + 0.84f * sz, 0.09f * sz);
                sr.rectLine(ox + 0.5f * sz, oy + 0.4f * sz, ox + 0.3f * sz, oy + 0.18f * sz, 0.1f * sz);
                sr.rectLine(ox + 0.5f * sz, oy + 0.4f * sz, ox + 0.7f * sz, oy + 0.2f * sz, 0.1f * sz);
                r(0.25f, 0.06f, 0.5f, 0.04f, 0.5f, 0.8f, 1f);
                break;
            case CARDOOR: // Autotuer mit Fenster und Griff
                r(0.2f, 0.12f, 0.6f, 0.76f, 0.93f, 0.95f, 1f);
                r(0.28f, 0.52f, 0.44f, 0.28f, 0.2f, 0.32f, 0.55f);
                r(0.5f, 0.38f, 0.2f, 0.06f, 0.2f, 0.25f, 0.35f);
                break;
            case BRAKEDISC: // Bremsscheibe mit Bohrungen und Sattel
                circ(0.5f, 0.5f, 0.42f, 1f, 1f, 1f);
                circ(0.5f, 0.5f, 0.12f, 0.2f, 0.22f, 0.26f);
                for (int i = 0; i < 6; i++) {
                    double a = i * Math.PI / 3;
                    circ(0.5f + (float) Math.cos(a) * 0.26f, 0.5f + (float) Math.sin(a) * 0.26f, 0.05f, 0.2f, 0.22f, 0.26f);
                }
                r(0.66f, 0.38f, 0.22f, 0.24f, 1f, 0.45f, 0.2f);
                break;
            case PHONE: // Smartphone mit 4 App-Quadraten
                r(0.12f, 0.02f, 0.76f, 0.96f, 0.7f, 0.72f, 0.78f);
                r(0.16f, 0.06f, 0.68f, 0.88f, 0.1f, 0.12f, 0.17f);
                r(0.24f, 0.52f, 0.24f, 0.24f, 0.3f, 0.7f, 1f);
                r(0.52f, 0.52f, 0.24f, 0.24f, 0.4f, 0.9f, 0.45f);
                r(0.24f, 0.24f, 0.24f, 0.24f, 1f, 0.75f, 0.2f);
                r(0.52f, 0.24f, 0.24f, 0.24f, 1f, 0.4f, 0.4f);
                break;
            case IMMO:
                tri(0.14f, 0.5f, 0.5f, 0.84f, 0.86f, 0.5f, 0.85f, 0.3f, 0.25f);
                r(0.24f, 0.2f, 0.52f, 0.32f, 1f, 1f, 1f);
                r(0.44f, 0.2f, 0.12f, 0.2f, 0.45f, 0.3f, 0.15f);
                r(0.3f, 0.36f, 0.1f, 0.08f, 0.5f, 0.75f, 1f);
                r(0.6f, 0.36f, 0.1f, 0.08f, 0.5f, 0.75f, 1f);
                break;
            case BERUFE: // Helm mit Lampe und gekreuztem Werkzeug
                sr.setColor(.85f, .87f, .9f, 1); sr.rectLine(ox + .2f * sz, oy + .12f * sz, ox + .72f * sz, oy + .5f * sz, .09f * sz); sr.rectLine(ox + .8f * sz, oy + .12f * sz, ox + .28f * sz, oy + .5f * sz, .09f * sz);
                circ(.5f, .55f, .3f, 1f, .82f, .15f); r(.14f, .47f, .72f, .1f, .95f, .7f, .1f); r(.44f, .6f, .12f, .26f, 1f, .92f, .5f);
                break;
            case SERVER: // drei Geräte im Schrank mit grünen Lichtern
                for (int i = 0; i < 3; i++) { r(.18f, .16f + i * .24f, .64f, .19f, .88f, .91f, .95f); r(.24f, .22f + i * .24f, .07f, .07f, .25f, .85f, .4f); r(.35f, .22f + i * .24f, .07f, .07f, i == 1 ? 1 : .25f, i == 1 ? .7f : .85f, i == 1 ? .15f : .4f); r(.52f, .235f + i * .24f, .24f, .04f, .4f, .45f, .52f); }
                break;
            case KOENNEN: // Pfeil nach oben über drei Stufen
                r(.14f, .14f, .2f, .16f, 1f, .85f, .3f); r(.38f, .14f, .2f, .3f, 1f, .75f, .2f); r(.62f, .14f, .2f, .44f, 1f, .62f, .15f); tri(.5f, .7f, .72f, .92f, .94f, .7f, 1f, 1f, 1f); r(.66f, .6f, .12f, .12f, 1f, 1f, 1f);
                break;
            case FIRMA: // Fabrik mit Sägezahndach
                r(.14f, .18f, .72f, .3f, .92f, .94f, .96f); for (int i = 0; i < 3; i++) { r(.14f + i * .24f, .48f, .12f, .16f, .92f, .94f, .96f); r(.2f + i * .24f, .26f, .1f, .12f, .15f, .35f, .6f); } r(.74f, .48f, .1f, .34f, 1, .7f, .3f); break;
            case POLITIK: // weisses Kreuz über der Urne
                r(.43f, .5f, .14f, .38f, 1, 1, 1); r(.31f, .62f, .38f, .14f, 1, 1, 1); r(.18f, .14f, .64f, .26f, 1, .85f, .4f); r(.36f, .34f, .28f, .05f, .3f, .1f, .1f); break;
            case OEV: // Zug von vorn
                r(.26f, .26f, .48f, .6f, .95f, .96f, .98f); r(.32f, .52f, .36f, .22f, .16f, .28f, .42f); r(.32f, .34f, .1f, .1f, 1, .85f, .3f); r(.58f, .34f, .1f, .1f, 1, .85f, .3f); r(.4f, .78f, .2f, .05f, 1, .85f, .3f); r(.2f, .14f, .6f, .06f, .85f, .88f, .92f); r(.3f, .2f, .08f, .06f, .85f, .88f, .92f); r(.62f, .2f, .08f, .06f, .85f, .88f, .92f); break;
            case ANLASS: // Kalender mit Konfetti
                r(.18f, .16f, .64f, .6f, .97f, .97f, .97f); r(.18f, .64f, .64f, .16f, 1, .4f, .5f); r(.3f, .74f, .07f, .14f, .3f, .3f, .36f); r(.63f, .74f, .07f, .14f, .3f, .3f, .36f); r(.28f, .46f, .1f, .1f, 1, .75f, .2f); r(.46f, .34f, .1f, .1f, .3f, .65f, 1); r(.62f, .48f, .1f, .1f, .4f, .8f, .4f); r(.3f, .24f, .1f, .1f, .8f, .4f, .9f); r(.6f, .24f, .1f, .1f, 1, .4f, .4f); break;
            case FUSSBALL:
                sr.setColor(1, 1, 1, 1); sr.circle(ox + .5f * sz, oy + .5f * sz, .33f * sz, 24); r(.42f, .42f, .16f, .16f, .1f, .1f, .12f); r(.45f, .73f, .1f, .09f, .1f, .1f, .12f); r(.19f, .52f, .08f, .1f, .1f, .1f, .12f); r(.73f, .52f, .08f, .1f, .1f, .1f, .12f); r(.29f, .23f, .1f, .08f, .1f, .1f, .12f); r(.61f, .23f, .1f, .08f, .1f, .1f, .12f); break;
            case RESTAURANT: // Gabel, Teller, Messer
                sr.setColor(1, 1, 1, 1); sr.circle(ox + .5f * sz, oy + .5f * sz, .23f * sz, 24); sr.setColor(.95f, .72f, .3f, 1); sr.circle(ox + .5f * sz, oy + .5f * sz, .14f * sz, 20); r(.14f, .18f, .05f, .42f, .92f, .94f, .96f); r(.09f, .6f, .15f, .05f, .92f, .94f, .96f); for (int i = 0; i < 3; i++) r(.09f + i * .055f, .62f, .035f, .2f, .92f, .94f, .96f); r(.8f, .18f, .05f, .3f, .92f, .94f, .96f); r(.79f, .46f, .09f, .36f, .92f, .94f, .96f); break;
            case ABENTEUER: // Bank mit Augen
                r(.14f, .52f, .72f, .1f, .72f, .46f, .24f); r(.14f, .66f, .72f, .1f, .8f, .54f, .3f); r(.12f, .36f, .76f, .1f, .8f, .54f, .3f); r(.2f, .16f, .07f, .2f, .16f, .18f, .2f); r(.73f, .16f, .07f, .2f, .16f, .18f, .2f); circ(.4f, .68f, .075f, 1, 1, 1); circ(.6f, .68f, .075f, 1, 1, 1); circ(.415f, .67f, .035f, .05f, .05f, .08f); circ(.615f, .67f, .035f, .05f, .05f, .08f); break;
            case ABENTEUER + 1: // Tresor
                r(.18f, .18f, .64f, .64f, .62f, .67f, .74f); r(.25f, .25f, .5f, .5f, .4f, .45f, .52f); circ(.5f, .5f, .15f, .95f, .78f, .25f); circ(.5f, .5f, .08f, .4f, .45f, .52f); r(.47f, .3f, .06f, .4f, .95f, .78f, .25f); r(.3f, .47f, .4f, .06f, .95f, .78f, .25f); r(.24f, .12f, .12f, .06f, .3f, .33f, .38f); r(.64f, .12f, .12f, .06f, .3f, .33f, .38f); break;
            case ABENTEUER + 2: // Kran mit Container
                r(.22f, .12f, .09f, .74f, 1, .62f, .18f); r(.12f, .76f, .76f, .08f, 1, .62f, .18f); r(.66f, .5f, .03f, .28f, .9f, .92f, .95f); r(.46f, .26f, .42f, .24f, .85f, .25f, .2f); r(.54f, .26f, .03f, .24f, 1, 1, 1); r(.66f, .26f, .03f, .24f, 1, 1, 1); r(.78f, .26f, .03f, .24f, 1, 1, 1); r(.12f, .1f, .3f, .06f, .3f, .33f, .38f); break;
            case ABENTEUER + 3: // Kugel und Mauer
                r(.3f, .62f, .03f, .3f, .9f, .92f, .95f); circ(.315f, .48f, .17f, .16f, .18f, .22f); circ(.27f, .53f, .045f, .5f, .54f, .6f); for (int i = 0; i < 4; i++) r(.58f + (i % 2) * .04f, .14f + i * .16f, .28f - i * .03f, .13f, i % 2 == 0 ? .85f : .72f, .42f, .28f); r(.46f, .6f, .1f, .09f, .85f, .42f, .28f); r(.44f, .24f, .09f, .09f, .72f, .36f, .24f); break;
            case ABENTEUER + 4: // Mensch im Wingsuit
                tri(.5f, .74f, .08f, .5f, .4f, .3f, 1, .55f, .22f); tri(.5f, .74f, .92f, .5f, .6f, .3f, 1, .55f, .22f); tri(.38f, .36f, .62f, .36f, .5f, .08f, .97f, .95f, .88f); r(.42f, .32f, .16f, .4f, .16f, .2f, .3f); circ(.5f, .8f, .1f, 1, .84f, .66f); break;
            case ABENTEUER + 5: // Ballon
                circ(.5f, .62f, .29f, .95f, .3f, .25f); r(.42f, .34f, .16f, .57f, 1, .92f, .75f); tri(.27f, .46f, .73f, .46f, .5f, .22f, .95f, .3f, .25f); tri(.43f, .4f, .57f, .4f, .5f, .22f, 1, .92f, .75f); r(.41f, .08f, .18f, .13f, .66f, .43f, .22f); break;
            case ABENTEUER + 6: // Schatzkarte
                r(.14f, .18f, .72f, .64f, .93f, .84f, .63f); r(.14f, .18f, .72f, .12f, .6f, .78f, .85f); r(.24f, .56f, .14f, .14f, .7f, .48f, .36f); r(.44f, .6f, .1f, .08f, .7f, .48f, .36f); sr.setColor(.78f, .16f, .1f, 1); sr.rectLine(ox + .56f * sz, oy + .36f * sz, ox + .76f * sz, oy + .56f * sz, .06f * sz); sr.rectLine(ox + .76f * sz, oy + .36f * sz, ox + .56f * sz, oy + .56f * sz, .06f * sz); for (int i = 0; i < 3; i++) r(.26f + i * .1f, .38f + i * .03f, .05f, .03f, .55f, .24f, .12f); break;
            case ABENTEUER + 7: // Kamera
                r(.12f, .24f, .76f, .46f, .16f, .18f, .24f); r(.34f, .68f, .32f, .12f, .16f, .18f, .24f); circ(.5f, .47f, .18f, .85f, .88f, .92f); circ(.5f, .47f, .13f, .2f, .4f, .65f); circ(.45f, .52f, .04f, 1, 1, 1); r(.74f, .58f, .08f, .06f, 1, .85f, .3f); break;
            case HAUSTIER: // Pfote
                sr.setColor(1, .93f, .82f, 1); sr.circle(ox + .5f * sz, oy + .36f * sz, .19f * sz, 20); sr.circle(ox + .25f * sz, oy + .53f * sz, .085f * sz, 14); sr.circle(ox + .41f * sz, oy + .7f * sz, .09f * sz, 14); sr.circle(ox + .59f * sz, oy + .7f * sz, .09f * sz, 14); sr.circle(ox + .75f * sz, oy + .53f * sz, .085f * sz, 14); break;
            case GESTEN: // winkende Hand
                r(.32f, .2f, .36f, .32f, 1, .84f, .66f); for (int i = 0; i < 4; i++) r(.32f + i * .095f, .5f, .075f, i == 0 || i == 3 ? .22f : .3f, 1, .84f, .66f); r(.2f, .34f, .14f, .09f, 1, .84f, .66f); r(.17f, .4f, .08f, .14f, 1, .84f, .66f); r(.8f, .62f, .04f, .2f, 1, 1, 1); r(.87f, .56f, .04f, .3f, 1, 1, 1); break;
            case FLUG: // Flugzeug von oben
                r(.44f, .12f, .12f, .76f, .08f, .13f, .25f); r(.12f, .44f, .76f, .14f, .08f, .13f, .25f); r(.3f, .16f, .4f, .1f, .08f, .13f, .25f); break;
            case EINSATZ: // Zug über den Wellen
                r(.2f, .44f, .6f, .34f, .95f, .96f, .98f); r(.28f, .58f, .18f, .12f, .15f, .3f, .45f); r(.54f, .58f, .18f, .12f, .15f, .3f, .45f); r(.2f, .44f, .6f, .07f, .9f, .2f, .18f); for (int i = 0; i < 4; i++) r(.14f + i * .19f, .2f + i % 2 * .07f, .15f, .06f, .5f, .85f, 1f); break;
            case AGENT: // Hut, Brille und Fliege
                r(.18f, .62f, .64f, .08f, .8f, .84f, .9f); r(.3f, .7f, .4f, .16f, .8f, .84f, .9f); r(.24f, .44f, .22f, .12f, .4f, .95f, .85f); r(.54f, .44f, .22f, .12f, .4f, .95f, .85f); r(.44f, .49f, .12f, .03f, .4f, .95f, .85f); r(.3f, .16f, .16f, .16f, .9f, .25f, .25f); r(.54f, .16f, .16f, .16f, .9f, .25f, .25f); r(.45f, .2f, .1f, .08f, 1, 1, 1); break;
            case WEGWEISER: // Baum aus Kästchen
                r(.12f, .42f, .2f, .16f, 1, .85f, .3f); r(.32f, .48f, .14f, .04f, 1, 1, 1); r(.44f, .22f, .04f, .56f, 1, 1, 1); for (int i = 0; i < 3; i++) { r(.46f, .2f + i * .28f, .14f, .04f, 1, 1, 1); r(.6f, .14f + i * .28f, .26f, .16f, .75f, 1, .8f); } break;
            case BOERSE: // steigender Kurs
                r(.14f, .14f, .72f, .05f, .8f, .85f, .9f); r(.14f, .14f, .05f, .72f, .8f, .85f, .9f);
                sr.setColor(.35f, 1f, .5f, 1); sr.rectLine(ox + .22f * sz, oy + .3f * sz, ox + .42f * sz, oy + .52f * sz, .07f * sz); sr.rectLine(ox + .42f * sz, oy + .52f * sz, ox + .56f * sz, oy + .42f * sz, .07f * sz); sr.rectLine(ox + .56f * sz, oy + .42f * sz, ox + .84f * sz, oy + .8f * sz, .07f * sz);
                break;
            case BATZEN: // Münze mit Pfeil hin und her
                r(.16f, .56f, .5f, .11f, 1, 1, 1); tri(.62f, .46f, .62f, .77f, .88f, .615f, 1, 1, 1); r(.36f, .3f, .5f, .11f, .3f, .2f, .05f); tri(.4f, .2f, .4f, .51f, .13f, .355f, .3f, .2f, .05f);
                break;
            case FREUNDE:
                r(0.24f, 0.56f, 0.18f, 0.18f, 1f, 0.8f, 0.6f);
                r(0.18f, 0.2f, 0.3f, 0.34f, 1f, 0.8f, 0.2f);
                r(0.58f, 0.56f, 0.18f, 0.18f, 0.6f, 0.42f, 0.3f);
                r(0.52f, 0.2f, 0.3f, 0.34f, 0.45f, 1f, 0.5f);
                break;
            case MISSION:
                r(0.24f, 0.14f, 0.52f, 0.68f, 0.55f, 0.35f, 0.12f);
                r(0.3f, 0.2f, 0.4f, 0.56f, 1f, 1f, 1f);
                r(0.38f, 0.76f, 0.24f, 0.1f, 0.6f, 0.6f, 0.65f);
                r(0.36f, 0.6f, 0.28f, 0.05f, 0.5f, 0.5f, 0.55f);
                r(0.36f, 0.48f, 0.28f, 0.05f, 0.5f, 0.5f, 0.55f);
                r(0.36f, 0.3f, 0.07f, 0.1f, 0.2f, 0.75f, 0.3f);
                r(0.4f, 0.26f, 0.2f, 0.07f, 0.2f, 0.75f, 0.3f);
                break;
            case SCHATZ:
                r(0.2f, 0.25f, 0.6f, 0.3f, 0.5f, 0.28f, 0.08f);
                r(0.18f, 0.5f, 0.64f, 0.14f, 0.65f, 0.4f, 0.1f);
                r(0.44f, 0.42f, 0.12f, 0.18f, 1f, 0.85f, 0.2f);
                r(0.2f, 0.72f, 0.2f, 0.06f, 1f, 0.85f, 0.2f);
                break;
            case EGG:
                circ(0.5f, 0.42f, 0.29f, 1, 1, 1);
                circ(0.5f, 0.61f, 0.235f, 1, 1, 1);
                circ(0.5f, 0.42f, 0.15f, 1, 0.65f, 0.08f);
                break;
            case PIZZA:
                tri(0.5f, 0.12f, 0.16f, 0.76f, 0.84f, 0.76f, 1f, 0.82f, 0.35f);
                r(0.14f, 0.74f, 0.72f, 0.12f, 0.75f, 0.45f, 0.2f);
                circ(0.4f, 0.62f, 0.07f, 0.85f, 0.2f, 0.15f); circ(0.62f, 0.6f, 0.07f, 0.85f, 0.2f, 0.15f); circ(0.51f, 0.4f, 0.07f, 0.85f, 0.2f, 0.15f);
                break;
            case AUFTRAG: // Klemmbrett mit Haken und Ausrufezeichen
                r(0.18f, 0.1f, 0.64f, 0.74f, 0.45f, 0.28f, 0.1f);
                r(0.24f, 0.16f, 0.52f, 0.6f, 1f, 1f, 1f);
                r(0.36f, 0.78f, 0.28f, 0.12f, 0.75f, 0.78f, 0.84f);
                sr.setColor(0.15f, 0.65f, 0.3f, 1f);
                sr.rectLine(ox + 0.3f * sz, oy + 0.6f * sz, ox + 0.36f * sz, oy + 0.53f * sz, 0.05f * sz); sr.rectLine(ox + 0.36f * sz, oy + 0.53f * sz, ox + 0.46f * sz, oy + 0.67f * sz, 0.05f * sz);
                sr.rectLine(ox + 0.3f * sz, oy + 0.4f * sz, ox + 0.36f * sz, oy + 0.33f * sz, 0.05f * sz); sr.rectLine(ox + 0.36f * sz, oy + 0.33f * sz, ox + 0.46f * sz, oy + 0.47f * sz, 0.05f * sz);
                r(0.52f, 0.57f, 0.18f, 0.06f, 0.45f, 0.48f, 0.55f); r(0.52f, 0.37f, 0.18f, 0.06f, 0.45f, 0.48f, 0.55f); r(0.3f, 0.21f, 0.4f, 0.05f, 0.8f, 0.82f, 0.86f);
                break;
            case STORY: // Filmklappe
                r(0.14f, 0.16f, 0.72f, 0.42f, 1f, 1f, 1f); r(0.18f, 0.2f, 0.64f, 0.34f, 0.16f, 0.18f, 0.24f);
                r(0.14f, 0.62f, 0.72f, 0.16f, 0.12f, 0.13f, 0.17f);
                for (int i = 0; i < 4; i++) { tri(0.16f + i * 0.18f, 0.62f, 0.25f + i * 0.18f, 0.62f, 0.3f + i * 0.18f, 0.78f, 1f, 1f, 1f); tri(0.16f + i * 0.18f, 0.62f, 0.3f + i * 0.18f, 0.78f, 0.21f + i * 0.18f, 0.78f, 1f, 1f, 1f); }
                tri(0.42f, 0.26f, 0.42f, 0.48f, 0.62f, 0.37f, 1f, 0.8f, 0.2f);
                break;
            case SPIELE: // Spielkonsole
                r(0.12f, 0.24f, 0.76f, 0.42f, 1f, 1f, 1f); r(0.08f, 0.3f, 0.84f, 0.26f, 1f, 1f, 1f);
                r(0.2f, 0.42f, 0.2f, 0.07f, 0.2f, 0.2f, 0.28f); r(0.265f, 0.355f, 0.07f, 0.2f, 0.2f, 0.2f, 0.28f);
                circ(0.62f, 0.4f, 0.055f, 0.9f, 0.25f, 0.25f); circ(0.74f, 0.51f, 0.055f, 0.2f, 0.65f, 0.35f);
                r(0.44f, 0.66f, 0.12f, 0.12f, 0.8f, 0.82f, 0.88f);
                break;
            case DISKETTE:
                r(0.18f, 0.16f, 0.64f, 0.68f, 1f, 1f, 1f); r(0.74f, 0.76f, 0.08f, 0.08f, 0.2f, 0.55f, 0.3f);
                r(0.32f, 0.58f, 0.34f, 0.26f, 0.35f, 0.4f, 0.48f); r(0.54f, 0.62f, 0.08f, 0.18f, 1f, 1f, 1f);
                r(0.28f, 0.16f, 0.44f, 0.3f, 0.75f, 0.85f, 0.78f); r(0.34f, 0.34f, 0.32f, 0.04f, 0.35f, 0.4f, 0.48f); r(0.34f, 0.25f, 0.32f, 0.04f, 0.35f, 0.4f, 0.48f);
                break;
            case SPIEL: // Tram
                r(0.08f, 0.16f, 0.84f, 0.05f, 0.2f, 0.2f, 0.22f);
                r(0.1f, 0.26f, 0.8f, 0.4f, 0.85f, 0.15f, 0.17f); r(0.14f, 0.66f, 0.72f, 0.06f, 0.95f, 0.93f, 0.88f);
                for (int i = 0; i < 4; i++) r(0.15f + i * 0.185f, 0.44f, 0.14f, 0.16f, 0.65f, 0.88f, 0.95f);
                r(0.1f, 0.33f, 0.8f, 0.04f, 1f, 1f, 1f); r(0.2f, 0.2f, 0.14f, 0.08f, 0.15f, 0.15f, 0.17f); r(0.66f, 0.2f, 0.14f, 0.08f, 0.15f, 0.15f, 0.17f);
                r(0.48f, 0.72f, 0.04f, 0.1f, 0.2f, 0.2f, 0.22f); r(0.36f, 0.82f, 0.28f, 0.04f, 0.2f, 0.2f, 0.22f);
                break;
            case SPIEL + 1: // Kisten
                kiste(0.1f, 0.12f, 0.23f, 0.67f, 0.79f); kiste(0.38f, 0.12f, 0.9f, 0.71f, 0.23f); kiste(0.66f, 0.12f, 0.79f, 0.26f, 0.25f);
                kiste(0.38f, 0.4f, 0.55f, 0.37f, 0.76f); kiste(0.66f, 0.4f, 0.33f, 0.66f, 0.29f); kiste(0.66f, 0.68f, 0.85f, 0.47f, 0.17f);
                break;
            case SPIEL + 2: // Abrissbirne vor Mauer
                for (int yy = 0; yy < 4; yy++) for (int xx = 0; xx < 2; xx++) r(0.52f + xx * 0.21f + (yy & 1) * 0.04f, 0.14f + yy * 0.18f, 0.19f, 0.16f, 0.78f, 0.36f, 0.26f);
                sr.setColor(0.95f, 0.75f, 0.2f, 1f); sr.rectLine(ox + 0.1f * sz, oy + 0.9f * sz, ox + 0.36f * sz, oy + 0.5f * sz, 0.05f * sz);
                circ(0.38f, 0.4f, 0.2f, 0.08f, 0.1f, 0.13f); circ(0.38f, 0.4f, 0.165f, 0.72f, 0.77f, 0.83f); circ(0.32f, 0.46f, 0.045f, 1f, 1f, 1f);
                break;
            case SPIEL + 3: // Notenstapel
                for (int i = 0; i < 4; i++) { r(0.12f, 0.16f + i * 0.1f, 0.76f, 0.08f, i % 2 == 0 ? 0.2f : 0.3f, i % 2 == 0 ? 0.5f : 0.68f, i % 2 == 0 ? 0.3f : 0.42f); }
                r(0.12f, 0.56f, 0.76f, 0.28f, 0.36f, 0.75f, 0.47f); r(0.17f, 0.61f, 0.66f, 0.18f, 0.25f, 0.6f, 0.36f); circ(0.5f, 0.7f, 0.09f, 0.9f, 1f, 0.85f);
                r(0.42f, 0.14f, 0.16f, 0.42f, 0.95f, 0.85f, 0.5f);
                break;
            case SPIEL + 4: // Bombe mit Zündschnur
                circ(0.46f, 0.42f, 0.3f, 0.1f, 0.11f, 0.14f); r(0.52f, 0.64f, 0.18f, 0.14f, 0.35f, 0.38f, 0.44f); circ(0.36f, 0.52f, 0.07f, 0.85f, 0.88f, 0.92f);
                sr.setColor(0.85f, 0.7f, 0.45f, 1f); sr.rectLine(ox + 0.62f * sz, oy + 0.76f * sz, ox + 0.78f * sz, oy + 0.86f * sz, 0.05f * sz);
                circ(0.82f, 0.86f, 0.08f, 1f, 0.55f, 0.1f); circ(0.82f, 0.86f, 0.04f, 1f, 0.95f, 0.5f);
                break;
            case SPIEL + 5: // Taube
                r(0.08f, 0.38f, 0.2f, 0.12f, 0.3f, 0.35f, 0.42f); r(0.2f, 0.3f, 0.44f, 0.3f, 0.6f, 0.65f, 0.73f); r(0.54f, 0.5f, 0.24f, 0.28f, 0.42f, 0.48f, 0.58f); r(0.54f, 0.46f, 0.2f, 0.1f, 0.3f, 0.65f, 0.5f);
                r(0.66f, 0.64f, 0.07f, 0.07f, 1f, 1f, 1f); r(0.78f, 0.58f, 0.12f, 0.06f, 1f, 0.65f, 0.2f);
                r(0.22f, 0.44f, 0.28f, 0.36f, 0.3f, 0.35f, 0.42f); r(0.26f, 0.7f, 0.2f, 0.06f, 0.85f, 0.88f, 0.93f); r(0.36f, 0.2f, 0.05f, 0.1f, 0.9f, 0.45f, 0.35f); r(0.48f, 0.2f, 0.05f, 0.1f, 0.9f, 0.45f, 0.35f);
                break;
            case SPIEL + 6: // Stockwerke
                stock(0.16f, 0.12f, 0.68f, 0.84f, 0.35f, 0.29f); stock(0.18f, 0.3f, 0.64f, 0.88f, 0.54f, 0.24f); stock(0.22f, 0.48f, 0.56f, 0.5f, 0.68f, 0.31f); stock(0.34f, 0.72f, 0.52f, 0.25f, 0.5f, 0.75f);
                r(0.58f, 0.86f, 0.04f, 0.1f, 0.15f, 0.17f, 0.2f);
                break;
            case SPIEL + 7: // Münzen im Raster
                r(0.1f, 0.12f, 0.8f, 0.76f, 0.18f, 0.5f, 0.55f);
                for (int yy = 0; yy < 3; yy++) for (int xx = 0; xx < 3; xx++) {
                    int k = "120112011".charAt(yy * 3 + xx) - '0';
                    circ(0.24f + xx * 0.26f, 0.25f + yy * 0.25f, 0.1f, k == 0 ? 0.08f : k == 1 ? 1f : 0.63f, k == 0 ? 0.2f : k == 1 ? 0.77f : 0.31f, k == 0 ? 0.25f : k == 1 ? 0.18f : 0.82f);
                }
                break;
            case SPIEL + 8:
                circ(0.5f, 0.42f, 0.32f, 0.1f, 0.16f, 0.25f); circ(0.5f, 0.61f, 0.26f, 0.1f, 0.16f, 0.25f);
                circ(0.5f, 0.42f, 0.28f, 1, 1, 0.95f); circ(0.5f, 0.61f, 0.22f, 1, 1, 0.95f); circ(0.5f, 0.42f, 0.14f, 1, 0.65f, 0.08f);
                break;
            case SPIEL + 9: // Wanderer grüsst
                r(0f, 0.08f, 1f, 0.26f, 0.38f, 0.62f, 0.3f); r(0.36f, 0.08f, 0.34f, 0.26f, 0.84f, 0.74f, 0.54f);
                r(0.4f, 0.16f, 0.08f, 0.24f, 0.25f, 0.3f, 0.4f); r(0.54f, 0.16f, 0.08f, 0.24f, 0.25f, 0.3f, 0.4f);
                r(0.36f, 0.38f, 0.3f, 0.26f, 0.85f, 0.2f, 0.18f); r(0.41f, 0.64f, 0.2f, 0.18f, 0.94f, 0.78f, 0.62f); r(0.36f, 0.78f, 0.3f, 0.05f, 0.45f, 0.3f, 0.16f); r(0.42f, 0.82f, 0.18f, 0.08f, 0.45f, 0.3f, 0.16f);
                r(0.66f, 0.6f, 0.07f, 0.24f, 0.94f, 0.78f, 0.62f); r(0.74f, 0.74f, 0.24f, 0.18f, 1f, 1f, 1f); r(0.79f, 0.82f, 0.03f, 0.03f, 0.1f, 0.1f, 0.1f); r(0.85f, 0.82f, 0.03f, 0.03f, 0.1f, 0.1f, 0.1f); r(0.91f, 0.82f, 0.03f, 0.03f, 0.1f, 0.1f, 0.1f);
                break;
            case CASINO:
                r(0.2f, 0.25f, 0.34f, 0.5f, 1f, 1f, 1f);
                r(0.28f, 0.58f, 0.1f, 0.1f, 0.85f, 0.15f, 0.15f);
                r(0.5f, 0.3f, 0.3f, 0.45f, 0.95f, 0.95f, 0.8f);
                r(0.58f, 0.46f, 0.14f, 0.14f, 0.1f, 0.1f, 0.1f);
                break;
            case BANK:
                r(0.22f, 0.22f, 0.56f, 0.56f, 1f, 0.85f, 0.25f);
                r(0.44f, 0.3f, 0.12f, 0.4f, 0.6f, 0.45f, 0.05f);
                r(0.36f, 0.6f, 0.28f, 0.08f, 0.6f, 0.45f, 0.05f);
                r(0.36f, 0.32f, 0.28f, 0.08f, 0.6f, 0.45f, 0.05f);
                break;
            case WETTER:
                r(0.52f, 0.52f, 0.28f, 0.28f, 1f, 0.85f, 0.2f);
                r(0.2f, 0.28f, 0.55f, 0.2f, 1f, 1f, 1f);
                r(0.3f, 0.42f, 0.3f, 0.16f, 1f, 1f, 1f);
                break;
            case KAMERA:
                r(0.2f, 0.25f, 0.6f, 0.4f, 0.9f, 0.9f, 0.95f);
                r(0.32f, 0.6f, 0.2f, 0.1f, 0.9f, 0.9f, 0.95f);
                r(0.4f, 0.32f, 0.24f, 0.26f, 0.15f, 0.15f, 0.2f);
                r(0.46f, 0.38f, 0.12f, 0.14f, 0.4f, 0.6f, 0.9f);
                break;
            case TAXI:
                r(0.36f, 0.62f, 0.28f, 0.12f, 1f, 1f, 1f);
                r(0.2f, 0.3f, 0.6f, 0.3f, 1f, 1f, 0.9f);
                r(0.2f, 0.42f, 0.6f, 0.06f, 0.1f, 0.1f, 0.1f);
                r(0.28f, 0.24f, 0.12f, 0.1f, 0.1f, 0.1f, 0.1f);
                r(0.6f, 0.24f, 0.12f, 0.1f, 0.1f, 0.1f, 0.1f);
                break;
            case ANWALT:
                r(0.46f, 0.22f, 0.08f, 0.5f, 1f, 1f, 1f);
                r(0.2f, 0.66f, 0.6f, 0.07f, 1f, 1f, 1f);
                r(0.2f, 0.46f, 0.18f, 0.06f, 1f, 1f, 1f);
                r(0.62f, 0.46f, 0.18f, 0.06f, 1f, 1f, 1f);
                r(0.34f, 0.2f, 0.32f, 0.07f, 1f, 1f, 1f);
                break;
            case AKT:
                r(0.3f, 0.5f, 0.4f, 0.28f, 1f, 0.85f, 0.2f);
                r(0.44f, 0.3f, 0.12f, 0.2f, 1f, 0.85f, 0.2f);
                r(0.32f, 0.2f, 0.36f, 0.1f, 1f, 0.85f, 0.2f);
                r(0.2f, 0.56f, 0.1f, 0.14f, 1f, 0.85f, 0.2f);
                r(0.7f, 0.56f, 0.1f, 0.14f, 1f, 0.85f, 0.2f);
                break;
            case AUFGABEN:
                for (int i = 0; i < 3; i++) {
                    r(0.2f, 0.25f + i * 0.2f, 0.12f, 0.12f, 1f, 1f, 1f);
                    r(0.4f, 0.28f + i * 0.2f, 0.4f, 0.06f, 1f, 1f, 1f);
                }
                break;
            case CHEATS:
                r(0.26f, 0.38f, 0.48f, 0.38f, 1f, 1f, 1f);
                r(0.34f, 0.24f, 0.32f, 0.16f, 1f, 1f, 1f);
                r(0.34f, 0.5f, 0.12f, 0.12f, 0.1f, 0.1f, 0.1f);
                r(0.54f, 0.5f, 0.12f, 0.12f, 0.1f, 0.1f, 0.1f);
                break;
            case TASTATUR:
                for (int a = 0; a < 3; a++) for (int c = 0; c < 3; c++)
                    r(0.22f + c * 0.2f, 0.2f + a * 0.2f, 0.14f, 0.14f, 1f, 1f, 1f);
                break;
            case NOTIZEN:
                r(0.24f, 0.18f, 0.52f, 0.64f, 1f, 1f, 0.85f);
                for (int i = 0; i < 4; i++) r(0.32f, 0.28f + i * 0.12f, 0.36f, 0.04f, 0.3f, 0.3f, 0.35f);
                break;
            case STATISTIK:
                r(0.22f, 0.2f, 0.14f, 0.2f, 1f, 1f, 1f);
                r(0.43f, 0.2f, 0.14f, 0.38f, 1f, 1f, 1f);
                r(0.64f, 0.2f, 0.14f, 0.55f, 1f, 1f, 1f);
                break;
            case MAP + 0: // Waffenladen: Pistole
                r(0.12f, 0.52f, 0.76f, 0.2f, 1f, 1f, 1f);
                r(0.18f, 0.18f, 0.24f, 0.36f, 1f, 1f, 1f);
                if (!sm) r(0.42f, 0.4f, 0.14f, 0.14f, 1f, 1f, 1f);
                break;
            case MAP + 1: // Autohaus
                car(1f, 1f, 1f, sm);
                break;
            case MAP + 14: // Luxus: goldenes Auto + Krone
                car(1f, 0.85f, 0.2f, sm);
                r(0.3f, 0.76f, 0.4f, 0.1f, 1f, 0.85f, 0.2f);
                if (!sm) { r(0.3f, 0.84f, 0.08f, 0.08f, 1f, 0.85f, 0.2f); r(0.46f, 0.84f, 0.08f, 0.08f, 1f, 0.85f, 0.2f); r(0.62f, 0.84f, 0.08f, 0.08f, 1f, 0.85f, 0.2f); }
                break;
            case MAP + 2: // Spital: Kreuz
                r(0.38f, 0.14f, 0.24f, 0.72f, 1f, 1f, 1f);
                r(0.14f, 0.38f, 0.72f, 0.24f, 1f, 1f, 1f);
                break;
            case MAP + 3: // Polizei: Abzeichen
                tri(0.5f, 0.9f, 0.1f, 0.3f, 0.9f, 0.3f, 1f, 1f, 1f);
                tri(0.5f, 0.1f, 0.1f, 0.7f, 0.9f, 0.7f, 1f, 1f, 1f);
                if (!sm) circ(0.5f, 0.5f, 0.12f, 0.15f, 0.25f, 0.9f);
                break;
            case MAP + 4: // Kleider: T-Shirt
                r(0.28f, 0.16f, 0.44f, 0.56f, 1f, 1f, 1f);
                r(0.1f, 0.5f, 0.8f, 0.2f, 1f, 1f, 1f);
                r(0.1f, 0.4f, 0.16f, 0.12f, 1f, 1f, 1f);
                r(0.74f, 0.4f, 0.16f, 0.12f, 1f, 1f, 1f);
                if (!sm) r(0.42f, 0.66f, 0.16f, 0.06f, 0.9f, 0.3f, 0.7f);
                break;
            case MAP + 21: // Geschäft (Einnahmen): Ladenfront mit gestreiftem Vordach
                r(0.18f, 0.14f, 0.64f, 0.4f, 1f, 1f, 1f);
                for (int i = 0; i < 4; i++) r(0.12f + i * 0.19f, 0.56f, 0.19f, 0.2f, (i & 1) == 0 ? 0.85f : 1f, (i & 1) == 0 ? 0.2f : 1f, (i & 1) == 0 ? 0.2f : 1f);
                if (!sm) { r(0.26f, 0.14f, 0.16f, 0.26f, 0.35f, 0.3f, 0.1f); r(0.5f, 0.26f, 0.24f, 0.18f, 0.55f, 0.8f, 1f); }
                break;
            case MAP + 5: // Bank: Muenze
                circ(0.5f, 0.5f, 0.38f, 1f, 0.9f, 0.3f);
                if (!sm) { circ(0.5f, 0.5f, 0.27f, 0.8f, 0.62f, 0.1f); r(0.44f, 0.3f, 0.12f, 0.4f, 1f, 0.9f, 0.3f); } else r(0.44f, 0.3f, 0.12f, 0.4f, 0.8f, 0.62f, 0.1f);
                break;
            case MAP + 6: // Tankstelle: Zapfsaeule
                r(0.2f, 0.12f, 0.4f, 0.76f, 1f, 1f, 1f);
                r(0.28f, 0.54f, 0.24f, 0.22f, 0.3f, 0.3f, 0.3f);
                r(0.6f, 0.52f, 0.14f, 0.07f, 1f, 1f, 1f);
                r(0.74f, 0.2f, 0.08f, 0.4f, 1f, 1f, 1f);
                break;
            case MAP + 7: // Flughafen: Kontrollturm
                r(0.42f, 0.1f, 0.16f, 0.5f, 1f, 1f, 1f);
                r(0.26f, 0.6f, 0.48f, 0.2f, 1f, 1f, 1f);
                r(0.3f, 0.64f, 0.4f, 0.1f, 0.3f, 0.7f, 0.9f);
                r(0.46f, 0.8f, 0.08f, 0.1f, 1f, 1f, 1f);
                r(0.2f, 0.1f, 0.6f, 0.06f, 1f, 1f, 1f);
                break;
            case MAP + 17: // Flugzeughaendler: Flugzeug
                r(0.1f, 0.44f, 0.8f, 0.12f, 1f, 1f, 1f);
                tri(0.4f, 0.56f, 0.64f, 0.56f, 0.32f, 0.9f, 1f, 1f, 1f);
                tri(0.4f, 0.44f, 0.64f, 0.44f, 0.32f, 0.1f, 1f, 1f, 1f);
                tri(0.1f, 0.56f, 0.28f, 0.56f, 0.1f, 0.72f, 1f, 1f, 1f);
                tri(0.1f, 0.44f, 0.28f, 0.44f, 0.1f, 0.28f, 1f, 1f, 1f);
                break;
            case MAP + 8: // Mein Haus
                r(0.24f, 0.16f, 0.52f, 0.38f, 1f, 1f, 1f);
                tri(0.1f, 0.52f, 0.9f, 0.52f, 0.5f, 0.88f, 1f, 1f, 1f);
                r(0.44f, 0.16f, 0.12f, 0.22f, 0.25f, 0.45f, 0.25f);
                break;
            case MAP + 20: // Haus zu kaufen: kleines Haus mit Verkaufsschild
                r(0.12f, 0.16f, 0.4f, 0.3f, 1f, 1f, 1f);
                tri(0.04f, 0.44f, 0.6f, 0.44f, 0.32f, 0.72f, 1f, 1f, 1f);
                r(0.72f, 0.12f, 0.06f, 0.5f, 1f, 1f, 1f);
                r(0.58f, 0.5f, 0.34f, 0.26f, 0.95f, 0.8f, 0.2f);
                if (!sm) r(0.66f, 0.6f, 0.18f, 0.06f, 0.3f, 0.25f, 0.05f);
                break;
            case MAP + 9: // Autoverwertung: Presse ueber Auto
                r(0.12f, 0.16f, 0.76f, 0.16f, 1f, 1f, 1f);
                r(0.28f, 0.32f, 0.44f, 0.14f, 0.85f, 0.85f, 0.85f);
                r(0.1f, 0.6f, 0.8f, 0.14f, 1f, 1f, 1f);
                r(0.44f, 0.74f, 0.12f, 0.16f, 1f, 1f, 1f);
                break;
            case MAP + 10: // Basketball
                circ(0.5f, 0.5f, 0.38f, 1f, 1f, 1f);
                r(0.12f, 0.47f, 0.76f, 0.06f, 0.3f, 0.15f, 0.05f);
                r(0.47f, 0.12f, 0.06f, 0.76f, 0.3f, 0.15f, 0.05f);
                break;
            case MAP + 11: // Bowling: Pin
                circ(0.5f, 0.78f, 0.12f, 1f, 1f, 1f);
                r(0.43f, 0.5f, 0.14f, 0.2f, 1f, 1f, 1f);
                circ(0.5f, 0.32f, 0.24f, 1f, 1f, 1f);
                if (!sm) r(0.4f, 0.5f, 0.2f, 0.05f, 0.9f, 0.2f, 0.2f);
                break;
            case MAP + 22: // Spritzwerk: Spraydose mit Farbwolke
                r(0.3f, 0.12f, 0.3f, 0.5f, 1f, 1f, 1f);
                r(0.38f, 0.62f, 0.14f, 0.1f, 1f, 1f, 1f);
                if (!sm) r(0.3f, 0.3f, 0.3f, 0.12f, 0.55f, 0.3f, 0.8f);
                circ(0.68f, 0.74f, 0.08f, 1f, 1f, 1f); circ(0.8f, 0.62f, 0.07f, 1f, 1f, 1f); circ(0.8f, 0.84f, 0.06f, 1f, 1f, 1f);
                break;
            case MAP + 12: // Tuning: Schraubenschluessel
                wrench();
                break;
            case MAP + 13: // Schiessstand: Zielscheibe
                circ(0.5f, 0.5f, 0.4f, 1f, 1f, 1f);
                circ(0.5f, 0.5f, 0.28f, 0.8f, 0.1f, 0.1f);
                circ(0.5f, 0.5f, 0.15f, 1f, 1f, 1f);
                if (!sm) circ(0.5f, 0.5f, 0.06f, 0.8f, 0.1f, 0.1f);
                break;
            case MAP + 15: // Toeff: Motorrad
                circ(0.24f, 0.3f, 0.16f, 1f, 1f, 1f);
                circ(0.78f, 0.3f, 0.16f, 1f, 1f, 1f);
                if (!sm) { circ(0.24f, 0.3f, 0.07f, 0.2f, 0.2f, 0.2f); circ(0.78f, 0.3f, 0.07f, 0.2f, 0.2f, 0.2f); }
                r(0.24f, 0.4f, 0.4f, 0.12f, 1f, 1f, 1f);
                r(0.4f, 0.5f, 0.24f, 0.14f, 1f, 1f, 1f);
                sr.setColor(1f, 1f, 1f, 1f);
                sr.rectLine(ox + 0.62f * sz, oy + 0.46f * sz, ox + 0.78f * sz, oy + 0.3f * sz, 0.07f * sz);
                r(0.6f, 0.62f, 0.22f, 0.06f, 1f, 1f, 1f);
                break;
            case MAP + 16: // Boote: Segelboot
                tri(0.08f, 0.38f, 0.92f, 0.38f, 0.76f, 0.16f, 1f, 1f, 1f);
                tri(0.08f, 0.38f, 0.76f, 0.16f, 0.24f, 0.16f, 1f, 1f, 1f);
                tri(0.5f, 0.88f, 0.5f, 0.44f, 0.84f, 0.44f, 1f, 1f, 1f);
                r(0.46f, 0.42f, 0.05f, 0.46f, 1f, 1f, 1f);
                break;
            case MAP + 18: // Wahrzeichen: Stern
                star(1f, 1f, 1f);
                break;
            case MAP + 19: // Sprungschanze: Keil
                tri(0.08f, 0.2f, 0.92f, 0.2f, 0.92f, 0.78f, 1f, 1f, 1f);
                if (!sm) { tri(0.5f, 0.2f, 0.68f, 0.2f, 0.68f, 0.5f, 0.15f, 0.15f, 0.15f); tri(0.78f, 0.2f, 0.92f, 0.2f, 0.92f, 0.62f, 0.15f, 0.15f, 0.15f); }
                break;
            case MAP + 24: // Casino: Spielkarte und Würfel
                r(0.14f, 0.22f, 0.36f, 0.54f, 1f, 1f, 1f);
                if (!sm) r(0.24f, 0.54f, 0.14f, 0.14f, 0.85f, 0.15f, 0.15f);
                r(0.5f, 0.16f, 0.36f, 0.36f, 0.95f, 0.95f, 0.8f);
                r(0.58f, 0.24f, 0.08f, 0.08f, 0.1f, 0.1f, 0.1f); r(0.7f, 0.36f, 0.08f, 0.08f, 0.1f, 0.1f, 0.1f);
                break;
            case MAP + 25: // Zombie-Labor: Totenkopf
                circ(0.5f, 0.58f, 0.3f, 1f, 1f, 1f);
                r(0.32f, 0.16f, 0.36f, 0.24f, 1f, 1f, 1f);
                circ(0.38f, 0.58f, 0.09f, 0.15f, 0.3f, 0.1f); circ(0.62f, 0.58f, 0.09f, 0.15f, 0.3f, 0.1f);
                if (!sm) { r(0.4f, 0.16f, 0.05f, 0.12f, 0.15f, 0.3f, 0.1f); r(0.55f, 0.16f, 0.05f, 0.12f, 0.15f, 0.3f, 0.1f); }
                break;
            case MAP + 26: // Stunt-Rampe: Keil mit Stern darüber
                tri(0.08f, 0.14f, 0.7f, 0.14f, 0.7f, 0.5f, 1f, 1f, 1f);
                tri(0.78f, 0.9f, 0.68f, 0.66f, 0.92f, 0.72f, 1f, 1f, 1f);
                tri(0.62f, 0.76f, 0.9f, 0.82f, 0.76f, 0.6f, 1f, 1f, 1f);
                break;
            case MAP + 27: // Essen: Gabel und Messer
                for (int i = 0; i < 3; i++) r(0.2f + i * 0.09f, 0.6f, 0.05f, 0.3f, 1f, 1f, 1f);
                r(0.2f, 0.54f, 0.23f, 0.1f, 1f, 1f, 1f); r(0.28f, 0.1f, 0.07f, 0.48f, 1f, 1f, 1f);
                r(0.62f, 0.1f, 0.08f, 0.8f, 1f, 1f, 1f); tri(0.7f, 0.9f, 0.7f, 0.45f, 0.84f, 0.5f, 1f, 1f, 1f);
                break;
            case MAP + 28: // Raketenplatz: Rakete mit Flamme
                tri(0.36f, 0.68f, 0.64f, 0.68f, 0.5f, 0.95f, 1f, 1f, 1f); r(0.36f, 0.3f, 0.28f, 0.38f, 1f, 1f, 1f);
                tri(0.2f, 0.24f, 0.36f, 0.24f, 0.36f, 0.5f, 1f, 0.3f, 0.25f); tri(0.8f, 0.24f, 0.64f, 0.24f, 0.64f, 0.5f, 1f, 0.3f, 0.25f);
                tri(0.4f, 0.28f, 0.6f, 0.28f, 0.5f, 0.06f, 1f, 0.75f, 0.2f); r(0.44f, 0.52f, 0.12f, 0.12f, 0.2f, 0.5f, 0.8f);
                break;
            case MAP + 29: // Minigolf: Fahne im Loch und Ball
                r(0.46f, 0.18f, 0.06f, 0.72f, 1f, 1f, 1f); tri(0.52f, 0.9f, 0.52f, 0.58f, 0.86f, 0.74f, 1f, 0.35f, 0.3f);
                r(0.25f, 0.12f, 0.5f, 0.08f, 0.1f, 0.3f, 0.15f); r(0.18f, 0.2f, 0.14f, 0.14f, 1f, 1f, 1f);
                break;
            case MAP + 30: // Angelplatz: Fisch
                tri(0.12f, 0.5f, 0.46f, 0.76f, 0.46f, 0.24f, 1f, 1f, 1f); tri(0.46f, 0.76f, 0.74f, 0.5f, 0.46f, 0.24f, 1f, 1f, 1f);
                tri(0.66f, 0.5f, 0.92f, 0.72f, 0.92f, 0.28f, 1f, 1f, 1f); r(0.28f, 0.52f, 0.07f, 0.07f, 0.1f, 0.2f, 0.4f);
                break;
            case MAP + 31: // U-Boot: Rumpf, Turm und Bullauge
                r(0.2f, 0.28f, 0.56f, 0.3f, 1f, 0.82f, 0.2f); tri(0.76f, 0.58f, 0.92f, 0.43f, 0.76f, 0.28f, 1f, 0.82f, 0.2f);
                tri(0.2f, 0.43f, 0.06f, 0.6f, 0.06f, 0.26f, 1f, 0.35f, 0.3f); r(0.4f, 0.58f, 0.2f, 0.16f, 1f, 0.82f, 0.2f); r(0.48f, 0.74f, 0.05f, 0.16f, 1f, 1f, 1f);
                r(0.32f, 0.38f, 0.1f, 0.1f, 0.1f, 0.3f, 0.5f); r(0.54f, 0.38f, 0.1f, 0.1f, 0.1f, 0.3f, 0.5f);
                break;
            case MAP + 32: // Ski: zwei gekreuzte Ski und eine Schneeflocke
                tri(0.12f, 0.16f, 0.24f, 0.1f, 0.84f, 0.8f, 1f, 1f, 1f); tri(0.12f, 0.16f, 0.84f, 0.8f, 0.74f, 0.88f, 1f, 1f, 1f);
                tri(0.88f, 0.16f, 0.76f, 0.1f, 0.16f, 0.8f, 0.85f, 0.2f, 0.2f); tri(0.88f, 0.16f, 0.16f, 0.8f, 0.26f, 0.88f, 0.85f, 0.2f, 0.2f);
                break;
            case MAP + 33: // Coiffeur: Schere
                tri(0.44f, 0.5f, 0.56f, 0.46f, 0.84f, 0.92f, 1f, 1f, 1f); tri(0.44f, 0.46f, 0.56f, 0.5f, 0.16f, 0.92f, 0.85f, 0.88f, 0.95f);
                circ(0.33f, 0.28f, 0.17f, 1f, 1f, 1f); circ(0.33f, 0.28f, 0.08f, 0.9f, 0.4f, 0.55f); circ(0.67f, 0.28f, 0.17f, 1f, 1f, 1f); circ(0.67f, 0.28f, 0.08f, 0.9f, 0.4f, 0.55f);
                break;
            case MAP + 34: // Museum: Säulen mit Giebel
                tri(0.1f, 0.68f, 0.9f, 0.68f, 0.5f, 0.92f, 1f, 1f, 1f); r(0.12f, 0.12f, 0.76f, 0.1f, 1f, 1f, 1f);
                for (int i = 0; i < 4; i++) r(0.18f + i * 0.18f, 0.24f, 0.1f, 0.4f, 1f, 1f, 1f);
                break;
            case MAP + 35: // Park: Baum
                r(0.44f, 0.1f, 0.12f, 0.35f, 0.55f, 0.35f, 0.2f); circ(0.5f, 0.68f, 0.24f, 0.75f, 1f, 0.6f); circ(0.32f, 0.52f, 0.18f, 0.75f, 1f, 0.6f); circ(0.68f, 0.52f, 0.18f, 0.75f, 1f, 0.6f);
                break;
            case MAP + 36: // Mietobjekt: Schlüssel
                circ(0.3f, 0.62f, 0.2f, 1f, 1f, 1f); circ(0.3f, 0.62f, 0.09f, 0.9f, 0.7f, 0.2f);
                r(0.42f, 0.56f, 0.46f, 0.12f, 1f, 1f, 1f); r(0.66f, 0.38f, 0.09f, 0.2f, 1f, 1f, 1f); r(0.79f, 0.42f, 0.09f, 0.16f, 1f, 1f, 1f);
                break;
            case MAP + 23: // Strassenrennen: Zielflagge (Schachbrett) an Stange
                r(0.2f, 0.1f, 0.08f, 0.8f, 1f, 1f, 1f);
                for (int yy = 0; yy < 3; yy++) for (int xx = 0; xx < 4; xx++) {
                    boolean wh = (xx + yy) % 2 == 0;
                    r(0.28f + xx * 0.15f, 0.48f + yy * 0.14f, 0.15f, 0.14f, wh ? 1f : 0.1f, wh ? 1f : 0.1f, wh ? 1f : 0.1f);
                }
                break;
            default:
                r(0.3f, 0.3f, 0.4f, 0.4f, 1f, 1f, 1f);
        }
    }

    private static void car(float cr, float cg, float cb, boolean sm) {
        r(0.1f, 0.28f, 0.8f, 0.22f, cr, cg, cb);
        r(0.26f, 0.48f, 0.48f, 0.18f, cr * 0.9f, cg * 0.95f, cb);
        r(0.18f, 0.18f, 0.18f, 0.16f, 0.1f, 0.1f, 0.1f);
        r(0.64f, 0.18f, 0.18f, 0.16f, 0.1f, 0.1f, 0.1f);
    }

    private static void kiste(float x, float y, float cr, float cg, float cb) {
        r(x, y, 0.26f, 0.26f, cr * 0.45f, cg * 0.45f, cb * 0.45f); r(x + 0.02f, y + 0.02f, 0.22f, 0.22f, cr, cg, cb); r(x + 0.06f, y + 0.06f, 0.14f, 0.14f, cr * 0.75f, cg * 0.75f, cb * 0.75f);
    }
    private static void stock(float x, float y, float w, float cr, float cg, float cb) {
        r(x, y, w, 0.17f, 0.12f, 0.14f, 0.18f); r(x + 0.015f, y + 0.015f, w - 0.03f, 0.14f, cr, cg, cb);
        for (float f = x + 0.06f; f < x + w - 0.1f; f += 0.14f) r(f, y + 0.045f, 0.08f, 0.08f, 1f, 0.92f, 0.65f);
    }

    private static void wrench() {
        sr.setColor(1f, 1f, 1f, 1f);
        sr.rectLine(ox + 0.22f * sz, oy + 0.22f * sz, ox + 0.62f * sz, oy + 0.62f * sz, 0.16f * sz);
        circ(0.7f, 0.7f, 0.2f, 1f, 1f, 1f);
        circ(0.78f, 0.78f, 0.09f, 0.15f, 0.15f, 0.15f);
    }
}
