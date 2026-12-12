package julianh06.wynnextras.features.shoppinglist.service;

import julianh06.wynnextras.features.shoppinglist.cart.ShoppingCart;
import julianh06.wynnextras.features.shoppinglist.cart.ShoppingEntry;
import julianh06.wynnextras.features.shoppinglist.model.RequirementType;

import java.util.ArrayList;
import java.util.List;

public class ShoppingCartData {
    private static final int CURRENT_SCHEMA_VERSION = 1;

    private int schemaVersion = CURRENT_SCHEMA_VERSION;
    private List<EntryData> entries = new ArrayList<>();

    public static ShoppingCartData fromCart(ShoppingCart cart) {
        ShoppingCartData data = new ShoppingCartData();
        if (cart == null) {
            return data;
        }

        for (var entry : cart.entries().entrySet()) {
            data.entries.add(EntryData.from(entry.getKey(), entry.getValue(), cart.speedAmount(entry.getKey())));
        }
        return data;
    }

    public ShoppingCart toCart() {
        ShoppingCart cart = new ShoppingCart();
        if (entries == null) {
            return cart;
        }

        for (EntryData entry : entries) {
            if (entry == null) {
                continue;
            }
            ShoppingEntry shoppingEntry = entry.toShoppingEntry();
            if (entry.speedAmount == null) cart.add(shoppingEntry, entry.requiredAmount());
            else cart.add(shoppingEntry, entry.requiredAmount(), entry.speedAmount);
        }
        return cart;
    }

    public int schemaVersion() {
        return schemaVersion <= 0 ? CURRENT_SCHEMA_VERSION : schemaVersion;
    }

    public int version() {
        return schemaVersion();
    }

    public List<EntryData> entries() {
        return entries == null ? List.of() : List.copyOf(entries);
    }

    public static class EntryData {
        private String id;
        private String displayName;
        private RequirementType type;
        private int materialTier;
        private String source;
        private int requiredAmount;
        private Integer speedAmount;

        private EntryData() {}

        private EntryData(
                String id,
                String displayName,
                RequirementType type,
                int materialTier,
                String source,
                int requiredAmount) {
            this.id = id;
            this.displayName = displayName;
            this.type = type;
            this.materialTier = materialTier;
            this.source = source;
            this.requiredAmount = requiredAmount;
        }

        static EntryData from(ShoppingEntry entry, int requiredAmount, int speedAmount) {
            EntryData data = new EntryData(
                    entry.id(),
                    entry.displayName(),
                    entry.type(),
                    entry.materialTier(),
                    entry.source(),
                    Math.max(0, requiredAmount));
            data.speedAmount = speedAmount;
            return data;
        }

        ShoppingEntry toShoppingEntry() {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException("Shopping list cart entry id is blank");
            }
            if (displayName == null || displayName.isBlank()) {
                throw new IllegalArgumentException("Shopping list cart entry display name is blank");
            }
            return new ShoppingEntry(id, displayName, type, materialTier, source);
        }

        int requiredAmount() {
            if (requiredAmount <= 0) {
                throw new IllegalArgumentException("Shopping list cart entry required amount must be positive");
            }
            return requiredAmount;
        }

        public String id() {
            return id;
        }

        public String displayName() {
            return displayName;
        }

        public RequirementType type() {
            return type;
        }

        public int materialTier() {
            return materialTier;
        }

        public String source() {
            return source;
        }

        public int amount() {
            return requiredAmount;
        }
    }
}
