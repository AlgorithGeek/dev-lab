# 048-1 - Vector Database 到底是什么？

> Node 048 · Phase 3：RAG
>
> 到现在我们已经学过：
>
> ```text
> Text
>  ↓
> Embedding Model
>  ↓
> Vector
>  ↓
> Similarity
> ```
>
> 现在还差一个现实问题：
>
> **这些 Vector 到底存在哪里？几十万、几百万甚至更多 Vector，怎么快速找到最相似的那些？**
>
> 这就是 Vector Store / Vector Database 出场的地方。

---

# 一、先把三个最容易混的词分开

## 1. Vector

```text
[0.12, -0.84, 0.37, ...]
```

它只是：

> **一条向量数据。**

也就是 Embedding 的结果。

## 2. Vector Store

Store = 存储。

所以：

> **Vector Store = 能保存 Vector，并支持按向量相似度检索的存储能力 / 抽象。**

## 3. Vector Database

Database = 数据库。

所以：

> **Vector Database = 面向向量存储与向量检索设计的数据系统。**

因此一定记住：

```text
Vector
≠
Vector Store
≠
Vector Database
```

最简单类比：

```text
User 对象
≠
MySQL

Vector
≠
Vector Database
```

Vector 是数据。

Vector Database 是存储和查询这些数据的系统。

---

# 二、Vector Database 里到底存什么？

真实 RAG 中通常不是只存一串数字。

一条记录更像：

```json
{
  "id": "chunk-8291",
  "text": "账户处于 restricted 状态时不能修改 Campaign Budget。",
  "vector": [0.12, -0.84, 0.37],
  "metadata": {
    "platform": "BIGO",
    "source": "bigo-api-guide.md",
    "version": "v3"
  }
}
```

也就是：

```text
ID
+
Chunk 原文
+
Vector
+
Metadata
```

为什么必须保留 Chunk 原文？

因为最后真正给 LLM 阅读的是：

```text
账户处于 restricted 状态时不能修改 Campaign Budget。
```

而不是：

```text
[0.12, -0.84, 0.37, ...]
```

所以：

> **Chunk 是知识正文，Vector 是它的检索表示。**

---

# 三、Vector Database 最核心的能力

假设数据库里有：

```text
1,000,000 个 Document Vector
```

用户问：

```text
为什么这个账号改不了预算？
```

首先：

```text
User Query
↓
Embedding Model
↓
Query Vector
```

然后把 Query Vector 交给 Vector Database：

```text
Query Vector
↓
Vector Search
↓
Top-K nearest vectors
```

返回：

```text
Chunk A  score = 0.94
Chunk B  score = 0.88
Chunk C  score = 0.82
```

所以它最核心的能力可以压缩成一句：

> **给我一个 Vector，我帮你从大量 Vector 里快速找最相似的那些。**

这就是 Vector Search。

---

# 四、MySQL 不是也能存一串数字吗？

当然可以想办法存。

比如：

```text
"[0.12,-0.84,0.37,...]"
```

可以塞进：

- TEXT
- JSON
- BLOB

但问题在于：

> **存得下，不代表擅长查。**

MySQL 特别擅长：

```sql
SELECT *
FROM campaign
WHERE id = 123;
```

或者：

```sql
SELECT *
FROM campaign
WHERE status = 'ACTIVE';
```

这类查询的特点是：

> **条件明确。**

而向量检索问的是：

> **“在一百万个 1536 维向量里，谁和这个 Query Vector 最像？”**

它不是：

```text
=
>
<
BETWEEN
```

而是：

> **Similarity / Nearest Neighbor Search。**

这就是 Vector Search 和普通精确查询最大的不同。

---

# 五、普通数据库和 Vector Search 的直觉区别

可以先这么记。

## 传统结构化查询

```text
id = 123
status = ACTIVE
created_at > 某时间
```

核心：

> **找满足明确条件的数据。**

## Vector Search

```text
给你一个 Query Vector

请找：
最相似的 5 个 Document Vector
```

核心：

> **找“最近邻”。**

Nearest Neighbor：

- Nearest = 最近的
- Neighbor = 邻居

也就是：

> **最近邻搜索。**

---

# 六、那为什么不自己遍历所有 Vector？

如果只有：

```text
1000 个 Vector
```

完全可以。

每次：

```text
Query Vector
↓
依次和 1000 个 Vector 算 Similarity
↓
排序
↓
取 Top-K
```

这叫：

> **Brute Force，暴力搜索。**

问题是如果有：

```text
1000 万个 Vector
```

每个 Query 都全部比较，就会越来越贵。

所以 Vector Database 需要另一种能力：

> **Vector Index，向量索引。**

---

