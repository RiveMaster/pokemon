package Proyecto;

import Proyecto.ExploradorMapa.MapaDatos;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

/** Un plano de casillas por generación. Los archivos guardados siguen usando coordenadas locales. */
final class MundoContinuo {
    record Tramo(Ubicacion lugar, CatalogoMapasGeneracionales.Mapa region,
                 MapaDatos datos, int x, int y) {
        String id() { return lugar != null ? lugar.name() : region.id(); }
        String nombre() { return lugar != null ? lugar.getNombre() : region.nombre(); }
        Point global(int localX, int localY) { return new Point(x + localX, y + localY); }
        boolean ruta() { return lugar != null && Mapa.zonaDe(lugar) != null; }
    }

    final List<Tramo> tramos;
    final int ancho, alto;
    final String red;
    final boolean agua;
    private final Tramo[] columnas;

    private MundoContinuo(List<Tramo> partes, String red) {
        this.red = red;
        int arriba = 0, abajo = 0, total = 0;
        boolean hayAgua = false;
        for (Tramo parte : partes) {
            MapaDatos m = parte.datos;
            arriba = Math.max(arriba, m.alto/2);
            abajo = Math.max(abajo, m.alto - m.alto/2);
            total += m.ancho;
            for (byte tipo : m.tipos) if (tipo == ExploradorMapa.TIPO_AGUA) hayAgua = true;
        }
        agua = hayAgua;
        ancho = total;
        alto = arriba + abajo;
        columnas = new Tramo[ancho];
        int x = 0;
        List<Tramo> posiciones = new ArrayList<>();
        for (Tramo parte : partes) {
            MapaDatos m = parte.datos;
            Tramo t = new Tramo(parte.lugar, parte.region, m, x, arriba - m.alto/2);
            posiciones.add(t);
            java.util.Arrays.fill(columnas, x, x + m.ancho, t);
            x += m.ancho;
        }
        tramos = List.copyOf(posiciones);
    }

    static MundoContinuo aventura(Generacion gen) {
        List<Tramo> partes = new ArrayList<>();
        List<Ubicacion> orden = Mapa.getRecorrido();
        for (int i=0;i<orden.size();i++) {
            Ubicacion lugar = orden.get(i);
            MapaDatos datos = ExploradorMapa.cargarMapa(lugar, gen, i>0, i+1<orden.size());
            partes.add(new Tramo(lugar, null, datos, 0, 0));
        }
        return new MundoContinuo(partes, "MUNDO:GEN" + gen.getNumero());
    }

    static MundoContinuo atlas(Generacion gen) {
        List<Tramo> partes = new ArrayList<>();
        var regiones = new ArrayList<>(CatalogoMapasGeneracionales.listar(gen));
        regiones.addAll(CatalogoMapasGeneracionales.nuevos(gen));
        for (int i=0;i<regiones.size();i++) {
            var region = regiones.get(i);
            var datos = ExploradorMapa.convertir(MapasRegion2D.generar(region,null,i>0,i+1<regiones.size()));
            partes.add(new Tramo(null, region, datos, 0, 0));
        }
        return new MundoContinuo(partes, "ATLAS:GEN" + gen.getNumero());
    }

    Tramo en(int x, int y) {
        if (x < 0 || x >= ancho) return null;
        Tramo t = columnas[x];
        return t.datos.dentro(x-t.x, y-t.y) ? t : null;
    }

    boolean dentro(int x, int y) { return en(x,y) != null; }

    boolean puedePisar(int x, int y, boolean navegar) {
        Tramo t = en(x,y);
        return t != null && t.datos.puedePisar(x-t.x,y-t.y,navegar);
    }

    boolean esAgua(int x, int y) {
        Tramo t = en(x,y);
        return t != null && t.datos.esAgua(x-t.x,y-t.y);
    }

    boolean hierbaDeRuta(int x, int y) {
        Tramo t = en(x,y);
        return t != null && t.ruta() && t.datos.esHierba(x-t.x,y-t.y);
    }

    String eventoEn(int x, int y) {
        Tramo t = en(x,y);
        return t == null ? null : t.datos.eventoEn(x-t.x,y-t.y);
    }

    Point inicio(Jugador jugador, String id) {
        Tramo t = tramos.stream().filter(z -> z.id().equals(id)).findFirst().orElseThrow();
        Point local = ExploradorMapa.buscarInicio(t.datos, jugador.getPosicionMapa(id),
                jugador.puedeNavegarAgua());
        return t.global(local.x,local.y);
    }

    void registrar(Jugador jugador, int x, int y) {
        Tramo t = en(x,y);
        if (t.lugar != null) jugador.setUbicacion(t.lugar);
        jugador.guardarPosicionMapa(t.id(),x-t.x,y-t.y);
    }
}
