# 062-1 - RAG Evaluation 到底怎么做？

> Node 062 · Phase 3：RAG
>
> 到这一节，我们已经学过：
>
> - Chunking
> - Embedding
> - Vector Search
> - BM25
> - Hybrid Search
> - Query Rewrite
> - Multi Query
> - Rerank
> - Source Citation
> - RAG 数据更新
> - RAG 权限
>
> 现在最重要的问题变成：
>
> **怎么证明这些设计真的有效？**
>
> 这就是：
>
> **RAG Evaluation。**

---

# 一、先用一句话理解 RAG Evaluation

RAG Evaluation：

> **用固定测试集和明确指标，持续验证 Retrieval、Rerank、Answer、Citation、Permission 是否真的达到预期。**

不是：

~~~text
我随便问几个问题
↓
感觉回答还行
↓
上线
~~~

而是：

~~~text
固定 Case
↓
自动执行
↓
记录指标
↓
比较版本
↓
决定是否上线
~~~

---

# 二、为什么 RAG 特别需要 Evaluation？

因为 RAG 是一条多阶段 Pipeline。

任何一层都可能出问题：

~~~text
User Query
↓
Rewrite
↓
Multi Query
↓
Filter
↓
Retrieval
↓
Rerank
↓
Context
↓
LLM
↓
Citation
~~~

最终答案错了，

你必须知道：

> **到底是哪一层错了？**

没有 Evaluation：

> 只能靠猜。

---

# 三、RAG 调优最怕“哪里都一起改”

例如答案不好，

你同时改：

- Chunk Size
- Embedding Model
- Top K
- Prompt
- Reranker
- Temperature

然后结果变好了。

问题是：

> 你根本不知道是谁起作用。

下次变差时：

> 也不知道该回滚什么。

所以 Evaluation 要求：

> **控制变量。**

---

# 四、RAG Evaluation 最核心的第一层：Retrieval Evaluation

首先不要看最终回答。

先问：

> **正确知识有没有被搜出来？**

例如测试 Case：

~~~text
Question:
BIGO restricted account 是否可以修改 Campaign Budget？

Expected Document:
BIGO Campaign API Guide

Expected Chunk:
chunk-budget-restriction
~~~

然后运行 Retrieval。

如果结果：

~~~text
Rank 1: chunk-other
Rank 2: chunk-error-code
Rank 3: chunk-budget-restriction
~~~

那说明：

> 正确 Chunk 被召回了，而且排第 3。

---

# 五、为什么先评 Retrieval？

因为如果真正答案所在 Chunk：

> 根本没被召回，

那最终 LLM 再强也很难稳定回答对。

所以：

~~~text
Retrieval Evaluation
= 判断证据有没有进候选集
~~~

这是 RAG 的基础。

---

# 六、一个最小 Evaluation Case

最简单可以这样设计：

~~~json
{
  "question": "BIGO restricted account 是否可以修改 Campaign Budget？",
  "expectedDocumentId": "doc-bigo-budget-v3",
  "expectedChunkId": "chunk-budget-restriction",
  "expectedAnswer": "受限账户不能修改 Campaign Budget。"
}
~~~

三个核心字段：

~~~text
Question
Expected Document / Chunk
Expected Answer
~~~

这就是路线里的最小测试集。

---

# 七、为什么最好有 Expected Chunk？

只写：

~~~text
Expected Document
~~~

有时太粗。

一份 100 页文档里：

> 可能有 300 个 Chunk。

如果 Retrieval 只召回同一文档中不相关的一段，

虽然 documentId 对了，

但：

> 实际还是没找到答案。

所以如果能标：

~~~text
expectedChunkIds
~~~

Evaluation 会更精确。

---

# 八、Hit@K 是什么？

这是最容易理解的 Retrieval 指标。

例如：

~~~text
Hit@5
~~~

表示：

> 正确 Chunk 有没有出现在 Top 5 中。

如果：

~~~text
Expected Chunk Rank = 3
~~~

那么：

~~~text
Hit@1 = 0
Hit@3 = 1
Hit@5 = 1
~~~

---

# 九、Hit@K 为什么重要？

因为最终 Context 往往只会保留有限数量结果。

例如：

