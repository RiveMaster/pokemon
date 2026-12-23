package Proyecto;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import javax.swing.*;

/** Vista de solo lectura del mundo que ya está cargado en la partida. */
final class MapaVisual extends JPanel {
    private static final Color MAR=new Color(0x102738), TINTA=new Color(0x18394a),
            CREMA=new Color(0xfff8df), ORO=new Color(0xffcf62), ROJO=new Color(0xe8404e);
    private final MundoContinuo mundo;
    private final Generacion gen;
    private final Point jugador;
    private final BufferedImage terreno;
    private Point cursor;
    private final java.util.Map<MundoContinuo.Tramo,Set<String>> serviciosPorZona=new java.util.HashMap<>();

    static void instalar(JComponent panel,BooleanSupplier permitido,Runnable mostrar){
        // Al soltar M se evita que la repetición del teclado reabra el diálogo.
        for(int mod:new int[]{0,InputEvent.SHIFT_DOWN_MASK})
            panel.registerKeyboardAction(e->{if(permitido.getAsBoolean())mostrar.run();},
                    KeyStroke.getKeyStroke(KeyEvent.VK_M,mod,true),WHEN_IN_FOCUSED_WINDOW);
    }

    static void abrirRegion(JComponent origen,Jugador jugador){
        MundoContinuo region=ExploradorMapa.mundo(jugador.getGeneracion(),false);
        String actual=jugador.getUbicacion().name();
        String id=region.tramos.stream().anyMatch(t->t.id().equals(actual))?actual:region.tramos.get(0).id();
        abrir(origen,jugador,region,region.inicio(jugador,id));
    }

    static void abrir(JComponent origen,Jugador jugador,MundoContinuo mundo,Point punto){
        Window padre=SwingUtilities.getWindowAncestor(origen);
        JDialog ventana=new JDialog(padre,"Mapa · "+jugador.getGeneracion().etiqueta(),Dialog.ModalityType.DOCUMENT_MODAL);
        ventana.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        MapaVisual vista=new MapaVisual(mundo,jugador.getGeneracion(),punto);
        ventana.setContentPane(vista);
        instalar(vista,()->true,ventana::dispose);
        vista.registerKeyboardAction(e->ventana.dispose(),KeyStroke.getKeyStroke("ESCAPE"),WHEN_IN_FOCUSED_WINDOW);
        if(vista.local()){
            vista.registerKeyboardAction(e->{
                ventana.dispose();
                abrirRegion(origen,jugador);
            },KeyStroke.getKeyStroke("G"),WHEN_IN_FOCUSED_WINDOW);
        }
        Rectangle pantalla=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        vista.setPreferredSize(new Dimension(Math.min(1060,pantalla.width-40),Math.min(804,pantalla.height-80)));
        ventana.pack();
        ventana.setLocationRelativeTo(padre);
        ventana.setVisible(true);
        origen.requestFocusInWindow();
    }

