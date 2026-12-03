package org.agmas.projektred.shop;

import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Projekt Red 的关灯条目
 *
 * 时长直接给 5 秒，冷却自己上 60 秒，不动全局配置
 */
public class ProjektRedBlackoutShopEntry extends ShopEntry {

	public static final int DURATION_TICKS = 20 * 7;
	/** 场上已有灯时再买一次的延长量，保持原值 5 秒不变 */
	public static final int EXTEND_TICKS = 20 * 5;
	public static final int COOLDOWN_TICKS = 20 * 60;

	public ProjektRedBlackoutShopEntry(ItemStack stack, int price) {
		super(stack, price, ShopEntry.Type.TOOL);
	}

	@Override
	public boolean onBuy(Player player) {
		boolean ok = SREPlayerShopComponent.useBlackout(player, DURATION_TICKS);
		if (ok) {
			player.getCooldowns().addCooldown(stack().getItem(), COOLDOWN_TICKS);
		}
		return ok;
	}
}
