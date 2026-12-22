package club.pvp.arena;

import org.bukkit.Location;
import org.bukkit.World;

public final class ArenaInstance {

    private static final int CENTER_SPAWN_OFFSET = 7;

    private final ArenaTemplate template;
    private final int slot;
    private final int dx, dy, dz;

    public ArenaInstance(ArenaTemplate template, int slot, int dx, int dy, int dz) {
        this.template = template;
        this.slot = slot;
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
    }

    public ArenaTemplate template() { return template; }
    public int slot() { return slot; }
    public int dx() { return dx; }
    public int dy() { return dy; }
    public int dz() { return dz; }

    public Location spawnA() {
        if (useCenterSpawns()) {
            return centerSpawn(CENTER_SPAWN_OFFSET);
        }
        return dropSpawn(template.spawnA().clone().add(dx, dy, dz));
    }

    public Location spawnB() {
        if (useCenterSpawns()) {
            return centerSpawn(-CENTER_SPAWN_OFFSET);
        }
        return dropSpawn(template.spawnB().clone().add(dx, dy, dz));
    }

    private boolean useCenterSpawns() {
        return template.type() == ArenaType.NORMAL;
    }

    private Location centerSpawn(int offset) {
        int cx = (template.minX() + template.maxX()) / 2;
        int cz = (template.minZ() + template.maxZ()) / 2;
        boolean alongX = template.sizeX() >= template.sizeZ();
        int x = alongX ? cx + offset : cx;
        int z = alongX ? cz : cz + offset;
        int y = template.minY();
        if (template.schematic() != null) {
            int surface = template.schematic().surfaceY(x - template.minX(), z - template.minZ());
            if (surface < 0) {
                surface = template.schematic().floorLevel();
            }
            y += Math.max(0, surface);
        }
        return new Location(world(), x + dx, y + dy, z + dz);
    }

    private Location dropSpawn(Location location) {
        int drop = ArenaManager.floorDrop(template);
        if (drop > 0) {
            location.subtract(0, drop, 0);
        }
        return location;
    }

    public World world() {
        return template.world();
    }
}
