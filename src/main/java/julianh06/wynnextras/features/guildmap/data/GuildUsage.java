package julianh06.wynnextras.features.guildmap.data;

import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;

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

    private static Map<String, Long> zeros() {
        Map<String, Long> map = new LinkedHashMap<>();

        for (String type : RESOURCES) {
            map.put(type, 0L);
        }

        return map;
    }
}
