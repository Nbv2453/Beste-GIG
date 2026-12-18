package de.hugosmp.hub.ui;

import de.hugosmp.hub.HubTheme;
import de.hugosmp.hub.feature.DropGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Menü für den Drop-Schutz: Inventar-Item anklicken = schützen / nicht mehr schützen. */
public class DropGuardScreen extends Screen {
    private static final int[] WINDOWS = {250, 400, 600, 800};
    private final Screen parent;
    private int x, y, w = 400, h = 232;

    public DropGuardScreen(Screen parent) { super(Component.literal("Drop-Schutz")); this.parent = parent; }

    @Override protected void init() { x = (width - w) / 2; y = (height - h) / 2; }

    private int slotX(int c) { return x + 16 + c * 18; }
    private int slotY(int r) { return y + 84 + r * 18; }

    /** Inventar-Slot für Gitterposition: 3 Reihen Rucksack, dann Hotbar. */
    private static ItemStack stackAt(int row, int col) {
        var p = Minecraft.getInstance().player;
        if (p == null) return ItemStack.EMPTY;
        int idx = row == 3 ? col : 9 + row * 9 + col;
        return p.getInventory().getItem(idx);
    }

    private List<Item> protectedItems() {
        List<Item> l = new ArrayList<>();
        for (String id : DropGuard.C.items)
            for (Item it : BuiltInRegistries.ITEM) if (BuiltInRegistries.ITEM.getKey(it).toString().equals(id)) { l.add(it); break; }
        return l;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        HubTheme t = HubTheme.I;
        g.fill(0, 0, width, height, 0x88000000);
        UiKit.gradientPanel(g, x, y, x + w, y + h, 10, HubTheme.argb(t.colorLeft, t.panelAlpha), HubTheme.argb(t.colorRight, t.panelAlpha));
        UiKit.roundBorder(g, x, y, x + w, y + h, 10, 0xFF7C8AA5);

        UiKit.roundBox(g, x + 12, y + 10, x + 40, y + 38, 8, in(mx, my, x + 12, y + 10, 28, 28) ? 0x66FFFFFF : 0x55000000, 0xFF7C8AA5);
        g.drawCenteredString(font, "<", x + 26, y + 20, 0xFFFFFFFF);
        g.drawString(font, "Drop-Schutz", x + 52, y + 20, 0xFFFFFFFF, true);
        UiKit.roundBox(g, x + w - 40, y + 10, x + w - 12, y + 38, 8, in(mx, my, x + w - 40, y + 10, 28, 28) ? 0x66FFFFFF : 0x55000000, 0xFF7C8AA5);
        g.drawCenteredString(font, "x", x + w - 26, y + 20, 0xFFFFFFFF);
        g.fill(x + 6, y + 46, x + w - 6, y + 47, 0x55FFFFFF);

        // Links: Inventar
        g.drawString(font, "Dein Inventar – Item anklicken", x + 16, y + 56, 0xFFB8C0D0, false);
        g.drawString(font, "grüner Rahmen = geschützt", x + 16, y + 68, 0xFF6BE675, false);
        ItemStack hover = ItemStack.EMPTY;
        for (int r = 0; r < 4; r++) for (int c = 0; c < 9; c++) {
            int sx = slotX(c), sy = slotY(r) + (r == 3 ? 4 : 0);
            ItemStack st = stackAt(r, c);
            boolean hov = in(mx, my, sx, sy, 18, 18);
            UiKit.roundFill(g, sx, sy, sx + 18, sy + 18, 4, hov ? 0x66FFFFFF : 0x44000000);
            if (!st.isEmpty()) {
                g.renderItem(st, sx + 1, sy + 1);
                if (DropGuard.C.items.contains(DropGuard.idOf(st))) UiKit.roundBorder(g, sx, sy, sx + 18, sy + 18, 4, 0xFF6BE675);
                if (hov) hover = st;
            }
        }

        // Rechts: Schalter
        int rx = x + 200;
        row(g, rx, y + 60, "Drop-Schutz aktiv", DropGuard.C.enabled);
        row(g, rx, y + 86, "Doppelklick zum Droppen", DropGuard.C.doubleTap);
        g.drawString(font, "Zeitfenster", rx, y + 118, 0xFFFFFFFF, false);
        int bx = rx + 100, by = y + 112;
        UiKit.roundBox(g, bx, by, bx + 90, by + 20, 6, in(mx, my, bx, by, 90, 20) ? 0x66FFFFFF : 0x66000000, 0xFF55607A);
        g.drawCenteredString(font, DropGuard.C.windowMs + " ms", bx + 45, by + 6, 0xFFFFFFFF);
        g.drawWordWrap(font, Component.literal("Doppelklick: zweimal schnell Q drücken, dann wird gedroppt."), rx, y + 142, 190, 0xFF9AA4B8);

        // Unten: geschützte Items
        g.drawString(font, "Geschützt (anklicken = entfernen):", x + 16, y + 168, 0xFFB8C0D0, false);
        List<Item> prot = protectedItems();
        if (prot.isEmpty()) g.drawString(font, "noch nichts", x + 16, y + 186, 0xFF8A93A8, false);
        for (int i = 0; i < prot.size() && i < 36; i++) {
            int sx = x + 16 + (i % 18) * 20, sy = y + 182 + (i / 18) * 20;
            boolean hov = in(mx, my, sx, sy, 18, 18);
            UiKit.roundFill(g, sx, sy, sx + 18, sy + 18, 4, hov ? 0x66FF6B7A : 0x44000000);
            g.renderItem(new ItemStack(prot.get(i)), sx + 1, sy + 1);
        }
        if (!hover.isEmpty()) g.drawString(font, UiKit.fit(font, hover.getHoverName().getString(), 170), x + 200, y + h - 14, 0xFFFFFFFF, false);
        super.render(g, mx, my, dt);
    }

