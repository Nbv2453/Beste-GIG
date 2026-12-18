package de.hugosmp.hub.ui;

import de.hugosmp.hub.game.BlackjackGame;
import de.hugosmp.hub.game.Casino;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

/** Blackjack gegen den Geber, allein oder als Duell (beide gegen denselben Geber, wer besser abschneidet, gewinnt den Einsatz). */
public class BlackjackScreen extends GameBase {
    private BlackjackGame game;
    private long seed, stake;
    private final int me, opp;
    private boolean settled = false;
    private String result = "";

    public BlackjackScreen(Screen parent, Mp mp) {
        super("Blackjack", parent, mp, 420, 300);
        stake = mp != null ? mp.stake() : Casino.C.stake;
        seed = mp != null ? mp.seed() : System.nanoTime();
        me = (mp == null || mp.host()) ? 0 : 1;
        opp = 1 - me;
    }

    @Override
    protected void startGame() {
        status = ""; result = ""; settled = false; finished = false;
        if (mp == null) stake = Casino.C.stake;
        if (mp == null && Casino.C.chips < stake) {
            game = null; finished = true; status = "Zu wenig Chips – im Casino-Menü zurücksetzen oder Einsatz senken";
            return;
        }
        game = new BlackjackGame(seed, mp == null ? 1 : 2);
        check();
    }

    private void check() {
        if (game == null || settled || !game.allDone()) return;
        game.playDealer();
        settled = true; finished = true;
        if (mp == null) {
            int sc = game.score(0);
            switch (sc) {
                case 3 -> { Casino.result(1, stake * 3 / 2); result = "Blackjack! +" + (stake * 3 / 2); }
                case 2 -> { Casino.result(1, stake); result = "Gewonnen! +" + stake; }
                case 1 -> { Casino.result(0, 0); result = "Unentschieden"; }
                default -> { Casino.result(-1, stake); result = "Verloren −" + stake; }
            }
        } else {
            int a = game.score(me), b = game.score(opp);
            int sign = Integer.compare(a, b);
            settle(sign, stake);
            result = sign > 0 ? "Du gewinnst das Duell! +" + stake : sign < 0 ? mp.opponent() + " gewinnt. −" + stake : "Duell unentschieden";
        }
    }

    private void hit() { if (game != null && !settled && !game.done[me]) { game.hit(me); send("HIT", ""); check(); } }
    private void stand() { if (game != null && !settled && !game.done[me]) { game.stand(me); send("STAND", ""); check(); } }

    @Override
    protected void gameMessage(String type, String data) {
        if (type.equals("NEW")) { try { seed = Long.parseLong(data); } catch (NumberFormatException e) { return; } startGame(); return; }
        if (game == null) return;
        if (type.equals("HIT")) game.hit(opp);
        else if (type.equals("STAND")) game.stand(opp);
        check();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        base(g, mx, my);
        if (!waiting) {
            if (game != null) {
                g.drawString(font, "Geber", x + 20, y + 52, 0xFFB8C0D0, false);
                drawHand(g, x + 20, y + 64, game.dealer, game.dealerPlayed ? -1 : 1);
                if (game.dealerPlayed) g.drawString(font, "Summe " + BlackjackGame.total(game.dealer), x + 20 + game.dealer.size() * 22 + 20, y + 80, 0xFFFFFFFF, false);
                int ry = y + 118;
                if (mp != null) {
                    g.drawString(font, mp.opponent(), x + 20, ry - 12, 0xFFB8C0D0, false);
                    boolean show = game.done[opp] || settled;
                    drawHand(g, x + 20, ry, game.hands.get(opp), show ? -1 : 1);
                    g.drawString(font, show ? "Summe " + total(game, opp) : game.done[opp] ? "" : "denkt nach …", x + 20 + game.hands.get(opp).size() * 22 + 20, ry + 16, 0xFFFFFFFF, false);
                    ry += 74;
                } else ry += 20;
                g.drawString(font, "Du", x + 20, ry - 12, 0xFFB8C0D0, false);
                drawHand(g, x + 20, ry, game.hands.get(me), -1);
                g.drawString(font, "Summe " + total(game, me) + (game.done[me] && !settled ? "  (wartet)" : ""), x + 20 + game.hands.get(me).size() * 22 + 20, ry + 16, 0xFFFFFFFF, false);
            }
            if (!result.isEmpty()) g.drawCenteredString(font, result, x + w / 2, y + h - 62, result.startsWith("Verl") || result.contains("gewinnt.") ? 0xFFFF6B7A : 0xFF6BE675);
            else if (!status.isEmpty()) g.drawCenteredString(font, status, x + w / 2, y + h - 62, 0xFFFFD27A);
            boolean playing = game != null && !settled && !game.done[me];
            btn(g, x + 20, y + h - 34, 90, "Karte", mx, my, playing);
            btn(g, x + 118, y + h - 34, 90, "Halten", mx, my, playing);
            String st = "Einsatz " + stake;
            g.drawString(font, st, x + w - 20 - font.width(st), y + h - 54, 0xFFFFD27A, false);
            boolean canChange = mp == null && (settled || game == null || finished);
            btn(g, x + w - 200, y + h - 34, 24, "-", mx, my, canChange);
            btn(g, x + w - 172, y + h - 34, 24, "+", mx, my, canChange);
            btn(g, x + w - 140, y + h - 34, 120, "Nochmal", mx, my, (settled || game == null) && (mp == null || mp.host()));
        }
        super.render(g, mx, my, dt);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        if (mouseBase(mx, my)) return true;
        if (waiting) return true;
        boolean playing = game != null && !settled && !game.done[me];
        if (playing && in(mx, my, x + 20, y + h - 34, 90, 20)) { hit(); return true; }
        if (playing && in(mx, my, x + 118, y + h - 34, 90, 20)) { stand(); return true; }
        boolean canChange = mp == null && (settled || game == null || finished);
        if (canChange && in(mx, my, x + w - 200, y + h - 34, 24, 20)) { Casino.C.stake = Casino.prevStake(Casino.C.stake); stake = Casino.C.stake; Casino.save(); return true; }
        if (canChange && in(mx, my, x + w - 172, y + h - 34, 24, 20)) { Casino.C.stake = Casino.nextStake(Casino.C.stake); stake = Casino.C.stake; Casino.save(); return true; }
        if ((settled || game == null) && (mp == null || mp.host()) && in(mx, my, x + w - 140, y + h - 34, 120, 20)) {
            seed = System.nanoTime();
            if (mp != null) send("NEW", String.valueOf(seed));
            startGame();
            return true;
        }
        return super.mouseClicked(e, dbl);
    }
}
