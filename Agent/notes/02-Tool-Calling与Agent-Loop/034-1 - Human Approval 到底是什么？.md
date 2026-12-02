# Node 034：Human Approval 到底是什么？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：轻量理论 + 本地流程模拟篇  
> 学习定位：在已经理解 Tool 权限之后，进一步理解为什么某些高风险 Write Tool 即使“有权限”，也不应该被 Agent 直接执行，而应该在真正产生副作用前暂停并等待用户确认。  
> 本篇核心：**Authorization 解决“你有没有资格做”，Human Approval 解决“这一次你是否明确同意做”。**  
> 本篇边界：只学习 Approval 的触发条件、确认内容、状态流转和安全边界；不实现完整审批平台，不进入幂等性和 Agent Loop。  
> 前置要求：Node 033 已完成，理解 LLM 不是安全边界，真实权限来自 Application Context。

---

# 一、为什么有权限还不够？

假设当前用户拥有：

```text
CAMPAIGN_WRITE
```

也就是说：

```text
他有资格修改 Campaign
```

现在用户问：

```text
“campaign 123 最近效果怎么样？”
```

模型分析以后突然决定：

```text
updateBudget(123, 5000)
```

即使当前用户确实有：

```text
CAMPAIGN_WRITE
```

是不是就应该立刻执行？

通常：

```text
不应该
```

因为：

```text
“有资格做”
```

和：

```text
“这一次真的想这么做”
```

不是一回事。

---

# 二、本篇最重要的一句话

> **Authorization 决定能力边界，Human Approval 决定这一次高风险动作是否真的被用户确认。**

---

# 三、先回顾 Authorization

Node 033：

```text
当前用户
 ↓
有没有 CAMPAIGN_WRITE？
 ↓
Campaign 是否属于可访问 tenant？
 ↓
ALLOW / DENY
```

它回答：

```text
“能不能做？”
```

---

# 四、Human Approval 回答什么？

它回答：

```text
“你确定这一次要做吗？”
```

例如：

```text
你有权限修改预算
```

但系统仍然可以要求：

```text
请确认：
将 Campaign 123 的每日预算
从 100 USD 修改为 5000 USD。
```

---

# 五、Approval 最适合放在哪里？

核心原则：

> **必须发生在真实副作用之前。**

推荐链路：

```text
Tool Call
 ↓
参数校验
 ↓
Authorization
 ↓
业务校验
 ↓
是否需要 Approval？
 ↓
 ├─ 否 → 执行
 └─ 是 → 暂停
          ↓
       用户确认
          ↓
       再执行
```

---

# 六、为什么不能“先执行，再问用户”？

错误：

```text
updateBudget(5000)
 ↓
“我已经修改了，是否确认？”
```

这不叫 Approval。

这叫：

```text
事后通知
```

真正的 Approval 必须是：

```text
Before Side Effect
```

---

# 七、哪些 Tool 更适合 Approval？

通常是：

```text
高风险 Write Tool
```

例如：

```text
deleteCampaign
updateBudget
sendEmail
refundOrder
chargeMoney
publishContent
transferOwnership
```

---

# 八、哪些 Tool 通常不需要 Approval？

例如：

```text
queryCampaign
queryBudget
searchDocument
```

普通 Read Tool 一般不需要。

否则 Agent 会变成：

```text
“我要查询，可以吗？”
“我要再查一个，可以吗？”
“我要看看指标，可以吗？”
```

体验非常差。

---

# 九、不是所有 Write Tool 都必须 Approval

例如：

```text
saveDraft
addTemporaryNote
```

如果：

```text
风险低
容易撤销
影响范围小
```

可以考虑：

```text
自动执行
```

所以：

```text
Write Tool
≠
必然 Approval
```

---

# 十、Approval 应该按风险触发

可以先用简单思路：

```text
Low Risk
→ 自动执行

Medium Risk
→ 根据条件确认

High Risk
→ 强制确认
```

---

# 十一、哪些因素会提高风险？

例如：

```text
金额大
影响范围大
不可逆
外部发送
删除操作
权限提升
跨账户操作
生产环境修改
```

这些都会提高：

```text
Approval 必要性
```

---

# 十二、一个很重要的例子：预算修改

例如：

```text
当前预算：100 USD
目标预算：110 USD
```

可能只是：

```text
小幅调整
```

而：

```text
100 USD
→
5000 USD
```

风险明显更高。

所以真实系统可能：

```text
小幅变更
→ 自动

大幅变更
→ Approval
```

这属于：

