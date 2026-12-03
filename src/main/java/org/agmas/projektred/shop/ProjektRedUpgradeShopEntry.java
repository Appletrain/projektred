package org.agmas.projektred.shop;

import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.projektred.logic.ProjektRedUpgrade;

/**
 * 袖剑强化条目：400 金币，买一次。
 *
 * 效果只是把袖剑基础冷却从 60 秒压到 30 秒，每层标记仍减 10 秒，变成 30/20/10/0。
 * 已经买过的就不再显示为可购买。
 */
public class ProjektRedUpgradeShopEntry extends ShopEntry {

	public static final int PRICE = 400;

	public ProjektRedUpgradeShopEntry(ItemStack stack) {
		super(stack, PRICE, ShopEntry.Type.TOOL);
		setFailedMessage(Component.translatable("shop.projektred.upgrade.owned"));
	}

	@Override
	public boolean canBuy(Player player) {
		if (!(player instanceof ServerPlayer sp)) return false;
		if (ProjektRedUpgrade.has(sp)) return false;
		return super.canBuy(player);
	}

	@Override
	public boolean onBuy(Player player) {
		if (!(player instanceof ServerPlayer sp)) return false;
		ProjektRedUpgrade.grant(sp);
		return true;
	}
}
