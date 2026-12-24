package ch.blockcity.entity;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;

import java.util.Random;

/** Aussehen der Klötzchen-Menschen: Frisur, Bart, Brille, Hut, Körperbau (Teile des Modells "human" werden pro Instanz ein-/ausgeschaltet). */
public final class HumanLook {
    public static final int BALD = 0, SHORT = 1, LONG = 2, PONY = 3, BUZZ = 4, AFRO = 5, CAP = 6, IRO = 7, DUTT = 8, LOCKEN = 9;
    /** Schnitte beim Coiffeur, in der Reihenfolge des Menüs. */
    public static final int[] SCHNITT = {SHORT, BUZZ, LOCKEN, AFRO, LONG, PONY, DUTT, IRO, BALD};
    public static final String[] SCHNITT_NAME = {"Kurz", "Ganz kurz", "Locken", "Afro", "Lang", "Rossschwanz", "Dutt", "Irokese", "Glatze"}, BART_NAME = {"Rasiert", "Schnauz", "Vollbart"};
    public static final int HAT_NONE = 0, HAT_BEANIE = 1, HAT_HAT = 2;
    private static final Color[] HAT_COLORS = {
            new Color(0.55f, 0.15f, 0.15f, 1), new Color(0.15f, 0.25f, 0.5f, 1), new Color(0.2f, 0.2f, 0.22f, 1),
            new Color(0.85f, 0.75f, 0.3f, 1), new Color(0.2f, 0.5f, 0.3f, 1), new Color(0.9f, 0.9f, 0.9f, 1)};

    private HumanLook() {}

    /**
     * @param hair Frisur (BALD..CAP), @param hat HAT_*, @param build Breite 0.88..1.1 (Frau ~0.9), @param female schlankere Arme/Beine
     */
    public static void apply(ModelInstance mi, int hair, boolean beard, boolean glasses, int hat, float build, boolean female) {
        if (mi == null) return;
        Node h = mi.getNode("hair");
        if (h != null) {
            for (int i = 0; i < h.parts.size; i++) {
                NodePart np = h.parts.get(i);
                String id = np.meshPart.id;
                boolean on;
                switch (id) {
                    case "hair": on = hair != BALD && hair != IRO && hair != CAP && hair != AFRO && hat != HAT_HAT && hat != HAT_BEANIE; break;
                    case "h_short_b": on = hair == SHORT || hair == PONY || hair == DUTT || hair == BUZZ ? hair != BUZZ : false; break;
                    case "h_long": on = hair == LONG; break;
                    case "h_pony": on = hair == PONY; break;
                    case "h_iro": on = hair == IRO; break;
                    case "h_dutt": on = hair == DUTT; break;
                    case "h_locken": on = hair == LOCKEN; break;
                    case "h_schnauz": on = false; break;
                    case "h_afro": on = hair == AFRO && hat == HAT_NONE; break;
                    case "h_cap": on = hair == CAP; break;
                    case "h_beard": on = beard; break;
                    case "a_glasses": on = glasses; break;
                    case "a_beanie": on = hat == HAT_BEANIE; break;
                    case "a_hat": on = hat == HAT_HAT; break;
                    default: on = np.enabled;
                }
                np.enabled = on;
            }
            // Frisuren mit eigener Oberseite: Buzz zeigt nur die flache Kappe -> Oberseite aktiv lassen
            if (hair == BUZZ && hat == HAT_NONE) h.parts.get(0).enabled = true;
            if ((hair == LONG || hair == PONY) && hat == HAT_NONE) h.parts.get(0).enabled = true;
        }
        float w = build, a = female ? 0.82f * build : build, l = female ? 0.9f * build : build;
        scale(mi.getNode("torso"), female ? w * 0.88f : w, 1f, female ? 0.93f : 1f);
        scale(mi.getNode("armL"), a, 1f, a);
        scale(mi.getNode("armR"), a, 1f, a);
        scale(mi.getNode("legL"), l, 1f, l);
        scale(mi.getNode("legR"), l, 1f, l);
        scale(mi.getNode("head"), female ? 0.95f : 1f, 1f, female ? 0.95f : 1f);
        mi.calculateTransforms();
    }