~~~text
Final Top K = 5
~~~

如果正确 Chunk：

~~~text
Rank = 12
~~~

那么它虽然“被 Search 找到了”，

但：

> 最终不会进入 Context。

所以要看：

> **正确 Chunk 是否进入实际使用的 K。**

---

# 十、Recall@K 是什么？

假设一个问题需要 3 个相关 Chunk：

~~~text
A
B
C
~~~

Top 5 结果找到：

~~~text
A
C
D
E
F
~~~

找到了 2 个。

直觉上：

~~~text
Recall@5 = 2 / 3
~~~

也就是：

> 应该找回的相关知识，有多少被召回。

当前不用背复杂公式。

只需要理解：

> **Recall 关注“别漏”。**

---

# 十一、Precision@K 是什么？

假设 Top 5：

~~~text
A
B
C
D
E
~~~

其中真正相关：

~~~text
A
B
~~~

那么直觉上：

~~~text
Precision@5 = 2 / 5
~~~

它关心：

> 返回的候选中，有多少是真的有用。

所以：

~~~text
Recall
= 别漏

Precision
= 别带太多垃圾
~~~

---

# 十二、Retrieval 阶段为什么常优先 Recall？

因为后面还有：

> Rerank。

所以第一阶段可以：

~~~text
Retrieve Top 30
~~~

允许有一些噪声，

重点是：

> 正确 Chunk 别丢。

然后：

~~~text
Rerank
↓
Top 5
~~~

再提高 Precision。

---

# 十三、Expected Rank 也很有价值

除了 Hit，

还可以记录：

~~~text
expectedChunkRank
~~~

例如：

~~~text
Baseline:
Rank 18

Hybrid:
Rank 8

Hybrid + Rerank:
Rank 2
~~~

这能非常直观地看出：

> 每一步有没有把正确知识往前推。

---

# 十四、MRR 是什么？知道直觉即可

MRR：

> Mean Reciprocal Rank。

当前不用背公式。

只需要知道：

> **正确答案第一次出现得越靠前，MRR 越高。**

例如：

~~~text
Rank 1
比
Rank 10
好很多
~~~

它适合衡量：

> 正确结果“第一次出现”的位置。

---

# 十五、NDCG 是什么？也只需要知道存在

NDCG 用来评估：

> 排序质量。

它比单纯 Hit 更细，

因为它可以考虑：

- 多个相关结果
- 不同相关程度
- 排名位置

当前：

> 不要求算公式。

只要以后看到：

~~~text
NDCG@10
~~~

知道它是：

> Ranking Quality 指标。

---

# 十六、Rerank Evaluation 怎么做？

固定同一批 Retrieval Candidate。

例如：

~~~text
Retrieval Top 30
~~~

然后比较：

## Without Rerank

~~~text
Expected Chunk Rank = 12
~~~

## With Rerank

~~~text
Expected Chunk Rank = 2
~~~

这就能证明：

> Reranker 真正改善了排序。

---

# 十七、为什么 Rerank 测试要固定候选集？

如果你同时修改：

- Retrieval
- Reranker

那无法判断：

> Rank 提升到底是谁造成的。

所以测试 Reranker 时：

> 固定 Retrieval Candidates。

这就是控制变量。

---

# 十八、Query Rewrite 怎么 Eval？

Case：

~~~text
History:
上一轮正在讨论 campaign 123 今日消耗

Current Query:
那昨天呢？
~~~

Expected Rewrite：

~~~text
campaign 123 昨日消耗
~~~

Evaluation 可以检查：

- campaign 123 是否保留
- yesterday 是否正确补全
- 是否编造了不存在的信息
- Rewrite 后 Retrieval 是否更好

---

# 十九、Multi Query 怎么 Eval？

例如固定：

~~~text
Original Query
~~~

比较：

~~~text
Single Query
vs
3 Multi Query
~~~

观察：

- Recall@K 是否提高
- Unique Candidate 是否增加
- Duplicate Rate
- Noise
- Latency
- Search Request Count

如果：

~~~text
Recall +1%
Latency ×3
~~~

可能：

> 不值得。

---

# 二十、Chunk Size 怎么 Eval？

这正好对应我们一直保留的 Node 050 实验。

