package com.qshop.sellbox;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** Exercises the optional envelope with actual Minecraft components, not stubs. */
public final class BusinessNoticeChecks {
    public static void main(String[] args) {
        Component original = Component.translatable("qshop_sellbox.message.sold", 3, "7", "Coins")
                .withStyle(Style.EMPTY.withInsertion("original insert"));
        Component marked = BusinessNotice.mark(original);
        require(marked.getStyle().equals(Style.EMPTY), "root is unstyled");
        require(marked.getSiblings().size() == 2, "marker and original only");
        Component marker = marked.getSiblings().get(0);
        require(marker.getString().isEmpty(), "marker has zero visible text");
        String id = marker.getStyle().getInsertion();
        require(id != null && id.startsWith("bubbleanyway.notice.v1/qshop_sellbox/"), "stable protocol/source");
        UUID.fromString(id.substring(id.lastIndexOf('/') + 1));
        require(marked.getSiblings().get(1) == original, "unmodified original component");
        require(original.getStyle().getInsertion().equals("original insert"), "original style intact");
        require(marked.getString().equals(original.getString()), "native fallback text remains unchanged");
        require(!id.equals(BusinessNotice.mark(original).getSiblings().get(0).getStyle().getInsertion()),
                "independent events differ even with identical text");
        System.out.println("SellBox business notice envelope: PASS");
    }

    private static void require(boolean condition, String explanation) {
        if (!condition) throw new AssertionError(explanation);
    }
}
