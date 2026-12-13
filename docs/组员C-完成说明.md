# 组员 C 工作说明：英语处理与翻译模块

> 对应分工表（表 8）：**组员 C｜英语与翻译｜缩写规范化、CMU 词典解析、音标映射、翻译接口与缓存**
>
> 代码位置：`org.example.lyric.english`、`org.example.lyric.translate`
>
> 文档版本：V1.0（2026-12）

---

## 1. 完成范围

| 分工要求 | 实现 | 对应功能需求 |
| --- | --- | --- |
| 缩写规范化 | `EnglishContractionNormalizer`：固定映射表 + `n't / 'll / 're / 've / 'm / 'd / -in'` 后缀规则，弯引号归一 | FR3、FR4、FR9 |
| CMU 词典解析 | `CmuDictionary`：加载 `src/main/resources/cmudict.dict`，135 166 条读音，支持 `word(2)` 多读音合并 | FR4 |
| 音标映射 | `ArpabetToIpa`：ARPAbet → IPA，按音节切分、最大首音原则、主/次重音符号 | FR4 |
| 翻译接口与缓存 | `BaiduTranslationProvider`（签名、批量、超时）、`TranslationService`（Caffeine + SQLite 两级缓存、失败降级）、`SqliteTranslationCache` | FR6、FR10 |
| 支撑工作（英语插件） | `EnglishTokenizer`、`EnglishPosTagger`、`EnglishHeteronymResolver`、`EnglishG2pFallback`、`EnglishSyllableCounter`、`EnglishLanguageProcessor` | FR2、FR3、FR4、FR5、FR8、FR9 |

英语插件已注册为 Spring Bean（`@Component`，语种代码 `en`），与韩语插件、示例插件并存；`LanguageDetector` 判定为 `en` 时自动路由，无需改动编排层。

---

## 2. 代码结构

```
src/main/java/org/example/lyric/
├── english/
│   ├── EnglishLanguageProcessor.java      英语插件入口（实现 LanguageProcessor）
│   ├── EnglishTokenizer.java              保留撇号/连字符的分词，记录起止下标
│   ├── EnglishContractionNormalizer.java  口语缩写与连读写法规范化
│   ├── CmuDictionary.java                 CMU 发音词典解析与查询（单例共享）
│   ├── ArpabetToIpa.java                  ARPAbet → IPA、音节切分、重音标注
│   ├── EnglishHeteronymResolver.java      read/live/close 等异读词消歧
│   ├── EnglishG2pFallback.java            未登录词的字母到音素规则
│   ├── EnglishPosTagger.java              规则词性标注
│   └── EnglishSyllableCounter.java        IPA 音节计数
└── translate/
    ├── TranslationService.java            逐行翻译编排：缓存 → 批量 → 降级
    ├── TranslationProvider.java           翻译提供方接口
    ├── BaiduTranslationProvider.java      百度翻译签名与 HTTP 调用
    ├── TranslationCache.java              缓存接口
    ├── SqliteTranslationCache.java        SQLite 持久缓存
    ├── TranslationProperties.java         app.translation.* 配置
    ├── TranslationResult.java             译文 + 警告
    └── TranslationException.java          接口异常

src/main/resources/
├── cmudict.dict                           CMU 发音词典（约 3.6 MB）
└── samples/english-sample.txt             英语演示样例歌词
```

测试位于 `src/test/java/org/example/lyric/english` 与 `.../translate`，共 52 个用例（全项目 75 个）。

---

## 3. 英语处理流水线

### 3.1 分词

`EnglishTokenizer` 用正则一次扫描完成“词 + 标点”切分，特点：

- 撇号保留在词内：`don't`、`y'all`、`o'clock`、`'cause` 不会被拆开；
- 支持前导撇号词（`'em`、`'til`、`'n'`）与连字符词（`close-up`）；
- 弯引号 `’`、全角撇号 `｀` 统一为直撇号后再匹配，替换一一对应，**下标不变**；
- 每个词记录 `start/end`，写入 `Token.start/end`，供界面高亮与原文对齐；
- 数字单独成词，标点单独成词（词性 `PUNCT`）。

### 3.2 缩写规范化

策略是**词典直查优先、规范化兜底**：

