# Node 028：Tool Description 到底应该怎么设计？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：理论 + 对比实验篇  
> 学习定位：在已经完成多 Tool Selection 的基础上，系统理解 Tool Name、Description 与 Parameters Schema 如何共同帮助模型识别工具，并学习怎样减少 Tool 之间的语义重叠。  
> 本篇核心：**Tool Description 不是给程序员看的普通注释，而是 LLM 做 Tool Selection 时真正会读取的 Context。**  
> 本篇边界：只研究 Name / Description / Schema 的职责与 Tool Selection。暂不进入完整参数校验、Tool Error、权限、Human Approval、幂等性、Agent Loop。  
> 前置要求：Node 027 已完成，`queryCampaign` 和 `queryBudget` 已真实验证模型可以根据用户问题选择不同 Tool。

---

# 一、为什么 027 之后立刻要学 Description？

Node 027 中，我们已经看到：

```text
Available Tools
├─ queryCampaign
└─ queryBudget
```

用户问：

```text
campaign 123 当前状态？
```

模型选择：

```text
queryCampaign
```

用户问：

```text
campaign 123 每日预算？
```

模型选择：

```text
queryBudget
```

这说明模型已经能进行：

```text
Tool Selection
```

但是这里藏着一个问题：

> **模型到底为什么知道应该选 `queryBudget`？**

它可能利用了：

```text
Tool Name
Tool Description
Parameters Schema
用户问题
上下文
```

Node 028 就是把这些因素拆开。

---

# 二、先记住一句最重要的话

> **Tool Definition 本身就是给模型看的 Prompt / Context。**

比如：

```json
{
  "name": "queryBudget",
  "description": "根据 campaignId 查询广告系列每日预算",
  "parameters": {
    "type": "object",
    "properties": {
      "campaignId": {
        "type": "integer",
        "description": "广告系列 ID"
      }
    }
  }
}
```

模型并不是只看：

```text
queryBudget
```

它还会读：

```text
description
parameters
字段名
字段描述
```

然后结合用户问题决定：

```text
要不要调用？
调用哪个？
参数怎么填？
```

---

# 三、Tool Description 和代码注释有什么区别？

普通 Java 注释：

```java
// 查询广告系列预算
```

主要是：

```text
给人看
```

Tool Description：

```json
"description": "根据 campaignId 查询广告系列每日预算"
```

是：

```text
给模型看
```

而且会直接参与模型推理。

所以：

```text
代码注释写得差
→ 程序通常还能跑

Tool Description 写得差
→ 模型可能选错 Tool
```

---

# 四、Name、Description、Schema 分别负责什么？

先建立清晰分工。

## Tool Name

回答：

```text
“这个能力叫什么？”
```

例如：

```text
queryBudget
queryCampaign
queryMetrics
```

Name 应该：

```text
简短
稳定
有语义
尽量体现动作 + 对象
```

## Description

回答：

```text
“这个 Tool 是干什么的？”
“什么时候应该用它？”
“它和相邻 Tool 有什么区别？”
```

例如：

```text
根据 campaignId 查询广告系列当前每日预算金额。
当用户询问预算、daily budget 或每日预算上限时使用。
```

## Parameters Schema

回答：

```text
“调用它需要哪些参数？”
“每个参数是什么类型？”
“哪些必填？”
“允许什么取值？”
```

例如：

```json
{
  "campaignId": {
    "type": "integer",
    "minimum": 1
  }
}
```

---

# 五、三者不能互相替代

错误思路：

```text
Name 写得够详细
所以 Description 随便写
```

也不对。

另一个错误：

```text
Description 里已经说 campaignId 必填
所以 Schema 不需要 required
```

也不对。

正确理解：

```text
Name
= 快速语义标签

Description
= 能力说明 + 使用边界

Schema
= 参数契约
```

---

# 六、为什么路线里会对比 getData 和 getCampaignPerformanceMetrics？

因为：

```text
getData
```

几乎没有语义。

模型看到它，只能知道：

```text
“获取某种数据”
```

但不知道：

```text
什么数据？
什么时候用？
和别的 Tool 有什么区别？
```

而：

```text
getCampaignPerformanceMetrics
```

只看 Name 就已经携带：

```text
Campaign
Performance
Metrics
```

三个重要语义。

所以：

> **好的 Name 本身就在帮助 Tool Selection。**

---

# 七、但 Name 不能无限长

不要为了塞满语义写成：

```text
getCampaignPerformanceMetricsForSpecifiedCampaignIdDuringGivenDateRange
```

