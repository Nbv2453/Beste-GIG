package de.hugosmp.hub.game;

import java.util.Random;

/** Spielkarten (0..51) und ein Mischen, das mit demselben Seed auf jedem Rechner dieselbe Reihenfolge ergibt. */
public final class Cards {
    private Cards() {}

    public static int[] deck(long seed, int salt) {
        int[] d = new int[52];
        for (int i = 0; i < 52; i++) d[i] = i;
        Random r = new Random(seed * 1_000_003L + salt * 7919L + 17);
        for (int i = 51; i > 0; i--) { int j = r.nextInt(i + 1); int t = d[i]; d[i] = d[j]; d[j] = t; }
        return d;
    }

    /** 1 = Ass ... 13 = König */
    public static int rank(int c) { return c % 13 + 1; }
    /** 0 = Pik, 1 = Herz, 2 = Karo, 3 = Kreuz */
    public static int suit(int c) { return c / 13; }
    public static boolean red(int c) { int s = suit(c); return s == 1 || s == 2; }
    /** Wert für Höher/Tiefer: Ass ist die höchste Karte. */
    public static int value(int c) { int r = rank(c); return r == 1 ? 14 : r; }

    public static String rankLabel(int c) {
        int r = rank(c);
        return switch (r) { case 1 -> "A"; case 11 -> "J"; case 12 -> "Q"; case 13 -> "K"; default -> String.valueOf(r); };
    }
    public static String suitLabel(int c) { return new String[]{"♠", "♥", "♦", "♣"}[suit(c)]; }
}
