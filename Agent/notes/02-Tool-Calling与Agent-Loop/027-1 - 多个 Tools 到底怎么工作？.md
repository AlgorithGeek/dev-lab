# Node 027：多个 Tools 到底怎么工作？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：理论 + Java 实验篇  
> 学习定位：在单个 Tool 闭环已经跑通的基础上，把多个 Tool 同时暴露给模型，观察模型如何根据用户问题、Tool Name、Description 和参数 Schema 选择不同工具。  
> 本篇核心：从“模型会不会调用 Tool”，进入“模型面对多个 Tool 时，到底会选哪个 Tool”。  
> 本篇边界：只研究多个 Tools 的注册、选择、分发与结果回传；不提前展开 Tool Description 专题、复杂参数校验、Tool Error、权限、Human Approval、幂等性和 Agent Loop。  
> 当前技术栈：Java 21 + JDK `HttpClient` + FastJSON2 + 阿里云百炼 OpenAI-compatible Chat Completions API。  
> 前置要求：Node 026 已完成，已经真实跑通 `queryCampaign` 的单 Tool 闭环。

---

# 一、为什么现在要学多个 Tools？

Node 026 中，我们只给模型一个 Tool：

```text
queryCampaign
```

用户问：

```text
帮我查询 campaign 123 的当前状态。
```

模型没有真正的“多选题”，它只需要判断：

```text
调用 queryCampaign
```

或者：

```text
不调用 Tool
```

但现实里的 Agent 不可能永远只有一个能力。一个广告 Agent 可能拥有：

```text
queryCampaign
queryBudget
queryMetrics
queryAccount
pauseCampaign
resumeCampaign
updateBudget
...
```

这时候问题就变成：

> **用户说了一句话，模型到底应该选择哪个 Tool？**

这就是 Node 027 的核心：

# Tool Selection

---

# 二、先看最简单的两个 Tool

本篇只增加一个：

```text
queryBudget
```

于是模型面前有：

```text
queryCampaign
queryBudget
```

如果用户问：

```text
帮我查询 campaign 123 的当前状态。
```

期待：

```text
queryCampaign
```

如果用户问：

```text
帮我查询 campaign 123 的每日预算。
```

期待：

```text
queryBudget
```

Node 027 第一次正式关注：

```text
模型是否选对 Tool
```

而不只是：

```text
Tool 能不能执行
```

---

# 三、完整链路发生了什么变化？

Node 026：

```text
User
 ↓
LLM
 ↓
queryCampaign
 ↓
Dispatcher
 ↓
queryCampaign(...)
 ↓
Tool Result
 ↓
LLM
 ↓
Final Answer
```

Node 027：

```text
User
 ↓
LLM
 ↓
Available Tools
 ├─ queryCampaign
 └─ queryBudget
 ↓
Tool Selection
 ↓
Selected Tool
 ↓
Dispatcher
 ↓
Java Method
 ↓
Tool Result
 ↓
LLM
 ↓
Final Answer
```

最大的变化就是：

```text
Tool Selection
```

---

# 四、模型选择 Tool 时看什么？

至少会综合：

```text
1. 用户问题
2. Tool Name
3. Tool Description
4. Parameters Schema
5. 当前上下文
```

可以先粗略理解成：

```text
用户意图
   ↓
和多个 Tool 的能力描述进行匹配
   ↓
判断哪个最适合
   ↓
根据对应 Schema 生成 arguments
```

---

# 五、Tool Name 开始真正重要

单 Tool 场景里，即使名字不是特别理想，模型也可能正常调用，因为：

```text
它没什么可选
```

但多个 Tool 后：

```text
queryCampaign
queryBudget
```

Tool Name 会成为第一层语义提示。

例如：

```text
queryBudget
```

天然和：

```text
预算
budget
```

更接近。

而如果名字写成：

```text
doSomething2
```

模型就很难判断用途。

所以：

> **Tool Name 本身就是 Tool Selection 的输入。**

---

# 六、Description 更重要

例如：

```json
{
  "name": "queryCampaign",
  "description": "根据 campaignId 查询广告系列当前状态"
}
```

和：

```json
{
  "name": "queryBudget",
  "description": "根据 campaignId 查询广告系列每日预算"
}
```

