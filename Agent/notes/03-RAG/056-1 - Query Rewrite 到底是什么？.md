# 056-1 - Query Rewrite 到底是什么？

> Node 056 · Phase 3：RAG
>
> 到目前为止，我们已经学会了很多“怎么搜”的能力：
>
> ```text
> Metadata Filter
> Top K
> Vector Search
> BM25
> Hybrid Search
> ```
>
> 但这里有一个更基础的问题：
>
> **如果用户原始 Query 本身就写得很差，再强的 Retrieval 也可能搜不好。**
>
> 所以这一节要学习：
>
> **Query Rewrite。**

---

# 一、先用一句话理解 Query Rewrite

`Query Rewrite`：

> **把用户原始问题改写成更完整、更明确、更适合检索的查询。**

例如对话：

```text
用户：
campaign 123 今天消耗怎么样？

助手：
……

用户：
那昨天呢？
```

第二句：

```text
那昨天呢？
```

如果直接拿去搜：

> 信息几乎不完整。

真正适合 Retrieval 的 Query 应该更像：

```text
campaign 123 昨日消耗表现
```

这就是 Query Rewrite。

---

# 二、为什么用户 Query 经常“不适合直接搜索”？

因为用户说话不是为了：

> 给搜索引擎写标准查询语句。

用户会大量使用：

- 省略
- 指代
- 口语
- 上下文
- 模糊词
- 简写
- 错别字
- 多轮对话中的承接

例如：

```text
这个呢？
```

```text
昨天咋样？
```

```text
那另一个呢？
```

```text
还是不行，为什么？
```

这些话：

> 人结合上下文很容易理解。

但 Retrieval System 单独看这一句：

> 很难知道用户到底在搜什么。

---

# 三、Query Rewrite 的本质不是“改意思”

这是非常重要的边界。

Query Rewrite 的目标是：

> **保留用户原始意图，同时补全检索所需的信息。**

不是：

> 替用户创造一个新的问题。

例如：

```text
用户：
那昨天呢？
```

上下文明确是：

```text
campaign 123 今天消耗
```

那么可以 Rewrite：

```text
campaign 123 昨日消耗表现
```

这是合理的。

但如果上下文里根本没有 campaignId，

就不能凭空改成：

```text
campaign 123 昨日消耗表现
```

因为：

> **Rewrite 不能编造事实。**

---

# 四、User Query 和 Retrieval Query 可以不是同一句话

这个心智模型很重要。

用户输入：

```text
那昨天呢？
```

这是：

> **User Query。**

系统内部生成：

```text
campaign 123 昨日消耗表现
```

这是：

> **Retrieval Query。**

然后：

```text
Retrieval Query
↓
Vector Search / BM25 / Hybrid Search
```

所以：

> 用户怎么说，和系统最终怎么搜，可以分开。

---

# 五、为什么这件事对多轮对话特别重要？

因为多轮对话天然存在：

> **上下文省略。**

例如：

```text
User:
BIGO 的预算修改限制是什么？

Assistant:
……

User:
Meta 呢？
```

如果第二轮直接搜索：

```text
Meta 呢？
```

效果很差。

Rewrite：

```text
Meta 的 Campaign Budget 修改限制是什么？
```

就清晰得多。

所以 Query Rewrite 在：

> **Conversational RAG**

里特别重要。

---

# 六、另一个例子：代词指代

对话：

```text
User:
Google Ads 的预算规则是什么？

Assistant:
……

User:
它最低能设多少？
```

这里：

```text
它
```

到底是谁？

结合上下文：

```text
Google Ads Budget
```

所以可以 Rewrite：

```text
Google Ads Campaign Budget 的最低预算是多少？
```

这就是：

> **指代消解 + Query Rewrite。**

---

# 七、Query Rewrite 和 Chat History 是什么关系？

Query Rewrite 往往需要：

> **读取必要的对话历史。**

概念上：

```text
Current User Query
+
Relevant Chat History
↓
Rewrite
↓
Standalone Retrieval Query
```

这里有一个非常常见的词：

