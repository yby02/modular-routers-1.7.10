package me.desht.modularrouters.interop;

import cpw.mods.fml.common.registry.GameRegistry;
import me.desht.modularrouters.legacy.InventoryAccess;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.oredict.OreDictionary;

import java.lang.reflect.Constructor;

/** Invoked by the isolated Forge server probe with the author's ManaMetalMod jar loaded. */
public final class InventoryChecks {
    private InventoryChecks() {}

    public static void run() throws ReflectiveOperationException {
        Constructor<?> chestConstructor = Class.forName(
                "project.studio.manametalmod.tileentity.TileEntityMetalChest").getConstructor(int.class);
        IInventory openChest = (IInventory) chestConstructor.newInstance(0);
        IInventory protectedChest = (IInventory) chestConstructor.newInstance(1);
        IInventory buffer = new InventoryBasic("Router integration buffer", false, 1);

        ItemStack sample = findManaMetalIngot();
        int stackLimit = sample.getMaxStackSize();
        ItemStack different = tagged(sample, 2, "different");
        ItemStack matching = tagged(sample, stackLimit - 1, "matching");
        ItemStack supplied = tagged(sample, 6, "matching");
        openChest.setInventorySlotContents(0, different);
        openChest.setInventorySlotContents(1, matching);
        buffer.setInventorySlotContents(0, supplied);

        require(InventoryAccess.push(buffer, openChest, 3, 6, null, stackLimit + 5) == 4,
                "open chest stock regulation");
        expect(openChest, 0, different, 2);
        expect(openChest, 1, matching, stackLimit);
        expect(openChest, 2, matching, 3);
        expect(buffer, 0, supplied, 2);

        require(InventoryAccess.pull(buffer, openChest, 0, 6, null, stackLimit + 3) == 2,
                "open chest reserve regulation");
        expect(openChest, 0, different, 2);
        expect(openChest, 1, matching, stackLimit - 2);
        expect(openChest, 2, matching, 3);
        expect(buffer, 0, supplied, 4);

        protectedChest.setInventorySlotContents(0, tagged(sample, 3, "matching"));
        for (int side = 0; side < 6; side++) {
            require(InventoryAccess.push(buffer, protectedChest, side, 1, null) == 0, "protected chest insert");
            require(InventoryAccess.pull(buffer, protectedChest, side, 1, null) == 0, "protected chest extract");
        }
        expect(buffer, 0, supplied, 4);
        expect(protectedChest, 0, supplied, 3);
        checkLogisticsBox(sample);
    }

    private static void checkLogisticsBox(ItemStack sample) throws ReflectiveOperationException {
        Class<?> boxClass = Class.forName("project.studio.manametalmod.tileentity.TileEntityLogisticsBox");
        IInventory box = (IInventory) boxClass.getConstructor().newInstance();
        IInventory buffer = new InventoryBasic("Router integration buffer", false, 1);
        buffer.setInventorySlotContents(0, tagged(sample, 8, "sort"));

        // The native 'Other' mode only accepts an item when a matching stack is already stored.
        require(InventoryAccess.push(buffer, box, 1, 1, null) == 0, "empty Other logistics box");
        box.setInventorySlotContents(0, tagged(sample, 1, "sort"));
        require(InventoryAccess.push(buffer, box, 1, 1, null) == 1, "seeded Other logistics box");

        Class<?> itemType = boxClass.getField("type").getType();
        boxClass.getField("type").set(box, itemType.getField("Weapon").get(null));
        require(InventoryAccess.push(buffer, box, 1, 1, null) == 0, "weapon box refuses ingot");
        boxClass.getField("type").set(box, itemType.getField("Ingot").get(null));
        require(InventoryAccess.push(buffer, box, 1, 1, null) == 1, "ingot box accepts ingot");

        boxClass.getField("type").set(box, itemType.getField("Any").get(null));
        boxClass.getField("canImp").setBoolean(box, false);
        require(InventoryAccess.push(buffer, box, 1, 1, null) == 0, "disabled box input");
        require(InventoryAccess.pull(buffer, box, 1, 1, null) == 1, "disabled input still permits extraction");
    }

    private static ItemStack findManaMetalIngot() {
        for (String ore : new String[]{"ingotMana", "ingotCopper", "ingotTin", "ingotCobalt"}) {
            for (ItemStack stack : OreDictionary.getOres(ore)) {
                GameRegistry.UniqueIdentifier name = GameRegistry.findUniqueIdentifierFor(stack.getItem());
                if (name != null && "manametalmod".equals(name.modId) && stack.getMaxStackSize() >= 8) {
                    return stack;
                }
            }
        }
        throw new AssertionError("Missing stackable ingot registered by ManaMetalMod");
    }

    private static ItemStack tagged(ItemStack base, int amount, String value) {
        ItemStack tagged = base.copy();
        tagged.stackSize = amount;
        if (!tagged.hasTagCompound()) tagged.setTagCompound(new NBTTagCompound());
        tagged.getTagCompound().setString("RouterProbe", value);
        return tagged;
    }

    private static void expect(IInventory inventory, int slot, ItemStack sample, int count) {
        ItemStack actual = inventory.getStackInSlot(slot);
        require(actual != null && actual.stackSize == count && sample.isItemEqual(actual)
                && ItemStack.areItemStackTagsEqual(sample, actual), "slot " + slot + " quantity, identity or NBT");
    }

    private static void require(boolean passed, String detail) {
        if (!passed) throw new AssertionError("ManaMetal inventory check failed: " + detail);
    }
}
