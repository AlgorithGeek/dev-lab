package com.avexvertex.agent;

import java.util.NoSuchElementException;

public class ToolErrorDemo {

    public static void main(String[] args) {
        runCase("A：Success", 123);
        runCase("B：Not Found", 404);
        runCase("C：Unavailable", 500);
        runCase("D：Timeout", 504);
    }

    private static void runCase(String label, long campaignId) {
        System.out.println("=== Case " + label + " ===");
        System.out.println("campaignId: " + campaignId);

        ToolExecutionResult result = executeQueryCampaign(campaignId);

        System.out.println("Success: " + result.success());
        if (result.success()) {
            System.out.println("Content: " + result.content());
        } else {
            System.out.println("Error Type: " + result.errorType());
            System.out.println("Message: " + result.message());
            System.out.println("Retryable: " + result.retryable());
        }
        System.out.println();
    }

    private static ToolExecutionResult executeQueryCampaign(long campaignId) {
        try {
            String content = queryCampaign(campaignId);
            return new ToolExecutionResult(
                    true,
                    content,
                    null,
                    null,
                    false
            );
        } catch (NoSuchElementException e) {
            return failure(
                    ToolErrorType.NOT_FOUND,
                    "Campaign 不存在",
                    false
            );
        } catch (ToolUnavailableException e) {
            return failure(
                    ToolErrorType.UNAVAILABLE,
                    "Campaign 服务暂时不可用",
                    true
            );
        } catch (ToolTimeoutException e) {
            return failure(
                    ToolErrorType.TIMEOUT,
                    "Campaign 查询超时",
                    true
            );
        } catch (RuntimeException e) {
            // 未知内部异常统一映射，避免把堆栈和基础设施细节暴露给模型
            return failure(
                    ToolErrorType.UNKNOWN,
                    "Campaign 查询失败",
                    false
            );
        }
    }

    private static ToolExecutionResult failure(
            ToolErrorType errorType,
            String message,
            boolean retryable
    ) {
        // retryable 只描述恢复可能性，不代表 Application 或模型应立即自动重试
        return new ToolExecutionResult(
                false,
                null,
                errorType,
                message,
                retryable
        );
    }

    private static String queryCampaign(long campaignId) {
        if (campaignId == 123) {
            return "campaignId=123, status=ACTIVE";
        }
        if (campaignId == 404) {
            throw new NoSuchElementException("Campaign 404 不存在");
        }
        if (campaignId == 500) {
            throw new ToolUnavailableException("下游 Campaign 服务不可用");
        }
        if (campaignId == 504) {
            throw new ToolTimeoutException("下游 Campaign 服务响应超时");
        }
        throw new IllegalStateException("未配置的本地模拟场景");
    }

    private enum ToolErrorType {
        NOT_FOUND,
        UNAVAILABLE,
        TIMEOUT,
        UNKNOWN
    }

    private record ToolExecutionResult(
            boolean success,
            String content,
            ToolErrorType errorType,
            String message,
            boolean retryable
    ) {
    }

    private static final class ToolUnavailableException extends RuntimeException {
        private ToolUnavailableException(String message) {
            super(message);
        }
    }

    private static final class ToolTimeoutException extends RuntimeException {
        private ToolTimeoutException(String message) {
            super(message);
        }
    }
}
