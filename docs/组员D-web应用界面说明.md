
## 一、我已经完成的内容
新增文件清单：
1. `src/main/java/org/example/lyric/controller/LyricPageController.java`
   - 类型：Spring MVC 页面控制器（@Controller，区别于原有 @RestController 的 JSON 接口 LyricController）
   - 路由：
     - `GET /`：打开歌词输入表单主页
     - `POST /parse-preview`：提交歌词 + 语种，返回预览页面（表单+解析结果一起展示）
     - `POST /parse-print`：提交歌词 + 语种，返回打印专用页面，适配浏览器 Ctrl+P 打印
   - 逻辑：接收表单传入的歌词文本、用户选择语种，调用已有的 `PipelineOrchestrator.process()` 获取 `SongDocument`，把结果传给 Thymeleaf 模板渲染。

2. `src/main/resources/templates/index.html`
   - 功能：主交互页面，包含文本输入框、语种下拉选择框、两个提交按钮（预览 / 跳转打印版）
   - 渲染逻辑：
     - 展示系统警告 `warnings`
     - 双层循环渲染：SongDocument → List<LyricLine> → List<Token>
     - 疑难生词（`token.difficult = true`）标红高亮
     - 展示每行原文、译文、词语读音、释义
     - 底部汇总全部疑难生词列表
   - 样式：简单基础样式，满足小组演示要求

3. `src/main/resources/templates/fullResult.html`
   - 功能：纯打印友好页面
   - 特性：打印时自动隐藏表单、按钮；排版简洁，适合导出 PDF / 纸质打印
   - 复用同一套数据模型，展示内容和预览页一致，去掉交互控件

4. 配套前提确认：
   - 复用项目已有的核心流水线 `PipelineOrchestrator`、`SongDocument`、`LyricLine`、`Token` 等 model，**没有修改原有核心业务代码**
   - 复用原有翻译、语种识别、歌词清洗逻辑；翻译密钥缺失会自动降级显示“译文暂缺”
   - 页面同时支持英语、韩语、日语（取决于底层 LanguageProcessor 是否可用）


## 五、测试流程（小组联测时用）
1. 启动项目，浏览器打开 `http://127.0.0.1:8080`
2. 输入英文歌词，语种选择 en，点击预览，核对：原文、译文、读音、生词标红、警告
3. 切换打印版，Ctrl+P 测试打印效果
4. 测试自动识别语种、翻译密钥缺失场景
5. 待韩语包修好后，再测试韩语歌词解析

## 六、提交规范
本次新增 3 个文件提交在独立分支，不改动 core、processor、translate、原有 LyricController。联调完成后再合并到主分支。
