package julianh06.wynnextras.utils.UI;

import julianh06.wynnextras.utils.text.StyledText;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.render.FontRenderer;
import julianh06.wynnextras.utils.render.SubpixTextRenderer;
import julianh06.wynnextras.utils.render.RenderUtils;
import julianh06.wynnextras.utils.render.HorizontalAlignment;
import julianh06.wynnextras.utils.render.TextShadow;
import julianh06.wynnextras.utils.render.VerticalAlignment;
import julianh06.wynnextras.features.profileviewer.PVScreen;
import julianh06.wynnextras.mixin.Invoker.NativeImageInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.joml.Vector2f;

import java.awt.*;
import java.util.List;
import java.util.Optional;

public final class UIUtils {
    Identifier buttontl = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/cornertl.png");
    Identifier buttontr = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/cornertr.png");
    Identifier buttonbl = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/cornerbl.png");
    Identifier buttonbr = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/cornerbr.png");
    Identifier buttontop = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/top.png");
    Identifier buttonbot = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/bot.png");
    Identifier buttonleft = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/left.png");
    Identifier buttonright = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/right.png");

    Identifier buttontlH = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/cornertlh.png");
    Identifier buttontrH = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/cornertrh.png");
    Identifier buttonblH = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/cornerblh.png");
    Identifier buttonbrH = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/cornerbrh.png");
    Identifier buttontopH = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/toph.png");
    Identifier buttonbotH = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/both.png");
    Identifier buttonleftH = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/lefth.png");
    Identifier buttonrightH = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/button/righth.png");

    Identifier buttontld = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/cornertl.png");
    Identifier buttontrd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/cornertr.png");
    Identifier buttonbld = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/cornerbl.png");
    Identifier buttonbrd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/cornerbr.png");
    Identifier buttontopd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/top.png");
    Identifier buttonbotd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/bot.png");
    Identifier buttonleftd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/left.png");
    Identifier buttonrightd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/right.png");

    Identifier buttontlHd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/cornertlh.png");
    Identifier buttontrHd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/cornertrh.png");
    Identifier buttonblHd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/cornerblh.png");
    Identifier buttonbrHd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/cornerbrh.png");
    Identifier buttontopHd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/toph.png");
    Identifier buttonbotHd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/both.png");
    Identifier buttonleftHd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/lefth.png");
    Identifier buttonrightHd = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/buttondark/righth.png");

    public static final Identifier sliderButtontl = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/cornertl.png");
    public static final Identifier sliderButtontr = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/cornertr.png");
    public static final Identifier sliderButtonbl = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/cornerbl.png");
    public static final Identifier sliderButtonbr = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/cornerbr.png");
    public static final Identifier sliderButtontop = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/top.png");
    public static final Identifier sliderButtonbot = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/bot.png");
    public static final Identifier sliderButtonleft = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/left.png");
    public static final Identifier sliderButtonright = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/right.png");

    public static final Identifier sliderButtontlDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/cornertld.png");
    public static final Identifier sliderButtontrDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/cornertrd.png");
    public static final Identifier sliderButtonblDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/cornerbld.png");
    public static final Identifier sliderButtonbrDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/cornerbrd.png");
    public static final Identifier sliderButtontopDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/topd.png");
    public static final Identifier sliderButtonbotDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/botd.png");
    public static final Identifier sliderButtonleftDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/leftd.png");
    public static final Identifier sliderButtonrightDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/general/sliderbackgrounds/rightd.png");

    private GuiGraphicsExtractor drawContext;
    private double scaleFactor;
    private int xStart;
    private int yStart;

    public UIUtils(GuiGraphicsExtractor drawContext, double scaleFactor, int xStart, int yStart) {
        this(drawContext, scaleFactor, xStart, yStart, true);
    }

    private UIUtils(GuiGraphicsExtractor drawContext, double scaleFactor, int xStart, int yStart, boolean clearCache) {
        this.drawContext = drawContext;
        this.scaleFactor = scaleFactor;
        this.xStart = xStart;
        this.yStart = yStart;
        if (clearCache) clearSeparatorCache();
    }

    public void updateContext(GuiGraphicsExtractor ctx, double scaleFactor, int xStart, int yStart) {
        this.drawContext = ctx;
        this.scaleFactor = scaleFactor;
        this.xStart = xStart;
        this.yStart = yStart;
    }

    public UIUtils copy() {
        return new UIUtils(drawContext, scaleFactor, xStart, yStart, false);
    }

    public void updateContext(UIUtils source) {
        updateContext(source.drawContext, source.scaleFactor, source.xStart, source.yStart);
    }

    public double getScaleFactor() { return scaleFactor; }
    public float getScaleFactorF() { return (float) scaleFactor; }
    public void setScaleFactor(double scaleFactor) { this.scaleFactor = scaleFactor; }
    public int getXStart() { return xStart; }
    public int getYStart() { return yStart; }
    public void setOffset(int xStart, int yStart) { this.xStart = xStart; this.yStart = yStart; }

    public float sx(float logicalX) { return xStart + (float)(logicalX / scaleFactor); }
    public float sy(float logicalY) { return yStart + (float)(logicalY / scaleFactor); }
    public int sw(float logicalW) { return Math.max(0, (int)Math.round(logicalW / scaleFactor)); }
    public int sh(float logicalH) { return Math.max(0, (int)Math.round(logicalH / scaleFactor)); }

    public void drawBackground() {
        if (Minecraft.getInstance().gui.screen() == null) return;
        drawContext.fillGradient(
                0, 0, Minecraft.getInstance().gui.screen().width, Minecraft.getInstance().gui.screen().height,
                0xC0101010,
                0xD0101010
        );
    }

    public void drawRect(float x, float y, float width, float height, CustomColor color) {
        RenderUtils.drawRect(
                drawContext,
                color,
                sx(x), sy(y),
                sw(width), sh(height)
        );
    }

    public void drawRect(float x, float y, float width, float heigt) {
        this.drawRect(x, y, width, heigt, CustomColor.fromHexString("FFFFFF"));
    }

    public void fill(float x1, float y1, float x2, float y2, int color) {
        drawContext.fill(Math.round(sx(x1)), Math.round(sy(y1)),
                Math.round(sx(x2)), Math.round(sy(y2)), color);
    }

