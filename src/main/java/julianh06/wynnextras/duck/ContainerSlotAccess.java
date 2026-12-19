package julianh06.wynnextras.duck;

import net.minecraft.world.inventory.Slot;

public interface ContainerSlotAccess {
    Slot wynnextras$getFocusedSlot();
    void wynnextras$setFocusedSlot(Slot slot);
    boolean wynnextras$blocksTooltip(int mouseX, int mouseY);
    boolean wynnextras$replacesBackground();
}
