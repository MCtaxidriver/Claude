package ch.blockcity.missions;

import ch.blockcity.GameWorld;
import ch.blockcity.city.CityMap;
import ch.blockcity.world.Landmarks;
import com.badlogic.gdx.math.Vector3;

import java.util.Random;

/** Zufallsgenerator fuer die Auftraege der MISSIONEN-App. Jedes Angebot hat einen eigenen Seed. */
public final class MissionGen {
    private MissionGen() {}

    public static final int LIEFERUNG = 0, FAHRGAST = 1, AUTO = 2, SAMMELN = 3, SCHULDNER = 4, FOTO = 5, N = 6;
    public static final String[] KIND = {"LIEFERUNG", "FAHRGAST", "AUTO ZURÜCK", "SAMMELN", "SCHULDNER", "FOTOAUFTRAG"};

    /** Ein Angebot. Alle Texte sind fertig gebaut (keine Allokation beim Zeichnen). */
    public static final class Offer {
        public int template, stars, reward, dist, count, gang;
        public long seed;
        public float limit;           // Sekunden, 0 = keins
        public boolean urgent, fragile, hot, fast, careful;
        public String title, desc, aName, bName, person, item, meta;
        public final Vector3 a = new Vector3(), b = new Vector3();
        public float yaw;
    }

    private static final String[] FIRST = {"Beat", "Heidi", "Ruedi", "Vreni", "Hanspeter", "Lucia", "Marco", "Sandra", "Urs", "Nadine", "Kurt", "Elsbeth", "Reto", "Mirjam", "Fritz", "Carla", "Dario", "Yvonne"};
    private static final String[] LAST = {"Meier", "Brunner", "Keller", "Gerber", "Zürcher", "Baumann", "Frei", "Huber", "Steiner", "Berger", "Moser", "Weber", "Lüthi", "Straub"};
    private static final String[] STREET = {"Rosen", "Linden", "Bahnhof", "Mühle", "Bach", "Kirch", "Berg", "Seeblick", "Hafen", "Schul", "Dorf", "Birken", "Sonnen", "Gerber", "Post"};
    private static final String[] STREET2 = {"strasse", "weg", "gasse", "platz", "allee"};
    private static final String[] PARCEL = {"ein Paket", "einen Koffer", "eine Pizza", "einen Blumenstrauss", "ein Ersatzteil", "eine Torte", "einen Briefumschlag", "eine Kiste Äpfel", "einen Laptop", "ein Geschenk"};
    private static final String[] PARCEL_ART = {"Paket", "Koffer", "Pizza", "Blumenstrauss", "Ersatzteil", "Torte", "Umschlag", "Apfelkiste", "Laptop", "Geschenk"};
    private static final String[] ITEMS = {"Flaschen", "Päckli", "Ersatzteile", "Briefe", "Werkzeuge", "Pilze", "Zeitungen", "Rucksäcke"};
    private static final String[] BRAND = {"Pico", "Limousine", "Kombi", "Pickup"};

    private static final Vector3 T = new Vector3();

    private static String pick(Random r, String[] a) { return a[r.nextInt(a.length)]; }
    private static String person(Random r) { return pick(r, FIRST) + " " + pick(r, LAST); }

    /** Wahl eines Ortes im Ring [minD,maxD] um (cx,cz). Mal ein echter Ort (POI/Landmark), mal eine Adresse am Strassenrand. */
    private static boolean spot(GameWorld w, Random r, float cx, float cz, float minD, float maxD, boolean poiOk, Vector3 out, String[] nameOut) {
        if (poiOk && r.nextFloat() < 0.55f) {
            int n = w.city.pois.size, start = n > 0 ? r.nextInt(n) : 0;
            for (int i = 0; i < n; i++) {
                CityMap.PointOfInterest p = w.city.pois.get((start + i) % n);
                if (p.type.equals("boat_slot") || p.type.equals("spawn") || p.type.equals("ramp") || p.type.equals("stunt") || p.type.equals("airport")) continue;
                float d = (float) Math.hypot(p.pos.x - cx, p.pos.z - cz);
                if (d < minD || d > maxD) continue;
                out.set(p.pos.x, 0, p.pos.z);
                nameOut[0] = p.name.replaceAll(" (zu kaufen )?\\(.*\\)$", ""); // Häuser tragen Preis und Garagenplätze im Namen
                return true;
            }
            Landmarks lm = Landmarks.get(w);
            if (lm != null && lm.list.size > 0) {
                int m = lm.list.size, s2 = r.nextInt(m);
                for (int i = 0; i < m; i++) {
                    Landmarks.Lm l = lm.list.get((s2 + i) % m);
                    float d = (float) Math.hypot(l.x - cx, l.z - cz);
                    if (d < minD || d > maxD || l.name == null) continue;
                    out.set(l.x, 0, l.z); nameOut[0] = l.name; return true;
                }
            }
        }
        if (Places.randomCurbAround(w.city, r, cx, cz, minD, maxD, out) || Places.randomRoadAround(w.city, r, cx, cz, minD, maxD, out)) {
            nameOut[0] = pick(r, STREET) + pick(r, STREET2) + " " + (1 + r.nextInt(60));
            return true;
        }
        return false;
    }

