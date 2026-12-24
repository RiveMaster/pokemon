package Proyecto;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.Set;

/**
 * Transporte multijugador TCP para LAN y salas de internet con TLS.
 *
 * El anfitrión mantiene el servidor; los clientes envían su ubicación y casilla.
 * No se serializan objetos Java ni partidas completas por la red.
 */
public final class RedLAN {
    public static final int PUERTO_PREDETERMINADO = 47821;
    private static volatile RedLAN instancia;

    public static final class JugadorRemoto {
        public final String nombre;
        public final String ubicacion;
        public final int x, y;
        public volatile Jugador.Genero genero = Jugador.Genero.HOMBRE;
        final int direccion, paso;
        private final long inicio, duracion;
        private final double origenX, origenY;

        JugadorRemoto(String nombre, String ubicacion, int x, int y) {
            this(nombre, ubicacion, x, y, null, System.nanoTime());
        }

        JugadorRemoto(String nombre, String ubicacion, int x, int y, JugadorRemoto anterior, long ahora) {
            this.nombre = nombre; this.ubicacion = ubicacion; this.x = x; this.y = y;
            inicio = ahora;
            if (anterior != null) genero = anterior.genero;
            boolean cerca = anterior != null && ubicacion.equals(anterior.ubicacion)
                    && Math.abs((long)x-anterior.x)+Math.abs((long)y-anterior.y)==1;
            if (cerca) {
                direccion = x<anterior.x ? SpriteJugador2D.IZQUIERDA : x>anterior.x ? SpriteJugador2D.DERECHA
                        : y<anterior.y ? SpriteJugador2D.ESPALDA : SpriteJugador2D.FRENTE;
                paso = anterior.paso==1 ? 2 : 1;
                duracion = Math.max(50_000_000L, Math.min(125_000_000L, ahora-anterior.inicio));
                origenX = anterior.pantallaX(ahora);
                origenY = anterior.pantallaY(ahora);
            } else {
                direccion = SpriteJugador2D.FRENTE;
                paso = 0;
                duracion = 0;
                origenX = x;
                origenY = y;
            }
        }

        private double avance(long ahora) {
            return duracion==0 ? 1 : Math.max(0, Math.min(1, (ahora-inicio)/(double)duracion));
        }
        double pantallaX(long ahora) { return origenX+(x-origenX)*avance(ahora); }
        double pantallaY(long ahora) { return origenY+(y-origenY)*avance(ahora); }
        int fotograma(long ahora) { return avance(ahora)<1 ? paso : 0; }
    }

    private final boolean anfitrion;
    private final String nombreLocal;
    private Jugador.Genero avatarLocal = Jugador.Genero.HOMBRE;
    private volatile String ubicacionLocal = "";
    private volatile int xLocal, yLocal;
    private volatile boolean activa = true;
    private ServerSocket servidor;
    private UPnPPortMapper.Mapping mapeoPuerto;
    private volatile Socket socket;
    private volatile Canal salidaCliente;
    private String destino, salaOriginal;
    private String historialLocal = "";

    // El historial solo vive en esta sesión, aunque se reconstruya la ventana del mapa.
    String historialLocal() { return historialLocal; }
    void recordarChat(String texto) {
        historialLocal = texto.substring(Math.max(0, texto.length()-5000));
    }

    String invitacion() {
        return "".equals(salaOriginal) && estaConectada() ? destino+":"+puertoDestino+"#"+codigo : null;
    }

    private int puertoDestino;
    private volatile int intento;
    private volatile long pingDesde, latencia = -1;
    private static final int[] ESPERAS = {1, 2, 4, 8, 15, 20};
    private Thread hiloAceptacion, hiloLectura, latido;
    private DescubrimientoLAN anuncio;
    private final Map<Socket, Canal> clientes = new ConcurrentHashMap<>();
    private final Set<Socket> conexiones = ConcurrentHashMap.newKeySet();
    private final Set<String> nombres = ConcurrentHashMap.newKeySet();
    private final Map<String, JugadorRemoto> jugadores = new ConcurrentHashMap<>();
    private final ArrayBlockingQueue<String> eventos = new ArrayBlockingQueue<>(128);
    private final ArrayBlockingQueue<String> chat = new ArrayBlockingQueue<>(128);
    private String codigo;
    private int limite = 16;

