package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.kit.Kit;
import club.pvp.menu.Menu;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class StatsCommand implements CommandExecutor, org.bukkit.command.TabCompleter {

    private final ZenoPvPPlugin plugin;

    public StatsCommand(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            Msg.send(sender, "Players only.");
            return true;
        }
        if (plugin.matches().get(player.getUniqueId()) != null) {
            Msg.send(player, "§cYou are in a match!");
            return true;
        }
        if (args.length == 0) {
            openStats(player, player, player.getUniqueId(), player.getName());
            return true;
        }
        Player online = Bukkit.getPlayerExact(args[0]);
        if (online != null) {
            openStats(player, online, online.getUniqueId(), online.getName());
            return true;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(args[0]);
        if (!offline.hasPlayedBefore() && offline.getName() == null) {
            Msg.send(player, "§cNo player named §e" + args[0] + "§c has played here.");
            return true;
        }
        String name = offline.getName() != null ? offline.getName() : args[0];
        openStats(player, offline.getPlayer(), offline.getUniqueId(), name);
        return true;
    }

    private void openStats(Player viewer, OfflinePlayer skullOwner, UUID target, String name) {
        Menu menu = new Menu(3, "§8Stats §7- " + name);

        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta skullMeta = (SkullMeta) head.getItemMeta();
        skullMeta.setDisplayName("§c§lDeaths");
        skullMeta.setLore(List.of("§7Deaths: §e" + plugin.stats().deaths(target)));
        if (skullOwner != null) {
            skullMeta.setOwningPlayer(skullOwner);
        }
        head.setItemMeta(skullMeta);

        menu.item(10, head);
        menu.item(12, named(Material.DIAMOND_SWORD, "§b§lKills",
                List.of("§7Kills: §e" + plugin.stats().kills(target))));
        menu.item(13, named(Material.NAME_TAG, "§e§l" + name,
                List.of("§7In-game name")));
        menu.item(14, named(Material.GOLD_BLOCK, "§6§lWins",
                List.of("§7Wins: §e" + plugin.stats().wins(target))));
        menu.item(16, named(Material.REDSTONE_BLOCK, "§4§lLosses",
                List.of("§7Losses: §e" + plugin.stats().losses(target))));
        menu.item(22, eloItem(target));
        menu.item(11, historyItem(target));
        menu.open(viewer);
    }

    private ItemStack historyItem(UUID target) {
        List<Map<?, ?>> history = plugin.stats().history(target);
        List<String> lore = new ArrayList<>();
        lore.add("§7Recent matches");
        if (history.isEmpty()) {
            lore.add("§8No matches yet.");
        }
        int i = 1;
        for (Map<?, ?> entry : history) {
            String result = String.valueOf(entry.get("result"));
            String label = switch (result) {
                case "W" -> "§aWin";
                case "L" -> "§cLoss";
                default -> "§eDraw";
            };
            String kit = String.valueOf(entry.get("kit"));
            String opponent = String.valueOf(entry.get("opponent"));
            String score = String.valueOf(entry.get("score"));
            String line = "§8" + i + ". " + label + " §7vs §f" + opponent + " §7(" + kit;
            if (!score.isEmpty() && !"null".equals(score)) {
                line += " " + score;
            }
            line += ")";
            lore.add(line);
            i++;
        }
        return named(Material.WRITABLE_BOOK, "§b§lMatch History", lore);
    }

    @Override
    public java.util.List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(java.util.Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase(java.util.Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return List.of();
    }

    private ItemStack eloItem(UUID target) {
        Map<String, Kit> unique = new LinkedHashMap<>();
        for (Kit kit : plugin.kits().kits().values()) {
            if (!kit.isCustom()) {
                unique.putIfAbsent(kit.display(), kit);
            }
        }
        List<Kit> kits = new ArrayList<>(unique.values());
        kits.sort((a, b) -> Integer.compare(plugin.elo().rating(target, b.eloKey()),
                plugin.elo().rating(target, a.eloKey())));
        List<String> lore = new ArrayList<>();
        lore.add("§7Ranked ELO per gamemode");
        for (Kit kit : kits) {
            lore.add("§e" + kit.display() + "§7: §b" + plugin.elo().rating(target, kit.eloKey()));
        }
        return named(Material.NETHER_STAR, "§b§lELO", lore);
    }

    private ItemStack named(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }
}
