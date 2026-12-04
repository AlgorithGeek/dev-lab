# World Archive · 世界档案馆

Node 042 的轻量 Tool Agent 学习项目。目标是让 AI 自主查询虚构世界的历史档案，而不是凭空编造历史。

## 当前状态

仅搭建基础骨架。示例数据为临时虚构设定，可随时修改。尚未实现数据加载、模型调用、工具或 Agent Loop。

## 技术栈

- Java 21 / Maven / FastJSON2
- 后续使用 JDK HttpClient 与百炼 OpenAI-compatible API（qwen3.8-max）
- JSON 文件、控制台 CLI
- 不引入 Spring Boot、MySQL、Redis 或前端

## 打开与启动

在 IDEA 中打开本目录或 pom.xml，选择 JDK 21，导入 Maven。
运行 `com.avexvertex.worldarchive.Main`，目前只会显示欢迎信息，不会请求模型。
也可以在项目目录执行 `mvn clean package`，再执行 `java -cp target/classes com.avexvertex.worldarchive.Main`。

后续接入模型时使用环境变量 DASHSCOPE_API_KEY，不把密钥写入代码或 Git。

## 下一步（一起写）

1. 从 resources/world/events.json 读取历史事件，设计 Java 数据对象。
2. 实现第一个查询 Tool，观察参数与结果。
3. 按需实现 Tool Definition、模型请求、Dispatcher 与有界 Agent Loop。
4. 增加控制台输入，尝试实际问题。

其余工具按兴趣逐步增加，不要求每项单独编写实验文档。原有学习项目保持不变。
