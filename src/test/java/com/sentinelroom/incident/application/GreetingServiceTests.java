package com.sentinelroom.incident.application;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GreetingServiceTests {

    private final GreetingService greetingService = new GreetingService();

    @Test
    void buildGreeting_returnsUppercaseGreeting_whenNameIsValid() {
        String result = greetingService.buildGreeting("claude");

        assertEquals("Hello, CLAUDE!", result);
    }

    @Test
    void buildGreeting_throwsIllegalArgumentException_whenNameIsNull() {
        assertThrows(IllegalArgumentException.class, () -> greetingService.buildGreeting(null));
    }

    @Test
    void buildGreeting_throwsIllegalArgumentException_whenNameIsBlank() {
        assertThrows(IllegalArgumentException.class, () -> greetingService.buildGreeting("   "));
    }
}