固定：

~~~text
Document
Embedding Model
Query Set
Top K
Overlap
~~~

只改：

~~~text
Chunk Size:
200
500
1000
~~~

观察：

- Hit
- Rank
- Completeness
- Noise
- Context Tokens

这就是标准的：

> **Controlled Evaluation。**

---

# 二十一、为什么 Node 050 实验一直没算“完成”？

因为：

> 有实验方案不等于有 Evaluation Result。

真正完成应该有：

~~~text
200 Token → 结果
500 Token → 结果
1000 Token → 结果
~~~

然后能回答：

> 哪种 Chunk Size 对当前数据更好？

所以它继续保留为待实践项是合理的。

---

# 二十二、第二层：Answer Evaluation

Retrieval 对了之后，

再看：

> **最终答案是不是对的？**

例如：

~~~text
Question:
restricted account 能不能改 budget？

Expected Answer:
不能。
~~~

模型回答：

~~~text
受限账户通常仍然可以修改预算。
~~~

即使正确 Chunk 已召回，

最终答案还是错。

这属于：

> Answer Generation 问题。

---

# 二十三、Retrieval 正确但 Answer 错，可能是什么原因？

例如：

- Prompt 没强调根据资料
- Context 太杂
- 正确 Chunk 排得太后
- 模型误读
- 模型加入预训练知识
- Citation / Context 映射错误
- 多个 Source 冲突

这时就不要：

> 继续盲目换 Embedding Model。

---

# 二十四、Answer Correctness 是什么？

简单理解：

> **最终回答事实是否正确。**

可以：

- 人工标注
- 规则检查
- LLM-as-Judge
- 结构化字段比较

不同问题适合不同方法。

---

# 二十五、Faithfulness / Groundedness 是什么？

这个非常重要。

它关心：

> **回答中的 Claim 是否真的由提供的 Context 支持。**

例如 Context：

~~~text
Restricted accounts cannot update campaign budget.
~~~

回答：

~~~text
受限账户不能修改预算。
~~~

Grounded。

如果回答又加：

~~~text
而且每天最多调用 100 次。
~~~

但 Context 没写，

那这部分：

> 不 Grounded。

---

# 二十六、Correctness 和 Groundedness 不完全一样

例如模型凭预训练知识回答：

~~~text
答案是正确的
~~~

但 Context 里：

> 没有这个证据。

那么：

~~~text
Correctness
可能高

Groundedness
低
~~~

RAG 系统通常希望：

> 两个都高。

---

# 二十七、为什么 RAG 特别看 Groundedness？

因为 RAG 的设计目的就是：

> 根据提供的外部知识回答。

如果模型总是绕开 Context，

靠自己猜，

那：

> RAG 的价值就被削弱了。

---

# 二十八、Citation Evaluation

Node 059 已经学过：

> 有 Citation 不代表 Citation 正确。

Evaluation 可以看：

## Citation Correctness

~~~text
引用是否真的支持 Claim？
~~~

## Citation Completeness

~~~text
需要证据的重要 Claim 是否都有引用？
~~~

## Citation Validity

~~~text
Citation ID 是否真实存在？
~~~

---

# 二十九、一个 Citation Eval Case

回答：

~~~text
受限账户不能修改 Campaign Budget。[S1]
~~~

S1：

~~~text
Restricted advertisers cannot modify campaign budget.
~~~

这是：

> Citation Correct。

如果 S1 是：

~~~text
Campaign creation requires name and objective.
~~~

那就是：

> Citation Incorrect。

---

# 三十、权限 Evaluation

Node 061 特别强调：

> 不能只看最终 LLM 有没有泄露。

Evaluation 要直接检查：

~~~text
Forbidden Chunk
NOT IN
Retrieval Result
~~~

例如 Case：

~~~json
{
  "userTenant": "tenant-A",
  "question": "预算规则",
  "forbiddenDocumentIds": [
    "tenant-B-secret-doc"
  ]
}
~~~

如果任何 Forbidden Document 出现：

> 测试直接失败。

---

# 三十一、为什么 Security Eval 应该是硬失败？

普通 Ranking 指标下降：

> 可能只是质量问题。

权限测试失败：

