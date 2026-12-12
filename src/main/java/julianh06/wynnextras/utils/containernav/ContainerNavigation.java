package julianh06.wynnextras.utils.containernav;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;

import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Identifier;

/**
 * Builds an asynchronous sequence of interactions with a server provided container menu
 *
 * <pre>{@code
 * CompletableFuture<ContainerSnapshot> result = new ContainerNavigation("/gu manage")
 *     .activate(Activation.itemName("Territories"), MouseButton.PRIMARY)
 *     .activate(Activation.itemLore("Manage permissions"))
 *     .read();
 *
 * result.thenAccept(menu -> {
 *     String title = menu.containerName();
 *     String firstLine = menu.item(11).flatMap(ItemSnapshot::firstLoreLine).orElse("");
 * });
 * }</pre>
 *
 * ContainerNavigation is single use and is thread safe
 */
public final class ContainerNavigation {
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);
    private static final int DEFAULT_SETTLE_TICKS = 2;

    private final String command;
    private final boolean attachOpenContainer;
    private final List<Action> actions = new ArrayList<>();
    private Duration timeout = DEFAULT_TIMEOUT;
    private int settleTicks = DEFAULT_SETTLE_TICKS;
    private boolean leaveOpen;
    private boolean started;

    public ContainerNavigation(String command) {
        this.command = normalizeCommand(command);
        this.attachOpenContainer = false;
    }

    static final String INVENTORY_CLICK = "\u0001inventory-slot:";

    private ContainerNavigation(String rawStart, boolean raw) {
        this.command = rawStart;
        this.attachOpenContainer = false;
    }


    /**
     *  Starts by clicking on item in an inventory slot, 36 - 44 for hotbar
     */
    public static ContainerNavigation fromInventoryClick(int slotId) {
        if (slotId < 0 || slotId > 45) {
            throw new IllegalArgumentException("slotId must be within the player inventory");
        }

        return new ContainerNavigation(INVENTORY_CLICK + slotId, true);
    }

    private ContainerNavigation() {
        this.command = null;
        this.attachOpenContainer = true;
    }

    /**
     * Starts from the currently open handler instead and claims for navigation
     * a visible handled screen or one retained by an earlier navigation using {@link #leaveOpen()}
     */
    public static ContainerNavigation fromOpenContainer() {
        return new ContainerNavigation();
    }

    /**
     * activate(...) family adds an activation rule to the navigation sequence
     * The first rule is applied to the menu opened by the command or fromOpenContainer()
     * and each subsequent rule is applied to the menu opened by the previous activation
     */

    public ContainerNavigation activate(Activation activation) {
        return activate(activation, MouseButton.PRIMARY);
    }

    public ContainerNavigation activate(Activation activation, MouseButton button) {
        mutable();
        actions.add(new SlotAction(Objects.requireNonNull(activation, "activation"), Objects.requireNonNull(button, "button")));
        return this;
    }

    /**
     * activateButton(...) adds a handler button click to the navigation sequence
     * The first button is applied to the menu opened by the command or fromOpenContainer()
     * and each subsequent button is applied to the menu opened by the previous activation
     */
    public ContainerNavigation activateButton(int buttonId) {
        mutable();

        if (buttonId < 0) {
            throw new IllegalArgumentException("buttonId must be more than 0");
        }

        actions.add(new HandlerButtonAction(buttonId));

        return this;
    }

    /** Maximum wait for the initial menu and for each individual menu response */
    public ContainerNavigation timeout(Duration timeout) {
        mutable();
        Objects.requireNonNull(timeout, "timeout");

        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must be positive");
        }

        this.timeout = timeout;
        
        return this;
    }

    /** Number of unchanged client ticks required before an arrived menu is acted upon
     *  to prevent navigating while menu is updating
     */
    public ContainerNavigation settleTicks(int ticks) {
        mutable();
        
        if (ticks < 1) {
            throw new IllegalArgumentException("settleTicks must be at least one");
        }

        this.settleTicks = ticks;

        return this;
    }

    /** Keeps the final handler open so another {@link #fromOpenContainer()} run can continue it */
    public ContainerNavigation leaveOpen() {
        mutable();
        this.leaveOpen = true;

        return this;
    }

    /** Starts the navigation and returns the final readonly snapshot */
    public CompletableFuture<ContainerSnapshot> read() {
        mutable();
        started = true;

        return ContainerNavigationRuntime.submit(command, attachOpenContainer, List.copyOf(actions), timeout, settleTicks, leaveOpen);
    }

    /**
     * Starts the navigation and returns the final readonly snapshot to the provided consumer
     * @param reader called when the navigation completes successfully
     * @return a future which completes when the navigation completes successfully or exceptionally
     */
    public CompletableFuture<ContainerSnapshot> read(Consumer<ContainerSnapshot> reader) {
        Objects.requireNonNull(reader, "reader");
        CompletableFuture<ContainerSnapshot> future = read();
        future.thenAccept(reader);

        return future;
    }

    /*
     * Starts the navigation and returns every final menu item matching {@code query}.
     */
    public CompletableFuture<List<ItemSnapshot>> readItems(ItemQuery query) {
        Objects.requireNonNull(query, "query");

        return read().thenApply(menu -> menu.query(query));
    }

    /** Starts the navigation and returns the first final menu item matching {@code query}. */
    public CompletableFuture<Optional<ItemSnapshot>> readItem(ItemQuery query) {
        Objects.requireNonNull(query, "query");

        return read().thenApply(menu -> menu.queryFirst(query));
    }

    private void mutable() {
        if (started) {
            throw new IllegalStateException("ContainerNavigation instances are not reusable");
        }
    }

    private static String normalizeCommand(String command) {
        String value = Objects.requireNonNull(command, "command").trim();

        if (value.startsWith("/")) {
            value = value.substring(1);
        }

        if (value.isBlank()) {
            throw new IllegalArgumentException("command must not be blank");
        }

        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("command must be one line");
        }

        return value;
    }

    public enum MouseButton {
        PRIMARY(0, SlotActionType.PICKUP),
        SECONDARY(1, SlotActionType.PICKUP),
        SHIFT_PRIMARY(0, SlotActionType.QUICK_MOVE),
        SHIFT_SECONDARY(1, SlotActionType.QUICK_MOVE);

        private final int protocolButton;
        private final SlotActionType actionType;

        MouseButton(int protocolButton, SlotActionType actionType) {
            this.protocolButton = protocolButton;
            this.actionType = actionType;
        }
        
        int protocolButton() {
            return protocolButton;
        }
        
        SlotActionType actionType() {
            return actionType;
        }
    }

    /** A reusable rule which resolves an item slot from the latest settled snapshot */
    @FunctionalInterface
    public interface Activation {
        OptionalInt find(ContainerSnapshot container);

        static Activation slot(int slot) {
            if (slot < 0) throw new IllegalArgumentException("slot must be non-negative");
            return container -> container.item(slot).isPresent() ? OptionalInt.of(slot) : OptionalInt.empty();
        }

        /** Case insensitive substring match against either displayed name or lore */
        static Activation item(String nameOrLore) {
            String query = normalizedQuery(nameOrLore);
            return item(value -> value.searchableText().toLowerCase(Locale.ROOT).contains(query));
        }

        /** Case insensitive substring match against the displayed item name */
        static Activation itemName(String name) {
            String query = normalizedQuery(name);
            return item(value -> value.name().toLowerCase(Locale.ROOT).contains(query));
        }

        /** Case insensitive substring match against any lore line */
        static Activation itemLore(String lore) {
            String query = normalizedQuery(lore);
            return item(value -> value.lore().stream()
                    .anyMatch(line -> line.toLowerCase(Locale.ROOT).contains(query)));
        }

        /** Matches the provided predicate against each item snapshot in the container
         * returning the first slot which matches or empty if none match
         */
        static Activation item(Predicate<ItemSnapshot> predicate) {
            Objects.requireNonNull(predicate, "predicate");
            return container -> container.items().stream()
                    .filter(ItemSnapshot::containerSlot)
                    .filter(item -> !item.empty())
                    .filter(predicate)
                    .mapToInt(ItemSnapshot::slot)
                    .findFirst();
        }

        /** Allows advanced callers to include player inventory slots explicitly */
        static Activation anySlot(Predicate<ItemSnapshot> predicate) {
            Objects.requireNonNull(predicate, "predicate");
            return container -> container.items().stream().filter(predicate)
                    .mapToInt(ItemSnapshot::slot).findFirst();
        }

        private static String normalizedQuery(String query) {
            String value = Objects.requireNonNull(query, "query").strip().toLowerCase(Locale.ROOT);
            if (value.isEmpty()) throw new IllegalArgumentException("item query must not be blank");

            return value;
        }
    }

    /** reusable rule which resolves a handler button from the latest settled snapshot */
    public static final class ItemQuery implements Predicate<ItemSnapshot> {
        private final Predicate<ItemSnapshot> predicate;

        private ItemQuery(Predicate<ItemSnapshot> predicate) {
            this.predicate = predicate;
        }

        public static ItemQuery all() {
            return new ItemQuery(item -> true);
        }

        public static ItemQuery where(Predicate<ItemSnapshot> predicate) {
            return new ItemQuery(Objects.requireNonNull(predicate, "predicate"));
        }

        public static ItemQuery nameContains(String text) {
            String query = normalizedQuery(text);

            return where(item -> item.name().toLowerCase(Locale.ROOT).contains(query));
        }

        public static ItemQuery nameEquals(String text) {
            String query = normalizedQuery(text);

            return where(item -> item.name().toLowerCase(Locale.ROOT).equals(query));
        }

        public static ItemQuery loreContains(String text) {
            String query = normalizedQuery(text);

            return where(item -> item.lore().stream()
                                            .anyMatch(line -> line.toLowerCase(Locale.ROOT)
                                            .contains(query)));
        }

        public static ItemQuery textContains(String text) {
            String query = normalizedQuery(text);

            return where(item -> item.searchableText().toLowerCase(Locale.ROOT).contains(query));
        }

        public static ItemQuery itemId(Identifier id) {
            Objects.requireNonNull(id, "id");
            
            return where(item -> item.itemId().equals(id));
        }

        public static ItemQuery itemId(String id) {
            return itemId(Identifier.of(Objects.requireNonNull(id, "id")));
        }

        public static ItemQuery slot(int slot) {
            if (slot < 0) {
                throw new IllegalArgumentException("slot must be non-negative");
            }

            return where(item -> item.slot() == slot);
        }

        public static ItemQuery slots(int... slots) {
            Objects.requireNonNull(slots, "slots");
            int[] copy = slots.clone();

            if (Arrays.stream(copy).anyMatch(slot -> slot < 0)) {
                throw new IllegalArgumentException("slots must be positive");
            }

            return where(item -> Arrays.stream(copy).anyMatch(slot -> slot == item.slot()));
        }

        public static ItemQuery slotRange(int fromInclusive, int toExclusive) {
            if (fromInclusive < 0 || toExclusive < fromInclusive) {
                throw new IllegalArgumentException("invalid slot range");
            }

            return where(item -> item.slot() >= fromInclusive && item.slot() < toExclusive);
        }

        public ItemQuery and(ItemQuery other) {
            Objects.requireNonNull(other, "other");

            return where(predicate.and(other.predicate));
        }

        public ItemQuery or(ItemQuery other) {
            Objects.requireNonNull(other, "other");

            return where(predicate.or(other.predicate));
        }

        public ItemQuery negate() {
            return where(predicate.negate());
        }

        public ItemQuery nonEmpty() {
            return and(where(item -> !item.empty()));
        }

        public ItemQuery containerOnly() {
            return and(where(ItemSnapshot::containerSlot));
        }

        public ItemQuery playerInventoryOnly() {
            return and(where(item -> !item.containerSlot()));
        }

        public ItemQuery countAtLeast(int count) {
            if (count < 0) {
                throw new IllegalArgumentException("count must be positive");
            }
            
            return and(where(item -> item.count() >= count));
        }

        @Override public boolean test(ItemSnapshot item) {
            return predicate.test(Objects.requireNonNull(item, "item"));
        }

        private static String normalizedQuery(String query) {
            String value = Objects.requireNonNull(query, "query").strip().toLowerCase(Locale.ROOT);

            if (value.isEmpty()) {
                throw new IllegalArgumentException("query must not be blank");
            }

            return value;
        }
    }

    /** Readonly copy of an item at the time the menu settled */
    public record ItemSnapshot(int slot, Identifier itemId, int count, String name, List<String> lore, boolean containerSlot, ItemStack stack) {
        public ItemSnapshot {
            Objects.requireNonNull(itemId, "itemId");
            Objects.requireNonNull(name, "name");
            lore = List.copyOf(lore);
            stack = stack.copy();
        }

        @Override public ItemStack stack() {
            return stack.copy();
        }

        public boolean empty() {
            return stack.isEmpty();
        }

        public Optional<String> firstLoreLine() {
            return lore.stream().findFirst();
        }

        public String searchableText() {
            return name + "\n" + String.join("\n", lore);
        }
    }

    /** Immutable result safe to retain after the backing server container is closed. */
    public record ContainerSnapshot(String containerName, int syncId, int revision, List<ItemSnapshot> items) {
        public ContainerSnapshot {
            Objects.requireNonNull(containerName, "containerName");
            items = List.copyOf(items);
        }

        public Optional<ItemSnapshot> item(int slot) {
            return items.stream().filter(item -> item.slot() == slot).findFirst();
        }

        /** Reads several explicit slots in the supplied order */
        public List<ItemSnapshot> items(int... slots) {
            Objects.requireNonNull(slots, "slots");
            List<ItemSnapshot> result = new ArrayList<>(slots.length);

            for (int slot : slots) {
                item(slot).ifPresent(result::add);
            }

            return List.copyOf(result);
        }

        /** Returns every item matching the query in screen handler slot order. */
        public List<ItemSnapshot> query(ItemQuery query) {
            Objects.requireNonNull(query, "query");

            return items.stream().filter(query).toList();
        }

        public Optional<ItemSnapshot> queryFirst(ItemQuery query) {
            Objects.requireNonNull(query, "query");

            return items.stream().filter(query).findFirst();
        }

        public ItemSnapshot requireFirst(ItemQuery query) {
            return queryFirst(query).orElseThrow(() -> new NoSuchElementException("No item matched the container query"));
        }

        public List<ItemSnapshot> containerItems() {
            return items.stream().filter(ItemSnapshot::containerSlot).toList();
        }
    }

    public static final class NavigationException extends RuntimeException {
        private final Reason reason;
        private final int actionIndex;
        private final ContainerSnapshot lastSnapshot;

        NavigationException(Reason reason, String message, int actionIndex, ContainerSnapshot lastSnapshot) {
            super(message);
            this.reason = reason;
            this.actionIndex = actionIndex;
            this.lastSnapshot = lastSnapshot;
        }

        public Reason reason() {
            return reason;
        }

        public int actionIndex() {
            return actionIndex;
        }

        public Optional<ContainerSnapshot> lastSnapshot() {
            return Optional.ofNullable(lastSnapshot);
        }
    }

    public enum Reason {
        NOT_CONNECTED,
        NO_OPEN_CONTAINER,
        CONTAINER_ALREADY_OPEN,
        TIMEOUT,
        CONTAINER_CLOSED,
        ACTIVATION_NOT_FOUND,
        INVALID_SLOT,
        INTERRUPTED
    }

    sealed interface Action permits SlotAction, HandlerButtonAction {}

    record SlotAction(Activation activation, MouseButton button) implements Action {}

    record HandlerButtonAction(int buttonId) implements Action {}
}
