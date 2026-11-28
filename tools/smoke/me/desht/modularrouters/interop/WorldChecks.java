package me.desht.modularrouters.interop;

import cpw.mods.fml.common.registry.GameRegistry;
import me.desht.modularrouters.legacy.RouterTile;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

public final class WorldChecks {
    private WorldChecks() {}

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static RouterTile router(WorldServer world, int x, int y, int z, ForgeDirection facing, int moduleId,
                                     ItemStack buffer, boolean outbound) {
        Block block = GameRegistry.findBlock("modularrouters","item_router");
        require(world.setBlock(x,y,z,block), "Router placement");
        world.setBlockMetadataWithNotify(x,y,z,facing.ordinal(),3);
        RouterTile tile=(RouterTile)world.getTileEntity(x,y,z);
        ItemStack module=new ItemStack(GameRegistry.findItem("modularrouters","module"),1,moduleId);
        NBTTagCompound options=new NBTTagCompound();
        options.setInteger("Direction",5);
        if (outbound) options.setInteger("FluidDir",1);
        module.setTagCompound(options);
        tile.setInternal(1,module);
        ItemStack sync=new ItemStack(GameRegistry.findItem("modularrouters","upgrade"),1,4);
        sync.setTagCompound(new NBTTagCompound());
        sync.getTagCompound().setInteger("Phase",(int)world.getTotalWorldTime());
        tile.setInternal(10,sync);
        tile.setBuffer(buffer);
        return tile;
    }

    public static void run(WorldServer world,int x,int y,int z) {
        // Keep world-interaction cases away from the vanilla spawn-protection square.
        x+=64;
        world.getChunkFromBlockCoords(x,z);
        world.getChunkFromBlockCoords(x+10,z);
        world.setBlockToAir(x+1,y,z);
        RouterTile placer=router(world,x,y,z,ForgeDirection.EAST,3,new ItemStack(Blocks.stone),false);
        ((TileEntity)placer).updateEntity();
        require(world.getBlock(x+1,y,z)==Blocks.stone && placer.buffer()==null, "Placed buffered stone through Forge");
        RouterTile breaker=router(world,x+2,y,z,ForgeDirection.WEST,4,null,false);
        ((TileEntity)breaker).updateEntity();
        require(world.isAirBlock(x+1,y,z) && breaker.buffer()!=null
                && breaker.buffer().isItemEqual(new ItemStack(Blocks.cobblestone)) && breaker.buffer().stackSize==1,
                "Harvested stone with actual drop in router");

        world.setBlockToAir(x+4,y,z);
        RouterTile pour=router(world,x+3,y,z,ForgeDirection.EAST,14,new ItemStack(Items.water_bucket),true);
        ((TileEntity)pour).updateEntity();
        require(pour.buffer()!=null && pour.buffer().getItem()==Items.bucket
                && (world.getBlock(x+4,y,z)==Blocks.water || world.getBlock(x+4,y,z)==Blocks.flowing_water),
                "Poured a water source and returned its empty bucket");
        RouterTile fill=router(world,x+5,y,z,ForgeDirection.WEST,14,new ItemStack(Items.bucket),false);
        ((TileEntity)fill).updateEntity();
        require(fill.buffer()!=null && fill.buffer().getItem()==Items.water_bucket && world.isAirBlock(x+4,y,z),
                "Collected a water source into a bucket");

        FluidContainerRegistry.FluidContainerData match=null;
        for (FluidContainerRegistry.FluidContainerData d : FluidContainerRegistry.getRegisteredFluidContainerData()) {
            if (d.filledContainer.getItem().getClass().getName().equals("project.studio.manametalmod.items.ItemBucketMana")
                    && d.fluid.amount==1000) { match=d; break; }
        }
        require(match!=null, "Real registered ManaMetal bucket");
        world.setBlock(x+7,y,z,Blocks.furnace);
        TestTank tank=new TestTank();
        world.setTileEntity(x+7,y,z,tank);
        RouterTile emptyMana=router(world,x+6,y,z,ForgeDirection.EAST,14,match.filledContainer.copy(),true);
        ((TileEntity)emptyMana).updateEntity();
        require(emptyMana.buffer()!=null && emptyMana.buffer().isItemEqual(match.emptyContainer)
                && tank.storage.getFluidAmount()==1000 && tank.storage.getFluid().isFluidEqual(match.fluid),
                "ManaMetal bucket drained into sided Forge tank via fixed pair");
        RouterTile refill=router(world,x+8,y,z,ForgeDirection.WEST,14,match.emptyContainer.copy(),false);
        ((TileEntity)refill).updateEntity();
        require(refill.buffer()!=null && refill.buffer().isItemEqual(match.filledContainer)
                && tank.storage.getFluidAmount()==0,"ManaMetal bucket refilled from Forge tank");
        world.removeTileEntity(x+7,y,z);
        world.setBlockToAir(x+7,y,z);
        System.out.println("[RouterProbe] World placement, harvest, source-block bucket round trip and "
                + match.filledContainer.getDisplayName() + " fixed-container round trip passed");
    }

    private static final class TestTank extends TileEntity implements IFluidHandler {
        final FluidTank storage=new FluidTank(4000);
        public int fill(ForgeDirection side,FluidStack fluid,boolean commit) { return storage.fill(fluid,commit); }
        public FluidStack drain(ForgeDirection side,FluidStack fluid,boolean commit) {
            return storage.getFluid()!=null && storage.getFluid().isFluidEqual(fluid) ? storage.drain(fluid.amount,commit) : null;
        }
        public FluidStack drain(ForgeDirection side,int amount,boolean commit) { return storage.drain(amount,commit); }
        public boolean canFill(ForgeDirection side,Fluid fluid) { return true; }
        public boolean canDrain(ForgeDirection side,Fluid fluid) { return true; }
        public FluidTankInfo[] getTankInfo(ForgeDirection side) { return new FluidTankInfo[]{storage.getInfo()}; }
    }
}
