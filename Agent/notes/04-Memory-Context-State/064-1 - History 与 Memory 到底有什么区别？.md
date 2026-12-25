# 064-1 - History 与 Memory 到底有什么区别？

> Node 064 · Phase 4：Memory / Context / State
>
> 在 Node 019 中，我们已经学过 Context Engineering 的核心问题，即本轮模型到底应该看到什么。
>
> 在进入更复杂的 Memory 系统之前，我们先解决一个最基础的疑问。
>
> **模型上一次推理都结束了，为什么还能接着我们上一次的话继续聊？**
>
> 这节我们从普通的 LLM API 调用出发，逐渐设计一个可以持续推进任务的 Java Agent。目标是弄清楚 History、Memory、Context、State 在这条调用链中分别承担什么职责。

---

## 一、先想象自己正在使用一个编程助手

假设我们正在维护一个 Java 广告投放系统。某渠道允许日预算等于最低值，但创建 Campaign 时，系统把这种请求拦住了。

你打开一个类似 Codex 的编程助手，与它进行了下面的对话。

| 编号 | 谁 | 内容 |
| --- | --- | --- |
| 1 | 你 | 预算校验有误，给两个修法，只读，别改文件。 |
| 2 | 助手 | ① 改公共校验器。② 只改渠道适配器。 |
| 3 | 你 | 会影响其他渠道吗？ |
| 4 | 助手 | 第一种可能会。 |

接下来，你只发送一句话：

> 按第二种继续。

如果你是这位助手，下一步应该干什么？

很自然，你会回想第二种方案，继续只读相关代码，判断是否真能通过修改渠道适配器解决问题。

可是这句最新消息本身只有六个汉字和一个句号。里面没有业务对象、方案内容、当前操作权限。

| 助手需要知道的事情 | 这条信息原本出现在哪里？ |
| --- | --- |
| 排查的是预算校验 | 消息 1 |
| 第二种是什么 | 消息 2 |
| 第一种可能影响其他渠道 | 消息 4 |
| 当前是否允许修改文件 | 消息 1 |
| 用户接下来的选择 | 当前消息 |

那些过去发生的信息，究竟是怎么进入这一次推理的？

下面的系统、代码和业务细节全部用于教学推演。它们不代表 Codex 或任何商业产品未公开的内部实现，也不涉及公司的真实源码。

## 二、从一次最朴素的模型 API 调用出发

回忆第一阶段我们调用 LLM API 时的请求。

假设这一次模型接收到：

~~~json
{
  "messages": [
    {
      "role": "user",
      "content": "按第二种继续。"
    }
  ]
}
~~~

如果这是一次独立调用，服务没有关联前文，会发生什么？

我们不妨构造两份不同的历史。

| 会话 A | 会话 B |
| --- | --- |
| ① 改公共校验器 | ① 只改渠道适配器 |
| ② 只改渠道适配器 | ② 改公共校验器 |
| 当前：按第二种继续 | 当前：按第二种继续 |

两次最新输入完全一样，正确的排查方向却相反。

再强的模型也无法仅从这六个汉字可靠地区分 A 和 B。它或许可以猜测，但缺少决定方案编号含义的具体信息。

这个对照很重要。**如果两个不同的历史可以产生完全相同的请求，就不能要求模型凭这一份请求恢复其中一个历史。**

后来开发 Agent 遇到“模型突然忘记用户要求”，我们可以先沿着这条思路检查输入，再判断是不是模型自身的理解能力问题。

## 三、LLM 本身到底有没有记忆？

“记忆”这个词很容易产生歧义。一个模型知道 Java 语法、能理解同一段上下文里的代码、能接上昨天的聊天，这三件事涉及不同机制。

### 1. 模型为什么知道 Java？

我们第一次使用模型时，就可能问它 BigDecimal.compareTo 和 equals 有什么区别。

模型在训练过程中学习了大量语言、知识和代码规律，这些能力通过模型参数体现。常称为参数化知识。

但它知道 BigDecimal，不等于它知道我们刚才讨论的两个方案分别排在第几个。后者是当前具体会话临时产生的信息。

普通推理调用通常不会因为用户说了一句话，就立即把该事实写进模型权重。

### 2. 同一次推理里，模型为什么能利用前文？

