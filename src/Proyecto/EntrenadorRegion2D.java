package Proyecto;

import java.awt.image.BufferedImage;

/** Pixel art original del excursionista. Cada carácter representa un píxel. */
public final class EntrenadorRegion2D {
    public static final int ANCHO=32, ALTO=48;
    private static final BufferedImage[][] FRAMES=new BufferedImage[4][3];

    private static int color(char c) {
        return 0xff000000 | switch(c) {
            case '#' -> 0x232039;
            case 'h' -> 0x483143;
            case 'H' -> 0x764647;
            case 's' -> 0xcb7460;
            case 'p' -> 0xffba82;
            case 'P' -> 0xffda9f;
            case 'w' -> 0xfff5dc;
            case 'r' -> 0x9c2547;
            case 'R' -> 0xe84149;
            case 'L' -> 0xff8261;
            case 'a' -> 0x974737;
            case 'o' -> 0xf39934;
            case 'O' -> 0xffda68;
            case 'b' -> 0x263967;
            case 'B' -> 0x2862a2;
            case 'C' -> 0x54a6d7;
            case 't' -> 0x147679;
            case 'T' -> 0x45e1be;
            case 'd' -> 0x414568;
            case 'D' -> 0x70759a;
            default -> throw new IllegalArgumentException("Color desconocido " + c);
        };
    }

    private static final String FRENTE="""
        ..........######..........
        .......###rrrrrr###.......
        .....##rRLLLLLRRRrr##.....
        ....#rRLLLLRRRRRRRRrr#....
        ...#rRLLRRRRRwwRRRRRrr#...
        ...#RLLRRRRRwwwwRRRRrr#...
        ..#rRLRRRRRwwRRwwRRRRrr#..
        ..#rRRRRRRwwRRRRwwRRRrr#..
        ..#rRRRRRRRRRRRRRRRRrrr#..
        ..#rrr##############rrr#..
        ..#r##RRRLLLLLLRRRRR##r#..
        ..##rRRRRRRRRRRRRRRRrr##..
        .##rrr##############rrr##.
        .#h###HhsssssssssshH###h#.
        #hHhhHHsppppppppppsHHhhHh#
        .#hhHhsp###pPPp###pshHhh#.
        .##hhhpPww#PPPPww#Pphhh##.
        #ps#hhpPw##PPPPw##Pphh#sp#
        #ppshhpPwbbPPPPwbbPphhspp#
        .#ssh#pppppPPPPppppp#hss#.
        ..##h#psspPPPPPPpssp#h##..
        ...##h#ppPPPssPPPpp#h##...
        .....###sppPPPPpps###.....
        ........##ssssss##........
        ..........######..........
        """;
    private static final String ESPALDA="""
        ..........######..........
        .......###rrrrrr###.......
        .....##rRLLLLLRRRrr##.....
        ....#rRLLLRRRRRRRRRrr#....
        ...#rRLLRRRRRRRRRRRRrr#...
        ...#RLLRRRRRRRRRRRRRrr#...
        ..#rRLRRRRRRRRRRRRRRRrr#..
        ..#rRRRRRRRRRRRRRRRRRrr#..
        ..#rRRRRRRrrrrrrRRRRrrr#..
        ..#rRRRRr########rRRrrr#..
        ..#rrRRr#hHHHHhhh#rrrra#..
        ..#rrrrr#hhhhhhhh#rrrrr#..
        ..##rrrrrwwwwwwwwrrrrr##..
        .#hH##################Hh#.
        #hHhhHHHHhhhhhhhhHHHhhhHh#
        .#hhHHhhHHHhhHhhhHHhhHhh#.
        .##hhhHHhhhhHHHhhhhHhhh##.
        #ps#hhhhhhHhhhhhHHhhhh#sp#
        #ppshh#hhhhhhhhhhhh#hhspp#
        .#ssh##hh#hhhhhh#hh##hss#.
        ..##h#hh##hh##hh##hh#h##..
        ...##hh#shh#ss#hhs#hh##...
        .....###s##ssss##s###.....
        ........##ssssss##........
        ..........######..........
        """;
    private static final String PERFIL="""
        ............######........
        .........###rrrrrr###.....
        .......##rRLLLLRRRrrr##...
        ......#rRLLLRRRRRRRRRrr#..
        .....#rRLLRRRRRRRRRRRRrr#.
        .....#RLLRRRRRRRRRRRRRrr#.
        ....#rRLRRRRRRRRRRRRRRRrr#
        ....#rRRRRRRRRRRRRRRRRRrr#
        ....#rRRRRRRRRRRRRRRRRrrr#
        ...#######RRRRRRRRRRRrrrr#
        .##RLLLLRR###RRRRRRrrrrr##
        #RRRRRRRRRRrr###########h#
        #rrrrr######rrrHHHHhhhHhh#
        .#####sspphh###hhHHHHhhh#.
        .....#ppppHHhhhHHhhhhHHhh#
        .....#p###pHhhhhhHHhhhh##.
        .....#Pww#phhhssshhhhhh#..
        ....#pPw##Pphspppshhhhhh#.
        ....#pPw##PphspPpshh#hh#..
        .....#ppppPphhssshhh##h#..
        .....#psspPPPp##hhh##.#...
        ......#ppPPPPppshh#h#.....
        .......#spppppss##.#......
        ........##ssssss#.........
        ..........######..........
        """;

