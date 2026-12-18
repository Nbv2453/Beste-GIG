package de.hugosmp.hub.game;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Zeichnet Schachfiguren (Umriss + Füllung, weich geglättet) in beliebiger Größe als ARGB-Bilder.
 * Reines Java ohne Minecraft, damit man es einzeln testen kann. Ergebnis wird pro Größe zwischengespeichert.
 */
public final class ChessPieces {
    private ChessPieces() {}

    private interface Shape { boolean in(double x, double y); }

    private static Shape rect(double x1, double y1, double x2, double y2) { return (x, y) -> x >= x1 && x <= x2 && y >= y1 && y <= y2; }
    private static Shape ell(double cx, double cy, double rx, double ry) {
        return (x, y) -> { double dx = (x - cx) / rx, dy = (y - cy) / ry; return dx * dx + dy * dy <= 1; };
    }
    private static Shape circ(double cx, double cy, double r) { return ell(cx, cy, r, r); }
    /** Trapez, waagerecht mittig bei cx: oben (yt) halbe Breite ht, unten (yb) halbe Breite hb. */
    private static Shape trap(double cx, double yt, double ht, double yb, double hb) {
        return (x, y) -> { if (y < yt || y > yb) return false; double t = (y - yt) / (yb - yt), hw = ht + (hb - ht) * t; return Math.abs(x - cx) <= hw; };
    }
    private static Shape poly(double... p) {
        int n = p.length / 2;
        return (x, y) -> {
            boolean in = false;
            for (int i = 0, j = n - 1; i < n; j = i++) {
                double xi = p[2 * i], yi = p[2 * i + 1], xj = p[2 * j], yj = p[2 * j + 1];
                if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) in = !in;
            }
            return in;
        };
    }

    /** Sockel, den jede Figur hat. */
    private static List<Shape> plinth() {
        List<Shape> l = new ArrayList<>();
        l.add(trap(0.5, 0.74, 0.16, 0.80, 0.22));
        l.add(rect(0.22, 0.80, 0.78, 0.86));
        l.add(ell(0.22, 0.83, 0.03, 0.03)); l.add(ell(0.78, 0.83, 0.03, 0.03));
        return l;
    }

    /** body[0] = Füllung, body[1] = Details (in Umrissfarbe). */
    private static List<Shape>[] design(int type) {
        List<Shape> f = plinth(), d = new ArrayList<>();
        switch (type) {
            case 1 -> { // Bauer
                f.add(circ(0.5, 0.29, 0.125));
                f.add(rect(0.37, 0.39, 0.63, 0.45));
                f.add(trap(0.5, 0.44, 0.09, 0.76, 0.18));
            }
            case 2 -> { // Springer
                f.add(poly(0.27, 0.76, 0.31, 0.56, 0.26, 0.47, 0.19, 0.43, 0.22, 0.34, 0.36, 0.20, 0.42, 0.10,
                        0.50, 0.17, 0.60, 0.22, 0.70, 0.38, 0.76, 0.60, 0.76, 0.76));
                f.add(circ(0.20, 0.40, 0.045));
                d.add(circ(0.40, 0.30, 0.03));
                d.add(circ(0.17, 0.41, 0.018));
            }
            case 3 -> { // Läufer
                f.add(ell(0.5, 0.34, 0.12, 0.17));
                f.add(circ(0.5, 0.13, 0.055));
                f.add(rect(0.35, 0.50, 0.65, 0.57));
                f.add(trap(0.5, 0.56, 0.10, 0.76, 0.17));
                d.add(poly(0.47, 0.24, 0.53, 0.24, 0.60, 0.36, 0.54, 0.38)); // Schlitz
            }
            case 4 -> { // Turm
                f.add(trap(0.5, 0.34, 0.13, 0.76, 0.18));
                f.add(rect(0.26, 0.24, 0.74, 0.35));
                f.add(rect(0.26, 0.14, 0.36, 0.26)); f.add(rect(0.45, 0.14, 0.55, 0.26)); f.add(rect(0.64, 0.14, 0.74, 0.26));
                f.add(rect(0.32, 0.46, 0.68, 0.52));
            }
            case 5 -> { // Dame
                f.add(trap(0.5, 0.40, 0.12, 0.76, 0.19));
                f.add(poly(0.19, 0.44, 0.17, 0.24, 0.32, 0.36, 0.38, 0.20, 0.5, 0.34, 0.62, 0.20, 0.68, 0.36, 0.83, 0.24, 0.81, 0.44));
                f.add(circ(0.17, 0.22, 0.045)); f.add(circ(0.38, 0.17, 0.045)); f.add(circ(0.5, 0.13, 0.045));
                f.add(circ(0.62, 0.17, 0.045)); f.add(circ(0.83, 0.22, 0.045));
                f.add(rect(0.28, 0.44, 0.72, 0.50));
            }
            default -> { // König
                f.add(trap(0.5, 0.40, 0.12, 0.76, 0.19));
                f.add(ell(0.5, 0.40, 0.21, 0.10));
                f.add(rect(0.465, 0.07, 0.535, 0.30));
                f.add(rect(0.40, 0.14, 0.60, 0.21));
                f.add(rect(0.28, 0.47, 0.72, 0.53));
            }
        }
        @SuppressWarnings("unchecked") List<Shape>[] r = new List[]{f, d};
        return r;
    }

    private static final Map<Integer, int[][]> CACHE = new HashMap<>();

    /** Bild einer Figur (1..6, positiv = weiß, negativ = schwarz) mit Kantenlänge size; ARGB, size*size Werte. */
    public static synchronized int[] image(int piece, int size) {
        int[][] set = CACHE.computeIfAbsent(size, s -> new int[13][]);
        int idx = piece + 6;
        if (set[idx] == null) set[idx] = render(Math.abs(piece), piece > 0, size);
        return set[idx];
    }

    private static int[] render(int type, boolean white, int size) {
        final int SS = 3, N = size * SS;
        List<Shape>[] dz = design(type);
        boolean[] fill = new boolean[N * N], det = new boolean[N * N];
        for (int j = 0; j < N; j++) for (int i = 0; i < N; i++) {
            double px = (i + 0.5) / N, py = (j + 0.5) / N;
            boolean in = false;
            for (Shape s : dz[0]) if (s.in(px, py)) { in = true; break; }
            fill[j * N + i] = in;
            boolean dd = false;
            if (in) for (Shape s : dz[1]) if (s.in(px, py)) { dd = true; break; }
            det[j * N + i] = dd;
        }
        // Umriss: Füllung um r Hochauflösungs-Pixel verdicken (zwei getrennte Durchläufe = schnell)
        int r = Math.max(2, Math.round(size / 14f * SS));
        boolean[] tmp = new boolean[N * N], dil = new boolean[N * N];
        for (int j = 0; j < N; j++) for (int i = 0; i < N; i++) {
            boolean v = false;
            for (int k = Math.max(0, i - r); k <= Math.min(N - 1, i + r) && !v; k++) if (fill[j * N + k]) v = true;
            tmp[j * N + i] = v;
        }
        for (int j = 0; j < N; j++) for (int i = 0; i < N; i++) {
            boolean v = false;
            for (int k = Math.max(0, j - r); k <= Math.min(N - 1, j + r) && !v; k++) if (tmp[k * N + i]) v = true;
            dil[j * N + i] = v;
        }
        int outline = white ? 0x3A3A3A : 0x161616;
        int[] out = new int[size * size];
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            int cf = 0, cd = 0, cl = 0;
            for (int sy = 0; sy < SS; sy++) for (int sx = 0; sx < SS; sx++) {
                int k = (y * SS + sy) * N + x * SS + sx;
                if (fill[k]) cf++;
                if (det[k]) cd++;
                if (dil[k]) cl++;
            }
            if (cl == 0) continue;
            int full = SS * SS;
            double aFill = (cf - cd) / (double) full, aLine = (cl - (cf - cd)) / (double) full, a = cl / (double) full;
            // leichte Schattierung: weiß = oben links hell, schwarz = oben links etwas heller
            double t = (x + y) / (2.0 * size);
            int base = white ? mix(0xFFFFFF, 0xCFCFD6, t) : mix(0x5E5E5E, 0x2E2E2E, t);
            int rr = (int) Math.round(((base >> 16 & 255) * aFill + (outline >> 16 & 255) * aLine) / a);
            int gg = (int) Math.round(((base >> 8 & 255) * aFill + (outline >> 8 & 255) * aLine) / a);
            int bb = (int) Math.round(((base & 255) * aFill + (outline & 255) * aLine) / a);
            out[y * size + x] = ((int) Math.round(a * 255) << 24) | (rr << 16) | (gg << 8) | bb;
        }
        return out;
    }

    private static int mix(int c1, int c2, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round((c1 >> 16 & 255) * (1 - t) + (c2 >> 16 & 255) * t);
        int g = (int) Math.round((c1 >> 8 & 255) * (1 - t) + (c2 >> 8 & 255) * t);
        int b = (int) Math.round((c1 & 255) * (1 - t) + (c2 & 255) * t);
        return (r << 16) | (g << 8) | b;
    }
}