如果完整请求包含了两个方案以及最后的“按第二种继续”，模型就能够依据此次输入进行生成。

模型可以利用当前可用的上下文。在推理过程中还可能使用 KV Cache 等机制复用部分计算结果。你可以先把这种缓存理解为对已经处理过的输入前缀的一种计算优化。

但是 KV Cache 自身不会替应用决定：

- 当前用户属于哪个会话？
- 哪个方案仍然有效？
- 是否允许把上一次的内容提供给这次请求？

这些问题属于会话管理及上下文管理。

### 3. 不同推理之间，为什么有时像是拥有持续记忆？

这里先明确我们讨论的条件。模型参数固定，两次请求独立，没有传递前文，也没有关联服务保存的对话。

在这些条件下，第一次调用临时讨论的预算方案不会自动成为第二次调用可用的信息。

所以常说 LLM API 是无状态的，通常指的是**这种独立调用模式**。具体产品或服务完全可以额外实现会话状态、记忆存储和上下文管理。

例如：

| 应用侧维护对话 | 模型服务维护对话 |
| --- | --- |
| 应用保存旧消息，再提交所需历史 | 应用提交会话 ID 或上一次响应的引用 |
| 应用可以直接观察自己组装的请求 | 服务可以根据引用关联已有内容 |
| 应用负责自己的选择与裁剪 | 服务可能提供相应的上下文管理能力 |

在后一种情况下，即便客户端请求体看起来只有一句话，也不能据此断定模型缺少之前的信息。还要看服务如何定义引用和实际关联了什么内容。

以后说“模型有记忆”时，先问清楚：指训练后知识、本次上下文内的信息，还是跨请求复用的历史？

---

## 四、如果由你来写这个聊天后端

把 Agent 想成一个 Java Web 应用。

前端显示的会话有完整的聊天记录。用户点发送，Controller 收到：

~~~json
{
  "conversationId": "c17",
  "text": "按第二种继续。"
}
~~~

第一版 ChatService 可能只需要：

~~~java
var response = llmClient.chat(request.text());
~~~

第二版有了会话：

~~~java
var history = messageRepository.findByConversation(userId, request.conversationId());
var input = buildInput(history, request.text());
var response = llmClient.chat(input);
~~~

真正的后端还要检查会话属于当前已认证的用户。userId 应来自可信的认证上下文，不能由模型决定，也不能仅相信客户端自行填入的身份字段。

现在我们不需要让模型在两次调用之间自己记住所有信息。应用查询消息库，再把当前需要的内容传给它。

用一个简化时序表示这个过程。

~~~mermaid
sequenceDiagram
    participant U as 用户
    participant S as ChatService
    participant H as 消息库
    participant M as 模型
    U->>S: c17，按第二种继续
    S->>S: 校验用户和会话
    S->>H: 查询相关历史
    H-->>S: 消息记录
    S->>M: 历史、任务信息和本轮问题
    M-->>S: 回答或工具调用
    S->>H: 按实际事件保存新记录
    S-->>U: 展示结果
~~~

这里暂时只观察一次成功的问答。下一节会补充重试、并发、存储时机和工具交互。

### 和 HTTP 的无状态有什么相似处？

你已经做 Java 后端了，可以想想购物车。

第二次请求可能只携带一个 Session 标识。正确的购物车仍然要靠后端找到。知道 Session ID 本身，并不能从中推导出商品明细。

同一用户还可以有多个浏览器页面、多个聊天窗口、多个正在运行的 Agent 任务。登录会话、聊天会话与执行任务的标识往往具有不同的生命周期。

如果只根据 userId 查询全部聊天，线程池会话里的“第二种”和预算会话里的“第二种”就可能相互混淆。

## 五、History 到底是什么？

History 记录的是过去实际发生过的交互。

我们可以把它想象成一张消息表中的记录。

~~~json
[
  {
    "id": "m1",
    "seq": 1,
    "role": "user",
    "content": "预算校验有误，给两个修法，只读，别改文件。"
  },
  {
    "id": "m2",
    "seq": 2,
    "role": "assistant",
    "content": "① 改公共校验器。② 只改渠道适配器。"
  }
]
~~~