1. 先拿原词查 CMU 词典。`don't`、`can't`、`gonna`、`wanna`、`y'all`、`'cause` 在词典中都有独立词条，直接得到更接近演唱的读音（如 `gonna → ˈɡɑːnə`），同时打上「缩写」标记；
2. 词典查不到时，再用规范化结果逐词注音（如 `gonna → going to`），避免整行因一个词失败；
3. 两种路径都失败才进入 OOV 规则回退。

这样做比“先展开再查词典”覆盖率更高，也不会把 `gonna` 念成 `going to` 四个音节。映射表覆盖：

- 否定缩写：`don't / doesn't / didn't / can't / won't / ain't / mustn't ...`
- be/have/will 缩写：`I'm / you're / he's / we've / they'll / I'd ...`
- 口语连读：`gonna / wanna / gotta / lemme / gimme / kinda / sorta / outta / dunno / coulda ...`
- 省略写法：`'cause / 'em / 'til / 'bout / 'round / nothin' / lovin' ...`
- 后缀兜底：`n't → not`、`'ll → will`、`'re → are`、`'ve → have`、`'m → am`、`'d → would`、`-in' → -ing`

### 3.3 CMU 词典解析

词典为纯文本，每行 `词 音素...`，多读音用 `word(2)` 标号：

```
hello HH AH0 L OW1
read R EH1 D
read(2) R IY1 D
```

`CmuDictionary` 的处理：

- 跳过 `;;;` 注释行，按空白切分；
- 用正则 `^(.+?)\((\d+)\)$` 把 `read(2)` 归并到词根 `READ` 下，**保持文件顺序**；
- 音素字符串做池化，135 166 条读音只保留约 40 个共享字符串，降低内存占用；
- 查询键统一大写、统一撇号、去掉首尾标点，因此 `Hello,` 也能查到；
- 单例 `CmuDictionary.shared()` 全进程只解析一次，首次查词时加载约 0.2 秒。

### 3.4 ARPAbet → IPA

`ArpabetToIpa` 不是逐音素替换，而是先切音节再拼写：

1. 以元音音素为音节核，把音素串切成 `(首音, 元音, 尾音)`；
2. 元音之间的辅音串按**最大首音原则**分配给后一音节（`hello` 的 `/l/` 归后，得到 `həˈloʊ`；`computer` 的 `/pj/` 归后，得到 `kəmˈpjuːtɚ`）；
3. 重音数字 1 → `ˈ`，2 → `ˌ`，写在重读音节首音之前；
4. 单音节词不标重音，避免歌词每个词都出现 `ˈ`。

主要映射（节选）：

| ARPAbet | IPA | ARPAbet | IPA |
| --- | --- | --- | --- |
| AH0 / AH1 | ə / ʌ | ER0 / ER1 | ɚ / ɜːr |
| IY | iː | IH | ɪ |
| EY | eɪ | OW | oʊ |
| AA | ɑː | AO | ɔː |
| TH | θ | DH | ð |
| SH | ʃ | ZH | ʒ |
| JH | dʒ | CH | tʃ |
| R | ɹ | G | ɡ |

示例：`HH AH0 L OW1 → həˈloʊ`、`W ER1 L D → wɜːrld`、`AH2 N D ER0 S T AE1 N D → ˌʌndɚˈstænd`。

### 3.5 异读词消歧

`EnglishHeteronymResolver` 对 12 个歌词常见异读词按上下文选读音，并在结果中标记「多音」：

| 词 | 规则示例 | 读音 |
| --- | --- | --- |
| read | `have/has/had` 之后或 `yesterday/ago` 之前 | 过去式 `ɹed`；否则 `ɹiːd` |
| live | `a live show`、`be + live` | 形容词 `laɪv`；否则动词 `lɪv` |
| close | `close to`、`so close` | 形容词 `kloʊs`；否则动词 `kloʊz` |
| use | `the use of` | 名词 `juːs`；否则动词 `juːz` |
| record / present | 限定词之后 | 名词（重音在前）；否则动词 |
| wind / tear | 后接 `up/down/apart` 等 | 动词；否则名词 |
| lead | `the lead guitar` | 金属/领奏 `led`；否则 `liːd` |
| minute | `minute detail` | `maɪˈnuːt`；否则 `ˈmɪnɪt` |
| bass | `bass fish` | `bæs`；否则音乐 `beɪs` |

