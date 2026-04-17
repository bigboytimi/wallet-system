package com.threeline.walletsystem.service;

import com.threeline.walletsystem.dto.request.CreateUserRequest;
import com.threeline.walletsystem.exception.ResourceConflictException;
import com.threeline.walletsystem.exception.ResourceNotFoundException;
import com.threeline.walletsystem.model.WalletUser;
import com.threeline.walletsystem.repo.WalletUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private WalletUserRepository walletUserRepository;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void createUser_success() {
        when(walletUserRepository.existsByEmail("ada@example.com")).thenReturn(false);
        when(walletUserRepository.save(any(WalletUser.class))).thenAnswer(inv -> {
            WalletUser u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        WalletUser user = userService.createUser(new CreateUserRequest("Ada Lovelace", "ada@example.com"));

        assertThat(user.getId()).isEqualTo(1L);
        assertThat(user.getName()).isEqualTo("Ada Lovelace");
        assertThat(user.getEmail()).isEqualTo("ada@example.com");
    }

    @Test
    void createUser_normalizesEmailToLowercase() {
        when(walletUserRepository.existsByEmail("ada@example.com")).thenReturn(false);
        when(walletUserRepository.save(any(WalletUser.class))).thenAnswer(inv -> inv.getArgument(0));

        WalletUser user = userService.createUser(new CreateUserRequest("Ada", " ADA@EXAMPLE.COM "));

        assertThat(user.getEmail()).isEqualTo("ada@example.com");
    }

    @Test
    void createUser_trimmsName() {
        when(walletUserRepository.existsByEmail("ada@example.com")).thenReturn(false);
        when(walletUserRepository.save(any(WalletUser.class))).thenAnswer(inv -> inv.getArgument(0));

        WalletUser user = userService.createUser(new CreateUserRequest("  Ada Lovelace  ", "ada@example.com"));

        assertThat(user.getName()).isEqualTo("Ada Lovelace");
    }

    @Test
    void createUser_duplicateEmail_throwsConflict() {
        when(walletUserRepository.existsByEmail("ada@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(new CreateUserRequest("Ada", "ada@example.com")))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void createUser_nullRequest_throwsIllegalArgument() {
        assertThatThrownBy(() -> userService.createUser(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("required");
    }

    @Test
    void createUser_blankName_throwsIllegalArgument() {
        assertThatThrownBy(() -> userService.createUser(new CreateUserRequest("   ", "ada@example.com")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("required");
    }

    @Test
    void createUser_blankEmail_throwsIllegalArgument() {
        assertThatThrownBy(() -> userService.createUser(new CreateUserRequest("Ada", "")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("required");
    }

    @Test
    void createUser_nullEmail_throwsIllegalArgument() {
        assertThatThrownBy(() -> userService.createUser(new CreateUserRequest("Ada", null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void createUser_savesUserToRepository() {
        when(walletUserRepository.existsByEmail("ada@example.com")).thenReturn(false);
        when(walletUserRepository.save(any(WalletUser.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.createUser(new CreateUserRequest("Ada", "ada@example.com"));

        verify(walletUserRepository).save(any(WalletUser.class));
    }

    @Test
    void getUserById_success() {
        WalletUser user = walletUser(1L, "Ada", "ada@example.com");
        when(walletUserRepository.findById(1L)).thenReturn(Optional.of(user));

        WalletUser result = userService.getUserById(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getName()).isEqualTo("Ada");
        assertThat(result.getEmail()).isEqualTo("ada@example.com");
    }

    @Test
    void getUserById_notFound_throwsNotFound() {
        when(walletUserRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void getUserById_nullId_throwsIllegalArgument() {
        assertThatThrownBy(() -> userService.getUserById(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("required");
    }

    private WalletUser walletUser(Long id, String name, String email) {
        WalletUser u = new WalletUser();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        return u;
    }
}
