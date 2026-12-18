package de.hugosmp.hub.ui;

import de.hugosmp.hub.HubRemote;
import de.hugosmp.hub.HubTheme;
import de.hugosmp.hub.game.Casino;
import de.hugosmp.hub.game.MpNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Casino & Spiele: Spielgeld, Spielauswahl (allein oder Duell), Einladungen von anderen Spielern. */
public class CasinoScreen extends Screen {
    private static final String[][] GAMES = {
            {"BJ", "Blackjack", "21 schlagen"}, {"HL", "Höher / Tiefer", "Karte erraten"},
            {"RR", "Russisches Roulette", "6 Kammern, 1 Kugel"}, {"CH", "Schach", "gegen KI oder Spieler"}};

    private final Screen parent;
    private EditBox oppBox;
    private int x, y, w = 420, h = 320;
    private String msg = "";

    public CasinoScreen(Screen parent) { super(Component.literal("Casino")); this.parent = parent; }

    @Override
    protected void init() {
        x = (width - w) / 2; y = (height - h) / 2;
        oppBox = addRenderableWidget(UiKit.box(font, x + 16, y + 74, 170, 20, "Gegner"));
        oppBox.setHint(Component.literal("Name des Gegners")); oppBox.setMaxLength(16);
    }

    private List<String> friends() {
        List<String> l = new ArrayList<>();
        String me = Minecraft.getInstance().getUser().getName();
        for (String u : HubRemote.users) if (!u.equalsIgnoreCase(me) && l.size() < 4) l.add(u);
        return l;
    }

    private static GameBase create(String id, Screen parent, GameBase.Mp mp) {
        return switch (id) {
            case "BJ" -> new BlackjackScreen(parent, mp);
            case "HL" -> new HigherLowerScreen(parent, mp);
            case "RR" -> new RouletteScreen(parent, mp);
            default -> new ChessScreen(parent, mp);
        };
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        HubTheme t = HubTheme.I;
        g.fill(0, 0, width, height, 0x88000000);
        UiKit.gradientPanel(g, x, y, x + w, y + h, 10, HubTheme.argb(t.colorLeft, t.panelAlpha), HubTheme.argb(t.colorRight, t.panelAlpha));
        UiKit.roundBorder(g, x, y, x + w, y + h, 10, 0xFF7C8AA5);
        UiKit.roundBox(g, x + 12, y + 10, x + 40, y + 38, 8, in(mx, my, x + 12, y + 10, 28, 28) ? 0x66FFFFFF : 0x55000000, 0xFF7C8AA5);
        g.drawCenteredString(font, "<", x + 26, y + 20, 0xFFFFFFFF);
        g.drawString(font, "Casino & Spiele", x + 52, y + 20, 0xFFFFFFFF, true);
        UiKit.roundBox(g, x + w - 40, y + 10, x + w - 12, y + 38, 8, in(mx, my, x + w - 40, y + 10, 28, 28) ? 0x66FFFFFF : 0x55000000, 0xFF7C8AA5);
        g.drawCenteredString(font, "x", x + w - 26, y + 20, 0xFFFFFFFF);
        g.fill(x + 6, y + 44, x + w - 6, y + 45, 0x55FFFFFF);

        g.drawString(font, "Chips: " + Casino.C.chips, x + 16, y + 52, 0xFFFFD27A, true);
        g.drawString(font, "Siege " + Casino.C.wins + "   Niederlagen " + Casino.C.losses + "   (nur Spielgeld)", x + 110, y + 52, 0xFF9AA4B8, false);

        g.drawString(font, "Gegner für Duelle (braucht die Mod, /msg muss gehen):", x + 16, y + 64 - 0, 0xFFB8C0D0, false);
        for (var ch : children()) if (ch instanceof EditBox eb) UiKit.editBg(g, eb);
        int fx = x + 200;
        List<String> fr = friends();
        for (int i = 0; i < fr.size(); i++) {
            int bx = fx + (i % 2) * 100, by = y + 68 + (i / 2) * 22;
            UiKit.roundBox(g, bx, by, bx + 96, by + 18, 6, in(mx, my, bx, by, 96, 18) ? 0x66FFFFFF : 0x44000000, 0xFF55607A);
            g.drawCenteredString(font, UiKit.fit(font, fr.get(i), 88), bx + 48, by + 5, 0xFFFFFFFF);
        }

        g.drawString(font, "Einsatz", x + 16, y + 112, 0xFFB8C0D0, false);
        g.drawString(font, "Duell: Verlierer zahlt den Einsatz sofort per /pay", x + 16, y + 126, 0xFFFF9A6B, false);
        btn(g, x + 70, y + 106, 24, "-", mx, my);
        g.drawCenteredString(font, String.valueOf(Casino.C.stake), x + 116, y + 112, 0xFFFFD27A);
        btn(g, x + 138, y + 106, 24, "+", mx, my);

        for (int i = 0; i < GAMES.length; i++) {
            int ry = y + 136 + i * 30;
            UiKit.roundBox(g, x + 12, ry, x + w - 12, ry + 26, 8, 0x33000000, 0xFF55607A);
            g.drawString(font, GAMES[i][1], x + 22, ry + 4, 0xFFFFFFFF, false);
            g.drawString(font, GAMES[i][2], x + 22, ry + 15, 0xFF9AA4B8, false);
            btn(g, x + w - 168, ry + 3, 70, "Solo", mx, my);
            btn(g, x + w - 92, ry + 3, 74, "Duell", mx, my);
        }

        // Einladungen
        g.drawString(font, "Einladungen:", x + 16, y + 262, 0xFFB8C0D0, false);
        int n = 0;
        for (MpNet.Invite inv : MpNet.invites) {
            if (n >= 2) break;
            int ry = y + 274 + n * 20;
            g.drawString(font, UiKit.fit(font, inv.from() + " – " + MpNet.gameName(inv.game()) + " (" + inv.stake() + ", Verlierer /pay)", 230), x + 16, ry + 4, 0xFFFFFFFF, false);
            btn(g, x + w - 168, ry, 74, "Annehmen", mx, my);
            btn(g, x + w - 90, ry, 70, "Ablehnen", mx, my);
            n++;
        }
        if (MpNet.invites.isEmpty()) g.drawString(font, "keine", x + 90, y + 262, 0xFF8A93A8, false);
        btn(g, x + w - 168, y + 258 - 0, 150, "Chips zurücksetzen", mx, my);
        if (!msg.isEmpty()) g.drawString(font, UiKit.fit(font, msg, 220), x + 200, y + 112, 0xFFFFD27A, false);
        super.render(g, mx, my, dt);
    }

