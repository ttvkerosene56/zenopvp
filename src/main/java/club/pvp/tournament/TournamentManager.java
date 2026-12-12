package club.pvp.tournament;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.match.Match;
import club.pvp.match.MatchManager;
import club.pvp.util.Msg;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class TournamentManager implements MatchManager.EndListener {

    private static final int NEXT_ROUND_DELAY_TICKS = 100;

    private final ZenoPvPPlugin plugin;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Map<Match, UUID[]> liveMatches = new HashMap<>();
    private final List<UUID> advancing = new ArrayList<>();
    private State state = State.IDLE;
    private Kit kit;
    private String hostName;
    private String joinToken;
    private int targetSize;
    private int round;
    private BukkitTask roundTask;

    private enum State { IDLE, JOINING, RUNNING }

    public TournamentManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        plugin.matches().addEndListener(this);
    }

    public void host(CommandSender sender, String kitName, int size) {
        if (state != State.IDLE) {
            Msg.send(sender, "§cA tournament is already open. Use §e/tournament disband§c or §e/tournament cancel§c first.");
            return;
        }
        Kit k = plugin.kits().get(kitName);
        if (k == null) {
            Msg.send(sender, "§cUnknown kit.");
            return;
        }
        if (size < 2) {
            Msg.send(sender, "§cSize must be at least 2 (e.g. /tournament host " + kitName + " 16).");
            return;
        }
        state = State.JOINING;
        kit = k;
        hostName = name(sender);
        joinToken = UUID.randomUUID().toString();
        targetSize = size;
        participants.clear();
        advancing.clear();
        liveMatches.clear();
        round = 0;
        broadcastJoinMessage();
    }

    public void joinClick(Player player, String token) {
        if (state != State.JOINING || token == null || joinToken == null || !joinToken.equals(token)) {
            Msg.send(player, "§cYou can only join with the [Click to join] button in the broadcast message.");
            return;
        }
        if (plugin.matches().get(player.getUniqueId()) != null) {
            Msg.send(player, "§cFinish your match first.");
            return;
        }
        if (!participants.add(player.getUniqueId())) {
            Msg.send(player, "§cYou already joined the tournament.");
            return;
        }
        if (participants.size() >= targetSize) {
            broadcast("§eThe tournament is full — §f" + hostName + "§e can start it with §f/tournament start");
            return;
        }
        Msg.send(player, "§eYou joined the tournament §7(" + participants.size() + "/" + targetSize + ")");
    }

    public void leave(Player player) {
        if (state != State.JOINING || !participants.remove(player.getUniqueId())) {
            Msg.send(player, "§cYou are not in the tournament lobby.");
            return;
        }
        Msg.send(player, "§eYou left the tournament §7(" + participants.size() + "/" + targetSize + ")");
    }

    public void start(CommandSender sender) {
        if (state == State.IDLE) {
            Msg.send(sender, "§cNo tournament is open. Host one with §e/tournament host <kit> <size>§c.");
            return;
        }
        if (state == State.RUNNING) {
            Msg.send(sender, "§cThe tournament is already running.");
            return;
        }
        if (participants.size() < 2) {
            stop();
            broadcast("§eNot enough players joined — tournament cancelled.");
            return;
        }
        state = State.RUNNING;
        List<UUID> players = new ArrayList<>(participants);
        Collections.shuffle(players);
        broadcast("§eThe §f" + kit.display() + "§e tournament started with §f" + players.size() + "§e players!");
        runRound(players);
    }

    public void broadcastJoin(CommandSender sender) {
        if (state == State.IDLE) {
            Msg.send(sender, "§cNo tournament is open.");
            return;
        }
        if (state == State.RUNNING) {
            Msg.send(sender, "§cThe tournament already started.");
            return;
        }
        broadcastJoinMessage();
    }

    public void disband(CommandSender sender) {
        if (state == State.IDLE) {
            Msg.send(sender, "§cNo tournament is running.");
            return;
        }
        stop();
        broadcast("§eThe tournament was disbanded.");
    }

    public void cancel(CommandSender sender) {
        if (state == State.IDLE) {
            Msg.send(sender, "§cNo tournament is open.");
            return;
        }
        if (state == State.RUNNING) {
            Msg.send(sender, "§cThe tournament already started. Use §e/tournament disband§c to end it.");
            return;
        }
        stop();
        broadcast("§eThe tournament was cancelled.");
    }

    public void info(CommandSender sender) {
        switch (state) {
            case IDLE -> Msg.send(sender, "§7No tournament right now. Operators and moderators can run §e/tournament host <kit> <size>§7.");
            case JOINING -> Msg.send(sender, "§e" + kit.display() + "§7 tournament hosted by §e" + hostName
                    + "§7 — " + participants.size() + "/" + targetSize + " players in. §e/tournament join");
            case RUNNING -> Msg.send(sender, "§e" + kit.display() + "§7 tournament — round " + round
                    + " running, " + participants.size() + " players entered.");
        }
    }

    private void broadcastJoinMessage() {
        TextComponent message = new TextComponent(
                "§e" + hostName + " §dis hosting a " + kit.display() + " tournament! §f("
                        + participants.size() + "/" + targetSize + ") ");
        TextComponent button = new TextComponent("§a§n[Click to join]");
        button.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tournament click " + joinToken));
        button.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                TextComponent.fromLegacyText("§aClick to join the tournament!")));
        Bukkit.spigot().broadcast(message, button);
        Msg.send(Bukkit.getConsoleSender(), hostName + " is hosting a " + kit.display()
                + " tournament! (" + participants.size() + "/" + targetSize + ")");
    }

    private void runRound(List<UUID> players) {
        round++;
        advancing.clear();
        if (players.size() == 1) {
            finish(players.get(0));
            return;
        }
        broadcast("§eRound " + round + " §7(" + players.size() + " players)");
        for (int i = 0; i < players.size(); i += 2) {
            UUID a = players.get(i);
            UUID b = i + 1 < players.size() ? players.get(i + 1) : null;
            if (b == null) {
                broadcast("§e" + nameOf(a) + " §7advances with a bye.");
                advancing.add(a);
                continue;
            }
            boolean aReady = available(a);
            boolean bReady = available(b);
            if (!aReady && !bReady) {
                broadcast("§7" + nameOf(a) + " and " + nameOf(b) + " are both unavailable — match skipped.");
                continue;
            }
            if (!aReady) {
                broadcast("§e" + nameOf(b) + " §7advances (" + nameOf(a) + " is unavailable).");
                advancing.add(b);
                continue;
            }
            if (!bReady) {
                broadcast("§e" + nameOf(a) + " §7advances (" + nameOf(b) + " is unavailable).");
                advancing.add(a);
                continue;
            }
            if (!plugin.matches().startMatch(new ArrayList<>(List.of(a)), new ArrayList<>(List.of(b)), kit)) {
                UUID lucky = ThreadLocalRandom.current().nextBoolean() ? a : b;
                broadcast("§cCould not start " + nameOf(a) + " vs " + nameOf(b) + " — coin flip advances §e"
                        + nameOf(lucky));
                advancing.add(lucky);
                continue;
            }
            Match match = plugin.matches().get(a);
            if (match == null) {
                advancing.add(a);
                continue;
            }
            liveMatches.put(match, new UUID[]{a, b});
        }
        if (liveMatches.isEmpty()) {
            scheduleNextRound();
        }
    }

    @Override
    public void onMatchEnd(Match match, int winnerTeam) {
        if (state != State.RUNNING) {
            return;
        }
        UUID[] pair = liveMatches.remove(match);
        if (pair == null) {
            return;
        }
        UUID winner = winnerTeam >= 0 && winnerTeam < match.teams().size()
                ? match.teams().get(winnerTeam).get(0)
                : pair[ThreadLocalRandom.current().nextInt(2)];
        advancing.add(winner);
        broadcast("§e" + nameOf(winner) + " §7advances in the tournament!");
        if (liveMatches.isEmpty()) {
            scheduleNextRound();
        }
    }

    private void scheduleNextRound() {
        if (advancing.isEmpty()) {
            stop();
            broadcast("§eEveryone was eliminated — tournament cancelled.");
            return;
        }
        List<UUID> winners = new ArrayList<>(advancing);
        roundTask = Bukkit.getScheduler().runTaskLater(plugin, () -> runRound(winners), NEXT_ROUND_DELAY_TICKS);
    }

    private void finish(UUID winner) {
        broadcast("§e" + nameOf(winner) + " §6won the " + kit.display() + " tournament!");
        stop();
    }

    private void stop() {
        state = State.IDLE;
        kit = null;
        hostName = null;
        joinToken = null;
        targetSize = 0;
        round = 0;
        participants.clear();
        advancing.clear();
        liveMatches.clear();
        if (roundTask != null) {
            roundTask.cancel();
            roundTask = null;
        }
    }

    private boolean available(UUID id) {
        Player p = Bukkit.getPlayer(id);
        return p != null && p.isOnline() && plugin.matches().get(id) == null;
    }

    private String nameOf(UUID id) {
        Player p = Bukkit.getPlayer(id);
        if (p != null) {
            return p.getName();
        }
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name != null ? name : "?";
    }

    private String name(CommandSender sender) {
        return sender instanceof Player p ? p.getName() : "Server";
    }

    private void broadcast(String message) {
        Msg.send(Bukkit.getConsoleSender(), message);
        for (Player p : Bukkit.getOnlinePlayers()) {
            Msg.actionBar(p, message);
        }
    }
}
