# Node 038：Agent 无限循环到底是什么？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：核心理论 + 最小检测设计篇  
> 学习定位：在 Node 036 已经理解 Agent Loop、Node 037 已经理解 Termination Condition 之后，进一步研究一个非常典型的 Agent 运行问题：**Agent 虽然“能停”，但能不能更早发现自己已经在原地打转？**  
> 本篇核心：**MAX_TURNS 只能保证 Agent 最终会停，而 Loop Detection 要解决的是：能不能在明显重复、无进展时更早停止。**  
> 本篇边界：重点学习重复 Tool Call、重复参数、重复 Observation、A→B→A→B 等循环模式，以及最小的检测思路；不展开复杂图算法、概率式轨迹检测、生产级分布式状态管理。  
> 前置要求：已经理解 Agent Loop、Turn、Termination Condition、MAX_TURNS、Tool Call、Tool Result 和 messages 演化。

---

# 一、为什么学完 MAX_TURNS 还不够？

Node 037 中我们已经知道：

```text
MAX_TURNS
```

是 Agent Loop 最简单、最重要的保险丝之一。

例如：

```text
MAX_TURNS = 8
```

意味着：

```text
不管模型怎么跑
最多允许 8 个 Turn
第 8 轮后必须停止
```

这已经能保证：

> **Agent 不会真正无限运行。**

但是这里还有一个问题。

假设 Agent 从第 2 轮开始就已经陷入循环：

```text
Turn 1
queryCampaign(123)

Turn 2
queryBudget(123)

Turn 3
queryCampaign(123)

Turn 4
queryBudget(123)

Turn 5
queryCampaign(123)

Turn 6
queryBudget(123)

Turn 7
queryCampaign(123)

Turn 8
queryBudget(123)

STOP
```

从系统安全角度：

```text
MAX_TURNS 生效了
```

但从效率角度：

```text
其实 Turn 4 左右
我们就已经能看出来
它在重复
```

所以：

> **MAX_TURNS 是兜底，而不是智能检测。**

---

# 二、本篇最重要的一句话

> **Agent 无限循环，本质上不是一定真的“无限”，而是 Agent 在多个 Turn 中重复执行相同或等价动作，却没有产生新的有效进展。**

生产 Agent 一般都有：

```text
MAX_TURNS
Timeout
Budget
```

所以严格意义上的“无限运行”通常会被硬边界截断。

工程上说“Agent 陷入循环”，更接近：

> **它在不断消耗轮次，但任务状态没有向前推进。**

---

# 三、最简单的循环：完全相同 Tool Call

例如用户问：

```text
campaign 123 当前状态是什么？
```

模型：

```text
Turn 1
queryCampaign(123)
```

Tool Result：

```text
status = ACTIVE
```

正常情况下下一轮应该：

```text
Final Answer
```

但模型却：

```text
Turn 2
queryCampaign(123)

Tool Result:
status = ACTIVE

Turn 3
queryCampaign(123)

Tool Result:
status = ACTIVE
```

这就是最容易识别的：

> **重复 Tool Call。**

---

# 四、为什么模型会重复调用同一个 Tool？

原因很多，例如：

```text
模型没有正确理解 Tool Result
Tool Result 太模糊
System Prompt / Tool Description 有冲突
Tool Error 一直返回可重试
Context 中缺少之前的 Observation
模型推理本身不稳定
```

所以不要简单认为：

> 重复 Tool Call 一定是模型“笨”。

很多时候是：

```text
Tool Result
Prompt
Context
Tool Design
Agent Runtime
```

共同导致。

---

# 五、第二类循环：A → B → A → B

例如：

```text
Turn 1
queryCampaign(123)

Turn 2
queryBudget(123)

Turn 3
queryCampaign(123)

Turn 4
queryBudget(123)

Turn 5
queryCampaign(123)

Turn 6
queryBudget(123)
```

这里每一轮都不等于上一轮。

所以如果你只检测：

```text
currentToolCall == previousToolCall
```

就检测不到。

但整体轨迹明显是：

```text
A
B
A
B
A
B
```

这属于：

> **周期性循环。**

---

# 六、第三类情况：Tool Name 相同，但参数变化

例如：

```text
queryCampaign(123)
queryCampaign(124)
queryCampaign(125)
```

这不一定是循环。

如果用户本来就要求查询多个 Campaign，这完全合理。

所以：

```text
重复 Tool Name
≠
无限循环
```

真正要看的是：

```text
参数变化是否有意义？
结果是否带来新信息？
任务目标是否在推进？
```

---

