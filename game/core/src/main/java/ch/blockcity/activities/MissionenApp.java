package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.missions.AppJob;
import ch.blockcity.missions.MissionGen;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.nav.Navigator;

import java.util.Random;

/** Auftragsbörse: Ich halte immer drei zufällige Aufträge bereit. Angezeigt werden sie in der App AUFTRÄGE. */
public class MissionenApp {
    /** Erledigte Auftraege (gespeichert in SaveSystem). */
    public static int done;
    /** Neue Angebote noetig (nach Ende eines Auftrags). */
    public static boolean dirty = true;
    /** So lange muss ich warten, bis ich wieder neue Angebote holen kann. */
    static final float PAUSE = 60f;

    private final MissionGen.Offer[] offers = new MissionGen.Offer[3];
    private final Random master = new Random();
    private float lastRefresh = -1000f;
    private GameWorld world;

    /** Debug: Angebote neu erzeugen (Seed fest). */
    public void debugRegen(GameWorld gw, long seed) { world = gw; master.setSeed(seed); regen(); }
    public MissionGen.Offer offer(int i) { return offers[i]; }

    /** Füllt die Börse, wenn ein Auftrag zu Ende ging oder noch nichts da ist. */
    void bereit(GameWorld gw) {
        world = gw;
        if (dirty || offers[0] == null && offers[1] == null && offers[2] == null) regen();
    }

    /** Sekunden bis zu den nächsten Angeboten, 0 heisst jetzt möglich. */
    int warten(GameWorld gw) { return Math.max(0, (int) Math.ceil(PAUSE - (gw.time - lastRefresh))); }
    void neue(GameWorld gw) { world = gw; lastRefresh = gw.time; regen(); }

    private void regen() {
        dirty = false;
        int used = 0; // Bitmaske: jedes Angebot einer Runde hat eine andere Vorlage
        for (int i = 0; i < 3; i++) {
            MissionGen.Offer o = MissionGen.makeAny(world, master, done, used);
            offers[i] = o;
            if (o != null) used |= 1 << o.template;
        }
    }

    /** Startet den Auftrag und setzt das GPS-Ziel. Das Handy schliesst der Aufrufer. */
    public void accept(MissionSystem ms, MissionGen.Offer o) {
        Navigator nav = Navigator.get(ms.world);
        if (nav != null) nav.clearWaypoint();
        ms.begin(new AppJob(o));
        if (nav != null) nav.refresh(ms.world);
        ms.world.toast("Auftrag angenommen: " + o.title, 3f);
    }
}
