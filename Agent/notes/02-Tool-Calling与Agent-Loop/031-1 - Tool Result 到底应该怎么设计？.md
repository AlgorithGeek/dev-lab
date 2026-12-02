# Node 031：Tool Result 到底应该怎么设计？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：轻量理论 + 本地对比篇  
> 学习定位：在 Tool 已经能够成功执行、失败也能被归一化处理之后，学习 Tool Result 应该如何设计，避免把数据库对象、内部字段和超大响应原样塞给模型。  
> 本篇核心：**Tool Result 不是“后端查到什么就返回什么”，而是“模型下一步真正需要什么，就返回什么”。**  
> 本篇边界：只研究成功结果的结构、字段裁剪、数据量和模型可消费性；不进入 Read / Write Tool 风险、权限、Human Approval、幂等性和 Agent Loop。  
> 前置要求：Node 030 已完成，已经理解 Tool Execution Outcome 可以包含 Success 和 Error。

---

# 一、为什么 Tool Result 还需要单独设计？

前面我们已经跑通过：

```text
LLM
 ↓
Tool Call
 ↓
Java Tool
 ↓
Tool Result
 ↓
LLM
 ↓
Final Answer
```

最简单的时候，我们返回：

```text
campaignId=123, status=ACTIVE
```

这当然没问题。

但真实业务里，Tool 往往不是返回两个字段。

例如数据库查一个 Campaign，可能拿到：

```json
{
  "campaignId": 123,
  "campaignName": "Black Friday US",
  "status": "ACTIVE",
  "dailyBudget": 100.00,
  "accountId": 9988,
  "tenantId": 52,
  "ownerUserId": 701,
  "createdAt": "2026-11-01T10:00:00",
  "updatedAt": "2026-12-01T09:30:00",
  "internalVersion": 17,
  "deleted": false,
  "platformRawResponse": "...",
  "debugTrace": "...",
  "hundredsOfOtherFields": "..."
}
```

用户可能只是问：

```text
campaign 123 现在是什么状态？
```

那我们真的要把整坨对象全交给模型吗？

通常：

```text
不需要
```

---

# 二、本篇最重要的一句话

> **Tool Result 是 Agent Context 的一部分，因此必须像 Prompt 和 Tool Definition 一样被设计。**

也就是说：

```text
Tool Result
≠
数据库 Entity

Tool Result
≠
下游 API 原始 Response

Tool Result
≠
日志 Dump
```

它应该是：

```text
为模型下一步推理准备的结果
```

---

# 三、Tool Result 的四个设计目标

先记住 4 个词：

```text
Relevant
Minimal
Structured
Safe
```

也就是：

```text
相关
最小够用
结构化
安全
```

---

# 四、Relevant：只返回和当前能力相关的数据

如果 Tool 是：

```text
queryCampaignStatus
```

那么结果重点就是：

```text
campaignId
status
```

例如：

```json
{
  "campaignId": 123,
  "status": "ACTIVE"
}
```

不需要顺便返回：

```text
budget
ownerUserId
createdAt
内部备注
```

---

# 五、Minimal：不是越多越好

Tool Result 的目标不是：

```text
“信息越完整越保险”
```

而是：

```text
“支持模型完成下一步就够了”
```

这和 Context Engineering 一样：

```text
过少
→ 信息不够

过多
→ 噪声和 Token 增加
```

---

# 六、Structured：最好机器可解析

虽然简单 Result 可以是：

```text
campaignId=123, status=ACTIVE
```

但随着系统复杂起来，更推荐：

```json
{
  "campaignId": 123,
  "status": "ACTIVE"
}
```

原因：

```text
字段边界清晰
模型更容易理解
程序也更容易记录和测试
后续可以稳定扩展
```

---

# 七、Safe：不要返回模型不需要知道的内部信息

例如：

```text
tenantId
内部数据库主键
SQL
堆栈
服务地址
访问令牌
内部调试字段
```

如果模型不需要，就不要放。

Tool Result 也是：

```text
Context Exposure Surface
```

---

# 八、Tool Result 和 API Response DTO 很像

Java 后端里我们通常不会：

```text
Controller
→ 直接返回 Entity
```

而会：

```text
Entity
 ↓
Response DTO
 ↓
Frontend
```

Tool 也一样：

```text
Database Entity / API Response
 ↓
Tool Result Mapping
 ↓
LLM
```

