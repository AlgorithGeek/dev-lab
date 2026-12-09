# 045-1 - Embedding 到底是什么？

> Node 045 · Phase 3：RAG
>
> 上一节我们已经把 RAG 的完整流程串起来了。
>
> 现在放大其中最关键的黑盒之一：
>
> ```text
> Text
>  ↓
> Embedding
>  ↓
> Vector
> ```
>
> 这一节的目标不是研究神经网络内部怎么训练。
>
> 我们要搞清楚的是：
>
> **Embedding 在 RAG 里到底干什么、输入输出是什么、为什么能支持语义检索，以及作为 Agent Engineer 我们到底需要掌握到什么程度。**

---

# 一、先给一句最核心的定义

Embedding 可以先理解成：

> **把一段文本映射成一个固定长度的数字向量，让“语义上的相似”能够变成“数学上的接近”。**

例如：

```text
"苹果手机"
      ↓
Embedding Model
      ↓
[0.12, -0.84, 0.37, 0.51, ...]
```

再比如：

```text
"iPhone"
      ↓
Embedding Model
      ↓
[0.10, -0.81, 0.35, 0.49, ...]
```

如果这两个文本语义很相近，那么它们产生的向量通常也会比较接近。

而：

```text
"红烧牛肉"
      ↓
Embedding Model
      ↓
[-0.63, 0.17, 0.91, -0.22, ...]
```

则会离前两个更远。

所以 Embedding 最核心的价值是：

> **把“人类语言里的意思”转换成“计算机可以比较的数字表示”。**

---

# 二、Embedding 这个英文到底是什么意思？

`Embedding` 常见翻译是：

- 嵌入
- 向量嵌入
- 表征

这里不要被“嵌入”两个字吓到。

你可以把它理解成：

> **把某个东西放进一个数学空间里。**

例如原本是：

```text
苹果手机
iPhone
红烧牛肉
Java
Spring Boot
```

经过 Embedding 后，都被放进同一个“向量空间”。

于是它们不再只是文字，而是在这个空间里拥有一个位置。

粗略想象：

```text
        Java
          ●
        /
Spring ●


                       ● 红烧牛肉


      ● iPhone
    ● 苹果手机
```

当然真实向量不是二维平面，而可能是几百、上千甚至更多维。

但直觉就是：

> **语义相近的内容，在这个空间里更靠近。**

---

# 三、Embedding Model 是模型，但它不是聊天 LLM

这个点一定要分清。

RAG 里经常同时存在：

```text
Embedding Model
+
Chat LLM
```

它们都叫 Model，但职责不同。

## Chat LLM

例如：

```text
用户：
为什么这个账号不能修改预算？

↓
LLM

↓
自然语言回答
```

它的输出通常是：

> 一段文本。

---

## Embedding Model

输入：

```text
为什么这个账号不能修改预算？
```

输出：

```text
[0.21, -0.73, 0.44, ...]
```

它不会跟你聊天。

它的任务更像一个函数：

```java
float[] embed(String text);
```

输入文本。

输出 Vector。

所以你以后看到：

```text
Embedding API
Embedding Model
Embedding Client
```

脑子里不要想成：

> “另一个 ChatGPT。”

而要想成：

> **一个 text → vector 的模型服务。**

---

# 四、为什么这里还需要模型？

我们之前讨论过：

> “RAG 找资料是不是纯算法？”

现在答案更清楚了。

假设用户问：

```text
为什么这个账号改不了预算？
```

知识库里有：

```text
restricted account cannot mutate campaign budget
```

如果只做关键词匹配：

用户问题里没有：

```text
restricted
mutate
campaign budget
```

文档里也没有：

```text
为什么
账号
改不了
预算
```

字面差异很大。

但人一看就知道：

> **这两句话高度相关。**

这个“相关性”如果完全靠普通字符串匹配，很难表达。

Embedding Model 就负责：

> **把两段文字压到一个能表达语义关系的向量空间。**

于是：

```text
为什么这个账号改不了预算？
        ↓
   Query Vector
```

和：

```text
restricted account cannot mutate campaign budget
        ↓
  Document Vector
```

可能非常接近。

后面的搜索算法只需要：

> **找最近的向量。**

所以可以把“智能”拆成两部分：

