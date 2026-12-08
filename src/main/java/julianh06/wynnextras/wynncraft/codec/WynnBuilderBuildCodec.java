package julianh06.wynnextras.wynncraft.codec;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.EnumMap;

/** Shared structural decoder for modern full-build links. */
public final class WynnBuilderBuildCodec {
    private static final int VECTOR_FLAG = 12;
    private static final int VERSION_BITS = 10;
    private static final int CUSTOM_LENGTH_BITS = 12;
    private static final int MIN_BUILD_HASH_LENGTH = 26;

    private WynnBuilderBuildCodec() {}

    public static String encode(WynnBuilderBuild build) {
        return encode(build, WynnBuilderEncodingProfile.V12);
    }

    public static String encode(WynnBuilderBuild build, WynnBuilderEncodingProfile profile) {
        validateProfile(profile);
        WynnBuilderBitVector bits = new WynnBuilderBitVector()
                .append(VECTOR_FLAG, 6).append(build.dataVersionIndex(), VERSION_BITS);
        for (var slot : WynnBuilderBuild.EquipmentSlot.values()) {
            WynnBuilderBuild.Equipment piece = build.equipment().getOrDefault(
                    slot, new WynnBuilderBuild.Equipment.None());
            if (piece instanceof WynnBuilderBuild.Equipment.None) {
                bits.append(profile.normalKind(), profile.equipmentKindBits()).append(0, profile.itemIdBits());
            } else if (piece instanceof WynnBuilderBuild.Equipment.Normal normal) {
                bits.append(profile.normalKind(), profile.equipmentKindBits())
                        .append(normal.itemId() + 1, profile.itemIdBits());
            } else if (piece instanceof WynnBuilderBuild.Equipment.Crafted crafted) {
                String encoded = WynnBuilderCraftCodec.encode(crafted.craft(), slot == WynnBuilderBuild.EquipmentSlot.WEAPON);
                bits.append(profile.craftedKind(), profile.equipmentKindBits())
                        .appendBase64(encoded, encoded.length() * 6);
            } else if (piece instanceof WynnBuilderBuild.Equipment.Custom custom) {
                int characters = (custom.payload().bitLength() + 5) / 6;
                bits.append(profile.customKind(), profile.equipmentKindBits()).append(characters, CUSTOM_LENGTH_BITS)
                        .appendBase64(custom.payload().base64(), characters * 6);
            }
            if (slot.powderable()) appendPowders(bits, build.powders().getOrDefault(slot, List.of()), profile);
        }
        boolean hasTomes = build.tomeIds().stream().anyMatch(java.util.Objects::nonNull);
        bits.appendBit(hasTomes);
        if (hasTomes) {
            for (int i = 0; i < profile.tomeCount(); i++) {
                Integer id = i < build.tomeIds().size() ? build.tomeIds().get(i) : null;
                bits.appendBit(id != null);
                if (id != null) bits.append(id, profile.tomeIdBits());
            }
        }
        Integer[] assigned = build.assignedSkillPoints();
        boolean automatic = java.util.Arrays.stream(assigned).allMatch(java.util.Objects::isNull);
        bits.appendBit(automatic);
        if (!automatic) {
            for (Integer value : assigned) {
                bits.appendBit(value != null);
                if (value != null) bits.append(value, profile.skillBits());
            }
        }
        bits.appendBit(build.level() != profile.maxLevel());
        if (build.level() != profile.maxLevel()) bits.append(build.level(), profile.levelBits());
        boolean hasAspects = build.aspects().stream().anyMatch(java.util.Objects::nonNull);
        bits.appendBit(hasAspects);
        if (hasAspects) {
            for (int i = 0; i < profile.aspectCount(); i++) {
                WynnBuilderBuild.Aspect aspect = i < build.aspects().size() ? build.aspects().get(i) : null;
                bits.appendBit(aspect != null);
                if (aspect != null) bits.append(aspect.id(), profile.aspectIdBits())
                        .append(aspect.tier() - 1, profile.aspectTierBits());
            }
        }
        bits.appendBase64(build.abilityTree().base64(), build.abilityTree().bitLength());
        return bits.toBase64();
    }

