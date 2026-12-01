# Node 030：Tool Error 到底应该怎么处理？

> 所属阶段：Phase 2 / Tool Calling 与 Agent Loop  
> 笔记类型：轻量理论 + 本地模拟篇  
> 学习定位：在 Tool 参数已经通过校验后，理解 Tool 执行失败时应该怎样分类、怎样返回、以及哪些错误可以继续交给模型处理。  
> 本篇核心：**Tool Failure 不是“程序炸了就结束”，而是 Agent Runtime 必须显式处理的一种执行结果。**  
> 本篇边界：只研究 Tool Error 的分类与基本处理策略；暂不实现完整 Retry Framework、熔断、降级、权限、Human Approval、幂等性和 Agent Loop。  
> 前置要求：Node 029 已理解 `Schema != Runtime Validation`，并明确 LLM arguments 属于不可信输入。

---

# 一、029 解决了什么？

029 解决的是：

```text
模型给的参数不合法
        ↓
不要执行 Tool
```

例如：

```json
{
  "campaignId": -1
}
```

Application 可以直接拒绝：

```text
campaignId 必须大于 0
```

但现在假设参数完全合法：

```json
{
  "campaignId": 123
}
```

然后真正执行：

```java
queryCampaign(123);
```

结果：

```text
数据库超时
```

或者：

```text
Campaign 123 不存在
```

或者：

```text
下游 API 返回 503
```

这就不是参数问题了。

这是：

# Tool Error

---

# 二、本篇最重要的一句话

> **Tool Call 成功生成，不代表 Tool 执行一定成功。**

完整链路应该理解成：

```text
LLM
 ↓
Tool Call
 ↓
参数校验
 ↓
Tool Execution
 ↓
 ├─ Success
 └─ Failure
```

所以：

```text
Tool Result
```

不应该只考虑成功结果。

也要考虑：

```text
Tool Error Result
```

---

# 三、常见 Tool Error 有哪些？

先记住几个最常见的：

```text
1. Not Found
2. Timeout
3. Downstream API Error
4. Database Error
5. Invalid Business State
6. Unknown Error
```

---

# 四、Not Found

例如：

```text
queryCampaign(999999)
```

数据库没有这个对象。

结果：

```text
Campaign 不存在
```

这不是：

```text
系统故障
```

而是：

```text
业务层面的可预期失败
```

---

# 五、Timeout

例如：

```text
queryBudget(123)
```

调用下游广告平台 API：

```text
超过 3 秒没有响应
```

这属于：

```text
暂时性执行失败
```

它和：

```text
Campaign 不存在
```

性质完全不同。

---

# 六、Downstream API Error

例如：

```text
Google Ads API
Meta API
内部广告服务
```

返回：

```text
500
502
503
429
```

这类错误通常来自：

```text
外部依赖
```

---

# 七、Database Error

例如：

```text
数据库连接失败
SQL 超时
连接池耗尽
```

这类通常属于：

```text
基础设施 / 系统错误
```

---

# 八、Invalid Business State

例如：

```text
pauseCampaign(123)
```

但 Campaign 已经：

```text
ENDED
```

参数完全合法：

```text
campaignId=123
```

对象也存在。

但当前状态：

```text
不允许执行这个动作
```

这属于：

```text
业务状态错误
```

---

# 九、Unknown Error

例如：

```text
NullPointerException
UnexpectedException
```

这类错误：

```text
Application 没有预期到
```

通常不能把原始异常堆栈直接扔给模型。

---

# 十、Tool Error 不应该都变成一个字符串

最差的做法：

```text
ERROR
```

或者：

```text
失败了
```

模型拿到这种结果：

```text
几乎无法判断下一步
```

更合理的是：

```text
Error Type
Message
Retryable
```

---

# 十一、一个最小 Tool Error 结构

例如：

```json
{
  "success": false,
  "errorType": "NOT_FOUND",
  "message": "Campaign 123 不存在",
  "retryable": false
}
```

