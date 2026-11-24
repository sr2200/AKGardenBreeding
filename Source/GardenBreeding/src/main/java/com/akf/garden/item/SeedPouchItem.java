package com.akf.garden.item;

import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;

/**
 * 種袋（設計書 5.2）：種だけを入れられるバンドル。種は1粒ずつ遺伝子が違って重ならないので、持ち物があふれないようにする。
 * 種は64個で1つ分になるので、違う種を64粒まで入れられる。
 */
public class SeedPouchItem extends BundleItem {
	public SeedPouchItem(Properties properties) {
		super(properties);
	}

	public static boolean accepts(ItemStack stack) {
		return stack.isEmpty() || stack.getItem() instanceof GenomeItem item && item.isSeed();
	}

	/** 種袋を持って、枠の上のアイテムを入れる・取り出す。 */
	@Override
	public boolean overrideStackedOnOther(ItemStack pouch, Slot slot, ClickAction action, Player player) {
		if (!accepts(slot.getItem())) return false;
		return super.overrideStackedOnOther(pouch, slot, action, player);
	}

	/** 持っているアイテムを、枠の種袋の上に置く。 */
	@Override
	public boolean overrideOtherStackedOnMe(ItemStack pouch, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
		if (!accepts(other)) return false;
		return super.overrideOtherStackedOnMe(pouch, other, slot, action, player, access);
	}
}
