# ProjektRed 工程根

## 路径

- 工程：D:\MOD文件夹\我的世界\列车mod\残月列车源文件\ProjektRed源码
- 产物：build\libs\ProjektRed-1.0.0.jar（先在 build\libs 里滤掉 sources / dev 再取最新）
- 部署：D:\我的世界启动器\列车4.0\.minecraft\versions\残月4.0\mods
  （验证新 jar 是否被加载，先看 latest.log 里的 mod 名字行）
- 旧包备份：工程\_backup\mods-bak-<时间>，不要留在 mods 里

## 构建

subprocess 调 `<工程>\gradlew.bat build --no-daemon -q`，cwd 设工程根。
用相对名 "gradlew.bat" 会 FileNotFoundError，必须给绝对路径。

## 交依赖

libs\ 里放 SRE / wathe / ratatouille 的 jar，build.gradle 用 flatDir 或 files()。
不需要 mixins 段也能跑，除非真的写了 mixin。

## 当前口径（2026-11-17 01:29）

- 角色 id：projektred:projekt_red，显示名"红"（Red）
- 袖剑：右键杀人，无蓄力，无声音，只有红能用，基础冷却 60 秒，每层减 10 秒
- 狼群：16 格内自由视角选点传送；落地强制冷却 15 秒，按被恐惧者身上标记最大值每层减 5 秒
- 落地恐惧 5 格内非杀手 2 秒：黑屏 + 强制远离 + 强制转向 + 禁控移动 + 打上狩猎标记
- 自由视角：技能键进，再按技能键落到相机位置，右键取消
- 技能本身：传送后进自己的常规冷却，固定 45 秒，不随层数减（07:33 由 15 改 45）

## 待验

- [ ] 恐惧期间 WASD 是否真的动不了、朝向是否被锁
- [ ] 推力 0.10 格每 tick 的手感
- [ ] 技能键两段式是否真的落到相机位置
- [ ] 右键取消
- [ ] 传送后袖剑冷却是否按层覆盖成 15 / 10 / 5 秒
- [ ] 标记层数是否真叠到三层
- [ ] 自由视角期间本地模型是否真的看不见

## 已知未做

- 袖剑贴图仍是 spike_bayonet 占位，没有独立美术
- 落点视线遮挡只夹了射线命中点前 0.35 格，没对落点本身复核

## 恐惧的两层正解（2026-11-17 10:06）

- 撞墙不结束恐惧：推力无条件每 tick 施加，位移由原版 move 的碰撞自己挡——「和正常走路撞墙贴着墙往前走一样」。删掉了一切预探方块逻辑（连 PROBE 常量与三个物理类 import）。
- 状态时长 / 推力 / 位移结果是三层，改需求时三层都要问到，别只对时长那层。
- 整屏黑绑客户端恐惧锁（ProjektRedFearClient.overlayAlpha），不绑 DARKNESS 效果：推力撞墙会提前结束恐惧而效果还挂满 40 tick，按效果画会多出几秒黑。
- 渐亮用 min(remainTicks / 20f, 1f) << 24 拼 alpha。

## 口径补充（2026-11-17 10:12）

- 传送落点跑玩家碰撞箱 getBlockCollisions，相交即拒——视线射线挡不住斜角、半砖、竖井侧壁。

## 口径补充（2026-11-17 21:43—23:15）

- 传送落点四道门全部撤掉，只留超距截断。落点等于准星点向下 1.62 格（眼高），不再吸附、不再抬高、不再视线复核。代价：落点在方块里会被原版挤出，虚空就真掉。
- 恐惧判定改用眼睛对眼睛 distanceToSqr，AABB 只作粗筛。
- 关灯冷却走 GameConstants 配置取值，不吃 800 写死常量。
- 红关灯价格 50。

## 袖剑三修（2026-11-18 17:22 / 11-21 18:17）

- 方块射线：命中实体后单打 level.clip(eye→目标)，getType()==BLOCK 且方块命中距离 < 目标距离即 return。端点取 ehr.getLocation() 而非目标身位中心。
- 右键挥动：ServerPlayer.swing 的包只发追踪者，本人看不见。改自建无载荷包 ProjektRedHitAnimPayload，客户端收包后本地 swing。
- 巫毒免疫：mixin/VoodooImmuneMixin 注 GameMode.killPlayer 五参 HEAD，判 deathReason path 是 voodoo 且 victim 是红即 cancel。原因见下。

## force 版杀人与事件层（2026-11-21 18:10）

- GameUtils.forceKillPlayer 与四参 killPlayer 只差最后一位布尔值。
- GameMode.killPlayer 四道 allowDeath 门（SRERole.allowDeath / AllowPlayerDeath / AllowPlayerDeathWithKiller / AfterShieldAllow...）每一道返回后紧跟 iload 5 + ifne，force 为真整层跳过。
- 结论：挂那四个事件挡不住 force 版；要挡只能注 killPlayer 本体。
- 巫毒两条分派：巫毒本人 force + 死因 noellesroles:voodoo；冷霄普通版 + 死因 god_command。两条都作用在 target 身上。

## 恐惧朝向根因（2026-11-19 09:52）

- 11-17 版：服务端完全不碰朝向，靠 ProjektRedFearClient 每帧写四个旋转字段锁住。
- 11-18 修位置弹回时给 connection.teleport 第四参填了 p.getYRot()，位置治对了，朝向每 tick 把服务端旧值灌回客户端，覆盖掉本地锁。
- 修法：第四参改 fear.yaw，判据加 yawDiff > 0.5f，服务端不写 yRot。（主人否掉了「每 tick 掰朝向」这条补丁）

