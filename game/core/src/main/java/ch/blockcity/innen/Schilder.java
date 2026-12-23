package ch.blockcity.innen;

import ch.blockcity.GameWorld;
import ch.blockcity.render.RenderContext;
import ch.blockcity.ui.PixelFont;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import java.util.Locale;
import java.util.Random;

/** Beschriftete Ladenschilder über den Türen. Jeder Betrieb trägt einen eigenen Namen. */
public final class Schilder implements Disposable {
    private static final float SICHT = 75f;
    private static final String[] LEUTE = {"Frei", "Meier", "Keller", "Huber", "Moser", "Gerber", "Baumann", "Zbinden", "Wyss", "Brunner", "Lüthi", "Rossi", "Bianchi", "Suter", "Kunz", "Marti", "Steiner", "Aebi", "Roth", "Graf"};
    private static final String[] ORTE = {"Sonne", "Krone", "Linde", "Bären", "Adler", "Rössli", "Anker", "Hirschen", "Mond", "Stern", "Löwen", "Post"};

    private final PixelFont schrift = new PixelFont();
    private final SpriteBatch batch = new SpriteBatch(600);
    private final Array<Tuer> nahe = new Array<>();
    private final Matrix4 m = new Matrix4();
    private final Color c = new Color();
    private float timer;

    /** Name des Betriebs oder null, wenn an der Tür keiner steht. */
    public static String name(Tuer t) {
        if (t.stock > 0 || t.haus.name != null && t.ort == null) return null;
        if (t.ort != null) return t.ort.name;
        Random z = new Random(t.nr * 7919L + 5);
        z.nextInt();
        String wer = LEUTE[z.nextInt(LEUTE.length)], ort = ORTE[z.nextInt(ORTE.length)];
        int k = z.nextInt(3);
        return switch (t.vorlage) {
            case CAFE -> k == 0 ? "Cafe " + wer : k == 1 ? "Kaffeebar " + ort : "Bohne & Co";
            case RESTAURANT -> "Restaurant " + ort;
            case BAR -> k == 0 ? ort + " Bar" : k == 1 ? "Pub " + wer : "Bar 1" + z.nextInt(10);
            case SUPERMARKT -> k == 0 ? "Quartierladen" : k == 1 ? "Markt " + wer : "Frischmarkt";
            case FITNESS -> k == 0 ? "Fit " + wer : "Muskelwerk";
            case PRAXIS -> "Praxis Dr. " + wer;
            case BUERO -> k == 0 ? wer + " AG" : k == 1 ? wer + " Treuhand" : wer + " & Partner";
            case WASCHKUECHE -> k == 0 ? "Waschsalon" : "Waschsalon " + wer;
            case SPIELSALON -> k == 0 ? "Pixelhalle" : k == 1 ? "Level 9" : "Spielsalon " + ort;
            case SCHULZIMMER -> k == 0 ? "Musikschule" : k == 1 ? "Sprachschule" : "Schule " + ort;
            case LAGER -> wer + " Logistik";
            case WERKSTATT -> "Garage " + wer;
            case WEINKELLER -> "Weingut " + wer;
            case BAECKEREI -> "Bäckerei " + wer;
            case COIFFEUR -> k == 0 ? "Coiffeur " + wer : k == 1 ? "Haarscharf" : "Salon " + wer;
            case BLUMEN -> k == 0 ? "Blumen " + wer : "Blütenreich";
            case BUCHLADEN -> k == 0 ? "Leseratte" : "Bücher " + wer;
            case ELEKTRONIK -> k == 0 ? "Volt" : wer + " Elektronik";
            case POST -> "Post";
            case MUSEUM -> k == 0 ? "Naturmuseum" : "Stadtmuseum";
            case KINO -> "Kino " + ort;
            case PIZZERIA -> k == 0 ? "Da " + wer : "Pizzeria " + (k == 1 ? "Roma" : "Napoli");
            case APOTHEKE -> ort + " Apotheke";
            case MUSIKLADEN -> k == 0 ? "Musik " + wer : "Saitenklang";
            case GALERIE -> "Galerie " + wer;
            case BOXCLUB -> "Boxclub " + ort;
            case ZOOLADEN -> k == 0 ? "Pfote & Flosse" : "Zoo " + wer;
            case EINSTELLHALLE -> "Parkhaus";
            case SPIELZEUG -> k == 0 ? "Teddyland" : "Spielwaren " + wer;
            case SCHREINEREI -> "Schreinerei " + wer;
            case BRAUEREI -> "Brauerei " + ort;
            case KITA -> k == 0 ? "Kita Käfer" : k == 1 ? "Kita Zwergli" : "Kita " + ort;
            case BROCKENHAUS -> "Brocki " + wer;
            case VEREIN -> k == 0 ? "Jassclub" : "Verein " + ort;
            case WELLNESS -> "Wellness " + ort;
            case BIBLIOTHEK -> "Bibliothek";
            default -> null;
        };
    }

