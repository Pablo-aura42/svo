package com.svo.mod.entity;

/**
 * Тип атаки, выбранный для приказа юниту.
 */
public enum AttackMode {
    /** Автоматически: огнестрел, если у юнита есть ствол TACZ, иначе ближний бой. */
    AUTO,
    /** Только ближний бой. */
    MELEE,
    /** Огнестрел (если ствола нет — откат к ближнему бою). */
    RANGED;

    public static AttackMode byOrdinal(int ordinal) {
        AttackMode[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : AUTO;
    }
}
