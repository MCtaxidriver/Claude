package ch.blockcity.city;

import java.util.Random;
import static ch.blockcity.city.CityMap.*;

/** Ich lege zuerst die Küsten und Verkehrsachsen an. Erst nach der Rasterung belege ich die Parzellen. */
final class Erweiterung {
    private final CityMap m;
    private final RoadNetwork net;
    private final CityGenerator gen;
    private final Random zufall;

    Erweiterung(CityGenerator gen, CityMap m) {
        this.gen = gen;
        this.m = m;
        net = m.roads;
        zufall = new Random(m.seed ^ 32017);
    }

    private void insel(int x0, int z0, int x1, int z1, byte art) {
        for (int z=z0; z<=z1; z++) for (int x=x0; x<=x1; x++) {
            float dx = Math.max(0, 38 - Math.min(x-x0,x1-x));
            float dz = Math.max(0, 38 - Math.min(z-z0,z1-z));
            double rand = 30 + 3*Math.sin(x*.12+z*.07) + 4*Math.cos(z*.13-x*.06);
            double r = Math.sqrt(dx*dx+dz*dz);
            if (r > rand) continue;
            m.tiles[idx(x,z)] = r > rand-3 ? BEACH : GRASS;
            m.district[idx(x,z)] = art;
        }
    }

    private int punkt(int x, int z) { return net.addNode(cellCenter(x), cellCenter(z)); }

    private void weg(int a, int b, int... kurven) {
        for (int i=0; i<kurven.length; i+=2) {
            int n = punkt(kurven[i],kurven[i+1]);
            etappe(a,n);
            a = n;
        }
        etappe(a,b);
    }

    private void etappe(int a,int b) {
        float x=net.nx[a], z=net.nz[a], dx=net.nx[b]-x, dz=net.nz[b]-z;
        int n=(int)Math.ceil(Math.hypot(dx,dz)/96);
        for (int i=1; i<=n; i++) {
            int ziel=i==n ? b : net.addNode(x+dx*i/n,z+dz*i/n);
            net.addStraight(a,ziel,9,17,false);
            a=ziel;
        }
    }

    private int[][] gitter(int x, int z, int nx, int nz, int s) {
        int[][] ids = new int[nx][nz];
        for (int i=0; i<nx; i++) for (int j=0; j<nz; j++) {
            int n = ids[i][j] = punkt(x+i*s,z+j*s);
            if (i>0) net.addStraight(ids[i-1][j],n,8,14,true);
            if (j>0) net.addStraight(ids[i][j-1],n,s==9 ? 6.6f : 8,12,true);
        }
        return ids;
    }

    void strassen(int ost, int sued) {
        insel(524,10,761,253,D_RESIDENTIAL);
        insel(522,266,760,508,D_FOREST);
        insel(314,512,759,761,D_INDUSTRIAL);
        insel(12,519,303,757,D_SUBURB);
        int[][] kai = gitter(586,151,12,10,9);
        int[][] alp = gitter(566,411,6,5,12);
        int[][] werk = gitter(390,576,8,6,16);
        int[][] feld = gitter(596,614,6,5,18);
        int[][] flug = gitter(136,657,7,5,12);
        weg(ost,kai[0][7],546,214);
        weg(sued,werk[1][0],406,514);
        weg(kai[2][9],alp[2][0],604,270,574,302,565,330,590,370);
        int blick = punkt(724,367);
        weg(kai[11][7],blick,718,214,719,273,662,300,648,314,655,325,710,327,724,340);
        weg(blick,alp[5][1],710,381,652,388,640,402);
        weg(alp[4][4],feld[1][0],614,516,586,560);
        weg(werk[7][3],feld[0][1],550,624);
        weg(werk[7][0],feld[5][0],526,550,568,540,664,551,686,576);
        weg(werk[4][5],feld[3][4],470,709,524,727,617,727);
        weg(flug[2][0],punkt(160,621));
        weg(flug[6][1],werk[0][4],260,650,310,636);
        weg(flug[6][4],werk[0][5],252,716,345,701);
        weg(flug[0][2],flug[6][0],74,681,51,645,51,571,85,550,235,550,260,570,260,621);
        weg(kai[0][2],kai[11][1],553,156,552,85,590,53,689,52,724,87,720,146);
        weg(kai[5][0],kai[0][0],631,100,609,85,581,96,574,131);
        weg(kai[9][0],kai[11][0],667,98,693,90,706,119);
    }

