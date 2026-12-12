package club.pvp.vip;

import club.pvp.ZenoPvPPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class TabListTags implements Listener {

    private static final String HEADER = "§c§lZENOPVP\n§fOfficial ZenoTiers PvP Server!";
    private static final String DASH_LINE = "§c&m----------------------------------------";
    private static final String OWNER_NAME = "kerosene56";
    private static final String[] TEAM_ORDER = {
            "zeno_owner", "zeno_admin", "zeno_mod", "zeno_vip", "zeno_tester", "zeno_default"};

    private final ZenoPvPPlugin plugin;

    public TabListTags(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        apply(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        refreshAll();
    }

    public void apply(Player player) {
        applyListName(player);
        applyTeam(player);
        applyHeaderFooter(player);
    }

    private void applyTeam(Player player) {
        org.bukkit.scoreboard.Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        for (String teamName : TEAM_ORDER) {
            if (board.getTeam(teamName) == null) {
                board.registerNewTeam(teamName);
            }
        }
        String want = teamName(player);
        for (String teamName : TEAM_ORDER) {
            org.bukkit.scoreboard.Team team = board.getTeam(teamName);
            if (!teamName.equals(want) && team.hasEntry(player.getName())) {
                team.removeEntry(player.getName());
            }
        }
        org.bukkit.scoreboard.Team team = board.getTeam(want);
        if (!team.hasEntry(player.getName())) {
            team.addEntry(player.getName());
        }
    }

    private String teamName(Player player) {
        if (player.getName().equalsIgnoreCase(OWNER_NAME)) {
            return "zeno_owner";
        }
        if (player.isOp() || player.hasPermission("zenopvp.admin")) {
            return "zeno_admin";
        }
        if (player.hasPermission("zenopvp.moderator")) {
            return "zeno_mod";
        }
        if (plugin.ranks().rank(player.getUniqueId()) == Rank.VIP) {
            return "zeno_vip";
        }
        if (plugin.ranks().rank(player.getUniqueId()) == Rank.TESTER) {
            return "zeno_tester";
        }
        return "zeno_default";
    }

    public void applyListName(Player player) {
        String name = player.getName();
        if (name.equalsIgnoreCase(OWNER_NAME)) {
            player.setPlayerListName("§6§l[OWNER] §6" + name);
        } else if (player.isOp() || player.hasPermission("zenopvp.admin")) {
            player.setPlayerListName("§5§lADMIN §5" + name);
        } else if (player.hasPermission("zenopvp.moderator")) {
            player.setPlayerListName("§b[MODERATOR] §b" + name);
        } else if (plugin.ranks().rank(player.getUniqueId()) == Rank.VIP) {
            player.setPlayerListName("§bVIP §b" + name);
        } else if (plugin.ranks().rank(player.getUniqueId()) == Rank.TESTER) {
            player.setPlayerListName("§c[TESTER] §f" + name);
        } else {
            player.setPlayerListName("§f" + name);
        }
    }

    public void refreshAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            apply(p);
        }
    }

    private void applyHeaderFooter(Player player) {
        player.setPlayerListHeader(HEADER);
        player.setPlayerListFooter("§7Online: §f" + Bukkit.getOnlinePlayers().size()
                + "\n" + DASH_LINE + "\n§fHave fun!");
    }
}
