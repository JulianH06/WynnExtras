package julianh06.wynnextras.utils.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import julianh06.wynnextras.core.WynnExtras;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * Subpixel image rendering so textures drawn at non integer scales don't look choppy
 */
public final class SubpixImageRenderer {
    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of(WynnExtras.MOD_ID, "pipeline/subpix_gui_textured"))
                    .withVertexShader(Identifier.of(WynnExtras.MOD_ID, "core/subpix_image"))
                    .withFragmentShader(Identifier.of(WynnExtras.MOD_ID, "core/subpix_image"))
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    // UV1 and UV2 carry the texel rect of the drawn region
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build()
    );

    private static final int MAX_TEXEL = Short.MAX_VALUE;

    private SubpixImageRenderer() {}

    public static boolean supports(RenderPipeline pipeline) {
        return pipeline == RenderPipelines.GUI_TEXTURED;
    }

    // Wrappers
    public static void drawTexture(DrawContext context,
                                   RenderPipeline pipeline,
                                   Identifier texture,
                                   float x, float y, float u, float v,
                                   float width, float height,
                                   int textureWidth, int textureHeight) {
        drawTexture(context, pipeline, texture, x, y, u, v, width, height, width, height, textureWidth, textureHeight, -1);
    }

    public static void drawTexture(DrawContext context,
                                   RenderPipeline pipeline,
                                   Identifier texture,
                                   float x, float y, float u, float v,
                                   float width, float height,
                                   int textureWidth, int textureHeight, int color) {
        drawTexture(context, pipeline, texture, x, y, u, v, width, height, width, height, textureWidth, textureHeight, color);
    }

    public static void drawTexture(DrawContext context,
                                   RenderPipeline pipeline, Identifier texture,
                                   float x, float y, float u, float v,
                                   float width, float height,
                                   float regionWidth, float regionHeight,
                                   int textureWidth, int textureHeight) {
        drawTexture(context, pipeline, texture, x, y, u, v, width, height, regionWidth, regionHeight, textureWidth, textureHeight, -1);
    }

    public static void drawTexture(DrawContext context,
                                   RenderPipeline pipeline,
                                   Identifier texture,
                                   float x, float y, float u, float v,
                                   float width, float height,
                                   float regionWidth, float regionHeight,
                                   int textureWidth, int textureHeight, int color) {
        if (!supports(pipeline)) {
            context.drawTexture(pipeline, texture, Math.round(x), Math.round(y), u, v,
                                Math.round(width), Math.round(height), Math.round(regionWidth), Math.round(regionHeight),
                                textureWidth, textureHeight, color);

            return;
        }

        drawTexturedQuad(context, pipeline, texture, x, y, x + width, y + height,
                         u / textureWidth, (u + regionWidth) / textureWidth,
                         v / textureHeight, (v + regionHeight) / textureHeight, color);
    }

    private static void drawTexturedQuad(DrawContext context, RenderPipeline pipeline, Identifier texture,
                                        float x1, float y1, float x2, float y2,
                                        float u1, float u2, float v1, float v2, int color) {
        
         if (x2 <= x1 || y2 <= y1) {
            return;
        }

        AbstractTexture tex = MinecraftClient.getInstance().getTextureManager().getTexture(texture);
        GpuTextureView view = tex.getGlTextureView();
        int texW = view.getWidth(0);
        int texH = view.getHeight(0);

        if (texW > MAX_TEXEL || texH > MAX_TEXEL) {
            return;
        }

        Matrix3x2f pose = new Matrix3x2f(context.getMatrices());

        // Texel rect of the region
        int minX = clampTexel((int) Math.floor(Math.min(u1, u2) * texW + 1e-3), texW);
        int maxX = clampTexel((int) Math.ceil(Math.max(u1, u2) * texW - 1e-3), texW);
        int minY = clampTexel((int) Math.floor(Math.min(v1, v2) * texH + 1e-3), texH);
        int maxY = clampTexel((int) Math.ceil(Math.max(v1, v2) * texH - 1e-3), texH);

        if (maxX <= minX || maxY <= minY) {
            return;
        }

        // Snap the image edges to the screen pixel grid so the border stays hard,
        // the inside is still filtered smoothly by the shader
        double guiScale = MinecraftClient.getInstance().getWindow().getScaleFactor();
        boolean axisAligned = pose.m01() == 0 && pose.m10() == 0 && pose.m00() > 0 && pose.m11() > 0;

        if (axisAligned && guiScale > 0) {
            float[] xs = snapEdges(x1, x2, pose.m00(), pose.m20(), guiScale);
            float[] ys = snapEdges(y1, y2, pose.m11(), pose.m21(), guiScale);
            x1 = xs[0];
            x2 = xs[1];
            y1 = ys[0];
            y2 = ys[1];
        }

        ScreenRect scissor = context.scissorStack.peekLast();

        context.state.addSimpleElement(new SubpixImageRenderState(
                pose, TextureSetup.of(view, tex.getSampler()),
                x1, y1, x2, y2,
                u1, u2, v1, v2,
                color, minX, minY, maxX, maxY, scissor,
                createBounds(x1, y1, x2, y2, pose, scissor)));
    }

    // Round both edges of one axis to whole screen pixels (at least one pixel apart), in local coordinates
    private static float[] snapEdges(float a, float b, float scale, float offset, double guiScale) {
        double pixelA = Math.round((a * scale + offset) * guiScale);
        double pixelB = Math.max(pixelA + 1, Math.round((b * scale + offset) * guiScale));

        return new float[] {
                (float) ((pixelA / guiScale - offset) / scale),
                (float) ((pixelB / guiScale - offset) / scale)
        };
    }

    private static int clampTexel(int value, int size) {
        return Math.max(0, Math.min(size, value));
    }

    private static ScreenRect createBounds(float x1, float y1, float x2, float y2,
                                                     Matrix3x2fc pose, ScreenRect scissor) {
        int left = (int) Math.floor(x1);
        int top = (int) Math.floor(y1);
        ScreenRect rect = new ScreenRect(left, top, (int) Math.ceil(x2) - left, (int) Math.ceil(y2) - top).transformEachVertex(pose);

        // boolean intersects;
        
        // if (scissor != null) {
            //     intersects = scissor.intersection(rect);
            // } else {
                //     return rect;
            // }
        
            return scissor != null ? scissor.intersection(rect) : rect;
    }

    private record SubpixImageRenderState(
            Matrix3x2fc pose, TextureSetup textureSetup,
            float x1, float y1, float x2, float y2,
            float u1, float u2, float v1, float v2, int color,
            int rectMinX, int rectMinY, int rectMaxX, int rectMaxY,
            ScreenRect scissorArea, ScreenRect bounds
    ) implements SimpleGuiElementRenderState {

        @Override
        public void setupVertices(VertexConsumer verts) {
            vertex(verts, x1, y1, u1, v1);
            vertex(verts, x1, y2, u1, v2);
            vertex(verts, x2, y2, u2, v2);
            vertex(verts, x2, y1, u2, v1);
        }

        private void vertex(VertexConsumer verts, float x, float y, float u, float v) {
            verts.vertex(pose, x, y)
                 .color(color)
                 .texture(u, v)
                 .overlay(rectMinX, rectMinY)
                 .light(rectMaxX, rectMaxY)
                 .normal(0, 0, 1);
        }

        @Override
        public RenderPipeline pipeline() {
            return PIPELINE;
        }
    }
}