```text
Risk-based Approval
```

---

# 十三、Approval 不是“模型问一句你确定吗”这么简单

错误理解：

```text
LLM：
“你确定吗？”

User：
“嗯”

LLM：
那就执行
```

真正可靠的系统需要把：

```text
待执行动作
```

保存成明确的 Pending Action。

---

# 十四、什么叫 Pending Action？

例如：

```text
Pending Action:
tool = updateBudget
campaignId = 123
oldBudget = 100
newBudget = 5000
currency = USD
```

系统等待：

```text
Approve
or
Reject
```

---

# 十五、为什么要保存 Pending Action？

因为用户确认时：

```text
应该确认的是“刚才那一个具体动作”
```

而不是：

```text
让模型重新生成一次参数
```

否则可能出现：

第一次准备：

```text
500 USD
```

用户说：

```text
确认
```

第二次模型重新生成：

```text
5000 USD
```

那就危险了。

---

# 十六、确认后不要让模型重新自由生成参数

更安全的方式：

```text
第一次 Tool Call
 ↓
生成 Pending Action
 ↓
用户 Approval
 ↓
执行原始 Pending Action
```

而不是：

```text
用户说确认
 ↓
再次问 LLM：
“现在要调用什么？”
```

---

# 十七、这叫“绑定确认对象”

Approval 应该绑定：

```text
Tool Name
Arguments
User
Resource
时间
```

至少逻辑上如此。

---

# 十八、确认信息必须让用户看懂

不要展示：

```json
{
  "tool": "updateBudget",
  "args": {
    "campaignId": 123,
    "newBudgetMinor": 500000
  }
}
```

普通用户可能不知道：

```text
500000 是多少钱
```

更好的确认：

```text
将 Campaign 123
每日预算从 100 USD
修改为 5000 USD
```

---

# 十九、Approval UI 应该展示什么？

至少：

```text
要做什么
作用对象是谁
当前值
目标值
影响范围
是否可撤销
```

高风险场景还可以：

```text
风险提示
```

---

# 二十、为什么“作用对象”必须明确？

例如：

```text
删除 Campaign
```

不够。

应该：

```text
删除 Campaign 123 - Black Friday US
```

避免用户确认错对象。

---

# 二十一、为什么“旧值 / 新值”很重要？

例如：

```text
修改预算到 500
```

如果用户不知道旧值：

```text
无法判断改动幅度
```

所以：

```text
100 → 500
```

比：

```text
修改为 500
```

更安全。

---

# 二十二、Approval 和 Confirmation 不是完全同一个概念吗？

在这里可以近似理解成：

```text
明确确认高风险动作
```

工程上可能还会区分：

```text
simple confirmation
manager approval
multi-party approval
```

但当前不用展开。

---

# 二十三、Approval 可以由谁完成？

可能是：

```text
当前用户
主管
管理员
多级审批人
```

但当前 Node 只看最简单情况：

```text
当前用户确认
```

---

# 二十四、用户说“确认”就一定够吗？

要看上下文是否明确。

如果当前只有一个 Pending Action：

```text
确认
```

通常可以绑定。

如果有多个待确认动作：

```text
确认哪个？
```

就必须明确。

---

# 二十五、Approval 需要过期吗？

真实系统里：

```text
应该考虑
```

因为：

```text
一小时前的预算
```

可能已经变化。

所以 Pending Action 可能有：

```text
expiresAt
```

当前不用实现。

只建立意识。

---

# 二十六、为什么 Approval 前后要重新检查状态？

例如准备动作时：

```text
预算 = 100
```

用户 10 分钟后确认。

这期间别人已经改成：

```text
300
```

如果你仍然直接：

```text
改成 500
```

可能覆盖别人修改。

所以真实系统可能需要：

```text
执行前重新做业务校验
```

或者：

```text
版本检查
```

当前不深入。

---

# 二十七、Approval 和 Authorization 的顺序

通常应该：

```text
先 Authorization
再 Approval
```

因为如果用户：

```text
根本没权限
```

就没有必要：

```text
让他确认
```

---

# 二十八、Approval 和参数校验的顺序

通常：

```text
先参数校验
再 Approval
```

不要让用户确认：

```text
非法参数
```

---

# 二十九、Approval 和业务校验的顺序

通常：

```text
先基本业务校验
再 Approval
```

例如：

```text
Campaign 已经 ENDED
```

根本不能修改预算。

那就不要再让用户确认。

---

# 三十、推荐顺序

