package me.desht.modularrouters.legacy;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public class RouterBlock extends BlockContainer {
    @SideOnly(Side.CLIENT) private IIcon[][] faces;
    RouterBlock() {
        super(Material.iron);
        setBlockName("item_router"); setCreativeTab(ModularRouters.TAB);
        setHardness(5); setResistance(10); setStepSound(soundTypeMetal);
        setHarvestLevel("pickaxe",0);
    }
    public TileEntity createNewTileEntity(World w,int meta) { return new RouterTile(); }
    private RouterTile tile(IBlockAccess w,int x,int y,int z) {
        TileEntity t=w.getTileEntity(x,y,z); return t instanceof RouterTile ? (RouterTile)t : null;
    }
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister reg) {
        faces=new IIcon[4][2];
        String[] names={"other","front","back","front_active"};
        for(int i=0;i<names.length;i++) for(int j=0;j<2;j++)
            faces[i][j]=reg.registerIcon("modularrouters:router_"+names[i]+"_"+(j==0?"closed":"open"));
        blockIcon=faces[0][0];
    }
    private int face(int side,int meta,boolean active) {
        int facing=meta>=2 && meta<=5?meta:3;
        if(side==facing) return active?3:1;
        return side==ForgeDirection.getOrientation(facing).getOpposite().ordinal()?2:0;
    }
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side,int meta) { return faces[face(side,meta,false)][0]; }
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(IBlockAccess w,int x,int y,int z,int side) {
        RouterTile t=tile(w,x,y,z); int meta=w.getBlockMetadata(x,y,z);
        if(t!=null && !t.camo.isEmpty()) {
            Block b=(Block)Block.blockRegistry.getObject(t.camo);
            if(b!=null && b!=this && b!=net.minecraft.init.Blocks.air) return b.getIcon(side,t.camoMeta);
        }
        return faces[face(side,meta,t!=null && t.active)][t!=null && t.isPortOpen(side)?1:0];
    }
    public void onBlockPlacedBy(World w,int x,int y,int z,EntityLivingBase e,ItemStack s) {
        int[] facings={2,5,3,4}; int f=MathHelper.floor_double(e.rotationYaw*4.0/360.0+0.5)&3;
        w.setBlockMetadataWithNotify(x,y,z,facings[f],2);
        RouterTile t=tile(w,x,y,z);
        if(t!=null) {
            if(s.hasTagCompound()) t.readContents(s.getTagCompound(),1);
            if(e instanceof EntityPlayer) t.setOwner((EntityPlayer)e);
        }
    }
    public boolean rotateBlock(World w,int x,int y,int z,ForgeDirection axis) {
        if(axis!=ForgeDirection.UP && axis!=ForgeDirection.DOWN) return false;
        RouterTile t=tile(w,x,y,z);
        if(t==null || t.upgrade(2)>0) return false;
        return w.setBlockMetadataWithNotify(x,y,z,ForgeDirection.getOrientation(w.getBlockMetadata(x,y,z)).getRotation(axis).ordinal(),3);
    }
    public boolean onBlockActivated(World w,int x,int y,int z,EntityPlayer p,int side,float fx,float fy,float fz) {
        RouterTile t=tile(w,x,y,z);
        if(!p.isSneaking() && !w.isRemote && t!=null) {
            if(t.permitted(p)) p.openGui(ModularRouters.instance,0,w,x,y,z);
            else {
                p.addChatMessage(new net.minecraft.util.ChatComponentTranslation("chatText.security.accessDenied"));
                w.playSoundEffect(x+.5,y+.5,z+.5,"modularrouters:error",1,1);
            }
        }
        return true;
    }
    public boolean removedByPlayer(World w,EntityPlayer p,int x,int y,int z,boolean willHarvest) {
        RouterTile t=tile(w,x,y,z);
        if(t!=null && !t.permitted(p)) return false;
        return willHarvest || super.removedByPlayer(w,p,x,y,z,willHarvest);
    }
    protected boolean canSilkHarvest() { return false; }
    public java.util.ArrayList<ItemStack> getDrops(World w,int x,int y,int z,int meta,int fortune) {
        java.util.ArrayList<ItemStack> drops=new java.util.ArrayList<ItemStack>(1);
        RouterTile t=tile(w,x,y,z);
        if(t!=null) {
            ItemStack stack=new ItemStack(this);
            NBTTagCompound n=new NBTTagCompound(); t.writeContents(n,1);
            if(n.getTagList("Items",10).tagCount()>0 || t.mode!=0 || t.eco) stack.setTagCompound(n);
            drops.add(stack);
        }
        return drops;
    }
    public void harvestBlock(World w,EntityPlayer p,int x,int y,int z,int meta) {
        super.harvestBlock(w,p,x,y,z,meta);
        w.setBlockToAir(x,y,z);
    }
    public void breakBlock(World w,int x,int y,int z,Block old,int meta) {
        RouterTile t=tile(w,x,y,z);
        if(t!=null && !w.isRemote && t.buffer()!=null)
            w.spawnEntityInWorld(new EntityItem(w,x+0.5,y+0.5,z+0.5,t.buffer().copy()));
        w.func_147453_f(x,y,z,old);
        super.breakBlock(w,x,y,z,old,meta);
    }
    public int getRenderType() { return ModularRouters.appearanceRenderId; }
    @SideOnly(Side.CLIENT)
    public int getRenderBlockPass() {return 1;}
    @SideOnly(Side.CLIENT)
    public boolean canRenderInPass(int pass) {return pass==0 || pass==1;}
    public boolean canEntityDestroy(IBlockAccess w,int x,int y,int z,Entity e) {
        RouterTile t=tile(w,x,y,z);
        return (t==null || t.upgrade(7)==0) && super.canEntityDestroy(w,x,y,z,e);
    }
    public boolean canConnectRedstone(IBlockAccess w,int x,int y,int z,int side) {
        RouterTile t=tile(w,x,y,z);return t!=null && t.hasDetector();
    }
    public boolean canProvidePower() { return true; }
    public int isProvidingWeakPower(IBlockAccess w,int x,int y,int z,int side) {
        RouterTile t=tile(w,x,y,z); return t==null?0:t.output(side,false);
    }
    public int isProvidingStrongPower(IBlockAccess w,int x,int y,int z,int side) {
        RouterTile t=tile(w,x,y,z); return t==null?0:t.output(side,true);
    }
    public void onNeighborBlockChange(World w,int x,int y,int z,Block neighbor) {
        RouterTile t=tile(w,x,y,z); if(t!=null) t.powerChanged();
    }
    public boolean hasComparatorInputOverride() { return true; }
    public int getComparatorInputOverride(World w,int x,int y,int z,int side) {
        RouterTile t=tile(w,x,y,z); ItemStack s=t==null?null:t.buffer();
        return s==null ? 0 : 1+14*s.stackSize/Math.max(1,s.getMaxStackSize());
    }
    public float getExplosionResistance(Entity source,World w,int x,int y,int z,double ex,double ey,double ez) {
        RouterTile t=tile(w,x,y,z);
        return t!=null && t.upgrade(7)>0 ? 20000F : super.getExplosionResistance(source,w,x,y,z,ex,ey,ez);
    }
}

