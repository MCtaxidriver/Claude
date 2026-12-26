package ch.blockcity.audio;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.Klaenge.Klang;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.systems.GameListener;
import ch.blockcity.systems.GameSystem;
import ch.blockcity.ui.Settings;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;

import java.util.ArrayDeque;

/**
 * Spielt alle Klänge. Ein Hintergrundfaden erzeugt sie beim ersten Start (siehe {@link Klaenge}) und legt sie als WAV ab,
 * danach lade ich pro Bild höchstens zwei. Statische API: {@link #play}, {@link #playAt} und die Ereignisse weiter unten.
 * Einzelklänge und Schleifen teilen sich zwölf Stimmen, das wichtigere Geräusch verdrängt das unwichtigere.
 * Ohne Tongerät passiert einfach nichts.
 */
public class AudioSystem implements GameSystem, GameListener {
    /** Bei jeder Änderung an der Synthese hochzählen, dann entstehen die Dateien neu und die alten verschwinden. */
    static final String VER = "v6";
    static final int STIMMEN = 12, SCHLEIFEN = 8;
    private static final boolean LOG = System.getenv("BLOCKCITY_TON") != null; // Debug: jedes Ereignis protokollieren
    private static final Object BAUPLATZ = new Object();
    private static AudioSystem inst;

    final GameWorld world;
    private final boolean enabled;
    private volatile boolean zu;
    private final Array<Klang> alle = Klaenge.neu();
    private final ObjectMap<String, Klang> klaenge = Klaenge.verzeichnis(alle);
    private static final class Datei { final Klang k; final int v, musik; final float dauer; Datei(Klang k, int v, int musik, float dauer) { this.k = k; this.v = v; this.musik = musik; this.dauer = dauer; } }
    private final ArrayDeque<Datei> bereit = new ArrayDeque<>();
    private void melde(Datei d) { synchronized (bereit) { bereit.add(d); } }
    /** Im Browser rechne ich keine Klänge aus, dort liegen sie fertig neben dem Spiel. */
    public static boolean mitgeliefert;
    private final ObjectMap<String, String> liste = new ObjectMap<>();
    private final java.util.Random rnd = new java.util.Random();
    private final Fahrton fahrton;
    private final Umgebung umgebung;