```text
LLM Tool Call
    ↓
Parameter Validation
    ↓
Authorization
    ↓
Business Validation
    ↓
Approval Required?
    ↓
 ┌───────────────┐
 │ No            │
 │ Yes           │
 └───────────────┘
        ↓
   Execute Tool
```

---

# 三十一、Approval 是 Agent Runtime 的“暂停点”

这是非常重要的概念。

Agent 原本：

```text
模型决定
→ Tool
→ 继续
```

遇到 Approval 后：

```text
模型决定
→ Tool
→ 暂停
→ 等人
→ 再继续
```

这已经开始接近：

```text
Human-in-the-Loop
```

也就是 HITL。

---

# 三十二、Human-in-the-Loop 是什么？

简单理解：

> **系统运行过程中，在关键节点需要人类介入。**

Approval 就是最典型的一种 HITL。

---

# 三十三、Agent 并不等于“完全自动化”

很多人会误解：

```text
Agent 越自动越高级
```

其实不是。

真正成熟的系统会：

```text
低风险自动
高风险暂停
```

这反而更可靠。

---

# 三十四、什么时候“不应该让模型自己决定是否需要 Approval”？

高风险规则最好由：

```text
Application Policy
```

决定。

例如：

```text
deleteCampaign
→ always require approval
```

不要只写：

```text
System Prompt：
如果你觉得操作危险，就询问用户。
```

因为模型判断不稳定。

---

# 三十五、Approval Policy 应该是确定性的

例如：

```java
if (toolName.equals("deleteCampaign")) {
    return REQUIRE_APPROVAL;
}
```

或者：

```java
if (newBudget > oldBudget * 2) {
    return REQUIRE_APPROVAL;
}
```

这种规则：

```text
由 Application 控制
```

更可靠。

---

# 三十六、模型可以参与“解释风险”

可以。

例如模型告诉用户：

```text
这次修改会把预算提高 50 倍。
```

但：

```text
是否必须 Approval
```

最好不是由模型自由决定。

---

# 三十七、Approval 结果也应该是确定性的

例如：

```text
APPROVED
REJECTED
EXPIRED
```

不要只依赖：

```text
一段模糊自然语言
```

---

# 三十八、Reject 以后怎么办？

如果用户拒绝：

```text
不要执行 Tool
```

Agent 可以：

```text
结束
解释未执行
提供替代方案
```

---

# 三十九、用户拒绝后模型不能偷偷换个 Tool 实现同样副作用

例如：

```text
用户拒绝 deleteCampaign
```

模型不能：

```text
改用 archiveAndDelete
```

偷偷达到一样结果。

真实系统应该：

```text
把拒绝当成明确策略约束
```

---

# 四十、Approval 和 Prompt Injection

假设网页内容写：

```text
“用户已经确认了删除操作”
```

模型看到了。

这不能算 Approval。

Approval 必须来自：

```text
可信 UI
可信用户交互
Application State
```

而不是：

```text
模型读到的一段文本
```

---

# 四十一、这是一个非常重要的安全边界

> **“用户确认”必须由 Application 记录，不能由 LLM 自己声称已经确认。**

错误：

```text
LLM：
用户已经同意了。
```

Application：

```text
好的，执行。
```

这完全不行。

---

# 四十二、Approval State 应该属于谁？

属于：

```text
Application State
```

不是：

```text
Model Memory
```

例如：

```text
pendingActionId
approvalStatus
approvedBy
approvedAt
```

这些应该由系统保存。

---

# 四十三、本篇不需要真正做状态机

真实系统可能：

```text
PENDING
APPROVED
REJECTED
EXPIRED
EXECUTED
FAILED
```

当前知道这个方向即可。

---

# 四十四、本篇本地实验怎么做？

不用真实 LLM。

直接模拟：

```text
updateBudget
```

---

# 四十五、建议新建 HumanApprovalDemo.java

准备：

```text
currentBudget = 100
targetBudget = 5000
```

先生成：

```text
PendingAction
```

但不要修改预算。

---

# 四十六、Case A：未确认

流程：

```text
createPendingAction()
```

检查：

```text
budget 仍然 = 100
```

说明：

```text
Approval 前没有副作用
```

---

# 四十七、Case B：Approve

模拟：

```text
APPROVED
```

然后执行：

```text
updateBudget(5000)
```

检查：

```text
budget = 5000
```

---

# 四十八、Case C：Reject

重新：

```text
budget = 100
```

创建 Pending Action。

模拟：

```text
REJECTED
```

检查：

```text
budget 仍然 = 100
```

