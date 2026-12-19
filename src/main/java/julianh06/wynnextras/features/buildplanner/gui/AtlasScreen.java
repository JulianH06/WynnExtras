package julianh06.wynnextras.features.buildplanner.gui;

import julianh06.wynnextras.utils.InputUtils;
import julianh06.wynnextras.features.buildplanner.config.ToolWorkspaceManager;
import julianh06.wynnextras.features.buildplanner.data.AtlasPageLayout;
import julianh06.wynnextras.features.buildplanner.data.AtlasSearch;
import julianh06.wynnextras.features.buildplanner.data.AtlasState;
import julianh06.wynnextras.features.buildplanner.data.CraftedItemCodec;
import julianh06.wynnextras.features.buildplanner.data.ItemDatabase;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.SmoothScroll;
import julianh06.wynnextras.utils.UI.TextInputWidget;
import julianh06.wynnextras.utils.UI.UIUtils;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.colors.CustomColor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;

final class AtlasScreen extends PlannerScreen {
    private static final int PANEL_TOP = WorkspaceTabs.contentTop(2);
    private static final int HEADER_TOP = PANEL_TOP + 7;
    private static final int BODY_TOP = HEADER_TOP + 42;
    private static final int BODY_BOTTOM = 48;
    private static final int CONTROL_HEIGHT = 28;
    private static final float CONTROL_TEXT_SCALE = 1.25F;
    private static final float LABEL_TEXT_SCALE = 1.25F;
    private static final float CARD_SCALE = 1.25F;
    private static final int MAX_CARDS_PER_ROW = 5;
    private static final long CARD_LOAD_BUDGET_NANOS = 3_000_000L;
    private static final ExecutorService SEARCH_EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "WynnExtras-AtlasSearch");
        thread.setDaemon(true);
        return thread;
    });
    private static final List<String> PROFESSIONS = List.of("ARMOURING", "TAILORING", "WEAPONSMITHING",
            "WOODWORKING", "JEWELING", "COOKING", "ALCHEMISM", "SCRIBING");
    private static final List<String> ITEM_TYPES = List.of("helmet", "chestplate", "leggings", "boots",
            "ring", "bracelet", "necklace", "bow", "spear", "wand", "dagger", "relik");
    private static final List<String> RARITIES = List.of("normal", "unique", "rare", "legendary", "fabled", "mythic");
    private final Screen parent;
    private final String tabId;
    private final ToolWorkspaceManager workspace = ToolWorkspaceManager.getInstance();
    private final ItemDatabase database = ItemDatabase.getInstance();
    private final List<AtlasSearch.Entry> ingredients = AtlasSearch.ingredients(CraftedItemCodec.ingredientChoices());
    private List<AtlasSearch.Entry> items = List.of();
    private List<AtlasSearch.Entry> results = List.of();
    private final List<Card> cards = new ArrayList<>();
    private final List<Control> controls = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private final List<Icon> icons = new ArrayList<>();
    private final List<ProfessionIcon> professionIcons = new ArrayList<>();
    private final List<ThemedButton> fixed = new ArrayList<>();
    private final List<TextInputWidget> inputFields = new ArrayList<>();
    private final Map<String, WynnItemTooltip.Card> cardCache = new HashMap<>();
    private final SmoothScroll scroll = new SmoothScroll();
    private final PlannerScrollbar scrollbar = new PlannerScrollbar(scroll, 14);
    private AtlasState state;
    private AtlasPageLayout layout;
    private long revision = -1;
    private int ticks;
    private int maxScroll;
    private int offset;
    private int searchRequest;
    private int nextCardIndex;
    private int nextCardY;
    private String error = "";
    private boolean searching;
    private boolean cardsLoading;
    private TextInputWidget tabNameField;
    private AtlasItemDetails itemDetails;
    private boolean showLore;
    private boolean suppressRefresh;
    private boolean skipNextRefresh;

    AtlasScreen(Screen parent, String tabId) {
        super(Component.literal("Atlas"));
        this.parent = parent;
        this.tabId = tabId;
        state = workspace.find(tabId).atlas();
    }

    @Override
    protected int getMinLogicalWidth() {
        return (int) Math.round(1400 * scaleFactor);
    }

    @Override
    protected int getMinLogicalHeight() {
        return (int) Math.round(800 * scaleFactor);
    }

    @Override
    protected void init() {
        boolean refresh = !suppressRefresh && !skipNextRefresh;
        skipNextRefresh = false;
        super.init();
        for (TextInputWidget field : inputFields) removeRootWidget(field);
        clearWidgets();
        controls.clear();
        labels.clear();
        icons.clear();
        professionIcons.clear();
        fixed.clear();
        inputFields.clear();
        reloadCatalog();
        WorkspaceTabs.add(parent, tabId, 8, 2, width - 16, this::fixed);
        tabNameField = input(188, HEADER_TOP, Math.max(120, width - 202), workspace.find(tabId).name(), "Atlas tab name", value -> {
            try { workspace.rename(tabId, value); }
            catch (IllegalArgumentException ignored) {}
        }, false);
        fixed(new ThemedButton(14, HEADER_TOP, 162, CONTROL_HEIGHT,
                Component.literal(state.ingredients() ? "Item Searching" : "Ingredient Searching"),
                () -> { state = AtlasState.defaults(!state.ingredients()); rebuild(true); })
                .setTextScale(CONTROL_TEXT_SCALE));
        int leftHeight = state.ingredients() ? 282 : 250;
        int rowHeight = 68;
        int filtersHeight = filterAreaHeight(rowHeight);
        layout = AtlasPageLayout.arrange(width - 16, leftHeight, filtersHeight);
        int w = layout.columnWidth();
        label(0, 0, "Name:");
        int loreButtonWidth = state.ingredients() ? 0 : 120;
        int searchWidth = w - 100 - (loreButtonWidth == 0 ? 0 : loreButtonWidth + 8);
        field(0, 22, searchWidth, state.query(), state.ingredients() ? "Ingredient name" : "Item name or effect",
                value -> updateInputs(value, state.category(), state.rarity(), state.filters(), state.excluded(), state.strings()));
        button(searchWidth + 8, 22, 92, CONTROL_HEIGHT, Component.literal("Reset"), () -> {
            state = AtlasState.defaults(state.ingredients());
            rebuild(true);
        });
        if (!state.ingredients()) {
            button(searchWidth + 108, 22, loreButtonWidth, CONTROL_HEIGHT,
                    Component.literal("Item Lore: " + (showLore ? "On" : "Off")), () -> {
                        showLore = !showLore;
                        cardCache.clear();
                        rebuild(false);
                    });
        }
        List<String> types = state.ingredients() ? PROFESSIONS : ITEM_TYPES;
        selectionHeader("Types:", 64, false);
        if (state.ingredients()) {
            for (int i = 0; i < types.size(); i++) {
                String type = types.get(i);
                int column = i % 2;
                int x = column * w / 2;
                int right = (column + 1) * w / 2;
                int cellWidth = right - x - (column == 1 ? 0 : 8);
                int y = 91 + i / 2 * 34;
                boolean selected = selected(state.category(), type);
                button(x, y, cellWidth, CONTROL_HEIGHT, Component.empty(), () -> toggle(false, type));
                professionIcons.add(new ProfessionIcon(type, x, y, cellWidth, selected));
            }
        } else {
            for (int i = 0; i < types.size(); i++) {
                String type = types.get(i);
                int column = i % 6;
                int x = column * w / 6;
                int right = (column + 1) * w / 6;
                int cellWidth = right - x - (column == 5 ? 0 : 6);
                int y = 91 + (i / 6) * 44;
                var button = button(x, y, cellWidth, 38, Component.empty(), () -> toggle(false, type));
                button.setHoverText(Component.literal(display(type)));
                icons.add(new Icon(type, x, y, cellWidth, selected(state.category(), type)));
            }
        }
        int rarityY = state.ingredients() ? 232 : 184;
        selectionHeader(state.ingredients() ? "Stars:" : "Rarity:", rarityY, true);
        List<String> rarities = rarities();
        for (int i = 0; i < rarities.size(); i++) {
            String rarity = rarities.get(i);
            int x = i * w / rarities.size();
            int right = (i + 1) * w / rarities.size();
            int cellWidth = right - x - (i == rarities.size() - 1 ? 0 : 5);
            boolean selected = selected(state.rarity(), rarity);
            int color = rarity.equals("normal") ? UiTheme.TEXT : ToolItemCards.color(rarity);
            Component text = state.ingredients()
                    ? ingredientStars(Integer.parseInt(rarity), selected)
                    : fitted(display(rarity), cellWidth, CONTROL_TEXT_SCALE).copy()
                            .withStyle(style -> style.withColor(selected ? color : UiTheme.DISABLED));
            var rarityButton = button(x, rarityY + 27, cellWidth, CONTROL_HEIGHT, text,
                    () -> toggle(true, rarity));
            if (state.ingredients()) rarityButton.setSelectedHoverHighlight(selected);
        }
        buildFilters(rowHeight);
        int y = height - 36;
        fixed(new ThemedButton(width - 178, y, 162, 26, Component.literal("Close"), this::onClose)
                .setTextScale(CONTROL_TEXT_SCALE));
        if (refresh) refreshResults();
        positionControls();
    }

    void prepareOverlayRender() {
        suppressRefresh = true;
        try {
            init();
        } finally {
            suppressRefresh = false;
        }
    }

    void returnFromOverlay() {
        skipNextRefresh = true;
    }

    private void buildFilters(int rowHeight) {
        int x = layout.filtersX();
        int y = layout.filtersY();
        int w = layout.columnWidth();
        label(x, y, "Advanced filters:");
        y += 25;
        int addButtonCount = state.ingredients() ? 2 : 3;
        int addButtonWidth = (w - (addButtonCount - 1) * 6) / addButtonCount;
        button(x, y, addButtonWidth, CONTROL_HEIGHT, fitted("Add stat filter", addButtonWidth, CONTROL_TEXT_SCALE),
                () -> chooseNumeric(key -> {
                    var list = new ArrayList<>(state.filters());
                    list.add(new AtlasState.NumericFilter(key));
                    updateLists(list, state.excluded(), state.strings());
                })).setHoverText(Component.literal("Limit a stat and use it to order the results"));
        int nextAddX = x + addButtonWidth + 6;
        if (!state.ingredients()) {
            button(nextAddX, y, addButtonWidth, CONTROL_HEIGHT,
                    fitted("Add property filter", addButtonWidth, CONTROL_TEXT_SCALE), () -> chooseItemProperty(filter -> {
                        var list = new ArrayList<>(state.strings());
                        list.add(filter);
                        updateLists(state.filters(), state.excluded(), list);
                    })).setHoverText(Component.literal("Filter by Major ID, attack speed, or restriction"));
            nextAddX += addButtonWidth + 6;
        }
        button(nextAddX, y, w - (nextAddX - x), CONTROL_HEIGHT,
                fitted("Add stat exclusion", w - (nextAddX - x), CONTROL_TEXT_SCALE), () -> chooseNumeric(key -> {
                    var list = new ArrayList<>(state.excluded());
                    if (!list.contains(key)) list.add(key);
                    updateLists(state.filters(), list, state.strings());
                })).setHoverText(Component.literal("Hide items that have the selected stat."));
        y += 42;
        if (state.filters().isEmpty() && state.excluded().isEmpty()
                && (state.ingredients() || state.strings().isEmpty())) {
            label(x, y, "No advanced filters active");
            return;
        }
        if (!state.filters().isEmpty()) {
            label(x, y, "Stat ranges:");
            y += 25;
        }
        for (int i = 0; i < state.filters().size(); i++) {
            int index = i;
            var filter = state.filters().get(i);
            int selectorWidth = w - 196;
            button(x, y, selectorWidth, CONTROL_HEIGHT,
                    fitted(AtlasSearch.label(filter.key()), selectorWidth, CONTROL_TEXT_SCALE),
                    () -> chooseNumeric(key -> {
                        var list = new ArrayList<>(state.filters());
                        var current = list.get(index);
                        list.set(index, new AtlasState.NumericFilter(key, current.minimum(), current.maximum(),
                                current.descending()));
                        updateLists(list, state.excluded(), state.strings());
                    }));
            button(x + selectorWidth + 6, y, 88, CONTROL_HEIGHT,
                    fitted(filter.descending() ? "High first" : "Low first", 88, CONTROL_TEXT_SCALE), () -> {
                var list = new ArrayList<>(state.filters());
                var current = list.get(index);
                list.set(index, new AtlasState.NumericFilter(current.key(), current.minimum(), current.maximum(),
                        !current.descending()));
                updateLists(list, state.excluded(), state.strings());
            }).setHoverText(Component.literal("Switch between highest and lowest values first"));
            button(x + selectorWidth + 100, y, 28, CONTROL_HEIGHT, Component.literal("^"), () -> {
                if (index == 0) return;
                var list = new ArrayList<>(state.filters());
                java.util.Collections.swap(list, index, index - 1);
                updateLists(list, state.excluded(), state.strings());
            }).setHoverText(Component.literal("Give this stat a higher sorting priority"));
            button(x + selectorWidth + 134, y, 28, CONTROL_HEIGHT, Component.literal("v"), () -> {
                if (index == state.filters().size() - 1) return;
                var list = new ArrayList<>(state.filters());
                java.util.Collections.swap(list, index, index + 1);
                updateLists(list, state.excluded(), state.strings());
            }).setHoverText(Component.literal("Give this stat a lower sorting priority"));
            button(x + selectorWidth + 168, y, 28, CONTROL_HEIGHT, Component.literal("x"), () -> {
                var list = new ArrayList<>(state.filters());
                list.remove(index);
                updateLists(list, state.excluded(), state.strings());
            }).setHoverText(Component.literal("Remove this stat filter"));
            int by = y + 34;
            int boundWidth = (w - 74) / 2;
            label(x, by + 8, "Min:");
            field(x + 30, by, boundWidth, filter.minimum(), "No minimum", value -> changeBound(index, value, true));
            int maxLabelX = x + 42 + boundWidth;
            label(maxLabelX, by + 8, "Max:");
            field(maxLabelX + 32, by, boundWidth, filter.maximum(), "No maximum", value -> changeBound(index, value, false));
            y += rowHeight;
        }
        if (!state.filters().isEmpty()) y += 14;
        if (!state.excluded().isEmpty()) {
            label(x, y, "Items must not have these stats:");
            y += 25;
        }
        for (int i = 0; i < state.excluded().size(); i++) {
            int index = i;
            String key = state.excluded().get(i);
            button(x, y, w - 38, CONTROL_HEIGHT,
                    fitted(AtlasSearch.label(key), w - 38, CONTROL_TEXT_SCALE), () -> chooseNumeric(chosen -> {
                var list = new ArrayList<>(state.excluded());
                list.set(index, chosen);
                updateLists(state.filters(), list, state.strings());
            }));
            button(x + w - 32, y, 32, CONTROL_HEIGHT, Component.literal("x"), () -> {
                var list = new ArrayList<>(state.excluded());
                list.remove(index);
                updateLists(state.filters(), list, state.strings());
            }).setHoverText(Component.literal("Remove this stat filter"));
            y += 35;
        }
        if (state.ingredients()) return;
        if (!state.excluded().isEmpty()) y += 14;
        if (!state.strings().isEmpty()) {
            label(x, y, "Item properties:");
            y += 25;
        }
        for (int i = 0; i < state.strings().size(); i++) {
            int index = i;
            var filter = state.strings().get(i);
            int selectorWidth = Math.min(180, Math.max(100, w / 3));
            button(x, y, selectorWidth, CONTROL_HEIGHT,
                    fitted(AtlasSearch.label(filter.key()), selectorWidth, CONTROL_TEXT_SCALE),
                    () -> chooseItemProperty(chosen -> {
                        var list = new ArrayList<>(state.strings());
                        list.set(index, new AtlasState.StringFilter(chosen.key(), chosen.value(), filter.excluded()));
                        updateLists(state.filters(), state.excluded(), list);
                    }));
            int modeWidth = 82;
            button(x + selectorWidth + 6, y, modeWidth, CONTROL_HEIGHT,
                    fitted(filter.excluded() ? "Without" : "With", modeWidth, CONTROL_TEXT_SCALE), () -> {
                var list = new ArrayList<>(state.strings());
                list.set(index, new AtlasState.StringFilter(filter.key(), filter.value(), !filter.excluded()));
                updateLists(state.filters(), state.excluded(), list);
            }).setHoverText(Component.literal(filter.excluded()
                    ? "Show items without this property" : "Show items with this property"));
            int valueX = x + selectorWidth + modeWidth + 12;
            int valueWidth = w - selectorWidth - modeWidth - 50;
            if (selectableProperty(filter.key())) {
                button(valueX, y, valueWidth, CONTROL_HEIGHT,
                        fitted(filter.value().isBlank() ? "Choose..." : propertyValueLabel(filter.key(), filter.value()),
                                valueWidth, CONTROL_TEXT_SCALE),
                        () -> choosePropertyValue(filter.key(), value -> {
                            var list = new ArrayList<>(state.strings());
                            list.set(index, new AtlasState.StringFilter(filter.key(), value, filter.excluded()));
                            updateLists(state.filters(), state.excluded(), list);
                        }));
            } else {
                field(valueX, y, valueWidth, filter.value(),
                        filter.key().equals("lore") ? "Search lore..." : "Contains...", value -> {
                            var list = new ArrayList<>(state.strings());
                            list.set(index, new AtlasState.StringFilter(filter.key(), value, filter.excluded()));
                            updateInputs(state.query(), state.category(), state.rarity(), state.filters(),
                                    state.excluded(), list);
                        });
            }
            button(x + w - 32, y, 32, CONTROL_HEIGHT, Component.literal("x"), () -> {
                var list = new ArrayList<>(state.strings());
                list.remove(index);
                updateLists(state.filters(), state.excluded(), list);
            }).setHoverText(Component.literal("Remove this item property filter"));
            y += 35;
        }
    }

    private int filterAreaHeight(int rowHeight) {
        int height = 67;
        if (state.filters().isEmpty() && state.excluded().isEmpty()
                && (state.ingredients() || state.strings().isEmpty())) return height + 20;
        if (!state.filters().isEmpty()) height += 25 + state.filters().size() * rowHeight + 14;
        if (!state.excluded().isEmpty()) height += 25 + state.excluded().size() * 35;
        if (!state.ingredients() && !state.strings().isEmpty()) {
            if (!state.excluded().isEmpty()) height += 14;
            height += 25 + state.strings().size() * 35;
        }
        return height;
    }

    private void changeBound(int index, String value, boolean minimum) {
        var list = new ArrayList<>(state.filters());
        var filter = list.get(index);
        list.set(index, new AtlasState.NumericFilter(filter.key(), minimum ? value : filter.minimum(),
                minimum ? filter.maximum() : value, filter.descending()));
        updateInputs(state.query(), state.category(), state.rarity(), list, state.excluded(), state.strings());
    }

    private void chooseNumeric(Consumer<String> selected) {
        choose("Choose stat", AtlasSearch.numericKeys(catalog()), selected, true);
    }

    private void chooseItemProperty(Consumer<AtlasState.StringFilter> selected) {
        List<PropertyOption> properties = propertyOptions();
        List<AtlasState.StringFilter> options = new ArrayList<>();
        List<CraftingChoiceScreen.Choice> choices = new ArrayList<>();
        for (PropertyOption property : properties) {
            int id = options.size();
            options.add(new AtlasState.StringFilter(property.key(), property.value()));
            choices.add(new CraftingChoiceScreen.Choice(id, property.label(), property.description(), property.group()));
        }
        minecraft.gui.setScreen(new CraftingChoiceScreen(this, "Choose item property", choices,
                choice -> selected.accept(options.get(choice.id())), true, true));
    }

    private void choosePropertyValue(String key, Consumer<String> selected) {
        List<PropertyOption> values = propertyOptions().stream().filter(option -> option.key().equals(key)).toList();
        List<CraftingChoiceScreen.Choice> choices = new ArrayList<>();
        for (int index = 0; index < values.size(); index++) {
            PropertyOption value = values.get(index);
            choices.add(new CraftingChoiceScreen.Choice(index, value.label(), value.description()));
        }
        minecraft.gui.setScreen(new CraftingChoiceScreen(this, "Choose " + AtlasSearch.label(key), choices,
                choice -> selected.accept(values.get(choice.id()).value()), key.equals("majorId")));
    }

    private List<PropertyOption> propertyOptions() {
        var majorIds = new java.util.TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        var attackSpeeds = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        var restrictions = new java.util.TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        for (AtlasSearch.Entry entry : items) {
            if (entry.item() == null) continue;
            entry.item().majorIds().forEach((name, description) -> majorIds.putIfAbsent(name, description));
            if (!entry.item().attackSpeed().isBlank()) attackSpeeds.add(entry.item().attackSpeed());
            String restriction = entry.item().restriction();
            if (!restriction.isBlank() && !restriction.equalsIgnoreCase("none")) restrictions.add(restriction);
        }
        List<PropertyOption> options = new ArrayList<>();
        majorIds.forEach((name, description) -> options.add(
                new PropertyOption("majorId", name, name, majorIdDescription(description), "Major IDs")));
        attackSpeeds.forEach(value -> options.add(new PropertyOption("attackSpeed", value,
                propertyValueLabel("attackSpeed", value), "", "Attack Speed")));
        restrictions.forEach(value -> options.add(new PropertyOption("restriction", value,
                propertyValueLabel("restriction", value), "", "Restrictions")));
        return List.copyOf(options);
    }

    private static String majorIdDescription(String description) {
        if (description == null || description.isBlank()) return "";
        return description
                .replaceAll("(?i)<br\\s*/?>", " ")
                .replaceAll("<[^>]+>", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ")
                .replaceAll("[\\uE000-\\uF8FF]", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static boolean selectableProperty(String key) {
        return key.equals("majorId") || key.equals("attackSpeed") || key.equals("restriction");
    }

    private static String propertyValueLabel(String key, String value) {
        return key.equals("majorId") ? value : AtlasSearch.label(value);
    }

    private void choose(String title, List<String> keys, Consumer<String> selected, boolean grouped) {
        List<CraftingChoiceScreen.Choice> choices = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            choices.add(grouped
                    ? new CraftingChoiceScreen.Choice(i, AtlasSearch.label(key), key, AtlasSearch.group(key))
                    : new CraftingChoiceScreen.Choice(i, AtlasSearch.label(key), key));
        }
        minecraft.gui.setScreen(new CraftingChoiceScreen(this, title, choices, choice -> selected.accept(keys.get(choice.id())), false));
    }

    private void selectionHeader(String title, int y, boolean rarity) {
        int w = layout.columnWidth();
        label(0, y + 6, title);
        button(w - 112, y, 50, 24, Component.literal("All"), () -> setSelection(rarity, ""));
        var none = button(w - 56, y, 56, 24, Component.literal("None"), () -> setSelection(rarity, "~none"));
        if (rarity && !state.ingredients()) {
            none.setHoverText(Component.literal("Clear rarity selection. No selected rarities shows all rarities."));
        }
    }

    private List<String> rarities() { return state.ingredients() ? List.of("0", "1", "2", "3") : RARITIES; }
    private boolean selected(String selection, String key) { return AtlasSearch.matchesSelection(selection, key); }

    private void toggle(boolean rarity, String key) {
        String current = rarity ? state.rarity() : state.category();
        List<String> options = rarity ? rarities() : state.ingredients() ? PROFESSIONS : ITEM_TYPES;
        List<String> selected = new ArrayList<>(options.stream().filter(option -> selected(current, option)).toList());
        if (!selected.remove(key)) selected.add(key);
        setSelection(rarity, selected.isEmpty() ? "~none" : selected.size() == options.size() ? "" : String.join(",", selected));
    }

    private void setSelection(boolean rarity, String value) {
        updateState(state.query(), rarity ? state.category() : value, rarity ? value : state.rarity(),
                state.filters(), state.excluded(), state.strings());
        rebuild(false);
    }

    private void updateInputs(String query, String category, String rarity, List<AtlasState.NumericFilter> filters,
            List<String> excluded, List<AtlasState.StringFilter> strings) {
        updateState(query, category, rarity, filters, excluded, strings);
        refreshResults();
    }

    private void updateState(String query, String category, String rarity, List<AtlasState.NumericFilter> filters,
            List<String> excluded, List<AtlasState.StringFilter> strings) {
        state = new AtlasState(state.ingredients(), query, category, rarity, state.minLevel(), state.maxLevel(),
                "filters", false, 0, "", filters, excluded, strings);
    }

    private void updateLists(List<AtlasState.NumericFilter> filters, List<String> excluded, List<AtlasState.StringFilter> strings) {
        updateState(state.query(), state.category(), state.rarity(), filters, excluded, strings);
        rebuild(false);
    }

    private void rebuild(boolean top) {
        if (top) scroll.jump(0);
        init();
    }

    private Component fitted(String value, int width) {
        return fitted(value, width, 1.0F);
    }

    private Component fitted(String value, int width, float scale) {
        int logicalWidth = Math.round((width - 8) / scale);
        return Component.literal(font.width(value) <= logicalWidth ? value
                : font.plainSubstrByWidth(value,
                        Math.max(1, logicalWidth - font.width("..."))) + "...");
    }

    private static String display(String value) {
        return Character.toUpperCase(value.charAt(0)) + value.substring(1).toLowerCase(Locale.ROOT);
    }

    private static Component ingredientStars(int tier, boolean selected) {
        var stars = Component.empty();
        ChatFormatting color = switch (tier) {
            case 1 -> ChatFormatting.YELLOW;
            case 2 -> ChatFormatting.LIGHT_PURPLE;
            case 3 -> ChatFormatting.AQUA;
            default -> ChatFormatting.GRAY;
        };
        for (int star = 0; star < 3; star++) {
            stars.append(Component.literal("✫").withStyle(star < tier
                    ? selected ? color : ChatFormatting.GRAY
                    : ChatFormatting.DARK_GRAY));
        }
        return stars;
    }

    private ThemedButton fixed(ThemedButton button) {
        fixed.add(button);
        return addButton(button);
    }

    private ThemedButton button(int x, int y, int w, int h, Component title, Runnable action) {
        var button = new AtlasControlButton(layout.left() + x, BODY_TOP + y, w, h, title, action)
                .setTextScale(CONTROL_TEXT_SCALE);
        controls.add(new Control(addButton(button), y, 1));
        return button;
    }

    private void field(int x, int y, int w, String value, String hint, Consumer<String> change) {
        TextInputWidget field = input(layout.left() + x, BODY_TOP + y, w, value, hint, change, true);
        controls.add(new Control(field, y, 2));
    }

    private TextInputWidget input(int x, int y, int width, String value, String hint,
            Consumer<String> change, boolean clipped) {
        TextInputWidget field = new AtlasTextInput(
                x * 2, y * 2, width * 2, CONTROL_HEIGHT * 2, clipped);
        field.setMaxLength(200);
        field.setPlaceholder(hint);
        field.setInputAndMoveCursorToEnd(value);
        field.setBackgroundColor(CustomColor.fromInt(UiTheme.SURFACE));
        field.setFocusedColor(CustomColor.fromInt(UiTheme.hoverBackground()));
        field.setTextColor(CustomColor.fromInt(UiTheme.TEXT));
        field.setPlaceholderColor(CustomColor.fromInt(UiTheme.MUTED));
        field.setCursorColor(CustomColor.fromInt(UiTheme.TEXT));
        field.setDisabledTooltip(null);
        field.setOnChange(change);
        inputFields.add(field);
        addRootWidget(field);
        return field;
    }

    private void label(int x, int y, String text) { labels.add(new Label(x, y, text)); }
    private List<AtlasSearch.Entry> catalog() { return state.ingredients() ? ingredients : items; }

    private void reloadCatalog() {
        long observed = database.revision();
        if (revision != observed) {
            items = AtlasSearch.items(database.allItems());
            cardCache.clear();
            revision = observed;
        }
    }

    private void refreshResults() {
        if (layout == null) return;
        int request = ++searchRequest;
        AtlasState requestedState = state;
        List<AtlasSearch.Entry> requestedCatalog = catalog();
        error = "";
        searching = true;
        results = List.of();
        prepareResultCards();
        scroll.clamp(0, maxScroll);
        CompletableFuture.supplyAsync(() -> AtlasSearch.search(requestedCatalog, requestedState), SEARCH_EXECUTOR)
                .whenComplete((found, failure) -> minecraft.execute(() -> {
                    if (request != searchRequest) return;
                    searching = false;
                    if (failure == null) {
                        results = found;
                    } else {
                        results = List.of();
                        Throwable cause = failure.getCause() == null ? failure : failure.getCause();
                        error = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
                    }
                    if (state.page() != 0) state = state.withPage(0, state.selected());
                    prepareResultCards();
                    scroll.clamp(0, maxScroll);
                }));
    }

    private void prepareResultCards() {
        cards.clear();
        nextCardIndex = 0;
        nextCardY = layout.resultsY() + 20;
        cardsLoading = !results.isEmpty();
        maxScroll = Math.max(0, nextCardY - viewportHeight());
    }

    private void loadResultCards() {
        if (!cardsLoading) return;
        long deadline = System.nanoTime() + CARD_LOAD_BUDGET_NANOS;
        do {
            layoutNextResultRow();
        } while (cardsLoading && System.nanoTime() < deadline);
    }

    private void layoutNextResultRow() {
        List<WynnItemTooltip.Card> visuals = new ArrayList<>();
        int rowWidth = 0;
        while (nextCardIndex + visuals.size() < results.size() && visuals.size() < MAX_CARDS_PER_ROW) {
            AtlasSearch.Entry entry = results.get(nextCardIndex + visuals.size());
            WynnItemTooltip.Card visual = cardCache.computeIfAbsent(entry.id(), ignored -> entry.item() != null
                    ? WynnItemTooltip.itemCard(font, entry.item(), showLore)
                    : WynnItemTooltip.ingredientCard(font, entry.ingredient()));
            int candidateWidth = rowWidth + (visuals.isEmpty() ? 0 : AtlasPageLayout.RESULT_GAP)
                    + visual.width(CARD_SCALE);
            if (!visuals.isEmpty() && candidateWidth > layout.width()) break;
            visuals.add(visual);
            rowWidth = candidateWidth;
        }
        int rowHeight = 0;
        int x = (layout.width() - rowWidth) / 2;
        for (WynnItemTooltip.Card visual : visuals) {
            AtlasSearch.Entry entry = results.get(nextCardIndex++);
            int cardWidth = visual.width(CARD_SCALE);
            int cardHeight = visual.height(CARD_SCALE);
            cards.add(new Card(entry, visual, x, nextCardY, cardWidth, cardHeight));
            x += cardWidth + AtlasPageLayout.RESULT_GAP;
            rowHeight = Math.max(rowHeight, cardHeight);
        }
        nextCardY += rowHeight + AtlasPageLayout.RESULT_GAP;
        maxScroll = Math.max(0, nextCardY - viewportHeight());
        cardsLoading = nextCardIndex < results.size();
    }

    private int viewportHeight() { return Math.max(1, height - BODY_BOTTOM - BODY_TOP); }

    private void positionControls() {
        for (var control : controls) {
            control.setY(BODY_TOP + control.y - offset);
            boolean visible = control.getY() + control.getHeight() > BODY_TOP
                    && control.getY() < height - BODY_BOTTOM;
            control.setVisible(visible);
            control.setEnabled(visible);
            if (!visible) control.setFocused(false);
        }
    }

    @Override
    protected void drawPlannerContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        ui.fill(0, 0, width, height, UiTheme.BACKGROUND);
        UiTheme.drawPanel(context, ui, 8, PANEL_TOP, width - 16, height - PANEL_TOP - 2);
        offset = Math.round(scroll.update(delta));
        positionControls();
        if (itemDetails != null) {
            for (TextInputWidget field : inputFields) field.setVisible(false);
        }
        ui.enableScissor(12, BODY_TOP, width - 12, height - BODY_BOTTOM);
        try {
            for (Label label : labels) drawScaledText(Component.literal(label.text()), layout.left() + label.x(),
                    BODY_TOP + label.y() - offset, UiTheme.TEXT, LABEL_TEXT_SCALE);
            String resultStatus = !workspace.error().isEmpty() ? workspace.error() : !error.isEmpty() ? error
                    : !state.ingredients() && !database.isReady()
                    ? database.isLoading() ? "Loading item database..."
                    : "Item data unavailable: " + database.getLastError()
                    : searching ? "Searching..."
                    : cardsLoading ? "Loading items... " + cards.size() + " / " + results.size()
                    : results.size() + " results";
            drawScaledText(fitted(resultStatus, layout.width(), LABEL_TEXT_SCALE), layout.left(),
                    BODY_TOP + layout.resultsY() - offset,
                    !workspace.error().isEmpty() ? 0xFFFF5555 : !error.isEmpty() ? 0xFFFFAA55 : UiTheme.TEXT,
                    LABEL_TEXT_SCALE);
            for (Card card : cards) {
                int y = BODY_TOP + card.y() - offset;
                if (y + card.height() < BODY_TOP || y > height - BODY_BOTTOM) continue;
                int x = layout.left() + card.x();
                card.visual().render(context, font, x, y, CARD_SCALE);
            }
            renderVanillaChildren(context, mouseX, mouseY, delta);
            for (Icon icon : icons) {
                int x = layout.left() + icon.x();
                int y = BODY_TOP + icon.y() - offset;
                EquipmentSprites.draw(context, icon.type(), x + (icon.width() - 24) / 2, y + 5, 24);
                if (!icon.selected()) ui.fill(x + 1, y + 1, x + icon.width() - 1, y + 37, 0x88000000);
            }
            for (ProfessionIcon icon : professionIcons) {
                int x = layout.left() + icon.x();
                int y = BODY_TOP + icon.y() - offset;
                ui.drawTexture(GuiPipeline.TEXTURED, professionTexture(icon.type()),
                        x + 6, y + 2, 0, 0, 24, 24, 500, 500, 500, 500);
                if (!icon.selected()) {
                    ui.fill(x + 1, y + 1, x + icon.width() - 1, y + CONTROL_HEIGHT - 1, 0x88000000);
                }
                drawScaledText(Component.literal(display(icon.type())), x + 38, y + 8,
                        icon.selected() ? UiTheme.TEXT : UiTheme.DISABLED, CONTROL_TEXT_SCALE);
            }
        } finally { ui.disableScissor(); }
        if (itemDetails == null) {
            for (var button : fixed) button.draw(context, mouseX, mouseY, delta, ui);
            scrollbar.configure(width - 24, BODY_TOP, viewportHeight(), maxScroll);
            scrollbar.draw(context, mouseX, mouseY, delta, ui);
        } else {
            ThemedButton.takePendingTooltip();
            itemDetails.resize(width, height);
            itemDetails.draw(context, mouseX, mouseY, delta, ui);
        }
    }

    private void drawScaledText(Component text, int x, int y, int color, float scale) {
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(scale, scale);
        ui.drawTextWithShadow(font, text, 0, 0, color);
        ui.popMatrix();
    }

    private static Identifier professionTexture(String profession) {
        return Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/"
                + profession.toLowerCase(Locale.ROOT) + ".png");
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        if (itemDetails != null) {
            MouseButtonEvent logical = logicalClick(click);
            itemDetails.mouseClicked(logical.x(), logical.y(), InputUtils.button(logical.button()));
            return true;
        }
        clearUiFocus();
        MouseButtonEvent logical = logicalClick(click);
        if (scrollbar.mouseClicked(logical.x(), logical.y(), InputUtils.button(logical.button()))) return true;
        if (InputUtils.button(logical.button()) == 0 && logical.y() >= BODY_TOP && logical.y() < height - BODY_BOTTOM) {
            for (Card card : cards) {
                double x = logical.x() - layout.left();
                double y = logical.y() - BODY_TOP + offset;
                if (x >= card.x() && x < card.x() + card.width() && y >= card.y() && y < card.y() + card.height()) {
                    if (card.entry().item() != null) {
                        MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                        itemDetails = new AtlasItemDetails(card.entry().item(), width, height, showLore,
                                () -> itemDetails = null);
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        MouseButtonEvent logical = logicalClick(click);
        if (itemDetails != null) {
            itemDetails.mouseDragged(logical.x(), logical.y(), InputUtils.button(logical.button()),
                    deltaX / matrixScale, deltaY / matrixScale);
            return true;
        }
        if (scrollbar.mouseDragged(logical.x(), logical.y(), InputUtils.button(logical.button()),
                deltaX / matrixScale, deltaY / matrixScale)) return true;
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        MouseButtonEvent logical = logicalClick(click);
        if (itemDetails != null) {
            itemDetails.mouseReleased(logical.x(), logical.y(), InputUtils.button(logical.button()));
            return true;
        }
        if (scrollbar.mouseReleased(logical.x(), logical.y(), InputUtils.button(logical.button()))) return true;
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (itemDetails != null
                && itemDetails.keyPressed(input.key(), input.keycode(), input.modifiers())) return true;
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharacterEvent input) {
        if (itemDetails != null
                && itemDetails.charTyped((char) input.codepoint(), org.lwjgl.sdl.SDLKeyboard.SDL_GetModState())) return true;
        return super.charTyped(input);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (itemDetails != null) {
            itemDetails.scroll(vertical);
            return true;
        }
        if (WorkspaceTabs.scroll(parent, tabId, 8, 2, width - 16,
                logicalCoordinate(x), logicalCoordinate(y), horizontal, vertical)) return true;
        scroll.move((float) -vertical * 30, 0, maxScroll);
        return true;
    }
    private void save() {
        if (workspace.find(tabId) != null) workspace.updateAtlas(tabId, state);
    }
    @Override public void tick() {
        super.tick();
        loadResultCards();
        if (++ticks % 20 == 0 && revision != database.revision()) { reloadCatalog(); refreshResults(); }
        if (ticks % 40 == 0) save();
    }
    @Override public void removed() { save(); super.removed(); }
    @Override public void onClose() {
        if (itemDetails != null) {
            itemDetails = null;
            return;
        }
        minecraft.gui.setScreen(parent);
    }

    private record Card(AtlasSearch.Entry entry, WynnItemTooltip.Card visual,
            int x, int y, int width, int height) {}

    private final class AtlasControlButton extends ThemedButton {
        private AtlasControlButton(int x, int y, int width, int height, Component message, Runnable action) {
            super(x, y, width, height, message, action);
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= 12 && mouseX < AtlasScreen.this.width - 12
                    && mouseY >= BODY_TOP && mouseY < AtlasScreen.this.height - BODY_BOTTOM
                    && super.contains(mouseX, mouseY);
        }
    }

    private final class AtlasTextInput extends TextInputWidget {
        private final boolean clipped;

        private AtlasTextInput(int x, int y, int width, int height, boolean clipped) {
            super(x, y, width, height, 10, 17, 2.5F);
            this.clipped = clipped;
        }

        @Override
        public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, UIUtils ui) {
            if (!clipped) {
                super.draw(context, mouseX, mouseY, delta, ui);
                return;
            }
            UiTheme.enableScissor(context, ui, 24, BODY_TOP * 2,
                    (AtlasScreen.this.width - 12) * 2, (AtlasScreen.this.height - BODY_BOTTOM) * 2);
            try {
                super.draw(context, mouseX, mouseY, delta, ui);
            } finally {
                ui.disableScissor();
            }
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return (!clipped || mouseX >= 12 && mouseX < AtlasScreen.this.width - 12
                    && mouseY >= BODY_TOP && mouseY < AtlasScreen.this.height - BODY_BOTTOM)
                    && super.contains(mouseX, mouseY);
        }
    }

    private static final class Control {
        private final Widget widget;
        private final int y;
        private final int coordinateScale;

        private Control(Widget widget, int y, int coordinateScale) {
            this.widget = widget;
            this.y = y;
            this.coordinateScale = coordinateScale;
        }

        private void setY(int value) { widget.setPosition(widget.getX(), value * coordinateScale); }
        private int getY() { return widget.getY() / coordinateScale; }
        private int getHeight() { return widget.getHeight() / coordinateScale; }
        private void setVisible(boolean value) { widget.setVisible(value); }
        private void setEnabled(boolean value) { widget.setEnabled(value); }
        private void setFocused(boolean value) { widget.setFocused(value); }
    }
    private record Label(int x, int y, String text) {}
    private record Icon(String type, int x, int y, int width, boolean selected) {}
    private record ProfessionIcon(String type, int x, int y, int width, boolean selected) {}
    private record PropertyOption(String key, String value, String label, String description, String group) {}
}
