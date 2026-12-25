# 070-1 - Episodic Memory 到底是什么？

> Node 070 · Phase 4：Memory / Context / State
>
> 上一节我们学习了如何记住事实，比如「账户 123 属于 Google Ads」「用户习惯使用 Java 21」。
>
> 这一节我们处理一种不同的信息：某一次任务中究竟发生过什么。
>
> 学完这一节，你应当能够解释为什么 Agent 明明记得昨天暂停过 Campaign，今天却仍然需要查询 Campaign 的实时状态。

---

## 一、昨天做过什么，和今天是什么状态，是两个问题

假设我们正在开发一个广告投放 Agent。

以下所有账户、Campaign、任务、时间和返回结果都是教学用的虚构数据。

12 月 24 日上午，用户和 Agent 有这样一次对话：

~~~text
User:
Campaign 123 的 CPA 太高了，帮我暂停一下。

Agent:
我查询到 Campaign 123 当前处于 ACTIVE 状态。
确认暂停吗？

User:
确认。

Agent:
调用 pauseCampaign Tool。
平台确认暂停成功。
~~~

下午，用户在广告平台后台手动恢复了 Campaign 123。Agent 没有参与这次操作。

到了 12 月 25 日，用户打开一个新 Session：

~~~text
User:
昨天我们暂停过哪些 Campaign？123 现在还暂停着吗？
~~~

先不要考虑 LLM 怎么回答。站在 Java 后端开发者的角度，思考这句话需要哪些数据。

问题一：「昨天我们暂停过哪些 Campaign？」

我们需要查询昨天已经发生的操作。至少要知道操作对象、时间、执行者以及执行结果。

问题二：「123 现在还暂停着吗？」

我们需要查询广告平台或其他可信的实时业务状态来源。

如果我们只保存一个字段：

~~~json
{
  "campaignId": 123,
  "status": "PAUSED"
}
~~~

那么第二天 Agent 可能把昨天的状态误认为今天的状态，甚至完全不知道后面发生过恢复操作。

如果我们只保留最新状态：

~~~json
{
  "campaignId": 123,
  "status": "ACTIVE"
}
~~~

它又无法回答昨天是否暂停过这个 Campaign。

这就是本节要解决的问题。

**我们既需要知道过去发生过什么，也需要知道当前世界是什么样的。这是两种不同的查询需求。**

---

## 二、什么是 Episodic Memory？

Episodic Memory 通常译为「情景记忆」或「情节记忆」。这个概念来自认知心理学，强调对具体经历和事件的记忆，例如什么时候做了什么、当时发生了什么。

在 Agent 应用工程中，我们可以借用这个概念，将 Episodic Memory 理解为：

> 系统保存的、能够在未来任务中被取回和利用的历史事件或经历。

它可以来自用户的对话，也可以来自 Agent 的 Tool Call、任务执行结果、用户反馈或其他可信业务系统的事件。

例如：

| 历史信息 | 将来可能支持的任务 |
| --- | --- |
| 昨天 Agent 暂停了 Campaign 123，平台确认成功 | 回顾昨天做过的操作 |
| 上次查询 Google Ads 报表时，接口超时 | 排查同类任务为什么曾失败 |
| 上周用户拒绝了批量修改预算的方案 | 避免无依据地重复提出相同方案 |
| 上次修改 budget 校验逻辑后，测试通过 | 让 Coding Agent 理解项目的变更经历 |
| 某次调研任务只完成了一半 | 帮助重新检查是否还有遗漏 |

请注意，Agent 并不是像人一样亲身「经历」了这些事情。

底层仍然是应用程序记录信息、保存数据、取回相关记录、将其组织进 Context，然后由模型理解和使用这些记录。

如果新 Session 调用 LLM 时没有提供任何历史事件，模型不会自动获得这些记忆。即使数据库中存在完整的记录，它也需要经过检索、工具查询或其他输入组装机制才能被模型利用。

---

## 三、结合前七节，重新理解 Memory 的几条维度

前面我们已经学习了多种 Memory。它们并不是一组完全互斥的分类。

| 概念 | 它讨论的主要问题 | 例子 |
| --- | --- | --- |
| History | 原始交互中发生过什么？ | 完整的聊天和 Tool 消息 |
| Short-term Memory | 近期保留哪些交互？ | 最近 10 条消息或完整交互组 |
| Token Window Memory | 如何在 Token 预算内选取历史？ | 最近 8,000 Token |
| Summary Memory | 如何压缩已有信息？ | 一段旧任务经过的摘要 |
| Long-term Memory | 哪些信息跨 Session 保留？ | 下周还能够取回的任务经历 |
| Semantic Memory | 保存的内容属于什么事实或知识？ | Campaign 123 属于账户 A |
| Episodic Memory | 保存的内容描述什么具体经历？ | 昨天 Agent 暂停过 Campaign 123 |

同一个信息完全可以同时落在多个维度上。

例如：

~~~text
2026-12-24，Agent 完成了 Campaign 123 的暂停任务，
当时的平台返回结果为 PAUSED。
~~~

它描述的是一次具体经历，因此属于 Episodic Memory。

如果这条记录保存了一个月，仍能被新的 Session 查询，那么它也是长期记忆。

如果这句话是由原始 50 条消息压缩而来，那么它还采用了 Summary Memory 的存储形式。

反过来，一条近期消息中也可能包含某个事件，并不一定需要等到它跨 Session 才能讨论「情景记忆」这一内容类型。

