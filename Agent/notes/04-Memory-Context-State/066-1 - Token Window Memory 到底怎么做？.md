# 066-1 - Token Window Memory 到底怎么做？

> Node 066 · Phase 4：Memory / Context / State
>
> 在 Node 065，我们用最近 N 条消息实现了 Short-term Memory。
>
> 现在继续维护那个 Java 广告投放系统。编程助手为了排查预算校验错误，第一次读取了一个只有二十行的小方法，第二次却拿到两万行构建日志。
>
> 这两份工具结果各算一条消息。如果窗口还剩一个位置，你会把哪一条放进去？
>
> **消息条数只能告诉我们有多少条记录，Token 才能帮助我们判断这些记录在模型输入中占据多少空间。**

---

## 一、先看一个让 Message Window 失效的例子

上一节我们已经留出了最近 4 条历史消息。现在假设助手还在执行同一个预算校验任务。

| 消息 | 内容 | 假设消耗 |
| --- | --- | ---: |
| 1 | 用户要求确认预算等于下限时为何被拦截 | 80 Token |
| 2 | 助手同时请求读取公共校验器与构建日志 | 120 Token |
| 3 | 工具返回校验器源码 | 900 Token |
| 4 | 工具返回一份很长的构建日志 | 18,000 Token |

这里的 Token 数值是为了演示而设定的，实际工具消息还要遵循接口要求的调用和结果配对规则。

四条记录一共占多少空间？

~~~text
80 + 120 + 900 + 18,000 = 19,100 Token
~~~

假如我们只给历史留了 8,000 Token，单是最后一条日志就已经超出预算。

再换一组，还是最近四条消息。

| 消息 | 内容 | 假设消耗 |
| --- | --- | ---: |
| 1 | 用户：继续 | 8 |
| 2 | 助手：先检查公共校验器 | 15 |
| 3 | 用户：可以 | 8 |
| 4 | 助手：收到 | 9 |

总共 40 Token。

两组消息的条数完全相同，空间消耗相差 477.5 倍。固定条数策略能够限制集合里的记录数量，却无法据此知道模型输入有多大。

## 二、从 Message Window 推导到 Token Window

如果每条消息的成本都一样，最近 10 条其实是个很好用的策略。

但真实消息的成本不一样。于是我们只需要调整上一节的选择规则。

| 策略 | 保留条件 |
| --- | --- |
| Message Window | 最近保留的历史最多 N 条 |
| Token Window | 最近保留的历史消耗最多 B 个 Token |

这里的 **Token Window Memory**，指根据 Token 预算选择近期历史的记忆策略。

可以把它想成两个 Java 循环。

按条数：

~~~java
while (history.size() > limit) {
    removeOldest();
}
~~~

按 Token：

~~~java
while (historyTokenCost > budget) {
    removeOldestCompleteGroup();
}
~~~

第二个循环多了两件需要提前设计的事。

第一，我们要知道这一段消息预计消耗多少 Token。

第二，要确认移除的整个分组可以独立舍弃。一个 Tool Result 可能引用前面的 Tool Call，不能随意把两者拆开。

代码里的循环很简单，真正值得学习的是预算和选择边界怎么确定。

## 三、Token Window 和 Context Window 有什么关系？

这里有三个名字很像的东西。

| 概念 | 谁决定 | 回答什么问题 |
| --- | --- | --- |
| Context Window | 模型和服务的限制 | 一次推理最多能容纳多少上下文 |
| Token Budget | 应用根据任务、模型与成本确定 | 这次调用实际准备使用多少空间 |
| Token Window Memory | 应用的历史选择策略 | 在给历史分配的空间中，哪些近期消息能留下 |

举个例子。如果你有一台内存 16 GB 的服务器，会让一个业务进程把 16 GB 全部占满吗？还要给操作系统、其他服务和峰值波动留空间。

模型的上下文窗口也有类似的工程取舍。即使服务允许较大的输入，应用仍然可能为了延迟、费用和信息质量选择更小的预算。

有个经常被误解的问题。

> 模型支持 128K Context，能不能直接发送 128K 历史？

