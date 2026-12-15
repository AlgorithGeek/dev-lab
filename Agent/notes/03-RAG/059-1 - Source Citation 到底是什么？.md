# 059-1 - Source Citation 到底是什么？

> Node 059 · Phase 3：RAG
>
> 前面我们已经解决了很多“怎么找到知识”的问题：
>
> ```text
> Query Rewrite
> Multi Query
> Metadata Filter
> Vector Search
> BM25
> Hybrid Search
> Rerank
> ```
>
> 现在终于进入另一个很关键的问题：
>
> **模型用了这些知识以后，怎么告诉用户“这句话依据来自哪里”？**
>
> 这就是：
>
> **Source Citation。**

---

# 一、先用一句话理解 Source Citation

`Source Citation`：

> **让最终回答能够指向它所依据的原始来源。**

例如：

```text
根据《Google Ads 投放规范》第 3.2 节，
账户处于受限状态时，Campaign Budget 修改可能被拒绝。
```

这里：

```text
《Google Ads 投放规范》
第 3.2 节
```

就是 Source Citation 的一部分。

---

# 二、为什么 RAG 特别需要 Citation？

因为 RAG 的价值之一就是：

> **回答不是只靠模型记忆，而是基于外部知识。**

既然用了外部知识，

用户自然会关心：

```text
这句话依据什么？
来自哪篇文档？
哪一页？
哪个章节？
能不能点进去看原文？
```

所以 Source Citation 能提高：

- 可验证性
- 可追溯性
- 用户信任
- Debug 能力
- 审计能力

---

# 三、Citation 不是让 LLM 自己“想一个出处”

这是本节最重要的一点。

错误思路：

```text
把 Chunk 文本给 LLM
↓
Prompt：
请在回答后面写来源
↓
LLM 自己生成：
《Google Ads 官方文档》第 3.2 节
```

问题是：

> **模型可能编造来源。**

它可能：

- 写错文档名
- 写错页码
- 写错章节
- 把两个来源混在一起
- 生成根本不存在的 URL

所以：

> **Citation 不能依赖 LLM 凭记忆生成。**

---

# 四、真正的 Citation 来自 Metadata

在 Node 051 我们学过：

```text
Chunk
+
Metadata
```

例如：

```json
{
  "chunkId": "chunk-00125",
  "documentId": "doc-google-ads-budget-v3",
  "source": "Google Ads 投放规范",
  "page": 18,
  "section": "3.2 Budget Update",
  "url": "https://example.com/docs/google-ads-budget-v3"
}
```

这些信息：

> **不是模型猜出来的。**

而是在 Indexing 阶段：

> 跟着 Chunk 一起保存下来的。

---

# 五、所以 Citation 从什么时候开始设计？

答案：

> **从 Indexing 阶段就要开始。**

不能等到用户问问题时才想：

> “我要怎么引用？”

因为如果你当初只存：

```text
text
vector
```

没有保存：

```text
documentId
page
section
source
```

那么 Retrieval 以后：

> 根本不知道这个 Chunk 原来来自哪里。

---

# 六、一个最小可追溯 Chunk

例如：

```json
{
  "chunkId": "chunk-1024",
  "documentId": "doc-88",
  "text": "Restricted accounts cannot update campaign budget.",
  "source": "BIGO Campaign API Guide",
  "page": 21,
  "section": "Budget Update"
}
```

这里已经具备最基本的：

> **Chunk → 原始文档位置**

映射。

---

# 七、为什么 documentId 很重要？

`documentId`：

> 标识“这个 Chunk 属于哪一份文档”。

例如一篇 PDF：

```text
BIGO Campaign API Guide.pdf
```

被切成：

```text
chunk-001
chunk-002
chunk-003
...
chunk-180
```

这些 Chunk：

> 都应该保留同一个 `documentId`。

例如：

```text
documentId = doc-bigo-campaign-guide
```

这样系统知道：

> 这些 Chunk 来自同一原始文档。

---

# 八、为什么 chunkId 也很重要？

因为同一文档里：

> 可能有几百个 Chunk。

如果只有：

```text
documentId
```

你只能知道：

> 来自哪篇文档。

但不知道：

> 到底是哪一段被召回了。

所以需要：

```text
chunkId
```

来唯一定位：

> Retrieval 实际使用的是哪一个知识片段。