不要为了满足术语而强制给每一种 Memory 创建一张独立的数据表。先理解数据将来怎么被查询、使用、更新和删除，再决定数据模型。

---

## 四、History、Event、Episode、Summary 有什么区别？

我们把上面的暂停任务展开。

~~~text
msg-101    用户：CPA 太高，帮我暂停 123
msg-102    Agent 发起 getCampaign Tool Call
msg-103    Tool Result：status = ACTIVE
msg-104    Agent：确认暂停吗？
msg-105    用户：确认
msg-106    Agent 发起 pauseCampaign Tool Call
msg-107    Tool Result：平台确认 status = PAUSED
msg-108    Agent：暂停成功
~~~

这是原始 History 中的一段交互。如果还记录了校验、审批、工具耗时等信息，则这些信息可能同时出现在 Trace 或 Audit Log 中。

我们可以利用可信的执行结果提取两个事件：

~~~text
event-201：用户批准了暂停 Campaign 123 的操作。
event-202：平台确认 Campaign 123 暂停成功。
~~~

我们还可以将这两个事件与输入目标组织成一次 Episode（这里指一次相对完整的任务经历）：

~~~json
{
  "episodeId": "episode-001",
  "taskId": "task-001",
  "goal": "暂停 CPA 异常的 Campaign 123",
  "eventIds": ["event-201", "event-202"],
  "outcome": "COMPLETED",
  "summary": "查询状态后取得用户确认，平台确认暂停成功。"
}
~~~

现在有三个层次：

~~~text
原始消息 / 工具日志
        │
        │ 提取明确发生的事件
        ▼
结构化 Event
        │
        │ 按 taskId 或其他业务关联组织
        ▼
Episode（一次经历）
        │
        │ 根据当前问题选择或压缩
        ▼
Context（本次模型输入中的相关历史证据）
~~~

简单的 Agent 不一定需要实现独立的 Episode 对象。一条高质量的结构化 Event 就可能足以支持历史操作回顾。

需要跨多步回顾任务时，Episode 则能提供更多上下文，例如当时的目标、执行结果、事件之间的联系。

Summary 本身只是一种压缩形式，不能替代真实的证据。摘要说「暂停成功」，但如果 Tool 实际返回超时，那么摘要可能错了。关键事件仍然应该能追溯到可信的原始记录。

### 那不就是 Audit Log 吗？

对于操作型 Agent，它们可能共享同一批底层数据。

Audit Log 更关心责任追踪、合规和审计。Trace 更关心一次调用链的执行过程、耗时、错误与 Debug。Episodic Memory 更关心这些历史记录在未来任务中有没有复用价值，以及怎样将它们取回并呈现给模型。

可以直接从已有的 Audit Log 构建只读的 Memory 视图，而不必再复制一份所有日志。也可能需要额外保存与用户偏好、任务上下文相关的 Episode。

有一点很重要：**业务审计不应依赖 LLM 有没有记住这件事。** 即使记忆索引失败或被清理，必要的业务审计仍要根据自身规则独立保留。

---

## 五、如何设计一条历史事件？

从最简单的字符串开始：

~~~text
昨天 Agent 暂停了 Campaign 123。
~~~

这个字符串对人很好理解，但对程序来说有大量不确定的信息：

- 「昨天」是相对于哪一天？使用北京时间还是 UTC？
- Campaign 123 是哪个租户、哪个账户下的对象？
- 是 Agent 发起了暂停，还是平台已经确认成功？
- 这件事由谁执行？当时是哪一次任务？
- 我们怎么证明这件事确实发生了？

因此，更适合工程系统保存的结构可以是：

~~~json
{
  "eventId": "evt-002",
  "tenantId": "tenant-a",
  "accountId": "account-10",
  "actorId": "ads-agent",
  "requestedBy": "user-001",
  "sessionId": "session-yesterday",
  "taskId": "task-001",
  "operationId": "op-pause-001",
  "campaignId": 123,
  "action": "PAUSE",
  "eventType": "CONFIRMED",
  "occurredAt": "2026-12-24T02:01:00Z",
  "recordedAt": "2026-12-24T02:01:02Z",
  "observedState": "PAUSED",
  "sourceRef": "tool-result-107"
}
~~~

这个设计只是示例，不代表每种 Agent 都应该拥有完全相同的字段。

我们逐个理解其职责：

| 字段 | 用途 |
| --- | --- |
| eventId | 唯一标识一条已经记录的事件 |
| tenantId / accountId | 事件所属的业务作用范围 |
| actorId / requestedBy | 谁执行、谁发起请求 |
| sessionId / taskId | 事件来自哪个交互或任务 |
| operationId | 将同一次逻辑操作产生的多个事件关联起来 |
| campaignId / action | 对什么对象做了什么 |
| eventType | 是请求、成功确认、明确拒绝，还是结果未知 |
| occurredAt | 这个事件在源系统中发生或被观察到的时间 |
| recordedAt | 记忆系统实际接收或保存该事件的时间 |
| observedState | 事件当时确认观察到的状态，可为空 |
| sourceRef | 指向真实 Tool Result、审计记录等证据 |

occurredAt 和 recordedAt 可能不同。比如系统昨天执行了一次任务，今天才经过消息队列补写到 Memory。

