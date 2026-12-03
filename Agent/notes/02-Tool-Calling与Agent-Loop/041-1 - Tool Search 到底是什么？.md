# Node 041：Tool Search 到底是什么？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：核心理论 + 工程扩展篇  
> 学习定位：解决一个很现实的问题：**如果 Agent 有几十个、几百个甚至上千个 Tool，难道每次都把所有 Tool Definition 全部塞给模型吗？**  
> 本篇核心：**Tool Search 的本质，是先从完整 Tool Library 中检索出少量最相关的候选 Tool，再把这些候选暴露给模型做最终选择。**  
> 本篇边界：重点学习 Tool Search / Tool Discovery / Dynamic Tool Loading、Candidate Tools、Top-K、Recall / Precision、权限过滤，以及 Tool Search 与 RAG / MCP 的区别；不展开向量数据库底层算法、Embedding 训练和复杂 Reranker。  
> 前置要求：已经理解 Tool Definition、Tool Description、Tool Selection、Agent Loop、Tool Context。

---

# 一、为什么需要 Tool Search？

前面的 Demo 里 Tool 很少：

```text
queryCampaign
queryBudget
queryMetrics
```

每次把全部 Tool Definition 发给模型没有问题。

但真实系统可能有：

```text
广告 Tool
财务 Tool
CRM Tool
邮件 Tool
日历 Tool
搜索 Tool
文件 Tool
GitHub Tool
数据库 Tool
审批 Tool
...
```

总共可能：

```text
300 个 Tool
500 个 Tool
甚至更多
```

如果每次都把全部 Tool Definition 塞给模型，会出现：

```text
Context 变大
Token 成本增加
Tool Selection 难度增加
相似 Description 冲突
维护复杂
```

所以需要 Tool Search。

---

# 二、本篇最重要的一句话

> **Tool Search = 先找 Tool，再让模型选 Tool。**

不是：

```text
User
↓
LLM
↓
从 500 个 Tool 中直接选择
```

而是：

```text
User
↓
Tool Search
↓
找出 5～20 个候选 Tool
↓
LLM
↓
从候选 Tool 中选择
```

---

# 三、为什么 Tool 太多会增加 Context？

一个 Tool Definition 通常有：

```text
name
description
parameters
JSON Schema
```

假设一个 Tool 平均 200 Tokens。

300 个 Tool：

```text
300 × 200 = 60,000 Tokens
```

用户问题可能只有几十个 Token。

结果变成：

```text
用户问题很短
Tool Definitions 却占满 Prompt
```

而 Agent Loop 每一轮还可能再次发送这些 Tool。

---

# 四、Tool 越多，模型一定越强吗？

不一定。

如果只有：

```text
queryCampaign
queryBudget
```

模型非常容易选。

但如果有：

```text
queryCampaign
queryCampaignByName
queryCampaignMetrics
queryCampaignBudget
queryCampaignHistory
queryCampaignAudit
queryCampaignConfig
queryCampaignTargeting
...
```

再加几百个其他 Tool，

模型可能：

```text
选错
混淆
犹豫
```

所以：

> **更多 Tool 不一定提高能力，反而可能降低 Tool Selection Accuracy。**

---

# 五、最简单的 Tool Search 例子

系统中有 300 个 Tool。

用户：

```text
帮我看看 campaign 123 昨天表现怎么样。
```

Tool Search 先找出：

```text
queryCampaign
queryMetrics
queryBudget
queryAccount
```

只把这几个候选 Tool 给模型。

然后模型最终可能选择：

```text
queryCampaign
queryMetrics
```

这就是：

```text
大工具库
↓
小候选集
↓
模型最终选择
```

---

# 六、Tool Search 和 Tool Selection 不一样

这两个概念一定要分开。

## Tool Search

负责：

```text
从完整 Tool Library
找出一批相关候选 Tool
```

## Tool Selection

负责：

```text
模型从候选 Tool 中
决定真正调用哪个
```

所以：

```text
Tool Search
= Candidate Generation

Tool Selection
= Final Decision
```

---

# 七、Tool Library / Tool Registry 是什么？

可以把系统所有 Tool 注册在：

```text
Tool Registry
```

例如：

```text
queryCampaign
queryBudget
queryMetrics
sendEmail
createCalendarEvent
searchDocument
queryInvoice
updateOrder
...
```

每个 Tool 除了执行代码，还可以带 Metadata。

