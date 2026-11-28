package me.desht.modularrouters.legacy;

import com.google.common.base.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;

import java.util.Arrays;

/** Forge 1.7.10 inventory automation. The side always belongs to the external inventory. */
public final class InventoryAccess {
    private InventoryAccess() {}

    public static IInventory at(World world, int x, int y, int z) {
        if (world == null || !world.blockExists(x, y, z)) return null;
        TileEntity tile = world.getTileEntity(x, y, z);
        if (!(tile instanceof IInventory) || tile.isInvalid()) return null;
        if (tile instanceof TileEntityChest) {
            Block block = world.getBlock(x, y, z);
            if (block instanceof BlockChest) {
                // The vanilla resolver inspects all four neighbours. Never generate a chunk for a transfer.
                if (!world.blockExists(x - 1, y, z) || !world.blockExists(x + 1, y, z)
                        || !world.blockExists(x, y, z - 1) || !world.blockExists(x, y, z + 1)) return null;
                return ((BlockChest) block).func_149951_m(world, x, y, z);
            }
        }
        return (IInventory) tile;
    }

    public static int push(IInventory router, IInventory target, int side, int max, Predicate<ItemStack> filter) {
        return push(router, target, side, max, filter, 0, false);
    }

    public static int push(IInventory router, IInventory target, int side, int max,
                           Predicate<ItemStack> filter, int regulation) {
        return push(router, target, side, max, filter, regulation, false);
    }

    public static int push(IInventory router, IInventory target, int side, int max,
                           Predicate<ItemStack> filter, int regulation, boolean ignoreMeta) {
        if (!usable(router, target, side, max)) return 0;
        ItemStack buffer = router.getStackInSlot(0);
        if (buffer == null || buffer.stackSize <= 0 || (filter != null && !filter.apply(buffer))) return 0;
        if (!ManaMetalLogistics.accepts(target, buffer)) return 0;
        int[] slots = slots(target, side);
        int limit = Math.min(buffer.stackSize, max);
        if (regulation > 0) limit = Math.min(limit, regulation - count(target, slots, buffer, ignoreMeta));
        if (limit <= 0) return 0;
        int moved = 0;
        for (int slot : slots) {
            if (!target.isItemValidForSlot(slot, buffer)) continue;
            if (target instanceof ISidedInventory && !((ISidedInventory) target).canInsertItem(slot, buffer, side)) continue;
            ItemStack present = target.getStackInSlot(slot);
            if (present != null && !stacksTogether(present, buffer)) continue;
            int before = present == null ? 0 : present.stackSize;
            int capacity = Math.min(buffer.getMaxStackSize(), target.getInventoryStackLimit()) - before;
            int added = Math.min(limit - moved, capacity);
            if (added <= 0) continue;
            ItemStack next = (present == null ? buffer : present).copy();
            next.stackSize = before + added;
            target.setInventorySlotContents(slot, next);
            // Virtual input slots can immediately consume the write and present an empty slot again.
            // Physical slots sometimes clamp the actual ItemStack passed to the setter.
            int accepted = added;
            if (target.getStackInSlot(slot) == next) accepted = Math.min(added, next.stackSize - before);
            if (accepted <= 0) continue;
            router.decrStackSize(0, accepted);
            moved += accepted;
            if (moved == limit) break;
        }
        if (moved > 0) {
            target.markDirty();
            router.markDirty();
        }
        return moved;
    }

    public static int pull(IInventory router, IInventory source, int side, int max, Predicate<ItemStack> filter) {
        return pull(router, source, side, max, filter, 0, false);
    }

    public static int pull(IInventory router, IInventory source, int side, int max,
                           Predicate<ItemStack> filter, int regulation) {
        return pull(router, source, side, max, filter, regulation, false);
    }

    public static int pull(IInventory router, IInventory source, int side, int max,
                           Predicate<ItemStack> filter, int regulation, boolean ignoreMeta) {
        return pull(router, source, side, max, filter, regulation, ignoreMeta, false);
    }

