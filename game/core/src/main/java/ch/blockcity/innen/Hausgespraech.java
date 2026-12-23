package ch.blockcity.innen;

import ch.blockcity.GameWorld;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.npc.Sprechblasen;
import ch.blockcity.npc.Sprueche;
import ch.blockcity.npc.Sprueche.Anlass;
import com.badlogic.gdx.math.MathUtils;
import java.util.Random;

/**
 * Was die Leute sagen, wenn ich zu ihnen hereinkomme. Zuhause werden sie langsam ungeduldig und geben am Ende auf,
 * im Laden begrüssen sie mich passend zum Geschäft. Es bleibt bei Worten, niemand ruft deswegen die Polizei.
 */
final class Hausgespraech {
    private Raum wo;
    private float seit, naechstes;
    private int stufe;
    private final Random z = new Random();

    void update(GameWorld w, InnenSystem in, boolean ueberfall, boolean eigen, float dt) {
        Raum r = in.raum();
        if (r != wo) { wo = r; seit = 0; stufe = 0; naechstes = 1.2f; }
        if (r == null || !in.spielerDrin() || r.aufTreppe(w.player.pos)) return;
        MissionSystem ms = MissionSystem.get(w);
        if (ueberfall || eigen || w.wantedLevel > 0 || w.player.aiming || w.player.dead || ms != null && ms.active != null || r.t.vorlage == Vorlage.VERSTECK) return;
        seit += dt;
        if (seit < naechstes) return;
        boolean daheim = r.t.vorlage.privat() && r.t.vorlage != Vorlage.HOTELZIMMER && r.t.vorlage != Vorlage.SUITE;
        Insasse q = naechster(w, in, !daheim && stufe == 0);
        if (q == null) { naechstes = seit + 1f; return; }
        Anlass a = daheim ? stufe == 0 ? Anlass.DAHEIM_WER : stufe < 3 ? Anlass.DAHEIM_RAUS : stufe == 3 ? Anlass.DAHEIM_LETZT : Anlass.DAHEIM_EGAL
                : q.platz.personal || q.platz.wache ? personal(r.t.vorlage) : Anlass.GAST;
        if (daheim && stufe > 4 || !daheim && stufe > 5) return;
        if (Sprechblasen.sag(w, q, Sprueche.fuer(a, z), daheim)) { stufe++; naechstes = seit + (daheim ? 9f : 14f) + MathUtils.random(4f); }
        else naechstes = seit + 1f;
    }

    /** Wer redet: der Nächste, zur Begrüssung wenn möglich das Personal. */
    private static Insasse naechster(GameWorld w, InnenSystem in, boolean personalZuerst) {
        Insasse best = null; float bd = Float.MAX_VALUE;
        for (int i = 0; i < in.leute().size; i++) {
            Insasse q = in.leute().get(i);
            if (q.dead || q.removed || q.zustand != Insasse.Zustand.RUHT || q.platz.haeftling || q.raum != in.raum()) continue;
            float d = q.pos.dst2(w.player.pos);
            if (d > 144) continue;
            if (personalZuerst && !q.platz.personal) d += 400;
            if (d < bd) { bd = d; best = q; }
        }
        return best;
    }

    static Anlass personal(Vorlage v) {
        return switch (v) {
            case CAFE, RESTAURANT, BAR, PIZZERIA, KANTINE, CLUB, SKYBAR -> Anlass.BEIZ;
            case PRAXIS, SPITAL, STATION, OP, LABOR, APOTHEKE -> Anlass.ARZT;
            case POST, POLIZEI, SCHULZIMMER, BIBLIOTHEK, MUSEUM -> Anlass.AMT;
            case BANK -> Anlass.BANK;
            case FITNESS, BOXCLUB, WELLNESS -> Anlass.SPORT;
            case WAFFEN -> Anlass.WAFFENLADEN;
            case AUTOS, BOOTE, FLUGZEUGE, TUNING -> Anlass.AUTOLADEN;
            case BUERO, GROSSRAUM, SITZUNG, SERVER, ARCHIV, CHEFBUERO, LAGER, WERKSTATT, HANGAR, STALL, SCHREINEREI, BRAUEREI, EINSTELLHALLE, KONTROLLRAUM, STUDIO -> Anlass.ARBEIT;
            default -> Anlass.LADEN;
        };
    }
}
