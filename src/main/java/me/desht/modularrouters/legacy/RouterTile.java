package me.desht.modularrouters.legacy;

import com.mojang.authlib.GameProfile;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

public class RouterTile extends TileEntity implements ISidedInventory {
    // Only the buffer is a public inventory slot. Machines ignoring ISidedInventory
    // must never be able to pull the installed modules and upgrades.
    private final ItemStack[] contents=new ItemStack[15];
    private static final int[] BUFFER={0};
    private final int[] signals=new int[6], strongSignals=new int[6];
    private final int[] pending=new int[6], pendingStrong=new int[6];
    private NBTTagCompound extra=new NBTTagCompound();
    public NBTTagCompound getExtraData() { return extra; }
    private GameProfile owner;
    private boolean running;
    private int lastPower;
    private long lastPulse=Long.MIN_VALUE/2, lastRun=Long.MIN_VALUE/2;
    private int openMask, activeTimer;
    private boolean detector;
    int mode, idleTicks;
    boolean eco, active;
    String camo="";
    int camoMeta;

    public ItemStack buffer() { return contents[0]; }
    public void setBuffer(ItemStack s) { setInternal(0,s); }
    public GameProfile owner() { return owner; }
    void setOwner(EntityPlayer p) { owner=p.getGameProfile(); markDirty(); }
    public ItemStack internal(int i) { return i>=0 && i<contents.length ? contents[i] : null; }
    public void setInternal(int i,ItemStack s) {
        if(i<0 || i>=contents.length) return;
        boolean wasMuted=i>=10 && upgrade(6)>=3;
        contents[i]=s!=null && s.stackSize>0 ? s : null;
        if(i>=10) {
            updateCamo();
            if(wasMuted!=(upgrade(6)>=3) && worldObj!=null && !worldObj.isRemote) worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);
        }
        markDirty();
    }
    private void updateCamo() {
        ItemStack s=firstUpgrade(3);
        String key=s!=null && s.hasTagCompound() ? s.getTagCompound().getString("CamoBlock") : "";
        int meta=s!=null && s.hasTagCompound() ? s.getTagCompound().getInteger("CamoMeta") : 0;
        if(!key.equals(camo) || meta!=camoMeta) {
            camo=key; camoMeta=meta;
            if(worldObj!=null) worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);
        }
    }
    ItemStack firstUpgrade(int meta) {
        for(int i=10;i<15;i++) if(isType(contents[i],ModularRouters.upgrade,meta)) return contents[i];
        return null;
    }
    static boolean isType(ItemStack s,RouterItem item,int meta) {
        return s!=null && s.getItem()==item && s.getItemDamage()==meta;
    }
    public int upgrade(int meta) {
        int count=0;
        for(int i=10;i<15;i++) if(isType(contents[i],ModularRouters.upgrade,meta)) count+=contents[i].stackSize;
        return count;
    }
    public ForgeDirection side(ItemStack module) {
        int dir=module.hasTagCompound()?module.getTagCompound().getInteger("Direction"):0;
        return absoluteSide(dir);
    }
    private ForgeDirection absoluteSide(int dir) {
        ForgeDirection front=ForgeDirection.getOrientation(getBlockMetadata() & 7);
        if(front.ordinal()<2 || front==ForgeDirection.UNKNOWN) front=ForgeDirection.NORTH;
        switch(dir) {
            case 1:return ForgeDirection.DOWN;
            case 2:return ForgeDirection.UP;
            case 3:return front.getRotation(ForgeDirection.UP);
            case 4:return front.getRotation(ForgeDirection.DOWN);
            case 5:return front;
            case 6:return front.getOpposite();
            default:return ForgeDirection.UNKNOWN;
        }
    }
    public boolean isPortOpen(int absoluteForgeSide) {
        for(int dir=1;dir<=6;dir++) if ((openMask & (1<<dir))!=0 && absoluteSide(dir).ordinal()==absoluteForgeSide) return true;
        return false;
    }
    public boolean hasDetector() { return detector; }
    private void refreshPorts() {
        int mask=0;
        boolean detect=false;
        for(int i=1;i<=9;i++) {
            ItemStack mod=contents[i];
            if(mod==null || mod.getItem()!=ModularRouters.module) continue;
            int dir=mod.hasTagCompound()?mod.getTagCompound().getInteger("Direction"):0;
            if(dir>=1 && dir<=6) mask|=1<<dir;
            detect|=mod.getItemDamage()==12;
        }
        if(mask!=openMask || detect!=detector) {
            openMask=mask; detector=detect;
            if(worldObj!=null && !worldObj.isRemote) worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);
        }
    }
    @Override public void markDirty() {
        super.markDirty();
        if(worldObj==null || !worldObj.isRemote) refreshPorts();
    }
    public int fluidRate() {
        return (int)Math.min(RouterConfig.fluidMaxTransferRate,
                (long)RouterConfig.fluidBaseTransferRate+(long)RouterConfig.mBperFluidUpgrade*upgrade(5));
    }
    void sound(double x,double y,double z,String name,float volume,float pitch) {
        if(upgrade(6)==0) worldObj.playSoundEffect(x,y,z,name,volume,pitch);
    }
    private int interval() {
        return Math.max(ModularRouters.minTicks,ModularRouters.baseTicks - ModularRouters.ticksPerUpgrade*upgrade(1));
    }
    static boolean enabled(int mode,boolean powered,boolean pulse) {
        return mode==0 || (mode==1 && !powered) || (mode==2 && powered) || (mode==4 && pulse);
    }
    int incomingPower() {
        int max=0;
        for(ForgeDirection face:ForgeDirection.VALID_DIRECTIONS) {
            int side=face.ordinal();
            if(extra.getInteger("Extruder10_"+side)>0 || extra.getInteger("Extruder11_"+side)>0) continue;
            max=Math.max(max,worldObj.getIndirectPowerLevelTo(xCoord+face.offsetX,yCoord+face.offsetY,zCoord+face.offsetZ,side));
            if(max>=15) break;
        }
        return max;
    }
    void powerChanged() {
        if(worldObj==null || worldObj.isRemote || running) return;
        int powered=incomingPower();
        boolean rising=powered>lastPower;
        lastPower=powered;
        if(rising && (mode==4 || (mode==0 && hasPulseModule())) && worldObj.getTotalWorldTime()-lastPulse>=interval()) {
            lastPulse=worldObj.getTotalWorldTime();
            run(true);
        }
    }
    private boolean hasPulseModule() {
        for(int i=1;i<=9;i++) {
            ItemStack s=contents[i];
            if(s!=null && s.hasTagCompound() && s.getTagCompound().getInteger("RedstoneMode")==4 && Settings.augment(s,4)>0) return true;
        }
        return false;
    }
    public void updateEntity() {
        if(worldObj.isRemote) return;
        powerChanged();
        long time=worldObj.getTotalWorldTime();
        int interval=interval();
        if(mode==4 && activeTimer>0 && --activeTimer==0 && active) {
            active=false; worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);
        }
        if(eco) idleTicks=active ? 0 : Math.min(RouterConfig.ecoTimeout,idleTicks+1);
        else idleTicks=0;
        if(eco && idleTicks>=RouterConfig.ecoTimeout) interval=RouterConfig.lowPowerTickRate;
        ItemStack sync=firstUpgrade(4);
        int phase=sync!=null ? (sync.hasTagCompound()?sync.getTagCompound().getInteger("Phase"):0) : xCoord*31+yCoord*5+zCoord;
        if(mode!=4 && time!=lastRun && (time-phase)%interval==0) run(false);
    }
    private void run(boolean pulse) {
        lastRun=worldObj.getTotalWorldTime();
        running=true;
        try {
            Arrays.fill(pending,0); Arrays.fill(pendingStrong,0);
            boolean worked=false;
            int stack=upgrade(0);
            boolean runNow=enabled(mode,pulse || lastPower>0,pulse);
            if(runNow) {
                for(int i=1;i<=9;i++) {
                    ItemStack s=contents[i];
                    if(s==null || s.getItem()!=ModularRouters.module) continue;
                    int type=s.getItemDamage();
                    int rs=Settings.augment(s,4)>0 ? Settings.tag(s).getInteger("RedstoneMode") : 0;
                    if(type!=10 && type!=11 && !enabled(rs,pulse || lastPower>0,pulse)) continue;
                    int count=Settings.augment(s,6);
                    if(Modules.execute(this,s,1<<Math.min(6,count>0?count:stack))) {
                        worked=true;
                        if(Settings.tag(s).getBoolean("Terminate")) break;
                    }
                }
            }
            boolean changed=(runNow || !detector) && (!Arrays.equals(signals,pending) || !Arrays.equals(strongSignals,pendingStrong));
            if(changed) {
                int[] oldStrong=strongSignals.clone();
                System.arraycopy(pending,0,signals,0,6); System.arraycopy(pendingStrong,0,strongSignals,0,6);
                worldObj.notifyBlocksOfNeighborChange(xCoord,yCoord,zCoord,getBlockType());
                for(ForgeDirection face:ForgeDirection.VALID_DIRECTIONS) if(oldStrong[face.ordinal()]!=strongSignals[face.ordinal()])
                    worldObj.notifyBlocksOfNeighborChange(xCoord+face.offsetX,yCoord+face.offsetY,zCoord+face.offsetZ,getBlockType());
            }
            if(active!=worked) { active=worked; worldObj.markBlockForUpdate(xCoord,yCoord,zCoord); }
            if(pulse && worked) activeTimer=interval();
            if(worked) idleTicks=0;
            if(worked || changed) markDirty();
        } finally { running=false; }
    }
    public void signal(ForgeDirection side,int level,boolean strong) {
        int value=Math.max(0,Math.min(15,level));
        for(int i=0;i<6;i++) if(side==ForgeDirection.UNKNOWN || i==side.ordinal()) {
            pending[i]=value;
            pendingStrong[i]=strong ? value : 0;
        }
    }
    int output(int mcSide,boolean strong) {
        int i=ForgeDirection.getOrientation(mcSide).getOpposite().ordinal();
        return detector && i<6 ? (strong?strongSignals[i]:signals[i]) : 0;
    }
    public boolean permitted(EntityPlayer p) {
        if((worldObj!=null && worldObj.isRemote) || upgrade(2)==0) return true;
        if(isOverride(p.getHeldItem())) return true;
        int offhand=OffhandSupport.slot(p);
        if(offhand>=0 && isOverride(p.inventory.getStackInSlot(offhand))) return true;
        boolean restricted=false;
        for(int i=10;i<15;i++) {
            ItemStack upgrade=contents[i];
            if(!isType(upgrade,ModularRouters.upgrade,2) || !upgrade.hasTagCompound()) continue;
            NBTTagCompound tag=upgrade.getTagCompound();
            UUID id=validId(tag.getString("AllowedPlayer"));
            if(id!=null) {
                if(id.equals(p.getUniqueID())) return true;
                restricted=true;
            }
            for(Object key:tag.getCompoundTag("Players").func_150296_c()) {
                UUID other=validId((String)key);
                if(other!=null) {
                    if(other.equals(p.getUniqueID())) return true;
                    restricted=true;
                }
            }
        }
        return !restricted;
    }
    private static boolean isOverride(ItemStack stack) { return stack!=null && stack.getItem()==ModularRouters.overrideCard; }
    private static UUID validId(String s) {
        try { UUID id=UUID.fromString(s); return id.toString().equalsIgnoreCase(s) ? id : null; }
        catch(IllegalArgumentException invalid) { return null; }
    }
    public int getSizeInventory() { return 1; }
    public ItemStack getStackInSlot(int i) { return i==0 ? buffer() : null; }
    public ItemStack decrStackSize(int i,int n) { return i==0 ? remove(0,n) : null; }
    ItemStack remove(int i,int n) {
        ItemStack s=internal(i);
        if(s==null || n<=0) return null;
        if(s.stackSize<=n) { setInternal(i,null); return s; }
        ItemStack result=s.splitStack(n); markDirty(); return result;
    }
    public ItemStack getStackInSlotOnClosing(int i) { return i==0 ? remove(0,64) : null; }
    public void setInventorySlotContents(int i,ItemStack s) { if(i==0) setBuffer(s); }
    public String getInventoryName() { return "tile.item_router.name"; }
    public boolean hasCustomInventoryName() { return false; }
    public int getInventoryStackLimit() { return 64; }
    public boolean isUseableByPlayer(EntityPlayer p) {
        return worldObj.getTileEntity(xCoord,yCoord,zCoord)==this && p.getDistanceSq(xCoord+0.5,yCoord+0.5,zCoord+0.5)<=64 && permitted(p);
    }
    public void openInventory() {}
    public void closeInventory() {}
    public boolean isItemValidForSlot(int i,ItemStack s) { return i==0; }
    public int[] getAccessibleSlotsFromSide(int side) { return BUFFER; }
    public boolean canInsertItem(int slot,ItemStack s,int side) { return slot==0; }
    public boolean canExtractItem(int slot,ItemStack s,int side) { return slot==0; }

    void writeContents(NBTTagCompound n,int start) {
        NBTTagList list=new NBTTagList();
        for(int i=start;i<contents.length;i++) if(contents[i]!=null) {
            NBTTagCompound t=new NBTTagCompound(); contents[i].writeToNBT(t);
            t.setByte("Slot",(byte)i); list.appendTag(t);
        }
        n.setTag("Items",list); n.setInteger("Mode",mode); n.setBoolean("Eco",eco);
    }
    void readContents(NBTTagCompound n,int start) {
        Arrays.fill(contents,start,contents.length,null);
        NBTTagList list=n.getTagList("Items",10);
        for(int i=0;i<list.tagCount();i++) {
            NBTTagCompound t=list.getCompoundTagAt(i); int slot=t.getByte("Slot");
            if(slot>=start && slot<contents.length) contents[slot]=ItemStack.loadItemStackFromNBT(t);
        }
        mode=n.getInteger("Mode"); eco=n.getBoolean("Eco"); updateCamo(); refreshPorts();
    }
    public void writeToNBT(NBTTagCompound n) {
        super.writeToNBT(n); writeContents(n,0); n.setTag("Extra",extra);
        if(owner!=null) { n.setString("OwnerId",owner.getId().toString()); n.setString("OwnerName",owner.getName()); }
        n.setInteger("Powered",lastPower); n.setIntArray("Signals",signals); n.setIntArray("StrongSignals",strongSignals);
    }
    public void readFromNBT(NBTTagCompound n) {
        super.readFromNBT(n); readContents(n,0); extra=n.getCompoundTag("Extra");
        if(n.hasKey("OwnerId")) try { owner=new GameProfile(UUID.fromString(n.getString("OwnerId")),n.getString("OwnerName")); }
        catch(IllegalArgumentException ignored) { owner=null; }
        lastPower=n.getInteger("Powered");
        if(n.getIntArray("Signals").length==6) System.arraycopy(n.getIntArray("Signals"),0,signals,0,6);
        if(n.getIntArray("StrongSignals").length==6) System.arraycopy(n.getIntArray("StrongSignals"),0,strongSignals,0,6);
    }
    public Packet getDescriptionPacket() {
        NBTTagCompound n=new NBTTagCompound(); n.setString("Camo",camo); n.setInteger("Meta",camoMeta);
        n.setBoolean("Active",active && upgrade(6)<3); n.setInteger("OpenMask",openMask); n.setBoolean("Detector",detector);
        return new S35PacketUpdateTileEntity(xCoord,yCoord,zCoord,1,n);
    }
    public void onDataPacket(NetworkManager net,S35PacketUpdateTileEntity pkt) {
        NBTTagCompound n=pkt.func_148857_g(); camo=n.getString("Camo"); camoMeta=n.getInteger("Meta"); active=n.getBoolean("Active");
        openMask=n.getInteger("OpenMask"); detector=n.getBoolean("Detector");
        worldObj.markBlockRangeForRenderUpdate(xCoord,yCoord,zCoord,xCoord,yCoord,zCoord);
    }
}

