package de.hugosmp.hub.ui;

import de.hugosmp.hub.HubTheme;
import de.hugosmp.hub.game.Casino;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.Random;

/** Russisches Roulette (nur Spielgeld, nur ein Spiel): 6 Kammern, 1 Kugel. Abwechselnd abdrücken, wen es trifft, verliert. */
public class RouletteScreen extends GameBase {
    private long seed, stake;
    private int spins, bullet, pos, turn;
    private boolean over;
    private int loser = -1, botDelay = 0;
    private String msg = "";
    private final int me, opp;

    public RouletteScreen(Screen parent, Mp mp) {
        super("Russisches Roulette", parent, mp, 420, 290);
        stake = mp != null ? mp.stake() : Casino.C.stake;
        seed = mp != null ? mp.seed() : System.nanoTime();
        me = (mp == null || mp.host()) ? 0 : 1; opp = 1 - me;
    }

    private String name(int p) { return p == me ? "Du" : (mp != null ? mp.opponent() : "Hugo-Bot"); }
    private void load() { bullet = new Random(seed * 31 + spins).nextInt(6); pos = 0; }

    @Override
    protected void startGame() {
        if (mp == null) stake = Casino.C.stake;
        spins = 0; turn = 0; over = false; finished = false; loser = -1; msg = (mp == null ? "Du beginnst." : mp.host() ? "Du beginnst." : mp.opponent() + " beginnt."); status = ""; botDelay = 0;
        load();
        if (mp == null && Casino.C.chips < stake) { over = true; finished = true; status = "Zu wenig Chips – im Casino-Menü zurücksetzen oder Einsatz senken"; }
    }

    private void pull(int p) {
        if (over || p != turn) return;
        if (pos == bullet) {
            over = true; finished = true; loser = p;
            settle(p == me ? -1 : 1, stake);
            msg = "BANG! " + name(p) + (p == me ? " triffst" : " trifft") + " es. " + (p == me ? "−" : "+") + stake;
            try { minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, 1.0F)); } catch (Throwable ignored) { }
        } else {
            pos++; turn = 1 - turn;
            msg = "Klick – " + name(p) + (p == me ? " überlebst" : " überlebt") + ".";
        }
        botDelay = 0;
    }

    private void spin(int p) {
        if (over || p != turn) return;
        spins++; load();
        msg = name(p) + (p == me ? " drehst" : " dreht") + " die Trommel.";
    }

    @Override
    public void tick() {
        if (mp == null && !over && !waiting && turn == 1 && ++botDelay > 24) pull(1);
    }

    @Override
    protected void gameMessage(String type, String data) {
        switch (type) {
            case "NEW" -> { try { seed = Long.parseLong(data); } catch (NumberFormatException e) { return; } startGame(); }
            case "P" -> pull(opp);
            case "S" -> spin(opp);
            default -> { }
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        base(g, mx, my);
        if (!waiting) {
            HubTheme t = HubTheme.I;
            int cx = x + w / 2, cy = y + 120;
            UiKit.roundBox(g, cx - 52, cy - 52, cx + 52, cy + 52, 52, 0x66000000, 0xFF55607A);
            for (int i = 0; i < 6; i++) {
                double a = Math.toRadians(i * 60 - 90);
                int px = cx + (int) Math.round(Math.cos(a) * 34), py = cy + (int) Math.round(Math.sin(a) * 34);
                int col = i < pos ? 0xFF3A4152 : (i == pos && !over ? HubTheme.argb(t.accent, 255) : 0xFF8A93A8);
                if (over && i == bullet) col = 0xFFFF4D4D;
                UiKit.roundFill(g, px - 9, py - 9, px + 9, py + 9, 9, col);
            }
            g.drawCenteredString(font, "Kammer " + Math.min(pos + 1, 6) + " / 6", cx, cy - 4, 0xFFFFFFFF);
            g.drawCenteredString(font, msg, cx, y + 190, over ? (loser == me ? 0xFFFF6B7A : 0xFF6BE675) : 0xFFFFFFFF);
            if (!status.isEmpty()) g.drawCenteredString(font, status, cx, y + 204, 0xFFFFD27A);
            if (!over) g.drawCenteredString(font, "Am Zug: " + name(turn), cx, y + 216, 0xFFB8C0D0);
            boolean can = !over && turn == me;
            btn(g, x + 20, y + h - 36, 110, "Abdrücken", mx, my, can);
            btn(g, x + 138, y + h - 36, 110, "Trommel drehen", mx, my, can);
            String st = "Einsatz " + stake;
            g.drawString(font, st, x + w - 20 - font.width(st), y + h - 60, 0xFFFFD27A, false);
            boolean canChange = mp == null && over;
            btn(g, x + w - 200, y + h - 36, 24, "-", mx, my, canChange);
            btn(g, x + w - 172, y + h - 36, 24, "+", mx, my, canChange);
            btn(g, x + w - 140, y + h - 36, 120, "Nochmal", mx, my, over && (mp == null || mp.host()));
        }
        super.render(g, mx, my, dt);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        if (mouseBase(mx, my)) return true;
        if (waiting) return true;
        if (!over && turn == me) {
            if (in(mx, my, x + 20, y + h - 36, 110, 20)) { send("P", ""); pull(me); return true; }
            if (in(mx, my, x + 138, y + h - 36, 110, 20)) { send("S", ""); spin(me); return true; }
        }
        if (mp == null && over) {
            if (in(mx, my, x + w - 200, y + h - 36, 24, 20)) { Casino.C.stake = Casino.prevStake(Casino.C.stake); stake = Casino.C.stake; Casino.save(); return true; }
            if (in(mx, my, x + w - 172, y + h - 36, 24, 20)) { Casino.C.stake = Casino.nextStake(Casino.C.stake); stake = Casino.C.stake; Casino.save(); return true; }
        }
        if (over && (mp == null || mp.host()) && in(mx, my, x + w - 140, y + h - 36, 120, 20)) {
            seed = System.nanoTime();
            if (mp != null) send("NEW", String.valueOf(seed));
            startGame();
            return true;
        }
        return super.mouseClicked(e, dbl);
    }
}