    int invitados() { return clientes.size(); }
    int puertoLocal() { return servidor.getLocalPort(); }

    // Un jugador lento no debe bloquear el movimiento en Swing ni a los demás clientes.
    private static final class Canal {
        final Socket socket;
        final ArrayBlockingQueue<String> pendientes = new ArrayBlockingQueue<>(128);
        final Thread escritor;

        Canal(Socket socket) throws IOException {
            this.socket = socket;
            BufferedWriter out = salida(socket);
            escritor = new Thread(() -> {
                try {
                    while (!socket.isClosed()) escribir(out, pendientes.take());
                } catch (IOException | InterruptedException fin) {
                    cerrarSocket(socket);
                }
            }, "Juego-envio");
            escritor.setDaemon(true);
            escritor.start();
        }

        void enviar(String linea) {
            if (!pendientes.offer(linea)) cerrar();
        }

        void cerrar() {
            escritor.interrupt();
            cerrarSocket(socket);
        }
    }

    static void cerrarSocket(Socket s) {
        try { s.close(); } catch (IOException ignorada) { }
    }

    static BufferedWriter salida(Socket s) throws IOException {
        return new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
    }

    static BufferedReader entrada(Socket s) throws IOException {
        return new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
    }

    static void escribir(BufferedWriter out, String linea) throws IOException {
        out.write(linea);
        out.write('\n');
        out.flush();
    }

    static String leer(BufferedReader in) throws IOException {
        StringBuilder linea = new StringBuilder();
        for (int c; (c = in.read()) != -1;) {
            if (c == '\n') {
                int n = linea.length();
                if (n > 0 && linea.charAt(n - 1) == '\r') linea.setLength(n - 1);
                return linea.toString();
            }
            if (linea.length() >= MAX_CHAT_LINEA) throw new IOException("Mensaje demasiado largo");
            linea.append((char)c);
        }
        return null;
    }

    private static final int MAX_CHAT_CARACTERES = 240;
    private static final int MAX_CHAT_LINEA = 2048;

    private RedLAN(boolean anfitrion, String nombreLocal) {
        this.anfitrion = anfitrion;
        this.nombreLocal = nombreLocal == null || nombreLocal.isBlank() ? "Entrenador" : nombreLocal.trim();
    }

    static RedLAN sala(String codigo, int limite) {
        if (limite<1 || limite>16) throw new IllegalArgumentException("Límite de sala inválido");
        RedLAN red = new RedLAN(true, "Servidor");
        red.codigo = codigo;
        red.limite = limite;
        return red;
    }
    String codigo() { return codigo; }

    void anunciar() throws IOException {
        anuncio = new DescubrimientoLAN(servidor.getLocalPort(), nombreLocal);
    }

    public static synchronized RedLAN alojar(String nombre, int puerto) throws IOException {
        return alojar(nombre, puerto, "0.0.0.0");
    }

    /** Para VPN, escuchar solo la IP local de Tailscale, no todas las interfaces. */
    public static synchronized RedLAN alojar(String nombre, int puerto, String interfaz) throws IOException {
        return alojar(nombre, puerto, interfaz, 16);
    }

    static synchronized RedLAN alojar(String nombre, int puerto, String interfaz, int limite) throws IOException {
        if (limite<1 || limite>16) throw new IllegalArgumentException("Límite de invitados inválido");
        InetAddress direccion = InetAddress.getByName(interfaz);
        if (!direccion.isAnyLocalAddress() && !java.util.Collections.list(
                java.net.NetworkInterface.getNetworkInterfaces()).stream()
                .anyMatch(ni -> {
                    try {
                        return java.util.Collections.list(ni.getInetAddresses()).contains(direccion);
                    } catch (Exception ex) { return false; }
                }))
            throw new IOException("La IP no pertenece a una interfaz de este equipo.");
        cerrar();
        RedLAN red = new RedLAN(true, nombre);
        validarNombre(red.nombreLocal);
        red.limite = limite;
        red.nombres.add(red.nombreLocal);
        red.servidor = new ServerSocket(puerto, 16, direccion);
        instancia = red;
        red.iniciarAceptacion();
        return red;
    }

