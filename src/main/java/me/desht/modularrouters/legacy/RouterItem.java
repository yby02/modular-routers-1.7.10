package me.desht.modularrouters.legacy;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

public class RouterItem extends Item {
    final String kind;
    final String[] names;
    @SideOnly(Side.CLIENT) private IIcon[] icons;

    RouterItem(String kind, String[] names) {
        this.kind = kind;
        this.names = names;
        setHasSubtypes(true);
        setMaxDamage(0);
        setCreativeTab(ModularRouters.TAB);
    }
    private int index(int meta) { return meta >= 0 && meta < names.length ? meta : 0; }
    public String getUnlocalizedName(ItemStack s) { return "item." + names[index(s.getItemDamage())] + "_" + kind; }
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister reg) {
        icons = new IIcon[names.length];
        for (int i=0; i<names.length; i++) icons[i] = reg.registerIcon(ModularRouters.ID + ":" + kind + "/" + names[i] + "_" + kind);
    }
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamage(int meta) { return icons[index(meta)]; }
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void getSubItems(Item item, CreativeTabs tab, List list) {
        for (int i=0; i<names.length; i++) list.add(new ItemStack(this,1,i));
    }
    static boolean targeted(int meta) { return meta==6 || meta==7 || meta==9 || meta==17; }
    public int getItemStackLimit(ItemStack stack) {
        return this==ModularRouters.module && stack.hasTagCompound() &&
            stack.getTagCompound().getTagList("Augments",10).tagCount()>0 ? 1 : super.getItemStackLimit(stack);
    }
    @SideOnly(Side.CLIENT)
    public boolean hasEffect(ItemStack s) {
        if((RouterTile.isType(s,ModularRouters.module,4) || RouterTile.isType(s,ModularRouters.module,10)) && s.hasTagCompound()) {
            ItemStack pick=ItemStack.loadItemStackFromNBT(s.getTagCompound().getCompoundTag("Pickaxe"));
            if(pick!=null && pick.isItemEnchanted()) return true;
        }
        return super.hasEffect(s);
    }
    public int getMaxItemUseDuration(ItemStack stack) { return 1; }
    private boolean binds(ItemStack s,EntityPlayer p,World w,int x,int y,int z) {
        return this==ModularRouters.module && p.isSneaking() && (s.getItemDamage()==13
            || targeted(s.getItemDamage()) && InventoryAccess.at(w,x,y,z)!=null);
    }
    public boolean onItemUseFirst(ItemStack s, EntityPlayer p, World w, int x,int y,int z,int side,float hx,float hy,float hz) {
        if(UpgradeActions.useBlock(s,p,w,x,y,z,side)) return true;
        if(!w.isRemote && this==ModularRouters.module && targeted(s.getItemDamage()) && InventoryAccess.at(w,x,y,z)==null) {
            onItemRightClick(s,w,p);
            w.markBlockForUpdate(x,y,z);
            return true;
        }
        if(w.isRemote || !binds(s,p,w,x,y,z)) return false;
        if(s.getItemDamage()==13) {
            setOwner(s,p);
            p.addChatMessage(new ChatComponentTranslation("itemText.security.owner",p.getCommandSenderName()));
        } else bind(s,p,w,x,y,z,side);
        p.inventory.markDirty();
        return true;
    }
    public boolean onItemUse(ItemStack s,EntityPlayer p,World w,int x,int y,int z,int side,float hx,float hy,float hz) {
        return this==ModularRouters.module && targeted(s.getItemDamage()) && InventoryAccess.at(w,x,y,z)==null
            || binds(s,p,w,x,y,z) || UpgradeActions.handlesBlock(s,p,w,x,y,z);
    }
    static String targetName(NBTTagCompound t) {
        return t.getString("Name")+" ["+t.getInteger("X")+", "+t.getInteger("Y")+", "+t.getInteger("Z")
            +", "+net.minecraftforge.common.util.ForgeDirection.getOrientation(t.getInteger("Side")).name()+", DIM "+t.getInteger("Dim")+"]";
    }
    private static void bind(ItemStack s,EntityPlayer p,World w,int x,int y,int z,int side) {
        NBTTagCompound n=Settings.tag(s),t=new NBTTagCompound();
        t.setInteger("X",x); t.setInteger("Y",y); t.setInteger("Z",z);
        t.setInteger("Dim",w.provider.dimensionId); t.setInteger("Side",side);
        t.setString("Name",w.getBlock(x,y,z).getLocalizedName());
        NBTTagList targets=n.getTagList("Targets",10);
        if(s.getItemDamage()==17) {
            boolean remove=false;
            for(int i=0;i<targets.tagCount();i++) {
                NBTTagCompound a=targets.getCompoundTagAt(i);
                if(a.getInteger("Dim")==w.provider.dimensionId && a.getInteger("Side")==side &&
                    a.getInteger("X")==x && a.getInteger("Y")==y && a.getInteger("Z")==z) {
                    targets.removeTag(i); remove=true; break;
                }
            }
            if(!remove && targets.tagCount()>=8) {
                p.addChatMessage(new ChatComponentTranslation("chatText.misc.tooManyTargets",8));
                w.playSoundEffect(p.posX,p.posY,p.posZ,"modularrouters:error",1,1.3F); return;
            }
            if(!remove) targets.appendTag(t);
            p.addChatMessage(new ChatComponentTranslation("chatText.misc."+(remove?"targetRemoved":"targetAdded"),targetName(t),targets.tagCount(),8));
        } else {
            targets=new NBTTagList(); targets.appendTag(t);
            p.addChatMessage(new ChatComponentTranslation("chatText.misc.targetSet",targetName(t)));
        }
        n.setTag("Targets",targets);
        w.playSoundEffect(p.posX,p.posY,p.posZ,"modularrouters:success",1,1.3F);
    }
    static String validate(ItemStack s,int dim,int x,int y,int z,NBTTagCompound t,boolean checkBlock) {
        int tx=t.getInteger("X"),ty=t.getInteger("Y"),tz=t.getInteger("Z"),td=t.getInteger("Dim");
        double dx=(double)x-tx,dy=(double)y-ty,dz=(double)z-tz,r=Modules.range(s);
        if(s.getItemDamage()!=7 && (dim!=td || dx*dx+dy*dy+dz*dz>r*r)) return "OUT_OF_RANGE";
        if(checkBlock) {
            World dest=net.minecraftforge.common.DimensionManager.getWorld(td);
            if(dest==null || !dest.blockExists(tx,ty,tz)) return "NOT_LOADED";
            if(InventoryAccess.at(dest,tx,ty,tz)==null) return "NOT_INVENTORY";
        }
        return "OK";
    }
    public boolean onEntitySwing(net.minecraft.entity.EntityLivingBase e,ItemStack s) {
        if(this!=ModularRouters.module || !targeted(s.getItemDamage()) ||
            !(e instanceof net.minecraft.entity.player.EntityPlayerMP) || e.isSneaking() || !s.hasTagCompound()) return false;
        EntityPlayer p=(EntityPlayer)e;
        long now=p.worldObj.getTotalWorldTime();
        if(p.getEntityData().hasKey("mrTargetSwing") && now-p.getEntityData().getLong("mrTargetSwing")<5) return false;
        p.getEntityData().setLong("mrTargetSwing",now);
        NBTTagList targets=s.getTagCompound().getTagList("Targets",10);
        for(int i=0;i<targets.tagCount();i++) {
            NBTTagCompound t=targets.getCompoundTagAt(i);
            String result=validate(s,p.dimension,net.minecraft.util.MathHelper.floor_double(p.posX),
                net.minecraft.util.MathHelper.floor_double(p.posY),net.minecraft.util.MathHelper.floor_double(p.posZ),t,true);
            p.addChatMessage(new ChatComponentTranslation("chatText.misc.target",targetName(t))
                .appendText("  ").appendSibling(new ChatComponentTranslation("chatText.targetValidation."+result)));
        }
        return true;
    }
    public boolean itemInteractionForEntity(ItemStack s,EntityPlayer p,net.minecraft.entity.EntityLivingBase target) {
        return UpgradeActions.useEntity(s,p,target);
    }
    private static void setOwner(ItemStack s,EntityPlayer p) {
        Settings.tag(s).setString("PlayerId",p.getUniqueID().toString());
        Settings.tag(s).setString("PlayerName",p.getCommandSenderName());
    }
    public void onCreated(ItemStack s,World w,EntityPlayer p) {
        if(w.isRemote) return;
        if(this==ModularRouters.module && s.getItemDamage()==13) setOwner(s,p);
        UpgradeActions.created(s,p);
    }
    public ItemStack onItemRightClick(ItemStack s, World w, EntityPlayer p) {
        if(UpgradeActions.rightClick(s,p,w) || w.isRemote || this!=ModularRouters.module) return s;
        if(!p.isSneaking()) {
            if(s.getItemDamage()==13 && (!s.hasTagCompound() || !s.getTagCompound().hasKey("PlayerId"))) setOwner(s,p);
            p.openGui(ModularRouters.instance,1,w,OffhandSupport.sourceSlot(p,s),0,0);
        } else if(targeted(s.getItemDamage()) && s.getItemDamage()!=17 && s.hasTagCompound() && s.getTagCompound().hasKey("Targets")) {
            s.getTagCompound().removeTag("Targets"); p.inventory.markDirty();
            p.addChatMessage(new ChatComponentTranslation("chatText.misc.targetCleared"));
            w.playSoundEffect(p.posX,p.posY,p.posZ,"modularrouters:success",1,1.1F);
        }
        return s;
    }
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack s, EntityPlayer p, List list, boolean advanced) {
        RouterTooltips.add(s,p,list);
    }
}
