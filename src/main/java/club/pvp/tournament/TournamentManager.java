package club.pvp.tournament;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.match.Match;
import club.pvp.match.MatchManager;
import club.pvp.menu.Menu;
import club.pvp.util.Msg;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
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
    private final Map<Match, BracketMatch> liveMatches = new HashMap<>();
    private final List<UUID> advancing = new ArrayList<>();
    private final List<List<BracketMatch>> bracket = new ArrayList<>();
    private UUID champion;
    private State state = State.IDLE;
    private Kit kit;
    private String hostName;
    private String joinToken;
    private int targetSize;
    private int round;
    private BukkitTask roundTask;

    private enum State { IDLE, JOINING, RUNNING }

    public static final class BracketMatch {
        private final UUID a;
        private final UUID b;
        private UUID winner;
        private boolean live;
        private boolean bye;
        private boolean skipped;

        BracketMatch(UUID a, UUID b) {
            this.a = a;
            this.b = b;
        }
    }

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
        bracket.clear();
        champion = null;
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
        List<BracketMatch> nodes = new ArrayList<>();
        bracket.add(nodes);
        broadcast("§eRound " + round + " §7(" + players.size() + " players)");
        for (int i = 0; i < players.size(); i += 2) {
            UUID a = players.get(i);
            UUID b = i + 1 < players.size() ? players.get(i + 1) : null;
            BracketMatch node = new BracketMatch(a, b);
            nodes.add(node);
            if (b == null) {
                node.bye = true;
                node.winner = a;
                broadcast("§e" + nameOf(a) + " §7advances with a bye.");
                advancing.add(a);
                continue;
            }
            boolean aReady = available(a);
            boolean bReady = available(b);
            if (!aReady && !bReady) {
                node.skipped = true;
                broadcast("§7" + nameOf(a) + " and " + nameOf(b) + " are both unavailable — match skipped.");
                continue;
            }
            if (!aReady) {
                node.winner = b;
                broadcast("§e" + nameOf(b) + " §7advances (" + nameOf(a) + " is unavailable).");
                advancing.add(b);
                continue;
            }
            if (!bReady) {
                node.winner = a;
                broadcast("§e" + nameOf(a) + " §7advances (" + nameOf(b) + " is unavailable).");
                advancing.add(a);
                continue;
            }
            if (!plugin.matches().startMatch(new ArrayList<>(List.of(a)), new ArrayList<>(List.of(b)), kit)) {
                UUID lucky = ThreadLocalRandom.current().nextBoolean() ? a : b;
                node.winner = lucky;
                broadcast("§cCould not start " + nameOf(a) + " vs " + nameOf(b) + " — coin flip advances §e"
                        + nameOf(lucky));
                advancing.add(lucky);
                continue;
            }
            Match match = plugin.matches().get(a);
            if (match == null) {
                node.winner = a;
                advancing.add(a);
                continue;
            }
            node.live = true;
            liveMatches.put(match, node);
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
        BracketMatch node = liveMatches.remove(match);
        if (node == null) {
            return;
        }
        node.live = false;
        UUID winner = winnerTeam >= 0 && winnerTeam < match.teams().size()
                ? match.teams().get(winnerTeam).get(0)
                : (ThreadLocalRandom.current().nextBoolean() ? node.a : node.b);
        node.winner = winner;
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
        champion = winner;
        broadcast("§e" + nameOf(winner) + " §6won the " + kit.display() + " tournament!");
        stop();
    }

    public void openBracket(Player player) {
        if (bracket.isEmpty()) {
            Msg.send(player, "§cNo tournament bracket to show.");
            return;
        }
        String title = champion != null
                ? "§8Bracket §7- §6" + nameOf(champion) + " §6wins"
                : "§8Tournament Bracket";
        Menu menu = new Menu(6, title);
        int slot = 0;
        for (int r = 0; r < bracket.size() && slot < 54; r++) {
            for (BracketMatch node : bracket.get(r)) {
                if (slot >= 54) {
                    break;
                }
                menu.item(slot++, bracketItem(node, r + 1));
            }
        }
        menu.open(player);
    }

    private ItemStack bracketItem(BracketMatch node, int roundNumber) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof SkullMeta skull) {
            OfflinePlayer owner = Bukkit.getOfflinePlayer(node.a);
            if (owner.getName() != null) {
                skull.setOwningPlayer(owner);
            }
        }
        String aName = nameOf(node.a);
        meta.setDisplayName(node.b != null
                ? "§e" + aName + " §7vs §c" + nameOf(node.b)
                : "§e" + aName + " §7(bye)");
        List<String> lore = new ArrayList<>();
        lore.add("§7Round " + roundNumber);
        if (node.bye) {
            lore.add("§7Bye — advances");
        } else if (node.skipped) {
            lore.add("§cSkipped (both unavailable)");
        } else if (node.live) {
            lore.add("§e● Live now");
        } else if (node.winner != null) {
            lore.add("§aWinner: §f" + nameOf(node.winner));
        } else {
            lore.add("§7Waiting");
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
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
