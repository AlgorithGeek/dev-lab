# Node 032：Read Tool 与 Write Tool 到底有什么区别？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：轻量理论 + 本地对比篇  
> 学习定位：在已经掌握 Tool 参数校验、Tool Error 和 Tool Result 设计之后，正式区分“只读取信息的 Tool”和“会改变真实世界状态的 Tool”。  
> 本篇核心：**Read Tool 主要负责“观察世界”，Write Tool 会“改变世界”；两者的风险等级、重试策略、审批要求和幂等要求完全不同。**  
> 本篇边界：只建立 Read / Write Tool 的风险分层与副作用认知；不深入权限实现、Human Approval、幂等性细节和 Agent Loop。  
> 前置要求：Node 031 已完成，理解 Tool Result 应该 Relevant / Minimal / Structured / Safe。

---

# 一、为什么要专门区分 Read Tool 和 Write Tool？

前面我们的 Tool 基本都是：

```text
queryCampaign
queryBudget
queryMetrics
```

这些 Tool 有一个共同特点：

```text
只读取
不修改
```

例如：

```java
queryCampaign(123);
```

即使模型调用两次：

```text
queryCampaign(123)
queryCampaign(123)
```

通常结果只是：

```text
多查了一次
```

不会改变业务状态。

但如果 Tool 是：

```text
pauseCampaign
updateBudget
deleteCampaign
sendEmail
chargeMoney
```

性质就完全不一样。

它们会：

```text
改变数据库
改变外部平台状态
发送消息
扣钱
触发真实副作用
```

所以 Agent 工程里：

> **Read Tool 和 Write Tool 绝对不能按同一种风险等级处理。**

---

# 二、本篇最重要的一句话

> **Read Tool 的失败通常影响“拿不到信息”，Write Tool 的失败可能影响“真实世界已经被改了多少次”。**

---

# 三、什么是 Read Tool？

Read Tool：

```text
读取信息
但不修改业务状态
```

例如：

```text
queryCampaign
queryBudget
queryMetrics
queryAccount
searchDocument
getWeather
listOrders
```

主要行为是：

```text
Read
```

---

# 四、什么是 Write Tool？

Write Tool：

```text
会修改真实业务状态
```

例如：

```text
pauseCampaign
resumeCampaign
updateBudget
createCampaign
deleteCampaign
sendEmail
createTicket
refundOrder
chargeMoney
```

这些 Tool 有：

```text
Side Effect
```

也就是：

```text
副作用
```

---

# 五、什么叫“副作用”？

这里不是说：

```text
“坏影响”
```

而是程序设计里的 Side Effect：

> **函数执行后，外部世界发生了可观察变化。**

例如：

```java
queryBudget(123)
```

执行前后：

```text
数据库预算没变
```

而：

```java
updateBudget(123, 500)
```

执行后：

```text
数据库预算变成 500
```

这就是副作用。

---

# 六、Read Tool 和 Write Tool 最简单的对比

```text
Read Tool
→ 看

Write Tool
→ 改
```

例如：

```text
queryCampaign
→ 查看 Campaign

pauseCampaign
→ 修改 Campaign 状态
```

---

# 七、为什么 Write Tool 风险高很多？

因为模型不是完全确定性的程序。

它可能：

```text
理解错用户意图
选错 Tool
生成错参数
重复调用
因为 Timeout 再调一次
在 Agent Loop 中重复执行
```

如果这些发生在 Read Tool：

```text
通常只是多查一次
```

如果发生在 Write Tool：

```text
可能真实改错数据
```

---

# 八、一个非常重要的例子

用户说：

```text
帮我看看 campaign 123 为什么没效果
```

模型应该：

```text
queryCampaign
queryMetrics
queryBudget
```

但如果模型误选：

```text
pauseCampaign(123)
```

那就不是：

```text
回答错了
```

而是：

```text
业务真的被改了
```

这就是 Agent Safety 和普通聊天模型最大的区别之一。

---

# 九、Read Tool 通常更容易自动执行

例如：

```text
queryBudget
```

模型决定调用以后：

```text
Application
→ 校验参数
→ 校验权限
→ 执行
```

通常可以比较自动化。

因为风险较低。

---

# 十、Write Tool 通常需要更多护栏

例如：

```text
updateBudget
```

在真正执行前，可能需要：

```text
参数校验
权限校验
业务状态校验
Human Approval
幂等控制
审计日志
```

所以：

```text
Tool Calling
```

不应该理解成：

```text
模型说调用
→ Java 立即执行
```

尤其是 Write Tool。

---

# 十一、Read Tool 也不是“完全没风险”

例如：

```text
querySalary
queryCustomerPII
querySecretConfig
```

虽然都是：

```text
Read
```

但可能涉及：

```text
敏感数据
隐私
权限
```

所以：

```text
Read Tool
≠
绝对安全
```

