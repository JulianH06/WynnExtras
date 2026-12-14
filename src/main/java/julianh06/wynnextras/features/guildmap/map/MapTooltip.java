package julianh06.wynnextras.features.guildmap.map;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.GuildWarTimers;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.utils.UI.UIUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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
            DARK_GREEN = 0xFF00AA00, DARK_RED = 0xFFAA0000;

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

        for (Resource kind : RESOURCES) {
            ResourceInfo r = t.resources().stream().filter(x -> kind.type.equals(x.type())).findFirst().orElse(null);

            if (r == null) {
                continue;
            }

            String prefix = "";

            if (!kind.symbol.isEmpty()) {
                prefix = kind.symbol + " ";
            }

            if (r.generation() != 0) {
                lines.add(new Line(new Segment(prefix + "+" + r.generation() + " " + kind.name + " per Hour", kind.color), null));
            }

            if (r.stored() >= 0 && r.limit() >= 0) {
                lines.add(new Line(new Segment(prefix + r.stored() + "/" + r.limit() + " " + kind.name + " stored", kind.color), null));
            }
        }

        lines.add(BLANK);
        lines.add(new Line(new Segment("✦ Treasury: ", GRAY),
                new Segment(orDash(t.treasury()), levelColor(t.treasury(), true))));
        lines.add(new Line(new Segment("Territory Defences: ", GRAY),
                new Segment(orDash(t.defences()), levelColor(t.defences(), false))));

        if (t.headquarters()) {
            lines.add(BLANK);
            lines.add(new Line(new Segment("Guild Headquarters", RED), null));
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

        return lines;
    }

    /** Wynntils' short format ("1d 2h 3m 4s") and its green/yellow/red age colours */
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

    /** Draws the box at the top right of the screen, faded by {@code alpha} */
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
