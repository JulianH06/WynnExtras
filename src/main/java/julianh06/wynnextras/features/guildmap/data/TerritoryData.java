package julianh06.wynnextras.features.guildmap.data;

import java.time.Instant;
import java.util.List;

/** Value types shared by the guild map data layer, ported from SlateEco's Territories.cs */
public final class TerritoryData {
    private TerritoryData() {}

    public record ResourceInfo(String type, long generation, long stored, long limit) {}

    public record Bounds(int x1, int z1, int x2, int z2) {
        public int width() {
            return x2 - x1;
        }

        public int height() {
            return z2 - z1;
        }

        public double centerX() {
            return (x1 + x2) / 2.0;
        }

        public double centerZ() {
            return (z1 + z2) / 2.0;
        }

        public boolean contains(double x, double z) {
            return x >= x1 && x <= x2 && z >= z1 && z <= z2;
        }
    }

    /** One record of a territory from a single data source, {@code claimedAt} is null when unknown. */
    public record Snapshot(
            String source,
            Instant observedAt,
            String guildName,
            String guildPrefix,
            String guildColor,
            Instant claimedAt,
            boolean headquarters,
            List<String> routes,
            String treasury,
            String defences,
            List<ResourceInfo> resources
    ) {
        public Snapshot withClaimedAt(Instant at) {
            return new Snapshot(source, observedAt, guildName, guildPrefix, guildColor, at, headquarters,
                    routes, treasury, defences, resources);
        }

        boolean same(Snapshot o) {
            return java.util.Objects.equals(guildName, o.guildName)
                    && java.util.Objects.equals(guildPrefix, o.guildPrefix)
                    && headquarters == o.headquarters
                    && java.util.Objects.equals(treasury, o.treasury)
                    && java.util.Objects.equals(defences, o.defences)
                    && routes.equals(o.routes)
                    && resources.equals(o.resources)
                    && java.util.Objects.equals(claimedAt, o.claimedAt)
                    && java.util.Objects.equals(guildColor, o.guildColor);
        }
    }

    /** The most recent consolidated view of a territory, {@code acquired} is null when unknown */
    public record TerritoryView(
            String name,
            Bounds area,
            String guild,
            String prefix,
            String color,
            Instant acquired,
            boolean headquarters,
            List<String> routes,
            String treasury,
            String defences,
            List<ResourceInfo> resources,
            String ownerSource
    ) {}
}
