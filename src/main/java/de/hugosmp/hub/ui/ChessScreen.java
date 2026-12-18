package de.hugosmp.hub.ui;

import de.hugosmp.hub.game.Casino;
import de.hugosmp.hub.game.ChessEngine;
import de.hugosmp.hub.game.ChessPieces;
import de.hugosmp.hub.game.ChessEngine.Move;
import de.hugosmp.hub.game.ChessEngine.Pos;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Schach: allein gegen eine einfache KI oder im Duell gegen einen anderen Spieler mit der Mod. */
public class ChessScreen extends GameBase {
    private int cell = 32;

    private Pos pos = Pos.start();
    private List<Move> legal;
    private int sel = -1, lastFrom = -1, lastTo = -1, moves = 0, depth = 2;
    private boolean meWhite = true, over = false, aiRunning = false;
    private volatile Move aiMove;
    private String result = "";
    private long stake;

    public ChessScreen(Screen parent, Mp mp) {
        super("Schach", parent, mp, 440, 330);
        stake = mp != null ? mp.stake() : Casino.C.stake;
        meWhite = mp == null || mp.host();
    }

    @Override
    protected void init() {
        cell = Math.max(20, Math.min(36, (height - 110) / 8));
        w = 8 * cell + 32 + 16 + 150; h = 8 * cell + 78;
        super.init();
    }

    @Override
    protected void startGame() {
        if (mp == null) stake = Casino.C.stake;
        pos = Pos.start(); legal = pos.legal(); sel = -1; lastFrom = lastTo = -1; moves = 0; over = false; finished = false; result = ""; status = ""; aiRunning = false; aiMove = null;
        if (mp == null && Casino.C.chips < stake) { over = true; finished = true; status = "Zu wenig Chips – im Casino-Menü zurücksetzen oder Einsatz senken"; return; }
        maybeAi();
    }

    private boolean myTurn() { return !over && !waiting && pos.white == meWhite && (mp != null || !aiRunning); }

    private void maybeAi() {
        if (mp != null || over || pos.white == meWhite || aiRunning) return;
        aiRunning = true; aiMove = null;
        Pos snap = pos.copy(); int d = depth;
        CompletableFuture.runAsync(() -> aiMove = ChessEngine.best(snap, d));
    }

    @Override
    public void tick() {
        if (aiRunning && aiMove != null) {
            Move m = aiMove; aiMove = null; aiRunning = false;
            if (!over && legal.contains(m)) play(m, false);
        }
    }

    private void play(Move m, boolean local) {
        pos.apply(m); moves++;
        lastFrom = m.from; lastTo = m.to; sel = -1;
        legal = pos.legal();
        if (local) send("MV", m.toString());
        int st = pos.status();
        if (st != 0) {
            over = true; finished = true;
            if (st == 2) { Casino.result(0, 0); result = "Patt – Unentschieden"; }
            else { boolean iWin = meWhite != pos.white; settle(iWin ? 1 : -1, stake); result = iWin ? "Schachmatt – du gewinnst! +" + stake : "Schachmatt – du verlierst. −" + stake; }
        } else maybeAi();
    }

    private void resign() {
        if (over || waiting) return;
        over = true; finished = true; settle(-1, stake); result = "Aufgegeben −" + stake;
        send("RS", "");
    }

    @Override
    protected void gameMessage(String type, String data) {
        switch (type) {
            case "MV" -> {
                Move m = ChessEngine.parseMove(data);
                if (m != null && !over && pos.white != meWhite && legal.contains(m)) play(m, false);
            }
            case "RS" -> { if (!over) { over = true; finished = true; Casino.result(1, stake); result = mp.opponent() + " gibt auf – du gewinnst +" + stake; } }
            case "NEW" -> startGame();
            default -> { }
        }
    }

    // ------------------------------------------------------------------ Zeichnen
    private int bx() { return x + 16; }
    private int by() { return y + 54; }
    private boolean flip() { return !meWhite; }

    private int sqAt(double mx, double my) {
        int col = (int) Math.floor((mx - bx()) / cell), row = (int) Math.floor((my - by()) / cell);
        if (col < 0 || col > 7 || row < 0 || row > 7) return -1;
        int f = flip() ? 7 - col : col, r = flip() ? row : 7 - row;
        return r * 8 + f;
    }

