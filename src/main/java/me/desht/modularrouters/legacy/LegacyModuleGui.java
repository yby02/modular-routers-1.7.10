package me.desht.modularrouters.legacy;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

class LegacyModuleGui extends RouterGuiBase {
    private static final ResourceLocation SHEET=new ResourceLocation("modularrouters","textures/gui/module.png");
    private static final int[] COLORS={0xe6ccf0,0xe6ccf0,0x7830bf,0xf0d0d0,0xf0d0d0,0xddffa3,0x95ff5d,0x19ff0b,0xc0c0ff,0x8080ff,0xe3ae1b,0xe3ae1b,0xffffc3,0xffd090,0x4fbfff,0xff0000,0xffffc3,0xf0f03c};
    private static final String[] FLAGS={"Whitelist","IgnoreMeta","MatchNBT","UseOre","Terminate"};
    private static final String[] FLAG_TIPS={"BLACKLIST","IGNORE_META","IGNORE_NBT","IGNORE_OREDICT","TERMINATE"};
    private static final int[][] FLAG_POS={{7,75},{7,93},{25,75},{25,93},{45,93}};
    private static final int[][] DIRECTION_POS={{70,18},{87,52},{87,18},{70,35},{104,35},{87,35},{104,52}};
    private final ConfigContainer config;
    private final List<NumberField> numbers=new ArrayList<NumberField>();
    private final List<HelpRegion> regions=new ArrayList<HelpRegion>();
    private int type, nextId, titleColor, tint;
    private boolean help,keepWindow;
    private GuiButton strength;

