package me.desht.modularrouters.legacy;

import java.util.List;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.network.FMLOutboundHandler;
import net.minecraft.block.Block;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;

/** Isolated survival break/place and explosion test against registered blocks in the production world. */
public final class BlockChecks {
    private BlockChecks() {}
    public static void run(WorldServer world,int x,int y,int z) {
        for(int dx:new int[]{0,1,4,6,8}) require(world.isAirBlock(x+dx,y,z),"fixture requires vacant space");
        EntityPlayerMP player=FakePlayerFactory.get(world,new GameProfile(
                UUID.nameUUIDFromBytes("router-block-probe".getBytes(java.nio.charset.StandardCharsets.UTF_8)),"RouterBlockProbe"));
        int held=player.inventory.currentItem;
        ItemStack previous=player.inventory.getStackInSlot(held);
        boolean sneaking=player.isSneaking();
        WorldSettings.GameType previousMode=player.theItemInWorldManager.getGameType();
        net.minecraft.network.NetHandlerPlayServer previousHandler=player.playerNetServerHandler;
        try {
            if(previousHandler==null) {
                player.playerNetServerHandler=new net.minecraft.network.NetHandlerPlayServer(
                    net.minecraft.server.MinecraftServer.getServer(),new net.minecraft.network.NetworkManager(false),player) {
                    @Override public void sendPacket(net.minecraft.network.Packet packet) {}
                };
            }
            player.theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);
            world.setBlock(x+6,y,z,Blocks.wool,14,3);
            ItemStack camouflage=new ItemStack(ModularRouters.upgrade,1,3);
            player.setSneaking(true);
            require(UpgradeActions.useBlock(camouflage,player,world,x+6,y,z,1),"camouflage sample");
            player.setSneaking(false);
            require(camouflage.getTagCompound().getInteger("CamoMeta")==14,"camouflage variant");

            ItemStack routerItem=new ItemStack(ModularRouters.router);
            place(routerItem,player,world,x,y,z);
            RouterTile first=(RouterTile)world.getTileEntity(x,y,z);
            EntityPlayerMP routerPlayer=WorldModules.player(first,ForgeDirection.EAST);
            require(FMLOutboundHandler.OutboundTarget.PLAYER.selectNetworks(routerPlayer,null,null).isEmpty(),
                    "FML sends to the router fake player have no recipients");
            ItemStack module=new ItemStack(ModularRouters.module,1,5);
            Settings.tag(module).setInteger("Direction",5);
            ItemStack buffer=new ItemStack(Items.iron_ingot,13);
            buffer.setStackDisplayName("buffer-drop-test");
            first.setInternal(1,module); first.setInternal(10,camouflage);
            first.setInternal(11,new ItemStack(ModularRouters.upgrade,1,7));
            first.setInternal(12,new ItemStack(ModularRouters.upgrade,3,0));
            first.mode=2; first.eco=true; first.setBuffer(buffer);
            require(first.camoMeta==14 && "minecraft:wool".equals(first.camo),"installed camouflage variant");
            Block block=world.getBlock(x,y,z);
            require(!block.canEntityDestroy(world,x,y,z,new EntityWither(world)),"blast upgrade wither protection");
            require(block.getExplosionResistance(null,world,x,y,z,x,y,z)>=20000,"blast upgrade resistance");
            world.setBlock(x+1,y,z,Blocks.glass,0,3);
            world.newExplosion(null,x+1.5,y+0.5,z+0.5,1.5F,false,true);
            require(world.isAirBlock(x+1,y,z) && world.getBlock(x,y,z)==block,"real explosion destroys adjacent control, router survives");

            player.inventory.setInventorySlotContents(held,new ItemStack(Items.diamond_pickaxe));
            require(player.theItemInWorldManager.tryHarvestBlock(x,y,z) && world.isAirBlock(x,y,z),"survival harvest");
            ItemStack recovered=null;
            int routers=0, ingots=0;
            AxisAlignedBB bounds=AxisAlignedBB.getBoundingBox(x-0.5,y-0.5,z-0.5,x+1.5,y+1.5,z+1.5);
            List drops=world.getEntitiesWithinAABB(EntityItem.class,bounds);
            for(Object o:drops) {
                EntityItem entity=(EntityItem)o;
                ItemStack stack=entity.getEntityItem();
                if(stack.getItem()==Item.getItemFromBlock(block)) {
                    routers+=stack.stackSize; recovered=stack.copy(); entity.setDead();
                } else if(stack.isItemEqual(buffer) && ItemStack.areItemStackTagsEqual(stack,buffer)) {
                    ingots+=stack.stackSize; entity.setDead();
                }
            }
            require(routers==1 && recovered!=null && ingots==13,"one configured router and exactly 13 tagged buffer drops");
            place(recovered,player,world,x+4,y,z);
            RouterTile restored=(RouterTile)world.getTileEntity(x+4,y,z);
            require(restored.buffer()==null && restored.mode==2 && restored.eco,"buffer excluded and router settings restored");
            require(ItemStack.areItemStacksEqual(module,restored.internal(1)) && restored.upgrade(0)==3 && restored.upgrade(7)==1
                    && restored.camoMeta==14 && "minecraft:wool".equals(restored.camo),"module NBT, upgrades and camouflage restored");
            ItemStack security=new ItemStack(ModularRouters.upgrade,1,2);
            UpgradeActions.created(security,player); restored.setInternal(13,security);
            EntityPlayerMP guest=FakePlayerFactory.get(world,new GameProfile(
                    UUID.nameUUIDFromBytes("router-block-guest".getBytes(java.nio.charset.StandardCharsets.UTF_8)),"BlockGuest"));
            NBTTagCompound authorized=WailaReadout.forPlayer(player,restored);
            NBTTagCompound denied=WailaReadout.forPlayer(guest,restored);
            require(authorized.getInteger("Mode")==2 && authorized.getIntArray("Directions")[0]==5
                    && authorized.getIntArray("Upgrades")[7]==1 && denied.getBoolean("Denied") && !denied.hasKey("Modules"),
                    "live placed block overlay authorization");

            world.setBlock(x+8,y,z,TemplateFrame.BLOCK,0,3);
            TemplateFrame.Tile frame=(TemplateFrame.Tile)world.getTileEntity(x+8,y,z);
            frame.configure(new ItemStack(Blocks.wool,1,14),true);
            require(frame.block()==Blocks.wool && frame.meta()==14,"template frame red wool source variant");
            NBTTagCompound nbt=new NBTTagCompound();
            ((TileEntity)frame).writeToNBT(nbt);
            TemplateFrame.Tile persisted=new TemplateFrame.Tile();
            ((TileEntity)persisted).readFromNBT(nbt);
            require(persisted.block()==Blocks.wool && persisted.meta()==14,"template camouflage variant persisted");
        } finally {
            player.setSneaking(sneaking); player.inventory.setInventorySlotContents(held,previous);
            if(previousMode!=WorldSettings.GameType.NOT_SET) player.theItemInWorldManager.setGameType(previousMode);
            player.playerNetServerHandler=previousHandler;
            for(int dx:new int[]{0,1,4,6,8}) world.setBlockToAir(x+dx,y,z);
        }
    }
    private static void place(ItemStack stack,EntityPlayerMP player,WorldServer world,int x,int y,int z) {
        require(((ItemBlock)stack.getItem()).placeBlockAt(stack,player,world,x,y,z,1,0.5F,0.5F,0.5F,0),"router ItemBlock placement");
    }
    private static void require(boolean ok,String detail) {
        if(!ok) throw new AssertionError("Router block check failed: "+detail);
    }
}
