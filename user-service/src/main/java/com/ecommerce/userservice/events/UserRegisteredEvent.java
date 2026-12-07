package com.ecommerce.userservice.events;

/** Published to the "user-events" topic after a successful signup. */
public record UserRegisteredEvent(String type, Long userId, String email, String name) {
    public static final String TOPIC = "user-events";

    public UserRegisteredEvent(Long userId, String email, String name) {
        this("USER_REGISTERED", userId, email, name);
    }
}
