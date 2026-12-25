# 072-1 - Agent State 到底是什么？

> Node 072 · Phase 4：Memory / Context / State
>
> 上一节我们学习了 Working Memory，知道如何维护当前任务已经获得的信息。
>
> 但信息已经准备好，是否就代表任务完成了？
>
> 现在我们进一步站在 Java 应用开发者的角度，来看一个 Agent 到底如何知道自己正在做什么、应该等待什么、何时结束。

---

## 一、先从一个很熟悉的后端问题开始

假设我们要在广告投放系统里提供一个 Agent。用户提出：

~~~text
帮我分析 Campaign 123 昨天的 CPA 异常，
给我一份初步分析报告，先不要修改广告。
~~~

下面的账户、日期、指标、工具结果均为虚构的教学数据。

Agent 可能执行以下过程：

~~~text
读取用户目标
    ↓
查询昨天的数据
    ↓
查询前一天的数据
    ↓
计算 CPA 变化
    ↓
调用模型形成分析
    ↓
返回报告
~~~

在第一个查询完成以后，我们已经知道了昨天的指标：

~~~json
{
  "campaignId": 123,
  "spend": 152.00,
  "conversions": 10,
  "targetCpa": 10.00
}
~~~

这是上一节学习的 Working Memory，可以保存为当前任务的一部分观察结果。

接下来发生一件很普通的事：查询前一天的接口超时了。

此时应用需要判断：

- 当前任务是在执行中，还是已经结束？
- 正在尝试的是哪一步？
- 前一天的数据有没有取到？
- 能否对这个只读查询再次尝试？
- 已经尝试了几次？
- 如果超时的旧请求后来返回，是否还应该使用它？
- 如果用户在等待期间取消任务，后续结果怎么处理？

这些不是单纯保存一份指标数据就能解决的问题。

我们必须维护有关**任务执行本身**的信息。

对 Java 后端开发者而言，这其实并不陌生。例如任务中心中的 RUNNING、SUCCESS、FAILED，导入任务中的总数量、已处理数量、失败原因，以及异步接口中的待执行记录，都在描述程序某个任务的状态。

Agent 工程同样需要这种能力，并且会因为模型调用、工具执行、多步流程和人类确认而变得更加重要。

---

## 二、什么是 Agent State？

从应用工程角度理解：

> Agent State 是应用或 Agent Runtime 用来描述和管理当前任务执行情况的数据。

它可以包含任务是谁发起的、正在执行什么、已取得哪些信息、是否还在等待某个结果、是否达成终止条件等内容。

最小的例子是：

~~~json
{
  "taskId": "task-001",
  "userId": "user-001",
  "status": "WAITING_TOOL",
  "currentStep": "QUERY_PREVIOUS",
  "pendingRequestId": "req-002",
  "attemptCount": 1
}
~~~

这里已经可以回答：

~~~text
这是 task-001。
任务还没有结束，正在等待一个工具结果。
当前步骤是查询前一天的指标。
目前等待的请求是 req-002。
当前步骤已经发起过一次尝试。
~~~

如果需要让任务携带业务数据，还可以嵌入上一节设计的 Working Memory：

~~~json
{
  "taskId": "task-001",
  "status": "WAITING_TOOL",
  "currentStep": "QUERY_PREVIOUS",
  "pendingRequestId": "req-002",
  "attemptCount": 1,
  "workingMemory": {
    "currentMetrics": {
      "spend": 152.00,
      "conversions": 10
    },
    "previousMetrics": null
  }
}
~~~

请注意，State 并不是某种神秘的模型内部机制。

在最简单的 Java Agent 中，它可以只是一个 Class 或 record 实例。执行器读取它、根据实际结果更新它、用它决定下一步。

不同框架可能把聊天消息、任务数据、执行游标、模型生成结果、审批等放在不同的对象里，也可能将它们统一组织成 Graph State 或 Run State。没有一个所有 Agent 必须采用的统一字段结构。

---

## 三、为什么已经有 Agent Loop，还需要 State？

我们回忆 Node 036 学习的 Agent Loop：

~~~text
用户提出任务
      ↓
调用 LLM
      ↓
模型提出 Tool Call？
  ├─ 是 → 校验并执行 Tool
  │          ↓
  │      产生 Tool Result
  │          ↓
  │      再调用 LLM
  │
  └─ 否 → 产生最终响应 / 进一步处理
~~~

如果任务只在一个同步方法中执行，可以用非常简单的代码组织：

~~~java
int iterations = 0;

while (iterations < maxIterations) {
    // 调用模型，处理经过校验的工具请求或最终响应。
    iterations++;
}
~~~

这个循环变量、本次消息列表、当前工具请求对象，其实都已经构成了某种隐式的运行状态。循环执行的进度保存在 Java 方法的局部变量和控制流中。

现在的问题是，实际任务可能不能一直在一个方法中从头跑到尾：

~~~text
请求 A：用户发起分析任务
      ↓
Runtime 发起一个异步报表查询
      ↓
等待结果（可能需要较长时间）
      ↓
报表回调 / 消息到达
      ↓
Runtime 继续分析
~~~

如果只靠原来那次 Java 方法的局部变量，就很难在另一次独立的回调或请求中理解任务的执行进度。

于是我们通常需要将关键状态显式建模。

~~~text
Agent Loop：不断尝试推进任务的运行机制
Agent State：运行机制读取和维护的任务执行数据
~~~

可以把 Loop 想象成「执行逻辑」，把 State 想象成「执行逻辑正在操作的对象」。

~~~text
        ┌─────────────────────────┐
        │       Agent Runtime     │
        │  根据规则决定下一次行动   │
        └──────────┬──────────────┘
                   │ 读取状态
                   ▼
        ┌─────────────────────────┐
        │        Agent State      │
        │ 当前步骤、任务数据、等待项 │
        └──────────▲──────────────┘
                   │ 根据可信结果更新
                   │
           LLM / Tool / Approval
