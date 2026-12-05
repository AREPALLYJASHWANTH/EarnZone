package com.earnzone.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Baseline JVM unit test verifying EarnZone package configuration.
 */
public class ExampleUnitTest {

    @Test
    public void applicationPackage_matchesExpected() {
        assertEquals("com.earnzone.app", ExampleUnitTest.class.getPackage().getName());
    }
}
