package julianh06.wynnextras.utils.containernav;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;

import julianh06.wynnextras.utils.containernav.ContainerNavigation.ContainerSnapshot;
import julianh06.wynnextras.utils.containernav.ContainerNavigation.HandlerButtonAction;
import julianh06.wynnextras.utils.containernav.ContainerNavigation.ItemSnapshot;
import julianh06.wynnextras.utils.containernav.ContainerNavigation.NavigationException;
import julianh06.wynnextras.utils.containernav.ContainerNavigation.Reason;
import julianh06.wynnextras.utils.containernav.ContainerNavigation.SlotAction;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

// Internal runtime thread for navigating containers, used by SlateEco and SlateUI
public final class ContainerNavigationRuntime {
    private static final Queue<Run> QUEUE = new ArrayDeque<>();
    private static Run active;
    private static volatile boolean suppression = true;
    private static volatile boolean holdAll;
    // Until then, a server menu opening with nothing asking for it is a late answer and is closed unseen
    private static volatile long swallowUntil;
    private static ScreenHandler retainedHandler;
    private static String retainedTitle = "";

    private ContainerNavigationRuntime() {}

    static CompletableFuture<ContainerSnapshot> submit(String command, boolean attachOpenContainer, List<ContainerNavigation.Action> actions, Duration timeout, int settleTicks, boolean leaveOpen) {
        CompletableFuture<ContainerSnapshot> result = new CompletableFuture<>();
        Run run = new Run(command, attachOpenContainer, actions, Math.max(1L, timeout.toMillis()), settleTicks, leaveOpen, result);
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> QUEUE.add(run));
        
