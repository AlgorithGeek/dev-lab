# Node 035：Agent Tool 的幂等性到底是什么？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：轻量理论 + 本地模拟篇  
> 学习定位：在已经理解 Read / Write Tool、权限和 Human Approval 之后，补上进入 Agent Loop 前最后一个关键执行护栏：如何避免同一个写操作因为超时、重试、重复 Tool Call 或恢复执行而产生重复副作用。  
> 本篇核心：**Agent 可以重复“提出同一个动作”，但真实世界不能因此被重复修改。**  
> 本篇边界：只学习幂等性的核心思想、幂等键、重复请求识别与执行结果复用；不展开分布式锁、事务消息、Exactly Once、Redis 实现、数据库唯一索引细节和完整重试框架。  
> 前置要求：Node 034 已完成，理解高风险 Write Tool 可以先形成 Pending Action，用户确认后再执行原始动作。

---

# 一、为什么 Agent Loop 之前必须先学幂等性？

前面我们已经知道：

```text
Read Tool
→ 通常只是读取

Write Tool
→ 会产生真实副作用
```

还知道：

```text
Write Tool Timeout
```

可能出现：

```text
Application 以为失败了
但服务端其实已经执行成功
```

现在假设以后 Agent Loop 运行起来：

```text
LLM
 ↓
Tool Call
 ↓
Tool Result
 ↓
LLM 再决定
 ↓
Tool Call
 ↓
...
```

如果模型因为：

```text
没看到结果
误判
重试
恢复任务
重复推理
```

再次调用同一个 Write Tool：

```text
会怎么样？
```

这就是 Node 035 要解决的问题。

---

# 二、本篇最重要的一句话

> **幂等性的目标不是“绝不收到重复请求”，而是“即使收到重复请求，也不要重复产生业务副作用”。**

---

# 三、什么叫幂等？

最简单理解：

```text
同一个业务动作
执行一次
和执行多次

最终业务结果应该一致
```

例如：

```text
把预算设置为 500
```

执行一次：

```text
budget = 500
```

执行两次：

```text
budget = 500
```

最终状态一样。

---

# 四、一个天然接近幂等的操作

例如：

```java
updateBudget(123, 500);
```

如果语义是：

```text
“把预算设置成 500”
```

那么：

```text
执行 1 次
→ 500

执行 2 次
→ 500
```

这类操作：

```text
天然更容易做成幂等
```

---

# 五、一个明显非幂等的操作

例如：

```java
increaseBudget(123, 100);
```

初始：

```text
100
```

执行一次：

```text
200
```

执行两次：

```text
300
```

结果不同。

所以它不是天然幂等。

---

# 六、再看一个更危险的例子

```java
chargeMoney(userId, 100);
```

执行一次：

```text
扣 100
```

执行两次：

```text
扣 200
```

如果重复 Tool Call 发生在这种操作上：

```text
后果非常严重
```

---

# 七、Agent 为什么特别容易遇到重复执行？

因为 Agent 不是普通的一次性 REST 请求。

它可能存在：

```text
LLM 重复 Tool Call
Tool Timeout
Application Retry
任务恢复
Agent Loop 重复判断
网络重试
消息重复投递
用户重复点击确认
```

所以：

> **Agent Runtime 必须默认“重复调用可能发生”。**

---

# 八、不要把“模型应该不会重复调用”当成安全策略

错误想法：

```text
Prompt 写清楚：
“不要重复调用同一个 Tool”
```

这只能：

```text
降低概率
```

不能：

```text
保证安全
```

Prompt：

```text
不是幂等机制
```

---

# 九、幂等性属于 Application，不属于 LLM

LLM 可以：

```text
重复提出同一个动作
```

Application 必须判断：

```text
这个动作是不是已经执行过？
```

所以真正的防线是：

```text
Application State
```

而不是：

```text
模型记忆
```

---

# 十、什么是幂等键？

最常见的思想是：

```text
给一个业务动作一个唯一 ID
```

例如：

```text
idempotencyKey = "budget-update-abc123"
```

第一次请求：

