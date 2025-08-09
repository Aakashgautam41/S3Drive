package com.s3drive.service;

import com.s3drive.entity.User;
import com.s3drive.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService implements UserDetailsService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        log.debug("Loading user by username: {}", email);
        try {
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));
            log.debug("User loaded successfully: {}", email);
            return user;
        } catch (UsernameNotFoundException e) {
            log.warn("User not found with email: {}", email);
            throw e;
        } catch (Exception e) {
            log.error("Error loading user by email: {}", email, e);
            throw e;
        }
    }

    public User registerUser(String email, String password) {
        log.info("Attempting to register new user: {}", email);

        try {
            if (userRepository.existsByEmail(email)) {
                log.warn("Registration failed - User already exists: {}", email);
                throw new RuntimeException("User with this email already exists");
            }

            User user = new User();
            user.setEmail(email);
            user.setPassword(passwordEncoder.encode(password));

            User savedUser = userRepository.save(user);
            log.info("User registered successfully: {} with ID: {}", email, savedUser.getId());
            return savedUser;
        } catch (Exception e) {
            log.error("Error registering user: {}", email, e);
            throw e;
        }
    }

    public User findByEmail(String email) {
        log.debug("Finding user by email: {}", email);
        try {
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));
            log.debug("User found: {} with ID: {}", email, user.getId());
            return user;
        } catch (UsernameNotFoundException e) {
            log.warn("User not found with email: {}", email);
            throw e;
        } catch (Exception e) {
            log.error("Error finding user by email: {}", email, e);
            throw e;
        }
    }
}