    private void row(GuiGraphics g, int rx, int ry, String label, boolean on) {
        g.drawString(font, label, rx, ry + 3, 0xFFFFFFFF, false);
        UiKit.toggle(g, rx + 150, ry, 34, 16, on, true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        UiKit.click();
        if (in(mx, my, x + 12, y + 10, 28, 28)) { onClose(); return true; }
        if (in(mx, my, x + w - 40, y + 10, 28, 28)) { minecraft.setScreen(null); return true; }
        int rx = x + 200;
        if (in(mx, my, rx + 150, y + 60, 34, 16)) { DropGuard.C.enabled = !DropGuard.C.enabled; DropGuard.save(); return true; }
        if (in(mx, my, rx + 150, y + 86, 34, 16)) { DropGuard.C.doubleTap = !DropGuard.C.doubleTap; DropGuard.save(); return true; }
        if (in(mx, my, rx + 100, y + 112, 90, 20)) {
            int idx = 0;
            for (int i = 0; i < WINDOWS.length; i++) if (WINDOWS[i] == DropGuard.C.windowMs) idx = i;
            DropGuard.C.windowMs = WINDOWS[(idx + 1) % WINDOWS.length]; DropGuard.save(); return true;
        }
        for (int r = 0; r < 4; r++) for (int c = 0; c < 9; c++) {
            if (in(mx, my, slotX(c), slotY(r) + (r == 3 ? 4 : 0), 18, 18)) { DropGuard.toggleItem(stackAt(r, c)); return true; }
        }
        List<Item> prot = protectedItems();
        for (int i = 0; i < prot.size() && i < 36; i++) {
            if (in(mx, my, x + 16 + (i % 18) * 20, y + 182 + (i / 18) * 20, 18, 18)) { DropGuard.toggleItem(new ItemStack(prot.get(i))); return true; }
        }
        return super.mouseClicked(e, dbl);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    private static boolean in(double mx, double my, int rx, int ry, int rw, int rh) { return mx >= rx && mx < rx + rw && my >= ry && my < ry + rh; }
}