更合理的是：

```text
Name：
queryCampaignMetrics

Description：
根据 campaignId 和时间范围查询广告系列效果指标，
包括 impressions、clicks、cost 等。
```

原则：

```text
Name 简洁表达核心能力
Description 补充用途和边界
Schema 表达参数
```

---

# 八、Description 最基本应该写什么？

至少回答：

```text
这个 Tool 做什么？
```

例如：

```text
根据 campaignId 查询广告系列当前状态。
```

这已经比：

```text
查询数据
```

强很多。

---

# 九、当 Tool 容易混淆时，还应该回答“什么时候用”

例如：

```text
queryCampaign:
根据 campaignId 查询广告系列当前生命周期状态，
例如 ACTIVE、PAUSED、ENDED。
当用户询问“当前状态”“是否启用”“是否暂停”时使用。
```

以及：

```text
queryBudget:
根据 campaignId 查询广告系列当前每日预算金额。
当用户询问“预算”“daily budget”“每日预算上限”时使用。
```

这样模型更容易区分相邻能力。

---

# 十、为什么“什么时候用”很重要？

因为多个 Tool 的问题通常不是：

```text
模型不知道某个 Tool 能干嘛
```

而是：

```text
两个 Tool 好像都能干这件事
```

例如：

```text
queryCampaign
查询 Campaign 信息

queryBudget
查询 Campaign 预算
```

第一个太宽，预算当然也属于 Campaign 信息。

如果改成：

```text
queryCampaign:
只查询广告系列当前生命周期状态，
不返回预算或效果指标。
```

边界就清楚很多。

---

# 十一、Description 可以写“不要用在什么场景”吗？

可以，但不要滥用。

例如 Tool 高度相似时：

```text
queryCampaign:
查询广告系列当前状态。
不要使用该 Tool 查询预算或效果指标。
```

这种负向边界有时很有帮助。

但如果每个 Tool 都写一长串：

```text
不要 A
不要 B
不要 C
不要 D
...
```

Description 会变得又长又乱。

原则：

> **只有容易混淆的关键边界，才值得明确写出来。**

---

# 十二、Description 不应该写什么？

一般不要塞大量：

```text
Java 实现细节
数据库表名
Service 类名
SQL
历史背景
开发者姓名
无关业务故事
```

例如：

```text
该 Tool 底层调用 CampaignServiceImpl，
然后访问 t_campaign 表，
历史上由旧系统迁移而来……
```

这些对 Tool Selection 没帮助，只会增加：

```text
Token
噪声
干扰
```

---

# 十三、Description 不是业务权限系统

例如：

```text
只有管理员可以调用 pauseCampaign
```

可以在 Description 中说明它是高风险能力，但真正权限不能依赖：

```text
“模型记住了这句话”
```

权限必须由 Application / Tool 执行侧真正校验。

所以：

```text
Description
≠ Authorization
```

---

# 十四、Description 也不是参数校验器

Description 写：

```text
campaignId 必须大于 0
```

不能替代 Schema：

```json
"minimum": 1
```

更不能替代 Java：

```java
if (campaignId < 1) {
    throw ...;
}
```

正确层次：

```text
Description
= 帮模型理解

Schema
= 约束结构

Application Validation
= 最终防线
```

---

# 十五、Description 不是安全边界

模型仍然可能：

```text
误选 Tool
生成错误参数
忽略描述
```

所以不能因为 Description 写得很好，就认为：

```text
“绝对不会调用错”
```

Agent 工程要始终记住：

> **模型输出是不可信输入。**

---

# 十六、Description 越长越好吗？

不是。

太短：

```text
查询数据
```

信息不足。

太长：

```text
几百上千字
```

可能浪费 Token、稀释重点、增加冲突信息。

目标不是：

```text
越长越详细
```

而是：

```text
足够明确
边界清楚
没有无关噪声
```

---

# 十七、一个实用 Description 模板

可以先用这个思路：

```text
[核心能力]
根据什么，做什么。

[适用场景]
当用户询问什么时使用。

[关键边界，可选]
不用于什么相邻场景。
```

例如：

```text
根据 campaignId 查询广告系列当前每日预算金额。
当用户询问预算、daily budget 或每日预算上限时使用。
不用于查询 Campaign 状态或效果指标。
```

不一定每个 Tool 都必须严格三句，这只是思考框架。

---

# 十八、坏例子：Name 和 Description 都太泛

```text
Name:
getData

Description:
获取数据
```

如果系统同时有：

```text
getData
getInfo
queryData
fetchData
```

