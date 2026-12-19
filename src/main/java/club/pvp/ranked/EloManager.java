package club.pvp.ranked;

import club.pvp.ZenoPvPPlugin;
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

    public static final int PLACEMENT_MATCHES = 5;

    private final ZenoPvPPlugin plugin;
    private final int defaultRating;
    private final int kFactor;
    private final int minRating;
    private final Map<UUID, Map<String, Integer>> ratings = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> placements = new HashMap<>();

    public EloManager(ZenoPvPPlugin plugin) {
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
        if (root != null) {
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
        ConfigurationSection placed = cfg.getConfigurationSection("placements");
        if (placed != null) {
            for (String key : placed.getKeys(false)) {
                UUID id;
                try {
                    id = UUID.fromString(key);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                ConfigurationSection s = placed.getConfigurationSection(key);
                if (s == null) {
                    continue;
                }
                Map<String, Integer> kits = new HashMap<>();
                for (String kit : s.getKeys(false)) {
                    kits.put(kit.toLowerCase(), s.getInt(kit, 0));
                }
                placements.put(id, kits);
            }
        }
        for (Map.Entry<UUID, Map<String, Integer>> e : ratings.entrySet()) {
            Map<String, Integer> done = placements.computeIfAbsent(e.getKey(), k -> new HashMap<>());
            for (String kit : e.getValue().keySet()) {
                done.putIfAbsent(kit, PLACEMENT_MATCHES);
            }
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, Map<String, Integer>> e : ratings.entrySet()) {
            for (Map.Entry<String, Integer> kit : e.getValue().entrySet()) {
                cfg.set("players." + e.getKey() + "." + kit.getKey(), kit.getValue());
            }
        }
        for (Map.Entry<UUID, Map<String, Integer>> e : placements.entrySet()) {
            for (Map.Entry<String, Integer> kit : e.getValue().entrySet()) {
                cfg.set("placements." + e.getKey() + "." + kit.getKey(), kit.getValue());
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

    public boolean isPlacement(UUID player, String kit) {
        return placementsDone(player, kit) < PLACEMENT_MATCHES;
    }

    public int placementsDone(UUID player, String kit) {
        Map<String, Integer> kits = placements.get(player);
        if (kits == null) {
            return 0;
        }
        return kits.getOrDefault(kit.toLowerCase(), 0);
    }

    private void incrementPlacement(UUID player, String kit) {
        placements.computeIfAbsent(player, k -> new HashMap<>())
                .merge(kit.toLowerCase(), 1, Integer::sum);
    }

    public int[] applyResult(UUID winner, UUID loser, String kit) {
        boolean placement = isPlacement(winner, kit) || isPlacement(loser, kit);
        double rw = rating(winner, kit);
        double rl = rating(loser, kit);
        double expected = 1.0 / (1.0 + Math.pow(10, (rl - rw) / 400.0));
        int delta = (int) Math.round((placement ? kFactor * 2 : kFactor) * (1.0 - expected));
        if (delta < 1) {
            delta = 1;
        }
        int newWinner = Math.max(minRating, (int) Math.round(rw) + delta);
        int newLoser = Math.max(minRating, (int) Math.round(rl) - delta);
        if (isPlacement(winner, kit)) {
            incrementPlacement(winner, kit);
        }
        if (isPlacement(loser, kit)) {
            incrementPlacement(loser, kit);
        }
        setRating(winner, kit, newWinner);
        setRating(loser, kit, newLoser);
        return new int[]{newWinner - (int) rw, newWinner, (int) rl - newLoser, newLoser};
    }
}
