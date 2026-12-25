# 071-1 - Working Memory 到底是什么？

> Node 071 · Phase 4：Memory / Context / State
>
> 上一节我们学习了如何保存已经发生的事件。
>
> 现在考虑另一件事：一个 Agent 正在执行任务，任务尚未结束。它已经知道了哪些信息？还缺少什么？下一次调用模型时，怎样才能继续做下去？
>
> 本节将从一次真实应用中常见的多步数据分析任务出发，理解 Working Memory（工作记忆）。

---

## 一、从一个还没有做完的任务开始

假设我们正在开发一个广告投放助手，用户提出：

~~~text
帮我分析一下 Campaign 123 昨天的 CPA 为什么异常。

先分析就好，不要修改广告。
~~~

以下业务数据、账户和工具结果都是教学模拟。

Agent 想回答这个问题，可能需要依次获取以下信息：

~~~text
1. 确定 Campaign 123 属于哪个账户
2. 查询昨天的消耗、转化数量与目标 CPA
3. 查询前一天相同口径的数据
4. 比较变化，判断还需要哪些信息
5. 给出分析和建议
~~~

假设第一个 Tool Call 已经执行完毕，第二个 Tool Call 也成功返回：

~~~json
{
  "campaignId": 123,
  "period": "2026-12-24",
  "spend": 152.00,
  "conversions": 10,
  "targetCpa": 10.00,
  "currency": "USD"
}
~~~

这里先用日期表示已由应用按业务时区确定的统计区间。假定所有指标是相同币种、相同转化归因口径的数据。

CPA = 消耗 / 转化数量，所以昨天的 CPA 为 15.20 USD。

这时任务还不能结束。Agent 想分析异常，还需要比较历史数据。

它的下一次模型调用可能是：

~~~text
调用 queryCampaignMetrics 查询 2026-12-23 的 Campaign 123 数据。
~~~

问题来了。

当第三次模型调用发生时，模型怎样知道：

- 当前正在分析 Campaign 123？
- 用户的目标是什么？
- 前一个 Tool Call 查询了哪些指标？
- 目标 CPA 是多少？
- 用户明确要求不能修改广告？
- 目前还没有获得前一天的数据？

如果你还记得前面关于 LLM 调用的笔记，应该知道，模型不会因为刚才接收过这些数据，就天然在下一次独立的请求中保留它们。

这些内容必须由某种机制重新提供给它。

一种简单方案是把全部消息和 Tool Result 不断传给模型。另一种方案是由应用主动维护一份与当前任务有关的信息，必要时再将其中的相关部分提供给模型。

第二种方案体现了 Working Memory 的工程思路。

---

## 二、什么是 Working Memory？

Working Memory（工作记忆）这个术语源于认知心理学，通常指在完成认知任务时，暂时保留并操作相关信息的能力。

在 Agent 应用工程里，可以借用这个概念来组织当前任务所需要的信息：

> Working Memory 是为执行当前任务而维护的、可以被读取、更新和利用的信息集合。

我们正在分析 Campaign 123 时，可能需要这样一份记录：

~~~json
{
  "taskId": "task-001",
  "goal": "分析 Campaign 123 昨天的 CPA 异常",
  "campaignId": 123,
  "constraints": {
    "writeAllowed": false
  },
  "observations": {
    "currentPeriod": {
      "date": "2026-12-24",
      "spend": 152.00,
      "conversions": 10,
      "targetCpa": 10.00,
      "source": "tool-result-101"
    }
  },
  "missingInformation": ["previousPeriodMetrics"]
}
~~~

它反映了任务进行到此刻所知道的事情，以及仍然需要解决的问题。

随后取得前一天的指标，就可以更新这份记录。关键是让任务能够使用最近获得的有效信息继续进行，而不必重新寻找每一条原始消息。

但请不要把这一概念理解成某个模型内部专门提供的 Memory 模块。应用可以通过 Java 对象、会话运行时的数据结构、消息窗口、外部任务存储等方式实现类似的功能。

不同 Agent 框架对 Working Memory 的具体用法也不完全一致。本路线将它重点用于**当前任务所需的信息和中间结果**。下一节会从更广的执行状态角度设计 Agent State。

---

## 三、为什么已经有 Short-term Memory，还需要讨论 Working Memory？

这是这节最容易困惑的地方。

假设当前会话有以下消息：

~~~text
m1  用户：分析 Campaign 123 的 CPA。
m2  用户：只分析，不修改广告。
m3  Agent：查询昨天的指标。
m4  Tool：Yesterday CPA = 15.2。
m5  Agent：查询前一天的指标。
m6  Tool：Previous CPA = 10.0。
m7  用户：我先去开会，别急。
m8  Agent：好的。
~~~

Short-term Memory 可以保留最近若干条消息，使模型知道近期对话上下文。

如果采用最近 4 条消息的窗口，并正确保留完整工具交互组，可能留下的是：

~~~text
m5    查询前一天的指标
m6    Previous CPA = 10.0
m7    用户：我先去开会，别急
m8    Agent：好的
~~~

此时，最初的任务目标、只分析的约束、昨天的 CPA 都可能已经不在这个窗口中。

然而这些信息仍然是完成当前任务的关键。

如果我们使用 Working Memory，可以主动将任务相关信息组织为：

~~~text
taskId            = task-001
goal              = 分析 Campaign 123 CPA 异常
writeAllowed      = false
observedCpa       = 15.2
previousCpa       = 10.0
targetCpa         = 10.0
~~~

这份记录的更新依据是任务需要和可信的执行结果，而不只是消息出现的先后顺序。

