package org.kylepitcock.legacyconnector.loader.resource.compat;

import com.google.gson.JsonObject;
import org.kylepitcock.legacyconnector.loader.resource.DataConverter1201;

/**
 * Recipe JSON of a native library whose own format changed between its 1.20.1 and 1.21.1 builds: a legacy mod's
 * data written against the old build has to be read by the new one, the data-side counterpart of the library
 * class bridges in the {@code lib-*.tsv} tables. Each library's converter lives in this package.
 */
public final class LibraryRecipes1201 {
    private LibraryRecipes1201() {}

    public static boolean handles(String type) {
        return MekanismRecipes1201.handles(type);
    }

    public static void convert(JsonObject o, String type, DataConverter1201.Ctx c) {
        if (MekanismRecipes1201.handles(type)) MekanismRecipes1201.convert(o, type, c);
    }
}
