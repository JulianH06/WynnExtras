package julianh06.wynnextras.features.guildmap.map;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.widget.UsagePanel;
import julianh06.wynnextras.features.guildmap.data.GuildProfile;
import julianh06.wynnextras.features.guildmap.data.GuildWarTimers;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.utils.UI.UIUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.text.DecimalFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Port of SlateEco's MapTooltip
 */
public final class MapTooltip {
    public static final int WIDTH = 200;
    public static final int SCREEN_OFFSET_X = 260;
    public static final int SCREEN_OFFSET_Y = 50;
    public static final float FADE_SECONDS = 0.14f;

    private static final int WHITE = 0xFFFFFFFF, MAGENTA = 0xFFFF55FF, GRAY = 0xFFAAAAAA, RED = 0xFFFF5555,
            GREEN = 0xFF55FF55, GOLD = 0xFFFFAA00, AQUA = 0xFF55FFFF, YELLOW = 0xFFFFFF55,
            DARK_GREEN = 0xFF00AA00, DARK_RED = 0xFFAA0000, DARK_GRAY = 0xFF777777;
    private static final int MAX_LINES = 40;

    public record Segment(String text, int color) {}

    public record Line(Segment left, Segment right) {}

    private record Resource(String type, String name, String symbol, int color) {}

    private static final Resource[] RESOURCES = {
            new Resource("EMERALDS", "Emeralds", "", GREEN),
            new Resource("ORE", "Ore", "Ⓑ", WHITE),
            new Resource("WOOD", "Wood", "Ⓒ", GOLD),
            new Resource("FISH", "Fish", "Ⓚ", AQUA),
            new Resource("CROPS", "Crops", "Ⓙ", YELLOW),
    };


    private static final Line BLANK = new Line(new Segment("", WHITE), null);

    private MapTooltip() {}

    private static int levelColor(String level, boolean treasury) {
        if (level == null) {
            return WHITE;
        }

        switch (level) {
            case "Very Low":
                return DARK_GREEN;

            case "Low":
                return GREEN;

            case "Medium":
                return YELLOW;

            case "High":
                return RED;

            case "Very High":
                if (treasury) {
                    return AQUA;
                }

                return DARK_RED;

            default:
                return WHITE;
        }
    }

    private static String orDash(String value) {
        if (value == null) {
            return "-";
        }

        return value;
    }

