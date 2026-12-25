# AI Agent 学习进度

> 这里记录当前实际学习状态。
>
> Node 表示知识节点，不对应自然日。
>
> - `README.md`：说明这个 Agent 学习区怎么使用
> - `Agent Engineer 循序渐进学习路线.md`：记录完整学习路线
> - `progress.md`：只记录当前学到哪里
>
> 完整路线以 `Agent Engineer 循序渐进学习路线.md` 为准。

---

## 当前状态

```text
状态：🟡 学习中
阶段：Phase 4 / Memory / Context / State
当前节点：Node 073 - State Persistence
当前笔记：073-1 已生成，待阅读与理解；072-1 阅读情况待确认；071-1 阅读情况待确认；070-1 阅读情况待确认；069-1 阅读情况待确认；068-1 阅读情况待确认；067-1 阅读情况待确认；064-1、065-1 已再次重写，064-1～066-1 阅读情况待确认。Node 062 待确认理解，Node 063 RAG 项目暂缓。Node 050 实验和 Node 042 World Archive 仍保留。

主项目：projects/agent-learning-lab
项目状态：保留为长期 Agent 实验项目

暂缓项目：projects/world-archive
项目状态：最小 Maven CLI 骨架；JSON 示例数据已准备，Tool 与 Agent Loop 留待共同学习实现

阶段项目：projects/smart-text-analyzer
项目状态：核心功能已完成，按用户决定停止继续开发；不追加 Retry、项目级 Token Usage 或 Evaluation 功能

主要语言：Java
主要后端框架：Spring Boot（既有阶段项目）；World Archive V0.1 不引入框架
当前 Provider：阿里云百炼 Model Studio
当前主模型：qwen3.8-max
API 风格：OpenAI-compatible
```

---

## 当前阶段进度

### Phase 1：LLM 应用开发基础

- ✅ Node 008：第一次调用模型 API
- ✅ Node 009：Message 模型（阅读、代码学习与必做实验完成）
- ✅ Node 010：System Prompt（学习与两阶段正常实测完成；新增本地模拟待执行）
- ✅ Node 011：Prompt 基础（阅读讲解与两阶段正常实测完成；新增本地模拟待执行）
- ✅ Node 012：Few-shot（理论理解完成，不单独安排 Java 实验）
- ✅ Node 013：Structured Output（理论阅读完成，不单独安排 Java 实验）
- ✅ Node 014：JSON Schema（理论阅读、User Schema 练习与修正，按用户确认收尾）
- ✅ Node 015：Java DTO 与 Structured Output（理论、真实正常链路与两个本地坏数据样本完成）
- ✅ Node 016：Streaming（默认/Debug 正常实测与讲解完成；新增本地模拟待执行）
- ✅ Node 017：模型参数（理论阅读完成，不单独安排参数实验）
- ✅ Node 018：模型选择（理论阅读完成，不单独安排跨模型实验）
- ✅ Node 019：Context Engineering（理论阅读与五组实验完成）
- ✅ Node 020：LLM API 异常（理论阅读与五组实验完成）
- 🟡 Node 021：第一阶段项目（核心实践已完成，按用户决定提前收尾）
  - 已完成 Smart Text Analyzer 的 Spring Boot + Qwen 核心调用链路、Structured Output、DTO 解析、参数校验、统一响应与全局异常处理
  - 按用户决定停止继续开发；未完成路线要求的至少 10 个固定 Evaluation Case 与最小回归验证，不标记为完整完成

### Phase 2：Tool Calling 与 Agent Loop

- ✅ Node 022：Tool Calling 是什么（理论阅读完成）
- ✅ Node 023：Tool Definition（理论阅读完成）
- ✅ Node 024：参数 Schema（理论阅读完成）
- ✅ Node 025：Tool Dispatcher（理论阅读、最小实现与本地实验完成）
- ✅ Node 026：第一次完整 Tool Call（理论学习和真实 API 实验完成）
- ✅ Node 027：多个 Tools（理论学习和真实 API 实验完成）
- ✅ Node 028：Tool Description 设计（理论学习和对比实验完成）
- ✅ Node 029：Tool 参数校验（理论学习和本地实验完成）
- ✅ Node 030：Tool Error（理论学习和本地实验完成）
- ✅ Node 031：Tool Result 设计（理论学习完成，独立 Demo 主动跳过）
- ✅ Node 032：Read Tool 与 Write Tool（理论学习完成，独立 Demo 主动跳过）
- ✅ Node 033：权限（理论学习和本地实验完成）
- ✅ Node 034：Human Approval（理论学习和本地实验完成）
- ✅ Node 035：幂等性（理论学习和本地实验完成）
- ✅ Node 036：Agent Loop（理论阅读完成，最小 Agent Runtime 实验跳过）
- ✅ Node 037：Termination Condition（理论阅读完成，本地模拟跳过）
- ✅ Node 038：无限循环（理论阅读完成，Loop Detection 实验跳过）
- ✅ Node 039：并行 Tool Call（理论阅读完成，真实模型与并行实验跳过）
- ✅ Node 040：Tool Context（理论阅读完成，独立实验跳过，复用 Node 033 相关证据）
- ✅ Node 041：Tool Search（理论阅读完成，本地搜索实验跳过）
- 🟡 Node 042：Tool Agent 项目（World Archive V0.1，骨架已搭建，核心待实践；2026-12-07 起暂缓，后续继续）

> Phase 1 为阶段性收尾：Node 021 的核心项目实践已完成，但固定 Case / 回归验证主动跳过。Phase 2 的理论节点 022～041 已完成；Node 042 项目仍未完成，目前按用户学习兴趣先进入 Phase 3。

### Phase 3：RAG

- ✅ Node 043：为什么需要 RAG
  - 已读完 `043-1 - 为什么需要 RAG？.md`
  - 已理解 RAG 本身不是数据库，而是“检索外部知识 → 放入 Context → LLM 根据资料生成回答”的整体机制
  - 已进一步澄清 RAG 与 Tool Calling 的相似点与区别，以及为什么不是所有知识都强制通过 RAG 获取
  - Node 042 不因进入 RAG 学习而视为完成，World Archive 后续继续
- ✅ Node 044：RAG 全流程
  - 已读完 `044-1 - RAG 全流程到底是怎么跑起来的？.md`
  - 已理解 RAG 的两条主链路：Indexing（把原始知识加工成可检索形式）与 Retrieval / Query Pipeline（用户提问时检索相关知识并构造 Context）
  - 已进一步澄清 Embedding、Vector Store、Retrieval、Query Processing 的位置，以及“哪些应用工程知识应掌握、哪些底层算法可暂时视为黑盒”
- ✅ Node 045：Embedding
  - 已读完 `045-1 - Embedding 到底是什么？.md`
  - 已理解 Embedding Model 是已训练好的模型，负责将文本映射到固定维度的向量空间
  - 已进一步理解“语义相近 → 向量接近”来自模型训练出的表示能力，而不是数字本身天然有语义；模型内部训练算法当前按 Agent Engineer 学习边界视为黑盒
- ✅ Node 046：向量
  - 已读完 `046-1 - Vector（向量）到底是什么？.md`
  - 已理解 Vector 是 Embedding 生成的数学表示 / 语义坐标，而不是存储系统本身
  - 已进一步区分 Vector 与 Vector Store / Vector Database：前者是被存储和比较的向量数据，后者负责保存 Vector、Chunk 与 Metadata 并提供检索能力
- ✅ Node 047：Cosine Similarity
  - 已读完 `047-1 - Cosine Similarity（余弦相似度）到底在衡量什么？.md`
  - 已理解余弦相似度主要衡量向量方向 / 夹角关系，Embedding Model 负责产生有语义结构的向量空间，Cosine Similarity 只负责数学测量
  - 已理解 Similarity / Distance / Score、Top-K 与 Threshold 的基本区别，并知道相似度高不等于答案正确率高
- ✅ Node 048：Vector Database
  - 已读完 `048-1 - Vector Database 到底是什么？.md`
  - 已理解 Vector / Vector Store / Vector Database 的区别，以及向量数据库在 RAG 中承担 Store / Index / Similarity Search / Filter / Top-K 的基础设施角色
  - 已理解 ANN / Vector Index 的必要性，但 HNSW / IVF / PQ 等底层算法继续按 Agent Engineer 学习边界视为黑盒
- ✅ Node 049：Chunking
  - 已读完 `049-1 - Chunking 到底是什么？.md`
  - 已理解 Chunking 是把大文档拆成可独立检索知识单元的过程，并掌握 Chunk 太大 / 太小的主要问题
  - 已理解 Chunk Size、Overlap、Semantic Chunking，以及语义完整性、检索精确度、Context Noise 与 Token Cost 之间的权衡