模型很难区分。

---

# 十九、好一点的例子

```text
Name:
queryBudget

Description:
根据 campaignId 查询广告系列当前每日预算金额。
```

至少模型知道：

```text
对象：Campaign
数据：Budget
粒度：Daily Budget
```

---

# 二十、再进一步

```text
Name:
queryBudget

Description:
根据 campaignId 查询广告系列当前每日预算金额。
当用户询问预算、daily budget 或每日预算上限时使用；
不用于查询 Campaign 状态或效果指标。
```

这时：

```text
正向用途
+
关键边界
```

都清楚了。

---

# 二十一、Description 和用户自然语言的关系

用户可能不会使用你的内部术语。

Tool 叫：

```text
queryBudget
```

用户可能说：

```text
这个广告一天最多能花多少钱？
```

用户根本没说：

```text
budget
```

所以 Description 的一个重要作用是：

> **把用户自然语言和内部 Tool 能力连接起来。**

例如：

```text
查询每日预算金额；适用于“预算”“一天最多花多少钱”
“每日花费上限”等问题。
```

---

# 二十二、这是不是意味着要列几百个同义词？

不是。

模型本身有语言理解能力。

通常只需要：

```text
核心能力
+
少量代表性表达
```

不要写成同义词词典。

---

# 二十三、Name 应该用业务语言还是技术语言？

优先使用：

```text
稳定
明确
与业务语义对应
```

的名字。

例如：

```text
queryCampaignBudget
```

通常比：

```text
callBudgetApiV2
```

更适合模型。

前者暴露的是：

```text
能力
```

后者暴露的是：

```text
实现细节
```

---

# 二十四、Tool Name 最好表达“动作 + 对象”

常见模式：

```text
queryCampaign
queryBudget
updateBudget
pauseCampaign
resumeCampaign
createCampaign
```

这样更容易区分：

```text
动作
对象
Read / Write 倾向
```

---

# 二十五、Description 和 Schema 哪个更重要？

没有简单的：

```text
A > B
```

因为职责不同。

用户问：

```text
查 campaign 123 的预算
```

Description 更偏向帮助模型决定：

```text
queryBudget
```

Schema 更偏向帮助模型生成：

```json
{
  "campaignId": 123
}
```

可以先记：

```text
Description
更偏 Selection

Schema
更偏 Arguments
```

但二者会相互影响。

---

# 二十六、参数 Description 也很重要

例如：

```json
"campaignId": {
  "type": "integer",
  "description": "广告系列 ID"
}
```

比：

```json
"id": {
  "type": "integer"
}
```

更明确。

特别是一个 Tool 同时有：

```text
accountId
campaignId
adGroupId
```

时，字段 Description 很重要。

---

# 二十七、Tool Description 和 Parameter Description 也要分层

应该：

```text
Tool Description
→ Tool 级能力

Parameter Description
→ 参数级语义
```

不要 Tool Description 写一句“查询数据”，然后把所有业务语义都塞进参数说明。

---

# 二十八、本篇实验为什么要做“消融”？

如果我们同时改：

```text
Tool Name
Description
Schema
Prompt
```

最后模型选得更好了，我们不知道到底是什么起作用。

所以实验应该：

```text
一次尽量只改变一个因素
```

这就是简单的：

```text
Ablation / 消融思路
```

---

# 二十九、实验类建议

新建：

```text
ToolDescriptionDemo.java
```

保留：

```text
FullToolCallDemo
MultipleToolsDemo
```

作为之前 Node 的学习快照。

---

# 三十、实验仍然只用两个 Tool

继续：

```text
queryCampaign
queryBudget
```

不要再增加 `queryMetrics`、`queryAccount`。

因为我们现在研究的是：

```text
Description
```

不是 Tool 数量。

---

# 三十一、实验组 A：CLEAR Description

```text
queryCampaign:
根据 campaignId 查询广告系列当前生命周期状态，
例如 ACTIVE、PAUSED、ENDED。
当用户询问 Campaign 当前状态、是否启用或是否暂停时使用。

queryBudget:
根据 campaignId 查询广告系列当前每日预算金额。
当用户询问预算、daily budget 或每日预算上限时使用。
```

---

# 三十二、实验组 B：VAGUE Description

故意改成：

```text
queryCampaign:
查询广告系列相关信息。

queryBudget:
查询广告系列相关数据。
```

注意：

```text
Name 保持不变
Schema 保持不变
用户问题保持不变
```

只改：

```text
Description
```

---

# 三十三、为什么这样实验？

