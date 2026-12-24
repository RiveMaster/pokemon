package Proyecto;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import java.util.concurrent.ExecutionException;

/** Lanzador de escritorio independiente del juego. No inicia servicios al instalar. */
public final class ServidorDedicado {
    private final JFrame ventana = new JFrame("Servidor dedicado");
    private final JComboBox<String> modo = new JComboBox<>(new String[]{"Red local (LAN)", "Salas online (TLS)"});
    private final JTextField nombre = new JTextField();
    private final JSpinner puerto = new JSpinner(new SpinnerNumberModel(47822,1,65535,1));
    private final JSpinner limite = new JSpinner(new SpinnerNumberModel(16,2,16,1));
    private final JPasswordField clave = new JPasswordField();
    private final JButton archivo = new JButton("Elegir certificado .p12");
    private final JButton accion = new JButton("Iniciar servidor");
    private final JTextArea estado = new JTextArea(5,38);
    private final Timer contador = new Timer(1000,e -> actualizar());
    private File certificado;
    private RedLAN lan;
    private ServidorSalas salas;
    private String detalle;
    private boolean ocupado;

    public static void main(String[] args) {
        if (args.length==1 && "--prueba".equals(args[0])) {
            try {
                RedLAN.alojar("Prueba",0,"127.0.0.1",2);
                RedLAN.cerrar();
                javax.net.ssl.SSLContext.getDefault();
            } catch (Exception ex) { System.exit(1); }
            return;
        }
        SwingUtilities.invokeLater(() -> new ServidorDedicado().mostrar());
    }

