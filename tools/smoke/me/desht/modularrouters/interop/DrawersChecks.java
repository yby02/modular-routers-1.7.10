package me.desht.modularrouters.interop;

import cpw.mods.fml.common.registry.GameRegistry;
import me.desht.modularrouters.legacy.InventoryAccess;
import net.minecraft.item.ItemBlock;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Method;

/** A real drawer's input window remains empty while it still has room for one full stack. */
public final class DrawersChecks {
    private DrawersChecks() {}

    public static void run(WorldServer world, int x, int y, int z) throws ReflectiveOperationException {
        ItemStack block = GameRegistry.findItemStack("StorageDrawers", "fullDrawers1", 1);
        if (block == null || !((ItemBlock) block.getItem()).placeBlockAt(block, FakePlayerFactory.getMinecraft(world),
                world, x, y, z, 1, 0.5F, 0.5F, 0.5F, 0)) throw new AssertionError("Missing single drawer");
        IInventory target = InventoryAccess.at(world, x, y, z);
        Object drawer = target.getClass().getMethod("getDrawer", int.class).invoke(target, 0);
        Method quantity = drawer.getClass().getMethod("getStoredItemCount");
        IInventory buffer = new InventoryBasic("Router integration buffer", false, 1);
        int side = 1;
        buffer.setInventorySlotContents(0, new ItemStack(Items.iron_ingot, 64));
        int pushed = InventoryAccess.push(buffer, target, side, 64, null);
        require(pushed == 64 && buffer.getStackInSlot(0) == null && (Integer) quantity.invoke(drawer) == 64,
                "initial input must consume exactly 64 items");
        buffer.setInventorySlotContents(0, new ItemStack(Items.iron_ingot, 48));
        require(InventoryAccess.push(buffer, target, side, 48, null, 100) == 36, "restock past virtual stack limit");
        require(buffer.getStackInSlot(0).stackSize == 12 && (Integer) quantity.invoke(drawer) == 100, "after restock");
        require(InventoryAccess.pull(buffer, target, side, 45, null, 80) == 20, "reserve past virtual stack limit");
        require(buffer.getStackInSlot(0).stackSize == 32 && (Integer) quantity.invoke(drawer) == 80, "after extraction");
    }

    private static void require(boolean pass, String message) {
        if (!pass) throw new AssertionError("Storage Drawers inventory check failed: " + message);
    }
}
