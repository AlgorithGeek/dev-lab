# 058-1 - Rerank 到底是什么？

> Node 058 · Phase 3：RAG
>
> 到目前为止，我们已经学习了很多 Retrieval 技术：
>
> ```text
> Vector Search
> BM25
> Hybrid Search
> Query Rewrite
> Multi Query
> ```
>
> 它们的共同目标基本都是：
>
> **尽量把真正相关的知识召回来。**
>
> 但“召回来”还不够。
>
> 因为候选里可能仍然存在大量：
>
> - 只是一点点相似
> - 关键词碰巧重合
> - 语义相关但不回答问题
> - 重复
> - 噪声
>
> 所以这一节要学习：
>
> **Rerank。**

---

# 一、先用一句话理解 Rerank

`Rerank`：

> **对已经召回的一批候选结果，再进行一次更精细的相关性判断和重新排序。**

最典型流程：

```text
Retrieve Top 30
↓
Reranker
↓
Top 5
↓
Context
↓
LLM
```

也就是说：

> Retrieval 先“广撒网”，Rerank 再“精挑细选”。

---

# 二、为什么已经有 Similarity Ranking，还要再排一次？

你可能会问：

> Vector Search 不是已经按相似度排序了吗？
>
> BM25 不是也已经有 Rank 了吗？
>
> 为什么还要 Rerank？

因为第一阶段 Retrieval 的目标通常是：

> **快，并且尽量不要漏。**

它面对的是：

```text
10 万
100 万
1000 万
```

个 Chunk。

所以必须使用：

> **适合大规模检索的快速方法。**

例如：

- Vector ANN Search
- BM25
- Hybrid Fusion

这些非常适合：

> 从海量数据中快速筛出几十个候选。

但它们不一定能对这几十个候选做最精细的判断。

---

# 三、Retrieval 和 Rerank 的核心区别

先记：

```text
Retrieval
= 从海量数据里找候选

Rerank
= 对少量候选做精细排序
```

例如：

```text
100 万 Chunk
↓
Retrieval
↓
Top 30
↓
Reranker
↓
Top 5
```

Retrieval 面对：

> 100 万条。

Reranker 面对：

> 30 条。

因此 Reranker 可以：

> 使用更昂贵、更精细的判断方式。

---

# 四、一个直观例子

用户问：

```text
BIGO restricted 账户为什么不能修改 Campaign Budget？
```

Vector Search 得到：

```text
1. BIGO Account Restriction Overview
2. Campaign Budget Best Practice
3. BIGO Budget Update Rule
4. Account Status Definitions
5. Budget Report Field
6. Restricted Account Budget Update Limitation
```

真正最直接回答问题的可能是：

```text
6. Restricted Account Budget Update Limitation
```

但它因为 Embedding 的整体语义关系：

> 只排第 6。

如果：

```text
Top K = 5
```

直接送给模型，

它甚至会被截掉。

如果先：

```text
Retrieve Top 20
↓
Rerank
```

Reranker 可能判断：

```text
Restricted Account Budget Update Limitation
```

才是最直接回答 Query 的内容，

于是把它排到：

```text
Rank 1
```

这就是 Rerank 的价值。

---

# 五、为什么第一阶段 Ranking 会不够精细？

以 Vector Search 为例。

典型思路：

```text
Query
↓
Embedding
↓
Query Vector

Chunk
↓
Embedding
↓
Chunk Vector

↓
Compare Vector
```

真正比较时：

> Query 和 Chunk 已经分别被压缩成向量。

然后系统计算：

```text
cosine similarity
dot product
distance
```

这种方式：

> 很快。

但它并没有在排序时重新逐字逐句地理解：

> “这个 Chunk 到底有没有真正回答 Query？”

---

# 六、Reranker 可以做更细的 Query-Document 判断

Reranker 常见的核心思路是：

> **把 Query 和候选 Chunk 一起交给一个更精细的相关性模型判断。**

概念上：

```text
Query
+
Chunk A
↓
Relevance Score

Query
+
Chunk B
↓
Relevance Score

Query
+
Chunk C
↓
Relevance Score
```

然后：

