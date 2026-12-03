# Node 036：Agent Loop 到底是什么？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：核心理论篇  
> 学习定位：把前面已经学过的 Message、Tool Calling、Dispatcher、Tool Result、权限、Human Approval、幂等性等知识第一次真正串成“循环”，理解一个基础 Agent Runtime 为什么能够连续观察、选择、执行，再观察、再选择，直到给出最终回答。  
> 本篇核心：**Agent Loop 不是“让模型自己一直跑”，而是 Application 反复调用 LLM，并根据模型每一轮返回的结果决定继续执行 Tool 还是结束。**  
> 本篇边界：重点理解最小 Agent Loop 的运行机制、消息演化和职责边界；Termination Condition、无限循环保护、并行 Tool Call、Tool Context、Tool Search 分别留到 Node 037～041 深入。  
> 前置要求：Node 022～035 已完成，已经理解 Tool Definition、参数 Schema、Dispatcher、Tool Result、权限、Human Approval 和幂等性。

---

# 一、为什么 Node 036 是一个转折点？

前面的 Tool Calling 学习已经让我们完成了：

~~~text
用户问题
  ↓
LLM
  ↓
模型决定调用 Tool
  ↓
Application 执行 Tool
  ↓
Tool Result
  ↓
再次调用 LLM
  ↓
最终回答
~~~

在 Node 026 的第一次完整 Tool Call 中，我们实际上已经做过：

~~~text
第一次 LLM Request
        ↓
tool_calls
        ↓
Java 执行 queryCampaign
        ↓
Tool Result
        ↓
第二次 LLM Request
        ↓
Final Answer
~~~

但是那时候程序流程基本还是：

~~~text
我提前知道：
最多就是调用一次 Tool
然后再请求一次模型
~~~

也就是说：

**流程是写死的。**

程序大致相当于：

~~~java
Response first = callModel();

if (first.hasToolCall()) {
    ToolResult result = executeTool(first.toolCall());
    Response second = callModelAgain(result);
    return second.text();
}

return first.text();
~~~

这可以完成一次 Tool Calling。

但是它还不是一个真正意义上的通用 Agent Runtime。

因为现实中的任务可能是：

~~~text
用户：
帮我看看 campaign 123 最近表现怎么样，
如果预算明显偏低，也告诉我现在每天预算多少。
~~~

模型可能需要：

~~~text
先查询 Campaign
        ↓
看到状态
        ↓
再查询 Metrics
        ↓
看到最近表现
        ↓
再查询 Budget
        ↓
综合结果
        ↓
Final Answer
~~~

这时候我们无法提前知道：

~~~text
到底需要 0 次 Tool
还是 1 次
还是 2 次
还是 5 次
~~~

于是程序需要从：

~~~text
固定流程
~~~

升级成：

~~~text
循环驱动流程
~~~

这就是 Agent Loop。

---

# 二、本篇最重要的一句话

> **Agent Loop = Application 持续把当前 Context 交给 LLM，让模型决定下一步；如果模型要求调用 Tool，Application 执行并把结果加入 Context，再继续下一轮；如果模型给出最终回答，则结束循环。**

注意这里的主语。

不是：

> LLM 自己在后台一直运行。

而是：

> Application 一轮一轮调用 LLM。

这是理解 Agent 的关键。

---

# 三、先看最小 Agent Loop

最小结构可以写成：

~~~java
while (true) {

    LlmResponse response = callLlm(messages);

    if (response.hasToolCall()) {

        ToolCall toolCall = response.toolCall();

        ToolResult result = executeTool(toolCall);

        messages.add(response.assistantMessage());
        messages.add(result.toToolMessage());

        continue;
    }

    return response.text();
}
~~~

把它翻译成人话：

~~~text
1. 把当前消息发给模型
2. 看模型想干什么

如果模型说：
“我要调用工具”

那么：
3. Application 执行工具
4. 把模型的 Tool Call 和 Tool Result 都放回消息历史
5. 再问模型下一步怎么办

如果模型说：
“我已经可以回答了”

那么：
6. 返回最终回答
7. Loop 结束
~~~

这就是一个最小 Agent。

---

# 四、Agent Loop 到底“循环”的是什么？

很多人第一次看到 Agent Loop，会以为循环的是 Tool。

其实不是。

真正循环的是：

~~~text
LLM Decision
      ↓
Application Action
      ↓
Observation
      ↓
LLM Decision
~~~

也可以理解成：

~~~text
Think / Decide
      ↓
Act
      ↓
Observe
      ↓
Think / Decide
~~~

在我们的工程实现里：

~~~text
Think / Decide
≈ LLM Response

Act
≈ Tool Execution

Observe
≈ Tool Result 被加入 messages
~~~

所以 Agent Loop 的本质是：

> **决策 → 执行 → 观察 → 再决策。**

---

# 五、为什么 Tool Result 必须重新交给模型？

假设模型第一次说：

~~~text
调用：
queryCampaign(campaignId=123)
~~~

Application 执行后得到：

~~~json
{
  "campaignId": 123,
  "status": "ACTIVE"
}
~~~

这个结果只有 Java Application 知道。

模型并不知道。

如果程序执行 Tool 后直接结束：

~~~text
LLM
 ↓
Tool
 ↓
结束
~~~

那么模型永远没有机会：

~~~text
看到 Tool Result
理解 Tool Result
基于 Tool Result 决定下一步
生成最终回答
~~~

所以必须：

~~~text
Tool Result
    ↓
加入 messages
    ↓
再次调用 LLM
~~~

模型下一轮看到：

~~~text
用户最初问了什么
+
自己刚才请求了什么 Tool
+
Tool 实际返回了什么
~~~

然后才能继续。

---

# 六、Agent Loop 的“状态”首先就是 messages

