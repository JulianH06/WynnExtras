package julianh06.wynnextras.features.buildplanner.gui;

import julianh06.wynnextras.features.buildplanner.config.SavedCraft;
import julianh06.wynnextras.features.buildplanner.config.SavedCraftManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class SaveCraftScreen extends PlannerScreen {
    private final Screen parent;
    private final String code;
    private String name;
    private String status = "Saved recipes stay available after closing their tabs.";
    private EditBox nameField;
    private ThemedButton saveButton;

    SaveCraftScreen(Screen parent, String name, String code) {
        super(Component.literal("Save Crafted"));
        this.parent = parent;
        this.name = name;
        this.code = code;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        int left = (width - 380) / 2;
        int top = (height - 144) / 2;
        nameField = new EditBox(font, left + 16, top + 42, 348, 20, Component.literal("Craft name"));
        nameField.setMaxLength(64);
        nameField.setValue(name);
        addRenderableWidget(nameField);
        addButton(new ThemedButton(left + 16, top + 108, 90, 20, Component.literal("Cancel"), this::onClose));
        saveButton = addButton(new ThemedButton(left + 274, top + 108, 90, 20, Component.literal("Save"), () -> {
            if (SavedCraftManager.getInstance().contains(name)) {
                minecraft.gui.setScreen(new ThemedConfirmScreen(confirmed -> {
                    minecraft.gui.setScreen(this);
                    if (confirmed) save();
                }, Component.literal("Replace saved crafted?"), Component.literal("Replace \"" + name.trim() + "\"?")));
            } else save();
        }));
        saveButton.setEnabled(!name.isBlank());
        nameField.setResponder(value -> {
            name = value;
            saveButton.setEnabled(!value.isBlank());
        });
        setInitialFocus(nameField);
    }

    private void save() {
        if (SavedCraftManager.getInstance().save(new SavedCraft(name, code, System.currentTimeMillis()))) onClose();
        else status = "Kept in memory only. Could not write saved-crafts.json.";
    }

    @Override
    protected void drawPlannerContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        int left = (width - 380) / 2;
        int top = (height - 144) / 2;
        UiTheme.drawPanel(context, ui, left, top, 380, 144);
        ui.drawCenteredTextWithShadow(font, "Save Crafted", width / 2, top + 16, UiTheme.TEXT);
        ui.drawCenteredTextWithShadow(font, status, width / 2, top + 80, UiTheme.MUTED);
        renderVanillaChildren(context, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() { minecraft.gui.setScreen(parent); }
}
