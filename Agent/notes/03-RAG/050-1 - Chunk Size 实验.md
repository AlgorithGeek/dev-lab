# 050-1 - Chunk Size 实验：200 / 500 / 1000 Token 到底差在哪？

> Node 050 · Phase 3：RAG
>
> 上一节已经建立了 Chunking 的核心直觉：
>
> - Chunk 太小：语义可能被切碎
> - Chunk 太大：主题容易混杂
> - Chunk Size 没有万能最优值
>
> 所以这一节不继续停留在概念上。
>
> 我们要做一件非常具体的事：
>
> **对同一份知识、同一组 Query，只改变 Chunk Size，观察 Retrieval Quality 到底怎么变化。**

---

# 一、实验目标

这次实验只研究一个变量：

```text
Chunk Size
```

固定三组：

```text
A 组：200 Token
B 组：500 Token
C 组：1000 Token
```

我们真正想回答的不是：

> “哪个数字看起来更高级？”

而是：

> **不同 Chunk Size 会怎样影响检索精度、语义完整性、噪声和 Context 成本？**

---

# 二、为什么一定要控制变量？

如果我们同时改：

```text
Chunk Size
Embedding Model
Top-K
Query
Overlap
Vector Database
Prompt
```

最后即使结果变了，也不知道是谁造成的。

所以 Node 050 要严格遵守：

> **只改 Chunk Size，其余尽量保持不变。**

也就是：

```text
同一份原始文档
同一套清洗结果
同一个 Embedding Model
同一个 Similarity Metric
同一个 Top-K
同一组 Query
同一个 Vector Store
同一个 Prompt
```

只改变：

```text
200 / 500 / 1000 Token
```

这才叫有效的 A/B/C 对比。

---

# 三、实验暂时不研究什么？

为了避免变量太多，这一节暂时不同时研究：

- 不比较不同 Embedding Model
- 不比较不同 Vector Database
- 不比较 Cosine / Dot Product
- 不比较 Top-K=3 / 5 / 10
- 不比较 Query Rewrite
- 不比较 Hybrid Search
- 不比较 Rerank
- 不比较复杂 Semantic Chunking

这些后面都有自己的节点。

Node 050 只盯住：

> **Chunk Size。**

---

# 四、实验数据应该长什么样？

最好不要拿一堆完全无关的短句。

因为那样看不出 Chunk Size 的影响。

实验数据应该满足：

1. 有多个主题
2. 有些知识很短
3. 有些知识需要上下文
4. 有些答案跨 2~3 个句子
5. 有容易被切断的边界
6. 有相似主题，容易产生噪声

例如可以准备一份“广告平台知识文档”：

```text
# BIGO Campaign

## Campaign 创建
创建 Campaign 时需要 accountId、campaignName、objective……

## Budget 修改
Campaign 的 dailyBudget 可以通过更新接口修改。
当账户处于 restricted 状态时，不允许修改预算。
此时可能返回错误码 BUDGET_UPDATE_DENIED。
解除账户限制后可以重新尝试。

## 素材审核
素材提交后进入审核状态。
审核失败可能返回 CREATIVE_REJECTED。
常见原因包括图片比例不符合要求、文案违规……

## Report
报表按小时更新……
```

这种文档很适合实验。

因为 Query 可以非常具体：

```text
为什么 restricted 账户不能修改预算？
BUDGET_UPDATE_DENIED 应该怎么处理？
素材审核失败通常是什么原因？
报表多久更新一次？
```

---

# 五、三组 Chunking 策略

为了只观察 Chunk Size，三组最好使用同一种切法。

例如：

> **Recursive / Fixed Token Chunking**

概念上：

```text
A：
chunkSize = 200

B：
chunkSize = 500

C：
chunkSize = 1000
```

Overlap 先固定。

例如：

```text
overlap = 50 Token
```

注意：

这里的 50 只是实验示例值。

Node 050 不是要证明：

> “50 Token 是最优 Overlap。”

只是为了：

> **三组都使用同样的 Overlap，避免它成为额外变量。**

---

