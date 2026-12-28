package com.qshop.sellbox;

import com.qshop.sellbox.client.SellBoxTextures;
import com.qshop.sellbox.client.SellBoxSurface;
import com.qshop.sellbox.client.SellBoxExternalUi;
import com.qshop.sellbox.client.SellBoxWorkspace;
import com.qshop.sellbox.client.SellBoxWorkspaceMount;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Item page only: no owner tab and no sell-mode/interval controls. */
public final class SellBoxCommandScreen extends AbstractContainerScreen<SellBoxCommandMenu> {
    private static final int DARK_TEXT_COLOR = 0xFF555555;
    private SellBoxWorkspace workspace;
    private int densitySignature;
    private boolean glassDrawn,glassFailed;
    private final SellBoxWorkspaceMount mount=new SellBoxWorkspaceMount();

    public SellBoxCommandScreen(SellBoxCommandMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 74;
    }

    public int[] hostItemsDescriptor(){
        if(!SellBoxExternalUi.available()||!SellBoxSurface.enabled()||workspace!=null||mount.hasLease()||mount.poisoned()||isQuickCrafting)return null;
        return SellBoxScreen.hostSlots(menu);
    }
    public boolean hostRetainsItems(){
        var mc=net.minecraft.client.Minecraft.getInstance();
        return SellBoxExternalUi.available()&&SellBoxSurface.enabled()&&workspace==null&&!mount.hasLease()&&!mount.poisoned()&&
                mc.player!=null&&mc.player.containerMenu==menu&&SellBoxExternalUi.originalFor(mc.screen)==this&&
                SellBoxScreen.verifyHostRoles(menu,false);
    }
    @Override
    protected void init(){
        densitySignature=SellBoxSurface.densitySignature();
        mount.restore(menu);workspace=null;glassDrawn=glassFailed=false;imageWidth=176;imageHeight=166;
        var layout=SellBoxSurface.layout(width,height,true,0,0,font.lineHeight);
        if(mount.mount(menu,layout)){
            workspace=layout;imageWidth=layout.root().w();imageHeight=layout.root().h();
        }
        super.init();
        if(workspace!=null){leftPos=workspace.root().x();topPos=workspace.root().y();}
    }
    private boolean ensureWorkspace(){
        int signature=SellBoxSurface.densitySignature();
        if(densitySignature!=signature){
            if(isQuickCrafting){mount.restore(menu);onClose();return false;}
            if(!mount.restore(menu)){onClose();return false;}
            clearWidgets();init();
            return false;
        }
        if(workspace!=null&&(glassFailed||!SellBoxSurface.enabled()||!mount.matches(menu))){
            mount.restore(menu);workspace=null;hoveredSlot=null;glassFailed=false;
            imageWidth=176;imageHeight=166;leftPos=(width-imageWidth)/2;topPos=(height-imageHeight)/2;
            if(mount.poisoned())onClose();
            return false;
        }
        if(mount.poisoned()){onClose();return false;}
        return true;
    }
    @Override public boolean mouseClicked(double x,double y,int button){return !ensureWorkspace()||super.mouseClicked(x,y,button);}
    @Override public boolean mouseReleased(double x,double y,int button){return !ensureWorkspace()||super.mouseReleased(x,y,button);}
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){return !ensureWorkspace()||super.mouseDragged(x,y,button,dx,dy);}
    @Override public boolean keyPressed(int key,int scan,int flags){return !ensureWorkspace()||super.keyPressed(key,scan,flags);}
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if(!ensureWorkspace())return;
        glassDrawn=false;
        super.render(graphics, mouseX, mouseY, partialTick);
        if(glassFailed){ensureWorkspace();return;}
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 700);
        super.renderTooltip(graphics, mouseX, mouseY);
        graphics.flush();
        graphics.pose().popPose();
    }

    @Override
    public void removed() {
        mount.restore(menu);
        SellBoxSurface.closeScreen();
        if(!SellBoxExternalUi.presentationSwitch(this))super.removed();
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        // Render after the container contents so the item tooltip cannot be occluded.
    }

    @Override
    public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partialTick){
        if(workspace==null)super.renderBackground(graphics,mouseX,mouseY,partialTick);
        else{
            SellBoxSurface.draw(graphics,"backdrop",0,0,width,height,0);
            renderBg(graphics,partialTick,mouseX,mouseY);
        }
    }
    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if(workspace!=null){
            if(!glassDrawn){glassDrawn=true;glassFailed=!SellBoxSurface.glass(graphics,width,height,workspace,false);}
            if(glassFailed)return;
            SellBoxSurface.workspaceInventory(graphics,menu,workspace,true);
            SellBoxSurface.header(graphics,workspace,title);
        }else SellBoxTextures.commandBackground(graphics,leftPos,topPos);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if(workspace!=null)return;
        // Match the item page of the block screen: dark text without a drop shadow.
        graphics.drawString(font, title, 8, 6, DARK_TEXT_COLOR, false);
        graphics.drawString(font, Component.translatable("container.inventory"),
                8, inventoryLabelY - 1, DARK_TEXT_COLOR, false);
    }
}
