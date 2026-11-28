package me.desht.modularrouters.legacy;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import org.lwjgl.opengl.GL11;

final class AppearanceRenderer implements ISimpleBlockRenderingHandler {
    public int getRenderId() {return ModularRouters.appearanceRenderId;}
    public boolean shouldRender3DInInventory(int modelId) {return true;}
    public boolean renderWorldBlock(IBlockAccess world,int x,int y,int z,Block actual,int id,RenderBlocks renderer) {
        TileEntity tile=world.getTileEntity(x,y,z);
        Block sample=null;
        int meta=0;
        if(tile instanceof RouterTile) {
            RouterTile router=(RouterTile)tile;
            if(!router.camo.isEmpty()) sample=(Block)Block.blockRegistry.getObject(router.camo);
            meta=router.camoMeta;
        } else if(tile instanceof TemplateFrame.Tile) {
            TemplateFrame.Tile frame=(TemplateFrame.Tile)tile;
            sample=frame.block();meta=frame.meta();
        }
        int pass=net.minecraftforge.client.MinecraftForgeClient.getRenderPass();
        if(sample==null || sample==net.minecraft.init.Blocks.air || sample==ModularRouters.router || sample==TemplateFrame.BLOCK || sample.getRenderType()<0) {
            if(pass>0) return false;
            renderer.setRenderBoundsFromBlock(actual);return renderer.renderStandardBlock(actual,x,y,z);
        }
        if(pass>=0 && !sample.canRenderInPass(pass)) return false;
        IBlockAccess access=renderer.blockAccess;
        try {
            // Custom tile renderers can require an instance of their own tile type.
            // Draw the sampled item faces on the router when no such tile exists here.
            if(sample.hasTileEntity(meta)) {
                renderer.setRenderBounds(0,0,0,1,1,1);
                return renderer.renderStandardBlock(actual,x,y,z);
            }
            renderer.blockAccess=new BlockAppearanceAccess(world,tile,sample,meta);
            return renderer.renderBlockByRenderType(sample,x,y,z);
        } finally {
            renderer.blockAccess=access;
            renderer.setRenderBoundsFromBlock(actual);
        }
    }
    public void renderInventoryBlock(Block block,int meta,int model,RenderBlocks renderer) {
        renderer.setRenderBounds(0,0,0,1,1,1);
        Tessellator t=Tessellator.instance;
        GL11.glPushMatrix();GL11.glTranslatef(-.5f,-.5f,-.5f);
        for(int side=0;side<6;side++) {
            net.minecraftforge.common.util.ForgeDirection dir=net.minecraftforge.common.util.ForgeDirection.getOrientation(side);
            IIcon icon=block.getIcon(side,meta);
            t.startDrawingQuads(); t.setNormal(dir.offsetX,dir.offsetY,dir.offsetZ);
            switch(side) {
                case 0:renderer.renderFaceYNeg(block,0,0,0,icon);break;
                case 1:renderer.renderFaceYPos(block,0,0,0,icon);break;
                case 2:renderer.renderFaceZNeg(block,0,0,0,icon);break;
                case 3:renderer.renderFaceZPos(block,0,0,0,icon);break;
                case 4:renderer.renderFaceXNeg(block,0,0,0,icon);break;
                case 5:renderer.renderFaceXPos(block,0,0,0,icon);break;
            }
            t.draw();
        }
        GL11.glPopMatrix();
    }
}
