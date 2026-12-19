package julianh06.wynnextras.mixin;

import julianh06.wynnextras.features.qol.StackDuplicateMessages;
import julianh06.wynnextras.features.chat.mediapreview.ChatMediaPreview;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
public class ChatHudAddMessageMixin {
    @ModifyVariable(
            method = "addMessage",
            at = @At("HEAD"),
            argsOnly = true)
    private Component modifyMessage(Component message) {
        return ChatMediaPreview.processMessage(StackDuplicateMessages.process(message));
    }
}