---

# 八、Tool Metadata 可以有什么？

例如：

```text
name
description
category
tags
domain
readOnly
write
riskLevel
parallelSafe
requiresApproval
requiredPermissions
version
```

Tool Search 最常利用：

```text
name
description
category
tags
domain
```

Tool Runtime 还可以利用：

```text
readOnly
riskLevel
requiredPermissions
parallelSafe
```

---

# 九、最简单的 Tool Search：关键词匹配

用户：

```text
campaign 123 每日预算多少？
```

Tool：

```text
queryBudget
tags = [campaign, budget, spend, ads]
```

看到：

```text
campaign
budget
```

就可以得到较高相关分数。

优点：

```text
简单
便宜
可解释
容易 Debug
```

---

# 十、关键词搜索的问题

用户可能说：

```text
这个广告每天最多花多少钱？
```

没有出现：

```text
budget
```

但语义其实就是预算。

简单关键词可能漏掉：

```text
queryBudget
```

于是就会考虑语义搜索。

---

# 十一、Semantic Tool Search

可以把：

```text
Tool name + description + tags
```

转成 Embedding。

用户问题也转成 Embedding。

再比较：

```text
Semantic Similarity
```

这样：

```text
“每天最多花多少钱”
```

也可能匹配：

```text
queryBudget
```

这就是：

```text
Semantic Tool Search
```

---

# 十二、Tool Search 为什么和 RAG 很像？

两者流程都可能是：

```text
内容 → Embedding
查询 → Embedding
↓
相似度搜索
↓
Top-K
↓
给模型
```

所以工程形态确实很像。

---

# 十三、Tool Search 和 RAG 的本质区别

RAG 搜索：

```text
Document
Knowledge
Chunk
```

目的是：

```text
给模型补知识
```

Tool Search 搜索：

```text
Tool Definition
Executable Capability
```

目的是：

```text
告诉模型当前能执行什么动作
```

一句话：

> **RAG 找“知识”，Tool Search 找“能力”。**

---

# 十四、为什么这个区别很重要？

RAG 找到：

```text
广告预算规则文档
```

模型可以：

```text
读
理解
回答
```

Tool Search 找到：

```text
updateCampaignBudget
```

模型可能：

```text
真的修改预算
```

所以 Tool Search 直接涉及：

```text
Capability Exposure
权限
安全
风险
```

---

# 十五、Tool Search 的一个完整基础流程

```text
User Query
↓
Search Tool Registry
↓
Top-K Candidate Tools
↓
Permission Filter
↓
Tenant / Availability Filter
↓
LLM
↓
Tool Selection
↓
Validation
↓
Execution
```

---

# 十六、Candidate Tools 是什么？

Candidate Tools 就是：

> **当前这一轮真正暴露给模型看的 Tool 子集。**

例如系统总共有：

```text
500 Tools
```

但当前 Candidate Set 只有：

```text
queryCampaign
queryMetrics
queryBudget
```

模型只需要面对这三个。

---

# 十七、模型不需要每次知道系统所有能力

这是一个很重要的认知。

模型不是每一轮都必须知道：

```text
系统全部 500 个 Tool
```

只需要知道：

```text
当前任务最可能需要的能力
```

所以：

```text
Relevant Tools
```

通常比：

```text
All Tools
```

更有价值。

---

# 十八、Tool Search 其实也是 Context Engineering

Tool Definition 本身就是：

```text
LLM Context
```

的一部分。

Tool Search 在解决：

> **当前这一轮，到底应该让模型看到哪些 Tool？**

所以可以理解成：

```text
Context Engineering for Tools
```

---

# 十九、Top-K 是什么？

Search 通常不会把所有匹配结果都返回。

可能：

```text
Top 5
Top 10
Top 20
```

这个 K 就是：

```text
Top-K
```

---

# 二十、K 太小的问题

假设：

```text
Top-K = 3
```

真正需要的：

```text
queryBudget
```

排名第 4。

那么：

```text
模型根本看不到它
```

后面的 LLM 再聪明也没用。

这叫：

```text
Retrieval Miss
```

---

# 二十一、K 太大的问题

如果：

```text
Top-K = 100
```

虽然不容易漏 Tool，

但又会：

```text
增加 Context
增加 Token
增加 Selection Noise
```

所以：

```text
K
```

需要平衡。

---

# 二十二、Recall 是什么？

这里可以简单理解成：

