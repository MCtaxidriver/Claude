package ch.blockcity.city;

import static ch.blockcity.city.CityMap.*;

/** Ich zeichne die Silhouetten in den Grundmesh und Kleinteile nur in den nahen Chunks. */
public final class InselBauten {
    private final Stift r;
    private static final int WEISS=0xf4f0df, STAHL=0x4a6272, GLAS=0x195579,
            DUNKEL=0x263443, ROT=0xd94232, GELB=0xffbf20, HOLZ=0x965430;

    public InselBauten(Stift r) { this.r=r; }
    private void farbe(int c) { r.farbe((c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f); }
    private void b(int c,float x,float y,float z,float w,float h,float d) {
        farbe(c);
        // Jeder spätere Quader ist um Haaresbreite grösser, damit nie zwei Flächen genau aufeinander liegen und flackern
        float e=.004f*(1+nr++%9); r.box(x,y,z,w+e,h+e,d+e);
    }
    private int nr;
    private void linie(int c,float x,float z,float w,float d,float y) {
        farbe(c);
        r.flat(x-w*.5f,z-d*.5f,x+w*.5f,z+d*.5f,y);
    }
    public boolean eigen(Building h) {
        if (h.name==null || h.x0<512 && h.z0<512) return false;
        return switch(h.name) {
            case "Scheune","Windrad","Getreidesilo","Berghütte","Sägerei","Holzlager","Seilbahnstation","Leuchtturm","Villa","Rebberg","Camping","Uferkiosk","Hochkamin","Öltank","Brecher","Kieshalde","Funkfeuer","Empfang","Flugleitung","Flughalle","Tribüne","Kaserne","Kommando","Wachturm","Rennleitung" -> true;
            default -> false;
        };
    }

    void bau(Building h) {
        nr=0;
        float x=(h.x0+h.x1)*4, z=(h.z0+h.z1)*4, w=(h.x1-h.x0)*8, d=(h.z1-h.z0)*8;
        switch (h.name) {
            case "Scheune" -> {
                b(0xba4933,x,3.5f,z,w,7,d);
                for(int k=0;k<5;k++) b(0x444457,x,7+k,z,w+1-6*k,1.02f,d+1);
                tor(x,z-d/2,10,6);
                for(int s:new int[]{-1,1}) {
                    for(int k=-2;k<=2;k++) b(WEISS,x+s*w/2,3,z+4*k,.33f,6,.45f);
                    b(WEISS,x+s*11,4,z-d/2,5,2,.25f);
                }
            }
            case "Getreidesilo" -> {
                b(0xe6d4ac,x,8,z,10,16,10);
                for(int k=1;k<5;k++) b(STAHL,x,4*k,z,10.4f,.52f,10.4f);
                b(ROT,x,17,z,9,2,9);
                b(ROT,x,18.4f,z,5,1,5);
                b(STAHL,x+6,8,z,.7f,16,.7f);
                b(STAHL,x+3,16,z,6,.64f,.6f);
            }
            case "Windrad" -> {
                b(WEISS,x,15,z,2.5f,30,2.5f);
                b(STAHL,x,30,z,3,3,6);
                for (int k=0;k<3;k++) {
                    float a=k*2.0944f;
                    float dx=(float)Math.sin(a),dy=(float)Math.cos(a);
                    r.rotor(x,30,z-3.5f,dx,dy);
                }
                b(ROT,x,30,z-4,2.1f,2.1f,1.5f);
            }
            case "Berghütte" -> {
                b(HOLZ,x,3,z,w,6,d);
                for (int k=0;k<4;k++) b(0x593338,x,6+k,z,w+2-k*4,1.02f,d+2);
                b(STAHL,x+4,8,z+4,1.4f,5,1.4f);
                for (int s:new int[]{-1,1}) {
                    b(DUNKEL,x,1.7f,z+s*d/2,2.5f,3.4f,.3f);
                    for(int k=-1;k<=1;k+=2) {
                        b(WEISS,x+k*w*.32f,3,z+s*d/2,3,2.7f,.32f);
                        b(GLAS,x+k*w*.32f,3,z+s*d/2,2.6f,2.3f,.38f);
                    }
                    b(0xd18640,x,5.5f,z+s*d/2,w+1,.5f,2);
                    b(GLAS,x+s*w/2,3,z,.43f,2.7f,6);
                }
            }
            case "Sägerei" -> {
                b(HOLZ,x,4,z,w,8,d);
                for (int k=-1;k<=1;k++) {
                    b(0x693126,x+k*13,9,z,13,2,d+1);
                    b(0xa94828,x+k*13,10.6f,z,9,1.4f,d+1);
                    tor(x+k*13,z-d/2,10,6);
                    for (int j:new int[]{-1,1}) b(GLAS,x+j*w/2,4,z+k*9,.3f,4,7);
                }
                b(STAHL,x-12,8,z+9,2,16,2);
            }
            case "Holzlager" -> {
                for(int k=-1;k<=1;k++) for (int i=0;i<4;i++)
                    for (int j=i;j<5;j++) b((i+j)%2==0?HOLZ:0xe09442,x+k*7,.5f+i,z+j*1.1f-i*.55f,6.6f,1,1);
            }
            case "Seilbahnstation" -> {
                b(STAHL,x,2,z,w,4,d);
                for (int s:new int[]{-1,1}) {
                    b(ROT,x+s*13,8,z,12,8,d);
                    b(GLAS,x+s*13,8,z,12.3f,5,d+.25f);
                }
                b(DUNKEL,x,12,z,w+1,1,d+1);
                for (int s:new int[]{-1,1}) {
                    b(WEISS,x+s*w/2,6,z,.7f,12,1);
                    b(WEISS,x+s*w/2,6,z-9,.7f,12,1);
                    b(WEISS,x+s*w/2,6,z+9,.7f,12,1);
                    b(ROT,x+s*w/2,3,z,7,.6f,13);
                    b(GLAS,x+s*w/2,1.35f,z,.5f,2.7f,6);
                }
                if (h.x0==712) {
                    b(STAHL,x,6,z-59,1.25f,12,1.25f);
                    b(STAHL,x,12,z-59,11,1,1);
                    for(int s:new int[]{-1,1}) b(DUNKEL,x+s*3,11,z-38,.16f,.16f,43);
                    b(STAHL,x+3,10,z-37,.4f,2,.4f);
                    b(ROT,x+3,7,z-37,4,4,4);
                    b(GLAS,x+3,7.6f,z-37,4.2f,1.8f,4.2f);
                }
                b(WEISS,x,12.8f,z,w+1,.6f,d+1);
                for (int s:new int[]{-1,1}) {
                    b(DUNKEL,x+s*3,11,z,.18f,.18f,d+10);
                    b(STAHL,x+s*3,10,z+s*10,.4f,2,.4f);
                    b(ROT,x+s*3,7,z+s*10,4,4,4);
                    b(GLAS,x+s*3,7.6f,z+s*10,4.2f,1.8f,4.2f);
                }
            }
            case "Leuchtturm" -> {
                for(int k=0;k<5;k++) b(k%2==0?WEISS:ROT,x,2.6f+k*5.2f,z,12-k,5.21f,12-k);
                b(DUNKEL,x,26,z,12,1,12);
                b(0xffe983,x,28.6f,z,7,4.3f,7);
                for(int i:new int[]{-1,1}) for(int j:new int[]{-1,1})
                    b(DUNKEL,x+3.6f*i,28.5f,z+3.6f*j,.4f,4,.4f);
                b(ROT,x,31,z,10,1,10);
                b(ROT,x,32,z,6,1,6);
                b(DUNKEL,x-6,2,z,.4f,4,2.5f);
            }
            case "Villa" -> {
                // Haus 24 auf 16 Meter in der Mitte, Eingang im Norden, Terrasse mit Pool im Süden, Treppe aufs Dach im Osten
                int holz=0xa9744a, stein=0xdfcfac, hecke=0x3f7a34, art=(h.x0*7+h.z0*3)%3, wand=art==0?WEISS:art==1?0xe9dcc4:0xdfe5e8;
                b(wand,x,1.6f,z,24,3.2f,16);
                b(art==2?0x8a5c3c:holz,x,4.8f,z,24.02f,3.2f,16.02f);
                for(int k=0;k<12;k++) for(int q=-1;q<=1;q+=2) b(0x8a5a36,x-11+k*2,4.8f,z+q*8.03f,.12f,3,.12f);
                b(WEISS,x,6.55f,z,26,.5f,18);
                b(WEISS,x,3.2f,z+.9f,25,.3f,18.6f);
                // Süden: Glasfront unten, Balkon oben
                for(int k=0;k<4;k++) { b(GLAS,x-8.6f+k*5.7f,1.55f,z+8.03f,5,2.6f,.12f); b(GLAS,x-8.6f+k*5.7f,4.8f,z+8.08f,4.4f,2.1f,.12f); b(0xffe2a0,x-8.6f+k*5.7f,2.72f,z+8.1f,4.8f,.12f,.1f); }
                b(0xbfe0ea,x,3.85f,z+10.05f,24.6f,.9f,.08f); b(WEISS,x,4.36f,z+10.05f,24.8f,.08f,.14f);
                for(int k=-3;k<=3;k+=2) b(WEISS,x+k*4,1.55f,z+9.9f,.3f,3.1f,.3f);
                // Norden: Fenster mit Blumenkisten, Vordach und Lampen neben der Tür
                for(int k=-1;k<=1;k+=2) for(int q=0;q<2;q++) { float fx=x+k*(4.6f+q*4.6f); for(int e=0;e<2;e++) { b(WEISS,fx,1.75f+e*3.1f,z-8.04f,2.5f,1.7f,.14f); b(GLAS,fx,1.75f+e*3.1f,z-8.1f,2.2f,1.4f,.1f); }
                    b(0x7a4a2c,fx,.92f,z-8.25f,2.3f,.26f,.4f); for(int e=0;e<5;e++) b(e%2==0?0xe0486a:0xf2c23a,fx-.9f+e*.45f,1.14f,z-8.25f,.3f,.24f,.3f); }
                b(WEISS,x,2.95f,z-9,4.2f,.2f,2.2f); for(int k=-1;k<=1;k+=2) { b(holz,x+k*1.9f,1.45f,z-9.9f,.16f,2.9f,.16f); b(0xffe2a0,x+k*1.35f,2.1f,z-8.12f,.2f,.4f,.2f); b(0xb8b0a4,x+k*2.6f,.35f,z-8.8f,.7f,.7f,.7f); b(hecke,x+k*2.6f,1.2f,z-8.8f,.8f,1,.8f); }
                linie(stein,x,z-12.1f,2.6f,7.6f,.05f);
                // Garten: Hecke mit Gartentor, Bäume, Rabatten, Carport
                for(int k=-1;k<=1;k+=2) { b(hecke,x+k*10.9f,.6f,z-15.3f,17,1.2f,.9f); b(hecke,x+k*19.3f,.6f,z-.2f,.9f,1.2f,29.4f); b(0xe4ddd0,x+k*2.1f,.8f,z-15.3f,.6f,1.6f,.6f); b(0xffe2a0,x+k*2.1f,1.72f,z-15.3f,.34f,.26f,.34f); }
                b(hecke,x,.6f,z+15.3f,39.4f,1.2f,.9f);
                for(int[] q:new int[][]{{16,-10},{-16,11},{16,12}}) { b(0x6a4a30,x+q[0],1.1f,z+q[1],.4f,2.2f,.4f); b(0x4a8f3a,x+q[0],3,z+q[1],2.4f,1.9f,2.4f); b(0x5aa346,x+q[0],4.3f,z+q[1],1.5f,1,1.5f); }
                for(int k=0;k<7;k++) b(new int[]{0xe0486a,0xf2c23a,0xb85ad0,0xf4f0e8}[k%4],x+6+k*.9f,.22f,z-11.4f-(k&1)*.5f,.5f,.44f,.5f);
                for(int k=-1;k<=1;k+=2) for(int q=-1;q<=1;q+=2) b(holz,x-15.6f+k*2.4f,1.25f,z-8.6f+q*2.7f,.2f,2.5f,.2f);
                b(DUNKEL,x-15.6f,2.6f,z-8.6f,5.6f,.2f,6.2f); linie(0xb8b2a6,x-15.6f,z-11.2f,5,7.4f,.04f);
                // Terrasse und Pool
                linie(0xc09468,x,z+10,26,4,.06f); for(int k=0;k<9;k++) linie(0xa87c52,x,z+8.3f+k*.44f,26,.05f,.075f);
                b(0xe8e2d4,x-5,.14f,z+13.2f,11.4f,.28f,3.6f); b(0x2aa6c8,x-5,.16f,z+13.2f,10.4f,.3f,2.7f); b(0x6fd2e6,x-7,.17f,z+12.8f,3,.3f,.3f);
                for(int k=0;k<3;k++) { b(WEISS,x+4.4f+k*2.4f,.35f,z+12.8f,.9f,.18f,2.1f); b(k==1?0xe0486a:0x2f9ab0,x+4.4f+k*2.4f,.47f,z+12.9f,.8f,.08f,1.7f); b(WEISS,x+4.4f+k*2.4f,.62f,z+13.8f,.9f,.5f,.16f); }
                b(holz,x+5.6f,1.4f,z+13.6f,.12f,2.8f,.12f); b(art==0?0xe0584a:art==1?0x2f8a9a:0xf0c040,x+5.6f,2.75f,z+13.6f,3,.16f,3); b(WEISS,x+5.6f,2.9f,z+13.6f,1.6f,.16f,1.6f);
                // Aussentreppe aufs Dach
                for(int k=0;k<22;k++) b(k%2==0?0xcfc8ba:0xc2baab,x+14.2f,(k+1)*.155f,z+7-k*.5f,2,(k+1)*.31f,.5f);
                b(0xcfc8ba,x+14.2f,3.4f,z-5,2,6.8f,2.1f); b(STAHL,x+15.2f,7.35f,z-5,.08f,1.1f,2.1f); b(STAHL,x+14.2f,7.35f,z-6,2,1.1f,.08f);
                // Dachterrasse
                for(int k=-1;k<=1;k+=2) b(0xbfe0ea,x,7.25f,z+k*8.9f,26,.9f,.08f); b(0xbfe0ea,x-12.9f,7.25f,z,.08f,.9f,17.8f); b(0xbfe0ea,x+12.9f,7.25f,z+2.6f,.08f,.9f,12.6f);
                b(0xa9744a,x-7,6.86f,z,10,.12f,12); b(0xe8e2d4,x-9.6f,7.25f,z+3,3.2f,.9f,3.2f); b(0x3ab4d0,x-9.6f,7.3f,z+3,2.6f,.86f,2.6f);
                for(int k=-1;k<=1;k+=2) for(int q=-1;q<=1;q+=2) b(holz,x-6.5f+k*2.6f,8,z-4+q*2,.16f,2.4f,.16f); for(int k=0;k<7;k++) b(holz,x-9.1f+k*.87f,9.25f,z-4,.14f,.14f,4.8f);
                b(0xf0ece4,x-6.5f,7.12f,z-5.4f,4.2f,.6f,.9f); b(0xf0ece4,x-6.5f,7.55f,z-5.8f,4.2f,.7f,.2f); b(0x6a4a30,x-6.5f,7.1f,z-3.8f,1.6f,.4f,.9f);
                for(int k=0;k<4;k++) { b(0xb06a44,x+2+k*2.6f,7.05f,z+7.8f,1.8f,.5f,.6f); b(k%2==0?hecke:0x5aa346,x+2+k*2.6f,7.6f,z+7.8f,1.7f,.7f,.6f); }
                b(0x22303c,x+6,7,z-3.5f,5,.1f,5); for(int k=0;k<4;k++) b(0x3a5a86,x+4.2f+k*1.2f,7.12f,z-3.5f,1.05f,.08f,4.6f);
            }
            case "Rebberg" -> {
                for (int i=0;i<6;i++) {
                    float y=(i+1)*.72f;
                    b(0xa07949,x,y/2,z+20-i*8,48-i*1.4f,y,8);
                    for(int k=-1;k<=1;k+=2) {
                        b(0x658d28,x,y+.79f,z+20-i*8+k*1.9f,46-i*1.4f,1.5f,1.35f);
                        for(int j=-1;j<=1;j++) b(HOLZ,x+j*(22-i*.7f),y+.97f,z+20-i*8+k*1.9f,.25f,2,.3f);
                    }
                }
            }
            case "Camping" -> {
                for(int s:new int[]{-1,1}) {
                    b(WEISS,x+s*8,1.6f,z+4,8,2.6f,3.3f);
                    b(0x479b93,x+s*8,1.9f,z+4,8.1f,1.1f,3.45f);
                    for(int k:new int[]{-1,1}) b(DUNKEL,x+s*8+k*2,.45f,z+4,.9f,.9f,3.6f);
                    for(int k=0;k<4;k++) b(s>0?GELB:ROT,x+s*7,k*.66f+.34f,z-5,6-k*1.5f,.68f,5);
                    b(DUNKEL,x+s*7,.8f,z-7.5f,1.5f,1.6f,.12f);
                }
                b(HOLZ,x,.6f,z,3.6f,1.2f,1.3f);
            }
            case "Uferkiosk" -> {
                b(0x238c8a,x,1.5f,z,w,3,d);
                b(GLAS,x,1.9f,z,w+.1f,1.5f,d+.1f);
                b(WEISS,x,1.1f,z,w+1,.16f,d+1);
                for(int k=0;k<8;k++) b(k%2==0?ROT:WEISS,x-7.45f+k*2.12f,3.2f,z,2.12f,.5f,d+3);
            }
            case "Hochkamin" -> {
                b(0x613b36,x,6,z,11,12,11);
                for(int k=0;k<7;k++) {
                    float stufe=(h.height-12)/7;
                    b(k%2==0?ROT:WEISS,x,12+stufe*(k+.5f),z,7-k*.46f,stufe,7-k*.46f);
                }
                b(DUNKEL,x,h.height,z,5,.76f,5);
            }
            case "Öltank" -> {
                for(int s:new int[]{-1,1}) {
                    b(0xbfcdd1,x,7,z+s*6,24,14,12);
                    b(STAHL,x,12,z+s*6,24.5f,1,12.25f);
                    b(ROT,x,4,z+s*6,24.5f,1,12.25f);
                    b(0xbfcdd1,x+s*13.5f,7,z,3,14,15);
                    b(0xbfcdd1,x,7,z+s*13.5f,15,14,3);
                }
                b(WEISS,x,14.5f,z,15,1,15);
                for (int s:new int[]{-1,1}) {
                    b(ROT,x+s*13.5f,4,z,3.4f,1,15.1f);
                    b(ROT,x,4,z+s*13.5f,15.1f,1,3.4f);
                    b(STAHL,x+s*13.5f,12,z,3.4f,.6f,15.1f);
                    b(STAHL,x,12,z+s*13.5f,15.1f,.6f,3.4f);
                }
                b(GELB,x,6,z-15,1,12,.8f);
            }
            case "Brecher" -> {
                for(int i:new int[]{-1,1}) for(int j:new int[]{-1,1})
                    b(STAHL,x+8*i,8,z+8*j,1.4f,16,1.4f);
                for(int k=0;k<5;k++) b(k==4?GELB:0xa86632,x,8+k*2,z,8+k*4,2,8+k*4);
                b(DUNKEL,x,17,z,21,.3f,21);
                b(STAHL,x,4,z,4,7,4);
                b(GELB,x,1,z,30,1.3f,4);
                b(GLAS,x-9,18,z,5,3,5);
            }
            case "Kieshalde" -> {
                for(int k=0;k<6;k++) b(k%2==0?0xc7aa85:0xb99f80,x,1+k*2,z,31-k*5,2,30-k*5);
            }
            case "Funkfeuer" -> {
                b(STAHL,x,2,z,12,4,10);
                for (int i=0;i<8;i++) b(i%2==0?WEISS:ROT,x,5+i*2,z,1.3f,2,1.3f);
                b(WEISS,x,20,z,9,1,2);
                b(ROT,x,21,z,1,1,1);
            }
            case "Flugleitung" -> {
                b(WEISS,x,14,z,8,28,8);
                b(ROT,x,18,z,8.2f,3,8.2f);
                b(STAHL,x,28,z,14,2,14);
                b(GLAS,x,31,z,13,4,13);
                b(DUNKEL,x,33.5f,z,15,1,15);
                b(WEISS,x,35,z,5,2,5);
                for(int k=-1;k<=1;k+=2) {
                    b(STAHL,x+4*k,36,z,.35f,5,.35f);
                    b(ROT,x+4*k,38.6f,z,.54f,.5f,.54f);
                }
            }
            case "Empfang" -> {
                b(WEISS,x,5,z,w,10,d);
                b(GLAS,x,5.5f,z,w+.2f,7.8f,d+.2f);
                b(DUNKEL,x,10,z,w+3,1,d+3);
                b(0x56c1d3,x,11,z,w+1,1,d+1);
                for (int s=-1;s<=1;s+=2) {
                    float a=z+s*d/2;
                    for (int i=-44;i<=44;i+=4) b(WEISS,x+i,5,a,.36f,10,.5f);
                    b(DUNKEL,x,2.3f,a+s*.3f,12,4.6f,.34f);
                    b(0x68bce0,x,2,a+s*.52f,9,4,.18f);
                    b(WEISS,x,2,a+s*.65f,.2f,4,.15f);
                    b(GELB,x,4.85f,a+s*4,30,.6f,8);
                    for (int i=-12;i<=12;i+=8) b(STAHL,x+i,2.3f,a+s*7,.44f,4.6f,.44f);
                }
            }
            case "Tribüne" -> {
                boolean sued=h.z0>860; // schaut immer zur Strecke
                float v=sued?-1:1;
                for(int k=0;k<6;k++) {
                    b(0xb4b8bc,x,.6f+k*1.1f,z-v*(k*3.4f-8.5f),w,1.2f+k*2.2f>9?9:1.2f+k*2.2f,3.4f);
                    b(k%2==0?ROT:WEISS,x,1.55f+k*2.2f>10?10:1.45f+k*2.2f,z-v*(k*3.4f-8.5f),w-2,.5f,1.3f);
                }
                for(int s=-1;s<=1;s++) b(STAHL,x+s*(w/2-1.2f),7.5f,z-v*11,.7f,15,.7f);
                b(WEISS,x,15,z-v*4,w+2,.5f,17);
                b(ROT,x,15.1f,z+v*4.4f,w+2,1,.4f);
            }
            case "Rennleitung" -> {
                b(WEISS,x,3,z,w,6,d);
                b(GLAS,x,8.6f,z,w-6,5,d-6);
                b(WEISS,x,11.4f,z,w-3,.8f,d-3);
                b(ROT,x,6.2f,z,w+.6f,.7f,d+.6f);
                for(int k=-2;k<=2;k++) tor(x+k*9,z+d/2+.6f,7,4.4f);
                b(DUNKEL,x,1.7f,z-d/2,4,3.4f,.3f);
            }
            case "Kaserne","Kommando" -> {
                boolean chef=h.name.equals("Kommando");
                float hoch=h.height;
                b(chef?0x8a8f6e:0x767c58,x,hoch/2,z,w,hoch,d);
                b(0x4a5038,x,.6f,z,w+.3f,1.2f,d+.3f);
                b(0x3c4230,x,hoch+.4f,z,w+1.4f,.8f,d+1.4f);
                if(!chef) { b(0x474d38,x,hoch+1.3f,z,w,1,d-6); b(0x474d38,x,hoch+2.2f,z,w-1,.9f,d-16); }
                for(int s:new int[]{-1,1}) for(int e=0;e<hoch/3-.5f;e++) for(int k=-4;k<=4;k++) {
                    if(Math.abs(k*7.4f)>w/2-2 || e==0&&k==0) continue;
                    b(GLAS,x+k*7.4f,1.9f+e*3,z+s*d/2,3,1.4f,.25f);
                }
                b(DUNKEL,x,1.6f,z-d/2,2.6f,3.2f,.3f);
                if(chef) {
                    b(STAHL,x+w/2+4,7,z-d/2,.3f,14,.3f);
                    b(ROT,x+w/2+6,12.4f,z-d/2,3.6f,3,.12f);
                    b(WEISS,x+w/2+6,12.4f,z-d/2,2,.6f,.2f);
                    b(WEISS,x+w/2+6,12.4f,z-d/2,.6f,2,.2f);
                    b(STAHL,x-6,hoch+4,z,.3f,7,.3f); b(STAHL,x-6,hoch+6,z,3,.2f,.2f);
                }
            }
            case "Wachturm" -> {
                for(int i:new int[]{-1,1}) for(int j:new int[]{-1,1}) b(0x5a4a34,x+i*2.4f,4,z+j*2.4f,.45f,8,.45f);
                for(int k=1;k<4;k++) { b(0x5a4a34,x,k*2.2f,z-2.4f,5,.25f,.25f); b(0x5a4a34,x-2.4f,k*2.2f,z,.25f,.25f,5); }
                b(0x767c58,x,8.6f,z,6.4f,1.6f,6.4f);
                b(DUNKEL,x,10,z,5.4f,1.4f,5.4f);
                b(0x3c4230,x,11.4f,z,7.4f,.6f,7.4f);
                b(GELB,x+2,9.9f,z-3,.7f,.7f,.7f);
            }
            case "Flughalle" -> {
                b(h.color==0x6f7552ff?0x767c58:0xb8c9d4,x,5,z,w,10,d);
                for(int i=0;i<3;i++) b(STAHL,x,10+i,z,w+1-i*12,1.05f,d+1);
                tor(x,z-d/2,w-6,8);
            }
        }
    }

    private void tor(float x,float z,float w,float h) {
        b(DUNKEL,x,h/2,z-.12f,w,h,.28f);
        for(int i=0;i<6;i++) b(STAHL,x-w/2+w*(i+.5f)/6,h*.48f,z-.32f,w/6-.25f,h*.96f,.15f);
        b(GELB,x,h,z-.45f,w,.42f,.9f);
    }

    public void boden(CityMap m,int i,int j,boolean nah) {
        float x=cellCenter(i),z=cellCenter(j);
        byte t=m.tile(i,j);
        r.art(t==GLEIS || t==SCHLEPPER || i<=300 && j>=520 ? Stift.FEST : Stift.LEICHT);
        if (i>=535 && j>=523) {
            if (t==HECKE && !nah && !Mobiliar.vorTuer(m,x,z,4)) b(0x466d29,x,.56f,z,m.tile(i+1,j)==HECKE||m.tile(i-1,j)==HECKE?7.95f:2,1.12f,m.tile(i,j+1)==HECKE||m.tile(i,j-1)==HECKE?7.95f:2);
            if (t==SCHLEPPER && !nah) {
                b(0x389447,x,1,z,2.4f,1.5f,4.8f);
                b(GLAS,x,2.2f,z+1,2.25f,1.5f,2);
                b(0x58bf40,x,3,z+1,2.6f,.28f,2.4f);
                b(DUNKEL,x+.85f,2,z-1.5f,.25f,2,.24f);
                for(int s=-1;s<=1;s+=2) {
                    b(DUNKEL,x+s*1.3f,1,z+1,.78f,2,2);
                    b(GELB,x+s*1.3f,1,z+1,.84f,1.2f,1.2f);
                    b(DUNKEL,x+s*1.23f,.65f,z-1.44f,.5f,1.3f,1.3f);
                }
            }
            if (nah && t==GRASS && m.district[idx(i,j)]==D_ACKER && (i*71+j*139)%43==0)
                for (int k=-1;k<=1;k++) b(0xffd468,x+k*2,.72f,z+Math.abs(k)*2,1.7f,1.44f,1.4f);
        }
        if (j==325 && i>=664 && i<=680 && !nah) {
            b(0x858679,x,8,z,8,1.5f,15);
            b(STAHL,x,7,z,1,1,15);
            b(0x737070,x,3.7f,z-6.9f,8,7.4f,1.2f);
            b(0xa4a291,x,3.7f,z+6.9f,1,7.4f,1);
            b(WEISS,x,6.4f,z,1.4f,.3f,3);
            b(GELB,x,1,z+6.9f,1.1f,.55f,1.1f);
        }
        if (t==BADESTRAND && i%3==0 && j%2==0 && !nah) {
            b(HOLZ,x,1.3f,z,.12f,2.6f,.12f);
            b((i+j)%3==0?ROT:0x0b98a6,x,2.5f,z,4,.26f,4);
            b(WEISS,x,2.78f,z,2.7f,.3f,2.7f);
            b(0x438bcc,x+1,.065f,z,1.3f,.12f,3);
        }
        if (t==AUSSICHT && i%2==0 && m.tile(i,j-1)!=AUSSICHT && !m.isRoad(i,j-1) && !nah) {
            b(HOLZ,x,.55f,z,4,.25f,1.2f);
            b(HOLZ,x,1,z+.6f,4,1,.2f);
            b(STAHL,x,.28f,z,3.6f,.5f,.45f);
            b(STAHL,x+2.6f,1,z,.2f,2,.2f);
            b(GLAS,x+2.6f,2,z,.5f,.45f,1.3f);
        }
        if (t==PLAZA && j>=239 && j<=248 && i>=622 && i<=669 && !nah) {
            linie(0xaf8051,x,z,8,8,.071f);
            int s=(i-622)%23==0?-1:1;
            if(j%2==0) b(DUNKEL,x+3.6f*s,.47f,z,.46f,.94f,.46f);
        }
        if (t==GLEIS && !nah) {
            if (j==567 && (i==425 || i==443 || i==456)) {
                for (int s:new int[]{-1,1}) {
                    b(0xda8219,x,9,z+s*34,3,18,3);
                    b(DUNKEL,x,1,z+s*34,5,2,5);
                }
                b(GELB,x,18,z,4,3,71);
                b(0xe36615,x,18,z+11,5,4,7);
                b(GLAS,x,15,z+11,4,3,4);
                b(STAHL,x,13,z-8,.29f,8,.29f);
                b(GELB,x,9,z-8,6,1,2);
            }
            for(int k=-3;k<=3;k++) linie(HOLZ,x+k*1.14f,z,.33f,3,.05f);
            for(int s=-1;s<=1;s+=2) b(DUNKEL,x,.18f,z+s*.9f,8,.22f,.17f);
            if ((j==564 && i>=417 && i<449 || j==570 && i>=446 && i<=460) && i%2==0) {
                b(STAHL,x,.99f,z,15.9f,.65f,3);
                b(i%4==0?ROT:0x167582,x,2.92f,z,15.4f,3.3f,3.25f);
                for(int k=-1;k<=1;k+=2) b(DUNKEL,x+k*5,.65f,z,2.3f,.8f,2.2f);
            }
        }
        if (i<=300 && j>=520) flugplatz(i,j,x,z,t,nah);
        if (Neuland.in(Neuland.KASERNE,i,j)) feldflugplatz(i,j,x,z,t,nah);
    }

    private void feldflugplatz(int i,int j,float x,float z,byte t,boolean nah) {
        if (!nah) {
            if (t==RUNWAY && j==847 && i%3!=0) linie(WEISS,x,z-4,8,.8f,.065f);
            if (t==RUNWAY && (i==387 || i==508) && j==847) for(int k=-4;k<=4;k++) if (k!=0) linie(WEISS,x,z-4+k*4.6f,12,1.8f,.07f);
            if (t==VORFELD && j==828 && i>=444 && i<=478) linie(GELB,x,z,8,.4f,.06f);
            if (t==VORFELD && (i==486 || i==495) && j==829) { linie(WEISS,x,z,20,.5f,.06f); linie(WEISS,x-10,z,.5f,20,.06f); linie(WEISS,x+10,z,.5f,20,.06f); }
            return;
        }
        // Zaun um das Gelände, offen beim Tor
        if ((j==806 || j==858) && i>=378 && i<=518 && t==GRASS) zaun(x,z);
    }

    private void flugplatz(int i,int j,float x,float z,byte t,boolean nah) {
        if (!nah) {
            if (t==RUNWAY) {
                if (j==581 && i%3!=0 && i>82 && i<227) linie(WEISS,x,z,8,1,.065f);
                if (j==578 || j==584) {
                    linie(WEISS,x,z,8,.5f,.06f);
                    if (i%3==0) b(0xffed94,x,.24f,z+(j==578?-1:1),.52f,.5f,.52f);
                }
                if ((i==75 || i==234) && j==581)
                    for(int k=-5;k<=5;k++) if (k!=0) linie(WEISS,x,z+k*4,14,2,.08f);
                if ((i==80 || i==229) && j==581) {
                    int s=i==80?1:-1;
                    ziffer(x,z-s*6,s,s==1?0:2);
                    ziffer(x,z+s*6,s,s==1?9:7);
                }
            }
            if (t==ROLLWEG && j==590) linie(GELB,x,z,8,.36f,.06f);
            if (t==ROLLWEG && (i==93 || i==153 || i==213)) linie(GELB,x,z,.4f,8,.07f);
            if (t==VORFELD && j==594) linie(GELB,x,z,8,.46f,.06f);
            if (t==VORFELD && i>=138 && i<=168 && i%6==0 && j==599) {
                linie(GELB,x,z-18,.4f,44,.07f);
                linie(GELB,x,z-4,8,.42f,.08f);
                for (int s=-1;s<=1;s+=2) linie(WEISS,x+s*14,z,.32f,26,.07f);
                linie(WEISS,x,z+13,28,.32f,.07f);
                if (i!=144 && i!=162) flieger(x,z,i%4==0?ROT:0x1689b0);
            }
            if (j==603 && (i==130 || i==147 || i==159 || i==176)) mast(x,z);
            if (j==587 && (i==84 || i==222)) {
                b(WEISS,x,4,z,.22f,8,.22f);
                for (int k=0;k<6;k++) b(k%2==0?ROT:WEISS,x+k*.7f,8-k*.16f,z,.71f,1.3f-.14f*k,1.3f-.14f*k);
            }
            return;
        }
        if (t==PARKPLATZ && (j==618 || j==620 || j==637) && i!=160) {
            for(int k=-1;k<=1;k+=2) {
                linie(WEISS,x+k*2-1.92f,z,.14f,5,.065f);
                if ((i+j+k)%3==0) autoAttrappe(x+k*2,z,(i+j)%2==0?ROT:GLAS);
            }
        }
        if (j==602 && (i==141 || i==158 || i==165)) wagen(x,z,i==158);
        if (j==573 && i>=75 && i<=232 || j==606 && (i>=78 && i<125 || i>180 && i<=233)) zaun(x,z);
    }

    private void ziffer(float x,float z,int s,int n) {
        int maske=switch(n) {case 0->63;case 9->111;case 2->91;default->7;};
        if ((maske&1)!=0) linie(WEISS,x+s*7,z,2,9,.08f);
        if ((maske&8)!=0) linie(WEISS,x-s*7,z,2,9,.08f);
        if ((maske&64)!=0) linie(WEISS,x,z,2,9,.08f);
        for(int k=0;k<4;k++) if ((maske&(2<<k+(k>=2?1:0)))!=0)
            linie(WEISS,x+s*(k==0||k==3?3.5f:-3.5f),z+s*(k<2?3.5f:-3.5f),2+4.99f,2,.075f);
    }

    private void flieger(float x,float z,int c) {
        b(WEISS,x,2.4f,z,2.8f,2.7f,13);
        b(GLAS,x,2.9f,z-6.45f,2.5f,1,1);
        b(WEISS,x,1.95f,z-6.6f,2.3f,1,1.4f);
        b(c,x,2.35f,z,2.85f,.35f,12.98f);
        b(WEISS,x,2,z,19,.36f,2.9f);
        b(c,x,3.3f,z+5.6f,7,.34f,1.5f);
        b(c,x,4.5f,z+5.6f,.38f,3.6f,1.9f);
        for(int s=-1;s<=1;s+=2) {
            b(c,x+s*9,2.18f,z,.95f,.6f,2.96f);
            b(STAHL,x+s*4,1.54f,z-.6f,1.3f,1.1f,2.6f);
            b(DUNKEL,x+s*4,1.54f,z-1.94f,.9f,.8f,.14f);
            b(DUNKEL,x+s*2,.47f,z+1,.55f,.94f,.98f);
            b(STAHL,x+s*2,1.3f,z+1,.22f,1.2f,.24f);
        }
        b(DUNKEL,x,.54f,z-5,.45f,1.1f,.9f);
    }

    private void mast(float x,float z) {
        b(STAHL,x,8,z,.4f,16,.4f);
        b(DUNKEL,x,16,z,5,1.4f,.6f);
        b(WEISS,x,16,z,4.7f,1,.68f);
    }

    private void zaun(float x,float z) {
        r.art(Stift.LEICHT);
        b(STAHL,x,1.2f,z,.14f,2.4f,.14f);
        for(int i=0;i<3;i++) b(STAHL,x,.4f+.9f*i,z,8,.09f,.08f);
    }

    private void wagen(float x,float z,boolean tank) {
        b(0xf09b18,x,.8f,z,3,.8f,6);
        b(WEISS,x,1.7f,z-2,2.8f,1.45f,1.9f);
        b(GLAS,x,2,z-2.4f,2.84f,.72f,1.2f);
        if (tank) b(WEISS,x,2,z+1,2.5f,1.8f,3.8f);
        else for(int i=0;i<3;i++) b(i%2==0?ROT:STAHL,x,1.6f,z+i*1.2f,2.2f,.9f,1);
        for(int s=-1;s<=1;s+=2) for(int t=-1;t<=1;t+=2) b(DUNKEL,x+1.4f*s,.48f,z+t*1.9f,.42f,.96f,.96f);
    }
    private void autoAttrappe(float x,float z,int c) {
        b(c,x,.66f,z,1.9f,.78f,4.1f);
        b(GLAS,x,1.26f,z,1.65f,.6f,2.1f);
        b(c,x,1.6f,z,1.68f,.13f,2.1f);
        for(int s=-1;s<=1;s+=2) for(int t=-1;t<=1;t+=2) b(DUNKEL,x+s*.88f,.34f,z+t*1.28f,.3f,.68f,.72f);
    }
}
