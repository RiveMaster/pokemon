package Proyecto;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;

/**
 * Combate animado con imágenes locales y hojas compatibles con SpriteCollab.
 * Las animaciones se leen de AnimData.xml y se reproducen a 60 FPS aprox.
 * El juego funciona sin red desde el primer arranque.
 */
public final class SpriteCollabUI {
    private static final Path CACHE = Paths.get(System.getProperty("user.home"), ".pokemon", "spritecollab");
    private static final ExecutorService LECTURAS = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "spritecollab-cache"); t.setDaemon(true); return t;
    });
    private static final Map<Integer, CompletableFuture<SpriteSet>> RECURSOS = new ConcurrentHashMap<>();

    private static JFrame ventanaCombate;
    private static SpriteActor actorJugador, actorRival;
    private static JLabel datosJugador, datosRival;
    private static JPanel panelInteraccion;
    private static JLabel textoCombate;
    private static JPanel campoBatalla;
    private static EfectosCombate efectosCombate;

    private SpriteCollabUI() { }

    public static void mostrarCombate(PokemonLuchador jugador, PokemonLuchador rival) {
        if (GraphicsEnvironment.isHeadless() || jugador == null || rival == null) return;
        SwingUtilities.invokeLater(() -> {
            if (ventanaCombate == null || !ventanaCombate.isDisplayable()) crearVentanaCombate();
            actualizarLado(jugador, actorJugador, datosJugador, true);
            actualizarLado(rival, actorRival, datosRival, false);
        });
    }

    public static void cerrarCombate() {
        SwingUtilities.invokeLater(() -> {
            if (actorJugador != null) actorJugador.detener();
            if (actorRival != null) actorRival.detener();
            if (efectosCombate != null) efectosCombate.detener();
            if (ventanaCombate != null) Pantallas.pausa();
            ventanaCombate = null;
            campoBatalla = null;
            actorJugador = null;
            actorRival = null;
            panelInteraccion = null;
            efectosCombate = null;
        });
    }

    /** Reproduce el ataque del Pokémon que acaba de elegir un movimiento. */
    public static void animarAtaque(PokemonLuchador atacante) {
        animar(atacante, "Attack", false);
    }

    /** Proyecta un efecto de tipo original encima del ataque del Pokémon. */
    public static void animarAtaque(PokemonLuchador atacante, Movimiento movimiento) {
        animar(atacante, "Attack", false,
                movimiento == null ? null : movimiento.getTipo());
    }

    /** Reproduce el impacto recibido. */
    public static void animarDaño(PokemonLuchador objetivo) {
        animar(objetivo, "Hurt", false);
    }

    /** Reproduce el desmayo y deja al Pokémon tumbado. */
    public static void animarDerrota(PokemonLuchador derrotado) {
        animar(derrotado, "Faint", false);
    }

    private static void animar(PokemonLuchador pokemon, String nombre, boolean ignorado) {
        animar(pokemon, nombre, ignorado, null);
    }

    private static void animar(PokemonLuchador pokemon, String nombre, boolean ignorado, String tipo) {
        if (pokemon == null || GraphicsEnvironment.isHeadless()) return;
        // Se espera en el hilo del combate, nunca en el EDT: cada ataque, impacto
        // y desmayo puede verse antes de que empiece la siguiente acción.
        boolean enEDT = SwingUtilities.isEventDispatchThread();
        CountDownLatch terminado = new CountDownLatch(1);
        ejecutarEnEDT(() -> {
            SpriteActor actor = actorJugador != null && actorJugador.representa(pokemon)
                    ? actorJugador
                    : actorRival != null && actorRival.representa(pokemon) ? actorRival : null;
            if (actor == null) { terminado.countDown(); return; }
            actor.reproducir(nombre);
            if ("Attack".equals(nombre) && efectosCombate != null)
                efectosCombate.reproducir(tipo, actor.jugador);
            javax.swing.Timer espera = new javax.swing.Timer(
                    "Attack".equals(nombre) ? 580 : "Hurt".equals(nombre) ? 380 : 740,
                    e -> terminado.countDown());
            espera.setRepeats(false);
            espera.start();
        });
        if (!enEDT) {
            try { terminado.await(1050, TimeUnit.MILLISECONDS); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    private static void crearVentanaCombate() {
        JPanel vista=new JPanel(new BorderLayout());
        JPanel campo = new JPanel(null) {
            @Override protected void paintComponent(Graphics graficos) {
                super.paintComponent(graficos);
                Graphics2D g = (Graphics2D) graficos.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                // Terreno de combate dibujado con capas y siluetas retro, sin filtros borrosos.
                int w = getWidth(), h = getHeight();
                ArteVisualRetro.pintarFondoCombate(g, w, h);
                // Plataformas elípticas clásicas; la superior parece más lejana.
                int rivalX = w * 58 / 100, rivalY = h * 47 / 100;
                g.setColor(new Color(107, 148, 112));
                g.fillOval(rivalX, rivalY, w * 30 / 100, Math.max(22, h / 10));
                g.setColor(new Color(147, 190, 128));
                g.fillOval(rivalX + 7, rivalY + 2, w * 28 / 100, Math.max(17, h / 13));
                int jugadorX = w * 6 / 100, jugadorY = h * 74 / 100;
                g.setColor(new Color(79, 117, 91));
                g.fillOval(jugadorX, jugadorY, w * 42 / 100, Math.max(28, h / 8));
                g.setColor(new Color(144, 184, 122));
                g.fillOval(jugadorX + 8, jugadorY + 2, w * 40 / 100, Math.max(24, h / 10));
                g.dispose();
            }
        };
        campoBatalla = campo;
        campo.setPreferredSize(new Dimension(820, 390));

        actorRival = new SpriteActor(false);
        actorJugador = new SpriteActor(true);
        // La colocación proporcional mantiene la composición en cualquier tamaño.
        campo.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                int w = campo.getWidth(), h = campo.getHeight();
                actorRival.setBounds(w * 56 / 100, h * 6 / 100,
                        Math.max(150, w * 32 / 100), Math.max(130, h * 47 / 100));
                actorJugador.setBounds(w * 9 / 100, h * 27 / 100,
                        Math.max(160, w * 36 / 100), Math.max(150, h * 56 / 100));
                efectosCombate.setBounds(0, 0, w, h);
            }
        });
        campo.add(actorRival);
        campo.add(actorJugador);
        efectosCombate = new EfectosCombate();
        campo.add(efectosCombate, 0); // capa delante de los Pokémon

        JPanel panelDatos = new JPanel(new GridLayout(1, 2, 14, 0));
        panelDatos.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 0, 0, 0, new Color(255, 205, 66)),
                new EmptyBorder(12, 18, 14, 18)));
        panelDatos.setBackground(new Color(24, 55, 102));
        datosJugador = crearEtiquetaDatos();
        datosRival = crearEtiquetaDatos();
        panelDatos.add(datosJugador);
        panelDatos.add(datosRival);

        panelInteraccion = new JPanel(new BorderLayout(8, 8));
        panelInteraccion.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(210, 220, 231)),
                new EmptyBorder(14, 18, 16, 18)));
        panelInteraccion.setBackground(new Color(239, 245, 250));
        textoCombate = new JLabel("¡Un combate Pokémon!", SwingConstants.LEFT);
        textoCombate.setFont(textoCombate.getFont().deriveFont(Font.BOLD, 15f));
        panelInteraccion.add(textoCombate, BorderLayout.CENTER);

        JPanel zonaInferior = new JPanel(new BorderLayout());
        zonaInferior.add(panelDatos, BorderLayout.NORTH);
        zonaInferior.add(panelInteraccion, BorderLayout.CENTER);
        vista.add(campo, BorderLayout.CENTER);
        vista.add(zonaInferior, BorderLayout.SOUTH);
        ventanaCombate=Pantallas.mostrar("Pokémon — Combate",vista,null,Pantallas.Efecto.COMBATE);
    }

    private static JLabel crearEtiquetaDatos() {
        JLabel label = new JLabel("Cargando Pokémon…", SwingConstants.CENTER);
        label.setForeground(Color.WHITE);
        label.setFont(new Font("SansSerif", Font.BOLD, 14));
        label.setBorder(new EmptyBorder(4, 8, 4, 8));
        return label;
    }

    private static void actualizarLado(PokemonLuchador p, SpriteActor actor, JLabel datos, boolean jugador) {
        int porcentaje = p.getVidaMax() <= 0 ? 0 : Math.max(0, Math.min(100, p.getVidaActual() * 100 / p.getVidaMax()));
        String estado = p.getEstado() == null ? "NORMAL" : p.getEstado().toString();
        String colorPS = porcentaje > 50 ? "#77dc91" : porcentaje > 20 ? "#f2d169" : "#f0786d";
        String barraPS = "<div style='background:#324563;width:180px;padding:2px;'>"
                + "<span style='color:" + colorPS + "'>●</span> "
                + "PS " + p.getVidaActual() + "/" + p.getVidaMax() + " (" + porcentaje + "%)</div>";
        datos.setText("<html><div style='text-align:left'><b>" + escapar(p.getNombre())
                + (p.esShiny() ? " ✨ SHINY" : "") + (p.estaEnGigamax() ? " · GIGAMAX" : "")
                + " · Nv. " + p.getNivel() + "</b><br>" + barraPS
                + "<br><span style='color:#9bd38b'>ATQ " + p.getAtaque()
                + " · DEF " + p.getDefensa() + " · At. Esp. " + p.getAtaqueEspecial()
                + " · Def. Esp. " + p.getDefensaEspecial() + " · Vel. " + p.getVelocidad()
                + "</span><br>Estado: " + escapar(estado)
                + (p.estaVivo() ? "" : "<br><b>DEBILITADO</b>") + "</div></html>");
        actor.mostrarPokemon(p);
    }


    public static boolean interfazDisponible() {
        return !GraphicsEnvironment.isHeadless();
    }

    /** Actualiza los dos paneles de estado tras cada acción o cambio de Pokémon. */
    public static void refrescarCombate(PokemonLuchador jugador, PokemonLuchador rival) {
        if (GraphicsEnvironment.isHeadless() || jugador == null || rival == null) return;
        ejecutarEnEDT(() -> {
            if (ventanaCombate == null || !ventanaCombate.isDisplayable()) crearVentanaCombate();
            actualizarLado(jugador, actorJugador, datosJugador, true);
            actualizarLado(rival, actorRival, datosRival, false);
        });
    }

    /** Menú de acciones integrado en la parte inferior de la pantalla de combate. */
    public static int elegirAccion(PokemonLuchador jugador, PokemonLuchador rival, String... acciones) {
        if (GraphicsEnvironment.isHeadless()) return 1;
        refrescarCombate(jugador, rival);
        return mostrarOpciones("¿Qué debería hacer " + jugador.getNombre() + "?", acciones, null);
    }

    /** Selector visual de equipo; impide elegir Pokémon debilitados o el activo. */
    public static int elegirPokemon(List<PokemonLuchador> equipo, PokemonLuchador activo,
                                    boolean permitirCancelar) {
        if (GraphicsEnvironment.isHeadless()) return -1;
        List<String> opciones = new ArrayList<>();
        boolean[] habilitadas = new boolean[equipo.size() + (permitirCancelar ? 1 : 0)];
        for (int i = 0; i < equipo.size(); i++) {
            PokemonLuchador p = equipo.get(i);
            opciones.add(p.getNombre() + " · Nv. " + p.getNivel()
                    + " · PS " + p.getVidaActual() + "/" + p.getVidaMax());
            habilitadas[i] = p.estaVivo() && p != activo;
        }
        if (permitirCancelar) {
            opciones.add("Volver");
            habilitadas[habilitadas.length - 1] = true;
        }
        return mostrarOpciones("Elige un Pokémon", opciones.toArray(new String[0]), habilitadas);
    }

    /** Menú de movimientos al estilo Pokémon, mostrando PP actuales y máximos. */
    public static int elegirMovimiento(PokemonLuchador jugador, PokemonLuchador rival,
                                       List<Movimiento> movimientos, boolean puedeMega, boolean puedeGigamax) {
        if (GraphicsEnvironment.isHeadless()) return -2;
        refrescarCombate(jugador, rival);
        List<String> opciones = new ArrayList<>();
        List<Boolean> habilitadas = new ArrayList<>();
        for (Movimiento m : movimientos) {
            int pp = jugador.ppRestantes(m);
            String texto = m.getNombre() + "   PP " + (m.getPp() <= 0 ? "∞" : pp + "/" + m.getPp());
            opciones.add(texto);
            habilitadas.add(jugador.tienePp(m));
        }
        if (puedeMega) { opciones.add("Mega-evolución"); habilitadas.add(true); }
        if (puedeGigamax) { opciones.add("Gigamax"); habilitadas.add(true); }
        opciones.add("Volver");
        habilitadas.add(true);
        boolean[] enabled = new boolean[habilitadas.size()];
        for (int i = 0; i < enabled.length; i++) enabled[i] = habilitadas.get(i);
        return mostrarOpciones("Elige un movimiento", opciones.toArray(new String[0]), enabled);
    }

    /** Mensaje de combate que avanza únicamente cuando el jugador pulsa Continuar. */
    public static void mostrarMensaje(String mensaje, PokemonLuchador jugador, PokemonLuchador rival) {
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println(mensaje);
            return;
        }
        refrescarCombate(jugador, rival);
        mostrarOpciones(mensaje, new String[]{"Continuar"}, null);
    }

    private static int mostrarOpciones(String mensaje, String[] opciones, boolean[] habilitadas) {
        final int[] seleccion = {-1};
        final CountDownLatch latch = new CountDownLatch(1);
        ejecutarEnEDT(() -> {
            if (panelInteraccion == null) crearVentanaCombate();
            panelInteraccion.removeAll();
            JLabel texto = new JLabel("<html>" + escapar(mensaje) + "</html>");
            texto.setFont(new Font("SansSerif", Font.BOLD, 16));
            texto.setForeground(new Color(32, 49, 70));
            texto.setBorder(new EmptyBorder(0, 2, 8, 2));
            panelInteraccion.add(texto, BorderLayout.NORTH);
            JPanel botones = new JPanel(new GridLayout(0, Math.min(2, Math.max(1, opciones.length)), 10, 8));
            botones.setOpaque(false);
            JButton primerBoton = null;
            int indiceVolver = -1;
            for (int i = 0; i < opciones.length; i++) {
                final int indice = i;
                JButton boton = new JButton(opciones[i]);
                boton.setFont(new Font("SansSerif", Font.BOLD, 14));
                boton.setForeground(new Color(35, 58, 83));
                boton.setBackground(Color.WHITE);
                boton.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(183, 203, 222), 1, true),
                        new EmptyBorder(10, 12, 10, 12)));
                boton.setFocusPainted(false);
                boton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                boton.setEnabled(habilitadas == null || (i < habilitadas.length && habilitadas[i]));
                if (boton.isEnabled() && primerBoton == null) primerBoton = boton;
                if ("Volver".equalsIgnoreCase(opciones[i]) || "Cancelar".equalsIgnoreCase(opciones[i]))
                    indiceVolver = i;
                boton.addActionListener(e -> {
                    seleccion[0] = indice;
                    latch.countDown();
                });
                botones.add(boton);
            }
            panelInteraccion.add(botones, BorderLayout.CENTER);
            panelInteraccion.revalidate();
            panelInteraccion.repaint();
            final int cancelar = indiceVolver;
            JRootPane raiz = ventanaCombate.getRootPane();
            KeyStroke escape = KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0);
            if (cancelar >= 0) {
                raiz.registerKeyboardAction(e -> {
                    seleccion[0] = cancelar;
                    latch.countDown();
                }, escape, JComponent.WHEN_IN_FOCUSED_WINDOW);
            } else {
                raiz.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).remove(escape);
            }
            if (primerBoton != null) {
                ventanaCombate.getRootPane().setDefaultButton(primerBoton);
                JButton foco = primerBoton;
                SwingUtilities.invokeLater(foco::requestFocusInWindow);
            }
        });
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return -1;
        }
        return seleccion[0];
    }

    private static void ejecutarEnEDT(Runnable tarea) {
        if (SwingUtilities.isEventDispatchThread()) tarea.run();
        else {
            try { SwingUtilities.invokeAndWait(tarea); }
            catch (Exception e) { throw new IllegalStateException("No se pudo actualizar la interfaz de combate", e); }
        }
    }

    public static void mostrarColeccion(String titulo, List<PokemonLuchador> pokemon) {
        coleccion(titulo,pokemon,null);
    }

    public static void mostrarPC(List<PokemonLuchador> pokemon) {
        coleccion("PC · Almacenamiento",pokemon,null);
    }

    static void gestionarPC(List<PokemonLuchador> equipo,List<PokemonLuchador> pc) {
        coleccion("PC · Almacenamiento",equipo,pc);
    }

    static boolean transferir(List<PokemonLuchador> equipo,List<PokemonLuchador> pc,
                              PokemonLuchador p,boolean retirar) {
        if (retirar ? equipo.size()>=6 : equipo.size()<=1) return false;
        if (!(retirar ? pc : equipo).remove(p)) return false;
        (retirar ? equipo : pc).add(p);
        return true;
    }

    private static void coleccion(String titulo,List<PokemonLuchador> lista,List<PokemonLuchador> pc) {
        if (GraphicsEnvironment.isHeadless()) return;
        List<PokemonLuchador> equipo=lista==null ? List.of() : lista;
        ejecutarEnEDT(()->{
            Pantallas.Temporal vista=new Pantallas.Temporal(titulo);
            JPanel barra=new JPanel(new BorderLayout(12,0));
            barra.setBackground(new Color(0x173459));
            barra.setBorder(new EmptyBorder(12,16,12,16));
            JLabel encabezado=new JLabel(titulo);
            encabezado.setForeground(Color.WHITE);
            encabezado.setFont(new Font("SansSerif",Font.BOLD,19));
            barra.add(encabezado,BorderLayout.WEST);
            JButton volver=new JButton("Volver (Esc)");
            volver.addActionListener(e->vista.dispose());
            barra.add(volver,BorderLayout.EAST);
            vista.add(barra,BorderLayout.NORTH);
            JLabel ayuda=new JLabel(" ");
            ayuda.setBorder(new EmptyBorder(10,16,10,16));
            vista.add(ayuda,BorderLayout.SOUTH);
            JPanel rejilla=new JPanel();
            rejilla.setBorder(new EmptyBorder(12,12,12,12));
            rejilla.setBackground(new Color(0xe4eff7));
            JScrollPane scroll=new JScrollPane(rejilla);
            scroll.getVerticalScrollBar().setUnitIncrement(32);
            vista.add(scroll,BorderLayout.CENTER);
            JToggleButton grupo=new JToggleButton();
            JToggleButton cajas=new JToggleButton();
            if(pc!=null) {
                ButtonGroup pestañas=new ButtonGroup();
                pestañas.add(grupo);
                pestañas.add(cajas);
                cajas.setSelected(!pc.isEmpty());
                grupo.setSelected(pc.isEmpty());
                JPanel tabs=new JPanel(new GridLayout(1,2,6,0));
                tabs.setOpaque(false);
                tabs.add(grupo);
                tabs.add(cajas);
                barra.add(tabs,BorderLayout.CENTER);
            }
            class Contenido {
                void actualizar(){
                    boolean retirar=pc!=null && cajas.isSelected();
                    List<PokemonLuchador> listaActual=retirar ? pc : equipo;
                    if(pc!=null) {
                        grupo.setText("Equipo  "+equipo.size()+"/6");
                        cajas.setText("PC  "+pc.size());
                    }
                    rejilla.removeAll();
                    boolean vacio=listaActual.isEmpty();
                    if(vacio) {
                        rejilla.setLayout(new BorderLayout());
                        rejilla.add(new JLabel(retirar ? "El PC está vacío." : "No hay Pokémon.",SwingConstants.CENTER));
                    } else {
                        rejilla.setLayout(new GridLayout(0,3,10,10));
                        for(PokemonLuchador p:listaActual) {
                            JPanel ficha=new JPanel(new BorderLayout());
                            ficha.add(tarjeta(p));
                            if(pc!=null){
                                JButton mover=new JButton(retirar ? "Retirar" : "Depositar");
                                mover.setEnabled(retirar ? equipo.size()<6 : equipo.size()>1);
                                mover.addActionListener(e->{
                                    if(!retirar && !UIJuego.confirmar("Depósito","¿Enviar a "+p.getNombre()+" al PC?"))return;
                                    if(transferir(equipo,pc,p,retirar)){
                                        actualizar();
                                        ayuda.setText(p.getNombre()+(retirar ? " se ha unido al equipo." : " se ha guardado en el PC."));
                                    }
                                });
                                ficha.add(mover,BorderLayout.SOUTH);
                            }
                            rejilla.add(ficha);
                        }
                    }
                    ayuda.setText(pc==null ? "Esc para volver" :
                            retirar && equipo.size()>=6 ? "Equipo completo. Deposita un Pokémon para hacer sitio." :
                            !retirar && equipo.size()<=1 ? "Debes conservar al menos un Pokémon en el equipo." :
                            "Selecciona Equipo o PC para mover Pokémon.");
                    rejilla.revalidate();
                    rejilla.repaint();
                }
            }
            Contenido contenido=new Contenido();
            grupo.addActionListener(e->contenido.actualizar());
            cajas.addActionListener(e->contenido.actualizar());
            contenido.actualizar();
            vista.abrir(Pantallas.Efecto.TERMINAL,volver);
        });
    }

    private static JPanel tarjeta(PokemonLuchador p) {
        JPanel card = new JPanel(new BorderLayout(6, 6));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(190, 202, 214)),
                new EmptyBorder(9, 9, 9, 9)));

        JLabel encabezado = new JLabel(escapar(p.getNombre()) + (p.esShiny() ? " ✨ SHINY" : "") + "   ·   Nv. " + p.getNivel(), SwingConstants.CENTER);
        encabezado.setFont(encabezado.getFont().deriveFont(Font.BOLD, 15f));
        card.add(encabezado, BorderLayout.NORTH);

        JLabel img = new JLabel("Cargando sprite…", SwingConstants.CENTER);
        img.setPreferredSize(new Dimension(170, 112));
        card.add(img, BorderLayout.CENTER);

        JPanel detalle = new JPanel();
        detalle.setOpaque(false);
        detalle.setLayout(new BoxLayout(detalle, BoxLayout.Y_AXIS));

        JLabel ps = new JLabel("PS  " + p.getVidaActual() + " / " + p.getVidaMax());
        ps.setFont(ps.getFont().deriveFont(Font.BOLD, 12f));
        JProgressBar barra = new JProgressBar(0, Math.max(1, p.getVidaMax()));
        barra.setValue(Math.max(0, Math.min(p.getVidaMax(), p.getVidaActual())));
        barra.setStringPainted(true);
        barra.setString(p.getVidaMax() <= 0 ? "0%" : (100 * p.getVidaActual() / p.getVidaMax()) + "%");
        barra.setPreferredSize(new Dimension(180, 14));
        detalle.add(ps);
        detalle.add(barra);
        detalle.add(filaStat("Ataque", p.getAtaque(), "Defensa", p.getDefensa()));
        detalle.add(filaStat("At. especial", p.getAtaqueEspecial(), "Def. especial", p.getDefensaEspecial()));
        detalle.add(filaStat("Velocidad", p.getVelocidad(), "Sexo", String.valueOf(p.getSexo())));
        ObjetoEquipable objeto = p.getObjeto();
        detalle.add(filaStat("Estado", p.estaVivo() ? "Disponible" : "Debilitado",
                "Objeto", objeto == null ? "Ninguno" : objeto.getNombre()));
        JLabel estado = new JLabel(p.estaVivo() ? "● En forma" : "● Debilitado");
        estado.setForeground(p.estaVivo() ? new Color(35, 130, 75) : new Color(180, 55, 55));
        estado.setFont(estado.getFont().deriveFont(Font.BOLD, 11f));
        detalle.add(estado);
        card.add(detalle, BorderLayout.SOUTH);

        cargarRetrato(p, 112, 112, img);
        return card;
    }

    private static JPanel filaStat(String etiquetaA, Object valorA, String etiquetaB, Object valorB) {
        JPanel fila = new JPanel(new GridLayout(1, 2, 5, 0));
        fila.setOpaque(false);
        JLabel a = new JLabel(etiquetaA + ": " + valorA);
        JLabel b = new JLabel(etiquetaB + ": " + valorB);
        a.setFont(a.getFont().deriveFont(11f));
        b.setFont(b.getFont().deriveFont(11f));
        fila.add(a);
        fila.add(b);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        return fila;
    }

    private static void cargarRetrato(PokemonLuchador p, int ancho, int alto, JLabel destino) {
        int dex = numeroDex(p);
        obtenerRecursos(dex).thenAccept(set -> SwingUtilities.invokeLater(() -> {
            BufferedImage imagen = p.esShiny() ? set.locales.get("shiny_front") : null;
            if (imagen==null) imagen=set.retrato;
            if (imagen==null) imagen=set.locales.get("front");
            if (imagen==null) imagen=set.locales.get("back");
            if (imagen==null && !p.esShiny()) imagen=set.reservaFrente;
            if (imagen==null) imagen=recortar(ArteCriaturas.crear(p.getBase(),false,p.esShiny()));
            destino.setText("");
            destino.setIcon(new ImageIcon(escalarManteniendoProporcion(imagen, ancho, alto)));
            destino.setToolTipText(set.creditos);
        }));
    }

    /** Escala retratos sin estirar ni deformar la proporción original. */
    private static Image escalarManteniendoProporcion(BufferedImage imagen, int ancho, int alto) {
        double escala = Math.min((double) ancho / imagen.getWidth(), (double) alto / imagen.getHeight());
        int w = Math.max(1, (int) Math.round(imagen.getWidth() * escala));
        int h = Math.max(1, (int) Math.round(imagen.getHeight() * escala));
        BufferedImage salida = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = salida.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(imagen, 0, 0, w, h, null);
        g.dispose();
        return salida;
    }

    private static CompletableFuture<SpriteSet> obtenerRecursos(int dex) {
        return RECURSOS.computeIfAbsent(dex, id -> CompletableFuture.supplyAsync(() -> cargarRecursos(id), LECTURAS));
    }

    private static SpriteSet cargarRecursos(int dex) {
        SpriteSet set = new SpriteSet();
        cargarSpritesCombateLocales(set, dex);
        String numero = String.format(Locale.ROOT,"%04d",dex);
        for (Path dir : List.of(Path.of("Tiles","Pokemon",numero), CACHE.resolve(numero))) {
            if (!Files.isDirectory(dir)) continue;
            if (set.retrato==null) set.retrato=leerImagen(dir.resolve("Normal.png"));
            if (set.hojas.containsKey("Idle") || !Files.isRegularFile(dir.resolve("AnimData.xml"))) continue;
            try {
                var animaciones=leerAnimaciones(dir.resolve("AnimData.xml"));
                for (String nombre : List.of("Idle","Attack","Hurt","Faint")) {
                    AnimInfo info=animaciones.get(nombre);
                    if (info==null || info.ancho<=0 || info.alto<=0) continue;
                    Path ruta=dir.resolve(nombre+"-Anim.png");
                    if (!Files.isRegularFile(ruta)) continue;
                    BufferedImage hoja=ImageIO.read(ruta.toFile());
                    if (hoja==null || hoja.getWidth()%info.ancho!=0 || hoja.getHeight()%info.alto!=0) continue;
                    info.frente=limites(hoja,info.ancho,info.alto,0);
                    info.espalda=limites(hoja,info.ancho,info.alto,Math.min(4,hoja.getHeight()/info.alto-1));
                    if (info.frente==null) continue;
                    set.animaciones.put(nombre,info);
                    set.hojas.put(nombre,hoja);
                }
                if (Files.isRegularFile(dir.resolve("credits.txt")))
                    set.creditos=Files.readString(dir.resolve("credits.txt"),StandardCharsets.UTF_8).trim();
            } catch (Exception ex) {
                System.err.println("Hoja local inválida en "+dir+": "+ex.getMessage());
            }
        }
        if (set.retrato==null && set.hojas.containsKey("Idle") && !set.locales.containsKey("front")) {
            AnimInfo info=set.animaciones.get("Idle");
            set.retrato=recortar(set.hojas.get("Idle").getSubimage(0,0,info.ancho,info.alto));
        }
        if (set.locales.isEmpty() && set.hojas.isEmpty() && set.retrato==null) {
            set.reservaFrente=recortar(AtlasReserva.vista(dex,false));
            set.reservaEspalda=recortar(AtlasReserva.vista(dex,true));
            set.creditos="Ilustración original de reserva";
        }
        return set;
    }

    static final class AtlasReserva {
        private static final BufferedImage ATLAS=cargar();
        private static BufferedImage cargar() {
            try {
                Path ruta=Path.of("Tiles","Pokemon","Reserva.png");
                if (!Files.isRegularFile(ruta)) return null;
                BufferedImage img=ImageIO.read(ruta.toFile());
                return img!=null && img.getWidth()==25*96 && img.getHeight()==41*48 ? img : null;
            } catch (IOException ex) { return null; }
        }

        static BufferedImage vista(int dex,boolean espalda) {
            if (ATLAS==null || dex<1 || dex>1025) return null;
            int i=dex-1;
            return ATLAS.getSubimage(96*(i%25)+(espalda ? 48 : 0),48*(i/25),48,48);
        }
    }

    private static BufferedImage leerImagen(Path ruta) {
        if (!Files.isRegularFile(ruta)) return null;
        try { return recortar(ImageIO.read(ruta.toFile())); }
        catch (IOException ex) { return null; }
    }

    // Una caja común por fila evita que la respiración cambie el tamaño de cada fotograma.
    static Rectangle limites(BufferedImage hoja,int ancho,int alto,int fila) {
        int izq=ancho, arriba=alto, der=-1, abajo=-1;
        for (int y=0;y<alto;y++) for (int x=0;x<hoja.getWidth();x++) {
            if ((hoja.getRGB(x,fila*alto+y)>>>24)==0) continue;
            int local=x%ancho;
            izq=Math.min(izq,local); der=Math.max(der,local);
            arriba=Math.min(arriba,y); abajo=Math.max(abajo,y);
        }
        return der<0 ? null : new Rectangle(izq,arriba,der-izq+1,abajo-arriba+1);
    }

    private static BufferedImage recortar(BufferedImage imagen) {
        if (imagen==null) return null;
        Rectangle r=limites(imagen,imagen.getWidth(),imagen.getHeight(),0);
        return r==null ? null : imagen.getSubimage(r.x,r.y,r.width,r.height);
    }

    static Rectangle encuadrar(int ancho,int alto,int w,int h,double factor) {
        int maxW=Math.max(1,ancho-12), maxH=Math.max(1,alto-22);
        double escala=Math.min((double)maxW/w,(double)maxH/h)*Math.min(1.0,0.78*factor);
        int destinoW=Math.max(1,(int)Math.round(w*escala));
        int destinoH=Math.max(1,(int)Math.round(h*escala));
        return new Rectangle((ancho-destinoW)/2,alto-10-destinoH,destinoW,destinoH);
    }

    /**
     * Sprites de batalla aportados por el proyecto: frontal y espalda independientes.
     * No se distribuyen sprites comerciales; estos archivos son opcionales.
     *
     * Ejemplos: Tiles/Pokemon/0001_front.png, 0001_back.png,
     * 0001_shiny_front.png y 0001_shiny_back.png.
     */
    private static void cargarSpritesCombateLocales(SpriteSet set, int dex) {
        String prefijo = String.format(Locale.ROOT, "%04d", dex);
        for (String nombre : List.of("front", "back", "shiny_front", "shiny_back")) {
            Path ruta = Path.of("Tiles", "Pokemon", prefijo + "_" + nombre + ".png");
            BufferedImage imagen=leerImagen(ruta);
            if (imagen!=null) set.locales.put(nombre,imagen);
        }
    }

    private static Map<String, AnimInfo> leerAnimaciones(Path xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        Document doc = factory.newDocumentBuilder().parse(xml.toFile());
        Map<String, AnimInfo> resultado = new HashMap<>();
        NodeList nodos = doc.getElementsByTagName("Anim");
        for (int i = 0; i < nodos.getLength(); i++) {
            Element e = (Element) nodos.item(i);
            String nombre = texto(e, "Name");
            if (nombre == null) continue;
            AnimInfo info = new AnimInfo();
            info.ancho = entero(e, "FrameWidth", 32);
            info.alto = entero(e, "FrameHeight", 40);
            NodeList duraciones = e.getElementsByTagName("Duration");
            for (int j = 0; j < duraciones.getLength(); j++) {
                try { info.duraciones.add(Integer.parseInt(duraciones.item(j).getTextContent().trim())); }
                catch (NumberFormatException ignorado) { info.duraciones.add(4); }
            }
            resultado.put(nombre, info);
        }
        return resultado;
    }

    private static String texto(Element e, String tag) {
        NodeList n = e.getElementsByTagName(tag);
        return n.getLength() == 0 ? null : n.item(0).getTextContent().trim();
    }

    private static int entero(Element e, String tag, int defecto) {
        try { return Integer.parseInt(texto(e, tag)); } catch (Exception ex) { return defecto; }
    }

    private static int numeroDex(PokemonLuchador pokemon) {
        List<PokemonBase> lista = Pokedex.getTodos();
        String base = pokemon.getBase().getEspecieBaseMega();
        String nombre = base==null ? pokemon.getNombre() : base;
        for (int i = 0; i < lista.size(); i++)
            if (lista.get(i).getNombre().equalsIgnoreCase(nombre)) return i + 1;
        return -1;
    }

    private static String escapar(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    /** Escala visual relativa por especie; no modifica estadísticas. */
    private static double escalaEspecie(PokemonLuchador p) {
        if (p == null) return 1.0;
        String n = p.getNombre().toLowerCase(Locale.ROOT);
        String evolucion=p.getBase().getEvolucion();
        double factor = 1.0;
        if (evolucion!=null && !evolucion.isBlank()) {
            factor = 0.76;
            for (PokemonBase base : Pokedex.getTodos()) {
                if (p.getNombre().equalsIgnoreCase(base.getEvolucion())) { factor=0.90; break; }
            }
        }
        if (p.getBase().getEspecieBaseMega()!=null) factor=1.18;
        if (n.contains("eternatus")) factor = 1.72;
        else if (n.contains("rayquaza") || n.contains("wailord") || n.contains("groudon") || n.contains("kyogre") || n.contains("zygarde") || n.contains("giratina") || n.contains("lugia") || n.contains("ho-oh") || n.contains("reshiram") || n.contains("zekrom") || n.contains("necrozma")) factor = 1.48;
        else if (n.contains("snorlax") || n.contains("gyarados") || n.contains("dragonite") || n.contains("steelix") || n.contains("onix") || n.contains("torterra") || n.contains("rhyperior") || n.contains("mamoswine")) factor = 1.28;
        else if (n.contains("caterpie") || n.contains("weedle") || n.contains("joltik") || n.contains("cutiefly") || n.contains("cosmoem") || n.contains("flabebe") || n.contains("comfey")) factor = 0.58;
        else if (n.contains("pichu") || n.contains("azurill") || n.contains("togepi") || n.contains("diglett") || n.contains("natu") || n.contains("snom")) factor = 0.72;

        return Math.max(0.5, Math.min(1.8, factor));
    }
    private static final class AnimInfo {
        int ancho, alto;
        Rectangle frente, espalda;
        final List<Integer> duraciones = new ArrayList<>();
    }

    private static final class SpriteSet {
        final Map<String, BufferedImage> hojas = new HashMap<>();
        final Map<String, BufferedImage> locales = new HashMap<>();
        final Map<String, AnimInfo> animaciones = new HashMap<>();
        BufferedImage retrato, reservaFrente, reservaEspalda;
        String creditos = "";

    }

    /** Efectos de ataque dibujados en la capa superior del campo. */
    private static final class EfectosCombate extends JComponent {
        private javax.swing.Timer timer;
        private String tipo = "normal";
        private boolean jugador;
        private long inicio;
        private double avance;

        EfectosCombate() { setOpaque(false); setFocusable(false); }

        void detener() { if (timer != null) timer.stop(); }

        void reproducir(String tipo, boolean jugador) {
            detener();
            this.tipo = tipo == null ? "normal" : tipo.toLowerCase(Locale.ROOT);
            this.jugador = jugador;
            inicio = System.nanoTime();
            avance = 0;
            timer = new javax.swing.Timer(16, e -> {
                avance = Math.min(1.0, (System.nanoTime() - inicio) / 560_000_000.0);
                repaint();
                if (avance >= 1.0) detener();
            });
            timer.start();
        }

        private Color color() {
            String t = tipo;
            if (t.contains("fire") || t.contains("fuego")) return new Color(247, 108, 57);
            if (t.contains("water") || t.contains("agua")) return new Color(65, 164, 233);
            if (t.contains("electric") || t.contains("eléctr") || t.contains("electr")) return new Color(251, 216, 69);
            if (t.contains("grass") || t.contains("planta")) return new Color(109, 190, 87);
            if (t.contains("psychic") || t.contains("psíqu") || t.contains("psiqu")) return new Color(226, 97, 168);
            if (t.contains("ghost") || t.contains("fantasma")) return new Color(157, 110, 206);
            if (t.contains("ice") || t.contains("hielo")) return new Color(135, 217, 237);
            if (t.contains("poison") || t.contains("veneno")) return new Color(170, 98, 184);
            if (t.contains("rock") || t.contains("roca") || t.contains("ground") || t.contains("tierra"))
                return new Color(185, 144, 91);
            if (t.contains("dark") || t.contains("siniestro")) return new Color(80, 80, 123);
            if (t.contains("dragon") || t.contains("dragón")) return new Color(98, 130, 217);
            if (t.contains("steel") || t.contains("acero")) return new Color(175, 187, 201);
            return new Color(243, 236, 197);
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (timer == null || !timer.isRunning()) return;
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_OFF);
            Color base = color();
            int ancho = getWidth(), alto = getHeight();
            double t = avance;
            int origenX = jugador ? ancho * 28 / 100 : ancho * 72 / 100;
            int destinoX = jugador ? ancho * 72 / 100 : ancho * 28 / 100;
            int origenY = jugador ? alto * 58 / 100 : alto * 28 / 100;
            int destinoY = jugador ? alto * 28 / 100 : alto * 58 / 100;
            boolean rayo=tipo.contains("electr") || tipo.contains("eléctr");
            boolean agua=tipo.contains("agua") || tipo.contains("water");
            boolean fuego=tipo.contains("fire") || tipo.contains("fuego");
            pintarGolpe(g,base,origenX,origenY,destinoX,destinoY,t,
                    Math.max(2,Math.min(ancho/225,alto/100)),rayo,agua,fuego);
            g.dispose();
        }
    }

    /** Preparación, recorrido e impacto. El cálculo depende del tiempo, no del número de repintados. */
    static void pintarGolpe(Graphics2D g,Color base,int ox,int oy,int dx,int dy,double t,
                             int u,boolean rayo,boolean agua,boolean fuego) {
        if (t<=0 || t>=1) return;
        double viaje=Math.min(1,Math.max(0,(t-.15)/.55));
        double impacto=Math.max(0,(t-.70)/.30);
        g.setComposite(AlphaComposite.SrcOver.derive((float)(Math.min(1,t*8)*(1-impacto))));
        if (rayo) {
            for(int capa=0;capa<2;capa++){
                g.setStroke(new BasicStroke((capa==0 ? 4 : 1)*u,BasicStroke.CAP_SQUARE,BasicStroke.JOIN_BEVEL));
                g.setColor(capa==0 ? base : Color.WHITE);
                int x=ox,y=oy;
                for(int i=1;i<=12;i++){
                    double p=Math.min(i/12.0,viaje);
                    int nx=ox+(int)((dx-ox)*p);
                    int ny=oy+(int)((dy-oy)*p);
                    if(p<viaje) ny+=(i%2==0?1:-1)*u*(3+(i+(int)(t*15))%5);
                    g.drawLine(x,y,nx,ny);
                    x=nx; y=ny;
                    if(p==viaje)break;
                }
            }
        } else {
            for(int i=10;i>=0;i--){
                double p=Math.max(0,viaje-i*.032);
                int x=ox+(int)((dx-ox)*p);
                int y=oy+(int)((dy-oy)*p-Math.sin(p*Math.PI)*u*(agua?22:8));
                y+=(int)(i*u*.38*Math.sin(i*2+t*19));
                int radio=Math.max(1,(int)(u*(1-i*.075)*(fuego ? 5 : 3.5)));
                g.setColor(base.darker());
                g.fillOval(x-radio-u,y-radio-u,2*(radio+u),2*(radio+u));
                g.setColor(base);
                g.fillOval(x-radio,y-radio,2*radio,2*radio);
                g.setColor(fuego ? ORO_FUEGO : Color.WHITE);
                g.fillRect(x-radio/2,y-radio/2,radio,radio);
            }
        }
        if(impacto>0) {
            Graphics2D destello=(Graphics2D)g.create();
            destello.translate(dx,dy);
            for(int i=0;i<12;i++){
                destello.rotate(Math.PI/6);
                int inicio=(int)(impacto*18*u);
                int fin=inicio+(int)((1-impacto)*u*(i%2==0?19:10));
                destello.setColor(i%2==0 ? base : Color.WHITE);
                destello.fillPolygon(new int[]{inicio,fin,inicio},new int[]{-2*u,0,2*u},3);
            }
            destello.dispose();
        }
    }
    private static final Color ORO_FUEGO=new Color(0xffdf74);

    /** SpriteCollab con acciones, movimiento y efectos pixel-art superpuestos. */
    private static final class SpriteActor extends JPanel {
        private final boolean jugador;
        private PokemonLuchador pokemon;
        private SpriteSet recursos;
        private String animacion = "Idle";
        private int frame;
        private int tickFallback;
        private javax.swing.Timer timer;
        private javax.swing.Timer refresco;
        private boolean finalizado;
        private long inicioAccion;
        private long inicioEntrada;

        SpriteActor(boolean jugador) {
            this.jugador = jugador;
            setOpaque(false);
            // El reloj de presentación no cambia estadísticas ni los tiempos de combate.
            refresco = new javax.swing.Timer(16, e -> {
                boolean reposo="Idle".equals(animacion) && progreso(inicioEntrada,315)>=1;
                ((javax.swing.Timer)e.getSource()).setDelay(reposo ? 33 : 16);
                if (pokemon != null && isDisplayable()) repaint();
            });
            refresco.start();
        }

        boolean representa(PokemonLuchador p) { return pokemon == p; }

        void detener() {
            if (timer != null) timer.stop();
            if (refresco != null) refresco.stop();
        }

        private BufferedImage reserva;
        private double escalaNormal;
        private PokemonBase especie;

        void mostrarPokemon(PokemonLuchador p) {
            if (pokemon == p && especie == p.getBase()) {
                if (!p.estaVivo() && !animacion.equals("Faint")) reproducir("Faint");
                else if (p.estaVivo() && animacion.equals("Faint")) reproducir("Idle");
                repaint();
                return;
            }
            if (timer != null) timer.stop();
            pokemon = p;
            recursos = null;
            especie = p.getBase();
            escalaNormal = escalaEspecie(p);
            reserva = recortar(ArteCriaturas.crear(p.getBase(),jugador,p.esShiny()));
            animacion = p.estaVivo() ? "Idle" : "Faint";
            frame = 0;
            inicioEntrada = System.nanoTime() + Pantallas.esperaEntrada(jugador);
            repaint();
            int dex = numeroDex(p);
            PokemonBase solicitada=especie;
            obtenerRecursos(dex).thenAccept(set -> SwingUtilities.invokeLater(() -> {
                if (pokemon == p && especie==solicitada && isDisplayable()) {
                    recursos = set;
                    setToolTipText("<html>" + escapar(set.creditos).replace("\\n", "<br>") + "</html>");
                    if (animacion.equals("Idle") || animacion.equals("Faint"))
                        reproducir(p.estaVivo() ? "Idle" : "Faint");
                }
            }));

        }

        void reproducir(String nombre) {
            if (pokemon == null) return;
            if (timer != null) timer.stop();
            animacion = nombre;
            inicioAccion = System.nanoTime();
            frame = 0;
            tickFallback = 0;
            finalizado = false;
            avanzar();
        }

        private void avanzar() {
            if (timer != null) timer.stop();
            AnimInfo info = recursos == null ? null : recursos.animaciones.get(animacion);
            BufferedImage hoja = recursos == null ? null : recursos.hojas.get(animacion);
            if (info == null || hoja == null || info.duraciones.isEmpty()) {
                // Sin hoja específica: animar la pose Idle o el retrato con los mismos efectos.
                timer = new javax.swing.Timer("Idle".equals(animacion) ? 145 : 75, e -> {
                    tickFallback++;
                    if (!animacion.equals("Idle") && tickFallback >=
                            ("Faint".equals(animacion) ? 10 : 7)) {
                        if ("Faint".equals(animacion)) {
                            finalizado = true;
                            timer.stop();
                        } else {
                            reproducir("Idle");
                        }
                    }
                    repaint();
                });
                timer.start();
                repaint();
                return;
            }
            int total = Math.max(1, Math.min(info.duraciones.size(),
                    hoja.getWidth() / Math.max(1, info.ancho)));
            if (frame >= total) {
                if ("Idle".equals(animacion)) {
                    frame = 0;
                } else if ("Faint".equals(animacion)) {
                    frame = total - 1;
                    finalizado = true;
                    repaint();
                    return;
                } else {
                    reproducir("Idle");
                    return;
                }
            }
            repaint();
            int duracion = Math.max(1, info.duraciones.get(Math.min(frame, info.duraciones.size() - 1)));
            timer = new javax.swing.Timer(Math.max(35, duracion * 1000 / 60), e -> {
                frame++;
                avanzar();
            });
            timer.setRepeats(false);
            timer.start();
        }

        private static double progreso(long inicio, long duracionMs) {
            if (inicio == 0) return 1;
            return Math.max(0.0, Math.min(1.0,
                    (System.nanoTime() - inicio) / (duracionMs * 1_000_000.0)));
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (pokemon == null) return;
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_OFF);

            BufferedImage hoja = recursos == null ? null : recursos.hojas.get(animacion);
            AnimInfo info = recursos == null ? null : recursos.animaciones.get(animacion);
            if ((hoja == null || info == null) && recursos != null) {
                hoja = recursos.hojas.get("Idle");
                info = recursos.animaciones.get("Idle");
            }

            // Las plataformas no se desplazan: se anima solo al Pokémon encima de ellas.
            int shadowW = Math.max(24, getWidth() / 3);
            g.setColor(new Color(45, 60, 55, 78));
            g.fillOval((getWidth() - shadowW) / 2, getHeight() - 20, shadowW, 12);

            double entrada = animacion.equals("Idle") ? progreso(inicioEntrada, 315) : 1;
            int dx = 0, dy = 0;
            float opacidad = 1f;
            if (entrada < 1) {
                double resto=Math.pow(1-entrada,3);
                dx += (int)Math.round((jugador ? -1 : 1)*getWidth()*.30*resto);
                dy -= (int)Math.round(Math.sin(entrada*Math.PI)*getHeight()*.045);
                opacidad=(float)Math.min(1,entrada*2.8);
            }
            double fase;
            switch (animacion) {
                case "Attack" -> {
                    fase = progreso(inicioAccion, 560);
                    double empuje = fase<.18 ? -.28*Math.sin(fase/.18*Math.PI)
                            : Math.pow(Math.sin((fase-.18)/.82*Math.PI),2);
                    dx += (int)Math.round((jugador ? 1 : -1)*getWidth()*.13*empuje);
                    dy -= (int)Math.round(getHeight()*.045*empuje);
                }
                case "Hurt" -> {
                    fase = progreso(inicioAccion, 380);
                    if (fase < 1) {
                        dx += (int)((jugador ? -1 : 1)*Math.sin(fase*Math.PI*4)*16*(1-fase));
                        opacidad *= (float)(1-.38*Math.sin(fase*Math.PI));
                    }
                }
                case "Faint" -> {
                    fase = progreso(inicioAccion, 710);
                    dy += (int) Math.round(32 * fase);
                    opacidad *= (float) (1.0 - 0.72 * fase);
                }
                default -> {
                    // Respiración muy ligera en reposo, incluso sin spritesheet.
                    if (!finalizado) dy -= (int) Math.round(
                            Math.sin(System.nanoTime() / 310_000_000.0) * 1.3);
                }
            }

            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                    Math.max(0f, Math.min(1f, opacidad))));
            BufferedImage spriteBatalla = null;
            if (recursos != null) {
                String cara = jugador ? "back" : "front";
                if (pokemon.esShiny()) spriteBatalla = recursos.locales.get("shiny_" + cara);
                if (spriteBatalla == null) spriteBatalla = recursos.locales.get(cara);
            }

            BufferedImage imagen=spriteBatalla;
            Rectangle fuente=null;
            if (imagen==null && hoja!=null && info!=null) {
                int columnas=hoja.getWidth()/info.ancho;
                int columna=recursos.hojas.containsKey(animacion) ? Math.min(frame,columnas-1) : tickFallback%columnas;
                boolean dorso=jugador && info.espalda!=null;
                int fila=dorso ? Math.min(4,hoja.getHeight()/info.alto-1) : 0;
                fuente=new Rectangle(dorso ? info.espalda : info.frente);
                fuente.translate(columna*info.ancho,fila*info.alto);
                imagen=hoja;
            }
            if (imagen==null && recursos!=null) {
                imagen=recursos.locales.get(jugador ? "front" : "back");
                if (imagen==null) imagen=recursos.retrato;
                if (imagen==null && !pokemon.esShiny())
                    imagen=jugador ? recursos.reservaEspalda : recursos.reservaFrente;
            }
            if (imagen==null) imagen=reserva;
            if (fuente==null) fuente=new Rectangle(0,0,imagen.getWidth(),imagen.getHeight());
            Rectangle caja=encuadrar(getWidth(),getHeight(),fuente.width,fuente.height,escalaNormal*(pokemon.estaEnGigamax()?1.22:1.0));
            caja.x+=Math.max(-caja.x,Math.min(dx,getWidth()-caja.x-caja.width));
            caja.y+=Math.max(-caja.y,dy);
            g.drawImage(imagen,caja.x,caja.y,caja.x+caja.width,caja.y+caja.height,
                    fuente.x,fuente.y,fuente.x+fuente.width,fuente.y+fuente.height,null);
            g.dispose();
        }
    }
}
