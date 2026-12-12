package com.akf.garden.registry;

import com.akf.garden.AkGarden;
import com.akf.garden.block.BreedCropBlock;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedingBedBlock;
import com.akf.garden.block.DisplayStandBlock;
import com.akf.garden.block.NoCrossTagBlock;
import com.akf.garden.block.ShowSignBlock;
import com.akf.garden.block.SeedShelfBlock;
import com.akf.garden.block.StuckFlowerBlock;
import com.akf.garden.block.TrophyBlock;
import com.akf.garden.block.FlowerbedSoilBlock;
import com.akf.garden.core.fitness.Environment;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
	/** 品種の花：チューリップ形（設計書 4.2.3）。アイテムは株・種（{@link ModItems}）。 */
	public static final BreedFlowerBlock TULIP = flower("tulip");
	/** ひなぎく形・つりがね形・バラ形（設計書 4.2.3。段階7）。 */
	public static final BreedFlowerBlock DAISY = flower("daisy");
	public static final BreedFlowerBlock BELL = flower("bell");
	public static final BreedFlowerBlock ROSE = flower("rose");
	/** トーチフラワー形・ウツボカズラ形・ヒトミソウ形・サボテンの花形（設計書 4.2.3。すべてのバニラの花を株にするために足した）。 */
	public static final BreedFlowerBlock TORCHFLOWER = flower("torchflower");
	public static final BreedFlowerBlock PITCHER = flower("pitcher");
	public static final BreedFlowerBlock EYEBLOSSOM = flower("eyeblossom");
	public static final BreedFlowerBlock CACTUS = flower("cactus");

	/** 品種の作物（設計書 5.8）：取れる作物と、収量 少・中・多 の時の数。アイテムは種だけ（{@link ModItems}）。 */
	public static final BreedCropBlock WHEAT = crop("wheat", Items.WHEAT, 1, 2, 3);
	public static final BreedCropBlock CARROT = crop("carrot", Items.CARROT, 2, 3, 5);
	public static final BreedCropBlock POTATO = crop("potato", Items.POTATO, 2, 3, 5);
	public static final BreedCropBlock BEETROOT = crop("beetroot", Items.BEETROOT, 1, 2, 3);
	public static final BreedCropBlock PUMPKIN = crop("pumpkin", Items.PUMPKIN, 1, 1, 2);
	public static final BreedCropBlock MELON = crop("melon", Items.MELON_SLICE, 3, 5, 7);

	/** 花壇の土（設計書 5.1）。 */
	public static final FlowerbedSoilBlock FLOWERBED_SOIL = soil("flowerbed_soil", Environment.Soil.NORMAL, MapColor.DIRT);
	/** 湿った土：湿りの環境の値が上がる（設計書 4.5.1）。 */
	public static final FlowerbedSoilBlock MOIST_FLOWERBED_SOIL = soil("moist_flowerbed_soil", Environment.Soil.MOIST, MapColor.TERRACOTTA_BROWN);
	/** 砂の混じった土：乾きの環境の値が上がる（設計書 4.5.1）。 */
	public static final FlowerbedSoilBlock SANDY_FLOWERBED_SOIL = soil("sandy_flowerbed_soil", Environment.Soil.SANDY, MapColor.SAND);

	/** 育種の苗床（設計書 5.1.3）。 */
	public static final BreedingBedBlock BREEDING_BED = register("breeding_bed", new BreedingBedBlock(woodProperties("breeding_bed", MapColor.DIRT)));
	/** 種の棚（設計書 5.1.4）。 */
	public static final SeedShelfBlock SEED_SHELF = register("seed_shelf", new SeedShelfBlock(woodProperties("seed_shelf", MapColor.WOOD)));

	/** 鉢植え台（設計書 7.5）。 */
	public static final DisplayStandBlock DISPLAY_STAND = register("display_stand", new DisplayStandBlock(woodProperties("display_stand", MapColor.WOOD)
			.noOcclusion().lightLevel(DisplayStandBlock::lightOf)));
	/** 品評会の看板（設計書 7.5）。 */
	public static final ShowSignBlock SHOW_SIGN = register("show_sign", new ShowSignBlock(woodProperties("show_sign", MapColor.WOOD).noOcclusion()));
	/** 花瓶（設計書 5.10）。 */
	public static final com.akf.garden.block.FlowerVaseBlock FLOWER_VASE = register("flower_vase", new com.akf.garden.block.FlowerVaseBlock(BlockBehaviour.Properties.of()
			.setId(blockKey("flower_vase"))
			.mapColor(MapColor.TERRACOTTA_ORANGE)
			.strength(1.0f)
			.sound(BlockSoundSets.DECORATED_POT)
			.noOcclusion()));
	/** 掛け合わせない札（設計書 5.6）。 */
	public static final NoCrossTagBlock NO_CROSS_TAG = register("no_cross_tag", new NoCrossTagBlock(BlockBehaviour.Properties.of()
			.setId(blockKey("no_cross_tag"))
			.mapColor(MapColor.WOOD)
			.noCollision()
			.instabreak()
			.sound(BlockSoundSets.WOOD)
			.pushReaction(PushReaction.POPPED)
			.noOcclusion()));

	/** 挿した切り花（設計書 5.1.5、系統ごとに1つ）。アイテムは無い（切り花を挿して置く）。 */
	public static final StuckFlowerBlock STUCK_TULIP = stuck("tulip");
	public static final StuckFlowerBlock STUCK_DAISY = stuck("daisy");
	public static final StuckFlowerBlock STUCK_BELL = stuck("bell");
	public static final StuckFlowerBlock STUCK_ROSE = stuck("rose");
	public static final StuckFlowerBlock STUCK_TORCHFLOWER = stuck("torchflower");
	public static final StuckFlowerBlock STUCK_PITCHER = stuck("pitcher");
	public static final StuckFlowerBlock STUCK_EYEBLOSSOM = stuck("eyeblossom");
	public static final StuckFlowerBlock STUCK_CACTUS = stuck("cactus");

	/** 品評会のトロフィー（設計書 7.5、部門ごとに1つ）。 */
	public static final TrophyBlock SINGLE_TROPHY = trophy("single");
	public static final TrophyBlock GARDEN_TROPHY = trophy("garden");
	public static final TrophyBlock THEME_TROPHY = trophy("theme");
	public static final TrophyBlock BOUQUET_TROPHY = trophy("bouquet");

	private ModBlocks() {
	}

	private static FlowerbedSoilBlock soil(String name, Environment.Soil soil, MapColor color) {
		return register(name, new FlowerbedSoilBlock(soil, BlockBehaviour.Properties.of()
				.setId(blockKey(name))
				.mapColor(color)
				.strength(0.5f)
				.sound(BlockSoundSets.ROOTED_DIRT)));
	}

	private static BlockBehaviour.Properties woodProperties(String name, MapColor color) {
		return BlockBehaviour.Properties.of()
				.setId(blockKey(name))
				.mapColor(color)
				.strength(2.5f)
				.sound(BlockSoundSets.WOOD)
				.ignitedByLava();
	}

	/** その系統の挿した切り花のブロック（無い系統なら {@code null}）。 */
	public static StuckFlowerBlock stuckFor(String strain) {
		return switch (strain) {
			case "tulip" -> STUCK_TULIP;
			case "daisy" -> STUCK_DAISY;
			case "bell" -> STUCK_BELL;
			case "rose" -> STUCK_ROSE;
			case "torchflower" -> STUCK_TORCHFLOWER;
			case "pitcher" -> STUCK_PITCHER;
			case "eyeblossom" -> STUCK_EYEBLOSSOM;
			case "cactus" -> STUCK_CACTUS;
			default -> null;
		};
	}

	/** その部門のトロフィー（無い部門なら {@code null}）。 */
	public static TrophyBlock trophyFor(String division) {
		return switch (division) {
			case "single" -> SINGLE_TROPHY;
			case "garden" -> GARDEN_TROPHY;
			case "theme" -> THEME_TROPHY;
			case "bouquet" -> BOUQUET_TROPHY;
			default -> null;
		};
	}

	private static StuckFlowerBlock stuck(String strain) {
		String name = "stuck_" + strain;
		return registerBlock(name, new StuckFlowerBlock(strain, flowerProperties(name).lightLevel(StuckFlowerBlock::lightOf)));
	}

	private static TrophyBlock trophy(String division) {
		String name = division + "_trophy";
		return register(name, new TrophyBlock(division, BlockBehaviour.Properties.of()
				.setId(blockKey(name))
				.mapColor(MapColor.GOLD)
				.strength(1.5f)
				.sound(BlockSoundSets.METAL)
				.noOcclusion()));
	}

	private static BreedFlowerBlock flower(String strain) {
		return registerBlock(strain, new BreedFlowerBlock(strain, flowerProperties(strain)));
	}

	private static BreedCropBlock crop(String strain, Item produce, int small, int medium, int large) {
		return registerBlock(strain, new BreedCropBlock(strain, produce, new int[] {small, medium, large},
				flowerProperties(strain).sound(BlockSoundSets.CROP)));
	}

	/** 光る花びら（Lu）の花は、咲いている間だけ光る（設計書 5.4）。 */
	private static BlockBehaviour.Properties flowerProperties(String name) {
		return BlockBehaviour.Properties.of()
				.setId(blockKey(name))
				.mapColor(MapColor.PLANT)
				.noCollision()
				.instabreak()
				.sound(BlockSoundSets.GRASS)
				.pushReaction(PushReaction.POPPED)
				.lightLevel(BreedFlowerBlock::lightOf)
				.noLootTable();
	}

	private static <T extends Block> T registerBlock(String name, T block) {
		return Registry.register(BuiltInRegistries.BLOCK, blockKey(name), block);
	}

	private static ResourceKey<Block> blockKey(String name) {
		return ResourceKey.create(Registries.BLOCK, AkGarden.id(name));
	}

	private static <T extends Block> T register(String name, T block) {
		Registry.register(BuiltInRegistries.BLOCK, blockKey(name), block);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, AkGarden.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		return block;
	}

	public static void init() {
	}
}
