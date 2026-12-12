package club.pvp.util;

import org.bukkit.plugin.java.JavaPlugin;

public final class Settings {

    private final JavaPlugin plugin;

    public Settings(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    private int get(String path, int def) {
        return plugin.getConfig().getInt(path, def);
    }

    public int duelExpirySeconds() {
        return Math.max(5, get("settings.duel-expiry-seconds", 60));
    }

    public int duelMaxFirstTo() {
        return Math.max(1, get("settings.duel-max-first-to", 100));
    }

    public int matchDurationSeconds() {
        return Math.max(30, get("settings.match-duration-seconds", 300));
    }

    public int eloDefaultRating() {
        return get("settings.elo-default-rating", 1000);
    }

    public int eloKFactor() {
        return Math.max(1, get("settings.elo-k-factor", 32));
    }

    public int eloMinRating() {
        return get("settings.elo-min-rating", 100);
    }

    public int matchHistoryLimit() {
        return Math.max(1, get("settings.match-history-limit", 10));
    }
}
