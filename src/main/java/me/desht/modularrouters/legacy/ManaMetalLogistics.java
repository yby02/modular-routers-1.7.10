package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.Loader;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import org.apache.logging.log4j.LogManager;

import java.lang.reflect.Method;
import java.util.List;

/** ManaMetal logistics boxes advertise ordinary hopper slots even when sorting input is disabled. */
final class ManaMetalLogistics {
    private static final String ROOT = "project.studio.manametalmod.";
    private final Class<?> boxInterface;
    private final Method canInput;
    private final Method getBoxType;
    private final Method typesForItem;
    private final Method alreadyContains;
    private boolean reported;

    private ManaMetalLogistics() {
        Class<?> box = null;
        Method enabled = null, category = null, classify = null, contains = null;
        if (Loader.isModLoaded("manametalmod")) {
            try {
                ClassLoader loader = ManaMetalLogistics.class.getClassLoader();
                box = Class.forName(ROOT + "api.ILogisticsBox", false, loader);
                enabled = box.getMethod("canInput");
                category = box.getMethod("getBoxType");
                classify = category.getReturnType().getMethod("getTypeFromItem", ItemStack.class);
                contains = Class.forName(ROOT + "MMM", false, loader)
                        .getMethod("findItemStackFromInv", IInventory.class, ItemStack.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                report(e);
            }
        }
        boxInterface = box;
        canInput = enabled;
        getBoxType = category;
        typesForItem = classify;
        alreadyContains = contains;
    }

    private static final ManaMetalLogistics INSTANCE = new ManaMetalLogistics();

    static boolean accepts(IInventory target, ItemStack stack) {
        return INSTANCE.acceptsStack(target, stack);
    }

    private boolean acceptsStack(IInventory target, ItemStack stack) {
        if (boxInterface == null || !boxInterface.isInstance(target)) return true;
        if (alreadyContains == null) return false;
        try {
            if (!Boolean.TRUE.equals(canInput.invoke(target))) return false;
            Enum<?> type = (Enum<?>) getBoxType.invoke(target);
            if (type == null) return false;
            if ("Any".equals(type.name())) return true;
            if ("Other".equals(type.name())) return Boolean.TRUE.equals(alreadyContains.invoke(null, target, stack));
            return ((List<?>) typesForItem.invoke(null, stack)).contains(type);
        } catch (ReflectiveOperationException | LinkageError e) {
            report(e);
            return false;
        }
    }

    private void report(Throwable error) {
        if (!reported) {
            reported = true;
            LogManager.getLogger("ModularRouters").warn("ManaMetal logistics box sorting API unavailable", error);
        }
    }
}
