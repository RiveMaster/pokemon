package Proyecto;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Genera 100 escenarios originales y transitables en pixel-art nativo de 32px.
 *
 * Las coordenadas y colisiones siguen midiéndose en CASILLAS, nunca en píxeles.
 * Las salidas laterales de la ruta están libres y las puertas tienen una casilla
 * transitable; el renderizador muestra el arte a 2x sin reducir la resolución.
 */
public final class MapasRegion2D {
    public static final int ANCHO = 36;
    public static final int ALTO = 24;
    static final int ANCHO_REGION = 60, ALTO_REGION = 60;
    static final int EJE_X = ANCHO_REGION/2, EJE_Y = ALTO_REGION/2;
    public static final byte NORMAL = 0, BLOQUEO = 1, HIERBA = 2, AGUA = 3;

    public record Puerta(int x, int y, String servicio) { }

    public static final class Resultado {
        public final int ancho, alto;
        public final BufferedImage[] tiles;
        public final byte[] tipos;
        public final int[][] capas;
        public final boolean[] colisiones, manuales, hierba;
        public final List<Puerta> puertas;
        public final String id, nombre, bioma;

        private Resultado(Estado e) {
            ancho=e.w; alto=e.h;
            tiles=e.paleta.toArray(new BufferedImage[0]);
            tipos=new byte[e.tipos.size()];
            for (int i=0;i<tipos.length;i++) tipos[i]=e.tipos.get(i);
            capas=e.capas;
            colisiones=e.colisiones;
            manuales=e.manuales;
            hierba=e.hierba;
            puertas=List.copyOf(e.puertas);
            id=e.mapa.id();
            nombre=e.mapa.nombre();
            bioma=e.mapa.bioma();
        }
    }

    private static final class Estado {
        final int w,h;
        final int[][] capas;
        final boolean[] colisiones, manuales, hierba;
        final ArrayList<BufferedImage> paleta=new ArrayList<>();
        final ArrayList<Byte> tipos=new ArrayList<>();
        final ArrayList<Puerta> puertas=new ArrayList<>();
        final CatalogoMapasGeneracionales.Mapa mapa;
        final ArteRegion2D.Paleta tema;
        final Random rnd;
        final boolean villa;
        final boolean oeste, este;
        int cesped, oscuro, claro, camino, tallo, flores, agua, arena, roca, cueva,
                arbol, arbol2, arbusto, columna, senal, lampara, puente, valla,
                nieve, piedra, suelo;
        Estado(CatalogoMapasGeneracionales.Mapa mapa, boolean oeste, boolean este, int columnas) {
            boolean safari="SAFARI".equals(mapa.bioma());
            w=columnas==0 ? ANCHO : columnas*(safari ? ANCHO : ANCHO_REGION);
            h=columnas==0 ? ALTO : safari ? 2*ALTO : ALTO_REGION;
            capas=new int[3][w*h];
            colisiones=new boolean[w*h];
            manuales=new boolean[w*h];
            hierba=new boolean[w*h];
            this.mapa=mapa;
            this.oeste=oeste;
            this.este=este;
            villa=(mapa.urbano() || oeste || este) && VillaPublica.disponible();
            this.tema=ArteRegion2D.paleta(mapa.generacion().getNumero(), mapa.indice());
            this.rnd=new Random(mapa.semilla());
            for(int[] c:capas)Arrays.fill(c,-1);
        }
        int tile(String tipo,int variante,byte categoria){
            AtlasCorregido atlas = AtlasCorregido.actual();
            BufferedImage sprite = villa ? VillaPublica.terreno(tipo,variante) : null;
            if (sprite == null && atlas != null) sprite = atlas.terreno(tipo,variante);
            if (sprite == null) {
                // Compatibilidad con instalaciones que aún no tengan el ZIP.
                sprite = "CESPED".equals(tipo) ? null
                        : RecursosCC0.terreno(mapa.bioma(),tipo,variante);
            }
            paleta.add(sprite!=null?sprite:ArteRegion2D.terreno(tipo,tema,variante));
            tipos.add(categoria);
            return paleta.size()-1;
        }
        int camino(int mascara,int variante){
            AtlasCorregido atlas = AtlasCorregido.actual();
            BufferedImage sprite = atlas != null ? atlas.camino(mascara,variante)
                    : RecursosCC0.camino(mapa.bioma(),variante);
            paleta.add(sprite!=null?sprite:ArteRegion2D.camino(tema,mascara,variante));
            tipos.add(NORMAL);
            return paleta.size()-1;
        }
        int pos(int x,int y){return y*w+x;}
        boolean dentro(int x,int y){return x>=0&&x<w&&y>=0&&y<h;}
        void suelo(int x,int y,int t){
            if(dentro(x,y)&&capas[2][pos(x,y)]<0) capas[1][pos(x,y)]=t;
        }
        void sueloFondo(int x,int y,int t){
            if(dentro(x,y))capas[0][pos(x,y)]=t;
        }
        void solido(int x,int y,int t){
            if(dentro(x,y)){
                int i=pos(x,y);
                capas[2][i]=t;
                colisiones[i]=manuales[i]=true;
            }
        }
        void hierba(int x,int y){
            if(dentro(x,y)&&capas[2][pos(x,y)]<0){
                suelo(x,y,tallo);hierba[pos(x,y)]=true;
            }
        }
        void lago(int x,int y){
            if(dentro(x,y)&&capas[2][pos(x,y)]<0){
                suelo(x,y,agua);
                // El agua puede cruzarse solo con un Pokémon capaz de navegar.
                colisiones[pos(x,y)]=true;
            }
        }
        /** Sprite de árbol de 32x64 dividido en dos tiles sin estirar el PNG. */
        void pinoAlto(int x,int y,boolean nevado) {
            if(!dentro(x,y)||!dentro(x,y-1))return;
            int inferior=pos(x,y),superior=pos(x,y-1);
            if(capas[2][inferior]>=0||capas[2][superior]>=0
                    || colisiones[inferior]||colisiones[superior])return;
            AtlasCorregido atlas = AtlasCorregido.actual();
            BufferedImage img = null;
            if (atlas != null) {
                BufferedImage pino = atlas.sprite(nevado ? "Pino02"
                        : Math.floorMod(x+y,2)==0 ? "Pino01" : "Pino07");
                if (pino != null) {
                    img = new BufferedImage(32,64,BufferedImage.TYPE_INT_ARGB);
                    java.awt.Graphics2D g = img.createGraphics();
                    // Se conserva el tamaño original dentro de dos casillas,
                    // sin estirar ni recortar la silueta del usuario.
                    g.drawImage(pino, (32-pino.getWidth())/2,64-pino.getHeight(),null);
                    g.dispose();
                }
            }
            if (img == null) img=TerrenosConVecinos32.pino(x+y*3,nevado);
            for(int dy=0;dy<2;dy++){
                BufferedImage trozo=img.getSubimage(0,dy*32,32,32);
                int id=paleta.size();
                paleta.add(trozo);
                tipos.add(BLOQUEO);
                int indice=pos(x,y-1+dy);
                capas[2][indice]=id;
                colisiones[indice]=manuales[indice]=true;
            }
        }

