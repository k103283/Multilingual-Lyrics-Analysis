# 网页展示模块（设计文档 3.4 对齐版）

模块负责人：组员D

## 一、实现范围（逐条对照 3.4 原文）

| 3.4 要求 | 实现位置 | 说明 |
|---|---|---|
| 左右分栏：左侧输入区（文本框、语种下拉、样例按钮、分析按钮） | `index.html` `.workspace` / `.panel-left` | 左栏 380px sticky，只放输入与「分析歌词」按钮 |
| 右侧结果区按行渲染三段式卡片 | `.card` 内三个 `.seg` | 第一段原文、第二段读音、第三段中文译文 |
| 读音按语种区分格式 | `index.html` 第二段依据 `doc.languageCode` 分支 | 日语「振假名 + 罗马字」分色显示；韩语罗马字；英语 IPA 音标 |
| 疑难词在原文中高亮 | `LineHighlighter` + `index.html` `th:utext` | 用 `Token.start/end` 定位插入 `<mark>`，韩语无下标时按分词顺序顺序查找 |
| 悬停显示处理说明 | `mark.hot` 的 `title` | 内容 = 词性(中文) · 标记(多音/缩写/OOV/汉字…) · 释义 |
| 结果区顶部导出按钮，两种格式 | `.toolbar` + `POST /export-markdown` / `POST /export-text` | Markdown 表格版（原文/读音/译文 + 演唱单元表 + 生词表）与纯文本版 |
| 打印视图，隐藏输入区，只保留对照歌词 | `POST /parse-print` → `fullResult.html` | 打印 CSS 隐藏按钮，页内 `window.print()` |
| 内置三首样例各一段，可一键加载 | `GET /sample/{en\|ko\|ja}` | 英语《晨光》/韩语《아침》/日语《朝の光》，每首 4 行一段，点一下自动填充并解析 |

补充：`SongDocument.warnings` 以黄色提示条展示；解析异常以红色提示条展示，不白屏；生词表在结果区底部汇总。

> 注意：英语的疑难词来自「多音词 + 词典未收录词」，普通高频词不会标记，所以英文样例特意放入了 `read`（多音词）用于演示高亮。

## 二、文件清单

1. `src/main/java/org/example/lyric/controller/LyricPageController.java`
   - `GET /`：主页（左右分栏，右侧空状态）
   - `GET /sample/{key}`：样例一键加载并解析
   - `POST /parse-preview`：表单提交 → 分栏结果页
   - `POST /parse-print`：表单提交 → 打印视图
   - `POST /export-markdown`：导出 Markdown 表格
   - `POST /export-text`：导出纯文本

2. `src/main/java/org/example/lyric/controller/LineHighlighter.java`
   - 把一行原文渲染成带疑难词高亮的 HTML；悬停说明含词性（KOMORAN 词性码已翻成中文）、标记、释义

3. `src/main/resources/templates/index.html`：左右分栏 + 三段式卡片 + 样例 + 顶部导出/打印
4. `src/main/resources/templates/fullResult.html`：打印视图（三段式 + 演唱单元 + 高亮）

未修改任何 core / processor / translate 代码，也未改动原 `LyricController`（JSON 接口）。

## 三、本地运行（含两个环境坑）

```bash
mvn clean compile
mvn spring-boot:run
```

浏览器打开 `http://127.0.0.1:8080`。

两个必须注意的点：

1. **Maven 镜像会劫持 jitpack**：`~/.m2/settings.xml` 若为 `<mirrorOf>*</mirrorOf>`，KOMORAN 会永远 404。
   改成 `<mirrorOf>*,!jitpack.io</mirrorOf>`。
2. **JDK 必须是完整可用的 17+**：`javac --release 17` 能通过才行。本机改用 pleiades 自带 JDK 21
   （`java.configuration.runtimes` 默认项 + 终端 `JAVA_HOME` 都指向它）。

## 四、验收自测步骤

1. `GET /` → 左右分栏，右栏显示空状态提示
2. 点「英语 · 晨光」样例 → 4 张卡片，每张 3 段（共 12 段），读音段逐词音标、演唱单元带音节数
3. 点「韩语 · 아침」→ 验证 KOMORAN 可用，演唱单元为更小的切分单位
4. 点「导出 Markdown」→ 浏览器下载 `lyrics-en-时间.md`，内容含三段与演唱单元
5. 点「打印视图」→ 独立页面，Ctrl+P 预览无左栏、无按钮
6. 空输入提交 → 红色提示「解析失败」，不白屏

## 五、仍待其他人处理

- 翻译：`app.translation.enabled=false` 且未填百度密钥，译文一律「译文暂缺」，属预期降级；配好密钥即可验证译文段
- 韩语 processor 的演唱单元切分粒度是否合理，需组员A确认
- 本模块分支待合并进 main