```text
abc123
→ 执行
→ 保存结果
```

第二次又收到：

```text
abc123
```

Application：

```text
发现已经执行过
→ 不再重复执行
→ 返回之前结果
```

---

# 十一、最重要的不是“请求是否一样”，而是“业务动作是否一样”

例如这两次：

```json
{
  "campaignId": 123,
  "newBudget": 500
}
```

看起来一样。

但可能分别代表：

```text
用户上午的一次修改
用户下午又主动改成 500
```

所以不能简单地说：

```text
参数相同
= 同一个请求
```

---

# 十二、为什么不能只用参数做去重？

因为合法场景里：

```text
同样参数
```

可能确实需要再次执行。

例如：

```text
sendEmail(to=A, content=B)
```

今天发送一次。

明天又发送一次。

参数可能完全一样。

但：

```text
是两个不同业务动作
```

---

# 十三、幂等键应该表示“这一次业务意图”

所以更好的思路是：

```text
每一次明确业务动作
都有一个 actionId / requestId
```

例如 Node 034 的：

```text
Pending Action
```

就非常适合作为来源。

---

# 十四、Human Approval 和幂等性可以自然连接

Node 034：

```text
Pending Action
actionId = abc123
tool = updateBudget
campaignId = 123
newBudget = 500
```

用户确认：

```text
abc123 = APPROVED
```

执行时：

```text
idempotencyKey = abc123
```

这样即使后面：

```text
execute(abc123)
execute(abc123)
execute(abc123)
```

也只真正执行一次。

---

# 十五、这是一条非常自然的链路

```text
LLM Tool Call
    ↓
Pending Action
    ↓
actionId
    ↓
User Approval
    ↓
Execute with idempotencyKey
    ↓
Record Execution
```

---

# 十六、第一次执行时发生什么？

例如：

```text
key = abc123
```

Application：

```text
1. 检查 abc123 是否执行过
2. 没有
3. 执行业务操作
4. 保存执行状态和结果
5. 返回结果
```

---

# 十七、第二次重复执行时发生什么？

Application：

```text
1. 检查 abc123
2. 已执行
3. 不再次修改业务状态
4. 返回第一次结果
```

---

# 十八、这就是“结果复用”

幂等不只是：

```text
拒绝第二次请求
```

更好的体验通常是：

```text
告诉调用方：
这件事已经完成过了
这里是之前的结果
```

---

# 十九、一个最小幂等记录

概念上可以是：

```text
key
status
result
```

例如：

```text
abc123
SUCCESS
budget=500
```

真实系统还可能保存：

```text
createdAt
userId
toolName
resourceId
requestHash
```

当前不用展开。

---

# 二十、为什么要保存 Tool Result？

因为重复请求到来时：

```text
不应该重新执行
```

但调用方仍然需要：

```text
一个确定结果
```

所以可以返回：

```text
第一次执行的结果
```

---

# 二十一、幂等状态可能有哪些？

最简单可以想成：

```text
PROCESSING
SUCCESS
FAILED
```

例如：

```text
abc123
PROCESSING
```

说明另一个线程已经在执行。

---

# 二十二、为什么 PROCESSING 很重要？

假设两个请求几乎同时到达：

```text
Request A
Request B
```

如果都看到：

```text
“还没有执行”
```

然后都执行：

```text
还是会重复副作用
```

所以真实幂等实现还要处理：

```text
并发
```

---

# 二十三、但本篇不深入并发幂等

这里只建立意识：

```text
“查一下有没有记录”
```

在真实并发系统里：

```text
可能不够
```

以后如果做生产实现，会需要：

```text
数据库唯一约束
原子操作
锁
Redis
事务
```

但这些不是当前 Agent 主线重点。

---

# 二十四、幂等和数据库事务是一回事吗？

不是。

事务解决：

```text
一组操作要么都成功
要么都失败
```

幂等解决：

```text
同一个业务动作重复到达
不要重复产生副作用
```

两者经常一起出现，但不是同一个问题。

---

# 二十五、幂等和 Retry 是什么关系？

Retry 会提高：

```text
重复请求概率
```

