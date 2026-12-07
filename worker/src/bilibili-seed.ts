export interface BilibiliVideoSeed {
  bvid: string;
  title: string;
  channelName: string;
  thLevel: number | null;
  kind: "base" | "army" | "both";
  archetypeKey: string;
  publishedAt: number;
}

/**
 * Verified Bilibili Clash of Clans videos (BV IDs, titles, and uploaders verified).
 * Used as a resilient fallback and baseline alongside live Bilibili edge queries.
 */
export const VERIFIED_BILIBILI_VIDEOS: BilibiliVideoSeed[] = [
  {
    bvid: "BV1ZZCgBvEpw",
    title: "部落冲突 17/18本版本主流飞龙与根蔓配兵解析",
    channelName: "星辰-部落冲突",
    thLevel: 18,
    kind: "army",
    archetypeKey: "dragon",
    publishedAt: 1764500000,
  },
  {
    bvid: "BV1xLF3eaEZy",
    title: "Ekwaak 高本传奇杯与联赛飞龙根蔓实战教学",
    channelName: "Ekwaak",
    thLevel: 17,
    kind: "army",
    archetypeKey: "root_rider",
    publishedAt: 1762000000,
  },
  {
    bvid: "BV1cdMyzAEMX",
    title: "部落冲突 17本最新版本强力流派与平推思路",
    channelName: "棕啊666",
    thLevel: 17,
    kind: "army",
    archetypeKey: "root_rider",
    publishedAt: 1759000000,
  },
  {
    bvid: "BV1Qc17ByE3J",
    title: "双毒时代——部落冲突17本国际服最新阵型链接",
    channelName: "吃了伟哥的虎子",
    thLevel: 17,
    kind: "base",
    archetypeKey: "war_anti3",
    publishedAt: 1761000000,
  },
  {
    bvid: "BV1rrfPYqE8J",
    title: "9-17本实战阵型合集分享",
    channelName: "D-ivan",
    thLevel: 17,
    kind: "base",
    archetypeKey: "war_anti3",
    publishedAt: 1755000000,
  },
  {
    bvid: "BV1Z142147hM",
    title: "16本神阵，3个重火力区互为犄角，防根蔓武神！",
    channelName: "COC南国雪",
    thLevel: 16,
    kind: "base",
    archetypeKey: "war_anti3",
    publishedAt: 1748000000,
  },
  {
    bvid: "BV19b4y1V7Uv",
    title: "16本多重箭塔防守测试与主力兵种实战",
    channelName: "部落冲突小晨",
    thLevel: 16,
    kind: "both",
    archetypeKey: "war_anti3",
    publishedAt: 1746000000,
  },
  {
    bvid: "BV1yc411U72c",
    title: "新兵种根蔓骑士解析与16本配兵实战",
    channelName: "星辰-部落冲突",
    thLevel: 16,
    kind: "army",
    archetypeKey: "root_rider",
    publishedAt: 1745000000,
  },
  {
    bvid: "BV1294y1T7Uc",
    title: "16本飞艇超弓打法实战教学",
    channelName: "部落冲突小晨",
    thLevel: 16,
    kind: "army",
    archetypeKey: "super_archer_blimp",
    publishedAt: 1744000000,
  },
  {
    bvid: "BV1GB4y1F7Kc",
    title: "飞艇超弓镜像隐身术必杀技教学",
    channelName: "coc菜脯",
    thLevel: 15,
    kind: "army",
    archetypeKey: "super_archer_blimp",
    publishedAt: 1740000000,
  },
  {
    bvid: "BV1ouanzUESV",
    title: "部落冲突演示：根蔓武神（15本科技）",
    channelName: "prlee11",
    thLevel: 15,
    kind: "army",
    archetypeKey: "root_rider",
    publishedAt: 1750000000,
  },
  {
    bvid: "BV1Ga4y1w73m",
    title: "15本天女矿猪三星实战教学",
    channelName: "香皂上的水",
    thLevel: 15,
    kind: "army",
    archetypeKey: "hybrid",
    publishedAt: 1738000000,
  },
  {
    bvid: "BV1FT411Q7rG",
    title: "部落冲突14本阵型分享与防守要点",
    channelName: "山止川行阿",
    thLevel: 14,
    kind: "base",
    archetypeKey: "war_anti3",
    publishedAt: 1735000000,
  },
  {
    bvid: "BV12h4y1u76g",
    title: "14本天女矿猪无蛮王教学",
    channelName: "排行榜-棍勇",
    thLevel: 14,
    kind: "army",
    archetypeKey: "hybrid",
    publishedAt: 1734000000,
  },
  {
    bvid: "BV1jK4y1X7fZ",
    title: "14本天女矿猪流3星打法详解",
    channelName: "心蓝似海_",
    thLevel: 14,
    kind: "army",
    archetypeKey: "hybrid",
    publishedAt: 1733000000,
  },
  {
    bvid: "BV1BtkkBpEz9",
    title: "部落冲突13本最新实战阵型分享",
    channelName: "吃了伟哥的虎子",
    thLevel: 13,
    kind: "base",
    archetypeKey: "war_anti3",
    publishedAt: 1762800000,
  },
  {
    bvid: "BV1d7411t7L5",
    title: "部落冲突13本主流配兵集锦（电龙/矿猪/女巫）",
    channelName: "Air-fight",
    thLevel: 13,
    kind: "army",
    archetypeKey: "electro_dragon",
    publishedAt: 1730000000,
  },
  {
    bvid: "BV1jGYreQEUW",
    title: "部落冲突12本实战防守阵型推荐",
    channelName: "部落冲突龙神",
    thLevel: 12,
    kind: "base",
    archetypeKey: "war_anti3",
    publishedAt: 1742000000,
  },
  {
    bvid: "BV11y4y1J7kH",
    title: "部落冲突11本战争基地阵型分享",
    channelName: "憂郁蓝調",
    thLevel: 11,
    kind: "base",
    archetypeKey: "war_anti3",
    publishedAt: 1728000000,
  },
];

