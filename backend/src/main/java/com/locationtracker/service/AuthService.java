package com.locationtracker.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.locationtracker.dto.AuthResponse;
import com.locationtracker.dto.LoginRequest;
import com.locationtracker.dto.RegisterRequest;
import com.locationtracker.exception.ApiException;
import com.locationtracker.model.User;
import com.locationtracker.repository.UserRepository;
import com.locationtracker.security.JwtService;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public void register(RegisterRequest request) {
        String email = request.email().trim();
        String userName = request.userName().trim();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.badRequest("Email already in use");
        }
        if (userRepository.existsByUserName(userName)) {
            throw ApiException.badRequest("Try different user name");
        }
        userRepository.save(new User(request.name().trim(), userName, email,
                passwordEncoder.encode(request.password())));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Invalid credentials"));
        return new AuthResponse(jwtService.generateToken(user), user.getName(), user.getId());
    }
}
