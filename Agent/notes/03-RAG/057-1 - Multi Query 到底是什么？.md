# 057-1 - Multi Query 到底是什么？

> Node 057 · Phase 3：RAG
>
> 上一节我们学习了：
>
> ```text
> Query Rewrite
> = 把一个不完整 / 不适合检索的 Query
>   改成一个更好的 Retrieval Query
> ```
>
> 但即使 Query 已经写得很好，
>
> 还会有另一个问题：
>
> **一个 Query 往往只代表一种表达方式、一个搜索角度。**
>
> 所以这一节要学习：
>
> **Multi Query。**

---

# 一、先用一句话理解 Multi Query

`Multi Query`：

> **针对同一个用户问题，生成多个不同角度的检索 Query，再分别搜索并合并结果。**

例如用户问：

```text
为什么 BIGO Campaign 创建失败？
```

系统可以生成：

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
Query A → Retrieval
Query B → Retrieval
Query C → Retrieval
↓
Merge
↓
Deduplicate
↓
更多候选
```

核心目标：

> **提高 Recall。**

---

# 二、为什么一个 Query 可能不够？

因为用户的表达方式只是：

> **众多可能表达中的一种。**

例如：

```text
广告预算改不了
```

知识库里可能写：

```text
Campaign Budget Update failed
```

也可能写：

```text
Budget modification rejected
```

还可能写：

```text
Restricted account cannot change spending limit
```

虽然 Vector Search 能缓解这个问题，

但：

> **不同 Query 仍然可能把搜索结果带向不同区域。**

所以多生成几个 Query，

可能把单 Query 漏掉的知识召回来。

---

# 三、Multi Query 的本质：多个搜索视角

可以把它想象成：

> 让三个人分别去资料库找同一个答案。

第一个人搜：

```text
BIGO Campaign 创建失败原因
```

第二个人搜：

```text
BIGO Campaign Create API error
```

第三个人搜：

```text
BIGO Campaign 创建限制、参数校验、账户状态
```

三个人：

> 可能找到不同资料。

然后再合并。

这就是 Multi Query 的核心。

---

# 四、Query Rewrite 和 Multi Query 的区别

这个一定要分清。

## Query Rewrite

```text
原 Query
↓
一个更好的 Query
```

例如：

```text
那昨天呢？
↓
campaign 123 昨日消耗表现
```

目标：

> **把 Query 补完整。**

## Multi Query

```text
一个明确问题
↓
多个不同角度 Query
```

例如：

```text
为什么 BIGO Campaign 创建失败？
↓
Query A
Query B
Query C
```

目标：

> **扩大搜索覆盖面。**

---

# 五、Rewrite 和 Multi Query 可以一起用

真实流程可能是：

```text
User:
那预算这一块呢？
```

先 Rewrite：

```text
BIGO Campaign 创建失败中的预算相关原因
```

再 Multi Query：

```text
Query A:
BIGO Campaign 创建预算失败原因

Query B:
BIGO Campaign Budget validation error

Query C:
BIGO Campaign Create budget restriction
```

然后：

```text
分别 Retrieval
↓
Merge
```

所以：

> **Rewrite 解决“原 Query 不完整”，Multi Query 解决“单 Query 覆盖不足”。**

---

# 六、Multi Query 最常见的生成方式

最容易理解的是：

> **让 LLM 生成多个 Retrieval Query。**

Prompt 可以类似：

```text
根据用户问题生成 3 条不同角度的检索 Query。

要求：
1. 保持原始意图不变
2. 不编造未知事实
3. 每条 Query 应该有明显差异
4. 适合知识库检索
5. 只输出 Query
```

输出：

```text
1. ...
2. ...
3. ...
```

---

# 七、为什么不能只是“换几个近义词”？

错误的 Multi Query：

```text
Query A:
BIGO Campaign 创建失败原因

Query B:
BIGO Campaign 创建失败的原因

