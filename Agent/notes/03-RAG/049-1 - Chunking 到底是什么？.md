# 049-1 - Chunking 到底是什么？

> Node 049 · Phase 3：RAG
>
> 到这里，我们已经知道：
>
> ```text
> Document
> ↓
> Embedding
> ↓
> Vector
> ↓
> Vector Database
> ```
>
> 但这里其实少了一步非常关键的东西：
>
> ```text
> Document
> ↓
> Chunk
> ↓
> Embedding
> ↓
> Vector
> ```
>
> 这一节就专门讲：
>
> **Chunking 为什么是 RAG 里真正影响检索质量的核心步骤之一。**

---

# 一、Chunking 是什么？

\`Chunk\`：

> **块、片段。**

\`Chunking\`：

> **把一个大的文档切成多个较小知识片段的过程。**

例如一份 100 页 PDF：

```text
完整 PDF
↓
Chunk 1
Chunk 2
Chunk 3
Chunk 4
...
Chunk 200
```

每个 Chunk 再分别做：

```text
Chunk
↓
Embedding
↓
Vector
```

所以在经典向量 RAG 里，真正进入 Vector Database 的通常不是：

> **整本 PDF 一个 Vector**

而是：

> **一个 Chunk 对应一个 Vector。**

---

# 二、为什么不能整本 300 页 PDF 只做一次 Embedding？

假设一份文档包含：

```text
第 1 章：账户创建
第 2 章：Campaign 创建
第 3 章：预算修改
第 4 章：素材审核
第 5 章：报表
第 6 章：错误码
第 7 章：权限
...
```

如果整本 PDF 只生成一个 Vector：

```text
300 页 PDF
↓
Embedding
↓
一个 Vector
```

那么这个 Vector 到底代表什么？

它同时要代表：

```text
账户
Campaign
预算
素材
报表
错误码
权限
...
```

主题太多。

最后这个 Vector 的语义就会变得非常“平均”。

用户问：

```text
为什么预算修改失败？
```

整本 PDF 的 Vector 里虽然包含“预算”信息，

但它还混了大量：

```text
素材
报表
账户
权限
其他章节
```

所以 Query Vector 和整本 PDF 的 Vector 不一定特别接近。

这就是为什么：

> **大文档直接一个 Embedding，会导致语义过于混杂。**

---

# 三、Chunking 的核心目的

Chunking 不是为了：

> “把文件切小一点，看起来整齐。”

真正目的有两个。

## 目的 1：让每个 Vector 代表更聚焦的语义

例如：

```text
Chunk A：
账户 restricted 时不能修改预算。

Chunk B：
素材审核失败会进入 REJECTED。

Chunk C：
报表数据每小时同步一次。
```

每个 Chunk 主题很集中。

那么 Embedding 后：

```text
Vector A
更代表“预算修改失败”

Vector B
更代表“素材审核失败”

Vector C
更代表“报表同步”
```

这样 Query 更容易匹配到真正相关的 Chunk。

---

## 目的 2：只把真正相关的资料放进 Context

用户问：

```text
为什么账号改不了预算？
```

我们只需要：

```text
Chunk A
```

而不是把：

```text
整本 300 页 PDF
```

都塞进 Context。

所以 Chunking 同时影响：

- Retrieval 精度
- Context Noise
- Token 消耗
- LLM 阅读负担

---

# 四、Chunk 太大有什么问题？

假设一个 Chunk 是：

```text
账户创建规则
+
Campaign 创建规则
+
预算修改规则
+
素材审核规则
+
报表说明
+
错误码
```

它可能有 3000 Token。

问题来了。

## 问题 1：主题混杂

一个 Vector 要代表很多主题。

结果：

> **语义不够聚焦。**

---

## 问题 2：检索结果虽然命中，但带进大量无关内容

用户只问：

```text
预算修改
```

但返回 Chunk 里还有：

```text
素材
报表
错误码
账户
```

于是 Context Noise 增加。

---

## 问题 3：浪费 Token

本来只需要：

```text
300 Token
```

却塞了：

```text
3000 Token
```

进模型。

---

## 问题 4：Top-K 的实际价值下降

如果每个 Chunk 都很大：

```text
Top-K = 5
```

可能一下就把大量无关内容塞进 Context。

所以：

> **Chunk 太大，通常意味着检索粒度太粗。**

---

# 五、Chunk 太小又有什么问题？

现在反过来。

假设：

```text
完整句子：
账户处于 restricted 状态时，不允许修改 Campaign Budget。
```

被切成：

```text
Chunk A：
账户处于 restricted 状态时