幂等则让：

```text
安全 Retry 成为可能
```

所以：

```text
Retry
+
Idempotency
```

经常是一对。

---

# 二十六、没有幂等时，Write Tool Retry 为什么危险？

例如：

```text
chargeMoney(100)
```

第一次：

```text
Server 扣款成功
Response 丢失
```

客户端：

```text
Timeout
```

然后 Retry：

```text
再次扣款
```

结果：

```text
扣了 200
```

---

# 二十七、有幂等键以后

第一次：

```text
key = pay-abc
charge 100
→ SUCCESS
```

Retry：

```text
key = pay-abc
```

Application：

```text
发现 pay-abc 已成功
→ 返回原结果
→ 不再次扣款
```

---

# 二十八、Tool Call ID 能不能直接当幂等键？

不一定。

模型 API 返回的：

```text
tool_call_id
```

主要用于：

```text
协议关联
```

例如：

```text
哪个 Tool Result
对应哪个 Tool Call
```

它不一定适合作为：

```text
跨重试 / 跨恢复 / 跨请求的业务幂等键
```

---

# 二十九、为什么 tool_call_id 不一定够？

因为模型重新请求后：

```text
可能产生新的 tool_call_id
```

但业务上：

```text
其实还是同一个动作
```

所以：

> **协议 ID 和业务幂等 ID 不应该自动视为同一个概念。**

---

# 三十、什么更适合做业务幂等 ID？

例如：

```text
pendingActionId
orderOperationId
paymentRequestId
workflowStepId
businessCommandId
```

这些由：

```text
Application
```

生成和管理。

---

# 三十一、模型应该生成 idempotencyKey 吗？

通常：

```text
不应该把安全性依赖在 LLM 自己生成的 Key 上
```

因为模型可能：

```text
忘记
重复
改变
伪造
```

Key 应由：

```text
Application
```

创建。

---

# 三十二、这是和 userId / tenantId 一样的原则

安全和执行上下文：

```text
userId
tenantId
permission
approvalState
idempotencyKey
```

通常都应该：

```text
来自 Application
```

而不是：

```text
来自 LLM
```

---

# 三十三、天然幂等和人工幂等

## 天然幂等

例如：

```text
setStatus(PAUSED)
updateBudget(500)
```

重复执行：

```text
最终状态相同
```

---

## 人工幂等

例如：

```text
chargeMoney(100)
sendEmail(...)
increaseBudget(100)
```

本身重复会产生副作用。

需要：

```text
idempotencyKey
```

帮助控制。

---

# 三十四、天然幂等是不是就完全不用防重复？

也不能绝对这么说。

例如：

```text
updateBudget(500)
```

虽然最终状态相同，但每次调用可能还会：

```text
发送通知
写审计记录
触发下游事件
计费
```

所以表面状态幂等：

```text
不等于整个副作用链完全幂等
```

---

# 三十五、这是一个非常重要的工程判断

不要只看：

```text
数据库最终值一样
```

还要看：

```text
整个操作有没有其他副作用
```

---

# 三十六、Read Tool 需要幂等吗？

大多数普通 Read Tool：

```text
重复调用不会修改业务状态
```

所以幂等问题没有 Write Tool 那么突出。

但重复 Read 仍可能：

```text
浪费 Token
浪费 API 成本
触发限流
增加延迟
```

这属于：

```text
效率问题
```

而不是主要的副作用安全问题。

---

# 三十七、Agent Loop 为什么会放大幂等问题？

因为 Agent Loop 本质上允许：

```text
模型不断重新决策
```

例如：

```text
Thought / Decision 1
→ updateBudget

Tool Result 丢失

Decision 2
→ updateBudget again
```

所以进入 Loop 后：

```text
重复动作
```

会变得更自然、更常见。

---

# 三十八、这就是为什么 035 放在 036 前面

路线顺序是：

```text
032 Read / Write
033 Permission
034 Approval
035 Idempotency
036 Agent Loop
```

非常合理。

因为在给 Agent：

```text
连续行动能力
```

之前，先把 Write Tool 的几个关键护栏补齐。

