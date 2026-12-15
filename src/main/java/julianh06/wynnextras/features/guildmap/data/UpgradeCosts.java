package julianh06.wynnextras.features.guildmap.data;

import java.util.Locale;
import java.util.Map;

// Provided by Economy Studio
public final class UpgradeCosts {
    /** {@code perHour[level]} of {@code resource}: EMERALDS, ORE, WOOD, FISH or CROPS */
    public record Cost(String resource, long[] perHour) {
        public long at(int level) {
            if (level <= 0) {
                return 0;
            }

            return perHour[Math.min(level, perHour.length - 1)];
        }
    }

    public static final Map<String, Cost> BY_NAME = Map.ofEntries(
            entry("Damage", "ORE", 0, 100, 300, 600, 1200, 2400, 4800, 8400, 12000, 15600, 19200, 22800),
            entry("Attack", "CROPS", 0, 100, 300, 600, 1200, 2400, 4800, 8400, 12000, 15600, 19200, 22800),
            entry("Health", "WOOD", 0, 100, 300, 600, 1200, 2400, 4800, 8400, 12000, 15600, 19200, 22800),
            entry("Defence", "FISH", 0, 100, 300, 600, 1200, 2400, 4800, 8400, 12000, 15600, 19200, 22800),
            entry("Stronger Minions", "WOOD", 0, 200, 400, 800, 1600),
            entry("Tower Multi-Attacks", "FISH", 0, 4800),
            entry("Tower Aura", "CROPS", 0, 800, 1600, 3200),
            entry("Tower Volley", "ORE", 0, 200, 400, 800),
            entry("Gathering Experience", "WOOD", 0, 600, 1300, 2000, 2700, 3400, 5500, 10000, 20000),
            entry("Mob Experience", "FISH", 0, 600, 1300, 2000, 2700, 3400, 5500, 10000, 20000),
            entry("Mob Damage", "WOOD", 0, 600, 1300, 2000, 2700, 3400, 5500, 10000, 20000),
            entry("PvP Damage", "WOOD", 0, 600, 1300, 2000, 2700, 3400, 5500, 10000, 20000),
            entry("XP Seeking", "EMERALDS", 0, 100, 200, 400, 800, 1600, 3200, 6400, 9600, 12800),
            entry("Tome Seeking", "FISH", 0, 400, 3200, 6400),
            entry("Emerald Seeking", "WOOD", 0, 200, 800, 1600, 3200, 6400),
            entry("Larger Resource Storage", "EMERALDS", 0, 400, 800, 2000, 5000, 16000, 48000),
            entry("Larger Emerald Storage", "WOOD", 0, 200, 400, 1000, 2500, 8000, 24000),
            entry("Efficient Resources", "EMERALDS", 0, 6000, 12000, 24000, 48000, 96000, 192000),
            entry("Efficient Emeralds", "ORE", 0, 2000, 8000, 32000),
            entry("Resource Rate", "EMERALDS", 0, 6000, 18000, 32000),
            entry("Emerald Rate", "CROPS", 0, 2000, 8000, 32000)
    );

    private UpgradeCosts() {}

    public static Cost of(String menuName) {
        String wanted = key(menuName);
        Cost best = null;
        int bestLength = 0;

        for (Map.Entry<String, Cost> e : BY_NAME.entrySet()) {
            if (key(e.getKey()).equals(wanted)) {
                return e.getValue();
            }
        }

        for (Map.Entry<String, Cost> e : BY_NAME.entrySet()) {
            String name = key(e.getKey());

            if (!(wanted.contains(name) || name.contains(wanted))) {
                continue;
            }

            if (name.length() > bestLength) {
                best = e.getValue();
                bestLength = name.length();
            }
        }

        return best;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
    }

    private static Map.Entry<String, Cost> entry(String name, String resource, long... perHour) {
        return Map.entry(name, new Cost(resource, perHour));
    }
}
