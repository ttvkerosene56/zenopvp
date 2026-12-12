package club.pvp.arena;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

public final class ArenaTemplate {

    private final String name;
    private final ArenaType type;
    private final String worldName;
    private final int x1, y1, z1, x2, y2, z2;
    private final Location spawnA;
    private final Location spawnB;
    private final Schematic schematic;

    public ArenaTemplate(String name, ArenaType type, String worldName,
                         int x1, int y1, int z1, int x2, int y2, int z2,
                         Location spawnA, Location spawnB) {
        this(name, type, worldName, x1, y1, z1, x2, y2, z2, spawnA, spawnB, null);
    }

    public ArenaTemplate(String name, ArenaType type, String worldName,
                         int x1, int y1, int z1, int x2, int y2, int z2,
                         Location spawnA, Location spawnB, Schematic schematic) {
        this.name = name;
        this.type = type;
        this.worldName = worldName;
        this.x1 = Math.min(x1, x2);
        this.y1 = Math.min(y1, y2);
        this.z1 = Math.min(z1, z2);
        this.x2 = Math.max(x1, x2);
        this.y2 = Math.max(y1, y2);
        this.z2 = Math.max(z1, z2);
        this.spawnA = spawnA;
        this.spawnB = spawnB;
        this.schematic = schematic;
    }

    public String name() { return name; }
    public ArenaType type() { return type; }
    public String worldName() { return worldName; }

    public World world() {
        return Bukkit.getWorld(worldName);
    }

    public int minX() { return x1; }
    public int minY() { return y1; }
    public int minZ() { return z1; }
    public int maxX() { return x2; }
    public int maxY() { return y2; }
    public int maxZ() { return z2; }

    public Location spawnA() { return spawnA.clone(); }
    public Location spawnB() { return spawnB.clone(); }

    public Schematic schematic() { return schematic; }

    public int sizeX() { return x2 - x1 + 1; }
    public int sizeY() { return y2 - y1 + 1; }
    public int sizeZ() { return z2 - z1 + 1; }
}
