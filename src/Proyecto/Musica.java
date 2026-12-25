package Proyecto;

import javax.sound.sampled.*;
import javax.swing.*;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;

/** Mezcla en un hilo de audio. Los temas conservan su posición entre escenas. */
final class Musica {
    private static final AudioFormat FORMATO = new AudioFormat(24000,16,1,true,false);
    private static final AtomicInteger combates = new AtomicInteger();
    private static volatile int volumen = 35;
    private static volatile boolean silencio;
    private static volatile boolean activa;
    private static Thread hilo;

    private Musica() {}

    static void iniciar() {
        if (hilo!=null) return;
        try {
            volumen=Math.max(0,Math.min(100,Preferences.userNodeForPackage(Musica.class).getInt("musica",35)));
        } catch (SecurityException ignorada) { }
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getKeyCode()!=KeyEvent.VK_F8) return false;
            if (e.getID()==KeyEvent.KEY_RELEASED) silencio=!silencio;
            return true;
        });
        activa=true;
        hilo=new Thread(Musica::reproducir,"Musica");
        hilo.setDaemon(true);
        hilo.start();
    }

    static void cerrar() {
        activa=false;
        if (hilo!=null) hilo.interrupt();
    }

    static JButton boton() {
        JButton boton=new JButton("Música");
        boton.setToolTipText("Volumen de música · F8 silencia o reactiva");
        boton.setFocusable(false);
        boton.addActionListener(e -> {
            JSlider control=new JSlider(0,100,volumen);
            control.setMajorTickSpacing(25);
            control.setPaintLabels(true);
            control.setPaintTicks(true);
            control.addChangeListener(c -> {
                volumen=control.getValue();
                silencio=false;
            });
            JOptionPane.showMessageDialog(boton,control,"Volumen de música · F8 para silenciar",
                    JOptionPane.PLAIN_MESSAGE);
            try { Preferences.userNodeForPackage(Musica.class).putInt("musica",volumen); }
            catch (SecurityException ignorada) { }
        });
        return boton;
    }

    static final class Combate implements AutoCloseable {
        Combate() { combates.incrementAndGet(); }
        @Override public void close() { combates.decrementAndGet(); }
    }

    static short[] cargar(String tema) throws IOException, UnsupportedAudioFileException {
        try (AudioInputStream in=AudioSystem.getAudioInputStream(Path.of("Tiles","Musica",tema+".wav").toFile())) {
            if (!FORMATO.matches(in.getFormat())) throw new IOException("Formato incorrecto en "+tema);
            byte[] pcm=in.readAllBytes();
            if (pcm.length<2) throw new IOException("Pista vacía");
            short[] muestras=new short[pcm.length/2];
            for(int i=0;i<muestras.length;i++)
                muestras[i]=(short)((pcm[i*2]&255) | pcm[i*2+1]<<8);
            return muestras;
        }
    }

    static final class Mezcla {
        private final short[] ruta, duelo;
        private int r, d;
        private double nivel, batalla;

        Mezcla(short[] ruta, short[] duelo) { this.ruta=ruta; this.duelo=duelo; }

        void llenar(byte[] bloque,boolean combate,double objetivo) {
            for(int i=0;i<bloque.length;i+=2) {
                // Fundido de medio segundo entre temas y rampa corta para el volumen.
                batalla=Math.max(0,Math.min(1,batalla+(combate ? 1 : -1)/12000.0));
                nivel+=Math.max(-0.001,Math.min(0.001,objetivo-nivel));
                int muestra=(int)((ruta[r]*(1-batalla)+duelo[d]*batalla)*nivel);
                bloque[i]=(byte)muestra;
                bloque[i+1]=(byte)(muestra>>8);
                if (batalla<1 && ++r==ruta.length) r=0;
                if (batalla>0 && ++d==duelo.length) d=0;
            }
        }
    }

    private static void reproducir() {
        try {
            Mezcla mezcla=new Mezcla(cargar("Ruta"),cargar("Duelo"));
            try (SourceDataLine linea=AudioSystem.getSourceDataLine(FORMATO)) {
                linea.open(FORMATO,4800);
                linea.start();
                byte[] bloque=new byte[960];
                while (activa) {
                    mezcla.llenar(bloque,combates.get()>0,silencio ? 0 : volumen/100.0);
                    linea.write(bloque,0,bloque.length);
                }
            }
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException |
                 IllegalArgumentException | SecurityException ex) {
            System.err.println("Música no disponible. "+ex.getMessage());
        }
    }
}