    public static List<Line> build(TerritoryView t) {
        List<Line> lines = new ArrayList<>();
        String guild = t.guild();

        if (t.prefix() != null && !t.prefix().isEmpty()) {
            guild = t.guild() + " [" + t.prefix() + "]";
        }

        lines.add(new Line(new Segment(guild, MAGENTA), null));
        lines.add(BLANK);

        GuildProfile.TerritoryDetail detail = GuildProfile.detail(t.name());
        List<ResourceInfo> known = t.resources();

        if (detail != null && GuildProfile.owns(t) && !detail.resources().isEmpty()) {
            known = detail.resources();
        }

        boolean storageKnown = false;
        long sharedLimit = -1;

        for (ResourceInfo r : known) {
            if (r.stored() >= 0 && r.limit() >= 0) {
                storageKnown = true;

                if (!r.type().equals("EMERALDS")) {
                    sharedLimit = Math.max(sharedLimit, r.limit());
                }
            }
        }

        for (Resource kind : RESOURCES) {
            ResourceInfo r = known.stream().filter(x -> kind.type.equals(x.type())).findFirst().orElse(null);

            if (r == null && !storageKnown) {
                continue;
            }

            String prefix = "";

            if (!kind.symbol.isEmpty()) {
                prefix = kind.symbol + " ";
            }

            if (r != null && r.generation() != 0) {
                lines.add(new Line(new Segment(prefix + "+" + r.generation() + " " + kind.name + " per Hour", kind.color), null));
            }

            long stored = -1, limit = -1;

            if (r != null && r.stored() >= 0 && r.limit() >= 0) {
                stored = r.stored();
                limit = r.limit();
            } else if (storageKnown) {
                stored = 0;

                if (!kind.type.equals("EMERALDS")) {
                    limit = sharedLimit;
                }
            }

            if (stored < 0) {
                continue;
            }

            String amount = String.valueOf(stored);

            if (limit >= 0) {
                amount = stored + "/" + limit;
            }

            // Grey out empty res
            int color = kind.color;

            if (stored == 0) {
                color = DARK_GRAY;
            }

            lines.add(new Line(new Segment(prefix + amount + " " + kind.name + " stored", color), null));
        }

        lines.add(BLANK);
        String treasury = orDash(t.treasury());
        TerritoryEcon.Treasury estimate = TerritoryEcon.treasury(t.name());

        // The guild menu's exact bonus is listed further down for own territories; others get the estimate here
        if (detail == null && estimate != null) {
            treasury = treasury + " (" + MapScene.treasuryText(estimate) + ")";
        }

        lines.add(new Line(new Segment("✦ Treasury: ", GRAY),
                new Segment(treasury, levelColor(t.treasury(), true))));
        lines.add(BLANK);
        lines.add(new Line(new Segment("Territory Defences: ", GRAY),
                new Segment(orDash(t.defences()), levelColor(t.defences(), false))));
        TerritoryDefence.Stats tower = TerritoryDefence.stats(t.name());
        TerritoryDefence.Levels towerLevels = TerritoryDefence.levels(t.name());

        if (tower != null && towerLevels != null) {
            String estimated = "";

            // Other guilds' towers are worked out from their defence level and storage
            if (!towerLevels.certain()) {
                estimated = " (est.)";
            }

            lines.add(new Line(new Segment("DPS ", GRAY), new Segment(UsagePanel.compact(Math.round(tower.dpsLow())) + " - "
                    + UsagePanel.compact(Math.round(tower.dpsHigh())) + estimated, WHITE)));
            lines.add(new Line(new Segment("EHP ", GRAY), new Segment(UsagePanel.compact(Math.round(tower.ehp())) + estimated, WHITE)));
        }

        if (t.headquarters()) {
            lines.add(BLANK);
            lines.add(new Line(new Segment("Guild Headquarters", RED), null));
        }

        long throughput = TerritoryThroughput.of(t.name());

        if (throughput > 0) {
            lines.add(BLANK);
            lines.add(new Line(new Segment("Throughput ", GRAY), new Segment(TerritoryThroughput.rate(throughput), WHITE)));
            long foreignFlow = TerritoryThroughput.foreignOf(t.name());

            if (foreignFlow > 0) {
                lines.add(new Line(new Segment("  from other guilds ", GRAY),
                        new Segment(TerritoryThroughput.rate(foreignFlow), 0xFF55FF55)));
            }
        }

        lines.add(BLANK);
        Instant now = Instant.now();

        if (t.acquired() == null) {
            lines.add(new Line(new Segment("Time Held: ", GRAY), new Segment("-", WHITE)));
        } else {
            lines.add(held(Duration.between(t.acquired(), now)));
        }

        Optional<Duration> attack = GuildWarTimers.attackRemaining(t.name(), now);
        Optional<Duration> cooldown = GuildWarTimers.cooldownRemaining(t, now);

        if (attack.isPresent()) {
            lines.add(new Line(new Segment("Attack in: ", GRAY), new Segment(MapScene.clock(attack.get()), AQUA)));
        }

        if (cooldown.isPresent()) {
            lines.add(new Line(new Segment("Cooldown: ", GRAY), new Segment(MapScene.clock(cooldown.get()), GOLD)));
        }

        if (detail != null) {
            addDetail(lines, detail);
        }

        if (lines.size() > MAX_LINES) {
            return new ArrayList<>(lines.subList(0, MAX_LINES));
        }

        return lines;
    }

    /** Treasury bonus, alerts and upgrades from the guild's Territories menu */
    private static void addDetail(List<Line> lines, GuildProfile.TerritoryDetail d) {
        lines.add(BLANK);

        if (d.treasuryBonus() != null) {
            lines.add(new Line(new Segment("✦ Treasury Bonus: ", MAGENTA),
                    new Segment(new DecimalFormat("0.##").format(d.treasuryBonus()) + "%", WHITE)));
        }

        if (d.hasAlerts()) {
            lines.add(new Line(new Segment("Alerts:", RED), null));

            if (d.alerts().isEmpty()) {
                lines.add(new Line(new Segment("- ", RED), new Segment("Check the guild menu", GRAY)));
            }

            for (GuildProfile.TerritoryAlert alert : d.alerts()) {
                lines.add(new Line(new Segment("- ", RED), new Segment(alert.title(), GRAY)));

                for (String part : wrap(alert.description(), 32)) {
                    lines.add(new Line(new Segment("  " + part, DARK_GRAY), null));
                }
            }
        }

        // Only upgrades that are actually bought
        boolean header = false;

        for (Map.Entry<String, Integer> upgrade : d.upgrades().entrySet()) {
            if (upgrade.getValue() <= 0) {
                continue;
            }

            if (!header) {
                lines.add(new Line(new Segment("Upgrades:", MAGENTA), null));
                header = true;
            }

            lines.add(new Line(new Segment("- ", MAGENTA),
                    new Segment(upgrade.getKey() + " [Lv. " + upgrade.getValue() + "]", GRAY)));
        }

        lines.add(new Line(new Segment("Guild menu read " + ago(Duration.between(d.readAt(), Instant.now())), DARK_GRAY), null));
    }

