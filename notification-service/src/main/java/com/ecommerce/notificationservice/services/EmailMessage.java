package com.ecommerce.notificationservice.services;

public record EmailMessage(String to, String subject, String body) {
}
