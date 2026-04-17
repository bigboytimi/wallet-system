package com.threeline.walletsystem.service;

import com.threeline.walletsystem.dto.request.CreateUserRequest;
import com.threeline.walletsystem.dto.request.FundAccountRequest;
import com.threeline.walletsystem.dto.request.TransferRequest;
import com.threeline.walletsystem.dto.request.WithdrawRequest;
import com.threeline.walletsystem.dto.response.TransactionResponse;
import com.threeline.walletsystem.dto.response.WalletAccountResponse;
import com.threeline.walletsystem.model.WalletAccount;
import com.threeline.walletsystem.model.WalletUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class WalletServiceImpl implements WalletService {

    private final UserService userService;
    private final AccountService accountService;

    public WalletServiceImpl(UserService userService, AccountService accountService) {
        this.userService = userService;
        this.accountService = accountService;
    }

    @Override
    @Transactional
    public WalletAccountResponse createUserAndAccount(CreateUserRequest request) {
        WalletUser user = userService.createUser(request);
        WalletAccount account = accountService.createAccount(user);
        return new WalletAccountResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                account.getAccountNumber(),
                account.getBalance()
        );
    }

    @Override
    public WalletAccountResponse fundAccount(FundAccountRequest request) {
        return accountService.fundAccount(request);
    }

    @Override
    public WalletAccountResponse withdraw(WithdrawRequest request) {
        return accountService.withdraw(request);
    }

    @Override
    public WalletAccountResponse transfer(TransferRequest request) {
        return accountService.transfer(request);
    }

    @Override
    public WalletAccountResponse getAccount(String accountNumber) {
        return accountService.getAccount(accountNumber);
    }

    @Override
    @Transactional(readOnly = true)
    public WalletAccountResponse getUserById(Long userId) {
        WalletUser user = userService.getUserById(userId);
        return accountService.getAccountByUserId(user.getId());
    }

    @Override
    public List<TransactionResponse> getTransactionHistory(String accountNumber, int page, int size) {
        return accountService.getTransactionHistory(accountNumber, page, size);
    }

    @Override
    public TransactionResponse getTransactionByReference(String reference) {
        return accountService.getTransactionByReference(reference);
    }
}
