"use client";

import dynamic from "next/dynamic";

/** The search code loads when the reader opens the search. */
export const LazySearch = dynamic(() => import("./search-dialog"), { ssr: false });
