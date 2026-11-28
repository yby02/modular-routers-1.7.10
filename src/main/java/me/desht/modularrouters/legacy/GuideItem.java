package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

public final class GuideItem extends Item {
    @SideOnly(Side.CLIENT) private net.minecraft.util.IIcon pageIcon;
    GuideItem() {
        setUnlocalizedName("GuideBook"); setTextureName("modularrouters:book_base"); setCreativeTab(ModularRouters.TAB); setMaxStackSize(1);
    }
    public ItemStack onItemRightClick(ItemStack s,World w,EntityPlayer p) {
        if(w.isRemote) show(); return s;
    }
    @SideOnly(Side.CLIENT) private void show() { ClientGuide.open(null,null); }
    @SideOnly(Side.CLIENT) public void registerIcons(net.minecraft.client.renderer.texture.IIconRegister r) {
        super.registerIcons(r); pageIcon=r.registerIcon("modularrouters:book_page");
    }
    @SideOnly(Side.CLIENT) public boolean requiresMultipleRenderPasses() {return true;}
    @SideOnly(Side.CLIENT) public net.minecraft.util.IIcon getIconFromDamageForRenderPass(int meta,int pass) {
        return pass==0 ? itemIcon : pageIcon;
    }
    @SideOnly(Side.CLIENT) public int getColorFromItemStack(ItemStack stack,int pass) {return pass==0 ? 0x00ffff : 0xffffff;}
    public static final class Starter {
        @SubscribeEvent public void login(PlayerLoggedInEvent e) {
            EntityPlayer player=e.player;
            if(!RouterConfig.startWithGuide || player.worldObj.isRemote) return;
            NBTTagCompound data=player.getEntityData(), persisted=data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
            if(persisted.getBoolean("modularrouters:guidebook")) return;
            ItemStack book=new ItemStack(ModularRouters.guide);
            if(!player.inventory.addItemStackToInventory(book)) player.dropPlayerItemWithRandomChoice(book,false);
            persisted.setBoolean("modularrouters:guidebook",true);
            data.setTag(EntityPlayer.PERSISTED_NBT_TAG,persisted);
        }
    }
}
