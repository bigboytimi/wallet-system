package com.threeline.walletsystem.service;

import com.threeline.walletsystem.dto.request.CreateUserRequest;
import com.threeline.walletsystem.exception.ResourceConflictException;
import com.threeline.walletsystem.exception.ResourceNotFoundException;
import com.threeline.walletsystem.model.WalletUser;
import com.threeline.walletsystem.repo.WalletUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserServiceImpl implements UserService {

    private final WalletUserRepository walletUserRepository;

    public UserServiceImpl(WalletUserRepository walletUserRepository) {
        this.walletUserRepository = walletUserRepository;
    }

    @Override
    @Transactional
    public WalletUser createUser(CreateUserRequest request) {
        if (request == null || isBlank(request.name()) || isBlank(request.email())) {
            throw new IllegalArgumentException("Name and email are required");
        }
        String email = request.email().trim().toLowerCase();
        if (walletUserRepository.existsByEmail(email)) {
            throw new ResourceConflictException("A user with email " + email + " already exists");
        }
        WalletUser user = new WalletUser();
        user.setName(request.name().trim());
        user.setEmail(email);
        return walletUserRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public WalletUser getUserById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("User ID is required");
        }
        return walletUserRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User " + id + " was not found"));
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}