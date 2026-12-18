package de.hugosmp.hub.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import de.hugosmp.hub.ui.HubSettingsScreen;
import de.hugosmp.hub.ui.HubSettingsScreen.*;
import de.hugosmp.hub.ui.PriceListScreen;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wert-Messer: Lernt Preise aus dem /ah-Menü (Preis in der Item-Beschreibung / Stückzahl) und zeigt im Tooltip einer Shulker-Box
 * den Gesamtwert ihres Inhalts an. Normale Items zeigen optional ihren Stückpreis.
 */
public class ValueMeter {
    public static class Cfg {
        public boolean enabled = false;
        public boolean useAvg = false;     // false = günstigster Preis, true = Durchschnitt
        public boolean tipItems = true;    // auch bei normalen Items den Preis zeigen
    }
    public static class Price { public double min, avg; public long time; }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("thelionking-value.json");
    private static final Path PRICE_FILE = FabricLoader.getInstance().getConfigDir().resolve("thelionking-prices.json");
    public static Cfg C = new Cfg();
    public static Map<String, Price> prices = new TreeMap<>();

    private static long lastAhCmd = 0;
    private static Screen ahScreen = null;
    private static boolean dirty = false;
    private static int scanTimer = 0;

    public static void load() {
        try { if (Files.exists(FILE)) C = GSON.fromJson(Files.readString(FILE), Cfg.class); } catch (Exception e) { System.err.println("[TheLionKing] Wert: " + e); }
        if (C == null) C = new Cfg();
        try {
            if (Files.exists(PRICE_FILE)) {
                Map<String, Price> m = GSON.fromJson(Files.readString(PRICE_FILE), new TypeToken<TreeMap<String, Price>>() {}.getType());
                if (m != null) prices = m;
            }
        } catch (Exception e) { System.err.println("[TheLionKing] Preise: " + e); }
    }
    public static void save() { try { Files.writeString(FILE, GSON.toJson(C)); } catch (Exception e) { System.err.println("[TheLionKing] Wert: " + e); } }
    public static void savePrices() { try { Files.writeString(PRICE_FILE, GSON.toJson(prices)); } catch (Exception e) { System.err.println("[TheLionKing] Preise: " + e); } }

