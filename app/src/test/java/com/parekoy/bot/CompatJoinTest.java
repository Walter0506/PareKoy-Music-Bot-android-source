package com.parekoy.bot;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * 2.20.21: String.join only exists from Android 8, and every call to it closed the app on
 * Android 7. These check the replacement gives exactly what String.join gave.
 */
public class CompatJoinTest {

    @Test public void aListJoinsTheWayStringJoinDid() {
        assertEquals("a, b, c", Compat.join(", ", Arrays.asList("a", "b", "c")));
        assertEquals("a, b, c", String.join(", ", Arrays.asList("a", "b", "c")));
    }

    @Test public void anArrayJoinsTheWayStringJoinDid() {
        String[] parts = {"x", "y", "z"};
        assertEquals("x|y|z", Compat.join("|", parts));
        assertEquals("x|y|z", String.join("|", parts));
    }

    @Test public void oneItemIsItself() {
        assertEquals("only", Compat.join(", ", Collections.singletonList("only")));
        assertEquals("only", Compat.join(", ", new String[]{"only"}));
    }

    @Test public void anEmptyListIsEmpty() {
        assertEquals("", Compat.join(", ", new ArrayList<String>()));
        assertEquals("", Compat.join(", ", new String[0]));
    }

    @Test public void nothingIsNotACrash() {
        assertEquals("", Compat.join(", ", (List<String>) null));
        assertEquals("", Compat.join(", ", (String[]) null));
    }

    @Test public void theEmptySeparatorConcatenates() {
        List<String> nums = new ArrayList<>();
        nums.add("1");
        nums.add("2");
        nums.add("3");
        assertEquals("123", Compat.join("", nums));
        assertEquals("123", String.join("", nums));
    }

    @Test public void aNullItemReadsAsNullLikeStringJoin() {
        assertEquals("a, null", Compat.join(", ", Arrays.asList("a", null)));
        assertEquals("a, null", String.join(", ", Arrays.asList("a", null)));
    }
}
