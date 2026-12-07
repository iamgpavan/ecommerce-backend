package com.ecommerce.orderservice.dtos;

import com.ecommerce.orderservice.models.ShippingAddress;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressDto(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 255) String line1,
        @Size(max = 255) String line2,
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 100) String state,
        @NotBlank @Pattern(regexp = "^[0-9]{6}$", message = "must be a 6-digit PIN code") String postalCode,
        @NotBlank @Pattern(regexp = "^[0-9+\\- ]{7,20}$", message = "is not a valid phone number") String phone) {

    public ShippingAddress toEntity() {
        return new ShippingAddress(name, line1, line2, city, state, postalCode, phone);
    }

    public static AddressDto from(ShippingAddress a) {
        return a == null ? null : new AddressDto(a.getName(), a.getLine1(), a.getLine2(), a.getCity(),
                a.getState(), a.getPostalCode(), a.getPhone());
    }
}
