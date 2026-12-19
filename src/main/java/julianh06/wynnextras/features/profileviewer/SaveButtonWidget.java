package julianh06.wynnextras.features.profileviewer;

import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.features.buildplanner.config.SavedAbilityTreeManager;
import julianh06.wynnextras.wynncraft.state.CharacterClass;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Set;

public class SaveButtonWidget extends Widget {
    private String playerName;
    private CharacterClass characterClass;
    private Set<String> selectedNodes;

    static Identifier saveButtonTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/savebutton.png");
    static Identifier saveButtonTextureDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/savebutton_dark.png");
    static Identifier saveButtonTextureHovered = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/savebuttonhovered.png");
    static Identifier saveButtonTextureHoveredDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/savebuttonhovered_dark.png");

    public SaveButtonWidget() {
        super(0, 0, 0, 0);
        setVisible(false);
    }

    public void setTree(String playerName, CharacterClass characterClass, Set<String> selectedNodes) {
        this.playerName = playerName;
        this.characterClass = characterClass;
        this.selectedNodes = selectedNodes;
        setVisible(characterClass != CharacterClass.UNKNOWN && !selectedNodes.isEmpty());
    }

    @Override
    protected boolean onClick(int button) {
        if (button != 0 || !isVisible() || !isEnabled()) return false;
        boolean saved = SavedAbilityTreeManager.getInstance().saveDownloaded(
                playerName, characterClass, selectedNodes);
        MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(Component.literal(saved
                ? "Tree saved in WEBuilder under Saved Trees (" + characterClass.displayName() + ")."
                : "Could not save the tree in WEBuilder.")));
        return true;
    }

    @Override
    protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        //ui.drawRect(x, y, width, height, CustomColor.fromHexString("FFFFFF"));
        if(hovered) {
            PVScreen.DarkModeToggleWidget.drawImageWithFade(saveButtonTextureHoveredDark, saveButtonTextureHovered, x, y, width, height, ui);
        } else {
            PVScreen.DarkModeToggleWidget.drawImageWithFade(saveButtonTextureDark, saveButtonTexture, x, y, width, height, ui);
        }

        ui.drawCenteredText("Save", x + 287.5f, y + 80, CustomColor.fromHexString("FFFFFF"), 6f);
        ui.drawCenteredText("Tree", x + 287.5f, y + 155, CustomColor.fromHexString("FFFFFF"), 6f);
    }
}
