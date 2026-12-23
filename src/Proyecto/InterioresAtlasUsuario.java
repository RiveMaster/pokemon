package Proyecto;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Distribución y colisiones compartidas por la vista previa y la partida. */
public final class InterioresAtlasUsuario {
    public static final int TILE=16;
    public static final int ESCALA=3;
    public static final int ANCHO=18;
    public static final int ALTO=13;

    public enum Tipo { CASA, TIENDA, CENTRO_POKEMON, GIMNASIO, CASINO, GOBIERNO }

    public record Mueble(int x,int y,String sprite,String descripcion,int ancho,int alto) { }

    private static int orientacion(int dx,int dy){
        if(dx!=0) return dx<0 ? SpriteJugador2D.IZQUIERDA : SpriteJugador2D.DERECHA;
        return dy<0 ? SpriteJugador2D.ESPALDA : SpriteJugador2D.FRENTE;
    }

    public static final class Interior {
        private final Tipo tipo;
        private final boolean estudio;
        boolean estudio(){return estudio;}
        private final String[][] suelos = new String[ALTO][ANCHO];
        private final String[][] paredes = new String[ALTO][ANCHO];
        private final boolean[][] bloqueado = new boolean[ALTO][ANCHO];
        private final List<Mueble> muebles=new ArrayList<>();
        private final int puertaX=ANCHO/2, puertaY=ALTO-1;
        private final AtlasUsuario16 atlas;

        private Interior(Tipo tipo,AtlasUsuario16 atlas,boolean estudio){
            this.estudio=estudio;
            this.tipo=tipo;this.atlas=atlas;
        }
        public Tipo tipo(){return tipo;}
        public String suelo(int x,int y){return suelos[y][x];}
        public String pared(int x,int y){return paredes[y][x];}
        public List<Mueble> muebles(){return List.copyOf(muebles);}
        public int puertaX(){return puertaX;}
        public int puertaY(){return puertaY;}
        public boolean puedePisar(int x,int y){
            return x>=0&&y>=0&&x<ANCHO&&y<ALTO&&!bloqueado[y][x];
        }
        public boolean esSalida(int x,int y){return x==puertaX&&y==puertaY;}
        /** Mueble vecino al jugador. Devuelve la entidad real, no solo su texto. */
        public Mueble muebleCercano(int x,int y){
            return muebleCercano(x,y,-1);
        }
        // Cuando hay dos objetos contiguos se elige el que mira el jugador.
        Mueble muebleCercano(int x,int y,int direccion){
            Mueble vecino=null;
            for(Mueble m:muebles){
                int dx=Math.max(m.x(),Math.min(x,m.x()+m.ancho()-1))-x;
                int dy=Math.max(m.y(),Math.min(y,m.y()+m.alto()-1))-y;
                if(Math.abs(dx)+Math.abs(dy)!=1) continue;
                if(vecino==null) vecino=m;
                if(direccion==orientacion(dx,dy)) return m;
            }
            return vecino;
        }
        public String interactuar(int x,int y){
            Mueble encontrado = muebleCercano(x,y);
            return encontrado == null ? null : encontrado.descripcion();
        }
        private void mueble(int x,int y,String nombre,String descripcion){
            BufferedImage sprite=atlas.spriteInterior(nombre);
            int ancho=(sprite.getWidth()+TILE-1)/TILE;
            int alto=(sprite.getHeight()+TILE-1)/TILE;
            if(x<1||y<2||x+ancho>=ANCHO-1||y+alto>=ALTO-1)
                throw new IllegalArgumentException("Mueble fuera del interior: "+nombre);
            for(int yy=y;yy<y+alto;yy++)
                for(int xx=x;xx<x+ancho;xx++){
                    if(bloqueado[yy][xx])
                        throw new IllegalArgumentException("Mueble superpuesto: "+nombre);
                    bloqueado[yy][xx]=true;
                }
            muebles.add(new Mueble(x,y,nombre,descripcion,ancho,alto));
        }
        /** Comprobar que cada habitación cuenta con una salida accesible. */
        public boolean salidaAlcanzable() {
            boolean[][] visto=new boolean[ALTO][ANCHO];
            ArrayDeque<Point> cola=new ArrayDeque<>();
            cola.add(new Point(puertaX,ALTO-2));
            while(!cola.isEmpty()){
                Point p=cola.removeFirst();
                if(!puedePisar(p.x,p.y)||visto[p.y][p.x])continue;
                if(esSalida(p.x,p.y))return true;
                visto[p.y][p.x]=true;
                cola.add(new Point(p.x+1,p.y));
                cola.add(new Point(p.x-1,p.y));
                cola.add(new Point(p.x,p.y+1));
                cola.add(new Point(p.x,p.y-1));
            }
            return false;
        }
        public boolean muebleAccesible(String nombre){
            for(Mueble m:muebles){
                if(!m.sprite().equals(nombre))continue;
                int ancho=(atlas.spriteInterior(nombre).getWidth()+TILE-1)/TILE;
                int alto=(atlas.spriteInterior(nombre).getHeight()+TILE-1)/TILE;
                for(int y=m.y();y<m.y()+alto;y++)
                    for(int x=m.x();x<m.x()+ancho;x++)
                        for(int[] d:new int[][]{{0,1},{1,0},{0,-1},{-1,0}})
                            if(puedePisar(x+d[0],y+d[1]))return true;
            }
            return false;
        }
    }