    public static synchronized RedLAN conectar(String nombre, String ip, int puerto) throws IOException {
        cerrar();
        instancia = cliente(nombre, ip, puerto, null);
        return instancia;
    }

    static synchronized RedLAN internet(String nombre, String host, int puerto, String sala) throws IOException {
        cerrar();
        instancia = cliente(nombre, host, puerto, sala);
        return instancia;
    }

    private static void validarNombre(String nombre) throws IOException {
        if (nombre.isBlank() || nombre.length() > 48 || nombre.chars().anyMatch(Character::isISOControl))
            throw new IOException("Usa un nombre de entre 1 y 48 caracteres.");
    }

    // null: LAN o TCP directo. Cadena vacía: crear sala TLS. Código: unirse.
    static RedLAN cliente(String nombre, String host, int puerto, String sala) throws IOException {
        RedLAN red = new RedLAN(false, nombre);
        validarNombre(red.nombreLocal);
        red.destino = host.trim();
        red.puertoDestino = puerto;
        red.salaOriginal = sala;
        red.iniciarLecturaCliente(red.abrirConexion());
        return red;
    }

    private BufferedReader abrirConexion() throws IOException {
        String host = destino, sala = salaOriginal;
        int puerto = puertoDestino;
        Socket tcp = new Socket();
        socket = tcp;
        try {
            if (!activa) throw new IOException("Sesión finalizada");
            tcp.connect(new java.net.InetSocketAddress(host.trim(), puerto), 8000);
            tcp.setTcpNoDelay(true);
            tcp.setSoTimeout(8000);
            if (sala != null) {
                var factory = (javax.net.ssl.SSLSocketFactory)javax.net.ssl.SSLSocketFactory.getDefault();
                var tls = (javax.net.ssl.SSLSocket)factory.createSocket(tcp, host, puerto, true);
                socket = tls;
                var parametros = tls.getSSLParameters();
                parametros.setEndpointIdentificationAlgorithm("HTTPS");
                tls.setSSLParameters(parametros);
                tls.startHandshake();
            }
            BufferedReader in = entrada(socket);
            BufferedWriter out = salida(socket);
            if (sala != null) {
                if (!sala.isEmpty() && !sala.matches("[A-Za-z0-9_-]{22}"))
                    throw new IOException("Código de sala incorrecto.");
                escribir(out, sala.isEmpty() ? "CREATE" : "ENTER|" + sala);
                String respuesta = leer(in);
                if (respuesta == null || !respuesta.matches("ROOM[|][A-Za-z0-9_-]{22}"))
                    throw new IOException("Sala inexistente, cerrada o servidor ocupado.");
                if (!sala.isEmpty() && !respuesta.equals("ROOM|" + sala))
                    throw new IOException("El servidor respondió con otra sala.");
                codigo = respuesta.substring(5);
            }
            escribir(out, "JOIN|" + codificar(nombreLocal));
            String bienvenida = leer(in);
            if ("ERROR|NAME".equals(bienvenida)) throw new IOException("Ese nombre ya está en uso.");
            if (bienvenida == null || !bienvenida.startsWith("WELCOME|"))
                throw new IOException("El servidor no ha aceptado la conexión.");
            boolean latido = bienvenida.endsWith("|2");
            socket.setSoTimeout(latido ? 45000 : 0);
            synchronized (this) {
                if (!activa) throw new IOException("Sesión finalizada");
                salidaCliente = new Canal(socket);
                if (latido) iniciarLatido();
                if (!ubicacionLocal.isEmpty()) {
                    Jugador.Genero elegido = avatarLocal;
                    avatarLocal = Jugador.Genero.HOMBRE;
                    publicarPosicion(ubicacionLocal, xLocal, yLocal, elegido);
                }
            }
            return in;
        } catch (IOException | RuntimeException e) {
            cerrarSocket(socket);
            throw e;
        }
    }

