package julianh06.wynnextras.features.misc;

import julianh06.wynnextras.utils.render.SubpixTextRenderer;

import julianh06.wynnextras.core.WynnExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.Slot;

public final class SlotNumberDebugger {
    private static boolean enabled;

    private SlotNumberDebugger() {}

    public static void toggle() {
        enabled = !enabled;
        WynnExtras.sendMessageToClient(
                enabled ? "§aSlot numbers enabled." : "§cSlot numbers disabled.");
    }

    public static void render(GuiGraphicsExtractor context, Slot slot, int slotX, int slotY) {
        if (!enabled) return;

        String slotNumber = Integer.toString(slot.index);
        var textRenderer = Minecraft.getInstance().font;
        int x = slotX + 16 - textRenderer.width(slotNumber);
        SubpixTextRenderer.drawText(context, textRenderer, slotNumber, x, slotY, 0xFFFFFF55, true);
    }
}
