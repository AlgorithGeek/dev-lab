# 055-1 - Hybrid Search 到底是什么？

> Node 055 · Phase 3：RAG
>
> 前面我们已经分别学过两种 Retrieval：
>
> ```text
> Vector Search
> = 语义匹配
>
> Keyword Search / BM25
> = 词面匹配
> ```
>
> 两者都很有价值，
>
> 但也都有明显短板。
>
> 所以这一节要学习一个非常常见的工程方案：
>
> **Hybrid Search。**

---

# 一、先用一句话理解 Hybrid Search

`Hybrid Search`：

> **同时使用多种检索方式找候选，再把结果合并成一套最终排名。**

最典型的是：

```text
Vector Search
+
BM25 Search
↓
Fusion
↓
Final Ranking
```

也就是：

> **语义信号 + 关键词信号。**

---

# 二、为什么需要 Hybrid Search？

因为现实中的 Query 很复杂。

有些问题更适合语义搜索：

```text
为什么广告预算改不了？
```

文档可能写：

```text
Campaign spending updates are rejected for restricted accounts.
```

这时候：

```text
Vector Search
✅ 很强
```

---

但有些问题更适合关键词搜索：

```text
BUDGET_UPDATE_DENIED
```

或者：

```text
GoogleJsonResponseException
```

这时候：

```text
BM25
✅ 很强
```

所以问题来了：

> **系统怎么知道用户这次到底更适合哪一种？**

一种答案是：

> 不一定非得提前二选一。

可以：

> **两种都搜。**

---

# 三、Hybrid Search 的核心思想

假设用户问：

```text
BIGO 的 BUDGET_UPDATE_DENIED 为什么出现？
```

Vector Search 可能找到：

```text
A. restricted account budget update rule
B. campaign budget modification failure
C. account status limitation
```

BM25 可能找到：

```text
D. Error Code: BUDGET_UPDATE_DENIED
A. restricted account budget update rule
E. BIGO budget error codes
```

然后把两边结果合并：

```text
A
B
C
D
E
```

再根据融合规则重新排序。

这就是：

> **Hybrid Retrieval。**

---

# 四、为什么它通常比只用一种 Retrieval 更稳？

因为两种检索捕捉的是：

> **不同类型的相关性信号。**

Vector Search 擅长：

```text
同义表达
改写
自然语言语义
跨语言或表达差异
```

Keyword Search 擅长：

```text
精确 Token
错误码
ID
字段名
API 名
专有名词
```

如果同时使用：

> 一种方法漏掉的候选，另一种可能补回来。

所以 Hybrid Search 的一个核心价值就是：

> **提高 Recall 的稳定性。**

---

# 五、可以把它理解成“两个人分别搜”

假设你要找一个知识点。

让两个人同时工作：

## 搜索员 A：语义专家

他说：

> 我不在乎原文是不是完全一样，我找“意思最接近”的。

这就是：

```text
Vector Search
```

## 搜索员 B：关键词专家

他说：

> 我专门盯错误码、字段名、术语、精确词。

这就是：

```text
BM25
```

然后让第三个人：

> 把两边结果合并、去重、重新排序。

这就是：

> **Fusion。**

---

# 六、Hybrid Search 不是“把两段文本拼起来”

这个名字容易误解。

Hybrid Search 不是：

```text
Vector Result
+
BM25 Result
直接字符串拼接
```

真正需要解决的是：

> **两套搜索结果如何合并成一套 Ranking。**

因为 Vector Search 有：

```text
Rank 1
Rank 2
Rank 3
...
```

BM25 也有：

```text
Rank 1
Rank 2
Rank 3
...
```

两边甚至可能出现重复 Chunk。

所以必须：

- Merge
- Deduplicate
- Fusion
- Ranking

---

# 七、先看一个最简单的例子

用户 Query：

```text
BIGO budget update restricted
```

Vector Search：

```text
Rank 1: Chunk A
Rank 2: Chunk B
Rank 3: Chunk C
Rank 4: Chunk D
```

BM25 Search：

```text
Rank 1: Chunk C
Rank 2: Chunk A
Rank 3: Chunk E
Rank 4: Chunk F
```

合并后候选：

```text
A
B
C
D
E
F
```

注意：

```text
A / C
```

同时被两种检索找到。

这通常是一个很强的信号：

> **两个不同 Retrieval 都认为它相关。**

---

# 八、最简单粗暴的融合方式

