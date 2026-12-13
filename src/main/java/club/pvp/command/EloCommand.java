package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.ranked.EloTier;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class EloCommand implements CommandExecutor, TabCompleter {

    private static final int TOP_LIMIT = 10;

    private final ZenoPvPPlugin plugin;

    public EloCommand(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("me")) {
            if (!(sender instanceof Player player)) {
                Msg.send(sender, "Players only. Use /elo top <gamemode>.");
                return true;
            }
            sendRatings(player, player.getUniqueId(), player.getName());
            return true;
        }
        if (args[0].equalsIgnoreCase("top")) {
            if (args.length < 2) {
                Msg.send(sender, "§cUsage: /elo top <gamemode> (" + gamemodeList() + ")");
                return true;
            }
            Kit kit = null;
            for (Kit k : plugin.kits().kits().values()) {
                if (!k.isCustom() && k.display().equalsIgnoreCase(args[1])) {
                    kit = k;
                    break;
                }
            }
            if (kit == null) {
                kit = plugin.kits().get(args[1]);
            }
            if (kit == null || kit.isCustom()) {
                Msg.send(sender, "§cUnknown gamemode. Gamemodes: §e" + gamemodeList());
                return true;
            }
            Msg.send(sender, "§6§lTop ELO §7- §e" + kit.display());
            List<Map.Entry<UUID, Integer>> top = plugin.elo().top(kit.eloKey(), TOP_LIMIT);
            if (top.isEmpty()) {
                Msg.send(sender, "§8No ranked matches played yet.");
                return true;
            }
            int place = 1;
            for (Map.Entry<UUID, Integer> entry : top) {
                OfflinePlayer player = Bukkit.getOfflinePlayer(entry.getKey());
                String name = player.getName() != null ? player.getName() : "?";
                EloTier tier = EloTier.of(entry.getValue());
                Msg.send(sender, "§e" + place + ". §f" + name + " §7- §b" + entry.getValue()
                        + " §7[" + tier.tag() + "§7]");
                place++;
            }
            return true;
        }
        Player online = Bukkit.getPlayerExact(args[0]);
        if (online != null) {
            sendRatings(sender, online.getUniqueId(), online.getName());
            return true;
        }
        Msg.send(sender, "§cUsage: /elo [me|top <gamemode>|<player>]");
        return true;
    }

    private void sendRatings(CommandSender viewer, UUID target, String name) {
        Map<String, Kit> unique = new LinkedHashMap<>();
        for (Kit kit : plugin.kits().kits().values()) {
            if (!kit.isCustom()) {
                unique.putIfAbsent(kit.display(), kit);
            }
        }
        if (unique.isEmpty()) {
            Msg.send(viewer, "§8No gamemodes yet.");
            return;
        }
        List<Kit> kits = new ArrayList<>(unique.values());
        kits.sort((a, b) -> Integer.compare(plugin.elo().rating(target, b.eloKey()),
                plugin.elo().rating(target, a.eloKey())));
        Msg.send(viewer, "§6§lELO §7- §e" + name);
        for (Kit kit : kits) {
            int rating = plugin.elo().rating(target, kit.eloKey());
            EloTier tier = EloTier.of(rating);
            Msg.send(viewer, "§8 - §e" + kit.display() + "§7: §b" + rating + " §7[" + tier.tag() + "§7]");
        }
    }

    private String gamemodeList() {
        Set<String> seen = new HashSet<>();
        List<String> names = new ArrayList<>();
        for (Kit kit : plugin.kits().kits().values()) {
            if (!kit.isCustom() && seen.add(kit.display())) {
                names.add(kit.display());
            }
        }
        return String.join(", ", names);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> options = new ArrayList<>(List.of("me", "top"));
            for (Player player : Bukkit.getOnlinePlayers()) {
                options.add(player.getName());
            }
            return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("top")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return plugin.kits().kits().values().stream()
                    .filter(k -> !k.isCustom())
                    .map(Kit::display)
                    .distinct()
                    .filter(d -> d.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return List.of();
    }
}
