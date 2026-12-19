package julianh06.wynnextras.features.crafting;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import julianh06.wynnextras.features.crafting.model.IngredientInfo;
import julianh06.wynnextras.features.crafting.model.IngredientPosition;
import julianh06.wynnextras.features.crafting.model.RangedValue;
import julianh06.wynnextras.features.crafting.model.Skill;
import julianh06.wynnextras.features.crafting.model.StatType;
import julianh06.wynnextras.utils.Pair;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class IngredientItemStackFactory {
    private static final int INGREDIENT_ACCENT = 0xFF7DC97D;
    private static final Set<String> PER_FIVE_SECONDS = Set.of("manaRegen");
    private static final Set<String> PER_THREE_SECONDS = Set.of("manaSteal", "lifeSteal", "poison");
    private static final Set<String> PER_FOUR_SECONDS = Set.of("healthRegenRaw");
    private static final Set<String> BLOCKS = Set.of("mainAttackRange", "jumpHeight");
    private static final Set<String> RAW_VALUES = Set.of(
            "str", "dex", "int", "def", "agi", "rawMaxMana", "rawAttackSpeed",
            "raw1stSpellCost", "raw2ndSpellCost", "raw3rdSpellCost", "raw4thSpellCost");

    private IngredientItemStackFactory() {}

    public static ItemStack create(String name, IngredientInfo ingredient) {
        ItemStack stack = createIcon(ingredient);
        if (ingredient == null) {
            stack.set(DataComponents.CUSTOM_NAME, text(name, "language/wynncraft", 0xFF20AA20));
            return stack;
        }

        stack.set(DataComponents.CUSTOM_NAME, hiddenItemName(name));
        stack.set(DataComponents.LORE, new ItemLore(ingredientLore(name, ingredient)));
        stack.set(DataComponents.MAX_STACK_SIZE, 64);
        stack.set(DataComponents.TOOLTIP_STYLE, Identifier.withDefaultNamespace("profession_ingredient"));
        stack.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(false, false, new LinkedHashSet<>(List.of(
                DataComponents.ENCHANTMENTS,
                DataComponents.STORED_ENCHANTMENTS,
                DataComponents.ATTRIBUTE_MODIFIERS,
                DataComponents.UNBREAKABLE,
                DataComponents.CAN_BREAK,
                DataComponents.CAN_PLACE_ON,
                DataComponents.BANNER_PATTERNS,
                DataComponents.POTION_CONTENTS,
                DataComponents.SUSPICIOUS_STEW_EFFECTS,
                DataComponents.DYED_COLOR))));
        stack.remove(DataComponents.CONSUMABLE);
        CustomModelData modelData = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(
                modelData == null ? List.of() : new ArrayList<>(modelData.floats()),
                modelData == null ? List.of() : new ArrayList<>(modelData.flags()),
                List.of("profession_ingredient", "profession_tier_" + ingredient.tier()),
                modelData == null ? List.of() : new ArrayList<>(modelData.colors())));
        return stack;
    }

    private static ItemStack createIcon(IngredientInfo ingredient) {
        if (ingredient == null) return new ItemStack(Items.POTION);
        if (ingredient.skinHash() != null && !ingredient.skinHash().isBlank()) {
            return createHead(ingredient.skinHash());
        }

        ItemStack stack = new ItemStack(Items.POTION);
        try {
            if (ingredient.itemId() != null && !ingredient.itemId().isBlank()) {
                Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(ingredient.itemId()));
                if (item != Items.AIR) stack = new ItemStack(item);
            }
            if (ingredient.customModelData() != null && ingredient.customModelData() > 0) {
                stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(
                        List.of(ingredient.customModelData().floatValue()), List.of(), List.of(), List.of()));
            }
        } catch (RuntimeException ignored) {
        }
        return stack;
    }

    private static ItemStack createHead(String skinHash) {
        try {
            String texture = Base64.getEncoder().encodeToString(("{\"textures\":{\"SKIN\":{\"url\":"
                    + "\"https://textures.minecraft.net/texture/" + skinHash + "\"}}}")
                    .getBytes(StandardCharsets.UTF_8));
            Multimap<String, Property> properties = HashMultimap.create();
            properties.put("textures", new Property("textures", texture));
            GameProfile profile = new GameProfile(
                    UUID.nameUUIDFromBytes(skinHash.getBytes(StandardCharsets.UTF_8)),
                    "Ingredient", new PropertyMap(properties));
            ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
            stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
            return stack;
        } catch (RuntimeException ignored) {
            return new ItemStack(Items.PLAYER_HEAD);
        }
    }

    private static List<Component> ingredientLore(String name, IngredientInfo ingredient) {
        Font font = Minecraft.getInstance().font;
        int width = 190;
        List<Component> tooltip = ingredientLore(name, ingredient, width, font);
        int renderedWidth = tooltip.stream().mapToInt(font::width).max().orElse(width);
        return renderedWidth > width ? ingredientLore(name, ingredient, renderedWidth, font) : tooltip;
    }

    private static List<Component> ingredientLore(String name, IngredientInfo ingredient, int width, Font font) {
        List<Component> tooltip = new ArrayList<>();
        tooltip.add(ingredientNameLine(name));
        tooltip.add(ingredientTypeLine(ingredient.tier()));
        tooltip.add(Component.empty());
        tooltip.add(space(2)
                .append(text(Integer.toString(ingredient.level()), "offset/wynncraft_quad/12", INGREDIENT_ACCENT))
                .append(text(" Crafting Level", "language/wynncraft", 0xFFFFFFFF)));
        tooltip.add(space(2).append(text("Can be used in recipes for", "language/wynncraft", 0xFFAAAAAA)));
        for (int index = 0; index < ingredient.professions().size(); index += 2) {
            Component left = profession(ingredient.professions().get(index).name());
            Component right = index + 1 < ingredient.professions().size()
                    ? profession(ingredient.professions().get(index + 1).name()) : Component.empty();
            tooltip.add(space(2).append(columns(left, right, width - 2, font)));
        }
        tooltip.add(centeredPadded(ingredientDivider(), width, font));

        List<StatLine> modifiers = modifierLines(ingredient);
        List<StatLine> identifications = identificationLines(ingredient);
        addStats(tooltip, modifiers, width, font);
        if (!modifiers.isEmpty() && !identifications.isEmpty()) tooltip.add(Component.empty());
        addStats(tooltip, identifications, width, font);

        boolean hasEffectiveness = ingredient.positionModifiers().values().stream().anyMatch(value -> value != 0);
        if (hasEffectiveness) {
            addEffectiveness(tooltip, ingredient.positionModifiers(), width, font,
                    !modifiers.isEmpty() || !identifications.isEmpty());
        }
        return tooltip;
    }

    private static Component hiddenItemName(String name) {
        return Component.empty().append(space(-4096))
                .append(Component.literal(name).withStyle(Style.EMPTY.withColor(0xFF20AA20).withItalic(false))
                        .append(space(-4096)))
                .withStyle(style -> style.withItalic(false));
    }

    private static List<StatLine> modifierLines(IngredientInfo ingredient) {
        List<StatLine> lines = new ArrayList<>();
        addModifier(lines, "Durability", ingredient.durabilityModifier(), ingredient.durabilityModifier() > 0);
        addModifier(lines, "Duration", ingredient.duration(), ingredient.duration() > 0);
        addModifier(lines, "Charges", ingredient.charges(), ingredient.charges() > 0);
        for (Pair<Skill, Integer> requirement : ingredient.skillRequirements()) {
            addModifier(lines, readable(requirement.key().name()) + " Min", requirement.value(),
                    requirement.value() < 0);
        }
        return lines;
    }

    private static void addModifier(List<StatLine> lines, String label, int value, boolean beneficial) {
        if (value != 0) lines.add(new StatLine(label, signed(value), beneficial));
    }

    private static List<StatLine> identificationLines(IngredientInfo ingredient) {
        List<StatLine> lines = new ArrayList<>();
        for (Pair<StatType, RangedValue> stat : ingredient.variableStats()) {
            String key = stat.key().getApiName();
            RangedValue range = stat.value();
            String minimum = formatIdentification(key, range.low());
            String maximum = formatIdentification(key, range.high());
            String value = minimum.equals(maximum) ? minimum : minimum + " to " + maximum;
            boolean reversed = key.matches("(?i)(raw)?[1-4](st|nd|rd|th)SpellCost");
            lines.add(new StatLine(readable(key) + (unit(key) == Unit.PERCENT ? " %" : ""), value,
                    reversed ? range.high() < 0 : range.high() > 0));
        }
        return lines;
    }

    private static void addStats(List<Component> tooltip, List<StatLine> rows, int width, Font font) {
        for (StatLine row : rows) {
            tooltip.add(aligned(text(row.label().replaceFirst(" %$", ""), "language/wynncraft", 0xFFFFFFFF),
                    identificationValue(row.value(), row.beneficial()), width, font));
        }
    }

    private static void addEffectiveness(List<Component> tooltip, Map<IngredientPosition, Integer> modifiers,
                                         int width, Font font, boolean separatedFromStats) {
        if (separatedFromStats) tooltip.add(centered(ingredientDivider(), width, font));
        tooltip.add(effectivenessBanner());
        tooltip.add(text("Grants an effectiveness multiplier", "language/wynncraft", 0xFFAAAAAA));
        tooltip.add(text("to nearby ingredients when used in", "language/wynncraft", 0xFFAAAAAA));
        tooltip.add(text("a Crafted Item recipe", "language/wynncraft", 0xFFAAAAAA));
        Component gridBackground = shadowText("\uF000", "tooltip/attribute/sprite", 0xFFFFFFFF);
        boolean expandedWidth = width > 190;
        int gridOffset = Math.max(0, (width - 190) / 2);
        tooltip.add(expandedWidth ? space(22 + gridOffset).append(gridBackground)
                : centered(gridBackground, width, font));
        for (int row = -2; row <= 2; row++) {
            List<Component> cells = new ArrayList<>();
            for (int column = -1; column <= 1; column++) {
                if (row == 0 && column == 0) {
                    cells.add(Component.empty());
                } else {
                    int value = effectiveness(modifiers, row, column);
                    int color = value > 0 ? 0xFFACFAC6 : value < 0 ? 0xFFFAACAC : 0xFFAAAAAA;
                    cells.add(shadowText(signed(value) + "%", "language/five", color));
                }
            }
            Component gridRow = effectivenessGridRow(cells, row == 0, font);
            tooltip.add(expandedWidth ? space(27 + gridOffset).append(gridRow)
                    : centered(gridRow, width, font));
        }
    }

    private static int effectiveness(Map<IngredientPosition, Integer> modifiers, int row, int column) {
        int value = 0;
        if (row == 0 && column == -1) value += modifiers.getOrDefault(IngredientPosition.LEFT, 0);
        if (row == 0 && column == 1) value += modifiers.getOrDefault(IngredientPosition.RIGHT, 0);
        if (column == 0 && row < 0) value += modifiers.getOrDefault(IngredientPosition.ABOVE, 0);
        if (column == 0 && row > 0) value += modifiers.getOrDefault(IngredientPosition.UNDER, 0);
        if (Math.abs(row) + Math.abs(column) == 1) {
            value += modifiers.getOrDefault(IngredientPosition.TOUCHING, 0);
        }
        if (Math.abs(row) > 1 || Math.abs(row) == 1 && Math.abs(column) == 1) {
            value += modifiers.getOrDefault(IngredientPosition.NOT_TOUCHING, 0);
        }
        return value;
    }

    private static Component ingredientNameLine(String name) {
        return shadowText("\uDAFF\uDFF0", "space", 0xFFFFFFFF)
                .append(text("\uE031", "tooltip/emblem/frame", 0xFFFFFFFF))
                .append(text("\uDAFF\uDFCF", "space", 0xFFFFFFFF))
                .append(text("\uE034", "tooltip/emblem/sprite", 0xFF00EB1C))
                .append(space(5))
                .append(text(name, "language/wynncraft", 0xFF20AA20));
    }

    private static Component ingredientTypeLine(int tier) {
        return space(38).append(ingredientStarBanner(tier)).append(space(1)).append(ingredientLabelBanner());
    }

    private static Component ingredientLabelBanner() {
        String background = "\uE060" + spacingGlyph(-1)
                + "\uE038" + spacingGlyph(-1) + "\uE03D" + spacingGlyph(-1)
                + "\uE036" + spacingGlyph(-1) + "\uE041" + spacingGlyph(-1)
                + "\uE034" + spacingGlyph(-1) + "\uE033" + spacingGlyph(-1)
                + "\uE038" + spacingGlyph(-1) + "\uE034" + spacingGlyph(-1)
                + "\uE03D" + spacingGlyph(-1) + "\uE043" + spacingGlyph(-1)
                + "\uE062" + spacingGlyph(-58);
        return text(background, "banner/box", INGREDIENT_ACCENT)
                .append(shadowText("\uE008\uE00D\uE006\uE011\uE004\uE003\uE008\uE004\uE00D\uE013",
                        "banner/box", 0xFF000000)).append(space(2));
    }

    private static Component ingredientStarBanner(int tier) {
        int filled = Math.clamp(tier, 0, 3);
        MutableComponent line = Component.empty();
        if (filled > 0) line.append(starBanner(filled, ingredientStarColor(filled)));
        int empty = 3 - filled;
        if (empty > 0) {
            if (filled > 0) line.append(space(-3));
            line.append(starBanner(empty, 0xFF000000));
        }
        return line;
    }

    private static Component starBanner(int stars, int color) {
        StringBuilder background = new StringBuilder("\uE060");
        for (int index = 0; index < stars; index++) background.append(spacingGlyph(-1)).append('\uE001');
        background.append(spacingGlyph(-1)).append('\uE062').append(spacingGlyph(-(7 * stars + 2)));
        return text(background.toString(), "banner/symbol", 0xFF555555)
                .append(shadowText(String.valueOf('\uE000').repeat(stars), "banner/symbol", color)).append(space(2));
    }

    private static int ingredientStarColor(int tier) {
        return switch (tier) {
            case 1 -> 0xFFE6E647;
            case 2 -> 0xFFE647E6;
            case 3 -> 0xFF47E6E6;
            default -> 0xFF555555;
        };
    }

    private static Component effectivenessBanner() {
        String background = "\uE060" + spacingGlyph(-1)
                + "\uE034" + spacingGlyph(-1) + "\uE035" + spacingGlyph(-1)
                + "\uE035" + spacingGlyph(-1) + "\uE034" + spacingGlyph(-1)
                + "\uE032" + spacingGlyph(-1) + "\uE043" + spacingGlyph(-1)
                + "\uE038" + spacingGlyph(-1) + "\uE045" + spacingGlyph(-1)
                + "\uE034" + spacingGlyph(-1) + "\uE03D" + spacingGlyph(-1)
                + "\uE034" + spacingGlyph(-1) + "\uE042" + spacingGlyph(-1)
                + "\uE042" + spacingGlyph(-1) + "\uE062" + spacingGlyph(-78);
        return shadowText(background, "banner/box", INGREDIENT_ACCENT)
                .append(shadowText("\uE004\uE005\uE005\uE004\uE002\uE013\uE008\uE015\uE004\uE00D\uE004\uE012\uE012"
                        + spacingGlyph(2), "banner/box", 0xFF000000));
    }

    private static Component profession(String profession) {
        return text(professionIcon(profession) + " ", "language/wynncraft", 0xFFFFFFFF)
                .append(text(readable(profession), "language/wynncraft", 0xFFAAAAAA));
    }

    private static String professionIcon(String profession) {
        return switch (profession.toUpperCase(Locale.ROOT)) {
            case "COOKING" -> "Ⓐ";
            case "JEWELING" -> "Ⓓ";
            case "SCRIBING" -> "Ⓔ";
            case "TAILORING" -> "Ⓕ";
            case "WEAPONSMITHING" -> "Ⓖ";
            case "ARMOURING" -> "Ⓗ";
            case "WOODWORKING" -> "Ⓘ";
            case "ALCHEMISM" -> "Ⓛ";
            default -> "";
        };
    }

    private static Component columns(Component left, Component right, int width, Font font) {
        int columnWidth = width / 2;
        return Component.empty().append(left).append(space(Math.max(4, columnWidth - font.width(left)))).append(right);
    }

    private static Component effectivenessGridRow(List<Component> cells, boolean centerRow, Font font) {
        int cellWidth = 36;
        MutableComponent line = Component.empty();
        for (int index = 0; index < cells.size(); index++) {
            Component cell = cells.get(index);
            if (centerRow && index == 1) {
                line.append(space(cellWidth));
                continue;
            }
            int remaining = Math.max(0, cellWidth - font.width(cell));
            line.append(space(remaining / 2)).append(cell).append(space(remaining - remaining / 2));
        }
        return line;
    }

    private static Component ingredientDivider() {
        return shadowText("\uE000", "tooltip/divider", INGREDIENT_ACCENT);
    }

    private static Component identificationValue(String value, boolean beneficial) {
        int color = beneficial ? 0xFFACFAC6 : 0xFFFAACAC;
        int darkColor = beneficial ? 0xFF6D9E7E : 0xFFA87474;
        int separator = value.indexOf(" to ");
        if (separator < 0) return text(value, "language/wynncraft", color);
        return text(value.substring(0, separator), "language/wynncraft", color)
                .append(text(" to ", "language/wynncraft", darkColor))
                .append(text(value.substring(separator + 4), "language/wynncraft", color));
    }

    private static Component aligned(Component left, Component right, int width, Font font) {
        return Component.empty().append(left)
                .append(space(Math.max(0, width - font.width(left) - font.width(right)))).append(right);
    }

    private static MutableComponent centered(Component value, int width, Font font) {
        return space(Math.max(0, (width - font.width(value)) / 2)).append(value);
    }

    private static MutableComponent centeredPadded(Component value, int width, Font font) {
        MutableComponent line = centered(value, width, font);
        return line.append(space(Math.max(0, width - font.width(line))));
    }

    private static MutableComponent text(String value, String font, int color) {
        return Component.literal(value).withStyle(Style.EMPTY
                .withFont(new FontDescription.Resource(Identifier.withDefaultNamespace(font)))
                .withColor(color).withItalic(false));
    }

    private static MutableComponent shadowText(String value, String font, int color) {
        return Component.literal(value).withStyle(Style.EMPTY
                .withFont(new FontDescription.Resource(Identifier.withDefaultNamespace(font)))
                .withColor(color).withItalic(false).withShadowColor(0xFFFFFF));
    }

    private static MutableComponent space(int pixels) {
        return pixels == 0 ? Component.empty() : text(spacingGlyph(pixels), "space", 0xFFFFFFFF);
    }

    private static String spacingGlyph(int pixels) {
        return new String(Character.toChars(0xD0000 + pixels));
    }

    private static String signed(int value) {
        return value > 0 ? "+" + value : Integer.toString(value);
    }

    private static String readable(String value) {
        String spaced = value.replace('_', ' ').replaceFirst("(?i)^raw(?=\\d)", "raw ")
                .replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT);
        return spaced.isBlank() ? "" : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private static String formatIdentification(String key, int value) {
        return signed(value) + switch (unit(key)) {
            case PERCENT -> "%";
            case PER_FIVE_SECONDS -> "/5s";
            case PER_FOUR_SECONDS -> "/4s";
            case PER_THREE_SECONDS -> "/3s";
            case BLOCKS -> " blocks";
            case RAW -> "";
        };
    }

    private static Unit unit(String key) {
        if (PER_FIVE_SECONDS.contains(key)) return Unit.PER_FIVE_SECONDS;
        if (PER_THREE_SECONDS.contains(key)) return Unit.PER_THREE_SECONDS;
        if (PER_FOUR_SECONDS.contains(key)) return Unit.PER_FOUR_SECONDS;
        if (BLOCKS.contains(key)) return Unit.BLOCKS;
        if (RAW_VALUES.contains(key) || key.startsWith("raw")) return Unit.RAW;
        return Unit.PERCENT;
    }

    private record StatLine(String label, String value, boolean beneficial) {}
    private enum Unit { PERCENT, PER_FIVE_SECONDS, PER_FOUR_SECONDS, PER_THREE_SECONDS, BLOCKS, RAW }
}