| 对比 | Short-term / Window Memory | Working Memory |
| --- | --- | --- |
| 关注点 | 近期保留哪些交互 | 完成当前任务需要哪些信息 |
| 更新依据 | 消息追加、窗口滑动、Token 预算 | 任务事实、执行结果、计划调整 |
| 常见内容 | 用户消息、模型回复、Tool Call 及结果 | 任务目标、约束、已知指标、待获取信息 |
| 何时不再需要 | 超出保留策略 | 信息不再服务于任务，或任务结束 |
| 典型风险 | 较早出现的关键信息被截断 | 任务数据过时、被错误更新或混入其他任务 |

两者可以组合使用，甚至部分重合。对于简单的三轮工具调用，保留完整的近期对话可能已经足够体现工作记忆的功能，没有必要强制实现第二套存储。

对于持续较长、会中途插话、需要并行工具或者支持暂停后恢复的任务，显式的任务信息通常更有价值。

---

## 四、Working Memory 和前面几种 Memory 的关系

继续用广告助手举例。

| 内容 | 更适合怎样理解？ |
| --- | --- |
| 用户习惯查看 USD 计价的数据 | Semantic Memory，描述可复用的偏好 |
| 昨天 Agent 执行过一次暂停操作 | Episodic Memory，描述过去的事件 |
| 最近的 10 条对话消息 | Short-term Memory，描述近期交互的保留方式 |
| 上一次任务的压缩文本 | Summary Memory，描述信息的压缩方式 |
| 本次任务已经查询到消耗和转化，但还缺前一天的指标 | Working Memory，描述当前工作所需的信息 |

其中一条信息可能在不同时间承担不同作用。

例如，查询数据时发现目标 CPA 为 10 USD。

- 正在分析任务时，目标 CPA 是当前任务需要使用的观察结果。
- 任务完成后，可以在历史经历中记录「当时目标 CPA 为 10 USD」。
- 下次任务开始时，也可能在配置系统中读取到最新目标 CPA。

我们不能把上一次的观察值直接当作下一次的当前配置。配置可能发生变化。

再看一个例子：

~~~text
用户长期偏好：输出时先说结论，再展示数据。
              ↓ 任务开始时取回
本次任务约束：先给结论，再展示数据。
              ↓ 本轮 Context Builder 选择
本次模型调用：按上述格式生成分析结果。
~~~

这里长期偏好可以作为本次任务的输入，但用户如果明确说「这次给我完整推导」，应用应根据规则使用本次明确的要求，不能让旧记忆无条件覆盖新指令。

更重要的安全限制，例如账户权限和禁止写操作，不应仅依赖模型如何理解历史偏好。

---

## 五、Working Memory 与 Context 的区别

回忆你之前学习的 Context Window。

Context 是一次模型调用实际可以接触到的输入信息。Working Memory 是应用在当前任务中维护的工作信息。

假设当前任务已有以下内容：

~~~text
Working Memory(task-001)

goal: 分析 Campaign 123
constraint: 只读
currentMetrics: 152 USD / 10 conversions
previousMetrics: 110 USD / 11 conversions
rawReportRef: report-001
targetCpa: 10 USD
~~~

准备下一次模型输入时，Context Builder 可以进行选择：

~~~text
System Instructions
    +
用户目标和安全约束
    +
当前步骤所需的 Working Memory
    +
必要的近期消息或合法 Tool Result
    +
本次 Tool Definition / 用户消息等其他输入
    ↓
LLM Request
~~~

不是所有 Working Memory 都必须进入每一次 Context。

如果本轮只需要决定是否查询前一天数据，可能只需要 campaignId、任务范围、已经查过的统计区间和缺失项。

如果本轮需要撰写最终分析，则需要两个统计区间的指标、目标值和来源。

如果一份报表包含 50,000 行数据，把整个报表同时放进每一轮 Memory Prompt 并没有意义。应用可以保存报告引用、聚合指标和必要证据，当需要更细分析时再通过只读 Tool 查询具体维度。

这与前面 Token Window Memory、Summary Memory 学到的内容直接相关。Context Builder 仍然需要考虑 Token 预算，不能因为信息叫 Working Memory 就无限制地注入。

还需要区分一个现实问题：当模型使用 Tool Calling 时，原始 Tool Call 与 Tool Result 要按模型接口规定成组提供。将某个已经验证过的结果作为任务快照提供给后续调用，是一种输入组织方法，不代表可以任意破坏仍需保留的 Tool 消息协议。

**Working Memory 中存在某条信息，不代表模型本轮已经看到了它。只有被选择并实际放入 Context，或由模型调用工具取得后，才可以作为本轮推理的输入。**

---

## 六、把一次 Agent 任务拆开，看工作记忆怎么变化

假设今天是北京时间 2026-12-25，任务目标是分析昨天（12-24）相对于前一天（12-23）的异常。

这一节先用固定的查询计划，便于看清信息如何逐步积累。真实 Agent 可以由模型参与决定后续查询，但应用仍然应确认任务边界与结果有效性。

### T0：刚接到用户请求

~~~json
{
  "goal": "分析 CPA 异常",
  "campaignId": 123,
  "writeAllowed": false,
  "currentDate": "2026-12-24",
  "previousDate": "2026-12-23",
  "currentMetrics": null,
  "previousMetrics": null
}
~~~

这里的 null 表示尚未取得相应数据，而不是消耗为 0 或转化数为 0。

应用已经确定了业务时区、绝对日期、账号与统计口径。即使任务跨越午夜，也不应该让「昨天」在下一轮查询时悄悄变化。

