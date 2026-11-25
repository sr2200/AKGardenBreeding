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

import java.util.List;

public final class ModCreativeTab {
	public static final ResourceKey<CreativeModeTab> KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, AkGarden.id("main"));

	/**
	 * タブに並べる見本（確かめ用）：野生のチューリップと同じ見た目の純系。野生の花の定義はデータパックにあり、クライアントでは
	 * 分からないので、ここに持つ。適応は「暖かくも寒くもない、明るい所」向け（丈夫さだけ 1）。
	 */
	private static final List<String> SAMPLES = List.of(
			"RybD-SLlPn-000001", "RYbD-SLlPn-000001", "rybD-SLlPn-000001", "Rybd-SLlPn-000001");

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
					output.accept(ModItems.GOAL_TAG);
					output.accept(ModBlocks.BREEDING_BED);
					output.accept(ModBlocks.SEED_SHELF);
					Strain strain = ModStrains.TULIP;
					for (String sample : SAMPLES) {
						GenomeData genome = GenomeData.of(GenomeNotation.parseGenome(sample));
						ItemStack plant = new ItemStack(strain.plant());
						plant.set(ModDataComponents.GENOME, genome);
						output.accept(plant);
						ItemStack seeds = new ItemStack(strain.seeds());
						seeds.set(ModDataComponents.GENOME, genome);
						output.accept(seeds);
						output.accept(FlowerActions.cutFlower(strain.id(), genome));
					}
				})
				.build());
	}
}