    static int pull(IInventory router, IInventory source, int side, int max,
                    Predicate<ItemStack> filter, int regulation, boolean ignoreMeta, boolean regulatedModule) {
        if (!usable(router, source, side, max)) return 0;
        boolean selecting = regulatedModule && router.getStackInSlot(0) == null;
        int[] slots = slots(source, side);
        int moved = 0;
        for (int slot : slots) {
            ItemStack offered = source.getStackInSlot(slot);
            if (offered == null || offered.stackSize <= 0 || (filter != null && !filter.apply(offered))) continue;
            if (source instanceof ISidedInventory && !((ISidedInventory) source).canExtractItem(slot, offered, side)) continue;
            ItemStack buffer = router.getStackInSlot(0);
            if (buffer != null && !stacksTogether(buffer, offered)) continue;
            if (!router.isItemValidForSlot(0, offered)) continue;
            if (selecting && moved == 0 && (long)count(source, slots, offered, ignoreMeta) - max < regulation) continue;
            int before = buffer == null ? 0 : buffer.stackSize;
            int capacity = Math.min(offered.getMaxStackSize(), router.getInventoryStackLimit()) - before;
            int take = Math.min(Math.min(capacity, offered.stackSize), max - moved);
            if (regulation > 0) take = Math.min(take, count(source, slots, offered, ignoreMeta) - regulation);
            if (take <= 0) continue;
            ItemStack extracted = source.decrStackSize(slot, take);
            if (extracted == null || extracted.stackSize <= 0) continue;
            ItemStack next = extracted.copy();
            next.stackSize = before + extracted.stackSize;
            router.setInventorySlotContents(0, next);
            moved += extracted.stackSize;
            if (moved >= max) break;
        }
        if (moved > 0) {
            source.markDirty();
            router.markDirty();
        }
        return moved;
    }

    static boolean canFit(IInventory target,int side,ItemStack stack,int requested) {
        if (target==null || stack==null || requested<=0) return false;
        int remaining=Math.min(stack.stackSize,requested);
        for (int slot:slots(target,side)) {
            if (!target.isItemValidForSlot(slot,stack) || (target instanceof ISidedInventory
                    && !((ISidedInventory)target).canInsertItem(slot,stack,side))) continue;
            ItemStack current=target.getStackInSlot(slot);
            if (current!=null && !stacksTogether(stack,current)) continue;
            remaining-=Math.max(0,Math.min(stack.getMaxStackSize(),target.getInventoryStackLimit())-(current==null?0:current.stackSize));
            if (remaining<=0) return true;
        }
        return false;
    }

    private static boolean usable(IInventory router, IInventory external, int side, int max) {
        return router != null && router.getSizeInventory() > 0 && external != null && external != router
                && side >= 0 && side <= 5 && max > 0;
    }

    private static boolean stacksTogether(ItemStack a, ItemStack b) {
        return a.isItemEqual(b) && ItemStack.areItemStackTagsEqual(a, b);
    }

    private static int count(IInventory inventory, int[] slots, ItemStack exemplar, boolean ignoreMeta) {
        if (slots.length == 0) return 0;
        int stored = DrawerStock.count(inventory, exemplar, ignoreMeta);
        if (stored >= 0) return stored;
        long total = 0;
        for (int slot : slots) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack != null && stack.getItem() == exemplar.getItem()
                    && (ignoreMeta || stack.getItemDamage() == exemplar.getItemDamage())) {
                total += Math.max(0, stack.stackSize);
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    private static int[] slots(IInventory inventory, int side) {
        int size = inventory.getSizeInventory();
        if (!(inventory instanceof ISidedInventory)) {
            int[] result = new int[size];
            for (int i = 0; i < size; i++) result[i] = i;
            return result;
        }
        int[] exposed = ((ISidedInventory) inventory).getAccessibleSlotsFromSide(side);
        if (exposed == null || exposed.length == 0) return new int[0];
        boolean[] seen = new boolean[size];
        int[] valid = new int[Math.min(size, exposed.length)];
        int n = 0;
        for (int slot : exposed) {
            if (slot >= 0 && slot < size && !seen[slot]) {
                seen[slot] = true;
                valid[n++] = slot;
            }
        }
        return n == valid.length ? valid : Arrays.copyOf(valid, n);
    }
}
