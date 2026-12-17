package ch.blockcity.activities;

import ch.blockcity.economy.Immobilien;
import ch.blockcity.ui.Hud;

/** Handy-App IMMOBILIEN: Objekte kaufen, Mieteinnahmen einmal pro Spieltag. */
public class ImmobilienApp extends PhoneApp {
    @Override public String title() { return "IMMOBILIEN"; }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Immobilien im = Immobilien.get(world);
        if (im == null) return;
        hud.drawText("IMMOBILIEN", x + m, y + h - m * 0.5f, 0.9f, GOLD, 0);
        sb.setLength(0); sb.append("MIETE PRO TAG: CHF ").append(im.dailyIncome());
        hud.drawText(sb.toString(), x + w - m, y + h - m * 0.5f, 0.7f, GREEN, 2);
        float top = y + h - m * 0.5f - hud.textHeight(0.9f) - m * 0.6f, bottom = y + m * 1.6f;
        float gap = m * 0.3f, rh = (top - bottom - gap * (Immobilien.N - 1)) / Immobilien.N;
        float bw = w * 0.2f;
        for (int i = 0; i < Immobilien.N; i++) {
            float ry = top - (i + 1) * rh - i * gap;
            boolean own = im.owns(i);
            hud.box(x + m, ry, w - 2 * m, rh, own ? 0.15f : 0.18f, own ? 0.35f : 0.22f, own ? 0.25f : 0.3f, 1f);
            float tx = x + m * 1.5f, mw = w - 2 * m - bw - m * 2.5f;
            fit(hud, Immobilien.NAMES[i], tx, ry + rh - rh * 0.14f, mw, 0.75f, WHITE, 0);
            sb.setLength(0); sb.append("CHF ").append(Immobilien.PRICE[i]).append("  ->  CHF ").append(Immobilien.INCOME[i]).append(" PRO TAG");
            fit(hud, sb.toString(), tx, ry + rh * 0.5f, mw, 0.6f, own ? GREEN : GRAY, 0);
            float bx = x + w - m * 1.5f - bw, bh = rh * 0.7f, by = ry + (rh - bh) / 2;
            if (own) hud.box(bx, by, bw, bh, 0.1f, 0.2f, 0.15f, 1f);
            else btn(hud, bx, by, bw, bh, "KAUFEN", 0.7f, world.money >= Immobilien.PRICE[i] ? 0.2f : 0.35f, world.money >= Immobilien.PRICE[i] ? 0.55f : 0.3f, world.money >= Immobilien.PRICE[i] ? 0.3f : 0.3f, i);
            if (own) fit(hud, "BESITZT", bx + bw / 2, by + bh / 2 + hud.textHeight(0.65f) / 2, bw - 8f, 0.65f, GREEN, 1);
        }
    }

    @Override
    protected void press(int id) {
        Immobilien im = Immobilien.get(world);
        if (im == null || id < 0 || id >= Immobilien.N) return;
        if (im.owns(id)) say("Gehört dir schon", 2f);
        else if (im.buy(id)) say("Gekauft! Miete jeden Tag", 2.5f);
        else say("Zu wenig Geld", 2f);
    }
}
