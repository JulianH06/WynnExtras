package julianh06.wynnextras.mixin.Invoker;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GuiRenderState.class)
public interface GuiRenderStateInvoker {
    @Invoker("findAppropriateNode")
    boolean wynnextras$findAndGoToLayerToAdd(ScreenArea element);

    @Invoker("addDebugRectangleIfEnabled")
    void wynnextras$onElementAdded(ScreenRectangle bounds);
}