用户问：

```text
campaign 123 的每日预算是多少？
```

模型会发现：

```text
queryBudget
```

的描述和用户意图更匹配。

所以：

> **Description 不是普通代码注释，而是给模型看的能力说明。**

---

# 七、Parameters Schema 也会辅助选择

例如两个 Tool：

```text
queryCampaign(campaignId)
queryAccount(accountId)
```

用户说：

```text
查询 account 888
```

Schema 中：

```text
accountId
```

也会帮助模型理解：

```text
这个 Tool 是账户相关能力
```

所以 Tool Selection 实际会综合：

```text
Name
Description
Schema
```

不过 Schema 的主要职责仍然是：

```text
定义 arguments 契约
```

不要把它和 Description 混为一谈。

---

# 八、多个 Tool 像一张“能力菜单”

可以把 `tools` 想成：

```text
Tool Menu

1. queryCampaign
   查询广告系列状态

2. queryBudget
   查询广告系列预算
```

用户说：

```text
我想看预算
```

模型从菜单中选择：

```text
queryBudget
```

所以 Tool Definition 其实很像：

> **给 LLM 阅读的一份 API Catalog。**

---

# 九、为什么多个 Tool 会让事情变难？

因为 Tool 可能职责重叠。

例如：

```text
queryCampaign
Description:
查询广告系列信息
```

以及：

```text
queryBudget
Description:
查询广告系列预算
```

用户问：

```text
campaign 123 的预算是多少？
```

理论上应该选：

```text
queryBudget
```

但：

```text
“查询广告系列信息”
```

范围太宽，预算当然也属于广告系列信息。

于是模型可能选错。

这说明：

> **Tool Selection 的稳定性不仅取决于模型能力，也取决于 Tool Definition 是否设计清楚。**

---

# 十、本篇和 Node 028 的边界

Node 027 只先观察：

```text
Description 会影响模型选择
```

Node 028 才会系统研究：

```text
Description 到底应该怎么写
怎样减少职责重叠
怎样让模型更稳定地选对 Tool
```

所以本篇不要提前做复杂 Description Engineering。

---

# 十一、本篇为什么选 queryBudget？

因为它和 `queryCampaign` 的职责非常清楚：

```text
queryCampaign
→ 查询状态

queryBudget
→ 查询每日预算
```

这非常适合第一次多 Tool 实验。

而且两个 Tool 都只需要：

```text
campaignId
```

所以参数 Schema 可以保持一样。

这样实验变量更少。

---

# 十二、Java Tool 方法

状态查询：

```java
private static String queryCampaign(
        long campaignId
) {
    return "campaignId=%d, status=ACTIVE"
        .formatted(campaignId);
}
```

预算查询：

```java
private static String queryBudget(
        long campaignId
) {
    return "campaignId=%d, dailyBudget=100.00"
        .formatted(campaignId);
}
```

仍然使用固定模拟数据，不接数据库。

---

# 十三、Dispatcher 扩展

```java
private static String dispatch(
        String toolName,
        JSONObject arguments
) {

    return switch (toolName) {

        case "queryCampaign" ->
            queryCampaign(
                readCampaignId(arguments)
            );

        case "queryBudget" ->
            queryBudget(
                readCampaignId(arguments)
            );

        default ->
            throw new IllegalArgumentException(
                "未知工具：" + toolName
            );
    };
}
```

现在 Dispatcher 真正体现出了：

```text
多路分发
```

---

# 十四、多个 Tool 不是多个 Dispatcher

不要理解成：

```text
一个 Tool 一个 Dispatcher
```

而是：

```text
一个 Dispatcher
    ↓
根据 Tool Name
    ↓
分发到多个 Tool
```

例如：

```text
queryCampaign ─→ queryCampaign(...)

queryBudget   ─→ queryBudget(...)
```

---

# 十五、buildTools() 也要扩展

Node 026：

```text
tools = [
  queryCampaign
]
```

Node 027：

```text
tools = [
  queryCampaign,
  queryBudget
]
```

这意味着：

```text
模型看到的能力集合扩大了
```

---

# 十六、queryCampaign 的 Tool Definition

