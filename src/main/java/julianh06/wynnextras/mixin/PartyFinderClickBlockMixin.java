package julianh06.wynnextras.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.misc.GuildRaidBlockOverlay;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public class PartyFinderClickBlockMixin {
    private static final String PARTY_FINDER_TITLE = "\uDAFF\uDFE1\uE00C";

    @Inject(method = "slotClicked",
            at = @At("HEAD"), cancellable = true)
    private void blockGuildRaidClick(net.minecraft.client.gui.components.inventory.SlotWidget widget, int slotId, int button, ContainerInput actionType, CallbackInfo ci) {
        if (!WynnExtrasConfig.INSTANCE.shiftDisableGuildRaid) return;
        Slot slot = widget == null ? null : widget.slot();
        if (slot == null || !slot.hasItem()) return;

        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        if (!self.getTitle().getString().equals(PARTY_FINDER_TITLE)) return;

        String itemNameLower = slot.getItem().getHoverName().getString().toLowerCase();
        if (!itemNameLower.contains("guild raid")) return;

        boolean shiftHeld = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);

        if (!shiftHeld) {
            ci.cancel();
            GuildRaidBlockOverlay.trigger();
        }
    }
}
