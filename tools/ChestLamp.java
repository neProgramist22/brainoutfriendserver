import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;

public class ChestLamp {
    static void sprite(Graphics2D g, int x, int y, int w, int h) {
        Graphics2D p = (Graphics2D)g.create(x,y,w,h);
        p.setComposite(AlphaComposite.Clear);
        p.fillRect(0,0,w,h);
        p.setComposite(AlphaComposite.Src);
        p.translate(w/2,h/2);
        p.scale(h/36.0,h/36.0);
        p.rotate(Math.PI*0.306);
        p.setColor(new Color(0x121811)); p.fillRoundRect(-8,-20,19,43,9,9);
        p.setColor(new Color(0x34412b)); p.fillRoundRect(-7,-19,17,40,8,8);
        p.setColor(new Color(0x596c42)); p.fillRoundRect(-7,-19,14,39,7,7);
        p.setColor(new Color(0x819261)); p.fillRect(-6,-4,1,20);
        p.setColor(new Color(0x26301f)); p.fillRoundRect(-2,6,5,10,4,4);
        p.setColor(new Color(0xadb1a6)); p.fillRect(-2,8,5,5);
        p.setColor(Color.WHITE); p.fillRect(-2,8,5,1);
        int r=10;
        for(int rgb:new int[]{0x161b13,0x829461,0x49583b,0x252b24,0x8c968e,0xe3e9db,0xffffee}){
            p.setColor(new Color(rgb)); p.fillOval(-r,-11-r,2*r,2*r); r--;
        }
        p.dispose();
    }
    public static void main(String[] args) throws Exception {
        BufferedImage page=ImageIO.read(new File(args[0]));
        Graphics2D g=page.createGraphics();
        sprite(g,670,120,59,36);
        sprite(g,731,60,20,7);
        g.dispose();
        ImageIO.write(page,"png",new File(args[1]));
        ImageIO.write(page.getSubimage(670,120,59,36),"png",new File(args[2]));
    }
}