最简单可以：

```text
Vector Top 10
+
BM25 Top 10
↓
去重
↓
直接保留
```

例如：

```text
最多 20 条候选
```

这种方式可以工作，

但问题是：

> **最终谁排前面？**

如果只拼接：

```text
先放 Vector 结果
再放 BM25 结果
```

那其实：

> 默认偏向 Vector。

反过来也一样。

所以真正的 Hybrid Search 一般需要更合理的：

> **Fusion Strategy。**

---

# 九、Fusion 是什么？

`Fusion`：

> **融合。**

在 Hybrid Search 里指：

> **把多个 Retrieval 的 Ranking / Score 合并成一个最终结果。**

例如：

```text
Vector Ranking
+
BM25 Ranking
↓
Fusion
↓
Hybrid Ranking
```

Fusion 的方法很多。

我们这一节只学两个最常见思路：

1. Score Fusion
2. Rank Fusion

---

# 十、Score Fusion 是什么？

最直觉的方法是：

> **把两个搜索系统的分数合起来。**

例如：

Vector：

```text
Chunk A = 0.92
Chunk B = 0.85
Chunk C = 0.80
```

BM25：

```text
Chunk A = 12.3
Chunk C = 10.8
Chunk D = 9.2
```

你可能想：

```text
最终分数
=
Vector Score
+
BM25 Score
```

但是马上遇到问题：

```text
0.92
vs
12.3
```

这两个分数：

> **根本不是同一个尺度。**

所以不能直接相加。

---

# 十一、为什么不同 Score 不能直接加？

因为：

```text
Cosine Similarity
```

和：

```text
BM25 Score
```

来自完全不同的算法。

例如：

```text
Vector:
0.91

BM25:
14.7
```

不能说：

```text
14.7 比 0.91 大很多
所以 BM25 更可信
```

这没有意义。

所以 Score Fusion 通常需要：

> **Normalization。**

---

# 十二、Normalization 是什么？

`Normalization`：

> **把不同来源的 Score 转换到更可比较的尺度。**

比如都变成：

```text
0 ~ 1
```

然后：

```text
finalScore
=
0.6 × vectorScore
+
0.4 × keywordScore
```

这是一种很直观的加权融合思路。

例如：

```text
Vector Weight = 0.6
BM25 Weight = 0.4
```

代表：

> 当前系统更偏向语义检索。

---

# 十三、权重怎么定？

没有固定答案。

例如技术文档系统中：

```text
错误码
字段名
API 名
```

很多，

可能希望：

```text
BM25 权重大一点
```

而 FAQ / 自然语言知识库：

```text
用户表达差异很大
```

可能：

```text
Vector 权重大一点
```

所以权重应该：

> **通过真实 Query 和 Evaluation 调整。**

不是拍脑袋写：

```text
0.7 + 0.3
```

就永远不变。

---

# 十四、Score Normalization 有什么麻烦？

麻烦在于：

> 不同 Query 下 Score 分布可能不一样。

例如 Query A：

```text
Vector Score:
0.95
0.94
0.93
```

Query B：

```text
Vector Score:
0.71
0.50
0.32
```

BM25 也一样。

所以“怎么归一化”本身：

> 就是一门工程问题。

这也是为什么很多系统喜欢另一种方法：

> **Rank Fusion。**

---

# 十五、Rank Fusion 是什么？

Rank Fusion 不太关心：

> 原始 Score 到底是多少。

它更关心：

> **这个 Chunk 在各个结果列表里排第几。**

例如：

Vector：

```text
A = Rank 1
B = Rank 2
C = Rank 3
```

BM25：

```text
C = Rank 1
A = Rank 2
D = Rank 3
```

Rank Fusion 会利用：

```text
A 在两个列表都靠前
C 在两个列表也靠前
```

这个信息来生成新排名。

---

# 十六、为什么 Rank Fusion 很实用？

因为它避免了：

```text
0.91
和
12.3
到底怎么比较？
```

它直接说：

> 我不比原始 Score，我比 Ranking。

所以：

```text
Vector Rank
+
BM25 Rank
↓
Fusion
```

通常更容易跨不同 Retrieval 系统组合。

---

# 十七、RRF 是什么？

以后你会经常看到一个词：

> **RRF**

全称：

> **Reciprocal Rank Fusion**

中文可以理解成：

> **倒数排名融合。**

不用深入公式。

只需要理解：

