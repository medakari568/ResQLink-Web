package com.iset.auth.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iset.auth.dto.AuthResponse;
import com.iset.auth.dto.PublicUserDto;
import com.iset.auth.dto.UpdateProfileRequest;
import com.iset.auth.dto.UserProfileDto;
import com.iset.auth.security.AuthenticatedUser;
import com.iset.auth.service.UserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileDto> getMe(
            @AuthenticationPrincipal AuthenticatedUser caller) {
        return ResponseEntity.ok(userService.getMyProfile(requireUserId(caller)));
    }

    @PutMapping("/me")
    public ResponseEntity<AuthResponse> updateMe(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(userService.updateMyProfile(requireUserId(caller), request));
    }

    @GetMapping("/{id}/public")
    public ResponseEntity<PublicUserDto> getPublicProfile(@PathVariable UUID id) {
        return ResponseEntity.ok(userService.getPublicProfile(id));
    }

    private UUID requireUserId(AuthenticatedUser caller) {
        if (caller == null || caller.userId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return caller.userId();
    }
}