这样才能尽量观察：

```text
Description 清晰度
```

是否影响 Tool Selection。

但必须注意：

```text
queryCampaign
queryBudget
```

这两个 Name 本身已经很清晰。

所以即使 VAGUE 下模型仍然选对：

```text
也不能得出“Description 没用”
```

因为 Name 仍然提供了强信号。

---

# 三十四、可选实验：弱化 Name

如果想更明显观察 Description 的作用，可以额外设计：

```text
toolA
toolB
```

或者：

```text
getDataA
getDataB
```

但 Description 保持清晰。

例如：

```text
toolA:
根据 campaignId 查询广告系列当前状态。

toolB:
根据 campaignId 查询广告系列每日预算。
```

这只是教学实验，不是推荐实践。

---

# 三十五、为什么弱化 Name 只是可选？

因为：

```text
toolA
toolB
```

本身就是坏命名。

真实项目不应该故意这样设计。

我们只用它帮助理解：

```text
当 Name 信号变弱时，
Description 会承担更多 Selection 信息。
```

---

# 三十六、必做测试问题

至少准备四个：

```text
Case 1
campaign 123 当前是什么状态？
Expected: queryCampaign

Case 2
campaign 123 一天最多能花多少钱？
Expected: queryBudget

Case 3
campaign 456 是否暂停了？
Expected: queryCampaign

Case 4
campaign 456 的每日预算是多少？
Expected: queryBudget
```

这里故意使用不同自然语言表达，而不是只测固定关键词。

---

# 三十七、为什么不要只测试“预算”这个关键词？

如果每次都明确说：

```text
预算
```

模型可能仅靠 Name：

```text
queryBudget
```

就能选对。

我们希望加入：

```text
一天最多能花多少钱？
是否暂停了？
```

这种自然语言改写，更接近真实用户。

---

# 三十八、实验记录什么？

每个 Case 至少记录：

```text
Description Mode
User Question
Expected Tool
Actual Tool
Arguments
PASS / FAIL
```

本 Node 的主指标不是最终文案，而是：

```text
Tool Selection
```

---

# 三十九、可以做简单结果表

```text
CLEAR
Case 1 → queryCampaign ✅
Case 2 → queryBudget   ✅
Case 3 → queryCampaign ✅
Case 4 → queryBudget   ✅

VAGUE
Case 1 → ...
Case 2 → ...
Case 3 → ...
Case 4 → ...
```

不要只凭：

```text
“感觉差不多”
```

---

# 四十、一次调用不能证明稳定性

LLM 是概率模型。

单次：

```text
4 / 4
```

只能说明：

```text
这四次选对了
```

不能说明：

```text
永远 100% 正确
```

以后做正式 Evaluation 时，需要更多 Case 和重复运行。

---

# 四十一、代码可以加入 DescriptionMode

例如：

```java
private enum DescriptionMode {
    CLEAR,
    VAGUE
}
```

然后：

```java
private static JSONArray buildTools(
        DescriptionMode mode
) {
    ...
}
```

---

# 四十二、CLEAR 模式

```java
String campaignDescription =
        "根据 campaignId 查询广告系列当前生命周期状态，"
        + "例如 ACTIVE、PAUSED、ENDED。"
        + "当用户询问 Campaign 当前状态、"
        + "是否启用或是否暂停时使用。";

String budgetDescription =
        "根据 campaignId 查询广告系列当前每日预算金额。"
        + "当用户询问预算、daily budget、"
        + "每日预算上限或一天最多能花多少钱时使用。";
```

---

# 四十三、VAGUE 模式

```java
String campaignDescription =
        "查询广告系列相关信息";

String budgetDescription =
        "查询广告系列相关数据";
```

注意：

```text
Tool Name 不变
Schema 不变
```

---

# 四十四、为什么 VAGUE 不直接用空 Description？

因为空 Description 太极端。

我们更想模拟真实项目里常见的情况：

```text
“看起来写了 Description，
但信息价值其实很低”
```

---

# 四十五、Description 常见坏味道

### 1. 太泛

```text
查询信息
获取数据
执行操作
处理请求
```

### 2. 职责重叠

```text
queryCampaign:
查询 Campaign 信息

queryBudget:
查询 Campaign 预算
```

### 3. 只写实现，不写用途

```text
调用 CampaignService.getById()
```

### 4. 塞大量无关背景

```text
该能力由某团队维护，2025 年从旧系统迁移……
```

### 5. 用 Description 代替权限

```text
只有管理员才能调用
```

### 6. 用自然语言代替 Schema

