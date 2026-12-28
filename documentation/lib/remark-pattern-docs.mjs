/** The page shows the title from the frontmatter, so the same title in the text would repeat it. */
export function remarkDropTitle() {
  return (tree) => {
    const first = tree.children.findIndex((node) => node.type !== "yaml" && node.type !== "mdxjsEsm" && node.type !== "toml");
    if (tree.children[first]?.type === "heading" && tree.children[first].depth === 1) tree.children.splice(first, 1);
  };
}

/** Shows the wave of a pattern under each code block that starts with ```kotlin feel. */
export function remarkFeel() {
  const visit = (node) => {
    node.children?.forEach((child, i) => {
      if (child.type !== "code" || !/(^|\s)feel(\s|$)/.test(child.meta ?? "")) return visit(child);
      child.meta = child.meta.replace(/(^|\s)feel(?=\s|$)/, "").trim() || null;
      node.children[i] = {
        type: "mdxJsxFlowElement",
        name: "Feel",
        attributes: [{ type: "mdxJsxAttribute", name: "code", value: child.value }],
        children: [child],
      };
    });
  };
  return visit;
}
