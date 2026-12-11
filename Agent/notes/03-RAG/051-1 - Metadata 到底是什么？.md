# 051-1 - Metadata 到底是什么？

> Node 051 · Phase 3：RAG
>
> 前面我们已经知道，一个 Chunk 通常不只是：
>
> ```text
> text
> embedding
> ```
>
> 真正的企业 RAG 往往还会给每个 Chunk 带上一组附加信息：
>
> ```text
> Metadata
> ```
>
> 这一节就专门讲：
>
> **Metadata 到底是什么，为什么它不是“可有可无的备注”，而是检索、权限、版本、引用和数据更新的重要基础。**

---

# 一、Metadata 这个词是什么意思？

\`Metadata\`

中文通常翻译成：

> **元数据。**

最简单理解：

> **描述“这条数据是什么、来自哪、属于谁、什么时候产生”的数据。**

例如正文：

```text
账户处于 restricted 状态时，不允许修改 Campaign Budget。
```

这是：

> **知识内容本身。**

而：

```json
{
  "documentId": "bigo-api-guide-v3",
  "title": "BIGO Campaign API",
  "section": "Budget",
  "platform": "BIGO",
  "version": "v3",
  "tenantId": "common",
  "updatedAt": "2026-12-01"
}
```

这些就是：

> **Metadata。**

所以：

```text
Chunk Text
= 知识本体