    LegacyModuleGui(ConfigContainer container) {super(container,192,198); config=container;}
    private ConfigOption option(String key) { return ConfigOption.find(config.holder(),key); }
    int state(String key) {
        if("Help".equals(key)) return help?1:0;
        ConfigOption o=option(key);
        return o==null?0:(int)o.value(config.holder());
    }
    private Control button(String key,int x,int y,int u,int v,int stride,String tip) {
        Control c=new Control(nextId++,key,x,y,u,v,stride,tip);control(c);return c;
    }
    private void info(int x,int y,int u,String tip) {
        Control c=button("",x,y,u,0,0,tip);c.flat=true;c.ignoreClick=true;
    }
    private Control itemButton(String key,int x,int y,ItemStack...items) {
        Control c=button(key,x,y,0,0,0,null); c.items=items;c.flat=true;return c;
    }
    private void number(String key,int x,int y,int w,int bx,int by,String tip) {
        numbers.add(new NumberField(key,x,y,w,bx,by,tip));
    }
    private void area(int x,int y,int w,int h,String key) { regions.add(new HelpRegion(x,y,w,h,key)); }
    public void initGui() {
        super.initGui();
        buttonList.clear();numbers.clear();regions.clear();strength=null;nextId=0;
        ItemStack module=config.holder();
        if(module==null) return;
        type=module.getItemDamage();
        Color color=new Color(type>=0 && type<COLORS.length?COLORS[type]:0xffffff);
        float[] hsv=Color.RGBtoHSB(color.getRed(),color.getGreen(),color.getBlue(),null);
        tint=RouterConfig.backgroundTint?Color.HSBtoRGB(hsv[0],hsv[1]*.7F,hsv[2]):0xffffff;
        titleColor=(Math.sqrt(.241*color.getRed()*color.getRed()+.691*color.getGreen()*color.getGreen()+.068*color.getBlue()*color.getBlue())>129 || !RouterConfig.backgroundTint)?TEXT:0xffffff;
        for(int i=0;i<FLAGS.length;i++) {
            Control toggle=button(FLAGS[i],FLAG_POS[i][0],FLAG_POS[i][1],i*32,32,16,FLAG_TIPS[i]);
            toggle.invert=(i==0||i==2||i==3);
        }
        if(option("Direction")!=null) for(int i=0;i<7;i++) {
            Control radio=button("Direction",DIRECTION_POS[i][0],DIRECTION_POS[i][1],i*32,48,16,null);
            radio.requested=i;
        }
        button("Help",175,1,192,0,16,"guiText.tooltip.mouseoverHelp").flat=true;
        if(config.isInstalled()) button("Back",2,1,96,0,0,"gui.back").flat=true;
        button("RedstoneMode",170,93,0,16,16,null);
        int off=type==14?0:10;
        info(138+off,73,112,type==14?"guiText.tooltip.fluidRegulatorTooltip":"guiText.tooltip.regulatorTooltip");
        number("RegulateAmount",156+off,75,20,152+off,72,"guiText.tooltip.regulatorTooltip");
        area(7,16,54,54,"filter");area(5,73,58,38,"filterControl");
        area(68,16,54,54,option("Direction")!=null?"direction":"noDirection");
        area(77,74,36,36,"augments");
        specialControls();refreshVisibility();
    }
    private void specialControls() {
        switch(type) {
            case 1:
                String[] values={"Speed","Pitch","Yaw"};
                for(int i=0;i<3;i++) {
                    String tip="guiText.tooltip.flinger."+values[i].toLowerCase(java.util.Locale.ROOT);
                    info(130,15+18*i,48+i*16,tip);
                    number(values[i],152,19+18*i,35,148,16+18*i,tip);
                    area(128,13+i*18,59,19,"flinger."+values[i].toLowerCase(java.util.Locale.ROOT));
                }
                break;
            case 2:
                itemButton("XPFluidType",170,28,xpIcons());
                button("AutoEject",167,48,112,16,80,null);
                area(125,24,63,22,"xpVacuum");area(125,46,63,20,"xpVacuum.eject");break;
            case 11:
                info(173,70,128,"guiText.tooltip.extruder2.template");
                area(128,16,54,54,"extruder2.template");break;
            case 12:
                itemButton("",132,15,new ItemStack(Items.redstone)).tipText="guiText.tooltip.detectorTooltip";
                number("SignalLevel",152,19,20,148,16,"guiText.tooltip.detectorTooltip");
                strength=new GuiButton(nextId++,guiLeft+138,guiTop+33,40,20,"");
                buttonList.add(strength);
                area(129,14,44,18,"detector.signalLevel");area(135,31,46,24,"detector.weakStrong");break;
            case 13:
                itemButton("Section",169,32,sectionIcons());
                button("Operation",148,32,160,16,16,null);
                area(127,29,61,22,"player.control");break;
            case 14:
                itemButton("",130,19,new ItemStack(Items.bucket)).tipText="guiText.tooltip.fluidTransferTooltip";
                number("MaxTransfer",152,23,34,146,20,"guiText.tooltip.fluidTransferTooltip");
                button("FluidDir",148,44,160,16,16,null);
                button("ForceEmpty",168,69,112,16,80,null);
                area(128,17,56,19,"fluid.maxTransfer");area(126,42,60,20,"fluid.direction");area(128,67,58,20,"fluid.forceEmpty");break;
            case 16:
                itemButton("ActionType",167,20,new ItemStack(Blocks.dispenser),new ItemStack(Items.bow),new ItemStack(Items.skull,1,3));
                button("Sneaking",167,40,112,16,80,null);
                button("LookDirection",167,60,144,0,16,null);
                area(130,18,54,20,"activator.action");area(130,39,54,18,"activator.sneak");area(130,59,54,18,"activator.look");break;
            case 17:
                Control tip=button("",130,23,176,16,0,"guiText.tooltip.distributor.strategy");tip.flat=true;tip.ignoreClick=true;
                button("DistStrategy",147,23,160,32,16,null);
                area(128,21,38,21,"distributor.strategy");break;
            default:break;
        }
    }
    private ItemStack[] sectionIcons() {
        ConfigOption section=option("Section");
        List<ItemStack> stacks=new ArrayList<ItemStack>();
        stacks.add(new ItemStack(Blocks.chest)); stacks.add(new ItemStack(Items.diamond_chestplate));stacks.add(new ItemStack(Blocks.ender_chest));
        if(section!=null && section.max>2) stacks.add(new ItemStack(Items.iron_sword));
        return stacks.toArray(new ItemStack[stacks.size()]);
    }
    private ItemStack[] xpIcons() {
        return new ItemStack[]{new ItemStack(Items.experience_bottle),new ItemStack(Items.emerald),fluidIcon("xpjuice"),fluidIcon("experience"),fluidIcon("essence")};
    }
    private ItemStack fluidIcon(String name) {
        net.minecraftforge.fluids.Fluid f=net.minecraftforge.fluids.FluidRegistry.getFluid(name);
        if(f!=null) for(net.minecraftforge.fluids.FluidContainerRegistry.FluidContainerData d:net.minecraftforge.fluids.FluidContainerRegistry.getRegisteredFluidContainerData()) {
            if(d.fluid.getFluid()==f) return d.filledContainer;
        }
        return new ItemStack(Items.bucket);
    }
    private boolean show(String key) {
        if(key.equals("RedstoneMode") || key.equals("RegulateAmount") || key.equals("XPFluidType")) return option(key)!=null;
        if(key.equals("AutoEject")) return option(key)!=null && state("XPFluidType")>=2;
        if(key.equals("ForceEmpty")) return state("FluidDir")==1;
        if(key.equals("LookDirection")) return state("ActionType")!=2;
        return true;
    }
    private void refreshVisibility() {
        for(Object b:buttonList) if(b instanceof Control) {
            Control c=(Control)b;
            c.visible=c.u==112 && c.v==0 && c.ignoreClick ? show("RegulateAmount") : show(c.key);
        }
        for(NumberField f:numbers) {f.visible=show(f.key);f.box.setVisible(f.visible);}
        if(strength!=null) strength.displayString=tr("itemText.misc.strongSignal."+(state("StrongSignal")!=0));
    }
    private void set(String key,float value) {
        ItemStack s=config.holder();
        ConfigOption opt=option(key);
        if(opt==null || !opt.set(s,value)) return;
        for(int i=0;i<ConfigOption.MODULE_KEYS.length;i++) if(key.equals(ConfigOption.MODULE_KEYS[i])) {
            FilterText.CHANNEL.sendToServer(new ModuleSettingPacket(inventorySlots.windowId,i,value));break;
        }
        refreshVisibility();
    }
    protected void actionPerformed(GuiButton b) {
        if(b==strength) {set("StrongSignal",1-state("StrongSignal"));return;}
        super.actionPerformed(b);
    }
    void pressed(Control b) {
        if(b.ignoreClick || b.key.isEmpty()) return;
        if(b.key.equals("Back")) {packet(100);return;}
        if(b.key.equals("Help")) {
            if(backwards()) {keepWindow=true;ClientGuide.open(config.holder(),this);}
            else help=!help;
            return;
        }
        ConfigOption o=option(b.key);
        if(o==null) return;
        int old=state(b.key);
        int v=b.requested>=0?b.requested:(old+(backwards()?-1:1)+o.max+1)%(o.max+1);
        set(b.key,v);
    }
    String description(Control c) {
        if(c.tipText!=null) return tr(c.tipText);
        for(int i=0;i<FLAGS.length;i++) if(c.key.equals(FLAGS[i])) {
            boolean flag=(state(c.key)!=0)^c.invert;
            return tr("guiText.tooltip."+FLAG_TIPS[i]+"."+(flag?"2":"1"));
        }
        if(c.key.equals("Direction")) {
            if(c.requested==0 && (type==2 || type==12)) return tr("guiText.tooltip.allDirections");
            return tr("guiText.tooltip."+new String[]{"NONE","DOWN","UP","LEFT","RIGHT","FRONT","BACK"}[c.requested]);
        }
        if(c.key.equals("Section")) return tr("guiText.label.playerSect."+new String[]{"MAIN","ARMOR","ENDER","OFFHAND"}[Math.max(0,Math.min(3,state(c.key)))]);
        if(c.key.equals("Operation")) return tr("guiText.label.playerOp."+(state(c.key)==0?"EXTRACT":"INSERT"));
        if(c.key.equals("DistStrategy")) return tr("itemText.distributor.strategy."+new String[]{"ROUND_ROBIN","RANDOM","NEAREST_FIRST","FURTHEST_FIRST"}[Math.max(0,Math.min(3,state(c.key)))]);
        if(c.key.equals("LookDirection")) return tr("itemText.activator.direction."+new String[]{"LEVEL","ABOVE","BELOW"}[Math.max(0,Math.min(2,state(c.key)))]);
        if(c.key.equals("ActionType")) return tr("itemText.activator.action."+new String[]{"ACTIVATE_BLOCK","USE_ITEM","USE_ITEM_ON_ENTITY"}[Math.max(0,Math.min(2,state(c.key)))]);
        if(c.key.equals("Help")) return tr("guiText.tooltip.mouseOverHelp."+help);
        if(c.key.equals("ForceEmpty")) return tr("guiText.tooltip.fluidForceEmpty."+(state(c.key)!=0));
        if(c.tip!=null && c.tip.startsWith("guiText.tooltip.flinger.")) {
            String key=c.tip.endsWith("speed")?"Speed":c.tip.endsWith("pitch")?"Pitch":"Yaw";
            ConfigOption opt=option(key); return tr(c.tip,opt.min/10.0,opt.max/10.0);
        }
        if(c.tip!=null) return tr(c.tip);
        ConfigOption o=option(c.key);
        return o==null?null:o.label(config.holder());
    }
    String region(int x,int y) {
        if(!help)return null;
        for(HelpRegion h:regions) if(h.contains(x,y)) {
            if(h.key.startsWith("xpVacuum") && !show("XPFluidType") || h.key.endsWith(".eject") && !show("AutoEject")
                || h.key.equals("fluid.forceEmpty") && !show("ForceEmpty") || h.key.equals("activator.look") && !show("LookDirection")) continue;
            return tr("guiText.popup."+h.key);
        }
        return null;
    }
    boolean drawRegionHelp(int mx,int my,String text) {
        for(HelpRegion h:regions) if(h.contains(mx-guiLeft,my-guiTop)) {
            List<String> wrapped=lines(text);
            int widest=0;
            for(String line:wrapped) widest=Math.max(widest,fontRendererObj.getStringWidth(line));
            int x=guiLeft+h.x, y=guiTop+h.y, w=widest+8, height=wrapped.size()*fontRendererObj.FONT_HEIGHT+8;
            int bx=h.x<xSize/2?x+h.w+10:x-w-10;
            int by=y+(h.h-height)/2;
            GL11.glPushMatrix();GL11.glTranslatef(0,0,300);GL11.glDisable(GL11.GL_DEPTH_TEST);
            helpBox(x,y,h.w,h.h,0x6040ffff);helpBox(bx,by,w,height,0xe0202020);
            for(String line:wrapped) {
                fontRendererObj.drawString(line,bx+4,by+4,0xffe0e0e0);by+=fontRendererObj.FONT_HEIGHT;
            }
            GL11.glEnable(GL11.GL_DEPTH_TEST);GL11.glPopMatrix();
            return true;
        }
        return false;
    }
    private void helpBox(int x,int y,int w,int h,int color) {
        drawRect(x,y,x+w,y+h,color);int border=0xc0000000;
        drawRect(x,y,x+w,y+1,border);drawRect(x,y+h,x+w,y+h+1,border);
        drawRect(x,y,x+1,y+h,border);drawRect(x+w,y,x+w+1,y+h+1,border);
    }
    protected void drawGuiContainerForegroundLayer(int mx,int my) {
        ItemStack stack=config.holder(); if(stack==null) return;
        centered(stack.getDisplayName()+(config.isInstalled()?tr("guiText.label.installed"):""),5,titleColor);
        if(type==2 && show("XPFluidType")) {
            fontRendererObj.drawString(tr("guiText.label.xpVacuum"),127,32,0xffffff);
            if(show("AutoEject")) fontRendererObj.drawString(tr("guiText.label.xpVacuum.eject"),127,52,0xffffff);
        }
        if(type==14) {
            if(show("RegulateAmount")) fontRendererObj.drawString("%",179,77,TEXT);
            if(show("ForceEmpty")) {
                String txt=tr("guiText.label.fluidForceEmpty");
                fontRendererObj.drawString(txt,165-fontRendererObj.getStringWidth(txt),73,0x202040);
            }
        }
        if(type==16) {
            fontRendererObj.drawString(tr("guiText.tooltip.activator.action"),132,23,TEXT);
            fontRendererObj.drawString(tr("guiText.tooltip.activator.sneak"),132,43,TEXT);
            if(show("LookDirection")) fontRendererObj.drawString(tr("guiText.tooltip.activator.lookDirection"),132,63,TEXT);
        }
    }
    private void framed(int x,int y) {drawTexturedModalRect(guiLeft+x,guiTop+y,0,226,18,18);}
    protected void drawGuiContainerBackgroundLayer(float ticks,int mx,int my) {
        refreshVisibility();
        mc.getTextureManager().bindTexture(SHEET);
        GL11.glColor4f(((tint>>16)&255)/255F,((tint>>8)&255)/255F,(tint&255)/255F,1);
        drawTexturedModalRect(guiLeft,guiTop,0,0,xSize,ySize);
        if(option("Direction")==null) drawTexturedModalRect(guiLeft+69,guiTop+17,204,0,52,52);
        if(type==11) drawTexturedModalRect(guiLeft+128,guiTop+16,202,52,54,54);
        if(type==2 && show("XPFluidType")) framed(168,26);
        if(type==13) framed(167,31);
        if(type==16) framed(165,19);
        for(NumberField f:numbers) if(f.visible) {
            drawTexturedModalRect(guiLeft+f.bx,guiTop+f.by,0,f.w<=20?198:212,f.w<=20?21:35,14);
        }
        GL11.glColor4f(1,1,1,1);
        if(type==13 || type==14) item(new ItemStack(ModularRouters.router),guiLeft+128,guiTop+(type==13?32:44));
        if(type==14) item(new ItemStack(Items.water_bucket),guiLeft+168,guiTop+44);
        for(NumberField f:numbers) if(f.visible) f.box.drawTextBox();
    }
    public void updateScreen() {
        super.updateScreen();
        for(NumberField f:numbers) {f.box.updateCursorCounter(); if(!f.box.isFocused()) f.sync();}
    }
    private boolean filter(int mx,int my) {
        int slot=slotAt(mx,my);
        if(slot<0 || slot>=config.samples) return false;
        ItemStack s=config.filterAt(slot);
        if(s==null || s.getItem()!=ModularRouters.filter) return false;
        packet(101+slot);return true;
    }
    protected void mouseClicked(int mx,int my,int button) {
        if(button==2 && filter(mx,my)) return;
        boolean focused=false;
        for(NumberField f:numbers) if(f.visible) {
            f.box.mouseClicked(mx,my,button);
            if(f.box.isFocused()) focused=true;
        }
        if(!focused) super.mouseClicked(mx,my,button);
    }
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel=Mouse.getEventDWheel();
        if(wheel==0) return;
        int mx=Mouse.getEventX()*width/mc.displayWidth, my=height-Mouse.getEventY()*height/mc.displayHeight-1;
        for(NumberField f:numbers) if(f.visible && f.contains(mx,my)) {f.adjust(wheel>0?1:-1);break;}
    }
    protected void keyTyped(char ch,int key) {
        for(int i=0;i<numbers.size();i++) {
            NumberField f=numbers.get(i);
            if(!f.visible || !f.box.isFocused()) continue;
            if(key==Keyboard.KEY_TAB) {
                f.box.setFocused(false);
                for(int j=1;j<=numbers.size();j++) {
                    NumberField next=numbers.get((i+j)%numbers.size());
                    if(next.visible) { next.box.setFocused(true);break; }
                }
            } else if(key==Keyboard.KEY_RETURN || key==Keyboard.KEY_NUMPADENTER) f.box.setFocused(false);
            else if(key==Keyboard.KEY_UP || key==Keyboard.KEY_DOWN) f.adjust(key==Keyboard.KEY_UP?1:-1);
            else if(key!=Keyboard.KEY_ESCAPE) {
                if(f.box.textboxKeyTyped(ch,key)) f.commit();return;
            } else {f.box.setFocused(false);f.sync();}
            if(key!=Keyboard.KEY_ESCAPE) return;
        }
        if(configKey(ch) && filter(mouseX,mouseY)) return;
        if(config.isInstalled() && (key==Keyboard.KEY_ESCAPE || key==mc.gameSettings.keyBindInventory.getKeyCode())) {packet(100);return;}
        super.keyTyped(ch,key);
    }
    public void onGuiClosed() {
        if(keepWindow) {keepWindow=false;return;}
        super.onGuiClosed();
    }
    private final class NumberField {
        final String key,tip; final int x,y,w,bx,by; final GuiTextField box; boolean visible;
        NumberField(String key,int x,int y,int w,int bx,int by,String tip) {
            this.key=key; this.x=x;this.y=y;this.w=w;this.bx=bx;this.by=by;this.tip=tip;
            box=new GuiTextField(fontRendererObj,guiLeft+x,guiTop+y,w,12);
            box.setMaxStringLength(10);box.setEnableBackgroundDrawing(false);box.setTextColor(0xffffff);sync();
        }
        boolean contains(int mx,int my) {return mx>=guiLeft+bx && mx<guiLeft+bx+w+2 && my>=guiTop+by && my<guiTop+by+14;}
        void sync() {
            ConfigOption o=option(key);if(o==null)return;
            float v=o.value(config.holder());
            String text=v==(int)v?String.valueOf((int)v):new java.math.BigDecimal(Float.toString(v)).stripTrailingZeros().toPlainString();
            if(!text.equals(box.getText())) box.setText(text);
        }
        void commit() {
            try {set(key,Float.parseFloat(box.getText()));} catch(NumberFormatException e) { /* Incomplete edit. */ }
        }
        void adjust(int sign) {
            ConfigOption o=option(key);if(o==null)return;
            float step=key.equals("Speed")?.1F:key.equals("MaxTransfer")?100:1;
            if(backwards()) step*=10;
            else if(isCtrlKeyDown()) step=key.equals("MaxTransfer")?10:key.equals("Speed")?.01F:1;
            float div=o.kind==ConfigOption.Kind.DECIMAL?10:1;
            float next=Math.max(o.min/div,Math.min(o.max/div,o.value(config.holder())+sign*step));
            set(key,Math.round(next*100F)/100F);sync();
        }
    }
    private static final class HelpRegion {
        final int x,y,w,h; final String key;
        HelpRegion(int x,int y,int w,int h,String key){this.x=x;this.y=y;this.w=w;this.h=h;this.key=key;}
        boolean contains(int px,int py){return px>=x && px<x+w && py>=y && py<y+h;}
    }
}
