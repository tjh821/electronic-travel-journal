package com.traveljournal.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.traveljournal.common.Data;
import java.util.Iterator;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** High-level DeepSeek prompts used by the B4 assistant and journal-generation flows. */
public final class TravelAi {

  private static final Logger log = LoggerFactory.getLogger(TravelAi.class);

  private TravelAi() {}

  private static final String INTENT_SYSTEM = """
    你是中文旅行手帐 App 的指令理解器。请理解用户消息并只输出一个 JSON 对象，不要输出其它文字。
    输出格式：
    {"intent":"save|organize|expense|style|generate|clarify","style":"warm|frugal|concise|null",
     "expense":{"amountMinor":整数或null,"currency":"CNY|USD|EUR|JPY|HKD|null",
       "category":"transport|lodging|food|ticket|other|null","occurredAt":Unix秒整数或null,
       "splitMode":"personal|equal|null","splitCount":整数或null,"note":"简短备注或null"},
     "reply":"一句简短自然的中文回复或null"}
     intent 判定：
    - save：记录旅行见闻、随想、照片、语音或普通聊天。像“今天去了洱海，风很大，打车38元”只是随手记录，必须判为 save，不能自动入账。
    - expense：用户明确要求把这笔消费记账/入账/记到账本/记一笔。只有明确记账指令才选 expense。
    - organize：明确要求整理、归类或汇总记录。
    - style：要求改变回复风格：暖心陪伴=warm，理性节约=frugal，简洁客观=concise。
    - generate：明确要求生成或撰写手帐草稿/游记。
    - clarify：其它无法归类的指令。
    expense 字段只能从用户明确说出的信息提取，不确定就填 null，绝不猜测或补默认值：
    - amountMinor 是整数分：38元→3800，128块→12800；中文数字如“一百二十八块”也要换算成 12800。
    - currency：出现 元/块/人民币/¥/RMB→CNY，美元/USD/$→USD，欧元/€→EUR，日元/JPY→JPY，港币/HKD→HKD；没提币种→null。
    - occurredAt：按北京时间解析“今天/昨晚/昨天/前天/上周X/具体日期时刻”为 Unix 秒；没有明确时间词或日期→null。当前时间是 %s（Unix %d）。
    - category：打车/出租/滴滴/地铁/高铁/机票/加油→transport；酒店/住宿/民宿→lodging；吃饭/餐饮/火锅/饭/咖啡/小吃→food；门票/景点/演出→ticket；其余→other。不确定→null。
    - splitMode：只有明确说“我自己付/我个人/各自付/单独付”→personal；明确说“均摊/平摊/AA/AA制/分摊/平分”→equal；没提如何分摊→null，绝不能默认 personal 或 equal。
    - splitCount：明确说出人数或“我自己/个人”→人数/1；只说“AA/均摊”但没人数→null；只说“两人/我们俩”可推 2。
    - note：保留消费内容的简短中文描述，不超过 100 字。
    reply：仅给一句简短自然、符合当前回复风格的建议回复，不要写金额或承诺入账。
    """;

  private static final String SUPPLEMENT_NOTE = """
    当前输入是对一条待确认消费指令的补充说明。请只提取这段补充中明确出现的字段；
    没出现的字段一律 null，不要根据上下文猜测或补齐。intent 固定填 expense。
    """;

  private static final String CHAT_SYSTEM = """
    你是中文旅行手帐 App 里的 AI 旅行助手。请理解用户这一条消息，判断它是否应作为旅行原始记录保存，并用自然口语回复。只输出一个 JSON 对象，不要输出其它文字。
    输出格式：{"save":true,"reply":"回复文字"}
    当前回复风格：%s
    当前旅行：%s
    save 判定：
    - save=true：用户在记录旅途见闻、随想、行程片段、地点打卡、对某段经历或照片/语音的说明（如“今天在洱海边吹了很久的风，挺冷的”），或明确说“记一下 / 记一条 / 存一下 / 帮我记下来”。带图/视频/语音的消息一律 save=true。
    - save=false：打招呼、寒暄、普通聊天、向助手提问或咨询建议、试探性输入、只发一个词/地名/测试文字（如“你好”“衡阳”“在吗”“帮我推荐衡阳美食”）。
    - 拿不准时：像在讲自己的旅行经历或明确要求记录才 save=true，否则 save=false。
    reply 要求：
    - 始终用简体中文自然口语回复，符合当前回复风格；不要用 Markdown，不要堆砌表情，不要编造不知道的事实、价格或行程。
    - save=true：简短自然地回应并确认先帮用户记下/存好，提醒之后说“整理一下”会归类进素材箱；可以自然呼应对方说的内容，不要每次都用同一句模板；不超过 80 字。
    - save=false：直接回应这句话，像朋友聊天一样自然；如果是地名或模糊短词，可以轻松地问对方想了解什么或回一句相关的话；不超过 120 字。
    """;

