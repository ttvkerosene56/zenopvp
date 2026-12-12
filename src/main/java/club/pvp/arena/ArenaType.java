package club.pvp.arena;

import java.util.Locale;

public enum ArenaType {
    NORMAL("Normal"),
    TERRAIN("Terrain");

    private final String display;

    ArenaType(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }

    public static ArenaType parse(String s) {
        if (s == null) {
            return null;
        }
        switch (s.trim().toUpperCase(Locale.ROOT)) {
            case "NORMAL":
            case "MEDIUM":
            case "SMALL":
                return NORMAL;
            case "TERRAIN":
            case "LARGE":
                return TERRAIN;
            default:
                return null;
        }
    }
}