# 七、Vector Index 可以怎么理解？

你已经熟悉 MySQL Index。

MySQL 建索引的核心思想：

> **不要每次都全表扫描。**

Vector Database 也一样。

它会为了：

```text
Nearest Neighbor Search
```

建立专门的索引结构。

你以后会看到：

- HNSW
- IVF
- PQ

但 Node 048 先全部当黑盒。

只要理解：

```text
没有向量索引
↓
大量全量比较

有向量索引
↓
快速缩小候选范围
↓
更快找到附近的 Vector
```

就够了。

---

# 八、ANN 是什么？

ANN 全称：

> **Approximate Nearest Neighbor**

中文：

> **近似最近邻搜索。**

拆开：

```text
Approximate
= 近似

Nearest
= 最近

Neighbor
= 邻居
```

为什么叫“近似”？

如果要求数学意义上绝对准确的最近邻，最直接的方法往往是全部比较。

但数据规模很大时，这可能很慢。

所以很多向量索引会做取舍：

> **牺牲一点点绝对精确，换取巨大的搜索速度提升。**

也就是：

```text
不扫描整个世界
↓
快速找到最有希望的一小片区域
↓
从里面找近邻
```

这就是 ANN 的核心直觉。

---

# 九、ANN 会不会搜错？

会有可能。

所以现代 RAG 的 Retrieval 本身就是一个近似系统。

可以粗略看成：

```text
Embedding
≈ 用数学表示近似语义

Similarity
≈ 用距离 / 方向近似相关性

ANN
≈ 快速近似找最近邻
```

最终目的不是：

> “每次都实现数学上的绝对完美。”

而是：

> **尽可能稳定地把真正有用的 Chunk 放进 Top-K。**

因此后面还会学习：

- Metadata Filter
- Hybrid Search
- Rerank
- Retrieval Evaluation

---

# 十、Embedding Model 和 Vector Database 完全不是一回事

## Embedding Model

负责：

```text
Text
↓
Vector
```

它是模型。

## Vector Database

负责：

```text
Store Vector
+
Index Vector
+
Search Vector
```

它是数据基础设施。

完整链路：

```text
Document
↓
Embedding Model
↓
Document Vector
↓
Vector Database
```

用户查询：

```text
Query
↓
Embedding Model
↓
Query Vector
↓
Vector Database
↓
Relevant Chunks
```

---

# 十一、Vector Database 自己懂语义吗？

不懂。

它根本不知道：

```text
伏特加
老白干
Campaign
预算
Java
```

是什么意思。

它看到的是：

```text
Vector A
Vector B
Vector C
```

然后做：

```text
Index
Similarity Search
Filter
Sort
Top-K
```

真正让“伏特加”和“老白干”在数学空间里靠近的，是：

> **Embedding Model。**

Vector Database 只是：

> **高效保存和搜索这个语义空间。**

---

# 十二、Vector Store 和 Vector Database 到底是什么关系？

现实文档里这两个词经常混用。

我们学习时可以这样划分。

## Vector Store

偏能力概念：

```text
存 Vector
+
按 Vector Search
```

只要能做到这两件事，就可以被抽象成 Vector Store。

## Vector Database

更强调：

> **一个真正的数据系统 / 数据库产品。**

所以：

```text
Vector Store
≈ 能力层抽象

Vector Database
≈ 一类具体实现
```

很多框架会统一提供：

```text
VectorStore
```

接口，底下实际可以接：

- PostgreSQL + pgvector
- Qdrant
- Milvus
- Elasticsearch
- Redis
- 其他服务

所以不要死抠名字。

真正问：

> **它能不能保存 Vector，并支持相似检索？**

---

# 十三、几个常见方案只做“分类认知”

Node 048 不做产品选型。

先知道它们大概属于哪一类。

## PostgreSQL + pgvector

可以理解成：

```text
PostgreSQL
+
Vector 类型
+
Vector Search 能力
```

也就是：

> **在原有关系型数据库里扩展向量能力。**

---

## Elasticsearch

传统上很擅长：

```text
全文搜索
关键词搜索
BM25
```

同时也可以承担：

```text
Vector Search
```

所以很适合形成：

> **Keyword + Vector 的 Hybrid Search。**

---

## Redis Vector

可以理解成：

> **在 Redis 体系中增加向量检索能力。**

---

## Qdrant / Milvus / Pinecone

先统一理解成：

> **更专门面向向量存储和向量检索的系统 / 服务。**

现在不用比较谁好。

真正项目选型时再看。

---

# 十四、为什么 Metadata 也很重要？

假设知识库里有：

```text
Meta 文档
Bigo 文档
Google Ads 文档
Moloco 文档
```

用户问：

