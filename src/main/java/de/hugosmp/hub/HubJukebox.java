package de.hugosmp.hub;

import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.resources.sounds.Sound;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Spielt für Discs mit eigener Quelle den eigenen Song statt des Vanilla-Songs (nur lokal auf deinem Client). */
public class HubJukebox {
    private static final Map<BlockPos, CustomDiscSound> ACTIVE = new HashMap<>();

    /** Wird von den Mixins aufgerufen. true = Vanilla-Wiedergabe abbrechen. */
    public static boolean handle(Holder<JukeboxSong> song, BlockPos pos) {
        try {
            // Registrierter Name z. B. "minecraft:13" -> Disc-Id "music_disc_13"
            String reg = song.getRegisteredName();
            String key = reg.contains(":") ? reg.substring(reg.indexOf(':') + 1) : reg;
            String src = HubMusic.sourceFor("music_disc_" + key);
            if (src == null || src.isBlank()) return false;

            Minecraft mc = Minecraft.getInstance();
            BlockPos p = pos.immutable();
            stop(p);
            toast(mc, "Lade Song …");
            HubAudio.fetch(src.trim()).whenComplete((path, err) -> mc.execute(() -> {
                if (err != null) {
                    Throwable c = err.getCause() != null ? err.getCause() : err;
                    toast(mc, c.getMessage());
                    return;
                }
                if (mc.level == null || !isPlayingRecord(mc, p)) return; // inzwischen entfernt
                CustomDiscSound s = new CustomDiscSound(key, p, path);
                ACTIVE.put(p, s);
                s.queueStream();
                mc.getSoundManager().play(s);
                toast(mc, "♪ Eigener Song");
            }));
            return true;
        } catch (Throwable t) {
            System.err.println("[TheLionKing] Jukebox: " + t);
            return false; // im Zweifel Vanilla abspielen lassen
        }
    }

    public static void tick(Minecraft mc) {
        if (ACTIVE.isEmpty()) return;
        Iterator<Map.Entry<BlockPos, CustomDiscSound>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            boolean gone = mc.level == null || !isPlayingRecord(mc, e.getKey());
            if (gone) { mc.getSoundManager().stop(e.getValue()); it.remove(); }
            else if (e.getValue().started && !mc.getSoundManager().isActive(e.getValue())) it.remove();
        }
    }

    private static void stop(BlockPos p) {
        CustomDiscSound old = ACTIVE.remove(p);
        if (old != null) Minecraft.getInstance().getSoundManager().stop(old);
    }

    private static boolean isPlayingRecord(Minecraft mc, BlockPos p) {
        BlockState st = mc.level.getBlockState(p);
        return st.getBlock() instanceof JukeboxBlock && st.getValue(JukeboxBlock.HAS_RECORD);
    }

    private static void toast(Minecraft mc, String msg) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(msg), true);
    }

    /**
     * Nutzt die Vanilla-Sound-ID der Disc (damit resolve() klappt und der Sound als "stream" läuft),
     * liefert aber den Audio-Stream aus unserer OGG-Datei.
     */
    static class CustomDiscSound extends AbstractSoundInstance {
        private final Path file;
        volatile boolean started = false;

        CustomDiscSound(String key, BlockPos pos, Path file) {
            super(Identifier.fromNamespaceAndPath("minecraft", "music_disc." + key), SoundSource.RECORDS, RandomSource.create());
            this.file = file;
            this.x = pos.getX() + 0.5; this.y = pos.getY() + 0.5; this.z = pos.getZ() + 0.5;
            this.volume = 4.0F; this.pitch = 1.0F; this.looping = false; this.delay = 0;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
            this.relative = false;
        }

        /** Merkt die Datei vor; das Mixin SoundBufferLibraryMixin liefert sie beim Streamen aus. */
        void queueStream() { started = true; de.hugosmp.hub.StreamOverride.push(file); }
    }
}
