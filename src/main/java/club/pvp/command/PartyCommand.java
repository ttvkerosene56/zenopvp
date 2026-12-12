package club.pvp.command;

import club.pvp.ZenoPvPPlugin;
import club.pvp.party.Party;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class PartyCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of("create", "invite", "accept", "deny", "leave",
            "kick", "disband", "list");

    private final ZenoPvPPlugin plugin;

    public PartyCommand(ZenoPvPPlugin plugin) {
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
            plugin.partyListener().openMenu(player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        Party party = plugin.parties().partyOf(player.getUniqueId());
        switch (sub) {
            case "create" -> {
                if (plugin.parties().create(player)) {
                    Msg.send(player, "§aParty created! Invite players with §e/party invite <player>§a.");
                    plugin.lobby().refreshPartyItem(player);
                } else {
                    Msg.send(player, "§cYou already have a party.");
                }
            }
            case "invite" -> {
                if (args.length < 2) {
                    Msg.send(player, "§cUsage: /party invite <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    Msg.send(player, "§cThat player is not online.");
                    return true;
                }
                if (!plugin.parties().invite(player, target)) {
                    Msg.send(player, "§cCould not invite. You must be a party leader and they must be online "
                            + "without a party.");
                }
            }
            case "accept" -> {
                UUID leader = findInviter(player.getUniqueId());
                if (leader == null) {
                    Msg.send(player, "§cYou have no pending party invites.");
                    return true;
                }
                if (plugin.parties().accept(player, leader)) {
                    plugin.lobby().refreshPartyItem(player);
                } else {
                    Msg.send(player, "§cThat party invite expired.");
                }
            }
            case "deny" -> {
                UUID leader = findInviter(player.getUniqueId());
                if (leader == null || !plugin.parties().deny(player, leader)) {
                    Msg.send(player, "§cYou have no pending party invites.");
                } else {
                    Msg.send(player, "§eInvite declined.");
                }
            }
            case "leave" -> {
                if (plugin.parties().leave(player)) {
                    Msg.send(player, "§eYou left the party.");
                } else {
                    Msg.send(player, "§cYou are not in a party.");
                }
            }
            case "kick" -> {
                if (args.length < 2) {
                    Msg.send(player, "§cUsage: /party kick <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null || !plugin.parties().kick(player, target.getUniqueId())) {
                    Msg.send(player, "§cCould not kick that player.");
                }
            }
            case "disband" -> {
                if (party != null && party.isLeader(player.getUniqueId())) {
                    plugin.parties().disband(party);
                } else {
                    Msg.send(player, "§cYou are not a party leader.");
                }
            }
            case "list" -> {
                if (party == null) {
                    Msg.send(player, "§cYou are not in a party.");
                    return true;
                }
                Msg.send(player, "§7Party (" + party.size() + "): §e"
                        + String.join(", ", party.memberNames()));
            }
            default -> Msg.send(player, "§cUsage: /party <" + String.join("|", SUBS) + ">");
        }
        return true;
    }

    private UUID findInviter(UUID player) {
        for (Party p : plugin.parties().partiesSnapshot()) {
            if (p.hasInvite(player)) {
                return p.leader();
            }
        }
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return SUBS.stream().filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("invite")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }
}
