package julianh06.wynnextras.features.guildmap.map;

import julianh06.wynnextras.config.GuildMapConfig;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.GuildProfile;
import julianh06.wynnextras.features.guildmap.data.TerritoryStore;
import julianh06.wynnextras.features.guildmap.data.RouteIndex;
import julianh06.wynnextras.features.guildmap.data.GuildUsage;
import julianh06.wynnextras.features.guildmap.data.GuildWarTimers;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.Bounds;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.features.guildmap.widget.GuildMapIcons;
import julianh06.wynnextras.features.guildmap.widget.MapView;
import julianh06.wynnextras.features.guildmap.widget.UsagePanel;
import julianh06.wynnextras.features.guildmap.widget.WynnPackIcons;
import julianh06.wynnextras.wynncraft.state.TerritoryState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

import java.text.DecimalFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Port of SlateEco's MapScene */
public final class MapScene {
    private MapScene() {}

    public static final String[] COLOR_MODES = {"Guild", "Resource", "Throughput", "Defence", "Production", "Treasury", "Usage", "Importance"};
    // Usage mode gradient, from the smallest user to the biggest one
    private static final int USAGE_LIGHT = 0xFFFFE4F1;
    private static final int USAGE_MID = 0xFFFF4FA3;
    private static final int USAGE_DARK = 0xFF7A0040;
    // Upkeep of the Usage mode's resource per territory, from the last build
    private static Map<String, Long> usage = Map.of();
    // Territories whose upkeep is estimated, being another guild's, and each guild's biggest user for its own scale
    private static Set<String> usageEstimated = Set.of();
    private static Map<String, Long> usageMax = Map.of();
    // Resource the Usage mode shows; kept for the session only, so the last pick comes back
    private static String usageResource = "EMERALDS";
    public static final int LINE_HEIGHT = 10;
    // Smallest territory, in screen pixels either way, that still shows its attack and cooldown timers
    private static final int TIMER_MIN_PIXELS = 6;
    private static final int LABEL_INSET = 4;
    private static final int PRODUCTION_LINE = 11;
    private static final double ROUTE_MIN_ZOOM = 0.08;
    private static final int CLAIM_ADDED = 0xFF55FF55, CLAIM_REMOVED = 0xFFFF7070;
    private static final float PRODUCTION_ITEM_SCALE = 0.6f;
    private static final String PRODUCTION_EMERALD = "#55FF55", PRODUCTION_RESOURCE = "#5555FF",
            PRODUCTION_BOTH = "#55FFFF", PRODUCTION_NONE = "#808080", PRODUCTION_ALERT = "#FFFF55",
            PRODUCTION_STUCK = "#FF5555";
    private static final int STUCK_TEXT = 0xFFFF5555;

    private static final double[] EFFICIENT_RESOURCES = {1, 1.5, 2, 2.5, 3, 3.5, 4};
    private static final double[] EFFICIENT_EMERALDS = {1, 1.35, 2, 4};
    private static final double[] RATE_SECONDS = {4, 3, 2, 1};

    private static final double[] RESOURCE_BASES = {900, 3600, 7200};
    private static final double[] EMERALD_BASES = {1800, 9000, 18000};
    private static final double BASE_TOLERANCE = 0.012;

    private record Production(String text, boolean stuck) {}

    public record Marker(int x, int z, String name) {}

    /** Hover state animated by the screen */
    private static final int ROUTE_COLOR = 0xFFFFB02E;
    private static final int SELECT_COLOR = 0xFF5BE37A;
    private static final int PICK_OTHER = 0xB0202020;
    private static final int PICK_OWN = 0x90D8D8D8;
    private static final int PICK_SELECTED = 0x9A3FCF5F;

    private static int pickFill(TerritoryView t, Highlight highlight) {
        if (highlight.selected.contains(t.name())) {
            return PICK_SELECTED;
        }

        if (GuildProfile.isKnown() && GuildProfile.owns(t)) {
            return PICK_OWN;
        }

        return PICK_OTHER;
    }

    public static final class Highlight {
        public String name;
        public double level;
        // The territory whose popup is open, and its trading route while the popup's route list is hovered
        public String opened;
        public List<String> route;
        public Set<String> selected = Set.of();
        // While picking, the fill shows only what can be picked: own territories light grey, picked ones green
        public boolean picking;
        // The economy preview's claim changes
        public Set<String> claimAdded = Set.of();
        public Set<String> claimRemoved = Set.of();
    }

    private static GuildMapConfig cfg() {
        return WynnExtrasConfig.INSTANCE.guildMap;
    }

    public static boolean tagMode(boolean flip) {
        return cfg().labelTags ^ flip;
    }

    private static TextRenderer font() {
        return MinecraftClient.getInstance().textRenderer;
    }

