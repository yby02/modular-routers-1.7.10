package me.desht.modularrouters.legacy;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.util.ForgeDirection;

final class BlockAppearanceAccess implements IBlockAccess {
    final IBlockAccess world;
    final TileEntity tile;
    final int meta;
    final Block block;
    BlockAppearanceAccess(IBlockAccess world, TileEntity tile, Block block,int meta) { this.world=world; this.tile=tile; this.block=block; this.meta=meta; }
    boolean here(int x,int y,int z) { return x==tile.xCoord && y==tile.yCoord && z==tile.zCoord; }
    public Block getBlock(int x,int y,int z) { return here(x,y,z) ? block : world.getBlock(x,y,z); }
    public TileEntity getTileEntity(int x,int y,int z) { return here(x,y,z) ? null : world.getTileEntity(x,y,z); }
    public int getBlockMetadata(int x,int y,int z) { return here(x,y,z) ? meta : world.getBlockMetadata(x,y,z); }
    public int isBlockProvidingPowerTo(int x,int y,int z,int side) {
        return here(x,y,z) ? block.isProvidingStrongPower(this,x,y,z,side) : world.isBlockProvidingPowerTo(x,y,z,side);
    }
    public boolean isAirBlock(int x,int y,int z) { return !here(x,y,z) && world.isAirBlock(x,y,z); }
    public boolean isSideSolid(int x,int y,int z,ForgeDirection side,boolean fallback) {
        return here(x,y,z) ? block.isSideSolid(this,x,y,z,side) : world.isSideSolid(x,y,z,side,fallback);
    }
    public int getLightBrightnessForSkyBlocks(int x,int y,int z,int min) { return world.getLightBrightnessForSkyBlocks(x,y,z,min); }
    public BiomeGenBase getBiomeGenForCoords(int x,int z) { return world.getBiomeGenForCoords(x,z); }
    public int getHeight() { return world.getHeight(); }
    public boolean extendedLevelsInChunkCache() { return world.extendedLevelsInChunkCache(); }
}
