# Node 037：Termination Condition 到底是什么？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：核心理论篇  
> 学习定位：在 Node 036 已经理解 Agent Loop 如何持续运行之后，进一步解决一个必须面对的问题：**Agent 到底什么时候应该停止？**  
> 本篇核心：**Agent Loop 不能只会“继续”，还必须由 Application 明确定义“什么时候结束”。**  
> 本篇边界：重点学习 Final Answer、Max Turns、Timeout、Token / Cost Budget、Fatal Error、Manual Stop 等终止条件，以及“模型认为结束”和“系统强制结束”的区别；重复 Tool Call 检测、A → B → A → B 等循环模式识别留到 Node 038。  
> 前置要求：已经理解 Agent Loop、Tool Call、Tool Result、messages 演化，以及“LLM 提议动作，Application 控制执行”。

---

# 一、为什么刚学完 Agent Loop，就必须马上学 Termination Condition？

Node 036 中我们已经知道：

```text
User
 ↓
LLM
 ↓
Tool Call
 ↓
Application 执行 Tool
 ↓
Tool Result
 ↓
再次调用 LLM
 ↓
继续……
```

我们甚至可以写出：

```java
while (true) {

    LlmResponse response = callLlm(messages);

    if (response.hasToolCall()) {
        executeTool(response.toolCall());
        continue;
    }

    return response.text();
}
```

看起来已经像一个 Agent 了。

但这里立刻出现一个问题：

> **如果它一直不返回 Final Answer 呢？**

例如：

```text
Turn 1
LLM → queryCampaign

Turn 2
LLM → queryBudget

Turn 3
LLM → queryMetrics

Turn 4
LLM → queryCampaign

Turn 5
LLM → queryBudget

……
```

如果 Application 没有边界，那么：

```text
模型调用次数
→ 持续增加

Tool 调用次数
→ 持续增加

Token
→ 持续增加

延迟
→ 持续增加

费用
→ 持续增加
```

如果里面还有 Write Tool：

```text
风险
→ 更严重
```

所以真正的 Agent Runtime 不能只有：

```text
Continue
```

还必须有：

```text
Stop
```

---

# 二、本篇最重要的一句话

> **Termination Condition = Application 用来判断 Agent Loop 是否应该结束的一组条件。**

它解决的是：

```text
Agent 什么时候还能继续？
Agent 什么时候已经完成？
Agent 什么时候必须被强制停止？
```

注意：

**停止条件不应该完全交给模型决定。**

模型可以说：

```text
我已经有足够信息，可以回答用户了。
```

这是一个非常重要的停止信号。

但 Application 还必须有自己的硬边界：

```text
最大轮数
超时时间
Token Budget
Cost Budget
致命错误
人工取消
```

所以更准确的关系是：

```text
模型
→ 可以主动结束

Application
→ 可以强制结束
```

---

# 三、为什么只判断 Final Answer 不够？

最简单的 Agent Loop 可能是：

```java
if (!response.hasToolCall()) {
    return response.text();
}
```

也就是：

```text
模型不再调用 Tool
→ 认为任务结束
```

这当然是一个正常结束方式。

例如：

```text
User:
campaign 123 当前状态是什么？

Turn 1:
LLM → queryCampaign

Tool:
ACTIVE

Turn 2:
LLM → “campaign 123 当前状态为 ACTIVE。”

结束
```

这就是：

```text
Final Answer
```

也是最理想的一种停止情况。

但不能只依赖它。

因为模型有可能：

```text
一直继续调用 Tool
```

甚至：

```text
不断重复调用相同 Tool
```

如果代码只有：

```text
只要有 tool_calls 就继续
```

那么 Application 就失去了控制。

所以我们至少需要：

```text
正常结束条件
+
强制结束条件
```

---

# 四、Termination Condition 可以先分成两大类

为了方便理解，我们先分成：

```text
1. Natural Termination
   自然结束

2. Forced Termination
   强制结束
```

---

# 五、Natural Termination：自然结束

自然结束指：

> **Agent 自己已经完成了当前任务。**

最典型的情况就是：

```text
Final Answer
```

例如：

```text
LLM Response:

finish_reason = stop

content =
"campaign 123 当前状态为 ACTIVE，
每日预算为 100 元。"
```

这时候：

```text
没有新的 Tool Call
+
已经给出用户答案
```

Application 可以：

```text
return finalAnswer;
```

所以：

> **Final Answer 是最常见、最理想的 Termination Condition。**

---

# 六、Direct Answer 也是一种 Natural Termination

不要忘了 Node 036 中我们学过：