~~~

这并不要求所有 Agent 都使用中心化的状态对象。某些轻量实现保留消息和循环计数就足够。是否显式建模，取决于任务的持续时间、并行程度、恢复需求和风险。

本节先从单个串行任务理解 State，后面 Workflow 阶段再学习更复杂的执行组织方式。

---

## 四、Agent State 与 Memory、Context 的关系

前面你已经发现，我们目前学习的绝大多数 Memory 都是在应用层对信息进行管理。本节也是如此。

用同一个 CPA 分析任务来对比：

| 概念 | 本例中的对应信息 | 它回答的问题 |
| --- | --- | --- |
| Chat History | 用户请求、模型回复及工具消息 | 交互过程中发生过什么？ |
| Semantic Memory | 用户偏好 USD 计价的报告 | 哪些事实或偏好可以复用？ |
| Episodic Memory | 上次 Agent 分析过 Campaign 123 | 过去经历过什么？ |
| Working Memory | 昨天消耗、转化数及前一天指标 | 完成当前任务需要哪些信息？ |
| Agent State | 正在等待哪个请求、哪些步骤已完成、任务是否结束 | 当前任务如何继续执行？ |
| Context | 模型本次调用实际看到的输入 | 模型现在凭什么推理？ |

可以采用这样的逻辑结构：

~~~text
Agent State
├─ Task Identity
├─ Task Goal / Constraints
├─ Execution Status
├─ Current Step / Pending Request
├─ Working Memory（任务信息）
└─ Counters / Error / Result
~~~

然后由 Context Builder 选择其中需要让模型看到的信息：

~~~text
Agent State / Working Memory
               +
相关的历史消息、长期记忆、Tool Result
               +
系统指令、工具定义、本次用户输入
               ↓
           Context Builder
               ↓
          本次 LLM Context
~~~

这里不要求将 State 全量序列化发给模型。

例如业务身份、内部请求关联 ID、重试次数等字段可能只需要应用自己使用。模型为了决定下一步查询，或许只需要了解任务目标、已确认的观察、可用工具和仍然缺失的信息。

相反，如果模型要撰写分析报告，就需要当前统计区间、数据口径、观察到的数值与证据。

模型有可能参与生成任务计划或提议接下来执行的步骤，但应用仍然承担可信状态的更新、权限校验和执行结果的确认。

---

## 五、设计 AgentState：从最小字段开始

在路线文档中，我们给出了一个非常基础的设计：

~~~java
class AgentState {
    String taskId;
    String userId;
    String currentStep;
    Map<String, Object> data;
    int retryCount;
}
~~~

这只是为了建立直觉。

我们逐步扩展。

### 1. Identity：任务属于谁？

~~~text
taskId
sessionId
tenantId
accountId
userId
~~~

taskId 用来标识一次任务。一个 Session 可以包含多个任务，不能只用 sessionId 代替 taskId。

除了知道任务 ID，还需要确认当前身份有权访问或操作这个任务。tenantId、userId、账户范围和相关权限应来自应用的可信认证与授权信息，不能允许模型随意修改。

### 2. Goal & Constraints：任务要做什么？

~~~text
分析 Campaign 123 的 CPA 异常
采用北京时间 12-24 与 12-23 的数据
仅分析，不允许修改投放
~~~

这部分描述本次任务的目标和边界。

注意，「只允许查询」这样的约束除了可以进入 Context，还应由实际工具执行层校验。状态里有 writeAllowed=false 不会自动阻止一个实现有问题的 Tool 执行写操作。

### 3. Status：任务总体是否还在执行？

~~~java
enum TaskStatus {
    READY,
    WAITING_TOOL,
    WAITING_APPROVAL,
    COMPLETED,
    FAILED,
    CANCELLED
}
~~~

这组枚举只是一个示例，实际系统可以采用不同的命名和更详细的状态。

READY 表示存在可继续执行的步骤。WAITING_TOOL 表示已经发起并正在等待工具结果。WAITING_APPROVAL 表示正在等待一次确切的人类确认。后三个是此示例中的终止状态。

如果执行器需要区别「正在调度」和「正在运行」，还可以增加调度、运行或暂停等状态。

### 4. Step：当前主要执行到哪个环节？

~~~java
enum Step {
    QUERY_CURRENT,
    QUERY_PREVIOUS,
    ANALYZE,
    DONE
}
~~~

Status 和 Step 往往需要分开理解。例如在 QUERY_PREVIOUS 步骤，任务既可能为 READY（准备发起或重试查询），也可能为 WAITING_TOOL（已经发起查询）。

FAILED 时保留 QUERY_PREVIOUS 有助于定位失败发生在哪一步。不必把所有失败都强行挪到 DONE 后再记录失败原因。

### 5. Working Data：已经获得的业务信息

~~~text
currentMetrics       = 昨天指标
previousMetrics      = 前一天指标
targetCpa            = 目标 CPA
sourceRefs           = 对应查询证据
~~~

这些可以采用 Working Memory 结构，也可以按照任务类型定义更具体的 DTO。Map 可用于原型，但需要清晰的键和类型约定，否则容易发生键覆盖、类型不匹配和字段含义不明。

### 6. Pending Work：正在等什么？

~~~text
pendingRequestId
expectedTool
requestParameters
attemptId
approvalId
~~~

根据任务特性选择必要字段。并行工具场景可能存在多个等待项，而不是只有一个 pendingRequestId。

### 7. Execution Metadata：如何控制执行？

~~~text
attemptCount         = 当前步骤已发起的次数
iterations           = 模型循环次数
deadline             = 任务整体截止时间
lastError            = 最新的归一化失败信息
resultRef            = 最终结果引用
~~~

各种计数含义必须明确。例如「最多尝试 3 次」通常包括首次调用，那么最多重试就是 2 次。

如果字段叫 retryCount，则要定义它是否只统计首次失败之后的附加尝试。不要同时使用这两个词，却让它们表达不同的上限规则。

