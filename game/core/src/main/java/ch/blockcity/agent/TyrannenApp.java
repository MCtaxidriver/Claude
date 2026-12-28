package ch.blockcity.agent;

import ch.blockcity.story.StoryMission;
import ch.blockcity.story.StorySystem;
import com.badlogic.gdx.utils.Array;

/** Handy-App TYRANNEN: vier Einsätze für ruhige Hände, einer nach dem anderen. */
public final class TyrannenApp extends AgentApp {
    public static final java.util.List<String> IDS = java.util.List.of("e_hut", "e_eis", "e_eck", "e_gipfel");
    @Override public String title() { return "TYRANNEN"; }
    @Override protected Array<StoryMission> liste() { Array<StoryMission> a = new Array<>(); for (StoryMission m : StorySystem.get(world).einsaetze) if (IDS.contains(m.id)) a.add(m); return a; }
    @Override protected String kopf() { return "HOCHSITZ, ZIELFERNROHR, GEDULD"; }
    @Override protected String zaehl() { return "TYRANNEN"; }
    @Override protected boolean ruf() { return false; }
}
