package com.akf.garden.registry;

import com.akf.garden.AkGarden;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.breeding.WildFlowers;
import com.akf.garden.component.GenomeData;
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
					output.accept(ModItems.TROWEL);
					output.accept(ModItems.POLLINATOR_BRUSH);
					output.accept(ModItems.GRAFT_SHEARS);
					output.accept(ModItems.SEED_POUCH);
					output.accept(ModBlocks.FLOWERBED_SOIL);
					output.accept(ModItems.MULCH);
					// 野生の花と同じ見た目の、純系の株と切り花（確かめ用）
					for (WildFlowers.Wild wild : WildFlowers.all().values()) {
						Strain strain = wild.strainOrNull();
						if (strain == null) continue;
						GenomeData genome = WildFlowers.pure(wild);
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
