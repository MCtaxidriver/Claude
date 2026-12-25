package ch.blockcity.economy;

import ch.blockcity.GameWorld;
import ch.blockcity.audio.AudioSystem;
import ch.blockcity.netz.Mitspieler;
import ch.blockcity.netz.Netz;
import ch.blockcity.systems.GameSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;

/**
 * Geld von Handy zu Handy. Der Empfänger bestätigt jede Zahlung. Kommt keine Bestätigung, schicke ich sie noch einmal,
 * und bleibt es still, ist das Geld wieder bei mir. So geht nichts verloren, wenn jemand gerade das Spiel verlässt.
 */
public final class Batzen implements GameSystem {
    public static final String[] ZWECK = {"EINFACH SO", "PIZZA", "MIETE", "BENZIN", "WETTE", "NEUES AUTO", "SCHULDEN", "GESCHENK"};
    private static final Color GRUEN = new Color(.5f, 1f, .6f, 1), ROT = new Color(1f, .6f, .4f, 1);
    private static final class Zahlung { int nr, lfd, betrag, zweck; String name; float zeit; boolean nochmal; }
    /** Zeile im Verlauf: Text und ob das Geld zu mir kam. */
    public static final class Zeile { public String text; public boolean rein; }

    private final GameWorld w;
    private final Array<Zahlung> offen = new Array<>();
    private final Array<String> gesehen = new Array<>();
    private final Array<MenuPanel> fragen = new Array<>();
    public final Array<Zeile> verlauf = new Array<>();
    private int lfd = (int) (System.currentTimeMillis() % 900000);

    public Batzen(GameWorld w) { this.w = w; }
    public static Batzen get(GameWorld w) { return w.system(Batzen.class); }

    private void notiz(String t, boolean rein) { Zeile z = new Zeile(); z.text = t; z.rein = rein; verlauf.insert(0, z); if (verlauf.size > 6) verlauf.pop(); }

    /** Schickt Geld. false, wenn ich zu wenig habe oder allein bin. */
    public boolean senden(Mitspieler m, int betrag, int zweck) {
        if (m == null || betrag <= 0 || !Netz.zusammen() || !w.spendMoney(betrag, "Batzen an " + m.name)) return false;
        Zahlung z = new Zahlung(); z.nr = m.nr; z.name = m.name; z.lfd = ++lfd; z.betrag = betrag; z.zweck = zweck; offen.add(z);
        schicken(z);
        notiz("AN " + m.name + ": " + MenuUi.chf(betrag) + ", " + ZWECK[zweck], false);
        return true;
    }
    private static void schicken(Zahlung z) { Netz.inst.sende("$X|" + z.nr + "|" + z.lfd + "|" + z.betrag + "|" + z.zweck); }
    /** Bittet einen Freund um Geld. */
    public boolean anfordern(Mitspieler m, int betrag, int zweck) {
        if (m == null || betrag <= 0 || !Netz.zusammen()) return false;
        Netz.inst.sende("$F|" + m.nr + "|" + betrag + "|" + zweck);
        return true;
    }

    public void lies(Mitspieler m, String[] p) {
        if (Integer.parseInt(p[2]) != Netz.inst.ich) return;
        switch (p[1]) {
            case "$X" -> {
                Netz.inst.sende("$Q|" + m.nr + "|" + p[3]);
                String s = m.nr + ":" + p[3];
                if (gesehen.contains(s, false)) return;
                gesehen.add(s); if (gesehen.size > 60) gesehen.removeIndex(0);
                int b = Math.max(0, Integer.parseInt(p[4])), z = zweck(p[5]);
                w.addMoney(b, "Batzen von " + m.name);
                w.toast(m.name + " schickt dir " + MenuUi.chf(b) + ": " + ZWECK[z], 5, GRUEN);
                AudioSystem.play(w, "gong", 1);
                notiz("VON " + m.name + ": " + MenuUi.chf(b) + ", " + ZWECK[z], true);
            }
            case "$Q" -> { for (int i = 0; i < offen.size; i++) if (offen.get(i).nr == m.nr && offen.get(i).lfd == Integer.parseInt(p[3])) { offen.removeIndex(i); w.toast("Angekommen bei " + m.name, 2.5f, GRUEN); return; } }
            case "$W" -> w.toast(m.name + " will gerade nicht zahlen", 3, m.farbe);
            case "$F" -> {
                int b = Math.max(1, Integer.parseInt(p[3])), z = zweck(p[4]), nr = m.nr;
                if (fragen.size > 3) return;
                MenuPanel k = new MenuPanel("Batzen: " + m.name);
                k.text = m.name + " möchte " + MenuUi.chf(b) + " von dir. Wofür: " + ZWECK[z];
                k.add("Zahlen", MenuUi.chf(b), pp -> { MenuUi.close(); if (!senden(Netz.inst.finde(nr), b, z)) w.toast("Das geht nicht: zu wenig Geld oder niemand mehr da", 3, ROT); }).enabled = w.money >= b;
                k.add("Nein", null, pp -> { MenuUi.close(); Netz.inst.sende("$W|" + nr); });
                fragen.add(k);
            }
            default -> { }
        }
    }
    private static int zweck(String s) { return Math.max(0, Math.min(ZWECK.length - 1, Integer.parseInt(s))); }

    @Override public void update(GameWorld world, float dt) {
        for (int i = offen.size - 1; i >= 0; i--) {
            Zahlung z = offen.get(i);
            z.zeit += dt;
            if (z.zeit > 5 && !z.nochmal && Netz.zusammen()) { z.nochmal = true; schicken(z); }
            if (z.zeit < 12) continue;
            offen.removeIndex(i);
            w.addMoney(z.betrag, "Batzen zurück");
            w.toast(z.name + " war nicht erreichbar, das Geld ist wieder bei dir", 4, ROT);
        }
        if (fragen.size == 0 || MenuUi.isOpen() || w.player.dead || w.player.vehicle != null && Math.abs(w.player.vehicle.speed) > 4 || ch.blockcity.minigames.Minigames.get(w).isBusy()) return;
        AudioSystem.play(w, "gong", .8f);
        MenuUi.open(fragen.removeIndex(0));
    }
    @Override public void render3d(GameWorld world, ch.blockcity.render.RenderContext ctx) { }
}
