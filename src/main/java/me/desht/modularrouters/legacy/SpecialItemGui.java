package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
final class SpecialItemGui extends GuiContainer {
    private static final String[] TEXTURES={"bulkitemfilter","modfilter","regexfilter","inspectionfilter","sync_upgrade"};
    private static final int[] HEIGHT={233,252,186,191,48};
    private static final String[] SUBJECT={"DURABILITY","FLUID","ENCHANT","FOOD","ENERGY"};
    private static final String[] OP={"GE","LE","EQ","NE","GT","LT"};
    private static final int[] SUBJECT_ORDER={0,1,4,2,3};
    private static final int[] OP_ORDER={4,5,1,0,2,3};
    private final AuxiliaryContainer container;
    private final ResourceLocation texture;
    private GuiTextField input;
    private int subjectIndex=-1, opIndex=-1;
    private int commitIn;
    private String sent="";

    static Object create(Container c,EntityPlayer p,World w,int id,int x,int y,int z) {
        return c instanceof AuxiliaryContainer ? new SpecialItemGui((AuxiliaryContainer)c) : null;
    }
    private SpecialItemGui(AuxiliaryContainer c) {
        super(c); container=c; xSize=176; ySize=HEIGHT[c.kind];
        texture=new ResourceLocation(ModularRouters.ID,"textures/gui/"+TEXTURES[c.kind]+".png");
    }

