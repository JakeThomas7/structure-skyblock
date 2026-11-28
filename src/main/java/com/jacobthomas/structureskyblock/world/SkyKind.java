package com.jacobthomas.structureskyblock.world;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

public enum SkyKind implements StringRepresentable {
    OVERWORLD("overworld"),
    NETHER("nether"),
    END("end");

    public static final Codec<SkyKind> CODEC = StringRepresentable.fromEnum(SkyKind::values);

    private final String name;

    SkyKind(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