```text
按新的 Score 排序
```

所以 Reranker 更关注：

> **这个具体 Chunk 对这个具体 Query 到底有多相关。**

---

# 七、Bi-Encoder 和 Cross-Encoder 的直觉

以后你会经常看到两个词：

```text
Bi-Encoder
Cross-Encoder
```

当前不用深入模型结构。

只记直觉。

## Bi-Encoder

类似 Embedding Retrieval：

```text
Query → Vector

Chunk → Vector

最后比较 Vector
```

优点：

> 可以提前把所有 Chunk Embedding 存起来。

所以非常适合：

> 大规模快速 Retrieval。

---

## Cross-Encoder

更像：

```text
Query + Chunk
↓
模型一起看
↓
Relevance Score
```

Query 和 Chunk：

> 在同一次模型判断中共同参与。

因此模型可以更细地理解：

> 两者之间真正的关系。

这类思想非常适合：

> Rerank。

---

# 八、为什么不直接用 Reranker 搜整个数据库？

因为太贵、太慢。

假设有：

```text
100 万 Chunk
```

如果每个 Query 都：

```text
Query + Chunk 1
Query + Chunk 2
...
Query + Chunk 1,000,000
```

全部送给 Reranker，

成本几乎不可接受。

所以典型设计是：

```text
Cheap + Fast Retrieval
↓
缩小候选
↓
Expensive + Accurate Rerank
```

这就是：

> **两阶段搜索。**

---

# 九、两阶段搜索的核心思想

可以理解为：

## 第一阶段：Recall

目标：

> **别漏掉真正相关的候选。**

例如：

```text
Retrieve Top 30
```

## 第二阶段：Precision

目标：

> **从 30 个里挑出最相关的 5 个。**

例如：

```text
Rerank
↓
Top 5
```

所以：

```text
Retrieval
偏 Recall

Rerank
偏 Precision
```

这是本节最重要的心智模型之一。

---

# 十、Recall 和 Precision 再直觉理解一次

## Recall

关心：

> 正确知识有没有被找进候选集合。

假设真正有用的 3 个 Chunk：

```text
A
B
C
```

Retrieval 找到：

```text
A
B
D
E
F
G
```

那：

> C 漏了。

这属于 Recall 问题。

---

## Precision

关心：

> 找出来的结果里有多少是真的相关。

如果候选：

```text
A
B
D
E
F
G
```

其中真正相关只有：

```text
A
B
```

说明：

> Noise 很多。

这属于 Precision 问题。

---

# 十一、Rerank 不能救“根本没召回”的 Chunk

这是特别重要的一点。

假设真正答案是：

```text
Chunk X
```

但 Retrieval Top 30 里：

> 根本没有 X。

那么 Reranker：

> **没有机会看到它。**

所以它不可能：

> 凭空把 X 排到第一。

因此：

```text
Retrieval Recall
是 Rerank 的前提
```

可以记：

> **Reranker 只能重新排序已有候选，不能复活没被召回的文档。**

---

# 十二、所以 Retrieve K 为什么通常会设得比 Final K 大？

例如最终只希望给 LLM：

```text
5 个 Chunk
```

但第一阶段可能取：

```text
30 个
```

原因就是：

> 给 Reranker 留候选空间。

如果一开始：

```text
Retrieve Top 5
↓
Rerank
↓
Top 5
```

那么 Reranker：

> 只能重新排列这 5 个。

如果真正相关的 Chunk 在原始 Rank 8：

> 还是进不来。

所以常见：

```text
Retrieval K > Final K
```

---

# 十三、但 Retrieval K 也不是越大越好

例如：

```text
Retrieve Top 30
```

可能合理。

但：

```text
Retrieve Top 5000
```

再全部 Rerank，

会带来：

- 高延迟
- 高模型成本
- 大量无意义候选
- Reranker QPS 压力

所以仍然是：

> **Recall 与 Cost 的平衡。**

---

# 十四、一个经典漏斗

以后可以把 RAG Retrieval 想成：

```text
100 万 Chunk
↓
Metadata Filter
↓
10 万合法候选
↓
Hybrid Retrieval
↓
Top 50
↓
Rerank
↓
Top 8
↓
Context Builder
↓
Top 5 / Context Budget
↓
LLM
```

