package probe;

import in.dragonbra.javasteam.depotdownloader.DepotDownloader;
import in.dragonbra.javasteam.enums.EWorkshopFileType;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

/**
 * Fallback for unpatched JavaSteam 1.8.0: EWorkshopFileType.from(0) returns First while the supported
 * set only contains Community, so items that omit file_type are silently skipped.
 * The Workshop Manager fork (1.8.0-wm1) already ships this fix; this class turns into a no-op there.
 */
public final class WorkshopPatch {
    private WorkshopPatch() {}

    @SuppressWarnings("unchecked")
    public static void ensureFileTypesSupported() {
        try {
            Field f = DepotDownloader.class.getDeclaredField("SupportedWorkshopFileTypes");
            f.setAccessible(true);
            Set<EWorkshopFileType> current = (Set<EWorkshopFileType>) f.get(null);
            if (current.contains(EWorkshopFileType.First)) {
                System.out.println("[probe] JavaSteam fork already supports EWorkshopFileType.First");
                return;
            }
            applyUnsafePatch(f, current);
        } catch (NoSuchFieldException e) {
            System.out.println("[probe] SupportedWorkshopFileTypes not found; assuming fork without this patch needed");
        } catch (Throwable t) {
            System.out.println("[probe] WARNING: could not patch SupportedWorkshopFileTypes: " + t);
        }
    }

    @SuppressWarnings("unchecked")
    private static void applyUnsafePatch(Field f, Set<EWorkshopFileType> current) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field uf = unsafeClass.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        Object unsafe = uf.get(null);

        Object base = unsafeClass.getMethod("staticFieldBase", Field.class).invoke(unsafe, f);
        long offset = (Long) unsafeClass.getMethod("staticFieldOffset", Field.class).invoke(unsafe, f);
        Method putObject = unsafeClass.getMethod("putObject", Object.class, long.class, Object.class);

        Set<EWorkshopFileType> patched = new HashSet<>(current);
        patched.add(EWorkshopFileType.First);
        putObject.invoke(unsafe, base, offset, patched);
        System.out.println("[probe] patched SupportedWorkshopFileTypes (+First): " + patched);
    }
}