我们现在先不要急着引入复杂的 Agent State。

对于最小 Agent Loop 来说，最重要的状态其实就是：

~~~text
messages
~~~

例如一开始：

~~~text
[
  user:
  "campaign 123 当前状态怎么样？"
]
~~~

第一轮模型返回 Tool Call：

~~~text
[
  user:
  "campaign 123 当前状态怎么样？",

  assistant:
  tool_call queryCampaign
]
~~~

Application 执行以后：

~~~text
[
  user:
  "campaign 123 当前状态怎么样？",

  assistant:
  tool_call queryCampaign,

  tool:
  "campaignId=123, status=ACTIVE"
]
~~~

然后第二轮继续调用模型。

最终：

~~~text
[
  user,
  assistant(tool_call),
  tool(result),
  assistant(final_answer)
]
~~~

所以：

> **Agent Loop 并不是每一轮都重新开始。**

它依赖之前所有必要消息形成连续 Context。

---

# 七、为什么 assistant 的 Tool Call 也必须保留？

一个非常容易犯的错误是：

~~~text
模型返回 Tool Call
        ↓
Java 执行
        ↓
只把 Tool Result 加入 messages
~~~

而把模型原来的 assistant Tool Call 丢掉。

这通常是不完整的。

正确的逻辑关系应该是：

~~~text
assistant：
“我要执行 queryCampaign，
tool_call_id = abc123”

        ↓

tool：
“这是 abc123 对应的执行结果”
~~~

也就是说：

~~~text
Tool Result
~~~

是在回答：

~~~text
某一个具体 assistant Tool Call
~~~

因此 messages 中通常需要保留：

~~~text
assistant tool_calls
+
tool result
~~~

形成完整协议链路。

---

# 八、tool_call_id 在 Loop 中解决什么问题？

假设模型返回：

~~~text
Tool Call A
id = call_001
name = queryCampaign
~~~

执行结果需要明确告诉模型：

~~~text
这个 Tool Result
属于 call_001
~~~

所以 Tool Message 通常会带：

~~~text
tool_call_id = call_001
~~~

它解决的是：

> **协议层关联。**

也就是：

~~~text
哪个 Tool Result
对应哪个 Tool Call
~~~

注意：

Node 035 已经学过：

> Tool Call ID 不等于业务幂等 ID。

两者不要混淆。

~~~text
tool_call_id
→ 协议层
→ 关联一次模型 Tool Call

idempotencyKey
→ 业务层
→ 识别一次真实业务动作
~~~

---

# 九、一次 Loop Iteration 到底包含什么？

可以把 Agent Loop 的每一轮看成：

~~~text
Iteration N
│
├── 1. 构造当前 Request
│
├── 2. 调用 LLM
│
├── 3. 解析 LLM Response
│
└── 4. 根据结果分支
      │
      ├── Final Answer
      │      ↓
      │    Stop
      │
      └── Tool Call
             ↓
           Execute
             ↓
           Append Result
             ↓
           Next Iteration
~~~

因此一轮 Loop 的重点不是：

~~~text
调用一次 Tool
~~~

而是：

~~~text
调用一次 LLM
并处理这次 LLM 做出的决策
~~~

---

# 十、Agent Loop 中真正的“决策者”是谁？

在我们的最小 Agent 中：

~~~text
下一步语义决策
→ LLM

能不能执行
→ Application

真正执行
→ Tool / Application

什么时候强制结束
→ Application
~~~

所以不能简单说：

> 模型控制 Agent。

更准确地说：

> **模型提出下一步动作，Application 决定这个动作是否允许以及如何执行。**

例如模型请求：

~~~text
updateCampaignBudget
{
  "campaignId": 123,
  "newBudget": 5000
}
~~~

Application 仍然需要检查：

~~~text
参数是否合法？
当前用户是否有权限？
是否跨 tenant？
是否需要 Human Approval？
是否满足幂等要求？
Tool 当前是否可用？
~~~

模型提出 Tool Call：

不等于：

Tool 一定执行。

---

# 十一、Agent Loop 不会替代前面的安全护栏

Node 029～035 学的东西并不是 Agent Loop 之前的“附加知识”。

它们其实都是 Loop Runtime 中真正要经过的步骤。

未来一个比较合理的 Tool 执行链路会变成：

~~~text
LLM Tool Call
      ↓
Schema / Runtime Validation
      ↓
Business Validation
      ↓
Permission Check
      ↓
Human Approval
      ↓
Idempotency Check
      ↓
Tool Execution
      ↓
Tool Result Normalization
      ↓
messages
      ↓
下一轮 LLM
~~~

所以 Agent Loop 本身很简单。

真正困难的是：

> **循环中的每一步能不能可靠执行。**

---

# 十二、为什么 Agent Loop 会放大前面的所有问题？

没有 Loop 时：

~~~text
模型调用错一次
→ 出错一次
~~~

有 Loop 后：

~~~text
模型调用错一次
      ↓
错误结果进入下一轮
      ↓
模型继续决策
      ↓
可能继续调用更多 Tool
      ↓
错误传播
~~~

同理：

如果权限设计错：

~~~text
Loop 可以连续执行多个越权操作
~~~

如果 Write Tool 没有幂等：

~~~text
Loop 可以重复产生副作用
~~~

如果错误结果设计不好：

~~~text
模型可能误判错误并继续错误行动
~~~

所以：

> **Agent Loop 会把单次调用问题放大成连续执行问题。**

这也是为什么我们没有在 Node 026 后立刻开始 Loop。

---

# 十三、为什么前面要先学 029～035？

现在回头看路线就很清楚了。

我们先学习：

~~~text
029 参数校验
030 Tool Error
031 Tool Result
032 Read / Write
033 权限
034 Human Approval
035 幂等性
~~~

