package ch.blockcity.netz;

import ch.blockcity.GameWorld;
import ch.blockcity.combat.CombatUtil;
import ch.blockcity.combat.WeaponSystem;
import ch.blockcity.entity.Actor;
import ch.blockcity.entity.Car;
import ch.blockcity.entity.Character;
import ch.blockcity.entity.Player;
import ch.blockcity.entity.Vehicle;
import ch.blockcity.npc.Aussehen;
import ch.blockcity.npc.Pedestrian;
import ch.blockcity.npc.PedestrianSystem;
import ch.blockcity.npc.PickupSystem;
import ch.blockcity.npc.Rolle;
import ch.blockcity.police.Officer;
import ch.blockcity.vehicles.TrafficSystem;
import ch.blockcity.vehicles.VehicleFactory;
import ch.blockcity.vehicles.VehicleType;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntIntMap;
import com.badlogic.gdx.utils.IntMap;

/**
 * Eine gemeinsame Stadt ohne Zentralrechner. Jede Figur und jedes Auto gehört genau einem Gerät: dem, das sie erzeugt hat.
 * Dieses Gerät denkt für sie und schickt den anderen ihren Stand, sobald jemand in der Nähe ist. Die anderen zeichnen sie
 * als {@link Fremd} und melden Treffer zurück. Fährt der Besitzer weg, übergibt er sie dem Nächsten, der noch dort ist.
 */
public final class Umfeld {
    static final int TOT = 1, LIEGT = 2, SITZT = 4, ZIELT = 8, LUFT = 16, SCHLAEGT = 1024, NACH_VORN = 2048, SCHUSS = 4096, HAENDE = 8192, BEIDHAENDIG = 16384;
    /** So nahe muss ein Mitspieler sein, damit ich ihm jemanden zeige. */
    private static final float WEIT_LEUTE = 145, WEIT_AUTO = 265;
    private static final int LANG = 3400;

    private final GameWorld w;
    private final Netz n;
    private int zaehler, runde;
    private float takt, fragen;
    private final IntMap<Actor> meine = new IntMap<>();
    private final IntMap<Fremd> fremde = new IntMap<>();
    private final Array<Fremd> liste = new Array<>();
    /** Fremde Passanten, für Schirme, Hunde und Handys. */
    public final Array<Pedestrian> passanten = new Array<>();
    /** Nummern ohne Aussehen, nach denen ich frage. */
    private final IntIntMap unbekannt = new IntIntMap();
    /** Autos, die ich gerade übernommen habe, bis der Besitzer es weiss. */
    private final IntMap<Car> genommen = new IntMap<>();
    private final IntMap<Float> gesperrt = new IntMap<>();
    private final Array<Actor> gibAb = new Array<>();
    private final StringBuilder b = new StringBuilder(LANG + 200), weg = new StringBuilder();

    Umfeld(GameWorld w, Netz n) { this.w = w; this.n = n; }

    static int zahl(String[] p, int i) { return i < p.length ? Integer.parseInt(p[i]) : 0; }
    private static int schluessel(int wer, int nr) { return wer << 24 | nr & 0xffffff; }
    private boolean stadt() { return w.city.fremd == null; }
    /** Figur eines Mitspielers nach Nummer, null wenn ich sie nicht sehe. */
    Actor figur(int wer, int nr) { Fremd f = fremde.get(schluessel(wer, nr)); return f == null ? null : (Actor) f; }
    public int anzahl() { return liste.size; }
    public int gezeigt() { return meine.size; }

    // ---------------------------------------------------------------- Figur lesen

    static void leib(Character c, Spur s, String[] p) {
        s.stand(zahl(p, 1) / 20f, zahl(p, 2) / 20f, zahl(p, 3) / 20f, zahl(p, 4) / 500f, zahl(p, 5) / 10f, zahl(p, 6) / 10f);
        int m = zahl(p, 7);
        c.dead = (m & TOT) != 0; c.sitPose = (m & SITZT) != 0; c.onGround = (m & LUFT) == 0; c.faelltVor = (m & NACH_VORN) != 0; c.twoHanded = (m & BEIDHAENDIG) != 0;
        c.knockdownTimer = (m & LIEGT) != 0 ? .6f : 0;
        if ((m & SCHLAEGT) != 0 && c.punchTimer <= 0) c.punchTimer = .28f;
        if ((m & SCHUSS) != 0) c.recoilTimer = .14f;
        c.health = zahl(p, 8);
    }
    static void gehen(Character c, Spur s, float dt) {
        c.removed = false;
        s.ziehen(c, dt, 10);
        c.vel.set(s.tempo);
        float t = (float) Math.sqrt(c.vel.x * c.vel.x + c.vel.z * c.vel.z);
        if (t > .3f) c.walkPhase += t * dt * MathUtils.lerp(3.6f, 1.75f, MathUtils.clamp((t - 2.5f) / 3.5f, 0, 1)) / c.groesse;
        else c.walkPhase = MathUtils.lerp(c.walkPhase, MathUtils.round(c.walkPhase / MathUtils.PI) * MathUtils.PI, Math.min(1, 10 * dt));
    }