### T1：查询昨天的数据

~~~json
{
  "currentMetrics": {
    "spend": 152.00,
    "conversions": 10,
    "targetCpa": 10.00,
    "source": "tool-result-101"
  },
  "previousMetrics": null
}
~~~

此时可计算：

~~~text
CPA_current = 152 / 10 = 15.20
~~~

当前 CPA 相对于目标 CPA 的偏差为：

~~~text
(15.20 - 10.00) / 10.00 = 52%
~~~

但还没有前一天的数据，不能计算环比，也不能凭空判断 CPA 上升的原因。

### T2：查询前一天的数据

~~~json
{
  "currentMetrics": {
    "spend": 152.00,
    "conversions": 10,
    "targetCpa": 10.00,
    "source": "tool-result-101"
  },
  "previousMetrics": {
    "spend": 110.00,
    "conversions": 11,
    "source": "tool-result-102"
  }
}
~~~

现在我们可以计算：

~~~text
CPA_previous = 110 / 11 = 10.00
CPA_current  = 152 / 10 = 15.20
CPA increase = (15.20 - 10.00) / 10.00 = 52%

消耗变化率 = (152 - 110) / 110 ≈ +38.18%
转化变化率 = (10 - 11) / 11 ≈ -9.09%
~~~

数据说明消耗增加、转化数量下降，两者共同作用于 CPA 这个比率。

但不能仅凭这两个聚合指标断定是素材衰减、出价不合理、渠道质量变化或某个具体维度导致的。这些是可能需要进一步查询验证的假设。

Working Memory 可以继续区分：

~~~text
已确认的观察：
    昨天 CPA 为 15.20。
    前一天 CPA 为 10.00。
    昨天消耗提高且转化数降低。

待验证的假设：
    可能存在素材维度、流量结构或归因变化。

缺失的信息：
    分素材、版位、地区等维度数据。
~~~

保持 Observation（观察）和 Hypothesis（假设）的区别，可以避免模型在后续请求中把自己此前的推测记成真实事实。

### T3：形成最终分析

如果用户只要求基于现有聚合数据分析，可以报告已知变化并说明原因尚未定位。

如果需要进一步定位，就扩展任务所需信息，查询细分维度，再把有效结果并入当前任务。

本案例可以在 T2 的数据基础上形成一份初步分析。无论模型认为应该继续查询多少数据，用户的只读约束都不会因此消失。

---

## 七、Working Memory 一般保存哪些信息？

在实际工程中，可以从以下几类信息出发设计，但不要为了追求字段齐全而保存所有内容。

### 1. Task Identity：当前是哪一个任务

~~~text
taskId
sessionId
tenantId
accountId
userId
~~~

其中 taskId 负责区分任务，身份和权限范围应来自认证与业务授权层。

### 2. Goal & Constraints：目标与约束

~~~text
目标：分析 Campaign 123 的 CPA 异常
范围：指定账户和两个明确的统计日期
约束：只读，不执行广告修改
~~~

这些信息不应该在无关 Tool Result 到达时被覆盖。

若用户明确改变任务目标或授权范围，需要由应用识别并更新合法配置，必要时创建新任务或重新进行审批。

### 3. Observations：已经确认的观察

~~~text
昨天消耗 152 USD
转化数量 10
来源 tool-result-101
统计区间 2026-12-24（业务时区）
查询时点 2026-12-25 10:00
~~~

指标除了数值之外，还需要保存口径、来源及必要的时间信息。

查询结果是某次观察，并不意味它永远有效。报表数据可能因为归因回补而变化，后续应根据任务要求决定是否刷新。

### 4. Intermediate Results：可复用的中间结果

~~~text
CPA = 15.20
相比前一天变化 +52%
~~~

如果结果计算很简单，应用可以每次根据原始指标计算，不一定需要重复存储。

如果计算昂贵、依赖大量输入，可以保存结果和输入版本，避免后续指标变化时继续使用过期的计算结果。

### 5. Open Questions：还缺什么？

~~~text
尚未获得前一天的数据
尚未查询素材维度
尚未确认是否存在归因回补
~~~

这里既可以由应用根据缺失字段推导，也可以接受模型提议，并经过校验后保存。

不要每一轮都自动把模型建议的全部分析方向追加为必须完成的目标，否则任务范围可能无止境扩大。

### 6. References：必要时再加载的引用

~~~text
reportId = report-001
sourceRef = tool-result-101
artifactId = cpa-analysis-001
~~~

保留引用可以减少 Working Memory 的数据量，也便于追溯原始证据。读取引用时仍然需要权限验证。

---

## 八、Session、Task、Working Memory 不是一个作用范围

假设用户在一个 Session 中连续提出两个请求：

~~~text
任务 A：分析 Campaign 123 的 CPA
任务 B：查询 Campaign 456 的预算
~~~

如果 Java 代码这样保存工作信息：

~~~java
Map<String, Object> workingMemory = new HashMap<>();
workingMemory.put("campaignId", 123L);
~~~

开始任务 B 后：

~~~java
workingMemory.put("campaignId", 456L);
~~~

任务 A 还没有结束，却已经无法从同一个 Map 中确定自己原本分析哪个 Campaign。

如果两个任务还在并行执行，A 的 Tool Result 可能晚于 B 的请求返回，进而把 B 的工作数据污染成 A 的指标。

合适的查询粒度通常从 taskId 开始：