---

## 六、State 与业务对象的 Status 不是一回事

举个非常容易误判的例子：

~~~json
{
  "agentStatus": "COMPLETED",
  "campaignStatus": "ACTIVE"
}
~~~

这完全合理。

Agent 任务完成，意味着约定的分析结果已产生并满足任务完成条件。

Campaign 处于 ACTIVE，表示广告业务对象当前处于投放状态。

如果 Agent 要执行的是暂停广告的任务，也可能有这种情况：

~~~text
Agent status = WAITING_TOOL
Campaign status = PAUSED
~~~

例如外部平台已经执行暂停，但 Agent 尚未得到可靠的执行结果。

所以，仅凭业务对象的最新状态和一个非关联的观察结果，不能断言 Agent 的某次写操作成功完成。需要明确实际操作的关联和确认语义。Node 070 Episodic Memory 中已经讨论过这种不确定性。

反过来，Agent 自己进入 COMPLETED，也不能保证广告状态以后永远保持不变。

我们应当始终区分：

- Agent 的任务执行状态。
- 业务对象的当前状态。
- 某次 Tool Call 的请求及结果状态。
- 过去的历史事件或快照。

它们可以有关联，但不会天然同步。

---

## 七、跟着一笔任务，手推 State 的变化

接下来先使用确定的三步流程，不让模型自由决定查询计划，以便观察 State 的演进。

省略部分字段后，每个时点的状态大致如下。

### T0：创建任务

~~~json
{
  "status": "READY",
  "currentStep": "QUERY_CURRENT",
  "attemptCount": 0,
  "pendingRequestId": null,
  "currentMetrics": null,
  "previousMetrics": null
}
~~~

READY 表示查询可以开始，但并不代表请求已经发出。

### T1：发起查询昨天指标

~~~json
{
  "status": "WAITING_TOOL",
  "currentStep": "QUERY_CURRENT",
  "attemptCount": 1,
  "pendingRequestId": "req-001",
  "currentMetrics": null,
  "previousMetrics": null
}
~~~

应用已经为该查询登记了等待项，随后需要实际执行工具并接收结果。

在生产环境中，创建等待项和发送请求之间也可能发生失败。本节先用同步的模拟函数表达这个动作，不宣称它们能够跨进程原子完成。

### T2：查询成功

~~~json
{
  "status": "READY",
  "currentStep": "QUERY_PREVIOUS",
  "attemptCount": 0,
  "pendingRequestId": null,
  "currentMetrics": {
    "spend": 152.00,
    "conversions": 10
  },
  "previousMetrics": null
}
~~~

这里发生了两类更新：

1. Working Memory 增加了已经确认的业务观察。
2. 执行状态从等待昨天指标推进为准备查询前一天的指标。

两种更新在逻辑上应作为同一个有效的状态转换来处理。否则可能出现 currentStep 已经推进，但所依赖的指标却没有被保存。

attemptCount 被重置为 0，是因为本设计将其定义为当前步骤的尝试次数。

### T3：查询前一天指标

~~~json
{
  "status": "WAITING_TOOL",
  "currentStep": "QUERY_PREVIOUS",
  "attemptCount": 1,
  "pendingRequestId": "req-002"
}
~~~

昨天的指标仍然保留在 Working Memory 中。

### T4：前一天查询超时

假设这是一个可以安全重试的只读查询，且当前步骤尚未超出尝试上限。

~~~json
{
  "status": "READY",
  "currentStep": "QUERY_PREVIOUS",
  "attemptCount": 1,
  "pendingRequestId": null,
  "lastError": "TIMEOUT"
}
~~~

查询没有取得有效结果，因此：

- previousMetrics 仍然缺失。
- 当前步骤仍是 QUERY_PREVIOUS。
- 原来的等待项已经解除。
- 下一次实际发起查询时，attemptCount 才增加，并使用新的请求关联标识。

如果遇到明确不可重试的错误，或达到尝试上限，则进入 FAILED，或者按任务事先约定的规则生成带有局限的部分结果。

本教学案例要求两个区间都准备好，所以选择 FAILED。真正的系统可以另外定义 PARTIAL_COMPLETED 或降级结果等语义，不应在失败时悄悄伪造完整成功。

### T5：重新发起查询

~~~json
{
  "status": "WAITING_TOOL",
  "currentStep": "QUERY_PREVIOUS",
  "attemptCount": 2,
  "pendingRequestId": "req-003",
  "lastError": "TIMEOUT"
}
~~~

lastError 这里可以继续保留最近一次失败供诊断，但不能单凭它断言当前请求也失败了。

如果旧的 req-002 此时迟到，就不能让它覆盖当前 req-003 的等待状态。一个简单策略是只接纳当前等待项匹配的响应。

对可复用的只读结果，也可以另行定义经过验证的采纳策略。但没有经过明确判断的迟到结果，不应该无条件更新 State。

### T6：第二次查询成功

~~~json
{
  "status": "READY",
  "currentStep": "ANALYZE",
  "attemptCount": 0,
  "pendingRequestId": null,
  "lastError": null,
  "workingMemory": {
    "currentMetrics": {
      "spend": 152.00,
      "conversions": 10
    },
    "previousMetrics": {
      "spend": 110.00,
      "conversions": 11
    }
  }
}
~~~

两个观察已齐备。当前 CPA 为 15.20，前一天为 10.00，环比上升 52%。材料足以形成初步分析。

但现在还不能告诉任务中心「已完成」，因为报告仍然没有形成。

### T7：分析结果形成并被应用接纳

~~~json
{
  "status": "COMPLETED",
  "currentStep": "DONE",
  "attemptCount": 0,
  "pendingRequestId": null,
  "resultRef": "report-001"
}
~~~

这里将 COMPLETED 定义为已经形成并接受了符合本任务要求的报告结果，能够供查询或返回给用户。实际网络交付、客户端收到结果等是可以单独建模的事项。

