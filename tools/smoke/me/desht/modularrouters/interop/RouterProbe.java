package me.desht.modularrouters.interop;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

@Mod(modid = "routerintegrationprobe", version = "1", dependencies = "required-after:modularrouters;after:manametalmod")
public class RouterProbe {
    private MinecraftServer server;
    private WorldServer world;
    private ActionsChecks actions;
    private int ticks, x, z;
    private final int y = 80;
    private IInventory source, furnace, destination;
    private TileEntity inputRouter;
    private ItemStack ore, result;

    @Mod.EventHandler
    public void onStarted(FMLServerStartedEvent event) {
        server = FMLCommonHandler.instance().getMinecraftServerInstance();
        world = server.worldServerForDimension(0);
        x = world.getSpawnPoint().posX;
        z = world.getSpawnPoint().posZ;
        FMLCommonHandler.instance().bus().register(this);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private void checkCrafting(Block router) {
        InventoryCrafting table = new InventoryCrafting(new Container() {
            public boolean canInteractWith(EntityPlayer player) { return true; }
        }, 3, 3);
        for (int slot = 0; slot < 9; slot++) {
            if (slot == 4) {
                table.setInventorySlotContents(slot, new ItemStack(GameRegistry.findItem("modularrouters", "blank_module")));
            } else {
                table.setInventorySlotContents(slot, slot % 2 == 0 ? new ItemStack(Items.iron_ingot) : new ItemStack(Blocks.iron_bars));
            }
        }
        ItemStack output = CraftingManager.getInstance().findMatchingRecipe(table, world);
        require(output != null && output.getItem() == Item.getItemFromBlock(router) && output.stackSize == 4, "Router 3x3 crafting result");
    }

    private TileEntity place(int delta, Block block) {
        require(block != null && block != Blocks.air, "Missing registered block at offset " + delta);
        require(world.setBlock(x + delta, y, z, block), "Cannot place block at offset " + delta);
        TileEntity tile = world.getTileEntity(x + delta, y, z);
        require(tile instanceof IInventory, "Block inventory at offset " + delta);
        return tile;
    }

    private ItemStack targetModule(int meta, int delta, int side) {
        ItemStack module = new ItemStack(GameRegistry.findItem("modularrouters", "module"), 1, meta);
        NBTTagCompound target = new NBTTagCompound();
        target.setInteger("X", x + delta);
        target.setInteger("Y", y);
        target.setInteger("Z", z);
        target.setInteger("Dim", 0);
        target.setInteger("Side", side);
        NBTTagList targets = new NBTTagList();
        targets.appendTag(target);
        module.setTagCompound(new NBTTagCompound());
        module.getTagCompound().setTag("Targets", targets);
        return module;
    }

    private void configure(TileEntity router, int pullOffset, int pullSide, int sendOffset, int sendSide) {
        NBTTagCompound tile = new NBTTagCompound();
        router.writeToNBT(tile);
        NBTTagList previous = tile.getTagList("Items", 10);
        NBTTagList inventory = new NBTTagList();
        for (int i = 0; i < previous.tagCount(); ++i) {
            NBTTagCompound entry = previous.getCompoundTagAt(i);
            if (entry.getByte("Slot") == 0) inventory.appendTag(entry);
        }
        ItemStack[] modules = {targetModule(9, pullOffset, pullSide), targetModule(6, sendOffset, sendSide)};
        for (int i = 0; i < modules.length; ++i) {
            NBTTagCompound entry = new NBTTagCompound();
            modules[i].writeToNBT(entry);
            entry.setByte("Slot", (byte) (i + 1));
            inventory.appendTag(entry);
        }
        tile.setTag("Items", inventory);
        router.readFromNBT(tile);
        router.markDirty();
    }

    private void start() throws ReflectiveOperationException {
        InventoryChecks.run();
        Block router = GameRegistry.findBlock("modularrouters", "item_router");
        checkCrafting(router);
        source = (IInventory) place(0, Blocks.chest);
        inputRouter = place(2, router);
        furnace = (IInventory) place(4, GameRegistry.findBlock("manametalmod", "MetalFurnace1"));
        require(furnace.getClass().getName().contains("TileEntityFurnaceMetal"), "Actual ManaMetal copper furnace");
        TileEntity outputRouter = place(6, router);
        destination = (IInventory) place(8, Blocks.chest);
        ore = new ItemStack(Blocks.iron_ore, 3);
        ore.setStackDisplayName("preserve-input-tag");
        result = new ItemStack(Items.iron_ingot, 3);
        result.setStackDisplayName("preserve-output-tag");
        source.setInventorySlotContents(0, ore.copy());
        furnace.setInventorySlotContents(2, result.copy());
        configure(inputRouter, 0, 1, 4, 0);
        configure(outputRouter, 4, 0, 8, 1);
    }

    private static boolean matches(ItemStack stack, ItemStack expected) {
        return stack != null && stack.stackSize == expected.stackSize && stack.isItemEqual(expected)
                && ItemStack.areItemStackTagsEqual(stack, expected);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (server == null || event.phase != TickEvent.Phase.END) return;
        try {
            ++ticks;
            if ("parity-actions".equals(System.getProperty("router.smoke.mode"))) {
                if(ticks==1) { actions=new ActionsChecks(); actions.first(world,x,y,z); }
                else {
                    actions.second(world);
                    finish("PASS dropper, flinger, item and XP vacuum, line sender, cross-dimension sender, distributor, both extruders, mimic, activator, bound player, regulated void.");
                }
                return;
            }
            if ("parity-engine-remainder".equals(System.getProperty("router.smoke.mode"))) {
                EngineChecks.remainder(world,x+96,y,z);
                finish("PASS shared fluid budget, special placement, protection rollback and security upgrade owner/card.");
                return;
            }
            if ("parity-aux-final".equals(System.getProperty("router.smoke.mode"))) {
                me.desht.modularrouters.legacy.AuxiliaryFinalChecks.run(world,x,y,z);
                finish("PASS stand-alone Forge, sorted bulk sampling and sync close/save.");
                return;
            }
            if ("parity-blocks".equals(System.getProperty("router.smoke.mode"))) {
                me.desht.modularrouters.legacy.BlockChecks.run(world,x,y,z);
                finish("PASS configured router harvest and placement, independent buffer drop, blast protection and sampled metadata.");
                return;
            }
            if ("parity-engine".equals(System.getProperty("router.smoke.mode"))) {
                EngineChecks.run(world,x,y,z);
                finish("PASS regulated batch, sided ports, ordered detectors, pulse, opaque obstruction, fluid budget, special placement, protection rollback.");
                return;
            }
            if ("module-recipes".equals(System.getProperty("router.smoke.mode"))) {
                RecipeChecks.run(world,x,y,z);
                finish("PASS 18 workbench recipes and their exact metadata; dynamic reset, augment return, enchanted pick transfer");
                return;
            }
            if ("operations".equals(System.getProperty("router.smoke.mode"))) {
                String steps = System.getProperty("router.smoke.steps", "container,world,drawers");
                for (String step : steps.split(",")) {
                    if ("container".equals(step)) ContainerChecks.run(world, x + 12, y, z);
                    else if ("world".equals(step)) WorldChecks.run(world, x + 24, y, z);
                    else if ("drawers".equals(step)) DrawersChecks.run(world, x + 36, y, z);
                    else throw new AssertionError("Unknown operations probe " + step);
                    System.out.println("[RouterProbe] PASS " + step);
                }
                finish("PASS Operations " + steps);
                return;
            }
            if (ticks == 1) {
                start();
                if ("parity-logistics".equals(System.getProperty("router.smoke.mode"))) {
                    RecipeChecks.run(world,x+12,y,z);
                    WorldChecks.run(world,x+24,y,z);
                    DrawersChecks.run(world,x+36,y,z);
                    System.out.println("[RouterProbe] PASS 18 workbench recipes, Forge fluid containers, placement and Storage Drawers");
                }
            }
            if (ticks == 160) {
                require(furnace.getStackInSlot(0) == null && matches(((IInventory) inputRouter).getStackInSlot(0), ore), "Bottom face rejects copper furnace input; buffer retains tagged ore");
                require(source.getStackInSlot(0) == null, "Source extraction quantity");
                require(matches(destination.getStackInSlot(0), result) && furnace.getStackInSlot(2) == null, "Extract tagged furnace output through bottom face");
                configure(inputRouter, 0, 1, 4, 1);
            }
            if (ticks == 320) {
                require(matches(furnace.getStackInSlot(0), ore), "Insert all tagged ore through furnace top face");
                require(((IInventory) inputRouter).getStackInSlot(0) == null, "Router buffer after successful insertion");
                finish("PASS Router recipe x4; two real routers transferred marked stacks to and from ManaMetal's copper furnace; bottom insertion rejected, top insertion accepted. ManaMetal chest stocking, reserved quantity, NBT isolation and protected endpoint checks passed.");
            }
        } catch (Throwable failure) {
            StringWriter detail = new StringWriter();
            failure.printStackTrace(new PrintWriter(detail));
            finish("FAIL " + detail);
        }
    }

    private void finish(String text) {
        try {
            Files.write(Paths.get(System.getProperty("router.smoke.result")), text.getBytes(StandardCharsets.UTF_8));
            System.out.println("[RouterProbe] " + text);
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot record smoke result", failure);
        } finally {
            MinecraftServer active = server;
            server = null;
            active.initiateShutdown();
        }
    }
}
