package Proyecto;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import static Proyecto.InterioresAtlasUsuario.*;

/** Pixel art original de interiores. Sprites de esta clase disponibles bajo CC0 1.0. */
final class ArteInterior {
    private static final int TINTA=0x324359, LUZ=0xfff8dd, ORO=0xffc15a, AGUA=0x65d4d7;
    private final Graphics2D g;
    private final int acento;
    private final Tipo tipo;

    static BufferedImage dibujar(Interior sala) {
        BufferedImage fondo=new BufferedImage(ANCHO*TILE,ALTO*TILE,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=fondo.createGraphics();
        try {
            ArteInterior arte=new ArteInterior(g,sala.tipo());
            arte.suelo();
            arte.detalles(sala);
            for(Mueble m:sala.muebles()){
                g.setColor(new Color(24,38,61,64));
                g.fillRoundRect(m.x()*TILE-1,(m.y()+m.alto())*TILE-6,m.ancho()*TILE+3,9,6,6);
                arte.mueble(m);
            }
        } finally { g.dispose(); }
        return fondo;
    }

    private ArteInterior(Graphics2D g,Tipo tipo) {
        this.g=g;
        this.tipo=tipo;
        acento=switch(tipo){
            case CASINO -> 0xa73055;
            case GOBIERNO -> 0x35578b;
            case CASA -> 0x318e80;
            case CENTRO_POKEMON -> 0xe45461;
            case GIMNASIO -> 0x805ac1;
            case TIENDA -> 0x3684cd;
        };
    }

    private void rect(int x,int y,int w,int h,int color) {
        g.setColor(new Color(color));
        g.fillRect(x,y,w,h);
    }

    private void caja(int x,int y,int w,int h,int color) {
        rect(x,y,w,h,TINTA);
        rect(x+1,y+1,w-2,h-2,color);
        rect(x+2,y+1,w-4,1,LUZ);
    }

    static void marcar(Graphics2D g,Mueble m){
        if(m==null) return;
        int x=m.x()*TILE+m.ancho()*TILE/2, y=m.y()*TILE-12;
        for(int i=0;i<6;i++){
            g.setColor(new Color(TINTA));
            g.fillRect(x-5+i,y+i,11-2*i,1);
            if(i<4){
                g.setColor(new Color(ORO));
                g.fillRect(x-3+i,y+i,7-2*i,1);
            }
        }
    }

    private void alfombra(int x,int y,int w,int h,int color,int borde){
        rect(x,y,w,h,TINTA);
        rect(x+1,y+1,w-2,h-2,color);
        rect(x+3,y+3,w-6,h-6,borde);
        rect(x+4,y+4,w-8,h-8,color);
        for(int a:new int[]{x+5,x+w-8})for(int b:new int[]{y+5,y+h-8})
            rect(a,b,3,3,borde);
    }

    private void suelo() {
        rect(0,0,288,208,TINTA);
        for(int y=32;y<192;y+=16) for(int x=16;x<272;x+=16){
            boolean par=(x+y)%32==0;
            switch(tipo){
                case CASA -> {
                    for(int j=0;j<16;j+=8){
                        rect(x,y+j,16,8,0xc17b51);
                        rect(x,y+j,16,7,par?0xf0b77a:0xf5c183);
                        rect(x,y+j,16,1,0xffd69a);
                        if((x/16+y/8+j/8)%3==0)rect(x,y+j,1,7,0xcd875d);
                        rect(x+(par?2:9),y+j+4,5,1,0xe6a66f);
                    }
                }
                case CASINO -> {
                    rect(x,y,16,16,par?0x553455:0x603957);
                    rect(x+7,y+6,2,4,0xbe7866);
                    rect(x+6,y+7,4,2,0xbe7866);
                }
                case GIMNASIO -> {
                    rect(x,y,16,16,0x444c70);
                    rect(x,y,15,15,par?0x687299:0x626b92);
                    rect(x+1,y+1,13,1,0x8693b2);
                }
                default -> {
                    int claro=tipo==Tipo.TIENDA?0xc7e5df:tipo==Tipo.GOBIERNO?0xddd8cc:0xf0e3d7;
                    rect(x,y,16,16,0xb7c7cb);
                    rect(x,y,15,15,par?0xf4f5ea:claro);
                    rect(x,y,15,1,LUZ);
                }
            }
        }
        switch(tipo){
            case CASA -> alfombra(92,88,104,61,0x4c9f8c,0xffdc90);
            case CENTRO_POKEMON -> {
                alfombra(112,80,78,33,0xe67a71,LUZ);
                for(int x:new int[]{126,176}) {
                    rect(x-5,95,11,3,LUZ);
                    rect(x-1,91,3,11,LUZ);
                }
            }
            case TIENDA -> {
                for(int x:new int[]{27,187})alfombra(x,60,58,43,0x548fb0,LUZ);
                for(int x:new int[]{112,180})for(int y=100;y<=140;y+=16){
                    rect(x,y,6,2,acento);
                    rect(x+2,y-2,2,2,acento);
                }
            }
            case GIMNASIO -> {
                alfombra(38,63,226,113,0x51497e,ORO);
                for(int x:new int[]{86,209})rect(x,72,2,95,0xb5aff1);
                rect(88,121,121,2,LUZ);
            }
            case CASINO -> {
                for(int x:new int[]{36,180})alfombra(x,86,72,70,0x852d4a,ORO);
                alfombra(125,75,54,94,0x973451,ORO);
            }
            case GOBIERNO -> alfombra(102,74,85,96,acento,ORO);
        }
        for(int x=16;x<272;x+=16){
            rect(x,4,16,26,0x93aebc);
            rect(x,6,15,16,0xffedc4);
            rect(x,22,16,5,acento);
            rect(x,32,16,3,0x85a4b0);
        }
        for(int x:new int[]{32,100,188,240}){
            if(tipo==Tipo.TIENDA)continue;
            if(tipo==Tipo.CASINO || tipo==Tipo.GIMNASIO){
                caja(x-1,5,18,18,acento);
                for(int j=0;j<4;j++)rect(x+j*2,23+j,16-4*j,1,acento);
                emblema(x+8,15);
                continue;
            }
            caja(x,8,16,12,AGUA);
            rect(x+2,10,5,5,0xc3f7ef);
            rect(x+7,9,2,10,LUZ);
            rect(x-1,19,18,2,0x6794a1);
            if(tipo==Tipo.CASA){
                for(int j:new int[]{x-3,x+14}){
                    rect(j,6,5,15,acento);
                    rect(j,15,5,2,ORO);
                }
            }
        }
        for(int x:new int[]{5,272}){
            rect(x,6,11,190,0x648097);
            rect(x+3,7,5,186,acento);
        }
        rect(12,193,264,5,acento);
        // Friso central y alfombra de salida.
        caja(128,4,48,25,acento);
        emblema(152,16);
        int inicio=tipo==Tipo.GIMNASIO?80:157;
        caja(128,inicio,48,210-inicio,acento);
        for(int x:new int[]{131,171})rect(x,inicio+2,2,207-inicio,ORO);
        for(int y=0;y<5;y++)rect(145+y,181+y,14-y*2,1,LUZ);
        rect(144,192,16,16,TINTA);
        for(int y=194;y<208;y+=4)rect(144,y,16,2,0x75859a);
        if(tipo==Tipo.GIMNASIO){
            for(int x:new int[]{96,192})for(int y=92;y<164;y+=16)rect(x,y,14,2,acento);
            caja(140,113,24,24,0x51497e);
            emblema(152,125);
        }
    }

    private void detalles(Interior sala){
        // Luz lateral bajo las ventanas y zócalos en sombra.
        for(int j=0;j<4;j++){
            g.setColor(new Color(27,39,62,47-j*10));
            g.fillRect(16+j*2,35,2,157);
            g.fillRect(270-j*2,35,2,157);
            g.fillRect(16,35+j*2,256,2);
        }
        if(tipo==Tipo.CASA || tipo==Tipo.GOBIERNO){
            g.setColor(new Color(255,255,194,61));
            for(int x:new int[]{32,100,188,240})for(int y=0;y<35;y++){
                g.fillRect(x-y/3,35+y,7,1);
                g.fillRect(x+9-y/3,35+y,7,1);
            }
        }
        switch(tipo){
            case CASA -> {
                if(sala.estudio()){
                    alfombra(78,96,134,54,0x596597,0xffd69a);
                    // Mapa mural de rutas entre lagos y montañas.
                    caja(115,3,68,28,0xae764c);
                    rect(118,5,62,23,0xa5cc7e);
                    rect(118,19,15,9,AGUA);
                    rect(128,24,17,4,AGUA);
                    for(int j=0;j<6;j++){
                        rect(155-j,7+j,1+j*2,1,0x826859);
                        rect(165-j,9+j,1+j*2,1,0x826859);
                    }
                    rect(124,12,20,2,LUZ);rect(144,12,2,10,LUZ);rect(144,21,28,2,LUZ);
                    for(int x:new int[]{124,144,170})caja(x-2,x==124?10:19,6,6,0xdf5347);
                    for(int x=88;x<208;x+=12)rect(x,106,5,2,ORO);
                }else{
                    for(int x:new int[]{91,182}){
                        caja(x,6,34,21,0xad6d43);
                        rect(x+2,8,30,16,AGUA);
                        rect(x+22,10,5,5,LUZ);
                        for(int j=0;j<11;j++)rect(x+14-j,13+j,1+2*j,1,0x44875c);
                        rect(x+2,21,30,3,0x8db952);
                    }
                }
            }
            case TIENDA -> {
                for(int x:new int[]{24,184}){
                    caja(x-1,3,66,20,0x28517a);
                    for(int j=0;j<8;j++){
                        int u=x+j*8, c=j%2==0?0x4c9fd6:LUZ;
                        rect(u,5,8,13,c);
                        rect(u+1,18,6,3,c);
                        rect(u,14,8,2,j%2==0?0x3977ae:0xe6b980);
                    }
                }
            }
            case CENTRO_POKEMON -> {
                for(int x:new int[]{60,203}){
                    caja(x,7,29,14,0x234963);
                    rect(x+2,14,8,1,AGUA);rect(x+10,10,1,5,AGUA);
                    rect(x+11,12,1,6,AGUA);rect(x+12,14,14,1,AGUA);
                }
            }
            case GIMNASIO -> {
                for(int d:new int[]{-1,1}){
                    for(int n=-25;n<=25;n++){
                        int y=(int)Math.round(Math.sqrt(625-n*n));
                        rect(152+n,125+d*y,2,2,LUZ);
                        rect(152+d*y,125+n,2,2,LUZ);
                    }
                    for(int x:new int[]{53,223})for(int j=0;j<3;j++)
                        rect(x,38+j*5,25,2,j==1?ORO:0xa897dc);
                }
            }
            case CASINO -> {
                for(int x:new int[]{16,230})for(int y=37;y<190;y++){
                    int w=8+Math.abs(110-y)/5;
                    rect(x==16?16:272-w,y,w,1,0x77203e);
                    for(int j=3;j<w;j+=7)rect(x==16?16+j:271-j,y,2,1,0xb7495c);
                }
            }
            case GOBIERNO -> {
                for(int x:new int[]{18,250}){
                    caja(x,32,20,12,0xc0ad99);
                    for(int j=0;j<3;j++)rect(x+2+j*6,33,3,9,LUZ);
                    caja(x-1,43,22,4,0xeac88c);
                }
            }
        }
    }

    /** Detalles ambientales animados sin volver a generar los suelos. */
    static void animar(Graphics2D g,Interior sala,int fase){
        ArteInterior a=new ArteInterior(g,sala.tipo());
        for(Mueble m:sala.muebles()){
            int x=m.x()*TILE,y=m.y()*TILE;
            switch(m.sprite()){
                case "TERMINAL","MAQUINA_AZUL","MAQUINA_CENTRO" ->
                        a.rect(x+22,y+m.alto()*16-8,4,2,fase%4<2?0x79ff9b:0x39727c);
                case "VITRINA" -> {
                    if(sala.tipo()==Tipo.CENTRO_POKEMON){
                        int n=fase<12?fase:23-fase;
                        a.rect(x+7+n,y+11,6,3,ORO);
                        a.rect(x+(fase<12?5:12)+n,y+10,2,5,0xf57b42);
                        a.rect(x+20,y+18-fase%13,2,2,LUZ);
                    }else if(fase%8<3){
                        a.rect(x+22,y+6,5,1,LUZ);
                        a.rect(x+24,y+4,1,5,LUZ);
                    }
                }
                case "MESA" -> {
                    if(sala.tipo()==Tipo.CASINO){
                        double angulo=fase*Math.PI/12;
                        a.rect(x+13+(int)(8*Math.cos(angulo)),y+25+(int)(8*Math.sin(angulo)),2,2,LUZ);
                    }
                }
            }
        }
    }

    private void emblema(int x,int y){
        switch(tipo){
            case GOBIERNO -> {
                for(int j=0;j<5;j++)rect(x-2*j,y-7+j,1+4*j,1,ORO);
                for(int j=-6;j<=6;j+=6)rect(x+j-1,y-2,3,8,LUZ);
                rect(x-9,y+6,19,2,ORO);
            }
            case CASINO -> {
                caja(x-7,y-7,15,15,LUZ);
                for(int j=-4;j<=4;j+=4)for(int k=-4;k<=4;k+=4)
                    if(Math.abs(j)==Math.abs(k))rect(x+j-1,y+k-1,3,3,acento);
            }
            case CENTRO_POKEMON -> {
                rect(x-7,y-2,14,5,LUZ);
                rect(x-2,y-7,5,15,LUZ);
            }
            case TIENDA -> {
                caja(x-4,y-7,9,8,acento);
                caja(x-7,y-3,15,10,ORO);
                rect(x-4,y,9,2,LUZ);
            }
            case CASA -> {
                for(int j=0;j<7;j++)rect(x-j,y-7+j,1+2*j,1,ORO);
                rect(x-5,y,11,6,LUZ);
                rect(x-1,y+2,3,4,acento);
            }
            case GIMNASIO -> {
                for(int j=-7;j<=7;j++){
                    int r=7-Math.abs(j);
                    rect(x-r,y+j,2*r+1,1,ORO);
                }
                rect(x-2,y-2,5,5,LUZ);
            }
        }
    }

    private void persona(int x,int y){
        int pelo=switch(tipo){
            case CENTRO_POKEMON -> 0x9c405b;
            case GOBIERNO -> 0x96a2b3;
            case GIMNASIO -> 0x46356c;
            case CASINO -> 0x3c3041;
            default -> 0x684039;
        };
        rect(x-6,y+9,13,9,TINTA);
        rect(x-5,y+10,11,7,acento);
        rect(x-1,y+10,3,5,LUZ);
        rect(x-6,y+1,13,8,TINTA);
        rect(x-5,y,11,11,TINTA);
        rect(x-5,y+2,11,6,pelo);
        rect(x-4,y+4,9,6,0xffca93);
        rect(x-3,y+6,2,2,TINTA);
        rect(x+2,y+6,2,2,TINTA);
        rect(x,y+9,2,1,0x98453f);
        rect(x-4,y+1,9,3,pelo);
        rect(x-5,y+3,5,2,pelo);
        if(tipo==Tipo.GOBIERNO){
            rect(x-5,y+5,11,3,TINTA);
            for(int j:new int[]{-4,2})rect(x+j,y+5,3,2,AGUA);
            rect(x,y+10,1,2,0xb53545);
        }else if(tipo==Tipo.CASINO){
            for(int j:new int[]{-3,1})rect(x+j,y+10,3,2,ORO);
            rect(x-4,y,9,1,0x875761);
        }else if(tipo==Tipo.GIMNASIO){
            for(int j=-4;j<5;j+=3)rect(x+j,y-2,2,4,pelo);
            rect(x-6,y+2,13,2,ORO);
        }else if(tipo!=Tipo.CASA){
            caja(x-5,y-3,11,6,tipo==Tipo.CENTRO_POKEMON?LUZ:acento);
            rect(x-1,y-2,3,4,acento);
            rect(x-2,y,5,1,ORO);
        }
    }

    private void mueble(Mueble m){
        int x=m.x()*16,y=m.y()*16;
        g.translate(x,y);
        switch(m.sprite()){
            case "MOSTRADOR","MESA" -> {
                boolean casa=m.sprite().equals("MESA");
                if(casa && tipo==Tipo.CASINO){
                    persona(24,0);
                    caja(1,13,46,34,0x884a37);
                    caja(0,11,48,31,ORO);
                    rect(2,13,44,27,0x21775d);
                    for(int j=0;j<12;j++){
                        double a=j*Math.PI/6;
                        rect(12+(int)Math.round(8*Math.cos(a)),24+(int)Math.round(8*Math.sin(a)),
                                4,4,j%2==0?0xc63947:TINTA);
                    }
                    rect(12,24,4,4,ORO);
                    for(int j=0;j<4;j++)for(int k=0;k<3;k++)
                        rect(26+k*6,16+j*5,5,4,(j+k)%2==0?0xe4514b:TINTA);
                    break;
                }
                int alto=casa?45:30;
                persona(24,0);
                caja(1,14,46,alto-14,casa?0xbe764a:acento);
                caja(0,12,48,casa?24:9,casa?0xf1b778:0xffe6bc);
                rect(5,alto-4,38,2,casa?0x925746:LUZ);
                if(casa){
                    caja(15,18,18,12,LUZ);
                    rect(23,19,1,10,0xdfb57b);
                }else{
                    caja(4,7,11,10,0x6a8da4);
                    rect(6,9,7,4,AGUA);
                    rect(35,13,8,3,ORO);
                    rect(37,11,4,2,ORO);
                }
            }
            case "MAQUINA_AZUL","MAQUINA_CENTRO","TERMINAL" -> {
                int h=m.sprite().equals("TERMINAL")?30:45;
                boolean cura=m.sprite().equals("MAQUINA_CENTRO");
                caja(2,1,28,h,0x7796af);
                caja(4,3,24,h-12,cura?acento:TINTA);
                if(cura) emblema(16,19);
                else {
                    rect(7,6,18,h-18,AGUA);
                    for(int j=9;j<h-12;j+=4)rect(9,j,8+j%6,1,LUZ);
                }
                caja(1,h-9,30,7,0xb8cdda);
                rect(6,h-6,13,2,TINTA);
                rect(22,h-6,4,2,ORO);
            }
            case "CORTINA" -> {
                caja(1,1,30,46,0x824831);
                for(int j=0;j<7;j++){
                    int v=3+j*6;
                    rect(5,v,22,5,0x9a583a);
                    rect(5,v,22,3,0xf6be7b);
                    rect(5,v,22,1,LUZ);
                    if(j%2==0)for(int u:new int[]{1,27})caja(u,v,4,6,ORO);
                }
                for(int j=0;j<5;j++)rect(15-j,17+j,2+j*2,1,TINTA);
                rect(14,22,4,5,TINTA);
            }
            case "DECORACION" -> {
                for(int j:new int[]{5,39})rect(j,26,4,6,TINTA);
                caja(2,2,44,26,acento);
                for(int j=0;j<3;j++){
                    caja(4+j*14,5,13,13,tipo==Tipo.CASA?0xe89661:0x8db6cd);
                    caja(4+j*14,17,13,8,tipo==Tipo.CASA?0xffbe80:0xb6d5e0);
                }
                for(int j:new int[]{0,42})caja(j,13,6,14,acento);
                if(tipo==Tipo.CENTRO_POKEMON && m.x()==10){
                    persona(24,2);
                    for(int j:new int[]{18,25})caja(j,19,6,7,0x404778);
                }
            }
            case "CAJA_MADERA" -> {
                for(int j:new int[]{0,24}){
                    caja(j,4,24,27,0xb77546);
                    for(int k=0;k<4;k++)rect(j+2,7+5*k,20,4,0xe6a55a);
                    for(int k=0;k<18;k++)rect(j+2+k,8+k,3,2,0xffd78b);
                }
            }
            case "VITRINA" -> {
                caja(1,0,30,31,0x705349);
                caja(2,1,28,24,0x47738d);
                rect(4,3,24,3,0x94dce1);
                if(tipo==Tipo.GIMNASIO){
                    caja(6,8,20,7,ORO);
                    caja(10,6,12,11,ORO);
                    rect(14,15,4,5,ORO);
                    rect(9,20,14,2,ORO);
                }else if(tipo==Tipo.CENTRO_POKEMON || tipo==Tipo.CASA){
                    rect(4,5,24,18,tipo==Tipo.CASA?0x82c38e:0x4398b4);
                    rect(4,21,24,2,ORO);
                    for(int u:new int[]{6,10,21,24}){
                        rect(u,13+u%5,2,8-u%5,0x2a7552);
                        rect(u-1,12+u%5,3,3,0x90d764);
                    }
                }else emblema(16,14);
                rect(5,4,2,7,LUZ);
                rect(5,27,22,2,ORO);
            }
            case "ESTANTERIA" -> libros(32);
            case "MACETA" -> {
                caja(8,18,16,13,0xde7655);
                caja(6,17,20,6,0xf3a063);
                rect(14,11,4,10,0x255e54);
                for(int[] p:new int[][]{{1,6},{17,6},{9,0},{9,10}}){
                    int u=p[0],v=p[1];
                    for(int j=0;j<12;j++){
                        int borde=j<3 ? 4-j : j>8 ? j-8 : 0;
                        rect(u+borde,v+j,14-borde*2,1,TINTA);
                        if(j>0 && j<11)rect(u+borde+1,v+j,12-borde*2,1,j<7?0x55ac67:0x287359);
                    }
                    rect(u+4,v+2,5,2,0xb6df69);
                    rect(u+2,v+4,3,3,0x92d867);
                }
            }
            case "CAMA" -> {
                caja(1,0,30,32,0xad6d43);
                caja(3,3,26,26,LUZ);
                caja(6,4,20,8,0xffedce);
                caja(3,12,26,17,acento);
                rect(5,15,22,3,AGUA);
            }
            default -> {
                if(tipo==Tipo.GOBIERNO || tipo==Tipo.CASA){libros(48);break;}
                int w=m.sprite().startsWith("ESTANTERIA_")?46:30;
                caja(1,0,w,31,0xb27550);
                for(int j=4;j<=16;j+=12){
                    rect(3,j,w-4,10,TINTA);
                    for(int k=5;k<w-5;k+=7){
                        int color=switch((k+j)%5){
                            case 0 -> 0xec6667;
                            case 1 -> AGUA;
                            case 2 -> acento;
                            default -> ORO;
                        };
                        rect(k+1,j+1,3,3,LUZ);
                        rect(k,j+3,5,6,color);
                        rect(k+1,j+4,2,2,LUZ);
                    }
                }
            }
        }
        g.translate(-x,-y);
    }

    private void libros(int ancho){
        caja(0,0,ancho,31,0xa46b47);
        for(int y:new int[]{3,16}){
            rect(2,y,ancho-4,11,TINTA);
            for(int x=3;x<ancho-5;x+=4){
                int alto=8+(x+y)%4;
                rect(x,y+11-alto,3,alto,(x+y)%3==0?ORO:(x+y)%3==1?0xe25b53:AGUA);
                rect(x,y+4,3,1,LUZ);
            }
        }
    }
}
