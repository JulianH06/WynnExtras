package julianh06.wynnextras.features.buildplanner.gui;

import julianh06.wynnextras.utils.InputUtils;
import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.features.aspects.AspectUtils;
import julianh06.wynnextras.features.abilitytree.TreeLoader;
import julianh06.wynnextras.features.buildplanner.PlannerLog;
import julianh06.wynnextras.features.buildplanner.config.SavedAbilityTree;
import julianh06.wynnextras.features.buildplanner.config.SavedAbilityTreeManager;
import julianh06.wynnextras.features.buildplanner.config.SavedBuild;
import julianh06.wynnextras.features.buildplanner.config.SavedBuildManager;
import julianh06.wynnextras.features.buildplanner.config.ToolWorkspaceManager;
import julianh06.wynnextras.features.buildplanner.data.BuildCalculator;
import julianh06.wynnextras.features.buildplanner.data.BuildBoosts;
import julianh06.wynnextras.features.buildplanner.data.CraftedItemCodec;
import julianh06.wynnextras.wynncraft.state.CharacterClass;
import julianh06.wynnextras.features.buildplanner.data.AbilityTreeDatabase;
import julianh06.wynnextras.features.buildplanner.data.AbilityTreeDefinition;
import julianh06.wynnextras.features.buildplanner.data.AbilityTreeState;
import julianh06.wynnextras.features.buildplanner.data.AspectDatabase;
import julianh06.wynnextras.features.buildplanner.data.AspectSelection;
import julianh06.wynnextras.features.buildplanner.data.DamageCalculator;
import julianh06.wynnextras.features.buildplanner.data.ItemDatabase;
import julianh06.wynnextras.features.buildplanner.data.IdentificationUnits;
import julianh06.wynnextras.features.buildplanner.data.ItemInspection;
import julianh06.wynnextras.features.buildplanner.data.SkillPointWarning;
import julianh06.wynnextras.features.buildplanner.data.WynnItem;
import julianh06.wynnextras.features.buildplanner.data.WynnTome;
import julianh06.wynnextras.features.buildplanner.data.WynnAspect;
import julianh06.wynnextras.features.buildplanner.data.WynnBuilderLinkImporter;
import julianh06.wynnextras.features.buildplanner.data.WynnBuilderDataFiles;
import julianh06.wynnextras.features.buildplanner.data.WynnBuilderItemIndex;
import julianh06.wynnextras.features.buildplanner.data.WynnBuilderSetBonuses;
import julianh06.wynnextras.features.buildplanner.data.WynnBuilderTomeSlots;
import julianh06.wynnextras.features.buildplanner.data.WynnBuilderTreeCodec;
import julianh06.wynnextras.features.buildplanner.data.TomeDatabase;
import julianh06.wynnextras.features.profileviewer.data.AbilityMapData;
import julianh06.wynnextras.features.profileviewer.data.AbilityTreeCache;
import julianh06.wynnextras.features.crafting.data.WynnDataService;
import julianh06.wynnextras.utils.LinkUtils;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.WynncraftApiHandler;
import julianh06.wynnextras.utils.UI.AbilityTreeWidget;
import julianh06.wynnextras.utils.UI.SmoothScroll;
import julianh06.wynnextras.utils.UI.TextInputWidget;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderBuild;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderBuildCodec;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderCraft;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderEncodingProfile;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderLegacyBuildCodec;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderVersions;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;

public final class BuilderScreen extends PlannerScreen {
    private static final Identifier ASPECT_ICONS =
            Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/buildplanner/aspects.png");
    private static final Identifier TOME_ICONS =
            Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/buildplanner/tomes.png");
    private static final TomeSlot[] TOME_SLOTS = {
            new TomeSlot("weaponTome1", "Weapon 1", "weaponTome"),
            new TomeSlot("weaponTome2", "Weapon 2", "weaponTome"),
            new TomeSlot("armorTome1", "Armor 1", "armorTome"),
            new TomeSlot("armorTome2", "Armor 2", "armorTome"),
            new TomeSlot("armorTome3", "Armor 3", "armorTome"),
            new TomeSlot("armorTome4", "Armor 4", "armorTome"),
            new TomeSlot("gatherXpTome1", "Marathon 1", "gatherXpTome"),
            new TomeSlot("gatherXpTome2", "Marathon 2", "gatherXpTome"),
            new TomeSlot("dungeonXpTome1", "Mysticism 1", "dungeonXpTome"),
            new TomeSlot("dungeonXpTome2", "Mysticism 2", "dungeonXpTome"),
            new TomeSlot("mobXpTome1", "Expertise 1", "mobXpTome"),
            new TomeSlot("mobXpTome2", "Expertise 2", "mobXpTome"),
            new TomeSlot("guildTome1", "Guild", "guildTome"),
            new TomeSlot("lootrunTome1", "Lootrun", "lootrunTome")
    };
    private static boolean abilityTreeVisibleSession;
    private static String boostSectionSession = "Aspects";
    private static final SmoothScroll ABILITY_TREE_SCROLL = new SmoothScroll(1.0F);
    private static final SmoothScroll ABILITY_SIDEBAR_SCROLL = new SmoothScroll();
    private static final Identifier EQUIPMENT_TEXTURE = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/buildplanner/equipment.png");
    private static final Identifier TREE_BACKGROUND = Identifier.fromNamespaceAndPath(
            "wynnextras", "textures/gui/profileviewer/treetabbackground.png");
    private static final Identifier ARCHETYPE_ICONS = Identifier.fromNamespaceAndPath(
            "wynnextras", "textures/gui/buildplanner/archetypes.png");
    private static final int MARGIN = 8;
    private static final int GAP = 8;
    private static final int CONTENT_TOP = WorkspaceTabs.contentTop(2);
    private static final int PANEL_CONTROL_INSET = 6;
    private static final int PANEL_CONTROL_GAP = 4;
    private static final int HEADER_CONTROL_HEIGHT = 24;
    private static final int VIEW_SWITCH_HEIGHT = 24;
    private static final int VIEW_SWITCH_OFFSET = VIEW_SWITCH_HEIGHT + PANEL_CONTROL_GAP;
    private static final int SECONDARY_BUTTON_HEIGHT = 24;
    private static final int ABILITY_SEARCH_HEIGHT = 24;
    private static final int ABILITY_TREE_CONTENT_OFFSET =
            SECONDARY_BUTTON_HEIGHT + PANEL_CONTROL_GAP + ABILITY_SEARCH_HEIGHT + PANEL_CONTROL_INSET;
    private static final int STATS_CONTENT_OFFSET = PANEL_CONTROL_INSET + VIEW_SWITCH_OFFSET
            + SECONDARY_BUTTON_HEIGHT + PANEL_CONTROL_INSET;
    private static final int ITEM_ROW_HEIGHT = 48;
    private static final int ITEM_INFO_WIDTH = 100;
    private static final float EQUIPMENT_CONTROL_TEXT_SCALE = 1.15F;
    private static final float EQUIPMENT_INPUT_TEXT_SCALE = 2.3F;
    private static final float EQUIPMENT_STAT_TEXT_SCALE = 1.15F;
    private static final int SKILL_CARD_HEIGHT = 82;
    private static final int AUTO_ASSIGN_WIDTH = 108;
    private static final int AUTO_ASSIGN_MAIN_WIDTH = 150;
    private static final int AUTO_ASSIGN_ALL_WIDTH = 150;
    private static final int POSITIVE = 0xFF00FF40;
    private static final int NEGATIVE = 0xFFFF3030;
    private static final int EARTH = 0xFF20C020;
    private static final int THUNDER = 0xFFFFFF20;
    private static final int WATER = 0xFF20FFFF;
    private static final int FIRE = 0xFFFF4040;
    private static final int AIR = 0xFFFFFFFF;
    private static final float BOOST_TEXT_SCALE = 1.3F;
    private static final float BOOST_TAB_TEXT_SCALE = 1.3F;
    private static final float STATS_TEXT_SCALE = 1.3F;
    private static final float SECONDARY_BUTTON_TEXT_SCALE = 1.25F;
    private static final int STATS_LINE_HEIGHT = 16;
    private static final float DAMAGE_TEXT_SCALE = 1.3F;
    private static final int DAMAGE_LINE_HEIGHT = 14;
    private static final float ABILITY_SUMMARY_TEXT_SCALE = STATS_TEXT_SCALE;
    private static final int ABILITY_SUMMARY_LINE_HEIGHT = 13;
    private static final int[] POWDER_DAMAGE_CAPS = {300, 200, 120, 120, 120};
    private static final String[] POWDER_DAMAGE_IDS = {
            "earthDamage", "thunderDamage", "waterDamage", "fireDamage", "airDamage"
    };
    private static final int PICKER_MAX_WIDTH = 780;
    private static final int PICKER_MAX_HEIGHT = 490;
    private static final int PICKER_HORIZONTAL_MARGIN = 80;
    private static final int PICKER_VERTICAL_MARGIN = 70;
    private static final int PICKER_PADDING = 20;
    private static final int PICKER_SEARCH_TOP = 14;
    private static final int PICKER_SEARCH_HEIGHT = 32;
    private static final int PICKER_LIST_TOP = 55;
    private static final int PICKER_LIST_BOTTOM = 60;
    private static final int PICKER_BUTTON_HEIGHT = 34;
    private static final int PICKER_ROW_HEIGHT = 38;
    private static final int PICKER_HEADING_HEIGHT = 27;
    private static final float PICKER_TEXT_SCALE = 1.5F;
    private static final float PICKER_SEARCH_TEXT_SCALE = 3.6F;
    private static final int ABILITY_PRESET_PADDING = 20;
    private static final int ABILITY_PRESET_INPUT_HEIGHT = 32;
    private static final int ABILITY_PRESET_BUTTON_HEIGHT = 34;
    private static final int ABILITY_PRESET_ROW_HEIGHT = 38;
    private static final float ABILITY_PRESET_TEXT_SCALE = 1.5F;
    private static final String[] SKILL_NAMES = {"Strength", "Dexterity", "Intelligence", "Defense", "Agility"};
    private static final String[] SKILL_EFFECTS = {"damage", "crit", "cost red.", "resist", "dodge"};
    private static final Identifier[] SKILL_ICONS = {
            Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/skillpoints/strength.png"),
            Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/skillpoints/dexterity.png"),
            Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/skillpoints/intelligence.png"),
            Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/skillpoints/defence.png"),
            Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/skillpoints/agility.png")
    };
    private static final ChatFormatting[] SKILL_COLORS = {
            ChatFormatting.GREEN, ChatFormatting.YELLOW, ChatFormatting.AQUA, ChatFormatting.RED, ChatFormatting.WHITE
    };
    private static final StatDisplay[] SUMMARY_STATS = {
            stat("manaRegen", "Mana Regen:", "/5s"),
            stat("manaSteal", "Mana Steal:", "/3s"),
            stat("lifeSteal", "Life Steal:", "/3s"),
            stat("poison", "Poison:", "/3s"),
            stat("reflection", "Reflection:", "%"),
            stat("thorns", "Thorns:", "%"),
            stat("exploding", "Exploding:", "%"),
            stat("rawAttackSpeed", "Attack Speed Bonus:", " tier"),
            stat("walkSpeed", "Walk Speed Bonus:", "%"),
            stat("sprint", "Sprint Bonus:", "%"),
            stat("sprintRegen", "Sprint Regen Bonus:", "%"),
            stat("jumpHeight", "Jump Height:", ""),
            stat("combatExperience", "Combat XP Bonus:", "%"),
            stat("lootBonus", "Loot Bonus:", "%"),
            stat("lootQuality", "Loot Quality:", "%"),
            stat("stealing", "Stealing:", "%"),
            stat("gatherXpBonus", "Gathering XP Bonus:", "%"),
            stat("gatherSpeed", "Gathering Speed Bonus:", "%"),
            stat("knockback", "Knockback:", "%"),
            stat("weakenEnemy", "Weaken Enemy:", "%"),
            stat("slowEnemy", "Slow Enemy:", "%"),
            stat("mainAttackRange", "Melee Range %:", "%")
    };
    private static final StatDisplay[] DETAILED_SUSTAIN_STATS = {
            stat("manaRegen", "Mana Regen:", "/5s"),
            stat("manaSteal", "Mana Steal:", "/3s"),
            stat("rawMaxMana", "Max Mana:", ""),
            stat("healthRegenRaw", "Raw Health Regen:", ""),
            stat("healthRegen", "Health Regen %:", "%"),
            stat("healingEfficiency", "Heal Effectiveness %:", "%"),
            stat("lifeSteal", "Life Steal:", "/3s")
    };
    private static final StatDisplay[] DETAILED_DAMAGE_STATS = {
            stat("rawSpellDamage", "Spell Damage Raw:", ""),
            stat("rawNeutralSpellDamage", "Neut. Spell Damage Raw:", ""),
            stat("rawElementalSpellDamage", "Elem. Spell Damage Raw:", ""),
            stat("spellDamage", "Spell Damage %:", "%"),
            stat("neutralSpellDamage", "Neut. Spell Damage %:", "%"),
            stat("elementalSpellDamage", "Elem. Spell Damage %:", "%"),
            stat("rawMainAttackDamage", "Melee Damage Raw:", ""),
            stat("rawNeutralMainAttackDamage", "Neut. Melee Damage Raw:", ""),
            stat("rawElementalMainAttackDamage", "Elem. Melee Damage Raw:", ""),
            stat("mainAttackDamage", "Melee Damage %:", "%"),
            stat("neutralMainAttackDamage", "Neut. Melee Damage %:", "%"),
            stat("elementalMainAttackDamage", "Elem. Melee Damage %:", "%"),
            stat("rawDamage", "Damage Raw:", ""),
            stat("rawNeutralDamage", "Neutral Damage Raw:", ""),
            stat("rawElementalDamage", "Elemental Damage Raw:", ""),
            stat("damage", "Damage %:", "%"),
            stat("neutralDamage", "Neutral Damage %:", "%"),
            stat("elementalDamage", "Elemental Damage %:", "%")
    };
    private static final StatDisplay[] DETAILED_ELEMENTAL_STATS = elementalStats();
    private static final StatDisplay[] DETAILED_UTILITY_STATS = {
            stat("elementalDefence", "Elemental Defense %:", "%"),
            reversedStat("1stSpellCost", "1st Spell Cost %:", "%"),
            reversedStat("raw1stSpellCost", "1st Spell Cost Raw:", ""),
            reversedStat("2ndSpellCost", "2nd Spell Cost %:", "%"),
            reversedStat("raw2ndSpellCost", "2nd Spell Cost Raw:", ""),
            reversedStat("3rdSpellCost", "3rd Spell Cost %:", "%"),
            reversedStat("raw3rdSpellCost", "3rd Spell Cost Raw:", ""),
            reversedStat("4thSpellCost", "4th Spell Cost %:", "%"),
            reversedStat("raw4thSpellCost", "4th Spell Cost Raw:", ""),
            stat("rawAttackSpeed", "Attack Speed Bonus:", " tier"),
            stat("poison", "Poison:", "/3s"),
            stat("reflection", "Reflection:", "%"),
            stat("thorns", "Thorns:", "%"),
            stat("exploding", "Exploding:", "%"),
            stat("walkSpeed", "Walk Speed Bonus:", "%"),
            stat("sprint", "Sprint Bonus:", "%"),
            stat("sprintRegen", "Sprint Regen Bonus:", "%"),
            stat("jumpHeight", "Jump Height:", ""),
            stat("combatExperience", "Combat XP Bonus:", "%"),
            stat("lootBonus", "Loot Bonus:", "%"),
            stat("lootQuality", "Loot Quality:", "%"),
            stat("stealing", "Stealing:", "%"),
            stat("gatherXpBonus", "Gathering XP Bonus:", "%"),
            stat("gatherSpeed", "Gathering Speed Bonus:", "%"),
            stat("knockback", "Knockback:", "%"),
            stat("weakenEnemy", "Weaken Enemy:", "%"),
            stat("slowEnemy", "Slow Enemy:", "%"),
            stat("mainAttackRange", "Melee Range %:", "%")
    };

    private final Screen parent;
    private final ToolWorkspaceManager workspace = ToolWorkspaceManager.getInstance();
    private final String toolTabId;
    private boolean workspaceInitialized;
    private SavedBuild pendingBuild;
    private String tabName = "Build 1";
    private String restoreError = "";
    private String notice = "";
    private final WorkspaceErrorWidget workspaceErrorWidget = new WorkspaceErrorWidget();
    private List<String> abilityTreeNotices = List.of();
    private Set<String> abilityTreeNoticeNodeIds = Set.of();
    private String abilityTreeSearch = "";
    private NoticeSource noticeSource = NoticeSource.IMPORT;
    private String notifiedWorkspaceError = "";
    private int workspaceTicks;
    private final Map<BuildSlot, WynnItem> equipped = new EnumMap<>(BuildSlot.class);
    private final Map<BuildSlot, String> powderCodes = new EnumMap<>(BuildSlot.class);
    private final List<Offhand> offhands = new ArrayList<>();
    private final Map<String, WynnTome> selectedTomes = new LinkedHashMap<>();
    private final Map<String, AspectSelection> selectedAspects = new LinkedHashMap<>();
    private final Map<String, String> unresolvedEquipment = new LinkedHashMap<>();
    private final Map<String, SavedBuild.SavedTome> unresolvedTomes = new LinkedHashMap<>();
    private final Map<String, SavedBuild.SavedAspect> unresolvedAspects = new LinkedHashMap<>();
    private final List<RestoredOffhand> preservedOffhands = new ArrayList<>();
    private CharacterClass unresolvedAspectClass;
    private final Map<WynnItem, ItemStack> iconCache = new IdentityHashMap<>();
    private final Map<WynnItem, BuildCalculator.Result> offhandStatsCache = new IdentityHashMap<>();
    private final int[] assignedSkills = new int[5];
    private final AbilityTreeState abilityTreeState = new AbilityTreeState();
    private final List<ThemedButton> dynamicButtons = new ArrayList<>();
    private final List<ThemedButton> pickerButtons = new ArrayList<>();
    private final List<TextInputWidget> dynamicFields = new ArrayList<>();
    private final List<PlannerSlider> powderBoostSliders = new ArrayList<>();
    private final List<TextInputWidget> skillFields = new ArrayList<>();
    private final List<StringWidget> dynamicLabels = new ArrayList<>();
    private BuildSlot pickerSlot;
    private int pickerOffhandIndex = -1;
    private WynnItem detailItem;
    private final SmoothScroll detailScroll = new SmoothScroll();
    private int detailMaxScroll;
    private final SmoothScroll summaryScroll = new SmoothScroll();
    private final PlannerScrollbar summaryScrollbar = new PlannerScrollbar(summaryScroll, 18);
    private int summaryMaxScroll;
    private final SmoothScroll damageScroll = new SmoothScroll();
    private final PlannerScrollbar damageScrollbar = new PlannerScrollbar(damageScroll, 18);
    private int damageMaxScroll;
    private int expandedSpell = -1;
    private final List<DamageCardBounds> damageCards = new ArrayList<>();
    private int damageCacheKey = Integer.MIN_VALUE;
    private List<DamageCalculator.SpellResult> damageCache = List.of();
    private BuildCalculator.Result statsCache;
    private TextInputWidget searchField;
    private Widget pickerOverlay;
    private PlannerPickerList<WynnItem> pickerList;
    private boolean craftedSelectionOpen;
    private CraftedItemOverlay craftedItemOverlay;
    private ClassSelectorWidget classSelector;
    private ThemedButton abilityTreeWarningDismissButton;
    private ThemedButton loadTreeButton;
    private AbilityTreeWidget abilityTreeWidget;
    private Widget abilityPresetOverlayWidget;
    private AbilityPresetListWidget abilityPresetList;
    private TextInputWidget abilityPresetNameField;
    private final List<ThemedButton> abilityPresetButtons = new ArrayList<>();
    private List<SavedAbilityTree> visibleAbilityPresets = List.of();
    private AbilityPresetOverlay abilityPresetOverlay = AbilityPresetOverlay.NONE;
    private final SmoothScroll abilityPresetScroll = new SmoothScroll();
    private final SmoothScroll abilityTreeScroll = ABILITY_TREE_SCROLL;
    private final PlannerScrollbar abilityTreeScrollbar = new PlannerScrollbar(abilityTreeScroll, 32);
    private int abilityTreeMaxScroll;
    private final SmoothScroll abilitySidebarScroll = ABILITY_SIDEBAR_SCROLL;
    private final PlannerScrollbar abilitySidebarScrollbar = new PlannerScrollbar(abilitySidebarScroll, 24);
    private int abilitySidebarMaxScroll;
    private int abilitySidebarEntriesCacheKey = Integer.MIN_VALUE;
    private List<AbilitySidebarEntry> abilitySidebarEntriesCache = List.of();
    private boolean abilityTreeVisible;
    private String abilityTreeStatus = "";
    private long abilityTreeStatusUntil;
    private AbilityTreeDefinition.Archetype hoveredArchetype;
    private final Deque<SavedBuild> undoHistory = new ArrayDeque<>();
    private final Deque<SavedBuild> redoHistory = new ArrayDeque<>();
    private SavedBuild lastHistoryState;
    private BuildCalculator.SkillPointPlan skillPointPlan =
            BuildCalculator.optimizeSkillPoints(121, List.of());
    private final SmoothScroll pickerScroll = new SmoothScroll();
    private CharacterClass selectedClass = CharacterClass.ARCHER;
    private String skillPointError = "";
    private String skillPointSuccess = "";
    private int level = 121;
    private StatsView statsView = StatsView.SUMMARY;
    private SetSummaryWidget setSummaryWidget;
    private String boostSection = boostSectionSession;
    private final Set<String> selectedAbilityBoosts = new LinkedHashSet<>();
    private final Map<String, Integer> selectedPowderSpecials = new LinkedHashMap<>();
    private final int[] powderDamageBoosts = new int[5];
    private final Set<String> selectedRaidBuffs = new LinkedHashSet<>();
    private String selectedRaid = "notg";
    private int selectedPowderElement;

    public BuilderScreen(Screen parent) {
        this(parent, WorkspaceTabs.builderId());
    }

    BuilderScreen(Screen parent, String toolTabId) {
        super(Component.literal("Builder"));
        this.parent = parent;
        this.toolTabId = toolTabId;
        this.abilityTreeVisible = abilityTreeVisibleSession;
    }

    @Override
    protected boolean shouldRenderBlur() {
        return false;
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
    protected boolean shouldRenderBackground() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        damageCacheKey = Integer.MIN_VALUE;
        if (!workspaceInitialized) {
            workspaceInitialized = true;
            pendingBuild = workspace.find(toolTabId).build();
            tabName = pendingBuild.name();
        } else {
            saveWorkspace();
        }
        if (pendingBuild != null) {
            restorePendingBuild();
        }
        rebuildPlannerWidgets();
        if (lastHistoryState == null && pendingBuild == null) {
            lastHistoryState = historySnapshot();
        }
    }

    private void rebuildPlannerWidgets() {
        for (ThemedButton button : dynamicButtons) {
            removeButton(button);
        }
        dynamicButtons.clear();
        for (PlannerSlider slider : powderBoostSliders) removeRootWidget(slider);
        powderBoostSliders.clear();
        pickerButtons.clear();
        for (TextInputWidget field : dynamicFields) removeRootWidget(field);
        dynamicFields.clear();
        skillFields.clear();
        removeRootWidget(pickerOverlay);
        removeRootWidget(pickerList);
        removeRootWidget(craftedItemOverlay);
        removeRootWidget(classSelector);
        removeRootWidget(abilityTreeWidget);
        removeRootWidget(abilityPresetOverlayWidget);
        removeRootWidget(abilityPresetList);
        removeRootWidget(setSummaryWidget);
        pickerOverlay = null;
        pickerList = null;
        craftedItemOverlay = null;
        classSelector = null;
        abilityPresetOverlayWidget = null;
        abilityPresetList = null;
        abilityPresetNameField = null;
        setSummaryWidget = null;
        abilityTreeWarningDismissButton = null;
        loadTreeButton = null;
        abilityPresetButtons.clear();
        for (StringWidget label : dynamicLabels) {
            this.removeWidget(label);
        }
        dynamicLabels.clear();
        searchField = null;

        if (pendingBuild != null) {
            buildTabWidgets(layout());
            addDynamic(new ThemedButton(
                    this.width - 74, this.height - 28, 64, 20, Component.literal("Done"), this::onClose));
            return;
        }
        Layout layout = layout();
        buildTabWidgets(layout);
        for (BuildSlot slot : BuildSlot.values()) {
            SlotPosition position = slotPosition(layout, slot);
            WynnItem item = equipped.get(slot);
            int controlWidth = position.width - ITEM_INFO_WIDTH - 9;
            String displayName = item == null ? slot.label + ": Empty" : item.displayName();
            String fittedName = fitText(
                    displayName, Math.round((controlWidth - 10) / EQUIPMENT_CONTROL_TEXT_SCALE));
            Component name = Component.literal(fittedName).withStyle(
                    item == null ? ChatFormatting.GRAY : tierColor(item.tier()));
            addDynamic(new ThemedButton(
                    position.x + ITEM_INFO_WIDTH + 5, position.y + 3,
                    controlWidth, 21, name, () -> openPicker(slot))
                    .setTextScale(EQUIPMENT_CONTROL_TEXT_SCALE));

            if (!slot.powderable) {
                powderCodes.remove(slot);
                continue;
            }
            TextInputWidget powderField = textInput(
                    position.x + ITEM_INFO_WIDTH + 5, position.y + 25,
                    position.width - ITEM_INFO_WIDTH - 9, 18, "Powders");
            int powderSlots = item == null ? 0 : item.stat("powderSlots");
            powderField.setMaxLength(Math.max(1, powderSlots * 2));
            powderField.setTextScale(EQUIPMENT_INPUT_TEXT_SCALE);
            powderField.setInput(powderCodes.getOrDefault(slot, ""));
            powderField.setPlaceholder(powderSlots + " powder slots");
            powderField.setEnabled(item != null && powderSlots > 0);
            powderField.setCharacterFilter(character -> "etwfaETWFA1234567".indexOf(character) >= 0);
            powderField.setInputPredicate(text -> validPowderText(text, powderSlots));
            powderField.setOnChange(text -> {
                powderCodes.put(slot, text.toLowerCase());
                invalidateStats();
            });
            powderField.setOnBlur(ignored -> commitBuildChange());
            addDynamicField(powderField);
        }
        for (int i = 0; i < offhands.size(); i++) {
            int index = i;
            Offhand offhand = offhands.get(i);
            SlotPosition position = offhandPosition(layout, i);
            int controlWidth = position.width - ITEM_INFO_WIDTH - 9;
            int removeWidth = 20;
            int itemButtonWidth = controlWidth - removeWidth - 4;
            String fittedName = fitText(offhand.item().displayName(),
                    Math.round((itemButtonWidth - 10) / EQUIPMENT_CONTROL_TEXT_SCALE));
            addDynamic(new ThemedButton(
                    position.x + ITEM_INFO_WIDTH + 5, position.y + 3,
                    itemButtonWidth, 21, Component.literal(fittedName).withStyle(tierColor(offhand.item().tier())),
                    () -> openOffhandPicker(index))
                    .setTextScale(EQUIPMENT_CONTROL_TEXT_SCALE));
            addDynamic(new ThemedButton(
                    position.x + ITEM_INFO_WIDTH + 9 + itemButtonWidth, position.y + 3,
                    removeWidth, 20, Component.literal("x"), () -> removeOffhand(index))
                    .setHoverText(Component.literal("Remove this offhand from the build")));

            TextInputWidget powderField = textInput(
                    position.x + ITEM_INFO_WIDTH + 5, position.y + 25,
                    controlWidth, 18, "Powders");
            int powderSlots = offhand.item().stat("powderSlots");
            powderField.setMaxLength(Math.max(1, powderSlots * 2));
            powderField.setTextScale(EQUIPMENT_INPUT_TEXT_SCALE);
            powderField.setInput(offhand.powders());
            powderField.setPlaceholder(powderSlots + " powder slots");
            powderField.setEnabled(powderSlots > 0);
            powderField.setCharacterFilter(character -> "etwfaETWFA1234567".indexOf(character) >= 0);
            powderField.setInputPredicate(text -> validPowderText(text, powderSlots));
            powderField.setOnChange(text -> {
                Offhand current = offhands.get(index);
                offhands.set(index, new Offhand(current.item(), text.toLowerCase(Locale.ROOT)));
            });
            powderField.setOnBlur(ignored -> commitBuildChange());
            addDynamicField(powderField);
        }

        int skillY = layout.skillTop + 11;
        int skillCardsWidth = layout.leftWidth - 8;
        int[] currentSkills = calculateStats().skills();
        for (int i = 0; i < SKILL_NAMES.length; i++) {
            int index = i;
            int cardX = MARGIN + 4 + skillCardsWidth * i / 5;
            int skillCardWidth = skillCardsWidth * (i + 1) / 5 - skillCardsWidth * i / 5;
            TextInputWidget skillField = textInput(
                    cardX + 8, skillY + 11, skillCardWidth - 16, 20, SKILL_NAMES[i]);
            int itemBonus = currentSkills[i] - assignedSkills[i];
            skillField.setMaxLength(5);
            skillField.setCentered(true);
            skillField.setTextScale(3.0F);
            skillField.setCharacterFilter(character -> Character.isDigit(character) || character == '-');
            skillField.setInputPredicate(text -> text.matches("-?\\d{0,4}"));
            skillField.setInput(Integer.toString(assignedSkills[i] + itemBonus));
            skillField.setOnChange(text -> {
                int activeItemBonus = calculateStats().skills()[index] - assignedSkills[index];
                assignedSkills[index] = text.isEmpty() || "-".equals(text)
                        ? 0
                        : Math.clamp(Integer.parseInt(text) - activeItemBonus, 0, 999);
                invalidateStats();
                skillPointError = "";
                skillPointSuccess = "";
                refreshSkillFields(false);
            });
            skillField.setOnBlur(ignored -> {
                refreshSkillFields(true);
                commitBuildChange();
            });
            skillFields.add(skillField);
            addDynamicField(skillField);
        }
        if (offhands.isEmpty()) {
            addDynamic(new ThemedButton(
                    MARGIN + 8, layout.skillTop + layout.skillHeight - 29,
                    AUTO_ASSIGN_WIDTH, 24, Component.literal("Auto Assign"),
                    () -> autoAssignSkillPoints(false))
                    .setTextScale(1.2F));
        } else {
            addDynamic(new ThemedButton(
                    MARGIN + 8, layout.skillTop + layout.skillHeight - 29,
                    AUTO_ASSIGN_MAIN_WIDTH, 24, Component.literal("Auto SP: Main Weapon Only"),
                    () -> autoAssignSkillPoints(false))
                    .setTextScale(1.1F)
                    .setHoverText(Component.literal("Assign skill points for the main weapon only.")));
            addDynamic(new ThemedButton(
                    MARGIN + 12 + AUTO_ASSIGN_MAIN_WIDTH, layout.skillTop + layout.skillHeight - 29,
                    AUTO_ASSIGN_ALL_WIDTH, 24,
                    Component.literal("Auto SP: Main + Offhand" + (offhands.size() > 1 ? "s" : "")),
                    () -> autoAssignSkillPoints(true))
                    .setTextScale(1.1F)
                    .setHoverText(Component.literal(
                            "Assign enough skill points for the main weapon and every offhand.")));
        }

        BuilderFooterLayout footerLayout = builderFooterLayout(layout);
        if (offhands.size() < 3) {
            SlotPosition position = offhandPosition(layout, offhands.size());
            int buttonWidth = Math.min(160, position.width - 8);
            int buttonHeight = 24;
            addDynamic(new ThemedButton(
                    position.x + (position.width - buttonWidth) / 2,
                    position.y + (ITEM_ROW_HEIGHT - buttonHeight) / 2,
                    buttonWidth, buttonHeight, Component.literal("Add Offhand"),
                    () -> openOffhandPicker(offhands.size()))
                    .setTextScale(1.25F)
                    .setHoverLines(List.of(
                            Component.literal("§lOffhand info:"),
                            Component.literal("§7Offhands are supported only in the WynnExtras builder."),
                            Component.literal("§7They are excluded from stat and damage calculations."),
                            Component.literal("§7They are not available when opening the build in WynnBuilder"),
                            Component.literal("§7using the Browser button in the bottom right."))));
        }

        AbilityTreeLayout treeLayout = abilityTreeLayout(layout);
        int viewSwitchX = abilityTreeVisible
                ? treeLayout.treeLeft() + PANEL_CONTROL_INSET
                : layout.middleX + PANEL_CONTROL_INSET;
        int viewSwitchWidth = abilityTreeVisible
                ? treeLayout.treeWidth() - PANEL_CONTROL_INSET * 2
                : layout.middleWidth - PANEL_CONTROL_INSET * 2;
        int viewSwitchY = layout.equipmentTop + PANEL_CONTROL_INSET;
        addDynamic(new ThemedButton(
                viewSwitchX, viewSwitchY, viewSwitchWidth, VIEW_SWITCH_HEIGHT,
                Component.literal(abilityTreeVisible
                        ? "Switch to Stats & Damage"
                        : "Switch to Ability Tree"),
                () -> setAbilityTreeVisible(!abilityTreeVisible))
                .setTextScale(STATS_TEXT_SCALE));

        if (!abilityTreeVisible) {
            List<WynnBuilderSetBonuses.ActiveSet> activeSets =
                    WynnBuilderSetBonuses.activeSets(calculateStats().activeItems());
            if (activeSets.isEmpty() && statsView == StatsView.SETS) statsView = StatsView.SUMMARY;
            int summaryButtonGap = PANEL_CONTROL_GAP;
            int summaryButtonCount = activeSets.isEmpty() ? 2 : 3;
            int summaryButtonWidth = (layout.middleWidth - PANEL_CONTROL_INSET * 2
                    - summaryButtonGap * (summaryButtonCount - 1)) / summaryButtonCount;
            addDynamic(new ThemedButton(
                    layout.middleX + PANEL_CONTROL_INSET,
                    layout.equipmentTop + PANEL_CONTROL_INSET + VIEW_SWITCH_OFFSET,
                    summaryButtonWidth, SECONDARY_BUTTON_HEIGHT,
                    Component.literal("Summary"), () -> selectStatsView(StatsView.SUMMARY))
                    .setSelected(statsView == StatsView.SUMMARY).setSelectedBorderHighlight()
                    .setTextScale(SECONDARY_BUTTON_TEXT_SCALE));
            addDynamic(new ThemedButton(
                    layout.middleX + PANEL_CONTROL_INSET + summaryButtonWidth + summaryButtonGap,
                    layout.equipmentTop + PANEL_CONTROL_INSET + VIEW_SWITCH_OFFSET,
                    summaryButtonWidth, SECONDARY_BUTTON_HEIGHT,
                    Component.literal("Detailed"), () -> selectStatsView(StatsView.DETAILED))
                    .setSelected(statsView == StatsView.DETAILED).setSelectedBorderHighlight()
                    .setTextScale(SECONDARY_BUTTON_TEXT_SCALE));
            if (!activeSets.isEmpty()) {
                addDynamic(new ThemedButton(
                        layout.middleX + PANEL_CONTROL_INSET
                                + (summaryButtonWidth + summaryButtonGap) * 2,
                        layout.equipmentTop + PANEL_CONTROL_INSET + VIEW_SWITCH_OFFSET,
                        summaryButtonWidth, SECONDARY_BUTTON_HEIGHT,
                        Component.literal("Sets"), () -> selectStatsView(StatsView.SETS))
                        .setSelected(statsView == StatsView.SETS).setSelectedBorderHighlight()
                        .setTextScale(SECONDARY_BUTTON_TEXT_SCALE));
                if (statsView == StatsView.SETS) {
                    setSummaryWidget = new SetSummaryWidget(activeSets);
                    addRootWidget(setSummaryWidget);
                }
            }
        }
        int footerY = this.height - MARGIN - SECONDARY_BUTTON_HEIGHT;
        int footerGap = 4;
        int footerX = footerLayout.buttonX();
        int footerButtonWidth = footerLayout.buttonWidth();
        addDynamic(new ThemedButton(
                footerX, footerY, footerButtonWidth, SECONDARY_BUTTON_HEIGHT,
                Component.literal("Import"), this::importWynnBuilderLink)
                .setTextScale(SECONDARY_BUTTON_TEXT_SCALE));
        addDynamic(new ThemedButton(
                footerX + footerButtonWidth + footerGap, footerY, footerButtonWidth, SECONDARY_BUTTON_HEIGHT,
                Component.literal("WynnBuilder"), this::openInWynnBuilder)
                .setTextScale(SECONDARY_BUTTON_TEXT_SCALE)
                .setHoverLines(List.of(
                        Component.literal("WynnBuilder link export"),
                        Component.empty(),
                        Component.literal("Included:").withStyle(ChatFormatting.GRAY),
                        Component.literal("\u2714 Equipment and Powders").withStyle(ChatFormatting.GREEN),
                        Component.literal("\u2714 Level and Skill Points").withStyle(ChatFormatting.GREEN),
                        Component.literal("\u2714 Tomes, Aspects and Ability Tree").withStyle(ChatFormatting.GREEN),
                        Component.empty(),
                        Component.literal("Not included:").withStyle(ChatFormatting.GRAY),
                        Component.literal("\u2716 Offhands").withStyle(ChatFormatting.RED),
                        Component.literal("\u2716 Ability Boosts").withStyle(ChatFormatting.RED),
                        Component.literal("\u2716 Powder Specials").withStyle(ChatFormatting.RED),
                        Component.literal("\u2716 Raid Buffs").withStyle(ChatFormatting.RED))));
        addDynamic(new ThemedButton(
                footerX + (footerButtonWidth + footerGap) * 2, footerY,
                footerButtonWidth, SECONDARY_BUTTON_HEIGHT,
                Component.literal("Share"), this::copyWynnBuilderLink)
                .setTextScale(SECONDARY_BUTTON_TEXT_SCALE)
                .setHoverText(Component.literal("Copy the current build as a WynnBuilder link to the clipboard.")));
        addDynamic(new ThemedButton(
                footerX + (footerButtonWidth + footerGap) * 3, footerY,
                footerButtonWidth, SECONDARY_BUTTON_HEIGHT,
                Component.literal("Saved Builds"), this::openSavedBuilds)
                .setTextScale(SECONDARY_BUTTON_TEXT_SCALE));
        addDynamic(new ThemedButton(
                footerX + (footerButtonWidth + footerGap) * 4, footerY,
                footerButtonWidth, SECONDARY_BUTTON_HEIGHT,
                Component.literal("Save Build"), this::openSaveBuild)
                .setTextScale(SECONDARY_BUTTON_TEXT_SCALE));
        int doneX = footerX + (footerButtonWidth + footerGap) * 5;
        addDynamic(new ThemedButton(
                doneX, footerY, footerLayout.buttonRight() - doneX, SECONDARY_BUTTON_HEIGHT,
                Component.literal("Close"), this::onClose)
                .setTextScale(SECONDARY_BUTTON_TEXT_SCALE));

        int boostButtonY = layout.boostTop + 4;
        int boostButtonGap = 3;
        int boostButtonWidth = (layout.leftWidth - 10 - boostButtonGap * 4) / 5;
        addBoostButton(0, boostButtonY, boostButtonWidth, boostButtonGap,
                "Aspects", () -> selectBoostSection("Aspects"));
        addBoostButton(1, boostButtonY, boostButtonWidth, boostButtonGap,
                "Tomes", () -> selectBoostSection("Tomes"));
        addBoostButton(2, boostButtonY, boostButtonWidth, boostButtonGap,
                "Ability Boosts", () -> selectBoostSection("Ability Boosts"));
        addBoostButton(3, boostButtonY, boostButtonWidth, boostButtonGap,
                "Powder Specials", () -> selectBoostSection("Powder Specials"));
        addBoostButton(4, boostButtonY, boostButtonWidth, boostButtonGap,
                "Raid Buffs", () -> selectBoostSection("Raid Buffs"));
        buildBoostWidgets(layout);
        if (abilityTreeVisible) {
            buildAbilityTreeWidgets(layout);
        } else {
            abilityPresetOverlay = AbilityPresetOverlay.NONE;
        }
        if (pickerOpen()) {
            for (ThemedButton button : dynamicButtons) button.setEnabled(false);
            for (PlannerSlider slider : powderBoostSliders) slider.setEnabled(false);
            for (TextInputWidget field : dynamicFields) {
                field.setEnabled(false);
                field.setDisabledTooltip(null);
                field.setFocusedColor(CustomColor.fromInt(UiTheme.SURFACE));
            }
            if (classSelector != null) classSelector.setEnabled(false);
            if (abilityTreeWidget != null) abilityTreeWidget.setVisible(false);
            if (craftedSelectionOpen) {
                int offhandIndex = pickerOffhandIndex;
                BuildSlot slot = pickerSlot;
                craftedItemOverlay = new CraftedItemOverlay(
                        this, pickerSearchType(), pickerSlotId(), currentPickerItem(),
                        item -> equipPickerItem(slot, offhandIndex, item),
                        this::closeCraftedSelection, width, height);
                addRootWidget(craftedItemOverlay);
                craftedItemOverlay.inputFields().forEach(this::addDynamicField);
            } else {
                pickerOverlay = new PickerOverlay();
                addRootWidget(pickerOverlay);
                buildPickerWidgets();
            }
        }
    }

