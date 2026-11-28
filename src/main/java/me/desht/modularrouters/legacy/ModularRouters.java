package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraftforge.common.config.Configuration;

@Mod(modid = "modularrouters", name = "Modular Routers", version = "1.7.10-1.1.0", acceptedMinecraftVersions = "[1.7.10]", guiFactory="me.desht.modularrouters.legacy.ConfigGuiFactory")
public class ModularRouters {
    @Mod.Instance("modularrouters") public static ModularRouters instance;
    @SidedProxy(clientSide="me.desht.modularrouters.legacy.ClientGuiHandler", serverSide="me.desht.modularrouters.legacy.GuiHandler")
    public static GuiHandler gui;
    public static final String ID = "modularrouters";
    public static final CreativeTabs TAB = new CreativeTabs(ID) {
        public Item getTabIconItem() { return Item.getItemFromBlock(router); }
    };
    public static int appearanceRenderId;
    public static RouterBlock router;
    public static RouterItem module, upgrade, augment, filter;
    public static Item blankModule, blankUpgrade, augmentCore, overrideCard, guide;
    public static int baseTicks, ticksPerUpgrade, minTicks;

    static Configuration configuration;
    static void loadConfiguration() {
        Configuration cfg=configuration;
        baseTicks = cfg.getInt("baseTickRate", "router", 20, 1, 1200, "Ticks between operations.");
        ticksPerUpgrade = cfg.getInt("ticksPerUpgrade", "router", 2, 1, 20, "Ticks saved per speed upgrade.");
        minTicks = cfg.getInt("hardMinTickRate", "router", 2, 1, 1200, "Minimum operation interval.");
        RouterConfig.load(cfg);
        if (cfg.hasChanged()) cfg.save();
    }
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        configuration=new Configuration(e.getSuggestedConfigurationFile());
        loadConfiguration();
        router = new RouterBlock();
        GameRegistry.registerBlock(router, RouterBlockItem.class, "item_router");
        GameRegistry.registerTileEntity(RouterTile.class, ID + ":item_router");
        TemplateFrame.register();
        module = variants("module","dropper flinger vacuum placer breaker sender1 sender2 sender3 puller puller2 extruder extruder2 detector player fluid void activator distributor");
        upgrade = variants("upgrade","stack speed security camouflage sync fluid muffler blast");
        augment = variants("augment","fast_pickup pickup_delay range_up range_down redstone regulator stack xp_vacuum mimic pushing");
        filter = variants("filter","bulkitem mod regex inspection");
        blankModule = basic("blank_module");
        blankUpgrade = basic("blank_upgrade");
        augmentCore = basic("augment_core");
        overrideCard = basic("override_card");
        guide = new GuideItem();
        GameRegistry.registerItem(guide,"guidebook");
    }
    private static RouterItem variants(String key, String names) {
        RouterItem item = new RouterItem(key, names.split(" "));
        GameRegistry.registerItem(item, key);
        return item;
    }
    private static Item basic(String key) {
        Item item = new Item().setUnlocalizedName(key).setTextureName(ID + ":" + key).setCreativeTab(TAB);
        GameRegistry.registerItem(item,key);
        return item;
    }
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    private void registerClient() {
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new ConfigGuiFactory());
        appearanceRenderId=cpw.mods.fml.client.registry.RenderingRegistry.getNextAvailableRenderId();
        cpw.mods.fml.client.registry.RenderingRegistry.registerBlockHandler(new AppearanceRenderer());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new TargetOverlay());
    }
    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        NetworkRegistry.INSTANCE.registerGuiHandler(instance, gui);
        cpw.mods.fml.common.event.FMLInterModComms.sendMessage("Waila","register","me.desht.modularrouters.legacy.WailaRouter.register");
        Recipes.register();
        FilterText.register();
        ModuleSettingPacket.register();
        GameRegistry.addShapelessRecipe(new net.minecraft.item.ItemStack(guide),blankModule,net.minecraft.init.Items.book);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new GuideItem.Starter());
        if(e.getSide().isClient()) registerClient();
    }
}