```text
Embedding Model
负责：
把语义变成数学表示

Similarity / Vector Search
负责：
机械地比较这些数学表示
```

这一点很重要：

> **搜索本身未必聪明，聪明主要来自“如何表示语义”。**

---

# 五、Embedding 不是“提取关键词”

这个误区很常见。

用户问：

```text
为什么 Bigo 的这个账号不能修改预算？
```

Embedding 并不是先变成：

```text
关键词：
Bigo
账号
预算
修改失败
```

然后再存。

它更像是：

```text
整段文本
 ↓
Embedding Model
 ↓
一个整体语义向量
```

也就是说：

> **Embedding 不是传统意义上的关键词提取。**

它不会返回：

```json
{
  "keywords": ["Bigo", "预算", "修改失败"]
}
```

而是：

```json
{
  "embedding": [0.13, -0.72, 0.44, ...]
}
```

所以：

> **关键词是人还能直接读懂的离散信息。**
>
> **Embedding 是机器用于表达语义关系的连续数值表示。**

---

# 六、那用户 Query 是不是“整段直接 Embedding”？

最基础的 RAG：

> **是的。**

例如：

```text
User Query:
为什么 Bigo 的这个账号不能修改预算？

↓
Embedding Model

↓
Query Vector
```

也就是说，整个 Query 作为一次输入交给 Embedding Model。

这不是：

```text
先让 Chat LLM 总结
↓
再 Embedding
```

才能工作。

因为 Embedding Model 本身就负责：

> **把输入文本整体转换成语义表示。**

---

# 七、但“先处理 Query 再 Embedding”也完全存在

你之前想到：

> “是不是应该先让 AI 提炼重点，再 Embedding？”

这个想法不是错的。

它属于：

> **Query Processing / Query Rewrite。**

例如用户说：

```text
那这个为什么还是不行？
```

如果直接 Embedding：

```text
那这个为什么还是不行？
↓
Vector
```

这个向量可能很难表达真正的问题。

因为：

> “这个”到底是什么？

于是系统可以先结合对话历史：

```text
上一轮：
Bigo Campaign 修改预算失败

当前：
那这个为什么还是不行？
```

通过规则或 LLM 改写成：

```text
Bigo Campaign 修改预算失败的原因
```

然后：

```text
改写后的 Query
↓
Embedding
↓
Query Vector
```

所以更完整的链路是：

```text
User Query
   ↓
Query Processing（可选）
   ↓
Embedding
   ↓
Query Vector
```

结论：

> **Embedding 本身不等于“问题改写”。**
>
> **Query Rewrite 和 Embedding 是两个不同步骤。**

---

# 八、Embedding 和 Token 有什么关系？

我们以前学过 Token。

例如：

```text
"Hello world"
```

模型内部会先把输入处理成 Token。

Embedding Model 当然也要处理 Token。

但对于 Agent Engineer 来说，你现在不需要钻进：

```text
Tokenizer
↓
Token Embedding
↓
Transformer Layers
↓
Pooling
↓
Sentence Embedding
```

这些内部细节。

我们只需要抓住 API 层：

```text
输入：
String / List<String>

输出：
Vector / List<Vector>
```

也就是说：

> **Token 是模型内部处理文本的基本单位。**
>
> **我们在 RAG 里说的 Embedding，通常关注的是整段文本最终得到的向量表示。**

不要把：

```text
Token Embedding
```

和：

```text
RAG 文本 Embedding
```

混在一起。

底层有联系，但学习层级不同。

---

# 九、Document 和 Query 为什么可以互相比较？

这是 Embedding 在 RAG 里最关键的一点。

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

然后：

```text
Query Vector
↕
Document Vector
```

进行相似度比较。

为什么可以比？

因为它们被放进了：

> **同一个向量空间。**

比如：

```text
Document:
账户处于 restricted 状态时禁止修改 Campaign Budget。

Query:
为什么账号改不了预算？
```

如果使用兼容的 Embedding 表示：

```text
Document Vector
≈
Query Vector
```

于是系统认为：

> **这段 Document 很可能和 Query 有关。**

---

# 十、这里有一个工程上的重要规则：不要乱换 Embedding Model

假设你建立知识库时用：

```text
Embedding Model A
```

于是所有 Document Vector 都来自 A。

