package Proyecto;

import java.awt.Point;
import java.util.Random;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** La reserva usa un pase por jugador y conserva la posición de regreso en Villaverde. */
final class ZonaSafari {
    static final String ENTRADA="SAFARI", SALIDA="SALIR_SAFARI";
    static final int PRECIO=500, MINUTOS=20;
    static final long DURACION=TimeUnit.MINUTES.toMillis(MINUTOS);
    private static final Random AZAR=new Random();

    private ZonaSafari(){}

    static String reloj(long restante){
        long segundos=(Math.max(0,restante)+999)/1000;
        return String.format(java.util.Locale.ROOT,"%02d:%02d",segundos/60,segundos%60);
    }

    enum Habitat {
        BOSQUE("Bosque",Set.of("Grass","Bug","Flying")),
        LAGUNA("Laguna",Set.of("Water","Electric","Poison")),
        PRADERA("Pradera",Set.of("Normal","Ground","Fire"));
        final String nombre;
        final Set<String> tipos;
        Habitat(String nombre,Set<String> tipos){this.nombre=nombre;this.tipos=tipos;}
    }

    static Habitat habitat(int x){
        return x<24 ? Habitat.BOSQUE : x<48 ? Habitat.LAGUNA : Habitat.PRADERA;
    }

    static PokemonLuchador crearSalvaje(PokemonBase base,int nivel,Random azar){
        int[] ivs=new int[6];
        int perfecto=azar.nextInt(ivs.length);
        for(int i=0;i<ivs.length;i++) ivs[i]=i==perfecto ? 31 : azar.nextInt(32);
        return new PokemonLuchador(base,nivel,ivs,GeneticaPokemon.sexoAleatorio(base));
    }

    static void visitar(Scanner sc,Jugador jugador){
        if(!UIJuego.disponible())return;
        if(!jugador.equipoVM()){
            UIJuego.mensaje("Zona Safari","Recupera tu equipo antes de entrar.");
            return;
        }
        long restante=jugador.tiempoSafari(System.currentTimeMillis());
        if(restante==0){
            if(jugador.getDinero()<PRECIO){
                UIJuego.mensaje("Zona Safari","La entrada cuesta "+PRECIO+" €. Tienes "+jugador.getDinero()+" €.");
                return;
            }
            if(!UIJuego.confirmar("Zona Safari","¿Pagar "+PRECIO+" € por "+MINUTOS+" minutos reales?\n"
                    +"El tiempo sigue corriendo durante los combates y al salir.\n"
                    +"Cada Pokémon tiene al menos un IV de 31.\n"
                    +"Usa tus propias Poké Balls. Saldo actual: "+jugador.getDinero()+" €."))return;
        }
        MundoContinuo reserva=MundoContinuo.safari(jugador.getGeneracion());
        // Un pase que vence mientras se prepara el mapa nunca implica un cargo sin confirmar.
        long ahora=System.currentTimeMillis();
        if(restante==0 && !jugador.comprarSafari(ahora))return;
        Point inicio=new Point(reserva.ancho/2,reserva.alto-3);
        while(jugador.tiempoSafari(System.currentTimeMillis())>0){
            var paso=ExploradorMapa.explorarDesde(jugador,reserva,inicio);
            if(jugador.tiempoSafari(System.currentTimeMillis())==0)break;
            if(!paso.huboEncuentro())return;
            inicio=new Point(paso.x(),paso.y());
            var activo=jugador.getPokemonActivo();
            int nivel=Math.max(2,Math.min(100,activo.getNivel()+AZAR.nextInt(5)-2));
            PokemonBase base=jugador.getGeneracion().aleatorio(habitat(inicio.x).tipos,nivel,AZAR);
            if(jugador.tiempoSafari(System.currentTimeMillis())==0)break;
            Combate.combateSalvaje(jugador,activo,crearSalvaje(base,nivel,AZAR),sc);
            if(!jugador.equipoVM()){
                jugador.curarEquipoTotal();
                UIJuego.mensaje("Zona Safari","Tu equipo se ha debilitado. Regresas a Villaverde.");
                return;
            }
        }
        UIJuego.mensaje("Zona Safari","Se ha agotado el tiempo. Regresas a la entrada de Villaverde.");
    }
}
