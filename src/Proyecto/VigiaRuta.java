package Proyecto;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Puestos fijos de los entrenadores. El movimiento de la escena pertenece al lienzo. */
record VigiaRuta(String id, int x, int y, int dx, int dy, int estilo, String nombre) {
    static final int ALCANCE = 6;
    private static final BufferedImage[][][] POSES = new BufferedImage[3][4][3];

    static List<VigiaRuta> colocar(MundoContinuo mundo) {
        List<VigiaRuta> puestos = new ArrayList<>();
        for (var t : mundo.tramos) {
            if (!t.ruta()) continue;
            String[] clases = Mapa.zonaDe(t.lugar()).getEntrenadores();
            if (clases == null || clases.length == 0) continue;
            int ancho = t.datos().ancho, alto = t.datos().alto;
            int sectores = Math.max(1, ancho / MapasRegion2D.ANCHO_REGION);
            for (int i=0; i<sectores; i++) {
                int oeste = t.x()+i*ancho/sectores, este = t.x()+(i+1)*ancho/sectores;
                int centro = (oeste+este)/2, medio = t.y()+alto/2;
                for (int tipo=0; tipo<3; tipo++) {
                    int cx = tipo==0 ? oeste+6 : tipo==1 ? este-7 : centro;
                    int cy = tipo==2 ? t.y()+alto/3 : medio;
                    int indice = i*3+tipo;
                    String id = mundo.red+"/"+t.id()+"/"+indice;
                    int n = Math.floorMod(id.hashCode(), Npc.getNombres().size());
                    String nombre = clases[indice%clases.length]+" "+Npc.getNombres().get(n);
                    // Busca un lateral libre sin ocupar la intersección ni la otra banda del camino.
                    buscar:
                    for (int offset : new int[]{0,-1,1,-2,2,-3,3}) {
                        for (int d=4; d>=2; d--) for (int signo : new int[]{1,-1}) {
                            int dx = tipo==2 ? signo : 0;
                            int dy = tipo==0 ? signo : tipo==1 ? -signo : 0;
                            int x = cx-d*dx+(dy!=0 ? offset : 0);
                            int y = cy-d*dy+(dx!=0 ? offset : 0);
                            if (mundo.en(x,y)!=t || mundo.hierbaDeRuta(x,y)) continue;
                            if (puestos.stream().anyMatch(v -> Math.abs(v.x-x)+Math.abs(v.y-y)<=ALCANCE)) continue;
                            VigiaRuta v = new VigiaRuta(id,x,y,dx,dy,tipo,nombre);
                            if (!libre(mundo,t,x,y) || v.distancia(mundo,x+dx*(d+1),y+dy*(d+1))==0) continue;
                            puestos.add(v);
                            break buscar;
                        }
                    }
                }
            }
        }
        return List.copyOf(puestos);
    }

    private static boolean libre(MundoContinuo mundo,MundoContinuo.Tramo t,int x,int y) {
        return mundo.en(x,y)==t && mundo.puedePisar(x,y,false) && mundo.eventoEn(x,y)==null;
    }

    // Solo se dispara al entrar. Rechazar permite seguir andando sin repetir el reto.
    int detectar(MundoContinuo mundo,Jugador jugador,int antesX,int antesY,int px,int py) {
        int d=distancia(mundo,px,py);
        return d>0 && !jugador.vencido(id) && distancia(mundo,antesX,antesY)==0 ? d : 0;
    }

    int distancia(MundoContinuo mundo,int px,int py) {
        int d=(px-x)*dx+(py-y)*dy;
        if (d<1 || d>ALCANCE || x+dx*d!=px || y+dy*d!=py) return 0;
        var t=mundo.en(x,y);
        for (int i=1;i<=d;i++)
            if (!libre(mundo,t,x+dx*i,y+dy*i)) return 0;
        return d;
    }

    private BufferedImage pose(int paso) {
        int dir = dx<0 ? SpriteJugador2D.IZQUIERDA : dx>0 ? SpriteJugador2D.DERECHA
                : dy<0 ? SpriteJugador2D.ESPALDA : SpriteJugador2D.FRENTE;
        if (POSES[estilo][dir][paso]!=null) return POSES[estilo][dir][paso];
        var genero = estilo==1 ? Jugador.Genero.MUJER : Jugador.Genero.HOMBRE;
        BufferedImage base=EntrenadorRegion2D.fotograma(genero,dir,paso);
        BufferedImage img=new BufferedImage(base.getWidth(),base.getHeight(),BufferedImage.TYPE_INT_ARGB);
        for (int y=0;y<img.getHeight();y++) for (int x=0;x<img.getWidth();x++) {
            int color=base.getRGB(x,y);
            int tono=switch(color & 0xffffff) {
                case 0x9c2547,0x4b317d -> estilo==0 ? 0x185642 : estilo==1 ? 0x924215 : 0x244475;
                case 0xe84149,0x8856cf -> estilo==0 ? 0x229960 : estilo==1 ? 0xf0a029 : 0x2889af;
                case 0xff8261,0xc59bff -> estilo==0 ? 0x78df84 : estilo==1 ? 0xffe491 : 0x7fdef4;
                case 0x2862a2,0xe54465 -> estilo==0 ? 0xca7530 : estilo==1 ? 0x277562 : 0x765198;
                case 0x54a6d7,0xff9086 -> estilo==0 ? 0xffc763 : estilo==1 ? 0x63cda2 : 0xc499dd;
                default -> color;
            };
            img.setRGB(x,y,color==0 ? 0 : tono|0xff000000);
        }
        return POSES[estilo][dir][paso]=img;
    }

    void pintar(Graphics2D g,int tam,double avance,boolean alerta) {
        int px=(int)Math.round((x+dx*avance)*tam), py=(int)Math.round((y+dy*avance)*tam);
        int paso=avance==Math.floor(avance) ? 0 : 1+((int)avance%2);
        g.setColor(new Color(30,55,49,80));
        g.fillOval(px+tam/6,py+tam*4/5,tam*2/3,tam/4);
        g.drawImage(pose(paso),px,py-tam/2,tam,tam*3/2,null);
        if (alerta) {
            int u=Math.max(1,tam/16), centro=px+tam/2, arriba=py-tam/2-14*u;
            g.setColor(new Color(0x232039));
            g.fillRoundRect(centro-6*u,arriba,12*u,13*u,5*u,5*u);
            g.setColor(Color.WHITE);
            g.fillRoundRect(centro-5*u,arriba+u,10*u,11*u,4*u,4*u);
            g.setColor(new Color(0xd72e42));
            g.fillRect(centro-u,arriba+2*u,2*u,5*u);
            g.fillRect(centro-u,arriba+9*u,2*u,2*u);
        }
    }
}
