package me.desht.modularrouters.legacy;

import com.google.common.base.Predicate;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.ForgeDirection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

final class Modules {
    private Modules() {}

    static boolean execute(final RouterTile tile, final ItemStack module, int amount) {
        World world = tile.getWorldObj();
        if (world == null || world.isRemote || amount <= 0) return false;
        int type = module.getItemDamage();
        ForgeDirection direction = tile.side(module);
        int localStack = Settings.augment(module, 6);
        if (localStack > 0) amount = 1 << Math.min(6, localStack);
        int reserve = Settings.augment(module, 5) > 0
                ? clamp(Settings.tag(module).getInteger("RegulateAmount"), 0, 32767) : 0;
        final Predicate<ItemStack> filter = new Predicate<ItemStack>() {
            public boolean apply(ItemStack stack) {
                return stack != null && stack.stackSize > 0 && Settings.matches(module, stack);
            }
        };
        int range = range(module);
        ItemStack buffer = tile.buffer();
        switch (type) {
            case 2: return vacuum(tile, module, direction, amount, reserve, filter);
            case 6: case 7: case 9: case 17:
                return targeted(tile, module, type, range, amount, reserve, filter);
            case 12:
                if (!filter.apply(buffer)) return false;
                tile.signal(direction, clamp(value(module, "SignalLevel", 15), 0, 15),
                        Settings.tag(module).getBoolean("StrongSignal"));
                return true;
            case 13: return player(tile, module, amount, reserve, filter);
            case 15:
                if (!filter.apply(buffer)) return false;
                int discard = Math.min(amount, buffer.stackSize - reserve);
                if (discard <= 0) return false;
                tile.decrStackSize(0, discard);
                return true;
            default: break;
        }
        if (direction == null || direction == ForgeDirection.UNKNOWN) return false;
        int x = tile.xCoord + direction.offsetX;
        int y = tile.yCoord + direction.offsetY;
        int z = tile.zCoord + direction.offsetZ;
        if (!world.blockExists(x, y, z)) return false;
        int side = direction.getOpposite().ordinal();
        switch (type) {
            case 0: case 1:
                return drop(tile, module, direction, amount, reserve, filter);
            case 3: case 4: case 10: case 11: case 16:
                return WorldModules.execute(tile, module, direction, range, reserve, filter);
            case 5:
                Endpoint dest=sampleTarget(tile,module);
                if (dest==null || InventoryAccess.push(tile,dest.inventory,dest.side,amount,filter,reserve,
                        Settings.tag(module).getBoolean("IgnoreMeta"))==0) return false;
                if (RouterConfig.senderParticles) ModuleEffects.beam(tile,dest.x,dest.y,dest.z,0xffa500,.3f);
                return true;
            case 8:
                IInventory source = InventoryAccess.at(world, x, y, z);
                return source != null && source != tile && pull(tile,module,source,side,amount,filter,reserve)>0;
            case 14:
                return FluidModule.execute(tile, module, direction, reserve);
            default: return false;
        }
    }

    static int value(ItemStack module, String key, int fallback) {
        NBTTagCompound tag = Settings.tag(module);
        return tag.hasKey(key) ? tag.getInteger(key) : fallback;
    }

    static int clamp(int n, int low, int high) {
        return Math.max(low, Math.min(high, n));
    }

    static int baseRange(ItemStack module) { return RouterConfig.base(module.getItemDamage()); }
    static int maxRange(ItemStack module) { return RouterConfig.maximum(module.getItemDamage()); }
    static int range(ItemStack module) {
        return clamp(baseRange(module)+Settings.augment(module,2)-Settings.augment(module,3),1,maxRange(module));
    }

    static final class Endpoint {
        public final IInventory inventory;
        public final int x,y,z,side;
        Endpoint(IInventory inv,int x,int y,int z,int side) {
            this.inventory=inv; this.x=x; this.y=y; this.z=z; this.side=side;
        }
    }

    private static Endpoint endpoint(RouterTile tile,World world,int x,int y,int z,int side) {
        if (side<0 || side>5 || world==null || !world.blockExists(x,y,z)) return null;
        IInventory inv=InventoryAccess.at(world,x,y,z);
        return inv==null || inv==tile ? null : new Endpoint(inv,x,y,z,side);
    }

    private static Endpoint named(RouterTile tile,ItemStack module,NBTTagCompound target) {
        if (!(target.hasKey("X") && target.hasKey("Y") && target.hasKey("Z") && target.hasKey("Dim") && target.hasKey("Side"))) return null;
        int dim=target.getInteger("Dim");
        double limit=range(module);
        if (module.getItemDamage()!=7 && (dim!=tile.getWorldObj().provider.dimensionId || distanceSq(tile,target)>limit*limit)) return null;
        return endpoint(tile,DimensionManager.getWorld(dim),target.getInteger("X"),target.getInteger("Y"),target.getInteger("Z"),target.getInteger("Side"));
    }