所以可以类比：

> **Tool Result DTO = 给 LLM 的 Response DTO。**

---

# 九、为什么不要直接返回 Entity？

因为 Entity 是：

```text
面向存储 / 业务实现
```

Tool Result 是：

```text
面向模型消费
```

职责完全不同。

---

# 十、一个推荐的成功结果结构

最简单可以是：

```json
{
  "success": true,
  "data": {
    "campaignId": 123,
    "status": "ACTIVE"
  }
}
```

也可以更简洁：

```json
{
  "campaignId": 123,
  "status": "ACTIVE"
}
```

到底要不要 `success`：

```text
取决于你是否希望 Success / Error 使用统一 Envelope
```

当前不用强制统一。

---

# 十一、Success / Error 是否应该统一格式？

例如：

```json
{
  "success": true,
  "data": {
    "campaignId": 123,
    "status": "ACTIVE"
  },
  "error": null
}
```

失败：

```json
{
  "success": false,
  "data": null,
  "error": {
    "type": "NOT_FOUND",
    "message": "Campaign 不存在"
  }
}
```

这在大型系统里可能很方便。

但本 Node 不要求你现在造完整 Envelope。

只要理解：

```text
结果最好稳定、可预测
```

就够了。

---

# 十二、稳定结构为什么重要？

如果成功时你有时候返回：

```text
ACTIVE
```

有时候返回：

```json
{
  "status": "ACTIVE"
}
```

有时候又返回：

```text
Campaign status is active
```

模型虽然可能都看得懂，但：

```text
测试困难
日志困难
未来 Agent Loop 更难分析
```

所以建议：

```text
同一个 Tool
返回结构尽量稳定
```

---

# 十三、Tool Result 不需要写成给人看的文章

错误：

```text
经过我们的系统查询，目前 campaign 123 的状态经过综合判断后，
现在应该可以认为它处于 ACTIVE 状态……
```

Tool Result 不是 Final Answer。

应该更像：

```json
{
  "campaignId": 123,
  "status": "ACTIVE"
}
```

然后模型负责：

```text
生成自然语言最终回答
```

---

# 十四、Tool Result 和 Final Answer 的区别

```text
Tool Result
→ 给模型看
→ 结构化、精简、事实型

Final Answer
→ 给用户看
→ 自然语言、解释型
```

---

# 十五、Tool Result 是否应该包含自然语言？

可以。

例如：

```json
{
  "status": "ACTIVE",
  "summary": "Campaign 当前处于启用状态"
}
```

但要问：

```text
这个 summary 是不是必要？
```

如果模型自己就能把：

```text
ACTIVE
```

解释成启用状态，那就不一定需要。

---

# 十六、不要重复同一信息

例如：

```json
{
  "status": "ACTIVE",
  "statusCode": "ACTIVE",
  "statusText": "启用",
  "statusDescription": "当前广告系列处于启用状态"
}
```

如果没有特殊用途，这属于：

```text
重复信息
```

会浪费 Context。

---

# 十七、Tool Result 和 Token 成本直接相关

Node 028 已经看过：

```text
Description 变长
→ Prompt Token 增加
```

Tool Result 也一样。

第二次请求：

```text
messages
=
user
+
assistant tool_call
+
tool result
```

Tool Result 越大：

```text
第二次请求 Prompt Token 越多
```

---

# 十八、为什么 500KB JSON 很危险？

不只是：

```text
贵
```

还可能：

```text
占满 Context Window
挤掉重要历史
增加模型阅读难度
增加延迟
引入大量无关噪声
```

所以不能：

```text
数据库查多少
就返回多少
```

---

# 十九、Tool Result 需要分页吗？

如果 Tool 本来可能返回大量列表：

```text
queryCampaignList
```

就应该考虑：

```text
limit
page
cursor
topK
summary
```

例如不要一次：

```text
返回 10000 个 Campaign
```

可以：

```json
{
  "items": [
    {"campaignId": 1, "name": "A"},
    {"campaignId": 2, "name": "B"}
  ],
  "hasMore": true
}
```

当前不需要实现分页。

只建立意识。

---

# 二十、Tool Result 是否需要 Metadata？

看模型后续是否需要。

例如：

```json
{
  "campaignId": 123,
  "status": "ACTIVE",
  "retrievedAt": "2026-12-02T10:00:00+08:00"
}
```