Metadata
= 描述这个知识的信息
```

---

# 二、为什么不能只存 text + vector？

假设知识库里只有：

```json
{
  "text": "账户处于 restricted 状态时不能修改预算",
  "vector": [0.12, -0.84, 0.37]
}
```

搜索当然还能做。

但是搜出来以后你会马上遇到一堆问题：

```text
这段话来自哪个文档？
是哪一版？
属于 BIGO 还是 Meta？
什么时候更新的？
是谁上传的？
哪个租户可以看？
要引用哪个 URL？
文档删除时怎么找到它对应的所有 Chunk？
```

如果这些信息完全没存，

后面很多工程能力就做不起来。

所以 Metadata 的作用不是：

> “让数据看起来更丰富。”

而是：

> **让 Chunk 可以被管理、过滤、追踪和约束。**

---

# 三、可以把 Metadata 理解成 Chunk 的“身份证”

一条 Chunk：

```text
账户处于 restricted 状态时不能修改预算
```

如果只有正文，

它像一个：

> **没有身份证的人。**

你知道他说了什么，

但不知道他是谁。

加上 Metadata：

```json
{
  "documentId": "doc-123",
  "chunkId": "chunk-123-07",
  "title": "BIGO Campaign API",
  "section": "Budget Update",
  "platform": "BIGO",
  "version": "v3",
  "tenantId": "common",
  "sourceUrl": "https://internal/docs/bigo",
  "updatedAt": "2026-12-01"
}
```

现在这条知识就“有身份了”。

所以你可以把它记成：

> **Metadata = Chunk 的身份证 + 标签 + 管理信息。**

---

# 四、最常见的 Metadata 字段有哪些？

不同系统会不同，但常见字段可以分几类。

## 1. 来源类

```text
documentId
source
sourceUrl
fileName
page
section
title
```

回答：

> **“这段知识从哪来的？”**

---

## 2. 业务分类类

```text
platform
department
category
product
region
language
```

回答：

> **“这条知识属于什么业务范围？”**

---

## 3. 版本和时间类

```text
version
createdAt
updatedAt
effectiveAt
expiredAt
```

回答：

> **“这条知识是哪一版、什么时候有效？”**

---

## 4. 权限与租户类

```text
tenantId
departmentId
ownerId
visibility
accessLevel
```

回答：

> **“谁能看？”**

---

## 5. Chunk 自身标识类

```text
chunkId
documentId
chunkIndex
parentId
```

回答：

> **“这是哪份文档里的第几块？”**

---

# 五、Metadata 最重要的第一个用途：Filter

假设你的知识库里有：

```text
BIGO 文档
Meta 文档
Google Ads 文档
Moloco 文档
```

用户问：

```text
BIGO 的预算限制是什么？
```

只做 Vector Search：

```text
Query Vector
↓
全库搜索
```

可能返回：

```text
BIGO Budget
Meta Budget
Google Ads Budget
```

因为它们语义真的很像。

但如果有：

```json
{
  "platform": "BIGO"
}
```

就可以先限制：

```text
platform = BIGO
```

再做 Vector Search。

这就是：

> **Metadata Filter。**

下一节 Node 052 会专门讲。

---

# 六、Metadata 最重要的第二个用途：权限

这在企业 RAG 里非常重要。

假设：

```text
tenant A 的内部知识
tenant B 的内部知识
```

都放在同一个 Vector Database。

如果不做 Metadata：

> 用户 A 的 Query 可能搜到用户 B 的文档。

这不是“检索效果不好”。

而是：

> **严重的数据泄露。**

所以常见做法是每条 Chunk 带：

```json
{
  "tenantId": "tenant-A"
}
```

查询时强制：

```text
tenantId = 当前登录用户的 tenantId
```

再做搜索。

注意：

> **tenantId 不能让 LLM 自己决定。**

应该由：

> **可信 Application Context**

提供。

这一点和我们前面 Tool Permission 的思想完全一样。

---

# 七、Metadata 最重要的第三个用途：Version

假设旧规则：

```text
v2：
最低预算 10 美元
```

新规则：

```text
v3：
最低预算 20 美元
```

如果两版 Chunk 都在库里，

而没有：

```text
version
effectiveAt
status
```

系统可能同时搜出来。

于是 LLM 看到：

```text
10 美元
20 美元
```

就会冲突。

所以可以给 Chunk 带：

```json
{
  "version": "v3",
  "status": "ACTIVE"
}
```

查询时：

```text
status = ACTIVE
```

或者：

```text
version = latest
```

这样旧知识就不会乱入。

---

# 八、Metadata 最重要的第四个用途：Source Citation

以后 RAG 回答最好能说：

```text
根据 BIGO Campaign API v3 / Budget Update：
账户 restricted 时不能修改预算。
```

这个引用从哪来？

不是 LLM 凭空猜的。

而是 Retrieval Result 里已经带了：

```json
{
  "title": "BIGO Campaign API",
  "section": "Budget Update",
  "version": "v3",
  "sourceUrl": "..."
}
```

于是回答层就可以构造 Citation。

所以：

> **Source Citation 的基础，往往就是 Metadata。**

Node 059 会专门讲。

---

# 九、Metadata 最重要的第五个用途：数据更新和删除

假设文档：

```text
documentId = doc-123
```

被切成：

```text
chunk-1
chunk-2
chunk-3
...
chunk-20
```

后来原文更新了。

你需要删除旧 Chunk。

如果每条 Chunk 都有：

```json
{
  "documentId": "doc-123"
}
```

就可以：

```text
DELETE WHERE documentId = doc-123
```

然后重新 Index。

如果没有 documentId，

你甚至不知道：

> **哪些 Vector 属于这份旧文档。**

所以 Metadata 还承担：

> **知识生命周期管理。**

---

# 十、Metadata 和 Embedding 是两回事

这一点不要混。

例如：

```json
{
  "text": "BIGO restricted 账户不能修改预算",
  "metadata": {
    "platform": "BIGO"
  }
}
```

正常情况下：

```text
text
↓
Embedding
↓
Vector
```

而：

```text
platform = BIGO
```

不一定会被 Embedding 进去。

它更多用于：

> **结构化 Filter。**

所以：

```text
Embedding
= 语义表示

