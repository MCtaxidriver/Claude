package ch.blockcity.city;

import static ch.blockcity.city.CityMap.*;

/**
 * Alles, was auf dem Boden steht: Möbel, Brunnen, Kioske, Zäune und Laternen. Der Renderer zeichnet daraus Chunk für Chunk,
 * {@link Koerper} macht die festen Teile fest.
 */
public final class Strassenbild {
    private static final int BL = 9, BO = 6; // wie CityGenerator.BLOCK / BORDER
    private final CityMap city;
    private final Stift s;
    private final InselBauten inseln;
    private final float[] mob = new float[4];

    public Strassenbild(CityMap city, Stift s) { this.city = city; this.s = s; inseln = new InselBauten(s); }

    private static float hash(int a, int b, int s) { return Mobiliar.hash(a, b, s); }
    private void farbe(float r, float g, float b, float a) { s.farbe(r, g, b); }
    private void col(float r, float g, float b) { s.farbe(r, g, b); }
    private void box(float cx, float cy, float cz, float w, float h, float d) { s.box(cx, cy, cz, w, h, d); }
    private void box(float cx, float cy, float cz, float w, float h, float d, float r, float g, float b) { s.farbe(r, g, b); s.box(cx, cy, cz, w, h, d); }
    private void flat(float x0, float z0, float x1, float z1, float y) { s.flat(x0, z0, x1, z1, y); }

    /** Grosse Dinge auf den neuen Inseln, die auch aus der Ferne sichtbar sind. */
    public void fern(int x, int z) { inseln.boden(city, x, z, false); }

