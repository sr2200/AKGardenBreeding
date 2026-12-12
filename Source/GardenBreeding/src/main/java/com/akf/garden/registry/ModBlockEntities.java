package com.akf.garden.registry;

import com.akf.garden.AkGarden;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.BreedingBedBlockEntity;
import com.akf.garden.block.DisplayStandBlockEntity;
import com.akf.garden.block.ShowSignBlockEntity;
import com.akf.garden.block.SeedShelfBlockEntity;
import com.akf.garden.block.StuckFlowerBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
	/** 品種の花（全部の系統で1つの種類）。系統を足したら、ここにブロックを足す。 */
	public static final BlockEntityType<BreedFlowerBlockEntity> BREED_FLOWER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, AkGarden.id("breed_flower"),
			FabricBlockEntityTypeBuilder.create(BreedFlowerBlockEntity::new, ModBlocks.TULIP, ModBlocks.DAISY, ModBlocks.BELL, ModBlocks.ROSE,
					ModBlocks.TORCHFLOWER, ModBlocks.PITCHER, ModBlocks.EYEBLOSSOM, ModBlocks.CACTUS,
					ModBlocks.WHEAT, ModBlocks.CARROT, ModBlocks.POTATO, ModBlocks.BEETROOT, ModBlocks.PUMPKIN, ModBlocks.MELON).build());

	public static final BlockEntityType<BreedingBedBlockEntity> BREEDING_BED = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, AkGarden.id("breeding_bed"),
			FabricBlockEntityTypeBuilder.create(BreedingBedBlockEntity::new, ModBlocks.BREEDING_BED).build());

	public static final BlockEntityType<SeedShelfBlockEntity> SEED_SHELF = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, AkGarden.id("seed_shelf"),
			FabricBlockEntityTypeBuilder.create(SeedShelfBlockEntity::new, ModBlocks.SEED_SHELF).build());

	public static final BlockEntityType<DisplayStandBlockEntity> DISPLAY_STAND = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, AkGarden.id("display_stand"),
			FabricBlockEntityTypeBuilder.create(DisplayStandBlockEntity::new, ModBlocks.DISPLAY_STAND).build());

	public static final BlockEntityType<ShowSignBlockEntity> SHOW_SIGN = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, AkGarden.id("show_sign"),
			FabricBlockEntityTypeBuilder.create(ShowSignBlockEntity::new, ModBlocks.SHOW_SIGN).build());

	/** 挿した切り花（全部の系統で1つの種類）。 */
	public static final BlockEntityType<StuckFlowerBlockEntity> STUCK_FLOWER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, AkGarden.id("stuck_flower"),
			FabricBlockEntityTypeBuilder.create(StuckFlowerBlockEntity::new, ModBlocks.STUCK_TULIP, ModBlocks.STUCK_DAISY, ModBlocks.STUCK_BELL,
					ModBlocks.STUCK_ROSE, ModBlocks.STUCK_TORCHFLOWER, ModBlocks.STUCK_PITCHER, ModBlocks.STUCK_EYEBLOSSOM, ModBlocks.STUCK_CACTUS).build());

	/** 花瓶（設計書 5.10）。 */
	public static final BlockEntityType<com.akf.garden.block.FlowerVaseBlockEntity> FLOWER_VASE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, AkGarden.id("flower_vase"),
			FabricBlockEntityTypeBuilder.create(com.akf.garden.block.FlowerVaseBlockEntity::new, ModBlocks.FLOWER_VASE).build());

	private ModBlockEntities() {
	}

	public static void init() {
	}
}
