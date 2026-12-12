# 语伴AI · 多语种口语陪练（demo 版）

像打电话一样练口语：选语言 → 拨过去 → 她先开口，你说一句她接一句，聊完在「我的」里回看双方字幕和这一段对话的评分总结。

**技术栈**：Spring Boot 3.2 + Spring Data JPA + H2（可切 MySQL）+ Redis（可选，限流与最近消息缓存）+ Vue 3 + Vite。
语音用浏览器原生 Web Speech API（朗读 + 实时听写），不依赖第三方语音服务；聊天模型走 OpenAI 兼容接口，也可以不配 Key 用本地模拟。

## 这个 demo 到哪一步为止

「打电话」是**半双工**的：她说完 → 你听 → 你说 → 她答，一轮一轮往下走，说到一半想插话打断做不到（真打断要 WebRTC 流式 ASR + 流式 TTS）。语音靠浏览器自带的 Web Speech API，识别准不准、音色好不好听由浏览器和系统语音包决定，换台机器效果就变。
评分是**大模型估的 0~10 分**（语法 / 流利度 / 词汇），不是音素级发音评测：它能说这句话顺不顺、词用得地道不地道，但说不出你哪个音发错了。

## 一键启动

**提供一键启动脚本，简化项目部署流程。**

双击 `run-demo.bat`（项目根目录下唯一的一个 bat，就在 `pom.xml` 旁边）：

0. **先检查 8080 端口：如果还挂着一个旧 java 进程，直接杀掉**，避免"新 jar 打包了、页面还是老的"；
1. 检查 `target/speakmate-1.0.0.jar`，源码比 jar 新就自动用 Maven 重新打包；
2. 如果本机有 Redis 就检查并按需拉起，没有就跳过（应用自动降级）；
3. 启动 Spring Boot，轮询 8080 端口直到就绪，然后自动打开浏览器（URL 带随机 `?v=`，绕开缓存）。

**改了前端却还是旧界面？** 服务端已经做了缓存分层：`index.html` 返回 `Cache-Control: no-store, must-revalidate`，`/assets/**` 下带 hash 的文件走一年 immutable。所以正常情况刷新就看得到新版；如果浏览器标签是很早之前打开的，按 `Ctrl+F5` 硬刷新一次即可（旧标签里跑的还是已经被删掉的旧 js）。

命令行等价操作：

```bat
mvn -DskipTests package
java -jar target\speakmate-1.0.0.jar
:: 打开 http://localhost:8080
```

脚本顶部写死了 JDK 与 Maven 路径，换机器改这两行：

```bat
set "JAVA=C:\Program Files\Java\jdk-17\bin\java.exe"
set "MVN=D:\Program Files\JetBrains\IntelliJ IDEA 2022.3\plugins\maven\lib\maven3\bin\mvn.cmd"
```

## 为什么之前像人机，现在怎么改

- 之前默认 `llm.mode=mock`，回复是按"第几轮"随机抽一句固定模板，根本不看你说了什么，所以像客服机器人、也答非所问。
- 现在换成了 `service/MockBrain.java` 这个离线大脑：先把你这句话切成词、判断话题（时间 / 地点 / 人物 / 食物 / 感受 / 工作 / 频率）、判断是不是问句，再挑一个你自己说过的词原样引回去追问。
  实测：`今日は友達とラーメンを食べた。` → `「友達」と一緒だったんだ。 その人とはよく会うの？`；`週末は何してるの？`（问句）→ `そっちは今日どう？`（反问回来）。
- 在线模式提示词是「同龄外国朋友」人设：短句、口语、先对你说的那句话做反应、再反问一句，不逐句纠错、不复述原句。
- 想真的像朋友，就在**设置页 → 回复引擎**里填接口地址、API Key、模型名，切到「在线大模型」，保存即生效（不用重启）。
  支持任何 OpenAI 兼容服务：智谱 `glm-4-flash`、DeepSeek `deepseek-chat`、硅基流动、通义百炼都可以。
- 配置存在 `data/llm-config.json`，优先于 `application.yml`；「测试连接」会发一句 ping，失败会直接告诉你 401 / 404 还是超时。
- 在线调用失败会自动回落到 MockBrain（日志里 `log.warn`），不会白屏也不会没反应。

## 支持的语言

| 代码 | 语言 | 教练 | 语音标签 |
| --- | --- | --- | --- |
| en | 英语 | Emma | en-US |
| ja | 日语 | アキ | ja-JP |
| ko | 韩语 | 민지 | ko-KR |
| fr | 法语 | Camille | fr-FR |
| de | 德语 | Lukas | de-DE |
| es | 西班牙语 | Lucía | es-ES |
| zh | 中文 | 小雨 | zh-CN |

语种由后端 `domain/Language.java` 一个枚举统一下发（`GET /api/languages`），前端不硬编码。
加语言只需在枚举里加一行 + 补开场白，页面自动出现新卡片。

## 页面（6 个，版式各不相同）