    /** Möbel, Mauern und Zeichen einer Zelle. */
    public void zelle(int x, int z) {
        s.art(Stift.LEICHT);
        byte t = city.tiles[idx(x, z)];
        float wx = x * CELL, wz = z * CELL;
        if (t==PARK && x>520 && city.tile(x-1,z)==GRASS && city.tile(x,z-1)==GRASS) {
            box(wx+4,.62f,wz+.44f,7.9f,1.24f,.82f,.18f,.43f,.17f);
        }
        if (x>=512 || z>=512) inseln.boden(city,x,z,true);
        if (t==PLAZA && z==238 && x>=615 && x<684) {
            if (x%4==0 && city.tile(x,z+1)==WATER) {
                bench(wx+4,wz+4,true);
                box(wx+1,2.5f,wz+6,.24f,5,.24f,.15f,.2f,.25f);
                box(wx+1,5.2f,wz+6,.8f,.65f,.8f,1,.85f,.45f);
            }
            if (city.tile(x,z+1)==WATER) box(wx+4,.32f,wz+7.7f,8,.56f,.5f,.78f,.7f,.59f);
        }
        if (t==PLAZA && x>=726 && x<=732 && z>=363 && z<=371) {
            if (x==727 && z%3==0) bench(wx+4,wz+4,false);
            if (x==729 && z==368) {
                for (int i=-1;i<=1;i+=2) for (int j=-1;j<=1;j+=2)
                    box(wx+4+i*3,2,wz+4+j*3,.36f,4,.36f,.38f,.25f,.16f);
                box(wx+4,4.1f,wz+4,8,.4f,8,.65f,.27f,.18f);
                box(wx+4,4.55f,wz+4,6,.5f,6,.74f,.34f,.2f);
                bench(wx+4,wz+4,false);
            }
            if (x==732) box(wx+7.5f,.56f,wz+4,.42f,1.1f,8,.49f,.33f,.21f);
        }
        if (t==PLAZA && z>520 && city.district[idx(x,z)]==D_INDUSTRIAL && city.tile(x,z+1)==SIDEWALK) {
            col(.94f,.91f,.73f);
            for (int i=0;i<2;i++) flat(wx+4*i,wz+1,wx+4*i+.15f,wz+6,.076f);
        }
        if (t == GRASS && ch.blockcity.ui.Settings.quality > 0 && !ch.blockcity.world.Winter.an()) wiese(x, z, wx, wz);
        switch (t) {
            case HOF: {
                s.art(Stift.FEST);
                for (int k=0;k<4;k++) {
                    int dx=k==0 ? -1 : k==1 ? 1 : 0, dz=k==2 ? -1 : k==3 ? 1 : 0;
                    if (!city.hofMauer(x+dx,z+dz)) continue;
                    float mx=wx+4+dx*3.87f, mz=wz+4+dz*3.87f;
                    box(mx,.5f,mz,dx==0?7.98f:.24f,1,dz==0?7.98f:.24f,.32f,.37f,.42f);
                    box(mx,1.07f,mz,dx==0?8:.26f,.15f,dz==0?8:.26f,.78f,.8f,.79f);
                }
                break;
            }
            case EINFAHRT: {
                if (city.tile(x,z+1)==ROAD && city.tile(x-1,z)!=EINFAHRT) {
                    box(wx+2,1.85f,wz+1,.21f,3.7f,.21f,.2f,.22f,.26f);
                    box(wx+2,3.45f,wz+1,2.6f,1.35f,.25f,.17f,.23f,.33f);
                    for (int i=0;i<3;i++) box(wx+1.27f+i*.73f,3.45f,wz+1.15f,.6f,.82f,.1f,1,.43f+i*.2f,.11f);
                }
                if (city.tile(x-1,z)!=EINFAHRT || city.tile(x+1,z)!=EINFAHRT) {
                    float px=wx+(city.tile(x-1,z)!=EINFAHRT?1:7);
                    box(px,.65f,wz+4,.44f,1.3f,.44f,.25f,.29f,.35f);
                    box(px,1.14f,wz+4,.46f,.2f,.46f,1f,.72f,.16f);
                    col(.96f,.91f,.71f);
                    flat(px-.08f,wz+.4f,px+.08f,wz+3,.074f);
                }
                break;
            }
            case SIDEWALK: {
                mobiliar(x, z);
                break;
            }
            case ROAD: {
                boolean hr = city.tile(x - 1, z) == ROAD && city.tile(x + 1, z) == ROAD && city.tile(x, z - 1) != ROAD && city.tile(x, z + 1) != ROAD;
                boolean vr = city.tile(x, z - 1) == ROAD && city.tile(x, z + 1) == ROAD && city.tile(x - 1, z) != ROAD && city.tile(x + 1, z) != ROAD;
                farbe(0.9f, 0.9f, 0.9f, 1);
                if (hr) {
                    boolean l = isIntersection(x - 1, z), r = isIntersection(x + 1, z);
                    if (l || r) for (int k = 0; k < 7; k++) {
                        float zz = wz + 0.7f + k * 1.1f;
                        if (l) flat(wx + 0.5f, zz, wx + 3.3f, zz + 0.55f, 0.03f);
                        if (r) flat(wx + 4.7f, zz, wx + 7.5f, zz + 0.55f, 0.03f);
                    }
                } else if (vr) {
                    boolean l = isIntersection(x, z - 1), r = isIntersection(x, z + 1);
                    if (l || r) for (int k = 0; k < 7; k++) {
                        float xx = wx + 0.7f + k * 1.1f;
                        if (l) flat(xx, wz + 0.5f, xx + 0.55f, wz + 3.3f, 0.03f);
                        if (r) flat(xx, wz + 4.7f, xx + 0.55f, wz + 7.5f, 0.03f);
                    }
                }
                if (isIntersection(x, z)) {
                    for (int dx = -1; dx <= 1; dx += 2)
                        for (int dz = -1; dz <= 1; dz += 2) {
                            if (!ampel(x, z, dx, dz)) continue;
                            float px = dx > 0 ? wx + CELL + 0.6f : wx - 0.6f, pz = dz > 0 ? wz + CELL + 0.6f : wz - 0.6f;
                            box(px, 2.6f, pz, 0.25f, 5.2f, 0.25f, 0.25f, 0.27f, 0.3f);
                            box(px - dx * 0.35f, 4.8f, pz - dz * 0.35f, 0.5f, 1.3f, 0.5f, 0.08f, 0.08f, 0.09f);
                        }
                }
                break;
            }
            case PLAZA: {
                if (city.umgefahren(x, z)) break;
                if (city.tile(x, z - 1) == PARK && hash(x, z, 12) > 0.5f) bench(wx + 4, wz + 1.5f, true);
                else if (city.tile(x, z + 1) == PARK && hash(x, z, 13) > 0.5f) bench(wx + 4, wz + 6.5f, true);
                break;
            }
            case PARK: {
                float h = hash(x, z, 14);
                s.art(Stift.WEICH);
                if (h < 0.07f) bush(wx + 2 + h * 40, wz + 3 + h * 30, h * 9);
                else if (h > 0.97f) { // Blumenbeet
                    box(wx + 4, 0.2f, wz + 4, 3f, 0.4f, 3f, 0.9f, 0.3f + h * 0.2f, 0.4f);
                }
                break;
            }
            case LOT: {
                if (city.district[idx(x, z)] != D_INDUSTRIAL && hash(x, z, 15) < 0.3f)
                    bush(wx + 1.5f + hash(x, z, 16) * 5, wz + 1.5f + hash(x, z, 17) * 5, hash(x, z, 18));
                break;
            }
            case RUNWAY: if (x < 512 && z < 512) piste(x, z); break;
            case ROLLWEG: if (x < 512 && z < 512) {
                boolean q = city.tile(x - 1, z) != ROLLWEG && city.tile(x + 1, z) != ROLLWEG;
                farbe(.95f, .75f, .15f, 1);
                if (q) flat(wx + 3.85f, wz, wx + 4.15f, wz + CELL, .05f); else if (city.tile(x, z - 1) != ROLLWEG && city.tile(x, z + 1) != ROLLWEG) flat(wx, wz + 3.85f, wx + CELL, wz + 4.15f, .05f);
                break;
            } break;
            case TREE: s.baum(x, z); break;
            case BEACH: {
                float h = hash(x, z, 19);
                {
                    if (h < 0.035f) palm(wx + 1 + h * 100, wz + 1 + hash(x, z, 20) * 6, h);
                    else if (h < 0.06f && !city.umgefahren(x, z) && city.tile(x + 1, z) == BEACH && city.tile(x, z + 1) == BEACH && city.tile(x + 1, z + 1) == BEACH) umbrella(wx + 1 + hash(x, z, 21) * 6, wz + 1 + hash(x, z, 22) * 6, h);
                }
                break;
            }
            default: break;
        }
    }

