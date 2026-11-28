package me.desht.modularrouters.legacy;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;

final class ConfigOption {
    static final String[] MODULE_KEYS = {"Direction","Whitelist","IgnoreMeta","MatchNBT","UseOre","Terminate","RedstoneMode","RegulateAmount","Speed","Pitch","Yaw","XPFluidType","AutoEject","SignalLevel","StrongSignal","Operation","Section","FluidDir","MaxTransfer","ForceEmpty","ActionType","LookDirection","Sneaking","DistStrategy"};
    static ConfigOption find(ItemStack stack,String key) {
        if(stack==null) return null;
        for(ConfigOption opt:forItem(stack)) if(opt.key.equals(key)) return opt;
        return null;
    }
    float value(ItemStack stack) {
        if(kind!=Kind.DECIMAL) return get(stack);
        NBTTagCompound n=scope(stack.getTagCompound(),false);
        return n==null || !n.hasKey(key) ? initial/10F : n.getFloat(key);
    }
    boolean set(ItemStack stack,float v) {
        if(Float.isInfinite(v) || Float.isNaN(v)) return false;
        float lo=kind==Kind.DECIMAL?min/10F:min, hi=kind==Kind.DECIMAL?max/10F:max;
        if(v<lo || v>hi || kind!=Kind.DECIMAL && Math.floor(v)!=v) return false;
        NBTTagCompound n=scope(Settings.tag(stack),true);
        if(kind==Kind.DECIMAL) n.setFloat(key,v);
        else if(kind==Kind.SWITCH) n.setBoolean(key,v!=0);
        else n.setInteger(key,(int)v);
        return true;
    }
    enum Kind { SWITCH, CHOICE, NUMBER, DECIMAL }
    final String key;
    final Kind kind;
    final int min,max,initial,step;
    private ConfigOption(String key,Kind kind,int min,int max,int initial,int step) {
        this.key=key; this.kind=kind; this.min=min; this.max=max; this.initial=initial; this.step=step;
    }
    private static ConfigOption flag(String key) { return new ConfigOption(key,Kind.SWITCH,0,1,0,1); }
    private static ConfigOption choice(String key,int max) { return new ConfigOption(key,Kind.CHOICE,0,max,0,1); }
    private static ConfigOption number(String key,int min,int max,int initial,int step) { return new ConfigOption(key,Kind.NUMBER,min,max,initial,step); }
    private static ConfigOption decimal(String key,int min,int max,int initial,int step) { return new ConfigOption(key,Kind.DECIMAL,min,max,initial,step); }
    static List<ConfigOption> forItem(ItemStack s) {
        List<ConfigOption> opts=new ArrayList<ConfigOption>();
        int m=s.getItemDamage();
        if(s.getItem()==ModularRouters.filter) {
            if(m==3) {
                opts.add(choice("RuleSlot",5)); opts.add(flag("Enabled")); opts.add(flag("UseAll"));
                opts.add(choice("Subject",4)); opts.add(choice("Comparison",5));
                opts.add(number("Threshold",0,100,0,1));
            }
            return opts;
        }
        if(m!=6 && m!=7 && m!=9 && m!=13 && m!=15 && m!=17) opts.add(choice("Direction",6));
        opts.add(flag("Whitelist")); opts.add(flag("IgnoreMeta")); opts.add(flag("MatchNBT"));
        opts.add(flag("UseOre")); opts.add(flag("Terminate"));
        if(Settings.augment(s,4)>0) opts.add(choice("RedstoneMode",4));
        if(Settings.augment(s,5)>0) opts.add(number("RegulateAmount",0,m==14?100:64,0,1));
        if(m==1) {
            opts.add(decimal("Speed",0,200,0,1)); opts.add(decimal("Pitch",-900,900,0,50)); opts.add(decimal("Yaw",-600,600,0,50));
        } else if(m==2 && Settings.augment(s,7)>0) {
            opts.add(choice("XPFluidType",4)); opts.add(flag("AutoEject"));
        } else if(m==12) {
            opts.add(number("SignalLevel",0,15,15,1)); opts.add(flag("StrongSignal"));
        } else if(m==13) {
            opts.add(choice("Operation",1)); opts.add(choice("Section",OffhandSupport.available()?3:2));
        } else if(m==14) {
            opts.add(choice("FluidDir",1)); opts.add(number("MaxTransfer",0,RouterConfig.maxFluidPerCycle(),1000,1)); opts.add(flag("ForceEmpty"));
        } else if(m==16) {
            opts.add(choice("ActionType",2)); opts.add(choice("LookDirection",2)); opts.add(flag("Sneaking"));
        } else if(m==17) opts.add(choice("DistStrategy",3));
        return opts;
    }
    private NBTTagCompound scope(NBTTagCompound n,boolean create) {
        if(n==null || !(key.equals("Subject") || key.equals("Enabled") || key.equals("Threshold") || key.equals("Comparison"))) return n;
        String name="Rule"+n.getInteger("RuleSlot");
        if(create && !n.hasKey(name)) n.setTag(name,new NBTTagCompound());
        return n.getCompoundTag(name);
    }
    private int get(ItemStack s) {
        NBTTagCompound n=scope(s.getTagCompound(),false);
        if(n==null || !n.hasKey(key)) return initial;
        if(kind==Kind.SWITCH) return n.getBoolean(key)?1:0;
        if(kind==Kind.DECIMAL) return Math.round(10*n.getFloat(key));
        return n.getInteger(key);
    }
    void change(ItemStack s,int dir,boolean coarse) {
        int v=get(s);
        if(kind==Kind.SWITCH) v=1-v;
        else if(kind==Kind.CHOICE) v=(v+dir+max+1)%(max+1);
        else v=Math.max(min,Math.min(max,v+dir*step*(coarse?10:1)));
        NBTTagCompound n=scope(Settings.tag(s),true);
        if(key.equals("Subject") || key.equals("Threshold") || key.equals("Comparison")) n.setBoolean("Enabled",true);
        if(kind==Kind.SWITCH) n.setBoolean(key,v!=0);
        else if(kind==Kind.DECIMAL) n.setFloat(key,v/10F);
        else n.setInteger(key,v);
    }
    String label(ItemStack s) {
        int v=get(s);
        String desc=kind==Kind.SWITCH ? StatCollector.translateToLocal(v==0?"mr.off":"mr.on") :
            kind==Kind.CHOICE ? StatCollector.translateToLocal("mr."+key+"."+v) :
            kind==Kind.DECIMAL ? Float.toString(v/10F) : Integer.toString(v);
        return StatCollector.translateToLocal("mr."+key)+"  "+desc;
    }
}

