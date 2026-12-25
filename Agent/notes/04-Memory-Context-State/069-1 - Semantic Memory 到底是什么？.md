# 069-1 - Semantic Memory 到底是什么？

> Node 069 · Phase 4：Memory / Context / State
>
> 上一节解决了记忆如何跨 Session 保存。现在我们进一步考虑：保存的究竟是什么？
>
> 用户喜欢 Java 21，与用户昨天学习了 Java 21，是同一种记忆吗？

---

## 一、从两句话开始

假设用户在昨天的会话中说：

~~~text
我是 Java 后端开发，以后代码示例优先使用 Java 21。
~~~

今天又说：

~~~text
昨天我完成了线程池的学习。
~~~

第一句话描述用户的职业和偏好，第二句话描述发生过的事情。

如果用户问“以后给我写代码应该用什么版本”，我们需要第一类信息。如果用户问“昨天我学了什么”，我们需要第二类信息。

前者更接近 Semantic Memory，后者更接近下一节的 Episodic Memory。

Semantic Memory（语义记忆）这个术语来自认知心理学，通常指关于世界的知识、概念和事实，而不要求回忆获得知识时的具体经历。Agent 工程借用了这个分类，用来组织可复用的事实、知识和偏好。

这里讨论的是工程抽象，不是说 LLM 拥有人类大脑的记忆机制。

## 二、Semantic Memory 到底保存什么？

继续使用广告投放助手的教学案例。以下业务数据均为虚构。

| 信息 | 类型 |
| --- | --- |
| 账户 123 属于 Google Ads | 对象事实 |
| Campaign 456 属于账户 123 | 实体关系 |
| CPA 表示每次转化成本 | 概念知识 |
| 用户偏好 Java 21 示例 | 用户偏好 |
| 项目 A 使用 Spring Boot | 项目知识 |
| 昨天 Agent 暂停了 Campaign 456 | 事件，更接近 Episodic Memory |

语义记忆关注的是可复用的陈述，而不是完整重放产生这些陈述的对话过程。

例如用户说“我一直用 Java 21”，应用可以保存一条偏好，而不是要求未来的每次请求都重新发送当时的聊天记录。

不过，事实不等于永恒真理。项目框架、账户归属、用户偏好都可能变化。系统需要知道信息来源和有效范围。

## 三、Semantic Memory 与 Long-term Memory 的关系

上一节的 Long-term Memory 主要从生命周期和复用范围出发，本节从信息内容出发。

| 概念 | 回答的问题 |
| --- | --- |
| Long-term Memory | 信息是否可以跨会话复用？ |
| Semantic Memory | 信息是否描述事实、概念或知识？ |
| Episodic Memory | 信息是否描述具体经历或事件？ |
| Summary Memory | 信息是否经过摘要压缩？ |

这些维度可以组合。

例如，一条跨会话保存的用户偏好，同时属于长期记忆与语义记忆。一份跨会话保存的任务摘要，可能同时包含事实和事件。

不要把它们设计成必然互斥的四张数据库表。先根据业务需求决定数据结构。

## 四、Semantic Memory 与 Semantic Search 是一回事吗？

不是。

Semantic Memory 描述保存的信息类型。Semantic Search 描述如何根据语义找到相关信息。Embedding 是一种将内容表示成向量的技术。

假设我们保存：

~~~text
用户偏好 Java 21。
~~~

使用 SQL 精确查询，也可以实现语义记忆：

~~~sql
SELECT memory_value
FROM user_memory
WHERE tenant_id = ?
  AND user_id = ?
  AND memory_key = 'java.version';
~~~

这里没有 Embedding，也没有向量搜索。

如果我们有十万条自然语言知识，用户问“这个项目用的什么运行环境”，则可能需要通过关键词或向量检索找到相关记忆。

因此：

- Semantic Memory 是信息组织层面的概念。
- Semantic Search 是检索策略。
- Embedding 是可能使用的表示技术。
- Vector Database 是可能使用的基础设施。

它们不是必须绑定的组件。

## 五、从原始对话到结构化事实

用户说：

~~~text
我们项目以前用 Java 17，现在升级到 Java 21 了。
~~~

如果简单保存整句话，未来可以检索到它，但程序很难直接判断哪个版本是当前有效版本。

可以提取为：

~~~json
{
  "subject": "project-a",
  "predicate": "java.version",
  "object": "21",
  "sourceMessageId": "msg-101",
  "sourceType": "USER_REPORTED"
}
~~~

这里引入三个基本概念：

- Subject：事实描述的对象。
- Predicate：对象具有的属性或关系。
- Object：属性值或关系指向的对象。

例如：

~~~text
account-123 -- platform --> Google Ads
campaign-456 -- belongsTo --> account-123
project-a -- java.version --> 21
~~~

这种 Subject-Predicate-Object 形式可以帮助我们理解事实之间的关系，但并不意味着必须使用知识图谱数据库。

如果业务只有几个固定字段，普通 Java DTO 与关系型数据库就足够。

## 六、事实的作用范围

