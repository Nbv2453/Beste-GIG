package de.hugosmp.hub.mixin;

import de.hugosmp.hub.StreamOverride;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

/** Liefert für Custom Sounds / Custom Discs unsere OGG-Datei statt der Vanilla-Disc-Datei. */
@Mixin(SoundBufferLibrary.class)
public class SoundBufferLibraryMixin {
    @Inject(method = "getStream", at = @At("HEAD"), cancellable = true, require = 0)
    private void thelionking$stream(Identifier location, boolean looping, CallbackInfoReturnable<CompletableFuture<AudioStream>> cir) {
        if (!location.getPath().startsWith("sounds/records/")) return;
        Path file = StreamOverride.take();
        if (file == null) return;
        cir.setReturnValue(CompletableFuture.supplyAsync(() -> {
            try { return (AudioStream) new JOrbisAudioStream(Files.newInputStream(file)); }
            catch (IOException e) { throw new UncheckedIOException(e); }
        }));
    }
}