```text
0 次 Tool Call
也是合法 Agent Path
```

例如用户：

```text
ArrayList 和 LinkedList 有什么区别？
```

第一轮模型直接：

```text
Final Answer
```

那么：

```text
Turn 1
→ Final Answer
→ Stop
```

这同样属于：

```text
Natural Termination
```

所以 Agent 不一定：

```text
先调用 Tool 才能结束
```

---

# 七、Forced Termination：强制结束

强制结束表示：

> **即使模型还想继续，Application 也不再允许它继续运行。**

常见原因：

```text
Max Turns
Timeout
Token Budget
Cost Budget
Fatal Error
Manual Stop
```

这些条件都不是：

```text
“模型觉得自己完成了”
```

而是：

```text
“系统规定你必须停”
```

---

# 八、Max Turns：最大轮数

这是最基础、最重要的硬边界之一。

例如：

```java
int MAX_TURNS = 8;

for (int turn = 1; turn <= MAX_TURNS; turn++) {

    LlmResponse response = callLlm(messages);

    if (response.hasToolCall()) {
        executeTool(...);
        continue;
    }

    return response.text();
}

throw new AgentMaxTurnsException();
```

意思是：

```text
最多允许模型决策 8 轮。
```

即使第 8 轮以后模型还说：

```text
我要继续调用 Tool
```

Application 也会：

```text
拒绝继续
```

---

# 九、为什么一定要有 Max Turns？

因为你不能假设：

```text
模型一定会自己停
```

LLM 并不是一个严格状态机。

它可能：

```text
理解错任务
选择错 Tool
重复尝试
因为 Tool Error 持续寻找其他方案
不断重新检查同一个事实
```

所以：

```text
MAX_TURNS
```

相当于：

> **Agent Loop 最简单的保险丝。**

---

# 十、MAX_TURNS 应该设置多大？

没有一个永远正确的数字。

它取决于任务。

例如：

```text
简单客服 Agent
可能 3～5 轮就够

复杂研究 Agent
可能需要更多轮

Coding Agent
一次任务可能运行很多步骤
```

所以不能形成：

```text
MAX_TURNS = 10
永远正确
```

的认知。

真正的原则是：

> **这个上限应该足够完成正常任务，但不能大到让异常循环持续失控。**

在我们的学习 Demo 中：

```text
5
8
10
```

这种较小数字就足够了。

因为我们不是在做生产系统，而是在观察机制。

---

# 十一、Turn 到底怎么算？

这一点非常重要。

建议：

> **一次 LLM Decision 算一个 Turn。**

例如：

```text
Turn 1:
LLM → queryCampaign

Tool Result:
ACTIVE

Turn 2:
LLM → queryBudget

Tool Result:
100

Turn 3:
LLM → Final Answer
```

那么：

```text
LLM Calls = 3
Turns = 3
Tool Calls = 2
```

不要把：

```text
Tool 调用次数
```

和：

```text
Agent Turn
```

混在一起。

---

# 十二、为什么 Turn 定义要清晰？

因为以后你会记录：

```text
maxTurns
currentTurn
averageTurns
agent latency
cost per run
```

如果团队里有人认为：

```text
1 个 Tool = 1 Turn
```

另一个人认为：

```text
1 次 LLM = 1 Turn
```

指标就会完全混乱。

所以 Runtime 内部最好有清晰定义：

```text
Turn = 一次模型决策轮次
```

---

# 十三、Timeout：总运行时间超时

第二个非常重要的强制结束条件：

```text
Timeout
```

例如一个 Agent：

```text
LLM 调用 2 秒
 ↓
Tool API 3 秒
 ↓
LLM 2 秒
 ↓
Tool API 卡住 20 秒
```

如果没有总超时：

```text
用户可能一直等
```

所以可以规定：

```text
Agent 整体最多运行 30 秒
```

例如：

```text
startTime = now

每一轮：
    if now - startTime > 30s:
        stop
```

---

# 十四、Agent Timeout 和 HTTP Timeout 不是一回事

这个区别非常重要。

例如：

```text
HTTP Client Timeout
```

可能表示：

```text
queryCampaign 这个 API
单次请求最多等 3 秒
```

而：

```text
Agent Timeout
```

表示：

```text
整个 Agent Run
从用户请求开始到结束
最多 30 秒
```

所以：

```text
Tool Timeout
≠
Agent Timeout
```

一个 Agent 里面可能有：

```text
LLM Timeout
Tool Timeout
Agent Overall Timeout
```

不同层级。

---