# 七、第四类情况：参数看起来不同，语义上却一样

例如：

```json
{"campaignId":123,"includeDetails":false}
```

和：

```json
{"includeDetails":false,"campaignId":123}
```

原始 JSON 字符串不同，但语义一样。

所以生产级检测不能只做：

```java
rawJson1.equals(rawJson2)
```

而应该考虑：

```text
参数标准化
Canonicalization
```

例如：

```text
JSON Parse
↓
按 Key 排序
↓
补默认值
↓
再比较
```

不过学习 Demo 不需要现在实现一套通用框架。

---

# 八、第五类循环：Action 和 Observation 都重复

例如：

```text
queryCampaign(123)
→ ACTIVE

queryCampaign(123)
→ ACTIVE

queryCampaign(123)
→ ACTIVE
```

这里：

```text
Action 重复
+
Observation 重复
```

这是非常强的信号：

> **Agent 没有获得任何新信息。**

可以理解成：

```text
同样的动作
+
同样的结果
=
大概率没有进展
```

---

# 九、什么叫 Progress？

这是理解 Loop Detection 的关键。

正常 Agent Loop 应该：

```text
不知道 Campaign 状态
↓
查到 ACTIVE
↓
不知道预算
↓
查到 100
↓
信息齐全
↓
Final Answer
```

每一轮都让任务状态向前推进。

而循环更像：

```text
已经知道状态
↓
又查状态
↓
结果没变
↓
再查状态
↓
结果还是没变
```

所以：

> **Loop 的本质往往不是“重复”本身，而是“重复且无进展”。**

---

# 十、Loop Detection 真正想判断什么？

不是简单判断：

```text
有没有重复
```

而是：

> **这个重复是否意味着任务没有继续推进？**

例如分页：

```text
searchCampaigns(page=1)
searchCampaigns(page=2)
searchCampaigns(page=3)
```

Tool Name 一直一样，但任务明显在推进。

所以：

```text
重复
```

只是信号，不是结论。

---

# 十一、最简单的检测：连续相同 Tool Call

第一版可以记录：

```text
上一轮 Tool Call
```

如果：

```text
Tool Name 相同
+
关键参数相同
```

则增加计数。

例如：

```text
queryCampaign(123)
queryCampaign(123)
queryCampaign(123)
```

当重复达到阈值：

```text
Terminate
```

伪代码：

```java
if (currentCall.equals(previousCall)) {
    sameCallCount++;
} else {
    sameCallCount = 1;
}

if (sameCallCount >= MAX_SAME_CALLS) {
    terminate(LOOP_DETECTED);
}
```

---

# 十二、为什么第一次重复不应该立刻停止？

因为重复一次可能合理。

例如：

```text
第一次查询
→ Timeout

第二次查询
→ Retry
```

或者：

```text
第一次查询状态
第二次确认状态
```

所以：

```text
出现一次重复
```

不一定代表循环。

一般需要：

```text
Repeat Threshold
重复阈值
```

---

# 十三、Repeat Threshold

例如：

```text
MAX_SAME_CALLS = 3
```

意思：

```text
相同 Tool + 相同关键参数
连续出现 3 次
→ 认为可能卡住
```

这属于：

```text
Heuristic
启发式规则
```

不是数学证明。

---

# 十四、为什么 Loop Detection 经常只能是启发式？

因为任务是开放的。

例如：

```text
queryJobStatus(jobId=abc)
```

连续调用：

```text
RUNNING
RUNNING
RUNNING
COMPLETED
```

这可能是合法轮询。

但：

```text
queryCampaign(123)
→ ACTIVE
queryCampaign(123)
→ ACTIVE
queryCampaign(123)
→ ACTIVE
```

可能就是无意义重复。

所以通常需要：

```text
阈值
+
Tool 类型
+
Result
+
业务上下文
```

共同判断。

---

# 十五、第二种检测：最近 N 个 Tool Calls

只比较上一轮太弱。

可以维护：

```text
recentToolCalls
```

例如最近 6 次：

```text
[A, B, A, B, A, B]
```

可以检测：

```text
周期 2
```

即：

```text
AB
AB
AB
```

---

# 十六、最小周期检测

例如历史：

```text
A B A B
```

检查：

```text
最后 2 个
是否等于
前 2 个
```

也就是：

```text
[A, B] == [A, B]
```

如果继续：

```text
A B A B A B
```

信号更强。

---

# 十七、A → B → A → B 为什么会发生？

例如：

```text
queryCampaign
→ ACTIVE
```

模型认为：

```text
还需要预算
```

于是：

