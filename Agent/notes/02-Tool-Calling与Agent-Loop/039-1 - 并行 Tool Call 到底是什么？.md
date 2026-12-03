# 	Node 039：并行 Tool Call 到底是什么？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：核心理论 + 最小工程设计篇  
> 学习定位：在 Node 036 已经理解 Agent Loop、Node 037 已经理解终止条件、Node 038 已经理解循环检测之后，继续解决一个非常实际的问题：**如果一轮里需要多个互不依赖的 Tool，为什么一定要一个一个执行？**  
> 本篇核心：**Parallel Tool Call 的价值，不是“炫技式并发”，而是在多个 Tool 彼此独立时减少总等待时间，同时保持结果关联、错误隔离和执行边界清晰。**  
> 本篇边界：重点学习一次模型响应返回多个 Tool Call、串行与并行的区别、依赖关系判断、多个 Tool Result 的回传、部分失败、超时与结果顺序；不展开线程池调优、虚拟线程、CompletableFuture 复杂编排、Reactive Streams、分布式任务调度。  
> 前置要求：已经理解 Tool Calling、Agent Loop、Turn、Tool Result、tool_call_id、MAX_TURNS、Loop Detection。

---

# 一、什么叫 Parallel Tool Call？

先看我们之前最熟悉的串行 Agent Loop：

```text
LLM
 ↓
queryCampaign
 ↓
Tool Result
 ↓
LLM
 ↓
queryBudget
 ↓
Tool Result
 ↓
LLM
 ↓
Final Answer
```

这里每一轮模型最多决定：

```text
调用一个 Tool
```

然后：

```text
执行完
↓
把结果交给模型
↓
再决定下一步
```

这叫：

```text
Sequential Tool Execution
串行 Tool 执行
```

但有些任务里：

```text
queryCampaign
queryBudget
queryMetrics
```

彼此并不依赖。

那么模型可能一次就返回：

```text
Tool Call A
Tool Call B
Tool Call C
```

Application 可以：

```text
同时执行 A / B / C
```

等全部结束以后：

```text
把多个 Tool Result 一起放回 messages
```

再调用模型。

这就是：

> **Parallel Tool Call / 并行工具调用。**

---

# 二、本篇最重要的一句话

> **只有当多个 Tool Call 在语义和数据上彼此独立时，才适合并行执行。**

真正判断标准不是：

```text
数量 > 1
```

而是：

```text
有没有依赖关系？
```

---

# 三、为什么要并行？

最直接原因：

> **降低总延迟。**

假设三个 Tool：

```text
queryCampaign   2s
queryBudget     3s
queryMetrics    4s
```

串行：

```text
2 + 3 + 4 = 9s
```

并行：

```text
max(2, 3, 4) ≈ 4s
```

当然还有调度开销。

但整体上：

```text
多个独立 I/O
```

非常适合并行。

---

# 四、并行主要优化什么？

Parallel Tool Call 主要优化：

```text
Latency
```

也就是：

```text
等待时间
```

它不一定减少：

```text
Token
Tool API 次数
成本
```

例如三个 Tool：

```text
串行执行 3 次
并行执行 3 次
```

调用次数还是 3。

只是：

```text
等待方式不同
```

---

# 五、为什么 Agent 特别适合遇到并行 Tool？

Agent 常常要：

```text
从多个数据源收集信息
```

例如广告诊断：

```text
Google Ads
Meta Ads
TikTok Ads
```

用户说：

```text
帮我看看三个渠道今天的投放情况。
```

这三个查询：

```text
queryGoogleAds
queryMetaAds
queryTikTokAds
```

通常互相不依赖。

如果串行：

```text
Google
↓
Meta
↓
TikTok
```

用户等待时间可能很长。

并行：

```text
          ┌→ Google Ads
Agent ────┼→ Meta Ads
          └→ TikTok Ads
```

会更合理。

---

# 六、一次模型响应可以返回多个 Tool Calls

之前我们简化为：

```text
response.firstToolCall()
```

但真实 Tool Calling 协议中：

```text
tool_calls
```

通常是一个数组。

例如：

```json
{
  "tool_calls": [
    {
      "id": "call_001",
      "function": {
        "name": "queryCampaign",
        "arguments": "{\"campaignId\":123}"
      }
    },
    {
      "id": "call_002",
      "function": {
        "name": "queryBudget",
        "arguments": "{\"campaignId\":123}"
      }
    }
  ]
}
```

这意味着：

> **模型在同一个 Turn 里提出了多个动作请求。**

---

# 七、多个 Tool Call 不等于必须并行

这是本篇最重要的判断之一。

模型返回：

```text
A
B
C
```

不代表：

```text
A / B / C
一定可以同时执行
```

Application 仍要判断：

```text
是否存在依赖？
```

---

# 八、什么叫依赖关系？

例如：

```text
Tool A:
createCampaign()

Tool B:
updateCampaignBudget(campaignId)
```

如果：

```text
campaignId
```

要由：

```text
createCampaign()
```

返回，

那么：

```text
B 依赖 A
```

只能：

```text
A
↓
拿到 campaignId
↓
B
```

不能并行。

---

# 九、一个明显不能并行的例子

用户：

```text
创建一个 Campaign，
然后把它的每日预算改成 500。
```