    private void iniciarLatido() {
        latido = new Thread(() -> {
            try {
                while (activa) {
                    if (pingDesde == 0) {
                        pingDesde = System.nanoTime();
                        enviarCliente("PING");
                    }
                    Thread.sleep(5000);
                }
            } catch (InterruptedException fin) { Thread.currentThread().interrupt(); }
        }, "Juego-latido");
        latido.setDaemon(true);
        latido.start();
    }

    /**
     * Solicita al router la apertura del puerto TCP mediante UPnP.
     * Debe llamarse después de alojar(); devuelve false si el router no lo admite.
     */
    public synchronized boolean abrirPuertoAutomaticamente(int puerto) {
        if (!anfitrion || servidor == null || servidor.isClosed()) return false;
        try {
            if (mapeoPuerto != null) mapeoPuerto.cerrar();
            mapeoPuerto = UPnPPortMapper.abrirPuertoTCP(puerto);
            eventos.offer("UPNP_OK|" + puerto);
            return true;
        } catch (Exception ex) {
            eventos.offer("UPNP_ERROR|" + ex.getMessage());
            return false;
        }
    }

    public static RedLAN actual() { return instancia; }
    public boolean esAnfitrion() { return anfitrion; }
    public String getNombreLocal() { return nombreLocal; }
    public boolean estaConectada() { return activa && (anfitrion ? servidor != null && !servidor.isClosed()
            : salidaCliente != null && !socket.isClosed()); }

    long latenciaMs() { return latencia; }

    String estadoRed() {
        if (anfitrion) return "Anfitrión · " + clientes.size() + " invitados";
        if (!estaConectada()) return intento > 0
                ? "Reconectando " + intento + "/" + ESPERAS.length : "Sin conexión";
        return (codigo == null ? "Directa" : "Online") + (latencia < 0 ? "" : " · " + latencia + " ms");
    }

    public static synchronized void cerrar() {
        RedLAN anterior = instancia;
        instancia = null;
        if (anterior != null) anterior.cerrarInterno();
    }

    synchronized void cerrarInterno() {
        activa = false;
        if (hiloLectura != null) hiloLectura.interrupt();
        if (mapeoPuerto != null) { mapeoPuerto.cerrar(); mapeoPuerto = null; }
        if (latido != null) latido.interrupt();
        if (anuncio != null) anuncio.close();
        Canal canal = salidaCliente;
        if (canal != null) canal.cerrar();
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        try { if (servidor != null) servidor.close(); } catch (IOException ignored) { }
        conexiones.forEach(RedLAN::cerrarSocket);
        clientes.values().forEach(Canal::cerrar);
        clientes.clear();
    }

    private void iniciarAceptacion() {
        hiloAceptacion = new Thread(() -> {
            while (activa) {
                try {
                    Socket cliente = servidor.accept();
                    if (!registrar(cliente)) { cerrarSocket(cliente); continue; }
                    Thread lector = new Thread(() -> {
                        try { atenderCliente(cliente, entrada(cliente)); }
                        catch (IOException e) { cerrarSocket(cliente); conexiones.remove(cliente); }
                    }, "Pokemon-LAN-cliente");
                    lector.setDaemon(true);
                    lector.start();
                } catch (SocketException ex) {
                    if (activa) eventos.offer("ERROR|" + ex.getMessage());
                    break;
                } catch (IOException ex) {
                    if (activa) eventos.offer("ERROR|" + ex.getMessage());
                }
            }
        }, "Pokemon-LAN-anfitrion");
        hiloAceptacion.setDaemon(true);
        hiloAceptacion.start();
    }

    private synchronized boolean registrar(Socket s) {
        return activa && conexiones.size() < limite && conexiones.add(s);
    }