Query C:
BIGO Campaign 为什么创建失败
```

这三条：

> 几乎一样。

它们大概率搜到：

> 几乎同一批 Chunk。

这样只增加：

- 查询次数
- Latency
- 成本

却没有真正提升 Recall。

---

# 八、好的 Multi Query 应该有“角度差异”

例如：

原问题：

```text
为什么 BIGO Campaign 创建失败？
```

可以生成：

## Query A：直接问题

```text
BIGO Campaign 创建失败原因
```

## Query B：接口 / 错误角度

```text
BIGO Campaign Create API error
```

## Query C：约束 / 规则角度

```text
BIGO Campaign 创建限制 参数校验 账户状态 预算要求
```

三条 Query：

> 语义相关，但搜索重点不同。

这才有意义。

---

# 九、Multi Query 为什么能提高 Recall？

假设正确 Chunk：

```text
Chunk X:
Campaign creation is rejected when advertiser status is restricted.
```

Query A：

```text
BIGO Campaign 创建失败原因
```

可能排：

```text
Rank 12
```

Top K = 10，

所以漏了。

但 Query C：

```text
BIGO Campaign 创建限制 账户状态
```

可能让 Chunk X 排到：

```text
Rank 2
```

于是被召回。

所以 Multi Query 的价值是：

> **用不同 Query 改变 Ranking，从而补回单 Query 漏掉的候选。**

---

# 十、Multi Query 和 Top K 的关系

假设：

```text
3 个 Query
每个 Top K = 10
```

理论上最多得到：

```text
30 条结果
```

但实际会有大量重复。

例如：

```text
Query A → A B C D E
Query B → A C F G H
Query C → B C I J K
```

合并后：

```text
A B C D E F G H I J K
```

只有：

```text
11 条唯一 Chunk
```

所以 Multi Query 后必须：

> **Merge + Deduplicate。**

---

# 十一、Deduplicate 是什么？

`Deduplicate`：

> **去重。**

如果三个 Query 都搜到同一个：

```text
chunkId = chunk-123
```

最终候选里：

> 不应该出现三遍。

应该根据：

```text
chunkId
documentId + chunkIndex
```

之类的唯一标识去重。

所以 Metadata 里的：

```text
chunkId
```

又发挥作用了。

---

# 十二、重复出现是不是完全没价值？

不是。

虽然最终要去重，

但：

> **同一个 Chunk 被多个 Query 同时召回，本身可以作为强相关信号。**

例如：

```text
Chunk A
被 Query 1 / 2 / 3 都搜到
```

而 Chunk B：

```text
只被 Query 3 搜到
```

那 Chunk A 可能更稳定地相关。

这个信号以后可以用于：

- Fusion
- Voting
- Ranking
- Rerank 输入

---

# 十三、Multi Query 和 Hybrid Search 的关系

Hybrid Search：

```text
一个 Query
↓
Vector Search + BM25
```

Multi Query：

```text
多个 Query
↓
分别 Retrieval
```

两者可以组合。

例如：

```text
Query A
↓
Vector + BM25

Query B
↓
Vector + BM25

