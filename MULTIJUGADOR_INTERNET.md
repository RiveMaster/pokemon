# Jugar por LAN o por internet

Usad la misma versión del juego y nombres de entrenador distintos. Al entrar en el mapa, pulsad **T** para chatear y **Enter** para enviar. Para veros, coincidid en la misma zona y generación.

## En la misma red

1. El anfitrión elige **Multijugador LAN → Crear partida**.
2. El resto elige **Multijugador LAN → Buscar partidas** y selecciona al anfitrión.
3. Si la red bloquea la difusión, selecciona **Escribir IP** y usa la dirección local que muestra el anfitrión.

La conexión usa TCP 47821. La búsqueda usa UDP 47821 en redes IPv4 locales. Permite el juego en el cortafuegos de la red privada. Las redes de invitados pueden impedir el tráfico entre equipos. No hace falta configurar el router. La LAN y el modo directo usan texto sin cifrar.

## Entre redes distintas, sin VPN

Necesitáis un servidor de salas accesible. Esta rama incluye el programa para alojarlo, sin un servicio público preconfigurado. Solo el servidor necesita un puerto entrante. Ambos jugadores abren conexiones salientes, incluso cuando sus routers están detrás de CGNAT.

1. El organizador elige **Multijugador online → Crear sala sin VPN** e introduce el dominio y puerto de su servidor. Puede omitir el puerto si utiliza 47822.
2. Copia la invitación y compártela en privado. Incluye la dirección y un código aleatorio de 22 caracteres.
3. Los invitados eligen **Multijugador online → Pegar invitación** y pegan el texto completo. No necesitan instalar el servidor.
4. Si el organizador se desconecta, la sala se cierra. Para volver a jugar juntos, cread otra sala. La partida local continúa tras un corte.

Usa un servidor de confianza. TLS protege cada conexión hasta el servidor y Java comprueba el certificado y el dominio. El operador puede leer los mensajes y las posiciones. Cualquier persona que tenga la invitación puede entrar. La sala no intercambia archivos de partida. La opción de IP directa sigue disponible y requiere un puerto accesible en el anfitrión.

## Alojar el servidor una vez

En un equipo con dirección pública, un dominio que resuelva a él y JDK 17 o posterior, permite TCP 47822. Usa un certificado válido para ese dominio con su clave privada y cadena completa en formato PKCS12. Mantén las claves y contraseñas fuera de Git. Desde la raíz del proyecto en Bash:

```bash
mkdir -p build/salas
javac -encoding UTF-8 -d build/salas src/Proyecto/{ServidorSalas,RedLAN,DescubrimientoLAN,UPnPPortMapper}.java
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

La prueba crea un certificado temporal, usa la interfaz local y ejecuta dos salas independientes. Verifica descubrimiento dirigido, rechazo de un dominio erróneo, sincronización, nombres duplicados, chat y cierre. Para verificar el despliegue real, conecta dos equipos desde redes distintas y repite el intercambio de mensajes.