词典中 `THE`、`A`、`IT` 等弱读变体不标「多音」，避免生词表被功能词淹没。

### 3.6 未登录词回退

`EnglishG2pFallback` 按“长组合优先”的规则生成近似音标：

- 组合规则：`tion → ʃən`、`ough → ɔː`、`ph → f`、`sh/ch/th/wh`、`ck/ng/qu`、`ee/ea/oo/ai/ay/oa/ow/oi/au` 等；
- 位置规则：词首 `kn → n`、`wr → r`、`gh → ɡ`；词尾 `mb/mn → m`、`ed → d`；
- 拼读规则：双写辅音只读一次；“元音 + 辅音 + 词尾 e”读长音（`type → taɪp` 类）；词尾 `y` 短词读 `aɪ`、长词读 `i`；
- 软音规则：`c/g` 在 `e/i/y` 前读 `s/dʒ`；
- 数字按英文数字逐位读。

结果统一打 `OOV` 标记并标为疑难词，界面与报告都能统计未登录率。

### 3.7 词性标注

规则标注器输出 `DT / PRP / PRP$ / IN / TO / CC / MD / VB* / NN* / JJ* / RB / UH / CD / PUNCT / CONTR`：

1. 功能词查表（限定词、代词、介词、连词、情态动词、助动词、副词、感叹词）；
2. 后缀规则：`-ing → VBG`、`-ed → VBD`、`-ly → RB`、`-est/-er → JJS/JJR`、复数 `-s → NNS`；
3. 上下文修正：代词/情态动词/`to` 之后的疑似名词改判 `VB`；
4. 句首之外的大写词倾向 `NNP`。

词性参与异读词选择，也随 `Token.partOfSpeech` 返回给界面。

### 3.8 演唱单元切分（英语部分）

按设计文档 4.5 节实现，英语阈值为 **8 至 12 个音节**：

1. 先按 `, . ? ! … ; : — –` 粗切，标点跟随前一片段；
2. 片段不超过 12 音节则整体成一个单元；
3. 超过 12 音节时，累计到 8 音节后**优先在连词、介词、冠词之后**切分（`and / but / because / to / of / in / the / my ...`）；
4. 剩余不足 4 音节时不再切，避免产生无法换气的碎片；
5. 单元文本按原顺序重建，标点前不加空格，`Hello, world!` 得到 `Hello,` 与 `world!` 两个单元。

### 3.9 标记约定

`Token.flags` 中可能出现的值（界面可据此显示徽标）：

| 标记 | 含义 | 来源 |
| --- | --- | --- |
| `缩写` | 原文是缩写/连读写法 | 规范化模块 |
| `多音` | 异读词，读音依赖上下文 | 异读词模块 |
| `OOV` | 词典未收录，音标由规则推测 | 回退模块 |
| `数字` | 数字按英文读法注音 | 分词/回退 |

---

## 4. 翻译模块

### 4.1 百度翻译签名

按官方规则：

```
sign = MD5(appId + q + salt + secretKey)
```

`q` 使用原始查询串（不做 URL 编码）参与签名，提交表单时再对每个字段做 UTF-8 URL 编码。单元测试使用官方文档示例校验：`appid=2015063000000001, q=apple, salt=1435660288, key=12345678` → `f89f9594663708c1605f3d736d01d2d4`。

### 4.2 批量请求

- 多行用 `\n` 拼接成一次请求（清洗后的歌词行内不会出现换行）；
- 按 UTF-8 字节数分组，每组不超过 4500 字节（接口上限 6000，留余量）；
- 返回后按 `\n` 切分，行数不一致立即抛异常；
- `TranslationService` 捕获批量异常后退回**逐行请求**，单行仍失败才输出空译文。

### 4.3 两级缓存

| 层级 | 实现 | 键 | 说明 |
| --- | --- | --- | --- |
| L1 进程内 | Caffeine | 语种 + `\u0001` + 原文 | 最大 10 000 条，访问后 6 小时过期 |
| L2 持久化 | SQLite `translation_cache` 表 | `(language_code, source)` 主键 | 默认 `data/translation-cache.db`，重启后仍有效 |

