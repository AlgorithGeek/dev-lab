# 046-1 - Vector（向量）到底是什么？

> Node 046 · Phase 3：RAG
>
> 上一节我们已经知道：
>
> ```text
> Text
>  ↓
> Embedding Model
>  ↓
> Vector
> ```
>
> 现在新的问题来了：
>
> **Vector 到底是什么？**
>
> 为什么它是一串数字？
>
> 什么叫 Dimension？
>
> 什么叫两个 Vector “近”？
>
> Distance 和 Similarity 有什么区别？
>
> 这一节只学 RAG 真正需要的数学直觉，不系统学习线性代数。

---

# 一、先给一句最简单的定义

Vector，中文叫：

> **向量。**

在我们当前 RAG 语境里，可以先把它理解成：

> **一串按照固定顺序排列的数字。**

例如：

```text
[0.12, -0.84, 0.37]
```

这是一个 Vector。

再比如：

```text
[0.15, -0.80, 0.41]
```

也是一个 Vector。

以后你会看到：

```text
[0.0012, -0.033, 0.812, 0.442, ...]
```

可能有几百、上千个数字。

本质还是一样：

> **一组有顺序的数字。**

---

# 二、为什么不直接叫“数组”？

你是 Java 程序员，看到：

```text
[0.12, -0.84, 0.37]
```

很自然会想：

> “这不就是一个 double[] 吗？”

从程序存储角度：

> **确实可以用数组来存。**

例如：

```java
double[] vector = {0.12, -0.84, 0.37};
```

但“数组”和“向量”关注的东西不一样。

数组强调：

> **数据结构。**

向量强调：

> **这些数字在数学空间里代表一个位置 / 方向，可以参与距离、相似度等计算。**

所以：

```text
Java 里
double[]

可以用来存

数学意义上的
Vector
```

就像：

```text
List<Point>
```

只是存储形式。

真正重要的是：

> **这些 Point 在空间里有什么几何关系。**

---

# 三、先从二维向量开始理解

假设有一个二维 Vector：

```text
[2, 3]
```

为什么叫二维？

因为有两个数字：

```text
x = 2
y = 3
```

我们可以把它画在二维坐标系里：

```text
y

4 |
3 |        ● [2,3]
2 |
1 |
0 +---------------- x
   0  1  2  3  4
```

也就是说：

> `[2,3]` 可以表示这个空间里的一个位置。

再来一个：

```text
[2.2, 3.1]
```

它的位置就会很接近：

```text
[2,3]
```

而：

```text
[10, -5]
```

会离它很远。

这个直觉后面特别重要：

> **Vector 可以被理解成“空间里的一个点”。**

---

# 四、Dimension 是什么？

`Dimension`：

> **维度。**

最简单：

```text
[2, 3]
```

有两个数字：

> **2 Dimensions / 二维**

```text
[2, 3, 7]
```

有三个数字：

> **3 Dimensions / 三维**

```text
[0.12, -0.84, 0.37, 0.51]
```

有四个数字：

> **4 Dimensions / 四维**

所以：

> **Vector 里有多少个数字，它通常就是多少维。**

例如一个 Embedding Model 输出：

```text
1536 个数字
```

我们就说：

> **1536-dimensional vector，1536 维向量。**

---

# 五、1536 维到底长什么样？

我们人脑很容易理解：

```text
二维
三维
```

因为现实世界里能想象。

但是：

```text
1536 维
```

你根本画不出来。

这没关系。

数学不要求你把它真的“看见”。

程序照样可以处理：

```java
double[] vector = new double[1536];
```

虽然人无法在脑子里画出 1536 维空间，但计算机仍然可以：

- 保存
- 计算距离
- 计算相似度
- 找最近邻

所以：

> **高维空间对人类难以想象，但对数学计算完全没有问题。**

---

# 六、Embedding 为什么要把文本变成高维 Vector？

上一节我们已经知道：

```text
"伏特加"
↓
Embedding
↓
Vector A

"老白干"
↓
Embedding
↓
Vector B
```

模型希望做到：

