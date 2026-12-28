package ch.blockcity.betrieb;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.economy.MenuUi;
import ch.blockcity.nav.Navigator;
import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;

/** App RESTAURANT: Kasse, Personal, Speisekarte und die Küche. Kochen: Drei Pfannen brutzeln, ich tippe jede an, sobald das Essen golden ist. */
public final class RestaurantApp extends PhoneApp {
    private static final float ZEIT = 60; private static final int[] ROH = {0xf0e4b0, 0xf8f0c0, 0xf4ead0, 0xf8ecb8, 0xc8dca0, 0xfcfaf4}, GOLDEN = {0xe8a828, 0xf4b828, 0xe89c30, 0xf0b030, 0xa8a830, 0xf0c060};
    private long sperre; private boolean kocht, fertig; private float zeit; private int geld, gut, halb, weg, roh, serie; private String kritik = "";
    /** Drei Pfannen: Gericht, Zeit in der Pfanne, wann es golden ist, und kurz das Ergebnis vom letzten Tipp. */
    private final Pfanne[] pfannen = {new Pfanne(), new Pfanne(), new Pfanne()};
    private static final class Pfanne { int gericht; float t, gar, meldT; String meld = ""; Color farbe = GOLD; }
    @Override public String title() { return "RESTAURANT"; }
    @Override public boolean gross() { return true; }
    @Override public void onOpen() { super.onOpen(); kocht = fertig = false; }
    @Override public boolean back() { if (kocht || fertig) { kocht = fertig = false; return true; } return false; }
    private void neu(Pfanne p, float warten) { Restaurant r = Restaurant.get(world); do p.gericht = MathUtils.random(5); while (!r.kann(p.gericht)); p.t = -warten; p.gar = MathUtils.random(2.6f, 4.6f) * (.62f + .38f * zeit / ZEIT); }
    private void los() { kocht = true; fertig = false; zeit = ZEIT; geld = gut = halb = weg = roh = serie = 0; for (int i = 0; i < 3; i++) { neu(pfannen[i], i * .9f); pfannen[i].meldT = 0; } }
    /** So lange bleibt es golden, der Koch hilft. Danach ist es noch kurz dunkel und halb so viel wert, der Service hilft. */
    private float golden() { return 1.35f + .2f * Restaurant.get(world).stab[0]; }
    private float dunkel() { return .9f + .15f * Restaurant.get(world).stab[1]; }
    /** 0 leer, 1 roh, 2 golden, 3 dunkel. */
    private int stand(Pfanne p) { return p.t < 0 ? 0 : p.t < p.gar ? 1 : p.t < p.gar + golden() ? 2 : 3; }
    private static void sag(Pfanne p, String s, Color c) { p.meld = s; p.farbe = c; p.meldT = .8f; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        m = Math.max(m, hud.textHeight(.8f)); x += m * .8f; w -= m * 1.6f; y += m * .6f; h -= m * 1.2f; Restaurant r = Restaurant.get(world); if (kocht) { kueche(hud, r, x, y, w, h, m); return; } float o = y + h;
        if (fertig) { fit(hud, "SCHICHT FERTIG", x + w / 2, o - h * .1f, w, 1.6f, GOLD, 1); fit(hud, (gut + halb) + " TELLER SERVIERT" + (weg > 0 ? ", " + weg + " VERBRANNT" : ", KEINER VERBRANNT"), x + w / 2, o - h * .28f, w, 1, WHITE, 1); fit(hud, "+" + MenuUi.chf(geld), x + w / 2, o - h * .4f, w, 1.6f, GREEN, 1); if (!kritik.isEmpty()) fit(hud, kritik, x + w / 2, o - h * .56f, w, .95f, GOLD, 1); btn(hud, x, y, w * .48f, m * 3.4f, "NOCH EINE SCHICHT", 1, .16f, .54f, .3f, 1); btn(hud, x + w * .52f, y, w * .48f, m * 3.4f, "ZURÜCK", 1, .2f, .28f, .4f, 9); return; }
        if (!r.mein) { fit(hud, "ZUR GOLDENEN RÖSTI", x + w / 2, o - h * .12f, w, 1.4f, GOLD, 1); fit(hud, "WIRTIN RÖSLI VERKAUFT FÜR " + MenuUi.chf(Restaurant.PREIS) + ". GEH ZUR TÜR.", x + w / 2, o - h * .34f, w, .9f, WHITE, 1); btn(hud, x + w * .25f, y + h * .2f, w * .5f, m * 3.4f, "ROUTE", 1, .16f, .5f, .3f, 2); return; }
        float lw = w * .48f, rx = x + lw + m, rw = w - lw - m; fit(hud, "ZUR GOLDENEN RÖSTI", x, o, lw, 1.05f, GOLD, 0); for (int i = 0; i < 5; i++) { float g = m * 1.3f; box(hud, x + i * g * 1.25f, o - m * 3.2f, g, g, i < (int) r.sterne ? .95f : .22f, i < (int) r.sterne ? .75f : .25f, i < (int) r.sterne ? .15f : .32f, 1); } fit(hud, "RUF " + Math.round(r.ruf) + "   UMSATZ " + MenuUi.chf(r.umsatz()) + " PRO MINUTE", x, o - m * 3.9f, lw, .78f, WHITE, 0); fit(hud, r.kaese > 0 ? "HOFKÄSE FÜR " + r.kaese + " RUNDEN: UMSATZ +40 %" : "MIT KÄSE VOM EIGENEN HOF: UMSATZ +40 %", x, o - m * 5.3f, lw, .66f, r.kaese > 0 ? GREEN : GRAY, 0);
        boolean da = world.player.pos.dst2(Restaurant.X, world.player.pos.y, Restaurant.Z) < 40 * 40; btn(hud, x, o - m * 10.6f, lw, m * 4, da ? "KOCHEN, EINE SCHICHT" : "ROUTE ZUM RESTAURANT", 1.15f, .75f, .36f, .12f, da ? 1 : 2); btn(hud, x, o - m * 14.2f, lw, m * 3, "KASSE LEEREN: " + MenuUi.chf(r.kasse), .95f, r.kasse > 0 ? .16f : .2f, r.kasse > 0 ? .54f : .25f, .3f, 3); fit(hud, "JEDE DRITTE SCHICHT KOMMT KRITIKER GASTON SALZ. NÄCHSTE: " + (3 - r.schichten % 3), x, o - m * 15, lw, .62f, GRAY, 0);
        fit(hud, "PERSONAL", rx, o, rw, .85f, GOLD, 0); o -= m * 1.6f; float zh = m * 2.7f; for (int i = 0; i < 3; i++) { float zy = o - (i + 1) * zh; box(hud, rx, zy + zh * .06f, rw, zh * .88f, .13f, .17f, .25f, 1); fit(hud, Restaurant.PERSONAL[i] + "  " + r.stab[i] + " VON 4", rx + m * .5f, zy + zh * .5f + hud.textHeight(.8f) / 2, rw * .55f, .8f, WHITE, 0); if (r.stab[i] < 4) btn(hud, rx + rw * .62f, zy + zh * .14f, rw * .36f, zh * .72f, MenuUi.chf(r.lohn(i)), .8f, .2f, .45f, .3f, 20 + i); }
        o -= 3 * zh + m * .8f; fit(hud, "SPEISEKARTE", rx, o, rw, .85f, GOLD, 0); o -= m * 1.6f; zh = Math.min(m * 2.5f, (o - y) / 6); for (int i = 0; i < 6; i++) { float zy = o - (i + 1) * zh; boolean k = r.kann(i); box(hud, rx, zy + zh * .06f, rw, zh * .88f, k ? .14f : .12f, k ? .24f : .15f, k ? .2f : .2f, 1); fit(hud, Restaurant.GERICHT[i] + "  " + MenuUi.chf(Restaurant.VERKAUF[i]), rx + m * .5f, zy + zh * .5f + hud.textHeight(.75f) / 2, rw * .55f, .75f, k ? WHITE : GRAY, 0); if (!k) btn(hud, rx + rw * .62f, zy + zh * .12f, rw * .36f, zh * .76f, "LERNEN " + MenuUi.chf(Restaurant.LERNEN[i]), .72f, .2f, .35f, .5f, 30 + i); }
    }
    private void kueche(Hud hud, Restaurant r, float x, float y, float w, float h, float m) {
        float dt = Math.min(.1f, Gdx.graphics.getDeltaTime()), o = y + h; zeit -= dt; if (debugReaktion >= 0) for (Pfanne p : pfannen) if (p.t > p.gar + debugReaktion) { tippe(p); break; } for (Pfanne p : pfannen) { p.t += dt; if (p.meldT > 0) p.meldT -= dt; if (p.t > p.gar + golden() + dunkel()) { weg++; serie = 0; sag(p, "VERBRANNT", RED); AudioSystem.play(world, "rascheln", .7f); neu(p, .9f); } }
        if (zeit <= 0) { if (debugReaktion >= 0) System.out.println("[KOCHEN] gut " + gut + " halb " + halb + " weg " + weg + " roh " + roh + " geld " + geld); debugReaktion = -1; kocht = false; fertig = true; sperre = System.currentTimeMillis() + 700; int n = gut + halb; float guete = (gut + .4f * halb) / Math.max(1, n + weg + .5f * roh); kritik = r.schicht(Math.round(100 * guete * Math.min(1, n / 18f)), geld); AudioSystem.play(world, guete > .5f ? "erfolg" : "kasse", .9f); return; }
        float zb = m * .9f; box(hud, x, o - zb, w, zb, .1f, .1f, .13f, 1); box(hud, x, o - zb, w * zeit / ZEIT, zb, zeit < 10 ? .85f : .25f, zeit < 10 ? .3f : .6f, zeit < 10 ? .25f : .85f, 1); o -= zb + m * .6f;
        fit(hud, "TIPP AUF DIE PFANNE, WENN SIE GRÜN WIRD", x, o, w * .56f, .95f, WHITE, 0); fit(hud, (serie > 2 ? serie + " IN SERIE   " : "") + MenuUi.chf(geld), x + w, o, w * .42f, 1.1f, serie > 2 ? GOLD : GREEN, 2); o -= m * 2; float pw = (w - m * 1.2f) / 3, ph = o - y;
        for (int i = 0; i < 3; i++) { Pfanne p = pfannen[i]; int s = stand(p); float px = x + i * (pw + m * .6f), hell = s == 2 ? .85f + .15f * MathUtils.sin(p.t * 14) : 1; box(hud, px, y, pw, ph, s == 2 ? .16f * hell : s == 3 ? .5f : .14f, s == 2 ? .62f * hell : s == 3 ? .26f : .18f, s == 2 ? .3f * hell : s == 3 ? .1f : .26f, 1); region(px, y, pw, ph, 40 + i);
            float g = Math.min(pw * .72f, ph * .6f) / 16, mx = px + pw / 2 - g * 1.2f, my = y + ph * .54f + (s == 2 ? g * .5f * Math.abs(MathUtils.sin(p.t * 9)) : 0); pfanne(hud, p, s, mx, my, g);
            String t = p.meldT > 0 ? p.meld : s == 0 ? "" : s == 1 ? "..." : s == 2 ? "JETZT!" : "SCHNELL!"; fit(hud, t, px + pw / 2, y + ph - m * .5f, pw * .92f, s == 2 && p.meldT <= 0 ? 1.8f : 1.2f, p.meldT > 0 ? p.farbe : WHITE, 1); if (s > 0) fit(hud, Restaurant.GERICHT[p.gericht] + "  " + Restaurant.VERKAUF[p.gericht], px + pw / 2, y + m * 1.6f, pw * .92f, .85f, s == 1 ? GRAY : WHITE, 1); }
    }
    /** Pfanne von oben aus Klötzen: Rand, Boden, Stiel, darin das Essen, das vom Rohen über Golden bis Schwarz die Farbe wechselt. */
    private static void pfanne(Hud hud, Pfanne p, int s, float x, float y, float g) {
        kl(hud, x + g * 9.6f, y, g * 6, g * 1.7f, 0x6a4428); kl(hud, x, y, g * 13, g * 9, 0x33373e); kl(hud, x, y, g * 9, g * 13, 0x33373e); kl(hud, x, y, g * 11.4f, g * 11.4f, 0x33373e); kl(hud, x, y, g * 11, g * 7.6f, 0x1c1f24); kl(hud, x, y, g * 7.6f, g * 11, 0x1c1f24); kl(hud, x, y, g * 9.6f, g * 9.6f, 0x1c1f24); if (s == 0) return;
        float gar = MathUtils.clamp(p.t / p.gar, 0, 1); int f = s == 1 ? misch(ROH[p.gericht], GOLDEN[p.gericht], gar * gar * .55f) : s == 2 ? GOLDEN[p.gericht] : 0x6e3a18, d = misch(f, 0x000000, .16f), l = misch(f, 0xffffff, .3f); kl(hud, x, y, g * 8.4f, g * 5.4f, d); kl(hud, x, y, g * 5.4f, g * 8.4f, d); kl(hud, x, y, g * 7.2f, g * 7.2f, d); kl(hud, x, y + g * .3f, g * 7.4f, g * 4.6f, f); kl(hud, x, y + g * .3f, g * 4.8f, g * 7.2f, f); kl(hud, x, y + g * .3f, g * 6.2f, g * 6.2f, f);
        for (int i = 0; i < 6; i++) { float a = i * 1.05f + p.gericht, r = g * (1.2f + i % 3 * .7f); kl(hud, x + MathUtils.cos(a) * r, y + g * .3f + MathUtils.sin(a) * r, g * .9f, g * .6f, i % 2 == 0 ? l : d); }
        for (int i = 0; i < 5; i++) { float q = (p.t * (s == 1 ? 1.3f : 1.8f) + i * .2f) % 1, a = i * 1.3f + (int) (p.t * 1.5f); if (s == 3) kl(hud, x + (i - 2) * g * 1.5f, y + g * (4 + q * 5), g * (1 + q), g * (1 + q), 0x5a5450); else kl(hud, x + MathUtils.cos(a) * g * (3.6f + q), y + MathUtils.sin(a) * g * (3.6f + q), g * .6f * (1 - q), g * .6f * (1 - q), 0xfff4c8); }
        if (s == 2) for (int i = 0; i < 4; i++) { float a = p.t * 2 + i * MathUtils.HALF_PI, gx = x + MathUtils.cos(a) * g * 7.6f, gy = y + MathUtils.sin(a) * g * 7.6f; kl(hud, gx, gy, g * 1.5f, g * .4f, 0xffffff); kl(hud, gx, gy, g * .4f, g * 1.5f, 0xffffff); }
    }
    private static void kl(Hud hud, float x, float y, float b, float h, int f) { box(hud, x - b / 2, y - h / 2, b, h, (f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, 1); }
    private static int misch(int a, int b, float t) { int r = 0; for (int s = 0; s <= 16; s += 8) r |= Math.round(MathUtils.lerp(a >> s & 255, b >> s & 255, t)) << s; return r; }
    private void tippe(Pfanne p) {
        int s = stand(p), v = Restaurant.VERKAUF[p.gericht]; if (s == 0) return;
        if (s == 1) { if (p.t < .35f) return; roh++; serie = 0; p.t = Math.max(0, p.t - p.gar * .3f); sag(p, "NOCH ROH", RED); AudioSystem.play(world, "klack", .7f); return; }
        if (s == 2) { gut++; serie++; int g = Math.round(v * (1 + Math.min(serie, 20) * .025f)); geld += g; sag(p, "+" + g, GREEN); AudioSystem.play(world, "kasse", .8f); } else { halb++; serie = 0; geld += v / 2; sag(p, "DUNKEL +" + v / 2, GOLD); AudioSystem.play(world, "geld", .7f); } neu(p, .5f);
    }
    @Override protected void press(int id) {
        Restaurant r = Restaurant.get(world); if (kocht) { if (id >= 40 && id < 43) tippe(pfannen[id - 40]); return; }
        if (id >= 40 || fertig && System.currentTimeMillis() < sperre) return; // der letzte Tipp auf eine Pfanne soll keinen Knopf treffen
        switch (id) { case 1 -> { if (world.player.pos.dst2(Restaurant.X, world.player.pos.y, Restaurant.Z) > 40 * 40) say("DIE KÜCHE IST IM RESTAURANT", 2); else los(); } case 2 -> { var t = r.tuer(); Navigator.get(world).setWaypoint(t.x, t.z, "Goldene Rösti"); closePhone.run(); } case 3 -> r.abholen(); case 9 -> fertig = false; default -> { if (id >= 30) { int g = id - 30; if (world.spendMoney(Restaurant.LERNEN[g], "Rezept")) { r.gerichte |= 1 << g; r.merke(); } else say("ZU WENIG GELD", 2); } else if (id >= 20) { int i = id - 20; if (world.spendMoney(r.lohn(i), "Personal")) { r.stab[i]++; r.merke(); } else say("ZU WENIG GELD", 2); } } }
    }
    /** Nur für Tests: spielt selber, mit so vielen Sekunden Reaktion. */
    public void debugKochen(float reaktion) { los(); debugReaktion = reaktion; }
    private float debugReaktion = -1;
}
