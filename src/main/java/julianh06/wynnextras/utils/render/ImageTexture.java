package julianh06.wynnextras.utils.render;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.nio.ByteOrder;

public final class ImageTexture extends TextureProvider2d {
    private final int width;
    private final int height;
    private final int[] pixels;

    private ImageTexture(NativeImage image) {
        width = image.getWidth();
        height = image.getHeight();
        pixels = image.getPixelsABGR();
    }

    public static void register(Identifier id, NativeImage image) {
        try (image) {
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ImageTexture(image));
        }
    }

    @Override
    public TextureContents prepareState(ResourceManager resources, Identifier id) {
        NativeImage image = new NativeImage(width, height, false);
        image.getPixelBytes().order(ByteOrder.nativeOrder()).asIntBuffer().put(pixels);
        return new TextureContents(image, null);
    }
}
