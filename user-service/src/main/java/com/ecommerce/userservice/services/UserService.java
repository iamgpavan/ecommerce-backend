package com.ecommerce.userservice.services;

import com.ecommerce.userservice.dtos.UserDto;
import com.ecommerce.userservice.exceptions.UnknownRoleException;
import com.ecommerce.userservice.exceptions.UserNotFoundException;
import com.ecommerce.userservice.models.Role;
import com.ecommerce.userservice.models.User;
import com.ecommerce.userservice.repositories.RoleRepository;
import com.ecommerce.userservice.repositories.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public UserService(UserRepository userRepository, RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    @Transactional(readOnly = true)
    public UserDto getUser(Long id) {
        return UserDto.from(find(id));
    }

    @Transactional
    public UserDto updateRoles(Long id, Set<String> roleNames) {
        User user = find(id);
        Set<Role> roles = roleNames.stream()
                .map(name -> name.trim().toUpperCase())
                .map(name -> roleRepository.findByName(name).orElseThrow(() -> new UnknownRoleException(name)))
                .collect(Collectors.toSet());
        user.setRoles(roles);
        return UserDto.from(user);
    }

    private User find(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
    }
}