    /** Brunnen, Haltestellen, Kioske und Blumenbeete. */
    public void extra(int x, int z) {
        s.art(Stift.LEICHT);
        byte t = city.tiles[idx(x, z)];
        float wx = x * CELL, wz = z * CELL;
        if (t == PLAZA && city.district[idx(x, z)] == D_PARK && city.tile(x - 1, z) == PLAZA && city.tile(x + 1, z) == PLAZA
                && city.tile(x, z - 1) == PLAZA && city.tile(x, z + 1) == PLAZA) {
            float fx = wx + 4, fz = wz + 4;
            s.art(Stift.FEST);
            box(fx, 0.3f, fz, 6.4f, 0.6f, 6.4f, 0.72f, 0.72f, 0.74f);
            box(fx, 0.55f, fz, 5.4f, 0.12f, 5.4f, 0.25f, 0.55f, 0.85f);
            box(fx, 1.2f, fz, 0.9f, 2.4f, 0.9f, 0.8f, 0.8f, 0.82f);
            box(fx, 2.5f, fz, 2.6f, 0.25f, 2.6f, 0.75f, 0.75f, 0.78f);
            box(fx, 3.0f, fz, 0.35f, 1.0f, 0.35f, 0.6f, 0.82f, 0.95f);
            return;
        }
        if (t == PARK && ch.blockcity.ui.Settings.quality > 0 && hash(x, z, 70) > 0.9f) { // bunte Blumenbeete (nicht auf Niedrig)
            s.art(Stift.WEICH);
            float[][] pal = {{0.95f, 0.25f, 0.3f}, {0.98f, 0.8f, 0.2f}, {0.85f, 0.35f, 0.8f}, {1f, 1f, 1f}};
            for (int k = 0; k < 4; k++) {
                float[] q = pal[(int) (hash(x, z, 71 + k) * 4) % 4];
                if (Mobiliar.vorTuer(city, wx + 2.2f + (k % 2) * 3.4f, wz + 2.2f + (k / 2) * 3.4f, .8f)) continue;
                box(wx + 2.2f + (k % 2) * 3.4f, 0.25f, wz + 2.2f + (k / 2) * 3.4f, 1.6f, 0.5f, 1.6f, q[0], q[1], q[2]);
            }
            return;
        }
        if (t == SIDEWALK) {
            int art = Mobiliar.art(city, x, z, mob);
            if (art != Mobiliar.HALTESTELLE && art != Mobiliar.KIOSK) return;
            float zc = mob[1], sg = mob[3];
            s.art(Stift.FEST);
            if (art == Mobiliar.HALTESTELLE) { // Bushaltestelle
                box(wx + 4, 2.7f, zc, 4.4f, 0.2f, 1.5f, 0.15f, 0.45f, 0.8f);
                box(wx + 2.0f, 1.3f, zc, 0.15f, 2.6f, 0.15f, 0.3f, 0.3f, 0.34f);
                box(wx + 6.0f, 1.3f, zc, 0.15f, 2.6f, 0.15f, 0.3f, 0.3f, 0.34f);
                box(wx + 4, 1.5f, zc - sg * 0.6f, 4.2f, 2.4f, 0.1f, 0.7f, 0.85f, 0.95f);
                box(wx + 4, 0.6f, zc, 3f, 0.12f, 0.6f, 0.5f, 0.33f, 0.18f);
                box(wx + 6.4f, 3.2f, zc + sg * 0.9f, 0.9f, 0.9f, 0.1f, 0.95f, 0.8f, 0.1f);
            } else { // Kiosk
                float[][] pal = {{0.85f, 0.25f, 0.2f}, {0.2f, 0.6f, 0.4f}, {0.25f, 0.5f, 0.85f}};
                float[] q = pal[(int) (hash(x, z, 73) * 3) % 3];
                box(wx + 4, 1.2f, zc, 2.6f, 2.4f, 2f, q[0], q[1], q[2]);
                box(wx + 4, 2.6f, zc, 3.2f, 0.3f, 2.6f, 0.95f, 0.95f, 0.9f);
                box(wx + 4, 1.5f, zc - sg * 1.02f, 1.8f, 0.9f, 0.08f, 0.15f, 0.2f, 0.3f);
                box(wx + 4, 0.95f, zc - sg * 1.1f, 2.2f, 0.12f, 0.35f, 0.5f, 0.33f, 0.18f);
            }
        }
    }