## 当前包状态

- 残月4.0：146811B / 71dfd35d / 2026-11-22 00:41，含主人亲改的 zh_cn（1953B）
- 星辰列车皮肤测试版：145048B / fb6234b0 / 11-18 07:35（旧包，不再管）
- 群主手上：145048（更旧，缺方块射线、巫毒免疫、新文本，等打包重发）

## 验收结论（2026-11-22 00:56，主人确认没问题）

- [x] 对红用巫毒无事发生
- [x] 被恐惧全程背对红后退、被推完不弹回、撞墙贴墙走满、鼠标不能转视角
- [x] 袖剑隔墙：正对墙与斜角贴墙两种形态
- [x] 文本与代码十一项口径一致

日志侧证据：00:46 至 00:50 共七次 reason death_reason.minecraft.voodoo，全部落在 Onigami11 自己身上，没有一次落到红头上。

## 风险挂账

- 恐惧链零日志（11-18 02:52 清打点时删掉了 fear pos corrected）。实测已通过，但此后若再出问题，日志里分不清没跑、跑了被覆盖、跑到哪步。要恢复诊断能力得单独加一条，等主人点头。
- 巫毒免疫同样零日志，靠实测确认而非日志确认。

## 袖剑判定改客户端算（2026-11-23 01:15）

主人要求：判定方式和原版刀一致，只是不蓄力、不松手出刀。
即换「谁算射线」这一层，蓄力链不搬。

改法：

- `ProjektRedSabreItem.use` 只在客户端跑，自己打 `ProjectileUtil.getHitResultOnViewVector`，命中就发 `ProjektRedStabPayload`（载荷只有一个 int 目标 id），没命中什么都不发。
- 服务端 `use` 里原本的射线、距离、击杀、冷却整段删掉，只剩服务器端接收器 `ProjektRedStabPayload`。
- 接收器五道复核：玩家非空非旁观 → 是红 → 实体 id 能解析成存活玩家 → 主手是袖剑且不在冷却 → `distanceTo` 不超过 `REACH=3.5`。过了才 swing、发本地挥动包、`killPlayer`、写冷却。

与原版刀的三处差别（已当面报）：

1. 服务端距离门 3.0 → 3.5（客户端 4 格留 0.5 余量，改包最多打 3.5）。
2. 不蓄力，按下即判；副作用是没有举刀动画，点空完全无反应。
3. 没有举刀音与出刀音。

包：148069B / `83e52f2b3d` / 01:14:58，74 entries。旧包 146364 / `ff8337ac48` 进 `Legion源码\_backup\projektred-mods-bak-20261123-011530`。包内核实：`ProjektRedStabPayload.class` 存在且 `ProjektRedNet.class` 引用它，袖剑类里 `killPlayer` 计数 0。

## 袖剑强化（2026-11-29 11:55）

主人口径（11:52 两行答定）：强化 400 金币；买后袖剑基础 60 → 30，每层仍减 10，得 30/20/10/0；
击杀带标记玩家时，每层额外减**狼群技能**冷却 5 秒（45 → 40/35/30）。

- 新增 `logic/ProjektRedUpgrade.java`：静态 `Set<UUID>`，`has/grant/clearAll` 三方法。不挂 CCA 组件，
  代价是服务端重启丢，但只在本局有效，无所谓。开局与局末由 `ProjektRedHandler.clearAll` 清。
- 新增 `shop/ProjektRedUpgradeShopEntry.java`：`PRICE = 400`，`canBuy` 已买过即 false，
  `onBuy` 只 grant 后返 true（返 true 才扣款）。`setFailedMessage` 提示「已经强化过了」。
- `ProjektRedShop` 条目五件，强化那件用袖剑本体当图标、`CUSTOM_NAME` 走 lang 覆盖。
- `ProjektRedHandler`：加 `SABRE_BASE_COOLDOWN_UPGRADED = 30`；`sabreCooldownSeconds(layers, base)` 重载
  保留旧单参版本；击杀那支事件里读 `ability.getSkillState(...).cooldown` 再减，
  因为 `setSkillCooldown` 是覆盖写不是减法。
- `ProjektRedNet` 接收器按 `ProjektRedUpgrade.has(sp)` 选基础值。
- lang 各加三键：`item.projektred.sabre_upgrade` / `shop.projektred.upgrade.owned` / `tooltip.projektred.sabre_upgrade`。

包：157697B / `fb9855ed1ef27f2cbe5b56a08fbe158c` / 79 entries（**未部署**）。
包内核实：`ProjektRedUpgrade.class`、`ProjektRedUpgradeShopEntry.class` 在；
包内两份 lang 与源逐字节相同，且都含 `sabre_upgrade`（上轮 gradle 增量吞资源的坑，这次直接 clean build --rerun-tasks）。

## 旧口径已过期（2026-11-29 提示）

上面「当前口径（2026-11-17 01:29）」那段里的狼群 16 格、恐惧 5 格 2 秒、强制冷却 15 秒固定、
待验清单，全部已经改过或已验收，只当历史看。现在的真值：
狼群 20 格、恐惧半径 8 格 3 秒、强制武器冷却 15 − 层数×5、技能冷却 45 秒、袖剑服务端 4.0 客户端 3.5。