# 六、为什么不能三组使用不同 Overlap？

例如：

```text
A:
200 + overlap 20

B:
500 + overlap 100

C:
1000 + overlap 300
```

这样实验结果变了以后，你无法判断：

> 是 Chunk Size 影响的？

还是：

> Overlap 影响的？

所以更干净的实验应该是：

```text
A:
200 / overlap 50

B:
500 / overlap 50

C:
1000 / overlap 50
```

至少第一轮先这样做。

---

# 七、第一项观察：会生成多少 Chunk？

假设原文总长度固定。

一般来说：

```text
Chunk Size 越小
↓
Chunk 数量越多
```

例如纯示意：

```text
200 Token
→ 30 Chunks

500 Token
→ 12 Chunks

1000 Token
→ 6 Chunks
```

注意：

这些只是示意。

真实数量要以实际运行结果为准。

这一项反映：

> **知识被切得有多细。**

---

# 八、第二项观察：正确 Chunk 有没有进入 Top-K？

这是最重要的指标之一。

假设 Query：

```text
BUDGET_UPDATE_DENIED 应该怎么处理？
```

正确知识应该包含：

```text
restricted 状态
↓
禁止修改预算
↓
解除限制
↓
重新尝试
```

对于三组分别看：

```text
200 Token：
正确 Chunk 排第几？

500 Token：
正确 Chunk 排第几？

1000 Token：
正确 Chunk 排第几？
```

例如记录：

| Chunk Size | 正确知识是否进 Top-5 | 最佳正确结果排名 |
|---|---|---:|
| 200 | 待实验 | 待实验 |
| 500 | 待实验 | 待实验 |
| 1000 | 待实验 | 待实验 |

不要提前填写“哪个好”。

---

# 九、第三项观察：检索结果够不够完整？

这是 Chunk 太小时最容易出问题的地方。

例如正确知识本来是：

```text
错误码：
BUDGET_UPDATE_DENIED

原因：
账户 restricted

处理：
解除限制后重试
```

如果 200 Token 刚好把它切成：

```text
Chunk A：
错误码 + 原因

Chunk B：
处理方法
```

那么 Top-1 可能只返回：

```text
Chunk A
```

模型知道原因，

却不知道：

> 怎么处理。

所以要记录：

> **单个命中 Chunk 是否足以支持完整回答？**

表格：

| Chunk Size | 原因是否完整 | 处理方法是否完整 | 是否需要多个 Chunk 拼接 |
|---|---|---|---|
| 200 | 待实验 | 待实验 | 待实验 |
| 500 | 待实验 | 待实验 | 待实验 |
| 1000 | 待实验 | 待实验 | 待实验 |

---

# 十、第四项观察：有没有带进太多无关内容？

这是 Chunk 太大时常见的问题。

例如 1000 Token Chunk 里可能同时包含：

```text
预算修改
+
素材审核
+
Report
```

用户只问预算，

但检索出来的 Chunk 里：

```text
70% 是预算
30% 是别的东西
```

这就属于：

> **Context Noise。**

所以要记录：

| Chunk Size | 命中结果主题是否聚焦 | 无关内容比例感受 |
|---|---|---|
| 200 | 待实验 | 待实验 |
| 500 | 待实验 | 待实验 |
| 1000 | 待实验 | 待实验 |

这里第一轮可以人工观察。

后面做更正式 Evaluation 时再量化。

---

# 十一、第五项观察：Top-K 后总 Context 有多大？

假设固定：

```text
Top-K = 5
```

理论上：

```text
200 Token × 5
≈ 1000 Token

500 Token × 5
≈ 2500 Token

1000 Token × 5
≈ 5000 Token
```

这里只是粗略上限直觉，

因为实际 Chunk 不一定刚好满额。

但这个关系非常重要：

> **Chunk Size 会直接影响最终 Context Budget。**

所以可以记录：

| Chunk Size | Top-K | Retrieved Context Token |
|---|---:|---:|
| 200 | 5 | 待实验 |
| 500 | 5 | 待实验 |
| 1000 | 5 | 待实验 |

