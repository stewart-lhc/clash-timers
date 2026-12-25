import fs from "node:fs";
import path from "node:path";
import { spawnSync } from "node:child_process";
import { createRequire } from "node:module";
import { fileURLToPath } from "node:url";

const require = createRequire(import.meta.url);
const siteRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const repoRoot = path.resolve(siteRoot, "..");
const publicDir = path.join(siteRoot, "public");

const PROJECT_NAME = process.env.CF_PAGES_PROJECT || "cc-buddy";
const PRODUCTION_BRANCH = "main";
const CF_ASSETS_API = "https://api.cloudflare.com/client/v4/pages/assets";

function resolvePackage(pkgSubpath) {
  const candidates = [
    path.join(repoRoot, "worker", "node_modules", pkgSubpath),
    process.env.APPDATA
      ? path.join(process.env.APPDATA, "npm", "node_modules", "cf", "node_modules", pkgSubpath)
      : "",
    process.env.APPDATA
      ? path.join(process.env.APPDATA, "npm", "node_modules", pkgSubpath)
      : "",
  ].filter(Boolean);

  for (const candidate of candidates) {
    if (fs.existsSync(candidate)) {
      return candidate;
    }
  }
  throw new Error(`Could not locate ${pkgSubpath} in worker/node_modules or global npm cf installation.`);
}

const blake3 = require(resolvePackage("blake3-wasm"));
const cfCliEntry = resolvePackage(path.join("cf", "bin", "cf"));

function runCf(args, { allowFail = false } = {}) {
  const res = spawnSync(process.execPath, [cfCliEntry, ...args], {
    cwd: siteRoot,
    encoding: "utf8",
    maxBuffer: 20 * 1024 * 1024,
  });

  const stdout = (res.stdout || "").trim();
  const stderr = (res.stderr || "").trim();

  if (res.status !== 0) {
    if (allowFail) {
      return { ok: false, stdout, stderr, status: res.status };
    }
    throw new Error(`cf ${args.join(" ")} failed (exit ${res.status}):\n${stderr || stdout}`);
  }

  let json = null;
  if (stdout) {
    try {
      json = JSON.parse(stdout);
    } catch {
      const start = stdout.indexOf("{");
      if (start !== -1) {
        try {
          json = JSON.parse(stdout.slice(start));
        } catch {
          // leave null
        }
      }
    }
  }
  return { ok: true, stdout, stderr, json };
}

function getMimeType(filePath) {
  switch (path.extname(filePath).toLowerCase()) {
    case ".html":
      return "text/html; charset=utf-8";
    case ".css":
      return "text/css; charset=utf-8";
    case ".js":
    case ".mjs":
      return "application/javascript; charset=utf-8";
    case ".json":
      return "application/json; charset=utf-8";
    case ".webp":
      return "image/webp";
    case ".png":
      return "image/png";
    case ".jpg":
    case ".jpeg":
      return "image/jpeg";
    case ".svg":
      return "image/svg+xml";
    case ".ttf":
      return "font/ttf";
    case ".woff2":
      return "font/woff2";
    case ".ico":
      return "image/x-icon";
    case ".txt":
      return "text/plain; charset=utf-8";
    default:
      return "application/octet-stream";
  }
}

function walkFiles(dir, baseDir = dir) {
  const results = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...walkFiles(full, baseDir));
    } else if (entry.isFile()) {
      const relPosix = "/" + path.relative(baseDir, full).split(path.sep).join("/");
      results.push({ fullPath: full, urlPath: relPosix });
    }
  }
  return results;
}

async function cfAssetsRequest(endpoint, jwt, payload) {
  const res = await fetch(`${CF_ASSETS_API}/${endpoint}`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${jwt}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(payload),
  });
  const text = await res.text();
  let data = null;
  try {
    data = JSON.parse(text);
  } catch {
    throw new Error(`Pages Assets API ${endpoint} returned non-JSON (${res.status}): ${text}`);
  }
  if (!res.ok || data?.success === false) {
    throw new Error(`Pages Assets API ${endpoint} failed (${res.status}): ${JSON.stringify(data)}`);
  }
  return data.result;
}

