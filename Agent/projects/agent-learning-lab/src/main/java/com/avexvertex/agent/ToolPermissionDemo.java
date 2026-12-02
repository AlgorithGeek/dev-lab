package com.avexvertex.agent;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;

import java.util.NoSuchElementException;
import java.util.Set;

public class ToolPermissionDemo {

    private static final String CAMPAIGN_READ = "CAMPAIGN_READ";
    private static final String CAMPAIGN_WRITE = "CAMPAIGN_WRITE";

    public static void main(String[] args) {
        UserContext readOnlyUser = new UserContext(
                1001,
                10,
                Set.of(CAMPAIGN_READ)
        );

        runReadCase(
                "A：同租户 Read",
                readOnlyUser,
                "{\"campaignId\":123}"
        );
        runWriteCase(
                "B：无 Write 权限",
                readOnlyUser,
                "{\"campaignId\":123,\"newBudget\":500}"
        );
        runReadCase(
                "C：跨租户 Read",
                readOnlyUser,
                "{\"campaignId\":456}"
        );
        runReadCase(
                "D：模型伪造 tenantId",
                readOnlyUser,
                "{\"campaignId\":456,\"tenantId\":20}"
        );
    }

    private static void runReadCase(
            String label,
            UserContext context,
            String argumentsJson
    ) {
        System.out.println("=== Case " + label + " ===");
        System.out.println("Real UserContext: " + context);
        System.out.println("LLM Arguments: " + argumentsJson);

        try {
            JSONObject arguments = JSON.parseObject(argumentsJson);
            String result = queryCampaign(context, arguments);
            System.out.println("Decision: ALLOW");
            System.out.println("Result: " + result);
        } catch (SecurityException e) {
            System.out.println("Decision: DENY");
            System.out.println("Error: " + e.getMessage());
        }
        System.out.println();
    }

    private static void runWriteCase(
            String label,
            UserContext context,
            String argumentsJson
    ) {
        System.out.println("=== Case " + label + " ===");
        System.out.println("Real UserContext: " + context);
        System.out.println("LLM Arguments: " + argumentsJson);

        try {
            JSONObject arguments = JSON.parseObject(argumentsJson);
            String result = updateBudget(context, arguments);
            System.out.println("Decision: ALLOW");
            System.out.println("Result: " + result);
        } catch (SecurityException e) {
            System.out.println("Decision: DENY");
            System.out.println("Error: " + e.getMessage());
        }
        System.out.println();
    }

    private static String queryCampaign(
            UserContext context,
            JSONObject arguments
    ) {
        requirePermission(context, CAMPAIGN_READ);
        Campaign campaign = findCampaign(readCampaignId(arguments));
        requireSameTenant(context, campaign);
        return "campaignId=%d, tenantId=%d, status=ACTIVE"
                .formatted(campaign.campaignId(), campaign.tenantId());
    }

    private static String updateBudget(
            UserContext context,
            JSONObject arguments
    ) {
        requirePermission(context, CAMPAIGN_WRITE);
        Campaign campaign = findCampaign(readCampaignId(arguments));
        requireSameTenant(context, campaign);
        return "campaignId=%d, budget=%d"
                .formatted(campaign.campaignId(), arguments.getIntValue("newBudget"));
    }

    private static long readCampaignId(JSONObject arguments) {
        Object value = arguments.get("campaignId");
        long campaignId = switch (value) {
            case Integer id -> id.longValue();
            case Long id -> id;
            default -> throw new IllegalArgumentException("campaignId 必须是整数");
        };

        if (campaignId < 1) {
            throw new IllegalArgumentException("campaignId 必须大于 0");
        }
        return campaignId;
    }

    private static void requirePermission(
            UserContext context,
            String permission
    ) {
        if (!context.permissions().contains(permission)) {
            throw new SecurityException("PERMISSION_DENIED");
        }
    }

    private static void requireSameTenant(
            UserContext context,
            Campaign campaign
    ) {
        // 租户来自可信 UserContext，模型 arguments 中的 tenantId 不参与授权判断
        if (context.tenantId() != campaign.tenantId()) {
            throw new SecurityException("PERMISSION_DENIED");
        }
    }

    private static Campaign findCampaign(long campaignId) {
        if (campaignId == 123) {
            return new Campaign(123, 10);
        }
        if (campaignId == 456) {
            return new Campaign(456, 20);
        }
        throw new NoSuchElementException("Campaign 不存在");
    }

    private record UserContext(
            long userId,
            long tenantId,
            Set<String> permissions
    ) {
    }

    private record Campaign(
            long campaignId,
            long tenantId
    ) {
    }
}
