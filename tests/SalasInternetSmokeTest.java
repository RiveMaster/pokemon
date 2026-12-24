package Proyecto;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import javax.net.ssl.*;

/** Integración local sin internet. Ejecutar en una JVM independiente con -ea. */
public final class SalasInternetSmokeTest {
    private static void esperar(BooleanSupplier ok) throws Exception {
        long fin = System.nanoTime() + 4_000_000_000L;
        while (!ok.getAsBoolean()) {
            if (System.nanoTime() > fin) throw new AssertionError("Tiempo de espera agotado");
            Thread.sleep(20);
        }
    }

    private static void certificado(Path dir) throws Exception {
        // Solo para esta JVM de prueba. Nunca cambia el almacén de confianza del sistema.
        Path almacen = dir.resolve("prueba.p12");
        int resultado = new ProcessBuilder("keytool", "-genkeypair", "-alias", "prueba",
                "-dname", "CN=localhost", "-ext", "SAN=dns:localhost", "-keyalg", "EC",
                "-validity", "2", "-keystore", almacen.toString(), "-storetype", "PKCS12",
                "-storepass", "localtest").inheritIO().start().waitFor();
        if (resultado != 0) throw new IOException("No se pudo crear el certificado temporal");
        for (String tipo : List.of("keyStore", "trustStore")) {
            System.setProperty("javax.net.ssl." + tipo, almacen.toString());
            System.setProperty("javax.net.ssl." + tipo + "Password", "localtest");
        }
    }

    private static void cortarTransporte(RedLAN red) throws Exception {
        // Corta solo el transporte. No se pulsa Salir ni se cierra la sesión del juego.
        var campo = RedLAN.class.getDeclaredField("socket");
        campo.setAccessible(true);
        ((Socket)campo.get(red)).close();
        esperar(() -> red.estadoRed().startsWith("Reconectando"));
    }

    private static void movimiento() {
        var inicio = new RedLAN.JugadorRemoto("A","Mapa",3,5,null,0);
        var paso = new RedLAN.JugadorRemoto("A","Mapa",4,5,inicio,100_000_000L);
        assert paso.direccion == SpriteJugador2D.DERECHA;
        assert paso.pantallaX(150_000_000L)==3.5 && paso.fotograma(150_000_000L)==1;
        assert paso.pantallaX(200_000_000L)==4 && paso.fotograma(200_000_000L)==0;
        var giro = new RedLAN.JugadorRemoto("A","Mapa",4,4,paso,200_000_000L);
        assert giro.direccion==SpriteJugador2D.ESPALDA && giro.paso==2;
        var cambio = new RedLAN.JugadorRemoto("A","Otro",4,3,giro,210_000_000L);
        assert cambio.pantallaY(210_000_000L)==3 && cambio.paso==0;
    }

    private static void busquedaConPerdidas() throws Exception {
        var local=InetAddress.getByName("127.0.0.1");
        try (var socket=new DatagramSocket(0,local)) {
            socket.setSoTimeout(2500);
            var servidor=new Thread(()->{
                try {
                    var p=new DatagramPacket(new byte[64],64);
                    socket.receive(p); // Se pierde la primera pregunta.
                    socket.receive(p);
                    byte[] respuesta="JUEGO-LAN-1!Casa".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    socket.send(new DatagramPacket(respuesta,respuesta.length,p.getSocketAddress()));
                } catch(IOException e) { throw new UncheckedIOException(e); }
            });
            servidor.start();
            var partidas=DescubrimientoLAN.buscar(socket.getLocalPort(),List.of(local));
            servidor.join();
            assert partidas.equals(Map.of("127.0.0.1","Casa"));
        }
    }

    private static void lan() throws Exception {
        InetAddress local = InetAddress.getByName("127.0.0.1");
        int puerto;
        try (ServerSocket temporal = new ServerSocket(0, 1, local)) { puerto = temporal.getLocalPort(); }
        RedLAN host = RedLAN.alojar("Casa", puerto, "127.0.0.1", 2);
        try {
            host.anunciar();
            assert "Casa".equals(DescubrimientoLAN.buscar(puerto,List.of(local)).get("127.0.0.1"));
            RedLAN amigo = RedLAN.cliente("Amigo", "127.0.0.1", puerto, null);
            try {
                amigo.publicarPosicion("Mapa", 4, 6, Jugador.Genero.MUJER);
                esperar(() -> host.jugadoresEn("Mapa").size() == 1);
                esperar(() -> host.jugadoresEn("Mapa").get(0).genero == Jugador.Genero.MUJER);
                amigo.publicarPosicion("Mapa", 5, 6, Jugador.Genero.HOMBRE);
                esperar(() -> host.jugadoresEn("Mapa").get(0).genero == Jugador.Genero.HOMBRE);
                esperar(() -> amigo.latenciaMs()>=0);
                assert host.invitados()==1;
                cortarTransporte(amigo);
                amigo.publicarPosicion("Ruta", 7, 9, Jugador.Genero.MUJER);
                esperar(() -> host.jugadoresEn("Ruta").stream().anyMatch(j ->
                        j.x==7 && j.y==9 && j.genero==Jugador.Genero.MUJER));
                esperar(() -> amigo.latenciaMs()>=0);
                assert host.jugadoresEn("Mapa").isEmpty();
                host.enviarChat("Hola");
                esperar(() -> amigo.consumirChat().contains("Casa: Hola"));
            } finally { amigo.cerrarInterno(); }
            esperar(() -> host.jugadoresEn("Ruta").isEmpty());
        } finally { RedLAN.cerrar(); }
    }

