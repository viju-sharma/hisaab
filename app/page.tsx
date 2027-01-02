import Link from "next/link"
import { SignInButton, SignUpButton } from "@clerk/nextjs"

import { HisaabLogo } from "@/components/brand/logo"
import { ThemeSwitcher } from "@/components/hisaab/theme-switcher"
import { SplitDemo } from "@/components/marketing/split-demo"
import { Story } from "@/components/marketing/story"
import { Button } from "@/components/ui/button"
import { JsonLd, landingStructuredData } from "@/lib/structured-data"

/// Deliberately free of `auth()`: the signed-in redirect lives in the proxy, so
/// this page prerenders at build time and is served from the edge as static
/// HTML. It is the first thing anyone sees and the only page with no reason to
/// wait on a server.
export default function LandingPage() {
  return (
    <div className="min-h-svh">
      <JsonLd data={landingStructuredData()} />
      <header className="sticky top-0 z-40 px-4 pt-4">
        <div className="glass mx-auto flex h-14 max-w-5xl items-center justify-between rounded-full pr-2 pl-4">
          <HisaabLogo />
          <div className="flex items-center gap-2">
            <ThemeSwitcher className="max-sm:hidden" />
            <SignInButton>
              <Button variant="ghost" size="sm">
                Sign in
              </Button>
            </SignInButton>
            <SignUpButton>
              <Button size="sm">Get started</Button>
            </SignUpButton>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-5xl px-4 md:px-6">
        {/* Without script nothing can shrink the opening photograph, so it
            is left out and the page starts in its settled state. */}
        <noscript>
          <style>{`[data-story]{--p:1!important;--shade:0!important;--landed:1!important;--blend:difference!important}[data-opening]{display:none}`}</style>
        </noscript>
        <Story />

        <section
          aria-labelledby="try"
          className="grid items-center gap-12 py-16 md:grid-cols-2 md:gap-16 md:py-24"
        >
          <div>
            <h2 id="try" className="max-w-md text-4xl font-bold text-balance">
              Stop keeping score in your head.
            </h2>
            <p className="mt-6 max-w-md text-sm text-pretty text-muted-foreground">
              Start a group, share the code, add what you paid. It takes about
              a minute, and it is free.
            </p>
            <div className="mt-8 flex flex-wrap gap-2">
              <SignUpButton>
                <Button size="lg">Create your first group</Button>
              </SignUpButton>
              <Button asChild size="lg" variant="outline">
                <Link href="/join">Join with a code</Link>
              </Button>
            </div>
          </div>
          <div>
            <SplitDemo />
            <p className="mt-4 text-center text-xs text-muted-foreground">
              This one works. Try taking Rohan out.
            </p>
          </div>
        </section>
      </main>

      <footer className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-4 px-4 py-8 md:px-6">
        <HisaabLogo />
        <nav className="flex items-center gap-6 text-xs text-muted-foreground">
          <Link href="/privacy" className="hover:text-foreground">
            Privacy
          </Link>
          <Link href="/join" className="hover:text-foreground">
            Join a group
          </Link>
        </nav>
      </footer>
    </div>
  )
}
