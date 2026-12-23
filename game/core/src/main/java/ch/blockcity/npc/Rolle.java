package ch.blockcity.npc;

/** Wer jemand ist. Davon hängen Kleidung, Tempo, Sprüche und Tagesablauf ab. Die Zahl sagt, wie viele Varianten ich höchstens baue. */
public enum Rolle {
    PASSANT(30), BUERO(12), JUGEND(12), SENIOR(12), KIND(14), TOURIST(8), JOGGER(10),
    BAU(7), POST(4), KOCH(5), PFLEGE(6), GAERTNER(4), VERKAUF(6),
    BAUER(8), WANDERER(10), STRAND(16),
    POLIZIST(8), RAEUBER(2), WACHE(4), HAEFTLING(4), SOLDAT(6);

    public final int varianten;
    Rolle(int n) { varianten = n; }

    public boolean kind() { return this == KIND; }
    /** Ist gerade bei der Arbeit und hält keinen Hund an der Leine. */
    public boolean arbeitet() { return this == BAU || this == POST || this == KOCH || this == PFLEGE || this == GAERTNER || this == VERKAUF || this == BAUER; }
}
