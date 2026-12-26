package Proyecto;

import java.util.Scanner;

public class Aventura {

    private static Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        Proyecto.studio.DatosJuego.iniciar();
        if (!UIJuego.disponible()) {
            System.err.println("Este juego necesita un entorno gráfico para iniciar. Usa una sesión de escritorio.");
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(RedLAN::cerrar));
        Musica.iniciar();
        try { jugar(); }
        finally { Pantallas.cerrar(); Musica.cerrar(); RedLAN.cerrar(); }
    }

    private static void jugar() {
        Jugador jugador = null;
        boolean reanudar = false;
        while (true) {
            String[] opciones = {"Nueva partida", "Cargar partida", "Pokémon Studio (ventana gráfica)",
                    "Multijugador LAN", "Multijugador online", "Multijugador VPN (Tailscale)", "Salir"};
            int opcion = UIJuego.elegir("Pokémon", "¡Bienvenido al mundo Pokémon!\n¿Qué quieres hacer?", opciones);
            if (opcion == 0) {
                jugador = Encuentros.encuentroInicial(sc);
                if (jugador == null) continue;
                break;
            } else if (opcion == 1) {
                jugador = GuardarCargar.cargarPartida(sc);
                if (jugador != null) {
                    jugador.initializeScanner();
                    reanudar = true;
                    break;
                }
                UIJuego.mensaje("Cargar partida", "No se pudo cargar la partida seleccionada.");
            } else if (opcion == 2) {
                try {
                    Proyecto.studio.gui.EditorGrafico.abrir(Proyecto.studio.DatosJuego.carpeta(), true);
                    Proyecto.studio.DatosJuego.iniciar();
                } catch (java.io.IOException | IllegalStateException e) {
                    UIJuego.mensaje("Pokémon Studio", "No se pudo abrir el editor: " + e.getMessage());
                }
            } else if (opcion == 3 || opcion == 4 || opcion == 5) {
                if (opcion == 5) {
                    if (!configurarMultijugadorVPN()) continue;
                } else if (!configurarMultijugador(opcion == 4)) continue;
                if (RedLAN.actual() == null || !RedLAN.actual().estaConectada()) {
                    RedLAN.cerrar();
                    UIJuego.mensaje("Multijugador", "La sesión ya no está disponible.");
                    continue;
                }
                int modo = UIJuego.elegir("Partida", "¿Cómo quieres continuar?",
                        "Nueva partida", "Cargar partida", "Volver al menú");
                if (modo == 0) jugador = Encuentros.encuentroInicial(sc);
                else if (modo == 1) jugador = GuardarCargar.cargarPartida(sc);
                if (jugador != null) {
                    if (modo == 1) {
                        jugador.initializeScanner();
                        reanudar = true;
                    }
                    break;
                }
                RedLAN.cerrar();
            } else {
                return;
            }
        }
        if (jugador != null) {
            if (reanudar) UIJuego.mensaje("Partida cargada",
                    "¡Qué bueno verte de nuevo, " + jugador.getNombre() + ".\nUbicación: " + jugador.getUbicacion().getNombre());
            menuPuebloVillaverde(jugador);
            if (UIJuego.confirmar("Guardar partida", "¿Quieres guardar tu progreso antes de salir?")) {
                GuardarCargar.guardarPartida(sc, jugador);
            }
            UIJuego.mensaje("Pokémon", "¡Hasta pronto, " + jugador.getNombre() + "!");
        }
    }

    private static String nombreSugerido() {
        return "Entrenador" + java.util.concurrent.ThreadLocalRandom.current().nextInt(1000, 10000);
    }

    private static boolean configurarMultijugador(boolean online) {
        String titulo = online ? "Multijugador por internet" : "Multijugador LAN";
        int modo = online
                ? UIJuego.elegir(titulo, "Las salas necesitan un servidor TLS. Ambos jugadores se conectan a él.",
                    "Crear sala sin VPN", "Pegar invitación", "Conexión directa por IP", "Cancelar")
                : UIJuego.elegir(titulo, "Conecta los equipos a la misma red.",
                    "Crear partida", "Buscar partidas", "Escribir IP", "Cancelar");
        if (modo < 0 || modo >= 3) return false;
        String nombre = UIJuego.pedirTexto(titulo, "Nombre de entrenador:", nombreSugerido());
        if (nombre == null) return false;
        int puerto = RedLAN.PUERTO_PREDETERMINADO;
        try {
            if (online && modo < 2) return conectarSala(titulo, nombre, modo == 0);
            if (online) {
                modo = UIJuego.elegir(titulo, "Conexión directa sin cifrado ni código. Solo para redes de confianza.",
                        "Alojar por IP", "Unirse por IP", "Cancelar");
                if (modo < 0 || modo >= 2) return false;
            }
            if (modo == 0) {
                RedLAN red = RedLAN.alojar(nombre, puerto);
                String info = "Puerto TCP " + puerto;
                if (online) {
                    if (UIJuego.confirmar(titulo, "¿Intentar abrir el puerto del router mediante UPnP?"))
                        info += red.abrirPuertoAutomaticamente(puerto) ? " · UPnP activo" : " · UPnP no disponible";
                    String ip = obtenerIpPublica();
                    if (ip != null) info += "\nIP pública " + ip;
                    info += "\nSi el puerto no es accesible, utiliza una sala por invitación.";
                } else {
                    try { red.anunciar(); }
                    catch (java.io.IOException e) { info += "\nBúsqueda no disponible. Conecta por IP."; }
                    info += "\nIP locales " + String.join(", ", DescubrimientoLAN.interfacesLocales().keySet());
                }
                UIJuego.mensaje(titulo, info);
            } else {
                String ip = null;
                if (!online && modo == 1) {
                    while (true) {
                        var redes = DescubrimientoLAN.interfacesLocales();
                        var partidas = DescubrimientoLAN.buscar(puerto, redes.values());
                        var ips = new java.util.ArrayList<>(partidas.keySet());
                        var opciones = new java.util.ArrayList<String>();
                        for (String dir : ips) opciones.add(partidas.get(dir) + " · " + dir);
                        opciones.add("Actualizar lista");
                        opciones.add("Escribir IP");
                        opciones.add("Volver");
                        String aviso = ips.isEmpty() ? "No se detectaron partidas. Comprueba la red o prueba con la IP."
                                : "Elige un anfitrión";
                        int i = UIJuego.elegir(titulo, aviso, opciones.toArray(String[]::new));
                        if (i < 0 || i == ips.size()+2) return false;
                        if (i == ips.size()) continue;
                        if (i < ips.size()) ip = ips.get(i);
                        break;
                    }
                }
                if (ip == null) ip = UIJuego.pedirTexto(titulo, "IP o nombre del anfitrión:", "");
                if (ip == null || ip.isBlank()) return false;
                RedLAN.conectar(nombre, ip, puerto);
                UIJuego.mensaje(titulo, "Conectado a la partida.");
            }
            return true;
        } catch (Exception ex) {
            RedLAN.cerrar();
            UIJuego.mensaje(titulo, "No se pudo iniciar la sesión. " + ex.getMessage());
            return false;
        }
    }

    private static boolean conectarSala(String titulo, String nombre, boolean crear) throws java.io.IOException {
        String valor = UIJuego.pedirTexto(titulo, crear
                ? "Servidor de confianza (dominio:puerto). Consulta MULTIJUGADOR_INTERNET.md para alojarlo."
                : "Pega la invitación completa de un servidor de confianza (dominio:puerto#código).",
                crear ? System.getProperty("juego.servidor", "") : "");
        if (valor == null || valor.isBlank()) return false;
        var datos = java.net.URI.create("tls://" + valor.strip());
        String codigo = datos.getFragment();
        if (datos.getHost() == null || datos.getUserInfo() != null || datos.getQuery() != null
                || !datos.getPath().isEmpty() || datos.getPort() > 65535 || datos.getPort() == 0
                || (crear ? codigo != null : codigo == null || codigo.isEmpty()))
            throw new java.io.IOException("Comprueba el servidor y el formato de la invitación.");
        int puerto = datos.getPort() < 0 ? 47822 : datos.getPort();
        RedLAN red = RedLAN.internet(nombre, datos.getHost(), puerto, crear ? "" : codigo);
        if (crear) {
            String invitacion = datos.getHost() + ":" + puerto + "#" + red.codigo();
            if (UIJuego.confirmar(titulo, "Comparte esta invitación solo con tus amigos.\n" + invitacion
                    + "\n¿Copiarla al portapapeles?")) {
                try {
                    java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
                            new java.awt.datatransfer.StringSelection(invitacion), null);
                } catch (IllegalStateException e) { UIJuego.mensaje(titulo, invitacion); }
            }
        } else UIJuego.mensaje(titulo, "Conectado a la sala.");
        return true;
    }

    /**
     * Tailscale crea el túnel WireGuard fuera del proceso del juego.
     * Aquí solo se enlaza el servidor TCP a su interfaz privada.
     * No abrimos UPnP ni publicamos la IP en Internet.
     */
    private static boolean configurarMultijugadorVPN() {
        String titulo = "Multijugador por VPN privada";
        String local = obtenerIpTailscale();
        if (local == null) {
            int ayuda = UIJuego.elegir(titulo,
                    "No se ha detectado una interfaz Tailscale activa.\n"
                    + "Instala Tailscale en ambos ordenadores e inicia sesión.\n"
                    + "El anfitrión debe invitar al otro jugador o compartir su dispositivo.",
                    "Abrir instalación oficial", "Abrir instrucciones de VPN", "Volver");
            if (ayuda == 0) abrirPagina("https://tailscale.com/download");
            else if (ayuda == 1) abrirPagina("https://tailscale.com/docs/how-to/quickstart");
            return false;
        }
        int modo=UIJuego.elegir(titulo,
                "VPN disponible: "+local+"\nPuerto privado: "+RedLAN.PUERTO_PREDETERMINADO
                + "\nAmbos jugadores deben tener permiso de acceso en Tailscale.",
                "Crear partida privada", "Unirse con IP Tailscale",
                "Copiar mi IP VPN", "Cómo compartir la VPN", "Cancelar");
        if (modo == 2) {
            try {
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
                        new java.awt.datatransfer.StringSelection(local), null);
                UIJuego.mensaje(titulo, "IP VPN copiada al portapapeles.");
            } catch (Exception ex) {
                UIJuego.mensaje(titulo, "Tu IP VPN es: " + local);
            }
            return false;
        }
        if (modo == 3) {
            abrirPagina("https://tailscale.com/docs/features/sharing");
            return false;
        }
        if (modo<0 || modo>=4)return false;
        String nombre=UIJuego.pedirTexto(titulo,"Nombre del entrenador:",nombreSugerido());
        if (nombre==null)return false;
        if (nombre.isBlank())nombre="Entrenador";
        try {
            if(modo==0) {
                RedLAN.alojar(nombre,RedLAN.PUERTO_PREDETERMINADO,local);
                UIJuego.mensaje(titulo,"Partida privada creada.\nIP del anfitrión: "+local
                        + "\nPuerto: "+RedLAN.PUERTO_PREDETERMINADO
                        + "\nComparte la IP solamente con tus invitados de Tailscale."
                        + "\nNo se ha abierto ningún puerto público.");
            }else{
                String ip=UIJuego.pedirTexto(titulo,
                        "IP Tailscale 100.x.y.z del anfitrión:","");
                if(ip==null)return false;
                if(!esIpTailscale(ip.strip())) {
                    UIJuego.mensaje(titulo,"Introduce una dirección IPv4 del rango privado"
                            +" de Tailscale (100.64.0.0 a 100.127.255.255).");
                    return false;
                }
                RedLAN.conectar(nombre,ip.strip(),RedLAN.PUERTO_PREDETERMINADO);
                UIJuego.mensaje(titulo,"Conectado a través de la red VPN.");
            }
        }catch(Exception ex){
            RedLAN.cerrar();
            UIJuego.mensaje(titulo,"Error de VPN: "+ex.getMessage());
            return false;
        }
        return true;
    }

    private static void abrirPagina(String enlace) {
        try {
            if (java.awt.Desktop.isDesktopSupported())
                java.awt.Desktop.getDesktop().browse(java.net.URI.create(enlace));
            else UIJuego.mensaje("Instrucciones", enlace);
        } catch (Exception ex) {
            UIJuego.mensaje("Instrucciones", enlace);
        }
    }

    static boolean esIpTailscale(String texto) {
        if(texto==null)return false;
        String[] p=texto.split("\\.",-1);
        if(p.length!=4)return false;
        int[] b=new int[4];
        for(int i=0;i<4;i++){
            if(!p[i].matches("[0-9]{1,3}"))return false;
            b[i]=Integer.parseInt(p[i]);
            if(b[i]>255)return false;
        }
        return b[0]==100 && b[1]>=64 && b[1]<=127;
    }

    /**
     * Busca una IPv4 de Tailscale (rango CGNAT 100.64.0.0/10) en las interfaces
     * de red locales. No requiere dependencias externas.
     */
    private static String obtenerIpTailscale() {
        try {
            java.util.Enumeration<java.net.NetworkInterface> interfaces =
                    java.net.NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                java.net.NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                String nombre = ni.getName().toLowerCase(java.util.Locale.ROOT);
                String display = ni.getDisplayName().toLowerCase(java.util.Locale.ROOT);
                if (!nombre.contains("tailscale") && !display.contains("tailscale")) continue;
                java.util.Enumeration<java.net.InetAddress> direcciones = ni.getInetAddresses();
                while (direcciones.hasMoreElements()) {
                    java.net.InetAddress direccion = direcciones.nextElement();
                    if (direccion instanceof java.net.Inet4Address) {
                        byte[] b = direccion.getAddress();
                        int primero = b[0] & 0xff, segundo = b[1] & 0xff;
                        if (primero == 100 && segundo >= 64 && segundo <= 127)
                            return direccion.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    /** Consulta la IP pública mediante un servicio externo; devuelve null si no hay acceso. */
    private static String obtenerIpPublica() {
        try {
            java.net.URL url = new java.net.URL("https://api.ipify.org");
            java.net.URLConnection conexion = url.openConnection();
            conexion.setConnectTimeout(3000);
            conexion.setReadTimeout(3000);
            try (java.io.BufferedReader lector = new java.io.BufferedReader(
                    new java.io.InputStreamReader(conexion.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
                return lector.readLine();
            }
        } catch (Exception ex) {
            return null;
        }
    }

    public static void menuPuebloVillaverde(Jugador jugadorCompleto) {
        Mapa.jugar(sc, jugadorCompleto);
    }

}
