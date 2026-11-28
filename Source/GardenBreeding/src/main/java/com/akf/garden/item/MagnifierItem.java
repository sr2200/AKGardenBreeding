package com.akf.garden.item;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.StuckFlowerBlockEntity;
import com.akf.garden.breeding.FlowerFitness;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.data.GardenColors;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.env.EnvironmentReader;
import com.akf.garden.state.RegistryState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;

/**
 * 虫めがね（設計書 5.2・6.3）：品種の花を右クリックすると、見た目・適合度と合わない理由・世代・近交・家系を会話の欄に出し、
 * 家系図の欄に記録する。図鑑に載せた見た目の品種が {@link GardenRules#MAGNIFIER_MARKS_AT} 以上で「隠れた変異」と固まっているか、{@link GardenRules#MAGNIFIER_GENES_AT} 以上で遺伝子まで見える。
 * 挿した切り花は見た目だけを出す。ほかのブロックを右クリックすると、その上の場所の環境の値を出す。
 */
public class MagnifierItem extends Item {

	public MagnifierItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof BreedFlowerBlock block && level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower
				&& flower.genome() != null) {
			inspectFlower(player, level, pos, block, flower);
		} else if (level.getBlockEntity(pos) instanceof StuckFlowerBlockEntity stuck && stuck.variety() != null) {
			// 挿した切り花（設計書 5.1.5）：見た目だけ
			MutableComponent look = Component.translatable("message.ak_garden.magnifier.stuck", FlowerText.describe(stuck.variety()));
			NamedVarieties.Named named = NamedVarieties.nameFor(stuck.variety());
			if (named != null) look.append(" ").append(named.name().copy().withStyle(ChatFormatting.GOLD));
			player.sendSystemMessage(look);
		} else {
			inspectPlace(player, level, pos.above());
		}
		level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.6f, 1.4f);
		return InteractionResult.SUCCESS;
	}

	private static void inspectFlower(ServerPlayer player, ServerLevel level, BlockPos pos, BreedFlowerBlock block, BreedFlowerBlockEntity flower) {
		GenomeData genome = flower.genome();
		VarietyKey key = VarietyKey.of(block.strainId(), Phenotype.of(genome.genome()), GardenColors.get());
		MutableComponent look = Component.translatable("message.ak_garden.magnifier.look", FlowerText.describe(key));
		NamedVarieties.Named named = NamedVarieties.nameFor(key);
		if (named != null) look.append(" ").append(named.name().copy().withStyle(ChatFormatting.GOLD));
		if (genome.isRegistered()) {
			RegistryState.Entry e = RegistryState.get(level.getServer()).byId(genome.registered());
			if (e != null) look.append(" ").append(Component.translatable("tooltip.ak_garden.registered", e.creatorName(), e.name())
					.withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		if (Phenotype.isSport(genome.genome())) look.append(" ").append(Component.translatable("tooltip.ak_garden.sport").withStyle(ChatFormatting.LIGHT_PURPLE));
		player.sendSystemMessage(look);
		if (flower.isFavorite()) {
			// お気に入りの株（設計書 5.1.7）
			player.sendSystemMessage(Component.translatable("message.ak_garden.magnifier.favorite", flower.favorite()).withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		Fitness fitness = FlowerFitness.refresh(level, pos, flower);
		player.sendSystemMessage(Component.translatable("message.ak_garden.magnifier.fitness", FlowerText.fitness(fitness.value()),
				FlowerText.misfits(fitness)));
		String stage = level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE).getSerializedName();
		player.sendSystemMessage(Component.translatable("message.ak_garden.magnifier.generation",
				Component.translatable("flower.ak_garden.stage." + stage), genome.visibleGeneration(), genome.totalGeneration(), genome.hiddenGenerations())
				.withStyle(ChatFormatting.GRAY));
		player.sendSystemMessage(Component.translatable("message.ak_garden.magnifier.blood", genome.inbreeding(), FlowerText.lineage(genome.lineage()))
				.withStyle(ChatFormatting.GRAY));
		int known = GardenAlmanac.varietyCount(player);
		if (known >= GardenRules.MAGNIFIER_MARKS_AT) {
			boolean pure = genome.genome().isAppearancePure();
			player.sendSystemMessage(Component.translatable(pure ? "message.ak_garden.magnifier.fixed" : "message.ak_garden.magnifier.not_fixed")
					.withStyle(pure ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
			if (genome.genome().hasMarks() && !Phenotype.isSport(genome.genome())) {
				player.sendSystemMessage(Component.translatable("message.ak_garden.magnifier.hidden_mutation").withStyle(ChatFormatting.LIGHT_PURPLE));
			}
		}
		if (known >= GardenRules.MAGNIFIER_GENES_AT) {
			player.sendSystemMessage(Component.translatable("message.ak_garden.magnifier.genes",
					Component.literal(GenomeNotation.format(genome.genome())).withStyle(ChatFormatting.AQUA)));
		} else {
			int next = known < GardenRules.MAGNIFIER_MARKS_AT ? GardenRules.MAGNIFIER_MARKS_AT : GardenRules.MAGNIFIER_GENES_AT;
			player.sendSystemMessage(Component.translatable("message.ak_garden.magnifier.more", next - known).withStyle(ChatFormatting.DARK_GRAY));
		}
		GardenAlmanac.onInspect(player, block.strainId(), genome);
	}

	private static void inspectPlace(ServerPlayer player, ServerLevel level, BlockPos pos) {
		Environment env = EnvironmentReader.read(level, pos);
		Environment.Factors f = EnvironmentReader.factors(level, pos);
		player.sendSystemMessage(Component.translatable("message.ak_garden.magnifier.environment",
				env.heat(), env.cold(), env.dry(), env.wet(), env.light(),
				Component.translatable("command.ak_garden.soil." + f.soil().name().toLowerCase(Locale.ROOT)),
				Component.translatable(f.waterNearby() ? "command.ak_garden.yes" : "command.ak_garden.no"),
				Component.translatable(f.greenhouse() ? "command.ak_garden.yes" : "command.ak_garden.no"),
				FlowerText.biome(EnvironmentReader.biomeId(level, pos))));
	}
}
