"use client";

import { type ComponentProps, useRef } from "react";
import { CopyButton } from "./copy-line";

/** A code block. Long lines scroll, so the keyboard must be able to reach the code. */
export function CodeBox({ label, copy, copied, className = "", children }: ComponentProps<"pre"> & { label: string; copy: string; copied: string }) {
  const code = useRef<HTMLPreElement>(null);
  return (
    <figure className={`code-box fd-codeblock not-prose ${className}`}>
      <div className="code-scroll" tabIndex={0} role="group" aria-label={label}>
        <pre ref={code}>{children}</pre>
      </div>
      <CopyButton className="code-copy" text={() => code.current?.textContent ?? ""} copy={copy} copied={copied} />
    </figure>
  );
}