正确流程：

```text
createCampaign
 ↓
campaignId = 789
 ↓
updateBudget(789, 500)
```

这里：

```text
updateBudget
```

执行前根本不知道：

```text
campaignId
```

所以必须串行。

---

# 十、一个明显适合并行的例子

用户：

```text
帮我查 campaign 123 的状态、预算和昨天的点击量。
```

如果三个 Tool：

```text
queryCampaign(123)
queryBudget(123)
queryMetrics(123)
```

都只需要：

```text
campaignId = 123
```

而这个 ID 已经由用户提供。

那么三者：

```text
互不依赖
```

可以并行。

---

# 十一、判断能否并行的核心问题

每个 Tool Call 都问：

```text
这个 Tool 的输入
是否依赖另一个 Tool 的输出？
```

如果：

```text
Yes
→ 串行
```

如果：

```text
No
→ 可能并行
```

注意：

```text
可能
```

而不是：

```text
一定
```

因为还要考虑：

```text
副作用
限流
资源竞争
业务约束
```

---

# 十二、Read Tool 通常更容易并行

例如：

```text
queryCampaign
queryBudget
queryMetrics
queryAccount
```

这类：

```text
Read Tool
```

通常只是读取状态。

只要没有依赖：

```text
并行风险较低
```

---

# 十三、Write Tool 并行要更谨慎

例如：

```text
updateBudget
pauseCampaign
changeBidStrategy
```

如果同时执行：

```text
可能发生业务冲突
```

例如：

```text
pauseCampaign
```

和：

```text
updateBudget
```

到底哪个先？

如果下游系统规定：

```text
暂停后不能改预算
```

那么顺序会改变结果。

这时候不适合随便并行。

---

# 十四、并行不是性能开关，而是语义问题

错误理解：

```text
并行更快
所以全部并行
```

正确理解：

> **先保证语义正确，再谈并行。**

也就是：

```text
Correctness
优先于
Performance
```

---

# 十五、一个 Turn 和多个 Tool Calls 的关系

假设：

```text
Turn 1
```

模型返回：

```text
3 个 Tool Calls
```

然后三个 Tool 并行执行。

等结果回来后：

```text
Turn 2
```

再调用 LLM。

所以：

```text
Turns = 2
Tool Calls = 3
```

这再次说明：

```text
Turn
≠
Tool Call Count
```

---

# 十六、为什么这会影响 Node 037 的 Tool Budget？

我们前面学过：

```text
MAX_TURNS
```

但如果一轮可以有：

```text
10 个 Tool Calls
```

那么：

```text
MAX_TURNS = 5
```

并不能保证：

```text
Tool Calls <= 5
```

可能：

```text
5 个 Turn
×
10 个 Tool
=
50 次 Tool 调用
```

所以生产系统可能还需要：

```text
MAX_TOOL_CALLS
```

---

# 十七、并行 Tool Call 的最小流程

```text
LLM
 ↓
返回多个 Tool Calls
 ↓
Application 解析全部调用
 ↓
判断哪些可并行
 ↓
并行执行
 ↓
等待结果
 ↓
构造多个 Tool Messages
 ↓
一次性加入 messages
 ↓
再次调用 LLM
```

---

# 十八、为什么要等所有结果再调用模型？

最简单的设计：

```text
这一批 Tool
全部执行完成
↓
再进入下一 Turn
```

这样上下文稳定：

```text
模型能一次看到整批 Observation
```

例如：

```text
状态 = ACTIVE
预算 = 100
点击量 = 1200
```

然后综合判断。

---

# 十九、是不是一定要等全部结束？

不一定。

更高级系统可以：

```text
哪个 Tool 先完成
就先把结果流式交给后续系统
```

甚至：

```text
Partial Result
Streaming Tool Results
```

但会增加：

```text
状态管理
并发控制
消息顺序
决策时机
```

本篇先采用最容易理解的：

> **Batch Barrier：这一批 Tool 全部结束后，再进入下一 Turn。**

---

# 二十、什么是 Barrier？

可以把它想成：

```text
A ───────┐
B ───────┼→ 等全部完成 → Next Turn
C ───────┘
```

这个：

```text
等全部完成
```

就是一个同步点。

通常叫：

```text
Barrier
```

---

# 二十一、多个 Tool Result 怎么回传？

每个 Tool Call 都有：

```text
tool_call_id
```

例如：

```text
call_001 → queryCampaign
call_002 → queryBudget
call_003 → queryMetrics
```

Tool Result 必须分别关联：

```text
call_001
call_002
call_003
```

例如 messages：

```text
assistant:
tool_calls = [
  call_001,
  call_002,
  call_003
]

tool:
tool_call_id = call_001
status = ACTIVE

tool:
tool_call_id = call_002
dailyBudget = 100

tool:
tool_call_id = call_003
clicks = 1200
```

---

# 二十二、为什么 tool_call_id 在并行场景更重要？

单 Tool 时：

```text
只有一个 Call
```

你可能感觉：

```text
不带 ID 也知道结果属于谁
```

多个 Tool 时：

```text
三个 Call
三个 Result
```

如果没有关联：

```text
模型无法确定哪个结果对应哪个调用
```

所以：

