# 047-1 - Cosine Similarity（余弦相似度）到底在衡量什么？

> Node 047 · Phase 3：RAG
>
> 上一节我们已经知道：
>
> - Embedding 把文本变成 Vector
> - Vector 可以看成语义空间里的“坐标”
> - Retrieval 需要判断 Query Vector 和 Document Vector 谁更接近
>
> 这一节只回答一个问题：
>
> **Cosine Similarity 到底在比较什么？为什么它经常被拿来比较 Embedding？**
>
> 不做复杂手算，只建立 RAG 工程真正需要的数学直觉。

---

# 一、先拆英文

`Cosine Similarity`

中文：

> **余弦相似度**

拆开：

```text
Cosine
= 余弦

Similarity
= 相似度
```

所以它本质上是：

> **用“余弦”这种数学方法，衡量两个 Vector 有多相似。**

但真正要理解的是：

> **它主要看两个向量“方向有多一致”。**

---

# 二、先别管公式，先把 Vector 想成箭头

上一节我们说 Vector 可以看成一个点。

现在换一种等价理解：

> **Vector 也可以看成从原点出发的一根箭头。**

例如：

```text
A = [1, 1]
```

可以想成：

```text
      ↗ A
     /
    /
O
```

再比如：

```text
B = [2, 2]
```

它也朝：

```text
↗
```

只是更长。

所以：

```text
A = [1,1]
B = [2,2]
```

虽然长度不同，但方向完全一样。

---

# 三、Cosine Similarity 最关心“夹角”

假设：

```text
A ↗
B ↗
```

两个方向几乎一样，夹角很小。

那么：

> **Cosine Similarity 很高。**

如果：

```text
A →
B ↑
```

一个向右，一个向上，夹角大约 90°。

那么：

> **Cosine Similarity 比较低。**

如果：

```text
A →
B ←
```

方向完全相反，夹角 180°。

那么：

> **Cosine Similarity 最低。**

所以可以先记成一句话：

> **余弦相似度主要在看两个向量“朝向是否一致”。**

---

# 四、为什么叫“Cosine”？

中学数学里：

```text
cos(0°) = 1

cos(90°) = 0

cos(180°) = -1
```

所以刚好：

```text
方向完全一致
↓
夹角 0°
↓
cos = 1
↓
很相似
```

方向垂直：

```text
夹角 90°
↓
cos = 0
↓
关系弱
```

方向完全相反：

```text
夹角 180°
↓
cos = -1
↓
方向相反
```

这就是为什么“余弦”能被拿来表达方向相似。

---

# 五、公式长什么样？

公式是：

```text
cos(θ) = (A · B) / (|A| × |B|)
```

或者写成：

```text
Cosine Similarity(A, B)
=
A · B
───────
|A||B|
```

现在不要急着算。

只要知道三件事：

```text
A · B
= Dot Product，点积

|A|
= A 的长度

|B|
= B 的长度
```

这个公式最终算出来的，本质就是：

> **两个 Vector 的夹角关系。**

对 RAG 工程来说，会解释它比会手算它更重要。

---

# 六、为什么不直接看“直线距离”？

假设：

```text
A = [1,1]
B = [10,10]
```

A 和 B 方向完全一样，但 B 比 A 长很多。

如果只算普通直线距离：

> 两个点其实离得挺远。

但如果更关心：

> **它们表达的模式 / 方向是不是一致**

那么 Cosine Similarity 会认为：

> **非常相似。**

因为：

```text
夹角 = 0°
cos = 1
```

---

# 七、这为什么适合 Embedding？

在 Embedding 场景里，我们很多时候更关心：

> **两个文本的语义方向是否相近。**

例如概念上：

```text
"为什么账号改不了预算？"

和

"restricted account cannot modify campaign budget"
```

Embedding Model 把它们映射成两个 Vector。

如果模型训练得好：

> 两个 Vector 会朝向相近的方向。

于是 Cosine Similarity 就能发现：

```text
它们虽然字面不同
但语义模式很接近
```

所以：

> **Embedding Model 负责创造有语义结构的空间。**
>
> **Cosine Similarity 负责测量这个空间里的方向关系。**

---

# 八、再次强调：Cosine Similarity 自己不懂语义

它根本不懂“伏特加”“老白干”是什么意思。

它只看到：

```text
Vector A
Vector B
```

然后机械地计算：

```text
两个方向有多接近？
```

真正把：

```text
伏特加
老白干
```

映射到相近方向的是：

> **Embedding Model。**

所以：

```text
语义智能
主要来自 Embedding Model

数学测量
来自 Cosine Similarity
```

---

# 九、Cosine Similarity 的值怎么理解？

理论上：

```text
-1 到 1
```

一般直觉：

```text
接近 1
→ 方向非常一致

接近 0
→ 方向关系较弱 / 接近垂直

接近 -1
→ 方向相反
```

但是实际 Embedding API / Vector DB 里：

> **不要死记 score 一定在 -1~1。**

因为不同系统可能：

- 做归一化
- 转换成 distance
- 改成 0~1
- 返回别的 score 定义