后来查询时突然用：

```text
Embedding Model B
```

然后拿 B 生成的 Query Vector 去和 A 的 Document Vector 比。

通常是不合理的。

因为：

> **两个模型可能建立的是完全不同的向量空间。**

可以类比：

```text
Model A：
一张地图坐标系

Model B：
另一张完全不同的坐标系
```

你不能拿：

```text
A 地图的坐标
```

直接和：

```text
B 地图的坐标
```

比较距离。

因此实际工程里：

> **Indexing 和 Retrieval 通常应该使用同一套或明确兼容的 Embedding Model。**

更换 Embedding Model 时，往往需要：

> **重新 Embedding / Re-index 文档。**

这个工程认知比研究模型内部算法更重要。

---

# 十一、一个 Chunk 对应一个 Vector 吗？

在最经典、最简单的 RAG 里：

> **通常可以先这么理解。**

例如：

```text
Chunk 1：
账户创建规则……

↓ Embedding

Vector 1
```

```text
Chunk 2：
预算修改规则……

↓ Embedding

Vector 2
```

```text
Chunk 3：
素材审核规则……

↓ Embedding

Vector 3
```

于是 Vector Store 里：

```text
Chunk 1 + Vector 1 + Metadata
Chunk 2 + Vector 2 + Metadata
Chunk 3 + Vector 3 + Metadata
```

查询的时候：

```text
Query
↓
Query Vector
↓
和 Vector 1 / 2 / 3 ... 比较
```

然后找到最相近的 Chunk。

---

# 十二、为什么 Chunk 大小会影响 Embedding？

假设一个 Chunk 是：

```text
Bigo 预算修改规则：
restricted 账户不能修改预算。
```

主题非常集中。

它生成的 Vector 也更容易代表：

> “Bigo / 预算修改 / 账户限制”

但如果一个 Chunk 是：

```text
Bigo 预算规则……
Meta 素材审核……
公司年会安排……
Java HashMap……
办公室门禁……
```

这里什么都有。

最终一个 Vector 要代表：

> 这一整大段到底是什么意思？

语义就可能变得很混杂。

所以：

> **Chunking 和 Embedding 是强相关的。**

这也是为什么 RAG 不是：

```text
把整本书 Embedding 一下
↓
完事
```

文档怎么切，会直接影响向量表示和后面的 Retrieval。

---

# 十三、Embedding 是不是“压缩文本”？

某种意义上可以这样类比，但不要完全画等号。

例如：

```text
一段 500 字文本
↓
Embedding
↓
一个固定长度 Vector
```

你可以说：

> 它把一段文字的信息压缩成一个数学表示。

但是这个 Vector 不是：

> “原文的无损压缩包。”

你不能指望：

```text
Vector
↓
100% 还原原文
```

Embedding 的目标是：

> **保留对语义比较有用的信息。**

而不是：

> **保存原文所有字词。**

因此：

```text
Embedding
≠
加密
≠
压缩文件
≠
数据库序列化
```

它更接近：

> **语义表征。**

---

# 十四、Embedding Model 真的是“理解”文字吗？

这个问题不要过度哲学化。

工程上我们可以说：

> **Embedding Model 能学习到非常有用的语义关系。**

所以：

```text
iPhone
苹果手机
```

可以靠近。

```text
修改预算失败
budget mutation rejected
```

也可以靠近。

但不要直接把它拟人化成：

> “它像人一样真正理解了这句话。”

对于我们来说，最有用的判断是：

> **它生成的向量，能不能让相关文本靠近、不相关文本分开？**

也就是：

> **Retrieval 效果好不好。**

这比讨论“它到底有没有理解”更有工程价值。

---

# 十五、Embedding 和 Chat LLM 的能力区别

看几个任务。

## 任务 A

```text
把下面的话改得更专业。
```

需要：

> Chat LLM。

Embedding 不会帮你写文章。

---

## 任务 B

```text
给我从 10 万段知识里找出和这个问题最相近的内容。
```

Embedding 非常适合参与。

---

## 任务 C

```text
根据找到的 5 段资料，解释这个问题。
```

又回到：

> Chat LLM。

于是 RAG 的典型分工：