再进入：

~~~text
036 Agent Loop
~~~

原因就是：

如果先让模型开始连续执行，再学习这些护栏，很容易形成错误认知：

~~~text
LLM 想调用什么
Java 就执行什么
~~~

真正应该建立的认知是：

~~~text
LLM
负责提议动作

Application
负责控制动作
~~~

---

# 十四、一个完整但仍然最小的例子

假设有两个 Tools：

~~~text
queryCampaign
queryBudget
~~~

用户说：

~~~text
campaign 123 现在是不是 ACTIVE？
顺便告诉我每天预算。
~~~

初始：

~~~text
messages

[0] user
campaign 123 现在是不是 ACTIVE？
顺便告诉我每天预算。
~~~

## 第一轮

Application：

~~~text
callLLM(messages)
~~~

模型返回：

~~~text
tool_call:
queryCampaign
{
  "campaignId": 123
}
~~~

Application：

~~~text
执行 queryCampaign
~~~

Tool Result：

~~~json
{
  "campaignId": 123,
  "status": "ACTIVE"
}
~~~

messages 变成：

~~~text
user
↓
assistant(queryCampaign)
↓
tool(status=ACTIVE)
~~~

继续 Loop。

---

# 十五、第二轮

再次：

~~~text
callLLM(messages)
~~~

模型已经知道：

~~~text
campaign 123 = ACTIVE
~~~

但是用户还问了：

~~~text
每天预算
~~~

所以模型可能返回：

~~~text
tool_call:
queryBudget
{
  "campaignId": 123
}
~~~

Application 执行：

~~~json
{
  "campaignId": 123,
  "dailyBudget": 100
}
~~~

messages：

~~~text
user
↓
assistant(queryCampaign)
↓
tool(status=ACTIVE)
↓
assistant(queryBudget)
↓
tool(dailyBudget=100)
~~~

继续 Loop。

---

# 十六、第三轮

再次调用 LLM。

这次模型发现：

~~~text
需要的信息已经齐了
~~~

返回：

~~~text
campaign 123 当前状态为 ACTIVE，
每日预算为 100。
~~~

没有 Tool Call。

于是：

~~~text
Loop 结束
~~~

这就是：

> **多步 Agent。**

---

# 十七、为什么这和 Workflow 不一样？

Workflow 通常是：

~~~text
Step A
 ↓
Step B
 ↓
Step C
~~~

步骤关系主要由代码提前定义。

Agent Loop 则是：

~~~text
LLM
 ↓
这次选什么？
 ↓
执行
 ↓
再看结果
 ↓
LLM
 ↓
下一步选什么？
~~~

流程不是完全提前写死。

例如同一个 Agent：

用户 A：

~~~text
Java ArrayList 和 LinkedList 有什么区别？
~~~

可能：

~~~text
0 次 Tool
直接回答
~~~

用户 B：

~~~text
campaign 123 状态是什么？
~~~

可能：

~~~text
1 次 Tool
~~~

用户 C：

~~~text
分析 campaign 123 的状态、预算和表现
~~~

可能：

~~~text
3 次 Tool
~~~

所以 Agent Loop 提供的是：

> **动态决策能力。**

---

# 十八、但 Agent 也不是完全自由的

动态决策不代表：

~~~text
想干什么就干什么
~~~

Application 仍然提前定义：

~~~text
有哪些 Tools
每个 Tool 的参数是什么
什么权限可以使用
哪些操作要审批
最多允许执行多久
什么时候必须停止
~~~

所以 Agent 更像：

~~~text
有限规则空间里的动态决策系统
~~~

而不是：

~~~text
无限自由行动的 AI
~~~

---

# 十九、Agent Loop 最小职责分层

以后代码不要把所有逻辑都塞进一个 while。

可以先形成这个认知：

~~~text
AgentLoop
│
├── LlmClient
│     └── 调用模型
│
├── ResponseParser
│     └── 判断 Final Answer / Tool Call
│
├── ToolDispatcher
│     └── 根据 Tool Name 找具体 Tool
│
├── ToolExecutor
│     └── 校验 / 权限 / Approval / 执行
│
└── MessageHistory
      └── 保存本轮 Context
~~~

现在不需要立刻做复杂抽象。

但要知道：

> Loop 是调度层，不应该自己承担所有业务逻辑。

---

# 二十、Agent Loop 自己最核心的职责

最小 Loop 只需要负责：

~~~text
1. 保存当前消息
2. 调用模型
3. 判断模型结果
4. 如果是 Tool Call：
   执行 Tool
   保存 Tool Result
   继续
5. 如果是 Final Answer：
   返回
~~~

它本身不应该：

~~~text
直接操作数据库
直接写广告业务规则
直接判断用户权限细节
直接实现所有 Tool
~~~

否则 Loop 会变成巨型 God Class。

---

# 二十一、模型返回结果可以先抽象成两类

为了理解最小 Loop，我们现在可以把 LLM Response 简化成：

~~~text
A. Final Answer

B. Tool Call
~~~

伪代码：

~~~java
if (response.hasToolCall()) {
    ...
} else {
    return response.getText();
}
~~~

真实 Provider 可能还会有：

~~~text
finish_reason
content
tool_calls
refusal
error
usage
reasoning
...
~~~

但这些暂时不改变 Agent Loop 的核心思想。

---

# 二十二、Direct Answer Path 仍然非常重要

Agent 不代表：

~~~text
每个问题都必须调用 Tool
~~~

例如：

~~~text
用户：
HashMap 和 ConcurrentHashMap 有什么区别？
~~~

如果这个问题不需要业务数据：

~~~text
LLM
 ↓
Final Answer
 ↓