所以真正开发时：

> **看当前数据库 / SDK 文档，确认 score 的含义。**

---

# 十、为什么有时候会看到 Cosine Distance？

除了：

```text
Cosine Similarity
```

你还可能看到：

```text
Cosine Distance
```

直觉上：

```text
Similarity
越大 → 越相似

Distance
越小 → 越相似
```

很多系统会使用类似：

```text
Cosine Distance = 1 - Cosine Similarity
```

例如：

```text
Similarity = 0.92
Distance = 0.08
```

它们可能都在表达：

> **这两个 Vector 很接近。**

---

# 十一、Cosine Similarity 和 Euclidean Distance 有什么区别？

`Euclidean Distance`，欧氏距离，更像：

> **两个点之间的直线距离。**

而 Cosine Similarity 更像：

> **两个箭头方向有多一致。**

例如：

```text
A = [1,1]
B = [10,10]
```

Euclidean：

> 两个点距离很远。

Cosine：

> 两个方向完全一样，相似度极高。

所以它们关注的是不同东西。

---

# 十二、那到底应该用哪个？

不要形成：

> “Cosine 一定比 Euclidean 高级。”

没有这种绝对结论。

到底用：

- Cosine Similarity
- Euclidean Distance
- Dot Product

要看：

> **Embedding Model 是怎么设计和推荐的。**

现实开发里最重要的原则：

> **优先按照 Embedding Model / Vector DB 官方推荐的 metric。**

`metric`：

> **度量方式。**

---

# 十三、为什么 Dot Product 也经常出现？

`Dot Product`：

> **点积。**

前面的 Cosine 公式里就有：

```text
A · B
```

如果 Vector 已经提前做过归一化，让长度都等于 1：

```text
|A| = 1
|B| = 1
```

那么：

```text
Cosine Similarity
=
A · B
────────
1 × 1
```

就变成：

```text
Cosine Similarity
=
Dot Product
```

所以在一些 Embedding 系统里，Dot Product 和 Cosine 的排序结果可能非常接近，甚至等价。

---

# 十四、Normalization 是什么？

`Normalization`：

> **归一化。**

在这里可以粗略理解成：

> **把 Vector 的长度调整到统一标准，但尽量保留方向。**

例如：

```text
A = [1,1]
B = [10,10]
```

归一化后可能都接近：

```text
[0.707, 0.707]
```

方向不变，但长度统一。

现在只理解作用即可，不需要自己推公式。

---

# 十五、一个真正的 RAG 检索例子

知识库：

```text
Chunk A：
restricted 账户不能修改 Campaign Budget

Chunk B：
素材审核失败后 Campaign 进入 FAILED

Chunk C：
HashMap 查询平均复杂度是 O(1)
```

分别 Embedding：

```text
A → Vector A
B → Vector B
C → Vector C
```

用户：

```text
为什么这个账号改不了预算？
```

变成：

```text
Query Vector
```

然后：

```text
cos(Query, A) = 0.94
cos(Query, B) = 0.57
cos(Query, C) = 0.04
```

系统排序：

```text
A > B > C
```

如果：

```text
Top-K = 2
```

返回：

```text
Chunk A
Chunk B
```

然后放进 Context。

这里 Cosine Similarity 的工作已经结束。

---

# 十六、它不是在判断“答案对不对”

这一点非常重要。

```text
Cosine Similarity = 0.94
```

不代表：

> **这个 Chunk 有 94% 概率是正确答案。**

它只是表示：

> **按照当前 Embedding 空间和这个度量方式，这两个向量非常相似。**

它不负责判断：

- 文档是否过期
- 文档是否真实
- 结论是否正确
- 用户是否有权限
- 资料是否足够回答

所以：

```text
Similarity 高
≠
事实一定正确
```

---

# 十七、相似度高，也可能搜错吗？

当然。

比如用户问：

```text
Apple Watch Ultra 4 的电池续航是多少？
```

知识库里有：

```text
Chunk A：
Apple Watch Ultra 3 电池续航……

Chunk B：
Apple Watch Ultra 4 表带尺寸……

Chunk C：
Ultra 4 电池续航……
```

因为 Apple Watch、Ultra、电池等语义很接近，旧型号文档也可能排得很高。

所以还要结合：

```text
Metadata Filter
Version
Product Model
Rerank
Hybrid Search
```

这说明：

> **Cosine Similarity 只是 Retrieval 的一个信号，不是整个 Retrieval 系统。**

---

# 十八、Threshold 是什么？

`Threshold`：

> **阈值。**

例如：

```text
similarityThreshold = 0.75
```

可能表示：

> **相似度低于 0.75 的结果不要。**

假设：

```text
A = 0.93
B = 0.82
C = 0.61
D = 0.30
```

Threshold：

```text
0.75
```

那么只保留：

```text
A
B
```

这样可以避免为了凑 Top-K，把明显无关的结果也塞进 Context。

---

# 十九、Top-K 和 Threshold 可以一起用

例如：

```text
Top-K = 5
Threshold = 0.75
```

逻辑可以是：