> **Standalone Query**

意思是：

> **即使把这句话单独拿出来，也能看懂用户在搜什么。**

例如：

原始：

```text
那昨天呢？
```

Standalone Query：

```text
campaign 123 昨日消耗表现
```

---

# 八、为什么叫 Standalone？

因为：

```text
那昨天呢？
```

离开聊天历史：

> 几乎无法理解。

而：

```text
campaign 123 昨日消耗表现
```

即使没有聊天历史：

> 也可以直接拿去 Retrieval。

所以很多 RAG 系统的 Query Rewrite 目标之一就是：

> **把依赖上下文的问题改成独立可检索的问题。**

---

# 九、Query Rewrite 不一定只处理“多轮对话”

即使是单轮 Query，

也可能需要 Rewrite。

例如用户输入：

```text
bigo 预算改不了
```

系统可能 Rewrite 成：

```text
BIGO Campaign Budget Update 修改失败原因
```

为什么？

因为原始 Query：

- 太口语
- 信息组织较差
- 可能缺少领域标准术语

Rewrite 后：

> 更容易同时命中 Vector 和 BM25。

---

# 十、口语转检索语言

用户：

```text
广告钱改不动
```

业务知识库里可能使用：

```text
Campaign Budget Update
Budget Modification
Restricted Account
```

Rewrite 可以把口语变成：

```text
Campaign Budget Update 修改失败原因
```

注意：

> 这不是让用户说“更专业”。

而是：

> 系统内部把用户意图转换成更适合知识库的表达。

---

# 十一、Query Rewrite 可以补充领域术语

例如用户：

```text
谷歌广告那个权限报错
```

如果上下文明确是 Google Ads API，

可以 Rewrite：

```text
Google Ads API permission denied authorization error
```

这样：

- Vector Search 更容易理解语义
- BM25 更容易匹配 `permission`
- 技术文档中的标准术语更容易命中

---

# 十二、Query Rewrite 也可以做规范化

例如：

```text
fb ads
```

可能规范化成：

```text
Meta Ads
```

```text
谷歌广告
```

可能规范化成：

```text
Google Ads
```

```text
bigo ads
```

统一成：

```text
BIGO Ads
```

这种：

> **别名 / Alias Normalization**

也可以视为 Query Processing 的一部分。

---

# 十三、Query Rewrite 和 Metadata Filter 有什么区别？

例如用户说：

```text
BIGO 的预算规则是什么？
```

Query Rewrite 可能生成：

```text
BIGO Campaign Budget Rule
```

而 Metadata Filter：

```text
platform = BIGO
status = ACTIVE
```

区别：

```text
Query Rewrite
= 改搜索文本

Metadata Filter
= 限制搜索范围
```

两者完全可以同时使用。

---

# 十四、一个完整例子

用户：

```text
那昨天呢？
```

聊天上下文：

```text
上一轮正在讨论：
campaign 123 今日消耗
```

Application Context：

```text
tenantId = APUS
platform = BIGO
```

于是：

## Rewrite

```text
campaign 123 昨日消耗表现
```

## Filter

```text
tenantId = APUS
platform = BIGO
```

然后：

```text
Hybrid Search
↓
Top K
↓
Rerank
↓
Context
↓
LLM
```

所以：

> **Rewrite 和 Filter 是两个不同层次的能力。**

---

# 十五、Query Rewrite 和 Query Expansion 有什么关系？

你以后可能看到：

> **Query Expansion**

它通常表示：

> 在原 Query 基础上加入相关词、同义词、领域词。

例如：

```text
预算修改失败
```

扩展成：

```text
预算修改失败
Campaign Budget Update
Budget Modification Error
```

可以把它理解成：

> Query Rewrite 的一种常见方向。

不过不同系统对名词定义可能略有差异。

当前只要理解：

> 都是在 Retrieval 前改善 Query。

---

# 十六、Query Rewrite 和 Multi Query 有什么区别？

这是下一节最重要的铺垫。

## Query Rewrite

通常：

