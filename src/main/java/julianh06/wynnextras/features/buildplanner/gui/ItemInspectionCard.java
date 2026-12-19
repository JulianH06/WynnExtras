package julianh06.wynnextras.features.buildplanner.gui;

import julianh06.wynnextras.features.buildplanner.data.ItemInspection;
import julianh06.wynnextras.features.buildplanner.data.WynnItem;
import julianh06.wynnextras.utils.UI.SmoothScroll;
import julianh06.wynnextras.utils.UI.UIUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

final class ItemInspectionCard {
    private static final int WHITE = UiTheme.TEXT;
    private static final int[] ELEMENT_COLORS = {0xFF00AA00, 0xFFFFFF55, 0xFF55FFFF, 0xFFFF5555, 0xFFFFFFFF};
    private static final String[] SYMBOLS = {"\u2724", "\u2726", "\u2749", "\u2739", "\u274B"};

    private ItemInspectionCard() {}

    static int render(GuiGraphicsExtractor context, Font font, WynnItem item, String powders,
            int screenWidth, int screenHeight, int rarityColor, SmoothScroll scroll, float delta, IconDrawer icon) {
        UIUtils ui = new UIUtils(context, 1.0, 0, 0);
        int width = Math.min(270, screenWidth - 24);
        int contentWidth = Math.max(1, width - 26);
        List<Line> lines = layout(font, ItemInspection.rows(item, powders), contentWidth, rarityColor);
        List<FormattedCharSequence> title = font.split(Component.literal(item.displayName())
                .withStyle(ChatFormatting.UNDERLINE), Math.max(1, (int) ((width - 26) / 1.25F)));
        int titleHeight = title.size() * 13;
        int headerHeight = titleHeight + 82;
        int contentHeight = lines.stream().mapToInt(Line::height).sum();
        int height = Math.min(screenHeight - 24, headerHeight + contentHeight + 14);
        int left = (screenWidth - width) / 2;
        int top = (screenHeight - height) / 2;
        int viewport = Math.max(1, height - headerHeight - 10);
        int maxScroll = Math.max(0, contentHeight - viewport);
        scroll.clamp(0, maxScroll);
        int offset = Math.round(scroll.update(delta));

        ui.fill(0, 0, screenWidth, screenHeight, 0xA0000000);
        UiTheme.drawRoundedBox(context, ui, left, top, width, height, UiTheme.SURFACE, UiTheme.BORDER);
        ui.pushMatrix();
        ui.translate(left + width / 2.0F, top + 13);
        ui.scale(1.25F, 1.25F);
        for (int i = 0; i < title.size(); i++) {
            FormattedCharSequence line = title.get(i);
            ui.drawText(font, line, -font.width(line) / 2, i * 10, rarityColor, false);
        }
        ui.popMatrix();
        int centerY = top + titleHeight + 43;
        for (int radius = 28; radius >= 4; radius -= 4) {
            int color = UiTheme.lerpColor(UiTheme.SURFACE, rarityColor, (28 - radius) / 48.0F);
            circle(ui, left + width / 2, centerY, radius, color);
        }
        icon.draw(left + width / 2 - 18, centerY - 18, 36);

        ui.enableScissor(left + 2, top + headerHeight, left + width - 2, top + height - 8);
        try {
            int y = top + headerHeight - offset;
            for (Line line : lines) {
                ui.drawText(font, line.left(), left + 13, y, WHITE, false);
                if (line.right() != null) {
                    ui.drawText(font, line.right(), left + width - 13 - line.rightWidth(), y, WHITE, false);
                }
                y += line.height();
            }
        } finally {
            ui.disableScissor();
        }
        if (maxScroll > 0) {
            int trackTop = top + headerHeight;
            int thumbHeight = Math.max(10, viewport * viewport / contentHeight);
            int thumbY = trackTop + Math.round(offset / (float) maxScroll * (viewport - thumbHeight));
            ui.fill(left + width - 5, trackTop, left + width - 3, trackTop + viewport, UiTheme.BORDER);
            ui.fill(left + width - 5, thumbY, left + width - 3, thumbY + thumbHeight, rarityColor);
        }
        return maxScroll;
    }

    private static List<Line> layout(Font font, List<ItemInspection.Row> rows, int width, int rarityColor) {
        return layout(font, rows, width, rarityColor, false);
    }

