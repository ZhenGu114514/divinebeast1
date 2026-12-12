package com.divinebeast.divinebeast;

import com.divinebeast.divinebeast.client.AutoCombatClient;
import com.divinebeast.divinebeast.client.ClientKeybinds;
import com.divinebeast.divinebeast.curio.BeastEffects;
import com.divinebeast.divinebeast.curio.AscensionEffects;
import com.divinebeast.divinebeast.curio.CuriosCompat;
import com.divinebeast.divinebeast.curio.CuriosEffects;
import com.divinebeast.divinebeast.curio.HeTrueEffects;
import com.divinebeast.divinebeast.curio.MomentEffects;
import com.divinebeast.divinebeast.item.ModItems;
import com.divinebeast.divinebeast.net.Networking;
import com.divinebeast.divinebeast.reward.BossRewards;
import com.divinebeast.divinebeast.reward.FirstChestReward;
import com.divinebeast.divinebeast.reward.FirstKillDrops;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Divine &amp; Beast —— 基于 Curios API 的饰品模组（Forge 1.20.1）。
 *
 * <p><b>槽位层</b>（数据驱动，见 data/divinebeast/curios/…）
 * <p><b>物品层</b>：核心饰品『祂』(deity)、『兽』(beast) 及各自体系饰品。
 * <p><b>效果层</b>：{@link CuriosEffects} 实现『祂』阶段一负面与救赎阶段效果。
 * <p><b>联动层</b>：{@link CuriosCompat}（槽位修饰解锁）。以上两类仅当 Curios
 * 已安装时加载（详见 CompatChecks）。
 *
 * <p>Curios 为可选前置：未安装时物品照常存在与使用，只是没有槽位与效果。
 */
@Mod(DivineBeastMod.MOD_ID)
public class DivineBeastMod {

    public static final String MOD_ID = "divinebeast";
    private static final Logger LOGGER = LogManager.getLogger();

