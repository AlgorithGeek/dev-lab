# 054-1 - Keyword Search 到底是什么？

> Node 054 · Phase 3：RAG
>
> 前面我们一直在学习：
>
> ```text
> Embedding
> → Vector
> → Similarity Search
> ```
>
> 它最厉害的地方是：
>
> **即使用户和文档没有使用完全相同的词，只要语义接近，也可能搜得到。**
>
> 但这并不代表：
>
> **Vector Search 可以取代所有传统搜索。**
>
> 这一节就讲另一个非常重要的 Retrieval 能力：
>
> **Keyword Search。**

---

# 一、先用一句话理解 Keyword Search

Keyword Search：

> **根据用户 Query 中出现的词，与文档中出现的词进行匹配和排序。**

例如用户搜：

```text
BUDGET_UPDATE_DENIED
```

文档 A：

```text
错误码 BUDGET_UPDATE_DENIED 表示预算修改失败。
```

文档 B：

```text
账户受限时无法调整 Campaign Budget。
```

如果做关键词搜索，

文档 A 会非常有优势。

因为：

> **它真的出现了这个词。**

这和 Vector Search 的思路不同。

---

# 二、Vector Search 和 Keyword Search 最根本的区别

可以先记成：

```text
Vector Search
= 看“意思像不像”

Keyword Search
= 看“词对不对得上”
```

例如用户问：

```text
为什么我的广告预算改不了？
```

文档：

```text
Campaign Budget Update may fail when the account is restricted.
```

虽然：

```text
广告预算改不了
```

和：

```text
Campaign Budget Update fail
```

字面并不一样，

但 Vector Search 可能理解它们语义相近。

这是 Vector Search 的优势。

---

# 三、但有些问题根本不需要“理解语义”

例如用户搜：

```text
10021
```

或者：

```text
BUDGET_UPDATE_DENIED
```

或者：

```text
campaign_budget_cap
```

或者：

```text
request_id=8f72a91c
```

这些东西真正重要的是：

> **精确匹配。**

你不希望搜索系统想：

> “10021 和 10022 语义挺像。”

也不希望：

> “campaign_budget_cap 和 campaign_daily_budget 意思差不多。”

在这些场景中：

> **关键词搜索反而非常重要。**

---

# 四、最适合 Keyword Search 的内容

常见包括：

- 错误码
- API 名称
- 字段名
- 方法名
- 类名
- ID
- 产品名
- 缩写
- 专有名词
- 版本号
- 文件名
- 工单号
- 日志关键字

例如：

```text
GoogleJsonResponseException
```

你搜的就是：

> 这个异常本身。

并不是想找：

> “和这个异常语义类似的其他异常”。

---

# 五、一个很典型的 Java 场景

假设知识库里有很多 Java 文档。

用户问：

```text
CompletableFuture exceptionally 和 handle 有什么区别？
```

这里：

```text
CompletableFuture
exceptionally
handle
```

本身就是非常重要的关键词。

如果 Keyword Search 发现某个 Chunk 同时出现：

```text
CompletableFuture
exceptionally
handle
```

它就应该获得很高的相关性。

这种场景不一定需要模型先“理解宇宙级语义”。

---

# 六、那最原始的关键词搜索是什么样？

最简单可以理解成：

```text
Query:
BIGO Budget Update

Document A:
BIGO Budget Update API

Document B:
Meta Campaign Budget

Document C:
BIGO Creative Review
```

看：

> Query 中的词，在文档里出现了多少、出现得是否重要。

最朴素甚至可以：

```text
出现一个词
+1 分
```

例如：

```text
BIGO      +1
Budget    +1
Update    +1
```

Document A：

```text
3 分
```

Document B：

```text
1 分
```

Document C：

```text
1 分
```

然后按分数排序。

当然，真实搜索系统不会这么简单。

---

# 七、为什么“出现次数多”也不能直接代表相关？

假设 Query：

```text
BIGO Budget
```

文档 A：

```text
BIGO Budget Update Rule
```

文档 B：

