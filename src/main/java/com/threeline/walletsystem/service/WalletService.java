package com.threeline.walletsystem.service;

import com.threeline.walletsystem.dto.request.CreateUserRequest;
import com.threeline.walletsystem.dto.request.FundAccountRequest;
import com.threeline.walletsystem.dto.request.TransferRequest;
import com.threeline.walletsystem.dto.request.WithdrawRequest;
import com.threeline.walletsystem.dto.response.TransactionResponse;
import com.threeline.walletsystem.dto.response.WalletAccountResponse;

import java.util.List;

public interface WalletService {

    WalletAccountResponse createUserAndAccount(CreateUserRequest request);

    WalletAccountResponse fundAccount(FundAccountRequest request);

    WalletAccountResponse withdraw(WithdrawRequest request);

    WalletAccountResponse transfer(TransferRequest request);

    WalletAccountResponse getAccount(String accountNumber);

    WalletAccountResponse getUserById(Long userId);

    List<TransactionResponse> getTransactionHistory(String accountNumber, int page, int size);

    TransactionResponse getTransactionByReference(String reference);
}
