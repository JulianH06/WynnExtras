package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Ported from SlateUI's IconSwitch
 */
public class IconSwitch extends Widget {
    public record Item(ItemStack icon, String tooltip, boolean enabled) {
        public Item(ItemStack icon, String tooltip) {
            this(icon, tooltip, true);
        }
    }

    private static final ItemStack DISABLED_ICON = new ItemStack(Items.BARRIER);
    private static final int CELL = 24;
    private static final int PAD = 2;
    private static final float SLIDE_SPEED = 16;
    private static final float HOVER_SPEED = 13;

    private final List<Cell> cells = new ArrayList<>();
    private final IntConsumer onChange;
    private IntConsumer onCellClick;
    private int selected;
    private float slide = -1;
    private long lastFrame;

    public IconSwitch(List<Item> items, int selected, IntConsumer onChange) {
        super(0, 0, PAD * 2 + items.size() * CELL, CELL + PAD * 2);
        this.onChange = onChange;

        for (int i = 0; i < items.size(); i++) {
            Cell cell = new Cell(items.get(i), i);
            cells.add(cell);
            addChild(cell);
        }

        select(selected, false);
        onResize(width, height);
    }

    /** Runs on every click of an enabled entry, also when it is already selected */
    public IconSwitch onCellClick(IntConsumer onCellClick) {
        this.onCellClick = onCellClick;

        return this;
    }

    public int cellX(int index) {
        return x + PAD + index * cellWidth(width);
    }

    public int cellWidth() {
        return cellWidth(width);
    }

    public int hoveredIndex() {
        for (Cell cell : cells) {
            if (cell.isHovered() && cell.item.enabled()) {
                return cell.index;
            }
        }

        return -1;
    }

    public int selected() {
        return selected;
    }

    /** Changes the selection with {@code notify} deciding whether the change callback runs */
    public void select(int index, boolean notify) {
        if (index < 0 || index >= cells.size() || !cells.get(index).item.enabled()) {
            return;
        }

        boolean changed = index != selected;
        selected = index;

        if (notify && changed && onChange != null) {
            onChange.accept(index);
        }
    }

    private int cellWidth(int totalWidth) {
        if (cells.isEmpty()) {
            return CELL;
        }

        return Math.max(8, (totalWidth - PAD * 2) / cells.size());
    }

    @Override
    protected void onResize(int newWidth, int newHeight) {
        if (cells == null) {
            return;
        }

        int cell = cellWidth(newWidth);

        for (int i = 0; i < cells.size(); i++) {
            cells.get(i).setBounds(x + PAD + i * cell, y + PAD, cell, newHeight - PAD * 2);
        }
    }

    @Override
    protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        onResize(width, height);
        long now = System.nanoTime();
        float elapsed = 0;

        if (lastFrame != 0) {
            elapsed = (now - lastFrame) / 1e9f;
        }

        lastFrame = now;

        if (slide < 0) {
            slide = selected;
        } else {
            slide = UiTheme.approach(slide, selected, SLIDE_SPEED, elapsed);
        }

        UiTheme.drawRoundedBox(ctx, ui, x, y, width, height, UiTheme.withAlpha(UiTheme.PANEL, 0xE0), UiTheme.BORDER);

        if (cells.isEmpty()) {
            return;
        }

        int cell = cellWidth(width);
        int left = Math.round(x + PAD + slide * cell);
        UiTheme.drawRoundedBox(ctx, ui, left, y + PAD, cell, height - PAD * 2, UiTheme.hoverBackground(), UiTheme.TEXT);
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) { ; }

    private final class Cell extends Widget {
        private final Item item;
        private final int index;
        private float hover;
        private long lastCellFrame;

        Cell(Item item, int index) {
            super(0, 0, CELL, CELL);
            this.item = item;
            this.index = index;
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            long now = System.nanoTime();
            float elapsed = 0;

            if (lastCellFrame != 0) {
                elapsed = (now - lastCellFrame) / 1e9f;
            }

            lastCellFrame = now;
            float target = 0;

            if (isHovered() && item.enabled() && index != selected) {
                target = 1;
            }

            hover = UiTheme.approach(hover, target, HOVER_SPEED, elapsed);

            if (hover > 0.01f) {
                int tint = UiTheme.withAlpha(UiTheme.hoverBackground(), Math.round(0xFF * hover));
                int edge = UiTheme.withAlpha(UiTheme.BORDER, Math.round(0xFF * hover));
                UiTheme.drawRoundedBox(ctx, ui, x, y, width, height, tint, edge);
            }

            // Disabled entries show a barrier in place of their icon
            ItemStack icon = item.icon();

            if (!item.enabled()) {
                icon = DISABLED_ICON;
            }

            ui.drawItem(icon, x + (width - 16) / 2, y + (height - 16) / 2);

            if (isHovered()) {
                MapTooltipBox.offer(MapTooltipBox.create().text(item.tooltip()));
            }
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        @Override
        protected boolean onClick(int button) {
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !item.enabled()) {
                return false;
            }

            if (index != selected) {
                MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            }

            select(index, true);

            if (onCellClick != null) {
                onCellClick.accept(index);
            }

            return true;
        }
    }
}