Query C
↓
Vector + BM25
```

然后：

```text
全部候选
↓
Merge / Deduplicate / Fusion
```

这已经是比较强的 Retrieval Pipeline。

---

# 十四、这样不是查询次数暴涨了吗？

是。

假设：

```text
3 个 Query
×
2 种 Retrieval
```

可能意味着：

```text
3 次 Vector Search
+
3 次 BM25 Search
```

总共：

> 6 路检索。

所以 Multi Query 会增加：

- Latency
- Search QPS
- 成本
- Merge 复杂度
- Debug 难度

因此：

> **Multi Query 不是无脑越多越好。**

---

# 十五、Query 数量不是越多越好

你可能想：

```text
3 个 Query 能提高 Recall
那 30 个 Query 不是更强？
```

通常不是。

随着 Query 数量增加：

> 新增 Query 很容易开始重复。

然后带来：

- 大量重复结果
- 更多噪声
- 更高延迟
- 更高成本

所以实际常见思路可能是：

```text
2 ~ 5 个高质量 Query
```

而不是：

```text
生成 100 个 Query
```

具体数量仍然要 Evaluation。

---

# 十六、Multi Query 的另一个风险：Query Drift

`Query Drift`：

> **生成出来的 Query 慢慢偏离了用户原始意图。**

例如原问题：

```text
BIGO Campaign 创建失败原因
```

错误生成：

```text
BIGO Campaign 投放效果优化
```

这已经：

> 从“创建失败”漂移到了“效果优化”。

如果拿去 Retrieval：

> 会召回大量无关文档。

所以 Multi Query 的关键约束：

> **角度可以不同，意图不能漂移。**

---

# 十七、如何减少 Query Drift？

Prompt 可以明确要求：

```text
所有 Query 必须回答同一个原始问题。
不要引入新任务。
不要增加未知实体。
不要从“故障原因”扩展到“优化建议”等其他主题。
```

另外可以：

> 对生成结果再做简单校验。

例如：

- 核心实体是否保留
- 业务范围是否一致
- 是否出现未知 ID
- 是否明显改变 intent

---

# 十八、Multi Query 也不能编造事实

和 Query Rewrite 一样。

原问题：

```text
BIGO Campaign 创建失败
```

不能生成：

```text
campaign 123 因预算低于 20 美元创建失败
```

因为：

```text
123
20 美元
```

都不是已知事实。

可以生成：

```text
BIGO Campaign 创建预算限制
```

因为这是：

> 搜索角度。

不是：

> 预先断言事实。

---

# 十九、Multi Query 可以按“子问题”生成吗？

可以，

但要注意：

> 这已经开始接近 Query Decomposition。

例如问题：

```text
为什么 Campaign 创建失败，怎么排查？
```

可以拆：

```text
Query A:
Campaign 创建失败常见原因

Query B:
Campaign 创建失败错误码

Query C:
Campaign 创建失败排查步骤
```

这种已经不只是：

> 同义改写。

而是：

> 从多个子角度检索。

在工程上很常见。

---

# 二十、Multi Query 和 Query Decomposition 的区别

可以先粗略理解：

## Multi Query

> 对同一个问题生成多个搜索表达。

## Query Decomposition

> 把复杂问题拆成多个子问题。

例如：

```text
比较 BIGO 和 Meta 的 Campaign Budget 规则
```

Decomposition：

```text
Sub Query 1:
BIGO Campaign Budget Rule

Sub Query 2:
Meta Campaign Budget Rule
```

然后再综合。

两者有重叠，

不同框架命名也不完全统一。

当前先掌握：

> **一个 Query 不一定够，可以从多个角度召回。**

---

# 二十一、一个广告业务完整例子

用户：

```text
BIGO Campaign 创建失败，可能是什么原因？
```

Multi Query：

```text
Q1:
BIGO Campaign 创建失败原因

Q2:
BIGO Campaign Create API 常见错误码

Q3:
BIGO Campaign 创建参数校验、预算、账户状态限制
```

每条 Query：

```text
Hybrid Search
Top 10
```

结果：

```text
Q1 → A B C D
Q2 → C E F
Q3 → A F G H
```

Merge：

```text
A B C D E F G H
```

然后：

```text
Rerank
↓
Top 5
```

最终得到：

> 更完整的证据集合。

---

# 二十二、Multi Query 和 Rerank 的关系

这两个特别容易一起出现。

Multi Query：

> **扩大候选集合。**

Rerank：

> **把扩大后的候选重新精排。**

例如：

```text
3 个 Query
↓
各自 Top 10
↓
Merge 后 21 条
↓
Reranker
↓
Top 5
```

这非常合理。

因为 Multi Query 会：

> 增加 Recall，

但也会：

> 增加 Noise。

Rerank 正好负责：

> 再把真正相关的结果挑出来。

---

# 二十三、为什么 Multi Query 后更需要 Rerank？

因为不同 Query 会带来：

> 更多、更杂的候选。

例如：

```text
Q1 强调“创建失败”
Q2 强调“错误码”
Q3 强调“参数限制”
```

它们找到的内容各不相同。

这时候单纯：

```text
Merge
↓
直接塞给 LLM
```

可能 Context 太杂。

所以：

```text
Multi Query
↓
More Recall
↓
Rerank
↓
Better Precision
```

这是非常典型的组合。

---

# 二十四、Multi Query 和 Context Noise 的关系

Multi Query 最大的副作用之一：

> **候选更多。**

候选更多就意味着：

> Context Noise 风险更高。

所以最终不能：

```text
3 个 Query × Top 10
= 30 条
全部塞给 LLM
```

而应该：

```text
Merge
↓
Deduplicate
↓
Fusion / Rerank
↓
Final Top K
```

这和 Node 053 Top K 完全连起来了。

---

# 二十五、Multi Query 可以并行执行吗？

可以。

如果多个 Query 互相独立：

```text
Q1 → Search
Q2 → Search
Q3 → Search
```

可以并行。

概念上：

```text
        ┌→ Q1 Retrieval
