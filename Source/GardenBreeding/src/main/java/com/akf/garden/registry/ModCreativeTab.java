package com.akf.garden.registry;

import com.akf.garden.AkGarden;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.strain.Strain;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;


public final class ModCreativeTab {
	public static final ResourceKey<CreativeModeTab> KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, AkGarden.id("main"));

	private ModCreativeTab() {
	}

	public static void init() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, KEY, FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.ak_garden"))
				.icon(() -> new ItemStack(ModItems.TROWEL))
				.displayItems((parameters, output) -> {
					output.accept(ModItems.ALMANAC);
					output.accept(ModItems.MAGNIFIER);
					output.accept(ModItems.TROWEL);
					output.accept(ModItems.POLLINATOR_BRUSH);
					output.accept(ModItems.GRAFT_SHEARS);
					output.accept(ModItems.SEED_POUCH);
					output.accept(ModBlocks.FLOWERBED_SOIL);
					output.accept(ModBlocks.MOIST_FLOWERBED_SOIL);
					output.accept(ModBlocks.SANDY_FLOWERBED_SOIL);
					output.accept(ModItems.MULCH);
					output.accept(ModItems.SPORT_FERTILIZER);
					output.accept(ModItems.GOAL_TAG);
					output.accept(ModBlocks.BREEDING_BED);
					output.accept(ModBlocks.SEED_SHELF);
					output.accept(ModBlocks.DISPLAY_STAND);
					output.accept(ModBlocks.SHOW_SIGN);
					output.accept(ModBlocks.NO_CROSS_TAG);
					output.accept(ModBlocks.FLOWER_VASE);
					output.accept(ModBlocks.SINGLE_TROPHY);
					output.accept(ModBlocks.GARDEN_TROPHY);
					output.accept(ModBlocks.THEME_TROPHY);
					output.accept(ModBlocks.BOUQUET_TROPHY);
					for (Strain strain : ModStrains.all()) {
						for (String sample : strain.samples()) {
							GenomeData genome = GenomeData.of(GenomeNotation.parseGenome(sample));
							if (strain.isCrop()) {
								// 品種の作物は種だけ（設計書 5.8）
								ItemStack seeds = new ItemStack(strain.seeds());
								seeds.set(ModDataComponents.GENOME, genome);
								output.accept(seeds);
								continue;
							}
							ItemStack plant = new ItemStack(strain.plant());
							plant.set(ModDataComponents.GENOME, genome);
							output.accept(plant);
							ItemStack seeds = new ItemStack(strain.seeds());
							seeds.set(ModDataComponents.GENOME, genome);
							output.accept(seeds);
							output.accept(FlowerActions.cutFlower(strain.id(), genome));
						}
					}
				})
				.build());
	}
}