如果模型分析调用本身失败，就不能因为之前的 Tool 查询已成功而直接跳到 COMPLETED。

---

## 八、State Transition：状态不是想改成什么就改成什么

以下图表描述刚刚的案例：

~~~text
 READY (QUERY_CURRENT)
         │ 发起查询
         ▼
 WAITING_TOOL
         │ 成功 / 接纳有效结果
         ▼
 READY (QUERY_PREVIOUS)
         │ 发起查询
         ▼
 WAITING_TOOL ── 可重试失败、未超限 ──► READY (QUERY_PREVIOUS)
         │                                    │
         │ 成功                               └─ 重新发起查询
         ▼
 READY (ANALYZE)
         │ 接受最终分析结果
         ▼
 COMPLETED

 有效执行阶段 ── 不可重试失败 / 耗尽尝试 ──► FAILED
 未终止任务 ───── 用户合法取消 ───────────► CANCELLED
~~~

对程序来说，从一个状态进入另一个状态，通常称为 Transition（转换）。

需要注意，状态变化应该由相应的执行事件或操作触发，并且满足前置条件。

| 当前状态或条件 | 收到的信息 | 允许的行为 |
| --- | --- | --- |
| READY，当前为查询步骤 | 合法的发起查询操作 | 登记当前等待项，进入 WAITING_TOOL |
| WAITING_TOOL | 匹配的成功工具结果 | 接纳观察，推进到下个步骤 |
| WAITING_TOOL | 匹配的可重试错误，尚未达到上限 | 保留已有观察，重新准备当前步骤 |
| WAITING_TOOL | 不可重试错误或耗尽次数 | 进入 FAILED |
| WAITING_TOOL | 另一个任务或旧请求的结果 | 拒绝或按明确策略处理，不推进当前等待项 |
| READY，ANALYZE 且观察齐备 | 合法、已接纳的分析结果 | 进入 COMPLETED |
| COMPLETED / FAILED / CANCELLED | 普通迟到结果 | 不自动恢复已终止任务 |

这样的转换规则有几个作用：

- 避免模型或外部调用方任意覆盖任务状态。
- 让同样的输入与状态产生符合约定的执行变化。
- 使中间失败、重试和最终结束可以被分析、测试。

你可能已经发现，这开始接触 State Machine（状态机）的思想了。

本节重点是理解和设计 Agent State。Node 079 会更系统地学习 State、Event、Transition、Guard 等概念。

---

## 九、模型决定下一步，和程序推进状态，有什么关系？

真实的 Agent 未必具有固定的三个步骤。

例如模型根据已获得的指标提出查询建议：

~~~json
{
  "tool": "queryCampaignMetrics",
  "campaignId": 123,
  "date": "2026-12-23"
}
~~~

也可能根据结果再提出额外的分素材查询。

这意味着模型需要参与决策，但是**模型提出一个行动，并不代表行动已经发生。**

我们可以分为四层：

~~~text
LLM 提议 Tool Call 或下一步
               ↓
Application / Runtime 校验提议
               ↓
Tool Dispatcher 实际执行
               ↓
Runtime 处理真实执行结果，推进 Agent State
~~~

举几个容易混淆的例子：

| 模型产生的内容 | 业务程序需要考虑 |
| --- | --- |
| “我已经查询了昨天的指标” | 是否真正存在有效的 Tool Result？ |
| “接下来暂停该 Campaign” | 是否允许写操作？是否获得当前授权？ |
| “分析已经结束” | 任务目标是否满足、输出是否接纳、是否尚有必须完成的步骤？ |
| “再试一次” | 是否可重试、是否达到次数或整体时间上限？ |

模型可以是任务规划与判断的一部分，Runtime 可以利用模型产出的结构化结果和建议。但可信的执行信息必须基于实际发生的操作，并通过应用规则验证。

程序维护状态也不意味着只允许固定流程。如果需要动态计划，可以按实际加入的任务节点、待执行工具、子任务关系维护 State。后面的 Agent Orchestration 阶段会继续展开。

---

## 十、Pending Approval：再看一种等待状态

前面 Node 034 学过 Human Approval。

假设在另一个明确允许提出修改方案的任务中，模型建议暂停某个 Campaign。系统要求用户确认之后才能真正执行。

应用可以维护类似数据：

~~~json
{
  "status": "WAITING_APPROVAL",
  "currentStep": "REVIEW_ACTION",
  "pendingApproval": {
    "approvalId": "approval-001",
    "action": "PAUSE_CAMPAIGN",
    "campaignId": 123,
    "operationId": "op-001"
  }
}
~~~

此时不是已经执行了暂停，而是存在一个等待批准的具体操作。

后续用户确认时，系统应检查：

- 当前任务是否仍然在等待这个审批。
- 用户是否有权批准，审批是否仍在有效期内。
- 批准的具体操作参数是否与即将执行的参数一致。
- 当前业务权限与安全条件是否依然满足。

通过以后才可以进入可发起执行的状态。执行是否成功还需要等待后续可信结果。

~~~text
PROPOSED
    ↓
WAITING_APPROVAL
    ├─ 拒绝 / 过期 → 取消本操作或回到合法规划步骤
    └─ 批准且校验通过 → 准备执行 → WAITING_TOOL
                                      ↓
                                  确认执行结果
~~~

这解释了为什么历史 Memory 里有一句「用户以前确认过」，不能让 Runtime 自动跳过今天的 WAITING_APPROVAL。

本节 Java 示例只模拟只读查询流程，不实现真实审批，避免一次塞入太多机制。

---

## 十一、Java 21 最小实验：让 State 真正推进起来

本次不需要 Spring Boot、Redis、MySQL，也不调用真实模型和广告平台。

用一个 Java 单文件演示：