    private void boden(int x, int z, int w, int h, byte t) {
        for (int j=z; j<z+h; j++) for (int i=x; i<x+w; i++)
            if (!m.isRoad(i,j) && m.tile(i,j)!=BUILDING) m.tiles[idx(i,j)] = t;
    }

    private Building haus(int x,int z,int w,int d,int h,byte art,int farbe) {
        for (int j=z; j<z+d; j++) for (int i=x; i<x+w; i++)
            if (m.isRoad(i,j) || m.tile(i,j)==BUILDING || m.tile(i,j)==WATER)
                throw new IllegalStateException("Parzelle belegt bei "+i+","+j);
        Building b = gen.building(x,z,w,d,h,art);
        b.color = farbe;
        return b;
    }

    private void ort(String typ,String name,int x,int z) {
        m.pois.add(new PointOfInterest(typ,name,cellCenter(x),cellCenter(z)));
    }

    private static final String[] DIENST = {"bank","hospital","gas_station","police","clothes_shop","car_shop","weapon_shop","bike_shop"};
    private static final String[] NAME = {"Bank","Spital","Tankstelle","Polizei","Mode","Autohaus","Waffen","Töff"};
    private static final int[] KALK = {0xf3c686ff,0xe49572ff,0xd6e3caff,0xe8c5afff,0xffe5baff,0xabc8cdff};

    private void quartier(String name,int x0,int z0,int nx,int nz,int s,byte art) {
        for (int j=0; j<nz; j++) for (int i=0; i<nx; i++) {
            int x=x0+i*s, z=z0+j*s;
            int nr=j*nx+i;
            boolean alt = art==D_RESIDENTIAL, fabrik = art==D_INDUSTRIAL;
            if (i==nx/2 && j==nz/2) {
                boden(x+1,z+1,s-1,s-1,PLAZA);
                boden(x+3,z+3,s-5,s-5,PARK);
                ort("landmark",name+" Markt",x+2,z+2);
                continue;
            }
            int farbe = alt ? KALK[zufall.nextInt(KALK.length)] : fabrik ? 0x668692ff :
                    art==D_FOREST ? 0xb8784cff : 0xe2cfadff;
            int breite = fabrik ? 9 : alt ? 3 : 4;
            int hoehe = alt ? 12+3*zufall.nextInt(4) : fabrik ? 12 : 9;
            Building b = haus(x+2,z+2,breite,fabrik ? 8 : 3,hoehe,art,farbe);
            if (nr<DIENST.length) {
                b.name=NAME[nr]+" "+name;
                b.sign=gen.signFor(DIENST[nr]);
                ort(DIENST[nr],b.name,x+2+breite/2,z+1);
            }
            if (alt) {
                haus(x+6,z+2,2,5,hoehe-3,art,KALK[zufall.nextInt(KALK.length)]);
                haus(x+2,z+6,3,2,hoehe+3,art,KALK[zufall.nextInt(KALK.length)]);
                boden(x+1,z+1,s-1,s-1,PLAZA);
            } else if (fabrik) {
                boden(x+2,z+10,12,5,PLAZA);
                haus(x+12,z+3,2,2,21,D_INDUSTRIAL,0xe5d3b4ff).name="Silo";
                haus(x+12,z+6,2,2,18,D_INDUSTRIAL,0xe5d3b4ff).name="Silo";
            } else {
                haus(x+s-5,z+s-5,3,3,6+zufall.nextInt(3)*3,art,farbe);
                boden(x+2,z+6,3,3,PARK);
            }
        }
    }

    private void garage(int x,int z) {
        boden(x-1,z-1,3,2,HOF);
        boden(x-1,z+1,3,1,EINFAHRT);
        ort("garage","Spritzwerk",x,z+1);
    }