> **真正需要的 Tool 有没有被 Search 找出来。**

用户真正需要：

```text
queryBudget
```

Candidate Set 中有：

```text
queryBudget
```

说明这次 Recall 成功。

---

# 二十三、Precision 是什么？

简单理解：

> **Search 找出来的候选里，有多少是真的相关。**

例如候选 10 个：

```text
2 个相关
8 个无关
```

Precision 就比较差。

---

# 二十四、Tool Search 理想目标

希望：

```text
Recall 高
+
Precision 高
```

也就是：

```text
真正需要的 Tool 不漏
无关 Tool 尽量少
```

---

# 二十五、Tool Description 再次变得重要

Node 028 学 Tool Description 时，

关注的是：

```text
LLM 会不会选对 Tool
```

到了 Tool Search，

Description 还可能影响：

```text
Search 能不能召回 Tool
```

所以 Description 同时影响：

```text
Retrieval
+
Selection
```

---

# 二十六、Tool Name 和 Tags 也很重要

例如：

```text
queryCampaignBudget
```

显然比：

```text
doThing2
```

更容易被搜索和理解。

Tags：

```text
[campaign, budget, spend, ads]
```

也可以帮助召回。

---

# 二十七、Category / Domain 有什么用？

例如 Tool 分成：

```text
Ads
Finance
CRM
Email
Calendar
Files
```

用户问题明显属于：

```text
Ads
```

可以先：

```text
筛 Ads
```

再在 Ads Tools 中 Search。

这种叫：

```text
Hierarchical Search
分层搜索
```

---

# 二十八、Tool Search 不只是相关性搜索

搜索到一个 Tool 后，还要考虑：

```text
当前用户有没有权限？
当前 tenant 是否启用？
Tool 是否可用？
风险策略是否允许？
版本是否正确？
```

所以最终 Candidate Set 往往来自：

```text
语义相关性
+
Application Policy
```

---

# 二十九、为什么权限过滤非常重要？

假设用户没有：

```text
CAMPAIGN_DELETE
```

Search 却找到了：

```text
deleteCampaign
```

即使 Runtime 最后还能拒绝，

更好的设计也是：

```text
根本不要把无权限 Tool 暴露给模型
```

减少：

```text
错误选择
Prompt Noise
安全暴露
```

---

# 三十、Search 和 Security 的职责不要混

可以记：

> **Search 决定“相关不相关”，Security 决定“能不能用”。**

例如：

```text
deleteCampaign
```

可能高度相关，

但没有权限：

```text
仍然不能进入最终 Candidate Set
```

---

# 三十一、Node 040 的 Tool Context 在这里也能发挥作用

Tool Search 可以利用 Application Context：

```text
tenantId
permissions
enabledFeatures
environment
```

做过滤。

例如：

```text
Tenant A
只接入 Google Ads
```

那么：

```text
Meta Ads Tools
```

就没必要暴露。

---

# 三十二、Tool Search 和 Dynamic Tool Loading

Tool Search 负责：

```text
哪些 Tool 相关？
```

Dynamic Tool Loading 负责：

```text
把这些相关 Tool 真正加载进当前 Agent Runtime
```

两者经常一起使用。

---

# 三十三、Tool Discovery 是什么？

Tool Discovery 比 Tool Search 更宽。

它解决：

```text
系统有哪些 Tool？
Tool 在哪里？
Tool Metadata 是什么？
Tool 当前可不可用？
```

而 Tool Search 更关注：

```text
当前任务需要哪些 Tool？
```

---

# 三十四、四个概念可以这样区分

```text
Tool Registry
→ 存所有 Tool

Tool Discovery
→ 发现系统有哪些 Tool

Tool Search
→ 找当前任务相关 Tool

Dynamic Tool Loading
→ 把相关 Tool 加载进当前 Agent
```

---

# 三十五、Tool Search 和 MCP 的关系

后面我们会专门学 MCP。

MCP 可以让外部系统标准化提供：

```text
Tools
Resources
Prompts
```

但即使通过 MCP 接入了：

```text
500 个 Tools
```

你仍然可能需要：

```text
Tool Search
```

所以：

> **MCP 解决“能力怎么标准化接进来”，Tool Search 解决“这么多能力里当前该给模型看哪些”。**

---

# 三十六、MCP 不会自动解决 Tool Too Many

即使 Tool 全来自 MCP：