```text
先找最相似的一批
↓
最多取 5 个
↓
同时要求 score >= 0.75
```

所以最后可能只返回 3 个，而不是必须凑满 5 个。

工程上：

> **“没有足够相关资料”比“硬塞五条垃圾资料”更好。**

---

# 二十、阈值是不是 0.8 最好？

不是。

绝对不能记：

```text
0.8 = 好
0.7 = 差
```

因为 score 会受很多东西影响：

- Embedding Model
- 数据集
- 文本长度
- 语言
- Metric
- Vector DB 实现
- 是否归一化

所以 Threshold 应该通过：

> **真实数据 Evaluation**

来决定。

---

# 二十一、Cosine Similarity 是不是 AI？

不是。

它就是数学计算。

给两个 Vector：

```text
A
B
```

它不调用 LLM，不进行推理，也不读文字。

只是计算：

```text
点积
长度
比例
```

所以：

> **Cosine Similarity 本身完全可以是普通 Java / C++ 数学代码。**

真正的 AI 能力来自：

> **Embedding Model 生成了有意义的 Vector。**

---

# 二十二、如果让我用 Java 写，是什么感觉？

概念上可以想象：

```java
double similarity =
    cosineSimilarity(queryVector, documentVector);
```

然后：

```java
if (similarity >= threshold) {
    // 认为值得进入候选结果
}
```

真实项目里通常不会自己遍历几百万个向量手写 cosine。

而是让：

```text
Vector Database
```

帮你做：

```text
Search
Sort
Top-K
Index
ANN
```

所以需要理解：

> **它在算什么。**

不一定要自己实现生产级搜索引擎。

---

# 二十三、和我们的“黑盒边界”怎么划？

对于 Agent Engineer：

## 必须懂

- Cosine Similarity 是什么
- 它主要看方向 / 夹角
- 大致值怎么解释
- Similarity 和 Distance 的区别
- 为什么适合某些 Embedding
- Threshold / Top-K 是什么
- metric 应遵循模型和数据库约定

## 可以先黑盒

- 高维几何证明
- 点积完整线性代数理论
- 余弦定理推导
- ANN 索引内部如何优化 cosine
- SIMD / GPU 向量计算优化
- HNSW 搜索细节

继续坚持：

> **理解机制 + 会使用 + 会 Debug。**

---

# 二十四、现在把整个向量 RAG 再串一遍

## Indexing

```text
Chunk
↓
Embedding Model
↓
Document Vector
↓
Vector Store
```

## Retrieval

```text
Query
↓
Embedding Model
↓
Query Vector
↓
Cosine Similarity / Vector Search
↓
Top-K
↓
Relevant Chunks
```

## Generation

```text
Relevant Chunks
↓
Context
↓
Chat LLM
↓
Answer
```

所以 Cosine Similarity 的位置非常明确：

> **它位于“向量已经生成之后，真正开始比较 Query 和 Document”的阶段。**

---

# 二十五、用一句生活化的话理解

假设 Embedding Model 把每句话放到了一个巨大的“语义地图”里。

用户问题也被放进去。

Cosine Similarity 做的事情不是：

> “重新读懂所有文档。”

而是：

> **看看哪些文档箭头和用户问题的箭头朝向最一致。**

朝向越接近：

> 越值得优先取出来。

---

# 二十六、Node 047 只记住这 7 件事

1. **Cosine Similarity = 余弦相似度。**

2. 它主要衡量：
   > **两个 Vector 的方向 / 夹角有多一致。**

3. 一般直觉：
   ```text
   越接近 1 → 越相似
   接近 0 → 关系弱
   接近 -1 → 方向相反
   ```
   但实际系统 score 定义要看文档。

4. **Embedding Model 负责制造有语义的空间，Cosine 只负责数学测量。**

5. Cosine Similarity：
   > **不是正确率，不代表答案有多少概率正确。**

6. Retrieval 常见组合：
   ```text
   Top-K
   +
   Threshold
   ```

7. 选择 Cosine / Dot Product / Euclidean：
   > **优先遵循 Embedding Model 官方推荐，再用真实数据评估。**

---

# 二十七、下一节：Node 048 - Vector Database

到现在我们已经知道：

```text
Text
↓
Embedding
↓
Vector
↓
Similarity
```

新的问题来了：

> **几十万、几百万、几亿个 Vector 到底放在哪里？**

以及：

> **为什么不能直接存在普通 List 里每次遍历？**

下一节进入：

```text
Vector Database
向量数据库
```

我们会看：

- Vector Database 到底存什么
- 它和 MySQL 有什么区别
- Vector Store 和 Vector Database 的关系
- 为什么需要 ANN Index
- pgvector / Qdrant / Milvus / Elasticsearch 等分别是什么类型
- Agent Engineer 到底需要掌握到什么程度

依然不深入 HNSW 数学算法内部。

---

# Node 047 一句话总结

> **Cosine Similarity 不负责“理解语义”，它只负责比较两个 Embedding Vector 的方向是否一致；Embedding Model 先把语义关系编码进向量空间，余弦相似度再用数学方式把这种关系测出来。**