```text
the budget of the campaign is...
the budget...
the budget...
the budget...
```

如果只看：

```text
budget 出现次数
```

文档 B 可能分数特别高。

但它未必真的更相关。

所以搜索系统需要进一步考虑：

> **哪些词本身更有区分度。**

这就逐渐引出了 TF-IDF。

---

# 八、TF 是什么？

TF：

> **Term Frequency**

中文可以理解成：

> **某个词在当前文档里出现得有多频繁。**

例如文档：

```text
BIGO Budget Update supports campaign budget modification.
Budget validation happens before update.
```

其中：

```text
Budget
```

出现多次。

直觉上可以认为：

> Budget 可能是这段文档的重要主题之一。

所以：

```text
TF 高
→
这个词在当前文档中可能比较重要
```

这是第一层直觉。

---

# 九、但 TF 有一个明显问题

假设有一个词：

```text
API
```

你的整个知识库里：

```text
几乎每篇文档都有 API
```

那即使它在某篇文档出现很多次，

它其实并不能很好地区分：

> 这篇文档到底讲什么。

比如：

```text
API
接口
系统
使用
数据
```

这些词可能到处都是。

所以我们还需要考虑：

> **一个词在整个文档集合中到底稀不稀有。**

这就是 IDF 的直觉。

---

# 十、IDF 是什么？

IDF：

> **Inverse Document Frequency**

不用记公式。

只要记住它的直觉：

> **一个词如果在所有文档里都到处出现，它的区分能力就低；如果它只出现在少量文档中，它可能更有辨识度。**

例如：

```text
API
```

可能 1000 篇文档里有 900 篇。

它很普通。

而：

```text
BUDGET_UPDATE_DENIED
```

可能只有 3 篇文档出现。

那这个词：

> **辨识度极高。**

所以搜索时：

```text
BUDGET_UPDATE_DENIED
```

应该比：

```text
API
```

重要得多。

---

# 十一、TF-IDF 的核心直觉

把 TF 和 IDF 放到一起：

```text
TF
= 这个词在当前文档里重要吗？

IDF
= 这个词在整个文档库里稀有吗？
```

所以：

> **TF-IDF 希望找出“在当前文档里经常出现，但在整个文档库里又不是到处都有”的词。**

例如：

```text
BIGO
Budget
BUDGET_UPDATE_DENIED
```

可能比：

```text
the
API
data
system
```

更有检索价值。

---

# 十二、我们需要会算 TF-IDF 公式吗？

当前：

> **不需要。**

因为我们的目标不是：

> 自己实现一个搜索引擎。

作为 Agent / RAG 应用工程师，

你现在只需要理解：

```text
词出现得多
不一定就重要

词越稀有
通常越有区分度
```

以及：

> **TF-IDF 是一种根据词频和词的稀有程度衡量文档相关性的经典思想。**

够了。

---

# 十三、那 BM25 又是什么？

BM25 是传统信息检索里非常经典的：

> **关键词相关性排序算法。**

你可以先把它理解成：

> **比朴素 TF-IDF 更成熟、更实用的一套关键词排序方法。**

实际搜索系统中，

如果你看到：

```text
BM25 Search
```

基本可以先理解为：

> **根据 Query 中的词和文档中的词，计算关键词相关性分数并排序。**

---

# 十四、BM25 为什么还要在 TF-IDF 基础上继续改？

其中一个原因是：

> **词出现次数不是无限有价值。**

例如：

文档 A：

```text
BIGO 出现 2 次
```

文档 B：

```text
BIGO 出现 20 次
```

B 的相关性不应该机械地变成 A 的：

```text
10 倍
```

因为一个关键词从：

```text
0 次 → 1 次
```

通常信息量很大。

但从：

```text
19 次 → 20 次
```

新增的信息可能很小。

BM25 会考虑这种：

> **词频收益逐渐饱和。**

你不需要记公式，

理解这个直觉即可。

---

# 十五、BM25 还会考虑文档长度

假设：

## 文档 A

```text
总共 50 个词
其中 Budget 出现 3 次
```

