package ch.blockcity.missions;

import ch.blockcity.netz.Netz;

/** Auftrag eines Mitspielers, bei dem ich helfe. Ablauf und Ziele kommen von seinem Gerät, den Lohn bekomme ich genauso. */
public final class TeamMission extends Mission {
    /** Nummer des Mitspielers, dem der Auftrag gehört. */
    public final int chef;
    private float still;
    private boolean fertig;

    public TeamMission(int chef, String name, String titel) {
        super("team", titel);
        this.chef = chef; giver = name; isJob = true;
        intro = "Ihr macht das zusammen."; successText = "Zusammen mit " + name + " geschafft.";
    }
    @Override protected void onStart() { objective = "Folge " + giver; info = "ZUSAMMEN MIT " + giver; targetColor.set(.4f, .9f, 1, 1); }

    /** id titel ziel info timer fortschritt hat x z radius extra */
    public void stand(String[] p) {
        still = 0;
        title = p[3]; objective = p[4];
        info = p[5].isEmpty() ? "ZUSAMMEN MIT " + giver : p[5];
        timer = Float.parseFloat(p[6]); progress = Float.parseFloat(p[7]);
        if (p[8].equals("1")) setTarget(Float.parseFloat(p[9]), Float.parseFloat(p[10]), Float.parseFloat(p[11])); else clearTarget();
        extra.clear();
        if (p.length > 12 && !p[12].isEmpty()) for (String s : p[12].split(";")) { String[] q = s.split(","); extra.add(new com.badlogic.gdx.math.Vector3(Float.parseFloat(q[0]), 0, Float.parseFloat(q[1]))); }
    }
    public void ende(boolean gut, int lohn, String text) {
        fertig = true;
        if (gut) { payout = lohn; if (!text.isEmpty()) successText = text; succeed(); } else fail(text.isEmpty() ? giver + " hat es nicht geschafft." : text);
    }
    @Override public void update(float dt) {
        if (timer > 0) timer = Math.max(0, timer - dt);
        if ((still += dt) > 9) { fertig = true; fail("Die Verbindung zu " + giver + " ist weg."); }
    }
    /** Was noch offen ist, sehe ich als Kreise am Boden. */
    @Override public void render3d(ch.blockcity.render.RenderContext ctx, MarkerRenderer mr) {
        for (var e : extra) { float y = w.groundHeight(e.x, e.z, w.city.boden(e.x, e.z) + 1); if (e.dst2(ctx.cam.position) < 160 * 160) mr.box(ctx, e.x, y, e.z, elapsed, .8f, .8f, .8f, targetColor); }
    }
    @Override public void cleanup() { super.cleanup(); if (!fertig && Netz.inst != null) Netz.inst.truppe.verlassen(); if (Netz.inst != null) Netz.inst.truppe.auftragWeg(); }
}