        /**
         * Árbol completo de 2x2 casillas con un único sprite real del atlas.
         * Los cuatro cuadrantes comparten el mismo lienzo para evitar cortes
         * y sus cuatro colisiones se activan juntas.
         */
        void arbolGrande(int x,int y,int variante) {
            AtlasCorregido atlas=AtlasCorregido.actual();
            if(atlas==null || !dentro(x,y)||!dentro(x+1,y+1))return;
            for(int dy=0;dy<2;dy++)for(int dx=0;dx<2;dx++) {
                int p=pos(x+dx,y+dy);
                if(colisiones[p]||capas[2][p]>=0) return;
            }
            BufferedImage origen=atlas.sprite("ArbolAlto0"+(1+Math.floorMod(variante,4)));
            if(origen==null)origen=atlas.sprite(
                    Math.floorMod(variante,2)==0?"Pino01":"Pino07");
            if(origen==null)return;
            BufferedImage lienzo=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g=lienzo.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            int escala=origen.getWidth()*2<=64 && origen.getHeight()*2<=64 ? 2 : 1;
            int ww=origen.getWidth()*escala,hh=origen.getHeight()*escala;
            g.drawImage(origen,(64-ww)/2,64-hh,ww,hh,null);
            g.dispose();
            for(int dy=0;dy<2;dy++)for(int dx=0;dx<2;dx++) {
                BufferedImage trozo=lienzo.getSubimage(dx*32,dy*32,32,32);
                int id=paleta.size(),p=pos(x+dx,y+dy);
                paleta.add(trozo);
                tipos.add(BLOQUEO);
                capas[2][p]=id;
                colisiones[p]=manuales[p]=true;
            }
        }

        /** Claro irregular: cada tile examina sus cuatro vecinos y diagonales. */
        void claro(int x,int y,int ancho,int alto,int variante) {
            for(int dy=0;dy<alto;dy++)for(int dx=0;dx<ancho;dx++){
                int tx=x+dx,ty=y+dy;
                if(!dentro(tx,ty) || capas[2][pos(tx,ty)]>=0 || colisiones[pos(tx,ty)])
                    continue;
                int m=TerrenosConVecinos32.mascara(
                        dy>0,dx<ancho-1,dy<alto-1,dx>0);
                int d=(dx>0&&dy>0?1:0)|(dx<ancho-1&&dy>0?2:0)
                        |(dx>0&&dy<alto-1?4:0)
                        |(dx<ancho-1&&dy<alto-1?8:0);
                AtlasCorregido atlas=AtlasCorregido.actual();
                BufferedImage tile=atlas!=null ? atlas.terreno("CLARO",variante+dx+dy*17)
                        : TerrenosConVecinos32.claro(tema,m,d,variante+dx+dy*17);
                int id=paleta.size();
                paleta.add(tile);
                tipos.add(NORMAL);
                capas[1][pos(tx,ty)]=id;
            }
        }

        /** Plataforma rocosa con borde frontal; bloquea por altura. */
        void meseta(int x,int y,int ancho,int alto,int variante) {
            for(int dy=0;dy<alto;dy++)for(int dx=0;dx<ancho;dx++){
                int tx=x+dx,ty=y+dy;
                if(!dentro(tx,ty)||capas[2][pos(tx,ty)]>=0)continue;
                int m=TerrenosConVecinos32.mascara(
                        dy>0,dx<ancho-1,dy<alto-1,dx>0);
                AtlasCorregido atlas=AtlasCorregido.actual();
                BufferedImage tile=atlas!=null ? atlas.terreno("PIEDRA",variante+dx+dy*7)
                        : TerrenosConVecinos32.plataforma(tema,m,variante+dx+dy*7);
                int id=paleta.size();
                paleta.add(tile);
                tipos.add(BLOQUEO);
                capas[2][pos(tx,ty)]=id;
                colisiones[pos(tx,ty)]=manuales[pos(tx,ty)]=true;
            }
        }

        void dejarPaso(int x,int y) {
            if(dentro(x,y)){
                int i=pos(x,y);
                capas[2][i]=-1;
                capas[1][i]=camino;
                colisiones[i]=manuales[i]=hierba[i]=false;
            }
        }
    }

    private MapasRegion2D() { }

    public static Resultado generar(CatalogoMapasGeneracionales.Mapa mapa) {
        return generar(mapa,null);
    }

    /**
     * El parámetro ubicación solo se usa para añadir servicios reales del
     * recorrido principal; los 100 mapas del atlas no modifican la aventura.
     */
    public static Resultado generar(CatalogoMapasGeneracionales.Mapa mapa, Ubicacion ubicacion) {
        return generar(mapa,ubicacion,false,false);
    }

    static Resultado generar(CatalogoMapasGeneracionales.Mapa mapa, Ubicacion ubicacion,
                              boolean oeste, boolean este) {
        return generar(mapa,ubicacion,oeste,este,0,false);
    }