```text
Embedding Model
负责：
“哪些资料看起来语义相关？”

Chat LLM
负责：
“这些资料到底意味着什么，我该怎么回答？”
```

---

# 十六、Embedding Model 不一定是大语言模型

这一点也值得记住。

Embedding Model 也是神经网络模型，但：

> **它不一定是我们平时说的生成式大语言模型。**

它通常被专门训练成：

```text
Text
↓
Dense Vector
```

目标是让：

```text
相关文本
→ 更接近

不相关文本
→ 更远
```

所以：

```text
Embedding Model
≠
Chat LLM
```

虽然有些大模型系统也可以提供 Embedding 能力，或者共享相似技术基础。

在应用层，我们把它们当成两个服务就够了。

---

# 十七、Embedding 的数字到底每一位代表什么？

例如：

```text
[0.12, -0.84, 0.37, 0.51, ...]
```

你可能自然会问：

```text
0.12 = 手机？
-0.84 = 苹果？
0.37 = 科技产品？
```

通常不能这么解释。

这些维度不是人为设计出来：

```text
第 1 维 = 品牌
第 2 维 = 国家
第 3 维 = 情绪
```

它们是模型训练后形成的分布式表示。

所以：

> **单独看某一维通常没有直观的人类语义。**

真正有意义的是：

> **整个 Vector 作为一个整体，与其他 Vector 的相对关系。**

因此 Node 046 学 Vector 时我们关注：

```text
Dimension
Distance
Similarity
```

而不是：

> “第 739 维到底是什么意思？”

---

# 十八、Dimension 是什么？

这里先提前认识一个词。

`Dimension`：

> **维度。**

例如：

```text
[0.12, -0.84]
```

是：

```text
2 dimensions
二维向量
```

```text
[0.12, -0.84, 0.37]
```

是：

```text
3 dimensions
三维向量
```

实际 Embedding 可能是：

```text
几百维
上千维
甚至更多
```

例如概念上：

```text
Vector:
[v1, v2, v3, ... v1536]
```

就是 1536 维。

现在不用研究：

> “为什么一定要这么多维？”

先知道：

> **Embedding 的输出不是几个数字，而通常是一长串固定长度数字。**

---

# 十九、为什么一定要固定长度？

假设：

```text
"Java"
```

只有几个字符。

而：

```text
"为什么 Bigo 的账户处于 restricted 状态时不能修改 Campaign Budget？"
```

很长。

Embedding Model 最终仍可以把它们都映射成：

```text
同样维度的 Vector
```

比如概念上都是：

```text
1536 维
```

这样后面才能方便：

```text
Vector A
vs
Vector B
```

进行统一的相似度计算。

所以可以把 Embedding 看成：

> **把不同长度的文本，映射到同一个固定维度的语义空间。**

---

# 二十、Embedding 不是越大越好

这里先建立一个工程直觉。

向量维度越高，不等于：

> “一定越聪明。”

Embedding Model 的选择还要看：

- 检索质量
- 语言支持
- 中文能力
- 多语言能力
- 延迟
- 成本
- 向量维度
- 存储空间
- 模型版本
- Query / Document 模式支持

所以以后选择 Embedding Model，不是：

```text
dimensions 最大
=
最好
```

而是：

> **用真实业务数据评估 Retrieval 效果。**

这和我们 Node 018 学模型选择的思想是一样的。

---

# 二十一、一个完整 RAG 例子：从文档到 Query

假设知识库里有三段。

## Chunk A

```text
Bigo 账户处于 restricted 状态时，不允许修改 Campaign Budget。
```

Embedding：

```text
A
↓
Embedding Model
↓
Vector A
```

## Chunk B

```text
素材审核失败后，Campaign 会进入 FAILED 状态。
```

Embedding：

```text
B
↓
Embedding Model
↓
Vector B
```

## Chunk C

```text
Java HashMap 在平均情况下查询复杂度为 O(1)。
```

Embedding：

```text
C
↓
Embedding Model
↓
Vector C
```

用户问：

```text
为什么这个 Bigo 账号改不了预算？
```

Query：

```text
Query
↓
Embedding Model
↓
Query Vector
```

然后比较：

```text
Query Vector ↔ Vector A
很近

Query Vector ↔ Vector B
有一点关系

Query Vector ↔ Vector C
很远
```

所以 Retrieval：

