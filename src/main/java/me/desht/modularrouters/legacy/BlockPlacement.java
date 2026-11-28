package me.desht.modularrouters.legacy;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemReed;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.world.BlockEvent;
import java.util.ArrayList;
import java.util.List;

final class BlockPlacement {
    private BlockPlacement() {}
    static boolean placeable(ItemStack stack) {
        Item i=stack.getItem();
        return i instanceof ItemBlock || i instanceof ItemReed || i instanceof IPlantable || i==Items.redstone
                || (i==Items.dye && stack.getItemDamage()==3) || i==Items.skull;
    }
    static boolean place(World w,int x,int y,int z,ForgeDirection dir,ItemStack stack,FakePlayer player) {
        if(w.captureBlockSnapshots || !w.getBlock(x,y,z).isReplaceable(w,x,y,z)) return false;
        int original=w.capturedBlockSnapshots.size();
        w.captureBlockSnapshots=true;
        boolean changed=false,commit=false;
        try {
            changed=placeInside(w,x,y,z,dir,stack,player);
        } finally {
            w.captureBlockSnapshots=false;
            List<BlockSnapshot> snapshots=new ArrayList<BlockSnapshot>(w.capturedBlockSnapshots.subList(original,w.capturedBlockSnapshots.size()));
            w.capturedBlockSnapshots.subList(original,w.capturedBlockSnapshots.size()).clear();
            BlockEvent.PlaceEvent event=null;
            try {
                if(changed) {
                    if(snapshots.size()==1) event=ForgeEventFactory.onPlayerBlockPlace(player,snapshots.get(0),dir);
                    if(snapshots.size()>1) event=ForgeEventFactory.onPlayerMultiBlockPlace(player,snapshots,dir);
                    commit=!snapshots.isEmpty() && (event==null || !event.isCanceled());
                }
            } finally {
                if(!commit) {
                    w.restoringBlockSnapshots=true;
                    try { for(int i=snapshots.size()-1;i>=0;i--) snapshots.get(i).restore(true,false); }
                    finally { w.restoringBlockSnapshots=false; }
                } else {
                    for(BlockSnapshot s:snapshots) {
                        Block placed=w.getBlock(s.x,s.y,s.z);
                        if(!placed.hasTileEntity(w.getBlockMetadata(s.x,s.y,s.z))) placed.onBlockAdded(w,s.x,s.y,s.z);
                        w.markAndNotifyBlock(s.x,s.y,s.z,null,s.replacedBlock,placed,s.flag);
                    }
                }
            }
        }
        return commit;
    }
    private static boolean placeInside(World w,int x,int y,int z,ForgeDirection dir,ItemStack stack,FakePlayer p) {
        Item item=stack.getItem();
        int side=dir.ordinal();
        if(item instanceof ItemBlock) {
            Block b=Block.getBlockFromItem(item);
            if(b==Blocks.command_block || !b.canPlaceBlockAt(w,x,y,z)) return false;
            int meta=b.onBlockPlaced(w,x,y,z,side,.5f,.5f,.5f,item.getMetadata(stack.getItemDamage()));
            return ((ItemBlock)item).placeBlockAt(stack,p,w,x,y,z,side,.5f,.5f,.5f,meta);
        }
        if(item==Items.redstone) return Blocks.redstone_wire.canPlaceBlockAt(w,x,y,z) && w.setBlock(x,y,z,Blocks.redstone_wire,0,3);
        if(item==Items.skull || item==Items.dye) {
            for(ForgeDirection support:ForgeDirection.VALID_DIRECTIONS) {
                if(support==ForgeDirection.UP || (item==Items.dye && support.offsetY!=0)) continue;
                int ax=x+support.offsetX,ay=y+support.offsetY,az=z+support.offsetZ;
                if(!w.blockExists(ax,ay,az) || !w.isSideSolid(ax,ay,az,support.getOpposite())) continue;
                if(item==Items.dye && (w.getBlock(ax,ay,az)!=Blocks.log || (w.getBlockMetadata(ax,ay,az)&3)!=3)) continue;
                if(item.onItemUse(stack,p,w,ax,ay,az,support.getOpposite().ordinal(),.5f,.5f,.5f)) return true;
            }
            return false;
        }
        if(item instanceof IPlantable) {
            IPlantable plant=(IPlantable)item;
            Block b=plant.getPlant(w,x,y,z);
            if(b==null || !b.canPlaceBlockAt(w,x,y,z) || !b.canBlockStay(w,x,y,z)) return false;
            if(!w.getBlock(x,y-1,z).canSustainPlant(w,x,y-1,z,ForgeDirection.UP,plant)) return false;
            return w.setBlock(x,y,z,b,plant.getPlantMetadata(w,x,y,z),3);
        }
        if(item instanceof ItemReed) {
            Block b=cpw.mods.fml.relauncher.ReflectionHelper.getPrivateValue(ItemReed.class,(ItemReed)item,"field_150935_a","block","a");
            return b!=null && b.canPlaceBlockAt(w,x,y,z) && w.setBlock(x,y,z,b,0,3);
        }
        return false;
    }
}