或者：

```json
{
  "success": false,
  "errorType": "TIMEOUT",
  "message": "查询 Campaign 超时",
  "retryable": true
}
```

当前不用做复杂 DTO。

先理解这个思想即可。

---

# 十二、为什么 retryable 很重要？

因为：

```text
Not Found
```

通常重试没有意义。

但：

```text
Timeout
503
429
```

可能是暂时性问题。

所以 Agent Runtime 至少应该能区分：

```text
永久失败
```

和：

```text
暂时失败
```

---

# 十三、但是不要让模型决定底层 Retry

例如：

```text
Tool Timeout
```

不建议把最底层网络重试完全交给 LLM：

```text
“你觉得要不要再试一次？”
```

因为：

```text
网络 Retry
```

通常应该由 Application 按确定性策略控制。

例如：

```text
最多重试 2 次
指数退避
只重试特定错误
```

LLM 更适合决定：

```text
换一种业务策略
```

而不是底层传输层 Retry。

---

# 十四、Application Retry 和 Agent Retry 要区分

这是很重要的两个层次。

## Application Retry

例如：

```text
HTTP 503
```

Application 自动：

```text
Retry 1
Retry 2
```

模型不一定知道。

这是：

```text
基础设施层 Retry
```

---

## Agent Retry

例如模型看到：

```text
Campaign 123 不存在
```

它可能决定：

```text
询问用户是否写错 ID
```

或者：

```text
调用 queryCampaignList
```

这是：

```text
Agent 决策层
```

两者不要混。

---

# 十五、哪些错误适合返回给模型？

通常：

```text
模型下一步可能需要知道的业务错误
```

适合返回。

例如：

```text
Campaign 不存在
当前状态不允许操作
预算超过账户限制
```

模型可以基于这些信息：

```text
解释
换 Tool
向用户追问
停止任务
```

---

# 十六、哪些错误不适合原样返回模型？

例如：

```text
JDBC URL
数据库密码
内部 IP
堆栈
SQL
内部服务拓扑
```

这些不应该直接进入：

```text
Tool Result
```

因为：

```text
模型不需要知道
还可能泄露内部信息
```

---

# 十七、错误信息应该“对模型有用，但不过度泄露”

例如内部异常：

```text
java.sql.SQLTransientConnectionException:
Connection refused to 10.10.3.17:3306
```

不要原样返回。

可以转换为：

```json
{
  "success": false,
  "errorType": "DATABASE_UNAVAILABLE",
  "message": "Campaign 数据服务暂时不可用",
  "retryable": true
}
```

---

# 十八、Tool Error 也是 Tool Result

这是一个非常重要的心智模型。

不要理解成：

```text
成功 = Tool Result
失败 = Exception
```

更成熟的 Agent Runtime 会倾向于：

```text
成功
→ Structured Tool Result

失败
→ Structured Tool Error Result
```

都属于：

```text
Tool Execution Outcome
```

---

# 十九、什么时候应该直接 throw？

底层 Java 代码当然可以 throw：

```java
throw new CampaignNotFoundException(...);
```

但在 Agent Runtime 边界：

```text
最好捕获
转换
归一化
```

例如：

```text
Exception
 ↓
Tool Error Mapping
 ↓
Structured Error Result
```

---

# 二十、为什么要归一化？

因为真实系统里可能有很多异常：

```text
SocketTimeoutException
SQLException
HttpTimeoutException
CampaignNotFoundException
IllegalStateException
```

模型没必要理解 Java 异常体系。

模型更需要：

```text
NOT_FOUND
TIMEOUT
UNAVAILABLE
INVALID_STATE
UNKNOWN
```

这种业务化错误类型。

---

# 二十一、可以先设计一个简单枚举

例如：

```java
enum ToolErrorType {
    NOT_FOUND,
    TIMEOUT,
    UNAVAILABLE,
    INVALID_STATE,
    UNKNOWN
}
```