    public void drawTextWithShadow(Font renderer, String text, int x, int y, int color) {
        SubpixTextRenderer.drawTextWithShadow(drawContext, renderer, text, Math.round(sx(x)), Math.round(sy(y)), color);
    }

    public void drawTextWithShadow(Font renderer, Component text, int x, int y, int color) {
        SubpixTextRenderer.drawTextWithShadow(drawContext, renderer, text, Math.round(sx(x)), Math.round(sy(y)), color);
    }

    public void drawTextWithShadow(Font renderer, FormattedCharSequence text, int x, int y, int color) {
        SubpixTextRenderer.drawTextWithShadow(drawContext, renderer, text, Math.round(sx(x)), Math.round(sy(y)), color);
    }

    public void drawCenteredTextWithShadow(Font renderer, String text, int centerX, int y, int color) {
        SubpixTextRenderer.drawCenteredTextWithShadow(drawContext, renderer, text,
                Math.round(sx(centerX)), Math.round(sy(y)), color);
    }

    public void drawCenteredTextWithShadow(Font renderer, Component text, int centerX, int y, int color) {
        SubpixTextRenderer.drawCenteredTextWithShadow(drawContext, renderer, text,
                Math.round(sx(centerX)), Math.round(sy(y)), color);
    }

    public void drawCenteredTextWithShadow(Font renderer, FormattedCharSequence text, int centerX, int y, int color) {
        SubpixTextRenderer.drawCenteredTextWithShadow(drawContext, renderer, text,
                Math.round(sx(centerX)), Math.round(sy(y)), color);
    }

    public void drawText(Font renderer, String text, int x, int y, int color, boolean shadow) {
        SubpixTextRenderer.drawText(drawContext, renderer, text, Math.round(sx(x)), Math.round(sy(y)), color, shadow);
    }

    public void drawText(Font renderer, Component text, int x, int y, int color, boolean shadow) {
        SubpixTextRenderer.drawText(drawContext, renderer, text, Math.round(sx(x)), Math.round(sy(y)), color, shadow);
    }

    public void drawText(Font renderer, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        SubpixTextRenderer.drawText(drawContext, renderer, text, Math.round(sx(x)), Math.round(sy(y)), color, shadow);
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        drawContext.enableScissor(Math.round(sx(x1)), Math.round(sy(y1)),
                Math.round(sx(x2)), Math.round(sy(y2)));
    }

    public void disableScissor() {
        drawContext.disableScissor();
    }

    public void drawTexture(
            GuiPipeline pipeline, Identifier texture, int x, int y, float u, float v,
            int width, int height, int regionWidth, int regionHeight, int textureWidth, int textureHeight
    ) {
        drawContext.blit(pipeline, texture, Math.round(sx(x)), Math.round(sy(y)), u, v,
                sw(width), sh(height), regionWidth, regionHeight, textureWidth, textureHeight);
    }

    public void drawItem(ItemStack stack, int x, int y) {
        drawContext.item(stack, Math.round(sx(x)), Math.round(sy(y)));
    }

    public void pushMatrix() {
        drawContext.pose().pushMatrix();
    }

    public void popMatrix() {
        drawContext.pose().popMatrix();
    }

    public void translate(float x, float y) {
        drawContext.pose().translate(sx(x), sy(y));
    }

    public void scale(float x, float y) {
        drawContext.pose().scale(x, y);
    }

    public void drawTooltip(Font renderer, Component text, int x, int y) {
        Vector2f position = tooltipPosition(x, y);
        drawContext.setTooltipForNextFrame(renderer, text, Math.round(position.x), Math.round(position.y));
    }

    public void drawTooltip(Font renderer, List<Component> lines, int x, int y) {
        Vector2f position = tooltipPosition(x, y);
        drawContext.setComponentTooltipForNextFrame(renderer, lines, Math.round(position.x), Math.round(position.y));
    }

    public void drawTooltip(Font renderer, List<Component> lines, Identifier style, int x, int y) {
        Vector2f position = tooltipPosition(x, y);
        drawContext.setTooltipForNextFrame(renderer, lines, Optional.empty(),
                Math.round(position.x), Math.round(position.y), style);
    }

    private Vector2f tooltipPosition(int x, int y) {
        return drawContext.pose().transformPosition(sx(x), sy(y), new Vector2f());
    }

    public void drawRectBorders(float x, float y, float width, float height, CustomColor color) {
        RenderUtils.drawRectBorders(
                drawContext,
                color,
                sx(x), sy(y),
                sw(width), sh(height), 1
        );
    }

    public void drawLine(float x1, float y1, float x2, float y2, float width, CustomColor color) {
        RenderUtils.drawLine(
                drawContext,
                color,
                sx(x1), sy(y1),
                sx(x2), sy(y2),
                sw(width)
        );
    }

    public void drawText(String text, float x, float y, CustomColor color, HorizontalAlignment hAlign, VerticalAlignment vAlign, TextShadow shadow, float textScale) {
        FontRenderer.getInstance().renderText(
                drawContext,
                StyledText.fromComponent(Component.nullToEmpty(text)),
                sx(x),
                sy(y),
                color,
                hAlign,
                vAlign,
                shadow,
                (float)(textScale / scaleFactor)
        );
    }

    public void drawText(String text, float x, float y, CustomColor color, HorizontalAlignment hAlign, VerticalAlignment vAlign, float textScale) {
        drawText(text, x, y, color, hAlign, vAlign, TextShadow.NORMAL, textScale);
    }

    public void drawText(String text, float x, float y, CustomColor color, float textScale) {
        drawText(text, x, y, color, HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, textScale);
    }

    public void drawText(String text, float x, float y, CustomColor color) {
        drawText(text, x, y, color, HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 3f);
    }

    public void drawText(String text, float x, float y) {
        drawText(text, x, y, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 3f);
    }

    public void drawText(Component text, float x, float y, CustomColor color, HorizontalAlignment hAlign, VerticalAlignment vAlign, TextShadow shadow, float textScale) {
        FontRenderer.getInstance().renderText(
                drawContext,
                StyledText.fromComponent(text),
                sx(x),
                sy(y),
                color,
                hAlign,
                vAlign,
                shadow,
                (float)(textScale / scaleFactor)
        );
    }

