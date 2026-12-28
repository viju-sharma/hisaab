import type { Metadata } from "next"
import Link from "next/link"

import { HisaabLogo } from "@/components/brand/logo"

export const metadata: Metadata = {
  title: "Delete your account",
  description: "How to delete your Hisaab account and what is removed.",
  alternates: { canonical: "/delete-account" },
}

export default function DeleteAccountPage() {
  return (
    <main className="mx-auto max-w-2xl px-6 py-16">
      <Link href="/" aria-label="Hisaab home">
        <HisaabLogo />
      </Link>
      <h1 className="mt-10 font-display text-3xl tracking-tight">
        Delete your Hisaab account
      </h1>
      <ol className="mt-8 list-decimal space-y-2 pl-5 text-sm">
        <li>
          <b>In the Android app:</b> open Account, then Delete account.
        </li>
        <li>
          <b>On the web:</b> open{" "}
          <Link href="/settings" className="underline">
            Settings
          </Link>
          , press your picture, choose Manage account, then Security, then
          Delete account.
        </li>
      </ol>
      <p className="mt-6 text-sm text-pretty text-muted-foreground">
        Your sign-in, email address, picture and device tokens are removed. Your
        name stays on expenses you shared, because other people&apos;s balances
        depend on them. This cannot be undone.
      </p>
    </main>
  )
}