    private void mobiliar(int x, int z) {
        int art = Mobiliar.art(city, x, z, mob);
        if (art == Mobiliar.NICHTS) return;
        float px = mob[0], pz = mob[1], dx = mob[2], dz = mob[3];
        boolean alongX = dz != 0;
        switch (art) {
            case Mobiliar.LATERNE: box(px, 3.1f, pz, .2f, 6.2f, .2f, .18f, .18f, .2f); break;
            case Mobiliar.BANK: bank(px, pz, dx, dz); break;
            case Mobiliar.KUEBEL: {
                float h = hash(x, z, 8);
                box(px, .4f, pz, 1.1f, .8f, 1.1f, .5f, .47f, .43f);
                box(px, 1.15f, pz, 1.2f + h * .3f, .8f, 1.2f + h * .3f, .2f, .46f + h * .15f, .2f);
                if (h > .35f && ch.blockcity.ui.Settings.quality > 0) for (int k = 0; k < 4; k++) { float q = hash(x + k, z, 9); box(px + (k % 2 - .5f) * .7f, 1.6f + h * .1f, pz + (k / 2 - .5f) * .7f, .3f, .22f, .3f, .95f, .35f + q * .55f, .3f + hash(z, x + k, 9) * .6f); }
                break;
            }
            case Mobiliar.VELO: // Veloständer
                for (int k = -1; k <= 1; k++) box(px + (alongX ? k * .8f : 0), .55f, pz + (alongX ? 0 : k * .8f), alongX ? .08f : 1f, .85f, alongX ? 1f : .08f, .6f, .63f, .67f);
                break;
            case Mobiliar.HYDRANT:
                box(px, .5f, pz, .34f, .8f, .34f, .82f, .16f, .12f);
                box(px, .75f, pz, alongX ? .62f : .26f, .2f, alongX ? .26f : .62f, .92f, .9f, .85f);
                break;
            default: break;
        }
    }

