package com.avexvertex.agent;

import com.alibaba.fastjson2.JSONObject;

public class ToolDispatcherDemo {

    public static void main(String[] args) {
        String toolName = "queryBudget";
        JSONObject arguments = JSONObject.parseObject("""
            {"campaignId": 123}
            """);

        String toolResult = dispatch(toolName, arguments);
        System.out.println(toolResult);
    }

    private static String dispatch(String toolName, JSONObject arguments) {
        return switch (toolName) {
            case "queryCampaign" -> queryCampaign(readCampaignId(arguments));
            case "queryBudget" -> queryBudget(readCampaignId(arguments));
            default -> throw new IllegalArgumentException("未知工具：" + toolName);
        };
    }

    private static long readCampaignId(JSONObject arguments) {
        Object value = arguments.get("campaignId");

        long campaignId = switch (value) {
            case null -> throw new IllegalArgumentException("缺少参数：campaignId");
            case Integer id -> id.longValue();
            case Long id -> id;
            default -> throw new IllegalArgumentException("campaignId 必须是整数");
        };

        if (campaignId < 1) {
            throw new IllegalArgumentException("campaignId 必须大于 0");
        }
        return campaignId;
    }

    private static String queryBudget(long campaignId) {
        // 用固定预算模拟查询结果，方便和活动状态查询区分
        return "campaignId=%d, dailyBudget=100.00".formatted(campaignId);
    }

    private static String queryCampaign(long campaignId) {
        // 用固定状态模拟查询结果，方便观察参数是否传到工具方法
        return "campaignId=%d, status=ACTIVE".formatted(campaignId);
    }
}