```text
queryBudget
→ 100
```

但下一轮由于 Context 或 Prompt 有问题，模型又认为：

```text
我还不知道 Campaign 状态
```

于是重新：

```text
queryCampaign
```

再下一轮又：

```text
queryBudget
```

循环形成。

这通常意味着：

```text
模型没有稳定利用之前的 Observation
```

---

# 十八、这和“为什么要带历史”直接相关

如果后续模型调用没有正确携带：

```text
之前的 Tool Result
```

那么模型可能真的不知道：

```text
自己已经查过什么
```

因此不断重复查询。

所以 Loop Detection 还能帮助发现：

```text
Context Management Bug
```

而不只是“模型行为问题”。

---

# 十九、第三种检测：相同 Action + 相同 Observation

可以给每一步生成：

```text
Step Signature
```

例如：

```text
toolName
+
normalizedArguments
+
normalizedResult
```

得到：

```text
queryCampaign
campaignId=123
status=ACTIVE
```

如果完全相同的 Step Signature 重复多次：

```text
大概率没有新进展
```

---

# 二十、为什么把 Result 加入检测更合理？

因为相同 Tool Call 有时是合法的。

例如：

```text
queryJobStatus(abc)
```

结果：

```text
RUNNING
RUNNING
COMPLETED
```

Tool Call 一样，但 Observation 发生了变化。

所以：

```text
Call 相同
```

不一定表示：

```text
没有进展
```

而：

```text
Call 相同
+
Result 也相同
```

则是更强的循环信号。

---

# 二十一、轮询本身也可能卡死

例如：

```text
queryJobStatus
→ RUNNING
queryJobStatus
→ RUNNING
queryJobStatus
→ RUNNING
...
```

这时可以设置：

```text
Polling Limit
Timeout
Backoff
```

所以：

> **不同 Tool 可能需要不同重复策略。**

---

# 二十二、为什么 Loop Detection 需要业务感知？

例如：

```text
queryJobStatus
```

重复几次可能合理。

但：

```text
chargeMoney(100)
```

重复一次都很危险。

虽然 Node 035 已经有幂等性，

仍然应该避免无意义重复。

所以：

```text
Read Tool
Write Tool
Polling Tool
```

不能完全采用同一种重复规则。

---

# 二十三、Read Tool 和 Write Tool 的循环风险不同

Read Tool 重复通常主要造成：

```text
Token
Latency
API Cost
Rate Limit
```

Write Tool 重复可能造成：

```text
重复扣款
重复修改预算
重复创建对象
重复发送消息
```

风险明显更高。

所以 Write Tool 往往需要：

```text
Loop Detection
+
Idempotency
+
Approval
```

多层保护。

---

# 二十四、Loop Detection 不能替代 Idempotency

非常重要。

你不能说：

```text
有重复检测
所以不需要幂等
```

因为 Detector 可能：

```text
漏判
误判
检测得太晚
```

而幂等解决：

```text
即使重复请求真的到达
业务副作用也只生效一次
```

职责完全不同。

---

# 二十五、Loop Detection 也不能替代 MAX_TURNS

Agent 可能每轮都不重复：

```text
A
B
C
D
E
F
G
H
...
```

但仍然永远不结束。

所以：

```text
Loop Detection
→ 尽早发现明显重复

MAX_TURNS
→ 最终硬边界
```

两者必须同时存在。

---

# 二十六、Loop Detection 也不能替代 Timeout

即使只发生 2 个 Turn，

某个 Tool 也可能：

```text
卡住几分钟
```

因此：

```text
Loop Detection
MAX_TURNS
Timeout
Budget
```

是不同维度的保护。

---

# 二十七、可以把 Agent Guard 看成多层防线

```text
Tool Validation
↓
Permission / Approval
↓
Idempotency
↓
Loop Detection
↓
MAX_TURNS
↓
Timeout / Budget
```

每一层解决不同问题。

---

# 二十八、第四种思路：Progress Marker

更高级一点，

Application 可以维护：

```text
campaignStatusKnown = true
budgetKnown = true
metricsKnown = false
```

如果模型再次请求：

```text
queryCampaign
```

而：

```text
campaignStatusKnown = true
```

且数据没有过期，

Application 就可以认为：

```text
这个调用可能没有必要
```

这比简单比较字符串更智能。

---

# 二十九、Progress Marker 会让系统更像 Workflow

是的。

因为 Application 开始知道：

```text
目标需要什么
现在已经完成什么
```

这意味着：

```text
一部分决策权
从 LLM
回到 Application
```

