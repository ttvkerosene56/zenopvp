package club.pvp.util;

import club.pvp.ZenoPvPPlugin;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ServerTuning implements Listener {

    private final ZenoPvPPlugin plugin;

    public ServerTuning(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    public void apply() {
        removeDefaultDimensions();
        for (World world : Bukkit.getWorlds()) {
            apply(world);
        }
        enableAttributeSwapping();
    }

    public void removeDefaultDimensions() {
        if (Bukkit.getWorlds().isEmpty()) {
            return;
        }
        World main = Bukkit.getWorlds().get(0);
        for (String suffix : new String[]{"_nether", "_the_end"}) {
            String name = main.getName() + suffix;
            World world = Bukkit.getWorld(name);
            if (world == null) {
                continue;
            }
            for (Player p : world.getPlayers()) {
                p.teleport(main.getSpawnLocation());
                p.sendMessage("§cThis dimension is disabled on ZenoPvP.");
            }
            File folder = world.getWorldFolder();
            if (Bukkit.unloadWorld(world, false)) {
                deleteQuietly(folder);
                plugin.getLogger().info("Unloaded and removed default dimension '" + name + "'.");
            } else {
                plugin.getLogger().warning("Could not unload default dimension '" + name + "'.");
            }
        }
        disableDimensionGeneration();
    }

    private void disableDimensionGeneration() {
        File file = new File(Bukkit.getWorldContainer(), "server.properties");
        if (!file.exists()) {
            return;
        }
        try {
            Properties props = new Properties();
            try (FileInputStream in = new FileInputStream(file)) {
                props.load(in);
            }
            boolean changed = false;
            if (!"false".equals(props.getProperty("allow-nether"))) {
                props.setProperty("allow-nether", "false");
                changed = true;
            }
            if (!"false".equals(props.getProperty("allow-end"))) {
                props.setProperty("allow-end", "false");
                changed = true;
            }
            if (changed) {
                try (FileOutputStream out = new FileOutputStream(file)) {
                    props.store(out, "Modified by ZenoPvP");
                }
                plugin.getLogger().info(
                        "Set allow-nether/allow-end=false in server.properties (takes effect on next restart).");
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Could not update server.properties: " + e.getMessage());
        }
    }

    private void deleteQuietly(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteQuietly(child);
            }
        }
        file.delete();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        apply(event.getWorld());
    }

    private void apply(World world) {
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.LOG_ADMIN_COMMANDS, false);
        world.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_INSOMNIA, false);
        world.setGameRule(GameRule.DO_PATROL_SPAWNING, false);
        world.setGameRule(GameRule.DO_TRADER_SPAWNING, false);
        world.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        world.setGameRule(GameRule.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        world.setGameRule(GameRule.MOB_GRIEFING, false);
        world.setGameRule(GameRule.LOCATOR_BAR, false);
    }

    private void enableAttributeSwapping() {
        try {
            Class<?> config = Class.forName("io.papermc.paper.configuration.GlobalConfiguration");
            Object instance = config.getMethod("get").invoke(null);
            Object misc = instance.getClass().getField("misc").get(instance);
            misc.getClass().getField("updateEquipmentOnPlayerActions").set(misc, false);
            plugin.getLogger().info("Attribute swapping re-enabled for this session.");
        } catch (Throwable t) {
            plugin.getLogger().warning("Could not apply attribute-swap setting live ("
                    + t.getClass().getSimpleName() + "); paper-global.yml patch still applies on restart.");
        }
        patchGlobalConfig();
    }

    private void patchGlobalConfig() {
        File root = serverRoot();
        if (root == null) {
            plugin.getLogger().warning("Could not locate server root; skipping paper-global.yml patch.");
            return;
        }
        Path file = root.toPath().resolve("config").resolve("paper-global.yml");
        if (!Files.exists(file)) {
            return;
        }
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String patched = content.replace("update-equipment-on-player-actions: true",
                    "update-equipment-on-player-actions: false");
            if (!patched.equals(content)) {
                Files.writeString(file, patched, StandardCharsets.UTF_8);
                plugin.getLogger().info("Set update-equipment-on-player-actions: false in paper-global.yml.");
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Could not patch paper-global.yml: " + e.getMessage());
        }
    }

    private File serverRoot() {
        File pluginsDir = plugin.getDataFolder().getParentFile();
        if (pluginsDir != null && pluginsDir.getParentFile() != null
                && pluginsDir.getParentFile().exists()) {
            return pluginsDir.getParentFile();
        }
        return Bukkit.getWorldContainer();
    }
}