    /** Verletzt wird eine fremde Figur nur von dem, was dieses Gerät selber rechnet: von mir oder von meinen Leuten. */
    static boolean trifft(GameWorld w, Spur s, float menge, Actor quelle) {
        if (menge <= 0 || quelle == null || quelle instanceof Fremd || quelle instanceof Mitspieler) return false;
        boolean ich = quelle == w.player || quelle instanceof Vehicle v && v.driver == w.player;
        if (!ich && quelle instanceof Vehicle) return false;
        if (ich) s.vonMir += menge; else s.vonLeuten += menge;
        return true;
    }

    // ---------------------------------------------------------------- jedes Bild

    void update(float dt) {
        if (!stadt()) { if (liste.size > 0) leeren(); return; }
        for (int i = gibAb.size - 1; i >= 0; i--) { gibAb.get(i).removed = true; gibAb.removeIndex(i); }
        for (int i = liste.size - 1; i >= 0; i--) {
            Fremd f = liste.get(i);
            f.schritt(w, dt);
            if (f.spur().seit > 3.5f) entfernen(f);
        }
        for (IntMap.Entry<Float> e : gesperrt) { e.value -= dt; if (e.value <= 0) { gesperrt.remove(e.key); genommen.remove(e.key); break; } }
        rempeln();
        fragen -= dt;
        if (fragen <= 0 && unbekannt.size > 0) { fragen = .3f; fragen(); }
        takt -= dt;
        if (takt > 0) return;
        takt = .1f;
        melden();
        zeigen();
    }

    // ---------------------------------------------------------------- Zeigen, was mir gehört

    private Mitspieler naechster(float x, float z, float[] d2) {
        Mitspieler best = null; float bd = Float.MAX_VALUE;
        for (int i = 0; i < n.leute.size; i++) {
            Mitspieler m = n.leute.get(i);
            if (!m.welt.isEmpty() || m.seit > 6) continue;
            float dx = m.pos.x - x, dz = m.pos.z - z, d = dx * dx + dz * dz;
            if (d < bd) { bd = d; best = m; }
        }
        if (d2 != null) d2[0] = bd;
        return best;
    }
    private final float[] weit = new float[1];

