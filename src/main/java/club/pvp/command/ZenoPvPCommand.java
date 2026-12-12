package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.arena.ArenaType;
import club.pvp.arena.ArenaManager;
import club.pvp.kit.Kit;
import club.pvp.kit.KitCategory;
import club.pvp.util.Msg;
import club.pvp.vip.Rank;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

public final class ZenoPvPCommand implements CommandExecutor, TabCompleter {

    private static final List<String> ADMIN = List.of("setlobby", "lobbypos1", "lobbypos2", "lobbybackup", "lobbyrestore",
            "pos1", "pos2", "spawn", "createtemplate", "createkit", "savekit", "kitarena", "kiticon", "templates", "kits",
            "instances", "vip", "unvip", "tester", "untester", "items", "broadcast");

    private final ZenoPvPPlugin plugin;

    public ZenoPvPCommand(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                Msg.send(player, "§7Player commands: §e/stats§7, §e/leave§7, §e/resign§7, §e/party");
            } else {
                Msg.send(sender, "§7Admin: vip <player>, unvip <player>, kits, templates, instances, "
                        + "lobbybackup, lobbyrestore");
            }
            return true;
        }
        if (!sender.hasPermission("zenopvp.admin")) {
            Msg.send(sender, "§cNo permission.");
            return true;
        }
        Player player = sender instanceof Player p ? p : null;
        try {
            handleAdmin(sender, player, args[0].toLowerCase(Locale.ROOT), args);
        } catch (Throwable t) {
            plugin.getLogger().log(Level.SEVERE, "[zpvp] Error while running /zpvp " + args[0], t);
            Msg.send(sender, "§cInternal error while running that command — the real cause is now in the server console.");
        }
        return true;
    }

    private void handleAdmin(CommandSender sender, Player player, String sub, String[] args) {
        ArenaManager.Draft draft = player == null ? null : plugin.arenas().draft(player.getUniqueId());
        switch (sub) {
            case "setlobby" -> {
                if (player == null) {
                    Msg.send(sender, "§cIn-game only.");
                    return;
                }
                plugin.lobby().setLobby(player.getLocation());
                plugin.lobby().toLobby(player);
                Msg.send(player, "§aLobby set to your position.");
            }
            case "lobbypos1" -> {
                if (player == null) {
                    Msg.send(sender, "§cIn-game only.");
                    return;
                }
                plugin.lobby().setLobbyPos1(player.getLocation());
                Msg.send(sender, plugin.lobby().regionSet() ? "§aLobby pos1 set. Spawn region fully protected."
                        : "§aLobby pos1 set. Now run §e/zpvp lobbypos2§a.");
            }
            case "lobbypos2" -> {
                if (player == null) {
                    Msg.send(sender, "§cIn-game only.");
                    return;
                }
                plugin.lobby().setLobbyPos2(player.getLocation());
                Msg.send(sender, plugin.lobby().regionSet() ? "§aLobby pos2 set. Spawn region fully protected."
                        : "§aLobby pos2 set. Now run §e/zpvp lobbypos1§a.");
            }
            case "lobbybackup" -> {
                int blocks = plugin.lobby().saveSnapshot(sender);
                if (blocks == -6) {
                    Msg.send(sender, "§aSaving lobby snapshot...");
                } else if (blocks == -5) {
                    Msg.send(sender, "§cLobby region is too big to snapshot (max §e10,000,000§c blocks)."
                            + " Re-select a smaller area with §e/zpvp lobbypos1§c and §e/zpvp lobbypos2§c.");
                } else if (blocks == -3) {
                    Msg.send(sender, "§cA lobby save or restore is already running.");
                } else {
                    Msg.send(sender, "§cCould not save snapshot. Set the region first with §e/zpvp lobbypos1§c and §e/zpvp lobbypos2§c.");
                }
            }
            case "lobbyrestore" -> {
                int result = plugin.lobby().restoreSnapshot(sender);
                if (result == -1) {
                    Msg.send(sender, "§cNo lobby snapshot found.");
                } else if (result == -2) {
                    String world = plugin.lobby().lastSnapshotWorld();
                    if (world.isEmpty()) {
                        Msg.send(sender, "§cThe snapshot file is empty or corrupted. Run §e/zpvp lobbybackup§c again.");
                    } else {
                        Msg.send(sender, "§cThe snapshot was saved in world '§e" + world
                                + "§c' which is not loaded.");
                    }
                } else if (result == -3) {
                    Msg.send(sender, "§cA lobby save or restore is already in progress.");
                } else if (result == -8) {
                    Msg.send(sender, "§cThe snapshot file is invalid (missing world header)."
                            + " Run §e/zpvp lobbybackup§c again.");
                } else if (result == -4) {
                    Msg.send(sender, "§aRestoring lobby snapshot...");
                } else {
                    Msg.send(sender, "§aRestoring §e" + result + "§a blocks...");
                }
            }
            case "pos1" -> {
                if (player == null) {
                    Msg.send(sender, "§cIn-game only.");
                    return;
                }
                draft.pos1 = player.getLocation();
                Msg.send(player, "§aPos1 set.");
            }
            case "pos2" -> {
                if (player == null) {
                    Msg.send(sender, "§cIn-game only.");
                    return;
                }
                draft.pos2 = player.getLocation();
                Msg.send(player, "§aPos2 set.");
            }
            case "spawn" -> {
                if (player == null) {
                    Msg.send(sender, "§cIn-game only.");
                    return;
                }
                if (args.length < 2) {
                    Msg.send(player, "§cUsage: /zpvp spawn <a|b>");
                    return;
                }
                if (args[1].equalsIgnoreCase("a")) {
                    draft.spawnA = player.getLocation();
                } else {
                    draft.spawnB = player.getLocation();
                }
                Msg.send(player, "§aSpawn " + args[1].toUpperCase(Locale.ROOT) + " set.");
            }
            case "createtemplate" -> {
                if (player == null) {
                    Msg.send(sender, "§cIn-game only.");
                    return;
                }
                if (args.length < 3) {
                    Msg.send(sender, "§cUsage: /zpvp createtemplate <name> <normal|terrain>");
                    return;
                }
                ArenaType type = ArenaType.parse(args[2]);
                if (type == null) {
                    Msg.send(sender, "§cUnknown arena type. Use normal or terrain.");
                    return;
                }
                plugin.arenas().autoDraft(plugin.arenas().draft(player.getUniqueId()), player.getLocation(), type);
                if (plugin.arenas().createTemplate(player.getUniqueId(), args[1], type)) {
                    Msg.send(sender, "§aArena template §e" + args[1] + "§a created (§e" + type.display()
                            + "§a). Kits of this type will use it.");
                } else {
                    Msg.send(sender, "§cCould not create template. Make sure pos1, pos2, spawn a and spawn b "
                            + "are set in the same world (max " + ArenaManager.MAX_AXIS + " blocks wide, "
                            + ArenaManager.MAX_HEIGHT + " tall).");
                }
            }
            case "createkit" -> {
                if (args.length < 3) {
                    Msg.send(sender, "§cUsage: /zpvp createkit <name> <normal|subtiers> [icon material]");
                    return;
                }
                KitCategory category = KitCategory.parse(args[2]);
                if (category == null) {
                    Msg.send(sender, "§cUnknown category. Use normal or subtiers.");
                    return;
                }
                if (plugin.kits().getFlexible(String.join(" ", Arrays.copyOfRange(args, 1, args.length))) != null) {
                    Msg.send(sender, "§cA kit with that name already exists.");
                    return;
                }
                org.bukkit.Material icon = org.bukkit.Material.IRON_SWORD;
                if (args.length >= 4) {
                    org.bukkit.Material parsed = org.bukkit.Material.matchMaterial(args[3]);
                    if (parsed == null) {
                        Msg.send(sender, "§cUnknown material " + args[3] + ".");
                        return;
                    }
                    icon = parsed;
                }
                String kitName = args[1];
                String lower = kitName.toLowerCase(Locale.ROOT);
                if (category == KitCategory.SUBTIERS && !lower.startsWith("sub:")) {
                    kitName = "sub:" + kitName;
                }
                plugin.kits().create(kitName, icon, ArenaType.NORMAL, category);
                Msg.send(sender, "§aKit §e" + kitName + "§a created in §e" + category.display()
                        + "§a. Gear up and run /zpvp savekit " + kitName + " to set its contents.");
            }
            case "savekit" -> {
                if (player == null) {
                    Msg.send(sender, "§cIn-game only.");
                    return;
                }
                if (args.length < 2) {
                    Msg.send(sender, "§cUsage: /zpvp savekit <kit> — saves your current inventory, armor and offhand as the kit for everyone");
                    return;
                }
                Kit kit = plugin.kits().getFlexible(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
                if (kit == null) {
                    Msg.send(sender, "§cUnknown kit. Create it first with /zpvp createkit.");
                    return;
                }
                org.bukkit.inventory.ItemStack[] storage = player.getInventory().getStorageContents();
                org.bukkit.inventory.ItemStack[] contents = new org.bukkit.inventory.ItemStack[storage.length];
                for (int i = 0; i < storage.length; i++) {
                    contents[i] = storage[i] == null || storage[i].getType().isAir() ? null : storage[i].clone();
                }
                org.bukkit.inventory.ItemStack[] armor = player.getInventory().getArmorContents();
                for (int i = 0; i < armor.length; i++) {
                    armor[i] = armor[i] == null || armor[i].getType().isAir() ? null : armor[i].clone();
                }
                org.bukkit.inventory.ItemStack offhand = player.getInventory().getItemInOffHand();
                kit.setContents(contents);
                kit.setArmor(armor);
                kit.setOffhand(offhand == null || offhand.getType().isAir() ? null : offhand.clone());
                plugin.kits().saveAll();
                plugin.playerKits().resetAllForKit(kit.name());
                Msg.send(sender, "§aKit §e" + kit.name() + "§a saved for everyone from your inventory."
                        + " Everyone's personal layouts for it were reset.");
            }
            case "kitarena" -> {
                if (args.length < 3) {
                    Msg.send(sender, "§cUsage: /zpvp kitarena <kit> <normal|terrain>");
                    return;
                }
                Kit kit = plugin.kits().getFlexible(String.join(" ", Arrays.copyOfRange(args, 1, args.length - 1)));
                if (kit == null) {
                    Msg.send(sender, "§cUnknown kit.");
                    return;
                }
                ArenaType type = ArenaType.parse(args[args.length - 1]);
                if (type == null) {
                    Msg.send(sender, "§cUnknown arena type. Use normal or terrain.");
                    return;
                }
                kit.setArenaType(type);
                plugin.kits().saveAll();
                Msg.send(sender, "§aKit §e" + kit.name() + "§a now uses §e" + type.display() + "§a arenas.");
            }
            case "kiticon" -> {
                if (player == null) {
                    Msg.send(sender, "§cIn-game only.");
                    return;
                }
                if (args.length < 2) {
                    Msg.send(sender, "§cUsage: /zpvp kiticon <kit> — hold the item you want as the icon");
                    return;
                }
                Kit kit = plugin.kits().getFlexible(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
                if (kit == null) {
                    Msg.send(sender, "§cUnknown kit.");
                    return;
                }
                org.bukkit.inventory.ItemStack held = player.getInventory().getItemInMainHand();
                if (held == null || held.getType().isAir()) {
                    Msg.send(sender, "§cHold the item you want as the icon.");
                    return;
                }
                kit.setIcon(held.getType());
                plugin.kits().saveAll();
                Msg.send(sender, "§aKit §e" + kit.name() + "§a icon set to §e" + held.getType().name() + "§a.");
            }
            case "kits" -> {
                if (plugin.kits().kits().isEmpty()) {
                    Msg.send(sender, "§7No kits yet.");
                    return;
                }
                Msg.send(sender, "§7Kits:");
                plugin.kits().kits().values().forEach(k ->
                        Msg.send(sender, "§8 - §e" + k.name() + " §7(category: " + k.category().display()
                                + ", icon: " + k.icon().name() + ")"));
            }
            case "templates" -> {
                if (plugin.arenas().templates().isEmpty()) {
                    Msg.send(sender, "§7No arena templates yet.");
                    return;
                }
                Msg.send(sender, "§7Arena templates:");
                plugin.arenas().templates().values().forEach(t ->
                        Msg.send(sender, "§8 - §e" + t.name() + " §7(" + t.type().display() + ") in "
                                + t.worldName()));
            }
            case "instances" -> Msg.send(sender, "§7Active arena instances: §e"
                    + plugin.arenas().activeInstances());
            case "vip" -> {
                if (args.length < 2) {
                    Msg.send(sender, "§cUsage: /zpvp vip <player>");
                    return;
                }
                OfflinePlayer target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    target = Bukkit.getOfflinePlayer(args[1]);
                }
                plugin.ranks().setRank(target.getUniqueId(), Rank.VIP);
                String name = target.getName() != null ? target.getName() : args[1];
                Msg.send(sender, "§aGave §6VIP §ato §e" + name + "§a.");
                if (target.isOnline() && target.getPlayer() != null) {
                    if (plugin.matches().get(target.getPlayer().getUniqueId()) == null) {
                        plugin.lobby().giveLobbyItems(target.getPlayer(), true);
                    }
                    plugin.tabTags().apply(target.getPlayer());
                }
            }
            case "unvip" -> {
                if (args.length < 2) {
                    Msg.send(sender, "§cUsage: /zpvp unvip <player>");
                    return;
                }
                OfflinePlayer target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    target = Bukkit.getOfflinePlayer(args[1]);
                }
                plugin.ranks().setRank(target.getUniqueId(), Rank.NONE);
                String name = target.getName() != null ? target.getName() : args[1];
                Msg.send(sender, "§aRemoved §6VIP §afrom §e" + name + "§a.");
                if (target.isOnline() && target.getPlayer() != null) {
                    Player t = target.getPlayer();
                    if (plugin.matches().get(t.getUniqueId()) == null
                            && plugin.lobby().isLobbyWorld(t.getWorld())) {
                        t.getInventory().setArmorContents(null);
                        plugin.lobby().giveLobbyItems(t, true);
                    }
                    plugin.tabTags().apply(t);
                }
            }
            case "tester" -> {
                if (args.length < 2) {
                    Msg.send(sender, "§cUsage: /zpvp tester <player>");
                    return;
                }
                OfflinePlayer target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    target = Bukkit.getOfflinePlayer(args[1]);
                }
                plugin.ranks().setRank(target.getUniqueId(), Rank.TESTER);
                String name = target.getName() != null ? target.getName() : args[1];
                Msg.send(sender, "§aGave §c[TESTER] §ato §e" + name + "§a.");
                if (target.getPlayer() != null) {
                    plugin.tabTags().apply(target.getPlayer());
                }
            }
            case "untester" -> {
                if (args.length < 2) {
                    Msg.send(sender, "§cUsage: /zpvp untester <player>");
                    return;
                }
                OfflinePlayer target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    target = Bukkit.getOfflinePlayer(args[1]);
                }
                plugin.ranks().setRank(target.getUniqueId(), Rank.NONE);
                String name = target.getName() != null ? target.getName() : args[1];
                Msg.send(sender, "§aRemoved §c[TESTER] §afrom §e" + name + "§a.");
                if (target.getPlayer() != null) {
                    plugin.tabTags().apply(target.getPlayer());
                }
            }
            case "broadcast" -> {
                if (args.length < 2) {
                    Msg.send(sender, "§cUsage: /zpvp broadcast <message>");
                    return;
                }
                StringBuilder sb = new StringBuilder("§e");
                for (int i = 1; i < args.length; i++) {
                    if (i > 1) {
                        sb.append(' ');
                    }
                    sb.append(args[i]);
                }
                for (Player p : Bukkit.getOnlinePlayers()) {
                    Msg.actionBar(p, sb.toString());
                }
                Msg.send(Bukkit.getConsoleSender(), sb.toString());
            }
            case "items" -> {
                if (player == null) {
                    Msg.send(sender, "§cIn-game only.");
                    return;
                }
                plugin.lobby().allowLobbyItems(player.getUniqueId());
                plugin.lobby().giveLobbyItems(player, true);
                Msg.send(player, "§aLobby items given.");
            }
            default -> Msg.send(sender, "§7Admin: setlobby, lobbypos1, lobbypos2, lobbybackup, lobbyrestore, "
                    + "pos1, pos2, spawn <a|b>, createtemplate <name> <type>, createkit <name> <category> [icon], "
                    + "savekit <kit>, "
                    + "kitarena <kit> <type>, kiticon <kit>, kits, templates, instances, vip <player>, unvip <player>, "
                    + "tester <player>, untester <player>, items, broadcast <message>");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("zenopvp.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return ADMIN.stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("spawn")) {
            return List.of("a", "b");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("vip") || args[0].equalsIgnoreCase("unvip")
                || args[0].equalsIgnoreCase("tester") || args[0].equalsIgnoreCase("untester"))) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("createtemplate")) {
            return List.of("normal", "terrain").stream()
                    .filter(s -> s.startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("createkit")) {
            return List.of("normal", "subtiers").stream()
                    .filter(s -> s.startsWith(args[2].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length >= 2 && (args[0].equalsIgnoreCase("kiticon")
                || args[0].equalsIgnoreCase("savekit"))) {
            return plugin.kits().kits().keySet().stream()
                    .map(s -> s.replace(' ', '_'))
                    .filter(s -> s.startsWith(String.join("_", Arrays.copyOfRange(args, 1, args.length))
                            .toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("kitarena")) {
            if (args.length == 2 || !List.of("normal", "terrain").contains(args[args.length - 1].toLowerCase(Locale.ROOT))) {
                return plugin.kits().kits().keySet().stream()
                        .map(s -> s.replace(' ', '_'))
                        .filter(s -> s.startsWith(String.join("_", Arrays.copyOfRange(args, 1, args.length))
                                .toLowerCase(Locale.ROOT)))
                        .toList();
            }
            return List.of("normal", "terrain").stream()
                    .filter(s -> s.startsWith(args[args.length - 1].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