每一层：

> 都在缩小候选。

---

# 十五、Reranker 和 Vector Similarity Score 是一回事吗？

不是。

例如：

```text
Vector Score = 0.91
```

表示：

> Query Vector 与 Chunk Vector 在某种数学度量下较接近。

Reranker：

```text
Relevance Score = ...
```

表示：

> Reranker 模型对 Query-Chunk 相关性的判断。

两者：

- 模型不同
- 算法不同
- 分数范围可能不同
- 不能简单直接比较

---

# 十六、Rerank 后要不要保留原始 Retrieval Score？

建议：

> **保留。**

例如 Result：

```json
{
  "chunkId": "chunk-123",
  "vectorScore": 0.86,
  "bm25Score": 8.7,
  "rerankScore": 0.94
}
```

为什么？

因为 Debug 时很有价值。

你可以看到：

```text
原始 Retrieval 排得怎么样？
Reranker 为什么把它升上来了？
```

---

# 十七、一个候选被 Reranker 大幅升序意味着什么？

例如：

```text
Retrieval Rank = 18
Rerank Rank = 2
```

可能说明：

> 第一阶段能召回它，但初始 Ranking 不够好。

这时可能意味着：

- Embedding 排序精度一般
- BM25 信号不足
- Fusion 权重还可调
- Reranker 很有价值

所以：

> Rerank 前后 Rank 变化本身也是很好的诊断信号。

---

# 十八、如果 Reranker 经常救不回来怎么办？

假设正确 Chunk：

```text
根本不在 Retrieval Top 50
```

那问题通常不在 Reranker。

应该回头查：

- Query Rewrite
- Multi Query
- Metadata Filter
- Chunking
- Embedding
- BM25
- Hybrid Search
- Retrieval Top K

所以 Debug 时要知道：

> **错误发生在哪一层。**

---

# 十九、Reranker 可以是什么？

常见包括：

## 1. 专门的 Rerank Model

输入：

```text
Query + Document
```

输出：

```text
Relevance Score
```

这是非常典型的方案。

## 2. LLM Rerank

让大模型判断：

```text
这些候选里哪些最能回答问题？
```

## 3. 规则 + Model

例如：

- Rerank Score
- 文档版本
- Authority
- Freshness

综合排序。

当前最重要的是理解：

> **Reranker 是一个角色，不绑定唯一算法。**

---

# 二十、为什么专门 Rerank Model 很常见？

因为它通常比通用大模型：

- 更便宜
- 更快
- 输出更稳定
- 专门针对相关性排序训练

所以生产系统中常见：

```text
Embedding Model
用于 Retrieval

Rerank Model
用于精排

LLM
用于最终生成
```

三个模型：

> 可以完全不是同一个。

---

# 二十一、Embedding Model 和 Rerank Model 的职责区别

可以直接记：

```text
Embedding Model
= 把文本变 Vector，支持大规模快速召回

Rerank Model
= 判断 Query 与少量候选的精细相关性
```

这两个不是竞争关系。

而是：

> **粗排 + 精排。**

---

# 二十二、Reranker 会重新读取 Chunk 原文吗？

通常：

> 会读取 Query 和候选 Chunk 的文本。

这就是它和纯 Vector Similarity 很不同的地方。

Vector Search 常常比较：

```text
queryVector
chunkVector
```

Reranker 更可能比较：

```text
Query Text
Chunk Text
```

因此：

> 能利用更细的词序、关系和上下文。

---

# 二十三、为什么 Reranker 判断可能更准？

例如 Query：

```text
BIGO restricted account 是否可以修改 budget？
```

候选 A：

```text
Restricted account cannot update campaign budget.
```

候选 B：

```text
Budget can be updated for active accounts.
```

两篇都包含：

- account
- budget
- update

BM25 都可能很高。

Embedding 也都可能非常接近。

但 Reranker 可以更细地判断：

> Query 真正问的是 restricted account。

所以 A：

> 更直接相关。

---

# 二十四、Rerank 和 Hybrid Search 的关系

