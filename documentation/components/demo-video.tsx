"use client";

import { useEffect, useRef, useState } from "react";
import type { HomeCopy } from "@/lib/home-copy";

const files = `${process.env.BASE_PATH}/demo`;
const NARROW = "(max-width: 767px)";

/** Plays while it is on the screen. Readers who turn motion off or save data see a picture until they press play. */
export function DemoVideo({ alt, play, pause, note }: { alt: string; play: string; pause: string; note: HomeCopy["demoNote"] }) {
  const frame = useRef<HTMLDivElement>(null);
  const video = useRef<HTMLVideoElement>(null);
  const [source, setSource] = useState<string>();
  const [wanted, setWanted] = useState(false);
  const [visible, setVisible] = useState(false);
  const [shown, setShown] = useState(false);

  useEffect(() => {
    const narrow = matchMedia(NARROW);
    const still = matchMedia("(prefers-reduced-motion: reduce)");
    const { connection } = navigator as Navigator & { connection?: { saveData?: boolean } };
    const choose = () => {
      setShown(false);
      setSource(`${files}/${narrow.matches ? "tall" : "wide"}.mp4`);
    };
    const settle = () => setWanted(!still.matches && !connection?.saveData);
    const watch = new IntersectionObserver(([entry]) => setVisible(entry.isIntersecting), { threshold: 0.4 });
    choose();
    settle();
    narrow.addEventListener("change", choose);
    still.addEventListener("change", settle);
    if (frame.current) watch.observe(frame.current);
    return () => {
      narrow.removeEventListener("change", choose);
      still.removeEventListener("change", settle);
      watch.disconnect();
    };
  }, []);

  useEffect(() => {
    const element = video.current;
    if (!element || !source) return;
    if (!wanted || !visible) return element.pause();
    // React does not write the muted attribute, and browsers only start a muted video on their own.
    element.muted = true;
    element.play().catch((error: Error) => {
      // A pause or a new source also ends up here, and those are not a refusal.
      if (error.name !== "AbortError") setWanted(false);
    });
  }, [source, wanted, visible]);

  return (
    <figure className="demo-video">
      <div className="demo-video-frame" ref={frame}>
        <picture>
          <source media={NARROW} srcSet={`${files}/tall.webp`} width={864} height={1080} />
          <img src={`${files}/wide.webp`} width={1600} height={900} alt={alt} loading="lazy" decoding="async" />
        </picture>
        <video ref={video} src={source} preload="none" muted loop playsInline aria-hidden="true" data-shown={shown || undefined} onPlaying={() => setShown(true)} />
      </div>
      <figcaption>
        <p>{note[0]}<code>{note[1]}</code>{note[2]}</p>
        <button type="button" onClick={() => setWanted(!wanted)}>{wanted ? pause : play}</button>
      </figcaption>
    </figure>
  );
}