    private void zeigen() {
        runde++;
        b.setLength(0); b.append("N|");
        float jetzt = runde * .1f;
        for (int i = 0; i < w.npcs.size; i++) {
            Character c = w.npcs.get(i);
            if (c instanceof Fremd || c instanceof Mitspieler || c instanceof ch.blockcity.world.Statist || c.removed || c.instance == null || c.vehicle != null) continue;
            if (naechster(c.pos.x, c.pos.z, weit) == null || weit[0] > WEIT_LEUTE * WEIT_LEUTE) continue;
            boolean neu = anmelden(c);
            float tempo = Math.abs(c.vel.x) + Math.abs(c.vel.z), alle = weit[0] > 90 * 90 ? .5f : weit[0] > 45 * 45 ? .2f : tempo < .2f && !c.dead && c.punchTimer <= 0 ? .3f : 0;
            if (!neu && jetzt - c.netzZeit < alle - .01f) continue;
            c.netzZeit = jetzt;
            anfang(c);
            Pedestrian q = c instanceof Pedestrian k ? k : null;
            int waffe = q == null ? WeaponSystem.waffeVon(c) : 0;
            int m = (c.dead ? TOT : 0) | (c.knockdownTimer > 0 ? LIEGT : 0) | (c.sitPose ? SITZT : 0) | (c.netzZielt() ? ZIELT : 0) | (c.onGround ? 0 : LUFT) | (c.punchTimer > 0 ? SCHLAEGT : 0) | (c.faelltVor ? NACH_VORN : 0)
                    | (c.recoilTimer > 0 ? SCHUSS : 0) | (c.twoHanded ? BEIDHAENDIG : 0) | (c instanceof ch.blockcity.innen.Insasse h && h.haendeOben() ? HAENDE : 0) | (q == null ? 0 : q.netzMerker());
            b.append(',').append(Math.round(c.vel.x * 10)).append(',').append(Math.round(c.vel.z * 10)).append(',').append(m).append(',').append(Math.round(c.health));
            if (q != null) b.append(',').append(q.netzZustand()).append(',').append(q.netzGeste()).append(',').append(q.accessory); else if (waffe != 0) b.append(',').append(waffe);
            voll();
        }
        for (int i = 0; i < w.vehicles.size; i++) {
            Vehicle v = w.vehicles.get(i);
            Car a = v instanceof Car c ? c : null;
            if (v instanceof Fremd || v instanceof Geist || v.removed || v.display || v.instance == null || v == w.player.vehicle || a == null && !v.benutzt || a != null && a.type == null) continue;
            if (naechster(v.pos.x, v.pos.z, weit) == null || weit[0] > WEIT_AUTO * WEIT_AUTO) continue;
            boolean neu = anmelden(v);
            float alle = Math.abs(v.speed) < .1f ? 1 : weit[0] > 140 * 140 ? .4f : weit[0] > 70 * 70 ? .2f : 0;
            if (!neu && jetzt - v.netzZeit < alle - .01f) continue;
            v.netzZeit = jetzt;
            anfang(v);
            boolean sirene = a != null && (a.sirenOn || v.police && v.driver != null && a.type.siren);
            int m = (v.driver != null ? 1 : 0) | (sirene ? 2 : 0) | (v.exploded ? 4 : 0) | (v.dead ? 8 : 0) | (a != null && a.hornTimer > .5f ? 16 : 0);
            b.append(',').append(Math.round(v.speed * 10)).append(',').append(m).append(',').append(Math.round(v.health));
            if (a != null && a.panzer()) b.append(',').append(Math.round(a.turmYaw * 500));
            voll();
        }
        if (b.length() > 2) n.sende(b.toString());
        // Was nicht mehr dabei war, ist weg oder für alle zu weit entfernt
        weg.setLength(0);
        for (IntMap.Entry<Actor> e : meine) if (e.value.netzRunde != runde) { weg.append(weg.length() == 0 ? "" : ",").append(e.key); e.value.netzNr = 0; wegListe.add(e.value); }
        if (wegListe.size == 0) return;
        for (String s : weg.toString().split(",")) meine.remove(Integer.parseInt(s));
        wegListe.clear();
        n.sende("U|" + weg);
    }
    private final Array<Actor> wegListe = new Array<>();

    /** true, wenn ich diese Figur gerade zum ersten Mal zeige. */
    private boolean anmelden(Actor a) {
        a.netzRunde = runde;
        if (a.netzNr != 0 && meine.get(a.netzNr) == a) return false;
        a.netzNr = zaehler = zaehler % 0xfffff0 + 1;
        meine.put(a.netzNr, a);
        n.sende(aussehen(a));
        return true;
    }
    private void anfang(Actor a) {
        if (b.length() > 2) b.append(';');
        float yaw = a.yaw % MathUtils.PI2;
        b.append(a.netzNr).append(',').append(Math.round(a.pos.x * 20)).append(',').append(Math.round(a.pos.y * 20)).append(',').append(Math.round(a.pos.z * 20)).append(',').append(Math.round(yaw * 500));
    }
    private void voll() { if (b.length() > LANG) { n.sende(b.toString()); b.setLength(0); b.append("N|"); } }

    private static int farbe(Actor a, String teil) {
        var m = a.instance.getMaterial(teil);
        ColorAttribute f = m == null ? null : (ColorAttribute) m.get(ColorAttribute.Diffuse);
        return f == null ? 0x808080ff : Color.rgba8888(f.color);
    }