    static Resultado generar(CatalogoMapasGeneracionales.Mapa mapa, Ubicacion ubicacion,
                              boolean oeste, boolean este, int columnas, boolean rioNorte) {
        if(mapa==null)throw new IllegalArgumentException("Mapa regional requerido");
        Estado e=new Estado(mapa,oeste,este,columnas);
        int variacion=mapa.generacion().getNumero()*7+mapa.indice()*13;
        e.cesped=e.tile("CESPED",variacion,NORMAL);
        e.oscuro=e.tile("CESPED_OSCURO",variacion+1,NORMAL);
        e.claro=e.tile("CESPED",variacion+2,NORMAL);
        e.camino=e.camino(15,variacion);
        e.tallo=e.tile("HIERBA_ALTA",variacion+3,HIERBA);
        e.flores=e.tile("FLORES",variacion+4,NORMAL);
        e.agua=e.tile("AGUA",variacion+5,AGUA);
        e.arena=e.tile("ARENA",variacion+6,NORMAL);
        e.roca=e.tile("ROCA",variacion+7,BLOQUEO);
        e.cueva=e.tile("CUEVA",variacion+8,NORMAL);
        e.arbol=e.tile("ARBOL",variacion+9,BLOQUEO);
        e.arbol2=e.tile("ARBOL2",variacion+10,BLOQUEO);
        e.arbusto=e.tile("ARBUSTO",variacion+11,BLOQUEO);
        e.columna=e.tile("COLUMNA",variacion+12,BLOQUEO);
        e.senal=e.tile("CARTEL",variacion+13,BLOQUEO);
        e.lampara=e.tile("FAROLA",variacion+14,BLOQUEO);
        e.puente=e.tile("PUENTE",variacion+15,NORMAL);
        e.valla=e.tile("VALLA",variacion+16,BLOQUEO);
        e.nieve=e.tile("NIEVE",variacion+17,NORMAL);
        e.piedra=e.tile("PIEDRA",variacion+18,NORMAL);
        e.suelo=e.tile("SENDA",variacion+19,NORMAL);
        Arrays.fill(e.capas[0],e.cesped);
        for(int y=1;y<e.h-1;y++)for(int x=1;x<e.w-1;x++){
            long n=(long)x*73856093L ^ (long)y*19349663L ^ mapa.semilla()*83492791L;
            int v=(int)Math.floorMod(n,17);
            if(v==0||v==1)e.sueloFondo(x,y,e.oscuro);
            else if(v==2)e.sueloFondo(x,y,e.claro);
        }

        if ("SAFARI".equals(mapa.bioma())) {
            reserva(e);
            aplicarCaminosConectados(e);
            return new Resultado(e);
        }
        if (columnas>0) {
            e.rnd.setSeed(mapa.semilla() + 7919L * ubicacion.ordinal());
            boolean ruta=Mapa.zonaDe(ubicacion)!=null;
            boolean[] cauce=new boolean[e.w*e.h];
            if (ruta) rutaAbierta(e,ubicacion,cauce,rioNorte);
            else {
                localidad(e,ubicacion);
                if(ubicacion==Ubicacion.VILLAVERDE) porton(e,EJE_X,0,ZonaSafari.ENTRADA);
            }
            rio(e,cauce,rioNorte,ruta);
            return new Resultado(e);
        }

        switch(mapa.bioma()) {
            case "PUEBLO","CIUDAD" -> ciudad(e,ubicacion);
            case "BOSQUE" -> {
                if (mapa.id().startsWith("NUEVO_")) bosqueNuevo(e);
                else bosque(e);
            }
            case "COSTA" -> costa(e);
            case "MONTANA" -> montana(e);
            case "LAGO" -> lagos(e);
            case "RUINAS" -> ruinas(e);
            case "PANTANO" -> pantano(e);
            case "CUEVA" -> cueva(e);
            case "JARDIN" -> jardin(e);
            default -> bosque(e);
        }

        // Eje central obligatorio para cruzar el mapa; no hace invisibles
        // los elementos que están por encima o por debajo de él.
        int cy=e.h/2;
        // Las nuevas sendas forestales tienen un sendero de UNA casilla,
        // próximo al ritmo y escala de las rutas clásicas de Game Boy.
        // Los mapas existentes mantienen sus tres carriles para no alterar
        // las reglas ni los accesos que utilizan las partidas guardadas.
        int radioPaso=mapa.id().startsWith("NUEVO_") && !mapa.urbano()?0:1;
        for(int x=0;x<e.w;x++)
            for(int y=cy-radioPaso;y<=cy+radioPaso;y++) e.dejarPaso(x,y);
        if(!mapa.urbano() && !mapa.bioma().equals("JARDIN")){
            // Senderos con textura natural y cruces suaves.
            for(int x=0;x<e.w;x++)
                if(x%5==0) e.suelo(x,cy+2,e.piedra);
        }
        for(int x=0;x<e.w;x++){
            e.solido(x,0,e.arbol);
            e.solido(x,e.h-1,e.arbol2);
        }
        for(int y=1;y<e.h-1;y++){
            if(Math.abs(y-cy)<=1)continue;
            if (!oeste) e.solido(0,y,e.arbol);
            if (!este) e.solido(e.w-1,y,e.arbol2);
        }
        for(int y=cy-radioPaso;y<=cy+radioPaso;y++){
            e.dejarPaso(0,y);e.dejarPaso(e.w-1,y);
        }
        if (oeste) enlazar(e,0,1);
        if (este) enlazar(e,e.w-1,-1);
        // Los caminos ya dibujados conservan sus casillas y colisiones.
        // Solo la capa gráfica se cambia por los 512 autotiles del usuario.
        aplicarCaminosConectados(e);
        return new Resultado(e);
    }

    /** Prolonga el camino hasta la zona contigua sin las dos paredes de árboles. */
    private static void enlazar(Estado e,int borde,int sentido) {
        int centro=e.h/2;
        for (int y=1;y<e.h-1;y++) {
            int distancia=Math.abs(y-centro);
            if (distancia<=1) {
                e.dejarPaso(borde,y);
                continue;
            }
            int i=e.pos(borde,y);
            e.sueloFondo(borde,y,e.cesped);
            if (e.capas[1][i]==e.piedra) e.capas[1][i]=-1;
            // Orilla irregular en lugar de una divisoria recta de lado a lado.
            if (distancia>=4 && (y+e.mapa.indice())%5==0) e.solido(borde,y,e.arbol);
            else if (distancia>=3 && y%3==0) e.suelo(borde,y,e.flores);
            if (!e.mapa.urbano() && distancia>=3) {
                int margen=1+Math.floorMod(y/2+e.mapa.indice(),3);
                for (int d=1;d<=margen;d++) {
                    int x=borde+d*sentido;
                    if (e.capas[1][e.pos(x,y)]<0) e.sueloFondo(x,y,e.cesped);
                }
            }
        }
    }

    /**
     * Convierte la distribución real de caminos de las 120 escenas a autotiles.
     * Incluye 4 vecinos cardinales y 4 diagonales para enlazar calles anchas
     * sin cortes entre las esquinas. No reescribe ninguna colisión, hierba,
     * interacción, puerta ni ID guardado.
     */
    private static void aplicarCaminosConectados(Estado e) {
        if (!e.villa && !CaminosUsuario.disponible()) return;
        int[][] tipo = new int[e.h][e.w];
        for(int y=0;y<e.h;y++)for(int x=0;x<e.w;x++) {
            int tile=e.capas[1][e.pos(x,y)];
            // 1=tierra/sendero, 2=pavimento de piedra, 0=no camino.
            tipo[y][x]= tile==e.camino || tile==e.suelo || tile==e.arena ? 1
                       : tile==e.piedra ? 2 : 0;
        }
        // Une las aceras con la calle y prolonga el camino hasta el umbral.
        if (e.villa) {
            for (int[] fila : tipo) for (int x=0;x<fila.length;x++) if (fila[x]==2) fila[x]=1;
            for (Puerta p : e.puertas) tipo[p.y()][p.x()]=1;
        }
        int[] indices=new int[512];
        Arrays.fill(indices,-1);
        for(int y=0;y<e.h;y++)for(int x=0;x<e.w;x++) {
            int material=tipo[y][x];
            if(material==0)continue;
            int cardinal=mascaraCamino(tipo,x,y,material,false);
            if (e.h>ALTO) {
                if (y==0) cardinal|=1;
                if (y==e.h-1) cardinal|=4;
                if (x==0) cardinal|=8;
                if (x==e.w-1) cardinal|=2;
            } else if (Math.abs(y-e.h/2)<=1) {
                if (x==0 && e.oeste) cardinal|=8;
                if (x==e.w-1 && e.este) cardinal|=2;
            }
            int diagonal=e.villa ? 0 : mascaraCamino(tipo,x,y,material,true);
            int cache=(material==2?256:0)+(diagonal<<4)+cardinal;
            int tile=indices[cache];
            if(tile<0) {
                BufferedImage imagen=e.villa ? VillaPublica.camino(cardinal)
                        : CaminosUsuario.tile(material==2,cardinal,diagonal);
                if(imagen==null)continue;
                tile=e.paleta.size();
                e.paleta.add(imagen);
                e.tipos.add(NORMAL);
                indices[cache]=tile;
            }
            e.capas[1][e.pos(x,y)]=tile;
        }
    }

    /** Máscaras N/E/S/O o NO/NE/SE/SO de vecinos del mismo tipo de suelo. */
    static int mascaraCamino(int[][] terreno,int x,int y,int tipo,boolean diagonal) {
        int[][] d=diagonal
                ? new int[][]{{-1,-1},{1,-1},{1,1},{-1,1}}
                : new int[][]{{0,-1},{1,0},{0,1},{-1,0}};
        int mascara=0;
        for(int i=0;i<d.length;i++) {
            int nx=x+d[i][0],ny=y+d[i][1];
            if(ny>=0&&ny<terreno.length&&nx>=0&&nx<terreno[ny].length
                    &&terreno[ny][nx]==tipo)mascara|=1<<i;
        }
        return mascara;
    }