```json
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
          "description": "广告系列 ID",
          "minimum": 1
        }
      },
      "required": ["campaignId"],
      "additionalProperties": false
    }
  }
}
```

---

# 十七、queryBudget 的 Tool Definition

```json
{
  "type": "function",
  "function": {
    "name": "queryBudget",
    "description": "根据 campaignId 查询广告系列每日预算",
    "parameters": {
      "type": "object",
      "properties": {
        "campaignId": {
          "type": "integer",
          "description": "广告系列 ID",
          "minimum": 1
        }
      },
      "required": ["campaignId"],
      "additionalProperties": false
    }
  }
}
```

---

# 十八、两个 Tool 的 Schema 可以一样吗？

完全可以。

这里两个 Tool 都需要：

```text
campaignId
```

所以 Schema 一样并没有问题。

这反而让实验更有价值：

```text
Schema 一样
Name 不同
Description 不同
```

于是更容易观察：

```text
模型是否真的根据语义选择 Tool
```

---

# 十九、Tool Selection 和 Tool Dispatch 必须分清

这是本篇最重要的边界之一。

```text
Tool Selection
=
LLM 决定调用哪个 Tool

Tool Dispatch
=
Application 根据 Tool Name
调用对应 Java Method
```

模型负责：

```text
选
```

Application 负责：

```text
执行
```

不要混在一起。

---

# 二十、如果模型选错 Tool，Dispatcher 要不要纠正？

不要。

例如用户问：

```text
预算是多少？
```

模型却返回：

```text
queryCampaign
```

错误做法：

```java
if (toolName.equals("queryCampaign")
        && userQuestion.contains("预算")) {
    toolName = "queryBudget";
}
```

这样会让 Tool Selection 逻辑散落到 Application 里。

正确做法：

```text
记录：
Expected Tool = queryBudget
Actual Tool = queryCampaign
```

然后分析：

```text
Tool Name
Description
职责边界
模型能力
上下文
```

---

# 二十一、Tool Selection 和参数校验也不同

例如模型选：

```text
queryBudget
```

这是 Selection。

但参数：

```json
{
  "campaignId": -5
}
```

是否合法，是：

```text
Validation
```

Node 027 重点是：

```text
选哪个 Tool
```

Node 029 才深入：

```text
参数是否合法
```

---

# 二十二、多个 Tools 不等于一次调用多个 Tools

这个区别非常重要。

Node 027：

```text
Available Tools > 1
```

但当前仍然只处理：

```text
一个 Tool Call
```

也就是说：

```text
多个 Tool 可选
≠
一次模型响应执行多个 Tool
```

后者属于后面的：

```text
并行 Tool Call
```

---

# 二十三、模型也可以不调用 Tool

例如用户问：

```text
Java 中 HashMap 是什么？
```

模型完全可以直接回答：

```text
HashMap 是……
```

而：

```text
tool_calls = null
```

这不是失败。

这说明：

```text
Tool Calling 是按需能力
```

不是：

```text
每轮必须调用 Tool
```

---

# 二十四、Node 027 可以第一次支持 Direct Answer Path

Node 026 为了学习方便，可以要求第一次必须返回 Tool Call。

Node 027 可以开始支持：

```text
有 Tool Call
→ Tool Path

没有 Tool Call
→ Direct Answer Path
```

伪代码：

```java
JSONArray toolCalls =
    assistantMessage.getJSONArray(
        "tool_calls"
    );

if (toolCalls == null
        || toolCalls.isEmpty()) {

    String directAnswer =
        assistantMessage.getString(
            "content"
        );

    System.out.println(
        directAnswer
    );

    return;
}
```

这已经更接近真实 Agent Application。

---

# 二十五、但仍然不要写 Agent Loop

当前流程：

```text
第一次模型请求
 ↓
没有 Tool Call
 → 直接回答

有一个 Tool Call
 → 执行一次 Tool
 → 第二次模型请求
 → 最终回答
```

不要现在写：

```java
while (...) {
    ...
}
```

因为一旦进入循环，就要处理：

```text
Termination
MAX_TURNS
无限循环
重复调用
```

这些后面再学。

---

# 二十六、推荐新建 MultipleToolsDemo

建议保留：