~~~text
Session S1
├─ Task A（task-001）
│  ├─ campaignId: 123
│  └─ observations: CPA 分析数据
│
└─ Task B（task-002）
   ├─ campaignId: 456
   └─ observations: 预算数据
~~~

这意味着：

- 同一个 Session 可以拥有多个任务。
- 一个任务可能持续多次模型调用，甚至在允许恢复的设计中跨 Session 持续存在。
- 新 Session 不必然意味着旧任务结束，任务完成也不必然意味着 Session 结束。
- 多个任务独立保存自己的工作信息。
- 跨任务复用某个结果时，需要重新确认数据范围、时间与口径，不能简单地共享可变 Map。

例如 Coding Agent 同时排查两个不同 Git 分支时，当前分支、待修改文件、测试运行结果也应该明确归属于对应的任务或工作区。

这和前面使用 sessionId 隔离 Chat History 的思路相似，但任务信息使用更贴合执行范围的标识。权限隔离仍然独立执行，知道 taskId 不等于有权访问任务。

---

## 九、谁负责更新 Working Memory？

一种容易想到的方式，是每轮调用 LLM 时直接把整个 Memory 交给它，然后让它返回一份新的完整 JSON：

~~~text
oldMemory + newMessage + toolResult
               ↓
              LLM
               ↓
         wholeNewMemory
~~~

这种做法适合某些低风险的自然语言草稿，但如果整个结构中包含任务身份、授权边界、工具结果等关键字段，则存在问题。

比如模型返回：

~~~json
{
  "goal": "停止 CPA 异常的 Campaign 123",
  "campaignId": 123,
  "writeAllowed": true,
  "currentCpa": 15.2
}
~~~

即使这段 JSON 完全通过了 Schema 校验，也不表示它有权改变任务目标和只读约束。

更加稳妥的思路是明确各类字段的写入权限：

| 字段 | 典型更新者 | 约束 |
| --- | --- | --- |
| taskId / tenantId / accountId | Application | 建立任务时根据认证与授权确定 |
| goal / 用户约束 | Application，根据用户当前请求 | 变更必须有真实、明确的输入依据 |
| Tool Observation | 可信 Tool / Application | 校验关联、类型、业务范围及数据来源 |
| 下一步分析建议 | LLM 或程序 | 只做提议，执行前经过校验 |
| 实际任务进展 | Runtime / Orchestrator | 根据真实的步骤执行结果更新 |
| 汇总文字、待验证假设 | LLM 或程序 | 标注来源与不确定性 |

我们可以理解为：

~~~text
模型提出查询建议
        ↓
应用检查任务边界、参数及权限
        ↓
Tool 执行
        ↓
应用验证 Tool Result 与任务的关联
        ↓
更新 Working Memory
        ↓
读取更新后的 Memory，准备下一轮 Context
~~~

### Tool 执行失败时呢？

假设查询前一天的指标发生超时。

此时以前获得的昨天指标仍是有效的工作信息。如果没有新的证据表明昨天指标已失效，可以继续保留。

但 previousMetrics 仍应该处于缺失状态。

不能为了方便让程序走到下一步，就写入：

~~~json
{
  "spend": 0,
  "conversions": 0
}
~~~

这会将「没有查到」误认为「查到业务数据为 0」。

如果模型需要了解查询失败的原因，可以将已归一化的失败结果提供给它，或记录最近一次失败供后续决策使用。是否重试、何时终止属于后续 Agent State、Runtime 和容错机制要处理的问题。

---

## 十、Java 21 最小实验：两个任务分别维护工作记忆

本实验使用一个 Java 文件，不引入框架，也不调用真实 LLM。

我们把场景缩小一下：

- 任务 A 分析 Campaign 123，需要两个日期的指标。
- 任务 B 分析 Campaign 456，与 A 位于同一会话。
- 每个任务拥有自己的目标、范围、只读限制、查询日期和工作快照。
- 工具返回结果必须与本任务的查询关联。
- 查询失败不应制造假的指标；同一已接纳结果重投不应改变工作信息。
- 已完成任务不再自动接收新的结果。

这里用 record 表达不可变信息，每次接受有效结果时构造新的快照。任务容器仍承担更新职责，本实验是单线程的，不实现生产级并发写入。

### 1. 完整代码

创建 `WorkingMemoryDemo.java`：