    private static void salas(int puerto) throws Exception {
        try {
            RedLAN.cliente("Nombre", "127.0.0.1", puerto, "");
            throw new AssertionError("Se aceptó un certificado para otro host");
        } catch (SSLHandshakeException esperado) { }
        RedLAN creador = RedLAN.cliente("A", "localhost", puerto, "");
        RedLAN otra = RedLAN.cliente("A", "localhost", puerto, "");
        String codigo = creador.codigo();
        assert !codigo.equals(otra.codigo());
        assert creador.invitacion().equals("localhost:"+puerto+"#"+codigo);
        creador.publicarPosicion("Pueblo", 10, 5, Jugador.Genero.MUJER);
        RedLAN invitado = RedLAN.cliente("B", "localhost", puerto, codigo);
        try {
            esperar(() -> invitado.jugadoresEn("Pueblo").size() == 1);
            esperar(() -> invitado.jugadoresEn("Pueblo").get(0).genero == Jugador.Genero.MUJER);
            creador.publicarPosicion("Pueblo", 11, 5);
            esperar(() -> invitado.jugadoresEn("Pueblo").get(0).x == 11);
            assert invitado.jugadoresEn("Pueblo").get(0).genero == Jugador.Genero.MUJER;
            try {
                RedLAN.cliente("B", "localhost", puerto, codigo);
                throw new AssertionError("Nombre duplicado");
            } catch (IOException esperado) { assert esperado.getMessage().contains("nombre"); }
            invitado.enviarChat("¡Buenas!");
            esperar(() -> creador.consumirChat().contains("B: ¡Buenas!"));
            invitado.publicarPosicion("Pueblo", 2, 8);
            esperar(() -> creador.jugadoresEn("Pueblo").size() == 1);
            assert otra.jugadoresEn("Pueblo").isEmpty() && otra.consumirChat().isEmpty();
            cortarTransporte(invitado);
            esperar(() -> creador.jugadoresEn("Pueblo").isEmpty());
            esperar(() -> invitado.estaConectada() && invitado.latenciaMs()>=0);
            esperar(() -> creador.jugadoresEn("Pueblo").size()==1);
            assert invitado.codigo().equals(codigo);
            assert invitado.invitacion()==null;
            invitado.enviarChat("Estoy de vuelta");
            esperar(() -> creador.consumirChat().contains("B: Estoy de vuelta"));
            assert otra.consumirChat().isEmpty();
            creador.cerrarInterno();
            esperar(() -> !invitado.estaConectada());
            assert otra.estaConectada();
            try {
                RedLAN.cliente("C", "localhost", puerto, codigo);
                throw new AssertionError("Sala cerrada");
            } catch (IOException esperado) { assert esperado.getMessage().contains("Sala"); }
        } finally {
            creador.cerrarInterno();
            invitado.cerrarInterno();
            otra.cerrarInterno();
        }
    }

    public static void main(String[] args) throws Exception {
        movimiento();
        busquedaConPerdidas();
        lan();
        Path dir = Files.createTempDirectory("salas-");
        try {
            certificado(dir);
            char[] clave = "localtest".toCharArray();
            try (ServidorSalas servidor = ServidorSalas.abrir(dir.resolve("prueba.p12").toFile(), clave, 0, 3)) {
                assert Arrays.equals(clave,new char[clave.length]);
                Thread hilo = new Thread(() -> {
                    try { servidor.servir(); } catch (IOException e) { throw new UncheckedIOException(e); }
                });
                hilo.start();
                salas(servidor.puertoLocal());
            }
        } finally {
            Files.deleteIfExists(dir.resolve("prueba.p12"));
            Files.delete(dir);
        }
        System.out.println("OK: búsqueda LAN, TLS, posiciones, chat, nombres, aislamiento y cierre");
    }
}
