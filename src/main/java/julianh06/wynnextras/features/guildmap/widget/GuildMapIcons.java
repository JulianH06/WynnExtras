package julianh06.wynnextras.features.guildmap.widget;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * SlateEco's icons are ported as vanilla {@link ItemStack}s
 */
public final class GuildMapIcons {
    private GuildMapIcons() {}

    // Rail buttons
    public static ItemStack filter() { return new ItemStack(Items.HOPPER); }
    public static ItemStack loadouts() { return new ItemStack(Items.ARMOR_STAND); }
    public static ItemStack usage() { return new ItemStack(Items.CLOCK); }
    public static ItemStack calculator() { return new ItemStack(Items.COMPARATOR); }
    public static ItemStack preview() { return new ItemStack(Items.WRITABLE_BOOK); }
    public static ItemStack stash() { return new ItemStack(Items.CHEST); }
    public static ItemStack reload() { return new ItemStack(Items.RECOVERY_COMPASS); }

    // Label switch
    public static ItemStack guildTags() { return new ItemStack(Items.WHITE_BANNER); }
    public static ItemStack territoryNames() { return new ItemStack(Items.FILLED_MAP); }

    // Colour mode switch
    public static ItemStack byGuild() { return new ItemStack(Items.RED_BANNER); }
    public static ItemStack byResource() { return new ItemStack(Items.OAK_LOG); }
    public static ItemStack byThroughput() { return new ItemStack(Items.REPEATER); }
    public static ItemStack byDefence() { return new ItemStack(Items.SHIELD); }
    public static ItemStack byProduction() { return new ItemStack(Items.EMERALD); }
    public static ItemStack byTreasury() { return new ItemStack(Items.GOLD_INGOT); }
    public static ItemStack byUsage() { return new ItemStack(Items.PINK_DYE); }
    public static ItemStack byImportance() { return new ItemStack(Items.NETHER_STAR); }
    public static ItemStack serverMenu() { return new ItemStack(Items.CHEST); }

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

    public static ItemStack upgrade(String name) {
        switch (name) {
            case "attack":
                return new ItemStack(Items.LEATHER);

            case "aura":
                return new ItemStack(Items.HEART_OF_THE_SEA);

            case "damage":
                return new ItemStack(Items.IRON_SWORD);

            case "defence":
                return new ItemStack(Items.SHIELD);

            case "efficient_emeralds":
                return new ItemStack(Items.EMERALD);

            case "efficient_resources":
                return new ItemStack(Items.GOLDEN_PICKAXE);

            case "emerald_rate":
                return new ItemStack(Items.EXPERIENCE_BOTTLE);

            case "emerald_seeking":
                return new ItemStack(Items.EMERALD_ORE);

            case "emerald_storage":
                return new ItemStack(Items.EMERALD_BLOCK);

            case "gathering_xp":
                return new ItemStack(Items.CARROT);

            case "health":
                return new ItemStack(Items.ROTTEN_FLESH);

            case "minions":
                return new ItemStack(Items.SKELETON_SKULL);

            case "mob_damage":
                return new ItemStack(Items.STONE_SWORD);

            case "mob_xp":
                return new ItemStack(Items.SUNFLOWER);

            case "multi":
                return new ItemStack(Items.ARROW);

            case "pvp_damage":
                return new ItemStack(Items.GOLDEN_SWORD);

            case "resource_rate":
                return new ItemStack(Items.MUSHROOM_STEW);

            case "resource_storage":
                return new ItemStack(Items.BREAD);

            case "tome_seeking":
                return new ItemStack(Items.BOOK);

            case "volley":
                return new ItemStack(Items.FIRE_CHARGE);

            case "xp_seeking":
                return new ItemStack(Items.GLOWSTONE_DUST);

            default:
                return new ItemStack(Items.PAPER);
        }
    }
}