首先需要检查该服务具体怎样定义限制。有的限制涉及输入和生成合计，有的还单独规定最大输入、最大输出或特定模式的开销。其次，本轮调用还可能需要系统指令、用户问题、工具定义、任务状态、代码和检索结果。最后，模型要有足够空间生成回答。

历史只是这些空间的使用者之一。

---

## 四、算一次完整的预算

做一个可手算的教学配置。假设模型的输入和输出合计最多能用 8,192 Token，且没有更小的单独输入上限。

我们希望允许它生成约 2,000 Token 的回答。为了处理计数误差，额外留 192 Token 余量。

~~~text
Context Limit       8,192
- Output Reserve    2,000
- Safety Margin       192
-------------------------
Input Budget        6,000
~~~

这 6,000 全部可以分给 History 吗？

继续往下拆。编程助手这一轮需要下列输入，数值均为示例估算。

| 输入组成 | 预计 Token | 是否可以由历史窗口直接淘汰？ |
| --- | ---: | --- |
| 固定应用指令 | 700 | 不可以 |
| 当前任务目标、模式和选项 | 500 | 不可以 |
| 相关工具定义 | 1,000 | 由工具可用性策略决定 |
| 当前用户输入 | 300 | 不可以 |
| 历史消息 | 待计算 | 可以按规则裁剪 |

前三项和当前问题合计 2,500 Token。剩余空间是：

~~~text
History Budget = 6,000 - (700 + 500 + 1,000 + 300)
               = 3,500 Token
~~~

这可以画成一张分配表。

| 分区 | Token | 占整个窗口的约百分比 |
| --- | ---: | ---: |
| 固定输入与当前问题 | 2,500 | 30.5% |
| 可选历史 | 3,500 | 42.7% |
| 输出预留 | 2,000 | 24.4% |
| 计数余量 | 192 | 2.3% |

你会发现一个重要变化。用户本轮贴进来一段长代码，当前问题从 300 增长到 1,300 Token，历史预算就会从 3,500 减少为 2,500。

**Token Window 的容量可以随本轮请求变化，模型本身的 Context Limit 可以保持不变。**

### 如果服务还有更小的 Input Limit 呢？

用一个常见的预算模型来表达这件事。设：

- C 为输入输出合计上限。
- I 为服务单独允许的最大输入。
- R 为本次输出预留。
- M 为计数余量。
- F 为已经确定要发送的基础输入开销。

则：

~~~text
Input Ceiling  = min(I, C - R)
Input Budget   = Input Ceiling - M
History Budget = Input Budget - F
~~~

假设上一个模型另外规定输入最多 5,000 Token，Input Ceiling 就会变成 5,000，History Budget 变成：

~~~text
5,000 - 192 - 2,500 = 2,308
~~~

注意这是描述这种**合计上限加独立输入上限**的教学公式。不同接口的实际限制和计数口径需要按其文档处理。若特定推理模式的生成预算还包含不可见的生成开销，也要按相应规则计入预留。

---

## 五、Token 到底应该怎么数？

Node 004 已经讲过 Token 的基本概念。这一节要从使用者变成负责预算的应用开发者。

先回答三个实际问题。

### Java String.length() 能不能直接使用？

不能直接把它当成 Token 数。`String.length()` 返回 UTF-16 代码单元数。中文、英语、Emoji、代码、路径、JSON 字段和特殊符号，在模型的分词器中可能有完全不同的拆分方式。

例如：

~~~java
String text = "Campaign 123：日预算不能低于 50 元";
System.out.println(text.length());
~~~

这个输出能帮助我们做字符长度校验，不能直接告诉我们模型看到多少 Token。

### 只数 content 里的文本够不够？

假设用户发来的正文只有 5 Token。如果请求还附带 20 个工具的名称、描述、参数结构，以及长系统指令，实际消息成本可能远大于 5。

序列化成 JSON 后的字节数同样不能直接代表模型的输入 Token。服务可能会把消息包装成自己的输入表示形式，角色、边界标记和结构化字段也可能产生开销。

文本本身、消息结构、工具定义、工具参数与结果、可能存在的多模态输入，都要纳入预算估计。具体怎样计数取决于所用模型和接口。

### 线上怎么做？

通常可以把计数分成两个阶段。

