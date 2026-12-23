package Proyecto;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Sistema visual común: paleta Pokémon, paneles redondeados y controles grandes.
 * Todos los menús principales utilizan esta clase para mantener una apariencia coherente.
 */
public final class UIJuego {
    private static final Color AZUL = new Color(37, 91, 160);
    private static final Color AZUL_OSCURO = new Color(24, 55, 102);
    private static final Color ROJO = new Color(220, 65, 65);
    private static final Color FONDO = new Color(239, 245, 250);
    private static final Color TEXTO = new Color(37, 49, 66);
    private static final Font FUENTE = new Font("SansSerif", Font.PLAIN, 15);
    private static final Font TITULO = new Font("SansSerif", Font.BOLD, 23);

    private UIJuego() { }

    public static boolean disponible() {
        return !GraphicsEnvironment.isHeadless();
    }

    public static int elegir(String titulo, String mensaje, String... opciones) {
        if (!disponible() || opciones == null || opciones.length == 0) return -1;
        final int[] seleccion = {-1};
        JDialog dialogo = crearDialogo(titulo, mensaje);
        JPanel botones = new JPanel(new GridLayout(0, opciones.length > 4 ? 2 : 1, 9, 9));
        botones.setOpaque(false);
        for (int i = 0; i < opciones.length; i++) {
            final int indice = i;
            JButton boton = boton(opciones[i], i == 0);
            boton.addActionListener(e -> { seleccion[0] = indice; dialogo.dispose(); });
            botones.add(boton);
        }
        JPanel contenido = contenido(dialogo);
        if (opciones.length > 8) {
            JScrollPane desplazamiento = new JScrollPane(botones,
                    JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                    JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            desplazamiento.setPreferredSize(new Dimension(465, 325));
            desplazamiento.setBorder(BorderFactory.createEmptyBorder());
            desplazamiento.getVerticalScrollBar().setUnitIncrement(22);
            contenido.add(desplazamiento, BorderLayout.CENTER);
        } else {
            contenido.add(botones, BorderLayout.SOUTH);
        }
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        instalarNavegacion(dialogo);
        dialogo.pack();
        dialogo.setMinimumSize(new Dimension(410, dialogo.getHeight()));
        dialogo.setLocationRelativeTo(null);
        dialogo.setVisible(true);
        return seleccion[0];
    }

    static Jugador.Genero elegirGenero(Jugador.Genero actual) {
        String mensaje = "Elige el género de tu personaje. Puedes cambiarlo desde el menú.";
        if (SpriteJugador2D.enPartida().esPersonalizado())
            mensaje = "Tu hoja personalizada se usará en ambas opciones. Estos son los diseños predeterminados.";
        JDialog dialogo = crearDialogo("Elige tu personaje", mensaje);
        JPanel opciones = new JPanel(new GridLayout(1, 2, 12, 0));
        opciones.setOpaque(false);
        Jugador.Genero[] respuesta = {null};
        for (Jugador.Genero genero : Jugador.Genero.values()) {
            String nombre = genero == Jugador.Genero.MUJER ? "Mujer" : "Hombre";
            JButton elegir = boton(nombre, genero == actual);
            Image pose = EntrenadorRegion2D.fotograma(genero, SpriteJugador2D.FRENTE, 0);
            elegir.setIcon(new ImageIcon(pose.getScaledInstance(96, 144, Image.SCALE_REPLICATE)));
            elegir.setVerticalTextPosition(SwingConstants.BOTTOM);
            elegir.setHorizontalTextPosition(SwingConstants.CENTER);
            elegir.setIconTextGap(10);
            elegir.setFocusPainted(true);
            elegir.addActionListener(e -> { respuesta[0] = genero; dialogo.dispose(); });
            opciones.add(elegir);
        }
        contenido(dialogo).add(opciones, BorderLayout.CENTER);
        JButton volver = boton("Volver", false);
        volver.addActionListener(e -> dialogo.dispose());
        contenido(dialogo).add(volver, BorderLayout.SOUTH);
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        instalarNavegacion(dialogo);
        dialogo.pack();
        dialogo.setLocationRelativeTo(null);
        dialogo.setVisible(true);
        return respuesta[0];
    }

    public static String pedirTexto(String titulo, String mensaje, String inicial) {
        if (!disponible()) return null;
        JDialog dialogo = crearDialogo(titulo, mensaje);
        JTextField campo = new JTextField(inicial == null ? "" : inicial, 22);
        campo.setFont(FUENTE);
        campo.setForeground(TEXTO);
        campo.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(190, 207, 224), 1, true),
                new EmptyBorder(11, 12, 11, 12)));
        JPanel contenido = contenido(dialogo);
        contenido.add(campo, BorderLayout.CENTER);
        final String[] valor = {null};
        JButton aceptar = boton("Aceptar", true);
        JButton cancelar = boton("Cancelar", false);
        JPanel botones = new JPanel(new GridLayout(1, 2, 9, 0));
        botones.setOpaque(false);
        botones.add(aceptar);
        botones.add(cancelar);
        contenido.add(botones, BorderLayout.SOUTH);
        aceptar.addActionListener(e -> { valor[0] = campo.getText().trim(); dialogo.dispose(); });
        cancelar.addActionListener(e -> dialogo.dispose());
        campo.addActionListener(e -> aceptar.doClick());
        dialogo.getRootPane().setDefaultButton(aceptar);
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialogo.pack();
        dialogo.setMinimumSize(new Dimension(410, dialogo.getHeight()));
        dialogo.setLocationRelativeTo(null);
        campo.requestFocusInWindow();
        dialogo.setVisible(true);
        return valor[0];
    }

    public static void mensaje(String titulo, String mensaje) {
        if (!disponible()) { System.out.println(mensaje); return; }
        JDialog dialogo = crearDialogo(titulo, mensaje);
        JPanel contenido = contenido(dialogo);
        JButton aceptar = boton("Continuar", true);
        aceptar.addActionListener(e -> dialogo.dispose());
        JPanel botones = new JPanel(new BorderLayout());
        botones.setOpaque(false);
        botones.add(aceptar, BorderLayout.EAST);
        contenido.add(botones, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(aceptar);
        dialogo.pack();
        dialogo.setMinimumSize(new Dimension(390, dialogo.getHeight()));
        dialogo.setLocationRelativeTo(null);
        dialogo.setVisible(true);
    }

    public static boolean confirmar(String titulo, String mensaje) {
        if (!disponible()) return false;
        return elegir(titulo, mensaje, "Sí", "No") == 0;
    }

    private static JDialog crearDialogo(String titulo, String mensaje) {
        Window propietario = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
        JDialog dialogo = new JDialog(propietario, titulo, Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialogo.setResizable(false);
        dialogo.getContentPane().setLayout(new BorderLayout());
        JPanel cabecera = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setPaint(new GradientPaint(0, 0, AZUL, getWidth(), getHeight(), AZUL_OSCURO));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(255, 255, 255, 35));
                g2.fillOval(getWidth() - 76, -38, 112, 112);
                g2.dispose();
            }
        };
        cabecera.setBorder(new EmptyBorder(17, 22, 17, 22));
        JLabel marca = new JLabel("POKÉMON");
        marca.setForeground(new Color(255, 224, 105));
        marca.setFont(new Font("SansSerif", Font.BOLD, 12));
        JLabel encabezado = new JLabel(titulo == null ? "Pokémon" : titulo);
        encabezado.setForeground(Color.WHITE);
        encabezado.setFont(TITULO);
        JPanel titulos = new JPanel(new GridLayout(2, 1, 0, 3));
        titulos.setOpaque(false);
        titulos.add(marca);
        titulos.add(encabezado);
        cabecera.add(titulos, BorderLayout.CENTER);

        JPanel contenido = new JPanel(new BorderLayout(0, 18));
        contenido.setName("contenido");
        contenido.setBackground(FONDO);
        contenido.setBorder(new EmptyBorder(20, 22, 20, 22));
        JTextArea texto = new JTextArea(mensaje == null ? "" : mensaje);
        texto.setFont(FUENTE);
        texto.setForeground(TEXTO);
        texto.setBackground(FONDO);
        texto.setEditable(false);
        texto.setFocusable(false);
        texto.setLineWrap(true);
        texto.setWrapStyleWord(true);
        texto.setColumns(30);
        texto.setRows(Math.max(2, Math.min(5, (mensaje == null ? 0 : mensaje.length()) / 43 + 1)));
        contenido.add(texto, BorderLayout.NORTH);
        dialogo.getContentPane().add(cabecera, BorderLayout.NORTH);
        dialogo.getContentPane().add(contenido, BorderLayout.CENTER);
        return dialogo;
    }

    /** Permite recorrer las opciones con flechas además de Tab y ratón. */
    private static void instalarNavegacion(JDialog dialogo) {
        JRootPane raiz = dialogo.getRootPane();
        InputMap mapa = raiz.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap acciones = raiz.getActionMap();
        mapa.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "siguienteOpcion");
        mapa.put(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), "siguienteOpcion");
        mapa.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "anteriorOpcion");
        mapa.put(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), "anteriorOpcion");
        acciones.put("siguienteOpcion", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                KeyboardFocusManager.getCurrentKeyboardFocusManager().focusNextComponent();
            }
        });
        acciones.put("anteriorOpcion", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                KeyboardFocusManager.getCurrentKeyboardFocusManager().focusPreviousComponent();
            }
        });
    }

    private static JPanel contenido(JDialog dialogo) {
        for (Component componente : dialogo.getContentPane().getComponents()) {
            if (componente instanceof JPanel && "contenido".equals(componente.getName()))
                return (JPanel) componente;
        }
        throw new IllegalStateException("No se encontró el panel de contenido");
    }

    private static JButton boton(String texto, boolean principal) {
        JButton b = new JButton(texto) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color base = principal ? AZUL : Color.WHITE;
                if (getModel().isPressed()) base = principal ? AZUL_OSCURO : new Color(222, 233, 244);
                else if (getModel().isRollover()) base = principal ? new Color(51, 112, 187) : new Color(235, 243, 250);
                g2.setColor(base);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 15, 15));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(new Font("SansSerif", Font.BOLD, 14));
        b.setForeground(principal ? Color.WHITE : TEXTO);
        b.setContentAreaFilled(false);
        b.setOpaque(false);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(principal ? AZUL : new Color(197, 211, 225), 1, true),
                new EmptyBorder(11, 15, 11, 15)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
}