> **一个结果在某个列表中排名越靠前，就获得越高的融合贡献。**

而且：

> **如果同一个 Chunk 在多个 Retrieval 中都排名靠前，它的最终排名通常会更高。**

---

# 十八、RRF 的核心直觉

假设：

Vector：

```text
Rank 1: A
Rank 2: B
Rank 3: C
```

BM25：

```text
Rank 1: C
Rank 2: A
Rank 3: D
```

那么：

```text
A
```

在：

```text
Vector Rank 1
BM25 Rank 2
```

两边都很好。

```text
C
```

在：

```text
Vector Rank 3
BM25 Rank 1
```

也很好。

最终：

> A 和 C 很可能排到融合结果前面。

而 B：

```text
只在 Vector 高
```

D：

```text
只在 BM25 高
```

贡献可能稍弱。

这就是 RRF 的直觉。

---

# 十九、要不要会 RRF 公式？

当前：

> **不用。**

只需要知道：

```text
排名越靠前
→
贡献越大

多个检索列表都靠前
→
最终更有优势
```

未来真正使用 Elasticsearch、OpenSearch、Vector DB 或框架时：

> 调 API / 配参数即可。

我们的目标不是：

> 自己写一个 RRF 数学库。

---

# 二十、Hybrid Search 的一个完整流程

例如：

```text
User Query
↓
Query Processing
↓
┌──────────────────┬──────────────────┐
│                  │                  │
▼                  ▼                  │
Embedding        Keyword Query        │
│                  │                  │
▼                  ▼                  │
Vector Search    BM25 Search          │
Top 20           Top 20               │
│                  │                  │
└─────────┬────────┘                  │
          ▼                           │
       Fusion                         │
          ↓                           │
      Hybrid Top 20                   │
          ↓                           │
       Rerank                         │
          ↓                           │
      Final Top 5                     │
          ↓                           │
       Context                        │
          ↓                           │
         LLM                          │
```

这已经非常接近现代 RAG Retrieval Pipeline。

---

# 二十一、Hybrid Search 和 Rerank 是一回事吗？

不是。

这是必须区分的。

Hybrid Search 主要解决：

> **从多种 Retrieval Source 获取候选，并融合。**

Rerank 主要解决：

> **拿到一批候选之后，用更精细的方法重新排序。**

例如：

```text
Vector Top 20
+
BM25 Top 20
↓
Hybrid Fusion
↓
30 个去重候选
↓
Reranker
↓
Top 5
```

所以：

```text
Hybrid Search
= 多路召回 + 融合

Rerank
= 候选重排序
```

---

# 二十二、为什么 Hybrid Search 后面经常还要 Rerank？

因为 Hybrid Fusion：

> 仍然主要使用比较粗粒度的 Retrieval Signal。

例如：

- Vector similarity
- BM25 rank
- RRF

这些非常适合：

> 快速从大量数据中找候选。

但真正判断：

> “这个 Chunk 是否准确回答当前 Query？”

可能需要更强的模型。

所以：

```text
Hybrid Retrieval
负责广泛召回

Reranker
负责精细判断
```

这和前面 Top K 的：

> **先多召回，再少量保留**

完全对应。

---

# 二十三、Hybrid Search 和 Metadata Filter 的关系

Metadata Filter 仍然有效。

例如：

```text
tenantId = APUS
platform = BIGO
status = ACTIVE
```

这些条件可以作用在：

```text
Vector Search
```

也可以作用在：

```text
BM25 Search
```

概念上：

```text
Metadata Filter
↓
合法数据范围
↓
Vector Search + BM25
↓
Fusion
```

所以：

> **Hybrid Search 不会取代权限和业务 Filter。**

---

# 二十四、一个广告业务例子

用户问：

```text
BIGO 的 BUDGET_UPDATE_DENIED 为什么会出现？
```

Metadata：

```text
tenantId = APUS
platform = BIGO
status = ACTIVE
```

Vector Search：

```text
1. restricted account budget update
2. campaign budget modification rule
3. account status limitation
```

BM25：

```text
1. BUDGET_UPDATE_DENIED error code
2. BIGO budget error reference
3. restricted account budget update
```

Fusion：

```text
1. restricted account budget update
2. BUDGET_UPDATE_DENIED error code
3. BIGO budget error reference
4. campaign budget modification rule
5. account status limitation
```

这时候：

> 既保留了精确错误码知识，

