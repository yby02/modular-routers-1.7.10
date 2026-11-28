package me.desht.modularrouters.legacy;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.world.World;

@SideOnly(Side.CLIENT)
public class ClientGuiHandler extends GuiHandler {
    public Object getClientGuiElement(int id,EntityPlayer p,World w,int x,int y,int z) {
        Container c=container(id,p,w,x,y,z);
        if(c instanceof RouterContainer) return new RouterScreen((RouterContainer)c);
        if(c instanceof ConfigContainer && ((ConfigContainer)c).isModule) return new ModuleScreen((ConfigContainer)c);
        return c==null ? null : SpecialItemGui.create(c,p,w,id,x,y,z);
    }

    private static final class RouterScreen extends LegacyRouterGui {
        RouterScreen(RouterContainer container) { super(container); }
    }
    private static final class ModuleScreen extends LegacyModuleGui {
        ModuleScreen(ConfigContainer container) { super(container); }
    }
}
