package de.hugosmp.hub.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.hugosmp.hub.ui.HubSettingsScreen;
import de.hugosmp.hub.ui.HubSettingsScreen.*;
import de.hugosmp.hub.ui.SpawnerPricesScreen;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Eigene Spawner-Preisliste (frei bearbeitbar, Import aus der Zwischenablage) + Preis im Tooltip von Spawnern. */
public class SpawnerPrices {
    public static class Entry { public String name; public double price; }
    public static class Cfg {
        public boolean tooltip = true;
        public List<Entry> list = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("thelionking-spawner.json");
    public static Cfg C = new Cfg();

    public static void load() {
        try { if (Files.exists(FILE)) C = GSON.fromJson(Files.readString(FILE), Cfg.class); } catch (Exception e) { System.err.println("[TheLionKing] Spawner: " + e); }
        if (C == null) C = new Cfg();
        if (C.list == null) C.list = new ArrayList<>();
    }
    public static void save() { try { Files.writeString(FILE, GSON.toJson(C)); } catch (Exception e) { System.err.println("[TheLionKing] Spawner: " + e); } }

    public static void put(String name, double price) {
        name = name.trim();
        if (name.isEmpty()) return;
        for (Entry e : C.list) if (e.name.equalsIgnoreCase(name)) { e.price = price; sort(); save(); return; }
        Entry e = new Entry(); e.name = name; e.price = price; C.list.add(e);
        sort(); save();
    }

    public static void remove(String name) { C.list.removeIf(e -> e.name.equalsIgnoreCase(name)); save(); }

    private static void sort() { C.list.sort((a, b) -> a.name.compareToIgnoreCase(b.name)); }

    private static final Pattern SEP = Pattern.compile("^(.+?)\\s*[:=|\\-–—]\\s*[$€]?\\s*([0-9][0-9.,]*)\\s*([kKmMbB])?\\s*[$€]?\\s*$");
    private static final Pattern SPACE = Pattern.compile("^(.+?)\\s+[$€]?\\s*([0-9][0-9.,]*)\\s*([kKmMbB])?\\s*[$€]?\\s*$");

    /** Liest Zeilen wie "Zombie Spawner - 250k", "Creeper: 1.5m" oder "Skelett 400.000" aus einem Text (z. B. aus Discord kopiert). */
    public static int importText(String text) {
        if (text == null) return 0;
        int n = 0;
        for (String raw : text.split("\\R")) {
            String line = raw.replaceAll("[*_`~|]", "").replaceAll("^[^\\p{L}\\p{N}]+", "").trim();
            if (line.isEmpty()) continue;
            Matcher m = SEP.matcher(line);
            if (!m.find()) { m = SPACE.matcher(line); if (!m.find()) continue; }
            String name = m.group(1).trim();
            if (!name.matches(".*\\p{L}.*")) continue;
            Double v = ValueMeter.number(m.group(2), m.group(3));
            if (v == null || v <= 0) continue;
            put(name, v); n++;
        }
        return n;
    }

    private static final Pattern PRICE = Pattern.compile("([0-9][0-9.,]*)\\s*([kKmMbB])?");

    /** "1.5m", "250k", "400.000", "$1,200" -> Zahl (oder null). */
    public static Double parsePrice(String text) {
        if (text == null) return null;
        Matcher m = PRICE.matcher(text.trim());
        return m.find() ? ValueMeter.number(m.group(1), m.group(2)) : null;
    }

    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
            if (!C.tooltip || stack.isEmpty() || !stack.is(Items.SPAWNER) || C.list.isEmpty()) return;
            String hn = stack.getHoverName().getString().toLowerCase();
            Entry best = null;
            for (Entry e : C.list) {
                String n = e.name.toLowerCase();
                if (hn.contains(n) && (best == null || n.length() > best.name.length())) best = e;
            }
            if (best == null) return;
            String s = "Spawner-Preis: " + ValueMeter.fmt(best.price) + " $";
            if (stack.getCount() > 1) s += " (Stack: " + ValueMeter.fmt(best.price * stack.getCount()) + " $)";
            lines.add(Component.literal(s).withStyle(ChatFormatting.GOLD));
        });
    }

    public static Screen settings(Screen parent) {
        return new HubSettingsScreen("Spawner-Preise", parent,
                new ToggleRow("Preis im Tooltip von Spawnern", () -> C.tooltip, v -> { C.tooltip = v; save(); }),
                new ButtonRow("Preisliste (" + C.list.size() + ")", "Öffnen …", () -> Minecraft.getInstance().setScreen(new SpawnerPricesScreen(parent))));
    }
}
