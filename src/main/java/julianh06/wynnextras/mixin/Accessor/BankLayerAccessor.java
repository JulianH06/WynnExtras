package julianh06.wynnextras.mixin.Accessor;

import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.json.Transformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemRenderState.LayerRenderState.class)
public interface BankLayerAccessor {
    @Accessor("transform") Transformation getBankTransform();
}
