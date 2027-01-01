package com.antonio.thorhalo.core;
import java.util.LinkedHashMap; import java.util.Map;
/** id/name/description plus tweak id -> value. Only tweaks the Optimizer lists as supported are applied. */
public final class Preset {
    public String id, name, description; public boolean builtIn;
    public final Map<String,String> values = new LinkedHashMap<>();
}
