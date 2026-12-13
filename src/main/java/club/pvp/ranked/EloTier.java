package club.pvp.ranked;

import java.util.Locale;

public enum EloTier {

    IRON(0, 999, "8"),
    BRONZE(1000, 1149, "6"),
    SILVER(1150, 1299, "f"),
    GOLD(1300, 1499, "e"),
    DIAMOND(1500, Integer.MAX_VALUE, "b");

    public static final int MATCH_RANGE = 150;

    private final int min;
    private final int max;
    private final String color;

    EloTier(int min, int max, String color) {
        this.min = min;
        this.max = max;
        this.color = color;
    }

    public static EloTier of(int rating) {
        for (EloTier tier : values()) {
            if (rating >= tier.min && rating <= tier.max) {
                return tier;
            }
        }
        return IRON;
    }

    public int min() {
        return min;
    }

    public int max() {
        return max;
    }

    public String prefix() {
        return "\u00a7" + color;
    }

    public String label() {
        String n = name().toLowerCase(Locale.ROOT);
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    public String tag() {
        return prefix() + label();
    }
}
