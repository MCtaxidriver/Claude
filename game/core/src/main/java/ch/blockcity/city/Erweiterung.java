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

    // Ich kombiniere Landzungen und schütze den Ortskern vor dem Küstenrauschen.
    private void insel(byte art, int salt, int... teile) {
        int links=SIZE, rechts=0, oben=SIZE, unten=0;
        for (int i=0; i<teile.length; i+=4) {
            links=Math.min(links,teile[i]-teile[i+2]-17);
            rechts=Math.max(rechts,teile[i]+teile[i+2]+17);
            oben=Math.min(oben,teile[i+1]-teile[i+3]-17);
            unten=Math.max(unten,teile[i+1]+teile[i+3]+17);
        }
        for (int z=Math.max(6,oben); z<=Math.min(SIZE-7,unten); z++)
            for (int x=Math.max(6,links); x<=Math.min(SIZE-7,rechts); x++) {
                if (x<512 && z<512) continue;
                float rand = gen.fbm(x*.047f,z*.047f,salt)-.5f;
                float tiefe = -100;
                for (int i=0; i<teile.length; i+=4) {
                    float rx=teile[i+2], rz=teile[i+3];
                    float dx=(x-teile[i])/rx, dz=(z-teile[i+1])/rz;
                    float d=(1f-(float)Math.sqrt(dx*dx+dz*dz))*Math.min(rx,rz);
                    tiefe=Math.max(tiefe,d + rand*(i==0 ? 9 : 32));
                }
                tiefe=Math.min(tiefe,Math.min(Math.min(x,z),SIZE-Math.max(x,z))-13+rand*32);
                if (tiefe<=0) continue;
                if (tiefe<3.2f && m.tile(x,z)==GRASS) continue;
                m.tiles[idx(x,z)] = tiefe<3.2f ? BEACH : GRASS;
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
        insel(D_RESIDENTIAL,902, 635,186,86,69, 573,140,39,70, 605,69,57,36,
                679,89,54,68, 718,156,31,67, 707,216,38,23, 565,202,43,27, 682,40,33,28);
        insel(D_FOREST,338, 635,400,79,91, 603,340,62,60, 696,324,55,49,
                710,367,39,42, 590,439,50,48, 582,294,28,41, 669,461,42,35, 721,281,24,28);
        insel(D_INDUSTRIAL,654, 447,619,93,76, 382,576,47,49, 414,542,32,37,
                367,659,43,56, 465,685,58,38, 491,721,45,31, 512,571,29,32, 351,618,38,25);
        insel(D_SUBURB,998, 642,651,86,79, 585,584,42,66, 658,566,60,34,
                707,641,40,52, 603,707,56,43, 553,627,21,31, 680,726,29,25);
        insel(D_SUBURB,19, 154,608,124,66, 109,648,75,64, 177,685,73,52,
                241,622,39,48, 253,692,40,44, 58,592,29,50, 112,549,56,23, 208,557,50,29);
        // Ich grabe das Bachbett vor der Erkennung der Brücken.
        for (int z=278;z<=355;z++) {
            int x=692+(int)(4*Math.sin(z*.15)+3*Math.cos(z*.24));
            boden(x,z,4,1,WATER);
        }
        for (int x=703;x<752;x++)
            boden(x,353+(int)(2*Math.sin(x*.22)),1,4,WATER);
        int[][] kai = gitter(586,151,12,10,9);
        int[][] alp = gitter(566,411,6,5,12);
        int[][] werk = gitter(390,576,8,6,16);
        int[][] feld = gitter(596,614,6,5,18);
        int[][] flug = gitter(136,657,7,5,12);
        weg(ost,kai[0][7],546,214);
        weg(sued,werk[1][0],406,514);
        weg(kai[2][9],alp[2][0],604,270,574,302,565,330,590,370);
        int blick = punkt(724,367);
        weg(kai[11][7],blick,718,214,719,273,662,300,648,314,655,325,710,325,724,340);
        weg(blick,alp[5][1],710,381,652,388,640,402);
        weg(alp[4][4],feld[1][0],614,516,586,560);
        weg(werk[7][3],feld[0][1],550,624);
        weg(werk[7][0],feld[5][0],526,550,568,540,664,551,686,576);
        weg(werk[4][5],feld[3][4],470,709,524,727,617,727);
        weg(flug[2][0],punkt(160,621));
        weg(flug[1][0],punkt(145,622),144,631);
        weg(flug[5][0],punkt(169,617),193,640,174,622);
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
            int farbe = alt ? KALK[zufall.nextInt(KALK.length)] : fabrik ? (nr%3==0?0x668692ff:nr%3==1?0x926a50ff:0x547570ff) :
                    art==D_FOREST ? 0xb8784cff : 0xe2cfadff;
            int breite = fabrik ? 9 : alt ? 3 : nr<8 ? 4 : 3+(i+j*2)%3;
            int hoehe = alt ? 12+3*zufall.nextInt(4) : fabrik ? 9+3*((i+2*j)%4) : 6+3*((i*3+j*7+i*j)%4);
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
                if(nr%3==0) haus(x+12,z+3,2,2,39,D_INDUSTRIAL,0xe5d3b4ff).name="Hochkamin";
                else haus(x+12,z+3,2,2,21,D_INDUSTRIAL,0xe5d3b4ff).name="Silo";
                haus(x+12,z+6,2,2,18,D_INDUSTRIAL,0xe5d3b4ff).name="Silo";
            } else {
                haus(x+s-5,z+s-5,3,3,6+zufall.nextInt(3)*3,art,KALK[(i*3+j)%KALK.length]);
                boden(x+2,z+6,3,3,PARK);
            }
        }
    }

    private void garage(int x,int z) {
        boden(x-1,z-1,3,2,HOF);
        boden(x-1,z+1,3,1,EINFAHRT);
        ort("garage","Spritzwerk",x,z+1);
    }

    // Ich suche vom Ortsrand aus freie Parzellen nahe der Strasse.
    private void weiler(int x,int z,byte art) {
        for (int j=z-11;j<=z+11;j+=5) for (int i=x-10;i<=x+10;i+=5) {
            int k=Math.abs(i*277+j*911+i*j*7);
            if (k%4==0 || !frei(i,j,5,5)) continue;
            boolean amWeg=false;
            for(int d=-9;d<=9;d++)
                if (m.isRoad(i+2+d,j+2)||m.isRoad(i+2,j+2+d)) amWeg=true;
            if (!amWeg) continue;
            Building h=haus(i+1,j+1,2+k%2,3,6+(k%3)*3,art,KALK[k%KALK.length]);
            if (art==D_FOREST) h.name="Berghütte";
            m.tiles[idx(i+4,j+3)]=TREE;
        }
    }

    private Building platz(String name,int x,int z,int w,int d,int h) {
        for (int r=0;r<=10;r++) for(int i=-r;i<=r;i++) for(int j=-r;j<=r;j++) {
            if (Math.max(Math.abs(i),Math.abs(j))!=r || !frei(x+i-1,z+j-1,w+2,d+2)) continue;
            Building b=haus(x+i,z+j,w,d,h,D_SUBURB,0xb88353ff);
            b.name=name;
            return b;
        }
        return null;
    }

    private void kornried() {
        for (int z=525;z<753;z++) for(int x=540;x<755;x++) {
            if (m.tile(x,z)!=BEACH) continue;
            boolean ufer=false;
            for(int i=-4;i<=4;i++) for(int j=-4;j<=4;j++) if(m.tile(x+i,z+j)==WATER) ufer=true;
            if (!ufer) m.tiles[idx(x,z)]=GRASS;
        }
        for (int[] p:new int[][]{{563,554},{595,571},{641,556},{672,584},{569,628},{588,656},{697,630},{653,707},{601,716},{636,601},{704,670}}) {
            int x=p[0], z=p[1];
            Building b=platz("Scheune",x,z,4,3,11);
            if (b==null) continue;
            platz("Getreidesilo",b.x0+6,b.z0,2,2,19);
            if (frei(b.x0,b.z0-2,4,2)) {
                boden(b.x0,b.z0-2,4,2,FELDWEG);
                m.tiles[idx(b.x0+1,b.z0-2)]=SCHLEPPER;
            }
        }
        for (int[] p:new int[][]{{610,562},{623,567},{630,579},{697,604},{709,617},{670,706},{683,713}})
            platz("Windrad",p[0],p[1],2,2,44);
        for (int z=614;z<686;z+=18) for (int x=596;x<686;x+=18) {
            if ((x+z)%5==0) continue;
            for (int i=x+7;i<x+16;i+=2) for (int j=z+4;j<z+12;j+=3)
                if (m.tile(i,j)==GRASS) m.tiles[idx(i,j)]=TREE;
            if ((x+z)%4!=0 && frei(x+3,z+12,4,3)) haus(x+3,z+12,4,3,12,D_SUBURB,0xb67035ff).name="Scheune";
        }
        for (int[] p:new int[][]{{611,610},{680,610},{691,668},{648,692},{589,640}})
            weiler(p[0],p[1],D_SUBURB);
    }

    // Ich verwende den Abstand zu zwei benachbarten Saatpunkten für die Feldränder.
    /** Zufallszahl zu einer Zelle, immer dieselbe. Mit einer Formel wie x+3z stünden die Bäume in Reih und Glied. */
    private static int streu(int x,int z,int s) {
        int h=x*374761393+z*668265263+s*1442695041;
        h=(h^h>>>13)*1274126177;
        return (h^h>>>16)&0x7fffffff;
    }

    private void feld(int x,int z,int k) {
        int a=99999,b=a,id=0;
        for (int i=x/29-1;i<=x/29+1;i++) for (int j=z/23-1;j<=z/23+1;j++) {
            int n=(i*7417+j*349+i*j*9817);
            int dx=x-i*29-4-(n%21), dz=z-j*23-3-((n/29)%17);
            int d=dx*dx+dz*dz;
            if (d<a) { b=a; a=d; id=n; } else if (d<b) b=d;
        }
        if (b-a<42) {
            if (id%3==0) m.tiles[k]=FELDWEG;
            else if (streu(x,z,41)%7==0) m.tiles[k]=TREE;
            else m.tiles[k]=HECKE;
        } else m.district[k]=(byte)(D_ACKER+id%5);
    }

    private void seeburg() {
        platz("Leuchtturm",729,207,2,2,33);
        platz("Wärterhaus",726,211,3,2,6);
        platz("Wärterhaus",733,210,2,3,6);
        for (int i=0;i<3;i++) {
            platz("Villa",616+i*6,125+i*3,5,4,15);
            platz("Villa",590+i*6,128+i*2,5,4,15);
        }
        for (int i:new int[]{618,630,650,675}) {
            if(m.tile(i,236)==PLAZA && m.tile(i+1,236)==PLAZA)
                haus(i,236,2,1,3,D_SUBURB,0x69a29cff).name="Uferkiosk";
        }
        for (int i=0;i<8;i++) {
            platz("Villa",578+i*6,104-(int)(Math.sin(i*.42)*9),5,4,15);
            platz("Villa",656+i*6,87-(int)(Math.cos(i*.52)*7),5,4,15);
        }
        for (int[] p:new int[][]{{555,137},{573,163},{601,142},{685,162},{693,197},{568,214},{705,128},{682,52},{685,182},{685,210},{586,199},{634,136},{660,133},{562,79},{645,53}})
            weiler(p[0],p[1],D_SUBURB);
        for (int i=0;i<4;i++) {
            platz("Rebberg",635+i*7,107,6,6,8);
            platz("Rebberg",635+i*7,114,6,6,8);
        }
        for (int i=0;i<3;i++) {
            platz("Camping",597+i*6,61,4,3,4);
            platz("Camping",597+i*6,68,4,3,4);
        }
        for (int j=129;j<165;j++) for(int i=726+(j-147)*(j-147)/35;i<754;i++)
            if (m.tile(i,j)==GRASS || m.tile(i,j)==BEACH) m.tiles[idx(i,j)]=BADESTRAND;
        for (int[] p:new int[][]{{555,101},{623,49},{701,72},{716,141},{719,202}}) {
            int x=p[0],z=p[1];
            for (int i=x-2;i<=x+2;i++) for (int j=z-2;j<=z+2;j++)
                if (m.tile(i,j)==GRASS || m.tile(i,j)==BEACH) m.tiles[idx(i,j)]=AUSSICHT;
        }
    }

    private void eisenau() {
        for(int z=561;z<=573;z++) for(int x=409;x<468;x++) {
            if (m.tile(x,z)!=GRASS) continue;
            m.tiles[idx(x,z)]=z==564 || z==567 || z==570 ? GLEIS : WERKHOF;
        }
        for(int[] p:new int[][]{{414,555},{429,555},{451,555},{382,586},{509,631},{492,671},{383,671},{517,567}}) {
            int x=p[0], z=p[1];
            for(int i=0;i<3;i++) for(int j=0;j<3;j++) {
                Building h=platz("Container",x+i*4,z+j*3,3,2,3+3*((i+j)%3));
                if(h!=null) h.kind=D_INDUSTRIAL;
            }
        }
        for(int[] p:new int[][]{{385,624},{507,592},{434,668},{369,682},{471,566},{451,714}}) {
            int x=p[0],z=p[1];
            platz("Hochkamin",x,z,2,2,57);
            platz("Hochkamin",x,z+4,2,2,42);
            for (int i=0;i<3;i++) platz("Öltank",x+4,z+i*5,4,4,15);
        }
        for (int[] p:new int[][]{{457,685},{372,603},{477,710}}) {
            platz("Brecher",p[0],p[1],4,4,21);
            for(int i=0;i<3;i++) platz("Kieshalde",p[0]+6,p[1]-6+i*5,4,4,12);
        }
        for(int[] p:new int[][]{{401,550},{371,637},{426,674},{508,657},{480,561}})
            weiler(p[0],p[1],D_SUBURB);
    }

    private void westfeld() {
        for (int x:new int[]{90,117,125,172,203,222}) {
            if (frei(x,554,7,5)) haus(x,554,7,5,12,D_AIRPORT,0).name="Flughalle";
        }
        for (int x:new int[]{61,247}) for (int z:new int[]{563,595,618})
            if (frei(x,z,3,3)) haus(x,z,3,3,22,D_AIRPORT,0).name="Funkfeuer";
        for (int z=570;z<624;z++) for (int x=68;x<=242;x++) {
            if (m.tile(x,z)==GRASS) m.district[idx(x,z)]=D_AIRPORT;
        }
        boden(74,578,162,7,RUNWAY);
        boden(125,592,56,15,VORFELD);
        boden(92,589,123,3,ROLLWEG);
        for (int x:new int[]{92,152,212}) boden(x,585,3,7,ROLLWEG);
        boden(134,612,34,10,PARKPLATZ);
        boden(158,622,5,33,PARKPLATZ);
        haus(141,607,12,5,12,D_AIRPORT,0).name="Empfang";
        haus(134,608,2,2,39,D_AIRPORT,0).name="Flugleitung";
        for (int x:new int[]{125,173}) haus(x,607,7,5,12,D_AIRPORT,0).name="Flughalle";
        Building flug=haus(156,607,5,4,6,D_AIRPORT,0x58a2b9ff);
        flug.name="Flugschule Westfeld";
        flug.sign=gen.signFor("plane_shop");
        ort("plane_shop",flug.name,158,606);
        ort("airport","Flughafen Westfeld",151,613);
        haus(151,626,6,4,24,D_SUBURB,0xeaba80ff).name="Flughafenhotel";
        haus(164,632,5,3,6,D_INDUSTRIAL,0x388e99ff).name="Mietwagen";
        boden(163,635,8,4,PARKPLATZ);
        for (int x : new int[]{135,147,154,166,174}) {
            if (x==160) continue;
            haus(x,643,4,3,9,D_SUBURB,0xf4e1aaff);
        }
        for (int x:new int[]{138,150,156,168}) {
            float a=cellCenter(x), b=cellCenter(599);
            // Nur als Platzhalter für die Planung, fest sind die gezeichneten Teile
            m.addBox(a-1.5f,b-7,a+1.5f,b+7,CityMap.PLAN);
            m.addBox(a-9,b-1,a+9,b+1,CityMap.PLAN);
        }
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
        for (int x=615; x<684; x++) {
            int kante=239+(int)(Math.pow((x-648)/34f,2)*7);
            if (x<627 || x>=667) kante=Math.min(242,kante);
            boden(x,kante,1,18,WATER);
        }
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

        kornried();
        for (int[] p:new int[][]{{585,300},{564,344},{597,364},{613,391},{638,307},{705,331},{702,385},{647,413},{603,466},{714,371}})
            platz("Berghütte",p[0],p[1],2,2,9);
        for (int[] p:new int[][]{{570,393},{632,412},{572,469},{614,399}})
            weiler(p[0],p[1],D_FOREST);
        platz("Sägerei",581,371,5,4,13);
        platz("Holzlager",577,372,3,3,5);
        platz("Seilbahnstation",712,363,5,3,13);
        platz("Seilbahnstation",640,393,5,3,13);
        seeburg();
        eisenau();
        westfeld();
        for (int[] ort:new int[][]{{112,681},{70,678},{51,637},{138,639},{205,634},{225,664},{223,709},{159,704},{128,657},{261,606},{51,568}})
            weiler(ort[0],ort[1],D_SUBURB);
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
            if (grat>-.34 && frei(x-2,z-2,w+4,d+4)) {
                int h=(int)(w*3+25*grat+zufall.nextInt(26));
                haus(x,z,w,d,Math.max(12,h),D_FOREST,0x85899aff).name="Rock";
            }
        }
        // Ich lasse schroffe Abschnitte mit sandigen Buchten abwechseln.
        for (int z=10;z<SIZE-10;z++) for (int x=10;x<SIZE-10;x++) {
            if (x<512 && z<512 || m.tile(x,z)!=BEACH || (x>=611 && x<=689 && z>=228 && z<264)) continue;
            if (m.tile(x+1,z+1)!=BEACH || (m.tile(x-3,z)!=WATER && m.tile(x+4,z)!=WATER
                    && m.tile(x,z-3)!=WATER && m.tile(x,z+4)!=WATER)) continue;
            if (gen.fbm(x*.019f,z*.019f,724)<.52f || (x+3*z)%4!=0) continue;
            if (m.tile(x+1,z)!=BEACH || m.tile(x,z+1)!=BEACH || m.tile(x+1,z+1)!=BEACH) continue;
            haus(x,z,2,2,6+(x+z)%9,D_FOREST,0x73777fff).name="Rock";
        }
        // Ich setze Höfe in die Felder und kleine Siedlungen an die Küstenstrassen.
        for (int z=30; z<738; z+=6) for (int x=30; x<740; x+=6) {
            if (x>=360 && x<=530 && z>520 || x<525 && z<516 || z>550 && z<651 && x<251 || z>266 && z<511) continue;
            if (zufall.nextInt(3)==0 || !frei(x,z,5,5)) continue;
            if (m.tile(x+2,z-1)==SIDEWALK || m.tile(x-1,z+2)==SIDEWALK ||
                    m.tile(x+5,z+2)==SIDEWALK || m.tile(x+2,z+5)==SIDEWALK) {
                haus(x+1,z+1,3,3,6+3*zufall.nextInt(3),D_SUBURB,KALK[zufall.nextInt(KALK.length)]);
            }
        }
        for (int z=267;z<509;z++) for(int x=530;x<757;x++)
            if (m.tile(x,z)==SIDEWALK && !m.fusswege.erlaubt(x,z)) m.tiles[idx(x,z)]=GRASS;
        for (int z=20; z<751; z++) for (int x=20; x<751; x++) {
            if (x<522 && z<515 || m.tile(x,z)!=GRASS) continue;
            if (x<310 && z>518) {
                if (m.district[idx(x,z)]==D_AIRPORT || x>=153 && x<=170 && z>=620 && z<=655) continue;
                float hain = gen.fbm(x*.056f,z*.056f,39);
                if (hain>.47f && zufall.nextInt(5)==0) m.tiles[idx(x,z)]=TREE;
                continue;
            }
            if (x>=535 && z>=523 && (x<593 || x>689 || z<611 || z>689)) {
                feld(x,z,idx(x,z));
                continue;
            }
            if (x>=711 && x<=719 && z>=356 && z<=362) continue;
            if (z>=266 && z<510 && x>=535) {
                if(m.isRoad(x-1,z)||m.isRoad(x+1,z)||m.isRoad(x,z-1)||m.isRoad(x,z+1)) continue;
                float hain=gen.fbm(x*.049f,z*.049f,18);
                if (hain>.39f && streu(x,z,43)%23 < (hain>.51f?11:4)) m.tiles[idx(x,z)]=TREE;
                continue;
            }
            if (x>=320 && z>510 && x<535) {
                float hain=gen.fbm(x*.055f,z*.055f,295);
                if (hain>.49f && streu(x,z,47)%7==0) m.tiles[idx(x,z)]=TREE;
                else if (hain<.42f && m.district[idx(x,z)]==D_INDUSTRIAL) m.tiles[idx(x,z)]=WERKHOF;
            } else if (zufall.nextInt(19)==0) m.tiles[idx(x,z)]=TREE;
        }
    }

    private boolean frei(int x,int z,int w,int d) {
        for (int j=z; j<z+d; j++) for (int i=x; i<x+w; i++) if (m.tile(i,j)!=GRASS) return false;
        return true;
    }
}