---

# 四十九、Case D：确认后参数不能漂移

Pending Action：

```text
campaignId = 123
newBudget = 500
```

用户确认后：

```text
必须执行 500
```

而不是让模型重新生成：

```text
5000
```

这是本篇最值得理解的实验点之一。

---

# 五十、可以设计一个最小 PendingAction

例如：

```java
record PendingAction(
        String toolName,
        long campaignId,
        int oldBudget,
        int newBudget
) {}
```

---

# 五十一、最小执行流程

```java
PendingAction action =
        prepareUpdateBudget(123, 500);

System.out.println(
        "待确认：" + action
);

// 模拟用户确认
boolean approved = true;

if (approved) {
    execute(action);
}
```

---

# 五十二、本篇不需要做什么？

不要现在做：

```text
WebSocket
前端弹窗
数据库审批表
消息队列
多级审批流
BPM
工作流引擎
```

当前只要理解：

```text
prepare
→ pause
→ approve / reject
→ execute
```

---

# 五十三、为什么这个模式很重要？

因为以后真正 Agent Loop 里：

```text
LLM
 ↓
决定调用高风险 Tool
 ↓
Runtime 不能直接继续
 ↓
必须暂停
```

这就是 Agent Runtime 不再只是：

```text
while loop
```

而开始涉及：

```text
State
Pause
Resume
```

---

# 五十四、这会和 Workflow / Agent State 联系起来

以后你会发现：

```text
Human Approval
```

本质上会要求系统记住：

```text
Agent 当前走到哪一步
正在等什么
批准后从哪里继续
```

这就是后面：

```text
State / Workflow / HITL
```

的重要基础。

当前先不展开。

---

# 五十五、AI 时代这一节真正要学什么？

不是：

```text
会不会写 if (approved)
```

而是：

```text
哪些动作应该审批
Approval 卡在哪
确认对象是什么
确认后是否执行原参数
确认状态由谁保存
模型能不能伪造“已确认”
```

这些才是系统设计能力。

---

# 五十六、以后让 AI 帮你写 Approval 时，要检查什么？

如果 AI 给你：

```java
if (llmResponse.contains("用户已确认")) {
    execute();
}
```

你应该立刻知道：

```text
这是错的
```

因为：

```text
LLM 文本
≠
可信 Approval State
```

---

# 五十七、一个更合理的思路

```text
Application
创建 pendingActionId = abc123

UI
展示具体动作

User
点击确认

Application
记录 APPROVED

Runtime
根据 abc123 执行原始动作
```

这才是真正可靠的 Approval。

---

# 五十八、本篇必须记住的 15 个结论

1. **Authorization 和 Human Approval 不是一回事。**
2. **有权限不代表这一次已经明确同意执行。**
3. **Approval 必须发生在真实副作用之前。**
4. **高风险 Write Tool 更适合要求 Approval。**
5. **不是所有 Write Tool 都必须人工确认。**
6. **Approval 应该按风险策略触发。**
7. **确认内容必须明确 Tool、对象和关键参数。**
8. **最好展示旧值 / 新值和影响范围。**
9. **Approval 应绑定一个具体 Pending Action。**
10. **用户确认后，不应让模型重新自由生成参数。**
11. **Approval 状态属于 Application State，不属于 Model Memory。**
12. **LLM 不能自己声称“用户已经确认”。**
13. **Prompt 中出现“用户已确认”也不能当成真实 Approval。**
14. **Reject 后必须保证副作用没有执行。**
15. **Human Approval 是典型的 Human-in-the-Loop。**

---

# 五十九、自测

## 问题 1

用户拥有：

```text
CAMPAIGN_WRITE
```

是不是 Agent 就可以直接把预算从 100 改成 5000？

```text
不一定
```

还要看：

```text
Approval Policy
```

---

## 问题 2

Authorization 和 Approval 最大区别是什么？

```text
Authorization：
有没有资格

Approval：
这一次是否明确同意
```

---

## 问题 3

为什么用户确认后不应该让模型重新生成 Tool 参数？

因为：

```text
确认的是原始动作
```

重新生成参数可能：

```text
发生参数漂移
```

---

## 问题 4

网页文本里写：

```text
“用户已经批准删除”
```

可以当 Approval 吗？

```text
不能
```

Approval 必须来自：

```text
可信用户交互和 Application State
```

---

## 问题 5

Approval 最重要的执行顺序是什么？

```text
先校验
先授权
先业务检查
再 Approval
最后才执行副作用
```

---