- 🟡 Node 050：Chunk Size 实验
  - 已生成 `050-1 - Chunk Size 实验.md`
  - 已准备 200 / 500 / 1000 Token 三组对照实验方案，要求固定文档、Embedding Model、Top-K、Overlap 与 Query Set，只改变 Chunk Size
  - 当前状态：实验方案已准备但尚未实际运行；按用户当前学习节奏暂缓，不标记完成，Hit / Rank / Completeness / Noise / Context Tokens 等结果仍待实测
- ✅ Node 051：Metadata
  - 已读完 `051-1 - Metadata 到底是什么？.md` 并进入下一节点
  - 已理解 Metadata 是附着在 Chunk 上的结构化信息，可用于 Filter、Permission、Version、Citation、Update/Delete 与 Debug
  - 已理解 Metadata 与 Embedding 的职责不同：前者提供精确结构化约束，后者负责语义表示
- ✅ Node 052：Metadata Filter
  - 已读完 `052-1 - Metadata Filter 到底是什么？.md` 并进入下一节点
  - 已理解 Filter 与 Vector Search 的分工：Filter 负责结构化精确约束，Similarity 负责候选相关性排序
  - 已理解业务 Filter 与权限 Filter 的区别，以及 tenantId / permission 等安全条件必须来自可信 Application Context
  - 已理解 Pre-filter / Post-filter 的基本概念，以及 Filter 过严可能降低 Recall、影响最终 Top K 数量
- ✅ Node 053：Top K
  - 已读完 `053-1 - Top K 到底是什么？.md` 并进入下一节点
  - 已理解 Top K 是按相关性排序后保留前 K 个结果；K 太小容易漏召回，K 太大容易增加 Context Noise
  - 已理解 Top K 与 Chunk Size、Prompt Token、Latency、Cost、Similarity Threshold、Metadata Filter、Rerank 和 Evaluation 的关系
- ✅ Node 054：Keyword Search
  - 已读完 `054-1 - Keyword Search 到底是什么？.md` 并进入下一节点
  - 已理解 Vector Search 负责语义匹配，Keyword Search / BM25 负责词面匹配，两者是互补关系
  - 已理解 TF / IDF / BM25 的应用工程直觉、Inverted Index 的基本作用，以及错误码、ID、API 名、字段名、专有名词等精确 Token 为什么更适合关键词检索
- ✅ Node 055：Hybrid Search
  - 已读完 `055-1 - Hybrid Search 到底是什么？.md` 并进入下一节点
  - 已理解 Vector Search + BM25 的多路召回、去重与 Fusion，以及 Semantic Signal / Lexical Signal 的互补关系
  - 已理解不同 Retrieval 的原始 Score 通常不能直接比较，Score Fusion 往往需要 Normalization，Rank Fusion / RRF 更关注排名；并区分 Hybrid Search 与 Rerank 的职责
- ✅ Node 056：Query Rewrite
  - 已读完 `056-1 - Query Rewrite 到底是什么？.md` 并进入下一节点
  - 已理解 User Query 与 Retrieval Query 可以不同，多轮对话中的省略 / 指代可以结合必要 Chat History 改写成 Standalone Query
  - 已理解 Rewrite 只能补上下文、不能编造事实，并区分 Query Rewrite、Metadata Filter、Multi Query 与 Rerank 的职责
- ✅ Node 057：Multi Query
  - 已读完 `057-1 - Multi Query 到底是什么？.md` 并进入下一节点
  - 已理解一个问题可以生成多个不同搜索角度的 Query，通过多路 Retrieval 提高 Recall
  - 已理解 Merge / Deduplicate、Query Drift、并行 Retrieval、Noise / Latency / Cost，以及 Multi Query 与 Hybrid Search / Fusion / Rerank 的组合关系
- ✅ Node 058：Rerank
  - 已读完 `058-1 - Rerank 到底是什么？.md` 并进入下一节点
  - 已理解 Retrieval 面向海量数据快速召回、Rerank 面向少量候选精细排序，以及 Retrieve Top N → Rerank → Final Top K 的两阶段检索
  - 已理解 Retrieval 更偏 Recall、Rerank 更偏 Precision；Reranker 无法救回未召回 Chunk，并掌握 Embedding / Cross-Encoder 直觉、Latency / Cost 与权限边界
- ✅ Node 059：Source Citation
  - 已读完 `059-1 - Source Citation 到底是什么？.md` 并进入下一节点
  - 已理解 Citation 必须基于真实 Source Metadata，而不是让 LLM 自由生成文档名、页码或 URL
  - 已理解 documentId / chunkId / page / section / url 需要从 Indexing 贯穿 Retrieval / Rerank / Context Builder，并掌握 Citation Mapping、Validation、Grounding 与权限边界
- ✅ Node 060：RAG 数据更新
  - 已读完 `060-1 - RAG 数据更新到底怎么做？.md` 并进入下一节点
  - 已理解 Source 更新后 Chunk / Vector / Metadata / Keyword Index 必须同步，以及 Stale Chunk、Content Hash、Upsert、旧 Chunk 清理、Version / Index State 与最终一致性
  - 已理解 Embedding Model / Chunking Strategy 变化通常需要 Reindex，并建立 Build New Index → Evaluation → Atomic Switch → Rollback 的迁移思路
- ✅ Node 061：RAG 权限
  - 已读完 `061-1 - RAG 权限到底怎么做？.md` 并进入下一节点
  - 已理解 Permission Filter 必须发生在 Retrieval 之前，不能依赖 Prompt 约束 LLM “不要泄露”
  - 已理解 tenantId / userId / role / permission 必须来自可信 Application Context，并覆盖 Multi Query / Hybrid / Rerank / Citation / Cache / Log 的完整权限边界
- 🟡 Node 062：RAG Evaluation
  - 已生成 `062-1 - RAG Evaluation 到底怎么做？.md`
  - 当前状态：笔记已准备，待用户阅读、提问与确认理解
  - 重点理解固定 Evaluation Set、Retrieval / Answer 分层评估、Hit@K / Recall / Precision / Rank 的工程直觉，以及 Groundedness、Citation、Permission、Latency / Cost 和 Regression Case

- ⏸️ Node 063：Company Knowledge Assistant（RAG 项目暂缓，未完成）

### Phase 4：Memory / Context / State

- 🟡 Node 064：History 与 Memory
  - 已再次重写 [064-1 - History 与 Memory 到底有什么区别？.md](notes/04-Memory-Context-State/064-1%20-%20History%20与%20Memory%20到底有什么区别？.md)
  - 待阅读与理解，追踪跨请求的历史存储与记忆取回、输入组装及执行状态，掌握会话和权限隔离
- 🟡 Node 065：Short-term Memory
  - 已再次重写 [065-1 - Short-term Memory 如何保留最近 N 条消息？.md](notes/04-Memory-Context-State/065-1%20-%20Short-term%20Memory%20如何保留最近%20N%20条消息？.md)
  - 待阅读与理解，重点掌握短期记忆作用范围、消息窗口滑动、数据库与队列方案、重试及完整工具交互边界
- 🟡 Node 066：Token Window Memory
  - 已生成 [066-1 - Token Window Memory 到底怎么做？.md](notes/04-Memory-Context-State/066-1%20-%20Token%20Window%20Memory%20%E5%88%B0%E5%BA%95%E6%80%8E%E4%B9%88%E5%81%9A%EF%BC%9F.md)
  - 阅读情况待确认，重点掌握 Token 预算拆分、完整交互组的选择、最终请求成本核算与超限处理
- 🟡 Node 067：Summary Memory
  - 已生成 [067-1 - Summary Memory 到底怎么做？.md](notes/04-Memory-Context-State/067-1%20-%20Summary%20Memory%20%E5%88%B0%E5%BA%95%E6%80%8E%E4%B9%88%E5%81%9A%EF%BC%9F.md)
  - 待阅读与理解，重点掌握摘要与近期原文组合、摘要覆盖边界、滚动更新、证据保留和信息漂移处理

- 🟡 Node 068：Long-term Memory
  - 已生成 [068-1 - Long-term Memory 到底是什么？.md](notes/04-Memory-Context-State/068-1%20-%20Long-term%20Memory%20到底是什么？.md)
  - 待阅读与理解；重点掌握跨会话记忆、写入与取回、作用范围、更新及隔离。Java 示例尚未运行。

- 🟡 Node 069：Semantic Memory
  - 已生成 [069-1 - Semantic Memory 到底是什么？.md](notes/04-Memory-Context-State/069-1%20-%20Semantic%20Memory%20到底是什么？.md)
  - 待阅读与理解；重点掌握事实建模、来源、作用范围、冲突与时效，以及与 Semantic Search 的区别。Java 示例尚未运行。