| 页面 | 版式 | 干什么 |
| --- | --- | --- |
| 首页 | 左右分栏（窄屏上下堆叠）：语言网格 + 场景卡 + 右侧 sticky「准备拨通」卡 | 选语言、选场景（闲聊 / 面试 / 旅行 / 约饭），底部「接着上次聊」 |
| 陪练（通话页） | 墨绿渐变电话界面 | 大头像 + 呼吸光圈 + 状态文字，开始通话后自动「她说 → 你听 → 你说 → 她答」循环；可静音、可切打字（按钮都带文字标签） |
| 我的 | 白底资料卡 + 数据格 + 语言分布条 + 历史卡（右侧分数环） | 昵称、总对话数 / 轮数 / 分钟 / 平均分，历史对话列表点进详情 |
| 对话详情 | 浅色气泡流（她左白、我右浅绿）+ 顶部工具条 + 译文条 + 评分卡 | 评分环与三维进度、双方字幕、逐句朗读 / 连播、**把整段字幕翻译成指定语言** |
| 数据 | 仪表盘 | 会话数 / 轮数 / 平均分 / 语种分布 / 各会话平均分柱状图 |
| 设置 | 表单行（窄屏自动上下排） | 用户名、默认语言与场景、语速、自动朗读、回复引擎（Key/模型）、清空数据 |

页面切换用「一个响应式 view 变量 + `<component :is>`」，不引 vue-router：刷新后落在首页也不会 404。
视觉走一套墨绿 / 薄荷绿设计 token（`src/style.css` 里的 `--brand` 等），导航品牌区是 `components/LogoMark.vue` 画的 SVG（渐变声波气泡），不再用紫色「语」字块。

## 通话是怎么跑起来的

```
点开始通话
  → POST /api/sessions 建会话，拿到开场白
  → speechSynthesis 朗读开场白（等待 onend）
  → SpeechRecognition 开麦（interimResults=true，边说边出字）
  → 识别到最终文本 → POST /api/sessions/{id}/messages
  → 拿到 reply + 三项评分 → 朗读
  → 回到开麦，循环，直到点挂断
```

- 挂断只是停止循环，会话已经落库，去「我的」能看到整段字幕。
- 说话中途静音 / 切打字，都会安全中断识别器，不会出现两边同时说话。
- 没麦克风权限或浏览器不支持识别时，自动切到打字模式，功能不断。

## 聊天记录与字幕

- 每条消息（用户与 AI）写进 `chat_message`，评分写进 `score_record`，会话在 `chat_session`。
- 「我的」→ 点一条对话 → `GET /api/sessions/{id}/detail` 一次拿全：元信息 + 双方字幕 + 逐轮评分 + 总结。
- 字幕里用户那句标「第 N 轮」并挂上分数，她回的那句下面有那句中文点评，两边对得上号。
- 数据库是文件模式 `data/speakmate.mv.db`，重启不丢；会话按 `userName` 归属。

> 旧库（2026-12 之前，没有 `lang` 列）启动会报 `Column "lang" not found`。
> 处理：删掉或改名 `data/speakmate.mv.db`，重启自动建新表。

## 字幕翻译（自选目标语言）

详情页译文条：`显示译文` 开关 + `翻译成` 下拉（中文 / 英语 / 日语 / 韩语 / 法语 / 德语 / 西班牙语）+ `翻译这段` 按钮。开关和目标语言记在 localStorage（`yuBanAI.showTrans`、`yuBanAI.transTarget`），下次进来还是这个选择；直接点「翻译这段」会自动把开关打开。

- 后端 `POST /api/translate`：`{texts:[...], target:"zh", source:"ja", coachName:"アキ"}`，返回等长数组 `{target, targetName, translations[], engine:"api|offline", note}`。
- **在线模式**：走大模型整段翻译，7 种目标语言都能用。
- **本地模拟（没填 Key）**：走 `service/OfflineTranslator.java`，整句表 + 句式表 + 词表 + 分句兜底，只能翻成**中文**，翻不出的那一句返回 `null`，前端显示斜体灰字提示，其余照常显示。目标语言不是中文时会返回空数组 + `note` 提示去设置里填 Key。
- 实测（离线）：日语 7 句里 6 句给出可读中文，`そっちは今日どう？` → `你那边今天怎么样？`、`「気づいた」って、いいね。` → `「注意到了」啊，不错。`

## 接口

