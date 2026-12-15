package julianh06.wynnextras.features.guildmap.map;

import julianh06.wynnextras.config.GuildMapConfig;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.guildmap.widget.UsagePanel;
import julianh06.wynnextras.features.guildmap.data.GuildProfile;
import julianh06.wynnextras.features.guildmap.data.GuildUsage;
import julianh06.wynnextras.features.guildmap.data.RouteIndex;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.features.guildmap.data.TerritorySession;
import julianh06.wynnextras.features.guildmap.data.TerritoryStore;
import julianh06.wynnextras.features.guildmap.data.UpgradeCosts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ported from Economy Studio (RueaES)'s throughput */
public final class TerritoryThroughput {
    private static final List<String> TYPES = GuildUsage.RESOURCES;

    private static long cachedFor = -1;
    private static Map<String, Long> values = Map.of();
    // The part of each territory's throughput that belongs to other guilds passing through it
    private static Map<String, Long> foreign = Map.of();
    private static Map<String, Long> peaks = Map.of();
    // Per territory, the flow each guild sends through it, by guild tag and then resource
    private static Map<String, Map<String, Map<String, Long>>> byGuild = Map.of();
    private static Map<String, String[]> guildInfo = Map.of();

    /** One guild's part of a territory's throughput, with each resource's flow and part of the whole */
    public record Share(String guild, String tag, int color, long flow, double fraction, Map<String, Long> resources,
                        long total) {}

    private TerritoryThroughput() {}

    public static synchronized long of(String territory) {
        return values.getOrDefault(territory, 0L);
    }

    /** Whose resources cross the territory, largest first */
    public static synchronized List<Share> shares(String territory) {
        Map<String, Map<String, Long>> flows = byGuild.get(territory);

        if (flows == null || flows.isEmpty()) {
            return List.of();
        }

        long total = 0;
        Map<String, Long> sums = new HashMap<>();

        for (Map.Entry<String, Map<String, Long>> e : flows.entrySet()) {
            long sum = 0;

            for (long f : e.getValue().values()) {
                sum += f;
            }

            sums.put(e.getKey(), sum);
            total += sum;
        }

        List<Share> out = new ArrayList<>();

        for (Map.Entry<String, Map<String, Long>> e : flows.entrySet()) {
            String[] info = guildInfo.getOrDefault(e.getKey(), new String[]{e.getKey(), "#FFFFFF"});
            int color = 0xFFFFFF;

            try {
                color = Integer.parseInt(info[1].replace("#", "").substring(0, 6), 16);
            } catch (RuntimeException ignored) { ; }

            long sum = sums.get(e.getKey());
            out.add(new Share(info[0], e.getKey(), color, sum, (double) sum / Math.max(1, total), Map.copyOf(e.getValue()),
                    total));
        }

        out.sort((a, b) -> Long.compare(b.flow(), a.flow()));

        return out;
    }

    /** An hourly flow in the unit the config picks, per minute unless per hour is on */
    public static String rate(long perHour) {
        if (julianh06.wynnextras.config.WynnExtrasConfig.INSTANCE.guildMap.throughputPerHour) {
            return UsagePanel.compact(perHour) + " / h";
        }

        return UsagePanel.compact(Math.round(perHour / 60.0)) + " / m";
    }

    /** Other guilds' resources crossing the territory per hour */
    public static synchronized long foreignOf(String territory) {
        return foreign.getOrDefault(territory, 0L);
    }

    /** RueaES' throughput colour */
    public static synchronized int color(TerritoryView t, double curve) {
        GuildMapConfig c = WynnExtrasConfig.INSTANCE.guildMap;

        if (t.prefix() == null || t.prefix().isEmpty()) {
            return GuildMapConfig.argb(c.colorUnclaimed);
        }

        long peak = peaks.getOrDefault(t.prefix(), 0L);

        if (peak <= 0) {
            return GuildMapConfig.argb(c.colorThroughputLow);
        }

        double ratio = Math.clamp((double) of(t.name()) / peak, 0, 1);
        double gamma = Math.pow(2, -curve);

        if (gamma <= 0) {
            gamma = 1;
        }

        ratio = Math.pow(ratio, gamma);

        // RueaES' red for the guild's own resources; other guilds' turn it green, with yellow for a mix
        double share = 0;

        if (of(t.name()) > 0) {
            share = (double) foreignOf(t.name()) / of(t.name());
        }

        // Own resources, a mix or other guilds' make the busy end; the quiet end is the same for all
        int hot = GuildMapConfig.gradient(c.colorThroughputOwn, c.colorThroughputMixed, c.colorThroughputForeign, share);

        return GuildMapConfig.lerp(GuildMapConfig.argb(c.colorThroughputLow), hot, ratio);
    }

