package ch.blockcity.audio;

/** Hilfsprogramm für scripts/build-web.sh: schreibt alle Klangnamen und ob sie als Schleife laufen. */
public final class KlangListe {
    private KlangListe() { }

    public static void main(String[] args) {
        for (Klaenge.Klang k : Klaenge.neu()) for (int v = 0; v < k.varianten; v++) System.out.println(k.datei(v) + " " + AudioSystem.VER + " " + (k.schleife ? "wav" : "mp3"));
        for (String m : Musik.NAMEN) System.out.println(m + " " + AudioSystem.VER + " mp3");
    }
}