---

# 三十九、一个推荐执行链路

现在我们已经可以把链路写得比较完整：

```text
LLM Tool Call
    ↓
Parameter Validation
    ↓
Authorization
    ↓
Business Validation
    ↓
Approval（必要时）
    ↓
Idempotency Check
    ↓
Tool Execution
    ↓
Record Result
    ↓
Tool Result
```

---

# 四十、幂等检查应该发生在什么时候？

原则上：

```text
真正产生副作用之前
```

例如：

```text
Approval 已完成
 ↓
检查 idempotencyKey
 ↓
如果已成功
    → 返回旧结果
否则
    → 执行
```

---

# 四十一、如果之前失败了怎么办？

这就比较复杂了。

例如：

```text
status = FAILED
```

能不能再试？

要看：

```text
失败发生在哪一步
是否已经产生副作用
操作是否可安全重试
```

当前不深入。

只记住：

> **FAILED 不一定意味着“绝对没执行过”。**

---

# 四十二、最危险的是 UNKNOWN 状态

例如：

```text
发送请求
 ↓
下游执行成功
 ↓
响应丢失
```

本地不知道结果。

这时：

```text
UNKNOWN
```

是最麻烦的。

通常需要：

```text
查询操作状态
业务对账
幂等接口
```

当前只建立意识。

---

# 四十三、本篇不研究 Exactly Once

分布式系统里经常会听到：

```text
At Most Once
At Least Once
Exactly Once
```

这些很重要，但会把学习路线带进：

```text
消息队列
分布式事务
事件处理
```

当前 Agent 主线不需要展开。

---

# 四十四、你现在只需要掌握一个工程目标

```text
同一个业务动作
如果重复到达
不要重复产生业务副作用
```

够了。

---

# 四十五、本篇实验：本地模拟幂等键

不需要模型。

不需要数据库。

直接用：

```java
Map<String, ToolResult>
```

模拟幂等记录。

---

# 四十六、建议新建 ToolIdempotencyDemo.java

例如：

```java
private static int balance = 1000;

private static final Map<String, ToolResult>
        IDEMPOTENCY_STORE = new HashMap<>();
```

模拟：

```text
chargeMoney
```

---

# 四十七、为什么用 chargeMoney 做 Demo？

因为：

```text
重复副作用非常明显
```

初始余额：

```text
1000
```

执行：

```text
chargeMoney(100)
```

一次：

```text
900
```

两次：

```text
800
```

很好理解。

---

# 四十八、先看没有幂等保护

```java
chargeMoney(100);
chargeMoney(100);
```

结果：

```text
1000
→ 900
→ 800
```

说明：

```text
重复调用
= 重复副作用
```

---

# 四十九、再加入 idempotencyKey

调用：

```text
chargeMoney(
  key="payment-001",
  amount=100
)
```

第一次：

```text
余额 1000 → 900
保存 payment-001 的结果
```

第二次：

```text
payment-001 已存在
→ 不再次扣款
→ 返回之前结果
```

余额仍然：

```text
900
```

---

# 五十、最小伪代码

```java
ToolResult execute(
        String idempotencyKey,
        int amount
) {
    if (store.containsKey(idempotencyKey)) {
        return store.get(idempotencyKey);
    }

    ToolResult result = chargeMoney(amount);

    store.put(
        idempotencyKey,
        result
    );

    return result;
}
```

---

# 五十一、这个 Demo 有一个生产级缺陷

这段：

```java
if (!store.containsKey(key)) {
    execute();
    store.put(key, result);
}
```

在并发下：

```text
不是原子的
```

两个线程可能一起通过检查。

所以：

```text
Demo 只能帮助理解概念
```

不能直接当生产实现。

---

# 五十二、为什么要明确这个边界？

因为我们现在的目标是：

```text
学 Agent 工程思想
```

不是：

```text
顺便完整学一遍分布式幂等
```

以后真正做生产系统再根据技术栈选择：

```text
数据库唯一键
Redis
锁
事务
业务状态机
```

---

# 五十三、Case A：无幂等保护

```text
balance = 1000
```

