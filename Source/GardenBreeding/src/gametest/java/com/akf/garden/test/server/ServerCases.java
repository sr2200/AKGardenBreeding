package com.akf.garden.test.server;

import com.akf.garden.AkGarden;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.block.FlowerSize;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.breeding.WildFlowers;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.item.TrowelItem;
import com.akf.garden.registry.ModBlocks;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.mojang.serialization.JsonOps;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Objects;

/** Every server case, in the order they run. Later stages add their cases here. */
public final class ServerCases {
	private ServerCases() {
	}

	public static List<ServerCase> all() {
		return List.of(
				new ServerCase("startup", helper -> {
					if (!FabricLoader.getInstance().isModLoaded(AkGarden.MOD_ID)) throw new AssertionError("ak_garden is not loaded");
				}),
				new ServerCase("genome-codec", helper -> {
					GenomeData data = new GenomeData(1, GenomeNotation.parseGenome("R*YbD-sLLpn-123012/rybd-SLlPG-000000"), 3, 9);
					var json = GenomeData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
					check(data.equals(GenomeData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()), "genome does not survive saving: " + json);
				}),
				new ServerCase("flower-plant-grow-cut-dig", ServerCases::plantGrowCutDig),
				new ServerCase("flower-needs-soil", helper -> {
					BlockPos soil = helper.absolutePos(new BlockPos(3, 1, 1));
					helper.getLevel().setBlockAndUpdate(soil, Blocks.DIRT.defaultBlockState());
					check(!FlowerActions.canPlant(helper.getLevel(), soil.above()), "a flower could be planted on dirt");
				}),
				new ServerCase("trowel-wild-tulip", helper -> {
					ServerLevel level = helper.getLevel();
					BlockPos ground = helper.absolutePos(new BlockPos(5, 1, 1));
					level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
					level.setBlockAndUpdate(ground.above(), Blocks.ORANGE_TULIP.defaultBlockState());
					ItemStack plant = TrowelItem.digWild(level, ground.above(), WildFlowers.of(Blocks.ORANGE_TULIP));
					check(plant.is(ModItems.TULIP_PLANT), "trowel gave " + plant);
					GenomeData genome = Objects.requireNonNull(plant.get(ModDataComponents.GENOME), "no genome");
					Phenotype p = Phenotype.of(genome.genome());
					check(p.hasRed() && p.hasYellow() && !p.hasBlue(), "wild orange tulip is not orange: " + genome.genome());
					check(level.getBlockState(ground.above()).isAir(), "the wild tulip is still there");
				}));
	}

	private static void plantGrowCutDig(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos soil = helper.absolutePos(new BlockPos(1, 1, 1));
		BlockPos pos = soil.above();
		level.setBlockAndUpdate(soil, ModBlocks.FLOWERBED_SOIL.defaultBlockState());
		GenomeData genome = GenomeData.of(GenomeNotation.parseGenome("RYbD-sLLpn-111111/RYbD-sLLpn-111111"));
		check(FlowerActions.plant(level, pos, ModBlocks.TULIP, genome, FlowerStage.SPROUT, null), "could not plant");
		BlockState state = level.getBlockState(pos);
		check(state.getValue(BreedFlowerBlock.SIZE) == FlowerSize.LARGE, "size " + state.getValue(BreedFlowerBlock.SIZE));
		check(state.getValue(BreedFlowerBlock.DOUBLE), "not double");
		check(state.getValue(BreedFlowerBlock.PICOTEE), "not picotee");
		check(genome.equals(helper.getBlockEntity(pos, BreedFlowerBlockEntity.class).genome()), "block entity lost the genome");

		FlowerActions.grow(level, pos);
		FlowerActions.grow(level, pos);
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BLOOM, "not in bloom after growing twice");

		ItemStack cut = FlowerActions.cut(level, pos);
		check(cut.is(ModItems.CUT_FLOWER), "cut gave " + cut);
		check("tulip/orange/deep/double/large/picotee/none".equals(cut.get(ModDataComponents.VARIETY)), "variety " + cut.get(ModDataComponents.VARIETY));
		check(cut.get(ModDataComponents.GENOME) == null, "the cut flower carries the genome");
		check(level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE) == FlowerStage.BUD, "not back to bud after cutting");

		ItemStack dug = FlowerActions.dig(level, pos);
		check(dug.is(ModItems.TULIP_PLANT), "dig gave " + dug);
		check(genome.equals(dug.get(ModDataComponents.GENOME)), "the dug plant has another genome");
		check(level.getBlockState(pos).isAir(), "the flower is still there");
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
