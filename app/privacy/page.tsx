import type { Metadata } from "next"
import Link from "next/link"

import { HisaabLogo } from "@/components/brand/logo"

export const metadata: Metadata = {
  title: "Privacy",
  description: "What Hisaab stores, who can see it, and how to delete it.",
  alternates: { canonical: "/privacy" },
}

const SECTIONS = [
  {
    title: "What we store",
    body: "Your name, email address and profile picture from sign-in. The groups, expenses, payments, comments and notes you and your group members enter. A device token if you turn notifications on. A record of changes, including the IP address and app or browser they came from, so that a group's history can be trusted and abuse investigated.",
  },
  {
    title: "Who can see it",
    body: "Members of a group can see that group's expenses, payments, comments and activity, and each other's name, email address and picture. Nobody outside the group can.",
  },
  {
    title: "Who processes it for us",
    body: "Clerk handles sign-in, Vercel hosts the service, Prisma hosts the database, and your browser's push service or Google's Firebase Cloud Messaging delivers notifications. We do not sell your data or show advertising.",
  },
  {
    title: "On your phone",
    body: "The Android app keeps a copy of what you have viewed so it opens quickly and works offline. Signing out deletes that copy. It is left out of device backups.",
  },
  {
    title: "How long we keep it",
    body: "For as long as you have an account. When you delete your account we remove your email address, picture and device tokens. Your name stays on expenses you shared, because other people's balances depend on them.",
  },
]

export default function PrivacyPage() {
  return (
    <main className="mx-auto max-w-2xl px-6 py-16">
      <Link href="/" aria-label="Hisaab home">
        <HisaabLogo />
      </Link>
      <h1 className="mt-10 font-display text-3xl tracking-tight">Privacy</h1>
      <div className="mt-8 space-y-8">
        {SECTIONS.map((section) => (
          <section key={section.title}>
            <h2 className="text-sm font-medium">{section.title}</h2>
            <p className="mt-1 text-sm text-pretty text-muted-foreground">
              {section.body}
            </p>
          </section>
        ))}
        <p className="text-sm">
          <Link href="/delete-account" className="underline">
            How to delete your account
          </Link>
        </p>
      </div>
    </main>
  )
}