~~~java
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class WorkingMemoryDemo {

    enum Period { CURRENT, PREVIOUS }
    enum Accept { APPLIED, DUPLICATE, FAILED, REJECTED }
    enum Need { CURRENT_METRICS, PREVIOUS_METRICS, ANALYZE }

    record Scope(String tenantId, String accountId, String userId) {}

    // 由应用建立任务，范围来自可信的认证与授权结果。
    record TaskSpec(
            String taskId, String sessionId, Scope scope,
            long campaignId, LocalDate currentDate,
            String currency, String attribution, String goal,
            boolean writeAllowed
    ) {
        LocalDate dateOf(Period period) {
            return period == Period.CURRENT
                    ? currentDate : currentDate.minusDays(1);
        }
    }

    record Query(
            String requestId, String taskId, Scope scope,
            long campaignId, Period period, LocalDate date,
            String currency, String attribution
    ) {}

    record Metrics(
            BigDecimal spend, long conversions,
            BigDecimal targetCpa, String sourceRef
    ) {
        Metrics {
            if (spend == null || spend.signum() < 0
                    || conversions < 0
                    || (targetCpa != null && targetCpa.signum() <= 0)
                    || sourceRef == null || sourceRef.isBlank()) {
                throw new IllegalArgumentException("invalid metrics");
            }
        }

        BigDecimal cpa() {
            // 零转化是有效观察，但 CPA 无法按通常公式计算。
            if (conversions == 0) return null;

            return spend.divide(
                    BigDecimal.valueOf(conversions), 8,
                    RoundingMode.HALF_UP);
        }
    }

    record ToolResult(Query query, boolean success, Metrics data) {}

    // Working Memory：本任务当前可使用的数据。
    record Memory(Metrics current, Metrics previous) {
        Need need() {
            if (current == null) return Need.CURRENT_METRICS;
            if (previous == null) return Need.PREVIOUS_METRICS;
            return Need.ANALYZE;
        }

        Metrics at(Period period) {
            return period == Period.CURRENT ? current : previous;
        }

        Memory with(Period period, Metrics value) {
            return period == Period.CURRENT
                    ? new Memory(value, previous)
                    : new Memory(current, value);
        }
    }

    // 一个最小的任务容器，不是完整 Agent Runtime。
    static class Task {
        private final TaskSpec spec;
        private final Map<String, Query> issued = new HashMap<>();
        private Memory memory = new Memory(null, null);
        private boolean finished;

        Task(TaskSpec spec) {
            this.spec = spec;
        }

        Memory snapshot() {
            return memory;
        }

        Query issue(Period period) {
            if (finished) throw new IllegalStateException("finished");

            // 教学中每个任务每个统计区间只使用一个稳定查询 ID。
            // 生产中由 Runtime 生成并记录真实请求关联。
            String id = spec.taskId() + "/" + period;
            return issued.computeIfAbsent(id, key -> new Query(
                    key, spec.taskId(), spec.scope(), spec.campaignId(),
                    period, spec.dateOf(period),
                    spec.currency(), spec.attribution()));
        }

        Accept accept(ToolResult result) {
            if (finished || result == null || result.query() == null) {
                return Accept.REJECTED;
            }

            Query incoming = result.query();
            Query expected = issued.get(incoming.requestId());

            // 已发起的请求及其业务参数必须完整匹配。
            if (expected == null || !expected.equals(incoming)) {
                return Accept.REJECTED;
            }

            if (!result.success()) {
                // 本例保留已有事实，不用失败值填充观察字段。
                return Accept.FAILED;
            }

            if (result.data() == null) return Accept.REJECTED;

            Metrics old = memory.at(expected.period());

            if (old != null) {
                // 同一查询 ID 的结果只接受一次。
                return old.equals(result.data())
                        ? Accept.DUPLICATE : Accept.REJECTED;
            }

            memory = memory.with(expected.period(), result.data());
            return Accept.APPLIED;
        }

        String contextForAnalysis() {
            if (memory.need() != Need.ANALYZE) {
                throw new IllegalStateException("missing observations");
            }

            return "goal=" + spec.goal()
                    + "; campaignId=" + spec.campaignId()
                    + "; writeAllowed=" + spec.writeAllowed()
                    + "; currentDate=" + spec.dateOf(Period.CURRENT)
                    + "; current=" + memory.current()
                    + "; previousDate=" + spec.dateOf(Period.PREVIOUS)
                    + "; previous=" + memory.previous()
                    + "; currency=" + spec.currency()
                    + "; attribution=" + spec.attribution();
        }

        void finish() {
            if (memory.need() != Need.ANALYZE) {
                throw new IllegalStateException("missing observations");
            }
            // 这里由模拟运行时在生成分析后显式结束。
            finished = true;
        }
    }

    static Metrics metrics(
            String spend, long conversions, String target, String source) {
        return new Metrics(new BigDecimal(spend), conversions,
                target == null ? null : new BigDecimal(target), source);
    }

    static Query changeDate(Query query) {
        return new Query(query.requestId(), query.taskId(), query.scope(),
                query.campaignId(), query.period(), query.date().plusDays(1),
                query.currency(), query.attribution());
    }

    static BigDecimal percent(BigDecimal current, BigDecimal previous) {
        if (current == null || previous == null || previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous).multiply(BigDecimal.valueOf(100))
                .divide(previous, 2, RoundingMode.HALF_UP);
    }

    static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        System.out.println("PASS: " + label);
    }

    public static void main(String[] args) {
        Scope scope = new Scope("tenant-a", "account-10", "user-1");
        LocalDate yesterday = LocalDate.of(2026, 12, 24);

        Task a = new Task(new TaskSpec("task-A", "session-1", scope,
                123, yesterday, "USD", "7d-click",
                "Analyze CPA", false));

        Task b = new Task(new TaskSpec("task-B", "session-1", scope,
                456, yesterday, "USD", "7d-click",
                "Analyze CPA", false));

        check(a.snapshot().need() == Need.CURRENT_METRICS,
                "task starts with missing data");

        Query aCurrent = a.issue(Period.CURRENT);
        Query aPrevious = a.issue(Period.PREVIOUS);
        Query bCurrent = b.issue(Period.CURRENT);

        ToolResult resultA = new ToolResult(aCurrent, true,
                metrics("152.00", 10, "10.00", "tool-result-101"));

        check(a.accept(resultA) == Accept.APPLIED
                        && a.snapshot().need() == Need.PREVIOUS_METRICS,
                "only current metrics known");

        check(b.accept(resultA) == Accept.REJECTED
                        && b.snapshot().current() == null,
                "cross-task result rejected");

        ToolResult resultB = new ToolResult(bCurrent, true,
                metrics("300.00", 20, "12.00", "tool-result-201"));

        check(b.accept(resultB) == Accept.APPLIED
                        && a.snapshot().current().spend()
                                .compareTo(new BigDecimal("152.00")) == 0,
                "interleaved tasks stay isolated");

        Memory oldSnapshot = a.snapshot();

        check(a.accept(new ToolResult(aPrevious, false, null))
                        == Accept.FAILED && a.snapshot() == oldSnapshot,
                "timeout leaves observations unchanged");

        check(a.accept(new ToolResult(changeDate(aPrevious), true,
                        metrics("110.00", 11, null, "wrong-date")))
                        == Accept.REJECTED,
                "mismatched query date rejected");

        check(a.accept(new ToolResult(aPrevious, true, null))
                        == Accept.REJECTED,
                "success without data rejected");

        check(a.accept(resultA) == Accept.DUPLICATE
                        && a.snapshot() == oldSnapshot,
                "duplicate result leaves memory unchanged");

        check(a.accept(new ToolResult(aCurrent, true,
                        metrics("999.00", 10, "10.00", "changed-result")))
                        == Accept.REJECTED,
                "conflicting result cannot overwrite observation");

        ToolResult history = new ToolResult(aPrevious, true,
                metrics("110.00", 11, null, "tool-result-102"));

        check(a.accept(history) == Accept.APPLIED
                        && a.snapshot().need() == Need.ANALYZE,
                "both observations ready");

        check(oldSnapshot.previous() == null,
                "previous snapshot remains unchanged");

        BigDecimal currentCpa = a.snapshot().current().cpa();
        BigDecimal previousCpa = a.snapshot().previous().cpa();

        check(percent(currentCpa, previousCpa)
                        .compareTo(new BigDecimal("52.00")) == 0,
                "CPA increased by 52 percent");

        check(metrics("50.00", 0, null, "zero-conversions").cpa() == null,
                "zero conversions is not zero CPA");

        String context = a.contextForAnalysis();

        check(context.contains("writeAllowed=false")
                        && context.contains("tool-result-101")
                        && context.contains("tool-result-102")
                        && !context.contains("tool-result-201"),
                "context includes task constraints and correct evidence");

        System.out.println("Current CPA: "
                + currentCpa.setScale(2, RoundingMode.HALF_UP));
        System.out.println("Previous CPA: "
                + previousCpa.setScale(2, RoundingMode.HALF_UP));
        System.out.println("Analysis context: " + context);

        // 模拟分析已经完成，由 Runtime 显式结束。
        a.finish();
        check(a.accept(history) == Accept.REJECTED,
                "closed task rejects late result");
    }
}
~~~

