package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;

/** Casino-App im Handy: Blackjack, Spielautomat, Roulette. Eigener Zustand, Zeichnen und Touch. */
public class Casino extends PhoneApp {
    private static final int LOBBY = 0, BJ = 1, SLOT = 2, ROU = 3;
    // Blackjack-Zustände
    private static final int S_BET = 0, S_PLAY = 1, S_DEALER = 2, S_DONE = 3;
    private static final int B_BJ = 1, B_SLOT = 2, B_ROU = 3, B_CHIP0 = 10, B_DEAL = 20, B_HIT = 21, B_STAND = 22, B_DOUBLE = 23, B_AGAIN = 24,
            B_SPIN = 30, B_BT0 = 40, B_LOBBY = 60, B_NMINUS = 50, B_NPLUS = 51;
    private static final int[] CHIPS = {10, 50, 100, 500, -1};
    private static final String[] RANKS = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "B", "D", "K"};
    private static final Color DARK = new Color(0.1f, 0.1f, 0.12f, 1),
            CRED = new Color(0.85f, 0.1f, 0.1f, 1);

    public static int totalWon; // Gesamtgewinn (netto) seit Spielstart

    private int game = LOBBY;
    private String popup = ""; private float popupT; private boolean popupWin;
    private int chipSel = 1;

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
    @Override public void onOpen() { game = LOBBY; popupT = 0; msgTime = 0; }

    private boolean busy() { return bjState == S_PLAY && game == BJ || bjState == S_DEALER && game == BJ || slotSpinning && game == SLOT || rouSpinning && game == ROU; }

    private int chipAmt() { int c = CHIPS[chipSel]; return c < 0 ? world.money : Math.min(c, world.money); }

    @Override
    protected void press(int id) {
        if (id == B_LOBBY) { if (!busy()) game = LOBBY; return; }
        if (id == B_BJ) { game = BJ; bjState = S_BET; popupT = 0; }
        else if (id == B_SLOT) { game = SLOT; popupT = 0; }
        else if (id == B_ROU) { game = ROU; popupT = 0; }
        else if (id >= B_CHIP0 && id < B_CHIP0 + 5) chipSel = id - B_CHIP0;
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
        totalWon += net;
        popupT = 3f; popupWin = net > 0;
        sb.setLength(0);
        if (txt != null) sb.append(txt);
        else if (net > 0) { sb.append("+CHF "); money(sb, net); }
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
        if (amt <= 0 || !world.spendMoney(amt, null)) { showResult(0, "KEIN GELD"); popupWin = false; return; }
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
        if (bjState != S_PLAY || pn != 2 || !world.spendMoney(bet, null)) return;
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
        if (amt <= 0 || !world.spendMoney(amt, null)) { showResult(0, "KEIN GELD"); popupWin = false; return; }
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
        if (amt <= 0 || !world.spendMoney(amt, null)) { showResult(0, "KEIN GELD"); popupWin = false; return; }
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

    // ---------------- Debug ----------------
    public void debugSetup(GameWorld w, int a) {
        world = w;
        w.money = Math.max(w.money, 5000);
        if (a == 1) {
            game = BJ; shuffle(); pn = 0; dn = 0; bet = 100; totalBet = 100; reveal = false; bjState = S_PLAY;
            ph[pn++] = 12; dh[dn++] = 26 + 5; ph[pn++] = 13 + 9; dh[dn++] = 39 + 3; ph[pn++] = 39 + 4;
        } else if (a == 2) { game = SLOT; chipSel = 2; spinSlots(); slotT = 1.2f; }
        else { game = ROU; chipSel = 2; rouType = 4; rouNum = 17; spinRoulette(); rouT = 1.5f; }
    }

    /** Test der Blackjack-Logik: spielt n Haende mit Dealer-Regel und Basisstrategie 17+. */
    public void debugHands(GameWorld w, int n) {
        world = w; game = BJ; chipSel = 0;
        for (int i = 0; i < n; i++) {
            dealBj();
            int guard = 0;
            while (bjState == S_PLAY && guard++ < 20) { if (total(ph, pn) < 17) hit(); else stand(); }
            while (bjState == S_DEALER && guard++ < 40) { if (total(dh, dn) < 17) dh[dn++] = draw(); else finishBj(); }
        }
        game = LOBBY;
    }

    // ---------------- Zeichnen ----------------
    private void button(Hud hud, float x, float y, float w, float h, String label, float r, float g, float b, int id, boolean on, float sz) {
        hud.box(x, y, w, h, on ? r : r * 0.4f, on ? g : g * 0.4f, on ? b : b * 0.4f, 1f);
        hud.drawText(label, x + w / 2, y + h / 2 + hud.textHeight(sz) / 2, sz, on ? WHITE : GRAY, 1);
        if (on) region(x, y, w, h, id);
    }

    private static void money(StringBuilder s, int v) {
        int start = s.length();
        s.append(v);
        for (int i = s.length() - 3; i > start; i -= 3) s.insert(i, '\'');
    }

    @Override
    protected void draw(Hud hud, float x, float y, float cw, float h, float m) {
        GameWorld w = world;
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.05f);
        if (popupT > 0) popupT -= dt;
        if (game == LOBBY) hud.drawText("CASINO", x + m, y + h - m * 0.3f, 0.9f, GOLD, 0);
        else if (!busy()) button(hud, x + m, y + h - hud.textHeight(0.8f) - m * 0.9f, hud.textWidth("LOBBY", 0.7f) + m * 2f, hud.textHeight(0.8f) + m * 0.8f, "LOBBY", 0.3f, 0.3f, 0.45f, B_LOBBY, true, 0.7f);
        sb.setLength(0); sb.append("CHF "); money(sb, w.money);
        hud.drawText(sb.toString(), x + cw - m, y + h - m * 0.3f, 0.9f, GREEN, 2);
        float top = y + h - hud.textHeight(0.9f) - m * 1.2f;
        switch (game) {
            case BJ: drawBj(hud, x, y, cw, top - y, m, dt); break;
            case SLOT: drawSlots(hud, x, y, cw, top - y, m, dt); break;
            case ROU: drawRou(hud, x, y, cw, top - y, m, dt); break;
            default: drawLobby(hud, x, y, cw, top - y, m); break;
        }
        if (popupT > 0 && game != LOBBY) {
            float a = Math.min(1f, popupT * 2f);
            float pw = Math.min(cw * 0.3f, hud.textHeight(1.4f) * 12f), phh = hud.textHeight(1.4f) * 2.2f, py = top - phh - m;
            float pxx = x + cw - 2 * m - pw;
            hud.box(pxx, py, pw, phh, 0f, 0f, 0f, 0.85f * a);
            fit(hud, popup, pxx + pw / 2, py + phh / 2 + hud.textHeight(1.4f) / 2, pw - 2 * m, 1.4f, popupWin ? GREEN : RED, 1);
        }
    }

    private void drawLobby(Hud hud, float x, float y, float w, float h, float m) {
        String[] names = {"BLACKJACK", "SPIELAUTOMAT", "ROULETTE"};
        String[] sub = {"21 SCHLAGEN, 3:2", "3 WALZEN, BIS x50", "ROT/SCHWARZ, 35:1"};
        int[] ids = {B_BJ, B_SLOT, B_ROU};
        float bh0 = Math.min((h - m * 5) / 3.4f, hud.textHeight(1f) * 5f);
        for (int i = 0; i < 3; i++) {
            float by0 = y + h - m - (i + 1) * (bh0 + m);
            hud.box(x + m, by0, w - 2 * m, bh0, 0.5f - i * 0.12f, 0.12f + i * 0.2f, 0.25f + i * 0.15f, 1f);
            hud.drawText(names[i], x + w / 2, by0 + bh0 * 0.62f + hud.textHeight(1.2f) / 2, 1.2f, WHITE, 1);
            hud.drawText(sub[i], x + w / 2, by0 + bh0 * 0.22f + hud.textHeight(0.65f) / 2, 0.65f, GOLD, 1);
            region(x + m, by0, w - 2 * m, bh0, ids[i]);
        }
        sb.setLength(0); sb.append("GEWINN GESAMT: ");
        if (totalWon < 0) sb.append('-');
        sb.append("CHF "); money(sb, Math.abs(totalWon));
        hud.drawText(sb.toString(), x + w / 2, y + m * 0.5f + hud.textHeight(0.7f), 0.7f, totalWon >= 0 ? GREEN : RED, 1);
    }

    private void chipRow(Hud hud, float x, float y, float w, float h, float m) {
        float cw = (w - 2 * m - 4 * m * 0.4f) / 5f;
        String[] lb = {"10", "50", "100", "500", "ALLES"};
        for (int i = 0; i < 5; i++) {
            boolean sel = i == chipSel;
            button(hud, x + m + i * (cw + m * 0.4f), y, cw, h, lb[i], sel ? 0.8f : 0.25f, sel ? 0.6f : 0.3f, sel ? 0.1f : 0.4f, B_CHIP0 + i, true, 0.7f);
        }
    }

    private void drawBj(Hud hud, float x, float y, float w, float h, float m, float dt) {
        h -= hud.textHeight(0.8f) * 0.5f;
        float cardH = h * 0.18f, cardW = cardH / 1.4f, lh = hud.textHeight(0.7f);
        if (bjState == S_DEALER) {
            dealerT += dt;
            if (dealerT > 0.7f) { dealerT = 0f; if (total(dh, dn) < 17 && dn < 11) dh[dn++] = draw(); else finishBj(); }
        }
        float btnH = h * 0.1f;
        float tableY = y + btnH * 2 + m * 3.5f, tT = y + h;
        hud.box(x + m * 0.5f, tableY, w - m, tT - tableY, 0.05f, 0.35f, 0.15f, 1f);
        float dY = tT - m * 1.2f - lh - m * 0.5f - cardH, pY = tableY + m;
        if (bjState != S_BET) {
            sb.setLength(0);
            sb.append("DEALER ");
            if (reveal) sb.append(total(dh, dn)); else sb.append(cardVal(dh[0]));
            hud.drawText(sb.toString(), x + m * 1.5f, tT - m * 1.2f, 0.7f, GRAY, 0);
            drawHand(hud, dh, dn, x, dY, w, cardW, cardH, m, !reveal);
            drawHand(hud, ph, pn, x, pY, w, cardW, cardH, m, false);
            sb.setLength(0); sb.append("DU ").append(total(ph, pn)).append("   EINSATZ ").append(totalBet);
            hud.drawText(sb.toString(), x + m * 1.5f, pY + cardH + m * 0.5f + lh, 0.7f, GOLD, 0);
            if (bjState == S_DONE) hud.drawText(result, x + w - m * 1.5f, tT - m * 1.2f - (popupT > 0 ? hud.textHeight(1.4f) * 2.4f : 0f), 0.8f, WHITE, 2);
        } else {
            hud.drawText("EINSATZ WÄHLEN, DANN GEBEN", x + w / 2, y + h * 0.7f, 0.8f, WHITE, 1);
            sb.setLength(0); sb.append("CHF "); money(sb, chipAmt());
            hud.drawText(sb.toString(), x + w / 2, y + h * 0.55f, 1.3f, GOLD, 1);
        }
        // Knöpfe
        float by1 = y + btnH + m * 2f;
        if (bjState == S_BET) {
            chipRow(hud, x, by1, w, btnH, m);
            button(hud, x + m, y + m, w - 2 * m, btnH, "KARTEN GEBEN", 0.15f, 0.6f, 0.25f, B_DEAL, world.money > 0, 0.9f);
        } else if (bjState == S_PLAY) {
            float bw0 = (w - 2 * m - m * 0.5f) / 2f;
            button(hud, x + m, by1, bw0, btnH, "KARTE", 0.2f, 0.45f, 0.7f, B_HIT, true, 0.9f);
            button(hud, x + m + bw0 + m * 0.5f, by1, bw0, btnH, "HALTEN", 0.7f, 0.3f, 0.2f, B_STAND, true, 0.9f);
            button(hud, x + m, y + m, w - 2 * m, btnH, "VERDOPPELN", 0.6f, 0.45f, 0.1f, B_DOUBLE, pn == 2 && world.money >= bet, 0.9f);
        } else if (bjState == S_DONE) {
            chipRow(hud, x, by1, w, btnH, m);
            button(hud, x + m, y + m, w - 2 * m, btnH, "KARTEN GEBEN", 0.15f, 0.6f, 0.25f, B_DEAL, world.money > 0, 0.9f);
        }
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
        hud.drawText(RANKS[c % 13], x + w * 0.12f, y + h - h * 0.07f, 0.8f, col, 0);
        suit(hud, suit, x + w / 2, y + h * 0.35f, w * 0.55f, col);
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
        float cell = Math.min((w - 2 * m - 2 * m) / 3f, h * 0.3f);
        float rx = x + w / 2 - (cell * 3 + m * 2) / 2, ry = y + h - m - cell * 1.1f;
        hud.box(rx - m, ry - m, cell * 3 + m * 4, cell * 1.1f + m * 2, 0.5f, 0.35f, 0.05f, 1f);
        for (int i = 0; i < 3; i++) {
            float cx = rx + i * (cell + m);
            hud.box(cx, ry, cell, cell * 1.1f, 0.95f, 0.95f, 0.9f, 1f);
            int sym = reel[i];
            if (slotSpinning && slotT < reelStop[i]) sym = (int) (slotT * 14f + i * 2) % 5;
            symbol(hud, sym, cx + cell / 2, ry + cell * 0.55f, cell * 0.8f);
        }
        // Gewinntabelle
        float ty = ry - m * 2f - hud.textHeight(0.65f);
        hud.drawText("GEWINNE (x EINSATZ)", x + w / 2, ty + hud.textHeight(0.65f), 0.65f, GOLD, 1);
        String[] pt = {"3x 7:  50", "3x BAR:  25", "3x STERN:  15", "3x GLOCKE:  10", "3x KIRSCHE:  5", "2x KIRSCHE:  1"};
        float step = hud.textHeight(0.6f) * 1.5f;
        for (int i = 0; i < 6; i++) hud.drawText(pt[i], x + w * (i % 2 == 0 ? 0.08f : 0.55f), ty - (i / 2) * step - hud.textHeight(0.6f) * 0.9f, 0.6f, WHITE, 0);
        float btnH = h * 0.1f;
        chipRow(hud, x, y + btnH + m * 2f, w, btnH, m);
        button(hud, x + m, y + m, w - 2 * m, btnH, slotSpinning ? "..." : "DREHEN", 0.7f, 0.15f, 0.2f, B_SPIN, !slotSpinning && world.money > 0, 1f);
    }

    /** 0 Kirsche, 1 Glocke, 2 Sieben, 3 BAR, 4 Stern. */
    private void symbol(Hud hud, int s, float cx, float cy, float z) {
        ShapeRenderer sr = hud.shapes;
        if (s == 2) { hud.drawText("7", cx, cy + hud.textHeight(3.2f) / 2, 3.2f, CRED, 1); return; }
        if (s == 3) { hud.box(cx - z * 0.5f, cy - z * 0.2f, z, z * 0.4f, 0.1f, 0.1f, 0.12f, 1f); hud.drawText("BAR", cx, cy + hud.textHeight(1f) / 2, 1f, GOLD, 1); return; }
        sr.begin(ShapeRenderer.ShapeType.Filled);
        if (s == 0) {
            sr.setColor(0.2f, 0.6f, 0.2f, 1); sr.rectLine(cx - z * 0.2f, cy - z * 0.1f, cx, cy + z * 0.4f, 3); sr.rectLine(cx + z * 0.2f, cy - z * 0.1f, cx, cy + z * 0.4f, 3);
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

    private void drawRou(Hud hud, float x, float y, float w, float h, float m, float dt) {
        if (rouSpinning) {
            rouT += dt;
            float tt = Math.min(rouT, 3f);
            rouShown = ((int) (tt * (16f - tt * 4f)) * 7 + 3) % 37;
            if (rouT >= 3f) { rouSpinning = false; rouShown = rouResult; finishRoulette(); }
        }
        float nh = h * 0.17f, nw = nh * 1.3f;
        int n = rouShown < 0 ? 0 : rouShown;
        float r = n == 0 ? 0.1f : REDS[n] ? 0.75f : 0.08f, g = n == 0 ? 0.6f : REDS[n] ? 0.1f : 0.08f, b = n == 0 ? 0.2f : REDS[n] ? 0.1f : 0.1f;
        float ny = y + h - m - nh;
        hud.box(x + w / 2 - nw / 2 - m * 0.5f, ny - m * 0.5f, nw + m, nh + m, 0.6f, 0.5f, 0.1f, 1f);
        hud.box(x + w / 2 - nw / 2, ny, nw, nh, r, g, b, 1f);
        sb.setLength(0); sb.append(rouShown < 0 ? "?" : String.valueOf(rouShown));
        hud.drawText(sb.toString(), x + w / 2, ny + nh / 2 + hud.textHeight(2.2f) / 2, 2.2f, WHITE, 1);
        // Wettarten
        float btnH = h * 0.1f, bb = h * 0.085f;
        float yy = ny - m * 1.2f - bb;
        String[] bl = {"ROT", "SCHWARZ", "GERADE", "UNGERADE"};
        float bw0 = (w - 2 * m - m * 0.5f) / 2f;
        for (int i = 0; i < 4; i++) {
            float bxx = x + m + (i % 2) * (bw0 + m * 0.5f), byy = yy - (i / 2) * (bb + m * 0.4f);
            boolean sel = rouType == i;
            float cr = i == 0 ? 0.75f : i == 1 ? 0.12f : 0.25f, cg = i == 0 ? 0.12f : i == 1 ? 0.12f : 0.4f, cb = i == 0 ? 0.12f : i == 1 ? 0.14f : 0.6f;
            hud.box(bxx - 3, byy - 3, bw0 + 6, bb + 6, sel ? 1f : 0.05f, sel ? 0.85f : 0.05f, sel ? 0.2f : 0.05f, 1f);
            button(hud, bxx, byy, bw0, bb, bl[i], cr, cg, cb, B_BT0 + i, !rouSpinning, 0.8f);
        }
        float zy = yy - 2 * (bb + m * 0.4f) - m * 0.2f; btnH = bb;
        boolean zs = rouType == 4;
        hud.box(x + m - 3, zy - 3, w - 2 * m + 6, btnH + 6, zs ? 1f : 0.05f, zs ? 0.85f : 0.05f, zs ? 0.2f : 0.05f, 1f);
        float sw = btnH * 1.3f;
        button(hud, x + m, zy, sw, btnH, "-", 0.3f, 0.3f, 0.4f, B_NMINUS, !rouSpinning, 1f);
        button(hud, x + w - m - sw, zy, sw, btnH, "+", 0.3f, 0.3f, 0.4f, B_NPLUS, !rouSpinning, 1f);
        hud.box(x + m + sw, zy, w - 2 * m - 2 * sw, btnH, 0.1f, 0.35f, 0.2f, 1f);
        sb.setLength(0); sb.append("ZAHL ").append(rouNum).append("  35:1");
        hud.drawText(sb.toString(), x + w / 2, zy + btnH / 2 + hud.textHeight(0.8f) / 2, 0.8f, WHITE, 1);
        chipRow(hud, x, y + btnH + m * 2f, w, btnH, m);
        button(hud, x + m, y + m, w - 2 * m, btnH, rouSpinning ? "..." : "DREHEN", 0.7f, 0.15f, 0.2f, B_SPIN, !rouSpinning && world.money > 0, 1f);
    }
}
