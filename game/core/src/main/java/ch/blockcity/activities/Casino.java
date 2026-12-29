package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;

/** Casino-App im Handy: Blackjack, Spielautomat, Roulette. Eigener Zustand, Zeichnen und Touch. */
public class Casino extends PhoneApp {
    /** ZURÜCK führt aus einem Spiel in die Lobby, ausser es läuft gerade eine Runde. */
    @Override public boolean back() { if (game == LOBBY || busy()) return false; press(B_LOBBY); return true; }
    @Override public boolean eigeneFormen() { return true; }
    private static final int LOBBY = 0, BJ = 1, SLOT = 2, ROU = 3, COIN = 4;
    // Blackjack-Zustände
    private static final int S_BET = 0, S_PLAY = 1, S_DEALER = 2, S_DONE = 3;
    private static final int B_BJ = 1, B_SLOT = 2, B_ROU = 3, B_CHIP0 = 10, B_DEAL = 20, B_HIT = 21, B_STAND = 22, B_DOUBLE = 23, B_AGAIN = 24,
            B_SPIN = 30, B_BT0 = 40, B_LOBBY = 60, B_NMINUS = 50, B_NPLUS = 51, B_COIN = 4, B_HEADS = 70, B_TAILS = 71, B_FLIP = 72, B_CLEAR = 73, B_ALLIN = 74;
    private static final int[] CHIPS = {10, 50, 100, 500};
    private static final String[] RANKS = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "B", "D", "K"};
    private static final Color DARK = new Color(0.1f, 0.1f, 0.12f, 1),
            CRED = new Color(0.85f, 0.1f, 0.1f, 1);

    public static int totalWon; // Gesamtgewinn (netto) seit Spielstart

    private int game = LOBBY;
    private String popup = ""; private float popupT; private boolean popupWin;
    private int curBet; // aktueller Einsatz (Chips werden addiert), bleibt nach der Runde erhalten
    // Münzwurf
    private boolean coinSpinning;
    private float coinT, coinFreeze = -1f;
    private int coinPick, coinResult = -1, coinBetAmt;
    private static final float COIN_TIME = 1.5f;
    private static final Color COIN_DARK = new Color(0.65f, 0.45f, 0.05f, 1f);

    // Blackjack
    private final int[] deck = new int[52];
    private int deckPos;
    private final int[] ph = new int[12], dh = new int[12];
    private int pn, dn, bjState = S_BET, bet, totalBet;
    private boolean reveal;
    private float dealerT;
    private String result = "";

    // Slots
    private final int[] reel = new int[3];
    private final float[] reelStop = {0.9f, 1.6f, 2.3f};
    private float slotT = 99f, slotBet;
    private boolean slotSpinning;
    private int slotBetAmt;

    // Roulette
    private boolean rouSpinning;
    private float rouT;
    private int rouResult = -1, rouShown = -1, rouType, rouNum = 7, rouBetAmt;
    private static final boolean[] REDS = new boolean[37];
    static { for (int n : new int[]{1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36}) REDS[n] = true; }

    @Override public String title() { return "CASINO"; }
    private boolean vorOrt;
    private int gebuehren;
    private int letzterEinsatz = -1;
    private String kostenText;

    @Override public void onOpen() {
        super.onOpen();
        vorOrt = false;
        letzterEinsatz = -1;
        if (!busy()) game = LOBBY;
        popupT = 0;
    }

    void imGebaeude() { vorOrt = true; }

    // Ich runde auf den nächsten ganzen Franken. Bei 50 Rappen runde ich auf.
    private int gebuehr(int einsatz) { return vorOrt ? 0 : (einsatz + 10) / 20; }

    private boolean bezahlbar(int einsatz) {
        return einsatz > 0 && einsatz <= Integer.MAX_VALUE / 50
                && einsatz + gebuehr(einsatz) <= world.money;
    }

    private boolean einsetzen(int einsatz, boolean doppeln) {
        if (!bezahlbar(einsatz)) return false;
        int zuschlag = gebuehr(einsatz);
        if (!world.spendMoney(einsatz + zuschlag, null)) return false;
        gebuehren = (doppeln ? gebuehren : 0) + zuschlag;
        return true;
    }

    private boolean busy() { return bjState == S_PLAY && game == BJ || bjState == S_DEALER && game == BJ || slotSpinning && game == SLOT || rouSpinning && game == ROU || coinSpinning && game == COIN; }

    private int chipAmt() { if (!busy() && curBet > 0 && !bezahlbar(curBet)) curBet = 0; return curBet; }

    /** Der höchste Einsatz, den ich mitsamt Gebühr noch bezahlen kann. */
    private int allesGeld() {
        int g = Math.min(world.money, Integer.MAX_VALUE / 50);
        if (!vorOrt) g = (int) (g / 1.05);
        while (g > 0 && !bezahlbar(g)) g--;
        while (bezahlbar(g + 1)) g++;
        return Math.max(0, g);
    }

    private void addChip(int v) {
        if (!bezahlbar(curBet + v)) { say("ZU WENIG GELD", 1.2f); return; }
        int old = curBet; curBet += v;
        System.out.println("[CASINO] BET " + old + "+" + v + "=" + curBet);
    }

    @Override
    protected void press(int id) {
        if (id == B_LOBBY) { if (!busy()) game = LOBBY; return; }
        if (id == B_BJ) { game = BJ; bjState = S_BET; popupT = 0; }
        else if (id == B_SLOT) { game = SLOT; popupT = 0; }
        else if (id == B_ROU) { game = ROU; popupT = 0; }
        else if (id == B_COIN) { game = COIN; popupT = 0; }
        else if (id >= B_CHIP0 && id < B_CHIP0 + 4) addChip(CHIPS[id - B_CHIP0]);
        else if (id == B_CLEAR) curBet = 0;
        else if (id == B_ALLIN) curBet = allesGeld();
        else if (id == B_HEADS) coinPick = 0;
        else if (id == B_TAILS) coinPick = 1;
        else if (id == B_FLIP) flipCoin();
        else if (id == B_DEAL) dealBj();
        else if (id == B_HIT) hit();
        else if (id == B_STAND) stand();
        else if (id == B_DOUBLE) doubleDown();
        else if (id == B_AGAIN) { bjState = S_BET; popupT = 0; }
        else if (id == B_SPIN) { if (game == SLOT) spinSlots(); else spinRoulette(); }
        else if (id >= B_BT0 && id < B_BT0 + 5) rouType = id - B_BT0;
        else if (id == B_NMINUS) { rouNum = (rouNum + 36) % 37; rouType = 4; }
        else if (id == B_NPLUS) { rouNum = (rouNum + 1) % 37; rouType = 4; }
    }

    private void showResult(int net, String txt) {
        net -= gebuehren;
        gebuehren = 0;
        totalWon += net;
        popupT = 3f; popupWin = net > 0;
        sb.setLength(0);
        if (txt != null) sb.append(txt);
        else if (net > 0) sb.append("+").append(ch.blockcity.economy.MenuUi.chf(net));
        else sb.append("VERLOREN");
        popup = sb.toString();
    }

    // ---------------- Blackjack ----------------
    private static int cardVal(int c) { int r = c % 13; return r == 0 ? 11 : Math.min(10, r + 1); }

    private static int total(int[] h, int n) {
        int t = 0, aces = 0;
        for (int i = 0; i < n; i++) { t += cardVal(h[i]); if (h[i] % 13 == 0) aces++; }
        while (t > 21 && aces > 0) { t -= 10; aces--; }
        return t;
    }

    private int draw() {
        if (deckPos >= 52) shuffle();
        return deck[deckPos++];
    }

    private void shuffle() {
        for (int i = 0; i < 52; i++) deck[i] = i;
        for (int i = 51; i > 0; i--) { int j = MathUtils.random(i); int t = deck[i]; deck[i] = deck[j]; deck[j] = t; }
        deckPos = 0;
    }

    private void dealBj() {
        int amt = chipAmt();
        if (!einsetzen(amt, false)) { showResult(0, "KEIN GELD"); popupWin = false; return; }
        bet = amt; totalBet = amt;
        shuffle();
        pn = 0; dn = 0; reveal = false; result = ""; popupT = 0;
        ph[pn++] = draw(); dh[dn++] = draw(); ph[pn++] = draw(); dh[dn++] = draw();
        bjState = S_PLAY;
        if (total(ph, pn) == 21) { reveal = true; finishBj(); }
    }

    private void hit() {
        if (bjState != S_PLAY || pn >= 11) return;
        ph[pn++] = draw();
        int t = total(ph, pn);
        if (t > 21) { reveal = true; finishBj(); }
        else if (t == 21) stand();
    }

    private void stand() {
        if (bjState != S_PLAY) return;
        reveal = true; bjState = S_DEALER; dealerT = 0f;
    }

    private void doubleDown() {
        if (bjState != S_PLAY || pn != 2 || !einsetzen(bet, true)) return;
        totalBet += bet;
        ph[pn++] = draw();
        if (total(ph, pn) > 21) { reveal = true; finishBj(); } else stand();
    }

    /** Auswertung: Zahlt aus und zeigt Popup. */
    private void finishBj() {
        bjState = S_DONE;
        int p = total(ph, pn), d = total(dh, dn);
        boolean pbj = pn == 2 && p == 21, dbj = dn == 2 && d == 21;
        int pay;
        if (p > 21) { pay = 0; result = "ÜBERKAUFT"; }
        else if (pbj && !dbj) { pay = totalBet * 5 / 2; result = "BLACKJACK! 3:2"; }
        else if (dbj && !pbj) { pay = 0; result = "DEALER BLACKJACK"; }
        else if (d > 21) { pay = totalBet * 2; result = "DEALER ÜBERKAUFT"; }
        else if (p > d) { pay = totalBet * 2; result = "GEWONNEN"; }
        else if (p == d) { pay = totalBet; result = "UNENTSCHIEDEN"; }
        else { pay = 0; result = "VERLOREN"; }
        if (pay > 0) world.addMoney(pay, null);
        int net = pay - totalBet;
        System.out.println("[CASINO] BJ player=" + p + " dealer=" + d + " bet=" + totalBet + " pay=" + pay + " " + result);
        showResult(net, net == 0 ? "UNENTSCHIEDEN" : null);
    }

    // ---------------- Slots ----------------
    private void spinSlots() {
        if (slotSpinning) return;
        int amt = chipAmt();
        if (!einsetzen(amt, false)) { showResult(0, "KEIN GELD"); popupWin = false; return; }
        slotBetAmt = amt;
        for (int i = 0; i < 3; i++) reel[i] = MathUtils.random(4);
        slotT = 0f; slotSpinning = true; popupT = 0;
    }

    private int slotPay(int amt) {
        if (reel[0] == reel[1] && reel[1] == reel[2]) {
            int[] mult = {5, 10, 50, 25, 15}; // Kirsche, Glocke, 7, BAR, Stern
            return amt * mult[reel[0]];
        }
        int ch = 0; for (int i = 0; i < 3; i++) if (reel[i] == 0) ch++;
        return ch >= 2 ? amt : 0;
    }

    // ---------------- Roulette ----------------
    private void spinRoulette() {
        if (rouSpinning) return;
        int amt = chipAmt();
        if (!einsetzen(amt, false)) { showResult(0, "KEIN GELD"); popupWin = false; return; }
        rouBetAmt = amt; rouResult = MathUtils.random(36); rouT = 0f; rouSpinning = true; popupT = 0;
    }

    private void finishRoulette() {
        int n = rouResult, pay = 0;
        boolean red = REDS[n];
        switch (rouType) {
            case 0: if (n > 0 && red) pay = rouBetAmt * 2; break;
            case 1: if (n > 0 && !red) pay = rouBetAmt * 2; break;
            case 2: if (n > 0 && n % 2 == 0) pay = rouBetAmt * 2; break;
            case 3: if (n % 2 == 1) pay = rouBetAmt * 2; break;
            default: if (n == rouNum) pay = rouBetAmt * 36; break;
        }
        if (pay > 0) world.addMoney(pay, null);
        System.out.println("[CASINO] ROU n=" + n + " type=" + rouType + " bet=" + rouBetAmt + " pay=" + pay);
        showResult(pay - rouBetAmt, pay == rouBetAmt ? "UNENTSCHIEDEN" : null);
    }

    // ---------------- Münzwurf ----------------
    private void flipCoin() {
        if (coinSpinning) return;
        int amt = chipAmt();
        if (!einsetzen(amt, false)) { showResult(0, "KEIN GELD"); popupWin = false; return; }
        coinBetAmt = amt; coinResult = MathUtils.random(1); coinT = 0f; coinSpinning = true; popupT = 0;
    }

    private void finishCoin() {
        coinSpinning = false;
        int pay = coinResult == coinPick ? coinBetAmt * 2 : 0;
        if (pay > 0) world.addMoney(pay, null);
        System.out.println("[CASINO] COIN pick=" + coinPick + " result=" + coinResult + " bet=" + coinBetAmt + " pay=" + pay);
        showResult(pay - coinBetAmt, null);
    }

    // ---------------- Debug ----------------
    public void debugSetup(GameWorld w, int a) {
        world = w;
        w.money = Math.max(w.money, 5000);
        curBet = 0; coinSpinning = false; coinFreeze = -1f;
        if (a == 8 || a == 9) {
            game = COIN;
            curBet = 100;
            int vorher = w.money, netto = totalWon;
            flipCoin();
            int kosten = a == 8 ? 105 : 100;
            if (w.money != vorher - kosten) throw new AssertionError("Einsatz");
            coinResult = coinPick;
            finishCoin();
            if (w.money != vorher + 200 - kosten || totalWon - netto != 200 - kosten)
                throw new AssertionError("Münzwurf");
            System.out.println("[CASINO] Einsatz mit Gebühr=" + kosten + " Netto=" + (w.money - vorher));
            return;
        }
        if (a >= 5 && a <= 7) {
            game = COIN; coinPick = 0;
            press(B_CHIP0); press(B_CHIP0); press(B_CHIP0 + 2); // 10+10+100
            System.out.println("[CASINO] DEBUG bet sum 10+10+100=" + curBet);
            if (a == 6) { flipCoin(); coinT = 0.45f; coinFreeze = 0.45f; }
            if (a == 7) { coinPick = 1; flipCoin(); coinT = 1.4f; }
            return;
        }
        if (a == 1) {
            game = BJ; shuffle(); pn = 0; dn = 0; bet = 100; totalBet = 100; reveal = false; bjState = S_PLAY;
            ph[pn++] = 12; dh[dn++] = 26 + 5; ph[pn++] = 13 + 9; dh[dn++] = 39 + 3; ph[pn++] = 39 + 4;
        } else if (a == 2) { game = SLOT; curBet = 100; spinSlots(); slotT = 1.2f; }
        else if (a == 4) { game = LOBBY; }
        else { game = ROU; curBet = 100; rouType = 4; rouNum = 17; spinRoulette(); rouT = 1.5f; }
    }

    /** Test der Blackjack-Logik: spielt n Haende mit Dealer-Regel und Basisstrategie 17+. */
    public void debugHands(GameWorld w, int n) {
        world = w; game = BJ; curBet = 10;
        for (int i = 0; i < n; i++) {
            dealBj();
            int guard = 0;
            while (bjState == S_PLAY && guard++ < 20) { if (total(ph, pn) < 17) hit(); else stand(); }
            while (bjState == S_DEALER && guard++ < 40) { if (total(dh, dn) < 17) dh[dn++] = draw(); else finishBj(); }
        }
        game = LOBBY;
    }

    // ---------------- Zeichnen ----------------
    private static final int[] WHEEL = {0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26};
    private static final int[] WHEEL_IDX = new int[37];
    static { for (int i = 0; i < 37; i++) WHEEL_IDX[WHEEL[i]] = i; }
    private static final float[][] CHIPCOL = {{0.2f, 0.4f, 0.85f}, {0.8f, 0.15f, 0.15f}, {0.1f, 0.6f, 0.25f}, {0.45f, 0.18f, 0.65f}, {0.92f, 0.66f, 0.1f}};
    private float lx, lw, rx, rw, popCx, popCy, rouBase;
    // Text-Cache gegen Allokation pro Frame
    private final int[] fa = new int[12], fb = new int[12];
    private final String[] fs = new String[12];

    /** Gecachter Text: prefix + a (als Zahl mit Hochkomma) und optional mid + b. */
    private String fm(int slot, String prefix, int a, String mid, int b) {
        if (fs[slot] == null || fa[slot] != a || fb[slot] != b) {
            sb.setLength(0); sb.append(prefix);
            if (a < 0) { sb.append('-'); money(sb, -a); } else money(sb, a);
            if (mid != null) { sb.append(mid); money(sb, b); }
            fs[slot] = sb.toString(); fa[slot] = a; fb[slot] = b;
        }
        return fs[slot];
    }

    private float sz(Hud hud, float pxH) { return pxH / hud.textHeight(1f); }

    private void button(Hud hud, float x, float y, float w, float h, String label, float r, float g, float b, int id, boolean on, float sz) {
        hud.box(x, y, w, h, on ? r : r * 0.4f, on ? g : g * 0.4f, on ? b : b * 0.4f, 1f);
        fit(hud, label, x + w / 2, y + h / 2 + hud.textHeight(sz) / 2, w - 12f, sz, on ? WHITE : GRAY, 1);
        if (on) region(x, y, w, h, id);
    }

    private static void money(StringBuilder s, int v) {
        int start = s.length();
        s.append(v);
        for (int i = s.length() - 3; i > start; i -= 3) s.insert(i, '\'');
    }

    private void disc(Hud hud, float cx, float cy, float r, float cr, float cg, float cb) {
        ShapeRenderer sr = hud.shapes;
        sr.begin(ShapeRenderer.ShapeType.Filled);
        sr.setColor(cr, cg, cb, 1f);
        sr.circle(cx, cy, r, 28);
        sr.end();
    }

    private void outline(Hud hud, float x, float y, float w, float h, boolean sel) {
        hud.box(x - 3, y - 3, w + 6, h + 6, sel ? 1f : 0.05f, sel ? 0.85f : 0.05f, sel ? 0.2f : 0.05f, 1f);
    }

    /** Runde Chip-Taste, Tippflaeche = Quadrat um den Kreis. */
    private void chip(Hud hud, float cx, float cy, float r, String label, int i, boolean sel, boolean on, int id) {
        float k = on ? 1f : 0.45f;
        float[] c = CHIPCOL[i];
        if (sel) disc(hud, cx, cy, r * 1.1f, 1f, 0.9f, 0.3f);
        disc(hud, cx, cy, r * 0.96f, c[0] * k, c[1] * k, c[2] * k);
        disc(hud, cx, cy, r * 0.78f, 0.95f * k, 0.95f * k, 0.95f * k);
        disc(hud, cx, cy, r * 0.70f, c[0] * k, c[1] * k, c[2] * k);
        float s0 = sz(hud, r * 0.55f);
        fit(hud, label, cx, cy + hud.textHeight(s0) / 2, r * 1.5f, s0, on ? WHITE : GRAY, 1);
        if (on) region(cx - r, cy - r, r * 2, r * 2, id);
    }

    private void chipRow(Hud hud, float x, float y, float w, float h, boolean on) {
        String[] lb = {"10", "50", "100", "500"};
        float cell = w / 4f, r = Math.min(h / 2f, cell / 2f * 0.95f);
        for (int i = 0; i < 4; i++) chip(hud, x + cell * (i + 0.5f), y + h / 2f, r, lb[i], i, false, on, B_CHIP0 + i);
    }

    /** Grosse Einsatz-Anzeige mit LÖSCHEN-Knopf. */
    private void betBar(Hud hud, float x, float y, float w, float h, float m, int amt, boolean on) {
        hud.box(x, y, w, h, 0.2f, 0.17f, 0.05f, 1f);
        float cw2 = w * 0.25f;
        fit(hud, fm(4, "EINSATZ CHF ", amt, null, 0), x + m * 0.6f, y + h / 2 + hud.textHeight(1f) / 2, w - 2 * cw2 - m * 1.8f, 1f, GOLD, 0);
        button(hud, x + w - 2 * cw2 - m * 0.6f, y + m * 0.3f, cw2, h - m * 0.6f, "ALL IN", 0.85f, 0.55f, 0.1f, B_ALLIN, on && world.money > 0, 0.75f);
        button(hud, x + w - cw2 - m * 0.3f, y + m * 0.3f, cw2, h - m * 0.6f, "LÖSCHEN", 0.6f, 0.2f, 0.2f, B_CLEAR, on && curBet > 0, 0.75f);
    }

    private float counterH(Hud hud, float m) { return hud.textHeight(0.6f) + hud.textHeight(1.1f) + m * 1.8f; }

    private void counter(Hud hud, float x, float y, float w, float h, float m) {
        hud.box(x, y, w, h, 0.12f, 0.12f, 0.2f, 1f);
        hud.drawText("CHIPS", x + m, y + h - m * 0.5f, 0.75f, GRAY, 0);
        fit(hud, fm(0, "CHF ", world.money, null, 0), x + w - m, y + m * 0.6f + hud.textHeight(1.1f), w - 2 * m, 1.1f, GREEN, 2);
    }

    private void popupBox(Hud hud, float m) {
        if (popupT <= 0) return;
        float a = Math.min(1f, popupT * 2f);
        float pw = Math.min(lw * 0.85f, hud.textHeight(1.4f) * 12f), ph = hud.textHeight(1.4f) * 2.2f;
        float px = popCx - pw / 2, py = popCy - ph / 2;
        hud.box(px - 3, py - 3, pw + 6, ph + 6, popupWin ? 0.3f : 0.7f, popupWin ? 0.8f : 0.2f, 0.2f, a);
        hud.box(px, py, pw, ph, 0f, 0f, 0f, 0.9f * a);
        fit(hud, popup, popCx, py + ph / 2 + hud.textHeight(1.4f) / 2, pw - 2 * m, 1.4f, popupWin ? GREEN : RED, 1);
    }

    @Override
    protected void draw(Hud hud, float x, float y, float cw, float h, float m) {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        if (popupT > 0) popupT -= dt;
        float hh = hud.textHeight(0.8f) + m * 0.8f;
        float ty = y + h - hh;
        if (game == LOBBY) hud.drawText(vorOrt ? "CASINO" : "ONLINE CASINO", x + m, y + h - m * 0.3f, 1f, GOLD, 0);
        else {
            float bw = hud.textWidth("LOBBY", 0.8f) + m * 3f;
            if (!busy()) button(hud, x + m, ty, bw, hh, "LOBBY", 0.3f, 0.3f, 0.45f, B_LOBBY, true, 0.8f);
            String t = game == BJ ? "BLACKJACK" : game == SLOT ? "SPIELAUTOMAT" : game == COIN ? "MÜNZWURF" : "ROULETTE";
            hud.drawText(t, x + m * 2 + bw, ty + hh / 2 + hud.textHeight(0.9f) / 2, 0.9f, GOLD, 0);
        }
        if (letzterEinsatz != curBet) {
            letzterEinsatz = curBet;
            kostenText = vorOrt ? "VOR ORT OHNE GEBÜHR" : curBet == 0 ? "ONLINE 5 % GEBÜHR"
                    : "ONLINE 5 %  +" + ch.blockcity.economy.MenuUi.chf(gebuehr(curBet));
        }
        fit(hud, kostenText, x + cw - m, ty + hh / 2 + hud.textHeight(.75f) / 2, cw * .6f, .75f, GOLD, 2);
        float top = ty - m * 0.5f;
        lx = x + m; lw = cw * 0.64f - m; rx = x + cw * 0.64f + m * 0.5f; rw = cw * 0.36f - m * 1.5f;
        switch (game) {
            case BJ: drawBj(hud, x, y + m * 0.5f, cw, top - y - m * 0.5f, m, dt); break;
            case SLOT: drawSlots(hud, x, y + m * 0.5f, cw, top - y - m * 0.5f, m, dt); break;
            case ROU: drawRou(hud, x, y + m * 0.5f, cw, top - y - m * 0.5f, m, dt); break;
            case COIN: drawCoin(hud, x, y + m * 0.5f, cw, top - y - m * 0.5f, m, dt); break;
            default: drawLobby(hud, x, y, cw, top - y, m); break;
        }
        if (game != LOBBY) popupBox(hud, m);
    }

    private void drawLobby(Hud hud, float x, float y, float w, float h, float m) {
        String[] names = {"BLACKJACK", "SPIELAUTOMAT", "ROULETTE", "MÜNZWURF"};
        String[] sub = {"GEWINN 3:2", "BIS 50 MAL", "BIS 35:1", "GEWINN 1:1"};
        int[] ids = {B_BJ, B_SLOT, B_ROU, B_COIN};
        float bottomH = counterH(hud, m);
        float gap = m, cwd = (w - 2 * m - 3 * gap) / 4f, chh = h - bottomH - m * 2f;
        for (int i = 0; i < 4; i++) {
            float cx = x + m + i * (cwd + gap), cy = y + bottomH + m * 1.5f;
            hud.box(cx - 3, cy - 3, cwd + 6, chh + 6, 0.9f, 0.75f, 0.25f, 1f);
            hud.box(cx, cy, cwd, chh, 0.5f - i * 0.12f, 0.12f + i * 0.2f, 0.25f + i * 0.15f, 1f);
            float picH = chh * 0.58f, picY = cy + chh - picH - m * 0.5f, pcx = cx + cwd / 2, pcy = picY + picH / 2;
            if (i == 0) {
                float cw2 = Math.min(picH * 0.9f / 1.4f, cwd * 0.44f), chh2 = cw2 * 1.4f; // beide Karten bleiben in der Tafel
                card(hud, 0, pcx - cw2 * 1.05f, pcy - chh2 / 2, cw2, chh2, false);
                card(hud, 12 + 26, pcx + cw2 * 0.05f, pcy - chh2 / 2 - m * 0.3f, cw2, chh2, false);
            } else if (i == 1) {
                float cell = Math.min(cwd * 0.28f, picH * 0.8f), fw = cell * 3 + m * 1.5f;
                hud.box(pcx - fw / 2 - m * 0.4f, pcy - cell * 0.6f - m * 0.4f, fw + m * 0.8f, cell * 1.2f + m * 0.8f, 0.6f, 0.4f, 0.05f, 1f);
                for (int k = 0; k < 3; k++) {
                    float sx = pcx - fw / 2 + k * (cell + m * 0.5f);
                    hud.box(sx, pcy - cell * 0.6f, cell, cell * 1.2f, 0.95f, 0.95f, 0.9f, 1f);
                    symbol(hud, k == 1 ? 2 : (k == 0 ? 0 : 4), sx + cell / 2, pcy, cell * 0.8f);
                }
            } else if (i == 2) {
                wheel(hud, pcx, pcy, Math.min(picH, cwd) * 0.46f, 0f, false, 0f, 0f);
            } else {
                coinShape(hud, pcx, pcy, Math.min(picH, cwd) * 0.42f, 1f, 0);
            }
            float nb = cy + chh * 0.22f;
            fit(hud, names[i], cx + cwd / 2, nb + hud.textHeight(1.1f), cwd - 2 * m, 1.1f, WHITE, 1);
            fit(hud, sub[i], cx + cwd / 2, cy + m * 0.6f + hud.textHeight(0.75f), cwd - m, 0.75f, GOLD, 1);
            region(cx, cy, cwd, chh, ids[i]);
        }
        counter(hud, x + m, y + m * 0.5f, w * 0.4f, bottomH, m);
        float gx = x + w * 0.4f + m * 2f, gw = w - w * 0.4f - m * 3f;
        hud.box(gx, y + m * 0.5f, gw, bottomH, 0.12f, 0.12f, 0.2f, 1f);
        hud.drawText("GEWINN GESAMT", gx + m, y + m * 0.5f + bottomH - m * 0.5f, 0.75f, GRAY, 0);
        fit(hud, fm(1, "CHF ", totalWon, null, 0), gx + gw - m, y + m * 1.1f + hud.textHeight(1.1f), gw - 2 * m, 1.1f, totalWon >= 0 ? GREEN : RED, 2);
    }

    // ---------------- Blackjack ----------------
    private void drawBj(Hud hud, float x, float y, float w, float h, float m, float dt) {
        if (bjState == S_DEALER) {
            dealerT += dt;
            if (dealerT > 0.7f) { dealerT = 0f; if (total(dh, dn) < 17 && dn < 11) dh[dn++] = draw(); else finishBj(); }
        }
        float lh = hud.textHeight(0.8f);
        float tX = lx, tW = lw, tY = y, tH = h, tT = y + h;
        hud.box(tX - 3, tY - 3, tW + 6, tH + 6, 0.35f, 0.22f, 0.08f, 1f);
        hud.box(tX, tY, tW, tH, 0.05f, 0.35f, 0.15f, 1f);
        float cardH = Math.min(tH * 0.3f, tW * 0.19f * 1.4f), cardW = cardH / 1.4f;
        float badge = cardW * 0.95f;
        float dY = tT - m - lh - m * 0.5f - cardH, pY = tY + m + lh + m * 0.5f;
        float midY = (dY + pY + cardH) / 2f;
        if (bjState != S_BET) {
            hud.drawText("DEALER", tX + m, tT - m, 0.8f, GRAY, 0);
            drawHand(hud, dh, dn, tX, dY, tW - badge - m * 2, cardW, cardH, m, !reveal);
            drawHand(hud, ph, pn, tX, pY, tW - badge - m * 2, cardW, cardH, m, false);
            badge(hud, 8, tX + tW - m - badge, dY + (cardH - badge) / 2, badge, reveal ? total(dh, dn) : cardVal(dh[0]), reveal && total(dh, dn) > 21);
            badge(hud, 9, tX + tW - m - badge, pY + (cardH - badge) / 2, badge, total(ph, pn), total(ph, pn) > 21);
            hud.drawText(fm(2, "DU   EINSATZ ", totalBet, null, 0), tX + m, pY - m * 0.5f, 0.8f, GOLD, 0);
            if (bjState == S_DONE && popupT <= 0) fit(hud, result, tX + tW / 2, midY + hud.textHeight(1f) / 2, tW - 2 * m, 1f, WHITE, 1);
        } else {
            fit(hud, "EINSATZ WÄHLEN, DANN KARTEN GEBEN", tX + tW / 2, midY + hud.textHeight(0.9f) / 2 + lh, tW - 2 * m, 0.9f, WHITE, 1);
            fit(hud, fm(3, "CHF ", chipAmt(), null, 0), tX + tW / 2, midY - lh * 0.4f, tW - 2 * m, 1.6f, GOLD, 1);
        }
        popCx = tX + tW / 2; popCy = midY;
        // rechte Spalte
        float gap = m * 0.6f, cy = y + h;
        float hc = counterH(hud, m);
        cy -= hc; counter(hud, rx, cy, rw, hc, m);
        float hb = hud.textHeight(1f) + m * 1.6f;
        cy -= gap + hb;
        boolean betting = bjState == S_BET || bjState == S_DONE;
        betBar(hud, rx, cy, rw, hb, m, betting ? chipAmt() : totalBet, betting);
        float chipH = Math.min(rw / 4f, h * 0.14f);
        cy -= gap + chipH; chipRow(hud, rx, cy, rw, chipH, betting);
        float bh = (cy - gap * 4 - y) / 4f;
        boolean play = bjState == S_PLAY;
        cy -= gap + bh; button(hud, rx, cy, rw, bh, "KARTE NEHMEN", 0.2f, 0.45f, 0.7f, B_HIT, play, 1f);
        cy -= gap + bh; button(hud, rx, cy, rw, bh, "HALTEN", 0.7f, 0.3f, 0.2f, B_STAND, play, 1f);
        cy -= gap + bh; button(hud, rx, cy, rw, bh, "VERDOPPELN", 0.6f, 0.45f, 0.1f, B_DOUBLE, play && pn == 2 && bezahlbar(bet), 1f);
        cy -= gap + bh; button(hud, rx, cy, rw, bh, "KARTEN GEBEN", 0.15f, 0.6f, 0.25f, B_DEAL, betting && bezahlbar(curBet), 1f);
    }

    private void badge(Hud hud, int slot, float x, float y, float s, int val, boolean bust) {
        hud.box(x, y, s, s, bust ? 0.6f : 0.1f, bust ? 0.1f : 0.1f, bust ? 0.1f : 0.15f, 1f);
        float z = sz(hud, s * 0.5f);
        hud.drawText(fm(slot, "", val, null, 0), x + s / 2, y + s / 2 + hud.textHeight(z) / 2, z, WHITE, 1);
    }

    private void drawHand(Hud hud, int[] hand, int n, float x, float yy, float w, float cw, float chh, float m, boolean hideSecond) {
        float step = n <= 1 ? 0 : Math.min(cw + m * 0.5f, (w - 2 * m - cw) / (n - 1));
        float x0 = x + w / 2 - (cw + step * (n - 1)) / 2;
        for (int i = 0; i < n; i++) card(hud, hand[i], x0 + i * step, yy, cw, chh, hideSecond && i == 1);
    }

    private void card(Hud hud, int c, float x, float y, float w, float h, boolean down) {
        hud.box(x, y, w, h, 0.05f, 0.05f, 0.05f, 1f);
        if (down) { hud.box(x + 2, y + 2, w - 4, h - 4, 0.15f, 0.25f, 0.6f, 1f); hud.box(x + w * 0.2f, y + h * 0.2f, w * 0.6f, h * 0.6f, 0.2f, 0.35f, 0.8f, 1f); return; }
        hud.box(x + 2, y + 2, w - 4, h - 4, 0.97f, 0.97f, 0.94f, 1f);
        int suit = c / 13;
        Color col = suit < 2 ? CRED : DARK;
        float rs = sz(hud, h * 0.2f);
        hud.drawText(RANKS[c % 13], x + w * 0.12f, y + h - h * 0.06f, rs, col, 0);
        suit(hud, suit, x + w / 2, y + h * 0.36f, w * 0.6f, col);
    }

    /** Farbsymbole: 0 Herz, 1 Karo, 2 Pik, 3 Kreuz. */
    private void suit(Hud hud, int s, float cx, float cy, float z, Color c) {
        ShapeRenderer sr = hud.shapes;
        sr.begin(ShapeRenderer.ShapeType.Filled);
        sr.setColor(c);
        if (s == 0) { sr.circle(cx - z * 0.25f, cy + z * 0.15f, z * 0.28f, 8); sr.circle(cx + z * 0.25f, cy + z * 0.15f, z * 0.28f, 8); sr.triangle(cx - z * 0.5f, cy + z * 0.05f, cx + z * 0.5f, cy + z * 0.05f, cx, cy - z * 0.5f); }
        else if (s == 1) { sr.triangle(cx - z * 0.4f, cy, cx + z * 0.4f, cy, cx, cy + z * 0.55f); sr.triangle(cx - z * 0.4f, cy, cx + z * 0.4f, cy, cx, cy - z * 0.55f); }
        else if (s == 2) { sr.circle(cx - z * 0.25f, cy - z * 0.1f, z * 0.28f, 8); sr.circle(cx + z * 0.25f, cy - z * 0.1f, z * 0.28f, 8); sr.triangle(cx - z * 0.5f, cy - z * 0.02f, cx + z * 0.5f, cy - z * 0.02f, cx, cy + z * 0.55f); sr.triangle(cx - z * 0.15f, cy - z * 0.5f, cx + z * 0.15f, cy - z * 0.5f, cx, cy - z * 0.1f); }
        else { sr.circle(cx, cy + z * 0.28f, z * 0.26f, 8); sr.circle(cx - z * 0.26f, cy - z * 0.1f, z * 0.26f, 8); sr.circle(cx + z * 0.26f, cy - z * 0.1f, z * 0.26f, 8); sr.triangle(cx - z * 0.15f, cy - z * 0.5f, cx + z * 0.15f, cy - z * 0.5f, cx, cy); }
        sr.end();
    }

    // ---------------- Slots ----------------
    private void drawSlots(Hud hud, float x, float y, float w, float h, float m, float dt) {
        if (slotSpinning) {
            slotT += dt;
            if (slotT > reelStop[2] + 0.2f) {
                slotSpinning = false;
                int pay = slotPay(slotBetAmt);
                if (pay > 0) world.addMoney(pay, null);
                System.out.println("[CASINO] SLOT " + reel[0] + reel[1] + reel[2] + " bet=" + slotBetAmt + " pay=" + pay);
                showResult(pay - slotBetAmt, null);
            }
        }
        float popH = hud.textHeight(1.4f) * 2.6f;
        float fy = y + popH + m, fh = h - popH - m, fx = lx, fw = lw;
        hud.box(fx, fy, fw, fh, 0.55f, 0.38f, 0.05f, 1f);
        hud.box(fx + m * 0.5f, fy + m * 0.5f, fw - m, fh - m, 0.2f, 0.12f, 0.02f, 1f);
        float cell = (fw - m * 2f - m * 3f) / 3f, cellH = fh - m * 3f;
        for (int i = 0; i < 3; i++) {
            float cx = fx + m * 1.5f + i * (cell + m);
            hud.box(cx, fy + m * 1.5f, cell, cellH, 0.95f, 0.95f, 0.9f, 1f);
            int sym = reel[i];
            if (slotSpinning && slotT < reelStop[i]) sym = (int) (slotT * 14f + i * 2) % 5;
            symbol(hud, sym, cx + cell / 2, fy + m * 1.5f + cellH / 2, Math.min(cell, cellH) * 0.85f);
        }
        hud.box(fx + m, fy + fh / 2f - 2, fw - 2 * m, 4, 0.9f, 0.1f, 0.1f, 0.7f);
        popCx = fx + fw / 2; popCy = y + popH / 2f;
        // rechte Spalte
        float gap = m * 0.6f, cy = y + h;
        float hc = counterH(hud, m);
        cy -= hc; counter(hud, rx, cy, rw, hc, m);
        float chipH = Math.min(rw / 4f, h * 0.14f), spinH = h * 0.2f;
        float betH = hud.textHeight(1f) + m * 1.6f;
        float ptTop = cy - gap, ptBot = y + spinH + gap * 3 + chipH + betH;
        hud.box(rx, ptBot, rw, ptTop - ptBot, 0.12f, 0.12f, 0.2f, 1f);
        String[] pn2 = {"3x 7", "3x BAR", "3x STERN", "3x GLOCKE", "3x KIRSCHE", "2x KIRSCHE"};
        String[] pm = {"x50", "x25", "x15", "x10", "x5", "x1"};
        float rowH = (ptTop - ptBot - m * 0.5f) / 7f, ps = Math.min(0.75f, sz(hud, rowH * 0.6f));
        hud.drawText("GEWINNE", rx + rw / 2, ptTop - m * 0.4f, ps, GOLD, 1);
        for (int i = 0; i < 6; i++) {
            float ry = ptTop - m * 0.4f - (i + 1) * rowH - hud.textHeight(ps) * 0.3f;
            hud.drawText(pn2[i], rx + m, ry, ps, WHITE, 0);
            hud.drawText(pm[i], rx + rw - m, ry, ps, GREEN, 2);
        }
        cy = ptBot - gap - betH;
        betBar(hud, rx, cy, rw, betH, m, chipAmt(), !slotSpinning);
        cy -= gap + chipH; chipRow(hud, rx, cy, rw, chipH, !slotSpinning);
        button(hud, rx, y, rw, cy - gap - y, slotSpinning ? "..." : "DREHEN", 0.7f, 0.15f, 0.2f, B_SPIN, !slotSpinning && bezahlbar(curBet), 1.3f);
    }

    /** Münze: sx = Breitenfaktor (-1..1), face 0 Kopf / 1 Zahl. */
    private void coinShape(Hud hud, float cx, float cy, float R, float sx, int face) {
        float a = Math.abs(sx), wd = Math.max(2f, R * 2f * a);
        ShapeRenderer sr = hud.shapes;
        sr.begin(ShapeRenderer.ShapeType.Filled);
        sr.setColor(0.65f, 0.45f, 0.05f, 1f); sr.ellipse(cx - wd / 2 - 3, cy - R - 3, wd + 6, R * 2 + 6, 28);
        sr.setColor(0.98f, 0.8f, 0.2f, 1f); sr.ellipse(cx - wd / 2, cy - R, wd, R * 2, 28);
        sr.setColor(0.85f, 0.62f, 0.1f, 1f); sr.ellipse(cx - wd * 0.4f, cy - R * 0.8f, wd * 0.8f, R * 1.6f, 28);
        if (a > 0.35f && face == 0) {
            sr.setColor(0.98f, 0.8f, 0.2f, 1f); sr.ellipse(cx - wd * 0.22f, cy - R * 0.4f, wd * 0.44f, R * 0.8f, 20);
            sr.setColor(0.65f, 0.45f, 0.05f, 1f);
            sr.ellipse(cx - wd * 0.12f, cy + R * 0.02f, wd * 0.07f, R * 0.12f, 8); sr.ellipse(cx + wd * 0.05f, cy + R * 0.02f, wd * 0.07f, R * 0.12f, 8);
            sr.rect(cx - wd * 0.1f, cy - R * 0.22f, wd * 0.2f, Math.max(2f, R * 0.05f));
        }
        sr.end();
        if (a > 0.35f && face == 1) { float t = sz(hud, R * 0.9f); hud.drawText("1", cx, cy + hud.textHeight(t) / 2, t, COIN_DARK, 1); }
    }

    private void drawCoin(Hud hud, float x, float y, float w, float h, float m, float dt) {
        if (coinSpinning) {
            if (coinFreeze < 0f) coinT += dt; else coinT = coinFreeze;
            if (coinT >= COIN_TIME) finishCoin();
        }
        float popH = hud.textHeight(1.4f) * 2.6f;
        float fy = y + popH + m, fh = h - popH - m;
        hud.box(lx, fy, lw, fh, 0.05f, 0.35f, 0.15f, 1f);
        float R = Math.min(lw * 0.3f, fh * 0.32f), cx = lx + lw / 2f, cy = fy + fh / 2f - R * 0.1f;
        float sx = 1f, hop = 0f; int face = coinResult >= 0 && !coinSpinning ? coinResult : 0;
        if (coinSpinning) {
            float u = Math.min(coinT / COIN_TIME, 1f);
            float phi = u * MathUtils.PI * (6 + coinResult);
            sx = MathUtils.cos(phi); face = sx >= 0 ? 0 : 1;
            hop = MathUtils.sin(u * MathUtils.PI) * R * 0.6f;
        } else if (coinResult >= 0) sx = 1f;
        // Schatten
        disc(hud, cx, cy - R * 1.05f, R * 0.5f, 0.03f, 0.2f, 0.09f);
        coinShape(hud, cx, cy + hop, R, sx, face);
        String lbl = coinSpinning || coinResult < 0 ? "?" : (coinResult == 0 ? "KOPF" : "ZAHL");
        fit(hud, lbl, cx, fy + m + hud.textHeight(1f), lw - 2 * m, 1f, WHITE, 1);
        popCx = lx + lw / 2f; popCy = y + popH / 2f;
        // rechte Spalte
        float gap = m * 0.6f, ry = y + h;
        float hc = counterH(hud, m);
        ry -= hc; counter(hud, rx, ry, rw, hc, m);
        float hb = hud.textHeight(1f) + m * 1.6f;
        ry -= gap + hb; betBar(hud, rx, ry, rw, hb, m, chipAmt(), !coinSpinning);
        float chipH = Math.min(rw / 4f, h * 0.14f);
        ry -= gap + chipH; chipRow(hud, rx, ry, rw, chipH, !coinSpinning);
        float rowH = Math.min(h * 0.12f, hud.textHeight(0.9f) * 2.2f), bw0 = (rw - gap) / 2f;
        ry -= gap + rowH;
        outline(hud, rx, ry, bw0, rowH, coinPick == 0);
        button(hud, rx, ry, bw0, rowH, "KOPF", 0.75f, 0.55f, 0.1f, B_HEADS, !coinSpinning, 0.8f);
        outline(hud, rx + bw0 + gap, ry, bw0, rowH, coinPick == 1);
        button(hud, rx + bw0 + gap, ry, bw0, rowH, "ZAHL", 0.3f, 0.4f, 0.65f, B_TAILS, !coinSpinning, 0.8f);
        button(hud, rx, y, rw, ry - gap - y, coinSpinning ? "..." : "WERFEN", 0.7f, 0.15f, 0.2f, B_FLIP, !coinSpinning && bezahlbar(curBet), 1.3f);
    }

    /** 0 Kirsche, 1 Glocke, 2 Sieben, 3 BAR, 4 Stern. */
    private void symbol(Hud hud, int s, float cx, float cy, float z) {
        ShapeRenderer sr = hud.shapes;
        if (s == 2) { float t = sz(hud, z * 0.9f); hud.drawText("7", cx, cy + hud.textHeight(t) / 2, t, CRED, 1); return; }
        if (s == 3) { hud.box(cx - z * 0.5f, cy - z * 0.2f, z, z * 0.4f, 0.1f, 0.1f, 0.12f, 1f); float t = sz(hud, z * 0.28f); hud.drawText("BAR", cx, cy + hud.textHeight(t) / 2, t, GOLD, 1); return; }
        float lw2 = Math.max(2f, z * 0.04f);
        sr.begin(ShapeRenderer.ShapeType.Filled);
        if (s == 0) {
            sr.setColor(0.2f, 0.6f, 0.2f, 1); sr.rectLine(cx - z * 0.2f, cy - z * 0.1f, cx, cy + z * 0.4f, lw2); sr.rectLine(cx + z * 0.2f, cy - z * 0.1f, cx, cy + z * 0.4f, lw2);
            sr.setColor(CRED); sr.circle(cx - z * 0.2f, cy - z * 0.2f, z * 0.2f, 12); sr.circle(cx + z * 0.2f, cy - z * 0.2f, z * 0.2f, 12);
        } else if (s == 1) {
            sr.setColor(0.95f, 0.75f, 0.1f, 1); sr.circle(cx, cy + z * 0.1f, z * 0.28f, 12);
            sr.triangle(cx - z * 0.28f, cy + z * 0.1f, cx + z * 0.28f, cy + z * 0.1f, cx, cy + z * 0.4f);
            sr.rect(cx - z * 0.38f, cy - z * 0.3f, z * 0.76f, z * 0.2f); sr.setColor(0.6f, 0.4f, 0.05f, 1); sr.circle(cx, cy - z * 0.38f, z * 0.08f, 8);
        } else {
            sr.setColor(0.98f, 0.8f, 0.1f, 1);
            sr.triangle(cx, cy + z * 0.45f, cx - z * 0.3f, cy - z * 0.3f, cx + z * 0.3f, cy - z * 0.3f);
            sr.triangle(cx, cy - z * 0.4f, cx - z * 0.3f, cy + z * 0.15f, cx + z * 0.3f, cy + z * 0.15f);
        }
        sr.end();
    }

    // ---------------- Roulette ----------------
    /** Gezeichnetes Rad. rot in Grad, Ball optional (Winkel in Grad, Radius als Anteil von R). */
    private void wheel(Hud hud, float cx, float cy, float R, float rot, boolean ball, float ballAng, float ballR) {
        ShapeRenderer sr = hud.shapes;
        float seg = 360f / 37f;
        disc(hud, cx, cy, R * 1.04f, 0.35f, 0.22f, 0.08f);
        sr.begin(ShapeRenderer.ShapeType.Filled);
        for (int i = 0; i < 37; i++) {
            int n = WHEEL[i];
            if (n == 0) sr.setColor(0.1f, 0.6f, 0.2f, 1f); else if (REDS[n]) sr.setColor(0.8f, 0.1f, 0.1f, 1f); else sr.setColor(0.08f, 0.08f, 0.1f, 1f);
            sr.arc(cx, cy, R * 0.9f, rot + i * seg, seg + 0.4f, 3);
        }
        sr.setColor(0.2f, 0.45f, 0.25f, 1f); sr.circle(cx, cy, R * 0.62f, 28);
        sr.setColor(0.55f, 0.42f, 0.1f, 1f); sr.circle(cx, cy, R * 0.45f, 24);
        sr.end();
        if (ball) {
            float a = ballAng * MathUtils.degRad;
            disc(hud, cx + MathUtils.cos(a) * ballR * R, cy + MathUtils.sin(a) * ballR * R, Math.max(3f, R * 0.055f), 1f, 1f, 1f);
        }
    }

    private void drawRou(Hud hud, float x, float y, float w, float h, float m, float dt) {
        float u = 1f, rot = rouBase;
        if (rouSpinning) {
            rouT += dt;
            u = Math.min(rouT / 3f, 1f);
            rot = rouBase + 1080f * (1f - (1f - u) * (1f - u));
            if (rouT >= 3f) { rouSpinning = false; rouShown = rouResult; rouBase = (rouBase + 1080f) % 360f; rot = rouBase; finishRoulette(); }
        }
        float popH = hud.textHeight(1.4f) * 2.6f;
        float R = Math.min(lw / 2f, (h - popH - m) / 2f) * 0.95f;
        float wcx = lx + lw / 2f, wcy = y + popH + m + (h - popH - m) / 2f;
        boolean haveBall = rouResult >= 0;
        float f = 1f - u;
        float ballAng = rot + WHEEL_IDX[Math.max(rouResult, 0)] * (360f / 37f) + 4.86f + 1440f * f * f;
        float ballR = 0.76f + 0.15f * Math.min(1f, f * 4f);
        wheel(hud, wcx, wcy, R, rot, haveBall, ballAng, ballR);
        int n = rouShown < 0 ? 0 : rouShown;
        boolean sp = rouSpinning || rouShown < 0;
        disc(hud, wcx, wcy, R * 0.34f, sp ? 0.2f : (n == 0 ? 0.1f : REDS[n] ? 0.75f : 0.08f), sp ? 0.2f : (n == 0 ? 0.6f : REDS[n] ? 0.1f : 0.08f), sp ? 0.25f : (n == 0 ? 0.2f : 0.1f));
        float ts = sz(hud, R * 0.3f);
        hud.drawText(sp ? "?" : fm(6, "", rouShown, null, 0), wcx, wcy + hud.textHeight(ts) / 2, ts, WHITE, 1);
        popCx = lx + lw / 2f; popCy = y + popH / 2f;
        // rechte Spalte
        float gap = m * 0.6f, cy = y + h;
        float hc = counterH(hud, m);
        cy -= hc; counter(hud, rx, cy, rw, hc, m);
        float rowH = Math.min(h * 0.12f, hud.textHeight(0.9f) * 2.2f), chipH = Math.min(rw / 4f, h * 0.12f), betH = hud.textHeight(1f) + m * 1.6f;
        String[] bl = {"ROT", "SCHWARZ", "GERADE", "UNGERADE"};
        float bw0 = (rw - gap) / 2f;
        for (int i = 0; i < 4; i++) {
            if (i % 2 == 0) cy -= gap + rowH;
            float bxx = rx + (i % 2) * (bw0 + gap);
            float cr = i == 0 ? 0.75f : i == 1 ? 0.12f : 0.25f, cg = i == 0 ? 0.12f : i == 1 ? 0.12f : 0.4f, cb = i == 0 ? 0.12f : i == 1 ? 0.14f : 0.6f;
            outline(hud, bxx, cy, bw0, rowH, rouType == i);
            button(hud, bxx, cy, bw0, rowH, bl[i], cr, cg, cb, B_BT0 + i, !rouSpinning, 0.8f);
        }
        cy -= gap + rowH;
        outline(hud, rx, cy, rw, rowH, rouType == 4);
        float sw = rowH * 1.3f;
        button(hud, rx, cy, sw, rowH, "-", 0.3f, 0.3f, 0.4f, B_NMINUS, !rouSpinning, 1.2f);
        button(hud, rx + rw - sw, cy, sw, rowH, "+", 0.3f, 0.3f, 0.4f, B_NPLUS, !rouSpinning, 1.2f);
        hud.box(rx + sw, cy, rw - 2 * sw, rowH, 0.1f, 0.35f, 0.2f, 1f);
        fit(hud, fm(7, "ZAHL ", rouNum, null, 0), rx + rw / 2, cy + rowH / 2 + hud.textHeight(0.8f) / 2, rw - 2 * sw - m, 0.8f, WHITE, 1);
        cy -= gap + betH; betBar(hud, rx, cy, rw, betH, m, chipAmt(), !rouSpinning);
        cy -= gap + chipH; chipRow(hud, rx, cy, rw, chipH, !rouSpinning);
        button(hud, rx, y, rw, cy - gap - y, rouSpinning ? "..." : "DREHEN", 0.7f, 0.15f, 0.2f, B_SPIN, !rouSpinning && bezahlbar(curBet), 1.3f);
    }
}