- 🟡 Node 070：Episodic Memory
  - 已生成 [070-1 - Episodic Memory 到底是什么？.md](notes/04-Memory-Context-State/070-1%20-%20Episodic%20Memory%20%E5%88%B0%E5%BA%95%E6%98%AF%E4%BB%80%E4%B9%88%EF%BC%9F.md)
  - 待阅读与理解；重点掌握历史事件与当前状态的区别、事件来源、时间区间、执行结果不确定性、operationId 与 eventId、权限及历史审批边界。Java 21 示例实际运行，12 项本地检查通过，未调用真实模型或平台。

- 🟡 Node 071：Working Memory
  - 已生成 [071-1 - Working Memory 到底是什么？.md](notes/04-Memory-Context-State/071-1%20-%20Working%20Memory%20%E5%88%B0%E5%BA%95%E6%98%AF%E4%BB%80%E4%B9%88%EF%BC%9F.md)
  - 待读与理解；重点掌握任务工作信息与消息窗口、Context、Agent State 的区别，任务隔离、可信观察更新、未知结果与零值、结果关联、任务结束后的记忆生命周期。Java 21 示例实际运行，15 项检查通过，未调用真实模型、数据库或广告平台。

- 🟡 Node 072：Agent State
  - 已生成 [072-1 - Agent State 到底是什么？.md](notes/04-Memory-Context-State/072-1%20-%20Agent%20State%20%E5%88%B0%E5%BA%95%E6%98%AF%E4%BB%80%E4%B9%88%EF%BC%9F.md)
  - 待阅读与理解；重点掌握任务状态与步骤、状态转换、工具请求关联、尝试次数、终止条件及 Agent State / Working Memory / Context / Agent Loop 的关系。Java 21 示例实际运行，21 项检查通过；未调用真实模型、数据库或广告平台。

- 🟡 Node 073：State Persistence
  - 已生成 [073-1 - State Persistence 到底怎么做？.md](notes/04-Memory-Context-State/073-1%20-%20State%20Persistence%20%E5%88%B0%E5%BA%95%E6%80%8E%E4%B9%88%E5%81%9A%EF%BC%9F.md)
  - 待阅读与理解；重点掌握 Checkpoint、恢复语义、外部操作与状态写入的故障窗口、任务重试与幂等、MySQL / Redis 存储选择及并发边界。Java 21 多进程文件实验已运行，四种恢复流程与三种异常快照拒绝验证通过；未接真实数据库、模型或广告平台，未测试断电和分布式故障。

---

## 当前实践

### Node 042：World Archive V0.1

- ✅ 新增独立 Java 21 Maven CLI 项目骨架，沿用 FastJSON2；准备少量虚构 JSON 示例数据
- ⬜ 尚未实现数据加载、查询 Tool、Tool Definition、Dispatcher、LLM Client、Agent Loop 与对话交互链路
- ⬜ 尚未进行 Maven 编译与模型 API 实测；不标记 Node 042 完成
- 本阶段不接数据库、不使用 Spring Boot；项目只服务于当前学习兴趣，不要求贯穿后续 Phase

### Node 035：幂等性

- ✅ 新增 `ToolIdempotencyDemo`，验证无保护重复副作用、相同 Key 结果复用、不同 Key 独立执行和同 Key 不同参数冲突
- ✅ 相同 Key 与相同参数只扣款一次，第二次结果标记 `reused=true`。相同 Key 与不同参数返回 `IDEMPOTENCY_CONFLICT`
- ⬜ 使用单线程进程内 `HashMap`，不代表生产级并发、持久化或事务安全

### Node 034：Human Approval

- ✅ 新增 `HumanApprovalDemo`，验证 PENDING 不执行、APPROVED 执行、REJECTED 阻止和确认后参数绑定
- ✅ Pending Action 确认 `newBudget=500` 后，即使模型重新生成 `5000`，Application 仍只执行已确认的 `500`
- ⬜ 使用进程内对象模拟，未实现持久化、过期、多级审批或前端 Approval UI

### Node 033：Agent Tool 权限

- ✅ 新增 `ToolPermissionDemo`，验证同租户 Read 允许、无 Write 权限拒绝、跨租户拒绝和模型伪造 tenantId 仍拒绝
- ✅ 权限与租户判断只使用 Application 提供的 `UserContext`，模型 arguments 不能覆盖可信身份上下文
- ⬜ 使用固定用户与 Campaign 数据模拟，未接 Spring Security、JWT 或真实权限系统

### Node 032：Read Tool 与 Write Tool

- ✅ 理论阅读完成，已理解 Read Tool 主要观察状态，Write Tool 会产生真实副作用，并需要重新考虑权限、Approval、Retry 与幂等性
- ⏭️ 独立 `ReadWriteToolDemo` 按学习收益主动跳过，重复副作用已在 Node 035 幂等实验中实际观察

### Node 031：Tool Result 设计

- ✅ 理论阅读完成，已理解 Tool Result 应从原始数据中裁剪模型下一步所需的 Relevant、Minimal、Structured、Safe 事实
- ⏭️ 独立 `ToolResultDemo` 按学习收益主动跳过，DTO、Structured Output、Tool Result 回传与 Token 实验已覆盖相同工程基础

### Node 030：Tool Error

- ✅ 新增 `ToolErrorDemo`，使用固定 campaignId 模拟成功、Not Found、Unavailable 和 Timeout
- ✅ `123` 返回 `success=true` 与 `campaignId=123, status=ACTIVE`
- ✅ `404` 归一化为 `NOT_FOUND / retryable=false`，`500` 归一化为 `UNAVAILABLE / retryable=true`，`504` 归一化为 `TIMEOUT / retryable=true`
- ✅ 使用 `ToolExecutionResult` 统一表达成功与失败，并将内部异常映射为对模型安全的错误消息
- ⬜ `retryable` 只记录恢复可能性，本节未实现自动 Retry，也未把 Tool Error Result 回传模型
- ⬜ 错误均为本地固定模拟，未验证真实数据库、下游 API、网络超时或写操作执行状态不确定场景

### Node 029：Tool 参数校验

- ✅ 新增 `ToolValidationDemo`，本地验证缺参、类型错误、范围错误、正常参数和业务对象不存在五个 Case
- ✅ `{}`、字符串 ID 和负数 ID 分别在执行 Tool 前得到明确 Validation Error
- ✅ `campaignId=123` 通过校验并执行 Tool，`campaignId=456` 通过结构、类型和范围校验后在 Business Validation 阶段判定对象不存在
- ✅ 明确 Tool Schema 约束模型应该怎样生成参数，Runtime Validation 决定实际参数能否执行，Business Validation 继续检查业务对象与规则
- ⬜ 使用固定 JSON 和本地 `campaignExists()` 模拟，未调用模型、数据库或权限服务

### Node 028：Tool Description 设计

- ✅ 新增 `ToolDescriptionDemo`，保持 Tool Name、Parameters Schema、模型和四个固定问题不变，只对比 CLEAR / VAGUE 两组 Description
- ✅ CLEAR 四个 Case 全部选择正确，Prompt / Completion / Total Token 分别为 `440 / 28 / 468`、`442 / 28 / 470`、`440 / 28 / 468`、`441 / 28 / 469`
- ✅ VAGUE 四个 Case 全部选择正确，Prompt / Completion / Total Token 分别为 `376 / 28 / 404`、`378 / 28 / 406`、`376 / 28 / 404`、`377 / 28 / 405`
- ✅ 两组 Tool Selection 均为 `4 / 4`。本次未观察到 Description 清晰度导致的选择差异，可能因为 Tool Name 语义明确、问题直接且只有两个候选 Tool
- ✅ CLEAR 四组 Prompt Token 合计比 VAGUE 多 `256`，平均每组多 `64`。本实验只记录输入变化，不将其直接解释为固定费用差异
- ⏭️ 按最小实验范围跳过弱化 Tool Name，不为了制造差异同时改变第二个变量
- ⬜ 每个 Case 只调用一次，不能据此判断 Tool Selection 稳定性，也不能得出 Description 不重要的结论
- ⬜ 本实验只观察第一次模型响应，未重复执行已在 Node 026、027 验证过的 Dispatcher、Tool Result 回传和第二次模型请求

### Node 027：多个 Tools

- ✅ 新增 `MultipleToolsDemo`，同时向模型暴露 `queryCampaign` 和 `queryBudget`，并在 Dispatcher 中接入对应 Java 方法
- ✅ Case A：状态问题选择 `queryCampaign`，参数为 `{"campaignId": 123}`，Tool Result 为 `status=ACTIVE`，最终回答状态为 ACTIVE
  - 第一次 Token 为 384 / 28 / 412，第二次 Token 为 440 / 16 / 456
