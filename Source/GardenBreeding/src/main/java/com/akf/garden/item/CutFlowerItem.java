package com.akf.garden.item;

import com.akf.garden.block.StuckFlowerBlock;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.network.SyncedRegistry;
import com.akf.garden.registry.ModBlocks;
import com.akf.garden.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * 切り花（設計書 5.2）：見た目のキー（{@code ak_garden:variety}）だけを持ち、遺伝子は持たない。
 * 同じ見た目の切り花は重なる。名前は「チューリップの切り花」のように系統を入れる。地面に挿して飾れる（設計書 5.1.5）。
 */
public class CutFlowerItem extends Item {
	public CutFlowerItem(Properties properties) {
		super(properties);
	}

	public static VarietyKey variety(ItemStack stack) {
		return VarietyKey.parse(stack.get(ModDataComponents.VARIETY));
	}

	@Override
	public Component getName(ItemStack stack) {
		VarietyKey key = variety(stack);
		if (key == null) return super.getName(stack);
		return Component.translatable("item.ak_garden.cut_flower.of", Component.translatable("strain.ak_garden." + key.strain()));
	}

	/**
	 * 地面に挿して飾る（設計書 5.1.5）：土の仲間か花壇の土の上の面を右クリックすると、その上に挿す。地面の上の空いた所（草など）でもよい。
	 */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		ItemStack stack = context.getItemInHand();
		VarietyKey key = variety(stack);
		StuckFlowerBlock block = key == null ? null : ModBlocks.stuckFor(key.strain());
		if (block == null) return InteractionResult.PASS;
		Level level = context.getLevel();
		BlockPos clicked = context.getClickedPos();
		BlockPos pos = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(context.getClickedFace());
		if (!level.getBlockState(pos).canBeReplaced() || !StuckFlowerBlock.isGround(level.getBlockState(pos.below()))) return InteractionResult.PASS;
		if (level instanceof ServerLevel serverLevel) {
			if (!block.stick(serverLevel, pos, stack)) return InteractionResult.FAIL;
			Player player = context.getPlayer();
			if (player == null || !player.hasInfiniteMaterials()) stack.shrink(1);
			level.playSound(null, pos, SoundEvents.CROP_PLANTED.value(), SoundSource.BLOCKS, 1.0f, 1.2f);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		VarietyKey key = variety(stack);
		if (key == null) return;
		tooltip.accept(FlowerText.describe(key));
		NamedVarieties.Named named = NamedVarieties.nameFor(key);
		if (named != null) tooltip.accept(named.name().copy().withStyle(ChatFormatting.GOLD));
		Integer registered = stack.get(ModDataComponents.REGISTERED);
		MutableComponent label = registered == null ? null : SyncedRegistry.label(registered);
		if (label != null) tooltip.accept(label);
		// 花束・花冠の作り方（特別なレシピなので、レシピの本には出ない。設計書 5.3）
		tooltip.accept(Component.translatable("tooltip.ak_garden.cut_flower.bouquet_hint").withStyle(ChatFormatting.DARK_GRAY));
	}
}
