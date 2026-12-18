package de.hugosmp.hub.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.hugosmp.hub.HubClient;
import de.hugosmp.hub.ModRegistry;
import de.hugosmp.hub.ui.HubSettingsScreen;
import de.hugosmp.hub.ui.HubSettingsScreen.*;
import de.hugosmp.hub.ui.ItemPickerScreen;
import de.hugosmp.hub.ui.UiKit;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Weitere Mods: Item-Zähler (HUD), Kompass (HUD), Beitritts-Befehl. */
public class MoreMods {
    public static class Cfg {
        public boolean itemHud = false;
        public List<String> hudItems = new ArrayList<>(List.of("minecraft:totem_of_undying", "minecraft:golden_apple", "minecraft:ender_pearl"));
        public boolean compass = false;
        public boolean joinCmd = false;
        public String joinCommand = "home";
        public int joinDelaySec = 3;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("thelionking-more.json");
    public static Cfg C = new Cfg();

    public static void load() {
        try { if (Files.exists(FILE)) C = GSON.fromJson(Files.readString(FILE), Cfg.class); } catch (Exception e) { System.err.println("[TheLionKing] More: " + e); }
        if (C == null) C = new Cfg();
        if (C.hudItems == null) C.hudItems = new ArrayList<>();
    }
    public static void save() { try { Files.writeString(FILE, GSON.toJson(C)); } catch (Exception e) { System.err.println("[TheLionKing] More: " + e); } }

    private static final Map<String, Integer> counts = new HashMap<>();
    private static int countTimer = 0, joinTicks = 0;
    private static final String[] DIRS = {"N", "NO", "O", "SO", "S", "SW", "W", "NW"};

    public static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(HubClient.ID, "item_counter_hud"), (g, tick) -> {
            Minecraft mc = Minecraft.getInstance();
            if (C.itemHud && mc.player != null && !mc.options.hideGui) drawItems(g, mc);
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(HubClient.ID, "compass_hud"), (g, tick) -> {
            Minecraft mc = Minecraft.getInstance();
            if (C.compass && mc.player != null && !mc.options.hideGui) {
                float bearing = ((mc.player.getYRot() + 180f) % 360f + 360f) % 360f; // 0 = Norden, 90 = Osten
                String s = DIRS[Math.round(bearing / 45f) % 8] + "  " + Math.round(bearing) + "°";
                int tw = mc.font.width(s) + 12, cx = g.guiWidth() / 2;
                UiKit.roundFill(g, cx - tw / 2, 4, cx + tw / 2, 18, 6, 0x66000000);
                g.drawCenteredString(mc.font, s, cx, 8, 0xFFFFFFFF);
            }
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                joinTicks = Math.max(1, C.joinDelaySec) * 20);
    }

    public static void tick(Minecraft mc) {
        Player p = mc.player;
        if (p == null) return;
        if (C.itemHud && ++countTimer >= 5) {
            countTimer = 0;
            counts.clear();
            for (String id : C.hudItems) {
                Item it = ItemPickerScreen.byId(id);
                if (it == null) continue;
                int n = 0;
                for (int i = 0; i < 36; i++) { ItemStack st = p.getInventory().getItem(i); if (st.is(it)) n += st.getCount(); }
                ItemStack off = p.getOffhandItem();
                if (off.is(it)) n += off.getCount();
                counts.put(id, n);
            }
        }
        if (joinTicks > 0 && --joinTicks == 0 && C.joinCmd && !C.joinCommand.isBlank())
            mc.player.connection.sendCommand(C.joinCommand.replace("/", "").trim());
    }

    private static void drawItems(GuiGraphics g, Minecraft mc) {
        int n = C.hudItems.size();
        int x = g.guiWidth() - 50, y = g.guiHeight() / 2 - n * 10;
        for (String id : C.hudItems) {
            Item it = ItemPickerScreen.byId(id);
            if (it == null) continue;
            int c = counts.getOrDefault(id, 0);
            UiKit.roundFill(g, x - 4, y - 1, x + 46, y + 19, 6, 0x55000000);
            g.renderItem(new ItemStack(it), x, y + 1);
            g.drawString(mc.font, "x" + c, x + 20, y + 6, c > 0 ? 0xFFFFFFFF : 0xFFFF6B7A, true);
            y += 22;
        }
    }

    public static void addEntries(List<ModRegistry.Entry> out) {
        out.add(entry("Item-Zähler", "Zeigt Anzahl wichtiger Items am Rand", Items.CHEST, "Visuell",
                () -> C.itemHud, v -> { C.itemHud = v; save(); },
                p -> new HubSettingsScreen("Item-Zähler", p,
                        new ToggleRow("Aktiv", () -> C.itemHud, v -> { C.itemHud = v; save(); }),
                        new ButtonRow("Angezeigte Items (" + C.hudItems.size() + ")", "Auswählen …", () ->
                                Minecraft.getInstance().setScreen(new ItemPickerScreen("Item-Zähler", p, () -> C.hudItems, id -> {
                                    if (!C.hudItems.remove(id)) C.hudItems.add(id);
                                    save();
                                }))))));
        out.add(entry("Kompass", "Blickrichtung + Grad oben in der Mitte", Items.COMPASS, "Visuell",
                () -> C.compass, v -> { C.compass = v; save(); },
                p -> new HubSettingsScreen("Kompass", p,
                        new ToggleRow("Aktiv", () -> C.compass, v -> { C.compass = v; save(); }))));
        out.add(entry("Beitritts-Befehl", "Sendet beim Betreten automatisch einen Befehl", Items.COMMAND_BLOCK, "Automation",
                () -> C.joinCmd, v -> { C.joinCmd = v; save(); },
                p -> new HubSettingsScreen("Beitritts-Befehl", p,
                        new ToggleRow("Aktiv", () -> C.joinCmd, v -> { C.joinCmd = v; save(); }),
                        new TextRow("Befehl (ohne /)", () -> C.joinCommand, v -> { C.joinCommand = v; save(); }, 60),
                        new SliderRow("Verzögerung (Sekunden)", 1, 15, 1, () -> C.joinDelaySec, v -> { C.joinDelaySec = (int) Math.round(v); save(); }, false))));
    }

    private static ModRegistry.Entry entry(String title, String desc, Item icon, String cat,
                                           java.util.function.Supplier<Boolean> on, java.util.function.Consumer<Boolean> set,
                                           java.util.function.Function<Screen, Screen> settings) {
        ModRegistry.Entry e = new ModRegistry.Entry("thelionking", title, desc, on, set, settings);
        e.icon = icon; e.category = cat;
        return e;
    }
}