实际保存时还可能包含用户 ID、会话 ID、创建时间、工具调用 ID、执行结果、状态、代码版本等字段。具体结构取决于应用。

为什么要记录 role 和顺序？

如果把两条消息直接拼接为一段没有角色信息的文本，模型不一定能准确分辨谁提出要求、谁给出方案。用户说的“第二种”引用的是助手刚才生成的列表，单纯保存用户消息也不够。

### 历史记录是否都是事实？

举个例子。助手曾在消息 m2 中提出“只改渠道适配器”。

之后你实际打开源代码，发现调用顺序如下。

~~~java
public void submit(Campaign campaign) {
    commonValidator.check(campaign);
    adapter.validate(campaign);
    adapter.send(campaign);
}
~~~

假设异常来自 commonValidator.check，那么程序根本不会进入 adapter.validate。只改适配器显然无法解决这次拦截。

原始消息 m2 是否应该认为是错误历史？

从 History 的角度，它准确记录了助手当时提出的候选方案。它不证明候选方案一定可行。

**History 可以准确记录一条错误的推测。** 因此后续组件要区分用户明确要求、助手未经验证的判断、工具观察和任务状态。

---

## 六、如果每次都把完整 History 发过去，会怎样？

假设最初只有四条消息。全部带上，确实是实现连续对话的一种简单方式。

任务继续半小时，助手读取文件、搜索调用链、查看构建日志、分析测试。同一段早期消息会随着每一次后续调用被反复提供。完整历史不断增长。

即使暂时没有超过模型 Context Window，仍然可能出现两个问题。

第一，输入量不断增加，费用和延迟可能随之增长。

第二，很多旧内容已经失去了当前任务的价值。例如助手第一次猜测适配器有问题，后来证据指出公共校验器才是当前排查方向。两条消息如果没有清晰的来源和时间关系，就可能让模型混淆当前判断。

完整历史适合回顾过去。每次推理究竟需要哪些信息，还需要应用再作选择。

## 七、Memory 的核心职责是什么？

先用这一句话理解。

> Memory 是应用为了后续任务和推理，保留、组织、取回和使用过去信息的机制。

在最简单的实现中，可以直接把最近几条 History 拿出来充当 Memory。它不要求一开始就单独维护复杂的记忆数据库。

稍复杂的系统可以做更多事情。

| 存在过去的信息 | 可能怎样用作记忆？ |
| --- | --- |
| 刚才助手列出的两个修法 | 按原消息编号取回 |
| 昨天生成的调查记录 | 在当前任务继续时读取 |
| 用户要求以后示例默认用 Java | 保存为有明确来源和范围的偏好 |
| 某类故障的处理过程 | 在新故障排查时，检索可用案例 |
| 很长的会话中的关键结论 | 用摘要记录主要进展和原始来源 |

观察一下这个表。Memory 的实现可以直接使用原文，也可以使用从原文提取的信息、摘要、结构化记录和检索索引。

路线上把 History 理解为实际发生过的记录，把 Memory 理解为为了下一次推理而提供的信息。工程上我们还常把相关的存储与检索过程一起称为记忆机制。使用不同框架时，术语的具体边界可能有变化。

关键是要知道这些信息来自哪里，以及将在哪个场景发挥作用。

### 为什么还要考虑记忆的信息范围？

例如用户曾说：

> 这个项目必须用 Java 21。

这条信息很可能只适用于当前项目。

用户又说：

> 这次先别改文件。

这个要求作用于当前排查任务。

用户以后说：

> 给我讲解技术时，默认使用 Java 举例。

这才适合作为跨会话的偏好候选。

如果把“这次”当成“以后”，就可能使旧任务的限制错误地影响其他任务。反过来，把持续有效的项目约束只当成一条普通闲聊消息，也可能在会话变长后失去它。

所以 Memory 从一开始就涉及作用范围、来源和有效性。后续 Node 068 会详细讨论跨会话长期记忆。

## 八、Memory 已经存好了，为什么模型还是会忘？

例如系统有一条与会话 c17 关联的记录。

~~~json
{
  "kind": "proposal",
  "conversationId": "c17",
  "options": [
    "改公共校验器",
    "只改渠道适配器"
  ],
  "sourceMessageId": "m2",
  "verification": "pending"
}
~~~

