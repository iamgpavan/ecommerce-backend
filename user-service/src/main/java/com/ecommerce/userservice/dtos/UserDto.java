package com.ecommerce.userservice.dtos;

import com.ecommerce.userservice.models.Role;
import com.ecommerce.userservice.models.User;

import java.util.Set;
import java.util.stream.Collectors;

public record UserDto(Long id, String email, String name, String phone, Set<String> roles) {
    public static UserDto from(User user) {
        return new UserDto(user.getId(), user.getEmail(), user.getName(), user.getPhone(),
                user.getRoles().stream().map(Role::getName).collect(Collectors.toCollection(java.util.TreeSet::new)));
    }
}
