package me.desht.modularrouters.legacy;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

class LegacyRouterGui extends RouterGuiBase {
    private static final ResourceLocation SHEET=new ResourceLocation("modularrouters","textures/gui/router.png");
    private final RouterContainer router;
    LegacyRouterGui(RouterContainer router) {super(router,176,186);this.router=router;}
    public void initGui() {
        super.initGui();buttonList.clear();
        control(new Control(0,"redstone",152,10,0,16,16,null));
        control(new Control(1,"eco",132,10,80,16,16,null));
    }
    int state(String key) {return "eco".equals(key)?router.eco:router.mode;}
    String description(Control c) {
        if(c.id==0) return tr("guiText.tooltip.redstone.label")+": "+tr("mr.RedstoneMode."+router.mode);
        return tr("guiText.tooltip.eco."+(router.eco!=0),RouterConfig.ecoTimeout/20.0F,RouterConfig.lowPowerTickRate/20.0F);
    }
    void pressed(Control c) {packet(c.id==0 && backwards()?2:c.id);}
    protected void drawGuiContainerForegroundLayer(int mx,int my) {
        centered(tr(router.tile.getInventoryName()),5,TEXT);
        fontRendererObj.drawString(tr("guiText.label.buffer"),8,28,TEXT);
        fontRendererObj.drawString(tr("guiText.label.upgrades"),80,28,TEXT);
        fontRendererObj.drawString(tr("guiText.label.modules"),8,60,TEXT);
        fontRendererObj.drawString(tr("container.inventory"),8,94,TEXT);
    }
    protected void drawGuiContainerBackgroundLayer(float ticks,int mx,int my) {
        mc.getTextureManager().bindTexture(SHEET);
        GL11.glColor4f(1,1,1,1);drawTexturedModalRect(guiLeft,guiTop,0,0,xSize,ySize);
    }
    private boolean installed(int x,int y) {
        int id=slotAt(x,y);
        if(id<1 || id>9) return false;
        Slot slot=router.getSlot(id);
        ItemStack s=slot.getStack();
        if(s==null || s.getItem()!=ModularRouters.module) return false;
        packet(19+id); return true;
    }
    protected void mouseClicked(int x,int y,int button) {
        if(button==2 && installed(x,y)) return;
        super.mouseClicked(x,y,button);
    }
    protected void keyTyped(char c,int key) {
        if(configKey(c) && installed(mouseX,mouseY)) return;
        super.keyTyped(c,key);
    }
}
