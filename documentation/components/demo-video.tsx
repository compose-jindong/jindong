"use client";

import { useEffect, useRef, useState } from "react";
import type { HomeCopy } from "@/lib/home-copy";

const files = `${process.env.BASE_PATH}/demo`;
const NARROW = "(max-width: 767px)";
const START_AT = 0.4;

/** Starts when it is on the screen. Readers who turn motion off or save data see a picture until they press play. */
export function DemoVideo({ alt, play, pause, note }: { alt: string; play: string; pause: string; note: HomeCopy["demoNote"] }) {
  const video = useRef<HTMLVideoElement>(null);
  const mayStart = useRef(false);
  const [playing, setPlaying] = useState(false);
  const [shown, setShown] = useState(false);

  const start = () => {
    const element = video.current;
    if (!element) return;
    // React does not write the muted attribute, and browsers only start a muted video on their own.
    element.muted = true;
    element.play().catch((error: Error) => {
      // A pause or a new source also ends up here, and those are not a failure.
      if (error.name === "AbortError") return;
      mayStart.current = false;
      element.pause();
    });
  };

  useEffect(() => {
    const element = video.current;
    if (!element) return;
    const narrow = matchMedia(NARROW);
    const still = matchMedia("(prefers-reduced-motion: reduce)");
    const { connection } = navigator as Navigator & { connection?: { saveData?: boolean } };
    mayStart.current = !still.matches && !connection?.saveData;

    const choose = () => {
      const resume = !element.paused;
      element.src = `${files}/${narrow.matches ? "tall" : "wide"}.mp4`;
      if (resume) start();
    };
    const calm = () => {
      if (!still.matches) return;
      mayStart.current = false;
      element.pause();
    };
    const watch = new IntersectionObserver(([entry]) => {
      if (!entry.isIntersecting) element.pause();
      else if (entry.intersectionRatio >= START_AT && mayStart.current) start();
    }, { threshold: [0, START_AT] });
    choose();
    narrow.addEventListener("change", choose);
    still.addEventListener("change", calm);
    watch.observe(element);
    return () => {
      narrow.removeEventListener("change", choose);
      still.removeEventListener("change", calm);
      watch.disconnect();
    };
  }, []);

  const press = () => {
    mayStart.current = !playing;
    if (playing) video.current?.pause();
    else start();
  };

  return (
    <figure className="demo-video">
      <div className="demo-video-frame">
        <picture>
          <source media={NARROW} srcSet={`${files}/tall.webp`} width={864} height={1080} />
          <img src={`${files}/wide.webp`} width={1600} height={900} alt={alt} loading="lazy" decoding="async" />
        </picture>
        <video
          ref={video}
          preload="none"
          muted
          loop
          playsInline
          aria-hidden="true"
          data-shown={shown || undefined}
          onPlay={() => setPlaying(true)}
          onPlaying={() => setShown(true)}
          onPause={() => setPlaying(false)}
          onEmptied={() => { setPlaying(false); setShown(false); }}
        />
      </div>
      <figcaption>
        <p>{note[0]}<code>{note[1]}</code>{note[2]}</p>
        <button type="button" onClick={press}>{playing ? pause : play}</button>
      </figcaption>
    </figure>
  );
}
