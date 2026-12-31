import type { Translate } from "@/i18n/translate";
import { HELP_TOPICS, type HelpArticle, type HelpTopic } from "../content/help/articles";

export type HelpHit = { topic: HelpTopic; article: HelpArticle };

const everyArticle = (topics: HelpTopic[]): HelpHit[] => topics.flatMap((topic) => topic.articles.map((article) => ({ topic, article })));

const wordsOf = (text: string) => text.toLowerCase().normalize("NFKD").replace(/[\u0300-\u036f]/g, "").split(/[^\p{L}\p{M}\p{N}]+/u).filter(Boolean);

/** The help centre in the visitor's language. The English titles stay searchable: many people type in English. */
export const translatedTopics = (b: Translate, topics: HelpTopic[] = HELP_TOPICS): HelpTopic[] =>
  b.language === "en" ? topics : topics.map((topic) => ({
    ...topic,
    name: b(topic.name),
    summary: b(topic.summary),
    articles: topic.articles.map((article) => ({
      ...article,
      title: b(article.title),
      words: [article.words, article.title, topic.name].join(" "),
      body: article.body.map((part) => (typeof part === "string" ? b(part) : { steps: part.steps.map((step) => b(step)) })),
    })),
  }));

/** Words that say nothing about the question. */
const FILLER = new Set("a an and can do does for how i in is it me my of on or the to what when where who why will with you your".split(" "));

const bodyText = (article: HelpArticle) => article.body.map((part) => (typeof part === "string" ? part : part.steps.join(" "))).join(" ");

/**
 * Articles that hold every word typed, whole or as the start of a word; the title counts most.
 * It runs in the browser: a few dozen articles need no search server.
 */
export function searchHelp(query: string, topics: HelpTopic[] = HELP_TOPICS): HelpHit[] {
  const typed = wordsOf(query);
  const asked = typed.filter((word) => !FILLER.has(word));
  const wanted = asked.length > 0 ? asked : typed;
  if (wanted.length === 0) return [];
  return everyArticle(topics)
    .map((hit) => {
      const places: [string[], number][] = [
        [wordsOf(hit.article.title), 5],
        [wordsOf(hit.article.words ?? ""), 3],
        [wordsOf(hit.topic.name), 2],
        [wordsOf(bodyText(hit.article)), 1],
      ];
      const scores = wanted.map((word) => Math.max(0, ...places.map(([words, points]) => (words.some((w) => w.startsWith(word)) ? points : 0))));
      return { hit, score: scores.includes(0) ? 0 : scores.reduce((sum, points) => sum + points, 0) };
    })
    .filter(({ score }) => score > 0)
    .sort((a, b) => b.score - a.score)
    .map(({ hit }) => hit);
}

export const popularHelp = (topics: HelpTopic[] = HELP_TOPICS): HelpHit[] => everyArticle(topics).filter(({ article }) => article.popular);