Metadata
= 结构化描述 / 过滤条件
```

它们解决的是不同问题。

---

# 十一、那 Metadata 要不要拼进 Embedding 文本？

有时候会。

例如原始 Chunk：

```text
账户 restricted 时不能修改预算。
```

如果这个 Chunk 本身没有写：

```text
BIGO
```

但 Metadata 里有：

```text
platform = BIGO
```

一种做法是只 Embedding 正文。

另一种做法是构造：

```text
Title: BIGO Campaign API
Section: Budget Update
Content: 账户 restricted 时不能修改预算。
```

再做 Embedding。

这样标题和章节语义也会进入 Vector。

这叫：

> **把部分 Metadata / Context 注入 Embedding Text。**

但注意：

> **不是所有 Metadata 都应该塞进 Embedding。**

例如：

```text
tenantId
databaseId
内部主键
createdBy
```

这些通常更适合作为 Filter / 管理字段。

---

# 十二、哪些 Metadata 适合参与语义表示？

一般更可能有价值的是：

```text
title
section
category
platform
product
document heading
```

因为它们本身带语义。

例如：

```text
Title: BIGO Campaign API
Section: Budget Update
```

可以帮助 Embedding 更明确这段内容属于：

> BIGO + Campaign + Budget。

---

# 十三、哪些 Metadata 通常不应该靠 Embedding 解决？

例如：

```text
tenantId = 123
departmentId = 8
visibility = PRIVATE
version = ACTIVE
```

这些应该更偏：

> **精确 Filter。**

因为你不希望：

```text
tenant A 和 tenant B
```

因为“语义相似”而混在一起。

权限字段应该：

> **硬过滤。**

不是：

> “大概相似就行。”

---

# 十四、Metadata 和 SQL 的思维非常像

你可以把它理解成：

> **Vector Search + WHERE 条件。**

例如：

```text
Vector Similarity Search
+
WHERE platform = 'BIGO'
+
WHERE tenant_id = 'tenant-A'
+
WHERE status = 'ACTIVE'
```

概念上：

```text
先过滤业务范围
↓
再在合法候选里做语义搜索
```

这就把：

> **传统后端数据库思维**

和：

> **RAG 向量检索**

连接起来了。

---

# 十五、为什么 Metadata Filter 有时应该在 Vector Search 之前？

假设：

```text
全库 100 万 Chunk
```

但当前用户：

```text
tenantId = A
```

只有：

```text
2 万 Chunk
```

如果先过滤：

```text
tenantId = A
```

再搜，

不仅：

> **更安全**

还可能：

> **候选范围更小、更精准。**

所以 Metadata Filter 同时可能影响：

- 安全
- 检索质量
- 性能

---

# 十六、Pre-filter 和 Post-filter 是什么？

先提前认识两个词。

## Pre-filter

```text
先根据 Metadata 筛选
↓
再做 Vector Search
```

例如：

```text
tenantId = 123
platform = BIGO
↓
Vector Search
```

---

## Post-filter

```text
先做 Vector Search
↓
再根据 Metadata 去掉不符合的结果
```

两种实现都有可能。

但对：

```text
权限
租户
安全边界
```

这类场景，

工程上通常不能只靠：

> **“搜完以后再看看要不要删。”**

具体数据库怎么实现要看产品，

但逻辑上要保证：

> **不允许跨权限边界的数据进入可见结果。**

Node 052 会继续讲这个安全意义。

---

# 十七、Metadata 不是越多越好

你可能会想：

> “那我把所有字段都存进去，不就完了？”

也不一定。

Metadata 太多可能带来：

- Schema 复杂
- 写入成本
- Filter 设计混乱
- 字段语义不统一
- 版本迁移困难
- 不必要的敏感信息暴露

所以应该问：

> **这个字段以后是否真的用于过滤、追踪、权限、版本、引用或运维？**

如果完全没用途，

就不要为了“看起来完整”乱塞。

---

# 十八、Metadata 字段必须稳定

例如同一个概念：

第一批数据：

```json
{
  "platform": "BIGO"
}
```

第二批数据：

```json
{
  "channel": "bigo"
}
```

第三批：

```json
{
  "media": "BigoAds"
}
```

虽然人看起来都懂，

程序 Filter 会很痛苦。

所以 Metadata 也需要：

> **Schema Design。**

例如统一：

```json
{
  "platform": "BIGO"
}
```

固定枚举。

这和普通后端设计 DTO / DB Schema 非常像。

---

# 十九、Metadata 的值也要规范化

例如时间：

不要一会儿：

```text
2026/12/01
```

一会儿：

```text
Dec 1
```

一会儿：

```text
1764547200
```

除非系统明确约定。

平台：

不要：

```text
Bigo
BIGO
bigo_ads
bigo
```

混着来。

否则 Filter：

```text
platform = BIGO
```

可能漏数据。

所以：

> **Metadata 是结构化数据，就应该按结构化数据的标准治理。**

---

# 二十、一个企业 RAG Chunk 可以长什么样？

例如：

```json
{
  "chunkId": "chunk-00931",
  "documentId": "bigo-campaign-api-v3",
  "text": "账户处于 restricted 状态时不允许修改 Campaign Budget。",
  "embedding": [0.12, -0.84, 0.37],
  "metadata": {
    "title": "BIGO Campaign API",
    "section": "Budget Update",
    "platform": "BIGO",
    "version": "v3",
    "status": "ACTIVE",
    "tenantId": "common",
    "language": "zh-CN",
    "sourceUrl": "https://internal.example/docs/bigo",
    "updatedAt": "2026-12-01T09:00:00+08:00"
  }
}
```

这时候这条 Chunk 已经不仅：

> 能被搜到。

还能够：

- 被过滤
- 被授权
- 被引用
- 被更新
- 被删除
- 被追踪

这就是 Metadata 的价值。

---

# 二十一、Metadata 和 Chunking 的关系

一份文档：

```text
documentId = doc-123
```

被切成：

```text
Chunk 1
Chunk 2
Chunk 3
```

三个 Chunk 通常会继承一些相同 Metadata：

```text
documentId
title
platform
version
tenantId
```

同时每个 Chunk 可能有自己的：

```text
chunkId
chunkIndex
section
page
```

所以：

> **Document Metadata 会下沉到 Chunk Metadata。**

这也是 Indexing Pipeline 的重要工作之一。

---

# 二十二、Metadata 和 Parent Document 有什么关系？

以后可能看到：

```text
Parent Document
Child Chunk
```

例如：

```text
Document:
BIGO Campaign API
```

下面：

```text
Chunk 1
Chunk 2
Chunk 3
```

每个 Chunk 都带：

```text
documentId = bigo-campaign-api
```

于是你可以：

> **从 Chunk 追溯回 Parent Document。**

后面做：

- Source Citation
- 文档更新
- 删除
- Expand Context

都会很方便。

---

# 二十三、Metadata 能不能代替 Vector Search？

不能。

假设你知道：

```text
platform = BIGO
```

但用户问：

```text
为什么账户不能改预算？
```

Metadata 只能帮你缩小到：

> **BIGO 文档。**

但真正要判断：

```text
Budget Rule
Account Restriction
Creative Review
Report
```

谁和 Query 最相关，

还是需要：

> **Retrieval / Vector Search / Keyword Search。**

所以：

```text
Metadata Filter
≠
Semantic Search
```

它们是组合关系。

---

# 二十四、反过来 Vector Search 能不能代替 Metadata？

也不能。

例如：

```text
tenantId = A
```

这是严格权限条件。

你不能说：

> “让 Embedding 自己理解这是 A 租户。”

这是完全错误的。

再比如：

```text
version = v3
```

你通常也不应该只靠语义相似度猜：

> 哪个是最新版。

所以：

```text
Vector Search
= 模糊语义相关性