当前只是示意。

不用现在做完整 Error Framework。

---

# 二十二、一个最小 ToolExecutionResult

可以想象：

```java
record ToolExecutionResult(
        boolean success,
        String content,
        ToolErrorType errorType,
        boolean retryable
) {}
```

成功：

```text
success = true
content = campaignId=123, status=ACTIVE
```

失败：

```text
success = false
errorType = NOT_FOUND
retryable = false
```

---

# 二十三、当前 Demo 不一定要真的写 record

因为本篇重点是：

```text
错误分类
处理策略
边界
```

不是：

```text
设计最终 DTO
```

Tool Result 结构会在 Node 031 再专门学。

---

# 二十四、最小处理策略可以这样记

```text
NOT_FOUND
→ 不重试
→ 返回模型

INVALID_STATE
→ 不重试
→ 返回模型

TIMEOUT
→ 可以有限重试
→ 失败后返回模型或终止

UNAVAILABLE
→ 可以有限重试
→ 失败后返回模型或终止

UNKNOWN
→ 通常不自动无限重试
→ 记录日志
→ 返回安全错误
```

---

# 二十五、为什么不能无限 Retry？

因为：

```text
Tool 本身挂了
```

如果 Agent 不断：

```text
Retry
Retry
Retry
Retry
```

就会产生：

```text
无限循环
成本增加
重复副作用
资源浪费
```

后面 Node 037 / 038 会继续讲：

```text
Termination
Infinite Loop
```

---

# 二十六、Read Tool 和 Write Tool 的 Error 策略也可能不同

例如：

```text
queryCampaign
```

超时后重试一次：

```text
通常风险较低
```

但：

```text
chargeMoney
updateBudget
pauseCampaign
```

如果执行结果不确定：

```text
到底成功没成功？
```

这时候直接重试可能产生：

```text
重复副作用
```

所以 Write Tool 的 Retry 要更谨慎。

这会在 Node 032 和 035 继续学习。

---

# 二十七、本篇本地实验就够了

不需要真实调用模型。

直接模拟 Tool：

```java
queryCampaign(123)
queryCampaign(404)
queryCampaign(500)
queryCampaign(504)
```

然后人为返回不同结果。

---

# 二十八、建议新建 ToolErrorDemo.java

例如：

```java
public class ToolErrorDemo {

    public static void main(String[] args) {

        runCase(123);
        runCase(404);
        runCase(500);
        runCase(504);
    }
}
```

---

# 二十九、Case A：Success

```text
campaignId = 123
```

返回：

```text
campaignId=123, status=ACTIVE
```

---

# 三十、Case B：Not Found

```text
campaignId = 404
```

模拟：

```text
Campaign 不存在
```

映射为：

```text
NOT_FOUND
retryable=false
```

---

# 三十一、Case C：Unavailable

```text
campaignId = 500
```

模拟：

```text
下游服务不可用
```

映射为：

```text
UNAVAILABLE
retryable=true
```

---

# 三十二、Case D：Timeout

```text
campaignId = 504
```

模拟：

```text
查询超时
```

映射为：

```text
TIMEOUT
retryable=true
```

---

# 三十三、实验目标不是“写异常处理框架”

只需要看到：

```text
同样是失败
```

但不同错误：

```text
处理策略不同
```

这就是本 Node 的核心。

---

# 三十四、Tool Error 和 HTTP Error 不是一回事

例如：

```text
模型 API HTTP 500
```

这是：

```text
LLM Provider Error
```

而：

```text
模型成功返回 queryCampaign
但 queryCampaign 执行时数据库超时
```

这是：

```text
Tool Error
```

两层不要混淆。

---

# 三十五、Tool Error 和 Validation Error 也不是一回事

029：

```text
参数不合法
→ 不执行 Tool
```

030：

```text
参数合法
→ 执行 Tool
→ Tool 失败
```

