package club.pvp.util;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;

public final class Msg {

    public static final String PREFIX = "§8[§6§lPvP§8] §7";

    private Msg() {
    }

    public static void send(CommandSender to, String message) {
        to.sendMessage(PREFIX + message);
    }

    public static void actionBar(Player to, String message) {
        to.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(message));
    }

    public static void writeLocation(YamlConfiguration cfg, String path, Location loc) {
        cfg.set(path + ".world", loc.getWorld().getName());
        cfg.set(path + ".x", loc.getX());
        cfg.set(path + ".y", loc.getY());
        cfg.set(path + ".z", loc.getZ());
        cfg.set(path + ".yaw", loc.getYaw());
        cfg.set(path + ".pitch", loc.getPitch());
    }

    public static Location readLocation(org.bukkit.configuration.ConfigurationSection cfg, String path) {
        String world = cfg.getString(path + ".world");
        if (world == null || Bukkit.getWorld(world) == null) {
            return null;
        }
        return new Location(Bukkit.getWorld(world),
                cfg.getDouble(path + ".x"),
                cfg.getDouble(path + ".y"),
                cfg.getDouble(path + ".z"),
                (float) cfg.getDouble(path + ".yaw"),
                (float) cfg.getDouble(path + ".pitch"));
    }
}