```text
一个原始 Query
↓
一个更好的 Query
```

例如：

```text
那昨天呢？
↓
campaign 123 昨日消耗表现
```

## Multi Query

通常：

```text
一个原始问题
↓
生成多个不同角度的 Query
```

例如：

```text
Query A:
campaign 123 昨日消耗

Query B:
campaign 123 yesterday spend

Query C:
campaign 123 daily cost performance
```

所以：

```text
Rewrite
= 改好一个 Query

Multi Query
= 生成多个 Query
```

---

# 十七、Query Rewrite 和 Rerank 也完全不同

```text
Query Rewrite
= 搜之前处理 Query

Rerank
= 搜之后处理候选
```

完整流程：

```text
User Query
↓
Rewrite
↓
Retrieval
↓
Candidates
↓
Rerank
↓
Final Context
```

不要把前处理和后排序混在一起。

---

# 十八、谁来做 Query Rewrite？

常见方法很多。

例如：

- 规则
- LLM
- 小模型
- 搜索专用模型
- Alias Dictionary
- 多种方法组合

最常见、最容易理解的是：

> **用 LLM 结合 Chat History 做 Rewrite。**

例如 Prompt：

```text
根据聊天历史，
把用户最新问题改写成独立、明确、适合知识库检索的 Query。

不要回答问题。
不要补充未知事实。
只输出改写后的 Query。
```

---

# 十九、为什么 Rewrite Prompt 要说“不要回答问题”？

因为 Rewrite Model 的职责不是：

> 回答用户。

而是：

> 生成 Retrieval Query。

如果不限制，

模型可能输出：

```text
根据上下文，campaign 123 昨天的消耗大概……
```

这就跑偏了。

正确输出应该只是：

```text
campaign 123 昨日消耗表现
```

所以这是一个典型的：

> **任务边界设计。**

---

# 二十、为什么 Rewrite 不能补充未知事实？

假设用户：

```text
那个预算问题呢？
```

历史里只有：

```text
正在讨论 BIGO
```

没有 campaignId。

Rewrite 可以：

```text
BIGO Campaign Budget 问题
```

但不能：

```text
BIGO campaign 123 Budget Update Error
```

因为：

```text
123
```

是模型编的。

所以 Rewrite 的原则：

> **补上下文，不补事实。**

---

# 二十一、什么信息可以用于 Rewrite？

可以来自：

## 1. 当前用户 Query

```text
那昨天呢？
```

## 2. 对话历史

```text
正在讨论 campaign 123 今日消耗
```

## 3. 可信 Application Context

例如：

```text
当前页面 campaignId = 123
platform = BIGO
```

## 4. 业务词典

例如：

```text
fb → Meta
gg → Google Ads
```

但是：

> 权限字段仍然应该用于 Filter，而不是仅仅塞进 Query。

---

# 二十二、不要把所有 Chat History 都塞进 Rewrite

如果用户已经聊了：

```text
100 轮
```

不需要把 100 轮全部给 Rewrite Model。

原因：

- Token 增加
- 噪声增加
- 旧话题干扰
- 延迟增加

更合理的是：

> **只提供和当前问题有关的必要历史。**

这和 Context Engineering 的思想完全一致。

---

# 二十三、Rewrite 本身也会出错

例如原始意图：

```text
Meta 的预算最低是多少？
```

模型 Rewrite 成：

```text
Google Ads minimum budget
```

那后面的 Retrieval 再强：

> 也会搜错方向。

所以：

> **Query Rewrite 是质量增强点，也是潜在错误点。**

这意味着：

> Rewrite 也应该被 Evaluation。

---

# 二十四、Query Rewrite 的错误类型

常见有：

## 1. 改错实体

```text
BIGO → Meta
```

## 2. 编造 ID

```text
campaign 123
```

但历史里没有。

## 3. 丢掉关键约束

用户：

```text
只看 v3
```

Rewrite 却丢了：

```text
v3
```

## 4. 过度扩写

原始问题很简单，

Rewrite 变成：

> 一大段复杂自然语言。

可能反而降低搜索效果。