    private void buildPickerWidgets() {
        int pickerWidth = pickerWidth();
        int pickerHeight = pickerHeight();
        int left = (this.width - pickerWidth) / 2;
        int top = (this.height - pickerHeight) / 2;

        searchField = textInput(
                left + PICKER_PADDING, top + PICKER_SEARCH_TOP,
                pickerWidth - PICKER_PADDING * 2, PICKER_SEARCH_HEIGHT,
                "Search " + pickerLabel().toLowerCase(Locale.ROOT) + "...");
        searchField.setMaxLength(100);
        searchField.setTextScale(PICKER_SEARCH_TEXT_SCALE);
        searchField.setTextOffset(12, 16);
        searchField.setOnChange(query -> {
            pickerScroll.jump(0.0F);
            rebuildPickerResults(left, top, pickerWidth);
        });
        addDynamicField(searchField);
        setFocusedWidget(searchField);

        addPicker(new ThemedButton(
                left + pickerWidth - PICKER_PADDING - 96,
                top + pickerHeight - PICKER_BUTTON_HEIGHT - 12,
                96, PICKER_BUTTON_HEIGHT, Component.literal("Cancel"), () -> {
                    closePicker();
                    rebuildPlannerWidgets();
                }).setTextScale(PICKER_TEXT_SCALE));
        if (currentPickerItem() != null) {
            addPicker(new ThemedButton(
                    left + PICKER_PADDING, top + pickerHeight - PICKER_BUTTON_HEIGHT - 12,
                    96, PICKER_BUTTON_HEIGHT, Component.literal("Remove"), () -> {
                        removePickerItem();
                        rebuildPlannerWidgets();
                    }).setTextScale(PICKER_TEXT_SCALE));
        }
        addPicker(new ThemedButton(
                left + PICKER_PADDING + (currentPickerItem() == null ? 0 : 108), top + pickerHeight - PICKER_BUTTON_HEIGHT - 12,
                116, PICKER_BUTTON_HEIGHT, Component.literal("Crafted"), () -> {
                    craftedSelectionOpen = true;
                    rebuildPlannerWidgets();
                }).setTextScale(PICKER_TEXT_SCALE));
        rebuildPickerResults(left, top, pickerWidth);
    }

    private void rebuildPickerResults(int left, int top, int pickerWidth) {
        if (!pickerOpen()) return;
        List<WynnItem> results = ItemDatabase.getInstance()
                .searchItems(searchField == null ? "" : searchField.getInput(), pickerSearchType());
        List<PlannerPickerList.Row<WynnItem>> rows = new ArrayList<>();
        if (pickerOffhandIndex >= 0) {
            results.stream()
                    .filter(item -> CharacterClass.fromWeaponSubtype(item.subType()) == selectedClass)
                    .filter(item -> offhands.stream().noneMatch(offhand -> offhand.item().reference().equals(item.reference()))
                            || currentPickerItem() != null
                            && currentPickerItem().reference().equals(item.reference()))
                    .forEach(item -> rows.add(PlannerPickerList.Row.value(item, PICKER_ROW_HEIGHT)));
        } else if (pickerSlot == BuildSlot.WEAPON) {
            List<WynnItem> active = results.stream()
                    .filter(item -> CharacterClass.fromWeaponSubtype(item.subType()) == selectedClass).toList();
            List<WynnItem> others = results.stream()
                    .filter(item -> CharacterClass.fromWeaponSubtype(item.subType()) != selectedClass).toList();
            if (!active.isEmpty()) {
                rows.add(PlannerPickerList.Row.heading(selectedClass.displayName() + " weapons", PICKER_HEADING_HEIGHT));
                active.forEach(item -> rows.add(PlannerPickerList.Row.value(item, PICKER_ROW_HEIGHT)));
            }
            if (!others.isEmpty()) {
                rows.add(PlannerPickerList.Row.heading("Other classes", PICKER_HEADING_HEIGHT));
                others.forEach(item -> rows.add(PlannerPickerList.Row.value(item, PICKER_ROW_HEIGHT)));
            }
        } else {
            results.forEach(item -> rows.add(PlannerPickerList.Row.value(item, PICKER_ROW_HEIGHT)));
        }
        int listHeight = Math.max(PICKER_ROW_HEIGHT, pickerHeight() - PICKER_LIST_TOP - PICKER_LIST_BOTTOM);
        if (pickerList == null) {
            pickerList = new PlannerPickerList<>(left + PICKER_PADDING, top + PICKER_LIST_TOP,
                    pickerWidth - PICKER_PADDING * 2, listHeight, rows,
                    pickerScroll, PICKER_TEXT_SCALE, this::renderPickerRow,
                    (context, item, mouseX, mouseY) -> renderItemTooltip(
                            context, item, mouseX, mouseY, false),
                    this::equipSelectedPickerItem);
            addRootWidget(pickerList);
        } else {
            pickerList.setRows(rows);
        }
    }

    private void equipItem(BuildSlot slot, WynnItem item) {
        unresolvedEquipment.remove(slot.name());
        if (slot == BuildSlot.WEAPON) {
            CharacterClass weaponClass = CharacterClass.fromWeaponSubtype(item.subType());
            if (selectedClass != weaponClass) {
                clearClassSpecificUnresolvedSelections();
                selectedAspects.clear();
                offhands.clear();
            }
            selectedClass = weaponClass;
        }
        equipped.put(slot, item);
        String powders = powderCodes.getOrDefault(slot, "");
        powderCodes.put(slot, powders.substring(0, Math.min(powders.length(), item.stat("powderSlots") * 2)));
        recalculateSkillPointPlan();
        closePicker();
        rebuildPlannerWidgets();
        commitBuildChange();
    }

    private void openPicker(BuildSlot slot) {
        pickerSlot = slot;
        pickerOffhandIndex = -1;
        pickerScroll.jump(0.0F);
        rebuildPlannerWidgets();
    }

    private void openOffhandPicker(int index) {
        closePicker();
        pickerOffhandIndex = index;
        pickerScroll.jump(0.0F);
        rebuildPlannerWidgets();
    }

    private void equipSelectedPickerItem(WynnItem item) {
        equipPickerItem(pickerSlot, pickerOffhandIndex, item);
    }

    private void equipPickerItem(BuildSlot slot, int offhandIndex, WynnItem item) {
        if (offhandIndex >= 0) {
            equipOffhand(offhandIndex, item);
        } else {
            equipItem(slot, item);
        }
    }

    private void equipOffhand(int index, WynnItem item) {
        if (index < 0 || index > offhands.size() || index >= 3
                || !"weapon".equals(item.type())
                || CharacterClass.fromWeaponSubtype(item.subType()) != selectedClass
                || hasDuplicateOffhand(item, index)) {
            return;
        }
        if (index == offhands.size()) {
            preservedOffhands.stream().filter(entry -> entry.resolvedReference == null).findFirst()
                    .ifPresent(preservedOffhands::remove);
            offhands.add(new Offhand(item, ""));
        } else {
            Offhand current = offhands.get(index);
            String powders = current.powders().substring(
                    0, Math.min(current.powders().length(), item.stat("powderSlots") * 2));
            offhands.set(index, new Offhand(item, powders));
        }
        recalculateSkillPointPlan();
        closePicker();
        rebuildPlannerWidgets();
        commitBuildChange();
    }

    private boolean hasDuplicateOffhand(WynnItem item, int replacedIndex) {
        for (int i = 0; i < offhands.size(); i++) {
            if (i != replacedIndex && offhands.get(i).item().reference().equals(item.reference())) return true;
        }
        return false;
    }

    private void removeOffhand(int index) {
        if (index < 0 || index >= offhands.size()) return;
        offhands.remove(index);
        recalculateSkillPointPlan();
        commitBuildChange();
        rebuildPlannerWidgets();
    }

    private void removePickerItem() {
        if (pickerOffhandIndex >= 0) {
            int index = pickerOffhandIndex;
            closePicker();
            removeOffhand(index);
            return;
        }
        if (pickerSlot == BuildSlot.WEAPON) {
            clearClassSpecificUnresolvedSelections();
            selectedAspects.clear();
        }
        unresolvedEquipment.remove(pickerSlot.name());
        equipped.remove(pickerSlot);
        powderCodes.remove(pickerSlot);
        recalculateSkillPointPlan();
        closePicker();
        commitBuildChange();
    }

    private boolean pickerOpen() {
        return pickerSlot != null || pickerOffhandIndex >= 0;
    }

    private void closePicker() {
        craftedSelectionOpen = false;
        pickerSlot = null;
        pickerOffhandIndex = -1;
        pickerScroll.jump(0.0F);
    }

    private void closeCraftedSelection() {
        craftedSelectionOpen = false;
        rebuildPlannerWidgets();
    }

    private String pickerLabel() {
        return pickerOffhandIndex >= 0 ? "Offhand" : pickerSlot.label;
    }

    private String pickerSearchType() {
        return pickerOffhandIndex >= 0 ? "weapon" : pickerSlot.searchType;
    }

    private String pickerSlotId() {
        return pickerOffhandIndex >= 0 ? "OFFHAND_" + (pickerOffhandIndex + 1) : pickerSlot.name();
    }

    private WynnItem currentPickerItem() {
        if (pickerOffhandIndex >= 0) {
            return pickerOffhandIndex < offhands.size() ? offhands.get(pickerOffhandIndex).item() : null;
        }
        return equipped.get(pickerSlot);
    }

    private void addBoostButton(
            int index,
            int y,
            int width,
            int gap,
            String label,
            Runnable action
    ) {
        addDynamic(new ThemedButton(
                MARGIN + 5 + index * (width + gap), y, width, 28,
                Component.literal(fitText(label, Math.round((width - 8) / BOOST_TAB_TEXT_SCALE))), action)
                .setSelected(label.equals(boostSection))
                .setSelectedBorderHighlight()
                .setTextScale(BOOST_TAB_TEXT_SCALE));
    }

    private void selectBoostSection(String section) {
        if (section.equals(boostSection)) return;
        boostSection = section;
        boostSectionSession = section;
        rebuildPlannerWidgets();
    }

    private void buildBoostWidgets(Layout layout) {
        int top = layout.boostTop + 37;
        int bottom = layout.boostTop + layout.boostHeight - 5;
        int width = layout.leftWidth - 10;
        switch (boostSection) {
            case "Aspects" -> buildAspectWidgets(top, bottom, width);
            case "Tomes" -> buildTomeWidgets(top, bottom, width);
            case "Ability Boosts" -> buildAbilityBoostWidgets(top, bottom, width);
            case "Powder Specials" -> buildPowderSpecialWidgets(top, bottom, width);
            case "Raid Buffs" -> buildRaidBuffWidgets(top, bottom, width);
            default -> {
            }
        }
    }

    private void buildTomeWidgets(int top, int bottom, int width) {
        int columns = 2;
        int rows = (TOME_SLOTS.length + columns - 1) / columns;
        int gap = 4;
        int cellWidth = (width - gap) / columns;
        int clearWidth = 26;
        int availableHeight = bottom - top - gap * (rows - 1);
        for (int index = 0; index < TOME_SLOTS.length; index++) {
            TomeSlot slot = TOME_SLOTS[index];
            WynnTome selected = selectedTomes.get(slot.key());
            String label = selected == null ? "Empty " + slot.label() : selected.displayName();
            int row = index / columns;
            int rowTop = top + row * availableHeight / rows + row * gap;
            int rowHeight = (row + 1) * availableHeight / rows - row * availableHeight / rows;
            int cellX = MARGIN + 5 + index % columns * (cellWidth + gap);
            int selectWidth = cellWidth - clearWidth - gap;
            ThemedButton button = new ThemedButton(
                    cellX, rowTop, selectWidth, rowHeight,
                    Component.literal(fitText(label, Math.round((selectWidth - 38) / BOOST_TEXT_SCALE))),
                    () -> openTomeChoice(slot))
                    .setIcon(TOME_ICONS, 64, 0, 80, 16)
                    .setTextScale(BOOST_TEXT_SCALE)
                    .setTextColor(selected == null ? UiTheme.MUTED : tierRgb(selected.tier()));
            if (selected != null) button.setHoverLines(tomeTooltip(selected));
            addDynamic(button);
            ThemedButton clearButton = new ThemedButton(
                    cellX + selectWidth + gap, rowTop, clearWidth, rowHeight,
                    Component.literal("x"), () -> clearTomeSlot(slot.key()));
            clearButton.setEnabled(selected != null);
            addDynamic(clearButton.setHoverText(Component.literal("Clear this tome slot")));
        }
    }

    private void buildAspectWidgets(int top, int bottom, int width) {
        int gap = 5;
        int rowHeight = Math.max(30, (bottom - top - gap * 4) / 5);
        CharacterClass abilityClass = selectedAbilityClass();
        CraftingChoiceScreen.ChoiceIcon icon = aspectIcon(abilityClass);
        for (int index = 0; index < 5; index++) {
            int aspectIndex = index;
            String slot = "aspect" + (index + 1);
            AspectSelection selected = selectedAspects.get(slot);
            String label = selected == null ? "Empty Aspect" : selected.aspect().displayName();
            int tierWidth = 44;
            int clearWidth = 30;
            int selectWidth = width - tierWidth - clearWidth - gap * 2;
            ThemedButton button = new ThemedButton(
                    MARGIN + 5, top + index * (rowHeight + gap),
                    selectWidth, rowHeight,
                    Component.literal(fitText(label,
                            Math.round((selectWidth - 38) / BOOST_TEXT_SCALE))),
                    () -> openAspectChoice(aspectIndex))
                    .setIcon(icon.texture(), icon.u(), icon.v(), icon.textureWidth(), icon.textureHeight())
                    .setTextScale(BOOST_TEXT_SCALE)
                    .setTextColor(selected == null ? UiTheme.MUTED : tierRgb(selected.aspect().rarity()));
            button.setEnabled(abilityClass != null);
            if (selected != null) button.setHoverLines(aspectTooltip(selected.aspect(), selected.tier()));
            else if (abilityClass == null) button.setHoverText(Component.literal("Equip a weapon to choose aspects"));
            addDynamic(button);
            ThemedButton tierButton = new ThemedButton(
                    MARGIN + 5 + selectWidth + gap, top + index * (rowHeight + gap), tierWidth, rowHeight,
                    Component.literal(selected == null ? "T-" : "T" + selected.tier()),
                    () -> cycleAspectTierInline(slot)).setTextScale(1.35F);
            tierButton.setEnabled(selected != null);
            addDynamic(tierButton.setHoverText(Component.literal("Cycle this aspect's tier")));
            ThemedButton clearButton = new ThemedButton(
                    MARGIN + 5 + selectWidth + gap + tierWidth + gap,
                    top + index * (rowHeight + gap), clearWidth, rowHeight,
                    Component.literal("x"), () -> clearAspectSlot(slot));
            clearButton.setEnabled(selected != null);
            addDynamic(clearButton.setHoverText(Component.literal("Clear this aspect slot")));
        }
    }

    private void clearTomeSlot(String slot) {
        selectTome(slot, null);
        invalidateStats();
        commitBuildChange();
        rebuildPlannerWidgets();
    }

    private void clearAspectSlot(String slot) {
        selectAspect(slot, null);
        invalidateStats();
        commitBuildChange();
        rebuildPlannerWidgets();
    }

    private void cycleAspectTierInline(String slot) {
        AspectSelection selection = selectedAspects.get(slot);
        if (selection == null) return;
        int tier = selection.tier() >= selection.aspect().tiers().size() ? 1 : selection.tier() + 1;
        selectAspect(slot, new AspectSelection(selection.aspect(), tier));
        commitBuildChange();
        rebuildPlannerWidgets();
    }