---

# 九、page 是干什么的？

对于 PDF / 扫描文档 / 电子书，

```text
page
```

可以帮助用户：

> 快速跳到对应页。

例如：

```text
来源：
《Google Ads 投放规范》
第 18 页
```

这比只说：

```text
来自 Google Ads 文档
```

精确得多。

---

# 十、section 为什么也有价值？

很多文档：

> 页码不一定最友好。

例如 Markdown / HTML / Wiki：

```text
page
```

可能根本不存在。

但有：

```text
section = "Campaign Budget / Update Restrictions"
```

用户就能知道：

> 来源在哪个章节。

所以：

```text
page
section
```

并不是二选一。

可以根据文档类型保存。

---

# 十一、URL 是不是也应该保存？

如果原始来源可以访问，

通常非常有价值。

例如：

```json
{
  "url": "https://docs.example.com/bigo/campaign/budget"
}
```

最终 UI 可以：

> 点击 Citation 直接打开来源。

但要注意：

> URL 也应该来自可信 Metadata。

不是让模型自己拼。

---

# 十二、Source Citation 和 Metadata 的关系

可以直接记：

```text
Metadata
= Citation 的数据基础

Citation
= Metadata 在最终回答中的呈现
```

例如 Metadata：

```text
source
documentId
page
section
url
```

最后 UI 展示：

```text
[1] BIGO Campaign API Guide · Budget Update · p.21
```

这就是：

> Metadata → Citation。

---

# 十三、Rerank 后 Metadata 不能丢

上一节我们有：

```text
RetrievedChunk
↓
Rerank
↓
RankedChunk
```

错误设计：

```java
record RankedChunk(
        String text,
        double score
) {}
```

这样：

> 原始来源 Metadata 全没了。

更合理：

```java
record RankedChunk(
        String chunkId,
        String documentId,
        String text,
        String source,
        Integer page,
        String section,
        String url,
        double retrievalScore,
        double rerankScore
) {}
```

也就是说：

> **Ranking 可以变，Provenance 不能丢。**

---

# 十四、Provenance 是什么？

以后你可能看到：

> **Provenance**

它可以理解成：

> **数据来源 / 证据来源链。**

例如：

```text
这个回答
↓
使用 Chunk 123
↓
Chunk 123 来自 Document 88
↓
Document 88 来自某个 PDF / URL / 系统
```

这就是：

> Provenance Chain。

---

# 十五、为什么企业 RAG 特别重视 Provenance？

因为企业里经常要回答：

```text
这个结论是谁的规定？
这个数字来自哪份版本？
谁上传的文档？
什么时候生效？
是不是旧版本？
```

这时候只给：

> “AI 说的”

显然不够。

所以企业 RAG 往往非常看重：

- source
- version
- effectiveAt
- owner
- documentId
- citation

---

# 十六、一个完整 Retrieval Result 可以长什么样？

例如：

```json
{
  "chunkId": "chunk-9981",
  "documentId": "doc-bigo-v3",
  "text": "Restricted advertisers cannot modify campaign budget.",
  "metadata": {
    "source": "BIGO Ads API Guide",
    "section": "Campaign Budget",
    "page": 42,
    "version": "v3",
    "status": "ACTIVE",
    "url": "https://docs.example.com/bigo/v3/campaign-budget"
  },
  "retrievalScore": 0.83,
  "rerankScore": 0.97
}
```

这已经非常像：

> 生产级 RAG 的候选结果。

---

# 十七、Citation 是谁生成的？

可以分成两个部分。

## 1. 引用数据

由 Application 提供：

```text
source
documentId
page
section
url
```

这是：

> 可信数据。

## 2. 引用放在哪一句后面

可以让 LLM 协助判断：

> 哪句话用了哪个 Source。

但最终：

> 引用 ID 必须映射到真实 Retrieval Source。

不能让 LLM 自由创造 Citation。

---

# 十八、一种常见做法：给 Chunk 编号

例如 Context：

```text
[S1]
source: BIGO Campaign API Guide
page: 21
text:
Restricted accounts cannot update campaign budget.

[S2]
source: BIGO Error Code Reference
page: 8
text:
BUDGET_UPDATE_DENIED occurs when ...
```

Prompt：

```text
请基于资料回答。
引用资料时只能使用 [S1]、[S2] 这样的引用编号。
不要创造不存在的引用。
```

