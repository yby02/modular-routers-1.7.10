package me.desht.modularrouters.legacy;

import net.minecraftforge.common.config.Configuration;

public final class RouterConfig {
    private RouterConfig() {}
    private static final int[] baseRanges = new int[18], maxRanges = new int[18];
    public static int ecoTimeout=100, lowPowerTickRate=100, fluidBaseTransferRate=50;
    public static int fluidMaxTransferRate=400, mBperFluidUpgrade=10;
    public static boolean senderParticles=true, pullerParticles=true, placerParticles=false, breakerParticles=true;
    public static boolean vacuumParticles=true, flingerEffects=true, extruderSound=true, extruderPushEntities=true;
    public static boolean backgroundTint=true, breakerHarvestLimit=true, startWithGuide=false, alwaysShowSettings=true;
    public static String configKey="c";

    public static void load(Configuration cfg) {
        ModuleEffects.init();
        range(cfg,2,"vacuum",6,12);
        range(cfg,5,"sender1",8,16);
        range(cfg,6,"sender2",24,48);
        baseRanges[17]=baseRanges[6]; maxRanges[17]=maxRanges[6];
        range(cfg,9,"puller2",12,24);
        range(cfg,10,"extruder",12,24);
        range(cfg,11,"extruder2",24,48);
        senderParticles=effect(cfg,"senderParticles",true,"Display the item transfer beam of Sender modules.");
        pullerParticles=effect(cfg,"pullerParticles",true,"Display the pull beam of Puller Mk2.");
        placerParticles=effect(cfg,"placerParticles",false,"Display block particles upon placement.");
        breakerParticles=effect(cfg,"breakerParticles",true,"Display block debris when harvesting.");
        vacuumParticles=effect(cfg,"vacuumParticles",true,"Show particles at collected items.");
        flingerEffects=effect(cfg,"flingerEffects",true,"Enable smoke and thud sounds on the Flinger.");
        extruderSound=effect(cfg,"extruderSound",true,"Play block sounds during extension and retraction.");
        extruderPushEntities=effect(cfg,"extruderPushEntities",true,"Let extending Extruders push entities.");
        backgroundTint=effect(cfg,"backgroundTint",true,"Tint each module configuration screen.");
        breakerHarvestLimit=effect(cfg,"breakerHarvestLimit",true,"Respect the harvest level of the crafting pickaxe.");
        ecoTimeout=cfg.getInt("ecoTimeout","router",100,20,360000,"Idle ticks before eco mode.");
        lowPowerTickRate=cfg.getInt("lowPowerTickRate","router",100,20,360000,"Eco mode operation interval.");
        fluidBaseTransferRate=cfg.getInt("fluidBaseTransferRate","router",50,1,1000000,"Base mB/t in each direction.");
        fluidMaxTransferRate=cfg.getInt("fluidMaxTransferRate","router",400,1,1000000,"Maximum mB/t in each direction.");
        mBperFluidUpgrade=cfg.getInt("mBperFluidUpgrade","router",10,1,1000000,"Additional mB/t per fluid upgrade.");
        configKey=cfg.getString("configKey","router","c","Configure the module under the cursor.");
        startWithGuide=cfg.getBoolean("startWithGuide","misc",false,"Give new players a guide.");
        alwaysShowSettings=cfg.getBoolean("alwaysShowSettings","misc",true,"Show module settings without Shift.");
    }
    private static boolean effect(Configuration cfg,String key,boolean fallback,String desc) {
        return cfg.getBoolean(key,"module",fallback,desc);
    }
    private static void range(Configuration cfg,int id,String key,int base,int maximum) {
        baseRanges[id]=cfg.getInt(key+"BaseRange","module",base,1,4096,"Base range in blocks.");
        maxRanges[id]=cfg.getInt(key+"MaxRange","module",maximum,1,4096,"Maximum range with augments.");
    }
    static int base(int type) { return type>=0 && type<18 ? Math.max(1,baseRanges[type]) : 1; }
    static int maximum(int type) { return type>=0 && type<18 ? Math.max(1,maxRanges[type]) : 1; }
    public static int maxFluidPerCycle() { return (int)Math.min(Integer.MAX_VALUE,(long)ModularRouters.baseTicks*fluidMaxTransferRate); }
}