    private String aussehen(Actor a) {
        String s = "A|" + a.netzNr + "|";
        if (a instanceof Car c) return s + "C|" + c.type.id + "|" + Color.rgba8888(c.lack()) + "|" + (c.police ? 1 : 0) + "|" + (meins(c) ? 1 : 0) + "|" + Math.round(c.maxHealth) + "|" + c.displayName.replace('|', ' ');
        if (a instanceof Vehicle v) return s + "V|" + w.models.nameVon(v.instance.model) + "|" + farbe(v, "paint") + "|" + v.length + "|" + v.width + "|" + v.displayName.replace('|', ' ');
        Character c = (Character) a;
        String plan = c.look != null ? c.look.plan() : "z:" + farbe(c, "shirt") + ":" + farbe(c, "pants") + ":" + farbe(c, "skin");
        if (c instanceof Pedestrian p) return s + "P|" + plan + "|" + p.rolle.ordinal() + "|" + p.dogType + "|" + (p.netzHandy() ? 1 : 0);
        if (c instanceof Officer o) return s + "O|" + plan + "|" + o.variant + "|" + (o.soldat ? 1 : 0);
        char art = c instanceof ch.blockcity.activities.Gangster ? 'G' : c instanceof ch.blockcity.minigames.Zombie ? 'Z' : c instanceof ch.blockcity.innen.Insasse ? 'H' : c instanceof ch.blockcity.story.Figur ? 'F' : 'M';
        return s + art + "|" + plan + "|" + Math.round(c.maxHealth);
    }

    /** Gekaufte Autos, Dienstwagen und Missionsautos nimmt mir niemand weg. */
    private boolean meins(Vehicle v) {
        ch.blockcity.economy.EconomySystem e = ch.blockcity.economy.EconomySystem.get(w);
        ch.blockcity.missions.MissionSystem ms = ch.blockcity.missions.MissionSystem.get(w);
        return v.dienst || v instanceof Car c && c.umlackiert || e != null && e.isMine(v) && !Gemeinsam.leihen() || ms != null && ms.active != null && ms.active.gehoert(v);
    }

    /** Treffer an fremden Figuren melden. */
    private void melden() {
        for (int i = 0; i < liste.size; i++) {
            Spur s = liste.get(i).spur();
            if (s.vonMir <= 0 && s.vonLeuten <= 0) continue;
            if (liste.get(i) instanceof Character c && c.knockdownTimer > .7f) s.umgehauen = true;
            n.sende("Y|" + s.wer + "|" + s.nr + "|" + Math.round(s.vonMir * 10) / 10f + "|" + Math.round(s.vonLeuten * 10) / 10f + "|" + (s.umgehauen ? 1 : 0));
            s.vonMir = s.vonLeuten = 0; s.umgehauen = false;
        }
    }

    private void fragen() {
        for (Mitspieler m : n.leute) {
            weg.setLength(0);
            for (IntIntMap.Entry e : unbekannt) if (e.key >>> 24 == m.nr && weg.length() < 1500) weg.append(weg.length() == 0 ? "" : ",").append(e.key & 0xffffff);
            if (weg.length() > 0) n.sende("Q|" + m.nr + "|" + weg);
        }
        unbekannt.clear();
    }

    // ---------------------------------------------------------------- Post

    void lies(Mitspieler m, String[] p) {
        int von = m.nr;
        switch (p[1]) {
            case "N" -> {
                if (!stadt()) return;
                for (String e : p[2].split(";")) {
                    if (e.isEmpty()) continue;
                    String[] q = e.split(",");
                    int k = schluessel(von, zahl(q, 0));
                    if (gesperrt.containsKey(k)) continue;
                    Fremd f = fremde.get(k);
                    if (f == null) unbekannt.put(k, 1);
                    else {
                        boolean neu = f.spur().neu;
                        f.setze(q);
                        if (neu && f instanceof FremdAuto a) doppelt(a, von);
                    }
                }
            }
            case "A" -> { if (stadt()) erscheinen(von, p); }
            case "U" -> { for (String s : p[2].split(",")) { Fremd f = fremde.get(schluessel(von, Integer.parseInt(s))); if (f != null) entfernen(f); } }
            case "Q" -> { if (zahl(p, 2) == n.ich) for (String s : p[3].split(",")) { Actor a = meine.get(Integer.parseInt(s)); if (a != null) { n.sende(aussehen(a)); a.netzZeit = -9; } } }
            case "Y" -> { if (zahl(p, 2) == n.ich) verletzt(m, meine.get(zahl(p, 3)), Netz.f(p[4]), Netz.f(p[5]), zahl(p, 6) == 1); }
            case "J" -> { if (zahl(p, 2) == n.ich) erlegt(fremde.get(schluessel(von, zahl(p, 3))), zahl(p, 4)); }
            case "UE" -> { if (zahl(p, 2) == n.ich) hergeben(m, zahl(p, 3)); }
            case "UN" -> { if (zahl(p, 2) == n.ich) zurueck(schluessel(von, zahl(p, 3))); }
            case "GI" -> { if (zahl(p, 2) == n.ich) { Fremd f = fremde.get(schluessel(von, zahl(p, 3))); if (f != null) uebernehmen(f); } }
            case "IM" -> { if (zahl(p, 2) == n.ich && meine.get(zahl(p, 3)) instanceof Car a && !a.dead) { a.setWorldVel(MathUtils.clamp(Netz.f(p[4]), -60, 60), MathUtils.clamp(Netz.f(p[5]), -60, 60)); a.netzZeit = -9; } }
            case "BD" -> { if (zahl(p, 2) == n.ich && meine.get(zahl(p, 3)) instanceof Pedestrian q) q.bedroht(m); }
            case "SP" -> { Fremd f = fremde.get(schluessel(von, zahl(p, 2))); if (f instanceof Character c) ch.blockcity.npc.Sprechblasen.sag(w, c, p[3], true); }
            default -> { }
        }
    }

