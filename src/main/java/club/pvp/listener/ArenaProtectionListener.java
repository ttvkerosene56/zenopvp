package club.pvp.listener;

import club.pvp.ZenoPvPPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

public final class ArenaProtectionListener implements Listener {

    private final ZenoPvPPlugin plugin;

    public ArenaProtectionListener(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
    }

    private boolean protectedBlock(Location loc) {
        return loc != null
                && loc.getWorld() != null
                && plugin.arenas().isProtected(loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (protectedBlock(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Location loc = event.getBlock().getLocation();
        if (loc.getWorld() != null && plugin.arenas().aboveCeiling(
                loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTntPlace(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getType() != Material.TNT
                || !inArena(event.getBlockPlaced().getLocation())) {
            return;
        }
        Location loc = event.getBlockPlaced().getLocation().add(0.5, 0, 0.5);
        event.getBlockPlaced().setType(Material.AIR);
        TNTPrimed tnt = loc.getWorld().spawn(loc, TNTPrimed.class);
        tnt.setFuseTicks(80);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCreeperSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.SPAWNER_EGG
                || !(event.getEntity() instanceof Creeper creeper)
                || !inArena(event.getLocation())) {
            return;
        }
        creeper.setIgnited(true);
    }

    private boolean inArena(Location loc) {
        return loc.getWorld() != null && plugin.arenas().inActiveArena(
                loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> protectedBlock(block.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> protectedBlock(block.getLocation()));
    }
}
