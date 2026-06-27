package com.server.app.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.server.app.dto.user.UserCreateDto;
import com.server.app.dto.user.UserUpdateDto;
import com.server.app.entities.Role;
import com.server.app.entities.User;
import com.server.app.exceptions.ConfictException;
import com.server.app.exceptions.NotFoundException;
import com.server.app.exceptions.UnauthorizedException;
import com.server.app.repositories.RoleRepository;
import com.server.app.repositories.UserRepository;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void testCreateUser_Success() {
        // Arrange
        UserCreateDto dto = new UserCreateDto();
        dto.setUsername("testuser");
        dto.setName("Test");
        dto.setSurname("User");
        dto.setEmail("test@example.com");
        dto.setPassword("Secret123!");
        dto.setRole(1L);

        Role role = Role.builder().id(1L).name("USER").active(true).build();
        User expectedUser = User.builder()
                .id(1)
                .username("testuser")
                .name("Test")
                .surname("User")
                .email("test@example.com")
                .password("encoded_password")
                .role(role)
                .build();

        when(userRepository.findUserByUsername("testuser")).thenReturn(Optional.empty());
        when(userRepository.findUserByEmail("test@example.com")).thenReturn(Optional.empty());
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));
        when(passwordEncoder.encode("Secret123!")).thenReturn("encoded_password");
        when(userRepository.save(any(User.class))).thenReturn(expectedUser);

        // Act
        User result = userService.create(dto);

        // Assert
        assertNotNull(result);
        assertEquals("testuser", result.getUsername());
        assertEquals("encoded_password", result.getPassword());
        assertEquals(role, result.getRole());
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    void testCreateUser_UsernameExists() {
        // Arrange
        UserCreateDto dto = new UserCreateDto();
        dto.setUsername("existinguser");
        dto.setEmail("new@example.com");

        User existingUser = User.builder().id(2).username("existinguser").build();
        when(userRepository.findUserByUsername("existinguser")).thenReturn(Optional.of(existingUser));

        // Act & Assert
        assertThrows(ConfictException.class, () -> userService.create(dto));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void testLogin_Success() {
        // Arrange
        Role role = Role.builder().id(1L).name("USER").active(true).build();
        User user = User.builder()
                .username("loginuser")
                .password("encoded_pass")
                .blocked(false)
                .role(role)
                .build();

        when(userRepository.findUserByUsername("loginuser")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("plain_pass", "encoded_pass")).thenReturn(true);

        // Act
        User result = userService.login("loginuser", "plain_pass");

        // Assert
        assertNotNull(result);
        assertEquals("loginuser", result.getUsername());
    }

    @Test
    void testLogin_WrongPassword() {
        // Arrange
        User user = User.builder()
                .username("loginuser")
                .password("encoded_pass")
                .build();

        when(userRepository.findUserByUsername("loginuser")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong_pass", "encoded_pass")).thenReturn(false);

        // Act & Assert
        assertThrows(UnauthorizedException.class, () -> userService.login("loginuser", "wrong_pass"));
    }

    @Test
    void testLogin_BlockedUser() {
        // Arrange
        User user = User.builder()
                .username("blockeduser")
                .password("encoded_pass")
                .blocked(true)
                .build();

        when(userRepository.findUserByUsername("blockeduser")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("pass", "encoded_pass")).thenReturn(true);

        // Act & Assert
        assertThrows(UnauthorizedException.class, () -> userService.login("blockeduser", "pass"));
    }

    @Test
    void testLogin_InactiveRole() {
        // Arrange
        Role role = Role.builder().id(1L).name("USER").active(false).build();
        User user = User.builder()
                .username("user")
                .password("encoded_pass")
                .blocked(false)
                .role(role)
                .build();

        when(userRepository.findUserByUsername("user")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("pass", "encoded_pass")).thenReturn(true);

        // Act & Assert
        assertThrows(UnauthorizedException.class, () -> userService.login("user", "pass"));
    }

    @Test
    void testUpdatePassword_Success() {
        // Arrange
        User user = User.builder()
                .id(10)
                .username("passuser")
                .password("encoded_old")
                .build();

        when(userRepository.findById(10)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old_pass", "encoded_old")).thenReturn(true);
        when(passwordEncoder.encode("new_pass")).thenReturn("encoded_new");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        User result = userService.updatePassword(10, "old_pass", "new_pass", "new_pass");

        // Assert
        assertNotNull(result);
        assertEquals("encoded_new", result.getPassword());
        verify(userRepository, times(1)).save(user);
    }

    @Test
    void testUpdatePassword_WrongOldPassword() {
        // Arrange
        User user = User.builder()
                .id(10)
                .password("encoded_old")
                .build();

        when(userRepository.findById(10)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong_old", "encoded_old")).thenReturn(false);

        // Act & Assert
        assertThrows(ConfictException.class, () -> userService.updatePassword(10, "wrong_old", "new_pass", "new_pass"));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void testUpdatePassword_PasswordsDoNotMatch() {
        // Arrange
        User user = User.builder()
                .id(10)
                .password("encoded_old")
                .build();

        when(userRepository.findById(10)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old_pass", "encoded_old")).thenReturn(true);

        // Act & Assert
        assertThrows(ConfictException.class, () -> userService.updatePassword(10, "old_pass", "new_pass", "diff_new"));
        verify(userRepository, never()).save(any(User.class));
    }
}