> **并行 Tool Call 会让 tool_call_id 的协议意义更加明显。**

---

# 二十三、结果顺序重要吗？

协议上最重要的是：

```text
正确 tool_call_id 关联
```

而不是：

```text
谁先执行完
```

例如：

```text
queryMetrics 先完成
queryCampaign 后完成
```

你可以在内部完成顺序是：

```text
C
A
B
```

但回传时最好：

```text
保持稳定顺序
```

例如按原始 Tool Calls 顺序：

```text
A
B
C
```

这样：

```text
日志
测试
调试
```

都更清晰。

---

# 二十四、为什么稳定顺序有价值？

并发系统最烦的问题之一：

```text
每次日志顺序都不一样
```

例如：

```text
Run 1:
A B C

Run 2:
C A B

Run 3:
B C A
```

功能可能没错，

但排错和测试更麻烦。

所以可以：

```text
并行执行
+
按原始 Call Index 重组结果
```

做到：

```text
执行并行
输出稳定
```

---

# 二十五、并行不等于乱序

这是一个很好的工程原则：

> **Execution 可以并发，Result Assembly 可以确定性。**

也就是：

```text
并发执行
↓
最后排序
↓
稳定组装 messages
```

---

# 二十六、一个 Tool 失败了怎么办？

例如三个 Tool：

```text
queryCampaign
→ SUCCESS

queryBudget
→ TIMEOUT

queryMetrics
→ SUCCESS
```

这叫：

```text
Partial Failure
部分失败
```

这是并行调用必须面对的问题。

---

# 二十七、部分失败不一定意味着整批失败

例如：

```text
状态查到了
指标查到了
预算超时
```

模型仍然可以：

```text
基于已知信息回答
+
明确预算暂时无法获取
```

所以可以把每个结果独立表达：

```json
{
  "success": true,
  "data": ...
}
```

或：

```json
{
  "success": false,
  "errorCode": "TIMEOUT",
  "retryable": true
}
```

然后全部回传。

---

# 二十八、为什么 Tool Result 统一结构在这里更重要？

Node 030 / 031 学过：

```text
Tool Error
Tool Result Design
```

并行之后：

```text
多个成功
多个失败
```

混在一起。

如果每个 Tool Result 格式完全不同：

```text
Runtime 很难统一处理
模型也更难理解
```

所以统一：

```text
success
data
errorCode
message
retryable
```

这类结构会更有价值。

---

# 二十九、什么时候一个失败应该让整批停止？

取决于依赖和业务语义。

例如：

```text
Tool A
是后续所有动作的权限检查
```

如果它失败：

```text
其他 Tool 不应该继续
```

又例如：

```text
查询三个独立渠道
```

其中一个失败：

```text
另外两个结果仍然有价值
```

所以需要区分：

```text
Critical Tool
vs
Independent Tool
```

---

# 三十、并行 Tool 的错误策略

可以先理解三种：

```text
Fail Fast
Best Effort
Required All
```

---

# 三十一、Fail Fast

意思：

```text
一个关键 Tool 失败
→ 整批直接失败
```

适合：

```text
强依赖
安全检查
权限检查
事务前置条件
```

---

# 三十二、Best Effort

意思：

```text
能成功多少算多少
```

例如：

```text
Google Ads 成功
Meta Ads 成功
TikTok Ads 失败
```

最终仍可：

```text
返回 Google / Meta
+
说明 TikTok 查询失败
```

---

# 三十三、Required All

意思：

```text
必须全部成功
否则任务不完整
```

例如某些精确计算：

```text
A / B / C 三个数据都必须有
```

少一个：

```text
不能计算最终结果
```

---

# 三十四、错误策略应该由谁决定？

不是模型单独决定。

更合理的是：

```text
Application / Tool Policy
```

定义：

```text
哪个 Tool 是必需的
哪个 Tool 可以容错
```

模型可以参与语义判断，

但业务硬规则应由 Application 控制。

---

# 三十五、并行执行时 Timeout 怎么处理？

假设：

```text
A = 1s
B = 2s
C = 卡住 30s
```

如果整批一直等 C：

```text
并行带来的优势几乎没了
```

所以每个 Tool 应该有：

```text
Per-Tool Timeout
```

同时整个 Agent 还有：

```text
Overall Timeout
```

---

# 三十六、并行场景下 Timeout 更容易看出层级

例如：

```text
Agent Overall Timeout = 10s

Tool A Timeout = 3s
Tool B Timeout = 4s
Tool C Timeout = 5s
```

它们并行执行。

最终这一批最多大约：

```text
5s
```

而不是：

```text
3 + 4 + 5 = 12s
```

前提是：

```text
没有额外等待
```

---

# 三十七、如果一个 Tool 超时，其他 Tool 要不要取消？

不一定。

例如：

```text
Best Effort
```

可以：

```text
A / B 继续
C 标记 TIMEOUT
```

如果：

```text
Required All
```

可以考虑：

```text
一个失败
→ 取消剩余任务
```

这属于：

```text
Cancellation Policy
```

---

# 三十八、Parallel Tool Call 和线程有什么关系？

概念上：

```text
并行 Tool Call
```

是 Agent Runtime 的业务能力。

底层实现可以用：

```text
线程池
CompletableFuture
虚拟线程
Reactive
async
```

