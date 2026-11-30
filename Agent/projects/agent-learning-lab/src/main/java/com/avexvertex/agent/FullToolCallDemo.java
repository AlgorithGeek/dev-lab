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

public class FullToolCallDemo {

    public static void main(String[] args) {
        String apiKey = System.getenv("DASHSCOPE_API_KEY");
        String baseUrl = System.getenv("DASHSCOPE_BASE_URL");

        if (apiKey == null || apiKey.isBlank()) {
            System.err.println(
                    "缺少 DASHSCOPE_API_KEY，请在 IDEA 运行配置中填写"
            );
            return;
        }

        if (baseUrl == null || baseUrl.isBlank()) {
            System.err.println(
                    "缺少 DASHSCOPE_BASE_URL，请在 IDEA 运行配置中填写"
            );
            return;
        }

        URI endpoint;

        try {
            endpoint = URI.create(
                    baseUrl.strip().replaceAll("/+$", "")
                            + "/chat/completions"
            );

            if (!"https".equalsIgnoreCase(endpoint.getScheme())
                    || endpoint.getHost() == null
                    || endpoint.getUserInfo() != null
                    || endpoint.getQuery() != null
                    || endpoint.getFragment() != null) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException e) {
            System.err.println(
                    "DASHSCOPE_BASE_URL 格式错误，请填写完整的 HTTPS Base URL"
            );
            return;
        }

        JSONArray tools = buildTools();

        JSONObject userMessage = new JSONObject();
        userMessage.put("role", "user");
        userMessage.put(
                "content",
                "帮我查询 campaign 123 的当前状态"
        );

        JSONArray messages = new JSONArray();
        messages.add(userMessage);

        try (HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build()) {

            String firstResponse = callModel(
                    client,
                    endpoint,
                    apiKey,
                    "First",
                    messages,
                    tools
            );

            JSONObject responseRoot = JSON.parseObject(firstResponse);

            JSONArray choices = responseRoot.getJSONArray("choices");

            if (choices == null || choices.isEmpty()) {
                throw new IllegalStateException(
                        "第一次模型响应中没有 choices"
                );
            }

            JSONObject firstChoice = choices.getJSONObject(0);

            if (firstChoice == null) {
                throw new IllegalStateException(
                        "第一次模型响应中的 choices[0] 不是有效对象"
                );
            }

            JSONObject assistantMessage =
                    firstChoice.getJSONObject("message");

            if (assistantMessage == null) {
                throw new IllegalStateException(
                        "第一次模型响应中没有 assistant message"
                );
            }

            JSONArray toolCalls =
                    assistantMessage.getJSONArray("tool_calls");

            if (toolCalls == null || toolCalls.isEmpty()) {
                throw new IllegalStateException(
                        "模型没有返回 tool_calls"
                );
            }

            if (toolCalls.size() != 1) {
                throw new IllegalStateException(
                        "当前实验只支持一个 Tool Call，实际数量："
                                + toolCalls.size()
                );
            }

            JSONObject toolCall = toolCalls.getJSONObject(0);

            if (toolCall == null) {
                throw new IllegalStateException(
                        "tool_calls[0] 不是有效对象"
                );
            }

            String toolCallId = toolCall.getString("id");

            if (toolCallId == null || toolCallId.isBlank()) {
                throw new IllegalStateException(
                        "Tool Call 中没有有效的 id"
                );
            }

            JSONObject functionCall =
                    toolCall.getJSONObject("function");

            if (functionCall == null) {
                throw new IllegalStateException(
                        "Tool Call 中没有 function 对象"
                );
            }

            String toolName = functionCall.getString("name");

            if (toolName == null || toolName.isBlank()) {
                throw new IllegalStateException(
                        "Tool Call 中没有有效的工具名称"
                );
            }

            String argumentsJson =
                    functionCall.getString("arguments");

            if (argumentsJson == null || argumentsJson.isBlank()) {
                throw new IllegalStateException(
                        "Tool Call 中没有有效的 arguments"
                );
            }

            JSONObject arguments = JSON.parseObject(argumentsJson);

            if (arguments == null) {
                throw new IllegalStateException(
                        "Tool Call arguments 不是有效的 JSON 对象"
                );
            }

            System.out.println("=== Parsed Tool Call ===");
            System.out.println(
                    "Model: " + responseRoot.getString("model")
            );
            System.out.println(
                    "Finish Reason: "
                            + firstChoice.getString("finish_reason")
            );
            System.out.println(
                    "Assistant Content: ["
                            + assistantMessage.getString("content")
                            + "]"
            );
            System.out.println("Tool Call ID: " + toolCallId);
            System.out.println("Tool Name: " + toolName);
            System.out.println("Raw Arguments: " + argumentsJson);
            System.out.println(
                    "Parsed Arguments: "
                            + JSON.toJSONString(arguments)
            );
            System.out.println(
                    "Parsed campaignId: "
                            + arguments.get("campaignId")
            );

            String toolResult = dispatch(
                    toolName,
                    arguments
            );

            System.out.println("=== Tool Execution ===");
            System.out.println("Tool Name: " + toolName);
            System.out.println("Tool Result: " + toolResult);

            JSONObject toolMessage = new JSONObject();
            toolMessage.put("role", "tool");
            toolMessage.put("tool_call_id", toolCallId);
            toolMessage.put("content", toolResult);

            messages.add(assistantMessage);
            messages.add(toolMessage);

            JSONArray messageRoles = new JSONArray();

            for (Object messageValue : messages) {
                JSONObject message = (JSONObject) messageValue;
                messageRoles.add(message.getString("role"));
            }

            System.out.println(
                    "=== Second Request Messages ==="
            );
            System.out.println(
                    "Roles: " + JSON.toJSONString(messageRoles)
            );
            System.out.println(
                    "Messages: " + JSON.toJSONString(messages)
            );

            String secondResponse = callModel(
                    client,
                    endpoint,
                    apiKey,
                    "Second",
                    messages,
                    tools
            );

            JSONObject secondResponseRoot =
                    JSON.parseObject(secondResponse);

            JSONArray secondChoices =
                    secondResponseRoot.getJSONArray("choices");

            if (secondChoices == null || secondChoices.isEmpty()) {
                throw new IllegalStateException(
                        "第二次模型响应中没有 choices"
                );
            }

            JSONObject secondChoice =
                    secondChoices.getJSONObject(0);

            if (secondChoice == null) {
                throw new IllegalStateException(
                        "第二次模型响应中的 choices[0] 不是有效对象"
                );
            }

            JSONObject finalAssistantMessage =
                    secondChoice.getJSONObject("message");

            if (finalAssistantMessage == null) {
                throw new IllegalStateException(
                        "第二次模型响应中没有 assistant message"
                );
            }

            String finalAnswer =
                    finalAssistantMessage.getString("content");

            if (finalAnswer == null || finalAnswer.isBlank()) {
                throw new IllegalStateException(
                        "第二次模型响应中没有最终回答"
                );
            }

            System.out.println("=== Final Answer ===");
            System.out.println(
                    "Model: "
                            + secondResponseRoot.getString("model")
            );
            System.out.println(
                    "Finish Reason: "
                            + secondChoice.getString("finish_reason")
            );
            System.out.println("Content: " + finalAnswer);

        } catch (IOException e) {
            System.err.println(
                    "HTTP 请求失败：" + e.getClass().getSimpleName()
            );
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("HTTP 请求已被中断");
        }
    }

