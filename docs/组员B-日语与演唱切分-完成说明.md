# 组员 B 工作说明：日语模块与演唱单元切分

> 对应分工表（表 8）：**组员 B｜韩语与切分**，因组内调整语言分工，本人实际承担 **日语模块 + 演唱单元切分算法**
>
> 代码位置：`org.example.lyric.japanese`、`org.example.lyric.core.SingUnitSplitter`
>
> 文档版本：V1.0（2026-12）

---

## 1. 完成范围

| 分工要求 | 实现 | 对应功能需求 |
| --- | --- | --- |
| 日语分词与词性 | `JapaneseLanguageProcessor`：Kuromoji（IPADic）最短路径分词，输出词性大类 | FR2、FR3 |
| 日语读音（振假名） | 同上：ReadingAttribute 取片假名读音，按 0x60 偏移转平假名 | FR4 |
| 日语罗马字 | `JapaneseRomajiConverter`：赫本式映射 + 助词、拗音、促音、拨音、长音五类规则 | FR4 |
| 片假名处理 | `JapaneseKanaConverter`：片假名↔平假名、汉字/假名判定 | FR4 |
| 演唱单元切分 | `SingUnitSplitter`：标点粗切 → 音节阈值 → 助词后优先切 → 碎片合并，三语共用 | FR5 |
| 日语演唱单元 | `SingUnitSplitter.forJapanese`：12 至 16 个音拍，优先在 は、が、の、を 后换气 | FR5 |
| 疑难词标记 | 含汉字实词、片假名外来语、读音缺失词 | FR8 |
| 单元测试 | 日语 5 个测试类 + 切分器 1 个测试类，共 52 个用例 | — |

日语插件已注册为 Spring Bean（`@Component`，语种代码 `ja`），`LanguageDetector` 判定为 `ja` 时自动路由，未改动任何公共接口、数据模型与 `PipelineOrchestrator`。

---

## 2. 代码结构

```
src/main/java/org/example/lyric/
├── japanese/
│   ├── JapaneseLanguageProcessor.java   日语插件入口（实现 LanguageProcessor）
│   ├── JapaneseKanaConverter.java       片假名↔平假名、汉字/假名/外来语判定
│   ├── JapaneseRomajiConverter.java     平假名→赫本式罗马字，五类特殊规则
│   └── JapaneseMoraCounter.java         音拍计数（拗音合拍、促音拨音长音各一拍）
└── core/
    └── SingUnitSplitter.java            通用演唱单元切分器（三语共用）

src/main/resources/
└── samples/japanese-sample.txt          日语演示样例歌词
```

`pom.xml` 新增依赖：`org.apache.lucene:lucene-analysis-kuromoji:9.9.2`（自带 IPADic 词典，无需另外下载）。

---

## 3. 日语处理流水线

### 3.1 分词与词性

`JapaneseTokenizer` 以 `Mode.NORMAL` 运行，`discardPunctuation=false` 保留标点。
逐个形态素读取四个属性：

| 属性 | 用途 |
| --- | --- |
| `CharTermAttribute` | 表层文字，写入 `Token.text` |
| `PartOfSpeechAttribute` | 层次化词性，取第一级（`名詞-固有名詞-…` → `名詞`） |
| `ReadingAttribute.getReading()` | 振假名（片假名），如 桜→サクラ |
| `ReadingAttribute.getPronunciation()` | 实际读音（片假名），如 は→ワ |

`OffsetAttribute` 的起止下标写入 `Token.start/end`，供界面在原文中高亮。

词性统一输出第一级大类（名詞、動詞、形容詞、助詞、助動詞、副詞、接続詞、感動詞、接頭辞、記号），比原始词典标注更适合作品展示。

### 3.2 振假名：片假名转平假名

片假名与平假名在 Unicode 中同段排列，偏移固定 0x60，逐字符平移即可：