    void atenderSala(Socket s, BufferedReader in) throws IOException {
        if (registrar(s)) atenderCliente(s, in);
    }

    private void atenderCliente(Socket cliente, BufferedReader in) throws IOException {
        String registrado = null;
        Canal canal = null;
        try {
            cliente.setTcpNoDelay(true);
            cliente.setSoTimeout(8000);
            String join = leer(in);
            if (join == null || !join.startsWith("JOIN|")) return;
            String nombre = decodificar(join.substring(5)).trim();
            validarNombre(nombre);
            if (!nombres.add(nombre)) {
                escribir(salida(cliente), "ERROR|NAME");
                return;
            }
            registrado = nombre;
            canal = new Canal(cliente);
            canal.enviar("WELCOME|" + codificar(nombreLocal) + "|2");
            clientes.put(cliente, canal);
            eventos.offer("JOIN|" + nombre);
            for (JugadorRemoto existente : jugadores.values()) {
                canal.enviar("STATE|" + codificar(existente.nombre)
                        + "|" + codificar(existente.ubicacion)
                        + "|" + existente.x + "|" + existente.y);
                if (existente.genero == Jugador.Genero.MUJER)
                    canal.enviar(avatar(existente.nombre, existente.genero));
            }
            // Los clientes LAN antiguos no envían PING. Activar el plazo al recibir el primero.
            cliente.setSoTimeout(codigo == null ? 0 : 45000);
            String linea;
            while (activa && (linea = leer(in)) != null) {
                String[] p = linea.split("\\|", -1);
                if ("PING".equals(linea)) {
                    cliente.setSoTimeout(45000);
                    canal.enviar("PONG");
                } else if (p.length == 5 && "POS".equals(p[0])) {
                    String loc = decodificar(p[2]);
                    int x = Integer.parseInt(p[3]), y = Integer.parseInt(p[4]);
                    actualizarPosicion(nombre, loc, x, y);
                    difundir("STATE|" + codificar(nombre) + "|" + codificar(loc) + "|" + x + "|" + y, cliente);
                } else if (p.length == 2 && "AVATAR".equals(p[0])) {
                    JugadorRemoto remoto = jugadores.get(nombre);
                    if (remoto != null && ("0".equals(p[1]) || "1".equals(p[1]))) {
                        remoto.genero = genero(p[1]);
                        difundir(avatar(nombre, remoto.genero), cliente);
                    }
                } else if (p.length == 2 && "CHAT".equals(p[0])) {
                    String texto = validarChat(decodificar(p[1]));
                    if (texto != null) {
                        // El nombre procede de JOIN, no de lo que afirme el cliente.
                        String mensaje = "CHAT|" + codificar(nombre) + "|" + codificar(texto);
                        if (codigo == null) chat.offer(nombre + ": " + texto);
                        difundir(mensaje, cliente);
                    }
                } else if (p.length >= 2 && ("DUEL_REQUEST".equals(p[0]) || "DUEL_ACCEPT".equals(p[0])
                        || "DUEL_REJECT".equals(p[0]) || "DUEL_DATA".equals(p[0]))) {
                    if (p.length != 3 || !p[1].equals(codificar(nombre))) continue;
                    eventos.offer(linea);
                    difundir(linea, cliente);
                }
            }
        } catch (IOException | RuntimeException ex) {
            if (activa && registrado != null) eventos.offer("DISCONNECT|" + registrado);
        } finally {
            clientes.remove(cliente);
            conexiones.remove(cliente);
            if (canal != null) canal.cerrar();
            else cerrarSocket(cliente);
            if (registrado != null) {
                jugadores.remove(registrado);
                difundir("LEAVE|" + codificar(registrado), null);
                nombres.remove(registrado);
            }
        }
    }

