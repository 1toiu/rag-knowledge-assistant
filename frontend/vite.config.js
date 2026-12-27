import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";

const backend = "http://127.0.0.1:8080";

export default defineConfig({
  plugins: [vue()],
  build: {
    rollupOptions: {
      output: {
        manualChunks: {
          vue: ["vue"],
          "element-plus": ["element-plus", "@element-plus/icons-vue"],
        },
      },
    },
  },
  server: {
    proxy: {
      "/api/": {
        target: backend,
        changeOrigin: true,
        // Align same-origin requests with the upstream Host before forwarding headers.
        bypass(request) {
          if (request.headers.origin === `http://${request.headers.host}`) {
            request.headers.origin = backend;
          }
        },
      },
    },
  },
});