```text
Top 1 = Chunk A
```

接着：

```text
Chunk A
↓
放入 Context
↓
Chat LLM
↓
回答
```

整个流程就是：

```text
Embedding
负责“把语义变成可比较的坐标”

Vector Search
负责“找近邻”

LLM
负责“理解资料并回答”
```

---

# 二十二、是不是所有 RAG 都必须用 Embedding？

不是。

RAG 最核心的是：

> **Retrieval + Generation。**

Retrieval 可以用：

```text
关键词搜索
BM25
SQL
Metadata Filter
Vector Search
Hybrid Search
Web Search
```

所以完全可以有：

```text
没有 Embedding 的 RAG
```

例如：

```text
用户问题
↓
Elasticsearch BM25
↓
找到文档
↓
LLM
```

这仍然属于 RAG。

但是：

> **Embedding + Vector Search 是现代语义 RAG 非常重要的一条路线。**

所以我们必须掌握。

---

# 二十三、关键词搜索和 Embedding Search 的差异

## 关键词搜索

用户：

```text
预算修改失败
```

文档：

```text
预算修改失败时……
```

字面匹配很好。

但如果文档写：

```text
Campaign Budget mutation is rejected
```

关键词可能就不好找。

---

## Embedding Search

关注：

> **语义是否相似。**

所以：

```text
预算修改失败
```

和：

```text
budget mutation rejected
```

可能依然接近。

这就是语义检索最大的吸引力。

但 Embedding Search 也不是万能的。

例如：

- 精确 ID
- 错误码
- 产品型号
- 特定字段名
- 人名
- 日期

有时候关键词检索反而更可靠。

所以真实系统经常使用：

> **Hybrid Search，混合检索。**

即：

```text
关键词检索
+
向量检索
```

后面路线会逐渐接触。

---

# 二十四、Embedding 可能失败吗？

当然会。

假设：

```text
User Query:
苹果公司的 Java 招聘要求是什么？
```

系统可能同时被：

```text
Apple
Java
招聘
```

等多个语义方向影响。

如果文档很复杂、Chunk 很差、领域词很特殊，Embedding 未必总能找到正确资料。

所以：

> **Embedding 不是“语义搜索绝对正确”的魔法。**

最终还是要用 Retrieval Evaluation 去验证。

例如：

```text
我准备 100 个真实问题
↓
看正确文档是否出现在 Top 5
```

这比：

> “感觉这个 Embedding Model 好像挺强。”

更有意义。

---

# 二十五、什么时候需要重新 Embedding？

几个典型情况。

## 1. 文档内容变了

```text
旧 Chunk
↓
内容修改
↓
需要重新 Embedding
```

因为 Vector 应该代表新内容。

---

## 2. Chunk 策略变了

原来：

```text
每 1000 字一个 Chunk
```

后来改成：

```text
每 300 字一个 Chunk
```

Chunk 已经完全不同。

需要重新 Embedding。

---

## 3. 更换 Embedding Model

```text
Model A
→
Model B
```

通常要重新生成所有 Document Vector。

---

## 4. Embedding 配置改变

某些模型可能还有不同模式或维度配置。

如果向量空间发生变化，也可能需要 Re-index。

所以你会发现：

> **Embedding 不是一次写完永远不用管。**

它属于知识索引生命周期的一部分。

---

# 二十六、Embedding 会不会把公司机密“变成数字后就安全了”？

不要这么理解。

Vector 虽然不等于原文，但：

> **Embedding 不是一种安全加密方案。**

你不能因为：

```text
文本
↓
Vector
```

就认为数据脱敏、安全问题消失了。

真实企业 RAG 仍然要考虑：

- 文档权限
- 租户隔离
- 数据传输
- Embedding Provider
- 数据是否出境
- Vector Store 权限
- 原文存储
- 日志泄露
- 删除与合规

所以：

> **Embedding 是表示技术，不是安全技术。**

---

# 二十七、作为 Java / Agent Engineer，我们到底要掌握到哪？

这一部分最重要。

## 必须掌握

你应该能够解释：

### 1. Embedding 是什么

```text
Text
↓
Embedding Model
↓
Vector
```

### 2. 为什么 RAG 需要它

因为我们需要：

> **进行语义相似检索。**

