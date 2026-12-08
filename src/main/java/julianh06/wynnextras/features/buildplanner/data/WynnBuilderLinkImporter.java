package julianh06.wynnextras.features.buildplanner.data;

import julianh06.wynnextras.wynncraft.state.CharacterClass;

import julianh06.wynnextras.features.buildplanner.config.SavedBuild;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderBuild;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderBuildCodec;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderEncoding;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderEncodingProfile;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderVersions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class WynnBuilderLinkImporter {
    private static final char[] POWDERS = {'e', 't', 'w', 'f', 'a'};
    private static final Pattern CLASS_HINT = Pattern.compile("[?&]we-class=([^&#\\s]+)");
    private static final Pattern TREE_BITS_HINT = Pattern.compile("[?&]we-tree-bits=([^&#\\s]+)");
    private static final Pattern METADATA_CHECK = Pattern.compile("[?&]we-check=([^&#\\s]+)");

    private WynnBuilderLinkImporter() {}

    public static Result importLink(String input) {
        LinkMetadata metadata = metadata(input);
        WynnBuilderItemIndex index = WynnBuilderItemIndex.getInstance();
        int versionIndex = WynnBuilderBuildCodec.dataVersionIndex(input);
        String version = WynnBuilderVersions.byIndex(versionIndex);
        if (version == null) {
            WynnBuilderDataFiles.refreshCompatibilityAndActivate(versionIndex);
            version = WynnBuilderVersions.byIndex(versionIndex);
        }
        if (version == null) {
            throw new IllegalArgumentException("This link uses a newer WynnBuilder data version");
        }
        WynnBuilderEncodingProfile profile = WynnBuilderEncodingProfile.parse(WynnBuilderDataFiles.read(
                version, WynnBuilderDataFiles.File.ENCODING_CONSTANTS));
        WynnBuilderBuild decoded = metadata.treeBitLength() == null
                ? WynnBuilderBuildCodec.decode(input, CraftedItemCodec::isWeaponRecipe, profile)
                : WynnBuilderBuildCodec.decode(
                        input, CraftedItemCodec::isWeaponRecipe, profile, metadata.treeBitLength());

        List<String> warnings = new ArrayList<>();
        Map<String, String> equipment = new LinkedHashMap<>();
        for (Map.Entry<WynnBuilderBuild.EquipmentSlot, WynnBuilderBuild.Equipment> entry
                : decoded.equipment().entrySet()) {
            String slot = entry.getKey().name();
            switch (entry.getValue()) {
                case WynnBuilderBuild.Equipment.None ignored -> { }
                case WynnBuilderBuild.Equipment.Normal normal -> {
                    String reference = index.name(version, normal.itemId());
                    WynnItem item = ItemDatabase.getInstance().getItem(reference);
                    if (item == null) {
                        warnings.add("Skipped unknown item ID " + normal.itemId() + " in " + readable(slot));
                    } else {
                        equipment.put(slot, item.reference());
                    }
                }
                case WynnBuilderBuild.Equipment.Crafted crafted -> {
                    try {
                        equipment.put(slot, CraftedItemCodec.encode(crafted.craft()));
                    } catch (IllegalArgumentException exception) {
                        warnings.add("Skipped crafted item in " + readable(slot) + ": " + exception.getMessage());
                    }
                }
                case WynnBuilderBuild.Equipment.Custom ignored ->
                        warnings.add("Skipped unsupported custom item in " + readable(slot));
            }
        }

        Map<String, String> powders = new LinkedHashMap<>();
        decoded.powders().forEach((slot, values) -> {
            StringBuilder code = new StringBuilder();
            for (WynnBuilderBuild.Powder powder : values) {
                if (powder.element() >= 0 && powder.element() < POWDERS.length
                        && powder.tier() >= 1 && powder.tier() <= 7) {
                    code.append(POWDERS[powder.element()]).append(powder.tier());
                } else {
                    warnings.add("Skipped invalid powder in " + readable(slot.name()));
                }
            }
            if (!code.isEmpty()) powders.put(slot.name(), code.toString());
        });

        WynnItem weapon = equipment.containsKey("WEAPON")
                ? ItemDatabase.getInstance().getItem(equipment.get("WEAPON")) : null;
        CharacterClass abilityClass = weapon == null
                ? metadata.abilityClass() : CharacterClass.fromWeaponSubtype(weapon.subType());
        if (weapon != null && metadata.abilityClass() != null && metadata.abilityClass() != abilityClass) {
            warnings.add("Ignored conflicting WEBuilder class metadata");
        }
        boolean hasClassData = decoded.aspects().stream().anyMatch(java.util.Objects::nonNull)
                || decoded.abilityTree().bitLength() > 0;
        if (weapon == null && abilityClass == null && hasClassData) {
            warnings.add("Skipped class-specific data because the link has no weapon or class metadata");
        }

        Map<String, SavedBuild.SavedTome> tomes = new LinkedHashMap<>();
        List<WynnTome> selectedTomes = new ArrayList<>();
        for (int i = 0; i < Math.min(WynnBuilderTomeSlots.size(), decoded.tomeIds().size()); i++) {
            Integer id = decoded.tomeIds().get(i);
            if (id == null) continue;
            WynnTome tome = TomeDatabase.getInstance().get(version, id);
            if (tome == null) warnings.add("Skipped unknown tome ID " + id);
            else {
                tomes.put(WynnBuilderTomeSlots.slot(i), new SavedBuild.SavedTome(tome.id(), tome.displayName()));
                selectedTomes.add(tome);
            }
        }

        Map<String, SavedBuild.SavedAspect> aspects = new LinkedHashMap<>();
        for (int i = 0; abilityClass != null && i < decoded.aspects().size(); i++) {
            WynnBuilderBuild.Aspect encoded = decoded.aspects().get(i);
            if (encoded == null) continue;
            WynnAspect aspect = AspectDatabase.getInstance().get(
                    version, abilityClass, encoded.id());
            if (aspect == null) warnings.add("Skipped unknown " + abilityClass.displayName() + " aspect ID " + encoded.id());
            else aspects.put("aspect" + (i + 1), new SavedBuild.SavedAspect(
                    aspect.id(), aspect.displayName(), Math.clamp(encoded.tier(), 1, aspect.tiers().size())));
        }

        Map<String, Set<String>> trees = new LinkedHashMap<>();
        if (abilityClass != null && decoded.abilityTree().bitLength() > 0) {
            AbilityTreeDefinition definition = AbilityTreeDatabase.getInstance().getCachedOrLoadAsync(abilityClass);
            if (definition == null) {
                warnings.add("Ability tree is loading; paste the link again to import it");
            } else {
                try {
                    WynnBuilderTreeCodec.DecodeResult tree = WynnBuilderTreeCodec.decodeBuildPayloadBestEffort(
                            definition, decoded.abilityTree().base64(), decoded.abilityTree().bitLength(), version);
                    trees.put(abilityClass.apiName(), new LinkedHashSet<>(tree.selected()));
                    if (!tree.skippedAbilities().isEmpty()) {
                        warnings.add("Skipped incompatible abilities: "
                                + String.join(", ", tree.skippedAbilities()));
                    }
                } catch (IllegalArgumentException exception) {
                    warnings.add("Skipped ability tree: " + exception.getMessage());
                }
            }
        }

        List<BuildCalculator.EquippedItem> equippedItems = new ArrayList<>();
        decoded.equipment().keySet().forEach(slot -> {
            String reference = equipment.get(slot.name());
            if (reference == null) return;
            WynnItem item = ItemDatabase.getInstance().getItem(reference);
            if (item != null) equippedItems.add(new BuildCalculator.EquippedItem(
                    item, powders.getOrDefault(slot.name(), ""), slot == WynnBuilderBuild.EquipmentSlot.WEAPON));
        });
        BuildCalculator.SkillPointPlan automatic = BuildCalculator.optimizeSkillPoints(
                decoded.level(), equippedItems, selectedTomes);
        int[] skills = automatic.assigned().clone();
        Integer[] encodedSkills = decoded.assignedSkillPoints();
        for (int i = 0; i < skills.length; i++) {
            if (encodedSkills[i] != null) skills[i] += encodedSkills[i] - automatic.finalSkills()[i];
        }
        CharacterClass buildClass = abilityClass == null ? CharacterClass.ARCHER : abilityClass;
        SavedBuild build = new SavedBuild("Imported Build", buildClass.apiName(), decoded.level(), equipment,
                powders, List.of(), skills, tomes, aspects, Map.of(), trees, 0);
        return new Result(version, build, List.copyOf(warnings));
    }

    private static LinkMetadata metadata(String input) {
        String source = input == null ? "" : input;
        Matcher checkMatcher = METADATA_CHECK.matcher(source);
        if (checkMatcher.find() && !checkMatcher.group(1).equals(
                Integer.toUnsignedString(WynnBuilderEncoding.hash(source).hashCode(), 36))) {
            return new LinkMetadata(null, null);
        }
        CharacterClass abilityClass = null;
        Matcher classMatcher = CLASS_HINT.matcher(source);
        if (classMatcher.find()) {
            for (CharacterClass candidate : CharacterClass.playableValues()) {
                if (candidate.apiName().equalsIgnoreCase(classMatcher.group(1))) {
                    abilityClass = candidate;
                    break;
                }
            }
            if (abilityClass == null) throw new IllegalArgumentException("Invalid WEBuilder class metadata");
        }
        Integer treeBitLength = null;
        Matcher treeMatcher = TREE_BITS_HINT.matcher(source);
        if (treeMatcher.find()) {
            try {
                treeBitLength = Integer.valueOf(treeMatcher.group(1));
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Invalid WEBuilder ability tree length", exception);
            }
        }
        return new LinkMetadata(abilityClass, treeBitLength);
    }

    private static String readable(String slot) {
        return slot.toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
    }

    public record Result(String dataVersion, SavedBuild build, List<String> warnings) {}
    private record LinkMetadata(CharacterClass abilityClass, Integer treeBitLength) {}
}