    private String tr(String key) { return StatCollector.translateToLocal(key); }
    private GuiButton add(int id,int x,int y,int width,int height,String label) {
        boolean icon=(id>=1 && id<=4 || id==120 || id>=16 && id<22) && width==16;
        GuiButton button=icon ? new IconButton(id,guiLeft+x,guiTop+y) :
            new GuiButton(id,guiLeft+x,guiTop+y,width,height,label);
        buttonList.add(button); return button;
    }
    private void field(int x,int y,int width,int height,int max,String text) {
        input=new GuiTextField(fontRendererObj,guiLeft+x,guiTop+y,width,height);
        input.setMaxStringLength(max); input.setEnableBackgroundDrawing(false); input.setTextColor(0x343434);
        input.setText(text); sent=text;
    }
    public void initGui() {
        super.initGui();
        Keyboard.enableRepeatEvents(true);
        String old=input==null ? null : input.getText();
        buttonList.clear(); input=null;
        if(container.parent!=null) add(120,-16,0,16,16,"<");
        switch(container.kind) {
            case 0:
                add(1,8,130,16,16,"×");
                if(container.parent!=null && container.parent.isInstalled()) {
                    add(2,28,130,16,16,"+"); add(3,48,130,16,16,"↓");
                }
                break;
            case 1: add(4,154,19,16,16,"+"); break;
            case 2:
                field(10,27,139,14,40,old==null?"":old);
                add(4,155,23,16,16,"+"); break;
            case 3:
                field(119,29,23,12,3,old==null?"0":old);
                add(6,8,23,85,20,""); add(7,95,23,20,20,"");
                add(4,152,23,16,16,"+"); add(5,8,167,90,20,"");
                break;
            case 4:
                String phase=Integer.toString(Settings.value(container.holder(),"Phase",0));
                field(77,29,26,12,9,old==null?phase:old);
                break;
            default: throw new IllegalStateException();
        }
        if(container.kind>=1 && container.kind<=3) {
            int baseY=container.kind==1 ? 44 : 52;
            for(int i=0;i<6;i++) {
                add(16+i,8,baseY+i*19,16,16,"×");
                add(32+i,154,baseY+i*19,14,16,"");
            }
        }
        refreshButtons();
    }
    private int inputValue(int max) {
        if(input==null || input.getText().isEmpty()) return 0;
        try {
            int n=Integer.parseInt(input.getText());
            return n<0 || n>max ? -1 : n;
        } catch(NumberFormatException e) { return -1; }
    }
    private List<String> rows(ItemStack stack) {
        return AuxiliaryContainer.rows(stack,container.kind==1 ? "Mods" : "Regex");
    }
    private boolean enabled(ItemStack s,int i) {
        if(container.kind==3) return AuxiliaryContainer.rules(s).get(i).getBoolean("Enabled");
        return (Settings.value(s,container.kind==1 ? "ModsOff" : "RegexOff",0)&(1<<i))==0;
    }
    private void refreshButtons() {
        ItemStack s=container.holder(); if(s==null) return;
        int count=container.kind==3 ? AuxiliaryContainer.rules(s).size() :
                (container.kind==1 || container.kind==2 ? rows(s).size() : 0);
        for(Object o:buttonList) {
            GuiButton b=(GuiButton)o; int id=b.id;
            if(id==2 || id==3) b.visible=s.hasTagCompound() && s.getTagCompound().hasKey("AuxTarget");
            else if(id>=16 && id<22) b.visible=id-16<count;
            else if(id>=32 && id<38) {
                int i=id-32; b.visible=i<count;
                if(b.visible) b.displayString=enabled(s,i)?"✓":"–";
            } else if(id==4) {
                b.enabled=count<6;
                if(container.kind==1) b.enabled &= container.sample()!=null && !rows(s).contains(Settings.domain(container.sample()));
                if(container.kind==2) {
                    b.enabled &= !input.getText().isEmpty();
                    try { Pattern.compile(input.getText()); } catch(PatternSyntaxException e) { b.enabled=false; }
                }
                if(container.kind==3) b.enabled &= subjectIndex>=0 && opIndex>=0 && inputValue(100)>=0;
            } else if(id==5) b.displayString=tr("guiText.label.matchAll."+(Settings.value(s,"UseAll",0)!=0));
            else if(id==6) b.displayString=subjectIndex<0 ? "…" : tr("guiText.label.inspectionSubject."+SUBJECT[SUBJECT_ORDER[subjectIndex]]);
            else if(id==7) b.displayString=opIndex<0 ? "…" : tr("guiText.label.inspectionOp."+OP[OP_ORDER[opIndex]]);
        }
    }
    private void send(String value) {
        FilterText.CHANNEL.sendToServer(new FilterText(inventorySlots.windowId,value));
    }
    protected void actionPerformed(GuiButton b) {
        if(b.id==6 || b.id==7) {
            cycle(b.id,isShiftKeyDown()?-1:1);
        } else if(b.id==4 && container.kind==2) {
            send(input.getText()); input.setText("");
        } else if(b.id==4 && container.kind==3) {
            if(subjectIndex>=0 && opIndex>=0 && inputValue(100)>=0)
                send(SUBJECT_ORDER[subjectIndex]+","+OP_ORDER[opIndex]+","+inputValue(100));
        } else {
            mc.playerController.sendEnchantPacket(inventorySlots.windowId,b.id);
        }
        refreshButtons();
    }
    private void cycle(int id,int dir) {
        if(id==6) subjectIndex=(subjectIndex+dir+SUBJECT.length)%SUBJECT.length;
        if(id==7) opIndex=(opIndex+dir+OP.length)%OP.length;
    }
    private void syncValue() {
        if(container.kind!=AuxiliaryContainer.SYNC || input==null) return;
        int value=inputValue(ModularRouters.baseTicks-1);
        if(value>=0 && !sent.equals(Integer.toString(value))) {
            sent=Integer.toString(value); send(sent);
        }
        commitIn=0;
    }
    public void updateScreen() {
        super.updateScreen();
        if(input!=null) input.updateCursorCounter();
        if(commitIn>0 && --commitIn==0) syncValue();
        refreshButtons();
    }
    protected void mouseClicked(int x,int y,int button) {
        if(button==1) for(Object o:buttonList) {
            GuiButton b=(GuiButton)o;
            if((b.id==6 || b.id==7) && b.mousePressed(mc,x,y)) {cycle(b.id,-1); refreshButtons(); return;}
        }
        if(input!=null) {
            input.mouseClicked(x,y,button);
            if(input.isFocused()) return;
        }
        super.mouseClicked(x,y,button);
    }
    public void handleMouseInput() {
        super.handleMouseInput();
        if(input==null || container.kind==2 || !input.isFocused()) return;
        int delta=Mouse.getEventDWheel();
        if(delta==0) return;
        int max=container.kind==3?100:ModularRouters.baseTicks-1;
        int value=Math.max(0,inputValue(max));
        input.setText(Integer.toString(Math.max(0,Math.min(max,value+Integer.signum(delta)*(isShiftKeyDown()?10:1)))));
        if(container.kind==4) commitIn=3;
    }
    protected void keyTyped(char c,int key) {
        if(key==Keyboard.KEY_ESCAPE || (container.kind==4 && input!=null && !input.isFocused()
                && key==mc.gameSettings.keyBindInventory.getKeyCode())) {
            if(container.kind==4 && inputValue(ModularRouters.baseTicks-1)>=0) {
                send("close:"+inputValue(ModularRouters.baseTicks-1)); commitIn=0; return;
            }
            super.keyTyped(c,key); return;
        }
        if(input!=null && input.isFocused()) {
            if(key==Keyboard.KEY_RETURN || key==Keyboard.KEY_NUMPADENTER) {
                if(container.kind==4) syncValue();
                else for(Object o:buttonList) { GuiButton b=(GuiButton)o; if(b.id==4 && b.enabled) actionPerformed(b); }
                return;
            }
            String previous=input.getText();
            if(input.textboxKeyTyped(c,key)) {
                if(container.kind!=2 && (!input.getText().matches("[0-9]*") ||
                        inputValue(container.kind==3?100:ModularRouters.baseTicks-1)<0)) input.setText(previous);
                if(container.kind==4) commitIn=3;
            }
            refreshButtons(); return;
        }
        super.keyTyped(c,key);
    }
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false); super.onGuiClosed();
    }

    protected void drawGuiContainerBackgroundLayer(float tick,int x,int y) {
        GL11.glColor4f(1,1,1,1); mc.getTextureManager().bindTexture(texture);
        drawTexturedModalRect(guiLeft,guiTop,0,0,xSize,ySize);
        if(input!=null) input.drawTextBox();
    }
    protected void drawGuiContainerForegroundLayer(int mouseX,int mouseY) {
        ItemStack s=container.holder(); if(s==null) return;
        String title=s.getDisplayName(); fontRendererObj.drawString(title,(176-fontRendererObj.getStringWidth(title))/2,7,0x404040);
        if(container.kind==4) {
            itemRender.renderItemAndEffectIntoGUI(fontRendererObj,mc.getTextureManager(),new ItemStack(Items.clock),55,24);
            return;
        }
        if(container.kind==0) return;
        List<NBTTagCompound> criteria=AuxiliaryContainer.rules(s);
        List<String> entries=rows(s);
        int count=container.kind==3?criteria.size():entries.size();
        if(container.kind==1 && container.sample()!=null) {
            String name=modName(Settings.domain(container.sample()));
            fontRendererObj.drawString(fontRendererObj.trimStringToWidth(name,119),29,24,0x404040);
        }
        for(int i=0;i<Math.min(6,count);i++) {
            String caption;
            if(container.kind==3) {
                NBTTagCompound r=criteria.get(i);
                int subject=r.getInteger("Subject"), op=r.getInteger("Comparison");
                if(subject<0 || subject>=SUBJECT.length || op<0 || op>=OP.length) caption="?";
                else caption=tr("guiText.label.inspectionSubject."+SUBJECT[subject])+" "+
                    tr("guiText.label.inspectionOp."+OP[op])+" "+r.getInteger("Threshold")+
                    ((subject==0||subject==1||subject==4)?"%":"");
            } else caption=container.kind==1?modName(entries.get(i)):entries.get(i);
            fontRendererObj.drawString(fontRendererObj.trimStringToWidth(caption,122),28,(container.kind==1?48:55)+i*19,
                    enabled(s,i)?0x404080:0x777777);
        }
    }
    public void drawScreen(int mouseX,int mouseY,float partialTicks) {
        super.drawScreen(mouseX,mouseY,partialTicks);
        for(Object o:buttonList) {
            GuiButton button=(GuiButton)o;
            if(!button.visible || !button.mousePressed(mc,mouseX,mouseY)) continue;
            String label=null;
            if(button.id==1) label=tr("guiText.tooltip.clearFilter");
            if(button.id==2 || button.id==3) {
                ItemStack item=container.holder();
                NBTTagCompound target=item.getTagCompound().getCompoundTag("AuxTarget");
                String name=StatCollector.translateToLocal(target.getString("Name"));
                label=StatCollector.translateToLocalFormatted(button.id==2?"guiText.tooltip.mergeFilter":"guiText.tooltip.loadFilter",
                    name,target.getString("Position"));
            }
            if(label!=null) drawHoveringText(java.util.Arrays.asList(label.replace("\\n","\n").split("\n")),mouseX,mouseY,fontRendererObj);
        }
        if(container.kind==4 && mouseX>=guiLeft+55 && mouseX<guiLeft+71 && mouseY>=guiTop+24 && mouseY<guiTop+40) {
            drawHoveringText(java.util.Collections.singletonList(StatCollector.translateToLocalFormatted(
                    "guiText.tooltip.tunedValue",0,ModularRouters.baseTicks-1)),mouseX,mouseY,fontRendererObj);
        }
    }
    private static final class IconButton extends GuiButton {
        private static final ResourceLocation WIDGETS=new ResourceLocation(ModularRouters.ID,"textures/gui/widgets.png");
        IconButton(int id,int x,int y){super(id,x,y,16,16,"");}
        public void drawButton(net.minecraft.client.Minecraft mc,int mouseX,int mouseY) {
            if(!visible) return;
            mc.getTextureManager().bindTexture(WIDGETS);
            GL11.glColor4f(1,1,1,1); GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            boolean hover=mouseX>=xPosition && mouseY>=yPosition && mouseX<xPosition+16 && mouseY<yPosition+16;
            if(id!=120) drawTexturedModalRect(xPosition,yPosition,getHoverState(hover)*16,0,16,16);
            int u=id==120?96:(id==3?144:(id==1||id>=16?112:128));
            drawTexturedModalRect(xPosition,yPosition,u,id==120?0:16,16,16);
        }
    }

    private static String modName(String id) {
        ModContainer mod=Loader.instance().getIndexedModList().get(id);
        return mod==null?id:mod.getName();
    }
}
