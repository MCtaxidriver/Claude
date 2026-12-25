package ch.blockcity.netz;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Multiplayer ohne Server im Internet. Ein Handy öffnet die Stadt, die anderen verbinden sich im gleichen WLAN.
 * Dasselbe Handy liefert auch die Browser-Version aus, so kann ein iPhone ohne Installation mitspielen.
 */
public final class WlanLeitung implements Leitung {
    public static final int TOR = 8080;
    private static final int PLAETZE = 7;
    /** Hier liegt die Browser-Version. Auf dem Handy in der App, auf dem PC im Ordner des Browser-Builds. */
    public interface Dateien { FileHandle datei(String pfad); }

    private final Dateien dateien;
    /** Begrenzt, weil niemand liest, solange das Spiel im Hintergrund liegt. */
    private final LinkedBlockingQueue<String> eingang = new LinkedBlockingQueue<>(3000);
    private volatile int lage = ZU;
    private volatile boolean gastgeber;
    private volatile String adresse, fehler;
    private volatile ServerSocket tuer;
    private volatile Gast gastgeberDraht;
    private final ConcurrentHashMap<Integer, Gast> gaeste = new ConcurrentHashMap<>();
    private final AtomicInteger offeneAnfragen = new AtomicInteger();
    /** Zählt bei jedem Öffnen und Schliessen hoch, damit alte Fäden merken, dass sie nicht mehr gemeint sind. */
    private volatile int runde;

    public WlanLeitung(Dateien d) { dateien = d; }

    @Override public boolean kannOeffnen() { return true; }
    @Override public int lage() { return lage; }
    @Override public boolean gastgeber() { return gastgeber; }
    @Override public String adresse() { return adresse; }
    @Override public String fehler() { return fehler; }
    @Override public String holen() { return eingang.poll(); }