    public void drawText(Component text, float x, float y, CustomColor color, HorizontalAlignment hAlign, VerticalAlignment vAlign, float textScale) {
        drawText(text, x, y, color, hAlign, vAlign, TextShadow.NORMAL, textScale);
    }

    public void drawText(Component text, float x, float y, CustomColor color, float textScale) {
        drawText(text, x, y, color, HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, textScale);
    }

    public void drawText(Component text, float x, float y, CustomColor color) {
        drawText(text, x, y, color, HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 3f);
    }

    public void drawText(Component text, float x, float y) {
        drawText(text, x, y, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 3f);
    }

    public void drawCenteredText(String text, float x, float y, CustomColor color, float textScale) {
        drawText(text, x, y, color, HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE, TextShadow.NORMAL, textScale);
    }

    public void drawCenteredText(String text, float x, float y, float textScale) {
        drawText(text, x, y, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE, TextShadow.NORMAL, textScale);
    }

    public void drawCenteredText(String text, float x, float y, CustomColor color) {
        drawText(text, x, y, color, HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE, TextShadow.NORMAL, 3f);
    }

    public void drawCenteredText(String text, float x, float y) {
        drawText(text, x, y, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE, TextShadow.NORMAL, 3f);
    }

    public void drawCenteredText(Component text, float x, float y, CustomColor color, float textScale) {
        drawText(text, x, y, color, HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE, TextShadow.NORMAL, textScale);
    }

    public void drawCenteredText(Component text, float x, float y, float textScale) {
        drawText(text, x, y, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE, TextShadow.NORMAL, textScale);
    }

    public void drawCenteredText(Component text, float x, float y, CustomColor color) {
        drawText(text, x, y, color, HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE, TextShadow.NORMAL, 3f);
    }

    public void drawCenteredText(Component text, float x, float y) {
        drawText(text, x, y, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE, TextShadow.NORMAL, 3f);
    }

    public void drawImage(
            Identifier texture,
            float x, float y,
            float width, float height,
            float u, float v,
            float uWidth, float vHeight,
            int textureWidth, int textureHeight,
            float alpha, CustomColor color
    ) {
        RenderUtils.drawTexturedRect(
                drawContext,
                texture,
                color.withAlpha(alpha),
                sx(x), sy(y),
                sw(width), sh(height),
                u, v,
                uWidth, vHeight,
                textureWidth, textureHeight
        );
    }

    public void drawImage(
            Identifier texture,
            float x, float y,
            float width, float height,
            float u, float v,
            float uWidth, float vHeight,
            int textureWidth, int textureHeight,
            float alpha
    ) {
        drawImage(texture, x, y, width, height, u, v, uWidth, vHeight, textureWidth, textureHeight, alpha, CustomColor.NONE);
    }

    public void drawImage(
            Identifier texture,
            float x, float y,
            float width, float height,
            float u, float v,
            float uWidth, float vHeight
    ) {
        drawImage(
                texture,
                x, y, width, height,
                u, v,
                uWidth, vHeight,
                (int) uWidth, (int) vHeight,
                1.0f
        );
    }

    public void drawImage(
            Identifier texture,
            float x, float y,
            float width, float height,
            float u, float v,
            float uWidth, float vHeight,
            float alpha
    ) {
        drawImage(
                texture,
                x, y, width, height,
                u, v,
                uWidth, vHeight,
                (int) uWidth, (int) vHeight,
                alpha
        );
    }

    public void drawImage(
            Identifier texture,
            float x, float y,
            float width, float height,
            float u, float v,
            float uWidth, float vHeight,
            CustomColor color
    ) {
        drawImage(
                texture,
                x, y, width, height,
                u, v,
                uWidth, vHeight,
                (int) width, (int) height,
                1, color
        );
    }

    public void drawImage(
            Identifier texture,
            float x, float y,
            float width, float height,
            float u, float v,
            float uWidth, float vHeight,
            int textureWidth, int textureHeight
    ) {
        drawImage(
                texture,
                x, y, width, height,
                u, v,
                uWidth, vHeight,
                textureWidth, textureHeight,
                1.0f
        );
    }

    public void drawImage(Identifier texture, float x, float y, float width, float height, CustomColor color) {
        drawImage(
                texture,
                x, y, width, height,
                0, 0,
                width, height,
                (int) width, (int) height,
                1, color
        );
    }

    public void drawImage(Identifier texture, float x, float y, float width, float height, float alpha) {
        drawImage(
                texture,
                x, y, width, height,
                0, 0,
                width, height,
                (int) width, (int) height,
                alpha
        );
    }

    public void drawImage(Identifier texture, float x, float y, float width, float height) {
        drawImage(texture, x, y, width, height, 1.0f);
    }

    public void drawPixelAlignedImage(
            Identifier texture,
            float x, float y,
            float width, float height,
            int textureWidth, int textureHeight,
            double matrixScale
    ) {
        float renderScale = (float) matrixScale;
        if (renderScale <= 0) return;

        int drawX = Math.round(sx(x) * renderScale);
        int drawY = Math.round(sy(y) * renderScale);
        int drawWidth = Math.max(1, Math.round((float) (width / scaleFactor * renderScale)));
        int drawHeight = Math.max(1, Math.round((float) (height / scaleFactor * renderScale)));

        drawContext.pose().pushMatrix();
        drawContext.pose().scale(1f / renderScale, 1f / renderScale);
        RenderUtils.drawTexturedRect(
                drawContext,
                texture,
                CustomColor.NONE,
                drawX, drawY,
                drawWidth, drawHeight,
                0, 0,
                textureWidth, textureHeight,
                textureWidth, textureHeight
        );
        drawContext.pose().popMatrix();
    }

    private void drawImageExact(
            Identifier texture,
            float x, float y,
            float width, float height,
            float u, float v,
            float uWidth, float vHeight,
            int textureWidth, int textureHeight
    ) {
        drawImageExact(texture, x, y, width, height, u, v, uWidth, vHeight, textureWidth, textureHeight, 1f);
    }