回答：

```text
受限账户无法修改 Campaign Budget。[S1]
如果接口返回 BUDGET_UPDATE_DENIED，也可能与该限制有关。[S2]
```

这里 LLM：

> 可以选择 S1 / S2。

但 S1 / S2：

> 是 Application 预先绑定好的真实来源。

---

# 十九、为什么这种 Citation ID 比直接让模型写 URL 更稳？

因为模型只需要输出：

```text
[S1]
```

而 Application 已经知道：

```text
S1
→
chunkId = chunk-123
→
documentId = doc-bigo-v3
→
url = ...
```

最后前端可以渲染成：

```text
[1] BIGO Campaign API Guide · p.21
```

这样：

> **引用展示和真实数据绑定。**

---

# 二十、Citation ID 最好由谁生成？

通常：

> **Application。**

例如：

```text
Top 5 RankedChunk
↓
编号
S1 S2 S3 S4 S5
↓
放入 Prompt
```

而不是：

> 让 LLM 自己决定“我发明一个 S9”。

---

# 二十一、一个 Java 最小数据结构

例如：

```java
record SourceRef(
        String citationId,
        String chunkId,
        String documentId,
        String source,
        Integer page,
        String section,
        String url
) {}
```

然后：

```java
record ContextChunk(
        SourceRef source,
        String text
) {}
```

这样：

> Text 和 Source Reference 从数据结构上就不会分开。

---

# 二十二、为什么不要只存文档标题？

假设引用：

```text
来源：Google Ads 文档
```

问题是：

> Google Ads 文档可能有 500 篇。

用户仍然不知道：

> 到底是哪一篇。

所以最好至少有：

```text
documentId
source title
section / page
url
```

其中几个。

---

# 二十三、为什么 Source Name 也不能完全当唯一 ID？

因为标题可能重复。

例如：

```text
Campaign API Guide
Campaign API Guide
```

一个是：

```text
v2
```

一个是：

```text
v3
```

所以：

```text
sourceName
```

更适合展示，

而：

```text
documentId
```

更适合系统内部唯一标识。

---

# 二十四、版本信息对 Citation 很重要

假设：

```text
v2：最低预算 10 美元
v3：最低预算 20 美元
```

如果回答：

```text
最低预算是 20 美元。
来源：《Budget Guide》
```

用户还会问：

> 哪个版本？

所以 Citation Metadata 可以带：

```text
version = v3
effectiveAt = ...
status = ACTIVE
```

这样更可靠。

---

# 二十五、Citation 和“答案正确”不是一回事

这是一个很容易误解的地方。

一个回答：

> 有 Citation

不代表：

> Citation 真的支持这句话。

例如：

```text
答案：
BIGO 最低预算是 20 美元。[S1]
```

但 S1 原文其实只说：

```text
Budget can be updated through API.
```

那这个 Citation：

> **只是挂上去了，但不支持 claim。**

所以 Citation 还有一个重要概念：

> **Citation Grounding / Citation Correctness。**

---

# 二十六、什么叫 Citation Grounding？

简单理解：

> **引用的 Source 是否真的支持它前面的那句话。**

例如：

Claim：

```text
Restricted account cannot update campaign budget.
```

Source：

```text
Restricted advertisers are not allowed to modify campaign budget.
```

这就是：

> Grounded。

如果 Source 讲的是：

```text
Campaign create API parameters
```

那就：

> 不 Grounded。

---

# 二十七、所以 RAG 不是“有引用就万事大吉”

真正高质量应该同时考虑：

```text
Answer Correctness
Citation Correctness
Citation Completeness
Source Quality
```

例如：

- 关键事实有没有引用
- 引用是否支持事实
- 引用是不是最新版本
- 来源是不是可信

Node 062 RAG Evaluation 会继续接这个思路。

---

# 二十八、Citation Completeness 是什么？

假设回答：

```text
BIGO 预算最低是 20 美元，
restricted account 不能修改预算，
并且修改接口每天最多调用 100 次。[S1]
```

S1 只支持：

```text
restricted account 不能修改预算
```

那么另外两条：

> 没有证据。

所以 Citation Completeness 关心：

> **需要证据的关键 Claim 是否都有对应 Source。**

---

# 二十九、一句话可能需要多个 Citation

例如：

