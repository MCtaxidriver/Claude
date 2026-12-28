package ch.blockcity.agent;

import ch.blockcity.story.StoryMission;
import ch.blockcity.story.StorySystem;
import com.badlogic.gdx.utils.Array;

/** Handy-App EINSÄTZE: von oben nach unten Schiene, Wasser und Luft. */
public final class EinsatzApp extends AgentApp {
    @Override public String title() { return "EINSÄTZE"; }
    @Override protected Array<StoryMission> liste() { Array<StoryMission> a = new Array<>(); for (StoryMission m : StorySystem.get(world).einsaetze) if (!TyrannenApp.IDS.contains(m.id) && !ch.blockcity.story.Coup.IDS.contains(m.id)) a.add(m); return a; }
    @Override protected String kopf() { return "SCHIENE, WASSER, LUFT"; }
    @Override protected String zaehl() { return "EINSÄTZEN"; }
    @Override protected boolean ruf() { return false; }
}