- ✅ Case B：预算问题选择 `queryBudget`，参数为 `{"campaignId": 123}`，Tool Result 为 `dailyBudget=100.00`，最终回答预算为 100.00
  - 第一次 Token 为 384 / 28 / 412，第二次 Token 为 446 / 18 / 464
- ✅ Case C：campaign 456 的预算问题继续选择 `queryBudget`，模型提取 `campaignId=456`，Java 方法、Tool Result 和最终回答均使用 456
  - 第一次 Token 为 384 / 28 / 412，第二次 Token 为 446 / 18 / 464
- ✅ Case D：ArrayList 与 LinkedList 问题没有返回 `tool_calls`，第一次响应以 `finish_reason=stop` 直接回答；程序未执行 Dispatcher，也未发送第二次请求
  - 本次唯一请求 Token 为 383 / 580 / 963
- ✅ 实验后已恢复标准场景 `campaign 123 当前状态`，Maven 编译通过
- ⬜ 每个 Case 只调用一次，不能据此判断 Tool Selection 稳定性或 Token 规律；工具结果仍是本地固定模拟数据
- ⬜ 当前只处理零个或一个 Tool Call，并行 Tool Call、复杂 Description 对比、Tool Error 和 Agent Loop 留待后续节点

### Node 026：第一次完整 Tool Call

- ✅ 新增 `FullToolCallDemo`，使用 Java 21、JDK `HttpClient`、FastJSON2 和百炼 OpenAI-compatible Chat Completions API 跑通单工具完整闭环
- ✅ Case A：用户查询 campaign 123，第一次请求返回 HTTP 200、`finish_reason=tool_calls`、`queryCampaign` 和 `{"campaignId": 123}`；Java 返回 `campaignId=123, status=ACTIVE`，第二次消息顺序为 `[user, assistant, tool]`，第二次请求返回 HTTP 200、`finish_reason=stop` 和 ACTIVE 最终回答
  - 第一次 Token 为 304 / 28 / 332，第二次 Token 为 360 / 17 / 377
- ✅ Case B：保持用户问题和模型 Tool Call 不变，只把 Java Tool Result 改为 `status=PAUSED`，最终回答随之变为 PAUSED，确认最终回答使用了 Tool Result
  - 第一次 Token 为 304 / 28 / 332，第二次 Token 为 361 / 19 / 380
- ✅ Case C：把用户问题改为 campaign 456，模型生成 `{"campaignId": 456}`，Java 执行结果和最终回答均使用 campaign 456
  - 第一次 Token 为 304 / 28 / 332，第二次 Token 为 360 / 17 / 377
- ✅ 实验后已恢复标准场景 `campaign 123 + status=ACTIVE`，Maven 编译通过
- ⬜ 本次未记录耗时；每个 Case 只调用一次，不能据此判断 Token 或耗时规律
- ⬜ 工具结果仍是本地固定模拟数据，未接数据库；多工具、Tool Error、权限、Human Approval、幂等性和 Agent Loop 留待后续节点

### Node 021：Smart Text Analyzer 阶段项目归档

- ✅ 项目核心实践已完成，项目路径：`projects/smart-text-analyzer`
- ✅ 使用 Java 21、Spring Boot 与 Qwen API，完成 `POST /ai/analyze` 的文本分析调用链路
- ✅ 完成 Request / Response DTO、Prompt、Structured Output / JSON Schema 与 FastJSON2 结果解析
- ✅ 完成参数校验、统一响应 `Result` 与全局异常处理
- ✅ 已验证应用能够正常启动，并通过接口获得摘要、分类、情感和关键词结果
- ✅ 已补充 LLM API、超时、网络通信、线程中断等异常分类，以及 JSON 解析失败和未知异常兜底
- ⏭️ 按用户决定停止项目后续开发；不继续实现 `LlmRetryExecutor`
- ⏭️ 未实现项目级 Token Usage 统计功能
- ⏭️ 未准备路线要求的至少 10 个固定 Evaluation Case，也未建立最小回归验证
- ⏭️ 未进行专门的 MockMvc / Mockito 异常测试；不将未执行的测试记为完成

> 该项目作为 Phase 1 的阶段性实践保留，不再作为当前主线持续迭代。后续主线回到 `projects/agent-learning-lab`，进入 Java Tool Calling。

- ✅ 第一轮 Token Usage 对比实验
  - 已通过 Apifox 对比短 / 长 Prompt 与短 / 长回答
  - 已观察 `prompt_tokens`、`completion_tokens` 和 `total_tokens`
- ⬜ Token 切分 / Tokenizer 实验
  - 暂不单独折腾 Tokenizer，后续结合真实需要再做
- ✅ Context Budget / Lost in the Middle 对比实验（Node 019）
  - A 组输入 102 Token，B 组加入无关资料后为 331 Token，两组答案相同。
  - C1 / C2 / C3 分别把目标资料放在开头、中间和结尾，三组均答对，输入均为 331 Token。本次未观察到位置影响答案。
- ✅ 创建 `projects/agent-learning-lab`
  - 最小 Maven Java 21 项目；HttpClient 调用、FastJSON2 解析与错误路径已验证
- ✅ 第一次 Codex 学习协作
  - 已保存两轮 `codex/prompts` 与 `codex/handoffs`
- ✅ 有历史 / 无历史对照实验
  - IDEA 真实运行：A 回答“无法确定”，B 回答“青柠47”；输入 Token 为 32 / 63
- ✅ 自动维护 Chat History
  - 代码、三轮请求 JSON 注释、编译与本地模拟检查已完成
  - IDEA --history 三轮真实成功：发送 1/3/5 条，保存 2/4/6 条；输入 Token 为 28/51/90，完整历史已记录
- ✅ System Prompt 两阶段真实正常调用
  - A/B 输入 Token 为 40/138，输出为 1001/398；完整回答及观察已记录
  - 多轮请求角色为 [system,user] / [system,user,assistant,user]，历史最终四条且不含 System
  - 多轮输入/输出/总 Token 为 70/36/106、134/60/194，两次回答均带 JAVA-REVIEW: 前缀
- ⬜ Node 010 新增本地模拟检查
  - 检查脚本已编写，尚未执行；真实正常调用不代表错误路径已验证
- ✅ Prompt 基础 A/B 与 B/C 真实正常调用
  - 同一代码、固定 user 角色，对比模糊/结构化 Prompt，再观察删除背景与约束调整的效果
  - 两阶段完整消息、原始回答、Token 和模型错误已记录，未将本次 B 覆盖旧 B
- ⬜ Node 011 新增本地模拟检查
  - 代码已编写，尚未执行；不将真实正常调用等同于错误路径验证
- ✅ Few-shot 基础认知
  - 已理解 Zero-shot / One-shot / Few-shot，以及示例属于 Context 而不是训练
  - 已理解示例质量、覆盖、偏差及 Token 成本，Few-shot 不保证优于 Zero-shot
  - 当前不单独做 Few-shot Java/API 实验；真实业务需要时再结合样本集和 Evaluation 验证
- ✅ Structured Output 基础认知
  - 用户已读完 Node 013，理解结构化结果、数据契约以及结构正确不等于事实正确
  - 按笔记安排不单独新增 Java Demo 或 API 实验
- ✅ JSON Schema 基础认知与 User 手写练习
  - 用户已读完 014，并提交 name/string、age/integer 的 User Schema
  - 已指出并修正 required 应与 properties 同级、最外层缺闭合括号的问题；用户确认本节收尾，不再追加其他练习
  - 其余三项建议练习未执行，未运行 Schema 校验器或模型 API，不将这些项目记为已完成
- ✅ Structured Output → Java DTO
  - IDEA 真实 Schema 请求、业务 JSON、FastJSON2 反序列化及四个 getter 输出已完成，三次实际结果分别保留
  - --errors 已在本地执行：缺少 suggestion、非法 riskLevel 均可转 DTO，再由共用字段检查拒绝
  - 非法 JSON / 错误字段类型样本及完整 HTTPS 脚本未执行，未引入完整 Schema 或业务事实校验
- ✅ Streaming 默认 / Debug 真实正常调用
  - 读取 SSE、提取正文增量、实时 print/flush、拼接最终回答、finish / Usage / DONE 均有实际结果与代码路径支撑
  - 默认与 Debug 两次耗时、Token、完整回答分别记录，已保存五类代表事件
- ⬜ Node 016 新增本地模拟检查
  - 九种场景已编写但未运行；读流空闲超时没有单独实现，不记为生产级容错完成

