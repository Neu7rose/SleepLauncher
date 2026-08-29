package dev.sleep.java;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class JavaVersionParserTest {
    @Test void java8() { assertEquals(8, JavaVersionParser.major("1.8.0_441")); }
    @Test void java17() { assertEquals(17, JavaVersionParser.major("17.0.14")); }
    @Test void java21() { assertEquals(21, JavaVersionParser.major("21.0.6+7")); }
}
