# Node 026：第一次完整 Tool Call

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：理论 + 完整 Java 实验篇  
> 学习定位：第一次把 Tool Definition、参数 Schema、Tool Dispatcher 真正串起来，完成一轮真实的 Tool Calling 闭环。  
> 本篇核心：让模型真实返回 `tool_calls`，由 Java Application 执行本地工具，再把 Tool Result 回传给模型，最后得到自然语言回答。  
> 本篇边界：只做 **单个 Tool、单次 Tool Call、一次工具执行、一次结果回传**。暂不展开多个 Tools、复杂参数校验、Tool Error、权限、Human Approval、幂等性、Agent Loop。  
> 当前技术栈：Java 21 + JDK `HttpClient` + FastJSON2 + 阿里云百炼 OpenAI-compatible Chat Completions API。  
> 前置要求：Node 022～025 已完成，尤其已经有能够本地工作的 `ToolDispatcherDemo`。

---

# 一、本篇为什么存在？

前面四个 Node，我们一直在拆 Tool Calling：

```text
Node 022
Tool Calling 是什么？
    ↓
模型可以决定调用工具

Node 023
Tool Definition 是什么？
    ↓
Application 如何告诉模型有哪些工具

Node 024
Tool 参数 Schema 是什么？
    ↓
模型如果决定调用 Tool，
arguments 应该长什么样

Node 025
Tool Dispatcher 是什么？
    ↓
Application 如何根据 toolName
找到真正的 Java 方法
```

但是到目前为止，我们还没有真正做到：

```text
让真实模型返回 Tool Call
```

Node 025 的 `ToolDispatcherDemo` 里，我们实际上是在手工模拟：

```java
String toolName = "queryCampaign";

JSONObject arguments =
    JSONObject.parseObject("""
        {"campaignId": 123}
        """);
```

也就是说，我们假设：

```text
模型已经返回 Tool Call
```

然后只验证：

```text
Tool Call
    ↓
Dispatcher
    ↓
Java Method
```

Node 026 要补上真正缺失的部分。

---

# 二、本篇最终要跑通什么？

目标链路：

```text
用户
 ↓
Java Application
 ↓
第一次请求 LLM
 │
 │ messages
 │ tools
 ▼
LLM
 ↓
返回 Tool Call
 ↓
Java 解析 tool_calls
 ↓
Tool Dispatcher
 ↓
queryCampaign(...)
 ↓
Tool Result
 ↓
Java 把 Tool Result 加入 messages
 ↓
第二次请求 LLM
 ↓
LLM 根据 Tool Result 生成最终答案
 ↓
用户
```

这就是我们第一次真正跑通：

# 完整 Tool Calling 闭环

---

# 三、先看一个具体场景

用户问：

```text
帮我查询 campaign 123 的当前状态。
```

模型本身并不知道我们系统里的 campaign 123。

所以 Java 会告诉模型：

```text
我有一个 Tool：

queryCampaign

它可以根据 campaignId
查询广告系列当前状态
```

模型看到用户问题后，可能返回：

```json
{
  "tool_calls": [
    {
      "id": "call_xxx",
      "type": "function",
      "function": {
        "name": "queryCampaign",
        "arguments": "{\"campaignId\":123}"
      }
    }
  ]
}
```

注意：

```text
模型没有真的查询数据库。
```

它只是告诉 Application：

```text
请调用 queryCampaign
参数 campaignId = 123
```

然后 Application 真正执行：

```java
queryCampaign(123)
```

得到：

```text
campaignId=123, status=ACTIVE
```

再把结果告诉模型：

```json
{
  "role": "tool",
  "tool_call_id": "call_xxx",
  "content": "campaignId=123, status=ACTIVE"
}
```

模型最后可能回答：

```text
Campaign 123 当前状态为 ACTIVE。
```

这才是完整闭环。

---

# 四、为什么通常需要两次模型请求？

第一次请求：

```text
用户问题
+
Tool Definitions
```

模型负责决定：

```text
要不要用 Tool？
用哪个 Tool？
传什么参数？
```

但模型此时并不知道 Tool 的真实执行结果。

真正的业务数据只有 Application 执行：

```java
queryCampaign(123)
```

之后才能得到。

因此需要第二次请求：

```text
用户原问题
+
模型刚才的 Tool Call
+
真实 Tool Result
```

模型才能基于真实结果生成最终答案。

所以可以先记住：

```text
第一次调用模型
=
决策

Application
=
执行

第二次调用模型
=
基于结果生成答案
```

---

# 五、把 Node 022～025 放回整条链

```text
Tool Definition
Node 023
    ↓
Parameters Schema
Node 024
    ↓
LLM
    ↓
Tool Call
    ↓
Tool Dispatcher
Node 025
    ↓
Java Method
    ↓
Tool Result
    ↓
LLM
    ↓
Final Answer
```

Node 026 的任务就是：

> **把这些已经认识的零件真正接起来。**

---

# 六、第一次请求里真正加入 tools

普通 Chat Completions 请求可能是：

```json
{
  "model": "qwen3.8-max",
  "messages": [
    {
      "role": "user",
      "content": "你好"
    }
  ]
}
```

