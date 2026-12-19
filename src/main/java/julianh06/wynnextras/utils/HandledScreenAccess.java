package julianh06.wynnextras.utils;

import julianh06.wynnextras.mixin.Accessor.HandledScreenAccessor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

import julianh06.wynnextras.duck.ContainerSlotAccess;

public final class HandledScreenAccess {
    private HandledScreenAccess() {}

    public static int x(AbstractContainerScreen<?> screen) {
        return ((HandledScreenAccessor) screen).getX();
    }

    public static int y(AbstractContainerScreen<?> screen) {
        return ((HandledScreenAccessor) screen).getY();
    }

    public static int backgroundWidth(AbstractContainerScreen<?> screen) {
        return ((HandledScreenAccessor) screen).getBackgroundWidth();
    }

    public static int backgroundHeight(AbstractContainerScreen<?> screen) {
        return ((HandledScreenAccessor) screen).getBackgroundHeight();
    }

    public static Slot focusedSlot(AbstractContainerScreen<?> screen) {
        return ((ContainerSlotAccess) screen).wynnextras$getFocusedSlot();
    }

    public static void setFocusedSlot(AbstractContainerScreen<?> screen, Slot slot) {
        ((ContainerSlotAccess) screen).wynnextras$setFocusedSlot(slot);
    }
}