```text
BIGO restricted account 不能修改 Campaign Budget，
而解除限制后可以再次调用 Update API。[S1][S2]
```

前半句来自：

```text
S1
```

后半句来自：

```text
S2
```

所以一个回答：

> 可以有多个 Source。

---

# 三十、一个 Citation 也可能支持多句话

例如 S1 是一整段完整规则：

```text
受限账户不能更新预算；
解除限制后可重新提交请求；
错误码为 BUDGET_UPDATE_DENIED。
```

那回答中的多条相关 Claim：

> 都可能引用 S1。

具体展示方式：

> 由产品设计决定。

---

# 三十一、Source Citation 和 Source List 不完全一样

## Source Citation

通常绑定在具体 Claim 附近：

```text
受限账户不能修改预算。[1]
```

## Source List

可能只在回答末尾：

```text
Sources:
[1] BIGO API Guide
[2] Error Code Reference
```

最理想：

> 二者结合。

即：

```text
正文中有引用编号
+
末尾可展开 Source 详情
```

---

# 三十二、为什么只在末尾列“参考资料”有时不够？

例如回答有 10 个事实，

末尾列：

```text
参考资料：
A
B
C
D
```

用户不知道：

> 哪条事实由哪份资料支持。

所以更强的 Citation 设计是：

> **Claim-level Citation。**

即：

> 引用尽量靠近被支持的 Claim。

---

# 三十三、Citation 和 Context Builder 的关系

Context Builder 不应该只构造：

```text
Chunk Text
Chunk Text
Chunk Text
```

更合理：

```text
[S1]
Source: ...
Page: ...
Section: ...
Content: ...

[S2]
Source: ...
Page: ...
Section: ...
Content: ...
```

也就是说：

> Context Builder 同时构造 Knowledge + Source Identity。

---

# 三十四、Citation 和 Chunking 的关系

如果一个 Chunk 跨了：

```text
第 10 页
第 11 页
第 12 页
```

那 Citation 的 page：

> 怎么表示？

这说明：

> Chunking 设计也会影响 Citation 精度。

可能需要保存：

```text
startPage
endPage
```

例如：

```json
{
  "startPage": 10,
  "endPage": 11
}
```

所以 Citation 也会反过来影响数据模型设计。

---

# 三十五、HTML / Markdown 没有 page 怎么办？

可以保存：

```text
heading
sectionPath
anchor
url
```

例如：

```json
{
  "source": "Google Ads API Docs",
  "sectionPath": "Campaign > Budget > Update",
  "url": "...#budget-update"
}
```

所以 Citation Metadata：

> 要适配文档类型。

---

# 三十六、数据库数据怎么 Citation？

如果 RAG 数据来自：

> 数据库导出的结构化记录，

可以引用：

```text
recordId
table / entity
businessKey
updatedAt
```

例如：

```json
{
  "sourceType": "DATABASE",
  "entity": "campaign_policy",
  "recordId": "policy-8821",
  "version": 7
}
```

但要注意：

> 用户是否应该看到内部表名，要看产品和安全设计。

---

# 三十七、Tool Result 也可以有 Citation 吗？

可以。

例如 Agent 调用 Tool：

```text
queryCampaign(123)
```

得到：

```json
{
  "campaignId": 123,
  "status": "ACTIVE",
  "updatedAt": "..."
}
```

最终回答：

```text
Campaign 123 当前状态是 ACTIVE。
```

这里的“来源”：

> 不是 RAG Chunk，

而是：

> Tool Result / Live Data Source。

所以更大的 Agent 系统中，

Citation / Provenance 可以统一覆盖：

- RAG Source
- Database Tool
- API Tool
- Web Search
- File

---

# 三十八、但 Source Citation 不等于把内部信息全暴露给用户

例如 Metadata 里可能有：

```text
internalPath
storageBucket
tenantId
securityLabel
databasePrimaryKey
```

这些：

> 不一定应该展示。

所以要区分：

```text
Internal Provenance Metadata
vs
User-visible Citation Metadata
```

这非常重要。

---

# 三十九、用户可见 Citation 应该经过字段白名单

例如只允许展示：

```text
title
section
page
url
updatedAt
```

不展示：

```text
tenantId
internalObjectKey
privateStorageUrl
permissionToken
```

也就是说：

> **可追溯 ≠ 泄露内部实现。**