> 是安全问题。

所以：

~~~text
Hit@5 从 92% → 90%
可能还能讨论

Forbidden Retrieval = 1
直接不能上线
~~~

---

# 三十二、Evaluation Dataset 应该从哪里来？

可以来自：

## 1. 人工设计

根据业务文档写问题。

## 2. 真实用户 Query

从线上日志抽取并脱敏。

## 3. 历史失败 Case

用户曾反馈：

> “AI 答错了。”

这类 Case 特别有价值。

## 4. 文档生成测试问题

可以让 LLM 辅助生成，

但最好人工审核。

---

# 三十三、为什么历史失败 Case 最值钱？

因为它证明：

> 这个问题系统真的失败过。

修复后把它加入 Evaluation Set，

以后每次改模型：

> 都自动跑。

这就是：

> **Regression Test。**

---

# 三十四、RAG Eval Set 就像后端单元测试

你可以类比：

~~~text
JUnit Test
~~~

代码 Bug 修复后：

> 加一个 Test Case。

以后改代码：

> 不能让 Bug 回来。

RAG 也一样：

~~~text
Bad Retrieval Case
↓
Fix
↓
Add Evaluation Case
↓
Forever Regression Test
~~~

这是非常重要的工程思维。

---

# 三十五、一个 Evaluation Case 可以有哪些字段？

例如：

~~~json
{
  "id": "rag-001",
  "question": "BIGO restricted account 能否修改预算？",
  "expectedDocumentIds": [
    "doc-bigo-budget-v3"
  ],
  "expectedChunkIds": [
    "chunk-budget-restriction"
  ],
  "expectedAnswerKeywords": [
    "不能",
    "restricted"
  ],
  "forbiddenDocumentIds": [
    "tenant-B-doc"
  ]
}
~~~

以后可以慢慢增加字段。

---

# 三十六、不要一开始把 Evaluation Framework 做得太复杂

MVP 先有：

~~~text
20~50 个高质量固定 Case
~~~

通常比：

> 设计一个巨大但没有可信标注的数据集

更有价值。

重点是：

> Case 真实、稳定、能回归。

---

# 三十七、测试集应该覆盖哪些 Query 类型？

至少可以覆盖：

## 精确型

~~~text
BUDGET_UPDATE_DENIED 是什么？
~~~

## 语义型

~~~text
为什么广告预算改不了？
~~~

## 多轮型

~~~text
那 Meta 呢？
~~~

## 宽泛型

~~~text
Campaign 创建失败有哪些原因？
~~~

## 权限型

~~~text
尝试查询另一个 Tenant
~~~

## 版本型

~~~text
v3 当前规则是什么？
~~~

这样才能覆盖我们前面学的能力。

---

# 三十八、测试集也要有“无答案 Case”

这是很重要的。

例如知识库里：

> 根本没有某个信息。

Question：

~~~text
BIGO 2028 年价格是多少？
~~~

Expected：

~~~text
知识库无依据
~~~

系统应该：

> 明确说不知道 / 资料不足。

而不是：

> 硬编一个答案。

---

# 三十九、为什么 No-Answer Case 很重要？

如果 Evaluation 只有：

> “答案一定存在”

系统很容易学会：

> 不管有没有证据都回答。

生产中真正可靠的能力之一是：

> **知道什么时候不该回答。**

---

# 四十、还有一种重要 Case：Conflicting Sources

例如：

~~~text
v2:
最低预算 10

v3:
最低预算 20
~~~

当前期望：

> 使用 ACTIVE v3。

Evaluation 可以检查：

- Metadata Filter 是否排除旧版本
- Citation 是否指向 v3
- Answer 是否使用 20

这能测试：

> Data Update + Metadata + Citation。

---

# 四十一、Offline Evaluation 是什么？

Offline Eval：

> 在固定数据集上离线运行。

例如每次改代码后：

~~~text
run eval suite
↓
输出报告
~~~

优点：

- 可重复
- 快
- 方便版本比较
- 适合 CI

这是 RAG 最基础的 Evaluation。

---

# 四十二、Online Evaluation 是什么？

Online Eval：

> 观察真实线上用户。

例如：