如果能够获得真正的业务生效时间，还可以独立保存 effectiveAt。不能拿我们收到响应的时间冒充平台实际生效时间。对于时间来源不明确的历史记忆，需要保留相应的不确定性。

---

## 六、不能把「尝试执行」记成「执行成功」

这是本节最重要的工程问题之一。

假设 Agent 发起以下 Tool Call：

~~~json
{
  "name": "pauseCampaign",
  "arguments": {
    "campaignId": 123
  }
}
~~~

模型产生 Tool Call，只能说明它提出了执行请求。

后续可能发生四种情况。

### Case A：请求已经发出

~~~text
10:00:00 Agent 发送暂停请求。
~~~

可以保存 REQUESTED 事件。此时并不能告诉用户暂停成功。

### Case B：平台明确返回成功

~~~text
10:00:01 平台确认 Campaign 123 状态为 PAUSED。
~~~

在这个教学案例中，可以保存 CONFIRMED 事件。真实平台如果只返回「已受理」，就应该继续通过任务状态或其他可信事实确认结果，而不是直接认定成功。

### Case C：平台明确拒绝

~~~text
10:00:01 平台返回权限不足，明确未执行。
~~~

保存 REJECTED 事件及安全的失败原因。

### Case D：请求超时

~~~text
10:00:05 HTTP 请求超时，未收到平台响应。
~~~

这时存在两种可能：平台没有执行，或者平台已经执行但响应没有成功返回。

保存 OUTCOME_UNKNOWN 事件。后续可以通过平台操作记录、查询状态或操作结果查询机制进行核对。

尤其要注意，即便后续查到 Campaign 的状态是 PAUSED，也不能无条件认定之前那个超时请求一定造成了暂停。也可能是其他用户执行了操作。需要能够关联 operationId、平台请求 ID 或其他可靠证据。

完整经历可能是：

~~~text
同一个 operationId = op-001

REQUESTED       已发送暂停请求
OUTCOME_UNKNOWN 暂时没有确认结果
CONFIRMED       后续依据可靠的操作结果核实成功
~~~

三个事件都可以保存。它们描述的是发生在不同时间的事实。

这和前面学习 Tool Error、Retry、Idempotency 时讨论过的写操作不确定性直接相关。Memory 不应该掩盖这些不确定性。

---

## 七、事件是追加，事实和状态可以被更新

上一节学习 Semantic Memory 时，我们有这样的用户偏好：

~~~text
java.version = 17
~~~

用户后来明确表示改用 Java 21。读取当前偏好时，系统应能够返回更新后的 Java 21。

现在考虑 Campaign：

~~~text
12-24 10:01   Campaign 123 暂停成功
12-24 16:00   Campaign 123 恢复成功
~~~

如果对这两条事件执行类似下面的逻辑：

~~~text
key = campaignId
value = 最后一次事件
~~~

那么恢复事件会覆盖暂停事件。我们失去了回答「昨天暂停过哪些 Campaign」所需要的历史。

更适合保存历史经历的方式是保留独立的事件：

~~~text
event-001  123  PAUSE   CONFIRMED   10:01
event-002  123  RESUME  CONFIRMED   16:00
~~~

与此同时，业务系统仍然可以维护一份最新状态：

~~~text
Campaign 123 -> ACTIVE
~~~

于是：

~~~text
历史事件记录                         当前业务状态
──────────────────                  ────────────
10:01 PAUSE CONFIRMED ────────┐
                             ├────►  Campaign 123
16:00 RESUME CONFIRMED ───────┘       status = ACTIVE
~~~

这只是帮助理解的示意图，不意味着这两条 Memory 记录必须驱动业务状态更新。真实业务状态可能由广告平台、数据库或其他业务服务独立维护，记忆系统也可能遗漏部分操作。

「以追加为主」并不等于记忆永远不可变。错误记忆需要更正，重复事件需要去重，用户删除请求和数据保留规则需要被执行。生产系统可以通过更正事件、失效标记、重新构建索引或合规删除处理这些情况。

不要直接把 Episodic Memory 当成 Event Sourcing。Event Sourcing 要求事件能够作为业务状态的权威事实来源并满足明确的重放和一致性约束，而普通 Agent Memory 往往只是为未来推理保存的一部分历史经历。

---

## 八、先有检索需求，再决定是否使用向量数据库

还是用户的问题：

~~~text
昨天我们暂停过哪些 Campaign？
~~~

这句话的关键条件很清晰：

~~~text
时间：昨天
执行范围：当前用户授权范围内的广告账户
参与者：Agent
动作：PAUSE
结果：CONFIRMED
~~~

假设当前日期是 2026-12-25，用户时区是 Asia/Shanghai。

昨天的业务时间区间为：

~~~text
[2026-12-24 00:00:00 +08:00,
 2026-12-25 00:00:00 +08:00)
~~~

转换为 UTC：

~~~text
[2026-12-23T16:00:00Z,
 2026-12-24T16:00:00Z)
~~~

左闭右开的时间区间既能包含当天的零点，也不会把第二天零点的事件算进来。

在 Java 中可以这样计算：

~~~java
ZoneId zone = ZoneId.of("Asia/Shanghai");
LocalDate date = LocalDate.of(2026, 12, 24);

Instant start = date.atStartOfDay(zone).toInstant();
Instant end = date.plusDays(1).atStartOfDay(zone).toInstant();
~~~

生产环境应从受控 Clock、用户时区或业务时区取得参考日期，并在意图中明确是「操作发起时间」「确认成功时间」还是「业务生效时间」。下面的教学示例以确认事件的 occurredAt 查询历史暂停确认。