> **语义相近的文本，在向量空间里也比较接近。**

为什么需要很多维？

你可以粗略理解为：

人类语言里的关系太复杂了。

一个词可能同时涉及：

- 类型
- 用途
- 场景
- 情绪
- 主题
- 行业
- 上下文
- 文化
- 语言
- 关系

如果只有二维：

```text
[x, y]
```

能表达的空间关系太有限。

高维空间可以容纳更复杂的关系。

但注意：

> **不要把每一维理解成一个人工命名的属性。**

不是：

```text
第 1 维 = 是否酒
第 2 维 = 酒精度
第 3 维 = 国家
第 4 维 = 价格
```

真实 Embedding 通常不是这样。

语义是分散在整个 Vector 里的。

所以：

> **我们关注的是整个向量之间的关系，而不是某一维的具体含义。**

---

# 七、什么叫两个 Vector “很近”？

这是 RAG 最关键的直觉之一。

假设：

```text
A = [1, 1]
B = [1.1, 1.2]
C = [10, 10]
```

画出来：

```text
y

10|                         ● C
 9|
 8|
 7|
 6|
 5|
 4|
 3|
 2|    ● B
 1|   ● A
 0+-----------------------------
     0 1 2 3 4 5 6 7 8 9 10
```

很明显：

```text
A 和 B
很近
```

而：

```text
A 和 C
很远
```

数学上我们可以计算：

> **Distance，距离。**

所以：

```text
Distance(A, B)
很小

Distance(A, C)
很大
```

于是：

> **距离越小，通常表示两个 Vector 越接近。**

---

# 八、Distance 是什么意思？

`Distance`：

> **距离。**

它回答的问题是：

> **“这两个向量离得有多远？”**

例如二维世界：

```text
A = [0, 0]
B = [3, 4]
```

中学数学里我们学过勾股定理：

```text
距离
=
sqrt(3² + 4²)
=
5
```

这其实已经是一种 Vector Distance。

也就是说：

> 你以前其实早就接触过“向量之间的距离”，只是当时没用 RAG 的名字来理解。

高维空间也是一样。

只不过：

```text
二维：
比较 2 个数字

1536 维：
比较 1536 个数字
```

计算机照样能算。

---

# 九、Similarity 又是什么意思？

`Similarity`：

> **相似度。**

它回答的问题和 Distance 很像，但表达方式相反。

Distance：

```text
越小
→ 越接近
```

Similarity：

```text
越大
→ 越相似
```

例如概念上：

```text
伏特加 vs 老白干

Distance:
0.12
很小

Similarity:
0.93
很高
```

而：

```text
伏特加 vs Java HashMap

Distance:
1.72
很大

Similarity:
0.03
很低
```

所以：

> **Distance 和 Similarity 都是在描述两个 Vector 的关系，只是衡量角度不同。**

---

# 十、是不是“距离近 = 语义一定相同”？

不是。

要非常注意：

> **Vector Distance 是数学关系。**
>
> **“距离近代表语义相似”是 Embedding Model 训练出来的性质。**

也就是说：

```text
Vector 本身
不会自动懂语义
```

如果你随便生成：

```text
伏特加 → [1,2,3]
老白干 → [99,-7,42]
```

这些数字完全没有意义。

真正关键的是：

```text
Embedding Model
```

被训练成：

> **把语义相近的文本映射到相近位置。**

所以链路是：

```text
语义关系
↓
Embedding Model 学出来
↓
Vector 空间关系
↓
Distance / Similarity 可计算
```

不是：

```text
数字天然会理解语言
```

这一点一定要稳住。

---

# 十一、为什么 Query Vector 能和 Document Vector 比？

Indexing 时：

```text
Document Chunk
↓
Embedding Model
↓
Document Vector
```

查询时：

```text
User Query
↓
Embedding Model
↓
Query Vector
```

如果它们进入的是同一个兼容的向量空间：

```text
Document Vector
和
Query Vector
```

就可以比较。

例如：

```text
Document:
restricted account cannot mutate campaign budget

Query:
为什么这个账号改不了预算？
```