    private void drawImageExact(
            Identifier texture,
            float x, float y,
            float width, float height,
            float u, float v,
            float uWidth, float vHeight,
            int textureWidth, int textureHeight,
            float alpha
    ) {
        RenderUtils.drawTexturedRect(
                drawContext,
                texture,
                CustomColor.NONE.withAlpha(alpha),
                sx(x), sy(y),
                sx(x + width) - sx(x),
                sy(y + height) - sy(y),
                u, v,
                uWidth, vHeight,
                textureWidth, textureHeight
        );
    }

    public void drawButton(float x, float y, float width, float height, boolean hovered) {
        Identifier sprite = hovered
                ? Identifier.withDefaultNamespace("widget/button_highlighted")
                : Identifier.withDefaultNamespace("widget/button");
        drawContext.blitSprite(GuiPipeline.TEXTURED, sprite, (int) sx(x), (int) sy(y), sw(width), sh(height));
    }

    public void drawVanillaPanelButton(float x, float y, float width, float height, int scale, int cornerPixels,
                                       boolean hovered) {
        drawVanillaPanelButton(x, y, width, height, scale, cornerPixels, hovered, 1f);
    }

    public void drawVanillaPanelButton(float x, float y, float width, float height, int scale, int cornerPixels,
                                       boolean hovered, float alpha) {
        drawVanillaPanelButton(x, y, width, height, scale, cornerPixels, hovered,
                getContainerButtonColors(), alpha);
    }

    public void drawVanillaPanelButtonFade(float x, float y, float width, float height, int scale,
                                           int cornerPixels, boolean hovered) {
        float fade = PVScreen.DarkModeToggleWidget.fade;
        drawVanillaPanelButton(x, y, width, height, scale, cornerPixels, hovered,
                getContainerButtonColors(), 1f - fade);
        drawVanillaPanelButton(x, y, width, height, scale, cornerPixels, hovered,
                DARK_CONTAINER_BUTTON_COLORS, fade);
    }

    public void drawFixedVanillaPanelButtonFade(float x, float y, float width, float height, int scale,
                                                int cornerPixels, boolean hovered) {
        float fade = PVScreen.DarkModeToggleWidget.fade;
        drawVanillaPanelButton(x, y, width, height, scale, cornerPixels, hovered,
                LIGHT_CONTAINER_BUTTON_COLORS, 1f - fade);
        drawVanillaPanelButton(x, y, width, height, scale, cornerPixels, hovered,
                DARK_CONTAINER_BUTTON_COLORS, fade);
    }

    private void drawVanillaPanelButton(float x, float y, float width, float height, int scale, int cornerPixels,
                                        boolean hovered, ContainerButtonColors colors, float alpha) {
        if (alpha <= 0.001f) return;
        CustomColor border = (hovered ? colors.hoverBorder() : colors.topBorder()).withAlpha(alpha);
        CustomColor fill = colors.fill().withAlpha(alpha);
        CustomColor highlight = colors.highlight().withAlpha(alpha);
        CustomColor bottom = colors.fill().withAlpha(alpha);
        float pixel = scale / 5f;
        int corner = Math.max(1, cornerPixels);
        float cornerSize = corner * pixel;

        drawRect(x + cornerSize, y, width - cornerSize * 2, pixel, border);
        for (int i = 1; i <= corner; i++) {
            float inset = (corner - i) * pixel;
            float rowY = y + i * pixel;
            drawRect(x + inset, rowY, cornerSize, pixel, border);
            drawRect(x + width - inset - cornerSize, rowY, cornerSize, pixel, border);
            drawRect(x + inset + cornerSize, rowY,
                    width - (inset + cornerSize) * 2, pixel, fill);
        }

        float middleY = y + (corner + 1) * pixel;
        float lowerCornerY = y + height - (corner + 1) * pixel;
        drawRect(x + pixel, middleY, width - pixel * 2, lowerCornerY - middleY, fill);
        drawRect(x, middleY, pixel, lowerCornerY - middleY, border);
        drawRect(x + width - pixel, middleY, pixel, lowerCornerY - middleY, border);

        float highlightY = lowerCornerY - pixel;
        drawRect(x + (corner + 1) * pixel, highlightY,
                width - (corner + 1) * pixel * 2, pixel, highlight);
        for (int i = 1; i <= corner; i++) {
            float inset = (corner + 1 - i) * pixel;
            float rowY = highlightY - i * pixel;
            drawRect(x + inset, rowY, pixel, pixel, highlight);
            drawRect(x + width - inset - pixel, rowY, pixel, pixel, highlight);
        }

        for (int i = corner; i >= 1; i--) {
            float inset = (corner - i) * pixel;
            float rowY = y + height - (i + 1) * pixel;
            drawRect(x + inset, rowY, cornerSize, pixel, border);
            drawRect(x + width - inset - cornerSize, rowY, cornerSize, pixel, border);
            drawRect(x + inset + cornerSize, rowY,
                    width - (inset + cornerSize) * 2, pixel, bottom);
        }
        drawRect(x + cornerSize, y + height - pixel, width - cornerSize * 2, pixel, border);
    }

    public void drawButtonCustom(float x, float y, float width, float height, int scale, boolean hovered, boolean darkMode) {
        if(width > scale * 2 || height > scale * 2) {
            RenderUtils.drawRect(
                    drawContext,
                    darkMode ? CustomColor.fromHexString("2c2d2f") : CustomColor.fromHexString("82654C"),
                    sx(x + scale) - 1, sy(y + scale) - 1,
                    sw(width - scale * 2) + 2, sh(height - scale * 2) + 2
            );
        }
        if(darkMode) {
            drawButtonTextures(x, y, width, height, scale, hovered, buttontlHd, buttontrHd, buttonblHd, buttonbrHd, buttontopHd, buttonbotHd, buttonleftHd, buttonrightHd, buttontld, buttontrd, buttonbld, buttonbrd, buttontopd, buttonbotd, buttonleftd, buttonrightd, 1);
        } else {
            drawButtonTextures(x, y, width, height, scale, hovered, buttontlH, buttontrH, buttonblH, buttonbrH, buttontopH, buttonbotH, buttonleftH, buttonrightH, buttontl, buttontr, buttonbl, buttonbr, buttontop, buttonbot, buttonleft, buttonright, 1);
        }
    }

