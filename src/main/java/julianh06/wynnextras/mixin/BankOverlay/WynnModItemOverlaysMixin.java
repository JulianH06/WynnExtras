package julianh06.wynnextras.mixin.BankOverlay;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import julianh06.wynnextras.utils.WynnModItemOverlayBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import java.util.List;

@Pseudo
@Mixin(targets = "com.wynnmod.feature.item.ItemOverlaysFeature", remap = false)
public abstract class WynnModItemOverlaysMixin {
    @WrapMethod(method = "ordered()Ljava/util/List;", require = 0, remap = false)
    private List<?> wynnextras$bankOverlayOrder(Operation<List<?>> original) {
        return WynnModItemOverlayBridge.orderedOverlays(this, original);
    }
}