用户说：“这个项目只能用 Java 8。”

如果提取器生成：

~~~text
用户喜欢 Java 8。
~~~

就发生了范围错误。

正确的区分可能是：

~~~text
USER scope:
  preferredJavaVersion = 21

PROJECT scope:
  project-legacy.javaVersion = 8
~~~

用户的长期偏好没有改变，只是当前项目存在技术约束。

在构建 Context 时，应用可以同时提供这两个事实，并明确项目约束优先适用于当前任务。

作用范围至少需要考虑租户、用户、项目、任务和实体。不能因为两个项目使用同一个名称，就将它们的记忆混在一起。

## 七、事实的来源与可信度

下面三句话看起来相似：

| 陈述 | 来源 |
| --- | --- |
| 用户说账户 123 属于 Google Ads | 用户陈述 |
| 模型猜测账户 123 属于 Google Ads | 模型推断 |
| 账户 API 返回 platform=GOOGLE | 工具观察 |

它们不应自动获得相同的可信度。

工具结果也不是绝对正确：可能来自缓存、测试环境或旧版本接口。应该保留环境、时间和来源引用。

一种候选事实结构：

~~~json
{
  "subject": "account-123",
  "predicate": "platform",
  "object": "GOOGLE",
  "sourceType": "TOOL_OBSERVED",
  "sourceRef": "tool-result-18",
  "observedAt": "2026-12-25T04:00:00Z",
  "status": "ACTIVE"
}
~~~

模型生成 sourceRef 后，应用仍然需要验证引用是否存在、是否属于当前权限范围、原始内容是否支持该事实。

不要把模型自报的 confidence=0.99 当成事实正确率。

## 八、事实冲突如何处理？

假设系统已经保存：

~~~text
project-a.java.version = 17
~~~

后来用户明确说明升级到 21。

对于这种单值属性，可以将当前有效值更新为 21，并按业务需要保留旧版本。

但如果用户说“项目同时支持 Google 和 Meta”，两个平台可能同时有效，不能简单用后者覆盖前者。

所以在设计更新策略之前，先判断属性的基数：

| 属性 | 可能的基数 |
| --- | --- |
| 当前默认 Java 版本 | 单值 |
| 支持的广告平台 | 多值 |
| 当前项目名称 | 单值 |
| 项目依赖 | 多值 |

此外，不能无条件采用最后写入的数据。异步提取旧消息可能晚于新消息到达；不同来源也可能存在冲突。

生产系统需要可信事件顺序、版本检查和来源优先策略。遇到无法确认的冲突，可以保留候选并重新查询权威数据，而不是让模型随意选一个。

## 九、事实与事件之间如何转换？

假设 Agent 昨天调用工具，观察到 Campaign 456 被暂停。

事件可以表达：

~~~text
2026-12-24：Agent 执行暂停操作，工具返回成功。
~~~

从这个事件可能派生出一个状态事实：

~~~text
Campaign 456 在该次观察时处于 PAUSED。
~~~

但是今天 Campaign 可能已经被恢复。

如果把昨天的状态永久当成当前事实，就会产生错误。因此历史事件与当前业务状态应该分开。

对广告状态、余额、预算等动态数据，真实业务系统仍是权威来源。Memory 可以帮助理解用户在问哪个对象，但不能代替实时查询。

这也是下一节 Episodic Memory 的重要衔接点。

## 十、写入和读取的完整链路

~~~mermaid
flowchart TD
    A[原始用户消息或工具结果] --> B[事实提取]
    B --> C[候选结构化事实]
    C --> D[验证来源与作用范围]
    D --> E[冲突检查与写入策略]
    E --> F[Semantic Memory Store]
    G[当前用户问题] --> H[相关事实检索]
    F --> H
    H --> I[有效性与权限检查]
    I --> J[Context Builder]
    J --> K[LLM]
~~~

提取器可以使用规则、结构化业务事件或 LLM Structured Output。

例如让模型提取 subject、predicate、object 和 sourceMessageId，但不要让模型直接获得任意写数据库的权限。

应用负责校验允许的 predicate、实体归属、来源、类型和生命周期。对重要业务事实，还需要验证权威数据源。

读取时也不必发送全部事实。先根据当前任务选择，再按 Token Budget 组装。

## 十一、Java 21 最小实验

我们先模拟一个单值事实存储。它不使用 LLM，不做语义搜索，只验证作用范围、更新与旧事件拒绝。