    public void drawButtonFade(
            float x, float y, float width, float height,
            int scale, boolean hovered
    ) {
        float a = PVScreen.DarkModeToggleWidget.fade;

        if (width > scale * 2 || height > scale * 2) {

            // LIGHT base
            RenderUtils.drawRect(
                    drawContext,
                    CustomColor.fromHexString("82654C").withAlpha(1f - a),
                    sx(x + scale) - 1, sy(y + scale) - 1,
                    sw(width - scale * 2) + 2, sh(height - scale * 2) + 2
            );

            // DARK overlay
            RenderUtils.drawRect(
                    drawContext,
                    CustomColor.fromHexString("2c2d2f").withAlpha(a),
                    sx(x + scale) - 1, sy(y + scale) - 1,
                    sw(width - scale * 2) + 2, sh(height - scale * 2) + 2
            );
        }

        drawButtonTexturesFaded(x, y, width, height, scale, hovered, a);
    }


    public void drawButtonTextures(
            float x, float y, float width, float height, int scale,
            boolean hovered,
            Identifier buttontlH, Identifier buttontrH, Identifier buttonblH, Identifier buttonbrH,
            Identifier buttontopH, Identifier buttonbotH, Identifier buttonleftH, Identifier buttonrightH,
            Identifier buttontl, Identifier buttontr, Identifier buttonbl, Identifier buttonbr,
            Identifier buttontop, Identifier buttonbot, Identifier buttonleft, Identifier buttonright,
            float alpha
    ) {
        if (alpha <= 0.001f) return;

        if (hovered) {
            if (width > scale * 2) {
                drawImage(buttontopH, x + scale - 2, y, width - scale * 2 + 4, scale, alpha);
                drawImage(buttonbotH, x + scale - 2, y + height - scale, width - scale * 2 + 4, scale, alpha);
            }
            if (height > scale * 2) {
                drawImage(buttonleftH, x, y + scale - 2, scale, height - scale * 2 + 4, alpha);
                drawImage(buttonrightH, x + width - scale, y + scale - 2, scale, height - scale * 2 + 4, alpha);
            }
            drawImage(buttontlH, x, y, scale, scale, alpha);
            drawImage(buttontrH, x + width - scale, y, scale, scale, alpha);
            drawImage(buttonblH, x, y + height - scale, scale, scale, alpha);
            drawImage(buttonbrH, x + width - scale, y + height - scale, scale, scale, alpha);
        } else {
            if (width > scale * 2) {
                drawImage(buttontop, x + scale - 2, y, width - scale * 2 + 4, scale, alpha);
                drawImage(buttonbot, x + scale - 2, y + height - scale - 1, width - scale * 2 + 4, scale + 1, alpha);
            }
            if (height > scale * 2) {
                drawImage(buttonleft, x, y + scale - 2, scale, height - scale * 2 + 4, alpha);
                drawImage(buttonright, x + width - scale, y + scale - 2, scale, height - scale * 2 + 4, alpha);
            }
            drawImage(buttontl, x, y, scale, scale, alpha);
            drawImage(buttontr, x + width - scale, y, scale, scale, alpha);
            drawImage(buttonbl, x, y + height - scale - 1, scale, scale + 1, alpha);
            drawImage(buttonbr, x + width - scale, y + height - scale - 1, scale, scale + 1, alpha);
        }
    }

    public void drawButtonTexturesFaded(
            float x, float y, float width, float height, int scale,
            boolean hovered, float alpha
    ) {
        drawButtonTextures(
                x, y, width, height, scale, hovered,
                buttontlH, buttontrH, buttonblH, buttonbrH,
                buttontopH, buttonbotH, buttonleftH, buttonrightH,
                buttontl, buttontr, buttonbl, buttonbr,
                buttontop, buttonbot, buttonleft, buttonright,
                1f - alpha
        );

        drawButtonTextures(
                x, y, width, height, scale, hovered,
                buttontlHd, buttontrHd, buttonblHd, buttonbrHd,
                buttontopHd, buttonbotHd, buttonleftHd, buttonrightHd,
                buttontld, buttontrd, buttonbld, buttonbrd,
                buttontopd, buttonbotd, buttonleftd, buttonrightd,
                alpha
        );
    }


    public void drawSliderBackground(float x, float y, float width, float height) {
        drawContext.blitSprite(GuiPipeline.TEXTURED, Identifier.withDefaultNamespace("widget/slider"), (int) sx(x), (int) sy(y), sw(width), sh(height));
    }

    public void drawSliderFade(float x, float y, float width, float height, int scale, float fade) {
        if (width > scale * 2 || height > scale * 2) {
            RenderUtils.drawRect(drawContext,
                    CustomColor.fromHexString("50352d").withAlpha(1f - fade),
                    sx(x + scale) - 1, sy(y + scale) - 1,
                    sw(width - scale * 2) + 2, sh(height - scale * 2) + 2);
            RenderUtils.drawRect(drawContext,
                    CustomColor.fromHexString("1b1b1c").withAlpha(fade),
                    sx(x + scale) - 1, sy(y + scale) - 1,
                    sw(width - scale * 2) + 2, sh(height - scale * 2) + 2);
        }
        drawButtonTextures(x, y, width, height, scale, false,
                sliderButtontl, sliderButtontr, sliderButtonbl, sliderButtonbr,
                sliderButtontop, sliderButtonbot, sliderButtonleft, sliderButtonright,
                sliderButtontl, sliderButtontr, sliderButtonbl, sliderButtonbr,
                sliderButtontop, sliderButtonbot, sliderButtonleft, sliderButtonright, 1f - fade);
        drawButtonTextures(x, y, width, height, scale, false,
                sliderButtontlDark, sliderButtontrDark, sliderButtonblDark, sliderButtonbrDark,
                sliderButtontopDark, sliderButtonbotDark, sliderButtonleftDark, sliderButtonrightDark,
                sliderButtontlDark, sliderButtontrDark, sliderButtonblDark, sliderButtonbrDark,
                sliderButtontopDark, sliderButtonbotDark, sliderButtonleftDark, sliderButtonrightDark, fade);
    }

