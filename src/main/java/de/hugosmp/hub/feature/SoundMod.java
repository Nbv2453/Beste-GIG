package de.hugosmp.hub.feature;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.client.sounds.JOrbisAudioStream;
import de.hugosmp.hub.HubAudio;
import de.hugosmp.hub.ui.HubSettingsScreen;
import de.hugosmp.hub.ui.HubSettingsScreen.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Eigene Sounds für Ereignisse (Totem-Pop, Tod, Welt betreten).
 * Quelle: Pfad oder Direktlink auf eine .ogg-Datei. TikTok/YouTube/Spotify-Seiten liefern keine Audiodatei
 * und sind nicht abspielbar; die Datei muss vorher z. B. mit Audacity als OGG exportiert und gehostet werden.
 */
public class SoundMod {
    public static class Cfg {
        public boolean enabled = false;
        public String popSelf = "", popOthers = "", death = "", join = "";
        public int volume = 100;      // 0-150 %
        public int maxSeconds = 4;    // Sound wird nach so vielen Sekunden gestoppt
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("thelionking-sounds.json");
    public static Cfg C = new Cfg();

    private static final Map<String, Path> READY = new ConcurrentHashMap<>();
    private static final Set<String> LOADING = ConcurrentHashMap.newKeySet();
    private static final List<Active> ACTIVE = new ArrayList<>();
    private static boolean deathPlayed = false, pendingJoin = false;

    private record Active(FileSound sound, long stopAtNanos) {}

    public static void load() {
        try { if (Files.exists(FILE)) C = GSON.fromJson(Files.readString(FILE), Cfg.class); } catch (Exception e) { System.err.println("[TheLionKing] Sounds: " + e); }
        if (C == null) C = new Cfg();
    }
    public static void save() { try { Files.writeString(FILE, GSON.toJson(C)); } catch (Exception e) { System.err.println("[TheLionKing] Sounds: " + e); } }

    // ------------------------------------------------------------------ Ereignisse
    public static void onJoin() { pendingJoin = true; }

    /** Vom Mixin aufgerufen (Entity-Event 35 = Totem wurde verbraucht). */
    public static void onTotemPop(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        if (!C.enabled || !mc.isSameThread()) return;
        if (e == mc.player) play(C.popSelf, false);
        else if (e instanceof Player) play(C.popOthers, false);
    }

    public static void tick(Minecraft mc) {
        if (C.enabled) {
            if (mc.screen instanceof DeathScreen) { if (!deathPlayed) { deathPlayed = true; play(C.death, false); } }
            else deathPlayed = false;
            if (pendingJoin && mc.player != null) { pendingJoin = false; play(C.join, false); }
        }
        long now = System.nanoTime();
        for (Iterator<Active> it = ACTIVE.iterator(); it.hasNext(); ) {
            Active a = it.next();
            if (now > a.stopAtNanos()) { mc.getSoundManager().stop(a.sound()); it.remove(); }
            else if (a.sound().started && !mc.getSoundManager().isActive(a.sound())) it.remove();
        }
    }

    // ------------------------------------------------------------------ Abspielen
    public static void play(String src, boolean force) {
        if (src == null || src.isBlank() || (!C.enabled && !force)) return;
        String s = src.trim();
        Minecraft mc = Minecraft.getInstance();
        Path ready = READY.get(s);
        if (ready != null) { start(ready); return; }
        if (!LOADING.add(s)) return; // wird schon geladen
        HubAudio.fetch(s).whenComplete((path, err) -> mc.execute(() -> {
            LOADING.remove(s);
            if (err != null) { toast(mc, (err.getCause() != null ? err.getCause() : err).getMessage()); return; }
            READY.put(s, path);
            start(path);
        }));
    }

    /** Lädt alle eingestellten Quellen im Hintergrund vor, damit der erste Sound ohne Verzögerung kommt. */
    public static void warmup() {
        for (String s : new String[]{C.popSelf, C.popOthers, C.death, C.join}) {
            if (s == null || s.isBlank() || READY.containsKey(s.trim()) || !LOADING.add(s.trim())) continue;
            String key = s.trim();
            HubAudio.fetch(key).whenComplete((path, err) -> { LOADING.remove(key); if (err == null) READY.put(key, path); });
        }
    }

    private static void start(Path file) {
        Minecraft mc = Minecraft.getInstance();
        FileSound snd = new FileSound(file, Math.max(0, C.volume) / 100f);
        ACTIVE.add(new Active(snd, System.nanoTime() + Math.max(1, C.maxSeconds) * 1_000_000_000L));
        snd.queueStream();
        mc.getSoundManager().play(snd);
    }

    private static void toast(Minecraft mc, String msg) {
        if (mc.player != null && msg != null) mc.player.displayClientMessage(Component.literal("[Sounds] " + msg), true);
    }

    /** Nutzt eine Vanilla-Streaming-ID als Träger (damit resolve() klappt) und liefert unseren OGG-Stream. */
    static class FileSound extends AbstractSoundInstance {
        private final Path file;
        volatile boolean started = false;

        FileSound(Path file, float volume) {
            super(Identifier.fromNamespaceAndPath("minecraft", "music_disc.13"), SoundSource.MASTER, RandomSource.create());
            this.file = file;
            this.volume = volume; this.pitch = 1.0F; this.looping = false; this.delay = 0;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.relative = true;
        }

        /** Merkt die Datei vor; das Mixin SoundBufferLibraryMixin liefert sie beim Streamen aus. */
        void queueStream() { started = true; de.hugosmp.hub.StreamOverride.push(file); }
    }

    // ------------------------------------------------------------------ Einstellungsseite
    public static Screen settings(Screen parent) {
        return new HubSettingsScreen("Custom Sounds", parent,
                new ToggleRow("Aktiv", () -> C.enabled, v -> { C.enabled = v; save(); }),
                new TextRow("Totem-Pop (du) - Link/Pfad .ogg", () -> C.popSelf, v -> { C.popSelf = v; save(); }, 400),
                new TextRow("Totem-Pop (andere Spieler)", () -> C.popOthers, v -> { C.popOthers = v; save(); }, 400),
                new TextRow("Tod", () -> C.death, v -> { C.death = v; save(); }, 400),
                new TextRow("Welt betreten", () -> C.join, v -> { C.join = v; save(); }, 400),
                new SliderRow("Lautstärke (%)", 0, 150, 5, () -> C.volume, v -> { C.volume = (int) Math.round(v); save(); }, false),
                new SliderRow("Max. Länge (Sek.)", 1, 15, 1, () -> C.maxSeconds, v -> { C.maxSeconds = (int) Math.round(v); save(); }, false),
                new ButtonRow("Quellen laden & testen", "Totem-Pop testen", () -> { warmup(); play(C.popSelf, true); }));
    }
}
