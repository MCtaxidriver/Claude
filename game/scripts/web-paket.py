#!/usr/bin/env python3
"""Packt die fertige Browser-Version in wenige Dateien, für Seiten, die keine hunderte Einzeldateien mögen.

Aufruf: web-paket.py ZIELORDNER (vorher build-web.sh laufen lassen)
"""
import base64, json, pathlib, shutil, sys

quelle = pathlib.Path(__file__).resolve().parent.parent / "web/build/dist/js/webapp"
ziel = pathlib.Path(sys.argv[1])
ziel.mkdir(parents=True, exist_ok=True)
paket = {p.relative_to(quelle).as_posix(): base64.b64encode(p.read_bytes()).decode()
         for p in sorted((quelle / "assets").rglob("*")) if p.is_file()}
(ziel / "paket.js").write_text("window.bcPaket = " + json.dumps(paket, indent=0) + ";\n")
for name in ("app.js", "scripts/howler.js", "scripts/gdx.wasm.js"):
    (ziel / name).parent.mkdir(exist_ok=True)
    shutil.copy(quelle / name, ziel / name)

# Das Spiel fragt weiter nach Einzeldateien. Diese Anfragen beantworte ich aus dem Paket
LADER = """<script>
(function () {
  var blobs = {}, neu = URL.createObjectURL.bind(URL), P = XMLHttpRequest.prototype, auf = P.open, los = P.send;
  URL.createObjectURL = function (b) { var u = neu(b); if (b instanceof Blob) blobs[u] = b; return u; };
  P.open = function (art, url) {
    url = String(url); this.bcDaten = null;
    var k = url.indexOf('assets/'), name = k >= 0 ? decodeURIComponent(url.slice(k).split('?')[0]) : '';
    if (blobs[url]) this.bcDaten = blobs[url].arrayBuffer();
    else if (window.bcPaket && bcPaket[name] !== undefined) {
      var s = atob(bcPaket[name]), a = new Uint8Array(s.length);
      for (var i = 0; i < s.length; i++) a[i] = s.charCodeAt(i);
      this.bcDaten = Promise.resolve(a.buffer);
    }
    return auf.apply(this, arguments);
  };
  P.send = function () {
    var x = this; if (!x.bcDaten) return los.apply(x, arguments);
    x.bcDaten.then(function (d) {
      var werte = { readyState: 4, status: 200, response: d, responseText: '' };
      if (x.responseType !== 'arraybuffer') werte.response = werte.responseText = new TextDecoder().decode(d);
      for (var w in werte) Object.defineProperty(x, w, { value: werte[w], configurable: true });
      x.dispatchEvent(new Event('readystatechange')); x.dispatchEvent(new ProgressEvent('load')); x.dispatchEvent(new ProgressEvent('loadend'));
    });
  };
})();
</script>
<script src="paket.js"></script>
<script src="app.js"></script>"""
seite = (quelle / "index.html").read_text()
for alt, neu in (
        ('<script src="app.js"></script>', LADER),
        (', viewport-fit=cover', ''),
        ('<link rel="manifest" href="manifest.json">\n', ''),
        ('<link rel="icon" href="symbol.png">\n<link rel="apple-touch-icon" href="symbol.png">\n', ''),
        ('<title>Block City 3</title>\n', '<title>Block City 3</title>\n<meta name="claude:search" content="Block City 3 ist ein 3D-Spiel mit offener Welt aus Klötzen, in dem man durch die Stadt läuft, Autos und Flugzeuge steuert, Missionen spielt und Minigames ausprobiert. Die Seite zeigt das Spiel im Querformat mit Knöpfen für den Touchscreen. Andere Namen: Open-World-Game, Klötzchenstadt, Block City Browser-Version.">\n')):
    assert alt in seite, alt
    seite = seite.replace(alt, neu)
(ziel / "index.html").write_text(seite)
