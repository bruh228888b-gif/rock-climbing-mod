package com.climbinggloves;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

@Mod(ClimbingGloves.ID)
public class ClimbingGloves {
    public static final String ID = "climbinggloves";
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final List<RegistryObject<Item>> GLOVES = new ArrayList<>();
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final RegistryObject<Block> PITON = BLOCKS.register("piton", PitonBlock::new);
    public static final RegistryObject<Item> PITON_ITEM = ITEMS.register("piton", () -> new BlockItem(PITON.get(), new Item.Properties()));
    public static final RegistryObject<Item> GRAPPLE = ITEMS.register("grapple", () -> new GearItem(GearItem.Kind.GRAPPLE, new Item.Properties().durability(64)));
    public static final RegistryObject<Item> ROPE = ITEMS.register("rope", () -> new GearItem(GearItem.Kind.ROPE, new Item.Properties().durability(32)));
    public static final RegistryObject<Item> CHALK = ITEMS.register("chalk", () -> new GearItem(GearItem.Kind.CHALK, new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> HARNESS = ITEMS.register("harness", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> SHOES = ITEMS.register("climbing_shoes",
            () -> new ArmorItem(ArmorMaterials.LEATHER, ArmorItem.Type.BOOTS, new Item.Properties()));

    static {
        for (GloveType type : GloveType.values()) {
            GLOVES.add(ITEMS.register(type.id, () -> new GloveItem(type)));
        }
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.climbinggloves"))
                .icon(() -> new ItemStack(GLOVES.get(0).get()))
                .displayItems((params, out) -> {
                    GLOVES.forEach(g -> out.accept(g.get()));
                    for (var i : List.of(SHOES, HARNESS, ROPE, PITON_ITEM, GRAPPLE, CHALK)) out.accept(i.get());
                })
                .build());
    }

    public ClimbingGloves() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        Network.register();
    }
}