# 十五、为什么只设置单次 HTTP Timeout 不够？

假设：

```text
每次 HTTP 最多 5 秒
```

但是 Agent 连续执行：

```text
10 次 Tool
+
10 次 LLM
```

每次都没有单独超时。

最终总耗时可能：

```text
40 秒
60 秒
甚至更久
```

所以：

> **单次请求有 Timeout，不代表整个 Agent Run 有时间边界。**

---

# 十六、Token Budget：Token 预算

Agent Loop 每一轮都会：

```text
重新调用模型
```

而且 messages 会不断增长。

于是：

```text
Prompt Tokens
通常越来越多
```

例如：

```text
Turn 1
Prompt = 500 tokens

Turn 2
Prompt = 800 tokens

Turn 3
Prompt = 1200 tokens

Turn 4
Prompt = 1700 tokens
```

总 Token 消耗会越来越大。

因此 Application 可以设置：

```text
Token Budget
```

例如：

```text
本次 Agent Run
最多允许消耗 10,000 Tokens
```

超过就停止。

---

# 十七、为什么 Token Budget 不是 Context Window？

这两个不要混。

```text
Context Window
```

表示：

> **单次模型请求最多可以容纳多少 Token。**

而：

```text
Token Budget
```

表示：

> **本次 Agent Run 总共允许消耗多少 Token。**

例如：

```text
模型 Context Window = 128k

但业务规定：
一次 Agent Run 最多消耗 8k Token
```

完全可以。

所以：

```text
Context Window
≠
Execution Budget
```

---

# 十八、Cost Budget：费用预算

Token 最终通常和费用有关。

所以生产环境中，有时不会只看：

```text
Token
```

而会进一步转换成：

```text
Cost
```

例如：

```text
本次 Agent Run
最多花费 $0.05
```

一旦超过：

```text
停止
```

这对于：

```text
高成本模型
多模型 Agent
长任务
批量任务
```

尤其重要。

---

# 十九、为什么 Cost Budget 比 Token Budget 更通用？

因为不同模型：

```text
输入价格不同
输出价格不同
缓存价格不同
推理 Token 价格可能不同
```

例如：

```text
Model A
1000 Token = X

Model B
1000 Token = Y
```

所以：

```text
10,000 Token
```

并不一定代表相同成本。

如果系统同时使用多个模型：

```text
Cost Budget
```

有时候更符合业务需求。

---

# 二十、Fatal Error：不可恢复错误

有些错误不应该继续 Loop。

例如：

```text
API Key 无效
权限系统不可用
关键配置缺失
数据库连接完全失败
Tool Schema 配置错误
模型 Provider 返回认证失败
```

这类错误通常属于：

```text
Fatal Error
```

意思是：

> **继续问模型也解决不了。**

如果 Application 明明知道：

```text
所有 Tool 都无法执行
```

还继续：

```text
LLM
↓
Tool
↓
失败
↓
LLM
↓
Tool
↓
失败
```

只是在浪费资源。

所以：

```text
Fatal Error
→ Terminate
```

---

# 二十一、Fatal Error 和 Tool Error 不一样

Node 030 学过 Tool Error。

例如：

```json
{
  "success": false,
  "errorCode": "NOT_FOUND",
  "retryable": false
}
```

有些 Tool Error 可以作为 Observation 给模型。

例如：

```text
campaign 999 不存在
```

模型看到后可以直接：

```text
告诉用户：
没有找到这个 Campaign
```

这不一定需要终止 Runtime。

但如果出现：

```text
Provider Authentication Failed
```

可能意味着：

```text
整个 Agent 根本无法继续工作
```

这时应该：

```text
Fatal Termination
```

所以需要区分：

```text
可作为业务事实继续处理的 Error

vs

整个 Runtime 无法继续的 Fatal Error
```

---

# 二十二、Manual Stop：人工停止

Agent 不一定只能自动结束。

例如用户点击：

```text
Stop
Cancel
取消任务
```

或者管理员主动终止某个执行。

Application 应该能够：

```text
停止后续 LLM 调用
停止后续 Tool 调用
```

这就是：

```text
Manual Stop
```

---

# 二十三、为什么 Manual Stop 很重要？

因为某些 Agent 任务可能比较长。

例如：

```text
Research Agent
Coding Agent
Browser Agent
Workflow Agent
```

用户可能发现：

```text
方向错了
任务不需要了
Prompt 写错了
正在消耗太多资源
```

这时候必须允许：

```text
人工中止
```

而不是：

```text
只能等 Agent 自己结束
```

---

