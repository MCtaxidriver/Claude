package ch.blockcity.web;

import ch.blockcity.netz.Leitung;
import org.teavm.jso.JSBody;

/** Verbindung aus dem Browser. Sie geht immer an das Handy, von dem das Spiel kommt. */
final class WebLeitung implements Leitung {
    private String fehler;
    private int alt;

    @Override public boolean kannOeffnen() { return false; }
    @Override public void oeffnen() { }
    @Override public void beitreten(String adresse) { fehler = null; ziel = adresse == null ? "" : adresse; verbinden(ziel); }
    private String ziel = "";
    /** Der Browser darf das WLAN nicht absuchen. Ich frage die gemerkten Adressen und das Gerät, von dem das Spiel kommt. */
    @Override public void durchsuchen(java.util.List<Stadt> liste) {
        if (unverschluesselt()) { boolean da = false; for (Stadt s : liste) da |= s.adresse.equals(host()); if (!da) { Stadt s = new Stadt(host()); s.imWlan = true; liste.add(s); } }
        for (Stadt s : liste) { s.ping = -1; frage(s.adresse, new Antwort() { @Override public void da(String t, int ms) { s.ping = t != null && s.lies(t) ? Math.max(1, ms) : -2; } }); }
    }
    @org.teavm.jso.JSFunctor interface Antwort extends org.teavm.jso.JSObject { void da(String text, int ms); }
    /** Von einer https-Seite aus erreiche ich keine Stadt im WLAN. */
    @JSBody(script = "return location.protocol === 'http:';") private static native boolean unverschluesselt();
    @JSBody(script = "return location.host;") private static native String host();
    @JSBody(params = {"a", "f"}, script = "var t0 = Date.now(); try { var x = new XMLHttpRequest(); x.open('GET', 'http://' + (a.indexOf(':') < 0 ? a + ':8080' : a) + '/info'); x.timeout = 4000; x.onload = function () { f(x.status === 200 ? x.responseText : null, Date.now() - t0); }; x.onerror = x.ontimeout = function () { f(null, 0); }; x.send(); } catch (e) { f(null, 0); }")
    private static native void frage(String a, Antwort f);
    @Override public void schliessen() { alt = ZU; auflegen(); }
    @Override public void senden(String zeile) { schicke(zeile); }
    @Override public String holen() { return naechste(); }
    @Override public boolean gastgeber() { return false; }
    @Override public String adresse() { return null; }
    @Override public String fehler() { return fehler; }
    @Override public int lage() {
        int l = stand();
        // War der Browser kurz im Hintergrund, versuche ich es einmal von selber wieder
        if (l == ZU && alt == OFFEN) { verbinden(ziel); return alt = SUCHT; }
        if (l == ZU && alt != ZU) fehler = "HIER IST KEINE STADT OFFEN";
        return alt = l;
    }

    /** Kommt die Seite direkt von einem Handy im WLAN? Dann verbinde ich mich gleich. */
    @JSBody(script = "return location.protocol === 'http:' && /^[0-9.]+$/.test(location.hostname) && !/[?&]allein/.test(location.search);")
    static native boolean vomHandy();

    @JSBody(params = "ziel", script = "var n = window.bcNetz; if (n) { n.weg = true; n.ws.close(); }"
            + "n = window.bcNetz = { post: [], stand: 1, weg: false };"
            + "try { n.ws = new WebSocket(ziel ? 'ws://' + (ziel.indexOf(':') < 0 ? ziel + ':8080' : ziel) + '/ws' : (location.protocol === 'https:' ? 'wss://' : 'ws://') + location.host + '/ws'); } catch (e) { n.stand = 0; n.ws = { close: function () { } }; return; }"
            + "n.ws.onopen = function () { n.stand = 2; };"
            + "n.ws.onmessage = function (e) { if (n.post.length < 2000) n.post.push(String(e.data)); };"
            + "n.ws.onclose = n.ws.onerror = function () { n.stand = 0; };")
    private static native void verbinden(String ziel);
    @JSBody(script = "var n = window.bcNetz; if (n) { n.stand = 0; n.post = []; n.ws.close(); }")
    private static native void auflegen();
    @JSBody(params = "z", script = "var n = window.bcNetz; if (n && n.stand === 2 && n.ws.readyState === 1 && n.ws.bufferedAmount < 60000) n.ws.send(z);")
    private static native void schicke(String z);
    @JSBody(script = "var n = window.bcNetz; return n && n.post.length ? n.post.shift() : null;")
    private static native String naechste();
    @JSBody(script = "var n = window.bcNetz; return n ? n.stand : 0;")
    private static native int stand();
}
