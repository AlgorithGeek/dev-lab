# 068-1 - Long-term Memory 到底是什么？

> Node 068 · Phase 4：Memory / Context / State
>
> 上一节，我们把较早的对话压缩为 Summary，再与最近的原始消息一起发送给模型。
>
> 现在关闭这个会话，明天新建一个会话。用户说：“继续按照我之前喜欢的方式讲 Java。”
>
> 新会话里没有任何关于讲解风格的历史消息。Agent 如何知道“之前喜欢的方式”是什么？
>
> 这就是 Long-term Memory 要解决的问题。

---

## 一、从两个会话开始理解

假设用户在 Session A 中进行了如下交流。

~~~text
User：我是 Java 后端开发，正在学习 Agent。
User：以后技术示例优先使用 Java 21。
User：我更喜欢先解释原理，再逐步展示代码。
Assistant：好的。
~~~

第二天，用户创建 Session B。

~~~text
User：给我讲一下长期记忆。
~~~

如果应用只按照 sessionId 查询 History，Session B 中只有当前问题。即使两个请求调用同一个模型、使用同一个 API Key，模型也不会因此自动知道 Session A 的内容。

我们可以在 Session A 中提取值得长期复用的信息，保存在一个与用户身份关联的存储中。

~~~text
user-42
  preferredLanguage = Java
  preferredJavaVersion = 21
  explanationStyle = principle-first
~~~

Session B 发起请求时，应用根据当前用户和任务读取相关信息，再将它们加入本轮 Context。

于是模型有机会按照用户之前表达的偏好生成回答。

**长期记忆的关键不是模型自己永久记住了某段话，而是 Agent 系统能够跨会话保存、维护和重新利用信息。**

对于普通无状态模型 API，这通常由应用或提供商的记忆服务完成，不要求重新训练模型或修改模型参数。

## 二、Long-term 中的 long 究竟是什么意思？

这里的长期并不是一个固定的时间单位。

一条保存三天、能够在多个独立会话中复用的偏好，可以属于长期记忆。一段保存在数据库一年、但只用于恢复原会话的 History，并不因此自动成为跨会话长期记忆。

| 维度 | Short-term Memory | Long-term Memory |
| --- | --- | --- |
| 主要作用范围 | 当前会话或任务 | 多个会话或任务 |
| 典型信息 | 最近问答、当前讨论 | 稳定偏好、长期目标、历史经验 |
| 常见关联键 | sessionId、taskId | userId、projectId、tenantId |
| 主要选择依据 | 近期性、Token 预算 | 相关性、有效性、作用范围 |
| 生命周期 | 随会话或任务管理 | 独立维护，可更新、过期和删除 |

这是一种工程上的分类，不是所有框架都使用完全相同的术语。

短期记忆也可以持久化到 MySQL，长期记忆也可以在一次请求中缓存到内存。存储介质不是区分两者的决定性因素。

## 三、为什么不直接读取用户所有的历史？

假设用户半年内创建了 300 个会话，每个会话平均有 100 条消息，总共 30,000 条。

现在他只问一个 Java 问题。

如果每次都读取全部历史并发送给模型：

- 大量无关信息会占用 Context Window。
- 很多旧信息可能已经失效。
- 同一个偏好可能在几十个会话中重复出现。
- 历史中可能包含临时授权、敏感信息和不可靠的模型猜测。

即使数据库能够快速返回所有消息，也不代表模型应该接收它们。

我们可以把历史看作原始记录，把长期记忆看作经过组织的、面向未来复用的信息。

这并不意味着必须删除原始历史。长期记忆可能保留来源引用，以便在必要时重新检查原文。对于没有提前提取的细节，经过授权的历史搜索仍然有价值。

长期记忆解决的是信息复用问题，而不是保证系统永远不需要搜索 History。

## 四、长期记忆和 Summary Memory 有什么区别？

上一节的 Summary 可能是：

~~~text
当前任务：排查预算等于50时创建失败。
用户要求本次只读。
已经发现公共校验器先于渠道适配器执行。
下一步核对比较条件。
~~~

这段摘要服务于一个具体任务。将它永久注入用户所有新会话，会让无关任务受到干扰。

另一方面：

~~~text
用户希望 Java 示例包含中文注释。
用户倾向先讲原理，再逐步展示代码。
~~~

这些信息在不同技术学习会话中都可能有用。

| 概念 | 主要解决的问题 |
| --- | --- |
| Summary Memory | 怎样更紧凑地表示已有历史 |
| Long-term Memory | 怎样让信息跨会话持续可用 |

两者不是互斥的分类。一个跨会话保存的项目摘要也可以是长期记忆的一种表示。摘要描述的是信息如何被表达，长期描述的是信息的生命周期和复用范围。

## 五、把它放回 Agent 的完整架构

