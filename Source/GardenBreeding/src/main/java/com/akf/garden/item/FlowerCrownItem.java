package com.akf.garden.item;

import com.akf.garden.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * 花冠（設計書 5.10）：切り花 4本を糸で編んだ冠（{@code ak_garden:bouquet}）。頭にかぶれ（{@code minecraft:equippable}、防具の見た目は
 * 持たないので、アイテムのモデルが頭に描かれる）、かぶっている人をミツバチが狙わない。
 */
public class FlowerCrownItem extends Item {
	public FlowerCrownItem(Properties properties) {
		super(properties);
	}

	/** その生き物が花冠をかぶっているか。 */
	public static boolean wears(LivingEntity entity) {
		return entity != null && entity.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof FlowerCrownItem;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		Bouquets.describe(stack.get(ModDataComponents.BOUQUET), false, tooltip);
		tooltip.accept(Component.translatable("tooltip.ak_garden.flower_crown.bees").withStyle(ChatFormatting.BLUE));
	}
}