- 当前状态明确表示 READY、WAITING_TOOL、COMPLETED、FAILED 或 CANCELLED。
- 只有当前查询步骤处于 READY 才可以登记一次等待请求。
- 工具结果与当前等待项匹配后，才可以接纳指标并推进步骤。
- 对只读查询最多尝试两次，每次新查询有独立关联标识。
- 超时不伪造观察，重试不会丢掉已经获得的指标。
- 旧请求、重复投递、不同任务的结果不能继续推进。
- 两个查询均成功只是开始分析的条件，完成仍需独立确认。

为了集中理解 State，这里把 TaskSpec、Query、Observation 简化。假设业务范围、统计口径和输入参数已经在可信执行层确定。模拟请求 ID 在各独立 Task ID 下唯一，但不是生产环境的认证凭证。

### 1. 完整代码

创建 `AgentStateDemo.java`：

~~~java
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public class AgentStateDemo {

    enum Status {
        READY, WAITING_TOOL, COMPLETED, FAILED, CANCELLED
    }

    enum Step {
        QUERY_CURRENT, QUERY_PREVIOUS, ANALYZE, DONE
    }

    enum Outcome {
        SUCCESS, RETRYABLE_ERROR, PERMANENT_ERROR
    }

    record Scope(String tenantId, String accountId, String userId) {}

    record TaskSpec(
            String taskId, Scope scope, long campaignId,
            LocalDate currentDate, String currency
    ) {
        LocalDate dateOf(Step step) {
            return switch (step) {
                case QUERY_CURRENT -> currentDate;
                case QUERY_PREVIOUS -> currentDate.minusDays(1);
                default -> throw new IllegalArgumentException("not query");
            };
        }
    }

    record Request(
            String requestId, String taskId, Scope scope,
            Step step, int attempt, long campaignId,
            LocalDate date, String currency
    ) {}

    record Observation(
            BigDecimal spend, long conversions, String sourceRef
    ) {
        Observation {
            if (spend == null || spend.signum() < 0
                    || conversions < 0
                    || sourceRef == null || sourceRef.isBlank()) {
                throw new IllegalArgumentException("invalid observation");
            }
        }

        BigDecimal cpa() {
            return conversions == 0 ? null : spend.divide(
                    BigDecimal.valueOf(conversions),
                    2, RoundingMode.HALF_UP);
        }
    }

    record WorkingMemory(
            Observation current, Observation previous
    ) {}

    // Result 在真实系统中应由可信 Tool 执行层构造。
    record Result(Request request, Outcome outcome, Observation observation) {}

    record AgentState(
            TaskSpec task, Status status, Step step,
            int attemptCount, Request pending,
            WorkingMemory memory, String lastError, String resultRef
    ) {
        boolean terminal() {
            return status == Status.COMPLETED
                    || status == Status.FAILED
                    || status == Status.CANCELLED;
        }
    }

    static class Runtime {
        // 当前查询步骤允许两次尝试，即首次 + 一次重试。
        private static final int MAX_ATTEMPTS = 2;

        private AgentState state;

        Runtime(TaskSpec task) {
            state = new AgentState(task, Status.READY, Step.QUERY_CURRENT,
                    0, null, new WorkingMemory(null, null), null, null);
        }

        AgentState snapshot() {
            return state;
        }

        private void move(Status status, Step step, int count, Request pending,
                  WorkingMemory memory, String error, String resultRef) {
            state = new AgentState(state.task(), status, step,
                    count, pending, memory, error, resultRef);
        }

        // 只登记模拟工具请求，没有发送真实网络请求。
        Request dispatchQuery() {
            AgentState s = state;
            if (s.status() != Status.READY
                    || (s.step() != Step.QUERY_CURRENT
                            && s.step() != Step.QUERY_PREVIOUS)
                    || s.attemptCount() >= MAX_ATTEMPTS) {
                throw new IllegalStateException("cannot dispatch");
            }

            int attempt = s.attemptCount() + 1;
            TaskSpec task = s.task();
            String requestId = task.taskId() + "/" + s.step() + "/" + attempt;

            Request pending = new Request(
                    requestId, task.taskId(), task.scope(),
                    s.step(), attempt, task.campaignId(),
                    task.dateOf(s.step()), task.currency());

            move(Status.WAITING_TOOL, s.step(), attempt, pending,
                    s.memory(), s.lastError(), null);
            return pending;
        }

        // true: 本次匹配的结果被处理；false: 无效或迟到，不改变状态。
        boolean onResult(Result result) {
            AgentState s = state;
            if (s.status() != Status.WAITING_TOOL
                    || result == null || result.outcome() == null
                    || s.pending() == null
                    || !s.pending().equals(result.request())) {
                return false;
            }

            if (result.outcome() == Outcome.SUCCESS) {
                if (result.observation() == null) return false;

                WorkingMemory old = s.memory();
                boolean current = s.step() == Step.QUERY_CURRENT;

                WorkingMemory updated = current
                        ? new WorkingMemory(result.observation(), old.previous())
                        : new WorkingMemory(old.current(), result.observation());

                Step next = current ? Step.QUERY_PREVIOUS : Step.ANALYZE;

                // 有效业务观察与执行进度共同替换为新快照。
                move(Status.READY, next, 0, null, updated, null, null);
                return true;
            }

            boolean retry = result.outcome() == Outcome.RETRYABLE_ERROR
                    && s.attemptCount() < MAX_ATTEMPTS;

            move(retry ? Status.READY : Status.FAILED,
                    s.step(), s.attemptCount(), null, s.memory(),
                    result.outcome().name(), null);
            return true;
        }

        // 本例由运行时在模拟分析结果通过接纳条件后调用。
        void acceptAnalysis(String resultRef) {
            AgentState s = state;
            if (s.status() != Status.READY || s.step() != Step.ANALYZE
                    || s.memory().current() == null
                    || s.memory().previous() == null
                    || resultRef == null || resultRef.isBlank()) {
                throw new IllegalStateException("analysis not ready");
            }
            move(Status.COMPLETED, Step.DONE, 0, null,
                    s.memory(), null, resultRef);
        }

        // 模拟分析阶段明确失败。本节不实现模型重试机制。
        void analysisFailed() {
            AgentState s = state;
            if (s.status() != Status.READY || s.step() != Step.ANALYZE) {
                throw new IllegalStateException("not analyzing");
            }
            move(Status.FAILED, s.step(), s.attemptCount(), null,
                    s.memory(), "ANALYSIS_FAILED", null);
        }

        boolean cancel() {
            AgentState s = state;
            if (s.terminal()) return false;

            move(Status.CANCELLED, s.step(), s.attemptCount(), null,
                    s.memory(), null, null);
            return true;
        }
    }

    static TaskSpec task(String id) {
        return new TaskSpec(id,
                new Scope("tenant-a", "account-10", "user-1"),
                123, LocalDate.of(2026, 12, 24), "USD");
    }

    static Observation observation(String spend, long conversions, String ref) {
        return new Observation(new BigDecimal(spend), conversions, ref);
    }

    static Result success(Request request, Observation data) {
        return new Result(request, Outcome.SUCCESS, data);
    }

    static Result error(Request request, Outcome outcome) {
        return new Result(request, outcome, null);
    }

    static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        System.out.println("PASS: " + label);
    }

    static void rejected(Runnable action, String label) {
        try {
            action.run();
            throw new AssertionError("expected rejection: " + label);
        } catch (IllegalStateException expected) {
            check(true, label);
        }
    }

    static void twoQueries(Runtime runtime) {
        Request current = runtime.dispatchQuery();
        if (!runtime.onResult(success(current,
                observation("152.00", 10, "current-report")))) {
            throw new AssertionError("current result rejected");
        }

        Request previous = runtime.dispatchQuery();
        if (!runtime.onResult(success(previous,
                observation("110.00", 11, "previous-report")))) {
            throw new AssertionError("previous result rejected");
        }
    }

    public static void main(String[] args) {
        Runtime a = new Runtime(task("task-A"));

        check(a.snapshot().status() == Status.READY
                        && a.snapshot().step() == Step.QUERY_CURRENT,
                "initial ready state");

        rejected(() -> a.acceptAnalysis("premature"),
                "cannot complete before querying");

        Request current = a.dispatchQuery();
        check(a.snapshot().status() == Status.WAITING_TOOL
                        && a.snapshot().attemptCount() == 1,
                "dispatch registers pending request");

        rejected(a::dispatchQuery, "cannot dispatch twice while waiting");

        Runtime b = new Runtime(task("task-B"));
        Request foreign = b.dispatchQuery();

        check(!a.onResult(success(foreign,
                        observation("300.00", 20, "foreign-report")))
                        && a.snapshot().pending().equals(current),
                "foreign task result ignored");

        check(!a.onResult(success(current, null))
                        && a.snapshot().status() == Status.WAITING_TOOL,
                "success without observation ignored");

        Observation data = observation("152.00", 10, "current-report");

        check(a.onResult(success(current, data))
                        && a.snapshot().step() == Step.QUERY_PREVIOUS
                        && a.snapshot().memory().current().equals(data),
                "current query advances with observation");

        AgentState afterCurrent = a.snapshot();

        check(!a.onResult(success(current, data))
                        && a.snapshot() == afterCurrent,
                "duplicate result does not advance");

        Request previous1 = a.dispatchQuery();

        check(a.onResult(error(previous1, Outcome.RETRYABLE_ERROR))
                        && a.snapshot().status() == Status.READY
                        && a.snapshot().step() == Step.QUERY_PREVIOUS
                        && a.snapshot().attemptCount() == 1
                        && a.snapshot().memory().current().equals(data)
                        && a.snapshot().memory().previous() == null,
                "retryable failure preserves known facts");

        Request previous2 = a.dispatchQuery();

        check(previous2.attempt() == 2
                        && !previous2.requestId().equals(previous1.requestId()),
                "retry has a new request identity");

        check(!a.onResult(success(previous1,
                        observation("999.00", 1, "late-result")))
                        && a.snapshot().pending().equals(previous2),
                "late result cannot overwrite active request");

        check(a.onResult(success(previous2,
                        observation("110.00", 11, "previous-report")))
                        && a.snapshot().step() == Step.ANALYZE
                        && a.snapshot().status() == Status.READY,
                "two observations ready but task not completed");

        check(afterCurrent.memory().previous() == null,
                "old immutable snapshot unchanged");

        rejected(() -> a.acceptAnalysis(" "), "blank result not accepted");

        System.out.println("Current CPA: " + a.snapshot().memory().current().cpa());
        System.out.println("Previous CPA: " + a.snapshot().memory().previous().cpa());

        a.acceptAnalysis("report-001");

        check(a.snapshot().status() == Status.COMPLETED
                        && a.snapshot().step() == Step.DONE
                        && "report-001".equals(a.snapshot().resultRef()),
                "accepted report completes task");

        check(!a.onResult(success(previous2, data)) && !a.cancel(),
                "completed state cannot be reopened or cancelled");

        Runtime exhausted = new Runtime(task("task-C"));
        Request first = exhausted.dispatchQuery();
        exhausted.onResult(error(first, Outcome.RETRYABLE_ERROR));
        Request second = exhausted.dispatchQuery();
        exhausted.onResult(error(second, Outcome.RETRYABLE_ERROR));

        check(exhausted.snapshot().status() == Status.FAILED
                        && exhausted.snapshot().attemptCount() == 2,
                "retry budget exhausted");

        rejected(exhausted::dispatchQuery, "failed task cannot dispatch");

        Runtime denied = new Runtime(task("task-D"));
        Request deniedQuery = denied.dispatchQuery();
        denied.onResult(error(deniedQuery, Outcome.PERMANENT_ERROR));

        check(denied.snapshot().status() == Status.FAILED
                        && denied.snapshot().attemptCount() == 1,
                "permanent error fails immediately");

        Runtime cancelled = new Runtime(task("task-E"));
        Request pending = cancelled.dispatchQuery();
        cancelled.cancel();

        check(cancelled.snapshot().status() == Status.CANCELLED
                        && cancelled.snapshot().pending() == null
                        && !cancelled.onResult(success(pending, data)),
                "cancelled task rejects late result");

        Runtime analysisError = new Runtime(task("task-F"));
        twoQueries(analysisError);
        analysisError.analysisFailed();

        check(analysisError.snapshot().status() == Status.FAILED
                        && analysisError.snapshot().step() == Step.ANALYZE
                        && analysisError.snapshot().memory().previous() != null,
                "analysis failure is not successful completion");
    }
}
~~~