## 文档 B

```text
总共 5000 个词
其中 Budget 出现 3 次
```

虽然 Budget 都出现 3 次，

但在文档 A 中：

> Budget 明显更像核心主题。

所以搜索算法还需要考虑：

> **文档长度。**

BM25 就会对这类情况做更合理的处理。

---

# 十六、所以 BM25 可以先记成什么？

不用背公式。

只记：

> **BM25 = 一种成熟的 Keyword Search 排序算法，会综合考虑关键词出现情况、词的稀有程度、词频饱和和文档长度等因素。**

工程中看到：

```text
BM25 score
```

你就知道：

> 这是关键词相关性分数。

---

# 十七、BM25 和 Vector Similarity 的分数能直接比较吗？

通常：

> **不能直接拿数值硬比较。**

例如：

```text
BM25 score = 12.8
```

和：

```text
cosine similarity = 0.87
```

它们：

- 算法不同
- 数值范围不同
- 含义不同

所以不能说：

```text
12.8 > 0.87
所以 BM25 更相关
```

完全没有这种比较意义。

后面 Hybrid Search 会讲：

> 怎么把两套不同 Ranking 结果组合起来。

---

# 十八、Vector Search 最擅长什么？

Vector Search 最强的地方是：

> **语义匹配。**

例如 Query：

```text
广告预算改不了
```

文档：

```text
Campaign Budget Update is rejected for restricted accounts.
```

关键词重合可能很少。

但是语义：

> 很接近。

Embedding 可以把它们映射到相近的位置。

所以：

```text
Vector Search
很适合自然语言表达差异很大的情况
```

---

# 十九、Keyword Search 最擅长什么？

Keyword Search 强在：

> **精确词面信号。**

例如：

```text
BUDGET_UPDATE_DENIED
```

```text
GoogleJsonResponseException
```

```text
campaignId
```

```text
v202608
```

```text
requestId=abc123
```

这些词：

> 本身就是最重要的信息。

如果文档精确出现它，

就是非常强的相关性证据。

---

# 二十、为什么 Vector Search 可能搜不好错误码？

假设 Query：

```text
E40217
```

这个字符串：

> 本身几乎没有自然语言语义。

Embedding Model 可能只能把它编码成某个向量，

但：

```text
E40217
E40218
E40127
```

这些代码之间并没有什么可靠的“语义空间”。

真正可靠的信息是：

> **哪个 Chunk 精确出现 E40217。**

所以这种情况：

```text
Keyword Search
往往非常自然
```

---

# 二十一、为什么 Vector Search 可能搜不好 API / 字段名？

例如：

```text
budget_cap_rule
```

和：

```text
budget_cap_rules
```

或者：

```text
targetHour
```

这些可能是：

> **程序中的精确 Identifier。**

如果用户就是在查：

```text
targetHour
```

那么精确包含这个词的文档，

往往非常重要。

所以技术知识库里：

> **Keyword Search 特别有价值。**

---

# 二十二、一个你很熟悉的工作场景

假设用户问：

```text
GoogleJsonResponseException 403 怎么处理？
```

Vector Search 可能找到：

```text
Google Ads 权限异常处理
HTTP 403 错误
API Authentication
```

都可能有帮助。

但 Keyword Search 可以非常直接地把：

```text
GoogleJsonResponseException
```

精确出现的 Chunk 拉到前面。

这就是两种 Retrieval 信号的不同价值。

---

# 二十三、Keyword Search 是不是等于 Ctrl + F？

不完全是。

`Ctrl + F` 更像：

> **字符串查找。**

它主要回答：

```text
有没有这个词？
```

而搜索系统中的 Keyword Search 通常还要：

> **对大量文档进行相关性排序。**

例如 Query：

```text
BIGO Budget Update
```

可能有 500 个文档都包含部分关键词。

BM25 需要回答：

> **哪几个最相关？**

所以：

```text
Ctrl + F
= 查找

BM25
= 搜索 + Ranking
```

---

