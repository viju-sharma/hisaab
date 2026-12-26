import type { MetadataRoute } from "next"

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "Hisaab — shared expenses, settled",
    short_name: "Hisaab",
    description:
      "Split bills with friends, flatmates and family. Track who paid, who owes, and settle up — in rupees.",
    start_url: "/dashboard",
    scope: "/",
    display: "standalone",
    orientation: "portrait",
    background_color: "#fdfcfa",
    // Android paints the installed app's gesture bar with this, and it takes only
    // one value, so it matches the dark theme-color in app/layout.tsx.
    theme_color: "#1b1a19",
    lang: "en-IN",
    categories: ["finance", "productivity", "utilities"],
    icons: [
      { src: "/icons/icon-192", sizes: "192x192", type: "image/png" },
      { src: "/icons/icon-512", sizes: "512x512", type: "image/png" },
      {
        src: "/icons/maskable-512",
        sizes: "512x512",
        type: "image/png",
        purpose: "maskable",
      },
    ],
    shortcuts: [
      { name: "Add an expense", url: "/groups?add=1" },
      { name: "Balances", url: "/dashboard" },
    ],
  }
}
