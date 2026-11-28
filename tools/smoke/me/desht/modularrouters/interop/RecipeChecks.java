package me.desht.modularrouters.interop;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayerFactory;

/** Hand-built grids from the MC1.12 upstream recipes, exercised through the 1.7.10 result slot. */
final class RecipeChecks {
    private final EntityPlayer player;
    private final ContainerWorkbench bench;
    private final Item module = GameRegistry.findItem("modularrouters", "module");
    private final Item blank = GameRegistry.findItem("modularrouters", "blank_module");
    private final Item augment = GameRegistry.findItem("modularrouters", "augment");

    private RecipeChecks(WorldServer world, int x, int y, int z) {
        player = FakePlayerFactory.getMinecraft(world);
        world.setBlock(x,y,z,Blocks.crafting_table);
        player.setPosition(x+0.5,y+1,z+0.5);
        bench = new ContainerWorkbench(player.inventory,world,x,y,z);
    }
    static void run(WorldServer world, int x, int y, int z) {
        RecipeChecks t = new RecipeChecks(world,x,y,z);
        t.craftModules();
        t.checkResets();
        t.checkVisibleOutputs();
    }
    private static void require(boolean ok,String reason) {
        if (!ok) throw new AssertionError(reason);
    }
    private ItemStack module(int type) { return new ItemStack(module,1,type); }
    private void load(ItemStack... ingredients) {
        for(int i=0;i<9;i++) bench.craftMatrix.setInventorySlotContents(i,i<ingredients.length && ingredients[i]!=null ? ingredients[i].copy() : null);
    }
    private ItemStack take(int type) {
        ItemStack preview=bench.craftResult.getStackInSlot(0);
        require(preview!=null && preview.getItem()==module && preview.getItemDamage()==type && preview.stackSize==1,
                "Workbench output for module "+type+": "+preview);
        player.inventory.setItemStack(null);
        bench.slotClick(0,0,0,player);
        ItemStack result=player.inventory.getItemStack();
        require(result!=null && result.getItem()==module && result.getItemDamage()==type && result.stackSize==1,"Taking result "+type);
        player.inventory.setItemStack(null);
        return result;
    }
    private ItemStack craft(int type,ItemStack... ingredients) {
        load(ingredients);
        return take(type);
    }
    private void craftModules() {
        ItemStack b=new ItemStack(blank);
        ItemStack eject=craft(0,b,new ItemStack(Blocks.dropper));
        craft(1,eject,new ItemStack(Items.gunpowder));
        craft(2,b,new ItemStack(Blocks.hopper),new ItemStack(Items.ender_eye));
        ItemStack placer=craft(3,b,new ItemStack(Blocks.dispenser),new ItemStack(Blocks.dirt));
        ItemStack pick=new ItemStack(Items.diamond_pickaxe);
        pick.addEnchantment(Enchantment.fortune,2);
        ItemStack breaker=craft(4,b,pick);
        require(ItemStack.areItemStacksEqual(pick,ItemStack.loadItemStackFromNBT(breaker.getTagCompound().getCompoundTag("Pickaxe"))),"Breaker keeps enchanted pickaxe");
        ItemStack mk1=craft(5,b,new ItemStack(Items.bow),new ItemStack(Items.arrow));
        ItemStack mk2=craft(6,mk1,new ItemStack(Items.ender_eye));
        ItemStack mk3=craft(7,mk2,new ItemStack(Blocks.end_stone),new ItemStack(Blocks.ender_chest));
        ItemStack pull=craft(8,b,new ItemStack(Blocks.sticky_piston));
        ItemStack pull2=craft(9,pull,new ItemStack(Items.ender_eye));
        ItemStack bridge=craft(10,b,placer,breaker);
        require(ItemStack.areItemStacksEqual(pick,ItemStack.loadItemStackFromNBT(bridge.getTagCompound().getCompoundTag("Pickaxe"))),"Bridge keeps enchanted pickaxe");
        craft(11,b,new ItemStack(Blocks.chest));
        craft(12,b,new ItemStack(Items.comparator));
        craft(13,null,new ItemStack(Items.diamond_helmet),null,mk3,new ItemStack(Items.skull,1,2),pull2,null,new ItemStack(Items.diamond_chestplate),null);
        craft(14,null,new ItemStack(Items.cauldron),null,new ItemStack(Blocks.glass),b,new ItemStack(Blocks.glass));
        craft(15,b,new ItemStack(Items.lava_bucket));
        ItemStack dust=new ItemStack(Items.redstone);
        ItemStack dispenser=new ItemStack(Blocks.dispenser);
        craft(16,dust,new ItemStack(Blocks.lever),dust,dispenser,b,dispenser,dust,new ItemStack(Blocks.quartz_block),dust);
        craft(17,null,mk2,null,mk2,b,mk2);
    }
    private void checkResets() {
        for(int type=0;type<18;type++) {
            load(module(type));
            require(bench.craftResult.getStackInSlot(0)==null,"Fresh module accepted as its own ingredient: "+type);
        }
        ItemStack configured=module(8);
        NBTTagCompound tag=new NBTTagCompound();
        tag.setInteger("Direction",5);
        NBTTagList augments=new NBTTagList();
        augments.appendTag(new ItemStack(augment,2,6).writeToNBT(new NBTTagCompound()));
        tag.setTag("Augments",augments);
        configured.setTagCompound(tag);
        load(configured,new ItemStack(Items.feather));
        require(bench.craftResult.getStackInSlot(0)==null,"Reset must reject extraneous ingredients");
        int before=countAugments();
        ItemStack result=craft(8,null,null,null,null,null,null,null,configured);
        require(!result.hasTagCompound(),"Reset should clear configuration");
        require(countAugments()==before+2,"Reset should return two installed augments exactly once");
    }
    private int countAugments() {
        int count=0;
        for(int i=0;i<player.inventory.getSizeInventory();i++) {
            ItemStack stack=player.inventory.getStackInSlot(i);
            if(stack!=null && stack.getItem()==augment && stack.getItemDamage()==6) count+=stack.stackSize;
        }
        return count;
    }
    private void checkVisibleOutputs() {
        int[] count=new int[18];
        for(Object o:CraftingManager.getInstance().getRecipeList()) {
            IRecipe recipe=(IRecipe)o;
            ItemStack out=recipe.getRecipeOutput();
            if(out!=null && out.getItem()==module) {
                require(recipe.getRecipeSize()>1,"Fixed-output module recipe has just one ingredient: "+out.getItemDamage());
                count[out.getItemDamage()]++;
            }
        }
        for(int type=0;type<18;type++) require(count[type]>=1,"Missing displayed manufacturing recipe "+type);
    }
}
