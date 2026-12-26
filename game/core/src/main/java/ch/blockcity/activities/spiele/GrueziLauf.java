package ch.blockcity.activities.spiele;

import java.util.ArrayList;

/**
 * GRÜEZI LAUF: Auf dem Wanderweg grüsst man sich. Drei Spuren, Kühe zum Überspringen, einzelne Leute und Gruppen. Unterwegs
 * wandere ich durch vier Landesteile, und in jedem grüsst man anders. Die Idee stammt vom Handyspiel Grüezi Run, Bild und Regeln sind von mir.
 */
final class GrueziLauf extends Spiel {
    static final int MENSCH = 0, GRUPPE = 1, KUH = 2, STEIN = 3, SCHOGGI = 4, HERZ = 5;
    static final String[] LAND = {"DEUTSCHSCHWEIZ", "ROMANDIE", "TESSIN", "GRAUBÜNDEN"}, EINER = {"GRÜEZI", "BONJOUR", "BUONGIORNO", "ALLEGRA"}, ALLE = {"GRÜEZI MITENAND", "BONJOUR TOUT LE MONDE", "BUONGIORNO A TUTTI", "ALLEGRA INSEMBEL"};
    static final float NAH = 1.4f, WEIT = 13, LAND_M = 350;
    /** art, Spur 0 bis 2, Abstand in Metern, gegrüsst, Aussehen. */
    static final class Ding { int art, spur, aussehen; float d; boolean fertig; float froh; }
    final ArrayList<Ding> weg = new ArrayList<>();
    float strecke, tempo, x, sprung = -1, stolpert, naechstes, gruss, unwillig;
    int spur, herzen, serie, schoggi; boolean gruppe; String blase = "", ruf = ""; float rufT;
    final float[] knopfE = new float[4], knopfA = new float[4];
    private float sx, sy; private int finger = -1; private boolean gewischt;

    @Override String id() { return "gruezi"; }
    @Override public String titel() { return "GRÜEZI LAUF"; }
    @Override String[] anleitung() { return new String[]{"AUF DEM WANDERWEG GRÜSST MAN SICH. IMMER.", "TIPPEN: EINE PERSON GRÜSSEN. KNOPF RECHTS ODER WISCH NACH UNTEN: GRUPPE GRÜSSEN.", "WISCHEN: SPUR WECHSELN. NACH OBEN: ÜBER KÜHE UND STEINE SPRINGEN.", "WER NICHT GRÜSST, VERLIERT EIN HERZ. DREI, DANN GEHST DU HEIM."}; }
    @Override boolean breit() { return true; }
    @Override void masse(float b) { super.masse(b); setze(knopfE, 3, 3, b * .3f, 15); setze(knopfA, b * .7f - 3, 3, b * .3f, 15); }
    int land() { return (int) (strecke / LAND_M) % 4; }
    @Override int stufe() { return 1 + (int) (strecke / LAND_M); }

    @Override void neu() {
        punkte = 0; aus = false; weg.clear(); strecke = 0; tempo = 7; x = 0; spur = 1; sprung = -1; stolpert = 0; naechstes = 9; gruss = 0; herzen = 3; serie = schoggi = bonus = 0; ruf = ""; rufT = 0; unwillig = 0;
    }
    private void dazu(int art, int sp, float d) { Ding k = new Ding(); k.art = art; k.spur = sp; k.d = d; k.aussehen = z.nextInt(1000); weg.add(k); }
    private void sage(String s) { ruf = s; rufT = 1.3f; }

