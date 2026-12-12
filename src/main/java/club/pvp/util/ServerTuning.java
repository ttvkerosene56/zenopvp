package club.pvp.util;

import club.pvp.ZenoPvPPlugin;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ServerTuning implements Listener {

    private final ZenoPvPPlugin plugin;

    public ServerTuning(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    public void apply() {
        for (World world : Bukkit.getWorlds()) {
            apply(world);
        }
        enableAttributeSwapping();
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
        Path file = plugin.getDataFolder().getParentFile().getParentFile().toPath()
                .resolve("config").resolve("paper-global.yml");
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
}