这两个阶段不同。

---

# 三十六、完整链路现在变成

```text
LLM
 ↓
Tool Call
 ↓
Validation
 ↓
合法？
 ├─ 否 → Validation Error
 └─ 是
      ↓
   Tool Execution
      ↓
   成功？
   ├─ 是 → Tool Result
   └─ 否 → Tool Error Result
```

---

# 三十七、什么时候应该终止整个 Agent？

当前先记住：

```text
Fatal Error
```

例如：

```text
核心服务彻底不可用
安全校验失败
未知严重异常
```

可能直接终止。

但：

```text
业务可恢复错误
```

例如：

```text
Campaign 不存在
```

模型可能还可以：

```text
询问用户
换 Tool
结束并解释
```

真正的决策循环到 Agent Loop 后会更清楚。

---

# 三十八、Tool Error 里最危险的是“执行状态不确定”

例如：

```text
updateBudget(123, 500)
```

请求发出去后：

```text
客户端 Timeout
```

你不知道：

```text
服务端到底执行成功没？
```

如果直接重试：

```text
可能重复执行
```

这就是为什么后面：

```text
Write Tool
幂等性
```

非常重要。

---

# 三十九、所以“retryable=true”也不是绝对自动重试

它更像：

```text
这个错误从性质上可能恢复
```

但最终能不能重试，还要看：

```text
Tool 是否有副作用
是否幂等
是否知道上一次执行状态
```

---

# 四十、AI 时代需要掌握什么？

不是：

```text
记住所有 Java Exception 类
```

而是：

```text
知道错误分类
知道哪些错误可恢复
知道哪些不该重试
知道什么应该暴露给模型
知道什么必须隐藏
```

AI 可以帮你写：

```text
try/catch
异常映射
DTO
日志
```

但工程判断还是你来做。

---

# 四十一、本篇必须记住的 14 个结论

1. **Tool Call 成功不代表 Tool 执行成功。**
2. **Tool Error 是 Agent Runtime 必须显式处理的执行结果。**
3. **Not Found、Timeout、Unavailable、Invalid State 性质不同。**
4. **错误最好被归一化成模型容易理解的类型。**
5. **不要把 Java 堆栈和内部基础设施信息原样返回模型。**
6. **业务错误通常可以返回模型，帮助它决定下一步。**
7. **Application Retry 和 Agent Retry 是两层不同机制。**
8. **底层网络 Retry 通常应由 Application 控制。**
9. **不是所有错误都值得重试。**
10. **Write Tool 的 Retry 比 Read Tool 更危险。**
11. **retryable 不等于一定自动重试。**
12. **Validation Error 和 Tool Error 是不同阶段。**
13. **Tool Error 和 LLM Provider HTTP Error 也不是一回事。**
14. **真正重要的是错误分类和处理策略，而不是手写大量 try/catch。**

---

# 四十二、自测

## 问题 1

参数合法，但数据库超时，属于参数错误吗？

```text
不是
```

这是：

```text
Tool Execution Error
```

---

## 问题 2

Campaign 不存在应该无限重试吗？

```text
不应该
```

通常：

```text
NOT_FOUND
retryable=false
```

---

## 问题 3

Tool Timeout 是不是一定可以安全重试？

```text
不是
```

如果是 Write Tool：

```text
可能上一次已经执行成功
```

直接重试可能产生重复副作用。

---

## 问题 4

为什么不能把 Java Stack Trace 原样返回模型？

因为：

```text
模型通常不需要
会增加噪声
可能暴露内部实现和敏感基础设施信息
```

---

## 问题 5

Application Retry 和 Agent Retry 有什么区别？

```text
Application Retry
→ 底层基础设施层自动重试

Agent Retry
→ 模型根据 Tool 结果决定业务上的下一步
```

---

# 四十三、完成标准

完成 Node 030 后，你应该能够：

