package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.ThemedButton;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

// Ported from SlateUI's IconSwitch
public class IconSwitch extends Widget {
    public record Item(ItemStack icon, String tooltip, boolean enabled) {
        public Item(ItemStack icon, String tooltip) { this(icon, tooltip, true); }
    }

    private static final int CELL = 24;
    private static final int PAD = 2;

    private final List<ThemedButton> buttons = new ArrayList<>();
    private final IntConsumer onChange;
    private int selected;

    public IconSwitch(List<Item> items, int selected, IntConsumer onChange) {
        super(0, 0, PAD * 2 + items.size() * CELL, CELL + PAD * 2);
        this.onChange = onChange;

        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            int index = i;
            ThemedButton button = new ThemedButton(0, 0, CELL, CELL, Text.empty(), () -> select(index, true));
            button.setItemIcon(item.icon()).setHoverText(Text.literal(item.tooltip())).setSelectedBorderHighlight();
            button.setEnabled(item.enabled());
            buttons.add(button);
            addChild(button);
        }

        select(selected, false);
        onResize(width, height);
    }

    public int selected() {
        return selected;
    }

    /** Changes the selection with {@code notify} deciding whether the change callback runs. */
    public void select(int index, boolean notify) {
        if (index < 0 || index >= buttons.size() || !buttons.get(index).isEnabled()) {
            return;
        }

        boolean changed = index != selected;
        selected = index;
        
        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).setSelected(i == index);
        }

        if (notify && changed && onChange != null) {
            onChange.accept(index);
        }
    }

    @Override
    protected void onResize(int newWidth, int newHeight) {
        if (buttons == null) {
            return;
        }

        int cell;
        
        if (buttons.isEmpty()) {
            cell = CELL;
        } else {
            cell = Math.max(8, (newWidth - PAD * 2) / buttons.size());
        }

        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).setBounds(x + PAD + i * cell, y + PAD, cell, newHeight - PAD * 2);
        }
    }

    @Override
    protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        onResize(width, height);
        UiTheme.drawRoundedBox(ctx, ui, x, y, width, height, UiTheme.PANEL, UiTheme.BORDER);
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) { ; }
}