    private void iniciarLecturaCliente(BufferedReader inicial) {
        hiloLectura = new Thread(() -> {
            BufferedReader in = inicial;
            while (activa && in != null) {
                try {
                    String linea;
                    while (activa && (linea = leer(in)) != null) procesarCliente(linea);
                } catch (IOException fin) {
                    // EOF y los errores de transporte siguen el mismo flujo.
                } finally {
                    if (latido != null) latido.interrupt();
                    Canal anterior = salidaCliente;
                    salidaCliente = null;
                    if (anterior != null) anterior.cerrar();
                    jugadores.clear();
                    latencia = -1;
                    pingDesde = 0;
                }
                if (!activa) break;
                eventos.offer("DISCONNECT|Anfitrión");
                in = recuperar();
            }
            activa = false;
        }, "Pokemon-LAN-lector");
        hiloLectura.setDaemon(true);
        hiloLectura.start();
    }

    private BufferedReader recuperar() {
        // CREATE es de un solo uso. Repetirlo abriría otra sala con otro código.
        if ("".equals(salaOriginal)) {
            chat.offer("Sistema: sala cerrada. Crea otra para volver a invitar a tus amigos.");
            return null;
        }
        chat.offer("Sistema: conexión perdida. Intentando volver a la partida…");
        try {
            for (int i=0; activa && i<ESPERAS.length; i++) {
                intento = i+1;
                try {
                    Thread.sleep(ESPERAS[i]*1000L);
                    if (!activa) return null;
                    BufferedReader in = abrirConexion();
                    chat.offer("Sistema: conexión recuperada.");
                    return in;
                } catch (InterruptedException fin) {
                    Thread.currentThread().interrupt();
                    return null;
                } catch (javax.net.ssl.SSLHandshakeException error) {
                    break;
                } catch (IOException temporal) {
                    // El anfitrión puede tardar en liberar el nombre de la sesión anterior.
                }
            }
            if (activa) chat.offer("Sistema: no se pudo volver a la partida. Puedes seguir sin conexión.");
            return null;
        } finally {
            intento = 0;
        }
    }

