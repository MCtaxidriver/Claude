package ch.blockcity.combat;

import ch.blockcity.render.Models;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;

/**
 * Klötzchen-Modelle für Waffen und Effekte. Waffen: Ursprung = Griff/Hand, Lauf zeigt nach +Z, oben = +Y.
 * Namen in Models: "combat_fx" (zentrierter Einheitswürfel mit Diffuse+Emissive), "combat_w_<key>".
 */
final class WeaponModels {
    private WeaponModels() {}

    static final String FX = "combat_fx";

    static void registerAll(Models models) {
        ModelBuilder mb = models.builder();
        Material fx = new Material("fx", ColorAttribute.createDiffuse(Color.WHITE), ColorAttribute.createEmissive(Color.BLACK));
        models.register(FX, mb.createBox(1f, 1f, 1f, fx, Models.ATTR));
        for (Weapon w : Weapon.ALL) {
            if (w.id == Weapon.FISTS) continue;
            models.register("combat_w_" + w.key, build(mb, w));
        }
    }

    private static final int ST = 0x3e444c, HE = 0x767d86, DU = 0x17191d, PO = 0x24272c, HO = 0x7c4c26, HD = 0x5a3518, GR = 0x4a5636, GD = 0x363f28, CH = 0xb4bac2, GO = 0xc8a040, RO = 0xc83028;