只能说：

```text
通常没有修改副作用
```

---

# 十二、Write Tool 也不一定都同样危险

例如：

```text
addDraftNote
```

和：

```text
chargeMoney
```

都属于 Write。

但风险完全不同。

所以真实系统里还可能继续分：

```text
Low Risk Write
Medium Risk Write
High Risk Write
```

例如：

```text
修改草稿
→ 低风险

修改广告预算
→ 中高风险

退款 / 扣款
→ 高风险
```

---

# 十三、Tool 风险不是二元的

所以最终可以理解成：

```text
Read / Write
只是第一层分类
```

后面还可以继续加：

```text
Sensitivity
Business Impact
Reversibility
Cost
Permission Level
```

---

# 十四、什么叫 Reversibility？

就是：

```text
操作是否容易撤销
```

例如：

```text
pauseCampaign
```

可能可以：

```text
resumeCampaign
```

所以相对可逆。

但：

```text
sendEmail
```

发出去以后：

```text
撤不回来
```

再比如：

```text
deleteData
```

如果没有备份：

```text
可能不可逆
```

---

# 十五、为什么“可逆性”很重要？

因为 Agent 如果犯错：

```text
可逆操作
→ 还能修复

不可逆操作
→ 后果更严重
```

所以越不可逆：

```text
越需要严格护栏
```

---

# 十六、Read Tool 和 Retry

例如：

```text
queryCampaign(123)
```

第一次 Timeout。

如果这个 Tool：

```text
只读
没有副作用
```

通常可以：

```text
安全地再试一次
```

当然仍然要限制：

```text
最多几次
```

不能无限重试。

---

# 十七、Write Tool 和 Retry

例如：

```text
updateBudget(123, 500)
```

请求发送后：

```text
Timeout
```

问题来了：

```text
服务端到底有没有执行成功？
```

你不知道。

如果直接重试：

```text
可能执行两次
```

---

# 十八、这就是“执行状态不确定”

```text
Application
 ↓
发送 updateBudget
 ↓
Server 已执行
 ↓
Response 在网络中丢失
 ↓
Application Timeout
```

Application 看到的是：

```text
失败
```

但真实世界可能已经：

```text
成功修改
```

---

# 十九、为什么这会引出幂等性？

因为如果：

```text
第二次执行
```

应该尽量做到：

```text
不会重复产生副作用
```

这就是：

```text
Idempotency
```

Node 035 会专门学。

---

# 二十、Read Tool 和 Human Approval

通常：

```text
普通 Read Tool
```

不需要每次都让用户确认。

否则 Agent 会非常烦：

```text
“我要查一下预算，可以吗？”
“我要查一下状态，可以吗？”
“我要查一下指标，可以吗？”
```

---

# 二十一、Write Tool 和 Human Approval

某些 Write Tool 很适合：

```text
执行前暂停
```

例如：

```text
Agent：
我准备把 campaign 123 的每日预算
从 100 USD 调整到 500 USD。

是否确认？
```

用户：

```text
确认
```

然后：

```text
updateBudget()
```

这就是：

```text
Human Approval
```

Node 034 会正式讲。

---

# 二十二、不是所有 Write Tool 都必须人工审批

比如：

```text
保存草稿
增加临时备注
```

可能风险很低。

所以 Approval 不应该简单写成：

```text
所有 Write Tool
都弹确认
```

而应该：

```text
按风险设计
```

---

# 二十三、Read / Write Tool 和权限

例如：

```text
queryCampaign
```

用户可能有：

```text
READ_CAMPAIGN
```

但没有：

```text
EDIT_CAMPAIGN
```

所以：

```text
能查
≠
能改
```

这会自然引出 Node 033：

```text
Authorization
```

---

# 二十四、不要让模型自己判断权限

错误：

```text
System Prompt：
如果用户看起来像管理员，
就允许调用 updateBudget。
```

这是完全不可靠的。

应该：

```text
Application
从当前登录用户 Context
读取真实权限
```

然后：

```text
允许 / 拒绝 Tool
```

---

# 二十五、Read / Write 最好在 Tool Metadata 中体现吗？

可以。

例如 Tool Registry 未来可能有：

```java
enum ToolAccessType {
    READ,
    WRITE
}
```

或者：

```java
boolean hasSideEffect;
```

这样 Agent Runtime 可以：

```text
根据 Tool 类型套不同策略
```

但当前不要造 Tool Registry。

---

# 二十六、Tool Name 也可以帮助区分动作

例如：

```text
queryCampaign
getBudget
listCampaigns
```

通常看起来像：

```text
Read
```

而：

```text
updateBudget
pauseCampaign
deleteCampaign
```

通常看起来像：

```text
Write
```

但不能只靠名字判断。

例如：

```text
syncCampaign
```

到底 Read 还是 Write，并不明确。