如果“数据时间点”很重要：

```text
可以保留
```

如果完全没用：

```text
就不要加
```

---

# 二十一、结果里应该保留 ID 吗？

通常建议保留关键业务 ID。

例如：

```json
{
  "campaignId": 123,
  "status": "ACTIVE"
}
```

因为后续 Agent 可能还要：

```text
继续围绕 Campaign 123 调其他 Tool
```

---

# 二十二、不要把内部 ID 和业务 ID 混在一起

例如数据库：

```text
id = 884421
campaignId = 123
```

如果模型真正使用的是：

```text
campaignId
```

那通常不用返回内部：

```text
id = 884421
```

避免模型以后选错 ID。

---

# 二十三、单位要明确

比如预算：

```json
{
  "dailyBudget": 100
}
```

问题来了：

```text
100 什么？
USD？
CNY？
分？
美元？
```

更合理：

```json
{
  "dailyBudget": 100.00,
  "currency": "USD"
}
```

---

# 二十四、时间也要明确

不要只返回：

```json
{
  "date": "12/01"
}
```

最好明确：

```json
{
  "date": "2026-12-01"
}
```

或者：

```json
{
  "updatedAt": "2026-12-01T09:30:00+08:00"
}
```

因为 Agent 很容易遇到：

```text
时区
昨日
今天
时间窗口
```

---

# 二十五、枚举值最好稳定

例如：

```text
ACTIVE
PAUSED
ENDED
```

比：

```text
正在运行
在跑
启用中
活跃
```

更稳定。

最终自然语言由模型再转换。

---

# 二十六、列表结果不要放无关大字段

例如：

```json
[
  {
    "campaignId": 1,
    "name": "A",
    "fullDescription": "...5000字..."
  },
  {
    "campaignId": 2,
    "name": "B",
    "fullDescription": "...5000字..."
  }
]
```

如果只是让模型选择 Campaign：

```text
campaignId + name
```

可能已经够了。

---

# 二十七、Tool Result 可以分层吗？

可以。

例如：

```json
{
  "summary": {
    "count": 20
  },
  "items": [
    ...
  ]
}
```

这样模型能先看到：

```text
整体情况
```

再决定是否需要详细数据。

---

# 二十八、结果裁剪不是“丢数据”

这是非常重要的观念。

数据库有 100 个字段。

Tool Result 返回 5 个字段。

不代表：

```text
数据被错误丢掉
```

而是：

```text
根据 Agent 当前任务做接口设计
```

就像普通 API DTO 一样。

---

# 二十九、什么时候应该拆成两个 Tool？

例如一个 Tool：

```text
queryCampaign
```

返回：

```text
状态
预算
效果指标
历史修改记录
素材
受众
账户
几十种字段
```

这可能职责太大。

可以拆成：

```text
queryCampaign
queryBudget
queryMetrics
```

这也是为什么 Tool 边界和 Tool Result 设计是一起考虑的。

---

# 三十、但也不要过度拆分

不要为了每个字段搞一个 Tool：

```text
queryCampaignName
queryCampaignStatus
queryCampaignCreatedAt
queryCampaignUpdatedAt
```

Tool 数量太多，也会增加：

```text
Tool Selection 难度
Token
维护成本
```

---

# 三十一、Tool Result 可以包含模型不需要的原始响应吗？

一般不要。

如果为了：

```text
Debug / Audit
```

需要保存原始响应：

```text
存日志 / Trace / 数据库
```

不等于：

```text
把它发送给模型
```

---

# 三十二、Logging Data 和 Model Context 要分开

这是非常重要的一点。

```text
日志里可以保存更多
```

但：

```text
模型 Context 应该最小化
```

也就是说：

```text
Observability
≠
LLM Context
```

---

# 三十三、一个比较好的 queryCampaign Result

例如：

```json
{
  "campaignId": 123,
  "name": "Black Friday US",
  "status": "ACTIVE"
}
```

如果用户只需要状态：

```json
{
  "campaignId": 123,
  "status": "ACTIVE"
}
```

甚至更合适。

---

# 三十四、一个比较好的 queryBudget Result

```json
{
  "campaignId": 123,
  "dailyBudget": 100.00,
  "currency": "USD"
}
```

比：

```text
100
```

语义更完整。

---

# 三十五、Tool Result 应该携带“结论”还是“事实”？

通常优先：

```text
事实
```

