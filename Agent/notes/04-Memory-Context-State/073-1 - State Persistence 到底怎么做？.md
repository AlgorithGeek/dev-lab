# 073-1 - State Persistence 到底怎么做？

> Node 073 · Phase 4：Memory / Context / State
>
> 上一节我们用 Java 对象描述 Agent 的当前执行状态。
>
> 现在思考一个问题：如果 Agent 正在执行一项任务，此时 Spring Boot 服务重启了，新的服务实例怎么知道之前执行到哪里？
>
> 这一节讨论 State Persistence（状态持久化），以及它与任务恢复之间的关系。

---

## 一、问题不在于模型忘了什么，而在于应用丢失了什么

继续使用前两节的广告投放助手案例。下文中的任务、账户、指标和工具响应均为虚构的数据。

用户要求：

~~~text
分析 Campaign 123 昨天的 CPA 异常。
先分析，不要修改广告。
~~~

Agent 将任务拆为三个步骤：

~~~text
QUERY_CURRENT   查询 12 月 24 日指标
QUERY_PREVIOUS  查询 12 月 23 日指标
ANALYZE         分析数据并生成报告
~~~

查询第一个统计区间成功后，应用内存在一个 AgentState 对象：

~~~json
{
  "taskId": "task-001",
  "status": "READY",
  "currentStep": "QUERY_PREVIOUS",
  "attemptCount": 0,
  "pendingRequestId": null,
  "workingMemory": {
    "current": {
      "spend": 152.00,
      "conversions": 10,
      "source": "report-current"
    },
    "previous": null
  }
}
~~~

程序已经取得昨天的指标，正准备查询前一天的数据。

此时服务因为发布新版本而正常重启，或者因为进程异常而退出。

~~~text
原 JVM
├─ Agent Runtime
├─ AgentState
└─ Working Memory
        │
        │ 进程退出
        ▼
新的 JVM
├─ Agent Runtime
└─ ？
~~~

如果这些数据只存在旧 JVM 的堆内存中，新进程就无法凭空重新取得这个对象。

即使我们再次调用同一个 LLM，模型也不会天然知道旧 Java 进程中的任务执行到了哪里。

有人可能会说：我们不是已经保存了 Chat History 吗？让模型看看之前的聊天记录，再继续执行就行了。

这对部分简单的对话任务可能有效，但对于可靠的任务执行系统，还存在更多问题。

例如聊天记录中可能存在：

~~~text
Agent：我即将查询 12 月 23 日的指标。
~~~

这可能是以下几种实际情况中的任何一种：

1. Agent 只是提出查询计划，还没有执行。
2. 应用已经发出请求，正在等待结果。
3. 请求已经返回成功，但成功结果还没有被保存。
4. 请求超时，应用需要根据规则判断是否重试。
5. 用户已经取消任务，不应再继续执行。

单凭一句自然语言，很难可靠地恢复这些执行差异。

**需要恢复的不只是模型的上下文，还包括任务执行状态、已经确认的结果、待完成的工作以及与真实副作用相关的信息。**

---

## 二、什么是 State Persistence？

State Persistence 可以理解为：

> 将任务执行状态保存到不依赖当前运行时对象生命周期的存储中，使应用能够在后续请求或新的服务进程中重新读取这些状态。

需要区分两个概念。

### 1. Persistence：持久化

我们把当前 Agent State 保存下来。

~~~text
AgentState（Java 对象）
      ↓ 序列化 / 映射
状态快照
      ↓
文件、MySQL、Redis 或其他状态存储
~~~

### 2. Recovery / Resume：恢复与继续执行

新的 Runtime 取得保存的状态，根据状态含义决定如何继续。

~~~text
Task ID
   ↓
读取状态快照
   ↓
反序列化、校验状态、检查权限
   ↓
判断当前步骤及待完成操作
   ↓
恢复执行、等待、核对结果或结束
~~~

这两件事有关联，但不是一件事。

只把 JSON 存到 Redis，解决的是某种状态保存问题。如果重启后不知道应该怎样处理 WAITING_TOOL、旧请求或者已经成功的写操作，就尚未实现可靠的任务恢复。

反过来，恢复逻辑再完善，如果没有成功保存需要的状态，也无从恢复。

---

## 三、State Persistence 与普通的 Long-term Memory 有什么区别？

前面已经学过 Long-term Memory。它同样可以通过 MySQL、Redis 或其他存储实现。

但这两种机制通常服务于不同的目的。

| 对比 | Long-term Memory | State Persistence |
| --- | --- | --- |
| 主要目的 | 以后还能利用已有信息、知识或经历 | 以后还能恢复一个正在执行的任务 |
| 典型查询 | 一个用户过去有什么偏好？ | task-001 当前执行到哪一步？ |
| 典型内容 | 事实、偏好、历史经历及来源 | 当前步骤、工作数据、等待项、尝试次数、结果 |
| 生命周期 | 取决于信息复用价值及保留规则 | 取决于任务生命周期、恢复和审计需求 |
| 恢复要求 | 相关信息被取回使用 | 状态应与任务推进条件、实际操作证据相容 |

任务结束后，其状态快照可以归档为历史记录，其中的部分内容也可能用于 Episodic Memory。

但一个尚未完成的任务即使持久化了三天，也仍然可能是 Working Memory 与 Agent State 的一部分，而不是因为「存了很久」就需要当成用户的长期偏好来处理。

另外，State Store 通常通过 taskId 精确查找任务。不必为了恢复一个任务去做向量搜索，更不需要让 LLM 从十万条 Memory 中猜测这个任务是否完成。

---

## 四、到底需要持久化哪些数据？

我们可以继续沿用 Node 072 的 AgentState 设计。

