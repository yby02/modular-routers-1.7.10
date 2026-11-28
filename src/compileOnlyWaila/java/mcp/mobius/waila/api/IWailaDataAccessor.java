package mcp.mobius.waila.api;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

/** Compile-time ABI subset of Waila 1.7.10. Runtime implementations come from the installed Waila jar. */
public interface IWailaDataAccessor {
    NBTTagCompound getNBTData();
    TileEntity getTileEntity();
}