用户发送“按第二种继续”。

如果应用只提交下面三条消息：

~~~json
[
  {"role": "user", "content": "会影响其他渠道吗？"},
  {"role": "assistant", "content": "第一种可能会。"},
  {"role": "user", "content": "按第二种继续。"}
]
~~~

即便方案记录在数据库里，模型仍然没有拿到它。

我们来拆解数据库和模型之间的几步。

~~~mermaid
flowchart TD
    A[过去的交互] --> B[保存历史或提取记录]
    B --> C[按当前任务取回候选信息]
    C --> D[检查范围和有效性]
    D --> E[组装本轮上下文]
    F[当前用户输入] --> E
    E --> G[调用模型]
~~~

只有最终组装到这次请求、或由服务明确关联给这次推理的信息，才可能发挥作用。某条记忆在存储里存在，只能证明应用保存了它。

这就是为什么观察聊天界面不能直接判断模型是否看到了所有消息。

### 一个具体的数据库类比

你在 DataGrip 里看到了表中的一行记录，但 Java 业务代码执行的查询可能带了 status、tenantId 和时间限制，SQL 最终根本没有返回这行。

同样，记忆系统可能在查询、筛选、权限检查、排序或最终裁剪环节移出某条信息。要排查时，最好从最终输入反过来追踪来源。

---

## 九、Context 又是什么？

我们已经有了当前任务的原始历史和记忆机制。现在需要组织一次具体推理所需的材料。

例如，编程助手此次请求可以由以下几部分组成。

| 组成 | 内容示例 |
| --- | --- |
| 固定应用指令 | 做代码调查时要区分证据和猜测 |
| 当前任务信息 | 预算校验有误，当前只读 |
| 取回的记忆 | 两个候选方案及原始顺序 |
| 最近历史 | 用户问是否影响其他渠道 |
| 外部材料 | 当前代码片段、工具结果、业务规则 |
| 当前用户输入 | 按第二种继续 |

这一次模型可以使用的内容及其结构，就是我们在 Context Engineering 中所关心的上下文。

回顾 Node 019，我们学过历史、记忆、工具结果、RAG 文档和业务数据都可能成为 Context 的来源。

现在我们进一步发现，Context 是某一次具体调用的结果。

相同的会话，在第一次推理中可能提供了候选方案；第二次推理中又加入了代码读取结果；第三次根据预算裁剪了部分旧历史。这三次使用的 Context 可以完全不同。

### 一条数据能同时属于 History、Memory 和 Context 吗？

当然可以。

例如消息 m2：

1. 它最初作为助手消息写入历史库。
2. 后来应用把它保留下来，用于解释“第二种”。
3. 本次调用将它放进模型请求。

同一条消息分别充当了 History 的记录、Memory 的可复用信息和 Context 的组成部分。

没有必要为这三个概念机械地复制三份数据。

## 十、再引入一个概念：State

设想普通聊天已经升级为一个能读文件、跑测试的 Agent。

模型生成下一步动作“读取 CampaignService.java”。应用执行工具，然后把结果交给模型。接下来模型可能要求读取另一个类、等待用户确认、或者结束任务。

这意味着程序需要知道当前任务进行到哪里。

~~~json
{
  "taskId": "t9",
  "conversationId": "c17",
  "mode": "READ_ONLY",
  "selectedOption": 2,
  "step": "CHECK_COMMON_VALIDATOR",
  "remainingCalls": 3
}
~~~

这里描述的是当前任务的执行状态。

看一个很直观的区别。助手在历史消息中说“测试已经通过”，但如果真实工具根本没运行测试，你可以根据这句话把任务标记为成功吗？

不能。程序还要核对真实测试结果、执行范围、代码版本，以及现有的状态迁移规则。

再看只读要求。如果用户明确限制了当前任务不能写文件，即使这句话没有进入模型本次请求，工具执行器也应该依据可信的授权状态拒绝写入。

~~~mermaid
flowchart TD
    A[读取当前任务状态] --> B[组装本轮上下文]
    B --> C[调用模型]
    C --> D{模型提出工具调用吗}
    D -->|提出| E[执行层检查权限与参数]
    E -->|通过| F[执行工具并记录结果]
    E -->|拒绝| G[记录拒绝原因]
    F --> H[更新任务状态]
    G --> H
    H --> A
    D -->|没有| I[返回回答]