    // Los cruces laterales quedan a la altura de la plaza. Cada columna tiene
    // su propio enlace norte-sur, incluso en la ruta de doble anchura.
    private static void rutaAbierta(Estado e, Ubicacion lugar, boolean[] cauce, boolean rioNorte) {
        boolean humedal = lugar==Ubicacion.RUTA4 || lugar==Ubicacion.RUTA8 || lugar==Ubicacion.RUTA9;
        boolean bosque = lugar==Ubicacion.RUTA3 || lugar==Ubicacion.RUTA7 || lugar==Ubicacion.RUTA10;
        for (int base=0; base<e.w; base+=ANCHO_REGION) {
            int centro=base+EJE_X;
            int giro=e.rnd.nextBoolean() ? 1 : -1;
            // Dos claros enlazados, con agua o arboledas según la ruta.
            int norte=12+e.rnd.nextInt(5), sur=44+e.rnd.nextInt(5);
            for (int j=0;j<5;j++) for (int i=0;i<5;i++) {
                int px=base+4+i*12+e.rnd.nextInt(5), py=4+j*12+e.rnd.nextInt(5);
                mancha(e,px,py,4+e.rnd.nextInt(4),4+e.rnd.nextInt(3),e.tallo);
            }
            for (int k=0;k<(bosque ? 27 : 15);k++) {
                int x=base+3+e.rnd.nextInt(ANCHO_REGION-6), y=3+e.rnd.nextInt(e.h-6);
                mancha(e,x,y,2+e.rnd.nextInt(4),2+e.rnd.nextInt(3),
                        humedal && k%2==0 ? e.agua : e.arbol);
            }
            int a=centro+giro*6,b=centro-giro*6;
            mancha(e,a,norte,7,5,humedal ? e.agua : e.arbol);
            mancha(e,b,sur,9,6,bosque ? e.arbol : e.agua);
            // El afluente atraviesa la laguna y se estrecha hacia su nacimiento.
            int origen=rioNorte ? e.h-6 : 5;
            int borde=rioNorte ? 0 : e.h-1;
            for(int y=Math.min(origen,borde);y<=Math.max(origen,borde);y++){
                double curva=Math.sin((y-sur)*0.16)*4 + Math.sin((y-sur)*0.08)*5;
                int x=b+(int)Math.round(giro*curva);
                int radio=Math.min(Math.abs(y-origen),humedal ? 3 : bosque ? 1 : 2);
                for(int dx=-radio;dx<=radio;dx++)cauce[e.pos(x+dx,y)]=true;
            }
            int oeste=base+8+e.rnd.nextInt(6), este=base+ANCHO_REGION-8-e.rnd.nextInt(6);
            int entrada=EJE_Y+giro*(3+e.rnd.nextInt(3));
            int salida=humedal ? 2*EJE_Y-entrada : bosque ? EJE_Y : entrada;
            senda(e,base,EJE_Y, oeste,EJE_Y, oeste,entrada, centro,entrada,
                    centro,salida, este,salida, este,EJE_Y, base+ANCHO_REGION-1,EJE_Y);
            senda(e,centro,0, centro,norte-7, a,norte-7);
            senda(e,a,norte+7, centro,norte+7, centro,sur-8, b,sur-8);
            senda(e,b,sur+8, centro,sur+8, centro,e.h-1);
            for (int lado : new int[]{-1,1}) {
                int x=a+lado*10, z=b+lado*12;
                senda(e,a,norte-7, x,norte-7, x,norte+7, a,norte+7);
                senda(e,b,sur-8, z,sur-8, z,sur+8, b,sur+8);
                int enlace=lado<0 ? oeste : este;
                if(humedal || lado==giro)
                    senda(e,enlace,EJE_Y, enlace,norte, x,norte);
                if(bosque || lado!=giro)
                    senda(e,enlace,EJE_Y, enlace,sur, z,sur);
            }
        }
    }

    /** Dos tramos vecinos aportan una orilla cada uno. Las filas 0/1 y 2/3
     * comparten así dos ríos de extremo a extremo sin mover las localidades. */
    private static void rio(Estado e,boolean[] cauce,boolean norte,boolean ruta){
        for(int x=0;x<e.w;x++){
            int u=x%ANCHO_REGION;
            // En los pueblos se reserva el espacio de las fachadas. En campo
            // abierto las orillas se ensanchan formando pequeñas ensenadas.
            int fondo=norte ? 2 : 3;
            if(ruta){
                double fase=(e.mapa.semilla()%31)*0.2;
                double margen=Math.pow(Math.sin(2*Math.PI*u/(ANCHO_REGION-1)),2);
                fondo+=(int)Math.round(margen*(2+1.5*Math.sin(u*0.26+fase)));
            }
            for(int d=0;d<fondo;d++)cauce[e.pos(x,norte?d:e.h-1-d)]=true;
        }
        // Conserva los caminos hasta calcular sus uniones y coloca después el tablero.
        for(int y=0;y<e.h;y++)for(int x=0;x<e.w;x++){
            int i=e.pos(x,y);
            if(!cauce[i] || e.capas[1][i]==e.camino)continue;
            e.dejarPaso(x,y);
            e.lago(x,y);
        }
        aplicarCaminosConectados(e);
        int[] puentes=new int[16], aguas=new int[64];
        Arrays.fill(puentes,-1);
        Arrays.fill(aguas,-1);
        // Se leen los vecinos antes de cambiar los índices de agua por sus variantes.
        int[] suelo=e.capas[1].clone();
        for(int y=0;y<e.h;y++)for(int x=0;x<e.w;x++){
            int i=e.pos(x,y);
            if(suelo[i]!=e.agua){
                if(!cauce[i] || e.colisiones[i])continue;
                int lados=(y>0 && suelo[i-e.w]==e.agua ? 1:0)
                        | (x<e.w-1 && suelo[i+1]==e.agua ? 2:0)
                        | (y<e.h-1 && suelo[i+e.w]==e.agua ? 4:0)
                        | (x>0 && suelo[i-1]==e.agua ? 8:0);
                if(puentes[lados]<0){
                    puentes[lados]=e.paleta.size();
                    e.paleta.add(tableroPuente(lados));
                    e.tipos.add(NORMAL);
                }
                e.suelo(x,y,puentes[lados]);
                continue;
            }
            int orilla=(y>0 && suelo[i-e.w]!=e.agua ? 1:0)
                    | (x<e.w-1 && suelo[i+1]!=e.agua ? 2:0)
                    | (y<e.h-1 && suelo[i+e.w]!=e.agua ? 4:0)
                    | (x>0 && suelo[i-1]!=e.agua ? 8:0);
            int variante=(x*7+y*13+x*y)%4, clave=orilla+16*variante;
            if(aguas[clave]<0){
                aguas[clave]=e.paleta.size();
                e.paleta.add(aguaFluvial(orilla,variante));
                e.tipos.add(AGUA);
            }
            e.suelo(x,y,aguas[clave]);
        }
    }

