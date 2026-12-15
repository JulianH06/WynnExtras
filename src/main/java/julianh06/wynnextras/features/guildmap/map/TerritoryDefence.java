package julianh06.wynnextras.features.guildmap.map;

import julianh06.wynnextras.features.guildmap.data.GuildProfile;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.wynncraft.state.TerritoryState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Ported from Economy Studio */
public final class TerritoryDefence {
    public record Levels(int damage, int attack, int health, int defence, int minions, int multi, int aura, int volley,
                         boolean certain) {
        public String code() {
            // A tower with nothing bought is just "0"
            if (damage + attack + health + defence + minions + multi + aura + volley <= 0) {
                return "0";
            }

            return digit(damage) + digit(attack) + digit(health) + digit(defence) + " "
                    + digit(minions) + digit(multi) + digit(aura) + digit(volley);
        }

        private static String digit(int level) {
            return Integer.toString(Math.max(0, level), 16).toUpperCase(Locale.ROOT);
        }
    }

    public record Stats(double damageLow, double damageHigh, double attack, double health, double defence) {
        public double dpsLow() {
            return attack * damageLow;
        }

        public double dpsHigh() {
            return attack * damageHigh;
        }

        public double ehp() {
            if (defence >= 0.999) {
                return health;
            }

            return health / (1 - defence);
        }
    }

    // RueaES upgrades.json
    private static final double[] DAMAGE = {1, 1.4, 1.8, 2.2, 2.6, 3, 3.4, 3.8, 4.2, 4.6, 5, 5.4};
    private static final double[] ATTACK = {1, 1.5, 2, 2.5, 3.2, 4, 5, 6, 7.2, 7.6, 8.4, 9.4};
    private static final double[] HEALTH = {1, 1.5, 2, 2.5, 3.2, 4, 5, 6.2, 7.4, 8.6, 9.8, 11};
    private static final double[] DEFENCE = {1, 4, 5.5, 6.25, 7, 7.5, 7.9, 8.2, 8.4, 8.6, 8.8, 9};
    private static final int[] UPGRADE_COST = {0, 100, 300, 600, 1200, 2400, 4800, 8400, 12000, 15600, 19200, 22800};
    private static final int[] MINIONS_COST = {0, 200, 400, 800, 1600};
    private static final int[] MULTI_COST = {0, 4800};
    private static final int[] AURA_COST = {0, 800, 1600, 3200};
    private static final int[] VOLLEY_COST = {0, 200, 400, 800};
    private static final double[] STORAGE = {1, 2, 4, 8, 15, 34, 80};
    private static final int[] LARGER_RESOURCE_STORAGE_COST = {0, 400, 800, 2000, 5000, 16000, 48000};
    private static final int[] LARGER_EMERALD_STORAGE_COST = {0, 200, 400, 1000, 2500, 8000, 24000};
    private static final double[] RATE_SECONDS = {4, 3, 2, 1};
    private static final int[] EFFICIENT_EMERALDS_COST = {0, 2000, 8000, 32000};
    private static final int[] EMERALD_RATE_COST = {0, 2000, 8000, 32000};
    private static final double BASE_RESOURCE_CAPACITY = 300, BASE_EMERALD_CAPACITY = 3000;
    private static final double[] HQ_EMERALD_CAPACITY = {5000, 10000, 20000, 40000, 75000, 170000, 400000};

    private static final int VERY_LOW = 0, LOW = 1, MEDIUM = 2, HIGH = 3, VERY_HIGH = 4;
    private static final int FIRST_USABLE_TICK = 1, LAST_USABLE_TICK = 55;
    private static final double LONGEST_STEP_SECONDS = 4;
    private static final Levels DEFAULT_HQ = new Levels(11, 11, 11, 11, 0, 1, 3, 3, false);

    private static List<TerritoryView> cachedFor;
    private static Map<String, Levels> levels = Map.of();
    private static Map<String, Stats> stats = Map.of();

    private TerritoryDefence() {}

