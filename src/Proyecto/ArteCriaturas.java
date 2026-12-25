package Proyecto;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Random;

/** Criaturas originales de reserva para partidas sin ilustraciones externas. */
final class ArteCriaturas {
    private ArteCriaturas() {}

    private static Color tono(String tipo) {
        return new Color(switch (tipo==null ? "" : tipo.toLowerCase(Locale.ROOT)) {
            case "bug" -> 0x92be40;
            case "grass" -> 0x43b980;
            case "water" -> 0x389be0;
            case "fire" -> 0xef6846;
            case "ice" -> 0x72d9df;
            case "electric" -> 0xe9b438;
            case "fairy" -> 0xf68ab8;
            case "psychic" -> 0xdc559a;
            case "poison" -> 0xae68ce;
            case "ghost" -> 0x8160ae;
            case "dragon" -> 0x6365d2;
            case "flying" -> 0x76abd2;
            case "steel" -> 0x819cae;
            case "dark" -> 0x585578;
            case "fighting" -> 0xc0494c;
            case "rock" -> 0xb39266;
            case "ground" -> 0xdb9043;
            default -> 0xb69888;
        });
    }

    static BufferedImage crear(PokemonBase base,boolean espalda,boolean brillante) {
        var azar=new Random(base.getNombre().hashCode()*7919L);
        Color tinta=new Color(0x272339), claro=new Color(0xffedc4);
        Color piel=tono(base.getTipo1());
        if (brillante) piel=Color.getHSBColor(azar.nextFloat(),.56f,.96f);
        Color acento=base.getTipo2()==null ? Color.getHSBColor(azar.nextFloat(),.58f,.96f) : tono(base.getTipo2());
        Color sombra=piel.darker();
        BufferedImage imagen=new BufferedImage(48,48,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=imagen.createGraphics();
        if (espalda) { g.translate(48,0); g.scale(-1,1); }
        int ancho=10+azar.nextInt(6), alto=9+azar.nextInt(5), y=39-alto;
        int cresta=azar.nextInt(4), alas=azar.nextInt(3), ojos=4+azar.nextInt(3);
        for (int lado : new int[]{-1,1}) {
            int pie=24+lado*(ancho-4);
            g.setColor(tinta); g.fillOval(pie-5,36,11,7);
            g.setColor(acento); g.fillOval(pie-4,37,9,4);
            Graphics2D a=(Graphics2D)g.create();
            a.translate(24,y); a.scale(lado,1);
            a.setColor(tinta);
            if (alas==0) {
                a.fillPolygon(new int[]{6,22,18,21,10},new int[]{0,-10,0,1,9},5);
                a.setColor(acento);
                a.fillPolygon(new int[]{8,20,16,19,10},new int[]{1,-7,1,2,7},5);
            } else {
                a.fillOval(ancho-4,-3,10,11);
                a.setColor(sombra); a.fillOval(ancho-3,-2,8,9);
                a.setColor(acento); a.fillOval(ancho-2,-1,6,5);
            }
            a.translate(0,-alto);
            a.setColor(tinta);
            if (cresta==0) {
                a.fillOval(3,-9,10,13);
                a.setColor(acento); a.fillOval(4,-8,8,11);
                a.setColor(claro); a.fillRect(6,-6,3,2);
            } else if (cresta==1) {
                a.fillPolygon(new int[]{1,13,10},new int[]{2,-10,5},3);
                a.setColor(acento); a.fillPolygon(new int[]{3,11,9},new int[]{2,-6,4},3);
            } else {
                int punta=cresta==2 ? 11 : 4;
                a.fillRect(punta-1,-6,3,10); a.fillOval(punta-3,-10,7,7);
                a.setColor(acento); a.fillOval(punta-2,-9,5,5);
            }
            a.dispose();
        }
        g.setColor(tinta); g.fillRoundRect(23-ancho,y-alto-1,2*ancho+2,2*alto+3,ancho+3,alto+4);
        g.setColor(sombra); g.fillRoundRect(24-ancho,y-alto,2*ancho,2*alto+1,ancho+2,alto+3);
        g.setColor(piel); g.fillRoundRect(24-ancho,y-alto,2*ancho-2,2*alto-3,ancho+2,alto+3);
        g.setColor(piel.brighter()); g.fillRect(20-ancho/3,y-alto+2,6,2);
        int marcas=1+azar.nextInt(3);
        for(int i=0;i<marcas;i++) {
            g.setColor(acento); g.fillOval(22+(2*i-marcas+1)*4,y-alto+3,4,4);
        }
        if (espalda) {
            g.setColor(tinta); g.fillOval(17,y-2,14,12);
            g.setColor(acento); g.fillOval(18,y-1,12,10);
            g.setColor(claro); g.fillRect(22,y+1,4,5); g.fillRect(20,y+3,8,2);
        } else {
            for(int lado : new int[]{-1,1}) {
                int x=23+lado*ojos;
                g.setColor(tinta); g.fillRoundRect(x-2,y-2,4,6,2,2);
                g.setColor(Color.WHITE); g.fillRect(x-1,y-2,2,2);
                g.setColor(claro); g.fillRect(x-2,y+5,4,2);
            }
            g.setColor(tinta); g.fillRect(21,y+4,4,2);
        }
        g.dispose();
        return imagen;
    }
}