    private void erscheinen(int von, String[] p) {
        int nr = zahl(p, 2), k = schluessel(von, nr);
        if (fremde.containsKey(k) || gesperrt.containsKey(k)) return;
        unbekannt.remove(k, 0);
        Spur s = new Spur(von, nr);
        Fremd f;
        switch (p[3]) {
            case "C" -> {
                VehicleType t = VehicleType.get(p[4]);
                if (t == null) t = VehicleType.get("sedan");
                FremdAuto a = new FremdAuto(w, s, t, new Color(Integer.parseInt(p[5])), p[6].equals("1"), p[7].equals("1"), p[9]);
                a.maxHealth = Netz.f(p[8]); f = a;
            }
            case "V" -> {
                if (!w.models.has(p[4])) return;
                f = new FremdGeraet(w, s, p[4], Integer.parseInt(p[5]), MathUtils.clamp(Netz.f(p[6]), 1, 40), MathUtils.clamp(Netz.f(p[7]), .5f, 40), p[8]);
            }
            case "P" -> f = new FremdPassant(w, s, Aussehen.nachPlan(w, p[4]), Rolle.values()[MathUtils.clamp(zahl(p, 5), 0, Rolle.values().length - 1)], MathUtils.clamp(zahl(p, 6), -1, 4), p[7].equals("1"));
            case "O" -> f = new FremdPolizist(w, s, Aussehen.nachPlan(w, p[4]), zahl(p, 5), p[6].equals("1"));
            default -> {
                Color[] c = null; Aussehen a = null;
                if (p[4].startsWith("z:")) { String[] q = p[4].split(":"); c = new Color[]{new Color(Integer.parseInt(q[1])), new Color(Integer.parseInt(q[2])), new Color(Integer.parseInt(q[3]))}; }
                else a = Aussehen.nachPlan(w, p[4]);
                f = new FremdMensch(w, s, p[3].charAt(0), a, c, Math.max(1, Netz.f(p[5])));
            }
        }
        // Erst mit dem ersten Stand weiss ich, wo er ist. Bis dahin liegt er ausser Sicht
        ((Actor) f).pos.set(0, -200, 0);
        fremde.put(k, f); liste.add(f);
        if (f instanceof Character c) w.npcs.add(c); else w.vehicles.add((Vehicle) f);
        if (f instanceof FremdPassant q) passanten.add(q);
    }

    /** Beide Städte stellen manche Autos gleich hin, zum Beispiel das Startauto. Dann behält sie, wer zuerst da war. */
    private void doppelt(FremdAuto f, int von) {
        if (von > n.ich) return;
        for (int i = 0; i < w.vehicles.size; i++)
            if (w.vehicles.get(i) instanceof Car a && !(a instanceof Fremd) && a.driver == null && a.type == f.type && !a.display && !meins(a) && Math.abs(a.pos.x - f.spur.ziel.x) < 2.5f && Math.abs(a.pos.z - f.spur.ziel.z) < 2.5f) a.removed = true;
    }