    public void zeichnen(GameWorld w, RenderContext ctx, float dt, float licht) {
        if (w.city.tueren == null || InnenSystem.kameraDrin) return;
        float px = ctx.cam.position.x, pz = ctx.cam.position.z;
        if (ctx.cam.position.y > 60) return;
        if ((timer -= dt) <= 0) {
            timer = 0.4f;
            nahe.clear();
            for (Tuer t : w.city.tueren.alle) {
                float dx = t.x - px, dz = t.z - pz;
                if (dx * dx + dz * dz >= SICHT * SICHT) continue;
                if (t.schild == null) { String s = name(t); t.schild = s == null ? "" : s.toUpperCase(Locale.ROOT).replace("É", "E"); }
                if (!t.schild.isEmpty()) nahe.add(t);
            }
        }
        if (nahe.size == 0) return;
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        batch.setProjectionMatrix(ctx.cam.combined);
        batch.begin();
        for (Tuer t : nahe) {
            float v = t.v(px, pz);
            if (v > -0.5f || !ctx.cam.frustum.sphereInFrustum(t.x, 3.6f, t.z, 5)) continue;
            float dx = t.x - px, dz = t.z - pz, weit = (float) Math.sqrt(dx * dx + dz * dz);
            float alpha = Math.min(1, (SICHT - weit) / 15f);
            if (alpha <= 0) continue;
            String s = t.schild;
            float b = schrift.width(s, 1), masse = Math.min(0.075f, 6.4f / b);
            // Text läuft für jemanden vor dem Haus von links nach rechts
            float rx = -t.nz, rz = t.nx, h = t.hoehe + 0.95f;
            float ox = t.x - t.nx * 0.42f, oz = t.z - t.nz * 0.42f;
            schicht(rx, rz, ox, oz, t, h, 0, masse);
            einfaerben(t.rahmen, licht * 0.45f); schrift.rect(batch, -b / 2 - 5, -5, b + 10, 18, c, alpha);
            batch.flush();
            schicht(rx, rz, ox, oz, t, h, 0.03f, masse);
            einfaerben(t.rahmen, licht); schrift.rect(batch, -b / 2 - 4, -4, b + 8, 16, c, alpha);
            batch.flush();
            schicht(rx, rz, ox, oz, t, h, 0.06f, masse);
            boolean hell = (t.rahmen >> 16 & 255) * 0.3f + (t.rahmen >> 8 & 255) * 0.6f + (t.rahmen & 255) * 0.1f > 150;
            if (hell) c.set(0.1f, 0.1f, 0.12f, 1); else c.set(1, 1, 0.94f, 1);
            schrift.draw(batch, s, -b / 2, 7, 1, c, alpha);
            batch.flush();
        }
        batch.end();
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
    }

    private void schicht(float rx, float rz, float ox, float oz, Tuer t, float h, float vor, float s) {
        m.idt();
        m.val[Matrix4.M00] = rx * s; m.val[Matrix4.M20] = rz * s; m.val[Matrix4.M11] = s;
        m.val[Matrix4.M02] = -t.nx; m.val[Matrix4.M22] = -t.nz;
        m.val[Matrix4.M03] = ox - t.nx * vor; m.val[Matrix4.M13] = h; m.val[Matrix4.M23] = oz - t.nz * vor;
        batch.setTransformMatrix(m);
    }
    private void einfaerben(int f, float l) { c.set((f >> 16 & 255) / 255f * l, (f >> 8 & 255) / 255f * l, (f & 255) / 255f * l, 1); }

    @Override public void dispose() { batch.dispose(); schrift.dispose(); }
}