又保留了：

> “restricted account” 这种语义解释。

最终 Context 往往更完整。

---

# 二十五、一个 Java 技术知识库例子

Query：

```text
GoogleJsonResponseException 403 permission denied 怎么处理？
```

Vector Search 可能找到：

```text
Google Ads API 权限问题
OAuth Scope Error
HTTP 403 Authorization
```

BM25 可能找到：

```text
GoogleJsonResponseException
403
permission denied
```

Hybrid：

> 两边一起贡献候选。

这样比单纯：

```text
“语义上类似 403”
```

更稳。

---

# 二十六、Hybrid Search 是不是一定比单路 Search 好？

不是绝对。

这是很重要的工程态度。

如果知识库：

```text
全是自然语言 FAQ
```

而没有：

```text
ID
错误码
精确字段
专有 Token
```

Vector Search 可能已经很好。

再加 BM25：

> 可能提升有限。

反过来，如果系统是：

```text
日志
API 文档
代码
错误码
配置项
```

Hybrid Search 往往更有价值。

所以：

> **Hybrid Search 是常见强方案，但仍需要 Evaluation。**

---

# 二十七、为什么不能因为“Hybrid 更强”就无脑全开？

因为它也有成本。

相比单路检索：

```text
只跑 Vector Search
```

Hybrid 需要：

```text
Vector Search
+
BM25 Search
+
Merge / Fusion
```

可能带来：

- 更高查询开销
- 更复杂的系统
- 更高延迟
- 更多参数
- 更多 Debug 难度

所以是否值得：

> 要看质量收益。

---

# 二十八、Hybrid Search 的 Latency 怎么理解？

如果：

```text
Vector Search = 60 ms
BM25 = 30 ms
```

如果串行执行：

```text
60 + 30
≈ 90 ms
```

但它们互相独立时：

> 可以并行执行。

概念上：

```text
          ┌→ Vector Search
Query ────┤
          └→ BM25 Search
               ↓
             Join
               ↓
             Fusion
```

这和我们前面学过的：

> Parallel Tool Call

在工程思维上也有一点相似。

---

# 二十九、两路 Search 的 Top K 一定一样吗？

不一定。

例如：

```text
Vector Top 30
BM25 Top 10
```

也可以。

或者：

```text
Vector Top 20
BM25 Top 20
```

再 Fusion。

为什么可能不一样？

因为两种 Retrieval 的：

- Recall 特性
- Latency
- 数据分布
- Query 类型

都可能不同。

所以：

> **每一路的 K 都是可以独立调的。**

---

# 三十、Fusion 后还要 Top K

例如：

```text
Vector Top 20
+
BM25 Top 20
↓
去重后 31 条
↓
RRF
↓
Hybrid Top 15
```

然后：

```text
Rerank Top 15
↓
Final Top 5
```

所以系统中可能出现：

- vectorK
- keywordK
- fusionTopK
- rerankTopN
- finalContextK

不要被这些参数吓到。

本质都是：

> **控制每个漏斗阶段保留多少候选。**

---

# 三十一、为什么同一个 Chunk 在两路都出现是好事？

假设 Chunk A：

```text
Vector Rank = 2
BM25 Rank = 1
```

意味着：

> 语义上很像，

而且：

> 关键词也高度匹配。

这是非常强的双重信号。

所以很多 Fusion Algorithm 会：

> 给这种候选更高优先级。

这正是 Hybrid Search 的核心价值之一。

---

# 三十二、但是“两路都找到”也不等于一定正确

例如 Query：

```text
BIGO Budget v3
```

旧文档：

```text
BIGO Budget v2
```

也可能：

- 语义非常接近
- 关键词高度重合

所以即使 Hybrid Search：

> 也可能把旧版本排得很高。

这时候需要：

```text
Metadata Filter:
status = ACTIVE
version = v3
```

所以再次说明：

> **Retrieval System 是多个能力共同工作。**

---

# 三十三、Hybrid Search 也解决不了所有问题

例如用户问：

```text
那昨天呢？
```

Vector Search 不知道：

> “那”指什么。

BM25 也不知道。

因为 Query 本身：

> 信息不完整。

这就引出了下一节：

> **Query Rewrite。**

需要先把：

```text
那昨天呢？
```

补全成：

```text
campaign 123 昨天的消耗表现
```

然后再做 Hybrid Search。

---

# 三十四、所以 Retrieval 不是一个单独算法