| 方法 | 路径 | 作用 |
| --- | --- | --- |
| GET | `/api/health` | 应用 / Redis / 模型模式（mock 或 api） |
| GET | `/api/languages` | 语种清单（code、中文名、母语名、教练名、TTS/ASR 标签） |
| POST | `/api/sessions` | 建会话：`{userName, lang, scene}`，返回开场白 |
| GET | `/api/sessions?userName=` | 会话列表（含轮数、分钟、平均分、最后一句） |
| GET | `/api/sessions/{id}` | 会话元信息 |
| GET | `/api/sessions/{id}/detail` | 元信息 + 消息 + 评分 + 总结（详情页一次拿全） |
| GET | `/api/sessions/{id}/summary` | 单段对话评分总结（均分/最好/最低/短板建议） |
| DELETE | `/api/sessions/{id}` | 删除会话连同消息与评分 |
| POST | `/api/sessions/{id}/messages` | 发一句话，返回 `reply + 三项评分 + 总分 + 点评` |
| POST | `/api/translate` | 整段字幕翻译：`{texts, target, source, coachName}`，返回等长译文数组 + `engine`（api / offline）|
| GET | `/api/sessions/{id}/messages` | 整段对话（字幕数据源） |
| GET | `/api/sessions/{id}/scores` | 每轮评分 |
| GET | `/api/profile?userName=` | 我的页汇总（对话数、轮数、分钟、均分、语言分布） |
| GET | `/api/settings/llm` | 当前模型配置（Key 脱敏，只回尾号） |
| POST | `/api/settings/llm` | 改 `{mode, baseUrl, apiKey, model}`，立即生效并写盘 |
| POST | `/api/settings/llm/test` | 发 ping 验证 Key / 地址 / 模型名 |

## 目录

```
Vue_Spring_SpeakMate\
  run-demo.bat                一键：构建（按需）+ Redis + 启动 + 开浏览器
  pom.xml                     单模块 Maven 工程（JDK 17）
  src\main\java\com\speakmate\
    controller\ChatController.java        REST 入口（含设置、详情、翻译）
    service\ChatService.java              提示词、会话、对话、总结、个人汇总
    service\LlmClient.java                模型调用（在线 / 本地模拟回落 + 翻译 + 测试连接）
    service\MockBrain.java                离线对话大脑：切词 / 判话题 / 引用式追问 / 打分 / 点评
    service\OfflineTranslator.java        离线翻译：整句表 + 句式表 + 词表 + 分词兜底
    service\TranslateService.java         翻译调度：在线优先，失败回落离线
    service\LlmSettingsService.java       运行时模型配置（data/llm-config.json）
    service\RedisService.java             限流 + 最近消息缓存（挂了自动降级）
    domain\ dto\ repo\ config\
  src\main\resources\
    application.yml / application-mysql.yml
    static\                    前端打包产物（Vue 编译后塞进 jar）
  frontend-demo\               Vue 3 源码
    src\App.vue                外壳：导航 + 手机底栏 + 动态页面
    src\style.css              设计 token（墨绿 / 薄荷绿）与通用类
    src\components\LogoMark.vue  SVG 品牌图标
    src\views\                 Home / Chat（通话）/ Mine / Transcript / Stats / Settings
    src\api.js store.js speech.js
  data\speakmate.mv.db         H2 数据库（运行后生成）
  data\llm-config.json         模型 Key 与地址（设置页保存后生成）
```

前端改完要重新构建并同步进后端静态目录：

```bat
cd frontend-demo
npm install
npm run build
xcopy /E /Y dist\* ..\src\main\resources\static\
```

## 已验证

- `mvn -DskipTests package` 打包成功，`java -jar` 启动，`/api/health` 返回 `UP`、`llm: mock`
- 日语会话：开场白「もしもし、アキだよ…」，三轮回复都是日文，且都能对上用户刚说的话（引用式追问）
- 英语会话：`I went to a cafe near the station yesterday.` → `station, right? What's that place like?`
- `/api/sessions/{id}/detail` 返回 7 条消息、3 轮评分、总结（均分 6、短板流利度、建议文案）
- `/api/translate` 离线模式实测：日语 7 句返回 6 句可读中文 + 1 句 `null`，`engine: offline`
- `/api/profile` 返回会话数、轮数、分钟、平均分、语言分布
- 设置页切 `api` 模式后 `/api/settings/llm/test` 对假 Key 返回 `401 Authorization Required`，说明真的在对外请求
- 前端 `npm run build` 成功（105.5 kB JS / 30.2 kB CSS），首页 / 通话 / 我的 / 详情 / 数据 / 设置六页可切换；详情页开关 → 译文 → 切目标语言 → 失败提示整条链路在浏览器里点过

## 已知限制

- 语音识别只有 Chrome / Edge 支持，且必须 `localhost` 或 https；其他浏览器自动落打字模式。
- 朗读音色取系统语音库，没装对应语言包会读成默认音色（Windows：设置 → 时间和语言 → 语音）。
- 本地模拟模式（mock）已经会"听你说什么"，但话题判断是关键词规则，聊很深或在长句里绕弯子还是会露馅；要真自然必须填 Key 用真模型。
- 离线翻译只支持中文，且是逐词近似（语序不保证）；要翻成英语 / 日语等其他目标语言必须填 Key。
- 通话是「一轮一轮」的半双工，不支持打断（真打断需要 WebRTC 流式 ASR + 流式 TTS）。
- 评分是模型估计，不是音素级发音评测。