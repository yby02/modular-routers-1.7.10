package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.*;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

public class FilterText implements IMessage {
    static final SimpleNetworkWrapper CHANNEL=NetworkRegistry.INSTANCE.newSimpleChannel("mr17-filter");
    private static final Map<EntityPlayerMP,List<FilterText>> pending=new LinkedHashMap<EntityPlayerMP,List<FilterText>>();
    private int window;
    private final String[] lines=new String[6];
    public FilterText() {}
    FilterText(int window,String[] values) {
        this.window=window;
        System.arraycopy(values,0,lines,0,lines.length);
    }
    FilterText(int window,String value) {
        this(window,new String[]{value,"","","","",""});
    }
    public void fromBytes(ByteBuf buf) {
        window=buf.readUnsignedByte();
        for(int i=0;i<lines.length;i++) {
            int bytes=buf.readUnsignedShort();
            if(bytes>256 || bytes>buf.readableBytes()) throw new IllegalArgumentException("Filter text length");
            lines[i]=buf.toString(buf.readerIndex(),bytes,StandardCharsets.UTF_8);
            buf.skipBytes(bytes);
            if(lines[i].length()>64) throw new IllegalArgumentException("Filter expression length");
        }
    }
    public void toBytes(ByteBuf buf) {
        buf.writeByte(window);
        for(String s:lines) {
            byte[] bytes=s.getBytes(StandardCharsets.UTF_8);
            buf.writeShort(bytes.length); buf.writeBytes(bytes);
        }
    }
    public static class Handler implements IMessageHandler<FilterText,IMessage> {
        public IMessage onMessage(FilterText m,MessageContext ctx) {
            EntityPlayerMP player=ctx.getServerHandler().playerEntity;
            synchronized(pending) {
                List<FilterText> messages=pending.get(player);
                if(messages==null) { messages=new ArrayList<FilterText>(); pending.put(player,messages); }
                if(messages.size()<32) messages.add(m);
            }
            return null;
        }
    }
    static void register() {
        CHANNEL.registerMessage(Handler.class,FilterText.class,0,Side.SERVER);
        FMLCommonHandler.instance().bus().register(new FilterText());
    }
    @SubscribeEvent
    public void update(TickEvent.ServerTickEvent tick) {
        if(tick.phase!=TickEvent.Phase.START) return;
        Map<EntityPlayerMP,List<FilterText>> queued;
        synchronized(pending) {
            if(pending.isEmpty()) return;
            queued=new LinkedHashMap<EntityPlayerMP,List<FilterText>>(pending);
            pending.clear();
        }
        for(Map.Entry<EntityPlayerMP,List<FilterText>> entry:queued.entrySet())
            for(FilterText message:entry.getValue()) apply(entry.getKey(),message);
    }
    private static void apply(EntityPlayerMP p,FilterText m) {
            if(p.isDead || p.openContainer.windowId!=m.window) return;
            if(p.openContainer instanceof AuxiliaryContainer) {
                ((AuxiliaryContainer)p.openContainer).edit(m.lines[0]);
                return;
            }
            if(!(p.openContainer instanceof ConfigContainer)) return;
            ConfigContainer c=(ConfigContainer)p.openContainer;
            ItemStack s=c.holder();
            if(!c.canInteractWith(p) || !RouterTile.isType(s,ModularRouters.filter,2)) return;
            NBTTagList list=new NBTTagList();
            for(String line:m.lines) if(!line.isEmpty()) list.appendTag(new NBTTagString(line));
            Settings.tag(s).setTag("Regex",list);
            p.inventory.markDirty(); c.detectAndSendChanges();
    }
}