~~~json
{
  "formatVersion": 1,
  "taskId": "task-001",
  "scope": {
    "tenantId": "tenant-a",
    "userId": "user-001",
    "accountId": "account-10"
  },
  "taskSpec": {
    "campaignId": 123,
    "goal": "分析 CPA 异常",
    "currentDate": "2026-12-24",
    "previousDate": "2026-12-23",
    "timeZone": "Asia/Shanghai",
    "currency": "USD",
    "writeAllowed": false
  },
  "status": "WAITING_TOOL",
  "currentStep": "QUERY_PREVIOUS",
  "attemptCount": 1,
  "pendingRequestId": "task-001/QUERY_PREVIOUS/1",
  "workingMemory": {
    "current": {
      "spend": 152.00,
      "conversions": 10,
      "source": "report-current"
    },
    "previous": null
  },
  "resultRef": null
}
~~~

这份 JSON 是一种概念模型，并非每个项目都要采用相同字段。

我们可以按照恢复时需要回答的问题来决定保存内容：

| 恢复时的问题 | 需要保存或重新取得的信息 |
| --- | --- |
| 这是哪个任务、归属于谁？ | taskId、tenantId、userId、资源归属 |
| 任务究竟要做什么？ | goal、固定业务参数、约束及授权相关引用 |
| 已经执行到了哪里？ | status、currentStep、执行游标 |
| 已经取得哪些数据？ | Working Memory、证据引用、数据口径 |
| 是否已经发起了操作？ | pendingRequestId、operationId、请求参数或引用 |
| 可以继续尝试吗？ | 尝试次数、deadline、失败分类 |
| 是否正在等待用户批准？ | approvalId、审批状态、绑定的操作参数及有效期 |
| 是否已经完成？ | 终止状态、已接纳结果或持久化结果引用 |

注意「保存或重新取得」。

不是所有数据都要复制到状态对象里。例如用户身份和权限可能由统一认证服务管理，恢复时应重新验证当前权限，不能仅凭昨天持久化的权限快照放行。

大体积报表也可以保存稳定且可重新读取的引用。引用指向的数据必须在恢复所需的生命周期内可用，且访问仍要受到权限限制。

### 哪些对象不适合直接序列化？

Spring Boot 应用中可能存在这些对象：

~~~text
HTTP Client
数据库连接
线程池
CompletableFuture
Socket
模型 SDK Client
~~~

它们通常属于运行环境中的临时资源或正在执行的动作，而不是应当直接保存并反序列化的任务状态。

比如旧进程中的 CompletableFuture 已经不存在。新的进程需要根据 pendingRequestId、外部任务 ID、回调记录或对账策略重新理解该操作应该怎样继续。

更自然的设计是：持久化可表达任务语义的 DTO，服务启动时重新构造必要的 Runtime 和基础设施对象。

---

## 五、Checkpoint：为什么不能只在任务最后保存一次？

Checkpoint 可以理解为执行过程中的一个可恢复检查点。

例如当前有三个步骤：

~~~text
QUERY_CURRENT → QUERY_PREVIOUS → ANALYZE
~~~

如果应用只在最终报告生成以后保存任务，那么在前面任何一步重启，都可能丢失此前已经取得的信息。

我们可以在关键执行边界建立检查点：

~~~text
创建任务
  │
  ▼
[C0] READY / QUERY_CURRENT
  │ 登记待执行查询
  ▼
[C1] WAITING_TOOL / QUERY_CURRENT
  │ 获得第一个查询结果
  ▼
[C2] READY / QUERY_PREVIOUS
  │ 登记第二个查询
  ▼
[C3] WAITING_TOOL / QUERY_PREVIOUS
  │ 获得第二个查询结果
  ▼
[C4] READY / ANALYZE
  │ 报告形成并被接纳
  ▼
[C5] COMPLETED / DONE
~~~

本例中，C2 同时包含：

~~~text
currentStep = QUERY_PREVIOUS
currentMetrics = 已确认的昨天指标
previousMetrics = 尚未取得
~~~

为什么要将步骤推进和观察结果一起保存？

如果只保存步骤：

~~~text
currentStep = QUERY_PREVIOUS
currentMetrics = null
~~~

恢复后程序误以为昨天的数据已经准备好了。

如果只保存观察：

~~~text
currentStep = QUERY_CURRENT
currentMetrics = 已存在的昨天指标
~~~

程序可能再次发起已经完成的查询。

因此，这两个信息在本例中具有共同的恢复语义，应作为一个一致的状态快照提交。

同样，任务状态变成 COMPLETED 时，应保证结果本身已经可取得。如果结果存于另一个系统，需要明确结果发布与完成状态之间的可靠性协议，不能先写入 COMPLETED 再赌下一步一定能成功保存报告。

### 每次调用模型都必须持久化吗？

不一定。

若每个细微变化都持久化，通常会增加写入负担。

如果保存间隔过长，故障后又可能需要重新执行较多工作。

工程上需要考虑：

- 这段执行重做的成本。
- 它是否涉及不可轻易重复的副作用。
- 状态丢失后的业务风险。
- 是否存在异步等待或人类确认。
- 恢复所要求的精确程度。

可以在重要的业务观察被接纳、pending action 被登记、审批发生变化及任务终止时建立检查点。至于模型内部的每一个临时分析草稿，不一定值得独立保存。

---

## 六、恢复任务时，不应该只有一句「继续执行」

假设服务启动以后发现 task-001 尚未终止。

它应该根据保存状态决定动作。

| 保存状态 | 一种合理的恢复策略 |
| --- | --- |
| READY / QUERY_PREVIOUS | 已确认昨天指标，准备执行前一天查询 |
| WAITING_TOOL | 查找对应请求的结果、外部任务状态或已持久化回调；无法确认时应用专门的恢复策略 |
| WAITING_APPROVAL | 继续等待对应的有效审批；必要时检查授权、有效期和取消状态 |
| READY / ANALYZE | 用已经持久化的观察恢复分析步骤 |
| COMPLETED | 读取既有结果，不重新运行任务 |
| FAILED | 保留失败情况，按明确的重新运行策略处理 |
| CANCELLED | 不自动启动新的执行；外部未决操作仍需必要的核对 |