连续两次：

```text
charge(100)
```

期待：

```text
balance = 800
```

用于证明：

```text
重复副作用真实存在
```

---

# 五十四、Case B：相同 Key 重复执行

重置：

```text
balance = 1000
```

执行两次：

```text
key = payment-001
amount = 100
```

期待：

```text
balance = 900
```

第二次：

```text
复用第一次结果
```

---

# 五十五、Case C：不同 Key

执行：

```text
payment-001
payment-002
```

即使 amount 都是：

```text
100
```

也应该：

```text
分别执行
```

因为：

```text
这是两个业务动作
```

---

# 五十六、Case D：同一个 Key 但参数变了

例如第一次：

```text
key = payment-001
amount = 100
```

第二次：

```text
key = payment-001
amount = 500
```

这很危险。

---

# 五十七、同 Key 不同参数应该怎么办？

通常：

```text
拒绝
```

因为：

```text
同一个业务动作 ID
却出现不同业务内容
```

这说明：

```text
调用方发生了冲突
```

---

# 五十八、为什么不能直接返回第一次结果？

如果第二次是：

```text
amount = 500
```

你静默返回：

```text
第一次 100 的结果
```

调用方可能误以为：

```text
500 已经执行成功
```

所以真实幂等设计经常会保存：

```text
request fingerprint / request hash
```

并比较请求是否一致。

---

# 五十九、本篇只需要知道“参数一致性检查”

不用实现真正 Hash。

Demo 可以直接记录：

```text
amount
```

然后：

```text
同 key + 同 amount
→ 返回旧结果

同 key + 不同 amount
→ CONFLICT
```

---

# 六十、这就是一个更完整的最小规则

```text
第一次 Key
→ 执行并记录

重复 Key + 相同参数
→ 不执行，复用结果

重复 Key + 不同参数
→ 拒绝
```

---

# 六十一、幂等错误应该让模型知道吗？

可以返回安全结果：

```json
{
  "success": false,
  "errorType": "IDEMPOTENCY_CONFLICT",
  "message": "同一业务动作 ID 对应了不同参数"
}
```

但完整错误设计可以以后结合 Agent Loop 再看。

---

# 六十二、AI 时代这一节真正要掌握什么？

不是：

```text
会不会写 HashMap
```

也不是：

```text
背 Redis SETNX
```

真正重要的是看到一个 Write Tool 就会想到：

```text
会不会重复执行？
重复执行会有什么后果？
有没有业务动作 ID？
相同 Key 怎么处理？
不同参数冲突怎么办？
结果能不能复用？
```

---

# 六十三、以后 AI 给你生成 Write Tool 时，你要检查什么？

例如：

```java
@Tool
public void chargeMoney(
        long userId,
        BigDecimal amount
) {
    paymentService.charge(
        userId,
        amount
    );
}
```

你要马上想到：

```text
如果模型调用两次呢？
如果 HTTP Timeout 后 Retry 呢？
幂等 Key 从哪来？
Key 是 Application 生成的吗？
重复请求会不会再次扣款？
```

---

# 六十四、最危险的设计之一

```text
模型生成：
idempotencyKey
```

然后 Application 盲信。

比如模型第二次：

```text
换了一个新 Key
```

那幂等保护就被绕过了。

所以：

> **幂等上下文必须由 Application 控制。**

---

# 六十五、Agent Loop 前，我们现在已经有哪些护栏？

从 029 开始：

```text
029 参数校验
→ 参数不能乱来

030 Tool Error
→ 执行失败要可控

031 Tool Result
→ 返回给模型的数据要可控

032 Read / Write
→ 区分有没有副作用

033 Permission
→ 用户有没有资格做

034 Human Approval
→ 这一次是否明确同意

035 Idempotency
→ 重复到达也不能重复副作用
```

---

# 六十六、这七个 Node 合起来解决什么？

一句话：

> **让 Tool Calling 从“能调用 Java 方法”，升级为“可以比较放心地驱动真实业务动作”。**

---

# 六十七、下一步为什么终于可以学 Agent Loop？

因为到目前为止：