Tool Calling 请求则会额外加入：

```json
"tools": [...]
```

例如：

```json
{
  "model": "qwen3.8-max",
  "messages": [
    {
      "role": "user",
      "content": "帮我查询 campaign 123 的当前状态"
    }
  ],
  "tools": [
    {
      "type": "function",
      "function": {
        "name": "queryCampaign",
        "description": "根据 campaignId 查询广告系列当前状态",
        "parameters": {
          "type": "object",
          "properties": {
            "campaignId": {
              "type": "integer",
              "description": "广告系列 ID"
            }
          },
          "required": [
            "campaignId"
          ],
          "additionalProperties": false
        }
      }
    }
  ]
}
```

这就是 Node 023 + Node 024 真正进入 API 请求的地方。

---

# 七、Tool Definition 并不会自动执行 Java 代码

请求里写：

```json
{
  "name": "queryCampaign"
}
```

不意味着 Provider 能访问：

```java
private static String queryCampaign(long campaignId)
```

Provider 看不到我们的：

```text
JVM
Spring Bean
Service
Database
```

Tool Definition 只是：

```text
能力描述
```

真正的方法依然在我们自己的 Application 中执行。

---

# 八、第一次响应和普通聊天响应可能不同

普通回答通常关注：

```text
choices[0].message.content
```

模型如果决定调用 Tool，重点则变成：

```text
choices[0].message.tool_calls
```

示意：

```json
{
  "choices": [
    {
      "message": {
        "role": "assistant",
        "content": null,
        "tool_calls": [
          {
            "id": "call_abc123",
            "type": "function",
            "function": {
              "name": "queryCampaign",
              "arguments": "{\"campaignId\":123}"
            }
          }
        ]
      }
    }
  ]
}
```

所以 Java 代码不能再只读取：

```java
message.getString("content")
```

而必须判断：

```text
有没有 tool_calls
```

---

# 九、Tool Call 最重要的三个信息

当前 Node 先关注：

```text
id
name
arguments
```

例如：

```json
{
  "id": "call_abc123",
  "function": {
    "name": "queryCampaign",
    "arguments": "{\"campaignId\":123}"
  }
}
```

---

# 十、name 是什么？

```text
name = queryCampaign
```

表示：

```text
模型希望调用哪个 Tool
```

随后可以交给 Node 025 的：

```java
dispatch(toolName, arguments)
```

---

# 十一、arguments 是什么？

例如：

```json
"arguments": "{\"campaignId\":123}"
```

这里非常容易踩坑：

> **OpenAI-compatible Tool Call 中的 `function.arguments` 是 JSON 格式字符串。**

它不是已经解析好的：

```java
JSONObject
```

所以 Java 需要先：

```java
String argumentsJson =
    functionCall.getString("arguments");
```

得到：

```text
{"campaignId":123}
```

然后再：

```java
JSONObject arguments =
    JSON.parseObject(argumentsJson);
```

---

# 十二、为什么 arguments 看起来“套了两层 JSON”？

因为整个 API Response 本身是 JSON。

其中：

```text
arguments
```

字段的值又是一段 JSON 文本。

所以原始响应里会看到：

```json
"arguments": "{\"campaignId\":123}"
```

第一层解析后得到 Java String：

```text
{"campaignId":123}
```

第二层解析后才得到真正可操作的：

```java
JSONObject
```

---

# 十三、Tool Call ID 是什么？

例如：

```text
call_abc123
```

它不是：

```text
campaignId
```

也不是：

```text
Tool Name
```

它表示：

```text
这一具体 Tool Call 的关联 ID
```

后面 Application 返回 Tool Result 时，需要告诉模型：

```text
这个结果对应哪一次 Tool Call
```

于是 Tool Message 中需要：

```json
{
  "role": "tool",
  "tool_call_id": "call_abc123",
  "content": "campaignId=123, status=ACTIVE"
}
```

---

# 十四、为什么必须有 tool_call_id？

以后一个模型响应可能同时有：

```text
Tool Call A
Tool Call B
Tool Call C
```

Application 执行后会得到：

```text
Result A
Result B
Result C
```

模型必须知道：

```text
哪个 Result 对应哪个 Tool Call
```

所以需要：

```text
tool_call_id
```

即使当前只处理一个 Tool Call，也从现在开始建立正确认知。

---

# 十五、第二次请求的 messages 长什么样？

第一次请求之前：

```json
[
  {
    "role": "user",
    "content": "帮我查询 campaign 123 的当前状态"
  }
]
```

第一次模型响应后，需要加入模型原始的 Assistant Tool Call Message：

```json
{
  "role": "assistant",
  "content": null,
  "tool_calls": [
    {
      "id": "call_abc123",
      "type": "function",
      "function": {
        "name": "queryCampaign",
        "arguments": "{\"campaignId\":123}"
      }
    }
  ]
}
```

然后再加入 Tool Result：

```json
{
  "role": "tool",
  "tool_call_id": "call_abc123",
  "content": "campaignId=123, status=ACTIVE"
}
```

于是第二次请求的消息顺序是：

```text
User
Assistant(tool_calls)
Tool
```

---

# 十六、为什么 Assistant Tool Call Message 也必须保留？