    private void procesarCliente(String linea) {
        if ("PONG".equals(linea)) {
            long inicio = pingDesde;
            if (inicio != 0) latencia = TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-inicio);
            pingDesde = 0;
            return;
        }
        String[] p = linea.split("\\|", -1);
        try {
            if (p.length == 5 && "STATE".equals(p[0])) {
                String nombre = decodificar(p[1]);
                actualizarPosicion(nombre, decodificar(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4]));
            } else if (p.length == 3 && "AVATAR".equals(p[0])) {
                JugadorRemoto remoto = jugadores.get(decodificar(p[1]));
                if (remoto != null) remoto.genero = genero(p[2]);
            } else if (p.length == 3 && "CHAT".equals(p[0])) {
                String remitente = decodificar(p[1]);
                String texto = validarChat(decodificar(p[2]));
                if (texto != null && remitente.length() <= 48)
                    chat.offer(remitente + ": " + texto);
            } else if (p.length == 2 && "LEAVE".equals(p[0])) {
                String nombre = decodificar(p[1]); jugadores.remove(nombre); eventos.offer("LEAVE|" + nombre);
            } else if (p.length >= 2) eventos.offer(linea);
        } catch (RuntimeException ex) { eventos.offer("ERROR|Mensaje de red inválido"); }
    }

    private void actualizarPosicion(String nombre, String loc, int x, int y) {
        jugadores.put(nombre, new JugadorRemoto(nombre, loc, x, y, jugadores.get(nombre), System.nanoTime()));
    }

    // Mensaje opcional separado para conservar el formato de POS y STATE de clientes antiguos.
    private static String avatar(String nombre, Jugador.Genero genero) {
        return "AVATAR|" + codificar(nombre) + "|" + (genero == Jugador.Genero.MUJER ? "1" : "0");
    }

    private static Jugador.Genero genero(String valor) {
        return "1".equals(valor) ? Jugador.Genero.MUJER : Jugador.Genero.HOMBRE;
    }

    public void publicarPosicion(String ubicacion, int x, int y) {
        publicarPosicion(ubicacion, x, y, avatarLocal);
    }

    public synchronized void publicarPosicion(String ubicacion, int x, int y, Jugador.Genero genero) {
        ubicacionLocal = ubicacion == null ? "" : ubicacion;
        xLocal = x; yLocal = y;
        String linea = "POS|" + codificar(nombreLocal) + "|" + codificar(ubicacionLocal) + "|" + x + "|" + y;
        if (anfitrion) {
            JugadorRemoto local = new JugadorRemoto(nombreLocal, ubicacionLocal, x, y);
            local.genero = genero;
            jugadores.put(nombreLocal, local);
            difundir("STATE|" + codificar(nombreLocal) + "|" + codificar(ubicacionLocal) + "|" + x + "|" + y, null);
        } else enviarCliente(linea);
        if (avatarLocal != genero) {
            avatarLocal = genero;
            if (anfitrion) difundir(avatar(nombreLocal, genero), null);
            else enviarCliente("AVATAR|" + (genero == Jugador.Genero.MUJER ? "1" : "0"));
        }
    }

    public List<JugadorRemoto> jugadoresEn(String ubicacion) {
        List<JugadorRemoto> resultado = new ArrayList<>();
        for (JugadorRemoto j : jugadores.values())
            if (j != null && j.ubicacion.equals(ubicacion) && !j.nombre.equals(nombreLocal)) resultado.add(j);
        return Collections.unmodifiableList(resultado);
    }

    public List<String> consumirEventos() {
        List<String> copia = new ArrayList<>();
        eventos.drainTo(copia);
        return copia;
    }

    /**
     * Envía chat de texto a todos los jugadores conectados. No codifica
     * objetos Java ni interpreta órdenes escritas por los usuarios.
     */
    public void enviarChat(String texto) {
        String limpio = validarChat(texto);
        if (!estaConectada() || limpio == null) return;
        chat.offer(nombreLocal + ": " + limpio);
        if (anfitrion) {
            difundir("CHAT|" + codificar(nombreLocal) + "|" + codificar(limpio), null);
        } else {
            enviarCliente("CHAT|" + codificar(limpio));
        }
    }

    public List<String> consumirChat() {
        List<String> mensajes = new ArrayList<>();
        String linea;
        while (mensajes.size() < 30 && (linea = chat.poll()) != null)
            mensajes.add(linea);
        return mensajes;
    }

    static String validarChat(String texto) {
        if (texto == null) return null;
        String limpio = texto.replace('\r', ' ').replace('\n', ' ')
                .replaceAll("\\p{Cntrl}", "").strip();
        if (limpio.isEmpty()) return null;
        return limpio.length() > MAX_CHAT_CARACTERES
                ? limpio.substring(0, MAX_CHAT_CARACTERES) : limpio;
    }

    public void solicitarCombate(String nombreRemoto) {
        enviar("DUEL_REQUEST|" + codificar(nombreLocal) + "|" + codificar(nombreRemoto));
    }

    public void responderCombate(String nombreRemoto, boolean aceptar) {
        enviar((aceptar ? "DUEL_ACCEPT|" : "DUEL_REJECT|") + codificar(nombreLocal) + "|" + codificar(nombreRemoto));
    }

    /** Canal de mensajes para intercambiar acciones/datos de un combate entre clientes. */
    public void enviarDatoCombate(String dato) {
        enviar("DUEL_DATA|" + codificar(nombreLocal) + "|" + codificar(dato == null ? "" : dato));
    }

    private void enviar(String linea) {
        if (anfitrion) difundir(linea, null); else enviarCliente(linea);
    }

    private void enviarCliente(String linea) {
        Canal actual = salidaCliente;
        if (activa && actual != null) actual.enviar(linea);
    }

    private void difundir(String linea, Socket excluir) {
        clientes.forEach((s, canal) -> {
            if (s != excluir) canal.enviar(linea);
        });
    }

    private static String codificar(String valor) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString((valor == null ? "" : valor).getBytes(StandardCharsets.UTF_8));
    }
    private static String decodificar(String valor) {
        return new String(Base64.getUrlDecoder().decode(valor), StandardCharsets.UTF_8);
    }
}