Stop
~~~

这也是 Agent Loop 的正常路径。

也就是：

~~~text
Loop 只执行一轮
~~~

因此：

> **0 次 Tool Call 也是合法的 Agent 执行。**

---

# 二十三、一次 Tool Call 也是 Loop

例如：

~~~text
用户
 ↓
LLM
 ↓
queryCampaign
 ↓
Tool Result
 ↓
LLM
 ↓
Final Answer
~~~

这里：

~~~text
LLM 被调用两次
Tool 被调用一次
~~~

从 Agent Loop 角度：

~~~text
Iteration 1
→ Tool Call

Iteration 2
→ Final Answer
~~~

所以不要把：

~~~text
Loop 次数
~~~

和：

~~~text
Tool 次数
~~~

混为一谈。

---

# 二十四、多 Tool 不等于并行 Tool

Node 027 已经学过多个 Tools：

~~~text
queryCampaign
queryBudget
~~~

这里说的是：

> 模型有多个 Tool 可以选择。

Agent Loop 中：

~~~text
第一轮选 queryCampaign
第二轮选 queryBudget
~~~

仍然可以是串行。

并行 Tool Call 是另一个问题：

~~~text
一次模型响应
同时请求多个 Tool
~~~

这会留到 Node 039。

本篇不要提前把复杂度拉高。

---

# 二十五、Loop 中每次调用模型时发送什么？

最简单的理解是：

~~~text
当前完整 messages
+
当前 Tools Definition
~~~

例如：

~~~text
Request 1

messages:
[user]

tools:
[queryCampaign, queryBudget]
~~~

第二轮：

~~~text
Request 2

messages:
[
  user,
  assistant(tool_call),
  tool(result)
]

tools:
[queryCampaign, queryBudget]
~~~

第三轮：

~~~text
Request 3

messages:
[
  user,
  assistant(tool_call),
  tool(result),
  assistant(tool_call),
  tool(result)
]

tools:
[queryCampaign, queryBudget]
~~~

模型每一轮都基于当前 Context 决策。

---

# 二十六、为什么 messages 会越来越大？

每执行一轮：

~~~text
assistant Tool Call
+
Tool Result
~~~

都会加入 Context。

因此：

~~~text
Loop 越长
messages 越长
Token 越多
成本越高
延迟越高
~~~

这也是为什么未来生产级 Agent 不能：

~~~text
无限循环
+
无限保留所有信息
~~~

但这部分暂时只建立认知。

Termination、Budget 和 Context 管理后面继续学。

---

# 二十七、Tool Result 为什么应该 Relevant / Minimal / Structured / Safe？

Node 031 已经学过：

~~~text
Tool Result
应该尽量：
Relevant
Minimal
Structured
Safe
~~~

现在终于能看到原因。

因为每个 Tool Result 都会：

~~~text
进入 messages
 ↓
占用 Context
 ↓
影响下一轮模型决策
~~~

如果 Tool Result 是：

~~~text
几十 KB 原始数据库对象
+
大量无关字段
+
内部敏感信息
~~~

那么 Loop 每执行一次：

~~~text
Context Noise 增加
Token 增加
安全风险增加
~~~

所以 Tool Result 设计本质上就是：

> **在给 Agent 提供下一步 Observation。**

---

# 二十八、Tool Error 也属于 Observation

例如：

~~~text
queryCampaign(123)
~~~

执行失败：

~~~json
{
  "success": false,
  "errorCode": "TIMEOUT",
  "retryable": true,
  "message": "campaign service temporarily unavailable"
}
~~~

这个结果也可以进入下一轮。

模型可能：

~~~text
向用户解释暂时无法查询
~~~

或者未来在明确策略允许的情况下：

~~~text
采取其他动作
~~~

所以 Tool Error 不是：

~~~text
Loop 之外的异常
~~~

它有时也是：

> **Agent 能够观察到的一种执行结果。**

当然：

Application 自己的致命异常

和：

可安全暴露给模型的 Tool Error

仍然应该区分。

---

# 二十九、Agent Loop 与 Retry 不是一回事

非常容易混淆：

~~~text
Agent Loop
vs
Retry
~~~

Agent Loop 是：

~~~text
模型根据新 Observation
做新的语义决策
~~~

Retry 是：

~~~text
同一个失败操作
按照策略重新执行
~~~

例如：

~~~text
queryCampaign
 ↓
TIMEOUT
 ↓
重试 queryCampaign
~~~

可能属于 Retry。

而：

~~~text
queryCampaign
 ↓
ACTIVE
 ↓
模型决定 queryBudget
~~~

属于 Agent Loop。

两者不能混为一个概念。

---

# 三十、Agent Loop 与多轮对话也不是一回事

Node 009 学过 Message History。

多轮对话：

~~~text
User
Assistant
User
Assistant
~~~

Agent Loop：

~~~text
User
Assistant(tool_call)
Tool
Assistant(tool_call)
Tool
Assistant(final)
~~~

区别是：

多轮对话通常由：

~~~text
用户主动进入下一轮
~~~

Agent Loop 的中间轮次可以由：

~~~text
Application 自动推进
~~~

用户只发了一条消息。

Agent 内部可能调用模型多次。

---

# 三十一、一个请求，可能包含很多“内部轮次”

例如用户只发送：

~~~text
帮我分析 campaign 123。
~~~

后台可能发生：

~~~text
LLM #1
 ↓
queryCampaign
 ↓
LLM #2
 ↓
queryMetrics
 ↓
LLM #3
 ↓
queryBudget
 ↓
LLM #4
 ↓
Final Answer
~~~

对用户来说：

~~~text
一次请求
~~~

对 Agent Runtime 来说：

~~~text
4 次模型调用
3 次 Tool 执行
~~~

