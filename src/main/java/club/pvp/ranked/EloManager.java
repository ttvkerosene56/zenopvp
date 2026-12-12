package club.pvp.ranked;

import club.pvp.PvpClubPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class EloManager {

    public static final int DEFAULT_RATING = 1000;
    public static final int K_FACTOR = 32;
    private static final int MIN_RATING = 100;

    private final PvpClubPlugin plugin;
    private final Map<UUID, Map<String, Integer>> ratings = new HashMap<>();

    public EloManager(PvpClubPlugin plugin) {
        this.plugin = plugin;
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
                kits.put(kit.toLowerCase(), s.getInt(kit, DEFAULT_RATING));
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
            return DEFAULT_RATING;
        }
        return kits.getOrDefault(kit.toLowerCase(), DEFAULT_RATING);
    }

    public void setRating(UUID player, String kit, int rating) {
        ratings.computeIfAbsent(player, k -> new HashMap<>())
                .put(kit.toLowerCase(), Math.max(MIN_RATING, rating));
        save();
    }

    public int[] applyResult(UUID winner, UUID loser, String kit) {
        double rw = rating(winner, kit);
        double rl = rating(loser, kit);
        double expected = 1.0 / (1.0 + Math.pow(10, (rl - rw) / 400.0));
        int delta = (int) Math.round(K_FACTOR * (1.0 - expected));
        if (delta < 1) {
            delta = 1;
        }
        int newWinner = Math.max(MIN_RATING, (int) Math.round(rw) + delta);
        int newLoser = Math.max(MIN_RATING, (int) Math.round(rl) - delta);
        setRating(winner, kit, newWinner);
        setRating(loser, kit, newLoser);
        return new int[]{newWinner - (int) rw, newWinner, (int) rl - newLoser, newLoser};
    }
}
