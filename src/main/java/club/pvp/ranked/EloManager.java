package club.pvp.ranked;

import club.pvp.PvpClubPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class EloManager {

    private final PvpClubPlugin plugin;
    private final int defaultRating;
    private final int kFactor;
    private final int minRating;
    private final Map<UUID, Map<String, Integer>> ratings = new HashMap<>();

    public EloManager(PvpClubPlugin plugin) {
        this.plugin = plugin;
        this.defaultRating = plugin.settings().eloDefaultRating();
        this.kFactor = plugin.settings().eloKFactor();
        this.minRating = plugin.settings().eloMinRating();
        load();
    }

    private File file() {
        return new File(plugin.getDataFolder(), "elo.yml");
    }

    private void load() {
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file());
        ConfigurationSection root = cfg.getConfigurationSection("players");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            ConfigurationSection s = root.getConfigurationSection(key);
            if (s == null) {
                continue;
            }
            Map<String, Integer> kits = new HashMap<>();
            for (String kit : s.getKeys(false)) {
                kits.put(kit.toLowerCase(), s.getInt(kit, defaultRating));
            }
            ratings.put(id, kits);
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, Map<String, Integer>> e : ratings.entrySet()) {
            for (Map.Entry<String, Integer> kit : e.getValue().entrySet()) {
                cfg.set("players." + e.getKey() + "." + kit.getKey(), kit.getValue());
            }
        }
        try {
            cfg.save(file());
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save elo.yml: " + ex.getMessage());
        }
    }

    public int rating(UUID player, String kit) {
        Map<String, Integer> kits = ratings.get(player);
        if (kits == null) {
            return defaultRating;
        }
        return kits.getOrDefault(kit.toLowerCase(), defaultRating);
    }

    public List<Map.Entry<UUID, Integer>> top(String kit, int limit) {
        List<Map.Entry<UUID, Integer>> entries = new ArrayList<>();
        for (Map.Entry<UUID, Map<String, Integer>> e : ratings.entrySet()) {
            Integer value = e.getValue().get(kit.toLowerCase());
            if (value != null) {
                entries.add(Map.entry(e.getKey(), value));
            }
        }
        entries.sort((a, b) -> b.getValue() - a.getValue());
        return entries.subList(0, Math.min(limit, entries.size()));
    }

    public void setRating(UUID player, String kit, int rating) {
        ratings.computeIfAbsent(player, k -> new HashMap<>())
                .put(kit.toLowerCase(), Math.max(minRating, rating));
        save();
    }

    public int[] applyResult(UUID winner, UUID loser, String kit) {
        double rw = rating(winner, kit);
        double rl = rating(loser, kit);
        double expected = 1.0 / (1.0 + Math.pow(10, (rl - rw) / 400.0));
        int delta = (int) Math.round(kFactor * (1.0 - expected));
        if (delta < 1) {
            delta = 1;
        }
        int newWinner = Math.max(minRating, (int) Math.round(rw) + delta);
        int newLoser = Math.max(minRating, (int) Math.round(rl) - delta);
        setRating(winner, kit, newWinner);
        setRating(loser, kit, newLoser);
        return new int[]{newWinner - (int) rw, newWinner, (int) rl - newLoser, newLoser};
    }
}
