package com.akf.garden.item;

import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * 目標の札（設計書 4.9）：目指す姿を書く札。手に持って右クリックで書く画面を開く（画面はクライアントが開き、書いた中身は
 * {@link com.akf.garden.network.GoalWriteC2S} でサーバーに送る）。中身は {@code ak_garden:goal}。種の棚・育種の苗床に挿して使う。
 */
public class GoalTagItem extends Item {
	public GoalTagItem(Properties properties) {
		super(properties);
	}

	/** その札の目標。書いていなければ {@link Goal#ANY}。 */
	public static Goal goalOf(ItemStack stack) {
		Goal goal = stack.getItem() instanceof GoalTagItem ? stack.get(ModDataComponents.GOAL) : null;
		return goal == null ? Goal.ANY : goal;
	}

	/** サーバーでは何もしない（画面はクライアントで開く）。 */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		Goal goal = goalOf(stack);
		if (goal.isEmpty()) {
			tooltip.accept(Component.translatable("tooltip.ak_garden.goal.empty").withStyle(ChatFormatting.DARK_GRAY));
			return;
		}
		tooltip.accept(describe(goal).withStyle(ChatFormatting.GRAY));
		if (!goal.strengthen().isEmpty()) tooltip.accept(strengthen(goal).withStyle(ChatFormatting.DARK_GREEN));
	}

	/** 「赤・濃い・八重」のような1行（書いた項目だけ）。何も書いていなければ「どれでもよい」。 */
	public static MutableComponent describe(Goal goal) {
		MutableComponent text = Component.empty();
		boolean first = true;
		String[] keys = {
				goal.color() == null ? null : "flower.ak_garden.color." + goal.color(),
				goal.depth() == null ? null : "flower.ak_garden.depth." + goal.depth().id(),
				goal.form() == null ? null : "flower.ak_garden.form." + goal.form().id(),
				goal.size() == null ? null : "flower.ak_garden.size." + goal.size().id(),
				goal.pattern() == null ? null : "flower.ak_garden.pattern." + goal.pattern().id()};
		for (String key : keys) {
			if (key == null) continue;
			if (!first) text.append(Component.translatable("flower.ak_garden.separator"));
			first = false;
			text.append(Component.translatable(key));
		}
		return first ? Component.translatable("screen.ak_garden.goal.any") : text;
	}

	/** 「強めたい：寒さ・湿り」。 */
	public static MutableComponent strengthen(Goal goal) {
		MutableComponent names = Component.empty();
		boolean first = true;
		for (Adaptation a : goal.strengthenInOrder()) {
			if (!first) names.append(Component.translatable("flower.ak_garden.separator"));
			first = false;
			names.append(Component.translatable("flower.ak_garden.adaptation." + a.id()));
		}
		return Component.translatable("tooltip.ak_garden.goal.strengthen", names);
	}
}