```text
500 Tools
```

你仍然不能默认：

```text
全部塞给 LLM
```

所以两者是：

```text
互补
```

不是替代。

---

# 三十七、Tool Search 和 Connector / Plugin

例如系统接了：

```text
Gmail
Calendar
GitHub
Notion
Drive
```

每个 Connector 又有很多 Tool。

可以先做：

```text
Connector Routing
```

找到：

```text
Calendar + Gmail
```

再从内部选具体 Tool。

---

# 三十八、这开始接近 Capability Routing

例如用户：

```text
看看明天下午有没有空，
然后给张三发邮件。
```

系统先识别：

```text
Calendar
Email
```

再找到：

```text
checkAvailability
sendEmail
```

这就是：

```text
Capability Routing
```

---

# 三十九、Tool Search 可以让 LLM 做吗？

可以。

例如：

```text
先只给模型几个 Tool Categories
↓
模型选择 Ads
↓
Application 再加载 Ads Tools
```

这属于：

```text
LLM-based Routing
```

---

# 四十、LLM Router 的优缺点

优点：

```text
语义理解强
灵活
```

缺点：

```text
多一次 LLM Call
增加成本
增加延迟
Router 本身也可能选错
```

所以不一定每个系统都需要。

---

# 四十一、Tool Search 也可以完全由 Application 做

例如：

```text
Rule
Keyword
Embedding
Category
Permission Filter
```

都在 Application 侧完成。

然后只把最终 Candidate Tools 给 LLM。

---

# 四十二、一个常见思路

```text
Rule Filter
↓
Semantic Search
↓
Top-K
↓
LLM Final Selection
```

也就是：

```text
Application 先缩小空间
LLM 再做更复杂的语义选择
```

---

# 四十三、为什么 Search 和 Selection 分层很合理？

Search 擅长：

```text
从大规模集合快速找候选
```

LLM 擅长：

```text
在少量候选中理解复杂意图
```

所以两者各做擅长的事情。

---

# 四十四、Tool Search 会不会漏 Tool？

会。

而且这是最重要的风险之一。

真正需要：

```text
queryBudget
```

但 Search 没召回。

那么模型候选里根本没有这个 Tool。

---

# 四十五、Retrieval Error 和 Selection Error

要区分：

## Retrieval Error

```text
正确 Tool 根本没进 Candidate Set
```

## Selection Error

```text
正确 Tool 已经在 Candidate Set
但 LLM 选错了
```

两者调试方式完全不同。

---

# 四十六、为什么必须记录 Candidate Set？

如果 Agent 调错 Tool，

你首先应该问：

```text
当时模型到底看到了哪些 Tool？
```

如果正确 Tool 根本不在候选中：

```text
不是模型 Selection 的问题
```

而是：

```text
Tool Search 的问题
```

---

# 四十七、Tool Search 的 Trace 可以记录什么？

例如：

```text
userQuery
searchQuery
candidateTools
candidateScores
filterReason
finalCandidateTools
selectedTool
```

这样出现问题时非常容易定位。

---

# 四十八、Score 是什么？

语义 Search 可能给每个 Tool 一个相关分数：

```text
queryBudget      0.92
queryMetrics     0.81
queryCampaign    0.74
sendEmail        0.08
```

然后取 Top-K。

---

# 四十九、Score 高不等于可以执行

例如：

```text
deleteCampaign = 0.97
```

但当前用户没有 Delete 权限。

那仍然应该过滤。

所以：

```text
Relevance Score
≠
Permission
```

---

# 五十、Tool Search 和 Agent Role

例如：

```text
Campaign Analyst Agent
```

可能只拥有：

```text
Read Tools
```

而：

```text
Campaign Operator Agent
```

才拥有：

```text
Write Tools
```

可以先按 Role 裁剪 Tool Library，

再做 Search。

---

# 五十一、Role-based Tool Set

例如：

```text
Analyst
→ 50 个 Read Tools

Operator
→ 80 个 Read/Write Tools
```

用户问题来了以后，

再从这 50 / 80 个里面：

```text
Top-K Search
```

可以减少搜索空间。

---

# 五十二、是不是所有 Agent 都需要 Tool Search？

不是。

如果只有：

```text
5 个 Tool
```

甚至 10～20 个清晰 Tool，

Token、准确率都没问题：

```text
直接全部暴露
```

完全合理。

---

# 五十三、什么时候值得考虑 Tool Search？

