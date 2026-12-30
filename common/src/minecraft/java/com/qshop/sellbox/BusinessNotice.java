package com.qshop.sellbox;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * Optional presentation hint, transported by Minecraft's normal system messages.
 * No Bubble dependency or channel. Clients unaware of the marker see exactly the
 * original text and style. Use one wrapped component per logical notification.
 */
final class BusinessNotice {
    private static final String PREFIX = "bubbleanyway.notice.v1/qshop_sellbox/";

    private BusinessNotice() {}

    static Component mark(Component message) {
        return Component.empty()
                .append(Component.empty().withStyle(Style.EMPTY.withInsertion(PREFIX + UUID.randomUUID())))
                .append(message);
    }
}
