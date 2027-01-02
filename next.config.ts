import type { NextConfig } from "next"

const nextConfig: NextConfig = {
  experimental: {
    // Lets a group's mark and name travel from its row into its header
    // (shared element transition). Browsers without it navigate as before.
    viewTransition: true,
  },
  async headers() {
    return [
      {
        // The service worker must never be served stale, or an old cache
        // strategy outlives the deploy that replaced it.
        source: "/sw.js",
        headers: [
          { key: "Content-Type", value: "application/javascript; charset=utf-8" },
          { key: "Cache-Control", value: "no-cache, no-store, must-revalidate" },
          { key: "Content-Security-Policy", value: "default-src 'self'; script-src 'self'" },
        ],
      },
      {
        source: "/(.*)",
        headers: [
          { key: "X-Content-Type-Options", value: "nosniff" },
          { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
          { key: "X-Frame-Options", value: "DENY" },
          {
            key: "Permissions-Policy",
            value: "camera=(), microphone=(), geolocation=()",
          },
        ],
      },
    ]
  },
}

export default nextConfig
