package julianh06.wynnextras.utils.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.mixin.Invoker.GuiRenderStateInvoker;
import net.minecraft.client.font.TextDrawable;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.font.TextRenderer.GlyphDrawer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import net.minecraft.util.Language;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import org.joml.Matrix3x2f;

/**
 * Subpixel text rendering to make text look less choppy at non integer scales.
 * Use this instead of DrawContext.drawText and DrawContext.drawTextWithShadow and supply same args along with context
 */
public final class SubpixTextRenderer {
    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.GUI_TEXT_SNIPPET, RenderPipelines.FOG_SNIPPET)
                    .withLocation(Identifier.of(WynnExtras.MOD_ID, "pipeline/subpix_gui_text"))
                    .withVertexShader(Identifier.of(WynnExtras.MOD_ID, "core/subpix_text"))
                    .withFragmentShader(Identifier.of(WynnExtras.MOD_ID, "core/subpix_text"))
                    .withSampler("Sampler0")
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build()
    );
                
    private SubpixTextRenderer() {}
    
    // Check 
    public static boolean supports(RenderPipeline pipeline) {
        return pipeline == RenderPipelines.GUI_TEXT;
    }

    // Wrappers
    public static void drawText(DrawContext context, TextRenderer renderer, OrderedText text, float x, float y, int color, boolean shadow) {
        if (ColorHelper.getAlpha(color) == 0) {
            return;
        }

        GuiRenderState state = context.state;
        Matrix3x2f pose = new Matrix3x2f(context.getMatrices());
        ScreenRect scissor = context.scissorStack.peekLast();

        TextRenderer.GlyphDrawable glyphs = renderer.prepare(text, x, y, color, shadow, false, 0);
        ScreenRect bounds = glyphs.getScreenRect();

        if (bounds == null) {
            return;
        }

        bounds = bounds.transformEachVertex(pose);
        
        if (scissor != null) {
            bounds = scissor.intersection(bounds);
        }

        if (bounds == null) {
            return;
        }

        // Follow vanilla's logic
        final ScreenRect layerBounds = bounds;
        GuiRenderStateInvoker layers = (GuiRenderStateInvoker)state;

        if (!layers.wynnextras$findAndGoToLayerToAdd((GuiElementRenderState) () -> layerBounds)) {
            return;
        }

        TextRenderer.GlyphDrawer drawer = new GlyphDrawer() {
            @Override
            public void drawGlyph(TextDrawable.DrawnGlyphRect glyph) {
                draw(glyph);
            }

            @Override
            public void drawRectangle(TextDrawable rectangle) {
                draw(rectangle);
            }

            private void draw(TextDrawable drawable) {
                state.addPreparedTextElement(SubpixGlyphRenderState.of(pose, drawable, scissor));
            }
        };

        glyphs.draw(drawer);
        layers.wynnextras$onElementAdded(layerBounds);
    }

    public static void drawText(DrawContext context, TextRenderer renderer, OrderedText text, int x, int y, int color, boolean shadow) {
        drawText(context, renderer, text, (float) x, (float) y, color, shadow);
    }

    public static void drawText(DrawContext context, TextRenderer renderer, Text text, int x, int y, int color, boolean shadow) {
        drawText(context, renderer, text.asOrderedText(), x, y, color, shadow);
    }

    public static void drawText(DrawContext context, TextRenderer renderer, String text, int x, int y, int color, boolean shadow) {
        drawText(context, renderer, Language.getInstance().reorder(StringVisitable.plain(text)), x, y, color, shadow);
    }

    public static void drawText(DrawContext context, TextRenderer renderer, Text text, float x, float y, int color, boolean shadow) {
        drawText(context, renderer, text.asOrderedText(), x, y, color, shadow);
    }

    public static void drawText(DrawContext context, TextRenderer renderer, String text, float x, float y, int color, boolean shadow) {
        drawText(context, renderer, Language.getInstance().reorder(StringVisitable.plain(text)), x, y, color, shadow);
    }

    public static void drawTextWithShadow(DrawContext context, TextRenderer renderer, OrderedText text, int x, int y, int color) {
        drawText(context, renderer, text, x, y, color, true);
    }

    public static void drawTextWithShadow(DrawContext context, TextRenderer renderer, Text text, int x, int y, int color) {
        drawText(context, renderer, text, x, y, color, true);
    }

    public static void drawTextWithShadow(DrawContext context, TextRenderer renderer, String text, int x, int y, int color) {
        drawText(context, renderer, text, x, y, color, true);
    }

    public static void drawCenteredTextWithShadow(DrawContext context, TextRenderer renderer, OrderedText text, int centerX, int y, int color) {
        drawTextWithShadow(context, renderer, text, centerX - renderer.getWidth(text) / 2, y, color);
    }

    public static void drawCenteredTextWithShadow(DrawContext context, TextRenderer renderer, Text text, int centerX, int y, int color) {
        drawCenteredTextWithShadow(context, renderer, text.asOrderedText(), centerX, y, color);
    }

    public static void drawCenteredTextWithShadow(DrawContext context, TextRenderer renderer, String text, int centerX, int y, int color) {
        drawTextWithShadow(context, renderer, text, centerX - renderer.getWidth(text) / 2, y, color);
    }
}
