package ch.blockcity.activities.spiele;

/** EGG RACE: Ich lasse die Stadt hinter der Figur vorbeiziehen. Alle Höhen messe ich ab dem Trottoir in Strassenmass (3.6 pro Einheit). */
final class EggRace extends Spiel {
    static final int FIGUR = 140, GAP = 420;
    static final float M = 3.6f, BODEN = 60;
    float distance, height, velocity, duck;
    private int jumps, duckFinger = -1;
    final Section[] track = {new Section(), new Section(), new Section()};
    final float[] ducken = new float[4];

    final class Section {
        int position, obstacle, taken;
        void place(int index) {
            position = 650 + GAP * index;
            obstacle = index == 0 ? 0 : index == 1 ? 1 : index == 2 ? 2 : z.nextInt(3);
            taken = 0;
        }
        float eggHeight(int slot) {
            if (slot == 0 || obstacle == 1) return 16;
            if (slot == 2) return obstacle == 2 ? 202 : 113;
            return obstacle == 2 ? 119 : 78;
        }
    }

    @Override String id() { return "egg"; }
    @Override public String titel() { return "EGG RACE"; }
    @Override String[] anleitung() { return new String[]{"TIPPE FÜR EINEN SPRUNG, ZWEIMAL FÜR EINEN DOPPELSPRUNG.", "HALTE DUCKEN, WENN EIN SCHILD ÜBER DER STRASSE HÄNGT.", "WEISSE EIER GEBEN 1 PUNKT, BRAUNE GEBEN 5."}; }
    @Override boolean breit() { return true; }
    @Override void masse(float b) { super.masse(b); setze(ducken, b - 44, 1, 43, 17); }

    @Override void neu() {
        punkte = 0; aus = false; jumps = 0; duckFinger = -1;
        distance = height = velocity = duck = 0;
        for (int i = 0; i < track.length; i++) track[i].place(i);
    }

    @Override int stufe() { return 1 + (int) (distance / 4000); }
    float tempo() { return Math.min(390, 235 + distance * 0.009f); }

    void springe() {
        if (jumps >= 2) return;
        jumps++; duck = 0; duckFinger = -1; velocity = 475;
        ton("click", 0.4f, jumps == 1 ? 1f : 1.3f);
    }
    void ducke() { duck = 0.67f; if (height > 0) velocity = -620; }

    @Override void runter(float x, float y, int f) { if (drin(ducken, x, y)) { ducke(); duckFinger = f; } else springe(); }
    @Override void los(float x, float y, int f) { if (f == duckFinger) duckFinger = -1; }

    @Override void schritt(float dt) {
        distance += dt * tempo();
        duck = duckFinger >= 0 ? Math.max(duck - dt, 0.1f) : Math.max(0, duck - dt);
        velocity -= 1250 * dt;
        height += velocity * dt;
        if (height <= 0) { height = velocity = 0; jumps = 0; }
        float head = height + (duck > 0 ? 23 : 50);
        for (Section s : track) {
            float dx = s.position - distance - FIGUR;
            if (dx < -260) { s.place((s.position - 650) / GAP + track.length); continue; }
            boolean sign = s.obstacle == 1;
            if (Math.abs(dx) < (sign ? 53 : 35) && (sign ? head > 32 && height < 74 : height < (s.obstacle == 2 ? 104 : 38))) {
                vorbei(sign ? "IN DAS SCHILD GERANNT" : "ÜBER DIE KISTE GESTOLPERT"); ton("crash", 0.5f, 1.1f);
                return;
            }
            for (int i = 0; i < 4; i++) {
                if ((s.taken & (1 << i)) != 0 || Math.abs(dx + offset(i)) > 23) continue;
                float ey = s.eggHeight(i);
                if (ey + 10 < height || ey - 10 > head) continue;
                s.taken |= 1 << i;
                boolean braun = i == 2 && s.obstacle == 2;
                punkte += braun ? 5 : 1;
                ton("pickup", 0.35f, braun ? 1.4f : 1.1f);
            }
        }
    }

    static int offset(int slot) { return slot == 0 ? -185 : (slot - 2) * 61; }
}
