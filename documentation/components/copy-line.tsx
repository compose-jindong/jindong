"use client";

import { useState } from "react";

export function CopyButton({ text, copy, copied, className }: {
  text: string | (() => string);
  copy: string;
  copied: string;
  className?: string;
}) {
  const [done, setDone] = useState(false);
  return (
    <>
      <button
        type="button"
        className={className}
        onClick={async () => {
          await navigator.clipboard.writeText(typeof text === "string" ? text : text());
          setDone(true);
          setTimeout(() => setDone(false), 2000);
        }}
      >
        {done ? copied : copy}
      </button>
      <span role="status" className="sr-only">{done && copied}</span>
    </>
  );
}

export function CopyLine({ text, copy, copied }: { text: string; copy: string; copied: string }) {
  return (
    <div className="copy-line">
      <code>{text}</code>
      <CopyButton text={text} copy={copy} copied={copied} />
    </div>
  );
}