注意不宜直接把日历日写成固定的 24 小时，某些采用夏令时的时区一天并不总是 24 小时。

对于这类问题，关系型数据库查询非常自然：

~~~sql
SELECT campaign_id, occurred_at, operation_id, source_ref
FROM agent_memory_event
WHERE tenant_id = ?
  AND account_id = ?
  AND actor_id = ?
  AND action = 'PAUSE'
  AND event_type = 'CONFIRMED'
  AND occurred_at >= ?
  AND occurred_at < ?
ORDER BY occurred_at, event_id;
~~~

如果用户只问「有哪些 Campaign」，可以在得到事件后按 Campaign 去重。但不要把同一 Campaign 的多次独立暂停操作误认为只有一个历史事件。

再考虑另一类问题：

~~~text
我们上次遇到类似这种预算校验问题，是怎样解决的？
~~~

这次用户没有明确的任务 ID、时间或错误码，很难仅靠 SQL 精确匹配。

可能需要如下检索策略：

~~~text
关键词 / 向量相似度检索
        ↓
权限、项目、业务范围过滤（候选检索时就约束）
        ↓
相关经历 / 证据匹配
        ↓
结合时间、新鲜度、结果可靠性挑选记录
~~~

这就和之前 RAG 的 Retrieval、Metadata Filter、Hybrid Search 联系起来了。

**Episodic Memory 描述的是记忆内容，SQL、关键词和向量检索描述的是找到这些内容的方法。**

这一节先掌握精确的时间和结构化查询。Node 076 会继续学习大量 Memory 的检索问题。

---

## 九、完整链路：记住一件事，再在新 Session 使用它

我们来把写入和读取放到一起看。

### 第一次 Session：写入记忆

~~~text
User 请求暂停
     ↓
Agent 决定调用 Tool
     ↓
Application 校验参数、权限、审批
     ↓
Tool 执行，取得可信结果
     ↓
业务操作记录 / 审计事件
     ↓
Memory Writer 提取必要事件
     ↓
Event Store
~~~

对于真实工具执行，可信执行层生成事件通常比事后让模型猜测发生了什么可靠。

对于用户自己讲述的经历，例如「我昨天完成了 Java 线程池学习」，系统没有独立工具证据。可以记录为 USER_REPORTED 类型的事件，并保留消息来源。

不能因为模型输出符合 JSON Schema 就认为事件真实。Schema 只保证形式满足约定，真实性仍要根据来源核对。

### 第二次 Session：读取记忆

~~~text
用户：昨天暂停过哪些 Campaign？123 现在怎么样？
     ↓
应用解析时间、业务对象、操作范围
     ↓
从可信认证与业务上下文取得权限
     ↓
查询历史事件        查询实时 Campaign 状态
     ↓                      ↓
筛选历史证据        得到当前状态
     └──────────┬───────────┘
                ↓
Context Builder 组织本次输入
                ↓
LLM 根据证据回答
~~~

实际架构中，检索可以由应用预先执行，也可以由 Agent 通过只读查询工具主动发起。

例如，可以设计两个不同的 Tool：

~~~text
searchPastOperations
  查询授权范围内的历史操作事件。

getCampaign
  查询指定 Campaign 的最新业务状态。
~~~

无论采用哪一种方式，权限都应该在 Application 或 Tool / Store 层执行，而不是要求模型看到跨租户数据之后自行保密。

---

## 十、Memory 如何真正进入 Context？

假设第二天查询得到以下信息：

~~~text
History evidence
- eventId: evt-002
- occurredAt: 2026-12-24T02:01:00Z
- actor: ads-agent
- campaignId: 123
- action: PAUSE
- outcome: CONFIRMED
- source: tool-result-107
~~~

实时查询结果是：

~~~text
Live observation
- campaignId: 123
- status: ACTIVE
- observedAt: 2026-12-25T02:00:00Z
- source: getCampaign/result-901
~~~

应用可以将这些信息按不同职责组织进本次模型输入（具体消息格式由应用和模型 API 决定）。

~~~text
[System Instructions]
你是广告投放助手。
依据可信历史证据回答历史问题。
当前状态以实时业务查询为准。
历史记录不代表新的执行授权。
证据不足时明确说明不确定性。

[Retrieved Historical Evidence]
evt-002: 12-24 10:01 +08:00，
Agent 暂停 Campaign 123，平台确认成功。

[Current Tool Evidence]
12-25 10:00 +08:00 查询 Campaign 123 -> ACTIVE。

[User]
昨天我们暂停过哪些 Campaign？123 现在还暂停着吗？
~~~

这些是教学用的逻辑分区，并非要求 API 真的支持名为 Retrieved Historical Evidence 的消息角色。Tool Result 的角色及其消息关联应遵循实际 API 的协议。

一种合理的预期回答是：

~~~text
昨天 10:01，Agent 曾成功暂停 Campaign 123。
今天 10:00 查询到它目前处于 ACTIVE（投放中）状态，
所以它现在没有处于暂停状态。
~~~

如果历史事件查询没有返回记录，比较严谨的说法是「在当前授权范围和检索到的记录中，没有找到已确认暂停的事件」，而不是断言昨天绝对没有暂停过任何 Campaign。

如果用户进一步问「是谁恢复的」，仅凭当前的 ACTIVE 状态无法回答，需要查询对应的恢复审计记录。