因为模型需要看到完整上下文：

```text
我刚才请求调用了哪个 Tool
```

然后才看到：

```text
Application 返回了什么 Tool Result
```

如果只发：

```text
role=tool
```

却没有上一轮：

```text
assistant.tool_calls
```

调用链就不完整。

所以：

> **Tool Call 本身也是对话历史的一部分。**

---

# 十七、三种 Message Role 再区分一次

## user

```text
用户说的话
```

例如：

```text
帮我查询 campaign 123 的当前状态
```

## assistant

```text
模型的输出
```

既可能是：

```text
自然语言 content
```

也可能是：

```text
tool_calls
```

## tool

```text
Application 执行工具后产生的结果
```

例如：

```text
campaignId=123, status=ACTIVE
```

这三者语义完全不同。

---

# 十八、本篇继续使用模拟业务数据

不要接真实数据库。

当前目标不是：

```text
测试 MySQL
测试 Redis
测试广告业务接口
```

而是：

```text
验证真实 Tool Calling 协议闭环
```

所以继续使用：

```java
private static String queryCampaign(
        long campaignId
) {
    return "campaignId=%d, status=ACTIVE"
        .formatted(campaignId);
}
```

反而最合适。

---

# 十九、建议新建 FullToolCallDemo

不要把：

```text
ToolDispatcherDemo
```

直接改复杂。

建议新增：

```text
FullToolCallDemo.java
```

原因：

```text
ToolDispatcherDemo
```

继续保留作为 Node 025 的学习快照。

而：

```text
FullToolCallDemo
```

专门承担 Node 026。

这样以后回头看代码时：

```text
025：
本地模拟 Tool Call

026：
真实模型 Tool Call
```

非常清楚。

---

# 二十、第一版实验不要一次写完

建议按五个阶段实现。

```text
阶段 1：
构造 Tool Definition

阶段 2：
第一次真实请求模型

阶段 3：
解析真实 tool_calls

阶段 4：
调用 Dispatcher 执行 Tool

阶段 5：
回传 Tool Result，再请求模型得到 Final Answer
```

每一步都能单独检查。

---

# 二十一、阶段 1：构造 Tool Definition

先构造 campaignId：

```java
JSONObject campaignIdSchema =
    new JSONObject();

campaignIdSchema.put(
    "type",
    "integer"
);

campaignIdSchema.put(
    "description",
    "广告系列 ID"
);
```

properties：

```java
JSONObject properties =
    new JSONObject();

properties.put(
    "campaignId",
    campaignIdSchema
);
```

parameters：

```java
JSONObject parameters =
    new JSONObject();

parameters.put(
    "type",
    "object"
);

parameters.put(
    "properties",
    properties
);

parameters.put(
    "required",
    List.of("campaignId")
);

parameters.put(
    "additionalProperties",
    false
);
```

function：

```java
JSONObject function =
    new JSONObject();

function.put(
    "name",
    "queryCampaign"
);

function.put(
    "description",
    "根据 campaignId 查询广告系列当前状态"
);

function.put(
    "parameters",
    parameters
);
```

tool：

```java
JSONObject tool =
    new JSONObject();

tool.put(
    "type",
    "function"
);

tool.put(
    "function",
    function
);
```

最后：

```java
JSONArray tools =
    new JSONArray();

tools.add(tool);
```

---

# 二十二、阶段 2：发送第一次真实请求

messages：

```java
JSONArray messages =
    new JSONArray();
```

User Message：

```java
JSONObject userMessage =
    new JSONObject();

userMessage.put(
    "role",
    "user"
);

userMessage.put(
    "content",
    "帮我查询 campaign 123 的当前状态"
);

messages.add(userMessage);
```

请求体：

```java
JSONObject requestBody =
    new JSONObject();

requestBody.put(
    "model",
    MODEL
);

requestBody.put(
    "messages",
    messages
);

requestBody.put(
    "tools",
    tools
);
```

然后继续沿用之前已经学过的：

```text
HttpClient
HttpRequest
HttpResponse
```

发起 Chat Completions 请求。

---

# 二十三、第一次请求真正期待什么？

不是：

```text
Campaign 123 当前状态为 ACTIVE。
```

而是：

```text
tool_calls
```

所以第一次成功的核心标准是：

> **模型真的返回了可执行 Tool Call。**

---

# 二十四、模型也可能不调用 Tool

Tool Calling 不是：

```text
只要传 tools
模型就一定调用
```

模型仍可能直接返回自然语言。

所以 Application 必须检查：

```text
tool_calls 是否存在
```

当前实验中，如果没有：

```text
明确记录：
模型未返回 tool_calls
```

不要伪造调用。

---

# 二十五、当前先不要折腾 tool_choice

某些 OpenAI-compatible API 支持：

```text
tool_choice
```

例如：

```text
auto
none
指定 Tool
required
```

但不同模型、思考模式和 Provider 对具体选项的支持并不完全一致。

当前学习目标是：

```text
让用户问题和 Tool Description
自然促使模型调用 queryCampaign
```

所以第一版先不依赖复杂的强制策略。

---

# 二十六、阶段 3：解析真实 Tool Call