    private static final Identifier GENERIC_CONTAINER_TEX = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int GENERIC_W  = 256;
    private static final int GENERIC_H  = 256;

    public void drawVanillaPanel(float x, float y, float width, float height, int scale) {
        drawVanillaPanel(x, y, width, height, scale, 1f);
    }

    public void drawVanillaPanel(float x, float y, float width, float height, int scale, float alpha) {
        int tw = GENERIC_W, th = GENERIC_H;

        int uvWH = 4;

        /*
         * OUTER
         * */
        // corners
        drawImageExact(GENERIC_CONTAINER_TEX, x, y, scale, scale, 0, 0, uvWH, uvWH, tw, th, alpha); // TL
        drawImageExact(GENERIC_CONTAINER_TEX, x + width - scale, y, scale, scale, 172, 0, uvWH, uvWH, tw, th, alpha); // TR
        drawImageExact(GENERIC_CONTAINER_TEX, x, y + height - scale, scale, scale, 0, 218, uvWH, uvWH, tw, th, alpha); // BL
        drawImageExact(GENERIC_CONTAINER_TEX, x + width - scale, y + height - scale, scale, scale, 172, 218, uvWH, uvWH, tw, th, alpha); // BR

        // fill
        drawImageExact(GENERIC_CONTAINER_TEX, x + scale - 1, y + scale - 1, width - 2 * scale + 2, height - 2 * scale + 2, 4, 4, 1, 1, tw, th, alpha);

        // top/bot edges
        drawImageExact(GENERIC_CONTAINER_TEX, x + scale - 2, y, width- 2 * scale + 4, scale, 4, 0, 1, uvWH, tw, th, alpha);
        drawImageExact(GENERIC_CONTAINER_TEX, x + scale - 2, y + height - scale, width - 2 * scale + 4, scale, 4, 218,  1, uvWH, tw, th, alpha);

        // left/right edges
        drawImageExact(GENERIC_CONTAINER_TEX, x, y + scale - 2, scale, height - 2 * scale + 4, 0, 4, uvWH, 1, tw, th, alpha);
        drawImageExact(GENERIC_CONTAINER_TEX, x + width - scale, y + scale - 2, scale, height - 2 * scale + 4, 172, 4, uvWH, 1, tw, th, alpha);
    }

    public void drawVanillaPanel(float x, float y, float width, float height, int scale, int leftOffset, int rightOffset, int topOffset, int botOffset) {
        int tw = GENERIC_W, th = GENERIC_H;

        int uvWH = 4;

        drawVanillaPanel(x, y, width, height, scale);

        /*
         * INNER
         * */
        // corners
        drawImageExact(GENERIC_CONTAINER_TEX, x + leftOffset, y + topOffset, scale, scale, 6, 16, uvWH, uvWH, tw, th); // TL
        drawImageExact(GENERIC_CONTAINER_TEX, x + width - scale - rightOffset, y + topOffset, scale, scale, 166, 16, uvWH, uvWH, tw, th); // TR
        drawImageExact(GENERIC_CONTAINER_TEX, x + leftOffset, y + height - scale - botOffset, scale, scale, 6, 125, uvWH, uvWH, tw, th); // BL
        drawImageExact(GENERIC_CONTAINER_TEX, x + width - scale - rightOffset, y + height - scale - botOffset, scale, scale, 166, 125, uvWH, uvWH, tw, th); // BR

        // fill
        drawImageExact(GENERIC_CONTAINER_TEX, x + scale + leftOffset, y + scale + topOffset, width - leftOffset - rightOffset - scale * 2, height - topOffset - botOffset - scale * 2, 16, 20, 1, 1, tw, th);

        // top/bot edges
        drawImageExact(GENERIC_CONTAINER_TEX, x + scale + leftOffset, y + topOffset, width - leftOffset - rightOffset - scale * 2, scale, 8, 16, 1, uvWH, tw, th);
        drawImageExact(GENERIC_CONTAINER_TEX, x + scale + leftOffset, y + height - scale - botOffset, width - leftOffset - rightOffset - scale * 2, scale, 8, 125,  1, uvWH, tw, th);

        // left/right edges
        drawImageExact(GENERIC_CONTAINER_TEX, x + leftOffset, y + scale + topOffset, scale, height - topOffset - botOffset - scale * 2, 6, 21, uvWH, 1, tw, th);
        drawImageExact(GENERIC_CONTAINER_TEX, x + width - scale - rightOffset, y + scale + topOffset, scale, height - topOffset - botOffset - scale * 2, 166, 21, uvWH, 1, tw, th);
    }

    public void drawNineSlice(float x, float y, float width, float height, int scale, Identifier l, Identifier r, Identifier t, Identifier b, Identifier tl, Identifier tr, Identifier bl, Identifier br, CustomColor fillColor) {
        if(width > scale * 2 || height > scale * 2) {
            RenderUtils.drawRect(
                    drawContext,
                    fillColor,
                    sx(x + scale) - 1, sy(y + scale) - 1,
                    sw(width - scale * 2) + 2, sh(height - scale * 2) + 2
            );
        }

        if (width > scale * 2) {
            if(t != null) drawImage(t, x + scale - 2, y, width - scale * 2 + 4, scale);
            if(b != null) drawImage(b, x + scale - 2, y + height - scale, width - scale * 2 + 4, scale);
        }
        if (height > scale * 2) {
            if(l != null) drawImage(l, x, y + scale - 2, scale, height - scale * 2 + 4);
            if(r != null) drawImage(r, x + width - scale, y + scale - 2, scale, height - scale * 2 + 4);
        }
        if(tl != null) drawImage(tl, x, y, scale, scale);
        if(tr != null) drawImage(tr, x + width - scale, y, scale, scale);
        if(bl != null) drawImage(bl, x, y + height - scale, scale, scale);
        if(br != null) drawImage(br, x + width - scale, y + height - scale, scale, scale);
    }

    public void drawProgressBar(float x, float y, float width, float height, float textScale, float progress, Identifier progressTexture, GuiGraphicsExtractor context) {
        drawProgressBar(x, y, width, height, textScale, progress, progressTexture, context, false);
    }

