# Interiores jugables

Desde las calles de Villaverde, los pueblos o el atlas regional, pisa una puerta para entrar. Usa WASD o las flechas y sitúate junto a un mueble. La flecha dorada marca el objeto seleccionado. Si hay dos a tu lado, gira hacia el que quieras usar. Pulsa **E** o **Espacio** para interactuar. Vuelve por la escalera inferior o pulsa **Esc** para regresar a la calle.

![Centro y tienda, casa y gimnasio, casino y sede del Gobierno](docs/interiores.png)

| Lugar | Interacción |
| --- | --- |
| Centro | Habla en el mostrador para consultar estadísticas y servicios. La máquina roja cura al equipo y los terminales abren el PC. |
| Tienda | Compra desde el mostrador, las estanterías o la vitrina con el dinero de la partida. |
| Casa | Habla junto a la mesa. Algunas casas tienen un PC junto a la cama. En casa de mamá se conserva la ayuda inicial de una sola vez. |
| Gimnasio | Acércate al mostrador para consultar el desafío. Al activarlo sales de la sala y se aplican las reglas de la ciudad. |
| Casino de Comillas | Acércate a una de las mesas o al mostrador para abrir la ruleta. |
| Gobierno de Vitoria | Pide audiencia en recepción. Puedes examinar los archivos y el sello de la ciudad. |

Al activar la ruleta o solicitar audiencia sales de la sala y se abre el servicio habitual. Los accesos rápidos del menú siguen disponibles. La opción de prueba del atlas conserva sus gráficos originales y funciona como vista previa sin progreso. Si faltan los archivos del atlas, la puerta abre el servicio directamente.

## Recursos y pruebas

Los gráficos originales de salas, mobiliario y personal de ArteInterior.java se ofrecen bajo [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). El jugador utiliza SpriteJugador2D y las colisiones utilizan las medidas del atlas existente. La licencia de los gráficos nuevos no se extiende a los recursos previos ni a las marcas.

Con el juego y las pruebas compilados en build, ejecuta desde la raíz del proyecto:

```sh
java -ea -Djava.awt.headless=true -cp build Proyecto.AtlasUsuarioFase2SmokeTest
```

Para comprobarlo en escritorio, entra en una tienda, compra una poción y vuelve a la calle. Comprueba el saldo y la mochila. En el centro, abre el PC, vuelve a la sala y cura al equipo. Verifica también que al salir reapareces delante de la puerta.