先解析外层 Response：

```java
JSONObject root =
    JSON.parseObject(responseBody);
```

然后：

```java
JSONArray choices =
    root.getJSONArray("choices");
```

取第一项：

```java
JSONObject choice =
    choices.getJSONObject(0);
```

取 message：

```java
JSONObject assistantMessage =
    choice.getJSONObject("message");
```

读取：

```java
JSONArray toolCalls =
    assistantMessage.getJSONArray(
        "tool_calls"
    );
```

---

# 二十七、先检查 tool_calls

```java
if (toolCalls == null
        || toolCalls.isEmpty()) {

    throw new IllegalStateException(
        "模型没有返回 tool_calls"
    );
}
```

当前 Node 只处理：

```text
一个 Tool Call
```

所以：

```java
JSONObject toolCall =
    toolCalls.getJSONObject(0);
```

---

# 二十八、读取 Tool Call ID

```java
String toolCallId =
    toolCall.getString("id");
```

这个值一定要保留。

---

# 二十九、读取 function

```java
JSONObject functionCall =
    toolCall.getJSONObject(
        "function"
    );
```

读取 Tool Name：

```java
String toolName =
    functionCall.getString("name");
```

读取 arguments JSON String：

```java
String argumentsJson =
    functionCall.getString(
        "arguments"
    );
```

建议真实打印：

```java
System.out.println(
    "Tool Call ID: " + toolCallId
);

System.out.println(
    "Tool Name: " + toolName
);

System.out.println(
    "Tool Arguments: "
        + argumentsJson
);
```

---

# 三十、二次解析 arguments

```java
JSONObject arguments =
    JSON.parseObject(
        argumentsJson
    );
```

现在才真正得到：

```java
{
    "campaignId": 123
}
```

---

# 三十一、阶段 4：接上 Node 025 的 Dispatcher

```java
String toolResult =
    dispatch(
        toolName,
        arguments
    );
```

如果模型返回：

```text
queryCampaign
```

最终会执行：

```java
queryCampaign(123)
```

这就是 Node 025 真正接到真实 LLM 的瞬间。

---

# 三十二、Node 025 和 Node 026 的差别现在非常清楚

Node 025：

```text
toolName
=
手写

arguments
=
手写
```

Node 026：

```text
toolName
=
真实模型返回

arguments
=
真实模型返回
```

而：

```java
dispatch(...)
```

几乎可以保持不变。

---

# 三十三、阶段 5：构造 Tool Message

执行后：

```java
String toolResult =
    "campaignId=123, status=ACTIVE";
```

构造：

```java
JSONObject toolMessage =
    new JSONObject();

toolMessage.put(
    "role",
    "tool"
);

toolMessage.put(
    "tool_call_id",
    toolCallId
);

toolMessage.put(
    "content",
    toolResult
);
```

最终结构：

```json
{
  "role": "tool",
  "tool_call_id": "call_abc123",
  "content": "campaignId=123, status=ACTIVE"
}
```

---

# 三十四、把历史补完整

先加入模型第一轮原始 Assistant Message：

```java
messages.add(
    assistantMessage
);
```

然后：

```java
messages.add(
    toolMessage
);
```

此时：

```text
messages roles
=
[user, assistant, tool]
```

---

# 三十五、为什么尽量保留原始 Assistant Message？

因为第一次响应中的 Assistant Message 可能包含：

```text
role
content
tool_calls
Provider 扩展字段
```

学习阶段直接保留原始结构：

```text
最不容易漏字段
```

也能更直观地看到：

```text
Tool Call 本身就是 Message 的一部分
```

---

# 三十六、发送第二次请求

第二次请求仍然是：

```text
Chat Completions
```

核心区别只是：

```text
messages 已经变化
```

第一次：

```text
[user]
```

第二次：

```text
[user, assistant(tool_calls), tool]
```

因此可以复用同一个：

```java
callModel(messages, tools)
```

---

# 三十七、第二次响应期待什么？

这次我们期望：

```text
content
```

例如：

```json
{
  "choices": [
    {
      "message": {
        "role": "assistant",
        "content": "Campaign 123 当前状态为 ACTIVE。"
      }
    }
  ]
}
```

读取：

```java
String finalAnswer =
    secondMessage.getString(
        "content"
    );
```

然后：

```java
System.out.println(
    "Final Answer: "
        + finalAnswer
);
```

---

# 三十八、完整闭环终于形成

```text
User
 │
 │ 帮我查 campaign 123
 ▼
LLM
 │
 │ queryCampaign(123)
 ▼
Application
 │
 ▼
Dispatcher
 │
 ▼
queryCampaign(123)
 │
 │ status=ACTIVE
 ▼
Application
 │
 │ role=tool
 ▼
LLM
 │
 │ Campaign 123 当前是 ACTIVE
 ▼
Final Answer
```

---

# 三十九、推荐的 main 方法骨架

可以先理解成：