所以 Agent 和 Workflow 并不是绝对二分。

更像一个光谱：

```text
更自由的 Agent
←────────────→
更强控制的 Workflow
```

---

# 三十、不要依赖完整 Chain of Thought 做检测

理论上你可能想：

```text
比较模型每轮思考文本
```

但工程上不应该依赖：

```text
完整私有推理过程
```

作为 Runtime 协议。

更稳定的是观察：

```text
Tool Call
Tool Args
Tool Result
Structured State
```

也就是：

> **检测可观察行为，而不是模型内部思考。**

---

# 三十一、为什么行为比模型“自我报告”更可信？

你可以问模型：

```text
你是不是在重复？
```

模型可能说：

```text
没有，我还在分析。
```

但真实轨迹是：

```text
queryCampaign(123)
queryCampaign(123)
queryCampaign(123)
```

Runtime 应该依据：

```text
真实执行轨迹
```

而不是完全相信模型自己判断。

---

# 三十二、Execution Trace 是什么？

例如：

```text
Turn 1
LLM → queryCampaign(123)
Tool → ACTIVE

Turn 2
LLM → queryBudget(123)
Tool → 100

Turn 3
LLM → queryCampaign(123)
Tool → ACTIVE
```

这串：

```text
Decision
Action
Observation
```

就是：

```text
Execution Trace
执行轨迹
```

Loop Detection 本质上是在：

> **观察最近的 Execution Trace，寻找重复且无进展的模式。**

---

# 三十三、为什么 Agent 特别需要 Tracing？

普通 API 路径通常比较固定。

Agent 的路径是动态的：

```text
LLM
→ Tool A
→ LLM
→ Tool B
→ LLM
→ Tool A
→ ...
```

如果没有 Trace，

你很难知道：

```text
为什么跑了 8 轮？
哪一轮开始重复？
为什么选这个 Tool？
```

所以后面学 Observability 时，

Tracing 会非常重要。

---

# 三十四、最小 Loop Detector 需要记录什么？

第一版完全可以只记录：

```text
turn
toolName
normalizedArgs
toolResultSummary
```

例如：

```text
1 | queryCampaign | campaignId=123 | ACTIVE
2 | queryBudget   | campaignId=123 | 100
3 | queryCampaign | campaignId=123 | ACTIVE
4 | queryBudget   | campaignId=123 | 100
```

光看这个轨迹：

```text
ABAB
```

已经很明显。

---

# 三十五、Tool Call Signature

可以为每个 Tool Call 生成：

```text
ToolCallSignature
```

例如：

```text
queryCampaign|campaignId=123
```

或者：

```text
queryBudget|campaignId=123
```

Runtime 保存：

```text
List<ToolCallSignature> recentCalls
```

用于检测。

---

# 三十六、为什么要 Normalize Arguments？

因为：

```json
{"campaignId":123,"includeDetails":false}
```

和：

```json
{"includeDetails":false,"campaignId":123}
```

语义相同。

所以更工程化的做法：

```text
parse
↓
normalize
↓
compare
```

---

# 三十七、学习 Demo 不需要通用 JSON Canonicalization

我们的固定 Tool 很简单。

完全可以直接生成：

```text
queryCampaign:123
```

这种 Signature。

不要为了本节：

```text
先造一套通用 JSON Canonicalization Framework
```

学习收益很低。

---

# 三十八、检测策略 1：Same Call Limit

例如：

```text
同一个 Tool + 同一个关键参数
最多允许连续 3 次
```

第 3 次或第 4 次：

```text
terminate
```

具体阈值由设计决定。

---

# 三十九、检测策略 2：Pattern Repeat

检测：

```text
A B A B
```

甚至：

```text
A B C A B C
```

如果相同周期重复多次：

```text
LOOP_DETECTED
```

它能捕获：

```text
多 Tool 周期循环
```

---

# 四十、检测策略 3：No Progress Count

维护：

```text
noProgressTurns
```

每轮判断：

```text
有没有获得新事实？
有没有新的状态变化？
任务是否向前推进？
```

如果连续 N 轮无进展：

```text
Terminate
```

这是更通用，但更难实现的策略。

---

# 四十一、No Progress 最难的地方

就是定义：

```text
什么叫“新进展”？
```

例如结果：

```text
100 → 101
```

算不算进展？

取决于业务目标。

所以：

```text
No Progress Detection
```

往往需要领域知识。

---

# 四十二、检测策略 4：Tool Execution Budget

除了：

```text
MAX_TURNS
```

还可以有：

```text
MAX_TOOL_CALLS
```

例如：

