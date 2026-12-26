package ch.blockcity.activities.spiele;

/**
 * Spielt jedes Handyspiel über Berührungen, nie über Methoden der Regeln. Die Tests geben die Berührungen direkt an die Regeln,
 * das Szenario "handy" rechnet sie in Bildschirmpunkte um und schickt sie durch die echte Touch-Eingabe. Nur zum Prüfen.
 */
public final class Selbstspieler {
    /** Der Finger, in Feldeinheiten. */
    public interface Hand { void runter(float x, float y); void zieh(float x, float y); void los(float x, float y); }

    private final Spiel s;
    private final Hand h;
    private float warte, wx, wy, zx, zy;
    /** Laufende Geste: 0 keine, 1 Tipp hält, 2 Wischen. */
    private int geste, schritt;
    /** Ab jetzt spiele ich absichtlich schlecht, damit ich das Ende sehe. */
    public boolean verlieren;
    private int letzte = -1;

    public Selbstspieler(Spiel s, Hand h) { this.s = s; this.h = h; }

    private void tipp(float x, float y) { h.runter(x, y); wx = x; wy = y; geste = 1; }
    private void wisch(float x, float y, float dx, float dy) { h.runter(x, y); wx = x; wy = y; zx = x + dx; zy = y + dy; geste = 2; schritt = 0; }

    public void zug(float dt) {
        if (geste == 1) { h.los(wx, wy); geste = 0; return; }
        if (geste == 2) {
            schritt++;
            float k = Math.min(1, schritt / 3f);
            h.zieh(wx + (zx - wx) * k, wy + (zy - wy) * k);
            if (schritt >= 4) { h.los(zx, zy); geste = 0; }
            return;
        }
        if ((warte -= dt) > 0 || s.aus) return;
        if (s instanceof GrueziLauf a) gruezi(a);
        else if (s instanceof Tram a) tram(a);
        else if (s instanceof Lagerhaus a) lager(a);
        else if (s instanceof Abriss a) abriss(a);
        else if (s instanceof Geldstapel a) geld(a);
        else if (s instanceof Blindgaenger a) bomben(a);
        else if (s instanceof Stadttaube a) taube(a);
        else if (s instanceof Hochhaus a) turm(a);
        else if (s instanceof Viererreihe a) vierer(a);
        else if (s instanceof EggRace a) egg(a);
    }

    private void gruezi(GrueziLauf a) {
        warte = .05f; if (verlieren) return;
        GrueziLauf.Ding v = a.vorMir();
        if (v != null && v.d < 5 && a.gruss < .5f) { float[] r = v.art == GrueziLauf.GRUPPE ? a.knopfA : a.knopfE; tipp(r[0] + r[2] / 2, r[1] + r[3] / 2); return; }
        for (GrueziLauf.Ding k : a.weg) if ((k.art == GrueziLauf.KUH || k.art == GrueziLauf.STEIN) && k.spur == a.spur && k.d > 0 && k.d < a.tempo * .32f && a.sprung < 0) { wisch(s.breite / 2, 40, 0, 14); return; }
    }
    private void richte(int r) { wisch(s.breite / 2, 50, Tram.DX[r] * 12, Tram.DY[r] * 12); }

    /** Kürzester Weg zum Fahrgast mit Breitensuche, sonst irgendein freies Feld. */
    private void tram(Tram a) {
        if (verlieren) return;
        int n = Tram.B * Tram.H, start = a.ys[0] * Tram.B + a.xs[0], ziel = a.gastY * Tram.B + a.gastX;
        int[] vor = new int[n], q = new int[n];
        java.util.Arrays.fill(vor, -2);
        int e = 0, k = 0, best = -1;
        q[e++] = start; vor[start] = -1;
        while (k < e) {
            int i = q[k++];
            if (i == ziel) { best = i; break; }
            for (int r = 0; r < 4; r++) {
                int x = i % Tram.B + Tram.DX[r], y = i / Tram.B + Tram.DY[r];
                if (!a.frei(x, y) || vor[y * Tram.B + x] != -2 || a.tram(x, y) || i == start && r == (a.richtung + 2) % 4) continue;
                vor[y * Tram.B + x] = i; q[e++] = y * Tram.B + x;
            }
        }
        if (best < 0) best = e > 1 ? q[e - 1] : -1;
        if (best < 0) return;
        while (vor[best] != start) best = vor[best];
        for (int r = 0; r < 4; r++) if (a.xs[0] + Tram.DX[r] == best % Tram.B && a.ys[0] + Tram.DY[r] == best / Tram.B && r != a.richtung) richte(r);
    }

