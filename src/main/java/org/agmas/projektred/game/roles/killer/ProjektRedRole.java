package org.agmas.projektred.game.roles.killer;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import org.agmas.projektred.ProjektRed;
import org.agmas.projektred.init.ModItems;
import org.agmas.projektred.logic.ProjektRedHandler;
import org.agmas.projektred.logic.ProjektRedShop;

import java.awt.Color;
import java.util.List;

/**
 * Projekt Red - 杀手阵营
 *
 * 商店四件：袖剑 105 / 关灯 100 / 开锁器 / 毒药瓶 200
 * 关灯是专属条目：只对红生效，持续 5 秒，冷却 60 秒
 */
public class ProjektRedRole extends NormalRole {

	public static final ResourceLocation PROJEKT_RED_ID = ProjektRed.id("projekt_red");
	public static final int PROJEKT_RED_COLOR = new Color(190, 30, 45).getRGB();
	public static final SRERole PROJEKT_RED;

	public static final int SABRE_PRICE = 105;
	public static final int POISON_PRICE = 200;
	public static final int BLACKOUT_PRICE = 50;

	public ProjektRedRole(ResourceLocation identifier, int color, boolean isInnocent, boolean canUseKiller,
			SRERole.MoodType moodType, int maxSprintTime, boolean canSeeTime) {
		super(identifier, color, isInnocent, canUseKiller, moodType, maxSprintTime, canSeeTime);
	}

	static {
		PROJEKT_RED = TMMRoles.registerRole(new ProjektRedRole(
				PROJEKT_RED_ID,
				PROJEKT_RED_COLOR,
				false,
				true,
				SRERole.MoodType.FAKE,
				Integer.MAX_VALUE,
				true
		))
				.setOccupiedRoleCount(1)
				.setCanBeRandomedByOtherRoles(true)
				.setCanSetSpawnInfoInConfig(false)
				.setDefaultMax(1)
				.setDefaultEnableChance(10000)
				.setCanSeeCoin(true);
	}

	public static void init() {
		ProjektRedHandler.init();
	}

	@Override
	public List<ShopEntry> getShopEntries() {
		return ProjektRedShop.build();
	}
}
