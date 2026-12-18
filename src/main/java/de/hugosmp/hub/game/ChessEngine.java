package de.hugosmp.hub.game;

import java.util.ArrayList;
import java.util.List;

/** Schach-Regeln: alle Züge inkl. Rochade, en passant und Umwandlung; Schachmatt und Patt. (Keine 50-Züge-/Wiederholungsregel.) */
public final class ChessEngine {
    private ChessEngine() {}

    public static final int P = 1, N = 2, B = 3, R = 4, Q = 5, K = 6;

    public static final class Move {
        public final int from, to, promo; // promo = 0 oder N/B/R/Q
        public Move(int from, int to, int promo) { this.from = from; this.to = to; this.promo = promo; }
        @Override public String toString() { return sq(from) + sq(to) + (promo == 0 ? "" : String.valueOf("  nbrq".charAt(promo))); }
        @Override public boolean equals(Object o) { return o instanceof Move m && m.from == from && m.to == to && m.promo == promo; }
        @Override public int hashCode() { return from * 4096 + to * 8 + promo; }
    }

    public static String sq(int s) { return "" + (char) ('a' + s % 8) + (char) ('1' + s / 8); }
    public static int parseSq(String s) { return (s.charAt(1) - '1') * 8 + (s.charAt(0) - 'a'); }

    public static Move parseMove(String s) {
        if (s == null || s.length() < 4) return null;
        try {
            int promo = 0;
            if (s.length() >= 5) promo = "  nbrq".indexOf(Character.toLowerCase(s.charAt(4)));
            return new Move(parseSq(s.substring(0, 2)), parseSq(s.substring(2, 4)), Math.max(0, promo));
        } catch (RuntimeException e) { return null; }
    }