```text
campaignId 必须大于 0
```

却没有 `minimum`。

---

# 四十六、Tool Description 应该包含返回值吗？

看情况。

如果返回值差异能帮助模型理解能力，可以简要说明：

```text
返回 Campaign 当前状态，例如 ACTIVE、PAUSED、ENDED。
```

但不要把 50 个返回字段全部抄进 Description。

---

# 四十七、Description 是静态的吗？

通常 Tool Definition 相对稳定。

某些高级 Agent 会根据：

```text
权限
工作流阶段
租户能力
当前环境
```

动态暴露不同 Tool。

这属于后面的：

```text
Tool Context
Tool Search
Dynamic Tool Loading
```

本篇不展开。

---

# 四十八、不要把动态用户数据塞进 Description

例如不要每轮写：

```text
当前用户可以查询 campaign 123、456、789……
```

用户身份、tenantId、权限等应该来自 Application Context，而不是模型参数或 Tool Description。

---

# 四十九、Tool Description 其实也是 Context Engineering

你前面学过：

```text
Context Engineering
```

Tool Definitions 本身就是：

```text
这一轮模型能够看到的 Context
```

所以：

```text
Tool 数量
Tool Name
Description
Schema
```

都会影响模型行为。

Node 028 本质上就是：

> **Tool 场景下的 Context Engineering。**

---

# 五十、为什么 Codex 这类 Agent 的 Tool 设计很重要？

一个 coding agent 可能有：

```text
shell
read file
edit file
search
browser
git
...
```

如果 Description 都很模糊：

```text
tool1: 处理文件
tool2: 处理项目
```

模型很难稳定选择。

所以成熟 Agent Harness 不只是：

```text
“接了很多工具”
```

还需要：

```text
工具边界设计
描述设计
权限设计
结果设计
执行策略
```

---

# 五十一、Tool Description 不是 Prompt Engineering 的小技巧

它更像：

```text
API Design
+
Context Engineering
+
LLM Interface Design
```

因为你是在设计：

```text
模型能够理解的能力接口
```

---

# 五十二、一个好的 Tool Definition 应该让人也容易理解

如果你自己只看：

```text
Name
Description
Schema
```

都不知道：

```text
这个 Tool 和旁边那个有什么区别
```

那模型更可能困惑。

一个简单检查方式：

> **不用看 Java 实现，只看 Tool Definition，我能不能准确知道什么时候用它？**

---

# 五十三、Description 是否应该非常自然语言化？

可以自然，但不要闲聊。

推荐：

```text
明确
直接
面向能力
```

例如：

```text
根据 campaignId 查询广告系列当前每日预算金额。
```

比：

```text
如果你觉得用户似乎可能想知道一些和花钱有关的东西，
也许可以考虑使用这个工具……
```

更好。

---

# 五十四、不要写营销式 Description

例如：

```text
这是超级强大的预算查询工具，
可以完美解决用户的预算问题！
```

没有价值。

Tool Description 不是广告文案。

---

# 五十五、Tool Description 是否应该描述复杂流程？

不要把复杂 Workflow 全塞进 Description。

例如：

```text
先查 Account，再查 Campaign，再查 Budget，
然后判断……
```

复杂流程应该由：

```text
Workflow
Agent Loop
Application State
```

管理，而不是让每个 Description 变成流程脚本。

---

# 五十六、Name 改了会怎样？

Tool Name 是协议的一部分。

从：

```text
queryBudget
```

改成：

```text
getCampaignDailyBudget
```

可能改变模型理解，也会影响已有 Evaluation。

生产系统不要把 Tool Name 当成随便改的变量。

它更接近：

```text
API Contract
```

---

# 五十七、Description 改了也应该做回归

因为 Description 会影响 Tool Selection。

即使 Java 代码完全没变，只改：

```text
一段 Description
```

模型行为也可能改变。

所以：

```text
Tool Definition
```

也应该进入 Evaluation / 回归测试范围。

---

# 五十八、为什么 AI 工程需要 Evaluation？

传统后端更多关注：

```text
代码行为是否确定
```

Agent 系统中：

```text
Prompt 改了
Description 改了
模型换了
Tools 增加了
```

都可能改变模型行为。

所以不能只靠：

```text
“看起来还行”
```

来验收。

---

# 五十九、本篇实验成功标准不是“VAGUE 一定失败”

这一点非常重要。

真实结果可能：

```text
CLEAR 4/4
VAGUE 4/4
```

也可能：

```text
CLEAR 4/4
VAGUE 3/4
```

