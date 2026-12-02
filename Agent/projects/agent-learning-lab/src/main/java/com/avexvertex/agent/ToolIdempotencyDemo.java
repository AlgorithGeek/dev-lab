package com.avexvertex.agent;

import java.util.HashMap;
import java.util.Map;

public class ToolIdempotencyDemo {

    // shortcut: 本地 HashMap 检查不是并发原子的，生产实现需使用唯一约束、事务或原子存储
    private static final Map<String, IdempotencyRecord> IDEMPOTENCY_STORE =
            new HashMap<>();

    private static int balance = 1000;

    public static void main(String[] args) {
        runWithoutProtectionCase();
        runSameKeyCase();
        runDifferentKeyCase();
        runConflictCase();
    }

    private static void runWithoutProtectionCase() {
        resetState();
        chargeMoney(100);
        chargeMoney(100);

        System.out.println("=== Case A：无幂等保护 ===");
        System.out.println("Execution Count: 2");
        System.out.println("Balance: " + balance);
        System.out.println();
    }

    private static void runSameKeyCase() {
        resetState();
        ChargeResult first = executeCharge("payment-001", 100);
        ChargeResult second = executeCharge("payment-001", 100);

        System.out.println("=== Case B：相同 Key 重复调用 ===");
        System.out.println("First Result: " + first);
        System.out.println("Second Result: " + second);
        System.out.println("Balance: " + balance);
        System.out.println();
    }

    private static void runDifferentKeyCase() {
        resetState();
        ChargeResult first = executeCharge("payment-001", 100);
        ChargeResult second = executeCharge("payment-002", 100);

        System.out.println("=== Case C：不同 Key ===");
        System.out.println("First Result: " + first);
        System.out.println("Second Result: " + second);
        System.out.println("Balance: " + balance);
        System.out.println();
    }

    private static void runConflictCase() {
        resetState();
        ChargeResult first = executeCharge("payment-001", 100);

        System.out.println("=== Case D：相同 Key，不同参数 ===");
        System.out.println("First Result: " + first);
        try {
            executeCharge("payment-001", 500);
        } catch (IdempotencyConflictException e) {
            System.out.println("Second Result: IDEMPOTENCY_CONFLICT");
            System.out.println("Error: " + e.getMessage());
        }
        System.out.println("Balance: " + balance);
        System.out.println();
    }

    private static ChargeResult executeCharge(
            String idempotencyKey,
            int amount
    ) {
        IdempotencyRecord existing = IDEMPOTENCY_STORE.get(idempotencyKey);
        if (existing != null) {
            if (existing.amount() != amount) {
                throw new IdempotencyConflictException(
                        "同一幂等 Key 对应了不同 amount"
                );
            }
            return new ChargeResult(
                    existing.result().chargedAmount(),
                    existing.result().balance(),
                    true
            );
        }

        ChargeResult result = chargeMoney(amount);
        IDEMPOTENCY_STORE.put(
                idempotencyKey,
                new IdempotencyRecord(amount, result)
        );
        return result;
    }

    private static ChargeResult chargeMoney(int amount) {
        if (amount < 1) {
            throw new IllegalArgumentException("amount 必须大于 0");
        }
        if (balance < amount) {
            throw new IllegalStateException("余额不足");
        }

        balance -= amount;
        return new ChargeResult(amount, balance, false);
    }

    private static void resetState() {
        balance = 1000;
        IDEMPOTENCY_STORE.clear();
    }

    private record IdempotencyRecord(
            int amount,
            ChargeResult result
    ) {
    }

    private record ChargeResult(
            int chargedAmount,
            int balance,
            boolean reused
    ) {
    }

    private static final class IdempotencyConflictException extends RuntimeException {
        private IdempotencyConflictException(String message) {
            super(message);
        }
    }
}
