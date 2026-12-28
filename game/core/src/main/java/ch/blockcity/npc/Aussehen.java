package ch.blockcity.npc;

import ch.blockcity.GameWorld;
import ch.blockcity.render.Models;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.MeshPart;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.ArrayMap;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ObjectMap;

import java.util.Random;
import java.util.function.Consumer;

/**
 * Fertig gebautes Aussehen einer Figur. Der ganze Mensch steckt in einem einzigen Netz mit Farben in den Ecken und zehn Knochen.
 * Damit kostet eine Figur einen Zeichenaufruf, egal wie viele Klötze Hut, Rucksack und Gesicht brauchen.
 * Figuren mit demselben Aussehen teilen sich das Netz, nur die Haltung gehört jeder Figur selber.
 */
public final class Aussehen {
    // ---------- Knochen ----------
    static final int RUMPF = 0, KOPF = 1, ARM_L = 2, HAND_L = 3, ARM_R = 4, HAND_R = 5, BEIN_L = 6, KNIE_L = 7, BEIN_R = 8, KNIE_R = 9, FUSS_L = 10, FUSS_R = 11, KNOCHEN = 12;
    /** Die Namen von Rumpf, Armen, Beinen und Kopf entsprechen dem alten Modell, daran hängen Waffen und andere Module. */
    private static final String[] NAMEN = {"torso", "head", "armL", "ellL", "armR", "ellR", "legL", "kneeL", "legR", "kneeR", "footL", "footR"};
    private static final int[] ELTERN = {-1, RUMPF, RUMPF, ARM_L, RUMPF, ARM_R, -1, BEIN_L, -1, BEIN_R, KNIE_L, KNIE_R};

    // ---------- Frisuren, Hüte ----------
    static final int GLATZE = 0, KURZ = 1, LANG = 2, ZOPF = 3, STOPPEL = 4, AFRO = 5, BOB = 6, DUTT = 7, IRO = 8, LOCKEN = 9, SCHEITEL = 10, ZOEPFE = 11, KRANZ = 12;
    static final int OHNE = 0, MUETZE = 1, HUT = 2, CAP = 3, HELM = 4, KOCHHUT = 5, STROHHUT = 6, WANDERHUT = 7, POLIZEI = 8, STIRNBAND = 9, HAUBE = 10, SKIMASKE = 11, KOPFHOERER = 12, BANDANA = 13;

    /** Bauplan. Farben als 0xRRGGBB, -1 heisst: hat er nicht. */
    static final class Kleid {
        int haut = 0xf0c8a0, haar = 0x2a1c14, hemd = 0x3366aa, hose = 0x30405a, schuh = 0x1c1a1c, sohle = -1;
        int frisur = KURZ, bart, hut = OHNE, hutfarbe = 0x883030, brille; // Bart: 1 Schnauz, 2 voll, 3 Stoppeln. Brille: 1 normal, 2 dunkel
        int jacke = -1, streifen = -1, krawatte = -1, schuerze = -1, weste = -1, rucksack = -1, tasche = -1, koffer = -1, schal = -1, guertel = -1, emblem = -1;
        int rock = -1; float rocklaenge = 0.42f; // Rock oder Kleid
        boolean kurzeAermel, armfrei, oben_ohne, kurzeHose, kapuze, stiefel, stock, frau, lippen, ohrring;
        float breite = 1f, bauch, groesse = 1f, kopf = 1f;
        boolean kind;
    }

    public final Rolle rolle;
    public final Model modell;
    public final MeshPart nah, fern;
    public final float groesse;
    public final boolean kind, frau, stock;
    /** Kurze Beschreibung, aus der ein anderes Gerät dasselbe Aussehen baut. */
    private String plan = "";
    public String plan() { return plan; }
    /** Hauptfarben, für die Tests. */
    public final int hemd, haut;

    private static Models besitzer;
    private static final ObjectMap<String, Aussehen> eigene = new ObjectMap<>();
    private static final Aussehen[][] vorrat = new Aussehen[Rolle.values().length][];

    /** Eine der Varianten dieser Rolle. Ich baue sie erst, wenn ich sie zum ersten Mal brauche. */
    public static Aussehen fuer(GameWorld w, Rolle rolle, Random r) { return fuer(w, rolle, r.nextInt(rolle.varianten)); }

    public static Aussehen fuer(GameWorld w, Rolle rolle, int nr) {
        pruefe(w);
        Aussehen[] v = vorrat[rolle.ordinal()];
        if (v == null) v = vorrat[rolle.ordinal()] = new Aussehen[rolle.varianten];
        nr = Math.floorMod(nr, v.length);
        if (v[nr] == null) v[nr] = bauen(w, rolle, "leute_" + rolle + nr, kleid(rolle, nr));
        if (v[nr].plan.isEmpty()) v[nr].plan = "r:" + rolle.ordinal() + ":" + nr;
        return v[nr];
    }

