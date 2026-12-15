package julianh06.wynnextras.features.guildmap.map;

import julianh06.wynnextras.config.GuildMapConfig;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.guildmap.data.GuildProfile;
import julianh06.wynnextras.features.guildmap.data.GuildUsage;
import julianh06.wynnextras.features.guildmap.data.RouteIndex;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.features.guildmap.data.TerritoryStore;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class TerritoryImportance {
    public record Score(double value, String reason) {}

    // Bands per reason: a territory takes the highest it qualifies for
    private static final double HQ = 1.0;
    private static final double HQ_LINK_LOW = 0.75, HQ_LINK_SPAN = 0.2;
    private static final double DEFICIT_LOW = 0.55, DEFICIT_SPAN = 0.18;
    private static final double ROUTE_LOW = 0.3, ROUTE_SPAN = 0.22;
    private static final double THROUGHPUT_LOW = 0.1, THROUGHPUT_SPAN = 0.18;
    private static final double EXTERNAL_SPAN = 0.1;
    private static final int EXTERNAL_DEPTH = 3;

    private static long cachedFor = Long.MIN_VALUE;
    private static Map<String, Score> scores = Map.of();

    private TerritoryImportance() {}

    public static synchronized Score of(String territory) {
        return scores.get(territory);
    }

    /** Green for the least important territories of a guild through yellow to red for the most */
    public static synchronized int color(TerritoryView t) {
        GuildMapConfig c = WynnExtrasConfig.INSTANCE.guildMap;

        if (t.prefix() == null || t.prefix().isEmpty()) {
            return GuildMapConfig.argb(c.colorUnclaimed);
        }

        Score s = scores.get(t.name());
        double v = 0;

        if (s != null) {
            v = Math.clamp(s.value(), 0, 1);
        }

        return GuildMapConfig.gradient(c.colorImportanceLow, c.colorImportanceMid, c.colorImportanceHigh, v);
    }

    public static synchronized void update() {
        long key = ((long) TerritoryStore.INSTANCE.version() * 31 + GuildProfile.version()) * 31 + RouteIndex.revision();

        if (key == cachedFor) {
            return;
        }

        cachedFor = key;
        List<TerritoryView> views = TerritoryStore.INSTANCE.resolve();
        Map<String, TerritoryView> byName = new HashMap<>();
        Map<String, List<TerritoryView>> guilds = new LinkedHashMap<>();

        for (TerritoryView t : views) {
            byName.put(t.name(), t);

            if (t.prefix() != null && !t.prefix().isEmpty()) {
                guilds.computeIfAbsent(t.prefix().toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(t);
            }
        }

        Map<String, Score> next = new HashMap<>();
        String own = GuildProfile.tag();

        for (List<TerritoryView> members : guilds.values()) {
            scoreGuild(members, views, byName, own, next);
        }

        scores = next;
    }

    private static void scoreGuild(List<TerritoryView> members, List<TerritoryView> views, Map<String, TerritoryView> byName,
                                   String own, Map<String, Score> out) {
        Set<String> names = new HashSet<>();
        TerritoryView hq = null;

        for (TerritoryView t : members) {
            names.add(t.name());

            if (t.headquarters()) {
                hq = t;
            }
        }

        Map<String, Score> best = new HashMap<>();
        throughput(members, best);
        deficits(members, best);

        if (hq != null) {
            routes(members, views, byName, names, hq, own, best);
            hqLinks(members, byName, names, hq, best);
            best.put(hq.name(), new Score(HQ, "Headquarters"));
        }

        for (TerritoryView t : members) {
            out.put(t.name(), best.getOrDefault(t.name(), new Score(0, "Nothing depends on it")));
        }
    }

    private static void raise(Map<String, Score> best, String territory, double value, String reason) {
        Score was = best.get(territory);

        if (was == null || value > was.value()) {
            best.put(territory, new Score(value, reason));
        }
    }

    // Throughput: resources crossing the territory, against the guild's busiest

    private static void throughput(List<TerritoryView> members, Map<String, Score> best) {
        long peak = 0;

        for (TerritoryView t : members) {
            peak = Math.max(peak, TerritoryThroughput.of(t.name()));
        }

        if (peak <= 0) {
            return;
        }

        for (TerritoryView t : members) {
            long flow = TerritoryThroughput.of(t.name());

            if (flow > 0) {
                raise(best, t.name(), THROUGHPUT_LOW + THROUGHPUT_SPAN * flow / peak, "Throughput");
            }
        }
    }

    // Deficits: losing the territory's production turns a resource's net negative

    private static void deficits(List<TerritoryView> members, Map<String, Score> best) {
        Map<String, Long> made = new HashMap<>(), used = new HashMap<>();
        Map<String, Map<String, Long>> madeBy = new HashMap<>(), usedBy = new HashMap<>();

        for (TerritoryView t : members) {
            Map<String, Long> p = TerritoryThroughput.production(t), u = TerritoryThroughput.upkeep(t);
            madeBy.put(t.name(), p);
            usedBy.put(t.name(), u);
            p.forEach((k, v) -> made.merge(k, v, Long::sum));
            u.forEach((k, v) -> used.merge(k, v, Long::sum));
        }

        Map<String, Double> severity = new HashMap<>();
        Map<String, String> worst = new HashMap<>();
        double top = 0;

        for (TerritoryView t : members) {
            double s = 0;
            String type = null;

            for (String r : GuildUsage.RESOURCES) {
                long net = made.getOrDefault(r, 0L) - used.getOrDefault(r, 0L);
                long after = net - madeBy.get(t.name()).getOrDefault(r, 0L) + usedBy.get(t.name()).getOrDefault(r, 0L);

                if (net < 0 || after >= 0) {
                    continue;
                }

                double depth = (double) -after / Math.max(1, used.getOrDefault(r, 0L));

                if (depth > s) {
                    s = depth;
                    type = r;
                }
            }

            if (type != null) {
                severity.put(t.name(), s);
                worst.put(t.name(), type);
                top = Math.max(top, s);
            }
        }

        for (Map.Entry<String, Double> e : severity.entrySet()) {
            double k = 1;

            if (top > 0) {
                k = e.getValue() / top;
            }

            raise(best, e.getKey(), DEFICIT_LOW + DEFICIT_SPAN * k,
                    "Losing it puts " + GuildUsage.displayName(worst.get(e.getKey())) + " into deficit");
        }
    }

    // Routes: territories whose trading route runs through this one, and whether they could go around it

    private static void routes(List<TerritoryView> members, List<TerritoryView> views, Map<String, TerritoryView> byName,
                               Set<String> names, TerritoryView hq, String own, Map<String, Score> best) {
        boolean ownGuild = own != null && own.equalsIgnoreCase(hq.prefix());
        RoutePlanner planner = null;
        Map<String, List<String>> downstream = new HashMap<>();

        for (TerritoryView d : members) {
            if (d == hq) {
                continue;
            }

            List<String> path = null;

            if (ownGuild) {
                RouteIndex.Resolved r = RouteIndex.route(d.name());

                if (r != null) {
                    path = r.path();
                }
            }

            if (path == null) {
                if (planner == null) {
                    planner = new RoutePlanner(views, hq.prefix());
                }

                if (ownGuild) {
                    path = planner.astar(d.name(), hq.name(), false);
                } else {
                    path = planner.niaPath(d.name(), hq.name());
                }
            }

            if (path == null) {
                continue;
            }

            for (int i = 1; i < path.size() - 1; i++) {
                if (names.contains(path.get(i))) {
                    downstream.computeIfAbsent(path.get(i), k -> new ArrayList<>()).add(d.name());
                }
            }
        }

        Map<String, Double> weight = new HashMap<>();
        Map<String, Integer> cut = new HashMap<>();
        double top = 0;

        for (Map.Entry<String, List<String>> e : downstream.entrySet()) {
            String lost = e.getKey();
            Set<String> reachable = reachable(hq.name(), byName, names, lost, Integer.MAX_VALUE);
            double sum = 0;
            int cutOff = 0;

            for (String d : e.getValue()) {
                if (!reachable.contains(d)) {
                    // No way home through the guild: cut off, or taxed by whoever it passes through
                    sum += 1;
                    cutOff++;

                    continue;
                }

                int alternatives = 0;
                TerritoryView view = byName.get(d);

                for (String n : view.routes()) {
                    if (!n.equals(lost) && reachable.contains(n)) {
                        alternatives++;
                    }
                }

                if (alternatives >= 3) {
                    sum += 0.1;
                } else if (alternatives == 2) {
                    sum += 0.3;
                } else {
                    sum += 0.5;
                }
            }

            weight.put(lost, sum);
            cut.put(lost, cutOff);
            top = Math.max(top, sum);
        }

        if (top <= 0) {
            return;
        }

        for (Map.Entry<String, Double> e : weight.entrySet()) {
            int routed = downstream.get(e.getKey()).size();
            int cutOff = cut.get(e.getKey());
            String reason = routed + " territor" + plural(routed) + " route through it";

            if (cutOff > 0) {
                reason = reason + ", " + cutOff + " would be cut off";
            }

            raise(best, e.getKey(), ROUTE_LOW + ROUTE_SPAN * e.getValue() / top, reason);
        }
    }

    private static void hqLinks(List<TerritoryView> members, Map<String, TerritoryView> byName, Set<String> names,
                                TerritoryView hq, Map<String, Score> best) {
        double before = hqMultiplier(hq, byName, names, null);
        Set<String> links = reachable(hq.name(), byName, names, null, 1);
        Set<String> near = reachable(hq.name(), byName, names, null, EXTERNAL_DEPTH);
        Map<String, Double> linkDrops = new HashMap<>(), externalDrops = new HashMap<>();
        double linkTop = 0, externalTop = 0;

        for (String t : near) {
            if (t.equals(hq.name())) {
                continue;
            }

            double drop = (before - hqMultiplier(hq, byName, names, t)) / before;

            if (drop <= 0) {
                continue;
            }

            if (links.contains(t)) {
                linkDrops.put(t, drop);
                linkTop = Math.max(linkTop, drop);
            } else {
                externalDrops.put(t, drop);
                externalTop = Math.max(externalTop, drop);
            }
        }

        for (Map.Entry<String, Double> e : linkDrops.entrySet()) {
            raise(best, e.getKey(), HQ_LINK_LOW + HQ_LINK_SPAN * e.getValue() / linkTop,
                    String.format("HQ bonus -%.0f%% without it", e.getValue() * 100));
        }

        for (Map.Entry<String, Double> e : externalDrops.entrySet()) {
            raise(best, e.getKey(), EXTERNAL_SPAN * e.getValue() / externalTop,
                    String.format("HQ bonus -%.0f%% without it", e.getValue() * 100));
        }
    }

    /** RueaES' HQ tower multiplier: links within one step and connections within three */
    private static double hqMultiplier(TerritoryView hq, Map<String, TerritoryView> byName, Set<String> names, String lost) {
        int links = reachable(hq.name(), byName, names, lost, 1).size() - 1;
        int externals = reachable(hq.name(), byName, names, lost, EXTERNAL_DEPTH).size() - 1;

        return (1 + 0.3 * links) * (1.5 + 0.25 * externals);
    }

    /** The guild's territories within {@code depth} steps of {@code start} through its own, without {@code lost} */
    private static Set<String> reachable(String start, Map<String, TerritoryView> byName, Set<String> names, String lost,
                                         int depth) {
        Set<String> seen = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        Map<String, Integer> steps = new HashMap<>();
        seen.add(start);
        queue.add(start);
        steps.put(start, 0);

        while (!queue.isEmpty()) {
            String at = queue.poll();
            int step = steps.get(at);
            TerritoryView view = byName.get(at);

            if (view == null || step >= depth) {
                continue;
            }

            for (String n : view.routes()) {
                if (n.equals(lost) || !names.contains(n) || !seen.add(n)) {
                    continue;
                }

                steps.put(n, step + 1);
                queue.add(n);
            }
        }

        return seen;
    }

    private static String plural(int n) {
        if (n == 1) {
            return "y";
        }

        return "ies";
    }
}
