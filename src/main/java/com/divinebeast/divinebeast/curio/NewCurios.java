package com.divinebeast.divinebeast.curio;

import com.divinebeast.divinebeast.item.ModItems;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.CuriosCapability;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurio;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 第 1 批新增的 5 个饰品；第 11 批起每个饰品都附加<b>固定值 + 百分比</b>两种属性加成。
 */
public final class NewCurios {

    private NewCurios() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addGenericListener(ItemStack.class, NewCurios::onAttach);
    }

    private static void onAttach(AttachCapabilitiesEvent<ItemStack> event) {
        ItemStack stack = event.getObject();
        Multimap<Attribute, AttributeModifier> modifiers = modifiersFor(stack.getItem());
        if (modifiers == null) {
            return;
        }
        event.addCapability(CuriosCapability.ID_ITEM, CuriosApi.createCurioProvider(new AttrCurio(modifiers)));
    }

    private static Multimap<Attribute, AttributeModifier> modifiersFor(Item item) {
        if (item == ModItems.EMOTION_RESONATOR.get()) {
            // +4 生命 / +2 攻击，另各 +10%
            return build("emotion_resonator",
                    Attributes.MAX_HEALTH, 4.0D, 0.10D,
                    Attributes.ATTACK_DAMAGE, 2.0D, 0.10D);
        }
        if (item == ModItems.RECYCLE_SUPPRESSOR.get()) {
            // +6 护甲 / +2 生命，另各 +10%
            return build("recycle_suppressor",
                    Attributes.ARMOR, 6.0D, 0.10D,
                    Attributes.MAX_HEALTH, 2.0D, 0.10D);
        }
        if (item == ModItems.MYTH_RELIC.get()) {
            // +6 生命 / +2 幸运，另 +10% 生命
            return build("myth_relic",
                    Attributes.MAX_HEALTH, 6.0D, 0.10D,
                    Attributes.LUCK, 2.0D, 0.0D);
        }
        if (item == ModItems.VOID_SEA_BOTTLE.get()) {
            // +2 生命 / +10% 击退抗性，另 +10% 生命
            return build("void_sea_bottle",
                    Attributes.MAX_HEALTH, 2.0D, 0.10D,
                    Attributes.KNOCKBACK_RESISTANCE, 0.1D, 0.10D);
        }
        if (item == ModItems.SUPREME_LOVE.get()) {
            // +10 生命 / +4 护甲，另各 +15%
            return build("supreme_love",
                    Attributes.MAX_HEALTH, 10.0D, 0.15D,
                    Attributes.ARMOR, 4.0D, 0.15D);
        }
        return null;
    }

    private static Multimap<Attribute, AttributeModifier> build(String key,
                                                               Attribute attr1, double flat1, double percent1,
                                                               Attribute attr2, double flat2, double percent2) {
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        addModifier(builder, key + "_a", attr1, flat1, percent1);
        addModifier(builder, key + "_b", attr2, flat2, percent2);
        return builder.build();
    }

    private static void addModifier(ImmutableMultimap.Builder<Attribute, AttributeModifier> builder,
                                    String key, Attribute attribute, double flat, double percent) {
        if (Math.abs(flat) > 1.0E-6D) {
            builder.put(attribute, new AttributeModifier(uuid(key + "_flat"),
                    "divinebeast_" + key + "_flat", flat, AttributeModifier.Operation.ADDITION));
        }
        if (Math.abs(percent) > 1.0E-6D) {
            builder.put(attribute, new AttributeModifier(uuid(key + "_pct"),
                    "divinebeast_" + key + "_pct", percent,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    private static UUID uuid(String key) {
        return UUID.nameUUIDFromBytes(("divinebeast/" + key).getBytes(StandardCharsets.UTF_8));
    }

    /** 只提供属性加成的 Curio 实现。 */
    private static final class AttrCurio implements ICurio {

        private final Multimap<Attribute, AttributeModifier> modifiers;

        private AttrCurio(Multimap<Attribute, AttributeModifier> modifiers) {
            this.modifiers = modifiers;
        }

        @Override
        public ItemStack getStack() {
            return ItemStack.EMPTY;
        }

        @Override
        public Multimap<Attribute, AttributeModifier> getAttributeModifiers(SlotContext slotContext, UUID uuid) {
            return modifiers;
        }
    }
}
