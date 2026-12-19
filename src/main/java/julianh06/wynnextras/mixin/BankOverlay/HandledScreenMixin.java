package julianh06.wynnextras.mixin.BankOverlay;

import julianh06.wynnextras.duck.WidgetRenderAccess;
import julianh06.wynnextras.utils.InputUtils;
import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.utils.render.SubpixTextRenderer;

import julianh06.wynnextras.compat.wynntils.WynntilsBankAdapter;
import julianh06.wynnextras.wynncraft.menu.MenuType;
import julianh06.wynnextras.wynncraft.menu.WynncraftMenuService;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.event.InventoryKeyPressEvent;
import julianh06.wynnextras.features.aspects.PartyFinderOpenLootpoolOverlay;
import julianh06.wynnextras.features.bankoverlay.BankOverlay2;
import julianh06.wynnextras.features.bankoverlay.BankOverlaySlotBridge;
import julianh06.wynnextras.features.crafting.CraftingHelperOverlay;
import julianh06.wynnextras.features.inventory.*;
import julianh06.wynnextras.features.misc.ClassSelectionOverlay;
import julianh06.wynnextras.features.misc.CompassMenuOverlay;
import julianh06.wynnextras.features.misc.IdentifierCaseOpeningOverlay;
import julianh06.wynnextras.features.misc.IdentifierOverlay;
import julianh06.wynnextras.features.misc.ItemComponentsDebugOverlay;
import julianh06.wynnextras.features.misc.ProfessionOverlay;
import julianh06.wynnextras.features.misc.QuickRepair;
import julianh06.wynnextras.features.mount.MountOverlay;
import julianh06.wynnextras.features.qol.EncounterOverlay;
import julianh06.wynnextras.features.qol.GuildAttackOverlay;
import julianh06.wynnextras.features.shoppinglist.ui.ShoppingListScreenContext;
import julianh06.wynnextras.features.shoppinglist.ui.ShoppingListMenuExtension;
import julianh06.wynnextras.features.shoppinglist.ui.ShoppingListMenuLauncherButton;
import julianh06.wynnextras.features.shoppinglist.service.ShoppingListTradeMarketPurchaseService;
import julianh06.wynnextras.utils.LunarCompat;
import julianh06.wynnextras.utils.SmoothGuiCompat;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import julianh06.wynnextras.duck.ContainerSlotAccess;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.*;
import java.util.List;

import static julianh06.wynnextras.features.inventory.BankOverlay.*;

@Mixin(AbstractContainerScreen.class)
public abstract class HandledScreenMixin implements ContainerSlotAccess {
    @Unique private static final int WYNNTILS_BANK_WIDGET_Y_OFFSET = 14;

    @Shadow public abstract void onClose();

    @Shadow @Final private List<SlotGroup> slotGroups;
    @Shadow protected abstract SlotWidget getHoveredSlot();
    @Unique private Slot wynnextras$focusedSlot;

    @Override
    public Slot wynnextras$getFocusedSlot() {
        if (wynnextras$focusedSlot != null) return wynnextras$focusedSlot;
        SlotWidget widget = getHoveredSlot();
        return widget == null ? null : widget.slot();
    }

    @Override
    public void wynnextras$setFocusedSlot(Slot slot) {
        wynnextras$focusedSlot = slot;
    }

    @Inject(method = "getHoveredSlot", at = @At("HEAD"), cancellable = true)
    private void wynnextras$overlaySlot(CallbackInfoReturnable<SlotWidget> cir) {
        if (wynnextras$focusedSlot == null) {
            if (wynnextras$replacesBackground()) cir.setReturnValue(null);
            return;
        }
        for (SlotGroup group : slotGroups) {
            for (SlotWidget widget : group.children()) {
                if (widget.slot() == wynnextras$focusedSlot) {
                    cir.setReturnValue(widget);
                    return;
                }
            }
        }
        cir.setReturnValue(null);
    }

    @Inject(method = "getFocusedSlotWidget", at = @At("HEAD"), cancellable = true)
    private void wynnextras$hideVanillaSlotFocus(CallbackInfoReturnable<SlotWidget> cir) {
        if (wynnextras$replacesBackground()) cir.setReturnValue(null);
    }

    @Shadow protected int leftPos;
    @Shadow protected int topPos;

    @Unique private julianh06.wynnextras.features.bankoverlay.BankOverlay2 bankOverlay;
    @Unique private Boolean isBankScreen = null;

    @Unique private IdentifierOverlay identifierOverlay;
    @Unique private IdentifierCaseOpeningOverlay identifierCaseOpeningOverlay;

    @Unique private PartyFinderOpenLootpoolOverlay partyFinderOpenLootpoolOverlay;

    @Unique private CraftingHelperOverlay craftingHelperOverlay;

    @Unique private PowderCombineHelperOverlay powderCombineHelperOverlay;

    @Unique private ClassSelectionOverlay classSelectionOverlay;

    @Unique private CompassMenuOverlay compassMenuOverlay;

    @Unique private QuickRepair quickRepairOverlay;

    @Unique private GuildAttackOverlay guildAttackOverlay;

    @Unique private ShoppingListMenuExtension shoppingListMenuExtension;
    @Unique private ShoppingListMenuLauncherButton shoppingListMenuLauncherButton;
    @Unique private boolean shoppingListRenderedThisFrame = false;

