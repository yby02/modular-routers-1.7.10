package me.desht.modularrouters.probe;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import me.desht.modularrouters.legacy.RouterTile;

/** All GUI actions below travel through a real integrated client and server. */
@Mod(modid="routerguiprobe",name="Router GUI regression",version="2",dependencies="required-after:modularrouters")
public final class GuiProbe {
    private enum Stage { MENU, WORLD, EQUIP, AIM, OPEN, CHECK, CLOSED, ROUTER, INSTALLED, NESTED, RETURN_MODULE, RETURN_ROUTER, GUIDE, FROM_GUIDE, TOOLTIP, DONE }
    private final boolean tooltipOnly=Boolean.getBoolean("router.gui.tooltipOnly");
    private final boolean visualsOnly=tooltipOnly || Boolean.getBoolean("router.gui.visualsOnly");
    private boolean capturePending,captureDone;
    private Stage stage=Stage.MENU;
    private final List<String> results=new ArrayList<String>();
    private long started=System.currentTimeMillis();
    private int step,ticks;
    private volatile int need=-1,ready=-2,rx,ry,rz;
    private volatile boolean setup,serverWhitelist;
    private volatile int serverFlow,serverAmount,serverDirection;
    private volatile String serverScreen="",failure;

    @Mod.EventHandler public void init(FMLInitializationEvent event) { FMLCommonHandler.instance().bus().register(this); }
    private static Item item(String name){return GameRegistry.findItem("modularrouters",name);}
    private static ItemStack variant(String name,int meta){return new ItemStack(item(name),1,meta);}
    private static void put(NBTTagCompound data,String key,int index,ItemStack value) {
        NBTTagList list=data.getTagList(key,10); NBTTagCompound n=new NBTTagCompound();value.writeToNBT(n);n.setByte("Slot",(byte)index);
        list.appendTag(n);data.setTag(key,list);
    }
    private static ItemStack module(int meta) {
        ItemStack stack=variant("module",meta);
        if(meta==0) stack.stackSize=3;
        stack.setTagCompound(new NBTTagCompound());
        if(meta==2) put(stack.getTagCompound(),"Augments",0,variant("augment",7));
        if(meta==3) put(stack.getTagCompound(),"Augments",0,variant("augment",4));
        return stack;
    }
    private static ItemStack choice(int n) {return n<18?module(n):n<22?variant("filter",n-18):variant("upgrade",4);}
    @SubscribeEvent public void serverTick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || need<0) return;
        MinecraftServer server=MinecraftServer.getServer(); if(server==null || server.getConfigurationManager().playerEntityList.isEmpty())return;
        EntityPlayerMP p=(EntityPlayerMP)server.getConfigurationManager().playerEntityList.get(0);
        try {
            if(!setup) {if(!visualsOnly) AuxiliaryChecks.run(p); if(visualsOnly) checkTemplate(p); setup=true;}
            int request=need;
            if(request!=ready && p.openContainer==p.inventoryContainer) {
                if(request<23) {
                    p.inventory.setInventorySlotContents(0,choice(request));p.inventory.markDirty();p.inventoryContainer.detectAndSendChanges();
                } else {
                    rx=(int)Math.floor(p.posX)+1; ry=(int)Math.floor(p.posY); rz=(int)Math.floor(p.posZ);
                    Block block=GameRegistry.findBlock("modularrouters","item_router");
                    if(!p.worldObj.setBlock(rx,ry,rz,block)) throw new AssertionError("Unable to place fixture router");
                    RouterTile tile=(RouterTile)p.worldObj.getTileEntity(rx,ry,rz);
                    ItemStack installed=module(14);put(installed.getTagCompound(),"Filter",0,variant("filter",2));tile.setInternal(1,installed);
                    p.inventory.setInventorySlotContents(0,null);p.inventoryContainer.detectAndSendChanges();
                }
                ready=request;
            }
            ItemStack held=p.getHeldItem();
            NBTTagCompound tag=held==null || !held.hasTagCompound()?new NBTTagCompound():held.getTagCompound();
            serverWhitelist=tag.getBoolean("Whitelist");serverFlow=tag.getInteger("FluidDir");
            serverAmount=tag.getInteger("MaxTransfer");serverDirection=tag.getInteger("Direction");
            serverScreen=p.openContainer.getClass().getSimpleName();
        }catch(Throwable t){ t.printStackTrace();failure="server "+t; }
    }
    private static void checkTemplate(EntityPlayerMP p) {
        int selected=p.inventory.currentItem;
        ItemStack held=p.inventory.getStackInSlot(selected),initialCursor=p.inventory.getItemStack();
        ItemStack bridge=module(11), sticks=new ItemStack(net.minecraft.init.Items.stick,7), dirt=new ItemStack(net.minecraft.init.Blocks.dirt,4);
        try {
            p.inventory.setInventorySlotContents(selected,bridge);
            Container c=(Container)new me.desht.modularrouters.legacy.GuiHandler().getServerGuiElement(1,p,p.worldObj,selected,0,0);
            p.inventory.setItemStack(sticks);
            c.slotClick(13,0,0,p); templateCount(c,sticks,7);
            c.slotClick(13,1,0,p); templateCount(c,sticks,8);
            c.slotClick(13,0,0,p); templateCount(c,sticks,7);
            p.inventory.setItemStack(null);
            c.slotClick(13,1,0,p); templateCount(c,sticks,8);
            c.slotClick(13,0,0,p); templateCount(c,sticks,7);
            p.inventory.setItemStack(dirt);
            c.slotClick(13,1,0,p); templateCount(c,dirt,1);
            c.slotClick(13,0,0,p); require(c.getSlot(13).getStack()==null,"template must clear at zero");
            c.slotClick(13,0,0,p); templateCount(c,dirt,4);
            c.slotClick(13,0,1,p); require(c.getSlot(13).getStack()==null,"shift must clear template");
            require(bridge.getTagCompound().getTagList("Template",10).tagCount()==0,"clear must persist");
            require(sticks.stackSize==7 && dirt.stackSize==4 && p.inventory.getItemStack()==dirt,"ghost template consumed or replaced cursor");
            System.out.println("[RouterGUI] PASS non-block template spacer; same material and empty cursor +/-; shift clear; cursor preserved");
        } finally {p.inventory.setInventorySlotContents(selected,held);p.inventory.setItemStack(initialCursor);}
    }
    private static void templateCount(Container c,ItemStack expected,int count) {
        ItemStack s=c.getSlot(13).getStack(); require(s!=null && s.isItemEqual(expected) && s.stackSize==count,"template expected "+count+" "+expected+", got "+s);
    }
    private void go(Stage next) { stage=next;ticks=0;started=System.currentTimeMillis(); }
    private static boolean screen(Minecraft mc,String suffix){return mc.currentScreen!=null && mc.currentScreen.getClass().getName().endsWith(suffix);}
    private static void require(boolean value,String message){if(!value) throw new AssertionError(message);}
    private static Method guiMethod(String mcp,String srg,Class<?>... types) throws Exception {
        for(String name:new String[]{mcp,srg}) try {Method method=GuiScreen.class.getDeclaredMethod(name,types);method.setAccessible(true);return method;} catch(NoSuchMethodException ignored) {}
        throw new NoSuchMethodException(srg);
    }
    private static void click(GuiScreen s,int w,int h,int x,int y,int btn) throws Exception {
        guiMethod("mouseClicked","func_73864_a",int.class,int.class,int.class).invoke(s,(s.width-w)/2+x,(s.height-h)/2+y,btn);
        guiMethod("mouseMovedOrUp","func_146286_b",int.class,int.class,int.class).invoke(s,(s.width-w)/2+x,(s.height-h)/2+y,btn);
    }
    private static void key(GuiScreen s,char c,int k) throws Exception {guiMethod("keyTyped","func_73869_a",char.class,int.class).invoke(s,c,k);}
    private void capture(Minecraft mc,String name) {
        ScreenShotHelper.saveScreenshot(mc.mcDataDir,name,mc.displayWidth,mc.displayHeight,mc.getFramebuffer());
        require(new File(mc.mcDataDir,"screenshots/"+name).isFile(),"Missing screenshot "+name);
    }
    // Feed a Shift modifier to LWJGL in this isolated client's own input buffer.
    // The same GuiScreen hit test and control handler as a physical Shift+click dispatch the action.
    private static void shiftClick(GuiScreen s,int x,int y) throws Exception {
        java.lang.reflect.Field field=Keyboard.class.getDeclaredField("keyDownBuffer");
        field.setAccessible(true);
        java.nio.ByteBuffer keys=(java.nio.ByteBuffer)field.get(null);
        byte before=keys.get(Keyboard.KEY_LSHIFT);
        try {keys.put(Keyboard.KEY_LSHIFT,(byte)1);click(s,192,198,x,y,0);}
        finally {keys.put(Keyboard.KEY_LSHIFT,before);}
    }
    private int frames,stableFrames,oldMouseX,oldMouseY;
    private boolean usage;
    private String hoverDetails="";
    private byte originalCtrl;
    private static java.nio.ByteBuffer physicalKeys() throws Exception {
        java.lang.reflect.Field f=Keyboard.class.getDeclaredField("keyDownBuffer");f.setAccessible(true);
        return (java.nio.ByteBuffer)f.get(null);
    }
    private static int guiOffset(GuiContainer screen,String mcp,String srg) throws Exception {
        for(String n:new String[]{mcp,srg}) try {
            java.lang.reflect.Field f=GuiContainer.class.getDeclaredField(n);f.setAccessible(true);return f.getInt(screen);
        }catch(NoSuchFieldException ignored){}
        throw new NoSuchFieldException(srg);
    }
    private void startTooltip(Minecraft mc) {
        mc.displayGuiScreen(new net.minecraft.client.gui.inventory.GuiInventory(mc.thePlayer));
        frames=0; stableFrames=0; usage=false; capturePending=true; captureDone=false; go(Stage.TOOLTIP);
    }
    @SubscribeEvent public void render(TickEvent.RenderTickEvent e) {
        if(!capturePending)return;
        Minecraft mc=Minecraft.getMinecraft();
        if(!(mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiInventory))return;
        try {
            GuiContainer gui=(GuiContainer)mc.currentScreen;
            Slot hotbar=null;
            for(Object obj:gui.inventorySlots.inventorySlots) {
                Slot slot=(Slot)obj;
                if(slot.inventory==mc.thePlayer.inventory && slot.getSlotIndex()==0) {hotbar=slot;break;}
            }
            require(hotbar!=null && hotbar.getHasStack(),"Missing hotbar item for client tooltip");
            boolean nei=cpw.mods.fml.common.Loader.isModLoaded("NotEnoughItems");
            int left=guiOffset(gui,"guiLeft","field_147003_i"),top=guiOffset(gui,"guiTop","field_147009_r");
            if(e.phase==TickEvent.Phase.START) {
                if(frames==0) {
                    oldMouseX=Mouse.getX();oldMouseY=Mouse.getY();originalCtrl=physicalKeys().get(Keyboard.KEY_LCONTROL);
                }
                physicalKeys().put(Keyboard.KEY_LCONTROL,usage?(byte)1:(byte)0);
                if(frames<5) return; // Give inventory effects and NEI's centering hooks time to run.
                int centered=(gui.width-176)/2, y=top+hotbar.yDisplayPosition+8;
                // Modded inventories may draw centered and move the potion panel even when
                // InventoryEffectRenderer originally initialized guiLeft with a 60 pixel shift.
                for(int origin:new int[]{centered,left}) {
                    int x=origin+hotbar.xDisplayPosition+8;
                    Mouse.setCursorPosition((x*mc.displayWidth+gui.width/2)/gui.width,
                            mc.displayHeight-1-(y*mc.displayHeight+gui.height/2)/gui.height);
                    if(!nei || hoverMatches(gui,hotbar)) break;
                }
                return;
            }
            frames++;
            if(frames<=5)return;
            boolean hit=!nei || hoverMatches(gui,hotbar);
            stableFrames=hit ? stableFrames+1 : 0;
            if(stableFrames<5) {
                if(frames>55) {
                    throw new AssertionError("Hover did not stabilize: "+hoverDetails+" left="+left+" top="+top+" gui="+gui.width+"x"+gui.height
                        +" display="+mc.displayWidth+"x"+mc.displayHeight+" hotbar="+hotbar.xDisplayPosition+","+hotbar.yDisplayPosition);
                }
                return;
            }
            List<?> description=hotbar.getStack().getTooltip(mc.thePlayer,false);
            require(description.size()>1,"Runtime tooltip lacks detail: "+description);
            capture(mc,step==14?(usage?"fluid-item-usage.png":"fluid-item-tooltip.png"):"module-item-tooltip.png");
            results.add("PASS "+hotbar.getStack().getDisplayName()+" Ctrl="+usage+" "+hoverDetails+" "+description);
            if(step==14 && !usage) { usage=true;stableFrames=0; }
            else {
                physicalKeys().put(Keyboard.KEY_LCONTROL,originalCtrl);
                Mouse.setCursorPosition(oldMouseX,oldMouseY);
                capturePending=false;captureDone=true;
            }
        }catch(Throwable t){
            t.printStackTrace();failure="tooltip render "+t;capturePending=false;
            try {physicalKeys().put(Keyboard.KEY_LCONTROL,originalCtrl);Mouse.setCursorPosition(oldMouseX,oldMouseY);}catch(Exception ignored){}
        }
    }
    private boolean hoverMatches(GuiContainer gui,Slot expected) throws Exception {
        Class<?> manager=Class.forName("codechicken.nei.guihook.GuiContainerManager");
        ItemStack stack=(ItemStack)manager.getMethod("getStackMouseOver",GuiContainer.class).invoke(null,gui);
        Slot slot=(Slot)manager.getMethod("getSlotMouseOver",GuiContainer.class).invoke(null,gui);
        Object point=Class.forName("codechicken.lib.gui.GuiDraw").getMethod("getMousePosition").invoke(null);
        hoverDetails="NEI="+point+" raw="+Mouse.getX()+","+Mouse.getY()+" slot="+(slot==null?"none":slot.slotNumber)+" item="+stack;
        return slot==expected && stack!=null && stack.isItemEqual(expected.getStack());
    }
    private void layout(Minecraft mc) throws Exception {
        Container c=((GuiContainer)mc.currentScreen).inventorySlots;
        require(c.getSlot(0).xDisplayPosition==8 && c.getSlot(0).yDisplayPosition==17,"3x3 origin");
        require(c.getSlot(8).xDisplayPosition==44 && c.getSlot(8).yDisplayPosition==53,"3x3 corner");
        require(c.getSlot(9).xDisplayPosition==78 && c.getSlot(12).yDisplayPosition==93,"2x2 augment inventory");
        int firstPlayer=step==11?22:13;
        require(c.getSlot(firstPlayer).xDisplayPosition==16 && c.getSlot(firstPlayer).yDisplayPosition==116,"Player inventory origin");
        if(step==11) require(c.getSlot(21).xDisplayPosition==165 && c.getSlot(21).yDisplayPosition==53,"Template inventory");
        if(step==0) require(!c.getSlot(9).isItemValid(variant("augment",4)),"Stacked module must reject physical augments");
        if(step==14) {
            click(mc.currentScreen,192,198,156,50,0);
            click(mc.currentScreen,192,198,158,25,0);
            key(mc.currentScreen,(char)1,Keyboard.KEY_A);
            key(mc.currentScreen,'7',Keyboard.KEY_7);key(mc.currentScreen,'5',Keyboard.KEY_5);key(mc.currentScreen,'0',Keyboard.KEY_0);
            key(mc.currentScreen,'\r',Keyboard.KEY_RETURN);
        }
        if(step==0) click(mc.currentScreen,192,198,95,60,0);
        click(mc.currentScreen,192,198,14,82,0);
    }
    @SubscribeEvent public void clientTick(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || stage==Stage.DONE)return;
        Minecraft mc=Minecraft.getMinecraft();ticks++;
        try {
            if(failure!=null)throw new AssertionError(failure);
            if(System.currentTimeMillis()-started>75000L)throw new AssertionError("timeout "+stage+" step="+step+" client="+(mc.currentScreen==null?"none":mc.currentScreen.getClass().getSimpleName())+" server="+serverScreen+" amount="+serverAmount);
            switch(stage) {
                case MENU:
                    if(!(mc.currentScreen instanceof GuiMainMenu))return;
                    go(Stage.WORLD);mc.gameSettings.pauseOnLostFocus=false;mc.gameSettings.renderDistanceChunks=3;
                    mc.launchIntegratedServer("RouterGuiTest","RouterGuiTest",new WorldSettings(1710L,WorldSettings.GameType.SURVIVAL,false,false,WorldType.FLAT)); break;
                case WORLD:
                    if(mc.thePlayer==null || mc.theWorld==null || ticks<100)return;
                    if(mc.currentScreen!=null)mc.thePlayer.closeScreen();
                    need=0;go(Stage.EQUIP);break;
                case EQUIP:
                    if(ready!=step || ticks<6)return;
                    if(mc.currentScreen!=null) {mc.thePlayer.closeScreen();return;}
                    if(step==23) {
                        if(!(mc.theWorld.getTileEntity(rx,ry,rz) instanceof RouterTile) || mc.thePlayer.getHeldItem()!=null)return;
                        mc.playerController.onPlayerRightClick(mc.thePlayer,mc.theWorld,null,rx,ry,rz,1,Vec3.createVectorHelper(rx+.5,ry+1,rz+.5));
                        go(Stage.ROUTER);return;
                    }
                    mc.thePlayer.inventory.currentItem=0;mc.thePlayer.rotationPitch=-90;
                    if(mc.thePlayer.getHeldItem()==null || !mc.thePlayer.getHeldItem().isItemEqual(choice(step)))return;
                    if(tooltipOnly) startTooltip(mc); else go(Stage.AIM);break;
                case AIM:
                    if(mc.currentScreen!=null){go(Stage.EQUIP);return;}
                    mc.thePlayer.rotationPitch=-90;
                    if(ticks<5 || mc.objectMouseOver!=null && mc.objectMouseOver.typeOfHit!=MovingObjectPosition.MovingObjectType.MISS)return;
                    KeyBinding.onTick(mc.gameSettings.keyBindUseItem.getKeyCode());go(Stage.OPEN);break;
                case OPEN:
                    if(ticks<7 || !screen(mc,step<18?"$ModuleScreen":".SpecialItemGui") || !serverScreen.equals(step<18?"ConfigContainer":"AuxiliaryContainer"))return;
                    if(step<18) {
                        List<?> tips=mc.thePlayer.getHeldItem().getTooltip(mc.thePlayer,false);
                        require(tips.size()>1,"Missing module tooltip "+step);
                        for(Object line:tips) require(!line.toString().contains("Format error:") && !line.toString().matches(".*(?:itemText|guiText)\\.[A-Za-z]+.*"),"Untranslated module tooltip "+line);
                        if(step==14) {
                            require(mc.thePlayer.getHeldItem().getTagCompound().getTagList("Augments",10).tagCount()==0, "Factory fluid module must have no augments");
                            require(!mc.thePlayer.getHeldItem().getTagCompound().hasKey("MaxTransfer") && !mc.thePlayer.getHeldItem().getTagCompound().hasKey("FluidDir"),"Default flow and transfer");
                            capture(mc,"fluid-module-default.png");
                        }
                        if(!visualsOnly) layout(mc);
                    } else if(step==20) capture(mc,"regex-filter.png");
                    go(Stage.CHECK);break;
                case CHECK:
                    if(ticks<8 || !visualsOnly && (step<18 && !serverWhitelist || step==0 && serverDirection!=1 || step==14 && (serverAmount!=750 || serverFlow!=1)))return;
                    if(step==14)capture(mc,"fluid-module.png");
                    results.add("PASS "+step+" "+mc.thePlayer.getHeldItem().getDisplayName()+" "+serverScreen);
                    if(step==14) {shiftClick(mc.currentScreen,183,9);go(Stage.GUIDE);break;}
                    key(mc.currentScreen,(char)0,Keyboard.KEY_ESCAPE);go(Stage.CLOSED);break;
                case GUIDE:
                    if(ticks<8 || !screen(mc,".ClientGuide") || !serverScreen.equals("ConfigContainer"))return;
                    capture(mc,"fluid-guide.png");
                    click(mc.currentScreen,192,192,12,9,0);
                    for(char query:mc.thePlayer.getHeldItem().getDisplayName().toCharArray()) key(mc.currentScreen,query,0);
                    click(mc.currentScreen,192,192,58,32,0);
                    key(mc.currentScreen,(char)0,Keyboard.KEY_RIGHT);
                    java.lang.reflect.Field recipes=mc.currentScreen.getClass().getDeclaredField("recipes");
                    recipes.setAccessible(true);
                    require(!((List<?>)recipes.get(mc.currentScreen)).isEmpty(),"Guide search result missing manufacturing recipe");
                    mc.currentScreen.drawScreen(mc.currentScreen.width/2,mc.currentScreen.height/2,0);
                    results.add("PASS Guide search, entry selection and crafting page");
                    key(mc.currentScreen,(char)0,Keyboard.KEY_ESCAPE);go(Stage.FROM_GUIDE);break;
                case FROM_GUIDE:
                    if(ticks<8 || !screen(mc,"$ModuleScreen") || !serverScreen.equals("ConfigContainer"))return;
                    results.add("PASS Shift+? opened guide and Escape resumed the same server-side module container");
                    key(mc.currentScreen,(char)0,Keyboard.KEY_ESCAPE);go(Stage.CLOSED);break;
                case CLOSED:
                    if(mc.currentScreen!=null || !serverScreen.equals("ContainerPlayer"))return;
                    if(step==0 || step==14) {
                        startTooltip(mc);break;
                    }
                    need=++step;go(Stage.EQUIP);break;
                case TOOLTIP:
                    if(!captureDone || ticks<2) return;
                    key(mc.currentScreen,(char)0,Keyboard.KEY_ESCAPE);
                    if(visualsOnly && step==14) {finish(mc,tooltipOnly?"PASS actual NEI hovered module, fluid settings and Ctrl usage tooltip captures":"PASS actual module/fluid inventory tooltip capture and guide round trip");break;}
                    step=visualsOnly?14:step+1;need=step;go(Stage.EQUIP);break;
                case ROUTER:
                    if(ticks<10 || !screen(mc,"$RouterScreen") || !serverScreen.equals("RouterContainer"))return;
                    require(((GuiContainer)mc.currentScreen).inventorySlots.getSlot(1).getHasStack(),"Installed module visible in router");
                    capture(mc,"router.png");
                    click(mc.currentScreen,176,186,15,78,2);go(Stage.INSTALLED);break;
                case INSTALLED:
                    if(ticks<8 || !screen(mc,"$ModuleScreen") || !serverScreen.equals("ConfigContainer"))return;
                    click(mc.currentScreen,192,198,16,25,2);go(Stage.NESTED);break;
                case NESTED:
                    if(ticks<8 || !screen(mc,".SpecialItemGui") || !serverScreen.equals("AuxiliaryContainer"))return;
                    click(mc.currentScreen,176,186,-9,7,0);go(Stage.RETURN_MODULE);break;
                case RETURN_MODULE:
                    if(ticks<8 || !screen(mc,"$ModuleScreen") || !serverScreen.equals("ConfigContainer"))return;
                    key(mc.currentScreen,(char)0,Keyboard.KEY_ESCAPE);go(Stage.RETURN_ROUTER);break;
                case RETURN_ROUTER:
                    if(ticks<8 || !screen(mc,"$RouterScreen") || !serverScreen.equals("RouterContainer"))return;
                    results.add("PASS router -> installed fluid module -> nested regex filter -> module -> router");
                    finish(mc,"PASS 18 module GUIs, 4 filter GUIs and sync upgrade; tooltip translations, configuration round trips, stacked augment restriction and nested navigation");break;
                default:break;
            }
        }catch(Throwable t){t.printStackTrace();finish(mc,"FAIL "+stage+" step="+step+" "+t);}
    }
    private void finish(Minecraft mc,String result) {
        go(Stage.DONE);results.add(result);
        try {Files.write(new File(mc.mcDataDir,"router-gui-result.txt").toPath(),results,StandardCharsets.UTF_8);}
        catch(Exception e){e.printStackTrace();}
        System.out.println("[RouterGUI] "+result);mc.shutdown();
    }
}