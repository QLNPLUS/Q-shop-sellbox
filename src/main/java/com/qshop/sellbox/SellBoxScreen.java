package com.qshop.sellbox;

import com.mojang.blaze3d.systems.RenderSystem;
import com.qshop.sellbox.client.SellBoxEmiCompat;
import com.qshop.sellbox.client.SellBoxLayoutDebug;
import com.qshop.sellbox.client.SellBoxTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class SellBoxScreen extends AbstractContainerScreen<SellBoxMenu> {
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int DARK_TEXT_COLOR = 0xFF555555;
    private static final int ONLINE_COLOR = 0xFF2E8B57;
    private static final int OFFLINE_COLOR = 0xFFC0392B;
    private static final int BUTTON_MIN_WIDTH = 20;
    private static final int BUTTON_HEIGHT = 16;
    private static final int TAB_MAX_HEIGHT = 22;
    private static final int TAB_MIN_HEIGHT = 14;
    private static final int TAB_GAP = 4;
    private static final int TAB_PANEL_GAP = 2;
    private static final List<SellBoxLayoutDebug.Widget> OWNER_CHECKBOXES = List.of(
            SellBoxLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, SellBoxLayoutDebug.Widget.CHAT_NOTIFICATION,
            SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN);

    private enum IntervalUnit {
        SECONDS("qshop_sellbox.unit.seconds", 20L),
        MINUTES("qshop_sellbox.unit.minutes", 20L * 60L),
        HOURS("qshop_sellbox.unit.hours", 20L * 60L * 60L),
        GAME_DAYS("qshop_sellbox.unit.game_days", 24000L);

        private final String translationKey;
        private final long ticks;

        IntervalUnit(String translationKey, long ticks) {
            this.translationKey = translationKey;
            this.ticks = ticks;
        }

        private IntervalUnit next() {
            IntervalUnit[] values = values();
            return values[(ordinal() + 1) % values.length];
        }

        private long toTicks(long amount) {
            return Math.max(1L, amount) * ticks;
        }

        private long fromTicks(long ticks) {
            return Math.max(1L, Math.round((double) ticks / this.ticks));
        }
    }

    private int tab;
    private final ViewTabButton[] tabButtons = new ViewTabButton[2];
    private IntervalUnit intervalUnit = IntervalUnit.SECONDS;
    private LayeredEditBox intervalInput;
    private boolean settingsCommitted;

    private static final class LayeredEditBox extends EditBox {
        private boolean manualRender;

        private LayeredEditBox(Font font, int x, int y, int width, int height, Component message) {
            super(font, x, y, width, height, message);
        }

        private void renderManually(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            manualRender = true;
            render(graphics, mouseX, mouseY, partialTick);
            manualRender = false;
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            if (manualRender) {
                super.renderWidget(graphics, mouseX, mouseY, partialTick);
            }
        }
    }

    private final class ViewTabButton extends AbstractButton {
        private final int view;
        private final ItemStack icon;

        private ViewTabButton(int view, int x, int y, int width, int height) {
            super(x, y, width, height, tabLabel(view));
            this.view = view;
            this.icon = tabIcon(view);
        }

        @Override
        public void onPress() {
            setTab(view);
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = tab == view;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            SellBoxTextures.viewTab(graphics, x, y, w, h, selected, isHoveredOrFocused(), active);
            int iconSize = h >= 18 ? 16 : 12;
            String label = getMessage().getString();
            int budget = w - iconSize - 12;
            if (font.width(label) > budget) {
                label = font.plainSubstrByWidth(label, Math.max(0, budget - font.width("…"))) + "…";
            }
            int contentX = x + (w - iconSize - 4 - font.width(label)) / 2;
            graphics.pose().pushPose();
            graphics.pose().translate(contentX, y + (h - iconSize) / 2, 40);
            float scale = iconSize / 16.0F;
            graphics.pose().scale(scale, scale, 1);
            graphics.renderItem(icon, 0, 0);
            graphics.pose().popPose();
            graphics.drawString(font, label, contentX + iconSize + 4, y + (h - font.lineHeight) / 2 + 1,
                    active ? (selected ? 0xFF172611 : 0xFF252525) : 0xFF555555, false);
            if (active && isFocused()) {
                int color = 0xFFFFEBC1;
                graphics.fill(x + 3, y + 4, x + 4, y + h - 4, color);
                graphics.fill(x + w - 4, y + 4, x + w - 3, y + h - 4, color);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
            if (tab == view) {
                output.add(NarratedElementType.HINT, Component.translatable("qshop_sellbox.tab.selected"));
            }
        }
    }

    public SellBoxScreen(SellBoxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 74;
    }

    @Override
    protected void init() {
        String intervalDraft = intervalInput == null ? null : intervalInput.getValue();
        boolean restoreIntervalFocus = tab == 1 && intervalInput != null && intervalInput.isFocused();
        super.init();
        leftPos = (width - imageWidth) / 2;
        int spaceAbove = Math.max(0, height - imageHeight);
        topPos = Math.max((height - imageHeight) / 2, Math.min(spaceAbove, TAB_MAX_HEIGHT + TAB_PANEL_GAP));
        SellBoxLayoutDebug.beginScreen();
        for (int view = 0; view < tabButtons.length; view++) {
            // Registered for keyboard focus and narration; render on the explicit GUI layer below.
            tabButtons[view] = addWidget(new ViewTabButton(view, tabX(view), tabY(view), tabWidth(), tabHeight()));
        }
        // Keep the widget slightly inside the 96x12 texture, matching Q-shop's input layout.
        intervalInput = new LayeredEditBox(font, screenX(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 10),
                screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 123), 92, 14,
                Component.translatable("qshop_sellbox.setting.interval_input"));
        intervalInput.setMaxLength(9);
        intervalInput.setFilter(value -> value.matches("\\d*"));
        intervalInput.setBordered(false);
        intervalInput.setTextColor(TEXT_COLOR);
        intervalInput.setTextColorUneditable(TEXT_COLOR);
        intervalInput.setCanLoseFocus(true);
        intervalInput.setValue(intervalDraft != null ? intervalDraft : Long.toString(intervalUnit.fromTicks(menu.saleIntervalTicks())));
        // The input overlaps the player inventory's second row on the item tab.
        // Keep it out of the widget hit-test tree until the settings tab is active.
        intervalInput.setVisible(tab == 1);
        addRenderableWidget(intervalInput);
        if (restoreIntervalFocus) setFocused(intervalInput);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        SellBoxTextures.background(graphics, leftPos, topPos);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x66000000);
        renderBg(graphics, partialTick, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (tab == 0) {
            // Match the vanilla container labels: dark text without a drop shadow.
            graphics.drawString(font, title,
                    layoutX(SellBoxLayoutDebug.Widget.ITEM_TITLE, 8),
                    layoutY(SellBoxLayoutDebug.Widget.ITEM_TITLE, 6),
                    DARK_TEXT_COLOR, false);
            graphics.drawString(font, Component.translatable("container.inventory"),
                    layoutX(SellBoxLayoutDebug.Widget.ITEM_INVENTORY, 8),
                    layoutY(SellBoxLayoutDebug.Widget.ITEM_INVENTORY, inventoryLabelY - 1),
                    DARK_TEXT_COLOR, false);
        } else {
            drawText(graphics, Component.translatable("qshop_sellbox.tab.owner"), 8, 6, TEXT_COLOR);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        SellBoxEmiCompat.setSettingsSuppressed(tab == 1);
        syncIntervalInputPosition();
        syncTabPositions();
        if (tab == 0) {
            // Keep the vanilla container path on the item page, including item tooltips.
            super.render(graphics, mouseX, mouseY, partialTick);
            flushAll(graphics);
        } else {
            // The settings page has no visible slots; avoid rendering their item decorations
            // in the first place instead of trying to cover them afterward.
            renderBackground(graphics, mouseX, mouseY, partialTick);
            graphics.flush();
        }

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        if (tab == 1) {
            // Submit the opaque page background after the slot item buffer, then render content.
            SellBoxTextures.ownerBackground(graphics, leftPos, topPos);
            flushAll(graphics);
            renderOwnerPage(graphics, mouseX, mouseY);
        }
        for (ViewTabButton button : tabButtons) button.render(graphics, mouseX, mouseY, partialTick);
        graphics.flush();
        graphics.pose().popPose();

        if (tab == 1 && intervalInput != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 400);
            intervalInput.renderManually(graphics, mouseX, mouseY, partialTick);
            graphics.flush();
            graphics.pose().popPose();
        }

        if (tab == 1) renderOwnerTooltips(graphics, mouseX, mouseY);

        if (tab == 0) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 700);
            super.renderTooltip(graphics, mouseX, mouseY);
            graphics.flush();
            graphics.pose().popPose();
        }

        renderDebugOverlay(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        // Render after the custom tab layer so item tooltips cannot be covered by it.
    }

    private static Component tabLabel(int view) {
        return Component.translatable(view == 0 ? "qshop_sellbox.tab.items" : "qshop_sellbox.tab.owner");
    }

    private ItemStack tabIcon(int page) {
        return page == 0 ? SellBoxMod.SELL_BOX_ITEM.get().getDefaultInstance()
                : new ItemStack(Items.PLAYER_HEAD);
    }

    private void renderOwnerPage(GuiGraphics graphics, int mouseX, int mouseY) {
        drawText(graphics, Component.translatable("qshop_sellbox.tab.owner"),
                screenX(SellBoxLayoutDebug.Widget.OWNER_TITLE, 8),
                screenY(SellBoxLayoutDebug.Widget.OWNER_TITLE, 6), TEXT_COLOR);

        drawAvatar(graphics,
                screenX(SellBoxLayoutDebug.Widget.OWNER_AVATAR, 8),
                screenY(SellBoxLayoutDebug.Widget.OWNER_AVATAR, 20), menu.owner());
        // Fit owner details inside the avatar row without drawing beneath the Claim hitbox.
        DebugBounds info = ownerInfoBounds();
        drawText(graphics, fitText(ownerName().getString(), info.width()), info.x(), info.y(), TEXT_COLOR);
        boolean online = ownerOnline();
        Component status = ownerStatus(online);
        drawText(graphics, fitText(status.getString(), info.width()), info.x(), info.y() + font.lineHeight + 1,
                online ? ONLINE_COLOR : OFFLINE_COLOR);

        int ownerButtonX = screenX(SellBoxLayoutDebug.Widget.OWNER_BUTTON, 8);
        int ownerButtonY = screenY(SellBoxLayoutDebug.Widget.OWNER_BUTTON, 45);
        Component ownerLabel = Component.translatable("qshop_sellbox.owner.claim");
        int ownerButtonWidth = buttonWidth(ownerLabel, BUTTON_MIN_WIDTH, imageWidth - 16);
        drawButton(graphics, ownerButtonX, ownerButtonY,
                ownerLabel, ownerButtonWidth,
                inside(mouseX, mouseY, ownerButtonX, ownerButtonY,
                        ownerButtonWidth, BUTTON_HEIGHT));

        drawText(graphics, Component.translatable("qshop_sellbox.setting.mode"),
                screenX(SellBoxLayoutDebug.Widget.MODE_LABEL, 8),
                screenY(SellBoxLayoutDebug.Widget.MODE_LABEL, 69), TEXT_COLOR);
        int modeY = screenY(SellBoxLayoutDebug.Widget.MODE_INTERVAL, 79);
        Component intervalLabel = Component.translatable("qshop_sellbox.mode.interval");
        Component closedGuiLabel = Component.translatable("qshop_sellbox.mode.closed_gui");
        int[] modeWidths = modeButtonWidths(intervalLabel, closedGuiLabel);
        int firstModeX = screenX(SellBoxLayoutDebug.Widget.MODE_INTERVAL, 8);
        drawSegment(graphics, firstModeX, modeY,
                intervalLabel, modeWidths[0],
                menu.sellMode() == SellMode.INTERVAL,
                inside(mouseX, mouseY, firstModeX, modeY, modeWidths[0], 16));
        int secondModeX = screenX(SellBoxLayoutDebug.Widget.MODE_CLOSED_GUI,
                8 + modeWidths[0] + 4);
        int secondModeY = screenY(SellBoxLayoutDebug.Widget.MODE_CLOSED_GUI, 79);
        drawSegment(graphics, secondModeX, secondModeY,
                closedGuiLabel, modeWidths[1],
                menu.sellMode() == SellMode.CLOSED_GUI,
                inside(mouseX, mouseY, secondModeX, secondModeY, modeWidths[1], 16));

        int intervalLabelX = screenX(SellBoxLayoutDebug.Widget.INTERVAL_LABEL, 8);
        int intervalLabelY = screenY(SellBoxLayoutDebug.Widget.INTERVAL_LABEL, 103);
        drawText(graphics, Component.translatable("qshop_sellbox.setting.interval"),
                intervalLabelX, intervalLabelY, TEXT_COLOR);
        int inputX = screenX(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 8);
        int inputY = screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 122);
        SellBoxTextures.input(graphics, inputX, inputY,
                intervalInput != null && intervalInput.isFocused());
        Component unitLabel = Component.translatable(intervalUnit.translationKey);
        int unitButtonWidth = buttonWidth(unitLabel, BUTTON_MIN_WIDTH, imageWidth - 112);
        int unitButtonX = screenX(SellBoxLayoutDebug.Widget.INTERVAL_UNIT, 104);
        int unitButtonY = screenY(SellBoxLayoutDebug.Widget.INTERVAL_UNIT, 120);
        SellBoxTextures.button(graphics, unitButtonX, unitButtonY, unitButtonWidth, BUTTON_HEIGHT,
                inside(mouseX, mouseY, unitButtonX, unitButtonY, unitButtonWidth, BUTTON_HEIGHT), true);
        drawButtonLabel(graphics, unitLabel, unitButtonX, unitButtonY,
                unitButtonWidth, BUTTON_HEIGHT);

        drawCheckboxRow(graphics, mouseX, mouseY, SellBoxLayoutDebug.Widget.ACTION_BAR_NOTIFICATION,
                menu.showActionBarNotification());
        drawCheckboxRow(graphics, mouseX, mouseY, SellBoxLayoutDebug.Widget.CHAT_NOTIFICATION,
                menu.showChatNotification());
        drawCheckboxRow(graphics, mouseX, mouseY, SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN,
                menu.onlyOwnerCanOpen());
    }

    private void drawCheckboxRow(GuiGraphics graphics, int mouseX, int mouseY,
                                 SellBoxLayoutDebug.Widget widget, boolean checked) {
        int x = screenX(widget, 8);
        int y = screenY(widget, checkboxNormalY(widget));
        boolean hovered = inside(mouseX, mouseY, x, y, imageWidth - 16, 12);
        SellBoxTextures.checkbox(graphics, x, y, checked, hovered);
        String label = checkboxLabel(widget).getString();
        drawText(graphics, fitText(label, ownerRightEdge() - x - 16), x + 16, y + 2, TEXT_COLOR);
    }

    private void renderOwnerTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        DebugBounds info = ownerInfoBounds();
        if (menu.owner() != null && (inside(mouseX, mouseY, info.x(), info.y(), info.width(), info.height())
                || inside(mouseX, mouseY, screenX(SellBoxLayoutDebug.Widget.OWNER_AVATAR, 8),
                        screenY(SellBoxLayoutDebug.Widget.OWNER_AVATAR, 20), 20, 20))) {
            graphics.renderTooltip(font, List.of(ownerName(), ownerStatus(ownerOnline()),
                    Component.translatable("qshop_sellbox.owner.uuid", menu.owner().toString())),
                    Optional.empty(), mouseX, mouseY);
            graphics.flush();
            return;
        }
        for (SellBoxLayoutDebug.Widget widget : OWNER_CHECKBOXES) {
            int x = screenX(widget, 8);
            int y = screenY(widget, checkboxNormalY(widget));
            if (!inside(mouseX, mouseY, x, y, imageWidth - 16, 12)) continue;
            Component label = checkboxLabel(widget);
            if (widget == SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN) {
                label = Component.translatable("qshop_sellbox.setting.owner_only_open");
            } else if (font.width(label) <= ownerRightEdge() - x - 16) {
                return;
            }
            graphics.renderTooltip(font, label, mouseX, mouseY);
            graphics.flush();
            return;
        }
    }

    private Component ownerName() {
        return menu.owner() == null || menu.ownerName().isBlank()
                ? Component.translatable("qshop_sellbox.owner.none")
                : Component.literal(menu.ownerName());
    }

    private boolean ownerOnline() {
        return menu.owner() != null && minecraft != null && minecraft.getConnection() != null
                && minecraft.getConnection().getPlayerInfo(menu.owner()) != null;
    }

    private static Component ownerStatus(boolean online) {
        return Component.translatable(online ? "qshop_sellbox.owner.online" : "qshop_sellbox.owner.offline");
    }

    private int ownerRightEdge() {
        return leftPos + imageWidth - 8;
    }

    private DebugBounds ownerInfoBounds() {
        int x = screenX(SellBoxLayoutDebug.Widget.OWNER_INFO, 34);
        int y = screenY(SellBoxLayoutDebug.Widget.OWNER_INFO, 24);
        int height = font.lineHeight * 2 + 1;
        int right = ownerRightEdge();
        int claimX = screenX(SellBoxLayoutDebug.Widget.OWNER_BUTTON, 8);
        int claimY = screenY(SellBoxLayoutDebug.Widget.OWNER_BUTTON, 45);
        int claimW = buttonWidth(Component.translatable("qshop_sellbox.owner.claim"), BUTTON_MIN_WIDTH, imageWidth - 16);
        if (claimY < y + height && claimY + BUTTON_HEIGHT > y && claimX + claimW > x) {
            right = Math.min(right, claimX - 6);
        }
        return new DebugBounds(x, y, Math.max(0, right - x), height);
    }

    private static Component checkboxLabel(SellBoxLayoutDebug.Widget widget) {
        return Component.translatable(switch (widget) {
            case ACTION_BAR_NOTIFICATION -> "qshop_sellbox.setting.action_bar";
            case CHAT_NOTIFICATION -> "qshop_sellbox.setting.chat";
            case OWNER_ONLY_OPEN -> "qshop_sellbox.setting.owner_only_open.short";
            default -> throw new IllegalArgumentException("Not a checkbox row: " + widget);
        });
    }

    private static int checkboxNormalY(SellBoxLayoutDebug.Widget widget) {
        return switch (widget) {
            case ACTION_BAR_NOTIFICATION -> 141;
            case CHAT_NOTIFICATION -> 153;
            case OWNER_ONLY_OPEN -> 165;
            default -> throw new IllegalArgumentException("Not a checkbox row: " + widget);
        };
    }

    private void drawButton(GuiGraphics graphics, int x, int y, Component label,
                            int width, boolean hovered) {
        SellBoxTextures.button(graphics, x, y, width, BUTTON_HEIGHT, hovered, true);
        drawButtonLabel(graphics, label, x, y, width, BUTTON_HEIGHT);
    }

    private void drawSegment(GuiGraphics graphics, int x, int y, Component label,
                             int width, boolean selected, boolean hovered) {
        SellBoxTextures.button(graphics, x, y, width, BUTTON_HEIGHT, hovered, selected);
        drawButtonLabel(graphics, label, x, y, width, BUTTON_HEIGHT);
    }

    private void drawButtonLabel(GuiGraphics graphics, Component label,
                                 int x, int y, int width, int height) {
        int maxTextWidth = Math.max(1, width - 8);
        String text = font.plainSubstrByWidth(label.getString(), maxTextWidth);
        drawCenteredText(graphics, text, x + width / 2,
                y + Math.max(0, (height - font.lineHeight) / 2), TEXT_COLOR);
    }

    private int buttonWidth(Component label, int minimum, int maximum) {
        return Mth.clamp(font.width(label) + 12, minimum, maximum);
    }

    private int[] modeButtonWidths(Component first, Component second) {
        int available = imageWidth - 16;
        int firstWidth = buttonWidth(first, BUTTON_MIN_WIDTH, available);
        int secondWidth = buttonWidth(second, BUTTON_MIN_WIDTH, available);
        if (firstWidth + 4 + secondWidth <= available) {
            return new int[]{firstWidth, secondWidth};
        }

        int firstLimit = Math.max(BUTTON_MIN_WIDTH, (available - 4) / 2);
        firstWidth = Math.min(firstWidth, firstLimit);
        secondWidth = available - 4 - firstWidth;
        return new int[]{firstWidth, Math.max(BUTTON_MIN_WIDTH, secondWidth)};
    }

    private void drawSmallButton(GuiGraphics graphics, int x, int y, String label, boolean hovered) {
        SellBoxTextures.smallButton(graphics, x, y, hovered);
        drawCenteredText(graphics, label, x + 10, y + 5, TEXT_COLOR);
    }

    private void drawAvatar(GuiGraphics graphics, int x, int y, UUID owner) {
        ResourceLocation skin = ResourceLocation.fromNamespaceAndPath(
                "minecraft", "textures/entity/steve.png");
        if (owner != null && Minecraft.getInstance().getConnection() != null) {
            PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(owner);
            if (info != null) skin = info.getSkin().texture();
        }
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, skin);
        graphics.blit(skin, x, y, 20, 20, 8, 8, 8, 8, 64, 64);
        graphics.blit(skin, x, y, 20, 20, 40, 8, 8, 8, 64, 64);
    }

    private void sendSettings(SellMode mode, int intervalTicks) {
        int normalized = Math.max(20, Math.min(intervalTicks, SellBoxBlockEntity.MAX_INTERVAL_TICKS));
        menu.setSettingsData(mode, normalized, menu.showActionBarNotification(),
                menu.showChatNotification(), menu.onlyOwnerCanOpen());
        SellBoxNetwork.sendSettings(menu.pos(), mode, normalized,
                menu.showActionBarNotification(), menu.showChatNotification(),
                menu.onlyOwnerCanOpen());
    }

    private int readIntervalTicks() {
        if (intervalInput == null) return menu.saleIntervalTicks();
        String value = intervalInput.getValue().trim();
        long amount;
        try {
            amount = value.isEmpty() ? 1L : Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            amount = 1L;
        }
        return (int) Math.min(intervalUnit.toTicks(amount), SellBoxBlockEntity.MAX_INTERVAL_TICKS);
    }

    private void commitSettings() {
        if (settingsCommitted) return;
        settingsCommitted = true;
        sendSettings(menu.sellMode(), readIntervalTicks());
    }

    private void updateIntervalInputFromTicks(int ticks) {
        if (intervalInput != null && !intervalInput.isFocused()) {
            intervalInput.setValue(Long.toString(intervalUnit.fromTicks(ticks)));
        }
    }

    public void refreshIntervalInput() {
        updateIntervalInputFromTicks(menu.saleIntervalTicks());
    }

    private void cycleIntervalUnit() {
        intervalUnit = intervalUnit.next();
        unfocusIntervalInput();
    }

    private void setTab(int nextTab) {
        tab = nextTab;
        SellBoxEmiCompat.setSettingsSuppressed(nextTab == 1);
        SellBoxLayoutDebug.ensureSelected(tab);
        if (intervalInput != null) {
            intervalInput.setVisible(nextTab == 1);
            if (nextTab != 1) unfocusIntervalInput();
        }
    }

    private void unfocusIntervalInput() {
        if (intervalInput == null) return;
        if (getFocused() == intervalInput) setFocused(null);
        else intervalInput.setFocused(false);
    }

    private int layoutX(SellBoxLayoutDebug.Widget widget, int normalX) {
        return SellBoxLayoutDebug.x(widget, normalX);
    }

    private int layoutY(SellBoxLayoutDebug.Widget widget, int normalY) {
        return SellBoxLayoutDebug.y(widget, normalY);
    }

    private int screenX(SellBoxLayoutDebug.Widget widget, int normalX) {
        return leftPos + layoutX(widget, normalX);
    }

    private int screenY(SellBoxLayoutDebug.Widget widget, int normalY) {
        return topPos + layoutY(widget, normalY);
    }

    private int tabX(int page) {
        SellBoxLayoutDebug.Widget widget = page == 0
                ? SellBoxLayoutDebug.Widget.TAB_ITEMS : SellBoxLayoutDebug.Widget.TAB_OWNER;
        return screenX(widget, TAB_GAP + page * (tabWidth() + TAB_GAP));
    }

    private int tabY(int page) {
        SellBoxLayoutDebug.Widget widget = page == 0
                ? SellBoxLayoutDebug.Widget.TAB_ITEMS : SellBoxLayoutDebug.Widget.TAB_OWNER;
        return screenY(widget, Math.max(-topPos, -tabHeight() - TAB_PANEL_GAP));
    }

    private int tabWidth() {
        return (imageWidth - 3 * TAB_GAP) / 2;
    }

    private int tabHeight() {
        return Mth.clamp(height - imageHeight - TAB_PANEL_GAP, TAB_MIN_HEIGHT, TAB_MAX_HEIGHT);
    }

    private void syncTabPositions() {
        for (int view = 0; view < tabButtons.length; view++) {
            ViewTabButton button = tabButtons[view];
            if (button != null) {
                button.setX(tabX(view));
                button.setY(tabY(view));
            }
        }
    }

    private void syncIntervalInputPosition() {
        if (intervalInput == null) return;
        intervalInput.setX(screenX(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 10));
        intervalInput.setY(screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 123));
    }

    private void renderDebugOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!SellBoxLayoutDebug.isEnabled()) return;
        DebugBounds bounds = debugBounds(SellBoxLayoutDebug.selected());
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 900);
        SellBoxLayoutDebug.renderOverlay(graphics, font, bounds.x(), bounds.y(),
                bounds.width(), bounds.height());
        graphics.flush();
        graphics.pose().popPose();
    }

    private DebugBounds debugBounds(SellBoxLayoutDebug.Widget widget) {
        return switch (widget) {
            case ITEM_TITLE -> new DebugBounds(leftPos + layoutX(widget, 8),
                    topPos + layoutY(widget, 6), font.width(title), font.lineHeight);
            case ITEM_INVENTORY -> new DebugBounds(leftPos + layoutX(widget, 8),
                    topPos + layoutY(widget, inventoryLabelY - 1),
                    font.width(Component.translatable("container.inventory")), font.lineHeight);
            case TAB_ITEMS, TAB_OWNER -> {
                int page = widget == SellBoxLayoutDebug.Widget.TAB_ITEMS ? 0 : 1;
                yield new DebugBounds(tabX(page), tabY(page), tabWidth(), tabHeight());
            }
            case OWNER_TITLE -> new DebugBounds(screenX(widget, 8), screenY(widget, 6),
                    font.width(Component.translatable("qshop_sellbox.tab.owner")), font.lineHeight);
            case OWNER_AVATAR -> new DebugBounds(screenX(widget, 8), screenY(widget, 20), 20, 20);
            case OWNER_INFO -> ownerInfoBounds();
            case OWNER_BUTTON -> {
                Component label = Component.translatable("qshop_sellbox.owner.claim");
                yield new DebugBounds(screenX(widget, 8), screenY(widget, 45),
                        buttonWidth(label, BUTTON_MIN_WIDTH, imageWidth - 16), BUTTON_HEIGHT);
            }
            case MODE_LABEL -> new DebugBounds(screenX(widget, 8), screenY(widget, 69),
                    font.width(Component.translatable("qshop_sellbox.setting.mode")), font.lineHeight);
            case MODE_INTERVAL, MODE_CLOSED_GUI -> {
                Component first = Component.translatable("qshop_sellbox.mode.interval");
                Component second = Component.translatable("qshop_sellbox.mode.closed_gui");
                int[] widths = modeButtonWidths(first, second);
                int pageX = widget == SellBoxLayoutDebug.Widget.MODE_INTERVAL ? 8 : 8 + widths[0] + 4;
                yield new DebugBounds(screenX(widget, pageX), screenY(widget, 79),
                        widget == SellBoxLayoutDebug.Widget.MODE_INTERVAL ? widths[0] : widths[1], BUTTON_HEIGHT);
            }
            case INTERVAL_LABEL -> new DebugBounds(screenX(widget, 8), screenY(widget, 103),
                    font.width(Component.translatable("qshop_sellbox.setting.interval")), font.lineHeight);
            case INTERVAL_INPUT -> new DebugBounds(screenX(widget, 8), screenY(widget, 122), 96, 14);
            case INTERVAL_UNIT -> {
                Component unit = Component.translatable(intervalUnit.translationKey);
                yield new DebugBounds(screenX(widget, 104), screenY(widget, 120),
                        buttonWidth(unit, BUTTON_MIN_WIDTH, imageWidth - 112), BUTTON_HEIGHT);
            }
            case ACTION_BAR_NOTIFICATION, CHAT_NOTIFICATION, OWNER_ONLY_OPEN -> {
                yield new DebugBounds(screenX(widget, 8),
                        screenY(widget, checkboxNormalY(widget)), imageWidth - 16, 12);
            }
        };
    }

    private record DebugBounds(int x, int y, int width, int height) {}

    private void drawText(GuiGraphics graphics, Component text, int x, int y, int color) {
        graphics.drawString(font, text, x, y, color, true);
    }

    private void drawText(GuiGraphics graphics, String text, int x, int y, int color) {
        drawText(graphics, Component.literal(text), x, y, color);
    }

    private void drawCenteredText(GuiGraphics graphics, Component text, int x, int y, int color) {
        int halfWidth = font.width(text) / 2;
        graphics.drawString(font, text, x - halfWidth, y, color, true);
    }

    private void drawCenteredText(GuiGraphics graphics, String text, int x, int y, int color) {
        drawCenteredText(graphics, Component.literal(text), x, y, color);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        syncIntervalInputPosition();
        if (button != 0) {
            // Keep vanilla slot handling, including middle-click clone, on the item page.
            return tab == 0 ? super.mouseClicked(mouseX, mouseY, button) : true;
        }
        syncTabPositions();
        for (ViewTabButton tabButton : tabButtons) {
            if (tabButton.mouseClicked(mouseX, mouseY, button)) {
                setFocused(tabButton);
                return true;
            }
        }
        if (tab == 1) {
            Component unitLabel = Component.translatable(intervalUnit.translationKey);
            int unitButtonWidth = buttonWidth(unitLabel, BUTTON_MIN_WIDTH, imageWidth - 112);
            int unitButtonX = screenX(SellBoxLayoutDebug.Widget.INTERVAL_UNIT, 104);
            int unitButtonY = screenY(SellBoxLayoutDebug.Widget.INTERVAL_UNIT, 120);
            if (inside(mouseX, mouseY, unitButtonX, unitButtonY, unitButtonWidth, BUTTON_HEIGHT)) {
                cycleIntervalUnit();
                return true;
            }
            if (intervalInput != null && intervalInput.isFocused()
                    && !inside(mouseX, mouseY,
                    screenX(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 8),
                    screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 122), 96, 12)) {
                unfocusIntervalInput();
            }
            Component ownerLabel = Component.translatable("qshop_sellbox.owner.claim");
            int ownerButtonWidth = buttonWidth(ownerLabel, BUTTON_MIN_WIDTH, imageWidth - 16);
            int ownerButtonX = screenX(SellBoxLayoutDebug.Widget.OWNER_BUTTON, 8);
            int ownerButtonY = screenY(SellBoxLayoutDebug.Widget.OWNER_BUTTON, 45);
            if (inside(mouseX, mouseY, ownerButtonX, ownerButtonY,
                    ownerButtonWidth, BUTTON_HEIGHT)) {
                SellBoxNetwork.sendClaimOwner(menu.pos());
                return true;
            }
            Component intervalLabel = Component.translatable("qshop_sellbox.mode.interval");
            Component closedGuiLabel = Component.translatable("qshop_sellbox.mode.closed_gui");
            int[] modeWidths = modeButtonWidths(intervalLabel, closedGuiLabel);
            int firstModeX = screenX(SellBoxLayoutDebug.Widget.MODE_INTERVAL, 8);
            int firstModeY = screenY(SellBoxLayoutDebug.Widget.MODE_INTERVAL, 79);
            if (inside(mouseX, mouseY, firstModeX, firstModeY, modeWidths[0], 16)) {
                menu.setSettingsData(SellMode.INTERVAL, menu.saleIntervalTicks(),
                        menu.showActionBarNotification(), menu.showChatNotification(),
                        menu.onlyOwnerCanOpen());
                return true;
            }
            int secondModeX = screenX(SellBoxLayoutDebug.Widget.MODE_CLOSED_GUI,
                    8 + modeWidths[0] + 4);
            int secondModeY = screenY(SellBoxLayoutDebug.Widget.MODE_CLOSED_GUI, 79);
            if (inside(mouseX, mouseY, secondModeX, secondModeY, modeWidths[1], 16)) {
                menu.setSettingsData(SellMode.CLOSED_GUI, menu.saleIntervalTicks(),
                        menu.showActionBarNotification(), menu.showChatNotification(),
                        menu.onlyOwnerCanOpen());
                return true;
            }
            if (inside(mouseX, mouseY,
                    screenX(SellBoxLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, 8),
                    screenY(SellBoxLayoutDebug.Widget.ACTION_BAR_NOTIFICATION,
                            checkboxNormalY(SellBoxLayoutDebug.Widget.ACTION_BAR_NOTIFICATION)),
                    imageWidth - 16, 12)) {
                menu.setSettingsData(menu.sellMode(), menu.saleIntervalTicks(),
                        !menu.showActionBarNotification(), menu.showChatNotification(),
                        menu.onlyOwnerCanOpen());
                return true;
            }
            if (inside(mouseX, mouseY,
                    screenX(SellBoxLayoutDebug.Widget.CHAT_NOTIFICATION, 8),
                    screenY(SellBoxLayoutDebug.Widget.CHAT_NOTIFICATION,
                            checkboxNormalY(SellBoxLayoutDebug.Widget.CHAT_NOTIFICATION)),
                    imageWidth - 16, 12)) {
                menu.setSettingsData(menu.sellMode(), menu.saleIntervalTicks(),
                        menu.showActionBarNotification(), !menu.showChatNotification(),
                        menu.onlyOwnerCanOpen());
                return true;
            }
            if (inside(mouseX, mouseY,
                    screenX(SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN, 8),
                    screenY(SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN,
                            checkboxNormalY(SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN)),
                    imageWidth - 16, 12)) {
                menu.setSettingsData(menu.sellMode(), menu.saleIntervalTicks(),
                        menu.showActionBarNotification(), menu.showChatNotification(),
                        !menu.onlyOwnerCanOpen());
                return true;
            }
            if (intervalInput != null && intervalInput.mouseClicked(mouseX, mouseY, button)) {
                setFocused(intervalInput);
                return true;
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_F8) {
            if (!SellBoxLayoutDebug.isConfiguredEnabled()) return super.keyPressed(keyCode, scanCode, modifiers);
            SellBoxLayoutDebug.toggle();
            SellBoxLayoutDebug.ensureSelected(tab);
            return true;
        }
        if (SellBoxLayoutDebug.isEnabled()) {
            if (keyCode == GLFW.GLFW_KEY_TAB) {
                SellBoxLayoutDebug.selectNext(tab, hasShiftDown());
                return true;
            }
            int dx = 0;
            int dy = 0;
            if (keyCode == GLFW.GLFW_KEY_LEFT) dx = -1;
            if (keyCode == GLFW.GLFW_KEY_RIGHT) dx = 1;
            if (keyCode == GLFW.GLFW_KEY_UP) dy = -1;
            if (keyCode == GLFW.GLFW_KEY_DOWN) dy = 1;
            if (dx != 0 || dy != 0) {
                int step = hasAltDown() ? 1 : 5;
                SellBoxLayoutDebug.moveSelected(tab,
                        dx * step, dy * step);
                syncIntervalInputPosition();
                return true;
            }
        }
        if (tab == 1 && intervalInput != null && intervalInput.isFocused()) {
            if (keyCode == 257 || keyCode == 335) {
                unfocusIntervalInput();
                return true;
            }
            if (intervalInput.keyPressed(keyCode, scanCode, modifiers)) return true;
        }
        if (getFocused() instanceof ViewTabButton focused
                && (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT)) {
            int direction = keyCode == GLFW.GLFW_KEY_LEFT ? -1 : 1;
            int next = Mth.clamp(focused.view + direction, 0, tabButtons.length - 1);
            setTab(next);
            setFocused(tabButtons[next]);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        commitSettings();
        SellBoxEmiCompat.restore();
        super.removed();
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (tab == 1 && intervalInput != null && intervalInput.isFocused()
                && intervalInput.charTyped(codePoint, modifiers)) {
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (deltaY != 0 && !SellBoxLayoutDebug.isEnabled()) {
            syncTabPositions();
            for (ViewTabButton button : tabButtons) {
                if (button.isMouseOver(mouseX, mouseY)) {
                    int next = Mth.clamp(tab + (deltaY < 0 ? 1 : -1), 0, tabButtons.length - 1);
                    if (next != tab) {
                        setTab(next);
                        if (getFocused() instanceof ViewTabButton) setFocused(tabButtons[next]);
                        return true;
                    }
                    break;
                }
            }
        }
        return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
    }

    private String fitText(String value, int width) {
        if (width <= 0) return "";
        if (font.width(value) <= width) return value;
        int ellipsisWidth = font.width("…");
        return width < ellipsisWidth ? font.plainSubstrByWidth(value, width)
                : font.plainSubstrByWidth(value, width - ellipsisWidth) + "…";
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private static void flushAll(GuiGraphics graphics) {
        graphics.flush();
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
    }
}