查询顺序：L1 → L2 → 翻译接口；命中的 L2 结果回填 L1，接口返回的新译文批量写回两层。数据库不可用（无写权限等）只记录警告并退化为不缓存。

### 4.4 失败降级

| 情况 | 行为 |
| --- | --- |
| `app.translation.enabled=false` | 不发起任何请求，译文为空，警告“翻译功能未启用” |
| 未配置 appId/secretKey | 不发请求，警告“未配置百度翻译 appId / secretKey” |
| 网络异常 / 额度耗尽 / 错误码非 0 | 记录警告，译文为空，界面显示“译文暂缺” |
| 批量行数不一致 | 退回逐行请求 |
| 缓存读写异常 | 记录警告，继续走接口，不影响主流程 |

任何翻译异常都不会中断歌词分析，原文与读音始终可用（对应非功能需求）。

### 4.5 配置项

`src/main/resources/application.properties`：

| 配置 | 默认值 | 说明 |
| --- | --- | --- |
| `app.translation.enabled` | `false`（可用环境变量 `TRANSLATION_ENABLED` 覆盖） | 翻译总开关 |
| `app.translation.app-id` | 空（`BAIDU_TRANSLATE_APP_ID`） | 百度应用标识 |
| `app.translation.secret-key` | 空（`BAIDU_TRANSLATE_SECRET_KEY`） | 百度密钥 |
| `app.translation.endpoint` | 百度官方地址 | 便于测试替换 |
| `app.translation.target-lang` | `zh` | 目标语言 |
| `app.translation.timeout-ms` | `5000` | 连接与请求超时 |
| `app.translation.cache-path` | `data/translation-cache.db`（`TRANSLATION_CACHE_PATH`） | SQLite 路径 |
| `app.translation.memory-cache-enabled` | `true` | 是否启用 Caffeine |
| `app.translation.memory-cache-size` | `10000` | L1 最大条目数 |

语种映射：`ja → jp`、`ko → kor`、`en → en`、`zh → zh`。

---

## 5. 对公共模型的增量修改

为满足设计文档表 3 对 `Token` 字段的要求，做了**向后兼容的增量修改**，不影响现有日语/韩语/示例插件：

| 类 | 新增 | 说明 |
| --- | --- | --- |
| `Token` | `int start`、`int end` | 词在本行原文中的起止下标（0 起，不含 end；未知为 -1） |
| `Token` | `List<String> flags` + `addFlag/hasFlag` | 缩写、多音、OOV、数字等标记 |
| `SongDocument` | `List<String> warnings` | 翻译降级、清洗提示等，随 JSON 返回 |
| `PipelineOrchestrator` | 四参构造器 + 保留三参构造器 | 三参构造器内部使用 `TranslationService.disabled()`，旧测试无需改动 |

翻译步骤插在“组装文档”之前：把每行 `originalText` 交给 `TranslationService`，回填 `LyricLine.translation`，警告写入 `SongDocument.warnings`。

---

## 6. 构建、运行与验证

### 6.1 环境

- JDK 17（Amazon Corretto 17.0.21 已验证）
- Maven 3.9（IDEA 自带 Maven 也可）
- 无需联网即可编译与测试（依赖已在本地仓库；CMU 词典随源码提交）

### 6.2 命令

```bash
mvn -o clean test        # 离线跑全部测试
mvn -o spring-boot:run   # 启动服务（默认 8080）
```

IDEA 中直接运行 `LyricLearningSystemApplication` 即可。

### 6.3 接口调用示例

```bash
curl -X POST "http://localhost:8080/api/lyrics/process" \
  --data-urlencode "language=en" \
  --data-urlencode "lyrics=Hello, world! I don't wanna live forever"
```

返回的 `lines[].tokens[].pronunciation` 为 IPA，`lines[].translation` 为中文译文（未启用翻译时为空串，`warnings` 中有说明）。

### 6.4 测试结果

`mvn -o test`：**75 个用例全部通过**（原有韩语/示例 23 个 + 组员 C 新增 52 个）。