    public DivineBeastMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModItems.register(modBus);
        // 第 1 批：粒子体系状态效果 + 旋转附魔
        com.divinebeast.divinebeast.item.ModEffects.register(modBus);
        com.divinebeast.divinebeast.item.ModEnchantments.register(modBus);
        com.divinebeast.divinebeast.item.RotationHandler.register();
        // 第 2 批：情绪值 / 技能点 / 实虚两系技能树（服务端权威）
        com.divinebeast.divinebeast.skill.SkillSystem.register();
        // 第 3 批：粒子材料掉落来源（击杀 / 挖矿）
        com.divinebeast.divinebeast.item.ParticleDrops.register();
        // 第 4 批：回收程序事件 + 死亡→虚之海→捏体回归
        com.divinebeast.divinebeast.skill.RecycleProgram.register();
        com.divinebeast.divinebeast.world.VoidSeaSystem.register();
        // 第 6 批：四纪元推进 + 阵营声望 + 遗迹结构
        com.divinebeast.divinebeast.world.EraSystem.register();
        com.divinebeast.divinebeast.skill.FactionSystem.register();
        com.divinebeast.divinebeast.world.RuinGenerator.register();
        // 第 7 批第 2 部分：乐土维度祝福（无限飞行 + 高等级正面效果）
        com.divinebeast.divinebeast.world.ParadiseSystem.register();
        // 第 8 批：成就
        com.divinebeast.divinebeast.skill.AdvancementSystem.register();
        // 第 11 批：合成条件 / 不消耗处理
        com.divinebeast.divinebeast.item.CraftingGateSystem.register();
        // 三个中立 boss 的「同名方块」（可分解为锭 → 合成武器/盔甲）
        com.divinebeast.divinebeast.block.ModBlocks.register(modBus);
        // 三个中立 boss『我』『兽』『祂』：实体与属性注册
        com.divinebeast.divinebeast.boss.ModEntities.register(modBus);
        // 中立 boss 的竞技场：距中心 1000 格外选址 → 玩家靠近时清场铺地 → 召唤
        com.divinebeast.divinebeast.boss.BossArena.register();
        // 竞技场开关命令：/divinebeast arena on|off|status|locate（默认关闭，用传送器或命令开启）
        com.divinebeast.divinebeast.boss.ArenaCommand.register();
        // 光柱（祂剑被动 + 『祂』的招式共用）
        com.divinebeast.divinebeast.boss.LightPillar.register();
        // 三个 boss 盔甲的套装效果（每件 / 全套）
        com.divinebeast.divinebeast.item.ArmorSetEffects.register();
        // 三个 boss 武器的被动（吸血 / 全负面 / 光柱）
        com.divinebeast.divinebeast.item.WeaponEffects.register();
        // 模组列表里的配置界面（神威·诛灭 / 天罚·归墟真伤 两个开关）
        DivineBeastConfig.register();
        Networking.register();
        FirstChestReward.register(); // 首箱→『祂』『兽』；分维度首箱→感知/意识/反叛
        BossRewards.register();      // 末影龙→时刻、凋灵→法则 掉落
        FirstKillDrops.register();   // 击杀首只中立/敌对 → 悲/伤
        // 死亡重生（PlayerEvent.Clone）时 Forge 不会自动带上持久 NBT：
        // 阶段/首箱/首杀等 divinebeast.* 键必须手动复制，否则换维度返回等场景会“退回初”。
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
                .addListener(DivineBeastMod::onPlayerClone);
        // C 键（救赎重生开关）键位仅在客户端注册
        DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> ClientKeybinds.init(modBus));
        DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> AutoCombatClient.init());
        // #88「造化」复制权能已移除（改为：挖掘/击杀掉落 ×10），不再注册 InventoryCopyClient。
        // 脑后星环光环（Z 键本地开关）：任意客户端都注册，内部 Curios 缺失时空转
        DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.divinebeast.divinebeast.client.OrbitAuraClient.init());
        // 真者祂「蹈水履火」客户端侧：水/岩浆中视野无遮挡 + 移速不降低
        DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.divinebeast.divinebeast.client.HeTrueLiquidClient.init());
        // 中立 boss 的 Steve 模型 + Steve 皮肤渲染
        DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.divinebeast.divinebeast.client.BossClient.init(modBus));
        // 第 2 批：情绪 HUD + K 键技能树界面
        DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.divinebeast.divinebeast.client.SkillClient.init(modBus));
        // 第 18 批：物品提示（说明 + 防御/韧性/攻击/饱食度等数值）
        DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.divinebeast.divinebeast.client.ItemTooltipHandler.init());
        // FTB Quests 可选前置：装有时把内置任务书章节注入服务端 config（不引用 FTB 类）
        com.divinebeast.divinebeast.integration.FTBQuestsCompat.registerIfPresent();

        if (CompatChecks.curiosLoaded()) {
            // 只有走到这里才会真正加载这几个类（内含 Curios API 引用）
            CuriosCompat.register();
            CuriosEffects.register();
            // 第 1 批新增的 5 个饰品（Curios 属性加成）
            com.divinebeast.divinebeast.curio.NewCurios.register();
            // 第 24 批：5 个饰品的专属效果（情绪共鸣器 / 回收抑制器 / 神话族遗物 / 虚之海之瓶 / 至上之爱）
            com.divinebeast.divinebeast.curio.NewCurioEffects.register();
            MomentEffects.register();
            BeastEffects.register();
            AscensionEffects.register();
            HeTrueEffects.register();
            // 懦弱的抉择：进入世界自动发放并装进通用 curio 槽（装备期间无效一切诅咒负面）
            com.divinebeast.divinebeast.curio.CowardChoice.register();
            // 车万女仆适配：玩家获得『真者祂』时额外补发一件（女仆侧槽位由数据包直接给）
            com.divinebeast.divinebeast.integration.MaidCompat.register();
            // 车万女仆权能引擎：女仆直接按救赎 / 拯救形态获得权能（对玩家零伤害）
            com.divinebeast.divinebeast.curio.MaidEffects.register();
            // 碎片门槛：感知/意识/反叛 需已装备『祂者初』
            FirstChestReward.setFragmentGate(AscensionEffects::wearingHeFirst);
            // 证悟抉择界面仅客户端显示
            DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.divinebeast.divinebeast.client.AscensionDeathClient.init());
        } else {
            LOGGER.info("[{}] 未检测到 Curios，槽位联动与『祂』效果关闭；物品仍可正常注册与使用。", MOD_ID);
        }
    }

    /** 死亡/重生后把旧玩家 persistent data 里的 divinebeast.* 全部复制给新玩家，
     *  否则阶段、已领取标记等在重生后会丢失（如从末地经传送门返回时被当作一次新实体）。 */
    private static void onPlayerClone(net.minecraftforge.event.entity.player.PlayerEvent.Clone event) {
        net.minecraft.world.entity.player.Player original = event.getOriginal();
        net.minecraft.world.entity.player.Player player = event.getEntity();
        if (original == null || player == null || player.level().isClientSide) {
            return;
        }
        net.minecraft.nbt.CompoundTag src = original.getPersistentData();
        net.minecraft.nbt.CompoundTag dst = player.getPersistentData();
        for (String key : src.getAllKeys()) {
            // 只带回长期状态；死亡抉择的临时挂起标记（asc_pending）不跨重生保留，
            // 否则重生的瞬间会被残留的超时逻辑当作“未选择”再次传送。
            if (key.startsWith(MOD_ID + ".") && !key.equals("divinebeast.asc_pending")
                    && !key.equals("divinebeast.gaze")
                    && !dst.contains(key)) {
                dst.put(key, src.get(key).copy());
            }
        }
    }
}
