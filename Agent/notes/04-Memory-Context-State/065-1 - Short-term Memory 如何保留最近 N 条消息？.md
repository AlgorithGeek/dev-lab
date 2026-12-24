# 065-1 - Short-term Memory 如何保留最近 N 条消息？

> Node 065 · Phase 4：Memory / Context / State
>
> 上一节，用户说“把第二个改成 Java 版”。把历史窗口从 2 调到 4，助手就能看到第二道题了。
>
> 现在只多聊一轮。窗口仍然是 4，第二道题还在吗？

---

## 一、先手算一次窗口滑动

这是会话 c17 已经保存的消息。为了方便追踪，给每条消息分配一个递增序号。

| 序号 | 角色 | 消息 |
| --- | --- | --- |
| 1 | 用户 | 给我两个练习，先别写代码。 |
| 2 | 助手 | ① 统计词频。② 按首次出现顺序去掉重复的订单号。 |
| 3 | 用户 | 我先想想。 |
| 4 | 助手 | 好。 |
| 5 | 用户 | 可以只用标准库吗？ |
| 6 | 助手 | 可以。 |

假设用户在不同时间发来同一个问题“把第二个改成 Java 版”。我们每次只取最近 4 条历史。

| 提问时机 | 选中的历史 | 能否确定第二题？ |
| --- | --- | --- |
| 消息 2 之后 | 1、2 | 能 |
| 消息 4 之后 | 1、2、3、4 | 能 |
| 消息 6 之后 | 3、4、5、6 | 不能 |

最后一次调用有个有意思的现象。助手知道可以用标准库，却不知道要用标准库解决什么问题。

这就是 **Message Window（消息窗口）**。新消息从右边进入，最早的消息从左边移出。它依据消息的新旧做选择，完全没有判断哪条消息更重要。

## 二、短期记忆里的“短”有多短？

在本节的练习助手里，短期记忆负责维持当前会话的连续性。用户可以说“第二个”“继续”“换成 Java”，无需每次重述整个任务。

我们选用最近 N 条消息来实现这个目标。这里有三个彼此独立的设计决定。

| 决定 | 本节的选择 | 改变它会怎样？ |
| --- | --- | --- |
| 从哪里读？ | 当前用户的当前会话 | 换会话后，上一组题目不会自动带过来 |
| 保存多久？ | 实验期间保留完整历史 | 换成数据库后，应用重启也可以恢复历史 |
| 每次选多少？ | 最多 N 条已保存消息 | 增大 N 可以看到更早的对话，也会增加输入量 |

因此，保存在数据库里的对话同样可以用来实现短期记忆。即便一条消息只产生了十秒，期间如果插入大量工具结果，也可能已经滑出了窗口。

### 先把 N 的口径说清楚

沿用 064 的约定，N **只统计本轮之前的历史消息**。当前用户输入单独追加一次，固定的应用指令也单独组装。

- N = 0，仍然发送当前问题。
- N = 4，历史只有 2 条时，发送 2 条历史和当前问题。
- N = 4，历史已有 6 条时，发送 4 条历史和当前问题。

一次普通问答通常产生两条消息。一次带工具调用的问答可能产生更多。产品说“记住最近五轮”，开发直接写 `limit = 5`，双方理解的行为就可能差一倍甚至更多。

## 三、Java 21 实验：让窗口真的滑起来

上一节用 `subList` 从完整历史里截取后缀。这次换一个角度：每次写入消息时就维护好最近 N 条，下次请求直接取快照。

Java 的 `ArrayDeque` 适合做这个练习。`addLast` 把新消息放在队尾，`removeFirst` 淘汰队首最老的消息。我们另外保留一份完整历史，用于验证移出窗口后数据还在。

保存为 `WindowDemo.java`，运行 `java WindowDemo.java`。无需模型 API 或第三方依赖。

~~~java
import java.util.*;

public class WindowDemo {
    record Message(int id, String role, String text) {}

    static class Conversation {
        private final int limit;
        private final List<Message> history = new ArrayList<>();
        private final Deque<Message> window = new ArrayDeque<>();

