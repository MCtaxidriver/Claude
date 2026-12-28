package ch.blockcity.activities;

import ch.blockcity.GameWorld;
import ch.blockcity.anlass.Fasnacht;
import ch.blockcity.betrieb.Hinterzimmer;
import ch.blockcity.firma.Firma;
import ch.blockcity.missions.MissionSystem;
import ch.blockcity.nav.Navigator;
import ch.blockcity.story.StoryMission;
import ch.blockcity.story.StorySystem;
import ch.blockcity.ui.Icons;
import ch.blockcity.world.Adressen;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;

/** Was könnte ich jetzt tun? Zuerst das, was gerade läuft oder drängt, dann der nächste sinnvolle Schritt zum eigenen Geld und Vermögen, am Schluss Ausflüge. */
final class Ideen {
    static final class Idee { final String titel, text, knopf; final int bild, farbe; final Runnable tu; Idee(String titel, String text, String knopf, int bild, int farbe, Runnable tu) { this.titel = titel; this.text = text; this.knopf = knopf; this.bild = bild; this.farbe = farbe; this.tu = tu; } }
    private Ideen() { }

    static Array<Idee> liste(GameWorld w, Runnable zu) {
        Array<Idee> a = new Array<>(); MissionSystem ms = MissionSystem.get(w); StorySystem s = StorySystem.get(w); Hinterzimmer k = Hinterzimmer.get(w); Fasnacht f = Fasnacht.get(w); int geld = w.money;
        if (ms.active != null) a.add(new Idee(ms.active.title, "Läuft gerade: " + ms.active.objective, "WEITERSPIELEN", Icons.AUFTRAG, 0x2a7a4a, zu));
        if (k.kunde >= 0) a.add(new Idee("Der Kunde wartet", "Bring den Koffer zum goldenen Kreis.", "WEITER", Icons.FIRMA, 0x7a2a6a, zu));
        if (f.aktiv()) a.add(new Idee("Die Guggenmusik zieht durch die Stadt", "Lauf mit, spiel im Takt mit und kauf dir eine Maske. Mit Maske erkennt dich die Polizei nicht.", "HINGEHEN", Icons.ANLASS, 0xa03a80, () -> { zu.run(); f.fuehren(); }));
        if (ms.active == null) {
            StoryMission n = s.naechste(); if (n != null) a.add(new Idee(n.title, n.intro, "STARTEN", Icons.STORY, 0x8c2659, () -> { if (frei(w)) { zu.run(); s.starte(n, false); } }));
            if (k.mein && k.lager > 2) a.add(new Idee("Dein Keller ist voll", "Ware für CHF " + k.ware() + " wartet auf einen Kunden.", "VERKAUFEN", Icons.FIRMA, 0x7a2a6a, () -> PhoneHud.openApp("SCHWARZMARKT")));
            Firma e = Firma.get(w); if (e != null && e.meineFirmen() == 0 && e.bezahlbar()) a.add(new Idee("Gründe eine Firma", "Sie bringt vom ersten Tag an CHF 300 pro Minute, auch wenn du etwas anderes machst. Die Hälfte kann dir die Bank leihen.", "ANSCHAUEN", Icons.FIRMA, 0x2f62a8, () -> PhoneHud.openApp("FIRMA")));
            if (!k.mein && geld >= Hinterzimmer.KAUF) a.add(new Idee("Ein Keller mit Hinterausgang", "Fast echte Uhren bringen fast echtes Geld. Die Polizei findet das weniger lustig.", "ANSCHAUEN", Icons.FIRMA, 0x7a2a6a, () -> PhoneHud.openApp("SCHWARZMARKT")));
            for (StoryMission m : s.einsaetze) if (ch.blockcity.agent.TyrannenApp.IDS.contains(m.id) && !s.fertig(m) && s.agentOffen(m)) { a.add(new Idee(m.title, m.intro, "STARTEN", Icons.AIM, 0x7a3a14, () -> { if (frei(w)) { zu.run(); s.starte(m, false); } })); break; }
            a.add(new Idee("Schnell etwas verdienen", "Pakete, Taxi, Feuerwehr oder Polizei. Sechs Jobs, jeder dauert nur ein paar Minuten.", "JOBS ZEIGEN", Icons.TAXI, 0xc06a1c, () -> PhoneHud.openApp("AUFGABEN")));
        }
        int o = (int) (w.time / 240) % 3; Vector3 z = Adressen.get(w).ort(o); a.add(new Idee(Adressen.NAME[o], new String[]{"Eine Jacht vor dem Villenhügel. Mit Whirlpool, Jetski und einem Kapitän, der Feuerwerk liebt.", "Essen unter dem Meer, hinter Glas. Klopf an die Scheibe, dann kommt Herr Hugentobler.", "In der Stadt steht eine alte Telefonkabine. Wer das Passwort kennt, kommt hinein."}[o], "ROUTE ZEIGEN", Icons.ANLASS, 0x1f5a7a, () -> { zu.run(); Navigator.get(w).setWaypoint(z.x, z.z, Adressen.NAME[o]); }));
        int q = (int) (w.time / 200) % 4; a.add(new Idee(new String[]{"Spring vom Berg", "Umhauen erlaubt", "Ein Kreuz auf Papier", "Versteck dich als Bank"}[q], new String[]{"Im Wingsuit durch zehn Ringe. Das Katapult steht auf jedem Gipfel und auf dem Fernsehturm.", "Drei alte Häuser und eine schwere Kugel. Hol Schwung und lass es krachen.", "Eine Zeichnung ohne Namen. Erkennst du, wo der Schatz liegt?", "Drei Sucher, eine Minute. Wer sich nicht bewegt, wird nicht gefunden."}[q], "ANSCHAUEN", Icons.ABENTEUER + new int[]{4, 3, 6, 0}[q], new int[]{0xb8481c, 0x9a5a1c, 0x7a5a2c, 0x3a7a78}[q], () -> PhoneHud.openApp("ABENTEUER")));
        a.add(new Idee("Kran fahren", "Steig auf einen Hafenkran, pack die Container und belade das Schiff. Jeder Container bringt CHF 180.", "HINGEHEN", Icons.FIRMA, 0x2f62a8, () -> { zu.run(); var kr = ch.blockcity.verkehr.Hafenkran.get(w); Vector3 b = kr.ort(0); for (int i = 1; i < 3; i++) if (kr.ort(i).dst2(w.player.pos) < b.dst2(w.player.pos)) b = kr.ort(i); ch.blockcity.nav.Navigator.get(w).setWaypoint(b.x, b.z, "Hafenkran"); }));
        a.add(new Idee("Ein Dach suchen", "An jedem Haus ohne Lift hängt eine Leiter. Oben sieht die Stadt ganz anders aus.", "ALLES KLAR", Icons.IMMO, 0x3a7a78, zu));
        a.add(new Idee("Quer durch die Kurve", "Handbremse antippen, lenken, auf dem Gas bleiben. Wer lange quer fährt, bekommt am Schluss einen Schubs.", "ALLES KLAR", Icons.AUTO, 0xa8542a, zu)); return a;
    }
    private static boolean frei(GameWorld w) { if (w.wantedLevel > 0) { w.toast("Häng zuerst die Polizei ab.", 3); return false; } return !w.player.dead && w.city.fremd == null; }
}
