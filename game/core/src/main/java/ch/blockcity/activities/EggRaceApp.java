package ch.blockcity.activities;

import ch.blockcity.ui.Hud;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/** Ich lasse die Stadt hinter der Figur vorbeiziehen. Alle Höhen messe ich ab dem Trottoir. */
final class EggRaceApp extends PhoneApp {
    private static final int JUMP = 1, DUCK = 2, PAUSE = 3;
    private static final int INK = 0x192840, CREAM = 0xfff6db, YELLOW = 0xffc34b, RED_ORANGE = 0xf25742;
    private static final int PLAYER = 140, GAP = 420;
    private enum Mode { READY, RUN, BREAK, END }
    private Mode mode;
    private float distance, height, velocity, duck;
    private int jumps, score, best;
    private String counter, record;
    private final Section[] track = {new Section(), new Section(), new Section()};

    private static final class Section {
        int position, obstacle, taken;
        void place(int index) {
            position = 650 + GAP * index;
            obstacle = index == 0 ? 0 : index == 1 ? 1 : index == 2 ? 2
                    : com.badlogic.gdx.math.MathUtils.random(2);
            taken = 0;
        }
        float eggHeight(int slot) {
            if (slot == 0 || obstacle == 1) return 16;
            if (slot == 2) return obstacle == 2 ? 202 : 113;
            return obstacle == 2 ? 119 : 78;
        }
    }

    @Override public String title() { return "EGG RACE"; }

    @Override public void onOpen() {
        super.onOpen();
        mode = Mode.READY;
        distance = height = velocity = duck = 0;
        score = jumps = 0;
        for (int i = 0; i < track.length; i++) track[i].place(i);
        updateScore();
    }

    private void updateScore() {
        best = Math.max(best, score);
        record = "REKORD " + best;
        counter = "EIER " + score;
    }

    @Override protected void press(int id) {
        if (mode == Mode.END) onOpen();
        if (mode != Mode.RUN) {
            mode = Mode.RUN;
            return;
        }
        if (id == PAUSE) mode = Mode.BREAK;
        else if (id == DUCK) {
            duck = 0.67f;
            if (height > 0) velocity = -620;
        } else if (jumps < 2) {
            jumps++;
            duck = 0;
            velocity = 475;
        }
    }

    void step(float dt) {
        if (mode != Mode.RUN) return;
        distance += dt * Math.min(350, 235 + distance * 0.009f);
        duck = Math.max(0, duck - dt);
        velocity -= 1250 * dt;
        height += velocity * dt;
        if (height <= 0) {
            height = velocity = 0;
            jumps = 0;
        }
        float head = height + (duck > 0 ? 23 : 50);
        for (Section section : track) {
            float dx = section.position - distance - PLAYER;
            if (dx < -260) {
                section.place((section.position - 650) / GAP + track.length);
                continue;
            }
            boolean sign = section.obstacle == 1;
            if (Math.abs(dx) < (sign ? 53 : 35)
                    && (sign ? head > 32 && height < 74 : height < (section.obstacle == 2 ? 104 : 38))) {
                mode = Mode.END;
                return;
            }
            for (int i = 0; i < 4; i++) {
                if ((section.taken & (1 << i)) != 0 || Math.abs(dx + offset(i)) > 23) continue;
                float ey = section.eggHeight(i);
                if (ey + 10 >= height && ey - 10 <= head) {
                    section.taken |= 1 << i;
                    score += i == 2 && section.obstacle == 2 ? 5 : 1;
                    updateScore();
                }
            }
        }
    }

    private static int offset(int slot) { return slot == 0 ? -185 : (slot - 2) * 61; }

    private ShapeRenderer pen;
    private float left, ground, sx, sy;

    private void block(float x, float y, float w, float h, int rgb) {
        float x0 = Math.max(x, 0), x1 = Math.min(800, x + w);
        if (x1 <= x0) return;
        pen.setColor((rgb >> 16) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, 1);
        pen.rect(left + x0 * sx, ground + y * sy, (x1 - x0) * sx, h * sy);
    }

    private void egg(float x, float y, boolean brown) {
        int shell = brown ? 0xb46130 : 0xfffdf3;
        block(x-9,y-8,18,15,INK);
        block(x-6,y-11,12,22,INK);
        block(x-7,y-6,14,11,shell);
        block(x-4,y-9,8,18,shell);
        block(x-4,y+1,3,4,0xffdf90);
    }

