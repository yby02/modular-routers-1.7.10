package me.desht.modularrouters.probe;

import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.IRecipeHandler;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.oredict.OreDictionary;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Mod(modid="routerrecipeprobe",name="Router NEI integration test",version="1",dependencies="required-after:modularrouters;required-after:NotEnoughItems")
public final class RecipeViewerProbe {
    private static final boolean ENUMERATE_ONLY=Boolean.getBoolean("router.recipe.enumerateOnly");
    private static final String BLANK = "modularrouters:blank_module";
    private static final String[] EXPECTED = {
        "blank dropper", "m0 gunpowder", "blank hopper ender_eye", "blank dispenser #dirt", "blank iron_pickaxe",
        "blank bow arrow", "m5 ender_eye", "m6 end_stone ender_chest", "blank sticky_piston", "m8 ender_eye",
        "blank m3 m4", "blank #chestWood", "blank comparator", "diamond_helmet m7 skull m9 diamond_chestplate",
        "cauldron #blockGlass blank #blockGlass", "blank lava_bucket", "#dustRedstone lever #dustRedstone dispenser blank dispenser #dustRedstone #blockQuartz #dustRedstone",
        "m6 m6 blank m6"
    };
    private enum Stage { MENU, WORLD, QUERY, CAPTURE, DONE }
    private final List<String> rows = new ArrayList<String>();
    private Stage stage = Stage.MENU;
    private int meta, ticks, passed;
    private boolean haveScreenshot;
    private long since = System.currentTimeMillis();
    private String selected = "";

