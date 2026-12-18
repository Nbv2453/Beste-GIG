package de.hugosmp.hub.game;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Duelle zwischen zwei Spielern mit der Mod: Die Spielzüge werden als unsichtbare Flüster-Nachricht (/msg) verschickt.
 * Empfangene Nachrichten mit der Markierung werden aus dem Chat gefiltert und an den offenen Spielbildschirm gegeben.
 * Voraussetzung: /msg funktioniert auf dem Server und beide haben TheLionKing.
 */
public final class MpNet {
    private MpNet() {}

    public interface Listener { void onMessage(String from, String type, String data); }
    public record Invite(String from, String game, long stake, long seed, long time) {}

    private static final String MARK = "~TLK~";
    public static volatile Listener listener;
    public static final List<Invite> invites = new CopyOnWriteArrayList<>();
    private static final ArrayDeque<String> out = new ArrayDeque<>();
    private static int cooldown = 0;

    public static String gameName(String id) {
        return switch (id) { case "BJ" -> "Blackjack"; case "HL" -> "Höher/Tiefer"; case "RR" -> "Russisches Roulette"; case "CH" -> "Schach"; default -> id; };
    }

    private static String me() { return Minecraft.getInstance().getUser().getName(); }

    public static void send(String target, String type, String data) {
        out.add("msg " + target + " " + MARK + me() + "|" + type + "|" + data);
    }

    /** Der Verlierer zahlt dem Gewinner den Einsatz per /pay. Wird nur von der EIGENEN Niederlage ausgelöst, nie durch eine fremde Nachricht. */
    public static void pay(String winner, long amount) {
        if (!Casino.C.payDuels || amount <= 0 || winner == null || !winner.matches("[A-Za-z0-9_]{1,16}")) return;
        String cmd = Casino.C.payCommand.replace("/", "").replace("%p", winner).replace("%a", String.valueOf(amount)).trim();
        for (int i = 0; i < Math.max(1, Math.min(3, Casino.C.payRepeat)); i++) out.add(cmd);
    }

    public static void invite(String target, String game, long stake, long seed) { send(target, "INV", game + ";" + stake + ";" + seed); }

    /** Pro Tick höchstens eine Nachricht (alle 0,4 s), damit der Server kein Spam erkennt. */
    public static void tick(Minecraft mc) {
        if (cooldown > 0) { cooldown--; return; }
        if (mc.player == null) { out.clear(); return; }
        String c = out.poll();
        if (c != null) { mc.player.connection.sendCommand(c); cooldown = 8; }
    }

    public static void register() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> !handle(message.getString()));
        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signed, sender, params, ts) -> !handle(message.getString()));
    }

    /** @return true, wenn die Nachricht von uns stammt und aus dem Chat entfernt werden soll */
    private static boolean handle(String s) {
        int i = s.indexOf(MARK);
        if (i < 0) return false;
        String[] p = s.substring(i + MARK.length()).trim().split("\\|", 3);
        if (p.length < 2) return true;
        String from = p[0].trim(), type = p[1].trim(), data = p.length > 2 ? p[2].trim() : "";
        if (from.equalsIgnoreCase(me())) return true; // eigenes Echo
        Minecraft mc = Minecraft.getInstance();
        if (type.equals("INV")) {
            try {
                String[] d = data.split(";");
                Invite inv = new Invite(from, d[0], Long.parseLong(d[1]), Long.parseLong(d[2]), System.currentTimeMillis());
                invites.removeIf(x -> x.from().equalsIgnoreCase(from));
                invites.add(inv);
                if (mc.player != null)
                    mc.player.displayClientMessage(Component.literal("[Casino] " + from + " fordert dich zu " + gameName(inv.game()) + " heraus (Einsatz " + inv.stake() + ", der Verlierer zahlt per /pay). Hub → Casino"), false);
            } catch (RuntimeException ignored) { /* kaputte Einladung */ }
        } else {
            Listener l = listener;
            if (l != null) l.onMessage(from, type, data);
        }
        return true;
    }
}
