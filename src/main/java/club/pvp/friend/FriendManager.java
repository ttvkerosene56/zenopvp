package club.pvp.friend;

import club.pvp.ZenoPvPPlugin;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class FriendManager {

    private final ZenoPvPPlugin plugin;
    private final YamlConfiguration cfg;
    private final File file;

    public FriendManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "friends.yml");
        this.cfg = YamlConfiguration.loadConfiguration(file);
    }

    public boolean add(UUID owner, UUID friend, String friendName) {
        if (owner.equals(friend) || isFriend(owner, friend)) {
            return false;
        }
        cfg.set("friends." + owner + "." + friend, friendName);
        save();
        return true;
    }

    public boolean remove(UUID owner, UUID friend) {
        String path = "friends." + owner + "." + friend;
        if (!cfg.contains(path)) {
            return false;
        }
        cfg.set(path, null);
        save();
        return true;
    }

    public boolean isFriend(UUID owner, UUID friend) {
        return cfg.contains("friends." + owner + "." + friend);
    }

    public Map<UUID, String> friends(UUID owner) {
        Map<UUID, String> result = new LinkedHashMap<>();
        ConfigurationSection section = cfg.getConfigurationSection("friends." + owner);
        if (section == null) {
            return result;
        }
        for (String key : section.getKeys(false)) {
            try {
                result.put(UUID.fromString(key), section.getString(key));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return result;
    }

    public void notifyQueue(Player queued, String label) {
        for (UUID friendId : friends(queued.getUniqueId()).keySet()) {
            Player friend = Bukkit.getPlayer(friendId);
            if (friend != null && friend.isOnline()) {
                Msg.send(friend, "§e" + queued.getName() + " §7is queueing for §e" + label);
            }
        }
    }

    private void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save friends.yml: " + e.getMessage());
        }
    }
}
