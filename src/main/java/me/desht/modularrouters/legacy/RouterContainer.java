package me.desht.modularrouters.legacy;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

class RouterContainer extends Container {
    final RouterTile tile;
    int mode,eco;
    RouterContainer(final RouterTile tile,EntityPlayer p) {
        this.tile=tile;
        this.mode=tile.mode;
        this.eco=tile.eco?1:0;
        IInventory inv=new Installed(tile);
        addSlotToContainer(new Slot(inv,0,8,40));
        for(int i=0;i<9;i++) addSlotToContainer(new Slot(inv,i+1,8+18*i,72) {
            public int getSlotStackLimit() { return 1; }
            public boolean isItemValid(ItemStack s) { return s!=null && s.getItem()==ModularRouters.module; }
        });
        for(int i=0;i<5;i++) addSlotToContainer(new Slot(inv,10+i,80+18*i,40) {
            public boolean isItemValid(ItemStack s) { return s!=null && s.getItem()==ModularRouters.upgrade; }
        });
        for(int row=0;row<3;row++) for(int col=0;col<9;col++)
            addSlotToContainer(new Slot(p.inventory,9+row*9+col,8+18*col,104+18*row));
        for(int col=0;col<9;col++) addSlotToContainer(new Slot(p.inventory,col,8+18*col,162));
    }
    public boolean canInteractWith(EntityPlayer p) { return tile.isUseableByPlayer(p); }
    public ItemStack transferStackInSlot(EntityPlayer p,int i) {
        Slot slot=(Slot)inventorySlots.get(i);
        if(!slot.getHasStack()) return null;
        ItemStack s=slot.getStack(),original=s.copy();
        boolean ok=i<15 ? mergeItemStack(s,15,51,true) :
            s.getItem()==ModularRouters.module ? installModules(s) :
            s.getItem()==ModularRouters.upgrade ? mergeItemStack(s,10,15,false) :
            mergeItemStack(s,0,1,false);
        if(!ok) return null;
        if(s.stackSize==0) slot.putStack(null); else slot.onSlotChanged();
        slot.onPickupFromSlot(p,s);
        return original;
    }
    private boolean installModules(ItemStack stack) {
        int old=stack.stackSize;
        for(int i=1;i<=9 && stack.stackSize>0;i++) {
            Slot slot=getSlot(i);
            if(!slot.getHasStack() && slot.isItemValid(stack)) slot.putStack(stack.splitStack(1));
        }
        return old!=stack.stackSize;
    }
    public boolean enchantItem(EntityPlayer p,int id) {
        if(!canInteractWith(p)) return false;
        if(id>=20 && id<=28) {
            int slot=id-19;
            ItemStack held=tile.internal(slot);
            if(held==null || held.getItem()!=ModularRouters.module) return false;
            if(!p.worldObj.isRemote) p.openGui(ModularRouters.instance,id,p.worldObj,tile.xCoord,tile.yCoord,tile.zCoord);
            return true;
        }
        if(id==2) tile.mode=(tile.mode+4)%5;
        else if(id==0) tile.mode=(tile.mode+1)%5;
        else if(id==1) tile.eco=!tile.eco;
        else return false;
        tile.markDirty(); detectAndSendChanges(); return true;
    }
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        int value=tile.eco?1:0;
        for(Object o:crafters) {
            ICrafting c=(ICrafting)o;
            if(mode!=tile.mode) c.sendProgressBarUpdate(this,0,tile.mode);
            if(eco!=value) c.sendProgressBarUpdate(this,1,value);
        }
        mode=tile.mode; eco=value;
    }
    public void addCraftingToCrafters(ICrafting c) {
        super.addCraftingToCrafters(c);
        c.sendProgressBarUpdate(this,0,tile.mode); c.sendProgressBarUpdate(this,1,tile.eco?1:0);
    }
    public void updateProgressBar(int id,int value) {
        if(id==0) mode=value; else if(id==1) eco=value;
    }
    private static final class Installed implements IInventory {
        final RouterTile tile;
        Installed(RouterTile tile) { this.tile=tile; }
        public int getSizeInventory(){ return 15; }
        public ItemStack getStackInSlot(int i){ return tile.internal(i); }
        public ItemStack decrStackSize(int i,int n){ return tile.remove(i,n); }
        public ItemStack getStackInSlotOnClosing(int i){ return tile.remove(i,64); }
        public void setInventorySlotContents(int i,ItemStack s){ tile.setInternal(i,s); }
        public int getInventoryStackLimit(){return 64;}
        public void markDirty(){tile.markDirty();}
        public boolean isUseableByPlayer(EntityPlayer p){return tile.isUseableByPlayer(p);}
        public boolean isItemValidForSlot(int i,ItemStack s){
            return i==0 || (s!=null && s.getItem()==(i<10?ModularRouters.module:ModularRouters.upgrade));
        }
        public String getInventoryName(){return tile.getInventoryName();}
        public boolean hasCustomInventoryName(){return false;}
        public void openInventory(){}
        public void closeInventory(){}
    }
}