# 二十四、Keyword Search 也不是 SQL LIKE 那么简单

你可能想到：

```sql
WHERE content LIKE '%budget%'
```

这只能回答：

> 有没有包含 budget。

但它无法很好地回答：

- budget 出现在哪里
- 其他 Query Term 出现多少
- 哪个词更稀有
- 哪篇文档更相关
- 如何做 Ranking

所以真正的信息检索系统通常使用：

> **Inverted Index + Ranking Algorithm**

例如 BM25。

底层不用深入。

---

# 二十五、Inverted Index 是什么？

这个词你以后会经常看到。

中文：

> **倒排索引。**

最简单理解：

普通思维是：

```text
Document A
→ 包含哪些词

Document B
→ 包含哪些词
```

倒排索引反过来：

```text
BIGO
→ 出现在哪些 Document

Budget
→ 出现在哪些 Document

BUDGET_UPDATE_DENIED
→ 出现在哪些 Document
```

所以：

> 用户搜索一个词时，可以快速找到包含它的文档。

---

# 二十六、为什么叫“倒排”？

普通文档结构像：

```text
Document
→ Terms
```

倒过来：

```text
Term
→ Documents
```

所以叫：

> **Inverted Index。**

你可以类比：

书最后面的索引：

```text
MVCC → 123, 128, 201 页
Redis → 42, 88 页
Transaction → 101, 145 页
```

这就是非常直观的倒排索引思维。

---

# 二十七、Agent Engineer 要不要深入倒排索引？

当前：

> **不用深入底层实现。**

不需要研究：

- Posting List 压缩
- Skip List
- Block Max WAND
- FST
- Term Dictionary 底层编码

你只需要知道：

```text
Keyword Search
通常依赖 Inverted Index
```

然后 BM25 在此基础上：

> 对文档做相关性排序。

---

# 二十八、中文也能做 Keyword Search 吗？

当然可以。

不过中文和英文有一点不同。

英文天然有空格：

```text
campaign budget update
```

比较容易分词。

中文：

```text
广告预算修改失败
```

需要考虑：

```text
广告
预算
修改
失败
```

或者其他分词方式。

所以 Keyword Search 中：

> **Tokenizer / Analyzer / 分词器非常重要。**

但我们现在不需要深入中文分词算法。

只要知道：

> 关键词搜索并不一定是简单的字符串 contains。

---

# 二十九、英文搜索也不是按空格切一下就结束

例如：

```text
update
updated
updating
```

搜索系统可能会考虑：

- lowercase
- stemming
- normalization
- stop words
- analyzer

比如：

```text
Update
UPDATE
update
```

可能需要统一。

所以真正 Keyword Search 背后还有一层：

> **Text Analysis。**

这一层先知道存在即可。

---

# 三十、Stop Words 是什么？

例如英文：

```text
the
a
is
of
to
```

这些词到处出现。

通常检索区分度很低。

搜索系统可能把它们：

> 降低权重或者忽略。

这和前面的 IDF 直觉是一致的：

> **越常见的词，区分能力通常越低。**

---

# 三十一、Keyword Search 会不会也搜错？

当然会。

例如 Query：

```text
apple
```

可能是：

```text
Apple 公司
苹果水果
```

纯关键词：

> 不一定理解语境。

再比如：

```text
广告预算改不了
```

文档写的是：

```text
Campaign spending limit cannot be modified
```

几乎没有关键词重合。

Keyword Search 可能漏掉。

这就是：

> **Keyword Search 的弱点。**

---

# 三十二、所以 Vector Search 和 Keyword Search 是互补关系

可以记成：

```text
Vector Search
强：语义
弱：精确 Token / ID / 错误码

Keyword Search
强：精确词面
弱：同义表达 / 改写 / 自然语言理解
```

这就是为什么：

> **现代 RAG 往往不会只迷信一种 Retrieval。**

---

# 三十三、一个对比案例

用户：

```text
为什么预算调整失败？
```

文档：

```text
Campaign spending cannot be modified while account status is restricted.
```

Vector Search：

