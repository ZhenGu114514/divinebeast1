package com.divinebeast.divinebeast.boss;

import com.divinebeast.divinebeast.DivineBeastMod;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 三个中立 boss 的实体注册。
 *
 * <p>『我』(self_boss) / 『兽』(beast_boss) / 『祂』(he_boss)，都使用 Steve 模型与皮肤
 * （客户端渲染见 {@code client/BossRenderer}），中立：被玩家攻击前完全不动。
 *
 * <p>实体类别用 {@link MobCategory#MISC}：不参与自然刷怪、不被生物容量上限统计，
 * 也不会因为离玩家远而消失（另外构造里还调用了 {@code setPersistenceRequired()}）。
 */
public final class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, DivineBeastMod.MOD_ID);

    /** 『我』：主世界 1000 格外，泥土台面 */
    public static final RegistryObject<EntityType<SelfBoss>> SELF_BOSS = ENTITY_TYPES.register("self_boss",
            () -> EntityType.Builder.of(SelfBoss::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build("divinebeast:self_boss"));

    /** 『兽』：地狱 1000 格外，下界岩台面 */
    public static final RegistryObject<EntityType<BeastBoss>> BEAST_BOSS = ENTITY_TYPES.register("beast_boss",
            () -> EntityType.Builder.of(BeastBoss::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build("divinebeast:beast_boss"));

    /** 『祂』：末地 1000 格外，末地石台面 */
    public static final RegistryObject<EntityType<HeBoss>> HE_BOSS = ENTITY_TYPES.register("he_boss",
            () -> EntityType.Builder.of(HeBoss::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build("divinebeast:he_boss"));

    /** 第 3 批：三柱神（智慧 / 生命 / 混沌 三阶段 BOSS） */
    public static final RegistryObject<EntityType<PillarGod>> PILLAR_GOD = ENTITY_TYPES.register("pillar_god",
            () -> EntityType.Builder.of(PillarGod::new, MobCategory.MISC)
                    .sized(0.7F, 2.1F)
                    .clientTrackingRange(10)
                    .build("divinebeast:pillar_god"));

    /** 第 5 批：镜像主角（时间机器第 10 次跳跃后出现） */
    public static final RegistryObject<EntityType<MirrorBoss>> MIRROR_BOSS = ENTITY_TYPES.register("mirror_boss",
            () -> EntityType.Builder.of(MirrorBoss::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build("divinebeast:mirror_boss"));

    /** 第 7 批：原初黑洞意识 / 超脱者 / 至高神 */
    public static final RegistryObject<EntityType<BlackHoleBoss>> BLACK_HOLE_BOSS =
            ENTITY_TYPES.register("black_hole_boss",
                    () -> EntityType.Builder.of(BlackHoleBoss::new, MobCategory.MISC)
                            .sized(0.8F, 2.2F)
                            .clientTrackingRange(10)
                            .build("divinebeast:black_hole_boss"));
    public static final RegistryObject<EntityType<TranscenderBoss>> TRANSCENDER_BOSS =
            ENTITY_TYPES.register("transcender_boss",
                    () -> EntityType.Builder.of(TranscenderBoss::new, MobCategory.MISC)
                            .sized(0.6F, 1.8F)
                            .clientTrackingRange(10)
                            .build("divinebeast:transcender_boss"));
    public static final RegistryObject<EntityType<SupremeBoss>> SUPREME_BOSS =
            ENTITY_TYPES.register("supreme_boss",
                    () -> EntityType.Builder.of(SupremeBoss::new, MobCategory.MISC)
                            .sized(0.7F, 2.0F)
                            .clientTrackingRange(10)
                            .build("divinebeast:supreme_boss"));

    // ---- 第 22 批：三柱神新流程（混沌 → 生命 → 智慧 → 创生者）----
    public static final RegistryObject<EntityType<ChaosGod>> CHAOS_GOD =
            ENTITY_TYPES.register("chaos_god",
                    () -> EntityType.Builder.of(ChaosGod::new, MobCategory.MISC)
                            .sized(0.6F, 1.8F)
                            .clientTrackingRange(10)
                            .build("divinebeast:chaos_god"));
    public static final RegistryObject<EntityType<LifeGod>> LIFE_GOD =
            ENTITY_TYPES.register("life_god",
                    () -> EntityType.Builder.of(LifeGod::new, MobCategory.MISC)
                            .sized(0.7F, 2.0F)
                            .clientTrackingRange(10)
                            .build("divinebeast:life_god"));
    public static final RegistryObject<EntityType<WisdomGod>> WISDOM_GOD =
            ENTITY_TYPES.register("wisdom_god",
                    () -> EntityType.Builder.of(WisdomGod::new, MobCategory.MISC)
                            .sized(0.6F, 1.8F)
                            .clientTrackingRange(10)
                            .build("divinebeast:wisdom_god"));
    public static final RegistryObject<EntityType<CreatorBoss>> CREATOR_BOSS =
            ENTITY_TYPES.register("creator_boss",
                    () -> EntityType.Builder.of(CreatorBoss::new, MobCategory.MISC)
                            .sized(1.0F, 2.6F)
                            .clientTrackingRange(10)
                            .build("divinebeast:creator_boss"));

    private ModEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener(ModEntities::onAttributes);
    }

    private static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(SELF_BOSS.get(), DivineBoss.createAttributes(DivineBoss.Kind.SELF).build());
        event.put(BEAST_BOSS.get(), DivineBoss.createAttributes(DivineBoss.Kind.BEAST).build());
        event.put(HE_BOSS.get(), DivineBoss.createAttributes(DivineBoss.Kind.HE).build());
        event.put(PILLAR_GOD.get(), PillarGod.createAttributes().build());
        event.put(MIRROR_BOSS.get(), MirrorBoss.createAttributes().build());
        event.put(BLACK_HOLE_BOSS.get(), BlackHoleBoss.createAttributes().build());
        event.put(TRANSCENDER_BOSS.get(), TranscenderBoss.createAttributes().build());
        event.put(SUPREME_BOSS.get(), SupremeBoss.createAttributes().build());
        event.put(CHAOS_GOD.get(), ChaosGod.createAttributes().build());
        event.put(LIFE_GOD.get(), LifeGod.createAttributes().build());
        event.put(WISDOM_GOD.get(), WisdomGod.createAttributes().build());
        event.put(CREATOR_BOSS.get(), CreatorBoss.createAttributes().build());
    }
}