    public static synchronized void update(List<TerritoryView> views) {
        if (views == cachedFor) {
            return;
        }

        cachedFor = views;
        Map<String, TerritoryView> byName = new HashMap<>();

        for (TerritoryView t : views) {
            byName.put(t.name(), t);
        }

        int mapTick = mapTick(views);
        boolean tickUsable = mapTick >= FIRST_USABLE_TICK && mapTick <= LAST_USABLE_TICK;
        Map<String, Levels> previous = levels;
        Map<String, Levels> nextLevels = new HashMap<>();
        Map<String, Stats> nextStats = new HashMap<>();
        List<TerritoryView> owned = new ArrayList<>(), hqs = new ArrayList<>();

        for (TerritoryView t : views) {
            if (t.guild() == null || t.guild().isEmpty() || "No owner".equals(t.guild())) {
                continue;
            }

            owned.add(t);
            Levels l = known(t);

            if (l == null && t.headquarters()) {
                hqs.add(t);

                continue;
            }

            if (l == null && !tickUsable && previous.containsKey(t.name())) {
                l = previous.get(t.name());
            }

            if (l == null) {
                l = infer(t, mapTick);
            }

            nextLevels.put(t.name(), l);
        }

        levels = Map.copyOf(nextLevels);

        for (TerritoryView hq : hqs) {
            nextLevels.put(hq.name(), inferHq(hq, views, ownedWithin(hq, byName, 3)));
        }

        for (TerritoryView t : owned) {
            int externals = 0;

            if (t.headquarters()) {
                externals = ownedWithin(t, byName, 3);
            }

            nextStats.put(t.name(), stats(nextLevels.get(t.name()), ownedWithin(t, byName, 1), t.headquarters(), externals));
        }

        levels = nextLevels;
        stats = nextStats;
    }

    public static synchronized Levels levels(String territory) {
        return levels.get(territory);
    }

    public static synchronized Stats stats(String territory) {
        return stats.get(territory);
    }

    // Stats

    /** Tower stats at these levels with {@code direct} linked territories and, for an HQ, {@code externals} */
    public static Stats towerStats(Levels l, int direct, boolean hq, int externals) {
        return stats(l, direct, hq, externals);
    }

    private static Stats stats(Levels l, int direct, boolean hq, int externals) {
        double link = 1 + 0.3 * direct;
        double external = 1;

        if (hq) {
            external = 1.5 + 0.25 * externals;
        }

        double damage = at(DAMAGE, l.damage());

        return new Stats(1000 * damage * link * external, 1500 * damage * link * external, 0.5 * at(ATTACK, l.attack()),
                300000 * at(HEALTH, l.health()) * link * external, 0.1 * at(DEFENCE, l.defence()));
    }

    private static double at(double[] values, int level) {
        return values[Math.clamp(level, 0, values.length - 1)];
    }

    /** Territories of the same guild reachable within {@code depth} route steps, through that guild's territories only */
    private static int ownedWithin(TerritoryView start, Map<String, TerritoryView> byName, int depth) {
        Set<String> visited = new HashSet<>();
        Deque<Object[]> queue = new ArrayDeque<>();
        visited.add(start.name());
        queue.add(new Object[]{start, 0});
        int count = 0;

        while (!queue.isEmpty()) {
            Object[] current = queue.poll();
            TerritoryView t = (TerritoryView) current[0];
            int at = (int) current[1];

            if (at >= depth) {
                continue;
            }

            for (String name : t.routes()) {
                TerritoryView linked = byName.get(name);

                if (linked == null || visited.contains(name) || !start.guild().equalsIgnoreCase(linked.guild())) {
                    continue;
                }

                visited.add(name);
                count++;
                queue.add(new Object[]{linked, at + 1});
            }
        }

        return count;
    }