    /** Shop-Accessoires (Hut/Brille, 0 = keiner) am Kopf ein-/ausblenden. Hut ersetzt Haar-Oberseite nicht, sitzt darueber. */
    public static final String[] HATS = {null, "x_cap", "x_cowboy", "x_top", "x_helm", "x_crown"};
    public static final String[] GLASSES = {null, "x_sun", "x_ski", "x_lese", "x_pilot", "x_disco", "x_party"};

    public static void setAccessories(ModelInstance mi, int hat, int glasses) {
        if (mi == null) return;
        Node h = mi.getNode("hair");
        if (h == null) return;
        for (int i = 0; i < h.parts.size; i++) {
            NodePart np = h.parts.get(i);
            String id = np.meshPart.id;
            if (id.startsWith("x_")) {
                np.enabled = (hat > 0 && hat < HATS.length && id.equals(HATS[hat])) || (glasses > 0 && glasses < GLASSES.length && id.equals(GLASSES[glasses]));
            }
        }
        // Hut verdeckt Haar-Oberseite/Zusatzteile nicht aktiv: Haare unter dem Hut ausblenden
        if (hat > 0 && hat < HATS.length) {
            for (int i = 0; i < h.parts.size; i++) {
                String id = h.parts.get(i).meshPart.id;
                if (id.equals("hair") || id.equals("h_afro") || id.equals("h_iro") || id.equals("h_dutt") || id.equals("h_cap") || id.equals("a_hat") || id.equals("a_beanie")) h.parts.get(i).enabled = false;
            }
        }
    }

    /** Der ganze Kopf der Spielfigur: Schnitt, Bart (0 rasiert, 1 Schnauz, 2 Vollbart), Hut und Brille. */
    public static void kopf(ModelInstance mi, int frisur, int bart, int hat, int glasses) {
        if (mi == null) return;
        apply(mi, frisur, bart == 2, false, HAT_NONE, 1, false);
        Node h = mi.getNode("hair");
        if (h != null) for (int i = 0; i < h.parts.size; i++) if (h.parts.get(i).meshPart.id.equals("h_schnauz")) h.parts.get(i).enabled = bart == 1;
        setAccessories(mi, hat, glasses);
    }

    private static void scale(Node n, float x, float y, float z) {
        if (n != null) n.scale.set(x, y, z);
    }

    /** Zufälliger Look für Fussgänger. Setzt auch Schuh-/Hutfarbe. Keine Allokation pro Frame nötig (nur bei Spawn). */
    public static void randomize(ModelInstance mi, Random r) {
        if (mi == null) return;
        boolean female = r.nextFloat() < 0.5f;
        int hair;
        float x = r.nextFloat();
        if (female) hair = x < 0.45f ? LONG : x < 0.7f ? PONY : x < 0.85f ? SHORT : x < 0.93f ? AFRO : BUZZ;
        else hair = x < 0.4f ? SHORT : x < 0.6f ? BUZZ : x < 0.72f ? CAP : x < 0.8f ? AFRO : x < 0.9f ? BALD : LONG;
        boolean beard = !female && r.nextFloat() < 0.22f;
        boolean glasses = r.nextFloat() < 0.14f;
        float hx = r.nextFloat();
        int hat = hx < 0.07f ? HAT_BEANIE : hx < 0.12f ? HAT_HAT : HAT_NONE;
        float build = 0.92f + r.nextFloat() * 0.18f;
        apply(mi, hair, beard, glasses, hat, build, female);
        Material acc = mi.getMaterial("acc");
        if (acc != null) {
            Color c = HAT_COLORS[r.nextInt(HAT_COLORS.length)];
            ColorAttribute ca = (ColorAttribute) acc.get(ColorAttribute.Diffuse);
            if (ca != null) ca.color.set(c); else acc.set(ColorAttribute.createDiffuse(c));
        }
        // Schuhe: meist dunkel, manchmal bunt (Material "dark" teilt sich mit Brille -> nur dunkle Varianten)
    }
}