    private InterioresAtlasUsuario(){}

    public static Interior generar(Tipo tipo,AtlasUsuario16 atlas){
        return generar(tipo,atlas,0);
    }

    static Interior generar(Tipo tipo,AtlasUsuario16 atlas,int variante){
        if(tipo==null||atlas==null)throw new IllegalArgumentException("Interior y atlas requeridos");
        Interior i=new Interior(tipo,atlas,tipo==Tipo.CASA && variante==3);
        String piso=switch(tipo){
            case CASA -> "PISO_CASA";
            case TIENDA, GIMNASIO, CASINO, GOBIERNO -> "PISO_TIENDA";
            case CENTRO_POKEMON -> "PISO_CENTRO";
        };
        String pared=switch(tipo){
            case CASA -> "PARED_CASA";
            case TIENDA, GIMNASIO, CASINO, GOBIERNO -> "PARED_TIENDA";
            case CENTRO_POKEMON -> "PARED_CENTRO";
        };
        for(int y=0;y<ALTO;y++)for(int x=0;x<ANCHO;x++){
            i.suelos[y][x]=piso;
            if(x==0||x==ANCHO-1||y<2||y==ALTO-1){
                i.paredes[y][x]=pared;
                i.bloqueado[y][x]=true;
            }
        }
        i.bloqueado[ALTO-1][ANCHO/2]=false;
        i.paredes[ALTO-1][ANCHO/2]=null;

        switch(tipo){
            case CASA -> {
                if(i.estudio){
                    i.mueble(2,3,"CAMA","Descansar y recuperar los PS del equipo.");
                    i.mueble(7,3,"MAQUINA_AZUL","Abrir el PC del estudio.");
                    i.mueble(12,3,"ESTANTERIA_GRANDE","Cuaderno de campo · Busca las matas de puntas claras.");
                    i.mueble(2,8,"MACETA","Una pequeña colección de helechos.");
                    i.mueble(5,8,"DECORACION","Desde aquí se ve el jardín.");
                    i.mueble(13,8,"VITRINA","Un terrario con plantas de la región.");
                    break;
                }
                boolean espejo=variante%2!=0;
                i.mueble(espejo?13:3,3,"CAMA","Descansar y recuperar los PS del equipo.");
                i.mueble(espejo?5:10,3,"MESA","Hablar con quien vive aquí.");
                i.mueble(espejo?10:2,8,"ESTANTERIA","Un diario describe el atajo al sur de Villaverde.");
                i.mueble(espejo?2:14,4,"MACETA","Una planta de hojas aromáticas.");
                i.mueble(espejo?4:10,8,"DECORACION","Un sofá con cojines bordados.");
                i.mueble(14,8,"CORTINA","Subir al estudio de la primera planta.");
                if(variante==2) i.mueble(6,3,"TERMINAL","Abrir el PC.");
            }
            case CASINO -> {
                i.mueble(8,3,"MOSTRADOR","Consultar la ruleta de Comillas.");
                i.mueble(3,6,"MESA","Jugar a la ruleta.");
                i.mueble(12,6,"MESA","Jugar a la ruleta.");
                i.mueble(2,3,"MACETA","Una palmera de interior.");
                i.mueble(14,3,"MACETA","Una palmera de interior.");
            }
            case GOBIERNO -> {
                i.mueble(8,3,"MOSTRADOR","Solicitar audiencia con el Gobierno.");
                i.mueble(2,3,"ESTANTERIA_GRANDE","Expedientes de las ligas regionales.");
                i.mueble(12,3,"ESTANTERIA_GRANDE","Archivo de los líderes de gimnasio.");
                i.mueble(3,8,"DECORACION","Asientos de la sala de espera.");
                i.mueble(12,8,"DECORACION","Asientos de la sala de espera.");
                i.mueble(8,7,"VITRINA","El sello oficial de Vitoria.");
            }
            case TIENDA -> {
                i.mueble(8,3,"MOSTRADOR","Comprar artículos.");
                i.mueble(2,4,"ESTANTERIA_GRANDE","Productos colocados en la estantería.");
                i.mueble(12,4,"ESTANTERIA_PEQUENA","Productos para entrenadores.");
                i.mueble(6,7,"ESTANTERIA_PEQUENA","Comprar artículos para la ruta.");
                i.mueble(13,8,"VITRINA","Comprar artículos de aventura.");
                i.mueble(3,8,"CAJA_MADERA","Comprar productos recién llegados.");
            }
            case GIMNASIO -> {
                i.mueble(8,3,"MOSTRADOR","Consultar el desafío del gimnasio.");
                i.mueble(3,5,"MACETA","Un laurel de los campeones.");
                i.mueble(13,5,"MACETA","Un laurel de los campeones.");
                i.mueble(3,8,"VITRINA","Medallas de la liga local.");
                i.mueble(13,8,"VITRINA","Trofeos de la liga local.");
            }
            case CENTRO_POKEMON -> {
                i.mueble(8,3,"MOSTRADOR","Hablar con el personal de curación.");
                i.mueble(12,3,"MAQUINA_CENTRO","Curar al equipo.");
                i.mueble(2,3,"MAQUINA_AZUL","Abrir el PC.");
                i.mueble(14,8,"TERMINAL","Abrir el PC.");
                i.mueble(2,8,"VITRINA","Los peces nadan entre las algas.");
                i.mueble(5,3,"MACETA","Un helecho recién regado.");
                i.mueble(10,8,"DECORACION","Una viajera recomienda explorar la Ruta 8.");
                i.mueble(5,8,"DECORACION","Un banco para los entrenadores.");
            }
        }
        if(!i.salidaAlcanzable())
            throw new IllegalStateException("La puerta del interior ha quedado bloqueada: "+tipo);
        return i;
    }

