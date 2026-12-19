package club.pvp.match;

import club.pvp.ZenoPvPPlugin;
import club.pvp.arena.ArenaInstance;
import club.pvp.kit.Kit;
import club.pvp.kit.KitEditing;
import club.pvp.ranked.EloManager;
import club.pvp.ranked.EloTier;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scheduler.BukkitTask;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class MatchManager {

    private final ZenoPvPPlugin plugin;
    private final Map<UUID, Match> byPlayer = new HashMap<>();
    private final List<Match> matches = new ArrayList<>();
    private final List<EndListener> endListeners = new ArrayList<>();
    private final Set<UUID> pending = new HashSet<>();
    private final Map<UUID, List<Long>> recentKills = new HashMap<>();
    private final Map<UUID, LastMatch> lastMatches = new HashMap<>();

    public interface EndListener {
        void onMatchEnd(Match match, int winnerTeam);
    }

    public record LastMatch(String kitName, boolean ranked) {
    }

    private static final long MULTI_KILL_WINDOW_MILLIS = 10_000L;

    public void addEndListener(EndListener listener) {
        endListeners.add(listener);
    }

    public MatchManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tickKitEffects, 20L, 30L);
    }

    private void tickKitEffects() {
        for (Match match : matches) {
            if (match.isEnded() || !match.kit().speed()) {
                continue;
            }
            for (List<UUID> team : match.teams()) {
                for (UUID id : team) {
                    Player p = Bukkit.getPlayer(id);
                    if (p == null || !p.isOnline() || match.isDead(id)) {
                        continue;
                    }
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1, true, false, true));
                }
            }
        }
    }

    public Match get(UUID player) {
        return byPlayer.get(player);
    }

    public boolean isBusy(UUID id) {
        return byPlayer.containsKey(id) || pending.contains(id);
    }

    public List<String> spectateTargets(Player viewer) {
        List<String> names = new ArrayList<>();
        for (Match match : matches) {
            if (match.isEnded() || match.spectators().contains(viewer.getUniqueId())) {
                continue;
            }
            for (List<UUID> team : match.teams()) {
                for (UUID id : team) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null && p.isOnline() && !p.equals(viewer)) {
                        names.add(p.getName());
                    }
                }
            }
        }
        return names;
    }

    public void spectate(Player viewer, String targetName) {
        UUID vid = viewer.getUniqueId();
        if (byPlayer.containsKey(vid) || pending.contains(vid)) {
            Msg.send(viewer, "§cYou cannot spectate while in a match or queue.");
            return;
        }
        Match target = null;
        Player targetPlayer = null;
        for (Match match : matches) {
            if (match.isEnded() || match.spectators().contains(vid)) {
                continue;
            }
            for (List<UUID> team : match.teams()) {
                for (UUID id : team) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null && p.isOnline() && p.getName().equalsIgnoreCase(targetName)) {
                        target = match;
                        targetPlayer = p;
                    }
                }
            }
        }
        if (target == null || targetPlayer == null) {
            Msg.send(viewer, "§cThat player is not in a match.");
            return;
        }
        for (Match match : matches) {
            match.spectators().remove(vid);
        }
        target.spectators().add(vid);
        target.returnTo().put(vid,
                plugin.lobby().isLobbySet() ? plugin.lobby().lobbySpawn() : viewer.getLocation());
        viewer.closeInventory();
        viewer.setGameMode(GameMode.SPECTATOR);
        viewer.teleport(targetPlayer);
        Msg.send(viewer, "§7Spectating §e" + targetPlayer.getName() + "§7. "
                + "You will be returned to the lobby when the match ends.");
    }

    private void releaseSpectators(Match match) {
        for (UUID sid : match.spectators()) {
            Player sp = Bukkit.getPlayer(sid);
            if (sp == null || !sp.isOnline()) {
                continue;
            }
            sp.setGameMode(GameMode.SURVIVAL);
            sp.setWalkSpeed(0.2f);
            sp.getInventory().clear();
            sp.getInventory().setArmorContents(null);
            for (PotionEffect effect : sp.getActivePotionEffects()) {
                sp.removePotionEffect(effect.getType());
            }
            sp.setFireTicks(0);
            sp.setExp(0);
            sp.setLevel(0);
            sp.setTotalExperience(0);
            sp.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            Location back = match.returnTo().get(sid);
            if (back != null) {
                sp.teleport(back);
            }
            plugin.lobby().giveLobbyItems(sp);
            Msg.send(sp, "§7The match you were watching ended.");
        }
        match.spectators().clear();
    }

    public boolean startMatch(List<UUID> teamA, List<UUID> teamB, Kit kit) {
        List<List<UUID>> teams = new ArrayList<>();
        teams.add(teamA);
        teams.add(teamB);
        return startMatch(teams, kit);
    }

    public boolean startFfa(List<UUID> players, Kit kit) {
        List<List<UUID>> teams = new ArrayList<>();
        for (UUID id : players) {
            List<UUID> team = new ArrayList<>();
            team.add(id);
            teams.add(team);
        }
        return startMatch(teams, kit);
    }

    public boolean startMatch(List<List<UUID>> teams, Kit kit) {
        return startMatch(teams, kit, false);
    }

    public boolean startMatch(List<List<UUID>> teams, Kit kit, boolean ranked) {
        return startMatch(teams, kit, ranked, 0);
    }

    public boolean startMatch(List<List<UUID>> teams, Kit kit, boolean ranked, int firstToOverride) {
        if (teams.size() < 2) {
            return false;
        }
        for (List<UUID> team : teams) {
            if (team.isEmpty()) {
                return false;
            }
            for (UUID id : team) {
                if (byPlayer.containsKey(id) || pending.contains(id)) {
                    return false;
                }
            }
        }
        ArenaInstance instance = plugin.arenas().instantiate(kit.arenaType());
        if (instance == null) {
            return false;
        }
        Match match = new Match(teams, kit, instance, ranked);
        if (firstToOverride > 0) {
            match.setFirstTo(firstToOverride);
        }
        matches.add(match);

        for (List<UUID> team : teams) {
            for (UUID id : team) {
                pending.add(id);
                plugin.queues().leaveAll(id);
                Player p = Bukkit.getPlayer(id);
                if (p != null && p.isOnline()) {
                    p.sendTitle("§fMatch Found", "§7", 5, 50, 10);
                    p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
                    p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false, false));
                }
            }
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> beginMatch(match), 60L);
        return true;
    }

    private void beginMatch(Match match) {
        for (List<UUID> team : match.teams()) {
            for (UUID id : team) {
                pending.remove(id);
                plugin.queues().leaveAll(id);
            }
        }
        if (match.isEnded()) {
            return;
        }
        ArenaInstance instance = match.instance();
        Location spawnA = instance.spawnA().add(0.5, 1, 0.5);
        Location spawnB = instance.spawnB().add(0.5, 1, 0.5);
        spawnA.setYaw(yawTo(spawnA, spawnB));
        spawnB.setYaw(yawTo(spawnB, spawnA));

        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective obj = board.registerNewObjective("zenopvp", Criteria.DUMMY, "§6§lZenoPvP");
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);

        List<Player> players = new ArrayList<>();
        for (int t = 0; t < match.teams().size(); t++) {
            placeTeam(match, match.teams().get(t), t % 2 == 0 ? spawnA : spawnB, board, players);
        }

        updateScoreboard(match);

        for (Player p : players) {
            p.setWalkSpeed(0.0f);
            p.sendTitle("§e3", "§7Get ready...", 5, 20, 5);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> countdownTick(match, players, 2), 20L);
        BukkitTask timeout = plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> end(match, -1), 20L * plugin.settings().matchDurationSeconds());
    }

    private void placeTeam(Match match, List<UUID> team, Location base, Scoreboard board, List<Player> out) {
        int i = 0;
        for (UUID id : team) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) {
                continue;
            }
            Location target = base.clone().add(i * 1.5, 0, (i % 2 == 0 ? 0.75 : -0.75));
            match.returnTo().put(id, plugin.lobby().isLobbySet() ? plugin.lobby().lobbySpawn() : p.getLocation());
            p.leaveVehicle();
            p.closeInventory();
            p.setGameMode(GameMode.SURVIVAL);
            p.setHealth(p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
            p.setFoodLevel(20);
            p.setSaturation(20);
            p.setExp(0);
            p.setLevel(0);
            p.setTotalExperience(0);
            p.setFireTicks(0);
            for (PotionEffect effect : p.getActivePotionEffects()) {
                p.removePotionEffect(effect.getType());
            }
            p.getInventory().clear();
            p.getInventory().setArmorContents(null);
            p.getInventory().setContents(plugin.playerKits().contents(id, match.kit()));
            p.getInventory().setArmorContents(match.kit().armor());
            p.getInventory().setItemInOffHand(plugin.playerKits().offhand(id, match.kit()));
            plugin.vip().applyMatchCosmetics(p, match.kit());
            applyKitEffect(match, p);
            p.updateInventory();
            p.teleport(target);
            p.setScoreboard(board);
            out.add(p);
            byPlayer.put(id, match);
            i++;
        }
    }

    private void applyKitEffect(Match match, Player p) {
        if (match.kit().speed()) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1, true, false, true));
        }
        applyKitBuffs(p);
    }

    private void applyKitBuffs(Player p) {
        PlayerInventory inv = p.getInventory();
        for (ItemStack item : inv.getContents()) {
            if (item == null || item.getType() != Material.SPLASH_POTION
                    || !(item.getItemMeta() instanceof PotionMeta meta)) {
                continue;
            }
            HashSet<PotionEffectType> covered = new HashSet<>();
            for (PotionEffect effect : meta.getCustomEffects()) {
                covered.add(effect.getType());
                if (!effect.getType().isInstant()) {
                    p.addPotionEffect(new PotionEffect(effect.getType(), effect.getDuration(),
                            effect.getAmplifier(), effect.isAmbient(), true, true));
                }
            }
            if (meta.getBasePotionType() == null) {
                continue;
            }
            for (PotionEffect effect : meta.getBasePotionType().getPotionEffects()) {
                if (covered.contains(effect.getType()) || effect.getType().isInstant()) {
                    continue;
                }
                p.addPotionEffect(new PotionEffect(effect.getType(), effect.getDuration(),
                        effect.getAmplifier(), true, true, true));
            }
        }
        if (inv.contains(Material.GOLDEN_APPLE)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 2400, 0, true, true, true));
            p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1, true, true, true));
        }
    }

    private void countdownTick(Match match, List<Player> players, int count) {
        if (match.isEnded()) {
            return;
        }
        if (count > 0) {
            for (Player p : players) {
                if (p.isOnline()) {
                    p.sendTitle("§e" + count, "§7Get ready...", 5, 20, 5);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f);
                }
            }
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> countdownTick(match, players, count - 1), 20L);
            return;
        }
        match.setCountingDown(false);
        for (Player p : players) {
            if (p.isOnline()) {
                p.setWalkSpeed(0.2f);
                p.sendTitle("§aFIGHT!", "§e" + match.kit().display(), 5, 30, 10);
                p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 1f);
            }
        }
        checkElimination(match);
    }

    private float yawTo(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        return (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
    }

    public void onDeath(Player player) {
        Match match = byPlayer.get(player.getUniqueId());
        if (match == null || match.isEnded()) {
            return;
        }
        match.markDead(player.getUniqueId());
        Player killer = player.getKiller();
        boolean assisted = killer != null && !killer.getUniqueId().equals(player.getUniqueId());
        if (killer != null) {
            plugin.stats().addKill(killer.getUniqueId());
        }
        plugin.stats().addDeath(player.getUniqueId());
        if (assisted) {
            broadcast(match, "§c" + player.getName() + " §7was eliminated by §c" + killer.getName());
            multiKill(killer);
        } else {
            broadcast(match, "§c" + player.getName() + " §7died");
        }
        final Match m = match;
        final UUID id = player.getUniqueId();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) {
                p.spigot().respawn();
                if (m.isEnded()) {
                    cleanupPlayer(m, p);
                } else if (m.isCountingDown()) {
                    Msg.send(p, "§7Round over.");
                } else {
                    p.setGameMode(GameMode.SPECTATOR);
                    int team = m.teamOf(id);
                    Location watch = team == 0 ? m.instance().spawnA() : m.instance().spawnB();
                    p.teleport(watch.add(0, 3, 0));
                    Msg.send(p, "§7You are out! Watching the rest of the match.");
                }
            }
            if (!m.isEnded() && !m.isCountingDown()) {
                checkElimination(m);
            }
        });
    }

    private void multiKill(Player killer) {
        long now = System.currentTimeMillis();
        List<Long> times = recentKills.computeIfAbsent(killer.getUniqueId(), k -> new ArrayList<>());
        times.removeIf(t -> now - t > MULTI_KILL_WINDOW_MILLIS);
        times.add(now);
        if (times.size() == 2) {
            killer.sendTitle("§e§lDOUBLE KILL", "§7", 5, 40, 10);
        } else if (times.size() == 3) {
            killer.sendTitle("§6§lTRIPLE KILL", "§7", 5, 40, 10);
        } else if (times.size() >= 4) {
            killer.sendTitle("§c§lMULTI KILL x" + times.size(), "§7", 5, 40, 10);
        }
    }

    public LastMatch lastMatch(UUID player) {
        return lastMatches.get(player);
    }

    public void forfeit(Player player) {
        Match match = byPlayer.get(player.getUniqueId());
        if (match == null || match.isEnded()) {
            return;
        }
        int team = match.teamOf(player.getUniqueId());
        Msg.send(player, "§cYou forfeited the match.");
        end(match, team == 0 ? 1 : 0);
    }

    private void checkElimination(Match match) {
        List<Integer> aliveTeams = new ArrayList<>();
        for (int t = 0; t < match.teams().size(); t++) {
            if (match.aliveInTeam(t) > 0) {
                aliveTeams.add(t);
            }
        }
        if (aliveTeams.isEmpty()) {
            end(match, -1);
        } else if (aliveTeams.size() == 1) {
            roundWon(match, aliveTeams.get(0));
        } else {
            updateScoreboard(match);
        }
    }

    private void roundWon(Match match, int team) {
        int wins = match.addRoundWin(team);
        if (wins >= match.firstTo() || match.teams().size() != 2) {
            end(match, team);
            return;
        }
        broadcast(match, "§6" + teamNames(match, team) + " §ewon the round! §a"
                + match.roundWins(0) + " §f- §c" + match.roundWins(1));
        startNextRound(match);
    }

    private void startNextRound(Match match) {
        match.resetRoundState();
        int round = match.roundWins(0) + match.roundWins(1) + 1;
        List<Player> players = new ArrayList<>();
        for (int t = 0; t < match.teams().size(); t++) {
            Location base = (t % 2 == 0 ? match.instance().spawnA() : match.instance().spawnB())
                    .add(0.5, 1, 0.5);
            int i = 0;
            for (UUID id : match.teams().get(t)) {
                Player p = Bukkit.getPlayer(id);
                if (p == null || !p.isOnline()) {
                    continue;
                }
                resetForRound(match, p, base.clone().add(i * 1.5, 0, (i % 2 == 0 ? 0.75 : -0.75)));
                players.add(p);
                i++;
            }
        }
        match.setCountingDown(true);
        updateScoreboard(match);
        for (Player p : players) {
            p.setWalkSpeed(0.0f);
            p.sendTitle("§e3", "§7Round " + round, 5, 20, 5);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> countdownTick(match, players, 2), 20L);
    }

    private void resetForRound(Match match, Player p, Location target) {
        p.leaveVehicle();
        p.closeInventory();
        p.setGameMode(GameMode.SURVIVAL);
        p.setHealth(p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
        p.setFoodLevel(20);
        p.setSaturation(20);
        p.setExp(0);
        p.setLevel(0);
        p.setTotalExperience(0);
        p.setFireTicks(0);
        for (PotionEffect effect : p.getActivePotionEffects()) {
            p.removePotionEffect(effect.getType());
        }
        p.getInventory().clear();
        p.getInventory().setArmorContents(null);
        p.getInventory().setContents(plugin.playerKits().contents(p.getUniqueId(), match.kit()));
        p.getInventory().setArmorContents(match.kit().armor());
        p.getInventory().setItemInOffHand(plugin.playerKits().offhand(p.getUniqueId(), match.kit()));
        plugin.vip().applyMatchCosmetics(p, match.kit());
        applyKitEffect(match, p);
        p.updateInventory();
        p.teleport(target);
    }

    private void broadcast(Match match, String message) {
        for (List<UUID> team : match.teams()) {
            for (UUID id : team) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) {
                    Msg.send(p, message);
                }
            }
        }
    }

    private String teamNames(Match match, int team) {
        List<String> names = new ArrayList<>();
        for (UUID id : match.teams().get(team)) {
            Player p = Bukkit.getPlayer(id);
            names.add(p != null ? p.getName() : "?");
        }
        return String.join(", ", names);
    }

    public void onQuit(Player player) {
        Match match = byPlayer.remove(player.getUniqueId());
        if (match == null || match.isEnded()) {
            return;
        }
        match.markDead(player.getUniqueId());
        match.markInactive(player.getUniqueId());
        plugin.stats().addDeath(player.getUniqueId());
        if (!match.isCountingDown()) {
            checkElimination(match);
        }
    }

    public void onSpectatorQuit(Player player) {
        for (Match match : matches) {
            match.spectators().remove(player.getUniqueId());
        }
    }

    public void end(Match match, int winnerTeam) {
        if (match.isEnded()) {
            return;
        }
        match.setEnded(true);
        for (UUID id : match.returnTo().keySet()) {
            byPlayer.remove(id);
        }
        matches.remove(match);
        releaseSpectators(match);

        for (int t = 0; t < match.teams().size(); t++) {
            boolean winner = t == winnerTeam;
            for (UUID id : match.teams().get(t)) {
                if (winner) {
                    plugin.stats().addWin(id);
                } else {
                    plugin.stats().addLoss(id);
                }
                Player p = Bukkit.getPlayer(id);
                if (p != null && p.isOnline()) {
                    if (winnerTeam < 0) {
                        p.sendTitle("§e§lDRAW", "§7Returning to lobby...", 10, 60, 20);
                    } else if (winner) {
                        p.sendTitle("§a§lVICTORY", "§7Returning to lobby...", 10, 60, 20);
                        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                    } else {
                        p.sendTitle("§c§lDEFEAT", "§7Returning to lobby...", 10, 60, 20);
                        p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 1f);
                    }
                    final Player fp = p;
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (fp.isOnline()) {
                            cleanupPlayer(match, fp);
                        }
                    }, 60L);
                }
            }
        }

        String message;
        if (winnerTeam < 0) {
            message = "§eMatch ended in a draw.";
        } else {
            List<String> names = new ArrayList<>();
            for (UUID id : match.teams().get(winnerTeam)) {
                Player p = Bukkit.getPlayer(id);
                names.add(p != null ? p.getName() : "?");
            }
            message = "§6" + String.join(", ", names) + " §ewon the " + match.kit().display() + " match!";
            if (match.teams().size() == 2 && match.firstTo() > 1) {
                message += " §7(" + match.roundWins(0) + " §f- §c" + match.roundWins(1) + "§7)";
            }
        }
        for (List<UUID> team : match.teams()) {
            for (UUID id : team) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) {
                    Msg.send(p, message);
                    p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
                }
            }
        }

        if (match.isRanked() && winnerTeam >= 0
                && match.teams().size() == 2
                && match.teams().get(0).size() == 1
                && match.teams().get(1).size() == 1) {
            UUID winnerId = match.teams().get(winnerTeam).get(0);
            UUID loserId = match.teams().get(winnerTeam == 0 ? 1 : 0).get(0);
            String eloKey = match.kit().eloKey();
            int oldWinner = plugin.elo().rating(winnerId, eloKey);
            int oldLoser = plugin.elo().rating(loserId, eloKey);
            boolean winnerPlacement = plugin.elo().isPlacement(winnerId, eloKey);
            boolean loserPlacement = plugin.elo().isPlacement(loserId, eloKey);
            int[] result = plugin.elo().applyResult(winnerId, loserId, eloKey);
            Player winner = Bukkit.getPlayer(winnerId);
            Player loser = Bukkit.getPlayer(loserId);
            if (winner != null) {
                Msg.send(winner, "§6ELO: §a+" + result[0] + " §7(§e" + result[1] + "§7) §7[" + EloTier.of(result[1]).tag() + "§7]");
                if (EloTier.of(result[1]).min() > EloTier.of(oldWinner).min()) {
                    Msg.send(winner, "§6§lTier up! §eYou are now " + EloTier.of(result[1]).tag() + "§e!");
                }
            }
            if (loser != null) {
                Msg.send(loser, "§6ELO: §c-" + result[2] + " §7(§e" + result[3] + "§7) §7[" + EloTier.of(result[3]).tag() + "§7]");
                if (EloTier.of(result[3]).max() < EloTier.of(oldLoser).max()) {
                    Msg.send(loser, "§cTier down! You are now " + EloTier.of(result[3]).tag() + "§c.");
                }
            }
            if (winnerPlacement && winner != null) {
                Msg.send(winner, placementMessage(winnerId, eloKey));
            }
            if (loserPlacement && loser != null) {
                Msg.send(loser, placementMessage(loserId, eloKey));
            }
        }

        if (match.teams().size() == 2
                && match.teams().get(0).size() == 1
                && match.teams().get(1).size() == 1) {
            UUID a = match.teams().get(0).get(0);
            UUID b = match.teams().get(1).get(0);
            LastMatch last = new LastMatch(match.kit().name(), match.isRanked());
            lastMatches.put(a, last);
            lastMatches.put(b, last);
            if (winnerTeam >= 0) {
                plugin.stats().recordVersus(match.teams().get(winnerTeam).get(0),
                        match.teams().get(winnerTeam == 0 ? 1 : 0).get(0));
            } else {
                plugin.stats().recordDraw(a, b);
            }
            sendRematchButtons(match, a, b);
        }

        ArenaInstance instance = match.instance();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> plugin.arenas().release(instance), 100L);

        for (EndListener listener : endListeners) {
            listener.onMatchEnd(match, winnerTeam);
        }
    }

    private String placementMessage(UUID id, String kit) {
        int done = plugin.elo().placementsDone(id, kit);
        if (done >= EloManager.PLACEMENT_MATCHES) {
            return "§aPlacements complete! §7Your ELO is now official.";
        }
        return "§7Placement match §f" + done + "§7/§f" + EloManager.PLACEMENT_MATCHES + "§7 complete.";
    }

    private void sendRematchButtons(Match match, UUID a, UUID b) {
        for (UUID id : List.of(a, b)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) {
                continue;
            }
            TextComponent button = new TextComponent("§a§n[↻ Rematch]");
            button.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rematch"));
            button.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                    TextComponent.fromLegacyText("§7Queue again for §e" + match.kit().display())));
            TextComponent message = new TextComponent(Msg.PREFIX + " ");
            message.addExtra(button);
            p.spigot().sendMessage(message);
        }
    }

    private void cleanupPlayer(Match match, Player p) {
        p.getInventory().clear();
        p.getInventory().setArmorContents(null);
        for (PotionEffect effect : p.getActivePotionEffects()) {
            p.removePotionEffect(effect.getType());
        }
        p.setGameMode(GameMode.SURVIVAL);
        p.setWalkSpeed(0.2f);
        p.setFireTicks(0);
        p.setExp(0);
        p.setLevel(0);
        p.setTotalExperience(0);
        p.setHealth(p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue());
        p.setFoodLevel(20);
        p.setSaturation(20);
        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        Location back = match.returnTo().get(p.getUniqueId());
        if (back != null) {
            if (!p.spawnAt(back)) {
                p.teleport(back);
            }
        }
        plugin.lobby().giveLobbyItems(p);
    }

    private void updateScoreboard(Match match) {
        for (List<UUID> team : match.teams()) {
            for (UUID id : team) {
                Player p = Bukkit.getPlayer(id);
                if (p == null || !p.isOnline()) {
                    continue;
                }
                Scoreboard board = p.getScoreboard();
                Objective obj = board.getObjective("zenopvp");
                if (obj == null) {
                    continue;
                }
                if (match.roundLine() != null) {
                    board.resetScores(match.roundLine());
                }
                if (match.firstTo() > 1 && match.teams().size() == 2) {
                    obj.getScore("§7Kit: §e" + match.kit().display()).setScore(5);
                    obj.getScore(" ").setScore(4);
                    String roundLine = "§7Rounds: §a" + match.roundWins(0) + " §f- §c" + match.roundWins(1);
                    obj.getScore(roundLine).setScore(3);
                    match.setRoundLine(roundLine);
                } else {
                    obj.getScore("§7Kit: §e" + match.kit().display()).setScore(4);
                    obj.getScore(" ").setScore(3);
                }
                if (match.aliveLine() != null) {
                    board.resetScores(match.aliveLine());
                }
                String aliveLine = "§aAlive: §f" + match.totalAlive();
                obj.getScore(aliveLine).setScore(2);
                match.setAliveLine(aliveLine);
            }
        }
    }
}
