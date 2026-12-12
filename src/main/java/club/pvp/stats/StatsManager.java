package club.pvp.stats;

import club.pvp.PvpClubPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class StatsManager {

    private final PvpClubPlugin plugin;
    private final YamlConfiguration cfg;
    private final File file;

    public StatsManager(PvpClubPlugin plugin) {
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

    public void addHistory(UUID player, String kit, String result, String opponent, String score) {
        Map<String, String> entry = new LinkedHashMap<>();
        entry.put("kit", kit);
        entry.put("result", result);
        entry.put("opponent", opponent);
        entry.put("score", score);
        List<Map<?, ?>> history = new ArrayList<>(cfg.getMapList(player + ".history"));
        history.add(0, entry);
        int limit = plugin.settings().matchHistoryLimit();
        while (history.size() > limit) {
            history.remove(history.size() - 1);
        }
        cfg.set(player + ".history", history);
        save();
    }

    public List<Map<?, ?>> history(UUID player) {
        return cfg.getMapList(player + ".history");
    }

    private void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save stats.yml: " + e.getMessage());
        }
    }
}
