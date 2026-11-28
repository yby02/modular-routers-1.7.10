package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.player.EntityPlayerMP;

/** Window-scoped numeric edits; installed and held modules share the same validation path. */
public final class ModuleSettingPacket implements IMessage {
    private int window, key;
    private float value;
    private static final Map<EntityPlayerMP, Map<Integer,ModuleSettingPacket>> pending = new ConcurrentHashMap<EntityPlayerMP, Map<Integer,ModuleSettingPacket>>();
    public ModuleSettingPacket() {}
    ModuleSettingPacket(int window,int key,float value) { this.window=window; this.key=key; this.value=value; }
    public void fromBytes(ByteBuf buf) { window=buf.readUnsignedByte(); key=buf.readUnsignedByte(); value=buf.readFloat(); }
    public void toBytes(ByteBuf buf) { buf.writeByte(window); buf.writeByte(key); buf.writeFloat(value); }
    public static final class Handler implements IMessageHandler<ModuleSettingPacket,IMessage> {
        public IMessage onMessage(ModuleSettingPacket packet, MessageContext ctx) {
            if(packet.key>=ConfigOption.MODULE_KEYS.length || Float.isNaN(packet.value) || Float.isInfinite(packet.value)) return null;
            EntityPlayerMP player=ctx.getServerHandler().playerEntity;
            synchronized(pending) {
                Map<Integer,ModuleSettingPacket> edits=pending.get(player);
                if(edits==null) {edits=new LinkedHashMap<Integer,ModuleSettingPacket>(); pending.put(player,edits);}
                edits.put(packet.key,packet);
            }
            return null;
        }
    }
    static void drain(EntityPlayerMP player, ConfigContainer config) {
        Map<Integer,ModuleSettingPacket> edits;
        synchronized(pending) { edits=pending.remove(player); }
        if(config==null || edits==null || !config.canInteractWith(player)) return;
        for(ModuleSettingPacket edit:edits.values()) {
            if(edit.window==config.windowId) config.setOption(ConfigOption.MODULE_KEYS[edit.key],edit.value);
        }
    }
    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e) {
        if(e.phase==TickEvent.Phase.END && e.player instanceof EntityPlayerMP && pending.containsKey(e.player))
            drain((EntityPlayerMP)e.player,e.player.openContainer instanceof ConfigContainer?(ConfigContainer)e.player.openContainer:null);
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e) { pending.remove(e.player); }
    static void register() {
        FilterText.CHANNEL.registerMessage(Handler.class,ModuleSettingPacket.class,2,Side.SERVER);
        FMLCommonHandler.instance().bus().register(new ModuleSettingPacket());
    }
}