| 阶段 | 可以使用的信息 | 用途 |
| --- | --- | --- |
| 请求发送前 | 对应模型的 tokenizer、计数接口或经过校准的估算器 | 选择历史，判断能否发送 |
| 请求结束后 | 服务返回的实际用量，如果接口提供 | 观察估算误差、成本和预算配置 |

如果应用在发送前完全不知道成本，只能等模型报错再重试，这种系统就很难稳定运行。

一个可维护的 Java 接口可能长这样。

~~~java
interface TokenCounter {
    long estimateInput(ModelConfig model, RequestPayload payload);
}
~~~

先不用实现 tokenizer。我们需要理解的是：TokenCounter 与模型和输入格式有关，更换模型、工具包或请求格式后要重新评估计数结果。

分段成本相加是一种方便的近似。分词和序列化边界、消息包装、工具格式等都可能使完整请求的实际开销与各段估算总和产生差异。所以发送前还要检查最终请求的总体估算，必要时继续缩减可选历史。

## 六、为何不把预算全用完？

假设估算器判断整个请求正好占满输入预算。但是服务端实际还要加一些额外格式，或者工具 Schema 更新后多了一批参数描述。

如果一点余量都没有，某些请求可能在边界附近反复失败。

这里使用的 192 Token 只是演示数字。生产环境不必照抄。可以收集：

~~~text
estimatedInput
actualInput
actualInput - estimatedInput
~~~

观察常见误差和较大的正向偏差，再决定需要多少余量。有模型切换时也要重新观察。

同时还可以设置业务预算，即便物理上下文有几十万 Token，也只给普通对话分配较合理的空间。输出预留还要符合接口实际配置的输出上限。如果预留了 2,000 却允许服务生成更多，那么预算计划没有约束住生成上界。

需要说明，缓存可能减少部分计费或者加速前缀处理，但复用的内容仍可能占用模型逻辑上下文。不能因为它便宜就把它从容量计算里直接扣掉。

---

## 七、给 3,500 Token 历史预算，系统该保留哪些消息？

继续 064、065 的预算校验案例。当前任务始终是定位异常，只读文件；任务目标、候选方案和只读模式已经放入上面的固定输入。

为了避免剪断工具协议，我们先把历史组织成完整交互组。

| 组 | 内容 | 预计 Token |
| --- | --- | ---: |
| G1 | 最初的讨论与两种修法 | 500 |
| G2 | 文件搜索、调用参数及对应结果 | 900 |
| G3 | 读取公共校验器、调用参数及源码结果 | 2,300 |
| G4 | 最近一轮排查结论 | 400 |

这四组按时间从旧到新排列，总共 4,100 Token。

我们先实现一种容易理解的策略：从最新的一组往前选，直到下一个完整组无法装下，保留**最长的连续历史后缀**。

逐步执行：

| 尝试 | 消耗 | 剩余 | 决定 |
| --- | ---: | ---: | --- |
| G4 | 400 | 3,100 | 保留 |
| G3 | 2,300 | 800 | 保留 |
| G2 | 900 | 800 | 放不下，停止 |
| G1 | 500 | 800 | 不再向前选 |

注意我们是从后往前选择，最终却要恢复原时间顺序：

~~~text
G3 → G4 → 当前问题
~~~

### 明明还剩 800，G1 只要 500，为什么停下？

因为本节实现的是连续窗口。跳过 G2 继续选择 G1，得到的是 G1、G3、G4，中间形成了空缺。

空缺不一定永远有问题。比如 G2 是已经无关的日志，G1 反而包含重要背景，就有理由选择 G1。那时我们需要引入优先级、相关性和依赖关系，判断后续内容是否还引用了被跳过的部分。

先固定连续策略有一个好处：你可以机械地复现某个预算下到底保留了什么。后面再把摘要、关键事实和检索加入选择过程。

### 最后一个组超过整个窗口怎么办？

假设 G4 自己就要 4,000 Token，预算仍只有 3,500。这时连续策略连一组都选不进去。

直接把历史清空后请求模型，虽然可能满足 Token 限制，却可能丢掉任务刚刚产生的关键证据。

这时应用要有明确的降级处理。后面第十节会讨论怎样处理太大的工具结果。

---