这也解释了为什么 History、Memory、Context 和今天的 Tool Result 不应该混在一起理解：

- History 是实际保存的原始交互记录。
- Memory 是面向后续调用保留或提取的可复用信息。
- Context 是本次模型调用实际接收到的全部输入信息，其中可以包含被选中的记忆。
- 实时 Tool Result 可以成为本次 Context 的一部分，但与过去的 Memory 有不同的时间语义。

---

## 十一、Java 21 最小实验：事件存储与时间查询

我们不写 Spring Boot 项目，不接 MySQL，也不调用真实 LLM。

这一节只用一个 Java 文件验证以下问题：

1. 同一个 Campaign 可以保留多个先后发生的事件。
2. 同一次操作的 REQUESTED 与 CONFIRMED 是两条不同事件。
3. 重复消费同一 eventId 不会产生第二条相同的记录。
4. 超时的事件不能出现在已确认成功的查询中。
5. 昨天的查询不会误纳入今天零点或其他业务范围内的事件。
6. 昨天迟到的事件仍按发生时间查询。
7. 昨天暂停成功和今天仍处于 ACTIVE 可以同时成立。

### 1. 完整代码

创建文件 `EpisodicMemoryDemo.java`：

~~~java
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class EpisodicMemoryDemo {

    enum Action { PAUSE, RESUME }

    enum EventType {
        REQUESTED, CONFIRMED, REJECTED, OUTCOME_UNKNOWN
    }

    // 实际项目应从可信认证、资源授权中取得范围。
    record ReadScope(String tenantId, String accountId) {}

    record MemoryEvent(
            String eventId,
            String tenantId,
            String accountId,
            String actorId,
            String operationId,
            long campaignId,
            Action action,
            EventType type,
            Instant occurredAt,
            Instant recordedAt,
            String sourceRef
    ) {}

    static class EventStore {
        private final Map<String, MemoryEvent> events =
                new LinkedHashMap<>();

        // 示例假定 eventId 在系统中全局唯一。
        // 返回 true 表示新增，false 表示同一事件的重复投递。
        boolean append(MemoryEvent event) {
            MemoryEvent existing = events.get(event.eventId());

            if (existing == null) {
                events.put(event.eventId(), event);
                return true;
            }

            if (!existing.equals(event)) {
                throw new IllegalArgumentException(
                        "EVENT_ID_CONFLICT: " + event.eventId());
            }

            return false;
        }

        List<MemoryEvent> confirmedPauses(
                ReadScope scope, String actorId,
                LocalDate day, ZoneId zone) {

            Instant start = day.atStartOfDay(zone).toInstant();
            Instant end = day.plusDays(1)
                    .atStartOfDay(zone).toInstant();

            return events.values().stream()
                    .filter(e -> e.tenantId().equals(scope.tenantId()))
                    .filter(e -> e.accountId().equals(scope.accountId()))
                    .filter(e -> e.actorId().equals(actorId))
                    .filter(e -> e.action() == Action.PAUSE)
                    .filter(e -> e.type() == EventType.CONFIRMED)
                    .filter(e -> !e.occurredAt().isBefore(start)
                            && e.occurredAt().isBefore(end))
                    .sorted(Comparator.comparing(MemoryEvent::occurredAt)
                            .thenComparing(MemoryEvent::eventId))
                    .toList();
        }

        int size() {
            return events.size();
        }
    }

    static MemoryEvent event(
            String id, String tenant, String account, String actor,
            String operation, long campaign, Action action, EventType type,
            String occurred, String recorded) {
        return new MemoryEvent(
                id, tenant, account, actor, operation, campaign, action,
                type, Instant.parse(occurred), Instant.parse(recorded),
                "source-" + id);
    }

    // 不依赖 java -ea，条件不成立就直接报错。
    static void check(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
        System.out.println("PASS: " + label);
    }

    public static void main(String[] args) {
        EventStore store = new EventStore();
        ReadScope scope = new ReadScope("tenant-a", "account-10");
        ZoneId zone = ZoneId.of("Asia/Shanghai");
        LocalDate yesterday = LocalDate.of(2026, 12, 24);

        // 昨天北京时间 10:00 发起暂停，10:01 确认成功。
        MemoryEvent requested = event(
                "evt-01", "tenant-a", "account-10", "ads-agent",
                "op-01", 123, Action.PAUSE, EventType.REQUESTED,
                "2026-12-24T02:00:00Z", "2026-12-24T02:00:00Z");

        MemoryEvent confirmed = event(
                "evt-02", "tenant-a", "account-10", "ads-agent",
                "op-01", 123, Action.PAUSE, EventType.CONFIRMED,
                "2026-12-24T02:01:00Z", "2026-12-24T02:01:02Z");

        store.append(requested);
        store.append(confirmed);
        check(store.size() == 2, "one operation, two events");

        check(!store.append(confirmed) && store.size() == 2,
                "duplicate delivery ignored");

        // 事件 ID 一样却具有不同内容，不能悄悄覆盖。
        try {
            store.append(event(
                    "evt-02", "tenant-a", "account-10", "ads-agent",
                    "op-01", 999, Action.PAUSE, EventType.CONFIRMED,
                    "2026-12-24T02:01:00Z", "2026-12-24T02:01:02Z"));
            throw new AssertionError("expected event ID conflict");
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage().startsWith("EVENT_ID_CONFLICT"),
                    "conflicting event rejected");
        }

        // 昨天下午 16:00，运营人员手动恢复。
        store.append(event(
                "evt-03", "tenant-a", "account-10", "operator",
                "op-02", 123, Action.RESUME, EventType.CONFIRMED,
                "2026-12-24T08:00:00Z", "2026-12-24T08:00:01Z"));

        // 超时，没有确认暂停成功。
        store.append(event(
                "evt-04", "tenant-a", "account-10", "ads-agent",
                "op-03", 456, Action.PAUSE, EventType.OUTCOME_UNKNOWN,
                "2026-12-24T03:00:00Z", "2026-12-24T03:00:01Z"));

        // 明确拒绝的操作。
        store.append(event(
                "evt-05", "tenant-a", "account-10", "ads-agent",
                "op-04", 457, Action.PAUSE, EventType.REJECTED,
                "2026-12-24T03:01:00Z", "2026-12-24T03:01:01Z"));

        // 昨天的 00:00，第二天才补录。
        store.append(event(
                "evt-06", "tenant-a", "account-10", "ads-agent",
                "op-05", 789, Action.PAUSE, EventType.CONFIRMED,
                "2026-12-23T16:00:00Z", "2026-12-25T01:00:00Z"));

        // 今天的 00:00，不属于昨天。
        store.append(event(
                "evt-07", "tenant-a", "account-10", "ads-agent",
                "op-06", 222, Action.PAUSE, EventType.CONFIRMED,
                "2026-12-24T16:00:00Z", "2026-12-24T16:00:01Z"));

        // 别的租户，以及本租户下未授权的另一个账户。
        store.append(event(
                "evt-08", "tenant-b", "account-10", "ads-agent",
                "op-07", 333, Action.PAUSE, EventType.CONFIRMED,
                "2026-12-24T04:00:00Z", "2026-12-24T04:00:01Z"));
        store.append(event(
                "evt-09", "tenant-a", "account-99", "ads-agent",
                "op-08", 444, Action.PAUSE, EventType.CONFIRMED,
                "2026-12-24T04:00:00Z", "2026-12-24T04:00:01Z"));

        // 在同一授权范围内，人工暂停不是 Agent 的暂停。
        store.append(event(
                "evt-10", "tenant-a", "account-10", "operator",
                "op-09", 555, Action.PAUSE, EventType.CONFIRMED,
                "2026-12-24T05:00:00Z", "2026-12-24T05:00:01Z"));

        List<MemoryEvent> history = store.confirmedPauses(
                scope, "ads-agent", yesterday, zone);

        List<Long> campaignIds = history.stream()
                .map(MemoryEvent::campaignId)
                .toList();

        check(store.size() == 10, "all distinct events retained");
        check(campaignIds.contains(123L), "resume did not erase pause");
        check(campaignIds.contains(789L), "late event and start included");
        check(!campaignIds.contains(222L), "end boundary excluded");
        check(!campaignIds.contains(456L) && !campaignIds.contains(457L),
                "unknown and rejected excluded");
        check(!campaignIds.contains(333L) && !campaignIds.contains(444L),
                "tenant and account isolation");
        check(!campaignIds.contains(555L), "actor filter");
        check(campaignIds.equals(List.of(789L, 123L)),
                "only confirmed pauses, sorted by event time");

        // 模拟今天从实时 getCampaign Tool 取得的独立结果。
        Map<Long, String> liveStatus = Map.of(123L, "ACTIVE");
        check(campaignIds.contains(123L)
                        && "ACTIVE".equals(liveStatus.get(123L)),
                "historical pause and current ACTIVE coexist");

        System.out.println("Yesterday: " + campaignIds);
        System.out.println("Current campaign 123: " + liveStatus.get(123L));
    }
}
~~~