function inferBiliMeta(title: string): {
  thLevel: number | null;
  kind: "base" | "army" | "both";
  archetypeKey: string;
} {
  const thMatch = /(\d{1,2})\s*本|TH\s*(\d{1,2})/i.exec(title);
  const thLevel = thMatch ? Number(thMatch[1] ?? thMatch[2]) : null;
  const isBase = /阵型|神阵|冲杯阵|防三|防二|联赛阵|护资源/.test(title);
  const isArmy = /配兵|打法|流派|教学|矿猪|雷龙|飞龙|超弓|根蔓|女巫|雪怪|哥布林/.test(title);
  const kind: "base" | "army" | "both" = isBase && isArmy ? "both" : isBase ? "base" : "army";

  let archetypeKey = isBase ? "war_anti3" : "general";
  if (/根蔓|根须/.test(title)) archetypeKey = "root_rider";
  else if (/超弓|超级弓箭|飞艇/.test(title)) archetypeKey = "super_archer_blimp";
  else if (/雷龙|电龙/.test(title)) archetypeKey = "electro_dragon";
  else if (/飞龙|龙流/.test(title)) archetypeKey = "dragon";
  else if (/矿猪|矿工/.test(title)) archetypeKey = "hybrid";
  else if (/超级女巫|超女/.test(title)) archetypeKey = "super_witch";
  else if (/哥布林|打鱼/.test(title)) archetypeKey = "farming";
  else if (/雪怪/.test(title)) archetypeKey = "yeti_smash";
  else if (/冲杯|传奇/.test(title) && isBase) archetypeKey = "trophy";
  else if (/护资源/.test(title) && isBase) archetypeKey = "farming";

  return { thLevel, kind, archetypeKey };
}

interface BiliSearchResponse {
  code?: number;
  data?: {
    result?: Array<{
      bvid?: string;
      title?: string;
      author?: string;
      pic?: string;
      duration?: string;
      pubdate?: number;
    }>;
  };
}

function parseDurationText(raw?: string): number | null {
  if (!raw) return null;
  const parts = raw.split(":").map((x) => Number(x));
  if (parts.some((n) => !Number.isFinite(n))) return null;
  if (parts.length === 2) return (parts[0] ?? 0) * 60 + (parts[1] ?? 0);
  if (parts.length === 3) return (parts[0] ?? 0) * 3600 + (parts[1] ?? 0) * 60 + (parts[2] ?? 0);
  return null;
}

export async function fetchBilibiliLiveVideos(
  fetchImpl: typeof fetch,
): Promise<Array<BilibiliVideoSeed & { thumbnailUrl: string | null; durationSec: number | null }>> {
  const keywords = ["部落冲突 18本 阵型", "部落冲突 17本 配兵"];
  const collected: Array<BilibiliVideoSeed & { thumbnailUrl: string | null; durationSec: number | null }> = [];
  const seen = new Set<string>();

  for (const kw of keywords) {
    try {
      const url = `https://api.bilibili.com/x/web-interface/search/type?search_type=video&keyword=${encodeURIComponent(kw)}&order=pubdate&page=1`;
      const res = await fetchImpl(url, {
        headers: {
          "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36",
          Referer: "https://search.bilibili.com/",
        },
        signal: AbortSignal.timeout(5000),
      });
      if (!res.ok) continue;
      const json = (await res.json()) as BiliSearchResponse;
      if (json.code !== 0 || !Array.isArray(json.data?.result)) continue;

      for (const item of json.data.result.slice(0, 10)) {
        const bvid = item.bvid?.trim();
        if (!bvid || seen.has(bvid)) continue;
        seen.add(bvid);
        const cleanTitle = (item.title ?? "").replace(/<[^>]+>/g, "").trim();
        if (!cleanTitle) continue;
        const meta = inferBiliMeta(cleanTitle);
        const rawPic = item.pic?.trim() || null;
        const thumbnailUrl = rawPic ? (rawPic.startsWith("//") ? `https:${rawPic}` : rawPic) : null;
        collected.push({
          bvid,
          title: cleanTitle,
          channelName: item.author?.trim() || "B站UP主",
          thLevel: meta.thLevel,
          kind: meta.kind,
          archetypeKey: meta.archetypeKey,
          publishedAt: item.pubdate ?? Math.floor(Date.now() / 1000),
          thumbnailUrl,
          durationSec: parseDurationText(item.duration),
        });
      }
    } catch {
      // Silently ignore when Bilibili blocks datacenter/edge requests; seed list covers baseline.
    }
  }
  return collected;
}
