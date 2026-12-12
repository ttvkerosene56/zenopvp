package club.pvp.party;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Party {

    public enum Mode {
        NONE,
        SPLIT,
        FFA
    }

    private final UUID leader;
    private final Set<UUID> members = new HashSet<>();
    private final Map<UUID, Long> invites = new HashMap<>();
    private Mode mode = Mode.NONE;
    private final Set<UUID> blueTeam = new LinkedHashSet<>();
    private final Set<UUID> redTeam = new LinkedHashSet<>();
    private final Set<UUID> ffaParticipants = new LinkedHashSet<>();

    public Party(UUID leader) {
        this.leader = leader;
        this.members.add(leader);
    }

    public UUID leader() {
        return leader;
    }

    public Set<UUID> members() {
        return members;
    }

    public int size() {
        return members.size();
    }

    public boolean isLeader(UUID player) {
        return leader.equals(player);
    }

    public boolean isMember(UUID player) {
        return members.contains(player);
    }

    public void invite(UUID target, long expiresAt) {
        invites.put(target, expiresAt);
    }

    public boolean hasInvite(UUID target) {
        Long expiry = invites.get(target);
        if (expiry == null) {
            return false;
        }
        if (expiry < System.currentTimeMillis()) {
            invites.remove(target);
            return false;
        }
        return true;
    }

    public void removeInvite(UUID target) {
        invites.remove(target);
    }

    public boolean addMember(UUID target) {
        boolean added = members.add(target);
        if (added && mode == Mode.SPLIT) {
            blueTeam.add(target);
        }
        return added;
    }

    public boolean removeMember(UUID target) {
        invites.remove(target);
        blueTeam.remove(target);
        redTeam.remove(target);
        ffaParticipants.remove(target);
        return members.remove(target);
    }

    public Mode mode() {
        return mode;
    }

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    public Set<UUID> blueTeam() {
        return blueTeam;
    }

    public Set<UUID> redTeam() {
        return redTeam;
    }

    public Set<UUID> ffaParticipants() {
        return ffaParticipants;
    }

    public boolean inBlue(UUID player) {
        return blueTeam.contains(player);
    }

    public boolean inRed(UUID player) {
        return redTeam.contains(player);
    }

    public boolean participating(UUID player) {
        return ffaParticipants.contains(player);
    }

    public void setupSplit() {
        mode = Mode.SPLIT;
        blueTeam.clear();
        redTeam.clear();
        ffaParticipants.clear();
        blueTeam.addAll(members);
    }

    public void setupFfa() {
        mode = Mode.FFA;
        blueTeam.clear();
        redTeam.clear();
        ffaParticipants.clear();
        ffaParticipants.addAll(members);
    }

    public void resetSetup() {
        mode = Mode.NONE;
        blueTeam.clear();
        redTeam.clear();
        ffaParticipants.clear();
    }

    public void moveToOtherTeam(UUID player) {
        if (blueTeam.contains(player)) {
            blueTeam.remove(player);
            redTeam.add(player);
        } else {
            redTeam.remove(player);
            blueTeam.add(player);
        }
    }

    public void msgMembers(String message) {
        for (UUID id : members) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) {
                p.sendMessage(message);
            }
        }
    }

    public List<String> memberNames() {
        List<String> names = new ArrayList<>();
        for (UUID id : members) {
            Player p = Bukkit.getPlayer(id);
            names.add(p != null ? p.getName() : "?");
        }
        return names;
    }
}