Chunk B：
不允许修改 Campaign Budget
```

问题是：

Chunk A 没有说：

> restricted 会导致什么。

Chunk B 没说：

> 什么条件下不能修改预算。

这叫：

> **上下文被切断。**

---

再比如：

```text
错误码 BUDGET_UPDATE_DENIED 表示账户处于 restricted 状态，
需要先解除账户限制后再重试预算修改。
```

如果切成：

```text
Chunk 1：
错误码 BUDGET_UPDATE_DENIED

Chunk 2：
表示账户处于 restricted 状态

Chunk 3：
需要先解除账户限制

Chunk 4：
然后重试预算修改
```

每一块都太碎。

用户问：

```text
BUDGET_UPDATE_DENIED 怎么处理？
```

你真正需要的是：

> **错误码 + 原因 + 处理方法**

但这些被拆到了不同 Chunk。

所以：

> **Chunk 太小，容易破坏完整语义。**

---

# 六、Chunk Size 是什么？

\`Chunk Size\`：

> **每个 Chunk 的大小。**

这个“大小”可以按不同单位衡量：

- 字符数
- 单词数
- Token 数
- 句子数
- 段落数

LLM / RAG 场景里经常会看到：

```text
200 tokens
500 tokens
1000 tokens
```

所以：

```text
Chunk Size = 500 tokens
```

可以理解成：

> **每个 Chunk 大致控制在 500 Token 左右。**

注意：

> **Chunk Size 不是越大越好，也不是越小越好。**

它是一个需要根据数据和业务调节的参数。

---

# 七、Chunk Size 的本质是“检索粒度”

你可以把它想成摄像头缩放。

## Chunk 很大

像：

> **广角镜头。**

一次看到很多内容。

好处：

- 上下文完整

坏处：

- 主题容易混
- 不够精准

---

## Chunk 很小

像：

> **放大镜。**

一次只看很细的地方。

好处：

- 语义更聚焦

坏处：

- 容易丢上下文

所以 Chunk Size 本质是在权衡：

```text
语义完整性
vs
检索精确度
```

---

# 八、一个非常重要的直觉：Chunk 是“检索单位”

你后面一定要记住这句话：

> **Chunk 是 Retrieval 的基本单位之一。**

用户问问题时：

```text
Query
↓
Embedding
↓
Query Vector
↓
Vector Search
↓
返回 Chunk
```

所以你怎么切 Chunk，

其实就是在决定：

> **RAG 最小能检索到什么粒度的知识。**

如果切块策略不合理，

后面：

```text
Embedding
Vector DB
Cosine Similarity
Top-K
```

再强也救不了。

---

# 九、为什么 Chunking 会直接影响 Embedding？

假设有两个 Chunk。

## Chunk A

```text
账户处于 restricted 状态时不能修改预算。
```

主题非常集中：

> 账户限制 + 预算修改。

Embedding Model 很容易生成一个相对聚焦的语义表示。

---

## Chunk B

```text
账户处于 restricted 状态时不能修改预算。
素材审核失败后 Campaign 会进入 REJECTED。
报表每小时同步。
公司年会在 12 月举行。
HashMap 使用哈希表实现。
```

这里主题极度混乱。

Embedding Model 最终只能生成：

> **这一整段文字的综合语义表示。**

于是 Query：

```text
为什么账号不能修改预算？
```

和这个 Vector 的相似度可能就被其他主题“稀释”。

所以：

> **Chunking 决定了 Embedding 到底在表示什么。**

---

# 十、Overlap 是什么？

\`Overlap\`：

> **重叠。**

假设 Chunk Size 是：

```text
500 Token
```

如果完全不重叠：

```text
Chunk 1:
Token 1 ~ 500

