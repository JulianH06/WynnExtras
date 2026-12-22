package julianh06.wynnextras.mixin.Accessor;

import net.minecraft.client.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SpriteContents.Animator.class)
public interface SpriteAnimatorAccessor {
    @Accessor("frame") int getFrame();
    @Accessor("elapsedTimeInFrame") int getElapsedTimeInFrame();
}
