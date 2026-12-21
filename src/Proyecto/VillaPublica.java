package Proyecto;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Selección de ChaoticCherryCake y colaboradores. Ver Tiles/CREDITOS_VILLA.md. */
final class VillaPublica {
    private static final BufferedImage HOJA = cargar();
    private VillaPublica() {}

    private static BufferedImage cargar() {
        Path ruta = Path.of("Tiles", "VillaPublica.png");
        if (!Files.isRegularFile(ruta)) return null;
        try {
            BufferedImage img = ImageIO.read(ruta.toFile());
            if (img != null && img.getWidth() == 384 && img.getHeight() == 224) return img;
        } catch (IOException e) {
            System.err.println("No se pudo leer " + ruta + ": " + e.getMessage());
        }
        return null;
    }

    static boolean disponible() {
        AtlasCorregido atlas = AtlasCorregido.actual();
        return HOJA != null && (atlas == null || !atlas.paqueteCompleto());
    }

    private static void pintar(Graphics2D g, int x, int y, int w, int h,
                               int dx, int dy, int dw, int dh) {
        g.drawImage(HOJA, dx, dy, dx+dw, dy+dh, x, y, x+w, y+h, null);
    }

    static BufferedImage terreno(String tipo, int variante) {
        BufferedImage imagen = new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = imagen.createGraphics();
        try {
            switch (tipo) {
                case "CESPED" -> pintar(g,48,96,16,16,0,0,32,32);
                case "CESPED_OSCURO" -> {
                    pintar(g,48,96,16,16,0,0,32,32);
                    pintar(g,64,96,16,16,0,0,32,32);
                }
                case "HIERBA_ALTA" -> {
                    // Matas propias en dos filas escalonadas, con sombra y puntas claras.
                    g.setColor(new Color(0x489c58));
                    g.fillRect(0,0,32,32);
                    for (int y=0;y<32;y+=16) for (int i=-1;i<3;i++) {
                        int x=i*16+(y==0 ? 0 : 8);
                        g.setColor(new Color(0x216c48));
                        g.fillRect(x+2,y+8,12,6);
                        g.fillRect(x+4,y+14,8,2);
                        for (int j=0;j<3;j++) {
                            int px=x+j*6, py=y+(j==1 ? 0 : 4);
                            g.setColor(new Color(0x216c48));
                            g.fillRect(px,py,4,8);
                            g.setColor(new Color(0x81d348));
                            g.fillRect(px,py,2,4);
                            g.fillRect(px+2-j,py+4,2,4);
                            g.setColor(new Color(0xb7e659));
                            g.fillRect(px,py,2,2);
                        }
                    }
                }
                case "FLORES" -> pintar(g,80,96,16,16,0,0,32,32);
                case "ARBOL", "ARBOL2" -> {
                    int x = tipo.equals("ARBOL2") ? 144 : 96;
                    pintar(g,x,tipo.equals("ARBOL") && variante%3==0 ? 144 : 96,48,48,0,0,32,32);
                }
                case "ARBUSTO" -> pintar(g,192,96,32,32,0,0,32,32);
                case "CARTEL" -> pintar(g,224,96,32,24,0,6,32,24);
                case "FAROLA" -> pintar(g,256,96,16,16,0,0,32,32);
                default -> { return null; }
            }
            return imagen;
        } finally { g.dispose(); }
    }

    // Cada cuarto toma su borde del parche 3x3 de la hoja de 16 px.
    static BufferedImage camino(int vecinos) {
        BufferedImage img = new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        for (int j=0;j<2;j++) for (int i=0;i<2;i++) {
            int x = (vecinos & (i==0 ? 8 : 2)) != 0 ? 16 : i*32;
            int y = (vecinos & (j==0 ? 1 : 4)) != 0 ? 16 : j*32;
            pintar(g,x,96+y,16,16,16*i,16*j,16,16);
        }
        g.dispose();
        return img;
    }

    // Ancla la puerta, incluso cuando el edificio tiene un número par de casillas.
    private record Fachada(int x, int y, int ancho, int alto, int puerta) {}
    static BufferedImage edificio(String servicio, int ancho, int alto, int variante) {
        Fachada f = switch (servicio) {
            case "CENTRO_POKEMON" -> new Fachada(0,0,80,72,40);
            case "TIENDA" -> new Fachada(80,0,64,72,24);
            case "CASA_MAMA" -> new Fachada(216,0,72,84,28);
            case "GIMNASIO" -> new Fachada(280,112,104,112,52);
            case "CASA" -> ancho%2==0 ? (variante%2==0 ? new Fachada(0,144,80,76,40)
                    : new Fachada(288,0,80,76,40)) : switch (Math.floorMod(variante,3)) {
                case 0 -> new Fachada(144,0,72,84,28);
                case 1 -> new Fachada(216,0,72,84,28);
                default -> new Fachada(288,0,80,76,40);
            };
            default -> null;
        };
        if (f == null) return null;
        int w = ancho*32, h = alto*32, centro = ancho/2*32+16;
        int escala = Math.min(h/f.alto, Math.min(centro/f.puerta,(w-centro)/(f.ancho-f.puerta)));
        if (escala < 1) return null;
        BufferedImage img = new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        pintar(g,f.x,f.y,f.ancho,f.alto,centro-escala*f.puerta,h-escala*f.alto,
                f.ancho*escala,f.alto*escala);
        g.dispose();
        return img;
    }
}
