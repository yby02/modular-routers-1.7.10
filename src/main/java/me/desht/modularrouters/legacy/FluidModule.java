package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.eventhandler.Event;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.fluids.IFluidContainerItem;
import net.minecraftforge.fluids.IFluidHandler;

final class FluidModule {
    private FluidModule() {}

    static boolean execute(RouterTile tile, ItemStack module, ForgeDirection dir, int reserve) {
        ItemStack container = tile.buffer();
        if (container == null || container.stackSize != 1) return false;
        boolean inbound = Modules.value(module,"FluidDir",0) == 0;
        String suffix = inbound ? "In" : "Out";
        NBTTagCompound data = tile.getExtraData();
        long now = tile.getWorldObj().getTotalWorldTime();
        int rate = tile.fluidRate();
        int window = Math.max(1, ModularRouters.baseTicks);
        long since = data.hasKey("FluidTime"+suffix) ? Math.min(window, Math.max(0,now-data.getLong("FluidTime"+suffix))) : window;
        int credit = (int)Math.min((long)window*rate,since*rate + Math.max(0,data.getInteger("FluidCredit"+suffix)));
        int amount = Math.min(credit, Modules.clamp(Modules.value(module,"MaxTransfer",1000),0,RouterConfig.maxFluidPerCycle()));
        if (amount <= 0) return false;
        int x = tile.xCoord+dir.offsetX, y = tile.yCoord+dir.offsetY, z = tile.zCoord+dir.offsetZ;
        World w = tile.getWorldObj();
        TileEntity te = w.getTileEntity(x,y,z);
        IFluidHandler tank = te instanceof IFluidHandler ? (IFluidHandler)te : null;
        ForgeDirection face = dir.getOpposite();
        if (reserve > 0 && tank != null) {
            FluidTankInfo[] info = tank.getTankInfo(face);
            long used=0, capacity=0;
            if (info!=null) for (FluidTankInfo t:info) if (t!=null) {
                capacity+=Math.max(0,t.capacity);
                if (t.fluid!=null) used+=Math.max(0,t.fluid.amount);
            }
            if (capacity > 0 && (inbound ? used*100 <= reserve*capacity : used*100 >= reserve*capacity)) return false;
        }

        NBTTagCompound tag = Settings.tag(module);
        FluidStack pending = FluidStack.loadFluidStackFromNBT(tag.getCompoundTag("Pending"+suffix));
        int moved;
        if (inbound) {
            if (pending == null) {
                FluidStack offer = tank == null ? worldFluid(w,x,y,z) : tank.drain(face,amount,false);
                if (offer == null || offer.amount <= 0 || !matches(module,offer)) return false;
                offer = portion(offer,Math.min(offer.amount,amount));
                ContainerChange simulated = fill(container,offer);
                if (simulated == null || (tank == null && (offer.amount!=1000 || simulated.amount!=1000))) return false;
                if (tank == null) {
                    pending=takeSource(tile,dir,x,y,z,offer);
                } else pending=tank.drain(face,portion(offer,simulated.amount),true);
            }
            if (pending == null || pending.amount<=0) return false;
            ContainerChange next=fill(container,portion(pending,Math.min(amount,pending.amount)));
            moved=next==null ? 0 : next.amount;
            if (next!=null) tile.setBuffer(next.stack);
        } else {
            if (pending == null) {
                ContainerChange drained=drain(container,amount);
                if (drained==null || !matches(module,drained.fluid)) return false;
                if (tank != null) {
                    int canFill = Math.min(drained.amount,tank.fill(face,drained.fluid.copy(),false));
                    if (canFill <= 0) return false;
                    if (canFill < drained.amount) {
                        drained=drain(container,canFill);
                        if (drained==null) return false;
                    }
                } else {
                    if (drained.amount < 1000) return false;
                    drained=drain(container,1000);
                    if (drained==null || drained.amount!=1000 || !pour(tile,module,dir,x,y,z,drained.fluid)) return false;
                    tile.setBuffer(drained.stack);
                    spend(tile,suffix,credit,1000,now);
                    return true;
                }
                pending=drained.fluid;
                tile.setBuffer(drained.stack);
            }
            moved = tank == null ? 0 : Modules.clamp(tank.fill(face,portion(pending,Math.min(amount,pending.amount)),true),
                    0, Math.min(amount,pending.amount));
        }
        pending.amount -= moved;
        if (pending.amount>0) tag.setTag("Pending"+suffix,pending.writeToNBT(new NBTTagCompound()));
        else tag.removeTag("Pending"+suffix);
        spend(tile,suffix,credit,moved,now);
        return moved>0;
    }

    private static void spend(RouterTile tile,String suffix,int credit,int moved,long tick) {
        NBTTagCompound data=tile.getExtraData();
        data.setLong("FluidTime"+suffix,tick);
        data.setInteger("FluidCredit"+suffix,credit-moved);
        tile.markDirty();
    }

