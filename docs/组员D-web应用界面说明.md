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
| 内置三首样例，可一键加载 | `GET /sample/{ja-yisshokenmei\|en-full-moon\|ko-hit-me-up}` | 日语《一笑懸命》（38 行）、英语《Full Moon, Full Life》（102 行）、韩语《Hit Me Up》（84 行），均为**整首歌词**，按钮显示歌名；歌词文件在 `src/main/resources/samples/`，改歌词不必动 Java |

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
4. `src/main/resources/templates/fullResult.html`：打印视图（三段式 + 演唱单元 + 高亮 + 日语振假名/罗马字）
5. `src/main/resources/samples/`：三首整曲样例歌词（`ja-yisshokenmei.txt` / `en-full-moon.txt` / `ko-hit-me-up.txt`），启动时按 UTF-8 读取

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
2. 点「一笑懸命」→ 38 张卡片，读音段显示「振假名 + 罗马字」两列
3. 点「Full Moon, Full Life」→ 102 张卡片，读音段逐词 IPA，`read` 等多音词有高亮
4. 点「Hit Me Up」→ 84 张卡片，验证 KOMORAN 可用，读音段为罗马字，演唱单元为更小的切分单位
5. 点「导出 Markdown」→ 浏览器下载 `lyrics-en-时间.md`，内容含三段与演唱单元
6. 点「打印视图」→ 独立页面，Ctrl+P 预览无左栏、无按钮
7. 空输入提交 → 红色提示「解析失败」，不白屏

> 演示提示：英语整曲 102 行，页面与打印稿都比较长（A4 约 4～5 页）；答辩时间紧时建议先演示日语 38 行，再用英语说明整曲处理能力。

## 五、仍待其他人处理

- 翻译：`app.translation.enabled=false` 且未填百度密钥，译文一律「译文暂缺」，属预期降级；配好密钥即可验证译文段
- 韩语 processor 的演唱单元切分粒度是否合理，需组员A确认
- 本模块分支待合并进 main

## 六、本次修复记录

1. **英语/韩语音标段显示成字面 `t.pronunciation`**：Thymeleaf 三元表达式的 else 分支没包在 `${}` 内，被当成普通文本输出。已改为 `${#strings.isEmpty(t.pronunciation) ? '—' : t.pronunciation}`。
2. **打印视图缺振假名**：`fullResult.html` 原来只输出罗马字，已按 `index.html` 的分支逻辑补上「振假名 + 罗马字」。
3. **样例改为整首歌词**：三首样例换成《一笑懸命》《Full Moon, Full Life》《Hit Me Up》全曲，按钮显示歌名，歌词存放在 `resources/samples/`。