```
サクラ → さくら      コーヒー → こーひー（长音符 U+30FC 不在区间内，原样保留）
ヴァイオリン → ゔぁいおりん
```

选用 **Reading**（词典读音）而不是 **Pronunciation**（口语发音）作为振假名，是为了和学习者查到的词典标注一致：遠く 显示「とおく」而不是口语化的「とーく」。

### 3.3 罗马字：赫本式与五类规则

| 规则 | 处理 | 示例 |
| --- | --- | --- |
| 助词特殊读音 | 依据词性判断，は→wa、へ→e、を→o | これは → kore wa |
| 拗音 | 两字符整体匹配，先于单字符 | きょう→kyou、しゃしん→shashin |
| 促音 | っ 不单独成音，双写后一音节辅音 | ずっと→zutto、がっこう→gakkou |
| 拨音 | ん 一般 n，后接 b/p/m 写 m，后接元音或 y 写 n' | しんぶん→shimbun、しんよう→shin'you |
| 长音 | 假名逐字转写（おう→ou、えい→ei）；片假名「ー」重复前一元音 | とうきょう→toukyou、コーヒー→koohii |

助词读音只在该词词性为「助詞」且表层文字恰为 は/へ/を 时生效，名词「葉（は）」仍读 ha，避免误伤。

### 3.4 Kuromoji 分词缺陷修复

Kuromoji 会把「まっちゃ」切成「まっ」+「ちゃ」，逐词注音就得到 ma + cha，促音丢失。
插件在组装 Token 前做一次合并：**以 っ 结尾的两字以内短词，与后一个非标点词合并**，合并后词性取后一个词。修复后「まっちゃ」→「まっちゃ matcha」，与韩语插件处理 하+아→해 的做法一致。

### 3.5 疑难词标记

| 标记 | 含义 | 判定 |
| --- | --- | --- |
| `汉字` | 含汉字的词 | 表层文字含 CJK 统一表意文字，直接标疑难 |
| `外来语` | 片假名外来语 | 含片假名且长度 ≥ 2，标疑难 |
| `特殊读音` | 词典读音与实际发音不同 | Reading ≠ Pronunciation（は→ワ、遠く→トーク） |
| `读音缺失` | 词典未给读音 | Reading 与 Pronunciation 均为空，标疑难并用表层文字推测 |
| `标点` | 标点符号 | 词性「記号」或无假名无汉字 |

`Token.difficult` 为 true 的词会自动进入 `SongDocument.vocabulary`，即界面的生词表。

示例：`桜の花びらが風に舞う` 的生词表为 桜、花びら、風、舞う，助词「の」不进入。

---

## 4. 演唱单元切分（组员 B 的核心算法）

### 4.1 五条规则

`SingUnitSplitter` 按设计文档 4.5 节依序执行：

1. **标点粗切**：按 `, . ? ! … ; : —` 与中文/日文标点 `、。，！？；：` 切开，标点跟随前一片段，行首标点并入后一片段；
2. **音节阈值**：片段不超过上限则整体成一个单元；
3. **助词后优先切**：过长时累计到音节下限后，优先在助词/介词/连词之后换气；
4. **碎片合并**：尾部单元少于 4 个音节时与前一片段合并，避免产生换不过气的碎片；
5. **保留对应关系**：每个 `SingUnit` 保存自己的 `tokens`，界面可据此高亮与对齐。

### 4.2 三语共用一套算法

阈值、优先切分词表、音节计数方式、标点判定都由构造参数注入，语言差异只体现在配置：

| 语言 | 音节单位 | 下限 | 上限 | 优先切分词 |
| --- | --- | --- | --- | --- |
| 日语 | 音拍（假名） | 12 | 16 | は、が、の、を、に、で、と、も、へ、から、まで、ので、のに、けど |
| 韩语 | 谚文音节 | 10 | 14 | 의、에、에서、에게、으로、로、와、과、은、는、이、가、을、를、도、만 |
| 英语 | IPA 音节 | 8 | 12 | and、but、the、of、in、to、my、your… |

