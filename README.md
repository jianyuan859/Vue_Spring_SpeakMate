# 语伴AI · 多语种 AI 口语陪练

像打电话一样练口语：选语言 → 拨过去 → AI 先开口，你说一句它接一句，挂断后在「我的」里回看双方字幕与这一段的评分总结。

后端 Spring Boot 3 + Spring Data JPA + H2（可切 MySQL），前端 Vue 3 + Vite，语音走浏览器原生 Web Speech API，对话走任意 OpenAI 兼容接口；不配 Key 时自动使用内置的离线对话引擎，开箱即跑。个人练手项目，用于作品展示，非生产级代码。

## 在线演示

https://vue-spring-speakmate-d9a35b5e685-1559218405.ap-shanghai.app.tcloudbase.com

部署在腾讯云 CloudBase 云托管体验版：前端 `dist` 打包进 jar 的 `static` 目录，一个域名同时提供页面与 `/api` 接口。体验版到期（2027-06-13）后链接失效，届时按文末部署说明重建即可。

## 功能

| 模块 | 说明 |
| --- | --- |
| 语言与场景 | 7 种语言 × 4 个场景（闲聊 / 面试 / 旅行 / 约饭），语种由后端枚举统一下发 |
| 通话式对话 | AI 先开口，说完自动开麦，循环「她说 → 你听 → 你说 → 她答」；支持静音、切打字 |
| 逐轮评分 | 每句话返回语法 / 流利度 / 词汇三项 0~10 分、总分与一句中文点评 |
| 字幕回看 | 双方字幕、逐句朗读与连播、轮次对应评分，会话全部落库 |
| 字幕翻译 | 把整段对话翻译成 7 种目标语言，在线走大模型、离线走内置词典 |
| 数据统计 | 会话数、轮数、分钟、平均分、语种分布、各会话均分柱状图 |
| 模型切换 | 设置页填写地址 / Key / 模型名即时生效，无需重启；失败自动回落离线引擎 |
| 降级兜底 | 无麦克风权限、浏览器不支持语音识别时自动切打字模式；Redis 不可用时旁路 |

## 技术栈

| 层 | 选型 |
| --- | --- |
| 后端 | Spring Boot 3.2、Spring Data JPA、Bean Validation |
| 数据库 | H2 文件模式（默认，免安装）、MySQL 8（`mysql` profile） |
| 缓存 | Redis（可选）：固定窗口限流 + 最近消息缓存 |
| 前端 | Vue 3、Vite，无 vue-router（响应式 view + `<component :is>`） |
| 语音 | 浏览器 `speechSynthesis`（朗读）、`SpeechRecognition`（实时听写） |
| 模型 | 任意 OpenAI 兼容 `/chat/completions` 服务 |

## 环境要求

- JDK 17
- Maven 3.6+
- Node 18+（仅前端构建时需要）
- Chrome 或 Edge（语音识别依赖 Web Speech API）
- Redis 6379（可选）

## 快速开始

### 一键启动

双击根目录的 `run-demo.bat`，脚本依次完成：

1. 清掉占用 8080 端口的旧 java 进程；
2. 源码比 jar 新时自动执行 Maven 打包；
3. 本机有 Redis 就检查并按需拉起，没有则跳过；
4. 启动 Spring Boot，轮询端口就绪后打开浏览器。

脚本顶部写死了 JDK 与 Maven 路径，换机器改这两行：

```bat
set "JAVA=C:\Program Files\Java\jdk-17\bin\java.exe"
set "MVN=D:\Program Files\JetBrains\IntelliJ IDEA 2022.3\plugins\maven\lib\maven3\bin\mvn.cmd"
```

### 命令行启动

```bat
mvn -DskipTests package
java -jar target\speakmate-1.0.0.jar
```

浏览器打开 http://localhost:8080 。

### 前端开发与构建

前端源码在 `frontend/`，构建产物需要同步进后端静态目录才会被打进 jar：

```bat
cd frontend
npm install
npm run build
xcopy /E /Y dist\* ..\src\main\resources\static\
```

## 配置说明

配置文件为 `src/main/resources/application.yml`，关键项如下。

### 对话模型

默认 `llm.mode: mock`，使用内置离线引擎，无需 Key。切在线模型有两种方式：

- 网页「设置 → 回复引擎」填写接口地址、API Key、模型名，保存即生效，配置写入 `data/llm-config.json`，优先于 `application.yml`；
- 直接改 `application.yml` 的 `llm.base-url` / `llm.api-key` / `llm.model`。

支持任何 OpenAI 兼容服务（如智谱 `glm-4-flash`、DeepSeek `deepseek-chat`、硅基流动、通义百炼）。设置页的「测试连接」会发一句 ping，失败时返回具体错误码。

### 数据库

默认 H2 文件模式，数据落在 `data/speakmate.mv.db`，重启不丢；`ddl-auto: update` 会按实体自动建表。

