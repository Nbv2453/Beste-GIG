package de.hugosmp.hub.ui;

import de.hugosmp.hub.HubTheme;
import de.hugosmp.hub.feature.SpawnerPrices;
import de.hugosmp.hub.feature.ValueMeter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Menü für die Spawner-Preisliste: eintragen, ändern, löschen, aus der Zwischenablage importieren, Menge × Preis rechnen. */
public class SpawnerPricesScreen extends Screen {
    private static final int ROW = 16;
    private final Screen parent;
    private EditBox nameBox, priceBox, qtyBox;
    private int x, y, w = 400, h = 276, scroll = 0;
    private String selected = null, msg = "";

    public SpawnerPricesScreen(Screen parent) { super(Component.literal("Spawner-Preise")); this.parent = parent; }

    @Override
    protected void init() {
        x = (width - w) / 2; y = (height - h) / 2;
        nameBox = addRenderableWidget(UiKit.box(font, x + 16, y + 54, 160, 20, "Name"));
        nameBox.setHint(Component.literal("Spawner (z. B. Zombie)")); nameBox.setMaxLength(40);
        priceBox = addRenderableWidget(UiKit.box(font, x + 184, y + 54, 90, 20, "Preis"));
        priceBox.setHint(Component.literal("Preis (1.5m)")); priceBox.setMaxLength(20);
        qtyBox = addRenderableWidget(UiKit.box(font, x + 60, y + h - 62, 56, 20, "Menge"));
        qtyBox.setValue("1"); qtyBox.setMaxLength(6);
    }

    private int rows() { return (h - 84 - 74) / ROW; }
    private List<SpawnerPrices.Entry> list() { return SpawnerPrices.C.list; }

    private SpawnerPrices.Entry sel() {
        if (selected == null) return null;
        for (var e : list()) if (e.name.equalsIgnoreCase(selected)) return e;
        return null;
    }

    private void save() {
        Double v = SpawnerPrices.parsePrice(priceBox.getValue());
        if (nameBox.getValue().isBlank() || v == null || v <= 0) { msg = "Name und gültigen Preis eingeben"; return; }
        SpawnerPrices.put(nameBox.getValue(), v);
        selected = nameBox.getValue().trim(); msg = "Gespeichert: " + selected;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        HubTheme t = HubTheme.I;
        g.fill(0, 0, width, height, 0x88000000);
        UiKit.gradientPanel(g, x, y, x + w, y + h, 10, HubTheme.argb(t.colorLeft, t.panelAlpha), HubTheme.argb(t.colorRight, t.panelAlpha));
        UiKit.roundBorder(g, x, y, x + w, y + h, 10, 0xFF7C8AA5);
        UiKit.roundBox(g, x + 12, y + 10, x + 40, y + 38, 8, in(mx, my, x + 12, y + 10, 28, 28) ? 0x66FFFFFF : 0x55000000, 0xFF7C8AA5);
        g.drawCenteredString(font, "<", x + 26, y + 20, 0xFFFFFFFF);
        g.drawString(font, "Spawner-Preise", x + 52, y + 20, 0xFFFFFFFF, true);
        UiKit.roundBox(g, x + w - 40, y + 10, x + w - 12, y + 38, 8, in(mx, my, x + w - 40, y + 10, 28, 28) ? 0x66FFFFFF : 0x55000000, 0xFF7C8AA5);
        g.drawCenteredString(font, "x", x + w - 26, y + 20, 0xFFFFFFFF);
        g.fill(x + 6, y + 44, x + w - 6, y + 45, 0x55FFFFFF);
        for (var ch : children()) if (ch instanceof EditBox eb) UiKit.editBg(g, eb);

        btn(g, x + 284, y + 52, 100, "Speichern", mx, my);

        List<SpawnerPrices.Entry> l = list();
        scroll = Math.max(0, Math.min(Math.max(0, l.size() - rows()), scroll));
        if (l.isEmpty()) g.drawWordWrap(font, Component.literal("Noch keine Preise. Kopiere die Preisliste aus Discord und klicke unten auf „Aus Zwischenablage“, oder trage sie oben von Hand ein."), x + 20, y + 92, w - 40, 0xFF9AA4B8);
        for (int i = 0; i < rows() && i + scroll < l.size(); i++) {
            var e = l.get(i + scroll);
            int ry = y + 84 + i * ROW;
            boolean isSel = e.name.equalsIgnoreCase(selected), hov = in(mx, my, x + 12, ry, w - 36, ROW - 1);
            if (isSel || hov) UiKit.roundFill(g, x + 12, ry, x + w - 24, ry + ROW - 1, 5, isSel ? 0x55FFFFFF : 0x22FFFFFF);
            g.drawString(font, UiKit.fit(font, e.name, 220), x + 20, ry + 4, 0xFFFFFFFF, false);
            String pr = ValueMeter.fmt(e.price) + " $";
            g.drawString(font, pr, x + w - 56 - font.width(pr), ry + 4, 0xFFFFD27A, false);
            g.drawString(font, "x", x + w - 36, ry + 4, in(mx, my, x + w - 40, ry, 14, ROW - 1) ? 0xFFFF6B7A : 0xFF8A93A8, false);
        }
        if (l.size() > rows()) {
            int th = rows() * ROW, tx = x + w - 14;
            UiKit.roundFill(g, tx, y + 84, tx + 4, y + 84 + th, 2, 0x44000000);
            int thumb = Math.max(14, th * rows() / l.size());
            int ty = y + 84 + (int) ((th - thumb) * (scroll / (float) (l.size() - rows())));
            UiKit.roundFill(g, tx, ty, tx + 4, ty + thumb, 2, HubTheme.argb(t.accent, 220));
        }

        // Rechner
        g.drawString(font, "Menge", x + 16, y + h - 56, 0xFFFFFFFF, false);
        var s = sel();
        String res = "Zeile anklicken";
        if (s != null) {
            int q = 1; try { q = Math.max(0, Integer.parseInt(qtyBox.getValue().trim())); } catch (NumberFormatException ignored) { }
            res = q + " × " + ValueMeter.fmt(s.price) + " $ = " + ValueMeter.fmt(s.price * q) + " $";
        }
        g.drawString(font, res, x + 130, y + h - 56, 0xFF6BE675, false);
        btn(g, x + 16, y + h - 30, 150, "Aus Zwischenablage", mx, my);
        btn(g, x + 174, y + h - 30, 100, "Alle löschen", mx, my);
        g.drawString(font, msg.isEmpty() ? list().size() + " Spawner" : msg, x + 284, y + h - 24, msg.isEmpty() ? 0xFF8A93A8 : 0xFFFFD27A, false);
        super.render(g, mx, my, dt);
    }