Chunk 2:
Token 501 ~ 1000
```

问题是：

如果一句重要内容刚好跨边界：

```text
Token 480 ~ 530
```

它会被劈开。

所以可以引入 Overlap。

例如：

```text
Chunk Size = 500
Overlap = 100
```

那么：

```text
Chunk 1:
1 ~ 500

Chunk 2:
401 ~ 900

Chunk 3:
801 ~ 1300
```

你会发现：

```text
401 ~ 500
```

同时存在于 Chunk 1 和 Chunk 2。

这就是：

> **Chunk Overlap。**

---

# 十一、为什么 Overlap 有用？

假设原文：

```text
账户处于 restricted 状态时，
Campaign Budget 不允许修改。
```

恰好切块边界落在中间。

没有 Overlap：

```text
Chunk A：
账户处于 restricted 状态时

Chunk B：
Campaign Budget 不允许修改
```

语义断了。

有 Overlap 后可能变成：

```text
Chunk A：
……
账户处于 restricted 状态时，
Campaign Budget 不允许修改

Chunk B：
账户处于 restricted 状态时，
Campaign Budget 不允许修改。
之后需要检查……
```

于是：

> **完整知识至少会出现在一个 Chunk 中。**

所以 Overlap 的主要价值之一：

> **缓解机械切块带来的边界断裂。**

---

# 十二、Overlap 是不是越大越好？

不是。

如果：

```text
Chunk Size = 500
Overlap = 450
```

那么每个 Chunk 几乎都重复。

结果：

- Vector 数量暴增
- 存储成本增加
- Embedding 成本增加
- 检索结果容易高度重复
- Top-K 可能全是同一段内容

例如：

```text
Top 1：几乎同一段
Top 2：几乎同一段
Top 3：几乎同一段
Top 4：几乎同一段
```

这样反而浪费 Context。

所以：

> **Overlap 是为了保护边界，不是为了无限复制上下文。**

---

# 十三、最简单的 Chunking：Fixed Size Chunking

最简单的方法：

> **固定长度切块。**

例如：

```text
每 500 Token 切一次
```

优点：

- 简单
- 稳定
- 容易实现
- 性能可控

缺点：

> **不理解文档结构。**

可能会把：

- 一句话
- 一个段落
- 一个表格
- 一个代码块

从中间硬切开。

所以它非常适合作为：

> **Baseline，基线方案。**

---

# 十四、按段落 / 标题切块

更自然的方式：

```text
# Budget

## Update Rule

账户处于 restricted 状态时……
……

## Error Code

BUDGET_UPDATE_DENIED……
```

可以按：

- 标题
- 小标题
- 段落
- 列表
- Markdown Section

来切。

例如：

```text
Chunk 1：
Budget / Update Rule

Chunk 2：
Budget / Error Code
```

优点：

> **更符合原文语义结构。**

但问题是：

有的章节可能：

```text
只有 50 Token
```

有的章节：

```text
5000 Token
```

所以实际常见做法不是纯粹：

> “一个标题一个 Chunk。”

而是：

> **先尊重结构，再控制最大 Chunk Size。**

---

# 十五、Semantic Chunking 是什么？

\`Semantic\`：

> **语义的。**

所以：

> **Semantic Chunking = 根据内容语义变化来决定在哪里切块。**

例如文章：

```text
前 5 段：
都在讲预算修改

接下来 4 段：
开始讲素材审核

再后面：
开始讲报表
```

Semantic Chunking 希望切成：

```text
Chunk A：
预算修改相关内容

Chunk B：
素材审核相关内容