    private static void fmtM(StringBuilder sb, int m) {
        if (m >= 1000) { sb.append(m / 1000).append('.').append((m % 1000) / 100).append(" km"); } else sb.append(m).append(" m");
    }

    /** Erzeugt ein Angebot; null, wenn kein passender Ort gefunden wurde. completed steuert die Schwierigkeit. */
    public static Offer make(GameWorld w, long seed, int completed, int template) {
        Random r = new Random(seed);
        Offer o = new Offer();
        o.seed = seed; o.template = template;
        float px = w.player.pos.x, pz = w.player.pos.z;
        String[] nm = new String[1];
        int diff = Math.min(4, completed / 4); // 0..4 steigt langsam
        o.person = person(r);
        float legA;
        switch (template) {
            case LIEFERUNG:
            case FAHRGAST:
            case AUTO:
                if (!spot(w, r, px, pz, 120f, 500f, template != FAHRGAST, o.a, nm)) return null;
                o.aName = nm[0];
                float bMin = 300f, bMax = Math.min(1000f, 450f + 120f * diff + 350f);
                if (template == AUTO) {
                    // Ziel: Garage / Autoverwertung
                    boolean found = false;
                    for (CityMap.PointOfInterest p : w.city.pois) {
                        if (!(p.type.equals("garage") || p.type.equals("chop_shop"))) continue;
                        float d = (float) Math.hypot(p.pos.x - o.a.x, p.pos.z - o.a.z);
                        if (d >= 200f && d <= 1200f && (!found || r.nextBoolean())) { o.b.set(p.pos.x, 0, p.pos.z); o.bName = p.name; found = true; }
                    }
                    if (!found && !spot(w, r, o.a.x, o.a.z, 250f, 800f, true, o.b, nm)) return null;
                    if (!found) o.bName = nm[0];
                } else {
                    if (!spot(w, r, o.a.x, o.a.z, bMin, bMax, template == LIEFERUNG, o.b, nm)) return null;
                    o.bName = nm[0];
                }
                o.dist = (int) (Math.hypot(o.a.x - px, o.a.z - pz) + Math.hypot(o.b.x - o.a.x, o.b.z - o.a.z));
                break;
            default:
                if (!spot(w, r, px, pz, 300f, 1200f, true, o.a, nm)) return null;
                o.aName = nm[0];
                o.dist = (int) Math.hypot(o.a.x - px, o.a.z - pz);
                if (template == SCHULDNER) {
                    if (!spot(w, r, o.a.x, o.a.z, 250f, 700f, true, o.b, nm)) return null;
                    o.bName = nm[0];
                    o.dist += (int) Math.hypot(o.b.x - o.a.x, o.b.z - o.a.z);
                }
        }
        o.yaw = Places.roadYaw(w.city, o.a.x, o.a.z);
        float base = 0f, mult = 1f;
        int star = 1 + diff / 2;
        StringBuilder sb = new StringBuilder(64);
        int pi = r.nextInt(PARCEL.length), v = r.nextInt(3);
        switch (template) {
            case LIEFERUNG: {
                o.item = PARCEL_ART[pi];
                o.hot = pi == 2 && r.nextBoolean();
                o.fragile = !o.hot && r.nextFloat() < 0.4f;
                o.urgent = !o.hot && !o.fragile ? r.nextFloat() < 0.5f : r.nextFloat() < 0.3f;
                if (o.hot) o.urgent = true;
                String[] t = {"Kurierfahrt", "Lieferung", "Express-Job"};
                o.title = (o.hot ? "Heisse " + o.item : o.fragile ? "Zerbrechlich: " + o.item : o.urgent ? "Eilige Lieferung" : t[v]);
                String[] d = {"Hol bei " + o.aName + " " + PARCEL[pi] + " ab. Ziel: " + o.bName + ".",
                        o.person + " wartet bei " + o.bName + " auf " + PARCEL[pi] + ".",
                        "Abholen: " + o.aName + ". Abgeben: " + o.bName + "."};
                o.desc = d[v];
                if (o.fragile) { mult += 0.25f; star++; o.meta = "Vorsicht, nicht crashen"; }
                if (o.urgent) { mult += 0.3f; star++; o.meta = o.hot ? "Muss heiss ankommen" : "Zeitlimit"; }
                break;
            }
            case FAHRGAST: {
                o.fast = r.nextFloat() < 0.4f; o.careful = !o.fast && r.nextFloat() < 0.5f;
                String[] t = {"Fahrgast", "Fahrdienst", "Mitfahrt"};
                o.title = o.fast ? "Schneller Fahrgast" : o.careful ? "Sanfte Fahrt" : t[v];
                String[] d = {o.person + " steht bei " + o.aName + " und will nach " + o.bName + ".",
                        "Fahr " + o.person + " von " + o.aName + " zu " + o.bName + ".",
                        "Ein Fahrgast wartet am Strassenrand. Ziel: " + o.bName + "."};
                o.desc = d[v];
                if (o.fast) { mult += 0.3f; star++; o.meta = "Hat es eilig"; }
                if (o.careful) { mult += 0.2f; star++; o.meta = "Bitte sanft fahren"; }
                break;
            }
            case AUTO: {
                o.count = Math.min(3, r.nextInt(2) + (diff + 1) / 2);
                o.gang = r.nextInt(3);
                o.item = pick(r, BRAND);
                String[] t = {"Auto zurückholen", "Gestohlener Wagen", "Wagen auftreiben"};
                o.title = t[v];
                String[] d = {"Der " + o.item + " von " + o.person + " steht bei " + o.aName + ". Bring ihn zu: " + o.bName + ".",
                        "Ein geklauter " + o.item + " parkt bei " + o.aName + ". Abliefern: " + o.bName + ".",
                        "Hol den Wagen (" + o.item + ") bei " + o.aName + " ab und bring ihn zu " + o.bName + "."};
                o.desc = d[v];
                if (o.count > 0) { mult += 0.35f * o.count; star += o.count; o.meta = o.count + " Wachen"; } else o.meta = "Unbewacht";
                break;
            }
            case SAMMELN: {
                o.item = pick(r, ITEMS); o.count = 3; o.urgent = true;
                String[] t = {"Sammeljob", "Einsammeln", "Botengang zu Fuss"};
                o.title = t[v];
                String[] d = {"Finde 3 " + o.item + " rund um " + o.aName + ", bevor die Zeit abläuft.",
                        o.person + " hat 3 " + o.item + " verloren. Such sie bei " + o.aName + ".",
                        "Sammle 3 " + o.item + " ein. Gebiet: " + o.aName + "."};
                o.desc = d[v];
                mult += 0.1f; o.meta = "Zu Fuss";
                break;
            }
            case SCHULDNER: {
                o.item = person(r);
                String[] t = {"Schuldner", "Geld eintreiben", "Inkasso"};
                o.title = t[v];
                String[] d = {o.item + " schuldet " + o.person + " Geld. Such ihn bei " + o.aName + " und hol es.",
                        "Hau " + o.item + " um und bring das Geld zu " + o.bName + ".",
                        "Der Schuldner treibt sich bei " + o.aName + " herum. Abliefern: " + o.bName + "."};
                o.desc = d[v];
                mult += 0.3f; star++; o.meta = "Kampf";
                break;
            }
            default: {
                o.item = o.aName;
                String[] t = {"Fotoauftrag", "Erinnerungsfoto", "Postkarten-Motiv"};
                o.title = t[v];
                String[] d = {"Geh zu " + o.aName + " und mach dort ein Foto mit der KAMERA-App.",
                        o.person + " möchte ein Bild von " + o.aName + ". Foto mit der KAMERA-App.",
                        "Motiv: " + o.aName + ". Vor Ort die KAMERA-App öffnen."};
                o.desc = d[v];
                o.meta = "KAMERA-App";
                break;
            }
        }
        // Zeitlimit: Fahrzeit grob 9 m/s plus Puffer, fuer Fusswege 4.5 m/s
        float mps = template == SAMMELN || template == FOTO || template == SCHULDNER ? 5f : 11f;
        if (o.urgent || o.fast) {
            float legs = template == SAMMELN ? 0 : o.dist;
            o.limit = template == SAMMELN ? 70f + diff * -5f : Math.max(40f, legs / mps * (1.15f - 0.03f * diff) + 25f);
        }
        base = 250f + o.dist * 0.9f; // Balancing: ca. CHF 6'000 bis 10'000 pro Stunde mit Missionen
        o.reward = (int) (base * mult * (1f + 0.08f * diff));
        o.reward = Math.max(300, Math.min(3000, Math.round(o.reward / 50f) * 50));
        o.stars = Math.max(1, Math.min(5, star));
        sb.setLength(0); fmtM(sb, o.dist);
        return o;
    }

    public static String fmtDist(int m) {
        StringBuilder sb = new StringBuilder(10); fmtM(sb, m); return sb.toString();
    }

    /** Naechstes Angebot einer zufaelligen Vorlage (versucht mehrere). */
    /** usedMask: Bit t gesetzt = Vorlage t in dieser Runde schon vergeben. */
    public static Offer makeAny(GameWorld w, Random master, int completed, int usedMask) {
        for (int tries = 0; tries < 16; tries++) {
            int t = master.nextInt(N);
            if ((usedMask & (1 << t)) != 0 && tries < 12) continue;
            Offer o = make(w, master.nextLong(), completed, t);
            if (o != null) return o;
        }
        return null;
    }
}