---

# 十二、第六项观察：重复内容有多少？

因为有 Overlap：

```text
Chunk A
和
Chunk B
```

可能有一部分重复。

Chunk 越小，

固定 50 Token Overlap 占比就越高。

例如：

```text
200 Token Chunk
Overlap 50
→ 25% 重叠

500 Token Chunk
Overlap 50
→ 10% 重叠

1000 Token Chunk
Overlap 50
→ 5% 重叠
```

所以小 Chunk 可能更容易出现：

```text
Top 1：某段
Top 2：几乎同一段
Top 3：还是同一知识附近
```

要观察：

> **Top-K 是否被重复 Chunk 占满。**

---

# 十三、第七项观察：Similarity Score 怎么变化？

同一个 Query：

```text
为什么 restricted 账户不能修改预算？
```

可能在 200 Token 下，

某个 Chunk 主题非常集中：

```text
restricted
预算
禁止修改
```

所以 Similarity 可能较高。

而 1000 Token Chunk 里混了很多别的主题，

Similarity 可能下降。

但：

> **不要提前假设一定如此。**

真实结果还会受：

- Embedding Model
- 文档内容
- 切块边界
- 语言
- Query

影响。

所以只记录：

| Chunk Size | Top-1 Score | Top-2 Score | Top-3 Score |
|---|---:|---:|---:|
| 200 | 待实验 | 待实验 | 待实验 |
| 500 | 待实验 | 待实验 | 待实验 |
| 1000 | 待实验 | 待实验 | 待实验 |

---

# 十四、至少准备几类 Query？

不要只测一个问题。

建议最少准备：

```text
6~10 个固定 Query
```

并且覆盖不同类型。

例如：

## 类型 1：非常精确

```text
BUDGET_UPDATE_DENIED 是什么意思？
```

## 类型 2：自然语言改写

```text
为什么这个账号改不了预算？
```

## 类型 3：需要原因 + 处理方法

```text
restricted 导致预算更新失败应该怎么办？
```

## 类型 4：另一个主题

```text
素材审核失败常见原因有哪些？
```

## 类型 5：短事实

```text
报表多久更新一次？
```

## 类型 6：容易被相似主题干扰

```text
Campaign 修改失败是什么原因？
```

这样才能观察：

> **Chunk Size 对不同问题类型的影响。**

---

# 十五、为什么一定要固定 Query？

如果 200 Token 用问题 A，

500 Token 用问题 B，

1000 Token 用问题 C，

那根本无法比较。

所以三组必须跑：

> **同一套 Query Set。**

例如：

```text
Q1
Q2
Q3
Q4
Q5
Q6
```

三组全部跑一遍。

---

# 十六、实验结果最核心看哪几个指标？

这一节先不用搞成论文。

抓住 5 个最有用的：

```text
1. Correct Chunk Hit
正确知识有没有进入 Top-K

2. Rank
正确知识排第几

3. Completeness
单个 / 多个 Chunk 能不能支持完整回答

4. Noise
带入多少无关信息

5. Context Tokens
最终带入多少 Token
```

这五个指标已经足够建立工程直觉。

---

# 十七、什么叫“正确 Chunk”？

实验前最好先人工标注。

例如 Query：

```text
Q1:
BUDGET_UPDATE_DENIED 怎么处理？
```

你应该提前知道：

```text
Ground Truth:
Budget Update 章节
```

或者更具体：

```text
正确证据：
restricted 状态禁止更新预算，
解除限制后重试。
```

否则实验跑完：

> “这个 Chunk 好像挺相关。”

会变得很主观。

所以测试集最好有：

```text
Query
+
Expected Evidence
```

这其实已经在慢慢靠近后面的：

> **RAG Evaluation。**

---

# 十八、为什么不要直接看最终 LLM 回答？

Node 050 的核心是：

> **Chunk Size 对 Retrieval 的影响。**

如果直接只看：

```text
最终 LLM 答对没？
```

会混进另一个变量：

> **LLM Generation 能力。**

模型可能：