    private void mostrar() {
        Properties config = new Properties();
        Path ruta = Path.of("Configuracion.ini");
        if (Files.exists(ruta)) {
            try (var lector = Files.newBufferedReader(ruta)) {
                config.load(lector);
                puerto.setValue(Integer.parseInt(config.getProperty("PuertoOnline","47822")));
                limite.setValue(Integer.parseInt(config.getProperty("Jugadores","16")));
                if ((int)puerto.getValue()<1 || (int)puerto.getValue()>65535 ||
                        (int)limite.getValue()<2 || (int)limite.getValue()>16)
                    throw new IllegalArgumentException("Valores fuera de rango");
            } catch (IOException | IllegalArgumentException ex) {
                puerto.setValue(47822);
                limite.setValue(16);
                JOptionPane.showMessageDialog(null,"Revisa Configuracion.ini. Se usarán los valores predeterminados.");
            }
        }
        nombre.setText(config.getProperty("NombreLAN","Casa"));
        JPanel panel = new JPanel(new BorderLayout(10,14));
        panel.setBorder(BorderFactory.createEmptyBorder(18,20,18,20));
        JPanel campos = new JPanel(new GridLayout(0,2,10,8));
        campos.add(new JLabel("Tipo de servidor")); campos.add(modo);
        campos.add(new JLabel("Nombre en LAN")); campos.add(nombre);
        campos.add(new JLabel("Puerto online")); campos.add(puerto);
        campos.add(new JLabel("Jugadores por partida")); campos.add(limite);
        campos.add(new JLabel("Certificado online")); campos.add(archivo);
        campos.add(new JLabel("Contraseña del certificado")); campos.add(clave);
        panel.add(campos,BorderLayout.NORTH);
        estado.setEditable(false);
        estado.setLineWrap(true);
        estado.setWrapStyleWord(true);
        panel.add(new JScrollPane(estado),BorderLayout.CENTER);
        panel.add(accion,BorderLayout.SOUTH);
        modo.addActionListener(e -> controles());
        archivo.addActionListener(e -> {
            JFileChooser elegir = new JFileChooser();
            if (elegir.showOpenDialog(ventana)==JFileChooser.APPROVE_OPTION) {
                certificado = elegir.getSelectedFile();
                archivo.setText(certificado.getName());
            }
        });
        accion.addActionListener(e -> {
            if (lan!=null || salas!=null) detener();
            else iniciar();
        });
        ventana.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        ventana.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                if (ocupado) return;
                detener();
                ventana.dispose();
            }
        });
        controles();
        ventana.setContentPane(panel);
        ventana.pack();
        ventana.setLocationRelativeTo(null);
        ventana.setVisible(true);
    }

    private void controles() {
        boolean libre = !ocupado && lan==null && salas==null;
        boolean online = modo.getSelectedIndex()==1;
        modo.setEnabled(libre);
        nombre.setEnabled(libre && !online);
        limite.setEnabled(libre);
        puerto.setEnabled(libre && online);
        archivo.setEnabled(libre && online);
        clave.setEnabled(libre && online);
        accion.setEnabled(!ocupado);
        accion.setText(libre ? "Iniciar servidor" : ocupado ? "Iniciando…" : "Detener servidor");
        if (libre) estado.setText(online
                ? "Necesitas un dominio accesible y su certificado con clave privada. El servidor no abre el router."
                : "Usa una red privada de confianza. Los jugadores podrán buscar la partida en LAN o entrar por IP. Puerto 47821.");
    }

    private void iniciar() {
        boolean online = modo.getSelectedIndex()==1;
        if (online && certificado==null) { estado.setText("Selecciona el certificado .p12."); return; }
        try { limite.commitEdit(); if (online) puerto.commitEdit(); }
        catch (java.text.ParseException ex) { estado.setText("Comprueba el puerto y el límite de jugadores."); return; }
        int max = (int)limite.getValue(), tcp = (int)puerto.getValue();
        String titulo = nombre.getText().strip();
        char[] password = clave.getPassword();
        clave.setText("");
        ocupado = true;
        controles();
        new SwingWorker<Void,Void>() {
            @Override protected Void doInBackground() throws Exception {
                if (online) {
                    salas = ServidorSalas.abrir(certificado,password,tcp,max);
                    detalle = "Online · TCP "+tcp+"\nCrea una sala desde el juego con tu dominio y puerto.";
                } else {
                    lan = RedLAN.alojar(titulo,RedLAN.PUERTO_PREDETERMINADO,"0.0.0.0",max);
                    detalle = "LAN · "+lan.getNombreLocal()+" · TCP "+lan.puertoLocal();
                    try {
                        detalle += "\nIP locales "+String.join(", ",DescubrimientoLAN.interfacesLocales().keySet());
                        lan.anunciar();
                    } catch (IOException ex) { detalle += "\nBúsqueda no disponible. Conecta por IP."; }
                }
                return null;
            }
            @Override protected void done() {
                ocupado = false;
                try {
                    get();
                    if (online) servir(salas);
                    controles();
                    actualizar();
                    contador.start();
                } catch (InterruptedException | ExecutionException ex) {
                    detener();
                    estado.setText("No se pudo iniciar. "+(ex.getCause()==null ? ex : ex.getCause()).getMessage());
                }
            }
        }.execute();
    }

    private void servir(ServidorSalas servidor) {
        Thread hilo = new Thread(() -> {
            try { servidor.servir(); }
            catch (IOException ex) {
                SwingUtilities.invokeLater(() -> {
                    if (salas==servidor) {
                        detener();
                        estado.setText("Servidor detenido. "+ex.getMessage());
                    }
                });
            }
        },"Salas-TLS");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void actualizar() {
        if (lan!=null) estado.setText(detalle+"\nJugadores conectados "+lan.invitados());
        else if (salas!=null) estado.setText(detalle+"\nSalas activas "+salas.cantidadSalas());
    }

    private void detener() {
        contador.stop();
        if (lan!=null) { RedLAN.cerrar(); lan=null; }
        if (salas!=null) {
            try { salas.close(); } catch (IOException ex) { estado.setText(ex.getMessage()); }
            salas=null;
        }
        controles();
    }
}
