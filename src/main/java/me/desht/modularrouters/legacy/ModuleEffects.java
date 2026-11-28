package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.*;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import java.util.concurrent.ArrayBlockingQueue;

final class ModuleEffects {
    static final ArrayBlockingQueue<Beam> incoming=new ArrayBlockingQueue<Beam>(256);
    private static SimpleNetworkWrapper network;

    static void init() {
        if(network!=null) return;
        network=NetworkRegistry.INSTANCE.newSimpleChannel("mr_visuals");
        network.registerMessage(Handler.class,Beam.class,0,Side.CLIENT);
        if(FMLCommonHandler.instance().getSide().isClient())
            FMLCommonHandler.instance().bus().register(new BeamRenderer());
    }
    static void beam(RouterTile tile,int x,int y,int z,int rgb,float size) {
        send(tile,x+.5,y+.5,z+.5,rgb,size);
    }
    static void portal(RouterTile tile) {
        ForgeDirection dir=ForgeDirection.getOrientation(tile.getBlockMetadata()&7);
        send(tile,tile.xCoord+.5+1.2*dir.offsetX,tile.yCoord+.5+(tile.getWorldObj().rand.nextDouble()-.5)*.4,
                tile.zCoord+.5+1.2*dir.offsetZ,0xff00ff,.7f);
    }
    private static void send(RouterTile tile,double x,double y,double z,int rgb,float size) {
        if(tile.upgrade(6)>=2 || network==null) return;
        Beam b=new Beam();
        b.x=tile.xCoord; b.y=tile.yCoord; b.z=tile.zCoord; b.endX=x; b.endY=y; b.endZ=z;
        b.rgb=rgb; b.size=size; b.dim=tile.getWorldObj().provider.dimensionId;
        network.sendToAllAround(b,new NetworkRegistry.TargetPoint(b.dim,b.x+.5,b.y+.5,b.z+.5,32));
    }
    static void puff(RouterTile tile,double x,double y,double z,int count) {
        if(count>0 && tile.upgrade(6)<2 && tile.getWorldObj() instanceof WorldServer)
            ((WorldServer)tile.getWorldObj()).func_147487_a("explode",x,y,z,Math.min(100,count),0,0,0,0);
    }
    public static final class Beam implements IMessage {
        int x,y,z,rgb,dim;
        double endX,endY,endZ;
        float size;
        public Beam() {}
        public void toBytes(ByteBuf b) {
            b.writeInt(dim); b.writeInt(x); b.writeInt(y); b.writeInt(z);
            b.writeDouble(endX); b.writeDouble(endY); b.writeDouble(endZ); b.writeInt(rgb); b.writeFloat(size);
        }
        public void fromBytes(ByteBuf b) {
            dim=b.readInt(); x=b.readInt(); y=b.readInt(); z=b.readInt(); endX=b.readDouble(); endY=b.readDouble(); endZ=b.readDouble();
            rgb=b.readInt(); size=b.readFloat();
        }
    }
    public static final class Handler implements IMessageHandler<Beam,IMessage> {
        public IMessage onMessage(Beam beam,MessageContext ctx) { incoming.offer(beam); return null; }
    }
}
