package club.pvp.tournament;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.match.Match;
import club.pvp.match.MatchManager;
import club.pvp.util.Msg;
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

    private static final int JOIN_SECONDS = 60;
    private static final int NEXT_ROUND_DELAY_TICKS = 100;

    private final ZenoPvPPlugin plugin;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Map<Match, UUID[]> liveMatches = new HashMap<>();
    private final List<UUID> advancing = new ArrayList<>();
    private State state = State.IDLE;
    private Kit kit;
    private int targetSize;
    private int round;
    private BukkitTask joinTimer;
    private BukkitTask roundTask;

    private enum State { IDLE, JOINING, RUNNING }

    public TournamentManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        plugin.matches().addEndListener(this);
    }

    public void begin(CommandSender starter, String kitName, int size) {
        if (state != State.IDLE) {
            Msg.send(starter, "§cA tournament is already open. Use §e/zpvp tournamentstop§c first.");
            return;
        }
        Kit k = plugin.kits().get(kitName);
        if (k == null) {
            Msg.send(starter, "§cUnknown kit.");
            return;
        }
        state = State.JOINING;
        kit = k;
        targetSize = size >= 2 ? size : 0;
        participants.clear();
        advancing.clear();
        liveMatches.clear();
        round = 0;
        broadcast("§e" + name(starter) + " opened a §f" + k.display() + "§e tournament! "
                + "Type §f/tournament join§e to enter"
                + (targetSize > 0 ? " §7(" + targetSize + " slots)" : " §7(60 seconds)"));
        joinTimer = Bukkit.getScheduler().runTaskLater(plugin, this::closeJoining, JOIN_SECONDS * 20L);
    }

    public void join(Player player) {
        if (state == State.IDLE) {
            Msg.send(player, "§cNo tournament is open right now.");
            return;
        }
        if (state == State.RUNNING) {
            Msg.send(player, "§cThe tournament already started.");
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
        broadcast("§e" + player.getName() + " joined the tournament §7(" + participants.size()
                + (targetSize > 0 ? "/" + targetSize : "") + ")");
        if (targetSize > 0 && participants.size() >= targetSize) {
            start();
        }
    }

    public void leave(Player player) {
        if (state != State.JOINING || !participants.remove(player.getUniqueId())) {
            Msg.send(player, "§cYou are not in the tournament lobby.");
            return;
        }
        broadcast("§e" + player.getName() + " left the tournament.");
    }

    public void info(CommandSender sender) {
        switch (state) {
            case IDLE -> Msg.send(sender, "§7No tournament right now. Ask an admin to run §e/zpvp tournament <kit>§7.");
            case JOINING -> Msg.send(sender, "§e" + kit.display() + "§7 tournament — joining open, "
                    + participants.size() + (targetSize > 0 ? "/" + targetSize : "")
                    + " players in. §e/tournament join");
            case RUNNING -> Msg.send(sender, "§e" + kit.display() + "§7 tournament — round " + round
                    + " running, " + participants.size() + " players entered.");
        }
    }

    public void cancel(CommandSender sender) {
        if (state == State.IDLE) {
            Msg.send(sender, "§cNo tournament is running.");
            return;
        }
        stop();
        broadcast("§eThe tournament was cancelled.");
    }

    private void closeJoining() {
        if (state == State.JOINING) {
            start();
        }
    }

    private void start() {
        if (joinTimer != null) {
            joinTimer.cancel();
            joinTimer = null;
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
        targetSize = 0;
        round = 0;
        participants.clear();
        advancing.clear();
        liveMatches.clear();
        if (joinTimer != null) {
            joinTimer.cancel();
            joinTimer = null;
        }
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
            Msg.send(p, message);
        }
    }
}