    private static final int[][] KN = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
    private static final int[][] DIAG = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final int[][] ORTH = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    public static final class Pos {
        public final int[] b = new int[64]; // + = weiß, - = schwarz, Index = Reihe*8 + Linie (a1 = 0)
        public boolean white = true;
        public boolean wk = true, wq = true, bk = true, bq = true;
        public int ep = -1;

        public static Pos start() {
            Pos p = new Pos();
            int[] back = {R, N, B, Q, K, B, N, R};
            for (int f = 0; f < 8; f++) { p.b[f] = back[f]; p.b[8 + f] = P; p.b[48 + f] = -P; p.b[56 + f] = -back[f]; }
            return p;
        }

        public Pos copy() {
            Pos c = new Pos();
            System.arraycopy(b, 0, c.b, 0, 64);
            c.white = white; c.wk = wk; c.wq = wq; c.bk = bk; c.bq = bq; c.ep = ep;
            return c;
        }

        private static boolean on(int f, int r) { return f >= 0 && f < 8 && r >= 0 && r < 8; }

        public boolean attacked(int sq, boolean byWhite) {
            int f = sq % 8, r = sq / 8, s = byWhite ? 1 : -1;
            int pr = r - (byWhite ? 1 : -1); // Reihe, aus der ein Bauer angreift
            for (int df = -1; df <= 1; df += 2) if (on(f + df, pr) && b[pr * 8 + f + df] == s * P) return true;
            for (int[] d : KN) if (on(f + d[0], r + d[1]) && b[(r + d[1]) * 8 + f + d[0]] == s * N) return true;
            for (int df = -1; df <= 1; df++) for (int dr = -1; dr <= 1; dr++)
                if ((df != 0 || dr != 0) && on(f + df, r + dr) && b[(r + dr) * 8 + f + df] == s * K) return true;
            for (int[] d : DIAG) {
                int x = f + d[0], y = r + d[1];
                while (on(x, y)) { int v = b[y * 8 + x]; if (v != 0) { if (v == s * B || v == s * Q) return true; break; } x += d[0]; y += d[1]; }
            }
            for (int[] d : ORTH) {
                int x = f + d[0], y = r + d[1];
                while (on(x, y)) { int v = b[y * 8 + x]; if (v != 0) { if (v == s * R || v == s * Q) return true; break; } x += d[0]; y += d[1]; }
            }
            return false;
        }

        public boolean inCheck(boolean whiteSide) {
            int k = whiteSide ? K : -K;
            for (int i = 0; i < 64; i++) if (b[i] == k) return attacked(i, !whiteSide);
            return false;
        }

        private void pseudo(List<Move> out) {
            int s = white ? 1 : -1;
            for (int sq = 0; sq < 64; sq++) {
                int v = b[sq];
                if (v == 0 || (v > 0) != white) continue;
                int t = Math.abs(v), f = sq % 8, r = sq / 8;
                switch (t) {
                    case P -> {
                        int dir = white ? 1 : -1, nr = r + dir, last = white ? 7 : 0, startRow = white ? 1 : 6;
                        if (on(f, nr) && b[nr * 8 + f] == 0) {
                            addPawn(out, sq, nr * 8 + f, nr == last);
                            if (r == startRow && b[(r + 2 * dir) * 8 + f] == 0) out.add(new Move(sq, (r + 2 * dir) * 8 + f, 0));
                        }
                        for (int df = -1; df <= 1; df += 2) {
                            if (!on(f + df, nr)) continue;
                            int to = nr * 8 + f + df, tv = b[to];
                            if ((tv != 0 && (tv > 0) != white) || to == ep) addPawn(out, sq, to, nr == last);
                        }
                    }
                    case N -> { for (int[] d : KN) step(out, sq, f + d[0], r + d[1]); }
                    case B -> slide(out, sq, DIAG);
                    case R -> slide(out, sq, ORTH);
                    case Q -> { slide(out, sq, DIAG); slide(out, sq, ORTH); }
                    case K -> {
                        for (int df = -1; df <= 1; df++) for (int dr = -1; dr <= 1; dr++) if (df != 0 || dr != 0) step(out, sq, f + df, r + dr);
                        int base = white ? 0 : 56;
                        if (sq == base + 4 && !attacked(sq, !white)) {
                            boolean ks = white ? wk : bk, qs = white ? wq : bq;
                            if (ks && b[base + 5] == 0 && b[base + 6] == 0 && b[base + 7] == s * R
                                    && !attacked(base + 5, !white) && !attacked(base + 6, !white)) out.add(new Move(sq, base + 6, 0));
                            if (qs && b[base + 3] == 0 && b[base + 2] == 0 && b[base + 1] == 0 && b[base] == s * R
                                    && !attacked(base + 3, !white) && !attacked(base + 2, !white)) out.add(new Move(sq, base + 2, 0));
                        }
                    }
                    default -> { }
                }
            }
        }

        private void addPawn(List<Move> out, int from, int to, boolean promo) {
            if (promo) { out.add(new Move(from, to, Q)); out.add(new Move(from, to, R)); out.add(new Move(from, to, B)); out.add(new Move(from, to, N)); }
            else out.add(new Move(from, to, 0));
        }

        private void step(List<Move> out, int from, int f, int r) {
            if (!on(f, r)) return;
            int tv = b[r * 8 + f];
            if (tv == 0 || (tv > 0) != white) out.add(new Move(from, r * 8 + f, 0));
        }

        private void slide(List<Move> out, int from, int[][] dirs) {
            for (int[] d : dirs) {
                int f = from % 8 + d[0], r = from / 8 + d[1];
                while (on(f, r)) {
                    int tv = b[r * 8 + f];
                    if (tv == 0) out.add(new Move(from, r * 8 + f, 0));
                    else { if ((tv > 0) != white) out.add(new Move(from, r * 8 + f, 0)); break; }
                    f += d[0]; r += d[1];
                }
            }
        }

        public List<Move> legal() {
            List<Move> ps = new ArrayList<>(48), res = new ArrayList<>(48);
            pseudo(ps);
            for (Move m : ps) {
                Pos c = copy(); c.apply(m);
                if (!c.inCheck(white)) res.add(m);
            }
            return res;
        }

        /** Führt einen (legalen) Zug aus. */
        public void apply(Move m) {
            int v = b[m.from], t = Math.abs(v), s = v > 0 ? 1 : -1;
            int newEp = -1;
            if (t == P && m.to == ep && b[m.to] == 0 && m.from % 8 != m.to % 8) b[m.to - 8 * s] = 0; // en passant
            if (t == P && Math.abs(m.to - m.from) == 16) newEp = (m.from + m.to) / 2;
            b[m.to] = m.promo != 0 ? s * m.promo : v;
            b[m.from] = 0;
            if (t == K && Math.abs(m.to - m.from) == 2) { // Rochade: Turm mitziehen
                if (m.to > m.from) { b[m.to - 1] = b[m.to + 1]; b[m.to + 1] = 0; } else { b[m.to + 1] = b[m.to - 2]; b[m.to - 2] = 0; }
            }
            if (t == K) { if (s > 0) { wk = false; wq = false; } else { bk = false; bq = false; } }
            if (m.from == 0 || m.to == 0) wq = false;
            if (m.from == 7 || m.to == 7) wk = false;
            if (m.from == 56 || m.to == 56) bq = false;
            if (m.from == 63 || m.to == 63) bk = false;
            ep = newEp;
            white = !white;
        }

        /** 0 = läuft, 1 = Schachmatt (der Spieler am Zug hat verloren), 2 = Patt */
        public int status() {
            if (!legal().isEmpty()) return 0;
            return inCheck(white) ? 1 : 2;
        }
    }

