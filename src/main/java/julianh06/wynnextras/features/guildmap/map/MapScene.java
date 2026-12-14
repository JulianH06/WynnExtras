package julianh06.wynnextras.features.guildmap.map;

import julianh06.wynnextras.config.GuildMapConfig;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.guildmap.data.GuildWarTimers;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.Bounds;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.features.guildmap.widget.GuildMapIcons;
import julianh06.wynnextras.features.guildmap.widget.MapView;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Port of SlateEco's MapScene: turns territories into MapView layers */
public final class MapScene {
    private MapScene() {}

    public static final String[] COLOR_MODES = {"Guild", "Resource", "Throughput", "Defence", "Production"};
    public static final int LINE_HEIGHT = 10;
    private static final int LABEL_INSET = 4;

    public record Marker(int x, int z, String name) {}

    /** Hover state animated by the screen */
    public static final class Highlight {
        public String name;
        public double level;
    }

    private static GuildMapConfig cfg() {
        return WynnExtrasConfig.INSTANCE.guildMap;
    }

    /** True when guild tags (instead of names) are shown; {@code flip} is the Ctrl override */
    public static boolean tagMode(boolean flip) {
        return cfg().labelTags ^ flip;
    }

    private static TextRenderer font() {
        return MinecraftClient.getInstance().textRenderer;
    }

    /** Greedy word wrap; over-long words are broken, overflow is cut with an ellipsis */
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

    public static void build(MapView map, List<MapTiles.Tile> tiles, List<TerritoryView> territories, double zoom,
                             boolean tagMode, List<Marker> markers, Highlight highlight) {
        GuildMapConfig c = cfg();
        boolean show = c.showTerritories;

        List<MapView.Feature> tileLayer = new ArrayList<>();

        if (c.showTiles) {
            for (MapTiles.Tile tile : tiles) {
                tileLayer.add(new MapView.Tile(tile.name(), tile.texture(), tile.x(), tile.z(), tile.width(), tile.height(), c.tileOpacity));
            }
        }

        map.setLayer("tiles", tileLayer);

        List<MapView.Feature> fill = new ArrayList<>();

        if (show) {
            for (TerritoryView t : territories) {
                List<String> colors = fillColors(t);
                double alpha = c.territoryOpacity;

                if ("No owner".equals(t.guild()) && colors.size() == 1 && "Guild".equals(c.colorMode)) {
                    alpha = c.territoryOpacity * 0.4;
                }

                int[] fills = new int[colors.size()];

                for (int i = 0; i < fills.length; i++) {
                    fills[i] = MapView.argb(colors.get(i), alpha);
                }

                Bounds a = t.area();
                fill.add(new MapView.Area(t.name(), a.x1(), a.z1(), a.x2(), a.z2(), fills, 0, 0, 0, true));
            }
        }

        map.setLayer("fill", fill);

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

    /** Just the layers that change with time, as SlateEco's BuildDynamic */
    public static void buildDynamic(MapView map, List<TerritoryView> territories, double zoom, boolean tagMode, boolean outlines) {
        if (outlines) {
            buildOutlines(map, territories);
            buildLabels(map, territories, zoom, tagMode);
        }

        buildTimers(map, territories, zoom);
    }

    /** Solid outlines for ordinary territories, dotted ones while a capture cooldown is running */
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

    /** Attack countdowns and capture cooldowns at the bottom left of each territory, when they fit */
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

                if (w < 34 || h < 8 + LINE_HEIGHT * texts.size()) {
                    continue;
                }

                for (int i = 0; i < texts.size(); i++) {
                    MapView.Text text = texts.get(i);
                    timers.add(new MapView.Text(text.id(), t.area().x1() + LABEL_INSET / zoom,
                            t.area().z2() - (LABEL_INSET + LINE_HEIGHT * (texts.size() - i)) / zoom,
                            text.text(), text.color(), true));
                }
            }
        }

        map.setLayer("timers", timers);
    }

    /** mm:ss, the format Wynntils uses for attack timers */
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

            default: {
                // Throughput and Production are not implemented yet and fall back to guild colours
                if (t.color() == null) {
                    return List.of("#808080");
                }

                return List.of(t.color());
            }
        }
    }
}
