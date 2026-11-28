package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.Loader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** Uses the active slot supplied by the installed offhand mod, retaining vanilla inventory callbacks. */
public final class OffhandSupport {
    private static boolean checked;
    private static Method backhandSlot,battleMode,battleAccepts,battleMainAccepts;
    private static Field battleSets,battleOffset;
    private OffhandSupport() {}
    public static boolean available() {
        if(!checked) {
            checked=true;
            try {
                if(Loader.isModLoaded("backhand")) {
                    Class<?> api=Class.forName("xonin.backhand.api.core.BackhandUtils");
                    backhandSlot=api.getMethod("getOffhandSlot",EntityPlayer.class);
                } else if(Loader.isModLoaded("battlegear2")) {
                    Class<?> inv=Class.forName("mods.battlegear2.api.core.InventoryPlayerBattle");
                    Class<?> api=Class.forName("mods.battlegear2.api.core.BattlegearUtils");
                    battleSets=inv.getField("WEAPON_SETS"); battleOffset=inv.getField("OFFSET");
                    battleAccepts=api.getMethod("isOffHand",ItemStack.class,EntityPlayer.class);
                    battleMainAccepts=api.getMethod("isMainHand",ItemStack.class,ItemStack.class,EntityPlayer.class);
                    battleMode=inv.getMethod("isBattlemode");
                }
            } catch(ReflectiveOperationException ignored) { backhandSlot=null; battleMode=null; }
              catch(LinkageError ignored) { backhandSlot=null; battleMode=null; }
        }
        return backhandSlot!=null || battleMode!=null;
    }
    static int slot(EntityPlayer player) {
        if(!available()) return -1;
        try {
            if(backhandSlot!=null) {
                int n=((Number)backhandSlot.invoke(null,player)).intValue();
                return n>=0 && n<player.inventory.mainInventory.length ? n : -1;
            }
            if(!battleMode.getDeclaringClass().isInstance(player.inventory) || !Boolean.TRUE.equals(battleMode.invoke(player.inventory))) return -1;
            int s=player.inventory.currentItem,base=battleOffset.getInt(null),sets=battleSets.getInt(null);
            return s>=base && s<base+sets ? s+sets : -1;
        } catch(ReflectiveOperationException ignored) { return -1; }
    }
    static boolean heldSlot(EntityPlayer player,int index) {
        if(index<0 || index>=player.inventory.getSizeInventory()) return false;
        return index==player.inventory.currentItem || index==slot(player);
    }
    static int sourceSlot(EntityPlayer player,ItemStack stack) {
        int main=player.inventory.currentItem,off=slot(player);
        if(heldSlot(player,main) && player.inventory.getStackInSlot(main)==stack) return main;
        if(off>=0 && player.inventory.getStackInSlot(off)==stack) return off;
        return main;
    }
    static boolean accepts(EntityPlayer player,ItemStack stack) {
        if(backhandSlot!=null) return true;
        try { return battleMode!=null && Boolean.TRUE.equals(battleAccepts.invoke(null,stack,player))
                && Boolean.TRUE.equals(battleMainAccepts.invoke(null,player.getHeldItem(),stack,player)); }
        catch(ReflectiveOperationException ignored) { return false; }
    }
}
