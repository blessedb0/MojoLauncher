package git.artdeell.voidlauncher.utils;

import java.util.List;

/** VOID-owned mathematical helpers, independent from launcher-specific classes. */
public final class VoidMathUtils {
    private VoidMathUtils() {}

    public static float map(float x, float inMin, float inMax, float outMin, float outMax) {
        return (x - inMin) * (outMax - outMin) / (inMax - inMin) + outMin;
    }

    /** Returns the distance between two points. */
    public static float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x2 - x1, y2 - y1);
    }

    public static float dist(float dx, float dy) {
        return (float) Math.hypot(dx, dy);
    }

    /** Finds the object with the smallest non-negative distance above targetValue. */
    public static <T> RankedValue<T> findNearestPositive(
            int targetValue, List<T> objects, ValueProvider<T> valueProvider) {
        int delta = Integer.MAX_VALUE;
        T selectedObject = null;
        for (T object : objects) {
            int objectValue = valueProvider.getValue(object);
            if (objectValue < targetValue) continue;
            int currentDelta = objectValue - targetValue;
            if (currentDelta == 0) return new RankedValue<>(object, 0);
            if (currentDelta >= delta) continue;
            selectedObject = object;
            delta = currentDelta;
        }
        return selectedObject == null ? null : new RankedValue<>(selectedObject, delta);
    }

    public interface ValueProvider<T> {
        int getValue(T object);
    }

    public static final class RankedValue<T> {
        public final T value;
        public final int rank;

        public RankedValue(T value, int rank) {
            this.value = value;
            this.rank = rank;
        }
    }

    /** Returns the non-null object with the lowest provided value. */
    public static <T> T objectMin(T object1, T object2, ValueProvider<T> valueProvider) {
        if (object1 == null) return object2;
        if (object2 == null) return object1;
        return valueProvider.getValue(object1) <= valueProvider.getValue(object2)
                ? object1 : object2;
    }
}
