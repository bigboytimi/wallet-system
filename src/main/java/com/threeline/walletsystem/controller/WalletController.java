package com.threeline.walletsystem.controller;

import com.threeline.walletsystem.dto.request.CreateUserRequest;
import com.threeline.walletsystem.dto.request.FundAccountRequest;
import com.threeline.walletsystem.dto.request.TransferRequest;
import com.threeline.walletsystem.dto.request.WithdrawRequest;
import com.threeline.walletsystem.dto.response.TransactionResponse;
import com.threeline.walletsystem.dto.response.WalletAccountResponse;
import com.threeline.walletsystem.service.WalletService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wallets")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public WalletAccountResponse createUser(@RequestBody CreateUserRequest request) {
        return walletService.createUserAndAccount(request);
    }

    @GetMapping("/users/{userId}")
    public WalletAccountResponse getUserById(@PathVariable Long userId) {
        return walletService.getUserById(userId);
    }

    @GetMapping("/account/{accountNumber}")
    public WalletAccountResponse getAccount(@PathVariable String accountNumber) {
        return walletService.getAccount(accountNumber);
    }

    @PostMapping("/fund")
    public WalletAccountResponse fundAccount(@RequestBody FundAccountRequest request) {
        return walletService.fundAccount(request);
    }

    @PostMapping("/withdraw")
    public WalletAccountResponse withdraw(@RequestBody WithdrawRequest request) {
        return walletService.withdraw(request);
    }

    @PostMapping("/transfer")
    public WalletAccountResponse transfer(@RequestBody TransferRequest request) {
        return walletService.transfer(request);
    }

    @GetMapping("/account/{accountNumber}/transactions")
    public List<TransactionResponse> getTransactionHistory(
            @PathVariable String accountNumber,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return walletService.getTransactionHistory(accountNumber, page, size);
    }

    @GetMapping("/transactions/{reference}")
    public TransactionResponse getTransactionByReference(@PathVariable String reference) {
        return walletService.getTransactionByReference(reference);
    }
}