# 二十四、Manual Stop 不只是一个按钮

真正工程实现中：

```text
用户点击 Cancel
```

只是入口。

Runtime 还需要有：

```text
Cancellation State
```

例如：

```text
RUNNING
CANCEL_REQUESTED
CANCELLED
COMPLETED
FAILED
```

然后每一轮执行前检查：

```text
是否已经被取消？
```

不过这些状态设计暂时不深入。

这里只需要建立认知：

> **人工停止也是一种 Termination Condition。**

---

# 二十五、Stop Condition 应该放在哪里判断？

最简单可以理解成：

```text
每轮开始前
+
每轮结束后
```

都可能需要判断。

例如：

```java
for (...) {

    checkTimeout();
    checkCancellation();
    checkBudget();

    LlmResponse response = callLlm(...);

    updateUsage();

    if (response.isFinalAnswer()) {
        return response.text();
    }

    if (budgetExceeded()) {
        terminate();
    }

    executeTool(...);
}
```

实际系统可能更复杂。

但核心思想是：

> **Termination Check 是 Runtime 的职责，而不是某一个 Tool 的职责。**

---

# 二十六、推荐的心智模型

可以把 Agent Runtime 想成：

```text
                 ┌──────────────┐
                 │ Termination  │
                 │   Policy     │
                 └──────┬───────┘
                        │
                        ▼
User → LLM → Tool → Observation → LLM → ...
                        │
                        ▼
                 Should Continue?
```

每一轮都要问：

```text
还能继续吗？
```

而不是：

```text
模型还想继续吗？
```

这两个问题差别非常大。

---

# 二十七、“模型想继续”不等于“系统允许继续”

假设模型返回：

```text
Tool Call:
queryMetrics
```

但此时：

```text
turn = 10
MAX_TURNS = 10
```

那么即使模型想继续：

```text
Application 也应该拒绝。
```

同样：

```text
Token Budget 已耗尽
```

也应该停止。

所以：

```text
LLM Decision
```

只是 Runtime 的一个输入。

不是最终裁决。

---

# 二十八、Termination Policy 是一种系统策略

以后代码里可能会出现：

```java
TerminationPolicy
```

它负责判断：

```text
shouldStop?
```

例如：

```java
boolean shouldStop(AgentContext context)
```

里面可能综合：

```text
finalAnswer
maxTurns
timeout
tokenBudget
costBudget
fatalError
cancelled
```

我们现在不需要马上抽象接口。

但应该建立设计认知：

> **“什么时候停”本身就是 Agent Runtime 的一个独立策略问题。**

---

# 二十九、为什么不能把所有停止逻辑写在 Prompt 里？

例如你可能会想：

```text
System Prompt:
如果你已经有足够信息，请停止调用工具。
最多调用 5 次工具。
```

这可以作为：

```text
模型行为提示
```

但不能作为真正的硬限制。

因为 Prompt 只是：

```text
告诉模型应该怎么做
```

不是：

```text
Application 强制执行规则
```

模型可能不遵守。

所以：

```text
“最多 5 轮”
```

如果是安全边界：

必须写在 Java Runtime 中。

---

# 三十、Prompt Rule 和 Runtime Rule 的区别

可以记住：

```text
Prompt Rule
→ Soft Constraint
→ 软约束

Runtime Rule
→ Hard Constraint
→ 硬约束
```

例如：

```text
Prompt:
尽量少调用工具

Runtime:
MAX_TURNS = 8
```

前者：

```text
引导模型
```

后者：

```text
控制系统
```

---

# 三十一、正常结束时应该返回什么？

最理想情况：

```text
Final Answer
```

例如：

```text
TerminationReason = FINAL_ANSWER

Result =
campaign 123 当前为 ACTIVE。
```

建议以后不要只返回 String。

可以逐渐形成：

```text
AgentRunResult
```

概念：

```text
finalAnswer
terminationReason
turns
tokenUsage
duration
```

例如：

```json
{
  "terminationReason": "FINAL_ANSWER",
  "turns": 3,
  "totalTokens": 1520,
  "durationMs": 4200,
  "answer": "..."
}
```

现在只是建立认知，不必马上实现。

---

# 三十二、被强制终止时应该返回什么？

例如：

```text
MAX_TURNS
```

不应该伪装成：

```text
任务成功完成
```

系统应该知道：

```text
任务没有正常完成。
```

例如：

```text
TerminationReason = MAX_TURNS
```

然后根据产品设计：

```text
返回错误
```

或者：

```text
返回部分结果 + 明确说明没有完整完成
```

不能：