~~~

这是一个只展示核心关系的 Agent Loop。实际程序还需有取消、步数耗尽、等待审批、错误和完成等停止条件。

因此模型可见的任务信息与程序实际执行权限需要协调，但不能只依赖模型的一次回答或历史截取结果来控制操作。

### State 的内容需要全部提供给模型吗？

例如数据库中的状态可能包含：

- 当前步骤。
- 任务执行模式。
- 重试次数。
- 乐观锁版本。
- 序列化内部字段。

模型通常需要知道和下一步决策有关的部分。数据库版本号可以供程序做并发检查，未必需要让模型看见。

同样，状态字段中如果包含某些尚未确认的判断，也要明确它的来源和语义。存在 State 里不自动代表它是经过验证的事实。

后面 Node 071 至 074 会深入讨论任务内部的 Working Memory 和 State 持久化、版本管理。

---

## 十一、现在把四个概念放在一起

我们终于可以用一个完整的对照理解这一节。

| 概念 | 核心问题 | 在预算排查案例中的体现 |
| --- | --- | --- |
| History | 当时发生过什么？ | 原始的候选方案、问答、工具执行记录 |
| Memory | 过去的信息怎样保留和复用？ | 按来源取回候选方案，必要时保留关键信息 |
| Context | 本次模型调用实际有哪些信息？ | 当前任务、选中的历史、源码结果和当前问题 |
| State | 当前程序正在做什么、允许做什么？ | 任务步骤、只读模式、剩余步数 |

把这个表转化成排查问题的习惯。

| 线上现象 | 优先检查 |
| --- | --- |
| 用户说“之前提到过”，系统数据库没有记录 | 原始消息是否成功保存 |
| 有历史记录，但未选入本次上下文 | 查询范围、选择规则、裁剪或摘要 |
| 输入里明明有正确方案，模型仍然答错 | 输入结构、事实冲突与模型理解 |
| 助手声称执行完毕，程序却无法恢复 | 工具结果记录、任务状态和检查点 |
| 用户只是要求只读，Agent 却尝试写入 | 执行层权限检查，以及上下文里的限制是否正确 |

这个思维很像上个阶段的 RAG Evaluation。我们会先检查检索是否命中正确证据，再评估模型最终答案。记忆问题同样可以分层定位。

## 十二、Java 21 实验：验证信息确实进入了本次输入吗？

不必先申请 API Key。我们把模型暂时从调用链中拿掉，验证输入组装逻辑。

这次我们刻意测试多个情况：

1. c17 中有四条完整历史，分别保留 0、2、3、4 条。
2. 同一个用户打开新会话 c18。
3. 另一个用户也有名为 c17 的会话，但在学习线程池。
4. 当前只读权限由应用中的执行模式独立检查。

实验假设一个会话只有一个当前任务，因而把模式直接存在 Session。多任务系统应采用适合自身任务模型的权限与状态范围。

保存为 `MemoryDemo.java`，运行 `java MemoryDemo.java`。

~~~java
import java.util.*;

public class MemoryDemo {
    record SessionKey(String userId, String conversationId) {}
    record Message(int seq, String role, String content) {}
    enum Mode { READ_ONLY, CAN_WRITE }

    record Session(Mode mode, List<Message> history) {
        Session { history = List.copyOf(history); }
    }
    record Context(Mode mode, List<Message> messages) {
        Context { messages = List.copyOf(messages); }
    }

    static Context buildInput(Map<SessionKey, Session> sessions,
                              SessionKey key, Message current, int limit) {
        if (limit < 0) throw new IllegalArgumentException("negative limit");
        Session session = sessions.get(key);
        if (session == null) throw new IllegalArgumentException("unknown session");
        var history = session.history();
        int from = Math.max(0, history.size() - limit);
        var input = new ArrayList<>(history.subList(from, history.size()));
        input.add(current);
        return new Context(session.mode(), input);
    }

    static boolean contains(Context ctx, String text) {
        return ctx.messages().stream().anyMatch(m -> m.content().contains(text));
    }

