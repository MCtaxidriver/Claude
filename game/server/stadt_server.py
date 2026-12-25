#!/usr/bin/env python3
"""Block City Server: eine Stadt, die immer offen ist. Läuft auf einem Raspberry Pi oder jedem PC, braucht nur Python 3.8.

  python3 stadt_server.py BlockCity3.apk            Browser-Version aus der APK ausliefern
  python3 stadt_server.py web/build/dist/js/webapp  oder aus dem Ordner vom Browser-Build
  python3 stadt_server.py                           nur vermitteln, ohne Browser-Version
  Optionen: --port 8080  --plaetze 8

Im Browser: http://ADRESSE:8080, auf dem Handy: App FREUNDE, SERVER ADRESSE, dort ADRESSE:8080 eintippen.
Der Server rechnet nichts vom Spiel. Er gibt jede Nachricht mit der Nummer des Absenders an alle anderen weiter.
Wer nur im eigenen WLAN spielt, braucht ihn nicht: Dort öffnet ein Handy die Stadt selber.
"""
import argparse, asyncio, base64, hashlib, mimetypes, pathlib, re, socket, sys, zipfile

MAX_NACHRICHT = 4000      # wie in Draht.java
MAX_NACHRICHTEN = 400     # pro Sekunde und Spieler, mehr sendet das Spiel nie
SCHLANGE = 400            # so viele Nachrichten darf ein langsames Gerät hinterher sein
mimetypes.add_type("text/javascript", ".js")
mimetypes.add_type("application/wasm", ".wasm")


class Dateien:
    """Browser-Version aus einem Ordner oder direkt aus der APK."""
    def __init__(self, quelle):
        self.zip = self.ordner = None
        if quelle is None: return
        p = pathlib.Path(quelle)
        if p.is_dir(): self.ordner = p.resolve()
        else: self.zip = zipfile.ZipFile(p); self.namen = set(self.zip.namelist())

    def lies(self, pfad):
        if not re.fullmatch(r"[A-Za-z0-9_./-]+", pfad) or ".." in pfad: return None
        if self.ordner:
            p = (self.ordner / pfad).resolve()
            return p.read_bytes() if p.is_file() and self.ordner in p.parents else None
        if self.zip:
            # In der APK heisst der Ordner mit den Klängen anders
            n = "assets/web/" + pfad.replace("assets/sfx/", "assets/toene/")
            return self.zip.read(n) if n in self.namen else None
        return None


class Spieler:
    def __init__(self, nr, writer):
        self.nr, self.writer, self.aus = nr, writer, asyncio.Queue(SCHLANGE)

    def senden(self, text):
        if self.aus.full(): self.aus.get_nowait()  # lieber eine alte Position verlieren als alle bremsen
        self.aus.put_nowait(text)

    async def schreiben(self):
        while True:
            # Wer allein in der Stadt ist, bekommt sonst nichts und legt nach 15 Sekunden auf
            try: r = rahmen(1, (await asyncio.wait_for(self.aus.get(), 5)).encode())
            except asyncio.TimeoutError: r = rahmen(9, b"")
            self.writer.write(r)
            await self.writer.drain()


def rahmen(art, d):
    return bytes([128 | art]) + (bytes([len(d)]) if len(d) < 126 else bytes([126]) + len(d).to_bytes(2, "big")) + d


async def nachricht(reader, writer):
    """Nächste Textnachricht, "" für ein Lebenszeichen oder None, wenn die andere Seite auflegt."""
    a, l = await reader.readexactly(2)
    maske, l = l & 128, l & 127
    if l == 126: l = int.from_bytes(await reader.readexactly(2), "big")
    if l > MAX_NACHRICHT or not a & 128 or not maske: return None
    m = await reader.readexactly(4)
    d = await reader.readexactly(l)
    d = bytes(b ^ m[i & 3] for i, b in enumerate(d))
    art = a & 15
    if art == 1: return d.decode("utf-8", "replace")
    if art == 9: writer.write(rahmen(10, d[:125]))
    return None if art == 8 else ""