    static List<String> wrap(String text, int maxWidth, int maxLines) {
        TextRenderer font = font();
        List<String> lines = new ArrayList<>();
        String current = "";

        for (String word : text.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }

            String rest = word;

            while (font.getWidth(rest) > maxWidth) {
                if (!current.isEmpty()) {
                    lines.add(current);
                    current = "";
                }

                int take = 1;

                while (take < rest.length() && font.getWidth(rest.substring(0, take + 1)) <= maxWidth) {
                    take++;
                }

                lines.add(rest.substring(0, take));
                rest = rest.substring(take);
            }

            String candidate;

            if (current.isEmpty()) {
                candidate = rest;
            } else {
                candidate = current + " " + rest;
            }

            if (font.getWidth(candidate) <= maxWidth) {
                current = candidate;
            } else {
                lines.add(current);
                current = rest;
            }
        }

        if (!current.isEmpty()) {
            lines.add(current);
        }

        if (lines.size() <= maxLines) {
            return lines;
        }

        lines = new ArrayList<>(lines.subList(0, maxLines));
        String last = lines.getLast();

        while (!last.isEmpty() && font.getWidth(last + "...") > maxWidth) {
            last = last.substring(0, last.length() - 1);
        }

        lines.set(lines.size() - 1, last.stripTrailing() + "...");