```text
Bigo 的预算限制是什么？
```

如果只做向量搜索：

```text
Query Vector
↓
全库搜索
```

可能搜出：

```text
Bigo 预算规则
Meta 预算规则
Google Ads 预算规则
```

因为它们语义本来就很像。

这时 Metadata 可以先限制：

```text
platform = BIGO
```

再做 Vector Search。

也就是：

```text
Metadata Filter
+
Vector Similarity
```

所以一条记录通常会同时有：

```text
Chunk
Vector
Metadata
```

Node 051 / 052 会专门深入 Metadata。

---

# 十五、Vector Search 和 SQL 思维并不冲突

例如某条知识记录有：

```text
tenant_id
platform
document_id
version
vector
text
```

查询时可能先要求：

```text
tenant_id = 123
platform = BIGO
```

再在这些候选数据里：

> **按 Vector Similarity 排序。**

所以企业 RAG 很常见：

```text
结构化 Filter
+
语义 Search
```

而不是：

> “用了 Vector 就再也不用数据库条件了。”

---

# 十六、一个完整的 RAG 数据例子

假设一条知识 Chunk：

```json
{
  "id": "bigo-budget-001",
  "documentId": "bigo-api-guide-v3",
  "text": "账户处于 restricted 状态时不能修改 Campaign Budget。",
  "embedding": [0.12, -0.84, 0.37],
  "metadata": {
    "platform": "BIGO",
    "section": "Budget",
    "version": "v3",
    "tenantId": "common"
  }
}
```

查询：

```text
用户：
为什么 Bigo 账号改不了预算？

↓
Embedding

Query Vector

↓
Vector Search

Filter:
platform = BIGO

Top-K = 5
```

返回：

```text
Chunk
+
Metadata
+
Score
```

然后再：

```text
Build Context
↓
Chat LLM
↓
Answer
```

---

# 十七、到这里 Indexing 链路真正闭环了

Node 044 的：

```text
Document
↓
Parse
↓
Cleaning
↓
Chunk
↓
Embedding
↓
Vector
↓
Vector Store
```

现在最后几个词终于都能解释。

```text
Embedding
= 生成 Vector

Vector
= 数学表示 / 语义坐标

Vector Store / DB
= 保存这些 Vector 并提供相似检索
```

---

# 十八、Retrieval 链路也闭环了

用户问题：

```text
为什么 Bigo 账号改不了预算？
```

完整：

```text
Query
↓
Embedding Model
↓
Query Vector
↓
Vector Database
↓
Similarity Search
↓
Top-K Chunks
↓
Context
↓
LLM
↓
Answer
```

所以 Vector Database 在 Retrieval 中的角色就是：

> **把 Query Vector 映射回“哪些知识 Chunk 最相关”。**

---

# 十九、Vector Database 是不是 RAG 必须的？

不是。

再次强调：

> **RAG ≠ Vector Database。**

RAG 的本质：

```text
Retrieval
+
Generation
```

Retrieval 可以是：

- 关键词搜索
- BM25
- SQL
- Web Search
- Knowledge Graph
- Vector Search
- Hybrid Search

所以完全可以存在：

> **没有 Vector Database 的 RAG。**

Vector Search 只是现代语义 RAG 非常常见的一种实现方式。

---

# 二十、什么时候甚至不需要 Vector Database？

假设你只有：

```text
100 条 FAQ
```

完全可以：

```text
全部加载内存
↓
每次算 Similarity
↓
排序
```

甚至关键词搜索都够了。

所以不要形成：

> **做 RAG = 第一件事先上 Milvus。**

正确问题应该是：

```text
数据量多大？
查询量多大？
是否需要持久化？
是否需要 Metadata Filter？
是否已有 PostgreSQL / Elasticsearch？
是否需要独立扩展？
延迟要求多少？
```

---

# 二十一、什么时候 Vector Database 才更有价值？

典型情况：

- Chunk 很多
- 查询频繁
- 需要低延迟
- 需要持久化
- 需要 ANN Index
- 需要 Metadata Filter
- 需要稳定运维
- 需要规模扩展

这时专门的 Vector Search 基础设施才真正有意义。

---

# 二十二、MySQL 思维怎么迁移过来？

可以这样类比：

## MySQL

```text
Row
↓
Table
↓
Index
↓
SQL Query
↓
Result
```

## Vector Database

```text
Chunk + Vector + Metadata
↓
Collection / Table
↓
Vector Index
↓
Similarity Search
↓
Top-K Results
```

底层技术不同，

但工程思维依然是：

> **数据 → 索引 → 查询 → 结果。**

所以 Vector Database 不是 AI 黑魔法。

它首先依然是：

