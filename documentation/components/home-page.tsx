"use client";

import Link from "next/link";
import Image from "next/image";
import { LanguageSwitcher } from "@/components/language-switcher";
import { ThemeToggle } from "@/components/theme-toggle";
import { motion, useScroll, useTransform } from "framer-motion";
import { ArrowRight, Code2, Heart, Sparkles, Layers, Zap, Lightbulb, Rocket, Blocks, Activity, Waves } from "lucide-react";
import { localizePath } from "@/lib/i18n";
import { cn } from "@/lib/utils";
import tagline from "@/lib/tagline.json";
import logo from "@/app/assets/icon.svg";
import logoLarge from "@/app/assets/logo-large.webp";

const en = {
  badge: "Built with Compose Runtime",
  heroTitle: tagline.en.main,
  heroDescription: "Declarative haptics library for Kotlin Multiplatform",
  heroSubline: tagline.en.sub,
  getStarted: "Get Started",
  apiReference: "API Reference",
  docs: "Docs",
  whyTitle: "Why Jindong?",
  whySubtitle: "Built for the modern mobile development era.",
  dslTitle: "Declarative DSL",
  dslDescription: "Describe haptic patterns with a readable, composable Kotlin DSL.",
  crossPlatformTitle: "Cross-Platform",
  crossPlatformDescription: "Single codebase for both Android and iOS haptics.",
  composeTitle: "Compose Native",
  composeDescription: "Built directly on the Compose Runtime for seamless integration.",
  codeTitle: "Simple & Intuitive",
  codeSubtitle: "Haptic patterns that read like the intent.",
  codeComment: "Define haptic patterns declaratively",
  codeButton: "Trigger Haptic",
  buildTitle: "Start Building",
  buildSubtitle: "Everything you need to add haptic feedback to your app.",
  thinkingTitle: "Thinking Declarative",
  thinkingDescription: "Understand the paradigm behind Jindong.",
  quickStartTitle: "Quick Start",
  quickStartDescription: "Get up and running in minutes.",
  composableDslDescription: "Explore the pattern building blocks.",
  footerTagline: "Declarative Haptics",
};

type HomeCopy = typeof en;

const copy: Record<string, HomeCopy> = {
  en,
  ko: {
    badge: "Compose Runtime 기반",
    heroTitle: tagline.ko.main,
    heroDescription: "Kotlin Multiplatform 선언형 햅틱 라이브러리",
    heroSubline: tagline.ko.sub,
    getStarted: "시작하기",
    apiReference: "API 레퍼런스",
    docs: "문서",
    whyTitle: "왜 Jindong인가요?",
    whySubtitle: "요즘 모바일 개발 방식에 맞춰 만들었습니다.",
    dslTitle: "선언형 DSL",
    dslDescription: "읽기 쉽고 조합할 수 있는 Kotlin DSL로 햅틱 패턴을 작성합니다.",
    crossPlatformTitle: "크로스 플랫폼",
    crossPlatformDescription: "하나의 코드로 Android와 iOS 햅틱을 모두 구현합니다.",
    composeTitle: "Compose 네이티브",
    composeDescription: "Compose Runtime 위에 직접 만들어 Compose 코드와 자연스럽게 어울립니다.",
    codeTitle: "간단하고 직관적으로",
    codeSubtitle: "의도가 그대로 읽히는 햅틱 패턴을 작성합니다.",
    codeComment: "햅틱 패턴을 선언형으로 정의합니다",
    codeButton: "햅틱 실행",
    buildTitle: "지금 시작해 보세요",
    buildSubtitle: "앱에 햅틱 피드백을 추가하는 데 필요한 모든 것을 담았습니다.",
    thinkingTitle: "선언형으로 생각하기",
    thinkingDescription: "Jindong의 바탕이 된 패러다임을 이해합니다.",
    quickStartTitle: "빠른 시작",
    quickStartDescription: "몇 분 만에 첫 패턴을 실행합니다.",
    composableDslDescription: "패턴을 만드는 기본 요소를 살펴봅니다.",
    footerTagline: "선언형 햅틱",
  },
};

// --- Components ---