```text
默默把最后一个中间结果当成最终答案
```

---

# 三十三、Termination Reason 很重要

建议以后形成：

```text
FINAL_ANSWER
MAX_TURNS
TIMEOUT
TOKEN_BUDGET
COST_BUDGET
FATAL_ERROR
CANCELLED
```

为什么？

因为它方便：

```text
日志
Metrics
Tracing
Evaluation
排错
用户提示
```

例如你发现：

```text
30% 的 Agent Run
都是 MAX_TURNS 结束
```

说明系统可能存在：

```text
Prompt 问题
Tool 设计问题
Loop 问题
模型选择问题
```

---

# 三十四、“结束了”不等于“成功了”

非常重要。

```text
Agent 已终止
```

只代表：

```text
Runtime 不再继续执行
```

并不代表：

```text
任务成功完成
```

例如：

```text
FINAL_ANSWER
→ 可能成功

MAX_TURNS
→ 通常未完成

TIMEOUT
→ 未完成

FATAL_ERROR
→ 失败

CANCELLED
→ 被取消
```

所以以后可以区分：

```text
Termination
vs
Success
```

---

# 三十五、Termination 和 Finish Reason 不是一回事

LLM API 里可能有：

```text
finish_reason
```

例如：

```text
stop
tool_calls
length
```

这属于：

> **一次模型请求为什么停止生成。**

而：

```text
Termination Reason
```

属于：

> **整个 Agent Run 为什么结束。**

完全不是一个层级。

例如：

```text
Turn 1:
finish_reason = tool_calls

Turn 2:
finish_reason = tool_calls

Turn 3:
finish_reason = stop
```

整个 Agent：

```text
TerminationReason = FINAL_ANSWER
```

所以：

```text
LLM finish_reason
≠
Agent termination_reason
```

---

# 三十六、finish_reason=stop 就一定是 Agent Final Answer 吗？

通常：

```text
stop + content
```

可以作为 Final Answer。

但工程上最好不要机械理解成：

```text
只要 stop 就成功
```

因为可能：

```text
content 为空
response 异常
模型拒答
输出格式不符合业务要求
```

所以最终仍然需要：

```text
Application 判断响应是否满足“可作为 Final Answer”的条件。
```

---

# 三十七、finish_reason=length 怎么办？

如果模型因为：

```text
输出 Token 达到上限
```

而停止：

```text
finish_reason = length
```

这可能意味着：

```text
答案被截断
```

那它不应该简单当成：

```text
成功完成
```

可能需要：

```text
报错
重新请求
提示用户
```

具体策略以后再深入。

这里先建立认知：

> **模型停止生成 ≠ Agent 一定正常完成。**

---

# 三十八、Termination Condition 和无限循环是什么关系？

Node 037：

```text
定义“什么时候应该停止”
```

Node 038：

```text
识别“为什么 Agent 一直在重复”
```

例如：

```text
MAX_TURNS = 8
```

已经能防止无限运行。

但是它只能做到：

```text
第 8 轮强制停
```

它不知道：

```text
第 2 轮开始其实就已经陷入循环了
```

Node 038 会进一步学习：

```text
重复 Tool Call
重复参数
重复 Observation
A → B → A → B
```

并尝试更早识别。

所以：

```text
MAX_TURNS
是最后保险丝

Loop Detection
是更智能的提前检测
```

---

# 三十九、为什么不能只靠 Loop Detection，不设 MAX_TURNS？

因为你不可能保证：

```text
所有异常循环都能被检测出来
```

例如模型可能：

```text
每轮参数都稍微变化
```

导致：

```text
重复检测失效
```

所以即使以后实现：

```text
Loop Detection
```

仍然应该保留：

```text
MAX_TURNS
```

这种硬限制。

---

# 四十、多个 Termination Condition 可以同时存在

一个真实 Agent Runtime 往往不是：

```text
只设置一个停止条件
```

而是：

```text
Final Answer
OR
Max Turns
OR
Timeout
OR
Token Budget
OR
Cost Budget
OR
Fatal Error
OR
Cancellation
```

任何一个满足：

```text
Stop
```

---

# 四十一、这些条件有优先级吗？

有时候有。

例如：

```text
用户已经取消
```

通常不需要再：

```text
调用一次模型看看有没有 Final Answer
```

所以：

```text
Cancellation
```

可以优先。

同样：

```text
Fatal Error
```

发生后应该立即停止。

一个简单思路：

```text
1. Cancelled?
2. Fatal Error?
3. Timeout?
4. Budget Exceeded?
5. Max Turns?
6. Final Answer?
7. Continue
```