class Stadt:
    def __init__(self, dateien, plaetze, name="SERVER"):
        self.dateien, self.plaetze, self.leute, self.letzte, self.name, self.version = dateien, plaetze, {}, 0, name, ""

    def freie_nummer(self):
        # Der Reihe nach bis 16. Die kleinste Nummer gibt Uhr und Wetter vor, darum soll nie jemand Neues die kleinste bekommen
        for i in range(self.letzte + 1, 17):
            if i not in self.leute: return i
        return next((i for i in range(1, 17) if i not in self.leute), 0)

    async def verbindung(self, reader, writer):
        try:
            await asyncio.wait_for(self.empfangen(reader, writer), None)
        except (asyncio.IncompleteReadError, asyncio.LimitOverrunError, asyncio.TimeoutError, ConnectionError, ValueError):
            pass
        finally:
            writer.close()

    async def empfangen(self, reader, writer):
        kopf = (await asyncio.wait_for(reader.readuntil(b"\r\n\r\n"), 8)).decode("latin-1").split("\r\n")
        teile = kopf[0].split(" ")
        if len(teile) < 2 or teile[0] != "GET": return
        felder = {z.split(":", 1)[0].lower(): z.split(":", 1)[1].strip() for z in kopf[1:] if ":" in z}
        if "sec-websocket-key" in felder: await self.spieler(felder["sec-websocket-key"], reader, writer)
        else: await self.datei(teile[1].split("?")[0], writer)

    async def datei(self, pfad, writer):
        pfad = pfad.lstrip("/") or "index.html"
        if pfad == "info":  # für die Serverliste im Spiel
            d = f"Block City|{self.name}|{self.version}|{len(self.leute)}|{self.plaetze}|SERVER".encode()
            writer.write(f"HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: {len(d)}\r\nAccess-Control-Allow-Origin: *\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n".encode() + d)
            await writer.drain(); return
        d = self.dateien.lies(pfad)
        if d is None:
            text = "Hier läuft eine Block City Stadt. Zum Mitspielen in der App MEHRSPIELER auf HINZUFÜGEN tippen.\n".encode()
            code, art, d = ("200 OK", "text/plain; charset=utf-8", text) if pfad == "index.html" else ("404 Not Found", "text/plain", b"")
        else: code, art = "200 OK", (mimetypes.guess_type(pfad)[0] or "application/octet-stream")
        writer.write(f"HTTP/1.1 {code}\r\nContent-Type: {art}\r\nContent-Length: {len(d)}\r\nCache-Control: no-cache\r\nConnection: close\r\n\r\n".encode() + d)
        await writer.drain()

    async def spieler(self, schluessel, reader, writer):
        antwort = base64.b64encode(hashlib.sha1((schluessel + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").encode()).digest()).decode()
        writer.write(f"HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: {antwort}\r\n\r\n".encode())
        if not self.leute: self.letzte = 0
        nr = self.freie_nummer() if len(self.leute) < self.plaetze else 0
        if nr == 0:
            writer.write(rahmen(1, b"0|V")); await writer.drain(); return
        s = self.leute[nr] = Spieler(nr, writer)
        self.letzte = nr
        s.senden(f"0|I|{nr}")
        schreiber = asyncio.ensure_future(s.schreiben())
        print(f"Spieler {nr} ist da ({len(self.leute)} in der Stadt)", flush=True)
        try:
            frist, zahl, sekunde = 90, 0, 0
            while True:
                z = await asyncio.wait_for(nachricht(reader, writer), frist)
                if z is None: break
                if not z: continue
                frist = 25
                jetzt = int(asyncio.get_running_loop().time())
                if jetzt != sekunde: sekunde, zahl = jetzt, 0
                zahl += 1
                if zahl > MAX_NACHRICHTEN: continue
                if z.startswith("L|"): self.version = re.sub(r"[^0-9.]", "", z.split("|")[-1])[:8]  # Version der Spieler für die Liste
                for a in list(self.leute.values()):
                    if a is not s: a.senden(f"{nr}|{z}")
        finally:
            schreiber.cancel()
            self.leute.pop(nr, None)
            for a in self.leute.values(): a.senden(f"0|X|{nr}")
            print(f"Spieler {nr} ist weg ({len(self.leute)} in der Stadt)", flush=True)


def meine_adresse():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("192.0.2.1", 9)); return s.getsockname()[0]  # es wird nichts gesendet
    except OSError: return "127.0.0.1"
    finally: s.close()


async def main():
    p = argparse.ArgumentParser(description="Block City Server")
    p.add_argument("quelle", nargs="?", help="BlockCity3.apk oder Ordner mit der Browser-Version")
    p.add_argument("--port", type=int, default=8080)
    p.add_argument("--plaetze", type=int, default=8, choices=range(2, 17), metavar="2..16")
    p.add_argument("--name", default="SERVER", help="Name in der Serverliste")
    o = p.parse_args()
    stadt = Stadt(Dateien(o.quelle), o.plaetze, re.sub(r"[|\r\n]", " ", o.name).upper()[:16])
    server = await asyncio.start_server(stadt.verbindung, "0.0.0.0", o.port, limit=16384)
    print(f"Die Stadt ist offen: http://{meine_adresse()}:{o.port}" + ("" if o.quelle else "  (ohne Browser-Version)"), flush=True)
    async with server: await server.serve_forever()


if __name__ == "__main__":
    try: asyncio.run(main())
    except KeyboardInterrupt: sys.exit(0)
