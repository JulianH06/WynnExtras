package julianh06.wynnextras.features.guildmap.map;

import julianh06.wynnextras.features.guildmap.data.GuildUsage;
import julianh06.wynnextras.features.guildmap.data.TerritorySession;
import julianh06.wynnextras.features.guildmap.data.TerritorySession.QuickAction;
import julianh06.wynnextras.features.guildmap.data.UpgradeCosts;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

/** Ported from Economy Studio (RueaES)'s static1 engine: one territory's hourly production, upkeep and storage */
public final class StaticEngine {
    public record Result(Map<String, Double> production, Map<String, Double> cost, Map<String, Double> capacity) {
        public double net(String type) {
            return production.getOrDefault(type, 0.0) - cost.getOrDefault(type, 0.0);
        }
    }

    // RueaES upgrades.json
    private static final double[] EFFICIENT_RESOURCES = {1, 1.5, 2, 2.5, 3, 3.5, 4};
    private static final double[] EFFICIENT_EMERALDS = {1, 1.35, 2, 4};
    private static final double[] RATE_SECONDS = {4, 3, 2, 1};
    private static final double[] STORAGE = {1, 2, 4, 8, 15, 34, 80};
    private static final double[] HQ_EMERALD_CAPACITY = {5000, 10000, 20000, 40000, 75000, 170000, 400000};
    private static final double BASE_RESOURCE_CAPACITY = 300, BASE_EMERALD_CAPACITY = 3000;

    private static final Map<QuickAction, UpgradeCosts.Cost> COSTS = new java.util.HashMap<>();

    static {
        for (QuickAction action : TerritorySession.ACTIONS) {
            UpgradeCosts.Cost c = UpgradeCosts.of(action.menuName());

            if (c != null) {
                COSTS.put(action, c);
            }
        }
    }

    private StaticEngine() {}

    /**
     * {@code levels} gives each upgrade's level, {@code treasury} is the generation bonus in percent and {@code base}
     * the territory's base production per hour by type
     */
    public static Result calculate(ToIntFunction<QuickAction> levels, boolean hq, double treasury, Map<String, Long> base) {
        Map<String, Double> cost = zeros();

        for (QuickAction action : TerritorySession.ACTIONS) {
            UpgradeCosts.Cost c = COSTS.get(action);

            if (c == null) {
                continue;
            }

            long perHour = c.at(levels.applyAsInt(action));
            cost.merge(c.resource(), (double) perHour, Double::sum);
        }

        double resourceMultiplier = at(EFFICIENT_RESOURCES, levels.applyAsInt(action("efficient_resources")));
        double emeraldMultiplier = at(EFFICIENT_EMERALDS, levels.applyAsInt(action("efficient_emeralds")));
        double resourceRate = 4.0 / at(RATE_SECONDS, levels.applyAsInt(action("resource_rate")));
        double emeraldRate = 4.0 / at(RATE_SECONDS, levels.applyAsInt(action("emerald_rate")));
        double bonus = 1 + treasury / 100.0;
        Map<String, Double> production = zeros();

        for (String type : GuildUsage.RESOURCES) {
            double amount = base.getOrDefault(type, 0L);

            if (type.equals("EMERALDS")) {
                production.put(type, amount * emeraldMultiplier * bonus * emeraldRate);
            } else {
                production.put(type, amount * resourceMultiplier * bonus * resourceRate);
            }
        }

        int resourceStorage = levels.applyAsInt(action("resource_storage"));
        int emeraldStorage = levels.applyAsInt(action("emerald_storage"));
        double hqMultiplier = 1;

        if (hq) {
            hqMultiplier = 5;
        }

        Map<String, Double> capacity = zeros();

        for (String type : GuildUsage.RESOURCES) {
            if (type.equals("EMERALDS")) {
                double emeralds = BASE_EMERALD_CAPACITY * at(STORAGE, emeraldStorage);

                if (hq) {
                    emeralds = at(HQ_EMERALD_CAPACITY, emeraldStorage);
                }

                capacity.put(type, emeralds);
            } else {
                capacity.put(type, BASE_RESOURCE_CAPACITY * at(STORAGE, resourceStorage) * hqMultiplier);
            }
        }

        return new Result(production, cost, capacity);
    }

    /**
     * The base production a territory must have to make {@code generated} at these levels and treasury, rounded to the
     * bases Wynncraft uses; -1 when nothing is made
     */
    public static long baseFrom(String type, long generated, ToIntFunction<QuickAction> levels, double treasury) {
        if (generated <= 0) {
            return -1;
        }

        double multiplier = (1 + treasury / 100.0);

        if (type.equals("EMERALDS")) {
            multiplier *= at(EFFICIENT_EMERALDS, levels.applyAsInt(action("efficient_emeralds")))
                    * 4.0 / at(RATE_SECONDS, levels.applyAsInt(action("emerald_rate")));
        } else {
            multiplier *= at(EFFICIENT_RESOURCES, levels.applyAsInt(action("efficient_resources")))
                    * 4.0 / at(RATE_SECONDS, levels.applyAsInt(action("resource_rate")));
        }

        double base = generated / multiplier;
        long[] known;

        if (type.equals("EMERALDS")) {
            known = new long[]{1800, 9000, 18000};
        } else {
            known = new long[]{900, 3600, 7200};
        }

        long best = Math.round(base);
        double error = Double.MAX_VALUE;

        for (long candidate : known) {
            double e = Math.abs(candidate - base) / candidate;

            if (e < error) {
                error = e;
                best = candidate;
            }
        }

        if (error > 0.25) {
            return Math.round(base);
        }

        return best;
    }

    public static QuickAction action(String id) {
        for (QuickAction a : TerritorySession.ACTIONS) {
            if (a.id().equals(id)) {
                return a;
            }
        }

        throw new IllegalArgumentException(id);
    }

    private static double at(double[] values, int level) {
        return values[Math.clamp(level, 0, values.length - 1)];
    }

    private static Map<String, Double> zeros() {
        Map<String, Double> map = new LinkedHashMap<>();

        for (String type : GuildUsage.RESOURCES) {
            map.put(type, 0.0);
        }

        return map;
    }
}