例如：

```json
{
  "cost": 120.50,
  "conversions": 10
}
```

而不是直接写：

```json
{
  "performance": "很差"
}
```

除非：

```text
这个 Tool 本身就是一个分析 Tool
```

---

# 三十六、本篇本地实验怎么做？

不需要调用模型。

只做一个：

```text
Raw Campaign Entity
vs
Tool Result
```

的对比即可。

---

# 三十七、建议新建 ToolResultDemo.java

例如模拟一个 Raw Entity：

```java
JSONObject rawCampaign = new JSONObject();

rawCampaign.put("campaignId", 123);
rawCampaign.put("name", "Black Friday US");
rawCampaign.put("status", "ACTIVE");
rawCampaign.put("dailyBudget", 100.00);
rawCampaign.put("currency", "USD");
rawCampaign.put("tenantId", 52);
rawCampaign.put("ownerUserId", 701);
rawCampaign.put("internalVersion", 17);
rawCampaign.put("debugTrace", "...");
```

然后构造：

```java
JSONObject toolResult = new JSONObject();

toolResult.put(
    "campaignId",
    rawCampaign.getLong("campaignId")
);

toolResult.put(
    "status",
    rawCampaign.getString("status")
);
```

---

# 三十八、实验只观察两件事

```text
Raw Data 有多少字段？

Tool Result 最终保留多少字段？
```

以及：

```text
为什么保留这些？
为什么删除那些？
```

---

# 三十九、可以再比较字符串长度

例如：

```java
String rawJson =
        JSON.toJSONString(rawCampaign);

String resultJson =
        JSON.toJSONString(toolResult);

System.out.println(rawJson.length());
System.out.println(resultJson.length());
```

注意：

```text
字符数 != Token 数
```

这里只用于直观看：

```text
Result 裁剪后确实更小
```

不要把字符差直接当 Token 差。

---

# 四十、本篇不需要真实 Token 实验

因为我们已经知道：

```text
更长 Context
通常意味着更多 Prompt Token
```

本篇重点是：

```text
接口设计
```

不是再做一次 Token Benchmark。

---

# 四十一、AI 时代这一节要掌握什么？

也不是：

```text
手写很多 Result DTO
```

而是：

```text
知道哪些字段该给模型
知道哪些字段不该给
知道 Result 为什么要稳定
知道大结果为什么要裁剪
```

以后完全可以让 AI：

```text
“把这个数据库 Entity 映射成适合 Agent 使用的 Tool Result DTO。”
```

但你必须判断：

```text
它是不是把 tenantId 暴露了？
是不是把 50 个无关字段都塞进去了？
是不是漏了 currency？
是不是时间字段不带时区？
```

---

# 四十二、本篇必须记住的 14 个结论

1. **Tool Result 是 Agent Context 的一部分。**
2. **数据库查到什么，不代表模型就应该看到什么。**
3. **Tool Result 应该相关、最小、结构化、安全。**
4. **不要直接返回 Entity 或下游 API 原始 Response。**
5. **同一个 Tool 的 Result 结构应该尽量稳定。**
6. **Tool Result 和 Final Answer 不是一回事。**
7. **Tool Result 更偏事实和结构化数据。**
8. **Final Answer 才负责给用户自然语言解释。**
9. **大 Result 会增加 Token、延迟和上下文噪声。**
10. **关键 ID、单位、日期和时区要尽量明确。**
11. **内部字段、调试信息和敏感信息不要进入模型 Context。**
12. **Observability 数据和 LLM Context 应该分开。**
13. **列表结果应考虑 limit / page / cursor，而不是无限返回。**
14. **Tool Result DTO 可以理解为“给 LLM 的 Response DTO”。**

---

# 四十三、自测

## 问题 1

数据库 Entity 有 100 个字段，Tool Result 必须返回 100 个吗？

```text
不需要
```

应该：

```text
只返回模型当前任务需要的字段
```

---

## 问题 2

为什么不建议直接：

```java
return JSON.toJSONString(entity);
```

因为：

```text
字段过多
Token 增加
容易暴露内部信息
Agent 与数据库模型强耦合
```

---

## 问题 3

Tool Result 和 Final Answer 最大区别是什么？

```text
Tool Result
→ 给模型消费
→ 结构化、事实型

Final Answer
→ 给用户消费
→ 自然语言、解释型
```

---

## 问题 4

