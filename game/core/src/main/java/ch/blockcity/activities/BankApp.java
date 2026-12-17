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
        hud.drawText(sb.toString(), x + m, ly - step * 2, 0.7f, GRAY, 0);
        hud.drawText("ZINS 1% PRO MINUTE AUFS KONTO", x + m, ly - step * 3, 0.55f, GRAY, 0);
        float bh = Math.min(hud.textHeight(1f) * 3f, (ly - step * 3 - y - m * 5f) / 4f);
        float by0 = ly - step * 3 - m * 1.5f;
        String[] t = {"1'000 EINZAHLEN", "10'000 EINZAHLEN", "ALLES EINZAHLEN", "ALLES ABHEBEN"};
        for (int i = 0; i < 4; i++) {
            by0 -= bh + m * 0.5f;
            btn(hud, x + m, by0, w - 2 * m, bh, t[i], 0.8f, i < 3 ? 0.15f : 0.2f, i < 3 ? 0.5f : 0.35f, i < 3 ? 0.3f : 0.6f, D1 + i);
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
                world.money += e.bank; e.bank = 0; say("Alles abgehoben", 2f); break;
        }
    }

    private void dep(EconomySystem e, int a) {
        if (a <= 0 || world.money < a) { say("Zu wenig Bargeld", 2f); return; }
        world.money -= a; e.bank += a; say("Eingezahlt", 2f);
    }
}
