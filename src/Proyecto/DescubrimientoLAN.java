package Proyecto;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Búsqueda opcional por difusión IPv4. La dirección viene del datagrama recibido. */
final class DescubrimientoLAN implements AutoCloseable {
    private static final String PREGUNTA = "JUEGO-LAN-1?";
    private static final String PREFIJO = "JUEGO-LAN-1!";
    private final DatagramSocket socket;

    DescubrimientoLAN(int puerto, String nombre) throws IOException {
        socket = new DatagramSocket(puerto);
        Thread hilo = new Thread(() -> {
            try (socket) {
                while (!socket.isClosed()) {
                    DatagramPacket p = recibir(socket);
                    if (PREGUNTA.equals(texto(p)) && local(p.getAddress()))
                        enviar(socket, PREFIJO + nombre, p.getSocketAddress());
                }
            } catch (IOException fin) { /* La partida TCP sigue disponible. */ }
        }, "Juego-anuncio-LAN");
        hilo.setDaemon(true);
        hilo.start();
    }

    private static boolean local(InetAddress ip) {
        return ip.isSiteLocalAddress() || ip.isLoopbackAddress() || ip.isLinkLocalAddress();
    }

    static Map<String,String> buscar(int puerto, Collection<InetAddress> destinos) throws IOException {
        Map<String,String> partidas = new LinkedHashMap<>();
        try (DatagramSocket s = new DatagramSocket()) {
            s.setBroadcast(true);
            Set<InetAddress> redes = new LinkedHashSet<>(destinos);
            if (redes.isEmpty()) return partidas;
            long inicio = System.nanoTime();
            s.setSoTimeout(100);
            int ronda = 0;
            while (System.nanoTime()-inicio < TimeUnit.MILLISECONDS.toNanos(1200) && partidas.size() < 12) {
                if (ronda < 3 && System.nanoTime()-inicio >= TimeUnit.MILLISECONDS.toNanos(400L*ronda)) {
                    for (InetAddress destino : redes) {
                        try { enviar(s, PREGUNTA, new InetSocketAddress(destino, puerto)); }
                        catch (IOException omitida) { /* Otra interfaz puede funcionar. */ }
                    }
                    ronda++;
                }
                try {
                    DatagramPacket p = recibir(s);
                    String respuesta = texto(p);
                    if (p.getPort() != puerto || !local(p.getAddress()) || !respuesta.startsWith(PREFIJO)) continue;
                    String nombre = respuesta.substring(PREFIJO.length());
                    if (nombre.matches("[\\p{L}\\p{N} ._-]{1,48}"))
                        partidas.put(p.getAddress().getHostAddress(), nombre);
                    else partidas.put(p.getAddress().getHostAddress(), "Partida LAN");
                } catch (SocketTimeoutException esperar) { /* Hasta el límite conjunto. */ }
            }
        }
        return partidas;
    }

    static Map<String,InetAddress> interfacesLocales() throws SocketException {
        Map<String,InetAddress> redes = new LinkedHashMap<>();
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!ni.isUp() || ni.isLoopback()) continue;
            for (InterfaceAddress a : ni.getInterfaceAddresses())
                if (a.getBroadcast() != null && local(a.getAddress()))
                    redes.put(a.getAddress().getHostAddress(), a.getBroadcast());
        }
        return redes;
    }

    private static void enviar(DatagramSocket s, String mensaje, SocketAddress destino) throws IOException {
        byte[] datos = mensaje.getBytes(StandardCharsets.UTF_8);
        s.send(new DatagramPacket(datos, datos.length, destino));
    }

    private static DatagramPacket recibir(DatagramSocket s) throws IOException {
        DatagramPacket p = new DatagramPacket(new byte[256], 256);
        s.receive(p);
        return p;
    }

    private static String texto(DatagramPacket p) {
        return new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8);
    }

    @Override public void close() { socket.close(); }
}