    private int zielX, zielDreh, versuch;
    private void lager(Lagerhaus a) {
        if (a.blink > 0) return;
        if (verlieren) { tipp(mitte(a.fallen, 0), mitte(a.fallen, 1)); warte = 0.1f; return; }
        int id = a.punkte * 31 + a.naechste + a.reihen * 7;
        if (letzte != a.zellen * 1000 + stand(a)) { plane(a); letzte = a.zellen * 1000 + stand(a); versuch = 0; }
        if (versuch++ > 14 || a.dreh == zielDreh && a.px == zielX) {
            if ((id & 1) == 0) tipp(mitte(a.fallen, 0), mitte(a.fallen, 1)); else wisch(a.ox + 25, 80, 0, -30);
            return;
        }
        if (a.dreh != zielDreh) { if ((id & 1) == 0) tipp(mitte(a.drehen, 0), mitte(a.drehen, 1)); else tipp(a.ox + 25, 60); }
        else if (Math.abs(zielX - a.px) > 1) wisch(a.ox + 25, 50, (zielX - a.px) * a.c * 1.02f + Math.signum(zielX - a.px) * 0.1f, 0);
        else { float[] t = zielX < a.px ? a.links : a.rechts; tipp(mitte(t, 0), mitte(t, 1)); }
    }
    private static float mitte(float[] r, int achse) { return r[achse] + r[achse + 2] / 2; }
    private static int stand(Lagerhaus a) { int n = 0; for (byte[] r : a.regal) for (byte b : r) if (b != 0) n++; return n; }

    /** Beste Lage nach Löchern, Höhe und Unebenheit. */
    private void plane(Lagerhaus a) {
        int n = Lagerhaus.KANTE[a.art]; double best = -1e9;
        int[] f = java.util.Arrays.copyOf(a.stein, 8);
        for (int d = 0; d < 4; d++) {
            for (int x = -2; x < Lagerhaus.B; x++) {
                int y = a.py;
                if (!a.passt(x, y, f)) continue;
                while (a.passt(x, y - 1, f)) y--;
                boolean[][] g = new boolean[Lagerhaus.H + 4][Lagerhaus.B];
                for (int i = 0; i < Lagerhaus.H; i++) for (int j = 0; j < Lagerhaus.B; j++) g[i][j] = a.regal[i][j] != 0;
                for (int i = 0; i < a.zellen; i++) g[y + f[i * 2 + 1]][x + f[i * 2]] = true;
                int voll = 0, loch = 0, hoch = 0, uneben = 0, vor = -1;
                for (boolean[] r : g) { boolean v = true; for (boolean b : r) v &= b; if (v) voll++; }
                for (int j = 0; j < Lagerhaus.B; j++) {
                    int h0 = 0;
                    for (int i = g.length - 1; i >= 0; i--) if (g[i][j]) { if (h0 == 0) h0 = i + 1; } else if (h0 > 0) loch++;
                    hoch += h0; if (vor >= 0) uneben += Math.abs(vor - h0); vor = h0;
                }
                double w = voll * 0.76 - hoch * 0.51 - loch * 0.8 - uneben * 0.18;
                if (w > best) { best = w; zielX = x; zielDreh = d; }
            }
            int[] g = f.clone();
            for (int i = 0; i < a.zellen; i++) { g[i * 2] = f[i * 2 + 1]; g[i * 2 + 1] = n - 1 - f[i * 2]; }
            f = g;
        }
    }

    private boolean unten;
    private void abriss(Abriss a) {
        if (a.pause > 0) return;
        if (!unten) { h.runter(a.breite / 2, 30); zx = a.breite / 2; unten = true; return; }
        if (a.klebt) { h.los(zx, 30); unten = false; warte = 0.1f; return; }
        float x = Abriss.W / 2, y = 1e9f;
        for (int i = 0; i < Abriss.KUGELN; i++) if (a.da[i] && a.vy[i] < 0 && a.ky[i] < y) { y = a.ky[i]; x = a.kx[i]; }
        if (verlieren) x = x > Abriss.W / 2 ? 0 : Abriss.W;
        else x += (float) Math.sin(a.punkte) * 6;
        zx += Math.max(-6, Math.min(6, (x - a.bagger) * a.k / 1.35f));
        h.zieh(zx, 30);
    }

