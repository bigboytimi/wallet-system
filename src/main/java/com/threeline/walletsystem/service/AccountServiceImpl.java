package com.threeline.walletsystem.service;

import com.threeline.walletsystem.dto.request.FundAccountRequest;
import com.threeline.walletsystem.dto.request.TransferRequest;
import com.threeline.walletsystem.dto.request.WithdrawRequest;
import com.threeline.walletsystem.dto.response.TransactionResponse;
import com.threeline.walletsystem.dto.response.WalletAccountResponse;
import com.threeline.walletsystem.exception.InsufficientBalanceException;
import com.threeline.walletsystem.exception.ResourceNotFoundException;
import com.threeline.walletsystem.model.Transaction;
import com.threeline.walletsystem.model.TransactionType;
import com.threeline.walletsystem.model.WalletAccount;
import com.threeline.walletsystem.model.WalletUser;
import com.threeline.walletsystem.repo.TransactionRepository;
import com.threeline.walletsystem.repo.WalletAccountRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class AccountServiceImpl implements AccountService {

    private final WalletAccountRepository walletAccountRepository;
    private final TransactionRepository transactionRepository;

    public AccountServiceImpl(WalletAccountRepository walletAccountRepository,
                               TransactionRepository transactionRepository) {
        this.walletAccountRepository = walletAccountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Override
    @Transactional
    public WalletAccount createAccount(WalletUser user) {
        WalletAccount account = new WalletAccount();
        account.setAccountNumber(generateAccountNumber());
        account.setBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        account.setUser(user);
        return walletAccountRepository.save(account);
    }

    @Override
    @Transactional
    public WalletAccountResponse fundAccount(FundAccountRequest request) {
        validateAmount(request.amount());
        WalletAccount account = findAccount(request.accountNumber());
        BigDecimal amount = normalize(request.amount());
        BigDecimal balanceBefore = account.getBalance();
        BigDecimal balanceAfter = balanceBefore.add(amount);

        account.setBalance(balanceAfter);
        walletAccountRepository.save(account);

        recordTransaction(account.getAccountNumber(), TransactionType.CREDIT, amount,
                balanceBefore, balanceAfter, null, "Wallet funding");

        return toResponse(account);
    }

    @Override
    @Transactional
    public WalletAccountResponse withdraw(WithdrawRequest request) {
        validateAmount(request.amount());
        WalletAccount account = findAccount(request.accountNumber());
        BigDecimal amount = normalize(request.amount());
        BigDecimal balanceBefore = account.getBalance();

        if (balanceBefore.compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance for withdrawal");
        }

        BigDecimal balanceAfter = balanceBefore.subtract(amount);
        account.setBalance(balanceAfter);
        walletAccountRepository.save(account);

        recordTransaction(account.getAccountNumber(), TransactionType.DEBIT, amount,
                balanceBefore, balanceAfter, null, "Wallet withdrawal");

        return toResponse(account);
    }

    @Override
    @Transactional
    public WalletAccountResponse transfer(TransferRequest request) {
        validateTransferRequest(request);
        WalletAccount sourceAccount = findAccount(request.fromAccount());
        WalletAccount destinationAccount = findAccount(request.toAccount());
        BigDecimal amount = normalize(request.amount());

        if (sourceAccount.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Source account has insufficient balance");
        }

        BigDecimal srcBefore = sourceAccount.getBalance();
        BigDecimal srcAfter = srcBefore.subtract(amount);
        BigDecimal dstBefore = destinationAccount.getBalance();
        BigDecimal dstAfter = dstBefore.add(amount);

        sourceAccount.setBalance(srcAfter);
        destinationAccount.setBalance(dstAfter);
        walletAccountRepository.save(sourceAccount);
        walletAccountRepository.save(destinationAccount);

        recordTransaction(sourceAccount.getAccountNumber(), TransactionType.DEBIT, amount,
                srcBefore, srcAfter, destinationAccount.getAccountNumber(),
                "Transfer to " + destinationAccount.getAccountNumber());
        recordTransaction(destinationAccount.getAccountNumber(), TransactionType.CREDIT, amount,
                dstBefore, dstAfter, sourceAccount.getAccountNumber(),
                "Transfer from " + sourceAccount.getAccountNumber());

        return toResponse(sourceAccount);
    }

    @Override
    @Transactional(readOnly = true)
    public WalletAccountResponse getAccount(String accountNumber) {
        return toResponse(findAccount(accountNumber));
    }

    @Override
    @Transactional(readOnly = true)
    public WalletAccountResponse getAccountByUserId(Long userId) {
        return walletAccountRepository.findByUserId(userId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("No account found for user " + userId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactionHistory(String accountNumber, int page, int size) {
        findAccount(accountNumber);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        return transactionRepository
                .findByAccountNumberOrderByCreatedAtDesc(accountNumber.trim(), PageRequest.of(safePage, safeSize))
                .stream()
                .map(this::toTransactionResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getTransactionByReference(String reference) {
        if (isBlank(reference)) {
            throw new IllegalArgumentException("Transaction reference is required");
        }
        Transaction transaction = transactionRepository.findByReference(reference.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction " + reference + " was not found"));
        return toTransactionResponse(transaction);
    }

    private void recordTransaction(String accountNumber, TransactionType type, BigDecimal amount,
                                    BigDecimal balanceBefore, BigDecimal balanceAfter,
                                    String counterpartyAccount, String description) {
        Transaction transaction = new Transaction();
        transaction.setReference(generateTransactionReference());
        transaction.setType(type);
        transaction.setAmount(amount);
        transaction.setBalanceBefore(balanceBefore);
        transaction.setBalanceAfter(balanceAfter);
        transaction.setAccountNumber(accountNumber);
        transaction.setCounterpartyAccount(counterpartyAccount);
        transaction.setDescription(description);
        transactionRepository.save(transaction);
    }

    private WalletAccount findAccount(String accountNumber) {
        if (isBlank(accountNumber)) {
            throw new IllegalArgumentException("Account number is required");
        }
        return walletAccountRepository.findByAccountNumber(accountNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Account " + accountNumber + " was not found"));
    }

    private void validateTransferRequest(TransferRequest request) {
        if (request == null || isBlank(request.fromAccount()) || isBlank(request.toAccount())) {
            throw new IllegalArgumentException("Both source and destination accounts are required");
        }
        if (request.fromAccount().trim().equals(request.toAccount().trim())) {
            throw new IllegalArgumentException("Source and destination accounts must be different");
        }
        validateAmount(request.amount());
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }

    private WalletAccountResponse toResponse(WalletAccount account) {
        return new WalletAccountResponse(
                account.getUser().getId(),
                account.getUser().getName(),
                account.getUser().getEmail(),
                account.getAccountNumber(),
                account.getBalance()
        );
    }

    private TransactionResponse toTransactionResponse(Transaction transaction) {
        return new TransactionResponse(
                transaction.getReference(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getBalanceBefore(),
                transaction.getBalanceAfter(),
                transaction.getAccountNumber(),
                transaction.getCounterpartyAccount(),
                transaction.getDescription(),
                transaction.getCreatedAt()
        );
    }

    private BigDecimal normalize(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String generateAccountNumber() {
        String accountNumber;
        do {
            accountNumber = String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000L, 10_000_000_000L));
        } while (walletAccountRepository.existsByAccountNumber(accountNumber));
        return accountNumber;
    }

    private String generateTransactionReference() {
        String reference;
        do {
            reference = "TXN" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        } while (transactionRepository.existsByReference(reference));
        return reference;
    }
}
