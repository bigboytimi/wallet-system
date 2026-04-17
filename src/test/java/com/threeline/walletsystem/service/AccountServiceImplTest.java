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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {

    @Mock
    private WalletAccountRepository walletAccountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private AccountServiceImpl accountService;

    // ── createAccount ─────────────────────────────────────────────────────────

    @Test
    void createAccount_assignsUniqueAccountNumberAndZeroBalance() {
        WalletUser user = walletUser(1L, "Ada", "ada@example.com");
        when(walletAccountRepository.existsByAccountNumber(any())).thenReturn(false);
        when(walletAccountRepository.save(any())).thenAnswer(inv -> {
            WalletAccount a = inv.getArgument(0);
            a.setId(10L);
            return a;
        });

        WalletAccount account = accountService.createAccount(user);

        assertThat(account.getAccountNumber()).hasSize(10);
        assertThat(account.getBalance()).isEqualByComparingTo("0.00");
        assertThat(account.getUser()).isEqualTo(user);
    }

    @Test
    void createAccount_retriesOnCollision() {
        WalletUser user = walletUser(1L, "Ada", "ada@example.com");
        when(walletAccountRepository.existsByAccountNumber(any()))
                .thenReturn(true).thenReturn(false);
        when(walletAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        WalletAccount account = accountService.createAccount(user);

        assertThat(account.getAccountNumber()).isNotNull();
        verify(walletAccountRepository, times(2)).existsByAccountNumber(any());
    }

    // ── fundAccount ───────────────────────────────────────────────────────────

    @Test
    void fundAccount_increasesBalance() {
        WalletAccount account = walletAccount("1000000001", "50.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));
        when(walletAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubTransactionSave();

        WalletAccountResponse response = accountService.fundAccount(
                new FundAccountRequest("1000000001", new BigDecimal("25.00")));

        assertThat(response.balance()).isEqualByComparingTo("75.00");
    }

    @Test
    void fundAccount_recordsCreditTransaction() {
        WalletAccount account = walletAccount("1000000001", "50.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));
        when(walletAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubTransactionSave();

        accountService.fundAccount(new FundAccountRequest("1000000001", new BigDecimal("25.00")));

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        Transaction txn = captor.getValue();
        assertThat(txn.getType()).isEqualTo(TransactionType.CREDIT);
        assertThat(txn.getAmount()).isEqualByComparingTo("25.00");
        assertThat(txn.getBalanceBefore()).isEqualByComparingTo("50.00");
        assertThat(txn.getBalanceAfter()).isEqualByComparingTo("75.00");
        assertThat(txn.getAccountNumber()).isEqualTo("1000000001");
        assertThat(txn.getCounterpartyAccount()).isNull();
    }

    @Test
    void fundAccount_zeroAmount_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.fundAccount(
                new FundAccountRequest("1000000001", BigDecimal.ZERO)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("greater than zero");
    }

    @Test
    void fundAccount_negativeAmount_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.fundAccount(
                new FundAccountRequest("1000000001", new BigDecimal("-10"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void fundAccount_nullAmount_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.fundAccount(
                new FundAccountRequest("1000000001", null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void fundAccount_accountNotFound_throwsNotFound() {
        when(walletAccountRepository.findByAccountNumber("0000000000")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.fundAccount(
                new FundAccountRequest("0000000000", new BigDecimal("10"))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void fundAccount_blankAccountNumber_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.fundAccount(
                new FundAccountRequest("  ", new BigDecimal("10"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("required");
    }

    // ── withdraw ──────────────────────────────────────────────────────────────

    @Test
    void withdraw_decreasesBalance() {
        WalletAccount account = walletAccount("1000000001", "100.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));
        when(walletAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubTransactionSave();

        WalletAccountResponse response = accountService.withdraw(
                new WithdrawRequest("1000000001", new BigDecimal("40.00")));

        assertThat(response.balance()).isEqualByComparingTo("60.00");
    }

    @Test
    void withdraw_exactBalance_leavesZero() {
        WalletAccount account = walletAccount("1000000001", "100.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));
        when(walletAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubTransactionSave();

        WalletAccountResponse response = accountService.withdraw(
                new WithdrawRequest("1000000001", new BigDecimal("100.00")));

        assertThat(response.balance()).isEqualByComparingTo("0.00");
    }

    @Test
    void withdraw_recordsDebitTransaction() {
        WalletAccount account = walletAccount("1000000001", "100.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));
        when(walletAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubTransactionSave();

        accountService.withdraw(new WithdrawRequest("1000000001", new BigDecimal("40.00")));

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        Transaction txn = captor.getValue();
        assertThat(txn.getType()).isEqualTo(TransactionType.DEBIT);
        assertThat(txn.getAmount()).isEqualByComparingTo("40.00");
        assertThat(txn.getBalanceBefore()).isEqualByComparingTo("100.00");
        assertThat(txn.getBalanceAfter()).isEqualByComparingTo("60.00");
    }

    @Test
    void withdraw_insufficientBalance_throwsInsufficientBalance() {
        WalletAccount account = walletAccount("1000000001", "30.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> accountService.withdraw(
                new WithdrawRequest("1000000001", new BigDecimal("50.00"))))
                .isInstanceOf(InsufficientBalanceException.class);
    }

    @Test
    void withdraw_zeroAmount_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.withdraw(
                new WithdrawRequest("1000000001", BigDecimal.ZERO)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void withdraw_accountNotFound_throwsNotFound() {
        when(walletAccountRepository.findByAccountNumber("0000000000")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.withdraw(
                new WithdrawRequest("0000000000", new BigDecimal("10"))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ── transfer ──────────────────────────────────────────────────────────────

    @Test
    void transfer_updatesBothBalances() {
        WalletAccount source = walletAccount("1000000001", "120.00");
        WalletAccount destination = walletAccount("1000000002", "20.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(source));
        when(walletAccountRepository.findByAccountNumber("1000000002")).thenReturn(Optional.of(destination));
        when(walletAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubTransactionSave();

        WalletAccountResponse response = accountService.transfer(
                new TransferRequest("1000000001", "1000000002", new BigDecimal("30.00")));

        assertThat(response.balance()).isEqualByComparingTo("90.00");
        assertThat(destination.getBalance()).isEqualByComparingTo("50.00");
    }

    @Test
    void transfer_savesBothAccounts() {
        WalletAccount source = walletAccount("1000000001", "120.00");
        WalletAccount destination = walletAccount("1000000002", "20.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(source));
        when(walletAccountRepository.findByAccountNumber("1000000002")).thenReturn(Optional.of(destination));
        when(walletAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubTransactionSave();

        accountService.transfer(new TransferRequest("1000000001", "1000000002", new BigDecimal("30.00")));

        ArgumentCaptor<WalletAccount> captor = ArgumentCaptor.forClass(WalletAccount.class);
        verify(walletAccountRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).containsExactly(source, destination);
    }

    @Test
    void transfer_recordsDebitOnSourceAndCreditOnDestination() {
        WalletAccount source = walletAccount("1000000001", "120.00");
        WalletAccount destination = walletAccount("1000000002", "20.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(source));
        when(walletAccountRepository.findByAccountNumber("1000000002")).thenReturn(Optional.of(destination));
        when(walletAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        stubTransactionSave();

        accountService.transfer(new TransferRequest("1000000001", "1000000002", new BigDecimal("30.00")));

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository, times(2)).save(captor.capture());
        List<Transaction> txns = captor.getAllValues();

        Transaction debit = txns.stream().filter(t -> t.getType() == TransactionType.DEBIT).findFirst().orElseThrow();
        Transaction credit = txns.stream().filter(t -> t.getType() == TransactionType.CREDIT).findFirst().orElseThrow();

        assertThat(debit.getAccountNumber()).isEqualTo("1000000001");
        assertThat(debit.getCounterpartyAccount()).isEqualTo("1000000002");
        assertThat(debit.getAmount()).isEqualByComparingTo("30.00");

        assertThat(credit.getAccountNumber()).isEqualTo("1000000002");
        assertThat(credit.getCounterpartyAccount()).isEqualTo("1000000001");
        assertThat(credit.getAmount()).isEqualByComparingTo("30.00");
    }

    @Test
    void transfer_sameAccount_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.transfer(
                new TransferRequest("1000000001", "1000000001", new BigDecimal("10.00"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("different");
    }

    @Test
    void transfer_insufficientBalance_throwsInsufficientBalance() {
        WalletAccount source = walletAccount("1000000001", "20.00");
        WalletAccount destination = walletAccount("1000000002", "20.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(source));
        when(walletAccountRepository.findByAccountNumber("1000000002")).thenReturn(Optional.of(destination));

        assertThatThrownBy(() -> accountService.transfer(
                new TransferRequest("1000000001", "1000000002", new BigDecimal("30.00"))))
                .isInstanceOf(InsufficientBalanceException.class);
    }

    @Test
    void transfer_nullFromAccount_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.transfer(
                new TransferRequest(null, "1000000002", new BigDecimal("10.00"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void transfer_nullToAccount_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.transfer(
                new TransferRequest("1000000001", null, new BigDecimal("10.00"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void transfer_sourceNotFound_throwsNotFound() {
        when(walletAccountRepository.findByAccountNumber("0000000000")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.transfer(
                new TransferRequest("0000000000", "1000000002", new BigDecimal("10.00"))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void transfer_destinationNotFound_throwsNotFound() {
        WalletAccount source = walletAccount("1000000001", "100.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(source));
        when(walletAccountRepository.findByAccountNumber("9999999999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.transfer(
                new TransferRequest("1000000001", "9999999999", new BigDecimal("10.00"))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void transfer_nullAmount_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.transfer(
                new TransferRequest("1000000001", "1000000002", null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ── getAccount ────────────────────────────────────────────────────────────

    @Test
    void getAccount_returnsAccountDetails() {
        WalletAccount account = walletAccount("1000000001", "200.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));

        WalletAccountResponse response = accountService.getAccount("1000000001");

        assertThat(response.accountNumber()).isEqualTo("1000000001");
        assertThat(response.balance()).isEqualByComparingTo("200.00");
        assertThat(response.name()).isEqualTo("Ada Lovelace");
    }

    @Test
    void getAccount_notFound_throwsNotFound() {
        when(walletAccountRepository.findByAccountNumber("0000000000")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getAccount("0000000000"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getAccount_blankAccountNumber_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.getAccount("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("required");
    }

    @Test
    void getAccount_nullAccountNumber_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.getAccount(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ── getAccountByUserId ────────────────────────────────────────────────────

    @Test
    void getAccountByUserId_returnsAccount() {
        WalletAccount account = walletAccount("1000000001", "100.00");
        when(walletAccountRepository.findByUserId(1L)).thenReturn(Optional.of(account));

        WalletAccountResponse response = accountService.getAccountByUserId(1L);

        assertThat(response.accountNumber()).isEqualTo("1000000001");
        assertThat(response.userId()).isEqualTo(1L);
    }

    @Test
    void getAccountByUserId_notFound_throwsNotFound() {
        when(walletAccountRepository.findByUserId(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getAccountByUserId(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ── getTransactionHistory ─────────────────────────────────────────────────

    @Test
    void getTransactionHistory_returnsMappedTransactions() {
        WalletAccount account = walletAccount("1000000001", "100.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));
        Transaction txn = transaction("TXN001", "1000000001", TransactionType.CREDIT, "50.00", "0.00", "50.00");
        when(transactionRepository.findByAccountNumberOrderByCreatedAtDesc(eq("1000000001"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(txn)));

        List<TransactionResponse> result = accountService.getTransactionHistory("1000000001", 0, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).reference()).isEqualTo("TXN001");
        assertThat(result.get(0).type()).isEqualTo(TransactionType.CREDIT);
        assertThat(result.get(0).amount()).isEqualByComparingTo("50.00");
    }

    @Test
    void getTransactionHistory_clampsNegativePageToZero() {
        WalletAccount account = walletAccount("1000000001", "100.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));
        when(transactionRepository.findByAccountNumberOrderByCreatedAtDesc(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        accountService.getTransactionHistory("1000000001", -5, 10);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(transactionRepository).findByAccountNumberOrderByCreatedAtDesc(any(), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(0);
    }

    @Test
    void getTransactionHistory_clampsSizeAbove100To100() {
        WalletAccount account = walletAccount("1000000001", "100.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));
        when(transactionRepository.findByAccountNumberOrderByCreatedAtDesc(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        accountService.getTransactionHistory("1000000001", 0, 200);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(transactionRepository).findByAccountNumberOrderByCreatedAtDesc(any(), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    void getTransactionHistory_clampsSizeBelowOneTo1() {
        WalletAccount account = walletAccount("1000000001", "100.00");
        when(walletAccountRepository.findByAccountNumber("1000000001")).thenReturn(Optional.of(account));
        when(transactionRepository.findByAccountNumberOrderByCreatedAtDesc(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        accountService.getTransactionHistory("1000000001", 0, 0);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(transactionRepository).findByAccountNumberOrderByCreatedAtDesc(any(), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(1);
    }

    @Test
    void getTransactionHistory_accountNotFound_throwsNotFound() {
        when(walletAccountRepository.findByAccountNumber("0000000000")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getTransactionHistory("0000000000", 0, 20))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ── getTransactionByReference ─────────────────────────────────────────────

    @Test
    void getTransactionByReference_returnsTransaction() {
        Transaction txn = transaction("TXN001", "1000000001", TransactionType.DEBIT, "30.00", "100.00", "70.00");
        when(transactionRepository.findByReference("TXN001")).thenReturn(Optional.of(txn));

        TransactionResponse response = accountService.getTransactionByReference("TXN001");

        assertThat(response.reference()).isEqualTo("TXN001");
        assertThat(response.type()).isEqualTo(TransactionType.DEBIT);
        assertThat(response.amount()).isEqualByComparingTo("30.00");
        assertThat(response.balanceBefore()).isEqualByComparingTo("100.00");
        assertThat(response.balanceAfter()).isEqualByComparingTo("70.00");
    }

    @Test
    void getTransactionByReference_notFound_throwsNotFound() {
        when(transactionRepository.findByReference("TXNNOTEXIST")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getTransactionByReference("TXNNOTEXIST"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getTransactionByReference_blankReference_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.getTransactionByReference("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("required");
    }

    @Test
    void getTransactionByReference_nullReference_throwsIllegalArgument() {
        assertThatThrownBy(() -> accountService.getTransactionByReference(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private void stubTransactionSave() {
        when(transactionRepository.existsByReference(any())).thenReturn(false);
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private WalletUser walletUser(Long id, String name, String email) {
        WalletUser u = new WalletUser();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        return u;
    }

    private WalletAccount walletAccount(String accountNumber, String balance) {
        WalletUser user = walletUser(1L, "Ada Lovelace", "ada@example.com");
        WalletAccount a = new WalletAccount();
        a.setId(1L);
        a.setAccountNumber(accountNumber);
        a.setBalance(new BigDecimal(balance));
        a.setUser(user);
        return a;
    }

    private Transaction transaction(String reference, String accountNumber, TransactionType type,
                                     String amount, String balanceBefore, String balanceAfter) {
        Transaction t = new Transaction();
        t.setReference(reference);
        t.setAccountNumber(accountNumber);
        t.setType(type);
        t.setAmount(new BigDecimal(amount));
        t.setBalanceBefore(new BigDecimal(balanceBefore));
        t.setBalanceAfter(new BigDecimal(balanceAfter));
        return t;
    }
}