    public static boolean isBuildHash(String payload) {
        String hash = WynnBuilderEncoding.hash(payload);
        return hash.length() >= MIN_BUILD_HASH_LENGTH && !hash.startsWith("CR-")
                && WynnBuilderEncoding.isValid(hash)
                && WynnBuilderEncoding.value(hash.charAt(0)) == VECTOR_FLAG;
    }

    public static int dataVersionIndex(String payload) {
        WynnBuilderBitCursor cursor = cursor(payload);
        cursor.read(6);
        return cursor.read(VERSION_BITS);
    }

    public static List<WynnBuilderCraft> craftedItems(
            String payload, IntFunction<Boolean> weaponRecipeLookup
    ) {
        return craftedItems(payload, weaponRecipeLookup, WynnBuilderEncodingProfile.V12);
    }

    public static List<WynnBuilderCraft> craftedItems(
            String payload, IntFunction<Boolean> weaponRecipeLookup, WynnBuilderEncodingProfile profile
    ) {
        validateProfile(profile);
        WynnBuilderBitCursor cursor = cursor(payload);
        if (cursor.read(6) != VECTOR_FLAG) return List.of();
        cursor.read(VERSION_BITS);
        List<WynnBuilderCraft> crafts = new ArrayList<>();
        for (int slot = 0; slot < profile.equipmentCount(); slot++) {
            int kind = cursor.read(profile.equipmentKindBits());
            if (kind == profile.normalKind()) {
                cursor.skip(profile.itemIdBits());
            } else if (kind == profile.craftedKind()) {
                    int start = cursor.bitIndex();
                    WynnBuilderCraft craft = WynnBuilderCraftCodec.decodeEmbedded(cursor, true);
                    if (craft == null) throw new IllegalArgumentException("Unsupported embedded WynnBuilder craft");
                    Boolean weapon = weaponRecipeLookup.apply(craft.recipeId());
                    if (weapon == null) throw new IllegalArgumentException("Unknown WynnBuilder recipe ID: " + craft.recipeId());
                    craft = WynnBuilderCraftCodec.finishEmbedded(cursor, start, craft, weapon);
                    crafts.add(craft);
            } else if (kind == profile.customKind()) {
                cursor.skip(cursor.read(CUSTOM_LENGTH_BITS) * 6);
            } else {
                throw new IllegalArgumentException("Unknown WynnBuilder equipment kind: " + kind);
            }
            if (powderable(slot) && cursor.read(1) == 1) skipPowders(cursor, profile);
        }
        return List.copyOf(crafts);
    }

    /** Decodes the current V12 layout into a typed build without resolving numeric item IDs. */
    public static WynnBuilderBuild decode(String payload, IntFunction<Boolean> weaponRecipeLookup) {
        return decode(payload, weaponRecipeLookup, WynnBuilderEncodingProfile.V12);
    }

    public static WynnBuilderBuild decode(
            String payload, IntFunction<Boolean> weaponRecipeLookup, WynnBuilderEncodingProfile profile
    ) {
        return decode(payload, weaponRecipeLookup, profile, null);
    }

    public static WynnBuilderBuild decode(
            String payload,
            IntFunction<Boolean> weaponRecipeLookup,
            WynnBuilderEncodingProfile profile,
            int abilityTreeBitLength
    ) {
        return decode(payload, weaponRecipeLookup, profile, Integer.valueOf(abilityTreeBitLength));
    }