User ───┼→ Q2 Retrieval
        └→ Q3 Retrieval
             ↓
           Join
             ↓
           Merge
```

这样可以降低：

> 串行查询造成的总延迟。

---

# 二十六、Java 里可以怎么理解并行？

概念上可能是：

```java
CompletableFuture<List<Result>> f1 =
        searchAsync(query1);

CompletableFuture<List<Result>> f2 =
        searchAsync(query2);

CompletableFuture<List<Result>> f3 =
        searchAsync(query3);
```

然后：

```text
allOf
↓
Merge
↓
Deduplicate
```

你之前学过 CompletableFuture，

所以这个工程形态应该很熟悉。

---

# 二十七、并行不等于无限并发

如果模型生成：

```text
50 个 Query
```

然后一次性并发 50 路 Retrieval，

可能给：

- Vector DB
- Elasticsearch
- OpenSearch
- Search Service

带来压力。

所以 Application 仍然应该限制：

```text
maxQueries = 3
or
maxQueries = 5
```

这和 Tool Call 的：

> 参数边界 / 并发边界

是同一种工程思想。

---

# 二十八、Multi Query 生成结果最好结构化

例如：

```json
{
  "queries": [
    "BIGO Campaign 创建失败原因",
    "BIGO Campaign Create API 常见错误",
    "BIGO Campaign 创建参数与账户状态限制"
  ]
}
```

这样 Java 侧：

> 更容易解析和限制数量。

比模型自由输出：

```text
我觉得你可以从三个角度搜……
```

稳定得多。

---

# 二十九、可以给 Query 分类吗？

可以。

例如：

```json
{
  "queries": [
    {
      "type": "general",
      "query": "BIGO Campaign 创建失败原因"
    },
    {
      "type": "error",
      "query": "BIGO Campaign Create API 常见错误码"
    },
    {
      "type": "constraint",
      "query": "BIGO Campaign 创建参数与账户状态限制"
    }
  ]
}
```

这样后面 Debug 时更清楚：

> 每条 Query 想覆盖哪个角度。

但当前不需要一开始就设计很复杂。

---

# 三十、Multi Query 是否每次都需要？

不需要。

例如：

```text
BUDGET_UPDATE_DENIED
```

非常明确。

直接：

```text
Keyword Search / Hybrid Search
```

可能就够了。

再生成：

```text
3 个 Query
```

反而：

> 增加成本和延迟。

所以和 Rewrite 一样，

Multi Query 也可以有：

> **Multi Query Gate。**

---

# 三十一、什么问题更适合 Multi Query？

通常：

## 1. 宽泛问题

```text
Campaign 创建失败可能有哪些原因？
```

## 2. 总结型问题

```text
总结预算修改失败的常见场景
```

## 3. 多角度问题

```text
为什么失败，怎么排查，怎么解决？
```

## 4. 知识表达差异大的问题

用户语言和知识库术语差异明显。

这些情况：

> Multi Query 更可能有价值。

---

# 三十二、什么问题不一定需要 Multi Query？

例如：

```text
错误码 E40217 是什么？
```

```text
budget_cap_rule 字段定义
```

```text
GoogleJsonResponseException 403
```

这类：

> 目标非常明确。

单 Query + Keyword / Hybrid Search 就可能很好。

---

# 三十三、Multi Query 和成本

Multi Query 成本主要来自两部分。

## 1. Query Generation

如果用 LLM 生成多个 Query：

> 多一次模型调用。

## 2. Retrieval

例如：

```text
3 Query
×
Hybrid Search
```

会增加搜索请求。

所以它不是免费增强。

应该问：

> **Recall 提升值不值得这些成本？**

---

# 三十四、Multi Query 怎么做 Evaluation？

准备固定 Query Set。

分别测试：

```text
Single Query
vs
Multi Query
```

观察：

- Hit@K
- Recall@K
- Expected Chunk Rank
- Unique Candidates
- Duplicate Rate
- Noise
- Latency
- Search Request Count
- Final Answer Quality

如果：

```text
Recall 只提高 1%
Latency 翻 3 倍
```

那未必值得。

---

# 三十五、Duplicate Rate 为什么值得看？

假设：

```text
3 个 Query
×
Top 10
=
30 个结果
```

但去重后：

```text
只有 11 个
```

说明：

> 多个 Query 搜到的结果非常重合。

这可能意味着：

- Multi Query 差异不够
- 原始单 Query 已经很好
- 数据库结果非常集中

所以：

> **Duplicate Rate 可以帮助判断 Multi Query 是否真的带来了新覆盖。**

---

# 三十六、Unique Recall 更重要

Multi Query 真正想要的不是：

> “搜索次数更多”。

而是：

> **召回更多单 Query 没有召回到的正确 Chunk。**

所以最有价值的问题是：

```text
Multi Query 新增的唯一候选里，
有没有真正相关的知识？
```

如果新增全是噪声：

> 就没有价值。

---

# 三十七、Multi Query 和 Fusion 的关系

多个 Query 搜完后，

需要解决：

> 不同 Query 的排名怎么合并？

例如：

```text
Q1:
A B C