## 八、Java 21 实验：实现一个真正会计算预算的选择器

我们暂时不接模型 API，也不接真实分词器。直接给每个交互组输入手工估算的 Token 数，这样可以隔离问题，单独验证预算计算和历史选择算法。

先看整体调用关系。

~~~mermaid
flowchart TD
    A[模型输入输出限制] --> C[计算历史预算]
    B[输出预留和固定输入] --> C
    D[历史交互分组及成本] --> E[从最新组向前选择]
    C --> E
    E --> F[恢复原始顺序]
    F --> G[组装完整请求]
    G --> H[检查总输入开销]
~~~

下面的实验从预算计算做到分组选择。正式请求组装、真实 TokenCounter 和工具协议校验留在应用层完成。

保存为 `TokenWindowDemo.java`，运行 `java TokenWindowDemo.java`。

~~~java
import java.util.*;

public class TokenWindowDemo {
    record Group(String id, int tokens) {
        Group {
            if (tokens <= 0) throw new IllegalArgumentException("tokens <= 0");
        }
    }

    record Selection(List<Group> groups, long used, boolean newestTooLarge) {}

    static long historyBudget(long contextLimit, long inputLimit,
                              long outputReserve, long margin, long fixed) {
        if (contextLimit <= 0 || inputLimit <= 0 || outputReserve < 0
                || margin < 0 || fixed < 0 || outputReserve > contextLimit) {
            throw new IllegalArgumentException("invalid budget");
        }

        long ceiling = Math.min(inputLimit, contextLimit - outputReserve);
        if (margin > ceiling || fixed > ceiling - margin) {
            throw new IllegalArgumentException("fixed input exceeds budget");
        }
        return ceiling - margin - fixed;
    }

    // 输入已按时间排序，每组是可独立保留的完整交互。
    static Selection select(List<Group> history, long budget) {
        if (budget < 0) throw new IllegalArgumentException("negative budget");
        long used = 0;
        int start = history.size();

        while (start > 0) {
            Group candidate = history.get(start - 1);
            if (candidate.tokens() > budget - used) break;
            used += candidate.tokens();
            start--;
        }

        boolean newestTooLarge = !history.isEmpty() && start == history.size();
        return new Selection(
                List.copyOf(history.subList(start, history.size())),
                used, newestTooLarge);
    }

    static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    static void show(List<Group> history, long budget) {
        var s = select(history, budget);
        var ids = s.groups().stream().map(Group::id).toList();
        System.out.printf("budget=%d, groups=%s, used=%d, left=%d, newestTooLarge=%b%n",
                budget, ids, s.used(), budget - s.used(), s.newestTooLarge());
    }