    private static void faden(String name, Runnable r) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.start();
    }

    /** Eine Verbindung mit eigener Ausgangsschlange. Ein langsames Handy bremst so die anderen nicht. */
    private static final class Gast {
        final Socket s; final Draht d; final LinkedBlockingQueue<String> aus = new LinkedBlockingQueue<>(240);
        volatile boolean weg;
        Gast(Socket s, Draht d) {
            this.s = s; this.d = d;
            faden("netz-aus", () -> {
                try { while (!weg) d.senden(aus.take()); } catch (IOException | InterruptedException e) { weg(); }
            });
        }
        void senden(String z) { if (!aus.offer(z)) { aus.poll(); aus.offer(z); } }
        void weg() { weg = true; aus.offer(""); try { s.close(); } catch (IOException ignored) { } }
    }

    // ---------------------------------------------------------------- Gastgeber

    @Override public void oeffnen() {
        schliessen();
        int r = runde;
        lage = SUCHT; gastgeber = true; fehler = null;
        faden("netz-tuer", () -> {
            ServerSocket t = null;
            for (int p = TOR; p < TOR + 5 && t == null; p++) try { t = new ServerSocket(p); } catch (IOException ignored) { }
            String ip = meineAdresse();
            if (t == null || ip == null || r != runde) {
                if (t != null) try { t.close(); } catch (IOException ignored) { }
                if (r == runde) { fehler = "KEIN WLAN GEFUNDEN"; lage = ZU; gastgeber = false; }
                return;
            }
            tuer = t;
            adresse = "http://" + ip + ":" + t.getLocalPort();
            eingang.offer("0|I|1");
            lage = OFFEN;
            while (r == runde) {
                try {
                    Socket s = t.accept();
                    if (offeneAnfragen.get() > 40) { s.close(); continue; }
                    offeneAnfragen.incrementAndGet();
                    faden("netz-gast", () -> { try { empfangen(s, r); } catch (IOException | RuntimeException ignored) { } finally { offeneAnfragen.decrementAndGet(); try { s.close(); } catch (IOException ignored) { } } });
                } catch (IOException e) { break; }
            }
        });
    }

    private void empfangen(Socket s, int r) throws IOException {
        s.setSoTimeout(8000);
        s.setTcpNoDelay(true);
        DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
        OutputStream out = new BufferedOutputStream(s.getOutputStream(), 16384);
        String erste = zeile(in), schluessel = null;
        for (String z; !(z = zeile(in)).isEmpty(); ) if (z.toLowerCase(java.util.Locale.ROOT).startsWith("sec-websocket-key:")) schluessel = z.substring(18).trim();
        String[] p = erste.split(" ");
        if (p.length < 2 || !p[0].equals("GET")) return;
        if (schluessel == null) { ausliefern(p[1], out); return; }
        out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + Draht.antwort(schluessel) + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        out.flush();
        s.setSoTimeout(90000); // ein langsames iPhone baut nach dem Verbinden zuerst noch die Stadt auf
        Gast g = new Gast(s, new Draht(in, out, false));
        int nr = 0;
        synchronized (gaeste) { for (int i = 2; i < 2 + PLAETZE && nr == 0; i++) if (!gaeste.containsKey(i)) { nr = i; gaeste.put(i, g); } }
        if (nr == 0) { g.d.senden("0|V"); g.weg(); return; }
        g.senden("0|I|" + nr);
        try {
            for (String z; (z = g.d.lesen()) != null && r == runde; ) {
                s.setSoTimeout(25000);
                String m = nr + "|" + z;
                eingang.offer(m);
                for (Gast a : gaeste.values()) if (a != g) a.senden(m);
            }
        } finally {
            g.weg();
            gaeste.remove(nr);
            String m = "0|X|" + nr;
            if (r == runde) eingang.offer(m);
            for (Gast a : gaeste.values()) a.senden(m);
        }
    }

    private static String zeile(DataInputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c; (c = in.read()) >= 0 && c != '\n'; ) { if (c != '\r') b.append((char) c); if (b.length() > 4000) throw new IOException("Zeile zu lang"); }
        return b.toString();
    }

    private void ausliefern(String pfad, OutputStream out) throws IOException {
        int f = pfad.indexOf('?');
        if (f >= 0) pfad = pfad.substring(0, f);
        if (pfad.equals("/info")) { // für die Serverliste
            byte[] i = Netz.info().getBytes(StandardCharsets.UTF_8);
            out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " + i.length + "\r\nAccess-Control-Allow-Origin: *\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            out.write(i); out.flush();
            return;
        }
        if (pfad.equals("/")) pfad = "/index.html";
        FileHandle d = pfad.contains("..") || !pfad.matches("/[A-Za-z0-9_./-]+") ? null : dateien.datei(pfad.substring(1));
        if (d == null || !d.exists() || d.isDirectory()) {
            out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            out.flush();
            return;
        }
        String e = d.extension(), art = switch (e) {
            case "html" -> "text/html; charset=utf-8"; case "js" -> "text/javascript; charset=utf-8"; case "json" -> "application/json";
            case "png" -> "image/png"; case "mp3" -> "audio/mpeg"; case "wav" -> "audio/wav"; case "txt" -> "text/plain; charset=utf-8"; default -> "application/octet-stream"; };
        byte[] b = d.readBytes();
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: " + art + "\r\nContent-Length: " + b.length + "\r\nCache-Control: no-cache\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        out.write(b);
        out.flush();
    }

    /** Die eigene Adresse im WLAN oder im Hotspot. */
    static String meineAdresse() {
        String beste = null; int rang = -1;
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                String name = n.getName();
                int r = name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan") ? 3 : name.startsWith("e") ? 2 : name.startsWith("rmnet") || name.startsWith("tun") || name.startsWith("ccmni") ? 0 : 1;
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || r == 0) continue; // über das Mobilfunknetz erreicht mich niemand
                    if (r > rang) { rang = r; beste = a.getHostAddress(); }
                }
            }
        } catch (IOException ignored) { }
        return beste;
    }

    // ---------------------------------------------------------------- Mitspieler

    @Override public void beitreten(String ziel) {
        schliessen();
        int r = runde;
        lage = SUCHT; fehler = null;
        faden("netz-suche", () -> {
            String ip = ziel != null ? ziel : suchen(r);
            if (r != runde) return;
            if (ip == null) { fehler = "KEINE OFFENE STADT IM WLAN GEFUNDEN"; lage = ZU; return; }
            try {
                int t = ip.indexOf(':');
                Socket s = new Socket();
                s.connect(new InetSocketAddress(t < 0 ? ip : ip.substring(0, t), t < 0 ? TOR : Integer.parseInt(ip.substring(t + 1))), 4000);
                s.setSoTimeout(15000);
                s.setTcpNoDelay(true);
                DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
                OutputStream out = new BufferedOutputStream(s.getOutputStream());
                out.write(("GET /ws HTTP/1.1\r\nHost: " + ip + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: QmxvY2tDaXR5Q2l0eTMwMA==\r\nSec-WebSocket-Version: 13\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                out.flush();
                if (!zeile(in).contains(" 101 ")) throw new IOException("keine Stadt");
                while (!zeile(in).isEmpty()) { }
                Gast g = new Gast(s, new Draht(in, out, true));
                if (r != runde) { g.weg(); return; }
                gastgeberDraht = g;
                adresse = "http://" + ip + (t < 0 ? ":" + TOR : "");
                lage = OFFEN;
                for (String z; (z = g.d.lesen()) != null && r == runde; ) eingang.offer(z);
                g.weg();
            } catch (IOException | RuntimeException e) { if (r == runde && lage != OFFEN) fehler = "VERBINDUNG KLAPPT NICHT"; }
            if (r == runde) { if (lage == OFFEN) fehler = "VERBINDUNG WEG"; eingang.offer("0|W"); lage = ZU; gastgeberDraht = null; }
        });
    }

    /** Klopft bei allen Geräten im gleichen Netz an. */
    private String suchen(int r) {
        String ich = meineAdresse();
        if (ich == null) return null;
        String netz = ich.substring(0, ich.lastIndexOf('.') + 1);
        List<String> da = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger naechste = new AtomicInteger(1);
        List<Thread> faeden = new ArrayList<>();
        for (int i = 0; i < 32; i++) {
            Thread t = new Thread(() -> {
                for (int n; (n = naechste.getAndIncrement()) < 255 && da.isEmpty() && r == runde; ) {
                    // War 8080 beim Gastgeber besetzt, wartet er auf einem der nächsten vier
                    for (int p = TOR; p < TOR + 5; p++) try (Socket s = new Socket()) {
                        s.connect(new InetSocketAddress(netz + n, p), 450); s.setSoTimeout(1500);
                        if (istStadt(s)) { da.add(netz + n + ":" + p); break; }
                    } catch (java.net.ConnectException e) { // da ist ein Gerät, aber dieser Anschluss ist zu
                    } catch (IOException e) { break; }
                }
            }, "netz-klopfen");
            t.setDaemon(true); t.start(); faeden.add(t);
        }
        for (Thread t : faeden) try { t.join(8000); } catch (InterruptedException e) { return null; }
        return da.isEmpty() ? null : da.get(0);
    }

    // ---------------------------------------------------------------- Serverliste

    private final AtomicInteger suchFaeden = new AtomicInteger();
    private volatile int suchRunde;
    @Override public boolean sucheLaeuft() { return suchFaeden.get() > 0; }
    @Override public void durchsuchen(List<Stadt> liste) {
        int r = ++suchRunde;
        List<Stadt> kopie; synchronized (liste) { kopie = new ArrayList<>(liste); }
        for (Stadt s : kopie) { suchFaeden.incrementAndGet(); faden("netz-frage", () -> { try { if (!frage(s, 2500)) s.ping = -2; } finally { suchFaeden.decrementAndGet(); } }); }
        AtomicInteger naechste = new AtomicInteger(1);
        for (int i = 0; i < 32; i++) {
            suchFaeden.incrementAndGet();
            faden("netz-klopfen", () -> {
                try {
                    String ich = meineAdresse(); // auf dem Handy darf das nicht im Zeichenfaden laufen
                    if (ich == null) return;
                    String netz = ich.substring(0, ich.lastIndexOf('.') + 1);
                    for (int n; (n = naechste.getAndIncrement()) < 255 && r == suchRunde; ) for (int p = TOR; p < TOR + 5; p++) {
                        String a = netz + n + ":" + p;
                        try (Socket s = new Socket()) { s.connect(new InetSocketAddress(netz + n, p), 450); } catch (java.net.ConnectException e) { continue; } catch (IOException e) { break; }
                        Stadt s = new Stadt(a); s.imWlan = true;
                        if (!frage(s, 1500) || r != suchRunde) continue;
                        synchronized (liste) { boolean da = false; for (Stadt q : liste) if (q.adresse.equals(a)) { da = true; q.imWlan = true; } if (!da) liste.add(s); }
                    }
                } finally { suchFaeden.decrementAndGet(); }
            });
        }
    }
    /** Holt Name, Version und Leute einer Stadt. Ältere Spiele kennen /info nicht, die erkenne ich an der Startseite. */
    private static boolean frage(Stadt st, int warten) {
        int t = st.adresse.indexOf(':');
        String host = t < 0 ? st.adresse : st.adresse.substring(0, t);
        int tor = TOR;
        try { if (t >= 0) tor = Integer.parseInt(st.adresse.substring(t + 1)); } catch (NumberFormatException e) { return false; }
        try (Socket s = new Socket()) {
            long ab = System.nanoTime();
            s.connect(new InetSocketAddress(host, tor), warten); s.setSoTimeout(warten);
            s.getOutputStream().write(("GET /info HTTP/1.1\r\nHost: " + host + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII)); s.getOutputStream().flush();
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            boolean gut = zeile(in).contains(" 200 "); int laenge = 0;
            for (String z; !(z = zeile(in)).isEmpty(); ) if (z.toLowerCase(java.util.Locale.ROOT).startsWith("content-length:")) laenge = Math.min(2000, Integer.parseInt(z.substring(15).trim()));
            byte[] b = new byte[laenge]; in.readFully(b);
            if (gut && st.lies(new String(b, StandardCharsets.UTF_8))) { st.ping = (int) Math.max(1, (System.nanoTime() - ab) / 1000000); return true; }
        } catch (IOException | RuntimeException e) { return false; }
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, tor), warten); s.setSoTimeout(warten);
            if (!istStadt(s)) return false;
            st.name = "STADT"; st.version = "ALT"; st.leute = -1; st.ping = 1; return true;
        } catch (IOException e) { return false; }
    }

    private static boolean istStadt(Socket s) throws IOException {
        OutputStream o = s.getOutputStream();
        o.write("GET /manifest.json HTTP/1.1\r\nHost: x\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
        o.flush();
        DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
        for (int i = 0; i < 40; i++) if (zeile(in).contains("Block City")) return true;
        return false;
    }

    // ---------------------------------------------------------------- beide

    @Override public void senden(String zeile) {
        if (lage != OFFEN) return;
        if (gastgeber) { String m = "1|" + zeile; for (Gast g : gaeste.values()) g.senden(m); }
        else { Gast g = gastgeberDraht; if (g != null) g.senden(zeile); }
    }

    @Override public void schliessen() {
        runde++;
        lage = ZU; gastgeber = false; adresse = null;
        ServerSocket t = tuer; tuer = null;
        Gast g = gastgeberDraht; gastgeberDraht = null;
        List<Gast> alle = new ArrayList<>(gaeste.values());
        gaeste.clear();
        eingang.clear();
        // Auf dem Handy darf der Zeichenfaden keine Netzarbeit machen
        faden("netz-zu", () -> {
            try { if (t != null) t.close(); } catch (IOException ignored) { }
            if (g != null) g.weg();
            for (Gast a : alle) a.weg();
        });
    }
}