function Hero({ lang, t }: { lang: string; t: HomeCopy }) {
  const { scrollY } = useScroll();
  const y1 = useTransform(scrollY, [0, 500], [0, 200]);
  const y2 = useTransform(scrollY, [0, 500], [0, -150]);
  
  return (
    <div className="relative isolate overflow-hidden">
      {/* Background Effects */}
      <div className="absolute inset-0 -z-10 h-full w-full bg-[linear-gradient(to_right,#80808012_1px,transparent_1px),linear-gradient(to_bottom,#80808012_1px,transparent_1px)] bg-[size:24px_24px] [mask-image:radial-gradient(ellipse_60%_50%_at_50%_0%,#000_70%,transparent_100%)] dark:bg-[linear-gradient(to_right,#ffffff08_1px,transparent_1px),linear-gradient(to_bottom,#ffffff08_1px,transparent_1px)]" />
      
      <div className="absolute left-1/2 top-0 -z-10 -translate-x-1/2 blur-3xl xl:-top-6" aria-hidden="true">
        <div 
          className="aspect-[1155/678] w-[72.1875rem] bg-gradient-to-tr from-signal-500 to-signal-300 opacity-20" 
          style={{clipPath: "polygon(74.1% 44.1%, 100% 61.6%, 97.5% 26.9%, 85.5% 0.1%, 80.7% 2%, 72.5% 32.5%, 60.2% 62.4%, 52.4% 68.1%, 47.5% 58.3%, 45.2% 34.5%, 27.5% 76.7%, 0.1% 64.9%, 17.9% 100%, 27.6% 76.8%, 76.1% 97.7%, 74.1% 44.1%)"}}
        />
      </div>

      <div className="container relative mx-auto flex min-h-[90vh] flex-col items-center justify-center px-4 py-24 text-center sm:py-32">
        <Image src={logoLarge} alt="" width={96} height={96} priority className="mb-8 rounded-[22px] ring-1 ring-black/10 dark:ring-white/10" />

        <motion.div 
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.5 }}
          className="mb-8 flex items-center gap-2 rounded-full border border-signal-500/30 bg-signal-500/10 px-4 py-1.5 text-sm font-medium text-signal-600 backdrop-blur-md dark:border-signal-400/20 dark:bg-signal-900/20 dark:text-signal-300"
        >
          <span className="h-2 w-2 rounded-full bg-signal-500 animate-pulse" />
          <span>{t.badge}</span>
        </motion.div>

        <motion.h1 
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.5, delay: 0.1 }}
          className="max-w-4xl bg-gradient-to-br from-zinc-950 to-zinc-700 bg-clip-text text-balance text-5xl font-bold tracking-tight text-transparent pb-2 leading-tight dark:from-white dark:to-zinc-400 sm:text-7xl sm:leading-tight"
        >
          {t.heroTitle}
        </motion.h1>
        
        <motion.p 
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.5, delay: 0.2 }}
          className="mt-4 max-w-2xl text-balance text-xl font-semibold leading-snug sm:text-2xl"
        >
          {t.heroDescription}
        </motion.p>

        <motion.p 
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.5, delay: 0.2 }}
          className="mt-3 max-w-2xl text-balance text-lg leading-relaxed text-muted-foreground sm:text-xl"
        >
          {t.heroSubline}
        </motion.p>
        
        <motion.div 
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.5, delay: 0.3 }}
          className="mt-10 flex flex-col items-center gap-4 w-full"
        >
          {/* Install Command - Full Width on Mobile, Auto on Desktop */}
          <div className="group relative w-full max-w-2xl rounded-xl bg-gradient-to-b from-zinc-200 to-zinc-50 p-[1px] dark:from-zinc-700 dark:to-zinc-900">
             <div className="relative flex h-full w-full items-start justify-between rounded-xl bg-white px-6 py-4 dark:bg-zinc-950">
                <code className="font-mono text-sm text-zinc-600 dark:text-zinc-400 text-left">
                  <div><span className="text-purple-600 dark:text-purple-400">implementation</span>(<span className="text-amber-700 dark:text-amber-400">"io.github.compose-jindong:jindong-core:&lt;version&gt;"</span>)</div>
                  <div><span className="text-purple-600 dark:text-purple-400">implementation</span>(<span className="text-amber-700 dark:text-amber-400">"io.github.compose-jindong:jindong-compose:&lt;version&gt;"</span>)</div>
                </code>
                <button
                  className="shrink-0 rounded p-2 text-zinc-500 hover:bg-zinc-100 dark:hover:bg-zinc-800"
                  onClick={() => navigator.clipboard.writeText('implementation("io.github.compose-jindong:jindong-core:<version>")\nimplementation("io.github.compose-jindong:jindong-compose:<version>")')}
                >
                  <CopyIcon />
                </button>
             </div>
          </div>

          <div className="flex gap-4 mt-4">
            <Link
              href={localizePath("/docs/guide/quick-start", lang)}
              prefetch={true}
              className="group relative inline-flex h-12 items-center justify-center overflow-hidden rounded-xl bg-signal-600 whitespace-nowrap px-6 sm:px-8 font-medium text-white transition-all hover:bg-signal-700 hover:shadow-[0_0_40px_-10px_rgba(226,78,46,0.6)] dark:bg-signal-500 dark:text-zinc-950 dark:hover:bg-signal-400"
            >
              <span className="mr-2">{t.getStarted}</span>
              <ArrowRight className="h-4 w-4 transition-transform group-hover:translate-x-1" />
              <div className="absolute inset-0 -z-10 bg-gradient-to-r from-transparent via-white/20 to-transparent opacity-0 transition-opacity group-hover:animate-shine" />
            </Link>
            
            <Link
              href={localizePath("/docs/api/jindong-compose/jindong", lang)}
               className="inline-flex h-12 items-center justify-center rounded-xl border border-zinc-200 bg-white whitespace-nowrap px-6 sm:px-8 font-medium text-zinc-900 transition-all hover:bg-zinc-50 dark:border-zinc-800 dark:bg-zinc-950 dark:text-zinc-100 dark:hover:bg-zinc-900"
            >
              {t.apiReference}
            </Link>
          </div>
        </motion.div>

        {/* Floating Elements (Parallax) */}
        <motion.div style={{ y: y1 }} className="absolute left-[5%] top-[20%] hidden xl:block">
           <div className="backdrop-blur-xl bg-white/5 dark:bg-black/5 border border-white/10 dark:border-white/5 rotate-[-6deg] rounded-2xl p-4 shadow-2xl">
              <Activity className="h-8 w-8 text-signal-400" />
           </div>
        </motion.div>
        
        <motion.div style={{ y: y2 }} className="absolute right-[5%] top-[30%] hidden xl:block">
           <div className="backdrop-blur-xl bg-white/5 dark:bg-black/5 border border-white/10 dark:border-white/5 rotate-[12deg] rounded-2xl p-4 shadow-2xl">
              <Waves className="h-8 w-8 text-signal-400" />
           </div>
        </motion.div>
      </div>
    </div>
  );
}

