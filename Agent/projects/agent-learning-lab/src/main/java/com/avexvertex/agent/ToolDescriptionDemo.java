package com.avexvertex.agent;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

public class ToolDescriptionDemo {

    private static final List<ToolSelectionCase> CASES = List.of(
            new ToolSelectionCase(
                    "campaign 123 当前是什么状态？",
                    "queryCampaign"
            ),
            new ToolSelectionCase(
                    "campaign 123 一天最多能花多少钱？",
                    "queryBudget"
            ),
            new ToolSelectionCase(
                    "campaign 456 是否暂停了？",
                    "queryCampaign"
            ),
            new ToolSelectionCase(
                    "campaign 456 的每日预算是多少？",
                    "queryBudget"
            )
    );

    public static void main(String[] args) {
        String apiKey = System.getenv("DASHSCOPE_API_KEY");
        String baseUrl = System.getenv("DASHSCOPE_BASE_URL");

        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("缺少 DASHSCOPE_API_KEY，请在 IDEA 运行配置中填写");
            return;
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            System.err.println("缺少 DASHSCOPE_BASE_URL，请在 IDEA 运行配置中填写");
            return;
        }

        URI endpoint;
        try {
            endpoint = URI.create(
                    baseUrl.strip().replaceAll("/+$", "") + "/chat/completions"
            );
            if (!"https".equalsIgnoreCase(endpoint.getScheme())
                    || endpoint.getHost() == null
                    || endpoint.getUserInfo() != null
                    || endpoint.getQuery() != null
                    || endpoint.getFragment() != null) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException e) {
            System.err.println("DASHSCOPE_BASE_URL 格式错误，请填写完整的 HTTPS Base URL");
            return;
        }

        try (HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build()) {

            JSONObject summary = new JSONObject();

            for (DescriptionMode mode : DescriptionMode.values()) {
                JSONArray tools = buildTools(mode);
                int correctCount = runCases(
                        client,
                        endpoint,
                        apiKey,
                        mode,
                        tools
                );
                summary.put(mode.name(), correctCount);
            }

            System.out.println("=== Experiment Summary ===");
            for (DescriptionMode mode : DescriptionMode.values()) {
                System.out.printf(
                        "%s Correct: %d/%d%n",
                        mode,
                        summary.getIntValue(mode.name()),
                        CASES.size()
                );
            }

        } catch (IOException e) {
            System.err.println("HTTP 请求失败：" + e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("HTTP 请求已被中断");
        }
    }

    private static int runCases(
            HttpClient client,
            URI endpoint,
            String apiKey,
            DescriptionMode mode,
            JSONArray tools
    ) throws IOException, InterruptedException {
        int correctCount = 0;

        System.out.println("=== Description Mode: " + mode + " ===");
        System.out.println("Tools: " + JSON.toJSONString(tools));

        for (int index = 0; index < CASES.size(); index++) {
            ToolSelectionCase selectionCase = CASES.get(index);
            ToolSelectionResult result = selectTool(
                    client,
                    endpoint,
                    apiKey,
                    tools,
                    selectionCase
            );

            boolean isCorrect = selectionCase.expectedTool()
                    .equals(result.actualTool());
            if (isCorrect) {
                correctCount++;
            }

            System.out.println("--- Case " + (index + 1) + " ---");
            System.out.println("User: " + selectionCase.userQuestion());
            System.out.println("Expected Tool: " + selectionCase.expectedTool());
            System.out.println("Actual Tool: " + result.actualTool());
            System.out.println("Arguments: " + result.argumentsJson());
            System.out.println("Finish Reason: " + result.finishReason());
            System.out.println(
                    "Token Usage: "
                            + result.promptTokens() + " / "
                            + result.completionTokens() + " / "
                            + result.totalTokens()
            );
            System.out.println("Correct: " + isCorrect);
        }

        return correctCount;
    }

    private static ToolSelectionResult selectTool(
            HttpClient client,
            URI endpoint,
            String apiKey,
            JSONArray tools,
            ToolSelectionCase selectionCase
    ) throws IOException, InterruptedException {
        JSONObject userMessage = new JSONObject();
        userMessage.put("role", "user");
        userMessage.put("content", selectionCase.userQuestion());

        JSONArray messages = new JSONArray();
        messages.add(userMessage);

        JSONObject responseRoot = callModel(
                client,
                endpoint,
                apiKey,
                messages,
                tools
        );

        JSONArray choices = responseRoot.getJSONArray("choices");
        if (choices == null || choices.isEmpty()) {
            throw new IllegalStateException("模型响应中没有 choices");
        }

        JSONObject choice = choices.getJSONObject(0);
        JSONObject assistantMessage = choice == null
                ? null
                : choice.getJSONObject("message");
        if (assistantMessage == null) {
            throw new IllegalStateException("模型响应中没有 assistant message");
        }

        String finishReason = choice.getString("finish_reason");
        JSONArray toolCalls = assistantMessage.getJSONArray("tool_calls");
        if (toolCalls == null || toolCalls.isEmpty()) {
            String directAnswer = assistantMessage.getString("content");
            if (directAnswer == null || directAnswer.isBlank()) {
                throw new IllegalStateException(
                        "模型既没有返回 tool_calls，也没有返回直接回答"
                );
            }
            return buildResult(
                    responseRoot,
                    "DIRECT_ANSWER",
                    "-",
                    finishReason
            );
        }
        if (toolCalls.size() != 1) {
            return buildResult(
                    responseRoot,
                    "MULTIPLE_TOOL_CALLS(" + toolCalls.size() + ")",
                    "-",
                    finishReason
            );
        }

        JSONObject toolCall = toolCalls.getJSONObject(0);
        JSONObject functionCall = toolCall == null
                ? null
                : toolCall.getJSONObject("function");
        if (functionCall == null) {
            throw new IllegalStateException("Tool Call 中没有 function 对象");
        }

        String actualTool = functionCall.getString("name");
        String argumentsJson = functionCall.getString("arguments");
        if (actualTool == null || actualTool.isBlank()) {
            throw new IllegalStateException("Tool Call 中没有有效的工具名称");
        }
        if (argumentsJson == null || argumentsJson.isBlank()) {
            throw new IllegalStateException("Tool Call 中没有有效的 arguments");
        }

        // 解析一次确认模型返回的是合法 JSON，实验结果仍保留原始字符串
        if (JSON.parseObject(argumentsJson) == null) {
            throw new IllegalStateException("Tool Call arguments 不是有效的 JSON 对象");
        }

        return buildResult(
                responseRoot,
                actualTool,
                argumentsJson,
                finishReason
        );
    }

