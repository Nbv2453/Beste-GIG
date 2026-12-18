package de.hugosmp.hub.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Drop-Schutz: Geschützte Items lassen sich nicht wegwerfen (Q-Taste, Strg+Q, Inventar-Wurf, Klick außerhalb).
 * Optional reicht ein schneller Doppelklick (zweiter Druck innerhalb des Zeitfensters), um doch zu droppen.
 */
public class DropGuard {
    public static class Cfg {
        public boolean enabled = false;
        public boolean doubleTap = true;
        public int windowMs = 400;
        public List<String> items = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("thelionking-dropguard.json");
    public static Cfg C = new Cfg();
    private static long lastAttempt = 0;

    public static void load() {
        try { if (Files.exists(FILE)) C = GSON.fromJson(Files.readString(FILE), Cfg.class); } catch (Exception e) { System.err.println("[TheLionKing] DropGuard: " + e); }
        if (C == null) C = new Cfg();
        if (C.items == null) C.items = new ArrayList<>();
    }
    public static void save() { try { Files.writeString(FILE, GSON.toJson(C)); } catch (Exception e) { System.err.println("[TheLionKing] DropGuard: " + e); } }

    public static String idOf(ItemStack st) { return BuiltInRegistries.ITEM.getKey(st.getItem()).toString(); }

    public static boolean isProtected(ItemStack st) {
        return C.enabled && st != null && !st.isEmpty() && C.items.contains(idOf(st));
    }

    /** Ein/Aus für einen Item-Typ. */
    public static void toggleItem(ItemStack st) {
        if (st == null || st.isEmpty()) return;
        String id = idOf(st);
        if (!C.items.remove(id)) C.items.add(id);
        save();
    }

    /**
     * Wird bei jedem Drop-Versuch eines geschützten Items gefragt.
     * @return true = Drop erlaubt (Doppelklick), false = blockiert
     */
    public static boolean allowDrop() {
        long now = System.currentTimeMillis();
        if (C.doubleTap && now - lastAttempt <= Math.max(100, C.windowMs)) { lastAttempt = 0; return true; }
        lastAttempt = now;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null)
            mc.player.displayClientMessage(Component.literal("Drop-Schutz" + (C.doubleTap ? ": zum Droppen schnell zweimal drücken" : ": Item ist geschützt")), true);
        return false;
    }

    /** Am Anfang jedes Ticks: Q-Taste mit geschütztem Item in der Hand abfangen, bevor Minecraft sie verarbeitet. */
    public static void startTick(Minecraft mc) {
        if (!C.enabled || mc.player == null || mc.screen != null) return;
        if (!isProtected(mc.player.getMainHandItem())) return;
        while (mc.options.keyDrop.consumeClick()) {
            if (allowDrop()) mc.player.drop(false);
        }
    }
}
