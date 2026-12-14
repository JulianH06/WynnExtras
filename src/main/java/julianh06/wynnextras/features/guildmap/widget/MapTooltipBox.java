package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.UI.UIUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public final class MapTooltipBox {
    public sealed interface Part permits TextPart, ItemPart, IconPart {}

    public record TextPart(Text text) implements Part {}

    public record ItemPart(ItemStack stack) implements Part {}

    /** A texture drawn at {@code width} x {@code height} GUI pixels, the whole texture scaled to fit */
    public record IconPart(Identifier texture, int width, int height) implements Part {}

    private static final int PADDING = 5;
    private static final int GAP = 2;
    private static final int LINE_GAP = 1;
    private static final int TEXT_HEIGHT = 9;
    private static final int ITEM_SIZE = 16;
    private static final int CURSOR_OFFSET = 12;
    private static final int SCREEN_MARGIN = 4;

    private static MapTooltipBox pending;

    private final List<List<Part>> lines = new ArrayList<>();

    public static MapTooltipBox create() {
        return new MapTooltipBox();
    }

    public static MapTooltipBox of(List<Text> textLines) {
        MapTooltipBox box = new MapTooltipBox();

        for (Text line : textLines) {
            box.line().text(line);
        }

        return box;
    }

    public MapTooltipBox line() {
        lines.add(new ArrayList<>());

        return this;
    }

    public MapTooltipBox text(String text) {
        return text(Text.literal(text));
    }

    public MapTooltipBox text(Text text) {
        current().add(new TextPart(text));

        return this;
    }

    public MapTooltipBox item(ItemStack stack) {
        current().add(new ItemPart(stack));

        return this;
    }

    public MapTooltipBox icon(Identifier texture, int width, int height) {
        current().add(new IconPart(texture, width, height));

        return this;
    }

    public boolean isEmpty() {
        for (List<Part> line : lines) {
            if (!line.isEmpty()) {
                return false;
            }
        }

        return true;
    }

    private List<Part> current() {
        if (lines.isEmpty()) {
            line();
        }

        return lines.getLast();
    }

    public static void offer(MapTooltipBox tooltip) {
        pending = tooltip;
    }

    public static MapTooltipBox take() {
        MapTooltipBox tooltip = pending;
        pending = null;

        return tooltip;
    }

    // Layout
    private static int partWidth(Part part, TextRenderer font) {
        switch (part) {
            case TextPart t -> {
                return font.getWidth(t.text());
            }

            case ItemPart i -> {
                return ITEM_SIZE;
            }

            case IconPart i -> {
                return i.width();
            }
        }
    }

    private static int partHeight(Part part) {
        switch (part) {
            case TextPart t -> {
                return TEXT_HEIGHT;
            }

            case ItemPart i -> {
                return ITEM_SIZE;
            }

            case IconPart i -> {
                return i.height();
            }
        }
    }

    private static int lineWidth(List<Part> line, TextRenderer font) {
        int width = 0;

        for (int i = 0; i < line.size(); i++) {
            if (i > 0) {
                width += GAP;
            }

            width += partWidth(line.get(i), font);
        }

        return width;
    }

    private static int lineHeight(List<Part> line) {
        int height = TEXT_HEIGHT;

        for (Part part : line) {
            height = Math.max(height, partHeight(part));
        }

        return height;
    }

    // Drawing
    public void render(DrawContext ctx, UIUtils ui, int mouseX, int mouseY, int screenWidth, int screenHeight) {
        if (isEmpty()) {
            return;
        }

        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        int contentWidth = 0, contentHeight = 0;

        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                contentHeight += LINE_GAP;
            }

            contentWidth = Math.max(contentWidth, lineWidth(lines.get(i), font));
            contentHeight += lineHeight(lines.get(i));
        }

        int boxWidth = contentWidth + PADDING * 2, boxHeight = contentHeight + PADDING * 2;
        int left = mouseX + CURSOR_OFFSET, top = mouseY - CURSOR_OFFSET;

        if (left + boxWidth > screenWidth - SCREEN_MARGIN) {
            left = mouseX - CURSOR_OFFSET - boxWidth;
        }

        left = Math.clamp(left, SCREEN_MARGIN, Math.max(SCREEN_MARGIN, screenWidth - SCREEN_MARGIN - boxWidth));
        top = Math.clamp(top, SCREEN_MARGIN, Math.max(SCREEN_MARGIN, screenHeight - SCREEN_MARGIN - boxHeight));

        ctx.createNewRootLayer();
        UiTheme.drawRoundedBox(ctx, ui, left, top, boxWidth, boxHeight,
                UiTheme.withAlpha(UiTheme.PANEL, 0xF0), UiTheme.BORDER);

        int y = top + PADDING;

        for (List<Part> line : lines) {
            int height = lineHeight(line);
            int x = left + PADDING;

            for (Part part : line) {
                drawPart(ctx, ui, font, part, x, y + (height - partHeight(part)) / 2);
                x += partWidth(part, font) + GAP;
            }

            y += height + LINE_GAP;
        }
    }

    private static void drawPart(DrawContext ctx, UIUtils ui, TextRenderer font, Part part, int x, int y) {
        switch (part) {
            case TextPart t -> {
                ui.drawText(font, t.text(), x, y + 1, UiTheme.TEXT, true);
            }

            case ItemPart i -> {
                ui.drawItem(i.stack(), x, y);
            }

            case IconPart i -> {
                ui.drawTexture(RenderPipelines.GUI_TEXTURED, i.texture(), x, y, 0, 0,
                        i.width(), i.height(), i.width(), i.height(), i.width(), i.height());
            }
        }
    }
}
