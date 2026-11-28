package me.desht.modularrouters.probe;

import java.lang.reflect.Method;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import me.desht.modularrouters.legacy.GuiHandler;
import me.desht.modularrouters.legacy.ModularRouters;
import me.desht.modularrouters.legacy.Settings;

/** Server assertions for the real configuration containers opened in the client probe's world. */
public final class AuxiliaryChecks {
    private AuxiliaryChecks() {}

    public static void run(EntityPlayerMP player) throws Exception {
        int held=player.inventory.currentItem;
        ItemStack saved=player.inventory.getStackInSlot(held);
        ItemStack spare=player.inventory.getStackInSlot(9);
        ItemStack cursor=player.inventory.getItemStack();
        try {
            ItemStack iron=new ItemStack(Items.iron_ingot,11);
            player.inventory.setInventorySlotContents(9,iron);
            ItemStack bulk=new ItemStack(ModularRouters.filter,1,0);
            Container container=open(player,held,bulk);
            container.transferStackInSlot(player,54);
            must(iron.stackSize==11 && passes(bulk,iron),"bulk ghost shift copy");
            must(container.enchantItem(player,1) && !passes(bulk,iron),"bulk clear");

            ItemStack mod=new ItemStack(ModularRouters.filter,1,1);
            container=open(player,held,mod);
            container.transferStackInSlot(player,1);
            must(container.enchantItem(player,4) && passes(mod,new ItemStack(Items.apple)),"mod sample and namespace");
            must(container.enchantItem(player,32) && !passes(mod,iron),"disable namespace");
            must(container.enchantItem(player,16) && !passes(mod,iron),"remove namespace");

            ItemStack regex=new ItemStack(ModularRouters.filter,1,2);
            ItemStack named=iron.copy(); named.setStackDisplayName("TEST bolt");
            container=open(player,held,regex);
            edit(container,"ore$"); edit(container,"^TEST"); edit(container,"[");
            must(regex.getTagCompound().getTagList("Regex",8).tagCount()==2 && passes(regex,named),"regex add/validation");
            must(container.enchantItem(player,33) && !passes(regex,named),"disable regex");
            must(container.enchantItem(player,16) && !passes(regex,named),"row removal preserves disabled bit");

            ItemStack inspection=new ItemStack(ModularRouters.filter,1,3);
            container=open(player,held,inspection);
            edit(container,"3,0,3"); edit(container,"0,0,90");
            must(passes(inspection,new ItemStack(Items.apple)),"inspection any");
            must(container.enchantItem(player,5) && !passes(inspection,new ItemStack(Items.apple)),"inspection all");
            must(container.enchantItem(player,33) && passes(inspection,new ItemStack(Items.apple)),"inactive criterion");
            must(container.enchantItem(player,16) && !passes(inspection,new ItemStack(Items.apple)),"inspection remove");

            ItemStack sync=new ItemStack(ModularRouters.upgrade,4,4);
            container=open(player,held,sync);
            int phase=Math.max(0,ModularRouters.baseTicks-1);
            edit(container,Integer.toString(phase)); edit(container,Integer.toString(phase+1));
            must(sync.getTagCompound().getInteger("Phase")==phase && sync.stackSize==4,"sync tuning/stack preservation");
            checkWaila(player);
        } finally {
            player.inventory.setInventorySlotContents(held,saved);
            player.inventory.setInventorySlotContents(9,spare);
            player.inventory.setItemStack(cursor);
            player.inventory.markDirty();
        }
    }

