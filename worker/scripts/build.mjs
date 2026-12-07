import path from "node:path";
import { fileURLToPath } from "node:url";
import { build } from "esbuild";
import { loadAndParseConfig } from "@cloudflare/config";
import {
  cleanBuildOutputDir,
  getWorkerBundleDir,
  writeRootConfig,
  writeWorkerConfig,
} from "@cloudflare/build-output-utils";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const buildContext = { isPreview: false };

const { result } = await loadAndParseConfig(path.join(root, "cloudflare.config.ts"), buildContext);
if (!result.success) {
  console.error(JSON.stringify(result.error.format(), null, 2));
  process.exit(1);
}

const parsed = result.data;
if (!parsed.worker) {
  console.error("No worker config found in cloudflare.config.ts");
  process.exit(1);
}

await cleanBuildOutputDir(root);
const bundleDir = getWorkerBundleDir(root);

await build({
  entryPoints: [path.join(root, parsed.worker.entrypoint || "./src/index.ts")],
  bundle: true,
  format: "esm",
  platform: "browser",
  target: "es2022",
  external: ["cloudflare:*", "node:*"],
  outfile: path.join(bundleDir, "index.mjs"),
});

await writeRootConfig(root, parsed.settings, buildContext);
await writeWorkerConfig({
  root,
  config: parsed.worker,
  manifest: {
    type: "partial",
    mainModule: "index.mjs",
    modules: {},
  },
});

console.log(`Built prebuilt Worker output at ${bundleDir}`);