虽然文字不同，但经过 Embedding 后：

```text
Document Vector
≈
Query Vector
```

于是搜索系统说：

> **这两个点很近，这个 Document 很可能和 Query 相关。**

这就是语义检索最核心的数学桥梁。

---

# 十二、一个非常重要的区别：Vector 是结果，Embedding 是过程

这两个词特别容易混。

`Embedding`：

> **把文本变成向量的过程 / 模型能力。**

`Vector`：

> **这个过程最终产生的数字结果。**

所以：

```text
文本
↓
Embedding
↓
Vector
```

类似：

```text
Java 对象
↓
Serialization
↓
JSON
```

其中：

```text
Serialization
= 过程

JSON
= 结果
```

同理：

```text
Embedding
= 过程 / 模型能力

Vector
= 结果
```

---

# 十三、Vector Store 存的到底是什么？

现在再看 Vector Store，就更容易了。

例如：

```json
{
  "text": "restricted 账户不允许修改预算",
  "vector": [0.12, -0.84, 0.37, ...],
  "metadata": {
    "platform": "BIGO",
    "source": "bigo-api.md"
  }
}
```

这里：

```text
text
= 原始 Chunk

vector
= Embedding 结果

metadata
= 来源、平台、版本等附加信息
```

Vector Store 最重要的能力之一就是：

```text
给我一个 Query Vector
↓
帮我找最接近的 Document Vector
↓
返回对应 Chunk
```

所以它并不是只存一堆看不懂的数字。

它需要保留：

> **Vector 和原始知识之间的对应关系。**

否则你只找到了一个 Vector，却不知道它对应哪段文字，就没有意义。

---

# 十四、Top-K 是怎么来的？

假设 Vector Store 有：

```text
100000 个 Document Vector
```

用户 Query 产生：

```text
Query Vector
```

系统计算：

```text
Query ↔ Doc 1
Query ↔ Doc 2
Query ↔ Doc 3
...
```

然后根据：

```text
Distance / Similarity
```

排序。

例如：

```text
Chunk 8291  similarity = 0.94
Chunk 120   similarity = 0.91
Chunk 3872  similarity = 0.87
Chunk 55    similarity = 0.72
...
```

如果：

```text
Top-K = 3
```

就拿：

```text
8291
120
3872
```

对应的 Chunk。

所以 Top-K 本质上就是：

> **根据相似关系排序后，取最靠前的 K 个结果。**

---

# 十五、那是不是要真的和 100000 个 Vector 一个个比较？

最朴素的做法：

> **可以。**

这叫类似：

```text
Brute Force
暴力搜索
```

如果只有 1000 个 Vector：

```text
Query
vs
1000 个 Vector
```

直接算可能完全没问题。

但是如果：

```text
1 亿个 Vector
```

每次全部比较就可能很慢。

所以 Vector Database 会使用：

> **近似最近邻搜索**

英文：

```text
ANN
Approximate Nearest Neighbor
```

可能涉及：

- HNSW
- IVF
- PQ
- 各种索引结构

但是：

> **这些现在全部可以当黑盒。**

我们作为 Agent Engineer 当前只需要知道：

```text
数据很多时
↓
Vector DB 会建立特殊索引
↓
更快找出“很可能最近”的那些 Vector
```

至于 HNSW 图怎么连边、IVF 怎么分桶：

> **目前不是我们的主线。**

---

# 十六、Nearest Neighbor 是什么？

这个词以后很容易看到。

`Nearest`：

> 最近的

`Neighbor`：

> 邻居

所以：

```text
Nearest Neighbor
```

就是：

> **最近邻。**

假设：

```text
Query Vector = Q
```

周围有：

```text
A
B
C
D
E
```

距离：

```text
Q → A = 0.12
Q → B = 0.19
Q → C = 1.01
Q → D = 1.53
Q → E = 2.00
```

那么：

```text
A
```

就是最近邻之一。

如果取：

```text
Top-2
```

就是：

```text
A
B
```