    private static void checkWaila(EntityPlayerMP owner) throws Exception {
        me.desht.modularrouters.legacy.RouterTile tile=new me.desht.modularrouters.legacy.RouterTile();
        ItemStack module=new ItemStack(ModularRouters.module,1,5);
        Settings.tag(module).setString("PrivateTarget","hidden");
        ItemStack security=new ItemStack(ModularRouters.upgrade,1,2);
        Settings.tag(security).setString("AllowedPlayer",owner.getUniqueID().toString());
        tile.setInternal(1,module); tile.setInternal(10,security);
        net.minecraft.tileentity.TileEntity baseTile=tile;
        baseTile.setWorldObj(owner.worldObj);
        EntityPlayerMP outsider=net.minecraftforge.common.util.FakePlayerFactory.get(
            (net.minecraft.world.WorldServer)owner.worldObj,
            new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("router-overlay-outsider".getBytes("UTF-8")),"OverlayGuest"));
        must(tile.permitted(owner) && !tile.permitted(outsider),"security ownership");
        NBTTagCompound data=me.desht.modularrouters.legacy.WailaReadout.forPlayer(owner,tile);
        must(data.hasKey("Mode") && data.getIntArray("Modules")[0]==5 && data.getIntArray("Upgrades")[2]==1
                && !data.toString().contains("PrivateTarget"),"authorized overlay fields");
        must(!me.desht.modularrouters.legacy.WailaReadout.forPlayer(outsider,tile).hasKey("Modules"),"unauthorized overlay redaction");
        if(!cpw.mods.fml.common.Loader.isModLoaded("Waila")) return;
        Class<?> registrar=Class.forName("mcp.mobius.waila.api.impl.ModuleRegistrar");
        Object registry=registrar.getMethod("instance").invoke(null);
        Object body=findProvider(registrar.getMethod("getBodyProviders",Object.class).invoke(registry,tile));
        Object nbt=findProvider(registrar.getMethod("getNBTProviders",Object.class).invoke(registry,tile));
        must(body!=null && nbt!=null,"actual Waila IMC registration");
        Class<?> access=Class.forName("mcp.mobius.waila.api.IWailaDataAccessor");
        Class<?> config=Class.forName("mcp.mobius.waila.api.IWailaConfigHandler");
        Method getNBT=nbt.getClass().getMethod("getNBTData",EntityPlayerMP.class,
                net.minecraft.tileentity.TileEntity.class,NBTTagCompound.class,net.minecraft.world.World.class,
                int.class,int.class,int.class);
        Method getBody=body.getClass().getMethod("getWailaBody",ItemStack.class,java.util.List.class,access,config);
        for(EntityPlayerMP viewer:new EntityPlayerMP[]{owner,outsider}) {
            final NBTTagCompound packet=(NBTTagCompound)getNBT.invoke(nbt,viewer,tile,new NBTTagCompound(),owner.worldObj,
                    baseTile.xCoord,baseTile.yCoord,baseTile.zCoord);
            Object accessor=java.lang.reflect.Proxy.newProxyInstance(access.getClassLoader(),new Class[]{access},
                    (proxy,method,args)->method.getName().equals("getTileEntity") ? tile :
                            method.getName().equals("getNBTData") ? packet : null);
            java.util.List lines=(java.util.List)getBody.invoke(body,null,new java.util.ArrayList<String>(),accessor,null);
            must(viewer==owner ? lines.size()>=5 : lines.size()==1 && lines.get(0).equals(
                    net.minecraft.util.StatCollector.translateToLocal("chatText.security.accessDenied")),"actual Waila owner/outsider render");
        }
    }
    private static Object findProvider(Object result) {
        for(Object group:((java.util.Map)result).values())
            for(Object p:(java.util.List)group)
                if(p.getClass().getName().equals("me.desht.modularrouters.legacy.WailaRouter")) return p;
        return null;
    }
    private static Container open(EntityPlayerMP p,int slot,ItemStack stack) {
        p.inventory.setInventorySlotContents(slot,stack);
        Container c=(Container)new GuiHandler().getServerGuiElement(1,p,p.worldObj,slot,0,0);
        must(c!=null && c.canInteractWith(p),"configuration container");
        return c;
    }
    private static void edit(Container c,String value) throws Exception {
        Method m=c.getClass().getDeclaredMethod("edit",String.class);
        m.setAccessible(true); m.invoke(c,value);
    }
    private static boolean passes(ItemStack filter,ItemStack candidate) {
        ItemStack module=new ItemStack(ModularRouters.module,1,5);
        NBTTagCompound n=Settings.tag(module);
        n.setBoolean("Whitelist",true);
        NBTTagList list=new NBTTagList();
        list.appendTag(filter.writeToNBT(new NBTTagCompound()));
        n.setTag("Filter",list);
        return Settings.matches(module,candidate);
    }
    private static void must(boolean ok,String detail) {
        if(!ok) throw new AssertionError("Auxiliary config check failed: "+detail);
    }
}