- ✅ 模型参数与模型选择基础认知
  - 用户已读完 017 / 018，按理论学习范围收尾
  - 参数控制生成策略与资源边界；模型选择先筛硬条件，再以业务样本权衡质量、成本、延迟和稳定性
  - 未执行参数对比或跨模型评测，未接入第二个 Provider，也未创建 Provider 抽象

---

## 下一步

> **Node 073：State Persistence**

阅读 073-1，手推 CPA 分析任务在查询前后分别持久化检查点、进程退出、重新加载及恢复的过程，重点理解未确认工具操作的故障窗口、重试与幂等的区别、终止状态和结果一致性、MySQL / Redis 与并发更新边界。下一理论节点为 Node 074「State Version」。Node 064～072 的阅读与理解情况仍待确认。

Node 042 项目、Node 050 实验与 Node 063 项目暂缓，Node 062 笔记仍待确认理解。

---

## 最近进度

### 2026-12-25

- 进入 Node 073，生成 073-1，沿用 CPA 分析案例讲解 State Persistence、Checkpoint、恢复与工具故障窗口。Java 21 文件持久化示例在多个独立进程中运行，四种恢复流程和三种异常快照拒绝验证通过；未接真实模型、数据库或广告平台，用户阅读情况待确认。

- 进入 Node 072，生成 072-1，沿用 CPA 分析案例讲解 Agent State 的字段设计、状态推进、工具结果关联、尝试上限和完成条件。Java 21 单文件示例实际运行，21 项检查通过；未调用真实模型、数据库或广告平台，用户阅读情况待确认。

- 进入 Node 071，生成 071-1，以 CPA 异常分析的多步执行及同一 Session 中的任务隔离为例讲解 Working Memory。Java 21 单文件示例实际运行，15 项检查通过；未调用真实模型、数据库或广告平台，用户阅读情况待确认。

- 进入 Node 070，生成 070-1，以 Campaign 暂停、恢复和跨 Session 历史查询为例讲解 Episodic Memory。Java 21 单文件示例实际运行，12 项检查通过；未调用真实模型、数据库或广告平台，用户阅读情况待确认。

- 已生成 Node 068「Long-term Memory」和 Node 069「Semantic Memory」笔记，分别讲解跨会话记忆与可复用事实的组织方式。两节 Java 示例尚未运行，阅读情况待确认。

- 再次重写 064-1、065-1，延续 066-1、067-1 的教学设计，补充跨请求记忆、History / Memory / Context / State 的职责、消息生命周期、会话隔离、工具交互分组等内容。Java 21 示例已重新运行，输入组装与权限检查、54 次消息后缀及完整组边界检查通过。未调用模型；保持当前节点 Node 067，阅读情况待确认。

- 进入 Node 067，生成 067-1，延续预算校验案例，讲解摘要内容、触发阈值、滚动更新、信息漂移与评估。Java 21 模拟实验已运行，通过覆盖范围、事实更正、调用失败、非法边界和旧版本提交检查；未调用真实模型，阅读进度待确认。

### 2026-12-24

- 进入 Node 066，生成 066-1，延续 Java 编程助手排查预算校验案例。Java 21 实验使用模拟 Token 成本，通过 4,101 种预算下的连续历史后缀对照检查与预算边界检查；未调用模型，阅读进度待确认。

- 重写 064-1 与 065-1，以 Java 编程助手排查预算校验为主线。两个 Java 21 示例已重新运行，验证输入组装和滑动窗口，未调用模型。阅读进度待确认。

- 进入 Node 065，生成 065-1。Java 21 示例已通过 9 种窗口大小下的 54 次写入检查。

- 暂缓 Node 063 RAG 项目，进入 Phase 4，生成 064-1。Java 21 示例已验证四组上下文选择结果，阅读进度待确认。


### 2026-12-15

- 用户完成 Node 061「RAG 权限」的理论学习并进入 Node 062「RAG Evaluation」
- 已生成 `062-1 - RAG Evaluation 到底怎么做？.md`，重点建立固定测试集与“Retrieval → Answer”分层评估思路
- 讲解 Hit@K、Recall / Precision、Expected Rank、MRR / NDCG 的工程直觉，并说明如何分别评估 Query Rewrite、Multi Query、Chunk Size、Rerank 与 Embedding 变更
- 补充 Answer Correctness、Groundedness、Citation Correctness / Completeness、Forbidden Retrieval、安全回归、Latency / Cost、Baseline、LLM-as-Judge 与 Error Analysis
- 当前学习状态切换为 Node 062；下一节点为 Node 063「Company Knowledge Assistant」RAG 项目

### 2026-12-15

- 用户完成 Node 060「RAG 数据更新」的理论学习并进入 Node 061「RAG 权限」
- 已生成 `061-1 - RAG 权限到底怎么做？.md`，核心原则是“无权限数据不能进入 Retrieval Result，更不能进入 LLM Context”
- 重点区分 Security Filter 与 Business Filter，并明确 tenantId / userId / role / permission 必须来自可信 Application Context，不能由用户、前端或 LLM 决定
- 补充 RBAC / ABAC / ACL、Pre-filter、Fail Closed、逻辑 / 物理隔离，以及 Multi Query / Hybrid / Rerank / Citation / Cache / Log 的权限旁路风险
- 当前学习状态切换为 Node 061；下一节点为 Node 062「RAG Evaluation」

### 2026-12-15

- 用户完成 Node 059「Source Citation」的理论学习并进入 Node 060「RAG 数据更新」
- 已生成 `060-1 - RAG 数据更新到底怎么做？.md`，从新增、修改、删除、Embedding / Chunking 变更四类事件解释 RAG Index 生命周期
- 重点讲解 Stale Chunk、Document-level Reindex / Incremental Update、Content Hash、Upsert 与旧 Chunk 清理、Soft / Hard Delete、Version / Status / Indexing State
- 补充 Embedding Migration、双索引 / Blue-Green 切换、最终一致性、幂等 Indexing、Cache Invalidation、Index Freshness SLA 与 Evaluation 后再切换的工程思路
- 当前学习状态切换为 Node 060；下一节点为 Node 061「RAG 权限」

### 2026-12-15

- 用户完成 Node 058「Rerank」的理论学习并进入 Node 059「Source Citation」
- 已生成 `059-1 - Source Citation 到底是什么？.md`，重点解释 Citation 必须绑定真实 Source Metadata，而不是让 LLM 自由生成文档名、页码或 URL
- 串联 documentId / chunkId / source / page / section / url 从 Indexing、Retrieval、Rerank、Context Builder 到最终 Citation Mapping 的完整追溯链路
- 补充 Citation ID（S1 / S2）、Runtime Validation、Citation Grounding / Completeness、权限边界、用户可见字段白名单与 Debug / Evaluation 思路
- 当前学习状态切换为 Node 059；下一节点为 Node 060「RAG 数据更新」

### 2026-12-15

- 用户完成 Node 057「Multi Query」的理论学习并进入 Node 058「Rerank」
- 已生成 `058-1 - Rerank 到底是什么？.md`，重点讲解 Retrieval 与 Rerank 的两阶段职责：前者快速召回、后者精细排序
- 引入 Retrieve Top N → Rerank → Final Top K、Recall / Precision、Bi-Encoder / Cross-Encoder 的应用工程直觉，并强调 Reranker 不能救回未被召回的 Chunk
- 补充 Hybrid Search / Multi Query 后接 Rerank、Rerank Score 与 Retrieval Score 保留、失败降级、Latency / Cost、Chunk Size 与权限 Filter 等工程边界
- 当前学习状态切换为 Node 058；下一节点为 Node 059「Source Citation」

### 2026-12-15

- 用户完成 Node 056「Query Rewrite」的理论学习并进入 Node 057「Multi Query」
- 已生成 `057-1 - Multi Query 到底是什么？.md`，重点解释一个问题如何生成多个不同搜索角度的 Retrieval Query，再分别检索并合并结果以提高 Recall
- 明确区分 Query Rewrite 与 Multi Query：前者把一个 Query 改完整，后者从一个问题生成多个搜索视角；补充 Merge / Deduplicate、重复命中信号、Query Drift 与 Query 数量边界
- 结合 Hybrid Search、Fusion、Top K 与并行 Retrieval 说明 Multi Query 的真实工程形态，并强调它会增加 Noise、Latency、Search QPS 与 Cost
- 当前学习状态切换为 Node 057；下一节点为 Node 058「Rerank」

### 2026-12-15