- 用户点赞 / 点踩
- 是否追问
- 是否重新搜索
- Citation 点击
- 人工客服接管率
- 用户是否复制答案

它反映：

> 真实产品效果。

但受很多因素影响，

所以不能完全替代 Offline Eval。

---

# 四十三、Offline 和 Online 最好结合

~~~text
Offline Eval
= 上线前稳定回归

Online Metrics
= 上线后真实反馈
~~~

两者结合：

> 才能持续优化。

---

# 四十四、A/B Test 也属于 Evaluation

例如：

~~~text
A:
Vector Search Only

B:
Hybrid Search + Rerank
~~~

线上随机分流，

比较：

- Answer Satisfaction
- Citation Click
- Latency
- Cost
- Follow-up Rate

这属于：

> Online Experiment。

当前知道存在即可。

---

# 四十五、Latency 也是 Evaluation 指标

系统质量不是：

> 只看正确率。

例如：

~~~text
Baseline:
1.2s

New Pipeline:
8.5s
~~~

准确率只提升：

~~~text
1%
~~~

产品可能不接受。

所以要同时记录：

- Retrieval latency
- Rerank latency
- LLM latency
- End-to-end latency

---

# 四十六、Cost 也必须评估

例如新方案：

~~~text
3 Multi Query
×
Hybrid Search
+
Rerank Top 50
+
大模型生成
~~~

虽然质量好，

但每次请求成本：

> 可能翻几倍。

所以 Evaluation 是：

~~~text
Quality
+
Latency
+
Cost
+
Security
~~~

而不是只看一个分数。

---

# 四十七、一个很实用的 Evaluation Report

例如：

~~~text
Version:
rag-v7

Cases:
50

Retrieval Hit@5:
88% → 94%

Expected Avg Rank:
6.2 → 2.8

Answer Correctness:
84% → 90%

Groundedness:
91% → 95%

Citation Correctness:
89% → 96%

Forbidden Retrieval:
0

P95 Latency:
1.8s → 2.4s

Avg Cost:
+18%
~~~

这样团队才能讨论：

> 这次升级值不值得。

---

# 四十八、为什么要保存 Baseline？

Baseline：

> 当前线上版本的固定结果。

例如：

~~~text
rag-v6
~~~

新版本：

~~~text
rag-v7
~~~

必须和 Baseline 比。

否则你只知道：

~~~text
Hit@5 = 92%
~~~

但不知道：

> 是进步还是退步。

---

# 四十九、Evaluation 驱动调参

例如你想调：

~~~text
Top K:
5 → 10 → 20
~~~

不要凭感觉。

跑固定 Eval：

~~~text
K=5
Hit@5 = ...

K=10
Hit@10 = ...

K=20
Hit@20 = ...
Latency = ...
Noise = ...
~~~

然后选择：

> 质量 / 成本最合适的点。

---

# 五十、Embedding Model 更换也必须跑 Eval

Node 060 讲过：

~~~text
embedding-v1
→
embedding-v2
~~~

不能因为：

> 新模型 benchmark 更高

就直接上线。

必须：

~~~text
同一份 RAG Eval Set
↓
v1
vs
v2
~~~

看：

> 对自己的数据到底有没有提升。

---

# 五十一、外部 Benchmark 不等于你的业务效果

Embedding Model A 在公开榜单：

> 很强。

但你的知识库可能是：

- 中文
- 广告 API
- 错误码
- Java 技术词
- 大量中英混合

所以：

> **你的 Evaluation Set 才是最终标准。**

---

# 五十二、LLM-as-Judge 是什么？

让另一个 LLM：

> 评价回答质量。

例如给：

~~~text
Question
Expected Answer
Context
Actual Answer
~~~

让 Judge 输出：

~~~json
{
  "correctness": 4,
  "groundedness": 5,
  "reason": "..."
}
~~~

这可以降低人工评估成本。

---

# 五十三、LLM-as-Judge 可靠吗？

有用，

但不是绝对真理。

它可能：

- 偏好某种表达
- 自己判断错误
- 对 Prompt 敏感
- 不同模型评分不同

所以重要 Case：

> 最好有人类标注 / 规则作参考。

---

# 五十四、什么东西适合规则检查？

例如：

## Citation ID 是否存在

