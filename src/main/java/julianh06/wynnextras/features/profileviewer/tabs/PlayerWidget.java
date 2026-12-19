package julianh06.wynnextras.features.profileviewer.tabs;

import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.render.RenderUtils;
import julianh06.wynnextras.features.profileviewer.PV;
import julianh06.wynnextras.features.profileviewer.PVScreen;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import static julianh06.wynnextras.features.profileviewer.PVScreen.*;

public class PlayerWidget extends Widget {
    static Identifier playerTabTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/playertab.png");
    static Identifier longPlayerTabTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/playertab_long.png");

    static Identifier playerTabTextureDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/playertab_dark.png");
    static Identifier longPlayerTabTextureDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/playertab_long_dark.png");

    public int index;
    private final Runnable action;

    public PlayerWidget(int i) {
        super(0, 0, 100, 100);
        index = i;
        this.action = () -> {
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            PV.open(lastViewedPlayers.get(index));
        };
    }

    @Override
    protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        if(hovered) {
            PVScreen.DarkModeToggleWidget.drawImageWithFade(longPlayerTabTextureDark, longPlayerTabTexture, x - 3, y, 110, 80, ui);
        } else {
            PVScreen.DarkModeToggleWidget.drawImageWithFade(playerTabTextureDark, playerTabTexture, x - 3, y, 100, 80, ui);
        }

        Identifier texture = lastViewedPlayersSkins.get(lastViewedPlayers.get(index));
        if(texture != null) {
            RenderUtils.drawTexturedRect(
                    ctx, texture,
                    ui.sx(x + 22 + (hovered ? 10 : 0)), ui.sy(y + 10),
                    ui.sw(60), ui.sh(60), 8, 8, 8, 8, 64, 64
            );
            RenderUtils.drawTexturedRect(
                    ctx, texture,
                    ui.sx(x + 22 + (hovered ? 10 : 0)), ui.sy(y + 10),
                    ui.sw(60), ui.sh(60), 40, 8, 8, 8, 64, 64
            );
        }
        if(hovered) {
            int tx = (int)(mouseX * PVScreen.currentMatrixScale);
            int ty = (int)(mouseY * PVScreen.currentMatrixScale);
            ctx.setTooltipForNextFrame(MinecraftUtils.mc().font, Component.nullToEmpty(lastViewedPlayers.get(index)), tx, ty);
        }
    }

    @Override
    protected boolean onClick(int button) {
        if (!isEnabled()) return false;
        if (action != null) action.run();
        return true;
    }
}