    /** Sitzbank mit der Lehne von der Strasse weg. */
    private void bank(float x, float z, float dx, float dz) {
        boolean q = dz != 0;
        float w = q ? 1.9f : .55f, d = q ? .55f : 1.9f;
        box(x, .65f, z, w, .12f, d, .5f, .33f, .18f);
        box(x - dx * .22f, 1f, z - dz * .22f, q ? w : .1f, .5f, q ? .1f : d);
        for (int k = -1; k <= 1; k += 2) box(x + (q ? k * .8f : 0), .35f, z + (q ? 0 : k * .8f), q ? .1f : w, .5f, q ? d : .1f);
    }

    private void bench(float x, float z, boolean alongX) {
        float w = alongX ? 1.9f : 0.55f, d = alongX ? 0.55f : 1.9f;
        box(x, 0.65f, z, w, 0.12f, d, 0.5f, 0.33f, 0.18f);
        if (alongX) { box(x, 1.0f, z + (z % CELL > 4 ? 0.22f : -0.22f), w, 0.5f, 0.1f); box(x - 0.8f, 0.3f, z, 0.1f, 0.6f, d); box(x + 0.8f, 0.3f, z, 0.1f, 0.6f, d); }
        else { box(x + (x % CELL > 4 ? 0.22f : -0.22f), 1.0f, z, 0.1f, 0.5f, d); box(x, 0.3f, z - 0.8f, w, 0.6f, 0.1f); box(x, 0.3f, z + 0.8f, w, 0.6f, 0.1f); }
    }

    /** Blumen und hohes Gras auf der Wiese, in Gruppen statt gleichmässig verstreut. */
    private void wiese(int x, int z, float wx, float wz) {
        float h = hash(x, z, 81), gruppe = hash(x >> 2, z >> 2, 82); byte d = city.district[idx(x, z)]; if (d == D_DESERT || d >= D_ACKER || h > (gruppe < .35f ? .75f : .12f)) return;
        s.art(Stift.WEICH); int n = 2 + (int) (hash(x, z, 83) * 4); float f = hash(x >> 2, z >> 2, 84);
        for (int k = 0; k < n; k++) {
            float px = wx + .6f + hash(x + k, z, 85) * 6.8f, pz = wz + .6f + hash(x, z + k, 86) * 6.8f, g = hash(x + k, z + k, 87); if (!Mobiliar.frei(city, px, pz, .4f)) continue;
            if (g < .35f) { box(px, .22f, pz, .5f, .44f, .5f, .36f, .62f, .24f); continue; } box(px, .2f, pz, .1f, .4f, .1f, .3f, .55f, .22f); if (f < .3f) box(px, .47f, pz, .26f, .18f, .26f, .98f, .82f, .2f); else if (f < .55f) box(px, .47f, pz, .26f, .18f, .26f, .9f, .25f, .22f); else if (f < .8f) box(px, .47f, pz, .26f, .18f, .26f, .98f, .98f, .95f); else box(px, .47f, pz, .26f, .18f, .26f, .68f, .45f, .88f);
        }
    }