    /**
     * Se abre como diálogo modal desde la vista previa del pueblo. Al salir
     * se devuelve el foco a la ventana principal, sin perder la posición.
     */
    public static void visitar(JFrame padre,AtlasUsuario16 atlas,Tipo tipo,Runnable volver){
        visitar(padre,atlas,tipo,volver,null);
    }

    /**
     * La partida usa el mobiliario interactivo y la vista previa conserva el atlas.
     * La acción se ejecuta solo al pulsar E, Espacio o el botón interactuar.
     */
    public static void visitar(JFrame padre,AtlasUsuario16 atlas,Tipo tipo,Runnable volver,
                                java.util.function.Consumer<Mueble> servicio){
        abrirSala(padre, generar(tipo,atlas), tipo.name().replace('_',' '), volver, null, null, null,
                servicio == null ? null : (v,m) -> servicio.accept(m));
    }

    static void abrirSala(JFrame padre, Interior i, String titulo, Runnable volver,
                          Jugador personaje, String evento, Runnable trucos, java.util.function.BiConsumer<JDialog,Mueble> servicio) {
        AtlasUsuario16 atlas=i.atlas;
        JDialog ventana=new JDialog(padre,titulo,
                Dialog.ModalityType.DOCUMENT_MODAL);
        ventana.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        ventana.setLayout(new BorderLayout());
        JLabel estado=new JLabel(" WASD / flechas · Mayús para correr · M para mapa · E para interactuar · Esc para salir");
        estado.setBorder(BorderFactory.createEmptyBorder(8,10,8,10));
        ventana.add(estado,BorderLayout.NORTH);
        class Sala extends JPanel {
            Interior actual=i;
            int retornoX, retornoY;
            final ControlPaso pasos=new ControlPaso(this,()->!ventana.isShowing(),this::avanzar);
            int origenX, origenY, duracion;
            long inicio;
            double avance=1;
            final Timer animacion=new Timer(12,e->animar());
            int fase;
            final Timer ambiente=new Timer(240,e->{fase=(fase+1)%24;repaint();});
            void avanzar(int dx,int dy){
                if(animacion.isRunning())return;
                direccion=orientacion(dx,dy);
                if(!actual.puedePisar(px+dx,py+dy)){actualizar();return;}
                origenX=px;origenY=py;
                px+=dx;py+=dy;
                paso=1+(secuencia++%2);
                duracion=pasos.milisegundos();
                inicio=System.nanoTime();
                avance=0;
                animacion.start();
                actualizar();
            }
            void animar(){
                avance=Math.min(1,(System.nanoTime()-inicio)/(duracion*1_000_000.0));
                repaint();
                if(avance<1)return;
                animacion.stop();
                paso=0;
                if(actual.esSalida(px,py)) salir();
                else pasos.continuar();
            }
            void cambiarPlanta(Interior destino,int x,int y){
                pasos.cancelar();
                animacion.stop();
                paso=0;avance=1;
                actual=destino;px=x;py=y;
                direccion=destino.estudio()?SpriteJugador2D.ESPALDA:SpriteJugador2D.FRENTE;
                fondo=ArteInterior.dibujar(actual);
                ventana.setTitle(actual.estudio() ? titulo+" · Estudio" : titulo);
                actualizar();
            }
            void salir(){
                pasos.cancelar();
                if(actual.estudio()) cambiarPlanta(i,retornoX,retornoY);
                else ventana.dispose();
            }
            @Override public void addNotify(){
                super.addNotify();
                if(servicio!=null)ambiente.start();
            }
            @Override public void removeNotify(){
                pasos.cancelar();
                ambiente.stop();
                animacion.stop();
                super.removeNotify();
            }
            int px=ANCHO/2,py=ALTO-2;
            int direccion=SpriteJugador2D.ESPALDA, paso, secuencia;
            final SpriteJugador2D jugador=SpriteJugador2D.enPartida(personaje);
            Mueble objetivo(){return actual.muebleCercano(px,py,direccion);}
            void actualizar(){
                Mueble m=objetivo();
                estado.setText(m==null ? " "+ventana.getTitle()+" · Mayús para correr · Esc para "+(actual.estudio()?"bajar":"salir")
                        : " E / Espacio · "+m.descripcion());
                repaint();
            }
            BufferedImage fondo=servicio==null ? null : ArteInterior.dibujar(i);
            {

                setFocusable(true);
                setPreferredSize(new Dimension(ANCHO*TILE*ESCALA,ALTO*TILE*ESCALA));
                javax.swing.InputMap teclas=getInputMap(WHEN_IN_FOCUSED_WINDOW);
                teclas.put(KeyStroke.getKeyStroke("shift E"),"interactuar");
                teclas.put(KeyStroke.getKeyStroke("shift SPACE"),"interactuar");
                teclas.put(KeyStroke.getKeyStroke("shift ESCAPE"),"salir");
                teclas.put(KeyStroke.getKeyStroke(KeyEvent.VK_E,0),"interactuar");
                teclas.put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE,0),"interactuar");
                getActionMap().put("interactuar",new AbstractAction(){
                    @Override public void actionPerformed(ActionEvent e){
                        pasos.cancelar();
                        if(animacion.isRunning() && actual.esSalida(px,py))return;
                        Mueble mueble=objetivo();
                        estado.setText(mueble==null?" Nada de interés cerca.":" "+mueble.descripcion());
                        if(mueble!=null && servicio!=null) {
                            if(mueble.sprite().equals("CORTINA")){
                                retornoX=px;retornoY=py;
                                cambiarPlanta(generar(Tipo.CASA,atlas,3),ANCHO/2,ALTO-2);
                                return;
                            }
                            servicio.accept(ventana,mueble);
                            SwingUtilities.invokeLater(() -> ventana.requestFocusInWindow());
                        }
                    }
                });
                teclas.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),"salir");
                getActionMap().put("salir",new AbstractAction(){
                    @Override public void actionPerformed(ActionEvent e){salir();}
                });
            }
            @Override protected void paintComponent(Graphics original){
                super.paintComponent(original);
                Graphics2D g=(Graphics2D)original.create();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                int tam=TILE*ESCALA;
                if(fondo!=null){
                    double escala=Math.min(getWidth()/(double)(ANCHO*TILE),getHeight()/(double)(ALTO*TILE));
                    g.translate((getWidth()-ANCHO*TILE*escala)/2,(getHeight()-ALTO*TILE*escala)/2);
                    g.scale(escala,escala);
                    g.drawImage(fondo,0,0,null);
                    ArteInterior.animar(g,actual,fase);
                    if(avance==1)ArteInterior.marcar(g,objetivo());
                    int x=(int)Math.round((origenX+(px-origenX)*avance)*TILE);
                    int y=(int)Math.round((origenY+(py-origenY)*avance)*TILE);
                    jugador.pintar(g,direccion,paso,x,y,TILE);
                    g.dispose();
                    return;
                }
                for(int y=0;y<ALTO;y++)for(int x=0;x<ANCHO;x++){
                    BufferedImage base=atlas.spriteInterior(i.suelo(x,y));
                    g.drawImage(base,x*tam,y*tam,tam,tam,null);
                    if(i.pared(x,y)!=null)
                        g.drawImage(atlas.spriteInterior(i.pared(x,y)),x*tam,y*tam,tam,tam,null);
                }
                for(Mueble m:i.muebles()){
                    BufferedImage sprite=atlas.spriteInterior(m.sprite());
                    g.drawImage(sprite,m.x()*tam,m.y()*tam,
                            sprite.getWidth()*ESCALA,sprite.getHeight()*ESCALA,null);
                }
                // Cursor de posición UI, sin inventar un sprite de protagonista.
                g.setColor(new Color(252,218,79));
                g.drawRect(px*tam+ESCALA,py*tam+ESCALA,
                        tam-2*ESCALA,tam-2*ESCALA);
                g.dispose();
            }
        }
        Sala lienzo=new Sala();
        if(personaje!=null) MapaVisual.instalar(lienzo,()->!lienzo.actual.esSalida(lienzo.px,lienzo.py),()->{
            lienzo.pasos.cancelar();
            MapaVisual.abrirRegion(lienzo,personaje);
        });
        MenuTrucos.instalar(lienzo,evento,()->{
            lienzo.pasos.cancelar();
            if(lienzo.actual.esSalida(lienzo.px,lienzo.py))return;
            trucos.run();
            lienzo.requestFocusInWindow();
        });
        ventana.addWindowFocusListener(new java.awt.event.WindowAdapter(){
            @Override public void windowLostFocus(java.awt.event.WindowEvent e){lienzo.pasos.cancelar();}
        });
        ventana.add(lienzo,BorderLayout.CENTER);
        JPanel acciones=new JPanel(new GridLayout(1,2,8,0));
        JButton interactuar=new JButton("Interactuar (E)");
        JButton salir=new JButton("Volver (Esc)");
        interactuar.addActionListener(e -> lienzo.getActionMap().get("interactuar")
                .actionPerformed(new ActionEvent(lienzo,ActionEvent.ACTION_PERFORMED,"interactuar")));
        salir.addActionListener(e -> lienzo.salir());
        interactuar.setFocusable(false);
        salir.setFocusable(false);
        acciones.add(interactuar);
        acciones.add(salir);
        ventana.add(acciones,BorderLayout.SOUTH);
        ventana.pack();
        Rectangle limites=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        double escala=Math.min(1,Math.min((limites.height-110.0)/(ALTO*TILE*ESCALA),
                (limites.width-24.0)/(ANCHO*TILE*ESCALA)));
        if(servicio!=null && escala<1){
            lienzo.setPreferredSize(new Dimension((int)(ANCHO*TILE*ESCALA*escala),
                    (int)(ALTO*TILE*ESCALA*escala)));
            ventana.pack();
        }
        ventana.setLocationRelativeTo(padre);
        ventana.addWindowListener(new java.awt.event.WindowAdapter(){
            @Override public void windowClosed(java.awt.event.WindowEvent e){
                if(volver!=null)volver.run();
            }
        });
        ventana.setVisible(true);
    }
}
