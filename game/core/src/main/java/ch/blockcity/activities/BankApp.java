package ch.blockcity.activities;

import ch.blockcity.economy.EconomySystem;
import ch.blockcity.ui.Hud;

/** Handy-App BANK: Kontostand, Einnahmen, Ein- und Auszahlen. */
public class BankApp extends PhoneApp {
    private static final int D1 = 1, D2 = 2, DALL = 3, WALL = 4;

    @Override public String title() { return "BANK"; }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        EconomySystem e = EconomySystem.get(world);
        hud.drawText("BANK", x + m, y + h - m * 0.5f, 1f, GOLD, 0);
        float ly = y + h - m * 0.5f - hud.textHeight(1f) * 1.8f, step = hud.textHeight(0.85f) * 1.9f;
        sb.setLength(0); sb.append("BARGELD: CHF ").append(world.money);
        hud.drawText(sb.toString(), x + m, ly, 0.85f, WHITE, 0);
        sb.setLength(0); sb.append("KONTO: CHF ").append(e == null ? 0 : e.bank);
        hud.drawText(sb.toString(), x + m, ly - step, 0.85f, GREEN, 0);
        sb.setLength(0); sb.append("EINNAHMEN: CHF ").append(e == null ? 0 : e.incomePerMinute()).append(" PRO MIN");
        hud.drawText(sb.toString(), x + m, ly - step * 2, 0.8f, GRAY, 0);
        hud.drawText("ZINS 1% PRO MINUTE AUFS KONTO", x + m, ly - step * 3, 0.8f, GRAY, 0);
        float bh = (ly - step * 3.6f - y - m * 3f) / 2f;
        float bw = (w - 2.6f * m) / 2f, oben = ly - step * 3.6f - m * 0.5f;
        String[] t = {"1'000 EINZAHLEN", "10'000 EINZAHLEN", "ALLES EINZAHLEN", "ALLES ABHEBEN"};
        for (int i = 0; i < 4; i++) {
            btn(hud, x + m + (i & 1) * (bw + m * 0.6f), oben - bh - (i / 2) * (bh + m * 0.6f), bw, bh, t[i], 1f, i < 3 ? 0.15f : 0.2f, i < 3 ? 0.5f : 0.35f, i < 3 ? 0.3f : 0.6f, D1 + i);
        }
    }

    @Override
    protected void press(int id) {
        EconomySystem e = EconomySystem.get(world);
        if (e == null) return;
        switch (id) {
            case D1: dep(e, 1000); break;
            case D2: dep(e, 10000); break;
            case DALL: dep(e, world.money); break;
            default:
                if (e.bank <= 0) { say("Das Konto ist leer", 2f); break; }
                int g = (int) Math.min(e.bank, (long) ch.blockcity.GameWorld.MAX_GELD - world.money); world.money += g; e.bank -= g; say("Alles abgehoben", 2f); break;
        }
    }

    private void dep(EconomySystem e, int a) {
        if (a <= 0 || world.money < a) { say("Zu wenig Bargeld", 2f); return; }
        a = (int) Math.min(a, (long) ch.blockcity.GameWorld.MAX_GELD - e.bank);
        world.money -= a; e.bank += a; say("Eingezahlt", 2f);
    }
}