真实系统应依赖：

```text
明确 Metadata / Policy
```

而不是字符串猜测。

---

# 二十七、一个推荐心智模型

```text
Tool
 ↓
它会不会改变外部状态？
 ↓
 ├─ 不会 → Read-like
 └─ 会   → Write-like
```

然后继续问：

```text
是否敏感？
是否可逆？
是否高成本？
是否需要审批？
是否可以安全重试？
```

---

# 二十八、一个很重要的风险矩阵

```text
Tool                  类型      副作用    可逆性       风险
----------------------------------------------------------
queryCampaign         Read      无       -           低
queryBudget           Read      无       -           低
queryCustomerPII      Read      无       -           中/高
addDraftNote          Write     有       易           低
pauseCampaign         Write     有       较易         中
updateBudget          Write     有       可修改回来   中/高
sendEmail             Write     有       很难撤回     高
chargeMoney           Write     有       复杂         极高
deletePermanentData   Write     有       不可逆       极高
```

最重要的是：

> **Read / Write 只是风险判断的起点，不是终点。**

---

# 二十九、本篇本地实验怎么做？

不用模型。

只做两个最小 Tool：

```text
queryBudget
updateBudget
```

---

# 三十、建议新建 ReadWriteToolDemo.java

例如：

```java
public class ReadWriteToolDemo {

    private static int budget = 100;

    public static void main(String[] args) {

        System.out.println(queryBudget());

        updateBudget(500);

        System.out.println(queryBudget());
    }
}
```

---

# 三十一、Read Tool 示例

```java
private static int queryBudget() {
    return budget;
}
```

调用：

```text
queryBudget()
queryBudget()
queryBudget()
```

预算：

```text
不会变化
```

---

# 三十二、Write Tool 示例

```java
private static void updateBudget(
        int newBudget
) {
    budget = newBudget;
}
```

调用：

```text
updateBudget(500)
```

之后：

```text
状态真的改变
```

---

# 三十三、可以再模拟一个“重复调用”

例如：

```java
increaseBudget(100);
increaseBudget(100);
```

如果原预算：

```text
100
```

结果：

```text
300
```

这能直观看到：

```text
重复 Write Call
```

可能真的产生重复副作用。

---

# 三十四、为什么这里更推荐 increaseBudget 而不是 updateBudget？

因为：

```text
updateBudget(500)
updateBudget(500)
```

重复两次可能结果仍然是：

```text
500
```

它天然比较接近幂等。

但：

```text
increaseBudget(100)
increaseBudget(100)
```

会：

```text
+200
```

更容易感受到：

```text
重复执行风险
```

---

# 三十五、这其实已经在给 035 铺路

未来会正式讨论：

```text
updateBudget(500)
```

和：

```text
increaseBudget(100)
```

在幂等性上的不同。

当前只观察现象。

---

# 三十六、本篇实验不需要做真实副作用

不要：

```text
真的改数据库
真的发邮件
真的改广告预算
```

本地变量模拟已经足够。

---

# 三十七、AI 时代这一节最重要的是什么？

不是：

```text
会写 queryBudget()
会写 updateBudget()
```

这些 AI 当然会。

你真正要判断的是：

```text
这个 Tool 是 Read 还是 Write？
风险等级是什么？
能不能自动执行？
能不能自动重试？
需不需要审批？
是否需要幂等？
```

这些属于：

```text
系统设计判断
```

---

# 三十八、以后让 AI 生成 Tool 时，你要会检查什么？

例如 AI 给你：

```java
@Tool
public void deleteCampaign(long campaignId) {
    repository.deleteById(campaignId);
}
```

你不能只看：

```text
代码能不能跑
```

还要马上想到：

```text
权限呢？
审批呢？
审计呢？
幂等呢？
是否可恢复？
是否应该软删除？
模型能不能直接调用？
```

这就是 Agent Engineer 的工程意识。

---

# 三十九、本篇必须记住的 15 个结论

1. **Read Tool 主要读取信息，Write Tool 会改变外部状态。**
2. **Write Tool 的核心特征是 Side Effect。**
3. **Read Tool 通常更容易自动执行。**
4. **Write Tool 通常需要更多安全护栏。**
5. **Read Tool 也可能因为敏感数据而高风险。**
6. **Write Tool 风险也有高低之分。**
7. **可逆性是判断 Write Tool 风险的重要因素。**
8. **Read Tool 通常更容易安全重试。**
9. **Write Tool Timeout 后可能出现“执行状态不确定”。**
10. **Write Tool 不能因为 retryable=true 就直接无脑重试。**
11. **Human Approval 通常更常见于高风险 Write Tool。**
12. **Read 权限和 Write 权限通常应该分开。**
13. **不能让 LLM 自己判断用户是否有权限。**
14. **Read / Write 是风险分类的起点，不是终点。**
15. **Agent 工程必须把 Tool 的副作用当成一等设计问题。**