### 2. 运行

~~~shell
java AgentStateDemo.java
~~~

也可以在 IDEA 中使用 Java 21 运行 main 方法。

预期输出：

~~~text
PASS: initial ready state
PASS: cannot complete before querying
PASS: dispatch registers pending request
PASS: cannot dispatch twice while waiting
PASS: foreign task result ignored
PASS: success without observation ignored
PASS: current query advances with observation
PASS: duplicate result does not advance
PASS: retryable failure preserves known facts
PASS: retry has a new request identity
PASS: late result cannot overwrite active request
PASS: two observations ready but task not completed
PASS: old immutable snapshot unchanged
PASS: blank result not accepted
Current CPA: 15.20
Previous CPA: 10.00
PASS: accepted report completes task
PASS: completed state cannot be reopened or cancelled
PASS: retry budget exhausted
PASS: failed task cannot dispatch
PASS: permanent error fails immediately
PASS: cancelled task rejects late result
PASS: analysis failure is not successful completion
~~~

> Java 21 单文件示例已实际运行，21 项检查全部通过。未调用真实模型、数据库或广告平台。

### 3. 如何阅读这段代码？

先看 AgentState record。

它不仅包含当前任务需要的业务观察，还包含 status、step、attemptCount、pending、lastError、resultRef。程序可以通过这一份快照知道任务目前处于什么阶段、哪些数据已取得。