    @Override
    public boolean wynnextras$replacesBackground() {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        return isCustomBankOverlayReplacingVanilla()
                || EncounterOverlay.isReadyToRender(screen)
                || WynnExtrasConfig.INSTANCE.guildAttackOverlayEnabled && GuildAttackOverlay.isGuildAttackScreen(screen)
                || WynnExtrasConfig.INSTANCE.customClassSelectionEnabled && ClassSelectionOverlay.isClassSelectionScreen(screen.getTitle().getString())
                || identifierCaseOpeningOverlay != null && identifierCaseOpeningOverlay.shouldHideVanilla();
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void renderInventory(GuiGraphicsExtractor context, CallbackInfo ci) {
        int mouseX = context.mouseX();
        int mouseY = context.mouseY();
        float delta = context.partialTicks();
        wynnextras$focusedSlot = null;
        shoppingListRenderedThisFrame = false;
        LunarCompat.recordHandledScreenMixinRender((AbstractContainerScreen<?>) (Object) this);
        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;

        // Encounter Selection Overlay (must render FIRST and cancel vanilla render so chest UI is fully hidden)
        if (EncounterOverlay.isReadyToRender(self)) {
            EncounterOverlay.render(context, self, mouseX, mouseY);
            ProfessionOverlay.renderOnScreen(context);
            ci.cancel();
            return;
        }
        // Tick the settle state regardless (for non-ready cases).
        EncounterOverlay.tickSettle(self);

        if (WynnExtrasConfig.INSTANCE.guildAttackOverlayEnabled && GuildAttackOverlay.isGuildAttackScreen(self)) {
            if (guildAttackOverlay == null) guildAttackOverlay = new GuildAttackOverlay(self);
            guildAttackOverlay.render(context, mouseX, mouseY, delta);
            ci.cancel();
            return;
        }

        if (identifierCaseOpeningOverlay != null && identifierCaseOpeningOverlay.shouldHideVanilla()) {
            identifierCaseOpeningOverlay.render(context, mouseX, mouseY, delta);
            ci.cancel();
            return;
        }
        // Class Selection Overlay
        if (WynnExtrasConfig.INSTANCE.customClassSelectionEnabled) {
            String title = self.getTitle().getString();
            if (ClassSelectionOverlay.isClassSelectionScreen(title)) {
                if (classSelectionOverlay == null || classSelectionOverlay.getMode() != ClassSelectionOverlay.ScreenMode.CLASS_SELECTION) {
                    classSelectionOverlay = new ClassSelectionOverlay(self, ClassSelectionOverlay.ScreenMode.CLASS_SELECTION);
                }
                classSelectionOverlay.render(context, mouseX, mouseY, delta);
                ProfessionOverlay.renderOnScreen(context);
                ci.cancel();
                return;
            } else {
                classSelectionOverlay = null;
            }
        } else {
            classSelectionOverlay = null;
        }

        // Only create BankOverlay2 for bank-type containers to avoid expensive
        // initialization on every GUI open
        if (isBankScreen == null) {
            isBankScreen = WynncraftMenuService.isCurrentAny(
                    MenuType.ACCOUNT_BANK, MenuType.CHARACTER_BANK, MenuType.BOOKSHELF, MenuType.MISC_BUCKET);
        }

        if (Boolean.TRUE.equals(isBankScreen) || currentOverlayType != BankOverlayType.NONE) {
            if (bankOverlay == null) bankOverlay = new BankOverlay2(ci, (AbstractContainerScreen<?>) (Object) this);
            bankOverlay.updateRenderContext(ci, (AbstractContainerScreen<?>) (Object) this, close -> {
                onClose();
                return null;
            });
            boolean poppedSmoothGui = SmoothGuiCompat.popIfApplied(context);
            bankOverlay.render(context, mouseX, mouseY, delta);
            SmoothGuiCompat.pushIfNeeded(context, poppedSmoothGui && !ci.isCancelled());
            renderWynntilsBankPageJumpButtons(context, mouseX, mouseY, delta, (AbstractContainerScreen<?>) (Object) this);
            if (isCustomBankOverlayReplacingVanilla() && ci.isCancelled()) {
                renderShoppingListMenu(context, mouseX, mouseY, delta, ShoppingListScreenContext.BANK_OVERLAY, true);
                renderShoppingListMenuLauncherButton(context, mouseX, mouseY, delta, true);
                BankOverlay2.queueHoveredTooltip(context, mouseX, mouseY);
            }
        }

        if(WynnExtrasConfig.INSTANCE.sourceOfTruthToggle) {
            if (identifierOverlay == null) {
                identifierOverlay = new IdentifierOverlay();
            }

            identifierOverlay.render(context, mouseX, mouseY, delta);
        }

        if(WynnExtrasConfig.INSTANCE.showLootpoolButtonInPartyFinder) {
            if(partyFinderOpenLootpoolOverlay == null) {
                partyFinderOpenLootpoolOverlay = new PartyFinderOpenLootpoolOverlay();
            }

            partyFinderOpenLootpoolOverlay.render(context, mouseX, mouseY, delta);
        }

        if(WynnExtrasConfig.INSTANCE.craftingHelperOverlay) {
            if (craftingHelperOverlay == null) {
                craftingHelperOverlay = new CraftingHelperOverlay();
            }

            craftingHelperOverlay.render(context, mouseX, mouseY, delta);
        }

        if(WynnExtrasConfig.INSTANCE.skillpointHelper) {
            if(compassMenuOverlay == null) {
                compassMenuOverlay = new CompassMenuOverlay();
            }

            compassMenuOverlay.render(context, mouseX, mouseY, delta);
        }


        // Character selection highlighting (when clicking cross-class bank page)
        renderCharacterSelectionHighlight(context, (AbstractContainerScreen<?>) (Object) this);

        if (ci.isCancelled()) {
            ProfessionOverlay.renderOnScreen(context);
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"), cancellable = true)
    private void renderForeground(GuiGraphicsExtractor context, CallbackInfo ci) {
        int mouseX = context.mouseX();
        int mouseY = context.mouseY();
        float delta = context.partialTicks();
        // Vanilla mode toggle button for class selection
        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        ClassSelectionOverlay.renderVanillaToggleButton(context, self);
        GuildAttackOverlay.renderVanillaToggleButton(context, self);
        // Trade Market Overlay (Your Trades value display)
        TradeMarketOverlay.renderOnScreen(context);

        // Trade Market Comparison Panel
        TradeMarketComparisonPanel.render(context);

        // Bank bag overlay in vanilla bank mode (custom mode draws it from BankOverlay2.render())
        BankOverlay2.drawVanillaBankBagsOverlay(context, self);

        // Quick Repair button in blacksmith
        if (quickRepairOverlay == null) quickRepairOverlay = new QuickRepair();
        quickRepairOverlay.render(context, mouseX, mouseY, delta);

        if (WynnExtrasConfig.INSTANCE.powderCombineHelper && PowderCombineHelperOverlay.isSupportedScreen()) {
            if (powderCombineHelperOverlay == null) powderCombineHelperOverlay = new PowderCombineHelperOverlay();
            powderCombineHelperOverlay.render(context, mouseX, mouseY, delta);
        } else {
            powderCombineHelperOverlay = null;
        }

        if (!(self instanceof InventoryScreen)) {
            boolean shoppingListBankOverlayPlacementMode = isShoppingListBankOverlayPlacementMode();
            renderShoppingListMenu(context, mouseX, mouseY, delta,
                    currentShoppingListScreenContext(shoppingListBankOverlayPlacementMode), shoppingListBankOverlayPlacementMode);
            renderShoppingListMenuLauncherButton(context, mouseX, mouseY, delta, shoppingListBankOverlayPlacementMode);
        }

        ProfessionOverlay.renderOnScreen(context);
        if (!(self instanceof InventoryScreen)) {
            ItemComponentsDebugOverlay.render(context, mouseX, mouseY);
        }
        if (compassMenuOverlay != null
                && WynnExtrasConfig.INSTANCE.skillpointHelper
                && WynncraftMenuService.isCurrent(MenuType.CHARACTER_INFO)) {
            compassMenuOverlay.renderHoveredTooltip(context, mouseX, mouseY);
        }
        if (WynnExtrasConfig.INSTANCE.identifierCaseOpening
                && WynncraftMenuService.isCurrentAny(MenuType.ITEM_IDENTIFIER, MenuType.AUGMENT_IDENTIFIER)) {
            ensureIdentifierCaseOpeningOverlay().render(context, mouseX, mouseY, delta);
        }
        MountOverlay.render(context, mouseX, mouseY, delta);
    }

    @Unique
    private IdentifierCaseOpeningOverlay ensureIdentifierCaseOpeningOverlay() {
        if (identifierCaseOpeningOverlay == null) {
            identifierCaseOpeningOverlay = new IdentifierCaseOpeningOverlay();
        }
        return identifierCaseOpeningOverlay;
    }

    @Unique
    private ShoppingListMenuExtension ensureShoppingListMenuExtension() {
        if (!ShoppingListMenuExtension.isVisible()) {
            return null;
        }
        if (shoppingListMenuExtension == null) {
            shoppingListMenuExtension = new ShoppingListMenuExtension();
        }
        return shoppingListMenuExtension;
    }

    @Unique
    private void renderShoppingListMenu(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta,
                                       ShoppingListScreenContext screenContext, boolean customBankOverlayActive) {
        if (shoppingListRenderedThisFrame) {
            return;
        }
        if (!ShoppingListMenuExtension.shouldRender(screenContext)) {
            return;
        }
        ShoppingListMenuExtension extension = ensureShoppingListMenuExtension();
        if (extension == null) {
            return;
        }
        extension.setScreenContext(screenContext);
        extension.setPlacementContext(screenContext.placementContext());
        extension.render(context, mouseX, mouseY, delta);
        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        if (extension.consumesHover(self, mouseX, mouseY)) {
            BankOverlay2.suppressHoveredTooltip(self);
        }
        shoppingListRenderedThisFrame = true;
    }

    @Override
    public boolean wynnextras$blocksTooltip(int mouseX, int mouseY) {
        if (identifierCaseOpeningOverlay != null && identifierCaseOpeningOverlay.isReplacingMenu()) {
            wynnextras$focusedSlot = null;
            return true;
        }

        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        if (self instanceof InventoryScreen) return false;
        ShoppingListMenuExtension extension = ensureShoppingListMenuExtension();
        if (extension == null) return false;
        configureShoppingListMenuExtension(extension, isShoppingListBankOverlayPlacementMode());
        if (!extension.consumesHover(self, mouseX, mouseY)) return false;
        BankOverlay2.suppressHoveredTooltip(self);
        return true;
    }

    @Unique
    private ShoppingListMenuLauncherButton ensureShoppingListMenuLauncherButton() {
        if (shoppingListMenuLauncherButton == null) {
            shoppingListMenuLauncherButton = new ShoppingListMenuLauncherButton();
        }
        return shoppingListMenuLauncherButton;
    }

    @Unique
    private void renderShoppingListMenuLauncherButton(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta,
                                                     boolean customBankOverlayActive) {
        ensureShoppingListMenuLauncherButton().render(context, (AbstractContainerScreen<?>) (Object) this, mouseX, mouseY, delta,
                customBankOverlayActive);
    }

    @Unique
    private boolean isCustomBankOverlayReplacingVanilla() {
        return WynnExtrasConfig.INSTANCE.toggleBankOverlay
                && currentOverlayType != BankOverlayType.NONE;
    }

    @Unique
    private boolean isShoppingListBankOverlayPlacementMode() {
        if (!WynnExtrasConfig.INSTANCE.toggleBankOverlay) {
            return false;
        }
        if (currentOverlayType != BankOverlayType.NONE) {
            return true;
        }
        return ShoppingListMenuLauncherButton.isBankLikeMenu(WynncraftMenuService.currentType());
    }

    @Unique
    private ShoppingListScreenContext currentShoppingListScreenContext(boolean customBankOverlayActive) {
        return ShoppingListScreenContext.detect((AbstractContainerScreen<?>) (Object) this, customBankOverlayActive);
    }

    @Unique
    private void configureShoppingListMenuExtension(ShoppingListMenuExtension extension, boolean customBankOverlayActive) {
        ShoppingListScreenContext context = currentShoppingListScreenContext(customBankOverlayActive);
        extension.setScreenContext(context);
        extension.setPlacementContext(context.placementContext());
    }

    @Unique
    private void renderWynntilsBankPageJumpButtons(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, AbstractContainerScreen<?> screen) {
        if (!BankOverlay2.shouldShowWynntilsPageJumpButtons()) return;

        for (GuiEventListener child : screen.children()) {
            if (isPersonalStorageUtilitiesWidget(child) && child instanceof Renderable widget) {
                context.pose().pushMatrix();
                context.pose().translate(0, -WYNNTILS_BANK_WIDGET_Y_OFFSET);
                ((WidgetRenderAccess) context).wynnextras$extractAt(widget, mouseX, mouseY + WYNNTILS_BANK_WIDGET_Y_OFFSET);
                context.pose().popMatrix();
            }
        }
    }

    @Unique
    private boolean handleWynntilsBankPageJumpButtonClick(MouseButtonEvent click, boolean doubleClick, AbstractContainerScreen<?> screen) {
        if (!BankOverlay2.shouldShowWynntilsPageJumpButtons()) return false;

        double mouseX = click.x();
        double mouseY = click.y();
        double translatedMouseY = mouseY + WYNNTILS_BANK_WIDGET_Y_OFFSET;

        for (GuiEventListener child : screen.children()) {
            if (!isPersonalStorageUtilitiesWidget(child)) continue;

            if (child.isMouseOver(mouseX, translatedMouseY)) {
                if (!BankOverlay2.beginExternalPageJump()) return true;
                return child.mouseClicked(new MouseButtonEvent(mouseX, translatedMouseY, click.buttonInfo()), doubleClick);
            }

            if (child.isMouseOver(mouseX, mouseY)) {
                return true;
            }
        }

        return false;
    }

    @Unique
    private void renderCharacterSelectionHighlight(GuiGraphicsExtractor context, AbstractContainerScreen<?> screen) {
        // Only in character selection menu
        if (!WynncraftMenuService.isCurrent(MenuType.CLASS_SELECTION)) return;

        String targetId = julianh06.wynnextras.features.bankoverlay.BankOverlay2.getTargetCharacterIdForClassMenu();
        String targetName = julianh06.wynnextras.features.bankoverlay.BankOverlay2.getTargetCharacterNameForClassMenu();
        int targetLevel = julianh06.wynnextras.features.bankoverlay.BankOverlay2.getTargetCharacterLevelForClassMenu();
        if ((targetId == null || targetId.isEmpty()) && (targetName == null || targetName.isEmpty())) return;

        AbstractContainerMenu handler = screen.getMenu();

        // Find exact match (count to ensure uniqueness for auto-click)
        int matchCount = 0;
        Slot matchSlot = null;
        for (Slot slot : handler.slots) {
            ItemStack stack = slot.getItem();
            if (stack == null || stack.isEmpty()) continue;
            if (ClassSelectionOverlay.matchesCrossClassTarget(stack, targetId, targetName, targetLevel)) {
                matchCount++;
                matchSlot = slot;
            }
        }

        // Highlight all matches
        for (Slot slot : handler.slots) {
            ItemStack stack = slot.getItem();
            if (stack == null || stack.isEmpty()) continue;
            if (!ClassSelectionOverlay.matchesCrossClassTarget(stack, targetId, targetName, targetLevel)) continue;
            int slotX = slot.x + this.leftPos;
            int slotY = slot.y + this.topPos;
            context.fill(slotX - 2, slotY - 2, slotX + 18, slotY, 0xFFFFAA00);
            context.fill(slotX - 2, slotY + 16, slotX + 18, slotY + 18, 0xFFFFAA00);
            context.fill(slotX - 2, slotY, slotX, slotY + 16, 0xFFFFAA00);
            context.fill(slotX + 16, slotY, slotX + 18, slotY + 16, 0xFFFFAA00);
            SubpixTextRenderer.drawText(context, Minecraft.getInstance().font,
                    "\u00a7e\u25c0 " + targetName,
                    slotX - 10, slotY - 12, 0xFFFFAA00, true);
        }

        // Auto-click if exactly one match \u2014 clear targets first to prevent re-queuing
        if (matchCount == 1 && matchSlot != null) {
            julianh06.wynnextras.features.bankoverlay.BankOverlay2.clearTargetCharacterForClassMenu();
            final int slotId = matchSlot.index;
            julianh06.wynnextras.utils.TickScheduler.runAfterTicks(3, () -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.gameMode != null && mc.player != null && mc.player.containerMenu != null) {
                    AbstractContainerMenu liveHandler = mc.player.containerMenu;
                    if (slotId >= 0 && slotId < liveHandler.slots.size()) {
                        mc.gameMode.handleContainerInput(liveHandler.containerId, slotId, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, mc.player);
                    }
                }
            });
        }
    }



    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClick(MouseButtonEvent click, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (GuildAttackOverlay.isForwardingSlotClick()) return;

        double mouseX = click.x();
        double mouseY = click.y();
        int button = InputUtils.button(click.button());

        if (identifierCaseOpeningOverlay != null && identifierCaseOpeningOverlay.isReplacingMenu()) {
            identifierCaseOpeningOverlay.mouseClicked(mouseX, mouseY, button);
            cir.setReturnValue(true);
            return;
        }

        if (MountOverlay.mouseClicked(mouseX, mouseY, button)) {
            cir.setReturnValue(true);
            return;
        }

        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        if (GuildAttackOverlay.handleVanillaToggleClick(mouseX, mouseY, self)) {
            cir.setReturnValue(true);
            return;
        }
        if (WynnExtrasConfig.INSTANCE.guildAttackOverlayEnabled && GuildAttackOverlay.isGuildAttackScreen(self)) {
            if (guildAttackOverlay == null) guildAttackOverlay = new GuildAttackOverlay(self);
            guildAttackOverlay.mouseClicked(click);
            cir.setReturnValue(true);
            return;
        }

        if (!((Object) this instanceof InventoryScreen) && ItemComponentsDebugOverlay.mouseClicked(mouseX, mouseY, button)) {
            cir.setReturnValue(true);
            return;
        }

        // Encounter Selection overlay (intercept before anything else so vanilla slots aren't touched)
        ShoppingListTradeMarketPurchaseService.handleAmountSlotClick(self, wynnextras$getFocusedSlot(), button);
        if (EncounterOverlay.handleClick(mouseX, mouseY, self)) {
            cir.setReturnValue(true);
            return;
        }

        if (powderCombineHelperOverlay != null && WynnExtrasConfig.INSTANCE.powderCombineHelper
                && PowderCombineHelperOverlay.isSupportedScreen()
                && powderCombineHelperOverlay.mouseClicked(mouseX, mouseY, button)) {
            cir.setReturnValue(true);
            return;
        }

        // Bag overlay sort-mode toggle (top-right clickable label)
        if (BankOverlay2.handleSortToggleClick(mouseX, mouseY)) {
            cir.setReturnValue(true);
            return;
        }

        // Vanilla mode toggle click (shown when in vanilla mode on class selection screens)
        if (ClassSelectionOverlay.handleVanillaToggleClick(mouseX, mouseY, self)) {
            cir.setReturnValue(true);
            return;
        }

        if (handleWynntilsBankPageJumpButtonClick(click, doubleClick, self)) {
            cir.setReturnValue(true);
            return;
        }

        // Class Selection Overlay click handling
        if (classSelectionOverlay != null) {
            classSelectionOverlay.mouseClicked(mouseX, mouseY, button);
            cir.setReturnValue(true);
            return;
        }
        // Quick Repair button click
        if (quickRepairOverlay != null && quickRepairOverlay.mouseClicked(mouseX, mouseY, button)) {
            cir.setReturnValue(true);
            return;
        }

        if (!(self instanceof InventoryScreen)) {
            boolean shoppingListBankOverlayPlacementMode = isShoppingListBankOverlayPlacementMode();
            if (ensureShoppingListMenuLauncherButton().mouseClicked(mouseX, mouseY, button, self, shoppingListBankOverlayPlacementMode)) {
                cir.setReturnValue(true);
                return;
            }

            ShoppingListMenuExtension shoppingListExtension = ensureShoppingListMenuExtension();
            if (shoppingListExtension != null) {
                configureShoppingListMenuExtension(shoppingListExtension, shoppingListBankOverlayPlacementMode);
            }
            if (shoppingListExtension != null && shoppingListExtension.mouseClicked(mouseX, mouseY, button)) {
                cir.setReturnValue(true);
                return;
            }
        }

        // Trade Market Comparison Panel click handling
        if (TradeMarketComparisonPanel.handleClick(mouseX, mouseY, button, 1)) {
            cir.setReturnValue(true);
            return;
        }

        // Trade Market Overlay click handling
        if (TradeMarketOverlay.handleClick(mouseX, mouseY, button, 1)) {
            cir.setReturnValue(true);
            return;
        }

        if(WynnExtrasConfig.INSTANCE.sourceOfTruthToggle) {
            if (identifierOverlay != null && WynncraftMenuService.isCurrent(MenuType.ITEM_IDENTIFIER)) {
                identifierOverlay.mouseClicked(mouseX, mouseY, button);
            }
        }

        if(WynnExtrasConfig.INSTANCE.showLootpoolButtonInPartyFinder &&
                Minecraft.getInstance().gui.screen() != null && Minecraft.getInstance().gui.screen().getTitle() != null &&
                (Minecraft.getInstance().gui.screen().getTitle().getString().equals("\uDAFF\uDFE4\uE03E") ||
                Minecraft.getInstance().gui.screen().getTitle().getString().equals("\uDAFF\uDFE4\uE03F") ||
                Minecraft.getInstance().gui.screen().getTitle().getString().equals("\uDAFF\uDFE1\uE00C"))) {
            if (partyFinderOpenLootpoolOverlay != null) {
                partyFinderOpenLootpoolOverlay.mouseClicked(mouseX, mouseY, button);
            }
        }

        if (craftingHelperOverlay != null && WynncraftMenuService.isCurrent(MenuType.CRAFTING_STATION) && WynnExtrasConfig.INSTANCE.craftingHelperOverlay) {
            craftingHelperOverlay.mouseClicked(mouseX, mouseY, button);
        }

        if(bankOverlay != null) {
            boolean handledByBankOverlay = bankOverlay.mouseClicked(mouseX, mouseY, button, doubleClick);

            if (handledByBankOverlay) {
                cir.setReturnValue(true);
                return;
            }
        }

        if (WynncraftMenuService.isCurrent(MenuType.CHARACTER_INFO)
                && WynnExtrasConfig.INSTANCE.skillpointHelper
                && CompassMenuOverlay.isSelectingWeapon()) {
            if (compassMenuOverlay != null) {
                compassMenuOverlay.mouseClicked(mouseX, mouseY, button);
            }
            cir.setReturnValue(true);
            cir.cancel();
            return;
        }

        if (compassMenuOverlay != null
                && WynncraftMenuService.isCurrent(MenuType.CHARACTER_INFO)
                && WynnExtrasConfig.INSTANCE.skillpointHelper
                && !CompassMenuOverlay.isSelectingWeapon()) {
            compassMenuOverlay.mouseClicked(mouseX, mouseY, button);
        }
    }

    @Unique
    private static boolean isPersonalStorageUtilitiesWidget(GuiEventListener element) {
        return WynntilsBankAdapter.isPersonalStorageWidget(element);
    }




    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void onMouseReleased(MouseButtonEvent click, CallbackInfoReturnable<Boolean> cir) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = InputUtils.button(click.button());

        if (identifierCaseOpeningOverlay != null && identifierCaseOpeningOverlay.isReplacingMenu()) {
            cir.setReturnValue(true);
            return;
        }

        if (!((Object) this instanceof InventoryScreen) && ItemComponentsDebugOverlay.mouseReleased(mouseX, mouseY, button)) {
            cir.setReturnValue(true);
            return;
        }

        boolean shoppingListBankOverlayPlacementMode = isShoppingListBankOverlayPlacementMode();
        if (!((Object) this instanceof InventoryScreen)) {
            ShoppingListScreenContext releaseShoppingListContext = currentShoppingListScreenContext(shoppingListBankOverlayPlacementMode);
            if (ensureShoppingListMenuLauncherButton().mouseReleased(button, releaseShoppingListContext)) {
                cir.setReturnValue(true);
                return;
            }
        }

        // Class Selection Overlay release (for drag-to-reorder)
        if (classSelectionOverlay != null) {
            classSelectionOverlay.onMouseReleased(mouseX, mouseY, button);
            cir.setReturnValue(true);
            return;
        }

        // Trade Market Comparison Panel release
        if (TradeMarketComparisonPanel.handleClick(mouseX, mouseY, button, 0)) {
            cir.setReturnValue(true);
            return;
        }

        // Trade Market Overlay release
        if (TradeMarketOverlay.handleClick(mouseX, mouseY, button, 0)) {
            cir.setReturnValue(true);
            return;
        }

        if(bankOverlay != null) {
            bankOverlay.mouseReleased(mouseX, mouseY, button);

            if (WynnExtrasConfig.INSTANCE.toggleBankOverlay) {
                if (currentOverlayType != BankOverlayType.NONE) {
                    cir.cancel();
                }
            }
        }

        if(craftingHelperOverlay != null && WynnExtrasConfig.INSTANCE.craftingHelperOverlay) {
            craftingHelperOverlay.mouseReleased(mouseX, mouseY, button);
        }

        if (!((Object) this instanceof InventoryScreen)) {
            ShoppingListMenuExtension shoppingListExtension = ensureShoppingListMenuExtension();
            if (shoppingListExtension != null) {
                configureShoppingListMenuExtension(shoppingListExtension, shoppingListBankOverlayPlacementMode);
            }
            if (shoppingListExtension != null && shoppingListExtension.mouseReleased(mouseX, mouseY, button)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void onMouseDragged(MouseButtonEvent click, double deltaX, double deltaY, CallbackInfoReturnable<Boolean> cir) {
        double mouseX = click.x();
        double mouseY = click.y();

        if (identifierCaseOpeningOverlay != null && identifierCaseOpeningOverlay.isReplacingMenu()) {
            cir.setReturnValue(true);
            return;
        }

        if (!((Object) this instanceof InventoryScreen) && ItemComponentsDebugOverlay.mouseDragged(mouseX, mouseY)) {
            cir.setReturnValue(true);
            return;
        }

        // Class Selection Overlay dragging (for drag-to-reorder)
        if (classSelectionOverlay != null) {
            classSelectionOverlay.onMouseDragged(mouseX, mouseY, InputUtils.button(click.button()), deltaX, deltaY);
            cir.setReturnValue(true);
            return;
        }

        // Handle Trade Market Comparison Panel dragging
        if (TradeMarketComparisonPanel.isDragging()) {
            TradeMarketComparisonPanel.handleMouseMove(mouseX, mouseY);
        }

        // Handle Trade Market Overlay dragging
        if (TradeMarketOverlay.isDragging()) {
            TradeMarketOverlay.handleMouseMove(mouseX, mouseY);
        }

        boolean shoppingListBankOverlayPlacementMode = isShoppingListBankOverlayPlacementMode();
        if (!((Object) this instanceof InventoryScreen)) {
            ShoppingListScreenContext dragShoppingListContext = currentShoppingListScreenContext(shoppingListBankOverlayPlacementMode);
            if (ensureShoppingListMenuLauncherButton().mouseDragged(mouseX, mouseY, InputUtils.button(click.button()), dragShoppingListContext)) {
                cir.setReturnValue(true);
                return;
            }
        }

        if(bankOverlay != null) {
            if (bankOverlay.mouseDragged(mouseX, mouseY, InputUtils.button(click.button()), deltaX, deltaY)) {
                cir.setReturnValue(true);
            }
        }

        if (!((Object) this instanceof InventoryScreen)) {
            ShoppingListMenuExtension shoppingListExtension = ensureShoppingListMenuExtension();
            if (shoppingListExtension != null) {
                configureShoppingListMenuExtension(shoppingListExtension, shoppingListBankOverlayPlacementMode);
            }
            if (shoppingListExtension != null && shoppingListExtension.mouseDragged(mouseX, mouseY, InputUtils.button(click.button()), deltaX, deltaY)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
    private void onIsClickOutsideBounds(double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
        if (classSelectionOverlay != null) {
            cir.setReturnValue(false);
            return;
        }
        if(WynnExtrasConfig.INSTANCE.toggleBankOverlay) {
            if (currentOverlayType != BankOverlayType.NONE) {
                cir.setReturnValue(false);
                cir.cancel();
            }
        }
    }

    @Inject(method = "init", at = @At("HEAD"))
    public void onInit(CallbackInfo ci) {
        wynnextras$focusedSlot = null;
        heldItem = Items.AIR.getDefaultInstance();
        craftingHelperOverlay = null;
        powderCombineHelperOverlay = null;
        classSelectionOverlay = null;
        shoppingListMenuExtension = null;
        shoppingListMenuLauncherButton = null;
        BankOverlaySlotBridge.restoreAll();

        AbstractContainerScreen<?> self = (AbstractContainerScreen<?>) (Object) this;
        if (!(self instanceof InventoryScreen)) {
            ScreenMouseEvents.allowMouseScroll(self).register((screen, mouseX, mouseY, horizontalAmount, verticalAmount) -> {
                if (identifierCaseOpeningOverlay != null && identifierCaseOpeningOverlay.isReplacingMenu()) return false;
                if (ItemComponentsDebugOverlay.mouseScrolled(mouseX, mouseY, verticalAmount)) return false;
                ShoppingListMenuExtension extension = ensureShoppingListMenuExtension();
                if (extension == null) {
                    return true;
                }
                configureShoppingListMenuExtension(extension, isShoppingListBankOverlayPlacementMode());
                return !extension.mouseScrolled(mouseX, mouseY, verticalAmount);
            });
        }
    }

    @Inject(method = "onClose", at = @At("HEAD"))
    public void onClose(CallbackInfo ci) {
        boolean wasWaiting = shouldWait;
        boolean wasBankTypeSwitching = BankOverlay2.isBankTypeSwitchInProgress();
        BankOverlay2.resetInteractionBlockers();
        BankOverlaySlotBridge.restoreAll();
        craftingHelperOverlay = null;
        powderCombineHelperOverlay = null;
        PowderCombineHelperOverlay.onHandledScreenClosed();
        classSelectionOverlay = null;
        shoppingListMenuExtension = null;
        shoppingListMenuLauncherButton = null;
        if (!((Object) this instanceof InventoryScreen)) {
            ItemComponentsDebugOverlay.reset();
        }

        // Clear Trade Market Comparison on close
        TradeMarketComparisonPanel.clearAllPanels();

        if (!WynnExtrasConfig.INSTANCE.toggleBankOverlay) {
            if (BankOverlay2.isCurrentContainerBank()) {
                BankOverlay2.cacheCurrentBankPageIfPossible();
                BankOverlay2.saveCurrentBankData();
            }
            currentOverlayType = BankOverlayType.NONE;
            BankOverlay.currentData = null;
            return;
        }
        bankOverlay = null;

        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) {
            return;
        }

        AbstractContainerMenu currScreenHandler = MinecraftUtils.containerMenu();
        if (currScreenHandler == null) {
            return;
        }

        Screen currScreen = MinecraftUtils.mc().gui.screen();
        if (currScreen == null) {
            return;
        }

        if (currentOverlayType != BankOverlayType.NONE) {
            heldItem = Items.AIR.getDefaultInstance();

            if (Pages != null && activeInv != -1 && !wasWaiting && !BankOverlay.isCharacterBankMissingCharacterId()
                    && !wasBankTypeSwitching) {
                List<ItemStack> stacks = new ArrayList<>();
                Container playerInv = client.player.getInventory();
                for (Slot slot : currScreenHandler.slots) {
                    if (slot.container == playerInv) continue;
                    stacks.add(slot.getItem().copy());
                    if (stacks.size() >= 45) break;
                }
                if (stacks.size() < 45) {
                    stacks.clear();
                    for (int j = 0; j < Math.min(45, activeInvSlots.size()); j++) {
                        stacks.add(activeInvSlots.get(j).getItem().copy());
                    }
                }
                if (stacks.size() >= 45) {
                    Pages.getBankPages().put(activeInv, stacks);
                    Pages.saveAsyncDebounced();
                }
            }

            activeInvSlots.clear();
            activeInv = -1;
            annotationCache.clear();
        }
        currentOverlayType = BankOverlayType.NONE;
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void keyPressedPre(KeyEvent input, CallbackInfoReturnable<Boolean> cir) {
        int keyCode = input.key();
        int scanCode = input.keycode();
        int modifiers = input.modifiers();

        if (identifierCaseOpeningOverlay != null && identifierCaseOpeningOverlay.isReplacingMenu()) {
            identifierCaseOpeningOverlay.keyPressed(keyCode, scanCode, modifiers);
            cir.setReturnValue(true);
            cir.cancel();
            return;
        }

        // Block all key presses when a class selection text input is active (handled via CharInputEvent/KeyInputEvent)
        if (ClassSelectionOverlay.isTextInputActive()) {
            ClassSelectionOverlay.handleScreenKeyInput(keyCode, scanCode, modifiers);
            cir.setReturnValue(true);
            cir.cancel();
            return;
        }

        if (craftingHelperOverlay != null && WynnExtrasConfig.INSTANCE.craftingHelperOverlay
                && WynncraftMenuService.isCurrent(MenuType.CRAFTING_STATION)
                && craftingHelperOverlay.keyPressed(keyCode, scanCode, modifiers)) {
            cir.setReturnValue(true);
            cir.cancel();
            return;
        }

        if (ItemComponentsDebugOverlay.handleKeyPressed(keyCode, modifiers)) {
            cir.setReturnValue(true);
            cir.cancel();
            return;
        }

        // F1 key in Trade Market for item comparison
        if (keyCode == InputConstants.KEY_F1 && TradeMarketComparisonPanel.isInTradeMarket()) {
            if (TradeMarketComparisonPanel.handleF1Press(wynnextras$getFocusedSlot())) {
                cir.setReturnValue(true);
                cir.cancel();
                return;
            }
        }

        // F2 key in Trade Market to toggle scale background
        if (keyCode == InputConstants.KEY_F2 && TradeMarketComparisonPanel.isInTradeMarket()) {
            if (TradeMarketComparisonPanel.handleF2Press()) {
                cir.setReturnValue(true);
                cir.cancel();
                return;
            }
        }

        if (!((Object) this instanceof InventoryScreen)
                && WynnExtrasConfig.INSTANCE.debugItemComponentsKey != -1
                && keyCode == WynnExtrasConfig.INSTANCE.debugItemComponentsKey) {
            if (ItemComponentsDebugOverlay.openHoveredStack((AbstractContainerScreen<?>) (Object) this)) {
                cir.setReturnValue(true);
                cir.cancel();
                return;
            }
        }

        if (!((Object) this instanceof InventoryScreen)) {
            if (ShoppingListMenuExtension.isToggleKey(keyCode)) {
                ShoppingListMenuExtension.toggleFromHotkey(currentShoppingListScreenContext(isShoppingListBankOverlayPlacementMode()));
                cir.setReturnValue(true);
                cir.cancel();
                return;
            }

            ShoppingListMenuExtension shoppingListExtension = ensureShoppingListMenuExtension();
            if (shoppingListExtension != null) {
                configureShoppingListMenuExtension(shoppingListExtension, isShoppingListBankOverlayPlacementMode());
            }
            if (shoppingListExtension != null && shoppingListExtension.keyPressed(keyCode, scanCode, modifiers)) {
                cir.setReturnValue(true);
                cir.cancel();
                return;
            }
        }

        if(bankOverlay != null) {
            if (WynnExtrasConfig.INSTANCE.toggleBankOverlay) {
                if (bankOverlay.handleDropKeyPressed(keyCode, scanCode, modifiers)) {
                    cir.setReturnValue(true);
                    cir.cancel();
                    return;
                }

                // Offhand swap (F key) in custom bank overlay
                Slot touchHoveredSlot = bankOverlay.getTouchHoveredSlot();
                if (touchHoveredSlot != null) {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.options.keySwapOffhand.matches(new KeyEvent(keyCode, scanCode, modifiers, false))) {
                        AbstractContainerMenu handler = MinecraftUtils.containerMenu();
                        if (handler != null) {
                            int slotIndex = touchHoveredSlot.index;
                            mc.gameMode.handleContainerInput(handler.containerId, slotIndex, 40, net.minecraft.world.inventory.ContainerInput.SWAP, mc.player);
                            cir.setReturnValue(true);
                            cir.cancel();
                            return;
                        }
                    }
                }

                InventoryKeyPressEvent event = new InventoryKeyPressEvent(keyCode, scanCode, modifiers, touchHoveredSlot);
                event.post();

                if (event.isCanceled()) {
                    cir.setReturnValue(true);
                    cir.cancel();
                }
            }
        }
    }
}