这也是为什么之前 Agent State 中的 status 和 currentStep 很重要。

同一个 QUERY_PREVIOUS 步骤，可以处于准备发起、等待结果或者已经失败等不同状态。单独保存一个字符串 currentStep 有时不足以恢复任务。

### 恢复后如何继续调用模型？

假设保存状态是 READY / ANALYZE。

新 Runtime 可以重新读取：

~~~text
Task Spec：原始分析目标、固定统计区间、约束
Working Memory：两个区间的已确认指标
必要的历史消息或工具证据引用
~~~

然后使用 Context Builder 重新组装模型输入。

这里并不是恢复旧进程内部的 LLM 计算过程。对于普通的模型推理接口，我们发起的是一次新的模型调用，使用已经恢复的应用数据作为输入。

需要保留原始 Tool Calling 消息时，应能恢复完整、合法的调用与结果关联。也可以在适合的场景下，根据可信的业务快照组织新的推理请求。这取决于工具协议和应用设计。

---

## 七、最难的地方：执行工具和保存 State 之间可能发生故障

这是本节中最值得深入理解的部分。

假设 Agent 即将执行一项暂停广告的写操作。

一种直觉上的实现是：

~~~java
ToolResult result = pauseCampaign(campaignId);
state.setStatus("COMPLETED");
stateStore.save(state);
~~~

这段代码存在一个危险的时间窗口。

~~~text
调用 pauseCampaign
        ↓
广告平台实际完成暂停
        ↓
Java 进程退出
        ×
尚未保存新的 State
~~~

新的服务实例读取旧的 Agent State，可能还以为暂停尚未执行。

如果它直接重新执行写操作，就可能产生重复副作用。例如重复修改、重复发送通知或重复创建业务对象。某些暂停接口本身可能具有幂等语义，但不能将所有写工具都假设成如此。

于是有人想到反过来做：

~~~java
state.setStatus("COMPLETED");
stateStore.save(state);
pauseCampaign(campaignId);
~~~

这又出现另一个问题：如果状态保存成功之后、工具执行之前退出，系统会错误地记录任务完成，但真实业务操作没有发生。

这说明普通的本地数据库事务不能直接将任意远程 HTTP 调用和本地状态更新变成一个原子事务。

### 更合理的基本思路

在执行工具之前，先保存待执行操作的身份和参数。

~~~text
[C1] WAITING_TOOL
     operationId = op-001
     pendingRequestId = req-001
     action = PAUSE
     campaignId = 123

             ↓ 执行外部操作

[C2] 接纳可验证的结果
     status = COMPLETED（若任务完成条件满足）
     operationId = op-001
     resultRef = 已确认结果的引用
~~~

如果在两者之间发生故障，下次恢复至少知道之前存在什么未确认的操作。

但请注意：**保存 pending action 只能让不确定性能够被识别，并不能消除不确定性。**

例如 C1 保存后，进程可能尚未发出请求，也可能已经得到成功响应但还没有保存 C2。两种情况可能拥有相同的持久化状态。

### 三种实际故障窗口

| 故障位置 | 状态存储看到什么 | 外部世界可能怎样 | 恢复考虑 |
| --- | --- | --- | --- |
| C1 已保存，请求尚未发出 | WAITING_TOOL | 没有执行 | 使用明确的发起策略 |
| 请求发出，尚未取得确认 | WAITING_TOOL | 未执行、执行中或已执行 | 核对操作结果，不能凭猜测宣布成功 |
| 已取得成功响应，C2 尚未保存 | WAITING_TOOL | 已执行 | 从可信结果、外部操作记录或幂等机制恢复确认 |

这三种情况仅靠 WAITING_TOOL 本身无法区分。

真实系统可能需要结合已有的 Tool 执行记录、操作状态查询、稳定的幂等键、持久化消息、对账流程或人工处理。

对于本节的只读指标查询，经过明确校验后可以安全地重新发起一次查询。它不会修改外部广告状态。不过重新查询仍然可能产生接口成本、限流以及数据变化，因此也要控制次数、截止时间和结果新鲜度。

### 和 Node 035 的幂等性联系起来

区分下面两个标识：

~~~text
operationId = op-001
requestId   = req-001
~~~

对于同一次逻辑写操作的合法重试：

~~~text
第一次尝试：operationId = op-001, requestId = req-001
第二次尝试：operationId = op-001, requestId = req-002
~~~

operationId 或与之映射的稳定 Idempotency Key 用于关联同一个逻辑操作，具体如何去重取决于执行层或下游平台的支持。requestId 用于关联某次尝试。

仅仅将 operationId 写入 State 不会自动让外部 API 具有幂等性。如果下游不支持可靠的重复请求去重，也没有能够确认原操作结果的机制，就可能需要停止自动重试并转入人工核对。

不要宣称有了 Redis 或 MySQL 就能实现所有外部工具的 exactly-once 执行。

---

## 八、实际工程如何选择 MySQL、Redis？

路线中给出的是：

~~~text
Agent
  ↓
Redis / MySQL
~~~

我们把它映射到后端应用。

### 方案一：MySQL 作为 State Store

一种简化表结构如下：

~~~sql
CREATE TABLE agent_task_state (
    task_id        VARCHAR(64) PRIMARY KEY,
    tenant_id      VARCHAR(64) NOT NULL,
    user_id        VARCHAR(64) NOT NULL,
    status         VARCHAR(32) NOT NULL,
    current_step   VARCHAR(64) NOT NULL,
    state_json     JSON NOT NULL,
    revision       BIGINT NOT NULL DEFAULT 0,
    schema_version INT NOT NULL DEFAULT 1,
    updated_at     DATETIME(6) NOT NULL,

    KEY idx_scope (tenant_id, user_id),
    KEY idx_status_updated (status, updated_at)
);
~~~

