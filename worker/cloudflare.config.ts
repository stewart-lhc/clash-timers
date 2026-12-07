import { bindings, defineConfig, triggers } from "cf/config";

export default defineConfig({
  worker: {
    name: "ccbuddy-api",
    entrypoint: "./src/index.ts",
    compatibilityDate: "2026-12-02",
    compatibilityFlags: ["nodejs_compat"],
    observability: {
      enabled: true,
      logs: {
        enabled: true,
        headSamplingRate: 1,
      },
      traces: {
        enabled: true,
        headSamplingRate: 0.1,
      },
    },
    triggers: [
      triggers.scheduled({ schedule: "0 */4 * * *" }),
    ],
    env: {
      UPSTREAM_BASE_URL: bindings.text("https://cocproxy.royaleapi.dev/v1"),
      WHITELIST_IP_HINT: bindings.text("45.79.218.79"),
      SUPERCELL_API_KEY: bindings.secret(),
      SYNC_ADMIN_TOKEN: bindings.secret(),
      LIBRARY_DB: bindings.d1({
        id: "4acbe7e7-d3d0-4775-ba14-ac324781cde8",
        name: "ccbuddy-library",
      }),
      LIBRARY_MEDIA: bindings.r2({
        name: "ccbuddy-library-media",
      }),
    },
  },
});
