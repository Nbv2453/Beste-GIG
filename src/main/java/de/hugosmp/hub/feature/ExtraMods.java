package de.hugosmp.hub.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.hugosmp.hub.HubClient;
import de.hugosmp.hub.HubNotes;
import de.hugosmp.hub.ModRegistry;
import de.hugosmp.hub.ui.HubSettingsScreen;
import de.hugosmp.hub.ui.HubSettingsScreen.*;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.List;

/**
 * Weitere Mods im Hub: Nachtsicht, Auto-Sprint, Anti-AFK, Rüstungs-HUD, CPS-Anzeige,
 * Todespunkt-Notiz und Haltbarkeits-Warnung. Alle Einstellungen liegen in config/thelionking-extras.json.
 */
public class ExtraMods {
    public static class Cfg {
        public boolean nightVision = false;
        public boolean autoSprint = false;
        public boolean antiAfk = false;
        public int afkSeconds = 30;
        public boolean armorHud = false;
        public boolean armorPercent = true;
        public boolean cps = false;
        public boolean deathNote = true;
        public boolean durabilityWarn = false;
        public int warnPercent = 10;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("thelionking-extras.json");
    public static Cfg C = new Cfg();

    public static void load() {
        try { if (Files.exists(FILE)) C = GSON.fromJson(Files.readString(FILE), Cfg.class); } catch (Exception e) { System.err.println("[TheLionKing] Extras: " + e); }
        if (C == null) C = new Cfg();
    }
    public static void save() { try { Files.writeString(FILE, GSON.toJson(C)); } catch (Exception e) { System.err.println("[TheLionKing] Extras: " + e); } }

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    // ------------------------------------------------------------------ Registrierung
    public static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(HubClient.ID, "armor_hud"), (g, tick) -> {
            Minecraft mc = Minecraft.getInstance();
            if (C.armorHud && mc.player != null && !mc.options.hideGui) drawArmor(g, mc);
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(HubClient.ID, "cps_hud"), (g, tick) -> {
            Minecraft mc = Minecraft.getInstance();
            if (C.cps && mc.player != null && !mc.options.hideGui) {
                String s = "CPS: " + cps();
                g.drawCenteredString(mc.font, s, g.guiWidth() / 2, g.guiHeight() / 2 + 14, 0xFFFFFFFF);
            }
        });
    }

    public static void addEntries(List<ModRegistry.Entry> out) {
        out.add(entry("Nachtsicht", "Alles hell, auch in Höhlen", Items.GOLDEN_CARROT, "Visuell",
                () -> C.nightVision, v -> { C.nightVision = v; save(); if (!v) removeNightVision(); },
                p -> new HubSettingsScreen("Nachtsicht", p,
                        new ToggleRow("Aktiv", () -> C.nightVision, v -> { C.nightVision = v; save(); if (!v) removeNightVision(); }))));
        out.add(entry("Auto-Sprint", "Läuft automatisch, wenn du vorwärts gehst", Items.LEATHER_BOOTS, "Utility",
                () -> C.autoSprint, v -> { C.autoSprint = v; save(); },
                p -> new HubSettingsScreen("Auto-Sprint", p,
                        new ToggleRow("Aktiv", () -> C.autoSprint, v -> { C.autoSprint = v; save(); }))));
        out.add(entry("Anti-AFK", "Springt und dreht sich leicht (nur wo erlaubt)", Items.CLOCK, "Automation",
                () -> C.antiAfk, v -> { C.antiAfk = v; save(); },
                p -> new HubSettingsScreen("Anti-AFK", p,
                        new ToggleRow("Aktiv", () -> C.antiAfk, v -> { C.antiAfk = v; save(); }),
                        new SliderRow("Intervall (Sekunden)", 5, 120, 5, () -> C.afkSeconds, v -> { C.afkSeconds = (int) Math.round(v); save(); }, false))));
        out.add(entry("Rüstungs-HUD", "Haltbarkeit deiner Rüstung am Rand", Items.DIAMOND_CHESTPLATE, "Visuell",
                () -> C.armorHud, v -> { C.armorHud = v; save(); },
                p -> new HubSettingsScreen("Rüstungs-HUD", p,
                        new ToggleRow("Aktiv", () -> C.armorHud, v -> { C.armorHud = v; save(); }),
                        new ToggleRow("Prozent anzeigen", () -> C.armorPercent, v -> { C.armorPercent = v; save(); }))));
        out.add(entry("CPS-Anzeige", "Klicks pro Sekunde unter dem Fadenkreuz", Items.IRON_SWORD, "PvP",
                () -> C.cps, v -> { C.cps = v; save(); },
                p -> new HubSettingsScreen("CPS-Anzeige", p,
                        new ToggleRow("Aktiv", () -> C.cps, v -> { C.cps = v; save(); }))));
        out.add(entry("Todespunkt", "Speichert Koordinaten, wenn du stirbst", Items.SKELETON_SKULL, "Utility",
                () -> C.deathNote, v -> { C.deathNote = v; save(); },
                p -> new HubSettingsScreen("Todespunkt", p,
                        new ToggleRow("Aktiv", () -> C.deathNote, v -> { C.deathNote = v; save(); }))));
        out.add(entry("Haltbarkeits-Warnung", "Warnt, bevor Werkzeug oder Rüstung kaputtgeht", Items.ANVIL, "Utility",
                () -> C.durabilityWarn, v -> { C.durabilityWarn = v; save(); },
                p -> new HubSettingsScreen("Haltbarkeits-Warnung", p,
                        new ToggleRow("Aktiv", () -> C.durabilityWarn, v -> { C.durabilityWarn = v; save(); }),
                        new SliderRow("Warnen ab (%)", 1, 50, 1, () -> C.warnPercent, v -> { C.warnPercent = (int) Math.round(v); save(); }, false))));
    }