- 检索资料不完整，但靠脑内知识答对
- 检索资料正确，但自己生成错
- 检索资料有噪声，但仍推理成功

所以这一节优先看：

```text
Retrieved Chunks
Score
Rank
Context
```

最终 LLM Answer 可以作为辅助观察，

但不是主要指标。

这是一个非常重要的实验设计原则。

---

# 十九、实验流程完整图

三组分别执行：

```text
Same Document
↓
Chunking
↓
200 / 500 / 1000 Token
↓
Embedding
↓
Vector Store
↓
Same Query Set
↓
Retrieval
↓
Top-K Results
↓
记录：
Hit / Rank / Completeness / Noise / Tokens
```

最后横向对比。

---

# 二十、实验前需要固定的配置

实验记录里最好明确写清：

```text
Document:
同一份固定文档

Embedding Model:
同一个

Metric:
同一个

Top-K:
例如固定 5

Overlap:
例如固定 50 Token

Query Set:
固定

Vector Store:
同一个实现

Chunking Algorithm:
同一种，只改 size
```

否则以后回来看结果，

你都不知道：

> **当时到底怎么跑的。**

---

# 二十一、推荐的实验记录模板

可以直接使用下面这张表。

| Query | Chunk Size | Correct Hit? | Best Rank | Completeness | Noise | Retrieved Tokens |
|---|---:|---|---:|---|---|---:|
| Q1 | 200 | 待实验 | 待实验 | 待实验 | 待实验 | 待实验 |
| Q1 | 500 | 待实验 | 待实验 | 待实验 | 待实验 | 待实验 |
| Q1 | 1000 | 待实验 | 待实验 | 待实验 | 待实验 | 待实验 |
| Q2 | 200 | 待实验 | 待实验 | 待实验 | 待实验 | 待实验 |
| Q2 | 500 | 待实验 | 待实验 | 待实验 | 待实验 | 待实验 |
| Q2 | 1000 | 待实验 | 待实验 | 待实验 | 待实验 | 待实验 |

跑完以后再汇总。

---

# 二十二、汇总表怎么写？

最终可以得到：

| Chunk Size | Hit 情况 | 完整性 | 噪声 | Context Cost | 综合观察 |
|---|---|---|---|---|---|
| 200 | 待实验 | 待实验 | 待实验 | 待实验 | 待实验 |
| 500 | 待实验 | 待实验 | 待实验 | 待实验 | 待实验 |
| 1000 | 待实验 | 待实验 | 待实验 | 待实验 | 待实验 |

这里不要预设：

```text
500 最好
```

实验目的正是：

> **让数据告诉我们这个业务里哪个更合适。**

---

# 二十三、你大概率会观察到什么？

这里只能讲“可能的趋势”，不能当实验结论。

## 200 Token 可能

优点：

- 主题更聚焦
- 精确 Query 容易命中具体知识

风险：

- 上下文容易被切碎
- Top-K 需要更多
- Overlap 占比高
- 重复 Chunk 可能更多

---

## 500 Token 可能

经常是一种：

> **精度和完整性的折中。**

但这不是定律。

它只是一个常见 baseline。

---

## 1000 Token 可能

优点：

- 单个 Chunk 上下文更完整
- 跨句知识不容易断

风险：

- 多主题混杂
- Similarity 被稀释
- Token 成本高
- Context Noise 更明显

再次强调：

> **这些只是实验前假设，不是实验结果。**

---

# 二十四、什么情况下 200 Token 反而可能最好？

例如文档是：

```text
FAQ
错误码说明
短定义
短规则
```

每个知识本身就很短。

那么：

```text
200 Token
```

可能已经非常完整，

同时检索粒度又很细。

所以小 Chunk 不等于差。

---

# 二十五、什么情况下 1000 Token 可能反而更好？

例如文档里每个知识单元天然很长：

```text
完整业务流程
长段法律条款
复杂 API 使用说明
多步骤故障排查
```

如果切太小，

会把：

```text
条件
原因
步骤
例外
```

拆散。

这时较大的 Chunk 可能更合适。

所以 Chunk Size 永远要问：