    private static WynnBuilderBuild decode(
            String payload,
            IntFunction<Boolean> weaponRecipeLookup,
            WynnBuilderEncodingProfile profile,
            Integer abilityTreeBitLength
    ) {
        validateProfile(profile);
        WynnBuilderBitCursor cursor = cursor(payload);
        cursor.read(6);
        int version = cursor.read(VERSION_BITS);
        Map<WynnBuilderBuild.EquipmentSlot, WynnBuilderBuild.Equipment> equipment =
                new EnumMap<>(WynnBuilderBuild.EquipmentSlot.class);
        Map<WynnBuilderBuild.EquipmentSlot, List<WynnBuilderBuild.Powder>> powders =
                new EnumMap<>(WynnBuilderBuild.EquipmentSlot.class);
        for (var slot : WynnBuilderBuild.EquipmentSlot.values()) {
            int kind = cursor.read(profile.equipmentKindBits());
            WynnBuilderBuild.Equipment piece;
            if (kind == profile.normalKind()) {
                int id = cursor.read(profile.itemIdBits());
                piece = id == 0 ? new WynnBuilderBuild.Equipment.None()
                        : new WynnBuilderBuild.Equipment.Normal(id - 1);
            } else if (kind == profile.craftedKind()) {
                    int start = cursor.bitIndex();
                    WynnBuilderCraft craft = WynnBuilderCraftCodec.decodeEmbedded(cursor, true);
                    if (craft == null) throw new IllegalArgumentException("Unsupported embedded WynnBuilder craft");
                    Boolean weapon = weaponRecipeLookup.apply(craft.recipeId());
                    if (weapon == null) throw new IllegalArgumentException("Unknown WynnBuilder recipe ID: " + craft.recipeId());
                    craft = WynnBuilderCraftCodec.finishEmbedded(cursor, start, craft, weapon);
                    piece = new WynnBuilderBuild.Equipment.Crafted(craft);
            } else if (kind == profile.customKind()) {
                int bitLength = cursor.read(CUSTOM_LENGTH_BITS) * 6;
                piece = new WynnBuilderBuild.Equipment.Custom(readPayload(cursor, bitLength));
            } else {
                throw new IllegalArgumentException("Unknown WynnBuilder equipment kind: " + kind);
            }
            equipment.put(slot, piece);
            powders.put(slot, slot.powderable() && cursor.read(1) == 1
                    ? readPowders(cursor, profile) : List.of());
        }

        List<Integer> tomes = new ArrayList<>(java.util.Collections.nCopies(profile.tomeCount(), null));
        if (cursor.read(1) == 1) {
            for (int i = 0; i < tomes.size(); i++) {
                if (cursor.read(1) == 1) tomes.set(i, cursor.read(profile.tomeIdBits()));
            }
        }
        Integer[] skills = new Integer[profile.skillCount()];
        if (cursor.read(1) == 0) {
            for (int i = 0; i < skills.length; i++) {
                if (cursor.read(1) == 1) skills[i] = cursor.readSigned(profile.skillBits());
            }
        }
        int level = cursor.read(1) == 0 ? profile.maxLevel() : cursor.read(profile.levelBits());
        List<WynnBuilderBuild.Aspect> aspects = new ArrayList<>(
                java.util.Collections.nCopies(profile.aspectCount(), null));
        if (cursor.read(1) == 1) {
            for (int i = 0; i < aspects.size(); i++) {
                if (cursor.read(1) == 1) aspects.set(i, new WynnBuilderBuild.Aspect(
                        cursor.read(profile.aspectIdBits()), cursor.read(profile.aspectTierBits()) + 1));
            }
        }
        int remaining = cursor.remaining();
        int treeBits = abilityTreeBitLength == null ? remaining : abilityTreeBitLength;
        if (treeBits < 0 || treeBits > remaining || remaining - treeBits > 5) {
            throw new IllegalArgumentException("Invalid ability tree bit length");
        }
        WynnBuilderBuild.BitPayload tree = readPayload(cursor, treeBits);
        while (cursor.remaining() > 0) {
            if (cursor.read(1) != 0) {
                throw new IllegalArgumentException("Ability tree is followed by non-zero padding");
            }
        }
        return new WynnBuilderBuild(version, equipment, powders, tomes, skills, level, aspects, tree);
    }

    private static WynnBuilderBitCursor cursor(String payload) {
        String hash = WynnBuilderEncoding.hash(payload);
        if (!isBuildHash(hash)) throw new IllegalArgumentException("Not a modern WynnBuilder build link");
        return new WynnBuilderBitCursor(hash);
    }