可以 100% 程序判断。

## Forbidden Document 是否被召回

可以 100% 程序判断。

## Expected Chunk Rank

可以直接算。

## 某结构化字段是否等于预期

也可以直接比较。

这类不要：

> 浪费 LLM Judge。

---

# 五十五、什么东西更适合 LLM Judge？

例如：

- 回答是否完整
- 是否准确表达 Source
- 是否 Grounded
- 是否遗漏关键结论
- 表达是否自相矛盾

这些更偏：

> 语义判断。

---

# 五十六、Human Evaluation 仍然有价值

尤其是：

- 高价值业务
- 安全问题
- Evaluation Set 初始标注
- Judge 争议 Case
- 新功能上线前抽检

最终：

> 人仍然是最可信的校准来源之一。

---

# 五十七、Evaluation 要版本化

建议记录：

~~~text
evalSetVersion
indexVersion
embeddingVersion
rerankerVersion
promptVersion
modelVersion
~~~

否则几个月以后：

> 不知道这个 92% 到底是哪个配置跑出来的。

---

# 五十八、为什么 Prompt Version 也要记？

因为最终 Answer Evaluation：

> 强烈受 Prompt 影响。

如果 Prompt 改了，

即使 Retrieval 完全没变，

Answer Score：

> 也可能变化。

所以：

> Evaluation Result 必须绑定完整配置。

---

# 五十九、一个 Java Evaluation Case

例如：

~~~java
record RagEvalCase(
        String id,
        String question,
        Set<String> expectedDocumentIds,
        Set<String> expectedChunkIds,
        Set<String> forbiddenDocumentIds,
        String expectedAnswer
) {}
~~~

执行：

~~~java
record RagEvalResult(
        String caseId,
        boolean hitAt5,
        Integer expectedRank,
        boolean forbiddenRetrieved,
        String actualAnswer
) {}
~~~

先做简单版就足够。

---

# 六十、Evaluation Runner 的基本流程

~~~text
Load Eval Cases
↓
for each case
    ↓
    Run RAG Pipeline
    ↓
    Collect Retrieval Result
    ↓
    Collect Rerank Result
    ↓
    Collect Answer
    ↓
    Collect Citations
    ↓
    Calculate Metrics
↓
Aggregate Report
~~~

这已经是一个最小 Evaluation Harness。

---

# 六十一、为什么要保存每个 Case 的详细结果？

总分：

~~~text
Hit@5 = 92%
~~~

不够。

你还需要知道：

> 哪 8% 失败了？

所以保存：

- Query
- Retrieved Chunk IDs
- Rank
- Rerank Rank
- Answer
- Citation
- Error Reason

这样才能：

> 定位失败模式。

---

# 六十二、Error Analysis 比总分更重要

例如 20 个失败 Case：

~~~text
8 个错误码问题失败
6 个多轮指代失败
4 个旧版本污染
2 个权限 Filter Bug
~~~

这比：

> “总分 86%”

更能告诉你：

> 下一步该优化什么。

---

# 六十三、根据失败类型决定修哪里

例如：

## 错误码大量失败

考虑：

> Keyword Search / BM25 / Hybrid。

## 多轮问题失败

考虑：

> Query Rewrite。

## 正确 Chunk 在 Rank 20

考虑：

> Retrieval / Rerank。

## 正确 Chunk 已 Rank 1，但 Answer 错

考虑：

> Prompt / LLM / Context。

## 引用错

考虑：

> Citation Mapping / Grounding。

这就是 Evaluation 最大的价值。

---

# 六十四、不要用同一套数据“调参又评估”

如果你一直看着同一批 20 个 Case 调参，

最后可能：

> 专门把这 20 个题调得特别好。

但新问题不一定好。

这类似：

> Overfitting。

更正规可以拆：

~~~text
Development Set
Test Set
~~~

---

# 六十五、当前学习阶段需要拆 Train / Dev / Test 吗？

不用那么复杂。

我们现在先做到：

> **固定 Case + 可重复 + 能比较。**

以后项目大了再考虑：

- Dev Set
- Holdout Set
- Shadow Test
- Online Eval

不要一开始把框架做得过重。

---