---

# 二十五、Rewrite 不是越长越好

一个好的 Retrieval Query 通常应该：

> **信息完整，但足够简洁。**

例如：

不推荐：

```text
请你帮我查一下关于 campaign 123 在昨天这一天的广告消耗表现，
尤其关注它可能存在的各种不同情况……
```

更适合：

```text
campaign 123 昨日消耗表现
```

因为 Retrieval Query 的目标不是：

> 写一篇完整 Prompt。

而是：

> **让搜索系统更容易找到相关知识。**

---

# 二十六、Rewrite 也不是必须每次调用 LLM

例如 Query：

```text
BUDGET_UPDATE_DENIED
```

已经非常明确。

没必要：

```text
Query
↓
LLM Rewrite
↓
Search
```

因为：

- 增加延迟
- 增加成本
- 可能把好 Query 改坏

所以可以有：

> **Rewrite Gate。**

判断：

```text
当前 Query 是否需要 Rewrite？
```

---

# 二十七、哪些 Query 往往不需要 Rewrite？

例如：

```text
BUDGET_UPDATE_DENIED
```

```text
GoogleJsonResponseException
```

```text
BIGO Campaign Budget API v3
```

```text
Spring Boot @RequestBody 和 @RequestParam 区别
```

这些已经：

> 足够独立、明确。

直接搜就可以。

---

# 二十八、哪些 Query 很值得 Rewrite？

例如：

```text
那昨天呢？
```

```text
它呢？
```

```text
还是报错
```

```text
这个怎么办？
```

```text
那个预算问题
```

```text
换 Meta 呢？
```

这类 Query：

> 高度依赖上下文。

非常适合 Rewrite。

---

# 二十九、可以用规则判断是否需要 Rewrite 吗？

可以。

例如检测：

- Query 太短
- 包含“这个 / 那个 / 它 / 还是”
- 包含明显指代
- 缺少核心实体
- 当前轮和上一轮强关联

例如：

```java
boolean needRewrite =
        query.length() < 10
        || containsPronoun(query)
        || dependsOnPreviousTurn(query);
```

这只是概念示例。

真实系统可以：

> 规则 + 模型判断

结合。

---

# 三十、Rewrite 和 Keyword Search 的关系

Query Rewrite 可以补充标准术语。

例如用户：

```text
谷歌那个 403 权限问题
```

Rewrite：

```text
Google Ads API 403 permission denied GoogleJsonResponseException
```

这样：

> BM25 更容易精确匹配关键 Token。

所以 Rewrite 不只是为 Vector Search 服务。

它也能改善：

> Keyword Search。

---

# 三十一、Rewrite 和 Vector Search 的关系

用户：

```text
钱改不了
```

Rewrite：

```text
Campaign Budget Update 修改失败
```

Embedding 后：

> Query 的语义更明确。

所以 Vector Search 也可能更准。

---

# 三十二、Rewrite 和 Hybrid Search 的关系

典型流程：

```text
User Query
↓
Query Rewrite
↓
Rewritten Query
↓
┌───────────────┬───────────────┐
│               │               │
Vector Search   BM25 Search
│               │
└───────┬───────┘
        ↓
      Fusion
        ↓
      Top K
```

所以 Query Rewrite：

> 位于多路 Retrieval 之前。

---

# 三十三、一个完整多轮 RAG 例子

对话：

```text
User:
BIGO Campaign 创建失败有哪些常见原因？

Assistant:
……

User:
那预算这一块呢？
```

当前 Query：

```text
那预算这一块呢？
```

Rewrite：

```text
BIGO Campaign 创建失败中的 Budget / 预算相关原因
```

Metadata Filter：

```text
platform = BIGO
status = ACTIVE
```

然后：

```text
Vector Search
+
BM25
↓
Fusion
↓
Rerank
↓
Context
↓
LLM
```

这就是一个比较完整的 Conversational RAG。

---

# 三十四、Query Rewrite 会不会改变用户问题？

理想情况下：

> **只改变表达，不改变意图。**

可以记成：

