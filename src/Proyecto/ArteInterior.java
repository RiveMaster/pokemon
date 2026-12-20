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
            for(Mueble m:sala.muebles()) arte.mueble(m);
        } finally { g.dispose(); }
        return fondo;
    }

    private ArteInterior(Graphics2D g,Tipo tipo) {
        this.g=g;
        this.tipo=tipo;
        acento=switch(tipo){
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

    private void suelo() {
        boolean madera=tipo==Tipo.CASA;
        rect(0,0,288,208,TINTA);
        for(int y=2;y<12;y++) for(int x=1;x<17;x++){
            int base=madera?0xd89a69:0xa6c5cc;
            int luz=madera?0xf8ce91:0xe9f3ee;
            rect(x*16,y*16,16,16,base);
            rect(x*16,y*16,15,15,(x+y)%2==0?luz:madera?0xf4bf83:0xd9eae9);
            rect(x*16,y*16,15,1,LUZ);
            if(madera)rect(x*16,y*16+8,16,1,base);
        }
        for(int x=16;x<272;x+=16){
            rect(x,4,16,26,0x93aebc);
            rect(x,6,15,16,0xffedc4);
            rect(x,22,16,5,acento);
            rect(x,32,16,3,0x85a4b0);
        }
        for(int x:new int[]{32,100,188,240}){
            caja(x,8,16,12,AGUA);
            rect(x+2,10,5,5,0xc3f7ef);
            rect(x+7,9,2,10,LUZ);
            rect(x-1,19,18,2,0x6794a1);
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

    private void emblema(int x,int y){
        switch(tipo){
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
        int pelo=tipo==Tipo.CENTRO_POKEMON?0x9c405b:0x684039;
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
        if(tipo!=Tipo.CASA){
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
            case "MACETA" -> {
                caja(8,18,16,13,0xde7655);
                caja(6,17,20,6,0xf3a063);
                for(int[] p:new int[][]{{2,8},{16,7},{9,0},{9,11}}){
                    caja(p[0],p[1],13,10,0x37926a);
                    rect(p[0]+2,p[1]+2,6,3,0x98d863);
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
}