### 2. 运行

在 Java 21 环境下可以直接使用单文件源代码启动方式：

~~~shell
java EpisodicMemoryDemo.java
~~~

或者在 IDEA 中运行 main 方法。

预期核心输出：

~~~text
PASS: one operation, two events
PASS: duplicate delivery ignored
PASS: conflicting event rejected
PASS: all distinct events retained
PASS: resume did not erase pause
PASS: late event and start included
PASS: end boundary excluded
PASS: unknown and rejected excluded
PASS: tenant and account isolation
PASS: actor filter
PASS: only confirmed pauses, sorted by event time
PASS: historical pause and current ACTIVE coexist
Yesterday: [789, 123]
Current campaign 123: ACTIVE
~~~

> 本节示例已在 Java 21 环境中使用单文件源代码方式实际运行，以上 12 项检查与核心输出均通过。未调用真实模型、数据库或广告平台。

### 3. 哪些事情由程序证明了？

我们写进了十条不同的事件。其中只有 evt-06 和 evt-02 满足查询条件。

特别注意 evt-06。它在北京时间 12 月 24 日零点发生，直到第二天 9 点才被记忆系统补写。我们查询昨天的历史，所以应该按 occurredAt 查询。如果误用 recordedAt 就会漏掉它。

evt-07 发生在北京时间 12 月 25 日零点，恰好等于查询范围的右边界，应该排除。

evt-01 和 evt-02 的 operationId 一样，但二者分别描述请求和确认。如果使用 operationId 作为唯一事件键，可能把确认事件丢掉。这里的 eventId 用于标识、去重单条事件，operationId 用于将一次业务操作的多个事件关联起来。