    private void drawPiece(GuiGraphics g, int px, int py, int piece) {
        int[] img = ChessPieces.image(piece, cell);
        for (int r = 0; r < cell; r++) {
            int c = 0;
            while (c < cell) {
                int v = img[r * cell + c];
                if ((v >>> 24) == 0) { c++; continue; }
                int st = c;
                while (c < cell && img[r * cell + c] == v) c++;
                g.fill(px + st, py + r, px + c, py + r + 1, v);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        base(g, mx, my);
        if (!waiting) {
            int kingSq = -1;
            if (!over && pos.inCheck(pos.white)) for (int i = 0; i < 64; i++) if (pos.b[i] == (pos.white ? ChessEngine.K : -ChessEngine.K)) kingSq = i;
            final int LIGHT = 0xFFEEEED2, DARK = 0xFF769656;
            for (int row = 0; row < 8; row++) for (int col = 0; col < 8; col++) {
                int f = flip() ? 7 - col : col, r = flip() ? row : 7 - row, sq = r * 8 + f;
                int sx = bx() + col * cell, sy = by() + row * cell;
                boolean light = (f + r) % 2 == 1;
                int c = light ? LIGHT : DARK;
                if (sq == lastFrom || sq == lastTo || sq == sel) c = light ? 0xFFF5F682 : 0xFFBBCB2B;
                if (sq == kingSq) c = light ? 0xFFF08A80 : 0xFFD9604F;
                g.fill(sx, sy, sx + cell, sy + cell, c);
                int txt = light ? DARK : LIGHT;
                if (col == 0) g.drawString(font, String.valueOf(r + 1), sx + 2, sy + 2, txt, false);
                if (row == 7) g.drawString(font, String.valueOf((char) ('a' + f)), sx + cell - 7, sy + cell - 9, txt, false);
                if (pos.b[sq] != 0) drawPiece(g, sx, sy, pos.b[sq]);
                if (sel >= 0) for (Move m : legal) if (m.from == sel && m.to == sq) {
                    if (pos.b[sq] != 0) UiKit.roundBorder(g, sx + 1, sy + 1, sx + cell - 1, sy + cell - 1, cell / 2 - 1, 0x55000000);
                    else { int d = Math.max(3, cell / 6); UiKit.roundFill(g, sx + cell / 2 - d, sy + cell / 2 - d, sx + cell / 2 + d, sy + cell / 2 + d, d, 0x33000000); }
                    break;
                }
            }

            int sx = bx() + 8 * cell + 16, sw = x + w - 12 - sx;
            g.drawString(font, "Du: " + (meWhite ? "Weiß" : "Schwarz"), sx, y + 56, 0xFFFFFFFF, false);
            String turn = over ? "Ende" : (pos.white == meWhite ? "du bist dran" : mp != null ? mp.opponent() + " zieht" : aiRunning ? "KI denkt …" : "KI");
            g.drawString(font, UiKit.fit(font, "Am Zug: " + turn, sw), sx, y + 70, 0xFFB8C0D0, false);
            if (!over && pos.inCheck(pos.white)) g.drawString(font, "Schach!", sx, y + 84, 0xFFFF6B7A, false);
            g.drawString(font, "Einsatz " + stake, sx, y + 98, 0xFFFFD27A, false);
            if (!result.isEmpty()) g.drawWordWrap(font, net.minecraft.network.chat.Component.literal(result), sx, y + 114, sw, result.contains("verlierst") || result.contains("−") ? 0xFFFF6B7A : 0xFF6BE675);
            else if (!status.isEmpty()) g.drawWordWrap(font, net.minecraft.network.chat.Component.literal(status), sx, y + 114, sw, 0xFFFFD27A);

            int by2 = y + h - 140;
            btn(g, sx, by2, sw, "Aufgeben", mx, my, !over);
            btn(g, sx, by2 + 26, sw, over ? "Neues Spiel" : "Neues Spiel", mx, my, over && (mp == null || mp.host()));
            if (mp == null) {
                btn(g, sx, by2 + 52, sw, "KI: " + new String[]{"", "leicht", "mittel", "stark"}[depth], mx, my, moves == 0 || over);
                btn(g, sx, by2 + 78, sw, "Seite: " + (meWhite ? "Weiß" : "Schwarz"), mx, my, moves == 0 || over);
                btn(g, sx, by2 + 104 - 0, 24, "-", mx, my, moves == 0 || over);
                btn(g, sx + 28, by2 + 104 - 0, 24, "+", mx, my, moves == 0 || over);
            }
        }
        super.render(g, mx, my, dt);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        if (mouseBase(mx, my)) return true;
        if (waiting) return true;
        int sx = bx() + 8 * cell + 16, sw = x + w - 12 - sx, by2 = y + h - 140;
        if (!over && in(mx, my, sx, by2, sw, 20)) { resign(); return true; }
        if (over && (mp == null || mp.host()) && in(mx, my, sx, by2 + 26, sw, 20)) {
            if (mp != null) send("NEW", "");
            startGame();
            return true;
        }
        if (mp == null && (moves == 0 || over)) {
            if (in(mx, my, sx, by2 + 52, sw, 20)) { depth = depth % 3 + 1; return true; }
            if (in(mx, my, sx, by2 + 78, sw, 20)) { meWhite = !meWhite; startGame(); return true; }
            if (in(mx, my, sx, by2 + 104, 24, 20)) { Casino.C.stake = Casino.prevStake(Casino.C.stake); stake = Casino.C.stake; Casino.save(); return true; }
            if (in(mx, my, sx + 28, by2 + 104, 24, 20)) { Casino.C.stake = Casino.nextStake(Casino.C.stake); stake = Casino.C.stake; Casino.save(); return true; }
        }
        if (myTurn()) {
            int sq = sqAt(mx, my);
            if (sq >= 0) {
                if (sel >= 0) {
                    Move pick = null;
                    for (Move m : legal) if (m.from == sel && m.to == sq && (m.promo == 0 || m.promo == ChessEngine.Q)) { pick = m; break; }
                    if (pick != null) { play(pick, true); return true; }
                }
                int v = pos.b[sq];
                sel = (v != 0 && (v > 0) == pos.white) ? sq : -1;
                return true;
            }
        }
        return super.mouseClicked(e, dbl);
    }
}