```text
一次 Agent Run
最多允许 10 次 Tool 执行
```

这也是一种防失控机制。

---

# 四十三、为什么 Tool Budget 和 MAX_TURNS 不一样？

因为以后 Node 039 会学：

```text
一个 Turn 里
可以出现多个 Tool Calls
```

所以：

```text
Turns = 5
```

可能：

```text
Tool Calls = 15
```

因此：

```text
MAX_TURNS
```

和：

```text
MAX_TOOL_CALLS
```

可以分别设置。

---

# 四十四、Write Tool 可以有更严格 Budget

例如：

```text
Read Tool
最多 20 次

Write Tool
最多 3 次
```

甚至：

```text
每次 Write Tool
都要求 Approval
```

这属于风险分级。

---

# 四十五、检测到循环后怎么办？

最简单：

```text
立即停止
```

例如：

```text
TerminationReason = LOOP_DETECTED
```

并明确告诉上层：

```text
Agent 因检测到重复执行而终止
```

---

# 四十六、要不要提醒模型再试一次？

一种策略：

```text
第一次检测重复
↓
给模型警告
↓
再允许一个 Turn
```

例如：

```text
You have repeated the same tool call.
Use existing observations or choose another valid action.
```

但这是：

```text
Soft Constraint
```

模型仍可能继续重复。

---

# 四十七、Soft Warning 不能代替 Hard Stop

可以：

```text
第一次重复
→ Warning

继续重复
→ Hard Stop
```

但最终停止权仍然必须在：

```text
Application
```

---

# 四十八、检测到循环后能不能自动换策略？

例如：

```text
Tool A 一直失败
```

Application 自动：

```text
切换 Tool B
```

这已经属于：

```text
Recovery
Fallback
Planner
```

本篇不深入。

现在先做到：

> **能发现、能停止。**

---

# 四十九、Loop Detection 会误判

任何启发式规则都可能：

```text
False Positive
```

例如：

```text
queryJobStatus
```

正常需要轮询 5 次，

但规则写成：

```text
重复 3 次就终止
```

就会误杀正常流程。

所以：

```text
不同 Tool
可能需要不同重复策略
```

---

# 五十、Tool Metadata 可以声明重复策略

更工程化一点可以有：

```text
queryJobStatus:
allowRepeat = true
maxRepeat = 20

queryCampaign:
maxRepeat = 2

chargeMoney:
allowRepeat = false
```

这些以后可以属于：

```text
Tool Metadata / Tool Policy
```

现在先知道这个方向即可。

---

# 五十一、Agent Loop 不只是一个 while

最初看：

```java
while (...) {
    callLlm();
    executeTool();
}
```

很简单。

但真正 Runtime 会逐渐出现：

```text
Termination Policy
Loop Detection
Tool Budget
Permission
Approval
Idempotency
Tracing
State
```

所以：

> **Loop 代码很简单，Runtime 工程问题并不简单。**

---

# 五十二、一个推荐的 Runtime 顺序

未来可以形成：

```text
Start Turn
   ↓
Check Cancel / Timeout / Budget
   ↓
Call LLM
   ↓
Final Answer?
 ├── Yes → End
 └── No
      ↓
Parse Tool Calls
      ↓
Loop Detection
      ↓
Validation
      ↓
Permission
      ↓
Approval
      ↓
Idempotency
      ↓
Execute Tool
      ↓
Normalize Result
      ↓
Record Trace
      ↓
Append Messages
      ↓
Next Turn
```

具体顺序以后可以调整。

---

# 五十三、Loop Detection 和 Approval 的关系

例如模型连续两次请求：

```text
updateBudget(123, 500)
```

第一次：

```text
Approval
→ Approved
→ Execute
```

第二次：

如果直接再弹 Approval：

```text
用户又被问一次
```

其实它可能已经是重复。

所以 Loop Detection 可以减少：

```text
重复审批
```

---

# 五十四、Loop Detection 和 Idempotency 的关系

可以理解成：

```text
Loop Detection
→ 尽量不让重复动作继续走

Idempotency
→ 即使重复动作真的走到了执行层，也不重复产生业务副作用
```

它们形成：

```text
双保险
```

---

# 五十五、重复 Tool Call 一定要回传给模型吗？

不一定。

如果 Runtime 已经决定：

```text
终止
```

可以直接：

```text
AgentRunResult:
terminationReason = LOOP_DETECTED
```

不必为了告诉模型：

```text
“你循环了”
```

再额外消耗一个 Turn。

---

# 五十六、也可以把 LOOP_DETECTED 当 Observation

