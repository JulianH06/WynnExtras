package julianh06.wynnextras.wynncraft.codec;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Data-version-specific widths and flags published by WynnBuilder. */
public record WynnBuilderEncodingProfile(
        int normalKind,
        int craftedKind,
        int customKind,
        int equipmentKindBits,
        int equipmentCount,
        int itemIdBits,
        int powderElements,
        int powderTiers,
        int powderWrapperBits,
        int powderIdBits,
        int tomeCount,
        int tomeIdBits,
        int aspectCount,
        int aspectIdBits,
        int aspectTierBits,
        int skillCount,
        int skillBits,
        int maxLevel,
        int levelBits
) {
    public static final WynnBuilderEncodingProfile V12 = new WynnBuilderEncodingProfile(
            0, 1, 2, 2, 9, 13, 5, 7, 2, 6, 14, 8, 5, 5, 2, 5, 12, 121, 7);

    public WynnBuilderEncodingProfile {
        positive(equipmentKindBits, "equipment kind width");
        positive(equipmentCount, "equipment count");
        positive(itemIdBits, "item ID width");
        positive(powderElements, "powder elements");
        positive(powderTiers, "powder tiers");
        positive(powderWrapperBits, "powder wrapper width");
        positive(powderIdBits, "powder ID width");
        positive(tomeCount, "tome count");
        positive(tomeIdBits, "tome ID width");
        positive(aspectCount, "aspect count");
        positive(aspectIdBits, "aspect ID width");
        positive(aspectTierBits, "aspect tier width");
        positive(skillCount, "skill count");
        positive(skillBits, "skill width");
        positive(maxLevel, "maximum level");
        positive(levelBits, "level width");
    }

    public static WynnBuilderEncodingProfile parse(JsonElement root) {
        if (root == null || !root.isJsonObject()) {
            throw new IllegalArgumentException("Missing WynnBuilder encoding constants");
        }
        JsonObject values = root.getAsJsonObject();
        JsonObject kinds = object(values, "EQUIPMENT_KIND");
        JsonElement powderElements = values.get("POWDER_ELEMENTS");
        return new WynnBuilderEncodingProfile(
                integer(kinds, "NORMAL"),
                integer(kinds, "CRAFTED"),
                integer(kinds, "CUSTOM"),
                integer(kinds, "BITLEN"),
                integer(values, "EQUIPMENT_NUM"),
                integer(values, "ITEM_ID_BITLEN"),
                powderElements != null && powderElements.isJsonArray()
                        ? powderElements.getAsJsonArray().size() : 0,
                integer(values, "POWDER_TIERS"),
                integer(values, "POWDER_WRAPPER_BITLEN"),
                integer(values, "POWDER_ID_BITLEN"),
                integer(values, "TOME_NUM"),
                integer(values, "TOME_ID_BITLEN"),
                integer(values, "NUM_ASPECTS"),
                integer(values, "ASPECT_ID_BITLEN"),
                integer(values, "ASPECT_TIER_BITLEN"),
                integer(values, "SP_TYPES"),
                integer(values, "MAX_SP_BITLEN"),
                integer(values, "MAX_LEVEL"),
                integer(values, "LEVEL_BITLEN"));
    }

    private static JsonObject object(JsonObject source, String key) {
        JsonElement value = source.get(key);
        if (value == null || !value.isJsonObject()) {
            throw new IllegalArgumentException("Missing WynnBuilder encoding constant " + key);
        }
        return value.getAsJsonObject();
    }

    private static int integer(JsonObject source, String key) {
        JsonElement value = source.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Missing WynnBuilder encoding constant " + key);
        }
        return value.getAsInt();
    }

    private static void positive(int value, String name) {
        if (value <= 0 || value > 4096) throw new IllegalArgumentException("Invalid " + name);
    }
}