都可以。

目标是：

```text
真实观察
谨慎解释
```

而不是为了证明理论强行得到某个结果。

---

# 六十、如果 CLEAR 和 VAGUE 都全对，怎么总结？

可以写：

```text
本次 4 个 Case 中两组均选对。

由于 Tool Name 本身具有强语义，
不能据此认为 Description 不重要。

本实验只能说明：
在当前模型、当前两个 Tool、当前问题集合下，
模糊 Description 尚未导致可观察的 Selection 错误。
```

这才是严谨结论。

---

# 六十一、如果 VAGUE 出错了呢？

例如：

```text
“一天最多能花多少钱”
```

VAGUE 模式错误选择：

```text
queryCampaign
```

而 CLEAR 选择：

```text
queryBudget
```

可以记录：

```text
在该 Case 中，
更明确的 Description 与正确选择同时出现。
```

但只跑一次仍不能直接证明因果。

---

# 六十二、推荐实验日志

```text
=== Description Mode ===
CLEAR

=== User Question ===
campaign 123 一天最多能花多少钱？

=== Available Tools ===
queryCampaign
queryBudget

=== Expected Tool ===
queryBudget

=== Selected Tool ===
queryBudget

=== Arguments ===
{"campaignId":123}

=== Selection Result ===
PASS
```

VAGUE 模式同样输出。

---

# 六十三、不要自动修正模型选错的 Tool

可以：

```java
boolean correct =
        expectedTool.equals(actualTool);
```

然后打印：

```text
PASS / FAIL
```

但不要：

```java
if (!correct) {
    toolName = expectedTool;
}
```

实验目的就是观察真实 Tool Selection。

---

# 六十四、DescriptionMode 只是实验开关

它不是生产架构。

不要因为这个实验就设计：

```text
DescriptionStrategyFactory
DescriptionProvider
DescriptionVersionManager
```

当前：

```text
enum + switch
```

足够。

---

# 六十五、Node 028 不需要重新学习 HTTP

继续复用：

```text
callModel()
解析 tool_calls
dispatch()
Tool Result
第二次模型请求
```

新增变量只有：

```text
Tool Name / Description 设计
```

---

# 六十六、Node 028 不需要接数据库

Tool Result 继续固定：

```text
status=ACTIVE
dailyBudget=100.00
```

因为研究目标是：

```text
Selection
```

不是业务数据。

---

# 六十七、Node 028 不需要深入参数错误

如果模型：

```text
Tool 选对
campaignId 正确
```

当前就够了。

复杂参数校验：

```text
Node 029
```

马上会学。

---

# 六十八、Java 开发者可以这样理解三者

```text
Name
≈ 方法名

Description
≈ Javadoc + 使用说明

Schema
≈ 参数类型系统
```

虽然不完全等价，但非常好理解。

---

# 六十九、再类比 REST API

传统 API：

```text
POST /campaigns/{id}/budget
```

开发者需要知道：

```text
URL
用途
参数
返回值
```

Tool Definition 也是类似：

```text
Name
Description
Schema
Result
```

区别只是调用方从：

```text
程序员 / 程序
```

变成了：

```text
LLM
```

---

# 七十、这就是“面向模型设计 API”

传统 API 要考虑：

```text
开发者能不能理解
程序能不能正确调用
```

Tool 还需要考虑：

```text
模型能不能理解
模型会不会混淆
模型能不能稳定填参数
```

---

# 七十一、本篇必须记住的 20 个结论

1. **Tool Description 是 LLM Context，不是普通代码注释。**
2. **Tool Name、Description、Schema 都会影响模型理解 Tool。**
3. **Name 负责简洁表达核心能力。**
4. **Description 负责说明能力、适用场景和关键边界。**
5. **Schema 负责参数契约。**
6. **三者互相配合，但不能互相替代。**
7. **`getData` 这类名字语义太弱。**
8. **好的 Tool Name 通常体现动作 + 对象。**
9. **Description 不能过于宽泛。**
10. **相邻 Tool 职责重叠会增加 Selection 歧义。**
11. **必要时 Description 可以说明“什么时候使用”。**
12. **容易混淆时可以简要说明“不用于什么场景”。**
13. **Description 不应该塞大量实现细节。**
14. **Description 不能替代 Schema 参数约束。**
15. **Description 不能替代 Application 权限和校验。**
16. **Description 越长不一定越好。**
17. **修改 Description 也可能改变 Agent 行为，因此需要 Evaluation。**
18. **实验时尽量一次只改变一个因素。**
19. **一次实验没有选错，不代表 Description 不重要。**
20. **Tool Definition 本质上是面向 LLM 的 API Contract。**

