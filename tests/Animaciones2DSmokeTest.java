package Proyecto;

import java.awt.image.BufferedImage;

/** Verifica fotogramas y compatibilidad de sprites sin abrir una ventana Swing. */
public final class Animaciones2DSmokeTest {
    private Animaciones2DSmokeTest() { }

    public static void main(String[] args) throws Exception {
        SpriteJugador2D original = SpriteJugador2D.provisional();
        assert !original.esPersonalizado();
        assert original.fotograma(SpriteJugador2D.FRENTE, 0).getWidth() == 16;
        assert original.fotograma(SpriteJugador2D.ESPALDA, 1).getHeight() == 16;

        // Las poses deben dibujar formas distintas, no desplazar un PNG idéntico.
        assert !iguales(original.fotograma(SpriteJugador2D.FRENTE, 0),
                original.fotograma(SpriteJugador2D.ESPALDA, 0));
        assert !iguales(original.fotograma(SpriteJugador2D.FRENTE, 1),
                original.fotograma(SpriteJugador2D.FRENTE, 2));
        assert !iguales(original.fotograma(SpriteJugador2D.IZQUIERDA, 0),
                original.fotograma(SpriteJugador2D.DERECHA, 0));

        // Una hoja personal de 3 columnas y 4 filas respeta direcciones y pasos.
        BufferedImage hoja = new BufferedImage(48, 64, BufferedImage.TYPE_INT_ARGB);
        for (int fila = 0; fila < 4; fila++) for (int col = 0; col < 3; col++) {
            int color = 0xFF000000 | (fila << 12) | (col << 4);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
                hoja.setRGB(col * 16 + x, fila * 16 + y, color);
        }
        SpriteJugador2D personalizado = SpriteJugador2D.desdeHoja(hoja);
        assert personalizado.esPersonalizado();
        for (int fila = 0; fila < 4; fila++) for (int col = 0; col < 3; col++) {
            int esperado = 0xFF000000 | (fila << 12) | (col << 4);
            assert personalizado.fotograma(fila, col).getRGB(0, 0) == esperado;
        }

        // Los PNG antiguos de una única pose siguen funcionando en cuatro direcciones.
        BufferedImage antiguo = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        antiguo.setRGB(5, 5, 0xFFFFAABB);
        SpriteJugador2D compatible = SpriteJugador2D.desdeHoja(antiguo);
        assert compatible.fotograma(SpriteJugador2D.ESPALDA, 2).getRGB(5, 5) == 0xFFFFAABB;

        SpriteJugador2D jugador = SpriteJugador2D.enPartida();
        assert jugador == SpriteJugador2D.enPartida() : "La entrada debe conservar la misma hoja";
        for (int dir=0; dir<4; dir++) for (int paso=0; paso<3; paso++) {
            BufferedImage calle = pintar(jugador,dir,paso,32,1);
            BufferedImage sala = pintar(jugador,dir,paso,16,2);
            assert iguales(calle,sala) : "Cambio de aspecto al cruzar la puerta";
            if (!jugador.esPersonalizado())
                assert iguales(calle,EntrenadorRegion2D.fotograma(dir,paso)) : "Cambió el entrenador regional";
        }
        for(int dir=0;dir<4;dir++){
            for(int paso=0;paso<3;paso++){
                BufferedImage pose=EntrenadorRegion2D.fotograma(dir,paso);
                assert !iguales(pose,EntrenadorRegion2D.fotograma(dir,paso+1)) : "Paso repetido";
                boolean apoyo=false;
                for(int x=0;x<32;x++){
                    assert pose.getRGB(x,0)==0 && pose.getRGB(x,47)==0 : "Sprite recortado";
                    apoyo |= pose.getRGB(x,46)!=0;
                }
                assert apoyo : "Los dos pies se levantan a la vez";
            }
        }
        Jugador personaje = new Jugador("Prueba", null, 1000);
        assert SpriteJugador2D.enPartida(personaje) == jugador;
        personaje.setGenero(Jugador.Genero.MUJER);
        var datos = new java.io.ByteArrayOutputStream();
        try (var salida = new java.io.ObjectOutputStream(datos)) {
            salida.writeObject(personaje);
        }
        try (var entrada = new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(datos.toByteArray()))) {
            personaje = (Jugador) entrada.readObject();
        }
        assert personaje.getGenero() == Jugador.Genero.MUJER;
        SpriteJugador2D mujer = SpriteJugador2D.enPartida(personaje);
        for(int dir=0;dir<4;dir++)for(int paso=0;paso<3;paso++){
            assert iguales(pintar(mujer,dir,paso,32,1),pintar(mujer,dir,paso,16,2));
            if (!jugador.esPersonalizado())
                assert !iguales(mujer.fotograma(dir,paso),jugador.fotograma(dir,paso));
            else assert mujer == jugador;
        }
        personaje.setGenero(Jugador.Genero.HOMBRE);
        assert SpriteJugador2D.enPartida(personaje) == jugador;
        BufferedImage vista = pintar(personalizado,2,1,16,2);
        assert vista.getRGB(16,15)==0 && vista.getRGB(16,47)==personalizado.fotograma(2,1).getRGB(8,15)
                : "Una hoja cuadrada no debe estirarse";

        boolean rechaza = false;
        try { SpriteJugador2D.desdeHoja(new BufferedImage(17, 16, BufferedImage.TYPE_INT_ARGB)); }
        catch (IllegalArgumentException ex) { rechaza = true; }
        assert rechaza : "No deben cortarse PNG de dimensiones inválidas";
        System.out.println("Animaciones2DSmokeTest: 4 direcciones, pasos y PNG antiguos OK");
    }

    private static BufferedImage pintar(SpriteJugador2D sprite,int dir,int paso,int tam,int escala) {
        BufferedImage img = new BufferedImage(32,48,BufferedImage.TYPE_INT_ARGB);
        var g = img.createGraphics();
        g.scale(escala,escala);
        sprite.pintar(g,dir,paso,0,tam/2,tam);
        g.dispose();
        return img;
    }

    private static boolean iguales(BufferedImage a, BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        for (int y = 0; y < a.getHeight(); y++)
            for (int x = 0; x < a.getWidth(); x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
        return true;
    }
}