    public AudioSystem(GameWorld w) {
        this.world = w;
        boolean ok = false;
        try { ok = Gdx.audio != null && Gdx.files != null; } catch (Throwable ignored) {}
        enabled = ok;
        inst = this;
        for (int i = 0; i < stimmen.length; i++) stimmen[i] = new Stimme();
        for (int i = 0; i < rollen.length; i++) rollen[i] = new Rolle();
        for (int i = 0; i < spaeter.length; i++) spaeter[i] = new Spaeter();
        fahrton = new Fahrton(this); umgebung = new Umgebung(this);
        if (!enabled) return;
        if (mitgeliefert) { ausListe(); return; }
        Thread t = new Thread(this::erzeugen, "sfx-gen");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    Klang klang(String name) { return klaenge.get(name); }

    // ---------- Erzeugen und Laden ----------
    /** Zeilen der Form "name endung dauer", geschrieben von scripts/build-web.sh. */
    private void ausListe() {
        FileHandle f = Gdx.files.internal("sfx/liste.txt");
        if (!f.exists()) return;
        ObjectMap<String, Float> dauer = new ObjectMap<>();
        for (String z : f.readString("UTF-8").split("\n")) {
            String[] p = z.trim().split(" ");
            if (p.length == 3) { liste.put(p[0], p[0] + "." + p[1]); dauer.put(p[0], Float.parseFloat(p[2])); }
        }
        for (Klang k : alle) for (int v = 0; v < k.varianten; v++) if (dauer.containsKey(k.datei(v))) melde(new Datei(k, v, -1, dauer.get(k.datei(v))));
        for (int m = 0; m < Musik.NAMEN.length; m++) if (dauer.containsKey(Musik.NAMEN[m])) melde(new Datei(null, 0, m, 0));
    }
    private FileHandle quelle(String name) { return mitgeliefert ? Gdx.files.internal("sfx/" + liste.get(name)) : Gdx.files.local(datei(name)); }

    private static String datei(String name) { return "sfx/" + name + "_" + VER + ".wav"; }

    private void erzeugen() {
        synchronized (BAUPLATZ) {
            long t0 = System.nanoTime();
            int neu = 0;
            try {
                for (FileHandle f : Gdx.files.local("sfx").list()) if (!f.name().endsWith("_" + VER + ".wav")) f.delete();
            } catch (Throwable ignored) {}
            for (Klang k : alle) for (int v = 0; v < k.varianten && !zu; v++) {
                float d = ablegen(k.datei(v), k, v);
                if (d < 0) { neu++; d = -d; }
                if (d > 0) melde(new Datei(k, v, -1, d));
            }
            for (int m = 0; m < Musik.NAMEN.length && !zu; m++) if (ablegen(Musik.NAMEN[m], null, m) != 0) melde(new Datei(null, 0, m, 0));
            if (LOG) System.out.println("[TON] bereit nach " + (System.nanoTime() - t0) / 1000000 + " ms, neu erzeugt: " + neu);
        }
    }

    /** Schreibt den Klang, falls er fehlt. Gibt die Dauer zurück, negativ wenn neu erzeugt, 0 bei Fehler. */
    private float ablegen(String name, Klang k, int v) {
        try {
            FileHandle f = Gdx.files.local(datei(name));
            int sr = k == null ? Synth.SR : k.sr;
            if (f.exists() && f.length() > 100) return (f.length() - 44) / 2f / sr;
            float[] o = k == null ? Musik.stueck(new Synth(sr, 5 + v), name) : k.mach(v);
            // Zuerst unter anderem Namen, damit nach einem Abbruch keine halbe Datei liegen bleibt
            FileHandle halb = Gdx.files.local("sfx/" + name + "_" + System.nanoTime() + ".teil");
            halb.writeBytes(Synth.wav(o, sr), false);
            halb.moveTo(f);
            return -o.length / (float) sr;
        } catch (Throwable t) { if (LOG) t.printStackTrace(System.out); return 0; }
    }

    private void ladeEinen() {
        Datei d;
        synchronized (bereit) { d = bereit.poll(); }
        if (d == null) return;
        try {
            if (d.musik >= 0) { Music m = Gdx.audio.newMusic(quelle(Musik.NAMEN[d.musik])); m.setLooping(true); musik[d.musik] = m; }
            else { d.k.toene[d.v] = Gdx.audio.newSound(quelle(d.k.datei(d.v))); d.k.dauer[d.v] = d.dauer; d.k.geladen++; }
        } catch (Throwable t) { if (LOG) System.out.println("[TON] lädt nicht: " + (d.k == null ? Musik.NAMEN[d.musik] : d.k.datei(d.v))); }
    }

    // ---------- Stimmen ----------
    private static final class Stimme { Klang k; Sound s; long id, von, bis; int rang; }
    private final Stimme[] stimmen = new Stimme[STIMMEN];
    private int schleifenAn, hoechst;

    /** Spielt eine Variante, sofern Abstand und freie Stimmen es zulassen. */
    boolean spiele(Klang k, float laut, float pan, float hoehe, int rang) {
        if (!enabled || k == null || k.geladen == 0) { if (LOG && k != null) System.out.println("[TON] noch nicht geladen: " + k.name); return false; }
        float v = Math.min(1, laut * k.laut) * Settings.volume;
        if (v < 0.012f) return false;
        long jetzt = System.nanoTime();
        if (jetzt - k.zuletzt < k.abstand * 1000000L) return false;
        // Platz suchen: gleiche Klänge begrenzen, sonst freie Stimme, sonst die unwichtigste verdrängen
        int belegt = 0, gleiche = 0;
        Stimme frei = null, alt = null, schwach = null;
        for (Stimme s : stimmen) {
            if (s.k == null || s.bis < jetzt) { s.k = null; if (frei == null) frei = s; continue; }
            belegt++;
            if (s.k == k) { gleiche++; if (alt == null || s.von < alt.von) alt = s; }
            if (s.rang <= rang && (schwach == null || s.rang < schwach.rang || s.rang == schwach.rang && s.von < schwach.von)) schwach = s;
        }
        Stimme s = frei;
        if (gleiche >= k.gleich) s = stopp(alt);
        else if (belegt + schleifenAn >= STIMMEN || s == null) { if (schwach == null) return false; s = stopp(schwach); }
        int n = k.varianten, i = n == 1 ? 0 : rnd.nextInt(n);
        if (i == k.letzte && n > 1) i = (i + 1) % n;
        while (k.toene[i] == null) i = (i + 1) % n;
        k.letzte = i; k.zuletzt = jetzt;
        float h = Math.max(0.5f, Math.min(2, hoehe * (1 + k.streu * (rnd.nextFloat() * 2 - 1))));
        try { s.id = k.toene[i].play(v, h, pan); } catch (Throwable t) { return false; }
        if (s.id < 0) return false;
        s.k = k; s.s = k.toene[i]; s.von = jetzt; s.bis = jetzt + (long) (k.dauer[i] / h * 1e9f); s.rang = rang;
        int an = belegt + (s == frei ? 1 : 0) + schleifenAn;
        hoechst = Math.max(hoechst, an);
        if (LOG) System.out.println("[TON] " + k.name + i + " laut=" + Math.round(v * 100) + " pan=" + Math.round(pan * 100) + " hoehe=" + Math.round(h * 100) + " stimmen=" + an);
        return true;
    }
    private static Stimme stopp(Stimme s) { try { s.s.stop(s.id); } catch (Throwable ignored) {} s.k = null; return s; }

    // ---------- Schleifen ----------
    /** Jede Rolle spielt höchstens eine Schleife. Die Reihenfolge ist der Rang: Was hinten steht, fällt zuerst weg. */
    static final int LAST = 0, HOCH = 1, SCHUB = 2, LEER = 3, SIRENE = 4, RUTSCHEN = 5, ALARM = 6, REGEN = 7, ROLLEN = 8, WIND = 9, GEGEND = 10, VERKEHR = 11, VERKEHR2 = 12, GEGEND2 = 13;
    private static final class Rolle { Klang k, soll; Sound s; long id = -1; float laut, ziel, hoehe = 1, pan, gesetzt, gesetztH, gesetztP, stumm; boolean gerufen; }
    private final Rolle[] rollen = new Rolle[14];

    /** Jeden Frame rufen, solange die Schleife klingen soll. Ohne Ruf blendet sie von selber aus. */
    void schleife(int rolle, Klang k, float laut, float hoehe, float pan) {
        Rolle r = rollen[rolle];
        r.soll = k; r.ziel = Math.min(1, Math.max(0, laut)); r.pan = pan; r.gerufen = true;
        if (k == r.k) r.hoehe = Math.max(0.5f, Math.min(2, hoehe)); else if (r.id < 0) r.hoehe = Math.max(0.5f, Math.min(2, hoehe));
    }

    private void schleifen(float dt, boolean still) {
        int n = 0;
        for (int i = 0; i < rollen.length; i++) {
            Rolle r = rollen[i];
            boolean will = r.gerufen && !still && r.ziel > 0.004f && r.soll != null && r.soll.geladen > 0 && n < SCHLEIFEN;
            r.gerufen = false;
            if (will) n++;
            float ziel = will && r.k == r.soll ? r.ziel : 0;
            float tempo = still ? 14 : i <= LEER ? 9 : i == RUTSCHEN ? 7 : 2.5f;
            if (r.k != r.soll) tempo = Math.max(tempo, 7);
            r.laut += Math.max(-tempo * dt, Math.min(tempo * dt, ziel - r.laut));
            r.stumm = r.laut <= 0.004f ? r.stumm + dt : 0;
            // Kurze Pausen (Gangwechsel) überbrückt die Schleife stumm, sonst müsste sie dauernd neu anlaufen
            if (r.id >= 0 && ziel == 0 && r.laut <= 0.004f && (r.stumm > 1.5f || still || r.k != r.soll || n >= SCHLEIFEN)) { try { r.s.stop(r.id); } catch (Throwable ignored) {} r.id = -1; r.k = null; }
            if (will && r.id < 0) {
                if (offen() >= STIMMEN) { Stimme weg = null; for (Stimme s : stimmen) if (s.k != null && (weg == null || s.rang < weg.rang)) weg = s; if (weg != null) stopp(weg); }
                r.k = r.soll; r.s = r.k.toene[0]; r.laut = 0; r.gesetzt = 0; r.gesetztH = r.hoehe; r.gesetztP = r.pan;
                try { r.id = r.s.loop(0, r.hoehe, r.pan); } catch (Throwable t) { r.id = -1; }
                if (LOG && r.id >= 0) System.out.println("[TON] Schleife " + r.k.name + " an");
            }
            if (r.id < 0) continue;
            float v = r.laut * Settings.volume;
            try {
                if (Math.abs(v - r.gesetzt) > 0.006f || Math.abs(r.pan - r.gesetztP) > 0.05f || v == 0 && r.gesetzt != 0) { r.s.setPan(r.id, r.pan, v); r.gesetzt = v; r.gesetztP = r.pan; }
                if (Math.abs(r.hoehe - r.gesetztH) > 0.004f) { r.s.setPitch(r.id, r.hoehe); r.gesetztH = r.hoehe; }
            } catch (Throwable ignored) {}
        }
        schleifenAn = 0;
        for (Rolle r : rollen) if (r.id >= 0) schleifenAn++;
        hoechst = Math.max(hoechst, offen());
    }
    /** Alles, was gerade klingt, Schleifen und Einzelklänge zusammen. */
    private int offen() {
        long jetzt = System.nanoTime(); int n = 0;
        for (Stimme s : stimmen) { if (s.k != null && s.bis < jetzt) s.k = null; if (s.k != null) n++; }
        for (Rolle r : rollen) if (r.id >= 0) n++;
        return n;
    }

    // ---------- Später ----------
    private static final class Spaeter { Klang k; float in, laut, pan, hoehe; }
    private final Spaeter[] spaeter = new Spaeter[16];
    void spaeter(String name, float in, float laut, float pan, float hoehe) {
        for (Spaeter s : spaeter) if (s.k == null) { s.k = klang(name); s.in = in; s.laut = laut; s.pan = pan; s.hoehe = hoehe; return; }
    }

    // ---------- Ort ----------
    float ortLaut, ortPan, ortWeit;
    private boolean ichDrin;
    /** Lautstärke und Richtung für einen Punkt der Welt, Ergebnis in ortLaut, ortPan und ortWeit. */
    boolean ort(Vector3 p, float weit) {
        Vector3 c = world.camera.cam.position, dir = world.camera.cam.direction;
        float dx = p.x - c.x, dy = p.y - c.y, dz = p.z - c.z, d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        ortWeit = d; ortLaut = 0;
        if (d >= weit) return false;
        float k = 1 - d / weit, rx = -dir.z, rz = dir.x, rl = (float) Math.sqrt(rx * rx + rz * rz);
        ortPan = rl > 1e-3f && d > 1 ? Math.max(-1, Math.min(1, (dx * rx + dz * rz) / rl / d)) * 0.8f * Math.min(1, d / 6) : 0;
        ortLaut = k * k * (dumpf(p) ? 0.35f : 1);
        return true;
    }
    /** Steht eine Hauswand zwischen mir und dem Punkt? */
    boolean dumpf(Vector3 p) { return world.city.innen != null && world.city.innen.drin(p) != ichDrin; }
    boolean ichDrin() { return ichDrin; }
    /** Untergrund an einem Punkt, Nummer aus {@link Klaenge#BODEN}. */
    int boden(Vector3 p) { return umgebung.boden(p); }

    // ------------------------------------------------------------ statische API

    /** Einmaliger Klang ohne Ort (Oberfläche, Geld ...). Alle Namen stehen in {@link Klaenge}. */
    public static void play(GameWorld w, String name, float volume) { play(name, volume, 1); }

    /** Wie {@link #play(GameWorld, String, float)} mit eigener Tonhöhe (1 = normal). */
    public static void play(String name, float volume, float pitch) {
        AudioSystem a = inst;
        if (a == null) return;
        Klang k = a.klang(name);
        if (k == null) { if (LOG) System.out.println("[TON] unbekannt: " + name); return; }
        a.spiele(k, volume, 0, pitch, k.rang);
    }

    /** Klang an einem Ort der Welt. */
    public static void playAt(String name, Vector3 pos, float volume) { playAt(name, pos, volume, 1); }
    public static void playAt(String name, Vector3 pos, float volume, float pitch) {
        AudioSystem a = inst;
        if (a == null || !a.enabled || pos == null) return;
        try {
            Klang k = a.klang(name);
            if (k == null) { if (LOG) System.out.println("[TON] unbekannt: " + name); return; }
            a.an(k, pos, volume, pitch, k.rang);
        } catch (Throwable ignored) {}
    }
    void an(Klang k, Vector3 pos, float laut, float hoehe, int rang) { if (ort(pos, k.weit > 0 ? k.weit : 60)) spiele(k, laut * ortLaut, ortPan, hoehe, rang); }

    /** Mündungsknall. Weit weg oder hinter einer Wand nur noch ein dumpfer Schlag, im Zimmer kommt der Nachhall dazu. */
    public static void schuss(Vector3 at, int waffe) {
        AudioSystem a = inst;
        if (a == null || !a.enabled) return;
        try {
            String n = waffe >= 0 && waffe < Klaenge.WAFFE.length ? Klaenge.WAFFE[waffe] : null;
            if (n == null) n = "pistole";
            Klang k = a.klang(n.equals("panzerfaust") ? "rakete" : n);
            boolean gross = n.equals("scharf") || n.equals("schrot") || n.equals("revolver") || n.equals("panzerfaust");
            if (!a.ort(at, 260)) return;
            float d = a.ortWeit;
            if (d > 60 || a.dumpf(at)) {
                Klang f = a.klang(gross ? "fern_gross" : "fern_klein");
                float v = (float) Math.pow(1 - d / 260, 2) * (a.dumpf(at) ? 0.5f : 0.75f);
                a.spiele(f, v, a.ortPan, 1, 1);
                return;
            }
            a.spiele(k, (float) Math.pow(1 - d / k.weit, 2), a.ortPan, 1, d < 14 ? 3 : 2);
            if (a.ichDrin) a.spiele(a.klang("raumhall"), 0.7f * (1 - d / 60), a.ortPan, gross ? 0.85f : 1.05f, 1);
        } catch (Throwable ignored) {}
    }

    private static final String[] TREFFER = {"treffer_mensch", "treffer_blech", "treffer_glas", "treffer_beton", "treffer_holz", "treffer_erde", "treffer_wasser"};
    /** Einschlag je nach Material, dazu ab und zu ein Querschläger und die Kugel, die an mir vorbeipfeift. */
    public static void einschlag(GameWorld w, Actor schuetze, CombatUtil.Hit h) {
        AudioSystem a = inst;
        if (a == null || !a.enabled) return;
        try {
            if (schuetze != null && schuetze != w.player && h.actor != w.player && w.player.vehicle == null) a.vorbei(schuetze.pos, h.point);
            int m;
            float z = a.rnd.nextFloat();
            boolean quer = false;
            if (h.actor instanceof Vehicle) { m = z < 0.2f ? 2 : 1; quer = z > 0.93f; }
            else if (h.actor != null) m = 0;
            else if (!h.solid) return;
            else if (w.city.innen != null && w.city.innen.drin(h.point)) m = z < 0.4f ? 4 : z < 0.55f ? 2 : 3;
            else if (Math.abs(h.point.y - w.groundHeight(h.point.x, h.point.z, h.point.y + 0.3f)) < 0.25f) {
                int b = a.umgebung.boden(h.point);
                m = b == 8 ? 6 : b == 1 || b == 2 ? 5 : 3;
                quer = m == 3 && z < 0.12f;
            } else { m = z < 0.16f ? 2 : 3; quer = z > 0.86f; }
            a.an(a.klang(TREFFER[m]), h.point, 0.8f, 1, 1);
            if (quer) a.an(a.klang("treffer_quer"), h.point, 0.6f, 1, 1);
        } catch (Throwable ignored) {}
    }
    private void vorbei(Vector3 von, Vector3 bis) {
        Vector3 p = world.player.pos;
        float dx = bis.x - von.x, dz = bis.z - von.z, l2 = dx * dx + dz * dz;
        if (l2 < 9) return;
        float t = ((p.x - von.x) * dx + (p.z - von.z) * dz) / l2;
        if (t < 0.2f || t > 1) return;
        float qx = von.x + dx * t - p.x, qz = von.z + dz * t - p.z;
        if (qx * qx + qz * qz < 9 && Math.abs(von.y - p.y) < 8) spiele(klang("treffer_vorbei"), 0.7f, rnd.nextFloat() - 0.5f, 1, 2);
    }

    public static void explosion(Vector3 at) {
        AudioSystem a = inst;
        if (a == null || !a.enabled) return;
        try {
            a.world.camera.shakeAt(at, 0.9f, 70f);
            if (!a.ort(at, 420)) return;
            float d = a.ortWeit, nah = 1 - d / 190;
            if (d < 75 && !a.dumpf(at)) a.spiele(a.klang("explosion"), nah * nah, a.ortPan, 1, 3);
            else a.spaeter("explosion_fern", d / 340, (float) Math.pow(1 - d / 420, 1.5) * (a.dumpf(at) ? 0.6f : 0.9f), a.ortPan, 1); // Schall braucht seine Zeit
            if (a.ichDrin && d < 40) a.spiele(a.klang("raumhall"), 0.8f, 0, 0.6f, 1);
        } catch (Throwable ignored) {}
    }

    public static void nachladen(int waffe) {
        if (waffe >= 0 && waffe < LADEN.length && Klaenge.WAFFE[waffe] != null) play(LADEN[waffe], 0.8f, 1);
    }
    private static final String[] LADEN = new String[Klaenge.WAFFE.length];
    static { for (int i = 0; i < LADEN.length; i++) LADEN[i] = "laden_" + Klaenge.WAFFE[i]; }

    /** Hupe passend zum Fahrzeug. */
    public static void hupe(Vehicle v) { AudioSystem a = inst; if (a != null && a.enabled) try { a.fahrton.hupe(v); } catch (Throwable ignored) {} }

    // ---------- Radio ----------
    private final Music[] musik = new Music[Musik.NAMEN.length];
    private final float[] musikLaut = new float[Musik.NAMEN.length], musikSatz = new float[Musik.NAMEN.length];
    private final boolean[] musikAn = new boolean[Musik.NAMEN.length];
    /** Laufender Sender: 0 aus, sonst Nummer ab 1. Was ich wähle, steht in {@link Settings#radio} (-1: noch nie gewählt, dann hat jedes Auto seinen eigenen). */
    private int sender;
    private static float tx, ty, tr, rx, ry, rw, rh;

    /** Das HUD meldet, wo Tacho und Radio stehen. Antippen wechselt den Sender. */
    public static void tacho(float x, float y, float r) { tx = x; ty = y; tr = r; }
    public static void radioPlatz(float x, float y, float w, float h) { rx = x; ry = y; rw = w; rh = h; }
    public static boolean radioTipp(float x, float y) {
        if (!radioDa()) return false;
        float rand = rh * 0.35f;
        if (rw > 0 && x > rx - rand && x < rx + rw + rand && y > ry - rand && y < ry + rh + rand) { radioWeiter(x < rx + rw * 0.33f ? -1 : 1); return true; }
        if (tr <= 0 || (x - tx) * (x - tx) + (y - ty) * (y - ty) > tr * tr) return false;
        radioWeiter(1);
        return true;
    }
    /** Hat mein Fahrzeug gerade ein Radio, das ich bedienen kann? */
    public static boolean radioDa() { AudioSystem a = inst; return a != null && Settings.music && Settings.volume > 0.01f && hatRadio(a.world.player.vehicle); }
    public static String radioName() { AudioSystem a = inst; return a == null || a.sender == 0 ? "RADIO AUS" : Musik.SENDER[a.sender - 1].toUpperCase(java.util.Locale.ROOT); }
    public static boolean radioAn() { AudioSystem a = inst; return a != null && a.sender > 0; }
    public static void radioWeiter(int schritt) {
        if (!radioDa()) return;
        AudioSystem a = inst;
        int n = Musik.SENDER.length + 1;
        Settings.radio = a.sender = (a.sender + schritt + n) % n;
        Settings.save();
        play("tippen", 0.8f, 0.8f);
        a.ansage();
        ch.blockcity.netz.Netz.radioGestellt(a.sender);
    }
    /** Im gemeinsamen Auto: Ein anderer hat umgeschaltet, oder der Fahrer meldet, wo sein Sender gerade ist. pos kleiner 0 heisst unbekannt. */
    public static void radioVonNetz(int s, float pos) {
        AudioSystem a = inst; if (a == null || !hatRadio(a.world.player.vehicle)) return;
        s = Math.max(0, Math.min(Musik.SENDER.length, s)); boolean neu = s != a.sender; a.sender = s; a.gleichPos = s > 0 ? pos : -1; a.gleichUhr = 0; if (neu && Settings.music) a.ansage();
    }
    public static int radioSender() { AudioSystem a = inst; return a == null ? 0 : a.sender; }
    /** Sekunde im laufenden Stück, -1 wenn nichts läuft. */
    public static float radioStelle() { AudioSystem a = inst; if (a == null || a.sender == 0 || a.musik[a.sender] == null || !a.musikAn[a.sender]) return -1; try { float s = a.musik[a.sender].getPosition(); return s > 0 ? s : -1; } catch (Throwable t) { return -1; } }
    private float gleichPos = -1, gleichUhr;
    /** Springt an die Stelle des Fahrers, aber nur wenn man den Unterschied hört. */
    private void gleichziehen(float dt) {
        if (gleichPos < 0) return; gleichUhr += dt; if (sender == 0 || gleichUhr > 5) { gleichPos = -1; return; } Music m = musik[sender]; if (m == null || !musikAn[sender] || gleichUhr < .1f) return;
        float soll = gleichPos + gleichUhr + .08f; gleichPos = -1; try { if (Math.abs(m.getPosition() - soll) > .35f) m.setPosition(soll); } catch (Throwable t) { if (LOG) System.out.println("[TON] Radio kann nicht springen"); }
    }
    private void ansage() { if (rw <= 0) world.toast(sender == 0 ? "Radio aus" : "Radio: " + Musik.SENDER[sender - 1], 2f); }
    private static boolean hatRadio(Vehicle v) { if (v instanceof ch.blockcity.netz.Geist g) { var t = g.art.startsWith("t:") ? ch.blockcity.vehicles.VehicleType.get(g.art.substring(2)) : null; return t != null && t.style != ch.blockcity.vehicles.VehicleType.STYLE_BIKE; } return v instanceof Car && ((Car) v).type != null && ((Car) v).type.style != ch.blockcity.vehicles.VehicleType.STYLE_BIKE; }

    /** Musik an einem Ort, zum Beispiel in einer Bar. Jeden Frame rufen, solange sie laufen soll. */
    public static void ortsmusik(int sender) { orts = sender; ortsT = .3f; }
    private static int orts; private static float ortsT;

    private void musik(GameWorld w, float dt) {
        ortsT -= dt;
        int soll = ortsT > 0 && Settings.music && Settings.volume >= 0.01f ? orts : !Settings.music || Settings.volume < 0.01f ? -1 : hatRadio(w.player.vehicle) ? sender == 0 ? -1 : sender : 0;
        float pegel = soll > 0 ? 0.42f : 0.26f;
        if (w.paused) pegel *= 0.7f;
        for (int i = 0; i < musik.length; i++) {
            Music m = musik[i];
            if (m == null) continue;
            float ziel = i == soll ? pegel : 0;
            musikLaut[i] += Math.max(-0.9f * dt, Math.min(0.6f * dt, ziel - musikLaut[i]));
            if (ziel == 0 && musikLaut[i] < 0.005f) { if (musikAn[i]) { m.pause(); musikAn[i] = false; } continue; }
            float v = musikLaut[i] * Settings.volume;
            if (Math.abs(v - musikSatz[i]) > 0.004f || !musikAn[i]) { m.setVolume(v); musikSatz[i] = v; }
            if (!musikAn[i]) { m.play(); musikAn[i] = true; if (LOG) System.out.println("[TON] Musik " + Musik.NAMEN[i]); }
        }
    }

    // ---------- Takt ----------
    /** Pro Bild vom GameScreen aufgerufen, auch in der Pause: Dann verstummen die Schleifen. */
    public static void tick(GameWorld w, float dt) {
        AudioSystem a = inst;
        if (a == null || !a.enabled) return;
        try { a.takt(w, dt); } catch (Throwable t) { if (LOG) t.printStackTrace(System.out); }
    }

    private int alteFahndung;
    private float logUhr;
    private void takt(GameWorld w, float dt) {
        ladeEinen(); ladeEinen();
        ichDrin = w.city.innen != null && w.player.vehicle == null && w.city.innen.drin(w.player.pos);
        musik(w, dt); gleichziehen(dt);
        if (!w.paused) {
            for (Spaeter s : spaeter) if (s.k != null && (s.in -= dt) <= 0) { Klang k = s.k; s.k = null; spiele(k, s.laut, s.pan, s.hoehe, k.rang); }
            if (w.wantedLevel > alteFahndung) play("fahndung", 0.6f, 1);
            alteFahndung = w.wantedLevel;
            fahrton.takt(w, dt);
            umgebung.takt(w, dt);
        }
        schleifen(dt, w.paused || Settings.volume < 0.01f);
        if (LOG && (logUhr += dt) > 2) {
            logUhr = 0;
            StringBuilder b = new StringBuilder("[TON] = Schleifen:");
            for (Rolle r : rollen) if (r.id >= 0) b.append(' ').append(r.k.name).append('@').append(Math.round(r.laut * 100)).append('/').append(Math.round(r.hoehe * 100));
            System.out.println(b.append(" | jetzt " + offen() + ", max ").append(hoechst).append(" Stimmen"));
        }
    }

    /** Alarmanlage: läuft, solange jemand sie jeden Frame ruft. */
    public static void alarm(Vector3 pos) { AudioSystem a = inst; if (a != null && a.enabled && a.ort(pos, 90)) a.schleife(ALARM, a.klang("alarm"), 0.4f * a.ortLaut, 1, a.ortPan); }

    /** Guggenmusik der Fasnacht. */
    public static void gugge(Vector3 pos) { AudioSystem a = inst; if (a != null && a.enabled && a.ort(pos, 110)) a.schleife(ALARM, a.klang("gugge"), .75f * a.ortLaut, 1, a.ortPan); }
    /** Triebwerk der Rakete, Klang des UFOs und seines Strahls. Jeden Frame rufen, solange sie laufen. */
    public static void triebwerk(float laut) { AudioSystem a = inst; if (a != null && a.enabled) a.schleife(SCHUB, a.klang("duese"), 0.8f * laut, 0.7f, 0); }
    public static void ufo(float tempo) { AudioSystem a = inst; if (a != null && a.enabled) a.schleife(SCHUB, a.klang("ufo"), 0.35f + 0.2f * tempo, 0.8f + 0.6f * tempo, 0); }
    public static void ufoStrahl() { AudioSystem a = inst; if (a != null && a.enabled) a.schleife(ALARM, a.klang("ufo"), 0.5f, 1.9f, 0); }
    public static void raumklang(float laut) { AudioSystem a = inst; if (a != null && a.enabled) a.schleife(GEGEND, a.klang("gegend_raum"), laut, 0.8f, 0); }

    // ---------- Ereignisse ----------
    @Override public boolean auchImAll() { return true; }
    @Override public void update(GameWorld world, float dt) {}

    @Override public void onMoneyChanged(GameWorld w, int delta) { if (delta > 0) play("geld", 0.7f, 1); else if (delta < 0) play("kasse", 0.6f, 1); }

    @Override public void onPlayerEnteredVehicle(GameWorld w, Vehicle v) {
        fahrton.eingestiegen(v);
        if (!hatRadio(v) || v instanceof ch.blockcity.netz.Geist) return;
        sender = Settings.radio >= 0 ? Math.min(Settings.radio, Musik.SENDER.length) : v.police ? 0 : 1 + (System.identityHashCode(v) >>> 4) % Musik.SENDER.length;
        if (Settings.music && sender > 0) ansage();
    }
    @Override public void onCarjack(GameWorld w, Vehicle v, ch.blockcity.entity.Character previousDriver) { fahrton.geklaut = v; }

    public static void dispose() {
        AudioSystem a = inst;
        inst = null;
        if (a == null) return;
        a.zu = true;
        try {
            for (Klang k : a.alle) for (Sound s : k.toene) if (s != null) s.dispose();
            for (Music m : a.musik) if (m != null) m.dispose();
        } catch (Throwable ignored) {}
    }
}