现在你应该开始看到：

```text
RAG Retrieval
```

不是：

> “调一个 Vector DB API 就完了。”

而可能是：

```text
Query Understanding
↓
Query Rewrite
↓
Metadata Filter
↓
Vector Search
+
BM25
↓
Fusion
↓
Top K
↓
Rerank
↓
Context Builder
```

每一步都可能影响最终质量。

---

# 三十五、RRF 和 Weighted Score 哪个更好？

没有绝对答案。

## Weighted Score

优点：

> 可以明确控制 Vector / BM25 权重。

例如：

```text
semantic = 70%
keyword = 30%
```

但：

> Score Normalization 需要谨慎。

## RRF

优点：

> 不太依赖不同算法原始 Score 的尺度。

更关注：

```text
排名
```

所以实现上通常比较稳健。

但是：

> 具体哪个效果好，仍然要 Evaluation。

---

# 三十六、现代框架会不会帮我们做 Hybrid Search？

很多 Search Engine / Vector Database / RAG Framework：

> 已经提供 Hybrid Search 能力。

例如可能直接支持：

```text
dense vector
+
sparse / BM25
```

或者提供：

- hybrid query
- fusion
- RRF
- weighted ranker

所以实际开发时：

> 不一定需要你手写 Merge 算法。

但你必须理解：

> 它背后为什么这么做。

不然参数调不对、结果不对时：

> 不知道从哪里查问题。

---

# 三十七、Dense 和 Sparse 是什么？

你以后可能看到：

```text
Dense Retrieval
Sparse Retrieval
```

可以先非常粗略地对应：

```text
Dense
≈ Embedding Vector Search

Sparse
≈ Keyword / Lexical Retrieval
```

Dense Vector 通常：

> 大量维度都有数值。

Sparse Representation：

> 只有少量词相关维度有值。

当前不需要深入数学。

只要以后看到：

```text
Dense + Sparse Hybrid
```

知道：

> 大概率就是在组合语义和关键词信号。

---

# 三十八、Hybrid Search 和 Sparse Embedding 是什么关系？

有些现代 Retrieval 系统会使用：

> Sparse Embedding / Learned Sparse Retrieval。

它和传统 BM25 不完全一样。

但从应用工程角度可以先理解：

> 也是一种更偏 Lexical / Sparse Signal 的 Retrieval。

我们当前路线不展开这些高级方法。

因为先掌握：

```text
Vector + BM25
```

已经足够建立正确的 Hybrid Search 心智模型。

---

# 三十九、RAG Debug 时怎么判断 Hybrid 有没有价值？

可以准备一组 Query。

例如：

## 语义型

```text
为什么我的广告预算改不了？
```

## 精确型

```text
BUDGET_UPDATE_DENIED
```

## 混合型

```text
BIGO BUDGET_UPDATE_DENIED 为什么出现？
```

然后分别测：

```text
Vector Only
BM25 Only
Hybrid
```

观察：

- Hit
- Rank
- Recall@K
- Noise
- Latency

这样才能知道：

> Hybrid 到底有没有真实收益。

---

# 四十、不要只看最终 LLM 答案来调 Search

例如：

```text
最终回答碰巧对了
```

不代表 Retrieval 就好。

因为模型可能：

> 用自己的预训练知识猜对了。

所以 Evaluation 时应该单独检查：

```text
Expected Chunk
有没有被检索出来？
排第几？
```

这就是以后 Node 062 RAG Evaluation 要做的事情。

---

# 四十一、一个最小 Java 伪代码

我们不绑定具体数据库 SDK。

概念上：

```java
List<Result> vectorResults =
        vectorSearch(query, filter, 20);

List<Result> keywordResults =
        bm25Search(query, filter, 20);

List<Result> hybridResults =
        reciprocalRankFusion(
                vectorResults,
                keywordResults
        );
```

然后：

```java
List<Result> finalCandidates =
        hybridResults.stream()
                .limit(10)
                .toList();
```

以后再接：

```text
Reranker
```

就可以。

重点不是 API，

而是整个数据流。

---

# 四十二、一个更完整的 Retrieval Request

例如：

```java
record RetrievalRequest(
        String query,
        String tenantId,
        String platform,
        int vectorTopK,
        int keywordTopK,
        int fusionTopK
) {}
```

Application 构造：