    private void street() {
        block(0,0,800,300,0xffce93);
        block(604,165,72,72,CREAM);
        for (int i = 0; i < 12; i++) {
            float x = i * 76 - distance * 0.16f % 912;
            if (x < -76) x += 912;
            int roof = 72 + i * 47 % 109;
            block(x,0,69,roof,0xb68b90);
            block(x+8,roof,34,9,0xb68b90);
            for (int j = 28; j < roof-8; j += 25)
                for (int k = 9; k < 60; k += 21) block(x+k,j,9,12,0xffddaf);
        }
        block(0,0,800,44,0x566583);
        block(0,0,800,6,INK);
        block(0,-60,800,60,INK);
        block(0,-9,800,9,0x92a3b5);
        for (float x = -distance % 64; x < 800; x += 64) block(x,-9,3,9,INK);
        for (Section s : track) {
            float x = s.position - distance;
            if (s.obstacle == 1) {
                block(x-36,74,5,226,INK);
                block(x+31,74,5,226,INK);
                block(x-42,32,84,42,INK);
                block(x-38,36,76,34,RED_ORANGE);
                block(x-4,50,8,16,CREAM);
                for (int i=0; i<5; i++) block(x-15+i*3,53-i*3,30-i*6,3,CREAM);
            } else {
                int h = s.obstacle == 2 ? 104 : 38;
                block(x-24,0,48,h,INK);
                block(x-20,4,40,h-8,RED_ORANGE);
                for (int i=12; i<h-6; i+=25) block(x-20,i,40,8,CREAM);
            }
            for (int i=0; i<4; i++) if ((s.taken & (1 << i)) == 0)
                egg(x+offset(i),s.eggHeight(i),i==2 && s.obstacle==2);
        }
        float y = height;
        int stride = height > 0 ? 7 : (int)(distance/25)%2 == 0 ? 4 : -3;
        if (duck > 0) {
            block(119,y,35,10,INK);
            block(124,y+6,25,14,0x008b91);
            block(144,y+4,17,19,INK);
            block(151,y+8,10,8,CREAM);
        } else {
            block(131-stride,y,9,16,INK);
            block(142+stride,y,10,16,INK);
            block(128-stride,y,13,5,YELLOW);
            block(142+stride,y,13,5,YELLOW);
            block(128,y+14,23,20,0x00777f);
            block(120,y+18,10,12,INK);
            block(129,y+31,24,19,INK);
            block(136,y+33,17,12,CREAM);
            block(147,y+38,4,6,INK);
            block(127,y+46,31,5,YELLOW);
            block(130,y+51,18,4,YELLOW);
        }
    }

    @Override protected void draw(Hud hud, float x, float y, float w, float h, float m) {
        for (float dt = Math.min(0.1f, Gdx.graphics.getDeltaTime()); dt > 0; dt -= 1f/120)
            step(Math.min(dt, 1f/120));
        sx = w/800;
        sy = h/360;
        left = x;
        ground = y + 60*sy;
        boolean drawing = hud.batch.isDrawing();
        if (drawing) hud.batch.end();
        pen = hud.shapes;
        pen.begin(ShapeRenderer.ShapeType.Filled);
        street();
        block(0,249,800,51,INK);
        pen.end();
        if (drawing) hud.batch.begin();
        fit(hud,counter,x+m,y+h-13*sy,w*0.28f,1,GOLD,0);
        fit(hud,record,x+w/2,y+h-14*sy,w*0.35f,0.85f,WHITE,1);
        if (mode == Mode.RUN) {
            btn(hud,x+w*0.78f,y+h-51*sy,w*0.22f,51*sy,"PAUSE",0.8f,0.22f,0.31f,0.45f,PAUSE);
            btn(hud,x+w*0.74f,y,w*0.26f,60*sy,"DUCKEN",0.9f,0.03f,0.47f,0.49f,DUCK);
            fit(hud,"TIPPEN: SPRUNG   2X: DOPPELSPRUNG",x+m,y+36*sy,w*0.69f,0.75f,WHITE,0);
            region(x,y,w,h,JUMP);
        } else {
            hud.box(x+w*0.18f,y+h*0.31f,w*0.64f,h*0.42f,0.08f,0.13f,0.22f,0.96f);
            String label = mode == Mode.READY ? title() : mode == Mode.END ? "LAUF BEENDET" : "PAUSE";
            fit(hud,label,x+w/2,y+h*0.69f,w*0.58f,1.25f,GOLD,1);
            fit(hud,"WEISS +1   BRAUN +5",x+w/2,y+h*0.55f,w*0.58f,0.8f,WHITE,1);
            btn(hud,x+w*0.32f,y+h*0.33f,w*0.36f,h*0.15f,
                    mode == Mode.READY ? "START" : mode == Mode.END ? "NOCHMAL" : "WEITER",
                    0.85f,0.03f,0.47f,0.49f,JUMP);
        }
    }
}