然后看 Runtime 的三个核心方法。

~~~java
dispatchQuery()
onResult(result)
acceptAnalysis(resultRef)
~~~

dispatchQuery() 表达登记并准备发起一次查询的动作。实际 Tool Dispatcher 在生产系统中负责执行，这个 Demo 中则由 main 方法构造模拟响应。

onResult() 处理执行结果。它使用真实等待项和请求关联信息作为判断依据。在当前不是 WAITING_TOOL 或结果与等待项不匹配时，不更新执行状态。

acceptAnalysis() 模拟应用已经得到并接纳最终分析报告之后的状态变化。它要求当前步骤是 ANALYZE，两个观察已齐备且结果引用非空。

请注意，检查 resultRef 非空不等于验证报告真正存在或正确。这里采用模拟接纳动作，本节没有调用模型或实现报告质量核验。真实系统需要确认实际生成的结果、关联关系、任务要求以及输出校验。

再看 move() 方法。

~~~java
state = new AgentState(...);
~~~

它是 Runtime 的私有方法，通过构造新快照替代旧快照表达一次逻辑上的状态转换。Working Memory 使用不可变 record，旧快照仍然保持原有信息。

它并不自动解决并发与事务问题。多个线程同时调用 Runtime，仍可能读到同一个旧状态并互相覆盖。后续 State Persistence 与 State Version 节点会讨论状态写入边界和版本兼容等问题。

### 4. 实验的边界

- 单线程、进程内模拟，不涉及真正的异步网络、回调认证或数据库。
- 查询日期和币种已固定，真实应用还要在 Tool 层校验归因、统计区间及返回实体。
- 模拟报告接纳与失败，没有实际生成分析文本，也没有模拟用户客户端是否收到报告。
- 拒绝缺失数据的成功响应不会推进任务；真实运行时必须配套超时、错误分类与失败/恢复策略，不能无限等待。
- 中止任务只改变本地执行状态，不会自动取消已经发往外部系统的工具请求。
- 此处只处理安全的只读查询，写操作的超时、结果未知、幂等与审批不能直接套用这套盲目重试规则。

---

## 十二、为什么 State 必须存在明确的规则？

代码中的 status 如果只是一个字符串，可以随便改：

~~~java
state.status = "COMPLETED";
~~~

这样做最大的问题是，应用无法保证「完成」具有稳定的业务语义。

考虑几个状态组合：

~~~text
COMPLETED + resultRef = null

WAITING_TOOL + pendingRequestId = null

READY + QUERY_PREVIOUS + 尚未取得必需的昨天指标

CANCELLED + 一条旧 Tool Result 直接使其重新运行
~~~

在本节的设计中，这些组合都不合理，或者至少没有得到明确定义。

我们可以给 State 定义 Invariant（不变量），也就是在允许的每一次状态转换之后必须成立的条件。

例如本案例：

1. WAITING_TOOL 必须有一个对应的 pending request。
2. 终止状态不再存在本任务内部的有效等待项（外部请求可能仍在运行）。
3. ANALYZE 步骤要求两个必要的观察已存在。
4. COMPLETED 必须存在已接纳的结果引用。
5. 对同一个当前步骤，attemptCount 不应超过约定的上限。

这些条件不是整个 Agent 行业统一的规则，而是根据本任务设计建立的约束。

可通过严格类型、受控的转换 API、运行时断言、单元测试等实现。生产系统还需要处理不合法的外部回调、并发更新和持久化数据不一致等情况。

**状态结构决定应用能够描述什么，转换规则决定应用能够合法地变成什么。**

---

## 十三、从 Runtime 状态回到 LLM Context

假设当前状态如下：

~~~text
status = READY
step = QUERY_PREVIOUS
attemptCount = 1
lastError = RETRYABLE_ERROR
Working Memory:
  12-24 spend=152 USD, conversions=10
  12-23 尚缺指标
