package com.palladiumgrab.ability;

import net.threetag.palladium.util.property.EnumPalladiumProperty;

import java.util.Locale;

/** Lets power files write "telekinesis" for TELEKINESIS. */
class LowercaseEnumProperty<T extends Enum<T>> extends EnumPalladiumProperty<T> {

    private final Class<T> type;

    LowercaseEnumProperty(String key, Class<T> type) {
        super(key);
        this.type = type;
    }

    @Override
    public T[] getValues() {
        return this.type.getEnumConstants();
    }

    @Override
    public String getNameFromEnum(T value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
