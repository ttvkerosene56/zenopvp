package club.pvp.stats;

import club.pvp.ZenoPvPPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public final class StatsManager {

    private final ZenoPvPPlugin plugin;
    private final YamlConfiguration cfg;
    private final File file;

    public StatsManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stats.yml");
        this.cfg = YamlConfiguration.loadConfiguration(file);
    }

    private int get(UUID player, String key) {
        return cfg.getInt(player + "." + key, 0);
    }

    private void add(UUID player, String key) {
        cfg.set(player + "." + key, get(player, key) + 1);
        save();
    }

    public void addKill(UUID player) {
        add(player, "kills");
    }

    public void addDeath(UUID player) {
        add(player, "deaths");
    }

    public void addWin(UUID player) {
        add(player, "wins");
    }

    public void addLoss(UUID player) {
        add(player, "losses");
    }

    public int kills(UUID player) {
        return get(player, "kills");
    }

    public int deaths(UUID player) {
        return get(player, "deaths");
    }

    public int wins(UUID player) {
        return get(player, "wins");
    }

    public int losses(UUID player) {
        return get(player, "losses");
    }

    public void recordVersus(UUID winner, UUID loser) {
        add(winner, "h2h." + loser + ".wins");
        add(loser, "h2h." + winner + ".losses");
    }

    public void recordDraw(UUID a, UUID b) {
        add(a, "h2h." + b + ".draws");
        add(b, "h2h." + a + ".draws");
    }

    public int h2hWins(UUID player, UUID other) {
        return get(player, "h2h." + other + ".wins");
    }

    public int h2hLosses(UUID player, UUID other) {
        return get(player, "h2h." + other + ".losses");
    }

    public int h2hDraws(UUID player, UUID other) {
        return get(player, "h2h." + other + ".draws");
    }

    private void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save stats.yml: " + e.getMessage());
        }
    }
}
