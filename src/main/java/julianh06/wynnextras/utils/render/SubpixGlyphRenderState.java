package julianh06.wynnextras.utils.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.font.TextDrawable;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;

// Render state
record SubpixGlyphRenderState(Matrix3x2fc pose, TextDrawable renderable, ScreenRect scissorArea, int glyphRect) implements SimpleGuiElementRenderState {
    private static final int FULL_BRIGHT = 0xF000F0;

    static SubpixGlyphRenderState of(Matrix3x2fc pose, TextDrawable renderable, ScreenRect scissorArea) {
        int rect = 0;
        
        if (SubpixTextRenderer.supports(renderable.getPipeline())) {
            rect = packGlyphRect(renderable);
        }

        return new SubpixGlyphRenderState(pose, renderable, scissorArea, rect);
    }

    @Override
    public void setupVertices(VertexConsumer verts) {
        if (subpixel()) {
            renderable.render(new Matrix4f().mul(pose), verts, glyphRect, true);
        } else {
            renderable.render(new Matrix4f().mul(pose), verts, FULL_BRIGHT, true);
        }
    }

    private boolean subpixel() {
        return SubpixTextRenderer.supports(renderable.getPipeline());
    }

    @Override
    public RenderPipeline pipeline() {
        if (subpixel()) {
            return SubpixTextRenderer.PIPELINE;
        } else {
            return renderable.getPipeline();
        }
    }

    @Override
    public TextureSetup textureSetup() {
        var sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

        if (subpixel()) {
            return TextureSetup.of(renderable.textureView(), sampler);
        } else {
            return TextureSetup.withLightmap(renderable.textureView(), sampler);
        }
    }

    @Override
    public ScreenRect bounds() {
        return null;
    }

    // Find atlas textel bounds to prevent sampling outside of glyph texture
    private static int packGlyphRect(TextDrawable renderable) {
        UvBounds uv = new UvBounds();
        renderable.render(new Matrix4f(), uv, 0, true);

        if (uv.minU > uv.maxU) {
            return 0;
        }

        GpuTextureView view = renderable.textureView();
        int width = view.getWidth(0);
        int height = view.getHeight(0);

        if (width > 256 || height > 256) {
            return 0;
        }

        // Round to bounds
        int minX = (int) Math.floor(uv.minU * width);
        int minY = (int) Math.floor(uv.minV * height);
        int w = (int) Math.ceil(uv.maxU * width) - minX;
        int h = (int) Math.ceil(uv.maxV * height) - minY;

        if (minX < 0 || minY < 0 || minX > 255 || minY > 255 || w < 1 || h < 1 || w > 127 || h > 127) {
            return 0;
        }

        int packedX = minX | (w << 8);
        int packedY = minY | (h << 8);
        
        return packedX | (packedY << 16);
    }

    private static final class UvBounds implements VertexConsumer {
        float minU = Float.POSITIVE_INFINITY;
        float minV = Float.POSITIVE_INFINITY;
        float maxU = Float.NEGATIVE_INFINITY;
        float maxV = Float.NEGATIVE_INFINITY;

        @Override
        public VertexConsumer texture(float u, float v) {
            minU = Math.min(minU, u);
            minV = Math.min(minV, v);
            maxU = Math.max(maxU, u);
            maxV = Math.max(maxV, v);
            return this;
        }

        @Override
        public VertexConsumer vertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer color(int argb) {
            return this;
        }

        @Override
        public VertexConsumer overlay(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer light(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer lineWidth(float width) {
            return this;
        }
    }
}
