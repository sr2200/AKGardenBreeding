package com.akf.garden.registry;

import com.akf.garden.AkGarden;
import com.akf.garden.item.AlmanacItem;
import com.akf.garden.item.CutFlowerItem;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.item.GraftShearsItem;
import com.akf.garden.item.MagnifierItem;
import com.akf.garden.item.PollinatorBrushItem;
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
	/** 受粉の筆（設計書 5.5）。受粉させるたびに耐久が減る。 */
	public static final PollinatorBrushItem POLLINATOR_BRUSH = register("pollinator_brush", p -> new PollinatorBrushItem(p.durability(64)), 1);
	/** 接ぎ木ばさみ（設計書 5.1.1）。 */
	public static final GraftShearsItem GRAFT_SHEARS = register("graft_shears", p -> new GraftShearsItem(p.durability(128)), 1);
	public static final SeedPouchItem SEED_POUCH = register("seed_pouch",
			p -> new SeedPouchItem(p.component(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY)), 1);
	public static final CutFlowerItem CUT_FLOWER = register("cut_flower", CutFlowerItem::new, 64);
	/** 腐葉土（設計書 5.2）。花壇の土の材料・まく・苗床に入れる。 */
	public static final Item MULCH = register("mulch", Item::new, 64);

	/** 目標の札（設計書 4.9）。 */
	public static final GoalTagItem GOAL_TAG = register("goal_tag", GoalTagItem::new, 16);

	/** 品種の図鑑（設計書 6.4）。 */
	public static final AlmanacItem ALMANAC = register("almanac", AlmanacItem::new, 1);
	/** 虫めがね（設計書 6.3）。 */
	public static final MagnifierItem MAGNIFIER = register("magnifier", MagnifierItem::new, 1);

	private ModItems() {
	}

	private static <T extends Item> T register(String name, Function<Item.Properties, T> factory, int maxStack) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, AkGarden.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key).stacksTo(maxStack)));
	}

	public static void init() {
	}
}
