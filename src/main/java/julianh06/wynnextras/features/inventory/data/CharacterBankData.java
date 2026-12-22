package julianh06.wynnextras.features.inventory.data;

import julianh06.wynnextras.features.inventory.BankOverlay;
import julianh06.wynnextras.features.crafting.IngredientItemStackFactory;
import julianh06.wynnextras.features.crafting.data.WynnDataService;
import julianh06.wynnextras.features.crafting.model.IngredientInfo;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CharacterBankData extends BankData {
    public static final CharacterBankData INSTANCE = new CharacterBankData();
    private static final Pattern FORMATTING_CODE = Pattern.compile("§(?:#[0-9a-fA-F]{8}|[0-9a-fk-orA-FK-OR])");
    private static final Pattern POUCH_ENTRY = Pattern.compile("^([\\d,]+)\\s+x\\s+(.+)$");

    private record PouchView(List<String> lines, WynnDataService.WynnDataSnapshot data, List<ItemStack> contents) {}
    private transient PouchView pouchView;

    public void clearPouchView() {
        pouchView = null;
    }

    @Override
    public void save() {
        if (!BankOverlay.hasValidCurrentCharacterId()) return;
        super.save();
    }

    @Override
    public void saveAsyncDebounced() {
        if (!BankOverlay.hasValidCurrentCharacterId()) return;
        super.saveAsyncDebounced();
    }

    @Override
    public void load() {
        if (!BankOverlay.hasValidCurrentCharacterId()) return;
        clearPouchView();
        super.load();
        updateIngredientPouchSnapshot(getPlayerInventory());
    }

    @Override
    public Path getConfigPath() {
        return getConfigPath(BankOverlay.currentCharacterID);
    }

    public static void saveLastHeldWeaponAsync(String characterId, ItemStack weapon) {
        if (!isValidCharacterId(characterId) || MinecraftClient.getInstance().player == null) {
            return;
        }
        if (!characterId.equals(BankOverlay.currentCharacterID)) return;

        INSTANCE.setLastHeldWeapon(weapon);
        INSTANCE.saveAsyncDebounced();
    }

    public boolean updateIngredientPouchSnapshot(List<ItemStack> inventory) {
        ItemStack pouch = findIngredientPouch(inventory);
        if (pouch == null) return false;

        List<ItemStack> contents = parseIngredientPouch(pouch);
        if (contents == null) return false;
        if (sameStacks(getIngredientPouch(), contents) && hasIngredientPouchSnapshot()) return false;
        setIngredientPouchSnapshot(contents);
        return true;
    }

    public static boolean containsIngredientPouch(List<ItemStack> inventory) {
        return findIngredientPouch(inventory) != null;
    }

    private static ItemStack findIngredientPouch(List<ItemStack> inventory) {
        if (inventory == null) return null;
        for (ItemStack stack : inventory) {
            if (stack == null || stack.isEmpty()) continue;
            String name = clean(stack.getName().getString());
            if ("Ingredient Pouch".equals(name) || name.endsWith("'s Pouch")) return stack;
        }
        return null;
    }

    private List<ItemStack> parseIngredientPouch(ItemStack pouch) {
        LoreComponent lore = pouch.get(DataComponentTypes.LORE);
        if (lore == null) return null;

        List<String> lines = lore.lines().stream().map(Text::getString).toList();
        var data = WynnDataService.getInstance().snapshot();
        if (pouchView != null && pouchView.data == data && pouchView.lines.equals(lines)) {
            return pouchView.contents;
        }

        List<ItemStack> contents = new ArrayList<>();
        boolean explicitlyEmpty = false;
        for (String line : lines) {
            String cleanLine = clean(line);
            if (cleanLine.toLowerCase(java.util.Locale.ROOT).contains("pouch is empty")) {
                explicitlyEmpty = true;
            }
            Matcher matcher = POUCH_ENTRY.matcher(cleanLine);
            if (!matcher.matches()) continue;

            int amount;
            try {
                amount = Integer.parseInt(matcher.group(1).replace(",", ""));
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (amount <= 0) continue;

            String name = matcher.group(2).trim();
            IngredientInfo info = WynnDataService.getInstance().getIngredient(name);
            ItemStack ingredient = IngredientItemStackFactory.create(name, info);
            ingredient.setCount(amount);
            contents.add(ingredient);
        }
        if (contents.isEmpty() && !explicitlyEmpty) return null;
        pouchView = new PouchView(lines, data, contents);
        return contents;
    }

    private static String clean(String text) {
        return text == null ? "" : FORMATTING_CODE.matcher(text).replaceAll("").trim();
    }

    private static boolean sameStacks(List<ItemStack> left, List<ItemStack> right) {
        if (left.size() != right.size()) return false;
        for (int i = 0; i < left.size(); i++) {
            ItemStack a = left.get(i);
            ItemStack b = right.get(i);
            if (a.getCount() != b.getCount() || !ItemStack.areItemsAndComponentsEqual(a, b)) return false;
        }
        return true;
    }

    private static Path getConfigPath(String characterId) {
        return FabricLoader.getInstance().getConfigDir().resolve("wynnextras/" + MinecraftClient.getInstance().player.getUuid().toString() + "/characterbank_" + characterId +  ".json");
    }

    private static boolean isValidCharacterId(String characterId) {
        return characterId != null && !characterId.isBlank() && !"null".equalsIgnoreCase(characterId);
    }
}
