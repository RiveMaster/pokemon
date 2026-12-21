# Exploración continua

![Salida de Villaverde hacia la Ruta 1 en una sola vista](docs/MundoContinuo.png)

Camina con **WASD** o las flechas. Desde Villaverde sigue el camino hacia la derecha para cruzar la Ruta 1 y llegar a Nava. La cámara sigue al personaje y el encabezado indica el lugar y la posición global. Usa **Vista amplia** para ver más terreno o **Zoom +** para acercarte. **Esc** abre las opciones de la zona actual.

## Qué se carga

La aventura usa el recorrido de Studio, con 23 lugares y 828 × 24 casillas en la configuración base. El primer acceso prepara el recorrido completo de la generación activa. Las siguientes visitas reutilizan esos datos. La cámara pinta únicamente el área visible. Al cambiar de generación se genera el recorrido correspondiente.

El atlas regional mantiene su función de exploración independiente. Elige un punto inicial y camina entre sus 12 lugares. Los interiores y combates se siguen abriendo aparte y, al volver, conservas tu punto de retorno.

## Partidas y red

Las partidas guardan la zona y las coordenadas locales como antes. El multijugador usa coordenadas globales por generación y distingue aventura de atlas. Todos los jugadores deben tener la misma versión, el mismo orden de zonas y las mismas dimensiones de los mapas personalizados.

Los mapas .pmap mantienen sus colisiones y objetos. El editor debe dejar accesibles sus bordes laterales a media altura para enlazarlos con sus vecinos. Reinicia la partida si has cambiado estos archivos durante la exploración.

## Comprobaciones

Con el juego y las pruebas compilados en build, ejecuta desde la raíz:

```sh
java -ea -Djava.awt.headless=true -cp build Proyecto.ExploradorMapaSmokeTest
```

La prueba recorre el camino central en las diez generaciones, revisa entradas, posiciones locales y uniones visibles. También usa las acciones de Swing para caminar de Villaverde a la Ruta 1 y volver en el mismo panel.