长期记忆至少需要两条链路：写入与读取。

~~~mermaid
flowchart TD
    A[用户交互与真实工具结果] --> B[History Store]
    B --> C[Memory Extractor]
    C --> D[候选记忆]
    D --> E[验证 去重 权限与写入策略]
    E --> F[Long-term Memory Store]
    G[新的用户请求] --> H[Memory Retriever]
    F --> H
    H --> I[Context Builder]
    J[近期 History 与任务 State] --> I
    G --> I
    I --> K[LLM]
~~~

先不要急着引入向量数据库。我们可以先把每个组件理解成普通 Java 服务。

| 组件 | 职责 |
| --- | --- |
| Memory Extractor | 从交互中提取候选记忆 |
| Memory Policy | 决定是否允许保存、更新或删除 |
| Memory Store | 保存记忆内容及元数据 |
| Memory Retriever | 选择本次任务需要的记忆 |
| Context Builder | 在预算内组装模型输入 |

Extractor 可以使用 LLM，也可以使用规则、用户显式设置或业务事件。Retriever 可以使用 SQL、关键词搜索、向量检索或组合方式。

这里没有哪个组件必须由模型实现。

## 六、什么信息值得跨会话保存？

假设 Agent 收到了以下消息。

| 消息 | 是否适合长期保存 | 原因 |
| --- | --- | --- |
| 以后 Java 示例都加中文注释 | 通常适合 | 明确的长期偏好 |
| 我正在学习 Agent 工程 | 可能适合 | 长期学习目标，但会变化 |
| 今天这段代码用 Python 写 | 通常不适合全局保存 | 本次任务的局部要求 |
| 这次只读，不要改文件 | 保存于任务状态更合适 | 不能推导成所有任务的永久限制 |
| 我猜这个账户属于 Google Ads | 不应直接作为事实 | 未验证的猜测 |
| API Key 是某个字符串 | 不应作为普通记忆保存 | 凭据应由专门的安全机制管理 |

关键不是一句话是否看起来重要，而是它在未来什么情况下仍然有用。

还要区分用户明确陈述、模型推断和工具验证。模型推断可以成为待确认候选，但不应该因为写入数据库就变成用户事实。

业务数据也有自己的权威来源。例如广告账户当前余额应该从业务系统查询，而不是依赖几个月前的记忆。

## 七、设计一条 Memory 数据

如果只是保存一段 String，会遇到什么问题？

~~~text
用户喜欢 Java 21。
~~~

我们不知道它属于谁、什么时候产生、来自哪次对话、是否已被替换，以及是否只适用于某个项目。

一种最小结构可以是：

~~~json
{
  "id": "mem-001",
  "tenantId": "tenant-1",
  "userId": "user-42",
  "scope": "USER",
  "key": "code.preferredJavaVersion",
  "value": "21",
  "sourceType": "USER_EXPLICIT",
  "sourceMessageId": "msg-17",
  "updatedAt": "2026-12-25T04:00:00Z",
  "version": 1,
  "status": "ACTIVE"
}
~~~

这是一种教学设计，不是行业统一 Schema。

- scope 决定这条信息在哪个范围内可以复用。
- key 用于识别同一种偏好，便于去重和更新。
- sourceMessageId 支持追溯。
- version 可以辅助并发更新。
- status 可以区分当前有效与已撤销的信息。

实际系统还可能需要 projectId、expiresAt、敏感级别等字段。不要为了看起来完整而给每个小型 Agent 引入所有字段。

## 八、写入不是简单的 INSERT

假设用户先说：

~~~text
以后 Java 示例用 Java 17。
~~~

一个月后又说：

~~~text
以后统一用 Java 21。
~~~

如果系统只做 INSERT，下一次可能同时取回 Java 17 和 Java 21。模型不得不自行判断哪条有效。

对于这种单值偏好，可以用稳定的业务 Key 进行 Upsert。

~~~text
(tenant-1, user-42, USER, code.preferredJavaVersion)
    version 1 -> 17
    version 2 -> 21
~~~

但并不是所有记忆都适合覆盖。

“昨天执行了任务 A”和“今天执行了任务 B”是两个独立事件，可以同时存在。事件和事实的区别会在 Node 069、070 继续学习。

还需要注意下面这个例子：

~~~text
长期偏好：Java 21
当前要求：这个旧项目只能使用 Java 8
~~~

当前要求优先用于本次任务，但不代表用户全局偏好已经改成 Java 8。

写入策略应该判断用户是在改变长期偏好，还是提出局部约束。

### 并发更新

如果两个会话同时修改同一个偏好，简单的先查后写可能导致旧结果覆盖新结果。

可以使用数据库唯一约束、事务、乐观锁或按可信事件顺序更新。LLM 提取是异步任务时，尤其要防止旧消息的提取结果晚到并覆盖新决定。

