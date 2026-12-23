package Proyecto;

/** Pruebas sin interfaz gráfica de las reglas básicas de exploración. */
public final class ExploradorMapaSmokeTest {
    private ExploradorMapaSmokeTest() { }

    public static void main(String[] args) throws Exception {
        comprobar(!ExploradorMapa.permiteAgua(true, false),
                "sin nadador ni volador el agua está cerrada");
        comprobar(ExploradorMapa.permiteAgua(true, true),
                "un Pokémon con navegación permite cruzar agua");
        comprobar(ExploradorMapa.permiteAgua(false, false),
                "el suelo normal no requiere habilidad de navegación");

        comprobar(!ExploradorMapa.puedeEntrarCasilla(true, false, false),
                "el agua bloquea al equipo que no puede navegar");
        comprobar(ExploradorMapa.puedeEntrarCasilla(true, false, true),
                "el equipo con navegación puede entrar en agua");
        comprobar(!ExploradorMapa.puedeEntrarCasilla(true, true, true),
                "nadar no permite atravesar una pared u obstáculo");
        comprobar(!ExploradorMapa.puedeEntrarCasilla(false, true, false),
                "los árboles y paredes bloquean el paso");
        comprobar(ExploradorMapa.puedeEntrarCasilla(false, false, false),
                "una casilla libre permite caminar");

        // La vista compacta ocupa 576x384 px para el mapa de 36x24.
        // El tamaño se cambia solo en pantalla, nunca en la rejilla lógica.
        comprobar(ExploradorMapa.pixelesPorCasilla(32,0)==16,
                "mapa regional compacto: 16 px por casilla");
        comprobar(ExploradorMapa.pixelesPorCasilla(32,1)==32,
                "zoom regional nativo: 32 px por casilla");
        comprobar(ExploradorMapa.pixelesPorCasilla(32,2)==64,
                "zoom regional ampliado x2");
        comprobar(ExploradorMapa.pixelesPorCasilla(32,3)==96,
                "zoom regional ampliado x3");
        comprobar(ExploradorMapa.pixelesPorCasilla(32,4)==128,
                "zoom regional ampliado x4");
        comprobar(ExploradorMapa.pixelesPorCasilla(32,-100)==16,
                "el zoom inferior está limitado");
        comprobar(ExploradorMapa.pixelesPorCasilla(32,100)==128,
                "el zoom superior está limitado");
        comprobar(ExploradorMapa.pixelesPorCasilla(16,0)==48,
                "el zoom de mapas personalizados no cambia");
        comprobar(36*ExploradorMapa.pixelesPorCasilla(32,0)==576
                && 24*ExploradorMapa.pixelesPorCasilla(32,0)==384,
                "el mapa regional completo entra en la vista de escritorio");

        comprobar(ExploradorMapa.generaEncuentro(true),
                "la hierba está marcada como terreno de encuentros");
        comprobar(!ExploradorMapa.generaEncuentro(false),
                "no hay encuentros en caminos, agua ni suelo normal");

        PokemonBase agua = new PokemonBase("NadadorPrueba", "Water", null,
                45, 45, 45, 45, 0, null, java.util.List.of());
        PokemonBase volador = new PokemonBase("VoladorPrueba", "Flying", null,
                45, 45, 45, 45, 0, null, java.util.List.of());
        PokemonBase normal = new PokemonBase("NormalPrueba", "Normal", null,
                45, 45, 45, 45, 0, null, java.util.List.of());

        Jugador jugador = new Jugador("Prueba", new PokemonLuchador(normal, 5, 0), 0);
        jugador.getEquipo().clear();
        jugador.getEquipo().add(new PokemonLuchador(agua, 5, 0));
        comprobar(jugador.puedeNavegarAgua(), "un Pokémon de tipo Agua vivo permite nadar");
        jugador.getEquipo().get(0).recibirDaño(9999);
        comprobar(!jugador.puedeNavegarAgua(), "un Pokémon debilitado no permite nadar");
        jugador.getEquipo().clear();
        jugador.getEquipo().add(new PokemonLuchador(volador, 5, 0));
        comprobar(jugador.puedeNavegarAgua(), "un Pokémon Volador vivo permite cruzar el agua por aire");

        jugador.guardarPosicionMapa("RUTA1", 7, 9);
        int[] posicion = jugador.getPosicionMapa("RUTA1");
        comprobar(posicion != null && posicion[0] == 7 && posicion[1] == 9,
                "la posición de exploración queda guardada por mapa");
        posicion[0] = 100;
        comprobar(jugador.getPosicionMapa("RUTA1")[0] == 7,
                "la posición devuelta no permite modificar el estado interno");

        probarIVsSafari(normal);
        probarPase(jugador);
        probarMundo(jugador);
        javax.swing.SwingUtilities.invokeAndWait(ExploradorMapaSmokeTest::probarTeclas);
        probarPasoSwing(jugador);
        probarDeteccion(jugador);
        System.out.println("OK: mundo continuo, reglas de agua, colisiones, hierba, equipo y posición.");
    }