当出现：

```text
Tool 数量明显增加
Tool Definition 占很多 Token
相似 Tool 经常选错
不同 tenant 可用 Tool 不同
Connector 很多
Tool 会动态安装 / 卸载
```

Tool Search 才真正开始有收益。

---

# 五十四、不要过早优化

我们现在的学习 Agent：

```text
queryCampaign
queryBudget
queryMetrics
```

Tool 很少。

所以当前根本没有必要：

```text
接 Vector DB
做 Embedding Index
写 Reranker
```

本 Node 建立认知即可。

---

# 五十五、本 Node 推荐什么实验？

建议：

```text
轻量本地模拟
```

准备几个 Tool Metadata：

```text
queryCampaign
queryBudget
queryMetrics
sendEmail
createCalendarEvent
searchDocument
queryInvoice
deleteCampaign
```

写一个简单的：

```text
Keyword / Tags Search
```

---

# 五十六、Case A：广告预算

Query：

```text
campaign 123 每天预算多少？
```

Expected Candidates：

```text
queryBudget
queryCampaign
queryMetrics
```

其中：

```text
queryBudget
```

排名最高。

---

# 五十七、Case B：邮件

Query：

```text
给张三发一封邮件
```

Expected：

```text
sendEmail
```

而：

```text
queryBudget
```

不应该成为高相关候选。

---

# 五十八、Case C：权限过滤

Query：

```text
删除 campaign 123
```

Search 命中：

```text
deleteCampaign
```

但当前：

```text
permissions = CAMPAIGN_READ
```

Expected：

```text
deleteCampaign
被过滤
```

---

# 五十九、Case D：相似 Tool

Tools：

```text
queryCampaign
queryCampaignMetrics
queryCampaignBudget
```

Query：

```text
campaign 123 昨天表现怎么样？
```

Expected：

```text
queryCampaignMetrics
```

排名更高。

---

# 六十、最小 Java 结构

例如：

```java
record ToolMetadata(
        String name,
        String description,
        Set<String> tags
) {}
```

然后：

```java
List<ToolMetadata> search(
        String query,
        List<ToolMetadata> tools
)
```

根据关键词命中数量排序。

---

# 六十一、为什么第一版关键词搜索就够？

因为目标不是：

```text
实现最强 Tool Search
```

而是亲眼看到：

```text
完整 Tool Library
↓
Search
↓
Candidate Tools
↓
LLM
```

这条链路。

---

# 六十二、以后可以怎么升级？

需要时再从：

```text
Keyword
```

升级：

```text
Embedding
Hybrid Search
Rerank
LLM Router
```

---

# 六十三、Hybrid Search 是什么？

简单理解：

```text
Keyword Search
+
Semantic Search
```

关键词擅长：

```text
精确 Name / Tag 命中
```

语义搜索擅长：

```text
同义表达
自然语言理解
```

组合起来通常更稳。

---

# 六十四、Rerank 是什么？

第一阶段：

```text
快速召回 Top 20
```

第二阶段：

```text
更精细排序
```

最后：

```text
Top 5
```

这就是：

```text
Rerank
```

---

# 六十五、Tool Search 的最大工程风险：变成新黑盒

如果最后只看到：

```text
模型没调用正确 Tool
```

却不知道：

```text
候选 Tool 为什么是这些
```

那非常难排查。

所以 Tool Search 一定要：

```text
可观测
```

---

# 六十六、Search Debug 最好打印什么？

例如：

```text
Query:
campaign 123 每日预算

queryBudget      0.92 KEEP
queryMetrics     0.70 KEEP
deleteCampaign   0.62 FILTER_PERMISSION
sendEmail        0.10 DROP
```

这样一眼能看到：

```text
Search 和 Filter 做了什么
```

---

# 六十七、Tool Search 和 Evaluation

以后可以评估：

```text
Recall@K
Precision@K
Tool Selection Accuracy
End-to-End Task Success
```

Tool Search 最重要的一个指标就是：

```text
Recall@K
```

---

# 六十八、Recall@K 是什么？

例如：

```text
K = 5
```

真正需要的 Tool：

```text
queryBudget
```

如果它进入：

```text
Top 5
```

这次召回成功。

大量真实测试中成功比例：

```text
Recall@5
```

---

# 六十九、为什么 End-to-End Task Success 仍然最重要？

即使 Tool Search：

```text
Recall 很高
```

