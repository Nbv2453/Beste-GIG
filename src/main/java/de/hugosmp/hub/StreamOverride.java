package de.hugosmp.hub;

import java.nio.file.Path;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Fabric hat kein SoundInstance.getStream (das gibt es nur bei NeoForge). Stattdessen merkt sich der Hub die
 * OGG-Datei und ein Mixin auf SoundBufferLibrary.getStream liefert sie statt der Vanilla-Disc aus.
 */
public final class StreamOverride {
    private record Item(Path file, long time) {}
    private static final ConcurrentLinkedQueue<Item> QUEUE = new ConcurrentLinkedQueue<>();

    private StreamOverride() {}

    public static void push(Path file) {
        QUEUE.add(new Item(file, System.currentTimeMillis()));
    }

    /** Nächste vorgemerkte Datei (Einträge älter als 5 Sekunden werden verworfen) oder null. */
    public static Path take() {
        long now = System.currentTimeMillis();
        Item it;
        while ((it = QUEUE.poll()) != null) {
            if (now - it.time() <= 5000) return it.file();
        }
        return null;
    }
}