对应三个静态工厂：`SingUnitSplitter.forJapanese(...)`、`forKorean(...)`、`forEnglish(...)`。
日语插件已接入 `forJapanese`；英语现有实现与 `forEnglish` 规则一致；韩语插件仍是早期的 4 音节版本，迁移方式见第 8 节。

### 4.3 音拍计数

`JapaneseMoraCounter` 按日语习惯计数，而不是按字符数：

| 例 | 计数 | 说明 |
| --- | --- | --- |
| きょう | 2 | 拗音 きゃ/しゅ/ちょ 的小写假名不单独成拍 |
| ずっと | 3 | 促音 っ 独占一拍 |
| しんぶん | 4 | 拨音 ん 独占一拍 |
| コーヒー | 4 | 长音符 ー 独占一拍 |

`しんぶん` 按字符数会被算成 5 拍，按音拍计数才是正确的 4 拍，这正是日语切分必须单独实现计数器原因。

### 4.4 伪代码

```
split(tokens):
    units = []
    for segment in splitByPunctuation(tokens):      # 规则 1
        emitSegment(segment, units)
    renumber(units)
    return units

emitSegment(segment, units):
    local = []
    if syllables(segment) <= max:                   # 规则 2
        local.add(unit(segment))
    else:
        while start < len(segment):
            剩余 <= max → 取剩余，结束
            cut = 找助词后的位置(优先) 或 累计到下限的位置
            无可用切点 → 整段成单元，结束
            local.add(segment[start..cut)); start = cut
    mergeTrailingFragment(local)                    # 规则 4
    units.addAll(local)
```

---

## 5. 对公共模型的增量修改

无。`Token.start/end/flags`、`SongDocument.warnings` 均为组员 C 已合入的向后兼容字段，本次直接复用：

- `Token.start/end`：日语起止下标；
- `Token.flags`：`汉字 / 外来语 / 特殊读音 / 读音缺失 / 标点`；
- `Token.pronunciation`：`「振假名 romaji」` 格式，如 `さくら sakura`。

---

## 6. 构建、运行与验证

### 6.1 命令

```bash
mvn -o clean test        # 离线跑全部测试（Kuromoji 词典随依赖打包）
mvn spring-boot:run      # 启动服务（默认 8080）
```

本机验证环境：JDK 17（`D:\jdk\jdk-17.0.0.1`）+ IDEA 自带 Maven 3.9。

### 6.2 测试结果

`mvn -o test`：**127 个用例全部通过**（原有 75 个 + 本次新增 52 个）。

| 测试类 | 用例数 | 覆盖点 |
| --- | --- | --- |
| `SingUnitSplitterTest` | 10 | 阈值切分、助词后优先切、碎片合并、标点粗切、三语配置、空格拼接、非法阈值 |
| `JapaneseKanaConverterTest` | 6 | 片假名↔平假名、长音符保留、ヴ、汉字/假名判定 |
| `JapaneseMoraCounterTest` | 6 | 拗音合拍、促音拨音长音各一拍、标点不计 |
| `JapaneseRomajiConverterTest` | 12 | 清音浊音、拗音、促音（含 matcha/kesshin）、拨音（shimbun/n'）、长音、助词 |
| `JapaneseLanguageProcessorTest` | 13 | 分词、词性、助词读音、疑难词、外来语、促音合并、标点、起止下标、单元覆盖全行、长行切分、空输入 |
| `JapanesePipelineTest` | 3 | 自动语种识别、疑难词汇总、手动指定语种 |
| `JapaneseSpringWiringTest` | 2 | Spring 自动注册，ja/ko/en 三插件共存 |

### 6.3 接口调用示例

```bash
curl -X POST "http://localhost:8080/api/lyrics/process" \
  --data-urlencode "language=ja" \
  --data-urlencode "lyrics=桜の花びらが風に舞う"
```

