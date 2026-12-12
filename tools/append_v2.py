# -*- coding: utf-8 -*-
"""在既有施工手册末尾追加 v2 改造章节（保留原内容）。"""
import docx
from docx.shared import Pt, RGBColor
from docx.enum.text import WD_BREAK
from docx.oxml.ns import qn

DOC = r"D:\CSDN\github_project\01-语伴AI口语陪练-施工手册.docx"
d = docx.Document(DOC)

BRAND = RGBColor(0x0B, 0x7A, 0x5C)


def title(text):
    p = d.add_paragraph()
    p.add_run().add_break(WD_BREAK.PAGE)
    r = p.add_run(text)
    r.font.size = Pt(20)
    r.font.bold = True
    r.font.color.rgb = BRAND
    r.font.name = "微软雅黑"
    r._element.rPr.rFonts.set(qn("w:eastAsia"), "微软雅黑")
    return p


def h2(text):
    p = d.add_paragraph()
    r = p.add_run(text)
    r.font.size = Pt(14)
    r.font.bold = True
    r.font.color.rgb = BRAND
    r.font.name = "微软雅黑"
    r._element.rPr.rFonts.set(qn("w:eastAsia"), "微软雅黑")
    p.paragraph_format.space_before = Pt(14)
    return p


def para(text, bold=False):
    p = d.add_paragraph()
    r = p.add_run(text)
    r.font.size = Pt(10.5)
    r.font.bold = bold
    r.font.name = "微软雅黑"
    r._element.rPr.rFonts.set(qn("w:eastAsia"), "微软雅黑")
    p.paragraph_format.space_after = Pt(4)
    return p


def bullets(items):
    for it in items:
        p = d.add_paragraph(style="List Bullet")
        r = p.add_run(it)
        r.font.size = Pt(10.5)
        r.font.name = "微软雅黑"
        r._element.rPr.rFonts.set(qn("w:eastAsia"), "微软雅黑")


def code(text):
    p = d.add_paragraph()
    r = p.add_run(text)
    r.font.name = "Consolas"
    r.font.size = Pt(9)
    r._element.rPr.rFonts.set(qn("w:eastAsia"), "Consolas")
    p.paragraph_format.left_indent = Pt(18)
    p.paragraph_format.space_after = Pt(6)
    return p


title("第七章  v2 改造：像朋友一样说话、字幕可翻译、界面重做")

para("这一章对应 2026-12-09 的四项改造要求，说明改了什么、为什么这么改、怎么验证。前六章描述的工程结构、跑批命令、数据库表仍然有效。")

h2("7.1  四项要求与落地位置")
bullets([
    "《字幕能翻成我选的语言》：详情页新增译文条，后端新增 POST /api/translate，前端 api.js 加 translate()。",
    "《对方根本没听我说什么》：默认 mock 模式原来是按轮次随机抽模板句，现在换成 MockBrain（切词 + 判话题 + 引用你原话追问）。",
    "《紫色语字头像太丑》：导航品牌区改成 SVG 图标 LogoMark.vue（渐变声波气泡）。",
    "《所有页面排版不好看》：style.css 整套设计 token 重写，首页 / 我的 / 详情 / 通话 / 设置逐页改版式。",
])

h2("7.2  为什么之前像人机：根因不是 API 上限")
para("截图里跑的是 mock 模式（data/llm-config.json 里 mode=mock，没有任何 Key）。旧实现在 mock 下用「第几轮 + hash」挑固定反应句和追问句，完全不读用户内容，所以三轮都是 6 分、点评都是同一句、追问也和你的回答无关。这是离线兜底的实现问题，不是在线大模型做不到。")
para("改造后 mock 也会「听」：")

code("""输入：今日は友達とラーメンを食べた。
切词：友達 / ラーメン / 食べた        话题：PERSON
锚点：友達（命中词表）
输出：「友達」と一緒だったんだ。 その人とはよく会うの？

输入：週末は何してるの？（判为问句）
输出：そっちは今日どう？""")

