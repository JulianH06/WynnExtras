package julianh06.wynnextras.event.api;

import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.event.RenderWorldEvent;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;

@WEModule
public class RenderEvents {
    public RenderEvents() {
        LevelRenderEvents.COLLECT_SUBMITS.register(event -> {
            PoseStack stack = event.poseStack();

            new RenderWorldEvent(stack, event.gameRenderer().mainCamera(), Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), event.submitNodeCollector()).post();
        });
    }
}
