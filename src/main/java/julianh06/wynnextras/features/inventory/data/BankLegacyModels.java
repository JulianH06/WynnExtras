package julianh06.wynnextras.features.inventory.data;

import julianh06.wynnextras.features.crafting.data.WynnDataService;
import julianh06.wynnextras.utils.ItemUtils;
import julianh06.wynnextras.wynncraft.item.WynncraftPowders;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Style;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

final class BankLegacyModels {
    private static final Pattern FORMATTING = Pattern.compile("§.|[\\p{Co}\\p{Cn}]");
    private static final Identifier CRAFTED = Identifier.ofVanilla("crafted");
    private static final String ROOT = "item/wynn/";
    private final List<Map<Float, String>> history;
    private final Map<String, String> catalog;

    BankLegacyModels(List<Map<Float, String>> history, WynnDataService.WynnDataSnapshot snapshot) {
        this.history = history;
        this.catalog = snapshot == null ? Map.of() : catalog(snapshot);
    }

    // The local API cache can predate the active pack. Match its IDs against named material models first.
    private Map<String, String> catalog(WynnDataService.WynnDataSnapshot snapshot) {
        Map<Float, String> materials = new HashMap<>();
        for (var item : snapshot.items()) {
            var icon = item.icon();
            if (icon.model().startsWith("profession.")) {
                materials.put((float) icon.customModelData(), icon.model().substring("profession.".length()));
            }
        }
        List<Map<Float, String>> matches = new ArrayList<>();
        int best = 0;
        for (var table : history) {
            int score = 0;
            for (var entry : materials.entrySet()) {
                String path = table.get(entry.getKey());
                if (path == null) continue;
                String material = path.substring(path.lastIndexOf('/') + 1).replace("_", "");
                if (material.equalsIgnoreCase(entry.getValue())) score++;
            }
            if (score > best) {
                best = score;
                matches.clear();
            }
            if (score == best) matches.add(table);
        }
        if (best <= materials.size() / 2) return Map.of();

        Map<String, String> names = new HashMap<>();
        for (var item : snapshot.items()) {
            var icon = item.icon();
            if (!icon.id().equals("minecraft:potion") || icon.customModelData() <= 0) continue;
            for (var table : matches) {
                String path = table.getOrDefault((float) icon.customModelData(), "");
                names.merge(item.displayName(), path, BankLegacyModels::agree);
            }
        }
        return names;
    }

    static String agree(String a, String b) {
        return a.equals(b) ? a : "";
    }

    static String name(ItemStack stack) {
        return FORMATTING.matcher(stack.getName().getString()).replaceAll("").strip();
    }

    static String key(ItemStack stack, String name) {
        Identifier style = stack.get(DataComponentTypes.TOOLTIP_STYLE);
        int color = stack.getName().visit((part, text) -> {
            if (part.getColor() == null || text.isBlank()) return Optional.<Integer>empty();
            return Optional.of(part.getColor().getRgb());
        }, Style.EMPTY).orElse(-1);
        return stack.getItem() + "|" + stack.get(DataComponentTypes.ITEM_MODEL) + "|" + style + "|" + color + "|" + name;
    }

    private record Unresolved(int slot, float id, Set<String> candidates) {}