    // ------------------------------------------------------------------ einfache KI
    private static final int[] VAL = {0, 100, 320, 330, 500, 900, 0};

    private static int eval(Pos p) {
        int sum = 0;
        for (int i = 0; i < 64; i++) {
            int v = p.b[i];
            if (v == 0) continue;
            int t = Math.abs(v), f = i % 8, r = i / 8;
            int s = v > 0 ? 1 : -1;
            int score = VAL[t];
            int center = 6 - (Math.abs(2 * f - 7) + Math.abs(2 * r - 7)) / 2; // 0..6
            if (t == N || t == B) score += center * 4;
            if (t == P) score += (s > 0 ? r : 7 - r) * 6 + center;
            sum += s * score;
        }
        return sum;
    }

    private static int negamax(Pos p, int depth, int alpha, int beta, int ply) {
        List<Move> moves = p.legal();
        if (moves.isEmpty()) return p.inCheck(p.white) ? -100000 + ply : 0;
        if (depth == 0) return (p.white ? 1 : -1) * eval(p);
        moves.sort((a, c) -> Integer.compare(order(p, c), order(p, a)));
        for (Move m : moves) {
            Pos c = p.copy(); c.apply(m);
            int sc = -negamax(c, depth - 1, -beta, -alpha, ply + 1);
            if (sc >= beta) return beta;
            if (sc > alpha) alpha = sc;
        }
        return alpha;
    }

    private static int order(Pos p, Move m) {
        int cap = Math.abs(p.b[m.to]);
        return (cap != 0 ? 10 * VAL[cap] - VAL[Math.abs(p.b[m.from])] : 0) + (m.promo != 0 ? 800 : 0);
    }

    /** Bester Zug nach `depth` Halbzügen (1 = leicht, 3 = stärker), oder null, wenn es keinen Zug gibt. */
    public static Move best(Pos p, int depth) {
        List<Move> moves = p.legal();
        if (moves.isEmpty()) return null;
        moves.sort((a, c) -> Integer.compare(order(p, c), order(p, a)));
        Move best = moves.get(0);
        int alpha = -1_000_000;
        java.util.Random rnd = new java.util.Random();
        for (Move m : moves) {
            Pos c = p.copy(); c.apply(m);
            int sc = -negamax(c, depth - 1, -1_000_000, -alpha, 1) + (depth <= 1 ? rnd.nextInt(30) : rnd.nextInt(3));
            if (sc > alpha) { alpha = sc; best = m; }
        }
        return best;
    }
}