    private static Levels known(TerritoryView t) {
        GuildProfile.TerritoryDetail detail = GuildProfile.detail(t.name());

        if (detail == null || !GuildProfile.owns(t)) {
            return null;
        }

        Map<String, Integer> u = new HashMap<>();

        for (Map.Entry<String, Integer> e : detail.upgrades().entrySet()) {
            u.put(e.getKey().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", ""), e.getValue());
        }

        return new Levels(u.getOrDefault("damage", 0), u.getOrDefault("attack", 0), u.getOrDefault("health", 0),
                u.getOrDefault("defence", 0), u.getOrDefault("strongerminions", 0),
                Math.max(u.getOrDefault("towermultiattacks", 0), u.getOrDefault("towermultiattack", 0)),
                u.getOrDefault("toweraura", 0), u.getOrDefault("towervolley", 0), true);
    }

    // Other guilds: RueaES' InferDefense
    private static Levels infer(TerritoryView t, int mapTick) {
        int rate = 0, emeraldEfficient = 0, emeraldRate = 0;
        TerritoryEcon.Upgrades resource = TerritoryEcon.resourceUpgrades(t.name());
        TerritoryEcon.Upgrades emerald = TerritoryEcon.emeraldUpgrades(t.name());

        if (resource != null) {
            rate = resource.rate();
        }

        if (emerald != null) {
            emeraldEfficient = emerald.efficient();
            emeraldRate = emerald.rate();
        }

        int[] budgets = new int[4];
        boolean hasBudgets = mapTick >= FIRST_USABLE_TICK && mapTick <= LAST_USABLE_TICK;

        if (hasBudgets) {
            double seconds = value(RATE_SECONDS, rate, 4);
            budgets[0] = hourlyCost(t, "ORE", mapTick, seconds);
            budgets[1] = hourlyCost(t, "CROPS", mapTick, seconds);
            budgets[2] = hourlyCost(t, "WOOD", mapTick, seconds);
            budgets[3] = hourlyCost(t, "FISH", mapTick, seconds);
            budgets[0] -= cost(EFFICIENT_EMERALDS_COST, emeraldEfficient);
            budgets[1] -= cost(EMERALD_RATE_COST, emeraldRate);
            budgets[2] -= cost(LARGER_EMERALD_STORAGE_COST, emeraldStorageLevel(t));
        }

        int wanted = defenceLevel(t.defences());

        if (wanted < 0) {
            return closestLevels(budgets);
        }

        return bestEstimate(budgets, hasBudgets, wanted, 0, false);
    }

    private static Levels inferHq(TerritoryView hq, List<TerritoryView> views, int externals) {
        Map<String, Long> made = new HashMap<>(), used = new HashMap<>();

        for (TerritoryView t : views) {
            if (!hq.guild().equalsIgnoreCase(t.guild())) {
                continue;
            }

            TerritoryThroughput.production(t).forEach((k, v) -> made.merge(k, v, Long::sum));
            TerritoryThroughput.upkeep(t).forEach((k, v) -> used.merge(k, v, Long::sum));
            used.merge("WOOD", (long) cost(LARGER_EMERALD_STORAGE_COST, emeraldStorageLevel(t)), Long::sum);
        }

        String[] types = {"ORE", "CROPS", "WOOD", "FISH"};
        int[] budgets = new int[4];
        boolean known = false;

        for (int i = 0; i < types.length; i++) {
            long production = made.getOrDefault(types[i], 0L);

            if (production > 0) {
                known = true;
            }

            budgets[i] = (int) Math.clamp(production - used.getOrDefault(types[i], 0L), 0, Integer.MAX_VALUE);
        }

        if (!known) {
            return DEFAULT_HQ;
        }

        int wanted = defenceLevel(hq.defences());

        if (wanted < 0) {
            return closestLevels(budgets);
        }

        return bestEstimate(budgets, true, wanted, externals * 4, true);
    }

    private static Levels closestLevels(int[] budgets) {
        int[] damage = closestPair(UPGRADE_COST, VOLLEY_COST, budgets[0]);
        int[] attack = closestPair(UPGRADE_COST, AURA_COST, budgets[1]);
        int[] health = closestPair(UPGRADE_COST, MINIONS_COST, budgets[2]);
        int[] defence = closestPair(UPGRADE_COST, MULTI_COST, budgets[3]);

        return new Levels(damage[0], attack[0], health[0], defence[0], health[1], defence[1], attack[1], damage[1], false);
    }

    private static int hourlyCost(TerritoryView t, String type, int mapTick, double rate) {
        double stored = 0, shown = 0;

        for (ResourceInfo r : t.resources()) {
            if (r.type().equals(type)) {
                stored = Math.max(0, r.stored());
                shown = r.generation();
            }
        }

        long[] api = TerritoryState.storage(t.name(), type);

        if (stored <= 0 && api != null) {
            stored = api[0];
        }

        double production = 0, tolerance = 1;

        if (shown > 0) {
            double perSecond = shown / 3600.0;
            production = perSecond * rate * Math.floor(mapTick / rate);
            tolerance += perSecond * LONGEST_STEP_SECONDS;
        }

        double leftover = stored - production;

        if (leftover <= tolerance) {
            return 0;
        }

        double estimated = 36 * Math.ceil((leftover + 1) / ((60 - mapTick) / 100.0)) - 1;

        if (estimated <= 0) {
            return 0;
        }

        return (int) estimated;
    }

    private static int emeraldStorageLevel(TerritoryView t) {
        double capacity = -1;

        for (ResourceInfo r : t.resources()) {
            if (r.type().equals("EMERALDS")) {
                capacity = r.limit();
            }
        }

        if (capacity <= 0) {
            return 0;
        }

        int best = 0;
        double error = Double.MAX_VALUE;

        for (int level = 0; level < STORAGE.length; level++) {
            double expected = BASE_EMERALD_CAPACITY * STORAGE[level];

            if (t.headquarters()) {
                expected = HQ_EMERALD_CAPACITY[level];
            }

            if (Math.abs(capacity - expected) < error) {
                error = Math.abs(capacity - expected);
                best = level;
            }
        }

        return best;
    }

    private static int[] closestPair(int[] upgrades, int[] bonuses, int target) {
        int bestUpgrade = 0, bestBonus = 0, bestCost = 0;

        for (int bonus = 0; bonus < bonuses.length; bonus++) {
            for (int upgrade = 0; upgrade < upgrades.length; upgrade++) {
                int total = upgrades[upgrade] + bonuses[bonus];

                if (total > target) {
                    break;
                }

                if (total > bestCost) {
                    bestUpgrade = upgrade;
                    bestBonus = bonus;
                    bestCost = total;
                }
            }
        }

        return new int[]{bestUpgrade, bestBonus};
    }

    private record Choice(int upgrade, int bonus, int cost, int points, int overflow, int corePenalty, int zeroCore,
                          int deviation) {}

    private record Candidate(int[] upgrades, int[] bonuses, int cost, int overflow, int corePenalty, int zeroCore,
                             int deviation) {
        Candidate with(int channel, Choice c) {
            int[] u = upgrades.clone(), b = bonuses.clone();
            u[channel] = c.upgrade();
            b[channel] = c.bonus();

            return new Candidate(u, b, cost + c.cost(), overflow + c.overflow(), corePenalty + c.corePenalty(),
                    zeroCore + c.zeroCore(), deviation + c.deviation());
        }

        boolean better(Candidate o) {
            int guided = overflow + corePenalty, otherGuided = o.overflow + o.corePenalty;

            if (guided != otherGuided) {
                return guided < otherGuided;
            }

            if (overflow != o.overflow) {
                return overflow < o.overflow;
            }

            if (zeroCore != o.zeroCore) {
                return zeroCore < o.zeroCore;
            }

            if (deviation != o.deviation) {
                return deviation < o.deviation;
            }

            return cost < o.cost;
        }
    }

    private static Levels bestEstimate(int[] budgets, boolean hasBudgets, int wanted, int offset, boolean hq) {
        int[][] bonusCosts = {VOLLEY_COST, AURA_COST, MINIONS_COST, MULTI_COST};
        int[] baseUpgrade = new int[4], baseBonus = new int[4];

        for (int ch = 0; ch < 4; ch++) {
            int[] pair = closestPair(UPGRADE_COST, bonusCosts[ch], budgets[ch]);
            baseUpgrade[ch] = pair[0];
            baseBonus[ch] = pair[1];
        }

        int basePoints = 0;

        for (int ch = 0; ch < 4; ch++) {
            basePoints += points(ch, baseUpgrade[ch], baseBonus[ch]);
        }

        int baseLevel = shownLevel(basePoints + offset, hq);

        if (baseLevel == wanted) {
            return levelsOf(baseUpgrade, baseBonus);
        }

        Map<Integer, Candidate> states = new HashMap<>();
        states.put(0, new Candidate(new int[4], new int[4], 0, 0, 0, 0, 0));

        for (int ch = 0; ch < 4; ch++) {
            List<Choice> choices = choices(ch, bonusCosts[ch], budgets[ch], hasBudgets, wanted, baseUpgrade[ch], baseBonus[ch]);
            Map<Integer, Candidate> next = new HashMap<>();

            for (Map.Entry<Integer, Candidate> state : states.entrySet()) {
                for (Choice choice : choices) {
                    Candidate updated = state.getValue().with(ch, choice);
                    int total = state.getKey() + choice.points();
                    Candidate existing = next.get(total);

                    if (existing == null || updated.better(existing)) {
                        next.put(total, updated);
                    }
                }
            }

            states = next;
        }

        int boundary = boundary(wanted, baseLevel) - offset;
        Candidate best = null;
        int bestDistance = Integer.MAX_VALUE, bestBoundary = Integer.MAX_VALUE;

        for (Map.Entry<Integer, Candidate> state : states.entrySet()) {
            int distance = Math.abs(shownLevel(state.getKey() + offset, hq) - wanted);
            int boundaryDistance = Math.abs(state.getKey() - boundary);
            Candidate c = state.getValue();
            boolean take = best == null || distance < bestDistance;

            if (!take && distance == bestDistance) {
                take = boundaryDistance < bestBoundary || boundaryDistance == bestBoundary && c.better(best);
            }

            if (take) {
                best = c;
                bestDistance = distance;
                bestBoundary = boundaryDistance;
            }
        }

        return levelsOf(best.upgrades(), best.bonuses());
    }

    private static List<Choice> choices(int channel, int[] bonusCosts, int budget, boolean hasBudget, int wanted,
                                        int baseUpgrade, int baseBonus) {
        // Damage and attack are levelled before their volley and aura
        boolean coreFirst = channel < 2;
        List<Choice> choices = new java.util.ArrayList<>();

        for (int bonus = 0; bonus < bonusCosts.length; bonus++) {
            for (int upgrade = 0; upgrade < UPGRADE_COST.length; upgrade++) {
                int cost = UPGRADE_COST[upgrade] + bonusCosts[bonus];
                int overflow = cost;

                if (hasBudget) {
                    overflow = Math.max(0, cost - budget);
                }

                int zeroCore = 0;

                if (wanted >= MEDIUM && upgrade == 0) {
                    zeroCore = 1;
                }

                int corePenalty = 0;
                int added = Math.max(0, bonus - baseBonus);

                if (coreFirst && added > 0) {
                    int preferred = Math.min(11, coreBefore(wanted) + 2 * (bonus - 1));
                    corePenalty = added * Math.max(0, preferred - upgrade) * 400;
                }

                choices.add(new Choice(upgrade, bonus, cost, points(channel, upgrade, bonus), overflow, corePenalty, zeroCore,
                        Math.abs(upgrade - baseUpgrade) + Math.abs(bonus - baseBonus)));
            }
        }

        return choices;
    }

    private static Levels levelsOf(int[] u, int[] b) {
        return new Levels(u[0], u[1], u[2], u[3], b[2], b[3], b[1], b[0], false);
    }

    /** Defence points of one channel: aura counts 4 + 2 per level, volley 2 + 2 per level, minions and multi none */
    private static int points(int channel, int upgrade, int bonus) {
        if (channel == 0 && bonus > 0) {
            return upgrade + 2 + 2 * bonus;
        }

        if (channel == 1 && bonus > 0) {
            return upgrade + 4 + 2 * bonus;
        }

        return upgrade;
    }

    private static int shownLevel(int points, boolean hq) {
        int level = levelOf(points);

        if (hq) {
            level = Math.min(VERY_HIGH, level + 1);
        }

        return level;
    }

    private static int levelOf(int points) {
        if (points >= 49) {
            return VERY_HIGH;
        }

        if (points >= 31) {
            return HIGH;
        }

        if (points >= 19) {
            return MEDIUM;
        }

        if (points >= 6) {
            return LOW;
        }

        return VERY_LOW;
    }

    private static int coreBefore(int level) {
        switch (level) {
            case LOW:
                return 2;

            case MEDIUM:
                return 4;

            case HIGH:
                return 7;

            case VERY_HIGH:
                return 9;

            default:
                return 0;
        }
    }

    private static int boundary(int wanted, int baseline) {
        if (baseline > wanted) {
            switch (wanted) {
                case VERY_LOW:
                    return 5;

                case LOW:
                    return 18;

                case MEDIUM:
                    return 30;

                case HIGH:
                    return 48;

                default:
                    return 49;
            }
        }

        switch (wanted) {
            case LOW:
                return 6;

            case MEDIUM:
                return 19;

            case HIGH:
                return 31;

            case VERY_HIGH:
                return 49;

            default:
                return 0;
        }
    }

    private static int defenceLevel(String text) {
        if (text == null) {
            return -1;
        }

        switch (text.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "")) {
            case "VERYLOW":
                return VERY_LOW;

            case "LOW":
                return LOW;

            case "MEDIUM":
                return MEDIUM;

            case "HIGH":
                return HIGH;

            case "VERYHIGH":
                return VERY_HIGH;

            default:
                return -1;
        }
    }

