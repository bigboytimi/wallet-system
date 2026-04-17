package com.threeline.walletsystem.service;

import com.threeline.walletsystem.dto.request.CreateUserRequest;
import com.threeline.walletsystem.model.WalletUser;

public interface UserService {

    WalletUser createUser(CreateUserRequest request);

    WalletUser getUserById(Long id);
}