前面学过：

```text
Vector Search
+
BM25
↓
Fusion
```

这一步得到：

> Hybrid Candidates。

然后：

```text
Hybrid Top 30
↓
Reranker
↓
Top 5
```

所以：

```text
Hybrid Search
= 多信号召回 + 初步排序

Rerank
= 对候选进一步精排
```

---

# 二十五、Rerank 和 Multi Query 的关系

Multi Query：

> 会扩大候选覆盖面。

例如：

```text
Q1 Top 10
Q2 Top 10
Q3 Top 10
↓
Merge / Deduplicate
↓
21 个候选
```

然后：

```text
Rerank 21
↓
Top 5
```

这是非常自然的组合。

可以记：

```text
Multi Query
提高 Recall

Rerank
压回 Precision
```

---

# 二十六、Rerank 和 Metadata Filter 的关系

权限 Filter：

> 必须在 Rerank 之前保证。

错误：

```text
全库 Retrieval
↓
tenant A + tenant B 候选
↓
Rerank
↓
再过滤
```

这会让：

> 未授权文本进入 Reranker。

更安全的逻辑：

```text
Trusted Permission Filter
↓
合法候选
↓
Retrieval
↓
Rerank
```

所以：

> **Rerank 不是权限系统。**

---

# 二十七、Reranker 不能修复权限错误

即使 Reranker 判断：

```text
tenant B 文档特别相关
```

它也不能因此：

> 有资格返回给 tenant A。

相关性：

> 不能覆盖权限。

这和前面 Metadata Filter 的原则完全一致。

---

# 二十八、Rerank 和 Top K 的关系

这里其实可能有两个 K：

```text
retrievalTopK = 30
finalTopK = 5
```

流程：

```text
Retrieve 30
↓
Rerank
↓
Take 5
```

以后代码里看到：

- topK
- rerankTopN
- finalTopK

不要混。

---

# 二十九、是否可以 Rerank 后再用 Threshold？

可以。

例如：

```text
Rerank Top 5
+
rerankScore >= threshold
```

如果候选整体质量很差，

可能最终：

```text
只剩 2 条
```

甚至：

```text
0 条
```

这比：

> 强行用垃圾证据回答

可能更可靠。

不过具体 Threshold：

> 要根据 Reranker 分数定义和 Evaluation 校准。

---

# 三十、没有好证据时系统应该怎么办？

这是生产 RAG 很重要的问题。

如果 Rerank 后：

```text
所有候选都很差
```

系统可以考虑：

- 明确说资料不足
- 再做一次 Query Rewrite
- 再生成 Multi Query
- 改用其他 Tool / Search
- 请求用户澄清

而不是：

> 随便拿 Top 5 凑 Context。

---

# 三十一、Rerank 会增加多少延迟？

没有固定值。

取决于：

- Rerank Model
- Candidate 数量
- Chunk 长度
- Batch 能力
- 网络调用
- 部署方式

但原则是：

> **候选越多、Chunk 越长，Rerank 成本通常越高。**

所以：

```text
Retrieve 20
vs
Retrieve 200
```

可能差很多。

---

# 三十二、Chunk Size 也会影响 Rerank

如果每个 Chunk：

```text
200 Token
```

和：

```text
2000 Token
```

Reranker 处理成本：

> 不一样。

过长 Chunk 还可能让：

> 真正相关的小段信息被大量无关内容稀释。

所以 Chunking：

> 不只影响 Embedding Retrieval。

也会影响：

> Rerank。

---

# 三十三、Reranker 有输入长度限制吗？

通常有。

任何模型：

> 都有自己的输入限制或推荐长度。

所以如果候选 Chunk 很长，

可能需要：

- 截断
- 合理 Chunking
- 控制候选数量

不能假设：

> 任意长文本都能无限 Rerank。

---

# 三十四、Rerank 是不是必须？

不是。

如果：

```text
知识库很小
Query 很简单
Retrieval 已经非常准
```

直接：

```text
Top 5
→ LLM
```

可能就够了。

Rerank 会：

- 增加成本
- 增加延迟
- 增加系统复杂度

所以依然需要问：