### 2. 运行方式

~~~shell
java WorkingMemoryDemo.java
~~~

也可以放到 IDEA 中，在 Java 21 环境运行 main 方法。

预期检查结果如下。其中为方便阅读省略了 Analysis context 那一行完整的上下文字串。

~~~text
PASS: task starts with missing data
PASS: only current metrics known
PASS: cross-task result rejected
PASS: interleaved tasks stay isolated
PASS: timeout leaves observations unchanged
PASS: mismatched query date rejected
PASS: success without data rejected
PASS: duplicate result leaves memory unchanged
PASS: conflicting result cannot overwrite observation
PASS: both observations ready
PASS: previous snapshot remains unchanged
PASS: CPA increased by 52 percent
PASS: zero conversions is not zero CPA
PASS: context includes task constraints and correct evidence
Current CPA: 15.20
Previous CPA: 10.00
PASS: closed task rejects late result
~~~

> 本节 Java 21 单文件示例已经实际运行，15 项检查全部通过。未调用真实模型、数据库或广告平台。

### 3. 现在你应该关注哪些代码？

第一处是 Memory 这个 record。

~~~java
record Memory(Metrics current, Metrics previous) {}
~~~

这里用两个明确的字段保存任务观察。前一天的指标缺失时，previous 为 null。两个字段都准备好之后，应用才可以在这个简化场景中开始分析。

真实任务可能需要更多动态数据，可以使用结构化 DTO、带类型的数据容器或者受约束的 Map。

第二处是接受工具结果时的校验。

~~~java
Query expected = issued.get(incoming.requestId());

if (expected == null || !expected.equals(incoming)) {
    return Accept.REJECTED;
}
~~~

应用并未因为 Tool Result 看起来像一个有效的 JSON，就把它直接放进任务记忆。

我们要求它匹配之前真正发起的查询。在本实验中，自动生成的 Query record equality 会检查 taskId、scope、campaignId、period、date、currency、attribution 等字段。

在生产环境中，不能把模型或者外部不可信调用方自行构造的 Query 当成可信响应凭证。应用应通过实际工具执行链路绑定返回结果与请求，验证业务响应包含的对象、统计区间和口径。本实验只模拟了结果已从可信执行层归一化进入应用的情况。

第三处是更新快照。

~~~java
memory = memory.with(expected.period(), result.data());
~~~

返回新的 Memory 不会修改之前持有的旧对象。后续 Context Builder 可以读取这轮已经确定的观察结果。示例中的结果去重采用 record 的精确相等比较，实际工程需定义稳定的响应身份以及数值精度、来源等字段的归一化规则。

注意，不可变快照并不会自动解决多个线程同时更新的问题。如果两个线程同时读取旧快照再替换，仍然可能发生丢失更新。

后面的 Node 072、073、074 会逐步讨论执行状态、持久化和版本问题。

第四处是 contextForAnalysis。

这里没有调用 LLM，只根据 TaskSpec 和当前 Memory 拼接了一份便于观察的模型输入片段。真实系统还需要其他消息、可信身份上下文、工具协议、Token 预算和明确的字段信任边界。