        Conversation(int limit) {
            if (limit < 0) throw new IllegalArgumentException("limit < 0");
            this.limit = limit;
        }

        void save(Message message) {
            Objects.requireNonNull(message);
            history.add(message);
            window.addLast(message);
            if (window.size() > limit) window.removeFirst();
        }

        List<Message> buildInput(Message current) {
            var input = new ArrayList<>(window);
            input.add(current);
            return List.copyOf(input);
        }
    }

    static List<Integer> ids(Collection<Message> messages) {
        return messages.stream().map(Message::id).toList();
    }

    static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        var messages = List.of(
            new Message(1, "user", "给我两个练习，先别写代码。"),
            new Message(2, "assistant", "① 统计词频。② 按首次出现顺序去掉重复的订单号。"),
            new Message(3, "user", "我先想想。"),
            new Message(4, "assistant", "好。"),
            new Message(5, "user", "可以只用标准库吗？"),
            new Message(6, "assistant", "可以。")
        );
        var current = new Message(7, "user", "把第二个改成 Java 版。");
        var chat = new Conversation(4);
        for (var m : messages) {
            chat.save(m);
            System.out.println("save " + m.id() + " -> " + ids(chat.window));
        }
        var input = chat.buildInput(current);
        System.out.println("history = " + ids(chat.history));
        System.out.println("input   = " + ids(input));

        check(ids(input).equals(List.of(3, 4, 5, 6, 7)));
        check(chat.buildInput(current).equals(input));
        check(chat.history.size() == 6 && chat.window.size() == 4);
        var zero = new Conversation(0);
        zero.save(messages.getFirst());
        check(zero.buildInput(current).equals(List.of(current)));

        // 用完整历史做对照，验证每次写入后的窗口。
        for (int n = 0; n <= 8; n++) {
            var c = new Conversation(n);
            for (var m : messages) {
                c.save(m);
                int end = c.history.size();
                var expected = c.history.subList(Math.max(0, end - n), end);
                check(List.copyOf(c.window).equals(expected));
            }
        }
        System.out.println("checks passed");
    }
}
~~~

运行结果：

~~~text
save 1 -> [1]
save 2 -> [1, 2]
save 3 -> [1, 2, 3]
save 4 -> [1, 2, 3, 4]
save 5 -> [2, 3, 4, 5]
save 6 -> [3, 4, 5, 6]
history = [1, 2, 3, 4, 5, 6]
input   = [3, 4, 5, 6, 7]
checks passed
~~~

**仔细看 save 5 和 save 6。** 用户刚问完“可以只用标准库吗”，第二题还在。助手自己回复了一个“可以”，题目就被挤出去了。窗口里的每个位置成本相同，两字回复和整段题目各占一个位置。

最后的循环还有一个用处。只要写入顺序一致，队列中的消息就应该始终等于完整历史的最后 N 条。我们用上一节的算法当对照，验证了 9 种窗口大小，每种检查 6 次写入。以后把队列换成 Redis，也可以沿用这个测试思路。

## 四、放到 Spring Boot 里，什么时候写入当前消息？

看下面这段伪代码，试着找出重复消息。

~~~java
chat.save(current);
var input = chat.buildInput(current);
~~~

假设窗口原来是 3、4、5、6。第一行执行完，窗口变成 4、5、6、7。第二行又追加了一次 7，最终得到 **4、5、6、7、7**。当前问题重复了，还额外丢掉了一条历史。

对于本节的单线程示例，可以这样安排顺序。

~~~java
var input = chat.buildInput(current);
var answer = llm.call(input);   // 这里假设返回 Message
chat.save(current);
chat.save(answer);
~~~

这样做有个代价。调用模型期间如果服务崩溃，用户刚发的问题还没保存。实际业务如果要求先落库，可以先为当前消息分配会话内序号，再查询严格早于它的历史。

~~~sql
SELECT seq, role, content
FROM chat_message
WHERE user_id = :authenticatedUserId
  AND conversation_id = :conversationId
  AND seq < :currentSeq