Q2:
C D A

Q3:
E A F
```

可以：

- 简单去重
- 统计出现次数
- Rank Fusion
- RRF
- 后续 Rerank

所以 Node 055 学过的：

> **Fusion 思维**

这里又会出现。

---

# 三十八、可以对 Query 本身加权吗？

可以。

例如：

```text
Original Query
weight = 1.0

Generated Query A
weight = 0.8

Generated Query B
weight = 0.8
```

因为你可能认为：

> 用户原始 Query 应该更可信。

但这是更高级的调优。

当前只需要知道：

> 有这种工程空间。

不需要实现。

---

# 三十九、原始 Query 要不要保留？

通常很值得。

例如：

```text
Original Query
+
Generated Query A
+
Generated Query B
```

一起检索。

原因是：

> Rewrite / Multi Query Model 也可能把原始表达中的某些精确词丢掉。

保留 Original Query：

> 可以降低这种风险。

---

# 四十、一个完整 Query Processing Pipeline

现在可以串起来：

```text
User Query
↓
Need Rewrite?
↓
Standalone Query
↓
Need Multi Query?
↓
Query A / B / C
↓
Metadata Filter
↓
Hybrid Search
↓
Merge / Deduplicate / Fusion
↓
Rerank
↓
Final Top K
↓
Context
↓
LLM
```

这已经是一个非常完整的 Retrieval Pipeline 了。

---

# 四十一、一个广告业务完整例子

用户对话：

```text
User:
BIGO Campaign 创建总失败。

Assistant:
……

User:
预算这一块可能有哪些问题？
```

先 Rewrite：

```text
BIGO Campaign 创建失败中的预算相关问题
```

再 Multi Query：

```text
Q1:
BIGO Campaign 创建预算限制

Q2:
BIGO Campaign Create budget validation error