    static Endpoint sampleTarget(RouterTile tile,ItemStack module) {
        if (tile==null || module==null || tile.getWorldObj()==null || tile.getWorldObj().isRemote) return null;
        int type=module.getItemDamage();
        if (type==6 || type==7 || type==9 || type==17) {
            NBTTagList t=Settings.tag(module).getTagList("Targets",10);
            for (int i=0;i<Math.min(type==17?8:1,t.tagCount());i++) {
                Endpoint end=named(tile,module,t.getCompoundTagAt(i));
                if (end!=null) return end;
            }
            return null;
        }
        ForgeDirection dir=tile.side(module);
        if (dir==ForgeDirection.UNKNOWN) return null;
        World world=tile.getWorldObj();
        int x=tile.xCoord,y=tile.yCoord,z=tile.zCoord;
        for (int n=0;n<(type==5?range(module):1);n++) {
            x+=dir.offsetX; y+=dir.offsetY; z+=dir.offsetZ;
            if (!world.blockExists(x,y,z)) break;
            Endpoint end=endpoint(tile,world,x,y,z,dir.getOpposite().ordinal());
            if (end!=null) return end;
            Block block=world.getBlock(x,y,z);
            if (world.getTileEntity(x,y,z)!=null || (block.isOpaqueCube() && block.isSideSolid(world,x,y,z,dir.getOpposite()))) break;
        }
        return null;
    }

    private static int pull(RouterTile tile,ItemStack module,IInventory external,int side,int amount,Predicate<ItemStack> filter,int reserve) {
        return InventoryAccess.pull(tile,external,side,amount,filter,reserve,Settings.tag(module).getBoolean("IgnoreMeta"),Settings.augment(module,5)>0);
    }

    private static double distanceSq(RouterTile tile, NBTTagCompound target) {
        double x = (double)target.getInteger("X") - tile.xCoord;
        double y = (double)target.getInteger("Y") - tile.yCoord;
        double z = (double)target.getInteger("Z") - tile.zCoord;
        return x*x + y*y + z*z;
    }

    private static boolean targeted(final RouterTile tile, ItemStack module, int type, int range, int amount,
                                    int reserve, Predicate<ItemStack> filter) {
        NBTTagCompound tag = Settings.tag(module);
        NBTTagList list = tag.getTagList("Targets", 10);
        List<NBTTagCompound> targets = new ArrayList<NBTTagCompound>();
        for (int i = 0; i < Math.min(list.tagCount(), type == 17 ? 8 : 1); i++) {
            NBTTagCompound t = list.getCompoundTagAt(i);
            if (t.hasKey("X") && t.hasKey("Y") && t.hasKey("Z") && t.hasKey("Dim") && t.hasKey("Side"))
                targets.add(t);
        }
        if (targets.isEmpty()) return false;
        final int strategy = type == 17 ? tag.getInteger("DistStrategy") : 0;
        if (type==17 && strategy!=1) {
            Collections.sort(targets, new Comparator<NBTTagCompound>() {
                public int compare(NBTTagCompound a, NBTTagCompound b) {
                    int order = Double.compare(distanceSq(tile, a), distanceSq(tile, b));
                    return strategy == 3 ? -order : order;
                }
            });
        }
        int start = strategy == 1 ? tile.getWorldObj().rand.nextInt(targets.size())
                : strategy == 0 ? Math.max(0, tag.getInteger("Cursor")) % targets.size() : 0;
        for (int i = 0; i < (strategy == 1 ? 1 : targets.size()); i++) {
            int index = (start + i) % targets.size();
            NBTTagCompound t = targets.get(index);
            Endpoint e=named(tile,module,t);
            if (e==null) continue;
            if (type==17 && targets.size()>1 && strategy!=1 && !InventoryAccess.canFit(e.inventory,e.side,tile.buffer(),amount)) continue;
            int moved = type == 9 ? pull(tile,module,e.inventory,e.side,amount,filter,reserve)
                    : InventoryAccess.push(tile,e.inventory,e.side,amount,filter,reserve,tag.getBoolean("IgnoreMeta"));
            if (moved > 0) {
                if (type == 17 && strategy == 0) tag.setInteger("Cursor", (index+1) % targets.size());
                if (type==9 && RouterConfig.pullerParticles) ModuleEffects.beam(tile,e.x,e.y,e.z,0x0000ff,.5f);
                else if (type==7 && RouterConfig.senderParticles) ModuleEffects.portal(tile);
                else if (type!=9 && RouterConfig.senderParticles) ModuleEffects.beam(tile,e.x,e.y,e.z,0xffa500,.3f);
                return true;
            }
        }
        return false;
    }

