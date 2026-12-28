package Proyecto;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;

/** Una sola ventana durante la aventura. Todos los cambios se hacen en el hilo de Swing. */
final class Pantallas {
    enum Efecto { COMBATE, TERMINAL, CIERRE, PUERTA, FUNDIDO, MENU }
    private static JFrame marco;
    private static Runnable salida;
    private static final Color NOCHE = new Color(0x10213c);
    private static final Color AGUA = new Color(0x65e7d4);
    private static final Color ORO = new Color(0xffcf65);

    private Pantallas() {}

    static JFrame ventana() {
        if (marco == null) {
            marco = new JFrame("Pokémon");
            marco.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            marco.addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent e) {
                    if (salida != null) salida.run();
                }
            });
            Rectangle r=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            marco.setSize(Math.min(1050,r.width-24), Math.min(740,r.height-24));
            marco.setMinimumSize(new Dimension(Math.min(700,r.width-24),Math.min(520,r.height-24)));
            marco.setLocationRelativeTo(null);
            marco.setContentPane(fondo(null));
            marco.setGlassPane(new Cortina());
        }
        return marco;
    }

    static long esperaEntrada(boolean jugador) {
        if(marco==null) return 0;
        Cortina c=(Cortina)marco.getGlassPane();
        if (!c.isVisible() || c.efecto!=Efecto.COMBATE) return 0;
        return Math.max(0, c.inicio+(jugador?475:395)*1_000_000L-System.nanoTime());
    }

    static void cerrar() {
        SwingUtilities.invokeLater(() -> {
            if (marco!=null) {
                ((Cortina)marco.getGlassPane()).parar();
                marco.dispose();
                marco=null;
                salida=null;
            }
        });
    }

    private static BufferedImage captura() {
        Container panel=ventana().getContentPane();
        if (panel.getWidth()<1 || panel.getHeight()<1) return null;
        BufferedImage imagen=new BufferedImage(panel.getWidth(),panel.getHeight(),BufferedImage.TYPE_INT_RGB);
        Graphics2D g=imagen.createGraphics();
        panel.printAll(g);
        Cortina cortina=(Cortina)marco.getGlassPane();
        if (cortina.isVisible()) cortina.paint(g);
        g.dispose();
        return imagen;
    }

    private static JPanel fondo(BufferedImage imagen) {
        return new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics original) {
                Graphics2D g=(Graphics2D)original.create();
                int w=getWidth(), h=getHeight();
                if (imagen!=null) g.drawImage(imagen,0,0,w,h,null);
                else {
                    g.setPaint(new GradientPaint(0,0,new Color(0x246ca4),0,h,NOCHE));
                    g.fillRect(0,0,w,h);
                    g.setColor(new Color(255,255,255,18));
                    for (int i=-h;i<w;i+=80)
                        g.fillPolygon(new int[]{i,i+26,i+h+26,i+h},new int[]{h,h,0,0},4);
                }
                g.dispose();
            }
        };
    }

    static JFrame mostrar(String titulo,Container contenido,Runnable cerrar,Efecto efecto) {
        JFrame f=ventana();
        BufferedImage previa=f.isShowing() ? captura() : null;
        salida=cerrar;
        f.setTitle(titulo);
        f.getRootPane().setDefaultButton(null);
        f.getRootPane().unregisterKeyboardAction(KeyStroke.getKeyStroke("ESCAPE"));
        f.setContentPane(contenido);
        if (!f.isVisible()) f.setVisible(true);
        f.validate();
        Cortina cortina=(Cortina)f.getGlassPane();
        // La salida del interior ya abre el iris. Al reconstruir la calle solo
        // cambia el panel que hay debajo, sin reiniciar la animación.
        if (!(efecto==Efecto.FUNDIDO && cortina.isVisible() && cortina.efecto==Efecto.PUERTA))
            cortina.iniciar(previa,efecto);
        return f;
    }

    /** Congela la última vista sin mantener botones, temporizadores ni atajos activos. */
    static void pausa() {
        if (marco==null) return;
        ((Cortina)marco.getGlassPane()).parar();
        salida=null;
        marco.getRootPane().setDefaultButton(null);
        marco.getRootPane().unregisterKeyboardAction(KeyStroke.getKeyStroke("ESCAPE"));
        marco.setContentPane(fondo(captura()));
        marco.validate();
    }

    /** Espera una respuesta manteniendo el despacho de eventos, incluso al abrir el PC desde casa. */
    static final class Temporal extends JPanel {
        private String titulo;
        private SecondaryLoop espera;
        private JButton predeterminado;
        Temporal(String titulo) {
            super(new BorderLayout());
            this.titulo=titulo;
            registerKeyboardAction(e->dispose(),KeyStroke.getKeyStroke("ESCAPE"),WHEN_IN_FOCUSED_WINDOW);
        }
        String getTitle() { return titulo; }
        void setTitle(String texto) {
            titulo=texto;
            if (marco!=null && SwingUtilities.getWindowAncestor(this)==marco) marco.setTitle(texto);
        }
        void predeterminado(JButton boton) { predeterminado=boton; }
        Runnable alCerrar;
        void dispose() {
            if (espera!=null) espera.exit();
            else if (alCerrar!=null) alCerrar.run();
        }

        void abrir(Efecto efecto,Component foco) {
            if (!SwingUtilities.isEventDispatchThread()) {
                try { SwingUtilities.invokeAndWait(()->abrir(efecto,foco)); }
                catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
                catch (java.lang.reflect.InvocationTargetException ex) { throw new IllegalStateException(ex.getCause()); }
                return;
            }
            JFrame f=ventana();
            Container anterior=f.getContentPane();
            String nombre=f.getTitle();
            Runnable salir=salida;
            Component previo=f.getFocusOwner();
            JButton principal=f.getRootPane().getDefaultButton();
            JPanel panel=this;
            if (efecto==Efecto.MENU) {
                panel=fondo(captura());
                JPanel velo=new JPanel(new GridBagLayout()) {
                    @Override protected void paintComponent(Graphics g) {
                        g.setColor(new Color(6,18,42,128));
                        g.fillRect(0,0,getWidth(),getHeight());
                    }
                };
                velo.setOpaque(false);
                panel.setLayout(new BorderLayout());
                panel.add(velo);
                Dimension preferida=getPreferredSize();
                int ancho=Math.max(360,f.getWidth()-60), alto=Math.max(320,f.getHeight()-80);
                if (preferida.height>alto || preferida.width>ancho) {
                    JScrollPane scroll=new JScrollPane(this);
                    scroll.setPreferredSize(new Dimension(Math.min(ancho,preferida.width+22),Math.min(alto,preferida.height+22)));
                    scroll.getVerticalScrollBar().setUnitIncrement(32);
                    velo.add(scroll);
                } else velo.add(this);
            }
            espera=Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
            mostrar(titulo,panel,this::dispose,efecto);
            f.getRootPane().setDefaultButton(predeterminado);
            SwingUtilities.invokeLater(()->{
                if (!isShowing()) return;
                if (foco!=null) foco.requestFocusInWindow();
                else transferFocus();
            });
            try { espera.enter(); }
            finally {
                espera=null;
                mostrar(nombre,anterior,salir,efecto==Efecto.TERMINAL ? Efecto.CIERRE : efecto);
                f.getRootPane().setDefaultButton(principal);
                if (previo!=null) previo.requestFocusInWindow();
            }
        }
    }

    private static double suave(double t) {
        t=Math.max(0,Math.min(1,t));
        return t*t*(3-2*t);
    }

    /** La escena anterior se pinta una sola vez, respetando el recorte de Swing. */
    static void pintar(Graphics2D original,BufferedImage anterior,int w,int h,double t,Efecto efecto) {
        if (t>=1 || w<=0 || h<=0) return;
        Graphics2D g=(Graphics2D)original.create();
        try {
            if (t<=0) { g.drawImage(anterior,0,0,w,h,null); return; }
            switch (efecto) {
                case COMBATE -> duelo(g,anterior,w,h,t);
                case TERMINAL, CIERRE -> terminal(g,anterior,w,h,t,efecto==Efecto.CIERRE);
                case PUERTA -> {
                    // Iris de píxeles: cerrar sobre la calle y abrir sobre el interior.
                    if(t<.5) g.drawImage(anterior,0,0,w,h,null);
                    double radio=suave(Math.abs(t*2-1))*Math.hypot(w,h)/2;
                    int paso=Math.max(3,h/96);
                    g.setColor(NOCHE);
                    for(int y=0;y<h;y+=paso){
                        double dy=y+paso*.5-h*.5;
                        int dx=(int)Math.sqrt(Math.max(0,radio*radio-dy*dy))/paso*paso;
                        int borde=Math.max(0,(w+1)/2-dx);
                        g.fillRect(0,y,borde,paso);
                        g.fillRect(w-borde,y,borde,paso);
                    }
                }
                default -> {
                    g.setComposite(AlphaComposite.SrcOver.derive((float)(1-suave(t))));
                    g.drawImage(anterior,0,0,w,h,null);
                }
            }
        } finally { g.dispose(); }
    }

    private static void duelo(Graphics2D g,BufferedImage anterior,int w,int h,double t) {
        if(t<.5) g.drawImage(anterior,0,0,w,h,null);
        int u=Math.max(1,Math.min(w/200,h/120));
        double fase=Math.min(t,1-t);
        // Dos cortinas oblicuas con estelas escalonadas se cruzan en el centro.
        for(int i=0;i<2;i++) {
            Graphics2D lado=(Graphics2D)g.create();
            if(i==1) { lado.translate(w,h); lado.rotate(Math.PI); }
            int salto=h/4;
            int x=(int)Math.round((w+salto+14*u)*suave(fase/.39))-salto-14*u;
            lado.setColor(i==0 ? new Color(0x153967) : new Color(0x852d4c));
            lado.fillPolygon(new int[]{0,x+salto,x,0},new int[]{0,0,h/2+1,h/2+1},4);
            lado.setColor(i==0 ? AGUA : ORO);
            lado.fillPolygon(new int[]{x+salto,x+salto+3*u,x+3*u,x},new int[]{0,0,h/2+1,h/2+1},4);
            for (int j=0;j<15;j++){
                int y=(j*13%15)*h/30;
                int largo=u*(8+(j*17)%47);
                int punta=(int)((w+largo)*suave((fase-.008*(j%6))/.4));
                lado.setColor(new Color(255,255,255,35+(j%3)*15));
                lado.fillRect(punta-largo,y,largo,u*(1+j%2));
            }
            lado.dispose();
        }
        double fuerza=suave((fase-.22)/.17);
        if(fuerza<=0)return;
        g.setComposite(AlphaComposite.SrcOver.derive((float)fuerza));
        g.translate(w/2,h/2);
        int r=(int)((16+4*fuerza)*u);
        g.setColor(ORO);
        g.fillPolygon(new int[]{-r,4*u,r,-4*u},new int[]{0,-r,0,r},4);
        g.setColor(NOCHE);
        g.fillPolygon(new int[]{-r+2*u,4*u,r-2*u,-4*u},new int[]{0,-r+2*u,0,r-2*u},4);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF,Font.BOLD|Font.ITALIC,12*u));
        g.drawString("VS",-g.getFontMetrics().stringWidth("VS")/2,4*u);
    }

    private static void terminal(Graphics2D g,BufferedImage anterior,int w,int h,double t,boolean cerrar) {
        double p=suave(cerrar ? 1-t : t);
        int alto=(int)Math.round(h*p), y=(h-alto)/2;
        Graphics2D capa=(Graphics2D)g.create();
        if (cerrar) capa.clipRect(0,y,w,alto);
        else {
            var marco=new java.awt.geom.Area(new Rectangle(0,0,w,h));
            marco.subtract(new java.awt.geom.Area(new Rectangle(0,y,w,alto)));
            capa.clip(marco);
        }
        capa.drawImage(anterior,0,0,w,h,null);
        capa.dispose();
        int u=Math.max(1,h/240);
        g.setComposite(AlphaComposite.SrcOver.derive((float)Math.sin(t*Math.PI)));
        for(int lado=0;lado<2;lado++){
            int borde=lado==0 ? y : y+alto;
            for(int j=6;j>=1;j--){
                g.setColor(new Color(44,202,209,120/j));
                g.fillRect(0,borde-j*u,w,2*j*u);
            }
            g.setColor(Color.WHITE);
            g.fillRect(0,borde-u,w,2*u);
            g.setColor(AGUA);
            for(int x=0;x<w;x+=12*u)
                g.fillRect(x,borde+(lado==0 ? 2 : -4)*u,7*u,2*u);
        }
    }

    private static final class Cortina extends JComponent {
        private BufferedImage previa;
        private Efecto efecto;
        private long inicio;
        private int ms;
        private final Timer reloj=new Timer(16,e->{
            if (progreso()>=1) parar();
            else repaint();
        });
        Cortina() {
            setOpaque(false);
            addMouseListener(new MouseAdapter(){});
        }
        void iniciar(BufferedImage imagen,Efecto tipo) {
            parar();
            if (imagen==null) return;
            previa=imagen;
            efecto=tipo;
            ms=switch(tipo) {
                case COMBATE -> 640;
                case PUERTA -> 390;
                case CIERRE -> 230;
                case TERMINAL -> 320;
                case FUNDIDO -> 240;
                case MENU -> 115;
            };
            inicio=System.nanoTime();
            setVisible(true);
            reloj.start();
        }
        double progreso() { return (System.nanoTime()-inicio)/(ms*1_000_000.0); }
        void parar() { reloj.stop(); setVisible(false); previa=null; }
        @Override protected void paintComponent(Graphics original) {
            if (previa==null) return;
            Graphics2D g=(Graphics2D)original.create();
            pintar(g,previa,getWidth(),getHeight(),progreso(),efecto);
            g.dispose();
        }
    }
}
