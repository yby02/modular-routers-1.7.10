package me.desht.modularrouters.interop;

import cpw.mods.fml.common.registry.GameRegistry;
import me.desht.modularrouters.legacy.ModularRouters;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

final class ContainerChecks {
    static void run(WorldServer world, int x, int y, int z) {
        FakePlayer player = FakePlayerFactory.getMinecraft(world);
        player.setPosition(x + 0.5, y + 1, z + 0.5);
        require(world.setBlock(x, y, z, ModularRouters.router), "Router placed");
        Container router = (Container) ModularRouters.gui.getServerGuiElement(0, player, world, x, y, z);
        require(router != null && router.canInteractWith(player), "Real server router container");
        player.inventory.setItemStack(new ItemStack(Items.iron_ingot, 3));
        router.slotClick(1, 0, 0, player);
        require(!router.getSlot(1).getHasStack() && player.inventory.getItemStack().stackSize == 3, "Module slot rejects normal items");
        router.slotClick(10, 0, 0, player);
        require(!router.getSlot(10).getHasStack() && player.inventory.getItemStack().stackSize == 3, "Upgrade slot rejects normal items");
        router.slotClick(0, 0, 0, player);
        require(router.getSlot(0).getStack().stackSize == 3 && player.inventory.getItemStack() == null, "Buffer accepts normal items");

        player.inventory.currentItem = 0;
        ItemStack module = new ItemStack(GameRegistry.findItem("modularrouters", "module"), 1, 11);
        player.inventory.setInventorySlotContents(0, module);
        Container config = (Container) ModularRouters.gui.getServerGuiElement(1, player, world, 0, 0, 0);
        require(config != null && config.canInteractWith(player), "Real module configuration container");
        ItemStack held = new ItemStack(Blocks.cobblestone, 4);
        held.setStackDisplayName("tagged-template");
        player.inventory.setItemStack(held);
        config.slotClick(13, 0, 0, player);
        require(player.inventory.getItemStack() == held && held.stackSize == 4, "Template does not consume cursor items");
        require(config.getSlot(13).getStack().stackSize == 4 && !config.getSlot(13).canTakeStack(player), "Template slot stores a ghost stack");
        player.inventory.setInventorySlotContents(1, held);
        player.inventory.setItemStack(null);
        config.slotClick(13, 1, 0, player);
        require(player.inventory.getItemStack() == null && config.getSlot(13).getStack().stackSize == 5, "Template editing cannot grant real items");
        config.slotClick(13, 0, 2, player);
        require(player.inventory.getCurrentItem() == module && held.stackSize == 4, "Hotbar swap cannot extract template");
        require(config.enchantItem(player, 0) && module.getTagCompound().getInteger("Direction") == 1, "Direction saved to held module");
        NBTTagCompound saved = new NBTTagCompound();
        module.writeToNBT(saved);
        player.inventory.setInventorySlotContents(0, ItemStack.loadItemStackFromNBT(saved));
        Container reopened = (Container) ModularRouters.gui.getServerGuiElement(1, player, world, 0, 0, 0);
        ItemStack pattern = reopened.getSlot(13).getStack();
        require(pattern != null && pattern.stackSize == 5 && ItemStack.areItemStackTagsEqual(held, pattern),
                "Template quantity and item NBT survive reopening");
        require(player.inventory.getCurrentItem().getTagCompound().getInteger("Direction") == 1, "Direction survives item serialization");
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