    public static void main(String[] args) {
        var history = List.of(
                new Group("G1", 500),  // 初始目标和候选方案
                new Group("G2", 900),  // 文件搜索及返回
                new Group("G3", 2300), // 读取校验器及返回
                new Group("G4", 400)   // 最近的排查结论
        );

        long budget = historyBudget(8192, 8192, 2000, 192, 2500);
        check(budget == 3500);
        check(historyBudget(8192, 5000, 2000, 192, 2500) == 2308);
        check(historyBudget(8192, 8192, 2000, 192, 6000) == 0);

        for (long b : List.of(3500L, 3600L, 4100L, 399L, 0L)) {
            show(history, b);
        }
        check(select(List.of(), 0).groups().isEmpty());
        check(!select(List.of(), 0).newestTooLarge());

        // 用另一种朴素算法做对照：从每个可能的起点
        // 向后累加成本，找能装下的最长连续后缀。
        for (long b = 0; b <= 4100; b++) {
            var actual = select(history, b);
            int expectedStart = history.size();
            for (int start = 0; start <= history.size(); start++) {
                long sum = history.subList(start, history.size()).stream()
                        .mapToLong(Group::tokens).sum();
                if (sum <= b) {
                    expectedStart = start;
                    break;
                }
            }
            check(actual.groups().equals(history.subList(expectedStart, history.size())));
            check(actual.used() <= b);
            check(actual.used() == actual.groups().stream()
                    .mapToLong(Group::tokens).sum());
            check(actual.newestTooLarge() == (b < history.getLast().tokens()));
        }

        boolean rejected = false;
        try {
            historyBudget(8192, 8192, 2000, 192, 6001);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        check(rejected);
        System.out.println("4101 suffix checks passed; budget edge checks passed");
    }
}
~~~

实际输出：

~~~text
budget=3500, groups=[G3, G4], used=2700, left=800, newestTooLarge=false
budget=3600, groups=[G2, G3, G4], used=3600, left=0, newestTooLarge=false
budget=4100, groups=[G1, G2, G3, G4], used=4100, left=0, newestTooLarge=false
budget=399, groups=[], used=0, left=399, newestTooLarge=true
budget=0, groups=[], used=0, left=0, newestTooLarge=true
4101 suffix checks passed; budget edge checks passed
~~~

我们重点观察前三行。

- 预算 3,500 时，G2 需要 900，但 G3、G4 已经用了 2,700。再取 G2 就会超出 100，因此留下 800 未使用。
- 预算增至 3,600 时，G2 恰好可以完整放入，历史内容突然多出一整组。
- 预算为 4,100 时，所有历史都能放入。

第四、五行说明最新一组都装不下。`newestTooLarge=true` 把异常情况显式交还给调用方，由它决定是否压缩、重新查询或告知用户。

### 为什么还要检查 4,101 种预算？

如果只测 3,500，一段有错误的算法也可能恰好给出预期结果。

我们在 0 至 4,100 之间逐个测试预算，再用另一种较慢但直观的算法计算答案。从最旧的可能起点开始，尝试保留整个后缀，直到总成本能装下。

两种算法得到的消息列表、顺序和消耗必须一致。这样同时覆盖了恰好装满、差 1 Token、容量为零和最新一组超限等边界。

还有三个预算公式的检查。特别是固定输入恰好用满可用空间时，历史预算合法地为 0；固定输入再多 1 Token 时，程序应该显式报错。**历史预算为零和请求本身已经超限，是不同的情况。**

对于选择过程，它最多扫描一次历史后缀，复制结果的空间也随选中组数增长。实际接入模型时，计数本身可能更昂贵，因而可以尝试缓存历史组的估算成本，并在模型或序列化格式变化时重新计算。

### 实验的边界

这里 `Group.tokens` 是人为提供的数字，`Group` 也只保存标识。实际 Agent 要保存原始消息、工具 ID、角色等内容，确保分组有效。这个实验没有测量真实 Token，也没有请求模型。

如果你以后修改系统，让请求经过不同模型，保留这份算法测试仍然有用，但必须另外验证计数器与实际请求的对应关系。

---

## 九、把这个算法放进 Java Agent Loop

回顾以前学习的 Agent Loop。当模型提出读取文件时，应用执行工具并返回结果。下一次模型调用就要基于新证据重新决定下一步。

如果一开始计算历史预算为 3,500，此时工具多返回了 2,000 Token 的源码，下一次调用还能沿用之前的计算结果吗？

要看这 2,000 Token 属于哪一部分，并重新组装。尤其是本轮尚未完成的工具交互不能随意剪掉。

一个简化但具备明确职责的流程可以这样组织。

~~~mermaid
sequenceDiagram
    participant L as Agent Loop
    participant S as Task State
    participant W as Context Builder
    participant M as 模型
    L->>S: 读取目标、权限、当前步骤
    S-->>L: 当前有效信息
    L->>W: 任务信息、历史、当前工具交互
    W->>W: 估算固定输入及剩余预算
    W->>W: 选择可裁剪历史并检查结构
    W-->>L: 本轮请求或超限原因
    L->>M: 发送通过检查的请求
    M-->>L: 回答或工具调用
~~~

这里假设预算检查通过。如果返回超限原因，Agent Loop 需要走处理分支。

不要只在最外层 ChatController 计算一次。用户没再发消息，Agent 仍可能已经调用了五次模型，五次请求的历史和工具结果都不一样。

### 当前正在进行的 Tool Call 怎么办？

假设模型本轮发起两个读取文件的调用。一个结果刚返回，另一个还没执行完。历史裁剪时应将待处理的调用及按协议需要提交的结果单独保护，保证下一次模型输入具有合法的调用与结果关系。

可以把已结束的交互划分为可裁剪历史，把本次继续推理必需的工具交互放在基础输入里。**能否按组截断取决于消息协议和任务依赖，而不仅是几条消息的角色排列。**

---

## 十、如果工具结果本身就装不下

回到一开始那两万行构建日志。

这时候可能有四种处理方式。

| 处理方式 | 合适的场景 | 需要留意 |
| --- | --- | --- |
| 缩小工具查询范围 | 能根据异常关键字、文件、行号定位 | 记录筛选条件，不要漏掉必要证据 |
| 分页、返回引用 | 原文很长，后续可以按需获取 | 模型需要知道如何继续读取 |
| 提取关键片段或摘要 | 只需要异常原因和少量上下文 | 保留准确来源与未确认事项 |
| 改用支持更大有效预算的配置 | 原文必须保留且其他方式无法满足 | 评估成本与接口实际限制 |

例如文件搜索工具直接返回所有 Java 文件的全文，应用当然会遇到超限。更合适的接口可以按先搜索路径、再读取必要范围的方式工作。

日志工具也可以返回类似这样的结果。

~~~json
{
  "resultId": "build-31",
  "totalLines": 20000,
  "returnedRange": [1280, 1320],
  "selectionReason": "first validation exception and surrounding lines",
  "truncated": true,
  "nextRead": {
    "resultId": "build-31",
    "startLine": 1321
  }
}
~~~

这里是工具返回结构的示意，实际还需要包含被选中的原文。Agent 获得的是一部分日志，它可能需要请求更多行。要让截断显式可见，避免模型以为返回的片段就是完整结果。

如果固定内容已经超过预算，继续删除历史没有意义。需要缩小当前输入、减小可选证据、调整允许的输出或模型配置；如果任务需要保留的材料仍然装不下，就应该明确告知当前限制。任务权限等执行约束不能为腾出空间而随意舍弃。

## 十一、Token 够用就一定能答对吗？

现在假设窗口只保留了 G3、G4。应用把任务摘要、只读要求、候选方案和当前问题一起发进去了，总输入也符合预算。

模型就一定可以告诉你第二种方案是否可行吗？

想想 064 读到的代码。如果公共校验器先于渠道适配器执行，仍然需要证据说明异常确实是在公共校验阶段抛出的。调用顺序证明了单改适配器有可能无效，却还不足以定位真实故障。

**预算是否符合限制、证据是否充分、模型是否理解，是三个不同的问题。**

- 第一个可以通过预算计算和真实调用反馈来验证。
- 第二个需要查看选中了哪些消息、是否保留必要的代码版本和任务约束。
- 第三个要结合模型输出与真实测试结果评估。

Token Window 的选择只使用成本和时间顺序。它很容易把一条重要但较早的结论移出窗口，也可能保留最近但无关的一大段内容。

因此可以综合使用固定任务字段、近期窗口、历史摘要和按需检索。

## 十二、为什么不能直接对整段文本取最后 B 个 Token？

如果把所有消息拼成一个长字符串，分词后直接截最后 3,500 Token，成本很容易控制。

但想想上一节的 Tool Call。

被截掉的地方可能恰好是工具调用 ID，或者 JSON 的前半部分。用户说“只读，别改文件”也可能只留下后半句。格式有效性和语义完整性都受影响。

因此在结构化 Agent 请求中，可以先按完整消息或交互组做选择。若某条正文确实太大，再用针对正文的处理策略，比如按行取源码、缩小检索范围，或留一个可靠的原文引用。裁剪之后还要检查接口结构和完整请求成本。

### 和 RAG 的关系

在 RAG 中，我们曾经讨论过 Top K 和 Chunk Size。Top K 设为 8 并不能保证 8 个 Chunk 加进提示词后一定能放下。每个 Chunk 也有独立成本。

现在有两类候选输入。

| 候选内容 | 常用选择依据 |
| --- | --- |
| 历史交互 | 最近程度、当前任务依赖、Token 预算 |
| RAG 检索文档 | 相关程度、权限、证据覆盖、Token 预算 |

如果历史和 RAG 都各自以为能使用全部剩余空间，最终请求就可能超限。可以由一个 Context Builder 管理总预算，在不同来源之间分配额度，并在合并后重新核算。

到这里，Node 019 学到的 Context Engineering 开始变成具体的工程逻辑。

---

## 十三、怎么评估一个窗口策略？

沿用 Node 062 的固定测试集思路。先固定一批会话、当前任务、当前输入和估算成本，验证选择结果是否合理。

| 测试用例 | 期待结果 |
| --- | --- |
| 基础输入正好占满预算 | 历史预算为 0，给出可解释的结果 |
| 基础输入超出 1 Token | 当场发现超限，进入处理分支 |
| 最新交互组超过历史预算 | 标记超限，根据任务处理 |
| 预算恰好容纳完整后缀 | 保留完整组且按原顺序发送 |
| 多个关联工具结果 | 请求与结果 ID 完整配对 |
| 插入一份巨大日志 | 控制请求开销，并保留可验证的关键证据 |
| 只读限制已经远离最近消息 | 工具权限仍由任务状态可靠执行 |

线上可以观察每次组装前后的历史组数、估算输入 Token、实际使用量、被裁剪或压缩的组 ID、超限次数、延迟与回答质量。实际费用还要依赖模型的计费口径和缓存等因素。

如果发现输入变少但解决问题的成功率也降低，不能只看节省了多少 Token。要检查关键证据覆盖情况，判断是否需要提高预算、改变工具返回策略或单独保留任务事实。日志尽量记录必要的标识与统计，避免默认保存完整私人对话和代码正文。

## 十四、合上笔记，试着口述

1. 为什么最近 10 条消息不能保证上下文不会超限？
2. Context Window、Input Budget、History Budget 的区别是什么？
3. 在 8,192 Token 的示例中，固定输入增加 1,000，历史预算会变成多少？
4. 选择 G3、G4 后还有 800 Token，为什么程序不继续选较早的 G1？
5. 最新工具结果超出历史预算时，为什么不直接清空窗口继续？
6. Token 预算已经满足，为什么仍可能回答错误？

<details>
<summary>展开核对思路</summary>

1. 每条消息的实际成本差异巨大，工具定义、当前输入等也占空间。
2. Context Window 是服务的容量限制；Input Budget 是本轮扣除输出预留和余量后可用的输入上限；History Budget 是再扣除必须发送的内容后留给历史的部分。
3. 从 3,500 降为 2,500。假设其他限制和预留保持不变。
4. 当前实现选择连续后缀。G2 放不下就停。跳过它并取 G1 属于另一种选择策略，需要考虑语义依赖。
5. 最新结果可能正是本轮推理所需的证据，清空后会丢掉它，还可能破坏工具交互。可以缩小查询范围、获取片段、保留引用或调整预算。
6. 预算保证的是容量方面的条件，必要信息是否齐全、证据是否有效和模型是否正确使用它还要分别验证。

</details>

### 学到什么程度就可以继续？

你暂时不需要自己实现一个 tokenizer，也不用马上接入某个框架。只要可以做到以下三点，就具备了进一步学习 Summary Memory 的基础。

- 给定模型限制和各段成本，独立算出历史预算。
- 给定一串带成本的交互组，手算窗口选择结果，解释临界条件。
- 在 Agent Loop 中指出何时要重新计算，知道哪些任务约束与工具交互需要保护，并能处理基础输入和历史超限。

---

## 十五、下一节 · Node 067：Summary Memory

我们又遇见了一个新问题。G1 是 500 Token，里面有任务最初的讨论；G2 有 900 Token 的搜索细节；G3 则有 2,300 Token 的源码。

所有内容加在一起比较长。但很多时候，我们需要的是过去发生的事情、已经确认的结论和留下的疑问，不需要每次重新读完所有过程。

例如：

~~~text
当前任务：排查日预算等于下限时被拒绝的问题。
限制：只读。
已查：公共校验在适配器之前执行。
待确认：异常是否由公共校验器抛出，单改适配器是否有效。
证据：调用链、校验器源码及对应版本记录。
~~~

如果把较早的若干轮压缩成这样一段，同时保留最近的原始消息，就可能在同样的预算下延续更长的任务。

下一节要解决的是：**怎样压缩过去的信息，并尽可能保留后续执行真正依赖的目标、约束、证据和未完成事项？**