    private void geld(Geldstapel a) {
        if (a.weg > 0) return;
        int[] folge = verlieren ? new int[]{0, 1, 2, 3} : new int[]{3, 0, 2, 1};
        // Ich probiere der Reihe nach, erkenne an der Zugzahl, ob sich etwas bewegt hat
        if (a.zuege != letzte) { letzte = a.zuege; versuch = 0; }
        if (verlieren) { int r = (a.zuege + versuch++) % 4; wisch(s.breite / 2, 50, Tram.DX[r] * 14, Tram.DY[r] * 14); return; }
        int r = folge[(versuch++ + (versuch > 1 ? 0 : a.zuege % 2)) % 4];
        wisch(s.breite / 2, 50, Tram.DX[r] * 14, Tram.DY[r] * 14);
        warte = 0.02f;
    }

    private void bomben(Blindgaenger a) {
        if (a.pause > 0) return;
        warte = 0.12f;
        int n = Blindgaenger.N, frei = -1, mine = -1;
        if (!a.gelegt) frei = n / 2;
        for (int i = 0; i < n && a.gelegt; i++) {
            if (a.offen[i]) continue;
            if (a.bombe[i]) { if (!a.flagge[i] && a.nachbarnOffen(i)) mine = i; }
            else if (a.nachbarnOffen(i) || frei < 0) frei = i;
        }
        if (mine >= 0 && (a.setzen || a.flaggen < 3)) { // die ersten Flaggen setze ich über die Taste
            if (!a.setzen) { tipp(mitte(a.markieren, 0), mitte(a.markieren, 1)); return; }
            tipp(feldX(a, mine), feldY(a, mine)); return;
        }
        if (a.setzen) { tipp(mitte(a.graben, 0), mitte(a.graben, 1)); return; }
        if (verlieren && a.gelegt) for (int i = 0; i < n; i++) if (a.bombe[i] && !a.flagge[i]) { tipp(feldX(a, i), feldY(a, i)); return; }
        if (frei >= 0) tipp(feldX(a, frei), feldY(a, frei));
    }
    private static float feldX(Blindgaenger a, int i) { return a.ox + (i % Blindgaenger.B + 0.5f) * a.c; }
    private static float feldY(Blindgaenger a, int i) { return a.oy + (i / Blindgaenger.B + 0.5f) * a.c; }

    private void taube(Stadttaube a) {
        if (verlieren) return;
        float ziel = 55, nah = 1e9f;
        for (int i = 0; i < Stadttaube.N; i++) {
            float d = a.hx[i] + Stadttaube.HB / 2 + Stadttaube.R - Stadttaube.X;
            if (d > 0 && d < nah) { nah = d; ziel = a.mitte[i] - a.luecke[i] * 0.2f; }
        }
        if (a.y < ziel && a.vy < 5) tipp(s.breite * 0.6f, 40);
    }

    private void turm(Hochhaus a) {
        if (a.faellt) return;
        float ziel = a.sx[a.stock - 1];
        float fehler = verlieren ? (ziel > 0 ? -30 : 30) : a.stock % 3 == 0 ? 2.5f : 0;
        if (Math.abs(a.x - ziel - fehler) < (verlieren ? 6 : 1.6f)) tipp(s.breite / 2, 40);
    }

    private void vierer(Viererreihe a) {
        if (!a.ichDran()) return;
        int s0 = -1;
        if (verlieren) { for (int i = 0; i < 7 && s0 < 0; i++) if (a.oben((a.zuege + i * 2) % 7) >= 0) s0 = (a.zuege + i * 2) % 7; }
        else {
            // Ich drehe das Brett um und lasse den Computer für mich rechnen
            int stufe = a.level; a.level = 5;
            for (int i = 0; i < a.feld.length; i++) if (a.feld[i] != 0) a.feld[i] = (byte) (3 - a.feld[i]);
            s0 = a.waehle();
            for (int i = 0; i < a.feld.length; i++) if (a.feld[i] != 0) a.feld[i] = (byte) (3 - a.feld[i]);
            a.level = stufe;
        }
        if (s0 >= 0) tipp(a.ox + (s0 + 0.5f) * a.c, 40);
        warte = 0.1f;
    }

    private void egg(EggRace a) {
        if (verlieren) return;
        for (EggRace.Section q : a.track) {
            float d = q.position - a.distance - EggRace.FIGUR;
            if (q.obstacle == 1) { if (d < 80 && d > -60 && a.duck < 0.2f && a.height <= 0) { tipp(mitte(a.ducken, 0), mitte(a.ducken, 1)); return; } }
            else if (q.obstacle == 0) { if (d < a.tempo() * 0.33f && d > 0 && a.height <= 0) tipp(20, 40); }
            else if (d < a.tempo() * 0.55f && d > 0 && (a.height <= 0 || a.velocity < 120 && a.height > 40 && d > 20)) tipp(20, 40);
        }
    }
}
