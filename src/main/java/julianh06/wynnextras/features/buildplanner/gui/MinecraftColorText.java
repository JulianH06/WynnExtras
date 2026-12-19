package julianh06.wynnextras.features.buildplanner.gui;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

final class MinecraftColorText {
    private MinecraftColorText() {
    }

    static Component parse(String input) {
        String value = input == null ? "" : input;
        MutableComponent result = Component.empty();
        StringBuilder segment = new StringBuilder();
        ChatFormatting current = ChatFormatting.WHITE;
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if ((character == '&' || character == '\u00a7') && index + 1 < value.length()) {
                ChatFormatting next = ChatFormatting.getByCode(value.charAt(index + 1));
                if (next != null) {
                    append(result, segment, current);
                    current = next == ChatFormatting.RESET ? ChatFormatting.WHITE : next;
                    index++;
                    continue;
                }
            }
            segment.append(character);
        }
        append(result, segment, current);
        return result;
    }

    static String plain(String input) {
        String value = input == null ? "" : input;
        StringBuilder result = new StringBuilder();
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if ((character == '&' || character == '\u00a7')
                    && index + 1 < value.length()
                    && ChatFormatting.getByCode(value.charAt(index + 1)) != null) {
                index++;
                continue;
            }
            result.append(character);
        }
        return result.toString();
    }

    private static void append(
            MutableComponent result, StringBuilder segment, ChatFormatting formatting
    ) {
        if (segment.isEmpty()) {
            return;
        }
        result.append(Component.literal(segment.toString()).withStyle(formatting));
        segment.setLength(0);
    }
}
