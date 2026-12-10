<div align="center">

[English](ROADMAP.md) | **简体中文**

# 🗺️ CC Buddy 产品路线图

**由玩家社区共同决定下一站开发方向**

[![提功能建议](https://img.shields.io/badge/提功能建议-新建_Issue-E6BF5C?style=for-the-badge&logo=github&logoColor=black)](https://github.com/stewart-lhc/clash-timers/issues/new?template=feature_request.yml)
[![去给需求投票 👍](https://img.shields.io/badge/点赞投票_%F0%9F%91%8D-查看全部需求-5FA343?style=for-the-badge&logo=github&logoColor=white)](https://github.com/stewart-lhc/clash-timers/issues?q=is%3Aissue+is%3Aopen+label%3Aenhancement)
[![下载最新 APK](https://img.shields.io/badge/下载最新_APK-Releases-4C86C6?style=for-the-badge&logo=android&logoColor=white)](https://github.com/stewart-lhc/clash-timers/releases/latest)

</div>

---

## 如何由你来定产品方向？

CC Buddy 为重度部落冲突玩家打造。**下一版规划（Next Up）** 与 **长期探索（Exploring）** 中的优先级，直接由 GitHub Issue 的社区反馈决定：

1. **去给已有想法点 👍**：打开 [功能需求列表](https://github.com/stewart-lhc/clash-timers/issues?q=is%3Aissue+is%3Aopen+label%3Aenhancement)，在最想要的功能下点 👍，高票需求将优先排期。
2. **提交你的新点子**：点击 [提功能建议表单](https://github.com/stewart-lhc/clash-timers/issues/new?template=feature_request.yml)，告诉我们它能解决什么痛点（支持全中文填写）。
3. **反馈游戏更新的新物品**：Supercell 更新新兵种/建筑/战宠后，如果 App 里暂时显示“新物品”，欢迎用 [未知物品上报表单](https://github.com/stewart-lhc/clash-timers/issues/new?template=unknown_item.yml) 提交物品 ID。

> **排期原则：** 社区 👍 票数 × 高频刚需度 × 离线核心稳定性 × 国服/国际服双端兼容性。

---

## ✅ 已上线里程碑

| 版本 | 核心能力 |
| :--- | :--- |
| **v1.6.0** | **五款 Clash 战报分享图 + GitHub 引流二维码**（首领简历、部落战催刀简报、联赛积分与奖励榜、传奇日战报、阵型/配兵海报，支持标签打码与扫码跳转 GitHub）· **村庄编年史**（连续同步打卡、工人利用率与满防曲线）· **私人战术库**（收藏个人阵型/口令/配兵及胜负记录）· **本地备份与恢复** (`BackupBundle`) · **首领官方认证徽章** |
| **v1.5.0** | 全村满防进度总览（防御/陷阱/建筑/城墙/英雄/装备/科技/战宠/夜世界）· 英雄装备矿石规划器 · 联赛积分榜与额外奖励建议榜 + 战史 · 部落竞赛与成员表 · 魔法书收益建议与成就宝石助手 · 闪震计算器 · 活动日历 · ClashKing 传奇日战报与数据洞察 |
| **v1.4.2** | 可选 Cloudflare Worker (`ccbuddy-api`) 实时部落战/联赛/都城突袭同步 · 多号战事执勤红绿灯矩阵 · 阵型配兵战术库（一键复制入游 + 练度就绪度检测） |
| **v1.2.2** | 村姑 Buddy 自适应图标 · 22 种部落冲突官方语言 · 顶部多号秒切栏（带红/金紧急状态点）· 大本营解锁预览 · 夜世界全图标 · 3 套桌面小部件主题（经典木纹 / 深空玄石 / 一页看板） |

---

## 🎯 下一版规划 (`v1.7.0` — 社区投票排期)

欢迎前往 Issue 区点赞 👍 投票，票数最高的功能将率先进入开发：

- [ ] **智能工人排期优化器**：根据当前空闲时间与资源缺口，推荐不会在凌晨 3 点完工的升级组合，错峰用工避免睡着溢水溢金。
- [ ] **微信 / QQ / 部落群一键文本战报**：除了海报图片外，支持一键复制排版好的纯文本催刀名单、未三星目标与联赛分红清单，方便直接发群。
- [ ] **装备配装与矿石周常模拟器**：自由模拟普通/史诗装备 1→18 / 27 级升级路径，按当前杯段日星奖励 + 部落战频率估算攒矿周数。
- [ ] **极简 2×2 / 4×2 迷你桌面小部件**：专为小屏或紧凑桌面设计，仅保留最近完工倒计时 + 部落战/突袭剩余次数。

---

## 🔭 长期探索 (`v2.0+` — 欢迎提 Issue 共创)

正在收集社区真实需求，如果你需要其中某项功能，请开 Issue 告诉我们具体场景：

- [ ] **应用内版本更新检查**：手动触发检查 GitHub Releases 最新版并校对 SHA-256，方便无梯子/少逛 GitHub 的玩家更新 APK。
- [ ] **Wear OS 手表端卡片 (Tile)**：抬腕即看最近一个工人剩余时间与部落战出刀倒计时。
- [ ] **自带网盘 (WebDAV) 多设备同步**：可选使用自己的网盘在手机和平板间加密同步多号数据，依然坚持零开发者服务器、零账号体系。
- [ ] **国服阵型口令与社区生态增强**：进一步优化国服口令识别、本地化攻略与流派分享体验。

---

## 🚫 明确不做的红线（Non-Goals）

为保护首领账号安全并坚持纯粹开源体验，CC Buddy **永远不会** 加入以下功能：

- **游戏外挂 / 自动脚本 / 屏幕悬浮点击**（不读内存、不注入、不代操作）。
- **要求登录 Supercell ID 或采集账号密码**（仅使用游戏自带的数据导出 JSON 与公开标签 API）。
- **广告、第三方行为追踪 SDK 或付费墙**。

---

<div align="center">

有更好的想法？[**立即提交功能建议 →**](https://github.com/stewart-lhc/clash-timers/issues/new?template=feature_request.yml)

[返回中文首页](README.zh-CN.md)

</div>