    @Mod.EventHandler public void init(FMLInitializationEvent e) { FMLCommonHandler.instance().bus().register(this); }
    private void go(Stage s) { stage=s; ticks=0; since=System.currentTimeMillis(); }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if(e.phase != TickEvent.Phase.END || stage == Stage.DONE) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            ticks++;
            if(System.currentTimeMillis()-since>120000L) throw new AssertionError("Timed out in " + stage);
            if(stage==Stage.MENU && mc.currentScreen instanceof GuiMainMenu) {
                go(Stage.WORLD);
                mc.gameSettings.pauseOnLostFocus=false;
                mc.launchIntegratedServer("RouterRecipes","RouterRecipes",new WorldSettings(1710L,WorldSettings.GameType.CREATIVE,false,false,WorldType.FLAT));
            } else if(stage==Stage.WORLD && mc.thePlayer!=null && mc.theWorld!=null && ticks>100) {
                go(Stage.QUERY);
            } else if(stage==Stage.QUERY) {
                query(mc);
                go(Stage.CAPTURE);
            } else if(stage==Stage.CAPTURE && ticks>=12) {
                if(!ENUMERATE_ONLY && mc.currentScreen instanceof GuiRecipe && selected.startsWith("PASS") && (meta==4 || (meta==10 && !haveScreenshot) || (meta==17 && !haveScreenshot))) {
                    ScreenShotHelper.saveScreenshot(mc.mcDataDir,"module-recipe-"+meta+".png",mc.displayWidth,mc.displayHeight,mc.getFramebuffer());
                    haveScreenshot = true;
                }
                rows.add(selected);
                System.out.println("[RecipeViewer] " + selected);
                if(++meta<EXPECTED.length) go(Stage.QUERY);
                else finish(mc,ENUMERATE_ONLY?"ENUMERATED "+EXPECTED.length:"CHECKED " + passed + "/" + EXPECTED.length);
            }
        } catch(Throwable t) {
            t.printStackTrace();
            finish(mc,"FAIL " + stage + " meta=" + meta + " " + t);
        }
    }

    private static boolean matches(String key, PositionedStack ingredient) {
        for(ItemStack stack:ingredient.items) {
            if(stack==null || stack.getItem()==null) continue;
            if(key.startsWith("#")) {
                for(int id:OreDictionary.getOreIDs(stack)) if(key.substring(1).equals(OreDictionary.getOreName(id))) return true;
                for(ItemStack alternative:OreDictionary.getOres(key.substring(1))) if(OreDictionary.itemMatches(alternative,stack,false)) return true;
            } else {
                String name=key.equals("blank") ? BLANK : (key.startsWith("m") && key.length()>1 && Character.isDigit(key.charAt(1))) ? "modularrouters:module" : "minecraft:"+key;
                if(name.equals(String.valueOf(GameRegistry.findUniqueIdentifierFor(stack.getItem()))) &&
                    (!"modularrouters:module".equals(name) || stack.getItemDamage()==Integer.parseInt(key.substring(1)))) return true;
            }
        }
        return false;
    }
    private boolean match(List<PositionedStack> page) {
        List<String> wanted = new ArrayList<String>(Arrays.asList(EXPECTED[meta].split(" ")));
        if(wanted.size()!=page.size()) return false;
        for(PositionedStack ingredient:page) {
            int found=-1;
            for(int k=0;k<wanted.size();k++) if(matches(wanted.get(k),ingredient)) { found=k; break; }
            if(found<0) return false;
            wanted.remove(found);
        }
        return wanted.isEmpty();
    }
    private String display(List<PositionedStack> page) {
        List<String> names=new ArrayList<String>();
        for(PositionedStack slot:page) {
            ItemStack item=slot.item;
            names.add(item==null?"null":GameRegistry.findUniqueIdentifierFor(item.getItem())+"@"+item.getItemDamage()+"["+slot.relx+","+slot.rely+"]");
        }
        return names.toString();
    }
    private boolean bookPage(ItemStack query) throws Exception {
        Class<?> api=Class.forName("project.studio.manametalmod.MMM");
        List<?> recipes=(List<?>)api.getMethod("findRecipeNONBT",ItemStack.class).invoke(null,query);
        if(recipes==null || recipes.isEmpty()) return false;
        Object[] entry=(Object[])api.getMethod("getRecipeInputs",net.minecraft.item.crafting.IRecipe.class).invoke(null,recipes.get(0));
        List<PositionedStack> materials=new ArrayList<PositionedStack>();
        if(entry!=null) for(int i=0;i<entry.length;i++) {
            Object value=entry[i];
            if(value==null) continue;
            List<?> alternatives=(List<?>)value.getClass().getMethod("getItem").invoke(value);
            if(alternatives==null || alternatives.isEmpty() || alternatives.get(0)==null) continue;
            materials.add(new PositionedStack(alternatives,16*(i%3),16*(i/3),false));
        }
        rows.add("BOOK "+meta+" "+(match(materials)?"PASS":"MISSING")+" "+display(materials));
        return match(materials);
    }
    private void query(Minecraft mc) throws Exception {
        mc.displayGuiScreen(new GuiInventory(mc.thePlayer));
        ItemStack query=new ItemStack(GameRegistry.findItem("modularrouters","module"),1,meta);
        if(!ENUMERATE_ONLY) bookPage(query);
        boolean opened=GuiCraftingRecipe.openRecipeGui("item",query);
        selected="MISSING "+meta+" "+query.getDisplayName();
        if(!opened || !(mc.currentScreen instanceof GuiRecipe)) return;
        GuiRecipe<?> gui=(GuiRecipe<?>)mc.currentScreen;
        int foundType=-1, foundIndex=-1, matchedResults=0, selfOnly=0;
        for(int h=0;h<gui.currenthandlers.size();h++) {
            IRecipeHandler handler=gui.currenthandlers.get(h);
            for(int index=0;index<handler.numRecipes();index++) {
                PositionedStack output=handler.getResultStack(index);
                if(output==null || output.item==null || !output.item.isItemEqual(query)) continue;
                matchedResults++;
                List<PositionedStack> page=handler.getIngredientStacks(index);
                if(page==null) continue;
                if(page.size()==1 && matches("m"+meta,page.get(0))) selfOnly++;
                if(ENUMERATE_ONLY) continue;
                if(!match(page)) {if(foundType==-1) selected+=" {"+handler.getHandlerId()+":"+display(page)+"}";continue;}
                if(foundType<0) {
                    foundType=h; foundIndex=index;
                    selected="PASS "+meta+" "+query.getDisplayName()+" "+handler.getHandlerId()+" "+display(page);
                }
            }
        }
        if(foundType>=0) {
            gui.setRecipePage(foundType,foundIndex);
            if(gui.getHandler()!=gui.currenthandlers.get(foundType) || !gui.getRecipeIndices().contains(foundIndex)) throw new AssertionError("NEI page selection mismatch");
            passed++;
        }
        if(ENUMERATE_ONLY) selected="ENUM "+meta;
        selected+=" visibleResults="+matchedResults+" sameModuleOnly="+selfOnly;
    }
    private void finish(Minecraft mc,String status) {
        go(Stage.DONE);
        try {
            rows.add(status);
            Files.write(new File(mc.mcDataDir,"nei-recipes.txt").toPath(),rows,StandardCharsets.UTF_8);
        } catch(Exception e) {e.printStackTrace();}
        System.out.println("[RecipeViewer] "+status);
        mc.shutdown();
    }
}
