package com.divinebeast.divinebeast.item;

import com.divinebeast.divinebeast.DivineBeastMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** 第 1 批新增的三个状态效果（情绪激昂 / 虚粒静滞 / 实粒亲和）。 */
public final class ModEffects {

    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, DivineBeastMod.MOD_ID);

    /** 情绪激昂：虚粒功率短时间提升（虚粒系药剂） */
    public static final RegistryObject<MobEffect> EMOTION_SURGE =
            EFFECTS.register("emotion_surge", () -> new SimpleEffect(MobEffectCategory.BENEFICIAL, 0xE0379B));
    /** 虚粒静滞：压制虚粒、稳定情绪（压回收程序） */
    public static final RegistryObject<MobEffect> VOID_STILL =
            EFFECTS.register("void_still", () -> new SimpleEffect(MobEffectCategory.BENEFICIAL, 0x3A6EA5));
    /** 实粒亲和：更易调动实界粒子 */
    public static final RegistryObject<MobEffect> REAL_AFFINITY =
            EFFECTS.register("real_affinity", () -> new SimpleEffect(MobEffectCategory.BENEFICIAL, 0xD8C05A));

    private ModEffects() {
    }

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }

    private static final class SimpleEffect extends MobEffect {
        private SimpleEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