但这些只是：

```text
实现手段
```

不要把：

```text
并行 Tool Call
```

等同于：

```text
CompletableFuture
```

---

# 三十九、Java 里可能怎么实现？

最小示意：

```java
List<CompletableFuture<ToolResult>> futures =
        toolCalls.stream()
                .map(call ->
                        CompletableFuture.supplyAsync(
                                () -> executeTool(call)
                        )
                )
                .toList();

List<ToolResult> results =
        futures.stream()
                .map(CompletableFuture::join)
                .toList();
```

它表达：

```text
先同时启动
↓
再等待全部完成
```

但本篇不要求深入 CompletableFuture API。

---

# 四十、为什么不能在 stream 里直接同步 execute？

例如：

```java
toolCalls.stream()
    .map(this::executeTool)
    .toList();
```

默认仍然是：

```text
串行
```

只是写法像 Pipeline。

所以：

```text
函数式写法
≠
并行执行
```

---

# 四十一、parallelStream 能不能用？

技术上能。

例如：

```java
toolCalls.parallelStream()
```

但生产代码里通常需要更明确控制：

```text
线程池
超时
异常
上下文传播
并发数量
```

所以不建议为了省几行代码就默认：

```text
parallelStream
```

本篇只需要知道：

> **并行需要明确的执行策略。**

---

# 四十二、为什么要限制并发数量？

假设模型一次返回：

```text
100 个 Tool Calls
```

如果全部瞬间并发：

```text
数据库连接池
HTTP 连接池
下游 API
CPU
线程
```

都可能被打爆。

所以需要：

```text
Concurrency Limit
```

例如：

```text
MAX_PARALLEL_TOOLS = 5
```

---

# 四十三、这和 Tool Search 有一点联系

后面 Node 041 会学：

```text
Tool Search
```

当 Tool 数量很多时：

```text
模型能选什么
```

需要控制。

Node 039 关注：

```text
已经选出来的多个 Tool
怎么执行
```

两个问题不同。

---

# 四十四、并行执行也需要权限检查

模型一次返回：

```text
queryCampaign
updateBudget
deleteCampaign
```

Application 不能：

```text
直接全部并发执行
```

而应该先分别：

```text
Validation
Permission
Approval
```

只有：

```text
允许执行的
```

才能进入执行阶段。

---

# 四十五、并行 Write Tool 的 Approval 怎么做？

例如两个高风险 Tool：

```text
updateBudget
pauseCampaign
```

可以：

```text
分别 Approval
```

或者：

```text
合并成一个 Action Plan
让用户一次确认
```

这属于更高级 HITL 设计。

本篇先记住：

> **并行不能绕过 Approval。**

---

# 四十六、并行 Write Tool 的幂等性仍然必须有

Node 035 学过：

```text
Idempotency
```

并行环境反而更容易出现：

```text
并发重复
竞态
重复提交
```

所以：

```text
Loop Detection
+
Parallel Execution
```

都不能替代：

```text
Idempotency
```

---

# 四十七、Race Condition 是什么？

如果两个并行 Tool：

```text
都读写同一个业务对象
```

就可能发生：

```text
Race Condition
竞态条件
```

例如：

```text
Tool A:
把预算设成 500

Tool B:
把预算设成 800
```

同时执行。

最终结果：

```text
500?
800?
```

取决于：

```text
谁最后写入
```

这就是典型的：

```text
并发语义不明确
```

---

# 四十八、所以“无依赖”还不够

还要检查：

```text
是否访问同一共享状态？
```

两个 Tool 虽然输入不依赖彼此，

但如果：

```text
都修改同一个 Campaign
```

仍然不适合并行。

---

# 四十九、能否并行的两个核心条件

可以先记成：

```text
1. Data Dependency
2. Shared Side Effect
```

也就是：

```text
输入是否依赖对方结果？

是否会竞争修改同一状态？
```

如果都没有：

```text
更适合并行
```

---

# 五十、一个简单判断表

```text
queryCampaign + queryBudget
→ 通常可并行

queryGoogleAds + queryMetaAds
→ 通常可并行

createCampaign + updateBudget(newCampaignId)
→ 不可并行

updateBudget + updateBudget
→ 不应并行

pauseCampaign + deleteCampaign
→ 高风险，不应随意并行
```

---

# 五十一、模型能不能自己决定“parallel=true”？

可以让模型提供建议，

但不应该完全相信。

例如模型返回：

```json
{
  "parallel": true
}
```

Application 仍然要：

```text
验证依赖
检查 Tool Policy
检查 Write 风险
```

因为：

> **并行执行是 Runtime 行为，不应完全由 LLM 自由控制。**

---

# 五十二、最可靠的并行依据是什么？

Application 自己掌握：

```text
Tool Metadata
```

例如：

```text
queryCampaign:
readOnly = true
parallelSafe = true

queryBudget:
readOnly = true
parallelSafe = true

updateBudget:
readOnly = false
parallelSafe = false
```

然后 Runtime：

```text
根据 Tool Metadata
决定执行策略
```

---

# 五十三、Tool Metadata 会越来越重要

以后一个 Tool 不只是：

```text
name
description
parameters
```

还可能有：

```text
readOnly
write
requiresApproval
idempotent
parallelSafe
timeout
riskLevel
```

