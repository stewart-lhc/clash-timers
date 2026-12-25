import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const siteRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const repoRoot = path.resolve(siteRoot, "..");
const publicAssets = path.join(siteRoot, "public", "assets");

function copyAsset(relSrc, relDst) {
  const srcPath = path.join(repoRoot, relSrc);
  const dstPath = path.join(publicAssets, relDst);
  if (!fs.existsSync(srcPath)) {
    throw new Error(`Missing required source asset: ${srcPath}`);
  }
  fs.mkdirSync(path.dirname(dstPath), { recursive: true });
  fs.copyFileSync(srcPath, dstPath);
}

fs.rmSync(publicAssets, { recursive: true, force: true });
fs.mkdirSync(publicAssets, { recursive: true });

// Fonts & Launcher
copyAsset("app/src/main/res/font/lilita_one.ttf", "fonts/lilita_one.ttf");
copyAsset("app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp", "ic_launcher.webp");

// Screenshots
copyAsset("docs/screenshots/hero.png", "screenshots/hero.png");
copyAsset("docs/screenshots/potion-active.png", "screenshots/potion-active.png");
copyAsset("assets/readme/hero-zh.png", "screenshots/hero-zh.png");

// Clash Panorama Art & Emblems
const shareArtFiles = [
  "bg_village_chief.webp",
  "bg_war_clash.webp",
  "bg_cwl_championship.webp",
  "bg_legend_arena.webp",
  "bg_tactics_scroll.webp",
  "emblem_crown_gold.webp",
  "emblem_vs_clash.webp",
  "star_gold_3d.webp",
];
for (const file of shareArtFiles) {
  copyAsset(`app/src/main/assets/share_art/${file}`, `art/${file}`);
}

// Curated 64x64 Game Icons
const iconFiles = [
  // Helpers
  "apprentice.webp",
  "lab_assistant.webp",
  "alchemist.webp",
  "prospector.webp",
  "ui_helper_hut.webp",
  // Boosts & Magic
  "builder_potion.webp",
  "research_potion.webp",
  "pet_potion.webp",
  "builder_bite.webp",
  "study_soup.webp",
  "clock_tower.webp",
  "book_building.webp",
  "book_heroes.webp",
  "book_everything.webp",
  // Ores & Resources
  "ore_shiny.webp",
  "ore_glowy.webp",
  "ore_starry.webp",
  "res_gem.webp",
  // War / CWL / Raid / Events
  "ui_clan_war.webp",
  "ui_cwl.webp",
  "ui_league_medals.webp",
  "ui_raid_attack.webp",
  "ui_raid_medals.webp",
  "ui_capital_hall.webp",
  "ui_clan_games.webp",
  "ui_gold_pass.webp",
  "ui_trader.webp",
  "ui_trophy.webp",
  "ui_war_star.webp",
  "ui_blacksmith.webp",
  // Village / Heroes / Spells / Troops / Pets
  "th_18.webp",
  "th_19.webp",
  "1000001.webp",
  "1000007.webp",
  "1000014.webp",
  "1000015.webp",
  "1000068.webp",
  "1000070.webp",
  "28000000.webp",
  "28000001.webp",
  "28000002.webp",
  "28000004.webp",
  "28000006.webp",
  "28000007.webp",
  "26000000.webp",
  "26000010.webp",
  "4000008.webp",
  "4000110.webp",
  "73000016.webp",
];
for (const file of iconFiles) {
  copyAsset(`app/src/main/assets/icons/${file}`, `icons/${file}`);
}

// Curated showcase art & real app poster previews (site/assets-src/)
const showcaseSrcDir = path.join(siteRoot, "assets-src");
let showcaseCount = 0;
function copyTree(srcDir, relBase) {
  if (!fs.existsSync(srcDir)) return;
  for (const entry of fs.readdirSync(srcDir, { withFileTypes: true })) {
    const full = path.join(srcDir, entry.name);
    const rel = relBase ? `${relBase}/${entry.name}` : entry.name;
    if (entry.isDirectory()) {
      copyTree(full, rel);
    } else if (entry.isFile()) {
      const dst = path.join(publicAssets, "showcase", rel);
      fs.mkdirSync(path.dirname(dst), { recursive: true });
      fs.copyFileSync(full, dst);
      showcaseCount += 1;
    }
  }
}
copyTree(showcaseSrcDir, "");

console.log(`Synced ${3 + 3 + shareArtFiles.length + iconFiles.length + showcaseCount} assets to ${publicAssets}`);