    private void btn(GuiGraphics g, int bx, int by, int bw, String text, int mx, int my) {
        UiKit.roundBox(g, bx, by, bx + bw, by + (bw == 24 ? 20 : 20), 7, in(mx, my, bx, by, bw, 20) ? 0x66FFFFFF : 0x66000000, 0xFF55607A);
        g.drawCenteredString(font, text, bx + bw / 2, by + 6, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        UiKit.click();
        if (in(mx, my, x + 12, y + 10, 28, 28)) { onClose(); return true; }
        if (in(mx, my, x + w - 40, y + 10, 28, 28)) { minecraft.setScreen(null); return true; }
        List<String> fr = friends();
        for (int i = 0; i < fr.size(); i++) if (in(mx, my, x + 200 + (i % 2) * 100, y + 68 + (i / 2) * 22, 96, 18)) { oppBox.setValue(fr.get(i)); return true; }
        if (in(mx, my, x + 70, y + 106, 24, 20)) { Casino.C.stake = Casino.prevStake(Casino.C.stake); Casino.save(); return true; }
        if (in(mx, my, x + 138, y + 106, 24, 20)) { Casino.C.stake = Casino.nextStake(Casino.C.stake); Casino.save(); return true; }
        if (in(mx, my, x + w - 168, y + 258, 150, 20)) { Casino.reset(); msg = "Chips auf 1000 gesetzt"; return true; }
        for (int i = 0; i < GAMES.length; i++) {
            int ry = y + 136 + i * 30;
            if (in(mx, my, x + w - 168, ry + 3, 70, 20)) { minecraft.setScreen(create(GAMES[i][0], this, null)); return true; }
            if (in(mx, my, x + w - 92, ry + 3, 74, 20)) {
                String opp = oppBox.getValue().trim();
                if (opp.isEmpty()) { msg = "Erst einen Gegner eintragen"; return true; }
                if (Casino.C.chips < Casino.C.stake) { msg = "Zu wenig Chips für diesen Einsatz"; return true; }
                long seed = System.nanoTime();
                MpNet.invite(opp, GAMES[i][0], Casino.C.stake, seed);
                minecraft.setScreen(create(GAMES[i][0], this, new GameBase.Mp(opp, true, seed, Casino.C.stake)));
                return true;
            }
        }
        int n = 0;
        for (MpNet.Invite inv : new ArrayList<>(MpNet.invites)) {
            if (n >= 2) break;
            int ry = y + 274 + n * 20;
            if (in(mx, my, x + w - 168, ry, 74, 20)) {
                if (Casino.C.chips < inv.stake()) { msg = "Zu wenig Chips (" + inv.stake() + " nötig)"; return true; }
                MpNet.invites.remove(inv);
                MpNet.send(inv.from(), "ACC", "");
                minecraft.setScreen(create(inv.game(), this, new GameBase.Mp(inv.from(), false, inv.seed(), inv.stake())));
                return true;
            }
            if (in(mx, my, x + w - 90, ry, 70, 20)) { MpNet.invites.remove(inv); MpNet.send(inv.from(), "DEC", ""); return true; }
            n++;
        }
        return super.mouseClicked(e, dbl);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    private static boolean in(double mx, double my, int rx, int ry, int rw, int rh) { return mx >= rx && mx < rx + rw && my >= ry && my < ry + rh; }
}
