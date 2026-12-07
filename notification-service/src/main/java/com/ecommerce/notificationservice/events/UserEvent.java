package com.ecommerce.notificationservice.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UserEvent(String type, Long userId, String email, String name) {
}
