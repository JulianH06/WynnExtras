package julianh06.wynnextras.utils.render;

import net.minecraft.client.gui.GuiPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.render.TextureSetup;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;

// Render state
record SubpixGlyphRenderState(Matrix3x2fc pose, TextRenderable renderable, ScreenRectangle scissorArea, int glyphRect, boolean subpixel) implements GuiElementRenderState {
    private static final int FULL_BRIGHT = 0xF000F0;

    static SubpixGlyphRenderState of(Matrix3x2fc pose, TextRenderable renderable, ScreenRectangle scissorArea, boolean useSubpixel) {
        int rect = 0;
        boolean subpixel = useSubpixel && SubpixTextRenderer.supports(renderable.guiPipeline());
        
        if (subpixel) {
            rect = packGlyphRect(renderable);
        }

        return new SubpixGlyphRenderState(pose, renderable, scissorArea, rect, subpixel);
    }

    @Override
    public void buildVertices(VertexConsumer verts) {
        if (subpixel()) {
            renderable.render(new Matrix4f().mul(pose), verts, glyphRect, true);
        } else {
            renderable.render(new Matrix4f().mul(pose), verts, FULL_BRIGHT, true);
        }
    }

    @Override
    public GuiPipeline pipeline() {
        if (subpixel()) {
            return SubpixTextRenderer.PIPELINE;
        } else {
            return renderable.guiPipeline();
        }
    }

    @Override
    public TextureSetup textureSetup() {
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

        if (subpixel()) {
            return TextureSetup.singleTexture(renderable.textureView(), sampler);
        } else {
            return TextureSetup.singleTextureWithLightmap(renderable.textureView(), sampler);
        }
    }

    @Override
    public ScreenRectangle bounds() {
        return null;
    }

    // Find atlas textel bounds to prevent sampling outside of glyph texture
    private static int packGlyphRect(TextRenderable renderable) {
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
        public VertexConsumer setUv(float u, float v) {
            minU = Math.min(minU, u);
            minV = Math.min(minV, v);
            maxU = Math.max(maxU, u);
            maxV = Math.max(maxV, v);
            return this;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