这里的 task_id 假定在整个系统内唯一。如果业务使用租户内唯一的任务 ID，需要将唯一键和所有关联查询设计成相应的复合范围。

status、current_step 使用独立列，方便任务中心和恢复调度查询。其余任务信息可以放在 JSON 中，也可以进一步按业务类型规范化存储。

如果某个状态字段既出现在独立列中，也出现在 JSON 中，二者必须在同一次一致性更新中维护，或者明确其中一个是权威字段，防止读取产生歧义。

例如可以使用：

~~~sql
UPDATE agent_task_state
SET status = ?,
    current_step = ?,
    state_json = ?,
    revision = revision + 1,
    updated_at = ?
WHERE task_id = ?
  AND tenant_id = ?
  AND user_id = ?
  AND revision = ?;
~~~

应用还需要根据可信身份与当前资源授权决定允许哪些更新。revision 条件是乐观并发控制的入门示意：只有仍然基于所读取版本的更新才允许按此规则提交。更新影响 0 行时应重新读取并判断任务是否存在、权限或状态是否变化，不是无条件覆盖。

本节先建立持久化和并发保护的直觉。下一节会区分状态记录修订号与状态结构版本。

MySQL 比较适合需要较明确持久化、事务更新、任务列表查询和较长期任务管理的场景。其实际故障恢复能力仍取决于数据库配置、复制、备份和运行环境。

### 方案二：Redis 作为 State Store

例如以任务为单位保存：

~~~text
Key:
agent:state:tenant-a:task-001

Value:
完整状态快照（例如 JSON）
~~~

通过简单的读写接口可以理解其基本用法：

~~~text
保存：
SET agent:state:tenant-a:task-001 <state>

读取：
GET agent:state:tenant-a:task-001
~~~

这只是逻辑示意。实际代码需要安全地序列化、校验和控制写入。

Redis 很适合低延迟的数据访问、任务协调和暂时状态等场景。如果要将其作为唯一可恢复的任务存储，还要明确其持久化策略、同步与故障切换机制、内存淘汰策略及可接受的数据丢失窗口。

不能因为 Redis 数据能设置过期时间，就直接给所有未完成任务随意配置一个短 TTL。如果任务正在等待用户确认，Key 先过期，恢复所需信息可能全部丢失。

同样，一个 SET 操作不等于完整的读改写并发安全。两个 Runtime 读取相同旧值，再先后 SET，可能发生丢失更新。需要按设计使用受控的原子条件更新、事务或其他适当的并发机制。

### 是否应该同时使用 Redis 和 MySQL？

不一定。

| 需求 | 可以优先考虑 |
| --- | --- |
| 一次短时间调用，不要求重启恢复 | JVM 内对象 |
| 本地学习，观察跨进程状态保存 | 本地文件 |
| 比较可靠的任务持久化、查询和审计需求 | MySQL 等持久存储 |
| 低延迟协调、缓存、短期状态 | Redis 等 |
| 既需要持久任务记录，又有高频访问需求 | 明确权威存储，再按需增加缓存或协调组件 |

在组合方案中，应先确定哪个存储是 State 的权威来源，以及 Redis 缓存与 MySQL 状态不一致时如何处理。不能默认为双写成功，更不能让恢复逻辑在两个来源之间随意选择看起来更新的那个。

---

## 九、Java 21 实验：真正跨进程保存与恢复

前面的 Java 示例主要在同一个 JVM 中观察 State 变化。

本节进一步使用 Java 标准库实现一个 FileStore。它会将 AgentState 映射为 properties 文件，并在不同 Java 进程之间加载。

为什么这里没有直接接 Redis 或 MySQL？

因为本节想先验证一种与存储产品无关的能力：**旧 Runtime 已经消失，新 Runtime 能否依靠持久化数据理解任务的执行位置。**

本地文件已经足以验证这一点，且不要求安装数据库或项目依赖。

注意实验边界：

- 单个任务、单写者，依次运行命令，不支持多个进程同时更新一个文件。
- 只读模拟工具，可以有限次数地重新发起查询。
- 固定一个任务身份、两个日期、USD 和相同统计口径；只取正转化数的两份模拟报表。真实业务中的零转化是有效观察，应区别于缺失，CPA 此时不可按通常公式计算。
- 使用 properties 而不是 JSON，只是为了不引入外部库。
- 写入临时文件后尝试原子替换；未做 fsync 或目录同步，不保证断电级数据耐久性，也不模拟磁盘损坏。
- 不使用 Java 原生对象序列化或直接反序列化不可信对象，只解析明确字段及类型。
- 用确定的模拟数据和固定报告生成代替真实广告 API 与 LLM。

### 1. 完整代码

创建 `StatePersistenceDemo.java`：

~~~java
import java.io.*;
import java.math.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.Properties;

public class StatePersistenceDemo {

    enum Status { READY, WAITING_TOOL, COMPLETED, FAILED }
    enum Step { QUERY_CURRENT, QUERY_PREVIOUS, ANALYZE, DONE }

    // 固定身份与业务参数，仅用于本地实验。
    record TaskSpec(String taskId, String tenantId, String userId,
                    String accountId, long campaignId, LocalDate date) {}

    static final TaskSpec SPEC = new TaskSpec(
            "task-001", "tenant-a", "user-001", "account-10",
            123, LocalDate.of(2026, 12, 24));

    static final int MAX_ATTEMPTS = 2;

    record Observation(BigDecimal spend, long conversions, String source) {
        Observation {
            if (spend == null || spend.signum() < 0 || conversions <= 0
                    || source == null || source.isBlank()) {
                throw new IllegalArgumentException("invalid observation");
            }
        }

        BigDecimal cpa() {
            return spend.divide(BigDecimal.valueOf(conversions),
                    2, RoundingMode.HALF_UP);
        }
    }