这些是：

> **Application 侧工程元数据。**

模型不一定需要全部看到。

---

# 五十四、Parallel Safe 是什么意思？

可以理解为：

> **这个 Tool 在满足参数和权限条件后，允许与其他独立 Tool 同时执行。**

例如：

```text
queryCampaign
parallelSafe = true
```

而：

```text
chargeMoney
parallelSafe = false
```

---

# 五十五、并行执行的消息演化

初始：

```text
[user]
```

Turn 1：

```text
assistant:
tool_calls = [A, B, C]
```

Application 并行执行。

然后 messages：

```text
[
  user,

  assistant(tool_calls=[A,B,C]),

  tool(result A),

  tool(result B),

  tool(result C)
]
```

再进入：

```text
Turn 2
```

---

# 五十六、为什么 assistant 的完整多个 Tool Calls 要保留？

和单 Tool 一样，

Tool Results 都是在回答：

```text
这一条 assistant message
里的多个 Tool Call
```

所以必须保留：

```text
assistant tool_calls
```

否则：

```text
协议上下文不完整
```

---

# 五十七、一次模型响应多个 Tool Call，是一个 Turn 还是多个 Turn？

是：

```text
一个 Turn
```

因为：

```text
只调用了一次 LLM
```

模型在这一轮：

```text
提出多个动作
```

所以：

```text
Turn = 1
Tool Calls = 3
```

---

# 五十八、这也是为什么 Turn 比 Tool Call 更像“决策轮”

一轮决策可以是：

```text
0 个 Tool
1 个 Tool
N 个 Tool
```

因此：

> **Turn 描述的是模型决策次数，而不是动作数量。**

---

# 五十九、Parallel Tool Call 和 Agent Loop 的关系

并行不是替代 Loop。

而是：

```text
Agent Loop
  ↓
某一 Turn
  ↓
返回多个 Tool Calls
  ↓
并行执行
  ↓
多个 Results
  ↓
下一 Turn
```

也就是说：

> **Parallel Tool Call 是 Agent Loop 内部的一种执行策略。**

---

# 六十、并行能减少 LLM Turn 吗？

有可能。

例如用户一次问：

```text
状态 + 预算 + Metrics
```

串行设计可能：

```text
Turn 1 → queryCampaign
Turn 2 → queryBudget
Turn 3 → queryMetrics
Turn 4 → Final
```

如果模型一次就能规划三个独立 Tool：

```text
Turn 1 → [queryCampaign, queryBudget, queryMetrics]
Turn 2 → Final
```

那么：

```text
LLM Calls
4 → 2
```

不只减少 Tool 等待时间，

还减少模型轮次。

---

# 六十一、所以并行可能同时降低什么？

可能降低：

```text
Tool Wall-Clock Latency
LLM Turn Count
Total Latency
```

甚至可能降低：

```text
重复 Context 造成的 Prompt Token
```

但不保证。

具体要实测。

---

# 六十二、为什么不能保证 Token 一定更少？

因为一次返回多个 Tool Calls：

```text
Tool Schema
Tool Calls
Tool Results
```

也会增加上下文。

最终 Token 变化取决于：

```text
模型行为
Message 长度
Result 大小
```

所以：

> **并行主要是延迟优化，Token 优化不能凭感觉下结论。**

---

# 六十三、并行情况下 Context 更容易膨胀

例如 5 个 Tool 同时返回：

```text
每个 2 KB JSON
```

一轮就可能加入：

```text
10 KB Result
```

下一轮全部进入 Context。

所以 Node 031 的：

```text
Relevant
Minimal
Structured
Safe
```

更加重要。

---

# 六十四、不要把原始大对象全塞回来

例如：

```text
queryMetrics
```

后台拿到：

```text
5000 条明细
```

模型可能只需要：

```text
CTR
CPC
Spend
Clicks
```

所以 Tool 层应该：

```text
先裁剪
```

再作为 Observation。

并行越多，

越要控制 Result 大小。

---

# 六十五、并行场景的一个重要问题：部分结果先回来

例如：

```text
A 1s
B 2s
C 5s
```

A / B 已经完成，

但 Runtime 仍在等 C。

这就是：

```text
Tail Latency
尾延迟
```

最终总耗时常常由：

```text
最慢那个 Tool
```

决定。

---

# 六十六、什么是 Tail Latency？

简单理解：

> **一批并行任务最终完成速度，被最慢任务拖住。**

例如：

```text
1s
1s
1s
8s
```

总时间仍接近：

```text
8s
```

所以并行并不是：

```text
永远很快
```

---

# 六十七、怎么降低 Tail Latency？

以后可以考虑：

```text
Per-Tool Timeout
Fallback
Cache
Partial Result
Speculative Execution
```

但本篇不深入。

当前只需要知道：

```text
最慢 Tool
可能决定整批延迟
```

---

# 六十八、如果一个 Tool 很慢，要不要让模型先看其他结果？

这是高级设计问题。

两种模式：

```text
模式 A
等全部结果
→ 再调用模型

模式 B
先给部分结果
→ 允许模型继续
```

模式 B 更复杂，

因为：

```text
慢 Tool 后来回来的结果怎么办？
模型已经做下一步了怎么办？
```

