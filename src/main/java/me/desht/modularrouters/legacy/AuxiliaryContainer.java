package me.desht.modularrouters.legacy;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

/** Edits hand-held items and the same filter sample inside a module. */
class AuxiliaryContainer extends Container {
    static final int SYNC = 4;
    final EntityPlayer player;
    final ConfigContainer parent;
    final int sourceSlot, nestedSlot, kind, ghostSlots;
    private final InventoryBasic ghosts;
    private final InventoryBasic state = new InventoryBasic("aux.state", false, 1);
    private ItemStack original;

    AuxiliaryContainer(EntityPlayer p, int hotbarSlot) {
        this(p, null, hotbarSlot, -1);
    }

    AuxiliaryContainer(EntityPlayer p, ConfigContainer parent, int sampleIndex) {
        this(p, parent, parent.sourceSlot(), sampleIndex);
    }

    private AuxiliaryContainer(EntityPlayer p, ConfigContainer parent, int sourceSlot, int nestedSlot) {
        this.player=p; this.parent=parent; this.sourceSlot=sourceSlot; this.nestedSlot=nestedSlot;
        original=source();
        if(original==null) throw new IllegalArgumentException("Missing filter or upgrade");
        kind=original.getItem()==ModularRouters.upgrade ? SYNC : original.getItemDamage();
        ghostSlots=kind==0 ? 54 : kind==1 ? 1 : 0;
        ghosts=new InventoryBasic("aux.ghost",false,ghostSlots);
        if(kind==0) loadBulk();
        for(int i=0;i<ghostSlots;i++) {
            addSlotToContainer(new LockedSlot(ghosts,i,kind==1?7:8+i%9*18,19+i/9*18));
        }
        if(ghostSlots>0) {
            int y=kind==0 ? 151 : 162;
            int held=parent==null || !parent.isInstalled() ? sourceSlot : -1;
            for(int row=0;row<3;row++) for(int col=0;col<9;col++) {
                int slot=9+9*row+col;
                addSlotToContainer(slot==held ? new LockedSlot(p.inventory,slot,8+18*col,y+18*row)
                    : new Slot(p.inventory,slot,8+18*col,y+18*row));
            }
            for(int i=0;i<9;i++) addSlotToContainer(i==held ?
                new LockedSlot(p.inventory,i,8+18*i,y+58) : new Slot(p.inventory,i,8+18*i,y+58));
        }
        syncState(original);
        addSlotToContainer(new LockedSlot(state,0,-10000,-10000));
    }

    private ItemStack source() {
        return parent==null ? player.inventory.getStackInSlot(sourceSlot) : parent.filterAt(nestedSlot);
    }
    ItemStack holder() { return player.worldObj.isRemote ? state.getStackInSlot(0) : source(); }
    ItemStack sample() { return ghostSlots>0 ? ghosts.getStackInSlot(0) : null; }

    public boolean canInteractWith(EntityPlayer p) {
        if(p!=player || (parent!=null ? !parent.canInteractWith(p) : !OffhandSupport.heldSlot(p,sourceSlot))) return false;
        ItemStack live=source();
        if(live==null || live.getItem()!=original.getItem() || live.getItemDamage()!=original.getItemDamage()) return false;
        if(!p.worldObj.isRemote && live!=original) {
            if(!ItemStack.areItemStacksEqual(live,original)) return false;
            original=live;
        }
        return true;
    }
    private void save(ItemStack s) {
        if(parent!=null) parent.setFilter(nestedSlot,s);
        original=source();
        syncState(s);
        player.inventory.markDirty();
        detectAndSendChanges();
    }

    private void syncState(ItemStack stack) {
        ItemStack display=stack.copy();
        if(kind==0 && parent!=null && parent.isInstalled() && !player.worldObj.isRemote) {
            Modules.Endpoint target=Modules.sampleTarget(parent.installedRouter(),parent.holder());
            if(target!=null) {
                NBTTagCompound data=new NBTTagCompound();
                data.setString("Name",target.inventory.getInventoryName());
                if(target.inventory instanceof net.minecraft.tileentity.TileEntity) {
                    net.minecraft.tileentity.TileEntity t=(net.minecraft.tileentity.TileEntity)target.inventory;
                    data.setString("Position","("+t.xCoord+", "+t.yCoord+", "+t.zCoord+")");
                }
                Settings.tag(display).setTag("AuxTarget",data);
            }
        }
        state.setInventorySlotContents(0,display);
    }