```text
模型只能偶尔调一次 Tool
```

即使出错：

```text
影响范围有限
```

但 Agent Loop 会让模型拥有：

```text
连续决策
连续调用
连续观察结果
再连续行动
```

这会把所有风险放大。

所以在 036 前先补齐这些护栏，是合理的。

---

# 六十八、本篇必须记住的 15 个结论

1. **幂等的目标是防止重复业务副作用。**
2. **重复请求本身不可怕，重复副作用才可怕。**
3. **Agent Loop、Retry、Timeout 都会增加重复执行概率。**
4. **Prompt 不能代替幂等机制。**
5. **幂等属于 Application，不属于 LLM。**
6. **幂等键应该标识一次明确业务动作。**
7. **不能简单用“参数一样”判断是不是同一个业务动作。**
8. **幂等 Key 通常应由 Application 生成。**
9. **tool_call_id 不一定等于业务幂等 ID。**
10. **重复 Key + 相同参数通常应该复用旧结果。**
11. **重复 Key + 不同参数通常应该拒绝。**
12. **天然幂等不代表所有隐藏副作用都幂等。**
13. **Write Tool 比 Read Tool 更需要关注幂等。**
14. **真实并发幂等需要原子性，本篇 Demo 不解决生产实现。**
15. **进入 Agent Loop 前，Write Tool 必须有重复执行意识。**

---

# 六十九、自测

## 问题 1

幂等是不是意味着：

```text
系统绝对不会收到重复请求？
```

答案：

```text
不是
```

而是：

```text
即使重复到达
也不要重复产生业务副作用
```

---

## 问题 2

下面哪个更天然幂等？

```text
updateBudget(500)

increaseBudget(100)
```

答案：

```text
updateBudget(500)
```

因为重复设置同一个目标值：

```text
最终状态通常一样
```

---

## 问题 3

tool_call_id 能不能天然当作业务幂等 Key？

```text
不能直接假设
```

它主要是：

```text
模型协议中的 Tool Call 关联 ID
```

业务幂等 ID 应由：

```text
Application
```

明确设计。

---

## 问题 4

相同 idempotencyKey：

```text
第一次 amount=100
第二次 amount=500
```

应该怎么办？

```text
拒绝 / 冲突
```

不能把它们当同一个合法请求。

---

## 问题 5

为什么 Approval 的 pendingActionId 很适合拿来做幂等动作 ID？

因为它已经表示：

```text
一个具体、已经绑定参数的业务动作
```

而且由：

```text
Application
```

管理。

---

# 七十、完成标准

完成 Node 035 后，你应该能够：

- [ ] 用自己的话解释幂等。
- [ ] 解释为什么 Agent 特别容易发生重复 Tool Call。
- [ ] 区分天然幂等和非幂等操作。
- [ ] 解释为什么 Write Tool Retry 风险高。
- [ ] 理解 idempotencyKey 的作用。
- [ ] 理解 Key 应该表示一次业务动作，而不是简单参数集合。
- [ ] 理解为什么幂等 Key 不应该依赖 LLM 自己生成。
- [ ] 理解 tool_call_id 和业务幂等 ID 的区别。
- [ ] 解释重复 Key + 相同参数应该怎样处理。
- [ ] 解释重复 Key + 不同参数为什么应该冲突。
- [ ] 知道本地 HashMap Demo 不代表生产级并发安全。
- [ ] 能本地模拟一次“重复调用但只执行一次”的 Write Tool。

**达到以上标准，就可以进入 Node 036：Agent Loop。**

---

# 七十一、本 Node 的停止点

现在不要：

```text
Redis SETNX
Redisson Lock
数据库唯一索引实现
分布式锁
消息队列 Exactly Once
事务消息
Outbox Pattern
Saga
分布式事务
完整 Payment Idempotency Framework
```

当前只需要：

```text
Business Action
    ↓
Application 生成唯一 Action ID
    ↓
Idempotency Check
    ↓
第一次？
 ├─ 是 → Execute + Record Result
 └─ 否 → Reuse Result / Reject Conflict
```

---

# 七十二、下一步：Node 036