本阶段不做。

---

# 六十九、第一版 Demo 应该选哪种？

建议：

> **等全部 Tool 完成后统一回传。**

这样：

```text
最容易理解
最容易测试
最容易记录
```

---

# 七十、本 Node 适合真实模型实验吗？

适合。

因为我们需要观察：

```text
qwen3.8-max
是否会在一个 Response 中返回多个 tool_calls
```

这个行为不能完全靠本地模拟知道。

所以 Node 039 可以做：

```text
真实 API + 最小本地并行执行
```

---

# 七十一、实验应该复用什么？

直接复用已有：

```text
MultipleToolsDemo
AgentLoopDemo（如果已经做）
queryCampaign
queryBudget
```

可以再加：

```text
queryMetrics
```

但如果只用两个 Tool 已经能观察多 Tool Calls，

没必要为了数量而新增太多代码。

---

# 七十二、实验 Prompt 怎么设计？

例如：

```text
请同时告诉我 campaign 123 的当前状态和每日预算。
```

暴露：

```text
queryCampaign
queryBudget
```

观察模型是否一次返回：

```text
2 个 tool_calls
```

如果模型选择串行：

```text
也如实记录
```

不能为了符合预期强行伪造。

---

# 七十三、如果模型不返回并行 Tool Calls 怎么办？

这并不代表：

```text
Parallel Tool Call 不存在
```

只代表：

```text
这个模型
+
这个 Prompt
+
这次采样
```

没有这样选择。

可以：

```text
调整 Prompt
明确说明两个查询互相独立
```

但仍然要记录真实结果。

---

# 七十四、实验 Case A：两个独立 Read Tools

用户：

```text
请告诉我 campaign 123 的状态和每日预算。
```

Tools：

```text
queryCampaign
queryBudget
```

理想观察：

```text
Turn 1:
tool_calls = 2

Application:
并行执行两个 Tool

Turn 2:
Final Answer
```

---

# 七十五、实验 Case B：串行依赖

如果我们有：

```text
queryAccountByName
queryCampaignsByAccountId
```

第二个 Tool 需要：

```text
accountId
```

来自第一个。

那么应该：

```text
不能并行
```

用来验证：

> **并行是由依赖关系决定，不是由 Tool 数量决定。**

---

# 七十六、实验 Case C：部分失败

模拟：

```text
queryCampaign → SUCCESS
queryBudget → TIMEOUT
```

Expected：

```text
两个 Tool Result 都回传
```

模型最终：

```text
说明状态已查到
预算暂时无法获取
```

或者按策略失败。

---

# 七十七、实验 Case D：稳定结果顺序

故意让：

```text
queryBudget sleep 100ms
queryCampaign sleep 500ms
```

实际完成顺序：

```text
Budget
Campaign
```

但最终组装：

```text
按原始 tool_calls 顺序
```

验证：

```text
执行顺序
≠
输出顺序
```

---

# 七十八、实验最值得打印什么？

至少打印：

```text
Turn
Tool Call Count
tool_call_id
tool name
arguments
start time
end time
duration
success / error
result order
message roles
Token Usage
```

这样你能真正观察：

```text
是否并发
```

而不是只看最终答案。

---

# 七十九、如何证明真的并行了？

假设：

```text
Tool A sleep 2s
Tool B sleep 3s
```

串行：

```text
≈ 5s
```

并行：

```text
≈ 3s
```

这是非常直观的本地实验。

甚至不需要真实外部 API。

---

# 八十、为什么用 sleep 做并行实验反而很好？

因为它：

```text
变量简单
结果明确
无外部网络干扰
```

目标只是验证：

```text
执行模型
```

而不是测试业务 API 性能。

---

# 八十一、Node 039 的最小 Java Demo 可以怎么设计？

例如：

```text
ParallelToolCallDemo.java
```

包含：

```text
ToolCall
ToolResult
executeSequentially()
executeInParallel()
```

固定两个 Tool：

```text
slowToolA = 2s
slowToolB = 3s
```

比较：

```text
串行耗时
并行耗时
```

再加入：

```text
tool_call_id
稳定结果顺序
部分失败
```

---

# 八十二、要不要现在就上虚拟线程？

不必。

虽然 Java 21 有：

```text
Virtual Threads
```

非常适合 I/O 并发。

但本 Node 目标是：

```text
理解 Parallel Tool Call
```

不是：

```text
深入 Java 并发技术选型
```

所以：

```text
CompletableFuture
```

或者简单 Executor 都够。

---

# 八十三、以后 Java 21 虚拟线程为什么可能很适合 Agent Tool？

因为很多 Tool 是：

```text
HTTP
DB
RPC
```

属于：

```text
I/O-bound
```

虚拟线程能让：

```text
大量阻塞式 I/O
```

写法保持简单。

但这是：

```text
Java 并发工程优化
```

不是本节核心。

---

# 八十四、并行 Tool Call 与 Rate Limit

如果下游 API 有：

```text
Rate Limit
```

并行太多可能：

```text
429 Too Many Requests
```

所以 Runtime 可能需要：

```text
Semaphore
Concurrency Limit
Rate Limiter
```

---

# 八十五、这说明并行不是越多越好

并行度过高：

```text
延迟可能反而上升
错误率上升
下游被打爆
```

