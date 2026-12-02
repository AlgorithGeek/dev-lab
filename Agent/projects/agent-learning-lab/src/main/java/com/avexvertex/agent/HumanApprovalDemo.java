package com.avexvertex.agent;

public class HumanApprovalDemo {

    private static int currentBudget = 100;

    public static void main(String[] args) {
        runPendingCase();
        runApproveCase();
        runRejectCase();
        runParameterBindingCase();
    }

    private static void runPendingCase() {
        resetBudget();
        PendingAction action = prepareUpdateBudget(
                "action-pending",
                123,
                5000
        );

        System.out.println("=== Case A：未确认时不执行 ===");
        System.out.println("Pending Action: " + action);
        System.out.println("Budget: " + currentBudget);
        System.out.println();
    }

    private static void runApproveCase() {
        resetBudget();
        PendingAction action = prepareUpdateBudget(
                "action-approved",
                123,
                5000
        );
        action = decide(action, ApprovalStatus.APPROVED);
        execute(action);

        System.out.println("=== Case B：Approve ===");
        System.out.println("Approved Action: " + action);
        System.out.println("Budget: " + currentBudget);
        System.out.println();
    }

    private static void runRejectCase() {
        resetBudget();
        PendingAction action = prepareUpdateBudget(
                "action-rejected",
                123,
                5000
        );
        action = decide(action, ApprovalStatus.REJECTED);

        try {
            execute(action);
        } catch (IllegalStateException e) {
            System.out.println("=== Case C：Reject ===");
            System.out.println("Rejected Action: " + action);
            System.out.println("Execution: BLOCKED");
            System.out.println("Error: " + e.getMessage());
            System.out.println("Budget: " + currentBudget);
            System.out.println();
        }
    }

    private static void runParameterBindingCase() {
        resetBudget();
        PendingAction action = prepareUpdateBudget(
                "action-bound",
                123,
                500
        );
        action = decide(action, ApprovalStatus.APPROVED);

        int regeneratedModelBudget = 5000;
        execute(action);

        System.out.println("=== Case D：确认后参数不能漂移 ===");
        System.out.println("Approved newBudget: " + action.newBudget());
        System.out.println("Regenerated model newBudget: " + regeneratedModelBudget);
        System.out.println("Executed newBudget: " + currentBudget);
        System.out.println();
    }

    private static PendingAction prepareUpdateBudget(
            String actionId,
            long campaignId,
            int newBudget
    ) {
        // Pending Action 固化用户将要确认的对象和参数，准备阶段不产生副作用
        return new PendingAction(
                actionId,
                "updateBudget",
                campaignId,
                currentBudget,
                newBudget,
                ApprovalStatus.PENDING
        );
    }

    private static PendingAction decide(
            PendingAction action,
            ApprovalStatus status
    ) {
        if (action.status() != ApprovalStatus.PENDING) {
            throw new IllegalStateException("Action 已经完成审批");
        }
        if (status == ApprovalStatus.PENDING) {
            throw new IllegalArgumentException("审批结果不能仍是 PENDING");
        }
        return new PendingAction(
                action.actionId(),
                action.toolName(),
                action.campaignId(),
                action.oldBudget(),
                action.newBudget(),
                status
        );
    }

    private static void execute(PendingAction action) {
        if (action.status() != ApprovalStatus.APPROVED) {
            throw new IllegalStateException("ACTION_NOT_APPROVED");
        }
        if (currentBudget != action.oldBudget()) {
            throw new IllegalStateException("BUSINESS_STATE_CHANGED");
        }

        // 只执行 Pending Action 中已经确认的参数，不重新读取模型生成值
        currentBudget = action.newBudget();
    }

    private static void resetBudget() {
        currentBudget = 100;
    }

    private enum ApprovalStatus {
        PENDING,
        APPROVED,
        REJECTED
    }

    private record PendingAction(
            String actionId,
            String toolName,
            long campaignId,
            int oldBudget,
            int newBudget,
            ApprovalStatus status
    ) {
    }
}