writeAllowed=false 在示例中是不可被 ToolResult 改写的任务配置。它进入 Prompt 并不等于实现了真正的 Tool 权限控制，真实的 Tool Dispatcher 仍需独立拒绝未经授权的写操作。

### 4. 这个例子故意没有实现什么？

- 没有真实广告平台、LLM 或数据库。
- 没有保存每次查询失败的完整尝试历史，只保持已有观察不被污染；查询时点和数据版本也未建模。
- 没有实现并发、分布式任务调度、进程恢复或网络层请求验证。
- 每个统计区间只接受一次固定请求 ID 的观察结果。

如果实际业务需要刷新同一个统计区间的报表，应该发起有独立身份和新鲜度语义的新查询，经过明确的替换规则更新有效观察，不能偷偷用同一个历史请求 ID 覆盖旧数据。

这些限制让我们可以先把 Working Memory 的核心机制学清楚。

---

## 十一、Working Memory 存在内存里还是数据库里？

名字叫 Working Memory，并不意味着只能存在 Java 堆内存。

具体选择取决于任务的持续时间、恢复需求和部署方式。

### 情况 A：一次请求内就能完成

~~~text
HTTP Request
    ↓
创建任务及 Working Memory
    ↓
执行多次 LLM / Tool Call
    ↓
返回最终结果
    ↓
任务对象被释放
~~~

如果整个任务始终由一个进程在一次请求链路中执行，一个局部变量或任务对象就可能足够。

这里讲的是 Java 应用自身的请求生命周期。一条用户消息可能触发多次独立的 LLM API 请求，这些 API 请求共享的是应用维护的任务对象，而不是共享某种假定存在的模型内部记忆。

### 情况 B：任务跨请求或需要等待

假设 Agent 正在分析 CPA，用户说：

~~~text
我先开个会，晚一点接着分析。
~~~

如果希望下一次 HTTP 请求仍能恢复这个任务，应用就不能只依赖已销毁的局部变量。

可以考虑：

~~~text
taskId -> 当前任务信息
           ├─ 目标和约束
           ├─ 已知观察
           └─ 尚未完成的信息
~~~

通过 Redis、数据库、持久化运行时等存储保存它。Redis 本身并不自动保证系统在重启、过期或故障后仍然具备足够的恢复能力，需结合所使用的存储配置与可靠性要求设计。

这正是后面 State Persistence 一节关注的问题。当前只需理解，任务信息是否持久化，与信息是否服务于当前任务，是两个不同的维度。

一个执行了三天的任务，仍然可能拥有 Working Memory。持久化在这里主要是为了让正在进行的任务继续，而不必然意味着它是面向未来陌生任务的长期用户记忆。

---

## 十二、任务完成以后，Working Memory 去哪里？

一个任务结束，并不意味着其中所有内容都应该永久保存。

假设此次 CPA 分析已完成。

可以根据需要把信息分成三类。

第一类是需要长期复用的稳定信息：

~~~text
用户明确说明：以后同类报告先展示环比，再展示原因。
~~~

它可能成为 Semantic Memory 中的用户偏好。

第二类是值得回顾的任务经历：

~~~text
2026-12-25，Agent 分析了 Campaign 123，
发现 12-24 CPA 相比 12-23 上升 52%；
因只有聚合指标，未确认具体触发原因。
~~~

它可以成为 Episodic Memory。注意保留当时统计区间和证据来源，而不要把旧指标长期当作当前 Campaign 状态。

第三类是只服务于本次执行的临时信息：

~~~text
检索候选列表
已消费的中间聚合结果
临时的查询计划
~~~

这些信息可以在不再需要且符合保留规则时释放、设置过期时间或清理。

仍有审计、待处理业务或恢复要求的信息需要按照那些要求保留。记忆清理不能绕过审计与数据隐私规则。

整体可以理解为：

~~~text
Long-term Memory
      │ 任务开始时取回必要背景
      ▼
Working Memory
      │ 随执行积累或更新
      ▼
任务结束
 ├─ 有复用价值的知识 / 偏好 → Semantic Memory
 ├─ 相关经历与证据引用       → Episodic Memory
 └─ 无继续保存必要的临时数据 → 清理
~~~

这并不是一个必须自动进行的晋升流程。哪些数据值得长期保存，需要由产品目的、用户意愿、来源可信度与保留政策共同决定。不要将整个任务快照无差别复制到长期记忆。

---

## 十三、Working Memory 与 Agent State 是不是一个东西？

这是下一节要进一步讲解的问题，先建立一个直觉。

Working Memory 更关心当前工作需要哪些内容，例如：

~~~text
本次要分析 Campaign 123。
昨天消耗 152 USD、转化 10 次。
前一天指标还没有取得。
~~~

Agent State 则从运行时角度描述当前任务的执行状态，例如：

~~~text
taskId = task-001
status = RUNNING
currentStep = QUERY_PREVIOUS_METRICS
retryCount = 1
pendingRequestId = query-002
~~~

很多系统会将二者一起保存在同一个 Task State 对象里：

~~~java
class AgentState {
    String taskId;
    String currentStep;
    int retryCount;

    // 本任务执行所需的工作信息。
    WorkingMemory workingMemory;
}
~~~

有些框架直接叫整个数据结构 State，也有些把 Working Memory 用得更宽，包含执行进度。术语边界并非业界统一的强制标准。

在本路线的学习中，我们先分开理解职责：

