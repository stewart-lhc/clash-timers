(() => {
  const CANONICAL_APK =
    "https://github.com/stewart-lhc/clash-timers/releases/latest/download/CCBuddy-latest.apk";

  let currentLang = localStorage.getItem("ccbuddy_lang") || "zh";
  let currentAppTheme = localStorage.getItem("ccbuddy_preview_theme") || "dark";
  let themeCompareScreen = "dash";
  let changelogData = null;
  let currentFilter = "all";
  let activePosterIdx = 0;
  let privacyMasked = false;
  let warSubScreen = "war";
  let armySubScreen = "army";

  const I18N = {
    zh: {
      pageTitleHome: "CC Buddy — 部落冲突全能战备伴侣",
      pageTitleChangelog: "更新日志 Changelog — CC Buddy",
      navHome: "← 返回首页",
      navThemes: "双主题",
      navTimers: "实时计时",
      navWar: "部落战",
      navProgress: "满防规划",
      navLibrary: "阵型配兵",
      navPosters: "战报海报",
      navChangelog: "更新日志",
      heroKicker: "Clash of Clans Companion · 国服 / 国际服",
      heroH1a: "你的部落冲突",
      heroH1b: "随身指挥官",
      heroDesc:
        "不用反复启动游戏，桌面小部件实时掌控双村工期与四大帮手；集齐部落战雷达、9 维满防规划、热门阵型配兵库与五款 Clash 原味战报海报。",
      heroSubnote: "Android 8.0+ · 免费无广告 · 不登游戏账号",
      heroThemeDark: "🌙 暖胡桃深色",
      heroThemeLight: "☀️ 雪花石浅色",
      thKicker: "官方 2026 双主题视觉 · 3 款小部件皮肤",
      thTitle: "暖胡桃深色 &amp; 雪花石浅色<br>随心切换",
      thLead:
        "完整还原部落冲突 2026 官方材质与光影：夜间自动切入暖胡桃木深色，日间呈现雪花石白浅色；桌面小部件更内置 3 款皮肤任你搭配。",
      thDarkTitle: "🌙 暖胡桃木深色",
      thDarkDesc: "灵感源自官方建造抽屉，暖棕木纹低眩光护眼，夜间查工期更沉浸。",
      thLightTitle: "☀️ 雪花石白浅色",
      thLightDesc: "还原官方档案与设置页，清透温润石材底色，户外强光下依旧清晰锐利。",
      thScreenDash: "村庄总览",
      thScreenWar: "部落战",
      thScreenArmy: "满防战力",
      thScreenLib: "战术阵型",
      pillWidgetCompare: "桌面药水对比",
      pillWidgetWood: "经典木纹",
      pillWidgetSlate: "深色玄石",
      pillWidgetCompact: "精简前三",
      pillWidgetPreview: "小部件主题预览",
      cmpBefore: "常规状态",
      cmpAfter: "建筑药水 10×",
      tKicker: "双村计时 · 桌面小部件",
      tTitle: "解锁手机，全村工期一眼看清",
      tLead:
        "游戏内的倒计时看不到即将触发的帮手加速，CC Buddy 直接为你推演到真实完工那一秒。",
      tP1Title: "双村 6 工人 + 哥布林工匠全覆盖",
      tP1Desc:
        "家乡工人、实验室、战宠屋、夜世界（建筑大师 + 奥仔）与活动哥布林工人同步跟踪，多账号按标签独立存档。",
      tP2Title: "药水 / 小吃一键重算 + 浪费预警",
      tP2Desc:
        "桌面直接点按 10× 建筑药水、4× 研究浓汤、建筑小吃与 10× 时光钟塔，剩余工期不足时主动提醒避免空转。",
      tP3Title: "三大主题小部件 · 下拉磁贴 3 秒同步",
      tP3Desc:
        "经典木纹、深空玄石、精简前三随心切换；游戏内复制导出后点小部件或通知栏快捷磁贴即可极速刷新。",
      icApprentice: "建筑学徒",
      icAssistant: "实验助手",
      icAlchemist: "炼金术士",
      icProspector: "探矿者",
      wKicker: "部落战 · CWL 联赛 · 都城突袭",
      wTitle: "多号执勤，绝不漏掉一刀",
      wLead:
        "管理多个号打部落战、联赛与周末都城突袭？所有战事状态在一屏之内清清楚楚。",
      wP1Title: "实时战况 & 未打满催刀名单",
      wP1Desc:
        "实时展示双方星数与摧毁率、己方未出刀成员、敌方未三星残局目标，并可一键侦察对手历史战绩。",
      wP2Title: "8 部落联赛积分 & 额外奖章推荐",
      wP2Desc:
        "完整跟踪小组排行与每日出刀表现，自动列出客观透明的额外联赛奖章候选榜，发群分红不再纠结。",
      wP3Title: "都城突袭 5+1 刀 & 子区实时进度",
      wP3Desc:
        "实时追踪剩余进攻次数、每个子区摧毁百分比、预计突袭奖章及近 6 周收益记录。",
      pillWarLive: "实时部落战",
      pillWarCwl: "联赛与突袭",
      pKicker: "9 维满防 · 矿石规划 · 战略工具箱",
      pTitle: "满防工期与矿石，算得明明白白",
      pLead:
        "离全村满本还有多少天、多少资源、多少矿石？打开即可看到每一项的精确答案。",
      pP1Title: "9 大维度满防百分比 & 黄金令牌减免",
      pP1Desc:
        "涵盖防御、陷阱、建筑、城墙、英雄、装备、实验室、战宠与夜世界，支持 0%–20% 月卡减免与工人撞车错峰提示。",
      pP2Title: "英雄装备矿石规划器",
      pP2Desc:
        "按每周部落战场次与商人购买估算闪亮、璀璨、星辉矿石缺口与攒矿天数，精准规划史诗装备升级。",
      pP3Title: "闪震计算器 · 魔法书顾问 · 活动日历",
      pP3Desc:
        "离线计算各防御所需闪电+地震法术格数、魔法书/万能之锤最高收益目标、成就宝石助手与官方活动季末提醒。",
      pillArmyMax: "全村满防总览",
      pillArmyOre: "装备矿石规划",
      lKicker: "阵型配兵库 · 私人战术库",
      lTitle: "热门阵型与配兵，一键复制入游",
      lLead:
        "涵盖主世界 4–19 本与夜世界 4–10 本，点击右侧两部手机随时切换预览阵型与配兵流派。",
      lP1Title: "100% 真实俯视阵型图（国服 + 国际服）",
      lP1Desc:
        "按大本营、冲杯/部落战/护资源精准筛选，支持职业精选阵型与对应实测视频演示。",
      lP2Title: "980+ 套热门配兵 + 练度就绪度检测",
      lP2Desc:
        "对比你当前账号的兵种、法术、英雄与装备等级，自动标注「缺几项 / 几项偏低」，支持一键复制配兵进游戏。",
      lP3Title: "私人战术库 & 实战胜负记录",
      lP3Desc:
        "收藏自己常用的阵型链接、国服口令与得意配兵流派，记录实战胜负并导出海报分享。",
      pillLibBase: "防守阵型",
      pillLibArmy: "进攻配兵",
      psKicker: "五款 Clash 原味战报海报",
      psTitle: "部落群催刀装杯，一键出图",
      psLead:
        "支持一键隐藏玩家标签隐私打码，生成高清 1080px 战报海报直接发微信 / QQ / Discord。",
      pMaskOff: "👁️ 点击体验隐私打码：#P8V2Q9J",
      pMaskOn: "🔒 已开启隐私打码：#••••••",
      pName0: "首领简历",
      pName1: "部落战催刀",
      pName2: "联赛奖励榜",
      pName3: "传奇日战报",
      pName4: "配兵战术卡",
      ctaTitle: "准备好了吗，首领？",
      ctaSub: "不登录游戏账号 · 零广告零追踪 · 核心计时 100% 离线可用 · 国服国际服通用",
      footDisclaimer:
        "非官方粉丝项目，未与 Supercell 关联或获得赞助，Supercell 对此不承担任何责任（www.supercell.com/fan-content-policy）。",
      clKicker: "RELEASE HISTORY",
      clTitle: '更新日志 <span class="gold-grad">Changelog</span>',
      clSub: "记录 CC Buddy 每一个版本的迭代细节与安装包校验信息。",
      clFilterAll: "全部版本",
      clFilterCustom: "CC Buddy 定制版",
      clFilterUpstream: "上游基线",
    },
    en: {
      pageTitleHome: "CC Buddy — Clash of Clans Companion",
      pageTitleChangelog: "Changelog — CC Buddy",
      navHome: "← Home",
      navThemes: "Themes",
      navTimers: "Timers",
      navWar: "War & CWL",
      navProgress: "Maxing",
      navLibrary: "Library",
      navPosters: "Posters",
      navChangelog: "Changelog",
      heroKicker: "Clash of Clans Companion · Global & CN",
      heroH1a: "Master Every",
      heroH1b: "Village & War",
      heroDesc:
        "Real finish times for Home Builders, Builder Base & all 4 Helpers right on your home screen — paired with War/CWL radars, 9-category maxing planners, pro base/army links, and 5 Clash posters.",
      heroSubnote: "Android 8.0+ · Free & Ad-Free · Zero Account Login",
      heroThemeDark: "🌙 Warm Walnut Dark",
      heroThemeLight: "☀️ Alabaster Light",
      thKicker: "Official 2026 Dual Themes · 3 Widget Skins",
      thTitle: "Warm Walnut Dark &amp; Alabaster Stone Light",
      thLead:
        "Crafted from the official Oct 2026 Clash of Clans palettes — auto-switching between Warm Walnut Dark and Alabaster Stone Light, paired with 3 desktop widget skins.",
      thDarkTitle: "🌙 Warm Walnut Dark",
      thDarkDesc: "Inspired by the in-game upgrade drawer — rich low-glare timber for comfortable night checks.",
      thLightTitle: "☀️ Alabaster Stone Light",
      thLightDesc: "Matches the official profile & settings screens — crisp stone contrast even outdoors.",
      thScreenDash: "Village",
      thScreenWar: "War",
      thScreenArmy: "Army",
      thScreenLib: "Bases",
      pillWidgetCompare: "Potion Slider",
      pillWidgetWood: "Classic Wood",
      pillWidgetSlate: "Obsidian Slate",
      pillWidgetCompact: "Compact Top-3",
      pillWidgetPreview: "Widget Themes",
      cmpBefore: "Standard",
      cmpAfter: "Builder Potion 10×",
      tKicker: "Dual-Village Timers · Widgets",
      tTitle: "Every Builder. Real Finish Time.",
      tLead:
        "In-game timers ignore helper sessions you haven't triggered yet. CC Buddy factors every boost and helper cycle to the second.",
      tP1Title: "6 Builders + Goblin Builder & Pets",
      tP1Desc:
        "Track Home Builders, Lab, Pet House, Builder Base (Master + O.T.T.O), and event Goblin workers across all your village tags.",
      tP2Title: "Instant Boost Stacking & Waste Alerts",
      tP2Desc:
        "Tap 10× Builder Potion, 4× Study Soup, Builder Bite, or 10× Clock Tower directly on your widget with overflow warnings.",
      tP3Title: "3 Clash Widget Skins · Quick Tile Sync",
      tP3Desc:
        "Switch between Classic Wood, Obsidian, and Compact Top-3; sync in one tap from the widget or Quick Settings tile.",
      icApprentice: "Apprentice",
      icAssistant: "Assistant",
      icAlchemist: "Alchemist",
      icProspector: "Prospector",
      wKicker: "Clan War · CWL · Capital Raid",
      wTitle: "Never Miss a War Hit Again.",
      wLead:
        "Running multiple accounts in War, CWL, and Raid Weekend? See every unattacked hit and target in one place.",
      wP1Title: "Live Scoreboard & Unattacked Pings",
      wP1Desc:
        "Monitor stars, destruction %, missing clanmate hits, unstarred enemy targets, and opponent war log scouting.",
      wP2Title: "8-Clan CWL & Bonus Medal Board",
      wP2Desc:
        "Track group standings and round performance with an objective CWL bonus medal candidate ranking for leadership.",
      wP3Title: "Capital Raid 5+1 Hits & Districts",
      wP3Desc:
        "Follow remaining hits, unfinished Capital districts, estimated Raid Medals, and your 6-week clan raid history.",
      pillWarLive: "Live War",
      pillWarCwl: "CWL & Raids",
      pKicker: "9-Category Maxing · Ores · Planners",
      pTitle: "Know Every Day & Ore to Max.",
      pLead:
        "See exact remaining days, loot, and Hero Equipment ores across your entire village at a glance.",
      pP1Title: "9-Category Maxing % & Gold Pass Boosts",
      pP1Desc:
        "Covers Defenses, Traps, Buildings, Walls, Heroes, Equipment, Lab, Pets & BB with 0%–20% Gold Pass tiers and builder collision alerts.",
      pP2Title: "Hero Equipment Ore Planner",
      pP2Desc:
        "Estimate Shiny, Glowy & Starry ore gaps and days needed based on your weekly wars and Trader purchases.",
      pP3Title: "ZapQuake · Magic Book ROI · Events",
      pP3Desc:
        "Offline Earthquake + Lightning combos for 18 defenses, Book/Hammer value picks, achievement gems, and season reminders.",
      pillArmyMax: "Maxing Overview",
      pillArmyOre: "Ore Planner",
      lKicker: "Base & Army Library · Personal Vault",
      lTitle: "Pro Bases & Armies. 1-Tap Copy.",
      lLead:
        "Top-down layouts for TH4–19 & BH4–10. Tap either phone on the right to switch between Bases and Armies.",
      lP1Title: "100% Real Top-Down Base Layouts",
      lP1Desc:
        "Filter by Town Hall, War/Trophy/Farming, and Blueprint pro picks with matched YouTube showcase videos.",
      lP2Title: "980+ Army Comps + Readiness Check",
      lP2Desc:
        "Checks every army against your synced troop, hero, and equipment levels and copies directly into Clash of Clans.",
      lP3Title: "Personal Tactical Vault",
      lP3Desc:
        "Save favorite base links, CN short codes, and army comps with win/loss tracking and poster export.",
      pillLibBase: "Base Layouts",
      pillLibArmy: "Army Comps",
      psKicker: "5 Native Clash Share Posters",
      psTitle: "One Tap. Ready for Clan Chat.",
      psLead:
        "Hide player tags with one-tap privacy masking and export crisp 1080px Clash posters for your clan chat.",
      pMaskOff: "👁️ Preview Tag Masking: #P8V2Q9J",
      pMaskOn: "🔒 Tag Masked: #••••••",
      pName0: "Resume",
      pName1: "War Ping",
      pName2: "CWL Board",
      pName3: "Legend Day",
      pName4: "Army Card",
      ctaTitle: "Ready to Take Command, Chief?",
      ctaSub: "No Supercell ID login · Zero ads · 100% offline core · Global & CN servers",
      footDisclaimer:
        "Unofficial fan project — not affiliated with or endorsed by Supercell (www.supercell.com/fan-content-policy).",
      clKicker: "RELEASE HISTORY",
      clTitle: 'Release <span class="gold-grad">Changelog</span>',
      clSub: "Every release build, feature highlight, and SHA-256 verification.",
      clFilterAll: "All Releases",
      clFilterCustom: "CC Buddy Custom",
      clFilterUpstream: "Upstream Base",
    },
  };

  const POSTERS = [
    {
      tagZh: "#P8V2Q9J · 官方认证",
      tagEn: "#P8V2Q9J · Verified Chief",
      maskedZh: "#•••••• · 隐私已打码",
      maskedEn: "#•••••• · Privacy Masked",
      titleZh: "首领档案 & 9 维满防简历",
      titleEn: "Village Resume & 9-Category Maxing",
      descZh: "一图秀出大本星级、9 维满防百分比、五大英雄等级与官方认证徽章。",
      descEn: "Showcases Town Hall stars, 9-category maxing %, hero levels, and your Verified seal.",
      pillsZh: ["93% 满防", "42d 剩余工期", "五大英雄练度"],
      pillsEn: ["93% Maxed", "42d Left", "Hero Roster"],
    },
    {
      tagZh: "部落对战 · 第 7 轮",
      tagEn: "War & CWL · Round 7",
      maskedZh: "部落标签已隐藏 · #••••••",
      maskedEn: "Clan Tag Masked · #••••••",
      titleZh: "部落战催刀简报",
      titleEn: "War Reminder Briefing",
      descZh: "VS 实时比分、剩余时间、未出刀名单与敌方未三星残局目标一图发群。",
      descEn: "Live VS score, time left, unattacked roster, and unstarred enemy targets for clan chat.",
      pillsZh: ["未出刀名单", "敌方残局榜", "群聊直发"],
      pillsEn: ["Unattacked List", "Star Gaps", "Chat Ready"],
    },
    {
      tagZh: "大师联赛 II · 8 部落",
      tagEn: "Master II · 8 Clans",
      maskedZh: "隐私模式 · #••••••",
      maskedEn: "Privacy Mode · #••••••",
      titleZh: "CWL 联赛积分与奖章榜",
      titleEn: "CWL Standings & Bonus Medals",
      descZh: "完整展示小组 8 队总星与摧毁率，并附带客观透明的额外奖章候选榜。",
      descEn: "Displays 8-clan standings plus objective bonus-medal candidate rankings.",
      pillsZh: ["小组排行", "额外奖章推荐", "分红透明"],
      pillsEn: ["Group Table", "Bonus Candidates", "Fair Medals"],
    },
    {
      tagZh: "传奇杯 · 8 攻 8 守",
      tagEn: "Legend League · 8 Hits",
      maskedZh: "#•••••• · 传奇日战报",
      maskedEn: "#•••••• · Legend Day",
      titleZh: "传奇日战报",
      titleEn: "Legend Day Report",
      descZh: "清晰复盘今日 8 攻收获、8 守失分、净杯走势与赛季均值。",
      descEn: "Summarizes 8 attacks, 8 defenses, net trophy delta, and season averages.",
      pillsZh: ["净杯结算", "场均进攻%", "三星数"],
      pillsEn: ["Net Trophies", "Avg Offense %", "3-Star Count"],
    },
    {
      tagZh: "17本 · 职业配兵卡",
      tagEn: "TH17 · Pro Army",
      maskedZh: "#•••••• · 私人战术库",
      maskedEn: "#•••••• · Tactical Vault",
      titleZh: "阵型与配兵战术海报",
      titleEn: "Base & Army Showcase Card",
      descZh: "展示兵种法术配比、当前账号练度就绪度 100%，随图附带一键复制链接。",
      descEn: "Shows troop/spell breakdown, 100% account readiness, and 1-tap copy link.",
      pillsZh: ["练度 100% 就绪", "一键复制", "实战胜率"],
      pillsEn: ["100% Ready", "1-Tap Copy", "Win/Loss"],
    },
  ];

  function updatePhoneScreenshots() {
    const langFolder = currentLang === "en" ? "en" : "zh";
    document.body.setAttribute("data-app-theme", currentAppTheme);
    document.querySelectorAll("[data-screen]").forEach((img) => {
      const key = img.getAttribute("data-screen");
      if (!key) return;
      const nextSrc = `/assets/showcase/screens/${langFolder}/${currentAppTheme}/${key}.webp`;
      if (img.getAttribute("src") !== nextSrc) {
        img.style.opacity = "0.35";
        img.onload = () => {
          img.style.opacity = "1";
        };
        img.setAttribute("src", nextSrc);
      }
    });
    document.querySelectorAll("[data-theme-compare-img]").forEach((img) => {
      const fixedTheme = img.getAttribute("data-fixed-theme") || "dark";
      const nextSrc = `/assets/showcase/screens/${langFolder}/${fixedTheme}/${themeCompareScreen}.webp`;
      if (img.getAttribute("src") !== nextSrc) {
        img.style.opacity = "0.35";
        img.onload = () => {
          img.style.opacity = "1";
        };
        img.setAttribute("src", nextSrc);
      }
    });
    document.querySelectorAll("[data-app-theme-btn]").forEach((btn) => {
      btn.classList.toggle("is-active", btn.getAttribute("data-app-theme-btn") === currentAppTheme);
    });
    document.querySelectorAll("[data-focus-theme]").forEach((card) => {
      card.classList.toggle("is-active", card.getAttribute("data-focus-theme") === currentAppTheme);
    });
    const darkPhone = document.getElementById("theme-phone-dark");
    const lightPhone = document.getElementById("theme-phone-light");
    if (darkPhone && lightPhone) {
      const isDark = currentAppTheme === "dark";
      darkPhone.classList.toggle("dual-phone--front", isDark);
      darkPhone.classList.toggle("dual-phone--back", !isDark);
      lightPhone.classList.toggle("dual-phone--front", !isDark);
      lightPhone.classList.toggle("dual-phone--back", isDark);
    }
  }

  function setAppTheme(theme) {
    currentAppTheme = theme === "light" ? "light" : "dark";
    localStorage.setItem("ccbuddy_preview_theme", currentAppTheme);
    updatePhoneScreenshots();
  }

  function renderPosterSpotlight() {
    const p = POSTERS[activePosterIdx] || POSTERS[0];
    const tagEl = document.getElementById("spotlight-tag");
    const titleEl = document.getElementById("spotlight-title");
    const descEl = document.getElementById("spotlight-desc");
    const pillsEl = document.getElementById("spotlight-pills");
    const maskBtn = document.getElementById("btn-privacy-mask");
    const maskLabel = document.getElementById("privacy-switch-label");
    const dict = I18N[currentLang];

    if (maskBtn && maskLabel) {
      maskBtn.classList.toggle("is-masked", privacyMasked);
      maskLabel.textContent = privacyMasked ? dict.pMaskOn : dict.pMaskOff;
    }
    if (tagEl) {
      tagEl.textContent = privacyMasked
        ? currentLang === "zh" ? p.maskedZh : p.maskedEn
        : currentLang === "zh" ? p.tagZh : p.tagEn;
    }
    if (titleEl) titleEl.textContent = currentLang === "zh" ? p.titleZh : p.titleEn;
    if (descEl) descEl.textContent = currentLang === "zh" ? p.descZh : p.descEn;
    if (pillsEl) {
      const pills = currentLang === "zh" ? p.pillsZh : p.pillsEn;
      pillsEl.innerHTML = pills.map((t) => `<span class="soft-tag">${t}</span>`).join("");
    }

    document.querySelectorAll(".poster-thumb").forEach((el) => {
      el.classList.toggle("is-active", Number(el.getAttribute("data-poster-idx")) === activePosterIdx);
    });
  }

  function formatBytes(bytes) {
    if (!bytes || typeof bytes !== "number") return "";
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  }

  function renderChangelog() {
    const listEl = document.getElementById("changelog-list");
    if (!listEl || !changelogData || !Array.isArray(changelogData.releases)) return;

    const filtered = changelogData.releases.filter((rel) => {
      if (currentFilter === "custom") return rel.tag.includes("custom");
      if (currentFilter === "upstream") return !rel.tag.includes("custom");
      return true;
    });

    listEl.innerHTML = filtered
      .map((rel) => {
        const title = (rel.title && (rel.title[currentLang] || rel.title.zh)) || "";
        const summary = (rel.summary && (rel.summary[currentLang] || rel.summary.zh)) || "";
        const items = (rel.items && (rel.items[currentLang] || rel.items.zh)) || [];
        const sizeLabel = rel.sizeBytes ? formatBytes(rel.sizeBytes) : "";

        return `
          <article class="release-card ${rel.latest ? "is-latest" : ""}">
            <div class="release-head">
              <div style="display:flex; flex-wrap:wrap; align-items:center; gap:10px;">
                <span class="release-tag">${rel.tag}</span>
                ${rel.latest ? `<span class="badge-latest">${currentLang === "zh" ? "最新版本" : "LATEST"}</span>` : ""}
                ${rel.versionCode ? `<span class="soft-tag tnum" style="padding:3px 10px; font-size:0.76rem;">versionCode ${rel.versionCode}</span>` : ""}
              </div>
              <span class="tnum" style="color: var(--text-muted); font-weight:700; font-size:0.86rem;">${rel.date}</span>
            </div>
            <h2 style="margin:0 0 8px; font-size:1.15rem; color:#ffffff;">${title}</h2>
            <p style="margin:0; color:var(--text-soft); font-size:0.95rem;">${summary}</p>
            <ul class="release-bullets">
              ${items.map((item) => `<li>${item}</li>`).join("")}
            </ul>
            <div class="release-foot">
              <div style="display:flex; flex-wrap:wrap; align-items:center; gap:8px;">
                ${sizeLabel ? `<span>${sizeLabel}</span>` : ""}
                ${
                  rel.sha256
                    ? `<button type="button" class="sha-chip" data-sha="${rel.sha256}" title="Copy SHA-256">SHA-256: ${rel.sha256.slice(0, 12)}… 📋</button>`
                    : ""
                }
              </div>
              ${
                rel.latest
                  ? `<a href="${CANONICAL_APK}" class="dl-btn dl-btn--sm">Download</a>`
                  : ""
              }
            </div>
          </article>
        `;
      })
      .join("");
  }

  function applyTranslations() {
    const dict = I18N[currentLang];
    const page = document.body.getAttribute("data-page");
    document.documentElement.lang = currentLang === "zh" ? "zh-CN" : "en";
    document.title = page === "changelog" ? dict.pageTitleChangelog : dict.pageTitleHome;

    document.querySelectorAll("[data-i18n]").forEach((el) => {
      const key = el.getAttribute("data-i18n");
      if (dict[key] !== undefined) el.innerHTML = dict[key];
    });

    document.getElementById("btn-lang-zh")?.classList.toggle("is-active", currentLang === "zh");
    document.getElementById("btn-lang-en")?.classList.toggle("is-active", currentLang === "en");

    updatePhoneScreenshots();
    renderPosterSpotlight();
    renderChangelog();
  }

  async function loadChangelog() {
    try {
      const res = await fetch("/data/changelog.json", { cache: "no-cache" });
      if (!res.ok) return;
      changelogData = await res.json();
      renderChangelog();
    } catch (_) {}
  }

  function initParticles() {
    const canvas = document.getElementById("ember-canvas");
    if (!canvas || window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    let w = 0;
    let h = 0;
    const resize = () => {
      w = canvas.width = canvas.offsetWidth;
      h = canvas.height = canvas.offsetHeight;
    };
    resize();
    window.addEventListener("resize", resize);

    const embers = Array.from({ length: 38 }, () => ({
      x: Math.random() * w,
      y: Math.random() * h,
      r: 1.1 + Math.random() * 2.5,
      vy: 0.25 + Math.random() * 0.6,
      vx: (Math.random() - 0.5) * 0.35,
      alpha: 0.28 + Math.random() * 0.65,
      gold: Math.random() > 0.24,
    }));

    const frame = () => {
      ctx.clearRect(0, 0, w, h);
      for (const e of embers) {
        e.y -= e.vy;
        e.x += e.vx + Math.sin(e.y * 0.018) * 0.24;
        if (e.y < -12) {
          e.y = h + 12;
          e.x = Math.random() * w;
        }
        ctx.beginPath();
        ctx.arc(e.x, e.y, e.r, 0, Math.PI * 2);
        ctx.fillStyle = e.gold
          ? `rgba(255, 226, 118, ${e.alpha})`
          : `rgba(147, 232, 94, ${e.alpha * 0.8})`;
        ctx.fill();
      }
      requestAnimationFrame(frame);
    };
    requestAnimationFrame(frame);
  }

  function initHeroTilt() {
    const phone = document.getElementById("hero-phone");
    const stage = phone?.closest(".hero");
    if (!phone || !stage || window.matchMedia("(pointer: coarse)").matches) return;

    stage.addEventListener("mousemove", (e) => {
      const rect = stage.getBoundingClientRect();
      const x = (e.clientX - rect.left) / rect.width - 0.5;
      const y = (e.clientY - rect.top) / rect.height - 0.5;
      phone.style.animation = "none";
      phone.style.transform = `rotateY(${(x * 11).toFixed(2)}deg) rotateX(${(-y * 8).toFixed(2)}deg) translateY(-6px)`;
    });

    stage.addEventListener("mouseleave", () => {
      phone.style.transform = "";
      phone.style.animation = "";
    });
  }

  function initCompareSliders() {
    document.querySelectorAll("[data-compare]").forEach((stage) => {
      const range = stage.querySelector(".compare-range");
      const after = stage.querySelector(".compare-after");
      const divider = stage.querySelector(".compare-divider");
      const knob = stage.querySelector(".compare-knob");
      if (!range || !after || !divider || !knob) return;

      const update = (val) => {
        const pct = Math.max(4, Math.min(96, Number(val)));
        after.style.clipPath = `inset(0 0 0 ${pct}%)`;
        divider.style.left = `${pct}%`;
        knob.style.left = `${pct}%`;
      };
      update(range.value);
      range.addEventListener("input", (e) => update(e.target.value));
    });
  }

  function initScrollReveal() {
    const els = document.querySelectorAll("[data-reveal]");
    if (!("IntersectionObserver" in window)) {
      els.forEach((el) => el.classList.add("is-visible"));
      return;
    }

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return;
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        });
      },
      { threshold: 0.14 }
    );
    els.forEach((el) => observer.observe(el));
  }

  function setLibraryFocus(mode) {
    const baseEl = document.getElementById("lib-phone-base");
    const armyEl = document.getElementById("lib-phone-army");
    if (!baseEl || !armyEl) return;

    const isBase = mode === "base";
    baseEl.classList.toggle("dual-phone--front", isBase);
    baseEl.classList.toggle("dual-phone--back", !isBase);
    armyEl.classList.toggle("dual-phone--front", !isBase);
    armyEl.classList.toggle("dual-phone--back", isBase);

    document.querySelectorAll("[data-lib-focus]").forEach((btn) => {
      btn.classList.toggle("is-active", btn.getAttribute("data-lib-focus") === mode);
    });
  }

  function wireEvents() {
    document.getElementById("btn-lang-zh")?.addEventListener("click", () => {
      currentLang = "zh";
      localStorage.setItem("ccbuddy_lang", "zh");
      applyTranslations();
    });
    document.getElementById("btn-lang-en")?.addEventListener("click", () => {
      currentLang = "en";
      localStorage.setItem("ccbuddy_lang", "en");
      applyTranslations();
    });

    // Global App Theme Switcher & Dual-Theme Showcase
    document.querySelectorAll("[data-app-theme-btn]").forEach((btn) => {
      btn.addEventListener("click", () => {
        setAppTheme(btn.getAttribute("data-app-theme-btn") || "dark");
      });
    });
    document.querySelectorAll("[data-focus-theme]").forEach((card) => {
      card.addEventListener("click", () => {
        setAppTheme(card.getAttribute("data-focus-theme") || "dark");
      });
    });
    document.getElementById("theme-phone-dark")?.addEventListener("click", () => setAppTheme("dark"));
    document.getElementById("theme-phone-light")?.addEventListener("click", () => setAppTheme("light"));
    document.querySelectorAll("[data-theme-screen]").forEach((btn) => {
      btn.addEventListener("click", () => {
        themeCompareScreen = btn.getAttribute("data-theme-screen") || "dash";
        document.querySelectorAll("[data-theme-screen]").forEach((b) => b.classList.toggle("is-active", b === btn));
        updatePhoneScreenshots();
      });
    });

    // Timers view switcher (Potion Compare vs 3 Widget Skins)
    document.querySelectorAll("[data-timer-view]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const mode = btn.getAttribute("data-timer-view") || "compare";
        document.querySelectorAll("[data-timer-view]").forEach((b) => b.classList.toggle("is-active", b === btn));
        const cmpEl = document.getElementById("timer-view-compare");
        const appEl = document.getElementById("timer-view-app");
        const widgetImg = document.getElementById("widgets-phone-img");
        if (cmpEl) cmpEl.hidden = mode !== "compare";
        if (appEl) appEl.hidden = mode === "compare";
        if (mode !== "compare" && widgetImg) {
          widgetImg.setAttribute("data-screen", mode);
          updatePhoneScreenshots();
        }
      });
    });

    // War view switcher
    document.querySelectorAll("[data-war-view]").forEach((btn) => {
      btn.addEventListener("click", () => {
        warSubScreen = btn.getAttribute("data-war-view") || "war";
        document.querySelectorAll("[data-war-view]").forEach((b) => b.classList.toggle("is-active", b === btn));
        const img = document.getElementById("war-phone-img");
        if (img) {
          img.setAttribute("data-screen", warSubScreen);
          updatePhoneScreenshots();
        }
      });
    });

    // Progress / Army view switcher
    document.querySelectorAll("[data-army-view]").forEach((btn) => {
      btn.addEventListener("click", () => {
        armySubScreen = btn.getAttribute("data-army-view") || "army";
        document.querySelectorAll("[data-army-view]").forEach((b) => b.classList.toggle("is-active", b === btn));
        const img = document.getElementById("army-phone-img");
        if (img) {
          img.setAttribute("data-screen", armySubScreen);
          updatePhoneScreenshots();
        }
      });
    });

    // Dual-phone Library switcher
    document.querySelectorAll("[data-lib-focus]").forEach((btn) => {
      btn.addEventListener("click", () => setLibraryFocus(btn.getAttribute("data-lib-focus") || "base"));
    });
    document.getElementById("lib-phone-base")?.addEventListener("click", () => setLibraryFocus("base"));
    document.getElementById("lib-phone-army")?.addEventListener("click", () => setLibraryFocus("army"));

    // Poster Deck
    document.querySelectorAll(".poster-thumb").forEach((btn) => {
      btn.addEventListener("click", () => {
        activePosterIdx = Number(btn.getAttribute("data-poster-idx") || 0);
        renderPosterSpotlight();
      });
    });
    document.getElementById("btn-privacy-mask")?.addEventListener("click", () => {
      privacyMasked = !privacyMasked;
      renderPosterSpotlight();
    });

    // Changelog filters & SHA copy
    document.querySelectorAll("[data-filter]").forEach((btn) => {
      btn.addEventListener("click", () => {
        currentFilter = btn.getAttribute("data-filter") || "all";
        document.querySelectorAll("[data-filter]").forEach((b) => b.classList.toggle("is-active", b === btn));
        renderChangelog();
      });
    });

    document.getElementById("changelog-list")?.addEventListener("click", async (e) => {
      const btn = e.target.closest(".sha-chip");
      if (!btn) return;
      const sha = btn.getAttribute("data-sha");
      if (!sha) return;
      try {
        await navigator.clipboard.writeText(sha);
        const orig = btn.textContent;
        btn.textContent = currentLang === "zh" ? "✓ 已复制 SHA-256" : "✓ SHA-256 Copied";
        setTimeout(() => { btn.textContent = orig; }, 1600);
      } catch (_) {}
    });

    document.querySelectorAll("[data-apk-link]").forEach((a) => {
      a.setAttribute("href", CANONICAL_APK);
    });
  }

  document.addEventListener("DOMContentLoaded", () => {
    wireEvents();
    applyTranslations();
    loadChangelog();
    initParticles();
    initHeroTilt();
    initCompareSliders();
    initScrollReveal();
  });
})();
