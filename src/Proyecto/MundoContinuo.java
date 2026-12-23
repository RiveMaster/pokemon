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
    final List<VigiaRuta> vigias;
    private final Tramo[][] filas;
    private static final int COLUMNAS = 6, FILAS = 4;

    private MundoContinuo(List<Tramo> partes, String red, boolean regional) {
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
        ancho = regional ? COLUMNAS * MapasRegion2D.ANCHO_REGION : total;
        alto = regional ? FILAS * MapasRegion2D.ALTO_REGION : arriba + abajo;
        filas = new Tramo[regional ? FILAS : 1][ancho];
        int x = 0;
        List<Tramo> posiciones = new ArrayList<>();
        for (int i=0; i<partes.size(); i++) {
            Tramo parte = partes.get(i);
            MapaDatos m = parte.datos;
            // Alternar la dirección conserva las conexiones del recorrido de Studio.
            int fila = regional ? i / COLUMNAS : 0;
            boolean inversa = fila % 2 != 0;
            if (regional && i % COLUMNAS == 0) x = inversa ? ancho : 0;
            if (inversa) x -= m.ancho;
            int y = regional ? fila * m.alto : arriba - m.alto/2;
            Tramo t = new Tramo(parte.lugar, parte.region, m, x, y);
            posiciones.add(t);
            java.util.Arrays.fill(filas[fila], x, x + m.ancho, t);
            if (!inversa) x += m.ancho;
        }
        tramos = List.copyOf(posiciones);
        vigias = VigiaRuta.colocar(this);
    }

    static MundoContinuo aventura(Generacion gen) {
        List<Tramo> partes = new ArrayList<>();
        List<Ubicacion> orden = Mapa.getRecorrido();
        // La ruta anterior al último pueblo ocupa dos columnas. Los mapas de autor conservan sus dimensiones.
        boolean regional = orden.size() == COLUMNAS * FILAS - 1
                && Mapa.zonaDe(orden.get(orden.size()-2)) != null
                && orden.stream().noneMatch(ExploradorMapa::hayMapaPersonalizado);
        for (int i=0;i<orden.size();i++) {
            Ubicacion lugar = orden.get(i);
            int columnas = !regional ? 0 : i == orden.size()-2 ? 2 : 1;
            MapaDatos datos = ExploradorMapa.cargarMapa(lugar, gen, i>0, i+1<orden.size(), columnas, (i/COLUMNAS)%2==1);
            partes.add(new Tramo(lugar, null, datos, 0, 0));
        }
        return new MundoContinuo(partes, (regional ? "REGION60R:GEN" : "MUNDO:GEN") + gen.getNumero(), regional);
    }

    static MundoContinuo safari(Generacion gen) {
        var tema=CatalogoMapasGeneracionales.obtener(gen,1);
        var region=new CatalogoMapasGeneracionales.Mapa(gen,1,"SAFARI_"+gen.getNumero(),
                "Zona Safari","SAFARI",tema.semilla()+4731);
        var datos=ExploradorMapa.convertir(MapasRegion2D.generar(region,null,true,true,2,false));
        return new MundoContinuo(List.of(new Tramo(null,region,datos,0,0)),
                "SAFARI:GEN"+gen.getNumero(),false);
    }

    boolean esSafari() {
        return tramos.size()==1 && tramos.get(0).region!=null
                && "SAFARI".equals(tramos.get(0).region.bioma());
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
        return new MundoContinuo(partes, "ATLAS:GEN" + gen.getNumero(), false);
    }

    Tramo en(int x, int y) {
        if (x < 0 || x >= ancho || y < 0 || y >= alto) return null;
        Tramo t = filas[y / (alto / filas.length)][x];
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
        return t != null && (t.ruta() || esSafari()) && t.datos.esHierba(x-t.x,y-t.y);
    }

    String eventoEn(int x, int y) {
        Tramo t = en(x,y);
        return t == null ? null : t.datos.eventoEn(x-t.x,y-t.y);
    }

    Point inicio(Jugador jugador, String id) {
        Tramo t = tramos.stream().filter(z -> z.id().equals(id)).findFirst().orElseThrow();
        int[] guardada = jugador.getPosicionMapa(id);
        boolean navegar = jugador.puedeNavegarAgua();
        // La mitad geométrica puede caer en una laguna o dentro de la hierba.
        if (filas.length>1 && (guardada==null || guardada.length!=2
                || !t.datos.puedePisar(guardada[0],guardada[1],navegar)
                || t.datos.eventoEn(guardada[0],guardada[1])!=null)) {
            return t.global(t.ruta()?3:MapasRegion2D.EJE_X,MapasRegion2D.EJE_Y);
        }
        Point local = ExploradorMapa.buscarInicio(t.datos, guardada, navegar);
        return t.global(local.x,local.y);
    }

    void registrar(Jugador jugador, int x, int y) {
        if (esSafari()) return;
        Tramo t = en(x,y);
        if (t.lugar != null) jugador.setUbicacion(t.lugar);
        jugador.guardarPosicionMapa(t.id(),x-t.x,y-t.y);
    }
}
