package ch.blockcity.activities;

import ch.blockcity.ui.Hud;
import ch.blockcity.weather.WeatherSystem;

/** Handy-App WETTER: Uhrzeit, aktuelles Wetter, Wetter und Tageszeit setzen. */
public class WeatherApp extends PhoneApp {
    private static final String[] NAMES = {"SONNIG", "BEWÖLKT", "NEBEL", "REGEN", "GEWITTER"};

    private static String name(int i) { return i < 3 || !ch.blockcity.world.Winter.an() ? NAMES[i] : i == 3 ? "SCHNEEFALL" : "SCHNEESTURM"; }

    @Override public String title() { return "WETTER"; }

    @Override
    protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        WeatherSystem ws = WeatherSystem.get(world);
        hud.drawText("WETTER", x + m, y + h - m * 0.5f, 1f, GOLD, 0);
        int hr = (int) world.dayTime, mn = (int) ((world.dayTime - hr) * 60f);
        sb.setLength(0); sb.append("UHRZEIT ").append(hr < 10 ? "0" : "").append(hr).append(':').append(mn < 10 ? "0" : "").append(mn);
        float ly = y + h - m * 0.5f - hud.textHeight(1f) * 1.8f;
        hud.drawText(sb.toString(), x + m, ly, 0.9f, WHITE, 0);
        sb.setLength(0); sb.append("JETZT: ").append(ws == null ? "-" : name(ws.state()));
        hud.drawText(sb.toString(), x + m, ly - hud.textHeight(0.9f) * 1.8f, 0.9f, GREEN, 0);
        float top = ly - hud.textHeight(0.9f) * 3.2f;
        float bh = (top - y - m * 1.2f) / 5f - m * 0.45f;
        float cw = (w - 3 * m) / 2f;
        for (int i = 0; i < 5; i++) {
            float cx = x + m + (i % 2) * (cw + m), cy = top - (i / 2 + 1) * (bh + m * 0.4f);
            boolean on = ws != null && ws.state() == i;
            btn(hud, cx, cy, cw, bh, name(i), 0.8f, on ? 0.15f : 0.22f, on ? 0.6f : 0.32f, on ? 0.3f : 0.5f, 10 + i);
        }
        int s = ch.blockcity.ui.Settings.winter;
        btn(hud, x + 2 * m + cw, top - 3 * (bh + m * 0.4f), cw, bh, "SCHNEE: " + (s == 0 ? "IM WINTER" : s == 1 ? "IMMER" : "NIE"), 0.8f, 0.35f, 0.5f, 0.62f, 30);
        float cy2 = top - 3 * (bh + m * 0.4f) - m * 0.6f - bh;
        btn(hud, x + m, cy2, cw, bh, "MORGEN 07:00", 0.8f, 0.5f, 0.4f, 0.15f, 20);
        btn(hud, x + 2 * m + cw, cy2, cw, bh, "MITTAG 12:00", 0.8f, 0.6f, 0.5f, 0.15f, 21);
        float cy3 = cy2 - bh - m * 0.4f;
        btn(hud, x + m, cy3, cw, bh, "ABEND 19:00", 0.8f, 0.5f, 0.3f, 0.3f, 22);
        btn(hud, x + 2 * m + cw, cy3, cw, bh, "NACHT 00:00", 0.8f, 0.15f, 0.2f, 0.4f, 23);
    }

    @Override
    protected void press(int id) {
        WeatherSystem ws = WeatherSystem.get(world);
        String chef = ch.blockcity.netz.Netz.wetterChef();
        if (chef != null) { say("UHR UND WETTER STELLT GERADE " + chef, 2.5f); return; }
        if (id >= 10 && id < 15 && ws != null) { ws.force(id - 10); say("Wetter: " + name(id - 10), 2f); }
        else if (id == 30) { ch.blockcity.ui.Settings.winter = (ch.blockcity.ui.Settings.winter + 1) % 3; ch.blockcity.ui.Settings.save(); }
        else if (id == 20) world.dayTime = 7f;
        else if (id == 21) world.dayTime = 12f;
        else if (id == 22) world.dayTime = 19f;
        else if (id == 23) world.dayTime = 0f;
    }
}