    // ------------------------------------------------------------------ Hooks
    public static void register() {
        ClientSendMessageEvents.COMMAND.register(cmd -> {
            String c = (cmd.startsWith("/") ? cmd.substring(1) : cmd).trim().toLowerCase();
            boolean ah = c.equals("ah") || c.equals("auctionhouse") || ((c.startsWith("ah ") || c.startsWith("auctionhouse ")) && !c.contains("sell"));
            if (ah) lastAhCmd = System.currentTimeMillis();
        });
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof AbstractContainerScreen<?>) || screen instanceof InventoryScreen) return;
            if (System.currentTimeMillis() - lastAhCmd < 10000) ahScreen = screen;
        });
        ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
            if (!C.enabled || stack.isEmpty()) return;
            ItemContainerContents cc = stack.get(DataComponents.CONTAINER);
            if (cc != null) {
                NonNullList<ItemStack> list = NonNullList.withSize(27, ItemStack.EMPTY);
                cc.copyInto(list);
                double total = 0; int unknown = 0, stacks = 0;
                for (ItemStack st : list) {
                    if (st.isEmpty()) continue;
                    stacks++;
                    Double u = unit(DropGuard.idOf(st));
                    if (u == null) unknown++; else total += u * st.getCount();
                }
                if (stacks == 0) return;
                lines.add(Component.literal("Wert: " + fmt(total) + " $").withStyle(ChatFormatting.GOLD));
                if (unknown > 0) lines.add(Component.literal(unknown + " Stack(s) ohne /ah-Preis").withStyle(ChatFormatting.GRAY));
            } else if (C.tipItems) {
                Double u = unit(DropGuard.idOf(stack));
                if (u != null) lines.add(Component.literal("Preis: " + fmt(u) + " $/Stk" + (stack.getCount() > 1 ? " (Stack: " + fmt(u * stack.getCount()) + " $)" : "")).withStyle(ChatFormatting.GOLD));
            }
        });
    }

    private static Double unit(String id) {
        Price p = prices.get(id);
        if (p == null) return null;
        return C.useAvg ? p.avg : p.min;
    }

    public static String fmt(double v) {
        return v >= 100 ? String.format(Locale.GERMAN, "%,.0f", v) : String.format(Locale.GERMAN, "%,.2f", v);
    }

    // ------------------------------------------------------------------ Lernen aus dem /ah-Menü
    public static void tick(Minecraft mc) {
        if (!C.enabled || mc.player == null) return;
        Screen s = mc.screen;
        if (s != null && s == ahScreen && s instanceof AbstractContainerScreen<?> cs) {
            if (++scanTimer >= 10) { scanTimer = 0; scan(mc, cs); }
        } else if (dirty) { savePrices(); dirty = false; }
    }

    private static void scan(Minecraft mc, AbstractContainerScreen<?> cs) {
        Map<String, double[]> page = new HashMap<>(); // id -> {min, summe, anzahl}
        for (Slot slot : cs.getMenu().slots) {
            if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
            ItemStack st = slot.getItem();
            String id = DropGuard.idOf(st);
            if (id.contains("shulker_box")) continue; // Preis enthält den Inhalt
            Double total = priceFromLore(st);
            if (total == null || total <= 0 || st.getCount() <= 0) continue;
            double unit = total / st.getCount();
            double[] a = page.computeIfAbsent(id, k -> new double[]{Double.MAX_VALUE, 0, 0});
            a[0] = Math.min(a[0], unit); a[1] += unit; a[2]++;
        }
        long now = System.currentTimeMillis();
        for (var e : page.entrySet()) {
            double pageMin = e.getValue()[0], pageAvg = e.getValue()[1] / e.getValue()[2];
            Price p = prices.get(e.getKey());
            if (p == null) { p = new Price(); p.min = pageMin; p.avg = pageAvg; prices.put(e.getKey(), p); }
            else {
                if (pageMin < p.min || now - p.time > 30 * 60 * 1000L) p.min = pageMin;
                p.avg = p.avg * 0.7 + pageAvg * 0.3;
            }
            p.time = now; dirty = true;
        }
    }

    private static final Pattern KEYWORD = Pattern.compile("(?i)(?:preis|price|kosten|cost|kaufen|buy)[^0-9]{0,8}([0-9][0-9.,]*)\\s*([kKmMbB])?");
    private static final Pattern DOLLAR = Pattern.compile("[$€]\\s*([0-9][0-9.,]*)\\s*([kKmMbB])?|([0-9][0-9.,]*)\\s*([kKmMbB])?\\s*[$€]");

    /** Liest den Preis aus der Beschreibung (Lore) eines /ah-Eintrags. */
    static Double priceFromLore(ItemStack st) {
        ItemLore lore = st.get(DataComponents.LORE);
        if (lore == null) return null;
        for (Component line : lore.lines()) {
            String s = line.getString().replaceAll("§.", "");
            Matcher m = KEYWORD.matcher(s);
            if (m.find()) { Double v = number(m.group(1), m.group(2)); if (v != null) return v; }
            m = DOLLAR.matcher(s);
            if (m.find()) {
                Double v = m.group(1) != null ? number(m.group(1), m.group(2)) : number(m.group(3), m.group(4));
                if (v != null) return v;
            }
        }
        return null;
    }

    /** "1.234,5" / "1,234.5" / "1.5k" -> Zahl. */
    public static Double number(String raw, String suffix) {
        if (raw == null) return null;
        String s = raw.replaceAll("[.,]+$", "");
        int lastDot = s.lastIndexOf('.'), lastComma = s.lastIndexOf(',');
        try {
            if (lastDot >= 0 && lastComma >= 0) {
                char dec = lastDot > lastComma ? '.' : ',';
                s = dec == '.' ? s.replace(",", "") : s.replace(".", "").replace(',', '.');
            } else if (lastDot >= 0 || lastComma >= 0) {
                char sep = lastDot >= 0 ? '.' : ',';
                int cnt = s.length() - s.replace(String.valueOf(sep), "").length();
                int digitsAfter = s.length() - s.lastIndexOf(sep) - 1;
                if (cnt > 1 || (digitsAfter == 3 && (suffix == null || suffix.isEmpty()))) s = s.replace(String.valueOf(sep), ""); // Tausendertrenner
                else s = s.replace(sep, '.');
            }
            double v = Double.parseDouble(s);
            if (suffix != null && !suffix.isEmpty()) {
                switch (Character.toLowerCase(suffix.charAt(0))) { case 'k' -> v *= 1_000; case 'm' -> v *= 1_000_000; case 'b' -> v *= 1_000_000_000; default -> { } }
            }
            return v;
        } catch (NumberFormatException e) { return null; }
    }

    // ------------------------------------------------------------------ Einstellungen
    public static Screen settings(Screen parent) {
        return new HubSettingsScreen("Wert-Messer", parent,
                new ToggleRow("Aktiv", () -> C.enabled, v -> { C.enabled = v; save(); }),
                new ToggleRow("Durchschnitt statt günstigster", () -> C.useAvg, v -> { C.useAvg = v; save(); }),
                new ToggleRow("Preis auch bei normalen Items", () -> C.tipItems, v -> { C.tipItems = v; save(); }),
                new ButtonRow("Gelernte Preise (" + prices.size() + ")", "Preisliste öffnen", () -> Minecraft.getInstance().setScreen(new PriceListScreen(parent))),
                new ButtonRow("So lernt er", "/ah öffnen & blättern", () -> { }));
    }
}