    private static String callModel(
            HttpClient client,
            URI endpoint,
            String apiKey,
            String label,
            JSONArray messages,
            JSONArray tools
    ) throws IOException, InterruptedException {

        JSONObject requestBody = new JSONObject();
        requestBody.put("model", "qwen3.8-max");
        requestBody.put("messages", messages);
        requestBody.put("tools", tools);
        requestBody.put("reasoning_effort", "none");

        String requestJson = JSON.toJSONString(requestBody);

        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(120))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        requestJson,
                        StandardCharsets.UTF_8
                ))
                .build();

        System.out.println(
                "=== " + label + " Request Body ==="
        );
        System.out.println(requestJson);

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString(
                        StandardCharsets.UTF_8
                )
        );

        System.out.println(
                "=== " + label + " Response ==="
        );
        System.out.println("HTTP Status: " + response.statusCode());
        System.out.println("Raw Response:");
        System.out.println(response.body());

        if (response.statusCode() < 200
                || response.statusCode() >= 300) {
            throw new IllegalStateException(
                    "模型请求失败，HTTP Status："
                            + response.statusCode()
            );
        }

        return response.body();
    }

    private static String queryCampaign(
            long campaignId
    ) {
        // 用固定状态模拟业务查询，当前重点是跑通 Tool Calling 闭环
        return "campaignId=%d, status=ACTIVE"
                .formatted(campaignId);
    }

    private static String dispatch(
            String toolName,
            JSONObject arguments
    ) {
        return switch (toolName) {
            case "queryCampaign" ->
                    queryCampaign(
                            readCampaignId(arguments)
                    );

            default ->
                    throw new IllegalArgumentException(
                            "未知工具：" + toolName
                    );
        };
    }

    private static long readCampaignId(
            JSONObject arguments
    ) {
        Object value = arguments.get("campaignId");

        long campaignId = switch (value) {
            case null ->
                    throw new IllegalArgumentException(
                            "缺少参数：campaignId"
                    );

            case Integer id ->
                    id.longValue();

            case Long id ->
                    id;

            default ->
                    throw new IllegalArgumentException(
                            "campaignId 必须是整数"
                    );
        };

        if (campaignId < 1) {
            throw new IllegalArgumentException(
                    "campaignId 必须大于 0"
            );
        }

        return campaignId;
    }

    private static JSONArray buildTools() {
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

        JSONObject function = new JSONObject();
        function.put("name", "queryCampaign");
        function.put("description", "根据 campaignId 查询广告系列当前状态");
        function.put("parameters", parameters);

        JSONObject tool = new JSONObject();
        tool.put("type", "function");
        tool.put("function", function);

        JSONArray tools = new JSONArray();
        tools.add(tool);
        return tools;
        /**
         *
         * [
         *   {
         *     "type": "function",
         *     "function": {
         *       "name": "queryCampaign",
         *       "description": "根据 campaignId 查询广告系列当前状态",
         *       "parameters": {
         *         "type": "object",
         *         "properties": {
         *           "campaignId": {
         *             "type": "integer",
         *             "description": "广告系列 ID",
         *             "minimum": 1
         *           }
         *         },
         *         "required": [
         *           "campaignId"
         *         ],
         *         "additionalProperties": false
         *       }
         *     }
         *   }
         * ]
         *
         */
    }
}