```text
✅ 很有优势
```

Keyword Search：

```text
⚠️ 可能因为词面差异漏掉
```

---

用户：

```text
BUDGET_UPDATE_DENIED
```

文档：

```text
Error Code: BUDGET_UPDATE_DENIED
```

Vector Search：

```text
⚠️ 没必要依赖语义
```

Keyword Search：

```text
✅ 极强
```

所以：

> **不同 Query，适合的 Retrieval 信号不同。**

---

# 三十四、一个更极端的例子：ID

Query：

```text
campaignId=18374652
```

你真正需要的是：

```text
18374652
```

精确出现在哪。

这时候用 Embedding 去理解：

> “18374652 的语义”

几乎没有意义。

所以：

> **结构化 ID 优先考虑精确查询 / Keyword Search / Tool / Database，而不是盲目 Vector Search。**

甚至如果它是业务数据库中的真实 ID，

最合理的可能根本不是 RAG，

而是：

> **Tool Calling 查数据库。**

这也再次说明：

> RAG 不是所有问题的答案。

---

# 三十五、Keyword Search 和 Metadata Filter 也不同

不要混淆：

## Metadata Filter

例如：

```text
platform = BIGO
tenantId = A
status = ACTIVE
```

它是：

> **结构化字段的精确约束。**

## Keyword Search

例如：

```text
"BUDGET_UPDATE_DENIED"
```

它是在：

> **正文 / 文本字段中进行关键词检索和排序。**

所以：

```text
Metadata Filter
= WHERE

Keyword Search
≈ Full Text Search

Vector Search
≈ Semantic Similarity Search
```

这是非常好用的后端类比。

---

# 三十六、三者可以同时存在

例如用户：

```text
BIGO 的 BUDGET_UPDATE_DENIED 是什么？
```

Application Context：

```text
tenantId = company-A
```

那么 Retrieval 可以有：

```text
Metadata Filter:
tenantId = company-A
platform = BIGO

Keyword Search:
BUDGET_UPDATE_DENIED

Vector Search:
BIGO BUDGET_UPDATE_DENIED 是什么
```

然后组合结果。

这就是下一节：

> **Hybrid Search。**

---

# 三十七、那为什么不只用 Keyword Search？

因为自然语言 Query 太灵活。

用户说：

```text
我的广告预算怎么改不了？
```

文档可能写：

```text
Campaign spending update is prohibited for restricted accounts.
```

关键词几乎对不上。

但：

> **人一眼就知道意思很接近。**

Embedding / Vector Search 就是来解决这个问题的。

---

# 三十八、为什么不只用 Vector Search？

因为：

```text
ERR_40927
budget_cap_rule
GoogleJsonResponseException
campaignId
v2026-12
```

这些精确 Token：

> **字面本身就是核心信号。**

Vector Search 不应该取代这种信号。

所以：

> **向量搜索强，不代表传统搜索过时。**

---

# 三十九、现代搜索的思路不是“选一个”

很多工程系统真正思考的是：

```text
Semantic Signal
+
Lexical Signal
+
Metadata Constraint
```

也就是：

```text
Vector Search
+
Keyword Search
+
Metadata Filter
```

然后：

```text
Merge
↓
Rank / Rerank
↓
Top K
```

这已经越来越像真正的搜索系统了。

---

# 四十、Keyword Search 的 Score 怎么理解？

你以后可能看到：

```text
BM25 score = 8.7
```

简单理解：

> **这个文档与当前 Query 的关键词匹配程度。**

分数越高，

通常意味着：

> Keyword Search 认为越相关。

但注意：

> 分数没有一个跨所有系统通用的绝对含义。

所以不要机械记：

```text
BM25 > 10 就一定相关
```

需要看当前索引、Analyzer、Query 和数据分布。

---

# 四十一、Keyword Search 也有 Top K

例如：

```text
BM25 Search
↓
Top 20
```

返回：

```text
Keyword Rank 1
Keyword Rank 2
...
Keyword Rank 20
```

Vector Search 也可能：