Goal:
  分析 CPA 异常，只读
~~~

程序可以直接按照规则执行下一次只读查询。这时可能根本不需要调用模型。

如果选择让模型参与决定分析方案，则可以把相关信息整理成输入：

~~~text
用户目标：分析 Campaign 123 的 CPA，禁止修改广告。
昨天的已确认指标：消耗 152 USD、转化 10 次。
尚未获取前一天指标，上一次查询失败。
目前可执行的工具：当前权限范围内的只读指标查询。
~~~

模型可能提出新的查询，但不应自动取得内部状态修改权限。

即使模型在文字中说「我已经重试两次」或「现在任务已结束」，应用内的 attemptCount、执行回执和任务完成条件仍应由实际执行决定。

这种组织方式也可以帮助节约模型调用次数。确定性计算、状态推进、权限检查、结果关联和明显的重试策略，Java 程序已经可以完成。模型更适合承担语义理解、动态计划提案、复杂分析和可解释报告等需要它的部分。

任务不需要每一次状态变化都询问 LLM。

---

## 十四、什么时候应该持久化 State？

到现在，State 仍然只是一个 Java 对象。

如果 Java 进程退出：

~~~text
Runtime 实例消失
    ↓
AgentState 消失
    ↓
任务无法依靠这份对象知道先前执行到哪一步
~~~

如果系统只支持一次短时间同步请求，并且不要求故障恢复，这可能已经足够。

但如果任务要等待审批、调用长时间执行的工具、跨请求继续运行，或希望服务重启后恢复，则需要进一步考虑如何保存 State。

此后将遇到一些新问题：

- 保存哪些字段才能恢复？只保存聊天历史够不够？
- 在发起工具操作之前保存，还是收到结果之后保存？
- 如果工具已执行，但新状态没有成功保存，如何处理？
- 两个执行器同时读取旧状态，如何防止覆盖？
- Java 类结构改变以后，历史 State 如何反序列化和迁移？

这些问题分别涉及持久化、真实副作用的确认、并发控制和存储结构版本。

不能只说「把 State 序列化成 JSON 存入 Redis 就能恢复」而忽略它们。存储一份数据只是恢复能力的一部分。

下一节从 State Persistence 入手，进一步理解状态保存与重新加载，以及为什么还需要定义恢复语义。

---

## 十五、自测：理解 Agent State

### 问题 1

任务已经有一份完整的 Chat History，是否一定还要创建 AgentState 对象？

<details>
<summary>参考答案</summary>

不一定。简单同步任务可以通过消息记录、局部变量和程序控制流管理执行。但对于复杂、异步、跨请求的任务，显式状态能够更清晰地表达当前步骤、等待项、重试和完成条件，减少从大量历史消息重新推断执行进度的需要。

</details>

### 问题 2

为什么 Working Memory 中 currentMetrics 和 previousMetrics 都有数据时，任务还可能是 READY / ANALYZE？

<details>
<summary>参考答案</summary>

两个观察准备好只意味着目前具备分析条件。实际报告还没有生成、验证或接纳，业务目标尚未满足，因此不能直接进入 COMPLETED。

</details>

### 问题 3

查询前一天指标第一次超时，准备重试时 attemptCount 应该立即变成 2 吗？

<details>
<summary>参考答案</summary>

根据本实验的定义，attemptCount 统计实际已发起（在模拟中为已登记并准备发起）的尝试次数。收到超时结果后保持 1，下一次发起时才增加至 2。若设计另外的 retryCount 字段，应明确它的语义，而不是混用。

</details>

### 问题 4

第二次请求发出后，第一次请求的成功结果迟到。为什么不能简单根据 success=true 推进任务？

<details>
<summary>参考答案</summary>

因为结果还必须归属于当前允许接纳的请求。否则旧请求或不同任务的响应可能覆盖本次观察并导致状态错误推进。在具体业务中若希望采纳可复用的旧只读结果，需要定义明确的关联和新鲜度规则。

</details>

### 问题 5

用户取消任务后，外部平台会自动取消已经发出的操作吗？

<details>
<summary>参考答案</summary>

不会仅仅因为本地 State 变成 CANCELLED 就自动取消远端请求。本地状态可以阻止新的任务推进，远端是否支持取消、是否已执行以及如何核对结果，需要单独处理。对于写操作尤其重要。

</details>

### 问题 6

模型输出「任务已完成」是否足以把 State 设置为 COMPLETED？

<details>
<summary>参考答案</summary>

模型输出可以是完成候选或结果的一部分，实际状态仍应由 Runtime 根据本任务的完成条件和真实执行结果决定。比如要求报告成功形成并被接纳，就必须验证这些条件，而不能只凭模型说结束。

</details>

### 本节完成标准

- 能解释 Agent State、Agent Loop、Working Memory 和 Context 的关系。
- 能为实际 Agent 任务定义 status、step、working data、pending request、attemptCount 和 result 等字段。
- 能手动推演查询成功、超时重试、永久失败、取消、最终分析完成等状态变化。
- 能解释为什么 Tool Result 必须关联正确的任务与等待项，模型建议不能直接覆盖执行状态。
- 能区分任务运行状态、外部业务状态、历史事件和结果交付。
- 能阅读或自行运行本节 Java 示例，并尝试添加新的合法或非法状态转换测试。

---

## 十六、下一节：State Persistence

回顾当前阶段：

~~~text
History / Memory
    → 选择与维护可复用的信息

Working Memory
    → 维护当前任务需要的信息

Agent State
    → 描述当前任务的执行进度，供 Runtime 读取和推进

State Persistence
    → 使执行状态可以跨进程或请求保存、读取与恢复
~~~

下一节 Node 073 将开始讨论，如果 Agent 在完成一半时服务重启，我们怎样让它恢复到合适的执行位置，而不是从头盲目重复一遍任务。