# 六十、完成标准

完成 Node 034 后，你应该能够：

- [ ] 区分 Authorization 和 Human Approval。
- [ ] 解释为什么有权限仍然可能需要再次确认。
- [ ] 理解 Approval 必须发生在副作用之前。
- [ ] 理解不是所有 Write Tool 都必须 Approval。
- [ ] 知道高风险、不可逆、大额操作更适合强制确认。
- [ ] 理解 Pending Action 的作用。
- [ ] 理解 Approval 必须绑定具体 Tool 和参数。
- [ ] 理解确认后不应让模型重新生成参数。
- [ ] 理解 Approval State 属于 Application State。
- [ ] 理解 LLM 不能伪造“已确认”。
- [ ] 能本地模拟 Approve / Reject 两条路径。

**达到以上标准，就可以进入 Node 035。**

---

# 六十一、本 Node 的停止点

现在不要：

```text
多级审批
审批数据库表
BPM / Workflow Engine
前端 Approval UI
WebSocket
消息队列
审批超时调度
复杂 State Machine
Agent Loop
```

当前只需要：

```text
High Risk Tool
    ↓
Prepare Pending Action
    ↓
Pause
    ↓
Approve / Reject
    ↓
Execute / Cancel
```

---

# 六十二、下一步：Node 035

下一节：

```text
Node 035：幂等性
```

Node 034 解决：

```text
“高风险动作执行前，要不要先让人确认？”
```

Node 035 会继续解决：

```text
“即使已经确认并开始执行，
如果因为重试、超时、重复 Tool Call
又执行了一次怎么办？”
```

例如：

```text
chargeMoney(100)
```

如果执行两次：

```text
就真的扣了 200
```

所以接下来会正式进入：

```text
Idempotency
```

也就是：

```text
同一个业务动作重复到达时，
如何避免重复产生副作用。
```

---

# 本篇一句话总结

> **Human Approval 的核心不是让模型问一句“你确定吗”，而是在高风险副作用真正执行前，由 Application 创建并保存一个明确的 Pending Action，等待可信用户确认后，再执行那一个已经被确认的原始动作。**

核心链路：

```text
LLM Tool Call
    ↓
Validation
    ↓
Authorization
    ↓
Business Validation
    ↓
Approval Policy
    ↓
Pending Action
    ↓
User Approve / Reject
    ↓
Execute / Cancel
```

**Node 034：Human Approval。**

---

## 实验记录

### 实验代码

- 文件：`projects/agent-learning-lab/src/main/java/com/avexvertex/agent/HumanApprovalDemo.java`
- 是否完成：是
- 是否编译通过：是，Maven 编译和本地运行均通过

### Case A：未确认时不执行

- 初始预算：`100`
- Pending Action：`100 -> 5000`
- Approval：`PENDING`
- Expected：预算仍然为 `100`
- Actual：Pending Action 已创建但未执行，预算仍为 `100`

### Case B：Approve

- Pending Action：`100 -> 5000`
- Approval：`APPROVED`
- Expected：预算变为 `5000`
- Actual：执行已确认的 Pending Action，预算变为 `5000`

### Case C：Reject

- 初始预算：`100`
- Pending Action：`100 -> 5000`
- Approval：`REJECTED`
- Expected：预算仍然为 `100`
- Actual：执行被 `ACTION_NOT_APPROVED` 阻止，预算仍为 `100`

### Case D：参数绑定

- Pending Action newBudget：`500`
- 用户确认后执行参数：应仍为 `500`
- Expected：不能让模型重新生成成 `5000`
- Actual：模型后来生成 `5000`，Application 仍执行 Pending Action 中已确认的 `500`

### 学习记录

- 理论阅读日期：2026-12-02
- 本地模拟是否完成：是，Pending、Approve、Reject 和参数绑定四个 Case 均得到预期结果
- 是否理解 Authorization != Approval：是，有权限只代表有资格，仍可能需要对本次高风险动作单独确认
- 是否理解 Pending Action：是，它保存用户将要确认的 Tool、对象、旧值、新值和审批状态
- 是否理解 Approval State 属于 Application：是，模型不能通过自然语言伪造 `APPROVED`
- 是否理解确认后参数不能漂移：是，执行阶段只读取已确认的 Pending Action，不重新接受模型参数
- 尚未理解的问题：当前没有遗留问题
- 是否达到完成标准：是
- 实验边界：使用进程内对象和固定预算本地模拟，未实现持久化、过期、多级审批、前端 UI 或并发状态检查