Metadata
= 精确结构化约束
```

二者刚好互补。

---

# 二十五、一个非常重要的安全原则

假设用户属于：

```text
tenantId = 123
```

用户问题：

```text
公司的薪资制度是什么？
```

LLM 可能生成：

```text
search all company docs
```

但真正执行 Retrieval 时，

Application 必须强制：

```text
tenantId = 123
```

而不是让 LLM 参数里传：

```json
{
  "tenantId": "123"
}
```

然后无条件相信。

因为 LLM 参数：

> **不是可信身份来源。**

这个原则和 Tool Calling 权限完全一致：

> **身份 / 权限来自可信 Application Context，不来自模型。**

---

# 二十六、Metadata 还能帮助 Debug

假设用户说：

> “为什么 RAG 老给我旧答案？”

你查看 Retrieval Result：

```json
{
  "score": 0.94,
  "documentId": "bigo-v2",
  "version": "v2",
  "updatedAt": "2026-08-01"
}
```

你马上发现：

> **搜到了旧版本。**

如果没有 Metadata，

你只能看到：

```text
最低预算 10 美元
```

却不知道：

> 这条知识是哪来的。

所以 Metadata 还是：

> **RAG Debug 的重要可观测信息。**

---

# 二十七、Retrieval Result 最好不要只返回 text

一个更工程化的结果：

```json
{
  "chunkId": "chunk-123",
  "text": "...",
  "score": 0.91,
  "metadata": {
    "documentId": "doc-7",
    "title": "BIGO Campaign API",
    "section": "Budget",
    "version": "v3"
  }
}
```

这样后续：

```text
Context Builder
Citation
Logging
Evaluation
Debug
```

都有信息可用。

---

# 二十八、Metadata 设计的一个实用原则

可以问：

> **以后我会不会需要用这个字段回答以下问题？**

```text
这条知识来自哪？
属于谁？
属于什么业务？
是哪一版？
什么时候更新？
谁能看？
怎么删除？
怎么引用？
```

如果答案是：

> 会。

那它很可能值得进入 Metadata。

---

# 二十九、Agent Engineer 对 Metadata 要掌握到什么程度？

这一节属于：

> **必须掌握的应用工程知识。**

需要会：

1. 分清 text / embedding / metadata
2. 设计基本 Metadata Schema
3. 知道哪些字段用于 Filter
4. 知道哪些字段用于权限
5. 知道版本和时间为什么重要
6. 知道 documentId 为什么影响更新 / 删除
7. 知道 source / title / section 为什么影响 Citation
8. 知道 Metadata 不是语义搜索的替代品
9. 知道身份字段不能由 LLM 决定

---

# 三十、哪些东西暂时可以不深入？

当前不用深入：

- 各 Vector DB 的 Metadata 索引底层实现
- Bitmap Index
- Payload Index 内部算法
- Columnar Storage
- Metadata Filter Query Planner
- 分布式 Filter 下推

这些属于数据库实现层。

我们现在只需要：

> **会设计字段、会用 Filter、知道安全边界。**

---

# 三十一、把 Metadata 放回整个 RAG 流程

Indexing：

```text
Document
↓
Parse
↓
Chunking
↓
Chunk
+
Metadata
↓
Embedding
↓
Vector
↓
Vector Store
```

Retrieval：

```text
User Query
↓
Query Vector
+
Metadata Filter
↓
Vector Search
↓
Chunk + Metadata + Score
↓
Context
↓
LLM
```

所以 Metadata 在：

> **Indexing 时写进去。**

在：

> **Retrieval 时发挥作用。**

---

# 三十二、一个完整广告平台例子

用户：

```text
BIGO 的 Budget Update 为什么失败？
```

当前上下文：

```text
tenantId = company-A
platform = BIGO
```

Application 构造：

```text
Query:
Budget Update 失败原因