    // The resource minute

    private static int mapTick(List<TerritoryView> views) {
        double remaining = GuildProfile.resourceTickRemaining();

        if (remaining >= 0) {
            return (int) Math.round(60 - remaining) % 60;
        }

        Map<Integer, Integer> counts = new HashMap<>();
        int mode = -1, modeCount = 0;

        for (TerritoryView t : views) {
            int candidate = detectTick(t);

            if (candidate < 0) {
                continue;
            }

            int count = counts.merge(candidate, 1, Integer::sum);

            if (count > modeCount) {
                mode = candidate;
                modeCount = count;
            }
        }

        if (mode >= 0) {
            return mode;
        }

        return 0;
    }

    private static int detectTick(TerritoryView t) {
        if (t.headquarters()) {
            return -1;
        }

        ResourceInfo emerald = null;
        double resourceLimit = 0;

        for (ResourceInfo r : t.resources()) {
            if (r.type().equals("EMERALDS")) {
                emerald = r;
            } else {
                if (r.generation() >= 4800) {
                    return -1;
                }

                if (resourceLimit == 0) {
                    resourceLimit = r.limit();
                }
            }
        }

        if (emerald == null || emerald.generation() < 250000 || emerald.limit() < 6000) {
            return -1;
        }

        int level = 0;
        double error = Double.MAX_VALUE;

        for (int i = 0; i < STORAGE.length; i++) {
            double e = Math.abs(resourceLimit - BASE_RESOURCE_CAPACITY * STORAGE[i]);

            if (e < error) {
                error = e;
                level = i;
            }
        }

        if (level < 1) {
            return -1;
        }

        double perMinute = (emerald.generation() - cost(LARGER_RESOURCE_STORAGE_COST, level)) / 60.0;

        if (perMinute <= 0) {
            return -1;
        }

        int candidate = (int) Math.round(emerald.stored() / perMinute * 60);

        if (candidate < 0 || candidate >= 60) {
            return -1;
        }

        return candidate;
    }

    private static double value(double[] values, int level, double fallback) {
        if (level < 0 || level >= values.length) {
            return fallback;
        }

        return values[level];
    }

    private static int cost(int[] costs, int level) {
        if (level < 0 || level >= costs.length) {
            return 0;
        }

        return costs[level];
    }
}
