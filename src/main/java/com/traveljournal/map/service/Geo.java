package com.traveljournal.map.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Deterministic local geo dataset used when no external map provider is configured. */
public final class Geo {
  private Geo() {}

  public static final Map<String, double[]> CENTERS = new LinkedHashMap<>();
  public static final Map<String, String[]> PLACES = new LinkedHashMap<>();

  static {
    add("大理", 100.164, 25.694, "大理古城南门", "五华楼", "大理古城", "崇圣寺三塔", "人民路", "洋人街", "苍山", "洱海", "喜洲古镇", "双廊古镇");
    add("北京", 116.397, 39.908, "天安门", "故宫", "天坛", "颐和园", "南锣鼓巷", "八达岭长城", "什刹海", "圆明园", "雍和宫", "前门大街");
    add("上海", 121.474, 31.230, "外滩", "东方明珠", "豫园", "南京路步行街", "上海迪士尼", "田子坊", "武康路", "静安寺", "朱家角古镇", "陆家嘴");
    add("杭州", 120.155, 30.274, "西湖", "灵隐寺", "雷峰塔", "河坊街", "西溪湿地", "断桥残雪", "龙井村", "宋城", "京杭大运河", "六和塔");
    add("成都", 104.066, 30.572, "宽窄巷子", "锦里", "大熊猫繁育研究基地", "武侯祠", "春熙路", "杜甫草堂", "人民公园", "太古里", "青城山", "都江堰");
    add("西安", 108.940, 34.341, "兵马俑", "大雁塔", "回民街", "西安城墙", "钟楼", "华清池", "大唐不夜城", "陕西历史博物馆", "鼓楼", "小雁塔");
    add("桂林", 110.290, 25.274, "象鼻山", "漓江", "阳朔西街", "遇龙河", "十里画廊", "靖江王城", "两江四湖", "银子岩", "兴坪古镇", "龙脊梯田");
    add("厦门", 118.089, 24.480, "鼓浪屿", "曾厝垵", "厦门大学", "南普陀寺", "环岛路", "日光岩", "沙坡尾", "中山路", "集美学村", "胡里山炮台");
    add("重庆", 106.551, 29.563, "洪崖洞", "解放碑", "磁器口", "长江索道", "李子坝", "鹅岭二厂", "南山一棵树", "三峡博物馆", "朝天门", "涂鸦一条街");
    add("长沙", 112.939, 28.228, "橘子洲", "岳麓山", "太平老街", "文和友", "湖南省博物馆", "岳麓书院", "爱晚亭", "坡子街", "梅溪湖", "超级文和友");
    add("南京", 118.797, 32.060, "夫子庙", "中山陵", "玄武湖", "明孝陵", "秦淮河", "老门东", "总统府", "鸡鸣寺", "南京博物院", "雨花台");
    add("苏州", 120.585, 31.299, "拙政园", "平江路", "虎丘", "山塘街", "留园", "苏州博物馆", "寒山寺", "金鸡湖", "同里古镇", "狮子林");
    add("丽江", 100.227, 26.856, "丽江古城", "玉龙雪山", "束河古镇", "泸沽湖", "四方街", "木府", "黑龙潭", "蓝月谷", "白沙古镇", "虎跳峡");
    add("青岛", 120.383, 36.067, "栈桥", "八大关", "五四广场", "崂山", "小麦岛", "青岛啤酒博物馆", "信号山", "天主教堂", "金沙滩", "奥帆中心");
    add("广州", 113.264, 23.129, "广州塔", "珠江", "沙面", "陈家祠", "白云山", "北京路", "上下九", "越秀公园", "长隆", "永庆坊");
    add("三亚", 109.512, 18.252, "亚龙湾", "天涯海角", "蜈支洲岛", "大东海", "南山寺", "三亚湾", "鹿回头", "后海村", "西岛", "椰梦长廊");
    add("武汉", 114.305, 30.593, "黄鹤楼", "东湖", "户部巷", "武汉大学", "江汉路", "湖北省博物馆", "昙华林", "长江大桥", "粮道街", "楚河汉街");
    add("泉州", 118.676, 24.874, "开元寺", "西街", "清源山", "洛阳桥", "崇武古城", "蟳埔村", "天后宫", "关岳庙", "中山路", "五店市");
    add("拉萨", 91.132, 29.660, "布达拉宫", "大昭寺", "八廓街", "罗布林卡", "色拉寺", "哲蚌寺", "纳木措", "羊卓雍措", "小昭寺", "药王山");
    add("哈尔滨", 126.535, 45.803, "中央大街", "圣索菲亚教堂", "冰雪大世界", "太阳岛", "松花江", "防洪纪念塔", "老道外", "伏尔加庄园", "极地馆", "红专街");
    add("昆明", 102.712, 25.040, "滇池", "翠湖", "石林", "云南民族村", "大观楼", "金马碧鸡坊", "斗南花市", "西山", "官渡古镇", "海埂大坝");
    add("敦煌", 94.662, 40.142, "莫高窟", "鸣沙山月牙泉", "沙洲夜市", "玉门关", "雅丹魔鬼城", "敦煌古城", "阳关", "西千佛洞", "党河", "反弹琵琶像");
  }

