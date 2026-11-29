// Lets phones "Add to home screen" with a proper name and icon.
export const dynamic = "force-static";

const base = process.env.NEXT_PUBLIC_BASE_PATH ?? "";

export function GET() {
  return Response.json({
    name: "AI News Daily",
    short_name: "AI News",
    description: "The day's AI news in 5 minutes.",
    start_url: `${base}/`,
    scope: `${base}/`,
    display: "standalone",
    background_color: "#faf8f3",
    theme_color: "#c2410c",
    icons: [{ src: `${base}/icon.svg`, sizes: "any", type: "image/svg+xml", purpose: "any" }],
  });
}