模型仍可能：

```text
Selection 错
```

Tool 也可能：

```text
执行失败
```

所以最后仍要看：

```text
整个用户任务是否完成
```

---

# 七十、AI 时代这一节真正要掌握什么？

你现在不需要会写向量数据库。

真正要掌握：

```text
什么时候 Tool 太多？
为什么不能全部塞给模型？
Search 和 Selection 区别是什么？
RAG 和 Tool Search 区别是什么？
为什么权限过滤必须独立？
什么时候值得引入 Tool Search？
```

---

# 七十一、以后看 AI 生成的 Tool Search 方案，要检查什么？

至少检查：

```text
系统是不是只有几个 Tool 却过度设计？

候选 Tool 怎么召回？

真正需要的 Tool 会不会漏？

权限过滤在哪里？

tenant 是否隔离？

Tool Description 是否适合搜索？

Top-K 为什么取这个值？

Candidate Set 是否有 Trace？

Search Miss 和 Selection Error 能否区分？
```

---

# 七十二、最容易犯的错误 1：Tool 多就全部塞给模型

Context 大不代表模型更聪明。

---

# 七十三、最容易犯的错误 2：只看相关性，不看权限

高相关但无权限：

```text
仍然不能暴露
```

---

# 七十四、最容易犯的错误 3：Top-K 太小

可能漏掉真正需要的 Tool。

---

# 七十五、最容易犯的错误 4：Top-K 太大

重新增加：

```text
Context
Noise
Selection Difficulty
```

---

# 七十六、最容易犯的错误 5：Description 太抽象

Search 和 LLM 都难判断。

---

# 七十七、最容易犯的错误 6：没有 Candidate Trace

最后无法判断：

```text
Search 错
还是 LLM 选错
```

---

# 七十八、最容易犯的错误 7：过早上向量数据库

只有 5 个 Tool，

却先搞：

```text
Embedding
Vector DB
Reranker
```

维护成本可能远大于收益。

---

# 七十九、回头看整个 Phase 2

现在整个 Tool Calling 与 Agent Loop 阶段已经串起来：

```text
Tool Definition
↓
Schema
↓
Dispatcher
↓
Full Tool Call
↓
Multiple Tools
↓
Tool Description
↓
Validation / Error
↓
Tool Result
↓
Read / Write
↓
Permission
↓
Human Approval
↓
Idempotency
↓
Agent Loop
↓
Termination
↓
Loop Detection
↓
Parallel Tool Call
↓
Tool Context
↓
Tool Search
```

从这里能看到：

> **我们已经从“怎么调用一个函数”，走到了“怎么构建一个最小 Agent Runtime”。**

---

# 八十、为什么下一步应该做综合项目？

因为单点知识已经很多了。

继续一直学孤立概念，收益开始下降。

更适合把：

```text
Tool Calling
Dispatcher
Result
Loop
Termination
Permission
Context
Multiple Tools
```

串起来。

---

# 八十一、下一步：Node 042 Campaign Assistant V1

下一 Node 是：

```text
Node 042：Campaign Assistant V1
```

可以包含：

```text
queryCampaign
queryMetrics
queryBudget
queryAccount
```

用户：

```text
帮我看看 campaign 123 最近表现怎么样。
```

Agent：

```text
理解问题
↓
选择 Tool
↓
查询真实/模拟业务数据
↓
根据 Observation 决定下一步
↓
Final Answer
```

---

# 八十二、项目中不需要强行使用 Tool Search

这一点很重要。

Campaign Assistant V1 只有几个 Tool。

因此：

```text
Tool Search
```

完全可以暂时只保留设计认知。

不应该为了：

```text
“Node 041 学过了”
```

就强行接：

```text
Vector DB
Embedding
Search Index
```

工程上：

> **知道什么时候不需要一个技术，同样重要。**

---

# 八十三、本篇必须记住的 15 个结论

1. **Tool Search 是先从完整 Tool Library 找候选，再让模型做最终 Tool Selection。**

2. **Tool Search 和 Tool Selection 不是同一个阶段。**

3. **Tool 太多会增加 Context、Token 成本和 Tool Selection 难度。**

4. **Candidate Tools 是当前这一轮真正暴露给模型的 Tool 子集。**

5. **RAG 搜索知识，Tool Search 搜索可执行能力。**

6. **Tool Search 本质上也是一种 Context Engineering。**