```text
ToolDispatcherDemo
→ Node 025

FullToolCallDemo
→ Node 026

MultipleToolsDemo
→ Node 027
```

这样每个文件都是一个清晰的学习快照。

---

# 二十七、buildTools() 可以拆成多个 Builder

例如：

```java
private static JSONArray buildTools() {

    JSONArray tools =
        new JSONArray();

    tools.add(
        buildQueryCampaignTool()
    );

    tools.add(
        buildQueryBudgetTool()
    );

    return tools;
}
```

这样比一个大方法更容易看出：

```text
每个 Tool 都是独立能力
```

---

# 二十八、公共参数 Schema 可以复用构建逻辑

例如：

```java
private static JSONObject
buildCampaignIdParameters() {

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

    campaignIdSchema.put(
        "minimum",
        1
    );

    JSONObject properties =
        new JSONObject();

    properties.put(
        "campaignId",
        campaignIdSchema
    );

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

    return parameters;
}
```

两个 Tool 都调用：

```text
buildCampaignIdParameters()
```

即可。

---

# 二十九、实验 Case A：状态查询

用户：

```text
帮我查询 campaign 123 的当前状态。
```

期待：

```text
Available Tools:
queryCampaign
queryBudget

Selected Tool:
queryCampaign

Arguments:
{"campaignId":123}

Tool Result:
campaignId=123, status=ACTIVE
```

最终回答应该围绕：

```text
ACTIVE
```

---

# 三十、实验 Case B：预算查询

用户：

```text
帮我查询 campaign 123 的每日预算。
```

期待：

```text
Selected Tool:
queryBudget

Arguments:
{"campaignId":123}

Tool Result:
campaignId=123, dailyBudget=100.00
```

最终回答应该围绕：

```text
100.00
```

---

# 三十一、实验 Case C：修改 campaignId

用户：

```text
帮我查询 campaign 456 的每日预算。
```

期待：

```text
Selected Tool:
queryBudget

Arguments:
{"campaignId":456}
```

这同时验证：

```text
Tool Selection
+
参数提取
```

---

# 三十二、实验 Case D：无关问题

用户：

```text
Java 中 ArrayList 和 LinkedList 有什么区别？
```

期待：

```text
模型不调用 queryCampaign
也不调用 queryBudget
```

而是：

```text
直接回答
```

这个 Case 很重要，因为它证明：

```text
“有 Tools”
不等于
“必须使用 Tools”
```

---

# 三十三、当前最应该观察什么？

不是只看：

```text
Final Answer
```

而是首先看：

```text
Selected Tool
```

因为本篇的学习目标就是：

```text
模型到底选了谁
```

建议打印：

```text
=== User Question ===

=== Available Tools ===

=== Selected Tool ===

=== Arguments ===

=== Tool Result ===

=== Final Answer ===
```

---

# 三十四、多个 Tool 后最常见的配置 Bug

第一类：

```text
Dispatcher 有 queryBudget
但是 tools JSON 没有 queryBudget
```

结果：

```text
模型永远看不到 queryBudget
```

第二类：

```text
tools JSON 有 queryBudget
Dispatcher 没有 queryBudget
```

结果：

```text
模型能选
Application 却不能执行
```

所以必须保持：

```text
Tool Definition
↕
Dispatcher
```

一致。

---

# 三十五、为什么以后会出现 Tool Registry？

现在我们手写：

```text
buildTools()
```

和：

```text
switch(toolName)
```

同一个 Tool Name 会出现多次。

未来框架会希望从一个统一注册源维护：

```text
Name
Description
Schema
Handler
```

然后自动生成：

```text
tools JSON
+
Dispatcher Mapping
```

这就是 Tool Registry 的价值。

不过当前不要提前实现。

---

# 三十六、Tool 越多，Token 成本越高

因为每个 Tool Definition 都会进入模型上下文。

例如：

```text
1 个 Tool
```

和：

```text
50 个 Tool
```

输入 Token 肯定不同。

Tool 越多：

```text
Context 越大
Token 成本越高
选择难度也可能更高
```

这也是后面学习：

```text
Tool Search
```

的原因之一。

---

# 三十七、Tool 越多，歧义也可能越大