    private void loadBulk() {
        for(int i=0;i<54;i++) ghosts.setInventorySlotContents(i,null);
        ItemStack s=source();
        if(!s.hasTagCompound()) return;
        NBTTagList rows=s.getTagCompound().getTagList("Filter",10);
        for(int i=0;i<rows.tagCount();i++) {
            NBTTagCompound row=rows.getCompoundTagAt(i);
            int pos=row.getByte("Slot");
            if(pos>=0 && pos<54) ghosts.setInventorySlotContents(pos,ItemStack.loadItemStackFromNBT(row));
        }
    }
    private void saveBulk() {
        NBTTagList rows=new NBTTagList();
        for(int i=0;i<54;i++) {
            ItemStack s=ghosts.getStackInSlot(i);
            if(s==null) continue;
            NBTTagCompound row=s.writeToNBT(new NBTTagCompound());
            row.setByte("Slot",(byte)i);
            rows.appendTag(row);
        }
        ItemStack filter=source();
        Settings.tag(filter).setTag("Filter",rows);
        save(filter);
    }

    public ItemStack slotClick(int index,int button,int mode,EntityPlayer p) {
        if(!canInteractWith(p)) return null;
        if(mode==2 && (parent==null || !parent.isInstalled()) && button==sourceSlot) return null;
        if(index>=0 && index<ghostSlots) {
            if(mode!=0 && mode!=1) return null;
            ItemStack cursor=mode==0?p.inventory.getItemStack():null;
            if(cursor!=null && cursor!=source()) {
                ItemStack sample=cursor.copy(); sample.stackSize=1;
                ghosts.setInventorySlotContents(index,sample);
            } else if(cursor==null) ghosts.setInventorySlotContents(index,null);
            if(!p.worldObj.isRemote && kind==0) saveBulk();
            return null;
        }
        if(index>=0 && index<inventorySlots.size() && inventorySlots.get(index) instanceof LockedSlot) return null;
        return super.slotClick(index,button,mode,p);
    }
    public boolean canDragIntoSlot(Slot slot) { return !(slot instanceof LockedSlot); }
    public ItemStack transferStackInSlot(EntityPlayer p,int index) {
        if(index<ghostSlots || index>=inventorySlots.size() || ghostSlots==0) return null;
        Slot source=(Slot)inventorySlots.get(index);
        if(source instanceof LockedSlot || !source.getHasStack()) return null;
        ItemStack copy=source.getStack().copy(); copy.stackSize=1;
        if(kind==1) ghosts.setInventorySlotContents(0,copy);
        else {
            int empty=-1;
            for(int i=0;i<ghostSlots;i++) {
                ItemStack old=ghosts.getStackInSlot(i);
                if(old==null && empty<0) empty=i;
                if(old!=null && old.isItemEqual(copy) && ItemStack.areItemStackTagsEqual(old,copy)) return null;
            }
            if(empty>=0) {
                ghosts.setInventorySlotContents(empty,copy);
                if(!p.worldObj.isRemote) saveBulk();
            }
        }
        return null;
    }

    static List<String> rows(ItemStack stack,String key) {
        if(key.equals("Mods")) return Settings.modList(stack);
        List<String> result=new ArrayList<String>();
        if(stack.hasTagCompound()) {
            NBTTagList list=stack.getTagCompound().getTagList(key,8);
            for(int i=0;i<list.tagCount();i++) result.add(list.getStringTagAt(i));
        }
        return result;
    }
    private static void storeRows(ItemStack stack,String key,List<String> rows) {
        NBTTagList list=new NBTTagList();
        for(String row:rows) list.appendTag(new NBTTagString(row));
        Settings.tag(stack).setTag(key,list);
    }

    static List<NBTTagCompound> rules(ItemStack stack) {
        List<NBTTagCompound> list=new ArrayList<NBTTagCompound>();
        if(stack.hasTagCompound()) for(int i=0;i<6;i++) {
            String key="Rule"+i;
            if(stack.getTagCompound().hasKey(key,10)) list.add(stack.getTagCompound().getCompoundTag(key));
        }
        return list;
    }
    private static void storeRules(ItemStack stack,List<NBTTagCompound> list) {
        NBTTagCompound tag=Settings.tag(stack);
        for(int i=0;i<6;i++) {
            if(i<list.size()) tag.setTag("Rule"+i,list.get(i));
            else tag.removeTag("Rule"+i);
        }
    }

