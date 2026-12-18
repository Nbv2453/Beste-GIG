package de.hugosmp.hub.ui;

import de.hugosmp.hub.HubTheme;
import de.hugosmp.hub.feature.ValueMeter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Liste aller gelernten /ah-Preise (Einzelpreis pro Stück). */
public class PriceListScreen extends Screen {
    private static final int ROW = 18;
    private final Screen parent;
    private int x, y, w = 380, h = 250, scroll = 0;

    public PriceListScreen(Screen parent) { super(Component.literal("Preisliste")); this.parent = parent; }
    @Override protected void init() { x = (width - w) / 2; y = (height - h) / 2; }

    private List<String> ids() { return new ArrayList<>(ValueMeter.prices.keySet()); }
    private int rows() { return (h - 100) / ROW; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        HubTheme t = HubTheme.I;
        g.fill(0, 0, width, height, 0x88000000);
        UiKit.gradientPanel(g, x, y, x + w, y + h, 10, HubTheme.argb(t.colorLeft, t.panelAlpha), HubTheme.argb(t.colorRight, t.panelAlpha));
        UiKit.roundBorder(g, x, y, x + w, y + h, 10, 0xFF7C8AA5);
        UiKit.roundBox(g, x + 12, y + 10, x + 40, y + 38, 8, in(mx, my, x + 12, y + 10, 28, 28) ? 0x66FFFFFF : 0x55000000, 0xFF7C8AA5);
        g.drawCenteredString(font, "<", x + 26, y + 20, 0xFFFFFFFF);
        g.drawString(font, "Preisliste (aus /ah gelernt)", x + 52, y + 20, 0xFFFFFFFF, true);
        g.fill(x + 6, y + 44, x + w - 6, y + 45, 0x55FFFFFF);
        List<String> ids = ids();
        scroll = Math.max(0, Math.min(Math.max(0, ids.size() - rows()), scroll));
        if (ids.isEmpty()) g.drawWordWrap(font, Component.literal("Noch keine Preise. Aktiviere den Wert-Messer, öffne /ah und blättere durch die Seiten – die Preise werden automatisch gelernt."), x + 20, y + 60, w - 40, 0xFF9AA4B8);
        g.drawString(font, "Stück: günstigster | Durchschnitt", x + 52, y + 52, 0xFF9AA4B8, false);
        for (int i = 0; i < rows() && i + scroll < ids.size(); i++) {
            String id = ids.get(i + scroll); var p = ValueMeter.prices.get(id);
            int ry = y + 66 + i * ROW;
            boolean hov = in(mx, my, x + 12, ry, w - 24, ROW - 2);
            if (hov) UiKit.roundFill(g, x + 12, ry, x + w - 12, ry + ROW - 2, 5, 0x33FFFFFF);
            Item it = ItemPickerScreen.byId(id);
            if (it != null) g.renderItem(new ItemStack(it), x + 16, ry);
            String name = it == null ? id : new ItemStack(it).getHoverName().getString();
            g.drawString(font, UiKit.fit(font, name, 150), x + 38, ry + 5, 0xFFFFFFFF, false);
            g.drawString(font, ValueMeter.fmt(p.min) + " | " + ValueMeter.fmt(p.avg), x + 200, ry + 5, 0xFFFFD27A, false);
            g.drawString(font, "x", x + w - 26, ry + 5, in(mx, my, x + w - 30, ry, 14, ROW - 2) ? 0xFFFF6B7A : 0xFF8A93A8, false);
        }
        UiKit.roundBox(g, x + 16, y + h - 30, x + 136, y + h - 10, 6, in(mx, my, x + 16, y + h - 30, 120, 20) ? 0x66FFFFFF : 0x66000000, 0xFF55607A);
        g.drawCenteredString(font, "Alle löschen", x + 76, y + h - 24, 0xFFFFFFFF);
        g.drawString(font, ids.size() + " Items   Mausrad = scrollen", x + 150, y + h - 24, 0xFF8A93A8, false);
        super.render(g, mx, my, dt);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        UiKit.click();
        if (in(mx, my, x + 12, y + 10, 28, 28)) { onClose(); return true; }
        if (in(mx, my, x + 16, y + h - 30, 120, 20)) { ValueMeter.prices.clear(); ValueMeter.savePrices(); return true; }
        List<String> ids = ids();
        for (int i = 0; i < rows() && i + scroll < ids.size(); i++) {
            if (in(mx, my, x + w - 30, y + 66 + i * ROW, 14, ROW - 2)) { ValueMeter.prices.remove(ids.get(i + scroll)); ValueMeter.savePrices(); return true; }
        }
        return super.mouseClicked(e, dbl);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) { scroll -= (int) Math.signum(sy); return true; }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    private static boolean in(double mx, double my, int rx, int ry, int rw, int rh) { return mx >= rx && mx < rx + rw && my >= ry && my < ry + rh; }
}
