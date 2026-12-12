package club.pvp.match;

import club.pvp.arena.ArenaInstance;
import club.pvp.kit.Kit;
import org.bukkit.Location;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Match {

    private final List<List<UUID>> teams;
    private final Kit kit;
    private final ArenaInstance instance;
    private final boolean ranked;
    private final Map<UUID, Location> returnTo = new HashMap<>();
    private final Set<UUID> dead = new HashSet<>();
    private final Set<UUID> inactive = new HashSet<>();
    private final Set<UUID> spectators = new HashSet<>();
    private final int[] roundWins;
    private String aliveLine;
    private String roundLine;
    private boolean countingDown = true;
    private boolean ended = false;
    private int firstTo = -1;

    public Match(List<List<UUID>> teams, Kit kit, ArenaInstance instance) {
        this(teams, kit, instance, false);
    }

    public Match(List<List<UUID>> teams, Kit kit, ArenaInstance instance, boolean ranked) {
        this.teams = teams;
        this.kit = kit;
        this.instance = instance;
        this.ranked = ranked;
        this.roundWins = new int[teams.size()];
    }

    public int roundWins(int team) {
        return team >= 0 && team < roundWins.length ? roundWins[team] : 0;
    }

    public int addRoundWin(int team) {
        if (team >= 0 && team < roundWins.length) {
            return ++roundWins[team];
        }
        return 0;
    }

    public String roundLine() {
        return roundLine;
    }

    public void setRoundLine(String roundLine) {
        this.roundLine = roundLine;
    }

    public void resetRoundState() {
        dead.clear();
    }

    public boolean isRanked() {
        return ranked;
    }

    public int firstTo() {
        return firstTo > 0 ? firstTo : kit.firstTo();
    }

    public void setFirstTo(int firstTo) {
        this.firstTo = Math.max(1, firstTo);
    }

    public List<List<UUID>> teams() {
        return teams;
    }

    public Kit kit() {
        return kit;
    }

    public ArenaInstance instance() {
        return instance;
    }

    public Map<UUID, Location> returnTo() {
        return returnTo;
    }

    public Set<UUID> spectators() {
        return spectators;
    }

    public boolean isCountingDown() {
        return countingDown;
    }

    public void setCountingDown(boolean countingDown) {
        this.countingDown = countingDown;
    }

    public boolean isEnded() {
        return ended;
    }

    public void setEnded(boolean ended) {
        this.ended = ended;
    }

    public boolean isParticipant(UUID player) {
        for (List<UUID> team : teams) {
            if (team.contains(player)) {
                return true;
            }
        }
        return false;
    }

    public int teamOf(UUID player) {
        for (int i = 0; i < teams.size(); i++) {
            if (teams.get(i).contains(player)) {
                return i;
            }
        }
        return -1;
    }

    public void markDead(UUID player) {
        dead.add(player);
    }

    public void markInactive(UUID player) {
        inactive.add(player);
    }

    public boolean isDead(UUID player) {
        return dead.contains(player);
    }

    public int aliveInTeam(int team) {
        int n = 0;
        for (UUID id : teams.get(team)) {
            if (!dead.contains(id) && !inactive.contains(id)) {
                n++;
            }
        }
        return n;
    }

    public int totalAlive() {
        int n = 0;
        for (int t = 0; t < teams.size(); t++) {
            n += aliveInTeam(t);
        }
        return n;
    }

    public String aliveLine() {
        return aliveLine;
    }

    public void setAliveLine(String aliveLine) {
        this.aliveLine = aliveLine;
    }
}