    private static Aussehen mitPlan(Aussehen a, String plan) { if (a.plan.isEmpty()) a.plan = plan; return a; }
    private static Color farbe(String s) { int c = Integer.parseInt(s); return new Color((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1); }
    /** Baut ein Aussehen aus {@link #plan()}. Unbekanntes wird ein gewöhnlicher Passant. */
    public static Aussehen nachPlan(GameWorld w, String plan) {
        String[] p = plan.split(":");
        try {
            switch (p[0]) {
                case "r": return fuer(w, Rolle.values()[Integer.parseInt(p[1])], Integer.parseInt(p[2]));
                case "b": return bande(w, p[1], farbe(p[2]), farbe(p[3]), farbe(p[4]), Integer.parseInt(p[5]));
                case "p": return personal(w, farbe(p[1]), Integer.parseInt(p[2]));
                case "f": { ch.blockcity.story.Person q = ch.blockcity.story.Person.valueOf(p[1]); return figur(w, q.name(), q.hemd, q.hose, q.haut, q.haar, q.haarart, q.bart, q.brille, q.frau); }
                case "t": return tyrann(w, Integer.parseInt(p[1]));
                case "g": return garde(w, Integer.parseInt(p[1]), Integer.parseInt(p[2]));
                default: break;
            }
        } catch (RuntimeException e) { /* andere Version des Spiels */ }
        return fuer(w, Rolle.PASSANT, 0);
    }

    /** Aussehen nach eigenem Bauplan, zum Beispiel für die Leute der Story oder eine Bande. */
    static Aussehen eigen(GameWorld w, String name, Rolle rolle, Consumer<Kleid> plan) {
        pruefe(w);
        Aussehen a = eigene.get(name);
        if (a == null) { Kleid k = new Kleid(); plan.accept(k); eigene.put(name, a = bauen(w, rolle, "leute_" + name, k)); }
        return a;
    }

    /** Bandenmitglied in den Farben seiner Bande. */
    public static Aussehen bande(GameWorld w, String bande, Color hemd, Color hose, Color tuch, int nr) {
        int v = Math.floorMod(nr, 5);
        return mitPlan(eigen(w, bande + v, Rolle.RAEUBER, k -> {
            Random r = new Random(v * 31L + bande.hashCode());
            k.haut = HAUT[r.nextInt(HAUT.length)]; k.haar = HAAR[r.nextInt(4)];
            k.hemd = rgb(hemd); k.hose = rgb(hose); k.hutfarbe = rgb(tuch);
            k.hut = v == 0 ? CAP : v == 1 ? MUETZE : BANDANA; k.frisur = v == 3 ? LANG : KURZ; k.bart = v == 4 ? 2 : v == 1 ? 3 : 0;
            if (v == 2 || v == 0) { k.jacke = dunkler(k.hemd, 0.6f); k.kapuze = v == 0; } else k.armfrei = v == 4;
            k.brille = v == 2 ? 2 : 0; k.breite = 1f + 0.05f * v; k.schal = v == 3 ? k.hutfarbe : -1; k.schuh = 0xe8e8e8; k.groesse = 0.96f + 0.02f * v;
        }), "b:" + bande + ":" + rgb(hemd) + ":" + rgb(hose) + ":" + rgb(tuch) + ":" + v);
    }

    /** Personal hinter der Theke in der Farbe des Ladens. */
    public static Aussehen personal(GameWorld w, Color farbe, int nr) {
        int v = Math.floorMod(nr, 6), f = rgb(farbe);
        return mitPlan(eigen(w, "personal" + f + "_" + v, Rolle.VERKAUF, k -> {
            mensch(k, new Random(v * 77L + 5), v % 2 == 0, 0);
            k.hemd = f; k.hose = 0x24262e; k.rock = -1; k.jacke = -1; k.schuerze = v % 3 == 0 ? dunkler(f, 0.55f) : -1; k.emblem = 0xf4f0e0; k.tasche = k.rucksack = -1;
        }), "p:" + f + ":" + v);
    }

    /** Leute der Story: feste Farben, dafür mit Gesicht und Ellbogen. Frisuren nach {@link ch.blockcity.entity.HumanLook}. */
    public static Aussehen figur(GameWorld w, String name, Color hemd, Color hose, Color haut, Color haar, int haarart, boolean bart, boolean brille, boolean frau) {
        return mitPlan(eigen(w, "figur_" + name, Rolle.PASSANT, k -> {
            k.hemd = rgb(hemd); k.hose = rgb(hose); k.haut = rgb(haut); k.haar = rgb(haar);
            k.frau = k.lippen = frau; k.breite = frau ? 0.92f : 1.02f; k.bart = bart ? 2 : 0; k.brille = brille ? 1 : 0;
            k.frisur = switch (haarart) { case 0 -> GLATZE; case 2 -> LANG; case 3 -> ZOPF; case 4 -> STOPPEL; case 5 -> AFRO; default -> KURZ; };
            if (haarart == 6) { k.hut = CAP; k.hutfarbe = dunkler(k.hemd, 0.8f); }
            k.guertel = 0x201a16;
        }), "f:" + name);
    }

    /** Die drei erfundenen Tyrannen: 0 Pompo, 1 Frostina, 2 Zack. Hüte und Umhänge kommen in {@link ch.blockcity.story.Tyrannen} dazu. */
    public static Aussehen tyrann(GameWorld w, int art) {
        return mitPlan(eigen(w, "tyrann" + art, Rolle.PASSANT, k -> {
            k.stiefel = true; k.schuh = 0x181418; k.hut = OHNE;
            switch (art) {
                case 0 -> { k.hemd = 0x6a2a9a; k.jacke = 0x5a2088; k.hose = 0xf0f0ea; k.haut = 0xe8b890; k.haar = 0x2f9a4a; k.frisur = GLATZE; k.bart = 1; k.guertel = 0xf0c030; k.bauch = .16f; k.breite = 1.24f; k.groesse = 1.2f; }
                case 1 -> { k.frau = k.lippen = true; k.hemd = 0x6ac8f0; k.hose = 0x9adcf4; k.rock = 0x9adcf4; k.rocklaenge = .7f; k.haut = 0xc4e2f0; k.haar = 0xf4fbff; k.frisur = LANG; k.schal = 0xf4fbff; k.guertel = 0xf4fbff; k.groesse = 1.26f; }
                default -> { k.hemd = 0x16181c; k.jacke = 0x20242a; k.hose = 0x24282e; k.haut = 0xe0b080; k.haar = 0x2ad0c0; k.frisur = STOPPEL; k.brille = 2; k.guertel = 0xa8e020; k.breite = 1.34f; k.kopf = 1.18f; k.groesse = 1.18f; }
            }
        }), "t:" + art);
    }
    /** Leibgarde in den Farben des jeweiligen Landes. */
    public static Aussehen garde(GameWorld w, int art, int nr) {
        int v = Math.floorMod(nr, 4), f = new int[]{0x8a48c0, 0xd8f0fa, 0x3a4048}[art], z = new int[]{0xf0c030, 0x3a9ad0, 0xa8e020}[art];
        return mitPlan(eigen(w, "garde" + art + "_" + v, Rolle.RAEUBER, k -> { mensch(k, new Random(v * 57L + art), v == 2, 0); k.rock = k.rucksack = k.tasche = k.schal = k.krawatte = k.streifen = -1; k.kurzeAermel = k.kurzeHose = k.armfrei = false; k.hemd = f; k.hose = dunkler(f, .55f); k.hut = art == 0 ? HUT : art == 1 ? MUETZE : HELM; k.hutfarbe = z; k.guertel = z; k.emblem = z; k.stiefel = true; k.schuh = 0x1a1a1e; k.jacke = -1; k.weste = -1; k.schuerze = -1; if (art == 1) k.schal = z; }), "g:" + art + ":" + v);
    }

    private static void pruefe(GameWorld w) {
        if (besitzer == w.models) return;
        besitzer = w.models;
        eigene.clear();
        java.util.Arrays.fill(vorrat, null);
    }

    static int rgb(Color c) { return c == null ? 0x808080 : (int) (c.r * 255) << 16 | (int) (c.g * 255) << 8 | (int) (c.b * 255); }
    static int dunkler(int c, float f) { return (int) Math.min(255, (c >> 16 & 255) * f) << 16 | (int) Math.min(255, (c >> 8 & 255) * f) << 8 | (int) Math.min(255, (c & 255) * f); }

    // ---------- Kleiderschrank ----------
    private static final int[] HAUT = {0xfad6b3, 0xf0c8a0, 0xe4b48c, 0xd09c72, 0xa8744c, 0x7a5034, 0x583826};
    private static final int[] HAAR = {0x1a1210, 0x2e1c12, 0x4c2e18, 0x241814, 0x7a4a22, 0xd8b45c, 0xa8481c, 0x6a3a1a};
    private static final int[] GRAU = {0xa8a8a8, 0xdedede, 0xc4c0b8, 0xf0f0ec};
    private static final int[] BUNT = {0xd83c34, 0x2f6fd0, 0xf0d048, 0x46a850, 0xf2f2f0, 0x26262c, 0x9048b0, 0xf08c34, 0x62bcd4, 0xd86c94, 0x8c8474, 0x30486c, 0xa82848, 0x78903a, 0xf0b4a0, 0x207870};
    private static final int[] JACKEN = {0x2c3a50, 0x5a4030, 0x20242a, 0x7a2c2c, 0x3c5a3c, 0x8a7850, 0x54606c, 0xb06a28, 0x384878, 0xc8b88c};
    private static final int[] HOSEN = {0x2c3e70, 0x1e1e24, 0xb8a87c, 0x606068, 0x584030, 0x48609c, 0x3c4a34, 0x8c98a8, 0x223050};
    private static final int[] SCHUHE = {0x1c1a1c, 0xe8e6e0, 0x5a3820, 0x303848, 0xc83c34, 0x7a7a80};
    private static final int[] TASCHEN = {0x9a5c2c, 0xb03030, 0x2c2c34, 0x2c7a50, 0xd8b048, 0x4858a0};
    private static int aus(int[] a, Random r) { return a[r.nextInt(a.length)]; }

    /** Grundlage für jeden Menschen: Haut, Haare, Körperbau und Alltagskleider. alter 0 erwachsen, 1 jung, 2 alt. */
    private static void mensch(Kleid k, Random r, boolean frau, int alter) {
        k.frau = frau; k.haut = aus(HAUT, r); k.haar = alter == 2 ? aus(GRAU, r) : aus(HAAR, r);
        if (alter == 1 && r.nextFloat() < 0.2f) k.haar = new int[]{0xd850a0, 0x40a8c8, 0x60c050}[r.nextInt(3)];
        k.breite = (frau ? 0.86f : 0.96f) + r.nextFloat() * 0.2f;
        if (alter != 1 && r.nextFloat() < 0.24f) { k.bauch = 0.06f + r.nextFloat() * 0.1f; k.breite += 0.08f; }
        k.groesse = (frau ? 0.89f : 0.95f) + r.nextFloat() * 0.1f;
        k.lippen = frau && r.nextFloat() < 0.7f; k.ohrring = frau && r.nextFloat() < 0.4f;
        k.frisur = frau ? new int[]{LANG, ZOPF, BOB, DUTT, LANG, LOCKEN, KURZ, AFRO}[r.nextInt(8)] : new int[]{KURZ, SCHEITEL, STOPPEL, KURZ, LOCKEN, GLATZE, AFRO, KRANZ}[r.nextInt(8)];
        if (!frau) k.bart = r.nextFloat() < 0.4f ? 1 + r.nextInt(3) : 0;
        k.brille = r.nextFloat() < 0.16f ? 1 : r.nextFloat() < 0.08f ? 2 : 0;
        k.hemd = aus(BUNT, r); k.hose = aus(HOSEN, r); k.schuh = aus(SCHUHE, r);
        k.kurzeAermel = r.nextFloat() < 0.5f;
        if (r.nextFloat() < 0.25f) k.streifen = aus(BUNT, r);
        if (r.nextFloat() < 0.3f) k.guertel = 0x2a1c12;
    }

    /** Warme Kleider haben die ungeraden Nummern. Bei Regen und in der Nacht nehme ich nur diese. */
    static boolean warm(int nr) { return (nr & 1) == 1; }

    static Kleid kleid(Rolle rolle, int nr) {
        Random r = new Random(rolle.ordinal() * 7919L + nr * 104729L + 17);
        r.nextInt();
        Kleid k = new Kleid();
        boolean frau = (nr >> 1 & 1) == 0;
        switch (rolle) {
            case PASSANT -> {
                mensch(k, r, frau, 0);
                if (warm(nr)) {
                    k.kurzeAermel = false; k.jacke = aus(JACKEN, r); k.kapuze = r.nextFloat() < 0.35f;
                    if (r.nextFloat() < 0.4f) k.schal = aus(BUNT, r);
                    if (r.nextFloat() < 0.3f) { k.hut = r.nextBoolean() ? MUETZE : HUT; k.hutfarbe = aus(JACKEN, r); }
                } else if (r.nextFloat() < 0.25f) { k.hut = CAP; k.hutfarbe = aus(BUNT, r); }
                if (frau && r.nextFloat() < 0.45f) { k.rock = r.nextBoolean() ? k.hemd : aus(BUNT, r); k.rocklaenge = 0.32f + r.nextFloat() * 0.3f; k.hose = r.nextBoolean() ? k.haut : 0x2a2830; }
                else if (!warm(nr) && r.nextFloat() < 0.35f) k.kurzeHose = true;
                float t = r.nextFloat();
                if (t < 0.25f) k.tasche = aus(TASCHEN, r); else if (t < 0.42f) k.rucksack = aus(TASCHEN, r);
            }
            case BUERO -> {
                mensch(k, r, frau, 0);
                k.hemd = new int[]{0xf0f2f4, 0xc8d8ec, 0xe8dcec}[r.nextInt(3)]; k.streifen = -1; k.kurzeAermel = false; k.hut = OHNE;
                int anzug = new int[]{0x24283a, 0x3a3c44, 0x5a5a62, 0x4a3a30, 0x1c1e24}[r.nextInt(5)];
                k.hose = anzug; k.schuh = 0x18161a; k.jacke = nr % 4 == 3 ? -1 : anzug;
                if (!frau) k.krawatte = aus(BUNT, r); else if (r.nextBoolean()) { k.rock = anzug; k.rocklaenge = 0.36f; k.hose = 0x2c2a30; }
                if (r.nextFloat() < 0.7f) k.koffer = r.nextBoolean() ? 0x3a2618 : 0x1c1c22; else k.rucksack = 0x2a2e38;
            }
            case JUGEND -> {
                mensch(k, r, frau, 1);
                k.groesse = 0.84f + r.nextFloat() * 0.09f; k.bart = 0; k.breite = 0.84f + r.nextFloat() * 0.12f; k.schuh = aus(new int[]{0xf0f0f0, 0xc83c34, 0x30a0c0}, r);
                k.jacke = warm(nr) ? aus(BUNT, r) : -1; k.kapuze = warm(nr);
                if (nr % 3 == 0) { k.hut = CAP; k.hutfarbe = aus(BUNT, r); } else if (nr % 5 == 1) { k.hut = KOPFHOERER; k.hutfarbe = 0x28282e; }
                if (!frau && nr % 6 == 5) { k.frisur = IRO; k.hut = OHNE; k.haar = 0x48c060; }
                if (r.nextFloat() < 0.6f) k.rucksack = aus(BUNT, r);
                k.kurzeHose = !warm(nr) && r.nextBoolean();
            }
            case SENIOR -> {
                mensch(k, r, frau, 2);
                k.groesse -= 0.05f; k.brille = r.nextFloat() < 0.6f ? 1 : 0; k.frisur = frau ? (r.nextBoolean() ? DUTT : LOCKEN) : (r.nextBoolean() ? KRANZ : GLATZE);
                k.jacke = new int[]{0x8a7850, 0x6a5a4a, 0x70807a, 0x8c6070, 0x4c5868}[r.nextInt(5)]; k.kurzeAermel = false; k.lippen = false;
                if (!frau) { k.hut = nr % 3 == 0 ? HUT : OHNE; k.hutfarbe = 0x6a5a48; k.bart = r.nextInt(3); }
                else { k.rock = aus(new int[]{0x6a5a70, 0x506a78, 0x7a5a48}, r); k.rocklaenge = 0.58f; k.hose = 0xc8a890; k.tasche = 0x5a3a28; }
                k.hose = frau ? k.hose : aus(new int[]{0x8a7e64, 0x5a5c62, 0x4a4238}, r); k.stock = nr % 2 == 0;
            }
            case KIND -> {
                mensch(k, r, frau, 0);
                k.kind = true; k.bart = 0; k.brille = nr % 7 == 3 ? 1 : 0; k.bauch = 0; k.breite = 0.94f; k.kopf = 1.36f; k.groesse = 0.56f + r.nextFloat() * 0.14f; k.lippen = false; k.ohrring = false;
                k.haar = aus(HAAR, r); k.frisur = frau ? new int[]{ZOEPFE, ZOPF, BOB, LANG}[r.nextInt(4)] : new int[]{KURZ, LOCKEN, SCHEITEL}[r.nextInt(3)];
                k.hose = aus(new int[]{0x3858a8, 0x3a7a4a, 0xb04840, 0x54545c}, r); k.schuh = aus(new int[]{0xf0f0f0, 0xe04840, 0x3090d0}, r);
                if (warm(nr)) { k.jacke = aus(new int[]{0xf0c830, 0xe05040, 0x40a0d8, 0x50b060}, r); k.kapuze = true; if (r.nextBoolean()) { k.hut = MUETZE; k.hutfarbe = aus(BUNT, r); } }
                else { k.kurzeAermel = true; k.kurzeHose = r.nextBoolean(); if (frau && r.nextBoolean()) { k.rock = aus(BUNT, r); k.rocklaenge = 0.3f; k.hose = k.haut; } if (nr % 4 == 0) { k.hut = CAP; k.hutfarbe = aus(BUNT, r); } }
                if (nr % 5 < 3) k.rucksack = aus(new int[]{0xe04848, 0x3078d0, 0xf0a030, 0x9050c0}, r);
            }
            case TOURIST -> {
                mensch(k, r, frau, 0);
                k.hemd = aus(new int[]{0xf08048, 0x38b0a0, 0xe8d050, 0xe86080}, r); k.streifen = 0xf8f0d8; k.kurzeAermel = true; k.kurzeHose = true; k.hose = 0xc0b088; k.rock = -1;
                k.hut = nr % 3 == 0 ? STROHHUT : nr % 3 == 1 ? CAP : OHNE; k.hutfarbe = nr % 3 == 0 ? 0xe4cc88 : 0xf4f4f0; k.brille = 2; k.rucksack = aus(TASCHEN, r); k.schuh = 0x8a6a48; k.emblem = 0x1c1c20;
            }
            case JOGGER -> {
                mensch(k, r, frau, 0);
                k.bauch = 0; k.breite = frau ? 0.86f : 0.95f; k.hemd = aus(new int[]{0xff5a1a, 0x34e068, 0xffe61a, 0x1accff, 0xff4a98}, r); k.streifen = 0xf4f4f4; k.hose = 0x1e2028; k.schuh = aus(new int[]{0xf0f0f0, 0xffe040, 0xff5060}, r);
                k.kurzeAermel = true; k.armfrei = nr % 3 == 0; k.kurzeHose = !warm(nr); k.rock = -1; k.hut = nr % 2 == 0 ? STIRNBAND : nr % 3 == 0 ? CAP : OHNE; k.hutfarbe = 0xf0f0f0; if (frau) k.frisur = ZOPF; k.brille = nr % 4 == 1 ? 2 : 0;
            }
            case BAU -> {
                mensch(k, r, nr == 5, 0);
                k.breite += 0.08f; k.hut = HELM; k.hutfarbe = aus(new int[]{0xf8c820, 0xf4f4f0, 0xf07820}, r); k.weste = nr % 2 == 0 ? 0xff7a1a : 0xd8f020; k.hemd = aus(new int[]{0x34506e, 0x6a6a6e, 0xb03a30}, r); k.kurzeAermel = r.nextBoolean();
                k.hose = 0x4a5058; k.schuh = 0x8a5c2c; k.stiefel = true; k.guertel = 0x7a4a20; k.rock = -1; k.streifen = -1; k.brille = 0;
            }
            case POST -> {
                mensch(k, r, frau, 0);
                k.hemd = 0xf4cc20; k.jacke = warm(nr) ? 0xf4cc20 : -1; k.hose = 0x30343c; k.kurzeHose = !warm(nr); k.hut = CAP; k.hutfarbe = 0x30343c; k.tasche = 0xf0c818; k.emblem = 0xd02828; k.streifen = 0x30343c; k.rock = -1; k.schuh = 0x202024;
            }
            case KOCH -> {
                mensch(k, r, nr % 3 == 1, 0);
                k.hemd = 0xf4f4f0; k.kurzeAermel = false; k.hose = 0x5a6068; k.hut = KOCHHUT; k.hutfarbe = 0xffffff; k.schuerze = nr % 2 == 0 ? 0xe8e8e4 : 0x8a2a2a; k.schal = nr % 2 == 0 ? 0xc03030 : -1; k.streifen = -1; k.rock = -1; k.bauch = nr % 2 == 0 ? 0.14f : 0;
            }
            case PFLEGE -> {
                mensch(k, r, frau, 0);
                int f = new int[]{0x58b8b0, 0x6898d0, 0xf4f6f8}[nr % 3]; k.hemd = k.hose = f; k.kurzeAermel = true; k.schuh = 0xf4f4f4; k.streifen = -1; k.rock = -1; k.emblem = 0xd83030; k.hut = nr == 5 ? HAUBE : OHNE; k.hutfarbe = f; if (frau) k.frisur = DUTT; k.guertel = -1;
                if (nr % 3 == 2) { k.hemd = 0x90b8d8; k.jacke = 0xf4f6f8; k.hose = 0x3c4a5c; k.krawatte = frau ? -1 : 0x3a5a9a; }
            }
            case GAERTNER -> {
                mensch(k, r, frau, 0);
                k.hemd = 0x5a8a3c; k.schuerze = 0x2e5a34; k.hut = STROHHUT; k.hutfarbe = 0xdcc078; k.hose = 0x5a4a34; k.stiefel = true; k.schuh = 0x2c4a30; k.rock = -1; k.streifen = -1;
            }
            case VERKAUF -> {
                mensch(k, r, frau, 0);
                k.schuerze = aus(new int[]{0xb03a2a, 0x2e6a44, 0x2a3a5c, 0x6a4a30}, r); k.hemd = aus(new int[]{0xf0ece0, 0xd8d8dc, 0x3a3a40}, r); k.streifen = -1; k.rock = -1; k.hut = nr % 2 == 0 ? CAP : HUT; k.hutfarbe = k.schuerze; k.kurzeAermel = false;
            }
            case BAUER -> {
                mensch(k, r, nr % 4 == 1, nr % 3 == 0 ? 2 : 0);
                k.hemd = aus(new int[]{0xb84038, 0x3e64a8, 0x5c8040}, r); k.streifen = 0xf0e8d8; k.hose = 0x3a5080; k.weste = -2; k.stiefel = true; k.schuh = nr % 2 == 0 ? 0x3a4a30 : 0x4a3424; k.hut = nr % 3 == 1 ? CAP : STROHHUT; k.hutfarbe = nr % 3 == 1 ? 0x3a7a3a : 0xdcc078; k.rock = -1; k.kurzeHose = false; k.kurzeAermel = true; k.breite += 0.05f;
            }
            case WANDERER -> {
                mensch(k, r, frau, nr % 4 == 3 ? 2 : 0);
                k.hemd = aus(new int[]{0xc84a3a, 0x3a7aa0, 0x6a8a3a, 0xe0a030}, r); k.streifen = nr % 3 == 0 ? 0xf0f0e8 : -1; k.jacke = warm(nr) ? aus(new int[]{0xd86028, 0x2a8a8a, 0x5a7a34}, r) : -1; k.hose = 0x7a6c4c; k.kurzeHose = !warm(nr);
                k.sohle = 0xb84030; k.schuh = 0x5a3c24; k.stiefel = true; k.rucksack = aus(new int[]{0xd04830, 0x3a70b0, 0x4a7a3a, 0xe0a828}, r); k.hut = nr % 3 == 2 ? MUETZE : WANDERHUT; k.hutfarbe = nr % 3 == 2 ? 0xc03a3a : 0x5a6a3c; k.stock = nr % 2 == 0; k.rock = -1;
            }
            case STRAND -> {
                mensch(k, r, frau, nr % 7 == 6 ? 2 : 0);
                int bade = aus(new int[]{0xe04a50, 0x2a8ad0, 0xf0c030, 0x30b080, 0xf07ab0, 0x7a4ac0, 0x202838}, r);
                k.hemd = bade; k.hose = bade; k.kurzeHose = true; k.schuh = k.haut; k.jacke = -1; k.streifen = nr % 3 == 0 ? 0xf8f4e8 : -1; k.rock = -1; k.guertel = -1; k.armfrei = true; k.oben_ohne = !frau;
                if (frau && nr % 4 == 0) { k.rock = aus(BUNT, r); k.rocklaenge = 0.3f; } else if (!frau && nr % 4 == 2) { k.oben_ohne = false; k.armfrei = false; k.kurzeAermel = true; k.hemd = aus(BUNT, r); }
                k.hut = nr % 4 == 1 ? STROHHUT : nr % 5 == 2 ? CAP : OHNE; k.hutfarbe = nr % 4 == 1 ? 0xecd898 : 0xf4f4f0; k.brille = r.nextFloat() < 0.5f ? 2 : 0; k.tasche = nr % 5 == 0 ? 0xf0b050 : -1;
            }
            case POLIZIST -> {
                mensch(k, r, nr % 3 == 1, 0);
                k.hemd = 0x1c2e6a; k.hose = 0x121830; k.weste = -3; k.hut = POLIZEI; k.hutfarbe = 0x101634; k.schuh = 0x101014; k.stiefel = true; k.guertel = 0x0c0c10; k.emblem = 0xf0c830; k.streifen = -1; k.rock = -1; k.kurzeHose = false; k.kurzeAermel = nr % 2 == 0; k.brille = nr % 4 == 2 ? 2 : 0; k.groesse = 0.96f + 0.01f * (nr % 5); k.bauch = 0; k.ohrring = false; if (k.frau) k.frisur = DUTT;
            }
            case SOLDAT -> {
                mensch(k, r, nr % 4 == 1, 0);
                k.hemd = 0x5a6238; k.hose = 0x4a5030; k.weste = 0x3c4428; k.hut = HELM; k.hutfarbe = 0x465030; k.schuh = 0x18160f; k.stiefel = true; k.guertel = 0x2a2a1c; k.rucksack = nr % 2 == 0 ? 0x444a2c : -1; k.jacke = -1; k.streifen = -1; k.krawatte = -1; k.rock = -1; k.kurzeHose = false; k.kurzeAermel = false; k.brille = nr % 3 == 2 ? 2 : 0; k.bauch = 0; k.ohrring = false; k.breite += 0.06f; if (k.frau) k.frisur = DUTT;
            }
            case RAEUBER -> { mensch(k, r, false, 0); k.hemd = k.jacke = 0x1c1c20; k.hose = 0x202026; k.hut = SKIMASKE; k.hutfarbe = 0x18181c; k.rucksack = 0x5a5230; k.streifen = -1; k.bart = 0; k.brille = 0; k.kurzeAermel = false; }
            case WACHE -> { mensch(k, r, nr == 2, 0); k.hemd = 0x282c34; k.hose = 0x16181e; k.krawatte = nr == 2 ? -1 : 0x101014; k.weste = -3; k.hut = nr % 2 == 0 ? CAP : OHNE; k.hutfarbe = 0x16181e; k.emblem = 0xe8e8e8; k.breite += 0.08f; k.streifen = -1; k.rock = -1; k.kurzeAermel = false; k.stiefel = true; k.schuh = 0x101014; k.guertel = 0x0c0c10; k.brille = nr == 1 ? 2 : 0; }
            case HAEFTLING -> { mensch(k, r, nr == 1, 0); k.hemd = k.hose = 0xf07818; k.streifen = 0xf4f0e8; k.jacke = k.rock = k.guertel = -1; k.kurzeAermel = true; k.schuh = 0xf0f0f0; k.brille = 0; k.kurzeHose = false; }
        }
        return k;
    }

    // ---------- Bau ----------
    private static final FloatArray ecken = new FloatArray(40000);
    static final int MAX_QUADER = 170;
    private static final short[] INDIZES = new short[36 * MAX_QUADER];
    static {
        for (int i = 0, k = 0; i < INDIZES.length; i += 6, k += 4) {
            INDIZES[i] = (short) k; INDIZES[i + 1] = (short) (k + 1); INDIZES[i + 2] = (short) (k + 2); INDIZES[i + 3] = (short) (k + 2); INDIZES[i + 4] = (short) (k + 3); INDIZES[i + 5] = (short) k;
        }
    }
    private static final int WERTE = 9; // Ort 3, Normale 3, Farbe 1, Knochen 2
    /** Je Fläche: Normale, dann vier Ecken gegen den Uhrzeigersinn. */
    private static final int[][] FLAECHEN = {
            {0, 0, 1, -1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1}, {0, 0, -1, 1, -1, -1, -1, -1, -1, -1, 1, -1, 1, 1, -1},
            {1, 0, 0, 1, -1, 1, 1, -1, -1, 1, 1, -1, 1, 1, 1}, {-1, 0, 0, -1, -1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1},
            {0, 1, 0, -1, 1, 1, 1, 1, 1, 1, 1, -1, -1, 1, -1}, {0, -1, 0, -1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1}};

    /** Quader in der Ruhehaltung, Mitte und Kantenlängen in Metern. Unten ist er eine Spur dunkler, das gibt den Klötzen Tiefe. */
    private static void q(int knochen, int rgb, float x, float y, float z, float b, float h, float t) {
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, bl = (rgb & 255) / 255f;
        float hell = Color.toFloatBits(r, g, bl, 1f), dunkel = Color.toFloatBits(r * 0.88f, g * 0.88f, bl * 0.9f, 1f);
        for (int[] f : FLAECHEN) for (int e = 0; e < 4; e++) {
            int ex = f[3 + e * 3], ey = f[4 + e * 3], ez = f[5 + e * 3];
            ecken.add(x + ex * b / 2, y + ey * h / 2, z + ez * t / 2);
            ecken.add(f[0], f[1], f[2]);
            ecken.add(ey > 0 ? hell : dunkel, knochen, 1f);
        }
    }

    private static Aussehen bauen(GameWorld w, Rolle rolle, String name, Kleid k) {
        // Kinder haben kürzere Beine und einen grossen Kopf
        float huefte = k.kind ? 0.8f : 0.9f, schulter = huefte + 0.62f, hals = huefte + 0.7f, br = k.breite;
        float bx = 0.13f * (0.5f + br / 2), ax = 0.28f * br + 0.085f;
        float[][] gelenk = {{0, huefte, 0}, {0, hals, 0}, {-ax, schulter, 0}, {-ax, schulter - 0.32f, 0}, {ax, schulter, 0}, {ax, schulter - 0.32f, 0},
                {-bx, huefte, 0}, {-bx, huefte / 2, 0}, {bx, huefte, 0}, {bx, huefte / 2, 0}, {-bx, .09f, 0}, {bx, .09f, 0}};
        ecken.clear();
        form(k, huefte, hals, schulter, bx, ax, true);
        int nahEcken = ecken.size / WERTE;
        form(k, huefte, hals, schulter, bx, ax, false);
        int alle = ecken.size / WERTE;
        Model m = knochenmodell(w, name, NAMEN, ELTERN, gelenk);
        Mesh mesh = m.meshes.first();
        MeshPart nah = new MeshPart("nah", mesh, 0, nahEcken / 4 * 6, GL20.GL_TRIANGLES), fern = new MeshPart("fern", mesh, nahEcken / 4 * 6, (alle - nahEcken) / 4 * 6, GL20.GL_TRIANGLES);
        m.getNode("koerper").parts.first().meshPart.set(nah);
        return new Aussehen(rolle, m, nah, fern, k);
    }

    /** So viele Klötze braucht dieses Aussehen, nah und fern zusammen. */
    static int zaehleQuader(Kleid k) {
        ecken.clear();
        form(k, 0.9f, 1.6f, 1.52f, 0.13f, 0.365f, true); form(k, 0.9f, 1.6f, 1.52f, 0.13f, 0.365f, false);
        return ecken.size / WERTE / 24;
    }

    /** Macht aus den gesammelten Quadern ein Modell mit einem einzigen Netz am Knoten "koerper". Auch die Hunde entstehen so. */
    private static Model knochenmodell(GameWorld w, String name, String[] namen, int[] eltern, float[][] gelenk) {
        int alle = ecken.size / WERTE, zahl = namen.length;
        Mesh mesh = new Mesh(true, alle, alle / 4 * 6, VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.ColorPacked(), VertexAttribute.BoneWeight(0));
        mesh.setVertices(ecken.items, 0, ecken.size);
        mesh.setIndices(INDIZES, 0, alle / 4 * 6);
        MeshPart ganz = new MeshPart("ganz", mesh, 0, alle / 4 * 6, GL20.GL_TRIANGLES);
        Model m = new Model();
        Node[] n = new Node[zahl];
        ArrayMap<Node, Matrix4> bind = new ArrayMap<>(true, zahl, Node.class, Matrix4.class);
        for (int i = 0; i < zahl; i++) {
            n[i] = new Node(); n[i].id = namen[i];
            float[] g = gelenk[i], p = eltern[i] < 0 ? new float[3] : gelenk[eltern[i]];
            n[i].translation.set(g[0] - p[0], g[1] - p[1], g[2] - p[2]);
            if (eltern[i] < 0) m.nodes.add(n[i]); else n[eltern[i]].addChild(n[i]);
            bind.put(n[i], new Matrix4().setToTranslation(-g[0], -g[1], -g[2]));
        }
        Node koerper = new Node();
        koerper.id = "koerper";
        Material mat = new Material("leute", ColorAttribute.createDiffuse(Color.WHITE));
        NodePart teil = new NodePart(ganz, mat);
        teil.invBoneBindTransforms = bind;
        teil.bones = new Matrix4[zahl];
        for (int i = 0; i < zahl; i++) teil.bones[i] = new Matrix4();
        koerper.parts.add(teil);
        m.nodes.add(koerper); // zuletzt, damit die Knochen schon gerechnet sind
        m.materials.add(mat); m.meshes.add(mesh); m.meshParts.add(ganz);
        m.manageDisposable(mesh);
        m.calculateTransforms();
        w.models.register(name, m);
        return m;
    }

    // ---------- Hunde ----------
    static final int HUNDE = 5;
    private static final String[] HUND_NAMEN = {"rumpf", "kopf", "schwanz", "b0", "b1", "b2", "b3"};
    private static final int[] HUND_ELTERN = {-1, 0, 0, -1, -1, -1, -1};
    /** Brauner Mischling, weisser Spitz, schwarzer Labrador, Dackel, Bernhardiner. */
    /** Nur zum Testen. */
    public static Model testHund(GameWorld w, int art) { return hund(w, art); }
    static Model hund(GameWorld w, int art) {
        int[] fell = {0x8a5a30, 0xf0ece0, 0x24242a, 0x6a3418, 0xf4efe4}, fleck = {0x6a4020, 0xe0d8c4, 0x34343c, 0xb07038, 0xa05a28};
        float g = new float[]{1f, 0.72f, 1.12f, 0.8f, 1.45f}[art], lang = art == 3 ? 0.78f : 0.54f, hoch = (art == 3 ? 0.15f : 0.27f) * g, dick = (art == 1 ? 0.3f : 0.23f) * g;
        lang *= g;
        int f = fell[art], c = fleck[art];
        float ky = hoch + dick * 0.95f + 0.05f * g, kz = lang / 2;
        ecken.clear();
        q(0, f, 0, hoch + dick * 0.4f, 0, dick * 1.05f, dick, lang); q(0, c, 0, hoch + dick * 0.55f, -lang * 0.12f, dick * 1.08f, dick * 0.76f, lang * 0.42f);
        q(0, 0xc03030, 0, hoch + dick * 0.75f, lang * 0.42f, dick * 1.0f, 0.05f * g, 0.06f * g);
        int br = art == 4 ? 0xf4efe4 : art == 2 ? 0xb07038 : dunkler(f, 1.18f); // Brust, Schultern, Bauch und Hinterteil geben dem Rumpf eine Form, der Mops und der Dackel bleiben rund
        q(0, br, 0, hoch + dick * 0.38f, lang * 0.46f, dick * 0.72f, dick * 0.86f, lang * 0.14f); q(0, f, 0, hoch + dick * 0.5f, lang * 0.3f, dick * 1.16f, dick * 1.08f, lang * 0.3f); q(0, f, 0, hoch + dick * 0.5f, -lang * 0.36f, dick * 1.12f, dick * 1.02f, lang * 0.24f); q(0, br, 0, hoch - dick * 0.06f, 0, dick * 0.7f, dick * 0.12f, lang * 0.7f); q(0, 0xe0b840, 0, hoch + dick * 0.52f, lang * 0.54f, 0.05f * g, 0.06f * g, 0.02f * g);
        q(1, f, 0, ky - 0.04f * g, kz - 0.02f * g, 0.16f * g, 0.18f * g, 0.16f * g); q(1, f, 0, ky + 0.06f * g, kz + 0.06f * g, 0.2f * g, 0.2f * g, 0.2f * g); q(1, 0xd86a78, 0, ky - 0.03f * g, kz + 0.2f * g, 0.06f * g, 0.015f * g, 0.12f * g); q(1, art == 4 ? 0xf4efe4 : c, 0, ky + 0.02f * g, kz + 0.2f * g, 0.12f * g, 0.1f * g, 0.14f * g); q(1, 0x141214, 0, ky + 0.055f * g, kz + 0.275f * g, 0.055f * g, 0.045f * g, 0.03f * g);
        for (int s = -1; s <= 1; s += 2) {
            q(1, 0x141214, s * 0.055f * g, ky + 0.1f * g, kz + 0.163f * g, 0.035f * g, 0.04f * g, 0.012f); q(1, 0xffffff, s * 0.049f * g, ky + 0.11f * g, kz + 0.17f * g, 0.012f * g, 0.012f * g, 0.006f); q(1, art == 2 || art == 4 ? 0xb07038 : c, s * 0.055f * g, ky + 0.135f * g, kz + 0.162f * g, 0.05f * g, 0.02f * g, 0.01f);
            if (art == 1) q(1, f, s * 0.07f * g, ky + 0.2f * g, kz + 0.02f * g, 0.06f * g, 0.1f * g, 0.04f * g); else q(1, c, s * 0.115f * g, ky + 0.06f * g, kz + 0.03f * g, 0.04f * g, 0.16f * g, 0.09f * g);
        }
        q(2, art == 1 ? f : c, 0, hoch + dick * 0.85f, -lang / 2 - 0.04f * g, 0.065f * g, 0.07f * g, 0.12f * g); q(2, art == 1 ? f : c, 0, hoch + dick * 0.95f + 0.05f * g, -lang / 2 - 0.1f * g, 0.06f * g, 0.16f * g, 0.06f * g); q(2, br, 0, hoch + dick * 0.95f + 0.15f * g, -lang / 2 - 0.08f * g, 0.05f * g, 0.07f * g, 0.06f * g);
        float bx = dick * 0.36f, bz = lang * 0.38f;
        float[][] gelenk = {{0, hoch + dick * 0.4f, 0}, {0, ky, kz}, {0, hoch + dick * 0.75f, -lang / 2}, {-bx, hoch, bz}, {bx, hoch, bz}, {-bx, hoch, -bz}, {bx, hoch, -bz}};
        for (int i = 0; i < 4; i++) { q(3 + i, art == 4 ? f : c, gelenk[3 + i][0], hoch / 2, gelenk[3 + i][2], 0.075f * g, hoch + 0.02f, 0.085f * g); q(3 + i, f, gelenk[3 + i][0], hoch * 0.86f, gelenk[3 + i][2] - (i > 1 ? 0.02f * g : 0), 0.095f * g, hoch * 0.4f, (i > 1 ? 0.16f : 0.12f) * g); q(3 + i, f, gelenk[3 + i][0], 0.025f, gelenk[3 + i][2] + 0.02f * g, 0.08f * g, 0.05f, 0.12f * g); }
        return knochenmodell(w, "hund" + art, HUND_NAMEN, HUND_ELTERN, gelenk);
    }

    private Aussehen(Rolle r, Model m, MeshPart n, MeshPart f, Kleid k) {
        rolle = r; modell = m; nah = n; fern = f; groesse = k.groesse; kind = k.kind; frau = k.frau; stock = k.stock; hemd = k.hemd; haut = k.haut;
    }

    /** Alle Klötze einer Figur. Mit genau = false nur der grobe Umriss für die Ferne. */
    private static void form(Kleid k, float hu, float hals, float schulter, float bx, float ax, boolean genau) {
        float br = k.breite, tief = 0.28f + k.bauch, bw = 0.2f * (0.5f + br / 2), arm = 0.155f * (0.45f + br * 0.55f), knie = hu / 2;
        int obenF = k.oben_ohne ? k.haut : k.hemd, aussen = k.jacke >= 0 ? k.jacke : obenF, haut = k.haut;
        int unterschenkel = k.kurzeHose ? haut : k.stiefel ? k.schuh : k.hose;
        int oberarm = k.jacke >= 0 ? k.jacke : k.armfrei ? haut : obenF, unterarm = k.jacke >= 0 ? k.jacke : k.armfrei || k.kurzeAermel ? haut : obenF;
        // Beine
        for (int s = -1; s <= 1; s += 2) {
            int o = s < 0 ? BEIN_L : BEIN_R, u = o + 1;
            float x = s * bx;
            q(o, k.hose, x, hu - knie / 2 + 0.02f, 0, bw, knie + 0.04f, 0.23f);
            if (!genau) { q(u, unterschenkel, x, knie / 2, 0.01f, bw * 0.92f, knie, 0.23f); continue; }
            q(u, unterschenkel, x, knie / 2 + 0.04f, 0, bw * 0.9f, knie - 0.04f, 0.2f);
            if (k.stiefel && !k.kurzeHose) q(u, k.schuh, x, 0.2f, 0.005f, bw * 1.04f, 0.2f, 0.25f);
            if (k.stiefel && k.kurzeHose) q(u, 0xe8e4d8, x, 0.2f, 0, bw, 0.1f, 0.22f);
            int f = s < 0 ? FUSS_L : FUSS_R;
            q(f, k.schuh, x, 0.07f, 0.04f, bw * 1.06f, 0.1f, 0.32f);
            q(f, k.sohle >= 0 ? k.sohle : dunkler(k.schuh, k.schuh == k.haut ? 0.85f : 0.6f), x, 0.015f, 0.045f, bw * 1.1f, 0.03f, 0.34f);
        }
        if (k.rock != -1) {
            float l = k.rocklaenge;
            for (int s = -1; s <= 1; s += 2) q(s < 0 ? BEIN_L : BEIN_R, k.rock, s * bx, hu - l / 2 + 0.03f, 0, bw + 0.1f, l, 0.34f + k.bauch * 0.6f);
            if (genau) q(RUMPF, k.rock, 0, hu + 0.03f, k.bauch * 0.3f, 0.52f * br, 0.12f, tief + 0.05f);
        }
        // Rumpf
        float rb = 0.54f * br, mitte = hu + 0.35f;
        if (!genau) {
            q(RUMPF, k.weste > 0 ? k.weste : k.schuerze >= 0 ? k.schuerze : aussen, 0, mitte, k.bauch * 0.35f, rb, 0.7f, tief);
        } else {
            q(RUMPF, aussen, 0, hu + 0.52f, 0, rb, 0.38f, 0.28f);
            q(RUMPF, aussen, 0, hu + 0.19f, k.bauch * 0.45f, rb * (k.frau ? 0.86f : 0.97f), 0.34f, 0.26f + k.bauch);
            q(RUMPF, k.oben_ohne ? k.hose : k.rock != -1 ? k.rock : k.hose, 0, hu + 0.02f, 0, rb * 0.93f, 0.08f, 0.265f);
            if (k.frau && !k.kind) q(RUMPF, k.jacke >= 0 ? k.jacke : obenF, 0, hu + 0.47f, 0.13f, rb * 0.78f, 0.17f, 0.11f);
            float vorn = 0.145f, bv = 0.135f + k.bauch * 0.95f;
            if (k.jacke >= 0) { // offene Jacke: das Hemd schaut in der Mitte heraus
                q(RUMPF, obenF, 0, hu + 0.52f, vorn + (k.frau ? 0.045f : 0), 0.16f, 0.36f, 0.02f);
                q(RUMPF, obenF, 0, hu + 0.19f, bv, 0.13f, 0.32f, 0.02f);
                q(RUMPF, dunkler(k.jacke, 0.75f), 0, hu + 0.03f, k.bauch * 0.45f, rb * 1.01f, 0.05f, 0.28f + k.bauch);
            } else if (k.streifen >= 0 && !k.oben_ohne) {
                for (int i = 0; i < 3; i++) q(RUMPF, k.streifen, 0, hu + 0.16f + i * 0.19f, i == 0 ? k.bauch * 0.45f : 0, rb * (i == 0 && k.frau ? 0.88f : 1.012f), 0.055f, 0.285f + (i == 0 ? k.bauch : 0));
            }
            if (k.krawatte >= 0) { q(RUMPF, k.krawatte, 0, hu + 0.42f, vorn + 0.02f + (k.frau ? 0.05f : 0), 0.07f, 0.44f, 0.02f); q(RUMPF, dunkler(k.hemd, 1.05f), 0, hu + 0.68f, vorn, 0.2f, 0.06f, 0.03f); }
            if (k.guertel >= 0) { q(RUMPF, k.guertel, 0, hu + 0.06f, k.bauch * 0.45f, rb * 0.98f, 0.06f, 0.285f + k.bauch); q(RUMPF, 0xd8c070, 0, hu + 0.06f, 0.15f + k.bauch * 0.95f, 0.08f, 0.05f, 0.02f); }
            if (k.weste > 0) { // Leuchtweste
                q(RUMPF, k.weste, 0, hu + 0.38f, k.bauch * 0.3f, rb * 1.05f, 0.56f, 0.32f + k.bauch);
                q(RUMPF, 0xf0f0f0, 0, hu + 0.3f, k.bauch * 0.3f, rb * 1.06f, 0.06f, 0.33f + k.bauch);
                q(RUMPF, k.hemd, 0, hu + 0.6f, 0.165f + k.bauch * 0.8f, 0.1f, 0.14f, 0.01f);
            } else if (k.weste == -2) { // Latzhose
                q(RUMPF, k.hose, 0, hu + 0.24f, k.bauch * 0.45f, rb * 1.02f, 0.4f, 0.285f + k.bauch); q(RUMPF, k.hose, 0, hu + 0.48f, 0.15f, 0.3f, 0.2f, 0.03f);
                for (int s = -1; s <= 1; s += 2) q(RUMPF, k.hose, s * 0.13f, hu + 0.6f, 0, 0.06f, 0.24f, 0.31f);
            } else if (k.weste == -3) q(RUMPF, 0x14161c, 0, hu + 0.38f, 0, rb * 1.06f, 0.46f, 0.34f); // Schutzweste
            if (k.schuerze >= 0) { q(RUMPF, k.schuerze, 0, hu + 0.3f, 0.15f + k.bauch * 0.95f, 0.36f, 0.6f, 0.025f); q(BEIN_L, k.schuerze, -0.09f, hu - 0.16f, 0.13f, 0.18f, 0.34f, 0.02f); q(BEIN_R, k.schuerze, 0.09f, hu - 0.16f, 0.13f, 0.18f, 0.34f, 0.02f); }
            if (k.emblem >= 0) q(RUMPF, k.emblem, 0.13f * br, hu + 0.55f, k.weste == -3 ? 0.175f : 0.155f + (k.frau ? 0.04f : 0), 0.08f, 0.08f, 0.02f);
            if (k.schal >= 0) { q(RUMPF, k.schal, 0, hu + 0.69f, 0, 0.36f, 0.1f, 0.34f); q(RUMPF, k.schal, 0.08f, hu + 0.52f, 0.17f, 0.1f, 0.3f, 0.04f); }
            if (k.kapuze) q(RUMPF, dunkler(aussen, 0.85f), 0, hu + 0.64f, -0.18f, 0.34f, 0.18f, 0.12f);
            q(RUMPF, haut, 0, hals + 0.01f, 0, 0.17f, 0.06f, 0.17f);
        }
        if (k.rucksack >= 0) {
            q(RUMPF, k.rucksack, 0, hu + 0.4f, -0.24f, 0.38f * Math.min(1, br), 0.48f, 0.2f);
            if (genau) { q(RUMPF, dunkler(k.rucksack, 0.75f), 0, hu + 0.3f, -0.36f, 0.28f, 0.2f, 0.06f); for (int s = -1; s <= 1; s += 2) q(RUMPF, dunkler(k.rucksack, 0.6f), s * 0.16f * br, hu + 0.48f, 0.01f, 0.055f, 0.44f, 0.32f); }
        }
        // Arme
        for (int s = -1; s <= 1; s += 2) {
            int o = s < 0 ? ARM_L : ARM_R, u = o + 1;
            float x = s * ax;
            q(o, oberarm, x, schulter - 0.12f, 0, arm, 0.38f, 0.18f);
            if (!genau) { q(u, unterarm, x, schulter - 0.5f, 0, arm * 0.9f, 0.38f, 0.16f); continue; }
            if (k.kurzeAermel && k.jacke < 0 && !k.armfrei) q(o, dunkler(obenF, 0.85f), x, schulter - 0.27f, 0, arm * 1.06f, 0.05f, 0.19f);
            q(u, unterarm, x, schulter - 0.42f, 0, arm * 0.9f, 0.24f, 0.155f);
            q(u, k.weste == -3 && k.hut == POLIZEI ? 0x18181c : haut, x, schulter - 0.6f, 0.005f, arm * 0.88f, 0.14f, 0.15f);
            q(u, haut, x - s * arm * 0.42f, schulter - 0.57f, 0.07f, 0.05f, 0.08f, 0.06f); // Daumen
        }
        if (k.tasche >= 0 && genau) { q(RUMPF, k.tasche, -0.3f * br - 0.1f, hu - 0.02f, -0.02f, 0.13f, 0.28f, 0.34f); q(RUMPF, dunkler(k.tasche, 0.7f), -0.3f * br - 0.1f, hu + 0.09f, -0.02f, 0.14f, 0.07f, 0.35f); q(RUMPF, dunkler(k.tasche, 0.6f), -0.05f, hu + 0.42f, 0.155f, 0.06f, 0.62f, 0.015f); }
        if (k.koffer >= 0) { q(HAND_L, k.koffer, -ax, schulter - 0.84f, 0, 0.1f, 0.3f, 0.42f); if (genau) q(HAND_L, 0xc8b060, -ax, schulter - 0.68f, 0, 0.05f, 0.05f, 0.14f); }
        if (k.stock) q(HAND_R, 0x6a4424, ax, (schulter - 0.62f) / 2 + 0.03f, 0.09f, 0.04f, schulter - 0.58f, 0.04f);
        kopf(k, hals, genau);
    }

    private static void kopf(Kleid k, float hals, boolean genau) {
        float f = k.kopf * (k.frau && !k.kind ? 0.95f : 1f), y = hals + 0.03f, b = 0.35f * f, h = 0.38f * f, t = 0.35f * f, oben = y + h, m = y + h * 0.5f;
        boolean maske = k.hut == SKIMASKE;
        q(KOPF, maske ? k.hutfarbe : k.haut, 0, m, 0, b, h, t);
        int haar = k.haar;
        if (genau) {
            // Gesicht
            float v = t / 2, ay = y + h * 0.56f, ab = b * 0.23f;
            if (maske) q(KOPF, k.haut, 0, ay, v + 0.004f, b * 0.8f, h * 0.2f, 0.01f);
            for (int s = -1; s <= 1; s += 2) {
                q(KOPF, 0xf6f6f4, s * ab, ay, v + 0.008f, 0.072f * f, 0.058f * f, 0.01f);
                q(KOPF, 0x20201e, s * ab - s * 0.008f, ay, v + 0.013f, 0.038f * f, 0.058f * f, 0.012f);
                if (!maske) q(KOPF, k.frisur == GLATZE || haar > 0xc0c0c0 ? dunkler(k.haut, 0.62f) : haar, s * ab, ay + 0.055f * f, v + 0.008f, 0.085f * f, 0.02f, 0.014f);
                if (!maske) q(KOPF, dunkler(k.haut, 0.93f), s * (b / 2 + 0.012f), m, -0.01f, 0.03f, 0.09f * f, 0.07f);
                if (k.ohrring) q(KOPF, 0xf0d050, s * (b / 2 + 0.03f), m - 0.07f, -0.01f, 0.02f, 0.04f, 0.03f);
            }
            if (!maske) {
                q(KOPF, dunkler(k.haut, 0.9f), 0, y + h * 0.42f, v + 0.02f, 0.05f * f, 0.07f * f, 0.05f);
                q(KOPF, k.lippen ? 0xb83848 : dunkler(k.haut, 0.6f), 0, y + h * 0.22f, v + 0.006f, 0.12f * f, k.lippen ? 0.032f : 0.022f, 0.012f);
            }
            if (k.bart == 1 || k.bart == 2) q(KOPF, haar, 0, y + h * 0.3f, v + 0.018f, 0.18f * f, 0.035f, 0.03f);
            if (k.bart == 2) { q(KOPF, haar, 0, y + 0.02f, v - 0.01f, b * 0.94f, h * 0.3f, 0.07f); for (int s = -1; s <= 1; s += 2) q(KOPF, haar, s * b * 0.49f, y + h * 0.24f, v * 0.45f, 0.03f, h * 0.46f, t * 0.4f); q(KOPF, 0x8a4a40, 0, y + h * 0.22f, v + 0.03f, 0.1f, 0.02f, 0.01f); }
            if (k.bart == 3) { q(KOPF, dunkler(k.haut, 0.8f), 0, y + h * 0.12f, 0.004f, b * 1.01f, h * 0.24f, t * 1.005f); }
            if (k.brille == 1) { for (int s = -1; s <= 1; s += 2) { q(KOPF, 0x202024, s * ab, ay - 0.045f * f, v + 0.03f, 0.12f * f, 0.018f, 0.015f); q(KOPF, 0x202024, s * ab, ay + 0.04f * f, v + 0.03f, 0.12f * f, 0.018f, 0.015f); q(KOPF, 0x202024, s * (b / 2 + 0.01f), ay + 0.03f, v * 0.5f, 0.015f, 0.02f, t * 0.55f); } q(KOPF, 0x202024, 0, ay + 0.02f, v + 0.03f, 0.06f, 0.018f, 0.015f); }
            if (k.brille == 2) { for (int s = -1; s <= 1; s += 2) q(KOPF, 0x101014, s * ab, ay, v + 0.025f, 0.13f * f, 0.09f * f, 0.02f); q(KOPF, 0x101014, 0, ay + 0.02f, v + 0.025f, 0.08f, 0.02f, 0.02f); q(KOPF, 0x101014, 0, ay + 0.02f, 0, b + 0.02f, 0.025f, t * 0.8f); }
        }
        if (maske) return;
        boolean bedeckt = k.hut != OHNE && k.hut != STIRNBAND && k.hut != KOPFHOERER;
        int fr = k.frisur;
        // Haare. Unter einem Hut bleiben nur Hinterkopf, Seiten und Länge stehen
        if (fr != GLATZE && fr != KRANZ && fr != IRO && !bedeckt) {
            float d = fr == STOPPEL ? 0.035f : 0.08f * f;
            q(KOPF, haar, 0, oben + d / 2 - 0.01f, -0.01f, b * 1.05f, d + 0.02f, t * 1.06f);
        }
        if (!genau) { if (fr == LANG || fr == AFRO) q(KOPF, haar, 0, m, -t * 0.5f, b * 1.1f, h * 1.2f, 0.08f); }
        else {
            if (fr != GLATZE) q(KOPF, haar, 0, m + h * 0.08f, -t / 2 - 0.015f, b * 1.05f, h * (fr == STOPPEL ? 0.7f : 0.82f), 0.05f);
            if (fr == KURZ || fr == SCHEITEL || fr == KRANZ || fr == ZOPF || fr == DUTT || fr == ZOEPFE) for (int s = -1; s <= 1; s += 2) q(KOPF, haar, s * (b / 2 + 0.008f), y + h * 0.72f, -t * 0.12f, 0.03f, h * 0.5f, t * 0.72f);
            if (fr == SCHEITEL && !bedeckt) { q(KOPF, haar, 0.05f * f, oben + 0.02f, t / 2 - 0.02f, b * 0.8f, 0.1f * f, 0.09f); }
            if ((fr == LANG || fr == BOB || fr == ZOPF) && !bedeckt) q(KOPF, haar, 0, oben - 0.03f, t / 2 + 0.01f, b * 1.04f, 0.07f * f, 0.035f); // Pony
            if (fr == LANG || fr == BOB) {
                float l = fr == LANG ? h * 1.45f : h * 0.98f;
                q(KOPF, haar, 0, oben - l / 2, -t / 2 - 0.02f, b * 1.12f, l, 0.08f);
                for (int s = -1; s <= 1; s += 2) q(KOPF, haar, s * (b / 2 + 0.022f), oben - l * 0.46f, -t * 0.12f, 0.05f, l * 0.9f, t * 0.72f);
            }
            if (fr == ZOPF) { q(KOPF, dunkler(k.hemd, 0.8f), 0, y + h * 0.78f, -t / 2 - 0.06f, 0.1f, 0.08f, 0.05f); q(KOPF, haar, 0, y + h * 0.36f, -t / 2 - 0.1f, 0.11f, h * 0.9f, 0.1f); }
            if (fr == ZOEPFE) for (int s = -1; s <= 1; s += 2) { q(KOPF, 0xf05080, s * (b / 2 + 0.05f), y + h * 0.7f, -0.05f, 0.06f, 0.06f, 0.09f); q(KOPF, haar, s * (b / 2 + 0.085f), y + h * 0.38f, -0.05f, 0.09f, h * 0.6f, 0.1f); }
            if (fr == DUTT) q(KOPF, haar, 0, bedeckt ? y + h * 0.45f : oben + 0.02f, -t / 2 - (bedeckt ? 0.06f : 0.02f), 0.18f * f, 0.17f * f, 0.17f * f);
            if (fr == IRO && !bedeckt) q(KOPF, haar, 0, oben + 0.05f, -0.03f, 0.08f, 0.2f, t * 1.15f);
            if (fr == LOCKEN && !bedeckt) { q(KOPF, haar, 0, oben + 0.03f, -0.02f, b * 1.16f, 0.13f * f, t * 1.14f); for (int s = -1; s <= 1; s += 2) q(KOPF, haar, s * (b / 2 + 0.03f), y + h * 0.72f, -0.04f, 0.09f, h * 0.55f, t * 0.8f); q(KOPF, haar, 0, m, -t / 2 - 0.04f, b * 1.1f, h * 0.8f, 0.1f); }
        }
        if (fr == AFRO && !bedeckt) { q(KOPF, haar, 0, oben + 0.05f, -0.03f, b * 1.42f, 0.28f * f, t * 1.36f); if (genau) q(KOPF, haar, 0, m + 0.02f, -t * 0.42f, b * 1.38f, h * 0.7f, t * 0.42f); }
        hut(k, y, b, h, t, oben, f, genau);
    }

    private static void hut(Kleid k, float y, float b, float h, float t, float oben, float f, boolean genau) {
        int c = k.hutfarbe, d = dunkler(c, 0.72f);
        switch (k.hut) {
            case MUETZE -> { q(KOPF, c, 0, oben + 0.03f, -0.01f, b * 1.1f, 0.18f * f, t * 1.12f); if (genau) { q(KOPF, d, 0, oben - 0.05f, -0.01f, b * 1.14f, 0.07f, t * 1.16f); q(KOPF, 0xf4f4f0, 0, oben + 0.15f * f, -0.01f, 0.1f, 0.08f, 0.1f); } }
            case HUT, WANDERHUT, STROHHUT -> {
                float rand = k.hut == STROHHUT ? 1.95f : k.hut == WANDERHUT ? 1.6f : 1.5f;
                q(KOPF, c, 0, oben - 0.02f, 0, b * rand, 0.035f, t * rand); q(KOPF, c, 0, oben + 0.07f, 0, b * 1.06f, 0.16f, t * 1.06f);
                if (genau) { q(KOPF, k.hut == STROHHUT ? 0xb04030 : d, 0, oben + 0.025f, 0, b * 1.09f, 0.045f, t * 1.09f); if (k.hut == WANDERHUT) q(KOPF, 0xe8e4d8, b * 0.55f, oben + 0.12f, -0.02f, 0.02f, 0.18f, 0.06f); }
            }
            case CAP, POLIZEI -> {
                float hoch = k.hut == POLIZEI ? 0.13f : 0.12f;
                q(KOPF, c, 0, oben + 0.02f, 0, b * 1.1f, hoch * f, t * 1.1f); q(KOPF, d, 0, oben - 0.025f, t * 0.72f, b * 0.95f, 0.03f, 0.2f * f);
                if (k.hut == POLIZEI && genau) { q(KOPF, c, 0, oben + 0.09f, -0.01f, b * 1.3f, 0.06f, t * 1.26f); q(KOPF, 0xf0c830, 0, oben + 0.04f, t * 0.56f, 0.08f, 0.08f, 0.02f); }
            }
            case HELM -> { q(KOPF, c, 0, oben + 0.04f, 0, b * 1.16f, 0.17f * f, t * 1.18f); q(KOPF, c, 0, oben - 0.03f, 0.05f, b * 1.3f, 0.035f, t * 1.5f); if (genau) q(KOPF, dunkler(c, 0.9f), 0, oben + 0.13f, 0, 0.08f, 0.05f, t * 1.1f); }
            case KOCHHUT -> { q(KOPF, c, 0, oben + 0.05f, 0, b * 1.06f, 0.16f, t * 1.06f); q(KOPF, 0xf8f8f8, 0, oben + 0.2f, 0, b * 1.3f, 0.17f, t * 1.3f); }
            case STIRNBAND -> { if (genau) q(KOPF, c, 0, oben - 0.07f, 0, b * 1.07f, 0.05f, t * 1.09f); }
            case HAUBE -> q(KOPF, c, 0, oben + 0.02f, -0.02f, b * 1.12f, 0.13f, t * 1.12f);
            case BANDANA -> { q(KOPF, c, 0, oben, -0.005f, b * 1.09f, 0.12f, t * 1.1f); if (genau) { q(KOPF, d, 0, oben - 0.06f, -0.005f, b * 1.11f, 0.03f, t * 1.12f); q(KOPF, c, 0.03f, oben - 0.12f, -t * 0.6f, 0.08f, 0.16f, 0.04f); } }
            case KOPFHOERER -> { if (genau) { q(KOPF, c, 0, oben + 0.09f, 0, b * 1.24f, 0.04f, 0.07f); for (int s = -1; s <= 1; s += 2) { q(KOPF, c, s * b * 0.6f, y + h * 0.8f, 0, 0.035f, h * 0.7f, 0.06f); q(KOPF, 0xd84040, s * b * 0.6f, y + h * 0.48f, 0, 0.07f, 0.16f, 0.16f); } } }
            default -> { }
        }
    }
}