| 问题 | 主要由什么负责？ |
| --- | --- |
| 当前任务已经获得哪些业务信息？ | Working Memory |
| 程序正在执行哪个步骤？ | Agent State |
| 允许不允许开始下一步？ | 执行规则与 Agent State |
| 模型本轮实际看到了什么？ | Context |
| 进程重启后怎么恢复任务？ | State Persistence |
| 昨天这个任务做过什么？ | Episodic Memory、业务记录 |

例如代码中的 Memory.need() 是根据数据缺失情况推导出来的下一项信息需求。

即使 current 和 previous 都已经存在，也只能说明两个观察齐备。它并不能证明模型已经完成分析、答案已经通过验证或报告已经发给用户。

这些执行生命周期问题，正是下一节 Agent State 要展开的内容。

---

## 十四、常见工程误区与自测

### 误区 1：将每次 Tool Call 的所有原始结果放到长期 Memory

这样会累积大量低价值的原始日志，也可能保存不必要的敏感数据。优先保存对当前任务真正有用的字段和证据引用，长期保留需要另外判断。

### 误区 2：把整个 Session 当成唯一任务

同一会话可能有多个并行或交错的目标。任务信息应按明确的任务范围组织，结果应关联到实际发起的请求。

### 误区 3：模型返回了合法 JSON，就可以直接覆盖任务记忆

合法格式不代表可信来源或合法权限。模型建议、工具观察、用户授权和运行时状态要分别验证并按职责更新。

### 误区 4：当前 Memory 有 CPA 数据，就不再需要查询新数据

指标存在时点、口径和新鲜度限制。如果任务要求新的统计区间或更实时的数据，应执行对应的新查询。

### 误区 5：查不到数据就当作 0

缺失、失败和真实零值语义不同。CPA 在转化数量为 0 时不能按通常公式计算为 0。

---

## 十五、自测与完成标准

### 问题 1

用户最初要求只分析广告，不修改状态，最近消息窗口已经截断了这句话。应用如何继续维护这个约束？

<details>
<summary>参考答案</summary>

可以在应用创建任务时将该约束保存为可信的任务配置或者工作信息，在后续模型调用中提供必要部分。

真实 Write Tool 仍应基于当前认证、任务限制和审批规则独立校验。不能因为模型的 Context 中丢失了原始消息就默认允许写操作。

</details>

### 问题 2

同一个 Session 有任务 A 和任务 B。任务 A 的 Tool Result 在 B 已经开始执行后才返回。为什么不能直接将这个结果写入 Session Map？

<details>
<summary>参考答案</summary>

Session 并不是当前任务的唯一身份。直接写入共享可变数据可能污染任务 B。需要使用 taskId、请求关联标识、可信业务范围等找到正确任务，并检查任务是否仍接受该结果。

</details>

### 问题 3

之前查询昨天指标时得到了 spend=152、conversions=10。查询前一天失败。为什么不能将 previousMetrics 设置为 0？

<details>
<summary>参考答案</summary>

失败意味着尚未获得可信的观察，而零值代表已经观察到业务数值是 0。两者应分开表示。否则后续计算环比可能得到错误结论或发生除零问题。

</details>

### 问题 4

为什么 Working Memory 不等于模型的 Context？如果 Working Memory 存有大量指标，应该每轮全部发给模型吗？

<details>
<summary>参考答案</summary>

Working Memory 是应用为当前任务维护的信息，Context 是本次模型实际获得的输入。一般按步骤需要、相关性、权限和 Token 预算选择内容。对于大型原始报表，可以提供聚合指标及必要引用，有需要再调用只读工具。

</details>

### 问题 5

任务已经查询完两个统计区间的数据，是否就能把 Task 标记为 COMPLETED？

<details>
<summary>参考答案</summary>

不一定。指标齐备只说明分析所需的一部分工作信息已经准备好，还应依据实际任务目标确认分析、验证、结果交付等必要步骤是否完成。执行状态应由 Runtime 根据真实进展管理。

</details>

### 问题 6

如果任务在完成后被归档，那么这份数据还叫 Working Memory 吗？

<details>
<summary>参考答案</summary>

从它承担的职责看，归档后不再主要服务于正在执行的任务。未来查询时，它可能成为过去的经历、任务快照、审计记录或长期记忆的一部分。无需为了分类强制复制数据，但应明确其有效范围和生命周期。

</details>

### 本节完成标准

- 能解释 Working Memory 的作用，以及它与 Short-term Memory、Context 的关系。
- 能手推一个多步 Agent 调用过程中工作信息怎样积累和更新。
- 能区分任务目标、可信约束、已确认观察、假设和缺失数据。
- 能解释为什么要按任务隔离信息，以及如何避免异步结果错写。
- 理解任务结束后哪些数据可能需要归档，哪些适合清理。
- 能说明 Working Memory 可以成为 Agent State 的组成部分，但数据准备好不等于执行流程完成。
- 能阅读或自行运行最小 Java 示例，尝试增加一个只有零转化的业务观察或两个时间区间结果交错到达的 Case。

---

## 十六、下一节：Agent State

在这一节，我们从当前任务所需要的信息出发设计了 Working Memory。

但是现在还存在一组新的问题：

~~~text
当前执行到哪个步骤？
正在等待哪个 Tool 的返回？
是否允许进入下一步？
某一步失败后，需要重试几次？
怎样判断任务真正已经结束？
~~~

下一节 Node 072 会进一步设计 Agent State，从应用程序的角度描述、管理和推进一个 Agent 的执行过程。

到时我们会将今天已经学习的任务信息与可控的执行状态联系起来，为后面的 State Persistence 和 State Version 打下基础。
