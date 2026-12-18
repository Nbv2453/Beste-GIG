package de.hugosmp.hub.ui;

import de.hugosmp.hub.game.Cards;
import de.hugosmp.hub.game.Casino;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Höher/Tiefer: Ist die nächste Karte höher oder tiefer? Allein: Serie aufbauen und auszahlen (je Treffer +50 % vom Einsatz).
 * Duell: abwechselnd raten auf denselben Karten, wer zuerst falsch liegt, verliert den Einsatz.
 */
public class HigherLowerScreen extends GameBase {
    private int[] deck;
    private int idx, streak, turn;
    private final int[] score = new int[2];
    private boolean over;
    private long seed, stake;
    private String msg = "";
    private int shown = -1; // zuletzt aufgedeckte Karte nach einem Rateversuch
    private final int me, opp;

    public HigherLowerScreen(Screen parent, Mp mp) {
        super("Höher / Tiefer", parent, mp, 420, 280);
        stake = mp != null ? mp.stake() : Casino.C.stake;
        seed = mp != null ? mp.seed() : System.nanoTime();
        me = (mp == null || mp.host()) ? 0 : 1; opp = 1 - me;
    }

    @Override
    protected void startGame() {
        if (mp == null) stake = Casino.C.stake;
        over = false; finished = false; idx = 0; streak = 0; turn = 0; score[0] = score[1] = 0; msg = ""; status = ""; shown = -1;
        if (mp == null && Casino.C.chips < stake) { over = true; finished = true; status = "Zu wenig Chips – im Casino-Menü zurücksetzen oder Einsatz senken"; }
        deck = Cards.deck(seed, 5);
    }

    private boolean myTurn() { return !over && !waiting && (mp == null || turn == me); }

    private void guess(int p, boolean higher) {
        if (over) return;
        int cur = Cards.value(deck[idx]), next = Cards.value(deck[idx + 1]);
        shown = deck[idx + 1];
        boolean equal = next == cur, right = higher ? next > cur : next < cur;
        idx++;
        if (mp == null) {
            if (equal) msg = "Gleich – weiter geht's";
            else if (right) { streak++; msg = "Richtig! Serie " + streak; }
            else { over = true; finished = true; Casino.result(-1, stake); msg = "Falsch – Einsatz verloren (−" + stake + ")"; }
            if (!over && idx >= 51) cashOut();
        } else {
            if (equal) msg = "Gleich – weiter";
            else if (right) { score[p]++; msg = (p == me ? "Du liegst" : mp.opponent() + " liegt") + " richtig"; }
            else {
                over = true; finished = true;
                settle(p == me ? -1 : 1, stake);
                msg = p == me ? "Falsch – du verlierst −" + stake : mp.opponent() + " lag falsch – du gewinnst +" + stake;
            }
            if (!over) { turn = 1 - turn; if (idx >= 51) { over = true; finished = true; int s = Integer.compare(score[me], score[opp]); settle(s, stake); msg = s == 0 ? "Unentschieden" : s > 0 ? "Du gewinnst nach Punkten" : "Du verlierst nach Punkten"; } }
        }
    }

    private void cashOut() {
        if (over || mp != null) return;
        long profit = stake * streak / 2;
        over = true; finished = true;
        Casino.result(profit > 0 ? 1 : 0, profit);
        msg = profit > 0 ? "Ausgezahlt: +" + profit : "Ausgezahlt ohne Gewinn";
    }

    @Override
    protected void gameMessage(String type, String data) {
        if (type.equals("NEW")) { try { seed = Long.parseLong(data); } catch (NumberFormatException e) { return; } startGame(); return; }
        if (type.equals("G") && !over && turn == opp) guess(opp, data.equals("H"));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        base(g, mx, my);
        if (!waiting && deck != null) {
            int cx = x + w / 2;
            drawCard(g, cx - 40, y + 62, deck[Math.min(idx, 51)], false);
            if (shown >= 0 && idx > 0) { g.drawString(font, "zuvor", cx + 10, y + 62, 0xFF9AA4B8, false); drawCard(g, cx + 10, y + 74, deck[idx - 1], false); }
            g.drawString(font, "Aktuelle Karte", cx - 40, y + 50, 0xFFB8C0D0, false);
            if (mp == null) g.drawString(font, "Serie: " + streak + "   Auszahlung: " + (stake + stake * streak / 2), x + 20, y + 130, 0xFFFFFFFF, false);
            else g.drawString(font, "Punkte  Du " + score[me] + " : " + score[opp] + " " + mp.opponent() + "   Am Zug: " + (turn == me ? "du" : mp.opponent()), x + 20, y + 130, 0xFFFFFFFF, false);
            g.drawString(font, "Einsatz " + stake + "   Karten übrig: " + (51 - idx), x + 20, y + 146, 0xFFFFD27A, false);
            g.drawCenteredString(font, msg.isEmpty() ? status : msg, cx, y + 170, over ? (msg.contains("−") || msg.contains("verl") ? 0xFFFF6B7A : 0xFF6BE675) : 0xFFFFFFFF);
            boolean can = myTurn();
            btn(g, x + 20, y + h - 70, 120, "Höher", mx, my, can);
            btn(g, x + 150, y + h - 70, 120, "Tiefer", mx, my, can);
            btn(g, x + 280, y + h - 70, 120, "Auszahlen", mx, my, can && mp == null && streak > 0);
            boolean canChange = mp == null && over;
            btn(g, x + 20, y + h - 36, 24, "-", mx, my, canChange);
            btn(g, x + 48, y + h - 36, 24, "+", mx, my, canChange);
            btn(g, x + 280, y + h - 36, 120, "Nochmal", mx, my, over && (mp == null || mp.host()));
        }
        super.render(g, mx, my, dt);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        if (mouseBase(mx, my)) return true;
        if (waiting || deck == null) return true;
        if (myTurn()) {
            if (in(mx, my, x + 20, y + h - 70, 120, 20)) { send("G", "H"); guess(me, true); return true; }
            if (in(mx, my, x + 150, y + h - 70, 120, 20)) { send("G", "L"); guess(me, false); return true; }
            if (mp == null && streak > 0 && in(mx, my, x + 280, y + h - 70, 120, 20)) { cashOut(); return true; }
        }
        if (mp == null && over) {
            if (in(mx, my, x + 20, y + h - 36, 24, 20)) { Casino.C.stake = Casino.prevStake(Casino.C.stake); stake = Casino.C.stake; Casino.save(); return true; }
            if (in(mx, my, x + 48, y + h - 36, 24, 20)) { Casino.C.stake = Casino.nextStake(Casino.C.stake); stake = Casino.C.stake; Casino.save(); return true; }
        }
        if (over && (mp == null || mp.host()) && in(mx, my, x + 280, y + h - 36, 120, 20)) {
            seed = System.nanoTime();
            if (mp != null) send("NEW", String.valueOf(seed));
            startGame();
            return true;
        }
        return super.mouseClicked(e, dbl);
    }
}