  private static void add(String city, double lng, double lat, String... names) {
    CENTERS.put(city, new double[] { lng, lat });
    PLACES.put(city, names);
  }

  public static double distance(double lng1, double lat1, double lng2, double lat2) {
    double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2);
    double dp = p2 - p1, dl = Math.toRadians(lng2 - lng1);
    double h = Math.pow(Math.sin(dp / 2), 2) + Math.cos(p1) * Math.cos(p2) * Math.pow(Math.sin(dl / 2), 2);
    return 12742000 * Math.asin(Math.sqrt(Math.min(1, h)));
  }

  public static double distance(JsonNode a, JsonNode b) {
    return distance(a.path("lng").asDouble(), a.path("lat").asDouble(), b.path("lng").asDouble(), b.path("lat").asDouble());
  }

  public static ObjectNode point(double lng, double lat) {
    return obj("lng", Math.round(lng * 1e6) / 1e6, "lat", Math.round(lat * 1e6) / 1e6);
  }

  public static String poiId(String city, String name) {
    return "poi_" + hash(city + "|" + name).substring(0, 12);
  }

  /** Returns every built-in POI for a city (or for a fuzzy city name). */
  public static List<ObjectNode> cityPois(String city) {
    String c = city == null ? "" : city.trim();
    String matched = null;
    for (String k : PLACES.keySet()) if (k.equals(c) || c.contains(k) || (c.length() >= 2 && k.contains(c))) { matched = k; break; }
    var out = new ArrayList<ObjectNode>();
    if (matched == null) return out;
    addPois(out, matched);
    return out;
  }

  public static void addPois(List<ObjectNode> out, String city) {
    double[] center = CENTERS.get(city);
    String[] names = PLACES.get(city);
    if (center == null || names == null) return;
    for (int i = 0; i < names.length; i++) {
      double angle = i * 2.399963 + 0.4;
      double r = 0.004 + 0.0032 * Math.sqrt(i + 1);
      out.add(poi(city, names[i], center[0] + Math.cos(angle) * r, center[1] + Math.sin(angle) * r * 0.8));
    }
  }

  public static ObjectNode poi(String city, String name, double lng, double lat) {
    return obj(
      "poiId", poiId(city, name), "name", name, "city", city,
      "address", city + " · " + name + "景区", "coordinateSystem", "GCJ02",
      "location", point(lng, lat)
    );
  }

  public static List<ObjectNode> allBuiltin() {
    var out = new ArrayList<ObjectNode>();
    for (String city : PLACES.keySet()) addPois(out, city);
    return out;
  }

  /** POIs used by planning; unknown destinations get deterministic generic stops. */
  public static List<ObjectNode> planningPois(String destination) {
    var list = cityPois(destination);
    if (!list.isEmpty()) return list;
    String d = destination == null ? "目的地" : destination.trim();
    if (d.isEmpty()) d = "目的地";
    double[] center = { 104.066 + (hash(d).hashCode() % 1000) / 100000.0, 30.572 + (hash(d + "x").hashCode() % 1000) / 100000.0 };
    String[] generic = { "古城", "博物馆", "老街", "公园", "美食街", "地标广场", "艺术区", "湖畔步道", "寺庙", "观景台" };
    for (int i = 0; i < generic.length; i++) {
      double angle = i * 1.7 + 0.3;
      double r = 0.006 + 0.002 * i;
      list.add(poi(d, d + generic[i], center[0] + Math.cos(angle) * r, center[1] + Math.sin(angle) * r));
    }
    return list;
  }
}