例如：

```text
queryCampaign
queryCampaignInfo
getCampaign
getCampaignStatus
queryCampaignDetail
```

如果职责很接近：

```text
模型就很难区分
```

所以：

> **Tool 数量不是越多越好。**

---

# 三十八、一个 Tool 应该表达一个相对清晰的能力

当前：

```text
queryCampaign
→ 查询状态

queryBudget
→ 查询预算
```

就很清楚。

而如果：

```text
queryCampaign
→ 查询状态、预算、指标、账户、历史、日志……
```

它就太宽了。

---

# 三十九、但也不能无限拆碎

如果把：

```text
状态
名称
创建时间
Owner
Type
```

全部拆成五个 Tool，也可能造成：

```text
Tool 数量爆炸
```

所以未来需要在：

```text
职责清晰
```

和：

```text
Tool 数量
```

之间权衡。

当前先建立意识即可。

---

# 四十、多个 Tool 后 Evaluation 会越来越重要

可以准备一个最小表：

| 用户问题 | 期待 Tool |
| --- | --- |
| campaign 123 当前状态？ | queryCampaign |
| campaign 123 每日预算？ | queryBudget |
| campaign 456 每日预算？ | queryBudget |
| Java HashMap 是什么？ | 不调用 Tool |

这其实已经是一个非常小的：

```text
Tool Selection Evaluation Set
```

以后 Tool 越多，这种固定 Case 越重要。

---

# 四十一、Tool Selection 不是完全确定性的

LLM 本身具有概率性。

同样的问题重复运行：

```text
不一定永远 100% 做相同选择
```

特别是在：

```text
Tool Description 模糊
职责重叠
```

时更明显。

所以未来不能只说：

```text
“我跑一次，选对了”
```

就认为整个 Tool 设计稳定。

---

# 四十二、Agent 工程开始出现多层成功标准

例如一次用户请求可能要依次判断：

```text
用户意图理解正确？

Tool 选择正确？

arguments 正确？

参数校验通过？

权限通过？

Tool 执行成功？

Tool Result 正确？

最终回答正确？
```

Node 027 主要只研究：

```text
Tool Selection
```

---

# 四十三、Tool Name 和 Java Method Name 是两个概念

当前我们让：

```text
Tool Name:
queryBudget
```

Java 方法也叫：

```java
queryBudget(...)
```

这样最简单。

但概念上：

```text
Tool Name
=
对模型暴露的协议名

Java Method Name
=
内部实现名
```

两者可以相同，也可以不同。

当前保持相同，只是为了降低认知负担。

---

# 四十四、多个 Tool 时命名最好统一

推荐：

```text
queryCampaign
queryBudget
queryMetrics
```

而不是：

```text
queryCampaign
get_budget
metricsFetch
```

统一风格对：

```text
人类维护
模型理解
```

都有帮助。

---

# 四十五、Description 当前只要求一件事

> **让多个 Tool 的职责能被明显区分。**

例如：

```text
queryCampaign:
根据 campaignId 查询广告系列当前状态

queryBudget:
根据 campaignId 查询广告系列每日预算
```

就足够。

Node 028 再系统研究 Description 设计。

---

# 四十六、多个 Tool 是从“单能力”走向“能力集合”

Node 026：

```text
模型只有一个外部能力
```

Node 027：

```text
模型有多个可选外部能力
```

这时候 Agent 才更明显地出现：

```text
“根据问题选择下一步能力”
```

的感觉。

但仍然要记住：

```text
模型只是生成 Tool Call
Application 才真正执行
```

---

# 四十七、本篇必须记住的结论