function FeatureCard({ title, description, icon: Icon, delay }: { title: string, description: string, icon: any, delay: number }) {
  return (
    <motion.div 
      initial={{ opacity: 0, y: 20 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true }}
      transition={{ delay, duration: 0.5 }}
      whileHover={{ y: -5 }}
      className="group relative overflow-hidden rounded-3xl border border-zinc-200 bg-white p-8 dark:border-zinc-800 dark:bg-zinc-950/50"
    >
      <div className="mb-4 inline-flex rounded-xl bg-signal-50 p-3 text-signal-600 dark:bg-signal-900/20 dark:text-signal-400">
        <Icon className="h-6 w-6" />
      </div>
      <h3 className="mb-2 text-xl font-bold text-zinc-900 dark:text-zinc-100">{title}</h3>
      <p className="text-zinc-600 dark:text-zinc-400">{description}</p>
      
      {/* Hover Gradient */}
      <div className="pointer-events-none absolute -inset-px opacity-0 transition-opacity duration-300 group-hover:opacity-100">
        <div className="absolute inset-0 bg-gradient-to-br from-signal-500/10 via-transparent to-transparent" />
      </div>
    </motion.div>
  );
}

function CodePreview({ t }: { t: HomeCopy }) {
  return (
    <div className="relative mx-auto max-w-4xl px-4 py-24">
       <div className="mb-12 text-center md:mb-16">
          <h2 className="mb-4 text-3xl font-bold md:text-4xl">
            {t.codeTitle}
          </h2>
          <p className="text-lg text-muted-foreground">
            {t.codeSubtitle}
          </p>
        </div>
       <div className="relative overflow-hidden rounded-2xl border border-zinc-800 bg-[#0A0A0A] shadow-2xl">
          <div className="flex items-center gap-2 border-b border-white/5 bg-white/5 px-4 py-3">
            <div className="flex gap-1.5">
              <div className="h-3 w-3 rounded-full bg-red-500/20" />
              <div className="h-3 w-3 rounded-full bg-yellow-500/20" />
              <div className="h-3 w-3 rounded-full bg-green-500/20" />
            </div>
            <div className="ml-4 text-xs font-medium text-zinc-500">HapticExample.kt</div>
          </div>
          <div className="p-6 font-mono text-sm leading-relaxed text-zinc-300 overflow-x-auto">
             {/* Syntax Highlighted Code */}
             <div className="space-y-1">
                <div className="text-zinc-500">{"// "}{t.codeComment}</div>
                <div>
                   <span className="text-purple-400">var</span> count <span className="text-purple-400">by</span> <span className="text-blue-400">remember</span> {'{'} <span className="text-blue-400">mutableStateOf</span>(<span className="text-orange-400">0</span>) {'}'}
                </div>
                <br />
                <div>
                   <span className="text-signal-400">Jindong</span>(count) {'{'}
                </div>
                <div className="pl-4">
                   <span className="text-signal-400">Haptic</span>(<span className="text-orange-400">100</span>.ms)
                </div>
                <div className="pl-4">
                   <span className="text-signal-400">Delay</span>(<span className="text-orange-400">50</span>.ms)
                </div>
                <div className="pl-4">
                   <span className="text-signal-400">Haptic</span>(<span className="text-orange-400">50</span>.ms, HapticIntensity.STRONG)
                </div>
                <div>{'}'}</div>
                <br />
                <div>
                   <span className="text-signal-400">Button</span>(onClick = {'{'} count++ {'}'}) {'{'}
                </div>
                <div className="pl-4">
                   <span className="text-signal-400">Text</span>(<span className="text-amber-400">"{t.codeButton}"</span>)
                </div>
                <div>{'}'}</div>
             </div>
          </div>
       </div>
    </div>
  );
}