这是理解 Agent 延迟和成本的重要基础。

---

# 三十二、为什么 Agent 常常比普通 Chat 更慢？

普通 Chat：

~~~text
User
 ↓
LLM
 ↓
Answer
~~~

可能只需要：

~~~text
1 次模型调用
~~~

Agent：

~~~text
LLM
 ↓
Tool
 ↓
LLM
 ↓
Tool
 ↓
LLM
 ↓
Answer
~~~

可能需要：

~~~text
多次模型请求
+
多次外部 I/O
~~~

因此延迟来自：

~~~text
模型延迟
+
数据库延迟
+
HTTP Tool 延迟
+
多轮累计
~~~

以后做生产 Agent 时：

Latency

会非常重要。

---

# 三十三、Loop Runtime 为什么必须由 Application 控制？

假设模型说：

~~~text
请继续调用自己
直到任务完成
~~~

如果 Application 真的没有任何边界：

~~~text
while (true)
~~~

就可能：

~~~text
无限模型调用
无限 Token
无限费用
无限 Tool 执行
~~~

所以虽然本篇先用最小 while 理解机制，

真正工程实现一定是：

~~~text
Application-owned Loop
~~~

而不是：

~~~text
LLM-owned Loop
~~~

模型决定：

~~~text
下一步建议动作
~~~

Application 决定：

~~~text
循环是否还能继续
~~~

Node 037 会专门学习停止条件。

---

# 三十四、最小 Loop 为什么仍然会写 MAX_TURNS？

即使 Termination Condition 是 Node 037，

我们在真正实验里通常也不会写：

~~~java
while (true)
~~~

而会保留一个最简单的防护：

~~~java
while (turn < MAX_TURNS)
~~~

原因不是提前学完 Node 037。

只是因为：

> **任何真实调用模型的循环，都不应该无边界运行。**

本篇实验只把 MAX_TURNS 当成最低限度护栏。

至于：

~~~text
为什么结束？
有哪些结束条件？
优先级如何？
Timeout 怎么算？
Token Budget 怎么算？
~~~

留到下一 Node。

---

# 三十五、一个更合理的最小伪代码

~~~java
List<Message> messages = new ArrayList<>();

messages.add(
    Message.user(userInput)
);

for (int turn = 1; turn <= MAX_TURNS; turn++) {

    LlmResponse response =
        llmClient.chat(messages, tools);

    if (response.hasToolCalls()) {

        AssistantMessage assistant =
            response.toAssistantMessage();

        messages.add(assistant);

        ToolCall call =
            response.firstToolCall();

        ToolExecutionResult result =
            toolExecutor.execute(call);

        messages.add(
            ToolMessage.from(
                call.id(),
                result
            )
        );

        continue;
    }

    return response.text();
}

throw new IllegalStateException(
    "Agent exceeded max turns"
);
~~~

现在先观察结构，不要急着抄代码。

真正重要的是：

~~~text
messages 是持续演化的

LLM 每一轮都重新决策

Tool Result 会成为下一轮 Context

Application 控制循环
~~~

---

# 三十六、这里为什么先只处理一个 Tool Call？

真实模型可能一次返回多个 Tool Calls。

但本篇实验可以先保持：

~~~text
一次 Response
最多处理一个 Tool Call
~~~

原因：

我们现在要验证的是：

> **Agent Loop 本身是否成立。**

如果第一版同时加入：

~~~text
多 Tool Call
并行执行
并发异常
结果顺序
部分成功
~~~

会掩盖 Loop 的核心。

Node 039 会专门处理并行 Tool Call。

---

# 三十七、Agent Loop Demo 最适合复用哪些已有代码？

我们不应该完全重写一套新项目。

最适合复用：

~~~text
MultipleToolsDemo
+
FullToolCallDemo
~~~

已经有：

~~~text
Qwen API 调用
Tool Definitions
Tool Call 解析
queryCampaign
queryBudget
Dispatcher
Tool Result
第二次 Request
~~~

Node 036 的核心改造应该是：

从：

~~~text
firstRequest
secondRequest
~~~

改成：

~~~text
loop
~~~

也就是把：

~~~text
“第几次请求”
~~~

从代码结构中删除。

改成：

~~~text
“只要模型还要 Tool，就继续”
~~~

---

# 三十八、实验代码建议新建 AgentLoopDemo

建议文件：

~~~text
projects/agent-learning-lab/
src/main/java/com/avexvertex/agent/
AgentLoopDemo.java
~~~

第一版不要急着抽象：

~~~text
AgentRuntime
ToolRegistry
ExecutionContext
LifecycleManager
~~~

这些名称很高级，

但现在最重要的是：

> **把循环看懂。**

所以一开始完全可以：

~~~text
一个 Demo
+
几个清晰方法
~~~

例如：

~~~java
main()

runAgent()

callModel()

parseResponse()

executeTool()

buildToolMessage()
~~~

够用了。

---

# 三十九、AgentLoopDemo 第一版建议保留哪些 Tools？

建议：

~~~text
queryCampaign
queryBudget
~~~

原因：

这两个 Tool 我们已经真实验证过。

这样 Node 036 的新变量只有：

~~~text
Loop
~~~

而不是同时引入：

~~~text
新业务
新 Tool
新 Schema
新 Provider
新框架
~~~

这是很重要的实验设计原则。

---

# 四十、第一版实验应该验证什么？

建议至少验证三种路径。

## Case A：0 次 Tool

用户：

~~~text
ArrayList 和 LinkedList 有什么区别？
~~~

Expected：

~~~text
第一轮 LLM
↓
直接 Final Answer
↓
0 次 Tool
↓
Loop 结束
~~~

验证：

> Direct Answer Path。

---

# 四十一、Case B：1 次 Tool

