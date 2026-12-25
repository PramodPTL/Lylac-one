import { assetUrl } from "@/modules/store/lib/typedLink";
import type { ArticleBlock } from "@/types/api";
import { knownBlocks } from "../lib/articleText";

/** An article's body as plain text blocks (ADR 0047): nothing in it is read as markup. */
export function ArticleBody({ blocks }: { blocks: ArticleBlock[] | unknown }) {
  return (
    <div className="space-y-4 text-base leading-relaxed">
      {knownBlocks(blocks).map((block, index) => {
        switch (block.type) {
          case "HEADING":
            return block.level === 3 ? (
              <h3 key={index} className="text-lg font-bold pt-2">{block.text}</h3>
            ) : (
              <h2 key={index} className="text-xl font-extrabold pt-4">{block.text}</h2>
            );
          case "PARAGRAPH":
            return <p key={index} className="whitespace-pre-line">{block.text}</p>;
          case "LIST": {
            const items = block.items.filter((item) => item.trim() !== "");
            const ListTag = block.ordered ? "ol" : "ul";
            return (
              <ListTag key={index} className={`${block.ordered ? "list-decimal" : "list-disc"} pl-6 space-y-1`}>
                {items.map((item, i) => <li key={i}>{item}</li>)}
              </ListTag>
            );
          }
          case "IMAGE": {
            const src = assetUrl(block.src);
            return src ? (
              <figure key={index}>
                <img src={src} alt={block.alt} loading="lazy" className="w-full rounded-lg" />
              </figure>
            ) : null;
          }
          case "CALLOUT":
            return (
              <aside key={index} className="rounded-lg border-l-4 border-primary bg-muted p-4 text-sm">
                {block.text}
              </aside>
            );
          default:
            return null;
        }
      })}
    </div>
  );
}
