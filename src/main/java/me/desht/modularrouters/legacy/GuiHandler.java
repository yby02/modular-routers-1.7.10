package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.network.IGuiHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public class GuiHandler implements IGuiHandler {
    Container container(int id,EntityPlayer p,World w,int x,int y,int z) {
        if(id==1 || id>=64 && id<=72) {
            if(!OffhandSupport.heldSlot(p,x)) return null;
            ItemStack held=p.inventory.getStackInSlot(x);
            if(held==null) return null;
            if(held.getItem()==ModularRouters.module)
                return editor(p,new ConfigContainer(p,x),id==1?-1:id-64);
            if(id==1 && (held.getItem()==ModularRouters.filter || RouterTile.isType(held,ModularRouters.upgrade,4)))
                return new AuxiliaryContainer(p,x);
            return null;
        }
        if(!(id==0 || id>=20 && id<=28 || id>=80 && id<=160) || !w.blockExists(x,y,z)) return null;
        TileEntity te=w.getTileEntity(x,y,z);
        if(!(te instanceof RouterTile)) return null;
        RouterTile router=(RouterTile)te;
        if(!router.isUseableByPlayer(p)) return null;
        if(id==0) return new RouterContainer(router,p);
        int slot=id<80?id-19:1+(id-80)/9;
        ItemStack module=router.internal(slot);
        if(module==null || module.getItem()!=ModularRouters.module) return null;
        return editor(p,new ConfigContainer(p,router,slot),id<80?-1:(id-80)%9);
    }
    private Container editor(EntityPlayer p,ConfigContainer parent,int sample) {
        if(sample<0) return parent;
        ItemStack filter=parent.filterAt(sample);
        return filter!=null && filter.getItem()==ModularRouters.filter ? new AuxiliaryContainer(p,parent,sample) : null;
    }
    public Object getServerGuiElement(int id,EntityPlayer p,World w,int x,int y,int z) { return container(id,p,w,x,y,z); }
    public Object getClientGuiElement(int id,EntityPlayer p,World w,int x,int y,int z) { return null; }
}
