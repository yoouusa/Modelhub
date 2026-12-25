# ModelHub v0.2.0

用六条客服评论比较两个模拟模型的情感分类结果。这个 Java 小项目演示了一个常见的评测问题：当一个模型超时，两边的准确率还能直接比较吗？

## 本地运行

使用 JDK 21 和 Maven 3.9.x，在项目根目录执行以下命令。首次构建需要联网下载依赖。

```sh
mvn clean verify
java -jar target/modelhub.jar
```

打开 [本地评测页](http://127.0.0.1:8081/)。按 Ctrl+C 停止。如果端口被占用，可运行 `java -jar target/modelhub.jar --server.port=9090` 并访问 [备用地址](http://127.0.0.1:9090/)。

JAR 已包含页面和六条样本，可以单独复制到装有 Java 21 的机器运行。默认只监听本机，无需数据库或 API 密钥。模型输出按样本编号预设，数据仅供演示，不能用于推断真实模型性能。

## 复现一次对比

1. 默认选择“共同有效样本”。两个模型都答对了 4 条，准确率均为 80%。
2. 勾选“仅看预测错误或超时”。第 02 条是 D 预测错误，第 04 条是 Q 预测错误，第 06 条是 D 预测错误、Q 超时。
3. 切换到“各自有效样本”。第 06 条重新计入 D 的分母，Q 仍只有 5 条有效预测。

| 统计范围 | Mock D | Mock Q |
| --- | --- | --- |
| 共同有效样本 | 4/5 · 80% | 4/5 · 80% |
| 各自有效样本 | 4/6 · 66.7% | 4/5 · 80% |
| 有效返回数 | 6/6 | 5/6 |

超时不计为有效预测。没有可计分的样本时页面显示“—”。切换统计口径不会隐藏明细行。

## 代码与接口

Spring Boot 在启动时读取样本并生成一份只读报告。两个接口共享同一份预测结果，重新加载数据需要重启服务。

| 模块 | 职责 |
| --- | --- |
| [ReviewRepository](src/main/java/cn/modelhub/evaluation/ReviewRepository.java) | 读取 UTF-8 CSV，校验表头、列数、编号和标注 |
| [MockModels](src/main/java/cn/modelhub/evaluation/MockModels.java) | 根据样本编号返回 D、Q 两个模拟模型的预测 |
| [EvaluationService](src/main/java/cn/modelhub/evaluation/EvaluationService.java) | 分别计算共同有效样本和各自有效样本的得分 |
| [EvaluationController](src/main/java/cn/modelhub/evaluation/EvaluationController.java) | 提供两个只读 HTTP 接口 |
| [index.html](src/main/resources/static/index.html) | 展示准确率和逐条预测，支持筛选错误和超时 |

- [GET /api/predictions](http://127.0.0.1:8081/api/predictions) 返回样本、标注和两组预测。标签 `pos`、`neg`、`neu` 分别代表正面、负面、中性。
- [GET /api/report](http://127.0.0.1:8081/api/report) 返回明细 `rows`、共同有效统计 `paired` 和各自有效统计 `valid`。准确率按 `correct / total` 计算。

## 自定义样本

复制 [示例 CSV](examples/reviews.csv) 后修改，保留表头 `id,text,label`，使用 UTF-8 编码。允许选取或重排 01 至 06 中的任意非空子集，每个编号最多出现一次。用双引号包住含英文逗号或换行的文本，字段内部的双引号写两次。修改文本不会改变对应编号的模拟输出。

```sh
java -jar target/modelhub.jar --modelhub.reviews=examples/reviews.csv
```

可以把路径换成自己的文件。不指定路径时使用构建时打包的样本。文件格式错误或编号未知时，服务会拒绝启动。

## 测试

`mvn clean verify` 运行 Java 单元测试并生成可执行 JAR。还可用 Python 3.9+ 的标准库从临时目录启动 JAR，验证实际页面、接口、超时、错误响应及自定义 CSV。

```sh
python tests/test_demo.py -v
```

## 版本记录

- **v0.2.0** 将单文件服务迁移至 Java 21 和 Spring Boot，使用框架完成 JSON 序列化。保留 v0.1.0 的页面、接口和评分口径，增加带引号及多行 CSV 的支持。原启动命令 `java ModelHub.java` 已替换为上面的 JAR 命令。
- **v0.1.0** 提供六条评论、两个模拟模型和评测页面。

下一阶段计划加入 MySQL 持久化、数据库迁移和用户登录。当前版本只适合本地演示。