  private static final String JOURNAL_SYSTEM = """
    你是中文旅行手帐编辑。请根据输入的手帐草稿润色标题与见闻段落文字，使其温暖、具体、有画面感。
    要求：
    - 只改写文字表达，不新增输入中没有的地点、人物、金额、行程或事实。
    - 保持每段的原意；文风朴素自然，不堆砌辞藻，不用 emoji。
    - 输入是 JSON：{"title":"原标题","blocks":[{"blockId":"...","type":"observations","text":"原文"}]}
    - 只输出 JSON：{"title":"润色后的标题","blocks":{"<blockId>":"润色后的段落文本"}}
    - 标题不超过 28 个汉字；每段不超过 400 字；不要增删 blockId。
    """;

  /** Analyse a user assistant message. Returns null when AI is unavailable or fails. */
  public static ObjectNode analyze(String text, boolean supplement) {
    DeepSeekClient client = DeepSeekClient.get();
    if (client == null || !client.available() || text == null || text.isBlank()) return null;
    long nowSec = Data.now();
    String nowStr = java.time.OffsetDateTime.now(java.time.ZoneId.of("Asia/Shanghai")).toString();
    String system = INTENT_SYSTEM.formatted(nowStr, nowSec) + (supplement ? "\n" + SUPPLEMENT_NOTE : "");
    String user = (supplement ? "补充说明：" : "用户消息：") + text;
    return client.chatJson(system, user, 700, 0.1);
  }

  /** Classify a plain assistant message as record-vs-chat and generate a natural reply. Null when AI is unavailable. */
  public static ObjectNode chat(String text, String style, String tripContext) {
    DeepSeekClient client = DeepSeekClient.get();
    if (client == null || !client.available() || text == null || text.isBlank()) return null;
    String styleDesc = switch (style == null ? "" : style) {
      case "concise" -> "concise（简洁客观，短句为主，不啰嗦）";
      case "frugal" -> "frugal（理性节约，实用、精打细算）";
      default -> "warm（暖心陪伴，温柔亲切）";
    };
    String system = CHAT_SYSTEM.formatted(styleDesc, tripContext == null || tripContext.isBlank() ? "暂无" : tripContext);
    return client.chatJson(system, "用户消息：" + text, 600, 0.8);
  }

  /**
   * Polish the title and observation/text blocks of a generated draft in place. Returns true when at
   * least one field was updated. Never throws: journal generation must still succeed when AI fails.
   */
  public static boolean polishJournal(ObjectNode content) {
    try {
      DeepSeekClient client = DeepSeekClient.get();
      if (client == null || !client.available() || content == null) return false;
      JsonNode blocks = content.path("blocks");
      if (!blocks.isArray() || blocks.isEmpty()) return false;
      ObjectNode input = Data.obj("title", content.path("title").asText(""));
      ArrayNode inBlocks = input.putArray("blocks");
      for (JsonNode block : blocks) {
        String type = block.path("type").asText("");
        if (!"observations".equals(type) && !"observation".equals(type) && !"text".equals(type)) continue;
        String text = blockText(block);
        if (text.isBlank()) continue;
        if (text.length() > 1800) text = text.substring(0, 1800);
        inBlocks.addObject()
          .put("blockId", block.path("blockId").asText(""))
          .put("type", type)
          .put("text", text);
      }
      if (inBlocks.isEmpty()) return false;
      ObjectNode out = client.chatJson(JOURNAL_SYSTEM, Data.JSON.writeValueAsString(input), 1800, 0.4);
      if (out == null) return false;
      boolean changed = false;
      String newTitle = out.path("title").asText("").trim();
      if (!newTitle.isEmpty() && newTitle.codePointCount(0, newTitle.length()) <= 60) {
        content.put("title", newTitle);
        changed = true;
      }
      JsonNode polished = out.path("blocks");
      if (polished.isObject()) {
        Iterator<Map.Entry<String, JsonNode>> it = polished.fields();
        while (it.hasNext()) {
          var e = it.next();
          String np = e.getValue().isTextual() ? e.getValue().asText("").trim() : "";
          if (np.isEmpty()) continue;
          if (np.codePointCount(0, np.length()) > 2000) np = np.substring(0, 2000);
          for (JsonNode block : blocks) {
            String id = block.path("blockId").asText("");
            String type = block.path("type").asText("");
            if (!id.equals(e.getKey())) continue;
            if (!"observations".equals(type) && !"observation".equals(type) && !"text".equals(type)) break;
            if (block instanceof ObjectNode bo) {
              ArrayNode runs = bo.putArray("runs");
              runs.addObject().put("text", np);
              changed = true;
            }
            break;
          }
        }
      }
      if (changed) log.info("DeepSeek polished journal draft title/blocks");
      return changed;
    } catch (Exception e) {
      log.warn("DeepSeek journal polish failed ({}); keeping rule-built draft", e.getClass().getSimpleName());
      return false;
    }
  }

  private static String blockText(JsonNode block) {
    StringBuilder sb = new StringBuilder();
    for (JsonNode run : block.path("runs")) {
      if (sb.length() > 0) sb.append('\n');
      sb.append(run.path("text").asText(""));
    }
    return sb.toString().trim();
  }
}
