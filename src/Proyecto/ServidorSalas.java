package Proyecto;

import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;

/** Servidor independiente. El propietario mantiene abierta la sala con su conexión TLS. */
public final class ServidorSalas implements AutoCloseable {
    private final SSLServerSocket escucha;
    private final Map<String, RedLAN> salas = new ConcurrentHashMap<>();
    private final Set<Socket> sockets = ConcurrentHashMap.newKeySet();
    private final SecureRandom azar = new SecureRandom();
    private final ThreadPoolExecutor tareas = new ThreadPoolExecutor(0, 128, 30,
            TimeUnit.SECONDS, new SynchronousQueue<>());

    private final int limite;

    ServidorSalas(SSLServerSocket escucha) { this(escucha,16); }
    private ServidorSalas(SSLServerSocket escucha,int limite) {
        this.escucha = escucha;
        this.limite = limite;
    }
    int cantidadSalas() { return salas.size(); }
    int puertoLocal() { return escucha.getLocalPort(); }

    public static void main(String[] args) throws Exception {
        if (args.length != 2 || System.getenv("SALA_PASSWORD") == null)
            throw new IllegalArgumentException("Indica certificado.p12 y puerto. Define SALA_PASSWORD.");
        char[] clave = System.getenv("SALA_PASSWORD").toCharArray();
        try (ServidorSalas servidor = abrir(new File(args[0]), clave, Integer.parseInt(args[1]), 16)) {
            System.out.println("Servidor de salas TLS en TCP " + servidor.puertoLocal());
            servidor.servir();
        }
    }

    static ServidorSalas abrir(File archivo, char[] clave, int puerto, int limite)
            throws GeneralSecurityException, IOException {
        try {
            if (limite<2 || limite>16) throw new IllegalArgumentException("Usa de 2 a 16 jugadores.");
            KeyStore llaves = KeyStore.getInstance("PKCS12");
            try (InputStream entrada = new FileInputStream(archivo)) { llaves.load(entrada, clave); }
            boolean privada = false;
            for (String alias : Collections.list(llaves.aliases()))
                if (llaves.entryInstanceOf(alias, KeyStore.PrivateKeyEntry.class)) privada = true;
            if (!privada) throw new KeyStoreException("El archivo necesita una clave privada.");
            KeyManagerFactory gestores = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            gestores.init(llaves, clave);
            SSLContext contexto = SSLContext.getInstance("TLS");
            contexto.init(gestores.getKeyManagers(), null, null);
            return new ServidorSalas((SSLServerSocket)contexto.getServerSocketFactory()
                    .createServerSocket(puerto), limite);
        } finally {
            Arrays.fill(clave, (char)0);
        }
    }

    void servir() throws IOException {
        while (!escucha.isClosed()) {
            Socket s;
            try { s = escucha.accept(); }
            catch (SocketException e) { if (escucha.isClosed()) return; throw e; }
            sockets.add(s);
            try { tareas.execute(() -> atender(s)); }
            catch (RejectedExecutionException e) {
                sockets.remove(s);
                RedLAN.cerrarSocket(s);
            }
        }
    }

    private void atender(Socket s) {
        String propia = null;
        try (s) {
            s.setSoTimeout(8000);
            BufferedReader in = RedLAN.entrada(s);
            BufferedWriter out = RedLAN.salida(s);
            String peticion = RedLAN.leer(in);
            if (peticion == null) return;
            String codigo;
            RedLAN sala;
            if (peticion.equals("CREATE")) {
                byte[] bytes = new byte[16];
                do {
                    azar.nextBytes(bytes);
                    codigo = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
                    sala = RedLAN.sala(codigo, limite);
                } while (salas.putIfAbsent(codigo, sala) != null);
                propia = codigo;
            } else if (peticion.matches("ENTER[|][A-Za-z0-9_-]{22}")) {
                codigo = peticion.substring(6);
                sala = salas.get(codigo);
                if (sala == null) { RedLAN.escribir(out, "ERROR|ROOM"); return; }
            } else return;
            RedLAN.escribir(out, "ROOM|" + codigo);
            sala.atenderSala(s, in);
        } catch (IOException fin) {
            // Una conexión fallida no afecta a las demás salas.
        } finally {
            sockets.remove(s);
            if (propia != null) salas.remove(propia).cerrarInterno();
        }
    }

    @Override public void close() throws IOException {
        escucha.close();
        tareas.shutdownNow();
        sockets.forEach(RedLAN::cerrarSocket);
    }
}
