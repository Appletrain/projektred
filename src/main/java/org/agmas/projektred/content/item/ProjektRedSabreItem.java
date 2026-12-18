package org.agmas.projektred.content.item;

import io.wifi.starrailexpress.content.item.api.SREItemProperties.TrainWeapon;
import io.wifi.starrailexpress.content.item.api.SREItemProperties.LeftClickHurtable;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.agmas.projektred.ProjektRed;
import org.agmas.projektred.network.ProjektRedStabPayload;

/**
 * 袖剑 —— Projekt Red 的专属武器
 *
 * 右键杀人、不蓄力（按下即判）、没有声音、只有红能用、冷却 60 秒（每层狩猎标记减 10 秒）。
 * 不能继承 SkinableItem，会被 SRE 的模型加载插件整份接管成皮肤渲染器取默认模型。
 *
 * 判定分工与原版刀一致：客户端自己打射线选目标，只把目标 id 报给服务端；
 * 服务端在接收器里做距离与状态复核，不重算视线。区别只在不蓄力——原版刀松手才出手，
 * 这把刀按下就出手，所以链路上省掉 startUsingItem / releaseUsing / 蓄力门。
 *
 * 左键：implements LeftClickHurtable，onTryHurt 用默认值 PASS，流程继续走原版 Player.attack。
 */
public class ProjektRedSabreItem extends Item implements TrainWeapon, LeftClickHurtable {

	/** 服务端距离复核：真 reach */
	public static final double REACH = 4.0;
	/** 客户端射线长度：比服务端留 0.5 格余量，与原版刀 4 格 / 3 格的两端不一致设计同源 */
	public static final float CLIENT_REACH = 3.5f;
	public static final ResourceLocation DEATH_REASON = ProjektRed.id("sabre_kill");

	public ProjektRedSabreItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this)) {
			return InteractionResultHolder.pass(stack);
		}
		// 判定全部在客户端：命中就只发目标 id，没命中什么都不发
		if (!level.isClientSide()) {
			return InteractionResultHolder.pass(stack);
		}
		HitResult hit = ProjectileUtil.getHitResultOnViewVector(player,
				entity -> entity instanceof Player p && PlayerParticipation.isActive(p), CLIENT_REACH);
		if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof Player) {
			ClientPlayNetworking.send(new ProjektRedStabPayload(ehr.getEntity().getId()));
		}
		return InteractionResultHolder.pass(stack);
	}

	@Override
	public boolean canAttackBlock(net.minecraft.world.level.block.state.BlockState state, Level level,
			net.minecraft.core.BlockPos pos, Player player) {
		return false;
	}
}