实际顺序要根据实现决定。

本篇只需要知道：

> **Termination Conditions 不是孤立 if，它们共同组成执行策略。**

---

# 四十二、Termination Condition 应该检查哪些数据？

Runtime 可能需要维护：

```text
turn
startTime
tokenUsage
cost
status
fatalError
cancelRequested
lastResponse
```

这意味着 Agent Loop 已经开始从：

```text
只有 messages
```

逐渐演化成：

```text
Agent Context / Agent State
```

例如：

```java
AgentContext {
    List<Message> messages;
    int turn;
    long startTime;
    TokenUsage usage;
    double cost;
    boolean cancelled;
}
```

我们现在暂时不完整实现。

但你已经可以看到：

> **Agent State 为什么会自然出现。**

---

# 四十三、Termination 其实也是 State Management 的一部分

因为 Application 想判断：

```text
是否应该结束
```

就必须知道：

```text
当前运行了几轮
已经多久
用了多少 Token
是否发生错误
是否收到取消请求
```

这些都是：

```text
State
```

所以以后学 Agent State 时，你会发现它不是凭空出现的。

Agent Loop 一复杂：

```text
状态自然就需要被管理。
```

---

# 四十四、如果 Agent 达到 MAX_TURNS，最后要不要再让模型总结一次？

这是一个很有意思的问题。

一种做法：

```text
达到 MAX_TURNS
→ 立刻停止
```

另一种做法：

```text
不再允许 Tool
→ 最后给模型一次 Final Answer 机会
```

例如：

```text
你已经不能再使用工具。
请基于当前已有信息给出最终回答。
```

这在某些系统里是合理策略。

但注意：

```text
这本身又是一次 LLM Call
```

所以必须提前设计清楚：

```text
这个“最后总结轮”
算不算 MAX_TURNS？
```

不能边运行边临时决定。

本阶段我们先采用最简单规则：

> **达到 MAX_TURNS 就停止，不额外追加隐藏轮次。**

这样最容易理解。

---

# 四十五、如果 Timeout 发生在 Tool 执行过程中怎么办？

例如：

```text
Agent 总 Timeout = 30s

执行 Tool 时：
已经到了 29s

Tool 运行 5s
```

最终：

```text
超过 30s
```

所以生产实现中：

```text
总 Deadline
```

往往应该向下传递。

例如：

```text
Agent 还剩 1 秒
```

就不应该给 Tool：

```text
10 秒 Timeout
```

而应该：

```text
Tool Timeout <= Remaining Agent Time
```

这属于更深入的工程设计。

本篇先建立：

> **总体超时要能够约束内部调用。**

---

# 四十六、Termination Condition 和可靠性

一个没有 Termination Policy 的 Agent：

```text
即使 Demo 能跑
```

也很难称为：

```text
可靠 Runtime
```

因为你无法保证：

```text
它一定会回来
```

对于后端系统来说：

```text
请求能结束
```

本身就是可靠性的基本要求。

---

# 四十七、Termination Condition 和用户体验

用户不希望看到：

```text
一直转圈
```

也不希望：

```text
等一分钟后什么都没说
```

所以强制终止以后：

Application 还应该给出明确结果。

例如：

```text
任务执行时间超过限制，已停止。
```

或者：

```text
Agent 达到最大执行轮数，未能完成任务。
```

比：

```text
500 Internal Server Error
```

更有解释性。

---

# 四十八、Termination Condition 和 Observability

未来我们做日志时：

每次 Agent Run 最好记录：

```text
runId
terminationReason
turns
duration
tokenUsage
toolCalls
finalStatus
```

例如：

```text
runId = abc123
terminationReason = MAX_TURNS
turns = 8
duration = 12.4s
toolCalls = 7
```

这种信息非常有价值。

你可以立刻看出：

```text
这个 Agent 没正常结束。
```

---

# 四十九、Termination Condition 和 Evaluation

以后评估 Agent 时不能只看：

```text
最终答案对不对
```

还可以看：

```text
平均 Turn 数
最大 Turn 数
Timeout 比例
MAX_TURNS 触发比例
Cancelled 比例
平均 Token
平均 Cost
```

如果一个 Agent：

```text
答案偶尔不错
```

但：

```text
20% 请求超时
```

也不能算可靠。

---

# 五十、AI 时代这一节真正需要掌握什么？

你不需要现在自己写一个特别复杂的：

```text
Termination Framework
```

真正重要的是看到 AI 或框架代码时，知道要检查：

