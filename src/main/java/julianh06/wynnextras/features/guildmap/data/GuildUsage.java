package julianh06.wynnextras.features.guildmap.data;

import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ported from SlateEco's UsageStats */
public final class GuildUsage {
    public static final List<String> RESOURCES = List.of("EMERALDS", "ORE", "CROPS", "WOOD", "FISH");

    /** {@code territory} is the open territory popup's upkeep, null when no popup is open */
    public record Totals(Map<String, Long> production, Map<String, Long> tribute, Map<String, Long> usage, int territories,
                         Map<String, Long> territory, String territoryName) {}

    private GuildUsage() {}

    public static Totals compute() {
        Map<String, Long> production = zeros();
        Map<String, Long> usage = zeros();
        List<GuildProfile.TerritoryDetail> details = GuildProfile.details();
        String open = TerritorySession.territory();
        Map<String, Long> territory = null;

        if (open != null) {
            territory = TerritorySession.upkeep();
        }

        // A preview shows its own outcome, worked out by the static engine
        if (EconomyPreview.active()) {
            EconomyPreview.Outcome after = EconomyPreview.after();
            Map<String, Long> tributes = zeros();

            for (Map.Entry<String, GuildProfile.ResourceOutput> e : GuildProfile.output().entrySet()) {
                tributes.computeIfPresent(e.getKey(), (k, v) -> v + e.getValue().tribute());
            }

            return new Totals(new LinkedHashMap<>(after.production()), tributes, new LinkedHashMap<>(after.usage()),
                    after.territories(), territory, open);
        }

        for (GuildProfile.TerritoryDetail detail : details) {
            for (ResourceInfo r : detail.resources()) {
                production.computeIfPresent(r.type(), (k, v) -> v + r.generation());
            }

            // The popup territory counts at the levels it shows, queued changes included
            if (territory != null && GuildProfile.key(detail.name()).equals(GuildProfile.key(open))) {
                for (Map.Entry<String, Long> e : territory.entrySet()) {
                    usage.computeIfPresent(e.getKey(), (k, v) -> v + e.getValue());
                }

                continue;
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

        // Tributes received from allies count as production, as the Guild Output item shows them
        Map<String, Long> tribute = zeros();

        for (Map.Entry<String, GuildProfile.ResourceOutput> e : GuildProfile.output().entrySet()) {
            long received = e.getValue().tribute();
            tribute.computeIfPresent(e.getKey(), (k, v) -> v + received);
            production.computeIfPresent(e.getKey(), (k, v) -> v + received);
        }

        return new Totals(production, tribute, usage, details.size(), territory, open);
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