> **数据库 / 搜索基础设施。**

---

# 二十三、Collection 是什么？

很多 Vector Database 可能不用 Table 这个词，而叫：

> **Collection。**

可以先粗略类比：

```text
MySQL Table
≈
Vector DB Collection
```

例如：

```text
Collection:
ad_platform_docs
```

里面放：

```text
id
vector
text
metadata
```

不同产品术语不同。

不要把注意力浪费在名字上。

---

# 二十四、一次 Vector Search 概念上长什么样？

输入：

```text
Query Vector =
[0.12, -0.84, 0.37, ...]
```

查询条件：

```text
topK = 5

filter:
platform = BIGO
```

返回：

```json
[
  {
    "id": "chunk-1",
    "score": 0.94,
    "text": "restricted 账户不能修改预算"
  },
  {
    "id": "chunk-9",
    "score": 0.88,
    "text": "预算修改需要 WRITE 权限"
  }
]
```

这就是 Vector Database 对 RAG 最典型的接口感觉。

---

# 二十五、Vector Database 自己会调用 LLM 吗？

从职责上：

> **不需要。**

典型职责：

```text
Store
Index
Search
Filter
Return Results
```

因此最好把三类组件彻底分开：

```text
Embedding Model
= Text → Vector

Vector Database
= Store + Search Vector

Chat LLM
= Context → Answer
```

完整：

```text
User Question
↓
Embedding Model
↓
Query Vector
↓
Vector Database
↓
Relevant Chunks
↓
Chat LLM
↓
Answer
```

这三个东西千万不要混。

---

# 二十六、Agent Engineer 要掌握到什么程度？

## 必须掌握

### 1. Vector Database 干什么

> **保存 Vector，并支持相似度 / 最近邻检索。**

### 2. 一条记录通常包含什么

```text
ID
Chunk
Vector
Metadata
```

### 3. 为什么普通 B+Tree 思路不够

因为我们不是主要查：

```text
=
>
<
BETWEEN
```

而是：

> **谁最像？**

### 4. ANN 是什么

> **Approximate Nearest Neighbor，近似最近邻。**

### 5. Vector Index 为什么存在

> **为了减少全量暴力扫描。**

### 6. Embedding Model 和 Vector Database 的区别

```text
Embedding Model
= 生成 Vector

Vector Database
= 保存和检索 Vector
```

### 7. Vector Database 和 RAG 的关系

> **它只是 Retrieval Infrastructure，不是 RAG 本身。**

---

# 二十七、哪些继续当黑盒？

当前可以先不学：

- HNSW 具体算法
- IVF 内部实现
- PQ 压缩数学
- 分布式向量索引
- 向量量化
- SIMD 优化
- GPU ANN
- Segment Merge 内部机制

以后真的做到：

> **千万级知识库性能优化**

再回来研究。

当前主线还是：

> **理解机制 + 会使用 + 会 Debug。**

---

# 二十八、Node 048 最后只记住 8 件事

1. **Vector 只是一条向量数据，不是数据库。**

2. **Vector Store = 保存和检索 Vector 的能力 / 抽象。**

3. **Vector Database = 面向向量存储和向量检索的数据系统。**

4. 一条 RAG 记录通常包含：
   ```text
   ID
   Chunk
   Vector
   Metadata
   ```

5. 普通结构化查询偏：
   > **精确匹配。**

   Vector Search 偏：
   > **相似度 / 最近邻。**

6. **ANN = Approximate Nearest Neighbor，近似最近邻。**

7. Vector Database 主要负责：
   ```text
   Store
   Index
   Search
   Filter
   Top-K
   ```

8. **Vector Database 只是 RAG Retrieval 的一种基础设施，RAG 本身不等于 Vector Database。**

---

# 二十九、下一节：Node 049 - Chunking

现在我们已经知道：

```text
Document
↓
Chunk
↓
Embedding
↓
Vector
↓
Vector Database
```

但一直有一个关键步骤还没有真正展开：

> **为什么一定要 Chunk？**

为什么不能：

```text
300 页 PDF
↓
一次 Embedding
↓
一个 Vector
```

下一节进入：

> **Chunking。**

会重点讲：

- Chunk 到底是什么
- 为什么不能整本书一个 Vector
- Chunk 太大 / 太小分别会怎样
- Chunk Size
- Overlap
- Semantic Chunking

这会开始真正影响：

> **RAG Retrieval Quality。**

---

# Node 048 一句话总结

> **Vector Database 是负责保存大量 Embedding Vector，并通过向量索引和相似度搜索快速找出与 Query Vector 最接近的知识 Chunk 的数据基础设施；它不是 RAG 本身，也不是负责理解语义的模型。**
