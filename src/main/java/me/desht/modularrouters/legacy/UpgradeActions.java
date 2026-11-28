package me.desht.modularrouters.legacy;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

/** Hand interactions for upgrades and bulk inventory sampling. */
final class UpgradeActions {
    private UpgradeActions() {}

    static boolean handlesBlock(ItemStack stack, EntityPlayer player, World world, int x, int y, int z) {
        if (!player.isSneaking()) return false;
        if (RouterTile.isType(stack, ModularRouters.filter, 0)) {
            IInventory inventory = InventoryAccess.at(world, x, y, z);
            return inventory != null && inventory.isUseableByPlayer(player);
        }
        return RouterTile.isType(stack, ModularRouters.upgrade, 2) || RouterTile.isType(stack, ModularRouters.upgrade, 3);
    }

    static boolean useBlock(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side) {
        if (world.isRemote || !handlesBlock(stack, player, world, x, y, z)) return false;
        if (stack.getItem() == ModularRouters.filter) {
            int count = Settings.importSamples(stack, InventoryAccess.at(world, x, y, z), side);
            feedback(player, true, "chatText.misc.inventoryMerged", count, stack.getDisplayName());
        } else if (stack.getItemDamage() == 2) {
            created(stack, player);
            feedback(player, true, "itemText.security.owner", player.getCommandSenderName());
        } else {
            Block block = world.getBlock(x, y, z);
            int meta = world.getBlockMetadata(x, y, z);
            if (block == ModularRouters.router || block.getRenderType() < 0 || Item.getItemFromBlock(block) == null) {
                sound(player, false);
                return true;
            }
            NBTTagCompound tag = Settings.tag(stack);
            tag.setString("CamoBlock", Block.blockRegistry.getNameForObject(block));
            tag.setInteger("CamoMeta", meta);
            feedback(player, true, "itemText.camouflage.held", new ItemStack(block, 1, meta).getDisplayName());
        }
        player.inventory.markDirty();
        return true;
    }

    static boolean useEntity(ItemStack stack, EntityPlayer player, EntityLivingBase entity) {
        if (!RouterTile.isType(stack, ModularRouters.upgrade, 2) || !(entity instanceof EntityPlayer)) return false;
        if (player.worldObj.isRemote) return true;
        EntityPlayer target = (EntityPlayer) entity;
        String id = target.getUniqueID().toString();
        NBTTagCompound tag = Settings.tag(stack), allowed = tag.getCompoundTag("Players");
        String result;
        if (player.isSneaking()) {
            result = allowed.hasKey(id) ? "REMOVED" : "NOT_PRESENT";
            allowed.removeTag(id);
        } else if (allowed.hasKey(id)) result = "ALREADY_ADDED";
        else if (allowed.func_150296_c().size() >= 6) result = "FULL";
        else {
            allowed.setString(id, target.getCommandSenderName());
            result = "ADDED";
        }
        tag.setTag("Players", allowed);
        player.inventory.markDirty();
        feedback(player, result.equals("ADDED") || result.equals("REMOVED"), "chatText.security." + result, target.getCommandSenderName());
        return true;
    }

    static void created(ItemStack stack, EntityPlayer player) {
        if (!RouterTile.isType(stack, ModularRouters.upgrade, 2)) return;
        NBTTagCompound tag = Settings.tag(stack);
        tag.setString("AllowedPlayer", player.getUniqueID().toString());
        tag.setString("OwnerName", player.getCommandSenderName());
    }

    static boolean rightClick(ItemStack stack, EntityPlayer player, World world) {
        if (stack.getItem() != ModularRouters.filter && !RouterTile.isType(stack, ModularRouters.upgrade, 4)) return false;
        if (!world.isRemote) {
            if (stack.getItem() == ModularRouters.upgrade && player.isSneaking()) {
                int phase = world.rand.nextInt(Math.max(1, ModularRouters.baseTicks));
                Settings.tag(stack).setInteger("Phase", phase);
                player.inventory.markDirty();
                feedback(player, true, "itemText.sync.tuning", phase);
            } else player.openGui(ModularRouters.instance, 1, world, OffhandSupport.sourceSlot(player,stack), 0, 0);
        }
        return true;
    }

    private static void feedback(EntityPlayer player, boolean ok, String key, Object... args) {
        if(!(player instanceof net.minecraft.entity.player.EntityPlayerMP)
                || ((net.minecraft.entity.player.EntityPlayerMP)player).playerNetServerHandler!=null)
            player.addChatMessage(new ChatComponentTranslation(key, args));
        sound(player, ok);
    }

    private static void sound(EntityPlayer player, boolean ok) {
        player.worldObj.playSoundEffect(player.posX, player.posY, player.posZ, "modularrouters:" + (ok ? "success" : "error"), 1, ok ? 1.5F : 1);
    }
}
