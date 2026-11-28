package me.desht.modularrouters.legacy;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public class RouterBlockItem extends ItemBlock {
    public RouterBlockItem(Block block) { super(block); }
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack,EntityPlayer player,List lines,boolean advanced) {
        if(!stack.hasTagCompound()) return;
        NBTTagList installed=stack.getTagCompound().getTagList("Items",10);
        List<String> modules=new ArrayList<String>();
        int[] counts=new int[ModularRouters.upgrade.names.length];
        for(int i=0;i<installed.tagCount();i++) {
            NBTTagCompound entry=installed.getCompoundTagAt(i);
            ItemStack s=ItemStack.loadItemStackFromNBT(entry);
            if(s==null) continue;
            if(s.getItem()==ModularRouters.module) modules.add("§b• "+s.getDisplayName());
            if(s.getItem()==ModularRouters.upgrade && s.getItemDamage()>=0 && s.getItemDamage()<counts.length)
                counts[s.getItemDamage()]+=s.stackSize;
        }
        lines.add(I18n.format("itemText.misc.routerConfigured"));
        lines.add(I18n.format("itemText.misc.moduleCount",modules.size()));
        lines.addAll(modules);
        for(int i=0;i<counts.length;i++) if(counts[i]>0)
            lines.add(I18n.format("itemText.misc.upgradeCount",new ItemStack(ModularRouters.upgrade,1,i).getDisplayName(),counts[i]));
    }
}