    public boolean enchantItem(EntityPlayer p,int action) {
        if(p.worldObj.isRemote || !canInteractWith(p)) return false;
        ItemStack stack=source();
        if(action==120 && parent!=null) { parent.reopen(p); return true; }
        if(kind==0 && action>=1 && action<=3) {
            if(action==1) Settings.tag(stack).removeTag("Filter");
            else {
                if(parent==null || !parent.isInstalled()) return false;
                Modules.Endpoint endpoint=Modules.sampleTarget(parent.installedRouter(),parent.holder());
                if(endpoint==null) return false;
                if(action==3) Settings.tag(stack).removeTag("Filter");
                Settings.importSamples(stack,endpoint.inventory,endpoint.side,parent.holder());
            }
            loadBulk();
        } else if(kind==1 && action==4 && sample()!=null) {
            List<String> mods=rows(stack,"Mods");
            String mod=Settings.domain(sample());
            if(mods.size()>=6 || mods.contains(mod)) return false;
            mods.add(mod); storeRows(stack,"Mods",mods); ghosts.setInventorySlotContents(0,null);
        } else if(kind==3 && action==5) {
            NBTTagCompound n=Settings.tag(stack); n.setBoolean("UseAll",!n.getBoolean("UseAll"));
        } else if(kind>=1 && kind<=3 && action>=16 && action<22) {
            int i=action-16;
            if(kind==3) {
                List<NBTTagCompound> rules=rules(stack);
                if(i>=rules.size()) return false;
                rules.remove(i); storeRules(stack,rules);
            } else {
                String key=kind==1?"Mods":"Regex";
                List<String> rows=rows(stack,key);
                if(i>=rows.size()) return false;
                rows.remove(i); storeRows(stack,key,rows);
                int mask=Settings.value(stack,key+"Off",0);
                Settings.tag(stack).setInteger(key+"Off",(mask & ((1<<i)-1)) | ((mask >>> (i+1))<<i));
            }
        } else if(kind>=1 && kind<=3 && action>=32 && action<38) {
            int i=action-32;
            if(kind==3) {
                List<NBTTagCompound> rows=rules(stack);
                if(i>=rows.size()) return false;
                NBTTagCompound r=rows.get(i); r.setBoolean("Enabled",!r.getBoolean("Enabled")); storeRules(stack,rows);
            } else {
                String key=kind==1?"Mods":"Regex";
                if(i>=rows(stack,key).size()) return false;
                Settings.tag(stack).setInteger(key+"Off",Settings.value(stack,key+"Off",0)^(1<<i));
            }
        } else return false;
        save(stack); return true;
    }

    void edit(String value) {
        if(!canInteractWith(player)) return;
        ItemStack s=source();
        boolean close=kind==SYNC && value.startsWith("close:");
        if(close) value=value.substring(6);
        if(kind==2) {
            List<String> rows=rows(s,"Regex");
            if(rows.size()>=6 || value.isEmpty() || value.length()>64) return;
            try { Pattern.compile(value); } catch(PatternSyntaxException e) { return; }
            rows.add(value); storeRows(s,"Regex",rows);
        } else if(kind==3) {
            String[] parts=value.split(",",-1);
            if(parts.length!=3) return;
            try {
                int subject=Integer.parseInt(parts[0]), op=Integer.parseInt(parts[1]), threshold=Integer.parseInt(parts[2]);
                List<NBTTagCompound> rows=rules(s);
                if(rows.size()>=6 || subject<0 || subject>4 || op<0 || op>5 || threshold<0 || threshold>100) return;
                NBTTagCompound rule=new NBTTagCompound();
                rule.setBoolean("Enabled",true); rule.setInteger("Subject",subject);
                rule.setInteger("Comparison",op); rule.setInteger("Threshold",threshold);
                rows.add(rule); storeRules(s,rows);
            } catch(NumberFormatException ignored) { return; }
        } else if(kind==SYNC) {
            int n;
            try { n=Integer.parseInt(value); } catch(NumberFormatException e) { return; }
            if(n<0 || n>=ModularRouters.baseTicks) return;
            Settings.tag(s).setInteger("Phase",n);
        } else return;
        save(s);
        if(close) player.closeScreen();
    }
    private static final class LockedSlot extends Slot {
        LockedSlot(net.minecraft.inventory.IInventory inv,int index,int x,int y){super(inv,index,x,y);}
        public boolean canTakeStack(EntityPlayer p){return false;}
        public boolean isItemValid(ItemStack s){return false;}
    }
}