返回片段（实测）：

```json
{
  "languageCode": "ja",
  "lines": [{
    "originalText": "桜の花びらが風に舞う",
    "tokens": [
      {"text":"桜","partOfSpeech":"名詞","pronunciation":"さくら sakura","difficult":true,"start":0,"end":1,"flags":["汉字"]},
      {"text":"の","partOfSpeech":"助詞","pronunciation":"の no","difficult":false,"start":1,"end":2,"flags":[]}
    ],
    "singUnits": [{"unitNumber":1,"text":"桜の花びらが風に舞う","syllableCount":14}]
  }],
  "vocabulary": ["桜","花びら","風","舞う"]
}
```

---

## 7. 已知局限

1. **读音依赖 IPADic**：人名、造词、诗歌化特殊读法仍给常规读音（如「明日」读 ashita 而非 asu），与歌手实际演唱存在差距，已在报告中作为实例分析对象。
2. **罗马字是表记转写**：不做连读、元音无声化、语调处理；长音默认保留 ou/ei，若要 ō/ē 只需改 `JapaneseRomajiConverter` 一处。
3. **促音合并是启发式**：仅合并「以 っ 结尾的两字以内短词」，覆盖まっちゃ、けっこう类切分错误，极端分词错误仍可能残留。
4. **词性只取第一级**：名詞下的固有名詞、非自立等细分未输出，界面若需要可扩展 `normalizePartOfSpeech`。
5. **Kuromoji 为单例加锁复用**：流水线单线程顺序执行，够用；若后续并发处理多首歌需改为 ThreadLocal 或对象池。
6. **切分是规则方法**：以音拍数与助词位置为依据，不识别乐句重音与旋律，属于选题边界。

---

## 8. 给组员 A（韩语）与组员 D（界面）的约定

### 8.1 韩语切分迁移（一行改动）

韩语插件目前 `splitIntoSingUnits` 是「累计不超过 4 音节就切」的早期版本，与设计文档 10 至 14 音节不符。若要统一，把 `KoreanLanguageProcessor` 的切分方法替换为：

```java
private final SingUnitSplitter splitter = SingUnitSplitter.forKorean(
        token -> token.getText().replaceAll("[^가-힣]", "").length(),
        token -> "記号".equals(token.getPartOfSpeech()) || token.getPronunciation().isEmpty());

@Override
public List<SingUnit> splitIntoSingUnits(List<Token> tokens) {
    return splitter.split(tokens);
}
```

改动只发生在韩语插件内部，不涉及公共接口与编排层；建议由 A 本人提交，避免两人同时修改同一文件。

### 8.2 界面渲染

- **读音**：`Token.pronunciation` 为 `「振假名 romaji」`，按第一个空格拆两行显示；空串表示标点，不显示读音区。
- **标记**：`flags` 含 `汉字 / 外来语 / 特殊读音 / 读音缺失 / 标点`，建议用小徽标显示，`特殊情况` 中的助词读音可加提示「は 在此读 wa」。
- **疑难词**：`Token.difficult` 为 true 时高亮，`SongDocument.vocabulary` 直接作为生词表。
- **单元**：`SingUnit.syllableCount` 为音拍数，可用于标注换气位置；`SingUnit.tokens` 可回查原文下标。
- **下标**：`start/end` 为 UTF-16 下标，`end` 不含，正好对应 `substring(start, end)`。

---

## 9. 可继续扩展的点

- 接入用户词典（`UserDictionary`），把歌名、人名、偶像名的特殊读音录入，解决固有名词读音偏差；
- 为日语增加「送假名」提示（漢字 + 振假名对齐显示），比整词注音更适合逐字跟唱；
- 把切分阈值做成配置项（`application.properties`），报告中「关闭切分只按标点断句」的消融实验可直接切换；
- 对比实验：统计加入助词后优先切与不加时的可唱性评分差异，产出报告 5.x 节数据。