---

# 四十、Citation 也要受权限约束

假设用户无权访问某篇文档，

那么：

> 这篇文档本来就不应该进入 Retrieval。

自然也不应该：

> 出现在 Citation 中。

如果系统只隐藏正文，

但引用里显示：

```text
《公司并购计划 2027》
```

这本身：

> 也可能泄密。

所以 Citation 也属于：

> 权限边界的一部分。

---

# 四十一、Citation URL 也要注意权限

如果内部文档链接：

```text
https://internal.example.com/secret-doc
```

前端展示前要确保：

> 当前用户有权打开。

不要因为：

> Citation 只是链接

就忽略权限。

---

# 四十二、一个 Java 最小流程

例如：

```java
List<RankedChunk> finalChunks =
        reranker.rerank(query, candidates)
                .stream()
                .limit(5)
                .toList();

List<ContextChunk> contextChunks =
        citationService.assignCitationIds(finalChunks);
```

得到：

```text
S1 → chunk-123
S2 → chunk-981
S3 → chunk-772
```

然后：

```text
Context + Citation IDs
↓
LLM
↓
Answer with [S1][S2]
```

最后 Application：

> 把 S1 / S2 映射回真实 Source。

---

# 四十三、为什么 Citation Mapping 应该由 Application 做？

因为 Application 才真正掌握：

```text
S1
→ chunkId
→ documentId
→ source
→ page
→ url
```

LLM 只需要知道：

> S1 是它可以使用的一个 Source Label。

所以：

> **模型负责选择引用，Application 负责保证引用真实。**

---

# 四十四、LLM 输出不存在的 S9 怎么办？

假设只给了：

```text
S1
S2
S3
```

模型输出：

```text
[S9]
```

Application 应该：

> 校验失败。

可以：

- 删除非法 Citation
- 重试生成
- 标记输出异常

不能：

> 随便给 S9 找个来源补上。

这和 Structured Output / Tool 参数校验的思想完全一致。

---

# 四十五、Citation 也需要 Runtime Validation

例如检查：

```text
输出 Citation ID 是否存在？
对应 Source 是否仍有权限？
URL 是否允许展示？
Page / Section 是否有效？
```

所以 Citation：

> 不是纯 Prompt 问题。

它也是：

> Application Validation 问题。

---

# 四十六、Source Citation 怎么 Debug？

假设用户反馈：

> “这个引用点进去根本不支持回答。”

应该记录：

```text
finalAnswer
citedSourceIds
sourceId → chunkId
chunkText
documentId
page / section
retrievalRank
rerankRank
```

这样可以判断：

- Retrieval 错
- Rerank 错
- LLM 引错
- Citation Mapping 错
- Source 本身过期

---

# 四十七、Citation 对 Evaluation 有什么帮助？

有了 Citation，

你可以做更细的评估：

```text
这句话是否有引用？
引用是否支持这句话？
是否引用了错误版本？
是否引用了不相关 Chunk？
```

也就是说 Citation：

> 不只是给用户看。

它还是：

> **RAG Evaluation 的重要观测点。**

---

# 四十八、Citation 能不能降低 Hallucination？

它可以帮助，

但不能保证。

Prompt 可以要求：

```text
只能根据给定 Source 回答
没有依据就明确说不知道
每个关键事实必须引用 Source
```

这会：

> 提高 Grounded Answer 的概率。

但模型仍可能：

- 错读 Source
- 推理错误
- 引错 Citation
- 加入 Source 中没有的信息

所以：

> **Citation 是约束和验证手段，不是绝对防幻觉机制。**

---

# 四十九、回答中“根据资料”也可能是假 Grounded

例如模型说：

```text
根据资料，最低预算是 20 美元。
```

但资料里：

> 根本没有 20 美元。

所以“根据资料”四个字：

> 没有任何技术保证。

真正要看：

> Citation 指向的 Source 是否支持 Claim。

---

# 五十、Citation 和 Source Quality

如果 Source 本身就是错的：

```text
旧文档
错误文档
未经审核文档
```

即使 Citation 完美：

> 答案仍然可能错。

所以 Citation 解决的是：

> **可追溯。**

并不自动解决：

> **Source Quality。**

这也是为什么 Metadata 里的：

```text
status
version
updatedAt
authority
```

很重要。

---

