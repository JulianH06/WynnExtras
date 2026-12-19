package julianh06.wynnextras.mixin;

import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.inventory.TradeMarketComparisonPanel;
import julianh06.wynnextras.features.inventory.WeightDisplay;
import julianh06.wynnextras.features.inventory.ScaleBackgroundRenderState;
import julianh06.wynnextras.utils.ItemHighlightRenderer;
import julianh06.wynnextras.features.misc.SlotNumberDebugger;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import julianh06.wynnextras.duck.ContainerSlotAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SlotWidget.class, priority = 1100)
public abstract class WeightScaleBackgroundMixin {
    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"))
    private void drawScaleBackground(GuiGraphicsExtractor context, CallbackInfo ci) {
        SlotWidget widget = (SlotWidget) (Object) this;
        Slot slot = widget.slot();
        ItemStack stack = slot.getItem();
        WeightDisplay.ItemData itemData = ScaleBackgroundRenderState.resolve(stack);
        if (itemData == null) return;

        int index = 0;
        String cleanName = WeightDisplay.extractCleanName(stack);
        WeightDisplay.ItemData profileData = WeightDisplay.getSelectedItemData(cleanName);
        if (profileData != null) index = profileData.index();
        if (index >= itemData.data().size()) index = 0;
        int color = WeightDisplay.getScaleColor(itemData.data().get(index).score());

        int opacity = Math.clamp(WynnExtrasConfig.INSTANCE.scaleBackgroundOpacity, 0, 100);
        int alpha = Math.round(opacity * 255 / 100f);
        CustomColor backgroundColor = new CustomColor(
                (color >> 16) & 0xFF,
                (color >> 8) & 0xFF,
                color & 0xFF,
                alpha
        );
        ScaleBackgroundRenderState.begin(stack);
        ItemHighlightRenderer.drawScaleBackground(
                context,
                WynnExtrasConfig.INSTANCE.scaleBackgroundShape,
                backgroundColor,
                widget.getX(),
                widget.getY(),
                18,
                18
        );
        // GUI drawing is deferred and batched by render type in 1.21.11. Start a new
        // root layer so the item is guaranteed to be submitted above the background.
        context.nextStratum();
    }

    @Inject(method = "extractWidgetRenderState", at = @At("RETURN"))
    private void clearScaleBackgroundRenderState(
            GuiGraphicsExtractor context,
            CallbackInfo ci
    ) {
        ScaleBackgroundRenderState.end();
    }

    @Inject(method = "extractWidgetRenderState", at = @At("TAIL"))
    private void drawComparisonBorder(GuiGraphicsExtractor context, CallbackInfo ci) {
        SlotWidget widget = (SlotWidget) (Object) this;
        Slot slot = widget.slot();
        int sx = widget.getX() + 1, sy = widget.getY() + 1;
        SlotNumberDebugger.render(context, slot, sx, sy);

        if (!ScaleBackgroundRenderState.isInTradeMarket()) return;
        if (!TradeMarketComparisonPanel.hasAnyComparison()) return;

        ItemStack stack = slot.getItem();
        if (stack == null || stack.isEmpty()) return;

        int borderColor = TradeMarketComparisonPanel.getComparisonBorderColor(stack);
        if (borderColor == 0) return;

        context.fill(sx - 2, sy - 2, sx + 18, sy, borderColor);
        context.fill(sx - 2, sy + 16, sx + 18, sy + 18, borderColor);
        context.fill(sx - 2, sy, sx, sy + 16, borderColor);
        context.fill(sx + 16, sy, sx + 18, sy + 16, borderColor);
    }

    @Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"), cancellable = true)
    private void wynnextras$hideCoveredTooltip(GuiGraphicsExtractor context, CallbackInfo ci) {
        SlotWidget widget = (SlotWidget) (Object) this;
        if ((widget.isHovered() || widget.isFocused()) && Minecraft.getInstance().gui.screen() instanceof ContainerSlotAccess screen
                && screen.wynnextras$blocksTooltip(context.mouseX(), context.mouseY())) ci.cancel();
    }
}