```text
Meaning
保持不变

Searchability
提高
```

这是 Query Rewrite 的核心。

---

# 三十五、一个非常重要的安全边界

如果用户问：

```text
帮我查另一个公司的内部文档
```

Rewrite Model 可能生成：

```text
company-B internal documents
```

这不代表：

> 用户就有权限访问。

真正 Retrieval 时仍然必须使用：

```text
tenantId = currentTenant
permission = currentPermission
```

所以：

> **Query Rewrite 处理意图，Metadata Filter 处理权限。**

绝不能混淆。

---

# 三十六、不要把权限写进 Query 来代替 Filter

错误：

```text
Query:
company-A 内部文档 + 用户只能看 company-A
```

然后全库搜索。

这只是：

> Prompt / Query 文本。

不是安全边界。

正确：

```text
Query:
内部预算制度

Filter:
tenantId = company-A
```

权限还是：

> **硬 Filter。**

---

# 三十七、Query Rewrite 也可以处理时间表达

例如当前日期明确时：

```text
昨天
今天
上周
这个月
```

可以转成更明确的时间语义。

例如：

```text
昨天的 Campaign 消耗
```

Rewrite 成：

```text
2026-12-14 Campaign 消耗
```

如果系统需要精确搜索，

时间也可能同时变成 Metadata Filter：

```text
date = 2026-12-14
```

所以时间信息可以同时影响：

- Query
- Filter

具体取决于数据结构。

---

# 三十八、Query Rewrite 是否应该使用 LLM 的预训练知识？

原则上：

> **尽量不要让它靠世界知识猜业务事实。**

例如：

```text
那个接口新版
```

如果历史没说明版本，

模型不能自己决定：

```text
v3
```

即使模型“觉得” v3 是最新版。

因为企业 RAG 更重要的是：

> **基于当前上下文和可信数据改写。**

不是：

> 根据模型记忆脑补。

---

# 三十九、Query Rewrite 的输出最好结构化吗？

可以。

简单场景：

```text
只输出一条 Query
```

就够了。

更工程化可以：

```json
{
  "needRewrite": true,
  "query": "BIGO Campaign Budget Update 修改失败原因"
}
```

甚至：

```json
{
  "query": "...",
  "entities": {
    "platform": "BIGO"
  }
}
```

但要注意：

> `tenantId / permission` 等安全字段不能因为模型输出了就直接信任。

---

# 四十、一个 Java 最小结构

例如：

```java
record RewriteResult(
        boolean rewritten,
        String query
) {}
```

流程：

```java
RewriteResult result =
        queryRewriter.rewrite(
                chatHistory,
                currentQuery
        );

String retrievalQuery = result.query();

List<Chunk> chunks =
        retriever.search(
                retrievalQuery,
                trustedFilter
        );
```

这里：

```text
query
来自 Rewrite

trustedFilter
来自 Application Context
```

职责非常清晰。

---

# 四十一、Query Rewrite 怎么 Debug？

假设用户说：

> “知识库明明有，为什么搜不到？”

不要只看 Retrieval Result。

还要看：

```text
Original Query
↓
Rewritten Query
↓
Filter
↓
Retrieval Result
```

例如：

```text
Original:
Meta 呢？

Rewrite:
Google Ads Budget Rule
```

那就很明显：

> 问题出在 Rewrite。

不是 Embedding，

也不是 BM25。

---

# 四十二、为什么要记录 Original Query 和 Rewritten Query？

因为以后 Evaluation / Debug 时需要知道：

> 系统到底拿什么去搜了。

建议日志中保留：

```text
originalQuery
rewrittenQuery
rewriteUsed
retrievalStrategy
filters
topK
```

这样查问题会非常方便。

---

# 四十三、Rewrite Evaluation 看什么？

可以准备固定 Case：

## Case 1：指代

```text
上一轮：BIGO Budget
当前：Meta 呢？
```

期望：

```text
Meta Campaign Budget ...
```

## Case 2：省略

```text
上一轮：campaign 123 今日消耗
当前：昨天呢？
```