Chunk C：
报表相关内容
```

而不是：

```text
每 500 Token 无脑一刀
```

它的目标是：

> **让每个 Chunk 尽量保持一个相对完整、统一的语义主题。**

---

# 十六、Semantic Chunking 是不是必须用 LLM？

不一定。

可以使用：

- Embedding 相似度变化
- 句子之间的语义距离
- 规则
- 文档结构
- NLP 方法
- LLM

所以：

> **Semantic Chunking 是一种思想，不等于“必须让 Chat LLM 切块”。**

实际系统也可能组合：

```text
标题结构
+
Token 限制
+
语义边界
```

---

# 十七、Chunking 最重要的目标不是“均匀”

很多人容易追求：

```text
每个 Chunk 都必须 500 Token
```

其实不一定。

更重要的是：

> **每个 Chunk 是否包含一个足够完整、可独立检索的知识单元。**

例如：

```text
错误码：
BUDGET_UPDATE_DENIED

原因：
账户处于 restricted 状态

处理：
解除限制后重试
```

这三部分最好放在一起。

即使它只有：

```text
180 Token
```

也可能比硬凑到：

```text
500 Token
```

更好。

所以：

> **Chunk Size 是约束，不应该压过语义完整性。**

---

# 十八、一个“坏 Chunk”和“好 Chunk”的区别

## 坏 Chunk

```text
……因此该接口需要管理员权限。

3.2 Budget Update

当账户处于 restricted
```

问题：

- 上半段是上一个章节
- 下半段只切到一句话一半
- 主题混杂
- 知识不完整

---

## 好 Chunk

```text
标题：Budget Update

当账户处于 restricted 状态时，
不允许修改 Campaign Budget。

如果返回 BUDGET_UPDATE_DENIED，
应先检查账户限制状态。
```

这个 Chunk：

- 主题明确
- 上下文完整
- 问题 / 原因 / 错误码相关
- 可以独立回答用户问题

这才是理想目标。

---

# 十九、Chunk 太大和太小可以怎么快速判断？

你可以用一个非常实用的问题：

> **“如果这个 Chunk 单独被检索出来，它够不够独立理解？”**

如果：

> 看不懂，缺前文。

可能太小。

再问：

> **“这个 Chunk 里面是不是同时包含很多完全不同的主题？”**

如果：

> 是。

可能太大。

这两个问题比死背：

```text
500 Token 最佳
```

更有用。

---

# 二十、不同文档的 Chunking 策略可能完全不同

这也是工程上很重要的认知。

## 普通技术文档

适合：

- 标题
- 段落
- Token 限制

---

## API 文档

可能希望：

```text
一个 API Endpoint
+
参数
+
返回值
+
错误码
```

尽量形成一个完整单位。

---

## Java 代码

可能希望：

- class
- method
- function
- 注释 + 方法体

而不是每 500 Token 从方法中间切开。

---

## 法律 / 合同

可能希望按：

- 条
- 款
- 项
- 章节

切。

所以：

> **Chunking 是高度依赖数据类型的。**

不存在一个放之四海而皆准的切块方案。

---

# 二十一、拿广告 API 文档举例

假设原文：

```text
# Campaign Budget

## Update Budget

PUT /campaign/{id}/budget

当账户处于 restricted 状态时禁止修改预算。

请求参数：
campaignId
dailyBudget

错误码：
BUDGET_UPDATE_DENIED
ACCOUNT_RESTRICTED
```

一个不错的 Chunk 可以是：

```text
Title:
Campaign Budget / Update Budget

API:
PUT /campaign/{id}/budget

Rule:
当账户处于 restricted 状态时禁止修改预算。

Parameters:
campaignId
dailyBudget