7. **Top-K 太小容易漏 Tool，太大会增加噪音。**

8. **Recall 关注正确 Tool 有没有被找出来。**

9. **Precision 关注候选里有多少真正相关。**

10. **Tool Name、Description、Tags、Category 都可以成为 Search 信号。**

11. **相关性高不等于有权限执行。**

12. **Tool Search 和 MCP 是互补关系。**

13. **Candidate Set 必须可观测，否则无法区分 Search Error 和 Selection Error。**

14. **Tool 少时完全可以不使用 Tool Search。**

15. **Node 041 标志着我们开始从单个 Tool 管理进入 Tool Ecosystem 管理。**

---

# 八十四、自测

## 问题 1

为什么不能把 500 个 Tool Definition 每次都给模型？

你应该能够回答：

> 因为会增加 Context 和 Token 成本，同时增加模型在相似 Tool 之间选择的难度和噪音。

---

## 问题 2

Tool Search 和 Tool Selection 有什么区别？

你应该能够回答：

> Tool Search 从完整工具库中召回候选 Tool；Tool Selection 是模型在候选 Tool 中决定真正调用哪个。

---

## 问题 3

Tool Search 和 RAG 有什么区别？

你应该能够回答：

> RAG 搜索知识内容，用来补充模型信息；Tool Search 搜索可执行能力，用来决定当前应该向模型暴露哪些 Tool。

---

## 问题 4

为什么 Search 到 Tool 后还要权限过滤？

你应该能够回答：

> 语义相关只代表它可能有用，不代表当前用户有权限执行。安全边界必须独立由 Application 控制。

---

## 问题 5

Top-K 太小和太大分别有什么问题？

你应该能够回答：

> 太小可能漏掉真正需要的 Tool；太大则增加 Context、Token 和 Selection Noise。

---

## 问题 6

为什么 Candidate Set 要记录？

你应该能够回答：

> 为了排查错误到底发生在 Search 阶段还是 LLM Selection 阶段。

---

## 问题 7

系统只有 5 个 Tool，需要向量 Tool Search 吗？

你应该能够回答：

> 通常不需要。Tool Search 应该为实际的工具规模、Token 成本和选择准确率问题服务，而不是为了架构复杂度而引入。

---

# 八十五、本篇完成标准

你应该能够画出：

```text
User Query
↓
Tool Search
↓
Candidate Tools
↓
LLM
↓
Tool Selection
↓
Execution
```

并解释：

```text
为什么 Tool 太多会出问题？
Search 和 Selection 有什么区别？
RAG 和 Tool Search 有什么区别？
为什么权限过滤不能省？
什么时候应该用 Tool Search？
什么时候完全不需要？
```

---

# 八十六、本 Node 的停止点

当前只学：

```text
Tool Library
↓
Search
↓
Top-K Candidate Tools
↓
Permission / Context Filter
↓
LLM Selection
```

暂时不深入：

```text
HNSW
向量数据库底层索引
Embedding 模型训练
Learning-to-Rank
复杂 Reranker
分布式 Tool Registry
```

---

# 八十七、下一步：Node 042

下一节不再只是一个独立理论点，而是：

```text
Node 042：Campaign Assistant V1
```

这是 Phase 2 的综合项目。

目标：

> **第一次把整个 Tool Calling 阶段的知识真正组合成一个可以运行、可以观察、可以解释的 Agent。**

---

# 本篇一句话总结

> **Tool Search 的本质，是把“完整工具库”与“当前模型真正需要看到的候选工具集”分开：Application 先根据任务、权限和运行环境缩小能力范围，再让 LLM 在小而相关的候选集中做最终 Tool Selection。**

---

## 学习记录

- 理论阅读日期：2026-12-03
- 理论学习状态：已读完
- Tool Search 本地实验：按用户决定跳过
- 跳过原因：当前学习项目的 Tool 数量很少，全部提供给模型仍然清晰，暂时没有引入关键词搜索、Embedding、Top-K 或 Rerank 的实际需求
- 已建立的认知：Tool Search 负责从完整 Registry 找到候选集合，Tool Selection 负责让模型在候选集合中做最终选择，权限过滤必须发生在暴露能力之前或同时发生
- 是否达到完成标准：理论范围完成，Recall、Precision、Candidate Trace 和 Dynamic Tool Loading 尚未通过代码验证，后续仅在 Node 042 项目确有需要时补齐
