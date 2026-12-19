package julianh06.wynnextras.utils.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.BindGroupLayouts;
import julianh06.wynnextras.core.WynnExtras;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.GlyphVisitor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.ColoredRectangleRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Component;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.joml.Matrix3x2f;

/**
 * Subpixel text rendering to make text look less choppy at non integer scales.
 * Use this instead of DrawContext.drawText and DrawContext.drawTextWithShadow and supply same args along with context
 */
public final class SubpixTextRenderer {
    public static final GuiPipeline PIPELINE = GuiPipeline.of(() ->
            RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(WynnExtras.MOD_ID, "pipeline/subpix_gui_text"))
                    .withVertexShader(Identifier.fromNamespaceAndPath(WynnExtras.MOD_ID, "core/subpix_text"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath(WynnExtras.MOD_ID, "core/subpix_text"))
                    .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                    .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                    .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR)
                    .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(java.util.Optional.empty())
                    .build());

    private SubpixTextRenderer() {}

    public static boolean supports(GuiPipeline pipeline) {
        return pipeline == GuiPipeline.TEXT;
    }

    // Wrappers
    public static void drawText(GuiGraphicsExtractor context, Font renderer, FormattedCharSequence text, float x, float y, int color, boolean shadow) {
        if (ARGB.alpha(color) == 0) {
            return;
        }

        boolean useSubpixel = text.accept((index, style, codePoint) ->
                !isWynnShaderColor(style.getColor() == null ? color : style.getColor().getValue()));

        GuiRenderState state = context.guiRenderState;
        Matrix3x2f pose = new Matrix3x2f(context.pose());
        ScreenRectangle scissor = context.scissorStack.peek();

        Font.PreparedText glyphs = renderer.prepareText(text, x, y, color, shadow, false, 0);
        ScreenRectangle bounds = glyphs.bounds();

        if (bounds == null) {
            return;
        }

        bounds = bounds.transformMaxBounds(pose);
        
        if (scissor != null) {
            bounds = scissor.intersection(bounds);
        }

        if (bounds == null) {
            return;
        }

        state.addGuiElement(new ColoredRectangleRenderState(
                GuiPipeline.DEFAULT, TextureSetup.noTexture(), new Matrix3x2f(),
                bounds.left(), bounds.top(), bounds.right(), bounds.bottom(),
                0, 0, null));

        Font.GlyphVisitor drawer = new GlyphVisitor() {
            @Override
            public void acceptGlyph(TextRenderable.Styled glyph) {
                state.addGlyphToCurrentLayer(SubpixGlyphRenderState.of(pose, glyph, scissor, useSubpixel));
            }

            @Override
            public void acceptEffect(TextRenderable rectangle) {
                state.addGlyphToCurrentLayer(SubpixGlyphRenderState.of(pose, rectangle, scissor, useSubpixel));
            }
        };

        glyphs.visit(drawer);
    }

    private static boolean isWynnShaderColor(int color) {
        return switch (color & 0xFFFFFF) {
            case 0x00F000, 0x00F004, 0x00F008, 0x00F00C, 0x00F010,
                 0x00F014, 0x00F018, 0x00F01C, 0x00F020, 0x00F024 -> true;
            default -> false;
        };
    }

    public static void drawText(GuiGraphicsExtractor context, Font renderer, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
        drawText(context, renderer, text, (float) x, (float) y, color, shadow);
    }

    public static void drawText(GuiGraphicsExtractor context, Font renderer, Component text, int x, int y, int color, boolean shadow) {
        drawText(context, renderer, text.getVisualOrderText(), x, y, color, shadow);
    }

    public static void drawText(GuiGraphicsExtractor context, Font renderer, String text, int x, int y, int color, boolean shadow) {
        drawText(context, renderer, Language.getInstance().getVisualOrder(FormattedText.of(text)), x, y, color, shadow);
    }

    public static void drawText(GuiGraphicsExtractor context, Font renderer, Component text, float x, float y, int color, boolean shadow) {
        drawText(context, renderer, text.getVisualOrderText(), x, y, color, shadow);
    }

    public static void drawText(GuiGraphicsExtractor context, Font renderer, String text, float x, float y, int color, boolean shadow) {
        drawText(context, renderer, Language.getInstance().getVisualOrder(FormattedText.of(text)), x, y, color, shadow);
    }

    public static void drawTextWithShadow(GuiGraphicsExtractor context, Font renderer, FormattedCharSequence text, int x, int y, int color) {
        drawText(context, renderer, text, x, y, color, true);
    }

    public static void drawTextWithShadow(GuiGraphicsExtractor context, Font renderer, Component text, int x, int y, int color) {
        drawText(context, renderer, text, x, y, color, true);
    }

    public static void drawTextWithShadow(GuiGraphicsExtractor context, Font renderer, String text, int x, int y, int color) {
        drawText(context, renderer, text, x, y, color, true);
    }

    public static void drawCenteredTextWithShadow(GuiGraphicsExtractor context, Font renderer, FormattedCharSequence text, int centerX, int y, int color) {
        drawTextWithShadow(context, renderer, text, centerX - renderer.width(text) / 2, y, color);
    }

    public static void drawCenteredTextWithShadow(GuiGraphicsExtractor context, Font renderer, Component text, int centerX, int y, int color) {
        drawCenteredTextWithShadow(context, renderer, text.getVisualOrderText(), centerX, y, color);
    }

    public static void drawCenteredTextWithShadow(GuiGraphicsExtractor context, Font renderer, String text, int centerX, int y, int color) {
        drawTextWithShadow(context, renderer, text, centerX - renderer.width(text) / 2, y, color);
    }
}
