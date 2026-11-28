package me.desht.modularrouters.legacy;

import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

class ConfigContainer extends Container {
    final EntityPlayer player;
    private final int selected;
    private final RouterTile router;
    private ItemStack editingStack;
    final int samples,enhancements,templates,firstPlayer;
    final boolean isModule;
    private final InventoryBasic editing;
    ConfigContainer(EntityPlayer p,int selected) {
        this(p,null,selected);
    }
    ConfigContainer(EntityPlayer p,RouterTile router,int selected) {
        this.player=p; this.selected=selected; this.router=router;
        editingStack=holder();
        isModule=editingStack.getItem()==ModularRouters.module;
        int meta=editingStack.getItemDamage();
        samples=isModule || meta==1 ? 9 : (meta==0 ? 54 : 0);
        enhancements=isModule ? 4 : 0;
        templates=isModule && meta==11 ? 9 : 0;
        firstPlayer=samples+enhancements+templates;
        editing=new InventoryBasic("mr.config",false,firstPlayer);
        read("Filter",0,samples); read("Augments",samples,enhancements); read("Template",samples+enhancements,templates);
        for(int i=0;i<samples;i++) addSlotToContainer(new GhostSlot(editing,i,8+i%3*18,17+i/3*18));
        for(int i=0;i<enhancements;i++) addSlotToContainer(new Slot(editing,samples+i,78+(i%2)*18,75+(i/2)*18) {
            public boolean isItemValid(ItemStack s) {
                return holder()!=null && holder().stackSize==1 && s!=null && s.getItem()==ModularRouters.augment && Settings.validAugment(editingStack.getItemDamage(),s.getItemDamage());
            }
        });
        for(int i=0;i<templates;i++) addSlotToContainer(new GhostSlot(editing,samples+enhancements+i,129+(i%3)*18,17+(i/3)*18));
        for(int r=0;r<3;r++) for(int c=0;c<9;c++) {
            int slot=r*9+c+9;
            addSlotToContainer(router==null && slot==selected ? new LockedSlot(p,slot,16+c*18,116+r*18)
                : new Slot(p.inventory,slot,16+c*18,116+r*18));
        }
        for(int c=0;c<9;c++) {
            if(router==null && c==selected) addSlotToContainer(new LockedSlot(p,c,16+c*18,174));
            else addSlotToContainer(new Slot(p.inventory,c,16+c*18,174));
        }
        if(router!=null || selected>=36) addSlotToContainer(new Slot(new InstalledMirror(),0,-10000,-10000) {
            public boolean canTakeStack(EntityPlayer p) {return false;}
            public boolean isItemValid(ItemStack s) {return false;}
        });
    }
    private final class InstalledMirror extends InventoryBasic {
        InstalledMirror() { super("module.sync",false,1); }
        public ItemStack getStackInSlot(int slot) { return holder(); }
        public void setInventorySlotContents(int slot,ItemStack stack) {
            if(player.worldObj.isRemote && stack!=null && stack.getItem()==ModularRouters.module) {
                if(router!=null) router.setInternal(selected,stack);
                else player.inventory.setInventorySlotContents(selected,stack);
                editingStack=stack;
            }
        }
    }
    ItemStack holder() { return router==null ? player.inventory.getStackInSlot(selected) : router.internal(selected); }
    boolean isInstalled() { return router!=null; }
    RouterTile installedRouter() { return router; }
    int sourceSlot() { return selected; }
    ItemStack filterAt(int slot) { return slot>=0 && slot<samples ? editing.getStackInSlot(slot) : null; }
    void setFilter(int slot,ItemStack value) {
        if(slot<0 || slot>=samples || !canInteractWith(player)) return;
        editing.setInventorySlotContents(slot,value);
        write("Filter",0,samples); dirty();
    }
    void reopen(EntityPlayer p) {
        if(!canInteractWith(p)) return;
        if(router==null) p.openGui(ModularRouters.instance,1,p.worldObj,selected,0,0);
        else p.openGui(ModularRouters.instance,19+selected,p.worldObj,router.xCoord,router.yCoord,router.zCoord);
    }
    private void dirty() {
        player.inventory.markDirty();
        if(router!=null) router.markDirty();
    }
    void setOption(String key,float value) {
        if(!canInteractWith(player)) return;
        ConfigOption opt=ConfigOption.find(holder(),key);
        if(opt!=null && opt.set(holder(),value)) { dirty(); detectAndSendChanges(); }
    }
    public void onContainerClosed(EntityPlayer p) {
        if(p instanceof net.minecraft.entity.player.EntityPlayerMP) ModuleSettingPacket.drain((net.minecraft.entity.player.EntityPlayerMP)p,this);
        super.onContainerClosed(p);
    }
    private void read(String key,int start,int count) {
        if(!editingStack.hasTagCompound()) return;
        NBTTagList list=editingStack.getTagCompound().getTagList(key,10);
        for(int i=0;i<list.tagCount();i++) {
            NBTTagCompound t=list.getCompoundTagAt(i); int pos=t.getByte("Slot");
            if(pos>=0 && pos<count) editing.setInventorySlotContents(start+pos,ItemStack.loadItemStackFromNBT(t));
        }
    }
    private void write(String key,int start,int count) {
        if(count==0) return;
        NBTTagList list=new NBTTagList();
        for(int i=0;i<count;i++) {
            ItemStack s=editing.getStackInSlot(start+i);
            if(s!=null && s.stackSize>0) {
                NBTTagCompound t=new NBTTagCompound(); s.writeToNBT(t); t.setByte("Slot",(byte)i); list.appendTag(t);
            }
        }
        Settings.tag(holder()).setTag(key,list);
    }
    private void save() {
        write("Filter",0,samples); write("Augments",samples,enhancements); write("Template",samples+enhancements,templates);
        dirty();
    }
    public boolean canInteractWith(EntityPlayer p) {
        ItemStack s=holder();
        if (p!=player || (router==null ? !OffhandSupport.heldSlot(p,selected) : !router.isUseableByPlayer(p)) || s==null || s.stackSize<=0
                || s.getItem()!=editingStack.getItem() || s.getItemDamage()!=editingStack.getItemDamage()) return false;
        if (!p.worldObj.isRemote && s!=editingStack) {
            // The 1.7.10 right-click packet handler replaces the held stack with an
            // equal copy after opening this container. Bind to that live copy.
            if (router!=null || !ItemStack.areItemStacksEqual(s,editingStack)) return false;
            editingStack=s;
        }
        return true;
    }
    public ItemStack slotClick(int index,int button,int mode,EntityPlayer p) {
        if(!canInteractWith(p) || index>=firstPlayer+36 || (router==null && mode==2 && button==selected)) return null;
        Slot slot=index>=0 && index<inventorySlots.size()?(Slot)inventorySlots.get(index):null;
        if(slot instanceof LockedSlot || index>=samples && index<samples+enhancements && holder().stackSize>1) return null;
        if(slot instanceof GhostSlot) {
            if(index>=samples+enhancements) {
                if(mode==1) {
                    slot.putStack(null);
                    save();
                } else if(mode==0 && (button==0 || button==1)) {
                    ItemStack cursor=p.inventory.getItemStack();
                    ItemStack existing=slot.getStack();
                    if(cursor!=null && (existing==null || !existing.isItemEqual(cursor))) {
                        if(cursor.getItem() instanceof net.minecraft.item.ItemBlock) {
                            net.minecraft.block.Block block=net.minecraft.block.Block.getBlockFromItem(cursor.getItem());
                            int renderType=block.getRenderType();
                            if(renderType<0 || renderType==22) return null;
                        }
                        ItemStack sample=cursor.copy();
                        if(button==1) sample.stackSize=1;
                        slot.putStack(sample);
                    } else if(existing!=null) {
                        ItemStack sample=existing.copy();
                        sample.stackSize=button==1 ? Math.min(sample.getMaxStackSize(),sample.stackSize+1) : sample.stackSize-1;
                        slot.putStack(sample.stackSize>0 ? sample : null);
                    }
                    save();
                }
                return null;
            }
            if(mode==0 || mode==1) {
                ItemStack cursor=p.inventory.getItemStack();
                ItemStack pattern=null;
                if(mode==0 && cursor!=null && cursor!=holder() && (cursor.getItem()!=ModularRouters.filter || isModule)) {
                    pattern=cursor.copy();
                    pattern.stackSize=1;
                }
                slot.putStack(pattern); save();
            }
            return null;
        }
        ItemStack result=super.slotClick(index,button,mode,p);
        if(canInteractWith(p)) save();
        return result;
    }
    public boolean canDragIntoSlot(Slot s) { return !(s instanceof GhostSlot || s instanceof LockedSlot); }
    public ItemStack transferStackInSlot(EntityPlayer p,int i) {
        Slot slot=(Slot)inventorySlots.get(i);
        if(!slot.getHasStack() || slot instanceof GhostSlot || slot instanceof LockedSlot) return null;
        ItemStack s=slot.getStack(), original=s.copy();
        if(i<firstPlayer) {
            if(!mergeItemStack(s,firstPlayer,firstPlayer+27,false)) {
                for(int k=0;k<9 && s.stackSize>0;k++) if(router!=null || k!=selected)
                    mergeItemStack(s,firstPlayer+27+k,firstPlayer+28+k,false);
            }
        } else if(holder().stackSize==1 && enhancements>0 && s.getItem()==ModularRouters.augment && Settings.validAugment(holder().getItemDamage(),s.getItemDamage())) {
            mergeItemStack(s,samples,samples+enhancements,false);
        }
        if(i>=firstPlayer && (s.getItem()!=ModularRouters.augment || holder().stackSize>1)) {
            ItemStack sample=s.copy(); sample.stackSize=1;
            for(int index=0;index<samples;index++) {
                ItemStack existing=filterAt(index);
                if(existing==null || ItemStack.areItemStacksEqual(existing,sample)) {
                    setFilter(index,sample);
                    break;
                }
            }
            // A ghost copy leaves the source unchanged. Returning a stack makes vanilla retry a shift-click.
            return null;
        }
        if(s.stackSize==original.stackSize) return null;
        if(s.stackSize==0) slot.putStack(null); else slot.onSlotChanged();
        save(); return original;
    }
    public boolean enchantItem(EntityPlayer p,int id) {
        if(!canInteractWith(p) || id<0 || id>127) return false;
        if(id==100 && router!=null) {
            p.openGui(ModularRouters.instance,0,p.worldObj,router.xCoord,router.yCoord,router.zCoord);
            return true;
        }
        if(id>=101 && id<=109 && isModule) {
            int sample=id-101;
            ItemStack filter=filterAt(sample);
            if(filter==null || filter.getItem()!=ModularRouters.filter) return false;
            if(router==null) p.openGui(ModularRouters.instance,64+sample,p.worldObj,selected,0,0);
            else p.openGui(ModularRouters.instance,80+(selected-1)*9+sample,p.worldObj,router.xCoord,router.yCoord,router.zCoord);
            return true;
        }
        List<ConfigOption> opts=ConfigOption.forItem(holder());
        int index=id&31;
        if(index>=opts.size()) return false;
        opts.get(index).change(holder(),(id&32)==0?1:-1,(id&64)!=0);
        dirty(); detectAndSendChanges(); return true;
    }
    private static final class GhostSlot extends Slot {
        GhostSlot(InventoryBasic inv,int i,int x,int y) {super(inv,i,x,y);}
        public boolean canTakeStack(EntityPlayer p){return false;}
        public boolean isItemValid(ItemStack s){return false;}
    }
    private static final class LockedSlot extends Slot {
        LockedSlot(EntityPlayer p,int i,int x,int y) {super(p.inventory,i,x,y);}
        public boolean canTakeStack(EntityPlayer p){return false;}
        public boolean isItemValid(ItemStack s){return false;}
    }
}

