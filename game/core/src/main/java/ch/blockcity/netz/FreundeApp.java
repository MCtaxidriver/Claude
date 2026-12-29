package ch.blockcity.netz;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

/** Handy-App FREUNDE: Stadt öffnen oder beitreten, Sprüche schicken, Fangis und Wettrennen starten. */
public final class FreundeApp extends PhoneApp {
    private static final int OEFFNEN = 1, BEITRETEN = 2, ENDE = 3, NAME = 4, ADRESSE = 7, ROUTE = 8, WECHSELN = 9, FRIEDE = 5, LEIHE = 6, CHAT = 55, SPRUCH0 = 10, SPIEL0 = 20, ZU0 = 30, MIT0 = 60, FOLGE0 = 90;
    private QrCode qr;
    private String qrFuer;

    @Override public String title() { return "FREUNDE"; }
    @Override public boolean gross() { return true; }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        Netz n = Netz.inst;
        Leitung l = Netz.leitung;
        float th = hud.textHeight(1);
        if (l == null || n == null) { fit(hud, "AUF DIESEM GERÄT GIBT ES KEINEN MULTIPLAYER", x + w / 2, y + h / 2, w - 2 * m, 1, WHITE, 1); return; }
        if (ServerApp.allein()) { for (int i = 0; i < 3; i++) fit(hud, ServerApp.ALLEIN[i], x + w / 2, y + h * .72f - i * th * 2.2f, w - 3 * m, i == 0 ? 1.1f : .85f, i == 0 ? GOLD : WHITE, 1); btn(hud, x + w * .22f, y + h * .16f, w * .56f, th * 3.4f, "ZUM MEHRSPIELER WECHSELN", 1, .15f, .42f, .65f, WECHSELN); return; }
        float oben = y + h - m;
        fit(hud, "DU BIST " + n.meinName(), x + m, oben - th * .2f, w * .55f, 1, GOLD, 0);
        btn(hud, x + w - m - w * .3f, oben - th * 1.9f, w * .3f, th * 2.3f, "NAME ÄNDERN", .8f, .25f, .3f, .4f, NAME);
        float inhalt = oben - th * 3;
        if (l.lage() == Leitung.ZU) start(hud, l, x, y, w, inhalt - y, m, th);
        else if (l.lage() == Leitung.SUCHT) {
            fit(hud, l.gastgeber() ? "ICH ÖFFNE DEINE STADT ..." : "ICH SUCHE IM WLAN ...", x + w / 2, y + h * .5f, w - 2 * m, 1.1f, WHITE, 1);
            btn(hud, x + w * .35f, y + h * .15f, w * .3f, th * 3, "ABBRECHEN", .9f, .5f, .25f, .25f, ENDE);
        } else drin(hud, n, l, x, y, w, inhalt - y, m, th);
    }

    private void start(Hud hud, Leitung l, float x, float y, float w, float h, float m, float th) {
        float bh = Math.min(h * .3f, th * 5), by = y + h - bh - m;
        boolean kann = l.kannOeffnen();
        if (kann) btn(hud, x + m, by, w * .5f - m * 1.5f, bh, "STADT ÖFFNEN", 1.2f, .2f, .55f, .3f, OEFFNEN);
        btn(hud, kann ? x + w * .5f + m * .5f : x + w * .2f, by, kann ? w * .5f - m * 1.5f : w * .6f, bh, "BEITRETEN", 1.2f, .2f, .4f, .75f, BEITRETEN);
        btn(hud, x + w / 2 - w * .16f, y + m, w * .32f, th * 2.3f, "SERVER ADRESSE", .8f, .25f, .3f, .4f, ADRESSE);
        String[] text = kann ? new String[]{"ALLE MÜSSEN IM GLEICHEN WLAN SEIN, EIN HOTSPOT GEHT AUCH.", "EINER TIPPT AUF STADT ÖFFNEN, DIE ANDEREN AUF BEITRETEN.", "IPHONE: DEN QR-CODE SCANNEN, DER NACH DEM ÖFFNEN ERSCHEINT.", "JEDER BEHÄLT SEIN GELD UND SEINE SACHEN."}
                : new String[]{"DAS GEHT, WENN DU DAS SPIEL ÜBER DEN QR-CODE EINES FREUNDES GEÖFFNET HAST.", "ER TIPPT AUF SEINEM ANDROID-HANDY AUF STADT ÖFFNEN."};
        float ty = by - th * 1.4f;
        for (String t : text) { fit(hud, t, x + w / 2, ty, w - 2 * m, .8f, WHITE, 1); ty -= th * 1.7f; }
        if (l.fehler() != null) fit(hud, l.fehler(), x + w / 2, ty - th * .3f, w - 2 * m, .9f, RED, 1);
    }

    private void drin(Hud hud, Netz n, Leitung l, float x, float y, float w, float h, float m, float th) {
        float links = w * .36f;
        if (l.gastgeber() && l.adresse() != null) {
            String a = l.adresse();
            if (!a.equals(qrFuer)) { qr = new QrCode(a); qrFuer = a; }
            float g = Math.min(links - m, h - th * 5), qx = x + m + (links - m - g) / 2, qy = y + h - g - th * .3f, f = (float) Math.floor(g / (QrCode.N + 6));
            float rand = (g - f * QrCode.N) / 2;
            box(hud, qx, qy, g, g, 1, 1, 1, 1);
            boolean lief = hud.batch.isDrawing();
            if (!lief) hud.batch.begin();
            hud.batch.setColor(0, 0, 0, 1);
            for (int r = 0; r < QrCode.N; r++) for (int c = 0; c < QrCode.N; c++) if (qr.dunkel(c, r)) hud.batch.draw(hud.pf.weiss(), Math.round(qx + rand) + c * f, Math.round(qy + rand) + (QrCode.N - 1 - r) * f, f, f);
            hud.batch.setColor(1, 1, 1, 1);
            if (!lief) hud.batch.end();
            fit(hud, "IPHONE: MIT DER KAMERA SCANNEN", x + m + (links - m) / 2, qy - th * .5f, links - m, .7f, GOLD, 1);
            fit(hud, a.substring(7), x + m + (links - m) / 2, qy - th * 1.8f, links - m, .85f, WHITE, 1);
        } else fit(hud, "DU BIST BEI " + (n.finde(1) == null ? "DEINEN FREUNDEN" : n.finde(1).name), x + m, y + h - th, links - m, .9f, GREEN, 0);
        btn(hud, x + m, y + m, links - m, th * 2.3f, l.gastgeber() ? "STADT SCHLIESSEN" : "VERLASSEN", .8f, .5f, .22f, .22f, ENDE);

        float rx = x + links + m, rw = w - links - 2 * m, ty = y + h - th * .3f;
        fit(hud, n.leute.size == 0 ? "NOCH NIEMAND DA. DU KANNST DAS HANDY ZUMACHEN UND SPIELEN." : "IN DER STADT:", rx, ty, rw, .85f, GRAY, 0);
        ty -= th * 1.6f;
        // Pro Mitspieler: hin, Route zu ihm und mitmachen, wenn er gerade etwas macht
        int zeigen = Math.min(n.leute.size, 6);
        boolean zwei = zeigen > 3;
        for (int i = 0; i < zeigen; i++) {
            Mitspieler p = n.leute.get(i);
            float sw = zwei ? rw / 2 : rw, zx = rx + (zwei ? (i % 2) * sw : 0), kb = zwei ? sw * .2f : rw * .13f, yy = ty - th * 1.4f;
            btn(hud, zx, yy, kb, th * 1.8f, "HIN", .75f, .2f, .45f, .3f, ZU0 + p.nr);
            btn(hud, zx + kb + m * .3f, yy, kb * 1.25f, th * 1.8f, "ROUTE", .75f, .2f, .35f, .55f, FOLGE0 + p.nr);
            float nx = zx + kb * 2.25f + m * .8f, rest = zx + sw - nx - m * .3f;
            Truppe.Angebot a = n.truppe.von(p.nr);
            if (a != null && !zwei) { btn(hud, zx + sw - rw * .24f, yy, rw * .24f, th * 1.8f, "MITMACHEN", .75f, .75f, .5f, .1f, MIT0 + p.nr); rest -= rw * .26f; }
            fit(hud, p.name + "  " + (p.hier(world) ? Math.round(p.pos.dst(world.player.pos)) + " M" : "WEG") + (p.ping >= 0 ? "  " + p.ping + " MS" : "") + (a != null ? "  " + a.name.toUpperCase(java.util.Locale.ROOT) : ""), nx, ty, rest, .85f, p.farbe, 0);
            if (!zwei || i % 2 == 1) ty -= th * 2.1f;
        }
        float bh = Math.min(th * 2.6f, h * .16f), l2 = m * .6f, by = y + m;
        boolean geht = n.leute.size > 0;
        // Fangis und Wettrennen gelten für alle, die Spiele am Tisch sind für zwei
        String[] was = {n.faenger != 0 ? "STOPPEN" : "FANGIS", "RENNEN", "RÄUBER", "BILLARD", "DARTS", "VERSTECKIS"};
        for (int i = 0; i < was.length; i++) btn(hud, rx + i * (rw + l2) / 6, by, (rw - 5 * l2) / 6, bh, was[i], .75f, geht ? i < 2 ? .75f : .5f : .3f, geht ? i == 0 ? .3f : i == 1 ? .5f : .25f : .3f, geht ? i < 2 ? .15f : .6f : .32f, SPIEL0 + i);
        by += bh + l2;
        boolean teilt = n.truppe.teilen;
        float b4 = (rw - 3 * l2) / 4; btn(hud, rx + b4 + l2, by, b4, bh * .85f, Gemeinsam.frieden() ? "FRIEDEN: EIN" : "FRIEDEN: AUS", .75f, Gemeinsam.frieden() ? .15f : .25f, Gemeinsam.frieden() ? .5f : .3f, .35f, FRIEDE); btn(hud, rx + 2 * (b4 + l2), by, b4, bh * .85f, Gemeinsam.leihen() ? "AUTOS LEIHEN: EIN" : "AUTOS LEIHEN: AUS", .75f, Gemeinsam.leihen() ? .15f : .25f, Gemeinsam.leihen() ? .5f : .3f, .35f, LEIHE); btn(hud, rx + 3 * (b4 + l2), by, b4, bh * .85f, "SCHREIBEN", .8f, .2f, .42f, .65f, CHAT);
        btn(hud, rx, by, b4, bh * .85f, teilt ? "ROUTE TEILEN: EIN" : "ROUTE TEILEN: AUS", .85f, teilt ? .15f : .25f, teilt ? .5f : .3f, teilt ? .3f : .4f, ROUTE);
        by += bh * .85f + l2;
        for (int i = 0; i < Netz.SPRUECHE.length; i++) btn(hud, rx + (i % 3) * (rw + l2) / 3, by + (1 - i / 3) * (bh + l2), (rw - 2 * l2) / 3, bh, Netz.SPRUECHE[i], .85f, .2f, .35f, .55f, SPRUCH0 + i);
    }

    @Override protected void press(int id) {
        Netz n = Netz.inst;
        Leitung l = Netz.leitung;
        if (n == null || l == null) return;
        switch (id) {
            case WECHSELN -> { closePhone.run(); ServerApp.hinueber(); }
            case OEFFNEN -> l.oeffnen();
            case BEITRETEN -> l.beitreten(null);
            case ENDE -> { var ss = ch.blockcity.economy.SaveSystem.get(world); if (ss != null) ss.saveNow(); n.mehr.trennen(); }
            case FRIEDE -> { Gemeinsam.frieden(!Gemeinsam.frieden()); say(Gemeinsam.frieden() ? "FREUNDE KÖNNEN DIR NICHT MEHR WEHTUN" : "FREUNDE KÖNNEN DICH TREFFEN", 2.5f); }
            case LEIHE -> { Gemeinsam.leihen(!Gemeinsam.leihen()); say(Gemeinsam.leihen() ? "FREUNDE DÜRFEN DEINE AUTOS FAHREN" : "NUR DU FÄHRST DEINE AUTOS", 2.5f); }
            case CHAT -> { closePhone.run(); n.mehr.schreiben(); }
            case ROUTE -> n.truppe.teilen(!n.truppe.teilen);
            case ADRESSE -> Gdx.input.getTextInput(new Input.TextInputListener() {
                @Override public void input(String text) {
                    String a = text.trim().replaceFirst("^[a-z]+://", "").replaceFirst("/.*$", "");
                    if (a.isEmpty()) return;
                    Gdx.app.postRunnable(() -> { var p = Netz.prefs(); if (p != null) { p.putString("server", a); p.flush(); } l.beitreten(a); });
                }
                @Override public void canceled() { }
            }, ch.blockcity.ui.Sprache.t("Adresse des Servers"), Netz.prefs() == null ? "" : Netz.prefs().getString("server", ""), ch.blockcity.ui.Sprache.t("zum Beispiel 192.168.1.20:8080"));
            case NAME -> Gdx.input.getTextInput(new Input.TextInputListener() {
                @Override public void input(String text) { Gdx.app.postRunnable(() -> n.nenne(text)); }
                @Override public void canceled() { }
            }, ch.blockcity.ui.Sprache.t("Wie heisst du?"), n.name, ch.blockcity.ui.Sprache.t("Höchstens 12 Zeichen"));
            case SPIEL0, SPIEL0 + 1, SPIEL0 + 2, SPIEL0 + 3, SPIEL0 + 4, SPIEL0 + 5 -> {
                if (n.leute.size == 0) { say("DAFÜR MUSS NOCH JEMAND DA SEIN", 2.5f); return; }
                closePhone.run();
                switch (id - SPIEL0) {
                    case 0 -> { if (n.faenger != 0) n.fangenStoppen(); else n.fangenStarten(); }
                    case 1 -> n.rennenStarten();
                    case 2 -> { Raeuber r = Raeuber.get(world); if (r.laeuft) r.stoppen(); else r.starten(); }
                    case 3 -> n.truppe.einladen("billard");
                    case 5 -> ch.blockcity.spass.Versteckis.get(world).starten();
                    default -> n.truppe.einladen("darts");
                }
            }
            default -> {
                if (id >= FOLGE0) { Mitspieler p = n.finde(id - FOLGE0); if (p != null && p.hier(world) && world.city.fremd == null) { n.truppe.folgen(p); closePhone.run(); } else say("DAS GEHT GERADE NICHT", 2.5f); }
                else if (id >= MIT0) { Truppe.Angebot a = n.truppe.von(id - MIT0); closePhone.run(); if (a != null) n.truppe.mitmachen(a); }
                else if (id >= ZU0) { if (n.hin(id - ZU0)) closePhone.run(); else say("DAS GEHT GERADE NICHT", 2.5f); } else if (id >= SPRUCH0 && id < SPRUCH0 + Netz.SPRUECHE.length) { n.sage(id - SPRUCH0); closePhone.run(); } }
        }
    }
}