    private void entfernen(Fremd f) {
        Spur s = f.spur();
        fremde.remove(schluessel(s.wer, s.nr)); liste.removeValue(f, true);
        if (f instanceof Character c) { w.npcs.removeValue(c, true); if (f instanceof FremdPassant) passanten.removeValue((Pedestrian) f, true); }
        else w.vehicles.removeValue((Vehicle) f, true);
        ((Actor) f).removed = true;
    }
    void leeren() { while (liste.size > 0) entfernen(liste.peek()); unbekannt.clear(); genommen.clear(); gesperrt.clear(); }
    /** Alles vergessen, was ich gezeigt habe, zum Beispiel wenn ich wieder allein spiele. */
    void allein() { leeren(); for (IntMap.Entry<Actor> e : meine) e.value.netzNr = 0; meine.clear(); }

    // ---------------------------------------------------------------- Treffer

    private void verletzt(Mitspieler m, Actor a, float vonIhm, float vonLeuten, boolean um) {
        if (a == null || a.removed || a.dead) return;
        vonIhm = MathUtils.clamp(vonIhm, 0, 4000); vonLeuten = MathUtils.clamp(vonLeuten, 0, 400);
        Pedestrian q = a instanceof Pedestrian p ? p : null;
        int geld = 0;
        // Das Geld eines Opfers fällt dem Schützen vor die Füsse, nicht mir
        if (q != null) { geld = q.cash; q.cash = 0; }
        if (um && a instanceof Character c) c.knockdownTimer = Math.max(c.knockdownTimer, 1.6f);
        if (vonLeuten > 0) CombatUtil.applyDamage(w, a, vonLeuten, null);
        if (vonIhm > 0 && !a.dead) CombatUtil.applyDamage(w, a, vonIhm, m);
        a.netzZeit = -9;
        if (!a.dead) { if (q != null) q.cash = geld; return; }
        if (vonIhm > 0) n.sende("J|" + m.nr + "|" + a.netzNr + "|" + geld);
    }

    /** Ich habe jemanden ausgeschaltet, den ein anderes Gerät rechnet. Die Folgen trage ich. */
    private void erlegt(Fremd f, int geld) {
        if (f == null) return;
        Actor a = (Actor) f;
        a.dead = true;
        if (geld > 0 && geld < 100000) PickupSystem.spawn(w, "cash", a.pos.x + .4f, a.pos.z, geld);
        if (a instanceof Character) w.onActorKilled(a, w.player);
    }

    // ---------------------------------------------------------------- Autos wechseln den Besitzer

    /** Ich steige in ein fremdes Auto. Ab jetzt rechnet es mein Gerät. Gibt das eigene Auto zurück. */
    public Car nehmen(FremdAuto f) {
        Spur s = f.spur;
        Car c = zuMir(f);
        int k = schluessel(s.wer, s.nr);
        boolean jemand = f.driver != null;
        entfernen(f);
        gesperrt.put(k, 4f); genommen.put(k, c);
        n.sende("UE|" + s.wer + "|" + s.nr);
        if (jemand) { Character d = new Character(); d.pos.set(c.pos); w.onCarjack(c, d); }
        return c;
    }
    private Car zuMir(FremdAuto f) {
        Car c = VehicleFactory.create(w, f.type.id, f.pos.x, f.pos.z, f.yaw, new Color(f.lack));
        c.pos.set(f.pos); c.yaw = f.yaw; c.speed = f.speed; c.maxHealth = f.maxHealth; c.health = f.health; c.police = f.police; c.displayName = f.displayName; c.turmYaw = f.turmYaw;
        return c;
    }

    private void hergeben(Mitspieler m, int nr) {
        Actor a = meine.get(nr);
        if (!(a instanceof Car c) || c.removed || c.dead || c.driver == w.player || meins(c)) { n.sende("UN|" + m.nr + "|" + nr); return; }
        // Der alte Fahrer steigt im nächsten Schritt aus und sieht, wer es war
        if (c.driver != null) { c.driver.pos.set(c.pos); c.driver = m; }
        c.trafficOwned = false;
        gibAb.add(c);
        meine.remove(nr); c.netzNr = 0; c.display = true;
    }
    /** Der Besitzer sagt nein: entweder war jemand schneller oder das Auto ist gar nicht mehr da. */
    private void zurueck(int k) {
        Car c = genommen.remove(k);
        gesperrt.remove(k);
        if (c == null) return;
        if (w.player.vehicle == c) { w.player.exitVehicle(w); w.toast("Da war jemand schneller", 2.5f); }
        c.removed = true;
    }