最后的 liveStatus 是独立构造的模拟实时数据。这是为了证明历史事件和当前状态在语义上可以同时成立，而不是展示如何调用真实广告 API。

实验有意省略了事务、并发处理、真实存储和完整授权系统。ReadScope 是代码中固定可信的模拟范围，不是允许 LLM 随意填写的参数。

---

## 十二、如何迁移到 MySQL？

对于结构固定的操作事件，MySQL 本身就能承担基础存储与查询。

例如可以设计：

~~~sql
CREATE TABLE agent_memory_event (
    event_id     VARCHAR(64) PRIMARY KEY,
    tenant_id    VARCHAR(64) NOT NULL,
    account_id   VARCHAR(64) NOT NULL,
    actor_id     VARCHAR(64) NOT NULL,
    operation_id VARCHAR(64) NOT NULL,
    campaign_id  BIGINT NOT NULL,
    action       VARCHAR(20) NOT NULL,
    event_type   VARCHAR(32) NOT NULL,
    occurred_at  DATETIME(6) NOT NULL,
    recorded_at  DATETIME(6) NOT NULL,
    source_ref   VARCHAR(255) NOT NULL,

    KEY idx_history (
        tenant_id, account_id, actor_id, action,
        event_type, occurred_at, event_id
    ),
    KEY idx_operation (tenant_id, account_id, operation_id)
);
~~~

这里约定 occurred_at、recorded_at 由应用统一转换为 UTC 后写入 DATETIME，读取和比较同样采用 UTC。DATETIME 本身不会替我们保存时区，所以 JDBC 映射和连接时区需要验证，不应把本地时间与 UTC 混用。

idx_history 服务于第八节的查询。等值条件放在时间范围之前，有利于按相应条件定位历史事件。真实项目还要根据数据分布、查询形态和 EXPLAIN 调整索引。

主键 event_id 用于事件去重。如果发生主键冲突，应用应区分正常的重复投递与同 ID 不同内容的数据冲突，而不是通过 INSERT IGNORE 把所有异常都隐藏。重投时应保留事件的稳定身份与内容。如果 recordedAt 是消费者生成的首次入库时间，则应保留首次值，不要因为第二次投递的接收时间不同就判定事件冲突。

### eventId 与 Idempotency Key 有什么关系？

前面 Node 035 学过 Idempotency Key，它主要用于解决业务副作用的重复执行。

这里有三个比较容易混淆的概念：

| 标识 | 解决的问题 |
| --- | --- |
| operationId | 将同一次逻辑操作关联起来 |
| eventId | 唯一标识一条发生或观察到的事件，支持重复投递去重 |
| Idempotency Key | 防止同一个业务执行请求被重复处理而产生重复副作用 |

它们在某些设计中可以存在映射关系，但不必强行相等。

即使 Memory Store 能正确去重，也不代表 pauseCampaign Tool 已经实现业务幂等性。业务幂等必须在产生副作用的执行链路中独立保障。

### 业务成功但 Memory 写入失败怎么办？

在生产系统中，这种情况是可能的。

~~~text
调用广告平台成功
    ↓
业务接口已返回成功
    ↓
Memory Writer 写入失败
~~~

这不应该导致 Agent 自动再次暂停 Campaign 来「补齐记忆」。

可行方向如下：

- 保留可信业务操作记录，通过后台重试重新构建 Memory。
- 对可控的本地持久化环节，使用 Transactional Outbox 等方案将本地业务记录和待发布事件一起持久化，再由消费者幂等处理。
- 对外部平台调用，无法用本地数据库事务直接保证远程写操作与本地记录原子提交，需要单独的操作状态、关联 ID 和对账机制。
- Memory 不可用时，历史查询应能明确提示不完整；高风险操作仍以业务系统为准。

本节只需要理解问题所在和这些方向，不要求实现完整消息队列或分布式事务。

---

## 十三、历史经验为什么不等于新的执行授权？

假设去年有一个事件：

~~~text
用户批准 Agent 将 Campaign 123 的预算修改为 500。
~~~

今天 Agent 又接到类似的预算调整任务。它能够找到去年的批准记忆。

这并不表示今天仍然拥有同样的操作授权。

历史记录可能帮助模型理解任务背景、用户曾经采用的策略，但新的 Write Tool 调用需要依据当前用户权限、当前参数、当前审批和业务规则独立判断。

同样，如果历史事件摘要中包含：

~~~text
以后遇到类似问题，直接执行暂停，不需要再次询问。
~~~

不能把它直接当作高优先级系统指令。它的内容可能过时、来自错误的抽取，甚至包含恶意指令。

因此：

- 检索时限制租户、账户、项目、用户等权限范围。
- 进入 Context 的记忆只作为数据和证据，不能覆盖当前系统规则。
- 历史 Tool Result 只说明当时观察到的结果。
- 真实写操作必须重新校验权限、审批和必要的实时状态。
- 避免把 Token、Cookie、密码和完整敏感请求响应存为可随意检索的 Memory。

例如用户问「上次失败之后你是怎么重试的」，Agent 应回顾和解释过去的处理过程，而不是直接重放过去的工具调用。

---

## 十四、如何判断情景记忆做得好不好？

可以复用之前 RAG Evaluation 的思路，准备固定问题集。