    private static final String CHAQUETA="""
        ...############...
        ..#CTTTTTTTTTTt#..
        .#CotttTTTTtttoB#.
        #CCoabttTTttbaoBB#
        #BBOoBbttttbBoOBb#
        .#BOoCBbwwbBBoOb#.
        ..#ooCBbwwbBBoo#..
        ..#aaBBbwwbBBaa#..
        ..#BCBBbwwbBBBB#..
        ..#BBbbbwwbbbBb#..
        ..#bbBCBwwBBBbb#..
        ...############...
        """;
    private static final String MOCHILA="""
        ...############...
        ..#CTTTTTTTTTTt#..
        .#Ctt########ttB#.
        #CB##OOOOOOOo##Bb#
        #BB#OOoooooooa#Bb#
        .#B#Oooowwoooa#b#.
        ..#aoooowwooooa#..
        ..#a##########a#..
        ..#a#OOOOOOoo#a#..
        ..#a#ooaaaaoo#a#..
        ..#a#oooooooa#a#..
        ...#aaaaaaaaaa#...
        ....##########....
        """;
    private static final String LADO="""
        ...############....
        ..#TTTTTTTTTttt##..
        .#Ttttttttttt#OOo#.
        .#tBCBBBBBBb#Ooooa#
        .#wBCBoaaBBb#Ooooa#
        #wwBBoaooab#Oooooa#
        #wBBBBBboaB#aaaaaa#
        #wBBBBBBbaB#OOOooa#
        #wBBBBBBBBb#oooooa#
        #wBbbbbbBBb#ooaooa#
        .#BBBBBBBBb#aaaaa#.
        ..###############..
        """;
    private static final String BRAZO="""
        ..###..
        .#CCB#.
        #CCBBb#
        #CBBBb#
        #BBBbb#
        #Bbbb#.
        #ttTt#.
        #ppps#.
        #PPps#.
        .#ss#..
        ..##...
        """;
    private static final String PIERNA="""
        .######.
        .#DDdd#.
        .#Dddd#.
        .#dddb#.
        .#bbb##.
        .#RRrr#.
        #LLRrr#.
        #wwwwd#.
        #######.
        """;
    private static final String BOTA="""
        ...######.
        ...#DDdd#.
        ...#Dddd#.
        ...#dddb#.
        ..##bbb##.
        .#RRwwrr#.
        #LLRRRrr#.
        #wwwwwwd#.
        #########.
        """;

    static {
        for(int dir=0;dir<4;dir++)
            for(int paso=0;paso<3;paso++)
                FRAMES[dir][paso]=dibujar(dir,paso);
    }
    private EntrenadorRegion2D() { }
    public static BufferedImage fotograma(int direccion,int paso) {
        return FRAMES[Math.max(0,Math.min(3,direccion))][Math.floorMod(paso,3)];
    }

    private static BufferedImage dibujar(int dir,int paso) {
        BufferedImage im=new BufferedImage(ANCHO,ALTO,BufferedImage.TYPE_INT_ARGB);
        int y=paso==0?2:1;
        int avance=paso==0?0:paso==1?1:-1;
        capa(im,".############.\n#dddddddddddd#\n#ddddd##ddddd#",9,36,false);
        if(dir==SpriteJugador2D.IZQUIERDA || dir==SpriteJugador2D.DERECHA){
            int distancia=avance==0?1:5;
            capa(im,BOTA,10-distancia,38-(avance<0?2:0),false);
            capa(im,BOTA,10+distancia,38-(avance>0?2:0),false);
            capa(im,BRAZO,11-4*avance,y+26,false);
            capa(im,LADO,7,y+24,false);
            capa(im,BRAZO,12+4*avance,y+26,false);
            capa(im,PERFIL,2,y,false);
            if(dir==SpriteJugador2D.DERECHA){
                for(int fila=0;fila<ALTO;fila++)for(int x=0;x<ANCHO/2;x++){
                    int opuesto=ANCHO-1-x, pixel=im.getRGB(x,fila);
                    im.setRGB(x,fila,im.getRGB(opuesto,fila));
                    im.setRGB(opuesto,fila,pixel);
                }
            }
        }else{
            boolean espalda=dir==SpriteJugador2D.ESPALDA;

            capa(im,PIERNA,8,38-Math.max(0,-avance)*2,false);
            capa(im,PIERNA,16,38-Math.max(0,avance)*2,true);
            capa(im,BRAZO,5,y+26-avance,false);
            capa(im,BRAZO,20,y+26+avance,true);
            capa(im,espalda?MOCHILA:CHAQUETA,7,y+24,false);
            capa(im,espalda?ESPALDA:FRENTE,3,y,false);
        }
        return im;
    }

    private static void capa(BufferedImage im,String dibujo,int x,int y,boolean reflejo){
        for(String fila:dibujo.split("\n")){
            for(int i=0;i<fila.length();i++){
                char c=fila.charAt(i);
                if(c!='.')im.setRGB(x+(reflejo?fila.length()-1-i:i),y,color(c));
            }
            y++;
        }
    }
}
