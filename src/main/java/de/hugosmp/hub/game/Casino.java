package de.hugosmp.hub.game;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Spielgeld ("Chips") und Statistik für alle Casino-Spiele. Alles ist nur zum Spaß, es geht nie um echtes Geld oder Server-Geld. */
public final class Casino {
    private Casino() {}

    public static class Cfg {
        public long chips = 1000;
        public int wins = 0, losses = 0;
        public int stake = 50;
        public boolean payDuels = true;          // Verlierer zahlt den Einsatz per /pay
        public String payCommand = "pay %p %a";   // %p = Gewinner, %a = Betrag
        public int payRepeat = 2;                // Befehl so oft senden (2 = zweites Mal bestätigt)
    }

    public static final int[] STAKES = {10, 50, 100, 250, 500, 1000};
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("thelionking-casino.json");
    public static Cfg C = new Cfg();

    public static void load() {
        try { if (Files.exists(FILE)) C = GSON.fromJson(Files.readString(FILE), Cfg.class); } catch (Exception e) { System.err.println("[TheLionKing] Casino: " + e); }
        if (C == null) C = new Cfg();
    }
    public static void save() { try { Files.writeString(FILE, GSON.toJson(C)); } catch (Exception e) { System.err.println("[TheLionKing] Casino: " + e); } }

    /** Chips gutschreiben (positiv) oder abziehen (negativ); Guthaben fällt nie unter 0. */
    public static void add(long delta) { C.chips = Math.max(0, C.chips + delta); save(); }

    public static void result(int sign, long stake) { // 1 = Sieg, -1 = Niederlage, 0 = Unentschieden
        if (sign > 0) { C.wins++; add(stake); }
        else if (sign < 0) { C.losses++; add(-stake); }
        else save();
    }

    public static int nextStake(int cur) {
        for (int i = 0; i < STAKES.length; i++) if (STAKES[i] == cur) return STAKES[(i + 1) % STAKES.length];
        return STAKES[0];
    }
    public static int prevStake(int cur) {
        for (int i = 0; i < STAKES.length; i++) if (STAKES[i] == cur) return STAKES[(i + STAKES.length - 1) % STAKES.length];
        return STAKES[0];
    }

    public static void reset() { C.chips = 1000; save(); }
}
