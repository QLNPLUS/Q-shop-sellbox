package com.qshop.sellbox;

import com.qshop.sellbox.client.SellBoxEmiCompat;
import com.qshop.sellbox.client.SellBoxClientNetwork;
import net.minecraft.client.resources.DefaultPlayerSkin;
import com.qshop.sellbox.client.SellBoxLayoutDebug;
import com.qshop.sellbox.client.SellBoxTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class SellBoxScreen extends AbstractContainerScreen<SellBoxMenu> {
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int BUTTON_TEXT_COLOR = 0xFF252525;
    private static final int DIMMED_BUTTON_TEXT_COLOR = 0xFF9A9A9A;
    private static final int INTERVAL_FRAME_Y = 122;
    private static final int EDIT_BOX_GLYPH_HEIGHT = 8;
    private static final int DARK_TEXT_COLOR = 0xFF555555;
    private static final int ONLINE_COLOR = 0xFF2E8B57;
    private static final int OFFLINE_COLOR = 0xFFC0392B;
    private static final int BUTTON_MIN_WIDTH = 20;
    private static final int BUTTON_HEIGHT = 16;
    private static final int OWNER_ROW_INSET = 8;
    private static final int TAB_MAX_HEIGHT = 22;
    private static final int TAB_MIN_HEIGHT = 14;
    private static final int TAB_GAP = 4;
    private static final int TAB_PANEL_GAP = 2;
    private static final List<SellBoxLayoutDebug.Widget> OWNER_CHECKBOXES = List.of(
            SellBoxLayoutDebug.Widget.ACTION_BAR_NOTIFICATION, SellBoxLayoutDebug.Widget.CHAT_NOTIFICATION,
            SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN);

    private int tab;
    private final ViewTabButton[] tabButtons = new ViewTabButton[2];
    private final SellInterval.Editor interval;
    private LayeredEditBox intervalInput;
    private boolean settingsCommitted;

    private final class LayeredEditBox extends EditBox {
        private boolean manualRender;

        private LayeredEditBox(Font font, int x, int y, int width, int height, Component message) {
            super(font, x, y, width, height, message);
        }

        private void renderManually(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            manualRender = true;
            extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
            manualRender = false;
        }

        @Override public void setValue(String value) {
            if (interval == null || interval.unit().accepts(value)) super.setValue(value);
        }

        @Override public void insertText(String text) {
            if (interval == null) { super.insertText(text); return; }
            String value = getValue();
            int left = Math.min(getCursorPosition(), highlightPos);
            int right = Math.max(getCursorPosition(), highlightPos);
            int room = maxLength - value.length() + right - left;
            if (room <= 0) return;
            String input = net.minecraft.util.StringUtil.filterText(text);
            if (input.length() > room) input = input.substring(0, room);
            if (interval.unit().accepts(value.substring(0, left) + input + value.substring(right))) {
                super.insertText(text);
            }
        }

        @Override public void deleteCharsToPos(int position) {
            if (getCursorPosition() == highlightPos && interval != null) {
                String value = getValue();
                int left = Math.max(0, Math.min(getCursorPosition(), position));
                int right = Math.min(value.length(), Math.max(getCursorPosition(), position));
                if (!interval.unit().accepts(value.substring(0, left) + value.substring(right))) return;
            }
            super.deleteCharsToPos(position);
        }

        @Override
        public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            if (manualRender) {
                super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }
    }

    private final class ViewTabButton extends AbstractButton {
        private final int view;

        private ViewTabButton(int view, int x, int y, int width, int height) {
            super(x, y, width, height, tabLabel(view));
            this.view = view;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            setTab(view);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = tab == view;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            SellBoxTextures.viewTab(graphics, x, y, w, h, selected, isHoveredOrFocused(), active);
            String label = fitText(getMessage().getString(), w - 4);
            graphics.centeredText(font, label, x + w / 2, y + (h - 8) / 2,
                    active ? TEXT_COLOR : 0xFF9A9A9A);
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
        super(menu, inventory, title, 176, 166);
        interval = new SellInterval.Editor(menu.saleIntervalTicks());
        inventoryLabelY = 74;
    }

    @Override
    protected void init() {
        boolean restoreIntervalFocus = tab == 1 && intervalInput != null && intervalInput.isFocused();
        super.init();
        leftPos = (width - imageWidth) / 2;
        int spaceAbove = Math.max(0, height - imageHeight);
        topPos = Math.max((height - imageHeight) / 2, Math.min(spaceAbove, TAB_MAX_HEIGHT + TAB_PANEL_GAP));
        SellBoxLayoutDebug.beginScreen(imageWidth - 2 * OWNER_ROW_INSET - claimButtonWidth());
        for (int view = 0; view < tabButtons.length; view++) {
            // Registered for keyboard focus and narration; render on the explicit GUI layer below.
            tabButtons[view] = addWidget(new ViewTabButton(view, tabX(view), tabY(view), tabWidth(), tabHeight()));
        }
        // Keep the widget slightly inside the 96x12 texture, matching Q-shop's input layout.
        intervalInput = new LayeredEditBox(font, screenX(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 10),
                screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 123), 92, 14,
                Component.translatable("qshop_sellbox.setting.interval_input"));
        intervalInput.setMaxLength(16);
        intervalInput.setBordered(false);
        intervalInput.setTextColor(TEXT_COLOR);
        intervalInput.setTextColorUneditable(TEXT_COLOR);
        intervalInput.setCanLoseFocus(true);
        intervalInput.setValue(interval.text());
        intervalInput.setResponder(interval::edit);
        // The input overlaps the player inventory's second row on the item tab.
        // Keep it out of the widget hit-test tree until the settings tab is active.
        intervalInput.setVisible(tab == 1);
        addRenderableWidget(intervalInput);
        if (restoreIntervalFocus) setFocused(intervalInput);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x66000000);
        if (tab == 0) SellBoxTextures.background(graphics, leftPos, topPos);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (tab == 0) {
            // Match the vanilla container labels: dark text without a drop shadow.
            graphics.text(font, title,
                    layoutX(SellBoxLayoutDebug.Widget.ITEM_TITLE, 8),
                    layoutY(SellBoxLayoutDebug.Widget.ITEM_TITLE, 6),
                    DARK_TEXT_COLOR, false);
            graphics.text(font, Component.translatable("container.inventory"),
                    layoutX(SellBoxLayoutDebug.Widget.ITEM_INVENTORY, 8),
                    layoutY(SellBoxLayoutDebug.Widget.ITEM_INVENTORY, inventoryLabelY - 1),
                    DARK_TEXT_COLOR, false);
        } else {
            drawText(graphics, Component.translatable("qshop_sellbox.tab.settings"), 8, 6, TEXT_COLOR);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        SellBoxEmiCompat.setSettingsSuppressed(tab == 1);
        syncIntervalInputPosition();
        syncTabPositions();
        if (tab == 0) super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        graphics.nextStratum();
        if (tab == 1) {
            SellBoxTextures.ownerBackground(graphics, leftPos, topPos);
            renderOwnerPage(graphics, mouseX, mouseY);
        }
        for (ViewTabButton button : tabButtons) button.extractRenderState(graphics, mouseX, mouseY, partialTick);

        if (tab == 1 && intervalInput != null) {
            graphics.nextStratum();
            graphics.pose().pushMatrix();
            int textY = screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, INTERVAL_FRAME_Y)
                    + (SellBoxTextures.INPUT_HEIGHT - EDIT_BOX_GLYPH_HEIGHT) / 2;
            graphics.pose().translate(0, textY - intervalInput.getY());
            intervalInput.renderManually(graphics, mouseX, mouseY, partialTick);
            graphics.pose().popMatrix();
        }

        if (tab == 1) renderOwnerTooltips(graphics, mouseX, mouseY);
        if (tab == 0) {
            graphics.nextStratum();
            super.extractTooltip(graphics, mouseX, mouseY);
        }
        renderDebugOverlay(graphics, mouseX, mouseY);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Extracted after the manually drawn tab layer, preserving native item tooltips.
    }

    private static Component tabLabel(int view) {
        return Component.translatable(view == 0 ? "qshop_sellbox.tab.items" : "qshop_sellbox.tab.settings");
    }

    private void renderOwnerPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        drawText(graphics, Component.translatable("qshop_sellbox.tab.settings"),
                screenX(SellBoxLayoutDebug.Widget.OWNER_TITLE, 8),
                screenY(SellBoxLayoutDebug.Widget.OWNER_TITLE, 6), TEXT_COLOR);

        drawAvatar(graphics,
                screenX(SellBoxLayoutDebug.Widget.OWNER_AVATAR, OWNER_ROW_INSET),
                screenY(SellBoxLayoutDebug.Widget.OWNER_AVATAR, 20), menu.owner());
        // Fit owner details inside the avatar row without drawing beneath the Claim hitbox.
        DebugBounds info = ownerInfoBounds();
        drawText(graphics, fitText(ownerName().getString(), info.width()), info.x(), info.y(), TEXT_COLOR);
        boolean online = ownerOnline();
        Component status = ownerStatus(online);
        drawText(graphics, fitText(status.getString(), info.width()), info.x(), info.y() + font.lineHeight + 1,
                online ? ONLINE_COLOR : OFFLINE_COLOR);

        DebugBounds claim = claimButtonBounds();
        drawButton(graphics, claim.x(), claim.y(), claimLabel(), claim.width(),
                inside(mouseX, mouseY, claim.x(), claim.y(), claim.width(), claim.height()));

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
        int inputY = screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, INTERVAL_FRAME_Y);
        SellBoxTextures.input(graphics, inputX, inputY,
                intervalInput != null && intervalInput.isFocused());
        Component unitLabel = Component.translatable(interval.unit().translationKey);
        int unitButtonWidth = buttonWidth(unitLabel, BUTTON_MIN_WIDTH, imageWidth - 112);
        int unitButtonX = screenX(SellBoxLayoutDebug.Widget.INTERVAL_UNIT, 104);
        int unitButtonY = screenY(SellBoxLayoutDebug.Widget.INTERVAL_UNIT, 120);
        drawButton(graphics, unitButtonX, unitButtonY, unitLabel, unitButtonWidth,
                inside(mouseX, mouseY, unitButtonX, unitButtonY, unitButtonWidth, BUTTON_HEIGHT));

        drawCheckboxRow(graphics, mouseX, mouseY, SellBoxLayoutDebug.Widget.ACTION_BAR_NOTIFICATION,
                menu.showActionBarNotification());
        drawCheckboxRow(graphics, mouseX, mouseY, SellBoxLayoutDebug.Widget.CHAT_NOTIFICATION,
                menu.showChatNotification());
        drawCheckboxRow(graphics, mouseX, mouseY, SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN,
                menu.onlyOwnerCanOpen());
    }

    private void drawCheckboxRow(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                 SellBoxLayoutDebug.Widget widget, boolean checked) {
        int x = screenX(widget, 8);
        int y = screenY(widget, checkboxNormalY(widget));
        boolean hovered = inside(mouseX, mouseY, x, y, imageWidth - 16, 12);
        SellBoxTextures.checkbox(graphics, x, y, checked, hovered);
        String label = checkboxLabel(widget).getString();
        drawText(graphics, fitText(label, ownerRightEdge() - x - 16), x + 16, y + 2, TEXT_COLOR);
    }

    private void renderOwnerTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        DebugBounds info = ownerInfoBounds();
        if (menu.owner() != null && (inside(mouseX, mouseY, info.x(), info.y(), info.width(), info.height())
                || inside(mouseX, mouseY, screenX(SellBoxLayoutDebug.Widget.OWNER_AVATAR, OWNER_ROW_INSET),
                        screenY(SellBoxLayoutDebug.Widget.OWNER_AVATAR, 20), 20, 20))) {
            graphics.setTooltipForNextFrame(font, List.of(ownerName(), ownerStatus(ownerOnline()),
                    Component.translatable("qshop_sellbox.owner.uuid", menu.owner().toString())),
                    Optional.empty(), mouseX, mouseY);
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
            graphics.setTooltipForNextFrame(font, label, mouseX, mouseY);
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
        return leftPos + imageWidth - OWNER_ROW_INSET;
    }

    private static Component claimLabel() {
        return Component.translatable("qshop_sellbox.owner.claim");
    }

    private int claimButtonWidth() {
        return buttonWidth(claimLabel(), BUTTON_MIN_WIDTH, imageWidth - 2 * OWNER_ROW_INSET);
    }

    private DebugBounds claimButtonBounds() {
        return new DebugBounds(screenX(SellBoxLayoutDebug.Widget.OWNER_BUTTON, OWNER_ROW_INSET),
                screenY(SellBoxLayoutDebug.Widget.OWNER_BUTTON, 45), claimButtonWidth(), BUTTON_HEIGHT);
    }

    private DebugBounds ownerInfoBounds() {
        int x = screenX(SellBoxLayoutDebug.Widget.OWNER_INFO, 34);
        int y = screenY(SellBoxLayoutDebug.Widget.OWNER_INFO, 24);
        int height = font.lineHeight * 2 + 1;
        int right = ownerRightEdge();
        DebugBounds claim = claimButtonBounds();
        if (claim.y() < y + height && claim.y() + claim.height() > y && claim.x() + claim.width() > x) {
            right = Math.min(right, claim.x() - 6);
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

    private void drawButton(GuiGraphicsExtractor graphics, int x, int y, Component label,
                            int width, boolean hovered) {
        SellBoxTextures.button(graphics, x, y, width, BUTTON_HEIGHT, hovered, true);
        drawButtonLabel(graphics, label, x, y, width, BUTTON_HEIGHT, BUTTON_TEXT_COLOR);
    }

    private void drawSegment(GuiGraphicsExtractor graphics, int x, int y, Component label,
                             int width, boolean selected, boolean hovered) {
        // Dimmed means unselected, not unavailable. Both modes still respond to clicks.
        SellBoxTextures.choiceButton(graphics, x, y, width, BUTTON_HEIGHT, selected, hovered, true);
        drawButtonLabel(graphics, label, x, y, width, BUTTON_HEIGHT,
                selected || hovered ? BUTTON_TEXT_COLOR : DIMMED_BUTTON_TEXT_COLOR);
    }

    private void drawButtonLabel(GuiGraphicsExtractor graphics, Component label,
                                 int x, int y, int width, int height, int color) {
        String text = fitText(label.getString(), width - 6);
        graphics.text(font, text, x + (width - font.width(text)) / 2,
                y + (height - font.lineHeight) / 2 + 1, color, false);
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

    private void drawSmallButton(GuiGraphicsExtractor graphics, int x, int y, String label, boolean hovered) {
        SellBoxTextures.smallButton(graphics, x, y, hovered);
        drawCenteredText(graphics, label, x + 10, y + 5, TEXT_COLOR);
    }

    private void drawAvatar(GuiGraphicsExtractor graphics, int x, int y, UUID owner) {
        // 26.x 移除了 textures/entity/steve.png，默认皮肤在 entity/player/<model>/ 下。
        Identifier skin = owner == null ? DefaultPlayerSkin.getDefaultTexture() : DefaultPlayerSkin.get(owner).body().texturePath();
        if (owner != null && Minecraft.getInstance().getConnection() != null) {
            PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(owner);
            if (info != null) skin = info.getSkin().body().texturePath();
        }
        // Face, then the hat layer on top.
        // 26.x 参数顺序：(x, y, u, v, width, height, srcWidth, srcHeight, texWidth, texHeight)
        graphics.blit(RenderPipelines.GUI_TEXTURED, skin, x, y, 8, 8, 20, 20, 8, 8, 64, 64);
        graphics.blit(RenderPipelines.GUI_TEXTURED, skin, x, y, 40, 8, 20, 20, 8, 8, 64, 64);
    }

    private void sendSettings(SellMode mode, int intervalTicks) {
        int normalized = SellInterval.clamp(intervalTicks);
        menu.setSettingsData(mode, normalized, menu.showActionBarNotification(),
                menu.showChatNotification(), menu.onlyOwnerCanOpen());
        SellBoxClientNetwork.sendSettings(menu.containerId, menu.pos(), mode, normalized,
                menu.showActionBarNotification(), menu.showChatNotification(),
                menu.onlyOwnerCanOpen());
    }

    private void commitSettings() {
        if (settingsCommitted) return;
        settingsCommitted = true;
        sendSettings(menu.sellMode(), interval.ticks());
    }

    public void refreshIntervalInput() {
        interval.refresh(menu.saleIntervalTicks());
        syncIntervalText();
    }

    private void syncIntervalText() {
        if (intervalInput != null && !intervalInput.getValue().equals(interval.text())) {
            intervalInput.setValue(interval.text());
        }
    }

    private void cycleIntervalUnit() {
        interval.cycle();
        unfocusIntervalInput();
        syncIntervalText();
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

    private void renderDebugOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!SellBoxLayoutDebug.isEnabled()) return;
        DebugBounds bounds = debugBounds(SellBoxLayoutDebug.selected());
        graphics.nextStratum();
        SellBoxLayoutDebug.renderOverlay(graphics, font, bounds.x(), bounds.y(),
                bounds.width(), bounds.height());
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
                    font.width(Component.translatable("qshop_sellbox.tab.settings")), font.lineHeight);
            case OWNER_AVATAR -> new DebugBounds(screenX(widget, OWNER_ROW_INSET), screenY(widget, 20), 20, 20);
            case OWNER_INFO -> ownerInfoBounds();
            case OWNER_BUTTON -> claimButtonBounds();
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
                Component unit = Component.translatable(interval.unit().translationKey);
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

    private void drawText(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        graphics.text(font, text, x, y, color, true);
    }

    private void drawText(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        drawText(graphics, Component.literal(text), x, y, color);
    }

    private void drawCenteredText(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        int halfWidth = font.width(text) / 2;
        graphics.text(font, text, x - halfWidth, y, color, true);
    }

    private void drawCenteredText(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        drawCenteredText(graphics, Component.literal(text), x, y, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        syncIntervalInputPosition();
        if (button != 0) {
            // Keep vanilla slot handling, including middle-click clone, on the item page.
            return tab == 0 ? super.mouseClicked(event, doubleClick) : true;
        }
        syncTabPositions();
        for (ViewTabButton tabButton : tabButtons) {
            if (tabButton.mouseClicked(event, doubleClick)) {
                setFocused(tabButton);
                return true;
            }
        }
        if (tab == 1) {
            Component unitLabel = Component.translatable(interval.unit().translationKey);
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
            DebugBounds claim = claimButtonBounds();
            if (inside(mouseX, mouseY, claim.x(), claim.y(), claim.width(), claim.height())) {
                SellBoxClientNetwork.sendClaimOwner(menu.containerId, menu.pos());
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
            if (intervalInput != null && intervalInput.mouseClicked(event, doubleClick)) {
                setFocused(intervalInput);
                return true;
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode == GLFW.GLFW_KEY_F8) {
            if (!SellBoxLayoutDebug.isConfiguredEnabled()) return super.keyPressed(event);
            SellBoxLayoutDebug.toggle();
            SellBoxLayoutDebug.ensureSelected(tab);
            return true;
        }
        if (SellBoxLayoutDebug.isEnabled()) {
            if (keyCode == GLFW.GLFW_KEY_TAB) {
                SellBoxLayoutDebug.selectNext(tab, event.hasShiftDown());
                return true;
            }
            int dx = 0;
            int dy = 0;
            if (keyCode == GLFW.GLFW_KEY_LEFT) dx = -1;
            if (keyCode == GLFW.GLFW_KEY_RIGHT) dx = 1;
            if (keyCode == GLFW.GLFW_KEY_UP) dy = -1;
            if (keyCode == GLFW.GLFW_KEY_DOWN) dy = 1;
            if (dx != 0 || dy != 0) {
                int step = event.hasAltDown() ? 1 : 5;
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
            if (intervalInput.keyPressed(event)) return true;
        }
        if (getFocused() instanceof ViewTabButton focused
                && (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT)) {
            int direction = keyCode == GLFW.GLFW_KEY_LEFT ? -1 : 1;
            int next = Mth.clamp(focused.view + direction, 0, tabButtons.length - 1);
            setTab(next);
            setFocused(tabButtons[next]);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        // The settings packet must precede Vanilla's close; stale menu IDs are never authorized.
        commitSettings();
        super.onClose();
    }

    @Override
    public void removed() {
        SellBoxEmiCompat.restore();
        super.removed();
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (tab == 1 && intervalInput != null && intervalInput.isFocused()
                && intervalInput.charTyped(event)) {
            return true;
        }
        return super.charTyped(event);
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

}
