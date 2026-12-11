package org.kylepitcock.legacyconnector.compat.mekanism;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceKey;

/**
 * Mekanism 10.4 (1.20.1) chemical API over the native 10.7 (1.21.1) build: the four chemical types merged into one
 * {@code Chemical} registry, so the old registry-name fields ({@code GAS_REGISTRY_NAME} and friends, read by mods to create
 * their {@code DeferredRegister}) are answered with {@code CHEMICAL_REGISTRY_NAME}. The type and builder classes are renamed
 * by {@code lib-classes.tsv}; Mekanism is no compile dependency of the layer, so the field is read reflectively. When the pack
 * carries the 1.20.1 Mekanism jar instead of the native build, the field of the old name is the right answer and is returned
 * as it stands.
 */
public final class MekanismCompat {
    private static final Map<String, ResourceKey<?>> REGISTRY_NAMES = new ConcurrentHashMap<>();

    private MekanismCompat() {}

    /** {@code MekanismAPI.<oldName>}: the merged chemical registry name on 10.7, the field itself on the 1.20.1 build. */
    public static ResourceKey<?> registryName(String oldName) {
        return REGISTRY_NAMES.computeIfAbsent(oldName, MekanismCompat::readRegistryName);
    }

    private static ResourceKey<?> readRegistryName(String oldName) {
        try {
            Class<?> api = Class.forName("mekanism.api.MekanismAPI", true, MekanismCompat.class.getClassLoader());
            try {
                return (ResourceKey<?>) api.getField("CHEMICAL_REGISTRY_NAME").get(null);
            } catch (NoSuchFieldException merged) {
                return (ResourceKey<?>) api.getField(oldName).get(null);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("MekanismAPI." + oldName + " cannot be read; is Mekanism installed?", e);
        }
    }
}
