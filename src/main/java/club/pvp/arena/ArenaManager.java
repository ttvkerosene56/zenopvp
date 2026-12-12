package club.pvp.arena;

import club.pvp.ZenoPvPPlugin;
import club.pvp.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.Location;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class ArenaManager {

    public static final int MAX_AXIS = 256;
    public static final int MAX_HEIGHT = 128;
    private static final int SLOT_STRIDE = 300;
    private static final int WALL_MARGIN = 5;
    private static final int WALL_THICKNESS = 2;
    private static final int ROOF_THICKNESS = 3;
    public static final int TERRAIN_FLOOR_DROP = 20;
    private static final int NORMAL_WALL_MIN = 4;
    private static final int NORMAL_WALL_MAX = 5;
    private static final int NORMAL_BARRIER_HEIGHT = 20;
    private static final int TERRAIN_WALL_MIN = 14;
    private static final int TERRAIN_WALL_MAX = 16;
    private static final int TERRAIN_ROOF_HEIGHT = 50;
    private static final int NORMAL_GROUND_DEPTH = 15;
    private static final int TERRAIN_GROUND_DEPTH = 24;
    private static final int TERRAIN_SPAWN_OFFSET = 10;
    public static final int TERRAIN_MAP_SIZE = 80;
    private static final int TERRAIN_MAP_STONE = 74;
    private static final int TERRAIN_MAP_DIRT = 4;
    private static final int TERRAIN_MAP_WALL_HEIGHT = 10;
    private static final int TERRAIN_MAP_BARRIER_HEIGHT = 60;
    private static final int TERRAIN_MAP_GRASS_OFFSET = TERRAIN_MAP_STONE + TERRAIN_MAP_DIRT + 1;
    private static final String TERRAIN_MAP_NAME = "crystalarena";
    private static final int AUTO_BASE_X = 100000;
    private static final int AUTO_BASE_Z = 0;
    private static final int AUTO_SPACING = 1000;

    private static final Map<String, MapPlacement> BUILTIN_PLACEMENTS = Map.of(
            "pvparena", new MapPlacement(
                    new int[]{99999, -57, -5},
                    new int[]{99999, -57, 12},
                    new int[]{99999, -57, -22}));

    private final ZenoPvPPlugin plugin;
    private final Map<String, ArenaTemplate> templates = new HashMap<>();
    private final Map<UUID, Draft> drafts = new HashMap<>();
    private final Map<Integer, Boolean> slots = new HashMap<>();
    private final List<ArenaInstance> active = new ArrayList<>();
    private int nextSlot = 0;

    public static final class Draft {
        public Location pos1;
        public Location pos2;
        public Location spawnA;
        public Location spawnB;
    }

    private record MapPlacement(int[] center, int[] spawnA, int[] spawnB) {
    }

    public ArenaManager(ZenoPvPPlugin plugin) {
        this.plugin = plugin;
        load();
        ensureAutoTemplates();
    }

    public void ensureAutoTemplates() {
        if (Bukkit.getWorlds().isEmpty()) {
            return;
        }
        World world = Bukkit.getWorlds().get(0);
        ensureSchematicTemplates(world);
    }

    private void ensureSchematicTemplates(World world) {
        for (String resource : List.of("pvparena.schem")) {
            File target = new File(new File(plugin.getDataFolder(), "schematics"), resource);
            if (!target.exists()) {
                try {
                    plugin.saveResource("schematics/" + resource, false);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        File dir = new File(plugin.getDataFolder(), "schematics");
        File[] files = dir.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".schem"));
        if (files == null || files.length == 0) {
            return;
        }
        File cfgFile = new File(dir, "schematics.yml");
        if (!cfgFile.exists()) {
            YamlConfiguration defaults = new YamlConfiguration();
            defaults.set("pvparena", "normal");
            try {
                defaults.save(cfgFile);
            } catch (IOException e) {
                plugin.getLogger().severe("Could not write schematics.yml: " + e.getMessage());
            }
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(cfgFile);
        int index = 0;
        for (File file : files) {
            String name = file.getName().substring(0, file.getName().length() - 6);
            if (templates.containsKey(name.toLowerCase(Locale.ROOT))) {
                continue;
            }
            if (name.equalsIgnoreCase(TERRAIN_MAP_NAME)) {
                continue;
            }
            ArenaType type = ArenaType.parse(cfg.getString(name, "normal"));
            if (type == null) {
                type = ArenaType.NORMAL;
            }
            Schematic schem;
            try {
                schem = Schematic.load(file);
            } catch (Exception e) {
                plugin.getLogger().severe("Could not load schematic " + file.getName() + ": " + e.getMessage());
                continue;
            }
            MapPlacement placement = BUILTIN_PLACEMENTS.get(name.toLowerCase(Locale.ROOT));
            if (cfg.isConfigurationSection(name)) {
                ConfigurationSection s = cfg.getConfigurationSection(name);
                ArenaType parsed = ArenaType.parse(s.getString("type", "normal"));
                if (parsed != null) {
                    type = parsed;
                }
                placement = mergePlacement(placement,
                        parseTriple(s.getString("center")),
                        parseTriple(s.getString("spawnA")),
                        parseTriple(s.getString("spawnB")));
            }
            registerSchematic(world, name, type, index++, schem, placement);
        }
        MapPlacement terrainPlacement = null;
        if (cfg.isConfigurationSection(TERRAIN_MAP_NAME)) {
            ConfigurationSection s = cfg.getConfigurationSection(TERRAIN_MAP_NAME);
            terrainPlacement = mergePlacement(null, parseTriple(s.getString("center")),
                    parseTriple(s.getString("spawnA")), parseTriple(s.getString("spawnB")));
        }
        registerTerrainMap(world, index, terrainPlacement);
    }

    private static MapPlacement mergePlacement(MapPlacement base, int[] center, int[] a, int[] b) {
        if (base == null) {
            if (center == null && a == null && b == null) {
                return null;
            }
            return new MapPlacement(center, a, b);
        }
        return new MapPlacement(center != null ? center : base.center(),
                a != null ? a : base.spawnA(),
                b != null ? b : base.spawnB());
    }

    private static int[] parseTriple(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String[] parts = raw.trim().split("[\\s,]+");
        if (parts.length != 3) {
            return null;
        }
        try {
            return new int[]{Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1]), Integer.parseInt(parts[2])};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void registerSchematic(World world, String name, ArenaType type, int index,
                                   Schematic schem, MapPlacement placement) {
        int autoX = AUTO_BASE_X + index * AUTO_SPACING;
        int autoZ = AUTO_BASE_Z + index * AUTO_SPACING;
        int sizeX = schem.width();
        int sizeZ = schem.length();
        if (sizeX > MAX_AXIS || sizeZ > MAX_AXIS || schem.height() > MAX_HEIGHT) {
            plugin.getLogger().severe("Schematic " + name + " is too large ("
                    + sizeX + "x" + schem.height() + "x" + sizeZ + ").");
            return;
        }
        int natural = world.getHighestBlockYAt(autoX + 80, autoZ + 80);
        int centerProbe = world.getHighestBlockYAt(autoX, autoZ);
        if (centerProbe > natural) {
            clearLegacyAuto(world, autoX, autoZ, natural + 1, centerProbe + 10);
        }
        int floor = schem.floorLevel();
        int drop = type == ArenaType.TERRAIN ? TERRAIN_FLOOR_DROP : 0;
        int baseX = autoX;
        int baseZ = autoZ;
        int groundY = centerProbe;
        if (placement != null && placement.center() != null) {
            baseX = placement.center()[0];
            baseZ = placement.center()[2];
            groundY = placement.center()[1] - floor + drop;
        }
        if (type == ArenaType.TERRAIN) {
            int worldFloor = world.getMinHeight();
            if (groundY - drop < worldFloor) {
                groundY = worldFloor + drop;
            }
        }
        int minX = baseX - sizeX / 2;
        int maxX = minX + sizeX - 1;
        int minZ = baseZ - sizeZ / 2;
        int maxZ = minZ + sizeZ - 1;
        int cz = (minZ + maxZ) / 2;
        int cx = (minX + maxX) / 2;
        Location a;
        Location b;
        if (placement != null && placement.spawnA() != null && placement.spawnB() != null) {
            a = new Location(world, placement.spawnA()[0],
                    placement.spawnA()[1] + drop, placement.spawnA()[2]);
            b = new Location(world, placement.spawnB()[0],
                    placement.spawnB()[1] + drop, placement.spawnB()[2]);
        } else if (type == ArenaType.TERRAIN) {
            int[] spotA = terrainSpawnSpot(schem, cx + TERRAIN_SPAWN_OFFSET, cz - TERRAIN_SPAWN_OFFSET,
                    minX, minZ, sizeX, sizeZ);
            int[] spotB = terrainSpawnSpot(schem, cx - TERRAIN_SPAWN_OFFSET, cz + TERRAIN_SPAWN_OFFSET,
                    minX, minZ, sizeX, sizeZ);
            a = new Location(world, spotA[0] + 0.5, groundY + spotA[1] + 1, spotA[2] + 0.5);
            b = new Location(world, spotB[0] + 0.5, groundY + spotB[1] + 1, spotB[2] + 0.5);
        } else {
            int openCenter = -1;
            for (int r = 0; r < sizeX && openCenter < 0; r++) {
                if (cx - r > minX && spawnable(schem, cx - r - minX, cz - minZ, floor)) {
                    openCenter = cx - r;
                } else if (cx + r < maxX && spawnable(schem, cx + r - minX, cz - minZ, floor)) {
                    openCenter = cx + r;
                }
            }
            int ax;
            int bx;
            if (openCenter >= 0) {
                int left = openCenter;
                while (left - 1 > minX && spawnable(schem, left - 1 - minX, cz - minZ, floor)) {
                    left--;
                }
                int right = openCenter;
                while (right + 1 < maxX && spawnable(schem, right + 1 - minX, cz - minZ, floor)) {
                    right++;
                }
                ax = Math.min(left + 2, openCenter);
                bx = Math.max(right - 2, openCenter);
            } else {
                ax = minX + sizeX / 4;
                bx = maxX - sizeX / 4;
            }
            a = new Location(world, ax + 0.5, groundY + Math.max(0, schem.surfaceY(ax - minX, cz - minZ)) + 1,
                    cz + 0.5, -90f, 0f);
            b = new Location(world, bx + 0.5, groundY + Math.max(0, schem.surfaceY(bx - minX, cz - minZ)) + 1,
                    cz + 0.5, 90f, 0f);
        }
        templates.put(name.toLowerCase(Locale.ROOT), new ArenaTemplate(name, type, world.getName(),
                minX, groundY, minZ, maxX, groundY + schem.height() - 1, maxZ, a, b, schem));
        plugin.getLogger().info("Registered schematic arena '" + name + "' (" + type.display()
                + ", " + sizeX + "x" + schem.height() + "x" + sizeZ + ").");
    }

    private void registerTerrainMap(World world, int index, MapPlacement placement) {
        int autoX = AUTO_BASE_X + index * AUTO_SPACING;
        int autoZ = AUTO_BASE_Z + index * AUTO_SPACING;
        int worldFloor = world.getMinHeight();
        int grassY = worldFloor + TERRAIN_MAP_GRASS_OFFSET;
        int minX = autoX - TERRAIN_MAP_SIZE / 2;
        int minZ = autoZ - TERRAIN_MAP_SIZE / 2;
        if (placement != null && placement.center() != null) {
            grassY = Math.max(placement.center()[1], worldFloor + TERRAIN_MAP_GRASS_OFFSET);
            minX = placement.center()[0] - TERRAIN_MAP_SIZE / 2;
            minZ = placement.center()[2] - TERRAIN_MAP_SIZE / 2;
        }
        int maxX = minX + TERRAIN_MAP_SIZE - 1;
        int maxZ = minZ + TERRAIN_MAP_SIZE - 1;
        Location a;
        Location b;
        if (placement != null && placement.spawnA() != null && placement.spawnB() != null) {
            a = new Location(world, placement.spawnA()[0], placement.spawnA()[1], placement.spawnA()[2]);
            b = new Location(world, placement.spawnB()[0], placement.spawnB()[1], placement.spawnB()[2]);
        } else {
            double centerX = minX + (TERRAIN_MAP_SIZE - 1) / 2.0;
            double centerZ = minZ + (TERRAIN_MAP_SIZE - 1) / 2.0;
            a = new Location(world, centerX + TERRAIN_SPAWN_OFFSET - 0.5, grassY,
                    centerZ - TERRAIN_SPAWN_OFFSET - 0.5);
            b = new Location(world, centerX - TERRAIN_SPAWN_OFFSET - 0.5, grassY,
                    centerZ + TERRAIN_SPAWN_OFFSET - 0.5);
        }
        templates.put(TERRAIN_MAP_NAME, new ArenaTemplate(TERRAIN_MAP_NAME, ArenaType.TERRAIN,
                world.getName(), minX, grassY - TERRAIN_MAP_GRASS_OFFSET, minZ,
                maxX, terrainMapRoofBase(grassY) + ROOF_THICKNESS - 1, maxZ, a, b));
        plugin.getLogger().info("Registered generated terrain arena '" + TERRAIN_MAP_NAME + "' ("
                + TERRAIN_MAP_SIZE + "x" + TERRAIN_MAP_SIZE + ", grass at y=" + grassY + ").");
    }

    private boolean isGeneratedTerrain(ArenaTemplate t) {
        return t.schematic() == null && t.type() == ArenaType.TERRAIN
                && t.name().equalsIgnoreCase(TERRAIN_MAP_NAME);
    }

    private int terrainMapGrassY(ArenaTemplate t) {
        return t.minY() + TERRAIN_MAP_GRASS_OFFSET;
    }

    private int terrainMapWallTop(ArenaTemplate t) {
        return terrainMapGrassY(t) + TERRAIN_MAP_WALL_HEIGHT;
    }

    private int terrainMapRoofBase(ArenaTemplate t) {
        return terrainMapWallTop(t) + TERRAIN_MAP_BARRIER_HEIGHT;
    }

    private int terrainMapRoofBase(int grassY) {
        return grassY + TERRAIN_MAP_WALL_HEIGHT + TERRAIN_MAP_BARRIER_HEIGHT;
    }

    private void buildTerrainMap(World world, ArenaTemplate t, int dx, int dy, int dz) {
        int base = t.minY();
        int grassY = terrainMapGrassY(t);
        int wallTop = terrainMapWallTop(t);
        int roofBase = terrainMapRoofBase(t);
        int inner = 2;
        for (int x = t.minX(); x <= t.maxX(); x++) {
            for (int z = t.minZ(); z <= t.maxZ(); z++) {
                boolean edge = x == t.minX() || x == t.maxX() || z == t.minZ() || z == t.maxZ();
                boolean ring = x <= t.minX() + inner || x >= t.maxX() - inner
                        || z <= t.minZ() + inner || z >= t.maxZ() - inner;
                for (int y = base; y < grassY; y++) {
                    Material m;
                    if (y == base || edge) {
                        m = Material.BEDROCK;
                    } else {
                        m = grassY - y <= TERRAIN_MAP_DIRT ? Material.DIRT : Material.STONE;
                    }
                    world.getBlockAt(x + dx, y + dy, z + dz).setBlockData(m.createBlockData(), false);
                }
                world.getBlockAt(x + dx, grassY + dy, z + dz).setBlockData(
                        (edge ? Material.BEDROCK : Material.GRASS_BLOCK).createBlockData(), false);
                for (int y = grassY + 1; y <= roofBase - 1; y++) {
                    if (!ring) {
                        continue;
                    }
                    BlockData data = y <= wallTop
                            ? wallMaterial(t, x + dx, y - grassY, z + dz)
                            : Material.BARRIER.createBlockData();
                    world.getBlockAt(x + dx, y + dy, z + dz).setBlockData(data, false);
                }
            }
        }
        for (int x = t.minX() - 2; x <= t.maxX() + 2; x++) {
            for (int z = t.minZ() - 2; z <= t.maxZ() + 2; z++) {
                for (int y = 0; y < ROOF_THICKNESS; y++) {
                    world.getBlockAt(x + dx, roofBase + y + dy, z + dz)
                            .setBlockData(Material.BARRIER.createBlockData(), false);
                }
            }
        }
    }

    private boolean isProtectedTerrainMap(ArenaTemplate t, int x, int y, int z) {
        int roofBase = terrainMapRoofBase(t);
        if (y >= roofBase && y < roofBase + ROOF_THICKNESS) {
            return x >= t.minX() - 2 && x <= t.maxX() + 2 && z >= t.minZ() - 2 && z <= t.maxZ() + 2;
        }
        if (x < t.minX() || x > t.maxX() || z < t.minZ() || z > t.maxZ()) {
            return false;
        }
        if (y == t.minY()) {
            return true;
        }
        boolean ring = x <= t.minX() + 2 || x >= t.maxX() - 2
                || z <= t.minZ() + 2 || z >= t.maxZ() - 2;
        return ring && y > t.minY() && y < roofBase;
    }

    private int[] terrainSpawnSpot(Schematic schem, int wantX, int wantZ, int minX, int minZ,
                                   int sizeX, int sizeZ) {
        for (int r = 0; r <= 8; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int px = wantX + dx;
                    int pz = wantZ + dz;
                    if (px < minX || px > minX + sizeX - 1 || pz < minZ || pz > minZ + sizeZ - 1) {
                        continue;
                    }
                    int surface = schem.surfaceY(px - minX, pz - minZ);
                    if (surface < 0) {
                        continue;
                    }
                    Material top = schem.materialAt(px - minX, surface, pz - minZ);
                    if (top == Material.LAVA || top == Material.WATER) {
                        continue;
                    }
                    if (schem.materialAt(px - minX, surface + 1, pz - minZ) == Material.AIR
                            && schem.materialAt(px - minX, surface + 2, pz - minZ) == Material.AIR) {
                        return new int[]{px, surface, pz};
                    }
                }
            }
        }
        int fallback = Math.max(0, schem.surfaceY(wantX - minX, wantZ - minZ));
        return new int[]{wantX, fallback, wantZ};
    }

    private boolean spawnable(Schematic schem, int x, int z, int floor) {
        if (schem.surfaceY(x, z) != floor) {
            return false;
        }
        return schem.materialAt(x, floor + 1, z) == Material.AIR
                && schem.materialAt(x, floor + 2, z) == Material.AIR;
    }

    private void clearLegacyAuto(World world, int baseX, int baseZ, int fromY, int toY) {
        for (int x = baseX - 70; x <= baseX + 70; x++) {
            for (int z = baseZ - 70; z <= baseZ + 70; z++) {
                for (int y = fromY; y <= toY; y++) {
                    world.getBlockAt(x, y, z).setBlockData(Material.AIR.createBlockData(), false);
                }
            }
        }
    }

    public Map<String, ArenaTemplate> templates() {
        return templates;
    }

    public boolean hasTemplate(ArenaType type) {
        for (ArenaTemplate t : templates.values()) {
            if (t.type() == type) {
                return true;
            }
        }
        return false;
    }

    public Draft draft(UUID player) {
        return drafts.computeIfAbsent(player, k -> new Draft());
    }

    public void autoDraft(Draft d, Location center, ArenaType type) {
        boolean terrain = type == ArenaType.TERRAIN;
        int half = terrain ? 25 : 8;
        int height = terrain ? TERRAIN_ROOF_HEIGHT : 14;
        int spawnOffset = terrain ? 23 : 5;
        int groundY = center.getBlockY() - 1;
        int x = center.getBlockX();
        int z = center.getBlockZ();
        if (d.pos1 == null) {
            d.pos1 = new Location(center.getWorld(), x - half, groundY, z - half);
        }
        if (d.pos2 == null) {
            d.pos2 = new Location(center.getWorld(), x + half, groundY + height, z + half);
        }
        if (d.spawnA == null) {
            d.spawnA = new Location(center.getWorld(), x - spawnOffset + 0.5, groundY + 1, z - spawnOffset + 0.5);
        }
        if (d.spawnB == null) {
            d.spawnB = new Location(center.getWorld(), x + spawnOffset + 0.5, groundY + 1, z + spawnOffset + 0.5);
        }
    }

    public boolean createTemplate(UUID playerId, String name, ArenaType type) {
        Draft d = drafts.get(playerId);
        if (d == null || d.pos1 == null || d.pos2 == null || d.spawnA == null || d.spawnB == null) {
            return false;
        }
        if (!d.pos1.getWorld().equals(d.pos2.getWorld())
                || !d.pos1.getWorld().equals(d.spawnA.getWorld())
                || !d.pos1.getWorld().equals(d.spawnB.getWorld())) {
            return false;
        }
        int sizeX = Math.abs(d.pos1.getBlockX() - d.pos2.getBlockX()) + 1;
        int sizeY = Math.abs(d.pos1.getBlockY() - d.pos2.getBlockY()) + 1;
        int sizeZ = Math.abs(d.pos1.getBlockZ() - d.pos2.getBlockZ()) + 1;
        if (sizeX > MAX_AXIS || sizeZ > MAX_AXIS || sizeY > MAX_HEIGHT) {
            return false;
        }
        templates.put(name.toLowerCase(), new ArenaTemplate(name, type,
                d.pos1.getWorld().getName(),
                d.pos1.getBlockX(), d.pos1.getBlockY(), d.pos1.getBlockZ(),
                d.pos2.getBlockX(), d.pos2.getBlockY(), d.pos2.getBlockZ(),
                d.spawnA.clone(), d.spawnB.clone()));
        drafts.remove(playerId);
        save();
        return true;
    }

    public ArenaInstance instantiate(ArenaType type) {
        List<ArenaTemplate> candidates = new ArrayList<>();
        for (ArenaTemplate t : templates.values()) {
            if (t.type() == type && t.world() != null) {
                candidates.add(t);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        ArenaTemplate template = candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
        int slot = allocateSlot();
        int dx = slot * SLOT_STRIDE;
        World world = template.world();
        buildShell(world, template, dx, 0, 0);
        ArenaInstance instance = new ArenaInstance(template, slot, dx, 0, 0);
        active.add(instance);
        plugin.getLogger().info("Instantiated arena '" + template.name() + "' in slot " + slot
                + " (world " + world.getName() + ")");
        return instance;
    }

    private void buildShell(World world, ArenaTemplate t, int dx, int dy, int dz) {
        if (isGeneratedTerrain(t)) {
            buildTerrainMap(world, t, dx, dy, dz);
            return;
        }
        if (t.schematic() != null) {
            Schematic schem = t.schematic();
            int drop = floorDrop(t);
            int baseY = t.minY() + dy - drop;
            int worldMinY = world.getMinHeight();
            for (int x = t.minX(); x <= t.maxX(); x++) {
                for (int z = t.minZ(); z <= t.maxZ(); z++) {
                    for (int y = 0; y < schem.height(); y++) {
                        if (baseY + y < worldMinY) {
                            continue;
                        }
                        Material m = schem.materialAt(x - t.minX(), y, z - t.minZ());
                        world.getBlockAt(x + dx, baseY + y, z + dz)
                                .setBlockData(m.createBlockData(), false);
                    }
                    for (int y = 1; y <= drop; y++) {
                        if (baseY - y < worldMinY) {
                            break;
                        }
                        Material m = underMaterial(schem, x - t.minX(), z - t.minZ());
                        if (m != null) {
                            world.getBlockAt(x + dx, baseY - y, z + dz)
                                    .setBlockData(m.createBlockData(), false);
                        }
                    }
                }
            }
            int bedrock = Math.max(baseY - drop - 1, worldMinY);
            int rBase = roofBase(t) + dy;
            int pad = ROOF_THICKNESS - 1;
            for (int x = t.minX() - pad; x <= t.maxX() + pad; x++) {
                for (int z = t.minZ() - pad; z <= t.maxZ() + pad; z++) {
                    world.getBlockAt(x + dx, bedrock, z + dz)
                            .setBlockData(Material.BEDROCK.createBlockData(), false);
                    for (int y = rBase; y < rBase + ROOF_THICKNESS; y++) {
                        world.getBlockAt(x + dx, y, z + dz)
                                .setBlockData(Material.BARRIER.createBlockData(), false);
                    }
                    boolean inFootprint = x >= t.minX() && x <= t.maxX()
                            && z >= t.minZ() && z <= t.maxZ();
                    boolean outerRing = x == t.minX() || x == t.maxX()
                            || z == t.minZ() || z == t.maxZ();
                    if (!inFootprint || outerRing) {
                        for (int y = bedrock + 1; y < rBase; y++) {
                            if (!inFootprint) {
                                world.getBlockAt(x + dx, y, z + dz)
                                        .setBlockData(Material.BARRIER.createBlockData(), false);
                                continue;
                            }
                            int sy = y - baseY;
                            Material cur = sy >= 0 && sy < schem.height()
                                    ? schem.materialAt(x - t.minX(), sy, z - t.minZ()) : Material.AIR;
                            if (cur == Material.AIR) {
                                world.getBlockAt(x + dx, y, z + dz)
                                        .setBlockData(Material.BARRIER.createBlockData(), false);
                            }
                        }
                    }
                }
            }
            return;
        }
        boolean terrain = t.type() == ArenaType.TERRAIN;
        int groundDepth = terrain ? TERRAIN_GROUND_DEPTH : NORMAL_GROUND_DEPTH;
        int variety = ThreadLocalRandom.current().nextInt(2);
        int x1 = t.minX() - WALL_MARGIN;
        int x2 = t.maxX() + WALL_MARGIN;
        int z1 = t.minZ() - WALL_MARGIN;
        int z2 = t.maxZ() + WALL_MARGIN;
        int roofBase = roofBase(t);
        int worldMinY = world.getMinHeight();
        int bedrockY = Math.max(t.minY() + dy - 1 - groundDepth, worldMinY);
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                world.getBlockAt(x + dx, bedrockY, z + dz)
                        .setBlockData(Material.BEDROCK.createBlockData(), false);
                for (int y = Math.max(t.minY() - groundDepth, worldMinY); y < t.minY(); y++) {
                    world.getBlockAt(x + dx, y + dy, z + dz)
                            .setBlockData(groundMaterial(t, variety, x + dx, y, z + dz), false);
                }
                boolean outer = x == x1 || x == x2 || z == z1 || z == z2;
                boolean inner = x == x1 + WALL_THICKNESS - 1 || x == x2 - WALL_THICKNESS + 1
                        || z == z1 + WALL_THICKNESS - 1 || z == z2 - WALL_THICKNESS + 1;
                if (outer || inner) {
                    int h = wallHeight(t, x + dx, z + dz, roofBase - t.minY());
                    for (int y = bedrockY + 1; y < t.minY() + h; y++) {
                        world.getBlockAt(x + dx, y + dy, z + dz)
                                .setBlockData(wallMaterial(t, x + dx, y - t.minY(), z + dz), false);
                    }
                    for (int y = t.minY() + h; y <= roofBase + dy + ROOF_THICKNESS; y++) {
                        world.getBlockAt(x + dx, y + dy, z + dz)
                                .setBlockData(Material.BARRIER.createBlockData(), false);
                    }
                } else {
                    for (int y = t.minY(); y <= t.maxY(); y++) {
                        world.getBlockAt(x + dx, y + dy, z + dz).setBlockData(
                                y == t.minY()
                                        ? groundMaterial(t, variety, x + dx, y, z + dz)
                                        : Material.AIR.createBlockData(),
                                false);
                    }
                    if (terrain && (x < t.minX() || x > t.maxX() || z < t.minZ() || z > t.maxZ())
                            && rimCell(t, x + dx, z + dz)) {
                        Material rim = hash(x + dx, 1, z + dz) % 3 == 0
                                ? Material.COARSE_DIRT : Material.DIRT;
                        world.getBlockAt(x + dx, t.minY() + dy, z + dz)
                                .setBlockData(rim.createBlockData(), false);
                    }
                    for (int y = 0; y < ROOF_THICKNESS; y++) {
                        world.getBlockAt(x + dx, roofBase + dy + y, z + dz)
                                .setBlockData(Material.BARRIER.createBlockData(), false);
                    }
                }
            }
        }
    }

    private boolean rimCell(ArenaTemplate t, int x, int z) {
        double cx = (t.minX() + t.maxX()) / 2.0;
        double cz = (t.minZ() + t.maxZ()) / 2.0;
        double rx = t.sizeX() / 2.0 + WALL_MARGIN - WALL_THICKNESS;
        double rz = t.sizeZ() / 2.0 + WALL_MARGIN - WALL_THICKNESS;
        double nx = (x - cx) / rx;
        double nz = (z - cz) / rz;
        double angle = Math.atan2(nz, nx);
        double d = Math.sqrt(nx * nx + nz * nz) + Math.sin(angle * 3) * 0.12
                + (hash(x, 0, z) % 40) / 400.0;
        return d > 0.78;
    }

    private BlockData groundMaterial(ArenaTemplate t, int variety, int x, int y, int z) {
        int depth = t.minY() - y;
        if (t.type() == ArenaType.TERRAIN) {
            if (depth == 0) {
                return Material.GRASS_BLOCK.createBlockData();
            }
            if (depth <= 3) {
                return Material.DIRT.createBlockData();
            }
            return Material.STONE.createBlockData();
        }
        if (variety == 0) {
            if (depth < 3) {
                return hash(x, y, z) % 10 < 4 ? Material.SAND.createBlockData()
                        : Material.SANDSTONE.createBlockData();
            }
            return Material.STONE.createBlockData();
        }
        if (depth == 0) {
            return Material.GRASS_BLOCK.createBlockData();
        }
        if (depth <= 2) {
            return Material.DIRT.createBlockData();
        }
        return Material.STONE.createBlockData();
    }

    private int roofBase(ArenaTemplate t) {
        if (isGeneratedTerrain(t)) {
            return terrainMapRoofBase(t);
        }
        if (t.schematic() != null) {
            if (t.type() == ArenaType.TERRAIN) {
                return t.maxY() + 2;
            }
            int top = t.schematic().contentTop();
            return t.minY() + Math.max(top, 0) + 2;
        }
        if (t.type() == ArenaType.TERRAIN) {
            return t.minY() + TERRAIN_ROOF_HEIGHT;
        }
        return t.minY() + NORMAL_BARRIER_HEIGHT;
    }

    private int shellTop(ArenaTemplate t) {
        if (isGeneratedTerrain(t)) {
            return terrainMapRoofBase(t) + ROOF_THICKNESS;
        }
        if (t.schematic() != null) {
            return roofBase(t) + ROOF_THICKNESS;
        }
        int wallMax = t.type() == ArenaType.TERRAIN ? TERRAIN_WALL_MAX : NORMAL_WALL_MAX;
        return Math.max(t.minY() + wallMax, roofBase(t) + ROOF_THICKNESS + 2);
    }

    private int bedrockY(ArenaTemplate t) {
        if (isGeneratedTerrain(t)) {
            return t.minY();
        }
        if (t.schematic() != null) {
            return t.minY() - 1 - 2 * floorDrop(t);
        }
        return t.minY() - 1 - (t.type() == ArenaType.TERRAIN
                ? TERRAIN_GROUND_DEPTH : NORMAL_GROUND_DEPTH);
    }

    public static int floorDrop(ArenaTemplate t) {
        return t.schematic() != null && t.type() == ArenaType.TERRAIN ? TERRAIN_FLOOR_DROP : 0;
    }

    private Material underMaterial(Schematic schem, int x, int z) {
        for (int y = schem.height() / 2; y >= 0; y--) {
            Material m = schem.materialAt(x, y, z);
            if (m != Material.AIR && m != Material.LAVA && m != Material.WATER) {
                return m;
            }
        }
        return null;
    }

    private int wallHeight(ArenaTemplate t, int x, int z, int roofOffset) {
        boolean terrain = t.type() == ArenaType.TERRAIN;
        int minH = terrain ? TERRAIN_WALL_MIN : NORMAL_WALL_MIN;
        int maxH = terrain ? TERRAIN_WALL_MAX : NORMAL_WALL_MAX;
        return minH + hash(x, z, 0) % (maxH - minH + 1);
    }

    private BlockData wallMaterial(ArenaTemplate t, int x, int y, int z) {
        if (t.type() != ArenaType.TERRAIN) {
            boolean pillar = ((x % 4) + 4) % 4 == 0 || ((z % 4) + 4) % 4 == 0;
            if (pillar) {
                return Material.STONE_BRICKS.createBlockData();
            }
            if (y <= 0) {
                return Material.STONE_BRICKS.createBlockData();
            }
            if (y >= 3) {
                return Material.STONE.createBlockData();
            }
            return Material.RED_WOOL.createBlockData();
        }
        int roll = hash(x, y, z) % 100;
        if (y < 8) {
            return (roll < 70 ? Material.DEEPSLATE
                    : roll < 90 ? Material.TUFF : Material.STONE).createBlockData();
        }
        if (roll < 15) {
            return Material.TUFF.createBlockData();
        }
        if (roll < 25) {
            return Material.DEEPSLATE.createBlockData();
        }
        return Material.STONE.createBlockData();
    }

    private int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        return (h ^ (h >>> 16)) & 0x7FFFFFFF;
    }

    public boolean inActiveArena(World world, int x, int y, int z) {
        for (ArenaInstance instance : active) {
            ArenaTemplate t = instance.template();
            if (!world.equals(t.world())) {
                continue;
            }
            int bx = x - instance.dx();
            int bz = z - instance.dz();
            if (bx >= t.minX() - WALL_MARGIN && bx <= t.maxX() + WALL_MARGIN
                    && bz >= t.minZ() - WALL_MARGIN && bz <= t.maxZ() + WALL_MARGIN
                    && y >= bedrockY(t) && y <= shellTop(t)) {
                return true;
            }
        }
        return false;
    }

    public boolean isProtected(World world, int x, int y, int z) {
        for (ArenaInstance instance : active) {
            ArenaTemplate t = instance.template();
            if (!world.equals(t.world())) {
                continue;
            }
            int bx = x - instance.dx();
            int by = y - instance.dy();
            int bz = z - instance.dz();
            if (isGeneratedTerrain(t)) {
                if (isProtectedTerrainMap(t, bx, by, bz)) {
                    return true;
                }
                continue;
            }
            if (t.schematic() != null) {
                continue;
            }
            if (bx < t.minX() - WALL_MARGIN || bx > t.maxX() + WALL_MARGIN
                    || bz < t.minZ() - WALL_MARGIN || bz > t.maxZ() + WALL_MARGIN) {
                continue;
            }
            if (bx < t.minX() - WALL_MARGIN || bx > t.maxX() + WALL_MARGIN
                    || bz < t.minZ() - WALL_MARGIN || bz > t.maxZ() + WALL_MARGIN) {
                continue;
            }
            if (by == bedrockY(t)) {
                return true;
            }
            if (by <= bedrockY(t) || by > shellTop(t)) {
                continue;
            }
            int o1x = t.minX() - WALL_MARGIN;
            int o2x = t.maxX() + WALL_MARGIN;
            int o1z = t.minZ() - WALL_MARGIN;
            int o2z = t.maxZ() + WALL_MARGIN;
            boolean ring = bx <= o1x + WALL_THICKNESS - 1 || bx >= o2x - WALL_THICKNESS + 1
                    || bz <= o1z + WALL_THICKNESS - 1 || bz >= o2z - WALL_THICKNESS + 1;
            if (ring) {
                return true;
            }
            if (by >= roofBase(t) && by < roofBase(t) + ROOF_THICKNESS) {
                return true;
            }
        }
        return false;
    }

    public boolean aboveCeiling(World world, int x, int y, int z) {
        for (ArenaInstance instance : active) {
            ArenaTemplate t = instance.template();
            if (!world.equals(t.world())) {
                continue;
            }
            int bx = x - instance.dx();
            int by = y - instance.dy();
            int bz = z - instance.dz();
            if (bx < t.minX() - WALL_MARGIN || bx > t.maxX() + WALL_MARGIN
                    || bz < t.minZ() - WALL_MARGIN || bz > t.maxZ() + WALL_MARGIN) {
                continue;
            }
            return by > shellTop(t);
        }
        return false;
    }

    public void release(ArenaInstance instance) {
        ArenaTemplate t = instance.template();
        World world = t.world();
        if (world == null) {
            return;
        }
        int x1 = t.minX() - WALL_MARGIN;
        int x2 = t.maxX() + WALL_MARGIN;
        int z1 = t.minZ() - WALL_MARGIN;
        int z2 = t.maxZ() + WALL_MARGIN;
        int top = shellTop(t);
        int y0 = Math.max(bedrockY(t), world.getMinHeight());
        for (int x = x1; x <= x2; x++) {
            for (int y = y0; y <= top; y++) {
                for (int z = z1; z <= z2; z++) {
                    world.getBlockAt(x + instance.dx(), y + instance.dy(), z + instance.dz())
                            .setBlockData(Material.AIR.createBlockData(), false);
                }
            }
        }
        active.remove(instance);
        slots.put(instance.slot(), false);
    }

    public int activeInstances() {
        int n = 0;
        for (boolean used : slots.values()) {
            if (used) {
                n++;
            }
        }
        return n;
    }

    private int allocateSlot() {
        for (Map.Entry<Integer, Boolean> e : slots.entrySet()) {
            if (!e.getValue()) {
                e.setValue(true);
                return e.getKey();
            }
        }
        int slot = nextSlot++;
        slots.put(slot, true);
        return slot;
    }

    private void copy(World world, int x1, int y1, int z1, int x2, int y2, int z2, int dx, int dy, int dz) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    BlockData data = world.getBlockAt(x, y, z).getBlockData();
                    world.getBlockAt(x + dx, y + dy, z + dz).setBlockData(data, false);
                }
            }
        }
    }

    private void load() {
        File file = new File(plugin.getDataFolder(), "arenas.yml");
        if (!file.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = cfg.getConfigurationSection("templates");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            if (key.startsWith("auto_")) {
                continue;
            }
            ConfigurationSection s = root.getConfigurationSection(key);
            String world = s.getString("world");
            ArenaType type = ArenaType.parse(s.getString("type", "NORMAL"));
            Location spawnA = Msg.readLocation(s, "spawnA");
            Location spawnB = Msg.readLocation(s, "spawnB");
            if (world == null || type == null || spawnA == null || spawnB == null) {
                continue;
            }
            templates.put(key, new ArenaTemplate(s.getString("name", key), type, world,
                    s.getInt("x1"), s.getInt("y1"), s.getInt("z1"),
                    s.getInt("x2"), s.getInt("y2"), s.getInt("z2"),
                    spawnA, spawnB));
        }
    }

    public void save() {
        File file = new File(plugin.getDataFolder(), "arenas.yml");
        YamlConfiguration cfg = new YamlConfiguration();
        for (ArenaTemplate t : templates.values()) {
            String key = t.name().toLowerCase();
            if (key.startsWith("auto_") || t.schematic() != null) {
                continue;
            }
            cfg.set("templates." + key + ".name", t.name());
            cfg.set("templates." + key + ".type", t.type().name());
            cfg.set("templates." + key + ".world", t.worldName());
            cfg.set("templates." + key + ".x1", t.minX());
            cfg.set("templates." + key + ".y1", t.minY());
            cfg.set("templates." + key + ".z1", t.minZ());
            cfg.set("templates." + key + ".x2", t.maxX());
            cfg.set("templates." + key + ".y2", t.maxY());
            cfg.set("templates." + key + ".z2", t.maxZ());
            Msg.writeLocation(cfg, "templates." + key + ".spawnA", t.spawnA());
            Msg.writeLocation(cfg, "templates." + key + ".spawnB", t.spawnB());
        }
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save arenas.yml: " + e.getMessage());
        }
    }
}