    private static boolean drop(RouterTile tile, ItemStack module, ForgeDirection dir, int amount,
                                int reserve, Predicate<ItemStack> filter) {
        ItemStack stack = tile.buffer();
        if (!filter.apply(stack)) return false;
        int count = Math.min(amount, stack.stackSize - reserve);
        if (count <= 0) return false;
        ItemStack copy = stack.copy();
        copy.stackSize = count;
        EntityItem entity = new EntityItem(tile.getWorldObj(), tile.xCoord + .5 + .8 * dir.offsetX,
                tile.yCoord + .5 + .8 * dir.offsetY, tile.zCoord + .5 + .8 * dir.offsetZ, copy);
        entity.motionX = entity.motionY = entity.motionZ = 0;
        entity.delayBeforeCanPickup = Settings.augment(module, 1) * 10;
        if (module.getItemDamage() == 1) {
            NBTTagCompound tag = Settings.tag(module);
            double speed = Math.min(20, Math.max(0, tag.getFloat("Speed")));
            ForgeDirection horizontal = dir.offsetY == 0 ? dir : ForgeDirection.getOrientation(tile.getBlockMetadata());
            double yaw = Math.atan2(-horizontal.offsetZ, horizontal.offsetX) + Math.toRadians(tag.getFloat("Yaw"));
            double pitch = Math.toRadians(dir.offsetY * 90 + tag.getFloat("Pitch"));
            entity.motionX = Math.cos(yaw) * Math.cos(pitch) * speed;
            entity.motionY = Math.sin(pitch) * speed;
            entity.motionZ = -Math.sin(yaw) * Math.cos(pitch) * speed;
        }
        if (!tile.getWorldObj().spawnEntityInWorld(entity)) return false;
        tile.decrStackSize(0, count);
        if (module.getItemDamage()==1 && RouterConfig.flingerEffects) {
            float speed=Math.min(20,Math.max(0,Settings.tag(module).getFloat("Speed")));
            ModuleEffects.puff(tile,entity.posX,entity.posY,entity.posZ,Math.round(speed*5));
            tile.sound(entity.posX,entity.posY,entity.posZ,"modularrouters:thud",.5f+speed,1f);
        }
        return true;
    }

    static int insert(RouterTile tile, ItemStack candidate, int maximum) {
        ItemStack buffer = tile.buffer();
        if (candidate == null || maximum <= 0 || (buffer != null &&
                (!buffer.isItemEqual(candidate) || !ItemStack.areItemStackTagsEqual(buffer, candidate)))) return 0;
        int already = buffer == null ? 0 : buffer.stackSize;
        int accepted = Math.min(Math.min(maximum, candidate.stackSize), Math.min(64, candidate.getMaxStackSize()) - already);
        if (accepted <= 0) return 0;
        ItemStack next = (buffer == null ? candidate : buffer).copy();
        next.stackSize = already + accepted;
        tile.setBuffer(next);
        return accepted;
    }