| 测试类 | 覆盖点 |
| --- | --- |
| `EnglishTokenizerTest` | 撇号、连字符、数字、标点、起止下标 |
| `EnglishContractionNormalizerTest` | 固定映射、后缀规则、弯引号 |
| `CmuDictionaryTest` | 大小写/标点、多读音合并、共享词典加载 |
| `ArpabetToIpaTest` | 单元音、双元音、重音位置、单音节、纯辅音 |
| `EnglishLanguageProcessorTest` | 缩写、异读词、OOV、数字、演唱单元、下标 |
| `EnglishPipelineTest` | 编排器集成、自动语种路由、翻译回填 |
| `EnglishSpringWiringTest` | Spring 容器装配三语插件与翻译服务 |
| `BaiduTranslationProviderTest` | 官方签名向量、语种映射、批量表单、错误码 |
| `SqliteTranslationCacheTest` | 读写、重开持久化、语种区分、批量替换、内存库 |
| `TranslationServiceTest` | 批量、缓存命中、失败降级、行数不一致回退、空行 |

### 6.5 IDEA 设置（重要）

当前工程 `pom.xml` 固定 `<java.version>17</java.version>`，Spring Boot 3.2 也只支持 Java 17：

1. **Project SDK**：File → Project Structure → Project → SDK 选 `17`；
2. **Language level**：同一页与 Modules → `LyricLearningSystem` 的 Language level 都改为 **17**。当前 IDEA 里若显示 27，属于 IDE 语言级别与 JDK 不匹配，会出现“无效的目标发行版”或预览特性报错；
3. **编码**：Settings → Editor → File Encodings 全部设为 UTF-8（项目已含 `.idea/encodings.xml`）；
4. **Maven**：Settings → Build Tools → Maven，Maven home 选 IDEA 自带（Bundled）或本机 Maven，然后 Reload All Maven Projects，让 `cmudict.dict` 进入 resources；
5. 若控制台中文日志乱码，确认 `application.properties` 中的 `logging.charset.console=UTF-8` 生效，并把 IDEA 的 Console 编码设为 UTF-8。

---

## 7. 已知局限

1. **词性标注是规则方法**，对歌词中的省略句、倒装句会误判；异读词选择只覆盖 12 个高频词，`read` 的“过去式无时间状语”场景仍可能选现在式。
2. **OOV 规则回退是近似读音**，人名、拟声词的重音位置不保证正确；结果已用 `OOV` 显式标注，不隐藏缺陷。
3. **CMU 词典为美式发音**，与歌手实际演唱（连读、弱读、口音）存在差距；系统不做音频分析，这是选题边界。
4. **音标风格**：辅音 `r` 统一写作 `ɹ`，`ER` 写作 `ɚ/ɜːr`，单音节词不标重音；如课程展示需要 `r`，改 `ArpabetToIpa.CONSONANTS` 一处即可。
5. **SQLite 缓存使用单连接并加锁**，适合单机单用户课程演示；高并发场景需换连接池。
6. **翻译依赖百度接口**，密钥与额度需自行申请；未配置时系统仍可完整演示读音与切分。
7. 词典 3.6 MB 随源码提交，仓库体积会增大；若老师要求精简，可改为首次运行时下载或只保留高频子集（`CmuDictionary` 已支持传入自定义 `InputStream`）。

---

## 8. 给组员 D 的界面约定

- 读音：`Token.pronunciation` 对英语是 IPA 字符串，日语/韩语沿用各自插件输出；
- 标记：`Token.flags` 含 `缩写/多音/OOV/数字`，建议在词旁显示小徽标，`OOV` 用醒目颜色；
- 疑难词：`Token.difficult` 为 true 时高亮，英语目前覆盖 OOV 与异读词；
- 译文：`LyricLine.translation` 为空串时显示“译文暂缺”，并在结果区顶部展示 `SongDocument.warnings`；
- 下标：`Token.start/end` 可用于在原文中定位高亮，注意 `end` 不含。

---

## 9. 可继续扩展的点

- 用统计/神经词性标注器替换 `EnglishPosTagger`，异读词表可继续扩充；
- 增加“仅查词典”和“先规范化再查词典”的覆盖率统计工具，直接产出报告 5.3 节的对比数据；
- 翻译缓存增加过期策略与手动清理接口（当前按主键覆盖，不做 TTL）；
- 增加翻译结果的大模型润色开关（设计文档 4.6 节的可选增强，未进入主流程）。
