package club.pvp.vip;

import club.pvp.PvpClubPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class RankManager {

    private final PvpClubPlugin plugin;
    private final Map<UUID, Rank> ranks = new HashMap<>();

    public RankManager(PvpClubPlugin plugin) {
        this.plugin = plugin;
        load();
    }

    private File file() {
        return new File(plugin.getDataFolder(), "ranks.yml");
    }

    private void load() {
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file());
        ConfigurationSection s = cfg.getConfigurationSection("players");
        if (s == null) {
            return;
        }
        for (String key : s.getKeys(false)) {
            Rank rank = Rank.parse(s.getString(key));
            try {
                if (rank != null && rank.isPaid()) {
                    ranks.put(UUID.fromString(key), rank);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, Rank> e : ranks.entrySet()) {
            cfg.set("players." + e.getKey(), e.getValue().name());
        }
        try {
            cfg.save(file());
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save ranks.yml: " + ex.getMessage());
        }
    }

    public Rank rank(UUID player) {
        return ranks.getOrDefault(player, Rank.NONE);
    }

    public void setRank(UUID player, Rank rank) {
        if (rank == null || !rank.isPaid()) {
            ranks.remove(player);
        } else {
            ranks.put(player, rank);
        }
        save();
    }
}
