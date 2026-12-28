import Image from "next/image";
import Link from "next/link";
import logo from "@/app/assets/icon.svg";
import { CopyLine } from "@/components/copy-line";
import { DemoVideo } from "@/components/demo-video";
import { SandBand, SandPage } from "@/components/pattern/ground";
import { LikeDemo } from "@/components/pattern/like-demo";
import { Playground } from "@/components/pattern/playground";
import { RecipeWave } from "@/components/pattern/recipe-wave";
import { Timeline } from "@/components/pattern/timeline";
import { SiteHeader } from "@/components/site-header";
import { homeCopy, patterns } from "@/lib/home-copy";
import { localizePath } from "@/lib/i18n";
import { describe, patternCopy } from "@/lib/pattern/copy";
import { compile } from "@/lib/pattern/engine";
import { recipes } from "@/lib/recipes";

const install = `implementation("io.github.compose-jindong:jindong-compose:${process.env.JINDONG_VERSION}")`;

// Where the grounds meet, from top to bottom. At the end the wave fades and yellow meets orange.
const DOWN_UP = ["down", "up"] as const;
const UP_UP = ["up", "up"] as const;
const UP_DOWN = ["up", "down"] as const;

/** The build stops when a pattern on the page does not compile. */
function pulsesOf(code: string) {
  const compiled = compile(code);
  if (compiled.problem) throw new Error(`${compiled.problem.kind} at ${compiled.problem.at}: ${code}`);
  return compiled;
}

export function HomePage({ lang }: { lang: string }) {
  const t = homeCopy(lang);
  const words = patternCopy(lang);
  const path = (to: string) => localizePath(to, lang);
  const codes = [patterns.doubleTap, patterns.success, patterns.error, patterns.fadeOut];
  const example = pulsesOf(patterns.doubleTap);
  const summary = describe(example.pulses, words);

  return (
    <SandPage first={example.pulses}>
      <SiteHeader lang={lang} t={t} />
      <main id="content">
        <Playground lang={lang} presetsLabel={t.presetsLabel} presets={codes.map((code, i) => ({ name: t.presets[i], code }))}>
          <h1>{t.title.map((line) => <span key={line}>{line}</span>)}</h1>
          <p className="playground-sub">{t.sub}</p>
          <p className="playground-what">{t.what}</p>
          <p className="playground-invite">{t.invite}</p>
        </Playground>

        <section className="home-install" data-ground="down">
          <div>
            <h2>{t.installTitle}</h2>
            <p>{t.installBody}</p>
          </div>
          <div>
            <CopyLine text={install} copy={t.copy} copied={t.copied} />
            <p className="home-links">
              <Link className="solid-link" href={path("/docs/guide/quick-start")}>{t.start}</Link>
              <Link prefetch={false} href={path("/docs/guide/getting-started")}>{t.installMore}</Link>
            </p>
          </div>
        </section>

        <SandBand grounds={DOWN_UP} strength={0.8} />

        <section className="home-demo" data-ground="up">
          <div className="home-text">
            <h2>{t.demoTitle}</h2>
            <p>{t.demoBody}</p>
          </div>
          <DemoVideo alt={t.demoAlt} play={t.demoPlay} pause={t.demoPause} note={t.demoNote} />
        </section>

        <section className="home-phones" data-ground="up">
          <div className="home-text">
            <h2>{t.phonesTitle}</h2>
            <p>{t.phonesBody}</p>
          </div>
          <figure>
            <Timeline pulses={example.android} spanMs={200} shape="steps" label={`${t.androidTitle}. ${describe(example.android, words)}`} />
            <figcaption><h3>{t.androidTitle}</h3><p>{t.androidBody}</p></figcaption>
          </figure>
          <figure>
            <Timeline pulses={example.pulses} spanMs={200} shape="events" label={`${t.iosTitle}. ${summary}`} />
            <figcaption><h3>{t.iosTitle}</h3><p>{t.iosBody}</p></figcaption>
          </figure>
        </section>

        <section className="home-state" data-ground="up">
          <div className="home-text">
            <h2>{t.stateTitle}</h2>
            <p>{t.stateBody}</p>
            <p className="home-links"><Link prefetch={false} href={path("/docs/guide/reactive-contract")}>{t.stateLink}</Link></p>
          </div>
          <LikeDemo button={t.stateButton} />
        </section>

        <SandBand grounds={UP_UP} strength={0.45} />

        <section className="home-recipes" data-ground="up">
          <h2>{t.recipesTitle}</h2>
          <ul>
            {recipes(lang).map((recipe) => (
              <li key={recipe.href}>
                <Link prefetch={false} href={path(recipe.href)}>
                  <RecipeWave pulses={pulsesOf(recipe.code).pulses} />
                  <strong>{recipe.name}</strong>
                  <span>{recipe.when}</span>
                </Link>
              </li>
            ))}
          </ul>
          <p className="home-links"><Link prefetch={false} href={path("/docs/recipes")}>{t.recipesAll}</Link></p>
        </section>
      </main>
      <SandBand grounds={UP_DOWN} strength={0.7} loss={1} />
      <footer className="site-footer">
        <Image src={logo} alt="" width={28} height={28} />
        <p>{t.footer}</p>
        <nav aria-label={t.footerLinks}>
          <Link prefetch={false} href={path("/docs")}>{t.docs}</Link>
          <a href="https://github.com/compose-jindong/jindong">GitHub</a>
          <a href="https://github.com/compose-jindong/jindong/blob/main/LICENSE">{t.license}</a>
        </nav>
      </footer>
    </SandPage>
  );
}
