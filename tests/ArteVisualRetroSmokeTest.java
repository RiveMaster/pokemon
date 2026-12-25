package Proyecto;

import java.awt.*;
import java.awt.image.BufferedImage;

/** Comprueba que el atlas gráfico realmente existe y se usa en el motor. */
public final class ArteVisualRetroSmokeTest {
    private ArteVisualRetroSmokeTest() {}

    public static void main(String[] args) throws Exception {
        for (String tema : new String[]{"Ruta","Duelo"}) {
            short[] pista=Musica.cargar(tema);
            assert pista.length>=24000*30;
            int pico=0;
            for(short valor:pista) pico=Math.max(pico,Math.abs((int)valor));
            assert pico>1000 && pico<32767;
        }
        var mezcla=new Musica.Mezcla(new short[]{1000,1000},new short[]{-1000});
        byte[] audio=new byte[30000];
        mezcla.llenar(audio,false,1);
        assert audio[29999]>0;
        mezcla.llenar(audio,true,1);
        assert audio[29999]<0;
        mezcla.llenar(audio,false,0);
        assert audio[29998]==0 && audio[29999]==0;

        for(int dex=1;dex<=1025;dex++){
            var frente=SpriteCollabUI.AtlasReserva.vista(dex,false);
            var espalda=SpriteCollabUI.AtlasReserva.vista(dex,true);
            assert frente!=null && espalda!=null && !mismosPixeles(frente,espalda);
            assert SpriteCollabUI.limites(frente,48,48,0)!=null;
            assert SpriteCollabUI.limites(espalda,48,48,0)!=null;
        }
        var hoja=new BufferedImage(64,32,BufferedImage.TYPE_INT_ARGB);
        assert SpriteCollabUI.limites(hoja,32,32,0)==null;
        hoja.setRGB(7,4,0xffffffff);
        hoja.setRGB(32+22,25,0xffffffff);
        assert SpriteCollabUI.limites(hoja,32,32,0).equals(new Rectangle(7,4,16,22));
        for(double factor:new double[]{0.58,1,1.8}) {
            var caja=SpriteCollabUI.encuadrar(260,180,120,40,factor);
            assert Math.abs(caja.width-3*caja.height)<=2;
            assert caja.y+caja.height==170 && caja.x>=0 && caja.y>=0;
            assert caja.equals(SpriteCollabUI.encuadrar(260,180,60,20,factor));
        }
        assert ArteVisualRetro.disponible() : "Falta Tiles/VisualRetro.png";
        BufferedImage base = ArteVisualRetro.suelo(0, null);
        BufferedImage camino = ArteVisualRetro.suelo(1, null);
        assert base != null && base.getWidth() == 16 && base.getHeight() == 16;
        assert camino != null && camino.getHeight() == 16;
        assert !mismosPixeles(base, camino) : "El suelo y el camino tienen que ser diferentes";

        for (String tipo : new String[]{"CENTRO_POKEMON", "TIENDA", "GIMNASIO", "CASA"}) {
            BufferedImage edificio = ArteEdificios.crear(tipo, 5, 4, 1);
            assert edificio.getWidth() == 80 && edificio.getHeight() == 64;
            assert edificio.getRGB(35, 20) != 0 : "Fachada vacía para " + tipo;
        }

        SpriteJugador2D jugador = SpriteJugador2D.cargar();
        assert jugador.esPersonalizado() : "El protagonista debe utilizar el atlas nuevo";
        for (int direccion = 0; direccion < 4; direccion++)
            for (int paso = 0; paso < 3; paso++)
                assert jugador.fotograma(direccion, paso) != null;

        BufferedImage fondo = new BufferedImage(640, 320, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = fondo.createGraphics();
        ArteVisualRetro.pintarFondoCombate(g, 640, 320);
        g.dispose();
        assert fondo.getRGB(30, 20) != fondo.getRGB(30, 300);
        System.out.println("ArteVisualRetroSmokeTest: atlas, fachadas, entrenador y batalla OK");
    }

    private static boolean mismosPixeles(BufferedImage a, BufferedImage b) {
        for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++)
            if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
        return true;
    }
}