    record State(TaskSpec task, Status status, Step step,
                 int attempts, String pending,
                 Observation current, Observation previous,
                 String report) {
        State {
            boolean waiting = status == Status.WAITING_TOOL;
            boolean query = step == Step.QUERY_CURRENT
                    || step == Step.QUERY_PREVIOUS;

            if (attempts < 0 || attempts > MAX_ATTEMPTS
                    || waiting != (pending != null)
                    || (waiting && (!query || attempts == 0
                        || !pending.equals(requestId(task, step, attempts))))
                    || (status == Status.COMPLETED) != (step == Step.DONE)
                    || (status == Status.COMPLETED) != (report != null)
                    || (report != null && report.isBlank())
                    || (status == Status.READY && query
                        && attempts >= MAX_ATTEMPTS)
                    || (!query && attempts != 0)
                    || (step == Step.QUERY_CURRENT
                        && (current != null || previous != null))
                    || (step == Step.QUERY_PREVIOUS
                        && (current == null || previous != null))
                    || (!query && (current == null || previous == null))) {
                throw new IllegalArgumentException("invalid checkpoint");
            }
        }
    }

    static String requestId(TaskSpec task, Step step, int attempt) {
        return task.taskId() + "/" + step + "/" + attempt;
    }

    static class FileStore {
        private final Path file;

        FileStore(Path dir) throws IOException {
            Files.createDirectories(dir);
            file = dir.resolve("state.properties");
        }

        boolean exists() {
            return Files.exists(file);
        }

        void save(State s) throws IOException {
            Properties p = new Properties();
            p.setProperty("format", "1");
            p.setProperty("taskId", s.task().taskId());
            p.setProperty("tenantId", s.task().tenantId());
            p.setProperty("userId", s.task().userId());
            p.setProperty("accountId", s.task().accountId());
            p.setProperty("campaignId", Long.toString(s.task().campaignId()));
            p.setProperty("date", s.task().date().toString());
            p.setProperty("status", s.status().name());
            p.setProperty("step", s.step().name());
            p.setProperty("attempts", Integer.toString(s.attempts()));
            if (s.pending() != null) p.setProperty("pending", s.pending());
            if (s.report() != null) p.setProperty("report", s.report());
            putObservation(p, "current", s.current());
            putObservation(p, "previous", s.previous());

            // 完整写入同一目录的临时文件，再尝试原子替换。
            Path temp = Files.createTempFile(file.getParent(), "state-", ".tmp");

            try {
                try (OutputStream out = Files.newOutputStream(temp)) {
                    p.store(out, "Agent checkpoint");
                }
                Files.move(temp, file,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
        }

        State load(TaskSpec expected) throws IOException {
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(file)) {
                p.load(in);
            }

            if (!"1".equals(required(p, "format"))) {
                throw new IllegalArgumentException("unsupported format");
            }

            TaskSpec task = new TaskSpec(
                    required(p, "taskId"), required(p, "tenantId"),
                    required(p, "userId"), required(p, "accountId"),
                    Long.parseLong(required(p, "campaignId")),
                    LocalDate.parse(required(p, "date")));

            // 模拟可信任务标识、所属范围与固定参数核验。
            if (!expected.equals(task)) {
                throw new IllegalArgumentException("task scope mismatch");
            }

            return new State(task,
                    Status.valueOf(required(p, "status")),
                    Step.valueOf(required(p, "step")),
                    Integer.parseInt(required(p, "attempts")),
                    p.getProperty("pending"),
                    readObservation(p, "current"),
                    readObservation(p, "previous"),
                    p.getProperty("report"));
        }

        static String required(Properties p, String key) {
            String value = p.getProperty(key);
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("missing " + key);
            }
            return value;
        }

        static void putObservation(Properties p, String key, Observation o) {
            if (o == null) return;
            p.setProperty(key + ".spend", o.spend().toPlainString());
            p.setProperty(key + ".conversions", Long.toString(o.conversions()));
            p.setProperty(key + ".source", o.source());
        }

        static Observation readObservation(Properties p, String key) {
            if (!p.containsKey(key + ".spend")
                    && !p.containsKey(key + ".conversions")
                    && !p.containsKey(key + ".source")) {
                return null;
            }
            return new Observation(
                    new BigDecimal(required(p, key + ".spend")),
                    Long.parseLong(required(p, key + ".conversions")),
                    required(p, key + ".source"));
        }
    }

    static State beginQuery(State s) {
        if (s.status() != Status.READY
                || (s.step() != Step.QUERY_CURRENT
                    && s.step() != Step.QUERY_PREVIOUS)
                || s.attempts() >= MAX_ATTEMPTS) {
            throw new IllegalStateException("cannot start query");
        }

        int attempt = s.attempts() + 1;
        return new State(s.task(), Status.WAITING_TOOL, s.step(),
                attempt, requestId(s.task(), s.step(), attempt),
                s.current(), s.previous(), null);
    }

    static State acceptResult(State s, String request, Observation data) {
        if (s.status() != Status.WAITING_TOOL
                || !s.pending().equals(request) || data == null) {
            throw new IllegalStateException("unmatched result");
        }

        boolean current = s.step() == Step.QUERY_CURRENT;
        return new State(s.task(), Status.READY,
                current ? Step.QUERY_PREVIOUS : Step.ANALYZE,
                0, null,
                current ? data : s.current(),
                current ? s.previous() : data, null);
    }

    static State recoverPendingRead(State s) {
        if (s.status() != Status.WAITING_TOOL) return s;

        // 仅适用于本例的只读查询，且旧执行进程已经停止。
        Status next = s.attempts() < MAX_ATTEMPTS
                ? Status.READY : Status.FAILED;

        System.out.println("UNRESOLVED: " + s.pending() + " -> " + next);
        return new State(s.task(), next, s.step(), s.attempts(),
                null, s.current(), s.previous(), null);
    }

    static Observation fakeQuery(State waiting) {
        System.out.println("TOOL: " + waiting.pending());
        return waiting.step() == Step.QUERY_CURRENT
                ? new Observation(new BigDecimal("152.00"), 10, "report-current")
                : new Observation(new BigDecimal("110.00"), 11, "report-previous");
    }

