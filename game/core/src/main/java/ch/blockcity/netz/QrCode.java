package ch.blockcity.netz;

/** QR-Code der Version 3 mit Fehlerkorrektur L: 29 mal 29 Felder und Platz für 53 Zeichen. */
public final class QrCode {
    public static final int N = 29;
    private static final int DATEN = 55, KORREKTUR = 15;
    private final boolean[][] feld = new boolean[N][N], fest = new boolean[N][N];

    /** Dunkles Feld in Spalte x und Zeile y, von oben links gezählt. */
    public boolean dunkel(int x, int y) { return feld[y][x]; }

    public QrCode(String text) {
        byte[] t = text.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        if (t.length > 53) throw new IllegalArgumentException("zu lang");
        int[] w = new int[DATEN + KORREKTUR];
        int[] bit = {0};
        schreibe(w, bit, 4, 4);
        schreibe(w, bit, t.length, 8);
        for (byte b : t) schreibe(w, bit, b & 255, 8);
        schreibe(w, bit, 0, Math.min(4, DATEN * 8 - bit[0]));
        for (int i = (bit[0] + 7) / 8, k = 0; i < DATEN; i++, k++) w[i] = k % 2 == 0 ? 0xEC : 0x11;
        korrektur(w);
        muster();
        // Bits im Zickzack von rechts nach links, Maske 0
        int n = 0;
        for (int rechts = N - 1; rechts > 0; rechts -= 2) {
            if (rechts == 6) rechts--;
            for (int i = 0; i < N; i++) for (int k = 0; k < 2; k++) {
                int x = rechts - k;
                boolean hoch = ((rechts + 1) & 2) == 0;
                int y = hoch ? N - 1 - i : i;
                if (fest[y][x]) continue;
                boolean b = n < w.length * 8 && (w[n >> 3] >> 7 - (n & 7) & 1) == 1;
                n++;
                feld[y][x] = b ^ (x + y) % 2 == 0;
            }
        }
    }

    private static void schreibe(int[] w, int[] bit, int wert, int laenge) {
        for (int i = laenge - 1; i >= 0; i--, bit[0]++) if ((wert >> i & 1) == 1) w[bit[0] >> 3] |= 128 >> (bit[0] & 7);
    }

    private static int mal(int a, int b) {
        int r = 0;
        for (int i = 7; i >= 0; i--) { r = r << 1 ^ (r >> 7) * 0x11D; r ^= (b >> i & 1) * a; }
        return r;
    }

    /** Reed-Solomon über den Datenworten. */
    private static void korrektur(int[] w) {
        int[] g = new int[KORREKTUR];
        g[KORREKTUR - 1] = 1;
        int wurzel = 1;
        for (int i = 0; i < KORREKTUR; i++) {
            for (int j = 0; j < KORREKTUR; j++) { g[j] = mal(g[j], wurzel); if (j + 1 < KORREKTUR) g[j] ^= g[j + 1]; }
            wurzel = mal(wurzel, 2);
        }
        int[] rest = new int[KORREKTUR];
        for (int i = 0; i < DATEN; i++) {
            int f = w[i] ^ rest[0];
            System.arraycopy(rest, 1, rest, 0, KORREKTUR - 1);
            rest[KORREKTUR - 1] = 0;
            for (int j = 0; j < KORREKTUR; j++) rest[j] ^= mal(g[j], f);
        }
        System.arraycopy(rest, 0, w, DATEN, KORREKTUR);
    }

    private void setze(int x, int y, boolean d) { if (x >= 0 && y >= 0 && x < N && y < N) { feld[y][x] = d; fest[y][x] = true; } }

    private void muster() {
        for (int i = 0; i < N; i++) { setze(6, i, i % 2 == 0); setze(i, 6, i % 2 == 0); }
        int[][] ecken = {{3, 3}, {N - 4, 3}, {3, N - 4}};
        for (int[] e : ecken) for (int dy = -4; dy <= 4; dy++) for (int dx = -4; dx <= 4; dx++) { int d = Math.max(Math.abs(dx), Math.abs(dy)); setze(e[0] + dx, e[1] + dy, d != 2 && d != 4); }
        for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) setze(22 + dx, 22 + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
        // Formatangabe: Fehlerkorrektur L und Maske 0
        int daten = 1 << 3, rest = daten;
        for (int i = 0; i < 10; i++) rest = rest << 1 ^ (rest >> 9) * 0x537;
        int f = (daten << 10 | rest) ^ 0x5412;
        for (int i = 0; i <= 5; i++) setze(8, i, (f >> i & 1) == 1);
        setze(8, 7, (f >> 6 & 1) == 1); setze(8, 8, (f >> 7 & 1) == 1); setze(7, 8, (f >> 8 & 1) == 1);
        for (int i = 9; i < 15; i++) setze(14 - i, 8, (f >> i & 1) == 1);
        for (int i = 0; i < 8; i++) setze(N - 1 - i, 8, (f >> i & 1) == 1);
        for (int i = 8; i < 15; i++) setze(8, N - 15 + i, (f >> i & 1) == 1);
        setze(8, N - 8, true);
    }
}