    private static BufferedImage tableroPuente(int lados){
        BufferedImage img=new BufferedImage(32,32,BufferedImage.TYPE_INT_RGB);
        var g=img.createGraphics();
        g.setColor(new java.awt.Color(0x935533));
        g.fillRect(0,0,32,32);
        boolean horizontal=(lados&5)!=0 && (lados&10)==0;
        if(horizontal)g.rotate(Math.PI/2,16,16);
        for(int y=0;y<32;y+=8){
            g.setColor(new java.awt.Color(0xd99b58));
            g.fillRect(0,y,32,7);
            g.setColor(new java.awt.Color(0xf4c580));
            g.fillRect(0,y,32,2);
        }
        if(horizontal)g.rotate(-Math.PI/2,16,16);
        // Solo hay barandilla en el borde exterior, incluso en los cruces.
        for(int lado=0;lado<4;lado++){
            if((lados & (1<<lado))!=0){
                g.setColor(new java.awt.Color(0x663e32));
                g.fillRect(0,0,32,5);
                g.fillRect(12,0,8,7);
                g.setColor(new java.awt.Color(0xb87544));
                g.fillRect(0,1,32,2);
                g.setColor(new java.awt.Color(0xffda8c));
                g.fillRect(14,1,4,4);
            }
            g.rotate(Math.PI/2,16,16);
        }
        g.dispose();
        return img;
    }

    private static BufferedImage aguaFluvial(int orilla,int variante){
        BufferedImage img=new BufferedImage(32,32,BufferedImage.TYPE_INT_RGB);
        var g=img.createGraphics();
        g.setColor(new java.awt.Color(0x349fd7));
        g.fillRect(0,0,32,32);
        if(variante!=0){
            int x=4+variante*4,y=6+variante*5;
            g.setColor(new java.awt.Color(0x66c6e8));
            g.fillRect(x,y,8,2);
            g.fillRect(x-4,y+2,4,2);
        }
        for(int lado=0;lado<4;lado++){
            if((orilla & (1<<lado))!=0){
                g.setColor(new java.awt.Color(0x59c7df));
                g.fillRect(0,0,32,6);
                g.setColor(new java.awt.Color(0xb7ecde));
                g.fillRect(0,0,32,2);
                g.fillRect(4+variante*5,2,9,2);
            }
            g.rotate(Math.PI/2,16,16);
        }
        g.dispose();
        return img;
    }

    private static void reserva(Estado e){
        // Bosque al oeste, humedal en el centro y pradera al este.
        for(int y=6;y<e.h;y+=12)for(int x=6;x<e.w;x+=12)
            mancha(e,x,y,5+e.rnd.nextInt(3),4+e.rnd.nextInt(3),e.tallo);
        for(int y=4;y<e.h;y+=9){
            mancha(e,4+e.rnd.nextInt(17),y,4,3,e.arbol);
            mancha(e,52+e.rnd.nextInt(15),y,3,2,e.flores);
        }
        mancha(e,36,22,10,9,e.agua);
        mancha(e,36,7,6,3,e.agua);
        mancha(e,56,35,5,3,e.agua);
        mancha(e,62,12,4,3,e.arbol);
        senda(e,36,47,36,35,24,35,24,11,48,11,48,35,36,35);
        senda(e,24,21,11,21,11,34,24,34);
        senda(e,48,16,61,16,61,27,48,27);
        for(int y=0;y<e.h;y++)for(int x=0;x<e.w;x++){
            if(x!=0 && x!=e.w-1 && y!=0 && y!=e.h-1)continue;
            e.dejarPaso(x,y);
            e.capas[1][e.pos(x,y)]=-1;
            e.solido(x,y,(x+y)%3==0 ? e.arbol2 : e.arbol);
        }
        porton(e,e.w/2,e.h-1,ZonaSafari.SALIDA);
    }

    /** Un solo cartel sobre las dos casillas transitables del acceso. */
    private static void porton(Estado e,int centro,int y,String evento){
        BufferedImage rotulo=new BufferedImage(64,32,BufferedImage.TYPE_INT_ARGB);
        var g=rotulo.createGraphics();
        g.setColor(new java.awt.Color(0x48342b));
        g.fillRect(1,2,62,21);
        g.fillRect(4,20,6,12);
        g.fillRect(54,20,6,12);
        g.setColor(new java.awt.Color(0xd39855));
        g.fillRect(3,3,58,18);
        g.fillRect(5,22,3,10);
        g.fillRect(55,22,3,10);
        g.setColor(new java.awt.Color(0x20533d));
        g.fillRect(5,5,54,14);
        g.setColor(new java.awt.Color(0xffedac));
        g.setFont(new java.awt.Font("Monospaced",java.awt.Font.BOLD,13));
        g.drawString(evento.equals(ZonaSafari.ENTRADA)?"SAFARI":"SALIDA",8,16);
        g.dispose();
        for(int j=0;j<2;j++){
            int x=centro-1+j;
            e.dejarPaso(x,y);
            e.capas[2][e.pos(x,y)]=e.paleta.size();
            e.paleta.add(rotulo.getSubimage(j*32,0,32,32));
            e.tipos.add(NORMAL);
            e.puertas.add(new Puerta(x,y,evento));
        }
    }

    // Solares numerados por filas de oeste a este. Cada plano identifica, en
    // orden, centro, tienda, gimnasio/casino, casa, casa de mamá, casa, sede y casa.
    private static int[] solares(Ubicacion lugar){
        return switch(lugar){
            case VILLAVERDE   -> new int[]{5,6,3,0,9,11,13,14};
            case NAVA         -> new int[]{6,9,1,7,8,2,12,15};
            case OVIEDO       -> new int[]{9,5,2,4,0,10,14,11};
            case LLANES       -> new int[]{4,6,10,1,7,12,13,15};
            case GIJON        -> new int[]{5,10,7,3,8,9,12,14};
            case COMILLAS     -> new int[]{10,6,4,1,3,9,13,15};
            case SANTANDER    -> new int[]{6,5,9,0,4,11,12,15};
            case LAREDO       -> new int[]{9,7,5,2,3,8,13,14};
            case BILBAO       -> new int[]{5,9,6,1,2,4,10,15};
            case ORDUNA       -> new int[]{6,10,0,4,5,8,14,11};
            case VITORIA      -> new int[]{9,10,5,0,3,8,6,15};
            case ALDEA_SOMBRIA -> new int[]{10,5,2,4,8,11,13,15};
            default -> new int[]{5,6,9,3,8,11,12,14};
        };
    }