所以 Vector Search 经常可以理解成：

> **Nearest Neighbor Search，最近邻搜索。**

---

# 十七、那“距离”只有一种算法吗？

不是。

这是一个很重要的概念。

Vector 之间怎么判断“近”，可以有不同方法。

常见的：

```text
Euclidean Distance
欧氏距离

Dot Product
点积

Cosine Similarity
余弦相似度
```

它们关注的数学性质不完全一样。

当前 Node 046 不展开公式。

你只需要知道：

> **“两个 Vector 有多接近”并不是唯一一种计算方式。**

下一节 Node 047 会专门讲：

> **Cosine Similarity 到底在衡量什么。**

---

# 十八、欧氏距离可以先理解成什么？

`Euclidean Distance`：

> **欧氏距离。**

最直观就是：

> **空间里两点之间的直线距离。**

二维：

```text
A ●---------● B
```

测一下：

> A 到 B 有多远。

三维也是类似。

高维也一样，只是人看不见。

所以如果你脑子里想：

```text
Vector
≈
空间中的点

Euclidean Distance
≈
两个点之间的直线距离
```

就已经够了。

---

# 十九、Similarity 和 Distance 为什么会并存？

例如：

```text
A 和 B 很接近
```

可以有两种表达：

### 距离表达

```text
Distance = 0.08
```

非常小。

### 相似度表达

```text
Similarity = 0.95
```

非常高。

本质都在说：

> **A 和 B 很接近。**

所以以后你用不同 Vector DB / Embedding 框架时：

有的 API 返回：

```text
distance
```

有的返回：

```text
score
similarity
```

不要看到字段名字不一样就懵。

首先要搞清楚：

> **这个值是越大越相关，还是越小越相关？**

这是实际开发里很重要的细节。

---

# 二十、Score 是什么意思？

以后检索结果里经常看到：

```text
score
```

`Score`：

> **得分。**

例如：

```json
{
  "text": "账户处于 restricted 状态时不能修改预算",
  "score": 0.93
}
```

通常表示：

> **这条结果和 Query 的相关程度。**

但是：

> **不要默认所有系统 score 都是 0~1，也不要默认越大一定越好。**

不同：

- 数据库
- 相似度算法
- 框架

可能定义不同。

所以真正写代码时一定看 API 文档。

工程上记住：

```text
score
只是一个检索评分

具体怎么解释
看当前系统定义
```

---

# 二十一、Vector 里的“方向”是什么？

这是为下一节 Cosine Similarity 铺路。

二维向量：

```text
[1, 1]
```

可以画成一根从原点出发的箭头：

```text
        ●
       /
      /
     /
O ●
```

所以 Vector 在数学里不仅可以表示：

> 一个位置

也可以看成：

> **一个方向 + 长度。**

例如：

```text
A = [1, 1]
B = [10, 10]
```

它们长度差很多：

```text
B 比 A 长很多
```

但方向几乎完全相同。

这就引出一个问题：

> **如果我只关心“方向是否类似”，而不太关心长度怎么办？**

答案就是下一节：

> **Cosine Similarity。**

它会重点看：

> **两个 Vector 的夹角。**

现在先知道这个铺垫就够了。

---

# 二十二、为什么“方向”能和语义有关？

注意：

> **不是方向天然代表语义。**

依然是 Embedding Model 训练的结果。

模型可能把：

```text
苹果手机
iPhone
```

映射成：

```text
方向比较接近的 Vector
```

而：

```text
红烧牛肉
```

方向完全不一样。

于是：

```text
Cosine Similarity
```

就可以利用这种空间关系判断语义接近程度。

所以始终记住：

```text
语义结构
不是数学公式凭空创造的

而是
Embedding Model
先学出来的
```

数学公式只是：

> **负责测量这个空间。**

---

# 二十三、一个具体 RAG 例子

假设有三个 Chunk。

## Chunk A

```text
账户处于 restricted 状态时不允许修改 Campaign Budget。
```

Embedding：

```text
Vector A
```

## Chunk B

```text
素材审核失败后 Campaign 会进入 FAILED。
```