para("MockBrain 的四步：")
bullets([
    "切词：中日文按连续汉字段切（正则 2 字以上），拉丁按单词切。",
    "判话题：感受 → 人物 → 地点 → 食物 → 工作 → 时间 → 频率（优先级从高到低取第一个命中）。",
    "判问句：出现 ? ？ か の？ 吗 呢，或英文 wh- 开头，就走「先回答再反问」分支。",
    "生成：一句反应 + 一句追问，追问把你刚说的词原样嵌进去；七种语言各一套模板，中日英细化到 8 个话题。",
])
para("要真正像朋友，仍然是在设置页填 Key 切「在线大模型」。在线失败会自动回落 MockBrain 并在日志里 warn，不会没反应。", bold=True)

h2("7.3  字幕翻译：接口与目标语言")
para("接口：POST /api/translate", bold=True)
code("""请求：{"texts":["もしもし、アキだよ。","気づいた。"],"target":"zh","source":"ja","coachName":"アキ"}
响应：{"target":"zh","targetName":"中文","engine":"offline",
      "translations":["喂，我是アキ。","注意到了"],"note":"离线近似译文…"}""")
bullets([
    "在线模式：整段一次发过去，模型返回等长 JSON 数组；条数不符直接抛错，不会错位。七种目标语言都能用。",
    "离线模式：OfflineTranslator 用整句表（先整段匹配，避免开场白被逗号切开漏掉）+ 句式表（正则带 {kw} 占位）+ 词表最长匹配扫描，最后按未命中字符占比 > 0.55 判为翻不出，返回 null 而不是硬翻。",
    "离线只支持翻成中文；选其他目标语言会返回空数组 + note，引导去设置里填 Key。",
    "前端：开关显示译文、下拉选目标语言（存 localStorage），点「翻译这段」会自动把开关打开；单句翻不出显示斜体灰字提示。",
])

h2("7.4  界面规范")
para("统一 token（src/style.css）：", bold=True)
code("""--brand:#0e9f78   --brand-2:#14b8a6   --brand-deep:#0b7a5c   --brand-soft:#e6f7f0
--ink:#0c1f1a     --bg:#f4f7f5        --line:#e3ece8        --radius:18px""")
bullets([
    "导航：浅灰底分段胶囊，选中项白底浮起右侧带状态胶囊（本地模拟 / 在线模型，可点进设置）；窄屏自动切成底部固定 tabbar。",
    "首页：左侧语言网格（国旗 + 中文名 + 母语名 + 和谁聊）+ 2×2 场景卡；右侧 sticky「准备拨通」卡；底部「接着上次聊」。",
    "我的：白底资料卡 + 四格数据 + 语言分布条 + 历史卡（右侧 conic-gradient 分数环）。",
    "详情：浅色气泡流（她左白、我右浅绿），顶部工具条（返回 / 双方字幕 / 连播），下面是评分环 + 三维进度 + 短板建议。",
    "通话：墨绿渐变背景、青绿头像与呼吸光圈，控制键带文字标签（麦克风 / 结束通话 / 打字模式）。",
    "设置：表单行，窄屏自动上下排，避免说明文字被右侧控件挤成两行。",
])
para("品牌图标 LogoMark.vue：圆角方块渐变 + 白色气泡 + 三条声波竖条，尺寸与配色走 props，实例内用随机渐变 id 防止冲突。")

h2("7.5  自测清单（本轮实跑）")
bullets([
    "npm run build 通过（105.5 kB JS / 30.2 kB CSS），产物拷进 static 后 mvn package 通过，jar 启动 /api/health 返回 UP、llm: mock。",
    "日语会话：気づいた。→「気づいた」って、いいね。 もう少し聞かせて？；今日は友達とラーメンを食べた。→「友達」と一緒だったんだ。 その人とはよく会うの？",
    "英语会话：I went to a cafe near the station yesterday. → station, right? What's that place like?",
    "详情页：开关变绿显示「隐藏译文」，7 条消息出 6 条译文，切目标语言与提示文案均正常。",
    "我的页：3 段对话、7 轮、均分 7、历史卡右侧分数环颜色按分档变化。",
])

h2("7.6  仍未适配 / 后续可做")
bullets([
    "离线翻译只有中文，翻成英语等需要 Key（智谱 glm-4-flash 有免费额度，填上就是 7 语互译）。",
    "离线大脑是关键词规则，长句里绕弯子会露馅；这是 mock 的定位（能演示、能离线跑），不是替代真模型。",
    "通话仍是半双工一轮一轮，真打断需要流式 ASR + 流式 TTS。",
])

d.save(DOC)
print("saved, paragraphs =", len(d.paragraphs))