        return lines;
    }

    private static int reservedTimerLines(TerritoryView t, Instant now) {
        if (!cfg().showTimers) {
            return 0;
        }

        int lines = 0;

        if (GuildWarTimers.attackRemaining(t.name(), now).isPresent()) {
            lines++;
        }

        if (GuildWarTimers.cooldownRemaining(t, now).isPresent()) {
            lines++;
        }

        return lines;
    }

    /** The label lines that fit inside a territory at this zoom (empty when nothing fits) */
    public static List<String> labelLines(TerritoryView t, double zoom, boolean tagMode, Instant now) {
        if (!cfg().showLabels) {
            return List.of();
        }

        String text;

        if (tagMode) {
            text = t.prefix();
        } else {
            text = t.name();
        }

        if (text == null || text.isEmpty()) {
            return List.of();
        }

        int maxWidth = (int) (t.area().width() * zoom) - LABEL_INSET * 2;
        int maxLines = (int) ((t.area().height() * zoom - LABEL_INSET) / LINE_HEIGHT) - reservedTimerLines(t, now);

        if (maxLines < 1) {
            return List.of();
        }

        if (tagMode) {
            if (font().getWidth(text) <= maxWidth) {
                return List.of(text);
            }

            return List.of();
        }

        // Names need room for a few characters per line; otherwise wrapping degenerates into slivers
        if (maxWidth < 36) {
            return List.of();
        }

        return wrap(text, maxWidth, maxLines);
    }

    /** Which labels fit at this zoom; a change is what justifies a rebuild */
    public static int labelSignature(List<TerritoryView> territories, double zoom, boolean tagMode) {
        if (!cfg().showLabels) {
            return 0;
        }

        Instant now = Instant.now();
        int hash = Boolean.hashCode(tagMode);

        for (TerritoryView t : territories) {
            hash = hash * 31 + labelLines(t, zoom, tagMode, now).hashCode();
        }

        return hash;
    }

    /** Territories cooling down or under attack, a change means outlines and labels need redoing */
    public static String cooldownSignature(List<TerritoryView> territories) {
        Instant now = Instant.now();
        StringBuilder sb = new StringBuilder();

        for (TerritoryView t : territories) {
            if (GuildWarTimers.cooldownRemaining(t, now).isPresent()) {
                sb.append(t.name()).append('|');
            }
        }

        sb.append('#');

        for (TerritoryView t : territories) {
            if (GuildWarTimers.attackRemaining(t.name(), now).isPresent()) {
                sb.append(t.name()).append('|');
            }
        }

        if (sb.length() == 1) {
            return "";
        }

        return sb.toString();
    }

    /** Only the layers picking and selecting change, for a quick redraw after a pick */
    public static void rebuildSelection(MapView map, List<TerritoryView> territories, Highlight highlight) {
        buildFill(map, territories, highlight);
        buildSelection(map, territories, highlight);
    }

    private static void buildFill(MapView map, List<TerritoryView> territories, Highlight highlight) {
        GuildMapConfig c = cfg();
        boolean show = c.showTerritories;
        List<MapView.Feature> fill = new ArrayList<>();
        String opened = highlight.opened;

        if (show) {
            for (TerritoryView t : territories) {
                List<String> colors = fillColors(t);
                double alpha = c.territoryOpacity;

                if ("No owner".equals(t.guild()) && colors.size() == 1 && "Guild".equals(c.colorMode)) {
                    alpha = c.territoryOpacity * 0.4;
                }

                // The territory whose popup is open stands out with a much denser fill
                if (t.name().equals(opened)) {
                    alpha = Math.min(0.85, Math.max(0.6, alpha * 2.2));
                }

                int[] fills = new int[colors.size()];

                for (int i = 0; i < fills.length; i++) {
                    fills[i] = MapView.argb(colors.get(i), alpha);
                }

                if (highlight.picking) {
                    fills = new int[]{pickFill(t, highlight)};
                }

                Bounds a = t.area();
                fill.add(new MapView.Area(t.name(), a.x1(), a.z1(), a.x2(), a.z2(), fills, 0, 0, 0, true));
            }
        }

        map.setLayer("fill", fill);
    }

    private static void buildSelection(MapView map, List<TerritoryView> territories, Highlight highlight) {
        boolean show = cfg().showTerritories;
        List<MapView.Feature> selection = new ArrayList<>();

        if (show && !highlight.selected.isEmpty()) {
            for (TerritoryView t : territories) {
                if (!highlight.selected.contains(t.name())) {
                    continue;
                }

                Bounds a = t.area();
                selection.add(new MapView.Area("sel:" + t.name(), a.x1(), a.z1(), a.x2(), a.z2(),
                        new int[]{0}, SELECT_COLOR, 2.5f, 0, false));
                selection.add(new MapView.ItemText("selt:" + t.name(), a.centerX(), a.centerZ(), 0, null, 1, "\u2714",
                        SELECT_COLOR, a.width(), a.height()));
            }
        }

        for (TerritoryView t : territories) {
            boolean added = highlight.claimAdded.contains(t.name());

            if (!show || !added && !highlight.claimRemoved.contains(t.name())) {
                continue;
            }

            Bounds a = t.area();
            int color = CLAIM_REMOVED;
            String mark = "-";

            if (added) {
                color = CLAIM_ADDED;
                mark = "+";
            }

            selection.add(new MapView.Area("claim:" + t.name(), a.x1(), a.z1(), a.x2(), a.z2(),
                    new int[]{color & 0x40FFFFFF}, color, 2.5f, 0, false));
            selection.add(new MapView.ItemText("claimt:" + t.name(), a.centerX(), a.centerZ(), 0, null, 1, mark,
                    color, a.width(), a.height()));
        }

        map.setLayer("selection", selection);
    }

    public static void build(MapView map, List<MapTiles.Tile> tiles, List<TerritoryView> territories, double zoom,
                             boolean tagMode, List<Marker> markers, Highlight highlight) {
        GuildMapConfig c = cfg();
        boolean show = c.showTerritories;
        // Estimated from the real map, the same list until the store changes, so filters and previews cost nothing
        List<TerritoryView> real = TerritoryStore.INSTANCE.resolve();
        TerritoryEcon.update(real);
        TerritoryDefence.update(real);
        RouteIndex.update();
        TerritoryThroughput.update();
        TerritoryImportance.update();
        updateUsage(c);

        List<MapView.Feature> tileLayer = new ArrayList<>();

        if (c.showTiles) {
            for (MapTiles.Tile tile : tiles) {
                tileLayer.add(new MapView.Tile(tile.name(), tile.texture(), tile.x(), tile.z(), tile.width(), tile.height(), c.tileOpacity));
            }
        }

        map.setLayer("tiles", tileLayer);

        buildFill(map, territories, highlight);
        String opened = highlight.opened;

        List<MapView.Feature> routes = new ArrayList<>();

        if (show && c.showRoutes) {
            Map<String, TerritoryView> byName = new HashMap<>();

            for (TerritoryView t : territories) {
                byName.put(t.name(), t);
            }

            Set<String> seen = new HashSet<>();

            for (TerritoryView t : territories) {
                for (String other : t.routes()) {
                    TerritoryView o = byName.get(other);

                    if (o == null) {
                        continue;
                    }

                    String key;

                    if (t.name().compareTo(other) < 0) {
                        key = t.name() + "|" + other;
                    } else {
                        key = other + "|" + t.name();
                    }

                    if (!seen.add(key)) {
                        continue;
                    }

                    routes.add(new MapView.Line(key, new double[]{t.area().centerX(), t.area().centerZ(),
                            o.area().centerX(), o.area().centerZ()}, 0xC8FFFFFF, c.routeWidth, 0));
                }
            }
        }

        map.setLayer("routes", routes);
        // Zoomed out, a trading route is a few pixels long and the web of them only costs frames
        map.setLayerMinZoom("routes", ROUTE_MIN_ZOOM);

        List<MapView.Feature> myRoute = new ArrayList<>();

        if (show && highlight.route != null) {
            Map<String, TerritoryView> byName = new HashMap<>();

            for (TerritoryView t : territories) {
                byName.put(t.name(), t);
            }

            List<String> path = new ArrayList<>();

            if (opened != null) {
                path.add(opened);
            }

            path.addAll(highlight.route);
            TerritoryView previous = null;

            for (int i = 0; i < path.size(); i++) {
                TerritoryView t = byName.get(path.get(i));

                if (t == null) {
                    continue;
                }

                Bounds a = t.area();
                myRoute.add(new MapView.Area("routeArea" + i, a.x1(), a.z1(), a.x2(), a.z2(),
                        new int[]{UiTheme.withAlpha(ROUTE_COLOR, 0x40)}, ROUTE_COLOR, 2f, 0, false));

                if (previous != null) {
                    myRoute.add(new MapView.Line("route" + i, new double[]{previous.area().centerX(), previous.area().centerZ(),
                            a.centerX(), a.centerZ()}, ROUTE_COLOR, 4, 0));
                }

                previous = t;
            }
        }

        map.setLayer("myroute", myRoute);

        buildSelection(map, territories, highlight);

        buildOutlines(map, territories);

        List<MapView.Feature> hover = new ArrayList<>();

        if (show && highlight.name != null && highlight.level > 0) {
            for (TerritoryView t : territories) {
                if (!t.name().equals(highlight.name)) {
                    continue;
                }

                Bounds a = t.area();
                hover.add(new MapView.Area("glow", a.x1(), a.z1(), a.x2(), a.z2(),
                        new int[]{MapView.argb("#ffffff", 0.35 * highlight.level)},
                        MapView.argb("#ffffff", 0.95 * highlight.level), 2.5f, 0, false));
            }
        }

        map.setLayer("hover", hover);

        List<MapView.Feature> hq = new ArrayList<>();

        if (show) {
            for (TerritoryView t : territories) {
                if (t.headquarters()) {
                    hq.add(GuildMapIcons.headquarters(t.name(), t.area().centerX(), t.area().centerZ(), 0xFFFFFFFF));
                }
            }
        }

        map.setLayer("headquarters", hq);

        List<MapView.Feature> alerts = new ArrayList<>();

        if (show && c.showAlerts) {
            Identifier alertIcon = null;

            if (WynnPackIcons.available(WynnPackIcons.ALERT)) {
                alertIcon = WynnPackIcons.ALERT;
            }

            for (TerritoryView t : territories) {
                GuildProfile.TerritoryDetail detail = GuildProfile.detail(t.name());

                // Other guilds' alerts are not readable, so a full storage stands in for Over Production
                boolean alert = detail != null && detail.hasAlerts();

                if (detail == null && "Production".equals(c.colorMode) && TerritoryEcon.overflowing(t)) {
                    alert = true;
                }

                if (alert) {
                    alerts.add(new MapView.Warning(t.name(), t.area().x2(), t.area().z1(), 24, 0xFFFF4D4D, alertIcon,
                            WynnPackIcons.ALERT_TEXTURE_HEIGHT, t.area().width(), t.area().height()));
                }
            }
        }

        map.setLayer("alerts", alerts);

        List<MapView.Feature> production = new ArrayList<>();

        if (show && "Production".equals(c.colorMode)) {
            for (TerritoryView t : territories) {
                addProduction(production, t, zoom);
            }
        }

        map.setLayer("production", production);

        List<MapView.Feature> defence = new ArrayList<>();

        if (show && "Defence".equals(c.colorMode)) {
            for (TerritoryView t : territories) {
                addDefence(defence, t);
            }
        }

        map.setLayer("defencecodes", defence);

        List<MapView.Feature> treasuryLayer = new ArrayList<>();

        if (show && "Treasury".equals(c.colorMode)) {
            for (TerritoryView t : territories) {
                TerritoryEcon.Treasury estimate = TerritoryEcon.treasury(t.name());

                if (estimate == null) {
                    continue;
                }

                float offset = 0;

                // The headquarters icon sits on the centre, so the text moves below it
                if (t.headquarters()) {
                    offset = PRODUCTION_LINE + 2;
                }

                treasuryLayer.add(new MapView.ItemText("tr:" + t.name(), t.area().centerX(), t.area().centerZ(), offset,
                        null, 1, treasuryText(estimate), 0xFFFFFFFF, t.area().width(), t.area().height()));
            }
        }

        map.setLayer("treasury", treasuryLayer);

        List<MapView.Feature> usageLayer = new ArrayList<>();

        if (show && "Usage".equals(c.colorMode)) {
            for (TerritoryView t : territories) {
                long used = usage.getOrDefault(t.name(), 0L);

                if (used <= 0) {
                    continue;
                }

                float offset = 0;

                // The headquarters icon sits on the centre, so the text moves below it
                if (t.headquarters()) {
                    offset = PRODUCTION_LINE + 2;
                }

                String text = UsagePanel.compact(used);
                int color = 0xFFFFFFFF;

                // Estimates read as such, the same way as estimated defences
                if (usageEstimated.contains(t.name())) {
                    text = "~" + text;
                    color = 0xFFBBBBBB;
                }

                usageLayer.add(new MapView.ItemText("us:" + t.name(), t.area().centerX(), t.area().centerZ(), offset,
                        null, 1, text, color, t.area().width(), t.area().height()));
            }
        }

        map.setLayer("usage", usageLayer);

        buildLabels(map, territories, zoom, tagMode);
        buildTimers(map, territories, zoom);

        // A white ring under a red dot keeps the marker readable on any imagery
        List<MapView.Feature> markerLayer = new ArrayList<>();

        for (int i = 0; i < markers.size(); i++) {
            Marker m = markers.get(i);
            markerLayer.add(new MapView.Dot("r" + i, m.x(), m.z(), 6, 0xFFFFFFFF));
            markerLayer.add(new MapView.Dot("d" + i, m.x(), m.z(), 4, 0xFFE53935));
        }

        map.setLayer("markers", markerLayer);
    }

    /**
     * Production mode: the resource upgrades as one line ("43" is Efficient Resources 4 and Resource Rate 3) and the
     * emerald upgrades as a second line, read from the guild's Territories menu
     */
    private static void addProduction(List<MapView.Feature> out, TerritoryView t, double zoom) {
        GuildProfile.TerritoryDetail detail = GuildProfile.detail(t.name());
        Production resource;
        Production emerald;

        if (detail != null) {
            resource = resourceProduction(t.name(), detail);
            emerald = emeraldProduction(t.name(), detail);
        } else {
            resource = estimated(TerritoryEcon.resourceUpgrades(t.name()));
            emerald = estimated(TerritoryEcon.emeraldUpgrades(t.name()));
        }
        List<MapView.ItemText> lines = new ArrayList<>();
        double x = t.area().centerX(), z = t.area().centerZ();

        if (resource != null) {
            int color = 0xFFFFFFFF;

            if (resource.stuck()) {
                color = STUCK_TEXT;
            }

            lines.add(new MapView.ItemText("pr:" + t.name(), x, z, 0, resourceItem(t), PRODUCTION_ITEM_SCALE,
                    resource.text(), color, 0, 0));
        }

        if (emerald != null) {
            int color = 0xFF55FF55;

            if (emerald.stuck()) {
                color = STUCK_TEXT;
            }

            lines.add(new MapView.ItemText("pe:" + t.name(), x, z, 0, new ItemStack(Items.EMERALD), PRODUCTION_ITEM_SCALE,
                    emerald.text(), color, 0, 0));
        }

        float top = -(lines.size() - 1) * PRODUCTION_LINE / 2f;

        // The headquarters icon sits on the centre, so the lines move below it
        if (t.headquarters()) {
            top += PRODUCTION_LINE + 2;
        }

        for (int i = 0; i < lines.size(); i++) {
            MapView.ItemText line = lines.get(i);
            out.add(new MapView.ItemText(line.id(), x, z, top + i * PRODUCTION_LINE, line.item(), line.itemScale(),
                    line.text(), line.color(), t.area().width(), t.area().height()));
        }
    }

    /**
     * Defence mode: "DAHD MMAV" in the middle (damage, attack, health, defence, then stronger minions, multi-attack,
     * aura, volley), white when read from the guild menu and grey when inferred; hidden when it does not fit
     */
    private static void addDefence(List<MapView.Feature> out, TerritoryView t) {
        TerritoryDefence.Levels levels = TerritoryDefence.levels(t.name());

        if (levels == null) {
            return;
        }

        int color = 0xFFC8C8C8;

        if (levels.certain()) {
            color = 0xFFFFFFFF;
        }

        float top = 0;

        // The headquarters icon sits on the centre, so the code moves below it
        if (t.headquarters()) {
            top = PRODUCTION_LINE + 2;
        }

        out.add(new MapView.ItemText("df:" + t.name(), t.area().centerX(), t.area().centerZ(), top, null, 1,
                levels.code(), color, t.area().width(), t.area().height()));
    }

    /** Upgrades inferred for another guild's territory, starred when the inference is not certain */
    private static Production estimated(TerritoryEcon.Upgrades upgrades) {
        if (upgrades == null) {
            return null;
        }

        String text = upgrades.efficient() + "" + upgrades.rate();

        if (!upgrades.certain()) {
            text = "*" + text;
        }

        return new Production(text, false);
    }

    /** "10%", or "*8.5%" when the bonus is only estimated */
    public static String treasuryText(TerritoryEcon.Treasury estimate) {
        String text = new DecimalFormat("0.##").format(estimate.bonus()) + "%";

        if (!estimate.certain()) {
            text = "*" + text;
        }

        return text;
    }

    // Treasury bonuses in practice top out around this, so it is the red end of the scale
    private static final double TREASURY_RED = 20;

    /** Treasury fill by bonus: green at 0%, yellow halfway, red from 20% up */
    private static String treasuryColor(double bonus) {
        double t = Math.clamp(bonus / TREASURY_RED, 0, 1);
        int rgb = java.awt.Color.HSBtoRGB((float) ((1 - t) / 3), 0.75f, 0.95f) & 0xFFFFFF;

        return String.format("#%06X", rgb);
    }

    /** "43" for Efficient Resources 4 and Resource Rate 3, null when neither is bought */
    private static Production resourceProduction(String territory, GuildProfile.TerritoryDetail detail) {
        int efficient = detail.upgrades().getOrDefault("Efficient Resources", 0);
        int rate = detail.upgrades().getOrDefault("Resource Rate", 0);

        if (efficient <= 0 && rate <= 0) {
            return null;
        }

        long generation = 0;
        String type = null;

        for (ResourceInfo r : detail.resources()) {
            if (!"EMERALDS".equals(r.type()) && r.generation() > generation) {
                generation = r.generation();
                type = r.type();
            }
        }

        double multiplier = level(EFFICIENT_RESOURCES, efficient) * 4 / level(RATE_SECONDS, rate);
        long base = -1;

        if (type != null) {
            base = TerritoryState.baseGeneration(territory, type);
        }

        return new Production(efficient + "" + rate, stuck(generation, base, detail, multiplier, RESOURCE_BASES));
    }

    private static Production emeraldProduction(String territory, GuildProfile.TerritoryDetail detail) {
        int efficient = detail.upgrades().getOrDefault("Efficient Emeralds", 0);
        int rate = detail.upgrades().getOrDefault("Emerald Rate", 0);

        if (efficient <= 0 && rate <= 0) {
            return null;
        }

        long generation = 0;

        for (ResourceInfo r : detail.resources()) {
            if ("EMERALDS".equals(r.type())) {
                generation = r.generation();
            }
        }

        double multiplier = level(EFFICIENT_EMERALDS, efficient) * 4 / level(RATE_SECONDS, rate);
        long base = TerritoryState.baseGeneration(territory, "EMERALDS");

        return new Production(efficient + "" + rate, stuck(generation, base, detail, multiplier, EMERALD_BASES));
    }

    private static double level(double[] values, int level) {
        return values[Math.clamp(level, 0, values.length - 1)];
    }


    private static boolean stuck(long generation, long base, GuildProfile.TerritoryDetail detail, double multiplier,
                                 double[] bases) {
        if (generation <= 0 || multiplier <= 1) {
            return false;
        }

        double treasury = 1;

        if (detail.treasuryBonus() != null) {
            treasury = 1 + detail.treasuryBonus() / 100;
        }

        double raw = generation / treasury;

        if (base > 0) {
            return raw < base * (1 + multiplier) / 2;
        }

        return isBase(raw, bases) && !isBase(raw / multiplier, bases);
    }

    private static boolean isBase(double value, double[] bases) {
        for (double base : bases) {
            if (Math.abs(value - base) <= base * BASE_TOLERANCE) {
                return true;
            }
        }

        return false;
    }

    public static String usageResource() {
        return usageResource;
    }

    public static void usageResource(String type) {
        usageResource = type;
    }

    private static void updateUsage(GuildMapConfig c) {
        if (!"Usage".equals(c.colorMode)) {
            usage = Map.of();
            usageEstimated = Set.of();
            usageMax = Map.of();

            return;
        }

        Map<String, Long> next = new HashMap<>(GuildUsage.perTerritory(usageResource));
        Set<String> estimated = new HashSet<>();
        Map<String, Long> max = new HashMap<>();

        // Other guilds' upkeep from their estimated tower and production upgrades
        for (TerritoryView t : TerritoryStore.INSTANCE.resolve()) {
            if (t.prefix() == null || t.prefix().isEmpty()) {
                continue;
            }

            if (!next.containsKey(t.name())) {
                next.put(t.name(), TerritoryThroughput.upkeep(t).getOrDefault(usageResource, 0L));
                estimated.add(t.name());
            }

            max.merge(t.prefix().toLowerCase(Locale.ROOT), next.get(t.name()), Math::max);
        }

        usage = next;
        usageEstimated = estimated;
        usageMax = max;
    }

    /**
     * Usage mode: grey without upkeep in the chosen resource, otherwise pink that deepens with the amount. The scale is
     * logarithmic against the biggest user, so 200 still reads apart from nothing and 10k from 2k
     */
    private static String usageColor(TerritoryView t) {
        long used = usage.getOrDefault(t.name(), 0L);
        long max = 0;

        if (t.prefix() != null) {
            max = usageMax.getOrDefault(t.prefix().toLowerCase(Locale.ROOT), 0L);
        }

        if (used <= 0 || max <= 0) {
            return PRODUCTION_NONE;
        }

        // Linear in the share of the guild's biggest user, so 200 next to 10k reads as nearly the lightest
        float share = (float) used / max;
        int rgb;

        if (share < 0.5f) {
            rgb = UiTheme.lerpColor(USAGE_LIGHT, USAGE_MID, share * 2) & 0xFFFFFF;
        } else {
            rgb = UiTheme.lerpColor(USAGE_MID, USAGE_DARK, (share - 0.5f) * 2) & 0xFFFFFF;
        }

        return String.format("#%06X", rgb);
    }

    private static String productionColor(TerritoryView t) {
        GuildProfile.TerritoryDetail detail = GuildProfile.detail(t.name());
        Production resource;
        Production emerald;

        if (detail != null) {
            if (detail.hasAlerts()) {
                return PRODUCTION_ALERT;
            }

            resource = resourceProduction(t.name(), detail);
            emerald = emeraldProduction(t.name(), detail);
        } else {
            if (TerritoryEcon.overflowing(t)) {
                return PRODUCTION_ALERT;
            }

            resource = estimated(TerritoryEcon.resourceUpgrades(t.name()));
            emerald = estimated(TerritoryEcon.emeraldUpgrades(t.name()));
        }

        if (resource != null && resource.stuck() || emerald != null && emerald.stuck()) {
            return PRODUCTION_STUCK;
        }

        if (resource != null && emerald != null) {
            return PRODUCTION_BOTH;
        }

        if (resource != null) {
            return PRODUCTION_RESOURCE;
        }

        if (emerald != null) {
            return PRODUCTION_EMERALD;
        }

        return PRODUCTION_NONE;
    }

    private static ItemStack resourceItem(TerritoryView t) {
        List<ResourceInfo> resources = t.resources();
        GuildProfile.TerritoryDetail detail = GuildProfile.detail(t.name());

        if (detail != null && !detail.resources().isEmpty()) {
            resources = detail.resources();
        }

        String best = "CROPS";
        long most = 0;

        for (ResourceInfo r : resources) {
            if (!"EMERALDS".equals(r.type()) && r.generation() > most) {
                best = r.type();
                most = r.generation();
            }
        }

        switch (best) {
            case "ORE":
                return new ItemStack(Items.IRON_INGOT);

            case "WOOD":
                return new ItemStack(Items.OAK_LOG);

            case "FISH":
                return new ItemStack(Items.COD);

            default:
                return new ItemStack(Items.BREAD);
        }
    }

    public static void buildDynamic(MapView map, List<TerritoryView> territories, double zoom, boolean tagMode, boolean outlines) {
        if (outlines) {
            buildOutlines(map, territories);
            buildLabels(map, territories, zoom, tagMode);
        }

        buildTimers(map, territories, zoom);
    }

    private static void buildOutlines(MapView map, List<TerritoryView> territories) {
        Instant now = Instant.now();
        List<MapView.Feature> outline = new ArrayList<>(), cooldown = new ArrayList<>();

        if (cfg().showTerritories) {
            for (TerritoryView t : territories) {
                boolean cooling = cfg().showTimers && GuildWarTimers.cooldownRemaining(t, now).isPresent();
                Bounds a = t.area();
                String color = fillColors(t).getFirst();

                if (cooling) {
                    cooldown.add(new MapView.Area(t.name(), a.x1(), a.z1(), a.x2(), a.z2(), null,
                            MapView.argb(color, 1), 1.2f, 3, false));
                } else {
                    outline.add(new MapView.Area(t.name(), a.x1(), a.z1(), a.x2(), a.z2(), null,
                            MapView.argb(color, 0.95), 1, 0, false));
                }
            }
        }

        map.setLayer("outline", outline);
        map.setLayer("cooldown", cooldown);
    }

    /** Only the labels, which are all that a zoom changes */
    public static void rebuildLabels(MapView map, List<TerritoryView> territories, double zoom, boolean tagMode) {
        buildLabels(map, territories, zoom, tagMode);
    }

    private static void buildLabels(MapView map, List<TerritoryView> territories, double zoom, boolean tagMode) {
        Instant now = Instant.now();
        List<MapView.Feature> labels = new ArrayList<>();
        String idPrefix = "n";

        if (tagMode) {
            idPrefix = "g";
        }

        if (cfg().showTerritories) {
            for (TerritoryView t : territories) {
                List<String> lines = labelLines(t, zoom, tagMode, now);

                for (int i = 0; i < lines.size(); i++) {
                    labels.add(new MapView.Text(idPrefix + i + ":" + t.name(),
                            t.area().x1() + LABEL_INSET / zoom, t.area().z1() + (LABEL_INSET + i * LINE_HEIGHT) / zoom,
                            lines.get(i), 0xFFFFFFFF, true));
                }
            }
        }

        map.setLayer("labels", labels);
    }

    public static void rebuildTimers(MapView map, List<TerritoryView> territories, double zoom) {
        buildTimers(map, territories, zoom);
    }

    private static void buildTimers(MapView map, List<TerritoryView> territories, double zoom) {
        List<MapView.Feature> timers = new ArrayList<>();

        if (cfg().showTimers && cfg().showTerritories) {
            Instant now = Instant.now();

            for (TerritoryView t : territories) {
                List<MapView.Text> texts = new ArrayList<>();
                Optional<Duration> attack = GuildWarTimers.attackRemaining(t.name(), now);
                Optional<Duration> cooldown = GuildWarTimers.cooldownRemaining(t, now);

                if (attack.isPresent()) {
                    texts.add(new MapView.Text("a:" + t.name(), 0, 0, clock(attack.get()), 0xFF55FFFF, true));
                }

                if (cooldown.isPresent()) {
                    texts.add(new MapView.Text("c:" + t.name(), 0, 0, clock(cooldown.get()), 0xFFFFAA00, true));
                }

                if (texts.isEmpty()) {
                    continue;
                }

                double w = t.area().width() * zoom, h = t.area().height() * zoom;

                // Too small to show anything at all
                if (w < TIMER_MIN_PIXELS || h < TIMER_MIN_PIXELS) {
                    continue;
                }

                // In the bottom left corner while it fits, otherwise centred on the territory, spilling over its edges
                boolean corner = w >= 34 && h >= 8 + LINE_HEIGHT * texts.size();

                for (int i = 0; i < texts.size(); i++) {
                    MapView.Text text = texts.get(i);
                    double x, z;

                    if (corner) {
                        x = t.area().x1() + LABEL_INSET / zoom;
                        z = t.area().z2() - (LABEL_INSET + LINE_HEIGHT * (texts.size() - i)) / zoom;
                    } else {
                        int width = MinecraftClient.getInstance().textRenderer.getWidth(text.text());
                        x = t.area().centerX() - width / 2.0 / zoom;
                        z = t.area().centerZ() - (LINE_HEIGHT * texts.size() / 2.0 - LINE_HEIGHT * i) / zoom;
                    }

                    timers.add(new MapView.Text(text.id(), x, z, text.text(), text.color(), true));
                }
            }
        }

        map.setLayer("timers", timers);
    }

    public static String clock(Duration d) {
        return String.format("%02d:%02d", d.toMinutes(), d.toSecondsPart());
    }

    public static int colorModeIndex() {
        int i = Arrays.asList(COLOR_MODES).indexOf(cfg().colorMode);

        return Math.max(0, i);
    }

    private static String resourceColor(String type) {
        GuildMapConfig c = cfg();

        switch (type) {
            case "ORE":
                return c.colorOre;

            case "WOOD":
                return c.colorWood;

            case "FISH":
                return c.colorFish;

            case "CROPS":
                return c.colorCrops;

            default:
                return c.colorNoResource;
        }
    }

    private static String defenceColor(String level) {
        GuildMapConfig c = cfg();

        if (level == null) {
            return c.colorDefenceUnknown;
        }

        switch (level) {
            case "Very Low":
                return c.colorDefenceVeryLow;

            case "Low":
                return c.colorDefenceLow;

            case "Medium":
                return c.colorDefenceMedium;

            case "High":
                return c.colorDefenceHigh;

            case "Very High":
                return c.colorDefenceVeryHigh;

            default:
                return c.colorDefenceUnknown;
        }
    }

    /**
     * Territory colours for the active colour mode. Resource mode lists every non-emerald resource the territory
     * produces; several colours split the fill into bands
     */
    public static List<String> fillColors(TerritoryView t) {
        switch (cfg().colorMode) {
            case "Resource": {
                List<String> produced = new ArrayList<>();

                for (ResourceInfo r : t.resources()) {
                    if (r.generation() > 0 && !"EMERALDS".equals(r.type())) {
                        String color = resourceColor(r.type());

                        if (!produced.contains(color)) {
                            produced.add(color);
                        }
                    }
                }

                if (produced.isEmpty()) {
                    return List.of(cfg().colorNoResource);
                }

                return produced;
            }

            case "Defence": {
                return List.of(defenceColor(t.defences()));
            }

            case "Production": {
                return List.of(productionColor(t));
            }

            case "Usage": {
                return List.of(usageColor(t));
            }

            case "Treasury": {
                TerritoryEcon.Treasury estimate = TerritoryEcon.treasury(t.name());

                if (estimate == null) {
                    return List.of(PRODUCTION_NONE);
                }

                return List.of(treasuryColor(estimate.bonus()));
            }

            case "Importance": {
                return List.of(String.format("#%06X", TerritoryImportance.color(t) & 0xFFFFFF));
            }

            case "Throughput": {
                return List.of(String.format("#%06X", TerritoryThroughput.color(t, cfg().throughputCurve) & 0xFFFFFF));
            }

            default: {
                if (t.color() == null) {
                    return List.of("#808080");
                }

                return List.of(t.color());
            }
        }
    }
}
