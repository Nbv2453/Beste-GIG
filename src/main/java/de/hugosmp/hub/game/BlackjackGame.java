package de.hugosmp.hub.game;

import java.util.ArrayList;
import java.util.List;

/**
 * Blackjack-Regeln. Jeder Spieler zieht aus seinem eigenen, per Seed gemischten Stapel und der Geber aus einem weiteren.
 * So kommen beide Rechner im Duell ohne Abstimmung auf exakt dieselben Karten.
 */
public final class BlackjackGame {
    public final int n;
    public final List<List<Integer>> hands = new ArrayList<>();
    public final boolean[] done;
    public final List<Integer> dealer = new ArrayList<>();
    private final int[][] decks;
    private final int[] pos;
    private final int[] dealerDeck;
    private int dpos = 0;
    public boolean dealerPlayed = false;

    public BlackjackGame(long seed, int players) {
        n = players;
        decks = new int[n][]; pos = new int[n]; done = new boolean[n];
        for (int i = 0; i < n; i++) {
            decks[i] = Cards.deck(seed, i + 1);
            hands.add(new ArrayList<>());
            hands.get(i).add(decks[i][pos[i]++]);
            hands.get(i).add(decks[i][pos[i]++]);
            done[i] = total(hands.get(i)) == 21; // Blackjack: nichts mehr zu tun
        }
        dealerDeck = Cards.deck(seed, 99);
        dealer.add(dealerDeck[dpos++]);
        dealer.add(dealerDeck[dpos++]);
    }

    public void hit(int p) {
        if (done[p]) return;
        hands.get(p).add(decks[p][pos[p]++]);
        if (total(hands.get(p)) >= 21) done[p] = true;
    }

    public void stand(int p) { done[p] = true; }

    public boolean allDone() { for (boolean d : done) if (!d) return false; return true; }

    public void playDealer() {
        if (dealerPlayed) return;
        while (total(dealer) < 17) dealer.add(dealerDeck[dpos++]);
        dealerPlayed = true;
    }

    public static int total(List<Integer> h) {
        int sum = 0, aces = 0;
        for (int c : h) {
            int r = Cards.rank(c);
            if (r == 1) { aces++; sum += 11; } else sum += Math.min(r, 10);
        }
        while (sum > 21 && aces > 0) { sum -= 10; aces--; }
        return sum;
    }

    public static boolean natural(List<Integer> h) { return h.size() == 2 && total(h) == 21; }

    /** 0 = verloren, 1 = Unentschieden, 2 = gewonnen, 3 = Blackjack (zahlt 3:2). Erst nach playDealer() gültig. */
    public int score(int p) {
        List<Integer> h = hands.get(p);
        int pt = total(h);
        if (pt > 21) return 0;
        boolean dn = natural(dealer);
        if (natural(h)) return dn ? 1 : 3;
        if (dn) return 0;
        int dt = total(dealer);
        if (dt > 21) return 2;
        return pt > dt ? 2 : pt == dt ? 1 : 0;
    }
}