切 MySQL：

```bat
java -jar target\speakmate-1.0.0.jar --spring.profiles.active=mysql
```

先执行 `sql/schema-mysql.sql` 建表，并按 `application-mysql.yml` 填好连接信息。

### Redis

用于限流（每用户每分钟 60 次）和最近 20 条消息缓存。连接不上时自动降级：限流放行、缓存跳过，直接读数据库，主流程不受影响。超时设为 1.5s，避免 Redis 故障拖慢接口。

## 目录结构

```
Vue_Spring_SpeakMate\
  run-demo.bat                一键构建 + 启动 + 打开浏览器
  pom.xml                     单模块 Maven 工程（JDK 17）
  sql\schema-mysql.sql        MySQL 建表脚本
  src\main\java\com\speakmate\
    controller\               REST 入口与全局异常处理
    service\                  会话对话、提示词、模型调用、离线引擎、翻译、限流缓存
    domain\ dto\ repo\ config\ 实体、请求体、仓储、配置类
  src\main\resources\
    application.yml           主配置（H2）
    application-mysql.yml     MySQL profile
    static\                   前端构建产物（打进 jar）
  frontend\              Vue 3 源码
    src\App.vue               外壳：导航 + 手机底栏 + 动态页面
    src\views\                Home / Chat / Mine / Transcript / Stats / Settings
    src\api.js store.js speech.js
  data\                       H2 数据库与模型配置（运行后生成，已加入 .gitignore）
```

## 接口

| 方法 | 路径 | 作用 |
| --- | --- | --- |
| GET | `/api/health` | 应用、Redis、模型模式状态 |
| GET | `/api/languages` | 语种清单（代码、中文名、母语名、教练名、TTS/ASR 标签） |
| POST | `/api/sessions` | 建会话 `{userName, lang, scene}`，返回开场白 |
| GET | `/api/sessions?userName=` | 会话列表（轮数、分钟、平均分、最后一句） |
| GET | `/api/sessions/{id}` | 会话元信息 |
| GET | `/api/sessions/{id}/detail` | 元信息 + 消息 + 评分 + 总结 |
| GET | `/api/sessions/{id}/messages` | 整段对话 |
| GET | `/api/sessions/{id}/scores` | 逐轮评分 |
| GET | `/api/sessions/{id}/summary` | 评分总结（均分、最好/最低轮、短板建议） |
| POST | `/api/sessions/{id}/messages` | 发一句话，返回回复 + 三项评分 + 点评 |
| DELETE | `/api/sessions/{id}` | 删除会话连同消息与评分 |
| POST | `/api/translate` | 整段字幕翻译 `{texts, target, source, coachName}` |
| GET | `/api/profile?userName=` | 个人汇总（对话数、轮数、分钟、均分、语言分布） |
| GET | `/api/settings/llm` | 当前模型配置（Key 脱敏） |
| POST | `/api/settings/llm` | 修改模型配置，立即生效并写盘 |
| POST | `/api/settings/llm/test` | 发 ping 验证地址 / Key / 模型名 |

## 实现要点

- **通话循环**：`POST /api/sessions` 建会话拿开场白 → `speechSynthesis` 朗读 → `SpeechRecognition` 开麦 → 识别结果发 `POST /api/sessions/{id}/messages` → 朗读回复 → 重新开麦。每次通话分配一个 token，挂断后旧循环自动失效，不会出现两条线程同时占用麦克风。
- **降级策略**：在线模型调用失败记录 warn 并回落到离线引擎；Redis 任一操作失败即置不可用标记，后续请求直接跳过，不再付超时代价。
- **缓存分层**：`index.html` 返回 `Cache-Control: no-store`，`/assets` 下带 hash 的资源走一年 immutable，前端重新构建后刷新即可见新版。
- **语种单点维护**：语言差异集中在 `domain/Language.java` 枚举（代码、名称、朗读/听写标签、教练人设），加语言只需加一行并补开场白，前后端自动生效。
- **无路由**：页面切换用响应式 `view` 变量配动态组件，刷新后落在首页，不会 404。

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

## 已知限制

- 通话是半双工，一轮一轮进行，不支持中途打断；真打断需要 WebRTC 流式 ASR + 流式 TTS。
- 语音识别仅 Chrome / Edge 支持，且必须 `localhost` 或 https。
- 朗读音色取自系统语音库，缺对应语言包时会用默认音色。
- 评分是大模型估计的 0~10 分，不是音素级发音评测，无法指出具体哪个音发错。
- 离线引擎基于关键词规则，长句和深聊场景仍会露馅；离线翻译只支持翻成中文，且为逐词近似。
- 数据按 `userName` 归属，没有账号体系与鉴权，仅供本地演示。
- 若使用早于 `lang` 字段的旧库启动，会报 `Column "lang" not found`，删除 `data/speakmate.mv.db` 后重启即可重新建表。