```text
有没有最大轮数？
有没有总 Timeout？
有没有预算？
Fatal Error 会不会继续跑？
用户能不能取消？
Termination Reason 有没有记录？
```

这就是工程判断能力。

---

# 五十一、以后看框架的 Agent API，要关注什么？

以后学习：

```text
Spring AI
LangChain4j
OpenAI Agents SDK
LangGraph
```

看到类似：

```text
maxTurns
maxSteps
recursionLimit
timeout
budget
cancel
```

你就不会把它们当作：

```text
框架奇怪配置
```

而会知道：

> **这些东西本质上都在控制 Agent Runtime 的终止边界。**

---

# 五十二、Node 037 推荐做实验吗？

这一节我建议：

```text
理论 + 很轻量本地模拟
```

不需要为了验证 MAX_TURNS：

```text
真的浪费多次模型 Token
```

可以在 Java 本地模拟：

```text
Fake LLM
每轮都返回 tool_call
```

然后观察：

```text
到 MAX_TURNS 后程序停止
```

以及：

```text
Fake Timeout
Fake Fatal Error
```

即可。

不过因为 Node 036 的真实 Agent Loop Demo 还没有做，

更自然的顺序是：

```text
先完成 036-2 AgentLoopDemo
↓
再把 Node 037 的 MAX_TURNS / Timeout
逐渐加入同一个 Demo
```

而不是单独制造一个很大的新项目。

---

# 五十三、如果我们做最小实验，建议验证什么？

至少：

## Case A：Final Answer

```text
Turn 1 → Tool
Turn 2 → Final Answer
```

Expected：

```text
TerminationReason = FINAL_ANSWER
```

---

## Case B：Max Turns

模拟模型每一轮都返回：

```text
queryCampaign
```

设置：

```text
MAX_TURNS = 3
```

Expected：

```text
Turn 1
Turn 2
Turn 3
Stop

TerminationReason = MAX_TURNS
```

不能出现：

```text
Turn 4
```

---

## Case C：Timeout

模拟：

```text
每轮 sleep
```

设置：

```text
Agent Timeout = 1s
```

Expected：

```text
超过 Deadline
→ Stop
```

---

## Case D：Fatal Error

模拟：

```text
LLM API Key Invalid
```

Expected：

```text
立即停止
```

而不是继续下一轮。

---

# 五十四、Node 037 最小代码结构

以后 036-2 的：

```java
runAgent()
```

可能逐渐从：

```java
for (int turn = 1; turn <= MAX_TURNS; turn++) {
    ...
}
```

变成：

```java
for (int turn = 1; turn <= MAX_TURNS; turn++) {

    checkCancelled();
    checkTimeout();
    checkBudget();

    LlmResponse response = callLlm();

    if (response.isFinalAnswer()) {
        return completed(response.text());
    }

    if (response.isFatal()) {
        return failed(FATAL_ERROR);
    }

    executeTool(...);
}

return terminated(MAX_TURNS);
```

这已经开始像一个真正 Runtime 了。

---

# 五十五、但是本篇不要急着过度抽象

现在不要马上创建：

```text
TerminationManager
TerminationPolicyFactory
ExecutionBudgetManager
CancellationRegistry
AgentLifecycleCoordinator
```

这些名字看起来很工程化，

但现在没有必要。

我们需要先理解：

```text
为什么要停
什么时候停
谁来决定停
```

之后再抽象。

---

# 五十六、本篇必须记住的 15 个结论

1. **Agent Loop 不能只有继续逻辑，还必须有停止逻辑。**

2. **Termination Condition 是 Application 定义的 Agent 结束条件。**

3. **Final Answer 是最常见的自然结束条件。**

4. **0 次 Tool Call 也可以直接 Final Answer 并结束。**

5. **不能只依赖模型自己决定什么时候停。**

6. **MAX_TURNS 是最基础的硬保护之一。**

7. **推荐把一次 LLM Decision 定义为一个 Turn。**

8. **Agent Timeout 和单次 HTTP / Tool Timeout 不是一回事。**

9. **Token Budget 与 Context Window 不是一回事。**

10. **Cost Budget 可以限制单次 Agent Run 的费用。**

11. **不可恢复的 Fatal Error 应立即终止，不应继续浪费轮次。**

12. **用户主动 Cancel 也是一种 Termination Condition。**

13. **LLM finish_reason 与 Agent termination_reason 是两个不同层级。**

14. **Agent 结束不代表任务成功完成。**

15. **MAX_TURNS 是最后保险丝，而更智能的循环检测留到 Node 038。**

---

# 五十七、自测