    static State query(FileStore store, State ready, boolean interrupt)
            throws IOException {
        State waiting = beginQuery(ready);
        store.save(waiting); // 工具执行之前持久化待执行信息。

        Observation result = fakeQuery(waiting);

        if (interrupt) {
            // 模拟工具结果已取得但新的 checkpoint 尚未提交时退出。
            System.out.println("INTERRUPTED before result checkpoint");
            return waiting;
        }

        State next = acceptResult(waiting, waiting.pending(), result);
        store.save(next); // 观察与步骤共同成为一个新的 checkpoint。
        return next;
    }

    static State finish(State s) {
        if (s.status() != Status.READY || s.step() != Step.ANALYZE) {
            throw new IllegalStateException("not ready to analyze");
        }

        String report = "Current CPA=" + s.current().cpa()
                + ", previous CPA=" + s.previous().cpa();

        // 固定程序生成模拟报告，不调用 LLM。
        return new State(s.task(), Status.COMPLETED, Step.DONE,
                0, null, s.current(), s.previous(), report);
    }

    static void print(State s) {
        System.out.println("STATE: " + s.status() + "/" + s.step()
                + ", attempts=" + s.attempts());
        if (s.report() != null) System.out.println("REPORT: " + s.report());
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("usage: <dir> start|interrupt|resume");
        }
        FileStore store = new FileStore(Path.of(args[0]));

        switch (args[1]) {
            case "start" -> {
                if (store.exists()) {
                    throw new IllegalStateException("checkpoint already exists");
                }
                State s = new State(SPEC, Status.READY, Step.QUERY_CURRENT,
                        0, null, null, null, null);
                store.save(s);
                print(query(store, s, false));
            }
            case "interrupt" -> {
                State s = store.load(SPEC);
                if (s.status() == Status.WAITING_TOOL) {
                    s = recoverPendingRead(s);
                    store.save(s);
                }
                if (s.status() != Status.READY || s.step() != Step.QUERY_PREVIOUS) {
                    throw new IllegalStateException("not ready for interruption");
                }
                print(query(store, s, true));
            }
            case "resume" -> {
                State s = store.load(SPEC);
                print(s);

                if (s.status() == Status.WAITING_TOOL) {
                    s = recoverPendingRead(s);
                    store.save(s);
                }

                while (s.status() == Status.READY) {
                    if (s.step() == Step.ANALYZE) {
                        s = finish(s);
                        store.save(s);
                    } else {
                        s = query(store, s, false);
                    }
                }
                print(s);
            }
            default -> throw new IllegalArgumentException("unknown command");
        }
    }
}
~~~

### 2. 第一个进程：完成当前指标查询并保存

在 Java 21 环境运行：

~~~shell
java StatePersistenceDemo.java demo-flow start
~~~

输出：

~~~text
TOOL: task-001/QUERY_CURRENT/1
STATE: READY/QUERY_PREVIOUS, attempts=0
~~~

此时程序退出，JVM 已经不存在。

查看 demo-flow/state.properties，忽略 Properties 自带的注释，可以看到类似：

~~~properties
format=1
taskId=task-001
tenantId=tenant-a
userId=user-001
accountId=account-10
campaignId=123
date=2026-12-24
status=READY
step=QUERY_PREVIOUS
attempts=0
current.spend=152.00
current.conversions=10
current.source=report-current
~~~

这份文件即一个可恢复检查点。

### 3. 第二个进程：模拟发生在工具结果之后的中断

~~~shell
java StatePersistenceDemo.java demo-flow interrupt
~~~

输出：

~~~text
TOOL: task-001/QUERY_PREVIOUS/1
INTERRUPTED before result checkpoint
STATE: WAITING_TOOL/QUERY_PREVIOUS, attempts=1
~~~

这个独立 Java 进程先加载之前的检查点，保存第二个查询的等待项，然后调用模拟工具取得结果。

interrupt 参数让程序在保存成功的观察结果之前直接退出。本例是受控的正常退出，用来模拟这个故障窗口，而不是实际对 operating system 进程执行强制 kill。

文件中仍然有：

~~~properties
status=WAITING_TOOL
step=QUERY_PREVIOUS
attempts=1
pending=task-001/QUERY_PREVIOUS/1
current.spend=152.00
current.conversions=10
current.source=report-current
~~~

previous 相关字段尚未保存。这意味着新进程不能声称此前的历史查询结果已经被接纳。

### 4. 第三个进程：恢复任务

~~~shell
java StatePersistenceDemo.java demo-flow resume
~~~

输出：

~~~text
STATE: WAITING_TOOL/QUERY_PREVIOUS, attempts=1
UNRESOLVED: task-001/QUERY_PREVIOUS/1 -> READY
TOOL: task-001/QUERY_PREVIOUS/2
STATE: COMPLETED/DONE, attempts=0
REPORT: Current CPA=15.20, previous CPA=10.00
~~~

新 Runtime 不再执行 QUERY_CURRENT。

它保留之前已经持久化的 current observation，只将未确认的前一天查询按本例的只读恢复策略重新执行一次。

重试采用新的请求关联：

~~~text
第一次：task-001/QUERY_PREVIOUS/1
第二次：task-001/QUERY_PREVIOUS/2
~~~

新的查询结果与下一执行步骤作为一份新的状态快照共同保存。

最后，报告也与 COMPLETED 状态保存到同一文件中。

### 5. 第四个进程：再次恢复已经完成的任务

~~~shell
java StatePersistenceDemo.java demo-flow resume
~~~

输出：

~~~text
STATE: COMPLETED/DONE, attempts=0
REPORT: Current CPA=15.20, previous CPA=10.00
STATE: COMPLETED/DONE, attempts=0
REPORT: Current CPA=15.20, previous CPA=10.00
~~~

