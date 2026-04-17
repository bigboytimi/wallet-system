package com.threeline.walletsystem.repo;

import com.threeline.walletsystem.model.WalletUser;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WalletUserRepository extends JpaRepository<WalletUser, Long> {

    boolean existsByEmail(String email);
}