    private static boolean vacuum(RouterTile tile, ItemStack module, ForgeDirection dir, int amount, int reserve,
                                  Predicate<ItemStack> filter) {
        int r = range(module);
        int x = tile.xCoord + dir.offsetX * (r + 1), y = tile.yCoord + dir.offsetY * (r + 1);
        int z = tile.zCoord + dir.offsetZ * (r + 1);
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x-r,y-r,z-r,x+r+1,y+r+1,z+r+1);
        if (Settings.augment(module, 7) > 0) return vacuumExperience(tile, module, box);
        boolean fast = Settings.augment(module, 0) > 0;
        int remaining = amount;
        for (Object obj : tile.getWorldObj().getEntitiesWithinAABB(EntityItem.class, box)) {
            EntityItem entity = (EntityItem)obj;
            if (entity.isDead || (!fast && entity.delayBeforeCanPickup > 0)) continue;
            ItemStack stack = entity.getEntityItem();
            if (!filter.apply(stack)) continue;
            int existing = tile.buffer() == null ? 0 : tile.buffer().stackSize;
            int inserted = insert(tile, stack, reserve > 0 ? Math.min(remaining, reserve - existing) : remaining);
            if (inserted > 0) {
                if (RouterConfig.vacuumParticles) ModuleEffects.puff(tile,entity.posX,entity.posY+.25,entity.posZ,2);
                remaining -= inserted;
                stack.stackSize -= inserted;
                if (stack.stackSize <= 0) entity.setDead();
                else entity.setEntityItemStack(stack);
            }
            if (remaining == 0) break;
        }
        return remaining < amount;
    }

    private static boolean vacuumExperience(RouterTile tile, ItemStack module, AxisAlignedBB box) {
        int type = Settings.tag(module).getInteger("XPFluidType");
        if (type >= 2) return FluidModule.vacuumXp(tile, module, box, type);
        ItemStack product = type == 0 ? new ItemStack(Items.experience_bottle) :
                cpw.mods.fml.common.registry.GameRegistry.findItemStack("ActuallyAdditions", "itemSolidifiedExperience", 1);
        if (product == null) return false;
        ItemStack buffer = tile.buffer();
        if (buffer != null && (!buffer.isItemEqual(product) || !ItemStack.areItemStackTagsEqual(buffer, product))) return false;
        int ratio = type == 0 ? 7 : 8;
        int balance = clamp(value(module, "XpBalance", 0), 0, ratio - 1);
        int capacity = ratio * (product.getMaxStackSize() - (buffer == null ? 0 : buffer.stackSize)) - balance;
        boolean changed = false;
        for (Object obj : tile.getWorldObj().getEntitiesWithinAABB(EntityXPOrb.class, box)) {
            EntityXPOrb orb = (EntityXPOrb)obj;
            if (orb.isDead || orb.xpValue <= 0 || capacity <= 0) continue;
            int taken = Math.min(orb.xpValue, capacity);
            balance += taken;
            capacity -= taken;
            orb.xpValue -= taken;
            if (orb.xpValue == 0) orb.setDead();
            changed = true;
        }
        if (changed) {
            product.stackSize = balance / ratio;
            insert(tile, product, product.stackSize);
            Settings.tag(module).setInteger("XpBalance", balance % ratio);
        }
        return changed;
    }

    private static boolean player(RouterTile tile, ItemStack module, int amount, int reserve, Predicate<ItemStack> filter) {
        String id = Settings.tag(module).getString("PlayerId");
        for (Object online : MinecraftServer.getServer().getConfigurationManager().playerEntityList) {
            EntityPlayer player = (EntityPlayer)online;
            if (player.isDead || !player.getUniqueID().toString().equals(id)) continue;
            int section = value(module, "Section", 0);
            int offhand=OffhandSupport.slot(player);
            if(section<0 || section>3 || (section==3 && offhand<0)) return false;
            IInventory inventory = section==2 ? player.getInventoryEnderChest() : new PlayerSection(player,section,offhand);
            return value(module,"Operation",0) == 0 ? pull(tile,module,inventory,0,amount,filter,reserve)>0
                    : InventoryAccess.push(tile, inventory, 0, amount, filter, reserve, Settings.tag(module).getBoolean("IgnoreMeta")) > 0;
        }
        return false;
    }

    private static final class PlayerSection implements IInventory {
        private final EntityPlayer player;
        private final int offset,size,section,skip;
        PlayerSection(EntityPlayer player,int section,int offhand) {
            this.player=player; this.section=section;
            int main=player.inventory.mainInventory.length;
            skip=section==0 && offhand>=0 && offhand<main ? offhand : -1;
            offset=section==1 ? main : section==3 ? offhand : 0;
            size=section==1 ? player.inventory.armorInventory.length : section==3 ? 1 : main-(skip>=0 ? 1 : 0);
        }
        private int mapped(int slot) { return slot+offset+(skip>=0 && slot>=skip ? 1 : 0); }
        public int getSizeInventory() { return size; }
        public ItemStack getStackInSlot(int slot) { return player.inventory.getStackInSlot(mapped(slot)); }
        public ItemStack decrStackSize(int slot,int amount) { return player.inventory.decrStackSize(mapped(slot),amount); }
        public ItemStack getStackInSlotOnClosing(int slot) { return player.inventory.getStackInSlotOnClosing(mapped(slot)); }
        public void setInventorySlotContents(int slot,ItemStack stack) { player.inventory.setInventorySlotContents(mapped(slot),stack); }
        public String getInventoryName() { return player.inventory.getInventoryName(); }
        public boolean hasCustomInventoryName() { return false; }
        public int getInventoryStackLimit() { return section==1 ? 1 : 64; }
        public void markDirty() { player.inventory.markDirty(); player.inventoryContainer.detectAndSendChanges(); }
        public boolean isUseableByPlayer(EntityPlayer other) { return player == other; }
        public void openInventory() {}
        public void closeInventory() {}
        public boolean isItemValidForSlot(int slot, ItemStack stack) {
            return section==0 || (section==3 ? OffhandSupport.accepts(player,stack) : stack.getItem().isValidArmor(stack,3-slot,player));
        }
    }
}
