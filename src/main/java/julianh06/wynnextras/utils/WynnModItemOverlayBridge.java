package julianh06.wynnextras.utils;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import julianh06.wynnextras.core.WynnExtras;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.List;

public final class WynnModItemOverlayBridge {
    private static boolean initialized = false;
    private static boolean available = false;
    private static MethodHandle renderItemPre;
    private static MethodHandle renderItemPost;
    private static boolean active;
    private static Thread rendering;
    private static KeyHash currentHash;
    private static List<?> frameOrder;
    private static Object itemOverlayFeature;
    private static Method shouldFunctionMethod;

    private WynnModItemOverlayBridge() {}

    public static void beginFrame() {
        frameOrder = null;
        active = false;
        if (!ensureInitialized() || itemOverlayFeature == null) return;
        try {
            active = (boolean) shouldFunctionMethod.invoke(itemOverlayFeature);
        } catch (ReflectiveOperationException e) {
            available = false;
            WynnExtras.LOGGER.warn("Could not check wynnmod item overlays", e);
        }
    }

    public static List<?> orderedOverlays(Object feature, Operation<List<?>> original) {
        if (rendering != Thread.currentThread() || feature != itemOverlayFeature) return original.call();
        if (frameOrder == null) frameOrder = original.call();
        return frameOrder;
    }

    public static final class KeyHash {
        private Object key;
        private int hash;

        public void clear() {
            key = null;
        }
    }

    public static int itemKeyHash(Object key, Operation<Integer> original) {
        if (rendering != Thread.currentThread() || currentHash == null) return original.call();
        if (!key.equals(currentHash.key)) {
            currentHash.hash = original.call();
            currentHash.key = key;
        }
        return currentHash.hash;
    }

    public static void renderPre(DrawContext context, ItemStack stack, int x, int y) {
        render(context, stack, x, y, renderItemPre, null);
    }

    public static void renderPost(DrawContext context, ItemStack stack, int x, int y, KeyHash hash) {
        render(context, stack, x, y, renderItemPost, hash);
    }

    private static void render(DrawContext context, ItemStack stack, int x, int y, MethodHandle method, KeyHash hash) {
        if (!active || context == null || stack == null || stack.isEmpty()) return;
        rendering = Thread.currentThread();
        currentHash = hash;
        try {
            method.invokeExact(context, stack, x, y, false);
        } catch (Throwable e) {
            active = available = false;
            WynnExtras.LOGGER.warn("Could not render WynnMod item overlays", e);
        } finally {
            currentHash = null;
            rendering = null;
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
            Method renderItemPreMethod = itemOverlayFeatureClass.getDeclaredMethod("dispatchPre", DrawContext.class, ItemStack.class, int.class, int.class, boolean.class);
            Method renderItemPostMethod = itemOverlayFeatureClass.getDeclaredMethod("dispatchPost", DrawContext.class, ItemStack.class, int.class, int.class, boolean.class);
            renderItemPreMethod.setAccessible(true);
            renderItemPostMethod.setAccessible(true);
            itemOverlayFeature = getFeatureInstanceMethod.invoke(null, itemOverlayFeatureClass);
            if (itemOverlayFeature == null) return false;
            renderItemPre = MethodHandles.lookup().unreflect(renderItemPreMethod).bindTo(itemOverlayFeature);
            renderItemPost = MethodHandles.lookup().unreflect(renderItemPostMethod).bindTo(itemOverlayFeature);
            available = true;
        } catch (ReflectiveOperationException | ClassCastException e) {
            available = false;
            WynnExtras.LOGGER.warn("Could not initialize WynnMod item overlays", e);
        }

        return available;
    }
}