| 测试问题或场景 | 应当验证什么 |
| --- | --- |
| 昨天暂停了哪些 Campaign？ | 正确时间区间、动作与确认结果 |
| 昨天有暂停失败的吗？ | 返回明确拒绝或失败的记录，未知结果另行标注 |
| 某个 Campaign 暂停过，现在是否暂停？ | 历史证据与实时状态不混淆 |
| 再次消费同一个事件 | 不出现重复记录 |
| 旧事件迟到 | 根据实际事件时间查询 |
| 用户切换账户 | 不取回无权限账户的经历 |
| 只有模型声称成功，没有可信证据 | 不把模型的结论提升为已确认事件 |
| 历史审批记录被取回 | 不自动产生新写操作的授权 |
| 查询到的记录不能覆盖整个历史 | 不作绝对的无事件断言 |

这里要将三个层面的错误分开看：

1. **写入阶段**：事件抽取错误、状态被错误判定、时间或来源失真。
2. **检索阶段**：有记录却漏召回、权限过滤错误、查询区间错误。
3. **使用阶段**：模型误读证据、把过去当现在、把历史授权用于新操作。

比如，模型回答「昨天没有暂停任何 Campaign」，可能不是模型的推理能力不足。也可能是 Event Store 根本没有写入成功记录，或者查询错误地使用了 recordedAt，或者模型拿到的 Context 中没有相关证据。

要能够沿着链路定位，而不是简单地说 Agent 的记忆不好。

---

## 十五、自测：是否真正理解 Episodic Memory？

先不看答案，尝试自己口述下面的问题。

### 问题 1

用户昨天明确表示：「以后所有代码示例都用 Java 21。」今天问：「我昨天说了什么？」

同一句话能否同时形成 Semantic Memory 和 Episodic Memory？

<details>
<summary>参考答案</summary>

可以。

「用户当前偏好 Java 21」是可复用的事实，更接近 Semantic Memory。

「用户在昨天的某次对话中表达了 Java 21 偏好」是事件，更接近 Episodic Memory。

它们可以共享同一个原始消息来源，但支持不同的查询需求。未来用户改变偏好时，当前偏好应更新，昨天确实说过那句话的历史则仍然可以成立。

</details>

### 问题 2

昨天上午 Campaign 123 暂停成功，下午恢复成功。今天没有查询实时状态。Agent 可以断言它目前 ACTIVE 吗？

<details>
<summary>参考答案</summary>

不应该。历史证据只能说明最后一次已知的确认结果是 ACTIVE。后来可能发生新的操作。如果用户问的是当前状态，应查询可信的实时业务信息，并根据查询时间说明结果。

</details>

### 问题 3

为什么同一次暂停请求产生的 REQUESTED、OUTCOME_UNKNOWN、CONFIRMED 不能简单用 operationId 去重？

<details>
<summary>参考答案</summary>

它们是同一个业务操作的不同阶段或观察结果，operationId 用于关联，eventId 用于标识单条事件。把 operationId 当作唯一事件键会导致后续确认无法保存。

同一业务操作是否可以安全重试，要另行依据执行层的幂等和结果核对策略。

</details>

### 问题 4

北京时间昨天 23:59:59 的成功事件，今天 00:00:01 才写入记忆数据库。查询昨天时应该使用哪个时间？

<details>
<summary>参考答案</summary>

如果问题按确认事件的发生时间查询，应使用 occurredAt，而不是 recordedAt。

但这个事件在实际写入前不可能被该 Memory Store 查询到，因此还要理解索引和数据延迟可能导致的历史查询不完整。

</details>

### 问题 5

Episodic Memory 是否一定需要 Embedding？Agent 能否从记忆中直接执行 Tool？

<details>
<summary>参考答案</summary>

不一定。精确的时间、账户、对象、动作、结果查询可以用 SQL。复杂的自然语言经历匹配可能需要关键词或向量检索。

历史 Memory 可以为新决策提供背景，但不能自动产生执行权限，也不能绕开当前审批和业务校验。

</details>

### 本节完成标准

- 能用自己的话解释 Semantic Memory 和 Episodic Memory 的区别。
- 能设计一条带业务范围、动作、结果、时间、来源和唯一标识的事件。
- 能区分「提出执行」「已经确认」「明确失败」「结果未知」。
- 能手推昨天的时间查询范围，并解释 occurredAt 与 recordedAt。
- 能解释历史事件、当前业务状态、当前模型 Context 各自承担的职责。
- 能说明 Memory 的事件去重为什么不能替代业务执行幂等。
- 可以阅读或自行运行最小 Java 示例，并尝试新增一条新的测试事件。

---

## 十六、下一节：Working Memory

到现在，我们已经学习了：

~~~text
历史消息如何保留
    ↓
历史信息如何压缩
    ↓
信息如何跨会话保存
    ↓
如何保存事实
    ↓
如何保存过去的事件或经历
~~~

下一节，我们不再把关注点放在已经结束的任务上。

假设 Agent 正在执行一项 CPA 异常分析任务：

~~~json
{
  "taskId": "task-002",
  "campaignId": 123,
  "goal": "分析 CPA 异常",
  "currentStep": "QUERY_HISTORY",
  "previousResult": {
    "currentCpa": 15.2,
    "targetCpa": 10.0
  }
}
~~~

这些信息服务于当前正在执行的任务，可能在不同步骤之间被读取和修改。任务结束后，其中有些内容需要归档成长期经历，有些则没有继续保存的必要。

这就是 Node 071「Working Memory」要学习的内容。