    private static JSONObject callModel(
            HttpClient client,
            URI endpoint,
            String apiKey,
            JSONArray messages,
            JSONArray tools
    ) throws IOException, InterruptedException {
        JSONObject requestBody = new JSONObject();
        requestBody.put("model", "qwen3.8-max");
        requestBody.put("messages", messages);
        requestBody.put("tools", tools);
        requestBody.put("reasoning_effort", "none");

        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(120))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        JSON.toJSONString(requestBody),
                        StandardCharsets.UTF_8
                ))
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            System.out.println("Error Response: " + response.body());
            throw new IllegalStateException(
                    "模型请求失败，HTTP Status：" + response.statusCode()
            );
        }

        JSONObject responseRoot = JSON.parseObject(response.body());
        if (responseRoot == null) {
            throw new IllegalStateException("模型响应不是有效的 JSON 对象");
        }
        return responseRoot;
    }

    private static ToolSelectionResult buildResult(
            JSONObject responseRoot,
            String actualTool,
            String argumentsJson,
            String finishReason
    ) {
        JSONObject usage = responseRoot.getJSONObject("usage");
        if (usage == null) {
            throw new IllegalStateException("模型响应中没有 usage");
        }
        for (String field : List.of(
                "prompt_tokens",
                "completion_tokens",
                "total_tokens"
        )) {
            Object value = usage.get(field);
            if (!(value instanceof Integer || value instanceof Long)
                    || usage.getLongValue(field) < 0) {
                throw new IllegalStateException(
                        "模型响应中的 usage." + field + " 必须是非负整数"
                );
            }
        }

        return new ToolSelectionResult(
                actualTool,
                argumentsJson,
                finishReason,
                usage.getLongValue("prompt_tokens"),
                usage.getLongValue("completion_tokens"),
                usage.getLongValue("total_tokens")
        );
    }

    private static JSONArray buildTools(DescriptionMode mode) {
        // 两组实验只改变 Description，Tool Name、Schema、模型和固定问题保持一致
        String campaignDescription = switch (mode) {
            case CLEAR -> "根据 campaignId 查询广告系列当前生命周期状态，例如 ACTIVE、PAUSED 或 ENDED。"
                    + "当用户询问 Campaign 当前状态、是否启用或是否暂停时使用。不用于查询预算。";
            case VAGUE -> "查询广告系列相关信息。";
        };

        String budgetDescription = switch (mode) {
            case CLEAR -> "根据 campaignId 查询广告系列当前每日预算金额。"
                    + "当用户询问预算、一天最多花多少钱或每日预算上限时使用。不用于查询 Campaign 状态。";
            case VAGUE -> "查询广告系列相关数据。";
        };

        JSONArray tools = new JSONArray();
        tools.add(buildCampaignIdTool("queryCampaign", campaignDescription));
        tools.add(buildCampaignIdTool("queryBudget", budgetDescription));
        return tools;
    }

    private static JSONObject buildCampaignIdTool(
            String toolName,
            String description
    ) {
        JSONObject function = new JSONObject();
        function.put("name", toolName);
        function.put("description", description);
        function.put("parameters", buildCampaignIdParameters());

        JSONObject tool = new JSONObject();
        tool.put("type", "function");
        tool.put("function", function);
        return tool;
    }

    private static JSONObject buildCampaignIdParameters() {
        JSONObject campaignIdSchema = new JSONObject();
        campaignIdSchema.put("type", "integer");
        campaignIdSchema.put("description", "广告系列 ID");
        campaignIdSchema.put("minimum", 1);

        JSONObject properties = new JSONObject();
        properties.put("campaignId", campaignIdSchema);

        JSONObject parameters = new JSONObject();
        parameters.put("type", "object");
        parameters.put("properties", properties);
        parameters.put("required", List.of("campaignId"));
        parameters.put("additionalProperties", false);
        return parameters;
    }

    private enum DescriptionMode {
        CLEAR,
        VAGUE
    }

    private record ToolSelectionCase(
            String userQuestion,
            String expectedTool
    ) {
    }

    private record ToolSelectionResult(
            String actualTool,
            String argumentsJson,
            String finishReason,
            long promptTokens,
            long completionTokens,
            long totalTokens
    ) {
    }
}
