package me.desht.modularrouters.legacy;

import java.util.Arrays;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** Constructs only the public tooltip fields allowed for this viewer. */
public final class WailaReadout {
    private WailaReadout() {}

    public static NBTTagCompound forPlayer(EntityPlayerMP viewer,RouterTile tile) {
        NBTTagCompound result=new NBTTagCompound();
        if(viewer==null || tile==null || tile.getWorldObj()==null || viewer.worldObj!=tile.getWorldObj()
                || tile.getWorldObj().isRemote) return result;
        result.setInteger("X",tile.xCoord); result.setInteger("Y",tile.yCoord); result.setInteger("Z",tile.zCoord);
        result.setInteger("Dim",tile.getWorldObj().provider.dimensionId);
        if(!tile.permitted(viewer)) { result.setBoolean("Denied",true); return result; }
        result.setInteger("Mode",tile.mode);
        int[] modules=new int[9], directions=new int[9];
        int count=0;
        for(int i=1;i<=9;i++) {
            ItemStack module=tile.internal(i);
            if(module!=null && module.getItem()==ModularRouters.module) {
                modules[count]=module.getItemDamage(); directions[count]=Settings.value(module,"Direction",0); count++;
            }
        }
        result.setIntArray("Modules",Arrays.copyOf(modules,count));
        result.setIntArray("Directions",Arrays.copyOf(directions,count));
        int[] upgrades=new int[8];
        for(int i=0;i<upgrades.length;i++) upgrades[i]=tile.upgrade(i);
        result.setIntArray("Upgrades",upgrades);
        return result;
    }
}
