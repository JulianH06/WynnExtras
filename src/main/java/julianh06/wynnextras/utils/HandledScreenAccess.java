package julianh06.wynnextras.utils;

import julianh06.wynnextras.duck.ContainerSlotAccess;
import julianh06.wynnextras.mixin.Accessor.HandledScreenAccessor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

import java.lang.reflect.Field;

public final class HandledScreenAccess {
    private HandledScreenAccess() {}

    public static int x(AbstractContainerScreen<?> screen) {
        return screen instanceof HandledScreenAccessor accessor ? accessor.getX()
                : Fallback.read(screen, Fallback.LEFT, 0);
    }

    public static int y(AbstractContainerScreen<?> screen) {
        return screen instanceof HandledScreenAccessor accessor ? accessor.getY()
                : Fallback.read(screen, Fallback.TOP, 0);
    }

    public static int backgroundWidth(AbstractContainerScreen<?> screen) {
        return screen instanceof HandledScreenAccessor accessor ? accessor.getBackgroundWidth()
                : Fallback.read(screen, Fallback.WIDTH, 176);
    }

    public static int backgroundHeight(AbstractContainerScreen<?> screen) {
        return screen instanceof HandledScreenAccessor accessor ? accessor.getBackgroundHeight()
                : Fallback.read(screen, Fallback.HEIGHT, 166);
    }

    public static Slot focusedSlot(AbstractContainerScreen<?> screen) {
        return screen instanceof ContainerSlotAccess access ? access.wynnextras$getFocusedSlot() : null;
    }

    public static void setFocusedSlot(AbstractContainerScreen<?> screen, Slot slot) {
        if (screen instanceof ContainerSlotAccess access) access.wynnextras$setFocusedSlot(slot);
    }

    // Lunar can run the overlay without the container mixins. Resolve layout fields only in that case.
    private static final class Fallback {
        private static final Field LEFT = find("leftPos");
        private static final Field TOP = find("topPos");
        private static final Field WIDTH = find("imageWidth");
        private static final Field HEIGHT = find("imageHeight");

        private static Field find(String name) {
            try {
                Field field = AbstractContainerScreen.class.getDeclaredField(name);
                return field.getType() == int.class && field.trySetAccessible() ? field : null;
            } catch (NoSuchFieldException | SecurityException ignored) {
                return null;
            }
        }

        private static int read(AbstractContainerScreen<?> screen, Field field, int fallback) {
            if (screen == null || field == null) return fallback;
            try {
                return field.getInt(screen);
            } catch (IllegalAccessException ignored) {
                return fallback;
            }
        }
    }
}