Errors:
BUDGET_UPDATE_DENIED
ACCOUNT_RESTRICTED
```

这样用户问：

```text
Bigo 修改预算为什么报 ACCOUNT_RESTRICTED？
```

这个 Chunk 很容易被命中，而且信息够完整。

---

# 二十二、Chunking 和 Metadata 是两回事

不要混。

## Chunking

决定：

> **正文怎么切。**

## Metadata

描述：

> **这个 Chunk 是谁、来自哪、属于什么。**

例如：

```json
{
  "text": "restricted 状态下禁止修改预算",
  "metadata": {
    "platform": "BIGO",
    "document": "campaign-api.md",
    "section": "Budget",
    "version": "v3"
  }
}
```

其中：

```text
text
= Chunk 内容

metadata
= Chunk 的附加描述
```

下一阶段 Node 051 会详细讲 Metadata。

---

# 二十三、Chunking 和 Top-K 也互相影响

假设：

```text
Chunk 很小
```

那么一个问题可能需要：

```text
5~10 个 Chunk
```

才能拼出完整答案。

于是：

> Top-K 可能需要更大。

而如果：

```text
Chunk 很大
```

可能：

```text
Top-K = 3
```

就已经带进大量内容。

所以：

> **Chunk Size 和 Top-K 不是彼此独立的参数。**

它们共同决定：

> 最终进入 Context 的信息量。

---

# 二十四、Chunking 和 Context Window 也有关

假设：

```text
Chunk Size = 1000 Token
Top-K = 10
```

仅 Retrieval Context 就可能：

```text
10000 Token
```

还没算：

- System Prompt
- Chat History
- User Query
- Tool Result
- 输出预算

所以：

> **Chunking 最终也会影响 Context Budget。**

这和我们 Node 019 的 Context Engineering 完全接上了。

---

# 二十五、Chunking 不是一次设计完永远不变

真实 RAG 项目中经常会出现：

```text
第一版：
500 Token + 50 Overlap

↓ Evaluation

发现错误码问题检索不好

↓ 调整

按 API Section 切
+
300~600 Token

↓ Evaluation

效果改善
```

所以 Chunking 应该被看成：

> **需要通过真实问题不断调优的 Retrieval 参数。**

这就是为什么下一节 Node 050 会做：

```text
200 Token
500 Token
1000 Token
```

对比实验。

---

# 二十六、那到底多少 Token 最好？

没有统一答案。

不要记：

```text
500 Token = 标准答案
```

因为它受很多因素影响：

- 文档类型
- 用户问题粒度
- Embedding Model
- Top-K
- Context Window
- 业务领域
- 语言
- 文档结构

所以正确思路是：

> **先选一个合理 baseline，再用真实问题 Evaluation。**

例如：

```text
Baseline:
500 Token
Overlap 50

↓

准备固定问题集

↓

