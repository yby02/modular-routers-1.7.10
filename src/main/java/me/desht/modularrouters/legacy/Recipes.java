package me.desht.modularrouters.legacy;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.item.crafting.IRecipe;
import net.minecraftforge.oredict.RecipeSorter;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

public final class Recipes {
    private static ItemStack vanilla(String key,int damage) {
        Item item=(Item)Item.itemRegistry.getObject("minecraft:"+key);
        if(item==null) throw new IllegalStateException("Unknown recipe ingredient: "+key);
        return new ItemStack(item,1,damage);
    }
    private static void alias(String ore,String key,int meta) {
        ItemStack s=vanilla(key,meta);
        for(ItemStack existing:OreDictionary.getOres(ore))
            if(OreDictionary.itemMatches(existing,s,false)) return;
        OreDictionary.registerOre(ore,s);
    }
    static void register() {
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new Recipes());
        alias("gemLapis","dye",4);
        alias("gemQuartz","quartz",0);
        alias("blockQuartz","quartz_block",0);
        alias("dustRedstone","redstone",0);
        alias("nuggetGold","gold_nugget",0);
        alias("stickWood","stick",0);
        alias("blockGlass","glass",0);
        alias("slimeball","slime_ball",0);
        alias("paper","paper",0);
        alias("dirt","dirt",0);
        alias("obsidian","obsidian",0);
        alias("chestWood","chest",0);
        alias("stone","stone",0);
        shapeless(new ItemStack(ModularRouters.augment, 1, 0), new ItemStack(ModularRouters.augmentCore, 1, 0), vanilla("fishing_rod", 0));
        shapeless(new ItemStack(ModularRouters.augment, 1, 8), new ItemStack(ModularRouters.augmentCore, 1, 0), vanilla("obsidian", 0), vanilla("redstone", 0), vanilla("glowstone_dust", 0));
        shapeless(new ItemStack(ModularRouters.augment, 1, 1), new ItemStack(ModularRouters.augmentCore, 1, 0), "slimeball");
        shaped(new ItemStack(ModularRouters.augment, 1, 9), "PMP", 'M', new ItemStack(ModularRouters.augmentCore, 1, 0), 'P', vanilla("piston", 0));
        shaped(new ItemStack(ModularRouters.augment, 1, 3), " S ", "QMQ", " Q ", 'M', new ItemStack(ModularRouters.augmentCore, 1, 0), 'S', "stickWood", 'Q', "gemQuartz");
        shapeless(new ItemStack(ModularRouters.augment, 1, 3), new ItemStack(ModularRouters.augment, 1, 2));
        shaped(new ItemStack(ModularRouters.augment, 1, 2), " Q ", "QMQ", " S ", 'M', new ItemStack(ModularRouters.augmentCore, 1, 0), 'S', "stickWood", 'Q', "gemQuartz");
        shapeless(new ItemStack(ModularRouters.augment, 1, 2), new ItemStack(ModularRouters.augment, 1, 3));
        shaped(new ItemStack(ModularRouters.augment, 1, 4), " T ", "RMR", " T ", 'M', new ItemStack(ModularRouters.augmentCore, 1, 0), 'T', vanilla("redstone_torch", 0), 'R', "dustRedstone");
        shaped(new ItemStack(ModularRouters.augment, 1, 5), " Q ", "CMC", " Q ", 'M', new ItemStack(ModularRouters.augmentCore, 1, 0), 'C', vanilla("comparator", 0), 'Q', "gemQuartz");
        shapeless(new ItemStack(ModularRouters.augment, 1, 6), new ItemStack(ModularRouters.augmentCore, 1, 0), new ItemStack(ModularRouters.upgrade, 1, 0));
        shapeless(new ItemStack(ModularRouters.augment, 1, 7), new ItemStack(ModularRouters.augmentCore, 1, 0), vanilla("soul_sand", 0));
        shapeless(new ItemStack(ModularRouters.augmentCore, 4, 0), new ItemStack(ModularRouters.blankModule, 1, 0), new ItemStack(ModularRouters.blankUpgrade, 1, 0));
        shaped(new ItemStack(ModularRouters.blankModule, 6, 0), " R ", "PPP", "GGG", 'R', vanilla("redstone", 0), 'P', vanilla("paper", 0), 'G', "nuggetGold");
        shaped(new ItemStack(ModularRouters.blankUpgrade, 4, 0), "PPG", "PLG", " PG", 'P', vanilla("paper", 0), 'L', "gemLapis", 'G', "nuggetGold");
        shaped(new ItemStack(ModularRouters.filter, 1, 0), "IGI", "MDM", "IGI", 'M', new ItemStack(ModularRouters.blankModule, 1, 0), 'D', "gemDiamond", 'G', "blockGlass", 'I', "ingotIron");
        shaped(new ItemStack(ModularRouters.filter, 1, 3), "EBE", " P ", 'B', new ItemStack(ModularRouters.filter, 1, 0), 'E', vanilla("spider_eye", 0), 'P', "paper");
        shapeless(new ItemStack(ModularRouters.filter, 1, 1), new ItemStack(ModularRouters.filter, 1, 0), vanilla("repeater", 0), vanilla("redstone_torch", 0));
        shapeless(new ItemStack(ModularRouters.filter, 1, 2), new ItemStack(ModularRouters.filter, 1, 0), vanilla("comparator", 0));
        shaped(new ItemStack(ModularRouters.router, 4, 0), "IBI", "BMB", "IBI", 'I', "ingotIron", 'B', vanilla("iron_bars", 0), 'M', new ItemStack(ModularRouters.blankModule, 1, 0));
        shaped(new ItemStack(ModularRouters.module, 1, 16), "RLR", "DMD", "RQR", 'L', vanilla("lever", 0), 'R', "dustRedstone", 'D', vanilla("dispenser", 0), 'Q', "blockQuartz", 'M', new ItemStack(ModularRouters.blankModule, 1, 0));
        breaker(new ItemStack(ModularRouters.module, 1, 4), new ItemStack(ModularRouters.blankModule, 1, 0), vanilla("iron_pickaxe", 0));
        shapeless(new ItemStack(ModularRouters.module, 1, 12), new ItemStack(ModularRouters.blankModule, 1, 0), vanilla("comparator", 0));
        shaped(new ItemStack(ModularRouters.module, 1, 17), " S ", "SMS", 'S', new ItemStack(ModularRouters.module, 1, 6), 'M', new ItemStack(ModularRouters.blankModule, 1, 0));
        shapeless(new ItemStack(ModularRouters.module, 1, 0), new ItemStack(ModularRouters.blankModule, 1, 0), vanilla("dropper", 0));
        shapeless(new ItemStack(ModularRouters.module, 1, 11), new ItemStack(ModularRouters.blankModule, 1, 0), "chestWood");
        extruder(new ItemStack(ModularRouters.module, 1, 10), new ItemStack(ModularRouters.blankModule, 1, 0), new ItemStack(ModularRouters.module, 1, 3), new ItemStack(ModularRouters.module, 1, 4));
        shapeless(new ItemStack(ModularRouters.module, 1, 1), new ItemStack(ModularRouters.module, 1, 0), vanilla("gunpowder", 0));
        shaped(new ItemStack(ModularRouters.module, 1, 14), " C ", "GMG", 'M', new ItemStack(ModularRouters.blankModule, 1, 0), 'G', "blockGlass", 'C', vanilla("cauldron", 0));
        shapeless(new ItemStack(ModularRouters.module, 1, 3), new ItemStack(ModularRouters.blankModule, 1, 0), vanilla("dispenser", 0), "dirt");
        shaped(new ItemStack(ModularRouters.module, 1, 13), " H ", "SZP", " C ", 'H', vanilla("diamond_helmet", 0), 'C', vanilla("diamond_chestplate", 0), 'S', new ItemStack(ModularRouters.module, 1, 7), 'P', new ItemStack(ModularRouters.module, 1, 9), 'Z', vanilla("skull", 32767));
        shapeless(new ItemStack(ModularRouters.module, 1, 9), new ItemStack(ModularRouters.module, 1, 8), vanilla("ender_eye", 0));
        shapeless(new ItemStack(ModularRouters.module, 1, 8), new ItemStack(ModularRouters.blankModule, 1, 0), vanilla("sticky_piston", 0));
        shapeless(new ItemStack(ModularRouters.module, 1, 5), new ItemStack(ModularRouters.blankModule, 1, 0), vanilla("bow", 0), vanilla("arrow", 0));
        shapeless(new ItemStack(ModularRouters.module, 1, 6), new ItemStack(ModularRouters.module, 1, 5), vanilla("ender_eye", 0));
        shapeless(new ItemStack(ModularRouters.module, 1, 7), new ItemStack(ModularRouters.module, 1, 6), vanilla("end_stone", 0), vanilla("ender_chest", 0));
        shapeless(new ItemStack(ModularRouters.module, 1, 2), new ItemStack(ModularRouters.blankModule, 1, 0), vanilla("hopper", 0), vanilla("ender_eye", 0));
        shapeless(new ItemStack(ModularRouters.module, 1, 15), new ItemStack(ModularRouters.blankModule, 1, 0), vanilla("lava_bucket", 0));
        shaped(new ItemStack(ModularRouters.upgrade, 1, 7), "IOI", "OBO", "IOI", 'B', new ItemStack(ModularRouters.blankUpgrade, 1, 0), 'I', vanilla("iron_bars", 0), 'O', "obsidian");
        shapeless(new ItemStack(ModularRouters.upgrade, 1, 3), new ItemStack(ModularRouters.blankUpgrade, 1, 0), "dyeRed", "dyeBlue", "dyeGreen");
        shaped(new ItemStack(ModularRouters.upgrade, 3, 5), " U ", "GBG", 'B', new ItemStack(ModularRouters.blankUpgrade, 1, 0), 'U', vanilla("bucket", 0), 'G', "blockGlass");
        shaped(new ItemStack(ModularRouters.upgrade, 1, 6), " W ", "WBW", " W ", 'B', new ItemStack(ModularRouters.blankUpgrade, 1, 0), 'W', vanilla("wool", 32767));
        shaped(new ItemStack(ModularRouters.upgrade, 1, 2), " Q ", "NBN", " R ", 'B', new ItemStack(ModularRouters.blankUpgrade, 1, 0), 'Q', vanilla("quartz", 0), 'N', "nuggetGold", 'R', vanilla("redstone", 0));
        shaped(new ItemStack(ModularRouters.upgrade, 1, 1), "RNR", "NBN", "GZG", 'R', vanilla("redstone", 0), 'B', new ItemStack(ModularRouters.blankUpgrade, 1, 0), 'N', "nuggetGold", 'G', vanilla("gunpowder", 0), 'Z', vanilla("blaze_rod", 0));
        shapeless(new ItemStack(ModularRouters.upgrade, 1, 0), new ItemStack(ModularRouters.blankUpgrade, 1, 0), vanilla("stonebrick", 0), vanilla("brick_block", 0));
        shaped(new ItemStack(ModularRouters.upgrade, 16, 4), "RST", "RBR", 'B', new ItemStack(ModularRouters.blankUpgrade, 1, 0), 'R', vanilla("redstone", 0), 'S', "stone", 'T', vanilla("redstone_torch", 0));
        RecipeSorter.register("modularrouters:module_reset", ModuleReset.class,
                RecipeSorter.Category.SHAPELESS, "after:forge:shapelessore");
        GameRegistry.addRecipe(new ModuleReset());
    }

    // The result depends entirely on the input, like vanilla book cloning.
    // Only the normal manufacturing recipes have fixed outputs for recipe viewers.
    private static final class ModuleReset implements IRecipe {
        private ItemStack configuredModule(InventoryCrafting grid) {
            ItemStack module = null;
            for (int slot = 0; slot < grid.getSizeInventory(); slot++) {
                ItemStack input = grid.getStackInSlot(slot);
                if (input == null) continue;
                if (module != null || input.getItem() != ModularRouters.module
                        || input.getItemDamage() < 0 || input.getItemDamage() >= ModularRouters.module.names.length
                        || !input.hasTagCompound() || input.getTagCompound().hasNoTags()) return null;
                module = input;
            }
            return module;
        }

        @Override public boolean matches(InventoryCrafting grid, World world) {
            return configuredModule(grid) != null;
        }
        @Override public ItemStack getCraftingResult(InventoryCrafting grid) {
            ItemStack module = configuredModule(grid);
            return module == null ? null : new ItemStack(module.getItem(), 1, module.getItemDamage());
        }
        @Override public int getRecipeSize() { return 1; }
        @Override public ItemStack getRecipeOutput() { return null; }
    }

    @cpw.mods.fml.common.eventhandler.SubscribeEvent
    public void onCraft(cpw.mods.fml.common.gameevent.PlayerEvent.ItemCraftedEvent event) {
        if(event.player.worldObj.isRemote || event.crafting.getItem()!=ModularRouters.module) return;
        for(int i=0;i<event.craftMatrix.getSizeInventory();i++) {
            ItemStack input=event.craftMatrix.getStackInSlot(i);
            if(input==null || input.getItem()!=ModularRouters.module || !input.hasTagCompound()) continue;
            net.minecraft.nbt.NBTTagList augments=input.getTagCompound().getTagList("Augments",10);
            for(int j=0;j<augments.tagCount();j++) {
                ItemStack s=ItemStack.loadItemStackFromNBT(augments.getCompoundTagAt(j));
                if(s!=null && s.getItem()==ModularRouters.augment && !event.player.inventory.addItemStackToInventory(s))
                    event.player.dropPlayerItemWithRandomChoice(s,false);
            }
        }
    }
    private static void shaped(ItemStack output,Object... input) {
        GameRegistry.addRecipe(new ShapedOreRecipe(output,input));
    }
    private static void shapeless(ItemStack output,Object... input) {
        GameRegistry.addRecipe(new ShapelessOreRecipe(output,input));
    }
    private static void breaker(ItemStack output,Object... input) {
        GameRegistry.addRecipe(new ShapelessOreRecipe(output,input) {
            public boolean matches(InventoryCrafting grid,World world) {
                boolean blank=false,pick=false;
                for(int i=0;i<grid.getSizeInventory();i++) {
                    ItemStack s=grid.getStackInSlot(i);
                    if(s==null) continue;
                    if(!blank && s.getItem()==ModularRouters.blankModule) blank=true;
                    else if(!pick && s.getItem().getToolClasses(s).contains("pickaxe")) pick=true;
                    else return false;
                }
                return blank && pick;
            }
            public ItemStack getCraftingResult(InventoryCrafting grid) {
                ItemStack result=getRecipeOutput().copy();
                for(int i=0;i<grid.getSizeInventory();i++) {
                    ItemStack s=grid.getStackInSlot(i);
                    if(s!=null && s.getItem()!=ModularRouters.blankModule)
                        Settings.tag(result).setTag("Pickaxe",s.writeToNBT(new NBTTagCompound()));
                }
                return result;
            }
        });
    }
    private static void extruder(ItemStack output,Object... input) {
        GameRegistry.addRecipe(new ShapelessOreRecipe(output,input) {
            public ItemStack getCraftingResult(InventoryCrafting grid) {
                ItemStack result=getRecipeOutput().copy();
                for(int i=0;i<grid.getSizeInventory();i++) {
                    ItemStack s=grid.getStackInSlot(i);
                    if(RouterTile.isType(s,ModularRouters.module,4) && s.hasTagCompound() && s.getTagCompound().hasKey("Pickaxe"))
                        Settings.tag(result).setTag("Pickaxe",s.getTagCompound().getCompoundTag("Pickaxe").copy());
                }
                return result;
            }
        });
    }
}