    /** Ich räume etwas weg, das ein Mitspieler noch sieht. Dann soll er es weiterrechnen. */
    void abgeben(Actor a, float weitweg) {
        if (a.netzNr == 0 || a.dead || meine.get(a.netzNr) != a) return;
        Mitspieler m = naechster(a.pos.x, a.pos.z, weit);
        if (m == null || weit[0] > weitweg * weitweg) return;
        n.sende("GI|" + m.nr + "|" + a.netzNr);
        meine.remove(a.netzNr); a.netzNr = 0;
    }

    private void uebernehmen(Fremd f) {
        if (f.spur().neu) return;
        if (f instanceof FremdPassant p) {
            PedestrianSystem ps = w.system(PedestrianSystem.class);
            if (ps != null && !p.dead) ps.spawnAt(w, p.pos.x, p.pos.z, p.rolle).netzUebernehmen(p.look, p.pos, p.yaw);
        } else if (f instanceof FremdAuto a && !a.dead) {
            if (a.display) { entfernen(f); return; } // sein gekauftes Auto nimmt er mit, sonst könnte ich es behalten
            boolean fuhr = a.driver != null && !a.police;
            if (a.police && a.driver != null) { entfernen(f); return; } // Streifen gehören zu dem, den sie jagen
            Car c = zuMir(a);
            c.trafficOwned = !a.display;
            TrafficSystem ts = w.system(TrafficSystem.class);
            if (fuhr && ts != null) ts.einsteigen(w, c);
        }
        entfernen(f);
    }

    /** Ein Mitspieler ist gegangen. Wer am nächsten steht, übernimmt seine Leute, damit niemand vor meinen Augen verschwindet. */
    void erben(int wer) {
        for (int i = liste.size - 1; i >= 0; i--) {
            Fremd f = liste.get(i);
            if (f.spur().wer != wer) continue;
            Actor a = (Actor) f;
            float ich = meinAbstand2(a), d = naechsterAusser(a, wer);
            if (ich < 170 * 170 && ich <= d && !(f instanceof FremdPolizist) && !(f instanceof FremdMensch)) uebernehmen(f); else entfernen(f);
        }
    }
    private float meinAbstand2(Actor a) { float dx = a.pos.x - w.player.pos.x, dz = a.pos.z - w.player.pos.z; return dx * dx + dz * dz; }
    private float naechsterAusser(Actor a, int wer) {
        float bd = Float.MAX_VALUE;
        for (Mitspieler m : n.leute) if (m.nr != wer && m.welt.isEmpty()) { float dx = m.pos.x - a.pos.x, dz = m.pos.z - a.pos.z; bd = Math.min(bd, dx * dx + dz * dz); }
        return bd;
    }

    // ---------------------------------------------------------------- Blech

    /** Mein Auto hat ein fremdes gerammt. Dort soll es genauso wegrutschen. */
    public void gestossen(FremdAuto f) {
        if (f.spur.frei > .1f) return;
        f.spur.frei = .3f;
        n.sende("IM|" + f.spur.wer + "|" + f.spur.nr + "|" + Math.round(f.worldVx() * 10) / 10f + "|" + Math.round(f.worldVz() * 10) / 10f);
    }

    private final Car stoss = new Car();
    /** Zwei Spieler stossen zusammen. Jeder rechnet nur, was mit seinem eigenen Auto passiert. */
    private void rempeln() {
        Player p = w.player;
        if (!(p.vehicle instanceof Car ich) || w.paused) return;
        for (Mitspieler m : n.leute) {
            Geist g = m.geist;
            if (g == null || !g.art.startsWith("t:") || !w.vehicles.contains(g, true) || Math.abs(g.pos.y - ich.pos.y) > 2.2f) continue;
            float dx = g.pos.x - ich.pos.x, dz = g.pos.z - ich.pos.z, r = (g.length + ich.length) * .5f + .5f;
            if (dx * dx + dz * dz > r * r) continue;
            stoss.pos.set(g.pos); stoss.yaw = g.yaw; stoss.length = g.length; stoss.width = g.width; stoss.mass = g.length * 330; stoss.health = stoss.maxHealth = 1e6f; stoss.dead = false;
            stoss.setWorldVel(g.zielVel.x, g.zielVel.z);
            float wucht = Car.collide(ich, stoss);
            if (wucht > 4) ch.blockcity.audio.AudioSystem.playAt("crash", ich.pos, Math.min(1, wucht * .06f));
        }
    }
}
