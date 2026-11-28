package me.desht.modularrouters.legacy;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/** The original 256-pixel sheets contain the widget background and state sprites. */
abstract class RouterGuiBase extends GuiContainer {
    static final ResourceLocation WIDGETS=new ResourceLocation("modularrouters","textures/gui/widgets.png");
    static final int TEXT=0x404040;
    RouterGuiBase(Container container,int width,int height) { super(container); xSize=width; ySize=height; }
    static String tr(String key,Object... args) { return args.length==0?StatCollector.translateToLocal(key):StatCollector.translateToLocalFormatted(key,args); }
    void centered(String text,int y,int color) { fontRendererObj.drawString(text,(xSize-fontRendererObj.getStringWidth(text))/2,y,color); }
    boolean configKey(char key) { return key==(RouterConfig.configKey.isEmpty()?'c':RouterConfig.configKey.charAt(0)); }
    int slotAt(int mx,int my) {
        for(Object candidate:inventorySlots.inventorySlots) {
            Slot slot=(Slot)candidate;
            int x=guiLeft+slot.xDisplayPosition,y=guiTop+slot.yDisplayPosition;
            if(mx>=x && my>=y && mx<x+16 && my<y+16) return slot.slotNumber;
        }
        return -1;
    }
    void packet(int id) { mc.playerController.sendEnchantPacket(inventorySlots.windowId,id); }
    int mouseX,mouseY;
    void item(ItemStack item,int x,int y) {
        if(item==null) return;
        GL11.glPushMatrix(); RenderHelper.enableGUIStandardItemLighting(); GL11.glColor4f(1,1,1,1);
        itemRender.renderItemAndEffectIntoGUI(fontRendererObj,mc.getTextureManager(),item,x,y);
        RenderHelper.disableStandardItemLighting(); GL11.glPopMatrix();
    }
    static List<String> lines(String text) {
        List<String> out=new ArrayList<String>();
        net.minecraft.client.gui.FontRenderer font=Minecraft.getMinecraft().fontRenderer;
        for(String line:text.replace("\\n","\n").split("\n")) out.addAll(font.listFormattedStringToWidth(line,235));
        return out;
    }
    int state(String key) {return 0;}
    String description(Control c) {return c.tip==null ? null : tr(c.tip);}
    String region(int x,int y) {return null;}
    boolean drawRegionHelp(int mx,int my,String text) {return false;}
    void pressed(Control c) {}
    protected void actionPerformed(GuiButton b) {if(b instanceof Control) pressed((Control)b);}
    void control(Control b) {buttonList.add(b);}
    public void drawScreen(int mx,int my,float partial) {
        mouseX=mx; mouseY=my;
        super.drawScreen(mx,my,partial);
        String popup=region(mx-guiLeft,my-guiTop);
        if(popup!=null && drawRegionHelp(mx,my,popup)) return;
        if(popup==null) for(Object b:buttonList) {
            if(b instanceof Control && ((Control)b).inside(mx,my)) {
                popup=description((Control)b); break;
            }
        }
        if(popup!=null && !popup.isEmpty()) drawHoveringText(lines(popup),mx,my,fontRendererObj);
    }
    final class Control extends GuiButton {
        final String key,tip; String tipText;
        int u,v,step;
        int requested=-1;
        boolean invert,flat,ignoreClick;
        ItemStack[] items;
        Control(int id,String key,int x,int y,int u,int v,int step,String tip) {
            super(id,guiLeft+x,guiTop+y,16,16,""); this.key=key; this.u=u;this.v=v;this.step=step;this.tip=tip;
        }
        boolean inside(int x,int y) {return visible && x>=xPosition && x<xPosition+width && y>=yPosition && y<yPosition+height;}
        public void drawButton(Minecraft mc,int mx,int my) {
            if(!visible) return;
            int val=state(key);
            if(requested>=0) val=val==requested?1:0;
            if(invert) val=val==0?1:0;
            GL11.glColor4f(1,1,1,1); GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            mc.getTextureManager().bindTexture(WIDGETS);
            if(!flat) drawTexturedModalRect(xPosition,yPosition,getHoverState(inside(mx,my))*16,0,width,height);
            if(items!=null && items.length>0) {
                item(items[Math.max(0,Math.min(items.length-1,val))],xPosition,yPosition);
            } else drawTexturedModalRect(xPosition,yPosition,u+step*val,v,width,height);
            GL11.glColor4f(1,1,1,1);
        }
    }
    static boolean backwards(){return Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)||Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);}
}
