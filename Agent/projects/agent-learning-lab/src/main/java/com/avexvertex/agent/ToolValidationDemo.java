package com.avexvertex.agent;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;

import java.util.NoSuchElementException;

public class ToolValidationDemo {

    public static void main(String[] args) {
        runCase("A：缺少参数", "{}");
        runCase("B：类型错误", "{\"campaignId\":\"abc\"}");
        runCase("C：范围错误", "{\"campaignId\":-1}");
        runCase("D：正常参数", "{\"campaignId\":123}");
        runCase("E：业务对象不存在", "{\"campaignId\":456}");
    }

    private static void runCase(String label, String argumentsJson) {
        System.out.println("=== Case " + label + " ===");
        System.out.println("Arguments: " + argumentsJson);

        try {
            JSONObject arguments = JSON.parseObject(argumentsJson);
            long campaignId = readCampaignId(arguments);

            // 结构、类型和范围通过后，仍要检查对应业务对象是否真实存在
            if (!campaignExists(campaignId)) {
                throw new NoSuchElementException(
                        "Campaign 不存在：" + campaignId
                );
            }

            System.out.println("Validation: PASS");
            System.out.println("Result: " + queryCampaign(campaignId));
        } catch (IllegalArgumentException e) {
            System.out.println("Validation: FAILED");
            System.out.println("Error: " + e.getMessage());
        } catch (NoSuchElementException e) {
            System.out.println("Validation: PASS");
            System.out.println("Business Validation: FAILED");
            System.out.println("Error: " + e.getMessage());
        }

        System.out.println();
    }

    private static long readCampaignId(JSONObject arguments) {
        // LLM arguments 属于外部输入，不能因为 Tool Schema 存在就跳过运行时校验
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

    private static boolean campaignExists(long campaignId) {
        // 固定数据用于隔离数据库依赖，只观察 Runtime 与 Business Validation 的边界
        return campaignId == 123;
    }

    private static String queryCampaign(long campaignId) {
        return "campaignId=%d, status=ACTIVE".formatted(campaignId);
    }
}
