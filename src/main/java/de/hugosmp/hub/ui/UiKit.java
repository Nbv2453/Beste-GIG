package de.hugosmp.hub.ui;

import de.hugosmp.hub.HubTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * Zeichen-Helfer für wirklich runde Ecken. Die Ecken werden geglättet (Anti-Aliasing): Randpixel bekommen
 * je nach Abdeckung des Kreises eine abgestufte Transparenz, dadurch gibt es keine Treppenstufen mehr.
 */
public final class UiKit {
    private UiKit() {}

    private static final Map<Integer, int[][]> FILL = new HashMap<>();
    private static final Map<Integer, int[][]> RING = new HashMap<>();

    /** Abdeckung (0..16) jedes Pixels der oberen linken Ecke für einen Kreis mit Radius r (Mittelpunkt bei (r,r)). */
    private static int[][] cov(int r, boolean ring) {
        Map<Integer, int[][]> cache = ring ? RING : FILL;
        int[][] c = cache.get(r);
        if (c != null) return c;
        c = new int[r][r];
        double inner = (r - 1.0) * (r - 1.0), outer = (double) r * r;
        for (int py = 0; py < r; py++) for (int px = 0; px < r; px++) {
            int n = 0;
            for (int sy = 0; sy < 4; sy++) for (int sx = 0; sx < 4; sx++) {
                double dx = px + (sx + 0.5) / 4 - r, dy = py + (sy + 0.5) / 4 - r, d = dx * dx + dy * dy;
                if (d <= outer && (!ring || d > inner)) n++;
            }
            c[py][px] = n;
        }
        cache.put(r, c);
        return c;
    }

    private static int clampR(int r, int x1, int y1, int x2, int y2) {
        return Math.max(0, Math.min(r, Math.min((x2 - x1) / 2, (y2 - y1) / 2)));
    }

    private static int withAlpha(int color, int cov16) {
        int a = ((color >>> 24) * cov16) / 16;
        return (a << 24) | (color & 0xFFFFFF);
    }

    /** Gefülltes Rechteck mit glatten runden Ecken. */
    public static void roundFill(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int color) {
        if ((color >>> 24) == 0) return;
        r = clampR(r, x1, y1, x2, y2);
        if (r <= 0) { g.fill(x1, y1, x2, y2, color); return; }
        int[][] cv = cov(r, false);
        for (int i = 0; i < r; i++) {
            int first = r;
            for (int j = 0; j < r; j++) if (cv[i][j] == 16) { first = j; break; }
            g.fill(x1 + first, y1 + i, x2 - first, y1 + i + 1, color);
            g.fill(x1 + first, y2 - 1 - i, x2 - first, y2 - i, color);
            for (int j = 0; j < first; j++) {
                if (cv[i][j] == 0) continue;
                int c = withAlpha(color, cv[i][j]);
                g.fill(x1 + j, y1 + i, x1 + j + 1, y1 + i + 1, c);
                g.fill(x2 - 1 - j, y1 + i, x2 - j, y1 + i + 1, c);
                g.fill(x1 + j, y2 - 1 - i, x1 + j + 1, y2 - i, c);
                g.fill(x2 - 1 - j, y2 - 1 - i, x2 - j, y2 - i, c);
            }
        }
        g.fill(x1, y1 + r, x2, y2 - r, color);
    }

    /** 1 Pixel breiter Rahmen mit glatten runden Ecken. */
    public static void roundBorder(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int color) {
        if ((color >>> 24) == 0) return;
        r = clampR(r, x1, y1, x2, y2);
        if (r <= 0) {
            g.fill(x1, y1, x2, y1 + 1, color); g.fill(x1, y2 - 1, x2, y2, color);
            g.fill(x1, y1, x1 + 1, y2, color); g.fill(x2 - 1, y1, x2, y2, color);
            return;
        }
        g.fill(x1 + r, y1, x2 - r, y1 + 1, color);
        g.fill(x1 + r, y2 - 1, x2 - r, y2, color);
        g.fill(x1, y1 + r, x1 + 1, y2 - r, color);
        g.fill(x2 - 1, y1 + r, x2, y2 - r, color);
        int[][] cv = cov(r, true);
        for (int i = 0; i < r; i++) for (int j = 0; j < r; j++) {
            if (cv[i][j] == 0) continue;
            int c = withAlpha(color, cv[i][j]);
            g.fill(x1 + j, y1 + i, x1 + j + 1, y1 + i + 1, c);
            g.fill(x2 - 1 - j, y1 + i, x2 - j, y1 + i + 1, c);
            g.fill(x1 + j, y2 - 1 - i, x1 + j + 1, y2 - i, c);
            g.fill(x2 - 1 - j, y2 - 1 - i, x2 - j, y2 - i, c);
        }
    }

