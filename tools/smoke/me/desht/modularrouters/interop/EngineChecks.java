package me.desht.modularrouters.interop;

import cpw.mods.fml.common.registry.GameRegistry;
import me.desht.modularrouters.legacy.RouterTile;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.BlockEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fluids.*;

public final class EngineChecks {
    private EngineChecks() {}
    private static void check(boolean pass,String name) { if(!pass) throw new IllegalStateException(name); }
    static ItemStack mod(int type,int dir) {
        ItemStack s=new ItemStack(GameRegistry.findItem("modularrouters","module"),1,type);
        NBTTagCompound n=new NBTTagCompound(); n.setInteger("Direction",dir); s.setTagCompound(n); return s;
    }
    static void augment(ItemStack module,int type,int count) {
        NBTTagList list=module.getTagCompound().getTagList("Augments",10);
        ItemStack item=new ItemStack(GameRegistry.findItem("modularrouters","augment"),count,type);
        NBTTagCompound n=item.writeToNBT(new NBTTagCompound()); n.setByte("Slot",(byte)list.tagCount()); list.appendTag(n);
        module.getTagCompound().setTag("Augments",list);
    }
    static RouterTile make(WorldServer world,int x,int y,int z,int facing) {
        Block b=GameRegistry.findBlock("modularrouters","item_router");
        check(world.setBlock(x,y,z,b),"Router placement");
        world.setBlockMetadataWithNotify(x,y,z,facing,3);
        RouterTile t=(RouterTile)world.getTileEntity(x,y,z);
        ItemStack sync=new ItemStack(GameRegistry.findItem("modularrouters","upgrade"),1,4);
        NBTTagCompound n=new NBTTagCompound(); n.setInteger("Phase",(int)world.getTotalWorldTime()); sync.setTagCompound(n); t.setInternal(10,sync);
        return t;
    }
    private static void tick(RouterTile tile) { ((TileEntity)tile).updateEntity(); }
    public static void run(WorldServer world,int x,int y,int z) {
        x+=96;
        world.getChunkFromBlockCoords(x,z);
        world.getChunkFromBlockCoords(x+24,z);
        world.setBlock(x+1,y,z,Blocks.chest);
        IInventory inv=(IInventory)world.getTileEntity(x+1,y,z);
        inv.setInventorySlotContents(0,new ItemStack(Items.stick,5));
        ItemStack pull=mod(8,5); augment(pull,5,1); augment(pull,6,2);
        pull.getTagCompound().setInteger("RegulateAmount",2);
        RouterTile first=make(world,x,y,z,ForgeDirection.EAST.ordinal());
        first.setInternal(1,pull); tick(first);
        check(first.buffer()==null && inv.getStackInSlot(0).stackSize==5,"Regulated four-item batch must wait with only three surplus");
        inv.setInventorySlotContents(0,new ItemStack(Items.stick,3)); inv.setInventorySlotContents(1,new ItemStack(Items.stick,3));
        RouterTile second=make(world,x+2,y,z,ForgeDirection.WEST.ordinal());
        second.setInternal(1,pull.copy()); tick(second);
        check(second.buffer()!=null && second.buffer().stackSize==4 && inv.getStackInSlot(0)==null && inv.getStackInSlot(1).stackSize==2,
                "Complete batch spans slots and keeps two items");

        RouterTile detector=make(world,x+5,y,z,ForgeDirection.EAST.ordinal());
        detector.setBuffer(new ItemStack(Items.iron_ingot));
        ItemStack strong=mod(12,5); strong.getTagCompound().setInteger("SignalLevel",14); strong.getTagCompound().setBoolean("StrongSignal",true);
        ItemStack weak=mod(12,5); weak.getTagCompound().setInteger("SignalLevel",3);
        detector.setInternal(1,strong); detector.setInternal(2,weak); tick(detector);
        Block d=world.getBlock(x+5,y,z);
        check(detector.isPortOpen(ForgeDirection.EAST.ordinal()) && !detector.isPortOpen(ForgeDirection.WEST.ordinal()),"Front opens only its absolute side");
        check(d.isProvidingWeakPower(world,x+5,y,z,ForgeDirection.WEST.ordinal())==3 &&
                d.isProvidingStrongPower(world,x+5,y,z,ForgeDirection.WEST.ordinal())==0,"Later weak detector replaces strong signal");

        RouterTile pulse=make(world,x+8,y,z,ForgeDirection.EAST.ordinal());
        pulse.setBuffer(new ItemStack(Items.stick,3));
        pulse.setInternal(1,mod(15,0)); ItemStack pulsed=mod(12,5); augment(pulsed,4,1);
        pulsed.getTagCompound().setInteger("RedstoneMode",4); pulse.setInternal(2,pulsed);
        world.setBlock(x+8,y-1,z,Blocks.redstone_block,0,3);
        check(pulse.buffer().stackSize==2 && world.getBlock(x+8,y,z).isProvidingWeakPower(world,x+8,y,z,4)==15,
                "Rising edge in ALWAYS mode runs ordinary and pulse modules in order");

        RouterTile sender=make(world,x+10,y,z,5);
        sender.setBuffer(new ItemStack(Items.coal,1)); sender.setInternal(1,mod(5,5));
        world.setBlock(x+11,y,z,Blocks.stone); world.setBlock(x+12,y,z,Blocks.chest);
        tick(sender);
        check(sender.buffer()!=null && ((IInventory)world.getTileEntity(x+12,y,z)).getStackInSlot(0)==null,"Opaque obstruction stops sender Mk1");

        remainder(world,x,y,z);
    }
    public static void remainder(WorldServer world,int x,int y,int z) {
        world.getChunkFromBlockCoords(x+15,z); world.getChunkFromBlockCoords(x+26,z);
        RouterTile liquids=make(world,x+15,y,z,5);
        world.setBlock(x+16,y,z,Blocks.furnace);
        Tank tank=new Tank(); world.setTileEntity(x+16,y,z,tank);
        ItemFluidContainer container=new ItemFluidContainer(0,4000);
        ItemStack full=new ItemStack(container);
        check(container.fill(full,new FluidStack(FluidRegistry.WATER,2400),true)==2400,"Valid 4000 mB test container");
        liquids.setBuffer(full);
        ItemStack fluid=mod(14,5); fluid.getTagCompound().setInteger("FluidDir",1); fluid.getTagCompound().setInteger("MaxTransfer",800);
        ItemStack blocked=fluid.copy(); blocked.getTagCompound().setInteger("MaxTransfer",0);
        liquids.setInternal(1,blocked); liquids.setInternal(2,fluid); liquids.setInternal(3,fluid.copy()); tick(liquids);
        check(tank.storage.getFluidAmount()==1000 && container.getFluid(liquids.buffer()).amount==1400,"Two fluid modules share one cycle budget");
        world.removeTileEntity(x+16,y,z); world.setBlockToAir(x+16,y,z);

        RouterTile allow=make(world,x+18,y,z,5); world.setBlock(x+19,y-1,z,Blocks.stone); world.setBlockToAir(x+19,y,z);
        allow.setBuffer(new ItemStack(Items.redstone)); allow.setInternal(1,mod(3,5)); tick(allow);
        check(world.getBlock(x+19,y,z)==Blocks.redstone_wire && allow.buffer()==null,"Placer handles non-ItemBlock redstone wire");
        RouterTile protectedPlace=make(world,x+21,y,z,5);
        world.setBlockToAir(x+22,y,z); protectedPlace.setBuffer(new ItemStack(Blocks.stone)); protectedPlace.setInternal(1,mod(3,5));
        Protection protection=new Protection(x+22,y,z); MinecraftForge.EVENT_BUS.register(protection);
        try { tick(protectedPlace); } finally { MinecraftForge.EVENT_BUS.unregister(protection); }
        check(protection.visited && world.isAirBlock(x+22,y,z) && protectedPlace.buffer()!=null,"Forge cancellation restores world and preserves buffer");
        RouterTile secure=make(world,x+24,y,z,5);
        net.minecraftforge.common.util.FakePlayer builder=net.minecraftforge.common.util.FakePlayerFactory.get(world,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"[Builder]"));
        net.minecraftforge.common.util.FakePlayer owner=net.minecraftforge.common.util.FakePlayerFactory.get(world,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"[Owner]"));
        NBTTagCompound tileData=new NBTTagCompound(); ((TileEntity)secure).writeToNBT(tileData);
        tileData.setString("OwnerId",builder.getUniqueID().toString()); tileData.setString("OwnerName","[Builder]"); ((TileEntity)secure).readFromNBT(tileData);
        ItemStack upgrade=new ItemStack(GameRegistry.findItem("modularrouters","upgrade"),1,2);
        secure.setInternal(11,upgrade);
        check(secure.permitted(builder) && secure.permitted(owner),"Unbound security upgrade remains open");
        NBTTagCompound permit=new NBTTagCompound();permit.setString("AllowedPlayer",owner.getUniqueID().toString()); upgrade.setTagCompound(permit);
        check(!secure.permitted(builder) && secure.permitted(owner),"Bound upgrade grants access to its owner, not the placer");
        builder.inventory.setInventorySlotContents(builder.inventory.currentItem,new ItemStack(GameRegistry.findItem("modularrouters","override_card")));
        check(!builder.capabilities.isCreativeMode && secure.permitted(builder),"Override card works in survival");
    }
    public static class Protection {
        final int x,y,z; boolean visited;
        Protection(int x,int y,int z) { this.x=x; this.y=y; this.z=z; }
        @SubscribeEvent public void onPlace(BlockEvent.PlaceEvent e) {
            if(e.x==x && e.y==y && e.z==z) { visited=true; e.setCanceled(true); }
        }
    }
    private static final class Tank extends TileEntity implements IFluidHandler {
        final FluidTank storage=new FluidTank(4000);
        public int fill(ForgeDirection side,FluidStack fluid,boolean commit) {return storage.fill(fluid,commit);}
        public FluidStack drain(ForgeDirection side,FluidStack fluid,boolean commit) {return null;}
        public FluidStack drain(ForgeDirection side,int amount,boolean commit) {return null;}
        public boolean canFill(ForgeDirection side,Fluid fluid) {return true;}
        public boolean canDrain(ForgeDirection side,Fluid fluid) {return false;}
        public FluidTankInfo[] getTankInfo(ForgeDirection side) {return new FluidTankInfo[]{storage.getInfo()};}
    }
}