Embedding：

```text
Vector B
```

## Chunk C

```text
HashMap 平均查询复杂度为 O(1)。
```

Embedding：

```text
Vector C
```

用户：

```text
为什么这个账号改不了预算？
```

产生：

```text
Query Vector
```

假设相似度：

```text
Query ↔ A = 0.94
Query ↔ B = 0.61
Query ↔ C = 0.05
```

那么：

```text
A
```

最相关。

如果：

```text
Top-K = 2
```

返回：

```text
A
B
```

再把这两个 Chunk 放进 Context。

整个流程：

```text
Query
↓
Embedding
↓
Query Vector
↓
Similarity Search
↓
Top-K Document Vectors
↓
找到对应 Chunks
↓
Context
↓
LLM
```

Vector 的角色就在中间。

---

# 二十四、Vector 是“知识本身”吗？

不是。

这个点一定要分清。

例如：

```text
"restricted 账户不能修改预算"
```

这是知识内容。

它对应：

```text
[0.12, -0.84, ...]
```

这个 Vector 是：

> **用于检索的数学表示。**

它不是给人看的知识正文。

所以：

```text
Chunk
=
知识本体

Vector
=
知识的检索表示
```

RAG 最后给 LLM 的通常还是：

> **原始 Chunk 文本。**

而不是：

```text
[0.12, -0.84, ...]
```

因为聊天 LLM 最终需要阅读的是文本内容。

Vector 的主要工作是：

> **帮你把正确的 Chunk 找出来。**

---

# 二十五、为什么 Vector Store 还要保存原文？

现在答案就非常清楚了。

如果只保存：

```text
Vector A
Vector B
Vector C
```

检索出来：

```text
Vector A 最相似
```

然后呢？

你不知道：

> Vector A 对应什么知识。

所以必须有映射：

```text
Vector A
→
Chunk A
→
Metadata A
```

因此典型 Vector Store 记录可以想成：

```text
ID
Chunk Text
Vector
Metadata
```

查询：

```text
Query Vector
↓
找到 ID = 8291
↓
取出 Chunk Text
↓
放入 LLM Context
```

---

# 二十六、维度越高是不是越准确？

不一定。

这和上一节 Embedding Model 的选择一样。

更多 Dimension 可能意味着：

- 更多存储
- 更多内存
- 更多计算
- 更大的索引

但不保证：

> **一定检索更准确。**

真正重要的是：

> **Embedding Model 在你的业务数据上的检索效果。**

所以以后评价：

```text
Model A：1024 维
Model B：3072 维
```

不能直接说：

> B 一定更强。

还要看：

- 中文
- 领域数据
- Recall
- Top-K 命中
- 延迟
- 成本

---

# 二十七、两个不同维度的 Vector 能直接比较吗？

通常不能。

例如：

```text
A = [1, 2, 3]
```

是三维。

```text
B = [1, 2, 3, 4]
```

是四维。

你无法直接按同一套标准计算：

```text
A vs B
```

因为它们不在同一个维度空间。

这也是为什么更换 Embedding Model 时：

如果原模型输出：

```text
1536 维
```

新模型输出：

```text
1024 维
```

Vector Store 的索引配置通常也要调整。

这是非常实际的工程问题。

---

# 二十八、就算维度一样，也不代表能比较

这点更加重要。

假设：

```text
Model A
输出 1024 维

Model B
也输出 1024 维
```

是不是就能直接比较？

> **也不一定。**

因为：

```text
A 的 1024 维空间
```

和：

```text
B 的 1024 维空间
```

可能完全不是一套坐标体系。

就像：

```text
地图 A：
原点在北京

地图 B：
原点在纽约
```

虽然都用：

```text
x, y
```

坐标，但不能直接比较。

所以真正要求是：

> **同一套或明确兼容的 Embedding Space。**

这也是上一节为什么强调：

> 更换 Embedding Model 通常需要重新 Embedding 文档。

---

# 二十九、Vector Search 会不会完全准确？

不会。

首先：