---

# 四十、自测

## 问题 1

下面哪个属于 Write Tool？

```text
queryBudget
updateBudget
```

答案：

```text
updateBudget
```

因为它会：

```text
改变真实业务状态
```

---

## 问题 2

Read Tool 是不是一定安全？

```text
不是
```

例如：

```text
queryCustomerPII
```

虽然只读，但可能涉及：

```text
敏感数据
```

---

## 问题 3

为什么 Write Tool Timeout 后不能直接重试？

因为：

```text
你可能不知道第一次到底有没有成功执行
```

再次执行可能：

```text
产生重复副作用
```

---

## 问题 4

所有 Write Tool 都必须 Human Approval 吗？

```text
不一定
```

应该：

```text
按风险等级判断
```

---

## 问题 5

为什么 `increaseBudget(100)` 比 `updateBudget(500)` 更容易展示重复执行风险？

因为：

```text
increaseBudget
每执行一次都会继续累加
```

而：

```text
updateBudget(500)
重复设置同一个值
最终状态可能不变
```

---

# 四十一、完成标准

完成 Node 032 后，你应该能够：

- [ ] 明确区分 Read Tool 和 Write Tool。
- [ ] 解释什么叫 Side Effect。
- [ ] 解释为什么 Write Tool 风险更高。
- [ ] 理解 Read Tool 也可能因为敏感数据而高风险。
- [ ] 理解 Reversibility 为什么重要。
- [ ] 解释为什么 Read Tool 通常更容易重试。
- [ ] 解释 Write Tool Timeout 的“执行状态不确定”问题。
- [ ] 理解为什么 Write Tool 会引出 Approval 和 Idempotency。
- [ ] 知道 Read / Write 权限应该由 Application 判断。
- [ ] 能用本地变量演示 Read 和 Write 的差别。

**达到以上标准，就可以进入 Node 033。**

---

# 四十二、本 Node 的停止点

现在不要：

```text
完整 RBAC
权限框架
Human Approval 流程实现
幂等 Key
分布式锁
事务
真实数据库写操作
真实广告平台修改
Agent Loop
```

当前只需要：

```text
Tool
 ↓
是否改变外部状态？
 ↓
Read / Write
 ↓
风险不同
 ↓
策略不同
```

---

# 四十三、下一步：Node 033

下一节：

```text
Node 033：权限
```

032 解决：

```text
“这个 Tool 是只读还是会修改？”
```

033 会继续追问：

```text
“就算模型想调用，
当前用户真的有资格调用吗？”
```

例如：

```text
用户能 queryCampaign
```

不代表：

```text
用户能 pauseCampaign
```

更不能因为：

```text
LLM 说可以
```

就绕过真实 Authorization。

---

# 本篇一句话总结

> **Read Tool 主要负责观察世界，Write Tool 会改变世界；一旦 Tool 有副作用，就必须重新考虑权限、审批、重试、可逆性和幂等性。**

核心关系：

```text
Read Tool
→ 读
→ 通常无业务副作用
→ 自动化空间更大

Write Tool
→ 改
→ 有真实副作用
→ 需要更多护栏
```

**Node 032：Read Tool 与 Write Tool。**

---

## 实验记录

### 实验代码

- 文件：`projects/agent-learning-lab/src/main/java/com/avexvertex/agent/ReadWriteToolDemo.java`
- 是否完成：未创建独立 Demo，按学习收益主动跳过
- 是否编译通过：不适用

### Case A：Read Tool

- 初始预算：`100`
- 调用：`queryBudget()`
- Expected：返回 `100`，状态不改变
- Actual：未执行，本节按理论学习完成

### Case B：Write Tool

- 调用：`updateBudget(500)`
- Expected：预算变为 `500`
- Actual：未执行，本节按理论学习完成

### Case C：重复副作用

建议模拟：

```java
increaseBudget(100);
increaseBudget(100);
```

- Expected：重复执行会产生两次副作用
- Actual：未执行，重复 Write Tool 的风险在后续 Approval 与幂等 Demo 中继续验证

### 学习记录

- 理论阅读日期：2026-12-02
- 本地对比是否完成：未执行，Read / Write、副作用和 Retry 风险属于已有后端基础，主动跳过低增量 Demo
- 是否理解 Side Effect：是，Read Tool 主要观察状态，Write Tool 会改变真实业务状态
- 是否理解 Write Tool Retry 风险：是，执行状态不确定时重复调用可能重复产生副作用
- 是否理解 Read / Write 只是风险分类起点：是，具体策略还取决于可逆性、权限、风险等级、Approval 与幂等性
- 尚未理解的问题：当前没有遗留问题
- 是否达到完成标准：按本次理论学习范围完成，未把跳过的本地对比记为已执行