## 问题 1

为什么不能只依赖模型返回 Final Answer 来结束 Agent？

你应该能够回答：

> 因为模型可能持续调用 Tool、理解错误或陷入重复执行。Application 必须有 MAX_TURNS、Timeout、Budget 等硬边界，保证 Runtime 一定能够停止。

---

## 问题 2

Agent Timeout 和 Tool Timeout 有什么区别？

你应该能够回答：

> Tool Timeout 限制某一次 Tool 调用等待多久；Agent Timeout 限制整个 Agent Run 从开始到结束最多运行多久。

---

## 问题 3

为什么 Token Budget 不等于 Context Window？

你应该能够回答：

> Context Window 是单次模型请求能容纳的最大上下文；Token Budget 是一次 Agent Run 总共允许消耗多少 Token。

---

## 问题 4

MAX_TURNS 是不是越大越好？

你应该能够回答：

> 不是。它需要足够完成正常任务，同时又必须限制异常循环的资源消耗。不同 Agent 的合理值不同。

---

## 问题 5

finish_reason=stop 是否等于 Agent 正常完成？

你应该能够回答：

> 不一定。finish_reason 描述单次模型生成为什么结束；Agent Runtime 还需要判断内容是否有效、是否满足任务完成条件。

---

## 问题 6

为什么达到 MAX_TURNS 后不能把最后一个 Tool Result 直接当最终答案？

你应该能够回答：

> Tool Result 只是中间 Observation，不代表用户任务已经完成。强制终止应该明确记录未正常完成，而不是伪装成成功。

---

## 问题 7

Node 037 和 Node 038 的区别是什么？

你应该能够回答：

> Node 037 定义 Agent 什么时候必须结束；Node 038 进一步识别重复 Tool Call、A→B→A→B 等循环模式，尝试在达到 MAX_TURNS 前更早发现异常循环。

---

# 五十八、本篇完成标准

读完以后，你应该可以不看笔记解释：

```text
Termination Condition 是什么？
```

并至少能说出：

```text
Final Answer
MAX_TURNS
Timeout
Token Budget
Cost Budget
Fatal Error
Manual Stop
```

还应该能解释：

```text
为什么停止权不能完全交给 LLM？

为什么 MAX_TURNS 是硬边界？

为什么 Agent Timeout 和 Tool Timeout 不一样？

为什么 termination 不等于 success？

为什么 finish_reason 不等于 termination_reason？
```

如果这些都能理解，

Node 037 的核心认知就建立起来了。

---

# 五十九、本 Node 的停止点

当前只学到：

```text
Agent 为什么必须有终止条件
↓
自然结束和强制结束
↓
Final Answer
Max Turns
Timeout
Budget
Fatal Error
Manual Stop
↓
Application 控制停止
```

暂时不要深入：

```text
重复 Tool Call 检测
循环轨迹 Hash
A → B → A → B 检测
执行图分析
复杂 Deadline 传播
分布式 Cancellation
```

这些不是本篇目标。

---

# 六十、下一步：Node 038

下一节：

```text
Node 038：无限循环
```

我们会进一步研究：

```text
为什么 Agent 会陷入循环？
```

例如：

```text
queryCampaign
 ↓
queryBudget
 ↓
queryCampaign
 ↓
queryBudget
```

或者：

```text
queryCampaign(123)
 ↓
queryCampaign(123)
 ↓
queryCampaign(123)
```

然后设计：

```text
重复调用检测
重复参数检测
执行轨迹检测
MAX_TURNS
执行预算
```

Node 037 解决的是：

> **不管发生什么，我最终都能让它停。**

Node 038 进一步解决的是：

> **我能不能更早发现它已经开始“原地打转”。**

---

# 本篇一句话总结

> **Termination Condition 的本质，是让 Agent Runtime 的“继续执行”始终处于 Application 的边界控制之下：模型可以主动完成任务，但无论模型是否愿意停止，系统都必须能够在达到轮数、时间、预算、错误或取消条件时可靠地结束执行。**

---

## 学习记录

- 理论阅读日期：2026-12-03
- 理论学习状态：已读完
- 本地模拟：按用户决定跳过，未执行 Final Answer、Max Turns、Timeout 与 Fatal Error Case
- 已建立的认知：自然结束与强制结束需要分开，Application 必须通过 Max Turns、Timeout、Budget、Fatal Error 与 Manual Stop 保证运行可终止
- 是否达到完成标准：理论范围完成，Termination Policy 的代码实现与边界测试尚未完成，后续在 Node 042 项目中按需补齐
