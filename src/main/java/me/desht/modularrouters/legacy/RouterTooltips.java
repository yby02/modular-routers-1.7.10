package me.desht.modularrouters.legacy;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import java.util.List;

@SideOnly(Side.CLIENT)
final class RouterTooltips {
    static final String[] DIRECTIONS={"NONE","DOWN","UP","LEFT","RIGHT","FRONT","BACK"};
    static final String[] REDSTONE={"ALWAYS","LOW","HIGH","NEVER","PULSE"};

    private static String tr(String key,Object... args) { return I18n.format(key,args); }
    private static String choice(String[] values,int n) { return values[n>=0 && n<values.length ? n : 0]; }
    private static String property(String title,String value) { return "§e"+tr(title)+": §b"+value; }
    private static String flag(String key,boolean ignored) {
        return (ignored?"§3§m":"§b")+tr("itemText.misc."+key)+"§r";
    }
    static void add(ItemStack s,EntityPlayer p,List<String> lines) {
        if(p!=null && p.openContainer instanceof RouterContainer && s.getItem()==ModularRouters.module) {
            RouterTile tile=((RouterContainer)p.openContainer).tile;
            for(int i=1;i<=9;i++) if(tile.internal(i)==s) {lines.add(tr("itemText.misc.configureHint",RouterConfig.configKey));break;}
        }
        if(GuiScreen.isCtrlKeyDown()) { usage(s,lines); return; }
        if(!RouterConfig.alwaysShowSettings && !GuiScreen.isShiftKeyDown()) {
            lines.add(tr("itemText.misc.holdShiftCtrl")); return;
        }
        NBTTagCompound n=s.hasTagCompound()?s.getTagCompound():new NBTTagCompound();
        if(s.getItem()==ModularRouters.module) module(s,n,lines);
        else if(s.getItem()==ModularRouters.upgrade) upgrade(s,n,lines);
        else if(s.getItem()==ModularRouters.filter) filter(s,n,lines);
        lines.add(tr("itemText.misc.holdCtrl"));
    }
    static void usage(ItemStack s,List<String> out) {
        EntityPlayer player=Minecraft.getMinecraft().thePlayer;
        RouterTile router=player!=null && player.openContainer instanceof RouterContainer?((RouterContainer)player.openContainer).tile:null;
        int tickRate=router==null?20:Math.max(ModularRouters.minTicks,ModularRouters.baseTicks-ModularRouters.ticksPerUpgrade*router.upgrade(1));
        Object[] params={};
        if(RouterTile.isType(s,ModularRouters.upgrade,0)) params=new Object[]{router==null?1:1<<Math.min(6,router.upgrade(0)),6};
        if(RouterTile.isType(s,ModularRouters.upgrade,1)) params=new Object[]{tickRate/20f,tickRate,
            Math.max(0,(int)Math.ceil((ModularRouters.baseTicks-ModularRouters.minTicks)/(double)ModularRouters.ticksPerUpgrade))};
        if(RouterTile.isType(s,ModularRouters.upgrade,5)) params=new Object[]{RouterConfig.mBperFluidUpgrade};
        addWrapped(out,tr("itemText.usage."+s.getUnlocalizedName(),params));
        if(router!=null && RouterTile.isType(s,ModularRouters.upgrade,5))
            out.add(tr("itemText.usage.item.fluidUpgradeRouter",router.fluidRate()));
        if((RouterTile.isType(s,ModularRouters.module,4) || RouterTile.isType(s,ModularRouters.module,10)) && !s.isItemEnchanted())
            addWrapped(out,tr("itemText.misc.enchantBreakerHint"));
        if(s.getItem()==ModularRouters.module && RouterItem.targeted(s.getItemDamage()))
            addWrapped(out,tr(s.getItemDamage()==17?"itemText.targetingHintMulti":"itemText.targetingHint"));
    }
    static void addWrapped(List<String> out,String text) {
        for(String line:text.replace("\\n","\n").split("\n",-1))
            out.addAll(Minecraft.getMinecraft().fontRenderer.listFormattedStringToWidth(line,265));
    }
    private static void module(ItemStack s,NBTTagCompound n,List<String> lines) {
        int m=s.getItemDamage(),dir=n.getInteger("Direction");
        if(!RouterItem.targeted(m) && m!=13 && m!=15)
            lines.add(property("guiText.label.direction",tr(dir==0 && (m==2 || m==12)?"guiText.tooltip.allDirections":"guiText.tooltip."+choice(DIRECTIONS,dir))));
        samples(n,"Filter",tr("itemText.misc."+(n.getBoolean("Whitelist")?"whitelist":"blacklist")),false,lines);
        lines.add(property("itemText.misc.flags",flag("IGNORE_META",n.getBoolean("IgnoreMeta"))+" / "+
                flag("IGNORE_NBT",!n.getBoolean("MatchNBT"))+" / "+flag("IGNORE_OREDICT",!n.getBoolean("UseOre"))+" / "+
                flag("TERMINATE",!n.getBoolean("Terminate"))));
        if(m==2 || m==5 || m==6 || m==9 || m==10 || m==11 || m==17) {
            int base=Modules.baseRange(s), range=Modules.range(s);
            lines.add("§e"+tr("itemText.misc.rangeInfo",range>base?"§a":range<base?"§c":"§b",range,base,Modules.maxRange(s)));
        }
        int rs=Settings.augment(s,4)>0?n.getInteger("RedstoneMode"):0;
        boolean header=false;
        for(int i=0;i<10;i++) {
            int count=Settings.augment(s,i); if(count<=0) continue;
            if(!header) { lines.add("§a"+tr("itemText.augments")); header=true; }
            String suffix="";
            if(i==1) suffix=tr("itemText.augments.pickupDelay",count*10,count/2f);
            if(i==4) suffix=tr("guiText.tooltip.redstone."+choice(REDSTONE,rs));
            if(i==5) suffix=tr(m==14?"guiText.tooltip.regulator.labelFluid":"guiText.tooltip.regulator.label",n.getInteger("RegulateAmount"));
            if(i==6) suffix=tr("itemText.augments.stackInfo",1<<Math.min(6,count));
            lines.add(" • §2"+(count>1?count+" x ":"")+new ItemStack(ModularRouters.augment,1,i).getDisplayName()
                +(suffix.isEmpty()?"":"§b - "+suffix));
        }
        if(RouterItem.targeted(m)) {
            NBTTagList ts=n.getTagList("Targets",10);
            EntityPlayer p=Minecraft.getMinecraft().thePlayer;
            for(int i=0;i<ts.tagCount();i++) {
                NBTTagCompound t=ts.getCompoundTagAt(i);
                lines.add(tr("chatText.misc.target",RouterItem.targetName(t)));
                if(p!=null && p.openContainer instanceof RouterContainer) {
                    RouterTile router=((RouterContainer)p.openContainer).tile;
                    String state=RouterItem.validate(s,p.dimension,router.xCoord,router.yCoord,router.zCoord,t,false);
                    if(!state.equals("OK")) lines.add(tr("chatText.targetValidation."+state));
                }
            }
        }
        switch(m) {
            case 1: lines.add(tr("itemText.misc.flingerDetails",n.getFloat("Speed"),n.getFloat("Pitch"),n.getFloat("Yaw"))); break;
            case 2:
                if(Settings.augment(s,7)>0) {
                    int xp=n.getInteger("XPFluidType"); String title=tr("mr.XPFluidType."+xp);
                    String[] liquids={"","","xpjuice","experience","essence"};
                    if(xp>=2 && xp<liquids.length) {
                        Fluid f=FluidRegistry.getFluid(liquids[xp]); if(f!=null) title=f.getLocalizedName(new FluidStack(f,1000));
                    } else if(xp==0) title=new ItemStack(Items.experience_bottle).getDisplayName();
                    lines.add(property("guiText.label.xpVacuum",title));
                    if(xp>=2 && n.getBoolean("AutoEject")) lines.add("§a"+tr("guiText.tooltip.xpVacuum.ejectFluid"));
                }
                break;
            case 4: case 10:
                ItemStack pick=ItemStack.loadItemStackFromNBT(n.getCompoundTag("Pickaxe"));
                if(pick==null) pick=new ItemStack(Items.iron_pickaxe);
                lines.add(tr("itemText.misc.breakerModulePick",pick.getDisplayName()));
                NBTTagList ench=pick.getEnchantmentTagList();
                if(ench!=null) for(int i=0;i<ench.tagCount();i++) {
                    NBTTagCompound e=ench.getCompoundTagAt(i);int id=e.getShort("id");
                    if(id>=0 && id<Enchantment.enchantmentsList.length && Enchantment.enchantmentsList[id]!=null)
                        lines.add("§e▶ §b"+Enchantment.enchantmentsList[id].getTranslatedName(e.getShort("lvl")));
                }
                if(m==10) lines.add(tr("itemText.extruder.mode."+choice(REDSTONE,rs)));
                break;
            case 11:samples(n,"Template",tr("itemText.extruder2.template"),true,lines);break;
            case 12:lines.add(tr("itemText.misc.redstoneLevel",Settings.value(s,"SignalLevel",15),
                tr("itemText.misc.strongSignal."+n.getBoolean("StrongSignal"))));break;
            case 13:lines.add(tr("itemText.security.owner",owner(n,"PlayerName","PlayerId")));
                lines.add(property("itemText.misc.operation",tr("tile.item_router.name")+" "+(n.getInteger("Operation")==0?"←":"→")+" "+
                    tr("guiText.label.playerSect."+choice(new String[]{"MAIN","ARMOR","ENDER","OFFHAND"},n.getInteger("Section")))));break;
            case 14:
                lines.add(tr("itemText.fluid.direction",tr("itemText.fluid.direction."+(n.getInteger("FluidDir")==0?"IN":"OUT"))));
                lines.add(tr("itemText.fluid.maxTransfer",Settings.value(s,"MaxTransfer",1000)));break;
            case 16:
                int action=n.getInteger("ActionType");
                lines.add(property("guiText.tooltip.activator.action",tr("itemText.activator.action."+choice(new String[]{"ACTIVATE_BLOCK","USE_ITEM","USE_ITEM_ON_ENTITY"},action))));
                if(action!=2) lines.add(property("guiText.tooltip.activator.lookDirection",tr("itemText.activator.direction."+
                    choice(new String[]{"LEVEL","ABOVE","BELOW"},n.getInteger("LookDirection")))));
                if(n.getBoolean("Sneaking")) lines.add("§e"+tr("guiText.tooltip.activator.sneak"));break;
            case 17:lines.add(property("guiText.tooltip.distributor.strategy",tr("itemText.distributor.strategy."+
                choice(new String[]{"ROUND_ROBIN","RANDOM","NEAREST_FIRST","FURTHEST_FIRST"},n.getInteger("DistStrategy")))));break;
            default:break;
        }
    }
    private static String owner(NBTTagCompound n,String name,String id) {
        return n.hasKey(name)?n.getString(name):(n.hasKey(id)?n.getString(id):"???");
    }
    private static void samples(NBTTagCompound n,String key,String title,boolean counts,List<String> lines) {
        NBTTagList l=n.getTagList(key,10);
        lines.add("§e"+title+(title.endsWith(":")?"":":")+(l.tagCount()==0?" §b§o"+tr("itemText.misc.noItems"):""));
        for(int i=0;i<l.tagCount();i++) {
            ItemStack v=ItemStack.loadItemStackFromNBT(l.getCompoundTagAt(i)); if(v==null) continue;
            lines.add(" • §b"+(counts?v.stackSize+" x ":"")+(v.getItem()==ModularRouters.filter?"§o":"")+v.getDisplayName());
        }
    }
    private static void upgrade(ItemStack s,NBTTagCompound n,List<String> lines) {
        switch(s.getItemDamage()) {
            case 2:lines.add(tr("itemText.security.owner",owner(n,"OwnerName","AllowedPlayer")));
                NBTTagCompound players=n.getCompoundTag("Players");
                if(!players.hasNoTags()) {
                    lines.add(tr("itemText.security.count",players.func_150296_c().size(),6));
                    for(Object id:players.func_150296_c()) lines.add(" • "+players.getString((String)id));
                }
                break;
            case 3:Block b=(Block)Block.blockRegistry.getObject(n.getString("CamoBlock"));
                if(b!=null && n.hasKey("CamoBlock")) lines.add(tr("itemText.camouflage.held",new ItemStack(b,1,n.getInteger("CamoMeta")).getDisplayName()));
                break;
            case 4:lines.add(tr("itemText.sync.tuning",n.getInteger("Phase")));break;
            default:break;
        }
    }
    private static void filter(ItemStack s,NBTTagCompound n,List<String> lines) {
        int m=s.getItemDamage();
        NBTTagList items=n.getTagList("Filter",10);
        if(m==0) lines.add(tr("itemText.misc.bulkItemFilter.count",items.tagCount()));
        if(m==1 || m==2) {
            List<String> entries=AuxiliaryContainer.rows(s,m==1?"Mods":"Regex");
            lines.add(tr(m==1?"itemText.misc.modFilter.count":"itemText.misc.regexFilter.count",entries.size()));
            int disabled=n.getInteger(m==1?"ModsOff":"RegexOff");
            for(int i=0;i<entries.size();i++) lines.add(" • "+((disabled & 1<<i)==0?"§b":"§8§m")+entries.get(i));
        }
        if(m==3) for(NBTTagCompound r:AuxiliaryContainer.rules(s)) {
            lines.add(" • "+(r.getBoolean("Enabled")?"§b":"§8§m")+tr("mr.Subject."+r.getInteger("Subject"))+" "+tr("mr.Comparison."+r.getInteger("Comparison"))+" "+r.getInteger("Threshold"));
        }
    }
}