```text
Vector Top 20
```

下一节我们就会讨论：

> **两套 Top 20 怎么合并？**

---

# 四十二、RAG Debug 时什么时候怀疑 Keyword Search？

假设用户说：

```text
我明明搜的是错误码 E40217，
为什么系统给我一堆相似的错误处理文档，
就是找不到精确错误码？
```

这时候你就应该想到：

> **是不是只做了 Vector Search，没有 Keyword Search？**

同样：

用户搜：

```text
budget_cap_rule
```

系统却返回：

```text
budget strategy
budget optimization
campaign spending
```

但没有精确字段定义。

这也很可能是：

> **Lexical Retrieval 缺失。**

---

# 四十三、反过来什么时候 Keyword Search 不够？

用户问：

```text
账户被冻结以后为什么改不了广告预算？
```

知识库写：

```text
Campaign spending updates are rejected when account status is restricted.
```

如果 BM25 很难召回，

你就应该想到：

> **需要 Semantic Retrieval。**

所以 Debug 时可以开始问：

```text
这是“词没对上”？
还是“语义没对上”？
```

这是非常有价值的检索思维。

---

# 四十四、Agent Engineer 对 Keyword Search 要掌握到什么程度？

这一节属于：

> **必须理解，但不需要研究公式推导。**

需要掌握：

1. Keyword Search 是基于词面匹配的 Retrieval。
2. Keyword Search 和 Vector Search 不是同一种东西。
3. TF 表示词在当前文档中的出现情况。
4. IDF 的核心直觉是：越稀有的词通常区分度越高。
5. BM25 是成熟经典的关键词相关性排序算法。
6. BM25 会考虑词频收益饱和和文档长度等因素。
7. Keyword Search 常基于 Inverted Index。
8. 错误码、ID、API 名、字段名、专有名词非常适合 Keyword Search。
9. 自然语言改写、同义表达更适合 Vector Search。
10. 两者通常是互补关系。

---

# 四十五、哪些东西当前可以当黑盒？

暂时不用深入：

- TF-IDF 完整数学公式
- BM25 完整公式推导
- k1 / b 参数数学细节
- Posting List 存储格式
- Skip List
- Block Max WAND
- FST
- Analyzer 底层实现
- 中文分词算法
- Lucene Segment 结构

这些属于：

> **Search Engine 实现层。**

我们当前的目标是：

> **知道什么时候该使用关键词信号，以及为什么 Vector Search 不能完全取代它。**

---

# 四十六、Node 054 最后只记住 8 件事

## 1.

> **Keyword Search = 根据 Query 与文档的词面匹配进行检索和排序。**

## 2.

```text
Vector Search
= 语义匹配

Keyword Search
= 词面匹配
```

## 3.

> **错误码、ID、API 名、字段名、专有名词通常特别适合 Keyword Search。**

## 4.

> **TF 看词在当前文档里是否常见，IDF 看词在整个文档库里是否稀有。**

## 5.

> **BM25 是经典关键词 Ranking 算法，不需要当前掌握公式。**

## 6.

> **Keyword Search 常依赖 Inverted Index。**

## 7.

> **Vector Search 不能完全替代 Keyword Search，Keyword Search 也不能完全替代 Vector Search。**

## 8.

> **真正强的 Retrieval 往往会同时利用 Semantic Signal 和 Lexical Signal。**

---

# 四十七、下一步

下一节：

> **Node 055：Hybrid Search**

我们会正式把：

```text
Vector Search
+
BM25
```

合起来。

重点回答：

> **如果 Vector Search 有一套排名，BM25 又有另一套排名，到底怎么把它们合并成一个结果？**

我们会认识：

```text
Fusion
RRF
Score Normalization
```

但仍然不会陷入复杂公式。

真正目标是理解：

> **为什么 Hybrid Search 往往比只使用一种 Retrieval 更稳。**

到这里，我们的 RAG 已经不再只是：

```text
Embedding → Vector Search
```

而开始变成：

> **一个真正的多信号 Retrieval System。**