    private void bush(float x, float z, float h) {
        if (!Mobiliar.frei(city, x, z, .9f)) return;
        s.art(Stift.WEICH);
        float g = 1.3f + (h % 1) * 0.9f;
        box(x, g * 0.45f + 0.1f, z, g, g * 0.9f, g, 0.15f + (h % 0.3f) * 0.2f, 0.45f + (h % 0.5f) * 0.2f, 0.18f);
    }

    public void palm(float x, float z, float h) {
        box(x, 3.4f, z, 0.55f, 6.8f, 0.55f, 0.5f, 0.38f, 0.22f);
        col(0.2f, 0.55f, 0.2f);
        box(x, 7.1f, z, 5.6f, 0.25f, 1.3f);
        box(x, 7.25f, z, 1.3f, 0.25f, 5.6f);
        box(x, 6.8f, z, 0.9f, 0.7f, 0.9f, 0.35f, 0.25f, 0.12f);
    }

    private void umbrella(float x, float z, float h) {
        box(x, 1.4f, z, 0.14f, 2.8f, 0.14f, 0.85f, 0.85f, 0.85f);
        float[][] pal = {{0.9f, 0.2f, 0.2f}, {0.2f, 0.5f, 0.9f}, {0.95f, 0.8f, 0.2f}, {0.2f, 0.75f, 0.5f}};
        float[] q = pal[(int) (h * 1000) % 4];
        box(x, 2.85f, z, 3.2f, 0.18f, 3.2f, q[0], q[1], q[2]);
        box(x, 3.05f, z, 1.8f, 0.18f, 1.8f, q[0] * 0.9f, q[1] * 0.9f, q[2] * 0.9f);
        box(x + 2.8f, 0.07f, z + 1.4f, 1.3f, 0.06f, 2.2f, 1f, 1f, 0.95f);
    }

    /** Gartenzaun rund um ein Vorstadthaus, mit einem offenen Gartentor vor der Haustür. */
    public void zaun(CityMap.Building bd, ch.blockcity.innen.Tuer tuer) {
        if (city.tile(bd.x0 - 1, bd.z0) != LOT && city.tile(bd.x1, bd.z0) != LOT && city.tile(bd.x0, bd.z0 - 1) != LOT && city.tile(bd.x0, bd.z1) != LOT) return;
        s.art(Stift.LEICHT);
        float bx0 = ((bd.x0 - 1) / BL * BL + BO + 1 + 1) * CELL; // Innenflaeche des Blocks
        int ix = BO + 1 + 1 + ((bd.x0 - BO - 2) / BL) * BL, iz = BO + 1 + 1 + ((bd.z0 - BO - 2) / BL) * BL;
        float ax = ix * CELL, az = iz * CELL, bx = ax + 6 * CELL, bz = az + 6 * CELL;
        float fx0 = Math.max(ax, bd.x0 * CELL - 4), fx1 = Math.min(bx, bd.x1 * CELL + 4);
        float fz0 = Math.max(az, bd.z0 * CELL - 4), fz1 = Math.min(bz, bd.z1 * CELL + 4);
        col(0.92f, 0.9f, 0.85f);
        latten(tuer, fx0, fx1, fz1 - 0.1f, true);
        latten(tuer, fx0, fx1, fz0 + 0.1f, true);
        latten(tuer, fz0, fz1, fx0 + 0.1f, false);
        latten(tuer, fz0, fz1, fx1 - 0.1f, false);
    }

