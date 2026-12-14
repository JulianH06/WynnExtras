package julianh06.wynnextras.features.guildmap.data;

import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.Snapshot;
import net.minecraft.advancement.AdvancementDisplay;
import net.minecraft.advancement.AdvancementFrame;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;

import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Reads territories from advancement menu like how Wynntils does so
public final class TerritoryAdvancements {
    private static final Pattern OWNER_LINE = Pattern.compile("^(.+) \\[(.+)]\\s*$");
    private static final Pattern GENERATOR_LINE = Pattern.compile("\\+([0-9]+) (Emeralds|Ore|Wood|Fish|Crops) per Hour");
    private static final Pattern STORAGE_LINE = Pattern.compile("^(?:(\\S)\\s)?([0-9]+)/([0-9]+) stored");

    // Wynntils tells storage lines apart by their colour, in this order
    private static final String[][] RESOURCE_COLORS = {
            {"EMERALDS", Formatting.GREEN.toString()},
            {"ORE", Formatting.WHITE.toString()},
            {"WOOD", Formatting.GOLD.toString()},
            {"FISH", Formatting.AQUA.toString()},
            {"CROPS", Formatting.YELLOW.toString()},
    };

    private TerritoryAdvancements() {}

    /** scanIntoStore(...) is not thread safe */
    public static boolean scanIntoStore(MinecraftClient client) {
        Map<String, Snapshot> found = scan(client);

        return !found.isEmpty() && TerritoryStore.INSTANCE.updateAdvancements(found);
    }

    /** Run on client thread, scan(...) is not thread safe */
    public static Map<String, Snapshot> scan(MinecraftClient client) {
        Map<String, Snapshot> found = new HashMap<>();
        ClientPlayNetworkHandler net = client.getNetworkHandler();

        if (net == null || net.getAdvancementHandler() == null) {
            return found;
        }

        Instant now = Instant.now();
        
        for (PlacedAdvancement placed : net.getAdvancementHandler().getManager().getAdvancements()) {
            Optional<AdvancementDisplay> display = placed.getAdvancementEntry().value().display();
            
            if (display.isEmpty()) {
                continue;
            }

            String title = Formatting.strip(display.get().getTitle().getString()).replace("[", "").replace("]", "").trim();
            
            if (title.isEmpty() || found.containsKey(title)) {
                continue;
            }
            
            String description = legacy(display.get().getDescription());

            if (description.isEmpty()) {
                continue; 
            }
            
            boolean headquarters = display.get().getFrame() == AdvancementFrame.CHALLENGE;
            Snapshot snapshot = parse(description, headquarters, now);
            
            if (snapshot != null) {
                found.put(title, snapshot);
            }
        }

        return found;
    }

    static Snapshot parse(String description, boolean headquarters, Instant now) {
        String guild = null, prefix = null, treasury = null, defences = null;
        List<String> routes = new ArrayList<>();
        Map<String, Long> generation = new LinkedHashMap<>();
        Map<String, long[]> storage = new LinkedHashMap<>();
        for (String raw : description.split("\n")) {
            // Wynncraft colours the lines, so matching runs on the plain text
            String line = Formatting.strip(raw).trim();

            if (line.startsWith("-")) {
                routes.add(line.substring(1).trim());

                continue;
            }

            if (line.startsWith("Territory Defences:")) {
                defences = line.substring("Territory Defences:".length()).trim();

                continue;
            }

            int treasuryIndex = line.indexOf("Treasury:");

            if (treasuryIndex >= 0) {
                treasury = line.substring(treasuryIndex + "Treasury:".length()).trim();

                continue;
            }

            Matcher owner = OWNER_LINE.matcher(line);

            if (owner.matches() && guild == null) {
                guild = owner.group(1);
                prefix = owner.group(2);

                continue;
            }

            Matcher generator = GENERATOR_LINE.matcher(line);

            if (generator.find()) {
                generation.put(generator.group(2).toUpperCase(Locale.ROOT), Long.parseLong(generator.group(1)));

                continue;
            }

            Matcher stored = STORAGE_LINE.matcher(line);

            if (stored.find()) {
                String type = resourceByColor(raw);

                if (type == null) {
                    type = resourceBySymbol(stored.group(1));
                }

                storage.put(type, new long[]{Long.parseLong(stored.group(2)), Long.parseLong(stored.group(3))});
            }
        }

        // Advancements without an owner line are decorative
        if (guild == null) {
            return null;
        }

        Set<String> types = new LinkedHashSet<>(generation.keySet());
        types.addAll(storage.keySet());
        List<ResourceInfo> resources = new ArrayList<>();
        
        for (String type : types) {
            long[] st = storage.get(type);
            resources.add(new ResourceInfo(type, generation.getOrDefault(type, 0L), st != null ? st[0] : -1, st != null ? st[1] : -1));
        }

        return new Snapshot(TerritoryStore.ADVANCEMENT, now, guild, prefix, null, now, headquarters, List.copyOf(routes), treasury, defences, List.copyOf(resources));
    }

    /** The text with its colours written as legacy codes, so styled and literal colours read the same */
    private static String legacy(Text text) {
        StringBuilder sb = new StringBuilder();

        text.visit((style, part) -> {
            TextColor color = style.getColor();

            if (color != null) {
                Formatting formatting = Formatting.byName(color.getName());

                if (formatting != null) {
                    sb.append(formatting);
                }
            }

            sb.append(part);

            return Optional.empty();
        }, Style.EMPTY);

        return sb.toString();
    }

    private static String resourceByColor(String colored) {
        for (String[] entry : RESOURCE_COLORS) {
            if (colored.contains(entry[1])) {
                return entry[0];
            }
        }

        return null;
    }

    private static String resourceBySymbol(String symbol) {
        if (symbol == null) return "EMERALDS";
        return switch (symbol) {
            case "Ⓑ" -> "ORE";
            case "Ⓒ" -> "WOOD";
            case "Ⓚ" -> "FISH";
            case "Ⓙ" -> "CROPS";
            default -> "EMERALDS";
        };
    }
}
