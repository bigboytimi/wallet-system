package com.threeline.walletsystem;

import com.threeline.walletsystem.dto.request.CreateUserRequest;
import com.threeline.walletsystem.dto.request.FundAccountRequest;
import com.threeline.walletsystem.dto.request.TransferRequest;
import com.threeline.walletsystem.dto.request.WithdrawRequest;
import com.threeline.walletsystem.dto.response.TransactionResponse;
import com.threeline.walletsystem.dto.response.WalletAccountResponse;
import com.threeline.walletsystem.model.WalletAccount;
import com.threeline.walletsystem.model.WalletUser;
import com.threeline.walletsystem.service.AccountService;
import com.threeline.walletsystem.service.UserService;
import com.threeline.walletsystem.service.WalletServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WalletServiceImplTest {

    @Mock
    private UserService userService;

    @Mock
    private AccountService accountService;

    @InjectMocks
    private WalletServiceImpl walletService;

    @Test
    void createUserAndAccount_returnsComposedResponse() {
        WalletUser user = walletUser(1L, "Ada Lovelace", "ada@example.com");
        WalletAccount account = walletAccount("1000000001", "0.00", user);
        when(userService.createUser(any(CreateUserRequest.class))).thenReturn(user);
        when(accountService.createAccount(user)).thenReturn(account);

        WalletAccountResponse response = walletService.createUserAndAccount(
                new CreateUserRequest("Ada Lovelace", "ada@example.com"));

        assertThat(response.userId()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Ada Lovelace");
        assertThat(response.email()).isEqualTo("ada@example.com");
        assertThat(response.accountNumber()).isEqualTo("1000000001");
        assertThat(response.balance()).isEqualByComparingTo("0.00");
    }

    @Test
    void createUserAndAccount_delegatesToUserServiceThenAccountService() {
        CreateUserRequest request = new CreateUserRequest("Ada", "ada@example.com");
        WalletUser user = walletUser(1L, "Ada", "ada@example.com");
        WalletAccount account = walletAccount("1000000001", "0.00", user);
        when(userService.createUser(request)).thenReturn(user);
        when(accountService.createAccount(user)).thenReturn(account);

        walletService.createUserAndAccount(request);

        verify(userService).createUser(request);
        verify(accountService).createAccount(user);
    }

    @Test
    void getUserById_delegatesToUserServiceAndAccountService() {
        WalletUser user = walletUser(1L, "Ada", "ada@example.com");
        WalletAccountResponse accountResponse = accountResponse(1L, "Ada", "ada@example.com", "1000000001", "50.00");
        when(userService.getUserById(1L)).thenReturn(user);
        when(accountService.getAccountByUserId(1L)).thenReturn(accountResponse);

        WalletAccountResponse response = walletService.getUserById(1L);

        assertThat(response).isEqualTo(accountResponse);
        verify(userService).getUserById(1L);
        verify(accountService).getAccountByUserId(1L);
    }

    @Test
    void fundAccount_delegatesToAccountService() {
        FundAccountRequest request = new FundAccountRequest("1000000001", new BigDecimal("50.00"));
        WalletAccountResponse expected = accountResponse(1L, "Ada", "ada@example.com", "1000000001", "100.00");
        when(accountService.fundAccount(request)).thenReturn(expected);

        WalletAccountResponse response = walletService.fundAccount(request);

        assertThat(response).isEqualTo(expected);
        verify(accountService).fundAccount(request);
    }

    @Test
    void withdraw_delegatesToAccountService() {
        WithdrawRequest request = new WithdrawRequest("1000000001", new BigDecimal("20.00"));
        WalletAccountResponse expected = accountResponse(1L, "Ada", "ada@example.com", "1000000001", "80.00");
        when(accountService.withdraw(request)).thenReturn(expected);

        WalletAccountResponse response = walletService.withdraw(request);

        assertThat(response).isEqualTo(expected);
        verify(accountService).withdraw(request);
    }

    @Test
    void transfer_delegatesToAccountService() {
        TransferRequest request = new TransferRequest("1000000001", "1000000002", new BigDecimal("30.00"));
        WalletAccountResponse expected = accountResponse(1L, "Ada", "ada@example.com", "1000000001", "70.00");
        when(accountService.transfer(request)).thenReturn(expected);

        WalletAccountResponse response = walletService.transfer(request);

        assertThat(response).isEqualTo(expected);
        verify(accountService).transfer(request);
    }

    @Test
    void getAccount_delegatesToAccountService() {
        WalletAccountResponse expected = accountResponse(1L, "Ada", "ada@example.com", "1000000001", "50.00");
        when(accountService.getAccount("1000000001")).thenReturn(expected);

        WalletAccountResponse response = walletService.getAccount("1000000001");

        assertThat(response).isEqualTo(expected);
        verify(accountService).getAccount("1000000001");
    }

    @Test
    void getTransactionHistory_delegatesToAccountService() {
        List<TransactionResponse> expected = List.of();
        when(accountService.getTransactionHistory("1000000001", 0, 20)).thenReturn(expected);

        List<TransactionResponse> result = walletService.getTransactionHistory("1000000001", 0, 20);

        assertThat(result).isEqualTo(expected);
        verify(accountService).getTransactionHistory("1000000001", 0, 20);
    }

    @Test
    void getTransactionByReference_delegatesToAccountService() {
        TransactionResponse expected = mock(TransactionResponse.class);
        when(accountService.getTransactionByReference("TXN001")).thenReturn(expected);

        TransactionResponse result = walletService.getTransactionByReference("TXN001");

        assertThat(result).isEqualTo(expected);
        verify(accountService).getTransactionByReference("TXN001");
    }

    private WalletUser walletUser(Long id, String name, String email) {
        WalletUser u = new WalletUser();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        return u;
    }

    private WalletAccount walletAccount(String accountNumber, String balance, WalletUser user) {
        WalletAccount a = new WalletAccount();
        a.setId(1L);
        a.setAccountNumber(accountNumber);
        a.setBalance(new BigDecimal(balance));
        a.setUser(user);
        return a;
    }

    private WalletAccountResponse accountResponse(Long userId, String name, String email,
                                                    String accountNumber, String balance) {
        return new WalletAccountResponse(userId, name, email, accountNumber, new BigDecimal(balance));
    }
}