~~~java
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class SemanticMemoryDemo {

    // subject 必须是应用验证过的实体标识。
    record FactKey(String tenantId, String userId,
                   String subject, String predicate) {}

    // sequence 代表应用分配的可信事件顺序。
    record Fact(String value, long sequence, String sourceId) {}

    static class FactStore {
        private final Map<FactKey, Fact> facts = new HashMap<>();

        boolean upsert(FactKey key, Fact candidate) {
            Fact current = facts.get(key);

            // 拒绝旧事件及相同序号的重复写入。
            if (current != null
                    && candidate.sequence() <= current.sequence()) {
                return false;
            }

            facts.put(key, candidate);
            return true;
        }

        Optional<Fact> find(FactKey key) {
            return Optional.ofNullable(facts.get(key));
        }
    }

    static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    public static void main(String[] args) {
        FactStore store = new FactStore();

        FactKey preference = new FactKey(
                "t1", "u1", "user-profile", "java.version");
        FactKey project = new FactKey(
                "t1", "u1", "legacy-project", "java.version");

        store.upsert(preference, new Fact("17", 1, "msg-1"));
        store.upsert(preference, new Fact("21", 3, "msg-3"));

        // 异步处理导致旧消息晚到。
        check(!store.upsert(preference,
                new Fact("17", 2, "msg-2")), "旧事实不应覆盖新事实");

        store.upsert(project, new Fact("8", 4, "msg-4"));

        check(store.find(preference).orElseThrow().value().equals("21"),
                "全局偏好应该为21");
        check(store.find(project).orElseThrow().value().equals("8"),
                "项目约束应该为8");

        FactKey otherUser = new FactKey(
                "t1", "u2", "user-profile", "java.version");
        check(store.find(otherUser).isEmpty(), "用户隔离失败");

        FactKey otherTenant = new FactKey(
                "t2", "u1", "user-profile", "java.version");
        check(store.find(otherTenant).isEmpty(), "租户隔离失败");

        System.out.println("All checks passed");
    }
}
~~~

保存为 SemanticMemoryDemo.java，使用 Java 21 执行：

~~~bash
java SemanticMemoryDemo.java
~~~

预期输出 All checks passed。

本示例尚未实际编译运行。它只支持单值属性，未实现多值关系、持久化、并发保护、来源验证、删除和真实权限系统。事件序号必须来自可信应用，而不是模型生成。HashMap 的先查后写不具备生产级原子性。

## 十二、如何映射到 MySQL？

一种简化的单值事实表：

~~~sql
CREATE TABLE semantic_fact (
    tenant_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    subject_id VARCHAR(128) NOT NULL,
    predicate VARCHAR(128) NOT NULL,
    fact_value TEXT NOT NULL,
    event_sequence BIGINT NOT NULL,
    source_id VARCHAR(128) NOT NULL,
    PRIMARY KEY (tenant_id, user_id, subject_id, predicate)
);
~~~

唯一键决定一条事实的身份。更新时还需要比较 event_sequence，并通过原子更新或事务处理并发。

如果 predicate 是多值关系，这个主键就不够，需要增加关系对象标识或单独建关系表。

如果需要历史版本、有效时间和撤销记录，也需要额外结构。这里不把教学表当成完整生产 Schema。

## 十三、与 RAG 的关系

RAG 可以检索技术文档，Semantic Memory 可以保存关于用户、项目和业务对象的事实。

两者可以共享检索组件，但更新机制可能不同。

例如技术文档中的 API 规格应该随文档版本更新；用户的代码偏好应该随用户明确表达的改变更新；广告账户当前状态应该从业务 API 获取。

当用户询问“按我之前喜欢的方式解释 Google Ads API”时，Context 可以同时包含：

~~~text
用户偏好：先讲原理，再给 Java 代码。
RAG 资料：当前 API 版本的官方文档片段。
当前问题：解释 Google Ads API。
~~~

两种信息互补，而不是相互替代。

## 十四、常见错误

1. 把 Semantic Memory 理解为向量数据库。事实可以用普通数据库存储。
2. 把所有历史消息直接转成事实。历史包含问题、假设、临时要求和错误。
3. 忽略作用范围。项目约束不能直接变成用户全局偏好。
4. 忽略来源与时效。过去观察到的状态不代表现在仍然成立。
5. 把记忆当成授权。事实不能授予工具执行权限。
6. 让模型自己决定所有事实的覆盖关系。应用需要明确更新策略。
7. 将已保存的所有事实注入 Context。检索相关性和预算仍然重要。

## 十五、自测与完成标准

尝试回答：

- Semantic Memory 为什么不等于 Semantic Search？
- Long-term Memory 和 Semantic Memory 是否互斥？
- 用户说本次使用 Java 8，是否应该更新全局偏好？
- 昨天查询到 Campaign 为 PAUSED，今天能否直接使用该状态？
- 为什么单值属性与多值属性需要不同的更新策略？
- 如何避免异步提取的旧事实覆盖新事实？
- 为什么 Memory Store 中的事实不能直接决定工具权限？

掌握标准：能够设计一个最小事实模型，解释其来源、作用范围、更新策略和读取链路，并区分记忆与权威业务数据。

本节不要求引入知识图谱、向量数据库或真实模型提取实验。

---

## 十六、下一节：Episodic Memory

Semantic Memory 主要描述我们知道什么。

Episodic Memory 则关注过去发生了什么：何时、在哪个任务、执行了什么操作、得到了什么结果。

下一节 Node 070 将讨论如何保存历史事件，以及为什么事件记录不能简单采用单值事实的覆盖策略。