用户：

~~~text
campaign 123 当前状态是什么？
~~~

Expected：

~~~text
LLM #1
↓
queryCampaign
↓
Tool Result
↓
LLM #2
↓
Final Answer
~~~

验证：

> 以前 Node 026 的单 Tool 闭环，现在通过 Loop 自动完成。

---

# 四十二、Case C：连续多个 Tool

用户 Prompt 要设计成明确需要：

~~~text
Campaign 状态
+
预算
~~~

例如：

~~~text
请告诉我 campaign 123 当前状态和每日预算。
~~~

理想过程：

~~~text
LLM #1
↓
queryCampaign

LLM #2
↓
queryBudget

LLM #3
↓
Final Answer
~~~

但这里要注意：

模型也可能：

~~~text
一次 Response 返回多个 Tool Calls
~~~

如果 Provider 这样做，

第一版 Demo 可以：

~~~text
记录真实结果
不要伪造串行成功
~~~

然后根据真实返回决定：

~~~text
是否调整 Prompt
或者把并行情况留到 Node 039
~~~

不能为了得到预期实验现象篡改记录。

---

# 四十三、实验最重要的观察项

不要只看最终回答。

至少打印：

~~~text
Turn
finish_reason
content
tool_calls
tool name
arguments
tool_call_id
tool result
messages role sequence
prompt_tokens
completion_tokens
total_tokens
~~~

例如：

~~~text
=== TURN 1 ===
Roles: [user]
finish_reason=tool_calls
Tool=queryCampaign
Arguments={"campaignId":123}

=== TOOL RESULT ===
campaignId=123,status=ACTIVE

=== TURN 2 ===
Roles: [user,assistant,tool]
finish_reason=tool_calls
Tool=queryBudget

...

=== TURN 3 ===
finish_reason=stop
Final Answer=...
~~~

这样我们是在观察：

> **Agent Runtime。**

而不只是：

> 模型最后答对没答对。

---

# 四十四、为什么 Roles Sequence 特别值得观察？

我们之前已经反复观察 Message History。

Agent Loop 中建议每轮打印：

~~~text
[user]

[user, assistant, tool]

[user, assistant, tool, assistant, tool]
~~~

它能非常直观地证明：

> Context 在每轮累积。

如果你发现第二轮仍然只有：

~~~text
[user]
~~~

那么 Agent 根本没有真正看到之前的 Tool Result。

---

# 四十五、为什么不能只拼一个巨大 Prompt？

理论上可以写：

~~~text
Tool 返回结果是 XXX，
现在继续回答。
~~~

但标准 Tool Calling 协议已经提供：

~~~text
assistant tool_call
tool message
tool_call_id
~~~

所以应该尽量使用：

~~~text
结构化消息协议
~~~

而不是把所有东西重新拼成普通 User Prompt。

这样：

~~~text
语义更明确
角色更明确
关联关系更明确
Provider 更容易正确处理
~~~

---

# 四十六、Loop 中 Tool Definition 每轮还要给吗？

通常：

~~~text
如果模型下一轮仍然允许选择 Tool
~~~

那么每轮请求仍然需要提供可用 Tools。

否则：

第一轮模型知道：

~~~text
queryCampaign
queryBudget
~~~

第二轮如果不再提供 Tools：

模型可能无法继续请求新的 Tool。

所以最小 Agent Loop 通常是：

~~~text
每轮：
messages + tools
↓
LLM
~~~

---

# 四十七、什么时候可以不给 Tools？

例如某些设计中：

~~~text
最后一步只允许生成答案
~~~

Application 可以主动限制：

~~~text
下一轮不再暴露 Tools
~~~

但这已经属于：

~~~text
Agent Control Policy
~~~

本篇暂时不做这种高级控制。

第一版保持：

~~~text
每轮 Tools 一致
~~~

即可。

---

# 四十八、Tool Description 在 Loop 中为什么更重要？

Node 028 已经学过 Tool Description。

单轮选择错 Tool：

~~~text
影响一次请求
~~~

Loop 中选错 Tool：

~~~text
错误 Tool
 ↓
错误 Observation
 ↓
下一轮继续决策
~~~

所以 Tool Name / Description / Schema：

不仅影响：

~~~text
第一次 Tool Selection
~~~

还会影响：

~~~text
整个后续执行轨迹
~~~

这也是为什么 Agent Evaluation 未来要关注：

~~~text
Tool Call Accuracy
~~~

---

# 四十九、Loop 中的 Context Engineering

Node 019 学过 Context Engineering。

现在它开始和 Agent 真正连接起来。

Context 不再只是：

~~~text
System
User
History
~~~

还包括：

~~~text
Assistant Tool Calls
Tool Results
Error Results
可能的业务状态
~~~

因此 Agent Context Engineering 的问题会变成：

~~~text
什么应该保留？
什么应该裁剪？
什么 Tool Result 太大？
什么信息必须始终存在？
哪些旧结果已经不重要？
~~~

以后 Memory / State / Workflow 阶段会继续深入。

---

# 五十、Agent Loop 是 Agent 的核心，但不是 Agent 的全部

一个 Agent 系统可能包含：

~~~text
LLM
Tools
Agent Loop
Memory
RAG
State
Workflow
Human Approval
MCP
Evaluation
Tracing
Security
~~~

其中 Agent Loop 解决的是：

> **让模型能够根据执行结果继续做下一步决策。**

它不负责解决所有问题。

例如：

~~~text
知识从哪里来？
→ RAG

长期记忆怎么保存？
→ Memory

流程什么时候必须固定？
→ Workflow

跨系统 Tool 如何标准化？
→ MCP
~~~

所以：

> Agent Loop 是 Runtime 核心之一，但不是整个 Agent Architecture。