期望：

```text
campaign 123 昨日消耗
```

## Case 3：已经完整

```text
BUDGET_UPDATE_DENIED
```

期望：

> 不乱改。

所以 Rewrite Evaluation 不只是：

> “有没有改写”。

还要看：

> **该不该改、改得对不对。**

---

# 四十四、Query Rewrite 不是越智能越好

一个稳定的 Rewrite 系统往往应该：

> 保守。

宁可：

```text
少补一点
```

也不要：

```text
编一个不存在的实体 / ID / 版本
```

因为：

> 错误 Rewrite 会把整个 Retrieval 带偏。

---

# 四十五、Query Rewrite 和 Search Engine 的 Query Processing

传统搜索引擎也会做很多 Query Processing：

- 拼写纠正
- 同义词
- 分词
- Normalization
- Expansion

LLM RAG 里的 Query Rewrite：

> 可以看成更强、更上下文化的 Query Processing。

它能理解：

```text
聊天历史
指代
省略
业务语义
```

这是传统规则系统不容易做到的地方。

---

# 四十六、Agent Engineer 要掌握到什么程度？

这一节属于：

> **RAG Query Processing 核心知识。**

需要掌握：

1. 用户原始 Query 不一定适合直接 Retrieval。
2. Query Rewrite 的目标是提升 Searchability，不改变用户意图。
3. 多轮对话中的省略和指代是最典型场景。
4. Rewrite 常把 Context-dependent Query 变成 Standalone Query。
5. Rewrite 可以结合必要 Chat History。
6. 不能编造历史中不存在的事实。
7. Rewrite 和 Metadata Filter 职责不同。
8. Rewrite 和 Multi Query 不同。
9. Rewrite 本身可能出错，需要日志和 Evaluation。
10. 已经足够清晰的 Query 不一定需要 Rewrite。

---

# 四十七、哪些东西当前可以当黑盒？

现在不用深入：

- 专门 Query Rewriter 模型训练
- Coreference Resolution 算法
- Query Understanding 模型内部结构
- Search Intent Classification 训练方法
- Rewrite Model Fine-tuning
- RL / Learning-to-Rewrite
- 大规模搜索引擎 Query Planner

我们现在需要掌握的是：

> **什么时候需要 Rewrite，以及 Rewrite 在 Retrieval Pipeline 里的职责。**

---

# 四十八、Node 056 最后只记住 8 件事

## 1.

> **Query Rewrite = 把用户原始问题改成更完整、明确、适合检索的 Query。**

## 2.

```text
User Query
≠
Retrieval Query
```

它们可以不同。

## 3.

> **多轮对话中的省略、代词、承接，是 Query Rewrite 最重要的场景。**

## 4.

> **Rewrite 要补上下文，但不能编造事实。**

## 5.

```text
Query Rewrite
= 改搜索文本

Metadata Filter
= 限制搜索范围 / 权限
```

## 6.

> **已经明确完整的 Query 不一定需要 Rewrite。**

## 7.

> **Rewrite 出错会直接带偏 Retrieval，所以必须记录 Original / Rewritten Query 并做 Evaluation。**

## 8.

```text
Rewrite
= 生成一个更好的 Query

Multi Query
= 生成多个不同 Query
```

---

# 四十九、下一步

下一节：

> **Node 057：Multi Query**

我们会继续解决一个问题：

> **一个 Query 表达方式再好，也可能只覆盖一种搜索角度。**

例如用户问：

```text
为什么 BIGO Campaign 创建失败？
```

可以生成：

```text
Query A:
BIGO Campaign 创建失败原因

Query B:
BIGO Campaign Create error

Query C:
BIGO Campaign 创建接口常见错误与限制
```

然后：

```text
多个 Query
↓
分别 Retrieval
↓
Merge / Deduplicate
↓
更多候选
```

也就是：

> **用多个搜索角度提高 Recall。**

Node 056 解决：

```text
“原 Query 不完整”
```

Node 057 则继续解决：

> **“单个 Query 覆盖面不够”。**