    /** Markierung der alten Landebahnen: Mittellinie, Rand und Schwellen. */
    private void piste(int x, int z) {
        float wx = x * CELL, wz = z * CELL;
        boolean nord = city.tile(x, z - 1) != RUNWAY, sued = city.tile(x, z + 1) != RUNWAY;
        farbe(.93f, .93f, .9f, 1);
        if (nord) flat(wx, wz + .6f, wx + CELL, wz + 1f, .05f);
        if (sued) flat(wx, wz + CELL - 1f, wx + CELL, wz + CELL - .6f, .05f);
        boolean west = city.tile(x - 2, z) != RUNWAY, ost = city.tile(x + 2, z) != RUNWAY;
        if (west || ost) {
            for (int k = 0; k < 3; k++) flat(wx, wz + 1.6f + k * 2f, wx + CELL, wz + 2.6f + k * 2f, .051f);
        } else if ((x & 3) < 2 && city.tile(x, z - 2) == RUNWAY && city.tile(x, z + 2) == RUNWAY) flat(wx, wz + 3.7f, wx + CELL, wz + 4.3f, .05f);
    }

    /** Steht an dieser Ecke der Kreuzung eine Ampel? Auf der Fahrbahn einer schrägen Strasse lasse ich sie weg. */
    public boolean ampel(int x, int z, int dx, int dz) {
        if (city.tile(x + dx, z + dz) != SIDEWALK) return false;
        return city.roads == null || !city.roads.andereFahrbahn(-1, dx > 0 ? (x + 1) * CELL + .6f : x * CELL - .6f, dz > 0 ? (z + 1) * CELL + .6f : z * CELL - .6f, .4f);
    }

    public boolean isIntersection(int x, int z) {
        return (x - BO) % BL == 0 && (z - BO) % BL == 0 && city.tile(x, z) == ROAD && city.tile(x - 1, z) == ROAD && city.tile(x + 1, z) == ROAD
                && city.tile(x, z - 1) == ROAD && city.tile(x, z + 1) == ROAD;
    }

    private void latten(ch.blockcity.innen.Tuer t, float a, float b, float fest, boolean laengsX) {
        if (t != null && (t.tx != 0) == laengsX) { // Seite parallel zur Türwand, liegt sie auch davor?
            float vor = laengsX ? (t.z - fest) * t.nz : (t.x - fest) * t.nx, m = laengsX ? t.x : t.z;
            if (vor > 0) { latte(a, Math.min(b, m - 1.2f), fest, laengsX); latte(Math.max(a, m + 1.2f), b, fest, laengsX); return; }
        }
        latte(a, b, fest, laengsX);
    }
    private void latte(float a, float b, float fest, boolean x) {
        if (b - a > .1f) box(x ? (a + b) / 2 : fest, 0.6f, x ? fest : (a + b) / 2, x ? b - a : .12f, 0.9f, x ? .12f : b - a);
    }

    /** Steht am Stück i einer schrägen Strasse eine Laterne? aus = {x, z}. Mast, Licht und Kollision fragen alle hier. */
    public static boolean laterne(CityMap m, int i, float[] aus) {
        RoadNetwork n = m.roads;
        if (n.ptX[i] > 663 * CELL && n.ptX[i] < 682 * CELL && Math.abs(n.ptZ[i] - cellCenter(325)) < 6) return false;
        int e = n.edgeOfSegment(i), p0 = n.ePt0[e];
        if (n.eGrid[e] || (i - p0) % 14 != 7 || n.ptS[i] - n.ptS[p0] <= 8 || n.ptS[i + 1] - n.ptS[p0] >= n.eLen[e] - 8) return false;
        Gelaender.tangente(n, e, i, aus);
        float o = (n.eWidth[e] * .5f + 1.4f) * (((i - p0) / 14 & 1) == 0 ? 1 : -1), x = n.ptX[i] - aus[1] * o, z = n.ptZ[i] + aus[0] * o;
        aus[0] = x; aus[1] = z;
        return Mobiliar.frei(m, x, z, .4f);
    }
}