async function main() {
  if (!fs.existsSync(publicDir)) {
    throw new Error(`Missing public directory: ${publicDir}`);
  }

  console.log(`Checking Cloudflare Pages project "${PROJECT_NAME}"...`);
  let projectRes = runCf(["pages", "projects", "get", PROJECT_NAME], { allowFail: true });
  let project = projectRes.json;

  if (!projectRes.ok || !project?.name) {
    console.log(`Creating Cloudflare Pages project "${PROJECT_NAME}"...`);
    const created = runCf([
      "pages",
      "projects",
      "create",
      "--name",
      PROJECT_NAME,
      "--production-branch",
      PRODUCTION_BRANCH,
    ]);
    project = created.json;
  }

  const subdomain = project?.subdomain || `${PROJECT_NAME}.pages.dev`;
  console.log(`Target Pages domain: https://${subdomain}`);

  const tokenRes = runCf(["pages", "projects", "get-upload-token", PROJECT_NAME]);
  const jwt = tokenRes.json?.jwt;
  if (!jwt) {
    throw new Error(`Failed to obtain upload JWT for ${PROJECT_NAME}: ${tokenRes.stdout}`);
  }

  const files = walkFiles(publicDir);
  const manifest = {};
  const assetsByHash = new Map();

  for (const { fullPath, urlPath } of files) {
    const buf = fs.readFileSync(fullPath);
    const base64 = buf.toString("base64");
    const ext = path.extname(fullPath).slice(1).toLowerCase();
    const hash = Buffer.from(blake3.hash(base64 + ext)).toString("hex").slice(0, 32);
    manifest[urlPath] = hash;
    if (!assetsByHash.has(hash)) {
      assetsByHash.set(hash, {
        key: hash,
        value: base64,
        metadata: { contentType: getMimeType(fullPath) },
        base64: true,
        byteSize: buf.length,
        urlPath,
      });
    }
  }

  const allHashes = Array.from(assetsByHash.keys());
  console.log(`Prepared ${files.length} files (${allHashes.length} unique content hashes).`);

  const missingHashes = await cfAssetsRequest("check-missing", jwt, { hashes: allHashes });
  console.log(`Missing hashes to upload: ${missingHashes.length}`);

  if (missingHashes.length > 0) {
    const MAX_BATCH_FILES = 15;
    const MAX_BATCH_BYTES = 12 * 1024 * 1024;
    let batch = [];
    let batchBytes = 0;

    const flushBatch = async () => {
      if (batch.length === 0) return;
      const payload = batch.map(({ key, value, metadata, base64 }) => ({
        key,
        value,
        metadata,
        base64,
      }));
      await cfAssetsRequest("upload", jwt, payload);
      console.log(`Uploaded batch of ${batch.length} assets (${(batchBytes / 1024).toFixed(1)} KB)...`);
      batch = [];
      batchBytes = 0;
    };

    for (const hash of missingHashes) {
      const item = assetsByHash.get(hash);
      if (!item) continue;
      if (batch.length >= MAX_BATCH_FILES || (batch.length > 0 && batchBytes + item.byteSize > MAX_BATCH_BYTES)) {
        await flushBatch();
      }
      batch.push(item);
      batchBytes += item.byteSize;
    }
    await flushBatch();
  }

  await cfAssetsRequest("upsert-hashes", jwt, { hashes: allHashes });
  console.log("Hashes upserted. Creating Pages deployment via cf...");

  const deployRes = runCf([
    "pages",
    "projects",
    "deployments",
    "create",
    PROJECT_NAME,
    "--branch",
    PRODUCTION_BRANCH,
    "--manifest",
    JSON.stringify(manifest),
  ]);

  const deployment = deployRes.json;
  console.log(`Deployment ID: ${deployment?.id || "unknown"}`);
  console.log(`Preview URL: ${deployment?.url || "n/a"}`);
  console.log(`Production URL: https://${subdomain}`);
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