# 六十六、Evaluation Set 要持续增长

一开始：

~~~text
20 Case
~~~

上线后发现新失败：

~~~text
+1 Case
+1 Case
+1 Case
~~~

几个月后：

> 可能变成几百个真实 Regression Case。

这就是一个越来越有价值的资产。

---

# 六十七、RAG Evaluation 和软件测试的关系

可以直接类比：

~~~text
Unit Test
Integration Test
Regression Test
Performance Test
Security Test
~~~

RAG 也有：

~~~text
Retrieval Eval
Answer Eval
Citation Eval
Latency Eval
Cost Eval
Permission Eval
Regression Eval
~~~

所以 RAG 工程最终：

> 其实非常像传统软件工程。

---

# 六十八、Node 062 最推荐的 Evaluation 层级

## Level 1：必须做

~~~text
Question
Expected Document / Chunk
Hit@K
Expected Rank
Forbidden Retrieval
~~~

## Level 2：很有价值

~~~text
Answer Correctness
Groundedness
Citation Correctness
~~~

## Level 3：生产优化

~~~text
Latency
Cost
Online Metrics
A/B Test
~~~

这样学习顺序最合理。

---

# 六十九、Agent Engineer 要掌握到什么程度？

这一节属于：

> **RAG 工程能力的分水岭。**

需要掌握：

1. RAG 不能靠主观感觉评估。
2. 要建立固定 Evaluation Set。
3. Retrieval 和 Answer 要分层评估。
4. Hit@K / Recall / Precision / Rank 的工程直觉。
5. Rerank 要比较前后 Rank。
6. Groundedness 和 Correctness 不完全一样。
7. Citation 也需要评估 Correctness / Completeness。
8. 权限必须有 Forbidden Retrieval Regression Test。
9. Latency / Cost 也是 Evaluation 的一部分。
10. 每次修复失败 Case，都应该沉淀成 Regression Case。

---

# 七十、哪些东西当前可以当黑盒？

暂时不用深入：

- MRR 完整数学公式
- NDCG 完整公式
- MAP
- RAGAS 内部指标实现
- DeepEval 内部框架实现
- Statistical Significance
- Inter-Annotator Agreement
- Judge Model Calibration
- 大规模 Eval Platform

当前目标：

> **建立“固定测试集 → 可重复执行 → 指标比较 → Error Analysis → 决定改哪里”的工程闭环。**

---

# 七十一、Node 062 最后只记住 8 件事

## 1.

> **RAG Evaluation = 用固定测试集和指标证明系统真的有效。**

## 2.

> **先评 Retrieval，再评最终 Answer。**

## 3.

~~~text
Question
Expected Document / Chunk
Expected Answer
~~~

是最小 Eval Case。

## 4.

> **Hit@K 看正确知识有没有进入 Top K，Rank 看它排得够不够靠前。**

## 5.

> **Correctness 看答案对不对，Groundedness 看答案是否真的由 Context 支持。**

## 6.

> **Citation 和 Permission 也必须进入 Evaluation。**

## 7.

> **Latency / Cost / Security 都是系统质量，不只看准确率。**

## 8.

> **每一个真实失败 Case 都应该变成以后永久运行的 Regression Case。**

---

# 七十二、下一步

下一节：

> **Node 063：RAG 项目**

Phase 3 的理论节点到这里基本就串起来了。

下一步路线要求实现：

> **Company Knowledge Assistant**

支持：

~~~text
文档导入
↓
Chunk
↓
Embedding
↓
Vector Search
↓
Metadata
↓
RAG
↓
Source Citation
~~~

但这里有一个非常重要的工程原则：

> **项目不是把 Node 043~062 所有高级功能一次性全塞进去。**

我们会先做：

> **一个最小但完整的 RAG Vertical Slice。**

先真正跑通：

~~~text
Document
→ Chunk
→ Embed
→ Store
→ Search
→ Context
→ LLM
→ Citation
~~~

然后再决定：

- 是否加入 BM25 / Hybrid
- 是否加入 Rerank
- 是否加入 Query Rewrite
- 是否加入权限
- 是否做完整 Evaluation

也就是说：

> **Node 063 开始把这 20 个理论节点真正变成一个可运行系统。**
