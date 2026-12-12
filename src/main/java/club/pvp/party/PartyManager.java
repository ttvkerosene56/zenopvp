package club.pvp.party;

import club.pvp.PvpClubPlugin;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class PartyManager {

    private static final long INVITE_EXPIRY_MS = 60_000L;

    private final PvpClubPlugin plugin;
    private final Map<UUID, Party> byMember = new HashMap<>();

    public PartyManager(PvpClubPlugin plugin) {
        this.plugin = plugin;
    }

    private final Set<Party> allParties = new LinkedHashSet<>();

    public Party partyOf(UUID player) {
        return byMember.get(player);
    }

    public java.util.List<Party> partiesSnapshot() {
        return new ArrayList<>(allParties);
    }

    public boolean create(Player leader) {
        if (byMember.containsKey(leader.getUniqueId())) {
            return false;
        }
        Party party = new Party(leader.getUniqueId());
        byMember.put(leader.getUniqueId(), party);
        allParties.add(party);
        plugin.lobby().refreshPartyItem(leader);
        return true;
    }

    public boolean invite(Player leader, Player target) {
        Party party = byMember.get(leader.getUniqueId());
        if (party == null || !party.isLeader(leader.getUniqueId()) || target == null) {
            return false;
        }
        if (byMember.containsKey(target.getUniqueId())) {
            return false;
        }
        party.invite(target.getUniqueId(), System.currentTimeMillis() + INVITE_EXPIRY_MS);
        Msg.send(target, "§eYou were invited to §6" + leader.getName() + "§e's party! "
                + "Use the party item or §e/party accept§e.");
        party.msgMembers("§6" + leader.getName() + " §einvited §7" + target.getName() + " §eto the party.");
        plugin.lobby().refreshPartyItem(target);
        return true;
    }

    public boolean accept(Player player, UUID leader) {
        Party party = byMember.get(leader);
        if (party == null || !party.hasInvite(player.getUniqueId())) {
            return false;
        }
        party.removeInvite(player.getUniqueId());
        party.addMember(player.getUniqueId());
        byMember.put(player.getUniqueId(), party);
        party.msgMembers("§7" + player.getName() + " §ejoined the party! §7(" + party.size() + " members)");
        plugin.lobby().refreshPartyItem(player);
        for (UUID id : party.members()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                plugin.lobby().refreshPartyItem(p);
            }
        }
        return true;
    }

    public boolean deny(Player player, UUID leader) {
        Party party = byMember.get(leader);
        if (party == null || !party.hasInvite(player.getUniqueId())) {
            return false;
        }
        party.removeInvite(player.getUniqueId());
        plugin.lobby().refreshPartyItem(player);
        return true;
    }

    public boolean kick(Player leader, UUID target) {
        Party party = byMember.get(leader);
        if (party == null || !party.isLeader(leader.getUniqueId()) || !party.isMember(target)) {
            return false;
        }
        party.removeMember(target);
        byMember.remove(target);
        Player t = Bukkit.getPlayer(target);
        if (t != null) {
            Msg.send(t, "§cYou were kicked from the party.");
            plugin.lobby().refreshPartyItem(t);
        }
        party.msgMembers("§7" + (t != null ? t.getName() : "someone") + " §ewas kicked from the party.");
        for (UUID id : party.members()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                plugin.lobby().refreshPartyItem(p);
            }
        }
        return true;
    }

    public boolean leave(Player player) {
        Party party = byMember.get(player.getUniqueId());
        if (party == null) {
            return false;
        }
        if (party.isLeader(player.getUniqueId())) {
            disband(party);
            return true;
        }
        party.removeMember(player.getUniqueId());
        byMember.remove(player.getUniqueId());
        party.msgMembers("§7" + player.getName() + " §eleft the party.");
        plugin.lobby().refreshPartyItem(player);
        for (UUID id : party.members()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                plugin.lobby().refreshPartyItem(p);
            }
        }
        return true;
    }

    public void disband(Party party) {
        allParties.remove(party);
        for (UUID id : party.members()) {
            byMember.remove(id);
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                Msg.send(p, "§cThe party was disbanded.");
                plugin.lobby().refreshPartyItem(p);
            }
        }
    }

    public void onQuit(Player player) {
        UUID id = player.getUniqueId();
        plugin.queues().leaveAll(player.getUniqueId());
        if (KitEditingSafe(player)) {
            club.pvp.kit.KitEditing.restore(player);
        }
        Party party = byMember.get(id);
        if (party == null) {
            return;
        }
        if (party.isLeader(id)) {
            disband(party);
        } else {
            party.removeMember(id);
            byMember.remove(id);
            party.msgMembers("§7" + player.getName() + " §eleft the party.");
        }
    }

    private boolean KitEditingSafe(Player player) {
        return club.pvp.kit.KitEditing.isEditing(player);
    }
}