    private static ModRegistry.Entry entry(String title, String desc, net.minecraft.world.item.Item icon, String cat,
                                           java.util.function.Supplier<Boolean> on, java.util.function.Consumer<Boolean> set,
                                           java.util.function.Function<Screen, Screen> settings) {
        ModRegistry.Entry e = new ModRegistry.Entry("thelionking", title, desc, on, set, settings);
        e.icon = icon; e.category = cat;
        return e;
    }

    // ------------------------------------------------------------------ Tick
    private static boolean nvApplied = false, sprintForced = false, wasDead = false, wasAttack = false, jumpHeld = false;
    private static int afkTicks = 0, warnTimer = 0, yawDir = 1;
    private static final boolean[] warned = new boolean[5];
    private static final ArrayDeque<Long> clicks = new ArrayDeque<>();

    public static void tick(Minecraft mc) {
        Player p = mc.player;
        if (p == null || mc.level == null) { nvApplied = false; return; }

        // Nachtsicht
        if (C.nightVision) {
            MobEffectInstance cur = p.getEffect(MobEffects.NIGHT_VISION);
            if (cur == null || cur.getDuration() < 260) { p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, false)); nvApplied = true; }
        }

        // Auto-Sprint
        boolean forward = mc.options.keyUp.isDown();
        if (C.autoSprint && mc.screen == null && forward && !p.isUsingItem() && !p.horizontalCollision) {
            mc.options.keySprint.setDown(true); sprintForced = true;
        } else if (sprintForced) {
            mc.options.keySprint.setDown(false); sprintForced = false;
        }

        // Anti-AFK
        if (jumpHeld) { mc.options.keyJump.setDown(false); jumpHeld = false; }
        if (C.antiAfk && mc.screen == null) {
            if (++afkTicks >= Math.max(5, C.afkSeconds) * 20) {
                afkTicks = 0;
                mc.options.keyJump.setDown(true); jumpHeld = true;
                p.setYRot(p.getYRot() + 3f * yawDir); yawDir = -yawDir;
            }
        } else afkTicks = 0;

        // CPS
        boolean atk = mc.options.keyAttack.isDown();
        if (atk && !wasAttack) clicks.addLast(System.currentTimeMillis());
        wasAttack = atk;

        // Todespunkt
        boolean dead = p.isDeadOrDying();
        if (C.deathNote && dead && !wasDead) HubNotes.addCoords("Todespunkt");
        wasDead = dead;

        // Haltbarkeits-Warnung (alle 20 Ticks prüfen)
        if (C.durabilityWarn && ++warnTimer >= 20) {
            warnTimer = 0;
            for (int i = 0; i < 5; i++) {
                ItemStack st = i < 4 ? p.getItemBySlot(ARMOR[i]) : p.getMainHandItem();
                int pct = percent(st);
                if (pct < 0 || pct > C.warnPercent) { warned[i] = false; continue; }
                if (!warned[i]) {
                    warned[i] = true;
                    p.displayClientMessage(Component.literal("⚠ " + st.getHoverName().getString() + " hat nur noch " + pct + "% Haltbarkeit!"), true);
                }
            }
        }
    }

    private static void removeNightVision() {
        Minecraft mc = Minecraft.getInstance();
        if (nvApplied && mc.player != null) mc.player.removeEffect(MobEffects.NIGHT_VISION);
        nvApplied = false;
    }

    private static int cps() {
        long now = System.currentTimeMillis();
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.pollFirst();
        return clicks.size();
    }

    /** Verbleibende Haltbarkeit in Prozent, -1 wenn das Item keine hat. */
    private static int percent(ItemStack st) {
        if (st.isEmpty() || !st.isDamageableItem() || st.getMaxDamage() <= 0) return -1;
        return Math.round(100f * (st.getMaxDamage() - st.getDamageValue()) / st.getMaxDamage());
    }

    private static void drawArmor(GuiGraphics g, Minecraft mc) {
        int x = 6, y = g.guiHeight() / 2 - 40;
        for (int i = 0; i < 4; i++) {
            ItemStack st = mc.player.getItemBySlot(ARMOR[i]);
            if (st.isEmpty()) continue;
            g.renderItem(st, x, y);
            int pct = percent(st);
            if (C.armorPercent && pct >= 0) {
                int col = pct > 50 ? 0xFF6BE675 : pct > 20 ? 0xFFFFD27A : 0xFFFF6B7A;
                g.drawString(mc.font, pct + "%", x + 20, y + 4, col, true);
            }
            y += 20;
        }
    }
}