另一种设计：

```text
Tool Execution Blocked:
REPEATED_TOOL_CALL
```

然后交给模型：

```text
请换策略
```

但这需要：

```text
额外预算
更复杂控制
```

本阶段暂时不做。

---

# 五十七、Loop Detection 和 Retry 容易冲突

例如：

```text
queryCampaign
→ TIMEOUT
```

Application Retry：

```text
queryCampaign
→ TIMEOUT
```

看起来：

```text
相同 Tool
相同参数
```

但其实这是：

```text
Runtime Retry
```

不是：

```text
模型重复决策
```

所以最好区分两层。

---

# 五十八、为什么 Retry 最好在 Tool Executor 内部处理？

例如网络错误：

```text
503
Timeout
Rate Limit
```

确定性的重试策略可以由：

```text
Tool Executor / HTTP Client
```

处理。

这样 Agent Loop 只看到：

```text
一次语义 Tool Call
```

而不是：

```text
A
A
A
```

减少“假循环”。

---

# 五十九、Loop Detection 日志应该记录什么？

至少可以记录：

```text
runId
turn
toolName
arguments
resultSummary
repeatCount
detectedPattern
terminationReason
```

例如：

```text
runId=abc
turn=6
pattern=ABABAB
terminationReason=LOOP_DETECTED
```

以后排查非常有用。

---

# 六十、为什么 LOOP_DETECTED 值得单独一个 TerminationReason？

Node 037 中：

```text
FINAL_ANSWER
MAX_TURNS
TIMEOUT
TOKEN_BUDGET
FATAL_ERROR
CANCELLED
```

Node 038 可以新增：

```text
LOOP_DETECTED
```

这样你可以区分：

```text
只是跑太久

vs

明确识别到了重复轨迹
```

---

# 六十一、MAX_TURNS 和 LOOP_DETECTED 的区别

例如：

```text
A B C D E F G H
```

没有明显重复，

最后：

```text
MAX_TURNS
```

而：

```text
A B A B A B
```

可以提前：

```text
LOOP_DETECTED
```

这对排错意义完全不同。

---

# 六十二、一个最小 Java 数据结构

可以想象：

```java
record ToolCallSignature(
        String toolName,
        String normalizedArguments
) {}
```

Runtime 保存：

```java
List<ToolCallSignature> recentCalls;
```

每次：

```text
新增 Current Call
↓
检查连续重复
↓
检查周期模式
```

第一版足够了。

---

# 六十三、连续重复检测伪代码

```java
ToolCallSignature current = signature(toolCall);

if (current.equals(lastCall)) {
    sameCallCount++;
} else {
    sameCallCount = 1;
}

if (sameCallCount >= MAX_SAME_CALLS) {
    return terminate(LOOP_DETECTED);
}

lastCall = current;
```

---

# 六十四、ABAB 检测伪代码

假设：

```java
List<ToolCallSignature> history;
```

最后四个：

```text
x1 x2 x3 x4
```

如果：

```text
x1 == x3
AND
x2 == x4
```

可能形成：

```text
ABAB
```

例如：

```java
if (history.size() >= 4) {

    int n = history.size();

    if (history.get(n - 4).equals(history.get(n - 2))
            && history.get(n - 3).equals(history.get(n - 1))) {

        loopDetected = true;
    }
}
```

这只是教学版，不是通用算法。

---

# 六十五、为什么现在不写通用周期算法？

因为目标不是：

```text
做一个完美 Loop Detector
```

而是理解：

```text
Agent 执行轨迹可以被观察
重复模式可以被 Runtime 识别
```

以后真的遇到生产需求，再做复杂抽象。

---

# 六十六、本 Node 适合什么实验？

非常适合：

```text
本地 Fake Agent Loop
```

不需要浪费真实模型 Token。

可以让：

```text
FakeLlm
```

按固定顺序返回 Tool Call。

---

# 六十七、Case A：连续重复

模拟：

```text
Turn 1
queryCampaign(123)

Turn 2
queryCampaign(123)

Turn 3
queryCampaign(123)
```

设置：

```text
MAX_SAME_CALLS = 3
```

Expected：

```text
LOOP_DETECTED
```

---

# 六十八、Case B：ABAB

模拟：

```text
Turn 1
queryCampaign(123)

Turn 2
queryBudget(123)

Turn 3
queryCampaign(123)

Turn 4
queryBudget(123)
```

Expected：

```text
检测到 ABAB Pattern
```

是否第 4 轮就停，

或者等：

```text
ABABAB
```

再停，

取决于阈值设计。

---