1. **多个 Tools 的核心新问题是 Tool Selection。**
2. **模型会综合用户问题、Tool Name、Description、Schema 和上下文选择 Tool。**
3. **Tool Name 本身就是语义提示。**
4. **Tool Description 是给模型看的能力说明。**
5. **Parameters Schema 也会辅助模型理解 Tool。**
6. **多个 Tool 的职责边界越清楚，模型越容易选对。**
7. **职责重叠会增加选错 Tool 的概率。**
8. **Tool Selection 和 Tool Dispatch 是两件不同的事。**
9. **LLM 负责选择，Application 负责执行。**
10. **模型选错 Tool 时，不应该让 Dispatcher 偷偷纠正。**
11. **Tool Definition 和 Dispatcher 必须保持名称一致。**
12. **多个可选 Tools 不等于一次要执行多个 Tool Calls。**
13. **模型也可以选择不调用 Tool，直接回答。**
14. **Tool 越多，Token 成本和选择复杂度通常都会提高。**
15. **Tool Definition 本质上是一种面向 LLM 的 API Contract。**
16. **多 Tool 场景开始需要 Tool Selection Evaluation。**
17. **当前仍然只执行一个 Tool Call。**
18. **Node 027 先观察选择，Node 028 再系统优化 Description。**

---

# 四十八、自测

## 问题 1

多个 Tool 场景和单 Tool 场景最大的区别是什么？

参考：

> 单 Tool 场景主要判断“要不要调用 Tool”；多个 Tool 场景还需要模型在多个能力之间做 Tool Selection。

## 问题 2

模型选择 Tool 时主要看什么？

```text
用户问题
Tool Name
Tool Description
Parameters Schema
上下文
```

## 问题 3

Tool Selection 和 Tool Dispatcher 有什么区别？

```text
Tool Selection：
模型决定用哪个 Tool

Tool Dispatcher：
Application 根据 Tool Name
调用对应 Java Method
```

## 问题 4

模型选错 Tool，Dispatcher 应该自动改吗？

```text
不应该
```

应该把它视为：

```text
Tool Selection Failure
```

## 问题 5

多个 Tools 是否意味着一次模型响应必须调用多个 Tool？

```text
不是
```

当前只是：

```text
多个 Tool 可选
一次仍只执行一个 Tool Call
```

## 问题 6

用户问 Java HashMap，模型不调用 Tool，算失败吗？

```text
不算
```

这可能正是合理选择。

## 问题 7

为什么两个 Tool 使用相同 Schema 反而适合本实验？

> 因为能减少变量，更清楚地观察模型是否主要依靠 Name 和 Description 区分“状态查询”和“预算查询”。

## 问题 8

为什么 Tool 越多不一定越好？

```text
Token 成本增加
上下文变大
职责容易重叠
选择难度增加
```

---

# 四十九、完成标准

完成 Node 027 后，你应该能够：

- [ ] 解释多个 Tools 为什么会引入 Tool Selection。
- [ ] 解释模型选择 Tool 时会看哪些信息。
- [ ] 解释 Tool Name 在多 Tool 场景中的作用。
- [ ] 解释 Description 为什么会影响 Tool Selection。
- [ ] 解释 Schema 为什么也会辅助 Tool 选择。
- [ ] 同时向模型暴露 `queryCampaign` 和 `queryBudget`。
- [ ] 扩展 Dispatcher，使两个 Tool 都能执行。
- [ ] 让状态问题选择 `queryCampaign`。
- [ ] 让预算问题选择 `queryBudget`。
- [ ] 让不同 campaignId 正确进入 arguments。
- [ ] 处理“不需要 Tool”的普通问题。
- [ ] 区分 Tool Selection 和 Tool Dispatch。
- [ ] 解释为什么 Dispatcher 不应该替模型纠正 Tool。
- [ ] 区分“多个可选 Tools”和“一次多个 Tool Calls”。
- [ ] 记录至少 4 个 Tool Selection Case。

**达到以上标准，再进入 Node 028。**

---

# 五十、本 Node 的停止点

现在不要：

```text
系统优化 Tool Description
复杂 Description A/B
Few-shot Tool Selection
一次引入十几个 Tool
完整参数校验
Tool Error 体系
Write Tool
权限
Human Approval
幂等性
while Agent Loop
并行 Tool Call
Tool Search
Spring AI
```

当前只需要：

```text
多个 Tool 可选
    ↓
模型选择一个 Tool
    ↓
Application 正确分发
    ↓
Tool Result 回传
    ↓
Final Answer
```

---

# 五十一、下一步：Node 028

下一步：

```text
Node 028：Tool Description 设计
```

到时候会正式研究：

