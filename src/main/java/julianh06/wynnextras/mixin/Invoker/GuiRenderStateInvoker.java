package julianh06.wynnextras.mixin.Invoker;

import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GuiRenderState.class)
public interface GuiRenderStateInvoker {
    @Invoker("findAndGoToLayerToAdd")
    boolean wynnextras$findAndGoToLayerToAdd(GuiElementRenderState element);

    @Invoker("onElementAdded")
    void wynnextras$onElementAdded(ScreenRect bounds);
}
