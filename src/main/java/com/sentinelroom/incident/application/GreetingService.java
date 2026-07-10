package com.sentinelroom.incident.application;

import org.springframework.stereotype.Service;

@Service
public class GreetingService {

    public String buildGreeting(String userName) {
        return "Hello, " + userName.trim().toUpperCase() + "!";
    }
}