```text
Description 应该写什么？
应该写多长？
如何说明“什么时候用”？
怎么避免 Tool 职责重叠？
Description 和 Name 怎么配合？
哪些信息放 Description？
哪些信息放 Schema？
```

也就是说：

```text
Node 027
=
先看到多个 Tool 的选择问题

Node 028
=
开始系统解决选择问题
```

---

# 本篇一句话总结

> **多个 Tools 的本质，是把一组可执行能力同时暴露给模型，让模型根据用户意图、Tool Name、Description、Parameters Schema 和上下文，选择最合适的 Tool，再由 Application 负责真正执行。**

最重要的链路：

```text
User
 ↓
LLM
 ↓
Available Tools
 ├─ queryCampaign
 └─ queryBudget
 ↓
Tool Selection
 ↓
Selected Tool
 ↓
Dispatcher
 ↓
Java Method
 ↓
Tool Result
 ↓
LLM
 ↓
Final Answer
```

最重要的边界：

```text
LLM
负责“选哪个 Tool”

Application
负责“执行哪个 Tool”

Dispatcher
负责“把 Tool Name 映射到 Java Method”
```

**Node 027：多个 Tools。**

---

## 实验记录

### 实验代码

- 文件：`projects/agent-learning-lab/src/main/java/com/avexvertex/agent/MultipleToolsDemo.java`
- 是否完成：是
- 是否编译通过：是，实验结束并恢复标准场景后 Maven 编译通过

### Case A：状态查询

- 用户问题：`帮我查询 campaign 123 的当前状态。`
- Available Tools：`queryCampaign`, `queryBudget`
- Selected Tool：`queryCampaign`
- Raw Arguments：`{"campaignId": 123}`
- Parsed campaignId：`123`
- Tool Result：`campaignId=123, status=ACTIVE`
- Final Answer：`Campaign 123 的当前状态为 **ACTIVE**（活跃）。`
- 是否选择正确：是
- Token Usage：第一次为 `384 / 28 / 412`，第二次为 `440 / 16 / 456`

### Case B：预算查询

- 用户问题：`帮我查询 campaign 123 的每日预算。`
- Available Tools：`queryCampaign`, `queryBudget`
- Selected Tool：`queryBudget`
- Raw Arguments：`{"campaignId": 123}`
- Parsed campaignId：`123`
- Tool Result：`campaignId=123, dailyBudget=100.00`
- Final Answer：`Campaign 123 的每日预算为 100.00。`
- 是否选择正确：是
- Token Usage：第一次为 `384 / 28 / 412`，第二次为 `446 / 18 / 464`

### Case C：修改 campaignId

- 用户问题：`帮我查询 campaign 456 的每日预算。`
- Selected Tool：`queryBudget`
- Raw Arguments：`{"campaignId": 456}`
- Parsed campaignId：`456`
- Tool Result：`campaignId=456, dailyBudget=100.00`
- Final Answer：`Campaign 456 的每日预算为 100.00。`
- 是否选择正确：是
- Token Usage：第一次为 `384 / 28 / 412`，第二次为 `446 / 18 / 464`

### Case D：无关问题

- 用户问题：`Java 中 ArrayList 和 LinkedList 有什么区别？`
- 是否返回 Tool Call：否
- Direct Answer：模型直接比较了两者的底层结构、访问与插入删除复杂度、内存开销和适用场景，并建议多数场景优先使用 `ArrayList`
- finish_reason：`stop`
- Token Usage：唯一一次请求为 `383 / 580 / 963`
- 是否符合预期：是，程序未执行 Dispatcher，也未发送第二次请求

### 学习记录

- 理论阅读日期：2026-12-01
- 多 Tool 实验是否完成：是
- Tool Selection 是否符合预期：是，状态问题选择 `queryCampaign`，预算问题选择 `queryBudget`，无关问题不调用 Tool
- 自测情况：未单独进行逐题口述自测，已通过四个真实 Case 和 Tool Selection、Tool Dispatch、Direct Answer Path 的问答确认理解
- 尚未理解的问题：当前没有遗留问题
- 是否达到完成标准：是
- 实验边界：每个 Case 只调用一次，不能据此判断 Tool Selection 稳定性或 Token 规律。当前只处理零个或一个 Tool Call，未覆盖并行 Tool Call
