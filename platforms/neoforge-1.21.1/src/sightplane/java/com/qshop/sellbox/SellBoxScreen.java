package com.qshop.sellbox;

import com.mojang.blaze3d.systems.RenderSystem;
import com.qshop.sellbox.client.SellBoxEmiCompat;
import com.qshop.sellbox.client.SellBoxLayoutDebug;
import com.qshop.sellbox.client.SellBoxTextures;
import com.qshop.sellbox.client.SellBoxSurface;
import com.qshop.sellbox.client.SellBoxOwnerForm;
import com.qshop.sellbox.client.SellBoxWorkspace;
import com.qshop.sellbox.client.SellBoxWorkspaceMount;
import java.util.EnumMap;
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
    private final EnumMap<SellBoxLayoutDebug.Widget, OwnerActionButton> ownerButtons =
            new EnumMap<>(SellBoxLayoutDebug.Widget.class);
    private final SellInterval.Editor interval;
    private LayeredEditBox intervalInput;
    private boolean settingsCommitted;
    private SellBoxWorkspace workspace;
    private final SellBoxWorkspaceMount mount=new SellBoxWorkspaceMount();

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

        private ViewTabButton(int view, int x, int y, int width, int height) {
            super(x, y, width, height, tabLabel(view));
            this.view = view;
        }

        @Override
        public void onPress() {
            setTab(view);
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = tab == view;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            if (workspace != null && SellBoxSurface.draw(graphics, "tab", x, y, w, h,
                    (isHovered ? SellBoxSurface.HOVER : 0) | (selected ? SellBoxSurface.SELECTED : 0)
                            | (isFocused() ? SellBoxSurface.FOCUSED : 0) | (!active ? SellBoxSurface.DISABLED : 0))) {
                SellBoxSurface.text(graphics, getMessage(), x + 2, y, w - 4, h,
                        "body", true, SellBoxSurface.color(active ? "text" : "muted", TEXT_COLOR));
                return;
            }
            SellBoxTextures.viewTab(graphics, x, y, w, h, selected, isHoveredOrFocused(), active);
            String label = fitText(getMessage().getString(), w - 4);
            graphics.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2,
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

    /** The enhanced owner form uses the same rectangle for paint, keyboard, narration and clicks.
     * These are presentation widgets only. Requests still use the original menu/network handlers.
     * Legacy mode retains the native/manual controls and their hit-testing verbatim. */
    private final class OwnerActionButton extends AbstractButton {
        private final SellBoxLayoutDebug.Widget id;
        OwnerActionButton(SellBoxLayoutDebug.Widget id) {
            super(0, 0, BUTTON_MIN_WIDTH, BUTTON_HEIGHT, Component.empty());
            this.id = id;
            sync();
        }
        void sync() {
            visible = active = tab == 1 && workspace != null;
            if (!visible) return;
            DebugBounds b = debugBounds(id);
            setX(b.x()); setY(b.y()); setWidth(b.width()); setHeight(b.height());
            setMessage(ownerActionLabel(id));
        }
        @Override public void onPress() { if (visible && active) ownerAction(id); }
        @Override public void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            // Rendered by the page in the same explicit layer as its native EditBox.
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
            if (OWNER_CHECKBOXES.contains(id)) {
                boolean checked = switch (id) {
                    case ACTION_BAR_NOTIFICATION -> menu.showActionBarNotification();
                    case CHAT_NOTIFICATION -> menu.showChatNotification();
                    default -> menu.onlyOwnerCanOpen();
                };
                out.add(NarratedElementType.HINT, Component.translatable(checked ? "options.on" : "options.off"));
            } else if ((id == SellBoxLayoutDebug.Widget.MODE_INTERVAL && menu.sellMode() == SellMode.INTERVAL)
                    || (id == SellBoxLayoutDebug.Widget.MODE_CLOSED_GUI && menu.sellMode() == SellMode.CLOSED_GUI)) {
                out.add(NarratedElementType.HINT, Component.translatable("qshop_sellbox.tab.selected"));
            }
        }
    }
    private Component ownerActionLabel(SellBoxLayoutDebug.Widget id) {
        return switch (id) {
            case OWNER_BUTTON -> claimLabel();
            case MODE_INTERVAL -> Component.translatable("qshop_sellbox.mode.interval");
            case MODE_CLOSED_GUI -> Component.translatable("qshop_sellbox.mode.closed_gui");
            case INTERVAL_UNIT -> Component.translatable(interval.unit().translationKey);
            case ACTION_BAR_NOTIFICATION, CHAT_NOTIFICATION, OWNER_ONLY_OPEN -> checkboxLabel(id);
            default -> throw new IllegalArgumentException("Not an owner control: " + id);
        };
    }
    private void ownerAction(SellBoxLayoutDebug.Widget id) {
        switch (id) {
            case OWNER_BUTTON -> SellBoxNetwork.sendClaimOwner(menu.pos());
            case INTERVAL_UNIT -> cycleIntervalUnit();
            case MODE_INTERVAL, MODE_CLOSED_GUI, ACTION_BAR_NOTIFICATION, CHAT_NOTIFICATION, OWNER_ONLY_OPEN ->
                    menu.setSettingsData(
                            id == SellBoxLayoutDebug.Widget.MODE_INTERVAL ? SellMode.INTERVAL
                            : id == SellBoxLayoutDebug.Widget.MODE_CLOSED_GUI ? SellMode.CLOSED_GUI : menu.sellMode(),
                            menu.saleIntervalTicks(),
                            id == SellBoxLayoutDebug.Widget.ACTION_BAR_NOTIFICATION ? !menu.showActionBarNotification() : menu.showActionBarNotification(),
                            id == SellBoxLayoutDebug.Widget.CHAT_NOTIFICATION ? !menu.showChatNotification() : menu.showChatNotification(),
                            id == SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN ? !menu.onlyOwnerCanOpen() : menu.onlyOwnerCanOpen());
            default -> throw new IllegalArgumentException("Not an owner control: " + id);
        }
    }
    private int focusState(SellBoxLayoutDebug.Widget id) {
        OwnerActionButton b = ownerButtons.get(id);
        return b != null && b.isFocused() ? SellBoxSurface.FOCUSED : 0;
    }
    private void syncOwnerActions() {
        for (OwnerActionButton button : ownerButtons.values()) button.sync();
    }

    public SellBoxScreen(SellBoxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        interval = new SellInterval.Editor(menu.saleIntervalTicks());
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 74;
    }

    @Override
    protected void init() {
        boolean restoreIntervalFocus = tab == 1 && intervalInput != null && intervalInput.isFocused();
        mount.restore(menu);
        workspace=null;
        imageWidth=176;imageHeight=166;
        int unitWidth=0;
        for(SellInterval.Unit unit:SellInterval.Unit.values())
            unitWidth=Math.max(unitWidth,font.width(Component.translatable(unit.translationKey)));
        SellBoxWorkspace layout=SellBoxSurface.layout(width,height,false,font.width(claimLabel()),unitWidth,font.lineHeight);
        if(mount.mount(menu,layout)){
            workspace=layout;imageWidth=layout.root().w();imageHeight=layout.root().h();
        }
        super.init();
        updatePos();
        SellBoxLayoutDebug.beginScreen(176 - 2 * OWNER_ROW_INSET -
                buttonWidth(claimLabel(),BUTTON_MIN_WIDTH,176-2*OWNER_ROW_INSET));
        for (int view = 0; view < tabButtons.length; view++) {
            // Registered for keyboard focus and narration; render on the explicit GUI layer below.
            tabButtons[view] = addWidget(new ViewTabButton(view, tabX(view), tabY(view), tabWidth(), tabHeight()));
        }
        // Keep the widget slightly inside the 96x12 texture, matching Q-shop's input layout.
        intervalInput = new LayeredEditBox(font, screenX(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 10),
                screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, 123), 92, 14,
                Component.translatable("qshop_sellbox.setting.interval_input"));
        intervalInput.setMaxLength(16);
        intervalInput.setFilter(value -> interval.unit().accepts(value));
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
        ownerButtons.clear();
        for (SellBoxLayoutDebug.Widget id : List.of(SellBoxLayoutDebug.Widget.OWNER_BUTTON,
                    SellBoxLayoutDebug.Widget.MODE_INTERVAL, SellBoxLayoutDebug.Widget.MODE_CLOSED_GUI,
                    SellBoxLayoutDebug.Widget.INTERVAL_UNIT, SellBoxLayoutDebug.Widget.ACTION_BAR_NOTIFICATION,
                    SellBoxLayoutDebug.Widget.CHAT_NOTIFICATION, SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN)) {
            ownerButtons.put(id, addWidget(new OwnerActionButton(id)));
        }
        if (restoreIntervalFocus) setFocused(intervalInput);
    }

    private void updatePos(){
        if(workspace!=null){leftPos=workspace.root().x();topPos=workspace.root().y();}
        else{
            imageWidth=176;imageHeight=166;
            leftPos=(width-imageWidth)/2;
            int above=Math.max(0,height-imageHeight);
            topPos=Math.max((height-imageHeight)/2,Math.min(above,TAB_MAX_HEIGHT+TAB_PANEL_GAP));
        }
    }
    /** Revalidate before every pointer/key/render entry. A failed restore closes the real menu;
     * a successful restore permits native interaction only after the original geometry is restored. */
    private boolean ensureWorkspace(){
        if(workspace!=null&&(!SellBoxSurface.enabled()||!mount.matches(menu))){
            mount.restore(menu);workspace=null;hoveredSlot=null;
            updatePos();syncTabPositions();syncIntervalInputPosition();syncOwnerActions();
            if(mount.poisoned())onClose();
            return false; // Consume the input/frame which discovered the geometry transition.
        }
        if(mount.poisoned()){onClose();return false;}
        return true;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if(workspace!=null){
            if(tab==0)SellBoxSurface.workspaceInventory(graphics,menu,workspace,false);
            return;
        }
        SellBoxTextures.background(graphics, leftPos, topPos);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if(workspace==null||!SellBoxSurface.draw(graphics,"backdrop",0,0,width,height,0))
            graphics.fill(0, 0, this.width, this.height, 0x66000000);
        renderBg(graphics, partialTick, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (tab == 0) {
            if(workspace!=null)return; // All headings are drawn in the workspace's shared header/panes.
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
            drawText(graphics, Component.translatable("qshop_sellbox.tab.settings"), 8, 6, TEXT_COLOR);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if(!ensureWorkspace())return;
        SellBoxEmiCompat.setSettingsSuppressed(tab == 1);
        syncOwnerActions();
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
        if(workspace!=null)SellBoxSurface.header(graphics,workspace,title);
        if (tab == 1) {
            if(workspace!=null){
                SellBoxSurface.panel(graphics,workspace.ownerPane());
                if(!workspace.stacked())SellBoxSurface.panel(graphics,workspace.preferencesPane());
            }else SellBoxTextures.ownerBackground(graphics,leftPos,topPos);
            flushAll(graphics);
            renderOwnerPage(graphics, mouseX, mouseY);
        }
        for (ViewTabButton button : tabButtons) button.render(graphics, mouseX, mouseY, partialTick);
        graphics.flush();
        graphics.pose().popPose();

        if (tab == 1 && intervalInput != null) {
            graphics.pose().pushPose();
            // Use the bordered EditBox text origin with our existing 96x12 frame.
            // One pose covers vanilla glyphs, caret and selection without changing the hitbox.
            int textY = screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT, INTERVAL_FRAME_Y)
                    + (SellBoxTextures.INPUT_HEIGHT - EDIT_BOX_GLYPH_HEIGHT) / 2;
            if (workspace != null) {
                DebugBounds b = debugBounds(SellBoxLayoutDebug.Widget.INTERVAL_INPUT);
                textY = b.y() + (b.height() - EDIT_BOX_GLYPH_HEIGHT)/2;
            }
            graphics.pose().translate(0, textY - intervalInput.getY(), 400);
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

        if(workspace==null)renderDebugOverlay(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        // Render after the custom tab layer so item tooltips cannot be covered by it.
    }

    private static Component tabLabel(int view) {
        return Component.translatable(view == 0 ? "qshop_sellbox.tab.items" : "qshop_sellbox.tab.settings");
    }

    private void renderOwnerPage(GuiGraphics graphics, int mouseX, int mouseY) {
        if (workspace != null) {
            renderStyledOwnerPage(graphics, mouseX, mouseY);
            return;
        }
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

    /** Same retained actions and draft state as the old form, now laid out with semantic surfaces.
     * No row tint: labels and details share the parent's glass. Player head/field caret stay native. */
    private void renderStyledOwnerPage(GuiGraphics g, int mx, int my) {
        int text = SellBoxSurface.color("text", TEXT_COLOR), muted = SellBoxSurface.color("muted", TEXT_COLOR);
        DebugBounds title = debugBounds(SellBoxLayoutDebug.Widget.OWNER_TITLE);
        SellBoxSurface.text(g, Component.translatable("qshop_sellbox.owner"), title.x(),title.y(),
                title.width(),title.height(), "heading", false,text);
        SellBoxSurface.label(g,Component.translatable("qshop_sellbox.workspace.notifications"),workspace.notificationsHeading(),"heading");
        SellBoxSurface.label(g,Component.translatable("qshop_sellbox.workspace.privacy"),workspace.privacyHeading(),"heading");
        DebugBounds avatar = debugBounds(SellBoxLayoutDebug.Widget.OWNER_AVATAR);
        drawAvatar(g,avatar.x(),avatar.y(),menu.owner());
        DebugBounds info = debugBounds(SellBoxLayoutDebug.Widget.OWNER_INFO);
        SellBoxSurface.text(g, ownerName(), info.x(), info.y(), info.width(), font.lineHeight,
                "body", false, text);
        boolean online = ownerOnline();
        SellBoxSurface.text(g, ownerStatus(online), info.x(), info.y() + font.lineHeight + 1, info.width(), font.lineHeight,
                "muted", false, muted);
        for (SellBoxLayoutDebug.Widget id : List.of(SellBoxLayoutDebug.Widget.MODE_LABEL, SellBoxLayoutDebug.Widget.INTERVAL_LABEL)) {
            DebugBounds b = debugBounds(id);
            SellBoxSurface.text(g, Component.translatable(id == SellBoxLayoutDebug.Widget.MODE_LABEL
                    ? "qshop_sellbox.setting.mode" : "qshop_sellbox.setting.interval"), b.x(), b.y(),
                    b.width(),b.height(), "body", false, text);
        }
        DebugBounds field = debugBounds(SellBoxLayoutDebug.Widget.INTERVAL_INPUT);
        SellBoxSurface.draw(g, "input", field.x(), field.y(), field.width(),field.height(),
                intervalInput != null && intervalInput.isFocused() ? SellBoxSurface.FOCUSED : 0);
        for (OwnerActionButton button : ownerButtons.values()) {
            if (!button.visible) continue;
            SellBoxLayoutDebug.Widget id = button.id;
            int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
            int state = (inside(mx,my,x,y,w,h) ? SellBoxSurface.HOVER : 0) | focusState(id);
            boolean selected = switch (id) {
                case MODE_INTERVAL -> menu.sellMode() == SellMode.INTERVAL;
                case MODE_CLOSED_GUI -> menu.sellMode() == SellMode.CLOSED_GUI;
                case ACTION_BAR_NOTIFICATION -> menu.showActionBarNotification();
                case CHAT_NOTIFICATION -> menu.showChatNotification();
                case OWNER_ONLY_OPEN -> menu.onlyOwnerCanOpen();
                default -> false;
            };
            if (selected) state |= SellBoxSurface.SELECTED;
            if (OWNER_CHECKBOXES.contains(id)) {
                SellBoxSurface.draw(g, "checkbox", x, y, h, h, state);
                int gap = ownerForm().peer();
                SellBoxSurface.text(g, button.getMessage(), x+h+gap,y,Math.max(1,w-h-gap),h,"body",false,text);
            } else {
                SellBoxSurface.draw(g, "button", x, y, w, h, state);
                SellBoxSurface.text(g, button.getMessage(), x + 2, y, Math.max(1,w-4), h, "body", true, text);
            }
        }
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
        DebugBounds info = debugBounds(SellBoxLayoutDebug.Widget.OWNER_INFO);
        DebugBounds avatar = debugBounds(SellBoxLayoutDebug.Widget.OWNER_AVATAR);
        if (menu.owner() != null && (inside(mouseX, mouseY, info.x(), info.y(), info.width(), info.height())
                || inside(mouseX, mouseY, avatar.x(), avatar.y(), avatar.width(), avatar.height()))) {
            graphics.renderTooltip(font, List.of(ownerName(), ownerStatus(ownerOnline()),
                    Component.translatable("qshop_sellbox.owner.uuid", menu.owner().toString())),
                    Optional.empty(), mouseX, mouseY);
            graphics.flush();
            return;
        }
        for (SellBoxLayoutDebug.Widget widget : OWNER_CHECKBOXES) {
            DebugBounds b = debugBounds(widget);
            if (!inside(mouseX, mouseY, b.x(),b.y(),b.width(),b.height())) continue;
            Component label = checkboxLabel(widget);
            if (widget == SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN) {
                label = Component.translatable("qshop_sellbox.setting.owner_only_open");
            } else if (font.width(label) <= (workspace != null ? b.width()-b.height()-ownerForm().peer() : ownerRightEdge()-b.x()-16)) {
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

    private void drawButton(GuiGraphics graphics, int x, int y, Component label,
                            int width, boolean hovered) {
        SellBoxTextures.button(graphics, x, y, width, BUTTON_HEIGHT, hovered, true);
        drawButtonLabel(graphics, label, x, y, width, BUTTON_HEIGHT, BUTTON_TEXT_COLOR);
    }

    private void drawSegment(GuiGraphics graphics, int x, int y, Component label,
                             int width, boolean selected, boolean hovered) {
        // Dimmed means unselected, not unavailable. Both modes still respond to clicks.
        SellBoxTextures.choiceButton(graphics, x, y, width, BUTTON_HEIGHT, selected, hovered, true);
        drawButtonLabel(graphics, label, x, y, width, BUTTON_HEIGHT,
                selected || hovered ? BUTTON_TEXT_COLOR : DIMMED_BUTTON_TEXT_COLOR);
    }

    private void drawButtonLabel(GuiGraphics graphics, Component label,
                                 int x, int y, int width, int height, int color) {
        String text = fitText(label.getString(), width - 6);
        graphics.drawString(font, text, x + (width - font.width(text)) / 2,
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

    private void drawSmallButton(GuiGraphics graphics, int x, int y, String label, boolean hovered) {
        SellBoxTextures.smallButton(graphics, x, y, hovered);
        drawCenteredText(graphics, label, x + 10, y + 5, TEXT_COLOR);
    }

    private void drawAvatar(GuiGraphics graphics, int x, int y, UUID owner) {
        ResourceLocation skin = ResourceLocation.fromNamespaceAndPath(
                "minecraft", "textures/entity/player/wide/steve.png");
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
        int normalized = SellInterval.clamp(intervalTicks);
        menu.setSettingsData(mode, normalized, menu.showActionBarNotification(),
                menu.showChatNotification(), menu.onlyOwnerCanOpen());
        SellBoxNetwork.sendSettings(menu.pos(), mode, normalized,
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
        if(workspace!=null&&nextTab==1&&!menu.getCarried().isEmpty())return;
        tab = nextTab;
        if (nextTab == 1 && workspace != null) hoveredSlot = null;
        syncOwnerActions();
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
        if(workspace!=null)return (page==0?workspace.itemsTab():workspace.ownerTab()).x();
        return screenX(widget, TAB_GAP + page * (tabWidth() + TAB_GAP));
    }

    private int tabY(int page) {
        SellBoxLayoutDebug.Widget widget = page == 0
                ? SellBoxLayoutDebug.Widget.TAB_ITEMS : SellBoxLayoutDebug.Widget.TAB_OWNER;
        if(workspace!=null)return (page==0?workspace.itemsTab():workspace.ownerTab()).y();
        return screenY(widget, Math.max(-topPos, -tabHeight() - TAB_PANEL_GAP));
    }

    private int tabWidth() {
        if(workspace!=null)return workspace.itemsTab().w();
        return (imageWidth - 3 * TAB_GAP) / 2;
    }

    private int tabHeight() {
        if(workspace!=null)return workspace.itemsTab().h();
        return Mth.clamp(height - imageHeight - TAB_PANEL_GAP, TAB_MIN_HEIGHT, TAB_MAX_HEIGHT);
    }

    private void syncTabPositions() {
        for (int view = 0; view < tabButtons.length; view++) {
            ViewTabButton button = tabButtons[view];
            if (button != null) {
                button.setX(tabX(view));
                button.setY(tabY(view));
                button.setWidth(tabWidth());button.setHeight(tabHeight());
                button.active=workspace==null||view==0||menu.getCarried().isEmpty();
            }
        }
    }

    private void syncIntervalInputPosition() {
        if (intervalInput == null) return;
        if (tab == 1 && workspace != null) {
            DebugBounds b = debugBounds(SellBoxLayoutDebug.Widget.INTERVAL_INPUT);
            int pad = Math.max(2,Math.min(4,ownerForm().peer()));
            intervalInput.setX(b.x()+pad); intervalInput.setY(b.y());
            intervalInput.setWidth(Math.max(1,b.width()-2*pad)); intervalInput.setHeight(b.height());
            intervalInput.setTextColor(SellBoxSurface.color("text",TEXT_COLOR));
            return;
        }
        intervalInput.setWidth(92); intervalInput.setHeight(14); intervalInput.setTextColor(TEXT_COLOR);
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

    private SellBoxOwnerForm ownerForm() { return workspace.form(); }
    private DebugBounds debugBounds(SellBoxLayoutDebug.Widget widget) {
        if (tab == 1 && workspace != null) {
            SellBoxOwnerForm f = ownerForm();
            SellBoxOwnerForm.Rect r = switch (widget) {
                case OWNER_TITLE -> f.title(); case OWNER_AVATAR -> f.avatar();
                case OWNER_INFO -> f.identity(); case OWNER_BUTTON -> f.claim();
                case MODE_LABEL -> f.modeLabel(); case MODE_INTERVAL -> f.firstMode();
                case MODE_CLOSED_GUI -> f.secondMode(); case INTERVAL_LABEL -> f.intervalLabel();
                case INTERVAL_INPUT -> f.field(); case INTERVAL_UNIT -> f.unit();
                case ACTION_BAR_NOTIFICATION -> f.actionBar(); case CHAT_NOTIFICATION -> f.chat();
                case OWNER_ONLY_OPEN -> f.privacy(); default -> null;
            };
            if (r != null) return new DebugBounds(r.x(),r.y(),r.w(),r.h());
        }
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
        if(!ensureWorkspace())return true;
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
            if (!ownerButtons.isEmpty() && workspace != null) {
                syncOwnerActions();
                for (OwnerActionButton action : ownerButtons.values()) {
                    if (action.mouseClicked(mouseX, mouseY, button)) {
                        setFocused(action);
                        return true;
                    }
                }
                DebugBounds b = debugBounds(SellBoxLayoutDebug.Widget.INTERVAL_INPUT);
                if (intervalInput != null && inside(mouseX,mouseY,b.x(),b.y(),b.width(),b.height())) {
                    // Click the actual EditBox (including its left/right border slop) to place the caret.
                    intervalInput.mouseClicked(Math.max(intervalInput.getX(), Math.min(mouseX,
                            intervalInput.getX()+intervalInput.getWidth()-1)),mouseY,button);
                    setFocused(intervalInput);
                } else {
                    unfocusIntervalInput();
                }
                return true; // No fall-through to invisible legacy controls/slots.
            }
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
        if(!ensureWorkspace())return true;
        if (workspace==null&&keyCode == GLFW.GLFW_KEY_F8) {
            if (!SellBoxLayoutDebug.isConfiguredEnabled()) return super.keyPressed(keyCode, scanCode, modifiers);
            SellBoxLayoutDebug.toggle();
            SellBoxLayoutDebug.ensureSelected(tab);
            return true;
        }
        if (workspace==null&&SellBoxLayoutDebug.isEnabled()) {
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
            setFocused(tabButtons[tab]);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if(!ensureWorkspace())return true;
        if (tab == 1 && workspace != null) {
            if (intervalInput != null && intervalInput.isFocused()) intervalInput.mouseDragged(x,y,button,dx,dy);
            return true; // Never route a form drag into the hidden inventory grid.
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if(!ensureWorkspace())return true;
        if (tab == 1 && workspace != null) return true;
        return super.mouseReleased(x,y,button);
    }

    @Override
    public void removed() {
        commitSettings();
        SellBoxEmiCompat.restore();
        mount.restore(menu);
        SellBoxSurface.closeScreen();
        super.removed();
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if(!ensureWorkspace())return true;
        if (tab == 1 && intervalInput != null && intervalInput.isFocused()
                && intervalInput.charTyped(codePoint, modifiers)) {
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if(!ensureWorkspace())return true;
        if (deltaY != 0 && (workspace!=null||!SellBoxLayoutDebug.isEnabled())) {
            syncTabPositions();
            for (ViewTabButton button : tabButtons) {
                if (button.isMouseOver(mouseX, mouseY)) {
                    int next = Mth.clamp(tab + (deltaY < 0 ? 1 : -1), 0, tabButtons.length - 1);
                    if (next != tab) {
                        setTab(next);
                        if (getFocused() instanceof ViewTabButton) setFocused(tabButtons[tab]);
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
