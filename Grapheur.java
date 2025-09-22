import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.text.DecimalFormat;

public class Grapheur extends JFrame {
    public Grapheur(){
        super("Grapheur – Base");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    }

    // Viewport immuable
    static final class Viewport {
        final double xMin, xMax, yMin, yMax;
        Viewport(double xMin, double xMax, double yMin, double yMax) {
            this.xMin = xMin; this.xMax = xMax; this.yMin = yMin; this.yMax = yMax;
        }
    }

    public void init(){
        setLayout(new BorderLayout());
        Viewport vp = new Viewport(-30, 30, -100, 1000);
        add(new PlotPanel(vp), BorderLayout.CENTER);
        setSize(900, 560);
        setLocationByPlatform(true);
        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
            new Grapheur().init();
        });
    }

    static class PlotPanel extends JPanel {
        private Viewport vp;
        private static final DecimalFormat DF = new DecimalFormat("0.###");

        PlotPanel(Viewport vp){
            this.vp = vp;
            setBackground(Color.white);
            setBorder(new LineBorder(new Color(220,220,220)));

            // --- Zoom à la molette (centré sur le pointeur) ---
            addMouseWheelListener(e -> {
                double factor = (e.getPreciseWheelRotation() < 0) ? 0.9 : 1.1; // in / out
                zoomAt(e.getPoint(), factor);
            });
        }

        int X(double x){ return (int)Math.round( (x - vp.xMin) * getWidth()  / (vp.xMax - vp.xMin) ); }
        int Y(double y){ return (int)Math.round( getHeight() - (y - vp.yMin) * getHeight() / (vp.yMax - vp.yMin) ); }
        double invX(int X){ return vp.xMin + X * (vp.xMax - vp.xMin) / (double)getWidth(); }     // <-- NEW
        double invY(int Y){ return vp.yMin + (getHeight() - Y) * (vp.yMax - vp.yMin) / (double)getHeight(); } // <-- NEW


        private void zoomAt(Point p, double factor){
            double cx = invX(p.x), cy = invY(p.y);
            double nxMin = cx + (vp.xMin - cx) * factor;
            double nxMax = cx + (vp.xMax - cx) * factor;
            double nyMin = cy + (vp.yMin - cy) * factor;
            double nyMax = cy + (vp.yMax - cy) * factor;

            if (nxMax - nxMin < 1e-9 || nyMax - nyMin < 1e-9) return;

            vp = new Viewport(nxMin, nxMax, nyMin, nyMax);
            repaint();
        }

        @Override protected void paintComponent(Graphics g0){
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D)g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // Pas "jolis" pour grille & labels
            double stepX = niceStep((vp.xMax - vp.xMin)/10.0);
            double stepY = niceStep((vp.yMax - vp.yMin)/10.0);

            // Grille
            g.setColor(new Color(240,240,240));
            for(double x = Math.floor(vp.xMin/stepX)*stepX; x <= vp.xMax; x += stepX) g.drawLine(X(x), 0, X(x), getHeight());
            for(double y = Math.floor(vp.yMin/stepY)*stepY; y <= vp.yMax; y += stepY) g.drawLine(0, Y(y), getWidth(), Y(y));

            // Axes (gris)
            g.setColor(new Color(170,170,170));
            boolean showYaxis = (vp.xMin <= 0 && vp.xMax >= 0);
            boolean showXaxis = (vp.yMin <= 0 && vp.yMax >= 0);
            int axisXpix = showYaxis ? X(0) : 40;
            int axisYpix = showXaxis ? Y(0) : getHeight() - 20;
            if (showYaxis) g.drawLine(axisXpix, 0, axisXpix, getHeight());
            if (showXaxis) g.drawLine(0, axisYpix, getWidth(), axisYpix);

            // Graduations + chiffres sur X
            g.setColor(new Color(120,120,120));
            for(double x = Math.floor(vp.xMin/stepX)*stepX; x <= vp.xMax; x += stepX){
                int sx = X(x);
                g.drawLine(sx, axisYpix-3, sx, axisYpix+3);
                String s = DF.format(x);
                int w = g.getFontMetrics().stringWidth(s);
                int yText = axisYpix + 16;
                if (yText < 12) yText = 12;
                g.drawString(s, sx - w/2, yText);
            }

            // Graduations + chiffres sur Y
            for(double y = Math.floor(vp.yMin/stepY)*stepY; y <= vp.yMax; y += stepY){
                int sy = Y(y);
                g.drawLine(axisXpix-3, sy, axisXpix+3, sy);
                String s = DF.format(y);
                g.drawString(s, axisXpix + 6, sy + g.getFontMetrics().getAscent()/2 - 2);
            }

            // Courbe
            g.setColor(new Color(220,20,60));
            drawFunction(g, x -> x*x);
            g.drawString("y = x^2  (molette = zoom)", 12, 18);
        }

        interface F { double f(double x); }

        private void drawFunction(Graphics2D g, F f){
            int w = getWidth();
            boolean hasPrev = false; int pxPrev = 0, pyPrev = 0;
            for (int px = 0; px < w; px++){
                double x = vp.xMin + px * (vp.xMax - vp.xMin) / (double) (w - 1);
                double y = f.f(x);
                if (Double.isNaN(y) || Double.isInfinite(y)) { hasPrev = false; continue; }
                int py = Y(y);
                if (hasPrev && Math.abs(py - pyPrev) < getHeight()) g.drawLine(pxPrev, pyPrev, px, py);
                hasPrev = true; pxPrev = px; pyPrev = py;
            }
        }

        private static double niceStep(double raw){
            double exp = Math.pow(10, Math.floor(Math.log10(raw)));
            double f = raw/exp;
            double nf = (f < 1.5) ? 1 : (f < 3) ? 2 : (f < 7) ? 5 : 10;
            return nf * exp;
        }
    }
}