# 六十九、Case C：正常多步流程

模拟：

```text
queryCampaign
queryBudget
queryMetrics
Final Answer
```

Expected：

```text
不触发 Loop Detection
```

这很重要。

Detector 不只是要：

```text
能拦异常
```

还要：

```text
不误杀正常流程
```

---

# 七十、Case D：合法轮询

模拟：

```text
queryJobStatus
→ RUNNING

queryJobStatus
→ RUNNING

queryJobStatus
→ COMPLETED
```

Expected：

```text
不要过早终止
```

帮助理解：

> **重复不等于死循环。**

---

# 七十一、实验应该打印什么？

建议：

```text
Turn
Tool Signature
Recent History
Same Call Count
Detected Pattern
Termination Reason
```

例如：

```text
Turn 4
Current: queryBudget:123

History:
[
  queryCampaign:123,
  queryBudget:123,
  queryCampaign:123,
  queryBudget:123
]

Pattern:
ABAB

Termination:
LOOP_DETECTED
```

---

# 七十二、AI 时代这一节真正要掌握什么？

Codex 很容易帮你写检测代码。

你真正要判断：

```text
为什么检测？
检测什么？
哪些重复合法？
哪些 Tool 风险高？
有没有误判？
有没有 MAX_TURNS 兜底？
```

这才是工程能力。

---

# 七十三、以后看 AI 生成的 Agent Runtime，要检查什么？

至少：

```text
有没有 MAX_TURNS？

有没有 Execution Trace？

是否会连续重复同一个 Tool Call？

参数是否做合理 Normalize？

是否区分 Retry 和 Agent Loop？

是否允许合法 Polling？

Write Tool 是否有更严格保护？

Loop Detected 后是否真的停止？

是否有 LOOP_DETECTED 这类可观察结果？
```

---

# 七十四、最容易犯的错误 1：只看 Tool Name

错误：

```text
queryCampaign
queryCampaign
```

就认为循环。

正确至少要看：

```text
Tool Name
+
关键参数
```

因为：

```text
queryCampaign(123)
queryCampaign(456)
```

可能完全合理。

---

# 七十五、最容易犯的错误 2：只比较原始 JSON 字符串

因为：

```text
字段顺序
默认字段
数字格式
```

可能不同。

应该更接近：

```text
parse
normalize
compare
```

---

# 七十六、最容易犯的错误 3：第一次重复就停止

可能误杀：

```text
Retry
Polling
状态确认
```

所以一般需要：

```text
阈值
```

---

# 七十七、最容易犯的错误 4：有 Detector 就删掉 MAX_TURNS

危险。

正确是：

```text
Loop Detection
+
MAX_TURNS
+
Timeout
+
Budget
```

多层保护。

---

# 七十八、最容易犯的错误 5：检测到循环还继续执行 Write Tool

如果已经明确：

```text
同一个 Write Tool
同样参数
连续重复
```

还继续执行，

风险很高。

至少应该：

```text
先阻止执行
```

然后再决定：

```text
终止
或换策略
```

---

# 七十九、最容易犯的错误 6：让模型自己判断是否循环

模型自我反思只能作为辅助。

真正 Runtime 应观察：

```text
真实 Tool Calls
真实 Args
真实 Results
真实 Trace
```

---

# 八十、为什么 Node 038 放在 Node 039 前面？

Node 039 会学习：

```text
并行 Tool Call
```

一旦一个 Turn 可以同时有多个 Tool：

```text
Execution Trace
```

会更复杂。

所以先在：

```text
串行 Loop
```

里理解：

```text
重复
周期
无进展
```

再进入并行更自然。

---

# 八十一、本篇必须记住的 15 个结论

1. **MAX_TURNS 保证最终会停，但不能保证尽早发现无意义重复。**

2. **Agent Loop 问题的核心是多轮执行没有产生新的有效进展。**

3. **最简单的循环是同一个 Tool + 同样参数连续重复。**

4. **A→B→A→B 属于周期性循环，单纯比较上一轮检测不到。**

5. **重复 Tool Name 不等于无限循环。**

6. **参数变化不一定代表任务有进展。**

7. **相同 Action + 相同 Observation 是很强的“无进展”信号。**

8. **Loop Detection 通常是启发式规则，不是数学证明。**

9. **不同 Tool 对重复的容忍度不同。**

10. **Write Tool 的重复风险远高于 Read Tool。**

11. **Loop Detection 不能替代 Idempotency。**

12. **Loop Detection 不能替代 MAX_TURNS、Timeout 和 Budget。**

