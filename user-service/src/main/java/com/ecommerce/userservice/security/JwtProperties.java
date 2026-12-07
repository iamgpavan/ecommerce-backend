package com.ecommerce.userservice.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param privateKey PKCS#8 PEM. When empty a key pair is generated at startup (development only:
 *                   tokens then stop validating after a restart).
 * @param publicKey  X.509 PEM matching the private key.
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(String issuer, Duration accessTokenTtl, Duration refreshTokenTtl,
                            String privateKey, String publicKey) {
    public JwtProperties {
        if (issuer == null) issuer = "user-service";
        if (accessTokenTtl == null) accessTokenTtl = Duration.ofMinutes(15);
        if (refreshTokenTtl == null) refreshTokenTtl = Duration.ofDays(7);
    }
}