    private static FluidStack portion(FluidStack fluid,int amount) {
        FluidStack copy=fluid.copy();
        copy.amount=amount;
        return copy;
    }

    private static final class ContainerChange {
        final ItemStack stack;
        final FluidStack fluid;
        final int amount;
        ContainerChange(ItemStack stack,FluidStack fluid) {
            this.stack=stack; this.fluid=fluid; amount=fluid.amount;
        }
    }

    private static ContainerChange fill(ItemStack original, FluidStack fluid) {
        if (fluid == null || fluid.amount <= 0) return null;
        ItemStack stack=original.copy();
        // Some 1.7.10 buckets (including ManaMetal) implement the mutable interface
        // with read-only methods. Their registered fixed full/empty pair is authoritative.
        ItemStack full=FluidContainerRegistry.fillFluidContainer(fluid,stack);
        if (full!=null) {
            FluidStack contents=FluidContainerRegistry.getFluidForFilledItem(full);
            if (contents!=null && contents.amount>0 && contents.amount<=fluid.amount)
                return new ContainerChange(full,contents);
        }
        if (!(stack.getItem() instanceof IFluidContainerItem)) return null;
        IFluidContainerItem item=(IFluidContainerItem)stack.getItem();
        FluidStack before=item.getFluid(stack);
        int previous=before==null ? 0 : before.amount;
        int filled=item.fill(stack,fluid.copy(),true);
        FluidStack after=item.getFluid(stack);
        return filled<=0 || after==null || !after.isFluidEqual(fluid) || after.amount-previous!=filled || filled>fluid.amount
                ? null : new ContainerChange(stack,portion(fluid,filled));
    }

    private static ContainerChange drain(ItemStack original, int amount) {
        ItemStack stack=original.copy();
        FluidStack registered=FluidContainerRegistry.getFluidForFilledItem(stack);
        ItemStack empty=FluidContainerRegistry.drainFluidContainer(stack);
        if (registered!=null && empty!=null) {
            return registered.amount<=0 || registered.amount>amount ? null : new ContainerChange(empty,registered);
        }
        if (!(stack.getItem() instanceof IFluidContainerItem)) return null;
        IFluidContainerItem item=(IFluidContainerItem)stack.getItem();
        FluidStack before=item.getFluid(stack);
        if (before==null) return null;
        int previous=before.amount;
        FluidStack fluid=item.drain(stack,amount,true);
        FluidStack after=item.getFluid(stack);
        int remaining=after==null ? 0 : after.amount;
        return fluid==null || fluid.amount<=0 || fluid.amount>amount || previous-remaining!=fluid.amount
                ? null : new ContainerChange(stack,fluid);
    }
    private static boolean matches(ItemStack module,FluidStack fluid) {
        NBTTagCompound tag=Settings.tag(module);
        NBTTagList filters=tag.getTagList("Filter",10);
        boolean found=false;
        for (int i=0; i<filters.tagCount(); i++) {
            ItemStack sample=ItemStack.loadItemStackFromNBT(filters.getCompoundTagAt(i));
            if (sample==null) continue;
            FluidStack sampleFluid=sample.getItem() instanceof IFluidContainerItem
                    ? ((IFluidContainerItem)sample.getItem()).getFluid(sample) : FluidContainerRegistry.getFluidForFilledItem(sample);
            if (sampleFluid!=null && sampleFluid.getFluid()==fluid.getFluid()) { found=true; break; }
        }
        return tag.getBoolean("Whitelist") == found;
    }

    private static FluidStack worldFluid(World w,int x,int y,int z) {
        Block b=w.getBlock(x,y,z);
        if (b instanceof IFluidBlock) {
            IFluidBlock fluid=(IFluidBlock)b;
            return fluid.canDrain(w,x,y,z) ? fluid.drain(w,x,y,z,false) : null;
        }
        if (w.getBlockMetadata(x,y,z)!=0) return null;
        if (b==Blocks.water || b==Blocks.flowing_water) return new FluidStack(FluidRegistry.WATER,1000);
        if (b==Blocks.lava || b==Blocks.flowing_lava) return new FluidStack(FluidRegistry.LAVA,1000);
        return null;
    }

