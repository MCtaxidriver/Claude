package ch.blockcity.web;

import ch.blockcity.netz.Leitung;
import org.teavm.jso.JSBody;

/** Verbindung aus dem Browser. Sie geht immer an das Handy, von dem das Spiel kommt. */
final class WebLeitung implements Leitung {
    private String fehler;
    private int alt;

    @Override public boolean kannOeffnen() { return false; }
    @Override public void oeffnen() { }
    @Override public void beitreten(String adresse) { fehler = null; verbinden(); }
    @Override public void schliessen() { alt = ZU; auflegen(); }
    @Override public void senden(String zeile) { schicke(zeile); }
    @Override public String holen() { return naechste(); }
    @Override public boolean gastgeber() { return false; }
    @Override public String adresse() { return null; }
    @Override public String fehler() { return fehler; }
    @Override public int lage() {
        int l = stand();
        // War der Browser kurz im Hintergrund, versuche ich es einmal von selber wieder
        if (l == ZU && alt == OFFEN) { verbinden(); return alt = SUCHT; }
        if (l == ZU && alt != ZU) fehler = "HIER IST KEINE STADT OFFEN";
        return alt = l;
    }

    /** Kommt die Seite direkt von einem Handy im WLAN? Dann verbinde ich mich gleich. */
    @JSBody(script = "return location.protocol === 'http:' && /^[0-9.]+$/.test(location.hostname) && !/[?&]allein/.test(location.search);")
    static native boolean vomHandy();

    @JSBody(script = "var n = window.bcNetz; if (n) { n.weg = true; n.ws.close(); }"
            + "n = window.bcNetz = { post: [], stand: 1, weg: false };"
            + "try { n.ws = new WebSocket((location.protocol === 'https:' ? 'wss://' : 'ws://') + location.host + '/ws'); } catch (e) { n.stand = 0; n.ws = { close: function () { } }; return; }"
            + "n.ws.onopen = function () { n.stand = 2; };"
            + "n.ws.onmessage = function (e) { if (n.post.length < 2000) n.post.push(String(e.data)); };"
            + "n.ws.onclose = n.ws.onerror = function () { n.stand = 0; };")
    private static native void verbinden();
    @JSBody(script = "var n = window.bcNetz; if (n) { n.stand = 0; n.post = []; n.ws.close(); }")
    private static native void auflegen();
    @JSBody(params = "z", script = "var n = window.bcNetz; if (n && n.stand === 2 && n.ws.readyState === 1 && n.ws.bufferedAmount < 60000) n.ws.send(z);")
    private static native void schicke(String z);
    @JSBody(script = "var n = window.bcNetz; return n && n.post.length ? n.post.shift() : null;")
    private static native String naechste();
    @JSBody(script = "var n = window.bcNetz; return n ? n.stand : 0;")
    private static native int stand();
}
