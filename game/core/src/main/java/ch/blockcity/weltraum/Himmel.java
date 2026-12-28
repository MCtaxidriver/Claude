package ch.blockcity.weltraum;

import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import java.util.Random;

/** Sterne, Sonne und die Erde. Alles hängt an der Kamera, darum wirkt es unendlich weit weg. */
public final class Himmel {
    final Environment licht = new Environment();
    private final ModelInstance sterne, sonne, erde, mond;
    private final Vector3 zurSonne = new Vector3(.62f, .55f, .56f).nor();

    Himmel() {
        licht.set(new ColorAttribute(ColorAttribute.AmbientLight, .29f, .3f, .35f, 1));
        licht.add(new DirectionalLight().set(1f, .97f, .9f, -zurSonne.x, -zurSonne.y, -zurSonne.z));
        Random z = new Random(77);
        Bau b = new Bau();
        for (int i = 0; i < 900; i++) {
            float y = z.nextFloat() * 2 - 1, w = z.nextFloat() * MathUtils.PI2, k = (float) Math.sqrt(1 - y * y);
            float x = MathUtils.sin(w) * k, q = MathUtils.cos(w) * k, g = i < 40 ? 2.6f : .8f + z.nextFloat() * 1.1f;
            // Milchstrasse: ein schräges Band mit mehr Sternen
            if (i % 2 == 0) { float band = (z.nextFloat() - .5f) * .3f; x = MathUtils.sin(w); q = MathUtils.cos(w); y = .6f * x + band; float l = (float) Math.sqrt(x * x + y * y + q * q); x /= l; y /= l; q /= l; }
            b.farbe(i % 9 == 0 ? 0xffd0a0 : i % 7 == 0 ? 0xa8c8ff : i % 3 == 0 ? 0xffffff : 0xb8bcc8);
            stern(b, x, y, q, 900, g);
        }
        sterne = new ModelInstance(b.modell(Bau.glatt()));
        b.kugel((x, y, q) -> 0xfffbe8, 0, 0, 0, 26, 1, 12, 8, -1);
        sonne = new ModelInstance(b.modell(Bau.glatt()));
        Material schein = Bau.glatt();
        schein.set(ColorAttribute.createEmissive(.03f, .05f, .1f, 1));
        b.kugel(Himmel::land, 0, 0, 0, 1, 1, 72, 40, -1);
        erde = new ModelInstance(b.modell(schein));
        b.kugel((x, y, q) -> { int g = 120 + (int) (70 * rausch(x * 5 + 3, y * 5, q * 5)); return g << 16 | g << 8 | g + 4; }, 0, 0, 0, 1, 1, 28, 18, -1);
        mond = new ModelInstance(b.modell(Bau.glatt()));
    }

    private static void stern(Bau b, float x, float y, float z, float r, float g) {
        // Zwei Achsen quer zur Blickrichtung
        float l = (float) Math.sqrt(x * x + z * z) + 1e-5f, ux = z / l, uz = -x / l;
        float vx = y * uz, vy = z * ux - x * uz, vz = -y * ux;
        float px = x * r, py = y * r, pz = z * r;
        b.viereck(px - ux * g - vx * g, py - vy * g, pz - uz * g - vz * g, px - ux * g + vx * g, py + vy * g, pz - uz * g + vz * g,
                px + ux * g + vx * g, py + vy * g, pz + uz * g + vz * g, px + ux * g - vx * g, py - vy * g, pz + uz * g - vz * g);
        b.viereck(px + ux * g - vx * g, py - vy * g, pz + uz * g - vz * g, px + ux * g + vx * g, py + vy * g, pz + uz * g + vz * g,
                px - ux * g + vx * g, py + vy * g, pz - uz * g + vz * g, px - ux * g - vx * g, py - vy * g, pz - uz * g - vz * g);
    }

    static float hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1442695041;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xffff) / 65535f;
    }
    /** Weiches Rauschen von 0 bis 1. */
    public static float rausch(float x, float y, float z) {
        float summe = 0, stark = .5f;
        for (int o = 0; o < 4; o++, x *= 2.1f, y *= 2.1f, z *= 2.1f, stark *= .5f) {
            int a = MathUtils.floor(x), b = MathUtils.floor(y), c = MathUtils.floor(z);
            float fx = x - a, fy = y - b, fz = z - c;
            fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy); fz = fz * fz * (3 - 2 * fz);
            float u = 0;
            for (int i = 0; i < 8; i++)
                u += hash(a + (i & 1), b + (i >> 1 & 1), c + (i >> 2)) * ((i & 1) == 0 ? 1 - fx : fx) * ((i & 2) == 0 ? 1 - fy : fy) * ((i & 4) == 0 ? 1 - fz : fz);
            summe += u * stark;
        }
        return summe / .9375f;
    }

    private static int land(float x, float y, float z) {
        if (rausch(x * 3 + 20, y * 6, z * 3) > .6f) return 0xf2f6fa; // Wolken
        if (Math.abs(y) > .9f - .1f * rausch(x * 4, 3, z * 4)) return 0xe8f0f6;
        float h = rausch(x * 1.7f + 7, y * 1.7f + 2, z * 1.7f + 5);
        if (h < .52f) return h < .42f ? 0x123f86 : 0x1c5aa8;
        if (Math.abs(y) < .4f && rausch(x * 3, y * 3 + 9, z * 3) > .5f) return 0xc8a860;
        return h > .64f ? 0x7c6a4c : h > .58f ? 0x2f6e34 : 0x4c9444;
    }

    void zeichnen(ModelBatch batch, Vector3 kamera) {
        sterne.transform.setToTranslation(kamera);
        batch.render(sterne);
        sonne.transform.setToTranslation(kamera).translate(zurSonne.x * 860, zurSonne.y * 860, zurSonne.z * 860);
        batch.render(sonne);
    }
    /** Erde in Richtung (x, y, z), Abstand und Radius in Metern. */
    void erde(ModelBatch batch, Vector3 kamera, float x, float y, float z, float r, float dreh) { kugel(erde, batch, kamera, x, y, z, r, dreh); }
    void mond(ModelBatch batch, Vector3 kamera, float x, float y, float z, float r) { kugel(mond, batch, kamera, x, y, z, r, 40); }
    private void kugel(ModelInstance k, ModelBatch batch, Vector3 kamera, float x, float y, float z, float r, float dreh) {
        k.transform.setToTranslation(kamera).translate(x, y, z).rotate(1, 0, .2f, 23).rotate(0, 1, 0, dreh).scale(r, r, r);
        batch.render(k, licht);
    }
}
