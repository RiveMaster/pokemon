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

    private static void lan() throws Exception {
        InetAddress local = InetAddress.getByName("127.0.0.1");
        int puerto;
        try (ServerSocket temporal = new ServerSocket(0, 1, local)) { puerto = temporal.getLocalPort(); }
        RedLAN host = RedLAN.alojar("Casa", puerto, "127.0.0.1");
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
                host.enviarChat("Hola");
                esperar(() -> amigo.consumirChat().contains("Casa: Hola"));
            } finally { amigo.cerrarInterno(); }
            esperar(() -> host.jugadoresEn("Mapa").isEmpty());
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
        lan();
        Path dir = Files.createTempDirectory("salas-");
        try {
            certificado(dir);
            var socket = (SSLServerSocket)SSLServerSocketFactory.getDefault()
                    .createServerSocket(0, 8, InetAddress.getByName("localhost"));
            try (ServidorSalas servidor = new ServidorSalas(socket)) {
                Thread hilo = new Thread(() -> {
                    try { servidor.servir(); } catch (IOException e) { throw new UncheckedIOException(e); }
                });
                hilo.start();
                salas(socket.getLocalPort());
            }
        } finally {
            Files.deleteIfExists(dir.resolve("prueba.p12"));
            Files.delete(dir);
        }
        System.out.println("OK: búsqueda LAN, TLS, posiciones, chat, nombres, aislamiento y cierre");
    }
}
