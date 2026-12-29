package com.palladiumgrab.ability;

import com.palladiumgrab.PalladiumGrab;
import net.threetag.palladium.condition.ConditionSerializer;
import net.threetag.palladium.power.ability.Ability;
import net.threetag.palladiumcore.registry.DeferredRegister;
import net.threetag.palladiumcore.registry.RegistrySupplier;

public class GrabAbilities {

    private static final DeferredRegister<Ability> ABILITIES = DeferredRegister.create(PalladiumGrab.MOD_ID, Ability.REGISTRY);
    private static final DeferredRegister<ConditionSerializer> CONDITIONS = DeferredRegister.create(PalladiumGrab.MOD_ID, ConditionSerializer.REGISTRY);

    public static final RegistrySupplier<Ability> GRAB = ABILITIES.register("grab", GrabAbility::new);
    public static final RegistrySupplier<Ability> PUSH = ABILITIES.register("push", PushAbility::new);
    public static final RegistrySupplier<Ability> ATTACK = ABILITIES.register("attack", AttackAbility::new);
    public static final RegistrySupplier<Ability> SLAM = ABILITIES.register("slam", SlamAbility::new);
    public static final RegistrySupplier<Ability> HOLD_DISTANCE = ABILITIES.register("hold_distance", HoldDistanceAbility::new);
    public static final RegistrySupplier<Ability> STRUGGLE = ABILITIES.register("struggle", StruggleAbility::new);

    public static final RegistrySupplier<ConditionSerializer> HOLDING_SOMEONE = CONDITIONS.register("holding_someone", HoldingSomeoneCondition.Serializer::new);
    public static final RegistrySupplier<ConditionSerializer> BEING_HELD = CONDITIONS.register("being_held", BeingHeldCondition.Serializer::new);
    public static final RegistrySupplier<ConditionSerializer> CHARGING = CONDITIONS.register("charging", ChargingCondition.Serializer::new);

    public static void register() {
        ABILITIES.register();
        CONDITIONS.register();
    }
}