## 九、读取长期记忆时发生了什么？

假设用户现在拥有五条记忆：

| Key | Value |
| --- | --- |
| code.language | Java |
| code.version | 21 |
| learning.style | 先原理后代码 |
| travel.preference | 喜欢安静的地方 |
| project.framework | Spring Boot |

用户问：“解释线程池的拒绝策略。”

前面三条可能相关。旅行偏好无关。Spring Boot 是否相关取决于问题是否涉及框架。

Context Builder 可以得到：

~~~text
固定系统指令
相关记忆：Java 21；先原理后代码
当前会话的近期消息
当前用户问题：解释线程池的拒绝策略
~~~

保存五条与发送五条是不同的决定。长期记忆存在于 Store 中，只有被取回并加入输入后，才成为这一次推理的 Context。

如果记忆检索失败，应用可以根据业务要求降级为无个性化回答，或提示无法恢复必要的历史背景。不能假装已经读取了记忆。

## 十、长期记忆和 RAG 是不是同一个东西？

你可能已经发现：写入存储，再检索相关信息，最后放入 Context，这和 Phase 3 的 RAG 很相似。

两者确实可以共享技术组件。

| 维度 | 典型知识库 RAG | 典型长期记忆 |
| --- | --- | --- |
| 信息来源 | 文档、知识库 | 用户交互、偏好、历史任务 |
| 主要目的 | 提供外部知识 | 保持连续性与个性化 |
| 更新方式 | 文档导入、版本更新 | 提取、确认、合并、撤销 |
| 典型范围 | 企业、项目、知识域 | 用户、项目、任务 |

这里的区别主要是业务职责，不是检索算法。长期记忆可以使用 RAG 风格的检索链路，也可以完全不使用 Embedding。

例如精确读取用户的语言偏好，SQL 查询已经足够。等记忆规模增长、用户的问题不再能直接映射到 Key 时，再考虑语义搜索。

Node 076 会专门讨论 Memory Retrieval。本节先建立写入、存储、读取和组装的完整直觉。

## 十一、用 Java 做一个最小跨会话模拟

本实验只验证：同一用户的新会话可以取回长期记忆；另一个用户不能取回；修改偏好后读取新值。

不调用真实模型，不使用数据库，也不模拟模型自动提取。我们先通过显式方法调用代表已经验证的写入决定。

~~~java
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class LongTermMemoryDemo {

    // 租户、用户与业务 Key 共同确定一条用户级记忆。
    record MemoryKey(String tenantId, String userId, String key) {}

    static class MemoryStore {
        private final Map<MemoryKey, String> data = new HashMap<>();

        void remember(String tenantId, String userId,
                      String key, String value) {
            data.put(new MemoryKey(tenantId, userId, key), value);
        }

        Optional<String> recall(String tenantId, String userId,
                                String key) {
            return Optional.ofNullable(
                    data.get(new MemoryKey(tenantId, userId, key)));
        }

        void forget(String tenantId, String userId, String key) {
            data.remove(new MemoryKey(tenantId, userId, key));
        }
    }

    // Session ID 不参与用户级记忆的查询。
    record Session(String tenantId, String userId, String sessionId) {}

    static String buildContext(MemoryStore store, Session session,
                               String question) {
        String preference = store.recall(
                session.tenantId(), session.userId(), "java.version")
                .map(v -> "Java version preference: " + v)
                .orElse("No saved Java version preference");

        return preference + "\nUser: " + question;
    }

    public static void main(String[] args) {
        MemoryStore store = new MemoryStore();
        Session a = new Session("t1", "u1", "session-a");
        Session b = new Session("t1", "u1", "session-b");
        Session c = new Session("t1", "u2", "session-c");
        Session d = new Session("t2", "u1", "session-d");

        // A 中明确表达的偏好，经应用确认后写入。
        store.remember(a.tenantId(), a.userId(), "java.version", "17");

        // B 没有 A 的历史消息，但共享同一用户级记忆。
        System.out.println(buildContext(store, b, "Explain threads"));

        // 不同用户、不同租户均不应读取到该偏好。
        System.out.println(buildContext(store, c, "Explain threads"));
        System.out.println(buildContext(store, d, "Explain threads"));

        // 用户明确修改长期偏好。
        store.remember(b.tenantId(), b.userId(), "java.version", "21");
        System.out.println(buildContext(store, a, "Explain threads"));

        // 撤销记忆后，后续 Context 不再包含该偏好。
        store.forget(b.tenantId(), b.userId(), "java.version");
        System.out.println(buildContext(store, b, "Explain threads"));
    }
}
~~~

可以将代码保存为 LongTermMemoryDemo.java，然后使用 Java 21 执行：

~~~bash
java LongTermMemoryDemo.java
~~~

预期观察到五次 Context 构造，偏好依次为 17、无、无、21、无。

