import type { Tokenizer } from "@orama/orama";

// In front, so that a Korean particle stays on the last word of the title.
const MIGRATION = "migration migrate 마이그레이션 $&";

/** Other ways to write a word of the documentation, and words that readers look for but a title does not have */
const SPELLINGS: [RegExp, string][] = [
  [/뷰\s?모델/g, "ViewModel"],
  [/퍼미션/g, "권한"],
  [/Move from 1\.x/g, MIGRATION],
  [/1\.x에서 옮기기/g, MIGRATION],
];

/**
 * Splits text into words for the search. The default of Orama drops every letter that is not Latin.
 * Orama finds a word by its beginning, so "진동" also finds "진동을". Parts of a name count as words
 * too, so "index" finds "RepeatWithIndex".
 */
export const words: Tokenizer = {
  language: "words",
  normalizationCache: new Map(),
  tokenize(text) {
    const names = SPELLINGS.reduce((all, [other, word]) => all.replace(other, word), text).match(/[\p{L}\p{N}]+/gu) ?? [];
    const parts = names.flatMap((name) => [name, ...name.split(/(?<=\p{Ll})(?=\p{Lu})/u)]);
    return [...new Set(parts.map((part) => part.toLowerCase()))];
  },
};