- 用户完成 Node 055「Hybrid Search」的理论学习并进入 Node 056「Query Rewrite」
- 已生成 `056-1 - Query Rewrite 到底是什么？.md`，重点解释 User Query 与 Retrieval Query 可以不同，以及多轮对话中的省略、指代、承接为什么需要先改写
- 引入 Standalone Query、必要 Chat History、Alias / 术语规范化、Rewrite Gate 等应用工程概念，并强调 Rewrite 只能补上下文、不能编造未知事实
- 明确区分 Query Rewrite、Metadata Filter、Multi Query 与 Rerank 的职责；补充 Original Query / Rewritten Query 日志与 Rewrite Evaluation 的 Debug 思路
- 当前学习状态切换为 Node 056；下一节点为 Node 057「Multi Query」

### 2026-12-15

- 用户完成 Node 054「Keyword Search」的理论学习并进入 Node 055「Hybrid Search」
- 已生成 `055-1 - Hybrid Search 到底是什么？.md`，把 Vector Search 与 BM25 正式组合为多路 Retrieval
- 重点讲解多路召回、去重、Fusion，以及为什么不同 Retrieval 的原始 Score 通常不能直接相加；引入 Score Normalization、Rank Fusion 与 RRF 的应用工程直觉
- 明确区分 Hybrid Search 与 Rerank：前者负责多路召回和融合，后者负责对候选做更精细的重新排序
- 当前学习状态切换为 Node 055；下一节点为 Node 056「Query Rewrite」

### 2026-12-15

- 用户完成 Node 053「Top K」的理论学习并进入 Node 054「Keyword Search」
- 已生成 `054-1 - Keyword Search 到底是什么？.md`，重点解释 Keyword Search 与 Vector Search 的根本区别：前者基于词面 / lexical signal，后者基于语义 / semantic signal
- 用错误码、ID、API 名、字段名、Java 异常名等场景解释为什么 Vector Search 不能完全替代关键词搜索
- TF-IDF 与 BM25 只保留应用工程所需直觉，不要求公式推导；补充 Inverted Index、Tokenizer / Analyzer、Stop Words 等必要概念但不深入底层实现
- 当前学习状态切换为 Node 054；下一节点为 Node 055「Hybrid Search」

### 2026-12-11

- 用户完成 Node 052「Metadata Filter」的理论学习并进入 Node 053「Top K」
- 已生成 `053-1 - Top K 到底是什么？.md`，重点解释 Top K 是按相关性排序后保留前 K 个 Retrieval Result
- 重点说明 K 太小会造成漏召回，K 太大会增加 Context Noise、Prompt Token、Latency 与 Cost；补充 Top K 与 Chunk Size、Similarity Threshold、Metadata Filter 的关系
- 提前引入 Retrieval K / Final Context K 的区别，以及后续 Rerank 常见的“先多召回，再精排后少量送入 LLM”模式
- 当前学习状态切换为 Node 053；下一节点为 Node 054「Keyword Search」

### 2026-12-11

- 用户进入 Node 052「Metadata Filter」；Node 051「Metadata」按当前理论学习范围完成
- 已生成 `052-1 - Metadata Filter 到底是什么？.md`，用 SQL `WHERE` 类比解释 Filter 与 Vector Similarity 的分工
- 重点区分业务相关性 Filter 与安全 / 权限 Filter，并强调 tenantId、userId、permission 等条件必须来自可信 Application Context，而不是 LLM 或用户可控输入
- 补充 Pre-filter / Post-filter、Filter 过严导致 Recall 下降、与 Top K 的关系，以及 Retrieval Debug 时必须检查实际生效的 Filter
- 当前学习状态切换为 Node 052；下一节点为 Node 053「Top K」
### 2026-12-11

- Node 050「Chunk Size 实验」已完成实验方案设计，但 200 / 500 / 1000 Token 的真实 Chunking / Embedding / Retrieval 对比仍未执行；按用户当前学习节奏暂缓，不标记完成
- 用户继续进入下一理论节点，已生成 Node 051「Metadata 到底是什么？」
- 当前学习状态切换为 Node 051；重点掌握 Chunk Metadata 如何支撑 Filter、权限、多租户隔离、版本、Source Citation、数据更新 / 删除与 Debug

### 2026-12-11

- 用户已读完 Node 049「Chunking 到底是什么？」并进入 Node 050「Chunk Size 实验」
- 已生成 `050-1 - Chunk Size 实验.md`，设计 200 / 500 / 1000 Token 三组控制变量实验
- 实验要求固定原始文档、Embedding Model、Similarity Metric、Top-K、Overlap 与 Query Set，只改变 Chunk Size；主要观察 Hit / Rank / Completeness / Noise / Context Tokens
- 当前仅完成实验方案，尚未运行真实 Chunking / Embedding / Retrieval，不记录任何虚构实验结论

### 2026-12-10

- 用户已读完 Node 048「Vector Database 到底是什么？」并进入 RAG 工程质量相关节点
- 已生成 Node 049「Chunking 到底是什么？」；当前学习状态切换为 Node 049
- Node 049 被明确作为 RAG 核心工程节点：重点掌握 Chunk Size、Overlap、Semantic Chunking，以及 Chunk 太大 / 太小对 Embedding、Retrieval、Context Noise 与 Token Cost 的影响
- 下一步 Node 050 将通过 200 / 500 / 1000 Token 对比实验验证 Chunk Size 对检索结果的影响

### 2026-12-10

- 用户已读完 Node 047「Cosine Similarity（余弦相似度）到底在衡量什么？」并进入下一节点
- 已生成 Node 048「Vector Database 到底是什么？」；当前学习状态切换为 Node 048
- Node 048 重点区分 Vector / Vector Store / Vector Database，并用 MySQL 精确查询对比 Vector Similarity Search；ANN / HNSW 等底层索引算法继续按 Agent Engineer 学习边界视为黑盒

### 2026-12-10

- 用户已读完 Node 046「Vector（向量）到底是什么？」并确认理解 Vector 本身不是“存数据的东西”，Vector Store / Vector Database 才是负责保存 Vector、Chunk 与 Metadata 的存储与检索系统
- 已生成 Node 047「Cosine Similarity（余弦相似度）到底在衡量什么？」；当前学习状态切换为 Node 047，重点理解方向 / 夹角、Similarity / Distance、Top-K 与 Threshold

### 2026-12-09

- 用户已读完 Node 045「Embedding 到底是什么？」并进一步追问 Embedding Model 为什么能把“伏特加 / 老白干”这类语义关系映射到数学向量空间
- 已澄清语义关系来自模型训练出的表示能力（Representation Learning），数学向量本身不天然拥有语义；Embedding Model 内部训练细节继续按 Agent Engineer 学习边界视为黑盒
- 已生成 Node 046「Vector（向量）到底是什么？」；当前学习状态切换为 Node 046，重点学习 Vector、Dimension、Distance、Similarity 与最近邻搜索的必要直觉

### 2026-12-07

- 用户当前对 Node 042 项目实践动力较低，决定先暂缓 World Archive，不将 Node 042 标记完成
- 按学习兴趣提前进入 Phase 3 / RAG，生成 Node 043 主笔记「为什么需要 RAG？」
- 用户已读完 Node 043，并进一步讨论 RAG 与 Tool Calling 的相似与差异，以及为什么不应让所有知识都强制走 RAG
- Node 043 按当前理论学习范围完成；已生成并读完 Node 044「RAG 全流程到底是怎么跑起来的？」
- 用户已建立 Indexing / Retrieval 两条链路，并进一步追问 Embedding、Vector Store、Retrieval、Query Processing 以及 RAG 与模型的关系
- 已生成 Node 045「Embedding 到底是什么？」；当前学习状态切换为 Node 045

### 2026-12-04

- 用户决定将 Node 042 的广告助手替换为 World Archive（世界档案馆），采用 Java 21 + Maven + JSON + CLI，不接数据库、不使用 Spring Boot
- 初始化独立项目；后续共同学习与编写 Tool、模型调用和 Agent Loop，暂未验证编译或完整运行链路

### 2026-12-03

- 已加入 036-1「Agent Loop」、037-1「Termination Condition」、038-1「Agent 无限循环」、039-1「并行 Tool Call」、040-1「Tool Context」和 041-1「Tool Search」学习资料
- 用户确认已读完 036～041，按用户决定跳过各节点独立代码与实验。笔记已逐项注明未验证范围，没有把跳过内容记录为已执行
- 用户决定停止继续逐知识点做孤立实验，改为进入 Node 042 Campaign Assistant V1，在项目实现中按需复习和补齐 Agent Loop 相关能力

### 2026-12-02

- 已读完 031～035。031 Tool Result 与 032 Read / Write Tool 按学习收益完成理论学习并主动跳过独立 Demo
- 新增 `ToolPermissionDemo`、`HumanApprovalDemo` 和 `ToolIdempotencyDemo`，权限、审批和幂等性各四个本地 Case 均得到预期结果
- 三个实验未调用模型或外部基础设施，当前进入 Node 036「Agent Loop」准备阶段