// --- Icons ---
function CopyIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <rect width="14" height="14" x="8" y="8" rx="2" ry="2" />
      <path d="M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2" />
    </svg>
  );
}

// --- Main Page ---

export function HomePage({ lang }: { lang: string }) {
  const t = copy[lang] ?? copy.en;

  return (
    <main className="min-h-screen bg-white text-zinc-950 dark:bg-black dark:text-zinc-50">
      <header className="fixed top-0 z-50 w-full border-b border-zinc-200 bg-white/50 backdrop-blur-xl dark:border-white/5 dark:bg-black/50">
        <div className="container mx-auto flex h-16 items-center justify-between px-4">
          <Link href={localizePath("/", lang)} className="flex items-center gap-2 font-bold text-xl tracking-tight">
            <Image
              src={logo}
              alt="Jindong"
              width={32}
              height={32}
              className="rounded-lg"
            />
            <span>Jindong</span>
          </Link>
          <nav className="flex items-center gap-3 sm:gap-6">
            <Link href={localizePath("/docs", lang)} className="text-sm font-medium text-zinc-600 transition-colors hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100">{t.docs}</Link>
            <Link href="https://github.com/compose-jindong/jindong" className="text-sm font-medium text-zinc-600 transition-colors hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100">GitHub</Link>
            <LanguageSwitcher opensDown />
            <ThemeToggle />
          </nav>
        </div>
      </header>

      <Hero lang={lang} t={t} />
      
      <section className="relative z-10 py-24">
        <div className="container mx-auto px-4">
          <div className="mb-16 text-center">
            <h2 className="text-3xl font-bold tracking-tight sm:text-4xl">{t.whyTitle}</h2>
            <p className="mt-4 text-lg text-zinc-600 dark:text-zinc-400">{t.whySubtitle}</p>
          </div>
          
          <div className="grid gap-8 md:grid-cols-3">
            <FeatureCard 
              title={t.dslTitle} 
              description={t.dslDescription}
              icon={Code2}
              delay={0}
            />
            <FeatureCard 
              title={t.crossPlatformTitle} 
              description={t.crossPlatformDescription}
              icon={Layers}
              delay={0.1}
            />
             <FeatureCard 
              title={t.composeTitle} 
              description={t.composeDescription}
              icon={Sparkles}
              delay={0.2}
            />
          </div>
        </div>
      </section>

      <CodePreview t={t} />
      
      {/* Quick Links Section (Restored Footer/CTA) */}
      <section className="py-20 md:py-28 border-t border-zinc-200 dark:border-white/5 bg-zinc-50/50 dark:bg-zinc-950/30">
        <div className="container mx-auto px-4">
          <div className="mb-12 text-center md:mb-16">
            <h2 className="mb-4 text-3xl font-bold md:text-4xl">
              {t.buildTitle}
            </h2>
            <p className="text-lg text-muted-foreground">
              {t.buildSubtitle}
            </p>
          </div>
          <div className="mx-auto grid max-w-4xl gap-6 md:grid-cols-3">
            <Link
              href={localizePath("/docs/guide/thinking-declarative", lang)}
              className="group rounded-2xl border border-zinc-200 bg-white p-6 transition-all hover:border-signal-400 hover:shadow-lg hover:shadow-signal-500/10 dark:border-zinc-800 dark:bg-zinc-900/50 dark:hover:border-signal-500/50"
            >
              <div className="mb-4 inline-flex rounded-lg bg-signal-50 p-3 text-signal-600 dark:bg-signal-900/20 dark:text-signal-400">
                <Lightbulb className="h-6 w-6" />
              </div>
              <h3 className="mb-2 font-semibold transition-colors group-hover:text-signal-600 dark:group-hover:text-signal-400">
                {t.thinkingTitle}
              </h3>
              <p className="text-sm text-muted-foreground">
                {t.thinkingDescription}
              </p>
            </Link>
            <Link
              href={localizePath("/docs/guide/quick-start", lang)}
              className="group rounded-2xl border border-zinc-200 bg-white p-6 transition-all hover:border-signal-400 hover:shadow-lg hover:shadow-signal-500/10 dark:border-zinc-800 dark:bg-zinc-900/50 dark:hover:border-signal-500/50"
            >
              <div className="mb-4 inline-flex rounded-lg bg-signal-50 p-3 text-signal-600 dark:bg-signal-900/20 dark:text-signal-400">
                <Rocket className="h-6 w-6" />
              </div>
              <h3 className="mb-2 font-semibold transition-colors group-hover:text-signal-600 dark:group-hover:text-signal-400">
                {t.quickStartTitle}
              </h3>
              <p className="text-sm text-muted-foreground">
                {t.quickStartDescription}
              </p>
            </Link>
            <Link
              href={localizePath("/docs/api/jindong-compose/composable-dsl/haptic", lang)}
              className="group rounded-2xl border border-zinc-200 bg-white p-6 transition-all hover:border-signal-400 hover:shadow-lg hover:shadow-signal-500/10 dark:border-zinc-800 dark:bg-zinc-900/50 dark:hover:border-signal-500/50"
            >
              <div className="mb-4 inline-flex rounded-lg bg-indigo-50 p-3 text-indigo-600 dark:bg-indigo-900/20 dark:text-indigo-400">
                <Blocks className="h-6 w-6" />
              </div>
              <h3 className="mb-2 font-semibold transition-colors group-hover:text-signal-600 dark:group-hover:text-signal-400">
                Composable DSL
              </h3>
              <p className="text-sm text-muted-foreground">
                {t.composableDslDescription}
              </p>
            </Link>
          </div>
        </div>
      </section>
      
      <footer className="border-t border-zinc-200 py-12 dark:border-white/5">
        <div className="container mx-auto flex flex-col items-center justify-between gap-6 px-4 md:flex-row">
            <div className="flex items-center gap-2">
              <Image
                src={logo}
                alt="Jindong"
                width={24}
                height={24}
                className="rounded-md"
              />
              <span className="font-medium text-zinc-900 dark:text-zinc-100">Jindong (진동)</span>
              <span className="text-muted-foreground">
                — {t.footerTagline}
              </span>
            </div>
            <div className="flex gap-6">
              <Link href="https://github.com/compose-jindong/jindong" className="text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100">
                 <span className="sr-only">GitHub</span>
                 <svg viewBox="0 0 24 24" className="h-5 w-5" fill="currentColor"><path d="M12 0c-6.626 0-12 5.373-12 12 0 5.302 3.438 9.8 8.207 11.387.599.111.793-.261.793-.577v-2.234c-3.338.726-4.033-1.416-4.033-1.416-.546-1.387-1.333-1.756-1.333-1.756-1.089-.745.083-.729.083-.729 1.205.084 1.839 1.237 1.839 1.237 1.07 1.834 2.807 1.304 3.492.997.107-.775.418-1.305.762-1.604-2.665-.305-5.467-1.334-5.467-5.931 0-1.311.469-2.381 1.236-3.221-.124-.303-.535-1.524.117-3.176 0 0 1.008-.322 3.301 1.23.957-.266 1.983-.399 3.003-.404 1.02.005 2.047.138 3.006.404 2.291-1.552 3.297-1.23 3.297-1.23.653 1.653.242 2.874.118 3.176.77.84 1.235 1.911 1.235 3.221 0 4.609-2.807 5.624-5.479 5.921.43.372.823 1.102.823 2.222v3.293c0 .319.192.694.801.576 4.765-1.589 8.199-6.086 8.199-11.386 0-6.627-5.373-12-12-12z"/></svg>
              </Link>
            </div>
        </div>
      </footer>
    </main>
  );
}
