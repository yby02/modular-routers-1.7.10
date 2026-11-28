package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.util.ForgeDirection;
import java.util.Random;

public final class TemplateFrame extends BlockContainer {
    public static final TemplateFrame BLOCK = new TemplateFrame();
    private TemplateFrame() {
        super(Material.glass);
        setBlockName("template_frame");
        setBlockTextureName("modularrouters:template_frame");
        setHardness(.4f);
    }
    public static void register() {
        GameRegistry.registerBlock(BLOCK,"template_frame");
        GameRegistry.registerTileEntity(Tile.class,"modularrouters:template_frame");
    }
    public TileEntity createNewTileEntity(World world, int meta) { return new Tile(); }
    public Item getItemDropped(int meta, Random random, int fortune) { return null; }
    protected boolean canSilkHarvest() { return false; }
    public boolean isOpaqueCube() { return false; }
    public boolean renderAsNormalBlock() { return true; }
    public int getRenderType() { return ModularRouters.appearanceRenderId; }
    @SideOnly(Side.CLIENT)
    public int getRenderBlockPass() {return 1;}
    @SideOnly(Side.CLIENT)
    public boolean canRenderInPass(int pass) {return pass==0 || pass==1;}

    private static Tile frame(IBlockAccess world, int x, int y, int z) {
        TileEntity t = world.getTileEntity(x,y,z);
        return t instanceof Tile ? (Tile)t : null;
    }

    @SideOnly(Side.CLIENT)
    public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
        Tile t = frame(world,x,y,z);
        Block b = t == null ? null : t.block();
        return b == null ? super.getIcon(side,0) : b.getIcon(side,t.meta());
    }
    public int getLightValue(IBlockAccess world, int x, int y, int z) {
        Tile t = frame(world,x,y,z);
        return t == null || !t.mimic || t.block()==null ? 0 : t.block().getLightValue();
    }
    public void setBlockBoundsBasedOnState(IBlockAccess world,int x,int y,int z) {
        Tile t=frame(world,x,y,z);
        Block b=t==null ? null : t.block();
        if (b==null || b.hasTileEntity(t.meta())) { setBlockBounds(0,0,0,1,1,1); return; }
        b.setBlockBoundsBasedOnState(new BlockAppearanceAccess(world,t,b,t.meta()),x,y,z);
        setBlockBounds((float)b.getBlockBoundsMinX(),(float)b.getBlockBoundsMinY(),(float)b.getBlockBoundsMinZ(),
                (float)b.getBlockBoundsMaxX(),(float)b.getBlockBoundsMaxY(),(float)b.getBlockBoundsMaxZ());
    }
    public net.minecraft.util.AxisAlignedBB getCollisionBoundingBoxFromPool(World world,int x,int y,int z) {
        Tile t=frame(world,x,y,z);
        if (t!=null && t.block()!=null && !t.block().getMaterial().blocksMovement()) return null;
        setBlockBoundsBasedOnState(world,x,y,z);
        return super.getCollisionBoundingBoxFromPool(world,x,y,z);
    }
    public float getBlockHardness(World world,int x,int y,int z) {
        Tile t=frame(world,x,y,z);
        Block b=t==null ? null : t.block();
        return b==null || !t.mimic || b.hasTileEntity(t.meta()) ? super.getBlockHardness(world,x,y,z)
                : b.getBlockHardness(world,x,y,z);
    }
    public float getExplosionResistance(net.minecraft.entity.Entity e,World world,int x,int y,int z,double ex,double ey,double ez) {
        Tile t=frame(world,x,y,z);
        Block b=t==null ? null : t.block();
        return b==null || !t.mimic ? super.getExplosionResistance(e,world,x,y,z,ex,ey,ez) : b.getExplosionResistance(e);
    }
    public boolean canProvidePower() { return true; }
    public int isProvidingWeakPower(IBlockAccess world, int x,int y,int z,int side) {
        return power(world,x,y,z,side,false);
    }
    public int isProvidingStrongPower(IBlockAccess world, int x,int y,int z,int side) {
        return power(world,x,y,z,side,true);
    }
    private static int power(IBlockAccess world, int x,int y,int z,int side,boolean strong) {
        Tile t = frame(world,x,y,z);
        Block b = t==null ? null : t.block();
        if (b==null || !t.mimic || b.hasTileEntity(t.meta()) || !b.canProvidePower()) return 0;
        BlockAppearanceAccess access = new BlockAppearanceAccess(world,t,b,t.meta());
        return strong ? b.isProvidingStrongPower(access,x,y,z,side) : b.isProvidingWeakPower(access,x,y,z,side);
    }

    public static final class Tile extends TileEntity {
        private ItemStack pattern;
        private boolean mimic;
        void configure(ItemStack stack, boolean extended) {
            pattern=stack.copy();
            pattern.stackSize=1;
            mimic=extended;
            markDirty();
            worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);
            worldObj.func_147451_t(xCoord,yCoord,zCoord);
            worldObj.notifyBlocksOfNeighborChange(xCoord,yCoord,zCoord,BLOCK);
        }
        Block block() {
            if (pattern==null) return null;
            Block b=Block.getBlockFromItem(pattern.getItem());
            return b==BLOCK || b==Blocks.air ? null : b;
        }
        int meta() { return pattern == null ? 0 : pattern.getItem().getMetadata(pattern.getItemDamage()); }
        public void writeToNBT(NBTTagCompound tag) {
            super.writeToNBT(tag);
            if (pattern!=null) tag.setTag("Pattern",pattern.writeToNBT(new NBTTagCompound()));
            tag.setBoolean("Mimic",mimic);
        }
        public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            pattern=ItemStack.loadItemStackFromNBT(tag.getCompoundTag("Pattern"));
            mimic=tag.getBoolean("Mimic");
        }
        public Packet getDescriptionPacket() {
            NBTTagCompound tag=new NBTTagCompound();
            writeToNBT(tag);
            return new S35PacketUpdateTileEntity(xCoord,yCoord,zCoord,1,tag);
        }
        public void onDataPacket(NetworkManager manager, S35PacketUpdateTileEntity packet) {
            readFromNBT(packet.func_148857_g());
            worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);
        }
    }

}