    private static String ago(Duration age) {
        if (age.compareTo(Duration.ofSeconds(45)) < 0) {
            return "just now";
        }

        if (age.compareTo(Duration.ofHours(1)) < 0) {
            return Math.max(1, age.toMinutes()) + "m ago";
        }

        return age.toHours() + "h ago";
    }

    private static List<String> wrap(String text, int width) {
        List<String> result = new ArrayList<>();
        StringBuilder line = new StringBuilder();

        for (String word : text.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }

            if (!line.isEmpty() && line.length() + 1 + word.length() > width) {
                result.add(line.toString());
                line.setLength(0);
            }

            if (!line.isEmpty()) {
                line.append(' ');
            }

            line.append(word);
        }

        if (!line.isEmpty()) {
            result.add(line.toString());
        }

        return result;
    }

    private static Line held(Duration span) {
        if (span.isNegative()) {
            span = Duration.ZERO;
        }

        StringBuilder sb = new StringBuilder();

        if (span.toDaysPart() > 0) {
            sb.append(span.toDaysPart()).append("d ");
        }

        if (span.toHoursPart() > 0) {
            sb.append(span.toHoursPart()).append("h ");
        }

        if (span.toMinutesPart() > 0) {
            sb.append(span.toMinutesPart()).append("m ");
        }

        if (span.toSecondsPart() > 0) {
            sb.append(span.toSecondsPart()).append("s ");
        }

        String text = "0s";

        if (!sb.isEmpty()) {
            text = sb.toString().trim();
        }

        int color;

        if (span.compareTo(Duration.ofHours(1)) < 0) {
            color = GREEN;
        } else if (span.compareTo(Duration.ofDays(1)) < 0) {
            color = YELLOW;
        } else {
            color = RED;
        }

        return new Line(new Segment("Time Held: ", GRAY), new Segment(text, color));
    }

    public static void render(DrawContext ctx, UIUtils ui, String name, List<Line> lines, int screenWidth, float alpha) {
        if (alpha <= 0.01f || lines.isEmpty()) {
            return;
        }

        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        int left = Math.max(4, screenWidth - SCREEN_OFFSET_X), top = SCREEN_OFFSET_Y;
        int height = 8 + lines.size() * 10 + 6 + 15 + 8;
        int a = Math.round(alpha * 255);

        UiTheme.drawRoundedBox(ctx, ui, left, top, WIDTH, height,
                UiTheme.withAlpha(UiTheme.PANEL, Math.round(0xF0 * alpha)), UiTheme.withAlpha(UiTheme.BORDER, a));

        int y = top + 8;

        for (Line line : lines) {
            int x = left + 8;

            if (line.left() != null) {
                ui.drawText(font, line.left().text(), x, y, fade(line.left().color(), alpha), true);
                x += font.getWidth(line.left().text());
            }

            if (line.right() != null) {
                ui.drawText(font, line.right().text(), x, y, fade(line.right().color(), alpha), true);
            }

            y += 10;
        }

        y += 6;
        int boxWidth = Math.min(WIDTH - 16, font.getWidth(name) + 12);
        UiTheme.drawCompactRoundedBox(ctx, ui, left + 8, y, boxWidth, 15,
                UiTheme.withAlpha(UiTheme.SURFACE, a), UiTheme.withAlpha(UiTheme.BORDER, a));
        ui.drawText(font, name, left + 14, y + 4, fade(WHITE, alpha), true);
    }

    private static int fade(int argb, float alpha) {
        // Text below ~4 alpha is drawn opaque by the font renderer, so it is clamped above that
        return Math.max(5, Math.round((argb >>> 24) * alpha)) << 24 | argb & 0xFFFFFF;
    }
}