    // 教学用执行层检查，真实系统还需核对具体工具和授权范围。
    static boolean canWrite(Session session) {
        return session.mode() == Mode.CAN_WRITE;
    }

    static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        var c17 = new SessionKey("u1", "c17");
        var c18 = new SessionKey("u1", "c18");
        var other = new SessionKey("u2", "c17");

        var sessions = Map.of(
            c17, new Session(Mode.READ_ONLY, List.of(
                new Message(1, "user", "预算校验有误，给两个修法，只读，别改文件。"),
                new Message(2, "assistant", "① 改公共校验器。② 只改渠道适配器。"),
                new Message(3, "user", "会影响其他渠道吗？"),
                new Message(4, "assistant", "第一种可能会。")
            )),
            c18, new Session(Mode.READ_ONLY, List.of()),
            other, new Session(Mode.READ_ONLY, List.of(
                new Message(1, "user", "线程池队列应该怎么选？")
            ))
        );
        var current = new Message(99, "user", "按第二种继续。");

        for (int limit : List.of(0, 2, 3, 4)) {
            var ctx = buildInput(sessions, c17, current, limit);
            boolean hasPlan = contains(ctx, "只改渠道适配器");
            boolean hasReadOnly = contains(ctx, "别改文件");
            System.out.printf("c17 limit=%d sent=%d hasPlan=%b hasReadOnly=%b canWrite=%b%n",
                    limit, ctx.messages().size(), hasPlan, hasReadOnly,
                    canWrite(sessions.get(c17)));
            check(hasPlan == (limit >= 3));
            check(hasReadOnly == (limit >= 4));
            check(ctx.messages().getLast().equals(current));
            check(ctx.mode() == Mode.READ_ONLY);
        }

        var fresh = buildInput(sessions, c18, current, 4);
        var isolated = buildInput(sessions, other, current, 4);
        check(fresh.messages().equals(List.of(current)));
        check(contains(isolated, "线程池"));
        check(!contains(isolated, "只改渠道适配器"));
        check(sessions.get(c17).history().size() == 4);
        boolean rejected = false;
        try {
            buildInput(sessions, new SessionKey("u3", "c17"), current, 4);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        check(rejected);
        check(!canWrite(sessions.get(c17)));
        System.out.println("session isolation, input and permission checks passed");
    }
}
~~~

实际运行结果：

~~~text
c17 limit=0 sent=1 hasPlan=false hasReadOnly=false canWrite=false
c17 limit=2 sent=3 hasPlan=false hasReadOnly=false canWrite=false
c17 limit=3 sent=4 hasPlan=true hasReadOnly=false canWrite=false
c17 limit=4 sent=5 hasPlan=true hasReadOnly=true canWrite=false
session isolation, input and permission checks passed
~~~

### 第一件事：保存的消息和实际发送的消息数量不同

c17 的历史共有四条。当 limit = 2 时，模型输入只包含最后两条历史和当前问题，一共三条。

如果 limit = 3，情况发生了变化。

~~~text
选入：消息2、消息3、消息4、当前问题
丢失：消息1
~~~

这时 `hasPlan=true`，说明可以在输入中找到第二种的文本。但是 `hasReadOnly=false`，说明原始对话里的“别改文件”已经不在消息列表中。

尽管如此，代码中的 `canWrite=false`。因为应用独立的执行模式仍然限制写入。

这里的 `hasReadOnly` 只检查历史与当前消息中的原话，`Context.mode` 仍有当前模式。真实系统可以把可信的任务模式清晰地提供给模型，同时在实际工具执行时再次检查。

### 第二件事：扩大窗口不能解决所有记忆问题

c18 没有任何原始历史。窗口即使从 4 扩展为 100，也查不到 c17 的两个候选方案。

另一个用户 u2 拥有自己的 c17，但它的历史是线程池相关的。只用字符串 conversationId 匹配会话就可能出现串线问题。

实验以 userId 与 conversationId 的组合作为键，并拒绝未知会话。生产代码要使用已认证身份、服务端会话归属校验及实际存储策略，不能由调用方任意指定 User ID 后直接访问。

### 第三件事：这个实验验证了什么？

它验证了原始历史是否正确、哪些消息被选入、其他会话是否隔离，以及模式检查与历史裁剪之间是否独立。

