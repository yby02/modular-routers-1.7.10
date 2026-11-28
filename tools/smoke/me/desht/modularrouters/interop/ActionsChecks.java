package me.desht.modularrouters.interop;

import cpw.mods.fml.common.registry.GameRegistry;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import me.desht.modularrouters.legacy.RouterTile;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

public final class ActionsChecks {
    private RouterTile bridge,frames,distributor;
    private IInventory chestA,chestB;
    private int start,y,z;
    public void first(WorldServer w,int x,int y0,int z0) {
        start=x+160; this.y=y0; this.z=z0;
        for(int i=0;i<=80;i+=8) w.getChunkFromBlockCoords(start+i,z);
        x=start;
        RouterTile drop=EngineChecks.make(w,x,y,z,5);
        ItemStack mod=EngineChecks.mod(0,5); EngineChecks.augment(mod,1,2);
        drop.setInternal(1,mod); drop.setBuffer(new ItemStack(Items.gold_nugget,3)); tick(drop,w);
        EntityItem dropped=find(w,x+1,Items.gold_nugget);
        check(dropped!=null && dropped.delayBeforeCanPickup==20 && dropped.motionX==0 && drop.buffer().stackSize==2,"Dropper honors pickup delay");
        RouterTile fling=EngineChecks.make(w,x+3,y,z,5); mod=EngineChecks.mod(1,5);
        mod.getTagCompound().setFloat("Speed",5f);
        fling.setInternal(1,mod); fling.setBuffer(new ItemStack(Items.flint)); tick(fling,w);
        EntityItem flung=find(w,x+4,Items.flint);
        check(flung!=null && Math.abs(flung.motionX-5)<.01 && Math.abs(flung.motionZ)<.01,"Flinger accepts speeds over 2");
        RouterTile vacuum=EngineChecks.make(w,x+6,y,z,5);
        mod=EngineChecks.mod(2,5); EngineChecks.augment(mod,0,1); EngineChecks.augment(mod,2,1);
        ItemStack tagged=new ItemStack(Items.reeds,2); tagged.setStackDisplayName("distant pickup");
        NBTTagList list=new NBTTagList(); list.appendTag(tagged.writeToNBT(new NBTTagCompound()));
        mod.getTagCompound().setBoolean("Whitelist",true); mod.getTagCompound().setTag("Filter",list);
        vacuum.setInternal(1,mod); EntityItem ground=new EntityItem(w,x+21.5,y+.5,z+.5,tagged.copy());
        ground.delayBeforeCanPickup=200; w.spawnEntityInWorld(ground); tick(vacuum,w);
        check(vacuum.buffer()!=null && vacuum.buffer().getDisplayName().equals("distant pickup") && ground.getEntityItem().stackSize==1,
                "Directional vacuum with range and fast pickup");
        RouterTile xp=EngineChecks.make(w,x+24,y,z,5); mod=EngineChecks.mod(2,0); EngineChecks.augment(mod,7,1);
        xp.setInternal(1,mod);
        EntityXPOrb orb=new EntityXPOrb(w,x+24.5,y+.5,z+.5,14); w.spawnEntityInWorld(orb); tick(xp,w);
        check(orb.isDead && xp.buffer()!=null && xp.buffer().getItem()==Items.experience_bottle && xp.buffer().stackSize==2,"XP vacuum produces enchanting bottles");
        RouterTile sender=EngineChecks.make(w,x+26,y,z,5); sender.setInternal(1,EngineChecks.mod(5,5)); sender.setBuffer(new ItemStack(Items.blaze_rod));
        w.setBlock(x+27,y,z,Blocks.glass); IInventory source=chest(w,x+28,y,z); tick(sender,w);
        check(source.getStackInSlot(0)!=null && source.getStackInSlot(0).getItem()==Items.blaze_rod,"Mk1 passes transparent block to inventory");
        RouterTile ender=EngineChecks.make(w,x+30,y,z,5); mod=EngineChecks.mod(7,0);
        WorldServer remote=MinecraftServer.getServer().worldServerForDimension(-1); remote.getChunkFromBlockCoords(x+30,z);
        IInventory target=chest(remote,x+30,y,z);
        configureTargets(mod,target(-1,x+30,y,z));
        ender.setInternal(1,mod); ender.setBuffer(new ItemStack(Items.ender_pearl)); tick(ender,w);
        check(target.getStackInSlot(0)!=null && target.getStackInSlot(0).getItem()==Items.ender_pearl && ender.buffer()==null,
                "Mk3 moves a stack between real loaded dimensions");
        distributor=EngineChecks.make(w,x+32,y,z,5); chestA=chest(w,x+34,y,z); chestB=chest(w,x+36,y,z);
        mod=EngineChecks.mod(17,0); configureTargets(mod,target(0,x+34,y,z),target(0,x+36,y,z));
        distributor.setInternal(1,mod); distributor.setBuffer(new ItemStack(Items.quartz,2)); tick(distributor,w);
        check(distributor.buffer()!=null && distributor.buffer().stackSize==1,"Distributor sent first item");
        bridge=EngineChecks.make(w,x+39,y,z,5); bridge.setInternal(1,EngineChecks.mod(10,5)); bridge.setBuffer(new ItemStack(Blocks.stone));
        w.setBlockToAir(x+40,y,z); w.setBlock(x+39,y-1,z,Blocks.redstone_block,0,3); tick(bridge,w);
        check(w.getBlock(x+40,y,z)==Blocks.stone && bridge.buffer()==null,"Extruder Mk1 extends from buffer");
        frames=EngineChecks.make(w,x+43,y,z,5);
        mod=EngineChecks.mod(11,5); EngineChecks.augment(mod,8,1);
        ItemStack pattern=new ItemStack(Blocks.redstone_block);
        NBTTagList template=new NBTTagList(); template.appendTag(pattern.writeToNBT(new NBTTagCompound())); mod.getTagCompound().setTag("Template",template);
        frames.setInternal(1,mod); w.setBlockToAir(x+44,y,z); w.setBlock(x+43,y-1,z,Blocks.redstone_block,0,3); tick(frames,w);
        Block frame=w.getBlock(x+44,y,z);
        check(frame==GameRegistry.findBlock("modularrouters","template_frame") && frame.isProvidingWeakPower(w,x+44,y,z,4)==15,
                "Extruder Mk2 creates template and mimics redstone");
        RouterTile activator=EngineChecks.make(w,x+48,y,z,5); activator.setInternal(1,EngineChecks.mod(16,5));
        w.setBlock(x+50,y-1,z,Blocks.stone); w.setBlock(x+50,y,z,Blocks.lever,5,3);
        tick(activator,w);
        check((w.getBlockMetadata(x+50,y,z)&8)!=0,"Activator looks through air and switches a lever");
        RouterTile playerRouter=EngineChecks.make(w,x+53,y,z,5);
        FakePlayer player=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"[RouterProbe]"));
        player.inventory.mainInventory[4]=new ItemStack(Items.emerald,2);
        java.util.List online=MinecraftServer.getServer().getConfigurationManager().playerEntityList;
        mod=EngineChecks.mod(13,0); mod.getTagCompound().setString("PlayerId",player.getUniqueID().toString());
        playerRouter.setInternal(1,mod); online.add(player);
        try { tick(playerRouter,w); } finally { online.remove(player); }
        check(playerRouter.buffer()!=null && playerRouter.buffer().getItem()==Items.emerald && player.inventory.mainInventory[4].stackSize==1,
                "Player module pulls from bound player's main inventory");
        RouterTile voider=EngineChecks.make(w,x+55,y,z,5); mod=EngineChecks.mod(15,0); EngineChecks.augment(mod,5,1); EngineChecks.augment(mod,6,3);
        mod.getTagCompound().setInteger("RegulateAmount",2); voider.setInternal(1,mod); voider.setBuffer(new ItemStack(Items.string,5)); tick(voider,w);
        check(voider.buffer()!=null && voider.buffer().stackSize==2,"Void leaves the configured reserve");
    }
    public void second(WorldServer w) {
        tick(distributor,w);
        check(distributor.buffer()==null && chestA.getStackInSlot(0)!=null && chestB.getStackInSlot(0)!=null
                && chestA.getStackInSlot(0).stackSize==1 && chestB.getStackInSlot(0).stackSize==1,"Distributor round-robin uses both targets");
        w.setBlockToAir(start+39,y-1,z); w.setBlockToAir(start+43,y-1,z);
        tick(bridge,w); tick(frames,w);
        check(w.isAirBlock(start+40,y,z) && bridge.buffer()!=null && bridge.buffer().isItemEqual(new ItemStack(Blocks.cobblestone)),
                "Extruder Mk1 retracts and collects drops");
        check(w.isAirBlock(start+44,y,z) && frames.buffer()==null,"Extruder Mk2 retracts without dropping mimicked material");
    }
    private static void check(boolean pass,String action) {
        if(!pass) throw new IllegalStateException(action);
        System.out.println("[RouterActions] "+action);
    }
    private EntityItem find(WorldServer w,int x,net.minecraft.item.Item item) {
        for(Object o:w.getEntitiesWithinAABB(EntityItem.class,AxisAlignedBB.getBoundingBox(x-1,y-1,z-1,x+2,y+2,z+2))) {
            EntityItem e=(EntityItem)o; if(e.getEntityItem().getItem()==item) return e;
        }
        return null;
    }
    private static void tick(RouterTile t,WorldServer world) {
        t.internal(10).getTagCompound().setInteger("Phase",(int)world.getTotalWorldTime());
        ((TileEntity)t).updateEntity();
    }
    private static IInventory chest(WorldServer w,int x,int y,int z) {
        w.setBlock(x,y,z,Blocks.chest);
        return (IInventory)w.getTileEntity(x,y,z);
    }
    private static NBTTagCompound target(int dim,int x,int y,int z) {
        NBTTagCompound n=new NBTTagCompound(); n.setInteger("X",x); n.setInteger("Y",y); n.setInteger("Z",z); n.setInteger("Dim",dim); n.setInteger("Side",1);
        return n;
    }
    private static void configureTargets(ItemStack m,NBTTagCompound... targets) {
        NBTTagList list=new NBTTagList(); for(NBTTagCompound target:targets) list.appendTag(target); m.getTagCompound().setTag("Targets",list);
    }
}
