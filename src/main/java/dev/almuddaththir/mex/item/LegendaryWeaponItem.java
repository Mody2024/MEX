package dev.almuddaththir.mex.item;

import dev.almuddaththir.mex.weapon.LegendaryWeapon;
import dev.almuddaththir.mex.weapon.WeaponFamily;
import dev.almuddaththir.mex.weapon.WeaponStats;
import java.util.List;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Rarity;
import net.minecraft.item.UseAction;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.ActionResult;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/**
 * A legendary MEX weapon: a {@link MexMeleeWeaponItem} with a fixed identity, lore, and a
 * real always-on ability resolved on the logical server.
 */
public class LegendaryWeaponItem extends MexMeleeWeaponItem {
    private final LegendaryWeapon legendary;
    /** Counter used by the quake ability (every third hit). */
    private int swingCounter;

    public LegendaryWeaponItem(LegendaryWeapon legendary, WeaponStats baseStats) {
        super(legendary.family, dev.almuddaththir.mex.item.MexItemTier.forMaterial(legendary.material),
            baseStats);
        this.legendary = legendary;
    }

    public LegendaryWeapon getLegendary() {
        return legendary;
    }

    @Override
    public Rarity getRarity(ItemStack stack) {
        return Rarity.EPIC;
    }

    @Override
    public boolean getIsRepairable(ItemStack stack, ItemStack material) {
        return material.getItem() == itemForMaterial(legendary.material)
            || super.getIsRepairable(stack, material);
    }

    private Item itemForMaterial(dev.almuddaththir.mex.material.MexMaterial material) {
        switch (material) {
            case BRONZE: return dev.almuddaththir.mex.registry.MexItems.BRONZE_INGOT.get();
            case STEEL: return dev.almuddaththir.mex.registry.MexItems.STEEL_INGOT.get();
            case COPPER: return dev.almuddaththir.mex.registry.MexItems.COPPER_INGOT.get();
            case DIAMOND: return net.minecraft.item.Items.DIAMOND;
            case NETHERITE: return net.minecraft.item.Items.NETHERITE_INGOT;
            case GOLD: return net.minecraft.item.Items.GOLD_INGOT;
            case IRON: return net.minecraft.item.Items.IRON_INGOT;
            default: return net.minecraft.item.Items.STICK;
        }
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.SPEAR;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, PlayerEntity player, Hand hand) {
        ActionResult<ItemStack> result = super.onItemRightClick(world, player, hand);
        if (!world.isRemote) {
            swingCounter++;
            if (swingCounter % 3 == 0) {
                triggerPassiveAura(world, player);
            }
        }
        return result;
    }