    private static void skipPowders(WynnBuilderBitCursor cursor, WynnBuilderEncodingProfile profile) {
        cursor.skip(profile.powderIdBits());
        for (int guard = 0; guard < 512; guard++) {
            if (cursor.read(1) == 0) continue;
            if (cursor.read(1) == 0) { cursor.skip(profile.powderWrapperBits()); continue; }
            if (cursor.read(1) == 0) { cursor.skip(profile.powderIdBits()); continue; }
            return;
        }
        throw new IllegalArgumentException("Powder data did not terminate");
    }

    private static void appendPowders(
            WynnBuilderBitVector bits, List<WynnBuilderBuild.Powder> powders,
            WynnBuilderEncodingProfile profile
    ) {
        bits.appendBit(!powders.isEmpty());
        if (powders.isEmpty()) return;
        WynnBuilderBuild.Powder previous = powders.getFirst();
        bits.append(powderCode(previous, profile), profile.powderIdBits());
        for (int i = 1; i < powders.size(); i++) {
            WynnBuilderBuild.Powder powder = powders.get(i);
            if (powder.equals(previous)) {
                bits.appendBit(false);
            } else if (powder.tier() == previous.tier()) {
                int delta = Math.floorMod(powder.element() - previous.element() - 1, profile.powderElements());
                if (delta < 1 << profile.powderWrapperBits()) {
                    bits.appendBit(true).appendBit(false).append(delta, profile.powderWrapperBits());
                } else {
                    bits.append(3, 2).appendBit(false)
                            .append(powderCode(powder, profile), profile.powderIdBits());
                }
            } else {
                bits.append(3, 2).appendBit(false)
                        .append(powderCode(powder, profile), profile.powderIdBits());
            }
            previous = powder;
        }
        bits.append(7, 3);
    }

    private static int powderCode(WynnBuilderBuild.Powder powder, WynnBuilderEncodingProfile profile) {
        if (powder.element() < 0 || powder.element() >= profile.powderElements()
                || powder.tier() < 1 || powder.tier() > profile.powderTiers()) {
            throw new IllegalArgumentException("Invalid powder");
        }
        return powder.element() * profile.powderTiers() + powder.tier() - 1;
    }

    private static List<WynnBuilderBuild.Powder> readPowders(
            WynnBuilderBitCursor cursor, WynnBuilderEncodingProfile profile
    ) {
        List<WynnBuilderBuild.Powder> result = new ArrayList<>();
        WynnBuilderBuild.Powder previous = powder(cursor.read(profile.powderIdBits()), profile);
        result.add(previous);
        for (int guard = 0; guard < 512; guard++) {
            if (cursor.read(1) == 0) {
                result.add(previous);
            } else if (cursor.read(1) == 0) {
                int element = (previous.element() + cursor.read(profile.powderWrapperBits()) + 1)
                        % profile.powderElements();
                previous = new WynnBuilderBuild.Powder(element, previous.tier());
                result.add(previous);
            } else if (cursor.read(1) == 0) {
                previous = powder(cursor.read(profile.powderIdBits()), profile);
                result.add(previous);
            } else {
                return List.copyOf(result);
            }
        }
        throw new IllegalArgumentException("Powder data did not terminate");
    }

    private static WynnBuilderBuild.Powder powder(int encoded, WynnBuilderEncodingProfile profile) {
        int element = encoded / profile.powderTiers();
        if (element >= profile.powderElements()) throw new IllegalArgumentException("Invalid WynnBuilder powder ID");
        return new WynnBuilderBuild.Powder(element, encoded % profile.powderTiers() + 1);
    }

    private static WynnBuilderBuild.BitPayload readPayload(WynnBuilderBitCursor cursor, int length) {
        WynnBuilderBitVector bits = new WynnBuilderBitVector();
        for (int i = 0; i < length; i++) bits.appendBit(cursor.readBit());
        return new WynnBuilderBuild.BitPayload(bits.toBase64(), length);
    }

    private static boolean powderable(int slot) {
        return slot < 4 || slot == 8;
    }

    private static void validateProfile(WynnBuilderEncodingProfile profile) {
        if (profile.equipmentCount() != WynnBuilderBuild.EquipmentSlot.values().length
                || profile.skillCount() != 5) {
            throw new IllegalArgumentException("Unsupported WynnBuilder build structure");
        }
    }
}
