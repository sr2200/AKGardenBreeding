package com.akf.garden.registry;

import com.akf.garden.AkGarden;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.FlowerbedSoilBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
	/** 品種の花：チューリップ形（設計書 4.2.3）。アイテムは株・種（{@link ModItems}）。 */
	public static final BreedFlowerBlock TULIP = registerBlock("tulip", new BreedFlowerBlock("tulip", flowerProperties("tulip")));

	/** 花壇の土（設計書 5.1）。 */
	public static final FlowerbedSoilBlock FLOWERBED_SOIL = register("flowerbed_soil",
			new FlowerbedSoilBlock(BlockBehaviour.Properties.of()
					.setId(blockKey("flowerbed_soil"))
					.mapColor(MapColor.DIRT)
					.strength(0.5f)
					.sound(SoundType.ROOTED_DIRT)));

	private ModBlocks() {
	}

	private static BlockBehaviour.Properties flowerProperties(String name) {
		return BlockBehaviour.Properties.of()
				.setId(blockKey(name))
				.mapColor(MapColor.PLANT)
				.noCollision()
				.instabreak()
				.sound(SoundType.GRASS)
				.pushReaction(PushReaction.POPPED)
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
