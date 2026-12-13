package me.desht.modularrouters.legacy;

import com.google.common.base.Predicate;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.Event;
import io.netty.channel.Channel;
import io.netty.channel.local.LocalChannel;
import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

final class WorldModules {
    private static final GameProfile PROFILE = new GameProfile(
            UUID.fromString("db43da24-f715-4487-b132-cb8937906858"), "[ModularRouters]");
    private static final WeakHashMap<RouterTile, WeakReference<FakePlayer>> PLAYERS =
            new WeakHashMap<RouterTile, WeakReference<FakePlayer>>();

    private WorldModules() {}

    static FakePlayer player(RouterTile tile, ForgeDirection dir) {
        WeakReference<FakePlayer> ref = PLAYERS.get(tile);
        FakePlayer player = ref == null ? null : ref.get();
        if (player == null || player.worldObj != tile.getWorldObj()) {
            player = new FakePlayer((WorldServer)tile.getWorldObj(), PROFILE);
            // FML's PLAYER target reads channel attributes directly, bypassing sendPacket.
            // An unconnected channel has no dispatcher, so sends to this fake player have no recipients.
            NetworkManager network = new NetworkManager(false) {
                private Channel channel;

                @Override public synchronized Channel channel() {
                    if (channel == null) channel = new LocalChannel();
                    return channel;
                }
            };
            // Vanilla harvest and Forge interaction callbacks may send a packet even for a fake player.
            new NetHandlerPlayServer(MinecraftServer.getServer(), network, player) {
                @Override public void sendPacket(Packet packet) {}
            };
            player.theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);
            PLAYERS.put(tile, new WeakReference<FakePlayer>(player));
        }
        ForgeDirection horizontal=dir.offsetY==0 ? dir : ForgeDirection.getOrientation(tile.getBlockMetadata()&7);
        float yaw = horizontal.offsetX>0 ? -90 : horizontal.offsetX<0 ? 90 : horizontal.offsetZ<0 ? 180 : 0;
        player.setPositionAndRotation(tile.xCoord + .5, tile.yCoord + .5 - player.getEyeHeight(),
                tile.zCoord + .5, yaw, -dir.offsetY * 90);
        player.inventory.currentItem = 0;
        player.setSneaking(false);
        return player;
    }

    static boolean execute(RouterTile tile, ItemStack module, ForgeDirection dir, int range, int reserve,
                           Predicate<ItemStack> filter) {
        FakePlayer fake = player(tile, dir);
        try {
            switch (module.getItemDamage()) {
                case 3:
                    if(!place(tile,dir,1,reserve,filter,fake)) return false;
                    if(RouterConfig.placerParticles && tile.upgrade(6)==0) {
                        int x=tile.xCoord+dir.offsetX,y=tile.yCoord+dir.offsetY,z=tile.zCoord+dir.offsetZ;
                        World w=tile.getWorldObj();
                        w.playAuxSFX(2001,x,y,z,Block.getIdFromBlock(w.getBlock(x,y,z))+(w.getBlockMetadata(x,y,z)<<12));
                    }
                    return true;
                case 4: return harvest(tile, module, dir, 1, reserve, filter, fake, false);
                case 10: case 11: return extrude(tile, module, dir, range, reserve, filter, fake);
                case 16: return activate(tile, module, dir, fake, filter);
                default: return false;
            }
        } finally {
            fake.inventory.setInventorySlotContents(0, null);
            for (int i = 1; i < fake.inventory.getSizeInventory(); i++) {
                ItemStack extra = fake.inventory.getStackInSlot(i);
                if (extra == null || extra.stackSize <= 0) continue;
                int moved = Modules.insert(tile, extra, extra.stackSize);
                extra.stackSize -= moved;
                if (extra.stackSize > 0)
                    tile.getWorldObj().spawnEntityInWorld(new EntityItem(tile.getWorldObj(), tile.xCoord+.5,
                            tile.yCoord+1.1, tile.zCoord+.5, extra.copy()));
                fake.inventory.setInventorySlotContents(i, null);
            }
            if (fake.openContainer != fake.inventoryContainer && fake.openContainer != null) fake.closeScreen();
            fake.setSneaking(false);
        }
    }

    static boolean editable(FakePlayer fake, int x, int y, int z, ForgeDirection side) {
        World world = fake.worldObj;
        return world.blockExists(x,y,z) && world.canMineBlock(fake,x,y,z)
                && fake.canPlayerEdit(x,y,z,side.ordinal(),fake.getHeldItem());
    }

    private static boolean place(RouterTile tile, ForgeDirection dir, int distance, int reserve,
                                 Predicate<ItemStack> filter, FakePlayer fake) {
        ItemStack buffer = tile.buffer();
        if (!filter.apply(buffer) || buffer.stackSize<=reserve || !BlockPlacement.placeable(buffer)) return false;
        ItemStack one = buffer.copy();
        one.stackSize = 1;
        if (!placeStack(tile, dir, distance, one, fake)) return false;
        tile.decrStackSize(0, 1);
        return true;
    }

    private static boolean placeStack(RouterTile tile, ForgeDirection dir, int distance, ItemStack stack, FakePlayer fake) {
        World world = tile.getWorldObj();
        int x = tile.xCoord + distance*dir.offsetX, y = tile.yCoord + distance*dir.offsetY, z = tile.zCoord + distance*dir.offsetZ;
        fake.inventory.setInventorySlotContents(0, stack);
        if (!editable(fake,x,y,z,dir) || !world.getBlock(x,y,z).isReplaceable(world,x,y,z)) return false;
        Block block = Block.getBlockFromItem(stack.getItem());
        if (block == Blocks.command_block) return false;
        // Click the destination if it can be replaced. Vanilla ItemBlock then places exactly at that coordinate.
        PlayerInteractEvent event = ForgeEventFactory.onPlayerInteract(fake, PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
                x,y,z,dir.ordinal(),world);
        if (event.isCanceled() || event.useItem == Event.Result.DENY) return false;
        return BlockPlacement.place(world,x,y,z,dir,stack,fake);
    }

    private static boolean harvest(RouterTile tile, ItemStack module, ForgeDirection dir, int distance,
                                   int reserve, Predicate<ItemStack> filter, FakePlayer fake, boolean frame) {
        World world = tile.getWorldObj();
        int x = tile.xCoord+dir.offsetX*distance, y = tile.yCoord+dir.offsetY*distance, z = tile.zCoord+dir.offsetZ*distance;
        if (!world.blockExists(x,y,z) || (reserve > 0 && tile.buffer() != null && tile.buffer().stackSize >= reserve)) return false;
        Block block = world.getBlock(x,y,z);
        if (world.isAirBlock(x,y,z) || block.getMaterial().isLiquid() || (!frame && block.getBlockHardness(world,x,y,z) < 0)) return false;
        ItemStack pick = ItemStack.loadItemStackFromNBT(Settings.tag(module).getCompoundTag("Pickaxe"));
        if (pick == null) pick = new ItemStack(frame ? Items.diamond_pickaxe : Items.iron_pickaxe);
        fake.inventory.setInventorySlotContents(0,pick);
        int meta = world.getBlockMetadata(x,y,z);
        if (!editable(fake,x,y,z,dir.getOpposite()) || (RouterConfig.breakerHarvestLimit && !frame && !block.canHarvestBlock(fake,meta))) return false;
        if (!frame) {
            boolean silk = EnchantmentHelper.getEnchantmentLevel(Enchantment.silkTouch.effectId, pick)>0
                    && block.canSilkHarvest(world,fake,x,y,z,meta);
            if (silk && net.minecraft.item.Item.getItemFromBlock(block) != null) {
                if (!filter.apply(new ItemStack(block, 1, meta))) return false;
            } else {
                int fortune = EnchantmentHelper.getEnchantmentLevel(Enchantment.fortune.effectId,pick);
                List<ItemStack> preview = block.getDrops(world,x,y,z,meta,fortune);
                boolean allowed = preview.isEmpty();
                for (ItemStack drop : preview) if (filter.apply(drop)) { allowed = true; break; }
                if (!allowed) return false;
            }
        }
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x-1,y-1,z-1,x+2,y+2,z+2);
        Set<EntityItem> existing = new HashSet<EntityItem>(world.getEntitiesWithinAABB(EntityItem.class,box));
        // Run the normal survival harvest path including protection, TE teardown, enchantments and mod drop hooks.
        net.minecraftforge.event.world.BlockEvent.BreakEvent event=net.minecraftforge.common.ForgeHooks.onBlockBreakEvent(
                world,WorldSettings.GameType.SURVIVAL,fake,x,y,z);
        if(event.isCanceled() || pick.getItem().onBlockStartBreak(pick,x,y,z,fake)) return false;
        block.onBlockHarvested(world,x,y,z,meta,fake);
        if(!block.removedByPlayer(world,fake,x,y,z,true)) return false;
        block.onBlockDestroyedByPlayer(world,x,y,z,meta);
        block.harvestBlock(world,fake,x,y,z,meta);
        if(module.getItemDamage()==4 && RouterConfig.breakerParticles && tile.upgrade(6)==0)
            world.playAuxSFX(2001,x,y,z,Block.getIdFromBlock(block)+(meta<<12));
        for (Object obj : world.getEntitiesWithinAABB(EntityItem.class,box)) {
            EntityItem entity = (EntityItem)obj;
            if (existing.contains(entity) || entity.isDead || !filter.apply(entity.getEntityItem())) continue;
            ItemStack stack = entity.getEntityItem();
            int allowed = reserve > 0 ? reserve - (tile.buffer() == null ? 0 : tile.buffer().stackSize) : stack.stackSize;
            stack.stackSize -= Modules.insert(tile,stack,allowed);
            if (stack.stackSize == 0) entity.setDead();
            else entity.setEntityItemStack(stack);
        }
        return true;
    }

    private static ItemStack template(ItemStack module, int index) {
        NBTTagList pattern = Settings.tag(module).getTagList("Template", 10);
        for (int i = 0; i < pattern.tagCount(); i++) {
            ItemStack stack = ItemStack.loadItemStackFromNBT(pattern.getCompoundTagAt(i));
            if (stack == null || stack.stackSize <= 0) continue;
            if (index < stack.stackSize) return stack;
            index -= stack.stackSize;
        }
        return null;
    }

    private static boolean extrude(RouterTile tile, ItemStack module, ForgeDirection dir, int range,
                                   int reserve, Predicate<ItemStack> filter, FakePlayer fake) {
        String key = "Extruder" + module.getItemDamage() + "_" + dir.ordinal();
        NBTTagCompound data = tile.getExtraData();
        int length = Modules.clamp(data.getInteger(key),0,4096);
        World world = tile.getWorldObj();
        int power = tile.incomingPower();
        int redstone = Settings.augment(module,4)>0 ? Modules.value(module,"RedstoneMode",0) : 0;
        boolean extend = redstone == 0 ? power > 0 : redstone == 1 ? power == 0 : redstone == 2 && power == 15;
        boolean frame = module.getItemDamage() == 11;
        int step = extend ? length + 1 : length;
        if (step < 1 || (extend && step > range)) return false;
        int x = tile.xCoord+step*dir.offsetX, y = tile.yCoord+step*dir.offsetY, z = tile.zCoord+step*dir.offsetZ;
        if (!world.blockExists(x,y,z)) return false;
        Block soundBlock=world.getBlock(x,y,z);
        if (extend) {
            if (frame) {
                ItemStack pattern = template(module,length);
                if (pattern == null) return false;
                if (pattern.getItem() instanceof ItemBlock) {
                    if (!placeStack(tile,dir,step,new ItemStack(TemplateFrame.BLOCK),fake)) return false;
                    TemplateFrame.Tile te = (TemplateFrame.Tile)world.getTileEntity(x,y,z);
                    if (te != null) te.configure(pattern, Settings.augment(module,8)>0);
                    push(world,x,y,z,dir,module);
                }
            } else {
                if (!place(tile,dir,step,reserve,filter,fake)) return false;
                push(world,x,y,z,dir,module);
            }
        } else {
            Block block = world.getBlock(x,y,z);
            if (!world.isAirBlock(x,y,z) && !block.getMaterial().isLiquid() && (!frame || block == TemplateFrame.BLOCK)
                    && !harvest(tile,module,dir,step,frame ? 0 : reserve,filter,fake,frame)) return false;
        }
        if(extend) soundBlock=world.getBlock(x,y,z);
        if(RouterConfig.extruderSound && soundBlock!=Blocks.air)
            tile.sound(x+.5,y+.5,z+.5,extend?soundBlock.stepSound.func_150496_b():soundBlock.stepSound.getBreakSound(),
                    1f,.5f+.1f*step);
        data.setInteger(key, extend ? length+1 : length-1);
        tile.markDirty();
        return true;
    }

    private static void push(World world, int x, int y, int z, ForgeDirection dir, ItemStack module) {
        if(!RouterConfig.extruderPushEntities) return;
        double speed = .55 + .15 * Settings.augment(module,9);
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x,y,z,x+1,y+1,z+1);
        for (Object obj : world.getEntitiesWithinAABB(Entity.class,box)) {
            Entity e = (Entity)obj;
            if (!e.isDead && !e.noClip) {
                e.setVelocity(speed*dir.offsetX,speed*dir.offsetY,speed*dir.offsetZ);
                e.onGround=false; e.velocityChanged=true;
            }
        }
    }

    private static boolean activate(RouterTile tile, ItemStack module, ForgeDirection dir, FakePlayer fake,
                                    Predicate<ItemStack> filter) {
        NBTTagCompound tag = Settings.tag(module);
        World world = tile.getWorldObj();
        ItemStack stack = tile.buffer();
        if (stack != null && !filter.apply(stack)) return false;
        fake.inventory.setInventorySlotContents(0, stack == null ? null : stack.copy());
        fake.setSneaking(tag.getBoolean("Sneaking"));
        int action = tag.getInteger("ActionType"), look = tag.getInteger("LookDirection");
        int x = tile.xCoord+dir.offsetX, y = tile.yCoord+dir.offsetY, z = tile.zCoord+dir.offsetZ;
        boolean used;
        if (action == 2) {
            AxisAlignedBB area = AxisAlignedBB.getBoundingBox(x,y,z,x+1,y+1,z+1)
                    .addCoord(3*dir.offsetX,3*dir.offsetY,3*dir.offsetZ);
            Entity nearest = null;
            double best = Double.MAX_VALUE;
            for (Object obj : world.getEntitiesWithinAABB(Entity.class,area)) {
                Entity e = (Entity)obj;
                double dist = fake.getDistanceSqToEntity(e);
                if (!e.isDead && dist < best) { best=dist; nearest=e; }
            }
            if (nearest == null) return false;
            used = fake.interactWith(nearest);
        } else {
            if (look == 0) {
                for (int i=1; i<4 && world.blockExists(x,y,z) && world.isAirBlock(x,y,z); i++) {
                    x+=dir.offsetX; y+=dir.offsetY; z+=dir.offsetZ;
                }
            } else y += look == 1 ? 1 : -1;
            ForgeDirection face = look == 0 ? dir.getOpposite() : look == 1 ? ForgeDirection.DOWN : ForgeDirection.UP;
            if (!editable(fake,x,y,z,face) || world.getBlock(x,y,z) == Blocks.command_block) return false;
            PlayerInteractEvent event = ForgeEventFactory.onPlayerInteract(fake, PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
                    x,y,z,face.ordinal(),world);
            if (event.isCanceled() || event.useItem == Event.Result.DENY) return false;
            ItemStack held = fake.getHeldItem();
            if (action == 0) {
                used = event.useBlock != Event.Result.DENY && world.getBlock(x,y,z).onBlockActivated(
                        world,x,y,z,fake,face.ordinal(),.5f,.5f,.5f);
            } else if (held != null) {
                if (held.getItem() instanceof ItemBlock && Block.getBlockFromItem(held.getItem()) == Blocks.command_block) return false;
                used = held.getItem().onItemUseFirst(held,fake,world,x,y,z,face.ordinal(),.5f,.5f,.5f)
                        || held.tryPlaceItemIntoWorld(fake,world,x,y,z,face.ordinal(),.5f,.5f,.5f);
                if (!used) {
                    PlayerInteractEvent air = ForgeEventFactory.onPlayerInteract(fake,
                            PlayerInteractEvent.Action.RIGHT_CLICK_AIR,0,0,0,-1,world);
                    if (!air.isCanceled() && air.useItem != Event.Result.DENY)
                        used = fake.theItemInWorldManager.tryUseItem(fake,world,held);
                }
            } else return false;
        }
        ItemStack after = fake.getHeldItem();
        tile.setBuffer(after == null || after.stackSize <= 0 ? null : after.copy());
        return used;
    }
}
