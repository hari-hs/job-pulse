package com.jobpulse.auth;

import com.jobpulse.auth.dto.AuthResponse;
import com.jobpulse.auth.dto.LoginRequest;
import com.jobpulse.auth.dto.RegisterRequest;
import com.jobpulse.user.User;
import com.jobpulse.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock AuthenticationManager authenticationManager;
    @Mock JwtService jwtService;
    @InjectMocks AuthService authService;

    @Test
    void registerStoresEncodedPasswordAndReturnsBearerToken() {
        when(userRepository.existsByEmail("a@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("encoded");
        when(jwtService.generateToken("a@example.com")).thenReturn("jwt");

        AuthResponse response = authService.register(new RegisterRequest("a@example.com", "password123", "A User"));

        assertEquals("jwt", response.token());
        assertEquals("Bearer", response.tokenType());
        assertEquals("a@example.com", response.email());
        assertEquals("A User", response.fullName());
        verify(userRepository).save(argThat(user -> "encoded".equals(user.getPasswordHash())));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("a@example.com")).thenReturn(true);

        assertThrows(EmailAlreadyInUseException.class,
                () -> authService.register(new RegisterRequest("a@example.com", "password123", "A User")));
        verify(userRepository, never()).save(any());
    }

    @Test
    void registrationRejectsPasswordLongerThanBcryptUtf8Limit() {
        String password = "é".repeat(37);

        assertThrows(IllegalArgumentException.class,
                () -> authService.register(new RegisterRequest("a@example.com", password, "A User")));
        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(any());
    }

    @Test
    void concurrentDuplicateRegistrationMapsDatabaseUniqueViolationToConflict() {
        when(userRepository.existsByEmail("a@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenThrow(new DataIntegrityViolationException("unique email"));

        assertThrows(EmailAlreadyInUseException.class,
                () -> authService.register(new RegisterRequest("a@example.com", "password123", "A User")));
        verifyNoInteractions(jwtService);
    }

    @Test
    void loginAuthenticatesAndReturnsToken() {
        User user = new User();
        user.setEmail("a@example.com");
        user.setFullName("A User");
        when(userRepository.findByEmail("a@example.com")).thenReturn(Optional.of(user));
        when(jwtService.generateToken("a@example.com")).thenReturn("jwt");

        AuthResponse response = authService.login(new LoginRequest("a@example.com", "password123"));

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        assertEquals("jwt", response.token());
        assertEquals("a@example.com", response.email());
    }

    @Test
    void loginWithInvalidCredentialsDoesNotIssueToken() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad credentials"));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("a@example.com", "wrong-password")));
        verifyNoInteractions(jwtService);
        verify(userRepository, never()).findByEmail(any());
    }
}