    /** Finds the melee target the ability should apply to (closest hostile in reach). */
    private LivingEntity findStruckTarget(PlayerEntity player) {
        LivingEntity best = null;
        double bestDistance = 16.0D;
        net.minecraft.util.math.vector.Vector3d look = player.getLookVec();
        for (LivingEntity candidate : player.world.getEntitiesWithinAABB(LivingEntity.class,
                player.getBoundingBox().grow(4.5D))) {
            if (candidate == player || !candidate.isAlive()
                || candidate instanceof PlayerEntity) {
                continue;
            }
            net.minecraft.util.math.vector.Vector3d offset = candidate.getPositionVec()
                .subtract(player.getPositionVec()).normalize();
            if (offset.dotProduct(look) < 0.55D) {
                continue;
            }
            double distance = player.getDistanceSq(candidate);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    /** Fires the ability's ambient trigger, used for charge/aura style effects. */
    private void triggerPassiveAura(World world, PlayerEntity player) {
        if (legendary.ability == LegendaryWeapon.Ability.VOIDSTEP) {
            player.addPotionEffect(new EffectInstance(Effects.SPEED, 40, 0));
        }
    }

    @Override
    public void applyStrikeModifiers(ItemStack stack, LivingEntity attacker) {
        if (!(attacker instanceof PlayerEntity)) {
            return;
        }
        PlayerEntity player = (PlayerEntity) attacker;
        World world = player.world;
        if (world.isRemote) {
            return;
        }
        // Auras and self-buffs are part of the swing itself, so they fire before (and even
        // without) a target. They used to be skipped entirely when no mob was in front.
        triggerPassiveAura(world, player);
        LivingEntity target = findStruckTarget(player);
        if (target == null) {
            return;
        }
        switch (legendary.ability) {
            case CHAIN_LIGHTNING:
                chainLightning(world, player, target);
                break;
            case EMBER_EDGE:
                target.setFire(4);
                break;
            case BLOODRUSH:
                if (target.getHealth() <= 0.0F || !target.isAlive()) {
                    player.addPotionEffect(new EffectInstance(Effects.SPEED, 100, 1));
                    player.addPotionEffect(new EffectInstance(Effects.STRENGTH, 100, 0));
                }
                break;
            case EVERLASTING:
                if (stack.getDamage() > 0) {
                    stack.setDamage(stack.getDamage() - 1);
                }
                break;
            case FIRST_STRIKE:
                if (target.getHealth() >= target.getMaxHealth() - 0.01F) {
                    target.attackEntityFrom(DamageSource.causePlayerDamage(player), 4.0F);
                }
                break;
            case QUAKE:
                swingCounter++;
                if (swingCounter % 3 == 0) {
                    quake(world, player);
                }
                break;
            case BINDING:
                target.addPotionEffect(new EffectInstance(Effects.SLOWNESS, 40, 3));
                target.addPotionEffect(new EffectInstance(Effects.JUMP_BOOST, 40, 128));
                break;
            case VOIDSTEP:
                player.addPotionEffect(new EffectInstance(Effects.SPEED, 60, 1));
                break;
            default:
                break;
        }
    }

    private void chainLightning(World world, PlayerEntity source, LivingEntity first) {
        int chains = 0;
        for (LivingEntity nearby : world.getEntitiesWithinAABB(LivingEntity.class,
            first.getBoundingBox().grow(4.0D))) {
            if (chains >= 2 || nearby == source || nearby == first || !nearby.isAlive()
                || nearby instanceof PlayerEntity) {
                continue;
            }
            nearby.attackEntityFrom(DamageSource.causePlayerDamage(source), 2.5F);
            world.playSound(null, nearby.getPosition(), SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT,
                SoundCategory.PLAYERS, 0.35F, 1.6F);
            chains++;
        }
    }

    private void quake(World world, PlayerEntity player) {
        for (LivingEntity nearby : world.getEntitiesWithinAABB(LivingEntity.class,
            new AxisAlignedBB(player.getPosition()).grow(3.5D))) {
            if (nearby == player || !nearby.isAlive() || nearby instanceof PlayerEntity) {
                continue;
            }
            nearby.attackEntityFrom(DamageSource.causePlayerDamage(player), 3.0F);
            nearby.applyKnockback(0.6F, player.getPosX() - nearby.getPosX(),
                player.getPosZ() - nearby.getPosZ());
        }
        world.playSound(null, player.getPosition(), SoundEvents.BLOCK_ANVIL_LAND,
            SoundCategory.PLAYERS, 0.6F, 0.6F);
    }

    @Override
    public void addInformation(ItemStack stack, World world, List<ITextComponent> tooltip,
                               ITooltipFlag flag) {
        super.addInformation(stack, world, tooltip, flag);
        tooltip.add(new TranslationTextComponent(legendary.abilityKey).mergeStyle(TextFormatting.GOLD));
        tooltip.add(new TranslationTextComponent(legendary.loreKey)
            .mergeStyle(TextFormatting.DARK_PURPLE, TextFormatting.ITALIC));
        tooltip.add(new StringTextComponent(TextFormatting.DARK_GRAY + "MEX legendary")
            .mergeStyle(TextFormatting.DARK_GRAY));
    }

    @Override
    public boolean hasEffect(ItemStack stack) {
        return true;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged;
    }

    /** Unused hook kept for parity with the family API. */
    protected WeaponFamily family() {
        return legendary.family;
    }
}
