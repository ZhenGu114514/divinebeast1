package com.divinebeast.divinebeast.client;

import com.divinebeast.divinebeast.DivineBeastMod;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 第 18 批：给本模组所有物品补全提示——
 * <ul>
 *   <li>没有自定义 tooltip 的物品显示「用途/效果」说明；</li>
 *   <li>装备类自动显示数值：防御值、盔甲韧性、击退抗性、攻击伤害、攻击速度、生命上限、幸运；</li>
 *   <li>食物类自动显示：回复饱食度、饱和度；</li>
 *   <li>饰品（{@code NewCurios}）显示其固定属性加成。</li>
 * </ul>
 */
public final class ItemTooltipHandler {

    /** 5 个第 1 批饰品的固定属性加成（与 NewCurios 中的数值一一对应）。 */
    private static final Map<String, String> CURIO_BONUS = new LinkedHashMap<>();

    static {
        CURIO_BONUS.put("emotion_resonator", "tooltip.divinebeast.curio.emotion_resonator");
        CURIO_BONUS.put("recycle_suppressor", "tooltip.divinebeast.curio.recycle_suppressor");
        CURIO_BONUS.put("myth_relic", "tooltip.divinebeast.curio.myth_relic");
        CURIO_BONUS.put("void_sea_bottle", "tooltip.divinebeast.curio.void_sea_bottle");
        CURIO_BONUS.put("supreme_love", "tooltip.divinebeast.curio.supreme_love");
    }

    private ItemTooltipHandler() {
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(ItemTooltipHandler::onItemTooltip);
    }

    private static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null || !DivineBeastMod.MOD_ID.equals(id.getNamespace())) {
            return;
        }
        List<Component> tooltip = event.getToolTip();
        String path = id.getPath();

        // 1) 用途 / 效果说明（DivineBeastItem 已在 appendHoverText 里显示自己的 desc）
        if (!(stack.getItem() instanceof com.divinebeast.divinebeast.item.DivineBeastItem)) {
            String loreKey = "item.divinebeast." + path + ".lore";
            if (I18n.exists(loreKey)) {
                tooltip.add(Component.translatable(loreKey)
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
            String descKey = "item.divinebeast." + path + ".desc";
            if (I18n.exists(descKey)) {
                tooltip.add(Component.translatable(descKey).withStyle(ChatFormatting.GRAY));
            }
        }
        // 2) 装备数值（护甲值 / 韧性 / 攻击力 / 攻速 / 击退抗性 / 生命 / 幸运）
        appendAttributeStats(stack, tooltip);
        // 3) 食物数值（饱食度 / 饱和度）
        appendFoodStats(stack, tooltip);
        // 4) 饰品固定属性加成
        String bonusKey = CURIO_BONUS.get(path);
        if (bonusKey != null && I18n.exists(bonusKey)) {
            tooltip.add(Component.translatable(bonusKey)
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    private static void appendAttributeStats(ItemStack stack, List<Component> tooltip) {
        Map<Attribute, Double> values = new LinkedHashMap<>();
        Set<java.util.UUID> seen = new LinkedHashSet<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            var modifiers = stack.getAttributeModifiers(slot);
            for (var entry : modifiers.entries()) {
                AttributeModifier modifier = entry.getValue();
                if (!seen.add(modifier.getId())) {
                    continue;
                }
                if (modifier.getOperation() != AttributeModifier.Operation.ADDITION) {
                    continue;
                }
                values.merge(entry.getKey(), modifier.getAmount(), Double::sum);
            }
        }
        for (Map.Entry<Attribute, Double> entry : values.entrySet()) {
            MutableComponent line = statLine(entry.getKey(), entry.getValue());
            if (line != null) {
                tooltip.add(line.withStyle(ChatFormatting.BLUE));
            }
        }
    }

    private static MutableComponent statLine(Attribute attribute, double value) {
        if (value == 0.0D) {
            return null;
        }
        if (attribute == Attributes.ARMOR) {
            return Component.translatable("tooltip.divinebeast.stat.armor", fmt(value));
        }
        if (attribute == Attributes.ARMOR_TOUGHNESS) {
            return Component.translatable("tooltip.divinebeast.stat.toughness", fmt(value));
        }
        if (attribute == Attributes.KNOCKBACK_RESISTANCE) {
            return Component.translatable("tooltip.divinebeast.stat.knockback", fmt(value * 100.0D));
        }
        if (attribute == Attributes.ATTACK_DAMAGE) {
            return Component.translatable("tooltip.divinebeast.stat.attack_damage", fmt(value));
        }
        if (attribute == Attributes.ATTACK_SPEED) {
            return Component.translatable("tooltip.divinebeast.stat.attack_speed", fmt(value));
        }
        if (attribute == Attributes.MAX_HEALTH) {
            return Component.translatable("tooltip.divinebeast.stat.max_health", fmt(value));
        }
        if (attribute == Attributes.LUCK) {
            return Component.translatable("tooltip.divinebeast.stat.luck", fmt(value));
        }
        return null;
    }

    private static void appendFoodStats(ItemStack stack, List<Component> tooltip) {
        FoodProperties food = stack.getFoodProperties(Minecraft.getInstance().player);
        if (food == null || food.getNutrition() <= 0) {
            return;
        }
        tooltip.add(Component.translatable("tooltip.divinebeast.stat.hunger",
                fmt(food.getNutrition())).withStyle(ChatFormatting.GOLD));
        if (food.getSaturationModifier() > 0.0F) {
            tooltip.add(Component.translatable("tooltip.divinebeast.stat.saturation",
                    fmt(food.getNutrition() * food.getSaturationModifier() * 2.0D))
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    private static String fmt(double value) {
        double rounded = Math.rint(value);
        if (Math.abs(value - rounded) < 1.0E-4D) {
            return String.format(Locale.ROOT, "%.0f", value);
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
