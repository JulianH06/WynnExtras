package julianh06.wynnextras.features.buildplanner.gui;

import julianh06.wynnextras.utils.UI.UIUtils;
import java.util.List;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.resources.Identifier;

final class EquipmentSprites {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/buildplanner/equipment.png");
    private static final List<String> TYPES = List.of("bow", "spear", "wand", "dagger", "relik", "helmet",
            "chestplate", "leggings", "boots", "ring", "bracelet", "necklace");
    private EquipmentSprites() {}

    static CraftingChoiceScreen.ChoiceIcon choiceIcon(String type) {
        int index = TYPES.indexOf(type);
        if (index >= 0) {
            return new CraftingChoiceScreen.ChoiceIcon(TEXTURE, index * 120, 0,
                    120, 120, 1440, 120);
        }
        String profession = switch (type) {
            case "potion" -> "alchemism";
            case "scroll" -> "scribing";
            case "food" -> "cooking";
            default -> null;
        };
        if (profession == null) return null;
        Identifier texture = Identifier.fromNamespaceAndPath("wynnextras",
                "textures/gui/profileviewer/rankingicons/" + profession + ".png");
        return new CraftingChoiceScreen.ChoiceIcon(texture, 0, 0, 500, 500, 500, 500);
    }

    static void draw(GuiGraphicsExtractor context, String type, int x, int y, int size) {
        UIUtils ui = new UIUtils(context, 1.0, 0, 0);
        int index = TYPES.indexOf(type);
        if (index >= 0) {
            ui.drawTexture(GuiPipeline.TEXTURED, TEXTURE, x, y, index * 120, 0,
                    size, size, 120, 120, 1440, 120);
            return;
        }
        ItemStack stack = new ItemStack(switch (type) {
            case "potion" -> Items.POTION;
            case "scroll" -> Items.PAPER;
            case "food" -> Items.BREAD;
            default -> Items.BOOK;
        });
        ui.pushMatrix();
        ui.translate(x, y);
        ui.scale(size / 16.0F, size / 16.0F);
        ui.drawItem(stack, 0, 0);
        ui.popMatrix();
    }
}
