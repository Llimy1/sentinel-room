package com.sentinelroom.incident.application;

import org.springframework.stereotype.Service;

@Service
public class GreetingService {

    public String buildGreeting(String userName) {
        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException("userName must not be blank");
        }

        return "Hello, " + userName.trim().toUpperCase() + "!";
    }
}