    MapaVisual(MundoContinuo mundo,Generacion gen,Point jugador){
        this.mundo=mundo;
        this.gen=gen;
        this.jugador=new Point(jugador);
        int escala=Math.max(1,Math.min(10,1296/Math.max(mundo.ancho,mundo.alto)));
        terreno=new BufferedImage(mundo.ancho*escala,mundo.alto*escala,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=terreno.createGraphics();
        g.setColor(MAR);
        g.fillRect(0,0,terreno.getWidth(),terreno.getHeight());
        ExploradorMapa.pintarTerreno(g,mundo,escala,0,false);
        g.dispose();
        setBackground(MAR);
        MouseAdapter raton=new MouseAdapter(){
            @Override public void mouseMoved(MouseEvent e){cursor=casilla(e.getPoint());repaint();}
            @Override public void mouseExited(MouseEvent e){cursor=null;repaint();}
        };
        addMouseMotionListener(raton);
        addMouseListener(raton);
    }

    private boolean local(){return mundo.tramos.get(0).lugar()==null;}

    private boolean compacto(){return getWidth()<780 || getHeight()<460;}

    Rectangle zona(){
        int w=Math.max(1,getWidth()-(compacto()?32:286)),h=Math.max(1,getHeight()-112);
        double factor=Math.min(w/(double)mundo.ancho,h/(double)mundo.alto);
        int ancho=Math.max(1,(int)(mundo.ancho*factor)),alto=Math.max(1,(int)(mundo.alto*factor));
        return new Rectangle(16+(w-ancho)/2,64+(h-alto)/2,ancho,alto);
    }

    Point casilla(Point pixel){
        Rectangle r=zona();
        if(!r.contains(pixel))return null;
        int x=(pixel.x-r.x)*mundo.ancho/r.width,y=(pixel.y-r.y)*mundo.alto/r.height;
        return mundo.dentro(x,y)?new Point(x,y):null;
    }

    Point pixel(double x,double y){
        Rectangle r=zona();
        return new Point(r.x+(int)((x+.5)*r.width/mundo.ancho),r.y+(int)((y+.5)*r.height/mundo.alto));
    }

    private String nombre(Point p){
        if(mundo.esSafari())return "Safari · "+ZonaSafari.habitat(p.x).nombre;
        return mundo.en(p.x,p.y).nombre();
    }

    private static String corto(String nombre){
        return nombre.replaceFirst("^(Ciudad |Pueblo )","").split(" \\(")[0];
    }

    private static void texto(Graphics2D g,String s,int x,int y,int tam,Color color){
        g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,tam));
        g.setColor(color);
        g.drawString(s,x,y);
    }

    private void etiqueta(Graphics2D g,String s,Point p,boolean destaca,int ancho){
        int tam=ancho<94?10:12;
        g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,tam));
        int w=g.getFontMetrics().stringWidth(s)+12;
        if(w>ancho-2)return;
        Point pin=pixel(jugador.x,jugador.y);
        if(Math.abs(pin.x-p.x)<w/2+10 && Math.abs(pin.y-p.y)<21)
            p.translate(0,pin.y>=p.y && p.y-zona().y>33?-23:23);
        g.setColor(destaca?ORO:TINTA);
        g.fillRoundRect(p.x-w/2,p.y-10,w,20,8,8);
        texto(g,s,p.x-w/2+6,p.y+4,tam,destaca?MAR:Color.WHITE);
    }

    private void ficha(Graphics2D g,Point p,int x){
        var t=mundo.en(p.x,p.y);
        texto(g,"TU POSICIÓN",x,97,12,ORO);
        texto(g,corto(nombre(jugador)),x,126,19,Color.WHITE);
        texto(g,"X "+(jugador.x+1)+"    Y "+(jugador.y+1),x,149,14,CREMA);
        g.setColor(new Color(0x436174));
        g.drawLine(x,173,x+206,173);
        texto(g,cursor==null?"ZONA ACTUAL":"EXPLORANDO",x,203,12,ORO);
        texto(g,corto(nombre(p)),x,232,17,Color.WHITE);
        int y=262;
        for(String s:serviciosPorZona.computeIfAbsent(t,this::servicios)){
            texto(g,"•  "+s,x,y,14,CREMA);
            y+=23;
        }
        if(getHeight()>570){
            int base=getHeight()-153;
            int[] colores={ROJO.getRGB(),0x388b51,0x39b6e5,0xf5dfab};
            String[] claves={"Tú","Hierba alta","Agua","Camino"};
            for(int i=0;i<claves.length;i++){
                g.setColor(new Color(colores[i]));
                g.fillRoundRect(x,base+i*24,13,13,4,4);
                texto(g,claves[i],x+23,base+12+i*24,13,CREMA);
            }
        }
    }

    private Set<String> servicios(MundoContinuo.Tramo t){
        Set<String> servicios=new LinkedHashSet<>();
        if(mundo.esSafari()){
            servicios.add("Encuentros salvajes");
            servicios.add("Salida por el sur");
        }else if(t.ruta()){
            if(t.nombre().contains("("))servicios.add(t.nombre().split(" \\(")[1].replace(")",""));
            servicios.add("Hierba alta");
        }else{
            for(int y=0;y<t.datos().alto;y++)for(int col=0;col<t.datos().ancho;col++){
                String evento=t.datos().eventoEn(col,y);
                if(evento==null)continue;
                String servicio=switch(evento){
                    case "CENTRO_POKEMON","CENTRO_POKÉMON" -> "Centro Pokémon";
                    case "TIENDA" -> "Tienda";
                    case "CASA_MAMA" -> "Casa de mamá";
                    case "GIMNASIO" -> "Gimnasio";
                    case "CASINO" -> "Casino";
                    case "GOBIERNO" -> "Gobierno";
                    case ZonaSafari.ENTRADA -> "Safari · acceso norte";
                    default -> null;
                };
                if(servicio!=null)servicios.add(servicio);
            }
        }
        return servicios;
    }

    @Override protected void paintComponent(Graphics original){
        super.paintComponent(original);
        Graphics2D g=(Graphics2D)original.create();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Rectangle r=zona();
        Point foco=cursor==null?jugador:cursor;
        var seleccionado=mundo.en(foco.x,foco.y);
        texto(g,"Mapa  /  "+gen.etiqueta(),18,38,compacto()?17:23,CREMA);
        texto(g,"M  /  Esc   ·   Volver",getWidth()-156,36,13,ORO);
        g.setColor(new Color(0x517080));
        g.fillRect(r.x-2,r.y-2,r.width+4,r.height+4);
        g.drawImage(terreno,r.x,r.y,r.width,r.height,null);
        if(mundo.ancho>5*mundo.alto && r.height<100 && getHeight()>380){
            // En los recorridos lineales se amplía la zona bajo el puntero.
            int escala=terreno.getWidth()/mundo.ancho;
            int w=seleccionado.datos().ancho,h=seleccionado.datos().alto;
            int sx=seleccionado.x()*escala,sy=seleccionado.y()*escala;
            double k=Math.min(r.width/(double)w,(r.y-108)/(double)h);
            int dw=(int)(w*k),dh=(int)(h*k),x=r.x+(r.width-dw)/2;
            g.drawImage(terreno,x,r.y-dh-14,x+dw,r.y-14,sx,sy,sx+w*escala,sy+h*escala,null);
            texto(g,seleccionado.nombre(),x,r.y-dh-24,14,CREMA);
        }
        if(mundo.esSafari()){
            for(int x:new int[]{12,36,60})
                etiqueta(g,ZonaSafari.habitat(x).nombre,pixel(x,6),
                        ZonaSafari.habitat(x)==ZonaSafari.habitat(foco.x),r.width/3);
        }else for(var t:mundo.tramos){
            int w=t.datos().ancho*r.width/mundo.ancho;
            int h=t.datos().alto*r.height/mundo.alto;
            Point centro=pixel(t.x()+(t.datos().ancho-1)/2.0,t.y()+(t.datos().alto-1)/2.0);
            if(t==seleccionado){
                g.setColor(ORO);
                g.setStroke(new BasicStroke(2));
                g.drawRect(centro.x-w/2,centro.y-h/2,w-1,h-1);
            }
            if(h>=24)etiqueta(g,corto(t.nombre()),centro,t==seleccionado,w);
            if(t.lugar()==Ubicacion.VILLAVERDE && ZonaSafari.ENTRADA.equals(t.datos().eventoEn(MapasRegion2D.EJE_X,0)))
                etiqueta(g,"↑ Safari",pixel(t.x()+MapasRegion2D.EJE_X-0.5,t.y()+4),false,w);
        }
        Point pin=pixel(jugador.x,jugador.y);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(MAR);g.fillOval(pin.x-10,pin.y-10,21,21);
        g.setColor(Color.WHITE);g.fillOval(pin.x-9,pin.y-9,19,19);
        g.setColor(ROJO);g.fillOval(pin.x-6,pin.y-6,13,13);
        if(!compacto())ficha(g,foco,getWidth()-231);
        String pie=compacto() || local()?nombre(foco):"Pasa el ratón por una zona para ver sus servicios.";
        texto(g,local()?"G · Mapa de la generación      "+pie:pie,18,getHeight()-17,13,CREMA);
        g.dispose();
    }
}
