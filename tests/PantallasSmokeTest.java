package Proyecto;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/** Ejecutar con -ea. El instalador comprueba también la navegación con una ventana real. */
public class PantallasSmokeTest {
    private static void efectos() {
        for(var efecto:Pantallas.Efecto.values()){
            BufferedImage origen=new BufferedImage(361,203,BufferedImage.TYPE_INT_RGB);
            for(double t:new double[]{0,.25,.5,.75,1}){
                BufferedImage salida=new BufferedImage(361,203,BufferedImage.TYPE_INT_RGB);
                Graphics2D g=salida.createGraphics();
                g.setColor(Color.WHITE);
                g.fillRect(0,0,361,203);
                Pantallas.pintar(g,origen,361,203,t,efecto);
                g.dispose();
                for(int y=0;y<203;y++)for(int x=0;x<361;x++){
                    if(t==0) assert salida.getRGB(x,y)==Color.BLACK.getRGB();
                    if(t==1) assert salida.getRGB(x,y)==Color.WHITE.getRGB();
                }
                if(t==.5) {
                    int y=efecto==Pantallas.Efecto.CIERRE ? 10 : 100;
                    assert salida.getRGB(100,y)!=Color.BLACK.getRGB() : efecto;
                }
            }
        }
    }

    private static void ataques() {
        for(int tipo=0;tipo<4;tipo++) for(int lado:new int[]{1,-1}) {
            int ox=160-100*lado, dx=160+100*lado;
            for(double t:new double[]{0,.70,.78,1}) {
                BufferedImage img=new BufferedImage(320,180,BufferedImage.TYPE_INT_ARGB);
                Graphics2D g=img.createGraphics();
                SpriteCollabUI.pintarGolpe(g,Color.ORANGE,ox,125,dx,55,t,2,tipo==1,tipo==2,tipo==3);
                g.dispose();
                Rectangle limites=SpriteCollabUI.limites(img,320,180,0);
                if(t==0 || t==1) assert limites==null;
                else assert limites!=null && limites.contains(dx,55) : "El golpe no alcanza al objetivo";
            }
        }
    }

    private static void pc(PokemonLuchador a,PokemonLuchador b) {
        List<PokemonLuchador> equipo=new ArrayList<>(List.of(a,b)), pc=new ArrayList<>();
        assert SpriteCollabUI.transferir(equipo,pc,a,false);
        assert !SpriteCollabUI.transferir(equipo,pc,b,false);
        assert SpriteCollabUI.transferir(equipo,pc,a,true);
        assert pc.isEmpty() && equipo.size()==2;
        equipo.addAll(List.of(a,b,a,b));
        pc.add(b);
        assert !SpriteCollabUI.transferir(equipo,pc,b,true);
    }

    private static void cerrarVista(JFrame f,String titulo) {
        SwingUtilities.invokeLater(()->{
            assert f==Pantallas.ventana() && f.isShowing() && f.getTitle().contains(titulo);
            for(Window w:Window.getWindows()) assert !w.isShowing() || w==f;
            f.dispatchEvent(new WindowEvent(f,WindowEvent.WINDOW_CLOSING));
        });
    }

    public static void main(String[] args) throws Exception {
        efectos();
        ataques();
        var base=new PokemonBase("Prueba","Normal",null,45,45,45,45,0,null,List.of());
        var a=new PokemonLuchador(base,5,0);
        var b=new PokemonLuchador(base,6,0);
        pc(a,b);
        if (!GraphicsEnvironment.isHeadless()) {
            try {
                SwingUtilities.invokeAndWait(()->{
                    var mapa=new JPanel();
                    JFrame f=Pantallas.mostrar("Mapa",mapa,null,Pantallas.Efecto.FUNDIDO);
                    Rectangle medidas=f.getBounds();
                    cerrarVista(f,"Menú");
                    assert UIJuego.elegir("Menú","Prueba","Uno","Dos")==-1;
                    assert f.getContentPane()==mapa;
                    cerrarVista(f,"PC");
                    SpriteCollabUI.gestionarPC(new ArrayList<>(List.of(a)),new ArrayList<>(List.of(b)));
                    assert f.getContentPane()==mapa && f.getBounds().equals(medidas);
                    SpriteCollabUI.refrescarCombate(a,b);
                    assert f==Pantallas.ventana() && f.getTitle().contains("Combate");
                    assert f.getBounds().equals(medidas);
                    SpriteCollabUI.cerrarCombate();
                });
            } finally { Pantallas.cerrar(); }
        }
        System.out.println("OK: transiciones, PC y navegación. Modo gráfico "+!GraphicsEnvironment.isHeadless());
    }
}