```java
public static void main(
        String[] args
) throws Exception {

    JSONArray tools =
        buildTools();

    JSONArray messages =
        new JSONArray();

    messages.add(
        buildUserMessage()
    );

    String firstResponse =
        callModel(
            messages,
            tools
        );

    JSONObject assistantMessage =
        readAssistantMessage(
            firstResponse
        );

    ToolCallData toolCall =
        readToolCall(
            assistantMessage
        );

    String toolResult =
        dispatch(
            toolCall.name(),
            toolCall.arguments()
        );

    messages.add(
        assistantMessage
    );

    messages.add(
        buildToolMessage(
            toolCall.id(),
            toolResult
        )
    );

    String secondResponse =
        callModel(
            messages,
            tools
        );

    String finalAnswer =
        readFinalAnswer(
            secondResponse
        );

    System.out.println(
        finalAnswer
    );
}
```

---

# 四十、可以定义一个简单的 ToolCallData

例如：

```java
private record ToolCallData(
    String id,
    String name,
    JSONObject arguments
) {
}
```

这样不用到处传：

```text
id
name
arguments
```

不过这不是必须项。

如果当前想保持最少新概念，也可以继续直接使用：

```text
JSONObject
```

---

# 四十一、callModel 为什么值得抽出来？

因为两次请求本质上都是：

```text
POST Chat Completions
```

区别只是：

```text
messages
```

不同。

因此：

```java
private static String callModel(
        JSONArray messages,
        JSONArray tools
)
```

可以复用：

```text
第一次模型请求
第二次模型请求
```

而不需要复制 HTTP 代码。

---

# 四十二、不要打印 API Key

学习阶段可以打印：

```text
Request Body
Raw Response
HTTP Status
```

但不要打印：

```text
Authorization
DASHSCOPE_API_KEY
```

API Key 继续从环境变量读取。

---

# 四十三、HTTP 非 2xx 继续明确失败

沿用 Node 020：

```java
if (response.statusCode() / 100 != 2) {
    throw new IllegalStateException(
        "LLM API 请求失败，HTTP "
            + response.statusCode()
            + "\n"
            + response.body()
    );
}
```

当前不重新学习 Retry。

---

# 四十四、Response 也不能盲目信任

至少检查：

```text
choices 是否存在

choices 是否为空

message 是否存在

tool_calls 是否存在

tool_call id 是否为空

function 是否存在

name 是否为空

arguments 是否为空
```

当前只做基本防御即可。

不要扩展成完整 Validator Framework。

---

# 四十五、第一次响应 content 可能是 null

例如：

```json
{
  "role": "assistant",
  "content": null,
  "tool_calls": [...]
}
```

这是正常的。

因为这轮模型的输出形式是：

```text
Tool Call
```

而不是：

```text
Final Answer
```

所以不能再沿用普通 Chat 的判断：

```java
content == null
→ 一定失败
```

---

# 四十六、Tool-aware Response Parser 和普通 Parser 的区别

普通 Chat：

```text
只关心 content
```

Tool Calling：

```text
可能是 content

也可能是 tool_calls
```

这就是为什么 Agent Runtime 的 Response 处理会更复杂。

---

# 四十七、当前不要做 Streaming Tool Call

建议：

```json
"stream": false
```

原因是 Streaming Tool Call 还会涉及：

```text
tool_calls delta
arguments 分片
index
多块拼接
```

这会把 Node 016 和 Node 026 两个问题混在一起。

当前先用同步非流式方式把闭环跑通。

---

# 四十八、当前不要做多个 Tools

只注册：

```text
queryCampaign
```

不要同时放：

```text
queryBudget
queryMetrics
queryAccount
```

因为多个 Tools 会引入新的问题：

```text
模型为什么选 A 不选 B？
Tool Description 是否有歧义？
职责是否重叠？
```

那是 Node 027 / 028。

---

# 四十九、当前不要写 while

如果第二次模型响应又出现：

```text
tool_calls
```

不要自动继续执行。

因为一旦写：

```java
while (hasToolCall) {
    ...
}
```

你就已经开始进入：

```text
Agent Loop
Termination
MAX_TURNS
无限循环
```

这属于后面的 Node。

当前可以明确：

```text
第二次如果再次返回 Tool Call
→ 停止并记录
```

---

# 五十、为什么当前仍然不是 Agent Loop？

因为流程是固定的：

```text
第一次 LLM
 ↓
一次 Tool
 ↓
第二次 LLM
 ↓
结束
```

而 Agent Loop 是：

```text
while (...) {
    LLM
    ↓
    可能 Tool
    ↓
    再 LLM
    ↓
    再 Tool
}
```

Node 026 只是：

```text
单次 Tool Call 闭环
```

---

# 五十一、建议真实打印哪些东西？

至少：

```text
=== First Request ===

=== First Raw Response ===

=== Tool Call ===
Tool Call ID:
Tool Name:
Arguments:

=== Tool Result ===

=== Second Request Messages ===

=== Second Raw Response ===

=== Final Answer ===
```

这样你第一次就能肉眼看清整条链。

---

# 五十二、为什么保留 Raw Response 很重要？

因为这是你第一次真实看到：

```text
tool_calls 到底长什么样

arguments 是不是 String

tool_call_id 在哪里

content 是否为 null

finish_reason 是什么

usage 怎么变化
```

这些真实数据比只打印最终答案更有学习价值。

---