所以：

> **Parallelism 需要边界。**

---

# 八十六、并行和批量 API 哪个更好？

如果下游本身支持：

```text
Batch API
```

例如：

```text
queryCampaigns([123,456,789])
```

可能比：

```text
并行 3 次 queryCampaign
```

更高效。

所以 Runtime 不应该机械认为：

```text
多 Tool
→ 一定并行
```

有时：

```text
Batch
```

更好。

---

# 八十七、Tool Design 会影响并行策略

如果 Tool 太细：

```text
getStatus
getBudget
getName
getObjective
getCountry
```

模型可能一次产生很多 Tool Calls。

如果 Tool 设计成：

```text
getCampaignOverview
```

一次就返回：

```text
status
budget
objective
```

可能不需要并行。

所以：

> **并行需求和 Tool Granularity（工具粒度）有关。**

---

# 八十八、Tool 太细有什么问题？

可能导致：

```text
Tool Calls 太多
Context 太大
调度复杂
错误点变多
```

---

# 八十九、Tool 太粗有什么问题？

可能导致：

```text
返回很多无关信息
Token 浪费
权限边界模糊
复用性下降
```

所以 Tool 粒度需要平衡。

---

# 九十、Parallel Tool Call 让我们开始进入 Orchestration

之前：

```text
单 Tool
```

比较像：

```text
简单函数调用
```

现在：

```text
多个 Tool
并行
错误隔离
结果聚合
```

已经开始出现：

```text
Orchestration
编排
```

的味道。

---

# 九十一、这和后面的 Workflow 有什么关系？

Workflow 会更显式地定义：

```text
哪些 Node 并行
哪些 Node 串行
哪些条件分支
```

而 Agent Loop 中：

```text
模型动态决定 Tool
```

所以并行 Tool Call 是一个很好的过渡：

```text
从简单 Tool Calling
→ Agent Orchestration
```

---

# 九十二、AI 时代这一节真正要掌握什么？

不需要你以后每次都手写线程池。

真正需要判断：

```text
哪些 Tool 可以并行？
哪些存在依赖？
哪些共享副作用？
如何控制并发？
如何处理部分失败？
如何稳定回传结果？
```

---

# 九十三、以后看 AI 生成的并行 Tool 代码，要检查什么？

至少：

```text
是否真的并发？

是否保留 tool_call_id？

是否有依赖分析？

Write Tool 是否被错误并行？

是否有 Timeout？

是否有限制并发数？

一个 Tool 失败会不会拖垮全部？

结果顺序是否稳定？

是否有 Partial Failure 处理？

是否仍然遵守权限 / Approval / Idempotency？
```

---

# 九十四、最容易犯的错误 1：多个 Tool 就全部并行

错误。

必须先判断：

```text
依赖
共享状态
副作用
```

---

# 九十五、最容易犯的错误 2：只看输入依赖，不看写冲突

例如：

```text
updateBudget(123, 500)
pauseCampaign(123)
```

输入互不依赖，

但都修改：

```text
campaign 123
```

仍然可能冲突。

---

# 九十六、最容易犯的错误 3：并发执行后按完成顺序乱塞 messages

功能可能能跑，

但：

```text
测试不稳定
日志难读
结果顺序不可预测
```

更建议：

```text
按原始 Tool Call 顺序重组
```

---

# 九十七、最容易犯的错误 4：一个 Future 异常导致全部 join 崩掉

如果不做独立异常处理：

```text
一个 Tool 抛异常
```

可能直接：

```text
整个批次失败
```

而你本来想要：

```text
Best Effort
```

所以每个 Tool 最好：

```text
独立捕获
归一化成 ToolExecutionResult
```

---

# 九十八、最容易犯的错误 5：没有 Per-Tool Timeout

一个 Tool 卡住：

```text
整批都等它
```

并行优势被拖没。

---

# 九十九、最容易犯的错误 6：并行 Write Tool 却没有幂等和事务意识

这是高风险设计。

---

# 一百、一个推荐的最小 Runtime 结构

```text
LLM Response
   ↓
List<ToolCall>
   ↓
Validate each call
   ↓
Classify
   ├── Sequential
   └── Parallel-safe
   ↓
Execute
   ↓
Collect ToolExecutionResult
   ↓
Restore stable order
   ↓
Append Tool Messages
   ↓
Next Turn
```

---

# 一百零一、并行不是“让模型更聪明”

Parallel Tool Call 解决的是：

```text
执行效率
```

它不会自动改善：

```text
Tool Selection Accuracy
事实正确性
业务判断能力
```

模型选错了 3 个 Tool：

```text
并行只是更快地错 3 个
```

所以：

> **正确 Tool Selection 仍然是前提。**

---

# 一百零二、并行甚至会放大错误

串行时：

```text
第一步错了
可能下一轮就发现
```

并行时：

```text
一次可能同时执行多个错误动作
```

尤其 Write Tool。

所以：

```text
并行越强
执行前校验越重要
```

---

# 一百零三、本篇必须记住的 15 个结论

1. **Parallel Tool Call 是一个 Turn 中出现多个 Tool Call，并允许其中独立的 Tool 同时执行。**

2. **多个 Tool Call 不等于必须并行。**

