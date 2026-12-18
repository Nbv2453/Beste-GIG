package de.hugosmp.hub.ui;

import de.hugosmp.hub.HubTheme;
import de.hugosmp.hub.game.BlackjackGame;
import de.hugosmp.hub.game.Cards;
import de.hugosmp.hub.game.Casino;
import de.hugosmp.hub.game.MpNet;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Gemeinsame Basis aller Casino-Spiele: Rahmen, Kopfzeile, Chips, Karten zeichnen und Duell-Nachrichten. */
public abstract class GameBase extends Screen implements MpNet.Listener {
    /** Duell-Daten: Gegner, ob wir die Einladung verschickt haben, Seed (für identische Karten) und Einsatz. */
    public record Mp(String opponent, boolean host, long seed, long stake) {}

    protected final Screen parent;
    protected final Mp mp;
    protected final String heading;
    protected int x, y, w, h;
    protected boolean waiting, finished = false, begun = false;
    protected String status = "";

    protected GameBase(String heading, Screen parent, Mp mp, int w, int h) {
        super(Component.literal(heading));
        this.heading = heading; this.parent = parent; this.mp = mp; this.w = w; this.h = h;
        this.waiting = mp != null && mp.host();
    }

    protected abstract void startGame();
    protected abstract void gameMessage(String type, String data);
    /** Der Gegner ist gegangen, während das Spiel lief: wir gewinnen. */
    protected void opponentQuit() { finished = true; Casino.result(1, mp.stake()); }

    /** Ergebnis verbuchen. Im Duell zahlt der Verlierer den Einsatz sofort per /pay an den Gegner. */
    protected void settle(int sign, long amount) {
        Casino.result(sign, amount);
        if (mp != null && sign < 0) MpNet.pay(mp.opponent(), amount);
    }

    @Override
    protected void init() {
        x = (width - w) / 2; y = (height - h) / 2;
        MpNet.listener = this;
        if (!begun) { begun = true; if (!waiting) startGame(); }
    }

    protected void send(String type, String data) { if (mp != null) MpNet.send(mp.opponent(), type, data); }

    @Override
    public void onMessage(String from, String type, String data) {
        if (mp == null || !from.equalsIgnoreCase(mp.opponent())) return;
        switch (type) {
            case "ACC" -> { if (waiting) { waiting = false; startGame(); } }
            case "DEC" -> { status = from + " hat abgelehnt"; waiting = false; finished = true; }
            case "QUIT" -> { if (!finished) { status = from + " hat das Spiel verlassen – du gewinnst"; opponentQuit(); } }
            default -> gameMessage(type, data);
        }
    }

    @Override
    public void removed() {
        if (MpNet.listener == this) MpNet.listener = null;
        if (mp != null && !finished && !waiting) {
            send("QUIT", "");
            finished = true;
            settle(-1, mp.stake()); // Spiel verlassen = aufgegeben
        }
    }

    // ------------------------------------------------------------------ Zeichnen
    protected void base(GuiGraphics g, int mx, int my) {
        HubTheme t = HubTheme.I;
        g.fill(0, 0, width, height, 0x88000000);
        UiKit.gradientPanel(g, x, y, x + w, y + h, 10, HubTheme.argb(t.colorLeft, t.panelAlpha), HubTheme.argb(t.colorRight, t.panelAlpha));
        UiKit.roundBorder(g, x, y, x + w, y + h, 10, 0xFF7C8AA5);
        UiKit.roundBox(g, x + 12, y + 10, x + 40, y + 38, 8, in(mx, my, x + 12, y + 10, 28, 28) ? 0x66FFFFFF : 0x55000000, 0xFF7C8AA5);
        g.drawCenteredString(font, "<", x + 26, y + 20, 0xFFFFFFFF);
        g.drawString(font, heading + (mp != null ? "  (Duell gegen " + mp.opponent() + ")" : ""), x + 52, y + 20, 0xFFFFFFFF, true);
        UiKit.roundBox(g, x + w - 40, y + 10, x + w - 12, y + 38, 8, in(mx, my, x + w - 40, y + 10, 28, 28) ? 0x66FFFFFF : 0x55000000, 0xFF7C8AA5);
        g.drawCenteredString(font, "x", x + w - 26, y + 20, 0xFFFFFFFF);
        String chips = "Chips: " + Casino.C.chips;
        g.drawString(font, chips, x + w - 50 - font.width(chips), y + 20, 0xFFFFD27A, false);
        g.fill(x + 6, y + 44, x + w - 6, y + 45, 0x55FFFFFF);
        if (waiting) {
            g.drawCenteredString(font, "Warte auf " + mp.opponent() + " …", x + w / 2, y + h / 2 - 10, 0xFFFFFFFF);
            g.drawCenteredString(font, "Die Einladung wurde geschickt (Hub → Casino beim Gegner).", x + w / 2, y + h / 2 + 4, 0xFF9AA4B8);
        }
    }

    protected void btn(GuiGraphics g, int bx, int by, int bw, String text, int mx, int my, boolean enabled) {
        boolean hov = enabled && in(mx, my, bx, by, bw, 20);
        UiKit.roundBox(g, bx, by, bx + bw, by + 20, 7, hov ? 0x66FFFFFF : enabled ? 0x66000000 : 0x33000000, enabled ? 0xFF55607A : 0xFF3A4152);
        g.drawCenteredString(font, text, bx + bw / 2, by + 6, enabled ? 0xFFFFFFFF : 0xFF6B7488);
    }

    /** Spielkarte 30×42 (oder Rückseite). */
    protected void drawCard(GuiGraphics g, int cx, int cy, int card, boolean faceDown) {
        if (faceDown || card < 0) {
            UiKit.roundBox(g, cx, cy, cx + 30, cy + 42, 5, 0xFF2B4C8C, 0xFFB8C0D0);
            UiKit.roundBox(g, cx + 4, cy + 4, cx + 26, cy + 38, 3, 0xFF1D3466, 0xFF5C78B0);
            return;
        }
        UiKit.roundBox(g, cx, cy, cx + 30, cy + 42, 5, 0xFFF4F4F4, 0xFF9AA4B8);
        int col = Cards.red(card) ? 0xFFD03A3A : 0xFF222222;
        g.drawString(font, Cards.rankLabel(card), cx + 4, cy + 4, col, false);
        g.drawString(font, Cards.suitLabel(card), cx + 4, cy + 15, col, false);
        g.drawString(font, Cards.suitLabel(card), cx + 17, cy + 29, col, false);
    }

    protected void drawHand(GuiGraphics g, int cx, int cy, java.util.List<Integer> hand, int hiddenFrom) {
        for (int i = 0; i < hand.size(); i++) drawCard(g, cx + i * 22, cy, hand.get(i), hiddenFrom >= 0 && i >= hiddenFrom);
    }

    protected boolean mouseBase(double mx, double my) {
        UiKit.click();
        if (in(mx, my, x + 12, y + 10, 28, 28)) { onClose(); return true; }
        if (in(mx, my, x + w - 40, y + 10, 28, 28)) { minecraft.setScreen(null); return true; }
        return false;
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    protected static boolean in(double mx, double my, int rx, int ry, int rw, int rh) { return mx >= rx && mx < rx + rw && my >= ry && my < ry + rh; }

    protected static String total(BlackjackGame game, int p) { return String.valueOf(BlackjackGame.total(game.hands.get(p))); }
}