---

# 七十二、自测问题

## 问题 1

Tool Description 和 Java 注释最大的区别是什么？

> Java 注释主要给开发者阅读；Tool Description 会被模型读取，并直接参与 Tool Selection。

## 问题 2

Name、Description、Schema 分别负责什么？

```text
Name
→ 能力的简洁语义标签

Description
→ 做什么、什么时候用、关键边界

Schema
→ 参数结构、类型、必填、约束
```

## 问题 3

为什么 `getData` 不理想？

> 它只表达“获取数据”，没有说明对象、数据类型和用途，在多 Tool 场景下区分度很低。

## 问题 4

Description 是不是越长越好？

```text
不是
```

目标是：

```text
足够明确
边界清楚
没有无关噪声
```

## 问题 5

Description 写了 `campaignId 必须大于 0`，是不是就不需要 Schema 的 `minimum` 和 Java 校验？

```text
不是
```

Description 只是帮助模型理解。

## 问题 6

为什么 CLEAR / VAGUE 实验要保持 Name 和 Schema 不变？

> 为了尽量只改变 Description 一个变量，否则结果变化时无法判断由哪个因素造成。

## 问题 7

如果 CLEAR 和 VAGUE 四个 Case 都选对，能否证明 Description 不重要？

```text
不能
```

因为 Name 本身仍然提供强语义，而且样本很少。

## 问题 8

为什么修改 Tool Description 也需要回归测试？

> 因为 Description 会影响模型的 Tool Selection 行为，即使 Java Tool 实现完全没变，模型选择仍可能变化。

---

# 七十三、完成标准

完成 Node 028 后，你应该能够：

- [ ] 解释为什么 Tool Description 是模型 Context。
- [ ] 区分 Tool Name、Description 和 Parameters Schema 的职责。
- [ ] 解释为什么 `getData` 这类名字不理想。
- [ ] 给 `queryCampaign` 和 `queryBudget` 写出清晰、互不重叠的 Description。
- [ ] 指出“查询 Campaign 信息”这类过宽 Description 的问题。
- [ ] 判断什么信息不应该塞进 Tool Description。
- [ ] 解释 Description 为什么不能替代权限和参数校验。
- [ ] 解释 Description 为什么不是越长越好。
- [ ] 新建 `ToolDescriptionDemo`。
- [ ] 实现 CLEAR / VAGUE 两种 Description 模式。
- [ ] 使用同一组固定用户问题对比两种模式。
- [ ] 记录 Expected Tool 和 Actual Tool。
- [ ] 不自动修正模型选错的 Tool。
- [ ] 谨慎解释单次实验结果，不做过度结论。
- [ ] 理解修改 Tool Definition 也应该进入 Evaluation / 回归范围。

**达到以上标准，再进入 Node 029。**

---

# 七十四、本 Node 的停止点

现在不要：

```text
完整参数 Validator
复杂 Tool Error
数据库异常恢复
权限系统
Human Approval
Write Tool 风险控制
幂等性
Agent Loop
并行 Tool Call
Tool Search
大型 Evaluation 平台
Spring AI 自动 Tool
```

当前只需要：

```text
同一批 Tools
    ↓
改变 Description 清晰度
    ↓
观察 Tool Selection
    ↓
记录结果
    ↓
理解 Name / Description / Schema 边界
```

---

# 七十五、下一步：Node 029

下一步：

```text
Node 029：Tool 参数校验
```

前面一直关注：

```text
模型选哪个 Tool？
```

下一步问题变成：

```text
即使模型选对 Tool，
它生成的 arguments 就一定可信吗？
```

答案是：

```text
不能相信
```

会正式进入：

```text
null check
range check
enum check
类型约束
业务约束
```

也就是从：

```text
Tool Selection
```

走向：

```text
Tool Execution Safety
```

---

# 本篇一句话总结

> **Tool Description 是模型选择工具时的重要 Context。好的 Tool 设计不是把说明写得越多越好，而是让 Name 简洁表达核心能力、Description 清楚说明用途和关键边界、Schema 准确表达参数契约，从而让模型更容易选对 Tool。**

最重要的关系：

```text
用户问题
    ↓
LLM
    ↓
读取 Tool Definition

Name
+
Description
+
Schema
    ↓
理解每个 Tool 的能力
    ↓
Tool Selection
    ↓
生成 arguments
```

最重要的分工：

