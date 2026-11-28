package me.desht.modularrouters.legacy;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;
import net.minecraftforge.oredict.OreDictionary;

public final class Settings {
    public static NBTTagCompound tag(ItemStack s) {
        if(!s.hasTagCompound()) s.setTagCompound(new NBTTagCompound());
        return s.getTagCompound();
    }
    static int value(ItemStack s,String key,int fallback) {
        return s.hasTagCompound() && s.getTagCompound().hasKey(key) ? s.getTagCompound().getInteger(key) : fallback;
    }
    public static int augment(ItemStack s,int type) {
        if(s==null || !s.hasTagCompound()) return 0;
        NBTTagList l=s.getTagCompound().getTagList("Augments",10); int count=0;
        for(int i=0;i<l.tagCount();i++) {
            NBTTagCompound entry=l.getCompoundTagAt(i);
            if(entry.getShort("Damage")==type) count+=Math.max(0,entry.getByte("Count"));
        }
        return Math.min(count,64);
    }
    static boolean validAugment(int m,int a) {
        switch(a) {
            case 0: case 7:return m==2;
            case 1:return m==0 || m==1;
            case 2: case 3:return m==2 || m==5 || m==6 || m==9 || m==10 || m==11 || m==17;
            case 4:return true;
            case 5:return m!=12 && m!=11;
            case 6:return m!=3 && m!=4 && m!=10 && m!=11 && m!=12 && m!=14;
            case 8:return m==11;
            case 9:return m==10 || m==11;
            default:return false;
        }
    }
    public static boolean matches(ItemStack module,ItemStack candidate) {
        if(candidate==null || candidate.stackSize<=0) return false;
        if(!module.hasTagCompound()) return true;
        NBTTagCompound opts=module.getTagCompound();
        NBTTagList filters=opts.getTagList("Filter",10);
        boolean found=contains(filters,candidate,opts,true);
        return opts.getBoolean("Whitelist") ? found : !found;
    }
    static int importSamples(ItemStack filter,net.minecraft.inventory.IInventory inv,int side) {
        return importSamples(filter,inv,side,null);
    }
    static int importSamples(ItemStack filter,net.minecraft.inventory.IInventory inv,int side,ItemStack module) {
        if(inv==null) return 0;
        NBTTagList list=tag(filter).getTagList("Filter",10);
        boolean[] occupied=new boolean[54];
        for(int i=0;i<list.tagCount();i++) {
            int slot=list.getCompoundTagAt(i).getByte("Slot");
            if(slot>=0 && slot<54) occupied[slot]=true;
        }
        int[] slots;
        if(inv instanceof net.minecraft.inventory.ISidedInventory)
            slots=((net.minecraft.inventory.ISidedInventory)inv).getAccessibleSlotsFromSide(side);
        else {
            slots=new int[inv.getSizeInventory()];
            for(int i=0;i<slots.length;i++) slots[i]=i;
        }
        if(slots==null) return 0;
        int added=0, next=0;
        NBTTagCompound exact=module!=null && module.hasTagCompound() ?
            (NBTTagCompound) module.getTagCompound().copy() : new NBTTagCompound();
        if(module==null) exact.setBoolean("MatchNBT",true);
        exact.removeTag("UseOre"); // The original bulk-list identity compares item, meta and optional NBT.
        for(int source:slots) {
            while(next<54 && occupied[next]) next++;
            if(next==54) break;
            if(source<0 || source>=inv.getSizeInventory()) continue;
            ItemStack s=inv.getStackInSlot(source);
            if(s==null || s==filter || contains(list,s,exact,false)) continue;
            ItemStack sample=s.copy(); sample.stackSize=1;
            NBTTagCompound entry=sample.writeToNBT(new NBTTagCompound());
            entry.setByte("Slot",(byte)next); list.appendTag(entry); occupied[next]=true; added++;
        }
        java.util.List<ItemStack> sorted=new java.util.ArrayList<ItemStack>();
        for(int i=0;i<list.tagCount();i++) {
            ItemStack entry=ItemStack.loadItemStackFromNBT(list.getCompoundTagAt(i));
            if(entry!=null) sorted.add(entry);
        }
        java.util.Collections.sort(sorted,new java.util.Comparator<ItemStack>() {
            public int compare(ItemStack a,ItemStack b) {
                int group=domain(a).compareTo(domain(b));
                return group!=0 ? group : a.getDisplayName().compareTo(b.getDisplayName());
            }
        });
        NBTTagList packed=new NBTTagList();
        for(int i=0;i<Math.min(54,sorted.size());i++) {
            ItemStack item=sorted.get(i); item.stackSize=1;
            NBTTagCompound t=item.writeToNBT(new NBTTagCompound());
            t.setByte("Slot",(byte)i); packed.appendTag(t);
        }
        tag(filter).setTag("Filter",packed); return added;
    }
    private static boolean contains(NBTTagList list,ItemStack candidate,NBTTagCompound opts,boolean smart) {
        for(int i=0;i<list.tagCount();i++) {
            ItemStack pattern=ItemStack.loadItemStackFromNBT(list.getCompoundTagAt(i));
            if(pattern==null) continue;
            if(smart && pattern.getItem()==ModularRouters.filter) {
                if(smartMatch(pattern,candidate,opts)) return true;
            } else if(simple(pattern,candidate,opts)) return true;
        }
        return false;
    }
    private static boolean simple(ItemStack pattern,ItemStack candidate,NBTTagCompound opts) {
        if(pattern.getItem()==candidate.getItem()
            && (opts.getBoolean("IgnoreMeta") || pattern.getItemDamage()==candidate.getItemDamage())) {
            if(!opts.getBoolean("MatchNBT") || ItemStack.areItemStackTagsEqual(pattern,candidate)) return true;
            if(pattern.hasTagCompound() && candidate.hasTagCompound() && pattern.getTagCompound().hasKey("GEN")) {
                NBTTagCompound a=(NBTTagCompound) pattern.getTagCompound().copy();
                NBTTagCompound b=(NBTTagCompound) candidate.getTagCompound().copy();
                a.removeTag("GEN"); b.removeTag("GEN");
                return a.equals(b);
            }
            return false;
        }
        if(opts.getBoolean("UseOre")) {
            int[] ids=OreDictionary.getOreIDs(candidate);
            for(int a:OreDictionary.getOreIDs(pattern)) for(int b:ids) if(a==b) return true;
        }
        return false;
    }
    private static boolean smartMatch(ItemStack filter,ItemStack candidate,NBTTagCompound opts) {
        NBTTagCompound n=filter.hasTagCompound()?filter.getTagCompound():new NBTTagCompound();
        NBTTagList examples=n.getTagList("Filter",10);
        switch(filter.getItemDamage()) {
            case 0:return contains(examples,candidate,opts,false);
            case 1:
                String domain=domain(candidate);
                if(n.hasKey("Mods")) {
                    java.util.List<String> mods=modList(filter);
                    int index=mods.indexOf(domain);
                    return index>=0 && (n.getInteger("ModsOff")&(1<<index))==0;
                }
                for(int i=0;i<examples.tagCount();i++) {
                    ItemStack sample=ItemStack.loadItemStackFromNBT(examples.getCompoundTagAt(i));
                    if(sample!=null && domain(sample).equals(domain)) return true;
                }
                return false;
            case 2:
                NBTTagList expressions=n.getTagList("Regex",8);
                if(expressions.tagCount()==0 && !n.hasKey("Regex") && filter.hasDisplayName())
                    return regex(filter.getDisplayName(),candidate);
                for(int i=0;i<Math.min(6,expressions.tagCount());i++)
                    if((n.getInteger("RegexOff") & (1<<i))==0 && regex(expressions.getStringTagAt(i),candidate)) return true;
                return false;
            case 3:
                boolean all=n.getBoolean("UseAll"), any=false;
                for(int i=0;i<6;i++) {
                    NBTTagCompound rule=n.getCompoundTag("Rule"+i);
                    if(!rule.getBoolean("Enabled")) continue;
                    any=true;
                    boolean match=compare(candidate,rule);
                    if(match && !all) return true;
                    if(!match && all) return false;
                }
                return any && all;
            default:return false;
        }
    }
    private static boolean regex(String expression,ItemStack candidate) {
        String name=EnumChatFormatting.getTextWithoutFormattingCodes(candidate.getDisplayName());
        if(name==null || expression.isEmpty() || expression.length()>64) return false;
        try {
            return Pattern.compile(expression,Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE)
                .matcher(new MatchText(name,8192)).find();
        } catch(PatternSyntaxException invalid) { return false; }
          catch(MatchLimit exceeded) { return false; }
    }
    private static boolean compare(ItemStack s,NBTTagCompound rule) {
        int actual=inspect(s,rule.getInteger("Subject"));
        if(actual<0) actual=0;
        int target=rule.getInteger("Threshold");
        switch(rule.getInteger("Comparison")) {
            case 1:return actual<=target;
            case 2:return actual==target;
            case 3:return actual!=target;
            case 4:return actual>target;
            case 5:return actual<target;
            default:return actual>=target;
        }
    }
    // Bound the amount of backtracking an anvil-named filter can do on the server.
    private static final class MatchLimit extends RuntimeException {}
    private static final class MatchText implements CharSequence {
        final String text; int left;
        MatchText(String text,int left) { this.text=text; this.left=left; }
        public char charAt(int i) { if(--left<0) throw new MatchLimit(); return text.charAt(i); }
        public int length() { return text.length(); }
        public CharSequence subSequence(int from,int to) { return text.subSequence(from,to); }
        public String toString() { return text; }
    }
    static java.util.List<String> modList(ItemStack filter) {
        java.util.List<String> result=new java.util.ArrayList<String>();
        if(!filter.hasTagCompound()) return result;
        NBTTagCompound n=filter.getTagCompound();
        if(n.hasKey("Mods")) {
            NBTTagList mods=n.getTagList("Mods",8);
            for(int i=0;i<mods.tagCount();i++) result.add(mods.getStringTagAt(i));
        } else {
            NBTTagList examples=n.getTagList("Filter",10);
            for(int i=0;i<examples.tagCount();i++) {
                ItemStack item=ItemStack.loadItemStackFromNBT(examples.getCompoundTagAt(i));
                if(item!=null && !result.contains(domain(item))) result.add(domain(item));
            }
        }
        return result;
    }
    static String domain(ItemStack s) {
        String id=Item.itemRegistry.getNameForObject(s.getItem());
        int colon=id.indexOf(':'); return colon<0?"minecraft":id.substring(0,colon);
    }
    private static int inspect(ItemStack s,int subject) {
        switch(subject) {
            case 0:return s.isItemStackDamageable()?100*(s.getMaxDamage()-s.getItemDamage())/Math.max(1,s.getMaxDamage()):-1;
            case 1:
                if(s.getItem() instanceof IFluidContainerItem) {
                    IFluidContainerItem fc=(IFluidContainerItem)s.getItem(); FluidStack f=fc.getFluid(s);
                    return f==null ? 0 : (int)(100L*f.amount/Math.max(1,fc.getCapacity(s)));
                }
                return FluidContainerRegistry.isFilledContainer(s)?100:(FluidContainerRegistry.isEmptyContainer(s)?0:-1);
            case 2:
                int level=0;
                for(Object value:net.minecraft.enchantment.EnchantmentHelper.getEnchantments(s).values())
                    if(value instanceof Number) level=Math.max(level,((Number)value).intValue());
                return level;
            case 3:return s.getItem() instanceof ItemFood ? ((ItemFood)s.getItem()).func_150905_g(s) : -1;
            case 4:return EnergyInspection.percent(s);
            default:return -1;
        }
    }
}

