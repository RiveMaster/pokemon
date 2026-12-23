package Proyecto;

import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.Scanner;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

/** La secuencia pertenece al panel de esta visita, nunca al teclado global. */
final class MenuTrucos {
    static final int CODIGO = 777999222;
    private static final String TITULO = "Cheat Menu · Trucos";
    private static final String[] OPCIONES = {"Añadir dinero", "Añadir Pokémon", "Añadir MT",
            "Añadir objeto", "Desbloquear generaciones", "Salir", "Todas las megapiedras", "Banda Dinamax"};

    private MenuTrucos() {}

    static void instalar(JComponent sala, String evento, Runnable abrir) {
        if (!"CASA_MAMA".equals(evento)) return;
        String codigo = Integer.toString(CODIGO);
        StringBuilder entrada = new StringBuilder();
        for (int n=0; n<=9; n++) {
            int cifra=n;
            java.awt.event.ActionListener pulsar = e -> {
                entrada.append(cifra);
                if (entrada.length()>codigo.length()) entrada.deleteCharAt(0);
                if (codigo.contentEquals(entrada)) {
                    entrada.setLength(0);
                    abrir.run();
                }
            };
            for (int base : new int[]{KeyEvent.VK_0,KeyEvent.VK_NUMPAD0}) {
                sala.registerKeyboardAction(pulsar,KeyStroke.getKeyStroke(base+n,0),
                        JComponent.WHEN_IN_FOCUSED_WINDOW);
            }
        }
        sala.addFocusListener(new java.awt.event.FocusAdapter(){
            @Override public void focusLost(java.awt.event.FocusEvent e){entrada.setLength(0);}
        });
    }

    static void abrir(Scanner sc, Jugador jugador) {
        if (!UIJuego.disponible()) {
            for(int i=0;i<OPCIONES.length;i++) System.out.println((i+1)+". "+OPCIONES[i]);
            Integer opcion=numero(sc,"Elige una opción",OPCIONES.length);
            if(opcion!=null) aplicar(sc,jugador,opcion);
            return;
        }
        while(true){
            int opcion=UIJuego.elegir(TITULO,"Saldo actual · "+jugador.getDinero()+" €",OPCIONES)+1;
            if(opcion==0 || opcion==6) return;
            aplicar(sc,jugador,opcion);
        }
    }

    private static String texto(Scanner sc,String pregunta){
        if(UIJuego.disponible()) return UIJuego.pedirTexto(TITULO,pregunta,"");
        System.out.println(pregunta);
        return sc.hasNextLine() ? sc.nextLine().trim() : null;
    }

    private static Integer numero(Scanner sc,String pregunta,int max){
        String valor=texto(sc,pregunta);
        if(valor==null) return null;
        try{
            int n=Integer.parseInt(valor);
            if(n>=1 && n<=max) return n;
        }catch(NumberFormatException ignorada){ /* Se muestra el rango válido debajo. */ }
        UIJuego.mensaje(TITULO,"Introduce un número entre 1 y "+max+".");
        return null;
    }

    private static void aplicar(Scanner sc,Jugador jugador,int opcion){
        switch(opcion){
            case 1 -> {
                if(jugador.getDinero()==Integer.MAX_VALUE){
                    UIJuego.mensaje(TITULO,"Ya tienes el saldo máximo.");
                    return;
                }
                Integer cantidad=numero(sc,"¿Cuánto dinero quieres añadir?",Integer.MAX_VALUE-jugador.getDinero());
                if(cantidad!=null) jugador.agregarDinero(cantidad);
            }
            case 2 -> {
                String nombre=texto(sc,"Nombre del Pokémon");
                if(nombre==null) return;
                PokemonBase base=Pokedex.buscarPorNombre(nombre);
                if(base==null){UIJuego.mensaje(TITULO,"No se encontró ese Pokémon.");return;}
                Integer nivel=numero(sc,"Nivel del Pokémon (1–100)",100);
                if(nivel==null) return;
                boolean shiny;
                if(UIJuego.disponible()){
                    int forma=UIJuego.elegir(TITULO,"Elige la apariencia de "+base.getNombre(),"Normal","Shiny","Cancelar");
                    if(forma<0 || forma==2) return;
                    shiny=forma==1;
                }else shiny="s".equalsIgnoreCase(texto(sc,"¿Shiny? (s/n)"));
                PokemonLuchador creado=new PokemonLuchador(base,nivel,31);
                creado.setShiny(shiny);
                boolean alPC=jugador.equipoLleno();
                jugador.agregarPokemon(creado);
                UIJuego.mensaje(TITULO,creado.getNombre()+(alPC?" enviado al PC.":" añadido al equipo."));
            }
            case 3 -> {
                String nombre=texto(sc,"Nombre del movimiento");
                if(nombre==null) return;
                Movimiento mov=Ataques.buscarPorNombre(nombre);
                if(mov==null){UIJuego.mensaje(TITULO,"No se encontró ese movimiento.");return;}
                jugador.añadirMT(mov.getNombre());
                UIJuego.mensaje(TITULO,"Has recibido la MT de "+mov.getNombre()+".");
            }
            case 4 -> {
                ObjetoEquipable[] objetos=ObjetoEquipable.values();
                ObjetoEquipable objeto;
                if(UIJuego.disponible()){
                    String[] nombres=Arrays.stream(objetos).map(ObjetoEquipable::getNombre).toArray(String[]::new);
                    int indice=UIJuego.elegir(TITULO,"Elige un objeto equipable",nombres);
                    if(indice<0) return;
                    objeto=objetos[indice];
                }else{
                    for(var o:objetos) System.out.println(o.getNombre());
                    String nombre=texto(sc,"Nombre del objeto");
                    if(nombre==null) return;
                    objeto=ObjetoEquipable.buscarPorNombre(nombre);
                    if(objeto==null){System.out.println("Objeto desconocido.");return;}
                }
                jugador.añadirObjetoEquipable(objeto,1);
                UIJuego.mensaje(TITULO,"Has recibido "+objeto.getNombre()+".");
            }
            case 5 -> {
                jugador.desbloquearTodasLasGeneraciones();
                UIJuego.mensaje(TITULO,"Todas las generaciones desbloqueadas.");
            }
            case 7 -> {
                for(String piedra:MegaEvoluciones.todasLasPiedras()) jugador.obtenerMegapiedra(piedra);
                UIJuego.mensaje(TITULO,"Todas las megapiedras añadidas a la mochila.");
            }
            case 8 -> {
                jugador.añadirObjetoClave("Banda Dinamax");
                UIJuego.mensaje(TITULO,"Has recibido la Banda Dinamax.");
            }
        }
    }
}
