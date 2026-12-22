package com.climbinggloves;

/** drain: расход сил. rain/cold/heat: штраф (1.0 = нет). ice: множитель на льду. */
public enum GloveType {
    WOOL("wool_gloves", 80, 1.00f, 1.9f, 1.0f, 1.4f, 2.8f),
    LEATHER("leather_gloves", 180, 0.85f, 1.4f, 1.3f, 1.1f, 2.5f),
    RUBBER("rubber_gloves", 220, 0.85f, 1.0f, 1.5f, 1.6f, 2.2f),
    FUR("fur_gloves", 200, 0.95f, 1.5f, 0.9f, 1.9f, 2.4f),
    SPIKED("spiked_gloves", 350, 0.95f, 1.2f, 1.3f, 1.2f, 1.0f),
    MUD("mud_hands", 60, 0.75f, 2.5f, 1.3f, 0.9f, 2.6f);

    public final String id;
    public final int durability;

    /** Запас сил перчаток. */
    public float stamina() {
        return switch (this) {
            case WOOL -> 80; case LEATHER -> 110; case RUBBER -> 100;
            case FUR -> 120; case SPIKED -> 140; case MUD -> 90;
        };
    }
    public final float drain, rain, cold, heat, ice;

    GloveType(String id, int durability, float drain, float rain, float cold, float heat, float ice) {
        this.id = id;
        this.durability = durability;
        this.drain = drain;
        this.rain = rain;
        this.cold = cold;
        this.heat = heat;
        this.ice = ice;
    }
}
