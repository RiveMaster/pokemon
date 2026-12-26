package Proyecto;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;

/** Una sola ventana durante la aventura. Todos los cambios se hacen en el hilo de Swing. */
final class Pantallas {
    enum Efecto { COMBATE, TERMINAL, FUNDIDO, MENU }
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
        ((Cortina)f.getGlassPane()).iniciar(previa,efecto);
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
                mostrar(nombre,anterior,salir,efecto);
                f.getRootPane().setDefaultButton(principal);
                if (previo!=null) previo.requestFocusInWindow();
            }
        }
    }

    /** Dibuja la escena saliente encima de la entrante, sin escalar las figuras. */
    static void pintar(Graphics2D g,BufferedImage anterior,int w,int h,double t,Efecto efecto) {
        if (t>=1) return;
        if (t<=0) { g.drawImage(anterior,0,0,w,h,null); return; }
        double p=t*t*(3-2*t);
        if (efecto==Efecto.COMBATE) {
            for(int i=0;i<12;i++){
                int y=h*i/12, alto=h*(i+1)/12-y;
                int borde=(int)Math.round(w*(1-Math.abs(2*p-1)));
                boolean izquierda=i%2==0;
                int x=izquierda ? 0 : w-borde;
                if (p<0.5) {
                    g.setClip(0,y,w,alto);
                    g.drawImage(anterior,0,0,w,h,null);
                    g.setClip(0,0,w,h);
                }
                g.setColor(NOCHE);
                g.fillRect(x,y,borde,alto);
                g.setColor(i%3==0 ? ORO : AGUA);
                g.fillRect(izquierda ? borde-6 : x,y,6,alto);
            }
        } else if (efecto==Efecto.TERMINAL) {
            int alto=(int)Math.round(h*p), y=(h-alto)/2;
            g.setClip(0,0,w,y);
            g.drawImage(anterior,0,0,w,h,null);
            g.setClip(0,y+alto,w,h-y-alto);
            g.drawImage(anterior,0,0,w,h,null);
            g.setClip(0,0,w,h);
            g.setColor(AGUA);
            g.fillRect(0,y,w,3);
            g.fillRect(0,y+alto-3,w,3);
        } else {
            g.setComposite(AlphaComposite.SrcOver.derive((float)(1-p)));
            g.drawImage(anterior,0,0,w,h,null);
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
                case COMBATE -> 480;
                case TERMINAL -> 290;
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
