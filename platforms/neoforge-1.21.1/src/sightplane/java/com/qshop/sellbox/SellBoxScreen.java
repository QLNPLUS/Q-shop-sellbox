package com.qshop.sellbox;

import com.mojang.blaze3d.systems.RenderSystem;
import com.qshop.sellbox.client.SellBoxEmiCompat;
import com.qshop.sellbox.client.SellBoxLayoutDebug;
import com.qshop.sellbox.client.SellBoxTextures;
import com.qshop.sellbox.client.SellBoxSurface;
import com.qshop.sellbox.client.SellBoxExternalUi;
import com.qshop.sellbox.client.SellBoxHostTopology;
import com.qshop.sellbox.client.SellBoxOwnerForm;
import com.qshop.sellbox.client.SellBoxWorkspace;
import com.qshop.sellbox.client.SellBoxWorkspaceMount;
import com.qshop.sellbox.client.SellBoxSettingsLayout;
import com.qshop.sellbox.client.SellBoxSettingsLayout.Field;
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
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.items.SlotItemHandler;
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
    private EditBox intervalInput;
    private boolean settingsCommitted;
    private SellBoxWorkspace workspace;
    private boolean hostedModal,modalOpening;
    private int densitySignature;
    private boolean glassDrawn,glassFailed;
    private final SellBoxWorkspaceMount mount=new SellBoxWorkspaceMount();
    private final int[] settingsScroll={0,0};
    private int scrollbarDrag=-1;
    private double scrollbarGrab;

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
                SellBoxSurface.text(graphics, getMessage(), x, y, w, h,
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
            visible = tab==1&&workspace!=null&&settings().fullyVisible(field(id),settingsScroll);
            active = visible&&canUse(id);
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
        if(!canUse(id))return;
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
        if(id==SellBoxLayoutDebug.Widget.MODE_CLOSED_GUI)unfocusIntervalInput();
        syncIntervalInputPosition();syncOwnerActions();
    }
    private int focusState(SellBoxLayoutDebug.Widget id) {
        OwnerActionButton b = ownerButtons.get(id);
        return b != null && b.isFocused() ? SellBoxSurface.FOCUSED : 0;
    }
    private void syncOwnerActions() {
        for (OwnerActionButton button : ownerButtons.values()) {
            button.sync();
            if(getFocused()==button&&(!button.visible||!button.active))setFocused(null);
        }
    }

    public SellBoxScreen(SellBoxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        interval = new SellInterval.Editor(menu.saleIntervalTicks());
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 74;
    }

    static int[] hostSlots(AbstractContainerMenu menu){
        return verifyHostRoles(menu,true)?SellBoxHostTopology.small():null;
    }
    /** Strict stock coordinates belong only to admission, not to the live
     * Host lease. The host retains exact Slot refs/actual coordinate proof. */
    static boolean verifyHostRoles(AbstractContainerMenu menu,boolean stock){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.player.containerMenu!=menu||stock&&!menu.getCarried().isEmpty()||menu.slots.size()!=63||
                menu.slots.get(0).getClass()!=SlotItemHandler.class)return false;
        var handler=((SlotItemHandler)menu.slots.get(0)).getItemHandler();
        for(int i=0;i<63;i++){
            Slot slot=menu.slots.get(i);if(slot.index!=i)return false;
            if(i<27){
                if(slot.getClass()!=SlotItemHandler.class||((SlotItemHandler)slot).getItemHandler()!=handler||
                        slot.getContainerSlot()!=i||stock&&(slot.x!=8+(i%9)*18||slot.y!=18+(i/9)*18))return false;
            }else{
                int n=i-27,local=n<27?n+9:n-27,y=n<27?84+(n/9)*18:142;
                if(slot.getClass()!=Slot.class||slot.container!=mc.player.getInventory()||slot.getContainerSlot()!=local||
                        stock&&(slot.x!=8+(n%9)*18||slot.y!=y))return false;
            }
        }
        return true;
    }
    public int[] hostItemsDescriptor(){
        if(!SellBoxExternalUi.available()||!SellBoxSurface.enabled()||hostedModal||tab!=0||workspace!=null||
                mount.hasLease()||mount.poisoned()||isQuickCrafting)return null;
        return hostSlots(menu);
    }
    public boolean hostRetainsItems(){
        Minecraft mc=Minecraft.getInstance();
        if(!SellBoxExternalUi.available()||!SellBoxSurface.enabled()||mc.player==null||mc.player.containerMenu!=menu||
                SellBoxExternalUi.originalFor(mc.screen)!=this||mount.hasLease()||mount.poisoned())return false;
        boolean modal=SellBoxExternalUi.settingsOpen(this);
        if(modal){if(!hostedModal||tab!=1||workspace==null||!workspace.modal()||workspace.coordinates().length!=0)return false;}
        else if(hostedModal||tab!=0||workspace!=null)return false;
        return verifyHostRoles(menu,false);
    }
    public boolean beginHostModal(){
        Minecraft mc=Minecraft.getInstance();
        if(!SellBoxSurface.enabled()||mc.player==null||mc.player.containerMenu!=menu||
                SellBoxExternalUi.originalFor(mc.screen)!=this||!menu.getCarried().isEmpty()||mount.hasLease())return false;
        hostedModal=true;modalOpening=true;tab=1;workspace=null;
        try{
            init(mc,mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight());
            if(workspace!=null&&workspace.modal()&&intervalInput!=null&&!(intervalInput instanceof LayeredEditBox))return true;
            hostedModal=false;tab=0;workspace=null;SellBoxSurface.closeScreen();return false;
        }finally{modalOpening=false;}
    }
    public void endHostModal(){
        if(!hostedModal)return;
        hostedModal=false;tab=0;scrollbarDrag=-1;workspace=null;
        if(intervalInput!=null){intervalInput.setVisible(false);unfocusIntervalInput();}
        setFocused(null);SellBoxSurface.closeScreen();
        // The existing interval editor retains its draft until actual close.
    }
    public void beforeHostRealClose(){
        if(canEditSettings())commitSettings();
        if(hostedModal){hostedModal=false;tab=0;workspace=null;}
        SellBoxSurface.closeScreen();
    }
    private boolean abortHostedModal(){
        workspace=null;
        if(!modalOpening)SellBoxExternalUi.requestItems(this);
        return false;
    }
    private boolean requestHostItemPage(){
        if(!SellBoxExternalUi.available()||mount.poisoned()||isQuickCrafting||!menu.getCarried().isEmpty())return false;
        if(!mount.restore(menu)){onClose();return true;}
        workspace=null;SellBoxSurface.closeScreen();SellBoxEmiCompat.restore();
        if(SellBoxExternalUi.requestItems(this))return true;
        // Host declined the exact parent profile; remount independent geometry.
        clearWidgets();init();return false;
    }
    @Override
    protected void init() {
        densitySignature=SellBoxSurface.densitySignature();
        boolean restoreIntervalFocus = tab == 1 && intervalInput != null && intervalInput.isFocused();
        int restoreCursor=intervalInput==null?-1:intervalInput.getCursorPosition(),restoreAnchor=restoreCursor;
        if(intervalInput!=null){
            String value=intervalInput.getValue(),selected=intervalInput.getHighlighted();
            if(!selected.isEmpty()){
                if(restoreCursor>=selected.length()&&value.regionMatches(restoreCursor-selected.length(),selected,0,selected.length()))restoreAnchor=restoreCursor-selected.length();
                else if(restoreCursor+selected.length()<=value.length()&&value.regionMatches(restoreCursor,selected,0,selected.length()))restoreAnchor=restoreCursor+selected.length();
            }
        }
        if(!hostedModal)mount.restore(menu);
        workspace=null;scrollbarDrag=-1;glassDrawn=glassFailed=false;
        imageWidth=176;imageHeight=166;
        int unitWidth=0;
        for(SellInterval.Unit unit:SellInterval.Unit.values())
            unitWidth=Math.max(unitWidth,Math.max(1,SellBoxSurface.textWidth(Component.translatable(unit.translationKey))));
        int claimWidth=Math.max(1,SellBoxSurface.textWidth(claimLabel()));
        SellBoxWorkspace layout=hostedModal?SellBoxSurface.modalLayout(width,height,claimWidth,unitWidth,font.lineHeight,title):
            SellBoxSurface.layout(width,height,false,claimWidth,unitWidth,font.lineHeight,title);
        if(hostedModal&&layout==null)return;
        if(hostedModal||mount.mount(menu,layout)){
            workspace=layout;imageWidth=layout.root().w();imageHeight=tab==0?layout.itemHeight():layout.root().h();
            for(int lane=0;lane<settings().lanes();lane++)settingsScroll[lane]=Math.min(settingsScroll[lane],settings().maxScroll(lane));
        }
        super.init();
        updatePos();
        SellBoxLayoutDebug.beginScreen(176 - 2 * OWNER_ROW_INSET -
                buttonWidth(claimLabel(),BUTTON_MIN_WIDTH,176-2*OWNER_ROW_INSET));
        for (int view = 0; view < tabButtons.length; view++) {
            // Registered for keyboard focus and narration; render on the explicit GUI layer below.
            tabButtons[view] = addWidget(new ViewTabButton(view, tabX(view), tabY(view), tabWidth(view), tabHeight()));
        }
        intervalInput=newIntervalInput();
        if(restoreCursor>=0){
            intervalInput.setCursorPosition(Math.min(restoreCursor,intervalInput.getValue().length()));
            intervalInput.setHighlightPos(Math.min(restoreAnchor,intervalInput.getValue().length()));
        }
        addWidget(intervalInput);
        ownerButtons.clear();
        for (SellBoxLayoutDebug.Widget id : List.of(SellBoxLayoutDebug.Widget.OWNER_BUTTON,
                    SellBoxLayoutDebug.Widget.MODE_INTERVAL, SellBoxLayoutDebug.Widget.MODE_CLOSED_GUI,
                    SellBoxLayoutDebug.Widget.INTERVAL_UNIT, SellBoxLayoutDebug.Widget.ACTION_BAR_NOTIFICATION,
                    SellBoxLayoutDebug.Widget.CHAT_NOTIFICATION, SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN)) {
            ownerButtons.put(id, addWidget(new OwnerActionButton(id)));
        }
        syncIntervalInputPosition();
        if (restoreIntervalFocus&&intervalInput.visible&&intervalInput.active) setFocused(intervalInput);
    }

    private EditBox newIntervalInput(){
        Component label=Component.translatable("qshop_sellbox.setting.interval_input");
        EditBox field=workspace==null?null:SellBoxSurface.inputField(font,settings().rect(Field.INPUT,settingsScroll),label,settings().bodyCap());
        if(field==null)field=new LayeredEditBox(font,screenX(SellBoxLayoutDebug.Widget.INTERVAL_INPUT,10),
                screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT,123),92,14,label);
        field.setMaxLength(16);field.setFilter(value->interval.unit().accepts(value));
        field.setBordered(!(field instanceof LayeredEditBox));
        field.setTextColor(TEXT_COLOR);field.setTextColorUneditable(TEXT_COLOR);
        field.setCanLoseFocus(true);field.setValue(interval.text());field.setResponder(interval::edit);
        field.setVisible(tab==1);
        return field;
    }
    private void restoreNativeField(){
        if(intervalInput==null||intervalInput instanceof LayeredEditBox)return;
        boolean focused=intervalInput.isFocused();int cursor=intervalInput.getCursorPosition();
        if(getFocused()==intervalInput)setFocused(null);
        removeWidget(intervalInput);
        intervalInput=newIntervalInput();
        intervalInput.setCursorPosition(Math.min(cursor,intervalInput.getValue().length()));
        addWidget(intervalInput);
        if(focused&&tab==1)setFocused(intervalInput);
    }
    private void updatePos(){
        if(workspace!=null){
            var page=workspace.pageRoot(tab);
            leftPos=page.x();topPos=page.y();
            imageWidth=page.w();imageHeight=tab==0?workspace.itemHeight():page.h();
        }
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
        int signature=SellBoxSurface.densitySignature();
        if(hostedModal){
            if(glassFailed||!SellBoxSurface.enabled()||workspace==null)return abortHostedModal();
            if(signature!=densitySignature){clearWidgets();init();if(workspace==null)abortHostedModal();return false;}
            return true;
        }
        if(densitySignature!=signature){
            if(isQuickCrafting){mount.restore(menu);onClose();return false;}
            if(!mount.restore(menu)){onClose();return false;}
            clearWidgets();init();
            return false;
        }
        if(workspace!=null&&(glassFailed||!SellBoxSurface.enabled()||!mount.matches(menu))){
            mount.restore(menu);workspace=null;hoveredSlot=null;scrollbarDrag=-1;glassFailed=false;
            updatePos();restoreNativeField();syncTabPositions();syncIntervalInputPosition();syncOwnerActions();
            if(mount.poisoned())onClose();
            return false; // Consume the input/frame which discovered the geometry transition.
        }
        if(mount.poisoned()){onClose();return false;}
        return true;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if(workspace!=null){
            if(!glassDrawn){glassDrawn=true;glassFailed=!SellBoxSurface.glass(graphics,width,height,workspace,tab==1);}
            if(!glassFailed&&tab==0)SellBoxSurface.workspaceInventory(graphics,menu,workspace,false);
            return;
        }
        SellBoxTextures.background(graphics, leftPos, topPos);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if(workspace==null||!SellBoxSurface.draw(graphics,"backdrop",0,0,width,height,0)){
            // A hosted overlay must never replace the root by painting a legacy dim.
            if(hostedModal){abortHostedModal();return;}
            graphics.fill(0, 0, this.width, this.height, 0x66000000);
        }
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
        boolean wasHosted=hostedModal;
        if(!ensureWorkspace())return;
        glassDrawn=false;
        if(!hostedModal)SellBoxEmiCompat.setSettingsSuppressed(tab == 1);
        syncOwnerActions();
        syncIntervalInputPosition();
        syncTabPositions();
        if(wasHosted&&(!hostedModal||workspace==null))return;
        if (tab == 0) {
            // Keep the vanilla container path on the item page, including item tooltips.
            super.render(graphics, mouseX, mouseY, partialTick);
            flushAll(graphics);
        } else {
            // The settings page has no visible slots; avoid rendering their item decorations
            // in the first place instead of trying to cover them afterward.
            renderBackground(graphics, mouseX, mouseY, partialTick);
            if(wasHosted&&(!hostedModal||workspace==null))return;
            graphics.flush();
        }

        if(glassFailed){ensureWorkspace();return;}
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        if(workspace!=null)SellBoxSurface.header(graphics,workspace,title,tab);
        if (tab == 1) {
            if(workspace==null)SellBoxTextures.ownerBackground(graphics,leftPos,topPos);
            flushAll(graphics);
            renderOwnerPage(graphics, mouseX, mouseY);
        }
        for (ViewTabButton button : tabButtons) button.render(graphics, mouseX, mouseY, partialTick);
        graphics.flush();
        graphics.pose().popPose();

        if (tab == 1 && intervalInput != null && intervalInput.visible) {
            graphics.pose().pushPose();
            if(intervalInput instanceof LayeredEditBox nativeField){
                int textY=screenY(SellBoxLayoutDebug.Widget.INTERVAL_INPUT,INTERVAL_FRAME_Y)
                        +(SellBoxTextures.INPUT_HEIGHT-EDIT_BOX_GLYPH_HEIGHT)/2;
                if(workspace!=null){DebugBounds b=debugBounds(SellBoxLayoutDebug.Widget.INTERVAL_INPUT);textY=b.y()+(b.height()-EDIT_BOX_GLYPH_HEIGHT)/2;}
                graphics.pose().translate(0,textY-nativeField.getY(),400);
                nativeField.renderManually(graphics,mouseX,mouseY,partialTick);
            }else{
                graphics.pose().translate(0,0,400);
                intervalInput.render(graphics,mouseX,mouseY,partialTick);
            }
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

    private Component tabLabel(int view) {
        return Component.translatable(view == 0 ? hostedModal?"gui.back":"qshop_sellbox.tab.items" : "qshop_sellbox.tab.settings");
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
        int text=SellBoxSurface.color("text",TEXT_COLOR),muted=SellBoxSurface.color("muted",TEXT_COLOR);
        var s=settings();
        for(int lane=0;lane<s.lanes();lane++){
            var clip=s.clip(lane);
            var painted=java.util.EnumSet.noneOf(Field.class);
            for(Field id:List.of(Field.OWNER_TITLE,Field.ACCESS_TITLE,Field.SALE_TITLE,Field.NOTIFY_TITLE)){
                if(s.lane(id)!=lane||!s.fullyVisible(id,settingsScroll))continue;
                var row=s.rect(id,settingsScroll);
                Component caption=Component.translatable(switch(id){
                    case OWNER_TITLE->"qshop_sellbox.owner";case ACCESS_TITLE->"qshop_sellbox.workspace.privacy";
                    case SALE_TITLE->"qshop_sellbox.workspace.sale_rules";default->"qshop_sellbox.workspace.notifications";
                });
                if(SellBoxSurface.settingsSectionHeader(g,workspace,caption,row))painted.add(id);
            }
            g.enableScissor(clip.x(),clip.y(),clip.x()+clip.w(),clip.y()+clip.h());
            try {
                for(Field id:Field.values()){
                    if(s.lane(id)!=lane||painted.contains(id))continue;
                    var r=s.rect(id,settingsScroll);
                    if(r.y()+r.h()<=clip.y()||r.y()>=clip.y()+clip.h())continue;
                    switch(id){
                        case AVATAR -> drawAvatar(g,r.x(),r.y(),menu.owner());
                        case IDENTITY -> {
                            var lines=s.identityLines(settingsScroll);
                            SellBoxSurface.text(g,ownerName(),lines[0].x(),lines[0].y(),lines[0].w(),lines[0].h(),"body",false,text);
                            SellBoxSurface.text(g,ownerStatus(ownerOnline()),lines[1].x(),lines[1].y(),lines[1].w(),lines[1].h(),"muted",false,muted);
                        }
                        case INPUT -> {
                            int state=canEditInterval()?(intervalInput!=null&&intervalInput.isFocused()?SellBoxSurface.FOCUSED:0):SellBoxSurface.DISABLED;
                            if(intervalInput instanceof LayeredEditBox||intervalInput==null||!intervalInput.visible)
                                SellBoxSurface.draw(g,"input",r.x(),r.y(),r.w(),r.h(),state);
                        }
                        case CLAIM,INTERVAL_MODE,CLOSE_MODE,UNIT,ACTION_BAR,CHAT,PRIVACY -> {}
                        default -> {
                            Component label=Component.translatable(switch(id){
                                case OWNER_TITLE -> "qshop_sellbox.owner";
                                case ACCESS_TITLE -> "qshop_sellbox.workspace.privacy";
                                case SALE_TITLE -> "qshop_sellbox.workspace.sale_rules";
                                case NOTIFY_TITLE -> "qshop_sellbox.workspace.notifications";
                                case MODE_LABEL -> "qshop_sellbox.setting.mode";
                                case INTERVAL_LABEL -> "qshop_sellbox.setting.interval";
                                case AUTH_NOTE -> canEditSettings()?"qshop_sellbox.workspace.editable":"qshop_sellbox.workspace.read_only";
                                case ACCESS_NOTE -> "qshop_sellbox.workspace.access_note";
                                case MODE_NOTE -> menu.sellMode()==SellMode.INTERVAL?"qshop_sellbox.workspace.interval_note":"qshop_sellbox.workspace.close_note";
                                case TRIGGER_NOTE -> "qshop_sellbox.workspace.trigger_note";
                                case NOTIFY_NOTE -> "qshop_sellbox.workspace.notify_note";
                                default -> throw new IllegalStateException(id.name());
                            });
                            String role=switch(id){
                                case OWNER_TITLE,ACCESS_TITLE,SALE_TITLE,NOTIFY_TITLE -> "heading";
                                case MODE_LABEL,INTERVAL_LABEL -> "body";
                                default -> "description";
                            };
                            if(role.equals("body"))SellBoxSurface.bodyLines(g,label,r,text,s.lineHeight(),false);
                            else SellBoxSurface.label(g,label,r,role);
                        }
                    }
                }
                for(OwnerActionButton button:ownerButtons.values()){
                    if(s.lane(field(button.id))!=lane)continue;
                    var r=s.rect(field(button.id),settingsScroll);
                    if(r.y()+r.h()<=clip.y()||r.y()>=clip.y()+clip.h())continue;
                    int state=(button.visible&&button.active&&inside(mx,my,r.x(),r.y(),r.w(),r.h())?SellBoxSurface.HOVER:0)
                            |(button.active?focusState(button.id):SellBoxSurface.DISABLED);
                    boolean selected=switch(button.id){
                        case MODE_INTERVAL -> menu.sellMode()==SellMode.INTERVAL;
                        case MODE_CLOSED_GUI -> menu.sellMode()==SellMode.CLOSED_GUI;
                        case ACTION_BAR_NOTIFICATION -> menu.showActionBarNotification();
                        case CHAT_NOTIFICATION -> menu.showChatNotification();
                        case OWNER_ONLY_OPEN -> menu.onlyOwnerCanOpen();
                        default -> false;
                    };
                    if(selected)state|=SellBoxSurface.SELECTED;
                    if(OWNER_CHECKBOXES.contains(button.id)){
                        var parts=s.checkboxParts(field(button.id),settingsScroll);
                        var check=parts[0];var label=parts[1];
                        SellBoxSurface.draw(g,"checkbox",check.x(),check.y(),check.w(),check.h(),state);
                        SellBoxSurface.bodyLines(g,ownerActionLabel(button.id),label,canUse(button.id)?text:muted,s.lineHeight(),false);
                    }else{
                        SellBoxSurface.draw(g,"button",r.x(),r.y(),r.w(),r.h(),state);
                        var inkRect=new SellBoxOwnerForm.Rect(r.x()+s.peer(),r.y(),Math.max(1,r.w()-2*s.peer()),r.h());
                        SellBoxSurface.bodyLines(g,ownerActionLabel(button.id),inkRect,canUse(button.id)?text:muted,s.lineHeight(),true);
                    }
                }
                g.flush();
            }finally{g.disableScissor();}
            if(s.ownsScroll(lane)&&s.maxScroll(lane)>0){
                var rail=s.rail(lane);var thumb=s.thumb(lane,settingsScroll[lane]);
                SellBoxSurface.draw(g,"track",rail.x(),rail.y(),rail.w(),rail.h(),0);
                SellBoxSurface.draw(g,"thumb",thumb.x(),thumb.y(),thumb.w(),thumb.h(),
                        scrollbarDrag==lane?SellBoxSurface.HOVER:0);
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
        if (menu.owner() != null && (workspace==null||settingsClipContains(Field.IDENTITY,mouseX,mouseY))
                && (inside(mouseX, mouseY, info.x(), info.y(), info.width(), info.height())
                || inside(mouseX, mouseY, avatar.x(), avatar.y(), avatar.width(), avatar.height()))) {
            graphics.renderTooltip(font, List.of(ownerName(), ownerStatus(ownerOnline()),
                    Component.translatable("qshop_sellbox.owner.uuid", menu.owner().toString())),
                    Optional.empty(), mouseX, mouseY);
            graphics.flush();
            return;
        }
        for (SellBoxLayoutDebug.Widget widget : OWNER_CHECKBOXES) {
            DebugBounds b = debugBounds(widget);
            if (workspace!=null&&!settingsClipContains(field(widget),mouseX,mouseY))continue;
            if (!inside(mouseX, mouseY, b.x(),b.y(),b.width(),b.height())) continue;
            Component label = checkboxLabel(widget);
            if (widget == SellBoxLayoutDebug.Widget.OWNER_ONLY_OPEN) {
                label = Component.translatable("qshop_sellbox.setting.owner_only_open");
            } else if (workspace==null&&font.width(label) <= ownerRightEdge()-b.x()-16) {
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
        ResourceLocation skin=owner==null?DefaultPlayerSkin.getDefaultTexture():DefaultPlayerSkin.get(owner).texture();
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
        if(workspace!=null&&!canEditSettings())return;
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
        if(hostedModal){if(nextTab==0)SellBoxExternalUi.requestItems(this);return;}
        if(workspace!=null&&nextTab==1&&!menu.getCarried().isEmpty())return;
        int previous=tab;tab = nextTab;scrollbarDrag=-1;
        if(previous==1&&nextTab==0&&requestHostItemPage())return;
        if(workspace!=null){updatePos();syncTabPositions();}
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
        if(workspace!=null)return workspace.pageTab(tab,page).x();
        return screenX(widget, TAB_GAP + page * (tabWidth(page) + TAB_GAP));
    }

    private int tabY(int page) {
        SellBoxLayoutDebug.Widget widget = page == 0
                ? SellBoxLayoutDebug.Widget.TAB_ITEMS : SellBoxLayoutDebug.Widget.TAB_OWNER;
        if(workspace!=null)return workspace.pageTab(tab,page).y();
        return screenY(widget, Math.max(-topPos, -tabHeight() - TAB_PANEL_GAP));
    }

    private int tabWidth(int page) {
        if(workspace!=null)return workspace.pageTab(tab,page).w();
        return (imageWidth - 3 * TAB_GAP) / 2;
    }

    private int tabHeight() {
        if(workspace!=null)return workspace.pageTab(tab,0).h();
        return Mth.clamp(height - imageHeight - TAB_PANEL_GAP, TAB_MIN_HEIGHT, TAB_MAX_HEIGHT);
    }

    private void syncTabPositions() {
        for (int view = 0; view < tabButtons.length; view++) {
            ViewTabButton button = tabButtons[view];
            if (button != null) {
                button.setX(tabX(view));
                button.setY(tabY(view));
                button.setWidth(tabWidth(view));button.setHeight(tabHeight());
                button.active=workspace==null||view==0||menu.getCarried().isEmpty();
            }
        }
    }

    private void syncIntervalInputPosition() {
        if (intervalInput == null) return;
        if(workspace!=null&&tab!=1){intervalInput.setVisible(false);intervalInput.active=false;return;}
        if (tab == 1 && workspace != null) {
            DebugBounds b = debugBounds(SellBoxLayoutDebug.Widget.INTERVAL_INPUT);
            int pad=intervalInput instanceof LayeredEditBox?Math.max(2,Math.min(4,settings().peer())):0;
            boolean visible=settings().fullyVisible(Field.INPUT,settingsScroll);
            intervalInput.setVisible(visible);intervalInput.setEditable(canEditInterval());intervalInput.active=visible&&canEditInterval();
            intervalInput.setTextColorUneditable(SellBoxSurface.color("muted",TEXT_COLOR));
            if(!visible||!canEditInterval())unfocusIntervalInput();
            intervalInput.setX(b.x()+pad); intervalInput.setY(b.y());
            intervalInput.setWidth(Math.max(1,b.width()-2*pad)); intervalInput.setHeight(b.height());
            intervalInput.setTextColor(SellBoxSurface.color("text",TEXT_COLOR));
            return;
        }
        intervalInput.setWidth(92); intervalInput.setHeight(14); intervalInput.setTextColor(TEXT_COLOR);
        intervalInput.setTextColorUneditable(TEXT_COLOR);intervalInput.setEditable(true);intervalInput.active=true;intervalInput.setVisible(tab==1);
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

    private SellBoxSettingsLayout settings(){return workspace.settings();}
    private boolean canEditSettings(){
        return minecraft!=null&&minecraft.player!=null&&canOpenSettings()
                && SellBoxPolicy.mayEdit(minecraft.player.hasPermissions(2),menu.owner(),minecraft.player.getUUID());
    }
    private boolean canOpenSettings(){
        return minecraft!=null&&minecraft.player!=null&&
                SellBoxPolicy.mayOpen(menu.onlyOwnerCanOpen(),menu.owner(),minecraft.player.getUUID());
    }
    private boolean canEditInterval(){return canEditSettings()&&menu.sellMode()==SellMode.INTERVAL;}
    private boolean canUse(SellBoxLayoutDebug.Widget widget){
        return widget==SellBoxLayoutDebug.Widget.OWNER_BUTTON?canOpenSettings():
                widget==SellBoxLayoutDebug.Widget.INTERVAL_UNIT?canEditInterval():canEditSettings();
    }
    private static Field field(SellBoxLayoutDebug.Widget widget){
        return switch(widget){
            case OWNER_TITLE -> Field.OWNER_TITLE;case OWNER_AVATAR -> Field.AVATAR;
            case OWNER_INFO -> Field.IDENTITY;case OWNER_BUTTON -> Field.CLAIM;
            case MODE_LABEL -> Field.MODE_LABEL;case MODE_INTERVAL -> Field.INTERVAL_MODE;case MODE_CLOSED_GUI -> Field.CLOSE_MODE;
            case INTERVAL_LABEL -> Field.INTERVAL_LABEL;case INTERVAL_INPUT -> Field.INPUT;case INTERVAL_UNIT -> Field.UNIT;
            case ACTION_BAR_NOTIFICATION -> Field.ACTION_BAR;case CHAT_NOTIFICATION -> Field.CHAT;case OWNER_ONLY_OPEN -> Field.PRIVACY;
            default -> null;
        };
    }
    private boolean settingsClipContains(Field f,double x,double y){
        var r=settings().clip(settings().lane(f));return inside(x,y,r.x(),r.y(),r.w(),r.h());
    }
    private void setScroll(int lane,int value){
        lane=settings().scrollLane(lane);
        settingsScroll[lane]=Mth.clamp(value,0,settings().maxScroll(lane));
        if(settings().formal())settingsScroll[1]=settingsScroll[0];
        syncOwnerActions();syncIntervalInputPosition();
    }
    private boolean handleScrollClick(double x,double y){
        if(workspace==null||tab!=1)return false;
        for(int lane=0;lane<settings().lanes();lane++){
            if(!settings().ownsScroll(lane)||settings().maxScroll(lane)==0)continue;
            var rail=settings().rail(lane);
            if(!inside(x,y,rail.x(),rail.y(),rail.w(),rail.h()))continue;
            var thumb=settings().thumb(lane,settingsScroll[lane]);
            scrollbarDrag=lane;setDragging(true);
            scrollbarGrab=y>=thumb.y()&&y<thumb.y()+thumb.h()?y-thumb.y():thumb.h()/2.0;
            setScroll(lane,settings().scrollFromThumb(lane,y-scrollbarGrab));
            return true;
        }
        return false;
    }
    private boolean scrollSettings(double x,double y,double wheel){
        if(workspace==null||tab!=1||wheel==0)return false;
        if(settings().formal()){
            var form=settings().formalBody();
            if(!inside(x,y,form.x(),form.y(),form.w(),form.h()))return false;
            int step=Math.max(1,settings().lineHeight()*2);
            setScroll(0,settingsScroll[0]-(int)Math.copySign(Math.max(1,Math.round(Math.abs(wheel)*step)),wheel));return true;
        }
        for(int lane=0;lane<settings().lanes();lane++){
            var panel=settings().panel(lane);
            if(!inside(x,y,panel.x(),panel.y(),panel.w(),panel.h()))continue;
            int step=Math.max(1,settings().lineHeight()*2);
            setScroll(lane,settingsScroll[lane]-(int)Math.copySign(Math.max(1,Math.round(Math.abs(wheel)*step)),wheel));
            return true;
        }
        return false;
    }
    private DebugBounds debugBounds(SellBoxLayoutDebug.Widget widget) {
        if(tab==1&&workspace!=null&&field(widget)!=null){
            var r=settings().rect(field(widget),settingsScroll);
            return new DebugBounds(r.x(),r.y(),r.w(),r.h());
        }
        return switch (widget) {
            case ITEM_TITLE -> new DebugBounds(leftPos + layoutX(widget, 8),
                    topPos + layoutY(widget, 6), font.width(title), font.lineHeight);
            case ITEM_INVENTORY -> new DebugBounds(leftPos + layoutX(widget, 8),
                    topPos + layoutY(widget, inventoryLabelY - 1),
                    font.width(Component.translatable("container.inventory")), font.lineHeight);
            case TAB_ITEMS, TAB_OWNER -> {
                int page = widget == SellBoxLayoutDebug.Widget.TAB_ITEMS ? 0 : 1;
                yield new DebugBounds(tabX(page), tabY(page), tabWidth(page), tabHeight());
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
                if(handleScrollClick(mouseX,mouseY))return true;
                syncOwnerActions();
                for (OwnerActionButton action : ownerButtons.values()) {
                    if (action.mouseClicked(mouseX, mouseY, button)) {
                        setFocused(action);
                        return true;
                    }
                }
                DebugBounds b = debugBounds(SellBoxLayoutDebug.Widget.INTERVAL_INPUT);
                if (intervalInput != null&&intervalInput.visible&&canEditInterval() && inside(mouseX,mouseY,b.x(),b.y(),b.width(),b.height())) {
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
        if(hostedModal&&keyCode==GLFW.GLFW_KEY_ESCAPE){SellBoxExternalUi.requestItems(this);return true;}
        if(!ensureWorkspace())return true;
        if(workspace!=null&&tab==1){syncOwnerActions();syncIntervalInputPosition();}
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
        if(hostedModal&&keyCode!=GLFW.GLFW_KEY_TAB&&keyCode!=GLFW.GLFW_KEY_ENTER&&keyCode!=GLFW.GLFW_KEY_SPACE)return true;
        if(hostedModal)hoveredSlot=null;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if(!ensureWorkspace())return true;
        if (tab == 1 && workspace != null) {
            if(scrollbarDrag>=0){
                setScroll(scrollbarDrag,settings().scrollFromThumb(scrollbarDrag,y-scrollbarGrab));return true;
            }
            if (intervalInput != null && intervalInput.isFocused()&&canEditInterval()) intervalInput.mouseDragged(x,y,button,dx,dy);
            return true; // Never route a form drag into the hidden inventory grid.
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if(!ensureWorkspace())return true;
        scrollbarDrag=-1;
        if (tab == 1 && workspace != null) return true;
        return super.mouseReleased(x,y,button);
    }

    @Override public void onClose(){
        if(hostedModal){SellBoxExternalUi.requestItems(this);return;}
        super.onClose();
    }
    @Override
    public void removed() {
        if(hostedModal)return;
        boolean handoff=SellBoxExternalUi.presentationSwitch(this);
        if(!handoff)commitSettings();
        SellBoxEmiCompat.restore();
        mount.restore(menu);
        SellBoxSurface.closeScreen();
        if(!handoff)super.removed();
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if(!ensureWorkspace())return true;
        if(workspace!=null&&tab==1)syncIntervalInputPosition();
        if (tab == 1 && intervalInput != null && intervalInput.isFocused()
                && intervalInput.charTyped(codePoint, modifiers)) {
            return true;
        }
        return hostedModal||super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if(!ensureWorkspace())return true;
        if(scrollSettings(mouseX,mouseY,deltaY))return true;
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