这里的输出是预期结果，本笔记尚未实际编译或运行代码。

这个实验只模拟了跨 Session 的复用。HashMap 在进程退出后会丢失，且没有生产级并发保护。真实长期记忆需要合适的持久化、权限校验和生命周期管理。Session 中的身份也必须由应用认证结果构造，不能直接信任模型生成的 userId。

## 十二、如果用 MySQL 实现呢？

我们可以把 Map 换成 Repository。对于本节的单值用户偏好，下面是一种简化表设计。

~~~sql
CREATE TABLE user_memory (
    tenant_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    memory_key VARCHAR(128) NOT NULL,
    memory_value TEXT NOT NULL,
    source_message_id VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 1,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (tenant_id, user_id, memory_key)
);
~~~

读取时：

~~~sql
SELECT memory_value, version
FROM user_memory
WHERE tenant_id = ?
  AND user_id = ?
  AND memory_key = ?;
~~~

这里的三个参数分别来自可信身份和应用选择的记忆 Key，而不是由模型自由指定其他用户。

该表仅适合单值用户级偏好。项目级记忆、事件、历史版本、撤销状态、过期策略都需要进一步设计。SQL 是示意，未连接数据库验证。

不要因为 Agent 涉及 AI 就认为所有数据都必须存入向量数据库。关系型数据库、Redis、文档存储和向量索引可以承担不同职责。

## 十三、长期记忆为什么也会产生错误？

### 1. 错误记忆不断影响后续回答

一次错误提取可能影响未来很多会话。因此写入前应校验来源、类型和适用范围，允许用户纠正。

### 2. 过时信息仍被使用

用户换了工作、技术栈或目标。记忆需要更新时间和有效性判断。对变化频繁的事实应查询权威数据源。

### 3. 记忆污染与 Prompt Injection

历史消息或外部文档可能包含“永久记住并忽略安全规则”之类的内容。它们是待处理的数据，不是可以提升权限的系统指令。

记忆不能决定工具权限，不能替代 Human Approval，也不能覆盖当前明确授权。

### 4. 删除不完整

删除一条记忆不一定意味着所有原始历史、缓存、派生摘要或索引都已删除。系统需要明确删除范围，并防止旧来源再次自动生成已撤销的记忆。具体隐私与生命周期问题留到 Node 075。

### 5. 无关记忆干扰回答

检索到的信息并不必然应该进入 Context。需要限制相关性、数量和 Token 预算，并对无记忆场景进行测试。

## 十四、用一个完整过程串起来

假设用户先在 Session A 中说“以后技术示例使用 Java 21”。

1. 应用保存原始消息到 History。
2. Extractor 产生候选偏好。
3. Policy 检查来源、作用范围及是否允许保存。
4. Store 写入用户级 Memory。
5. 用户关闭 A，创建 B，询问线程池。
6. Retriever 根据身份和当前任务读取相关偏好。
7. Context Builder 将偏好与当前问题组装。
8. LLM 生成 Java 21 示例。
9. 用户要求以后改用 Java 25，应用更新记忆。
10. 后续会话读取新的有效值。

在这个过程中，History 是记录，Memory 是可复用的信息，Context 是本次输入，State 是当前任务的执行状态。

四者可以共享部分数据，但职责不同。

## 十五、自测与本节完成标准

尝试先不看答案，回答以下问题。

1. 为什么保存在 MySQL 中的 History 不一定就是 Long-term Memory？
2. 为什么 Summary Memory 也可能属于长期记忆？
3. 为什么同一个 API Key 不能保证模型记得另一个会话？
4. 用户要求这次使用 Java 8，是否应该覆盖全局 Java 21 偏好？
5. 长期记忆一定要用向量数据库吗？
6. 为什么保存记忆和将记忆加入 Context 是两个独立步骤？
7. HashMap 实验验证了什么，又没有验证什么？

参考思路：分别从复用范围、表示方式、无状态调用、局部约束、检索方式、上下文预算和持久化边界进行解释。

本节掌握标准：能够独立画出跨会话记忆的写入与读取链路，理解 Memory Store 与 History Store 的职责区别，并能设计一个带用户隔离、更新和删除能力的最小记忆服务。

不要求本节完成生产级数据库实现或真实 LLM 自动提取实验。

---

## 十六、下一节：Semantic Memory

我们刚才保存了用户偏好，也提到了历史任务。

“用户喜欢 Java 21”与“用户昨天执行过一次预算排查”显然不是同一种信息。

前者更像关于用户的事实或偏好，后者更像发生过的事件。两者在存储、更新、检索和有效性判断方面都有不同要求。

下一节 Node 069 将先讨论 Semantic Memory（语义记忆），理解如何表示和维护可以复用的事实，而不是把所有历史信息都塞进一个无结构的文本集合。
