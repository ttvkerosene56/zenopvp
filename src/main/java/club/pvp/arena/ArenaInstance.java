package club.pvp.arena;

import org.bukkit.Location;
import org.bukkit.World;

public final class ArenaInstance {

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
        return template.spawnA().clone().add(dx, dy, dz);
    }

    public Location spawnB() {
        return template.spawnB().clone().add(dx, dy, dz);
    }

    public World world() {
        return template.world();
    }
}
