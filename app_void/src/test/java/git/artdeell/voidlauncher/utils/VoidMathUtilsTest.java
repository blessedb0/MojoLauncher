package git.artdeell.voidlauncher.utils;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class VoidMathUtilsTest {
    @Test
    public void mapConvertsBetweenRanges() {
        assertEquals(50.0f, VoidMathUtils.map(5.0f, 0.0f, 10.0f, 0.0f, 100.0f), 0.0001f);
    }

    @Test
    public void distanceUsesEuclideanMetric() {
        assertEquals(5.0f, VoidMathUtils.dist(0.0f, 0.0f, 3.0f, 4.0f), 0.0001f);
        assertEquals(5.0f, VoidMathUtils.dist(3.0f, 4.0f), 0.0001f);
    }

    @Test
    public void findNearestPositiveReturnsSmallestValueAtOrAboveTarget() {
        VoidMathUtils.RankedValue<Integer> result = VoidMathUtils.findNearestPositive(
                10, Arrays.asList(17, 4, 13, 10, 22),
                new VoidMathUtils.ValueProvider<Integer>() {
                    @Override
                    public int getValue(Integer value) {
                        return value;
                    }
                });

        assertEquals(Integer.valueOf(10), result.value);
        assertEquals(0, result.rank);
    }

    @Test
    public void findNearestPositiveReturnsSmallestPositiveOffset() {
        VoidMathUtils.RankedValue<Integer> result = VoidMathUtils.findNearestPositive(
                10, Arrays.asList(17, 4, 13, 22),
                new VoidMathUtils.ValueProvider<Integer>() {
                    @Override
                    public int getValue(Integer value) {
                        return value;
                    }
                });

        assertEquals(Integer.valueOf(13), result.value);
        assertEquals(3, result.rank);
    }

    @Test
    public void findNearestPositiveReturnsNullWhenNoCandidateExists() {
        VoidMathUtils.RankedValue<Integer> result = VoidMathUtils.findNearestPositive(
                20, Arrays.asList(4, 13, 19),
                new VoidMathUtils.ValueProvider<Integer>() {
                    @Override
                    public int getValue(Integer value) {
                        return value;
                    }
                });

        assertNull(result);
    }

    @Test
    public void objectMinHandlesNullAndChoosesLowestValue() {
        VoidMathUtils.ValueProvider<Integer> provider = new VoidMathUtils.ValueProvider<Integer>() {
            @Override
            public int getValue(Integer value) {
                return value;
            }
        };

        assertSame(Integer.valueOf(7), VoidMathUtils.objectMin(null, 7, provider));
        assertEquals(Integer.valueOf(3), VoidMathUtils.objectMin(7, 3, provider));
    }
}
