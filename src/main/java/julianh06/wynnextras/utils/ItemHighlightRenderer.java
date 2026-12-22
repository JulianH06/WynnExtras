package julianh06.wynnextras.utils;

import julianh06.wynnextras.compat.wynntils.WynntilsBankAdapter;
import julianh06.wynnextras.compat.wynntils.WynntilsCompat;
import julianh06.wynnextras.config.ScaleBackgroundShape;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.render.RenderUtils;
import julianh06.wynnextras.utils.render.Texture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

public final class ItemHighlightRenderer {
    private static final Identifier HIGHLIGHT_ATLAS = Identifier.of("wynntils", "textures/ui_components/highlight.png");
    private static final Identifier CIRCLE =
            Identifier.of("wynnextras", "textures/gui/profileviewer/circle.png");
    private static Texture configuredHighlightTexture;
    private static boolean useHighlightAtlas = false;
    private static int bankInset = -1;

    private ItemHighlightRenderer() {}

    public static void refreshWynntilsHighlightTexture() {
        bankInset = -1;
        if (!WynntilsCompat.isLoaded()) {
            configuredHighlightTexture = null;
            useHighlightAtlas = false;
            return;
        }

        configuredHighlightTexture = WynntilsBankAdapter.getConfiguredHighlightTexture();
        ResourceManager resources = MinecraftClient.getInstance().getResourceManager();
        useHighlightAtlas = resources.getResource(configuredHighlightTexture.identifier()).isEmpty()
                && resources.getResource(HIGHLIGHT_ATLAS).isPresent();
    }

    public static void drawBankHighlight(DrawContext context, CustomColor color, int x, int y) {
        if (configuredHighlightTexture == null) return;
        if (bankInset < 0) bankInset = transparentBorder();
        if (bankInset == 0) {
            drawWynntilsHighlightTexture(context, color, x - 8, y - 8, 32, 32);
            return;
        }
        int size = 32 - 2 * bankInset;
        RenderUtils.drawTexturedRect(context, configuredHighlightTexture.identifier(), color,
                x - 8 + bankInset, y - 8 + bankInset, size, size, bankInset, bankInset, size, size, 32, 32);
    }

    private static int transparentBorder() {
        if (useHighlightAtlas) return 0;
        var id = configuredHighlightTexture.identifier();
        var resources = MinecraftClient.getInstance().getResourceManager();
        if (resources.getResource(id.withSuffixedPath(".mcmeta")).isPresent()) return 0;
        try (var stream = resources.open(id); var image = NativeImage.read(stream)) {
            if (image.getWidth() != 32 || image.getHeight() != 32) return 0;
            int inset = 8;
            for (int y = 0; y < 32; y++) {
                for (int x = 0; x < 32; x++) {
                    if ((image.getColorArgb(x, y) >>> 24) != 0) {
                        inset = Math.min(inset, Math.min(Math.min(x, 31 - x), Math.min(y, 31 - y)));
                    }
                }
            }
            return inset;
        } catch (java.io.IOException ignored) {
            return 0;
        }
    }

    public static void drawWynntilsHighlightTexture(DrawContext context, CustomColor color,
                                                    float x, float y, float width, float height) {
        if (!WynntilsCompat.isLoaded() || configuredHighlightTexture == null) return;

        if (useHighlightAtlas) {
            RenderUtils.drawTexturedRect(context, HIGHLIGHT_ATLAS, color, x, y, width, height,
                    highlightIndex(configuredHighlightTexture) * 18f, 0, 18, 18, 256, 256);
        } else {
            RenderUtils.drawSprite(context, configuredHighlightTexture, color, x, y, width, height);
        }
    }

    public static void drawStandaloneHighlight(DrawContext context, CustomColor color,
                                               float x, float y, float width, float height) {
        drawCircleTexture(context, color.withAlpha(0.35f), x, y, width, height);
    }

    public static void drawScaleBackground(DrawContext context, ScaleBackgroundShape shape, CustomColor color,
                                           float x, float y, float width, float height) {
        int left = Math.round(x);
        int top = Math.round(y);
        int pixelWidth = Math.max(1, Math.round(width));
        int pixelHeight = Math.max(1, Math.round(height));

        if (shape == ScaleBackgroundShape.BOX) {
            context.fill(left, top, left + pixelWidth, top + pixelHeight, color.asInt());
        } else {
            drawCircleTexture(context, color, left, top, pixelWidth, pixelHeight);
        }
    }

    private static void drawCircleTexture(DrawContext context, CustomColor color,
                                          float x, float y, float width, float height) {
        RenderUtils.drawTexturedRect(context, CIRCLE, color, x, y, width, height, 64, 64);
    }

    private static int highlightIndex(Texture texture) {
        return switch (texture) {
            case HIGHLIGHT_TAG -> 1;
            case HIGHLIGHT_CIRCLE_TRANSPARENT -> 2;
            case HIGHLIGHT_CIRCLE_OPAQUE -> 3;
            case HIGHLIGHT_CIRCLE_OUTLINE_LARGE -> 4;
            case HIGHLIGHT_CIRCLE_OUTLINE_SMALL -> 5;
            case HIGHLIGHT_BOX_TRANSPARENT -> 6;
            case HIGHLIGHT_BOX_OPAQUE -> 7;
            case HIGHLIGHT_BOX_GRADIENT_1 -> 8;
            case HIGHLIGHT_BOX_GRADIENT_2 -> 9;
            default -> 0;
        };
    }
}
