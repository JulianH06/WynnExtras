package julianh06.wynnextras.utils;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import julianh06.wynnextras.core.WynnExtras;

import java.lang.reflect.Method;

public final class WynnModItemOverlayBridge {
    private static boolean initialized = false;
    private static boolean available = false;
    private static Method renderItemPreMethod;
    private static Method renderItemPostMethod;
    private static Object itemOverlayFeature;
    private static Method shouldFunctionMethod;

    private WynnModItemOverlayBridge() {}

    public static void renderPre(GuiGraphicsExtractor context, ItemStack stack, int x, int y) {
        render(context, stack, x, y, true);
    }

    public static void renderPost(GuiGraphicsExtractor context, ItemStack stack, int x, int y) {
        render(context, stack, x, y, false);
    }

    private static void render(GuiGraphicsExtractor context, ItemStack stack, int x, int y, boolean pre) {
        if (context == null || stack == null || stack.isEmpty()) return;
        if (!ensureInitialized() || itemOverlayFeature == null) return;

        try {
            if (shouldFunctionMethod != null && !(boolean) shouldFunctionMethod.invoke(itemOverlayFeature)) return;
            Method method = pre ? renderItemPreMethod : renderItemPostMethod;
            method.invoke(itemOverlayFeature, context, stack, x, y, false);
        } catch (ReflectiveOperationException e) {
            available = false;
            WynnExtras.LOGGER.warn("Could not render WynnMod item overlays", e);
        }
    }

    private static boolean ensureInitialized() {
        if (initialized) return available;
        initialized = true;

        if (!FabricLoader.getInstance().isModLoaded("wynnmod")) {
            return false;
        }

        try {
            Class<?> itemOverlayFeatureClass = Class.forName("com.wynnmod.feature.item.ItemOverlaysFeature");
            Method getFeatureInstanceMethod = Class.forName("com.wynnmod.feature.FeatureManager").getMethod("getFeature", Class.class);
            shouldFunctionMethod = itemOverlayFeatureClass.getMethod("shouldFunction");
            renderItemPreMethod = itemOverlayFeatureClass.getDeclaredMethod("dispatchPre", GuiGraphicsExtractor.class, ItemStack.class, int.class, int.class, boolean.class);
            renderItemPostMethod = itemOverlayFeatureClass.getDeclaredMethod("dispatchPost", GuiGraphicsExtractor.class, ItemStack.class, int.class, int.class, boolean.class);
            renderItemPreMethod.setAccessible(true);
            renderItemPostMethod.setAccessible(true);
            itemOverlayFeature = getFeatureInstanceMethod.invoke(null, itemOverlayFeatureClass);
            available = true;
        } catch (ReflectiveOperationException | ClassCastException e) {
            available = false;
            WynnExtras.LOGGER.warn("Could not initialize WynnMod item overlays", e);
        }

        return available;
    }
}