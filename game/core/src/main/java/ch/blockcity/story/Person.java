package ch.blockcity.story;

import com.badlogic.gdx.graphics.Color;
import ch.blockcity.entity.HumanLook;

/** Wer in der Story vorkommt, mit Aussehen für Figur und Dialogbild. */
public enum Person {
    DU("Du", 0xd8d8dc, 0x2a3a6a, 0xf0c8a0, 0x2a1c14, HumanLook.SHORT, false, false, false, 0xffffff),
    NADIA("Nadia", 0x7a2038, 0x20222a, 0xd8a078, 0x1a1214, HumanLook.LONG, false, false, true, 0xff8aa8),
    BENI("Beni", 0xe08a20, 0x3a4a5a, 0xf0c8a0, 0xc08038, HumanLook.CAP, true, false, false, 0xffb450),
    TRUDI("Trudi", 0x7a68a8, 0x5a5048, 0xf4d4b8, 0xe0e0e4, HumanLook.PONY, false, true, true, 0xc8b0ff),
    LUCA("Luca", 0x2a7a5a, 0x22242c, 0xf0c8a0, 0x2a1c14, HumanLook.BUZZ, true, false, false, 0x78e0a8),
    ROCCO("Rocco", 0xf0f0ea, 0xd8d4c8, 0xc89068, 0x181414, HumanLook.BALD, true, false, false, 0xff5a4a),
    ZBINDEN("Inspektor Zbinden", 0x5a6a80, 0x2a3038, 0xf0c8a0, 0x8a8a88, HumanLook.SHORT, false, true, false, 0x8ac0ff),
    ZWICKY("Direktorin Zwicky", 0x30343c, 0x24262c, 0xf0c8a0, 0xd8d8dc, HumanLook.DUTT, false, true, true, 0xb8c8e0),
    KUBUS("Tüftler Kubus", 0xf2f2ee, 0x3a4a5a, 0xf0c8a0, 0xc87830, HumanLook.LONG, true, true, false, 0x60e0d0),
    NEBEL("Baron von Nebel", 0xc8ccd4, 0xc8ccd4, 0xf4dcc8, 0x181818, HumanLook.BALD, true, false, false, 0xc0c0d8),
    KURIER("Der Kurier", 0x14161a, 0x14161a, 0xc89068, 0x101010, HumanLook.CAP, false, true, false, 0xa0a0b0),
    GERBER("Zugchefin Gerber", 0xb02028, 0x20242c, 0xf0c8a0, 0xa04a28, HumanLook.CAP, false, false, true, 0xff9080),
    MOSER("Kapitän Moser", 0x1c2c4c, 0xe8e8e4, 0xa87048, 0xe8e8e8, HumanLook.CAP, true, false, false, 0x80b8ff),
    BRUN("Offizierin Brun", 0x4a5a4a, 0x3a4a3a, 0x8a5a3c, 0x181414, HumanLook.DUTT, false, false, true, 0xb0e090),
    HEIRI("Pöstler Heiri", 0xf0c020, 0x2a2e38, 0xf4d4b8, 0x8a5a30, HumanLook.SHORT, true, true, false, 0xffe070),
    ZOPF("Friedensrätin Zopf", 0x3a8a6a, 0x2a3440, 0xf0c8a0, 0xc8a050, HumanLook.PONY, false, true, true, 0xa0f0c8),
    POMPO("Generalissimus Pompo", 0x6a2a9a, 0xf0f0ea, 0xe8b890, 0x2f9a4a, HumanLook.BALD, true, false, false, 0xffd060),
    FROSTINA("Kaiserin Frostina", 0x6ac8f0, 0x9adcf4, 0xc4e2f0, 0xf4fbff, HumanLook.LONG, false, false, true, 0xa8e8ff),
    ZACK("Oberst Zack", 0x16181c, 0x24282e, 0xe0b080, 0x2ad0c0, HumanLook.BUZZ, false, true, false, 0xc0f040);

    public final String name;
    public final int haarart;
    public final boolean bart, brille, frau;
    public final Color hemd, hose, haut, haar, farbe;

    Person(String name, int hemd, int hose, int haut, int haar, int haarart, boolean bart, boolean brille, boolean frau, int farbe) {
        this.name = name; this.haarart = haarart; this.bart = bart; this.brille = brille; this.frau = frau;
        this.hemd = f(hemd); this.hose = f(hose); this.haut = f(haut); this.haar = f(haar); this.farbe = f(farbe);
    }
    private static Color f(int c) { return new Color((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1); }
}
