package julianh06.wynnextras.mixin;

import julianh06.wynnextras.utils.UI.WEScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.components.WidgetTooltipHolder;
import net.minecraft.client.gui.components.AbstractWidget;
import org.joml.Vector2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractWidget.class)
public abstract class ClickableWidgetTooltipMixin {
    @Redirect(method = "extractTooltipForNextRenderPass", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/WidgetTooltipHolder;refreshTooltipForNextRenderPass(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIZZLnet/minecraft/client/gui/navigation/ScreenRectangle;)V"))
    private void renderScaledTooltip(WidgetTooltipHolder tooltip, GuiGraphicsExtractor context, int mouseX, int mouseY,
            boolean hovered, boolean focused, ScreenRectangle bounds) {
        if (!(Minecraft.getInstance().gui.screen() instanceof WEScreen)) {
            tooltip.refreshTooltipForNextRenderPass(context, mouseX, mouseY, hovered, focused, bounds);
            return;
        }
        Vector2f position = context.pose().transformPosition(mouseX, mouseY, new Vector2f());
        tooltip.refreshTooltipForNextRenderPass(context, Math.round(position.x), Math.round(position.y), hovered, focused,
                bounds.transformAxisAligned(context.pose()));
    }
}
