package me.desht.modularrouters.legacy;

import java.lang.reflect.Method;
import net.minecraft.item.ItemStack;

/** Reads the optional CoFH RF item interface used by many 1.7.10 tech mods. */
final class EnergyInspection {
    private static final Class<?> api;
    private static final Method stored,capacity;
    static {
        Class<?> type=null;
        Method get=null,max=null;
        try {
            type=Class.forName("cofh.api.energy.IEnergyContainerItem",false,EnergyInspection.class.getClassLoader());
            get=type.getMethod("getEnergyStored",ItemStack.class);
            max=type.getMethod("getMaxEnergyStored",ItemStack.class);
        } catch(ReflectiveOperationException absent) { type=null; }
        api=type; stored=get; capacity=max;
    }
    static int percent(ItemStack s) {
        if(api==null || !api.isInstance(s.getItem())) return -1;
        try {
            long value=((Number)stored.invoke(s.getItem(),s)).longValue();
            long max=((Number)capacity.invoke(s.getItem(),s)).longValue();
            return max==0 ? 0 : (int)(value*100/max);
        } catch(ReflectiveOperationException unsupported) { return -1; }
    }
}

