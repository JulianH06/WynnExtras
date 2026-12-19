package julianh06.wynnextras.mixin.BankOverlay;

import julianh06.wynnextras.duck.WidgetRenderAccess;
import julianh06.wynnextras.utils.text.StyledText;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.render.FontRenderer;
import julianh06.wynnextras.utils.render.HorizontalAlignment;
import julianh06.wynnextras.utils.render.TextShadow;
import julianh06.wynnextras.utils.render.VerticalAlignment;
import julianh06.wynnextras.features.inventory.BankOverlay;
import julianh06.wynnextras.features.inventory.BankOverlayType;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.components.Renderable;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
public abstract class DrawContextMixin implements WidgetRenderAccess {
    @Shadow @Final @Mutable private int mouseX;
    @Shadow @Final @Mutable private int mouseY;

    // Vanilla widgets now read the cursor from the extractor, even inside a scaled canvas.
    @Override
    public void wynnextras$extractAt(Renderable widget, int x, int y) {
        int previousX = mouseX;
        int previousY = mouseY;
        try {
            mouseX = x;
            mouseY = y;
            widget.extractRenderState((GuiGraphicsExtractor) (Object) this);
        } finally {
            mouseX = previousX;
            mouseY = previousY;
        }
    }

    @Inject(method = "itemCount", at = @At("HEAD"), cancellable = true)
    private void drawStackCount(Font textRenderer, ItemStack stack, int x, int y, String stackCountText, CallbackInfo ci) {
        if(BankOverlay.currentOverlayType != BankOverlayType.NONE) {
            if (stack.getCount() != 1 || stackCountText != null) {
                String string = stackCountText == null ? String.valueOf(stack.getCount()) : stackCountText;
                //matrices.push();
                //matrices.translate(0.0F, 0.0F, 200.0F);
                FontRenderer.getInstance().renderText(
                        (GuiGraphicsExtractor) (Object) this,
                        StyledText.fromString(string),
                        (float) x + 19 - 2 - textRenderer.width(string),
                        (float) y + 6 + 3,
                        CustomColor.fromHexString("FFFFFF"),
                        HorizontalAlignment.LEFT,
                        VerticalAlignment.TOP,
                        TextShadow.NORMAL,
                        1.0f
                );
                //matrices.pop();
                ci.cancel();
            }
        }
    }
}