    private static FluidStack takeSource(RouterTile tile,ForgeDirection dir,int x,int y,int z,FluidStack offer) {
        World w=tile.getWorldObj();
        Block b=w.getBlock(x,y,z);
        FakePlayer p=WorldModules.player(tile,dir);
        if (!WorldModules.editable(p,x,y,z,dir.getOpposite()) || MinecraftForge.EVENT_BUS.post(
                new BlockEvent.BreakEvent(x,y,z,w,b,w.getBlockMetadata(x,y,z),p))) return null;
        if (b instanceof IFluidBlock) {
            FluidStack drained=((IFluidBlock)b).drain(w,x,y,z,true);
            return drained;
        }
        if (b==Blocks.water || b==Blocks.flowing_water) {
            int adjacent=0;
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) if (side.offsetY==0) {
                int nx=x+side.offsetX, nz=z+side.offsetZ;
                if (!w.blockExists(nx,y,nz)) continue;
                Block n=w.getBlock(nx,y,nz);
                if ((n==Blocks.water || n==Blocks.flowing_water) && w.getBlockMetadata(nx,y,nz)==0) adjacent++;
            }
            if (adjacent>=2) return offer;
        }
        return w.setBlockToAir(x,y,z) ? offer : null;
    }

    private static boolean pour(RouterTile tile,ItemStack module,ForgeDirection dir,int x,int y,int z,FluidStack fluid) {
        World w=tile.getWorldObj();
        Block b=fluid.getFluid()==FluidRegistry.WATER ? Blocks.flowing_water :
                fluid.getFluid()==FluidRegistry.LAVA ? Blocks.flowing_lava : fluid.getFluid().getBlock();
        if (b==null || (w.provider.isHellWorld && fluid.getFluid()==FluidRegistry.WATER) || w.captureBlockSnapshots) return false;
        if (!w.isAirBlock(x,y,z) && (!Settings.tag(module).getBoolean("ForceEmpty")
                || !w.getBlock(x,y,z).isReplaceable(w,x,y,z))) return false;
        FakePlayer p=WorldModules.player(tile,dir);
        if (!WorldModules.editable(p,x,y,z,dir.getOpposite())) return false;
        PlayerInteractEvent interact=ForgeEventFactory.onPlayerInteract(p,PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
                x,y,z,dir.getOpposite().ordinal(),w);
        if (interact.isCanceled() || interact.useItem==Event.Result.DENY) return false;
        int first=w.capturedBlockSnapshots.size();
        boolean placed;
        w.captureBlockSnapshots=true;
        try { placed=w.setBlock(x,y,z,b,0,3); } finally { w.captureBlockSnapshots=false; }
        if (w.capturedBlockSnapshots.size()<=first) return false;
        BlockSnapshot snapshot=w.capturedBlockSnapshots.remove(first);
        if (!placed || ForgeEventFactory.onPlayerBlockPlace(p,snapshot,dir).isCanceled()) {
            w.restoringBlockSnapshots=true;
            try { snapshot.restore(true,false); } finally { w.restoringBlockSnapshots=false; }
            return false;
        }
        b.onBlockAdded(w,x,y,z);
        w.markAndNotifyBlock(x,y,z,null,snapshot.replacedBlock,b,3);
        return true;
    }

    static boolean vacuumXp(RouterTile tile,ItemStack module,AxisAlignedBB area,int type) {
        String name=type==2 ? "xpjuice" : type==3 ? "experience" : type==4 ? "essence" : "";
        Fluid fluid=FluidRegistry.getFluid(name);
        if (fluid==null) return false;
        NBTTagCompound tag=Settings.tag(module);
        int balance=Modules.clamp(tag.getInteger("XpMilliBalance"),0,19);
        for (Object obj : tile.getWorldObj().getEntitiesWithinAABB(EntityXPOrb.class,area)) {
            EntityXPOrb orb=(EntityXPOrb)obj;
            if (orb.isDead || orb.xpValue<=0) continue;
            int offer=20*Math.min(orb.xpValue,10000)+balance;
            FluidStack resource=new FluidStack(fluid,offer);
            int accepted=0;
            if (tag.getBoolean("AutoEject")) {
                for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                    World w=tile.getWorldObj();
                    int x=tile.xCoord+side.offsetX, y=tile.yCoord+side.offsetY, z=tile.zCoord+side.offsetZ;
                    if (!w.blockExists(x,y,z)) continue;
                    TileEntity te=w.getTileEntity(x,y,z);
                    if (te instanceof IFluidHandler) {
                        accepted=Modules.clamp(((IFluidHandler)te).fill(side.getOpposite(),resource.copy(),true),0,offer);
                        if (accepted>0) break;
                    }
                }
            }
            if (accepted==0 && tile.buffer()!=null && tile.buffer().stackSize==1) {
                ContainerChange change=fill(tile.buffer(),resource);
                if (change!=null) { accepted=change.amount; tile.setBuffer(change.stack); }
            }
            if (accepted>0) {
                int points=Math.max(0,(accepted-balance+19)/20);
                orb.xpValue-=points;
                if (orb.xpValue==0) orb.setDead();
                tag.setInteger("XpMilliBalance",balance+points*20-accepted);
                return true;
            }
        }
        return false;
    }
}