下一节终于进入：

```text
Node 036：Agent Loop
```

到这里，Tool Calling 基础已经经历：

```text
Tool Definition
Tool Schema
Dispatcher
完整 Tool Call
多 Tool Selection
Description
Validation
Error
Result
Read / Write
Permission
Approval
Idempotency
```

下一步要做的是把这些东西真正串起来：

```text
User
 ↓
LLM
 ↓
Tool Call
 ↓
Execute
 ↓
Tool Result
 ↓
LLM
 ↓
可能再次 Tool Call
 ↓
再次 Execute
 ↓
...
 ↓
Final Answer
```

这才是：

```text
Agent Loop
```

也就是说，从 036 开始，我们不再只是研究：

```text
“一次 Tool Call 怎么工作”
```

而要正式研究：

> **一个 Agent 为什么能够连续观察、决策、行动，直到任务结束。**

这会重新进入：

```text
核心机制
完整 Java 实现
真实模型调用
状态变化
循环终止
```

学习强度也会重新提高。

---

# 本篇一句话总结

> **Agent Tool 的幂等性，就是由 Application 为一次真实业务动作建立稳定身份：即使模型、网络或 Runtime 让同一个 Write Tool 重复到达，也只允许业务副作用真正发生一次，并复用之前的执行结果。**

核心链路：

```text
Write Action
    ↓
Application Action ID
    ↓
Idempotency Check
    ↓
 ┌─────────────────────┐
 │ First Request       │
 │ Duplicate Request   │
 │ Conflict Request    │
 └─────────────────────┘
    ↓
Execute Once / Reuse / Reject
```

**Node 035：幂等性。**

---

## 实验记录

### 实验代码

- 文件：`projects/agent-learning-lab/src/main/java/com/avexvertex/agent/ToolIdempotencyDemo.java`
- 是否完成：是
- 是否编译通过：是，Maven 编译和本地运行均通过

### Case A：无幂等保护

- 初始余额：`1000`
- 调用：`charge(100)` 两次
- Expected：余额变为 `800`
- 目的：观察重复副作用
- Actual：连续执行两次，`Execution Count=2`，余额变为 `800`

### Case B：相同 Key 重复调用

- 初始余额：`1000`
- Key：`payment-001`
- Amount：`100`
- 调用次数：2
- Expected：只扣一次，余额为 `900`
- 第二次行为：复用第一次结果
- Actual：第一次 `reused=false`，第二次 `reused=true`，两次结果余额均为 `900`，实际只扣款一次

### Case C：不同 Key

- Key 1：`payment-001`
- Key 2：`payment-002`
- Amount：均为 `100`
- Expected：视为两个独立业务动作，执行两次
- Actual：两个结果均为 `reused=false`，余额依次变为 `900` 和 `800`

### Case D：相同 Key，不同参数

- 第一次：`payment-001 / 100`
- 第二次：`payment-001 / 500`
- Expected：拒绝并标记幂等冲突
- Actual：第二次返回 `IDEMPOTENCY_CONFLICT`，错误为 `同一幂等 Key 对应了不同 amount`，余额保持 `900`

### 学习记录

- 理论阅读日期：2026-12-02
- 本地模拟是否完成：是，无保护、相同 Key、不同 Key 和参数冲突四个 Case 均得到预期结果
- 是否理解 Idempotency != No Duplicate Request：是，重复请求可以到达，但业务副作用只能执行一次并复用已有结果
- 是否理解 Tool Call ID != Business Idempotency ID：是，Tool Call ID 标识一次模型协议调用，业务幂等 ID 标识一次真实业务意图
- 是否理解 Application 应控制 Idempotency Key：是，模型不能作为业务动作唯一身份的可信来源
- 是否理解 Demo 不代表生产级并发安全：是，本地 `HashMap` 的检查与写入不是并发原子操作
- 尚未理解的问题：当前没有遗留问题
- 是否达到完成标准：是
- 实验边界：单线程进程内 `HashMap` 模拟，没有数据库唯一约束、Redis、事务、持久化、失败恢复或并发竞争
