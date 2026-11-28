package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityReddustFX;
import net.minecraft.world.World;

@SideOnly(Side.CLIENT)
public final class BeamRenderer {
    @SubscribeEvent public void render(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getMinecraft();
        World world=mc.theWorld;
        ModuleEffects.Beam beam;
        while((beam=ModuleEffects.incoming.poll())!=null) {
            if(world==null || world.provider.dimensionId!=beam.dim) continue;
            double x=beam.x+.5,y=beam.y+.5,z=beam.z+.5;
            double dx=beam.endX-x,dy=beam.endY-y,dz=beam.endZ-z;
            int samples=Math.min(96,Math.max(3,(int)(3*Math.sqrt(dx*dx+dy*dy+dz*dz))));
            if(mc.gameSettings.particleSetting==2) samples=Math.min(samples,4);
            float r=Math.max(.001f,((beam.rgb>>16)&255)/255f),g=((beam.rgb>>8)&255)/255f,b=(beam.rgb&255)/255f;
            for(int i=0;i<samples;i++) {
                double t=(i+world.rand.nextDouble())/samples;
                mc.effectRenderer.addEffect(new EntityReddustFX(world,x+t*dx,y+t*dy,z+t*dz,beam.size,r,g,b));
            }
        }
    }
}
