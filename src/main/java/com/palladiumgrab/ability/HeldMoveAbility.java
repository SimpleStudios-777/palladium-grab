package com.palladiumgrab.ability;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.threetag.palladium.power.IPowerHolder;
import net.threetag.palladium.power.ability.Ability;
import net.threetag.palladium.power.ability.AbilityInstance;

/** Something that can only be done to a held victim, once or for as long as the key is down. */
abstract class HeldMoveAbility extends Ability {

    @Override
    public final void tick(LivingEntity entity, AbilityInstance entry, IPowerHolder holder, boolean enabled) {
        if (!(entity instanceof ServerPlayer player)) {
            return;
        }
        if (!entry.isUnlocked()) {
            // Palladium ignores a key that is let go while the ability is locked. Without this, punching until the victim
            // breaks free would start punching by itself on the next grab.
            entry.keyPressed = false;
        } else if (enabled) {
            this.use(player, entry);
        }
    }

    protected abstract void use(ServerPlayer player, AbilityInstance entry);
}
