package julianh06.wynnextras.utils.render;

import net.minecraft.client.font.TextDrawable;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.ColoredQuadGuiElementRenderState;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.text.Text;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class BankStackCountRenderer {
    private record Count(int width, ScreenRect bounds, List<SubpixGlyphRenderState> glyphs) {}

    private static final Count[] counts = new Count[100];
    private static TextRenderer font;

    private BankStackCountRenderer() {}

    public static void clear() {
        Arrays.fill(counts, null);
        font = null;
    }

    private static Count prepare(int count) {
        String text = Integer.toString(count);
        var drawable = font.prepare(Text.literal(text).asOrderedText(), 0, 0, -1, true, false, 0);
        List<SubpixGlyphRenderState> glyphs = new ArrayList<>(4);
        drawable.draw(new TextRenderer.GlyphDrawer() {
            @Override public void drawGlyph(TextDrawable.DrawnGlyphRect glyph) {
                glyphs.add(SubpixGlyphRenderState.of(new Matrix3x2f(), glyph, null, true));
            }

            @Override public void drawRectangle(TextDrawable rectangle) {
                glyphs.add(SubpixGlyphRenderState.of(new Matrix3x2f(), rectangle, null, true));
            }
        });
        return new Count(font.getWidth(text), drawable.getScreenRect(), glyphs);
    }

    public static boolean draw(DrawContext ctx, TextRenderer renderer, int count, int x, int y) {
        if (count < 2 || count >= counts.length) return false;
        if (font != renderer) {
            clear();
            font = renderer;
        }
        Count label = counts[count];
        if (label == null) counts[count] = label = prepare(count);
        if (label.bounds == null) return true;
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices()).translate(x + 17 - label.width, y + 9);
        ScreenRect clip = ctx.scissorStack.peekLast();
        ScreenRect bounds = label.bounds.transformEachVertex(pose);
        if (clip != null) bounds = bounds.intersection(clip);
        if (bounds == null) return true;
        ctx.state.addSimpleElement(new ColoredQuadGuiElementRenderState(
                RenderPipelines.GUI, TextureSetup.empty(), new Matrix3x2f(),
                bounds.getLeft(), bounds.getTop(), bounds.getRight(), bounds.getBottom(), 0, 0, null));
        for (var glyph : label.glyphs) {
            ctx.state.addPreparedTextElement(new SubpixGlyphRenderState(
                    pose, glyph.renderable(), clip, glyph.glyphRect(), glyph.subpixel()));
        }
        return true;
    }
}