> **它有没有解决真实失败 Case？**

---

# 三十五、哪些系统更值得加 Rerank？

例如：

- 企业复杂知识库
- Hybrid Search 后候选多
- Multi Query 后候选多
- 法律 / 制度 / 技术文档
- 相似文档很多
- 版本接近
- 要求较高准确率
- Top K Noise 明显

这些场景：

> Rerank 通常更有价值。

---

# 三十六、什么时候先不加 Rerank？

做 MVP 时：

```text
Vector Search
↓
Top 5
↓
LLM
```

如果已经很好，

可以先保留简单方案。

之后 Evaluation 发现：

```text
正确 Chunk 经常在 Rank 10~20
但最终 Top 5 不够准
```

再加：

```text
Retrieve Top 30
↓
Rerank
↓
Top 5
```

这样更容易知道：

> Rerank 到底带来了多少收益。

---

# 三十七、一个 Java 最小心智模型

不绑定具体 Provider。

```java
List<Chunk> candidates =
        retriever.search(
                query,
                trustedFilter,
                30
        );

List<RankedChunk> reranked =
        reranker.rerank(
                query,
                candidates
        );

List<RankedChunk> finalChunks =
        reranked.stream()
                .limit(5)
                .toList();
```

最重要的是数据流：

```text
Retriever
→ Candidates

Reranker
→ Better Ordering

Context Builder
→ Final Selection
```

---

# 三十八、一个更完整的数据结构

例如：

```java
record RetrievedChunk(
        String chunkId,
        String text,
        double retrievalScore
) {}

record RankedChunk(
        String chunkId,
        String text,
        double retrievalScore,
        double rerankScore
) {}
```

这样可以：

> 同时保留 Retrieval 与 Rerank 的证据。

Debug 时非常方便。

---

# 三十九、Rerank API 概念上长什么样？

可能类似：

```json
{
  "query": "BIGO restricted account 为什么不能修改 budget",
  "documents": [
    "...",
    "...",
    "..."
  ],
  "top_n": 5
}
```

返回：

```json
[
  {
    "index": 7,
    "relevance_score": 0.96
  },
  {
    "index": 2,
    "relevance_score": 0.91
  }
]
```

具体 API：

> 不同 Provider 会不同。

当前不用背。

---

# 四十、Rerank 可以 Batch 吗？

很多实现：

> 支持一次提交多个候选。

例如：

```text
Query
+
30 Documents
↓
Rerank API
```

而不是：

> Java 循环发 30 次 HTTP。

是否支持、最大数量等：

> 看具体 Provider。

工程上需要注意：

- Batch size
- timeout
- retry
- payload size

---

# 四十一、Rerank 失败怎么办？

这是生产系统必须考虑的。

例如：

- Rerank API timeout
- Provider unavailable
- rate limit

一种常见降级思路：

```text
Rerank 成功
→ 使用 rerank ranking

Rerank 失败
→ fallback 到原 Retrieval ranking
```

这样：

> RAG 不至于完全不可用。

这和我们前面学过的 Tool Error / Fallback 思维是相通的。

---

# 四十二、Rerank 的失败不能让权限失效

注意 fallback 时：

> 只能 fallback 到已经经过权限 Filter 的 Retrieval Result。

不能因为 Reranker 挂了：

> 就退回全库未过滤结果。

安全边界始终独立于：

> Ranking 质量。

---

# 四十三、Rerank 怎么做 Evaluation？

可以准备固定 Query Set。

对比：

```text
Without Rerank
vs
With Rerank
```

观察：

- Expected Chunk Rank
- Hit@5
- Precision@K
- MRR / NDCG（知道存在即可）
- Noise
- Final Answer Quality
- Latency
- Cost

最直观的指标：

> 正确 Chunk 是否从 Rank 12 升到了 Rank 2？

---

# 四十四、不要只看最终答案

和前面一样。

即使最终 LLM：

> 碰巧回答正确，

也不代表 Rerank 好。

应该单独看：

```text
Retrieval Ranking
Rerank Ranking
Expected Chunk Position
```

这样才能知道：

> Reranker 是否真的提高了检索质量。

---

