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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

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
            stack.set(DataComponentTypes.CUSTOM_NAME, text(name, "language/wynncraft", 0xFF20AA20));
            return stack;
        }

        stack.set(DataComponentTypes.CUSTOM_NAME, hiddenItemName(name));
        stack.set(DataComponentTypes.LORE, new LoreComponent(ingredientLore(name, ingredient)));
        stack.set(DataComponentTypes.MAX_STACK_SIZE, 64);
        stack.set(DataComponentTypes.TOOLTIP_STYLE, Identifier.ofVanilla("profession_ingredient"));
        stack.set(DataComponentTypes.TOOLTIP_DISPLAY, new TooltipDisplayComponent(false, new LinkedHashSet<>(List.of(
                DataComponentTypes.ENCHANTMENTS,
                DataComponentTypes.STORED_ENCHANTMENTS,
                DataComponentTypes.ATTRIBUTE_MODIFIERS,
                DataComponentTypes.UNBREAKABLE,
                DataComponentTypes.CAN_BREAK,
                DataComponentTypes.CAN_PLACE_ON,
                DataComponentTypes.BANNER_PATTERNS,
                DataComponentTypes.POTION_CONTENTS,
                DataComponentTypes.SUSPICIOUS_STEW_EFFECTS,
                DataComponentTypes.DYED_COLOR))));
        stack.remove(DataComponentTypes.CONSUMABLE);
        CustomModelDataComponent modelData = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
        stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(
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
                Item item = Registries.ITEM.get(Identifier.of(ingredient.itemId()));
                if (item != Items.AIR) stack = new ItemStack(item);
            }
            if (ingredient.customModelData() != null && ingredient.customModelData() > 0) {
                stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(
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
            stack.set(DataComponentTypes.PROFILE, ProfileComponent.ofStatic(profile));
            return stack;
        } catch (RuntimeException ignored) {
            return new ItemStack(Items.PLAYER_HEAD);
        }
    }

    private static List<Text> ingredientLore(String name, IngredientInfo ingredient) {
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        int width = 190;
        List<Text> tooltip = ingredientLore(name, ingredient, width, font);
        int renderedWidth = tooltip.stream().mapToInt(font::getWidth).max().orElse(width);
        return renderedWidth > width ? ingredientLore(name, ingredient, renderedWidth, font) : tooltip;
    }

    private static List<Text> ingredientLore(String name, IngredientInfo ingredient, int width, TextRenderer font) {
        List<Text> tooltip = new ArrayList<>();
        tooltip.add(ingredientNameLine(name));
        tooltip.add(ingredientTypeLine(ingredient.tier()));
        tooltip.add(Text.empty());
        tooltip.add(space(2)
                .append(text(Integer.toString(ingredient.level()), "offset/wynncraft_quad/12", INGREDIENT_ACCENT))
                .append(text(" Crafting Level", "language/wynncraft", 0xFFFFFFFF)));
        tooltip.add(space(2).append(text("Can be used in recipes for", "language/wynncraft", 0xFFAAAAAA)));
        for (int index = 0; index < ingredient.professions().size(); index += 2) {
            Text left = profession(ingredient.professions().get(index).name());
            Text right = index + 1 < ingredient.professions().size()
                    ? profession(ingredient.professions().get(index + 1).name()) : Text.empty();
            tooltip.add(space(2).append(columns(left, right, width - 2, font)));
        }
        tooltip.add(centeredPadded(ingredientDivider(), width, font));

        List<StatLine> modifiers = modifierLines(ingredient);
        List<StatLine> identifications = identificationLines(ingredient);
        addStats(tooltip, modifiers, width, font);
        if (!modifiers.isEmpty() && !identifications.isEmpty()) tooltip.add(Text.empty());
        addStats(tooltip, identifications, width, font);

        boolean hasEffectiveness = ingredient.positionModifiers().values().stream().anyMatch(value -> value != 0);
        if (hasEffectiveness) {
            addEffectiveness(tooltip, ingredient.positionModifiers(), width, font,
                    !modifiers.isEmpty() || !identifications.isEmpty());
        }
        return tooltip;
    }

    private static Text hiddenItemName(String name) {
        return Text.empty().append(space(-4096))
                .append(Text.literal(name).fillStyle(Style.EMPTY.withColor(0xFF20AA20).withItalic(false))
                        .append(space(-4096)))
                .styled(style -> style.withItalic(false));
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

    private static void addStats(List<Text> tooltip, List<StatLine> rows, int width, TextRenderer font) {
        for (StatLine row : rows) {
            tooltip.add(aligned(text(row.label().replaceFirst(" %$", ""), "language/wynncraft", 0xFFFFFFFF),
                    identificationValue(row.value(), row.beneficial()), width, font));
        }
    }

    private static void addEffectiveness(List<Text> tooltip, Map<IngredientPosition, Integer> modifiers,
                                         int width, TextRenderer font, boolean separatedFromStats) {
        if (separatedFromStats) tooltip.add(centered(ingredientDivider(), width, font));
        tooltip.add(effectivenessBanner());
        tooltip.add(text("Grants an effectiveness multiplier", "language/wynncraft", 0xFFAAAAAA));
        tooltip.add(text("to nearby ingredients when used in", "language/wynncraft", 0xFFAAAAAA));
        tooltip.add(text("a Crafted Item recipe", "language/wynncraft", 0xFFAAAAAA));
        Text gridBackground = shadowText("\uF000", "tooltip/attribute/sprite", 0xFFFFFFFF);
        boolean expandedWidth = width > 190;
        int gridOffset = Math.max(0, (width - 190) / 2);
        tooltip.add(expandedWidth ? space(22 + gridOffset).append(gridBackground)
                : centered(gridBackground, width, font));
        for (int row = -2; row <= 2; row++) {
            List<Text> cells = new ArrayList<>();
            for (int column = -1; column <= 1; column++) {
                if (row == 0 && column == 0) {
                    cells.add(Text.empty());
                } else {
                    int value = effectiveness(modifiers, row, column);
                    int color = value > 0 ? 0xFFACFAC6 : value < 0 ? 0xFFFAACAC : 0xFFAAAAAA;
                    cells.add(shadowText(signed(value) + "%", "language/five", color));
                }
            }
            Text gridRow = effectivenessGridRow(cells, row == 0, font);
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

    private static Text ingredientNameLine(String name) {
        return shadowText("\uDAFF\uDFF0", "space", 0xFFFFFFFF)
                .append(text("\uE031", "tooltip/emblem/frame", 0xFFFFFFFF))
                .append(text("\uDAFF\uDFCF", "space", 0xFFFFFFFF))
                .append(text("\uE034", "tooltip/emblem/sprite", 0xFF00EB1C))
                .append(space(5))
                .append(text(name, "language/wynncraft", 0xFF20AA20));
    }

    private static Text ingredientTypeLine(int tier) {
        return space(38).append(ingredientStarBanner(tier)).append(space(1)).append(ingredientLabelBanner());
    }

    private static Text ingredientLabelBanner() {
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

    private static Text ingredientStarBanner(int tier) {
        int filled = Math.clamp(tier, 0, 3);
        MutableText line = Text.empty();
        if (filled > 0) line.append(starBanner(filled, ingredientStarColor(filled)));
        int empty = 3 - filled;
        if (empty > 0) {
            if (filled > 0) line.append(space(-3));
            line.append(starBanner(empty, 0xFF000000));
        }
        return line;
    }

    private static Text starBanner(int stars, int color) {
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

    private static Text effectivenessBanner() {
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

    private static Text profession(String profession) {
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

    private static Text columns(Text left, Text right, int width, TextRenderer font) {
        int columnWidth = width / 2;
        return Text.empty().append(left).append(space(Math.max(4, columnWidth - font.getWidth(left)))).append(right);
    }

    private static Text effectivenessGridRow(List<Text> cells, boolean centerRow, TextRenderer font) {
        int cellWidth = 36;
        MutableText line = Text.empty();
        for (int index = 0; index < cells.size(); index++) {
            Text cell = cells.get(index);
            if (centerRow && index == 1) {
                line.append(space(cellWidth));
                continue;
            }
            int remaining = Math.max(0, cellWidth - font.getWidth(cell));
            line.append(space(remaining / 2)).append(cell).append(space(remaining - remaining / 2));
        }
        return line;
    }

    private static Text ingredientDivider() {
        return shadowText("\uE000", "tooltip/divider", INGREDIENT_ACCENT);
    }

    private static Text identificationValue(String value, boolean beneficial) {
        int color = beneficial ? 0xFFACFAC6 : 0xFFFAACAC;
        int darkColor = beneficial ? 0xFF6D9E7E : 0xFFA87474;
        int separator = value.indexOf(" to ");
        if (separator < 0) return text(value, "language/wynncraft", color);
        return text(value.substring(0, separator), "language/wynncraft", color)
                .append(text(" to ", "language/wynncraft", darkColor))
                .append(text(value.substring(separator + 4), "language/wynncraft", color));
    }

    private static Text aligned(Text left, Text right, int width, TextRenderer font) {
        return Text.empty().append(left)
                .append(space(Math.max(0, width - font.getWidth(left) - font.getWidth(right)))).append(right);
    }

    private static MutableText centered(Text value, int width, TextRenderer font) {
        return space(Math.max(0, (width - font.getWidth(value)) / 2)).append(value);
    }

    private static MutableText centeredPadded(Text value, int width, TextRenderer font) {
        MutableText line = centered(value, width, font);
        return line.append(space(Math.max(0, width - font.getWidth(line))));
    }

    private static MutableText text(String value, String font, int color) {
        return Text.literal(value).fillStyle(Style.EMPTY
                .withFont(new StyleSpriteSource.Font(Identifier.ofVanilla(font)))
                .withColor(color).withItalic(false));
    }

    private static MutableText shadowText(String value, String font, int color) {
        return Text.literal(value).fillStyle(Style.EMPTY
                .withFont(new StyleSpriteSource.Font(Identifier.ofVanilla(font)))
                .withColor(color).withItalic(false).withShadowColor(0xFFFFFF));
    }

    private static MutableText space(int pixels) {
        return pixels == 0 ? Text.empty() : text(spacingGlyph(pixels), "space", 0xFFFFFFFF);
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