    public static synchronized void update() {
        long version = (((long) TerritoryStore.INSTANCE.version() * 31 + GuildProfile.version()) * 31 + RouteIndex.revision()) * 31
                + TerritorySession.taxVersion();

        if (version == cachedFor) {
            return;
        }

        cachedFor = version;
        List<TerritoryView> views = TerritoryStore.INSTANCE.resolve();
        Map<String, TerritoryView> byName = new HashMap<>();
        Map<String, String> hqOf = new HashMap<>();

        for (TerritoryView t : views) {
            byName.put(t.name(), t);

            if (t.headquarters() && t.prefix() != null && !t.prefix().isEmpty()) {
                hqOf.put(t.prefix().toLowerCase(), t.name());
            }
        }

        String own = ownTag(views);
        Map<String, Long> next = new HashMap<>();
        Map<String, Long> nextForeign = new HashMap<>();
        Map<String, Map<String, Map<String, Long>>> nextByGuild = new HashMap<>();
        Map<String, String[]> nextInfo = new HashMap<>();

        for (TerritoryView t : views) {
            if (t.prefix() != null && !t.prefix().isEmpty()) {
                nextInfo.putIfAbsent(t.prefix(), new String[]{t.guild(), t.color()});
            }
        }
        Map<String, RoutePlanner> planners = new HashMap<>();

        for (TerritoryView t : views) {
            if (t.prefix() == null || t.prefix().isEmpty() || t.headquarters()) {
                continue;
            }

            String hq = hqOf.get(t.prefix().toLowerCase());

            if (hq == null) {
                continue;
            }

            Map<String, Long> flows = flows(t);
            long flow = 0;

            for (long f : flows.values()) {
                flow += f;
            }

            if (flow <= 0) {
                continue;
            }

            List<String> path = null;

            if (own != null && own.equalsIgnoreCase(t.prefix())) {
                RouteIndex.Resolved r = RouteIndex.route(t.name());

                if (r != null) {
                    path = r.path();
                }
            }

            if (path == null) {
                RoutePlanner planner = planners.computeIfAbsent(t.prefix().toLowerCase(), k -> new RoutePlanner(views, t.prefix()));
                if (own != null && own.equalsIgnoreCase(t.prefix())) {
                    path = planner.astar(t.name(), hq, false);
                } else {
                    path = planner.niaPath(t.name(), hq);
                }
            }

            Map<String, Long> left = new HashMap<>(flows);

            for (int i = 1; i < path.size() - 1; i++) {
                long carried = 0;

                for (long f : left.values()) {
                    carried += f;
                }

                if (carried <= 0) {
                    break;
                }

                next.merge(path.get(i), carried, Long::sum);
                Map<String, Long> into = nextByGuild.computeIfAbsent(path.get(i), k -> new HashMap<>())
                        .computeIfAbsent(t.prefix(), k -> new HashMap<>());
                left.forEach((type, f) -> into.merge(type, f, Long::sum));
                TerritoryView crossed = byName.get(path.get(i));

                if (crossed != null && !t.prefix().equalsIgnoreCase(crossed.prefix())) {
                    nextForeign.merge(path.get(i), carried, Long::sum);
                    double kept = 1 - taxOf(crossed) / 100.0;
                    left.replaceAll((type, f) -> Math.round(f * kept));
                }
            }
        }

        Map<String, Long> nextPeaks = new HashMap<>();

        for (Map.Entry<String, Long> e : next.entrySet()) {
            TerritoryView t = byName.get(e.getKey());

            if (t != null && t.prefix() != null) {
                nextPeaks.merge(t.prefix(), e.getValue(), Math::max);
            }
        }

        values = next;
        foreign = nextForeign;
        byGuild = nextByGuild;
        guildInfo = nextInfo;
        peaks = nextPeaks;
    }

