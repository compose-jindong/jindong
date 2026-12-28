import type { Tokenizer } from "@orama/orama";

/** Other ways to write a word of the documentation */
const SPELLINGS: [RegExp, string][] = [
  [/뷰\s?모델/g, "ViewModel"],
  [/퍼미션/g, "권한"],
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
