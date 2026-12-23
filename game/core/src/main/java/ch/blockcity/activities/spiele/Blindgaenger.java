package ch.blockcity.activities.spiele;

/** BLINDGÄNGER: Auf der Baustelle liegen alte Bomben. Die Zahlen sagen, wie viele daneben stecken. */
final class Blindgaenger extends Spiel {
    static final int B = 11, H = 8, N = B * H;
    final boolean[] bombe = new boolean[N], offen = new boolean[N], flagge = new boolean[N];
    final byte[] zahl = new byte[N];
    int bomben, zu, flaggen, level, getroffen;
    boolean gelegt, setzen;
    float pause;
    private int finger = -1, druck = -1;
    private float druckZeit;
    private boolean lang;
    private final int[] liste = new int[N];
    float c, ox, oy;
    final float[] graben = new float[4], markieren = new float[4];

    @Override String id() { return "bomben"; }
    @Override public String titel() { return "BLINDGÄNGER"; }
    @Override String[] anleitung() { return new String[]{"TIPPE EIN FELD AN, DANN GRÄBST DU ES AUF.", "DIE ZAHL ZEIGT, WIE VIELE BOMBEN RUNDHERUM LIEGEN.", "FÜR EINE FLAGGE LANGE DRÜCKEN ODER AUF FLAGGE UMSCHALTEN."}; }

    @Override void masse(float b) {
        super.masse(b);
        float seite = Math.min((b - 30) / B, 98f / H), unten = Math.min((b - 2) / B, 80f / H);
        if (seite >= unten) { // Tasten rechts
            c = seite;
            float ganz = B * c + 28; ox = (b - ganz) / 2; oy = (100 - H * c) / 2;
            setze(graben, ox + B * c + 3, 52, 25, 34); setze(markieren, ox + B * c + 3, 14, 25, 34);
        } else {
            c = unten; ox = (b - B * c) / 2; oy = 100 - H * c - 1;
            float w = (B * c - 3) / 2;
            setze(graben, ox, 1, w, oy - 3); setze(markieren, ox + w + 3, 1, w, oy - 3);
        }
    }

    @Override void neu() { punkte = 0; aus = false; level = 1; setzen = false; feld(); }

    private void feld() {
        java.util.Arrays.fill(bombe, false); java.util.Arrays.fill(offen, false); java.util.Arrays.fill(flagge, false);
        bomben = Math.min(22, 8 + level * 2); zu = N; flaggen = 0; gelegt = false; pause = 0; druck = -1; finger = -1; getroffen = -1;
    }

    /** Beim ersten Feld liegt rundherum nie eine Bombe. */
    void lege(int start) {
        gelegt = true;
        for (int n = 0; n < bomben; ) {
            int i = z.nextInt(N);
            if (bombe[i] || Math.abs(i % B - start % B) <= 1 && Math.abs(i / B - start / B) <= 1) continue;
            bombe[i] = true; n++;
        }
        for (int i = 0; i < N; i++) zahl[i] = (byte) nachbarn(i, 0);
    }

    /** was: 0 Bomben, 1 Flaggen rundherum. */
    int nachbarn(int i, int was) {
        int n = 0;
        for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
            int x = i % B + dx, y = i / B + dy;
            if (x < 0 || y < 0 || x >= B || y >= H || dx == 0 && dy == 0) continue;
            if (was == 0 ? bombe[y * B + x] : flagge[y * B + x]) n++;
        }
        return n;
    }

    /** Grenzt das Feld an ein aufgegrabenes? */
    boolean nachbarnOffen(int i) {
        for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
            int x = i % B + dx, y = i / B + dy;
            if (x >= 0 && y >= 0 && x < B && y < H && offen[y * B + x]) return true;
        }
        return false;
    }

    void tippe(int i) {
        if (aus || pause > 0) return;
        if (offen[i]) { // Zahl mit genug Flaggen: den Rest rundherum aufgraben
            if (zahl[i] == 0 || nachbarn(i, 1) != zahl[i]) return;
            for (int dy = -1; dy <= 1 && !aus; dy++) for (int dx = -1; dx <= 1 && !aus; dx++) {
                int x = i % B + dx, y = i / B + dy;
                if (x >= 0 && y >= 0 && x < B && y < H && !offen[y * B + x] && !flagge[y * B + x]) grabe(y * B + x);
            }
        } else if (!flagge[i]) grabe(i);
    }

    private void grabe(int i) {
        if (!gelegt) lege(i);
        if (bombe[i]) { getroffen = i; vorbei("BUMM! EINE ALTE BOMBE"); ton("explosion", 0.6f, 1f); return; }
        int n = 0, k = 0;
        liste[n++] = i; offen[i] = true;
        while (k < n) {
            int j = liste[k++];
            if (flagge[j]) { flagge[j] = false; flaggen--; }
            zu--; punkte += level;
            if (zahl[j] != 0) continue;
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                int x = j % B + dx, y = j / B + dy;
                if (x < 0 || y < 0 || x >= B || y >= H || offen[y * B + x]) continue;
                offen[y * B + x] = true; liste[n++] = y * B + x;
            }
        }
        ton("step", 0.5f, n > 1 ? 0.8f : 1.2f);
        if (zu == bomben) { punkte += 50 * level; pause = 1.6f; ton("mission", 0.5f, 1f); }
    }

    void markiere(int i) {
        if (aus || pause > 0 || offen[i] || !gelegt) return;
        flagge[i] = !flagge[i]; flaggen += flagge[i] ? 1 : -1;
        ton("click", 0.4f, flagge[i] ? 1.3f : 0.8f);
    }

    @Override int stufe() { return level; }
    @Override void schritt(float dt) {
        if (pause > 0) { pause -= dt; if (pause <= 0) { level++; feld(); } return; }
        if (druck >= 0 && !lang && (druckZeit += dt) > 0.35f) { lang = true; markiere(druck); }
    }

    int bei(float x, float y) {
        int a = (int) Math.floor((x - ox) / c), b = (int) Math.floor((y - oy) / c);
        return a < 0 || b < 0 || a >= B || b >= H ? -1 : b * B + a;
    }

    @Override void runter(float x, float y, int f) {
        if (drin(graben, x, y)) { setzen = false; ton("click", 0.4f, 1f); return; }
        if (drin(markieren, x, y)) { setzen = true; ton("click", 0.4f, 1.2f); return; }
        finger = f; druck = bei(x, y); druckZeit = 0; lang = false;
    }
    @Override void gezogen(float x, float y, int f) { if (f == finger && druck >= 0 && !lang && bei(x, y) != druck) druck = -1; }
    @Override void los(float x, float y, int f) {
        if (f != finger) return;
        finger = -1;
        if (druck >= 0 && !lang) { if (setzen && !offen[druck]) markiere(druck); else tippe(druck); }
        druck = -1;
    }
}