    private static List<Line> layout(Font font, List<ItemInspection.Row> rows, int width, int rarityColor,
            boolean rangeColumns) {
        List<Line> lines = new ArrayList<>();
        for (ItemInspection.Row row : rows) {
            if (row.kind() == ItemInspection.Kind.GAP) {
                lines.add(new Line(Component.empty().getVisualOrderText(), null, 0, 9));
                continue;
            }
            int color = switch (row.kind()) {
                case RARITY -> rarityColor;
                case RESTRICTION -> 0xFFFF5555;
                case MAJOR -> 0xFF55FFFF;
                case WARNING -> 0xFFFFAA00;
                case NOTE -> 0xFFAAAAAA;
                default -> WHITE;
            };
            MutableComponent label = Component.empty();
            if (row.element() >= 0) {
                int space = row.label().indexOf(' ');
                label.append(Component.literal(SYMBOLS[row.element()] + " " + row.label().substring(0, space))
                        .withColor(ELEMENT_COLORS[row.element()]));
                label.append(Component.literal(row.label().substring(space)).withColor(WHITE));
            } else {
                label.append(Component.literal(row.label()).withColor(color));
            }
            if (row.kind() == ItemInspection.Kind.LORE) {
                label.withStyle(ChatFormatting.ITALIC);
            }
            if (row.kind() == ItemInspection.Kind.SKILL || row.kind() == ItemInspection.Kind.INFO) {
                label.withStyle(ChatFormatting.BOLD);
            }
            if (!row.value().isEmpty()) {
                label.append(Component.literal(": ").withColor(WHITE));
                int valueColor = row.kind() == ItemInspection.Kind.SKILL || row.kind() == ItemInspection.Kind.IDENTIFICATION
                        || row.kind() == ItemInspection.Kind.MODIFIER
                        ? row.beneficial() ? 0xFF00FF40 : 0xFFFF5555 : WHITE;
                Component value = Component.literal(row.value()).withColor(valueColor);
                if (row.kind() == ItemInspection.Kind.IDENTIFICATION) {
                    if (rangeColumns) {
                        String[] bounds = row.value().replace("+", "").split(" to ", 2);
                        Component minimum = Component.literal(bounds[0]).withColor(valueColor);
                        Component maximum = Component.literal(bounds[bounds.length - 1]).withColor(valueColor);
                        int minimumWidth = font.width(minimum);
                        int maximumWidth = font.width(maximum);
                        int middleWidth = width - 2 * Math.max(minimumWidth, maximumWidth) - 12;
                        if (middleWidth >= 45) {
                            List<FormattedCharSequence> middle = font.split(label, middleWidth);
                            for (int i = 0; i < middle.size(); i++) {
                                lines.add(new Line(i == 0 ? minimum.getVisualOrderText() : Component.empty().getVisualOrderText(),
                                        i == 0 ? maximum.getVisualOrderText() : null, maximumWidth, 13,
                                        middle.get(i), font.width(middle.get(i))));
                            }
                            continue;
                        }
                    }
                    int valueWidth = font.width(value);
                    int available = width - valueWidth - 8;
                    if (available >= 50) {
                        List<FormattedCharSequence> wrapped = font.split(label, available);
                        for (int i = 0; i < wrapped.size(); i++) {
                            lines.add(new Line(wrapped.get(i), i == 0 ? value.getVisualOrderText() : null, valueWidth, 13));
                        }
                    } else {
                        append(lines, font, label, width);
                        append(lines, font, value, width);
                    }
                    continue;
                }
                label.append(value);
            }
            append(lines, font, label, width);
        }
        return lines;
    }

    private static void append(List<Line> lines, Font font, Component text, int width) {
        for (FormattedCharSequence line : font.split(text, width)) {
            lines.add(new Line(line, null, 0, 13));
        }
    }

    private static void circle(UIUtils ui, int centerX, int centerY, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.sqrt(radius * radius - dy * dy);
            ui.fill(centerX - dx, centerY + dy, centerX + dx + 1, centerY + dy + 1, color);
        }
    }

    static Embedded embedded(Font font, Component title, List<ItemInspection.Row> rows, int width,
            int color, boolean icon) {
        List<FormattedCharSequence> titles = font.split(title.copy().withStyle(ChatFormatting.UNDERLINE), width - 24);
        List<Line> lines = layout(font, rows, width - 24, color, true);
        int header = 12 + titles.size() * 13 + (icon ? 54 : 9);
        return new Embedded(width, header + lines.stream().mapToInt(Line::height).sum() + 12,
                titles, lines, color, header, icon);
    }

    static final class Embedded {
        private final int width;
        private final int height;
        private final List<FormattedCharSequence> titles;
        private final List<Line> lines;
        private final int color;
        private final int header;
        private final boolean icon;

        private Embedded(int width, int height, List<FormattedCharSequence> titles, List<Line> lines,
                int color, int header, boolean icon) {
            this.width = width;
            this.height = height;
            this.titles = titles;
            this.lines = lines;
            this.color = color;
            this.header = header;
            this.icon = icon;
        }

        int height() { return height; }

        void render(GuiGraphicsExtractor context, Font font, int x, int y, IconDrawer drawer) {
            UIUtils ui = new UIUtils(context, 1.0, 0, 0);
            UiTheme.drawRoundedBox(context, ui, x + 2, y + 2, width, height, UiTheme.SHADOW, UiTheme.SHADOW);
            UiTheme.drawRoundedBox(context, ui, x, y, width, height, UiTheme.SURFACE, UiTheme.BORDER);
            for (int i = 0; i < titles.size(); i++) {
                ui.drawText(font, titles.get(i), icon ? x + (width - font.width(titles.get(i))) / 2 : x + 12,
                        y + 12 + i * 13, color, false);
            }
            if (icon) {
                int centerY = y + 12 + titles.size() * 13 + 25;
                for (int radius = 22; radius >= 4; radius -= 3) {
                    circle(ui, x + width / 2, centerY, radius,
                            UiTheme.lerpColor(UiTheme.SURFACE, color, (22 - radius) / 44.0F));
                }
                drawer.draw(x + width / 2 - 15, centerY - 15, 30);
            }
            int lineY = y + header;
            for (Line line : lines) {
                ui.drawText(font, line.left(), x + 12, lineY, WHITE, false);
                if (line.right() != null) {
                    ui.drawText(font, line.right(), x + width - 12 - line.rightWidth(), lineY, WHITE, false);
                }
                if (line.center() != null) {
                    ui.drawText(font, line.center(), x + (width - line.centerWidth()) / 2, lineY, WHITE, false);
                }
                lineY += line.height();
            }
        }
    }

    @FunctionalInterface
    interface IconDrawer {
        void draw(int x, int y, int size);
    }

    private record Line(FormattedCharSequence left, FormattedCharSequence right, int rightWidth, int height, FormattedCharSequence center, int centerWidth) {
        private Line(FormattedCharSequence left, FormattedCharSequence right, int rightWidth, int height) {
            this(left, right, rightWidth, height, null, 0);
        }
    }
}