# 五十三、Token Usage 也值得观察

Tool Definition 本身会作为输入的一部分被模型处理。

第二次请求又携带：

```text
User Message
Assistant Tool Call
Tool Result
```

所以 Tool Calling 通常会比一次普通 Chat 使用更多：

```text
Input Token
```

当前只记录。

不要在本篇展开：

```text
Token Optimization
```

---

# 五十四、做一个很有价值的 A/B 实验

第一次让 Tool 返回：

```text
status=ACTIVE
```

跑完整链路。

然后只修改本地 Tool：

```text
status=PAUSED
```

再跑一次。

观察最终回答是否从：

```text
ACTIVE
```

变成：

```text
PAUSED
```

如果跟着变化，就能比较有力地验证：

```text
Final Answer
确实来自 Tool Result
```

而不是模型提前猜测。

---

# 五十五、再做一个参数提取实验

第一次：

```text
帮我查询 campaign 123 的当前状态
```

观察：

```json
{"campaignId":123}
```

第二次：

```text
帮我查询 campaign 456 的当前状态
```

观察模型是否变成：

```json
{"campaignId":456}
```

这验证：

```text
模型确实从用户问题中抽取参数
```

---

# 五十六、不要做太多 Case

当前做到：

```text
Case A：
123 → Tool Call → ACTIVE

Case B：
Tool Result ACTIVE → PAUSED

Case C：
123 → 456 参数变化
```

已经足够。

当前目标是：

```text
理解链路
```

不是做大规模 Evaluation。

---

# 五十七、为什么 queryCampaign 非常适合第一次实验？

因为它是：

```text
Read Tool
```

只查询，不产生副作用。

即使逻辑有问题，也不会：

```text
修改预算
暂停广告
删除数据
发送通知
```

Write Tool 的风险控制后面再学。

---

# 五十八、Application 才是执行控制中心

完整链路中，Application 掌握：

```text
提供哪些 Tool

接受哪个 Tool Call

怎么解析 arguments

调用哪个 Java 方法

是否有权限执行

Tool Result 返回什么

是否继续调用模型
```

所以：

> **LLM 是决策组件，不是无限权限的执行主体。**

---

# 五十九、“模型调用工具”其实是一个简化说法

更精确的说法是：

```text
模型生成 Tool Call Request

Application 解释并执行它

然后把结果反馈给模型
```

这个认知会直接影响以后：

```text
权限
审批
幂等
安全
审计
```

的设计。

---

# 六十、为什么现在仍然不用 Spring AI？

如果现在直接写：

```java
@Tool
```

框架可能自动帮我们做：

```text
Tool Definition
Tool 注册
tool_calls 解析
参数绑定
方法调用
Tool Result
继续模型请求
```

看起来代码很少。

但也正因为这样：

```text
026 的核心链路全被隐藏了
```

当前阶段继续使用：

```text
JDK HttpClient
FastJSON2
```

学习价值最高。

---

# 六十一、以后看到 @Tool 时脑中应该出现什么？

```text
扫描 Tool
 ↓
生成 Tool Definition
 ↓
注册 name → method
 ↓
把 tools 发给 LLM
 ↓
解析 tool_calls
 ↓
arguments → Java 参数
 ↓
调用方法
 ↓
Tool Result → Tool Message
 ↓
继续调用 LLM
```

注解不是魔法。

只是框架帮我们封装了这些步骤。

---

# 六十二、当前最重要的数据流

一定要能自己说出来：

```text
User Message
    ↓
First LLM Request
    ↓
Assistant Tool Call
    ↓
Tool Call ID
Tool Name
Arguments
    ↓
Application
    ↓
Tool Dispatcher
    ↓
Java Method
    ↓
Tool Result
    ↓
Tool Message
    ↓
Second LLM Request
    ↓
Final Assistant Message
```

---

# 六十三、最小成功标准

Node 026 至少要真实看到：

```text
1. 第一次 HTTP 请求成功

2. 模型真实返回 tool_calls

3. Tool Name = queryCampaign

4. arguments 中真实出现 campaignId

5. Java Dispatcher 被真实调用

6. queryCampaign 真正执行

7. 得到 Tool Result

8. Tool Result 作为 role=tool 回传

9. tool_call_id 正确关联

10. 第二次 HTTP 请求成功

11. 模型根据 Tool Result 生成最终答案
```

缺掉关键环节，就还不能说：

```text
完整 Tool Call 已跑通
```

---

# 六十四、哪些情况不能误记为完成？

只手写：

```text
queryCampaign
```

属于 Node 025。

模型返回 Tool Call，但没执行 Java：

```text
只完成前半段
```

执行了 Java，但没回传结果：

```text
还没闭环
```

回传了结果，但没有第二次模型回答：

```text
仍未完整闭环
```

---

# 六十五、实验记录模板

> 本节保留实验前使用的记录格式示例，真实运行结果已填写在文末“实验记录”中。

## Case A：第一次完整 Tool Call

用户问题：

```text
帮我查询 campaign 123 的当前状态。
```

第一次请求：

```text
HTTP Status：
Model：
finish_reason：
```

真实 Tool Call：

```json
待填写
```

解析：

