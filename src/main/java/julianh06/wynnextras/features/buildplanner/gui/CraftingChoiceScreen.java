package julianh06.wynnextras.features.buildplanner.gui;

import julianh06.wynnextras.utils.InputUtils;
import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.features.buildplanner.PlannerLog;
import julianh06.wynnextras.features.buildplanner.data.CraftedItemCodec.Ingredient;
import julianh06.wynnextras.utils.UI.SmoothScroll;
import julianh06.wynnextras.utils.UI.TextInputWidget;
import julianh06.wynnextras.utils.colors.CustomColor;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class CraftingChoiceScreen extends PlannerScreen {
    private static final int MAX_WIDTH = 780;
    private static final int MAX_HEIGHT = 490;
    private static final int HORIZONTAL_MARGIN = 80;
    private static final int VERTICAL_MARGIN = 70;
    private static final int PADDING = 20;
    private static final int SEARCH_TOP = 14;
    private static final int SEARCH_HEIGHT = 32;
    private static final int LIST_TOP = 55;
    private static final int TABBED_LIST_TOP = 91;
    private static final int LIST_BOTTOM = 60;
    private static final int BUTTON_HEIGHT = 34;
    private static final int ROW_HEIGHT = 38;
    private static final float TEXT_SCALE = 1.5F;
    private final Screen parent;
    private final List<Choice> choices;
    private final Consumer<Choice> select;
    private final boolean showTooltips;
    private final boolean showGroupTabs;
    private final Runnable remove;
    private final SmoothScroll scroll = new SmoothScroll();
    private final Map<Integer, ItemStack> ingredientIcons = new HashMap<>();
    private final List<GroupButton> groupButtons = new java.util.ArrayList<>();
    private String query = "";
    private String selectedGroup = "";
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private TextInputWidget search;
    private PlannerPickerList<Choice> list;

    CraftingChoiceScreen(Screen parent, String title, List<Choice> choices, Consumer<Choice> select) {
        this(parent, title, choices, select, true);
    }

    CraftingChoiceScreen(Screen parent, String title, List<Choice> choices,
            Consumer<Choice> select, boolean showTooltips) {
        this(parent, title, choices, select, showTooltips, false, null);
    }

    CraftingChoiceScreen(Screen parent, String title, List<Choice> choices,
            Consumer<Choice> select, boolean showTooltips, boolean showGroupTabs) {
        this(parent, title, choices, select, showTooltips, showGroupTabs, null);
    }

    CraftingChoiceScreen(Screen parent, String title, List<Choice> choices,
            Consumer<Choice> select, Runnable remove) {
        this(parent, title, choices, select, true, false, remove);
    }

    private CraftingChoiceScreen(Screen parent, String title, List<Choice> choices,
            Consumer<Choice> select, boolean showTooltips, boolean showGroupTabs, Runnable remove) {
        super(Component.literal(title));
        this.parent = parent;
        this.choices = List.copyOf(choices);
        this.select = select;
        this.showTooltips = showTooltips;
        this.showGroupTabs = showGroupTabs;
        this.remove = remove;
    }

    @Override
    protected int getMinLogicalWidth() {
        return parent instanceof CrafterScreen ? (int) Math.round(1400 * scaleFactor) : super.getMinLogicalWidth();
    }

    @Override
    protected boolean shouldRenderBlur() {
        return !rendersParentAsOverlay();
    }

    @Override
    protected boolean shouldRenderBackground() {
        return !rendersParentAsOverlay();
    }

    @Override
    protected void init() {
        if (parent instanceof BuilderScreen builder) builder.init();
        else if (parent instanceof CrafterScreen crafter) crafter.init();
        else if (parent instanceof AtlasScreen atlas) atlas.prepareOverlayRender();
        super.init();
        clearWidgets();
        removeRootWidget(search);
        removeRootWidget(list);
        list = null;
        groupButtons.clear();
        panelWidth = Math.min(MAX_WIDTH, width - HORIZONTAL_MARGIN);
        panelHeight = Math.min(MAX_HEIGHT, height - VERTICAL_MARGIN);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        search = new TextInputWidget((left + PADDING) * 2, (top + SEARCH_TOP) * 2,
                (panelWidth - PADDING * 2) * 2, SEARCH_HEIGHT * 2, 8, 10, 2.0F);
        search.setPlaceholder("Search " + pickerLabel().toLowerCase(Locale.ROOT) + "...");
        search.setTextScale(3.6F);
        search.setTextOffset(12, 16);
        search.setMaxLength(100);
        search.setInput(query);
        search.setBackgroundColor(CustomColor.fromInt(UiTheme.SURFACE));
        search.setFocusedColor(CustomColor.fromInt(UiTheme.hoverBackground()));
        search.setTextColor(CustomColor.fromInt(UiTheme.TEXT));
        search.setPlaceholderColor(CustomColor.fromInt(UiTheme.MUTED));
        search.setCursorColor(CustomColor.fromInt(UiTheme.TEXT));
        search.setOnChange(value -> {
            query = value;
            rebuild();
        });
        addRootWidget(search);
        if (showGroupTabs) addGroupTabs();
        addButton(new ThemedButton(left + panelWidth - PADDING - 96,
                top + panelHeight - BUTTON_HEIGHT - 12,
                96, BUTTON_HEIGHT, Component.literal("Cancel"), this::onClose).setTextScale(TEXT_SCALE));
        if (remove != null) {
            addButton(new ThemedButton(left + PADDING, top + panelHeight - BUTTON_HEIGHT - 12,
                    96, BUTTON_HEIGHT, Component.literal("Remove"), () -> {
                        remove.run();
                        minecraft.gui.setScreen(parent);
                    }).setTextScale(TEXT_SCALE));
        }
        rebuild();
        setFocusedWidget(search);
    }

    private void addGroupTabs() {
        List<String> groups = choices.stream().map(Choice::group).filter(group -> !group.isBlank()).distinct().toList();
        if (groups.isEmpty()) return;
        if (!groups.contains(selectedGroup)) selectedGroup = groups.getFirst();
        int gap = 6;
        int availableWidth = panelWidth - PADDING * 2;
        int buttonWidth = (availableWidth - gap * (groups.size() - 1)) / groups.size();
        for (int index = 0; index < groups.size(); index++) {
            String group = groups.get(index);
            int x = left + PADDING + index * (buttonWidth + gap);
            int width = index == groups.size() - 1 ? left + panelWidth - PADDING - x : buttonWidth;
            ThemedButton button = new ThemedButton(x, top + LIST_TOP, width, 28, Component.literal(group),
                    () -> selectGroup(group)).setTextScale(1.2F).setSelectedHoverHighlight(group.equals(selectedGroup));
            groupButtons.add(new GroupButton(group, button));
            addButton(button);
        }
    }

    private void selectGroup(String group) {
        selectedGroup = group;
        for (GroupButton groupButton : groupButtons) {
            groupButton.button().setSelected(groupButton.group().equals(group));
        }
        scroll.jump(0);
        rebuild();
    }

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        if (rendersParentAsOverlay()) context.extractWithoutMouse(() -> parent.extractRenderState(context));
        super.render(context, mouseX, mouseY, delta);
    }

    private boolean rendersParentAsOverlay() {
        return parent instanceof BuilderScreen || parent instanceof CrafterScreen || parent instanceof AtlasScreen;
    }

    private void rebuild() {
        String normalized = query.toLowerCase(Locale.ROOT).trim();
        List<Choice> filtered = choices.stream()
                .filter(choice -> !showGroupTabs || choice.group().equals(selectedGroup))
                .filter(choice -> normalized.isBlank()
                || (choice.label() + " " + choice.description() + " " + choice.group())
                        .toLowerCase(Locale.ROOT).contains(normalized)).toList();
        List<PlannerPickerList.Row<Choice>> rows = new java.util.ArrayList<>();
        String currentGroup = "";
        for (Choice choice : filtered) {
            if (!showGroupTabs && !choice.group().isBlank() && !choice.group().equals(currentGroup)) {
                currentGroup = choice.group();
                rows.add(PlannerPickerList.Row.heading(currentGroup, 28));
            }
            rows.add(PlannerPickerList.Row.value(choice, ROW_HEIGHT));
        }
        if (list == null) {
            int listTop = showGroupTabs ? TABBED_LIST_TOP : LIST_TOP;
            list = new PlannerPickerList<>(left + PADDING, top + listTop,
                    panelWidth - PADDING * 2, panelHeight - listTop - LIST_BOTTOM,
                    rows, scroll, TEXT_SCALE, this::renderRow,
                    showTooltips ? this::renderTooltip : null,
                    choice -> {
                        select.accept(choice);
                        prepareParentReturn();
                        minecraft.gui.setScreen(parent);
                    });
            addRootWidget(list);
        } else {
            list.setRows(rows);
        }
    }

    private void renderRow(GuiGraphicsExtractor context, julianh06.wynnextras.utils.UI.UIUtils ui,
            net.minecraft.client.gui.Font textRenderer, Choice choice,
            int x, int y, int width, int height, boolean hovered) {
        UiTheme.drawRoundedBox(context, ui, x, y, width, height - 2,
                hovered ? UiTheme.hoverBackground() : UiTheme.SURFACE,
                hovered ? UiTheme.TEXT : UiTheme.BORDER);
        int textX = x + 12;
        int availableWidth = width - 24;
        if (choice.ingredient() != null) {
            drawIngredientIcon(ui, choice.ingredient(), x + 4, y + 3, 30);
            textX = x + 40;
            availableWidth -= 32;
        } else if (choice.itemIcon() != null && !choice.itemIcon().isEmpty()) {
            drawItemIcon(ui, choice.itemIcon(), x + 4, y + 3, 30);
            textX = x + 40;
            availableWidth -= 32;
        } else if (choice.icon() != null) {
            ChoiceIcon icon = choice.icon();
            ui.drawTexture(GuiPipeline.TEXTURED, icon.texture(),
                    x + 4, y + 3, icon.u(), icon.v(), 30, 30,
                    icon.width(), icon.height(), icon.textureWidth(), icon.textureHeight());
            textX = x + 40;
            availableWidth -= 32;
        }
        int textWidth = Math.round(availableWidth / TEXT_SCALE);
        ui.pushMatrix();
        ui.translate(textX, y + height / 2.0F);
        ui.scale(TEXT_SCALE, TEXT_SCALE);
        if (choice.ingredient() != null) {
            renderIngredientLabel(ui, textRenderer, choice.ingredient(), textWidth);
        } else {
            String label = textRenderer.width(choice.label()) <= textWidth ? choice.label()
                    : textRenderer.plainSubstrByWidth(choice.label(), Math.max(0, textWidth - 12)) + "...";
            ui.drawTextWithShadow(textRenderer, label, 0, -4,
                    choice.color() == null ? 0xFFFFFFFF : choice.color());
        }
        ui.popMatrix();
    }

    private void renderIngredientLabel(julianh06.wynnextras.utils.UI.UIUtils ui,
            net.minecraft.client.gui.Font textRenderer, Ingredient ingredient, int width) {
        Component tier = WynnItemTooltip.ingredientTier(ingredient.tier());
        Component level = Component.literal(" [Level " + ingredient.level() + "]").withStyle(net.minecraft.ChatFormatting.GRAY);
        int suffixWidth = textRenderer.width(tier) + textRenderer.width(level);
        String name = ingredient.name();
        if (textRenderer.width(name) + suffixWidth > width) {
            int nameWidth = Math.max(0, width - suffixWidth - textRenderer.width("..."));
            name = textRenderer.plainSubstrByWidth(name, nameWidth) + "...";
        }
        ui.drawTextWithShadow(textRenderer, name, 0, -4,
                ToolItemCards.color(Integer.toString(ingredient.tier())));
        int offset = textRenderer.width(name);
        ui.drawTextWithShadow(textRenderer, tier, offset, -4, 0xFFFFFFFF);
        ui.drawTextWithShadow(textRenderer, level, offset + textRenderer.width(tier), -4, 0xFFFFFFFF);
    }

    private void drawItemIcon(julianh06.wynnextras.utils.UI.UIUtils ui, ItemStack stack,
            int x, int y, int size) {
        ui.pushMatrix();
        try {
            ui.translate(x, y);
            ui.scale(size / 16.0F, size / 16.0F);
            ui.drawItem(stack, 0, 0);
        } finally {
            ui.popMatrix();
        }
    }

    private void drawIngredientIcon(julianh06.wynnextras.utils.UI.UIUtils ui, Ingredient ingredient,
            int x, int y, int size) {
        ItemStack stack = ingredientIcons.computeIfAbsent(ingredient.id(),
                ignored -> CrafterScreen.ingredientIcon(ingredient));
        ui.pushMatrix();
        try {
            ui.translate(x, y);
            ui.scale(size / 16.0F, size / 16.0F);
            ui.drawItem(stack, 0, 0);
        } catch (RuntimeException exception) {
            PlannerLog.LOGGER.warn("Could not render ingredient picker icon for {} ({}).",
                    ingredient.name(), ingredient.id(), exception);
            ItemStack fallback = CrafterScreen.ingredientFallback();
            ingredientIcons.put(ingredient.id(), fallback);
            ui.drawItem(fallback, 0, 0);
        } finally {
            ui.popMatrix();
        }
    }

    private void renderTooltip(GuiGraphicsExtractor context, Choice choice, int mouseX, int mouseY) {
        if (choice.ingredient() != null) {
            try {
                WynnItemTooltip.renderIngredient(this, context, font, choice.ingredient(), mouseX, mouseY);
            } catch (RuntimeException exception) {
                PlannerLog.LOGGER.warn("Could not render ingredient picker tooltip for {} ({}).",
                        choice.ingredient().name(), choice.ingredient().id(), exception);
            }
            return;
        }
        if (!choice.tooltip().isEmpty()) {
            renderPlannerTooltip(context, choice.tooltip(), mouseX, mouseY);
            return;
        }
        if (choice.description().isBlank()) return;
        List<Component> lines = new java.util.ArrayList<>();
        lines.add(Component.literal(choice.label()).withStyle(ChatFormatting.LIGHT_PURPLE));
        String line = "";
        for (String word : choice.description().split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && font.width(candidate) > 280) {
                lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
                line = word;
            } else {
                line = candidate;
            }
        }
        if (!line.isEmpty()) lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
        renderPlannerTooltip(context, lines, mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        double logicalX = logicalCoordinate(mouseX);
        double logicalY = logicalCoordinate(mouseY);
        if (list != null && list.containsLogical(logicalX, logicalY)) list.scroll(vertical);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        MouseButtonEvent logical = logicalClick(click);
        if (InputUtils.button(logical.button()) == 0 && (logical.x() < left || logical.x() >= left + panelWidth
                || logical.y() < top || logical.y() >= top + panelHeight)) {
            onClose();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if ((input.key() == InputConstants.KEY_RETURN || input.key() == InputConstants.KEY_NUMPADENTER) && list != null) {
            list.chooseFirst();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    protected void drawPlannerContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        ui.fill(0, 0, width, height, 0x99000000);
        UiTheme.drawPanel(context, ui, left, top, panelWidth, panelHeight);
        renderVanillaChildren(context, mouseX, mouseY, delta);
    }

    private String pickerLabel() {
        String title = getTitle().getString();
        return title.regionMatches(true, 0, "Choose ", 0, 7) ? title.substring(7) : title;
    }

    @Override
    public void onClose() {
        prepareParentReturn();
        minecraft.gui.setScreen(parent);
    }

    private void prepareParentReturn() {
        if (parent instanceof AtlasScreen atlas) atlas.returnFromOverlay();
    }

    record Choice(
            int id,
            String label,
            String description,
            Ingredient ingredient,
            Integer color,
            ChoiceIcon icon,
            ItemStack itemIcon,
            List<Component> tooltip,
            String group
    ) {
        Choice {
            tooltip = List.copyOf(tooltip == null ? List.of() : tooltip);
            group = group == null ? "" : group;
        }

        Choice(int id, String label, String description, Ingredient ingredient, Integer color,
                ChoiceIcon icon, ItemStack itemIcon, List<Component> tooltip) {
            this(id, label, description, ingredient, color, icon, itemIcon, tooltip, "");
        }

        Choice(int id, String label, String description) {
            this(id, label, description, null, null, null, null, List.of(), "");
        }

        Choice(int id, String label, String description, String group) {
            this(id, label, description, null, null, null, null, List.of(), group);
        }

        Choice(int id, String label, String description, Ingredient ingredient) {
            this(id, label, description, ingredient, null, null, null, List.of(), "");
        }

        Choice(int id, String label, String description, int color, ChoiceIcon icon, List<Component> tooltip) {
            this(id, label, description, null, color, icon, null, tooltip, "");
        }

        Choice(int id, String label, String description, ItemStack itemIcon, List<Component> tooltip) {
            this(id, label, description, null, null, null, itemIcon, tooltip, "");
        }
    }

    record ChoiceIcon(Identifier texture, int u, int v, int width, int height,
            int textureWidth, int textureHeight) {
        ChoiceIcon(Identifier texture, int u, int v, int textureWidth, int textureHeight) {
            this(texture, u, v, 16, 16, textureWidth, textureHeight);
        }
    }
    private record GroupButton(String group, ThemedButton button) {}
}