看：
正确 Chunk 是否进入 Top-K
```

然后再调整。

---

# 二十七、Chunk Size 实验到底在观察什么？

下一节 Node 050 不是为了：

> “看三个数字哪个好玩。”

而是为了实际观察：

```text
200 Token
500 Token
1000 Token
```

会怎样影响：

## 1. Retrieval Precision

搜出来的 Chunk 是否更精准？

## 2. Context Completeness

搜出来的 Chunk 是否包含完整答案？

## 3. Duplicate / Noise

是不是带来太多重复和无关内容？

## 4. Token Cost

最终 Context 有多大？

所以 Node 050 会让你真正看到：

> **Chunking 不是理论参数，而是能直接改变检索结果。**

---

# 二十八、Chunking 是不是可以完全自动化？

可以自动执行，

但：

> **策略不能完全不思考。**

比如程序可以自动：

```text
每 500 Token 切一块
```

但你仍要决定：

- 为什么是 500？
- 是否 Overlap？
- 是否尊重段落？
- 是否保留标题？
- 表格怎么办？
- 代码块怎么办？
- API Endpoint 是否拆开？
- 多语言文档怎么办？

所以：

> **Chunking 可以自动运行，但 Chunking Strategy 是工程设计。**

---

# 二十九、什么时候固定大小就够用了？

如果：

- 文档结构简单
- 内容主题均匀
- 数据量不大
- 项目还在 MVP
- 先做 baseline

那么：

```text
Fixed Size
+
少量 Overlap
```

完全合理。

不要一开始就：

> “必须 Semantic Chunking + LLM + 复杂 NLP。”

先做简单 baseline，

然后：

> **Evaluation 发现问题，再升级。**

---

# 三十、什么时候要考虑 Semantic Chunking？

例如：

- 文档章节长度差异特别大
- 固定切块经常把语义切断
- 一个文档里主题切换明显
- Retrieval 经常搜到混杂 Chunk
- 业务对检索质量要求较高

这时候可以考虑：

> **Semantic Chunking。**

但它通常：

- 更复杂
- 更慢
- 可能增加成本

所以依然不是：

> 越高级越好。

---

# 三十一、Agent Engineer 必须掌握到什么程度？

这一节不适合当黑盒。

## 必须掌握

### 1. Chunking 是什么

> 把大文档拆成可检索的小知识单元。

### 2. 为什么必须切

> 一个 Vector 不应该同时代表太多无关主题。

### 3. Chunk 太大有什么问题

- 主题混杂
- 检索不精准
- Context Noise
- Token 浪费

### 4. Chunk 太小有什么问题

- 语义断裂
- 缺上下文
- 需要更多 Top-K
- 答案证据分散

### 5. Chunk Size 是什么

> 每个 Chunk 大致多大。

### 6. Overlap 是什么

> 相邻 Chunk 之间保留一部分重复内容，用于保护边界语义。

### 7. Semantic Chunking 是什么

> 按语义边界而不是纯固定长度切块。

### 8. Chunking 要靠 Evaluation 调优

> 没有万能参数。

---

# 三十二、哪些东西可以暂时黑盒？

现在没必要深入：

- Semantic Chunking 的聚类算法
- Change Point Detection
- NLP 句法分析算法
- 高级文档版面模型
- PDF Layout Detection 底层模型
- 复杂 Recursive Splitter 实现

真正项目需要时再学。

当前重点依然是：

> **知道为什么切、怎么切、怎么判断切得好不好。**

---

# 三十三、现在重新看 RAG Indexing

整个流程：

```text
Document
↓
Parse
↓
Cleaning
↓
Chunking
↓
Chunks
↓
Embedding
↓
Vectors
↓
Vector Store
```

Chunking 在中间的作用：

> **决定“Embedding 到底在表示什么知识单位”。**

这个位置非常关键。

如果这里切错：

```text
后面的 Embedding 再强
↓
Vector Database 再快
↓
Similarity 再准
```

也可能只是：

> **非常准确地搜到一个切坏的 Chunk。**

---

# 三十四、最后用一句最直觉的话理解 Chunking

你可以把一份大文档想成一本百科全书。

RAG 不希望：

> 用户每问一个问题，就把整本百科全书抱给模型。

而是希望：

> 先把百科全书拆成很多“相对完整的小知识卡片”。

用户问：

```text
为什么 Bigo 账户改不了预算？
```

系统只拿出：

> **“Bigo 预算修改规则”那几张卡片。**

所以：

> **Chunking 的本质，是设计这张“知识卡片”应该有多大、哪里开始、哪里结束。**

这就是为什么它会直接决定 RAG 是否好用。

---

# Node 049 一句话总结

> **Chunking 是把大文档切成可独立检索的知识单元；切得太大语义会混，切得太小上下文会断，真正好的策略是在“语义完整性”和“检索精确度”之间找到平衡，并通过真实 Retrieval Evaluation 调优。**

---

# 下一节：Node 050 - Chunk Size 实验

下一节不再只讲概念。

我们会直接比较：

```text
200 Token
500 Token
1000 Token
```

看同一份知识在不同 Chunk Size 下：

- 会生成多少 Chunk
- 检索结果有什么变化
- 哪些更精准
- 哪些上下文更完整
- 哪些更容易产生噪声

这一节会第一次真正把：

> **Chunking Strategy → Retrieval Quality**

通过实验连起来。