---

# 五十一、Agent Loop 和 ReAct 有什么关系？

你以后经常会看到：

~~~text
ReAct
Reason + Act
~~~

它常用来描述一种：

~~~text
推理
↓
行动
↓
观察
↓
再推理
~~~

的 Agent 模式。

我们现在实现的：

~~~text
LLM
↓
Tool Call
↓
Tool Result
↓
LLM
~~~

在思想上和这种循环很接近。

但现在不需要：

~~~text
强迫模型输出显式 Thought
~~~

尤其不要把模型内部推理当作 Application 必须解析的协议。

工程上我们真正依赖的是：

~~~text
Tool Call
Tool Result
Final Answer
~~~

这些稳定、结构化的外部行为。

---

# 五十二、不要把 Chain of Thought 当成 Agent Loop 状态

Agent Loop 真正应该保存和依赖的是：

~~~text
用户消息
Tool Calls
Tool Results
最终输出
必要业务状态
~~~

而不是要求模型：

~~~text
把完整内部思考过程全部写出来
~~~

系统需要的是：

> **可执行决策和可观察结果。**

而不是模型的私有推理文本。

---

# 五十三、一个成熟 Agent Runtime 更像状态机

虽然现在用 while 来学习，

但从更高层看：

~~~text
CALL_LLM
   ↓
PARSE_RESPONSE
   ↓
┌───────────────┐
│               │
TOOL_CALL    FINAL_ANSWER
│               │
EXECUTE         END
│
APPEND_RESULT
│
└────→ CALL_LLM
~~~

这已经有一点：

~~~text
State Machine
~~~

的味道。

后面 Workflow / LangGraph 阶段，

你会看到更显式的：

~~~text
Node
Edge
State
~~~

但现在先把最小 Loop 亲手做出来。

---

# 五十四、为什么自己实现一次 Agent Loop 很重要？

以后 Spring AI、LangChain4j、OpenAI Agents SDK、LangGraph 都会帮你做很多事情。

如果没有自己实现过：

~~~text
while
messages
tool_calls
tool result
next request
~~~

框架里的：

~~~text
Agent
Runner
Tool Executor
State
Graph
Handoff
~~~

会很容易变成黑盒名词。

而自己实现一次以后：

看到框架代码时会知道：

~~~text
哦，
本质上它仍然是在维护状态，
调用模型，
解析动作，
执行工具，
把结果放回上下文，
然后继续。
~~~

这就是我们现在不急着上框架的原因。

---

# 五十五、AI 时代这一节真正要亲手掌握什么？

不要求你以后每个 Agent 项目都手写 while。

真正需要掌握的是：

~~~text
1. 为什么要 Loop

2. 每轮输入是什么

3. 每轮输出是什么

4. Tool Call 如何转成真实执行

5. Tool Result 如何回到 Context

6. 为什么 assistant Tool Call 不能丢

7. tool_call_id 如何关联结果

8. 为什么 Application 控制执行

9. 为什么 Loop 必须有边界

10. 为什么多轮会增加 Token、延迟和风险
~~~

如果这些理解了，

以后让 Codex 或框架生成 Agent Runtime：

你才有能力判断：

~~~text
它写得对不对。
~~~

---

# 五十六、以后看 AI 生成的 Agent Loop，要检查什么？

至少检查：

~~~text
是否保存 assistant tool_calls？

Tool Result 是否携带正确 tool_call_id？

第二轮是否使用更新后的 messages？

是否继续提供 Tools？

Tool 参数是否重新做 Runtime Validation？

权限是否来自可信 Application Context？

Write Tool 是否经过 Approval / Idempotency？

错误是否被安全归一化？

是否存在无边界 while(true)？

是否可能在错误情况下持续调用模型？
~~~

如果这些都不知道，

即使代码能跑，

也不能说明 Agent Runtime 是可靠的。

---

# 五十七、本篇暂时不深入什么？

以下内容全部重要，

但不要在 Node 036 一次学完。

## Node 037

~~~text
Termination Condition
~~~

学习：

~~~text
Final Answer
Max Turn
Timeout
Token Budget
Fatal Error
Manual Stop
~~~

---

# 五十八、Node 038

~~~text
无限循环
~~~

例如：

~~~text
Tool A
↓
Tool B
↓
Tool A
↓
Tool B
~~~

以及：

~~~text
重复 Tool Call 检测
执行预算
~~~

---

# 五十九、Node 039

~~~text
并行 Tool Call
~~~

例如：

~~~text
一次 Response
同时：
queryGoogleAds
queryMetaAds
queryTikTokAds
~~~

---

# 六十、Node 040

~~~text
Tool Context
~~~

例如：

~~~text
userId
tenantId
traceId
permissions
sessionId
~~~

这些不能简单来自模型参数。

---

# 六十一、Node 041

~~~text
Tool Search
~~~

当 Tool 从：

~~~text
2 个
~~~

增长到：

~~~text
300 个
~~~

不能再简单全部塞进 Context。

---

# 六十二、本 Node 推荐拆成两篇

Node 036 很核心，

建议：

~~~text
036-1
Agent Loop 到底是什么？
→ 当前理论篇

036-2
实验：使用 Java 实现 Agent Loop
→ 下一篇
~~~

036-2 再真正：

~~~text
新增 AgentLoopDemo
复用 qwen3.8-max
复用 queryCampaign / queryBudget
跑真实 API
观察 0 / 1 / 多 Tool 路径
记录每轮 messages 和 Token
~~~

这样理论和实验边界更清楚。

---

# 六十三、本篇必须记住的 15 个结论

1. **Agent Loop 是 Application 驱动的循环，不是模型自己无限运行。**

2. **Loop 的核心是 Decision → Action → Observation → Decision。**