    public void drawProgressBar(float x, float y, float width, float height, float textScale, float progress, Identifier progressTexture, GuiGraphicsExtractor context, boolean chroma) {
        drawRect(x, y, width, height, getVanillaPanelBgColor());

        float clampedProgress = Math.max(0f, Math.min(1f, progress));
        context.enableScissor((int) sx(x), (int) sy(y), getProgressScissorRight(x, width, clampedProgress), (int) sy(y + height));
        if(chroma) {
            RenderUtils.drawTexturedRect(
                    drawContext,
                    progressTexture,
                    getRainbowColor(7f, 0),
                    sx(x), sy(y),
                    sw(width), sh(height),
                    0, 0,
                    sw(width), sh(height),
                    sw(width), sh(height)
            );
        } else drawImage(progressTexture, x, y, width, height);
        context.disableScissor();

        drawRectBorders(x, y, width, height, getVanillaPanelBorderColor());
        drawCenteredText(String.format("%.2f%%", clampedProgress * 100), x + width / 2f, y + height / 2f + 2, CustomColor.fromHexString("FFFFFF"), textScale);
    }

    public void drawProgressBar(float x, float y, float width, float height, float textScale, float progress, Identifier border, Identifier background, Identifier progressTexture, GuiGraphicsExtractor context) {
        drawProgressBar(x, y, width, height, textScale, progress, border, background, progressTexture, context, false);
    }

    public void drawProgressBar(float x, float y, float width, float height, float textScale, float progress, Identifier border, Identifier background, Identifier progressTexture, GuiGraphicsExtractor context, boolean chroma) {
        drawImage(background, x, y, width, height);

        float clampedProgress = Math.max(0f, Math.min(1f, progress));
        context.enableScissor((int) sx(x), (int) sy(y), getProgressScissorRight(x, width, clampedProgress), (int) sy(y + height));
        if(chroma) {
            RenderUtils.drawTexturedRect(
                    drawContext,
                    progressTexture,
                    getRainbowColor(7f, 0),
                    sx(x), sy(y),
                    sw(width), sh(height),
                    0, 0,
                    sw(width), sh(height),
                    sw(width), sh(height)
            );
        } else drawImage(progressTexture, x, y, width, height);
        context.disableScissor();

        drawImage(border, x, y, width, height);
        drawCenteredText(String.format("%.2f%%", clampedProgress * 100), x + width / 2f, y + height / 2f + 2, CustomColor.fromHexString("FFFFFF"), textScale);
    }

    private int getProgressScissorRight(float x, float width, float progress) {
        float left = sx(x);
        int drawnWidth = sw(width);
        if (progress >= 1f) return (int) Math.ceil(left + drawnWidth);
        return (int) Math.round(left + drawnWidth * progress);
    }

    public static CustomColor getRainbowColor(float speed, float offset) {
        float hue = (System.currentTimeMillis() % (int)(speed * 1000)) / (speed * 1000f);
        hue += offset;
        hue %= 1.0f;

        int rgb = Color.HSBtoRGB(hue, 1.0f, 0.75f);
        return CustomColor.fromInt(rgb & 0xFFFFFF);
    }

    private static final Identifier BUTTON_TEX = Identifier.withDefaultNamespace("textures/gui/sprites/widget/button.png");
    private static final Identifier BUTTON_HIGHLIGHTED_TEX = Identifier.withDefaultNamespace("textures/gui/sprites/widget/button_highlighted.png");

    private static CustomColor cachedSepNormal = null;
    private static CustomColor cachedSepHovered = null;
    private static CustomColor cachedSepNormalDark = null;
    private static CustomColor cachedSepHoveredDark = null;
    private static CustomColor cachedPanelBg = null;
    private static CustomColor cachedPanelBorder = null;
    private static ContainerButtonColors cachedContainerButtonColors = null;
    private static final ContainerButtonColors DARK_CONTAINER_BUTTON_COLORS = new ContainerButtonColors(
            CustomColor.fromHexString("444448"),
            CustomColor.fromHexString("202022"),
            CustomColor.fromHexString("0E0F0F"),
            CustomColor.fromHexString("3D3D3F"),
            CustomColor.fromHexString("6A6A71"));
    private static final ContainerButtonColors LIGHT_CONTAINER_BUTTON_COLORS = new ContainerButtonColors(
            CustomColor.fromHexString("CCA76F"),
            CustomColor.fromHexString("4F342C"),
            CustomColor.fromHexString("BC865B"),
            CustomColor.fromHexString("D8B47F"),
            CustomColor.fromHexString("F0D5AC"));

    public static void clearSeparatorCache() {
        cachedSepNormal = null;
        cachedSepHovered = null;
        cachedSepNormalDark = null;
        cachedSepHoveredDark = null;
        cachedPanelBg = null;
        cachedPanelBorder = null;
        cachedContainerButtonColors = null;
    }

    /**
     * Returns the separator line color derived from the resource pack's button sprites
     * so it harmonises with drawButton on any texture pack.
     * Normal: center of widget/button.png darkened slightly.
     * Hovered: center of widget/button_highlighted.png darkened slightly.
     */
    public static CustomColor getVanillaSeparatorColor(boolean hovered) {
        if (cachedSepNormal == null || cachedSepHovered == null) {
            int[] normal = sampleSpriteCenter(BUTTON_TEX);
            int[] highlighted = sampleSpriteCenter(BUTTON_HIGHLIGHTED_TEX);
            if (normal == null) normal = new int[]{166, 138, 115};
            if (highlighted == null) highlighted = normal;
            cachedSepNormal = toColor(normal, 1f);
            cachedSepHovered = toColor(highlighted, 1f);
        }
        return hovered ? cachedSepHovered : cachedSepNormal;
    }

    public static CustomColor getVanillaDarkSeparatorColor(boolean hovered) {
        if (cachedSepNormalDark == null || cachedSepHoveredDark == null) {
            int[] normal = sampleSpriteNotCenterButAtThePositionForTheDarkerColor(BUTTON_TEX);
            int[] highlighted = sampleSpriteNotCenterButAtThePositionForTheDarkerColor(BUTTON_HIGHLIGHTED_TEX);
            if (normal == null) normal = new int[]{166, 138, 115};
            if (highlighted == null) highlighted = normal;
            cachedSepNormalDark = toColor(normal, 1f);
            cachedSepHoveredDark = toColor(highlighted, 1f);
        }
        return hovered ? cachedSepHoveredDark : cachedSepNormalDark;
    }