    private static String ownTag(List<TerritoryView> views) {
        String tag = GuildProfile.tag();

        for (TerritoryView t : views) {
            if ((tag == null || tag.isEmpty()) && GuildProfile.owns(t) && t.prefix() != null && !t.prefix().isEmpty()) {
                tag = t.prefix();
            }
        }

        if (tag == null || tag.isEmpty()) {
            return null;
        }

        return tag;
    }

    private static final int UNKNOWN_TAX = 70;

    private static int taxOf(TerritoryView t) {
        if (t.prefix() == null || t.prefix().isEmpty()) {
            return 0;
        }

        int tax = TerritorySession.knownTax(t.name(), t.prefix());

        if (tax < 0) {
            return UNKNOWN_TAX;
        }

        return Math.clamp(tax, 0, 100);
    }

    private static Map<String, Long> flows(TerritoryView t) {
        Map<String, Long> production = production(t);
        Map<String, Long> upkeep = upkeep(t);
        Map<String, Long> out = new HashMap<>();

        for (String type : TYPES) {
            long f = Math.abs(production.getOrDefault(type, 0L) - upkeep.getOrDefault(type, 0L));

            if (f > 0) {
                out.put(type, f);
            }
        }

        return out;
    }

    static Map<String, Long> production(TerritoryView t) {
        List<ResourceInfo> resources = t.resources();
        GuildProfile.TerritoryDetail detail = GuildProfile.detail(t.name());

        if (detail != null && GuildProfile.owns(t) && !detail.resources().isEmpty()) {
            resources = detail.resources();
        }

        Map<String, Long> out = new HashMap<>();

        for (ResourceInfo r : resources) {
            out.merge(r.type(), Math.max(0, r.generation()), Long::sum);
        }

        return out;
    }

    static Map<String, Long> upkeep(TerritoryView t) {
        Map<String, Long> out = new HashMap<>();
        GuildProfile.TerritoryDetail detail = GuildProfile.detail(t.name());

        if (detail != null && GuildProfile.owns(t)) {
            for (Map.Entry<String, Integer> u : detail.upgrades().entrySet()) {
                add(out, u.getKey(), u.getValue());
            }

            return out;
        }

        TerritoryDefence.Levels tower = TerritoryDefence.levels(t.name());

        if (tower != null) {
            add(out, "Damage", tower.damage());
            add(out, "Attack", tower.attack());
            add(out, "Health", tower.health());
            add(out, "Defence", tower.defence());
            add(out, "Stronger Minions", tower.minions());
            add(out, "Tower Multi-Attacks", tower.multi());
            add(out, "Tower Aura", tower.aura());
            add(out, "Tower Volley", tower.volley());
        }

        TerritoryEcon.Upgrades resource = TerritoryEcon.resourceUpgrades(t.name());
        TerritoryEcon.Upgrades emerald = TerritoryEcon.emeraldUpgrades(t.name());

        if (resource != null) {
            add(out, "Efficient Resources", resource.efficient());
            add(out, "Resource Rate", resource.rate());
        }

        if (emerald != null) {
            add(out, "Efficient Emeralds", emerald.efficient());
            add(out, "Emerald Rate", emerald.rate());
        }

        return out;
    }

    private static void add(Map<String, Long> out, String upgrade, int level) {
        UpgradeCosts.Cost cost = UpgradeCosts.of(upgrade);

        if (cost == null || level <= 0) {
            return;
        }

        out.merge(cost.resource(), cost.at(level), Long::sum);
    }

    public static synchronized List<Map.Entry<String, Long>> ranked() {
        List<Map.Entry<String, Long>> list = new ArrayList<>(values.entrySet());
        list.sort(Map.Entry.<String, Long>comparingByValue().reversed());

        return list;
    }
}
