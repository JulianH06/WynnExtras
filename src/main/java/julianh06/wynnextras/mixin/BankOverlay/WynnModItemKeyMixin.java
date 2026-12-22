package julianh06.wynnextras.mixin.BankOverlay;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import julianh06.wynnextras.utils.WynnModItemOverlayBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "com.wynnmod.wynncraft.item.gameitemcache.WynnItemCache$ItemKey", remap = false)
public abstract class WynnModItemKeyMixin {
    @WrapMethod(method = "hashCode()I", require = 0, remap = false)
    private int wynnextras$bankKeyHash(Operation<Integer> original) {
        return WynnModItemOverlayBridge.itemKeyHash(this, original);
    }
}