字符串包含检查还不能证明模型能正确推断第二种方案，更不能证明修改建议在真实广告业务中有效。这个实验没有调用 LLM，也没有运行公司项目。

当真实 API 返回错误答案时，我们可以先用类似方法确认上下文组装，再继续验证模型对这些信息的利用程度。

---

## 十三、Memory 和 RAG 有什么联系？

上一阶段我们学习 RAG 时，先把文档索引起来，再根据问题检索相关 Chunk。

Memory 有时候也会用到检索，但它并不一定需要向量数据库。

考虑两个不同的问题。

### 问题一：刚才第二种方案是什么？

当前会话和原始选项列表已知。应用可以直接按消息 ID 找回列表，也可以保留当前任务的选项记录。

如果直接拿“第二种方案是什么”做向量相似度搜索，未必能找到“只改渠道适配器”这一项。因为短指代缺少足够的语义线索。

### 问题二：以前有没有遇到过类似的公共预算校验故障？

现在没有明确的会话 ID 或消息编号。历史案例如果有合适的保存与索引，就可以用关键词、语义检索以及条件过滤寻找相关记录，然后把可用证据放入 Context。

我们可以先这样理解它们的关系。

| 技术 | 主要贡献 |
| --- | --- |
| Memory | 组织和复用与过去交互、用户、任务有关的信息 |
| RAG | 用检索出来的证据辅助生成 |
| Context Engineering | 选择、组合和管理本次输入中的各类信息 |

长期记忆如何选择跨会话的内容，以及什么时候需要 Memory Retrieval，会在后续节点进一步讨论。

## 十四、学习到什么程度就可以继续？

先不要着急去找一个框架的 Memory 接口。合上笔记，试着自己描述下面这件事。

> 为什么用户只发送“按第二种继续”，一个基于 LLM API 的 Java 服务却能正确理解，并在权限允许的范围内继续工作？

如果能说出历史查询、记忆取回、上下文组装和执行状态这几个环节，就已经有了一个重要的基础。

再准备几个自测问题。

1. 为什么保存全部用户消息也可能无法解释“第二种”？
2. 模型知道 Java 集合原理，为什么不代表它知道我刚才选中的某个方案？
3. Memory 存在数据库里，能证明当前模型已经看到了它吗？
4. 同一用户打开新会话知道他的语言偏好，却不记得上个任务的选项，合理吗？
5. 当窗口里只剩方案、没有只读原话时，Agent 应该通过什么机制阻止不允许的写文件动作？
6. 工具执行失败但聊天历史中存在成功声明，程序应该依据什么做状态更新？

<details>
<summary>展开核对</summary>

1. 方案编号可能由助手生成。需要保留助手消息，以及有意义的顺序和角色。
2. 训练后参数化知识与具体会话中临时产生的信息来源不同。
3. 不能。还要检查查询、筛选、关联和最终上下文。
4. 合理。用户级偏好与任务级选项可以有不同的作用范围和生命周期。
5. 由应用维护可信的授权与任务模式，通过工具执行层检查。模型同时可以看到准确的任务要求。
6. 应检查真实工具结果、执行范围以及合法的状态迁移。不能仅凭历史中的自然语言声明判断。

</details>

本节的学习重点是理解一次调用中的数据流和职责划分。现在无需自己实现模型内部缓存、向量检索系统或复杂的 State Machine。

---

## 十五、下一节 · Node 065：Short-term Memory

实验中，我们只调整了一个 limit 参数。

取最近 4 条消息，方案和原始目标都在。

取 3 条，方案仍然存在，之前的只读原话却消失了。

取 2 条，连方案本身也不见了。

现实中的对话会不断加入新消息。假设我们已经采用了“读取历史”的方案，该怎样控制每次提供给模型的历史规模，又怎样防止这个窗口悄悄丢掉正在使用的信息？

下一节 [065-1 · Short-term Memory](065-1%20-%20Short-term%20Memory%20%E5%A6%82%E4%BD%95%E4%BF%9D%E7%95%99%E6%9C%80%E8%BF%91%20N%20%E6%9D%A1%E6%B6%88%E6%81%AF%EF%BC%9F.md) 从最简单的 Message Window 开始解决这个问题。
