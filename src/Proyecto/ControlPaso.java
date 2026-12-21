package Proyecto;

import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import javax.swing.*;

/** Un paso por animación, independiente de la repetición del teclado del sistema. */
final class ControlPaso {
    private record Tecla(int codigo,int dx,int dy) {}
    private final List<Tecla> pulsadas=new ArrayList<>();
    private boolean correr;
    private final BiConsumer<Integer,Integer> mover;
    private final BooleanSupplier pausa;

    ControlPaso(JComponent panel,BooleanSupplier pausa,BiConsumer<Integer,Integer> mover){
        this.pausa=pausa;
        this.mover=mover;
        for(Tecla t:List.of(new Tecla(KeyEvent.VK_W,0,-1),new Tecla(KeyEvent.VK_UP,0,-1),
                new Tecla(KeyEvent.VK_S,0,1),new Tecla(KeyEvent.VK_DOWN,0,1),
                new Tecla(KeyEvent.VK_A,-1,0),new Tecla(KeyEvent.VK_LEFT,-1,0),
                new Tecla(KeyEvent.VK_D,1,0),new Tecla(KeyEvent.VK_RIGHT,1,0))){
            for(boolean shift:new boolean[]{false,true}){
                enlazar(panel,t.codigo,shift,false,()->{
                    if(pausa.getAsBoolean()){cancelar();return;}
                    correr=shift;
                    if(!pulsadas.contains(t)){
                        pulsadas.add(t);
                        continuar();
                    }
                });
                enlazar(panel,t.codigo,shift,true,()->{
                    boolean activa=!pulsadas.isEmpty() && pulsadas.get(pulsadas.size()-1)==t;
                    pulsadas.remove(t);
                    if(activa) continuar();
                });
            }
        }
        for(boolean shift:new boolean[]{false,true}){
            enlazar(panel,KeyEvent.VK_SHIFT,shift,false,()->correr=true);
            enlazar(panel,KeyEvent.VK_SHIFT,shift,true,()->correr=false);
        }
        panel.addFocusListener(new FocusAdapter(){
            @Override public void focusLost(FocusEvent e){cancelar();}
        });
    }

    private static void enlazar(JComponent panel,int tecla,boolean shift,boolean soltar,Runnable ejecutar){
        KeyStroke atajo=KeyStroke.getKeyStroke(tecla,shift?InputEvent.SHIFT_DOWN_MASK:0,soltar);
        for(int zona:new int[]{JComponent.WHEN_FOCUSED,JComponent.WHEN_IN_FOCUSED_WINDOW})
            panel.getInputMap(zona).put(atajo,atajo);
        panel.getActionMap().put(atajo,new AbstractAction(){
            @Override public void actionPerformed(ActionEvent e){ejecutar.run();}
        });
    }

    int milisegundos(){return correr?69:138;}

    void continuar(){
        if(pausa.getAsBoolean()){cancelar();return;}
        if(pulsadas.isEmpty())return;
        Tecla t=pulsadas.get(pulsadas.size()-1);
        mover.accept(t.dx,t.dy);
    }

    void cancelar(){pulsadas.clear();correr=false;}
}