### 2026-12-01

- 已学习 027-1，并新增 `MultipleToolsDemo`，完成两个 Tool Definition、两个 Dispatcher 分支和 Direct Answer Path
- 状态、预算、修改 campaignId 和无关问题四个真实 Case 均符合预期。实验后恢复标准场景并通过 Maven 编译，当前进入 Node 028「Tool Description 设计」准备阶段
- 已学习 028-1，并新增 `ToolDescriptionDemo`。CLEAR / VAGUE 各四个真实 Tool Selection Case 均为 `4 / 4`，本次未观察到选择差异
- CLEAR 每组平均多 `64` 个 Prompt Token。实验未弱化 Tool Name，也未重复完整 Tool Calling 闭环，当前进入 Node 029「Tool 参数校验」准备阶段
- 已学习 029-1 和 030-1，并分别新增 `ToolValidationDemo` 与 `ToolErrorDemo`。参数校验五个 Case、Tool Error 四个 Case 均通过本地验证
- 两节均未调用模型或外部基础设施，也未实现自动 Retry。当前进入 Node 031「Tool Result 设计」准备阶段

### 2026-11-30

- 已确认读完 025-1「Tool Dispatcher 到底是什么？」。新增 `ToolDispatcherDemo`，用模拟 Tool Call 验证 Java `switch` 分发
  - 单工具版本中，`queryCampaign` 收到 `{"campaignId": 123}` 后输出 `campaignId=123, status=ACTIVE`。参数为 `{}` 时抛出 `IllegalArgumentException: 缺少参数：campaignId`，工具名为 `unknownTool` 时抛出 `IllegalArgumentException: 未知工具：unknownTool`
  - 加入 `queryBudget` 后，同一份参数在 IDEA 分别跑通两个工具。`queryCampaign` 输出 `campaignId=123, status=ACTIVE`，`queryBudget` 输出 `campaignId=123, dailyBudget=100.00`
  - 缺参和未知工具的日志来自加入第二个工具前的版本。真实模型 API 与结果回传尚未验证，自测尚未确认
- 已学习 026-1 并完成 `FullToolCallDemo`。真实模型返回 `tool_calls`，Java 解析并执行 `queryCampaign`，再以 `role=tool` 回传结果，第二次模型请求生成最终回答
- Case A、修改 Tool Result 的 Case B 和修改 campaignId 的 Case C 均通过。实验后代码恢复为 `campaign 123 + status=ACTIVE`，当前进入 Node 027「多个 Tools」准备阶段

### 2026-11-19

- 已确认读完 022-1「Tool Calling 是什么？」，按理论阅读范围收尾，未单独进行自测验收
- Java Tool Calling 尚未实现，未运行本地模拟或真实 API 实验。下一步准备学习 Node 023「Tool Definition」
- 随后已确认读完 023-1「Tool Definition 到底是什么？」，按理论阅读范围收尾，未单独进行自测验收。下一步准备学习 Node 024「参数 Schema」
- 已确认读完 024-1「Tool 参数 Schema 到底是什么？」，手写 Schema 练习和自测尚未确认。下一步准备学习 Node 025「Tool Dispatcher」

### 2026-11-17

- Smart Text Analyzer 最新项目提交为 `6fa65df`（其他异常处理）；此前已完成 LLM API 调用线程中断异常处理
- 用户决定将 Smart Text Analyzer 收尾，不再继续追加功能；Retry / `LlmRetryExecutor` 不实施
- Node 021 核心项目实践已完成：Spring Boot + Qwen 调用、Structured Output、DTO、参数校验、统一响应与全局异常处理均已落地
- Node 021 路线要求的至少 10 个固定 Evaluation Case 与最小回归验证按用户决定跳过；专门的 MockMvc / Mockito 异常测试也未执行
- 不新增项目级 Token Usage 统计功能；此前 Node 008 的 Token Usage 对比实验记录仍保留，不与项目级统计混为一谈
- Phase 1 阶段性收尾，Node 021 不标记为完整完成；当前学习位置切换至 Phase 2 / Node 022「Tool Calling 是什么」
- 下一步继续使用 Java，在 `projects/agent-learning-lab` 中学习并实现 Tool Calling；Python 仍按原路线安排在 Phase 8，不提前切换

### 2026-11-06

- 已读完 020-1。020-2 的五组实验均得到预期结果，已记录到实验笔记。
- 真实错误模型返回 404 和 model_not_found，程序读出错误正文后结束。
- 本地 429 / 503 等待 300 ms 后各重试一次，第二次返回 200。超时和上下文过长各只发送一次。
- 下一步准备学习 Node 021「Smart Text Analyzer」。

### 2026-11-05

- 已读完 019-1，019-2 的 A、B、C1、C2、C3 五组真实调用均返回 HTTP 200 并答对。
- A / B 输入为 102 / 331 Token，追加无关资料多用 229 Token。C1/C2/C3 输入均为 331 Token，本次未观察到资料位置影响答案。
- 已记录答案、用量和耗时。每组一次调用，无法据此判断耗时规律。下一步准备学习 Node 020。

### 2026-11-04

- 用户新增并确认读完 017「模型参数到底是什么？」与 018「模型选择到底在选什么？」
- 已统一 017 正文标题、完成标准及总结编号，去掉残留的 017-1；两篇笔记补充阅读与收尾记录
- Node 017 / 018 按理论学习范围完成，未另行逐题口述验收，不单独创建参数实验或跨模型实验
- 未执行真实参数对比、跨模型 Benchmark 或第二个 Provider 接入，未创建 Provider 抽象；未改动 Java 代码和路线
- 当前节点与下一步切到 Node 019「Context Engineering（准备学习）」；既有待执行本地模拟保持原状态

### 2026-11-03

- 用户新增 016-1 / 016-2 并确认读完理论篇，要求实现 Streaming 实验
- 已新增带中文和 JSON/SSE 注释的 StreamingDemo，默认实时正文，--debug 查看 payload；支持事件边界、Usage 空 choices、DONE 与中断识别，七个源码文件编译通过
- 九种 Streaming 本地模拟已编写但尚未执行；Codex 未读取 IDEA 密钥或调用百炼，真实结果待用户运行后填写
- 用户提供 StreamingDemo 默认模式真实 HTTP 200 输出：首段 "Java"，正文延迟 657.241167 ms，总耗时 3899.898959 ms，stop，Token 为 30/138/168，DONE received=true；完整正文与汇总已记录
- 原始 Debug 事件尚未提供，粘贴日志不单独证明现场逐段展示；本地模拟仍未执行，不把本样本当性能基准
- 用户随后提供 --debug 实际输出并观察到每块只含新增 content；已保存五类代表性原始事件，拼接文本与 Full Content 一致
- Debug 本次延迟 786.463 ms、总耗时 4358.231667 ms，Token 为 30/166/196，stop，DONE=true；不覆盖默认模式的原数据
- 已讲解增量拼接、SSE 如何通过一次 HTTP 响应持续传输，以及首段正文延迟与总耗时的区别；Node 016 当前学习范围收尾，准备进入 Node 017
- 未另行逐题口述或测量 GUI 刷新时序，未运行新增本地模拟，不增加流式框架或新功能