    private void openTomeChoice(TomeSlot slot) {
        List<WynnTome> tomes = TomeDatabase.getInstance().search(slot.type(), "").stream()
                .sorted(java.util.Comparator.comparingInt((WynnTome tome) -> rarityRank(tome.tier()))
                        .thenComparing(WynnTome::displayName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        List<CraftingChoiceScreen.Choice> choices = new ArrayList<>();
        choices.add(new CraftingChoiceScreen.Choice(-1, "Clear slot", "Remove the selected tome."));
        for (int index = 0; index < tomes.size(); index++) {
            WynnTome tome = tomes.get(index);
            choices.add(new CraftingChoiceScreen.Choice(
                    index, tome.displayName(), "Level " + tome.level(), tierRgb(tome.tier()),
                    new CraftingChoiceScreen.ChoiceIcon(TOME_ICONS, 64, 0, 80, 16), tomeTooltip(tome)));
        }
        minecraft.gui.setScreen(new CraftingChoiceScreen(this, "Choose " + slot.label(), choices, choice -> {
            selectTome(slot.key(), choice.id() < 0 ? null : tomes.get(choice.id()));
            invalidateStats();
            commitBuildChange();
        }));
    }

    private CraftingChoiceScreen.ChoiceIcon aspectIcon(CharacterClass abilityClass) {
        int sourceX = switch (abilityClass == null ? CharacterClass.UNKNOWN : abilityClass) {
            case WARRIOR -> 0;
            case ASSASSIN -> 16;
            case MAGE -> 32;
            case ARCHER -> 48;
            case SHAMAN -> 64;
            case UNKNOWN -> 48;
        };
        return new CraftingChoiceScreen.ChoiceIcon(ASPECT_ICONS, sourceX, 0, 96, 16);
    }

    private List<Component> aspectTooltip(WynnAspect aspect, int tier) {
        var apiAspect = AspectUtils.findApiAspectByName(aspect.displayName());
        if (apiAspect != null) {
            ItemStack stack = AspectUtils.toItemStack(apiAspect, false, tier);
            if (!stack.isEmpty()) {
                List<Component> tooltip = new ArrayList<>(stack.getTooltipLines(
                        Item.TooltipContext.EMPTY, MinecraftUtils.player(), TooltipFlag.NORMAL));
                if (!tooltip.isEmpty()) {
                    tooltip.set(0, tooltip.getFirst().copy().append(
                            Component.literal(" Tier " + romanNumeral(tier)).withStyle(ChatFormatting.GRAY)
                                    .withStyle(style -> style.withItalic(false))));
                    return List.copyOf(tooltip);
                }
            }
        }

        WynnAspect.Tier selectedTier = aspect.tier(tier);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(aspect.displayName()).withStyle(style -> style.withColor(tierRgb(aspect.rarity())))
                .append(Component.literal(" Tier " + romanNumeral(tier)).withStyle(ChatFormatting.GRAY)
                        .withStyle(style -> style.withItalic(false))));
        lines.add(Component.empty());
        StringBuilder line = new StringBuilder();
        for (String word : selectedTier.description().split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && font.width(candidate) > 300) {
                lines.add(Component.literal(line.toString()).withStyle(ChatFormatting.WHITE));
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        if (!line.isEmpty()) lines.add(Component.literal(line.toString()).withStyle(ChatFormatting.WHITE));
        return List.copyOf(lines);
    }

    private List<Component> tomeTooltip(WynnTome tome) {
        WynnDataService.ItemData apiTome = resolveTomeData(tome);
        if (apiTome != null) return lootPoolTomeTooltip(tome, apiTome);

        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(tome.displayName()).withStyle(style -> style.withColor(tierRgb(tome.tier()))));
        lines.add(Component.literal(tome.tier() + " Tome - Level " + tome.level()).withStyle(ChatFormatting.GRAY));
        if (!tome.identifications().isEmpty()) lines.add(Component.empty());
        tome.identifications().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            int value = entry.getValue();
            Component line = Component.literal(IdentificationUnits.format(entry.getKey(), value) + " ")
                    .withStyle(value >= 0 ? ChatFormatting.GREEN : ChatFormatting.RED)
                    .append(Component.literal(readableIdentification(entry.getKey())).withStyle(ChatFormatting.GRAY));
            lines.add(line);
        });
        return List.copyOf(lines);
    }

    private static WynnDataService.ItemData resolveTomeData(WynnTome tome) {
        WynnDataService data = WynnDataService.getInstance();
        WynnDataService.ItemData resolved = data.resolveItem(
                new WynnDataService.ItemSelector(tome.displayName(), "tome", null, tome.tier())).orElse(null);
        if (resolved != null) return resolved;

        List<WynnDataService.ItemData> matches = data.findByDisplayName(tome.displayName()).stream()
                .filter(item -> "tome".equalsIgnoreCase(item.type()))
                .filter(item -> tome.tier().equalsIgnoreCase(item.tier()))
                .toList();
        return matches.stream()
                .filter(item -> tome.displayName().equalsIgnoreCase(item.internalName()))
                .findFirst()
                .orElse(matches.isEmpty() ? null : matches.getFirst());
    }

    private List<Component> lootPoolTomeTooltip(WynnTome tome, WynnDataService.ItemData apiTome) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(tome.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        String tier = formatTomeType(apiTome.tier());
        String subtype = formatTomeType(apiTome.subType());
        if (!tier.isBlank() || !subtype.isBlank()) {
            lines.add(Component.literal((tier + " " + subtype).trim()).withStyle(ChatFormatting.GRAY));
        }
        String apiLevel = apiTome.requirements().get("level");
        if (apiLevel != null || tome.level() > 0 || apiTome.requirements().containsKey("classRequirement")) {
            lines.add(Component.empty());
            String level = apiLevel != null ? apiLevel : Integer.toString(tome.level());
            lines.add(Component.literal("Combat Lv. Min: ").withStyle(ChatFormatting.GRAY).append(Component.literal(level)));
            addTomeRequirement(lines, apiTome.requirements(), "classRequirement", "Class Req");
        }
        if (!apiTome.identifications().isEmpty()) {
            lines.add(Component.empty());
            for (Map.Entry<String, WynnDataService.StatValue> entry : apiTome.identifications().entrySet()) {
                String value = formatTomeStat(entry.getValue(), entry.getKey());
                lines.add(Component.literal(value + " ").withStyle(value.startsWith("-")
                                ? ChatFormatting.RED : ChatFormatting.GREEN)
                        .append(Component.literal(lootPoolIdentificationName(entry.getKey())).withStyle(ChatFormatting.GRAY)));
            }
        }
        return List.copyOf(lines);
    }

    private static String formatTomeType(String value) {
        if (value == null || value.isBlank()) return "";
        String spaced = value.replaceAll("([a-z])([A-Z])", "$1 $2")
                .replace('_', ' ')
                .replace('-', ' ');
        return Arrays.stream(spaced.split("\\s+"))
                .filter(part -> !part.isBlank())
                .map(part -> Character.toUpperCase(part.charAt(0)) + part.substring(1))
                .collect(Collectors.joining(" "));
    }

    private static void addTomeRequirement(
            List<Component> lines, Map<String, String> requirements, String key, String label
    ) {
        String value = requirements.get(key);
        if (value != null) {
            lines.add(Component.literal(label + ": ").withStyle(ChatFormatting.GRAY).append(Component.literal(value)));
        }
    }

    private static String formatTomeStat(WynnDataService.StatValue value, String key) {
        String suffix = switch (IdentificationUnits.unit(key)) {
            case PERCENT -> "%";
            case PER_FIVE_SECONDS -> "/5s";
            case PER_FOUR_SECONDS -> "/4s";
            case PER_THREE_SECONDS -> "/3s";
            case BLOCKS -> " blocks";
            case RAW -> "";
        };
        if (value.isRange()) {
            return signedNumber(value.minimum()) + suffix + " to " + signedNumber(value.maximum()) + suffix;
        }
        if (value.raw() != null) return signedNumber(value.raw()) + suffix;
        if (value.value() != null) return signedNumber(value.value()) + suffix;
        return "";
    }

    private static String signedNumber(double value) {
        String number = value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
        return value > 0 ? "+" + number : number;
    }

    private static String lootPoolIdentificationName(String key) {
        Map<String, String> special = Map.of(
                "healthRegenRaw", "Health Regen",
                "healthRegen", "Health Regen",
                "manaRegen", "Mana Regen",
                "manaSteal", "Mana Steal",
                "lifeSteal", "Life Steal",
                "rawAttackSpeed", "Attack Speed",
                "raw1stSpellCost", "1st Spell Cost",
                "raw2ndSpellCost", "2nd Spell Cost",
                "raw3rdSpellCost", "3rd Spell Cost",
                "raw4thSpellCost", "4th Spell Cost");
        if (special.containsKey(key)) return special.get(key);
        String name = readableIdentification(key);
        return key.startsWith("raw") ? name.substring(Math.min(4, name.length())).trim() : name;
    }

    private static String romanNumeral(int number) {
        return switch (number) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> Integer.toString(number);
        };
    }

    private static String readableIdentification(String key) {
        if (key == null || key.isBlank()) return "";
        String spaced = key.replaceAll("([a-z])([A-Z])", "$1 $2");
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private String setBonusName(String key) {
        String skillName = switch (key) {
            case "str" -> "Strength";
            case "dex" -> "Dexterity";
            case "int" -> "Intelligence";
            case "def" -> "Defense";
            case "agi" -> "Agility";
            default -> null;
        };
        if (skillName != null) return skillName;
        String[] spells = spellNames();
        if (key.endsWith("1stSpellCost")) return spells[1] + " Cost";
        if (key.endsWith("2ndSpellCost")) return spells[2] + " Cost";
        if (key.endsWith("3rdSpellCost")) return spells[3] + " Cost";
        if (key.endsWith("4thSpellCost")) return spells[4] + " Cost";
        return readableIdentification(key);
    }

    private static int compareSetBonuses(Map.Entry<String, Integer> left, Map.Entry<String, Integer> right) {
        int skillComparison = Integer.compare(setSkillOrder(left.getKey()), setSkillOrder(right.getKey()));
        return skillComparison != 0 ? skillComparison : left.getKey().compareTo(right.getKey());
    }

    private static int setSkillOrder(String key) {
        return switch (key) {
            case "str" -> 0;
            case "dex" -> 1;
            case "int" -> 2;
            case "def" -> 3;
            case "agi" -> 4;
            default -> 5;
        };
    }

    private static int rarityRank(String rarity) {
        return switch (rarity.toLowerCase(Locale.ROOT)) {
            case "mythic" -> 0;
            case "fabled" -> 1;
            case "legendary" -> 2;
            case "rare" -> 3;
            case "unique" -> 4;
            default -> 5;
        };
    }

    private void openAspectChoice(int index) {
        CharacterClass abilityClass = selectedAbilityClass();
        if (abilityClass == null) return;
        String slot = "aspect" + (index + 1);
        List<WynnAspect> aspects = AspectDatabase.getInstance().search(abilityClass, "").stream()
                .filter(aspect -> selectedAspects.entrySet().stream()
                        .noneMatch(entry -> !entry.getKey().equals(slot)
                                && entry.getValue().aspect().id() == aspect.id()))
                .filter(aspect -> !"Mythic".equalsIgnoreCase(aspect.rarity())
                        || selectedAspects.entrySet().stream().noneMatch(entry -> !entry.getKey().equals(slot)
                                && "Mythic".equalsIgnoreCase(entry.getValue().aspect().rarity())))
                .toList();
        List<CraftingChoiceScreen.Choice> choices = new ArrayList<>();
        choices.add(new CraftingChoiceScreen.Choice(-1, "Clear slot", "Remove the selected aspect."));
        for (int choiceIndex = 0; choiceIndex < aspects.size(); choiceIndex++) {
            WynnAspect aspect = aspects.get(choiceIndex);
            CraftingChoiceScreen.ChoiceIcon icon = aspectIcon(abilityClass);
            choices.add(new CraftingChoiceScreen.Choice(
                    choiceIndex, aspect.displayName(), aspect.rarity() + " - " + aspect.tiers().size() + " tiers",
                    tierRgb(aspect.rarity()), icon,
                    aspectTooltip(aspect, aspect.tiers().size())));
        }
        minecraft.gui.setScreen(new CraftingChoiceScreen(this, "Choose Aspect " + (index + 1), choices, choice -> {
            if (choice.id() < 0) {
                selectAspect(slot, null);
            } else {
                WynnAspect aspect = aspects.get(choice.id());
                selectAspect(slot, new AspectSelection(aspect, aspect.tiers().size()));
            }
            invalidateStats();
            commitBuildChange();
        }));
    }

    private void buildAbilityBoostWidgets(int top, int bottom, int width) {
        int columns = 3;
        int gap = 4;
        int buttonWidth = (width - gap * (columns - 1)) / columns;
        int rows = (BuildBoosts.ABILITIES.size() + columns - 1) / columns;
        int availableHeight = bottom - top - gap * (rows - 1);
        for (int index = 0; index < BuildBoosts.ABILITIES.size(); index++) {
            BuildBoosts.AbilityBoost boost = BuildBoosts.ABILITIES.get(index);
            boolean selected = selectedAbilityBoosts.contains(boost.id());
            int row = index / columns;
            int rowTop = top + row * availableHeight / rows + row * gap;
            int buttonHeight = (row + 1) * availableHeight / rows - row * availableHeight / rows;
            addDynamic(new ThemedButton(
                    MARGIN + 5 + index % columns * (buttonWidth + gap),
                    rowTop, buttonWidth, buttonHeight,
                    Component.literal(fitText(boost.label(), Math.round((buttonWidth - 8) / BOOST_TEXT_SCALE))),
                    () -> toggleAbilityBoost(boost.id()))
                    .setSelected(selected)
                    .setSelectedBorderHighlight()
                    .setTextScale(BOOST_TEXT_SCALE)
                    .setHoverLines(List.of(
                            Component.literal(boost.label()),
                            Component.literal(boost.effect()).withStyle(ChatFormatting.GRAY))));
        }
    }

    private void toggleAbilityBoost(String id) {
        if (!selectedAbilityBoosts.remove(id)) selectedAbilityBoosts.add(id);
        invalidateStats();
        commitBuildChange();
        rebuildPlannerWidgets();
    }

    private void buildPowderSpecialWidgets(int top, int bottom, int width) {
        int[] elementColors = {EARTH, THUNDER, WATER, FIRE, AIR};
        int tabGap = 3;
        int tabWidth = (width - tabGap * 4) / 5;
        for (int index = 0; index < BuildBoosts.POWDER_SPECIALS.size(); index++) {
            int element = index;
            BuildBoosts.PowderSpecial special = BuildBoosts.POWDER_SPECIALS.get(index);
            addDynamic(new ThemedButton(
                    MARGIN + 5 + index * (tabWidth + tabGap), top, tabWidth, 25,
                    Component.literal(special.element()), () -> {
                        selectedPowderElement = element;
                        rebuildPlannerWidgets();
                    }).setSelected(selectedPowderElement == index)
                    .setSelectedBorderHighlight()
                    .setTextScale(BOOST_TEXT_SCALE)
                    .setSelectedColor(elementColors[index]).setTextColor(elementColors[index]));
        }
        BuildBoosts.PowderSpecial special = BuildBoosts.POWDER_SPECIALS.get(selectedPowderElement);
        int contentTop = top + 38;
        int labelHeight = 32;
        ThemedButton activeLabel = new ThemedButton(
                MARGIN + 5, contentTop, width, labelHeight,
                Component.literal(special.name() + " (Active)"), () -> {}).setTextScale(BOOST_TEXT_SCALE);
        activeLabel.setEnabled(false);
        addDynamic(activeLabel.setTextColor(elementColors[selectedPowderElement]));
        int levelTop = contentTop + labelHeight + 10;
        int levelGap = 5;
        int levelWidth = (width - levelGap * 6) / 7;
        for (int level = 1; level <= 7; level++) {
            int selectedLevel = level;
            boolean selected = selectedPowderSpecials.getOrDefault(special.name(), 0) == level;
            addDynamic(new ThemedButton(
                    MARGIN + 5 + (level - 1) * (levelWidth + levelGap), levelTop,
                    levelWidth, 34, Component.literal("Lv." + level),
                    () -> setPowderSpecial(special.name(), selectedLevel))
                    .setTextScale(BOOST_TEXT_SCALE)
                    .setSelectedBorderHighlight()
                    .setSelected(selected).setSelectedColor(elementColors[selectedPowderElement]));
        }
        ThemedButton passiveLabel = new ThemedButton(
                MARGIN + 5, levelTop + 45, width, 32,
                Component.literal(special.passive() + " (Passive)"), () -> {}).setTextScale(BOOST_TEXT_SCALE);
        passiveLabel.setEnabled(false);
        addDynamic(passiveLabel.setTextColor(elementColors[selectedPowderElement]));
        int sliderY = levelTop + 88;
        ThemedButton damageLabel = new ThemedButton(
                MARGIN + 5, Math.min(bottom - 22, sliderY + 27), width, 20,
                Component.literal(powderDamageLabel(selectedPowderElement)), () -> {}).setTextScale(BOOST_TEXT_SCALE);
        damageLabel.setEnabled(false);
        addDynamic(damageLabel);
        int element = selectedPowderElement;
        PlannerSlider slider = new PlannerSlider(MARGIN + 5, sliderY, width, 24,
                () -> powderDamageBoosts[element], () -> POWDER_DAMAGE_CAPS[element], next -> {
                    powderDamageBoosts[element] = next;
                    damageLabel.setMessage(Component.literal(powderDamageLabel(element)));
                    invalidateStats();
                    saveWorkspace();
                });
        slider.setOnBlur(ignored -> commitBuildChange());
        slider.setUiScaleFactor(1.0D);
        powderBoostSliders.add(slider);
        addRootWidget(slider);
    }

    private String powderDamageLabel(int element) {
        return "% " + BuildBoosts.POWDER_SPECIALS.get(element).element()
                + " Dmg Boost: " + powderDamageBoosts[element];
    }

    private void setPowderSpecial(String name, int level) {
        if (level == 0 || selectedPowderSpecials.getOrDefault(name, 0) == level) {
            selectedPowderSpecials.remove(name);
        } else {
            selectedPowderSpecials.put(name, level);
        }
        invalidateStats();
        commitBuildChange();
        rebuildPlannerWidgets();
    }

    private void buildRaidBuffWidgets(int top, int bottom, int width) {
        int raidGap = 3;
        int raidWidth = (width - raidGap * 4) / 5;
        for (int index = 0; index < BuildBoosts.RAIDS.size(); index++) {
            BuildBoosts.Raid raid = BuildBoosts.RAIDS.get(index);
            addDynamic(new ThemedButton(
                    MARGIN + 5 + index * (raidWidth + raidGap), top, raidWidth, 20,
                    Component.literal(raid.label()),
                    () -> {
                        selectedRaid = raid.id();
                        rebuildPlannerWidgets();
                    }).setSelected(raid.id().equals(selectedRaid))
                    .setSelectedBorderHighlight().setTextScale(BOOST_TEXT_SCALE));
        }
        BuildBoosts.Raid raid = BuildBoosts.RAIDS.stream()
                .filter(candidate -> candidate.id().equals(selectedRaid)).findFirst().orElse(BuildBoosts.RAIDS.getFirst());
        int tierTop = top + 23;
        int tierGap = 3;
        int tierHeight = Math.max(40, (bottom - tierTop - tierGap * 2) / 3);
        for (int tier = 0; tier < raid.tiers().size(); tier++) {
            int selectedTier = tier;
            List<String> buffs = raid.tiers().get(tier);
            int tierY = tierTop + tier * (tierHeight + tierGap);
            int tierLabelWidth = 46;
            ThemedButton tierLabel = new ThemedButton(
                    MARGIN + 5, tierY, tierLabelWidth, tierHeight,
                    Component.literal("Tier " + (tier + 1)), () -> {}).setTextScale(1.1F);
            tierLabel.setEnabled(false);
            addDynamic(tierLabel);
            int buttonGap = 3;
            int columns = 3;
            int buttonWidth = (width - tierLabelWidth - 5 - buttonGap * (columns - 1)) / columns;
            int buttonHeight = (tierHeight - buttonGap) / 2;
            for (int index = 0; index < buffs.size(); index++) {
                String buff = buffs.get(index);
                boolean selected = selectedRaidBuffs.contains(buff);
                addDynamic(new ThemedButton(
                        MARGIN + 5 + tierLabelWidth + 5 + index % columns * (buttonWidth + buttonGap),
                        tierY + index / columns * (buttonHeight + buttonGap), buttonWidth, buttonHeight,
                        Component.literal(fitText(buff, Math.round((buttonWidth - 8) / BOOST_TEXT_SCALE))),
                        () -> toggleRaidBuff(raid, selectedTier, buff))
                        .setSelected(selected).setSelectedBorderHighlight()
                        .setTextScale(BOOST_TEXT_SCALE)
                        .setHoverLines(raidBuffTooltip(buff)));
            }
        }
    }

    private static List<Component> raidBuffTooltip(String buff) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(buff));
        lines.add(Component.empty());
        List<BuildBoosts.RaidEffect> effects = BuildBoosts.raidEffects(buff);
        if (effects.isEmpty()) {
            lines.add(Component.literal("No effect data available.").withStyle(ChatFormatting.GRAY));
        } else {
            for (BuildBoosts.RaidEffect effect : effects) {
                lines.add(Component.literal(effect.value() + " ").withStyle(
                                effect.rawValue() < 0 ? ChatFormatting.RED : ChatFormatting.GREEN)
                        .append(Component.literal(effect.label()).withStyle(ChatFormatting.GRAY)));
            }
        }
        return List.copyOf(lines);
    }

    private void toggleRaidBuff(BuildBoosts.Raid raid, int tier, String buff) {
        if (selectedRaidBuffs.remove(buff)) {
            invalidateStats();
            commitBuildChange();
            rebuildPlannerWidgets();
            return;
        }
        boolean otherRaidActive = BuildBoosts.RAIDS.stream()
                .filter(candidate -> !candidate.id().equals(raid.id()))
                .flatMap(candidate -> candidate.tiers().stream())
                .flatMap(List::stream)
                .anyMatch(selectedRaidBuffs::contains);
        if (otherRaidActive) selectedRaidBuffs.clear();
        for (String sameTier : raid.tiers().get(tier)) selectedRaidBuffs.remove(sameTier);
        selectedRaidBuffs.add(buff);
        selectedRaid = raid.id();
        invalidateStats();
        commitBuildChange();
        rebuildPlannerWidgets();
    }

    private void setAbilityTreeVisible(boolean visible) {
        if (abilityTreeVisible == visible) return;
        abilityTreeVisible = visible;
        abilityTreeVisibleSession = abilityTreeVisible;
        abilityPresetOverlay = AbilityPresetOverlay.NONE;
        if (abilityTreeVisible) {
            AbilityTreeDatabase.getInstance().loadAsync(selectedClass);
        }
        rebuildPlannerWidgets();
    }

    private void selectStatsView(StatsView view) {
        if (statsView == view) return;
        statsView = view;
        summaryScroll.jump(0.0F);
        rebuildPlannerWidgets();
    }

    private void buildAbilityTreeWidgets(Layout layout) {
        abilityTreeWidget = new AbilityTreeWidget(selectedClass.apiName(), 0, 0, 0, 0, 0);
        abilityTreeWidget.setNodeClickListener(this::setAbilityTreeNode);
        addRootWidget(abilityTreeWidget);

        AbilityTreeLayout treeLayout = abilityTreeLayout(layout);
        int toolbarX = treeLayout.treeLeft() + PANEL_CONTROL_INSET;
        int toolbarY = layout.equipmentTop + PANEL_CONTROL_INSET + VIEW_SWITCH_OFFSET;
        int toolbarWidth = treeLayout.treeWidth() - PANEL_CONTROL_INSET * 2;
        int gap = PANEL_CONTROL_GAP;
        int buttonWidth = (toolbarWidth - gap * 3) / 4;
        addDynamic(new ThemedButton(
                toolbarX, toolbarY, buttonWidth, SECONDARY_BUTTON_HEIGHT, Component.literal("Reset Tree"), () -> {
                    abilityTreeState.reset(selectedClass);
                    abilityTreeNotices = List.of();
                    abilityTreeNoticeNodeIds = Set.of();
                    abilityTreeWidget.setSelectedIds(abilityTreeState.selected(selectedClass));
                    invalidateStats();
                    setAbilityTreeStatus("Tree reset");
                    commitBuildChange();
                }).setTextScale(SECONDARY_BUTTON_TEXT_SCALE));
        addDynamic(new ThemedButton(
                toolbarX + buttonWidth + gap, toolbarY, buttonWidth, SECONDARY_BUTTON_HEIGHT,
                Component.literal("Copy Tree"), this::copyAbilityTree)
                .setTextScale(SECONDARY_BUTTON_TEXT_SCALE));
        addDynamic(new ThemedButton(
                toolbarX + (buttonWidth + gap) * 2, toolbarY, buttonWidth, SECONDARY_BUTTON_HEIGHT,
                Component.literal("Paste Tree"), this::pasteAbilityTree)
                .setTextScale(SECONDARY_BUTTON_TEXT_SCALE));
        loadTreeButton = new ThemedButton(
                toolbarX + (buttonWidth + gap) * 3, toolbarY, buttonWidth, SECONDARY_BUTTON_HEIGHT,
                Component.literal("Load Tree"), () -> TreeLoader.loadAbilityTree(
                        selectedClass.apiName(), Set.copyOf(abilityTreeState.selected(selectedClass))))
                .setTextScale(SECONDARY_BUTTON_TEXT_SCALE);
        updateLoadTreeButton();
        addDynamic(loadTreeButton);
        TextInputWidget treeSearchField = textInput(
                toolbarX, toolbarY + SECONDARY_BUTTON_HEIGHT + PANEL_CONTROL_GAP,
                toolbarWidth, ABILITY_SEARCH_HEIGHT, "Search abilities...");
        treeSearchField.setTextScale(STATS_TEXT_SCALE * 2.0F);
        treeSearchField.setTextOffset(8, 13);
        treeSearchField.setMaxLength(80);
        treeSearchField.setInput(abilityTreeSearch);
        treeSearchField.setOnChange(value -> {
            abilityTreeSearch = value;
            AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
            abilityTreeWidget.setSearchIds(abilityTreeSearchNodeIds(definition));
            abilityTreeWidget.setSearchActive(!value.isBlank());
        });
        abilityTreeWidget.setSearchInput("");
        abilityTreeWidget.setSearchIds(abilityTreeSearchNodeIds(
                AbilityTreeDatabase.getInstance().get(selectedClass)));
        abilityTreeWidget.setSearchActive(!abilityTreeSearch.isBlank());
        addDynamicField(treeSearchField);
        abilityTreeWarningDismissButton = new ThemedButton(
                0, 0, 14, 12, Component.literal("x"), this::dismissAbilityTreeWarnings);
        abilityTreeWarningDismissButton.setVisible(false);
        abilityTreeWarningDismissButton.setHoverText(Component.literal("Ignore warnings"));
        addDynamic(abilityTreeWarningDismissButton);

        int sidebarButtonInset = 6;
        int sidebarButtonGap = 4;
        int sidebarButtonHeight = 20;
        int sidebarButtonWidth = (treeLayout.sidebarWidth() - sidebarButtonInset * 2
                - sidebarButtonGap) / 2;
        int sidebarButtonY = mainPanelBottom() - sidebarButtonInset - sidebarButtonHeight;
        addDynamic(new ThemedButton(
                treeLayout.sidebarX() + sidebarButtonInset, sidebarButtonY,
                sidebarButtonWidth, sidebarButtonHeight,
                Component.literal("Save Tree"), () -> openAbilityPresetOverlay(AbilityPresetOverlay.SAVE)));
        addDynamic(new ThemedButton(
                treeLayout.sidebarX() + sidebarButtonInset + sidebarButtonWidth + sidebarButtonGap,
                sidebarButtonY, sidebarButtonWidth, sidebarButtonHeight,
                Component.literal("Saved Trees"), () -> openAbilityPresetOverlay(AbilityPresetOverlay.SAVED)));
        if (abilityPresetOverlay != AbilityPresetOverlay.NONE) {
            buildAbilityPresetOverlay();
        }
    }

    private void setAbilityTreeNode(String nodeId, boolean active) {
        AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
        if (definition == null) return;
        AbilityTreeState.SelectionResult result = abilityTreeState.setSelected(
                definition, nodeId, active, level);
        if (!result.changed()) {
            if (result.message().isBlank()) return;
            setAbilityTreeWarning(result.message());
            abilityTreeNoticeNodeIds = Set.of(nodeId);
            return;
        }
        abilityTreeNotices = List.of();
        abilityTreeNoticeNodeIds = Set.of();
        abilityTreeWidget.setSelectedIds(abilityTreeState.selected(selectedClass));
        MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
        invalidateStats();
        abilityTreeStatus = "";
        commitBuildChange();
    }

    private void copyAbilityTree() {
        if (minecraft == null) return;
        AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
        if (definition == null) {
            setAbilityTreeWarning("Ability tree is still loading");
            return;
        }
        try {
            WynnBuilderTreeCodec.EncodeResult encoded = WynnBuilderTreeCodec.encodeBestEffort(
                    definition, abilityTreeState.selected(selectedClass));
            minecraft.keyboardHandler.setClipboard(encoded.hash());
            abilityTreeNotices = encoded.skippedAbilities().isEmpty()
                    ? List.of()
                    : List.of("Copy skipped incompatible abilities: "
                            + String.join(", ", encoded.skippedAbilities()));
            abilityTreeNoticeNodeIds = skippedAbilityIds(encoded);
            setAbilityTreeStatus("WynnBuilder tree copied");
        } catch (IllegalArgumentException exception) {
            setAbilityTreeWarning(exception.getMessage());
        } catch (IllegalStateException exception) {
            PlannerLog.LOGGER.error("Failed to copy WynnBuilder ability tree.", exception);
            setAbilityTreeWarning("Could not copy ability tree. See the log.");
        }
    }

    private void pasteAbilityTree() {
        if (minecraft == null) return;
        AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
        if (definition == null) {
            setAbilityTreeWarning("Ability tree is still loading");
            return;
        }
        try {
            AbilityTreeState.SelectionResult result = abilityTreeState.importTree(
                    definition, minecraft.keyboardHandler.getClipboard(), level);
            if (result.changed()) {
                abilityTreeNotices = List.of();
                abilityTreeNoticeNodeIds = Set.of();
                setAbilityTreeStatus(selectedClass.displayName() + " tree imported");
                abilityTreeWidget.setSelectedIds(abilityTreeState.selected(selectedClass));
                invalidateStats();
                commitBuildChange();
            } else {
                setAbilityTreeWarning(result.message());
            }
        } catch (IllegalStateException exception) {
            PlannerLog.LOGGER.error("Failed to paste WynnBuilder ability tree.", exception);
            setAbilityTreeWarning("Could not paste ability tree. See the log.");
        }
    }

    private void setAbilityTreeStatus(String message) {
        abilityTreeStatus = message == null ? "" : message;
        abilityTreeStatusUntil = System.currentTimeMillis() + 3500;
    }

    private void setAbilityTreeWarning(String message) {
        abilityTreeNotices = message == null || message.isBlank()
                ? List.of() : List.of(message);
        AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
        abilityTreeNoticeNodeIds = definition == null
                ? Set.of() : nodeIdsMentionedInWarnings(definition, abilityTreeNotices);
        abilityTreeStatus = "";
    }

    private void dismissAbilityTreeWarnings() {
        abilityTreeNotices = List.of();
        abilityTreeNoticeNodeIds = Set.of();
        if (abilityTreeWarningDismissButton != null) {
            abilityTreeWarningDismissButton.setVisible(false);
        }
    }

    private void openAbilityPresetOverlay(AbilityPresetOverlay overlay) {
        abilityPresetOverlay = overlay;
        abilityPresetScroll.jump(0.0F);
        rebuildPlannerWidgets();
    }

    private void closeAbilityPresetOverlay() {
        abilityPresetOverlay = AbilityPresetOverlay.NONE;
        abilityPresetScroll.jump(0.0F);
        rebuildPlannerWidgets();
    }

    private void buildAbilityPresetOverlay() {
        for (ThemedButton button : dynamicButtons) button.setEnabled(false);
        for (PlannerSlider slider : powderBoostSliders) slider.setEnabled(false);
        for (TextInputWidget field : dynamicFields) {
            field.setEnabled(false);
            field.setDisabledTooltip(null);
            field.setFocusedColor(CustomColor.fromInt(UiTheme.SURFACE));
        }
        if (classSelector != null) classSelector.setEnabled(false);
        if (abilityTreeWidget != null) abilityTreeWidget.setEnabled(false);
        abilityPresetOverlayWidget = new AbilityPresetOverlayWidget();
        addRootWidget(abilityPresetOverlayWidget);

        visibleAbilityPresets = abilityPresetOverlay == AbilityPresetOverlay.SAVED
                ? SavedAbilityTreeManager.getInstance().getAll(selectedClass)
                : List.of();
        AbilityPresetPanel panel = abilityPresetPanel();
        addAbilityPresetButton(new ThemedButton(
                panel.x() + ABILITY_PRESET_PADDING,
                panel.y() + panel.height() - ABILITY_PRESET_PADDING - ABILITY_PRESET_BUTTON_HEIGHT,
                120, ABILITY_PRESET_BUTTON_HEIGHT,
                Component.literal(abilityPresetOverlay == AbilityPresetOverlay.SAVE ? "Close" : "Back"),
                this::closeAbilityPresetOverlay)
                .setTextScale(ABILITY_PRESET_TEXT_SCALE));
        if (abilityPresetOverlay == AbilityPresetOverlay.SAVE) {
            abilityPresetNameField = textInput(
                    panel.x() + ABILITY_PRESET_PADDING,
                    panel.y() + ABILITY_PRESET_PADDING,
                    panel.width() - ABILITY_PRESET_PADDING * 2,
                    ABILITY_PRESET_INPUT_HEIGHT,
                    "Name");
            abilityPresetNameField.setMaxLength(64);
            abilityPresetNameField.setTextScale(PICKER_SEARCH_TEXT_SCALE);
            abilityPresetNameField.setTextOffset(12, 16);
            addDynamicField(abilityPresetNameField);
            setFocusedWidget(abilityPresetNameField);
            addAbilityPresetButton(new ThemedButton(
                    panel.x() + panel.width() - ABILITY_PRESET_PADDING - 120,
                    panel.y() + panel.height() - ABILITY_PRESET_PADDING - ABILITY_PRESET_BUTTON_HEIGHT,
                    120, ABILITY_PRESET_BUTTON_HEIGHT,
                    Component.literal("Save"), () -> saveAbilityPreset(abilityPresetNameField))
                    .setTextScale(ABILITY_PRESET_TEXT_SCALE));
            return;
        }

        int importWidth = 210;
        addAbilityPresetButton(new ThemedButton(
                panel.x() + panel.width() - ABILITY_PRESET_PADDING - importWidth,
                panel.y() + panel.height() - ABILITY_PRESET_PADDING - ABILITY_PRESET_BUTTON_HEIGHT,
                importWidth, ABILITY_PRESET_BUTTON_HEIGHT,
                Component.literal("Import Legacy Trees"), this::importLegacyTrees)
                .setTextScale(ABILITY_PRESET_TEXT_SCALE)
                .setHoverText(Component.literal("Import trees for all classes without replacing existing presets.")));

        int listHeight = panel.height() - ABILITY_PRESET_PADDING * 3 - ABILITY_PRESET_BUTTON_HEIGHT;
        abilityPresetList = new AbilityPresetListWidget(
                panel.x() + ABILITY_PRESET_PADDING,
                panel.y() + ABILITY_PRESET_PADDING,
                panel.width() - ABILITY_PRESET_PADDING * 2,
                listHeight);
        addRootWidget(abilityPresetList);
    }

    private void addAbilityPresetButton(ThemedButton button) {
        abilityPresetButtons.add(button);
        addDynamic(button);
    }

    private void saveAbilityPreset(TextInputWidget nameField) {
        String name = nameField.getInput().trim();
        if (MinecraftColorText.plain(name).isBlank()) {
            setAbilityTreeStatus("Enter a preset name");
            return;
        }
        boolean saved = SavedAbilityTreeManager.getInstance().save(new SavedAbilityTree(
                name,
                selectedClass.apiName(),
                abilityTreeState.selected(selectedClass),
                System.currentTimeMillis()));
        if (saved) {
            closeAbilityPresetOverlay();
            setAbilityTreeStatus("Tree preset saved");
        } else {
            setAbilityTreeStatus("Could not save tree preset");
        }
    }

    private void importLegacyTrees() {
        abilityTreeStatus = "";
        CompletableFuture.supplyAsync(SavedAbilityTreeManager.getInstance()::importLegacyTrees)
                .whenCompleteAsync((saved, error) -> {
                    if (minecraft.gui.screen() != this || abilityPresetOverlay != AbilityPresetOverlay.SAVED) return;
                    if (error != null || !saved) setAbilityTreeStatus("Could not import legacy trees");
                    openAbilityPresetOverlay(AbilityPresetOverlay.SAVED);
                }, minecraft);
    }

    private void equipAbilityPreset(SavedAbilityTree preset) {
        AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
        if (definition == null) {
            setAbilityTreeStatus("Ability tree is still loading");
            return;
        }
        Set<String> nodes = new LinkedHashSet<>(preset.selectedNodes());
        if (selectedClass == CharacterClass.ARCHER && definition.nodes().containsKey("frenzyAbility")
                && nodes.remove("hitToRename")) {
            nodes.add("frenzyAbility");
        }
        boolean missing = nodes.retainAll(definition.nodes().keySet());
        if (missing && nodes.isEmpty()) {
            setAbilityTreeStatus("None of these abilities are available anymore");
            return;
        }
        String encoded = "wq-atree:1:" + selectedClass.apiName() + ":"
                + nodes.stream().sorted().collect(Collectors.joining(","));
        AbilityTreeState.SelectionResult result = abilityTreeState.importTree(
                definition, encoded, level);
        if (result.changed()) {
            invalidateStats();
            commitBuildChange();
            dismissAbilityTreeWarnings();
            if (missing) setAbilityTreeWarning("Some saved abilities are no longer available and were skipped.");
            else setAbilityTreeStatus("Tree preset equipped");
            closeAbilityPresetOverlay();
        } else {
            setAbilityTreeStatus(result.message());
        }
    }

    private void removeAbilityPreset(SavedAbilityTree preset) {
        if (!SavedAbilityTreeManager.getInstance().remove(preset)) {
            setAbilityTreeStatus("Could not remove tree preset");
        }
        rebuildPlannerWidgets();
    }

    private AbilityPresetPanel abilityPresetPanel() {
        int panelWidth = abilityPresetOverlay == AbilityPresetOverlay.SAVE
                ? Math.min(520, this.width - PICKER_HORIZONTAL_MARGIN)
                : pickerWidth();
        int panelHeight = abilityPresetOverlay == AbilityPresetOverlay.SAVE
                ? ABILITY_PRESET_PADDING * 3 + ABILITY_PRESET_INPUT_HEIGHT + ABILITY_PRESET_BUTTON_HEIGHT
                : pickerHeight();
        return new AbilityPresetPanel(
                (this.width - panelWidth) / 2,
                (this.height - panelHeight) / 2,
                panelWidth,
                panelHeight);
    }

    CharacterClass selectedAbilityClass() {
        return selectedClass;
    }

    private void openSaveBuild() {
        if (minecraft == null) {
            return;
        }
        minecraft.gui.setScreen(new SaveBuildScreen(this, selectedClass));
    }

    private void openSavedBuilds() {
        if (minecraft != null) {
            minecraft.gui.setScreen(new SavedBuildsScreen(this));
        }
    }

    private void importWynnBuilderLink() {
        if (minecraft == null) return;
        noticeSource = NoticeSource.IMPORT;
        try {
            WynnBuilderLinkImporter.Result imported = WynnBuilderLinkImporter.importLink(minecraft.keyboardHandler.getClipboard());
            loadBuild(imported.build());
            abilityTreeNotices = imported.warnings();
            AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
            abilityTreeNoticeNodeIds = definition == null
                    ? Set.of() : nodeIdsMentionedInWarnings(definition, abilityTreeNotices);
            notice = "";
        } catch (IllegalArgumentException | IllegalStateException exception) {
            setAbilityTreeWarning("Import failed: " + exception.getMessage());
            notice = "";
        }
    }

    void showImportWarnings(List<String> warnings) {
        abilityTreeNotices = warnings;
        AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
        abilityTreeNoticeNodeIds = definition == null
                ? Set.of() : nodeIdsMentionedInWarnings(definition, abilityTreeNotices);
        rebuildPlannerWidgets();
    }

    private void openInWynnBuilder() {
        noticeSource = NoticeSource.BROWSER;
        try {
            EncodedBuild encoded = encodeCurrentBuild();
            LinkUtils.openLink(encoded.shareUrl());
            abilityTreeNotices = encoded.warnings();
            abilityTreeNoticeNodeIds = encoded.warningNodeIds();
            notice = "";
        } catch (IllegalArgumentException | IllegalStateException exception) {
            setAbilityTreeWarning("Could not open build: " + exception.getMessage());
            notice = "";
        }
    }

    private void copyWynnBuilderLink() {
        if (minecraft == null) return;
        noticeSource = NoticeSource.BROWSER;
        try {
            EncodedBuild encoded = encodeCurrentBuild();
            minecraft.keyboardHandler.setClipboard(encoded.shareUrl());
            abilityTreeNotices = encoded.warnings();
            abilityTreeNoticeNodeIds = encoded.warningNodeIds();
            notice = "";
        } catch (IllegalArgumentException | IllegalStateException exception) {
            setAbilityTreeWarning("Could not copy build: " + exception.getMessage());
            notice = "";
        }
    }

    private EncodedBuild encodeCurrentBuild() {
        var itemIndex = WynnBuilderItemIndex.getInstance();
        if (!itemIndex.isReady()) throw new IllegalStateException("WynnBuilder item IDs are still loading");
        Map<WynnBuilderBuild.EquipmentSlot, WynnBuilderBuild.Equipment> equipment =
                new EnumMap<>(WynnBuilderBuild.EquipmentSlot.class);
        Map<WynnBuilderBuild.EquipmentSlot, List<WynnBuilderBuild.Powder>> powders =
                new EnumMap<>(WynnBuilderBuild.EquipmentSlot.class);
        for (BuildSlot slot : BuildSlot.values()) {
            WynnBuilderBuild.EquipmentSlot encodedSlot = WynnBuilderBuild.EquipmentSlot.valueOf(slot.name());
            WynnItem item = equipped.get(slot);
            if (item == null) {
                equipment.put(encodedSlot, new WynnBuilderBuild.Equipment.None());
            } else if (item.isCrafted()) {
                var craft = CraftedItemCodec.readCraft(item.craftedCode());
                equipment.put(encodedSlot, new WynnBuilderBuild.Equipment.Crafted(new WynnBuilderCraft(
                        craft.ingredients().stream().mapToInt(Integer::intValue).toArray(), craft.recipeId(),
                        craft.material1(), craft.material2(), craft.speed())));
            } else {
                Integer itemId = itemIndex.id(item.internalName());
                if (itemId == null) throw new IllegalStateException("No WynnBuilder ID for " + item.displayName());
                equipment.put(encodedSlot, new WynnBuilderBuild.Equipment.Normal(itemId));
            }
            powders.put(encodedSlot, parsePowders(powderCodes.getOrDefault(slot, "")));
        }
        List<Integer> tomes = WynnBuilderTomeSlots.encode(selectedTomes);
        List<WynnBuilderBuild.Aspect> aspects = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            AspectSelection selection = selectedAspects.get("aspect" + (i + 1));
            aspects.add(selection == null ? null
                    : new WynnBuilderBuild.Aspect(selection.aspect().id(), selection.tier()));
        }
        CharacterClass abilityClass = selectedAbilityClass();
        String tree = "";
        int treeBitLength = 0;
        List<String> warnings = new ArrayList<>();
        Set<String> warningNodeIds = new LinkedHashSet<>();
        if (abilityClass != null && !abilityTreeState.selected(abilityClass).isEmpty()) {
            AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(abilityClass);
            if (definition == null) throw new IllegalStateException("Ability tree is still loading");
            WynnBuilderTreeCodec.EncodeResult encodedTree = WynnBuilderTreeCodec.encodeBestEffort(
                    definition, abilityTreeState.selected(abilityClass));
            tree = encodedTree.hash();
            treeBitLength = encodedTree.bitLength();
            if (!encodedTree.skippedAbilities().isEmpty()) {
                warnings.add("Skipped incompatible abilities: "
                        + String.join(", ", encodedTree.skippedAbilities()) + ".");
                warningNodeIds.addAll(skippedAbilityIds(encodedTree));
            }
        }
        Integer[] skills = Arrays.stream(BuildCalculator.finalSkillsForExport(
                assignedSkills, equippedItems(), new ArrayList<>(selectedTomes.values())))
                .boxed().toArray(Integer[]::new);
        WynnBuilderBuild build = new WynnBuilderBuild(
                WynnBuilderVersions.latestIndex(), equipment, powders, tomes, skills, level, aspects,
                new WynnBuilderBuild.BitPayload(tree, treeBitLength));
        String hash = equipment.get(WynnBuilderBuild.EquipmentSlot.WEAPON) instanceof WynnBuilderBuild.Equipment.None
                ? WynnBuilderLegacyBuildCodec.encodeWithoutWeapon(build)
                : WynnBuilderBuildCodec.encode(build, WynnBuilderEncodingProfile.parse(
                        WynnBuilderDataFiles.read(WynnBuilderDataFiles.File.ENCODING_CONSTANTS)));
        return new EncodedBuild(hash, abilityClass, treeBitLength,
                List.copyOf(warnings), Set.copyOf(warningNodeIds));
    }

    private static List<WynnBuilderBuild.Powder> parsePowders(String code) {
        if (code == null || code.isBlank()) return List.of();
        if (!code.matches("(?i)([etwfa][1-7])+")) throw new IllegalArgumentException("Invalid powder code");
        List<WynnBuilderBuild.Powder> result = new ArrayList<>();
        for (int i = 0; i < code.length(); i += 2) {
            int element = "etwfa".indexOf(Character.toLowerCase(code.charAt(i)));
            result.add(new WynnBuilderBuild.Powder(element, code.charAt(i + 1) - '0'));
        }
        return List.copyOf(result);
    }

    boolean saveBuild(String name, CharacterClass abilityClass) {
        boolean saved = SavedBuildManager.getInstance().save(snapshotBuild(name, abilityClass, false));
        if (saved) {
            tabName = name;
            commitBuildChange();
        }
        return saved;
    }

    private SavedBuild snapshotBuild(String name, CharacterClass abilityClass, boolean draft) {
        Map<String, String> items = new LinkedHashMap<>();
        for (Map.Entry<BuildSlot, WynnItem> entry : equipped.entrySet()) {
            items.put(entry.getKey().name(), entry.getValue().reference());
        }
        unresolvedEquipment.forEach(items::putIfAbsent);
        Map<String, String> powders = new LinkedHashMap<>();
        for (Map.Entry<BuildSlot, String> entry : powderCodes.entrySet()) {
            if (entry.getValue().matches(draft ? "(?i)([etwfa][1-7])*[etwfa]?" : "(?i)([etwfa][1-7])*")) {
                powders.put(entry.getKey().name(), entry.getValue().toLowerCase(Locale.ROOT));
            }
        }
        Map<String, SavedBuild.SavedTome> tomes = selectedTomes.entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey, entry -> new SavedBuild.SavedTome(
                        entry.getValue().id(), entry.getValue().displayName()),
                (first, ignored) -> first, LinkedHashMap::new));
        unresolvedTomes.forEach(tomes::putIfAbsent);
        Map<String, SavedBuild.SavedAspect> aspects = selectedAspects.entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey,
                entry -> new SavedBuild.SavedAspect(
                        entry.getValue().aspect().id(), entry.getValue().aspect().displayName(),
                        entry.getValue().tier()),
                (first, ignored) -> first, LinkedHashMap::new));
        if (unresolvedAspectClass == abilityClass) unresolvedAspects.forEach(aspects::putIfAbsent);
        return new SavedBuild(
                name,
                abilityClass.apiName(),
                level,
                items,
                powders,
                snapshotOffhands(draft),
                assignedSkills,
                tomes,
                aspects,
                savedBoosts(),
                abilityTreeState.snapshot(),
                draft ? 0 : System.currentTimeMillis());
    }

    void loadBuild(SavedBuild build) {
        pendingBuild = build;
        tabName = build.name();
        restorePendingBuild();
        if (pendingBuild == null) commitBuildChange();
        else saveWorkspace();
        rebuildPlannerWidgets();
    }

    private void applyBuild(SavedBuild build) {
        clearUnresolvedSelections();
        abilityTreeNotices = List.of();
        abilityTreeNoticeNodeIds = Set.of();
        equipped.clear();
        powderCodes.clear();
        for (Map.Entry<String, String> entry : build.equipment().entrySet()) {
            try {
                BuildSlot slot = BuildSlot.valueOf(entry.getKey());
                WynnItem item = ItemDatabase.getInstance().getItem(entry.getValue());
                if (item != null) {
                    equipped.put(slot, item);
                } else {
                    unresolvedEquipment.put(entry.getKey(), entry.getValue());
                }
            } catch (IllegalArgumentException ignored) {
                unresolvedEquipment.put(entry.getKey(), entry.getValue());
            }
        }
        for (Map.Entry<String, String> entry : build.powders().entrySet()) {
            try {
                powderCodes.put(BuildSlot.valueOf(entry.getKey()), entry.getValue());
            } catch (IllegalArgumentException ignored) {}
        }
        selectedTomes.clear();
        for (Map.Entry<String, SavedBuild.SavedTome> entry : build.tomes().entrySet()) {
            WynnTome tome = resolveTome(entry.getValue());
            if (tome != null && TomeScreen.accepts(entry.getKey(), tome)) {
                selectedTomes.put(entry.getKey(), tome);
            } else {
                unresolvedTomes.put(entry.getKey(), entry.getValue());
            }
        }
        selectedAspects.clear();
        restoreBoosts(build.boosts());
        WynnItem loadedWeapon = equipped.get(BuildSlot.WEAPON);
        CharacterClass loadedClass = loadedWeapon == null
                ? classForName(build.characterClass())
                : CharacterClass.fromWeaponSubtype(loadedWeapon.subType());
        selectedClass = loadedClass;
        offhands.clear();
        List<RestoredOffhand> restoredOffhands = new ArrayList<>();
        boolean hasUnresolvedOffhands = false;
        for (SavedBuild.SavedOffhand savedOffhand : build.offhands()) {
            WynnItem item = ItemDatabase.getInstance().getItem(savedOffhand.item());
            if (item != null && "weapon".equals(item.type())
                    && CharacterClass.fromWeaponSubtype(item.subType()) == loadedClass
                    && !hasDuplicateOffhand(item, -1)) {
                int powderSlots = item.stat("powderSlots");
                String powders = validPowderText(savedOffhand.powders(), powderSlots)
                        ? savedOffhand.powders() : "";
                offhands.add(new Offhand(item, powders));
                restoredOffhands.add(new RestoredOffhand(savedOffhand, item.reference()));
            } else {
                restoredOffhands.add(new RestoredOffhand(savedOffhand, null));
                hasUnresolvedOffhands = true;
            }
        }
        if (hasUnresolvedOffhands) preservedOffhands.addAll(restoredOffhands);
        AbilityTreeDatabase.getInstance().loadAsync(loadedClass);
        for (Map.Entry<String, SavedBuild.SavedAspect> entry : build.aspects().entrySet()) {
            WynnAspect aspect = resolveAspect(loadedClass, entry.getValue());
            if (aspect != null && TomeScreen.validAspectSlot(entry.getKey())) {
                String error = selectAspect(entry.getKey(), new AspectSelection(aspect, entry.getValue().tier()));
                if (!error.isEmpty()) unresolvedAspects.put(entry.getKey(), entry.getValue());
            } else {
                unresolvedAspects.put(entry.getKey(), entry.getValue());
            }
        }
        if (!unresolvedAspects.isEmpty()) unresolvedAspectClass = loadedClass;
        level = build.level();
        skillPointPlan = BuildCalculator.optimizeSkillPoints(
                level, equippedItems(), new ArrayList<>(selectedTomes.values()));
        int[] savedSkills = build.assignedSkills();
        System.arraycopy(savedSkills, 0, assignedSkills, 0, assignedSkills.length);
        abilityTreeState.restore(build.abilityTrees());
        closePicker();
        detailItem = null;
        summaryScroll.jump(0.0F);
        damageScroll.jump(0.0F);
        expandedSpell = -1;
        damageCacheKey = Integer.MIN_VALUE;
        statsCache = null;
        iconCache.clear();
        offhandStatsCache.clear();
        damageCards.clear();
        statsView = StatsView.SUMMARY;
        boostSection = boostSectionSession;
    }

    private void restorePendingBuild() {
        SavedBuild build = pendingBuild;
        if ((build.equipment().values().stream().anyMatch(value -> !CraftedItemCodec.isReference(value))
                || build.offhands().stream().anyMatch(
                        offhand -> !CraftedItemCodec.isReference(offhand.item())))
                && !ItemDatabase.getInstance().isReady()) {
            restoreError = ItemDatabase.getInstance().isLoading()
                    ? "Loading item data. Your tab is preserved."
                    : "Item data unavailable. Your tab is preserved; reopen after the database loads.";
            return;
        }
        for (String slot : build.powders().keySet()) {
            if (Arrays.stream(BuildSlot.values()).noneMatch(value -> value.name().equals(slot) && value.powderable)) {
                restoreError = "Cannot restore powder slot: " + slot + ". Your tab is preserved.";
                return;
            }
        }
        for (String abilityClass : build.abilityTrees().keySet()) {
            if (Arrays.stream(CharacterClass.playableValues()).noneMatch(value -> value.apiName().equals(abilityClass))) {
                restoreError = "Cannot restore ability class: " + abilityClass + ". Your tab is preserved.";
                return;
            }
        }
        for (Map.Entry<String, SavedBuild.SavedAspect> entry : build.aspects().entrySet()) {
            if (!TomeScreen.validAspectSlot(entry.getKey())) {
                restoreError = "Cannot restore aspect slot: " + entry.getKey() + ". Your tab is preserved.";
                return;
            }
        }
        applyBuild(build);
        pendingBuild = null;
        restoreError = "";
    }

    private static WynnTome resolveTome(SavedBuild.SavedTome saved) {
        WynnTome tome = saved.wynnBuilderId() == null
                ? null : TomeDatabase.getInstance().get(saved.wynnBuilderId());
        return tome == null ? TomeDatabase.getInstance().get(saved.name()) : tome;
    }

    private static WynnAspect resolveAspect(CharacterClass abilityClass, SavedBuild.SavedAspect saved) {
        WynnAspect aspect = saved.wynnBuilderId() == null
                ? null : AspectDatabase.getInstance().get(abilityClass, saved.wynnBuilderId());
        return aspect == null ? AspectDatabase.getInstance().get(abilityClass, saved.name()) : aspect;
    }

    private List<SavedBuild.SavedOffhand> snapshotOffhands(boolean draft) {
        List<SavedBuild.SavedOffhand> current = offhands.stream()
                .map(offhand -> savedOffhand(offhand, draft)).collect(Collectors.toCollection(ArrayList::new));
        if (preservedOffhands.isEmpty()) return List.copyOf(current);
        List<SavedBuild.SavedOffhand> result = new ArrayList<>();
        for (RestoredOffhand restored : preservedOffhands) {
            if (restored.resolvedReference == null) {
                result.add(restored.saved);
                continue;
            }
            int currentIndex = -1;
            for (int i = 0; i < current.size(); i++) {
                if (current.get(i).item().equals(restored.resolvedReference)) {
                    currentIndex = i;
                    break;
                }
            }
            if (currentIndex >= 0) result.add(current.remove(currentIndex));
        }
        result.addAll(current);
        return List.copyOf(result.subList(0, Math.min(3, result.size())));
    }

    private static SavedBuild.SavedOffhand savedOffhand(Offhand offhand, boolean draft) {
        return new SavedBuild.SavedOffhand(
                offhand.item().reference(),
                offhand.powders().matches(draft ? "(?i)([etwfa][1-7])*[etwfa]?" : "(?i)([etwfa][1-7])*")
                        ? offhand.powders() : "");
    }

    private void clearUnresolvedSelections() {
        unresolvedEquipment.clear();
        unresolvedTomes.clear();
        unresolvedAspects.clear();
        preservedOffhands.clear();
        unresolvedAspectClass = null;
    }

    private void clearClassSpecificUnresolvedSelections() {
        unresolvedEquipment.remove(BuildSlot.WEAPON.name());
        unresolvedAspects.clear();
        preservedOffhands.clear();
        unresolvedAspectClass = null;
    }

    void saveWorkspace() {
        if (workspace.find(toolTabId) == null) return;
        if (workspaceInitialized && pendingBuild == null) {
            CharacterClass abilityClass = selectedAbilityClass();
            workspace.updateBuild(toolTabId, snapshotBuild(
                    tabName, abilityClass == null ? CharacterClass.ARCHER : abilityClass, true));
        }
        String error = workspace.error();
        if (!error.isEmpty() && !error.equals(notifiedWorkspaceError) && minecraft != null && minecraft.player != null) {
            minecraft.player.sendSystemMessage(Component.literal(error).withStyle(ChatFormatting.RED));
        }
        notifiedWorkspaceError = error;
    }

    private SavedBuild historySnapshot() {
        CharacterClass abilityClass = selectedAbilityClass();
        return snapshotBuild(tabName,
                abilityClass == null ? selectedClass : abilityClass, true);
    }

    private void captureHistoryChange() {
        SavedBuild current = historySnapshot();
        if (lastHistoryState == null) {
            lastHistoryState = current;
            return;
        }
        if (sameBuildState(lastHistoryState, current)) return;
        pushHistory(undoHistory, lastHistoryState);
        redoHistory.clear();
        lastHistoryState = current;
    }

    private void commitBuildChange() {
        if (pendingBuild == null) captureHistoryChange();
        saveWorkspace();
    }

    private void undoBuildChange() {
        captureHistoryChange();
        if (undoHistory.isEmpty()) return;
        pushHistory(redoHistory, historySnapshot());
        applyHistoryState(undoHistory.pop());
    }

    private void redoBuildChange() {
        captureHistoryChange();
        if (redoHistory.isEmpty()) return;
        pushHistory(undoHistory, historySnapshot());
        applyHistoryState(redoHistory.pop());
    }

    private void applyHistoryState(SavedBuild state) {
        tabName = state.name();
        applyBuild(state);
        lastHistoryState = historySnapshot();
        notice = "";
        saveWorkspace();
        rebuildPlannerWidgets();
    }

    private void pushHistory(Deque<SavedBuild> history, SavedBuild state) {
        history.push(state);
        if (history.size() > 100) history.removeLast();
    }

    private boolean sameBuildState(SavedBuild first, SavedBuild second) {
        return first.name().equals(second.name())
                && first.characterClass().equals(second.characterClass())
                && first.level() == second.level()
                && first.equipment().equals(second.equipment())
                && first.powders().equals(second.powders())
                && first.offhands().equals(second.offhands())
                && Arrays.equals(first.assignedSkills(), second.assignedSkills())
                && first.tomes().equals(second.tomes())
                && first.aspects().equals(second.aspects())
                && first.boosts().equals(second.boosts())
                && first.abilityTrees().equals(second.abilityTrees());
    }

    private void buildTabWidgets(Layout layout) {
        WorkspaceTabs.add(parent, toolTabId, MARGIN, 2, width - MARGIN * 2, this::addDynamic);
        int classWidth = 116;
        int headerY = layout.equipmentTop + PANEL_CONTROL_INSET;
        int classX = MARGIN + layout.leftWidth - classWidth - 8;
        int resetWidth = 72;
        int resetX = classX - resetWidth - 6;
        int levelFieldWidth = 40;
        int levelFieldX = resetX - levelFieldWidth - 6;
        Component levelLabelText = Component.literal("Level");
        int levelLabelX = levelFieldX - font.width(levelLabelText) - 6;
        int nameX = MARGIN + 10;
        TextInputWidget nameField = textInput(
                nameX, headerY, levelLabelX - nameX - 6, HEADER_CONTROL_HEIGHT, "Tab name");
        nameField.setMaxLength(64);
        nameField.setTextScale(2.5F);
        nameField.setTextOffset(8, 14);
        nameField.setInput(tabName);
        nameField.setOnChange(value -> {
            try {
                if (workspace.rename(toolTabId, value)) tabName = value.trim();
            } catch (IllegalArgumentException ignored) {
            }
        });
        nameField.setOnBlur(ignored -> commitBuildChange());
        addDynamicField(nameField);

        StringWidget levelLabel = new StringWidget(levelLabelText, this.font);
        levelLabel.setPosition(levelLabelX, headerY + 8);
        dynamicLabels.add(this.addRenderableWidget(levelLabel));
        TextInputWidget levelField = textInput(
                levelFieldX, headerY, levelFieldWidth, HEADER_CONTROL_HEIGHT, "Level");
        levelField.setMaxLength(3);
        levelField.setTextScale(2.5F);
        levelField.setTextOffset(8, 14);
        levelField.setCharacterFilter(Character::isDigit);
        levelField.setInput(Integer.toString(level));
        levelField.setOnChange(text -> {
            if (!text.isEmpty()) {
                int newLevel = Math.clamp(Integer.parseInt(text), 1, 121);
                if (newLevel < level) resetAbilityTrees();
                level = newLevel;
                invalidateStats();
                skillPointPlan = BuildCalculator.optimizeSkillPoints(
                        level, equippedItems(), new ArrayList<>(selectedTomes.values()));
                skillPointError = "";
                skillPointSuccess = "";
            }
        });
        levelField.setOnBlur(ignored -> commitBuildChange());
        addDynamicField(levelField);
        addDynamic(new ThemedButton(
                resetX, headerY, resetWidth, HEADER_CONTROL_HEIGHT,
                Component.literal("Reset Build"), this::resetBuild)
                .setTextScale(1.1F)
                .setHoverText(Component.nullToEmpty("You can always use ctrl + z to undo, in case you clicked this accidentally")));

        classSelector = new ClassSelectorWidget(
                classX, headerY, classWidth, HEADER_CONTROL_HEIGHT);
        addRootWidget(classSelector);
    }

    private void resetBuild() {
        clearUnresolvedSelections();
        equipped.clear();
        powderCodes.clear();
        offhands.clear();
        selectedTomes.clear();
        selectedAspects.clear();
        selectedAbilityBoosts.clear();
        selectedPowderSpecials.clear();
        Arrays.fill(powderDamageBoosts, 0);
        selectedRaidBuffs.clear();
        selectedRaid = "notg";
        resetAbilityTrees();
        for (int i = 0; i < assignedSkills.length; i++) assignedSkills[i] = 0;
        invalidateStats();
        skillPointPlan = BuildCalculator.optimizeSkillPoints(level, List.of());
        skillPointError = "";
        skillPointSuccess = "";
        tabName = workspace.defaultBuildName(toolTabId);
        commitBuildChange();
        rebuildPlannerWidgets();
    }

    String toolTabId() { return toolTabId; }
    Screen workspaceParent() { return parent; }
    String crafterType(String slot, WynnItem current) {
        if (slot.startsWith("RING_")) return "ring";
        if (slot.equals("WEAPON") || slot.startsWith("OFFHAND_")) {
            return current == null ? selectedClass.weaponSubtype() : current.subType();
        }
        return slot.toLowerCase(Locale.ROOT);
    }
    void equipFromTool(String slot, WynnItem item) {
        if (pendingBuild != null) throw new IllegalStateException("Restore the destination build's missing data before equipping.");
        if (slot.startsWith("OFFHAND_")) {
            equipOffhand(Integer.parseInt(slot.substring("OFFHAND_".length())) - 1, item);
        } else {
            equipItem(BuildSlot.valueOf(slot), item);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (abilityPresetOverlay == AbilityPresetOverlay.NONE && !pickerOpen()) {
            updateLoadTreeButton();
        }
        if (++workspaceTicks % 40 == 0) {
            if (pendingBuild != null) {
                restorePendingBuild();
                if (pendingBuild == null) {
                    commitBuildChange();
                    rebuildPlannerWidgets();
                }
            }
            saveWorkspace();
        }
    }

    private void updateLoadTreeButton() {
        if (loadTreeButton == null) return;
        CharacterClass activeClass = TreeLoader.activeCharacterClass();
        boolean canLoadTree = activeClass == selectedClass;
        loadTreeButton.setEnabled(canLoadTree);
        if (canLoadTree) {
            loadTreeButton.setHoverText(Component.literal("Load this ability tree onto your active "
                    + selectedClass.displayName() + " class."));
        } else if (activeClass == CharacterClass.UNKNOWN) {
            loadTreeButton.setHoverText(Component.literal("Only available while playing "
                    + selectedClass.displayName() + ". Your active class could not be detected."));
        } else {
            loadTreeButton.setHoverText(Component.literal("Only available while playing "
                    + selectedClass.displayName() + ". You are currently playing "
                    + activeClass.displayName() + "."));
        }
    }

    @Override
    public void removed() {
        commitBuildChange();
        super.removed();
    }

    private void resetAbilityTrees() {
        for (CharacterClass abilityClass : CharacterClass.playableValues()) {
            abilityTreeState.reset(abilityClass);
        }
    }

    private void addDynamic(ThemedButton button) {
        dynamicButtons.add(addButton(button));
    }

    private void addPicker(ThemedButton button) {
        pickerButtons.add(button);
        addDynamic(button);
    }

    private void addDynamicField(TextInputWidget field) {
        dynamicFields.add(field);
        addRootWidget(field);
    }

    private TextInputWidget textInput(int x, int y, int width, int height, String placeholder) {
        TextInputWidget field = new TextInputWidget(
                x * 2, y * 2, width * 2, height * 2, 8, 10, 2.0F);
        field.setPlaceholder(placeholder);
        field.setBackgroundColor(CustomColor.fromInt(UiTheme.SURFACE));
        field.setFocusedColor(CustomColor.fromInt(UiTheme.hoverBackground()));
        field.setTextColor(CustomColor.fromInt(UiTheme.TEXT));
        field.setPlaceholderColor(CustomColor.fromInt(UiTheme.MUTED));
        field.setCursorColor(CustomColor.fromInt(UiTheme.TEXT));
        field.setDisabledTooltip(null);
        return field;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        double logicalX = logicalCoordinate(mouseX);
        double logicalY = logicalCoordinate(mouseY);
        if (pendingBuild != null) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        if (detailItem != null) {
            detailScroll.move(
                    (float) -Math.signum(verticalAmount) * 18.0F,
                    0.0F,
                    detailMaxScroll);
            return true;
        }
        if (pickerOpen()) {
            if (craftedSelectionOpen) {
                return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
            }
            if (pickerList != null && pickerList.containsLogical(logicalX, logicalY)) {
                pickerList.scroll(verticalAmount);
            }
            return true;
        }
        Layout layout = layout();
        if (WorkspaceTabs.scroll(parent, toolTabId, MARGIN, 2, width - MARGIN * 2,
                logicalX, logicalY, horizontalAmount, verticalAmount)) return true;
        if (abilityPresetOverlay != AbilityPresetOverlay.NONE) {
            if (abilityPresetList != null
                    && abilityPresetList.containsLogical(logicalX, logicalY)) {
                abilityPresetList.scroll(verticalAmount);
            }
            return true;
        }
        if (abilityTreeVisible && isInAbilityTreeSidebar(layout, logicalX, logicalY)) {
            abilitySidebarScroll.move(
                    (float) -Math.signum(verticalAmount) * 24.0F,
                    0.0F,
                    abilitySidebarMaxScroll);
            return true;
        }
        if (abilityTreeVisible && isInAbilityTreeArea(layout, logicalX, logicalY)) {
            AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
            if (definition != null) {
                int viewportHeight = abilityTreeBottom(layout) - abilityTreeTop(layout);
                int contentHeight = definition.maxY() * 40 + 24;
                int maxScroll = Math.max(0, contentHeight - viewportHeight);
                abilityTreeScroll.move(
                        (float) -Math.signum(verticalAmount) * 36.0F,
                        0.0F,
                        maxScroll);
            }
            return true;
        }
        if (logicalX >= layout.middleX && logicalX < layout.middleX + layout.middleWidth
                && logicalY >= layout.equipmentTop + STATS_CONTENT_OFFSET
                && logicalY < this.height - MARGIN - 28) {
            summaryScroll.move(
                    (float) -Math.signum(verticalAmount) * 18.0F,
                    0.0F,
                    summaryMaxScroll);
            return true;
        }
        if (logicalX >= layout.rightX && logicalX < layout.rightX + layout.rightWidth
                && logicalY >= MARGIN
                && logicalY < this.height - MARGIN - 28) {
            damageScroll.move(
                    (float) -Math.signum(verticalAmount) * 24.0F,
                    0.0F,
                    damageMaxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        MouseButtonEvent logical = logicalClick(click);
        clearUiFocus();
        if (pendingBuild != null) {
            return super.mouseClicked(click, doubled);
        }
        if (detailItem != null) {
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            detailItem = null;
            detailScroll.jump(0.0F);
            return true;
        }
        if (abilityPresetOverlay != AbilityPresetOverlay.NONE) {
            return super.mouseClicked(click, doubled);
        }
        if (pickerOpen() && InputUtils.button(logical.button()) == 0) {
            int pickerWidth = pickerWidth();
            int pickerHeight = pickerHeight();
            int left = (this.width - pickerWidth) / 2;
            int top = (this.height - pickerHeight) / 2;
            if (logical.x() < left || logical.x() >= left + pickerWidth
                    || logical.y() < top || logical.y() >= top + pickerHeight) {
                if (craftedSelectionOpen) {
                    craftedSelectionOpen = false;
                } else closePicker();
                MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                rebuildPlannerWidgets();
                return true;
            }
        }
        if (!pickerOpen() && classSelector != null
                && classSelector.mouseClicked(logical.x(), logical.y(), InputUtils.button(logical.button()))) return true;
        if (!pickerOpen() && InputUtils.button(logical.button()) == 0) {
            if (abilityTreeVisible
                    && (abilityTreeScrollbar.mouseClicked(logical.x(), logical.y(), InputUtils.button(logical.button()))
                    || abilitySidebarScrollbar.mouseClicked(logical.x(), logical.y(), InputUtils.button(logical.button())))) return true;
            if (!abilityTreeVisible
                    && (summaryScrollbar.mouseClicked(logical.x(), logical.y(), InputUtils.button(logical.button()))
                    || damageScrollbar.mouseClicked(logical.x(), logical.y(), InputUtils.button(logical.button())))) return true;
            Layout layout = layout();
            for (BuildSlot slot : BuildSlot.values()) {
                SlotPosition position = slotPosition(layout, slot);
                if (logical.x() >= position.x + 4 && logical.x() < position.x + 46
                        && logical.y() >= position.y + 3 && logical.y() < position.y + 44) {
                    MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                    openPicker(slot);
                    return true;
                }
            }
            for (int i = 0; i < offhands.size(); i++) {
                SlotPosition position = offhandPosition(layout, i);
                if (logical.x() >= position.x + 4 && logical.x() < position.x + 46
                        && logical.y() >= position.y + 3 && logical.y() < position.y + 44) {
                    MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                    openOffhandPicker(i);
                    return true;
                }
            }
            if (!abilityTreeVisible) {
                for (DamageCardBounds card : damageCards) {
                    if (logical.x() >= card.left() && logical.x() < card.right()
                            && logical.y() >= card.top() && logical.y() < card.bottom()) {
                        MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                        expandedSpell = expandedSpell == card.spell() ? -1 : card.spell();
                        damageScroll.jump(0.0F);
                        return true;
                    }
                }
            }
        }
        boolean handled = super.mouseClicked(click, doubled);
        if (abilityPresetOverlay == AbilityPresetOverlay.SAVE
                && abilityPresetNameField != null) {
            setFocusedWidget(abilityPresetNameField);
        }
        if (pickerOpen() && searchField != null) setFocusedWidget(searchField);
        return handled;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        if (abilityPresetOverlay != AbilityPresetOverlay.NONE) {
            return super.mouseDragged(click, deltaX, deltaY);
        }
        MouseButtonEvent logical = logicalClick(click);
        if (abilityTreeVisible && (abilityTreeScrollbar.mouseDragged(
                logical.x(), logical.y(), InputUtils.button(logical.button()), deltaX / matrixScale, deltaY / matrixScale)
                || abilitySidebarScrollbar.mouseDragged(
                logical.x(), logical.y(), InputUtils.button(logical.button()), deltaX / matrixScale, deltaY / matrixScale))) return true;
        if (!abilityTreeVisible && (summaryScrollbar.mouseDragged(logical.x(), logical.y(), InputUtils.button(logical.button()),
                deltaX / matrixScale, deltaY / matrixScale)
                || damageScrollbar.mouseDragged(logical.x(), logical.y(), InputUtils.button(logical.button()),
                deltaX / matrixScale, deltaY / matrixScale))) return true;
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        if (abilityPresetOverlay != AbilityPresetOverlay.NONE) {
            return super.mouseReleased(click);
        }
        MouseButtonEvent logical = logicalClick(click);
        if (abilityTreeVisible
                && (abilityTreeScrollbar.mouseReleased(logical.x(), logical.y(), InputUtils.button(logical.button()))
                || abilitySidebarScrollbar.mouseReleased(logical.x(), logical.y(), InputUtils.button(logical.button())))) return true;
        if (!abilityTreeVisible
                && (summaryScrollbar.mouseReleased(logical.x(), logical.y(), InputUtils.button(logical.button()))
                || damageScrollbar.mouseReleased(logical.x(), logical.y(), InputUtils.button(logical.button())))) return true;
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        boolean control = (input.modifiers() & InputConstants.MOD_CONTROL) != 0;
        if (control && matchesPrintableKey(input, InputConstants.KEY_Z, "z")) {
            undoBuildChange();
            return true;
        }
        if (control && matchesPrintableKey(input, InputConstants.KEY_Y, "y")) {
            redoBuildChange();
            return true;
        }
        if (abilityPresetOverlay != AbilityPresetOverlay.NONE
                && input.key() == InputConstants.KEY_ESCAPE) {
            closeAbilityPresetOverlay();
            return true;
        }
        if (pickerOpen()) {
            if (input.key() == InputConstants.KEY_ESCAPE) {
                if (craftedSelectionOpen) craftedSelectionOpen = false;
                else closePicker();
                rebuildPlannerWidgets();
                return true;
            }
            if ((input.key() == InputConstants.KEY_RETURN || input.key() == InputConstants.KEY_NUMPADENTER)
                    && pickerList != null) {
                pickerList.chooseFirst();
                return true;
            }
        }
        return super.keyPressed(input);
    }

    private static boolean matchesPrintableKey(KeyEvent input, int fallbackKey, String name) {
        String keyName = InputConstants.Type.KEYBOARD.getOrCreate(input.key()).getDisplayName().getString();
        return keyName == null ? input.key() == fallbackKey : keyName.equalsIgnoreCase(name);
    }

    @Override
    protected void drawPlannerContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        boolean suppressContentHover = pickerOpen()
                || classSelector != null && classSelector.consumesHover(mouseX, mouseY);
        int contentMouseX = suppressContentHover ? -1 : mouseX;
        int contentMouseY = suppressContentHover ? -1 : mouseY;
        for (TextInputWidget field : dynamicFields) field.setVisible(detailItem == null);
        if (setSummaryWidget != null) setSummaryWidget.setVisible(detailItem == null);
        ui.fill(0, 0, width, height, UiTheme.BACKGROUND);
        if (pendingBuild != null) {
            UiTheme.drawPanel(context, ui, MARGIN, MARGIN, this.width - MARGIN * 2, this.height - MARGIN * 2);
            ui.drawCenteredTextWithShadow(font,
                    fitText(restoreError, this.width - 40), this.width / 2, this.height / 2, 0xFFFFAA55);
            renderVanillaChildren(context, contentMouseX, contentMouseY, delta);
            renderWorkspaceError(context, contentMouseX, contentMouseY, delta);
            return;
        }
        Layout layout = layout();
        BuildCalculator.Result stats = calculateStats();
        renderPanels(context, layout);
        renderEquipment(context, layout);
        renderSkills(context, layout, stats);
        if (abilityTreeVisible) {
            renderAbilityTree(context, layout, contentMouseX, contentMouseY, delta);
        } else {
            if (statsView != StatsView.SETS) {
                renderSummary(context, layout, stats, contentMouseX, contentMouseY, delta);
            }
            renderDamage(context, layout, stats, contentMouseX, contentMouseY, delta);
        }
        renderVanillaChildren(context, contentMouseX, contentMouseY, delta);
        if (detailItem == null) {
            renderSkillDetails(context, layout, stats);
            renderEquipmentTooltip(context, layout, contentMouseX, contentMouseY);
        }
        if (detailItem != null) {
            renderItemDetails(context, delta);
        }
        renderWorkspaceError(context, contentMouseX, contentMouseY, delta);
        renderNotice(layout);
    }

    @Override
    protected void drawPlannerForeground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        if (pickerOpen()) {
            ThemedButton.takePendingTooltip();
            for (ThemedButton button : pickerButtons) button.draw(context, mouseX, mouseY, delta, ui);
            return;
        }
        if (abilityPresetOverlay != AbilityPresetOverlay.NONE) {
            ThemedButton.takePendingTooltip();
            for (ThemedButton button : abilityPresetButtons) {
                button.draw(context, mouseX, mouseY, delta, ui);
            }
            return;
        }
        if (abilityTreeVisible && abilityTreeWidget != null) {
            renderAbilityTreeStatus();
            if (hoveredArchetype != null) renderArchetypeTooltip(mouseX, mouseY);
            else renderAbilityTreeTooltip(mouseX, mouseY);
        }
    }

    private void renderArchetypeTooltip(int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(hoveredArchetype.name() + " Archetype")
                .withStyle(ChatFormatting.BOLD)
                .withStyle(style -> style.withColor(hoveredArchetype.color())));
        if (!hoveredArchetype.description().isBlank()) {
            lines.add(Component.empty());
            String description = hoveredArchetype.description().trim();
            int qualifierStart = description.lastIndexOf(" (");
            String main = qualifierStart < 0 ? description : description.substring(0, qualifierStart).trim();
            String qualifier = qualifierStart < 0 ? "" : description.substring(qualifierStart + 1).trim();
            lines.addAll(wrapTooltipText(main, 220, 0xFFDDDDDD));
            lines.addAll(wrapTooltipText(qualifier, 220, 0xFF666666));
        }
        renderPlannerTooltip(drawContext, lines, mouseX, mouseY);
    }

    private List<Component> wrapTooltipText(String value, int width, int color) {
        if (value.isBlank()) return List.of();
        List<Component> result = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : value.split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && font.width(candidate) > width) {
                result.add(Component.literal(line.toString()).withStyle(style -> style.withColor(color)));
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        if (!line.isEmpty()) {
            result.add(Component.literal(line.toString()).withStyle(style -> style.withColor(color)));
        }
        return List.copyOf(result);
    }

    private void renderAbilityTreeStatus() {
        if (abilityTreeStatus.isEmpty()
                || System.currentTimeMillis() >= abilityTreeStatusUntil) return;
        Layout layout = layout();
        int left = layout.middleX + 4;
        int right = layout.rightX + layout.rightWidth - 4;
        ui.drawCenteredTextWithShadow(
                font,
                abilityTreeStatus,
                left + (right - left) / 2,
                abilityTreeBottom(layout) - 13,
                abilityTreeStatus.contains("copied")
                        || abilityTreeStatus.contains("imported")
                        || abilityTreeStatus.contains("reset")
                        ? 0xFF55FF55 : 0xFFFF5555);
    }

    private void renderAbilityTreeTooltip(int mouseX, int mouseY) {
        AbilityMapData.Node hovered = abilityTreeWidget.getCurrentHoveredNode();
        AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
        if (hovered == null || hovered.meta == null || definition == null) return;
        AbilityTreeDefinition.Node node = definition.nodes().get(hovered.meta.id);
        if (node == null) return;

        List<Component> lines = abilityTooltipLines(definition, node);
        renderPlannerTooltip(drawContext, lines, mouseX, mouseY);
    }

    private List<Component> abilityTooltipLines(
            AbilityTreeDefinition definition,
            AbilityTreeDefinition.Node node
    ) {
        List<Component> lines = new ArrayList<>();
        List<Component> name = WynncraftApiHandler.parseStyledHtml(List.of(node.formattedName()));
        lines.add(name.isEmpty()
                ? Component.literal(node.name()).withStyle(ChatFormatting.BOLD)
                        .withStyle(style -> style.withColor(node.color()))
                : name.getFirst());
        lines.addAll(WynncraftApiHandler.parseStyledHtml(abilityDescriptionLines(node)));

        AbilityTreeDefinition.Archetype archetype = definition.archetypes().get(node.archetype());
        if (archetype != null) {
            lines.add(Component.empty());
            lines.add(Component.literal(archetype.name() + " Archetype")
                    .withStyle(ChatFormatting.BOLD)
                    .withStyle(style -> style.withColor(archetype.color())));
        }

        lines.add(Component.empty());
        Set<String> selected = abilityTreeState.selected(selectedClass);
        int remaining = abilityTreeState.remaining(definition, level);
        boolean alreadySelected = selected.contains(node.id());
        lines.add(abilityRequirementLine(
                alreadySelected || remaining >= node.abilityPointCost(),
                "Ability Points: ", Integer.toString(node.abilityPointCost())));
        for (String requiredId : node.requiredNodes()) {
            AbilityTreeDefinition.Node required = definition.nodes().get(requiredId);
            lines.add(abilityRequirementLine(
                    selected.contains(requiredId),
                    "Required Ability: ",
                    required == null ? requiredId : required.name()));
        }
        if (node.archetypeRequirement() != null) {
            AbilityTreeDefinition.ArchetypeRequirement requirement = node.archetypeRequirement();
            AbilityTreeDefinition.Archetype requiredArchetype =
                    definition.archetypes().get(requirement.archetype());
            int current = abilityTreeState.archetypeCounts(definition)
                    .getOrDefault(requirement.archetype(), 0);
            lines.add(abilityArchetypeRequirementLine(
                    current >= requirement.amount(),
                    "Min " + (requiredArchetype == null
                            ? requirement.archetype() : requiredArchetype.name()) + " Archetype: ",
                    current, requirement.amount()));
        }
        if (node.combatLevel() > 0) {
            lines.add(abilityRequirementLine(
                    level >= node.combatLevel(),
                    "Combat Lv. min: ", Integer.toString(node.combatLevel())));
        }
        for (String lockedId : node.locks()) {
            AbilityTreeDefinition.Node locked = definition.nodes().get(lockedId);
            lines.add(Component.literal("\u2716 ").withStyle(ChatFormatting.RED)
                    .append(Component.literal("Blocks Ability: ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(locked == null ? lockedId : locked.name())
                            .withStyle(ChatFormatting.WHITE)));
        }
        return lines;
    }

    private List<String> abilityDescriptionLines(AbilityTreeDefinition.Node node) {
        List<String> result = new ArrayList<>();
        for (String formattedLine : node.formattedDescription()) {
            String plain = WynncraftApiHandler.stripHtml(formattedLine).trim();
            if (plain.startsWith("Ability Points:")
                    || plain.startsWith("Required Ability:")
                    || plain.startsWith("Archetype Requirement:")
                    || (plain.startsWith("Min ") && plain.contains(" Archetype:"))
                    || plain.startsWith("Combat Lv")
                    || plain.startsWith("Unlocking will block:")
                    || (!node.locks().isEmpty() && plain.startsWith("- "))
                    || plain.endsWith(" Archetype")) {
                continue;
            }
            if (plain.isEmpty()) {
                if (!result.isEmpty() && !result.getLast().isEmpty()) result.add("");
            } else {
                result.add(formattedLine);
            }
        }
        while (!result.isEmpty() && result.getLast().isEmpty()) result.removeLast();
        return result;
    }

    private MutableComponent abilityRequirementLine(boolean fulfilled, String label, String value) {
        return Component.literal(fulfilled ? "\u2714 " : "\u2716 ")
                .withStyle(fulfilled ? ChatFormatting.GREEN : ChatFormatting.RED)
                .append(Component.literal(label).withStyle(ChatFormatting.GRAY))
                .append(Component.literal(value).withStyle(ChatFormatting.WHITE));
    }

    private MutableComponent abilityArchetypeRequirementLine(
            boolean fulfilled,
            String label,
            int current,
            int required
    ) {
        return Component.literal(fulfilled ? "\u2714 " : "\u2716 ")
                .withStyle(fulfilled ? ChatFormatting.GREEN : ChatFormatting.RED)
                .append(Component.literal(label).withStyle(ChatFormatting.GRAY))
                .append(Component.literal(Integer.toString(current)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal("/" + required).withStyle(ChatFormatting.GRAY));
    }

    private void renderWorkspaceError(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        String error = workspace.error();
        if (error.isEmpty()) return;
        workspaceErrorWidget.setMessage(fitText(error, this.width - 16));
        workspaceErrorWidget.draw(context, mouseX, mouseY, delta, ui);
    }

    private final class WorkspaceErrorWidget extends Widget {
        private String message = "";

        private void setMessage(String message) {
            this.message = message;
            int labelWidth = font.width(message) + 8;
            setBounds((BuilderScreen.this.width - labelWidth) / 2,
                    BuilderScreen.this.height - 15, labelWidth, 13);
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
            ui.fill(x, y, x + width, y + height, 0xEE000000);
            ui.drawCenteredTextWithShadow(font, message, x + width / 2, y + 2, 0xFFFF5555);
        }
    }

    private void renderNotice(Layout layout) {
        if (!notice.isBlank()) {
            int left = layout.middleX + 8;
            int width = layout.rightX + layout.rightWidth - left - 8;
            List<net.minecraft.util.FormattedCharSequence> lines = font.split(
                    Component.literal(notice), width - 12);
            int visibleLines = Math.min(4, lines.size());
            int height = visibleLines * 11 + 8;
            int top = this.height - MARGIN - 29 - height;
            UiTheme.drawSquarePanel(ui, left, top, width, height);
            for (int i = 0; i < visibleLines; i++) {
                ui.drawText(font, lines.get(i), left + 6, top + 5 + i * 11,
                        0xFFFFAA55, true);
            }
        }
    }

    private enum NoticeSource {
        IMPORT,
        BROWSER
    }

    private enum StatsView {
        SUMMARY,
        DETAILED,
        SETS
    }

    private void renderPanels(GuiGraphicsExtractor context, Layout layout) {
        UiTheme.drawPanel(context, ui, MARGIN, layout.equipmentTop, layout.leftWidth, layout.equipmentHeight);
        UiTheme.drawPanel(context, ui, MARGIN, layout.skillTop, layout.leftWidth, layout.skillHeight);
        UiTheme.drawPanel(context, ui, MARGIN, layout.boostTop, layout.leftWidth, layout.boostHeight);
        int mainPanelHeight = mainPanelBottom() - layout.equipmentTop;
        if (abilityTreeVisible) {
            AbilityTreeLayout treeLayout = abilityTreeLayout(layout);
            UiTheme.drawPanel(context, ui, treeLayout.treeLeft(), layout.equipmentTop,
                    treeLayout.treeWidth(), mainPanelHeight);
            UiTheme.drawPanel(context, ui, treeLayout.sidebarX(), layout.equipmentTop,
                    treeLayout.sidebarWidth(), mainPanelHeight);
        } else {
            UiTheme.drawPanel(context, ui, layout.middleX, layout.equipmentTop, layout.middleWidth,
                    mainPanelHeight);
            UiTheme.drawPanel(context, ui, layout.rightX, layout.equipmentTop, layout.rightWidth,
                    mainPanelHeight);
        }
    }

    private void renderAbilityTree(
            GuiGraphicsExtractor context,
            Layout layout,
            int mouseX,
            int mouseY,
            float delta
    ) {
        AbilityTreeLayout treeLayout = abilityTreeLayout(layout);
        int left = treeLayout.treeLeft() + 4;
        int right = treeLayout.treeLeft() + treeLayout.treeWidth() - 10;
        int top = abilityTreeTop(layout);
        int bottom = abilityTreeBottom(layout);
        int width = right - left;
        AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().get(selectedClass);
        AbilityMapData classMap = AbilityTreeCache.getClassMap(selectedClass.apiName());

        int viewportHeight = bottom - top;
        float treeScrollPosition = abilityTreeScroll.position();
        if (definition != null && classMap != null) {
            int contentHeight = definition.maxY() * 40 + 24;
            abilityTreeMaxScroll = Math.max(0, contentHeight - viewportHeight);
            abilityTreeScroll.clamp(0.0F, abilityTreeMaxScroll);
            treeScrollPosition = abilityTreeScroll.update(delta);
        }

        ui.fill(left, top, right, bottom, 0xFF383A45);
        int treeRenderOffset = Math.round(treeScrollPosition);
        drawAbilityTreeBackground(left, top, right, bottom, treeRenderOffset);

        renderAbilityTreeSidebar(context, layout, treeLayout, definition, mouseX, mouseY, delta);

        if (definition == null || classMap == null) {
            String error = AbilityTreeDatabase.getInstance().error(selectedClass);
            ui.drawCenteredTextWithShadow(
                    font,
                    error.isEmpty() ? "Loading live Wynncraft ability tree..." : error,
                    left + width / 2,
                    (top + bottom) / 2,
                    error.isEmpty() ? 0xFFAAAAAA : 0xFFFF5555);
            abilityTreeWidget.setVisible(false);
            return;
        }

        int treeTop = top;
        viewportHeight = bottom - treeTop;
        int minNodeX = definition.nodes().values().stream()
                .mapToInt(AbilityTreeDefinition.Node::x).min().orElse(5);
        int maxNodeX = definition.nodes().values().stream()
                .mapToInt(AbilityTreeDefinition.Node::x).max().orElse(5);
        int contentCenter = Math.round((minNodeX + maxNodeX) * 37.5F + 987.5F);
        int widgetX = left + right - contentCenter;
        int widgetTopOffset = 30;
        int widgetY = treeTop * 2 - widgetTopOffset;
        int widgetBotLimit = viewportHeight * 2 + widgetTopOffset;
        abilityTreeWidget.setVisible(true);
        abilityTreeWidget.setClassName(selectedClass.apiName());
        abilityTreeWidget.setViewport(
                widgetX, widgetY, width * 2, viewportHeight * 2, widgetBotLimit);
        abilityTreeWidget.setClipBounds(
                left * 2, treeTop * 2, width * 2, viewportHeight * 2);
        if (abilityTreeWidget.classTree != classMap) {
            abilityTreeWidget.setClassTree(classMap);
        }
        abilityTreeWidget.setScrollOffset(treeRenderOffset * 2);
        abilityTreeWidget.setSelectedIds(abilityTreeState.selected(selectedClass));
        abilityTreeWidget.setSearchIds(abilityTreeSearchNodeIds(definition));
        abilityTreeWidget.setSearchActive(!abilityTreeSearch.isBlank());
        Set<String> warningNodeIds = new LinkedHashSet<>(abilityTreeNoticeNodeIds);
        warningNodeIds.addAll(nodeIdsMentionedInWarnings(definition, abilityTreeNotices));
        abilityTreeWidget.setHighlightedIds(
                warningNodeIds,
                abilityTreeErrorNodeIds(
                        definition,
                        abilityTreeState.archetypeCounts(definition),
                        AbilityTreeState.abilityPointsForLevel(level)));
        abilityTreeScrollbar.configure(
                treeLayout.treeLeft() + treeLayout.treeWidth() - 8,
                treeTop - 2,
                viewportHeight + 2,
                abilityTreeMaxScroll);
        abilityTreeScrollbar.draw(context, mouseX, mouseY, delta, ui);

    }

    private void drawAbilityTreeBackground(int left, int top, int right, int bottom, int scrollOffset) {
        int tileWidth = right - left + 48;
        int tileHeight = Math.round(tileWidth * 0.7F);
        int startY = top - 24 - Math.floorMod(scrollOffset, tileHeight);

        ui.enableScissor(left, top, right, bottom);
        for (int y = startY; y < bottom; y += tileHeight) {
            ui.drawTexture(
                    GuiPipeline.TEXTURED,
                    TREE_BACKGROUND,
                    left - 24, y,
                    315, 23,
                    tileWidth, tileHeight,
                    274, 174,
                    590, 220);
        }
        ui.disableScissor();
    }

    private void renderAbilityTreeSidebar(
            GuiGraphicsExtractor context,
            Layout layout,
            AbilityTreeLayout treeLayout,
            AbilityTreeDefinition definition,
            int mouseX,
            int mouseY,
            float delta
    ) {
        int x = treeLayout.sidebarX() + 8;
        int width = treeLayout.sidebarWidth() - 22;
        int y = layout.equipmentTop + 8;
        hoveredArchetype = null;
        if (definition == null) {
            drawAbilitySummaryCentered(Component.literal("Loading..."),
                    x + width / 2, y, 0xFFAAAAAA);
            return;
        }
        Map<String, Integer> counts = abilityTreeState.archetypeCounts(definition);
        int spent = abilityTreeState.spent(definition);
        int capacity = AbilityTreeState.abilityPointsForLevel(level);
        drawLargeCenteredText(
                Component.literal(spent + "/" + capacity + " AP").withStyle(ChatFormatting.BOLD),
                x + width / 2, y, 0xFFFFFFFF);
        y += 18;
        List<AbilityTreeDefinition.Archetype> archetypes = new ArrayList<>(
                definition.archetypes().values());
        int columnWidth = width / Math.max(1, archetypes.size());
        int iconSize = 52;
        for (int i = 0; i < archetypes.size(); i++) {
            AbilityTreeDefinition.Archetype archetype = archetypes.get(i);
            int centerX = x + columnWidth * i + columnWidth / 2;
            int iconX = centerX - iconSize / 2;
            int count = counts.getOrDefault(archetype.id(), 0);
            ArchetypeIcon icon = archetypeIcon(archetype.name());
            ui.drawTexture(GuiPipeline.TEXTURED, ARCHETYPE_ICONS, iconX, y,
                    icon.u(), icon.v(), iconSize, iconSize, 32, 32, 96, 160);
            if (mouseX >= iconX && mouseX < iconX + iconSize
                    && mouseY >= y && mouseY < y + iconSize) {
                hoveredArchetype = archetype;
            }
            drawAbilitySummaryCentered(Component.literal(count + " pts"),
                    centerX, y + iconSize + 1, archetype.color());
            drawAbilitySummaryCentered(
                    Component.literal(fitText(archetype.name(),
                            Math.round((columnWidth - 4) / ABILITY_SUMMARY_TEXT_SCALE))),
                    centerX, y + iconSize + 15, archetype.color());
        }
        y += iconSize + 36;
        drawAbilitySummaryText(
                Component.literal("Active Abilities").withStyle(ChatFormatting.BOLD),
                x, y, 0xFFFFFFFF);

        int listTop = y + 17;
        int listBottom = abilityTreeBottom(layout) - 29;
        List<String> warnings = abilityTreeWarnings(definition, counts, capacity);
        List<net.minecraft.util.FormattedCharSequence> importWarningLines = new ArrayList<>();
        for (String warning : abilityTreeNotices) {
            importWarningLines.addAll(font.split(
                    Component.literal(warning), Math.round(width / ABILITY_SUMMARY_TEXT_SCALE)));
        }
        List<net.minecraft.util.FormattedCharSequence> warningLines = new ArrayList<>();
        for (String warning : warnings) {
            warningLines.addAll(font.split(
                    Component.literal(warning), Math.round(width / ABILITY_SUMMARY_TEXT_SCALE)));
        }
        List<AbilitySidebarEntry> entries = abilitySidebarEntries(
                definition, Math.round((width - 10) / ABILITY_SUMMARY_TEXT_SCALE));
        int contentHeight = abilityTreeNotices.isEmpty()
                ? 0 : 18 + importWarningLines.size() * 14 + 5;
        if (!warnings.isEmpty()) contentHeight += 18 + warningLines.size() * 14 + 5;
        if (warnings.isEmpty() && entries.isEmpty()) {
            contentHeight += ABILITY_SUMMARY_LINE_HEIGHT;
        }
        for (AbilitySidebarEntry entry : entries) contentHeight += entry.height() + 4;
        abilitySidebarMaxScroll = Math.max(0, contentHeight - (listBottom - listTop));
        abilitySidebarScroll.clamp(0.0F, abilitySidebarMaxScroll);
        int contentY = listTop - Math.round(abilitySidebarScroll.update(delta));
        if (abilityTreeWarningDismissButton != null) {
            abilityTreeWarningDismissButton.setPosition(x + width - 14, contentY - 2);
            abilityTreeWarningDismissButton.setVisible(!abilityTreeNotices.isEmpty()
                    && abilityPresetOverlay == AbilityPresetOverlay.NONE
                    && !pickerOpen()
                    && contentY >= listTop && contentY + 12 <= listBottom);
        }

        UiTheme.enableScissor(context, ui, x - 2, listTop, x + width + 2, listBottom);
        if (!abilityTreeNotices.isEmpty()) {
            drawAbilitySummaryText(
                    Component.literal("ATree Warning!").withStyle(ChatFormatting.BOLD),
                    x, contentY, 0xFFFFAA00);
            contentY += 17;
            for (net.minecraft.util.FormattedCharSequence warning : importWarningLines) {
                drawAbilitySummaryText(warning, x, contentY, 0xFFFFCC55);
                contentY += 14;
            }
            contentY += 5;
        }
        if (!warnings.isEmpty()) {
            drawAbilitySummaryText(
                    Component.literal("ATree Error!").withStyle(ChatFormatting.BOLD),
                    x, contentY, 0xFFFF5555);
            contentY += 17;
            for (net.minecraft.util.FormattedCharSequence warning : warningLines) {
                drawAbilitySummaryText(warning, x, contentY, 0xFFFF7777);
                contentY += 14;
            }
            contentY += 5;
        } else if (entries.isEmpty()) {
            drawAbilitySummaryText(Component.literal("No abilities selected"),
                    x, contentY, 0xFF777777);
        }
        for (AbilitySidebarEntry entry : entries) {
            int cardY = contentY;
            if (cardY + entry.height() >= listTop && cardY < listBottom) {
                UiTheme.drawRoundedBox(context, ui, x, cardY, width, entry.height(),
                        UiTheme.SURFACE, entry.node().color());
                drawAbilitySummaryText(
                        Component.literal(entry.node().name()).withStyle(ChatFormatting.BOLD),
                        x + 5, cardY + 4, entry.node().color());
                int textY = cardY + 19;
                for (net.minecraft.util.FormattedCharSequence line : entry.lines()) {
                    drawAbilitySummaryText(line, x + 5, textY, 0xFFAAAAAA);
                    textY += ABILITY_SUMMARY_LINE_HEIGHT;
                }
            }
            contentY += entry.height() + 4;
        }
        ui.disableScissor();
        abilitySidebarScrollbar.configure(
                treeLayout.sidebarX() + treeLayout.sidebarWidth() - 8,
                listTop,
                listBottom - listTop,
                abilitySidebarMaxScroll);
        abilitySidebarScrollbar.draw(context, mouseX, mouseY, delta, ui);
    }

    private List<AbilitySidebarEntry> abilitySidebarEntries(
            AbilityTreeDefinition definition,
            int textWidth
    ) {
        Set<String> selected = abilityTreeState.selected(selectedClass);
        int cacheKey = 31 * (31 * System.identityHashCode(definition) + selected.hashCode())
                + textWidth;
        if (cacheKey == abilitySidebarEntriesCacheKey) return abilitySidebarEntriesCache;
        List<AbilitySidebarEntry> result = new ArrayList<>();
        for (AbilityTreeDefinition.Node node : definition.nodes().values()) {
            if (!selected.contains(node.id()) || !node.sidebarAbility()) continue;
            List<net.minecraft.util.FormattedCharSequence> wrapped = new ArrayList<>();
            for (Component line : WynncraftApiHandler.parseStyledHtml(abilityDescriptionLines(node))) {
                if (line.getString().isEmpty()) {
                    wrapped.add(Component.empty().getVisualOrderText());
                } else {
                    wrapped.addAll(font.split(line, textWidth));
                }
            }
            result.add(new AbilitySidebarEntry(node, List.copyOf(wrapped),
                    26 + wrapped.size() * ABILITY_SUMMARY_LINE_HEIGHT));
        }
        abilitySidebarEntriesCacheKey = cacheKey;
        abilitySidebarEntriesCache = List.copyOf(result);
        return abilitySidebarEntriesCache;
    }

    private void drawLargeCenteredText(Component text, int x, int y, int color) {
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(1.5F, 1.5F);
        ui.drawCenteredTextWithShadow(font, text, 0, 0, color);
        ui.popMatrix();
    }

    private void drawAbilitySummaryText(Component text, int x, int y, int color) {
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(ABILITY_SUMMARY_TEXT_SCALE, ABILITY_SUMMARY_TEXT_SCALE);
        ui.drawTextWithShadow(font, text, 0, 0, color);
        ui.popMatrix();
    }

    private void drawAbilitySummaryText(
            net.minecraft.util.FormattedCharSequence text, int x, int y, int color
    ) {
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(ABILITY_SUMMARY_TEXT_SCALE, ABILITY_SUMMARY_TEXT_SCALE);
        ui.drawText(font, text, 0, 0, color, true);
        ui.popMatrix();
    }

    private void drawAbilitySummaryCentered(Component text, int x, int y, int color) {
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(ABILITY_SUMMARY_TEXT_SCALE, ABILITY_SUMMARY_TEXT_SCALE);
        ui.drawCenteredTextWithShadow(font, text, 0, 0, color);
        ui.popMatrix();
    }

    private ArchetypeIcon archetypeIcon(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "boltslinger" -> new ArchetypeIcon(0, 0);
            case "sharpshooter" -> new ArchetypeIcon(32, 0);
            case "trapper" -> new ArchetypeIcon(64, 0);
            case "acrobat" -> new ArchetypeIcon(0, 32);
            case "shadestepper" -> new ArchetypeIcon(32, 32);
            case "trickster" -> new ArchetypeIcon(64, 32);
            case "arcanist" -> new ArchetypeIcon(0, 64);
            case "light bender" -> new ArchetypeIcon(32, 64);
            case "riftwalker" -> new ArchetypeIcon(64, 64);
            case "acolyte" -> new ArchetypeIcon(0, 96);
            case "ritualist" -> new ArchetypeIcon(32, 96);
            case "summoner" -> new ArchetypeIcon(64, 96);
            case "battle monk" -> new ArchetypeIcon(0, 128);
            case "fallen" -> new ArchetypeIcon(32, 128);
            case "paladin" -> new ArchetypeIcon(64, 128);
            default -> new ArchetypeIcon(0, 0);
        };
    }

    private List<String> abilityTreeWarnings(
            AbilityTreeDefinition definition,
            Map<String, Integer> archetypeCounts,
            int capacity
    ) {
        List<String> warnings = new ArrayList<>();
        Set<String> selected = abilityTreeState.selected(selectedClass);
        if (abilityTreeState.spent(definition) > capacity) warnings.add("Too many ability points assigned");
        for (AbilityTreeDefinition.Node node : definition.nodes().values()) {
            if (!selected.contains(node.id())) continue;
            if (node.combatLevel() > level) warnings.add(node.name() + ": requires combat level " + node.combatLevel());
            for (String required : node.requiredNodes()) {
                if (!selected.contains(required)) {
                    AbilityTreeDefinition.Node requiredNode = definition.nodes().get(required);
                    warnings.add(node.name() + ": requires "
                            + (requiredNode == null ? required : requiredNode.name()));
                }
            }
            if (node.archetypeRequirement() != null) {
                AbilityTreeDefinition.ArchetypeRequirement requirement = node.archetypeRequirement();
                int current = archetypeCounts.getOrDefault(requirement.archetype(), 0);
                if (requirement.archetype().equals(node.archetype())) current--;
                if (current < requirement.amount()) {
                    AbilityTreeDefinition.Archetype archetype = definition.archetypes()
                            .get(requirement.archetype());
                    warnings.add(node.name() + ": requires " + requirement.amount() + " "
                            + (archetype == null ? requirement.archetype() : archetype.name())
                            + " points");
                }
            }
            for (String locked : node.locks()) {
                if (selected.contains(locked) && node.id().compareTo(locked) < 0) {
                    AbilityTreeDefinition.Node lockedNode = definition.nodes().get(locked);
                    warnings.add(node.name() + " blocks "
                            + (lockedNode == null ? locked : lockedNode.name()));
                }
            }
        }
        return warnings;
    }

    private Set<String> abilityTreeErrorNodeIds(
            AbilityTreeDefinition definition,
            Map<String, Integer> archetypeCounts,
            int capacity
    ) {
        Set<String> result = new LinkedHashSet<>();
        Set<String> selected = abilityTreeState.selected(selectedClass);
        if (abilityTreeState.spent(definition) > capacity) result.addAll(selected);
        for (AbilityTreeDefinition.Node node : definition.nodes().values()) {
            if (!selected.contains(node.id())) continue;
            if (node.combatLevel() > level) result.add(node.id());
            for (String required : node.requiredNodes()) {
                if (!selected.contains(required)) {
                    result.add(node.id());
                    if (definition.nodes().containsKey(required)) result.add(required);
                }
            }
            if (node.archetypeRequirement() != null) {
                AbilityTreeDefinition.ArchetypeRequirement requirement = node.archetypeRequirement();
                int current = archetypeCounts.getOrDefault(requirement.archetype(), 0);
                if (requirement.archetype().equals(node.archetype())) current--;
                if (current < requirement.amount()) result.add(node.id());
            }
            for (String locked : node.locks()) {
                if (selected.contains(locked)) {
                    result.add(node.id());
                    result.add(locked);
                }
            }
        }
        return Set.copyOf(result);
    }

    private Set<String> skippedAbilityIds(WynnBuilderTreeCodec.EncodeResult encoded) {
        Set<String> result = new LinkedHashSet<>(abilityTreeState.selected(selectedClass));
        result.removeAll(encoded.encoded());
        return Set.copyOf(result);
    }

    private Set<String> abilityTreeSearchNodeIds(AbilityTreeDefinition definition) {
        if (definition == null || abilityTreeSearch.isBlank()) return Set.of();
        String search = abilityTreeSearch.strip().toLowerCase(Locale.ROOT);
        Set<String> result = new LinkedHashSet<>();
        for (AbilityTreeDefinition.Node node : definition.nodes().values()) {
            boolean matchesLore = node.description().stream().anyMatch(line -> line.toLowerCase(Locale.ROOT).contains(search));
            if (node.name().toLowerCase(Locale.ROOT).contains(search) || matchesLore) {
                result.add(node.id());
            }
        }
        return Set.copyOf(result);
    }

    private Set<String> nodeIdsMentionedInWarnings(
            AbilityTreeDefinition definition,
            List<String> warnings
    ) {
        Set<String> result = new LinkedHashSet<>();
        for (AbilityTreeDefinition.Node node : definition.nodes().values()) {
            for (String warning : warnings) {
                if (warning.contains(node.name())) {
                    result.add(node.id());
                    break;
                }
            }
        }
        return Set.copyOf(result);
    }

    private int abilityTreeTop(Layout layout) {
        return layout.equipmentTop + PANEL_CONTROL_INSET + VIEW_SWITCH_OFFSET
                + ABILITY_TREE_CONTENT_OFFSET;
    }

    private int abilityTreeBottom(Layout layout) {
        return mainPanelBottom() - 4;
    }

    private int mainPanelBottom() {
        return this.height - MARGIN - 28;
    }

    private boolean isInAbilityTreeArea(Layout layout, double mouseX, double mouseY) {
        AbilityTreeLayout treeLayout = abilityTreeLayout(layout);
        return mouseX >= treeLayout.treeLeft()
                && mouseX < treeLayout.treeLeft() + treeLayout.treeWidth()
                && mouseY >= abilityTreeTop(layout)
                && mouseY < abilityTreeBottom(layout);
    }

    private boolean isInAbilityTreeSidebar(Layout layout, double mouseX, double mouseY) {
        AbilityTreeLayout treeLayout = abilityTreeLayout(layout);
        return mouseX >= treeLayout.sidebarX()
                && mouseX < treeLayout.sidebarX() + treeLayout.sidebarWidth()
                && mouseY >= layout.equipmentTop
                && mouseY < abilityTreeBottom(layout) - 29;
    }

    private AbilityTreeLayout abilityTreeLayout(Layout layout) {
        int areaLeft = layout.middleX;
        int areaRight = layout.rightX + layout.rightWidth;
        int areaWidth = areaRight - areaLeft;
        int sidebarWidth = Math.clamp(areaWidth / 3, 180, 220);
        int gap = GAP;
        int treeWidth = areaWidth - sidebarWidth - gap;
        return new AbilityTreeLayout(
                areaLeft, treeWidth, areaLeft + treeWidth + gap, sidebarWidth);
    }

    private BuilderFooterLayout builderFooterLayout(Layout layout) {
        int buttonX = layout.middleX;
        int buttonRight = layout.rightX + layout.rightWidth;
        int buttonWidth = (buttonRight - buttonX - 20) / 6;
        return new BuilderFooterLayout(buttonX, buttonWidth, buttonRight);
    }

    private void renderEquipment(GuiGraphicsExtractor context, Layout layout) {
        for (BuildSlot slot : BuildSlot.values()) {
            SlotPosition position = slotPosition(layout, slot);
            WynnItem item = equipped.get(slot);
            int border = item == null ? UiTheme.BORDER : tierRgb(item.tier());
            UiTheme.drawRoundedBox(context, ui, position.x + 4, position.y + 3, 42, 41, UiTheme.SURFACE, border);
            if (item == null) {
                ui.drawCenteredTextWithShadow(this.font,
                        Component.literal(slot.shortLabel), position.x + 25, position.y + 19, 0xAAAAAA);
            }
            if (item != null) {
                drawEquipmentIcon(context, slot, item, position.x + 11, position.y + 9);
                renderSkillRequirementWarning(position, item);
                String powders = powderCodes.getOrDefault(slot, "");
                String primary = slot == BuildSlot.WEAPON
                        ? format(BuildCalculator.weaponBaseDps(item, powders))
                        : format(BuildCalculator.armorHealthWithPowders(item, powders));
                int primaryX = position.x + 51;
                int primaryColor = slot == BuildSlot.WEAPON ? 0xFFFFAA00 : 0xFFFF5555;
                if (slot == BuildSlot.WEAPON) {
                    drawPixelWeapon(context, primaryX, position.y + 9);
                    primaryX += 11;
                } else {
                    drawPixelHeart(context, primaryX, position.y + 11);
                    primaryX += 11;
                }
                drawEquipmentStatText(primary, primaryX, position.y + 10, primaryColor);
                drawEquipmentStatText("Lv. " + item.stat("lvl"),
                        position.x + 51, position.y + 28, 0xFFFFFFFF);
            }
        }
        for (int i = 0; i < offhands.size(); i++) {
            Offhand offhand = offhands.get(i);
            SlotPosition position = offhandPosition(layout, i);
            WynnItem item = offhand.item();
            UiTheme.drawRoundedBox(context, ui, position.x + 4, position.y + 3, 42, 41,
                    UiTheme.SURFACE, tierRgb(item.tier()));
            drawEquipmentIcon(context, BuildSlot.WEAPON, item, position.x + 11, position.y + 9);
            renderSkillRequirementWarning(position, item);
            int primaryX = position.x + 51;
            drawPixelWeapon(context, primaryX, position.y + 9);
            primaryX += 11;
            drawEquipmentStatText(format(BuildCalculator.weaponBaseDps(item, offhand.powders())),
                    primaryX, position.y + 10, 0xFFFFAA00);
            drawEquipmentStatText("Lv. " + item.stat("lvl"),
                    position.x + 51, position.y + 28, 0xFFFFFFFF);
        }
    }

    private void drawEquipmentStatText(String text, int x, int y, int color) {
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(EQUIPMENT_STAT_TEXT_SCALE, EQUIPMENT_STAT_TEXT_SCALE);
        ui.drawTextWithShadow(font, text, 0, 0, color);
        ui.popMatrix();
    }

    private void renderEquipmentTooltip(GuiGraphicsExtractor context, Layout layout, int mouseX, int mouseY) {
        if (pickerOpen() || abilityPresetOverlay != AbilityPresetOverlay.NONE) return;
        for (BuildSlot slot : BuildSlot.values()) {
            WynnItem item = equipped.get(slot);
            if (item == null) continue;
            SlotPosition position = slotPosition(layout, slot);
            if (mouseX >= position.x + 11 && mouseX < position.x + 39
                    && mouseY >= position.y + 9 && mouseY < position.y + 37) {
                renderItemTooltip(context, item, mouseX, mouseY, true);
                return;
            }
        }
        for (int i = 0; i < offhands.size(); i++) {
            SlotPosition position = offhandPosition(layout, i);
            if (mouseX >= position.x + 11 && mouseX < position.x + 39
                    && mouseY >= position.y + 9 && mouseY < position.y + 37) {
                renderItemTooltip(context, offhands.get(i).item(), mouseX, mouseY, true);
                return;
            }
        }
    }

    private void renderSkillRequirementWarning(SlotPosition position, WynnItem item) {
        if (meetsCurrentSkillRequirements(item)) return;
        ui.pushMatrix();
        ui.translate(position.x + 25, position.y + 12);
        ui.scale(3.0F, 3.0F);
        ui.drawCenteredTextWithShadow(
                font, Component.literal("!").withStyle(ChatFormatting.BOLD), 0, 0, NEGATIVE);
        ui.popMatrix();
    }

    private void drawPixelHeart(GuiGraphicsExtractor context, int x, int y) {
        int red = 0xFFFF3030;
        ui.fill(x + 1, y, x + 3, y + 1, red);
        ui.fill(x + 4, y, x + 6, y + 1, red);
        ui.fill(x, y + 1, x + 7, y + 3, red);
        ui.fill(x + 1, y + 3, x + 6, y + 4, red);
        ui.fill(x + 2, y + 4, x + 5, y + 5, red);
        ui.fill(x + 3, y + 5, x + 4, y + 6, red);
    }

    private void drawPixelWeapon(GuiGraphicsExtractor context, int x, int y) {
        int blade = 0xFFE8E8E8;
        int shadow = 0xFF888888;
        int gold = 0xFFFFAA00;
        ui.fill(x + 7, y, x + 9, y + 2, blade);
        ui.fill(x + 6, y + 1, x + 8, y + 3, blade);
        ui.fill(x + 5, y + 2, x + 7, y + 4, blade);
        ui.fill(x + 4, y + 3, x + 6, y + 5, blade);
        ui.fill(x + 3, y + 4, x + 5, y + 6, blade);
        ui.fill(x + 7, y + 2, x + 8, y + 3, shadow);
        ui.fill(x + 2, y + 5, x + 5, y + 7, gold);
        ui.fill(x + 1, y + 7, x + 3, y + 9, gold);
        ui.fill(x, y + 8, x + 2, y + 10, 0xFFAA5500);
    }

    private void drawEquipmentIcon(
            GuiGraphicsExtractor context,
            BuildSlot slot,
            WynnItem item,
            int x,
            int y
    ) {
        drawEquipmentIcon(context, slot, item, x, y, 28);
    }

    private void drawEquipmentIcon(GuiGraphicsExtractor context, BuildSlot slot, WynnItem item, int x, int y, int size) {
        if (item.isCrafted()) {
            EquipmentSprites.draw(context, item.subType(), x, y, size);
            return;
        }
        ItemStack stack = equipmentIcon(slot, item);
        int sprite = switch (slot) {
            case RING_1, RING_2 -> 9;
            case BRACELET -> 10;
            case NECKLACE -> 11;
            default -> -1;
        };
        if (sprite >= 0 && (stack.isEmpty() || item.customModelData() <= 0)) {
            ui.drawTexture(GuiPipeline.TEXTURED, EQUIPMENT_TEXTURE,
                    x, y, sprite * 120, 0, size, size, 120, 120, 1440, 120);
            return;
        }
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(size / 16.0F, size / 16.0F);
        ui.drawItem(stack, 0, 0);
        ui.popMatrix();
    }

    private ItemStack equipmentIcon(BuildSlot slot, WynnItem item) {
        return iconCache.computeIfAbsent(item, ignored -> createEquipmentIcon(slot, item));
    }

    private static ItemStack createEquipmentIcon(BuildSlot slot, WynnItem item) {
        return PlannerItemIcons.create(slot.name(), item);
    }

    private String fitText(String value, int width) {
        if (this.font.width(value) <= width) {
            return value;
        }
        String ellipsis = "...";
        return this.font.plainSubstrByWidth(
                value, Math.max(0, width - this.font.width(ellipsis))) + ellipsis;
    }

    private void renderSkills(GuiGraphicsExtractor context, Layout layout, BuildCalculator.Result stats) {
        int skillCardsWidth = layout.leftWidth - 8;
        int top = layout.skillTop + 26;
        for (int i = 0; i < SKILL_NAMES.length; i++) {
            int x = MARGIN + 4 + skillCardsWidth * i / 5;
            int cardWidth = skillCardsWidth * (i + 1) / 5 - skillCardsWidth * i / 5;
            UiTheme.drawRoundedBox(context, ui, x + 2, layout.skillTop + 5, cardWidth - 4, SKILL_CARD_HEIGHT,
                    UiTheme.SURFACE, UiTheme.BORDER);
        }
        int remaining = availableSkillPoints() - totalAssigned();
        int overCapSkill = firstOverCapSkill();
        boolean hasStatus = overCapSkill >= 0 || !skillPointError.isBlank() || !skillPointSuccess.isBlank();
        int assignedLineY = layout.skillTop + layout.skillHeight - (hasStatus ? 26 : 14);
        String remainingPrefix = "Assigned " + totalAssigned() + " skillpoints. Remaining: ";
        String remainingValue = Integer.toString(remaining);
        int remainingWidth = this.font.width(remainingPrefix + remainingValue);
        int statusLeft = offhands.isEmpty()
                ? MARGIN + 8 + AUTO_ASSIGN_WIDTH + 8
                : MARGIN + 16 + AUTO_ASSIGN_MAIN_WIDTH + AUTO_ASSIGN_ALL_WIDTH;
        int statusWidth = layout.leftWidth - (statusLeft - MARGIN) - 8;
        int remainingX = statusLeft + (statusWidth - remainingWidth) / 2;
        ui.drawTextWithShadow(this.font,
                remainingPrefix, remainingX, assignedLineY, 0xFFFFFFFF);
        ui.drawTextWithShadow(this.font,
                remainingValue, remainingX + this.font.width(remainingPrefix), assignedLineY,
                remaining < 0 ? NEGATIVE : POSITIVE);
        if (hasStatus) {
            SkillPointWarning warning = overCapSkill < 0 ? null : SkillPointWarning.forBuild(
                    level, assignedSkills, new ArrayList<>(selectedTomes.values())).orElseThrow();
            boolean successStatus = warning == null && skillPointError.isBlank();
            String message = !skillPointError.isBlank()
                    ? skillPointError
                    : warning != null ? warning.message() : skillPointSuccess;
            float scale = Math.min(1.0F, statusWidth / (float) font.width(message));
            drawScaledCenteredText(context, Component.literal(message),
                    statusLeft + statusWidth / 2, assignedLineY + 12,
                    successStatus ? POSITIVE
                            : warning != null && warning.tomeSuggestion() ? 0xFFFFAA00 : 0xFFFF5555,
                    scale);
        }
    }

    private void renderSkillDetails(
            GuiGraphicsExtractor context,
            Layout layout,
            BuildCalculator.Result stats
    ) {
        int skillCardsWidth = layout.leftWidth - 8;
        int top = layout.skillTop + 11;
        for (int i = 0; i < SKILL_NAMES.length; i++) {
            int x = MARGIN + 4 + skillCardsWidth * i / 5;
            int cardWidth = skillCardsWidth * (i + 1) / 5 - skillCardsWidth * i / 5;
            int centerX = x + cardWidth / 2;
            int iconSize = 12;
            int iconGap = 4;
            int nameWidth = Math.round(this.font.width(SKILL_NAMES[i]) * 1.2f);
            int nameGroupWidth = iconSize + iconGap + nameWidth;
            int iconX = centerX - nameGroupWidth / 2;
            ui.drawTexture(GuiPipeline.TEXTURED, SKILL_ICONS[i], iconX, layout.skillTop + 8,
                    0, 0, iconSize, iconSize, 16, 16, 16, 16);
            drawScaledCenteredText(context,
                    Component.literal(SKILL_NAMES[i]).withStyle(SKILL_COLORS[i]),
                    iconX + iconSize + iconGap + nameWidth / 2,
                    layout.skillTop + 10, 0xFFFFFFFF, 1.2f);
            drawScaledCenteredText(context,
                    Component.literal("Assign: " + assignedSkills[i]).withStyle(ChatFormatting.WHITE),
                    centerX, top + 36, 0xFFFFFFFF, 1.2f);
            drawScaledCenteredText(context,
                    Component.literal("Original: " + skillPointPlan.finalSkills()[i])
                            .withStyle(ChatFormatting.WHITE),
                    centerX, top + 48, 0xFFFFFFFF, 1.2f);
            drawScaledCenteredText(context,
                    Component.literal(String.format("%.1f%% %s",
                                    BuildCalculator.skillEffectPercentage(i, stats.skills()[i]), SKILL_EFFECTS[i]))
                            .withStyle(SKILL_COLORS[i]),
                    centerX, top + 61, 0xFFFFFFFF, 1.2f);
        }
    }

    private void drawScaledCenteredText(
            GuiGraphicsExtractor context,
            Component text,
            int centerX,
            int y,
            int color,
            float scale
    ) {
        ui.pushMatrix();
        ui.translate(centerX, y);
        ui.scale(scale, scale);
        ui.drawCenteredTextWithShadow(this.font, text, 0, 0, color);
        ui.popMatrix();
    }

    private int firstOverCapSkill() {
        for (int i = 0; i < assignedSkills.length; i++) {
            if (assignedSkills[i] > 100) {
                return i;
            }
        }
        return -1;
    }

    private void renderSummary(GuiGraphicsExtractor context, Layout layout, BuildCalculator.Result stats,
            int mouseX, int mouseY, float delta) {
        int x = layout.middleX + 12;
        int viewportTop = layout.equipmentTop + STATS_CONTENT_OFFSET;
        int viewportBottom = this.height - MARGIN - 28;
        int visibleScroll = Math.round(summaryScroll.update(delta));
        int y = viewportTop + PANEL_CONTROL_INSET - visibleScroll;
        int valueX = layout.middleX + layout.middleWidth - 12;
        Map<String, Integer> ids = stats.ids();

        ui.enableScissor(layout.middleX + 4, viewportTop,
                layout.middleX + layout.middleWidth - 4, viewportBottom);
        try {
            y = summaryLine(context, x, valueX, y, "\u2665 Total HP:",
                    format(stats.health()), FIRE, 0xFFFFFFFF);
            y = summaryLine(context, x, valueX, y, "Effective HP:",
                    format(stats.effectiveHp()), 0xFFFFFFFF, 0xFFFFFFFF);
            y = summaryLine(context, x, valueX, y, "Effective HP (no agi):",
                    format(stats.effectiveHpNoAgility()), 0xFFFFFFFF, 0xFFFFFFFF);
            y = summaryLine(context, x, valueX, y, "\u2665 HP Regen (Total):",
                    format(stats.healthRegen()), FIRE, 0xFFFFFFFF);
            if (stats.healthRegen() != 0) {
                y = summaryLine(context, x, valueX, y, "Effective HP Regen:",
                        format(stats.healthRegen() * stats.effectiveHp() / Math.max(1, stats.health())),
                        0xFFFFFFFF);
            }
            String[] elements = {"\u2618 Earth Def (Total):", "\u2726 Thunder Def (Total):",
                    "\u2749 Water Def (Total):", "\u2739 Fire Def (Total):", "\u2733 Air Def (Total):"};
            int[] colors = {EARTH, THUNDER, WATER, FIRE, AIR};
            for (int i = 0; i < elements.length; i++) {
                if (stats.defenses()[i] != 0) {
                    y = summaryLine(context, x, valueX, y,
                            elements[i], format(stats.defenses()[i]), colors[i]);
                }
            }
            if (statsView == StatsView.DETAILED) {
                y = summaryLine(context, x, valueX, y, "Damage Absorbed:",
                        format(BuildCalculator.skillEffectPercentage(3, stats.skills()[3])) + "%",
                        0xFFFFFFFF);
                y = summaryLine(context, x, valueX, y, "Dodge Chance:",
                        format(BuildCalculator.skillEffectPercentage(4, stats.skills()[4])) + "%",
                        0xFFFFFFFF);
            }

            StatDisplay[] firstGroup = statsView == StatsView.DETAILED ? DETAILED_SUSTAIN_STATS : SUMMARY_STATS;
            if (hasAny(ids, firstGroup)) {
                y = summaryDivider(context, layout, y);
                y = renderStatGroup(context, x, valueX, y, ids, firstGroup, stats);
            }
            if (statsView == StatsView.DETAILED && hasAny(ids, DETAILED_DAMAGE_STATS)) {
                y = summaryDivider(context, layout, y);
                y = renderStatGroup(context, x, valueX, y, ids, DETAILED_DAMAGE_STATS, stats);
            }
            if (statsView == StatsView.DETAILED && hasAny(ids, DETAILED_ELEMENTAL_STATS)) {
                y = summaryDivider(context, layout, y);
                y = renderStatGroup(context, x, valueX, y, ids, DETAILED_ELEMENTAL_STATS, stats);
            }
            if (statsView == StatsView.DETAILED && hasAny(ids, DETAILED_UTILITY_STATS)) {
                y = summaryDivider(context, layout, y);
                y = renderStatGroup(context, x, valueX, y, ids, DETAILED_UTILITY_STATS, stats);
            }
        } finally {
            ui.disableScissor();
        }

        int contentBottom = y + visibleScroll;
        summaryMaxScroll = Math.max(0, contentBottom - viewportBottom + 4);
        summaryScroll.clamp(0.0F, summaryMaxScroll);
        summaryScrollbar.configure(layout.middleX + layout.middleWidth - 7,
                viewportTop + 2, viewportBottom - viewportTop - 4, summaryMaxScroll);
        summaryScrollbar.draw(context, mouseX, mouseY, delta, ui);
    }

    private int renderStatGroup(
            GuiGraphicsExtractor context, int x, int valueX, int y, Map<String, Integer> ids,
            StatDisplay[] displays, BuildCalculator.Result stats
    ) {
        for (StatDisplay display : displays) {
            int value = ids.getOrDefault(display.key(), 0);
            if (value == 0) {
                continue;
            }
            y = summaryLine(context, x, valueX, y, display.label(), value + display.suffix(),
                    display.color(), display.reversed() ? numericColor(-value) : numericColor(value));
            if ("manaSteal".equals(display.key())) {
                double hitsPerThreeSeconds = BuildCalculator.attacksPerSecond(stats.effectiveAttackTier()) * 3.0D;
                y = summarySubLine(context, x, valueX, y, "\u279c Mana per hit:",
                        format(value / hitsPerThreeSeconds));
            } else if ("lifeSteal".equals(display.key())) {
                double hitsPerThreeSeconds = BuildCalculator.attacksPerSecond(stats.effectiveAttackTier()) * 3.0D;
                y = summarySubLine(context, x, valueX, y, "\u279c Effective LS:",
                        format(value * stats.effectiveHp() / Math.max(1, stats.health())) + "/3s");
                y = summarySubLine(context, x, valueX, y, "\u279c Life per hit:",
                        format(value / hitsPerThreeSeconds));
            } else if ("rawMaxMana".equals(display.key())) {
                y = summarySubLine(context, x, valueX, y, "\u279c Total Mana:",
                        Integer.toString(100 + value));
            } else if ("manaRegen".equals(display.key())) {
                y = summarySubLine(context, x, valueX, y, "\u279c Total with base:",
                        (value + 25) + "/5s");
            } else if ("mainAttackRange".equals(display.key())) {
                WynnItem weapon = equipped.get(BuildSlot.WEAPON);
                CharacterClass abilityClass = CharacterClass.fromWeaponSubtype(
                        weapon == null ? "" : weapon.subType());
                AbilityTreeDefinition tree = AbilityTreeDatabase.getInstance().get(abilityClass);
                double baseRange = DamageCalculator.mainAttackRange(
                        weapon == null ? "" : weapon.subType(),
                        tree,
                        abilityTreeState.selected(abilityClass));
                double totalRange = Math.round(baseRange * (1 + value / 100.0) * 10) / 10.0;
                y = summarySubLine(context, x, valueX, y, "\u279c Total Range:",
                        format(totalRange) + " Blocks");
            }
        }
        return y;
    }

    private int summaryLine(GuiGraphicsExtractor context, int x, int valueX, int y, String label, String value, int color) {
        return summaryLine(context, x, valueX, y, label, value, color, numericColor(value));
    }

    private int summaryLine(
            GuiGraphicsExtractor context, int x, int valueX, int y,
            String label, String value, int labelColor, int valueColor
    ) {
        drawStatsText(label, x, y, labelColor, false);
        drawStatsText(value, valueX, y, valueColor, true);
        return y + STATS_LINE_HEIGHT;
    }

    private int summarySubLine(GuiGraphicsExtractor context, int x, int valueX, int y, String label, String value) {
        int totalWidth = Math.round(this.font.width(label + " " + value) * STATS_TEXT_SCALE);
        int labelX = Math.max(x, valueX - totalWidth);
        drawStatsText(label, labelX, y, 0xFFFFFFFF, false);
        drawStatsText(value, valueX, y, numericColor(value), true);
        return y + STATS_LINE_HEIGHT;
    }

    private void drawStatsText(String text, int x, int y, int color, boolean rightAligned) {
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(STATS_TEXT_SCALE, STATS_TEXT_SCALE);
        int textX = rightAligned ? -this.font.width(text) : 0;
        ui.drawTextWithShadow(this.font, text, textX, 0, color);
        ui.popMatrix();
    }

    private int summaryDivider(GuiGraphicsExtractor context, Layout layout, int y) {
        ui.fill(layout.middleX + 4, y + 3,
                layout.middleX + layout.middleWidth - 4, y + 4, 0xFF555555);
        return y + 12;
    }

    private static int numericColor(String value) {
        return value.stripLeading().startsWith("-") ? NEGATIVE : POSITIVE;
    }

    private static int numericColor(int value) {
        return value < 0 ? NEGATIVE : POSITIVE;
    }

    private static boolean hasAny(Map<String, Integer> ids, StatDisplay[] displays) {
        for (StatDisplay display : displays) {
            if (ids.getOrDefault(display.key(), 0) != 0) {
                return true;
            }
        }
        return false;
    }

    private static StatDisplay stat(String key, String label, String suffix) {
        return new StatDisplay(key, label, suffix, 0xFFFFFFFF, false);
    }

    private static StatDisplay stat(String key, String label, String suffix, int color) {
        return new StatDisplay(key, label, suffix, color, false);
    }

    private static StatDisplay reversedStat(String key, String label, String suffix) {
        return new StatDisplay(key, label, suffix, 0xFFFFFFFF, true);
    }

    private static StatDisplay[] elementalStats() {
        List<StatDisplay> stats = new ArrayList<>();
        String[] keys = {"Earth", "Thunder", "Water", "Fire", "Air"};
        String[] names = {"Earth", "Thunder", "Water", "Fire", "Air"};
        String[] icons = {"\u2618 ", "\u2726 ", "\u2749 ", "\u2739 ", "\u2733 "};
        int[] colors = {EARTH, THUNDER, WATER, FIRE, AIR};
        String[][] groups = {
                {"raw%sSpellDamage", "%s Spell Damage Raw:", ""},
                {"%sSpellDamage", "%s Spell Damage %%:", "%"},
                {"raw%sMainAttackDamage", "%s Melee Damage Raw:", ""},
                {"%sMainAttackDamage", "%s Melee Damage %%:", "%"},
                {"raw%sDamage", "%s Damage Raw:", ""},
                {"%sDamage", "%s Damage %%:", "%"},
                {"%sDefence", "%s Defense %%:", "%"}
        };
        for (String[] group : groups) {
            for (int i = 0; i < keys.length; i++) {
                String keyElement = group[0].startsWith("raw")
                        ? keys[i]
                        : keys[i].toLowerCase(Locale.ROOT);
                stats.add(stat(
                        String.format(group[0], keyElement),
                        icons[i] + String.format(group[1], names[i]).replace("%%", "%"),
                        group[2],
                        colors[i]));
            }
        }
        stats.add(stat("criticalDamageBonus", "Crit Damage Bonus %:", "%"));
        return stats.toArray(StatDisplay[]::new);
    }

    private void renderDamage(GuiGraphicsExtractor context, Layout layout, BuildCalculator.Result stats,
            int mouseX, int mouseY, float delta) {
        WynnItem weapon = equipped.get(BuildSlot.WEAPON);
        CharacterClass abilityClass = CharacterClass.fromWeaponSubtype(
                weapon == null ? "" : weapon.subType());
        AbilityTreeDefinition tree = AbilityTreeDatabase.getInstance().get(abilityClass);
        Set<String> selectedAbilities = abilityTreeState.selected(abilityClass);
        int cacheKey = System.identityHashCode(weapon);
        cacheKey = 31 * cacheKey + System.identityHashCode(tree);
        cacheKey = 31 * cacheKey + System.identityHashCode(stats);
        cacheKey = 31 * cacheKey + selectedAbilities.hashCode();
        cacheKey = 31 * cacheKey + selectedAbilityBoosts.hashCode();
        cacheKey = 31 * cacheKey + selectedPowderSpecials.hashCode();
        if (cacheKey != damageCacheKey) {
            if (weapon == null) {
                damageCache = List.of();
            } else {
                List<DamageCalculator.SpellResult> calculated = new ArrayList<>(DamageCalculator.calculate(
                        stats, weapon.subType(), tree, selectedAbilities,
                        new ArrayList<>(selectedAspects.values()),
                        BuildBoosts.damageModifiers(selectedAbilityBoosts, selectedPowderSpecials)));
                calculated.addAll(powderSpecialDamage(stats));
                damageCache = List.copyOf(calculated);
            }
            damageCacheKey = cacheKey;
        }
        List<DamageCalculator.SpellResult> spells = damageCache;
        int cardX = layout.rightX + 8;
        int cardWidth = layout.rightWidth - 16;
        int viewportTop = layout.equipmentTop + 4;
        int viewportBottom = this.height - MARGIN - 28;
        int visibleScroll = Math.round(damageScroll.update(delta));
        int y = layout.equipmentTop + PANEL_CONTROL_INSET - visibleScroll;
        damageCards.clear();
        ui.enableScissor(
                layout.rightX + 3, viewportTop,
                layout.rightX + layout.rightWidth - 3, viewportBottom);
        try {
            if (weapon == null) {
                drawDamageText("Select a weapon",
                        layout.rightX + layout.rightWidth / 2, layout.equipmentTop + 42, 0xFFAAAAAA);
                damageMaxScroll = 0;
                damageScrollbar.configure(layout.rightX + layout.rightWidth - 7,
                        viewportTop + 2, viewportBottom - viewportTop - 4, 0);
                return;
            }
            double criticalChance = BuildCalculator.skillPercentage(stats.skills()[1]);
            for (DamageCalculator.SpellResult spell : spells) {
                boolean expanded = expandedSpell == spell.index();
                int cardHeight = damageCardHeight(spell, expanded);
                UiTheme.drawRoundedBox(context, ui, cardX, y, cardWidth, cardHeight, UiTheme.SURFACE, UiTheme.BORDER);
                damageCards.add(new DamageCardBounds(
                        spell.index(), cardX, Math.max(viewportTop, y),
                        cardX + cardWidth, Math.min(viewportBottom, y + cardHeight)));
                int lineY = y + 9;
                drawSpellTitle(context, spell, cardX + cardWidth / 2, lineY);
                DamageCalculator.PartResult summary = spell.summaryPart();
                lineY += 18;
                if (summary != null && spell.index() == 0) {
                    double perAttack = summary.average(criticalChance);
                    drawDamageValue(context, cardX, cardWidth, lineY,
                            "Average DPS: ", perAttack * BuildCalculator.attacksPerSecond(stats.effectiveAttackTier()));
                    lineY += DAMAGE_LINE_HEIGHT;
                    drawDamageText(
                            "Attack Speed: " + attackSpeedName(stats.effectiveAttackTier()),
                            cardX + cardWidth / 2, lineY, 0xFFFFFFFF);
                    lineY += DAMAGE_LINE_HEIGHT;
                    drawDamageValue(context, cardX, cardWidth, lineY, "Per Attack: ", perAttack);
                } else if (summary != null) {
                    drawDamageValue(context, cardX, cardWidth, lineY,
                            summary.name() + ": ",
                            summary.average(criticalChance));
                }
                drawExpandArrow(
                        context, cardX + cardWidth / 2, y + cardHeight - 9, expanded);
                if (expanded) {
                    lineY = y + 70;
                    for (DamageCalculator.PartResult part : spell.parts()) {
                        if (!part.display()) {
                            continue;
                        }
                        lineY = renderDamagePart(
                                context, cardX, cardWidth, lineY, part, criticalChance);
                    }
                }
                y += cardHeight + 8;
            }
        } finally {
            ui.disableScissor();
        }
        int contentBottom = y + visibleScroll;
        damageMaxScroll = Math.max(0, contentBottom - viewportBottom + 4);
        damageScroll.clamp(0.0F, damageMaxScroll);
        damageScrollbar.configure(layout.rightX + layout.rightWidth - 7,
                viewportTop + 2, viewportBottom - viewportTop - 4, damageMaxScroll);
        damageScrollbar.draw(context, mouseX, mouseY, delta, ui);
    }

    private List<DamageCalculator.SpellResult> powderSpecialDamage(BuildCalculator.Result stats) {
        List<DamageCalculator.SpellResult> result = new ArrayList<>();
        String[] names = {"Quake", "Chain Lightning", "Courage"};
        int[] elements = {1, 2, 4};
        int[] firstDamage = {240, 200, 110};
        int[] damageStep = {40, 25, 15};
        double globalMultiplier = BuildBoosts.globalDamageMultiplier(
                selectedAbilityBoosts, selectedPowderSpecials);
        for (int index = 0; index < names.length; index++) {
            int level = selectedPowderSpecials.getOrDefault(names[index], 0);
            if (level == 0) continue;
            double[] conversions = new double[6];
            conversions[elements[index]] = firstDamage[index] + damageStep[index] * (level - 1);
            BuildCalculator.DamageResult damage = BuildCalculator.calculateDamage(stats,
                    new BuildCalculator.SpellPart(names[index], conversions, 1, true, true, false));
            double multiplier = globalMultiplier;
            if ("Courage".equals(names[index])) {
                multiplier /= 1 + (10 + 2.5 * (level - 1)) / 100.0;
            }
            BuildCalculator.DamageRange normal = damage.normal().scale(multiplier);
            BuildCalculator.DamageRange critical = damage.critical().scale(multiplier);
            double[][] normalElements = new double[6][2];
            double[][] criticalElements = new double[6][2];
            normalElements[elements[index]] = new double[]{normal.min(), normal.max()};
            criticalElements[elements[index]] = new double[]{critical.min(), critical.max()};
            String name = names[index] + " Lv." + level;
            DamageCalculator.PartResult part = new DamageCalculator.PartResult(
                    name, false, true, conversions, normalElements, criticalElements,
                    new double[]{normal.min(), normal.max()},
                    new double[]{critical.min(), critical.max()}, 0);
            result.add(new DamageCalculator.SpellResult(-2 - index, name, 0, name, List.of(part)));
        }
        return List.copyOf(result);
    }

    private int damageCardHeight(DamageCalculator.SpellResult spell, boolean expanded) {
        if (!expanded) {
            if (spell.summaryPart() == null) return 46;
            return spell.index() == 0 ? 80 : 64;
        }

        int height = 76;
        for (DamageCalculator.PartResult part : spell.parts()) {
            if (!part.display()) {
                continue;
            }
            if (part.healing()) {
                height += 40;
                continue;
            }
            int normalElements = 0;
            int criticalElements = 0;
            for (int i = 0; i < 6; i++) {
                if (part.normal()[i][1] != 0) normalElements++;
                if (part.critical()[i][1] != 0) criticalElements++;
            }
            height += 82 + (normalElements + criticalElements) * 13;
        }
        return height;
    }

    private void drawSpellTitle(
            GuiGraphicsExtractor context,
            DamageCalculator.SpellResult spell,
            int centerX,
            int y
    ) {
        Component name = Component.literal(spell.name()).withStyle(ChatFormatting.BOLD);
        ui.pushMatrix();
        ui.translate(centerX, y);
        ui.scale(DAMAGE_TEXT_SCALE, DAMAGE_TEXT_SCALE);
        if (spell.index() == 0 || spell.cost() <= 0) {
            ui.drawCenteredTextWithShadow(font, name, 0, 0, 0xFFFFFFFF);
            ui.popMatrix();
            return;
        }
        String cost = " (" + format(spell.cost());
        String close = ")";
        int iconWidth = 7;
        int totalWidth = font.width(name)
                + font.width(cost) + iconWidth + font.width(close);
        int x = -totalWidth / 2;
        ui.drawTextWithShadow(font, name, x, 0, 0xFFFFFFFF);
        x += font.width(name);
        ui.drawTextWithShadow(font, cost, x, 0, 0xFF55FFFF);
        x += font.width(cost) + 1;
        drawManaDrop(context, x, 1);
        x += iconWidth - 1;
        ui.drawTextWithShadow(font, close, x, 0, 0xFF55FFFF);
        ui.popMatrix();
    }

    private void drawManaDrop(GuiGraphicsExtractor context, int x, int y) {
        ui.fill(x + 2, y, x + 4, y + 1, 0xFFBFFFFF);
        ui.fill(x + 1, y + 1, x + 5, y + 3, 0xFF55FFFF);
        ui.fill(x, y + 3, x + 6, y + 6, 0xFF20BFFF);
        ui.fill(x + 1, y + 6, x + 5, y + 7, 0xFF0088CC);
        ui.fill(x + 1, y + 3, x + 2, y + 5, 0xFFFFFFFF);
    }

    private void drawExpandArrow(
            GuiGraphicsExtractor context,
            int centerX,
            int y,
            boolean expanded
    ) {
        int color = 0xFF55FFFF;
        if (expanded) {
            ui.fill(centerX - 1, y, centerX + 2, y + 1, color);
            ui.fill(centerX - 3, y + 1, centerX + 4, y + 2, color);
            ui.fill(centerX - 5, y + 2, centerX + 6, y + 4, color);
        } else {
            ui.fill(centerX - 5, y, centerX + 6, y + 2, color);
            ui.fill(centerX - 3, y + 2, centerX + 4, y + 3, color);
            ui.fill(centerX - 1, y + 3, centerX + 2, y + 5, color);
        }
    }

    private int renderDamagePart(
            GuiGraphicsExtractor context,
            int cardX,
            int cardWidth,
            int y,
            DamageCalculator.PartResult part,
            double criticalChance
    ) {
        drawDamageText(
                Component.literal(part.name()).withStyle(ChatFormatting.BOLD),
                cardX + cardWidth / 2, y, 0xFFFFFFFF);
        y += 15;
        if (part.healing()) {
            drawDamageValue(context, cardX, cardWidth, y, "Healing: ", part.healingAmount());
            return y + 24;
        }
        var multipliers = Component.literal("");
        ChatFormatting[] colors = {
                ChatFormatting.GRAY, ChatFormatting.GREEN, ChatFormatting.YELLOW,
                ChatFormatting.AQUA, ChatFormatting.RED, ChatFormatting.WHITE
        };
        String[] icons = {"\u2748", "\u2618", "\u2726", "\u2749", "\u2739", "\u2733"};
        for (int i = 0; i < 6; i++) {
            if (part.multipliers()[i] != 0) {
                multipliers.append(Component.literal(
                        (multipliers.getString().isEmpty() ? "" : " + ")
                                + format(part.multipliers()[i]) + "% " + icons[i])
                        .withStyle(colors[i]));
            }
        }
        drawDamageText(multipliers, cardX + cardWidth / 2, y, 0xFFFFFFFF);
        y += DAMAGE_LINE_HEIGHT;
        drawDamageValue(context, cardX, cardWidth, y, "Average: ", part.average(criticalChance));
        y += DAMAGE_LINE_HEIGHT;
        drawDamageValue(context, cardX, cardWidth, y, "Non-Crit Average: ", part.normalAverage());
        y += DAMAGE_LINE_HEIGHT;
        y = renderElementRanges(context, cardX, cardWidth, y, part.normal());
        drawDamageValue(context, cardX, cardWidth, y, "Crit Average: ", part.criticalAverage());
        y += DAMAGE_LINE_HEIGHT;
        y = renderElementRanges(context, cardX, cardWidth, y, part.critical());
        return y + 11;
    }

    private int renderElementRanges(
            GuiGraphicsExtractor context,
            int cardX,
            int cardWidth,
            int y,
            double[][] ranges
    ) {
        String[] icons = {"\u2748", "\u2618", "\u2726", "\u2749", "\u2739", "\u2733"};
        int[] colors = {0xFFDDDDDD, EARTH, THUNDER, WATER, FIRE, AIR};
        for (int i = 0; i < ranges.length; i++) {
            if (ranges[i][1] == 0) {
                continue;
            }
            drawDamageText(
                    icons[i] + " " + format(ranges[i][0]) + " - " + format(ranges[i][1]),
                    cardX + cardWidth / 2, y, colors[i]);
            y += 13;
        }
        return y;
    }

    private void drawDamageValue(
            GuiGraphicsExtractor context,
            int cardX,
            int cardWidth,
            int y,
            String label,
            double value
    ) {
        Component text = Component.literal(label).withStyle(ChatFormatting.WHITE)
                .append(Component.literal(format(value)).withStyle(ChatFormatting.GOLD));
        drawDamageText(text, cardX + cardWidth / 2, y, 0xFFFFFFFF);
    }

    private void drawDamageText(String text, int centerX, int y, int color) {
        drawDamageText(Component.literal(text), centerX, y, color);
    }

    private void drawDamageText(Component text, int centerX, int y, int color) {
        ui.pushMatrix();
        ui.translate(centerX, y);
        ui.scale(DAMAGE_TEXT_SCALE, DAMAGE_TEXT_SCALE);
        ui.drawCenteredTextWithShadow(this.font, text, 0, 0, color);
        ui.popMatrix();
    }

    private static String attackSpeedName(int tier) {
        return switch (tier) {
            case 0 -> "Super Slow";
            case 1 -> "Very Slow";
            case 2 -> "Slow";
            case 3 -> "Normal";
            case 4 -> "Fast";
            case 5 -> "Very Fast";
            default -> "Super Fast";
        };
    }

    private void renderPicker(GuiGraphicsExtractor context) {
        int pickerWidth = pickerWidth();
        int pickerHeight = pickerHeight();
        int left = (this.width - pickerWidth) / 2;
        int top = (this.height - pickerHeight) / 2;
        ui.fill(0, 0, this.width, this.height, 0x99000000);
        UiTheme.drawPanel(context, ui, left, top, pickerWidth, pickerHeight);
    }

    private int pickerWidth() {
        return Math.min(PICKER_MAX_WIDTH, this.width - PICKER_HORIZONTAL_MARGIN);
    }

    private int pickerHeight() {
        return Math.min(PICKER_MAX_HEIGHT, this.height - PICKER_VERTICAL_MARGIN);
    }

    private void renderPickerRow(GuiGraphicsExtractor context, julianh06.wynnextras.utils.UI.UIUtils ui,
            net.minecraft.client.gui.Font textRenderer, WynnItem item,
            int x, int y, int width, int height, boolean hovered) {
        UiTheme.drawRoundedBox(context, ui, x, y, width, height - 2,
                hovered ? UiTheme.hoverBackground() : UiTheme.SURFACE,
                hovered ? UiTheme.TEXT : UiTheme.BORDER);
        drawEquipmentIcon(context, pickerOffhandIndex >= 0 ? BuildSlot.WEAPON : pickerSlot,
                item, x + 4, y + 3, 30);
        Component name = Component.literal(fitText(item.displayName(),
                Math.round((width - 160) / PICKER_TEXT_SCALE))).withStyle(tierColor(item.tier()));
        ui.pushMatrix();
        ui.translate(x + 40, y + height / 2.0F);
        ui.scale(PICKER_TEXT_SCALE, PICKER_TEXT_SCALE);
        ui.drawTextWithShadow(textRenderer, name, 0, -4, 0xFFFFFFFF);
        ui.popMatrix();
        String levelText = "Lv. " + item.stat("lvl");
        ui.pushMatrix();
        ui.translate(x + width - 8, y + height / 2.0F);
        ui.scale(PICKER_TEXT_SCALE, PICKER_TEXT_SCALE);
        ui.drawTextWithShadow(textRenderer, levelText, -textRenderer.width(levelText), -4, UiTheme.MUTED);
        ui.popMatrix();
    }

    private List<Component> itemTooltip(WynnItem item) {
        int tooltipWidth = tooltipWidth(item);
        List<Component> tooltip = new ArrayList<>();
        tooltip.add(Component.empty());
        tooltip.add(tooltipNameLine(item));
        tooltip.add(tooltipTypeLine(item));
        Component tags = tooltipTagsLine(item);
        if (!tags.getString().isBlank()) tooltip.add(tags);
        tooltip.add(Component.empty());

        int dividerColor = tooltipDividerColor(item.tier());
        if ("weapon".equals(item.type())) {
            String dps = String.format(Locale.US, "%,d", Math.round(BuildCalculator.weaponBaseDps(item, "")));
            tooltip.add(tooltipText(dps, "offset/wynncraft_quad/12", dividerColor)
                    .append(tooltipText(" DPS", "language/wynncraft", 0xFFFFFFFF)));
        } else {
            tooltip.add(tooltipText(signed(item.stat("hp")), "offset/wynncraft_quad/12", dividerColor)
                    .append(tooltipText(" Health", "language/wynncraft", 0xFFFFFFFF)));
        }

        if (!item.attackSpeed().isBlank()) {
            String speed = readableTooltipValue(item.attackSpeed());
            tooltip.add(tooltipText("\uE007", "tooltip/attribute/sprite", 0xFFFFFFFF)
                    .append(tooltipText(" " + speed + " ", "language/wynncraft", 0xFFAAAAAA))
                    .append(tooltipText("(" + attackSpeed(item.attackSpeed()) + " hits/s)",
                            "language/wynncraft", 0xFF555555)));
        }

        String[] damagePrefixes = {"n", "e", "t", "w", "f", "a"};
        String[] damageSprites = {"\uE005", "\uE000", "\uE001", "\uE002", "\uE003", "\uE004"};
        MutableComponent damages = Component.empty();
        for (int i = 0; i < damagePrefixes.length; i++) {
            int minimum = item.stat(damagePrefixes[i] + "DamMin");
            int maximum = item.stat(damagePrefixes[i] + "DamMax");
            if (minimum == 0 && maximum == 0) continue;
            damages.append(tooltipSprite(damageSprites[i]));
            damages.append(tooltipText(" " + minimum + "-" + maximum + " ",
                    "language/wynncraft", 0xFFAAAAAA));
        }
        if (!damages.getString().isBlank()) tooltip.add(damages);

        String[] defensePrefixes = {"e", "t", "w", "f", "a"};
        String[] defenseSprites = {"\uE000", "\uE001", "\uE002", "\uE003", "\uE004"};
        MutableComponent defenses = Component.empty();
        for (int i = 0; i < defensePrefixes.length; i++) {
            int value = item.stat(defensePrefixes[i] + "Def");
            if (value == 0) continue;
            defenses.append(tooltipSprite(defenseSprites[i]));
            defenses.append(tooltipText(" " + signed(value) + " ", "language/wynncraft", 0xFFAAAAAA));
        }
        if (!defenses.getString().isBlank()) tooltip.add(defenses);

        tooltip.add(tooltipDivider(item.tier()));

        String[] skillKeys = {"strReq", "dexReq", "intReq", "defReq", "agiReq"};
        boolean hasSkillRequirements = Arrays.stream(skillKeys).anyMatch(key -> item.stat(key) != 0);
        if (hasSkillRequirements) {
            tooltip.add(Component.empty());
            tooltip.add(centerTooltipLine(skillRequirementIcons(item, skillKeys), tooltipWidth));
            tooltip.add(Component.empty());
            tooltip.add(centerTooltipLine(skillRequirementValues(item, skillKeys), tooltipWidth));
            tooltip.add(Component.empty());
        }

        if ("weapon".equals(item.type())) {
            CharacterClass requiredClass = CharacterClass.fromWeaponSubtype(item.subType());
            tooltip.add(alignedTooltipLine(
                    requirementLabel(" Class Type", requiredClass == selectedClass),
                    tooltipText(requiredClass.displayName(), "language/wynncraft", 0xFFAAAAAA), tooltipWidth));
        }
        int requiredLevel = item.stat(item.isCrafted() ? "lvlLow" : "lvl");
        if (requiredLevel != 0) {
            tooltip.add(alignedTooltipLine(requirementLabel(" Combat Level", level >= requiredLevel),
                    tooltipText(Integer.toString(requiredLevel), "language/wynncraft", 0xFFAAAAAA), tooltipWidth));
        }

        tooltip.add(tooltipDivider(item.tier()));

        for (ItemInspection.Row row : ItemInspection.rows(item, "", true)) {
            if (row.kind() != ItemInspection.Kind.SKILL
                    && row.kind() != ItemInspection.Kind.IDENTIFICATION) continue;
            String value = row.value();
            if (row.beneficial() && !value.startsWith("+") && !value.startsWith("-")) value = "+" + value;
            String label = row.label().replaceFirst(" %$", "");
            tooltip.add(alignedTooltipLine(
                    tooltipText(label + " ", "language/wynncraft", 0xFFFFFFFF),
                    identificationValue(value, row.beneficial()),
                    tooltipWidth));
        }

        for (Map.Entry<String, String> majorId : item.majorIds().entrySet()) {
            tooltip.add(Component.empty());
            appendWrappedTooltip(tooltip, "◆ " + majorId.getKey() + ": " + majorId.getValue(),
                    tooltipDividerColor(item.tier()));
        }
        return tooltip;
    }

    private void renderItemTooltip(
            GuiGraphicsExtractor context, WynnItem item, int mouseX, int mouseY, boolean equipped
    ) {
        BuildCalculator.Result stats = equipped ? currentStatsForItem(item) : calculateStats();
        boolean active = !equipped || stats.activeItems().contains(item);
        int[] requirementSkills = Arrays.copyOf(stats.skills(), stats.skills().length);
        if (active) {
            String[] requirementKeys = {"strReq", "dexReq", "intReq", "defReq", "agiReq"};
            for (int i = 0; i < requirementSkills.length; i++) {
                requirementSkills[i] = Math.max(requirementSkills[i], item.stat(requirementKeys[i]));
            }
        }
        WynnItemTooltip.render(this, context, font, item, mouseX, mouseY,
                selectedClass, level, requirementSkills,
                equipped && !active);
    }

    private int tooltipWidth(WynnItem item) {
        int width = Math.max(140, font.width(item.displayName()) + 30);
        for (ItemInspection.Row row : ItemInspection.rows(item, "", true)) {
            if (row.kind() == ItemInspection.Kind.SKILL || row.kind() == ItemInspection.Kind.IDENTIFICATION) {
                width = Math.max(width, font.width(row.label() + "  " + row.value()));
            }
        }
        return width;
    }

    private Component tooltipNameLine(WynnItem item) {
        MutableComponent line = tooltipTextWithWhiteShadow("\uDAFF\uDFF0", "language/wynncraft", 0xFFFFFFFF);
        line.append(tooltipText(emblemFrame(item.emblem()), "tooltip/emblem/frame", 0xFFFFFFFF));
        line.append(tooltipText("\uDAFF\uDFCF", "language/wynncraft", 0xFFFFFFFF));
        line.append(tooltipText(typeSprite(item), "tooltip/emblem/sprite", 0xFF00EB1C));
        line.append(tooltipSpace(5));
        line.append(tooltipText(item.displayName(), "language/wynncraft", tierRgb(item.tier())));
        return line;
    }

    private Component tooltipTypeLine(WynnItem item) {
        MutableComponent line = tooltipTextWithWhiteShadow("", "language/wynncraft",
                tooltipDividerColor(item.tier())).append(tooltipSpace(38));
        line.append(tooltipBanner(readableTooltipValue(item.tier()), tierRgb(item.tier()), 0xFF000000));
        line.append(tooltipSpace(1));
        line.append(tooltipBanner(itemTypeName(item), tooltipDividerColor(item.tier()), 0xFF000000));
        return line;
    }

    private Component tooltipTagsLine(WynnItem item) {
        String[] prefixes = {"e", "t", "w", "f", "a"};
        String[] base = {"\uE006", "\uE007", "\uE008", "\uE009", "\uE00A"};
        String[] overlay = {"\uF006", "\uF007", "\uF008", "\uF009", "\uF00A"};
        MutableComponent line = tooltipSpace(38);
        boolean any = false;
        for (int i = 0; i < prefixes.length; i++) {
            if (item.stat(prefixes[i] + "DamMin") == 0 && item.stat(prefixes[i] + "DamMax") == 0
                    && item.stat(prefixes[i] + "Def") == 0) continue;
            if (any) line.append(tooltipSpace(-1));
            line.append(tooltipTextWithWhiteShadow(base[i], "tooltip/banner", tooltipDividerColor(item.tier())));
            line.append(tooltipText("\uDAFF\uDFF6" + overlay[i], "tooltip/banner", 0xFFFFFFFF));
            any = true;
        }
        return any ? line : Component.empty();
    }

    private Component skillRequirementIcons(WynnItem item, String[] keys) {
        MutableComponent line = Component.empty();
        for (int i = 0; i < keys.length; i++) {
            int requirement = item.stat(keys[i]);
            String frame = requirement == 0 ? "\uE007" : String.valueOf((char) ('\uE000' + tierIndex(item.tier())));
            String sprite = String.valueOf((char) ((requirement == 0 ? '\uE010' : '\uE000') + i));
            line.append(tooltipTextWithWhiteShadow(frame, "tooltip/requirement/frame", 0xFFFFFFFF));
            line.append(tooltipTextWithWhiteShadow(
                    "\uDAFF\uDFE7" + sprite, "tooltip/requirement/sprite", 0xFFFFFFFF));
            line.append(tooltipSpace(2));
        }
        return line;
    }

    private Component skillRequirementValues(WynnItem item, String[] keys) {
        MutableComponent line = Component.empty();
        for (int i = 0; i < keys.length; i++) {
            int requirement = item.stat(keys[i]);
            boolean fulfilled = requirement == 0 || skillPointPlan.finalSkills()[i] >= requirement;
            String icon = requirement == 0 ? "\uE005" : fulfilled ? "\uE006" : "\uE007";
            line.append(tooltipTextWithWhiteShadow(
                    icon + "\uDAFF\uDFFF", "tooltip/requirement/sprite", 0xFFFFFFFF));
            line.append(tooltipSpace(3));
            line.append(tooltipText(Integer.toString(requirement), "language/wynncraft",
                    requirement == 0 ? 0xFF555555 : fulfilled ? 0xFFACFAC6 : 0xFFFAACAC));
            line.append(tooltipSpace(10));
        }
        return line;
    }

    private Component requirementLabel(String label, boolean fulfilled) {
        return tooltipTextWithWhiteShadow((fulfilled ? "\uE006" : "\uE007") + "\uDAFF\uDFFF",
                "tooltip/requirement/sprite", 0xFFFFFFFF)
                .append(tooltipText(label, "language/wynncraft", 0xFFFFFFFF));
    }

    private Component tooltipDivider(String tier) {
        return tooltipTextWithWhiteShadow("\uE000", "tooltip/divider", tooltipDividerColor(tier));
    }

    private Component tooltipSprite(String sprite) {
        return tooltipTextWithWhiteShadow(sprite, "tooltip/attribute/sprite", 0xFFFFFFFF);
    }

    private Component identificationValue(String value, boolean beneficial) {
        int color = beneficial ? 0xFFACFAC6 : 0xFFFAACAC;
        int darkColor = beneficial ? 0xFF6D9E7E : 0xFFA87474;
        int separator = value.indexOf(" to ");
        if (separator < 0) return tooltipText(value, "language/wynncraft", color);
        return tooltipText(value.substring(0, separator), "language/wynncraft", color)
                .append(tooltipText(" to ", "language/wynncraft", darkColor))
                .append(tooltipText(value.substring(separator + 4), "language/wynncraft", color));
    }

    private MutableComponent alignedTooltipLine(Component left, Component right, int width) {
        MutableComponent line = Component.empty().append(left);
        line.append(tooltipSpace(width - font.width(left) - font.width(right)));
        return line.append(right);
    }

    private MutableComponent centerTooltipLine(Component value, int width) {
        return tooltipSpace(Math.max(0, (width - font.width(value)) / 2)).append(value);
    }

    private static MutableComponent tooltipText(String value, String font, int color) {
        return Component.literal(value).withStyle(Style.EMPTY
                .withFont(new FontDescription.Resource(Identifier.withDefaultNamespace(font)))
                .withColor(color));
    }

    private static MutableComponent tooltipTextWithWhiteShadow(String value, String font, int color) {
        return Component.literal(value).withStyle(Style.EMPTY
                .withFont(new FontDescription.Resource(Identifier.withDefaultNamespace(font)))
                .withColor(color)
                .withShadowColor(0xFFFFFF));
    }

    private static MutableComponent tooltipSpace(int pixels) {
        if (pixels == 0) return Component.empty();
        int codePoint = 0xD0000 + pixels;
        return tooltipText(new String(Character.toChars(codePoint)), "space", 0xFFFFFFFF);
    }

    private MutableComponent tooltipBanner(String value, int backgroundColor, int foregroundColor) {
        String lower = value.toLowerCase(Locale.ROOT);
        StringBuilder background = new StringBuilder("\uE060\uDAFF\uDFFF");
        StringBuilder foreground = new StringBuilder();
        for (char character : lower.toCharArray()) {
            if (character == ' ') {
                background.append('\uE061');
                foreground.append(' ');
            } else {
                background.append(bannerGlyph(character, true));
                foreground.append(bannerGlyph(character, false));
            }
            background.append("\uDAFF\uDFFF");
        }
        background.append('\uE062');
        MutableComponent line = tooltipText(background.toString(), "banner/box", backgroundColor);
        line.append(tooltipSpace(2 - font.width(line)));
        line.append(tooltipText(foreground.toString(), "banner/box", foregroundColor));
        return line;
    }

    private static char bannerGlyph(char value, boolean background) {
        int base;
        if (value >= 'a' && value <= 'z') base = value - 'a';
        else if (value >= '0' && value <= '9') base = 0x20 + value - '0';
        else base = switch (value) {
            case '?' -> 0x1A;
            case '[' -> 0x1B;
            case ']' -> 0x1C;
            case '/' -> 0x1D;
            case '%' -> 0x1E;
            case '&' -> 0x1F;
            case '!' -> 0x2A;
            case '(' -> 0x2B;
            case ')' -> 0x2C;
            case '<' -> 0x2D;
            case '=' -> 0x2E;
            case '>' -> 0x2F;
            case '+' -> 0x70;
            case '-' -> 0x71;
            case '.' -> 0x72;
            default -> 0x1A;
        };
        if (background) base += base >= 0x70 ? 0x10 : 0x30;
        return (char) ('\uE000' + base);
    }

    private void appendWrappedTooltip(List<Component> tooltip, String value, int color) {
        StringBuilder line = new StringBuilder();
        for (String word : value.split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && font.width(candidate) > 150) {
                tooltip.add(tooltipText(line.toString(), "language/wynncraft", color));
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        if (!line.isEmpty()) tooltip.add(tooltipText(line.toString(), "language/wynncraft", color));
    }

    private static int tooltipDividerColor(String tier) {
        if (tier == null) return 0xFFE0E0E0;
        return switch (tier.toLowerCase(Locale.ROOT)) {
            case "unique" -> 0xFFFFF2B3;
            case "rare" -> 0xFFF2C2F2;
            case "legendary" -> 0xFFC2F2F2;
            case "fabled" -> 0xFFF2C2C2;
            case "mythic" -> 0xFFE0B3E6;
            default -> 0xFFE0E0E0;
        };
    }

    private static int tierIndex(String tier) {
        if (tier == null) return 0;
        return switch (tier.toLowerCase(Locale.ROOT)) {
            case "unique" -> 1;
            case "rare" -> 2;
            case "legendary" -> 3;
            case "fabled" -> 4;
            case "mythic" -> 5;
            case "crafted" -> 6;
            default -> 0;
        };
    }

    private static String emblemFrame(String emblem) {
        String[] parts = emblem == null ? new String[0] : emblem.toLowerCase(Locale.ROOT).split("_");
        int shape = parts.length == 0 ? 0 : switch (parts[0]) {
            case "square" -> 1;
            case "hexagon" -> 2;
            case "shield" -> 3;
            case "sticker" -> 4;
            case "circle" -> 5;
            default -> 0;
        };
        int variant = 1;
        if (parts.length > 1) {
            try {
                variant = Math.clamp(Integer.parseInt(parts[1]), 1, 6);
            } catch (NumberFormatException ignored) {}
        }
        return String.valueOf((char) ('\uE000' + (variant - 1) * 0x10 + shape));
    }

    private static String typeSprite(WynnItem item) {
        return switch (item.subType().toLowerCase(Locale.ROOT)) {
            case "helmet" -> "\uE000";
            case "chestplate" -> "\uE001";
            case "leggings" -> "\uE002";
            case "boots" -> "\uE003";
            case "bow" -> "\uE004";
            case "dagger" -> "\uE005";
            case "wand" -> "\uE006";
            case "relik" -> "\uE007";
            case "spear" -> "\uE008";
            case "ring" -> "\uE014";
            case "bracelet" -> "\uE015";
            case "necklace" -> "\uE016";
            default -> "\uE000";
        };
    }

    private static String itemTypeName(WynnItem item) {
        return item.subType().isBlank() ? item.type().toUpperCase(Locale.ROOT)
                : item.subType().toUpperCase(Locale.ROOT);
    }

    private static String attackSpeed(String speed) {
        return switch (speed.toLowerCase(Locale.ROOT).replace("_", "")) {
            case "superfast" -> "4.3";
            case "veryfast" -> "3.1";
            case "fast" -> "2.5";
            case "normal" -> "2.05";
            case "slow" -> "1.5";
            case "veryslow" -> "0.83";
            case "superslow" -> "0.51";
            default -> "?";
        };
    }

    private static String readableTooltipValue(String value) {
        String readable = value.replace('_', ' ').toLowerCase(Locale.ROOT);
        return readable.isEmpty() ? "" : Character.toUpperCase(readable.charAt(0)) + readable.substring(1);
    }

    private final class ClassSelectorWidget extends Widget {
        private static final int OPTION_GAP = 2;
        private static final int OPTION_HEIGHT = 26;
        private static final float TEXT_SCALE = 1.25F;
        private final int left;
        private final int top;
        private final int controlWidth;
        private final int controlHeight;
        private boolean open;

        private ClassSelectorWidget(int left, int top, int width, int height) {
            super(left * 2, top * 2, width * 2, height * 2);
            setUiScaleFactor(1.0);
            this.left = left;
            this.top = top;
            this.controlWidth = width;
            this.controlHeight = height;
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
            drawClassOption(context, selectedClass, left, top, mouseX, mouseY);
            ui.drawTextWithShadow(font, open ? "▲" : "▼",
                    left + controlWidth - 13, top + (controlHeight - font.lineHeight) / 2,
                    UiTheme.MUTED);
            if (!open) return;
            int optionsTop = top + controlHeight + OPTION_GAP;
            UiTheme.drawPanel(context, ui, left, optionsTop, controlWidth,
                    CharacterClass.playableValues().length * OPTION_HEIGHT + 4);
            for (int i = 0; i < CharacterClass.playableValues().length; i++) {
                drawClassOption(context, CharacterClass.playableValues()[i],
                        left + 2, optionsTop + 2 + i * OPTION_HEIGHT,
                        mouseX, mouseY);
            }
        }

        private void drawClassOption(GuiGraphicsExtractor context, CharacterClass abilityClass, int x, int y,
                int mouseX, int mouseY) {
            int optionWidth = controlWidth - (x == left ? 0 : 4);
            int optionHeight = x == left ? controlHeight : OPTION_HEIGHT - 2;
            boolean hovered = isEnabled() && mouseX >= x && mouseX < x + optionWidth
                    && mouseY >= y && mouseY < y + optionHeight;
            UiTheme.drawRoundedBox(context, ui, x, y, optionWidth, optionHeight,
                    hovered ? UiTheme.hoverBackground() : UiTheme.SURFACE,
                    abilityClass == selectedClass ? UiTheme.TEXT : UiTheme.BORDER);
            Identifier texture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/classes/"
                    + abilityClass.apiName() + ".png");
            ui.drawTexture(GuiPipeline.TEXTURED, texture, x + 4, y + 2,
                    0, 0, 18, 20, 283, 324, 283, 324);
            ui.pushMatrix();
            ui.translate(x + 27, y + optionHeight / 2.0F);
            ui.scale(TEXT_SCALE, TEXT_SCALE);
            ui.drawTextWithShadow(font, abilityClass.displayName(), 0, -4, abilityClass.color());
            ui.popMatrix();
        }

        private boolean consumesHover(int mouseX, int mouseY) {
            if (!open) return false;
            int optionsBottom = top + controlHeight + OPTION_GAP + 4
                    + CharacterClass.playableValues().length * OPTION_HEIGHT;
            return mouseX >= left && mouseX < left + controlWidth
                    && mouseY >= top && mouseY < optionsBottom;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isEnabled() || button != 0) return false;
            if (mouseX >= left && mouseX < left + controlWidth
                    && mouseY >= top && mouseY < top + controlHeight) {
                open = !open;
                MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                return true;
            }
            int optionsTop = top + controlHeight + OPTION_GAP;
            if (open && mouseX >= left && mouseX < left + controlWidth
                    && mouseY >= optionsTop && mouseY < optionsTop + 4
                            + CharacterClass.playableValues().length * OPTION_HEIGHT) {
                int index = (int) ((mouseY - optionsTop - 2) / OPTION_HEIGHT);
                if (index >= 0 && index < CharacterClass.playableValues().length) {
                    MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                    selectClass(CharacterClass.playableValues()[index]);
                }
                return true;
            }
            if (open) {
                open = false;
                return true;
            }
            return false;
        }
    }

    private void selectClass(CharacterClass abilityClass) {
        if (selectedClass != abilityClass) {
            clearClassSpecificUnresolvedSelections();
            selectedClass = abilityClass;
            selectedAspects.clear();
            offhands.clear();
            WynnItem weapon = equipped.get(BuildSlot.WEAPON);
            if (weapon != null && CharacterClass.fromWeaponSubtype(weapon.subType()) != abilityClass) {
                equipped.remove(BuildSlot.WEAPON);
                powderCodes.remove(BuildSlot.WEAPON);
                recalculateSkillPointPlan();
            }
            AbilityTreeDatabase.getInstance().loadAsync(abilityClass);
            commitBuildChange();
        }
        rebuildPlannerWidgets();
    }

    private final class PickerOverlay extends Widget {
        private PickerOverlay() {
            super(0, 0, BuilderScreen.this.width * 2, BuilderScreen.this.height * 2);
            setUiScaleFactor(1.0);
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
            renderPicker(context);
        }
    }

    private void renderItemDetails(GuiGraphicsExtractor context, float delta) {
        BuildSlot detailSlot = slotForItem(detailItem);
        detailMaxScroll = ItemInspectionCard.render(context, font, detailItem,
                powderCodeForItem(detailItem, detailSlot), width, height,
                tierRgb(detailItem.tier()), detailScroll, delta,
                (x, y, size) -> drawEquipmentIcon(context, detailSlot, detailItem, x, y, size));
    }

    private BuildSlot slotForItem(WynnItem item) {
        for (Map.Entry<BuildSlot, WynnItem> entry : equipped.entrySet()) {
            if (entry.getValue() == item) {
                return entry.getKey();
            }
        }
        return BuildSlot.WEAPON;
    }

    private String powderCodeForItem(WynnItem item, BuildSlot slot) {
        for (Offhand offhand : offhands) {
            if (offhand.item() == item) return offhand.powders();
        }
        return powderCodes.getOrDefault(slot, "");
    }

    private BuildCalculator.Result calculateStats() {
        if (statsCache == null) {
            statsCache = BuildCalculator.calculate(
                    level, assignedSkills, equippedItems(), new ArrayList<>(selectedTomes.values()),
                    externalBoostIdentifications(),
                    BuildBoosts.defenseDamageTakenMultiplier(selectedAbilityBoosts),
                    BuildBoosts.identificationMultiplier(selectedAbilityBoosts),
                    BuildBoosts.globalDamageMultiplier(selectedAbilityBoosts, selectedPowderSpecials));
        }
        return statsCache;
    }

    private void refreshSkillFields(boolean includeFocused) {
        int[] skills = calculateStats().skills();
        for (int i = 0; i < skillFields.size() && i < skills.length; i++) {
            TextInputWidget field = skillFields.get(i);
            if (includeFocused || !field.isFocused()) field.setInput(Integer.toString(skills[i]));
        }
    }

    private boolean meetsCurrentSkillRequirements(WynnItem item) {
        return currentStatsForItem(item).activeItems().contains(item);
    }

    private BuildCalculator.Result currentStatsForItem(WynnItem item) {
        for (Offhand offhand : offhands) {
            if (offhand.item() == item) {
                return offhandStatsCache.computeIfAbsent(item, ignored -> calculateOffhandStats(offhand));
            }
        }
        return calculateStats();
    }

    private BuildCalculator.Result calculateOffhandStats(Offhand offhand) {
        List<BuildCalculator.EquippedItem> items = new ArrayList<>();
        for (Map.Entry<BuildSlot, WynnItem> entry : equipped.entrySet()) {
            if (entry.getKey() == BuildSlot.WEAPON) continue;
            items.add(new BuildCalculator.EquippedItem(
                    entry.getValue(), powderCodes.getOrDefault(entry.getKey(), ""), false));
        }
        items.add(new BuildCalculator.EquippedItem(offhand.item(), offhand.powders(), true));
        return BuildCalculator.calculate(
                level, assignedSkills, items, new ArrayList<>(selectedTomes.values()),
                externalBoostIdentifications(),
                BuildBoosts.defenseDamageTakenMultiplier(selectedAbilityBoosts),
                BuildBoosts.identificationMultiplier(selectedAbilityBoosts),
                BuildBoosts.globalDamageMultiplier(selectedAbilityBoosts, selectedPowderSpecials));
    }

    private Map<String, Integer> externalBoostIdentifications() {
        Map<String, Integer> result = new LinkedHashMap<>(BuildBoosts.externalIdentifications(selectedRaidBuffs));
        for (int index = 0; index < powderDamageBoosts.length; index++) {
            if (powderDamageBoosts[index] != 0) {
                result.merge(POWDER_DAMAGE_IDS[index], powderDamageBoosts[index], Integer::sum);
            }
        }
        return Map.copyOf(result);
    }

    private void invalidateStats() {
        statsCache = null;
        offhandStatsCache.clear();
        damageCacheKey = Integer.MIN_VALUE;
    }

    private Map<String, String> savedBoosts() {
        Map<String, String> result = new LinkedHashMap<>();
        for (String ability : selectedAbilityBoosts) result.put("ability." + ability, "true");
        for (Map.Entry<String, Integer> powder : selectedPowderSpecials.entrySet()) {
            result.put("powder." + powder.getKey(), Integer.toString(powder.getValue()));
        }
        for (int index = 0; index < powderDamageBoosts.length; index++) {
            result.put("powderDamage." + index, Integer.toString(powderDamageBoosts[index]));
        }
        for (String raid : selectedRaidBuffs) result.put("raid." + raid, "true");
        result.put("raidTab", selectedRaid);
        return Map.copyOf(result);
    }

    private void restoreBoosts(Map<String, String> boosts) {
        selectedAbilityBoosts.clear();
        selectedPowderSpecials.clear();
        Arrays.fill(powderDamageBoosts, 0);
        selectedRaidBuffs.clear();
        selectedRaid = boosts.getOrDefault("raidTab", "notg");
        Set<String> knownAbilities = BuildBoosts.ABILITIES.stream()
                .map(BuildBoosts.AbilityBoost::id).collect(Collectors.toSet());
        Set<String> knownPowders = BuildBoosts.POWDER_SPECIALS.stream()
                .map(BuildBoosts.PowderSpecial::name).collect(Collectors.toSet());
        Set<String> knownRaidBuffs = BuildBoosts.RAIDS.stream()
                .flatMap(raid -> raid.tiers().stream()).flatMap(List::stream).collect(Collectors.toSet());
        for (Map.Entry<String, String> entry : boosts.entrySet()) {
            if (entry.getKey().startsWith("ability.")) {
                String id = entry.getKey().substring("ability.".length());
                if (knownAbilities.contains(id) && Boolean.parseBoolean(entry.getValue())) {
                    selectedAbilityBoosts.add(id);
                }
            } else if (entry.getKey().startsWith("powderDamage.")) {
                try {
                    int index = Integer.parseInt(entry.getKey().substring("powderDamage.".length()));
                    int value = Integer.parseInt(entry.getValue());
                    if (index >= 0 && index < powderDamageBoosts.length) {
                        powderDamageBoosts[index] = Math.clamp(value, 0, POWDER_DAMAGE_CAPS[index]);
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore malformed data from newer or manually edited workspace files.
                }
            } else if (entry.getKey().startsWith("powder.")) {
                String name = entry.getKey().substring("powder.".length());
                try {
                    int value = Integer.parseInt(entry.getValue());
                    if (knownPowders.contains(name) && value >= 1 && value <= 7) {
                        selectedPowderSpecials.put(name, value);
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore malformed data from newer or manually edited workspace files.
                }
            } else if (entry.getKey().startsWith("raid.")) {
                String name = entry.getKey().substring("raid.".length());
                if (knownRaidBuffs.contains(name) && Boolean.parseBoolean(entry.getValue())) {
                    selectedRaidBuffs.add(name);
                }
            }
        }
        if (BuildBoosts.RAIDS.stream().noneMatch(raid -> raid.id().equals(selectedRaid))) selectedRaid = "notg";
    }

    WynnTome selectedTome(String slot) {
        return selectedTomes.get(slot);
    }

    void selectTome(String slot, WynnTome tome) {
        unresolvedTomes.remove(slot);
        if (tome == null) {
            selectedTomes.remove(slot);
        } else {
            selectedTomes.put(slot, tome);
        }
        recalculateSkillPointPlan();
    }

    AspectSelection selectedAspect(String slot) {
        return selectedAspects.get(slot);
    }

    String selectAspect(String slot, AspectSelection selection) {
        unresolvedAspects.remove(slot);
        if (selection == null) {
            selectedAspects.remove(slot);
            damageCacheKey = Integer.MIN_VALUE;
            return "";
        }
        boolean duplicate = selectedAspects.entrySet().stream()
                .anyMatch(entry -> !entry.getKey().equals(slot)
                        && entry.getValue().aspect().id() == selection.aspect().id()
                        && entry.getValue().aspect().abilityClass()
                                == selection.aspect().abilityClass());
        if (duplicate) {
            return "That aspect is already selected.";
        }
        boolean anotherMythic = "Mythic".equalsIgnoreCase(selection.aspect().rarity())
                && selectedAspects.entrySet().stream()
                        .anyMatch(entry -> !entry.getKey().equals(slot)
                                && "Mythic".equalsIgnoreCase(
                                        entry.getValue().aspect().rarity()));
        if (anotherMythic) {
            return "Only one Mythic aspect can be selected.";
        }
        selectedAspects.put(slot, selection);
        damageCacheKey = Integer.MIN_VALUE;
        return "";
    }

    private static CharacterClass classForName(String name) {
        for (CharacterClass abilityClass : CharacterClass.playableValues()) {
            if (abilityClass.apiName().equalsIgnoreCase(name)
                    || abilityClass.displayName().equalsIgnoreCase(name)) {
                return abilityClass;
            }
        }
        return CharacterClass.ARCHER;
    }

    private List<BuildCalculator.EquippedItem> equippedItems() {
        List<BuildCalculator.EquippedItem> items = new ArrayList<>();
        for (Map.Entry<BuildSlot, WynnItem> entry : equipped.entrySet()) {
            items.add(new BuildCalculator.EquippedItem(
                    entry.getValue(),
                    powderCodes.getOrDefault(entry.getKey(), ""),
                    entry.getKey() == BuildSlot.WEAPON));
        }
        return items;
    }

    private void recalculateSkillPointPlan() {
        invalidateStats();
        skillPointPlan = BuildCalculator.optimizeSkillPoints(
                level, equippedItems(), new ArrayList<>(selectedTomes.values()));
        skillPointError = "";
        skillPointSuccess = "";
    }

    private void autoAssignSkillPoints(boolean includeOffhands) {
        invalidateStats();
        skillPointPlan = includeOffhands
                ? BuildCalculator.optimizeSkillPointsForAllWeapons(
                        level, equippedItems(), offhandItems(), new ArrayList<>(selectedTomes.values()))
                : BuildCalculator.optimizeSkillPoints(
                        level, equippedItems(), new ArrayList<>(selectedTomes.values()));
        skillPointError = "";
        skillPointSuccess = "";
        if (!skillPointPlan.underPerSkillCap() || !skillPointPlan.withinAvailablePoints()) {
            notice = "";
            skillPointError = "Cannot auto assign: " + skillPointPlan.problem();
            skillPointSuccess = "";
            return;
        }
        System.arraycopy(skillPointPlan.assigned(), 0, assignedSkills, 0, assignedSkills.length);
        int remaining = availableSkillPoints() - totalAssigned();
        notice = "";
        skillPointError = "";
        skillPointSuccess = "Assigned the required skill points for "
                + (includeOffhands ? "all weapons. " : "the main weapon. ")
                + remaining + " remain freely assignable.";
        commitBuildChange();
        rebuildPlannerWidgets();
    }

    private List<WynnItem> offhandItems() {
        return offhands.stream().map(Offhand::item).toList();
    }

    private String[] spellNames() {
        WynnItem weapon = equipped.get(BuildSlot.WEAPON);
        String type = weapon == null ? "" : weapon.subType().toLowerCase();
        return switch (type) {
            case "dagger" -> new String[]{"Main Attack", "Spin Attack", "Vanish", "Multihit", "Smoke Bomb"};
            case "spear" -> new String[]{"Main Attack", "Bash", "Charge", "Uppercut", "War Scream"};
            case "wand" -> new String[]{"Main Attack", "Heal", "Teleport", "Meteor", "Ice Snake"};
            case "relik" -> new String[]{"Main Attack", "Totem", "Haul", "Aura", "Uproot"};
            default -> new String[]{"Bow Shot", "Arrow Storm", "Escape", "Arrow Bomb", "Arrow Shield"};
        };
    }

    private int rootSpellIndex(WynnItem weapon) {
        if (weapon == null || weapon.subType() == null) {
            return -1;
        }
        return switch (weapon.subType().toLowerCase()) {
            case "bow", "wand" -> 3;
            case "dagger", "spear", "relik" -> 1;
            default -> -1;
        };
    }

    private Layout layout() {
        int total = this.width - MARGIN * 2 - GAP * 2;
        int leftWidth = Math.max(320, (int) Math.round(total * 0.49));
        int middleWidth = Math.max(200, (int) Math.round(total * 0.24));
        if (leftWidth + middleWidth > total - 220) {
            leftWidth = Math.max(320, total - 430);
            middleWidth = 200;
        }

        int rightWidth = total - leftWidth - middleWidth;
        int middleX = MARGIN + leftWidth + GAP;
        int rightX = middleX + middleWidth + GAP;
        int equipmentTop = CONTENT_TOP;
        int equipmentHeight = offhands.isEmpty() ? 280 : 328;
        int skillTop = equipmentTop + equipmentHeight + GAP;
        int skillHeight = 121;
        int boostTop = skillTop + skillHeight + GAP;
        int boostHeight = Math.max(58, this.height - MARGIN - boostTop);
        return new Layout(
                leftWidth, middleX, middleWidth, rightX, rightWidth,
                equipmentTop, equipmentHeight, skillTop, skillHeight, boostTop, boostHeight);
    }

    private SlotPosition slotPosition(Layout layout, BuildSlot slot) {
        int columnGap = 4;
        int columnWidth = (layout.leftWidth - 12 - columnGap) / 2;
        boolean rightColumn = slot.ordinal() >= 5;
        int row = rightColumn ? slot.ordinal() - 5 : slot.ordinal();
        int x = MARGIN + 6 + (rightColumn ? columnWidth + columnGap : 0);
        int y = layout.equipmentTop + 32 + row * ITEM_ROW_HEIGHT;
        return new SlotPosition(x, y, columnWidth);
    }

    private SlotPosition offhandPosition(Layout layout, int index) {
        SlotPosition weapon = slotPosition(layout, BuildSlot.WEAPON);
        boolean rightColumn = index == 0 || index == 2;
        int row = index == 0 ? 0 : 1;
        return new SlotPosition(
                weapon.x + (rightColumn ? weapon.width + 6 : 0),
                weapon.y + row * ITEM_ROW_HEIGHT,
                weapon.width);
    }

    private int totalAssigned() {
        int total = 0;
        for (int value : assignedSkills) total += value;
        return total;
    }

    private int availableSkillPoints() {
        return BuildCalculator.levelToSkillPoints(level);
    }

    private String weaponDamage(WynnItem weapon) {
        int min = 0;
        int max = 0;
        for (String element : List.of("nDam", "eDam", "tDam", "wDam", "fDam", "aDam")) {
            min += weapon.stat(element + "Min");
            max += weapon.stat(element + "Max");
        }
        return min == 0 && max == 0 ? "Unavailable" : min + "-" + max;
    }

    private boolean validPowderText(String text, int slots) {
        if (text.length() > slots * 2) return false;
        if (text.isEmpty()) return true;
        return text.matches("(?i)([etwfa][1-7])*[etwfa]?");
    }

    private static String format(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.005D) {
            return String.format(Locale.US, "%,d", Math.round(value));
        }
        return String.format(Locale.US, "%,.2f", value);
    }

    private static String formatRange(BuildCalculator.DamageRange range) {
        return range == null ? "0" : format(range.min()) + "-" + format(range.max());
    }

    private static String signed(int value) {
        return value > 0 ? "+" + value : Integer.toString(value);
    }

    private static ChatFormatting tierColor(String tier) {
        if (tier == null) return ChatFormatting.WHITE;
        return switch (tier.toLowerCase()) {
            case "crafted" -> ChatFormatting.DARK_AQUA;
            case "mythic" -> ChatFormatting.DARK_PURPLE;
            case "fabled" -> ChatFormatting.RED;
            case "legendary" -> ChatFormatting.AQUA;
            case "rare" -> ChatFormatting.LIGHT_PURPLE;
            case "unique" -> ChatFormatting.YELLOW;
            default -> ChatFormatting.WHITE;
        };
    }

    private static int tierRgb(String tier) {
        if (tier == null) return 0xFFFFFFFF;
        return switch (tier.toLowerCase()) {
            case "crafted" -> 0xFF00AAAA;
            case "mythic" -> 0xFFAA00AA;
            case "fabled" -> 0xFFFF5555;
            case "legendary" -> 0xFF55FFFF;
            case "rare" -> 0xFFFF55FF;
            case "unique" -> 0xFFFFFF55;
            default -> 0xFFFFFFFF;
        };
    }

    @Override
    public void onClose() {
        if (detailItem != null) {
            detailItem = null;
            detailScroll.jump(0.0F);
            return;
        }
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(parent);
        }
    }

    private enum BuildSlot {
        HELMET("Helmet", "H", "helmet", true),
        CHESTPLATE("Chestplate", "C", "chestplate", true),
        LEGGINGS("Leggings", "L", "leggings", true),
        BOOTS("Boots", "B", "boots", true),
        WEAPON("Weapon", "W", "weapon", true),
        RING_1("Ring 1", "R1", "ring", false),
        RING_2("Ring 2", "R2", "ring", false),
        BRACELET("Bracelet", "Br", "bracelet", false),
        NECKLACE("Necklace", "N", "necklace", false);

        final String label;
        final String shortLabel;
        final String searchType;
        final boolean powderable;

        BuildSlot(String label, String shortLabel, String searchType, boolean powderable) {
            this.label = label;
            this.shortLabel = shortLabel;
            this.searchType = searchType;
            this.powderable = powderable;
        }
    }

    private record StatDisplay(String key, String label, String suffix, int color, boolean reversed) {
    }

    private record DamageCardBounds(int spell, int left, int top, int right, int bottom) {
    }

    private final class SetSummaryWidget extends Widget {
        private final List<WynnBuilderSetBonuses.ActiveSet> sets;

        private SetSummaryWidget(List<WynnBuilderSetBonuses.ActiveSet> sets) {
            super(0, 0, BuilderScreen.this.width, BuilderScreen.this.height);
            setUiScaleFactor(1.0);
            this.sets = List.copyOf(sets);
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
            Layout layout = layout();
            int x = layout.middleX + 12;
            int valueX = layout.middleX + layout.middleWidth - 12;
            int viewportTop = layout.equipmentTop + STATS_CONTENT_OFFSET;
            int viewportBottom = BuilderScreen.this.height - MARGIN - 28;
            int visibleScroll = Math.round(summaryScroll.update(delta));
            int y = viewportTop + PANEL_CONTROL_INSET - visibleScroll;

            ui.enableScissor(layout.middleX + 4, viewportTop,
                    layout.middleX + layout.middleWidth - 4, viewportBottom);
            try {
                for (int setIndex = 0; setIndex < sets.size(); setIndex++) {
                    WynnBuilderSetBonuses.ActiveSet activeSet = sets.get(setIndex);
                    String progress = activeSet.pieces() + "/" + activeSet.info().items().size();
                    y = summaryLine(context, x, valueX, y,
                            activeSet.info().name() + " Set", progress, 0xFF55FF55, 0xFF55FF55);
                    if (activeSet.bonus().isEmpty()) {
                        int requiredPieces = activeSet.info().nextBonusPieces(activeSet.pieces());
                        String message = requiredPieces > 0
                                ? "Requires at least " + requiredPieces + " pieces for a bonus."
                                : "No set bonus available.";
                        drawStatsText(message, x, y, UiTheme.MUTED, false);
                        y += STATS_LINE_HEIGHT;
                    } else {
                        for (Map.Entry<String, Integer> entry : activeSet.bonus().entrySet().stream()
                                .sorted(BuilderScreen::compareSetBonuses).toList()) {
                            int value = entry.getValue();
                            y = summaryLine(context, x, valueX, y,
                                    setBonusName(entry.getKey()) + ":",
                                    IdentificationUnits.format(entry.getKey(), value),
                                    0xFFFFFFFF, numericColor(value));
                        }
                    }
                    if (setIndex + 1 < sets.size()) y = summaryDivider(context, layout, y + 2);
                }
            } finally {
                ui.disableScissor();
            }

            int contentBottom = y + visibleScroll;
            summaryMaxScroll = Math.max(0, contentBottom - viewportBottom + 4);
            summaryScroll.clamp(0.0F, summaryMaxScroll);
            summaryScrollbar.configure(layout.middleX + layout.middleWidth - 7,
                    viewportTop + 2, viewportBottom - viewportTop - 4, summaryMaxScroll);
            summaryScrollbar.draw(context, mouseX, mouseY, delta, ui);
        }
    }

    private final class AbilityPresetOverlayWidget extends Widget {
        private AbilityPresetOverlayWidget() {
            super(0, 0, BuilderScreen.this.width, BuilderScreen.this.height);
            setUiScaleFactor(1.0);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            AbilityPresetPanel panel = abilityPresetPanel();
            boolean outside = mouseX < panel.x() || mouseX >= panel.x() + panel.width()
                    || mouseY < panel.y() || mouseY >= panel.y() + panel.height();
            if (button == 0 && outside) {
                closeAbilityPresetOverlay();
            }
            return true;
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
            ui.fill(0, 0, BuilderScreen.this.width, BuilderScreen.this.height, 0x99000000);
            AbilityPresetPanel panel = abilityPresetPanel();
            UiTheme.drawPanel(context, ui, panel.x(), panel.y(), panel.width(), panel.height());
            if (abilityPresetOverlay == AbilityPresetOverlay.SAVED && visibleAbilityPresets.isEmpty()) {
                drawCenteredText(
                        Component.literal("No saved trees yet."),
                        panel.x() + panel.width() / 2,
                        panel.y() + panel.height() / 2,
                        0xFFAAAAAA, ABILITY_PRESET_TEXT_SCALE);
            }
            if (abilityPresetOverlay == AbilityPresetOverlay.SAVED
                    && !abilityTreeStatus.isEmpty()
                    && System.currentTimeMillis() < abilityTreeStatusUntil) {
                drawCenteredText(
                        Component.literal(abilityTreeStatus),
                        panel.x() + panel.width() / 2,
                        panel.y() + panel.height() - ABILITY_PRESET_PADDING
                                - ABILITY_PRESET_BUTTON_HEIGHT - 14,
                        0xFFFF5555, 1.25F);
            }
        }

        private void drawCenteredText(Component text, int x, int y, int color, float scale) {
            ui.pushMatrix();
            ui.translate(x, y);
            ui.scale(scale, scale);
            ui.drawCenteredTextWithShadow(font, text, 0, -4, color);
            ui.popMatrix();
        }
    }

    private final class AbilityPresetListWidget extends Widget {
        private static final int REMOVE_WIDTH = 42;
        private static final int ROW_GAP = 8;
        private static final int SCROLLBAR_SPACE = 12;

        private final int left;
        private final int top;
        private final int listWidth;
        private final int listHeight;
        private final PlannerScrollbar scrollbar = new PlannerScrollbar(abilityPresetScroll, 20);
        private final List<AbilityPresetRow> rows;
        private int maxScroll;

        private AbilityPresetListWidget(int left, int top, int width, int height) {
            super(left * 2, top * 2, width * 2, height * 2);
            setUiScaleFactor(1.0);
            this.left = left;
            this.top = top;
            listWidth = width;
            listHeight = height;
            int rowWidth = listWidth - SCROLLBAR_SPACE;
            rows = visibleAbilityPresets.stream().map(preset -> {
                Component label = MinecraftColorText.parse(preset.name()).copy()
                        .append(Component.literal("  (" + preset.selectedNodes().size() + ")")
                                .withStyle(ChatFormatting.GRAY));
                ThemedButton equip = new ThemedButton(
                        left, 0, rowWidth - REMOVE_WIDTH - ROW_GAP,
                        ABILITY_PRESET_ROW_HEIGHT - 3,
                        label, () -> equipAbilityPreset(preset))
                        .setTextScale(ABILITY_PRESET_TEXT_SCALE);
                ThemedButton remove = new ThemedButton(
                        left + rowWidth - REMOVE_WIDTH, 0,
                        REMOVE_WIDTH, ABILITY_PRESET_ROW_HEIGHT - 3,
                        Component.literal("x").withStyle(ChatFormatting.RED),
                        () -> removeAbilityPreset(preset));
                return new AbilityPresetRow(equip, remove);
            }).toList();
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
            int contentHeight = rows.size() * ABILITY_PRESET_ROW_HEIGHT;
            maxScroll = Math.max(0, contentHeight - listHeight);
            abilityPresetScroll.clamp(0.0F, maxScroll);
            int offset = Math.round(abilityPresetScroll.update(delta));
            ui.enableScissor(left, top, left + listWidth, top + listHeight);
            try {
                for (int index = 0; index < rows.size(); index++) {
                    AbilityPresetRow row = rows.get(index);
                    int rowY = top + index * ABILITY_PRESET_ROW_HEIGHT - offset;
                    boolean visible = rowY + ABILITY_PRESET_ROW_HEIGHT > top
                            && rowY < top + listHeight;
                    row.equip().setVisible(visible);
                    row.remove().setVisible(visible);
                    if (!visible) continue;
                    row.equip().setY(rowY);
                    row.remove().setY(rowY);
                    row.equip().draw(context, mouseX, mouseY, delta, ui);
                    row.remove().draw(context, mouseX, mouseY, delta, ui);
                }
            } finally {
                ui.disableScissor();
            }
            scrollbar.configure(left + listWidth - 6, top, listHeight, maxScroll);
            scrollbar.draw(context, mouseX, mouseY, delta, ui);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !containsLogical(mouseX, mouseY)) return false;
            if (scrollbar.mouseClicked(mouseX, mouseY, button)) return true;
            for (AbilityPresetRow row : rows) {
                if (row.remove().mouseClicked(mouseX, mouseY, button)
                        || row.equip().mouseClicked(mouseX, mouseY, button)) return true;
            }
            return true;
        }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
            return scrollbar.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            return scrollbar.mouseReleased(mouseX, mouseY, button);
        }

        private void scroll(double amount) {
            abilityPresetScroll.move((float) -amount * 48.0F, 0.0F, maxScroll);
        }

        private boolean containsLogical(double mouseX, double mouseY) {
            return mouseX >= left && mouseX < left + listWidth
                    && mouseY >= top && mouseY < top + listHeight;
        }
    }

    private enum AbilityPresetOverlay {
        NONE,
        SAVE,
        SAVED
    }

    private record AbilityPresetPanel(int x, int y, int width, int height) {
    }

    private record AbilityPresetRow(ThemedButton equip, ThemedButton remove) {
    }

    private record AbilityTreeLayout(
            int treeLeft,
            int treeWidth,
            int sidebarX,
            int sidebarWidth
    ) {
    }

    private record AbilitySidebarEntry(
            AbilityTreeDefinition.Node node,
            List<net.minecraft.util.FormattedCharSequence> lines,
            int height
    ) {
    }

    private record ArchetypeIcon(int u, int v) {
    }

    private record BuilderFooterLayout(int buttonX, int buttonWidth, int buttonRight) {
    }

    private record EncodedBuild(
            String hash,
            CharacterClass abilityClass,
            int treeBitLength,
            List<String> warnings,
            Set<String> warningNodeIds
    ) {
        private String shareUrl() {
            StringBuilder result = new StringBuilder("https://wynnbuilder.github.io/builder/?we-tree-bits=")
                    .append(treeBitLength);
            if (abilityClass != null) result.append("&we-class=").append(abilityClass.apiName());
            result.append("&we-check=").append(Integer.toUnsignedString(hash.hashCode(), 36));
            return result.append('#').append(hash).toString();
        }
    }

    private record Layout(
            int leftWidth,
            int middleX,
            int middleWidth,
            int rightX,
            int rightWidth,
            int equipmentTop,
            int equipmentHeight,
            int skillTop,
            int skillHeight,
            int boostTop,
            int boostHeight) {}

    private record SlotPosition(int x, int y, int width) {}

    private record TomeSlot(String key, String label, String type) {}

    private record RestoredOffhand(SavedBuild.SavedOffhand saved, String resolvedReference) {}

    private record Offhand(WynnItem item, String powders) {}
}
