package com.ecommerce.userservice.dtos;

import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record UpdateRolesRequestDto(@NotEmpty Set<String> roles) {
}
