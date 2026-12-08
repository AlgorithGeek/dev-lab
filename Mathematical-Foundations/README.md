# Mathematical Foundations for Programming

编程数学与基础思维训练。

这里是 `dev-lab` 中结合数学、Java 编程与算法实践的学习专题。它不是按传统数学教材编排的完整课程，而是从真实编程问题出发，补强数量、位置、边界、运算、逻辑、状态与结构等基础能力。

## 学习入口

- [学习路线 Roadmap](Roadmap.md)：5 个 Phase、43 个 Node（初版，可调整）。
- [学习进度](progress.md)：记录当前节点及后续学习状态。
- [笔记模板](Note-Template.md)：按需使用，不要求机械填满所有章节。

## 学习方法

1. 从具体问题、生活例子或 Java 代码出发。
2. 区分数字代表的数量、位置、距离、边界等含义。
3. 从朴素思路推导公式和算法，说明为什么成立；若讨论发现过程，区分合理重构与已知历史事实。
4. 用小例子、图示、手动模拟、反例和边界验证建立直觉。
5. 通过独立练习巩固，并迁移到 Java 和 LeetCode。
6. 完成第一种解法后总览其他代表性解法，再按需要深入。

理解优先于背诵，熟练优先于赶进度。一个 Node 可以对应多篇 Note，不要求一天完成一个节点，也不要求每个节点都写独立项目。

## 目录

```text
Mathematical-Foundations/
├── README.md
├── Roadmap.md
├── progress.md
├── Note-Template.md
├── Phase01-Quantity-Position-Boundary/
├── Phase02-Mathematical-Operations/
├── Phase03-Logic-and-State/
├── Phase04-Spatial-and-Structural-Thinking/
└── Phase05-Algorithmic-Thinking/
```

Phase 管阶段，Node 管知识进度，Note 管学习材料。正式笔记随学习逐步生成，文件名建议为 `Node001-Quantity-Ordinal-Position.md` 等；补充笔记可使用相同 Node 编号加描述。

## 与 LeetCode 的关系

刷题发现薄弱点 → 专项学习与练习 → 回到实际问题验证。两者可并行，不必等专题全部结束才继续刷题。

全部内容由外层 `dev-lab` 仓库统一管理，不创建嵌套 Git 仓库。
