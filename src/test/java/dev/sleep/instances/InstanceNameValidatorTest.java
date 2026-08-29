package dev.sleep.instances;

import dev.sleep.instances.service.InstanceNameValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class InstanceNameValidatorTest {
    @Test void trimsAndAcceptsUnicode() { assertEquals("Mundo João 世界", InstanceNameValidator.normalize("  Mundo João 世界  ")); }
    @Test void rejectsEmpty() { assertThrows(IllegalArgumentException.class, () -> InstanceNameValidator.normalize("   ")); }
}