> **我的知识单元天然有多大？**

---

# 二十六、为什么 Node 050 很重要？

因为从这一节开始，

你会真正看到：

> **RAG 不是“接个 Embedding + Vector DB 就结束”。**

同一个：

```text
Embedding Model
同一个 Vector DB
同一个 Query
```

仅仅：

```text
Chunk Size
```

不一样，

Retrieval Result 就可能完全不同。

这就是 RAG 工程真正有意思的地方。

---

# 二十七、这和传统后端调参有什么相似？

你可以把它类比成：

```text
线程池大小
连接池大小
MySQL Index
Redis TTL
批处理大小
```

都没有一个脱离场景的万能值。

Chunk Size 也是：

> **业务相关的系统参数。**

区别在于：

> 它调的是“知识检索粒度”。

---

# 二十八、什么时候可以说 Node 050 完成？

不是：

> “我知道 200 / 500 / 1000 是三个数字。”

而是至少完成：

1. 同一份固定文档
2. 三种 Chunk Size
3. 固定 Overlap
4. 固定 Embedding Model
5. 固定 Top-K
6. 固定 Query Set
7. 看真实 Retrieved Chunks
8. 记录至少 Hit / Rank / Completeness / Noise
9. 得出只针对当前数据集的结论

最后的结论应该类似：

> **“在这份测试文档和这组 Query 上，500 Token 比 200 Token 更少出现上下文断裂，比 1000 Token 更少带入无关主题。”**

而不是：

> **“世界上 500 Token 最好。”**

---

# 二十九、这一节哪些东西可以先黑盒？

依然不需要研究：

- Tokenizer 内部算法
- Embedding Model 训练
- ANN Index 算法
- 高级统计显著性
- 自动超参数搜索

Node 050 的核心非常朴素：

> **控制变量 → 跑真实检索 → 比结果。**

---

# 三十、这节和后面 RAG Evaluation 的关系

Node 050 其实已经是一个：

> **迷你 Retrieval Evaluation。**

现在我们只是手工看：

```text
正确知识有没有被找回来？
排第几？
够不够完整？
噪声多不多？
```

等到 Node 062，

会把这种思维正式升级成：

> **系统化 RAG Evaluation。**

所以 Node 050 非常值得认真做。

---

# 三十一、Node 050 最后只记 6 件事

1. **实验必须控制变量，只改 Chunk Size。**

2. 三组：
   ```text
   200 / 500 / 1000 Token
   ```

3. Query Set 必须完全一致。

4. 不要只看最终 LLM Answer，优先看：
   ```text
   Retrieved Chunks
   Hit
   Rank
   Completeness
   Noise
   Context Tokens
   ```

5. 200 / 500 / 1000 没有天然赢家。

6. 正确结论永远是：
   > **“对当前数据和 Query，哪个更合适。”**
   
   而不是：
   > **“哪个是万能最佳参数。”**

---

# 下一节：Node 051 - Metadata

Chunk Size 实验之后，我们会把注意力从：

> **Chunk 正文怎么切**

转向：

> **Chunk 还应该带哪些附加信息？**

也就是：

```text
Chunk Text
+
Embedding
+
Metadata
```

例如：

```json
{
  "documentId": "...",
  "title": "...",
  "department": "...",
  "createdAt": "...",
  "tenantId": "..."
}
```

Metadata 后面会直接影响：

- 检索过滤
- 版本
- 来源
- 权限
- 多租户隔离
- Citation

所以 Node 051 / 052 也是企业 RAG 很重要的部分。

---

# Node 050 一句话总结

> **Chunk Size 不是一个靠感觉拍出来的固定值，而是需要在同一文档、同一 Query、同一 Embedding 与同一 Top-K 条件下，通过真实 Retrieval 对比“命中、排名、完整性、噪声和 Context 成本”来选择。**

---

# 实验状态

> **当前状态：实验方案已准备，真实运行结果尚未填写。**
>
> 本文中关于 200 / 500 / 1000 Token 的优缺点仅为实验前假设，不视为本项目实测结论。
