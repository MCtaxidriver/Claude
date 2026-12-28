package ch.blockcity.anlass;

import ch.blockcity.activities.PhoneApp;
import ch.blockcity.activities.PhoneHud;
import ch.blockcity.betrieb.Bauernhof;
import ch.blockcity.betrieb.Restaurant;
import ch.blockcity.fussball.Stadion;
import ch.blockcity.nav.Navigator;
import ch.blockcity.netz.Netz;
import ch.blockcity.ui.Hud;
import ch.blockcity.verkehr.Traeger;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector3;

/** App ANLÄSSE: oben Fasnacht und Katastrophen mit Start, Weg und Automatik, unten die Orte, an denen immer etwas läuft. */
public final class AnlaesseApp extends PhoneApp {
    @Override public String title() { return "ANLÄSSE"; }
    @Override public boolean gross() { return true; }
    private static String uhr(int s) { return s >= 60 ? s / 60 + " MIN" : s + " S"; }
    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        m = Math.max(m, hud.textHeight(.8f)); x += m * .8f; w -= m * 1.6f; y += m * .6f; h -= m * 1.2f; Fasnacht f = Fasnacht.get(world); Katastrophe k = Katastrophe.get(world); float o = y + h, kh = h * .52f, kw = (w - m) / 2;
        boolean an = f.aktiv(); box(hud, x, o - kh, kw, kh, .24f, .12f, .26f, 1); fit(hud, "FASNACHT", x + m * .7f, o - m * .6f, kw * .6f, 1.2f, new Color(1, .6f, .85f, 1), 0); fit(hud, an ? "LÄUFT NOCH " + uhr(f.rest()) : f.auto ? "BEGINNT IN " + uhr(f.bisStart()) : "PAUSE", x + kw - m * .7f, o - m * .8f, kw * .42f, .8f, an ? GREEN : GRAY, 2); String[] t = {"GUGGENMUSIK ZIEHT DURCH BLOCK CITY", "MITSPIELEN IM TAKT GIBT GELD", "MIT MASKE ERKENNT DICH DIE POLIZEI NICHT"}; for (int i = 0; i < 3; i++) fit(hud, t[i], x + m * .7f, o - m * (2.7f + i * 1.4f), kw - m * 1.4f, .74f, WHITE, 0); float bh = m * 2.7f; btn(hud, x + m * .6f, o - kh + m * 4, kw - m * 1.2f, bh, an ? "HIN ZUR MUSIK" : "JETZT ERÖFFNEN", 1, .6f, .24f, .5f, an ? 1 : 2); btn(hud, x + m * .6f, o - kh + m * .6f, kw - m * 1.2f, bh, f.auto ? "KOMMT VON SELBER: JA" : "KOMMT VON SELBER: NEIN", .8f, f.auto ? .18f : .3f, f.auto ? .44f : .22f, f.auto ? .3f : .24f, 3);
        float rx = x + kw + m; boolean kl = k.laeuft(); box(hud, rx, o - kh, kw, kh, .26f, .15f, .12f, 1); fit(hud, "KATASTROPHEN", rx + m * .7f, o - m * .6f, kw * .6f, 1.2f, new Color(1, .65f, .4f, 1), 0); fit(hud, kl ? "NOCH " + k.rest() + " S" : k.gerettet + " GERETTET", rx + kw - m * .7f, o - m * .8f, kw * .4f, .8f, kl ? RED : GREEN, 2);
        if (kl) { fit(hud, Katastrophe.NAME[k.art] + "! " + k.offen() + " LEUTE BRAUCHEN HILFE", rx + m * .7f, o - m * 2.7f, kw - m * 1.4f, .85f, WHITE, 0); fit(hud, "BRING SIE ZUM ZELT, ZWEI ZU FUSS, VIER IM AUTO", rx + m * .7f, o - m * 4.2f, kw - m * 1.4f, .74f, GRAY, 0); btn(hud, rx + m * .6f, o - kh + m * 4, (kw - m * 1.6f) / 2, bh, "RETTUNGSHELI", .9f, .65f, .28f, .16f, 4); btn(hud, rx + m + (kw - m * 1.6f) / 2, o - kh + m * 4, (kw - m * 1.6f) / 2, bh, "ROUTE", .9f, .2f, .42f, .56f, 5); }
        else { fit(hud, Netz.zusammen() ? "ALLE RETTEN ZUSAMMEN. ÜBUNG STARTEN:" : "ACHT LEUTE RETTEN. ÜBUNG STARTEN:", rx + m * .7f, o - m * 2.7f, kw - m * 1.4f, .78f, WHITE, 0); float zh = (kh - m * 8) / 3; if (zh > m * 1.4f) { } float zb = (kw - m * 1.6f) / 3; for (int i = 0; i < 3; i++) btn(hud, rx + m * .6f + i * (zb + m * .2f), o - kh + m * 4, zb, bh, Katastrophe.NAME[i], .8f, .5f, .26f, .16f, 10 + i); }
        btn(hud, rx + m * .6f, o - kh + m * .6f, kw - m * 1.2f, bh, k.auto ? "KOMMT VON SELBER: SELTEN" : "KOMMT VON SELBER: NIE", .8f, k.auto ? .18f : .3f, k.auto ? .44f : .22f, k.auto ? .3f : .24f, 6); o -= kh + m * .8f; fit(hud, "IMMER OFFEN", x, o, w, .8f, GOLD, 0); o -= m * 1.5f; String[] was = {"STADION CHALETACKER", "GOLDENE RÖSTI", "BAUERNHÖFE", "U-BOOT AM TRÄGER", "GEFÄNGNIS STURMFELS"}, wie = {"FUSSBALL 3 GEGEN 3, LIGA", "KOCHEN, EIGENES RESTAURANT", "KAUFEN, MELKEN, ANSTELLEN", "WRACKS, SCHÄTZE, BASIS", "BESUCHEN ODER AUSBRECHEN"}; float gw = w / 5, gh = o - y; for (int i = 0; i < 5; i++) { box(hud, x + i * gw, y, gw - m * .4f, gh, .14f, .19f, .28f, 1); fit(hud, was[i], x + i * gw + (gw - m * .4f) / 2, y + gh - m * .6f, gw - m * 1, .8f, WHITE, 1); fit(hud, wie[i], x + i * gw + (gw - m * .4f) / 2, y + gh - m * 2.2f, gw - m * 1, .62f, GRAY, 1); btn(hud, x + i * gw + m * .4f, y + m * .4f, gw - m * 1.2f, Math.min(m * 2.6f, gh * .42f), i == 2 ? "ÖFFNEN" : "ROUTE", .85f, .16f, .48f, .32f, 20 + i); }
    }
    @Override protected void press(int id) {
        Fasnacht f = Fasnacht.get(world); Katastrophe k = Katastrophe.get(world); switch (id) { case 1 -> { closePhone.run(); f.fuehren(); } case 2 -> { f.starten(); closePhone.run(); f.fuehren(); } case 3 -> f.auto(!f.auto); case 4 -> { closePhone.run(); k.hinfliegen(); } case 5 -> { k.fuehren(); closePhone.run(); } case 6 -> k.auto(!k.auto); case 10, 11, 12 -> { if (world.wantedLevel > 0) say("NICHT MIT FAHNDUNG", 2); else { k.starten(id - 10); closePhone.run(); } }
            case 20 -> route(Stadion.get(world).eingang(), "Stadion"); case 21 -> route(Restaurant.get(world).tuer(), "Goldene Rösti"); case 22 -> ch.blockcity.activities.PhoneHud.openApp("BAUERNHÖFE"); case 23 -> { route(Traeger.get(world).landeplatz(), "Flugzeugträger"); world.toast("Zum Träger kommst du mit der Fähre F3, einem Boot oder dem Heli. App ÖV zeigt den Weg.", 6); } default -> { route(new Vector3(ch.blockcity.knast.Gefaengnis.X, 0, ch.blockcity.knast.Gefaengnis.Z + 60), "Sturmfels"); world.toast("Sturmfels liegt im See. Nimm ein Boot.", 4); } }
    }
    private void route(Vector3 v, String n) { Navigator.get(world).setWaypoint(v.x, v.z, n); Navigator.get(world).refresh(world); closePhone.run(); }
}
