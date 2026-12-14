package julianh06.wynnextras.features.guildmap.data;

import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ported from SlateEco's UsageStats */
public final class GuildUsage {
    public static final List<String> RESOURCES = List.of("EMERALDS", "ORE", "CROPS", "WOOD", "FISH");

    public record Totals(Map<String, Long> production, Map<String, Long> usage, int territories) {}

    private GuildUsage() {}

    public static Totals compute() {
        Map<String, Long> production = zeros();
        Map<String, Long> usage = zeros();
        List<GuildProfile.TerritoryDetail> details = GuildProfile.details();

        for (GuildProfile.TerritoryDetail detail : details) {
            for (ResourceInfo r : detail.resources()) {
                production.computeIfPresent(r.type(), (k, v) -> v + r.generation());
            }

            for (Map.Entry<String, Integer> upgrade : detail.upgrades().entrySet()) {
                UpgradeCosts.Cost cost = UpgradeCosts.of(upgrade.getKey());

                if (cost == null) {
                    continue;
                }

                long perHour = cost.at(upgrade.getValue());
                usage.computeIfPresent(cost.resource(), (k, v) -> v + perHour);
            }
        }

        return new Totals(production, usage, details.size());
    }

    /** Hourly upkeep of one resource for each own territory read from the Territories menu, by territory name */
    public static Map<String, Long> perTerritory(String type) {
        Map<String, Long> out = new HashMap<>();

        for (GuildProfile.TerritoryDetail detail : GuildProfile.details()) {
            long total = 0;

            for (Map.Entry<String, Integer> upgrade : detail.upgrades().entrySet()) {
                UpgradeCosts.Cost cost = UpgradeCosts.of(upgrade.getKey());

                if (cost != null && cost.resource().equals(type)) {
                    total += cost.at(upgrade.getValue());
                }
            }

            out.put(detail.name(), total);
        }

        return out;
    }

    /** Display name of a resource type, such as "Wood" for WOOD */
    public static String displayName(String type) {
        switch (type) {
            case "EMERALDS":
                return "Emerald";

            case "ORE":
                return "Ore";

            case "CROPS":
                return "Crop";

            case "WOOD":
                return "Wood";

            case "FISH":
                return "Fish";

            default:
                return type;
        }
    }

    private static Map<String, Long> zeros() {
        Map<String, Long> map = new LinkedHashMap<>();

        for (String type : RESOURCES) {
            map.put(type, 0L);
        }

        return map;
    }
}