# 五十一、一个完整的 Citation Pipeline

```text
Original Document
↓
Indexing
↓
Chunk
+
Source Metadata
↓
Embedding / Index
↓
Retrieval
↓
Rerank
↓
Final Chunk + Metadata
↓
Assign Citation ID
↓
Context Builder
↓
LLM Answer + Citation ID
↓
Application Validation
↓
Citation Mapping
↓
User-visible Source
```

这条链路：

> 从数据进入知识库时就开始了。

---

# 五十二、一个广告业务例子

用户：

```text
BIGO restricted account 为什么不能修改 Campaign Budget？
```

最终 Context：

```text
[S1]
Source: BIGO Campaign API Guide
Section: Budget Update Restrictions
Page: 21
Content:
Restricted advertisers cannot modify campaign budget.

[S2]
Source: BIGO Error Code Reference
Section: BUDGET_UPDATE_DENIED
Page: 8
Content:
This error can occur when advertiser status is restricted.
```

最终回答：

```text
受限状态的广告账户不能修改 Campaign Budget。[S1]
如果接口返回 BUDGET_UPDATE_DENIED，也可能与账户受限有关。[S2]
```

这就是一个非常典型的：

> **Grounded Answer + Citation。**

---

# 五十三、Source Citation 最好展示到多细？

没有统一答案。

简单产品：

```text
[1] BIGO API Guide
```

更精细：

```text
[1] BIGO API Guide · Budget Update Restrictions · p.21
```

再丰富：

```text
标题
章节
页码
更新时间
URL
原文 Preview
```

这属于：

> 产品体验设计。

但底层前提都是：

> Metadata 必须足够完整。

---

# 五十四、Agent Engineer 要掌握到什么程度？

这一节属于：

> **RAG 核心工程知识。**

需要掌握：

1. Citation 必须基于真实 Source Metadata，而不是让 LLM 编。
2. documentId / chunkId 是追溯链路的重要标识。
3. page / section / url 用于定位原文。
4. Metadata 必须从 Indexing 开始保存。
5. Retrieval / Rerank 过程中不能把 Source Metadata 丢掉。
6. Application 可以给 Source 分配 S1 / S2 等 Citation ID。
7. LLM 可以选择 Citation ID，但不能自由创造 Source。
8. Citation 需要 Runtime Validation。
9. Citation 也受权限约束。
10. 有 Citation 不代表答案一定正确，还要看 Citation 是否真正支持 Claim。

---

# 五十五、哪些东西当前可以当黑盒？

暂时不用深入：

- 自动 Claim Segmentation 算法
- Citation Entailment Model
- NLI 模型内部原理
- Provenance Graph 存储系统
- 学术论文 Citation Ranking
- 自动引用对齐训练方法
- 复杂文档坐标映射

当前目标：

> **理解“答案可追溯”必须建立在真实 Metadata 和 Application Mapping 上。**

---

# 五十六、Node 059 最后只记住 8 件事

## 1.

> **Source Citation = 让回答能够指向真正支撑它的原始来源。**

## 2.

> **Citation 不能让 LLM 自己编，真实 Source 必须来自 Metadata。**

## 3.

```text
documentId
= 哪篇文档

chunkId
= 哪个知识片段
```

## 4.

```text
page / section / url
= 帮助定位原文
```

## 5.

> **Source Metadata 必须从 Indexing 开始保存，并贯穿 Retrieval / Rerank / Context Builder。**

## 6.

> **Application 负责 Source Mapping，LLM 最多负责在已提供的 Citation ID 中选择。**

## 7.

> **Citation 本身也必须经过权限和 Runtime Validation。**

## 8.

> **“有引用”不等于“引用正确”，最终还要看 Source 是否真的支持 Claim。**

---

# 五十七、下一步

下一节：

> **Node 060：RAG 数据更新**

现在我们已经知道：

```text
Document
↓
Chunk
↓
Embedding
↓
Retrieval
↓
Citation
```

但生产系统还有一个非常现实的问题：

> **原始文档不是永远不变的。**

例如：

```text
新文档加入
旧文档修改
旧文档删除
版本切换
Embedding Model 更换
```

那么知识库中的：

```text
Chunk
Vector
Metadata
Citation
```

应该怎么同步更新？

这就是 Node 060 要解决的问题：

> **RAG Knowledge Base 的生命周期。**
