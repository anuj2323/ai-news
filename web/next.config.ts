import type { NextConfig } from "next";

// On GitHub Pages the site lives under /<repo-name>, e.g. https://anuj2323.github.io/ai-news
const basePath = process.env.BASE_PATH ?? "";

const nextConfig: NextConfig = {
  output: "export", // build plain HTML/CSS/JS into ./out — no server needed
  trailingSlash: true, // /news -> /news/index.html, which GitHub Pages serves cleanly
  basePath,
  images: { unoptimized: true },
  env: {
    NEXT_PUBLIC_BASE_PATH: basePath,
  },
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
