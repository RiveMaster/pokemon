package Proyecto;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Scanner;

/**
 * Resuelve los encuentros y el menú de la ruta donde termina la caminata.
 * Devuelve a dónde va el jugador después (la misma ruta si sigue caminando).
 */
public class Ruta {

    private static final Random RAND = new Random();

    public static Ubicacion explorar(Scanner sc, Jugador jugador, Zona zona) {
        return Mapa.recorrer(sc, jugador, zona.getUbicacion());
    }

    static Ubicacion resolver(Scanner sc, Jugador jugador, Zona zona, ExploradorMapa.Resultado exploracion) {
        Generacion gen = jugador.getGeneracion();
        if (exploracion.huboEncuentro()) {
            System.out.println("\n¡La hierba se mueve!");
            // Los entrenadores mantienen su sistema original, pero solo pueden
            // aparecer tras pisar hierba y activar un encuentro en el mapa.
            boolean entrenador = Npc.intentar(sc, jugador, zona);
            if (!entrenador) {
                int nivel = zona.getNivelMin()
                        + RAND.nextInt(zona.getNivelMax() - zona.getNivelMin() + 1)
                        + gen.getBonusNivel();
                PokemonBase base = gen.aleatorio(zona.getTipos(), nivel, RAND);
                PokemonLuchador salvaje = new PokemonLuchador(base, nivel);
                System.out.println("¡Un " + salvaje.getNombre() + " salvaje (Nivel " + nivel + ") ha aparecido!");
                Combate.combateSalvaje(jugador, jugador.getPokemonActivo(), salvaje, sc);
            }

            if (!jugador.equipoVM()) {
                System.out.println("\nTe has quedado sin Pokémon en pie. Despiertas en "
                        + zona.getPuebloCercano().getNombre() + ".");
                jugador.curarEquipoTotal();
                return zona.getPuebloCercano();
            }
            // Tras el combate regresa al mismo punto del mapa y continúa explorando.
            return zona.getUbicacion();
        }

        // Esc para salir del mapa: se conserva el menú tradicional de la ruta.
        while (true) {
            List<Mapa.Opcion> opciones = new ArrayList<>();
            opciones.add(new Mapa.Opcion("Seguir explorando por la ruta", zona::getUbicacion));
            if (zona.getSiguiente() != null) {
                Ubicacion siguiente = zona.getSiguiente();
                opciones.add(new Mapa.Opcion("Ir a " + siguiente.getNombre(), () -> siguiente));
            }
            Ubicacion anterior = zona.getAnterior();
            opciones.add(new Mapa.Opcion("Volver a " + anterior.getNombre(), () -> anterior));
            opciones.add(new Mapa.Opcion("Menú (mochila, MT, objetos, volar, guardar)",
                    () -> Menu.mostrarmenu(sc, jugador)));

            System.out.println("\n¿Qué quieres hacer ahora?");
            Ubicacion destino = Mapa.elegir(sc, opciones);
            if (destino != null) {
                return destino;
            }
        }
    }
}
