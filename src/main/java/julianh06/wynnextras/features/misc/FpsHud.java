package julianh06.wynnextras.features.misc;

import net.minecraft.resources.Identifier;
import julianh06.wynnextras.utils.render.SubpixTextRenderer;

import julianh06.wynnextras.config.WynnExtrasConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.DeltaTracker;

public class FpsHud {
    public static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("wynnextras", "fps_hud"), graphics -> FpsHud.render(graphics, graphics.deltaTracker()));
    }

    private static void render(GuiGraphicsExtractor ctx, DeltaTracker tickCounter) {
        WynnExtrasConfig config = WynnExtrasConfig.INSTANCE;
        if (!config.fpsHudEnabled) return;

        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.gui.hud.isHidden()) return;

        String text = "FPS: " + client.getFps();
        Integer override = config.hudColorOverrides.get("fps");
        int color = override != null ? override | 0xFF000000 : 0xFFFFFFFF;

        ctx.pose().pushMatrix();
        ctx.pose().translate(config.fpsHudX, config.fpsHudY);
        ctx.pose().scale(config.fpsHudScale, config.fpsHudScale);
        SubpixTextRenderer.drawTextWithShadow(ctx, client.font, text, 0, 0, color);
        ctx.pose().popMatrix();
    }
}