- [ ] 区分 Validation Error 和 Tool Error。
- [ ] 区分 Tool Error 和 LLM Provider Error。
- [ ] 说出至少 4 类常见 Tool Error。
- [ ] 知道 Not Found 通常不应重试。
- [ ] 知道 Timeout / Unavailable 可能暂时可恢复。
- [ ] 理解 Application Retry 与 Agent Retry 的区别。
- [ ] 理解 Write Tool Retry 为什么更危险。
- [ ] 知道错误信息应该归一化后再返回模型。
- [ ] 知道不能把内部堆栈和基础设施细节直接返回模型。
- [ ] 能读懂一个最小 Tool Error Mapping。

**达到以上标准，就可以进入 Node 031。**

---

# 四十四、本 Node 的停止点

现在不要：

```text
完整 Retry Framework
指数退避实现
熔断器
Resilience4j
分布式事务
复杂 Error DTO
Write Tool 幂等实现
权限
Agent Loop
```

当前只需要：

```text
Tool 执行失败
    ↓
识别错误类型
    ↓
归一化
    ↓
决定是否可恢复
    ↓
安全地返回 / 终止
```

---

# 四十五、下一步：Node 031

下一节：

```text
Node 031：Tool Result 设计
```

030 解决：

```text
Tool 失败时怎么表达
```

031 会继续解决：

```text
Tool 成功时，到底应该返回多少数据给模型？
```

例如：

```text
数据库查出 500KB JSON
```

要不要全部塞给模型？

答案当然通常是：

```text
不要
```

会开始学习：

```text
结果裁剪
字段选择
结构化 Tool Result
Token 成本
模型真正需要什么
```

---

# 本篇一句话总结

> **Tool Error 的核心不是“加几个 try/catch”，而是把 Tool 执行失败当成一种正式的执行结果：识别错误类型、判断是否可恢复、隐藏内部细节，并把对模型真正有用的信息安全地返回。**

完整链路：

```text
LLM Tool Call
    ↓
Validation
    ↓
Tool Execution
    ↓
 ┌───────────────┐
 │ Success       │
 │ Error         │
 └───────────────┘
    ↓
Structured Outcome
    ↓
下一步决策
```

**Node 030：Tool Error。**

---

## 实验记录

### 实验代码

- 文件：`projects/agent-learning-lab/src/main/java/com/avexvertex/agent/ToolErrorDemo.java`
- 是否完成：是
- 是否编译通过：是，Maven 编译和本地运行均通过

### Case A：Success

- campaignId：`123`
- Expected：成功结果
- Actual：`success=true`，`content=campaignId=123, status=ACTIVE`

### Case B：Not Found

- campaignId：`404`
- Expected：`NOT_FOUND / retryable=false`
- Actual：`NOT_FOUND / retryable=false`，安全消息为 `Campaign 不存在`

### Case C：Unavailable

- campaignId：`500`
- Expected：`UNAVAILABLE / retryable=true`
- Actual：`UNAVAILABLE / retryable=true`，安全消息为 `Campaign 服务暂时不可用`

### Case D：Timeout

- campaignId：`504`
- Expected：`TIMEOUT / retryable=true`
- Actual：`TIMEOUT / retryable=true`，安全消息为 `Campaign 查询超时`

### 学习记录

- 理论阅读日期：2026-12-01
- 本地模拟是否完成：是，成功、Not Found、Unavailable 和 Timeout 四个 Case 均得到预期结果
- 是否理解 Application Retry / Agent Retry：已完成理论阅读，`retryable` 只表示恢复可能性，不代表 Application 或模型应立即自动重试
- 是否理解 Write Tool Retry 风险：已完成理论阅读，写操作超时后执行状态可能不确定，直接重试可能产生重复副作用
- 尚未理解的问题：当前没有遗留问题
- 是否达到完成标准：是
- 实验边界：错误由固定 campaignId 本地模拟，没有真实数据库、网络超时或 Retry 实现，也未向模型回传 Tool Error Result