    private static CustomColor toColor(int[] rgb, float factor) {
        return CustomColor.fromHexString(String.format("%02X%02X%02X",
                Math.min(255, (int)(rgb[0] * factor)),
                Math.min(255, (int)(rgb[1] * factor)),
                Math.min(255, (int)(rgb[2] * factor))));
    }

    // Reads the second-outermost pixel from the left edge of a GUI sprite using NativeImage.
    // Returns [R, G, B] (0-255) or null on failure.
    private static int[] sampleSpriteCenter(Identifier id) {
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(id);
            if (res.isEmpty()) return null;
            try (var is = res.get().open();
                 NativeImage img = NativeImage.read(is)) {
                // Pixel format is ABGR (little-endian RGBA): lowest byte = R.
                int c = ((NativeImageInvoker) (Object) img).invokeGetColor(1, img.getHeight() / 2);
                return new int[]{c & 0xFF, (c >> 8) & 0xFF, (c >> 16) & 0xFF};
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static int[] sampleSpriteNotCenterButAtThePositionForTheDarkerColor(Identifier id) {
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(id);
            if (res.isEmpty()) return null;
            try (var is = res.get().open();
                 NativeImage img = NativeImage.read(is)) {
                // Pixel format is ABGR (little-endian RGBA): lowest byte = R.
                int c = ((NativeImageInvoker) (Object) img).invokeGetColor(2, 2);
                return new int[]{c & 0xFF, (c >> 8) & 0xFF, (c >> 16) & 0xFF};
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static int[] sampleSpriteAt(Identifier id, int u, int v) {
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(id);
            if (res.isEmpty()) return null;
            try (var is = res.get().open();
                 NativeImage img = NativeImage.read(is)) {
                int c = ((NativeImageInvoker) (Object) img).invokeGetColor(u, v);
                return new int[]{c & 0xFF, (c >> 8) & 0xFF, (c >> 16) & 0xFF};
            }
        } catch (Exception ignored) {}
        return null;
    }

    public static CustomColor getVanillaPanelBgColor() {
        if (cachedPanelBg == null) {
            int[] px = sampleSpriteAt(GENERIC_CONTAINER_TEX, 16, 20);
            if (px == null) px = new int[]{198, 198, 198};
            cachedPanelBg = toColor(px, 1f);
            cachedPanelBorder = toColor(px, 0.6f);
        }
        return cachedPanelBg;
    }

    public static CustomColor getVanillaPanelBorderColor() {
        getVanillaPanelBgColor();
        return cachedPanelBorder;
    }

    public static boolean isVanillaPanelDark() {
        int[] px = sampleSpriteAt(GENERIC_CONTAINER_TEX, 16, 20);
        if (px == null) return false;
        float lum = 0.299f * px[0] + 0.587f * px[1] + 0.114f * px[2];
        return lum < 100f;
    }

    private static ContainerButtonColors getContainerButtonColors() {
        if (cachedContainerButtonColors == null) {
            int[] fill = sampleSpriteAt(GENERIC_CONTAINER_TEX, 16, 20);
            int[] topBorder = sampleSpriteAt(GENERIC_CONTAINER_TEX, 8, 16);
            int[] bottom = sampleSpriteAt(GENERIC_CONTAINER_TEX, 8, 20);
            if (fill == null) fill = new int[]{204, 167, 111};
            if (topBorder == null) topBorder = new int[]{79, 52, 44};
            if (bottom == null) bottom = new int[]{188, 134, 91};
            CustomColor fillColor = toColor(fill, 1f);
            cachedContainerButtonColors = new ContainerButtonColors(
                    fillColor,
                    toColor(topBorder, 1f),
                    toColor(bottom, 1f),
                    brightenContainerButtonFill(fillColor),
                    brightenContainerButtonHover(fillColor));
        }
        return cachedContainerButtonColors;
    }

    public static CustomColor getVanillaPanelButtonOutlineColor() {
        return getContainerButtonColors().topBorder();
    }

    public static CustomColor getVanillaPanelButtonFillColor() {
        return getContainerButtonColors().fill();
    }

    private static CustomColor brightenContainerButtonFill(CustomColor color) {
        int rgb = color.asInt();
        int red = rgb >> 16 & 0xFF;
        int green = rgb >> 8 & 0xFF;
        int blue = rgb & 0xFF;
        float[] hsb = Color.RGBtoHSB(red, green, blue, null);
        float saturationWeight = Math.clamp(hsb[1] / 0.45f, 0f, 1f);
        float saturation = hsb[1] * (1.05f - 0.15f * saturationWeight);
        float brightness = Math.clamp(hsb[2] + (14f - 2f * saturationWeight) / 255f, 0f, 1f);
        return CustomColor.fromInt(Color.HSBtoRGB(hsb[0] - 0.001f * saturationWeight, saturation, brightness) & 0xFFFFFF);
    }

    private static CustomColor brightenContainerButtonHover(CustomColor color) {
        int rgb = color.asInt();
        int red = rgb >> 16 & 0xFF;
        int green = rgb >> 8 & 0xFF;
        int blue = rgb & 0xFF;
        float[] hsb = Color.RGBtoHSB(red, green, blue, null);
        float saturationWeight = Math.clamp(hsb[1] / 0.45f, 0f, 1f);
        float saturation = Math.max(0f, (hsb[1] - 0.055f) * 0.705f);
        float brightness = Math.clamp(hsb[2] + (42f - 6f * saturationWeight) / 255f, 0f, 1f);
        return CustomColor.fromInt(Color.HSBtoRGB(hsb[0] + 0.00015f * saturationWeight, saturation, brightness) & 0xFFFFFF);
    }

    private record ContainerButtonColors(CustomColor fill, CustomColor topBorder, CustomColor bottom,
                                         CustomColor highlight, CustomColor hoverBorder) {}
}
