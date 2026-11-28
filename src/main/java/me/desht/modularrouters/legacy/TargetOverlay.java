package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

public final class TargetOverlay {
    // Quad indices into the eight corners, in ForgeDirection order.
    private static final int[][] FACES={{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6},{0,4,6,2},{1,3,7,5}};
    @SubscribeEvent public void render(RenderWorldLastEvent event) {
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.thePlayer==null || mc.renderViewEntity==null) return;
        ItemStack s=mc.thePlayer.getHeldItem();
        if(s==null || s.getItem()!=ModularRouters.module || !RouterItem.targeted(s.getItemDamage()) || !s.hasTagCompound()) return;
        NBTTagList targets=s.getTagCompound().getTagList("Targets",10);
        if(targets.tagCount()==0) return;
        int meta=s.getItemDamage(),color=meta==6?0x95ff5d:meta==7?0x19ff0b:meta==9?0x8080ff:0xb0ff90;
        EntityLivingBase camera=mc.renderViewEntity;
        float partial=event.partialTicks;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT|GL11.GL_CURRENT_BIT);
        GL11.glPushMatrix();
        GL11.glTranslated(-camera.lastTickPosX-(camera.posX-camera.lastTickPosX)*partial,
            -camera.lastTickPosY-(camera.posY-camera.lastTickPosY)*partial,-camera.lastTickPosZ-(camera.posZ-camera.lastTickPosZ)*partial);
        GL11.glDisable(GL11.GL_TEXTURE_2D); GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST); GL11.glDepthMask(false); GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
        Tessellator buffer=Tessellator.instance;
        buffer.startDrawingQuads();
        for(int i=0;i<targets.tagCount();i++) {
            NBTTagCompound t=targets.getCompoundTagAt(i); if(t.getInteger("Dim")!=mc.thePlayer.dimension) continue;
            double x=t.getInteger("X")+.25,y=t.getInteger("Y")+.25,z=t.getInteger("Z")+.25;
            for(int f=0;f<FACES.length;f++) {
                buffer.setColorRGBA_I(color,t.getInteger("Side")==f?224:64);
                for(int corner:FACES[f]) buffer.addVertex(x+(corner&1)*.5,y+((corner>>1)&1)*.5,z+((corner>>2)&1)*.5);
            }
        }
        buffer.draw(); GL11.glPopMatrix(); GL11.glPopAttrib();
    }
}
