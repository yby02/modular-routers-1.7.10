package me.desht.modularrouters.legacy;

import cpw.mods.fml.client.IModGuiFactory;
import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.client.config.IConfigElement;
import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Property;

public final class ConfigGuiFactory implements IModGuiFactory {
    public void initialize(Minecraft mc) {}
    public Class<? extends GuiScreen> mainConfigGuiClass() {return Screen.class;}
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {return Collections.emptySet();}
    public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement e) {return null;}
    @SubscribeEvent public void changed(ConfigChangedEvent.OnConfigChangedEvent event) {
        if(ModularRouters.ID.equals(event.modID)) ModularRouters.loadConfiguration();
    }
    public static final class Screen extends GuiConfig {
        public Screen(GuiScreen parent) {
            super(parent,categories(),ModularRouters.ID,false,false,I18n.format("gui.config.title"));
        }
        private static List<IConfigElement> categories() {
            List<IConfigElement> options=new ArrayList<IConfigElement>();
            for(String name:new String[]{"router","module","misc"}) {
                ConfigCategory category=ModularRouters.configuration.getCategory(name);
                category.setLanguageKey("gui.config.ctgy."+name);
                for(Property prop:category.getOrderedValues()) {
                    String key=prop.getName();
                    prop.setLanguageKey("gui.config."+(key.equals("hardMinTickRate")?"hardMinTicks":key));
                }
                options.add(new ConfigElement(category));
            }
            return options;
        }
    }
}
