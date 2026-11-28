package me.desht.modularrouters.legacy;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S2EPacketCloseWindow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayerFactory;

/** Focused checks for sorted bulk sampling and immediate save/close of sync tuning. */
public final class AuxiliaryFinalChecks {
    private AuxiliaryFinalChecks() {}
    public static void run(WorldServer world,int x,int y,int z) throws Exception {
        require(world.isAirBlock(x,y,z),"fixture needs air");
        EntityPlayerMP player=FakePlayerFactory.get(world,new GameProfile(
                UUID.nameUUIDFromBytes("router-filter-probe".getBytes("UTF-8")),"RouterFilterProbe"));
        int held=player.inventory.currentItem;
        ItemStack before=player.inventory.getStackInSlot(held);
        Container previous=player.openContainer;
        NetHandlerPlayServer previousHandler=player.playerNetServerHandler;
        boolean sneaking=player.isSneaking();
        final int[] closes={0};
        try {
            player.playerNetServerHandler=new NetHandlerPlayServer(MinecraftServer.getServer(),new NetworkManager(false),player) {
                @Override public void sendPacket(Packet packet) { if(packet instanceof S2EPacketCloseWindow) closes[0]++; }
            };
            player.setPosition(x+0.5D,y+0.5D,z+1.5D);
            player.setSneaking(true);
            world.setBlock(x,y,z,Blocks.chest);
            IInventory chest=(IInventory)world.getTileEntity(x,y,z);
            chest.setInventorySlotContents(0,new ItemStack(ModularRouters.filter,1,1));
            chest.setInventorySlotContents(1,new ItemStack(Items.wheat,13));
            chest.setInventorySlotContents(2,new ItemStack(Items.apple));
            chest.setInventorySlotContents(3,new ItemStack(Items.wheat,3));
            ItemStack bulk=new ItemStack(ModularRouters.filter,1,0);
            player.inventory.setInventorySlotContents(held,bulk);
            require(UpgradeActions.useBlock(bulk,player,world,x,y,z,1),"sneak use real chest");
            NBTTagList rows=bulk.getTagCompound().getTagList("Filter",10);
            require(rows.tagCount()==3 && chest.getStackInSlot(1).stackSize==13 && chest.getStackInSlot(3).stackSize==3,"unique ghost samples");
            String lastDomain="",lastName="";
            for(int i=0;i<3;i++) {
                ItemStack sample=ItemStack.loadItemStackFromNBT(rows.getCompoundTagAt(i));
                String domain=Settings.domain(sample),name=sample.getDisplayName();
                require(domain.compareTo(lastDomain)>0 || (domain.equals(lastDomain) && name.compareTo(lastName)>=0),"domain/name ordering");
                require(sample.stackSize==1 && rows.getCompoundTagAt(i).getByte("Slot")==i,"packed sample slots");
                lastDomain=domain; lastName=name;
            }
            require(ItemStack.loadItemStackFromNBT(rows.getCompoundTagAt(2)).getItem()==ModularRouters.filter,"smart filter as an ordinary sample");

            ItemStack sync=new ItemStack(ModularRouters.upgrade,3,4);
            player.inventory.setInventorySlotContents(held,sync);
            Container container=new AuxiliaryContainer(player,held);
            container.windowId=33; player.openContainer=container;
            int wanted=Math.max(0,ModularRouters.baseTicks-1);
            FilterText encoded=new FilterText(33,"close:"+wanted), decoded=new FilterText();
            ByteBuf wire=Unpooled.buffer();
            try { encoded.toBytes(wire); decoded.fromBytes(wire); } finally { wire.release(); }
            java.lang.reflect.Method dispatch=FilterText.class.getDeclaredMethod("apply",EntityPlayerMP.class,FilterText.class);
            dispatch.setAccessible(true); dispatch.invoke(null,player,decoded);
            require(sync.getTagCompound().getInteger("Phase")==wanted && sync.stackSize==3,"typing phase then immediately closing preserves value");
            require(player.openContainer==player.inventoryContainer && closes[0]==1,"server closes same window exactly once");
        } finally {
            player.setSneaking(sneaking); player.inventory.setInventorySlotContents(held,before);
            player.openContainer=previous; player.playerNetServerHandler=previousHandler;
            IInventory chest=world.getTileEntity(x,y,z) instanceof IInventory ? (IInventory)world.getTileEntity(x,y,z) : null;
            if(chest!=null) for(int i=0;i<chest.getSizeInventory();i++) chest.setInventorySlotContents(i,null);
            world.setBlockToAir(x,y,z);
        }
    }
    private static void require(boolean pass,String reason) {
        if(!pass) throw new AssertionError("Auxiliary final check failed: "+reason);
    }
}
