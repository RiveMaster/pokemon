package Proyecto;

import java.io.IOException;
import java.util.Scanner;
import javax.swing.SwingUtilities;
import static Proyecto.InterioresAtlasUsuario.*;

/** Mantiene la lógica de cada localidad y el progreso de la partida fuera del mapa. */
final class VisitaInterior {
    private VisitaInterior() {}

    static Tipo tipo(String evento) {
        return switch (evento) {
            case "CENTRO_POKEMON", "CENTRO_POKÉMON" -> Tipo.CENTRO_POKEMON;
            case "TIENDA" -> Tipo.TIENDA;
            case "CASA", "CASA_MAMA" -> Tipo.CASA;
            case "GIMNASIO" -> Tipo.GIMNASIO;
            default -> null;
        };
    }

    enum Accion { SERVICIO, PC, CURAR, MIRAR }

    static Accion accion(Tipo tipo, String objeto) {
        return switch (tipo) {
            case CENTRO_POKEMON -> switch (objeto) {
                case "MOSTRADOR" -> Accion.SERVICIO;
                case "TERMINAL", "MAQUINA_AZUL" -> Accion.PC;
                case "MAQUINA_CENTRO" -> Accion.CURAR;
                default -> Accion.MIRAR;
            };
            case TIENDA -> Accion.SERVICIO;
            case GIMNASIO -> objeto.equals("MOSTRADOR") ? Accion.SERVICIO : Accion.MIRAR;
            case CASA -> objeto.equals("MESA") ? Accion.SERVICIO : Accion.MIRAR;
        };
    }

    static void entrar(Scanner sc, Jugador jugador, String evento, Runnable servicio) {
        Tipo tipo = tipo(evento);
        if (tipo == null || !UIJuego.disponible()) {
            servicio.run();
            return;
        }
        final Interior sala;
        try {
            sala = generar(tipo, AtlasUsuario16.cargar());
        } catch (IOException | IllegalStateException | IllegalArgumentException fallo) {
            System.err.println("Interior no disponible: " + fallo.getMessage());
            servicio.run();
            return;
        }
        String titulo = switch (tipo) {
            case CENTRO_POKEMON -> "Centro Pokémon";
            case TIENDA -> "Tienda";
            case GIMNASIO -> "Gimnasio";
            case CASA -> evento.equals("CASA_MAMA") ? "Casa de mamá" : "Casa";
        };
        // El combate espera eventos de Swing. Siempre se inicia desde el hilo del juego.
        boolean[] desafio = {false};
        Runnable mostrar = () -> abrirSala(null, sala, titulo, null, (ventana, m) -> {
            switch (accion(tipo, m.sprite())) {
                case PC -> Jugador.menuPC(sc);
                case CURAR -> {
                    jugador.getEquipo().forEach(PokemonLuchador::curarTotal);
                    UIJuego.mensaje(titulo, "Tu equipo ha recuperado todos los PS.");
                }
                case SERVICIO -> {
                    if (tipo == Tipo.GIMNASIO) {
                        desafio[0] = true;
                        ventana.dispose();
                    } else servicio.run();
                }
                case MIRAR -> { /* El panel muestra la descripción. */ }
            }
        });
        try {
            SwingUtilities.invokeAndWait(mostrar);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new IllegalStateException("No se pudo abrir " + titulo, e.getCause());
        }
        if (desafio[0]) servicio.run();
    }
}
