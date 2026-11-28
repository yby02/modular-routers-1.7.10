package me.desht.modularrouters.legacy;

import java.util.List;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import mcp.mobius.waila.api.IWailaDataProvider;
import mcp.mobius.waila.api.IWailaRegistrar;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/** Loaded by Waila's IMC callback only when Waila is installed. */
public final class WailaRouter implements IWailaDataProvider {
    private static final String KEY="ModularRoutersReadout";

    public static void register(IWailaRegistrar registrar) {
        WailaRouter provider=new WailaRouter();
        registrar.registerBodyProvider(provider,RouterTile.class);
        registrar.registerNBTProvider(provider,RouterTile.class);
    }
    public NBTTagCompound getNBTData(EntityPlayerMP player,TileEntity te,NBTTagCompound tag,World world,int x,int y,int z) {
        if(te instanceof RouterTile && te.getWorldObj()==world && te.xCoord==x && te.yCoord==y && te.zCoord==z) {
            tag.setTag(KEY,WailaReadout.forPlayer(player,(RouterTile)te));
        }
        return tag;
    }
    public List<String> getWailaBody(ItemStack stack,List<String> lines,IWailaDataAccessor access,IWailaConfigHandler config) {
        TileEntity te=access.getTileEntity();
        NBTTagCompound root=access.getNBTData();
        if(!(te instanceof RouterTile) || root==null) return lines;
        NBTTagCompound data=root.getCompoundTag(KEY);
        if(!data.hasKey("Dim") || data.getInteger("X")!=te.xCoord || data.getInteger("Y")!=te.yCoord
            || data.getInteger("Z")!=te.zCoord || data.getInteger("Dim")!=te.getWorldObj().provider.dimensionId) return lines;
        if(data.getBoolean("Denied")) { lines.add(StatCollector.translateToLocal("chatText.security.accessDenied")); return lines; }
        if(!data.hasKey("Mode")) return lines;
        int[] modules=data.getIntArray("Modules");
        if(modules.length>0) {
            lines.add(EnumChatFormatting.YELLOW+StatCollector.translateToLocal("mr.modules"));
            int[] directions=data.getIntArray("Directions");
            String arrows=" ▼▲◀▶▣▤";
            for(int i=0;i<modules.length;i++) {
                int dir=i<directions.length?directions[i]:0;
                String prefix=dir>0 && dir<arrows.length() ? arrows.charAt(dir)+" " : "";
                lines.add("  "+prefix+new ItemStack(ModularRouters.module,1,modules[i]).getDisplayName());
            }
        }
        int[] upgrades=data.getIntArray("Upgrades");
        boolean header=false;
        for(int meta=0;meta<upgrades.length;meta++) {
            if(upgrades[meta]<=0) continue;
            if(!header) {
                lines.add(EnumChatFormatting.YELLOW+StatCollector.translateToLocal("mr.upgrades"));
                header=true;
            }
            lines.add("  "+upgrades[meta]+" × "+new ItemStack(ModularRouters.upgrade,1,meta).getDisplayName());
        }
        lines.add(StatCollector.translateToLocal("guiText.tooltip.redstone.label")+" · "+
                EnumChatFormatting.AQUA+StatCollector.translateToLocal("mr.RedstoneMode."+data.getInteger("Mode")));
        return lines;
    }
    public ItemStack getWailaStack(IWailaDataAccessor a,IWailaConfigHandler c) {return null;}
    public List<String> getWailaHead(ItemStack s,List<String> l,IWailaDataAccessor a,IWailaConfigHandler c) {return l;}
    public List<String> getWailaTail(ItemStack s,List<String> l,IWailaDataAccessor a,IWailaConfigHandler c) {return l;}
}