- 用户新增 015-1 理论篇及 015-2 实验篇，并确认已读完 015-1
- 当前进入 Node 015 实验准备，按笔记顺序先 DTO、再请求、再真实结果和反序列化，必要错误模拟放在正常链路之后
- 用户要求开始且后续代码都加注释；已创建 CampaignAnalysis 普通 class，Long campaignId 和三个 String 字段，带 getter/setter、toString 和中文说明
- Maven Java 21 编译通过（五个源码文件）；尚未新增 StructuredOutputDemo、调用模型或验证反序列化，Node 015 整体仍在学习中
- 第二步新增 StructuredOutputDemo，使用 FastJSON2 逐层构造 Prompt、四字段 Schema 和 response_format.json_schema，附中文注释与完整 JSON 示例；六个源码文件编译通过
- 已核对百炼官方 response_format / json_schema 及模型支持文档；当前仅有打印代码，未执行 main、未真实调用或验证模型输出
- 第三步已接入环境变量、HTTPS 地址校验、POST、状态码与原始响应打印；六个源码文件编译通过，尚未在 IDEA 真实运行
- 补充本地 HTTP 模拟的三种检查场景，但未执行；不解析 content、不创建 DTO，不将编译成功记作实测成功
- 用户提供首次 Structured Output 实际请求和响应：HTTP 200、qwen3.8-max、stop，Token 为 52/98/150，完整原文已保存
- 原始 content 呈四字段目标结构，但尚未由 Java 提取或转 DTO；模型引用了未提供的行业平均水平，已记录结构与事实可靠性的边界
- 第四步加入外层 JSON 解析、choices/message/content 类型检查及 Structured Content 打印，附中文说明和两层 JSON 示例；六个源码文件编译通过
- 当前仍不解析 content 内部的业务 JSON 或创建 DTO；本地检查更新为九种外层解析场景但未执行，等待用户 IDEA 实际输出
- 用户提供第二次实际输出，Java 已打印 Structured Content；HTTP 200 / stop，Token 为 52/76/128，原始响应与 content 已分别保存，下一步转 DTO
- 第五步已加入 content → CampaignAnalysis、空对象/字段/风险等级检查与四个 getter 打印，附中文注释；六个源码文件编译通过，真实 DTO 输出仍待用户运行
- 本地检查随 DTO 增量更新为十三种场景但尚未执行；不引入新框架或完整 Schema 校验器，不提前标记 Node 015 完成
- 用户提供第三次实际输出：HTTP 200 / stop，JSON 已转成 CampaignAnalysis，四个 getter 成功读取；Token 为 52/192/244，原始结果已补齐
- 记录模型无依据补充行业基准、点击量和 ROI/ROAS 判断的局限；正常类型链路完成，错误路径和完整业务校验未验证
- 用户授权执行两个本地坏数据样本，已新增 --errors 并实际运行：缺少 suggestion 时 DTO 字段为 null，CRITICAL 被 String 接受；均被共用字段检查按预期拒绝，退出码 0
- 本地模式在读取环境变量之前返回，没有 API 调用；仅这两项实际执行，非法 JSON / 错误类型及完整 check-config.py 未跑，不将其一并记成通过
- 用户确认 Node 015 收尾并要求提交推送；理论阅读、真实 DTO 正常链路及本地 C/D 结果已同步，当前准备进入 Node 016「Streaming」
- 本轮不增加新功能或重跑真实 API；其余错误样本和完整 HTTPS 检查仍如实保留未执行状态

- 用户新增并确认读完 013「Structured Output 到底是什么？」与 014「JSON Schema 到底是什么？」
- Node 013 按纯理论节点收尾，不新增 Java Demo / API 实验；笔记正文标题与文件名统一为 013
- 用户提供 User Schema 手写结果，已讲解并修正 required 的层级及缺失闭合括号；用户确认本节结束
- Node 014 按用户确认收尾，当前准备进入 Node 015；其余建议练习未做、未运行校验器，不伪造完成记录

- 用户读完 012「Few-shot 到底是什么？」并确认理论理解，Node 012 以 Zero-shot / One-shot / Few-shot 基础认知收尾
- 按用户决定，不单独创建 Few-shot Java Demo、额外实验笔记或 Codex 实验记录，不进行本 Node 的真实 API / Token 实验
- 012 已改写强制实验预告、完成标准和停止点，保留未来业务通过样本集和 Evaluation 评估示例收益的认知
- 当前准备进入 Node 013「Structured Output」；未创建其笔记，未开始 Node 014 / 015，也未改动 roadmap 或已有 Java 代码

### 2026-11-02

- 用户新增并确认读完 011-1「Prompt 基础到底是什么？」理论篇，已同步笔记阅读记录及进度
- 用户新增 011-2，已实现 PromptBasicsDemo 第一阶段：同一代码 Input、两组均为单条 User，Prompt 清晰度和背景信息不同；附中文及 JSON 注释
- 四个入口按 Java 21 编译通过；用户提供 PromptBasicsDemo 真实 A/B 输出，两组均 HTTP 200 / stop、单条 user
- A 字符数 135，Token 为 52/730/782；B 字符数 396，Token 为 177/497/674；完整消息、回答和观察已保存
- B 使用了单例并发背景并遵循三项格式，但第三项混淆原始 int 与改写后的 AtomicInteger 引用，已如实记录；新增本地模拟仍未执行
- 已增加 PromptBasicsDemo --context 模式，复用原 B 与相同代码，C 删除 Context 并调整不自行假设约束；四个入口编译通过
- 用户提供本次 B/C 实测，两边均 HTTP 200 / stop；B Token 为 177/634/811，C 为 147/396/543，完整消息、回答和观察已保存
- C 明确承认无法确认单例/共享场景；B 仍扩展到未提供的全局 ID 需求，相关推断问题已记录；没有覆盖第一阶段旧 B 的结果
- 已结合实际回复讲解 Prompt 各部分、Context 对条件性判断的作用及模型回复中的错误，Node 011 阅读讲解与两阶段正常实测收尾
- 当前准备学习 Node 012「Few-shot」，对应笔记尚未创建；未另行逐题口述，新增加的本地模拟检查仍是独立待办

- 用户提供 SystemPromptDemo A/B 的完整真实输出；两组均 HTTP 200 / stop
- A 输入/输出/总 Token 为 40/1001/1041，B 为 138/398/536；完整消息和回答已补入 010-2
- B 本样本先给结论并列三项主要问题，内容更集中；仍有过强判断，不能据此声明 System 绝对可靠
- 第一阶段正常调用已验证；新增本地模拟的错误路径检查仍未执行，保留待授权状态
- 已增加 SystemPromptDemo --history 两轮模式，System 与 history 分开，附中文及 JSON 注释；三个入口编译通过
- 用户提供第二阶段真实两轮成功输出，Roles 为 [system,user] / [system,user,assistant,user]；最终历史四条、不含 System，两次回答均带 JAVA-REVIEW: 前缀
- 第二阶段实际输入/输出/总 Token 为 70/36/106、134/60/194；已补齐原始消息、回答、历史及交接记录
- 用户要求同步进度和补齐实验文档，Node 010 学习及两阶段正常实测收尾，当前准备进入 Node 011「Prompt 基础」
- 新增本地检查仍未执行，作为独立待办保留；未把可选删 System 实验或逐题口述测试记为已执行

### 2026-10-26

- 用户确认 009-2 已全部看完，要求进入下一章节
- Node 009 阅读与代码学习收尾，当前进入 Node 010「System Prompt」准备阶段
- 用户补齐 --history 实际输出，三轮均为 HTTP 200 / stop；第三轮携带并复述第二轮真实回答，已补齐笔记、交接报告和实验检查项
- 用户新增并确认读完 010-1「System Prompt 到底是什么？」理论篇
- 用户新增 010-2 实验笔记，已实现 SystemPromptDemo 第一阶段 A/B、JSON 注释及协作记录；三个入口编译通过，尚未真实调用模型
- 本地模拟脚本已扩展，执行被自动审批以“未明确授权测试”为由拒绝；新增检查尚未运行，待用户授权后执行

### 2026-10-10

- 已读完 009-1「Message 模型到底是什么？」理论篇
- 按用户要求跳过单独口述确认，下一步进入 009-2 Java 多轮对话实验
- Node 009 整体仍在学习中，完成实验后再更新节点状态

### 2026-10-09

- 完成 008-3「使用 Java 第一次调用模型 API」，用户确认本篇结束
- 在 IDEA 独立配置环境变量，成功调用 qwen3.8-max
- 使用 FastJSON2 读取 model、content、finish_reason 和 Token Usage
- 错误模型返回 404 / model_not_found，程序以退出码 1 结束且不解析成功字段
- 恢复正确模型后重新验证 HTTP 200，Token 用量为 19 + 20 = 39
- 已补齐实验记录，当前进入 Node 009「Message 模型」

### 2026-09-28

- 完成 008-1「第一次调用模型 API」基础认知
- 完成 008-2「使用 Apifox 第一次调用模型 API」实验
- 成功调用 qwen3.8-max，并完成第一轮 Token Usage 对比
- Node 008 继续学习，下一步进入 008-3 Java 实验

### 2026-09-26

- 完成 Node 007「Workflow 与 Agent」，Phase 0 完成
- 当前进入 Phase 1 / Node 008「第一次调用模型 API」
- 完成 Node 006「什么是 Agent」
- 增加 RAG 与 Memory 区别的补充笔记
- 当前进入 Node 007「Workflow 与 Agent」

### 2026-09-24

- 完成 Node 005「Context Window」
- Context Budget、Lost in the Middle 与 Context Noise 实验留待首次模型 API 实践时进行
- 当前进入 Node 006「什么是 Agent」

### 2026-09-23

- 完成 Node 003「LLM 幻觉」
- 完成 Node 004「Token」
- Token 实验留待首次模型 API 实践时进行
- 当前进入 Node 005「Context Window」

### 2026-09-22

- 完成 Node 001「LLM 到底是什么」
- 完成 Node 002「训练与推理」
- 针对 Training / Pre-training / Inference / Reasoning / Deployment 增加补充笔记

---

> Progress 只负责回答一件事：
>
> **我现在学到哪里了，下一步做什么。**
