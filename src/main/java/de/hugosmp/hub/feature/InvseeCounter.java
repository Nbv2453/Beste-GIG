package de.hugosmp.hub.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.hugosmp.hub.HubTheme;
import de.hugosmp.hub.ui.HubSettingsScreen;
import de.hugosmp.hub.ui.HubSettingsScreen.*;
import de.hugosmp.hub.ui.ItemPickerScreen;
import de.hugosmp.hub.ui.UiKit;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Invsee-Zähler: Zählt im Fenster von /invsee die ausgewählten Items des Gegners und zeigt sie als Übersicht an. */
public class InvseeCounter {
    public static class Cfg {
        public boolean enabled = false;
        public boolean onlyAfterInvsee = true;
        public List<String> items = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("thelionking-invsee.json");
    public static Cfg C = new Cfg();
    private static long lastInvseeCmd = 0;
    private static Screen invseeScreen = null;

    public static void load() {
        try { if (Files.exists(FILE)) C = GSON.fromJson(Files.readString(FILE), Cfg.class); } catch (Exception e) { System.err.println("[TheLionKing] Invsee: " + e); }
        if (C == null) C = new Cfg();
        if (C.items == null) C.items = new ArrayList<>();
    }
    public static void save() { try { Files.writeString(FILE, GSON.toJson(C)); } catch (Exception e) { System.err.println("[TheLionKing] Invsee: " + e); } }

    public static void register() {
        ClientSendMessageEvents.COMMAND.register(cmd -> {
            String c = cmd.startsWith("/") ? cmd.substring(1) : cmd;
            c = c.trim().toLowerCase();
            if (c.equals("invsee") || c.startsWith("invsee ")) lastInvseeCmd = System.currentTimeMillis();
        });
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof AbstractContainerScreen<?>) || screen instanceof InventoryScreen) return;
            if (System.currentTimeMillis() - lastInvseeCmd < 10000) invseeScreen = screen;
            ScreenEvents.afterRender(screen).register((s, g, mx, my, dt) -> overlay(g, s));
        });
    }

    private static void overlay(GuiGraphics g, Screen s) {
        if (!C.enabled || !(s instanceof AbstractContainerScreen<?> cs)) return;
        if (C.onlyAfterInvsee && s != invseeScreen) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String id : C.items) counts.put(id, 0);
        for (Slot slot : cs.getMenu().slots) {
            if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
            ItemStack st = slot.getItem();
            String id = DropGuard.idOf(st);
            if (counts.containsKey(id)) counts.merge(id, st.getCount(), Integer::sum);
        }
        int rows = Math.max(1, counts.size());
        int bw = 150, bh = 22 + rows * 18;
        int bx = 6, by = 6;
        UiKit.roundBox(g, bx, by, bx + bw, by + bh, 8, 0xCC101018, HubTheme.argb(HubTheme.I.accent, 255));
        g.drawString(mc.font, "Invsee-Zähler", bx + 8, by + 6, 0xFFFFFFFF, true);
        if (counts.isEmpty()) { g.drawString(mc.font, "Items im Hub wählen", bx + 8, by + 22, 0xFF9AA4B8, false); return; }
        int i = 0;
        for (var e : counts.entrySet()) {
            Item it = ItemPickerScreen.byId(e.getKey());
            int ry = by + 20 + i * 18;
            if (it != null) g.renderItem(new ItemStack(it), bx + 6, ry);
            String name = it == null ? e.getKey() : new ItemStack(it).getHoverName().getString();
            g.drawString(mc.font, UiKit.fit(mc.font, name, 80), bx + 26, ry + 5, 0xFFB8C0D0, false);
            String n = String.valueOf(e.getValue());
            g.drawString(mc.font, n, bx + bw - 8 - mc.font.width(n), ry + 5, e.getValue() > 0 ? 0xFF6BE675 : 0xFF8A93A8, false);
            i++;
        }
    }

    public static Screen settings(Screen parent) {
        return new HubSettingsScreen("Invsee-Zähler", parent,
                new ToggleRow("Aktiv", () -> C.enabled, v -> { C.enabled = v; save(); }),
                new ToggleRow("Nur nach /invsee zählen", () -> C.onlyAfterInvsee, v -> { C.onlyAfterInvsee = v; save(); }),
                new ButtonRow("Gezählte Items (" + C.items.size() + ")", "Auswählen …", () -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.setScreen(new ItemPickerScreen("Items zählen", parent, () -> C.items, id -> {
                        if (!C.items.remove(id)) C.items.add(id);
                        save();
                    }));
                }));
    }
}