    void bauen() {
        quartier("Seeburg",586,151,11,9,9,D_RESIDENTIAL);
        quartier("Tannfels",566,411,5,4,12,D_FOREST);
        quartier("Eisenau",390,576,7,5,16,D_INDUSTRIAL);
        quartier("Kornried",596,614,5,4,18,D_SUBURB);
        quartier("Westfeld",136,657,6,4,12,D_SUBURB);
        // Ich halte die Zufahrten zum Lackieren frei.
        garage(598,149);
        garage(577,409);
        garage(414,574);
        garage(608,612);
        garage(144,655);
        // Ich öffne die Bucht nach Süden und führe drei Stege ins Wasser.
        boden(615,239,69,16,WATER);
        boden(615,233,69,6,PLAZA);
        for (int x=622; x<680; x+=23) {
            boden(x,239,2,10,PLAZA);
            ort("boat_slot","Steg Seeburg",x+3,244);
        }
        Building laden=haus(636,235,4,3,6,D_RESIDENTIAL,0x388d99ff);
        laden.name="Werft Seeburg";
        laden.sign=gen.signFor("boat_shop");
        ort("boat_shop",laden.name,638,234);
        ort("landmark","Seepromenade",662,236);
        boden(67,568,174,72,GRASS);
        boden(74,578,162,7,RUNWAY);
        boden(84,585,135,29,PLAZA);
        boden(150,614,16,43,PLAZA);
        haus(107,614,28,6,15,D_AIRPORT,0x9eb6caff).name="Terminal";
        haus(184,614,11,7,12,D_AIRPORT,0x607993ff).name="Hangar";
        Building flug=haus(142,614,6,4,9,D_AIRPORT,0x58a2b9ff);
        flug.name="Flugschule Westfeld";
        flug.sign=gen.signFor("plane_shop");
        ort("plane_shop",flug.name,145,613);
        ort("airport","Flughafen Westfeld",154,617);
        ort("landmark","Felsenblick",727,367);
        boden(726,363,7,9,PLAZA);
        for (int z=12; z<757; z++) for (int x=12; x<757; x++) {
            if (x<521 && z<511) continue;
            int k=idx(x,z);
            if (m.tiles[k]!=GRASS) continue;
            if (m.isRoad(x-1,z)||m.isRoad(x+1,z)||m.isRoad(x,z-1)||m.isRoad(x,z+1)) m.tiles[k]=SIDEWALK;
        }
        // Ich lasse neben dem Pass einen freien Streifen und staffle die Felsen in Gruppen.
        for (int z=290; z<489; z++) for (int x=541; x<748; x++) {
            double see=Math.hypot((x-682)/31.0,(z-357)/20.0);
            if (see<1+Math.sin(z*.4)*.06 && m.tile(x,z)==GRASS) m.tiles[idx(x,z)]=WATER;
        }
        for (int k=0; k<1450; k++) {
            int x=540+zufall.nextInt(196), z=284+zufall.nextInt(195);
            if (x<631 && z>397 && z<470 || x>713 && z>350 && z<383) continue;
            int w=3+zufall.nextInt(9), d=3+zufall.nextInt(9);
            double grat=Math.sin(x*.036+z*.065)+Math.cos(z*.09-x*.04);
            if (grat>-.55 && frei(x-1,z-1,w+2,d+2)) {
                int h=(int)(w*3+25*grat+zufall.nextInt(26));
                haus(x,z,w,d,Math.max(12,h),D_FOREST,0x85899aff).name="Rock";
            }
        }
        // Ich setze Höfe in die Felder und kleine Siedlungen an die Küstenstrassen.
        for (int z=30; z<738; z+=6) for (int x=30; x<740; x+=6) {
            if (x<525 && z<516 || z>550 && z<651 && x<251 || z>266 && z<511) continue;
            if (zufall.nextInt(3)==0 || !frei(x,z,5,5)) continue;
            if (m.tile(x+2,z-1)==SIDEWALK || m.tile(x-1,z+2)==SIDEWALK ||
                    m.tile(x+5,z+2)==SIDEWALK || m.tile(x+2,z+5)==SIDEWALK) {
                haus(x+1,z+1,3,3,6+3*zufall.nextInt(3),D_SUBURB,KALK[zufall.nextInt(KALK.length)]);
            }
        }
        for (int z=20; z<751; z++) for (int x=20; x<751; x++) {
            if (x<522 && z<515 || m.tile(x,z)!=GRASS) continue;
            if (x>=60 && x<=249 && z>=560 && z<=643) continue;
            boolean feld = z>530 && x>320 && (x<387 || x>506 || z>659 || z<573) && (x<592 || x>690 || z<610 || z>690);
            if (feld && x%30>1 && z%22>1) m.district[idx(x,z)]=D_ACKER;
            else if (zufall.nextInt(z>270 && z<509 ? 8 : 19)==0) m.tiles[idx(x,z)]=TREE;
        }
    }

    private boolean frei(int x,int z,int w,int d) {
        for (int j=z; j<z+d; j++) for (int i=x; i<x+w; i++) if (m.tile(i,j)!=GRASS) return false;
        return true;
    }
}