```text
Tool Call ID：
Tool Name：
Raw Arguments：
Parsed campaignId：
```

Java Tool Result：

```text
待填写
```

第二次 messages roles：

```text
待填写
```

第二次请求：

```text
HTTP Status：
Model：
finish_reason：
```

Final Answer：

```text
待填写
```

Token：

```text
First：
Second：
```

---

# 六十六、Case B：修改 Tool Result

第一次：

```text
Tool Result：
status=ACTIVE

Final Answer：
待填写
```

第二次：

```text
Tool Result：
status=PAUSED

Final Answer：
待填写
```

观察：

```text
最终回答是否随着 Tool Result 改变
```

---

# 六十七、Case C：修改 campaignId

用户：

```text
帮我查询 campaign 456 的当前状态。
```

记录：

```text
Raw Arguments：
Parsed campaignId：
Tool Result：
Final Answer：
```

观察：

```text
模型是否正确提取 456
```

---

# 六十八、本篇必须记住的 20 个结论

1. **完整 Tool Calling 通常至少包含“模型决策 → Application 执行 → 模型总结”三个阶段。**

2. **第一次模型调用的目标可能是 Tool Call，而不是最终答案。**

3. **Tool Definition 通过请求中的 `tools` 提供给模型。**

4. **模型不会真正执行 Java 方法。**

5. **模型返回的是 `tool_calls`。**

6. **当前最重要的 Tool Call 字段是 `id`、`name`、`arguments`。**

7. **`function.arguments` 通常是 JSON 格式字符串，需要再次解析。**

8. **Application 根据 Tool Name 调用 Dispatcher。**

9. **Dispatcher 再调用真正 Java Tool。**

10. **Tool Result 来自 Application，不是 LLM。**

11. **Tool Result 通过 `role=tool` 回传。**

12. **Tool Message 需要对应的 `tool_call_id`。**

13. **第二次请求要保留上一轮 Assistant Tool Call Message。**

14. **第二次模型调用的目标是根据 Tool Result 生成最终答案。**

15. **第一次响应 `content=null` 不一定是错误，只要存在有效 `tool_calls`。**

16. **当前只处理一个 Tool 和一次 Tool Call。**

17. **第二次如果再次出现 Tool Call，当前 Node 应停止，不提前写循环。**

18. **当前优先使用 Read Tool 和模拟业务数据。**

19. **Spring AI 等框架本质上是在封装这条手工链路。**

20. **Application 才是 Tool Calling 系统真正的执行控制中心。**

---

# 六十九、自测问题

### 问题 1

为什么需要第二次模型请求？

参考：

> 因为第一次模型只产生 Tool Call。Application 执行 Tool 后才能获得真实结果，再把结果告诉模型，由模型生成最终自然语言答案。

### 问题 2

为什么 `arguments` 需要再次解析？

参考：

> 因为整个响应是 JSON，而 `function.arguments` 本身通常又是一段 JSON 格式字符串。

### 问题 3

`tool_call_id` 有什么作用？

参考：

> 用来把 Tool Result 与模型之前发起的具体 Tool Call 对应起来。

### 问题 4

真正调用 `queryCampaign(123)` 的是谁？

答案：

```text
Application
```

### 问题 5

Tool Result 使用什么 role？

答案：

```text
tool
```

### 问题 6

为什么第二次请求要保留 Assistant Tool Call Message？

参考：

> 因为 Tool Call 是模型上一轮输出的一部分，Tool Result 需要在这段上下文中与对应调用关联。

### 问题 7

为什么当前只注册一个 Tool？

参考：

> 为了只验证完整 Tool Calling 闭环，不提前混入 Node 027 的多 Tool 选择问题。

### 问题 8

如果第二次模型响应又返回 Tool Call 怎么办？

当前：

```text
停止并记录
```

后续 Agent Loop 再处理。

### 问题 9

Node 025 和 Node 026 最大区别是什么？

```text
Node 025：
Tool Call 是手工模拟

Node 026：
Tool Call 来自真实模型，
并且 Tool Result 会真实回传给模型
```

### 问题 10

Node 026 为什么还不是 Agent Loop？

因为当前流程是固定的：

```text
第一次模型
→ 一次 Tool
→ 第二次模型
→ 结束
```

没有：

```text
while
Termination
MAX_TURNS
```

---

# 七十、完成标准

完成 Node 026 后，你应该能够：

- [ ] 能解释为什么完整 Tool Calling 通常需要两次模型请求。
- [ ] 能构造包含 `tools` 的真实请求。
- [ ] 能真实获得模型返回的 `tool_calls`。
- [ ] 能读取 `tool_call_id`。
- [ ] 能读取 Tool Name。
- [ ] 能读取并二次解析 `arguments` JSON String。
- [ ] 能把真实 Tool Call 交给 Java Dispatcher。
- [ ] 能真实执行 `queryCampaign(...)`。
- [ ] 能构造 `role=tool` 的 Tool Message。
- [ ] 能正确填写 `tool_call_id`。
- [ ] 能把 Assistant Tool Call Message 与 Tool Message 一起加入 messages。
- [ ] 能完成第二次模型请求。
- [ ] 能获得基于 Tool Result 的最终自然语言回答。
- [ ] 能解释 User / Assistant / Tool 三类 Message 的职责。
- [ ] 能解释为什么当前还不是通用 Agent Loop。
- [ ] 能通过改变 Tool Result 或 campaignId 验证真实数据链路。