    private void btn(GuiGraphics g, int bx, int by, int bw, String text, int mx, int my) {
        UiKit.roundBox(g, bx, by, bx + bw, by + 20, 7, in(mx, my, bx, by, bw, 20) ? 0x66FFFFFF : 0x66000000, 0xFF55607A);
        g.drawCenteredString(font, text, bx + bw / 2, by + 6, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        UiKit.click();
        if (in(mx, my, x + 12, y + 10, 28, 28)) { onClose(); return true; }
        if (in(mx, my, x + w - 40, y + 10, 28, 28)) { minecraft.setScreen(null); return true; }
        if (in(mx, my, x + 284, y + 52, 100, 20)) { save(); return true; }
        if (in(mx, my, x + 16, y + h - 30, 150, 20)) {
            int n = SpawnerPrices.importText(Minecraft.getInstance().keyboardHandler.getClipboard());
            msg = n > 0 ? n + " Preise importiert" : "Nichts erkannt (Format: Name - Preis)";
            return true;
        }
        if (in(mx, my, x + 174, y + h - 30, 100, 20)) { SpawnerPrices.C.list.clear(); SpawnerPrices.save(); selected = null; msg = "Liste geleert"; return true; }
        List<SpawnerPrices.Entry> l = list();
        for (int i = 0; i < rows() && i + scroll < l.size(); i++) {
            int ry = y + 84 + i * ROW;
            var en = l.get(i + scroll);
            if (in(mx, my, x + w - 40, ry, 14, ROW - 1)) { SpawnerPrices.remove(en.name); if (en.name.equalsIgnoreCase(selected)) selected = null; return true; }
            if (in(mx, my, x + 12, ry, w - 36, ROW - 1)) {
                selected = en.name; nameBox.setValue(en.name);
                priceBox.setValue(en.price == Math.floor(en.price) ? String.valueOf((long) en.price) : String.valueOf(en.price));
                return true;
            }
        }
        return super.mouseClicked(e, dbl);
    }

    @Override
    public boolean keyPressed(KeyEvent ev) {
        if (ev.key() == 257 && (nameBox.isFocused() || priceBox.isFocused())) { save(); return true; }
        return super.keyPressed(ev);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) { scroll -= (int) Math.signum(sy); return true; }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    private static boolean in(double mx, double my, int rx, int ry, int rw, int rh) { return mx >= rx && mx < rx + rw && my >= ry && my < ry + rh; }
}
