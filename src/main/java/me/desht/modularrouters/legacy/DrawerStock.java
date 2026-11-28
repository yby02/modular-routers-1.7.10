package me.desht.modularrouters.legacy;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Method;

/** Drawers expose one input window and one output window for a single backing stock. */
final class DrawerStock {
    private static final String API = "com.jaquadro.minecraft.storagedrawers.api.storage.";
    private static final DrawerStock INSTANCE = new DrawerStock();
    private Class<?> group;
    private Method size, enabled, drawerAt, prototype, quantity;

    private DrawerStock() {
        try {
            ClassLoader loader = DrawerStock.class.getClassLoader();
            Class<?> groups = Class.forName(API + "IDrawerGroup", false, loader);
            Class<?> drawers = Class.forName(API + "IDrawer", false, loader);
            size = groups.getMethod("getDrawerCount");
            enabled = groups.getMethod("isDrawerEnabled", int.class);
            drawerAt = groups.getMethod("getDrawer", int.class);
            prototype = drawers.getMethod("getStoredItemPrototype");
            quantity = drawers.getMethod("getStoredItemCount");
            group = groups;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Optional API, absent on a vanilla Forge installation.
        }
    }

    static int count(IInventory inventory, ItemStack sample, boolean ignoreMeta) {
        return INSTANCE.readCount(inventory, sample, ignoreMeta);
    }

    private int readCount(IInventory inventory, ItemStack sample, boolean ignoreMeta) {
        if (group == null || !group.isInstance(inventory)) return -1;
        try {
            long total = 0;
            int drawers = (Integer) size.invoke(inventory);
            for (int i = 0; i < drawers; i++) {
                if (!(Boolean) enabled.invoke(inventory, i)) continue;
                Object drawer = drawerAt.invoke(inventory, i);
                if (drawer == null) continue;
                ItemStack stack = (ItemStack) prototype.invoke(drawer);
                if (stack != null && stack.getItem() == sample.getItem()
                        && (ignoreMeta || stack.getItemDamage() == sample.getItemDamage())) {
                    total += Math.max(0, (Integer) quantity.invoke(drawer));
                }
            }
            return (int) Math.min(Integer.MAX_VALUE, total);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return -1;
        }
    }
}