没有任何 TOOL 输出。这说明它读取的是已完成结果，而不是从头重新执行任务。

输出出现两次，是因为 demo 分别打印载入时和执行结束时的快照。实际业务接口通常只需返回一次结果。

### 6. 额外实验：恢复时不能重新计算重试次数

使用一个新的目录：

~~~shell
java StatePersistenceDemo.java demo-exhausted start
java StatePersistenceDemo.java demo-exhausted interrupt
java StatePersistenceDemo.java demo-exhausted interrupt
java StatePersistenceDemo.java demo-exhausted resume
~~~

第二次 interrupt 会恢复前一次未确认的只读请求并尝试第二次查询，然后再次在保存结果前退出。

最后一次 resume 的输出：

~~~text
STATE: WAITING_TOOL/QUERY_PREVIOUS, attempts=2
UNRESOLVED: task-001/QUERY_PREVIOUS/2 -> FAILED
STATE: FAILED/QUERY_PREVIOUS, attempts=2
~~~

说明跨 JVM 重启以后，应用仍然知道这个步骤已经尝试了两次。不能因为 Runtime 是新创建的，就将尝试次数清零。

如果需要重新运行整项任务，应设计明确的重新运行策略，通常拥有新的运行身份或经过校验的恢复流程，而不是偷偷修改旧任务的终止状态。

### 7. 正常恢复，不需要发生故障

也可以使用新目录：

~~~shell
java StatePersistenceDemo.java demo-direct start
java StatePersistenceDemo.java demo-direct resume
~~~

后续进程直接从 READY / QUERY_PREVIOUS 继续，查询前一天数据后完成报告。

### 8. 实际验证结果

本节示例已使用 Java 21 在多个独立进程中实际运行。正常恢复、中断后恢复、重复恢复已完成任务、尝试次数耗尽四种流程均符合预期。另外复制已完成快照，分别修改格式版本为不支持的值、替换 tenantId、移除 previous.spend，三个异常快照均被拒绝且未执行模拟 Tool。

没有接入真实 LLM、Redis、MySQL 或广告 API，也未进行强制进程终止、断电、并发写入及分布式故障测试。

### 9. 如何运行这些实验

使用 IDEA 时，可以把同一文件的 main 配置为不同的 Program arguments：

~~~text
demo-flow start
demo-flow interrupt
demo-flow resume
~~~

每次运行应退出上一进程，使用相同的工作目录。重新实验时使用新的 demo 目录，不要覆盖原本仍有价值的检查点。

在真实系统中，State Store 通常由 Spring Service、Repository 等组件实现，而不是让用户自己选择文件路径。本实验选择命令行参数只是为了方便独立观察多个进程。

---

## 十、把 Java 示例拆成三个真正重要的部分

### 1. State：可恢复的任务数据

State record 存储任务的固定参数、运行状态、当前步骤、尝试次数、等待项、已取得的两个观察和最终报告。

它的构造方法检查一些基本不变量，例如：

~~~text
WAITING_TOOL 必须存在匹配的 pending 请求。
QUERY_PREVIOUS 必须已经获得 current 观察。
ANALYZE 必须具有两个观察。
COMPLETED 必须具有报告并处于 DONE。
~~~

这可以防止读取一份字段组合明显不合理的快照就继续执行。

生产环境需要更全面的状态校验、完整性保护、合理的存储访问权限，以及对异常或不支持的快照的处理策略。校验不通过时不应直接将其当作新任务重新开始。

### 2. FileStore：保存与加载边界

FileStore 负责将 State 映射为 properties，并读取与校验固定格式的数据。

~~~java
store.save(waiting);

Observation result = fakeQuery(waiting);

State next = acceptResult(waiting, waiting.pending(), result);
store.save(next);
~~~

这四行表达了一个核心思想：工具执行前保存未决信息，得到可靠结果后再保存新的确认状态。

文件通过同目录临时文件写入后调用原子移动，尽量避免程序读取到只写了一半的新快照。在不支持该移动方式或替换失败的文件系统上，示例会抛出异常，不会静默降级成不安全的覆盖方式。它没有提供完整的数据库级事务、跨线程并发控制、备份和断电保证。

### 3. Runtime Recovery：恢复策略

~~~java
if (s.status() == Status.WAITING_TOOL) {
    s = recoverPendingRead(s);
    store.save(s);
}
~~~

recoverPendingRead() 采用了一个明确的实验前提：旧执行进程已停止，本任务只涉及适合有限重试的模拟只读查询。

因此无法确认的查询可以根据已持久化的计数转回 READY，或在耗尽上限后进入 FAILED。

在生产项目中，WAITING_TOOL 可能表示远端仍在运行，或有可靠的异步结果等待接纳。不能仅凭恢复进程读到了 WAITING_TOOL 就马上发起新操作。需要检查协调状态、请求期限、外部任务状态以及是否已经存在对应结果。

这个实验通过真实跨进程保存来验证恢复思路，没有实现远端执行与对账能力。

---

## 十一、多个服务实例同时恢复一个任务怎么办？

假设 Spring Boot 服务采用多实例部署。

两个实例同时发现 task-001 还没结束。

~~~text
Instance A 读取 State: READY / QUERY_PREVIOUS
Instance B 读取 State: READY / QUERY_PREVIOUS

A 发起查询
B 也发起查询
~~~

即使两者都使用 MySQL 或 Redis，仍然可能重复执行同一任务步骤。

甚至还可能发生：

~~~text
A 已经保存了更进一步的状态。
B 使用之前读取的旧状态进行更新。
最终 B 覆盖了 A 的有效结果。
~~~

因此，持久化系统还需要考虑：

- 当前任务由谁拥有执行权？
- 同一个任务的更新如何避免旧状态覆盖？
- 当前持有者异常时，怎样使合法的新执行器接管？
- 过期持有者是否可能在接管后继续产生外部副作用？

乐观锁、数据库原子状态更新、任务租约、队列消费和 fencing（隔离过期持有者）等机制可以用于不同环节。

