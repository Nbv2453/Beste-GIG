package de.hugosmp.hub.ui;

import de.hugosmp.hub.HubTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Allgemeine Item-Auswahl: Suchfeld + Raster aller Items. Klick = hinzufügen / entfernen. */
public class ItemPickerScreen extends Screen {
    private record Entry(Item item, String id, String name) {}
    private static List<Entry> ALL;
    private static Map<String, Item> BY_ID;

    private static void ensure() {
        if (ALL != null) return;
        List<Entry> l = new ArrayList<>(); Map<String, Item> m = new HashMap<>();
        for (Item it : BuiltInRegistries.ITEM) {
            if (it == Items.AIR) continue;
            String id = BuiltInRegistries.ITEM.getKey(it).toString();
            l.add(new Entry(it, id, new ItemStack(it).getHoverName().getString().toLowerCase()));
            m.put(id, it);
        }
        ALL = l; BY_ID = m;
    }

    /** Item zu einer ID wie "minecraft:diamond" (oder null). */
    public static Item byId(String id) { ensure(); return BY_ID.get(id); }

    private static final int COLS = 14, ROWS = 5, CELL = 24;
    private final Screen parent;
    private final String heading;
    private final Supplier<List<String>> selected;
    private final Consumer<String> toggle;
    private EditBox search;
    private List<Entry> results = new ArrayList<>();
    private int scrollRow = 0, x, y, w = 360, h = 250;

    public ItemPickerScreen(String heading, Screen parent, Supplier<List<String>> selected, Consumer<String> toggle) {
        super(Component.literal(heading)); this.heading = heading; this.parent = parent; this.selected = selected; this.toggle = toggle;
    }

    @Override
    protected void init() {
        ensure();
        x = (width - w) / 2; y = (height - h) / 2;
        search = addRenderableWidget(UiKit.box(font, x + 16, y + 52, w - 32, 20, "Suchen"));
        search.setHint(Component.literal("Item suchen (z. B. diamant / diamond)"));
        search.setResponder(v -> { filter(v); scrollRow = 0; });
        setFocused(search);
        filter("");
    }

    private void filter(String q) {
        q = q.toLowerCase().trim();
        results = new ArrayList<>();
        for (Entry e : ALL) if (q.isEmpty() || e.id.contains(q) || e.name.contains(q)) results.add(e);
    }

    private int maxRow() { return Math.max(0, (results.size() + COLS - 1) / COLS - ROWS); }
    private int gx(int c) { return x + 12 + c * CELL; }
    private int gy(int r) { return y + 82 + r * CELL; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        HubTheme t = HubTheme.I;
        g.fill(0, 0, width, height, 0x88000000);
        UiKit.gradientPanel(g, x, y, x + w, y + h, 10, HubTheme.argb(t.colorLeft, t.panelAlpha), HubTheme.argb(t.colorRight, t.panelAlpha));
        UiKit.roundBorder(g, x, y, x + w, y + h, 10, 0xFF7C8AA5);
        UiKit.roundBox(g, x + 12, y + 10, x + 40, y + 38, 8, in(mx, my, x + 12, y + 10, 28, 28) ? 0x66FFFFFF : 0x55000000, 0xFF7C8AA5);
        g.drawCenteredString(font, "<", x + 26, y + 20, 0xFFFFFFFF);
        g.drawString(font, heading, x + 52, y + 20, 0xFFFFFFFF, true);
        g.drawString(font, results.size() + " Treffer", x + w - 16 - font.width(results.size() + " Treffer"), y + 20, 0xFF9AA4B8, false);
        g.fill(x + 6, y + 44, x + w - 6, y + 45, 0x55FFFFFF);
        for (var ch : children()) if (ch instanceof EditBox eb) UiKit.editBg(g, eb);

        List<String> sel = selected.get();
        scrollRow = Math.max(0, Math.min(maxRow(), scrollRow));
        Entry hover = null;
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            int i = (scrollRow + r) * COLS + c;
            if (i >= results.size()) break;
            Entry e = results.get(i);
            int sx = gx(c), sy = gy(r);
            boolean hov = in(mx, my, sx, sy, CELL - 2, CELL - 2);
            UiKit.roundFill(g, sx, sy, sx + CELL - 2, sy + CELL - 2, 4, hov ? 0x66FFFFFF : 0x44000000);
            g.renderItem(new ItemStack(e.item), sx + 3, sy + 3);
            if (sel.contains(e.id)) UiKit.roundBorder(g, sx, sy, sx + CELL - 2, sy + CELL - 2, 4, 0xFF6BE675);
            if (hov) hover = e;
        }
        // Scrollleiste
        if (maxRow() > 0) {
            int th = ROWS * CELL - 2, tx = x + w - 10;
            UiKit.roundFill(g, tx, gy(0), tx + 4, gy(0) + th, 2, 0x44000000);
            int thumb = Math.max(14, th * ROWS / ((results.size() + COLS - 1) / COLS));
            int ty = gy(0) + (int) ((th - thumb) * (scrollRow / (float) maxRow()));
            UiKit.roundFill(g, tx, ty, tx + 4, ty + thumb, 2, HubTheme.argb(t.accent, 220));
        }
        // Auswahl unten
        g.drawString(font, "Ausgewählt (" + sel.size() + ") – anklicken zum Entfernen:", x + 16, y + h - 38, 0xFFB8C0D0, false);
        for (int i = 0; i < sel.size() && i < 16; i++) {
            Item it = byId(sel.get(i));
            if (it == null) continue;
            int sx = x + 16 + i * 20, sy = y + h - 26;
            boolean hov = in(mx, my, sx, sy, 18, 18);
            UiKit.roundFill(g, sx, sy, sx + 18, sy + 18, 4, hov ? 0x66FF6B7A : 0x44000000);
            g.renderItem(new ItemStack(it), sx + 1, sy + 1);
        }
        if (hover != null) g.drawString(font, UiKit.fit(font, new ItemStack(hover.item).getHoverName().getString(), 200), x + w - 16 - 200, y + h - 14, 0xFFFFFFFF, false);
        super.render(g, mx, my, dt);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        UiKit.click();
        if (in(mx, my, x + 12, y + 10, 28, 28)) { onClose(); return true; }
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            int i = (scrollRow + r) * COLS + c;
            if (i < results.size() && in(mx, my, gx(c), gy(r), CELL - 2, CELL - 2)) { toggle.accept(results.get(i).id); return true; }
        }
        List<String> sel = selected.get();
        for (int i = 0; i < sel.size() && i < 16; i++)
            if (in(mx, my, x + 16 + i * 20, y + h - 26, 18, 18)) { toggle.accept(sel.get(i)); return true; }
        return super.mouseClicked(e, dbl);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scrollRow = Math.max(0, Math.min(maxRow(), scrollRow - (int) Math.signum(sy)));
        return true;
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    private static boolean in(double mx, double my, int rx, int ry, int rw, int rh) { return mx >= rx && mx < rx + rw && my >= ry && my < ry + rh; }
}
