# Jugar por LAN o por internet

Usad la misma versión del juego y nombres de entrenador distintos. Al entrar en el mapa, pulsad **T** para chatear y **Enter** para enviar. Para veros, coincidid en la misma zona y generación.

## Instalador de Windows x64

Abre [Instalador Windows](https://github.com/RiveMaster/pokemon/actions/workflows/instalador-windows.yml), selecciona la última ejecución correcta y descarga **Instalador-Windows-x64** en la sección de artefactos. GitHub pide iniciar sesión para descargar el ZIP. Extrae y ejecuta **Instalar-Pokemon.exe**. Elige **Solo el juego**, **Solo el servidor dedicado** o **Juego y servidor dedicado**. Los tres incluyen su propia copia de Java.

En el equipo que alojará la partida abre **Servidor dedicado** desde Inicio. El panel no arranca ningún servidor hasta que pulses **Iniciar servidor**. Déjalo abierto mientras jugáis. Puedes minimizarlo. Si eliges **Detener servidor** o cierras el panel, se desconectan los jugadores.

- **Red local (LAN)**. Elige un nombre distinto de los jugadores y pulsa **Iniciar servidor**. Los demás entran con **Multijugador LAN → Buscar partidas**. Si también juegas en ese equipo, entra por **Escribir IP** con `127.0.0.1`. No crees un segundo anfitrión.
- **Salas online (TLS)**. Elige un archivo PKCS12 con certificado y clave privada para el dominio, escribe la contraseña y pulsa **Iniciar servidor**. Sigue los pasos de la sección de Internet desde el juego. La contraseña no se guarda. Hace falta que el dominio y el puerto sean accesibles desde fuera de tu red.
- **Configuración**. En la carpeta de instalación, `Configuracion.ini` define el nombre LAN, el puerto online y el límite de 2 a 16 jugadores por partida. Los cambios se leen al abrir el panel. El instalador conserva ese archivo y los datos de Studio ya existentes.

Para generar el instalador en Windows x64 con JDK 17 e Inno Setup 6 actualizado, ejecuta `./instalador/Crear.ps1` desde PowerShell en la raíz del proyecto. El archivo queda en `build/dist/Instalar-Pokemon.exe`. Las herramientas de compilación solo se necesitan en el equipo que prepara el instalador.

## Durante la partida

La cabecera del chat muestra el estado de conexión. Los clientes ven el tiempo de ida y vuelta en milisegundos cuando el servidor responde al sondeo. El anfitrión LAN ve el número de invitados. El historial reciente se conserva en memoria al cambiar de mapa o volver de un combate.

Si se corta la conexión de un invitado, el juego intenta volver a la misma partida en segundo plano. Hace hasta seis intentos, con esperas de 1, 2, 4, 8, 15 y 20 segundos. Puedes seguir caminando. Al reconectar se sincronizan tu posición más reciente y tu personaje. El chat no recupera los mensajes enviados por los demás durante el corte. Si se agotan los intentos, puedes seguir jugando sin conexión.

## En la misma red

1. El anfitrión elige **Multijugador LAN → Crear partida**.
2. El resto elige **Multijugador LAN → Buscar partidas** y selecciona al anfitrión.
3. La búsqueda repite tres veces la consulta en cada red. Si el anfitrión acaba de entrar, pulsa **Actualizar lista**. Si la red bloquea la difusión, selecciona **Escribir IP** y usa la dirección local que muestra el anfitrión.

La conexión usa TCP 47821. La búsqueda usa UDP 47821 en redes IPv4 locales. Permite el juego en el cortafuegos de la red privada. Las redes de invitados pueden impedir el tráfico entre equipos. No hace falta configurar el router. La LAN y el modo directo usan texto sin cifrar.

## Entre redes distintas, sin VPN

Necesitáis un servidor de salas accesible. Esta rama incluye el programa para alojarlo, sin un servicio público preconfigurado. Solo el servidor necesita un puerto entrante. Ambos jugadores abren conexiones salientes, incluso cuando sus routers están detrás de CGNAT.

1. El organizador elige **Multijugador online → Crear sala sin VPN** e introduce el dominio y puerto de su servidor. Puede omitir el puerto si utiliza 47822.
2. Copia la invitación y compártela en privado. Incluye la dirección y un código aleatorio de 22 caracteres. El organizador puede volver a copiarla con **Invitar** en el chat del mapa.
3. Los invitados eligen **Multijugador online → Pegar invitación** y pegan el texto completo. No necesitan instalar el servidor.
4. Si el organizador se desconecta, la sala se cierra. Para volver a jugar juntos, cread otra sala. La partida local continúa tras un corte.

Usa un servidor de confianza. TLS protege cada conexión hasta el servidor y Java comprueba el certificado y el dominio. El operador puede leer los mensajes y las posiciones. Cualquier persona que tenga la invitación puede entrar. La sala no intercambia archivos de partida. La opción de IP directa sigue disponible y requiere un puerto accesible en el anfitrión.

## Alojar el servidor una vez

En un equipo con dirección pública, un dominio que resuelva a él y JDK 17 o posterior, permite TCP 47822. Usa un certificado válido para ese dominio con su clave privada y cadena completa en formato PKCS12. Mantén las claves y contraseñas fuera de Git. Desde la raíz del proyecto en Bash:

```bash
mkdir -p build/salas
javac -encoding UTF-8 -d build/salas $(find src -name '*.java')
read -rsp 'Contraseña del archivo PKCS12 ' SALA_PASSWORD
export SALA_PASSWORD
java -cp build/salas Proyecto.ServidorSalas /ruta/privada/servidor.p12 47822
```

El proceso debe quedar activo. Para cambiar el puerto, modifica el último argumento y el puerto anunciado a los jugadores. El protocolo es TCP sobre TLS y necesita un servicio que acepte TCP, sin proxy HTTP. Al renovar el certificado, reinicia el proceso cuando no haya partidas. Puedes precargar la dirección en el juego con `java -Djuego.servidor=salas.example.org:47822 -cp build Proyecto.Aventura`, sustituyendo el dominio de ejemplo.

El servidor acepta hasta 128 conexiones simultáneas y 16 jugadores por sala, incluido el organizador. Está pensado para grupos de confianza. No hay cuentas ni autorización para crear salas. Limita el acceso y los recursos en el alojamiento si lo publicas. El programa no configura UPnP en el servidor.

## Prueba local reproducible

Con JDK 17 o posterior y keytool en PATH, después de compilar el servidor:

```bash
javac -encoding UTF-8 -cp build/salas -d build/salas tests/SalasInternetSmokeTest.java
java -ea -cp build/salas Proyecto.SalasInternetSmokeTest
```

La prueba crea un certificado temporal, usa la interfaz local y ejecuta dos salas independientes. Simula la pérdida de la primera consulta LAN y cortes de transporte en LAN y TLS. Comprueba la reconexión, las posiciones, el movimiento, los avatares, el aislamiento de las salas, el rechazo de un dominio erróneo, los nombres duplicados, el chat y el cierre. Para verificar el despliegue real, conecta dos equipos desde redes distintas y repite el intercambio de mensajes.
