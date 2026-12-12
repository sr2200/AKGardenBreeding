package com.akf.garden.registry;

import com.akf.garden.AkGarden;
import com.akf.garden.item.AlmanacItem;
import com.akf.garden.item.CutFlowerItem;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.item.GraftShearsItem;
import com.akf.garden.item.MagnifierItem;
import com.akf.garden.item.PollinatorBrushItem;
import com.akf.garden.item.RibbonItem;
import com.akf.garden.item.SeedPouchItem;
import com.akf.garden.item.TrowelItem;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.function.Function;

public final class ModItems {
	/** チューリップ形の株と種（設計書 5.2）。 */
	public static final GenomeItem TULIP_PLANT = register("tulip_plant", p -> new GenomeItem(ModBlocks.TULIP, false, p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM)), 64);
	public static final GenomeItem TULIP_SEEDS = register("tulip_seeds", p -> new GenomeItem(ModBlocks.TULIP, true, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)), 64);
	public static final GenomeItem DAISY_PLANT = register("daisy_plant", p -> new GenomeItem(ModBlocks.DAISY, false, p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM)), 64);
	public static final GenomeItem DAISY_SEEDS = register("daisy_seeds", p -> new GenomeItem(ModBlocks.DAISY, true, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)), 64);
	public static final GenomeItem BELL_PLANT = register("bell_plant", p -> new GenomeItem(ModBlocks.BELL, false, p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM)), 64);
	public static final GenomeItem BELL_SEEDS = register("bell_seeds", p -> new GenomeItem(ModBlocks.BELL, true, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)), 64);
	public static final GenomeItem ROSE_PLANT = register("rose_plant", p -> new GenomeItem(ModBlocks.ROSE, false, p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM)), 64);
	public static final GenomeItem ROSE_SEEDS = register("rose_seeds", p -> new GenomeItem(ModBlocks.ROSE, true, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)), 64);
	public static final GenomeItem TORCHFLOWER_PLANT = register("torchflower_plant", p -> new GenomeItem(ModBlocks.TORCHFLOWER, false, p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM)), 64);
	public static final GenomeItem TORCHFLOWER_SEEDS = register("torchflower_seeds", p -> new GenomeItem(ModBlocks.TORCHFLOWER, true, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)), 64);
	public static final GenomeItem PITCHER_PLANT = register("pitcher_plant", p -> new GenomeItem(ModBlocks.PITCHER, false, p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM)), 64);
	public static final GenomeItem PITCHER_SEEDS = register("pitcher_seeds", p -> new GenomeItem(ModBlocks.PITCHER, true, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)), 64);
	public static final GenomeItem EYEBLOSSOM_PLANT = register("eyeblossom_plant", p -> new GenomeItem(ModBlocks.EYEBLOSSOM, false, p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM)), 64);
	public static final GenomeItem EYEBLOSSOM_SEEDS = register("eyeblossom_seeds", p -> new GenomeItem(ModBlocks.EYEBLOSSOM, true, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)), 64);
	public static final GenomeItem CACTUS_PLANT = register("cactus_plant", p -> new GenomeItem(ModBlocks.CACTUS, false, p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM)), 64);
	public static final GenomeItem CACTUS_SEEDS = register("cactus_seeds", p -> new GenomeItem(ModBlocks.CACTUS, true, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)), 64);
	/** 品種の作物の種（設計書 5.8）。作物には株が無く、種が株の代わり。 */
	public static final GenomeItem WHEAT_SEEDS = cropSeeds("wheat_seeds", ModBlocks.WHEAT);
	public static final GenomeItem CARROT_SEEDS = cropSeeds("carrot_seeds", ModBlocks.CARROT);
	public static final GenomeItem POTATO_SEEDS = cropSeeds("potato_seeds", ModBlocks.POTATO);
	public static final GenomeItem BEETROOT_SEEDS = cropSeeds("beetroot_seeds", ModBlocks.BEETROOT);
	public static final GenomeItem PUMPKIN_SEEDS = cropSeeds("pumpkin_seeds", ModBlocks.PUMPKIN);
	public static final GenomeItem MELON_SEEDS = cropSeeds("melon_seeds", ModBlocks.MELON);

	public static final TrowelItem TROWEL = register("trowel", TrowelItem::new, 1);
	/** 受粉の筆（設計書 5.5）。受粉させるたびに耐久が減る。 */
	public static final PollinatorBrushItem POLLINATOR_BRUSH = register("pollinator_brush", p -> new PollinatorBrushItem(p.durability(64)), 1);
	/** 接ぎ木ばさみ（設計書 5.1.1）。 */
	public static final GraftShearsItem GRAFT_SHEARS = register("graft_shears", p -> new GraftShearsItem(p.durability(128)), 1);
	public static final SeedPouchItem SEED_POUCH = register("seed_pouch",
			p -> new SeedPouchItem(p.component(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY)), 1);
	public static final CutFlowerItem CUT_FLOWER = register("cut_flower", p -> new CutFlowerItem(p.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM)), 64);
	/** 腐葉土（設計書 5.2）。花壇の土の材料・まく・苗床に入れる。 */
	/** 花束・花冠（設計書 5.10）。 */
	public static final com.akf.garden.item.BouquetItem BOUQUET = register("bouquet", com.akf.garden.item.BouquetItem::new, 1);
	public static final com.akf.garden.item.FlowerCrownItem FLOWER_CROWN = register("flower_crown",
			p -> new com.akf.garden.item.FlowerCrownItem(p.equippable(net.minecraft.world.entity.EquipmentSlot.HEAD)), 1);

	public static final Item MULCH = register("mulch", Item::new, 64);

	/** 変わり咲きの肥料（設計書 4.4.2）。 */
	public static final Item SPORT_FERTILIZER = register("sport_fertilizer", Item::new, 64);

	/** 目標の札（設計書 4.9）。 */
	public static final GoalTagItem GOAL_TAG = register("goal_tag", GoalTagItem::new, 16);

	/** 品種の図鑑（設計書 6.4）。 */
	public static final AlmanacItem ALMANAC = register("almanac", AlmanacItem::new, 1);
	/** 虫めがね（設計書 6.3）。 */
	public static final MagnifierItem MAGNIFIER = register("magnifier", MagnifierItem::new, 1);

	/** 品評会のリボン（設計書 7.5）。 */
	public static final RibbonItem GOLD_RIBBON = register("gold_ribbon", RibbonItem::new, 16);
	public static final RibbonItem SILVER_RIBBON = register("silver_ribbon", RibbonItem::new, 16);
	public static final RibbonItem BRONZE_RIBBON = register("bronze_ribbon", RibbonItem::new, 16);
	public static final RibbonItem EFFORT_RIBBON = register("effort_ribbon", RibbonItem::new, 16);

	private ModItems() {
	}

	private static GenomeItem cropSeeds(String name, com.akf.garden.block.BreedCropBlock block) {
		return register(name, p -> new GenomeItem(block, true, p.compostable(ContextIntProviders.COMPOSTABLE_LOW)), 64);
	}

	private static <T extends Item> T register(String name, Function<Item.Properties, T> factory, int maxStack) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, AkGarden.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key).stacksTo(maxStack)));
	}

	public static void init() {
	}
}
