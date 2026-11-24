package com.akf.garden.command;

import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.breeding.Pollination;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.item.FlowerText;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.strain.Strain;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * {@code /akgarden}（管理者用、設計書 12.1）。確かめ用の {@code give}・{@code inspect}・{@code grow}。
 *
 * <pre>
 *   /akgarden give &lt;系統&gt; plant|seeds &lt;遺伝子&gt;   例：/akgarden give tulip plant RYbD-sLLPn-111111/rybd-SLlPn-111111
 *   /akgarden inspect                            見ている品種の花の遺伝子・見た目・持ち主・先祖
 *   /akgarden grow                               見ている品種の花を1段進める（受粉した「咲き」は「種」に）
 * </pre>
 */
public final class GardenCommand {
	private GardenCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("akgarden")
				.requires(source -> Commands.<CommandSourceStack>hasPermission(Commands.LEVEL_GAMEMASTERS).test(source))
				.then(Commands.literal("give")
						.then(Commands.argument("strain", StringArgumentType.word())
								.suggests((c, b) -> SharedSuggestionProvider.suggest(ModStrains.all().stream().map(Strain::id), b))
								.then(Commands.literal("plant")
										.then(Commands.argument("genome", StringArgumentType.greedyString())
												.executes(c -> give(c, false))))
								.then(Commands.literal("seeds")
										.then(Commands.argument("genome", StringArgumentType.greedyString())
												.executes(c -> give(c, true))))))
				.then(Commands.literal("inspect")
						.executes(GardenCommand::inspect))
				.then(Commands.literal("grow")
						.executes(GardenCommand::grow)));
	}

	private static int give(CommandContext<CommandSourceStack> c, boolean seeds) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		Strain strain = ModStrains.byId(StringArgumentType.getString(c, "strain"));
		if (strain == null) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.unknown_strain", StringArgumentType.getString(c, "strain")));
			return 0;
		}
		GenomeData genome;
		try {
			genome = GenomeData.of(GenomeNotation.parseGenome(StringArgumentType.getString(c, "genome")));
		} catch (IllegalArgumentException e) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.bad_genome", e.getMessage()));
			return 0;
		}
		ItemStack stack = new ItemStack(seeds ? strain.seeds() : strain.plant());
		stack.set(ModDataComponents.GENOME, genome);
		Component name = stack.getHoverName();
		FlowerActions.give(player, stack, player.level(), player.blockPosition());
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.given", name, GenomeNotation.format(genome.genome())), false);
		return 1;
	}

	/** 見ている品種の花の場所。見ていなければ {@code null}（失敗を知らせる）。 */
	private static BlockPos lookedFlower(CommandContext<CommandSourceStack> c, ServerPlayer player) {
		HitResult hit = player.pick(6.0, 1.0f, false);
		if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
			BlockPos pos = blockHit.getBlockPos();
			if (player.level().getBlockState(pos).getBlock() instanceof BreedFlowerBlock
					&& player.level().getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower && flower.genome() != null) {
				return pos;
			}
		}
		c.getSource().sendFailure(Component.translatable("command.ak_garden.not_a_flower"));
		return null;
	}

	private static int grow(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		BlockPos pos = lookedFlower(c, player);
		if (pos == null) return 0;
		ServerLevel level = player.level();
		FlowerStage stage = level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE);
		if (stage.isGrowing()) {
			FlowerActions.grow(level, pos);
		} else if (!FlowerActions.ripen(level, pos)) {
			c.getSource().sendFailure(Component.translatable("command.ak_garden.cannot_grow", stage.getSerializedName()));
			return 0;
		}
		String now = level.getBlockState(pos).getValue(BreedFlowerBlock.STAGE).getSerializedName();
		c.getSource().sendSuccess(() -> Component.translatable("command.ak_garden.grown", now), false);
		return 1;
	}

	private static int inspect(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		BlockPos pos = lookedFlower(c, player);
		if (pos == null) return 0;
		BreedFlowerBlock block = (BreedFlowerBlock) player.level().getBlockState(pos).getBlock();
		BreedFlowerBlockEntity flower = (BreedFlowerBlockEntity) player.level().getBlockEntity(pos);
		GenomeData genome = flower.genome();
		VarietyKey key = VarietyKey.of(block.strainId(), Phenotype.of(genome.genome()), ColorMap.DEFAULT);
		String owner = flower.owner() == null ? "-" : nameOf(c.getSource(), flower.owner());
		CommandSourceStack source = c.getSource();
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.genome",
				Component.literal(GenomeNotation.format(genome.genome())).withStyle(ChatFormatting.AQUA)), false);
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.look", FlowerText.describe(key), key.toString()), false);
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.info",
				player.level().getBlockState(pos).getValue(BreedFlowerBlock.STAGE).getSerializedName(), owner,
				genome.visibleGeneration(), genome.totalGeneration()), false);
		Ancestors ancestors = genome.ancestors();
		source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.family",
				Long.toHexString(genome.plantId()), ancestorText(ancestors.father()), ancestorText(ancestors.mother())), false);
		if (Phenotype.isSport(genome.genome())) {
			source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.sport").withStyle(ChatFormatting.LIGHT_PURPLE), false);
		}
		if (flower.pollen() != null) {
			Ancestor father = Pollination.ancestorOf(flower.pollen().strain(), flower.pollen().father());
			source.sendSuccess(() -> Component.translatable("command.ak_garden.inspect.pollinated", ancestorText(father)), false);
		}
		return 1;
	}

	private static String ancestorText(Ancestor a) {
		if (a == null) return "-";
		return a.variety() + " #" + Long.toHexString(a.plantId()) + (a.sport() ? " *" : "");
	}

	private static String nameOf(CommandSourceStack source, java.util.UUID uuid) {
		ServerPlayer online = source.getServer().getPlayerList().getPlayer(uuid);
		return online != null ? online.getGameProfile().name() : uuid.toString();
	}
}