    private static void tecla(javax.swing.JComponent panel,String nombre) {
        var entrada=javax.swing.KeyStroke.getKeyStroke(nombre);
        Object clave=panel.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).get(entrada);
        comprobar(clave!=null,"falta la tecla "+nombre);
        panel.getActionMap().get(clave).actionPerformed(
                new java.awt.event.ActionEvent(panel,java.awt.event.ActionEvent.ACTION_PERFORMED,nombre));
    }

    private static void probarTeclas(){
        var panel=new javax.swing.JPanel();
        var chat=new ChatExploracion(panel);
        var pasos=new java.util.ArrayList<java.awt.Point>();
        var control=new ControlPaso(panel,chat::estaEscribiendo,(x,y)->pasos.add(new java.awt.Point(x,y)));
        int andando=control.milisegundos();
        tecla(panel,"W");
        tecla(panel,"shift pressed SHIFT");
        tecla(panel,"shift W");
        comprobar(control.milisegundos()*2==andando && pasos.size()==1,"repetición o velocidad incorrecta");
        control.continuar();
        tecla(panel,"released SHIFT");
        comprobar(control.milisegundos()==andando,"Mayús se quedó activada");
        tecla(panel,"released W");
        control.continuar();
        comprobar(pasos.size()==2 && pasos.get(1).y==-1,"no se detuvo al soltar");
        tecla(panel,"shift RIGHT");
        comprobar(pasos.size()==3 && pasos.get(2).x==1,"falló correr con flechas");
        var aperturas=new java.util.concurrent.atomic.AtomicInteger();
        MapaVisual.instalar(panel,()->!chat.estaEscribiendo(),aperturas::incrementAndGet);
        tecla(panel,"released M");
        tecla(panel,"shift released M");
        comprobar(aperturas.get()==2,"M no abre el mapa");
        chat.abrirEntrada();
        tecla(panel,"released M");
        comprobar(aperturas.get()==2,"M abrió el mapa mientras se escribía");
        control.continuar();
        tecla(panel,"shift D");
        chat.cancelarEntrada();
        control.continuar();
        comprobar(pasos.size()==3,"se movió al escribir en el chat");
    }

    private static void probarPlano(MundoContinuo mundo,java.awt.Point punto){
        var vista=new MapaVisual(mundo,Generacion.GEN1,punto);
        for(int ancho:new int[]{640,1060}){
            vista.setSize(ancho,ancho==640?400:804);
            var im=new java.awt.image.BufferedImage(ancho,vista.getHeight(),java.awt.image.BufferedImage.TYPE_INT_RGB);
            var g=im.createGraphics();
            vista.paint(g);
            g.dispose();
            var pin=vista.pixel(punto.x,punto.y);
            comprobar(punto.equals(vista.casilla(pin)),"posición del mapa desalineada");
            comprobar((im.getRGB(pin.x,pin.y)&0xffffff)==0xe8404e,"falta marcador");
            comprobar(vista.casilla(new java.awt.Point(0,0))==null,"cabecera fuera del mapa");
            for(var tramo:mundo.tramos){
                var centro=tramo.global(tramo.datos().ancho/2,tramo.datos().alto/2);
                var casilla=vista.casilla(vista.pixel(centro.x,centro.y));
                comprobar(mundo.en(casilla.x,casilla.y)==tramo,"selección incorrecta "+tramo.nombre());
            }
        }
    }

    private static void probarPasoSwing(Jugador jugador) throws Exception {
        MundoContinuo mundo = MundoContinuo.aventura(Generacion.GEN1);
        int x = mundo.tramos.get(1).x(), y = 30;
        var resultado = new java.util.concurrent.atomic.AtomicReference<ExploradorMapa.Resultado>();
        var cierre = new java.util.concurrent.atomic.AtomicBoolean();
        var panel = new java.util.concurrent.atomic.AtomicReference<ExploradorMapa.MapaCanvas>();
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            var lienzo = new ExploradorMapa.MapaCanvas(mundo, SpriteJugador2D.provisional(), x-1,y,mundo.red);
            probarPlano(mundo,new java.awt.Point(30,30));
            probarPlano(MundoContinuo.safari(Generacion.GEN1),new java.awt.Point(36,45));
            probarPlano(MundoContinuo.atlas(Generacion.GEN1),new java.awt.Point(18,12));
            panel.set(lienzo);
            ExploradorMapa.instalarMovimiento(jugador,mundo,lienzo,new javax.swing.JLabel(),resultado,
                    () -> cierre.set(true),new ChatExploracion(lienzo));
        });
        var lienzo = panel.get();
        try {
            for (String accion : java.util.List.of("derecha","izquierda")) {
                javax.swing.SwingUtilities.invokeAndWait(() -> {
                    if(accion.equals("derecha")){
                        tecla(lienzo,"shift D");
                        tecla(lienzo,"shift released D");
                        tecla(lienzo,"released SHIFT");
                    }else lienzo.getActionMap().get(accion).actionPerformed(null);
                });
                long limite = System.nanoTime()+3_000_000_000L;
                var moviendo = new java.util.concurrent.atomic.AtomicBoolean(true);
                while (moviendo.get() && System.nanoTime()<limite) {
                    Thread.sleep(15);
                    javax.swing.SwingUtilities.invokeAndWait(() -> moviendo.set(lienzo.estaMoviendo()));
                }
                comprobar(!moviendo.get() && !cierre.get() && resultado.get()==null,
                        "un cruce interrumpió la sesión");
                boolean ida = accion.equals("derecha");
                comprobar(jugador.getUbicacion()==(ida ? Ubicacion.RUTA1 : Ubicacion.VILLAVERDE),
                        "el paso no actualizó la zona");
                var inicio = mundo.inicio(jugador,jugador.getUbicacion().name());
                comprobar(inicio.x==(ida ? x : x-1) && inicio.y==y, "la partida no reanuda en el mismo punto");
            }
        } finally {
            javax.swing.SwingUtilities.invokeAndWait(lienzo::detenerTodo);
        }
    }

    private static void probarDeteccion(Jugador jugador) throws Exception {
        var mundo=MundoContinuo.aventura(Generacion.GEN1);
        var v=mundo.vigias.get(0);
        int x=v.x(), y=v.y()+4;
        comprobar(v.dy()==1 && v.distancia(mundo,x,y)==4,"primer entrenador de Ruta 1");
        var resultado=new java.util.concurrent.atomic.AtomicReference<ExploradorMapa.Resultado>();
        var cierre=new java.util.concurrent.CountDownLatch(1);
        var panel=new java.util.concurrent.atomic.AtomicReference<ExploradorMapa.MapaCanvas>();
        javax.swing.SwingUtilities.invokeAndWait(()->{
            var lienzo=new ExploradorMapa.MapaCanvas(mundo,SpriteJugador2D.enPartida(jugador),x-1,y,mundo.red);
            panel.set(lienzo);
            ExploradorMapa.instalarMovimiento(jugador,mundo,lienzo,new javax.swing.JLabel(),resultado,
                    cierre::countDown,new ChatExploracion(lienzo));
            lienzo.getActionMap().get("derecha").actionPerformed(null);
        });
        try {
            comprobar(cierre.await(4,java.util.concurrent.TimeUnit.SECONDS),"no se acercó el entrenador");
            var reto=resultado.get();
            comprobar(reto!=null && reto.vigia()==v && reto.x()==x && reto.y()==y,"reto incorrecto");
            comprobar(!jugador.vencido(v.id()),"detectar cuenta como victoria");
            comprobar(v.detectar(mundo,jugador,x,y,x,y-1)==0,"reto repetido al seguir caminando");
            comprobar(v.detectar(mundo,jugador,x-1,y,x,y)>0,"no se reactivó al volver");
            jugador.registrarVictoria(v.id());
            comprobar(v.detectar(mundo,jugador,x-1,y,x,y)==0,"entrenador ya vencido");
        } finally {
            javax.swing.SwingUtilities.invokeAndWait(panel.get()::detenerTodo);
        }
    }

    private static void probarIVsSafari(PokemonBase base) {
        var azar=new java.util.Random(777);
        boolean[] perfectoUnico=new boolean[6];
        boolean varios=false;
        for(int n=0;n<1000;n++){
            int[] ivs=ZonaSafari.crearSalvaje(base,10,azar).getIVs();
            int perfectos=0, indice=-1;
            for(int i=0;i<ivs.length;i++){
                comprobar(ivs[i]>=0 && ivs[i]<=31,"IV fuera de rango");
                if(ivs[i]==31){perfectos++;indice=i;}
            }
            comprobar(perfectos>=1,"encuentro Safari sin IV perfecto");
            if(perfectos==1) perfectoUnico[indice]=true;
            else varios=true;
        }
        for(boolean visto:perfectoUnico) comprobar(visto,"el IV garantizado debe variar");
        comprobar(varios,"el Safari debe permitir varios IV perfectos");
    }

    private static void probarPase(Jugador jugador) throws Exception {
        long inicio=1_800_000_000_000L, fin=inicio+1_200_000;
        jugador.setDinero(499);
        comprobar(!jugador.comprarSafari(inicio) && jugador.getDinero()==499,"saldo insuficiente");
        jugador.setDinero(500);
        comprobar(jugador.comprarSafari(inicio) && jugador.getDinero()==0,"precio del pase");
        comprobar("20:00".equals(ZonaSafari.reloj(jugador.tiempoSafari(inicio))),"duración inicial");
        jugador.setDinero(500);
        comprobar(jugador.comprarSafari(inicio+600_000) && jugador.getDinero()==500,"doble cobro");
        var bytes=new java.io.ByteArrayOutputStream();
        try(var out=new java.io.ObjectOutputStream(bytes)){out.writeObject(jugador);}
        try(var in=new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray()))){
            var copia=(Jugador)in.readObject();
            comprobar(copia.tiempoSafari(fin-1)==1 && "00:01".equals(ZonaSafari.reloj(1)),"pase al cargar");
            comprobar(copia.tiempoSafari(fin)==0 && copia.tiempoSafari(fin+1)==0,"caducidad del pase");
            comprobar(copia.comprarSafari(fin) && copia.getDinero()==0,"renovación");
        }
    }

    private static void probarSafari(Generacion gen,Jugador jugador){
        var m=MundoContinuo.safari(gen);
        comprobar(m.esSafari() && m.ancho==72 && m.alto==48,"reserva");
        comprobar(ZonaSafari.SALIDA.equals(m.eventoEn(36,47)),"salida");
        var visitado=recorrer(m,true,36,45);
        int[] zonas=new int[3];
        for(int y=0;y<m.alto;y++) for(int x=0;x<m.ancho;x++){
            if(!m.hierbaDeRuta(x,y))continue;
            comprobar(m.puedePisar(x,y,false) && !m.esAgua(x,y),"hierba en obstáculos");
            if(visitado[y][x])zonas[ZonaSafari.habitat(x).ordinal()]++;
        }
        comprobar(visitado[47][36] && visitado[47][35],"salida inaccesible");
        for(int n:zonas)comprobar(n>=150,"hábitat sin hierba accesible");
        jugador.setUbicacion(Ubicacion.VILLAVERDE);
        jugador.guardarPosicionMapa("VILLAVERDE",30,1);
        m.registrar(jugador,36,45);
        comprobar(jugador.getUbicacion()==Ubicacion.VILLAVERDE &&
                jugador.getPosicionMapa("VILLAVERDE")[1]==1,"se perdió el retorno");
    }

    private static void probarMundo(Jugador jugador) {
        for (Generacion gen : Generacion.values()) {
            MundoContinuo mundo = MundoContinuo.aventura(gen);
            comprobar(mundo.tramos.size() == Mapa.getRecorrido().size(), "faltan lugares de la aventura");
            comprobar(mundo.ancho == 360 && mundo.alto == 240, "dimensiones de la aventura base");
            comprobarRegion(mundo, jugador);
            comprobarRios(mundo);
            comprobar(ZonaSafari.ENTRADA.equals(mundo.eventoEn(30,0)) &&
                    ZonaSafari.ENTRADA.equals(mundo.eventoEn(29,0)),"portón norte");
            probarSafari(gen,jugador);
            jugador.setUbicacion(Ubicacion.NAVA);
            MundoContinuo atlas = MundoContinuo.atlas(gen);
            comprobar(atlas.tramos.size() == 12, "el atlas debe incluir las dos regiones nuevas");
            comprobarCruces(atlas, jugador);
            comprobar(jugador.getUbicacion()==Ubicacion.NAVA, "el atlas alteró la aventura");
            comprobar(!atlas.red.equals(mundo.red), "el atlas comparte sala con la aventura");
        }
    }

    private static boolean[][] recorrer(MundoContinuo mundo, boolean permitirHierba) {
        return recorrer(mundo,permitirHierba,30,30);
    }

    private static boolean[][] recorrer(MundoContinuo mundo, boolean permitirHierba,int inicioX,int inicioY) {
        boolean[][] visto = new boolean[mundo.alto][mundo.ancho];
        var cola = new java.util.ArrayDeque<java.awt.Point>();
        cola.add(new java.awt.Point(inicioX,inicioY));
        visto[inicioY][inicioX]=true;
        boolean[][] ocupado=new boolean[mundo.alto][mundo.ancho];
        for(var v:mundo.vigias) ocupado[v.y()][v.x()]=true;
        int[][] pasos={{1,0},{-1,0},{0,1},{0,-1}};
        while (!cola.isEmpty()) {
            var p=cola.remove();
            for (var d : pasos) {
                int x=p.x+d[0], y=p.y+d[1];
                if (!mundo.puedePisar(x,y,false) || visto[y][x] || ocupado[y][x]) continue;
                if (!permitirHierba && mundo.hierbaDeRuta(x,y)) continue;
                visto[y][x]=true;
                if (mundo.eventoEn(x,y)==null) cola.add(new java.awt.Point(x,y));
            }
        }
        return visto;
    }

    private static void comprobarRios(MundoContinuo mundo){
        for(int eje:new int[]{60,180}){
            for(int x=0;x<mundo.ancho;x++){
                boolean puente=x%60==29 || x%60==30;
                for(int y=eje-3;y<eje+2;y++){
                    comprobar(mundo.esAgua(x,y)!=puente,"cauce cortado o puente inundado");
                    comprobar(mundo.puedePisar(x,y,false)==puente,"cruce a pie incorrecto");
                    comprobar(mundo.puedePisar(x,y,true),"río no navegable");
                    comprobar(!mundo.hierbaDeRuta(x,y),"encuentro en el río");
                }
            }
        }
        for(var t:mundo.tramos){
            if(!t.ruta())continue;
            int filas=0;
            for(int y=t.y();y<t.y()+t.datos().alto;y++){
                for(int x=t.x();x<t.x()+t.datos().ancho;x++){
                    if(mundo.esAgua(x,y)){filas++;break;}
                }
            }
            comprobar(filas>=36,"afluente demasiado corto en "+t.nombre()+" ("+filas+")");
        }
    }

    private static void comprobarRegion(MundoContinuo mundo, Jugador jugador) {
        var ids=new java.util.HashSet<String>();
        for(var v:mundo.vigias){
            int x=v.x(), y=v.y(), dx=v.dx(), dy=v.dy();
            comprobar(ids.add(v.id()) && mundo.en(x,y).ruta(),"puesto inválido");
            comprobar(v.distancia(mundo,x+dx*3,y+dy*3)==3,"frente inaccesible");
            comprobar(v.distancia(mundo,x-dx,y-dy)==0 && v.distancia(mundo,x+dy,y-dx)==0,"visión lateral");
            comprobar(v.distancia(mundo,x+7*dx,y+7*dy)==0,"visión fuera del alcance");
        }
        for(var t:mundo.tramos) if(t.ruta())
            comprobar(mundo.vigias.stream().anyMatch(v->mundo.en(v.x(),v.y())==t),"ruta sin entrenadores");
        var seguro=recorrer(mundo,false);
        var aPie=recorrer(mundo,true);
        int puertas=0, rutas=0, total=0;
        var planos=new java.util.HashSet<java.util.List<Integer>>();
        for (var t : mundo.tramos) {
            int hierba=0;
            var edificios=new java.util.ArrayList<Integer>();
            int barrios=0;
            jugador.guardarPosicionMapa(t.id(),999,999);
            var inicio=mundo.inicio(jugador,t.id());
            comprobar(seguro[inicio.y][inicio.x], "inicio inseguro "+t.nombre());
            int x=t.x(), y=t.y()+30;
            comprobar(seguro[y][x] && seguro[y][x+t.datos().ancho-1], "paso lateral "+t.nombre());
            for (int cx=x+30;cx<x+t.datos().ancho;cx+=60) {
                comprobar(seguro[t.y()][cx] && seguro[t.y()+59][cx], "paso vertical "+t.nombre());
                int entrada=t.y()+1;
                mundo.registrar(jugador,cx,entrada);
                comprobar(jugador.getUbicacion()==t.lugar() &&
                        mundo.inicio(jugador,t.id()).equals(new java.awt.Point(cx,entrada)), "guardado "+t.nombre());
            }
            for (int j=t.y();j<t.y()+t.datos().alto;j++) for (int i=x;i<x+t.datos().ancho;i++) {
                comprobar(mundo.en(i,j)==t, "tramos solapados");
                if (mundo.eventoEn(i,j)!=null) {
                    if(!ZonaSafari.ENTRADA.equals(mundo.eventoEn(i,j))){
                        puertas++;
                        int u=i-x,v=j-t.y();
                        edificios.add(v*60+u);
                        barrios|=1<<((u<30?0:1)+(v<30?0:2));
                        comprobar(mundo.eventoEn(i,j+1)==null,"puertas superpuestas");
                    }
                    comprobar(seguro[j][i] && seguro[j+1][i], "puerta inaccesible "+t.nombre());
                }
                if (mundo.hierbaDeRuta(i,j)) {
                    comprobar(t.ruta() && mundo.puedePisar(i,j,false), "hierba bloqueada "+t.nombre());
                    if (aPie[j][i]) hierba++;
                }
            }
            if(!t.ruta()){
                comprobar(edificios.size()==8 && barrios==15,"distribución incompleta en "+t.nombre());
                comprobar(planos.add(edificios),"plano repetido en "+t.nombre());
            }
            if (t.ruta()) {
                rutas++;
                comprobar(hierba>=500, "poca hierba accesible en "+t.nombre()+" "+hierba);
                total+=hierba;
            }
        }
        comprobar(puertas==96 && rutas==11, "faltan lugares o puertas");
        System.out.println(mundo.red+" - hierba accesible: "+total);
    }

    private static void comprobarCruces(MundoContinuo mundo, Jugador jugador) {
        int y = mundo.alto/2;
        comprobar(!mundo.dentro(-1,y) && !mundo.dentro(mundo.ancho,y), "los extremos deben cerrar el mundo");
        for (int x=0;x<mundo.ancho;x++) {
            comprobar(mundo.puedePisar(x,y,false),"camino cortado en "+x+" de "+mundo.red);
            comprobar(mundo.eventoEn(x,y)==null, "puerta en medio del camino");
            comprobar(!mundo.hierbaDeRuta(x,y), "encuentro en el camino");
        }
        int puertas = 0, hierba = 0;
        for (var t : mundo.tramos) {
            for (int lado : new int[]{t.x(),t.x()+t.datos().ancho-1}) {
                mundo.registrar(jugador,lado,y);
                if (t.lugar()!=null)
                    comprobar(jugador.getUbicacion()==t.lugar(), "lugar incorrecto tras cruzar");
                comprobar(jugador.getPosicionMapa(t.id())[0]==lado-t.x(), "guardado global en archivo local");
                comprobar(mundo.inicio(jugador,t.id()).equals(new java.awt.Point(lado,y)), "fallo al reanudar");
            }
            for (int j=0;j<t.datos().alto;j++) for (int i=0;i<t.datos().ancho;i++) {
                int gx=t.x()+i, gy=t.y()+j;
                if (mundo.eventoEn(gx,gy)!=null) {
                    puertas++;
                    comprobar(mundo.puedePisar(gx,gy,false) && mundo.puedePisar(gx,gy+1,false),
                            "puerta bloqueada en "+t.nombre());
                }
                if (mundo.hierbaDeRuta(gx,gy)) {
                    hierba++;
                    comprobar(t.ruta() && t.datos().esHierba(i,j), "encuentro fuera de ruta");
                }
            }
            if (t.x()==0) continue;
            var img = new java.awt.image.BufferedImage(64,32,java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var g=img.createGraphics();
            g.setClip(0,0,64,32);
            g.translate(-(t.x()-1)*32,-y*32);
            ExploradorMapa.pintarTerreno(g,mundo,32,0,false);
            g.dispose();
            for(int px=0;px<64;px++)
                comprobar(img.getRGB(px,16)>>>24==255,"hueco en la unión de "+t.nombre());
        }
        boolean aventura=mundo.tramos.get(0).lugar()!=null;
        comprobar(puertas==(aventura ? 96 : 24), "faltan puertas en "+mundo.red);
        comprobar(aventura ? hierba>0 : hierba==0, "encuentros en "+mundo.red);
    }

    private static void comprobar(boolean condicion, String mensaje) {
        if (!condicion) throw new AssertionError(mensaje);
    }
}
