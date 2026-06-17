package com.server.app.controllers;

import com.server.app.config.JsonWebToken;
import com.server.app.dto.auth.AuthResponse;
import com.server.app.dto.auth.LoginRequest;
import com.server.app.dto.auth.UpdatePasswordRequest;
import com.server.app.dto.user.UserCreateDto;
import com.server.app.dto.user.UserUpdateDto;
import com.server.app.entities.User;
import com.server.app.services.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final JsonWebToken jwtUtil;

    public AuthController(UserService userService, JsonWebToken jwtUtil) {
        this.userService = userService;
        this.jwtUtil = jwtUtil;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        User user = userService.login(request.getUsername(), request.getPassword());
        String token = jwtUtil.createToken(user);
        return ResponseEntity.ok(new AuthResponse(token, user));
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody UserCreateDto dto) {
        User user = userService.signUp(dto);
        String token = jwtUtil.createToken(user);
        return ResponseEntity.ok(new AuthResponse(token, user));
    }

    @GetMapping("/profile")
    public ResponseEntity<User> getProfile(Authentication authentication) {
        User user = (User) authentication.getPrincipal();
        // Recargar el usuario de la BD para tener los datos más frescos
        User freshUser = userService.findById(user.getId());
        return ResponseEntity.ok(freshUser);
    }

    @PutMapping("/update/profile")
    public ResponseEntity<AuthResponse> updateProfile(
            Authentication authentication,
            @Valid @RequestBody UserUpdateDto dto
    ) {
        User user = (User) authentication.getPrincipal();
        User updatedUser = userService.updateProfile(user.getId(), dto);
        String token = jwtUtil.createToken(updatedUser);
        return ResponseEntity.ok(new AuthResponse(token, updatedUser));
    }

    @PutMapping("/update/password")
    public ResponseEntity<User> updatePassword(
            Authentication authentication,
            @Valid @RequestBody UpdatePasswordRequest request
    ) {
        User user = (User) authentication.getPrincipal();
        User updatedUser = userService.updatePassword(
                user.getId(),
                request.getOldpassword(),
                request.getNewpassword(),
                request.getConfirmpassword()
        );
        return ResponseEntity.ok(updatedUser);
    }
}