3. **每一轮通常对应一次新的 LLM 调用。**

4. **0 次 Tool Call 也是合法 Agent 路径。**

5. **一次 Tool Call 通常至少需要两次 LLM 调用。**

6. **连续多个 Tool 可以通过多轮 Loop 串起来。**

7. **messages 是最小 Agent Loop 最重要的运行状态。**

8. **assistant 的 Tool Call 和 Tool Result 都应该进入后续 Context。**

9. **tool_call_id 用于关联协议层 Tool Call 和 Tool Result。**

10. **Tool Call ID 不等于业务幂等 ID。**

11. **LLM 负责提出动作，Application 负责验证、授权和执行。**

12. **参数校验、权限、Approval、幂等性不会因为有 Loop 就消失，反而更重要。**

13. **Loop 越长，Token、延迟、成本和错误传播风险越高。**

14. **Agent Loop 与 Retry、多轮对话、Workflow 都不是同一个概念。**

15. **自己实现一次最小 Agent Loop，是以后理解 Spring AI、LangChain4j、Agents SDK 和 LangGraph 的重要基础。**

---

# 六十四、自测

## 问题 1

为什么执行完 Tool 后不能直接结束？

你应该能够回答：

> 因为 Tool Result 只是 Application 获得了新信息，模型还没有看到这个结果。需要把 Tool Result 加入 Context，再次调用模型，模型才能基于新的 Observation 决定下一步或生成最终回答。

---

## 问题 2

Agent Loop 中真正控制 while 是否继续的是谁？

你应该能够回答：

> Application。模型只能返回 Tool Call 或 Final Answer 等决策信号，Application 决定是否允许执行，以及循环是否继续。

---

## 问题 3

为什么 assistant Tool Call 也要放回 messages？

你应该能够回答：

> 因为 Tool Result 是对某一个具体 Tool Call 的响应，协议需要保留调用和结果的完整关联关系，通常通过 tool_call_id 对应。

---

## 问题 4

Agent Loop 和 Retry 有什么区别？

你应该能够回答：

> Agent Loop 是模型基于新结果进行新的语义决策；Retry 是对同一个失败动作按照策略重新尝试。

---

## 问题 5

为什么 Agent Loop 会放大安全问题？

你应该能够回答：

> 因为一次错误动作或错误结果会进入下一轮 Context，模型可能继续在错误基础上做更多动作，所以权限、参数校验、Approval、幂等性等护栏比单次 Tool Call 更重要。

---

## 问题 6

为什么 0 次 Tool 也是 Agent Loop 的合法结果？

你应该能够回答：

> 因为模型可能在第一轮就拥有足够信息直接生成 Final Answer，此时 Loop 只执行一轮后结束。

---

## 问题 7

为什么不能认为模型返回 Tool Call 就一定执行？

你应该能够回答：

> Tool Call 只是模型提出的动作请求。Application 仍需进行参数校验、业务校验、权限、Approval、幂等性等控制。

---

# 六十五、本篇完成标准

读完以后，你应该可以不看笔记解释：

~~~text
Agent Loop 到底是什么？
~~~

并能够画出：

~~~text
User
 ↓
LLM
 ↓
Tool Call?
 ├── No → Final Answer → End
 │
 └── Yes
      ↓
   Application
      ↓
   Execute Tool
      ↓
   Tool Result
      ↓
   messages
      ↓
      LLM
~~~

同时能够解释：

~~~text
为什么 messages 会变化？

为什么 Tool Result 必须回传？

为什么 Application 才是真正的执行控制者？

为什么 Loop 不能无边界？

为什么我们前面先学权限、Approval、幂等性？
~~~

做到这些，

本篇理论部分就足够了。

---

# 六十六、本 Node 的停止点

当前先停在：

~~~text
理解 Agent Loop 的运行机制
↓
看懂最小伪代码
↓
理解 messages 演化
↓
理解 LLM / Application / Tool 职责
↓
准备真实 Java 实验
~~~

暂时不要展开：

~~~text
完整 Termination Policy
无限循环检测算法
并行 Tool Calls
复杂 Runtime 抽象
框架 Agent
LangGraph
Spring AI Agent
~~~

这些后面会逐步学习。

---

# 六十七、下一步：036-2

下一篇：

~~~text
036-2 - 实验：使用 Java 实现 Agent Loop.md
~~~

我们会在：

~~~text
projects/agent-learning-lab
~~~

中新建：

~~~text
AgentLoopDemo.java
~~~

并尽量复用已有：

~~~text
Qwen3.8-Max
OpenAI-compatible Chat Completions
queryCampaign
queryBudget
FastJSON2
JDK HttpClient
~~~

真正跑出：

~~~text
LLM
↓
Tool
↓
LLM
↓
Tool
↓
LLM
↓
Final Answer
~~~

第一次让我们的 Java 程序从：

> **“会执行一次 Tool Calling”**

迈到：

> **“拥有最小 Agent Runtime。”**

---

# 本篇一句话总结

> **Agent Loop 的本质不是让 AI 自己无限运行，而是由 Application 维护 Context、反复调用 LLM、执行被允许的 Tool、把 Observation 放回 Context，并持续推进，直到满足结束条件。**

---

## 学习记录

- 理论阅读日期：2026-12-03
- 理论学习状态：已读完
- `AgentLoopDemo`：按用户决定跳过，未实现
- 真实 API 实验：未执行
- 已建立的认知：Agent Loop 由 Application 维护 messages、反复调用模型、执行允许的 Tool、回传 Observation，并在最终回答或系统边界满足时结束
- 是否达到完成标准：理论范围完成，最小 Agent Runtime 的代码实现与运行验证尚未完成，后续在 Node 042 项目中按需补齐