    /** Fläche + Rahmen in einem Aufruf. */
    public static void roundBox(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int fill, int border) {
        roundFill(g, x1, y1, x2, y2, r, fill);
        roundBorder(g, x1, y1, x2, y2, r, border);
    }

    /**
     * Zeichnet die Spalten [from, to) eines abgerundeten Rechtecks mit je eigener Farbe (z. B. für Farbverläufe).
     * In den Eckbereichen wird Spalte für Spalte geglättet.
     */
    public static void strips(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int from, int to, IntUnaryOperator colorAtPx) {
        int wd = x2 - x1;
        r = clampR(r, x1, y1, x2, y2);
        to = Math.min(to, wd);
        int[][] cv = r > 0 ? cov(r, false) : null;
        int px = Math.max(0, from);
        while (px < to) {
            int d = Math.min(px, wd - 1 - px);
            int dn = Math.min(px + 1, wd - 2 - px);
            boolean corner = r > 0 && d < r;
            int col = colorAtPx.applyAsInt(px);
            if (corner) {
                int first = r;
                for (int i = 0; i < r; i++) if (cv[i][d] == 16) { first = i; break; }
                g.fill(x1 + px, y1 + first, x1 + px + 1, y2 - first, col);
                for (int i = 0; i < first; i++) {
                    if (cv[i][d] == 0) continue;
                    int c = withAlpha(col, cv[i][d]);
                    g.fill(x1 + px, y1 + i, x1 + px + 1, y1 + i + 1, c);
                    g.fill(x1 + px, y2 - 1 - i, x1 + px + 1, y2 - i, c);
                }
                px += 1;
            } else if (r > 0 && dn < r || px + 2 > to) {
                g.fill(x1 + px, y1, x1 + px + 1, y2, col);
                px += 1;
            } else {
                g.fill(x1 + px, y1, x1 + px + 2, y2, col);
                px += 2;
            }
        }
    }

    /** Waagerechter Farbverlauf mit runden Ecken (Farben als ARGB). */
    public static void gradientPanel(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int cl, int cr) {
        int wd = Math.max(1, x2 - x1);
        strips(g, x1, y1, x2, y2, r, 0, wd, px -> {
            float t = (float) px / wd;
            int a = (int) (((cl >>> 24) & 255) * (1 - t) + ((cr >>> 24) & 255) * t);
            return (a << 24) | HubTheme.lerp(cl & 0xFFFFFF, cr & 0xFFFFFF, t);
        });
    }

    // ------------------------------------------------------------------ Eingabefelder
    /** Textfeld ohne eckigen Vanilla-Rahmen. Der runde Hintergrund kommt aus {@link #editBg}. (x,y,w,h = gewünschte Gesamtfläche) */
    public static EditBox box(Font font, int x, int y, int w, int h, String name) {
        EditBox b = new EditBox(font, x + 6, y + (h - 9) / 2, Math.max(10, w - 12), 9, Component.literal(name));
        b.setBordered(false);
        return b;
    }

    /** Runder Hintergrund hinter einem mit {@link #box} erzeugten Textfeld. */
    public static void editBg(GuiGraphics g, EditBox b) {
        if (!b.visible) return;
        int x1 = b.getX() - 6, y1 = b.getY() - 5, x2 = b.getX() + b.getWidth() + 6, y2 = b.getY() + b.getHeight() + 5;
        roundFill(g, x1, y1, x2, y2, 6, 0x66000000);
        roundBorder(g, x1, y1, x2, y2, 6, b.isFocused() ? HubTheme.argb(HubTheme.I.accent, 255) : 0xFF55607A);
    }

    // ------------------------------------------------------------------ Schalter + Sound
    /** Kleiner Ein/Aus-Regler (Schieber). enabled=false zeichnet ihn ausgegraut. */
    public static void toggle(GuiGraphics g, int x, int y, int w, int h, boolean on, boolean enabled) {
        int track = !enabled ? 0xFF4A5062 : on ? 0xFF2E9E4F : 0xFFD9505F;
        roundFill(g, x, y, x + w, y + h, h / 2, track);
        int k = h - 4;
        int kx = on ? x + w - k - 2 : x + 2;
        roundFill(g, kx, y + 2, kx + k, y + 2 + k, k / 2, enabled ? 0xFFFFFFFF : 0xFFB0B6C4);
    }

    /** Klick-Geräusch (abschaltbar im Design-Tab). */
    public static void click() {
        if (!HubTheme.I.clickSound) return;
        try {
            net.minecraft.client.Minecraft.getInstance().getSoundManager().play(
                    net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
        } catch (Throwable ignored) { /* Sound ist nur Zierde */ }
    }

    /** Kürzt Text mit "…", bis er in maxPx Pixel passt. */
    public static String fit(Font font, String s, int maxPx) {
        if (font.width(s) <= maxPx) return s;
        while (s.length() > 1 && font.width(s + "…") > maxPx) s = s.substring(0, s.length() - 1);
        return s + "…";
    }
}
