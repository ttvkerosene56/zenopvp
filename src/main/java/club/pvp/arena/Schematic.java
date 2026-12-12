package club.pvp.arena;

import org.bukkit.Material;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

public final class Schematic {

    private final int width;
    private final int height;
    private final int length;
    private final Material[] palette;
    private final int[] blocks;

    private Schematic(int width, int height, int length, Material[] palette, int[] blocks) {
        this.width = width;
        this.height = height;
        this.length = length;
        this.palette = palette;
        this.blocks = blocks;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int length() {
        return length;
    }

    public Material materialAt(int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= width || y >= height || z >= length) {
            return Material.AIR;
        }
        int id = blocks[y * width * length + z * width + x];
        Material m = id >= 0 && id < palette.length ? palette[id] : null;
        return m == null ? Material.AIR : m;
    }

    public int surfaceY(int x, int z) {
        for (int y = height - 1; y >= 0; y--) {
            Material m = materialAt(x, y, z);
            if (m != Material.AIR && m != Material.BARRIER) {
                return y;
            }
        }
        return -1;
    }

    public int contentTop() {
        for (int y = height - 1; y >= 0; y--) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < length; z++) {
                    if (materialAt(x, y, z) != Material.AIR) {
                        return y;
                    }
                }
            }
        }
        return -1;
    }

    public int floorLevel() {
        Map<Integer, Integer> counts = new HashMap<>();
        for (int x = 1; x < width - 1; x += 3) {
            for (int z = 1; z < length - 1; z += 3) {
                counts.merge(surfaceY(x, z), 1, Integer::sum);
            }
        }
        int best = -1;
        int bestCount = -1;
        for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
            if (e.getValue() > bestCount) {
                bestCount = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    @SuppressWarnings("unchecked")
    public static Schematic load(File file) throws IOException {
        byte[] raw = Files.readAllBytes(file.toPath());
        byte[] data = decompress(raw);
        Object root = new NbtReader(data).readTag();
        if (!(root instanceof Map)) {
            throw new IOException("Not an NBT compound");
        }
        Map<String, Object> top = (Map<String, Object>) root;
        if (top.get("Schematic") instanceof Map) {
            top = (Map<String, Object>) top.get("Schematic");
        }
        int w = (int) top.get("Width");
        int h = (int) top.get("Height");
        int l = (int) top.get("Length");
        byte[] blockData;
        Map<String, Object> paletteNames;
        if (top.get("Blocks") instanceof Map) {
            Map<String, Object> b = (Map<String, Object>) top.get("Blocks");
            blockData = (byte[]) b.get("Data");
            paletteNames = (Map<String, Object>) b.get("Palette");
        } else {
            blockData = (byte[]) top.get("BlockData");
            paletteNames = (Map<String, Object>) top.get("Palette");
        }
        if (blockData == null || paletteNames == null) {
            throw new IOException("Missing palette or block data");
        }
        int maxId = 0;
        Material[] palette = new Material[paletteNames.size() + 1];
        for (Map.Entry<String, Object> e : paletteNames.entrySet()) {
            int id = (int) e.getValue();
            if (id >= palette.length) {
                Material[] grown = new Material[id + 1];
                System.arraycopy(palette, 0, grown, 0, palette.length);
                palette = grown;
            }
            Material parsed = parseMaterial(e.getKey());
            palette[id] = parsed == Material.BARRIER ? Material.AIR : parsed;
            maxId = Math.max(maxId, id);
        }
        Material[] trimmed = new Material[maxId + 1];
        System.arraycopy(palette, 0, trimmed, 0, trimmed.length);
        int[] blocks = new int[w * h * l];
        int index = 0;
        int i = 0;
        while (i < blockData.length && index < blocks.length) {
            int value = 0;
            int shift = 0;
            while (true) {
                byte b = blockData[i++];
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    break;
                }
                shift += 7;
            }
            blocks[index++] = value;
        }
        return new Schematic(w, h, l, trimmed, blocks);
    }

    private static Material parseMaterial(String key) {
        String name = key;
        int bracket = name.indexOf('[');
        if (bracket >= 0) {
            name = name.substring(0, bracket);
        }
        if (name.startsWith("minecraft:")) {
            name = name.substring(10);
        }
        return Material.matchMaterial(name);
    }

    private static byte[] decompress(byte[] raw) throws IOException {
        try {
            ByteArrayInputStream in = new ByteArrayInputStream(raw);
            GZIPInputStream gzip = new GZIPInputStream(in);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = gzip.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            gzip.close();
            return out.toByteArray();
        } catch (IOException e) {
            return raw;
        }
    }

    @SuppressWarnings("unchecked")
    private static final class NbtReader {

        private final byte[] data;
        private int pos;

        NbtReader(byte[] data) {
            this.data = data;
        }

        Object readTag() {
            int type = u1();
            name();
            return payload(type);
        }

        private int u1() {
            return data[pos++] & 0xFF;
        }

        private String name() {
            int len = ((data[pos] & 0xFF) << 8) | (data[pos + 1] & 0xFF);
            pos += 2;
            String s = new String(data, pos, len, java.nio.charset.StandardCharsets.UTF_8);
            pos += len;
            return s;
        }

        private Object payload(int type) {
            switch (type) {
                case 1:
                    return (int) data[pos++];
                case 2:
                    int s16 = ((data[pos] & 0xFF) << 8) | (data[pos + 1] & 0xFF);
                    pos += 2;
                    return s16;
                case 3:
                    int i32 = ((data[pos] & 0xFF) << 24) | ((data[pos + 1] & 0xFF) << 16)
                            | ((data[pos + 2] & 0xFF) << 8) | (data[pos + 3] & 0xFF);
                    pos += 4;
                    return i32;
                case 4: {
                    long v64 = 0;
                    for (int b = 0; b < 8; b++) {
                        v64 = (v64 << 8) | (data[pos++] & 0xFFL);
                    }
                    return v64;
                }
                case 5: {
                    int bits = i32();
                    return Float.intBitsToFloat(bits);
                }
                case 6: {
                    long bits = 0;
                    for (int b = 0; b < 8; b++) {
                        bits = (bits << 8) | (data[pos++] & 0xFFL);
                    }
                    return Double.longBitsToDouble(bits);
                }
                case 7: {
                    int len = i32();
                    byte[] out = new byte[len];
                    System.arraycopy(data, pos, out, 0, len);
                    pos += len;
                    return out;
                }
                case 8: {
                    int len = ((data[pos] & 0xFF) << 8) | (data[pos + 1] & 0xFF);
                    pos += 2;
                    String s = new String(data, pos, len, java.nio.charset.StandardCharsets.UTF_8);
                    pos += len;
                    return s;
                }
                case 9: {
                    int itemType = u1();
                    int len = i32();
                    java.util.ArrayList<Object> list = new java.util.ArrayList<>(Math.max(0, len));
                    for (int i = 0; i < len; i++) {
                        list.add(itemType == 10 ? payload(10) : payload(itemType));
                    }
                    return list;
                }
                case 10: {
                    Map<String, Object> map = new HashMap<>();
                    while (true) {
                        int itemType = u1();
                        if (itemType == 0) {
                            return map;
                        }
                        String key = name();
                        map.put(key, payload(itemType));
                    }
                }
                case 11: {
                    int len = i32();
                    List<Integer> out = new java.util.ArrayList<>(len);
                    for (int i = 0; i < len; i++) {
                        out.add(i32());
                    }
                    return out;
                }
                case 12: {
                    int len = i32();
                    List<Long> out = new java.util.ArrayList<>(len);
                    for (int i = 0; i < len; i++) {
                        long v = 0;
                        for (int b = 0; b < 8; b++) {
                            v = (v << 8) | (data[pos++] & 0xFFL);
                        }
                        out.add(v);
                    }
                    return out;
                }
                default:
                    throw new IllegalStateException("Unsupported NBT tag type " + type);
            }
        }

        private int i32() {
            int v = ((data[pos] & 0xFF) << 24) | ((data[pos + 1] & 0xFF) << 16)
                    | ((data[pos + 2] & 0xFF) << 8) | (data[pos + 3] & 0xFF);
            pos += 4;
            return v;
        }
    }
}
