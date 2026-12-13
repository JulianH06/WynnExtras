package julianh06.wynnextras.features.guildmap;

import julianh06.wynnextras.config.WynnExtrasConfig;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

// TODO: Perhaps port SlateScreen and its component system here 
public class GuildMapScreen extends Screen {
    public GuildMapScreen() {
        super(Text.of("Guild Map"));
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = WynnExtrasConfig.INSTANCE.guildMapKey;

        if (key != GLFW.GLFW_KEY_UNKNOWN && input.key() == key) {
            GuildMap.suppressUntilReleased();
            close();
        
            return true;
        }
        
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