    @Override void schritt(float dt) {
        tempo = Math.min(17, 7 + strecke * .0065f); float v = stolpert > 0 ? tempo * .45f : tempo;
        strecke += v * dt; punkte = (int) strecke + bonus;
        if (stolpert > 0) stolpert -= dt; if (gruss > 0) gruss -= dt; if (rufT > 0) rufT -= dt; if (unwillig > 0) unwillig -= dt;
        x += ((spur - 1) - x) * Math.min(1, 12 * dt);
        if (sprung >= 0 && (sprung += dt * 1.55f) > 1) sprung = -1;
        if ((naechstes -= v * dt) <= 0) reihe();
        for (int i = weg.size() - 1; i >= 0; i--) {
            Ding k = weg.get(i); float vor = k.d;
            k.d -= (v + (k.art <= GRUPPE ? 1.5f : 0)) * dt; if (k.froh > 0) k.froh -= dt;
            boolean hier = vor > .2f && k.d <= .2f, gleich = Math.abs(k.spur - 1 - x) < .55f;
            if (hier && k.art <= GRUPPE && !k.fertig) { k.fertig = true; serie = 0; unwillig = 1; herz(new String[]{"KEIN GRUSS? DIE JUGEND!", "HALLO AUCH...", "UNHÖFLICH!", "DAS ERZÄHLE ICH IM DORF"}[k.aussehen % 4]); }
            else if (hier && gleich && (k.art == KUH || k.art == STEIN) && sprung < 0) { stolpert = .7f; serie = 0; ton("crash", .35f, k.art == KUH ? .8f : 1.2f); herz(k.art == KUH ? "MUH!" : "AUTSCH"); }
            else if (hier && gleich && k.art == SCHOGGI) { schoggi++; bonus += 5; weg.remove(i); ton("pickup", .4f, 1 + .03f * (schoggi % 10)); continue; }
            else if (hier && gleich && k.art == HERZ) { herzen = Math.min(3, herzen + 1); weg.remove(i); ton("cash", .4f, 1.2f); sage("SCHÖNEN TAG!"); continue; }
            if (k.d < -3) weg.remove(i);
        }
    }
    private int bonus;
    private void herz(String warum) { sage(warum); if (--herzen <= 0) { herzen = 0; vorbei(warum.equals("MUH!") ? "VON DER KUH GESTOPPT" : "NIEMAND GRÜSST DICH MEHR"); } else ton("empty", .5f, .7f); }

    private void reihe() {
        float d = 62; int s = z.nextInt(3); float w = z.nextFloat();
        if (w < .36f) dazu(MENSCH, s, d);
        else if (w < .56f) dazu(GRUPPE, s, d);
        else { dazu(z.nextFloat() < .6f ? KUH : STEIN, s, d); if (strecke > 250 && z.nextFloat() < .45f) dazu(z.nextBoolean() ? KUH : STEIN, (s + 1 + z.nextInt(2)) % 3, d); if (strecke > 700 && z.nextFloat() < .15f) for (int i = 0; i < 3; i++) if (frei(i, d)) dazu(KUH, i, d); }
        int c = z.nextInt(3); if (z.nextFloat() < .55f) for (int i = 0; i < 4; i++) dazu(SCHOGGI, c, d + 5 + i * 1.8f);
        if (z.nextFloat() < .03f) dazu(HERZ, z.nextInt(3), d + 13);
        naechstes = 11 + z.nextFloat() * 8 + tempo * .35f;
    }
    private boolean frei(int s, float d) { for (Ding k : weg) if (k.spur == s && Math.abs(k.d - d) < 2) return false; return true; }

    /** Wen ich gerade grüssen kann: der Nächste, der noch wartet. */
    Ding vorMir() { Ding b = null; for (Ding k : weg) if (k.art <= GRUPPE && !k.fertig && k.d > .2f && k.d < WEIT && (b == null || k.d < b.d)) b = k; return b; }
    void gruesse(boolean alle) {
        if (aus || gruss > .55f) return;
        gruss = .9f; gruppe = alle; blase = alle ? ALLE[land()] : EINER[land()];
        ton(alle ? "stimme_tief_gruss" : "stimme_hoch_gruss", .6f, 1 + .02f * Math.min(10, serie));
        Ding k = vorMir();
        if (k == null) { serie = 0; return; }
        k.fertig = true; k.froh = 1.4f;
        boolean richtig = alle == (k.art == GRUPPE), genau = k.d < 5.5f;
        if (!richtig) { serie = 0; bonus += 2; sage(k.art == GRUPPE ? "UND WIR ANDEREN?" : "ICH BIN ALLEIN HIER"); return; }
        serie++; int p = (genau ? 20 : 10) + Math.min(40, serie * 2); bonus += p;
        sage((genau ? "PERFEKT " : "") + "+" + p + (serie >= 3 ? "   SERIE " + serie : ""));
    }
    void wechsle(int r) { spur = Math.max(0, Math.min(2, spur + r)); }
    void springe() { if (sprung < 0) { sprung = 0; ton("springen", .5f, 1); } }

    @Override void runter(float a, float b, int f) {
        if (drin(knopfE, a, b)) { gruesse(false); return; } if (drin(knopfA, a, b)) { gruesse(true); return; }
        finger = f; sx = a; sy = b; gewischt = false;
    }
    @Override void gezogen(float a, float b, int f) {
        if (f != finger || gewischt) return;
        float dx = a - sx, dy = b - sy; if (Math.max(Math.abs(dx), Math.abs(dy)) < 7) return;
        gewischt = true;
        if (Math.abs(dx) > Math.abs(dy)) wechsle(dx > 0 ? 1 : -1); else if (dy > 0) springe(); else gruesse(true);
    }
    @Override void los(float a, float b, int f) { if (f == finger) { finger = -1; if (!gewischt) gruesse(false); } }
}
