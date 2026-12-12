package julianh06.wynnextras.features.shoppinglist.service;

import julianh06.wynnextras.features.shoppinglist.cart.ShoppingEntry;
import julianh06.wynnextras.features.shoppinglist.model.RequirementType;

public final class ShoppingListRequirementCalculator {
    private ShoppingListRequirementCalculator() {}

    public static int adjustedRequired(ShoppingEntry entry, int baseRequired, int outputCount,
                                       boolean professionSpeedEnabled) {
        int requiredPerCraft = Math.max(0, baseRequired);
        if (entry != null
                && entry.type() == RequirementType.MATERIAL
                && professionSpeedEnabled) {
            if (requiredPerCraft > 0) {
                requiredPerCraft = Math.max(1, requiredPerCraft / 2);
            }
        }
        long adjustedRequired = (long) requiredPerCraft * sanitizeOutputCount(outputCount);
        return adjustedRequired > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) adjustedRequired;
    }

    public static int adjustedRequired(int baseRequired, int speedRequired, int outputCount,
                                       boolean professionSpeedEnabled) {
        long required = (long) (professionSpeedEnabled ? speedRequired : baseRequired) * sanitizeOutputCount(outputCount);
        return required > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) required;
    }

    public static int sanitizeMultiplier(int multiplier) {
        return sanitizeOutputCount(multiplier);
    }

    public static int sanitizeOutputCount(int outputCount) {
        return Math.max(1, outputCount);
    }

    public static int outputClickIncrement(boolean shiftDown) {
        return shiftDown ? 10 : 1;
    }

    public static int addOutputs(int currentOutputCount, int increment) {
        long next = (long) sanitizeOutputCount(currentOutputCount) + Math.max(0, increment);
        return next > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) next;
    }

    public static int subtractOutputs(int currentOutputCount, int decrement) {
        long next = (long) sanitizeOutputCount(currentOutputCount) - Math.max(0, decrement);
        return (int) Math.max(1, next);
    }
}