ORDER BY seq DESC
LIMIT :n;
~~~

取最近 4 条时，查询返回 6、5、4、3。组装请求前要恢复成 3、4、5、6，再追加 7。这里假定会话内序号唯一且按对话顺序分配，用户身份来自认证上下文。

要注意，`seq < :currentSeq` 只能排除当前和后续消息。如果同一会话同时收到两个请求，后一条消息仍可能读到一个尚未回复的问题。需要严格一问一答时，可以让同一会话的请求串行执行。

示例中的 `Conversation` 只服务一个会话，完整历史会持续增长。不要把这个可变对象直接放到所有用户共享的单例 Service 字段里。已有消息表时，可以先按需查询最近 N 条，省去维护第二份窗口的同步工作。

## 五、工具调用会怎样打破窗口边界？

假设一次查询产生了下面四条消息。

| 序号 | 角色 | 内容 |
| --- | --- | --- |
| 11 | user | 查询活动 123 的预算 |
| 12 | assistant | 发起工具调用，调用 ID 为 call_8 |
| 13 | tool | 返回 call_8 的结果，日预算为 500 元 |
| 14 | assistant | 活动 123 的日预算为 500 元 |

下一轮用户问“那一个月呢？”如果只取最近两条，窗口从 13 开始。工具结果引用了 call_8，发起调用的那条消息却已经被裁掉了。要求调用与结果配对的接口可能拒绝这组输入。

可以把 12 和 13 当作一个整体处理。若允许扩大窗口，就向前补齐 12。若只能保留两条，且 14 已经包含所需信息，可以舍弃孤立的 13，只保留 14。一次发起多个工具调用时，还要检查每个调用 ID 对应的结果是否齐全。

这个例子里还有一个业务问题。即使消息完整，“一个月”也可能指按 30 天估算，或者按某个自然月计算。上下文选择解决了预算来源，剩下的歧义仍然需要说明假设或向用户确认。

## 六、回到开头，怎么让第二道题一直可用？

把 N 从 4 改成 5，消息 2 就回来了。可再来一条消息，它又会滑出去。如果产品要求“选题结束之前，随时都能说第二个”，可以把当前有效的选项单独保存在会话里。

~~~json
{
  "activeExerciseSet": {
    "sourceMessageId": 2,
    "options": ["统计词频", "订单号去重，保留首次出现顺序"]
  }
}
~~~

组装请求时，把有效选项和最近几条消息一起提供给模型。用户说“再换两题”后，用新列表替换旧列表。用户结束练习时，清除当前选项。否则下一次说“第二个”，助手反而可能引用上一组题。

这里要记住一个判断方法。**最近几句对话可以随窗口滑动，完成任务仍然必需的信息要有明确的保留和失效条件。** 后面的 Working Memory 和 Agent State 会继续展开这个问题。

## 七、自测

1. 历史有 6 条，当前问题是第 7 条。按本文约定，N 最小取多少才能让模型看到第 2 条？
2. 如果只保存一个长度为 4 的队列，临时把容量调到 8，能恢复前两条吗？
3. 为什么同一次模型调用重试时，不应该反复执行 `save(current)`？
4. 10 条消息里有一条包含几万行报表。限制消息条数能保证请求放得下吗？

<details>
<summary>展开核对思路</summary>

1. N = 5。历史选中 2 至 6，再追加当前问题 7。
2. 不能。扩大容量只影响以后的淘汰行为。恢复旧消息需要另有完整历史或其他可靠来源。
3. 重复写入会占据窗口位置，挤掉旧消息。可复用同一份输入快照，持久化时按请求 ID 去重。
4. 不能。消息长度差异很大，还要考虑固定指令、工具定义和输出预留空间。

</details>

---

## 八、下一节点

**Node 066 · Token Window Memory**

如果“可以”与一份两万行的报表都只算一条消息，怎么决定下一次请求到底能放多少历史？下一节把窗口的计量单位从消息条数换成 Token。