Filter:
tenantId = company-A
platform = BIGO
status = ACTIVE
```

Vector Search 返回：

```text
Chunk 1
score = 0.94
section = Budget Update
version = v3
```

然后：

```text
Chunk Text
+
Source Metadata
↓
Context
↓
LLM
↓
Answer + Citation
```

这就是一个更真实的企业 RAG Retrieval。

---

# 三十三、Node 051 最后只记住 7 件事

1. **Metadata = 描述 Chunk 的结构化附加信息。**

2. Chunk 常见结构：
   ```text
   Text
   +
   Vector
   +
   Metadata
   ```

3. Metadata 常用于：
   ```text
   Filter
   Permission
   Version
   Citation
   Update/Delete
   Debug
   ```

4. **Metadata Filter 和 Vector Search 是互补关系。**

5. tenantId / 权限这类字段必须做硬约束，不能靠 Embedding 猜。

6. Metadata Schema 要稳定、规范化。

7. 对企业 RAG 来说：
   > **Metadata 不是装饰，而是知识治理基础。**

---

# 下一节：Node 052 - Metadata Filter

下一节会把今天的 Metadata 真正用起来。

例如：

```text
只搜索：
tenantId = 123
platform = BIGO
status = ACTIVE
```

并重点理解一个非常重要的问题：

> **Metadata Filter 不只是“让搜索更准”，它还承担安全边界。**

尤其是：

- 多租户
- 部门权限
- 私有文档
- 角色权限

这些场景里，

Filter 写错不是普通 Bug，

而可能变成：

> **数据泄露。**

---

# Node 051 一句话总结

> **Metadata 是 Chunk 的“身份证和管理标签”：它不负责表达语义，但负责告诉系统这段知识来自哪里、属于谁、是哪一版、谁能看、怎么过滤、怎么引用以及以后怎么更新。**

---

# Node 050 状态说明

> Node 050「Chunk Size 实验」目前仍保留为 **实验方案已准备、尚未真实运行**。
>
> 本次按学习节奏先进入 Node 051，不把未执行的 200 / 500 / 1000 Token 实验标记为完成。