    /** Jede Waffe ist ein einziges Teil mit Farben in den Ecken. Griff im Ursprung, Lauf nach +Z. */
    private static Model build(ModelBuilder mb, Weapon w) {
        ch.blockcity.weltraum.Bau b = new ch.blockcity.weltraum.Bau();
        float L = w.length;
        switch (w.id) {
            case Weapon.BAT: // Holzschläger: Knauf, umwickelter Griff, dicker werdendes Schlagholz
                b.q(HD, 0, 0, -.08f, .06f, .06f, .03f).q(DU, 0, 0, .02f, .04f, .04f, .18f); for (int i = 0; i < 4; i++) b.q(PO, 0, 0, -.04f + i * .04f, .045f, .045f, .012f);
                b.q(HO, 0, 0, .2f, .045f, .045f, .18f).q(HO, 0, 0, .36f, .06f, .06f, .16f).q(HO, 0, 0, .6f, .08f, .08f, .34f).q(HD, 0, 0, .78f, .07f, .07f, .03f).q(RO, 0, 0, .47f, .083f, .083f, .02f).q(0xf0e8d8, 0, .041f, .62f, .03f, .004f, .16f);
                break;
            case Weapon.PISTOL:
                b.q(ST, 0, .07f, .07f, .042f, .045f, L).q(PO, 0, .035f, .065f, .038f, .03f, L * .88f).q(PO, 0, -.03f, -.005f, .038f, .12f, .055f).q(DU, 0, -.092f, -.012f, .042f, .012f, .06f).q(DU, 0, .012f, .055f, .012f, .012f, .06f).q(DU, 0, .025f, .085f, .012f, .035f, .01f)
                        .q(DU, 0, .07f, .07f + L / 2, .02f, .02f, .012f).q(DU, 0, .097f, -.02f, .024f, .012f, .012f).q(HE, 0, .096f, .07f + L / 2 - .015f, .008f, .012f, .012f).q(HE, .022f, .072f, .05f, .003f, .022f, .05f);
                for (int i = 0; i < 4; i++) b.q(DU, 0, .072f, -.015f - i * .008f + .012f, .044f, .032f, .003f);
                break;
            case Weapon.SMG:
                b.q(ST, 0, .06f, .09f, .055f, .07f, L * .85f).q(PO, 0, .06f, .09f + L * .36f, .066f, .06f, .12f).q(DU, 0, .062f, .11f + L * .55f, .026f, .026f, .13f).q(PO, 0, -.035f, 0, .042f, .12f, .058f).q(DU, 0, -.07f, .135f, .036f, .19f, .05f).q(HE, 0, -.165f, .135f, .04f, .012f, .056f)
                        .q(DU, 0, .11f, .02f, .03f, .035f, .05f).q(DU, 0, .11f, .22f, .02f, .035f, .02f).q(DU, 0, .045f, -.16f, .02f, .02f, .17f).q(DU, 0, .015f, -.24f, .03f, .12f, .02f).q(PO, 0, -.01f, .2f, .035f, .07f, .035f).q(DU, 0, .006f, .055f, .012f, .012f, .07f);
                for (int i = 0; i < 4; i++) for (int s = -1; s <= 1; s += 2) b.q(DU, s * .034f, .065f, .06f + L * .28f + i * .028f, .003f, .024f, .014f);
                break;
            case Weapon.SHOTGUN:
                b.q(ST, 0, .075f, .2f + L * .45f, .034f, .034f, L * .95f).q(DU, 0, .038f, .2f + L * .38f, .034f, .032f, L * .74f).q(ST, 0, .05f, .1f, .056f, .085f, .24f).q(HE, .029f, .06f, .1f, .003f, .03f, .09f);
                b.q(HO, 0, .035f, .42f, .066f, .062f, .2f); for (int i = 0; i < 5; i++) b.q(HD, 0, .035f, .345f + i * .037f, .07f, .066f, .012f);
                b.q(HO, 0, -.015f, -.04f, .046f, .075f, .1f).q(HO, 0, -.03f, -.14f, .05f, .09f, .14f).q(HO, 0, -.045f, -.25f, .054f, .115f, .12f).q(DU, 0, -.045f, -.32f, .058f, .12f, .022f).q(DU, 0, -.012f, .035f, .012f, .012f, .09f).q(GO, 0, .1f, .2f + L * .9f, .012f, .014f, .012f);
                for (int i = 0; i < 3; i++) b.q(RO, -.033f, .05f, .04f + i * .035f, .014f, .05f, .022f);
                break;
            case Weapon.RIFLE: // Sturmgewehr mit Klappschaft und gebogenem Magazin
                b.q(GR, 0, .06f, .12f, .056f, .08f, .3f).q(GD, 0, .055f, .36f, .06f, .06f, .24f).q(DU, 0, .065f, .56f, .026f, .026f, .24f).q(DU, 0, .065f, .68f, .036f, .036f, .06f).q(PO, 0, -.035f, 0, .042f, .12f, .055f).q(DU, 0, .008f, .07f, .012f, .012f, .08f);
                b.q(PO, 0, -.03f, .19f, .04f, .1f, .075f).q(PO, 0, -.115f, .205f, .04f, .09f, .075f).q(HE, 0, -.163f, .21f, .044f, .012f, .08f);
                b.q(PO, 0, .06f, -.12f, .04f, .04f, .2f).q(PO, 0, .02f, -.22f, .046f, .15f, .06f).q(DU, 0, .02f, -.258f, .05f, .16f, .018f).q(DU, 0, .115f, .1f, .024f, .02f, .24f).q(DU, 0, .15f, .1f, .04f, .05f, .09f).q(0xff4030, 0, .15f, .147f, .02f, .02f, .004f).q(DU, 0, .11f, .46f, .012f, .06f, .014f);
                for (int i = 0; i < 4; i++) b.q(DU, 0, .055f, .28f + i * .05f, .063f, .03f, .016f);
                break;
            case Weapon.SNIPER:
                b.q(ST, 0, .06f, .14f, .046f, .06f, .3f).q(DU, 0, .07f, .3f + L * .36f, .026f, .026f, L * .72f).q(ST, 0, .07f, .3f + L * .72f, .042f, .042f, .08f).q(HD, 0, .025f, .26f, .054f, .05f, .34f).q(HO, 0, -.02f, .01f, .044f, .1f, .07f).q(HO, 0, .02f, -.09f, .048f, .07f, .16f).q(HO, 0, 0, -.22f, .05f, .12f, .14f).q(HD, 0, .07f, -.19f, .04f, .03f, .14f).q(DU, 0, 0, -.3f, .054f, .125f, .022f);
                b.q(DU, 0, .15f, .14f, .04f, .04f, .22f).q(DU, 0, .15f, .265f, .056f, .056f, .05f).q(DU, 0, .15f, .015f, .05f, .05f, .05f).q(0x4aa0d8, 0, .15f, .292f, .04f, .04f, .004f).q(DU, 0, .11f, .09f, .02f, .04f, .02f).q(DU, 0, .11f, .19f, .02f, .04f, .02f).q(CH, -.045f, .07f, .05f, .05f, .014f, .014f).q(CH, -.07f, .055f, .05f, .02f, .03f, .02f).q(PO, 0, -.03f, .17f, .036f, .07f, .08f);
                for (int s = -1; s <= 1; s += 2) b.q(DU, s * .035f, -.045f, .43f, .012f, .13f, .012f);
                break;
            case Weapon.ROCKET_LAUNCHER:
                b.q(GR, 0, .12f, .12f, .12f, .15f, L * .86f).q(GR, 0, .12f, .12f, .15f, .12f, L * .86f).q(GD, 0, .12f, .12f + L * .43f, .17f, .17f, .06f).q(DU, 0, .12f, .155f + L * .43f, .1f, .1f, .012f).q(GD, 0, .12f, .12f - L * .43f, .18f, .18f, .08f).q(DU, 0, .12f, .075f - L * .43f, .12f, .12f, .012f);
                b.q(GO, 0, .12f, .3f, .154f, .124f, .03f).q(GO, 0, .12f, .3f, .124f, .154f, .03f).q(PO, 0, -.02f, 0, .044f, .13f, .055f).q(PO, 0, -.01f, .22f, .044f, .11f, .05f).q(DU, 0, .02f, .06f, .012f, .012f, .07f).q(DU, -.1f, .19f, .08f, .05f, .07f, .14f).q(0x4aa0d8, -.1f, .19f, .152f, .034f, .05f, .004f).q(DU, 0, .06f, -.18f, .1f, .05f, .16f);
                break;
            case Weapon.KATANA:
                b.q(DU, 0, 0, 0, .036f, .05f, .26f); for (int i = 0; i < 6; i++) b.q(i % 2 == 0 ? RO : 0xe8dcc0, 0, 0, -.1f + i * .04f, .04f, .03f, .018f);
                b.q(GO, 0, 0, -.135f, .04f, .054f, .016f).q(GO, 0, 0, .14f, .075f, .1f, .014f).q(GO, 0, 0, .155f, .024f, .05f, .02f).q(CH, 0, .004f, .4f, .014f, .046f, .48f).q(CH, 0, .012f, .7f, .013f, .044f, .14f).q(CH, 0, .024f, .81f, .012f, .036f, .09f).q(CH, 0, .034f, .88f, .01f, .022f, .06f).q(0xf4f8fc, 0, -.02f, .4f, .008f, .012f, .48f).q(0xf4f8fc, 0, -.012f, .7f, .008f, .01f, .14f);
                break;
            case Weapon.MINIGUN:
                for (int i = 0; i < 6; i++) { float a = i * 60; b.q(HE, .055f * com.badlogic.gdx.math.MathUtils.cosDeg(a), .05f + .055f * com.badlogic.gdx.math.MathUtils.sinDeg(a), .42f, .028f, .028f, L * .8f); }
                b.q(DU, 0, .05f, .42f, .03f, .03f, L * .78f).q(ST, 0, .05f, .3f, .16f, .16f, .03f).q(ST, 0, .05f, .56f, .16f, .16f, .03f).q(DU, 0, .05f, .3f + L * .55f, .15f, .15f, .04f).q(ST, 0, .05f, .08f, .19f, .2f, .22f).q(ST, 0, .05f, .08f, .22f, .16f, .2f).q(PO, 0, .05f, -.06f, .15f, .15f, .1f).q(DU, 0, -.07f, 0, .046f, .13f, .055f);
                b.q(DU, -.06f, .21f, .08f, .024f, .1f, .024f).q(DU, .06f, .21f, .08f, .024f, .1f, .024f).q(DU, 0, .265f, .08f, .15f, .026f, .03f).q(GD, .17f, .0f, .06f, .12f, .2f, .2f).q(GO, .11f, .08f, .06f, .04f, .03f, .06f).q(RO, 0, .152f, .1f, .05f, .01f, .05f);
                break;
            case Weapon.REVOLVER:
                b.q(CH, 0, .07f, .1f + L * .3f, .03f, .034f, L * .75f).q(HE, 0, .042f, .1f + L * .24f, .022f, .024f, L * .6f).q(CH, 0, .055f, .015f, .036f, .08f, .09f).q(HE, 0, .055f, .055f, .07f, .052f, .068f).q(HE, 0, .055f, .055f, .05f, .072f, .066f).q(HO, 0, -.015f, -.035f, .042f, .07f, .055f).q(HO, 0, -.065f, -.05f, .044f, .07f, .06f).q(HD, 0, -.102f, -.055f, .048f, .012f, .066f)
                        .q(DU, 0, .1f, -.03f, .014f, .04f, .02f).q(DU, 0, .005f, .04f, .012f, .012f, .07f).q(DU, 0, .02f, .02f, .01f, .03f, .01f).q(RO, 0, .094f, .1f + L * .62f, .01f, .018f, .02f).q(DU, 0, .07f, .1f + L * .68f, .016f, .016f, .006f);
                break;
            case Weapon.GRENADE:
            default:
                b.q(GR, 0, .02f, .03f, .085f, .11f, .085f).q(GR, 0, .02f, .03f, .105f, .075f, .065f).q(GR, 0, .02f, .03f, .065f, .075f, .105f).q(HE, 0, .09f, .03f, .04f, .035f, .04f).q(HE, .035f, .075f, .03f, .014f, .09f, .026f).q(GO, -.035f, .1f, .03f, .04f, .01f, .01f).q(GO, -.055f, .1f, .03f, .01f, .035f, .035f);
                for (int i = -1; i <= 1; i++) b.q(GD, 0, .02f + i * .03f, .03f, .109f, .008f, .088f);
                break;
        }
        return b.modell(ch.blockcity.weltraum.Bau.glatt());
    }
}