```text
Embedding
```

本身就不是完美语义表示。

其次：

```text
Similarity
```

只是一种数学近似。

再加上：

```text
ANN
近似最近邻
```

为了速度可能不做绝对暴力搜索。

所以真实世界：

> **Vector Search 是“很有用的语义检索手段”，不是“保证找到真理”。**

因此 RAG 才需要：

- Keyword Search
- Metadata Filter
- Hybrid Search
- Rerank
- Evaluation

这些后续机制。

---

# 三十、作为 Agent Engineer，要学 Vector 到什么程度？

## 必须掌握

### 1. Vector 是什么

```text
一串固定顺序数字
```

在 Embedding 语境里：

> **代表文本在语义空间中的数学位置。**

### 2. Dimension 是什么

```text
Vector 有多少个数字
≈
多少维
```

### 3. Distance 是什么

> **衡量两个 Vector 有多远。**

### 4. Similarity 是什么

> **衡量两个 Vector 有多相似。**

### 5. 为什么 Vector 能用于 RAG

因为：

```text
语义相近
↓
Embedding Model
↓
Vector 更接近
```

### 6. Vector Store 为什么能检索

因为：

```text
Query Vector
↓
Nearest Neighbor Search
↓
找到相近 Document Vector
```

### 7. Vector 不是知识正文

```text
Chunk
= 知识内容

Vector
= 检索表示
```

---

# 三十一、哪些东西现在可以继续黑盒？

暂时不要求：

```text
线性代数完整体系
向量空间公理
矩阵变换证明
特征值 / 特征向量
HNSW 内部图算法
IVF
PQ
ANN 算法证明
高维空间理论
```

这些都不是当前 Agent 应用工程主线。

我们只要：

> **会使用、会设计、会看结果、会 Debug。**

---

# 三十二、把 Embedding 和 Vector 连起来

现在：

```text
Text
↓
Embedding Model
↓
Vector
```

可以真正拆开理解了。

`Embedding Model`：

> **负责决定这段文本在语义空间应该放在哪里。**

`Vector`：

> **这个位置的数学坐标。**

`Similarity / Distance`：

> **测量两个坐标之间的关系。**

`Vector Store`：

> **保存大量坐标，并帮助我们快速找附近的坐标。**

`Chunk`：

> **坐标背后真正对应的知识正文。**

这一套就是向量 RAG 的核心骨架。

---

# 三十三、Node 046 最后只记 7 件事

1. **Vector = 向量，可以先理解成一串有顺序的数字。**

2. **Dimension = 维度，Vector 有多少个数字就有多少维。**

3. 在 Embedding 场景里：
   > **Vector 可以理解成文本在语义空间中的一个位置。**

4. **Distance** 衡量“有多远”，通常越小越接近。

5. **Similarity** 衡量“有多像”，通常越高越相似。

6. 真正让“语义相似 → Vector 接近”的，不是数学公式，而是：
   > **Embedding Model 的训练结果。**

7. Vector Search 做的事可以粗略理解成：
   ```text
   Query Vector
   ↓
   找最近邻
   ↓
   找回对应 Chunk
   ```

---

# 三十四、下一节：Node 047 - Cosine Similarity

现在我们已经知道：

```text
两个 Vector
可以比较
```

但还有一个关键问题：

> **到底怎么比较？**

下一节专门看：

```text
Cosine Similarity
余弦相似度
```

它不是主要看：

> “两个点直线距离多远。”

而更像是在问：

> **“这两个 Vector 指向的方向有多一致？”**

我们会从最直观的二维箭头开始解释：

```text
A ↗
B ↗

方向接近
→ Cosine Similarity 高
```

以及：

```text
A →
B ↑

方向差很多
→ Similarity 低
```

不用手算复杂公式，只需要真正理解它为什么适合拿来比较 Embedding。

---

# Node 046 一句话总结

> **Vector 是 Embedding Model 为文本生成的数学坐标；RAG 通过计算 Query Vector 与 Document Vector 的距离或相似度，找到语义上更接近的知识 Chunk。**