```text
query = BUDGET_UPDATE_DENIED 为什么出现
tenantId = APUS
platform = BIGO
vectorTopK = 20
keywordTopK = 20
fusionTopK = 10
```

这样你已经开始看到：

> 企业 RAG Retrieval 真正的工程形态。

---

# 四十三、Hybrid Search 最适合哪些知识库？

通常非常适合：

- 企业文档
- API 文档
- 技术知识库
- 客服知识库
- 日志 / 故障知识
- 产品文档
- 法规 / 制度文档
- 包含大量专有名词的知识库

因为这些场景往往同时存在：

```text
自然语言描述
+
精确术语
```

---

# 四十四、什么情况下可能先不做 Hybrid？

如果你还在做：

> RAG MVP。

而：

```text
Vector Search
```

已经能很好解决主要 Query，

可以先不增加复杂度。

路线可以是：

```text
Vector Search Baseline
↓
Evaluation
↓
发现精确词召回问题
↓
加入 BM25
↓
Hybrid Evaluation
```

这比一开始：

> 把所有高级能力全部堆上去

更容易 Debug。

---

# 四十五、Hybrid Search 不是“高级就一定需要”

这个原则很重要。

技术方案不是：

```text
越复杂
=
越高级
=
越好
```

真正应该问：

> **它解决了我的什么失败 Case？**

例如：

```text
错误码经常召回失败
字段名搜不到
产品型号排不上来
```

那 BM25 / Hybrid：

> 有非常明确的价值。

如果没有这类问题，

就不一定急着加。

---

# 四十六、Agent Engineer 要掌握到什么程度？

这一节属于：

> **RAG Retrieval 的核心工程知识。**

需要掌握：

1. Hybrid Search 是多种 Retrieval 的组合。
2. 最常见组合是 Vector Search + BM25。
3. Vector 提供 Semantic Signal，BM25 提供 Lexical Signal。
4. Hybrid 的核心步骤是多路召回、去重、Fusion、重新排序。
5. 不同 Retrieval 的原始 Score 通常不能直接比较。
6. Score Fusion 通常需要 Normalization。
7. Rank Fusion 更关注排名而不是原始分数。
8. RRF 是经典 Rank Fusion 方法。
9. Hybrid Search 和 Rerank 不是一回事。
10. Hybrid 是否值得使用要靠 Evaluation 验证。

---

# 四十七、哪些东西当前可以当黑盒？

现在不用深入：

- RRF 完整公式
- Min-Max / Z-Score 各种归一化数学细节
- Learning to Rank
- LambdaMART
- Sparse Neural Retrieval
- SPLADE
- ColBERT
- Search Engine Query Planner
- BM25 / ANN 并行执行底层实现

我们现在需要掌握的是：

> **多信号 Retrieval 的系统设计直觉。**

---

# 四十八、Node 055 最后只记住 8 件事

## 1.

> **Hybrid Search = 多种 Retrieval 一起召回，再融合成一套排名。**

## 2.

```text
Vector Search
= Semantic Signal

BM25
= Lexical Signal
```

## 3.

> **两种信号互补，所以 Hybrid 往往比单路 Retrieval 更稳。**

## 4.

> **不同 Retrieval 的原始 Score 通常不能直接相加。**

## 5.

```text
Score Fusion
→ 通常需要 Normalization

Rank Fusion
→ 主要利用 Ranking
```

## 6.

> **RRF 是经典 Rank Fusion 方法，核心直觉是“排名越靠前贡献越大，多路都靠前更有优势”。**

## 7.

> **Hybrid Search 负责多路召回和融合，Rerank 负责对融合后的候选做更精细排序。**

## 8.

> **Hybrid Search 不是无脑必开，应该通过真实 Query 和 Evaluation 判断收益。**

---

# 四十九、下一步

下一节：

> **Node 056：Query Rewrite**

我们会开始解决一个新的问题：

> **如果用户原始 Query 本身就写得很差，Retrieval 再强有什么用？**

例如用户说：

```text
那昨天呢？
```

单独拿去检索：

> 几乎没有意义。

系统真正应该搜索的可能是：

```text
campaign 123 昨日消耗表现
```

所以 Node 056 会讲：

```text
User Query
↓
Rewrite
↓
Retrieval Query
```

也就是：

> **先把问题变成一个更适合搜索的问题，再交给 Retrieval。**

到这里，我们开始从：

```text
“怎么搜”
```

进一步进入：

> **“搜之前怎么处理 Query”。**