预算返回：

```json
{
  "dailyBudget": 100
}
```

有什么问题？

```text
单位不明确
```

最好补充：

```json
{
  "dailyBudget": 100.00,
  "currency": "USD"
}
```

---

## 问题 5

Debug Trace 可以保存吗？

```text
可以保存到日志 / Trace
```

但：

```text
不代表应该发送给模型
```

---

# 四十四、完成标准

完成 Node 031 后，你应该能够：

- [ ] 解释为什么 Tool Result 是 Context Engineering 的一部分。
- [ ] 解释为什么不能直接返回数据库 Entity。
- [ ] 说出 Relevant / Minimal / Structured / Safe 四个设计目标。
- [ ] 区分 Tool Result 和 Final Answer。
- [ ] 知道关键 ID、单位、日期 / 时区为什么重要。
- [ ] 知道内部字段和 Debug 信息为什么不应该进入模型 Context。
- [ ] 理解 Observability 与 Model Context 是两套不同需求。
- [ ] 能把一个 Raw Campaign 对象裁剪成最小 Tool Result。
- [ ] 理解大列表应该考虑分页 / limit，而不是无限返回。
- [ ] 理解 Result 结构应该尽量稳定。

**达到以上标准，就可以进入 Node 032。**

---

# 四十五、本 Node 的停止点

现在不要：

```text
复杂 Result Framework
统一泛型 Envelope
Result Schema Registry
完整分页系统
Token Benchmark
数据库接入
Write Tool
权限
Human Approval
幂等性
Agent Loop
```

当前只需要：

```text
Raw Business Data
    ↓
字段筛选
    ↓
结构化
    ↓
安全裁剪
    ↓
Tool Result
    ↓
LLM
```

---

# 四十六、下一步：Node 032

下一节：

```text
Node 032：Read Tool 与 Write Tool
```

前面 022～031 的 Tool 基本都是：

```text
queryCampaign
queryBudget
```

也就是：

```text
Read Tool
```

下一步开始加入：

```text
pauseCampaign
updateBudget
```

也就是：

```text
Write Tool
```

这会第一次真正引入：

```text
副作用
风险等级
执行状态不确定
重试风险
```

---

# 本篇一句话总结

> **Tool Result 不是把后端原始数据原封不动交给模型，而是把模型下一步真正需要的事实，以稳定、精简、结构化且安全的形式放进 Context。**

核心链路：

```text
Database / API
    ↓
Raw Data
    ↓
Tool Result Mapping
    ↓
Relevant
Minimal
Structured
Safe
    ↓
LLM Context
```

**Node 031：Tool Result 设计。**

---

## 实验记录

### 实验代码

- 文件：`projects/agent-learning-lab/src/main/java/com/avexvertex/agent/ToolResultDemo.java`
- 是否完成：未创建独立 Demo，按学习收益主动跳过
- 是否编译通过：不适用

### Raw Data

- Raw 字段数：未单独构造样本
- Raw JSON 字符长度：未执行

### Tool Result

建议结果：

```json
{
  "campaignId": 123,
  "status": "ACTIVE"
}
```

- Result 字段数：建议结果保留 `campaignId`、`status` 两个业务字段
- Result JSON 字符长度：未执行

### 观察

- 为什么保留 `campaignId`：用于标识本次结果对应的业务对象
- 为什么保留 `status`：它是 `queryCampaign` 当前能力需要返回的核心事实
- 为什么删除 `tenantId / ownerUserId / internalVersion / debugTrace`：这些字段与当前回答无关，可能增加 Context、泄露内部实现或扩大安全风险
- 是否理解字符数不等于 Token 数：是，字符长度只能作为本地数据量对比，不能代替真实 Token Usage

### 学习记录

- 理论阅读日期：2026-12-02
- 本地对比是否完成：未执行，已有 DTO、Structured Output、Tool Result 回传与 Token 实验覆盖相同工程基础，主动跳过低增量 Demo
- 是否理解 Tool Result != Entity：是，Tool Result 应从原始数据中裁剪模型下一步所需的稳定、安全事实
- 是否理解 Tool Result != Final Answer：是，Tool Result 是模型输入 Context，Final Answer 是模型面向用户生成的回答
- 尚未理解的问题：当前没有遗留问题
- 是否达到完成标准：按本次理论学习范围完成，未把跳过的本地对比记为已执行