        return result;
    }

    // Turn on to suppress all server menus opened between runs for debugging
    public static void suppression(boolean enabled) {
        suppression = enabled;
    }

    public static boolean busy() {
        return active != null || !QUEUE.isEmpty();
    }

    public static void swallowLate(long millis) {
        swallowUntil = System.currentTimeMillis() + millis;
    }

    public static void holdAll(boolean enabled) {
        holdAll = enabled;
    }

    // Close any opened and stuck menu and reset the queue
    public static void forceClose() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayNetworkHandler net = client.getNetworkHandler();

        client.execute(() -> {
            // Only close managed menus opened by this runtime
            boolean managed = retainedHandler != null || active != null || holdAll;
            QUEUE.clear();

            if (active != null) {
                Run run = active;
                active = null;

                if (!run.result.isDone()) {
                    run.result.cancel(false);
                }
            }

            retainedHandler = null;
            retainedTitle = "";
            holdAll = false;

            if (!managed || client.player == null || client.player.currentScreenHandler == client.player.playerScreenHandler) {
                return;
            }

            if (net != null) {
                int screenID = client.player.currentScreenHandler.syncId;
                net.sendPacket(new CloseHandledScreenC2SPacket(screenID));
            }

            client.player.currentScreenHandler.onClosed(client.player);
            client.player.currentScreenHandler = client.player.playerScreenHandler;
        });
    }

    private static void closeLate(net.minecraft.screen.ScreenHandler handler) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayNetworkHandler net = client.getNetworkHandler();

        if (net != null) {
            net.sendPacket(new CloseHandledScreenC2SPacket(handler.syncId));
        }

        handler.onClosed(client.player);
        client.player.currentScreenHandler = client.player.playerScreenHandler;
    }

    public static boolean suppress(HandledScreen<?> screen) {
        if (active == null) {
            var player = MinecraftClient.getInstance().player;
            
            if (holdAll && suppression && player != null && screen.getScreenHandler() != player.playerScreenHandler) {
                retainedHandler = screen.getScreenHandler();
                retainedTitle = screen.getTitle().getString();

                return true;
            }

            if (retainedHandler == null && !holdAll && suppression && player != null && System.currentTimeMillis() < swallowUntil
                    && screen.getScreenHandler() != player.playerScreenHandler && screen.getScreenHandler() == player.currentScreenHandler) {
                closeLate(screen.getScreenHandler());

                return true;
            }

            if (retainedHandler == null || !suppression) return false;
            var current = MinecraftClient.getInstance().player;
            
            boolean doSuppress = current != null && screen.getScreenHandler() == current.currentScreenHandler && (screen.getScreenHandler() == retainedHandler || screen.getTitle().getString().equals(retainedTitle));

            return doSuppress;
        }

        var client = MinecraftClient.getInstance();

        if (client.player == null || screen.getScreenHandler() == client.player.playerScreenHandler || screen.getScreenHandler() != client.player.currentScreenHandler) {
            abort(client, Reason.INTERRUPTED, "Another container was opened during navigation");

            return holdAll && suppression && client.player != null && screen.getScreenHandler() != client.player.playerScreenHandler;
        }

        active.ownsContainer = true;
        active.contentReceived = false;
        active.opened(screen.getTitle().getString(), screen.getScreenHandler());

        return suppression;
    }

    public static void receivedContent(int syncID) {
        if (active == null || active.handler == null || active.handler.syncId != syncID) {
            return;
        }

        active.contentReceived = true;
        active.stableTicks = 0;
        active.serverUpdates++;
    }

    public static void tick(MinecraftClient client) {
        // Server closed or change menu
        if (retainedHandler != null && (client.player == null || client.player.currentScreenHandler != retainedHandler)) {
            retainedHandler = null;
            retainedTitle = "";
        }

        if (active == null) {
            startNext(client);
        }

        if (active == null) {
            return;
        }

        if (active.result.isCancelled()) {
            abort(client, Reason.INTERRUPTED, "Cancelled");

            return;
        }

        try {
            active.tick(client);
        } catch (RuntimeException error) {
            if (active != null) {
                abort(client, Reason.INTERRUPTED, "Container action failed: " + error.getMessage());
            }
        }
    }

    private static void startNext(MinecraftClient client) {
        while ((active = QUEUE.poll()) != null && active.result.isCancelled()) { ; }

        if (active == null) {
            return;
        }

        if (client.player == null || client.getNetworkHandler() == null) {
            fail(client, Reason.NOT_CONNECTED, "Not connected to a server");
            return;
        }

        if (active.attachOpenContainer) {
            ScreenHandler current = client.player.currentScreenHandler;
            if (current == client.player.playerScreenHandler) {
                fail(client, Reason.NO_OPEN_CONTAINER, "There is no open container to continue");
                return;
            }

            String title;

            if (retainedHandler == current) {
                title = retainedTitle;
            } else if (client.currentScreen instanceof HandledScreen<?> screen && screen.getScreenHandler() == current) {
                title = screen.getTitle().getString();
            } else {
                title = "";
            }

            if (client.currentScreen instanceof HandledScreen<?> screen && screen.getScreenHandler() == current) {
                title = screen.getTitle().getString();
                client.setScreen(null);
            }

            active.ownsContainer = true;
            active.contentReceived = true;
            active.opened(title, current);

            return;
        }

        if (client.player.currentScreenHandler != client.player.playerScreenHandler) {
            fail(client, Reason.CONTAINER_ALREADY_OPEN, "There's already a container opened");

            return;
        }

        active.phase = Phase.WAITING_FOR_OPEN;
        active.deadline = now() + active.timeoutMillis;

        if (active.command.startsWith(ContainerNavigation.INVENTORY_CLICK)) {
            int slot = Integer.parseInt(active.command.substring(ContainerNavigation.INVENTORY_CLICK.length()));
            client.interactionManager.clickSlot(client.player.playerScreenHandler.syncId, slot, 0, SlotActionType.PICKUP, client.player);
        } else {
            client.getNetworkHandler().sendChatCommand(active.command);
        }
    }

    // Complete current run and return snapshot
    private static void complete(MinecraftClient client, ContainerSnapshot snapshot) {
        Run finished = active;
        if (finished.leaveOpen && client.player != null && client.player.currentScreenHandler != client.player.playerScreenHandler) {
            retainedHandler = client.player.currentScreenHandler;
            retainedTitle = snapshot.containerName();
        } else {
            close(client, finished.ownsContainer);
        }

        active = null;
        finished.result.complete(snapshot);
    }

    // Stop current run
    private static void abort(MinecraftClient client, Reason reason, String message) {
        Run failed = active;
        close(client, failed.ownsContainer);
        active = null;

        if (!failed.result.isDone()) {
            failed.result.completeExceptionally(new NavigationException(reason, message, failed.actionIndex, failed.snapshot));
        }
    }

    // 2
    private static void fail(MinecraftClient client, Reason reason, String message) {
        abort(client, reason, message);
    }

    // Need more testing
    private static void close(MinecraftClient client, boolean ownsContainer) {
        if (ownsContainer &&
            client.player != null &&
            client.player.currentScreenHandler != client.player.playerScreenHandler &&
            active != null &&
            client.player.currentScreenHandler == active.handler) {
            ClientPlayNetworkHandler net = client.getNetworkHandler();
            
            if (net != null) {
                net.sendPacket(new CloseHandledScreenC2SPacket(client.player.currentScreenHandler.syncId));
            }

            ScreenHandler closing = client.player.currentScreenHandler;
            closing.onClosed(client.player);
            client.player.currentScreenHandler = client.player.playerScreenHandler;
        }

        if (ownsContainer) {
            retainedHandler = null;
            retainedTitle = "";
        }
    }

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    private enum Phase {
        QUEUED, WAITING_FOR_OPEN, SETTLING, WAITING_FOR_RESPONSE
    }

    private static final class Run {
        final String command;
        final boolean attachOpenContainer;
        final List<ContainerNavigation.Action> actions;
        final long timeoutMillis;
        final int requiredSettleTicks;
        final boolean leaveOpen;
        final CompletableFuture<ContainerSnapshot> result;
        boolean ownsContainer;
        boolean contentReceived;
        long serverUpdates, responseUpdates;
        Phase phase = Phase.QUEUED;
        long deadline;
        int actionIndex;
        String title = "";
        ScreenHandler handler;
        ContainerSnapshot snapshot;
        long fingerprint;
        int stableTicks;
        int responseSyncID;
        int responseRevision;
        long responseFingerprint;

        Run(
            String command, // 1
            boolean attachOpenContainer, // 2
            List<ContainerNavigation.Action> actions, // 3
            long timeoutMillis, // 4
            int requiredSettleTicks, // 5
            boolean leaveOpen, // 6
            CompletableFuture<ContainerSnapshot> result // 7
        ) {
            this.command = command;
            this.attachOpenContainer = attachOpenContainer;
            this.actions = actions;
            this.timeoutMillis = timeoutMillis;
            this.requiredSettleTicks = requiredSettleTicks;
            this.leaveOpen = leaveOpen;
            this.result = result;
        }

        void opened(String title, ScreenHandler handler) {
            this.title = Objects.requireNonNullElse(title, "");
            beginSettling(handler);
        }

        void tick(MinecraftClient client) {
            if (client.player == null || client.getNetworkHandler() == null) {
                abort(client, Reason.NOT_CONNECTED, "Disconnected while navigating");
                return;
            }

            if (now() >= deadline) {
                abort(client, Reason.TIMEOUT, timeoutMessage());
                return;
            }

            if (phase == Phase.WAITING_FOR_OPEN) {
                return;
            }

            if (client.player == null) {
                abort(client, Reason.NOT_CONNECTED, "Disconnected while navigating");
                return;
            }

            ScreenHandler current = client.player.currentScreenHandler;

            if (current == client.player.playerScreenHandler) {
                abort(client, Reason.CONTAINER_CLOSED, "Server closed container");
                return;
            }

            if (phase == Phase.WAITING_FOR_RESPONSE) {
                long currentFingerprint = fingerprint(current);
                if (serverUpdates > responseUpdates &&
                    (current.syncId != responseSyncID ||
                    current.getRevision() != responseRevision ||
                    currentFingerprint != responseFingerprint)) {
                        beginSettling(current);
                    }
                return;
            }

            if (phase != Phase.SETTLING) {
                return;
            }

            if (!contentReceived) {
                return;
            }

            if (current != handler) {
                beginSettling(current);
            }

            long currentFingerprint = fingerprint(current);
            
            if (currentFingerprint != fingerprint) {
                fingerprint = currentFingerprint;
                stableTicks = 0;
                snapshot = snapshot(title, current, client);
                return;
            }
            
            snapshot = snapshot(title, current, client);
            
            if (++stableTicks < requiredSettleTicks) {
                return;
            }

            if (actionIndex >= actions.size()) {
                complete(client, snapshot);
                return;
            }

            perform(client, current);
        }

        void beginSettling(ScreenHandler handler) {
            this.handler = handler;
            this.phase = Phase.SETTLING;
            this.fingerprint = fingerprint(handler);
            this.stableTicks = 0;
            this.deadline = now() + timeoutMillis;
            MinecraftClient client = MinecraftClient.getInstance();
            this.snapshot = snapshot(title, handler, client);
        }

        void perform(MinecraftClient client, ScreenHandler current) {
            ContainerNavigation.Action action = actions.get(actionIndex);

            if (action instanceof SlotAction click) {
                int slot = click.activation().find(snapshot).orElse(-1);

                if (slot < 0) {
                    abort(client, Reason.ACTIVATION_NOT_FOUND, "No item found for container action " + actionIndex + " in '" + title + "'");
                    return;
                }

                if (slot >= current.slots.size()) {
                    abort(client, Reason.INVALID_SLOT, "Slot " + slot + " is outside container '" + title + "'");
                    return;
                }

                client.interactionManager.clickSlot(current.syncId, slot, click.button().protocolButton(), click.button().actionType(), client.player);
            } else if (action instanceof HandlerButtonAction button) {
                client.interactionManager.clickButton(current.syncId, button.buttonId());
            }

            actionIndex++;
            responseSyncID = current.syncId;
            responseRevision = current.getRevision();
            responseFingerprint = fingerprint(current);
            responseUpdates = serverUpdates;
            phase = Phase.WAITING_FOR_RESPONSE;
            deadline = now() + timeoutMillis;
        }

        String timeoutMessage() {
            return switch (phase) {
                case WAITING_FOR_OPEN -> "Timed out waiting for " + command;
                case WAITING_FOR_RESPONSE -> "No response received for action " + (actionIndex - 1);
                case SETTLING -> "Not settled for: " + Math.max(-1, actionIndex - 1);
                case QUEUED -> "Navigation timed out";
            };
        }
    }

    /** A copy of every slot in {@code handler}, also usable for menus the player opened themselves */
    public static ContainerSnapshot snapshot(String title, ScreenHandler handler, MinecraftClient client) {
        List<ItemSnapshot> items = new java.util.ArrayList<>(handler.slots.size());

        for (Slot slot : handler.slots) {
            ItemStack stack = slot.getStack().copy();
            LoreComponent component = stack.get(DataComponentTypes.LORE);

            List<String> lore;
            if (component == null) {
                lore = List.of();
            } else {
                lore = component.lines().stream().map(line -> line.getString()).toList();
            }

            boolean containerSlot;

            if (client.player == null) {
                containerSlot = true;
            } else {
                containerSlot = slot.inventory != client.player.getInventory();
            }

            
            String itemName;
            if (stack.isEmpty()) {
                itemName = "";
            } else {
                itemName = stack.getName().getString();
            }
            
            ItemSnapshot snapshot = new ItemSnapshot(slot.id, Registries.ITEM.getId(stack.getItem()), stack.getCount(), itemName, lore, containerSlot, stack);
            items.add(snapshot);
        }

        return new ContainerSnapshot(title, handler.syncId, handler.getRevision(), items);
    }

    private static long fingerprint(ScreenHandler handler) {
        long hash = 0xcbf29ce484222325L;
        hash = mix(hash, handler.syncId);
        hash = mix(hash, handler.getRevision());

        for (Slot slot : handler.slots) {
            ItemStack stack = slot.getStack();
            hash = mix(hash, slot.id);
            hash = mix(hash, Registries.ITEM.getRawId(stack.getItem()));
            hash = mix(hash, stack.getCount());
            hash = mix(hash, stack.getComponents().hashCode());
        }
        
        return hash;
    }

    private static long mix(long hash, int value) {
        hash ^= value;
        return hash * 0x100000001b3L;
    }
}