### 3. Document 和 Query 怎么进入同一个空间

```text
Document Chunk
↓
Embedding

Query
↓
Embedding
```

然后比较。

### 4. 为什么 Chunk 会影响 Embedding

因为一个 Vector 需要代表整个 Chunk 的语义。

### 5. 为什么换模型可能需要 Re-index

因为向量空间可能变了。

### 6. Embedding 和 Chat LLM 的区别

```text
Embedding Model：
Text → Vector

Chat LLM：
Context → Generated Text
```

### 7. 它在整个 RAG Pipeline 的位置

这个必须能画出来。

---

# 二十八、哪些东西现在可以当黑盒？

现在不要求掌握：

```text
Embedding Model 怎么训练
Contrastive Learning 数学细节
Transformer 内部每一层怎么生成表示
Attention 权重怎么算
Pooling 的所有算法
Loss Function
梯度下降
模型参数更新
GPU 训练流程
```

这些更偏：

> **ML / NLP / 模型工程。**

我们的目标是：

> **Agent / LLM Application Engineer。**

以后如果某个问题真的需要钻进去，再学。

现在没有必要。

---

# 二十九、一个非常适合你的“黑盒边界”

以后遇到 AI 组件，可以先问四个问题：

```text
1. 输入是什么？
2. 输出是什么？
3. 它解决什么问题？
4. 它和前后组件怎么连接？
```

例如 Embedding：

```text
输入：
文本

输出：
固定长度 Vector

解决：
把语义变成可比较的数学表示

前：
Chunk / Query

后：
Vector Store / Similarity Search
```

如果这些已经理解：

> **应用工程层面就已经掌握了它的核心。**

至于：

> “内部到底怎么训练出来？”

可以先黑盒。

这套判断以后学：

- Reranker
- OCR
- Speech Model
- Vision Model
- Agent Framework

都能复用。

---

# 三十、重新看一遍 RAG，Embedding 就不神秘了

## Indexing

```text
Document
↓
Parse
↓
Chunk
↓
Embedding Model
↓
Document Vector
↓
Vector Store
```

这里 Embedding 的作用：

> **把知识 Chunk 变成可检索的语义坐标。**

---

## Retrieval

```text
User Query
↓
Query Processing（可选）
↓
Embedding Model
↓
Query Vector
↓
Vector Search
↓
Relevant Chunks
```

这里 Embedding 的作用：

> **把用户问题变成同一个空间里的语义坐标。**

---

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

Embedding 到这里基本就完成任务了。

最终负责说人话的是 Chat LLM。

---

# 三十一、Node 045 只需要真正记住这 8 件事

1. **Embedding = 把文本转换成 Vector。**

2. 这个 Vector 的主要价值是：
   > **让语义关系可以通过数学方式比较。**

3. **Embedding Model 和 Chat LLM 不是一个职责。**

4. 最基础 RAG 可以直接：
   ```text
   整个 Query → Embedding
   ```
   不一定先让 LLM 总结。

5. 更复杂的系统可以：
   ```text
   Query Rewrite → Embedding
   ```
   这是 Query Processing，不是 Embedding 本身。

6. Document 和 Query 需要处在兼容的向量空间里，通常使用同一套 Embedding Model。

7. Embedding 是现代语义 RAG 的重要组件，但：
   > **RAG ≠ Embedding，也不是所有 RAG 都必须使用向量检索。**

8. 对 Agent Engineer：
   > **理解输入、输出、作用、边界、工程影响即可；模型训练算法先黑盒。**

---

# 三十二、下一节：Node 046 - Vector

到这里我们已经接受：

```text
Text
↓
Embedding
↓
[0.12, -0.84, 0.37, ...]
```

但新的问题马上出现：

> **这一串数字到底是什么？**

为什么叫：

```text
Vector
```

什么是：

```text
Dimension
Distance
Similarity
```

为什么我们能说：

> “两个 Vector 很近”？

下一节不会系统学线性代数。

只学 RAG 必须用到的那一点数学直觉。

---

# Node 045 一句话总结

> **Embedding Model 是 RAG 中负责把文本映射到语义向量空间的模型；它让文档和用户问题能够用数字方式比较“语义上有多接近”，而模型内部如何训练可以暂时作为黑盒。**
