package julianh06.wynnextras.features.guildmap.widget;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

/**
 * SlateEco's icons are ported as vanilla {@link ItemStack}s
 */
public final class GuildMapIcons {
    private GuildMapIcons() {}

    // Rail buttons
    public static ItemStack filter() { return new ItemStack(Items.HOPPER); }
    public static ItemStack loadouts() { return new ItemStack(Items.ARMOR_STAND); }
    public static ItemStack usage() { return new ItemStack(Items.CLOCK); }
    public static ItemStack analysis() { return new ItemStack(Items.SPYGLASS); }
    public static ItemStack settings() { return new ItemStack(Items.COMPARATOR); }

    // Label switch
    public static ItemStack guildTags() { return new ItemStack(Items.WHITE_BANNER); }
    public static ItemStack territoryNames() { return new ItemStack(Items.FILLED_MAP); }

    // Colour-mode switch
    public static ItemStack byGuild() { return new ItemStack(Items.RED_BANNER); }
    public static ItemStack byResource() { return new ItemStack(Items.OAK_LOG); }
    public static ItemStack byThroughput() { return new ItemStack(Items.REPEATER); }
    public static ItemStack byDefence() { return new ItemStack(Items.SHIELD); }
    public static ItemStack byProduction() { return new ItemStack(Items.EMERALD); }

    // Territory popup
    public static ItemStack back() { return new ItemStack(Items.ARROW); }
    public static ItemStack info() { return new ItemStack(Items.BOOK); }

    // Copyright avoiding workaround
    public static MapView.Feature headquarters(String id, double x, double z, int color) {
        var icon = WynntilsHeadquartersIcon.get();
        if (icon.isPresent()) {
            var hq = icon.get();
            
            return new MapView.Marker(id, x, z, hq.texture(), null, hq.width(), hq.height());
        }

        return new MapView.Label(id, x, z, "HQ", color, 1f, true, 0);
    }

    // Icons are supplied by SlateEco which arrtibutes Economy Studio for the textures
    public static Identifier upgrade(String name) {
        return Identifier.of("wynnextras", "textures/gui/guildmap/upgrades/" + name + ".png");
    }
}