**达到以上标准，再进入 Node 027。**

---

# 七十一、本 Node 的停止点

现在不要：

```text
增加多个 Tools

研究 Tool 选择准确率

做复杂 Tool Description A/B

写完整 Tool 参数 Validator

设计 Tool Error 类型体系

接真实数据库

实现 Write Tool

实现权限

实现 Human Approval

实现幂等性

写 while Agent Loop

实现并行 Tool Call

做 Tool Context

接 Spring AI
```

当前只需要做到：

```text
一个 Tool
    ↓
一次真实 Tool Call
    ↓
一次真实 Java Tool 执行
    ↓
一次 Tool Result 回传
    ↓
一次最终模型回答
```

---

# 七十二、下一步：Node 027

下一步：

```text
Node 027：多个 Tools
```

到时候会把：

```text
queryCampaign
```

扩展成：

```text
queryCampaign
queryBudget
queryMetrics
queryAccount
```

问题会从：

```text
能不能完成一次 Tool Call？
```

变成：

```text
模型面对多个 Tools 时，
到底怎么选？
```

届时：

```text
Tool Name
Description
职责边界
参数设计
```

会真正开始互相影响。

---

# 本篇一句话总结

> **第一次完整 Tool Call，就是让模型先生成结构化 Tool Call，由 Application 执行真实 Java Tool，再把 Tool Result 作为 `role=tool` 回传给模型，最后让模型基于真实结果生成最终回答。**

最重要的链路：

```text
User Message
    ↓
LLM Request + Tools
    ↓
Assistant Tool Call
    ↓
tool_call_id
toolName
arguments
    ↓
Application
    ↓
Tool Dispatcher
    ↓
Java Tool
    ↓
Tool Result
    ↓
Tool Message
    ↓
Second LLM Request
    ↓
Final Answer
```

真正必须建立的认知：

```text
LLM 决定“想做什么”

Application 决定“怎么执行”

Tool 提供“真实能力”

LLM 再根据真实结果回答
```

**Node 026：第一次完整 Tool Call。**

---

## 实验记录

### 实验代码

- 文件：`projects/agent-learning-lab/src/main/java/com/avexvertex/agent/FullToolCallDemo.java`
- 是否完成：是
- 是否编译通过：是，实验结束并恢复标准场景后 Maven 编译通过

### Case A：第一次完整 Tool Call

- 用户问题：`帮我查询 campaign 123 的当前状态。`
- 第一次 HTTP Status：`200`
- 第一次 Model：`qwen3.8-max`
- 第一次 finish_reason：`tool_calls`
- Tool Call ID：`call_7fb96644a59e4c5cb5249f8a`
- Tool Name：`queryCampaign`
- Raw Arguments：`{"campaignId": 123}`
- Parsed campaignId：`123`
- Java Tool Result：`campaignId=123, status=ACTIVE`
- 第二次 messages role 顺序：`["user","assistant","tool"]`
- 第二次 HTTP Status：`200`
- 第二次 Model：`qwen3.8-max`
- 第二次 finish_reason：`stop`
- Final Answer：`广告系列 123 的当前状态为 **ACTIVE**（活跃）。`
- First Token Usage：Prompt / Completion / Total = `304 / 28 / 332`
- Second Token Usage：Prompt / Completion / Total = `360 / 17 / 377`

### Case B：修改 Tool Result

- Tool Result A：`campaignId=123, status=ACTIVE`
- Final Answer A：`广告系列 123 的当前状态为 **ACTIVE**（活跃）。`
- Tool Result B：`campaignId=123, status=PAUSED`
- Final Answer B：`广告系列 123 的当前状态为 **PAUSED**（已暂停）。`
- 是否确认最终回答随 Tool Result 改变：是
- Token Usage：第一次为 `304 / 28 / 332`，第二次为 `361 / 19 / 380`

### Case C：修改 campaignId

- 用户问题：`帮我查询 campaign 456 的当前状态。`
- 模型 Raw Arguments：`{"campaignId": 456}`
- Parsed campaignId：`456`
- Java Tool Result：`campaignId=456, status=ACTIVE`
- Final Answer：`广告系列 456 的当前状态为 **ACTIVE**（活跃）。`
- 是否正确提取：是
- Token Usage：第一次为 `304 / 28 / 332`，第二次为 `360 / 17 / 377`

### 学习记录

- 理论阅读日期：2026-11-30
- 完整 Tool Call 是否真实跑通：是，已完成 Tool Definition、真实 Tool Call、Java 执行、Tool Result 回传和最终回答
- 自测情况：未单独进行逐题口述自测，已通过代码阅读、运行结果和两次请求机制的问答确认理解
- 尚未理解的问题：当前没有遗留问题
- 是否达到完成标准：是
- 实验边界：每个 Case 只调用一次，未记录耗时，不能据此判断 Token 或耗时规律。工具结果为本地固定模拟数据，未接数据库