    private static void jardin(Estado e,int x,int y,int estilo){
        switch(estilo){
            case 0,4 -> {
                int rx=estilo==0?5:3;
                mancha(e,x,y,rx,4,e.agua);
                for(int lado:new int[]{-1,1}){
                    e.solido(x+5*lado,y-4,e.arbol);
                    e.suelo(x+5*lado,y-3,e.flores);
                    e.suelo(x+4*lado,y+4,e.flores);
                }
            }
            case 1 -> {
                // Paseo entre dos parterres con setos.
                for(int lado:new int[]{-1,1}){
                    for(int i=-3;i<=3;i++){
                        e.solido(x+lado*4,y+i,e.arbusto);
                        e.suelo(x+lado*3,y+i,e.flores);
                    }
                    e.solido(x+lado*2,y-3,e.lampara);
                }
                senda(e,x,y-2,x,y+4);
            }
            case 2 -> {
                for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
                    int u=x+4*i,v=y+3*j;
                    e.solido(u,v,j==0?e.arbol2:e.arbol);
                    e.suelo(u+1,v+1,e.flores);
                }
            }
            default -> {
                mancha(e,x-2,y-1,3,3,e.arbol);
                mancha(e,x+2,y+2,3,2,e.arbol);
                mancha(e,x+3,y-2,2,2,e.flores);
            }
        }
    }

    private static void localidad(Estado e,Ubicacion lugar){
        int[] plano=solares(lugar);
        int[] columnas={7,21,39,52}, filas={9,22,39,52};
        boolean[] ocupado=new boolean[16];
        for(int solar:plano) ocupado[solar]=true;
        int[] calles={14,46};
        // Distribuye dos estanques, dos jardines y cuatro zonas arboladas.
        var parques=new ArrayList<>(List.of(0,1,2,3,4,1,2,3));
        java.util.Collections.shuffle(parques,e.rnd);
        for(int solar=0;solar<16;solar++){
            if(ocupado[solar])continue;
            int x=columnas[solar%4],y=filas[solar/4]-2;
            int estilo=parques.remove(parques.size()-1);
            jardin(e,x,y,estilo);
            if(estilo==1){
                if(solar>=4 && solar<12) senda(e,x,y,x,EJE_Y);
                else {
                    int calle=calles[(solar%4)/2];
                    senda(e,x,y+4, x,y+5, calle,y+5, calle,EJE_Y);
                }
            }
        }
        // Avenida principal y plaza. Los jardines ocupan las esquinas de la plaza.
        senda(e,EJE_X,0,EJE_X,e.h-1);
        senda(e,0,EJE_Y,e.w-1,EJE_Y);
        for(int y=26;y<=33;y++)for(int x=24;x<=35;x++)e.dejarPaso(x,y);
        for(int x:new int[]{24,34})for(int y:new int[]{26,32}){
            for(int j=0;j<2;j++)for(int k=0;k<2;k++)e.suelo(x+k,y+j,e.flores);
            e.solido(x,y,e.lampara);
        }
        // Calles secundarias: solo se prolongan hasta las parcelas que sirven.
        for(int lado=0;lado<2;lado++){
            int calle=calles[lado];
            int norte=ocupado[lado*2] || ocupado[lado*2+1] ? 12 : 25;
            int sur=ocupado[12+lado*2] || ocupado[13+lado*2] ? 55 : 42;
            senda(e,calle,norte,calle,sur);
            int paseo=(lugar.ordinal()+lado)%2==0 ? norte : sur;
            senda(e,calle,paseo,EJE_X,paseo);
        }
        String[] tipos=servicios(lugar,e.mapa.bioma().equals("CIUDAD"));
        for(int i=0;i<plano.length;i++){
            int solar=plano[i],col=solar%4;
            int x=columnas[col]+e.rnd.nextInt(3)-1;
            int y=filas[solar/4]+e.rnd.nextInt(3)-1;
            int calle=calles[col/2];
            int ancho=tipos[i].equals("GIMNASIO")?9:tipos[i].equals("CASA") && i%2==0?6:7;
            int paso=filas[solar/4]+3;
            senda(e,x,y+2, x,paso, calle,paso);
            // Enlace corto de los servicios próximos a la plaza.
            if((col==1 || col==2) && (solar/4==1 || solar/4==2))
                senda(e,x,paso,EJE_X,paso);
            edificio(e,x-ancho/2,y-6,ancho,7,tipos[i],i+lugar.ordinal()*3+e.mapa.generacion().getNumero());
            for(int lado:new int[]{-1,1}){
                e.suelo(x+lado*2,y+1,e.flores);
                e.solido(x+lado*3,y+1,e.arbusto);
            }
        }
        for(int x:new int[]{2,57})for(int y=2;y<e.h-1;y+=3){
            int k=e.pos(x,y);
            if(Math.abs(y-EJE_Y)>3 && e.capas[2][k]<0 && !e.colisiones[k] && e.rnd.nextBoolean())
                e.solido(x,y,e.rnd.nextBoolean()?e.arbol:e.arbol2);
        }
    }

    private static String[] servicios(Ubicacion ubicacion,boolean grande){
        String[] edificios={"CENTRO_POKEMON","TIENDA",grande?"GIMNASIO":"CASA",
                "CASA","CASA","CASA","CASA","CASA"};
        if(ubicacion!=null){
            if(Gimnasio.deCiudad(ubicacion)==null) edificios[2]="CASA";
            if(ubicacion==Ubicacion.COMILLAS)edificios[2]="CASINO";
            if(ubicacion==Ubicacion.VITORIA)edificios[6]="GOBIERNO";
            if(ubicacion==Ubicacion.VILLAVERDE)edificios[4]="CASA_MAMA";
        }
        return edificios;
    }

    private static void mancha(Estado e,int cx,int cy,int rx,int ry,int tile) {
        for (int y=cy-ry;y<=cy+ry;y++) for (int x=cx-rx;x<=cx+rx;x++) {
            if (!e.dentro(x,y)) continue;
            double dx=(x-cx)/(double)rx, dy=(y-cy)/(double)ry;
            if (dx*dx+dy*dy>0.85+e.rnd.nextDouble()*0.3) continue;
            int i=e.pos(x,y);
            if (e.colisiones[i]) continue;
            if (tile==e.flores && e.hierba[i]) continue;
            if (tile==e.tallo) e.hierba(x,y);
            else if (tile==e.flores) e.suelo(x,y,e.flores);
            else {
                e.hierba[i]=false;
                e.capas[1][i]=-1;
                if (tile==e.agua) e.lago(x,y);
                else e.solido(x,y,e.rnd.nextInt(4)==0 ? e.arbol2 : e.arbol);
            }
        }
    }

    /** Polilínea de segmentos horizontales o verticales de dos casillas de ancho. */
    private static void senda(Estado e,int x,int y,int... puntos) {
        for (int i=0;i<puntos.length;i+=2) {
            int finX=puntos[i], finY=puntos[i+1];
            for (int j=Math.min(y,finY)-1;j<=Math.max(y,finY);j++)
                for (int k=Math.min(x,finX)-1;k<=Math.max(x,finX);k++) e.dejarPaso(k,j);
            x=finX;
            y=finY;
        }
    }

    private static void ciudad(Estado e,Ubicacion ubicacion){
        boolean grande=e.mapa.bioma().equals("CIUDAD");
        int cy=ALTO/2;
        for(int x=0;x<e.w;x++)for(int y=cy-2;y<=cy+2;y++) e.suelo(x,y,e.piedra);
        for(int y=1;y<e.h-1;y++){
            for(int x=17;x<=19;x++)e.suelo(x,y,e.piedra);
        }
        for(int y:new int[]{8,21})for(int x=1;x<e.w-1;x++)e.suelo(x,y,e.piedra);
        // Tres planos urbanos distintos para las localidades antiguas; la
        // Villa nueva utiliza un cuarto plano con plazas y fachadas singulares.
        int forma = e.mapa.id().startsWith("NUEVO_") ? 3
                : Math.floorMod(e.mapa.generacion().getNumero()+e.mapa.indice()*7,3);
        int[][] planosX={
            {2,10,21,29,2,11,21,29},
            {3,11,20,29,3,11,20,29},
            {2,11,21,29,3,10,20,29},
            {2,10,21,29,2,10,21,29}
        };
        int[] bx=planosX[forma];
        // Fachadas de 6-7 casillas y siete de altura: tamaño suficiente
        // para que la mayoría de sprites lleguen a x4 sin deformarse.
        // Se deja una calle al sur de cada fila de edificios: y=8 y y=21.
        int[] by={1,1,1,1,14,14,14,14};
        int[] ancho={7,6,7,6,7,6,7,6};
        int[] alto={7,7,7,7,7,7,7,7};
        String[] edificios=servicios(ubicacion,grande);
        for(int i=0;i<bx.length;i++){
            // Distintas cubiertas y colores según localidad; el servicio
            // real asociado a la puerta no cambia.
            int decoracion = i + e.mapa.indice()*11
                    + e.mapa.generacion().getNumero()*7;
            edificio(e,bx[i],by[i],ancho[i],alto[i],edificios[i],decoracion);
            int puertaX=bx[i]+ancho[i]/2;
            int desde=by[i]+alto[i];
            int hasta=by[i]<10 ? 8 : 21;
            for(int y=desde;y<=hasta;y++)
                if(e.dentro(puertaX,y)&&e.capas[2][e.pos(puertaX,y)]<0)
                    e.suelo(puertaX,y,e.piedra);
        }
        for(int x=7;x<10;x++){
            e.suelo(x,10,e.flores);
            e.suelo(x,14,e.flores);
        }
        for(int x=25;x<28;x++){
            e.suelo(x,10,e.flores);
            e.suelo(x,14,e.flores);
        }
        // Las decoraciones nunca deben reemplazar un cuadrante de fachada
        // ni ocultar la puerta de un edificio de siete casillas de alto.
        for(int[] p:new int[][]{{9,9},{25,9},{9,15},{25,15}})
            if(e.capas[2][e.pos(p[0],p[1])]<0)
                e.solido(p[0],p[1],grande?e.lampara:e.arbusto);
        if(e.capas[2][e.pos(15,9)]<0)e.solido(15,9,e.senal);
        if(e.capas[2][e.pos(21,15)]<0)e.solido(21,15,e.lampara);

        // Jardines laterales que no pisan los portales ni el corredor central.
        for(int x=4;x<e.w-4;x+=3) {
            if(x>=16&&x<=20)continue;
            for(int y:new int[]{9,15}) {
                if(e.capas[2][e.pos(x,y)]<0
                        && (x+e.mapa.indice())%4!=0)
                    e.suelo(x,y,e.flores);
            }
        }
        if(forma==3) {
            e.arbolGrande(8,9,e.mapa.indice());
            e.arbolGrande(26,15,e.mapa.generacion().getNumero());
        }

        if (forma==3) {
            // Plaza española rodeada de una vía de 3 casillas de anchura;
            // mosaicos y arriates quedan fuera del eje obligatorio.
            for(int x=13;x<=22;x++)
                for(int y=10;y<=14;y++)
                    e.suelo(x,y,e.piedra);
            for(int[] p:new int[][]{{13,9},{22,9},{13,15},{22,15}}) {
                if(e.capas[2][e.pos(p[0],p[1])]<0)
                    e.suelo(p[0],p[1],e.flores);
            }
        } else if (forma==1) {
            // Calle lateral y bordes ajardinados.
            for(int y=8;y<=21;y++) {
                if(e.dentro(8,y)&&e.capas[2][e.pos(8,y)]<0)
                    e.suelo(8,y,e.camino);
                if(e.dentro(27,y)&&e.capas[2][e.pos(27,y)]<0)
                    e.suelo(27,y,e.camino);
            }
        } else if (forma==2) {
            // Avenida pavimentada en torno al cruce.
            for(int x=11;x<=25;x++)
                for(int y:new int[]{10,14})
                    if(e.capas[2][e.pos(x,y)]<0) e.suelo(x,y,e.arena);
        }
    }

    private static void bosqueNuevo(Estado e) {
        // Senderos arbolados completamente nuevos, con claros en diagonal,
        // dos zonas de hierba alta y un camino secundario norte-sur.
        int cy=e.h/2, variante=e.mapa.generacion().getNumero();
        e.claro(3,3,8,6,variante*11);
        e.claro(23,15,9,6,variante*19);
        for(int x=3;x<e.w-3;x++) {
            e.suelo(x,7,e.camino);
            e.suelo(x,18,e.camino);
        }
        for(int y=3;y<e.h-3;y++)
            for(int x=17;x<=18;x++) e.suelo(x,y,e.camino);
        for(int x=4;x<e.w-4;x+=3)
            for(int y:new int[]{4,5,19,20}) {
                if((x+y+variante)%3==0) e.solido(x,y,e.arbusto);
                else if(y<6 && x%2==0 && x!=17 && x!=18)
                    e.pinoAlto(x,y,false);
            }
        for(int x=4;x<e.w-4;x++) {
            if(x%3!=0) {
                e.hierba(x,9);
                e.hierba(x,16);
            }
        }
        for(int[] p:new int[][]{{6,7},{12,7},{24,18},{30,18}})
            e.suelo(p[0],p[1],e.flores);
        // Pinares completos de dos por dos. No ocupan la avenida central,
        // el sendero inferior ni la conexión norte-sur.
        int[][] bosquetes={
            {3,3},{9,3},{24,3},{30,3},
            {3,20},{10,20},{24,20},{30,20}
        };
        for(int k=0;k<bosquetes.length;k++)
            e.arbolGrande(bosquetes[k][0],bosquetes[k][1],variante+k);
        for(int k=0;k<42;k++) {
            int x=2+e.rnd.nextInt(e.w-4),y=2+e.rnd.nextInt(e.h-4);
            if(Math.abs(y-cy)<=3 || y==7 || y==18 || x==17 || x==18)continue;
            if(e.capas[2][e.pos(x,y)]>=0)continue;
            if(k%5==0)e.solido(x,y,e.arbol);
            else if(k%3==0)e.solido(x,y,e.arbusto);
            else e.suelo(x,y,e.flores);
        }
        // El eje central se restablece al final de generar(), de modo que
        // ambos extremos siempre son accesibles en todas las generaciones.
    }

    private static void edificio(Estado e,int x,int y,int w,int h,String clase,int variante) {
        AtlasCorregido atlas = AtlasCorregido.actual();
        BufferedImage fachada = e.villa ? VillaPublica.edificio(clase,w,h,variante) : null;
        if(fachada==null && atlas!=null)
            fachada=atlas.edificio(clase,w,h,variante+e.mapa.generacion().getNumero());
        if(fachada==null) fachada=RecursosCC0.edificio(clase,w,h,
                variante+e.mapa.generacion().getNumero());
        if(fachada==null)
            fachada=ArteRegion2D.edificio(clase,w,h,e.tema,
                    variante+e.mapa.generacion().getNumero());
        int cx=x+w/2;
        for(int dy=0;dy<h;dy++)for(int dx=0;dx<w;dx++){
            int tx=x+dx,ty=y+dy;
            if(!e.dentro(tx,ty))continue;
            BufferedImage recorte=fachada.getSubimage(dx*ArteRegion2D.PIXELES,
                    dy*ArteRegion2D.PIXELES,ArteRegion2D.PIXELES,ArteRegion2D.PIXELES);
            boolean puerta=dy==h-1&&tx==cx;
            // El sprite corregido es más pequeño que el solar. Los tiles
            // totalmente transparentes no son muros invisibles.
            if ((atlas != null || e.villa) && !puerta) {
                boolean visible=false;
                for(int py=0;py<32 && !visible;py++)
                    for(int px=0;px<32;px++)
                        if((recorte.getRGB(px,py)>>>24)>=128) {
                            visible=true;
                            break;
                        }
                if(!visible)continue;
            }
            int id=e.paleta.size();
            e.paleta.add(recorte);
            e.tipos.add(puerta?NORMAL:BLOQUEO);
            int indice=e.pos(tx,ty);
            e.capas[2][indice]=id;
            e.colisiones[indice]=e.manuales[indice]=!puerta;
        }
        e.puertas.add(new Puerta(cx,y+h-1,clase));
    }

    private static void bosque(Estado e){
        // Primero se colocan claros y una cornisa en espacios seguros.
        // Después llegan los árboles: sus copas no cortan las salidas.
        e.claro(3,3,5,4,11+e.mapa.indice());
        e.claro(23,16,6,4,19+e.mapa.generacion().getNumero());
        e.meseta(20,3,4,3,e.mapa.indice());
        for(int i=0;i<115;i++){
            int x=1+e.rnd.nextInt(e.w-2),y=1+e.rnd.nextInt(e.h-2);
            if(Math.abs(y-e.h/2)<=3)continue;
            if(i%6==0)e.hierba(x,y);
            else if(i%4==0)e.solido(x,y,e.arbusto);
            else if(i%3==0 && y>=3)e.pinoAlto(x,y,false);
            else e.solido(x,y,i%2==0?e.arbol:e.arbol2);
        }
        for(int i=0;i<30;i++){
            int x=2+e.rnd.nextInt(e.w-4),y=2+e.rnd.nextInt(e.h-4);
            if(Math.abs(y-e.h/2)>3)e.hierba(x,y);
        }
    }

    private static void costa(Estado e){
        for(int y=1;y<e.h-1;y++)for(int x=1;x<e.w-1;x++){
            if(y<8||y>17){
                e.sueloFondo(x,y,e.arena);
                if(y<5||y>20)e.lago(x,y);
                else if((x+y)%11==0)e.suelo(x,y,e.piedra);
            }
        }
        for(int x=3;x<e.w-2;x+=5){
            e.suelo(x,8,e.flores);
            e.suelo(x,16,e.arena);
        }
        for(int x=8;x<e.w-5;x+=9) {
            e.solido(x,9,e.arbusto);
            e.solido(x+2,16,e.roca);
        }
    }

    private static void montana(Estado e){
        for(int y=1;y<e.h-1;y++)for(int x=1;x<e.w-1;x++){
            int d=Math.abs(y-e.h/2);
            e.sueloFondo(x,y,d>6?e.nieve:e.piedra);
            if(d>3&&e.rnd.nextInt(5)==0)e.solido(x,y,e.roca);
            else if(d>4&&e.rnd.nextInt(9)==0 && y>2)e.pinoAlto(x,y,true);
            else if(d>4&&e.rnd.nextInt(7)==0)e.solido(x,y,e.columna);
        }
        for(int i=0;i<18;i++){
            int x=2+e.rnd.nextInt(e.w-4),y=2+e.rnd.nextInt(e.h-4);
            if(Math.abs(y-12)>3)e.suelo(x,y,e.cueva);
        }
    }

    private static void lagos(Estado e){
        for(int[] centro:new int[][]{{9,7},{27,17}}){
            for(int y=1;y<e.h-1;y++)for(int x=1;x<e.w-1;x++){
                double dx=(x-centro[0])/6.8,dy=(y-centro[1])/4.2;
                if(dx*dx+dy*dy<1)e.lago(x,y);
                else if(dx*dx+dy*dy<1.6)e.suelo(x,y,e.arena);
            }
        }
        for(int i=0;i<28;i++){
            int x=2+e.rnd.nextInt(e.w-4),y=2+e.rnd.nextInt(e.h-4);
            if(Math.abs(y-12)>3&&e.capas[1][e.pos(x,y)]!=e.agua){
                if(i%4==0)e.solido(x,y,e.arbol);
                else e.hierba(x,y);
            }
        }
    }

    private static void ruinas(Estado e){
        for(int y=2;y<e.h-2;y++)for(int x=3;x<e.w-3;x++)
            e.sueloFondo(x,y,e.piedra);
        for(int x=5;x<e.w-4;x+=6){
            e.solido(x,5,e.columna);
            e.solido(x,19,e.columna);
        }
        for(int y=3;y<e.h-3;y+=5){
            e.solido(4,y,e.valla);
            e.solido(e.w-5,y,e.valla);
        }
        for(int x=12;x<25;x++)for(int y=9;y<16;y++)
            e.suelo(x,y,e.piedra);
        e.solido(18,8,e.senal);
    }

    private static void pantano(Estado e){
        for(int y=1;y<e.h-1;y++)for(int x=1;x<e.w-1;x++){
            int n=Math.floorMod(x*7+y*13+(int)e.mapa.semilla(),23);
            if((y<9||y>15)&&n<11)e.lago(x,y);
            else if(n<15&&Math.abs(y-12)>2)e.hierba(x,y);
        }
        for(int i=0;i<24;i++){
            int x=1+e.rnd.nextInt(e.w-2),y=1+e.rnd.nextInt(e.h-2);
            if(Math.abs(y-12)>3) e.solido(x,y,e.arbusto);
        }
        for(int x=5;x<e.w-5;x+=8){
            e.suelo(x,9,e.puente);
            e.suelo(x,16,e.puente);
        }
    }

    private static void cueva(Estado e){
        for(int y=1;y<e.h-1;y++)for(int x=1;x<e.w-1;x++){
            e.sueloFondo(x,y,e.cueva);
            if(Math.abs(y-12)>4&&e.rnd.nextInt(7)==0)
                e.solido(x,y,e.roca);
            else if(Math.abs(y-12)>4&&e.rnd.nextInt(13)==0)
                e.solido(x,y,e.columna);
        }
        for(int x=4;x<e.w-3;x+=7){
            e.suelo(x,8,e.piedra);
            e.suelo(x,17,e.piedra);
        }
    }

    private static void jardin(Estado e){
        for(int y=3;y<e.h-3;y++)for(int x=3;x<e.w-3;x++)
            e.sueloFondo(x,y,e.claro);
        for(int x=4;x<e.w-4;x++){
            e.suelo(x,9,e.piedra);
            e.suelo(x,16,e.piedra);
        }
        for(int x=4;x<e.w-4;x+=4)
            for(int y:new int[]{6,7,17,18}) e.suelo(x,y,e.flores);
        for(int x=5;x<e.w-4;x+=7){
            e.solido(x,5,e.arbusto);
            e.solido(x,19,e.arbusto);
        }
        for(int y=2;y<e.h-2;y++)
            if(y<9||y>15)e.suelo(17,y,e.agua);
        e.suelo(17,8,e.puente);
        e.suelo(17,16,e.puente);
    }
}