例如使用 revision 进行条件更新，可以避免基于旧数据无条件提交新状态，但它本身不保证外部写工具只执行一次。即使旧执行器最终写入 State 失败，它也可能已经调用了外部 API。

所以执行权控制、状态并发控制和工具幂等性是相互关联但不同的问题。

本节只建立这个认知，不实现多实例分布式调度。本节文件实验必须保持同一任务只有一个正在运行的写入者。

---

## 十二、常见误区

### 误区一：History 已经保存，所以 State 一定可以恢复

History 可以提供背景和证据，但不一定包含完整的执行状态、未确认操作、关联 ID 或重试规则。

有些系统采用完整且经过严格设计的事件日志来恢复任务，这是另一种有效方案。但简单的聊天消息列表不天然具有这些属性。

### 误区二：把 Java Thread 保存起来

线程、Future、连接等运行时对象无法仅靠普通序列化恢复旧进程的执行栈。

应该保存业务任务的可恢复描述，并让新的 Runtime 重新创建合适的执行环境。

### 误区三：只要数据库中存在任务，就能继续从最后一步开始

要根据状态语义判断该等待、重试、接纳已有结果、核对外部操作，还是停止。特别是有副作用的 Tool Call，不能单凭最后的 currentStep 盲目执行。

### 误区四：存入 Redis 后就永远不会丢失

Redis 的实际持久能力取决于配置、故障切换、淘汰、过期策略等多个因素。

MySQL 也不能仅靠产品名称担保永远不丢数据。选择存储时必须结合具体的耐久性与恢复目标。

### 误区五：发生恢复错误就重新创建整个任务

这可能让原任务已经执行的操作再次发生。无法解析、权限异常、结果不确定等问题应被明确识别与处理，不能自动清空历史并从头执行。

---

## 十三、自测与学习完成标准

### 问题 1

任务已经把 12-24 的指标写入数据库，但 currentStep 没有从 QUERY_CURRENT 推进到 QUERY_PREVIOUS。服务重启后可能发生什么？

<details>
<summary>参考答案</summary>

如果执行器仅依赖 currentStep，可能再次执行已经完成的查询。反过来，如果只推进步骤但没有保存指标，就可能尝试使用缺失数据。应根据业务约定将有效观察和步骤推进作为一致的恢复检查点提交。

</details>

### 问题 2

为什么保存 WAITING_TOOL 并不能证明外部工具已经开始执行？

<details>
<summary>参考答案</summary>

因为后续请求可能尚未发出就发生故障，也可能已经发送、执行甚至成功返回但还未保存新的状态。WAITING_TOOL 表示存在尚未被可靠接纳结果的待执行或未决操作。需要结合实际操作记录和恢复策略判断。

</details>

### 问题 3

一个扣款或创建 Campaign 的 Tool 响应超时，系统为何不能像本节 Java 示例那样直接重新执行？

<details>
<summary>参考答案</summary>

本节只读查询不产生广告业务修改。写操作可能在超时前已真实执行，重复调用可能产生重复副作用。必须结合稳定的业务幂等身份、平台结果确认、业务执行记录、对账或人工处理等机制，不能根据未知结果盲目重试。

</details>

### 问题 4

文件实验使用原子替换写入 State，是不是说明任何系统故障下文件都不会丢失？

<details>
<summary>参考答案</summary>

不是。原子替换主要帮助防止旧快照与新快照在替换过程中呈现部分内容。真正的断电级耐久性、文件系统行为、硬件故障、目录同步、备份等属于其他问题。示例没有实现这些保证。

</details>

### 问题 5

任务恢复以后，LLM 是不是在继续之前被中断的那一次推理？

<details>
<summary>参考答案</summary>

通常不是。这里恢复的是 Agent 应用的任务状态。应用使用保存的 Working Memory、必要的 History、工具证据和任务目标重新构造 Context，发起新的模型请求。

</details>

### 问题 6

为什么同一个任务不能由多个执行器无条件同时恢复？仅使用数据库乐观锁能保证工具不重复执行吗？

<details>
<summary>参考答案</summary>

多个执行器可能读取同一个旧状态并重复触发执行。条件更新可以降低旧状态覆盖的问题，但不能撤销已经发生的外部副作用。还需要执行权控制、请求关联及工具层幂等或可靠确认机制。

</details>

### 本节完成标准

- 能解释 State Persistence 和 Recovery / Resume 的区别。
- 能从一个任务需求推导出哪些数据需要保存，并说明哪些信息应当在恢复时重新验证。
- 能为查询、异步等待、审批和任务完成设计一致的 Checkpoint。
- 能根据 READY、WAITING_TOOL、COMPLETED 等状态推演恢复动作。
- 理解工具执行与状态保存之间的故障窗口，知道为什么持久化不能代替幂等性。
- 理解 MySQL、Redis 与本地文件在任务状态保存中的不同适用条件。
- 可以阅读或运行本节 Java 示例，观察多个独立 JVM 如何共享一份持久化任务状态。

---

## 十四、下一节：State Version

现在我们能够将状态保存并重新读取。

但如果未来的 Java 代码改变了呢？

例如旧版本保存的是：

~~~json
{
  "currentStep": "QUERY_PREVIOUS",
  "retryCount": 1
}
~~~

新版本将该步骤拆为多个步骤，并将 retryCount 改成明确含义的 attemptCount：

~~~json
{
  "schemaVersion": 2,
  "currentStep": "QUERY_HISTORY_METRICS",
  "attemptCount": 2
}
~~~

如果新版本直接读取旧数据，就可能产生字段缺失、含义变化或者无法恢复到正确步骤的问题。

还有一种不同的变化：同一个任务快照在不断更新，多个执行器需要区分自己读取的是否仍然是最新修订。

下一节 Node 074「State Version」将进一步讨论状态结构版本、兼容与迁移，并区分它和并发更新所需的状态修订号。