    void resolve(List<ItemStack> stacks, String[] paths, Map<String, String> learned, Map<String, String> observed) {
        List<Unresolved> pending = new ArrayList<>();
        Map<Float, String> crafted = new HashMap<>();
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            if (stack == null || stack.isEmpty() || !BankItemModels.POTION.equals(stack.get(DataComponentTypes.ITEM_MODEL))) continue;
            Float id = ItemUtils.getFirsCustomModelDataFloat(stack);
            if (id == null) continue;
            String name = name(stack);
            if (name.isBlank()) continue;
            boolean isCrafted = CRAFTED.equals(stack.get(DataComponentTypes.TOOLTIP_STYLE));
            String key = key(stack, name);
            String known = learned.get(key);
            observed.put(key, known);
            if (known == null) known = identify(stack, name);
            if (known != null) {
                if (known.isEmpty()) continue;
                paths[i] = known;
            } else {
                Set<String> choices = candidates(stack, id);
                if (choices.size() == 1) paths[i] = choices.iterator().next();
                else if (!choices.isEmpty() && isCrafted) pending.add(new Unresolved(i, id, choices));
            }
            if (paths[i] != null && isCrafted) {
                crafted.merge(id, paths[i], BankLegacyModels::agree);
            }
        }
        // Materials and crafted items on one page can come from different packs.
        // Only use other crafted items to break ties between plausible models.
        if (pending.isEmpty() || crafted.isEmpty()) return;
        var plausible = history.stream().filter(table -> crafted.entrySet().stream()
                .allMatch(e -> e.getValue().equals(table.get(e.getKey())))).toList();
        if (plausible.size() != 1) return;
        for (var item : pending) {
            String path = plausible.getFirst().get(item.id);
            if (item.candidates.contains(path)) paths[item.slot] = path;
        }
    }

    private String identify(ItemStack stack, String name) {
        var style = stack.get(DataComponentTypes.TOOLTIP_STYLE);
        if (style != null && (style.getPath().equals("crafted") || style.getPath().equals("mount"))) return null;
        String model = catalog.get(name);
        if (model != null) return model;
        if (name.equals("Ability Shard")) return ROOT + "player/ability_shard";
        if (name.endsWith(" Rune")) return ROOT + "rune/" + name.split(" ")[0].toLowerCase(Locale.ROOT);
        if (name.endsWith(" Ward")) return ROOT + "ward/" + name.split(" ")[0].toLowerCase(Locale.ROOT);
        if (name.endsWith("Teleportation Scroll") || name.contains("Teleportation Scroll [")) {
            return ROOT + "scroll/scroll_teleport";
        }
        if (name.contains(" Powder ")) {
            var powder = WynncraftPowders.fromName(name);
            if (powder != null) {
                String element = name.substring(0, name.indexOf(' ')).toLowerCase(Locale.ROOT);
                int tier = powder.tier();
                int index = tier <= 3 ? tier : tier - 3;
                return ROOT + "powder/" + (tier <= 3 ? "small_" : "large_") + element + (index == 1 ? "" : "#" + index);
            }
        }
        if (name.endsWith(" Key") || name.contains(" Crafter Bag")) {
            String path = name.endsWith(" Key")
                    ? ROOT + (name.startsWith("Broken ") ? "dungeon/key_broken" : "dungeon/key")
                    : ROOT + "pouch/crafter_" + name.split(" ")[0].toLowerCase(Locale.ROOT);
            Float id = ItemUtils.getFirsCustomModelDataFloat(stack);
            if (history.stream().anyMatch(table -> path.equals(table.get(id)))) return path;
        }
        return null;
    }

    private Set<String> candidates(ItemStack stack, float id) {
        Identifier style = stack.get(DataComponentTypes.TOOLTIP_STYLE);
        if (style == null) return Set.of();
        String kind = style.getPath();
        if (kind.equals("crafted")) kind = craftedType(stack);
        String prefix = switch (kind) {
            case "scroll" -> "economy/woodcutting/scroll_";
            case "food" -> "economy/meals/";
            case "potion" -> "potion/";
            case "mount" -> "mount/";
            case "ring", "bracelet", "necklace" -> "accessory/" + kind + "/";
            case "bow", "dagger", "wand", "spear", "relik" -> "weapon/";
            default -> null;
        };
        if (prefix == null) return Set.of();
        Set<String> paths = new HashSet<>();
        for (var table : history) {
            String path = table.get(id);
            if (path == null || !path.startsWith(ROOT + prefix)) continue;
            if (prefix.equals("weapon/") && !path.contains("/" + kind + "_")) continue;
            paths.add(path);
        }
        return paths;
    }

    private static String craftedType(ItemStack stack) {
        var lore = stack.getOrDefault(DataComponentTypes.LORE, LoreComponent.DEFAULT).lines();
        if (lore.size() < 2) return "";
        // The second lore line spells out the type with the Wynncraft banner font.
        StringBuilder label = new StringBuilder();
        for (char c : lore.get(1).getString().toCharArray()) {
            if (c >= 0xE000 && c <= 0xE019) label.append((char) ('a' + c - 0xE000));
        }
        if (label.toString().startsWith("crafted")) return label.substring("crafted".length());
        return lore.stream().anyMatch(line -> line.getString().contains("Area of Effect")) ? "scroll" : "";
    }
}