13. **Retry 与 Agent Loop 应尽量分层，否则容易出现假循环。**

14. **Execution Trace 是检测 Agent 循环的重要基础。**

15. **检测到循环后，最终停止权仍然属于 Application。**

---

# 八十二、自测

## 问题 1

为什么有了 MAX_TURNS 还需要 Loop Detection？

你应该能够回答：

> MAX_TURNS 只能在达到最大轮数时强制停止，而 Loop Detection 可以在明显重复、无进展时更早发现问题，减少 Token、延迟、Tool 成本和风险。

---

## 问题 2

重复调用同一个 Tool 是否一定是无限循环？

你应该能够回答：

> 不一定。分页、轮询、Retry 都可能合法重复，需要结合参数、Result、业务语义和重复次数判断。

---

## 问题 3

为什么 A→B→A→B 比连续 A→A 更难检测？

你应该能够回答：

> 因为每一轮和上一轮都不同，只比较相邻 Tool Call 检测不到，需要观察更长的 Execution Trace 和周期模式。

---

## 问题 4

Loop Detection 为什么不能替代幂等性？

你应该能够回答：

> Loop Detection 可能漏判，也可能在重复副作用已经发生后才发现；幂等性负责保证即使重复请求到达，业务副作用也只生效一次。

---

## 问题 5

为什么 Tool Result 也值得加入循环判断？

你应该能够回答：

> 因为相同 Tool Call 有时是合法轮询，Result 是否变化能帮助判断任务是否真的有新进展。

---

## 问题 6

为什么 Retry 最好尽量在 Tool Executor 内部处理？

你应该能够回答：

> 确定性的网络重试如果每次都交给 LLM 决策，会额外消耗 Turn，也容易被 Loop Detector 误判。放在 Tool Executor 内部能让 Agent Loop 看到更干净的语义动作。

---

## 问题 7

Node 037 和 Node 038 最核心的区别是什么？

你应该能够回答：

> Node 037 解决“无论如何最终都必须停”；Node 038 解决“能不能更早识别已经没有进展的重复执行”。

---

# 八十三、本篇完成标准

读完以后，你应该能够解释：

```text
什么叫 Agent 无限循环？
```

并能够区分：

```text
完全相同 Tool Call
A→B→A→B 周期循环
合法重复调用
Polling
Retry
无进展重复
```

还应该能解释：

```text
为什么不能只靠 MAX_TURNS？

为什么不能看到重复就立刻停止？

为什么 Loop Detection、Idempotency、MAX_TURNS 是不同层防线？

为什么 Execution Trace 很重要？
```

如果这些理解了，

Node 038 的核心认知就建立起来了。

---

# 八十四、本 Node 的停止点

当前只学习：

```text
Agent 为什么会原地打转
↓
重复 Tool Call
↓
周期模式
↓
重复 Observation
↓
简单检测
↓
LOOP_DETECTED
```

暂时不要展开：

```text
复杂图算法
AI 自适应 Loop Detector
概率式轨迹异常检测
分布式 Execution Trace
复杂 State Machine
```

这些现在没有必要。

---

# 八十五、下一步：Node 039

下一节：

```text
Node 039：并行 Tool Call
```

我们会研究：

```text
为什么模型有时候会一次请求多个 Tool？
```

例如：

```text
             ┌→ queryGoogleAds
Agent ───────┼→ queryMetaAds
             └→ queryTikTokAds
```

然后讨论：

```text
什么时候可以并行？
什么时候必须串行？
多个 Tool Result 怎么回传？
一个成功一个失败怎么办？
结果顺序重要吗？
```

这会让 Agent Runtime 从：

```text
一次只处理一个 Tool
```

继续进化成：

```text
一次可以处理多个独立动作
```

---

# 本篇一句话总结

> **Agent Loop Detection 的目标不是证明模型“真的无限循环”，而是通过观察 Tool Call、参数、结果和执行轨迹，尽早发现明显重复且无进展的行为；它是 MAX_TURNS 之前的一层智能保护，但永远不能替代硬终止、Timeout、Budget 和幂等性。**

---

## 学习记录

- 理论阅读日期：2026-12-03
- 理论学习状态：已读完
- 循环检测实验：按用户决定跳过，未实现连续重复、ABAB、No Progress 或执行预算检测
- 已建立的认知：Loop Detection 是启发式保护，不能替代 Max Turns、Timeout、Budget 和 Write Tool 幂等性
- 是否达到完成标准：理论范围完成，重复签名归一化、周期检测和误判边界尚未通过代码验证，后续在 Node 042 项目中按需补齐