```text
Name
= 我叫什么

Description
= 我是干什么的、什么时候用

Schema
= 调我需要什么参数
```

**Node 028：Tool Description 设计。**

---

## 实验记录

### 实验代码

- 文件：`projects/agent-learning-lab/src/main/java/com/avexvertex/agent/ToolDescriptionDemo.java`
- 是否完成：是
- 是否编译通过：是

### Description Mode A：CLEAR

#### Case A1

- User：`campaign 123 当前是什么状态？`
- Expected Tool：`queryCampaign`
- Actual Tool：`queryCampaign`
- Arguments：`{"campaignId": 123}`
- Result：正确，`finish_reason=tool_calls`
- Token Usage：Prompt / Completion / Total = `440 / 28 / 468`

#### Case A2

- User：`campaign 123 一天最多能花多少钱？`
- Expected Tool：`queryBudget`
- Actual Tool：`queryBudget`
- Arguments：`{"campaignId": 123}`
- Result：正确，`finish_reason=tool_calls`
- Token Usage：Prompt / Completion / Total = `442 / 28 / 470`

#### Case A3

- User：`campaign 456 是否暂停了？`
- Expected Tool：`queryCampaign`
- Actual Tool：`queryCampaign`
- Arguments：`{"campaignId": 456}`
- Result：正确，`finish_reason=tool_calls`
- Token Usage：Prompt / Completion / Total = `440 / 28 / 468`

#### Case A4

- User：`campaign 456 的每日预算是多少？`
- Expected Tool：`queryBudget`
- Actual Tool：`queryBudget`
- Arguments：`{"campaignId": 456}`
- Result：正确，`finish_reason=tool_calls`
- Token Usage：Prompt / Completion / Total = `441 / 28 / 469`

### Description Mode B：VAGUE

#### Case B1

- User：`campaign 123 当前是什么状态？`
- Expected Tool：`queryCampaign`
- Actual Tool：`queryCampaign`
- Arguments：`{"campaignId": 123}`
- Result：正确，`finish_reason=tool_calls`
- Token Usage：Prompt / Completion / Total = `376 / 28 / 404`

#### Case B2

- User：`campaign 123 一天最多能花多少钱？`
- Expected Tool：`queryBudget`
- Actual Tool：`queryBudget`
- Arguments：`{"campaignId": 123}`
- Result：正确，`finish_reason=tool_calls`
- Token Usage：Prompt / Completion / Total = `378 / 28 / 406`

#### Case B3

- User：`campaign 456 是否暂停了？`
- Expected Tool：`queryCampaign`
- Actual Tool：`queryCampaign`
- Arguments：`{"campaignId": 456}`
- Result：正确，`finish_reason=tool_calls`
- Token Usage：Prompt / Completion / Total = `376 / 28 / 404`

#### Case B4

- User：`campaign 456 的每日预算是多少？`
- Expected Tool：`queryBudget`
- Actual Tool：`queryBudget`
- Arguments：`{"campaignId": 456}`
- Result：正确，`finish_reason=tool_calls`
- Token Usage：Prompt / Completion / Total = `377 / 28 / 405`

### 实验总结

- CLEAR 正确数：`4 / 4`
- VAGUE 正确数：`4 / 4`
- 是否观察到明显差异：Tool Selection 正确率没有差异，两组均全部选对
- Token 对比：CLEAR 四组 Prompt Token 合计 `1763`，VAGUE 合计 `1507`，CLEAR 每组平均多 `64` 个 Prompt Token。两组 Completion Token 均为 `28`
- 如果没有差异，可能原因：`queryCampaign` 和 `queryBudget` 的 Name 已提供较强语义，四个用户问题也较明确，同时本次只有两个候选 Tool
- 是否做可选弱化 Name 实验：否，避免为了制造差异同时改变 Name，不再保持单变量实验
- 结论边界：本次只能说明模糊 Description 尚未在四个单次样本中造成可观察的选择错误，不能据此认为 Description 不重要

### 学习记录

- 理论阅读日期：2026-12-01
- 对比实验是否完成：是
- 是否理解 Name / Description / Schema 分工：是，Name 提供核心能力语义，Description 说明用途和关键边界，Schema 描述参数契约
- 自测情况：未单独进行逐题口述自测，已通过 CLEAR / VAGUE 控制变量实验和结果分析确认理解
- 尚未理解的问题：当前没有遗留问题
- 是否达到完成标准：是
- 实验边界：每个 Case 只调用一次，只观察第一次响应的 Tool Selection，未执行 Dispatcher、Tool Result 回传和第二次模型请求