Q3:
BIGO Campaign 创建 minimum budget / budget cap / account restriction
```

然后每条：

```text
Hybrid Search
Top 10
```

最后：

```text
Merge
↓
Deduplicate
↓
Rerank
↓
Top 5
```

这就是一个比较真实的企业 RAG Retrieval。

---

# 四十二、Multi Query Debug 看什么？

如果系统结果变差，

可以检查：

```text
Original Query
Rewritten Query
Generated Queries
每条 Query 的 Top K
Unique Candidates
Duplicate Rate
Final Rerank Result
```

例如发现：

```text
Q3:
BIGO Campaign 投放优化
```

那就知道：

> Query Drift 了。

不是 Vector DB 的问题。

---

# 四十三、Multi Query 的日志建议

可以记录：

```text
requestId
originalQuery
rewrittenQuery
generatedQueries[]
retrievalStrategy
resultsPerQuery
uniqueCandidateCount
duplicateCount
finalTopK
latency
```

这样以后：

> Retrieval Debug 会非常清楚。

---

# 四十四、Multi Query 和 Agent 有什么关系？

Agent 其实也可能自己：

> 规划多个搜索动作。

例如：

```text
先搜 Campaign Create Error
再搜 Budget Restriction
再搜 Account Status
```

这和 Multi Query 的思想很接近。

区别在于：

> Multi Query 通常是 Retrieval Pipeline 中较固定的策略。

而 Agent Planning：

> 可能动态决定下一步搜什么。

当前先把 Multi Query 当作：

> **RAG Retrieval Strategy。**

---

# 四十五、Multi Query 和 Tool Calling 也可以结合

例如某些 Query：

```text
查知识库
```

另一些：

```text
查实时 Campaign 数据
```

这时候真正的 Agent 可能：

```text
RAG Search
+
Database Tool
+
API Tool
```

但这已经是后面更复杂的 Agent Orchestration。

Node 057 只聚焦：

> **知识检索里的多 Query。**

---

# 四十六、Agent Engineer 要掌握到什么程度？

这一节属于：

> **RAG Query Processing / Retrieval Strategy 核心知识。**

需要掌握：

1. Multi Query 是一个问题生成多个 Retrieval Query。
2. 核心目标是从不同搜索角度提高 Recall。
3. Multi Query 不等于简单同义改写。
4. 多个 Query 应保持原意，但有明显搜索角度差异。
5. Retrieval 后需要 Merge + Deduplicate。
6. 同一个 Chunk 被多个 Query 命中是有价值的信号。
7. Multi Query 会增加 Noise、Latency 和 Cost。
8. Query 数量不是越多越好。
9. Multi Query 常和 Hybrid Search、Fusion、Rerank 一起使用。
10. 是否值得使用要通过 Evaluation 判断。

---

# 四十七、哪些东西当前可以当黑盒？

暂时不用深入：

- Multi Query 专用模型训练
- Query Diversity 数学度量
- Maximal Marginal Relevance 的公式
- Search Planner 训练方法
- Query Generation RL
- Learning-to-Retrieve
- 大规模搜索编排算法

当前目标：

> **理解为什么多个检索视角可以提高 Recall，以及它带来的成本和噪声。**

---

# 四十八、Node 057 最后只记住 8 件事

## 1.

> **Multi Query = 一个问题生成多个不同角度的 Retrieval Query。**

## 2.

> **核心目标是提高 Recall，而不是单纯增加搜索次数。**

## 3.

```text
Query Rewrite
= 把一个 Query 改好

Multi Query
= 从一个问题生成多个 Query
```

## 4.

> **多个 Query 应该有搜索角度差异，但不能偏离原始意图。**

## 5.

> **多路结果需要 Merge + Deduplicate。**

## 6.

> **Multi Query 会提高 Recall，也会增加 Noise、Latency、Cost。**

## 7.

```text
Multi Query
↓
更多候选
↓
Rerank
↓
少量高质量结果
```

是非常典型的组合。

## 8.

> **是否使用 Multi Query、生成几个 Query，都应该通过真实 Evaluation 决定。**

---

# 四十九、下一步

下一节：

> **Node 058：Rerank**

我们终于要正式进入：

```text
Retrieve Top 30
↓
Reranker
↓
Top 5
```

前面学的：

- Vector Search
- BM25
- Hybrid Search
- Query Rewrite
- Multi Query

都在努力：

> **把正确候选召回来。**

而 Node 058 要解决的是：

> **候选已经有了，谁才真正最相关？**

也就是：

> **Recall 之后，进一步提高 Precision。**
