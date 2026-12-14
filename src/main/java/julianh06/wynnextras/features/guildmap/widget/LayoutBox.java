package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/** A port of SlateUI's HBox and VBox */
public class LayoutBox extends Widget {
    public enum Axis { HORIZONTAL, VERTICAL }
    public enum Align { START, CENTER, END, STRETCH }

    private record Entry(Widget widget, int size, float flex, int cross) {}

    private final Axis axis;
    private final List<Entry> entries = new ArrayList<>();
    private int gap;
    private int marginTop, marginRight, marginBottom, marginLeft;
    private Align align = Align.STRETCH;
    private Integer background;
    private Integer border;
    private boolean blocksInput;

    public LayoutBox(Axis axis) {
        this.axis = axis;
    }

    public static LayoutBox row() {
        return new LayoutBox(Axis.HORIZONTAL);
    }

    public static LayoutBox column() {
        return new LayoutBox(Axis.VERTICAL);
    }

    public LayoutBox gap(int gap) {
        this.gap = gap; layout();
        return this;
    }

    public LayoutBox margin(int all) {
        return margin(all, all, all, all);
    }

    public LayoutBox margin(int vertical, int horizontal) {
        return margin(vertical, horizontal, vertical, horizontal);
    }

    public LayoutBox margin(int top, int right, int bottom, int left) {
        marginTop = top; marginRight = right; marginBottom = bottom; marginLeft = left;
        layout();

        return this;
    }

    public LayoutBox align(Align align) {
        this.align = align;
        layout();

        return this;
    }

    public LayoutBox panel(int background, int border) {
        this.background = background;
        this.border = border;
        this.blocksInput = true;

        return this;
    }

    public LayoutBox add(Widget widget) {
        int widgetSize;
        
        if (axis == Axis.HORIZONTAL) {
            widgetSize = widget.getWidth();
        } else {
            widgetSize = widget.getHeight();
        }

        return add(widget, widgetSize, 0);
    }

    public LayoutBox add(Widget widget, int size, float flex) {
        int ownCross;

        if (axis == Axis.HORIZONTAL) {
            ownCross = widget.getHeight();
        } else {
            ownCross = widget.getWidth();
        }

        entries.add(new Entry(widget, size, flex, ownCross));
        addChild(widget);
        layout();
        
        return this;
    }

    /** Empty space {@code flex > 0},ported fromSlateUI's {@code spacer}) */
    public LayoutBox space(int size, float flex) {
        entries.add(new Entry(null, size, flex, 0));
        layout();

        return this;
    }

    public void clear() {
        entries.clear();
        clearChildren();
    }

    public int preferredMain() {
        int total = 0, count = 0;

        for (Entry e : entries) {
            if (e.widget != null && !e.widget.isVisible()) continue;
            total += e.size;
            count++;
        }

        total += Math.max(0, count - 1) * gap;

        int totalMargin;

        if (axis == Axis.HORIZONTAL) {
            totalMargin = marginLeft + marginRight;
        } else {
            totalMargin = marginTop + marginBottom;
        }

        return total + totalMargin;
    }

    public int preferredCross() {
        int max = 0;

        for (Entry e : entries) {
            if (e.widget == null || !e.widget.isVisible()) continue;
            max = Math.max(max, axis == Axis.HORIZONTAL ? e.widget.getHeight() : e.widget.getWidth());
        }
        
        int totalMargin;

        if (axis == Axis.HORIZONTAL) {
            totalMargin = marginTop + marginBottom;
        } else {
            totalMargin = marginLeft + marginRight;
        }

        return max + totalMargin;
    }

    public LayoutBox pack() {
        if (axis == Axis.HORIZONTAL) {
            setSize(preferredMain(), preferredCross());
        } else {
            setSize(preferredCross(), preferredMain());
        }

        layout();
        
        return this;
    }

    @Override
    protected void onResize(int newWidth, int newHeight) {
        layout();
    }

    public void layout() {
        if (entries == null) {
            // Already called from super
            return;
        }

        boolean horizontal = axis == Axis.HORIZONTAL;
        int innerX = x + marginLeft, innerY = y + marginTop;
        int innerW = width - marginLeft - marginRight, innerH = height - marginTop - marginBottom;
        int main = horizontal ? innerW : innerH;
        int cross = horizontal ? innerH : innerW;

        int fixed = 0, visible = 0;
        float flexTotal = 0;
        
        for (Entry e : entries) {
            if (e.widget != null && !e.widget.isVisible()) {
                continue;
            }

            visible++;
            if (e.flex > 0) {
                flexTotal += e.flex;
            } else {
                fixed += e.size;
            }
        }

        int free = Math.max(0, main - fixed - Math.max(0, visible - 1) * gap);
        int cursor = horizontal ? innerX : innerY;
        
        for (Entry e : entries) {
            if (e.widget != null && !e.widget.isVisible()) {
                continue;
            }

            int size = e.flex > 0 ? Math.round(free * e.flex / flexTotal) : e.size;
            
            if (e.widget != null) {
                int crossSize = align == Align.STRETCH ? cross : Math.min(e.cross, cross);
                int crossPos = switch (align) {
                    case START, STRETCH -> 0;
                    case CENTER -> (cross - crossSize) / 2;
                    case END -> cross - crossSize;
                };
            
                if (horizontal) {
                    e.widget.setBounds(cursor, innerY + crossPos, size, crossSize);
                } else {
                     e.widget.setBounds(innerX + crossPos, cursor, crossSize, size);
                }

                if (e.widget instanceof LayoutBox box) box.layout();
            }

            cursor += size + gap;
        }
    }

    @Override
    protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        if (background != null) {
            UiTheme.drawRoundedBox(ctx, ui, x, y, width, height, background, border != null ? border : background);
        }
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) { ; }

    @Override
    protected boolean onClick(int button) {
        return blocksInput;
    }

    /** Plain screen coordinates, as the shared UI scale no longer matches this scale 1 widget when input arrives */
    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        boolean handled = super.mouseScrolled(mx, my, delta);
        
        return handled || (visible && blocksInput && contains((int) mx, (int) my));
    }
}
