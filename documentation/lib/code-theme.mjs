/** The colors of code in app/styles/tokens.css, for the highlighter that runs at build time. */
const colors = {
  light: { text: "#230a36", soft: "#75614b", call: "#63289a", value: "#a8301b" },
  dark: { text: "#fdeecb", soft: "#a793b3", call: "#ffd382", value: "#ff9d80" },
};

export function codeTheme(type) {
  const { text, soft, call, value } = colors[type];
  return {
    name: `jindong-${type}`,
    type,
    colors: { "editor.foreground": text, "editor.background": "#00000000" },
    settings: [
      { settings: { foreground: text, background: "#00000000" } },
      { scope: ["comment", "punctuation.definition.comment"], settings: { foreground: soft } },
      { scope: ["keyword", "storage", "meta.annotation"], settings: { foreground: call } },
      { scope: ["entity.name.function", "entity.name.tag", "support.function"], settings: { foreground: call, fontStyle: "bold" } },
      { scope: ["keyword.operator", "storage.type.import"], settings: { foreground: text } },
      { scope: ["constant", "string", "entity.other.attribute-name"], settings: { foreground: value } },
      { scope: ["constant.numeric"], settings: { foreground: value, fontStyle: "bold" } },
    ],
  };
}

const LEVELS = /(?<=HapticIntensity\.)(LIGHT|MEDIUM|STRONG|HIGH)\b/;

/** The Kotlin grammar does not mark a strength such as STRONG, but the editor on the home page does. */
export const strengths = {
  name: "strengths",
  tokens: (lines) =>
    lines.map((line) =>
      line.flatMap((token) => {
        const parts = token.content.split(LEVELS);
        let offset = token.offset;
        return parts.map((content, i) => {
          const part = { ...token, content, offset };
          offset += content.length;
          if (i % 2 === 1) {
            part.htmlStyle = {
              "--shiki-light": colors.light.value, "--shiki-dark": colors.dark.value,
              "--shiki-light-font-weight": "bold", "--shiki-dark-font-weight": "bold",
            };
          }
          return part;
        }).filter((part) => part.content);
      }),
    ),
};
