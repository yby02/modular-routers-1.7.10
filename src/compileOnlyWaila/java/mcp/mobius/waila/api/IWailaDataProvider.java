package mcp.mobius.waila.api;

import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** Compile-time ABI subset of Waila 1.7.10. Runtime implementations come from the installed Waila jar. */
public interface IWailaDataProvider {
    ItemStack getWailaStack(IWailaDataAccessor accessor, IWailaConfigHandler config);
    List<String> getWailaHead(ItemStack stack, List<String> text, IWailaDataAccessor accessor, IWailaConfigHandler config);
    List<String> getWailaBody(ItemStack stack, List<String> text, IWailaDataAccessor accessor, IWailaConfigHandler config);
    List<String> getWailaTail(ItemStack stack, List<String> text, IWailaDataAccessor accessor, IWailaConfigHandler config);
    NBTTagCompound getNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, int x, int y, int z);
}
