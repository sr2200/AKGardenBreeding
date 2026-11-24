package com.akf.garden.registry;

import com.akf.garden.AkGarden;
import com.akf.garden.item.CutFlowerItem;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.item.SeedPouchItem;
import com.akf.garden.item.TrowelItem;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.BundleContents;

import java.util.function.Function;

public final class ModItems {
	/** チューリップ形の株と種（設計書 5.2）。 */
	public static final GenomeItem TULIP_PLANT = register("tulip_plant", p -> new GenomeItem(ModBlocks.TULIP, false, p), 64);
	public static final GenomeItem TULIP_SEEDS = register("tulip_seeds", p -> new GenomeItem(ModBlocks.TULIP, true, p), 64);

	public static final TrowelItem TROWEL = register("trowel", TrowelItem::new, 1);
	public static final SeedPouchItem SEED_POUCH = register("seed_pouch",
			p -> new SeedPouchItem(p.component(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY)), 1);
	public static final CutFlowerItem CUT_FLOWER = register("cut_flower", CutFlowerItem::new, 64);
	/** 腐葉土（設計書 5.2）。段階2では花壇の土の材料。まく・苗床に入れるのは段階4・5。 */
	public static final Item MULCH = register("mulch", Item::new, 64);

	private ModItems() {
	}

	private static <T extends Item> T register(String name, Function<Item.Properties, T> factory, int maxStack) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, AkGarden.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key).stacksTo(maxStack)));
	}

	public static void init() {
	}
}