3. **判断能否并行的核心是依赖关系和共享副作用。**

4. **Read Tool 通常比 Write Tool 更容易安全并行。**

5. **并行主要优化 Wall-Clock Latency，而不是保证降低调用次数或成本。**

6. **一次 LLM Response 返回 3 个 Tool Call，仍然只算 1 个 Turn。**

7. **并行场景中 tool_call_id 更加重要，因为多个 Result 必须准确关联多个 Call。**

8. **执行完成顺序可以不稳定，但 Result Assembly 最好保持确定性。**

9. **部分 Tool 失败不一定意味着整个 Agent Run 必须失败。**

10. **Fail Fast、Best Effort、Required All 是三种常见错误策略。**

11. **每个 Tool 仍然需要 Validation、Permission、Approval、Idempotency。**

12. **并行执行必须有 Timeout、Concurrency Limit 和下游 Rate Limit 意识。**

13. **MAX_TURNS 不能限制单轮大量 Tool Calls，因此可能还需要 MAX_TOOL_CALLS。**

14. **Parallel Tool Call 是 Agent Loop 内部的一种执行策略，不是 Agent Loop 的替代品。**

15. **并行的第一原则不是“更快”，而是“先确保语义正确”。**

---

# 一百零四、自测

## 问题 1

为什么多个 Tool Call 不一定能并行？

你应该能够回答：

> 因为某些 Tool 的输入依赖另一个 Tool 的输出，或者多个 Tool 会修改同一个共享业务状态。并行可能改变业务语义或产生竞态。

---

## 问题 2

三个 Tool 在一个模型响应中返回，算几个 Turn？

你应该能够回答：

> 一个 Turn，因为只发生了一次 LLM 决策；但包含三个 Tool Calls。

---

## 问题 3

为什么并行场景下 tool_call_id 更重要？

你应该能够回答：

> 因为一条 assistant message 可能同时包含多个 Tool Call，每个 Tool Result 必须准确关联自己对应的 Call。

---

## 问题 4

为什么结果最好按原始 Tool Calls 顺序重组？

你应该能够回答：

> 并发执行完成顺序不稳定，按原始顺序重组可以让消息、日志和测试更确定、更易排查，同时依靠 tool_call_id 保证协议关联。

---

## 问题 5

一个 Tool Timeout 是否必须让整个批次失败？

你应该能够回答：

> 不一定。取决于该 Tool 是否关键，以及系统采用 Fail Fast、Best Effort 还是 Required All 策略。

---

## 问题 6

为什么 Read Tool 一般比 Write Tool 更适合并行？

你应该能够回答：

> Read Tool 通常不修改共享状态，而多个 Write Tool 可能产生竞态、顺序依赖或重复副作用，因此风险更高。

---

## 问题 7

Parallel Tool Call 能不能替代 Agent Loop？

你应该能够回答：

> 不能。它只是某一个 Turn 内多个 Tool 的执行方式，执行完成后仍然需要把结果放回 Context，再进入下一 Turn。

---

# 一百零五、本篇完成标准

读完以后，你应该能解释：

```text
什么是 Parallel Tool Call？
```

并能判断：

```text
queryCampaign + queryBudget
为什么可能并行？

createCampaign + updateBudget
为什么不能并行？

两个 Write Tool 为什么更危险？

多个 Tool Result 怎么回传？

一个 Tool 失败怎么办？
```

还应该理解：

```text
并行优化的是等待时间
而不是无条件减少 Token 或成本
```

---

# 一百零六、本 Node 的停止点

当前只学习：

```text
多个 Tool Calls
↓
依赖关系
↓
串行 / 并行
↓
部分失败
↓
结果聚合
↓
下一 Turn
```

暂时不要深入：

```text
线程池参数调优
ForkJoinPool
虚拟线程性能测试
Reactive Streams
复杂 DAG 调度
分布式任务队列
```

这些不是本篇重点。

---

# 一百零七、下一步：Node 040

下一节：

```text
Node 040：Tool Context
```

我们会继续研究一个非常关键的问题：

> **Tool 执行时，真的只需要模型生成的 arguments 吗？**

答案通常不是。

Tool 还可能需要：

```text
userId
tenantId
permissions
traceId
requestId
sessionId
locale
deadline
```

而这些信息：

```text
不能让模型随便生成
```

所以 Node 040 会进一步建立：

```text
Model Arguments
vs
Trusted Application Context
```

的边界。

---

# 本篇一句话总结

> **Parallel Tool Call 的本质，是让同一 Turn 中彼此独立、无共享副作用冲突的 Tool 同时执行，以减少等待时间；但是否并行、如何限流、如何处理失败、如何关联结果，最终都必须由 Application Runtime 控制。**

---

## 学习记录

- 理论阅读日期：2026-12-03
- 理论学习状态：已读完
- 真实模型与并行执行实验：按用户决定跳过，未验证一次响应返回多个 Tool Call 或并行耗时
- 已建立的认知：多个 Tool Call 不等于必须并行，只有无输入依赖、无共享写冲突且错误策略明确的动作才适合并行
- 是否达到完成标准：理论范围完成，多 Tool Result 关联、部分失败、稳定顺序、Timeout 与并发限制尚未通过代码验证，后续在 Node 042 项目中按需补齐