# 四十五、一个非常适合做的对照实验

未来真做 RAG 实验时，可以固定：

```text
同一批 Query
同一知识库
同一 Retrieval
同一 Top 30
```

然后对比：

## A 组

```text
Retrieve Top 5
直接进 Context
```

## B 组

```text
Retrieve Top 30
↓
Rerank
↓
Top 5
```

观察：

- Hit
- Rank
- Noise
- Token
- Latency
- Answer Quality

这个实验非常有价值。

但当前先不强制做。

---

# 四十六、Rerank 和 Source Citation 的关系

下一节会学：

> **Source Citation。**

Rerank 后最终选中的 Chunk：

> 不应该只剩 Text。

还要保留：

- source
- documentId
- chunkId
- page
- section

这样最终 LLM 回答时：

> 才能知道依据来自哪里。

所以 Rerank：

> 重新排序 Chunk，

但不能：

> 把 Metadata 丢掉。

---

# 四十七、完整 Retrieval Pipeline 再串一遍

现在我们已经可以得到：

```text
User Query
↓
Query Rewrite
↓
Multi Query（可选）
↓
Trusted Metadata Filter
↓
Vector Search + BM25
↓
Hybrid Fusion
↓
Retrieve Top N
↓
Merge / Deduplicate
↓
Rerank
↓
Final Top K
↓
Context Builder
↓
LLM
↓
Answer
```

这已经是：

> **相当完整的现代 RAG Retrieval Pipeline。**

---

# 四十八、Agent Engineer 要掌握到什么程度？

这一节属于：

> **RAG 核心工程知识。**

需要掌握：

1. Retrieval 和 Rerank 的职责不同。
2. Retrieval 面向海量数据，强调快速召回。
3. Rerank 面向少量候选，强调精细排序。
4. 常见流程是 Retrieve Top N → Rerank → Final Top K。
5. Rerank 不能救回根本没召回的 Chunk。
6. Retrieval K 通常大于 Final K。
7. Embedding Retrieval 和 Rerank Model 可以是不同模型。
8. Hybrid / Multi Query 很适合后接 Rerank。
9. Rerank 会增加 Latency / Cost，需要 Evaluation。
10. 权限 Filter 必须在 Rerank 前就成立。

---

# 四十九、哪些东西当前可以当黑盒？

暂时不用深入：

- Cross-Encoder Transformer 内部结构
- Pairwise / Pointwise / Listwise Ranking 训练方法
- NDCG 完整数学公式
- MRR 公式推导
- Learning to Rank
- RankNet / LambdaRank
- Rerank Model 训练数据构造
- GPU Batch Scheduling

当前目标：

> **理解“两阶段检索：先召回，再精排”的系统设计。**

---

# 五十、Node 058 最后只记住 8 件事

## 1.

> **Rerank = 对已经召回的候选做更精细的相关性排序。**

## 2.

````text
Retrieval
= 海量数据中快速找候选

Rerank
= 少量候选中精细排序
```

## 3.

```text
Retrieve Top 30
↓
Rerank
↓
Top 5
```

是非常典型的两阶段流程。

## 4.

> **Retrieval 更偏 Recall，Rerank 更偏 Precision。**

## 5.

> **Reranker 不能救回没有进入候选集合的 Chunk。**

## 6.

> **Embedding Model 和 Rerank Model 可以是完全不同的模型。**

## 7.

> **Rerank 会增加延迟和成本，所以不是无脑必加。**

## 8.

> **权限必须在 Rerank 之前通过可信 Metadata Filter 保证，相关性不能覆盖权限。**

---

# 五十一、下一步

下一节：

> **Node 059：Source Citation**

前面我们终于把：

```text
“哪些 Chunk 最值得给模型”
```

基本解决了。

下一步就要回答：

> **模型用了这些 Chunk 之后，怎么告诉用户答案依据来自哪里？**

例如：

```text
根据《Google Ads 投放规范》第 3.2 节……
```

这需要我们在整个 RAG Pipeline 中保留：

```text
source
documentId
chunkId
page
section
```

也就是说：

> **RAG 不只是“给答案”，还要尽可能让答案可追溯。**
