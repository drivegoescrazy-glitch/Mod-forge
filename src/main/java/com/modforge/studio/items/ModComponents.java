package com.modforge.studio.items;

import com.modforge.studio.ModForgeStudio;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import com.mojang.serialization.Codec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Data components owned by the mod. */
public final class ModComponents {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ModForgeStudio.MODID);

    /**
     * The authored item id ({@code ruby_sword}) carried by a pooled item stack. The pool slot
     * supplies the model/texture, this component supplies identity, name, rarity and behaviour.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> ITEM_ID =
            COMPONENTS.register("item_id", () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                    .build());

    private ModComponents() {
    }
}
